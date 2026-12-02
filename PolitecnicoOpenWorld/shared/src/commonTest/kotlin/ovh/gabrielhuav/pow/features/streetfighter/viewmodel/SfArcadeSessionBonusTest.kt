package ovh.gabrielhuav.pow.features.streetfighter.viewmodel

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

/** La sesión de arcade guardada recuerda un bonus pendiente SIN romper los guardados viejos. */
class SfArcadeSessionBonusTest {

    @Test
    fun `una sesion guardada sin pendingBonus se carga con valor vacio`() {
        val viejo = """
            {"playerId":"ESCOMBOY","step":5,"total":16,"ladderRivals":["PARAMEDICO_CRUZ_ROJA"],
             "mapFile":null,"playerRoundWins":0,"cpuRoundWins":0,"difficulty":"NORMAL",
             "baseDifficulty":"NORMAL","paused":true}
        """.trimIndent()

        val session = Json.decodeFromString(SfArcadeSession.serializer(), viejo)

        assertEquals("", session.pendingBonus)
        assertEquals(5, session.step)
    }

    @Test
    fun `pendingBonus sobrevive al ida y vuelta`() {
        val session = SfArcadeSession(
            playerId = "ESCOMGIRL",
            step = 5,
            total = 16,
            ladderRivals = listOf("PARAMEDICO_CRUZ_ROJA"),
            mapFile = null,
            playerRoundWins = 0,
            cpuRoundWins = 0,
            difficulty = "NORMAL",
            pendingBonus = "IMPRESORA",
        )

        val raw = Json.encodeToString(SfArcadeSession.serializer(), session)

        assertEquals(session, Json.decodeFromString(SfArcadeSession.serializer(), raw))
    }
}
