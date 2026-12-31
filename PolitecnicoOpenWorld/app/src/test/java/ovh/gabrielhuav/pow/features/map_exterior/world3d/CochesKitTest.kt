package ovh.gabrielhuav.pow.features.map_exterior.world3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ovh.gabrielhuav.pow.domain.models.map.CarModel
import java.io.File

/** Los coches del kit salen de Salones (`tools/mundo3d/importar_coches.mjs`): aquí se comprueba que el juego encuentre los que pide. */
class CochesKitTest {
    private val modelos = PaqueteP3d.leer(File("src/main/assets/WORLD3D/kit.p3d").readBytes())!!.cabecera.modelos.associateBy { it.n }
    private val pedidos = CarModel.entries.flatMap { m -> (0 until 400).map { Escena3d.modeloCoche(m, "coche_$it") } }.toSet() + "patrulla"

    @Test
    fun `cada coche del juego tiene malla sencilla y malla fina`() {
        assertTrue("Muy pocos coches distintos: $pedidos", pedidos.size > 20)
        for (n in pedidos) {
            val lejos = modelos[n]; val cerca = modelos[n + "_fino"]
            assertNotNull("Falta $n", lejos); assertNotNull("Falta ${n}_fino", cerca)
            assertTrue("$n pesa de más para verse de lejos", lejos!!.ni / 3 <= 860)
            assertTrue("$n: la fina debe tener más detalle", cerca!!.ni > lejos.ni)
        }
    }

    @Test
    fun `las ruedas giran en su eje y hay lugar para quien maneja`() {
        for (n in pedidos.flatMap { listOf(it, it + "_fino") }) {
            val m = modelos.getValue(n)
            assertEquals("$n: huesos", 8, m.huesos.size)
            assertTrue("$n: el eje delantero va adelante del trasero", m.huesos[2].p[2] > m.huesos[3].p[2] + 1f)
            assertTrue("$n: las ruedas tocan el piso", m.min[1] in -0.02f..0.05f)
            assertTrue("$n: ojos dentro del coche", m.asiento[1] in 0.8f..m.alto && m.asiento[2] in m.min[2]..m.max[2])
        }
    }
}
