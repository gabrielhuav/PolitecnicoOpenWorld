package ovh.gabrielhuav.pow.features.map_exterior.world3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** El paso de una textura del hilo que la lee al que la dibuja: ni dos lecturas de lo mismo, ni una vieja encima de la nueva, ni memoria perdida. */
class DePasoTest {
    private val leidos = ArrayList<String>(); private val soltados = ArrayList<String>()
    private var mientras: (() -> Unit)? = null
    private var n = 0
    private val paso = DePaso<String, String>({ k ->
        leidos.add(k); mientras.also { mientras = null }?.invoke()
        if (k == "falta") null else "$k${++n}"
    }) { soltados.add(it) }

    @Test
    fun pedir_dos_veces_lo_mismo_lo_lee_una() {
        assertTrue(paso.anotar("objetos"))
        assertFalse("la segunda vez viene en camino", paso.anotar("objetos"))
        paso.cumplir("objetos")
        assertFalse("ya espera a que lo recojan", paso.anotar("objetos"))
        assertEquals("objetos1", paso.tomar()); assertNull(paso.tomar())
        assertTrue("contexto nuevo: hay que leerla otra vez", paso.anotar("objetos"))
        assertEquals(listOf("objetos"), leidos); assertTrue(soltados.isEmpty())
    }

    @Test
    fun una_lectura_vieja_que_acaba_al_ultimo_no_tapa_a_la_nueva() {
        paso.anotar("mediodia")
        // Mientras se lee el primero se pide otro y termina antes.
        mientras = { paso.traer("tormenta") }
        paso.cumplir("mediodia")
        assertEquals("tormenta1", paso.tomar())
        assertEquals(listOf("mediodia2"), soltados)
    }

    @Test
    fun lo_que_ya_no_se_quiere_ni_se_empieza_a_leer() {
        paso.anotar("mediodia"); paso.anotar("tormenta")
        paso.cumplir("mediodia"); paso.cumplir("tormenta")
        assertEquals(listOf("tormenta"), leidos)
        assertEquals("tormenta1", paso.tomar())
    }

    @Test
    fun volver_a_lo_que_ya_espera_cancela_lo_que_venia() {
        paso.traer("a"); paso.anotar("b")
        assertFalse(paso.anotar("a"))
        paso.cumplir("b")
        assertEquals("a1", paso.tomar()); assertEquals(listOf("a"), leidos)
    }

    @Test
    fun lo_nuevo_reemplaza_a_lo_que_nadie_recogio_y_una_falla_no_lo_borra() {
        paso.traer("alta"); paso.traer("baja")
        assertEquals(listOf("alta1"), soltados)
        paso.traer("falta")
        assertEquals("baja2", paso.tomar())
        assertTrue("se puede volver a intentar", paso.anotar("falta"))
    }

    @Test
    fun sin_memoria_se_suelta_lo_que_espera_y_se_sabe_si_habia_algo() {
        assertFalse(paso.vaciar())
        paso.traer("objetos")
        assertTrue(paso.vaciar()); assertEquals(listOf("objetos1"), soltados)
        assertTrue(paso.anotar("objetos"))
    }
}
