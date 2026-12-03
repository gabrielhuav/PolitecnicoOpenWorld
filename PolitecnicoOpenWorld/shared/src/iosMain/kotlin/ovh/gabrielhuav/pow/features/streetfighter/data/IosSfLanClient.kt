package ovh.gabrielhuav.pow.features.streetfighter.data

import io.ktor.network.selector.SelectorManager
import io.ktor.network.sockets.ServerSocket
import io.ktor.network.sockets.Socket
import io.ktor.network.sockets.aSocket
import io.ktor.network.sockets.openReadChannel
import io.ktor.network.sockets.openWriteChannel
import io.ktor.network.sockets.port
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readLineStrict
import io.ktor.utils.io.writeStringUtf8
import kotlinx.cinterop.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import ovh.gabrielhuav.pow.data.json.PowJson
import ovh.gabrielhuav.pow.data.json.jsonOf
import platform.darwin.freeifaddrs
import platform.darwin.getifaddrs
import platform.darwin.ifaddrs
import platform.posix.AF_INET
import platform.posix.IFF_UP
import platform.posix.NI_NUMERICHOST
import platform.posix.getnameinfo
import kotlin.concurrent.Volatile

/** Un anfitrión o invitado por instancia. La sala acepta otro rival tras una desconexión. */
class IosSfLanClient internal constructor(
    private val port: Int,
    private val bindAddress: String = "0.0.0.0",
) : SfLocalPeer() {
    constructor() : this(47645)

    override val roomCode = "LAN"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var listener: SfNetTransport.Listener? = null
    @Volatile private var listening: ServerSocket? = null
    internal val listeningPort: Int? get() = listening?.port
    @Volatile private var peer: Peer? = null

    private class Peer(val socket: Socket) {
        val outbound = Channel<String>(128)
    }

    fun startHost(listener: SfNetTransport.Listener) = start(listener, true) { selector ->
        val server = aSocket(selector).tcp().bind(bindAddress, port) { reuseAddress = true }
        try {
            listening = server
            currentCoroutineContext().ensureActive()
            listener.onOpen()
            deliver(SfNetMsg(type = "ROOM_CREATED", code = roomCode, playerIndex = 1))
            while (currentCoroutineContext().isActive) play(server.accept())
        } finally {
            listening = null
            server.close()
        }
    }

    fun connectToHost(address: String, listener: SfNetTransport.Listener) = start(listener, false) { selector ->
        val socket = connect(selector, address.trim())
        listener.onOpen()
        play(socket)
    }

    private fun start(listener: SfNetTransport.Listener, host: Boolean, work: suspend (SelectorManager) -> Unit) {
        check(this.listener == null) { "La conexión LAN ya se inició" }
        this.listener = listener
        isHostRole = host
        scope.launch {
            val selector = SelectorManager(Dispatchers.Default)
            try {
                work(selector)
            } catch (e: Exception) {
                ensureActive()
                listener.onFailure(e.message ?: "Red local")
            } finally {
                selector.close()
            }
        }
    }

    private suspend fun connect(selector: SelectorManager, address: String): Socket {
        repeat(3) { attempt ->
            try {
                return withTimeout(4000) {
                    aSocket(selector).tcp().connect(address, port) { keepAlive = true }
                }
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                if (attempt == 2) throw e
                delay(1000)
            }
        }
        error("Sin conexión LAN")
    }

    private suspend fun play(socket: Socket) {
        val current = Peer(socket)
        peer = current
        try {
            coroutineScope {
                val input = socket.openReadChannel()
                val output = socket.openWriteChannel(autoFlush = true)
                launch {
                    for (line in current.outbound) output.writeStringUtf8(line)
                }
                beginPeerSession()
                val connected = withTimeout(HANDSHAKE_TIMEOUT_MS) {
                    while (!handshaken && readMessage(input)) { /* espera al saludo del rival */ }
                    handshaken
                }
                if (connected) {
                    launch {
                        delay(HEARTBEAT_FIRST_MS)
                        while (isActive) {
                            sendRaw(mapOf("type" to "HEARTBEAT"))
                            delay(HEARTBEAT_MS)
                        }
                    }
                    while (withTimeout(20000) { readMessage(input) }) { /* datos o latidos */ }
                }
                coroutineContext.cancelChildren()
            }
        } catch (e: Exception) {
            // Un cierre remoto o un timeout termina esta sesión. El anfitrión puede volver a aceptar.
            currentCoroutineContext().ensureActive()
        } finally {
            peer = null
            current.outbound.cancel()
            socket.close()
            val wasConnected = endPeerSession()
            if (scope.isActive) {
                if (wasConnected) deliver(SfNetMsg(type = "OPPONENT_DISCONNECTED", winner = "abandon"))
                else if (!isHostRole) listener?.onFailure("El anfitrión no respondió al saludo LAN")
            }
        }
    }

    private suspend fun readMessage(input: ByteReadChannel): Boolean {
        val line = input.readLineStrict(limit = 65536) ?: return false
        runCatching { PowJson.decodeFromString<SfNetMsg>(line) }.getOrNull()?.let(::receive)
        return true
    }

    override fun deliver(msg: SfNetMsg) {
        if (scope.isActive) listener?.onMessage(msg)
    }

    override fun sendRaw(payload: Map<String, Any?>) {
        val current = peer ?: return
        // Un único escritor conserva el orden de las rondas, daño y posiciones.
        if (current.outbound.trySend(jsonOf(payload) + "\n").isFailure) current.socket.close()
    }

    override fun afterCountdown(start: () -> Unit) {
        scope.launch { delay(COUNTDOWN_MS.toLong()); start() }
    }

    override fun close() {
        scope.cancel()
        listening?.close()
        peer?.socket?.close()
    }

    companion object {
        /** IPv4 de interfaces Wi-Fi, Ethernet o de un punto de acceso, en orden de preferencia. */
        @OptIn(ExperimentalForeignApi::class)
        fun localIpAddresses(): List<String> = memScoped {
            val first = alloc<CPointerVar<ifaddrs>>()
            if (getifaddrs(first.ptr) != 0) return@memScoped emptyList()
            try {
                val result = mutableListOf<Pair<String, String>>()
                val host = allocArray<ByteVar>(64)
                var next = first.value
                while (next != null) {
                    val item = next.pointed
                    next = item.ifa_next
                    val addr = item.ifa_addr ?: continue
                    val name = item.ifa_name?.toKString() ?: continue
                    if (!(name.startsWith("en") || name.startsWith("bridge"))) continue
                    if (item.ifa_flags.toInt() and IFF_UP == 0 || addr.pointed.sa_family.toInt() != AF_INET) continue
                    if (getnameinfo(addr, addr.pointed.sa_len.toUInt(), host, 64u, null, 0u, NI_NUMERICHOST) == 0) {
                        result += name to host.toKString()
                    }
                }
                result.sortedBy { it.first != "en0" }.map { it.second }.distinct()
            } finally {
                freeifaddrs(first.value)
            }
        }
    }
}
