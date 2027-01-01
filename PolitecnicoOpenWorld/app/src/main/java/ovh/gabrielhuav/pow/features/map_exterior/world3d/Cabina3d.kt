package ovh.gabrielhuav.pow.features.map_exterior.world3d

import android.opengl.GLES20
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Interior del coche para la cámara de primera persona: tablero con la velocidad en números, volante que gira, postes, espejo
 * (ver [Espejo3d]) y el pinito aromatizante que se mece. Se dibuja encima del mundo, en unidades del borde de la pantalla: igual
 * en vertical y horizontal. Cada pieza lleva varias franjas de distinto tono: de un solo color parecía recortada de cartulina.
 */
internal class Cabina3d(private val rafaga: Rafaga3d) {
    private val vista = FloatArray(16); private val vp = FloatArray(16)
    private val reflejo = Espejo3d(rafaga)
    private val hueso = FloatArray(12); private val q = FloatArray(12)
    /** Cofre del coche que se trae, medido una sola vez. */
    private var medido = ""; private var cofre: Cofre3d? = null; private var lateral: Retrovisor3d? = null
    /** Pinta en el vidrio del retrovisor de la puerta, que va pegado al coche. */
    private val vidrio = Espejo3d.Vidrio { t0, a0, b0, t1, a1, b1 ->
        lateral?.let { l ->
            val x0 = l.adentro + (l.afuera - l.adentro) * t0; val x1 = l.adentro + (l.afuera - l.adentro) * t1; val alto = l.arriba - l.abajo
            val z0 = l.zAdentro + (l.zAfuera - l.zAdentro) * t0; val z1 = l.zAdentro + (l.zAfuera - l.zAdentro) * t1
            alMundo(x0, l.abajo + alto * a0, z0, 0); alMundo(x1, l.abajo + alto * a1, z1, 3)
            alMundo(x1, l.abajo + alto * b1, z1, 6); alMundo(x0, l.abajo + alto * b0, z0, 9)
            cuadroDelCoche()
        }
    }
    private var mece = 0f; private var empuje = 0f
    private var luz = 1f
    /** Perfil de arriba del tablero: se levanta sobre los relojes. */
    private var base = 0f; private var unidad = 1f

    fun dibujar(p: Programa3d?, atlas: Int, proy: FloatArray, motor: Motor3d) {
        if (p == null) return
        p.usar()
        GLES20.glDisable(GLES20.GL_CULL_FACE); GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        luz = 0.30f + 0.70f * motor.ambiente.luz[1].coerceIn(0f, 1f)
        carroceria(p, atlas, proy, motor)
        Mat4.identidad(vista); Mat4.multiplicar(vp, proy, vista)
        GLES20.glUniformMatrix4fv(p.u("u_vp"), 1, false, vp, 0); GLES20.glUniform1i(p.u("u_tex"), 0)
        // Medio alto y medio ancho visibles a un metro.
        val hh = 1f / proy[5]; val hw = 1f / proy[0]; val u = min(hh, hw)
        rafaga.limpiar(); rafaga.celda(Celda.liso)
        marco(hw, hh, u)
        tablero(hw, hh, u)
        centro(hh, u, motor.ambiente.noche)
        relojes(hh, u, motor.escena.coche.velocidad, motor.ambiente.noche)
        volante(VOLANTE_X * u, -hh + 0.21f * u, 0.30f * u, motor.escena.volante)
        espejo(hh, u, motor)
        rafaga.dibujar()
        GLES20.glEnable(GLES20.GL_DEPTH_TEST); GLES20.glEnable(GLES20.GL_CULL_FACE)
    }

