package ovh.gabrielhuav.pow.features.streetfighter.data

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.client.request.get
import io.ktor.http.isSuccess
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.encodeToJsonElement
import ovh.gabrielhuav.pow.data.json.PowJson
import ovh.gabrielhuav.pow.data.json.jsonOf
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

// Cliente WebSocket del MULTIJUGADOR 1v1 del modo pelea (servidor MultiplayerSF/ en Render).
// RELAY PURO: cada cliente simula a SU peleador; aquí solo viajan mensajes JSON.
// El VM lleva los mensajes del socket al hilo del juego.

/** Mensaje del cliente o del servidor. Los campos opcionales permiten mezclar versiones. */
@Serializable
data class SfNetMsg(
    val type: String? = null,
    val code: String? = null,
    val playerIndex: Int? = null,
    val character: String? = null,
    val char1: String? = null,
    val char2: String? = null,
    val map: String? = null,
    val countdownMs: Int? = null,
    val message: String? = null,
    val winner: String? = null,
    // 🆕 (2026-07-25) GRADO de la ronda (ROUND_ENDED): SfRoundOutcome.name (PERFECT/COMBO/SUPER/TIME).
    val outcome: String? = null,
    // Estado del peleador (PLAYER_STATE / OPPONENT_STATE)
    val x: Float? = null,
    val y: Float? = null,
    val state: String? = null,       // SfFighterState.name
    val frame: Int? = null,
    val dir: Int? = null,            // +1 derecha / -1 izquierda
    val hp: Int? = null,
    // 🆕 (2026-07-21) MEDIDOR DE SÚPER del rival (0..SUPER_METER_MAX). Sin esto la barra
    // dorada del oponente se veía siempre vacía en línea. Es OPCIONAL: un cliente viejo no
    // lo manda y el receptor conserva el valor que ya tenía.
    val meter: Int? = null,
    // 🆕 (2026-07-26) AUDIO SINCRONIZADO: claves de los clips de VOZ que el emisor acaba de
    // reproducir, para que su rival oiga EXACTAMENTE lo mismo (antes cada quien solo oía a su
    // propio peleador). Solo viajan las voces de los packs, porque se eligen con `.random()`:
    // si cada teléfono sorteara por su cuenta, ambos oirían un clip DISTINTO del mismo evento.
    // Los SFX DETERMINISTAS (whoosh del golpe, aterrizaje, impacto) NO viajan — el receptor los
    // deriva del `state` del snapshot, que ya viene. Opcional: un cliente viejo no lo manda.
    val audio: List<String>? = null,
    // 🆕 SINCRONÍA DEL TIMER: solo lo manda el HOST (autoridad del reloj); el invitado lo adopta
    val timer: Int? = null,
    val fireballs: List<SfNetFireball>? = null,
    // Daño (PLAYER_DAMAGE)
    val damage: Int? = null,
    val strength: String? = null,    // SfAttackStrength.name
    val atkType: String? = null,     // SfAttackType.name
    // 🆕 (2026-07-26) SEÑALIZACIÓN WebRTC (SIGNAL_OFFER / SIGNAL_ANSWER / SIGNAL_ICE). El
    // servidor los reenvía CIEGO al otro jugador de la sala: solo hace de cupido para que los
    // dos teléfonos abran una conexión DIRECTA. Nada de esto toca el gameplay — si la conexión
    // directa no se logra, la pelea sigue por el relay de siempre.
    val sdp: String? = null,             // oferta/respuesta (SDP)
    val candidate: String? = null,       // candidato ICE
    val sdpMid: String? = null,          // pista a la que pertenece el candidato
    val sdpMLineIndex: Int? = null,      // índice de la línea m= del candidato
    // Sala pública + resumen de partidas
    val position: Int? = null,       // QUEUED: lugar en la lista de espera
    val rooms: List<SfRoomSummary>? = null,
    val queue: Int? = null,          // jugadores esperando sala pública
)

// ⚠️ TODOS los campos con DEFAULT a proposito (Fase 3): kotlinx.serialization LANZA
// EXCEPCION si el JSON no trae un campo sin default, mientras que Gson lo dejaba en
// null/0. Como esto llega de la RED (o de assets), un emisor viejo o un mensaje
// incompleto CRASHEARIA la app en vez de degradar. No quites los defaults.
@Serializable
data class SfNetFireball(
    val x: Float = 0f,
    val y: Float = 0f,
    val dir: Int = 1,
    val strength: String = "",
    val state: String = "",          // SfFireballState.name
    val frame: Int = 0,
)

