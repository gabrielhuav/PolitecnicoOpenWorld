package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** La cámara de tercera persona con cosas a la espalda. El coche mira al norte: la cámara va al sur (+z). */
class Camara3dTest {
    private class Caja(val x0: Float, val z0: Float, val x1: Float, val z1: Float, val h: Float)

    /** Las mismas cuentas que `Mundo3d.libre`: cada costado estorba por debajo de su altura. */
    private fun entre(vararg cajas: Caja) = { ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float ->
        var m = 1f
        fun cara(p: Float, q: Float, r: Float, u: Float, v: Float, u0: Float, u1: Float, h: Float) {
            if (abs(q - p) < 1e-6f) return
            val t = (r - p) / (q - p); val w = u + (v - u) * t
            if (t in 0f..1f && w in u0..u1 && t < m && ay + (by - ay) * t < h) m = t
        }
        for (c in cajas) {
            cara(ax, bx, c.x0, az, bz, c.z0, c.z1, c.h); cara(ax, bx, c.x1, az, bz, c.z0, c.z1, c.h)
            cara(az, bz, c.z0, ax, bx, c.x0, c.x1, c.h); cara(az, bz, c.z1, ax, bx, c.x0, c.x1, c.h)
        }
        m
    }

    private fun coche() = Seguido3d().apply { conduciendo = true; alto = 1.45f }
    private fun Camara3d.lejosDe(o: Seguido3d) = sqrt((x - o.x) * (x - o.x) + (y - o.y - 1.35f) * (y - o.y - 1.35f) + (z - o.z) * (z - o.z))
    private fun Caja.contiene(c: Camara3d) = c.x > x0 && c.x < x1 && c.z > z0 && c.z < z1 && c.y < h

    private fun asentar(o: Seguido3d, estorbo: (Float, Float, Float, Float, Float, Float) -> Float): Camara3d =
        Camara3d().also { c -> repeat(90) { c.actualizar(DT, o, 2f, estorbo) } }

    private fun distancia(a: Camara3d, b: Camara3d) = hypot(hypot(a.x - b.x, a.y - b.y), a.z - b.z)

    @Test
    fun un_poste_un_tronco_o_algo_bajo_no_acercan_la_camara() {
        val o = coche(); val libre = asentar(o, entre()).lejosDe(o)
        assertTrue(libre > 7f)
        for (z in listOf(2.6f, 4f, 6f, 7.3f)) {
            if (z < 7f) assertEquals(libre, asentar(o, entre(Caja(-0.25f, z, 0.25f, z + 0.5f, 9f))).lejosDe(o), 0.05f, "poste a $z m")
            if (z < 5f) assertEquals(libre, asentar(o, entre(Caja(-0.5f, z, 0.5f, z + 1f, 5f))).lejosDe(o), 0.05f, "tronco a $z m")
            assertEquals(libre, asentar(o, entre(Caja(-20f, z, 20f, z + 0.3f, 1.1f))).lejosDe(o), 0.05f, "barandal a $z m")
        }
    }

    @Test
    fun un_tronco_justo_delante_de_la_lente_no_tapa_la_pantalla() {
        // Medio ancho y lo que necesita la lente detrás: un tronco de un metro a menos de metro y medio llena la imagen.
        for ((medio, hueco) in listOf(0.5f to 1.4f, 0.15f to 0.4f)) for (k in 0..26) {
            val o = coche(); val z = 5f + k * 0.1f; val c = asentar(o, entre(Caja(-medio, z, medio, z + medio * 2f, 9f)))
            assertTrue(c.z < z - 0.1f || c.z > z + medio * 2f + hueco, "tronco de ${medio * 2f} m a $z m: lente en ${c.z}")
            assertTrue(c.lejosDe(o) >= Camara3d.MINIMO_COCHE, "se pegó: ${c.lejosDe(o)}")
        }
        // Al pasar de lado se quita y vuelve sin brincos.
        val tronco = entre(Caja(-0.5f, 6f, 0.5f, 7f, 9f)); val o = coche().apply { x = -6f }; val c = Camara3d(); var antes = 0f
        for (i in 0 until 120) {
            o.x += 0.1f; c.actualizar(DT, o, 2f, tronco)
            if (i > 0) assertTrue(abs(c.z - antes) < 0.4f, "brincó ${abs(c.z - antes)} m en el cuadro $i")
            antes = c.z
        }
    }