    /** Lo que se le pinta encima a la malla del propio coche, que ya se dibujó: el cofre y el retrovisor de la puerta. */
    private fun carroceria(p: Programa3d, atlas: Int, proy: FloatArray, motor: Motor3d) {
        val coche = motor.escena.coche; val cam = motor.camara
        if (coche.modelo != medido) {
            val m = motor.recursos?.modelo(coche.modelo) ?: return
            medido = coche.modelo; cofre = Cofre3d.medir(m); lateral = Retrovisor3d.medir(m)
        }
        Mat4.vista(vista, cam.yaw, cam.pitch); Mat4.multiplicar(vp, proy, vista)
        GLES20.glUniformMatrix4fv(p.u("u_vp"), 1, false, vp, 0); GLES20.glUniform1i(p.u("u_tex"), 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, atlas)
        // El mismo vaivén de la carrocería que en Animacion3d.coche.
        Afin.hueso(hueso, 0, -1, 0f, 0.35f, 0f, coche.cabeceo, 0f, coche.balanceo)
        Afin.alMundo(hueso, 0, coche.rumbo, 1f, coche.x - cam.x, coche.y - cam.y, coche.z - cam.z)
        cofre?.let { dobleces(it.puntos) }
        if (lateral != null) {
            rafaga.limpiar(); rafaga.celda(Celda.liso)
            reflejo.costado(vidrio, motor, luz)
            rafaga.dibujar()
        }
    }

