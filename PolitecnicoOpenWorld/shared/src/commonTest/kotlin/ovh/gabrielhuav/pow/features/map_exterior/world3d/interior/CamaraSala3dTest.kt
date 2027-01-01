package ovh.gabrielhuav.pow.features.map_exterior.world3d.interior

import ovh.gabrielhuav.pow.features.map_exterior.world3d.Seguido3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Vista3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.normalizarAngulo
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.tan
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** [Paseo] revisa en cada cuadro que la lente no esté dentro ni detrás de un muro, del techo o de un mueble. */
class CamaraSala3dTest {
    private val edificio = (PaqueteInterior.leer(EdificioDePrueba.bytes()) as LecturaInterior.Listo).paquete

    /** Da una vuelta completa en [segundos], con la mirada inclinada [pitch]. */
    private fun Paseo.girar(segundos: Float, pitch: Float = 0f): Paseo {
        camara.girar(0f, pitch); quieto(0.6f); olvidar()
        val n = (segundos * 60f).toInt(); repeat(n) { camara.girar(Paseo.VUELTA / n, 0f); cuadro(1f / 60f) }
        return this
    }

    /** Junto a una puerta la vuelta pasa por sus cuatro esquinas, y cada una la hace entrar y volver a salir: eso no es temblar. */
    private fun Paseo.sana(que: String, tironMaximo: Float) {
        assertTrue(tiron < tironMaximo, "$que: se movió $tiron m en un cuadro"); assertTrue(tiembla <= maxOf(cuadros / 100 + 1, 4), "$que: fue y vino $tiembla veces en $cuadros cuadros")
        assertTrue(tapados <= cuadros / 50, "$que: no se ve al jugador en $tapados de $cuadros cuadros"); assertTrue(afuera <= cuadros / 50, "$que: el jugador se sale de la pantalla en $afuera de $cuadros cuadros")
    }

    @Test
    fun girar_360_grados_junto_a_una_puerta() {
        val pasillo = SalaDePrueba.pasillo(); var casos = 0
        for (s in listOf(1.2f, 4f, 12f)) for (p in listOf(-0.6f, 0f, 0.5f)) {
            for ((t, x, z) in listOf(Triple(edificio, 4.6f, 4.1f), Triple(edificio, 5.06f, 4.1f), Triple(edificio, 5.5f, 4.1f), Triple(edificio, 5.4f, 3.2f), Triple(edificio, 4.6f, 5.1f),
                Triple(pasillo, 5.06f, 2.5f), Triple(pasillo, 5.45f, 2.5f), Triple(pasillo, 5.4f, 1.8f), Triple(pasillo, 4.2f, 2.9f), Triple(pasillo, 6.6f, 4.5f), Triple(pasillo, 7.06f, 4.5f))) {
                assertFalse(t.bloquea(0, x, z), "($x, $z)")
                Paseo(t, 0, x, z).girar(s, p).sana("vuelta de $s s en ($x, $z) con $p", if (s < 2f) 0.9f else if (s < 5f) 0.35f else 0.14f); casos++
            }
        }
        assertEquals(99, casos)
    }

    @Test
    fun en_un_cuarto_de_2_30_de_alto_nunca_toca_el_techo() {
        for (lado in listOf(2.4f, 4f, 7f)) {
            val t = SalaDePrueba.cuarto(lado, lado, 2.3f).cerrar()
            for (p in listOf(-0.75f, -0.3f, 0f, 0.4f, 0.75f)) for (x in listOf(0.5f, lado / 2f, lado - 0.3f)) Paseo(t, 0, x, x).girar(5f, p).sana("cuarto de $lado con $p en $x", 0.25f)
        }
    }

    @Test
    fun girar_bajo_una_escalera() {
        val t = SalaDePrueba.cuatroPisos()
        for (z in listOf(3.6f, 4.2f, 4.9f)) for (p in listOf(-0.5f, 0f, 0.5f)) {
            assertFalse(t.bloquea(0, 6f, z), "$z")
            Paseo(t, 0, 6f, z).girar(5f, p)
        }
    }

