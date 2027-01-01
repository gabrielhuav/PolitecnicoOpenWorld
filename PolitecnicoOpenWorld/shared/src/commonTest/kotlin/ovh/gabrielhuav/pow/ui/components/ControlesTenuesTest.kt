package ovh.gabrielhuav.pow.ui.components

import kotlin.math.PI
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ControlesTenuesTest {
    private fun prendido(ms: Long, desde: Float = 0f, tocando: Boolean = false) = ReglasTenue.prendido(desde, ms, tocando)

    @Test
    fun a_los_tres_segundos_sin_tocar_se_apagan_y_antes_no() {
        assertEquals(1f, prendido(ReglasTenue.PRENDER_MS))
        assertEquals(1f, prendido(3_000))
        assertTrue(prendido(3_200) in 0.4f..0.6f)
        assertEquals(0f, prendido(3_000 + ReglasTenue.APAGAR_MS))
        assertEquals(0f, prendido(60_000))
    }

    @Test
    fun al_tocar_vuelven_en_una_decima_y_sin_brinco() {
        assertEquals(0f, prendido(0))
        assertTrue(prendido(50) in 0.45f..0.55f)
        assertEquals(1f, prendido(100))
        // A medio apagarse, sube desde donde iba.
        assertEquals(0.6f, prendido(0, desde = 0.6f))
        assertEquals(1f, prendido(0, desde = 1f))
    }

    @Test
    fun con_el_dedo_puesto_nunca_se_apagan() {
        for (ms in longArrayOf(100, 3_000, 3_400, 600_000)) assertEquals(1f, prendido(ms, tocando = true))
    }

    @Test
    fun ningun_tiempo_los_saca_de_su_rango() {
        for (ms in longArrayOf(-5_000, -1, 0, 99, 3_001, Long.MAX_VALUE / 2)) for (d in floatArrayOf(0f, 0.5f, 1f)) assertTrue(prendido(ms, d) in 0f..1f)
    }

    @Test
    fun la_opacidad_que_eligio_el_jugador_manda() {
        assertTrue(ReglasTenue.seAtenua(1f))
        assertFalse(ReglasTenue.seAtenua(0.9f))
        val c = ControlesTenues()
        assertEquals(0.7f, EstiloTenue(c, fijo = true).alfa(0.7f, 0.3f), 1e-6f)
        assertEquals(0.35f, EstiloTenue(c, fuerza = 0.5f, fijo = true).alfa(0.7f, 0.3f), 1e-6f)
    }

    @Test
    fun lo_que_se_toca_mide_48_aunque_se_dibuje_mas_chico() {
        // De la escala más chica a la más grande que dejan Ajustes (0.6 a 1.4) y el editor (0.6 a 1.4).
        for (e in floatArrayOf(0.36f, 0.6f, 0.8f, 1f, 1.4f, 1.96f)) {
            val boton = ReglasTenue.tamanoDp(e) * ReglasTenue.BOTON
            assertTrue(ReglasTenue.toqueDp(boton) >= 48f, "escala $e")
            assertTrue(ReglasTenue.toqueDp(boton) >= boton)
        }
    }

    @Test
    fun con_la_escala_de_fabrica_cada_dedo_cae_en_su_boton() {
        val t = ReglasTenue.tamanoDp(1f); val paso = t * ReglasTenue.PASO
        // Del centro de un botón al del vecino hay más que una celda entera.
        assertTrue(hypot(paso, paso) > ReglasTenue.toqueDp(t * ReglasTenue.BOTON))
    }

    @Test
    fun sin_tocar_nada_la_palanca_y_los_botones_tapan_muy_poco_del_mundo() {
        val t = ReglasTenue.tamanoDp(1f).toDouble(); val boton = t * ReglasTenue.BOTON
        val aro = PI * t * 3.0
        val discos = 5 * PI * boton * boton / 4
        for ((ancho, alto) in listOf(914.0 to 411.0, 640.0 to 360.0)) {
            val parte = (aro + discos) / (ancho * alto)
            assertTrue(parte < 0.04, "tapan ${parte * 100} % de $ancho x $alto")
        }
    }
}
