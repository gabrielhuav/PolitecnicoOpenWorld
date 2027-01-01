package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.math.PI
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A pie según la palanca y el manejo del coche en 3D. El mapa plano usa sus propias reglas (`VehicleDriving`). */
class Manejo3dTest {
    @Test
    fun la_palanca_a_medias_camina_y_a_fondo_trota_sin_ir_y_venir() {
        assertFalse(Movimiento3d.trota(0.5f, false)); assertTrue(Movimiento3d.trota(1f, false))
        assertTrue(Movimiento3d.trota(0.6f, true)); assertFalse(Movimiento3d.trota(0.6f, false))
        assertTrue(Movimiento3d.CAMINAR < Movimiento3d.TROTAR && Movimiento3d.TROTAR < Movimiento3d.CORRER)
    }

    @Test
    fun mientras_mas_rapido_mas_abierta_la_curva() {
        fun porSegundo(v: Double) = Movimiento3d.giroMaximo(v) / Movimiento3d.TICK
        assertEquals(46.0, porSegundo(10.0), 1.0); assertEquals(16.4, porSegundo(28.0), 0.5); assertEquals(porSegundo(10.0), porSegundo(-10.0))
        assertTrue(porSegundo(0.0) > 1000.0, "parado no estorba")
    }

    @Test
    fun el_volante_llega_suave_y_vuelve_al_centro() {
        var v = 0f; val paso = ArrayList<Float>()
        repeat(15) { val n = Movimiento3d.volante(v, 1f); paso.add(n - v); v = n }
        assertTrue(paso.max() < 0.3f && v > 0.95f, "primer tirón ${paso.max()}, al medio segundo $v")
        repeat(20) { v = Movimiento3d.volante(v, 0f) }; assertEquals(0f, v)
    }

    @Test
    fun la_sacudida_crece_con_el_golpe_y_un_roce_no_se_siente() {
        assertEquals(0f, Movimiento3d.sacudida(3.0)); assertEquals(Movimiento3d.sacudida(9.0), Movimiento3d.sacudida(-9.0))
        var antes = 0f
        for (v in 5..28) { val s = Movimiento3d.sacudida(v.toDouble()); assertTrue(s > antes, "a $v"); antes = s }
        assertTrue(antes <= 1.2f)
    }

    @Test
    fun un_coche_acelerando_sin_moverse_se_zafa_y_uno_que_avanza_o_espera_no() {
        val a = Atorado3d(); var veces = 0
        repeat(70) { if (a.revisar(5f, 5f, true)) veces++ }
        assertEquals(2, veces, "una vez por segundo")
        val b = Atorado3d(); repeat(200) { assertFalse(b.revisar(5f, 5f, false)) }
        val c = Atorado3d(); repeat(200) { assertFalse(c.revisar(it * 0.05f, 0f, true)) }
        // Vibrar contra la pared no cuenta como avanzar.
        val d = Atorado3d(); assertTrue((0..40).any { d.revisar(if (it % 2 == 0) 0f else 0.1f, 0f, true) })
    }

    @Test
    fun el_empujon_va_hacia_el_centro_de_la_calle() {
        val plan = CiudadPlan(listOf(Calle3d(1, floatArrayOf(0f, -100f, 0f, 100f), 3.5f, TipoCalle.CALLE)), emptyList(), emptyList())
        assertEquals(PI.toFloat() / 2f, plan.haciaLaCalle(-5f, 0f), 0.01f); assertEquals(-PI.toFloat() / 2f, plan.haciaLaCalle(5f, 20f), 0.01f)
    }
}
