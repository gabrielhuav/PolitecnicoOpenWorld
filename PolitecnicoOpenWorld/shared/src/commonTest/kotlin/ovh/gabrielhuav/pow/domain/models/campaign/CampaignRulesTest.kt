package ovh.gabrielhuav.pow.domain.models.campaign

import ovh.gabrielhuav.pow.domain.models.campaign.mission1.Mission1
import ovh.gabrielhuav.pow.domain.models.campaign.mission2.Mission2
import ovh.gabrielhuav.pow.domain.models.campaign.mission3.Mission3
import ovh.gabrielhuav.pow.domain.models.campaign.side.SideMissions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CampaignRulesTest {

    @Test
    fun laPartidaNuevaYLaEscoltaGuardadaArmanLaEscolta() {
        assertTrue(CampaignRules.armsMission1Escort(MissionCatalog.first.id))
        assertTrue(CampaignRules.armsMission1Escort(MissionCatalog.ESCOLTAR_PRANKEDY.id))
    }

    @Test
    fun ningunOtroObjetivoDeLaCampaniaArmaLaEscolta() {
        val todos = Mission1.objectives + Mission2.objectives + Mission3.objectives + SideMissions.objectives
        val arman = todos.map { it.id }.filter { CampaignRules.armsMission1Escort(it) }
        assertEquals(listOf("ir_encb", "escoltar_prankedy"), arman)
    }

    @Test
    fun sinObjetivoNoSeArmaLaEscolta() {
        assertFalse(CampaignRules.armsMission1Escort(null))
    }
}
