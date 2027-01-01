package ovh.gabrielhuav.pow.features.map_exterior.world3d

import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class Matematica3dTest {
    private val proy = Proyeccion3d(19.50325, -99.18730)

    @Test
    fun la_proyeccion_va_y_vuelve_y_respeta_los_puntos_cardinales() {
        assertTrue(proy.x(proy.lon0 + 0.001) > 100f, "el este es +x")
        assertTrue(proy.z(proy.lat0 + 0.001) < -100f, "el norte es -z")
        val g = proy.geo(812.5f, -431.25f)
        assertEquals(812.5f, proy.x(g.longitude), 0.02f)
        assertEquals(-431.25f, proy.z(g.latitude), 0.02f)
    }

    @Test
    fun la_palanca_hacia_arriba_avanza_hacia_donde_mira_la_camara() {
        for (yaw in listOf(0f, 1f, -2.4f, 3.1f)) {
            val rumbo = rumboDeAnguloMatematico(anguloMundoDeJoystick(PI / 2, yaw))
            assertEquals(0f, normalizarAngulo(rumbo - yaw), 1e-4f)
            // Derecha del control = 90 grados a la derecha de la mirada.
            val lado = rumboDeAnguloMatematico(anguloMundoDeJoystick(0.0, yaw))
            assertEquals((PI / 2).toFloat(), normalizarAngulo(lado - yaw), 1e-4f)
        }
    }

    private fun ver(yaw: Float, pitch: Float, x: Float, y: Float, z: Float): FloatArray {
        val p = FloatArray(16); val v = FloatArray(16); val m = FloatArray(16)
        Mat4.perspectiva(p, 1f, 1.6f, 0.2f, 300f); Mat4.vista(v, yaw, pitch); Mat4.multiplicar(m, p, v)
        val w = m[3] * x + m[7] * y + m[11] * z + m[15]
        return floatArrayOf((m[0] * x + m[4] * y + m[8] * z + m[12]) / w, (m[1] * x + m[5] * y + m[9] * z + m[13]) / w, w)
    }

    @Test
    fun la_camara_pone_cada_cosa_en_su_lado_de_la_pantalla() {
        val norte = ver(0f, 0f, 0f, 0f, -20f)
        assertEquals(0f, norte[0], 1e-4f); assertEquals(0f, norte[1], 1e-4f); assertTrue(norte[2] > 0f)
        assertTrue(ver(0f, 0f, 5f, 0f, -20f)[0] > 0f, "mirando al norte, el este queda a la derecha")
        assertTrue(ver(0f, 0f, 0f, 5f, -20f)[1] > 0f, "lo alto queda arriba")
        assertEquals(0f, ver((PI / 2).toFloat(), 0f, 20f, 0f, 0f)[0], 1e-4f)
        assertTrue(ver(0f, -0.5f, 0f, 0f, -20f)[1] > 0f, "al bajar la vista, el horizonte sube")
    }

    @Test
    fun el_recorte_deja_pasar_lo_de_enfrente_y_quita_lo_de_atras() {
        val p = FloatArray(16); val v = FloatArray(16); val m = FloatArray(16)
        Mat4.perspectiva(p, 1f, 1.6f, 0.2f, 300f); Mat4.vista(v, 0.7f, -0.2f); Mat4.multiplicar(m, p, v)
        val f = Frustum().also { it.desde(m) }
        val ax = kotlin.math.sin(0.7f) * 30f; val az = -kotlin.math.cos(0.7f) * 30f
        assertTrue(f.esfera(ax, 0f, az, 1f)); assertFalse(f.esfera(-ax, 0f, -az, 1f))
        assertTrue(f.caja(ax - 1, -1f, az - 1, ax + 1, 1f, az + 1)); assertFalse(f.caja(-ax - 1, -1f, -az - 1, -ax + 1, 1f, -az + 1))
        assertFalse(f.esfera(ax * 20, 0f, az * 20, 1f), "más lejos que el fondo")
    }

    private fun areaTriangulos(p: FloatArray): Float {
        val t = triangular(p); var s = 0f
        for (k in t.indices step 3) {
            val a = t[k]; val b = t[k + 1]; val c = t[k + 2]
            val d = (p[b * 2] - p[a * 2]) * (p[c * 2 + 1] - p[a * 2 + 1]) - (p[b * 2 + 1] - p[a * 2 + 1]) * (p[c * 2] - p[a * 2])
            assertTrue(d < 0f, "todos los triángulos miran hacia arriba")
            s -= d / 2f
        }
        return s
    }

    @Test
    fun triangular_cubre_el_poligono_sin_importar_el_sentido_ni_los_huecos() {
        val cuadro = floatArrayOf(0f, 0f, 10f, 0f, 10f, 4f, 0f, 4f)
        assertEquals(40f, areaTriangulos(cuadro), 1e-3f)
        val ele = floatArrayOf(0f, 0f, 10f, 0f, 10f, 3f, 3f, 3f, 3f, 9f, 0f, 9f)
        assertEquals(48f, areaTriangulos(ele), 1e-3f)
        val alReves = FloatArray(ele.size) { i -> val n = ele.size / 2; ele[(n - 1 - i / 2) * 2 + i % 2] }
        assertEquals(48f, areaTriangulos(alReves), 1e-3f)
        assertEquals(0, triangular(floatArrayOf(0f, 0f, 1f, 1f)).size)
    }

    @Test
    fun el_azar_es_igual_en_todos_los_telefonos() {
        val a = Azar(77); val b = Azar(77); val c = Azar(78)
        val la = List(200) { a.f() }
        assertEquals(la, List(200) { b.f() })
        assertFalse(la == List(200) { c.f() })
        assertTrue(la.all { it >= 0f && it < 1f })
        assertTrue(abs(la.average() - 0.5) < 0.1)
    }

    @Test
    fun el_diccionario_de_celdas_responde_igual_que_uno_comun() {
        val r = Random(5); val mio = MapaCeldas<String>(8); val comun = HashMap<Long, String>()
        repeat(6000) {
            val k = RejillaCalles.clave(r.nextInt(-60, 60), r.nextInt(-60, 60))
            if (r.nextInt(3) > 0) { mio[k] = "v$it"; comun[k] = "v$it" }
            assertEquals(comun[k], mio[k])
        }
        assertEquals(comun.size, mio.n)
        assertEquals(comun.values.sorted(), mio.valores().sorted())
        assertNull(mio[RejillaCalles.clave(9000, 9000)])
        assertEquals("nuevo", mio.obtener(RejillaCalles.clave(9000, 9000)) { "nuevo" })
        assertEquals("nuevo", mio.obtener(RejillaCalles.clave(9000, 9000)) { "otro" })
    }

    @Test
    fun el_indice_de_calles_da_la_misma_distancia_que_medirlas_todas() {
        val r = Random(11)
        val calles = List(60) { i ->
            val x = r.nextFloat() * 600 - 300; val z = r.nextFloat() * 600 - 300
            Calle3d(i.toLong(), floatArrayOf(x, z, x + r.nextFloat() * 160 - 80, z + r.nextFloat() * 160 - 80, x + r.nextFloat() * 200 - 100, z + 90), 2f + r.nextFloat() * 5, TipoCalle.CALLE)
        }
        val rejilla = RejillaCalles(calles)
        repeat(3000) {
            val x = r.nextFloat() * 800 - 400; val z = r.nextFloat() * 800 - 400
            var m = RejillaCalles.ALCANCE
            for (c in calles) for (i in 0 until c.nPuntos - 1) {
                val d = kotlin.math.sqrt(distancia2Segmento(x, z, c.p[i * 2], c.p[i * 2 + 1], c.p[i * 2 + 2], c.p[i * 2 + 3])) - c.mitad
                if (d < m) m = d
            }
            assertEquals(m, rejilla.borde(x, z), 0.01f)
            if (abs(m - 1.5f) > 0.02f) assertEquals(m < 1.5f, rejilla.cerca(x, z, 1.5f))
        }
    }

    @Test
    fun la_distancia_entre_segmentos_es_cero_solo_si_se_cruzan() {
        assertEquals(0f, distanciaSegmentos(-5f, 0f, 5f, 0f, 0f, -5f, 0f, 5f), 1e-4f)
        assertEquals(3f, distanciaSegmentos(-5f, 0f, 5f, 0f, -2f, 3f, 9f, 3f), 1e-4f)
        assertEquals(5f, distanciaSegmentos(0f, 0f, 4f, 0f, 7f, 4f, 20f, 9f), 1e-4f)
    }

    @Test
    fun donde_dos_calles_se_juntan_sus_suelos_van_a_otra_altura_o_son_iguales() {
        // Cuadrícula con una diagonal que toca a todas: no alcanzan los escalones y alguna tiene que ceder su material.
        val calles = List(24) { k ->
            val d = (k / 2 - 6) * 30f
            Calle3d(k.toLong(), if (k % 2 == 0) floatArrayOf(-200f, d, 200f, d) else floatArrayOf(d, -200f, d, 200f), 4f, if (k % 7 == 0) TipoCalle.AVENIDA else TipoCalle.CALLE, "calle $k")
        } + Calle3d(99, floatArrayOf(-200f, -190f, 200f, 195f), 2f, TipoCalle.PEATONAL, "andador")
        val suelos = SuelosCiudad(calles, RejillaCalles(calles), calles.indices.toList())
        for (i in calles.indices) for (j in 0 until i) {
            val a = calles[i].p; val b = calles[j].p
            if (distanciaSegmentos(a[0], a[1], a[2], a[3], b[0], b[1], b[2], b[3]) > 0f) continue
            assertTrue(abs(suelos.altoAcera(i) - suelos.altoAcera(j)) > 0.009f || suelos.acera(i) == suelos.acera(j), "banquetas de $i y $j")
            if (!calles[i].autos || !calles[j].autos) continue
            assertTrue(abs(suelos.altoArroyo(i) - suelos.altoArroyo(j)) > 0.009f || suelos.arroyo(i) == suelos.arroyo(j), "arroyos de $i y $j")
            assertTrue(suelos.altoArroyo(i) < SuelosCiudad.ALTO_CRUCE - 0.009f, "el cruce tapa los arroyos")
        }
    }

    @Test
    fun caminar_resbala_por_la_pared_en_vez_de_quedarse_pegado() {
        val aqui = GeoPoint(proy.lat0, proy.lon0)
        val libre = assertNotNull(Movimiento3d.paso(aqui, 0.0, 1.0) { false })
        assertEquals(1f, proy.x(libre.longitude), 0.01f)
        // Pared al este: caminando en diagonal se avanza al norte o al sur, sin atravesarla.
        val roza = assertNotNull(Movimiento3d.paso(aqui, 0.35, 1.0) { proy.x(it.longitude) > 0.2f })
        assertTrue(proy.x(roza.longitude) <= 0.2f)
        assertTrue(hypot(proy.x(roza.longitude), proy.z(roza.latitude)) > 0.3f, "se mueve de verdad")
        assertNull(Movimiento3d.paso(aqui, 0.0, 1.0) { true })
    }

    @Test
    fun el_velocimetro_marca_la_velocidad_real() {
        assertEquals(101, Movimiento3d.kmh(Movimiento3d.COCHE_MAX_GRADOS))
        assertEquals(0, Movimiento3d.kmh(0.0))
        assertEquals(Movimiento3d.kmh(1e-6), Movimiento3d.kmh(-1e-6))
    }

    @Test
    fun la_palanca_del_coche_gira_y_acelera() {
        assertNull(Movimiento3d.palanca(0.05f, 0.1f))
        val i = assertNotNull(Movimiento3d.palanca(-0.9f, -0.8f))
        assertTrue(i.gas && i.steerLeft && !i.brake && !i.steerRight)
        val d = assertNotNull(Movimiento3d.palanca(0.3f, 0.9f))
        assertTrue(d.brake && d.steerRight && !d.gas)
    }

    @Test
    fun la_calidad_depende_del_telefono_y_baja_de_una_en_una() {
        assertEquals(Calidad3d.BAJA, Calidad3d.paraEquipo(2048, 8, false))
        assertEquals(Calidad3d.BAJA, Calidad3d.paraEquipo(8000, 8, true))
        assertEquals(Calidad3d.MEDIA, Calidad3d.paraEquipo(5700, 8, false))
        assertEquals(Calidad3d.ALTA, Calidad3d.paraEquipo(7800, 8, false))
        assertEquals(Calidad3d.MEDIA, Calidad3d.ALTA.menor())
        assertEquals(Calidad3d.BAJA, Calidad3d.BAJA.menor())
        assertTrue(Calidad3d.entries.all { it.fpsMinimo < it.fps })
    }

    @Test
    fun solo_aparece_gente_donde_la_camara_no_mira() {
        val c = Camara3d().also { it.mirarA(0f) }
        assertTrue(c.veria(0f, -60f, 95f), "de frente y cerca")
        assertFalse(c.veria(0f, 60f, 95f), "a la espalda")
        assertFalse(c.veria(0f, -140f, 95f), "de frente pero lejos")
        assertTrue(c.veria(0f, 5f, 95f), "pegado al jugador nunca")
    }

    @Test
    fun con_una_pared_a_la_espalda_no_se_dibuja_al_jugador() {
        val c = Camara3d(); val o = Seguido3d()
        c.actualizar(0.03f, o, 2f) { _, _, _, _, _, _ -> 1f }
        assertFalse(c.encima, "al aire libre se ve entero")
        c.actualizar(0.03f, o, 2f) { _, _, _, _, _, _ -> 0.1f }
        assertTrue(c.encima, "contra la pared taparía la pantalla")
        c.vista = Vista3d.CHINATOWN
        assertFalse(c.encima, "desde arriba siempre se ve")
    }
}
