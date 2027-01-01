package ovh.gabrielhuav.pow.features.map_exterior.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import ovh.gabrielhuav.pow.domain.models.survival.StreetFood
import ovh.gabrielhuav.pow.domain.models.survival.StreetFoodRules
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Calle3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.CiudadPlan
import ovh.gabrielhuav.pow.features.map_exterior.world3d.TipoCalle

class PuestoDeComidaTest {
    /** Una calle recta con la puerta de una escuela: afuera siempre hay puestos. */
    private val plan = CiudadPlan(
        listOf(Calle3d(1L, floatArrayOf(-120f, 0f, 120f, 0f), 4f, TipoCalle.CALLE)), emptyList(), emptyList(), listOf(floatArrayOf(0f, -7f)),
    )
    private val objetos = (-3..3).flatMap { i -> (-3..3).flatMap { j -> plan.zona(i, j)?.objetos.orEmpty() } }

    @Test
    fun `encuentra el puesto de junto y no el de lejos`() {
        val puestos = objetos.filter { StreetFoodRules.menuOf(it.modelo).isNotEmpty() }
        assertTrue("no hay puestos de comida", puestos.size >= 2)
        for (p in puestos) {
            assertSame(p, puestoDeComida(plan, p.x, p.z))
            val q = puestoDeComida(plan, p.x + 2f, p.z)
            assertTrue("a dos metros de ${p.modelo} no hay nada", q != null)
        }
        assertNull(puestoDeComida(plan, 0f, 40f))
    }

    @Test
    fun `los que no venden comida y los tirados no cuentan`() {
        for (o in objetos) if (StreetFoodRules.menuOf(o.modelo).isEmpty()) {
            val cerca = puestoDeComida(plan, o.x, o.z)
            assertTrue(cerca == null || StreetFoodRules.menuOf(cerca.modelo).isNotEmpty())
        }
        val p = objetos.first { it.modelo.startsWith("puesto_tacos") }
        p.tumbar(true)
        assertTrue(puestoDeComida(plan, p.x, p.z) !== p)
        p.tumbar(false)
        assertSame(p, puestoDeComida(plan, p.x, p.z))
    }

    @Test
    fun `un aviso que nadie quita solo estorba un rato`() {
        val e = EsperaAviso()
        assertTrue(e.yaSeLeyo(null, 0L))
        assertFalse(e.yaSeLeyo("misión", 1000L))
        assertFalse(e.yaSeLeyo("misión", 1000L + ESPERA_AVISO_MS - 1))
        assertTrue(e.yaSeLeyo("misión", 1000L + ESPERA_AVISO_MS))
        // Uno nuevo vuelve a contar desde cero.
        assertFalse(e.yaSeLeyo("otro", 9000L))
        assertTrue(e.yaSeLeyo(null, 9100L))
        assertFalse(e.yaSeLeyo("otro", 9200L + ESPERA_AVISO_MS))
    }

    @Test
    fun `cada comida tiene su propio nombre`() {
        assertEquals(StreetFood.entries.size, StreetFood.entries.map { it.nameRes.key }.toSet().size)
    }
}