/**
 * Construye el snapshot de pelea con los modelos ya convertidos al árbol JSON.
 *
 * `jsonOf` acepta listas heterogéneas, pero deliberadamente no intenta serializar modelos Kotlin
 * por reflexión (eso no existe en iOS). Por eso [SfNetFireball], aunque sea `@Serializable`, debe
 * entrar como [kotlinx.serialization.json.JsonElement]. Mantenerlo aquí evita que relay, WebRTC y
 * los transportes locales vuelvan a divergir.
 */
@Suppress("LongParameterList")
internal fun sfPlayerStatePayload(
    x: Float,
    y: Float,
    state: String,
    frame: Int,
    dir: Int,
    hp: Int,
    timer: Int?,
    fireballs: List<SfNetFireball>,
    meter: Int,
    audio: List<String>,
): Map<String, Any?> = mapOf(
    "type" to "PLAYER_STATE", "x" to x, "y" to y, "state" to state,
    "frame" to frame, "dir" to dir, "hp" to hp, "timer" to timer,
    "fireballs" to PowJson.encodeToJsonElement(fireballs), "meter" to meter,
    // Vacío → null → `jsonOf` lo filtra: no engorda el snapshot de ~15 Hz.
    "audio" to audio.ifEmpty { null },
)

// 🍏 Fase 4: transporte por **Ktor** (antes OkHttp). Ktor es multiplataforma — el motor es OkHttp
// en Android y Darwin en iOS — así que esta clase ya puede viajar a `:shared` cuando se migre el
// modo pelea (Fase 5). El PROTOCOLO no cambia ni un byte.
class SfMatchClient : SfNetTransport {

    private val alcance = CoroutineScope(SupervisorJob())
    private val http = HttpClient {
        install(WebSockets) {
            // Mantiene vivo el WS (Render free duerme sin tráfico). Era `pingInterval(20 s)`.
            pingIntervalMillis = 20_000L
        }
    }
    // El selector, los golpes y los snapshots deben salir en el mismo orden que los emite el motor.
    private val outgoing = Channel<String>(capacity = 128)

    fun connect(wsUrl: String, listener: SfNetTransport.Listener) {
        alcance.launch {
            try {
                val socket = http.webSocketSession(wsUrl)
                coroutineScope {
                    val writer = launch {
                        for (text in outgoing) socket.send(Frame.Text(text))
                        socket.close()
                    }
                    val heartbeat = launch {
                        while (isActive) {
                            delay(45_000L)
                            send(mapOf("type" to "HEARTBEAT"))
                        }
                    }
                    try {
                        listener.onOpen()
                        socket.incoming.consumeEach { frame ->
                            if (frame is Frame.Text) {
                                val message = runCatching { PowJson.decodeFromString<SfNetMsg>(frame.readText()) }
                                    .getOrNull()
                                if (message != null) listener.onMessage(message)
                            }
                        }
                    } finally {
                        writer.cancel()
                        heartbeat.cancel()
                    }
                }
                listener.onClosed()
            } catch (cancelled: CancellationException) {
                listener.onClosed()
                throw cancelled
            } catch (error: Exception) {
                listener.onFailure(error.message ?: "Conexión perdida")
            } finally {
                outgoing.cancel()
                http.close()
                alcance.cancel()
            }
        }
    }

    private fun send(payload: Map<String, Any?>) {
        val result = outgoing.trySend(jsonOf(payload))
        if (result.isFailure && !result.isClosed) {
            outgoing.close(IllegalStateException("La conexión no alcanza a enviar el estado de la pelea"))
        }
    }

    /**
     * 🆕 (2026-07-26) Manda un mensaje de SEÑALIZACIÓN WebRTC al rival de la sala (el server lo
     * reenvía ciego). No es parte de [SfNetTransport] a propósito: solo el transporte ONLINE
     * hace de canal de señalización — en BT/LAN los teléfonos ya están conectados directo.
     */
    fun sendSignal(
        type: String,
        sdp: String? = null,
        candidate: String? = null,
        sdpMid: String? = null,
        sdpMLineIndex: Int? = null,
    ) = send(
        mapOf(
            "type" to type, "sdp" to sdp, "candidate" to candidate,
            "sdpMid" to sdpMid, "sdpMLineIndex" to sdpMLineIndex,
        ),
    )

