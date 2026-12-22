package ovh.gabrielhuav.pow.features.map_exterior.ui.iso

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import ovh.gabrielhuav.pow.domain.models.map.NpcType

class IsoPersonSkinTest {

    private val ids = (0 until 20_000).map { "npc_$it" }

    @Test
    fun ningunPeatonSeDibujaComoPrankedy() {
        assertFalse(ids.any { isoSkinFor(NpcType.PERSON, it) == PRANKEDY_SKIN })
    }

    @Test
    fun elParamedicoSigueSiendoRaroYElRestoSeRepartePorId() {
        val skins = ids.map(::personSkin)
        val paramedicos = skins.count { it == "NPC/Iso/paramedico" }
        assertTrue(paramedicos in 1..ids.size / 12, "paramédicos: $paramedicos de ${ids.size}")
        assertEquals(10, skins.toSet().size, "9 peatones y el paramédico")
    }
}
