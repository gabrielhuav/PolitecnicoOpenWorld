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
        // Los de la tanda T12, los del pedido 03 y choque.ogg: 488 archivos y 13.33 MB. Si hace falta más, súbelo a propósito y mide el paquete.
        val total = carpeta.listFiles()!!.sumOf { it.length() }
        assertTrue("$total bytes", total < 13_500_000)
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

    private fun peso(s: SonidoMundo3d) = LargoOgg.bytes(File(carpeta, s.archivo).readBytes())
    private val trafico get() = FamiliaMotor.entries.map { peso(it.media) }.sortedDescending().take(ReglasSonido3d.TRAFICO).sum()
    /** Fondo, lo de junto, clima, sirena y helicóptero, todos de los más pesados, y el que se va apagando cuando uno cambia. */
    private val deFondo get() = SonidoMundo3d.entries.filter { it.bucle }.map(::peso).sortedDescending().take(6).sum()

    private fun familias(vararg primeros: SonidoMundo3d) = primeros.sumOf { p -> (0 until p.variantes).sumOf { peso(SonidoMundo3d.variante(p, it)) } }

    /** Si los bucles y las variantes de lo que se está haciendo caben juntos, cada archivo se lee una vez y no a cada golpe. */
    @Test
    fun manejando_caben_los_bucles_y_todos_los_choques() {
        val motores = FamiliaMotor.entries.maxOf { f -> setOf(f.ralenti, f.media, f.alta).sumOf(::peso) }
        val bucles = motores + trafico + peso(SonidoMundo3d.LLANTA_ASFALTO) + deFondo
        val choques = familias(
            SonidoMundo3d.CHOQUE_LEVE, SonidoMundo3d.CHOQUE_MEDIO, SonidoMundo3d.CHOQUE_FUERTE, SonidoMundo3d.CHOQUE, SonidoMundo3d.CHOQUE_CONTRA_LAMINA,
            SonidoMundo3d.VIDRIO_ROTO, SonidoMundo3d.FARO_ROTO, SonidoMundo3d.DERRAPE_CORTO, SonidoMundo3d.DERRAPE_LARGO, SonidoMundo3d.DEFENSA_CAE, SonidoMundo3d.TOPE_1, SonidoMundo3d.BACHE_1,
        )
        assertTrue("$bucles + $choques bytes", bucles + choques < BancoSonidos3d.TOPE_BYTES)
    }

    @Test
    fun a_pie_caben_los_bucles_y_toda_la_pelea() {
        val pelea = familias(
            SonidoMundo3d.GOLPE_PUNO_1, SonidoMundo3d.GOLPE_PATADA_1, SonidoMundo3d.GOLPE_FALLADO_1, SonidoMundo3d.CAIDA_CUERPO_1, SonidoMundo3d.BATE,
            SonidoMundo3d.DISPARO_CERCANO_1, SonidoMundo3d.DISPARO_LEJANO_1, SonidoMundo3d.PASO_CAMINANDO_CONCRETO_1, SonidoMundo3d.PASO_CORRIENDO_CONCRETO_1,
        )
        assertTrue("$trafico + $deFondo + $pelea bytes", trafico + deFondo + pelea < BancoSonidos3d.TOPE_BYTES)
    }

    /** El siguiente adorno espera a que acabe el anterior, sea cual sea. */
    @Test
    fun los_adornos_acaban_antes_del_siguiente() {
        for (p in listOf(
            SonidoMundo3d.TRUENO_1, SonidoMundo3d.AVION_PASA, SonidoMundo3d.LICUADORA, SonidoMundo3d.CUCHILLO_TABLA_1, SonidoMundo3d.PLANCHA_VOLTEAR_1, SonidoMundo3d.CAMPANA_PALETERO_1,
            SonidoMundo3d.SILBATO_GLOBERO, SonidoMundo3d.SILBATO_AFILADOR, SonidoMundo3d.SILBATO_CAMOTES_VAPOR, SonidoMundo3d.AVE_CANTO_1, SonidoMundo3d.PALOMA_ARRULLO_1,
            SonidoMundo3d.PERRO_LADRA_1, SonidoMundo3d.PERRO_LEJANO_1, SonidoMundo3d.CORTINA_LOCAL_1, SonidoMundo3d.CLAXON_LEJANO_1, SonidoMundo3d.ACELERONES_1,
            SonidoMundo3d.RADIO_POLICIA_ESTATICA_1, SonidoMundo3d.CAMPANA_IGLESIA, SonidoMundo3d.CAMPANA_ESCOLAR,
        )) for (i in 0 until p.variantes) {
            val s = SonidoMundo3d.variante(p, i)
            assertTrue(s.name, LargoOgg.milisegundos(File(carpeta, s.archivo).readBytes()) < ReglasSonido3d.ENTRE_ADORNOS_MS)
        }
    }

    /** Un archivo que ningún código pide solo engorda la app. De cada familia basta el primero: los demás salen de él (`Variantes3d`). */
    @Test
    fun todos_los_sonidos_los_pide_alguien() {
        val codigo = (File("src/main/java").walk() + File("../shared/src/commonMain").walk()).filter { it.extension == "kt" && it.name != "SonidoMundo3d.kt" }
            .joinToString("\n") { it.readText() }
        val pedidos = Regex("\\b(?:SonidoMundo3d|Son|MusicaMundo3d)\\.([A-Z][A-Z0-9_]*)").findAll(codigo).map { it.groupValues[1] }.toSet()
        val primeros = SonidoMundo3d.entries.distinctBy { it.familia }.map { it.name } + (MusicaMundo3d.entries - MusicaMundo3d.RADIO.toSet()).map { it.name }
        assertEquals("Nadie los pide", emptySet<String>(), primeros.toSet() - pedidos)
    }
}
