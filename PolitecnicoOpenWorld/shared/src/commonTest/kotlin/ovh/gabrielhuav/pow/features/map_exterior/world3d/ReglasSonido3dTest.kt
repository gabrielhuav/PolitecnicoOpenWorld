package ovh.gabrielhuav.pow.features.map_exterior.world3d

import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.WorldMapState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Cuentas del sonido: motor, distancia, lado, choques y derrapes. */
class ReglasSonido3dTest {
    private val r = ReglasSonido3d
    private val norte = 0f
    private val este = (PI / 2).toFloat()

    @Test
    fun el_motor_sube_de_tono_con_la_velocidad_y_nunca_se_sale_de_lo_que_android_aguanta() {
        var antes = 0f
        for (v in 0..28) {
            val rpm = r.rpm(v.toFloat())
            assertTrue(rpm > antes, "a $v m/s no subió")
            assertTrue(r.ritmoRalenti(rpm) in 0.5f..2f && r.ritmoMarcha(rpm) in 0.5f..2f, "a $v m/s")
            antes = rpm
        }
        assertEquals(1f, r.ritmoRalenti(r.rpm(0f)), 0.001f)
        assertEquals(r.rpm(10f), r.rpm(-10f), 0.001f)
        assertEquals(r.rpm(28f), r.rpm(90f), 0.001f)
    }

    @Test
    fun parado_solo_se_oye_el_ralenti_y_en_carretera_solo_la_marcha() {
        assertEquals(0f, r.marcha(r.rpm(0f)))
        assertEquals(1f, r.marcha(r.rpm(20f)))
        assertEquals(1f, r.volumenRalenti(0f), 0.001f)
        assertEquals(0f, r.volumenRalenti(1f), 0.001f)
        assertEquals(0f, r.volumenMarcha(0f, 0f), 0.001f)
        assertEquals(1f, r.volumenMarcha(1f, 28f), 0.001f)
    }

    @Test
    fun durante_el_cruce_los_dos_bucles_van_a_las_mismas_vueltas_y_no_hay_un_bajon() {
        var v = 0f
        while (v <= 28f) {
            val rpm = r.rpm(v); val m = r.marcha(rpm)
            if (m > 0.02f && m < 0.98f) {
                // 780 y 2880 son las vueltas de cada grabación.
                assertTrue(abs(780f * r.ritmoRalenti(rpm) / (2880f * r.ritmoMarcha(rpm)) - 1f) < 0.26f, "desafinado a $v m/s")
            }
            val a = r.volumenRalenti(m); val b = r.volumenMarcha(m, v)
            assertTrue(a * a + b * b > 0.45f, "bajón a $v m/s")
            v += 0.25f
        }
    }

    @Test
    fun la_distancia_solo_baja_el_volumen_y_lo_lejano_no_se_oye() {
        assertEquals(1f, r.volumenPorDistancia(0f))
        assertEquals(0f, r.volumenPorDistancia(r.ALCANCE))
        assertEquals(0f, r.volumenPorDistancia(500f))
        for (d in 0..54) assertTrue(r.volumenPorDistancia(d.toFloat()) >= r.volumenPorDistancia(d + 1f))
    }

    @Test
    fun el_lado_sigue_a_la_camara() {
        // Un coche 20 m al este (+x): a la derecha si se mira al norte, enfrente si se mira al este.
        assertEquals(1f, r.lado(20f, 0f, 20f, norte), 0.001f)
        assertEquals(0f, r.lado(20f, 0f, 20f, este), 0.001f)
        assertEquals(-1f, r.lado(20f, 0f, 20f, 2 * este), 0.001f)
        // Al sur (+z) queda a la derecha de quien mira al este.
        assertEquals(1f, r.lado(0f, 20f, 20f, este), 0.001f)
        assertTrue(r.izquierda(1f) < 0.3f && r.derecha(1f) == 1f)
        assertTrue(r.derecha(-1f) < 0.3f && r.izquierda(-1f) == 1f)
        assertTrue(r.izquierda(0f) == 1f && r.derecha(0f) == 1f)
    }

    @Test
    fun un_coche_que_pasa_rozando_no_brinca_de_un_oido_al_otro() {
        assertTrue(abs(r.lado(0.5f, 0f, 0.5f, norte)) < 0.1f)
    }

    @Test
    fun pegar_de_frente_es_choque_y_frenar_a_fondo_no() {
        // De frente contra la pared el juego rebota el coche al 12 % (ver conducir3dTick).
        assertTrue(r.choque(20f, -2.4f, 0.1f) > 0.6f)
        assertTrue(r.choque(7.5f, -0.9f, 0.1f) > 0f)
        assertTrue(r.choque(-10f, 1.2f, 0.1f) > 0f, "también de reversa")
        // Contra otro coche conserva el 35 %.
        assertTrue(r.choque(15f, 5.2f, 0.1f) > 0f)
        assertTrue(r.choque(25f, -3f, 0.1f) > r.choque(10f, -1.2f, 0.1f), "más rápido, más fuerte")
        // El pedal quita hasta 17 m/s cada segundo, aunque la revisión llegue tarde.
        for (dt in listOf(0.1f, 0.2f, 0.35f, 0.8f)) assertEquals(0f, r.choque(20f, 20f - 17f * dt, dt), "frenando, dt=$dt")
        assertEquals(0f, r.choque(10f, 10.6f, 0.1f))
        assertEquals(0f, r.choque(3f, -0.4f, 0.1f), "un topecito")
    }

    @Test
    fun cuando_el_juego_detiene_el_coche_no_es_un_choque() {
        assertEquals(0f, r.choque(20f, 0f, 0.1f))
    }

    @Test
    fun derrapa_en_vuelta_cerrada_o_al_clavar_el_freno_pero_no_despacio() {
        assertTrue(r.derrape(18f, 0.85f, 0f) > 0f)
        assertTrue(r.derrape(18f, -0.85f, 0f) > 0f)
        assertTrue(r.derrape(20f, 0f, 17f) > 0f)
        assertEquals(0f, r.derrape(6f, 2f, 0f), "maniobra despacio")
        assertEquals(0f, r.derrape(25f, 0.1f, 0f), "curva abierta")
        assertEquals(0f, r.derrape(8f, 0f, 17f), "alto en una esquina")
        assertEquals(0f, r.derrape(25f, 0f, 3.3f), "soltar el acelerador")
    }

    @Test
    fun calla_al_morir_al_fallar_la_mision_y_al_cruzar_una_puerta() {
        val e = WorldMapState()
        assertFalse(r.callado(e))
        assertTrue(r.callado(e.copy(showMissionFailed = true)))
        assertTrue(r.callado(e.copy(showWastedScreen = true)))
        assertTrue(r.callado(e.copy(showEscomDoorFade = true)))
        assertTrue(r.callado(e.copy(showMetroFade = true)))
        assertTrue(r.callado(e.copy(showMetrobusFade = true)))
        assertTrue(r.callado(e.copy(showZombiVideo = true)))
    }

    @Test
    fun lo_que_se_repite_no_tiene_descanso_y_lo_suelto_si() {
        for (s in SonidoMundo3d.entries) {
            assertEquals(s.bucle, s.descansoMs == 0L, s.name)
            assertTrue(s.volumen > 0f && s.volumen <= 1f, s.name)
        }
    }
}