    @Test
    fun sube_y_baja_los_tres_pisos_con_la_camara_detras() {
        val t = SalaDePrueba.cuatroPisos(); val sube = listOf(4.625f to 1.6f, 6f to 1.6f, 6f to 6f, 4.625f to 6f)
        for (v in listOf(1.9f, 3.5f)) {
            val p = Paseo(t, 0, 4.625f, 6f); var y = p.camara.y; var brinco = 0f
            fun ruta(l: List<Pair<Float, Float>>) {
                for ((mx, mz) in l) {
                    var n = 0
                    while (abs(mx - p.piso.x) > 0.03f || abs(mz - p.piso.z) > 0.03f) {
                        val dx = mx - p.piso.x; val dz = mz - p.piso.z; val d = hypot(dx, dz); val k = minOf(d, v / 60f) / d
                        // El dedo gira la cámara hacia donde se camina.
                        val dif = normalizarAngulo(atan2(dx, -dz) - p.camara.yaw); p.camara.girar(dif * 0.06f, 0f)
                        assertTrue(p.paso(dx * k, dz * k), "no cabe en (${p.piso.x}, ${p.piso.z}) del ${p.piso.nivel}"); assertTrue(n++ < 1000)
                        brinco = max(brinco, abs(p.camara.y - y)); y = p.camara.y
                    }
                }
            }
            repeat(3) { ruta(sube) }; assertEquals(3, p.piso.nivel)
            repeat(3) { ruta(listOf(6f to 6f, 6f to 1.6f, 4.625f to 1.6f, 4.625f to 6f)) }; assertEquals(0, p.piso.nivel)
            assertTrue(brinco < 0.17f, "la cámara brincó $brinco m hacia arriba o abajo en un cuadro")
            // En cada una de las 24 vueltas de la ruta la esquina la mete y la deja salir; fuera de eso, casi nunca.
            assertTrue(p.tiembla < 24 + p.cuadros / 200, "fue y vino ${p.tiembla} veces en ${p.cuadros}")
            assertTrue(p.tapados < p.cuadros / 25, "no se ve al jugador en ${p.tapados} de ${p.cuadros} cuadros")
        }
    }

    @Test
    fun quieta_no_se_mueve_ni_un_milimetro() {
        val r = Random(7)
        for (t in listOf(edificio, SalaDePrueba.pasillo(), SalaDePrueba.cuarto(2.4f, 2.4f, 2.3f).cerrar())) repeat(40) {
            var x: Float; var z: Float
            do { x = r.nextFloat() * t.ancho; z = r.nextFloat() * t.fondo } while (t.bloquea(0, x, z))
            val p = Paseo(t, 0, x, z, r.nextFloat() * 6.28f); p.camara.girar(0f, r.nextFloat() * 1.2f - 0.6f); p.quieto(4f); p.olvidar(); p.quieto(1.5f)
            assertTrue(p.tiron < 1e-3f, "en ($x, $z) se siguió moviendo ${p.tiron} m por cuadro")
        }
    }

    @Test
    fun no_atraviesa_un_librero_y_pasa_por_encima_de_una_mesa() {
        fun con(alto: Float): Paseo { val t = SalaDePrueba.cuarto(6f, 6f, 3f).mueble(0, 0.125f, 4f, 6.125f, 4.5f, alto).cerrar(); return Paseo(t, 0, 3f, 3.2f).apply { quieto(2f) } }
        assertTrue(con(2f).camara.z < 3.95f, "el librero la para"); assertTrue(con(1.5f).camara.z < 3.95f)
        val mesa = con(0.75f).camara
        assertTrue(mesa.z > 5.4f, "por encima de la mesa llega hasta ${mesa.z}"); assertTrue(mesa.y > 0.9f)
        // Ni saltando por encima: un librero de 1.8 tapa aunque la cámara mire muy desde arriba.
        val t = SalaDePrueba.pasillo(); for (p in listOf(-0.75f, 0f, 0.75f)) Paseo(t, 0, 4.2f, 4.2f).girar(4f, p)
    }

    @Test
    fun con_poco_lugar_pasa_sobre_el_hombro() {
        val ancho = Paseo(SalaDePrueba.cuarto(8f, 8f, 3f).cerrar(), 0, 4f, 4f).apply { quieto(2f) }
        assertEquals(2.62f, ancho.distancia, 0.1f); assertFalse(ancho.camara.encima)
        assertTrue(ancho.camara.x - 4f in 0.25f..0.35f, "sobre el hombro derecho")
        // De espaldas a una pared a 60 cm, en un cuarto de menos de 3 m.
        val t = SalaDePrueba.cuarto(2.6f, 2.6f, 2.6f).cerrar(); val p = Paseo(t, 0, 1.4f, 2.1f).apply { quieto(2f) }; val c = p.camara
        assertTrue(c.y > p.piso.y + 1.6f, "sube a ${c.y}"); assertTrue(c.x - p.piso.x > 0.36f, "se abre ${c.x - p.piso.x} m"); assertTrue(c.fov > ancho.camara.fov + 0.05f)
        assertTrue(p.distancia < 0.8f)
        // Con la pared del lado derecho, mira por el izquierdo.
        val q = Paseo(SalaDePrueba.cuarto(5f, 6f, 3f).cerrar(), 0, 4.8f, 2f).apply { quieto(2f) }
        assertTrue(q.camara.x < 4.95f && q.distancia > 2.3f, "pegado a la pared derecha queda en ${q.camara.x}, a ${q.distancia} m")
    }

