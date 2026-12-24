package ovh.gabrielhuav.pow.domain.models.map

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Reglas de los edificios exteriores: borde del paquete incluido y tope de dibujo (2026-12-23). */
class OuterBuildingRulesTest {

    private fun cuadro(id: Long, lat: Double, lon: Double, lado: Double = 0.0001) = FootprintWay(
        id = id,
        tags = mapOf("building" to "yes"),
        pts = listOf(listOf(lat, lon), listOf(lat, lon + lado), listOf(lat + lado, lon + lado), listOf(lat + lado, lon), listOf(lat, lon)),
    )

    // Caja real del paquete incluido (CONFIG/outer_buildings_pack.json, 353 edificios).
    private val paquete = listOf(cuadro(1, 19.4939524, -99.161523), cuadro(2, 19.51518, -99.1340966))

    @Test
    fun `la caja del paquete sale de todos sus puntos`() {
        val caja = OuterBuildingRules.packBounds(paquete)!!
        assertEquals(19.4939524, caja[0], 1e-9)
        assertEquals(-99.161523, caja[1], 1e-9)
        assertEquals(19.51528, caja[2], 1e-9)
        assertEquals(-99.1339966, caja[3], 1e-9)
        assertNull(OuterBuildingRules.packBounds(emptyList()))
    }

    @Test
    fun `en ESCOM el paquete cubre todo el radio`() {
        val caja = OuterBuildingRules.packBounds(paquete)
        assertTrue(OuterBuildingRules.packCovers(caja, 19.5046, -99.1467, OuterBuildingRules.RADIUS_METERS))
    }

    @Test
    fun `cerca de la orilla el paquete no basta y hay que pedir la celda`() {
        val caja = OuterBuildingRules.packBounds(paquete)
        // ~200 m dentro del borde norte: el círculo de 450 m se sale del paquete.
        assertFalse(OuterBuildingRules.packCovers(caja, 19.5135, -99.1467, OuterBuildingRules.RADIUS_METERS))
        // Fuera del paquete.
        assertFalse(OuterBuildingRules.packCovers(caja, 19.5300, -99.1467, OuterBuildingRules.RADIUS_METERS))
        // Sin paquete.
        assertFalse(OuterBuildingRules.packCovers(null, 19.5046, -99.1467, OuterBuildingRules.RADIUS_METERS))
    }

    @Test
    fun `nunca se dibujan mas de 220 edificios exteriores`() {
        val muchos = (1L..500L).map { cuadro(it, 19.50 + it * 0.00001, -99.15) }
        val merged = OuterBuildingRules.merge(emptyList(), muchos, 19.50, -99.15)
        assertEquals(OuterBuildingRules.MAX_BUILDINGS, merged.size)
        assertEquals(220, OuterBuildingRules.MAX_BUILDINGS)
        // Se queda con los más cercanos al jugador.
        assertEquals(1L, merged.minOf { it.id })
        assertTrue(merged.maxOf { it.id } <= 220L)
    }
}
