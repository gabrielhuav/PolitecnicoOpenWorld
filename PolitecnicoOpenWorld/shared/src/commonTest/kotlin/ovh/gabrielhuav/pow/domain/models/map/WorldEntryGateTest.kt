package ovh.gabrielhuav.pow.domain.models.map

import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WorldEntryGateTest {
    private val escom = Landmark(1, "ESCOM", GeoPoint(19.5046, -99.1460), assetPath = "escom.webp", baseWidthMeters = 100f, baseHeightMeters = 100f)
    private val todos = listOf(escom)

    private fun listo(todos: List<Landmark>, lat: Double, lon: Double, decodificados: Set<String>) =
        WorldEntryGate.landmarksReady(todos, WorldEntryGate.nearby(todos, lat, lon)) { it in decodificados }

    @Test
    fun lejosDeTodoNoEspera() {
        // Centro de la CDMX: antes se quedaba 30 s en el 92 %.
        assertEquals(emptyList(), WorldEntryGate.nearby(todos, 19.4270, -99.1350))
        assertTrue(listo(todos, 19.4270, -99.1350, emptySet()))
    }

    @Test
    fun cercaEsperaASuDibujo() {
        assertFalse(listo(todos, 19.5040, -99.1465, emptySet()))
        assertTrue(listo(todos, 19.5040, -99.1465, setOf("escom.webp")))
    }

    @Test
    fun sinListaCargadaEspera() {
        assertFalse(listo(emptyList(), 19.4270, -99.1350, emptySet()))
    }
}