    @Test
    fun paseo_al_azar_por_todos_lados() {
        for ((k, t) in listOf(edificio, SalaDePrueba.cuatroPisos(), SalaDePrueba.pasillo(), SalaDePrueba.cuarto(2.5f, 3f, 2.3f).cerrar()).withIndex()) for (v in Vista3d.entries) {
            val r = Random(100 + k); var n: Int; var x: Float; var z: Float
            repeat(6) {
                do { n = r.nextInt(t.nNiveles); x = r.nextFloat() * t.ancho; z = r.nextFloat() * t.fondo } while (t.bloquea(n, x, z))
                // Desde arriba no choca con nada: ahí solo importa que siga al jugador.
                val p = Paseo(t, n, x, z, r.nextFloat() * 6.28f); if (v != Vista3d.CHINATOWN) p.camara.cambiarVista(v)
                var rumbo = r.nextFloat() * 6.28f; var giro = 0f; var cabeceo = 0f; var vel = 2f
                repeat(900) { i ->
                    if (i % 45 == 0) { giro = (r.nextFloat() - 0.5f) * 0.12f; cabeceo = (r.nextFloat() - 0.5f) * 0.06f; vel = r.nextFloat() * 3.5f }
                    p.camara.girar(giro, cabeceo)
                    if (!p.paso(sin(rumbo) * vel / 60f, -cos(rumbo) * vel / 60f)) rumbo = r.nextFloat() * 6.28f
                }
                if (v == Vista3d.TERCERA) assertTrue(p.masCerca > 0.02f)
            }
        }
    }

    @Test
    fun primera_persona_y_desde_arriba() {
        val p = Paseo(edificio, 0, 2f, 3f, 1f); val c = p.camara; c.cambiarVista(Vista3d.PRIMERA); p.quieto(0.5f)
        assertEquals(1.62f, c.y, 0.01f); assertTrue(c.encima); assertEquals(1f, c.yaw, 1e-3f, "sigue viendo hacia donde veía"); assertTrue(p.distancia <= 0.101f)
        // De cara a la pared los ojos no la cruzan.
        for (x in listOf(1.05f, 1.3f)) Paseo(SalaDePrueba.cuarto(3f, 3f, 2.3f).cerrar(), 0, x, 0.44f).apply { camara.cambiarVista(Vista3d.PRIMERA) }.girar(3f, 0.9f)
        val a = CamaraSala3d(ObstaculosSala(edificio)); a.mirarA(1f); a.cambiarVista(Vista3d.CHINATOWN)
        val s = Seguido3d().apply { x = 8f; y = 3.4f; z = 6f }
        repeat(60) { a.actualizar(1f / 60f, s, 1, 2f) }
        assertEquals(1, a.nivel); assertFalse(a.encima); assertTrue(a.y > 12f && a.pitch < -1f); assertTrue(a.veria(8f, 6f) && !a.veria(40f, 6f))
        // El jugador al centro: la mirada pasa por él.
        val k = (a.y - 4.2f) / -tan(a.pitch); assertEquals(8f, a.x + sin(a.yaw) * k, 0.05f); assertEquals(6f, a.z - cos(a.yaw) * k, 0.05f)
    }

    @Test
    fun en_una_pantalla_vertical_abre_el_campo_de_vision() {
        val p = Paseo(edificio, 0, 2f, 3f, aspecto = 0.5f); p.quieto(1f)
        assertTrue(p.camara.fov > 1.5f); assertTrue(2f * atan(tan(p.camara.fov / 2f) * 0.5f) > 0.95f, "al menos 56 grados de lado a lado")
    }

    @Test
    fun la_sacudida_se_acaba_y_no_mueve_la_lente() {
        val p = Paseo(edificio, 0, 2f, 3f); p.quieto(2f); val x = p.camara.x; val pitch = p.camara.pitch
        p.camara.sacudir(1f); p.quieto(0.05f); assertTrue(abs(p.camara.pitch - pitch) > 1e-3f); assertEquals(x, p.camara.x, 1e-4f)
        p.quieto(2f); assertEquals(pitch, p.camara.pitch, 1e-3f)
    }
}