    @Test
    fun un_poste_delante_de_una_pared_da_la_misma_camara_que_la_pared_sola() {
        for (pared in listOf(8.2f, 6f, 4.5f)) for (h in listOf(3f, 40f)) for (z in listOf(2.6f, 3f)) for (ancho in listOf(0.3f, 1f)) {
            val muro = Caja(-30f, pared, 30f, pared + 9f, h); val poste = Caja(-ancho / 2f, z, ancho / 2f, z + ancho, 9f)
            val sola = asentar(coche(), entre(muro)); val con = asentar(coche(), entre(muro, poste))
            assertTrue(distancia(sola, con) < 0.05f, "poste de $ancho m a $z m, pared de $h m a $pared m: se movió ${distancia(sola, con)}")
        }
    }

    @Test
    fun dos_postes_juntos_o_varios_en_fila_siguen_siendo_angostos() {
        val libre = asentar(coche(), entre())
        for (sep in listOf(0.5f, 0.7f, 0.9f)) {
            val juntos = asentar(coche(), entre(Caja(-0.15f, 4f, 0.15f, 4.3f, 9f), Caja(sep - 0.15f, 4f, sep + 0.15f, 4.3f, 9f)))
            assertTrue(distancia(libre, juntos) < 0.05f, "a $sep m uno de otro: se movió ${distancia(libre, juntos)}")
        }
        val fila = asentar(coche(), entre(Caja(-0.15f, 2.6f, 0.15f, 2.9f, 9f), Caja(-0.15f, 4f, 0.15f, 4.3f, 9f), Caja(-0.15f, 5.4f, 0.15f, 5.7f, 9f)))
        assertTrue(distancia(libre, fila) < 0.05f, "uno detrás de otro: se movió ${distancia(libre, fila)}")
    }

    @Test
    fun pasar_junto_a_una_fila_de_arboles_no_la_hace_subir_y_bajar() {
        val muro = Caja(-90f, 7.6f, 90f, 20f, 9f)
        val arboles = (-3..3).map { Caja(it * 10f - 0.15f, 4f, it * 10f + 0.15f, 4.3f, 9f) }
        val sola = Camara3d(); val con = Camara3d(); val o = coche().apply { x = -32f }
        val a = entre(muro); val b = entre(muro, *arboles.toTypedArray())
        repeat(640) {
            o.x += 0.1f
            sola.actualizar(DT, o, 2f, a); con.actualizar(DT, o, 2f, b)
            assertTrue(distancia(sola, con) < 0.05f, "junto a x = ${o.x} se movió ${distancia(sola, con)}")
        }
    }

    @Test
    fun la_casa_de_un_piso_no_tapa_el_coche() {
        // Mide 3 m, pero con banqueta y pretil se dibuja hasta 4.1: `Mundo3d` se la da a la cámara con PRETIL de más.
        for (k in 0..18) {
            val o = coche(); val z = 2.5f + k * 0.25f; val c = asentar(o, entre(Caja(-30f, z, 30f, z + 10f, 3f + Camara3d.PRETIL)))
            val alFrente = 1f + (c.y - 1f) * z / c.z
            assertTrue(c.z < z || alFrente > 4.1f, "casa a $z m: la vista pasa a $alFrente m de alto")
        }
    }

    @Test
    fun un_poste_junto_al_hombro_no_la_hace_brincar() {
        val poste = entre(Caja(0.33f, -0.15f, 0.63f, 0.15f, 9f)); val muro = entre(Caja(0.3f, -30f, 9f, 30f, 9f))
        val o = Seguido3d().apply { z = 2f }; val c = Camara3d(); var antes = 0f
        for (i in 0 until 60) {
            o.z -= 0.09f; c.actualizar(DT, o, 2f, poste)
            if (i > 0) assertTrue(abs(c.x - antes) < 0.12f, "brincó ${abs(c.x - antes)} m de lado en el cuadro $i")
            antes = c.x
        }
        // Una pared de verdad que aparece de golpe sí la quita en el mismo cuadro.
        repeat(20) { c.actualizar(DT, o, 2f, muro); assertTrue(c.x < 0.3f, "dentro del muro: ${c.x}") }
    }

