package ovh.gabrielhuav.pow.features.streetfighter.data

import ovh.gabrielhuav.pow.data.json.PowJson
import ovh.gabrielhuav.pow.data.json.jsonOf

import android.util.Log
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.util.Timer
import java.util.TimerTask
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

// BASE COMÚN de los transportes LOCALES "de stream" del modo pelea "TITULACIÓN POR COMBATE":
// Bluetooth RFCOMM (SfBtClient) y Servidor LAN por Wi-Fi (SfLanClient). Extraída el
// 2026-07-16 para no duplicar la lógica (regla anti-gemelos del 09): las subclases solo
// saben CONECTAR (accept/connect de su tipo de socket) y cerrar; todo lo demás vive aquí.
//
// MISMA arquitectura que el online (AUDIT_SF_MULTIPLAYER.md §3): relay puro con autoridad
// del RECEPTOR — cada teléfono simula a SU peleador y viajan los MISMOS mensajes JSON
// (SfNetMsg) que con MultiplayerSF/. El HOST hace de "server" local: agrega la selección/
// revancha del invitado y GENERA los mensajes que en online manda el relay (OPPONENT_JOINED,
// CHARACTERS_SELECTED, MAP_SELECTED, FIGHT_START tras el countdown, REMATCH_ACCEPTED).
//
// CONEXIÓN VERIFICADA (handshake): el invitado manda BT_HELLO al conectar y el host contesta
// BT_WELCOME (nombres históricos del transporte BT; aplican igual en LAN) — ROOM_JOINED/
// OPPONENT_JOINED solo se entregan con datos fluyendo en AMBOS sentidos. KEEPALIVE de 10 s:
// si una escritura falla se cierra el socket para destrabar el readLoop YA (abandono en
// segundos). SIN foreground service: la conexión vive con la Activity (close() al salir).

abstract class SfStreamPeer : SfLocalPeer() {

    protected var listener: SfNetTransport.Listener? = null
    @Volatile protected var running = false
    /** Mensaje del invitado cuando el host nunca contestó el handshake (reintentable). */
    protected abstract val handshakeFailMessage: String

    /** Cierra SOLO el socket del peer actual (debe destrabar el readLoop). */
    protected abstract fun closePeerSocket()

    /** Cierra el resto del transporte (server socket, discovery…). */
    protected abstract fun closeTransport()

    @Volatile private var out: OutputStream? = null

    // 🆕 (2026-07-26) TODAS las escrituras al socket van por ESTE hilo. CAUSA REAL del "muere al
    // elegir peleador": `selectCharacter`/`sendPlayerState`/etc. se llamaban desde el HILO PRINCIPAL
    // (UI) y una escritura de red en Main lanza NetworkOnMainThreadException → sendRaw la atrapaba y
    // CERRABA el socket. (Los sockets Bluetooth están EXENTOS de esa regla → por eso BT sí servía;
    // TCP no.) Un executor de UN hilo lo mueve fuera de Main Y serializa las escrituras.
    private val writeExecutor: ExecutorService =
        Executors.newSingleThreadExecutor { r -> Thread(r, "SfPeerWrite").apply { isDaemon = true } }

    private var heartbeatTimer: Timer? = null

    // ══════════════════════ sesión con un peer conectado ══════════════════════

    /**
     * Corre la SESIÓN con un peer ya conectado (BLOQUEA hasta perderlo): resetea la "sala"
     * local (incl. char1 — un rival nuevo no debe disparar CHARACTERS_SELECTED viejo),
     * arranca el keepalive y, si somos INVITADO, inicia el handshake con su watchdog.
     * El host que la llama en loop puede volver a accept() al regresar.
     */
    protected fun runPeerSession(input: InputStream, output: OutputStream) {
        out = output
        beginPeerSession()
        startHeartbeat()
        // 🆕 (2026-07-25) Watchdog de handshake en AMBOS roles: si el saludo no se completa en
        // HANDSHAKE_TIMEOUT_MS se cierra el socket. Antes SOLO el invitado lo tenía; sin el del
        // HOST, un enlace TCP asimétrico (HELLO llega pero WELCOME no vuelve) dejaba al host en una
        // sesión a medio abrir (LAN "conecta pero nunca empieza"). Al cerrar, el host re-acepta.
        startHandshakeWatchdog(output)
        readLoop(input)
    }

