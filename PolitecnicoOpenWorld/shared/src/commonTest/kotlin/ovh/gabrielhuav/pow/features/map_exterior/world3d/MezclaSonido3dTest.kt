package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** La mezcla vuelta por vuelta: qué canales suenan y cuándo se dispara cada sonido suelto. */
class MezclaSonido3dTest {
    private val m = MezclaSonido3d()
    private val o = Oyente3d()
    private val calle = ArrayList<Actor3d>()
    private var ahora = 0L

    private val ralenti get() = m.voces[0]
    private val marcha get() = m.voces[1]
    private val ambiente get() = m.voces[2]
    private val trafico get() = m.voces.drop(3)

    private fun coche(id: String, x: Float, z: Float, v: Float = 10f) =
        Actor3d(id, ClaseActor.COCHE).also { it.x = x; it.z = z; it.velocidad = v; calle.add(it) }

    /** Da [n] vueltas de una décima de segundo y cuenta cuántas veces sonó [s]. */
    private fun vueltas(n: Int, s: SonidoMundo3d? = null, cada: () -> Unit = {}): Int {
        var veces = 0
        repeat(n) {
            cada(); ahora += 100
            m.actualizar(o, calle, ahora, 0.1f)
            if (s != null && m.sueltos[s.ordinal] > 0f) veces++
        }
        return veces
    }

    @Test
    fun a_pie_solo_se_oye_la_calle() {
        vueltas(40)
        assertTrue(ambiente.suena)
        assertFalse(ralenti.suena || marcha.suena || trafico.any { it.suena })
    }

    @Test
    fun el_motor_prende_al_subir_cambia_con_la_velocidad_y_se_apaga_al_bajar() {
        vueltas(3); o.conduciendo = true; vueltas(10)
        assertTrue(ralenti.suena && !marcha.suena)
        o.velocidad = 12f; vueltas(15)
        assertTrue(marcha.suena && !ralenti.suena)
        val antes = marcha.ritmo
        o.velocidad = 26f; vueltas(15)
        assertTrue(marcha.ritmo > antes + 0.2f)
        assertEquals(marcha.izquierda, marcha.derecha, "el motor propio va al centro")
        o.conduciendo = false; o.velocidad = 0f; vueltas(12)
        assertFalse(ralenti.suena || marcha.suena)
    }

    @Test
    fun la_puerta_suena_al_subir_y_al_bajar_pero_no_al_empezar_ya_manejando() {
        o.conduciendo = true
        assertEquals(0, vueltas(10, SonidoMundo3d.PUERTA_COCHE))
        o.conduciendo = false
        assertEquals(1, vueltas(10, SonidoMundo3d.PUERTA_COCHE))
        o.conduciendo = true
        assertEquals(1, vueltas(10, SonidoMundo3d.PUERTA_COCHE))
    }

    @Test
    fun solo_suenan_los_tres_coches_en_marcha_mas_cercanos() {
        coche("estacionado", 3f, 0f, 0f)
        coche("a", 8f, 0f); coche("b", -12f, 0f); coche("c", 0f, 20f); coche("d", 0f, 40f)
        calle.add(Actor3d("persona", ClaseActor.PERSONA).also { it.velocidad = 5f })
        vueltas(10)
        assertEquals(3, trafico.count { it.suena })
        // Mirando al norte, el de la derecha se oye más por la derecha y el de la izquierda al revés.
        assertTrue(trafico.any { it.derecha > it.izquierda * 2f })
        assertTrue(trafico.any { it.izquierda > it.derecha * 2f })
        assertTrue(trafico.any { it.izquierda == it.derecha }, "el de enfrente va al centro")
    }

    @Test
    fun el_canal_de_un_coche_que_se_va_se_apaga_antes_de_pasar_a_otro() {
        val a = coche("a", 8f, 0f); coche("b", 12f, 0f); coche("c", 0f, 14f); val d = coche("d", 0f, 25f)
        vueltas(10)
        a.x = 200f; d.z = 6f
        var suenaDe = 3; var minimo = 1f
        vueltas(14) { suenaDe = trafico.count { it.suena }; minimo = minOf(minimo, trafico.minOf { maxOf(it.izquierda, it.derecha) }) }
        assertTrue(minimo < 0.01f, "el canal se reusó de golpe")
        vueltas(1)
        assertEquals(3, trafico.count { it.suena })
        assertTrue(suenaDe <= 3)
    }

    @Test
    fun dos_coches_parejos_no_se_roban_el_canal() {
        coche("a", 8f, 0f); coche("b", 9f, 0f); val c = coche("c", 20f, 0f); val d = coche("d", 0f, 20.5f)
        vueltas(10)
        // Ahora d va apenas delante de c: el canal se queda con quien ya sonaba, o sea a la derecha.
        c.x = 20.5f; d.z = 20f
        vueltas(10)
        assertEquals(3, trafico.count { it.derecha > it.izquierda * 1.5f })
    }

    @Test
    fun un_golpe_suena_una_vez_y_frenar_para_un_alto_no_suena_a_choque() {
        o.conduciendo = true; o.velocidad = 20f; vueltas(5)
        o.velocidad = -2.4f
        assertEquals(1, vueltas(6, SonidoMundo3d.CHOQUE))
        o.velocidad = 14f; vueltas(12)
        assertEquals(0, vueltas(8, SonidoMundo3d.CHOQUE) { o.velocidad = maxOf(0.01f, o.velocidad - 1.7f) })
    }

    @Test
    fun un_derrape_largo_se_repite_con_descanso_y_un_volantazo_corto_no_suena() {
        o.conduciendo = true; o.velocidad = 20f; vueltas(5)
        assertEquals(0, vueltas(1, SonidoMundo3d.DERRAPE) { o.rumbo += 0.09f } + vueltas(10, SonidoMundo3d.DERRAPE))
        val veces = vueltas(30, SonidoMundo3d.DERRAPE) { o.rumbo = normalizarAngulo(o.rumbo + 0.08f) }
        assertTrue(veces in 2..3, "sonó $veces veces en 3 s")
    }

    @Test
    fun al_callar_no_queda_nada_y_al_volver_no_hay_puertas_ni_choques_viejos() {
        coche("a", 8f, 0f); o.conduciendo = true; o.velocidad = 25f; vueltas(10)
        m.silencio()
        assertFalse(m.voces.any { it.suena })
        assertTrue(m.sueltos.all { it == 0f })
        // Vuelve a pie y parado, por ejemplo tras reaparecer en la plaza.
        o.conduciendo = false; o.velocidad = 0f
        ahora += 100; m.actualizar(o, calle, ahora, 0.1f)
        assertTrue(m.sueltos.all { it == 0f })
    }
}