    /**
     * Los dobleces del cofre. Se mezcla multiplicando lo que hay por el doble del tono: aclara u
     * oscurece la pintura con las sombras y el brillo que ya tenga, sea del color que sea. Sin profundidad: nada lo tapa desde adentro.
     */
    private fun dobleces(s: FloatArray) {
        rafaga.limpiar(); rafaga.celda(Celda.liso)
        for (f in 0 until Cofre3d.FILAS) for (c in 0 until Cofre3d.COLUMNAS) {
            val t = Cofre3d.tono(f, c) / 2f
            rafaga.color(t, t, t, 1f)
            punto(s, f, c, 0); punto(s, f, c + 1, 3); punto(s, f + 1, c + 1, 6); punto(s, f + 1, c, 9)
            cuadroDelCoche()
        }
        GLES20.glEnable(GLES20.GL_BLEND); GLES20.glBlendFunc(GLES20.GL_DST_COLOR, GLES20.GL_SRC_COLOR)
        rafaga.dibujar()
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun punto(s: FloatArray, f: Int, c: Int, en: Int) {
        val o = (f * (Cofre3d.COLUMNAS + 1) + c) * 3
        alMundo(s[o], s[o + 1], s[o + 2], en)
    }

    /** Un punto en metros del coche, puesto donde se dibujó, en la esquina [en] del siguiente cuadro. */
    private fun alMundo(x: Float, y: Float, z: Float, en: Int) {
        val h = hueso
        for (i in 0..2) q[en + i] = h[i * 4] * x + h[i * 4 + 1] * y + h[i * 4 + 2] * z + h[i * 4 + 3]
    }

    private fun cuadroDelCoche() = rafaga.cuadro(q[0], q[1], q[2], q[3], q[4], q[5], q[6], q[7], q[8], q[9], q[10], q[11])

    private fun gris(r: Float, g: Float, b: Float) = rafaga.color(r * luz, g * luz, b * luz, 1f)

    private fun plano(ax: Float, ay: Float, bx: Float, by: Float, cx: Float, cy: Float, dx: Float, dy: Float) =
        rafaga.cuadro(ax, ay, -1f, bx, by, -1f, cx, cy, -1f, dx, dy, -1f)

    private fun caja(x0: Float, y0: Float, x1: Float, y1: Float) = plano(x0, y0, x1, y0, x1, y1, x0, y1)

    /** Postes del parabrisas y filo del techo, con la orilla que da al vidrio más clara. */
    private fun marco(hw: Float, hh: Float, u: Float) {
        gris(0.12f, 0.11f, 0.13f)
        caja(-hw, hh - 0.07f * u, hw, hh)
        for (s in LADOS_X) {
            gris(0.12f, 0.11f, 0.13f)
            plano(s * hw, -hh, s * (hw - 0.015f * u), -hh, s * (hw - 0.13f * u), hh, s * hw, hh)
            gris(0.25f, 0.23f, 0.24f)
            plano(s * (hw - 0.015f * u), -hh, s * (hw - 0.025f * u), -hh, s * (hw - 0.145f * u), hh, s * (hw - 0.13f * u), hh)
        }
        gris(0.24f, 0.22f, 0.23f)
        caja(-hw + 0.12f * u, hh - 0.085f * u, hw - 0.12f * u, hh - 0.07f * u)
    }

    /** Alto del tablero en [x]: parejo, con una joroba sobre los relojes. */
    private fun perfil(x: Float): Float {
        val d = ((x / unidad - VOLANTE_X) / 0.40f).coerceIn(-1f, 1f)
        val k = 1f - d * d
        return base + 0.085f * unidad * k * k
    }

    private fun tablero(hw: Float, hh: Float, u: Float) {
        base = -hh + 0.355f * u; unidad = u
        val paso = hw * 2f / TAJADAS
        for (i in 0 until TAJADAS) {
            val x0 = -hw + i * paso; val x1 = x0 + paso
            val a = perfil(x0); val b = perfil(x1)
            // De arriba abajo: el filo donde pega la luz del parabrisas, el acolchado, la costura y el panel, que se va a lo oscuro.
            for (k in 0 until FRANJAS.size - 1) {
                val t = TONOS[k]
                gris(t, t * 0.93f, t * 0.95f)
                plano(x0, a - FRANJAS[k + 1] * u, x1, b - FRANJAS[k + 1] * u, x1, b - FRANJAS[k] * u, x0, a - FRANJAS[k] * u)
            }
            gris(0.085f, 0.08f, 0.095f)
            plano(x0, min(-hh, a), x1, min(-hh, b), x1, b - FRANJAS.last() * u, x0, a - FRANJAS.last() * u)
        }
    }

    /** Rejillas de aire, radio y guantera. */
    private fun centro(hh: Float, u: Float, noche: Float) {
        for (n in 0..1) {
            val x = (0.11f + n * 0.23f) * u; val y = -hh + 0.225f * u
            gris(0.05f, 0.05f, 0.06f); caja(x, y, x + 0.20f * u, y + 0.062f * u)
            gris(0.23f, 0.21f, 0.22f)
            for (k in 0..2) caja(x + 0.008f * u, y + (0.009f + k * 0.019f) * u, x + 0.192f * u, y + (0.018f + k * 0.019f) * u)
        }
        gris(0.05f, 0.05f, 0.06f); caja(0.11f * u, -hh + 0.09f * u, 0.54f * u, -hh + 0.20f * u)
        gris(0.20f, 0.18f, 0.19f); caja(0.11f * u, -hh + 0.192f * u, 0.54f * u, -hh + 0.20f * u)
        val k = 0.30f + 0.45f * noche
        rafaga.color(0.95f * k, 0.55f * k, 0.15f * k, 1f)
        caja(0.19f * u, -hh + 0.125f * u, 0.46f * u, -hh + 0.168f * u)
        // Perillas
        for (x in PERILLAS) {
            gris(0.26f, 0.24f, 0.25f); disco(x * u, -hh + 0.146f * u, 0.026f * u)
            gris(0.14f, 0.13f, 0.14f); disco(x * u, -hh + 0.144f * u, 0.018f * u)
        }
        gris(0.19f, 0.175f, 0.185f); caja(0.70f * u, -hh + 0.055f * u, 1.24f * u, -hh + 0.235f * u)
        gris(0.13f, 0.12f, 0.13f); caja(0.71f * u, -hh + 0.06f * u, 1.23f * u, -hh + 0.222f * u)
        gris(0.32f, 0.30f, 0.30f); caja(0.92f * u, -hh + 0.185f * u, 1.02f * u, -hh + 0.20f * u)
    }

    /** La velocidad en números, adentro del aro del volante, con una barra que se llena debajo. */
    private fun relojes(hh: Float, u: Float, velocidad: Float, noche: Float) {
        val cx = VOLANTE_X * u; val y0 = -hh + 0.245f * u
        gris(0.27f, 0.25f, 0.26f); abanico(cx, y0, 0.272f * u, 0.192f * u)
        rafaga.color(0.035f, 0.035f, 0.05f, 1f); abanico(cx, y0, 0.258f * u, 0.178f * u)
        val k = 0.80f + 0.20f * noche
        val km = (abs(velocidad) * 3.6f).roundToInt()
        rafaga.color(1f * k, 0.74f * k, 0.26f * k, 1f)
        val punto = 0.0170f * u; var n = km; var x = cx - 0.040f * u; val yn = -hh + 0.312f * u
        do { letra(CIFRAS[n % 10], x, yn, punto); n /= 10; x -= punto * 4f } while (n > 0)
        rafaga.color(0.62f * k, 0.60f * k, 0.66f * k, 1f)
        for (i in KMH.indices) letra(KMH[i], cx + (0.024f + i * 0.031f) * u, yn + 0.0425f * u, 0.0085f * u)
        val lleno = abs(velocidad) / Movimiento3d.COCHE_MAX.toFloat() * BARRAS
        for (i in 0 until BARRAS) {
            if (i >= lleno) rafaga.color(0.13f, 0.12f, 0.15f, 1f)
            else if (i >= BARRAS - 3) rafaga.color(0.95f * k, 0.25f * k, 0.16f * k, 1f)
            else rafaga.color(0.35f * k, 0.80f * k, 0.45f * k, 1f)
            val bx = cx + (i - BARRAS / 2f) * 0.030f * u
            caja(bx, -hh + 0.280f * u, bx + 0.022f * u, -hh + 0.297f * u)
        }
    }

    /** Un signo de 3 × 5 puntos, de [punto] cada uno, con la esquina de abajo a la izquierda en (x, y). */
    private fun letra(bits: Int, x: Float, y: Float, punto: Float) {
        for (f in 0..4) {
            var c = 0
            while (c < 3) {
                if (bits shr (14 - f * 3 - c) and 1 == 0) { c++; continue }
                // Los puntos seguidos de un renglón van en un solo cuadro.
                var fin = c + 1
                while (fin < 3 && bits shr (14 - f * 3 - fin) and 1 == 1) fin++
                caja(x + c * punto, y + (4 - f) * punto, x + fin * punto, y + (5 - f) * punto)
                c = fin
            }
        }
    }

    /** Media luna hacia arriba hecha con cuadros. */
    private fun abanico(x: Float, y: Float, rx: Float, ry: Float) {
        for (i in 0 until 8) {
            val a = i * PASO_ABANICO; val b = (i + 1) * PASO_ABANICO
            plano(x, y, x + cos(a) * rx, y + sin(a) * ry, x + cos(b) * rx, y + sin(b) * ry, x, y)
        }
    }

    private fun disco(x: Float, y: Float, r: Float) { caja(x - r, y - r * 0.55f, x + r, y + r * 0.55f); caja(x - r * 0.55f, y - r, x + r * 0.55f, y + r) }

    private fun volante(x: Float, y: Float, r: Float, giro: Float) {
        for (k in 0..2) {
            val t = giro + k * 2.0944f - 1.5708f
            val nx = -sin(t) * r * 0.08f; val ny = cos(t) * r * 0.08f; val ex = cos(t) * r * 0.88f; val ey = sin(t) * r * 0.88f * ACHATADO
            gris(0.13f, 0.12f, 0.14f); plano(x - nx, y - ny, x + ex - nx, y + ey - ny, x + ex + nx, y + ey + ny, x + nx, y + ny)
            gris(0.22f, 0.21f, 0.23f); plano(x + nx * 0.2f, y + ny * 0.2f, x + ex + nx * 0.2f, y + ey + ny * 0.2f, x + ex + nx * 0.7f, y + ey + ny * 0.7f, x + nx * 0.7f, y + ny * 0.7f)
        }
        // El aro en dos anillos: el de afuera más claro arriba, donde le pega la luz.
        for (i in 0 until LADOS) {
            val a = giro + i * PASO_ARO; val b = a + PASO_ARO; val alto = max(0f, sin(a + PASO_ARO / 2f))
            val t = 0.065f + 0.15f * alto
            gris(t, t * 0.95f, t); anillo(x, y, a, b, r * 0.92f, r)
            val s = 0.05f + 0.05f * alto
            gris(s, s * 0.95f, s * 1.1f); anillo(x, y, a, b, r * 0.84f, r * 0.92f)
        }
        val c = r * 0.25f
        gris(0.10f, 0.095f, 0.11f); caja(x - c, y - c * 0.85f, x + c, y + c * 0.85f)
        gris(0.17f, 0.16f, 0.175f); caja(x - c * 0.92f, y - c * 0.60f, x + c * 0.92f, y + c * 0.77f)
        gris(0.48f, 0.47f, 0.48f); disco(x, y + c * 0.08f, c * 0.24f)
    }

    private fun anillo(x: Float, y: Float, a: Float, b: Float, r0: Float, r1: Float) = plano(
        x + cos(a) * r0, y + sin(a) * r0 * ACHATADO, x + cos(b) * r0, y + sin(b) * r0 * ACHATADO,
        x + cos(b) * r1, y + sin(b) * r1 * ACHATADO, x + cos(a) * r1, y + sin(a) * r1 * ACHATADO,
    )

    /** El espejo con el pinito colgado: se mece con las curvas y los frenones. */
    private fun espejo(hh: Float, u: Float, motor: Motor3d) {
        val x = 0.30f * u; val y = hh - 0.205f * u; val a = 0.225f * u; val h = 0.074f * u
        gris(0.10f, 0.09f, 0.11f); caja(x - 0.014f * u, y, x + 0.014f * u, hh)
        // Carcasa con las esquinas cortadas y el filo de abajo más claro.
        gris(0.16f, 0.15f, 0.165f); ochavado(x, y, a, h, 0.020f * u)
        gris(0.06f, 0.055f, 0.07f); ochavado(x, y + 0.004f * u, a * 0.965f, h * 0.90f, 0.018f * u)
        reflejo.dibujar(x, y + 0.004f * u, a * 0.935f, h * 0.80f, motor, luz)
        val meta = (-motor.escena.volante * 0.22f + motor.escena.coche.cabeceo * 1.5f).coerceIn(-0.5f, 0.5f)
        empuje += (meta - mece) * 0.09f; empuje *= 0.93f; mece += empuje
        val sx = sin(mece); val sy = -cos(mece); val y0 = y - h
        val px = x + sx * 0.10f * u; val py = y0 + sy * 0.10f * u
        gris(0.75f, 0.72f, 0.65f)
        rafaga.linea(x, y0, -1f, px, py, -1f, 0.0028f * u)
        for (k in 0..2) {
            val d = k * 0.034f * u; val w = (0.022f + k * 0.011f) * u
            val bx = px + sx * (d + 0.050f * u); val by = py + sy * (d + 0.050f * u); val tx = px + sx * d; val ty = py + sy * d
            gris(0.13f, 0.46f, 0.20f); plano(bx + sy * w, by - sx * w, bx, by, tx, ty, tx, ty)
            gris(0.20f, 0.64f, 0.28f); plano(bx, by, bx - sy * w, by + sx * w, tx, ty, tx, ty)
        }
    }

    private fun ochavado(x: Float, y: Float, a: Float, h: Float, c: Float) {
        caja(x - a + c, y - h, x + a - c, y + h)
        plano(x - a, y - h + c, x - a + c, y - h, x - a + c, y + h, x - a, y + h - c)
        plano(x + a - c, y - h, x + a, y - h + c, x + a, y + h - c, x + a - c, y + h)
    }

    private companion object {
        const val VOLANTE_X = -0.42f
        const val ACHATADO = 0.90f
        const val LADOS = 20
        const val PASO_ARO = 0.31415927f
        const val PASO_ABANICO = 0.3926991f
        const val TAJADAS = 20
        const val BARRAS = 11
        val LADOS_X = floatArrayOf(-1f, 1f)
        val PERILLAS = floatArrayOf(0.15f, 0.50f)
        /** Dónde cambia de tono el tablero, hacia abajo desde su orilla, y el tono de cada franja. */
        val FRANJAS = floatArrayOf(0f, 0.010f, 0.032f, 0.060f, 0.068f, 0.14f, 0.23f)
        val TONOS = floatArrayOf(0.40f, 0.25f, 0.195f, 0.08f, 0.165f, 0.125f)
        /** Del 0 al 9, de 3 × 5 puntos: renglones de arriba abajo, el bit más alto es el primero. */
        val CIFRAS = intArrayOf(0x7B6F, 0x2C97, 0x73E7, 0x73CF, 0x5BC9, 0x79CF, 0x79EF, 0x7249, 0x7BEF, 0x7BCF)
        /** k m / h */
        val KMH = intArrayOf(0x4BAD, 0x0FED, 0x12A4, 0x49ED)
    }
}