    @Test
    fun con_una_pared_o_un_coche_atras_sube_y_no_se_pega() {
        for (ancho in listOf(1f, 30f)) for (h in listOf(1.9f, 6f, 40f)) for (z in listOf(2.5f, 3f, 4.5f, 6f)) {
            val o = coche(); val pared = Caja(-ancho, z, ancho, z + 8f, h); val c = asentar(o, entre(pared))
            assertTrue(c.lejosDe(o) >= Camara3d.MINIMO_COCHE, "pared de $h m a $z m: quedó a ${c.lejosDe(o)}")
            assertFalse(pared.contiene(c), "dentro de la pared")
            assertFalse(c.encima)
        }
    }

    // ── A pie ───────────────────────────────────────────────────────────────
    @Test
    fun a_pie_de_espaldas_a_una_casa_nunca_se_clava_al_piso() {
        // De lejos a pegado: primero se acerca sin alzarse, al final mira por encima de la cabeza y el cuerpo ya no estorba.
        var antes: Camara3d? = null
        for (k in 0..90) {
            val pared = 4.5f - k * 0.047f; val muro = Caja(-30f, pared, 30f, 20f, 40f); val c = asentar(Seguido3d(), entre(muro))
            assertFalse(muro.contiene(c), "dentro de la pared a $pared m")
            assertTrue(c.pitch >= Camara3d.INCLINACION_A_PIE, "a $pared m mira a ${c.pitch}")
            assertTrue(c.y in 1.5f..2.5f, "a $pared m la lente quedó a ${c.y} m de alto")
            if (pared > 1.55f) { assertTrue(c.pitch > -0.14f, "se alzó sin necesidad a $pared m: ${c.pitch}"); assertFalse(c.encima) }
            antes?.let { assertTrue(distancia(it, c) < 0.16f, "entre dos paredes casi iguales brinca ${distancia(it, c)} m (a $pared m)") }
            antes = c
        }
        assertTrue(antes!!.encima, "pegado a la pared ya no se dibuja el cuerpo")
    }

    @Test
    fun con_la_casa_de_un_lado_cambia_de_hombro_antes_de_acercarse() {
        // La pared tapa la espalda solo del lado derecho: desde el hombro izquierdo se ve hasta atrás.
        val derecha = Caja(0.05f, 1.2f, 30f, 20f, 9f); val c = asentar(Seguido3d(), entre(derecha))
        assertTrue(c.x < -0.2f, "sigue en el hombro derecho: ${c.x}"); assertTrue(c.z > 3.5f, "se acercó: ${c.z}"); assertTrue(c.pitch > -0.14f)
        // Caminando con la casa pegada a la derecha, igual.
        val junto = asentar(Seguido3d(), entre(Caja(0.5f, -30f, 9f, 30f, 9f)))
        assertTrue(junto.x < -0.2f && junto.z > 3.5f, "junto a la pared quedó en ${junto.x}, ${junto.z}")
        // Libre otra vez, regresa al derecho sin prisa.
        val o = Seguido3d(); repeat(20) { junto.actualizar(DT, o, 2f, entre()) }; assertTrue(junto.x < 0f)
        repeat(120) { junto.actualizar(DT, o, 2f, entre()) }; assertTrue(junto.x > 0.28f, "no volvió: ${junto.x}")
    }

    @Test
    fun un_salto_mueve_poco_la_mirada_y_no_sube_a_la_azotea() {
        for (estorbo in listOf(entre(), entre(Caja(-30f, 1.4f, 30f, 9f, 3.2f)))) {
            val o = Seguido3d(); val c = asentar(o, estorbo); val y = c.y; var alto = 0f; var antes = c.y; var lejos = 0f
            for (i in 0..40) {
                val f = i * DT / 0.62f
                o.salto = if (f < 1f) 0.62f * 4f * f * (1f - f) else 0f
                c.actualizar(DT, o, 2f, estorbo)
                alto = maxOf(alto, c.y - y); lejos = maxOf(lejos, abs(c.pitch)); assertTrue(abs(c.y - antes) < 0.05f, "tirón de ${c.y - antes}"); antes = c.y
            }
            assertTrue(alto in 0.05f..0.2f, "subió $alto m"); assertTrue(lejos < 0.62f); assertEquals(y, c.y, 0.02f)
        }
    }

