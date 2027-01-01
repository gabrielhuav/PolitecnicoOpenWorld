package ovh.gabrielhuav.pow.features.map_exterior.world3d

import ovh.gabrielhuav.pow.domain.models.survival.Weather
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** La normal que va en `w`, el color al que se le quita la luz pintada y el sol de cada hora. */
class Luz3dTest {
    private fun w(m: MallaLista, i: Int) = (m.vertices[i * BYTES_VERTICE + 6].toInt() and 255) or (m.vertices[i * BYTES_VERTICE + 7].toInt() shl 8)
    private fun rojo(m: MallaLista, i: Int) = m.vertices[i * BYTES_VERTICE + 12].toInt() and 255
    private fun normal(m: MallaLista, i: Int) = FloatArray(3).also { Normal3d.abrir(w(m, i) shr 3, Normal3d.MUNDO, it) }

    @Test
    fun la_normal_va_y_vuelve_casi_igual_y_los_ejes_exactos() {
        val n = FloatArray(3)
        for (e in listOf(floatArrayOf(1f, 0f, 0f), floatArrayOf(-1f, 0f, 0f), floatArrayOf(0f, 1f, 0f), floatArrayOf(0f, -1f, 0f), floatArrayOf(0f, 0f, 1f), floatArrayOf(0f, 0f, -1f)))
            for (pasos in intArrayOf(Normal3d.MUNDO, Normal3d.ACTOR)) {
                Normal3d.abrir(Normal3d.pegar(e[0], e[1], e[2], pasos), pasos, n)
                for (k in 0..2) assertEquals(e[k], n[k], 1e-5f)
            }
        val az = Azar(5L)
        repeat(4000) {
            val x = az.entre(-1f, 1f); val y = az.entre(-1f, 1f); val z = az.entre(-1f, 1f); val l = sqrt(x * x + y * y + z * z)
            if (l < 0.1f) return@repeat
            for ((pasos, minimo) in listOf(Normal3d.MUNDO to 0.997f, Normal3d.ACTOR to 0.986f)) {
                val q = Normal3d.pegar(x / l, y / l, z / l, pasos)
                assertTrue(q in 0 until 4 * (pasos + 1) * (pasos + 1))
                Normal3d.abrir(q, pasos, n)
                assertTrue((n[0] * x + n[1] * y + n[2] * z) / l > minimo, "$x $y $z con $pasos pasos da ${n.toList()}")
            }
        }
    }

    @Test
    fun la_marca_y_la_normal_caben_en_un_entero_corto_positivo() {
        for (m in 0..7) for (y in listOf(1f, -1f)) {
            val w = Normal3d.deMundo(m, 0.3f, y, -0.6f)
            assertTrue(w in 0..32767); assertEquals(m, w and 7)
        }
    }

    @Test
    fun una_pared_guarda_hacia_donde_mira_y_se_queda_sin_luz_pintada() {
        // Cuatro paredes de frente a cada punto cardinal: con luz pintada salían de cuatro tonos; ahora, del mismo.
        for (p in listOf(floatArrayOf(0f, 0f, 4f, 0f, 0f, 1f), floatArrayOf(4f, 0f, 0f, 0f, 0f, -1f), floatArrayOf(0f, 4f, 0f, 0f, 1f, 0f), floatArrayOf(0f, 0f, 0f, 4f, -1f, 0f))) {
            val m = Malla3d(0f, 0f).also { it.pared(Capa.SOLIDO, Celda.block, p[0], p[1], p[2], p[3], 0f, 3f, 0xC8C8C8) }.lista()
            val n = normal(m, 0)
            assertEquals(p[4], n[0], 1e-5f); assertEquals(0f, n[1], 1e-5f); assertEquals(p[5], n[2], 1e-5f)
            for (i in 0..3) assertTrue(abs(rojo(m, i) - 0xC8) <= 2, "tono ${rojo(m, i)}")
        }
        val piso = Malla3d(0f, 0f).also { it.piso(Capa.SUELO, Celda.concreto, floatArrayOf(0f, 0f, 4f, 0f, 4f, 4f, 0f, 4f), 0f, 0xC8C8C8, 4f) }.lista()
        assertEquals(1f, normal(piso, 0)[1], 1e-5f); assertEquals(0xC8, rojo(piso, 0))
    }

