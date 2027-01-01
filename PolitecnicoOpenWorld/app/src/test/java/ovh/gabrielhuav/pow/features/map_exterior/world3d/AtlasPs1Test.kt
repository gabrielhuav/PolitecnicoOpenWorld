package ovh.gabrielhuav.pow.features.map_exterior.world3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** El atlas se dibuja con `tools/mundo3d/celdas.json` (y los rótulos y el barrio, con `celdas_letreros.json` y `celdas_barrio.json`): si el orden de [Celda] cambia, cada muro saldría con otra textura. */
class AtlasPs1Test {
    private val json = File("../tools/mundo3d/celdas.json").readText()
    private val letreros = File("../tools/mundo3d/celdas_letreros.json").readText()
    private val barrio = File("../tools/mundo3d/celdas_barrio.json").readText()
    private fun celdas(t: String) = Regex("\"celdas\"\\s*:\\s*\\[([^\\]]*)]").findAll(t)
        .flatMap { h -> Regex("\"([a-z0-9_]+)\"").findAll(h.groupValues[1]).map { it.groupValues[1] } }.toList()

    @Test
    fun el_enum_sigue_el_orden_del_archivo_de_celdas() {
        assertEquals(celdas(json) + celdas(letreros) + celdas(barrio), Celda.entries.map { it.name })
    }

    @Test
    fun las_celdas_caben_en_el_atlas_y_no_se_enciman() {
        fun numero(n: String) = Regex("\"$n\"\\s*:\\s*(\\d+)").find(json)!!.groupValues[1].toInt()
        assertEquals(AtlasPs1.ANCHO, numero("ancho")); assertEquals(AtlasPs1.ALTO, numero("alto")); assertEquals(AtlasPs1.CELDA, numero("celda"))
        assertEquals(AtlasPs1.CELDAS * 3 + celdas(letreros).size + celdas(barrio).size, Celda.entries.size)
        val esquinas = Celda.entries.map { Triple(it.textura, it.u0, it.v0) }
        assertEquals(Celda.entries.size, esquinas.toSet().size)
        for (c in Celda.entries) {
            assertTrue(c.name, c.u0 > 0f && c.u0 + c.ku < 1f)
            assertTrue(c.name, c.v0 > 0f && c.v0 + c.kv < 1f)
        }
    }

    /** El barrio trae celdas de dos tamaños y con margen: ninguna pisa a otra ni se sale. */
    @Test
    fun las_celdas_del_barrio_no_se_enciman() {
        val l = Celda.entries.filter { it.textura == 4 }
        assertEquals(celdas(barrio), l.map { it.name })
        assertEquals(Barrio3d.ENTERAS, celdas(barrio.substringBefore("\"calcas\": [")).size)
        for (a in l) for (b in l) if (a != b) assertTrue("$a sobre $b", a.u0 + a.ku < b.u0 || b.u0 + b.ku < a.u0 || a.v0 + a.kv < b.v0 || b.v0 + b.kv < a.v0)
    }

    /** Cada textura del archivo empieza donde el juego la espera: una hoja de más en una correría a las siguientes. */
    @Test
    fun cada_textura_tiene_sus_128_celdas_y_su_imagen() {
        for ((t, clave) in listOf("hojas", "fachadas", "objetos").withIndex()) {
            val desde = json.indexOf("\"$clave\": ["); val hasta = listOf("fachadas", "objetos").map { json.indexOf("\"$it\": [") }.filter { it > desde }.minOrNull() ?: json.length
            val nombres = Regex("\"celdas\"\\s*:\\s*\\[([^\\]]*)]").findAll(json.substring(desde, hasta))
                .flatMap { h -> Regex("\"([a-z0-9_]+)\"").findAll(h.groupValues[1]).map { it.groupValues[1] } }.toList()
            assertEquals(clave, nombres, Celda.entries.filter { it.textura == t }.map { it.name })
        }
        for (r in listOf(AtlasPs1.RUTA, AtlasPs1.RUTA_FACHADAS, AtlasPs1.RUTA_OBJETOS, AtlasPs1.RUTA_LETREROS, AtlasPs1.RUTA_GENTE, AtlasPs1.RUTA_BARRIO)) {
            val f = File("src/main/assets", r)
            assertTrue("$r pesa ${f.length() / 1024} KB", f.exists() && f.length() < 2_700_000)
        }
    }
}