    @Test
    fun caminando_hacia_atras_contra_la_pared_no_da_tirones() {
        for (v in listOf(1.5f, 3.2f, 6.6f)) {
            val muro = Caja(-30f, 5f, 30f, 20f, 9f); val e = entre(muro); val o = Seguido3d().apply { velocidad = v; rumbo = 3.14f }; val c = Camara3d()
            repeat(60) { c.actualizar(1f / 60f, o, 2f, e) }
            var antes = c.z - o.z; var ay = c.y; var subidas = 0; var sentido = 0
            while (o.z < 4.7f) {
                o.z += v / 60f; c.actualizar(1f / 60f, o, 2f, e)
                val d = c.z - o.z
                assertTrue(abs(d - antes) < v / 60f + 0.07f, "a $v m/s se movió ${abs(d - antes)} m en un cuadro"); assertFalse(muro.contiene(c))
                val dy = c.y - ay; if (abs(dy) > 0.002f) { val s = if (dy > 0f) 1 else -1; if (s != sentido) { subidas++; sentido = s } }
                antes = d; ay = c.y
            }
            assertTrue(subidas <= 3, "a $v m/s subió y bajó $subidas veces")
        }
    }

    @Test
    fun girar_junto_a_una_esquina_se_anticipa() {
        // Con una esquina a la espalda, la cámara empieza a entrar antes de que la pared tape la vista.
        val esquina = entre(Caja(-30f, 1.5f, -1.2f, 30f, 9f)); val o = Seguido3d(); val c = Camara3d(); var peor = 0f; var antes = 0f
        for (i in 0..200) {
            c.mirarA(-i * 0.008f); c.actualizar(1f / 60f, o, 2f, esquina)
            val d = hypot(c.x - o.x, c.z - o.z)
            if (i > 0) peor = maxOf(peor, antes - d); antes = d
        }
        assertTrue(peor < 1.3f, "entró $peor m de golpe")
    }

    @Test
    fun una_columna_se_deja_pasar_pero_no_tapa_a_quien_se_detiene() {
        val columna = Caja(-0.35f, 1.8f, 0.35f, 2.4f, 9f); val e = entre(columna)
        fun tapado(c: Camara3d, o: Seguido3d) = e(c.x, c.y, c.z, o.x, 1.5f, o.z) < 1f
        // Trotando por delante ni se acerca.
        val o = Seguido3d().apply { x = -6f; velocidad = 3.2f }; val c = Camara3d(); var cerca = 9f
        while (o.x < 6f) { o.x += 3.2f / 60f; c.actualizar(1f / 60f, o, 2f, e); if (abs(o.x) > 5.9f) continue; cerca = minOf(cerca, c.z - o.z) }
        assertTrue(cerca > 3.2f, "al pasar se metió a $cerca m")
        // Parado justo detrás, sí: y se queda ahí sin ir y venir.
        val p = Seguido3d().apply { x = -0.3f }; val d = Camara3d(); repeat(180) { d.actualizar(1f / 60f, p, 2f, e) }
        assertFalse(tapado(d, p), "sigue tapado desde ${d.x}, ${d.z}"); assertFalse(d.encima)
        val z = d.z; repeat(300) { d.actualizar(1f / 60f, p, 2f, e); assertEquals(z, d.z, 0.05f) }
    }

    // ── Reversa ─────────────────────────────────────────────────────────────
    private fun Camara3d.atras() = abs(normalizarAngulo(yaw - PI.toFloat())) < 0.15f

    @Test
    fun de_reversa_un_rato_voltea_a_ver_atras_y_al_avanzar_regresa() {
        val o = coche(); val c = Camara3d(); val libre = entre(); var antes = 0f
        fun anda(v: Float, segundos: Float) = repeat((segundos * 60f).toInt()) {
            o.velocidad = v; c.actualizar(1f / 60f, o, 2f, libre)
            assertTrue(abs(normalizarAngulo(c.yaw - antes)) < 0.2f, "tirón de ${normalizarAngulo(c.yaw - antes)}"); antes = c.yaw
        }
        anda(5f, 2f); assertTrue(abs(c.yaw) < 0.05f)
        anda(-4f, 0.4f); assertTrue(abs(c.yaw) < 0.05f, "un acomodo corto no la mueve")
        anda(5f, 1f); anda(-2f, 3f); assertTrue(abs(c.yaw) < 0.05f, "despacio tampoco")
        anda(-5f, 1.3f); assertTrue(c.atras(), "no volteó: ${c.yaw}")
        anda(-5f, 2f); anda(0f, 1f); assertTrue(c.atras(), "se regresó sin que avanzara")
        anda(4f, 1f); assertTrue(abs(c.yaw) < 0.1f, "no regresó: ${c.yaw}")
    }

