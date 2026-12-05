package ovh.gabrielhuav.pow.features.streetfighter.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFighterId
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFighterState

class SfFighterScaleTest {
    @Test
    fun `los peleadores calibrados conservan el zoom con cualquier altura de pose`() {
        listOf(
            SfFighterId.TITAN_BIENESTAR, SfFighterId.ALEBRIJE_ESPIRITUAL,
            SfFighterId.CUAUHTLI, SfFighterId.MILITAR_FUTURISTA, SfFighterId.ESPIA_ASIATICA, SfFighterId.CEO, SfFighterId.INFECCION_BIOMEDICA, SfFighterId.GUERRERO_MICTLAN,
        ).forEach { id ->
            SfFighterState.entries.forEach { state ->
                listOf(40, 65, 80, 100, 140, 180).forEach { height ->
                    assertEquals(1f, fighterContentScale(id, state, height, false))
                    assertEquals(1f, fighterContentScale(id, state, height, true))
                }
            }
        }
    }

    @Test
    fun `los atlas anteriores conservan su ajuste de escala`() {
        assertEquals(1.25f, fighterContentScale(SfFighterId.ESCOMBOY, SfFighterState.IDLE, 65, false))
        assertEquals(1f, fighterContentScale(SfFighterId.ESCOMBOY, SfFighterState.CROUCH, 65, false))
        assertEquals(1f, fighterContentScale(SfFighterId.ESCOMBOY, SfFighterState.IDLE, 140, true))
    }
}
