package ovh.gabrielhuav.pow.features.map_exterior.world3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ovh.gabrielhuav.pow.features.audio.BancoSonidos3d
import java.io.File

/** Los archivos de [SonidoMundo3d] y [MusicaMundo3d]: que estén todos, que quepan en la app y que Android no los recorte al cargarlos. */
class SonidosMundo3dTest {
    private val carpeta = File("src/main/assets/" + SonidoMundo3d.CARPETA)

    @Test
    fun la_lista_y_la_carpeta_dicen_lo_mismo() {
        assertEquals((SonidoMundo3d.entries.map { it.archivo } + MusicaMundo3d.entries.map { it.archivo }).toSet(), carpeta.list()!!.toSet())
    }

    @Test
    fun caben_en_el_presupuesto_de_la_app() {
        // Los 205 de la tanda T12 más choque.ogg pesan 5.94 MB. Si hace falta más, súbelo a propósito y mide el paquete.
        val total = carpeta.listFiles()!!.sumOf { it.length() }
        assertTrue("$total bytes", total < 6_100_000)
    }

    @Test
    fun android_los_carga_enteros() {
        for (s in SonidoMundo3d.entries) {
            val b = File(carpeta, s.archivo).readBytes()
            assertEquals("${s.name}: para dar el lado tiene que ser mono", 1, LargoOgg.canales(b))
            // SoundPool corta en 1 MB ya descomprimido: un bucle cortado truena al repetirse.
            assertTrue("${s.name}: ${LargoOgg.bytes(b)} bytes", LargoOgg.bytes(b) in 1 until 1024 * 1024)
            assertTrue(s.name, LargoOgg.milisegundos(b) in 1L..30_000L)
        }
    }

    /** Lo peor que puede pedir la mezcla a la vez: 12 bucles, todos de los más pesados, tiene que dejar lugar a los sueltos. */
    @Test
    fun los_bucles_que_suenan_juntos_caben_en_memoria() {
        fun peso(s: SonidoMundo3d) = LargoOgg.bytes(File(carpeta, s.archivo).readBytes())
        val motores = FamiliaMotor.entries.maxOf { f -> setOf(f.ralenti, f.media, f.alta).sumOf(::peso) }
        val trafico = FamiliaMotor.entries.map { peso(it.media) }.sortedDescending().take(ReglasSonido3d.TRAFICO).sum()
        val deFondo = SonidoMundo3d.entries.filter { it.name.startsWith("AMBIENTE_") }.map(::peso).sortedDescending().take(4).sum()
        val resto = peso(SonidoMundo3d.SIRENA_POLICIA_LEJANA) + peso(SonidoMundo3d.ALARMA_COCHE)
        val total = motores + trafico + deFondo + resto
        assertTrue("$total bytes", total < BancoSonidos3d.TOPE_BYTES * 9 / 10)
    }

    /** Sonidos que esperan a que se conecte la pantalla o la acción que los pide. */
    private val porConectar = setOf<String>(
    )

    /** Un archivo que ningún código pide solo engorda la app. */
    @Test
    fun todos_los_sonidos_los_pide_alguien() {
        val codigo = (File("src/main/java").walk() + File("../shared/src/commonMain").walk()).filter { it.extension == "kt" && it.name != "SonidoMundo3d.kt" }
            .joinToString("\n") { it.readText() }
        val variantes = Regex("_[2-4]$")
        val sueltos = SonidoMundo3d.entries.filter { it.name !in porConectar && !variantes.containsMatchIn(it.name) && !Regex("\\b${it.name}\\b").containsMatchIn(codigo) }
        assertTrue("Nadie pide: ${sueltos.map { it.name }}", sueltos.isEmpty())
    }
}
