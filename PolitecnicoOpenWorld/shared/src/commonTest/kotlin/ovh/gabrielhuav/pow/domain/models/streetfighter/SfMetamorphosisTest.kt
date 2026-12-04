package ovh.gabrielhuav.pow.domain.models.streetfighter

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SfMetamorphosisTest {

    private fun fighter(
        id: SfFighterId,
        hp: Int = SfConstants.HEALTH_MAX_HIT_POINTS / 4,
        metamorphosed: Boolean = false,
    ) = SfFighter(
        id = id,
        playerIndex = 0,
        x = 100f,
        direction = SfDirection.RIGHT,
        hitPoints = hp,
        metamorphosed = metamorphosed,
    )

    @Test
    fun removedFormsDoNotActivateOnDefeat() {
        for (round in 1..3) {
            assertNull(SfMetamorphosis.planFor(fighter(SfFighterId.CHARRO_NEGRO, hp = 0), round))
        }
    }

    @Test
    fun `Titan se transforma en Alebrije al quedarse sin vida en cualquier ronda`() {
        for (round in 1..3) {
            assertEquals(
                SfMetamorphosis.Plan(SfFighterState.BONUS_POWER_2, SfFighterId.ALEBRIJE_ESPIRITUAL),
                SfMetamorphosis.planFor(fighter(SfFighterId.TITAN_BIENESTAR, hp = 0), round),
            )
        }
    }

    @Test
    fun `Titan no se transforma con vida ni dos veces`() {
        assertNull(SfMetamorphosis.planFor(fighter(SfFighterId.TITAN_BIENESTAR, hp = 1), 1))
        assertNull(SfMetamorphosis.planFor(fighter(SfFighterId.TITAN_BIENESTAR, hp = 0, metamorphosed = true), 2))
        assertNull(SfMetamorphosis.planFor(fighter(SfFighterId.ALEBRIJE_ESPIRITUAL, hp = 0), 2))
    }

    @Test
    fun `Espia se transforma en CEO al quedarse sin vida, una sola vez`() {
        for (round in 1..3) {
            assertEquals(
                SfMetamorphosis.Plan(SfFighterState.BONUS_POWER_2, SfFighterId.CEO),
                SfMetamorphosis.planFor(fighter(SfFighterId.ESPIA_ASIATICA, hp = 0), round),
            )
        }
        assertNull(SfMetamorphosis.planFor(fighter(SfFighterId.ESPIA_ASIATICA, hp = 1), 1))
        assertNull(SfMetamorphosis.planFor(fighter(SfFighterId.ESPIA_ASIATICA, hp = 0, metamorphosed = true), 2))
        assertNull(SfMetamorphosis.planFor(fighter(SfFighterId.CEO, hp = 0), 2))
    }

    @Test
    fun `Militar se transforma en Infeccion al quedarse sin vida, una sola vez`() {
        for (round in 1..3) {
            assertEquals(
                SfMetamorphosis.Plan(SfFighterState.BONUS_POWER_2, SfFighterId.INFECCION_BIOMEDICA),
                SfMetamorphosis.planFor(fighter(SfFighterId.MILITAR_FUTURISTA, hp = 0), round),
            )
        }
        assertNull(SfMetamorphosis.planFor(fighter(SfFighterId.MILITAR_FUTURISTA, hp = 1), 1))
        assertNull(SfMetamorphosis.planFor(fighter(SfFighterId.MILITAR_FUTURISTA, hp = 0, metamorphosed = true), 2))
        assertNull(SfMetamorphosis.planFor(fighter(SfFighterId.INFECCION_BIOMEDICA, hp = 0), 2))
    }

    @Test
    fun `Cuauhtli se transforma en Guerrero Mictlan al quedarse sin vida, una sola vez`() {
        for (round in 1..3) {
            assertEquals(
                SfMetamorphosis.Plan(SfFighterState.BONUS_POWER_2, SfFighterId.GUERRERO_MICTLAN),
                SfMetamorphosis.planFor(fighter(SfFighterId.CUAUHTLI, hp = 0), round),
            )
        }
        assertNull(SfMetamorphosis.planFor(fighter(SfFighterId.CUAUHTLI, hp = 1), 1))
        assertNull(SfMetamorphosis.planFor(fighter(SfFighterId.CUAUHTLI, hp = 0, metamorphosed = true), 2))
        assertNull(SfMetamorphosis.planFor(fighter(SfFighterId.GUERRERO_MICTLAN, hp = 0), 2))
    }

    @Test
    fun `Presidenta vuelve a metamorfosearse en Yoalli`() {
        assertEquals(
            SfMetamorphosis.Plan(SfFighterState.BONUS_POWER_11, SfFighterId.YOALLI_EHECATL),
            SfMetamorphosis.planFor(fighter(SfFighterId.LA_PRESIDENTA), roundNumber = 2),
        )
    }

    @Test
    fun `Yoalli conserva su metamorfosis en Presidenta`() {
        assertEquals(
            SfMetamorphosis.Plan(SfFighterState.BONUS_POWER_10, SfFighterId.LA_PRESIDENTA),
            SfMetamorphosis.planFor(fighter(SfFighterId.YOALLI_EHECATL), roundNumber = 2),
        )
    }

    @Test
    fun `no transforma con mas de un cuarto de vida ni fuera de ronda dos ni dos veces`() {
        val presidenta = fighter(SfFighterId.LA_PRESIDENTA)
        assertNull(SfMetamorphosis.planFor(presidenta.copy(hitPoints = 51), roundNumber = 2))
        assertNull(SfMetamorphosis.planFor(presidenta, roundNumber = 1))
        assertNull(SfMetamorphosis.planFor(presidenta, roundNumber = 3))
        assertNull(SfMetamorphosis.planFor(presidenta.copy(metamorphosed = true), roundNumber = 2))
    }
}
