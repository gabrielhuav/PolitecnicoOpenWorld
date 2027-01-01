package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Las posturas: pies en el piso, sin patinar y sin brincos al cambiar. */
class Animacion3dTest {
    /** Los huesos de `escomboy`; [k] los hace más altos o más bajos. */
    private fun cuerpo(k: Float = 1f) = Esqueleto3d(listOf(
        listOf(0f, 0.88f, 0f) to -1, listOf(0f, 1.415f, 0f) to 0, listOf(0.186f, 1.303f, -0.004f) to 0, listOf(0.212f, 1.069f, -0.014f) to 2,
        listOf(-0.186f, 1.303f, -0.004f) to 0, listOf(-0.212f, 1.069f, -0.014f) to 4, listOf(0.084f, 0.875f, 0f) to 0, listOf(0.088f, 0.475f, 0.012f) to 6,
        listOf(-0.084f, 0.875f, 0f) to 0, listOf(-0.088f, 0.475f, 0.012f) to 8,
    ).map { (p, padre) -> HuesoP3d(p.map { it * k }, padre) })

    private val m = FloatArray(Animacion3d.MAX_HUESOS * 12)
    private fun suelo(e: Esqueleto3d, p: Pose3d, fase: Float, t: Float = 0f, f: Float = 0f): Float { Animacion3d.persona(m, e, p, fase, t, f); return Animacion3d.masBajo(m, e) }
    /** Dónde queda la planta del pie [h] (7 izquierdo, 9 derecho): x, y, z del modelo. */
    private fun planta(e: Esqueleto3d, h: Int): FloatArray { val x = e.p[h * 3]; val z = e.p[h * 3 + 2]; return FloatArray(3) { m[h * 12 + it * 4] * x + m[h * 12 + it * 4 + 2] * z + m[h * 12 + it * 4 + 3] } }
    private fun fases(n: Int) = List(n) { it * 2f * PI.toFloat() / n }

    @Test
    fun al_caminar_y_esperar_siempre_hay_un_zapato_en_el_piso() {
        for (k in listOf(0.78f, 1f, 1.1f)) { val e = cuerpo(k)
            for (f in fases(24)) for (p in listOf(Pose3d.CAMINAR, Pose3d.ZOMBI, Pose3d.BAILAR, Pose3d.ATENDER, Pose3d.GOLPEAR)) assertEquals(0f, suelo(e, p, f, f * 2f), 0.005f, "$p a $f")
            for (t in 0..80) for (p in listOf(Pose3d.QUIETO, Pose3d.TELEFONO, Pose3d.APUNTAR, Pose3d.MANOS_ARRIBA)) assertEquals(0f, suelo(e, p, 0f, t * 0.25f), 0.005f, "$p a los ${t * 0.25f} s")
        }
    }

    @Test
    fun al_correr_despega_entre_pasos_pero_toca_en_cada_uno() {
        val e = cuerpo()
        for (fuerza in listOf(0f, 0.5f, 1f)) {
            val alto = fases(48).map { suelo(e, Pose3d.CORRER, it, 0f, Animacion3d.avance(Pose3d.CORRER, fuerza, 0f)) }
            assertTrue(alto.min() < 0.02f, "con fuerza $fuerza nunca toca: ${alto.min()}")
            assertTrue(alto.min() > -0.03f, "se hunde ${alto.min()}")
            assertTrue(alto.max() < 0.16f, "con fuerza $fuerza flota ${alto.max()} m")
        }
        val trote = fases(48).maxOf { suelo(e, Pose3d.CORRER, it) }
        assertTrue(trote < 0.07f, "el trote flota $trote m")
    }

    @Test
    fun el_pie_apoyado_no_patina() {
        // Con el pie izquierdo de apoyo (media vuelta del ciclo), lo que retrocede respecto al cuerpo es lo que el cuerpo avanza.
        val e = cuerpo()
        for ((pose, v, holgura) in listOf(Triple(Pose3d.CAMINAR, 1.3f, 0.25f), Triple(Pose3d.CAMINAR, 1.5f, 0.25f), Triple(Pose3d.CORRER, 3.2f, 0.35f))) {
            val f = Animacion3d.avance(pose, Animacion3d.fuerza(v), 0f); val paso = PI.toFloat() / 24f
            val avanza = paso / Animacion3d.zancada(1f, 1f) * (Animacion3d.largoDePaso(v) / Animacion3d.largoDePaso(1f))
            var fase = PI.toFloat() * 0.5f + paso * 5; var resbala = 0f; var n = 0
            while (fase < PI.toFloat() * 1.5f - paso * 5) {
                Animacion3d.persona(m, e, pose, fase, 0f, f); val a = planta(e, 7)[2]
                Animacion3d.persona(m, e, pose, fase + paso, 0f, f); val b = planta(e, 7)[2]
                resbala += abs((a - b) - avanza) / avanza; n++; fase += paso
            }
            assertTrue(resbala / n < holgura, "$pose a $v m/s patina ${(resbala / n * 100).toInt()} %")
        }
    }

    @Test
    fun esperando_carga_una_pierna_y_luego_la_otra() {
        val e = cuerpo(); val lados = ArrayList<Int>()
        for (i in 0..400) {
            Animacion3d.persona(m, e, Pose3d.QUIETO, 0f, i * 0.05f, 0f)
            val izq = planta(e, 7)[1]; val der = planta(e, 9)[1]
            val l = if (der > izq + 0.008f) 1 else if (izq > der + 0.008f) -1 else 0
            if (l != 0 && lados.lastOrNull() != l) lados.add(l)
        }
        // En 20 segundos cambia de pierna unas cuatro veces.
        assertTrue(lados.size in 3..6, "cambió ${lados.size} veces")
    }

