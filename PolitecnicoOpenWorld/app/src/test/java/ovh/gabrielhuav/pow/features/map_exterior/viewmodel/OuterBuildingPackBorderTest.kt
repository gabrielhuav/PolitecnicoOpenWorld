package ovh.gabrielhuav.pow.features.map_exterior.viewmodel

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ovh.gabrielhuav.pow.data.json.PowJson
import ovh.gabrielhuav.pow.domain.models.map.CampusFootprintsFile
import ovh.gabrielhuav.pow.domain.models.map.OuterBuildingRules

/**
 * Borde del paquete incluido real (CONFIG/outer_buildings_pack.json). Antes, cerca de su orilla, el juego tomaba los
 * pocos edificios del paquete y no pedía la celda estática ni Overpass, así que faltaba el resto del radio.
 */
class OuterBuildingPackBorderTest {
    private val root = sequenceOf(File("src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }
    private val pack = PowJson.decodeFromString<CampusFootprintsFile>(
        File(root, "CONFIG/outer_buildings_pack.json").readText(),
    ).ways
    private val bounds = OuterBuildingRules.packBounds(pack)
    private val radius = OuterBuildingRules.RADIUS_METERS

    @Test
    fun escomQuedaCubiertaPorElPaquete() {
        assertTrue(OuterBuildingRules.packCovers(bounds, 19.5046, -99.1467, radius))
    }

    @Test
    fun cercaDeLaOrillaSePideLaCeldaAunqueElPaqueteTengaEdificios() {
        // ~200 m dentro del borde este del paquete: hay edificios del paquete, pero no todo el radio.
        val lat = 19.5046
        val lon = -99.1360
        assertTrue(OuterBuildingRules.nearby(pack, lat, lon, radius).isNotEmpty())
        assertFalse(OuterBuildingRules.packCovers(bounds, lat, lon, radius))
    }
}
