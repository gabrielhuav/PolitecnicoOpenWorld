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
    fun cada_motor_sube_de_tono_y_nunca_se_sale_de_lo_que_android_aguanta() {
        for (f in FamiliaMotor.entries) {
            var antes = 0f
            for (v in 0..28) {
                val rpm = r.rpm(v.toFloat(), f)
                assertTrue(rpm > antes, "$f a $v m/s no subió")
                for (g in listOf(f.rpmRalenti, f.rpmMedia, f.rpmAlta)) assertTrue(r.ritmo(rpm, g) in 0.5f..2f, "$f a $v m/s")
                antes = rpm
            }
            assertEquals(1f, r.ritmo(r.rpm(0f, f), f.rpmRalenti), 0.001f)
            assertEquals(r.rpm(10f, f), r.rpm(-10f, f), 0.001f)
            assertEquals(r.rpm(28f, f), r.rpm(90f, f), 0.001f)
        }
    }

    @Test
    fun parado_va_en_ralenti_y_en_carretera_en_marcha_alta() {
        for (f in FamiliaMotor.entries) {
            assertEquals(0f, r.marcha(r.rpm(0f, f), f), "$f")
            assertEquals(if (f.tieneAlta) 2f else 1f, r.marcha(r.rpm(28f, f), f), 0.001f, "$f")
        }
        assertEquals(1f, r.volumenBucle(0, 0f)); assertEquals(0f, r.volumenBucle(1, 0f)); assertEquals(0f, r.volumenBucle(0, 2f))
        assertEquals(1f, r.volumenBucle(2, 2f))
    }

    @Test
    fun durante_los_cruces_los_bucles_van_afinados_y_no_hay_un_bajon() {
        for (f in FamiliaMotor.entries) for (i in 0..112) {
            val v = i / 4f
            val rpm = r.rpm(v, f); val m = r.marcha(rpm, f)
            val grabado = listOf(f.rpmRalenti, f.rpmMedia, f.rpmAlta)
            var potencia = 0f
            for (b in 0..2) {
                val vol = r.volumenBucle(b, m)
                potencia += vol * vol
                if (vol > 0.15f) assertTrue(abs(grabado[b] * r.ritmo(rpm, grabado[b]) / rpm - 1f) < 0.12f, "$f: bucle $b desafinado a $v m/s")
            }
            assertEquals(1f, potencia, 0.01f, "$f a $v m/s")
        }
    }

    @Test
    fun los_pasos_van_mas_seguidos_al_apurarse_y_no_tabletean() {
        assertTrue(r.entrePasos(1.5f) > r.entrePasos(2.7f))
        for (v in listOf(0.5f, 2.7f, 4f, 6.6f, 12f)) assertTrue(r.entrePasos(v) in 230L..1_000L, "a $v m/s: ${r.entrePasos(v)}")
    }

    @Test
    fun entre_mas_fuerte_el_golpe_mas_grande_el_sonido_y_el_mayor_es_el_de_siempre() {
        assertEquals(
            listOf(SonidoMundo3d.CHOQUE_LEVE, SonidoMundo3d.CHOQUE_MEDIO, SonidoMundo3d.CHOQUE_FUERTE, SonidoMundo3d.CHOQUE),
            listOf(0.4f, 0.55f, 0.7f, 1f).map { r.sonidoDeChoque(it) },
        )
    }

    @Test
    fun las_variantes_van_seguidas_en_la_lista() {
        for (p in Piso3d.entries) for (primero in listOf(p.caminar, p.correr)) for (n in 0 until Piso3d.VARIANTES) {
            assertEquals(primero.name.dropLast(1) + (n + 1), SonidoMundo3d.variante(primero, n).name)
        }
        for ((primero, n) in listOf(
            SonidoMundo3d.GOLPE_PUNO_1 to 3, SonidoMundo3d.GOLPE_PATADA_1 to 2, SonidoMundo3d.GOLPE_FALLADO_1 to 2, SonidoMundo3d.CAIDA_CUERPO_1 to 2, SonidoMundo3d.TRUENO_1 to 3,
        )) for (i in 0 until n) assertEquals(primero.name.dropLast(1) + (i + 1), SonidoMundo3d.variante(primero, i).name)
    }

    @Test
    fun cada_modelo_suena_a_lo_que_es() {
        for ((m, f) in mapOf("vocho" to FamiliaMotor.AIRE, "pesero" to FamiliaMotor.MICROBUS, "camion" to FamiliaMotor.AUTOBUS, "patrulla" to FamiliaMotor.PATRULLA, "tsuru" to FamiliaMotor.SEDAN, "" to FamiliaMotor.SEDAN)) {
            assertEquals(f, FamiliaMotor.de(m), m)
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
    fun los_volumenes_de_fabrica_son_validos() {
        for (x in SonidoMundo3d.entries) assertTrue(x.volumen > 0f && x.volumen <= 1f, x.name)
        for (x in MusicaMundo3d.entries) assertTrue(x.volumen > 0f && x.volumen <= 1f, x.name)
        assertEquals(7, MusicaMundo3d.RADIO.size)
    }
}