    @Test
    fun de_una_postura_a_otra_pasa_sin_brinco() {
        val e = cuerpo(); val dt = 1f / 60f
        for ((a, b) in listOf(Pose3d.QUIETO to Pose3d.CAMINAR, Pose3d.CAMINAR to Pose3d.CORRER, Pose3d.CORRER to Pose3d.QUIETO, Pose3d.QUIETO to Pose3d.MANOS_ARRIBA)) {
            Animacion3d.persona(m, e, a, 1f, 1f, 0f); var antes = m.copyOf(); var peor = 0f
            val salto = FloatArray(2); Animacion3d.persona(m, e, b, 1f, 1f, 0f); salto[0] = mano(m, antes, e)
            var t = 0f
            while (t <= Animacion3d.MEZCLA + dt) {
                Animacion3d.persona(m, e, b, 1f, 1f, Animacion3d.avance(a, 0f, 1f - t / Animacion3d.MEZCLA)); peor = max(peor, mano(m, antes, e)); antes = m.copyOf(); t += dt
            }
            assertTrue(peor < salto[0] * 0.5f + 0.01f, "$a a $b: la mano brinca $peor de ${salto[0]} m en un cuadro")
            // Y termina exactamente en la postura nueva.
            Animacion3d.persona(m, e, b, 1f, 1f, 0f); assertTrue(mano(m, antes, e) < 0.02f)
        }
    }
    private fun mano(a: FloatArray, b: FloatArray, e: Esqueleto3d): Float { var d = 0f; for (i in 0..2) { val k = 5 * 12 + i * 4; val y = e.p[5 * 3 + 1] - 0.25f
        val q = (a[k] - b[k]) * e.p[15] + (a[k + 1] - b[k + 1]) * y + a[k + 3] - b[k + 3]; d += q * q }; return kotlin.math.sqrt(d) }

    @Test
    fun el_avance_guarda_de_que_postura_viene_y_el_reposo_trae_gestos() {
        // Con 0 no queda nada pendiente: es lo que traen los vecinos que no se mueven.
        val e = cuerpo(); Animacion3d.persona(m, e, Pose3d.ATENDER, 0f, 1f, 0f); val quieto = m.copyOf()
        Animacion3d.persona(m, e, Pose3d.ATENDER, 0f, 1f, Animacion3d.avance(Pose3d.ATENDER, 1f, 0.9f)); assertTrue(mano(m, quieto, e) < 0.001f)
        for (p in Pose3d.entries) assertEquals(p.ordinal, Animacion3d.avance(p, 1f, 0.99f).toInt() shr 3)
        for (quien in 0..40) {
            assertEquals(Pose3d.QUIETO, Animacion3d.reposo(7.9f, quien))
            val hace = (0..600).map { Animacion3d.reposo(it * 0.1f, quien) }
            assertTrue(Pose3d.REVISAR in hace && Pose3d.ACOMODARSE in hace, "a $quien le falta un gesto en un minuto")
            assertTrue(hace.count { it != Pose3d.QUIETO } < 150, "$quien no se está quieto")
        }
        assertNotEquals((0..200).map { Animacion3d.reposo(it * 0.1f, 1) }, (0..200).map { Animacion3d.reposo(it * 0.1f, 7) })
    }

    @Test
    fun camina_o_corre_segun_su_velocidad_sin_titubear() {
        assertEquals(Pose3d.CAMINAR, Animacion3d.andar(Movimiento3d.CAMINAR.toFloat(), Pose3d.CAMINAR))
        assertEquals(Pose3d.CORRER, Animacion3d.andar(Movimiento3d.TROTAR.toFloat(), Pose3d.CAMINAR))
        assertTrue(Animacion3d.fuerza(Movimiento3d.TROTAR.toFloat()) < 0.25f); assertEquals(1f, Animacion3d.fuerza(Movimiento3d.CORRER.toFloat()))
        var p = Pose3d.CAMINAR; var cambios = 0
        for (i in 0..300) { val q = Animacion3d.andar(2.2f + sin(i * 0.9f) * 0.15f, p); if (q != p) cambios++; p = q }
        assertEquals(0, cambios)
        // Más rápido, pasos más largos y nunca más de cuatro y medio por segundo.
        for (v in listOf(1f, 1.5f, 3.2f, 6.6f)) assertTrue(v / Animacion3d.largoDePaso(v) in 1f..4.5f, "a $v m/s da ${v / Animacion3d.largoDePaso(v)} pasos por segundo")
    }

    @Test
    fun el_robot_no_tiene_pies_y_no_sube_ni_baja() {
        val robot = Esqueleto3d(List(10) { HuesoP3d(listOf(if (it in 6..7) 0.09f else if (it > 7) -0.09f else 0f, if (it == 0) 0.5f else 0.4f, 0f), if (it == 0) -1 else 0) })
        for (f in fases(8)) { Animacion3d.persona(m, robot, Pose3d.CAMINAR, f, 0f, 0f); assertEquals(0.5f, m[4] * 0f + m[5] * 0.5f + m[7], 0.01f + 0.5f * (1f - cos(0.05f))) }
    }
}