    @Test
    fun si_el_jugador_mueve_la_camara_la_reversa_no_se_la_quita() {
        val o = coche(); val c = Camara3d(); repeat(60) { c.actualizar(1f / 60f, o, 2f, entre()) }
        o.velocidad = -5f
        repeat(60) { c.girar(0.01f, 0f); c.actualizar(1f / 60f, o, 2f, entre()) }
        assertEquals(0.6f, c.yaw, 0.05f)
    }

    @Test
    fun la_esquina_de_un_edificio_no_cuenta_como_poste() {
        for (k in 0..40) {
            val o = coche(); val casa = Caja(-9f + k * 0.1f, 5f, -1f + k * 0.1f, 15f, 6f)
            assertFalse(casa.contiene(asentar(o, entre(casa))), "esquina en ${casa.x1}")
        }
    }

    @Test
    fun entra_rapido_sale_suave_y_no_tiembla() {
        val o = coche(); val pared = Caja(-30f, 9f, 30f, 20f, 8f); val estorbo = entre(pared); val c = asentar(o, estorbo)
        // De reversa hasta casi tocarla, se queda quieto y vuelve a salir.
        var antes = floatArrayOf(c.x - o.x, c.y, c.z - o.z); var vueltas = 0; var sentido = 0
        val quieto = ArrayList<Float>()
        for (i in 0 until 400) {
            if (i < 80) { o.z += 6.2f / 80f; o.velocidad = -2.3f } else if (i < 180) o.velocidad = 0f else if (i < 280) { o.z -= 0.1f; o.velocidad = 3f }
            c.actualizar(DT, o, 2f, estorbo)
            val n = floatArrayOf(c.x - o.x, c.y, c.z - o.z)
            val paso = hypot(hypot(n[0] - antes[0], n[1] - antes[1]), n[2] - antes[2])
            assertTrue(paso < 0.45f, "brincó $paso m en el cuadro $i")
            assertFalse(pared.contiene(c), "entró a la pared en el cuadro $i")
            assertTrue(c.lejosDe(o) >= Camara3d.MINIMO_COCHE, "se pegó en el cuadro $i")
            val dy = n[1] - antes[1]
            if (abs(dy) > 0.002f) { val s = if (dy > 0f) 1 else -1; if (s != sentido) { vueltas++; sentido = s } }
            if (i in 150 until 180) quieto.add(c.y)
            antes = n
        }
        assertTrue(vueltas <= 2, "subió y bajó $vueltas veces")
        assertTrue(quieto.max() - quieto.min() < 0.01f, "quieto no se mueve")
        assertTrue(c.lejosDe(o) > 7f && c.y < 3.5f, "al quedar libre vuelve a su lugar")
    }

    @Test
    fun una_pared_que_aparece_de_golpe_se_libra_en_un_cuadro() {
        val o = coche(); val c = asentar(o, entre()); val pared = Caja(-30f, 3f, 30f, 20f, 40f)
        repeat(30) {
            c.actualizar(DT, o, 2f, entre(pared))
            assertFalse(pared.contiene(c)); assertTrue(c.lejosDe(o) >= Camara3d.MINIMO_COCHE)
        }
    }

    @Test
    fun las_otras_dos_vistas_no_hacen_caso_de_las_paredes() {
        for (v in listOf(Vista3d.PRIMERA, Vista3d.CHINATOWN)) {
            val o = coche()
            val a = Camara3d().also { it.cambiarVista(v); it.actualizar(DT, o, 2f, entre()) }
            val b = Camara3d().also { it.cambiarVista(v); it.actualizar(DT, o, 2f, entre(Caja(-30f, 2.5f, 30f, 9f, 40f))) }
            assertEquals(a.x, b.x); assertEquals(a.y, b.y); assertEquals(a.z, b.z); assertEquals(a.pitch, b.pitch)
        }
    }

    @Test
    fun al_subir_mira_hacia_abajo_sin_perder_al_jugador() {
        val o = coche(); val c = asentar(o, entre(Caja(-30f, 2.8f, 30f, 9f, 40f)))
        val hacia = kotlin.math.atan2(1f - c.y, hypot(c.x - o.x, c.z - o.z))
        assertTrue(c.pitch < -0.6f && c.pitch > -(PI / 2).toFloat())
        assertTrue(abs(hacia - c.pitch) < c.fov / 2f, "el coche sale de la pantalla")
    }

    private companion object { const val DT = 1f / 30f }
}