    @Test
    fun un_modelo_girado_gira_tambien_su_normal() {
        val capas = IntArray(Capa.TOTAL * 2).also { it[Capa.SOLIDO * 2 + 1] = 3 }
        // Un triángulo que mira al frente del modelo (+z); con rumbo 90 grados su frente da al oriente.
        val cara = Modelo3d("cara", 3, floatArrayOf(0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f, 0f), FloatArray(6), ByteArray(12) { 100 }, ByteArray(3), intArrayOf(0, 1, 2), capas, emptyList(), ParteP3d(), nor = floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f))
        val n = normal(Malla3d(0f, 0f).also { it.modelo(cara, 0f, 0f, 0f, (kotlin.math.PI / 2).toFloat()) }.lista(), 0)
        assertTrue(n[0] > 0.999f, "mira a ${n.toList()}")
    }

    @Test
    fun una_lamina_de_doble_cara_no_se_queda_sin_normal() {
        val p = floatArrayOf(0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f, 0f); val i = intArrayOf(0, 1, 2, 0, 2, 1)
        val n = Normal3d.calcular(3, 6, { k, e -> p[k * 3 + e] }, { i[it] })
        assertEquals(1f, abs(n[2]), 1e-5f)
    }

    /** Arma a mano un campus de una zona: dos pisos iguales, uno con sombra pintada, y una pared con ventana. */
    private fun campus(): PaqueteP3d {
        val b = ByteArray(12 * BYTES_VERTICE + 36 * 2)
        fun corto(o: Int, v: Int) { b[o] = v.toByte(); b[o + 1] = (v shr 8).toByte() }
        fun vertice(k: Int, x: Int, y: Int, z: Int, w: Int, tono: Int) {
            val o = k * BYTES_VERTICE
            corto(o, x); corto(o + 2, y); corto(o + 4, z); corto(o + 6, w); corto(o + 8, (Celda.pasto.u0 * 65535f).toInt() + 300); corto(o + 10, (Celda.pasto.v0 * 65535f).toInt() + 300)
            for (c in 12..14) b[o + c] = tono.toByte()
        }
        val claro = (200 * LuzPs1.ARRIBA).toInt()
        for (q in 0..1) { val t = if (q == 0) claro else claro * 64 / 100; val x = q * 400; vertice(q * 4, x, 12, 400, 0, t); vertice(q * 4 + 1, x + 400, 12, 400, 0, t); vertice(q * 4 + 2, x + 400, 12, 0, 0, t); vertice(q * 4 + 3, x, 12, 0, 0, t) }
        val s = (200 * LuzPs1.cara(0f, 0f, 1f)).toInt()
        vertice(8, 0, 0, 0, Marca3d.VENTANA, s); vertice(9, 400, 0, 0, Marca3d.VENTANA, s); vertice(10, 400, 300, 0, Marca3d.VENTANA, s); vertice(11, 0, 300, 0, Marca3d.VENTANA, s)
        for (q in 0..2) intArrayOf(0, 1, 2, 0, 2, 3).forEachIndexed { k, v -> corto(12 * BYTES_VERTICE + (q * 6 + k) * 2, q * 4 + v) }
        return PaqueteP3d(CabeceraP3d(zonas = listOf(ParteP3d(nv = 12, i = 12 * BYTES_VERTICE, ni = 18, capas = listOf(listOf(0, 12), listOf(12, 0), listOf(12, 6))))), b, 0)
    }

    @Test
    fun un_campus_se_sella_una_sola_vez_y_su_sombra_pintada_casi_desaparece() {
        val p = campus().sellarMundo(); val m = p.malla(p.cabecera.zonas[0])
        assertEquals(1f, normal(m, 0)[1], 1e-5f); assertEquals(1f, normal(m, 8)[2], 1e-5f)
        assertTrue(abs(rojo(m, 0) - 200) <= 2); assertTrue(abs(rojo(m, 8) - 200) <= 2)
        // Traía 64 % de la luz; queda cerca del 90 %.
        assertTrue(rojo(m, 4) / 200f in 0.86f..0.93f, "quedó en ${rojo(m, 4)}")
        assertTrue((w(m, 8) and 7) in setOf(Marca3d.VENTANA, Marca3d.VENTANA_FRIA, Marca3d.VENTANA_APAGADA))
        assertEquals(1, (8..11).map { w(m, it) and 7 }.toSet().size, "una ventana no se prende a medias")
        val antes = p.bytes.copyOf()
        assertTrue(p.sellado); p.sellarMundo()
        assertTrue(antes.contentEquals(p.bytes))
    }

    @Test
    fun de_noche_se_prende_menos_de_la_mitad_de_las_ventanas() {
        var n = 0; var prendidas = 0; var frias = 0
        for (x in 0 until 60) for (piso in 0..3) for (z in 0 until 6) {
            n++
            when (Ventanas3d.marca(x * 4f + 2f, piso * 3f + 1.5f, z * 11f)) { Marca3d.VENTANA -> prendidas++; Marca3d.VENTANA_FRIA -> { prendidas++; frias++ } }
        }
        assertTrue(prendidas / n.toFloat() in 0.34f..0.50f, "$prendidas de $n"); assertTrue(frias in n / 30..n / 6, "$frias de $n")
    }

    private fun en(hora: Float, clima: Weather = Weather.CLEAR) = Ambiente3d().also { it.actualizar(hora, 0.1f, clima) }

    @Test
    fun el_sol_sale_al_oriente_se_mete_al_poniente_y_la_sombra_nunca_es_infinita() {
        var h = 0f
        while (h < 24f) {
            val a = en(h); val d = a.dir
            assertEquals(1f, d[0] * d[0] + d[1] * d[1] + d[2] * d[2], 1e-3f)
            val largo = sqrt(d[0] * d[0] + d[2] * d[2]) / d[1]
            assertTrue(largo <= 1f / Ambiente3d.ELEVACION_MINIMA + 1e-3f, "a las $h la sombra mide $largo")
            assertTrue(a.fuerza in 0f..1f); for (k in 0..2) { assertTrue(a.sol[k] in 0f..1.2f); assertTrue(a.cielo[k] > 0.1f) }
            h += 0.25f
        }
        assertTrue(en(8f).dir[0] > 0.5f); assertTrue(en(17f).dir[0] < -0.5f)
        fun largo(x: Float) = en(x).dir.let { sqrt(it[0] * it[0] + it[2] * it[2]) / it[1] }
        assertTrue(largo(8f) > 1.5f); assertTrue(largo(12.75f) < 0.7f); assertTrue(largo(17.5f) > 1.5f)
    }

    @Test
    fun el_cambio_de_sol_a_luna_pasa_sin_sombras_y_sin_brinco() {
        var antes = en(18f); var h = 18f
        while (h < 21f) {
            h += 0.05f
            val a = en(h)
            // La dirección solo puede brincar cuando no hay quien eche sombra.
            val junto = a.dir[0] * antes.dir[0] + a.dir[1] * antes.dir[1] + a.dir[2] * antes.dir[2]
            if (junto < 0.99f) assertTrue(a.fuerza < 0.02f && antes.fuerza < 0.02f, "brinca a las $h")
            antes = a
        }
    }

    @Test
    fun la_lluvia_quita_las_sombras() {
        assertEquals(1f, en(13f).fuerza, 1e-3f); assertEquals(0f, en(13f, Weather.RAIN).fuerza, 1e-3f)
        assertTrue(en(13f, Weather.FOG).fuerza in 0.1f..0.5f)
        assertTrue(en(13f, Weather.RAIN).sol.all { it == 0f })
    }

    @Test
    fun la_neblina_cierra_la_vista_en_cualquier_calidad_y_despejado_llega_hasta_el_fondo() {
        for (c in Calidad3d.entries) {
            val n = en(9f, Weather.FOG); val d = en(9f)
            assertTrue(n.nieblaDesde(c.lejos) + n.nieblaAncho(c.lejos) < 90f, "$c")
            assertEquals(c.lejos * 0.92f, d.nieblaDesde(c.lejos) + d.nieblaAncho(c.lejos), 1e-2f)
            assertTrue(en(9f, Weather.RAIN).nieblaAncho(c.lejos) in n.nieblaAncho(c.lejos)..d.nieblaAncho(c.lejos))
        }
    }

    @Test
    fun de_dia_el_sol_manda_y_de_noche_queda_azul() {
        for (h in listOf(9f, 13f, 16.5f, 18f)) {
            val a = en(h)
            assertTrue((a.cielo[1] + a.sol[1]) / a.cielo[1] > 2f, "a las $h casi no hay contraste")
            // La sombra siempre más fría que lo asoleado, aunque a las seis de la tarde ya no sea azul.
            assertTrue(a.sol[0] > a.sol[2] && a.cielo[2] / a.cielo[0] > 1.25f * a.sol[2] / a.sol[0], "a las $h la sombra y el sol son del mismo color")
        }
        val n = en(23f); assertEquals(1f, n.noche, 1e-3f); assertTrue(n.cielo[2] > n.cielo[0] * 1.5f)
    }
}
