package ovh.gabrielhuav.pow.features.map_exterior.world3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ovh.gabrielhuav.pow.domain.models.survival.Weather
import java.io.File

/** Que cada local diga lo que vende y que el juego use la tabla de cielos con la que se revisaron las imágenes. */
class RotulosYCielosTest {
    private fun dicen(local: Celda) = (0L..200L).map { Rotulos3d.deNegocio(local, it * 977, 0).name.removePrefix("letrero_") }.toSet()

    @Test
    fun cada_local_anuncia_lo_que_vende() {
        assertEquals(setOf("tacos_al_pastor"), dicen(Celda.taqueria))
        assertEquals(setOf("comida_corrida_65", "quesadillas", "aguas_frescas"), dicen(Celda.fonda))
        assertEquals(setOf("se_ponen_inyecciones"), dicen(Celda.farmacia))
        assertEquals(setOf("tortillas_calientitas"), dicen(Celda.tortilleria))
        assertEquals(setOf("bicicletas"), dicen(Celda.local_bicicletas))
        assertEquals("sin rótulo propio solo dice que está abierto", setOf("abierto"), dicen(Celda.local_optica))
    }

    @Test
    fun la_tabla_de_cielos_es_la_de_lote_cielos() {
        val py = File("../tools/mundo3d/lote_cielos.py").readText()
        val tabla = py.substring(py.indexOf("HORAS = ")).let { it.substring(0, it.indexOf(")]") + 2) }
        val filas = Regex("\\(([0-9.]+), '([a-z_]+)'(?:, '([a-z_]+)')?\\)").findAll(tabla).map { m -> Triple(m.groupValues[1].toFloat(), m.groupValues[2], m.groupValues[3].ifEmpty { m.groupValues[2] }) }.toList()
        assertEquals(filas, Cielos3d.HORAS.map { Triple(it.hora, it.par, it.non) })
    }

    @Test
    fun todo_cielo_que_se_pide_existe_y_no_falta_ninguno() {
        val e = Cielos3d.Eleccion(); val pedidos = HashSet<String>()
        for (clima in Weather.entries) for (dia in 0L..1L) for (h in 0..239) { Cielos3d.elegir(h / 10f, dia, clima, e); pedidos.add(e.a); pedidos.add(e.b) }
        val hay = File("src/main/assets/WORLD3D/cielos").list()!!.filter { it.startsWith("cielo_") }.map { it.removePrefix("cielo_").removeSuffix(".webp") }.toSet()
        assertEquals(hay, pedidos)
        assertNotNull(File("src/main/assets", Cielos3d.RUTA_FRANJA).takeIf { it.exists() })
        assertTrue("falta el de respaldo", File("src/main/assets", AtlasPs1.RUTA_CIELO).exists())
    }
}
