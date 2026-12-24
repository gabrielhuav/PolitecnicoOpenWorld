package ovh.gabrielhuav.pow.features.map_exterior.ui.iso

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import ovh.gabrielhuav.pow.domain.models.campaign.mission3.Mission3
import ovh.gabrielhuav.pow.domain.models.campaign.side.SideMissions
import ovh.gabrielhuav.pow.domain.models.map.NpcType
import ovh.gabrielhuav.pow.domain.models.survival.LootKind

class IsoPersonSkinTest {

    private val ids = (0 until 20_000).map { "npc_$it" }

    @Test
    fun ningunPeatonSeDibujaComoPrankedy() {
        assertFalse(ids.any { isoSkinFor(NpcType.PERSON, it) == PRANKEDY_SKIN })
    }

    @Test
    fun prankedyConvertidoTieneSuHojaYNingunOtroInfectadoLaUsa() {
        assertEquals(PRANKEDY_ZOMBIE_SKIN, isoSkinFor(NpcType.ZOMBIE, Mission3.PRANKEDY_ZOMBIE_ID))
        assertFalse(ids.any { isoSkinFor(NpcType.ZOMBIE, it) == PRANKEDY_ZOMBIE_SKIN })
    }

    @Test
    fun losDelCordonSonTodosGranaderosHombresYMujeres() {
        val skins = (0 until Mission3.CORDON_COUNT).map { isoSkinFor(NpcType.POLICE_COP, "${Mission3.GRANADERO_ID_PREFIX}$it") }
        assertEquals(setOf<String?>("POLICE/Iso/granadero_hombre", "POLICE/Iso/granadero_mujer"), skins.toSet())
    }

    @Test
    fun elQueEsperaElBotiquinEsParamedico() {
        assertEquals("NPC/Iso/paramedico", isoSkinFor(NpcType.PERSON, SideMissions.S1_PARAMEDIC_ID))
    }

    @Test
    fun soloQuedaComoCirculoElBotinQueMarcaAlgoQueYaSeVe() {
        assertEquals(
            setOf(LootKind.EDIFICIO, LootKind.COCHE, LootKind.CADAVER),
            LootKind.entries.filter { isoLootAsset(it) == null }.toSet(),
        )
    }

    @Test
    fun elBotiquinSoloSeVeMientrasSeBusca() {
        assertTrue(SideMissions.medkitOnMap(SideMissions.S1_RECOGER.id, objectiveDone = false))
        assertFalse(SideMissions.medkitOnMap(SideMissions.S1_RECOGER.id, objectiveDone = true))
        assertFalse(SideMissions.medkitOnMap(SideMissions.S1_ENTREGAR.id, objectiveDone = false))
        assertFalse(SideMissions.medkitOnMap(null, objectiveDone = false))
    }

    @Test
    fun elBotiquinEntraEnPantallaAntesDeRecogerse() {
        assertEquals(SideMissions.S1_PICKUP_RADIUS_M, SideMissions.S1_RECOGER.arriveRadiusMeters)
        assertTrue(SideMissions.S1_RECOGER.arriveRadiusMeters in 3.0..6.0, "la pantalla alcanza unos 13 m y el jugador anda a 1,3 m de la calle")
    }

    @Test
    fun elParamedicoEntraEnPantallaAntesDeLaEntrega() {
        assertEquals(SideMissions.S1_DELIVER_RADIUS_M, SideMissions.S1_ENTREGAR.arriveRadiusMeters)
        assertTrue(SideMissions.S1_ENTREGAR.arriveRadiusMeters in 5.0..8.0, "menos de 5 m no alcanza desde el andador; más no deja verlo")
        assertTrue(SideMissions.S1_THANKS_MS >= 2000L)
    }

    @Test
    fun loQueSeRecogeEsMasChicoQueUnaPersona() {
        listOf(LootKind.AGUA, LootKind.REFRESCO, LootKind.PIZZA, LootKind.VENDA).forEach { kind ->
            assertTrue(isoLootMeters(kind) <= 1.1f, "$kind mide ${isoLootMeters(kind)} m")
        }
        assertTrue(isoLootMeters(LootKind.CONTENEDOR) > isoLootMeters(LootKind.AGUA))
    }

    @Test
    fun elParamedicoSigueSiendoRaroYElRestoSeRepartePorId() {
        val skins = ids.map(::personSkin)
        val paramedicos = skins.count { it == "NPC/Iso/paramedico" }
        assertTrue(paramedicos in 1..ids.size / 12, "paramédicos: $paramedicos de ${ids.size}")
        assertEquals(10, skins.toSet().size, "9 peatones y el paramédico")
    }
}
