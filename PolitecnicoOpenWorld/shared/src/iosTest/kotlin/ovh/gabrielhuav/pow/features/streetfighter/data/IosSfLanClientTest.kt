package ovh.gabrielhuav.pow.features.streetfighter.data

import io.ktor.network.selector.SelectorManager
import io.ktor.network.sockets.aSocket
import io.ktor.network.sockets.openReadChannel
import io.ktor.network.sockets.port
import io.ktor.network.sockets.openWriteChannel
import io.ktor.utils.io.readLine
import io.ktor.utils.io.writeStringUtf8
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import ovh.gabrielhuav.pow.data.json.PowJson
import kotlin.test.Test
import kotlin.test.assertEquals

class IosSfLanClientTest {
    private class Events : SfNetTransport.Listener {
        private val messages = Channel<SfNetMsg>(Channel.UNLIMITED)
        override fun onOpen() = Unit
        override fun onMessage(msg: SfNetMsg) { messages.trySend(msg) }
        override fun onClosed() { messages.close() }
        override fun onFailure(reason: String) { messages.close(IllegalStateException(reason)) }

        suspend fun next(type: String): SfNetMsg = withTimeout(8000) {
            messages.receive().also { assertEquals(type, it.type) }
        }
    }

    @Test
    fun dosClientesIosIntercambianRondaYRevanchaPorTcp() = runBlocking {
        val host = IosSfLanClient(port = 0, bindAddress = "127.0.0.1")
        val local = Events()
        val remote = Events()
        try {
            host.startHost(local)
            assertEquals("LAN", local.next("ROOM_CREATED").code)
            val port = checkNotNull(host.listeningPort)
            val guest = IosSfLanClient(port)
            try {
                guest.connectToHost("127.0.0.1", remote)
                remote.next("BT_HANDSHAKE")
                assertEquals(2, remote.next("ROOM_JOINED").playerIndex)
                local.next("OPPONENT_JOINED")
                host.selectCharacter("ROBOT")
                guest.selectCharacter("PRANKEDY")
                assertEquals("PRANKEDY", local.next("CHARACTERS_SELECTED").char2)
                assertEquals("ROBOT", remote.next("CHARACTERS_SELECTED").char1)
                host.selectMap("fondo_escom_anim.webp")
                assertEquals(local.next("MAP_SELECTED"), remote.next("MAP_SELECTED"))
                local.next("FIGHT_START")
                remote.next("FIGHT_START")
                host.sendReady()
                guest.sendReady()
                local.next("PLAYER_READY")
                remote.next("PLAYER_READY")
                guest.sendDamage(8, "MEDIUM", "PUNCH")
                assertEquals(8, local.next("PLAYER_DAMAGE").damage)
                host.sendPlayerState(10f, 1f, "IDLE", 2, 1, 150, 91, emptyList(), 3, listOf("land"))
                val snapshot = remote.next("OPPONENT_STATE")
                assertEquals(91, snapshot.timer)
                assertEquals(listOf("land"), snapshot.audio)
                host.sendRoundEnded("p1", "PERFECT")
                assertEquals(local.next("ROUND_ENDED"), remote.next("ROUND_ENDED"))
                guest.sendMatchEnded("p2")
                assertEquals(local.next("MATCH_ENDED"), remote.next("MATCH_ENDED"))
                host.requestRematch()
                remote.next("REMATCH_REQUESTED")
                guest.requestRematch()
                local.next("REMATCH_REQUESTED")
                local.next("REMATCH_ACCEPTED")
                remote.next("REMATCH_ACCEPTED")
            } finally {
                guest.close()
            }
            assertEquals("abandon", local.next("OPPONENT_DISCONNECTED").winner)

            // El mismo anfitrión acepta a otro invitado que habla el protocolo de Android por líneas.
            val selector = SelectorManager(Dispatchers.Default)
            try {
                withTimeout(8000) {
                    val socket = aSocket(selector).tcp().connect("127.0.0.1", port)
                    try {
                        val input = socket.openReadChannel()
                        val output = socket.openWriteChannel(autoFlush = true)
                        output.writeStringUtf8("{\"type\":\"BT_HELLO\"}\n")
                        assertEquals("BT_WELCOME", PowJson.decodeFromString<SfNetMsg>(checkNotNull(input.readLine())).type)
                        local.next("OPPONENT_JOINED")
                        host.selectCharacter("ESCOMBOY")
                        output.writeStringUtf8("{\"type\":\"SELECT_CHARACTER\",\"character\":\"ROBOT\"}\n")
                        val roster = PowJson.decodeFromString<SfNetMsg>(checkNotNull(input.readLine()))
                        assertEquals(SfNetMsg(type = "CHARACTERS_SELECTED", char1 = "ESCOMBOY", char2 = "ROBOT"), roster)
                        assertEquals(roster, local.next("CHARACTERS_SELECTED"))
                    } finally {
                        socket.close()
                    }
                }
            } finally {
                selector.close()
            }
        } finally {
            host.close()
        }
    }

    @Test
    fun elInvitadoHablaElProtocoloDelAndroidPublicado() = runBlocking {
        val selector = SelectorManager(Dispatchers.Default)
        val server = aSocket(selector).tcp().bind("127.0.0.1", 0) { reuseAddress = true }
        val guest = IosSfLanClient(server.port)
        val events = Events()
        try {
            guest.connectToHost("127.0.0.1", events)
            withTimeout(8000) {
                val socket = server.accept()
                try {
                    val input = socket.openReadChannel()
                    val output = socket.openWriteChannel(autoFlush = true)
                    suspend fun message() = PowJson.decodeFromString<SfNetMsg>(checkNotNull(input.readLine()))
                    assertEquals("BT_HELLO", message().type)
                    // TCP puede cortar una línea y agrupar las siguientes en la misma lectura.
                    output.writeStringUtf8("{\"type\":\"BT_WEL")
                    output.writeStringUtf8("COME\"}\n{\"type\":\"HEARTBEAT\"}\n")
                    events.next("BT_HANDSHAKE")
                    events.next("ROOM_JOINED")
                    guest.selectCharacter("ESCOMBOY")
                    assertEquals(SfNetMsg(type = "SELECT_CHARACTER", character = "ESCOMBOY"), message())
                    output.writeStringUtf8("{\"type\":\"PLAYER_STATE\",\"x\":14,\"hp\":98}\n")
                    val remote = events.next("OPPONENT_STATE")
                    assertEquals(14f, remote.x)
                    assertEquals(98, remote.hp)
                } finally {
                    socket.close()
                }
            }
        } finally {
            guest.close()
            server.close()
            selector.close()
        }
    }
}
