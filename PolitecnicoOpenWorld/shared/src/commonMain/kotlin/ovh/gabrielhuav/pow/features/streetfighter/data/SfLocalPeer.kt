package ovh.gabrielhuav.pow.features.streetfighter.data

import ovh.gabrielhuav.pow.platform.concurrencia.PowCerrojo
import kotlin.concurrent.Volatile

/** Protocolo de una partida directa. Bluetooth y TCP hablan el mismo JSON por líneas. */
abstract class SfLocalPeer : SfNetTransport {
    protected abstract val roomCode: String
    protected var isHostRole = false
    @Volatile protected var handshaken = false
        private set
    private val lock = PowCerrojo()
    private var session = 0L
    private var hostCharacter: String? = null
    private var guestCharacter: String? = null
    private var hostRematch = false
    private var guestRematch = false

    protected abstract fun sendRaw(payload: Map<String, Any?>)
    protected abstract fun deliver(msg: SfNetMsg)
    protected abstract fun afterCountdown(start: () -> Unit)

    protected fun beginPeerSession() = lock.ejecutar {
        session++
        handshaken = false
        clearChoices()
        if (!isHostRole) {
            deliver(SfNetMsg(type = "BT_HANDSHAKE"))
            sendRaw(mapOf("type" to "BT_HELLO"))
        }
    }

    protected fun endPeerSession(): Boolean = lock.ejecutar {
        session++
        val wasConnected = handshaken
        handshaken = false
        wasConnected
    }

    protected fun receive(msg: SfNetMsg) = lock.ejecutar {
        when (msg.type) {
            "BT_HELLO" -> if (isHostRole && !handshaken) {
                handshaken = true
                sendRaw(mapOf("type" to "BT_WELCOME"))
                deliver(SfNetMsg(type = "OPPONENT_JOINED", playerIndex = 2))
            }
            "BT_WELCOME" -> if (!isHostRole && !handshaken) {
                handshaken = true
                deliver(SfNetMsg(type = "ROOM_JOINED", code = roomCode, playerIndex = 2))
            }
            "HEARTBEAT" -> Unit
            else -> if (handshaken) when (msg.type) {
                "PLAYER_STATE" -> deliver(msg.copy(type = "OPPONENT_STATE"))
                "SELECT_CHARACTER" -> if (isHostRole) {
                    guestCharacter = msg.character
                    publishCharacters()
                }
                "REQUEST_REMATCH" -> if (isHostRole) {
                    guestRematch = true
                    deliver(SfNetMsg(type = "REMATCH_REQUESTED"))
                    publishRematch()
                }
                else -> deliver(msg)
            }
        }
        Unit
    }

    override fun selectCharacter(name: String) = lock.ejecutar {
        if (isHostRole) {
            hostCharacter = name
            publishCharacters()
        } else {
            sendRaw(mapOf("type" to "SELECT_CHARACTER", "character" to name))
        }
    }

    private fun publishCharacters() {
        val first = hostCharacter ?: return
        val second = guestCharacter ?: return
        sendRaw(mapOf("type" to "CHARACTERS_SELECTED", "char1" to first, "char2" to second))
        deliver(SfNetMsg(type = "CHARACTERS_SELECTED", char1 = first, char2 = second))
    }

    override fun selectMap(file: String) = lock.ejecutar {
        if (!isHostRole || !handshaken) return@ejecutar
        val match = session
        sendRaw(mapOf("type" to "MAP_SELECTED", "map" to file, "countdownMs" to COUNTDOWN_MS))
        deliver(SfNetMsg(type = "MAP_SELECTED", map = file, countdownMs = COUNTDOWN_MS))
        afterCountdown {
            lock.ejecutar {
                if (session == match && handshaken) {
                    sendRaw(mapOf("type" to "FIGHT_START"))
                    deliver(SfNetMsg(type = "FIGHT_START"))
                }
            }
        }
    }

    override fun requestRematch() = lock.ejecutar {
        if (isHostRole) {
            hostRematch = true
            sendRaw(mapOf("type" to "REMATCH_REQUESTED"))
            publishRematch()
        } else {
            sendRaw(mapOf("type" to "REQUEST_REMATCH"))
        }
    }

    private fun publishRematch() {
        if (hostRematch && guestRematch) {
            clearChoices()
            sendRaw(mapOf("type" to "REMATCH_ACCEPTED"))
            deliver(SfNetMsg(type = "REMATCH_ACCEPTED"))
        }
    }

    private fun clearChoices() {
        hostCharacter = null
        guestCharacter = null
        hostRematch = false
        guestRematch = false
    }

    override fun sendReady() = sendRaw(mapOf("type" to "PLAYER_READY"))

    override fun sendRoundEnded(winner: String, outcome: String) {
        sendRaw(mapOf("type" to "ROUND_ENDED", "winner" to winner, "outcome" to outcome))
        deliver(SfNetMsg(type = "ROUND_ENDED", winner = winner, outcome = outcome))
    }

    override fun sendMatchEnded(winner: String) {
        sendRaw(mapOf("type" to "MATCH_ENDED", "winner" to winner))
        deliver(SfNetMsg(type = "MATCH_ENDED", winner = winner))
    }

    override fun sendDamage(damage: Int, strength: String, atkType: String) =
        sendRaw(mapOf("type" to "PLAYER_DAMAGE", "damage" to damage, "strength" to strength, "atkType" to atkType))

    override fun sendPlayerState(
        x: Float, y: Float, state: String, frame: Int, dir: Int, hp: Int, timer: Int?,
        fireballs: List<SfNetFireball>, meter: Int, audio: List<String>,
    ) = sendRaw(sfPlayerStatePayload(x, y, state, frame, dir, hp, timer, fireballs, meter, audio))

    // Las salas públicas y su cola pertenecen al relay. En una partida directa se sale cerrando el socket.
    override fun createRoom() = Unit
    override fun joinRoom(code: String) = Unit
    override fun quickMatch() = Unit
    override fun cancelQueue() = Unit
    override fun listRooms() = Unit
    override fun leaveRoom() = Unit
    override fun requestJoin(code: String) = Unit
    override fun respondJoin(accept: Boolean) = Unit

    protected companion object {
        const val COUNTDOWN_MS = 3000
        const val HEARTBEAT_FIRST_MS = 2000L
        const val HEARTBEAT_MS = 4000L
        const val HANDSHAKE_TIMEOUT_MS = 6000L
    }
}