    /** Si el handshake no se completa a tiempo, se cierra el socket (conexión NO verificada). */
    private fun startHandshakeWatchdog(output: OutputStream) {
        Thread({
            runCatching { Thread.sleep(HANDSHAKE_TIMEOUT_MS) }
            if (running && out === output && !handshaken) {
                Log.w(SF_NET_TAG, "handshake sin completar en ${HANDSHAKE_TIMEOUT_MS}ms → cerrando socket")
                runCatching { output.close() } // destraba solo la sesión que inició este temporizador
            }
        }, "SfPeerHandshake").start()
    }

    private fun startHeartbeat() {
        heartbeatTimer?.cancel()
        heartbeatTimer = Timer(true).also { t ->
            t.schedule(
                object : TimerTask() {
                    override fun run() { sendRaw(mapOf("type" to "HEARTBEAT")) }
                },
                HEARTBEAT_FIRST_MS, HEARTBEAT_MS,
            )
        }
    }

    /** Lee líneas JSON hasta que el peer se desconecta. Corre en el hilo del transporte. */
    private fun readLoop(input: InputStream) {
        try {
            val reader = BufferedReader(InputStreamReader(input))
            while (running) {
                val line = reader.readLine()
                if (line == null) {
                    Log.w(SF_NET_TAG, "readLoop: EOF (el peer cerró la conexión)")
                    break
                }
                if (line.isBlank()) continue
                runCatching { PowJson.decodeFromString<SfNetMsg>(line) }.getOrNull()?.let(::receive)
            }
        } catch (t: Throwable) {
            // caída del socket → abajo se notifica según el estado del handshake
            Log.w(SF_NET_TAG, "readLoop: excepción de lectura (${t.javaClass.simpleName}: ${t.message})")
        }
        heartbeatTimer?.cancel()
        heartbeatTimer = null
        out = null
        val wasConnected = endPeerSession()
        if (running) {
            when {
                // Con handshake COMPLETO, como en online: el VM decide (pelea → victoria por
                // abandono; antesala del host → volver a esperar; invitado → salir de la sala).
                wasConnected -> deliver(SfNetMsg(type = "OPPONENT_DISCONNECTED", winner = "abandon"))
                // Invitado SIN handshake: la conexión nunca se verificó → error reintentable
                // (la UI muestra REINTENTAR; jamás se da la sala por buena).
                !isHostRole -> listener?.onFailure(handshakeFailMessage)
                // Host sin handshake: el intento murió a medias; se sigue aceptando.
                else -> Unit
            }
        }
    }

    override fun afterCountdown(start: () -> Unit) {
        Thread({
            Thread.sleep(COUNTDOWN_MS.toLong())
            if (running) start()
        }, "SfPeerCountdown").start()
    }

    override fun close() {
        running = false
        heartbeatTimer?.cancel()
        heartbeatTimer = null
        runCatching { closePeerSocket() }
        out = null
        runCatching { closeTransport() }
        runCatching { writeExecutor.shutdownNow() } // 🆕 detiene el hilo de escritura
        listener = null
    }

    // ══════════════════════════ internos ══════════════════════════

    /**
     * Encola una línea JSON al peer. La escritura REAL corre SIEMPRE en [writeExecutor] (nunca en
     * el hilo que llama), por dos razones: (1) evita NetworkOnMainThreadException cuando el VM manda
     * desde Main (selectCharacter/sendPlayerState/…), que era lo que CERRABA el socket al elegir
     * peleador; (2) serializa las escrituras. Si la escritura falla, el enlace murió → se cierra el
     * socket para destrabar el readLoop (quien notifica).
     */
    override fun sendRaw(payload: Map<String, Any?>) {
        val output = out ?: return
        // El JSON se serializa en el hilo que llama (no es red); la escritura va al executor.
        val line = jsonOf(payload) + "\n"
        val type = payload["type"]
        // execute puede lanzar RejectedExecutionException si el executor ya se apagó (tras close()).
        runCatching {
            writeExecutor.execute {
                val result = runCatching {
                    if (out === output) {
                        output.write(line.toByteArray())
                        output.flush()
                    }
                }
                if (result.isFailure) {
                    val ex = result.exceptionOrNull()
                    Log.w(SF_NET_TAG, "escritura falló ($type) → enlace muerto: ${ex?.javaClass?.simpleName}: ${ex?.message}")
                    runCatching { output.close() }
                }
            }
        }
    }

    override fun deliver(msg: SfNetMsg) {
        listener?.onMessage(msg)
    }

    protected companion object {
        const val SF_NET_TAG = "SF-NET"
    }
}
