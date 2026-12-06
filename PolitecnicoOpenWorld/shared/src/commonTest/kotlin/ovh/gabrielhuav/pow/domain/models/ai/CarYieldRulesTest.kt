package ovh.gabrielhuav.pow.domain.models.ai

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Regresión del tráfico: el coche NPC frena por el jugador y cede el paso en los cruces.
 * El coche está en (0, 0) y avanza hacia el este (forwardRad = 0); las distancias se dan en metros.
 */
class CarYieldRulesTest {
    private val metrosPorGradoLon = 104_800.0
    private val metrosPorGradoLat = 111_320.0

    private fun lon(metros: Double) = metros / metrosPorGradoLon
    private fun lat(metros: Double) = metros / metrosPorGradoLat

    private fun escalaConJugadorA(metrosAlEste: Double, metrosAlNorte: Double = 0.0) =
        CarYieldRules.playerScale(0.0, 0.0, 0.0, lat(metrosAlNorte), lon(metrosAlEste))

    @Test
    fun conElJugadorMuyCercaDelanteElCocheCasiSeDetiene() {
        assertEquals(CarYieldRules.STOPPED_SCALE, escalaConJugadorA(3.0))
    }

    @Test
    fun entreLaZonaDeParadaYLaLibreFrenaPocoAPoco() {
        assertEquals(0.525f, escalaConJugadorA(11.5), 0.001f)
    }

    @Test
    fun conElJugadorLejosOFueraDelCarrilLaViaEstaLibre() {
        assertEquals(1f, escalaConJugadorA(30.0))
        assertEquals(1f, escalaConJugadorA(10.0, metrosAlNorte = 5.0))
    }

    @Test
    fun unJugadorDetrasDelCocheNoLoFrena() {
        assertEquals(1f, escalaConJugadorA(-3.0))
    }

    @Test
    fun unJugadorDentroDelCarrilPeroDesalineadoUnPocoSigueFrenando() {
        assertEquals(CarYieldRules.STOPPED_SCALE, escalaConJugadorA(3.0, metrosAlNorte = 1.0))
    }

    private fun cede(
        carId: String = "B",
        otherId: String = "A",
        headingDiff: Float = 90f,
        otroAlEste: Double = 5.0,
        otroAlNorte: Double = 0.0,
    ) = CarYieldRules.yieldsToCrossing(carId, otherId, headingDiff, 0.0, 0.0, 0.0, lat(otroAlNorte), lon(otroAlEste))

    @Test
    fun cedeElPasoAUnCocheQueCruzaPorDelante() {
        assertTrue(cede())
    }

    @Test
    fun soloCedeElDeIdMayorParaQueNuncaSeBloqueenLosDos() {
        assertTrue(cede(carId = "B", otherId = "A"))
        assertFalse(cede(carId = "A", otherId = "B"))
        assertFalse(cede(carId = "A", otherId = "A"))
    }

    @Test
    fun noCedeSiLosRumbosSonParecidosOContrarios() {
        assertFalse(cede(headingDiff = 10f))
        assertFalse(cede(headingDiff = 170f))
    }

    @Test
    fun noCedeSiElOtroEstaLejosDetrasOEnElMismoPunto() {
        assertFalse(cede(otroAlEste = 10.0))
        assertFalse(cede(otroAlEste = -5.0))
        assertFalse(cede(otroAlEste = 0.0, otroAlNorte = 0.0))
    }
}
