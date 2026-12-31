package ovh.gabrielhuav.pow.features.map_exterior.world3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Los archivos de [SonidoMundo3d]: que estén todos, que quepan en la app y que Android no los recorte al cargarlos. */
class SonidosMundo3dTest {
    private val carpeta = File("src/main/assets/" + SonidoMundo3d.CARPETA)

    /** Lo que dice el propio OGG: canales, muestras por segundo y muestras en total. */
    private class Ogg(f: File) {
        private val b = f.readBytes()
        private val n = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)
        private val cabecera = buscar("\u0001vorbis")
        val canales = b[cabecera + 11].toInt()
        val ritmo = n.getInt(cabecera + 12)
        val muestras = n.getLong(ultima("OggS") + 6)

        private fun coincide(i: Int, t: String) = t.indices.all { b[i + it] == t[it].code.toByte() }
        private fun buscar(t: String) = (0..b.size - t.length).first { coincide(it, t) }
        private fun ultima(t: String) = (0..b.size - t.length).last { coincide(it, t) }
    }

    @Test
    fun la_lista_y_la_carpeta_dicen_lo_mismo() {
        assertEquals(SonidoMundo3d.entries.map { it.archivo }.toSet(), carpeta.list()!!.toSet())
    }

    @Test
    fun caben_en_el_presupuesto_de_la_app() {
        // La app está casi en el límite de la tienda: si hace falta más, súbelo a propósito y mide el paquete (doc 10, fase 6).
        val total = carpeta.listFiles()!!.sumOf { it.length() }
        assertTrue("$total bytes", total < 250_000)
    }

    @Test
    fun android_los_carga_enteros() {
        for (s in SonidoMundo3d.entries) {
            val o = Ogg(File(carpeta, s.archivo))
            assertEquals("${s.name}: para dar el lado tiene que ser mono", 1, o.canales)
            // SoundPool corta en 1 MB ya descomprimido: un bucle cortado truena al repetirse.
            assertTrue("${s.name}: ${o.muestras} muestras", o.muestras * 2 < 1024 * 1024)
        }
    }

    @Test
    fun un_sonido_suelto_no_se_encima_consigo_mismo() {
        for (s in SonidoMundo3d.entries.filter { !it.bucle }) {
            val o = Ogg(File(carpeta, s.archivo))
            assertTrue(s.name, s.descansoMs >= o.muestras * 1000 / o.ritmo)
        }
    }
}
