package ovh.gabrielhuav.pow.domain.models.settings

import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.MapProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Regresión del estilo de juego: cada estilo fija su mapa y si la supervivencia puede existir. */
class GameStyleRulesTest {

    @Test
    fun elEstiloPorDefectoEsElMundo3d() {
        assertEquals(GameStyle.MUNDO_3D, GameStyleRules.DEFAULT)
    }

    @Test
    fun cadaEstiloImplicaSuProveedorDeMapa() {
        assertEquals(MapProvider.OSM_WEB, GameStyleRules.mapProvider(GameStyle.CLASICO))
        assertEquals(MapProvider.ISOMETRIC, GameStyleRules.mapProvider(GameStyle.ZOMBOID))
        assertEquals(MapProvider.WORLD_3D, GameStyleRules.mapProvider(GameStyle.MUNDO_3D))
    }

    @Test
    fun laSupervivenciaSoloExisteEnZomboid() {
        assertTrue(GameStyleRules.survivalAllowed(GameStyle.ZOMBOID))
        assertFalse(GameStyleRules.survivalAllowed(GameStyle.CLASICO))
        assertFalse(GameStyleRules.survivalAllowed(GameStyle.MUNDO_3D))
    }

    @Test
    fun laSupervivenciaEfectivaCombinaEstiloEInterruptor() {
        assertTrue(GameStyleRules.survivalEffective(GameStyle.ZOMBOID, true))
        assertFalse(GameStyleRules.survivalEffective(GameStyle.ZOMBOID, false))
        assertFalse(GameStyleRules.survivalEffective(GameStyle.CLASICO, true))
        assertFalse(GameStyleRules.survivalEffective(GameStyle.CLASICO, false))
    }

    @Test
    fun fromNameLeeNombresValidos() {
        assertEquals(GameStyle.CLASICO, GameStyleRules.fromName("CLASICO"))
        assertEquals(GameStyle.ZOMBOID, GameStyleRules.fromName("ZOMBOID"))
    }

    @Test
    fun fromNameConNombreAusenteODesconocidoUsaElDefault() {
        assertEquals(GameStyleRules.DEFAULT, GameStyleRules.fromName(null))
        assertEquals(GameStyleRules.DEFAULT, GameStyleRules.fromName(""))
        assertEquals(GameStyleRules.DEFAULT, GameStyleRules.fromName("clasico"))
        assertEquals(GameStyleRules.DEFAULT, GameStyleRules.fromName("INEXISTENTE"))
    }
}
