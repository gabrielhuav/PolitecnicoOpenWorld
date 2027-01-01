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
    fun `el cofre se mide en la malla y queda delante y debajo de los ojos`() {
        val kit = PaqueteP3d.leer(File("src/main/assets/WORLD3D/kit.p3d").readBytes())!!
        val con = pedidos.associateWith { Cofre3d.medir(kit.modelo(it)!!) }
        println("sin cofre: ${con.filterValues { it == null }.keys}")
        for (n in listOf("tsuru", "vocho").filter { it in pedidos }) assertNotNull("$n sí tiene cofre", con[n])
        assertTrue("casi ninguno tiene cofre", con.values.count { it != null } >= pedidos.size / 2)
        for ((n, c) in con) {
            val p = c?.puntos ?: continue; val m = modelos.getValue(n)
            for (i in 0 until p.size / 3) {
                assertTrue("$n: un punto cae fuera de la lámina", p[i * 3 + 1] > 0.3f)
                assertTrue("$n: estorba la vista (${p[i * 3 + 1]} m de alto, ojos a ${m.asiento[1]})", p[i * 3 + 1] < m.asiento[1] + 0.1f && p[i * 3 + 2] > m.asiento[2])
            }
        }
    }

    @Test
    fun `el vidrio del retrovisor queda junto a la puerta de quien maneja`() {
        val kit = PaqueteP3d.leer(File("src/main/assets/WORLD3D/kit.p3d").readBytes())!!
        val con = pedidos.associateWith { Retrovisor3d.medir(kit.modelo(it)!!) }
        println("sin retrovisor: ${con.filterValues { it == null }.keys}")
        assertTrue("casi todos tienen retrovisor", con.values.count { it != null } >= pedidos.size * 3 / 4)
        for ((n, r) in con) {
            if (r == null) continue
            val m = modelos.getValue(n)
            assertTrue("$n: queda del lado del asiento y afuera de la puerta", r.adentro > m.asiento[0] && r.afuera < m.max[0])
            assertTrue("$n: va adelante de los ojos", r.zAfuera > m.asiento[2] && r.zAdentro >= r.zAfuera && r.arriba > r.abajo + 0.04f)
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
