package ovh.gabrielhuav.pow.features.map_exterior.ui.iso

import kotlin.test.Test
import kotlin.test.assertEquals
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.PlayerSkin

class IsoPlayerPathTest {

    @Test
    fun usaLaHojaPropiaDeLaSkinSiExiste() {
        assertEquals("SPRITES/PLAYER/escomgirlIso/", isoPlayerPath(PlayerSkin.escomgirl) { true })
    }

    @Test
    fun sinHojaPropiaUsaLaFiguraDeRespaldo() {
        assertEquals("SPRITES/PLAYER/EstudianteIso/", isoPlayerPath(PlayerSkin.LAZARO) { false })
        // Carpeta anidada (skinFolder termina en "/"): tampoco tiene hoja y no debe romper la ruta.
        assertEquals("SPRITES/PLAYER/EstudianteIso/", isoPlayerPath(PlayerSkin.PRANKEDY) { false })
    }
}