    override fun createRoom() = send(mapOf("type" to "CREATE_ROOM"))
    override fun joinRoom(code: String) = send(mapOf("type" to "JOIN_ROOM", "code" to code.uppercase()))
    override fun quickMatch() = send(mapOf("type" to "QUICK_MATCH"))
    override fun cancelQueue() = send(mapOf("type" to "CANCEL_QUEUE"))
    override fun listRooms() = send(mapOf("type" to "LIST_ROOMS"))
    override fun leaveRoom() = send(mapOf("type" to "LEAVE_ROOM"))

    // Lobby con APROBACIÓN (estilo AoE2): pedir unirse / responder como host
    override fun requestJoin(code: String) = send(mapOf("type" to "REQUEST_JOIN", "code" to code.uppercase()))
    override fun respondJoin(accept: Boolean) = send(mapOf("type" to "RESPOND_JOIN", "accept" to accept))

    override fun selectCharacter(name: String) = send(mapOf("type" to "SELECT_CHARACTER", "character" to name))
    override fun selectMap(file: String) = send(mapOf("type" to "SELECT_MAP", "map" to file))
    override fun requestRematch() = send(mapOf("type" to "REQUEST_REMATCH"))
    override fun sendReady() = send(mapOf("type" to "PLAYER_READY"))
    override fun sendRoundEnded(winner: String, outcome: String) =
        send(mapOf("type" to "ROUND_ENDED", "winner" to winner, "outcome" to outcome))
    override fun sendMatchEnded(winner: String) = send(mapOf("type" to "MATCH_ENDED", "winner" to winner))

    override fun sendDamage(damage: Int, strength: String, atkType: String) =
        send(mapOf("type" to "PLAYER_DAMAGE", "damage" to damage, "strength" to strength, "atkType" to atkType))

    @Suppress("LongParameterList")
    override fun sendPlayerState(
        x: Float,
        y: Float,
        state: String,
        frame: Int,
        dir: Int,
        hp: Int,
        timer: Int?,
        fireballs: List<SfNetFireball>,
        meter: Int,
        audio: List<String>,
    ) =
        send(
            sfPlayerStatePayload(x, y, state, frame, dir, hp, timer, fireballs, meter, audio),
        )

    override fun close() {
        if (outgoing.close()) {
            // Deja salir LEAVE_ROOM antes del cierre y cancela también un handshake sin respuesta.
            alcance.launch {
                delay(1_000L)
                http.close()
                alcance.cancel()
            }
        }
    }

    companion object {
        /**
         * Despierta el servicio FREE de Render (duerme tras ~15 min sin tráfico y tarda
         * hasta ~1 min en levantar): GET /status con reintentos mientras la sala siga abierta.
         */
        suspend fun warmup(
            wsUrl: String,
            maxSeconds: Int = 90,
            /**
             * 🆕 (2026-07-26) Se llama UNA vez si el primer sondeo falla, o sea si el servicio
             * estaba DORMIDO y toca esperar a que levante. Sirve para explicarle la espera al
             * jugador. Si ya estaba despierto NO se llama: el primer sondeo acierta y no hay
             * nada que avisar.
             */
            onSleeping: () -> Unit = {},
        ): Boolean {
            val statusUrl = wsUrl.replace("wss://", "https://").replace("ws://", "http://")
                .trimEnd('/') + "/status"
            val client = HttpClient {
                install(HttpTimeout) {
                    connectTimeoutMillis = 10_000L
                    requestTimeoutMillis = 10_000L
                }
            }
            return try {
                val started = TimeSource.Monotonic.markNow()
                var notified = false
                while (started.elapsedNow() < maxSeconds.seconds) {
                    val awake = try {
                        client.get(statusUrl).status.isSuccess()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        false
                    }
                    if (awake) return true
                    if (!notified) {
                        notified = true
                        onSleeping()
                    }
                    delay(4_000L)
                }
                false
            } finally {
                client.close()
            }
        }
    }
}
