package ovh.gabrielhuav.pow.features.map_exterior.world3d

import android.opengl.GLES20
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Interior del coche para la cámara de primera persona: tablero, volante que gira, velocímetro, postes, espejo y el pinito
 * aromatizante que se mece. Se dibuja encima del mundo, en unidades del borde de la pantalla: igual en vertical y horizontal.
 */
internal class Cabina3d(private val rafaga: Rafaga3d) {
    private val vista = FloatArray(16); private val vp = FloatArray(16)
    private var mece = 0f; private var empuje = 0f
    private var luz = 1f

    fun dibujar(p: Programa3d?, atlas: Int, proy: FloatArray, motor: Motor3d) {
        if (p == null) return
        val coche = motor.escena.coche
        p.usar()
        Mat4.identidad(vista); Mat4.multiplicar(vp, proy, vista)
        GLES20.glUniformMatrix4fv(p.u("u_vp"), 1, false, vp, 0); GLES20.glUniform1i(p.u("u_tex"), 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, atlas)
        GLES20.glDisable(GLES20.GL_CULL_FACE); GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        // Medio alto y medio ancho visibles a un metro.
        val hh = 1f / proy[5]; val hw = 1f / proy[0]; val u = min(hh, hw)
        luz = 0.30f + 0.70f * motor.ambiente.luz[1].coerceIn(0f, 1f)
        rafaga.limpiar(); rafaga.celda(Celda.liso)
        marco(hw, hh, u)
        tablero(hw, hh, u, motor.ambiente.noche)
        relojes(hh, u, coche.velocidad, motor.ambiente.noche)
        volante(-0.42f * u, -hh + 0.21f * u, 0.30f * u, motor.escena.volante)
        espejo(hh, u, motor)
        rafaga.dibujar()
        GLES20.glEnable(GLES20.GL_DEPTH_TEST); GLES20.glEnable(GLES20.GL_CULL_FACE)
    }

    private fun gris(r: Float, g: Float, b: Float) = rafaga.color(r * luz, g * luz, b * luz, 1f)

    private fun plano(ax: Float, ay: Float, bx: Float, by: Float, cx: Float, cy: Float, dx: Float, dy: Float) =
        rafaga.cuadro(ax, ay, -1f, bx, by, -1f, cx, cy, -1f, dx, dy, -1f)

    /** Postes del parabrisas y filo del techo. */
    private fun marco(hw: Float, hh: Float, u: Float) {
        gris(0.13f, 0.12f, 0.14f)
        plano(-hw, hh - 0.07f * u, hw, hh - 0.07f * u, hw, hh, -hw, hh)
        plano(-hw, -hh, -hw + 0.015f * u, -hh, -hw + 0.13f * u, hh, -hw, hh)
        plano(hw - 0.015f * u, -hh, hw, -hh, hw, hh, hw - 0.13f * u, hh)
        gris(0.22f, 0.20f, 0.22f)
        plano(-hw + 0.12f * u, hh - 0.085f * u, hw - 0.12f * u, hh - 0.085f * u, hw - 0.12f * u, hh - 0.07f * u, -hw + 0.12f * u, hh - 0.07f * u)
    }

    private fun tablero(hw: Float, hh: Float, u: Float, noche: Float) {
        val alto = -hh + 0.36f * u
        gris(0.30f, 0.27f, 0.28f)
        plano(-hw, alto - 0.04f * u, hw, alto - 0.04f * u, hw, alto, -hw, alto)
        gris(0.17f, 0.15f, 0.17f)
        plano(-hw, -hh, hw, -hh, hw, alto - 0.04f * u, -hw, alto - 0.04f * u)
        // Radio y guantera.
        gris(0.09f, 0.08f, 0.10f)
        plano(0.10f * u, -hh + 0.10f * u, 0.52f * u, -hh + 0.10f * u, 0.52f * u, -hh + 0.24f * u, 0.10f * u, -hh + 0.24f * u)
        val k = 0.55f + 0.45f * noche
        rafaga.color(0.95f * k, 0.55f * k, 0.15f * k, 1f)
        plano(0.16f * u, -hh + 0.155f * u, 0.36f * u, -hh + 0.155f * u, 0.36f * u, -hh + 0.205f * u, 0.16f * u, -hh + 0.205f * u)
        gris(0.24f, 0.22f, 0.24f)
        plano(0.66f * u, -hh + 0.05f * u, 1.24f * u, -hh + 0.05f * u, 1.24f * u, -hh + 0.25f * u, 0.66f * u, -hh + 0.25f * u)
    }

    private fun relojes(hh: Float, u: Float, velocidad: Float, noche: Float) {
        val cy = -hh + 0.36f * u
        // Visera de los relojes, a través del volante.
        gris(0.10f, 0.09f, 0.11f)
        abanico(-0.42f * u, cy - 0.02f * u, 0.27f * u, 0.13f * u)
        val k = 0.45f + 0.55f * noche
        rafaga.color(0.80f * k, 0.76f * k, 0.62f * k, 1f)
        abanico(-0.52f * u, cy - 0.005f * u, 0.085f * u, 0.085f * u); abanico(-0.32f * u, cy - 0.005f * u, 0.085f * u, 0.085f * u)
        rafaga.color(0.10f, 0.09f, 0.11f, 1f)
        abanico(-0.52f * u, cy - 0.005f * u, 0.068f * u, 0.068f * u); abanico(-0.32f * u, cy - 0.005f * u, 0.068f * u, 0.068f * u)
        rafaga.color(1f, 0.32f, 0.12f, 1f)
        val f = (abs(velocidad) / Movimiento3d.COCHE_MAX.toFloat()).coerceIn(0f, 1f)
        aguja(-0.52f * u, cy, 0.072f * u, 2.9f - 2.66f * f); aguja(-0.32f * u, cy, 0.072f * u, 2.9f - 2.2f * (0.12f + 0.75f * ((f * 3.4f) % 1f)))
    }

    private fun aguja(x: Float, y: Float, l: Float, t: Float) = rafaga.linea(x, y, -1f, x + cos(t) * l, y + sin(t) * l, -1f, l * 0.07f)

    /** Media luna hacia arriba hecha con cuadros. */
    private fun abanico(x: Float, y: Float, rx: Float, ry: Float) {
        for (i in 0 until 5) {
            val a = i * PASO_ABANICO; val b = (i + 1) * PASO_ABANICO
            plano(x, y, x + cos(a) * rx, y + sin(a) * ry, x + cos(b) * rx, y + sin(b) * ry, x, y)
        }
    }

    private fun volante(x: Float, y: Float, r: Float, giro: Float) {
        val dentro = r * 0.84f; val achatado = 0.90f
        gris(0.07f, 0.06f, 0.08f)
        for (i in 0 until LADOS) {
            val a = giro + i * PASO_ARO; val b = a + PASO_ARO
            plano(x + cos(a) * dentro, y + sin(a) * dentro * achatado, x + cos(b) * dentro, y + sin(b) * dentro * achatado, x + cos(b) * r, y + sin(b) * r * achatado, x + cos(a) * r, y + sin(a) * r * achatado)
        }
        gris(0.16f, 0.15f, 0.17f)
        for (k in 0..2) {
            val t = giro + k * 2.0944f - 1.5708f
            val nx = -sin(t) * r * 0.075f; val ny = cos(t) * r * 0.075f; val ex = cos(t) * dentro; val ey = sin(t) * dentro * achatado
            plano(x - nx, y - ny, x + ex - nx, y + ey - ny, x + ex + nx, y + ey + ny, x + nx, y + ny)
        }
        gris(0.13f, 0.12f, 0.14f)
        val c = r * 0.24f
        plano(x - c, y - c * 0.8f, x + c, y - c * 0.8f, x + c, y + c * 0.8f, x - c, y + c * 0.8f)
    }

    /** Espejo con el pinito colgado: se mece con las curvas y los frenones. */
    private fun espejo(hh: Float, u: Float, motor: Motor3d) {
        val x = 0.30f * u; val y = hh - 0.21f * u; val a = 0.21f * u; val h = 0.065f * u
        gris(0.08f, 0.07f, 0.09f)
        plano(x - 0.012f * u, y, x + 0.012f * u, y, x + 0.012f * u, hh, x - 0.012f * u, hh)
        plano(x - a, y - h, x + a, y - h, x + a, y + h, x - a, y + h)
        val c = motor.ambiente.horizonte
        rafaga.color(c[0] * 0.75f, c[1] * 0.78f, c[2] * 0.85f, 1f)
        plano(x - a * 0.92f, y - h * 0.78f, x + a * 0.92f, y - h * 0.78f, x + a * 0.92f, y + h * 0.78f, x - a * 0.92f, y + h * 0.78f)
        val meta = (-motor.escena.volante * 0.22f + motor.escena.coche.cabeceo * 1.5f).coerceIn(-0.5f, 0.5f)
        empuje += (meta - mece) * 0.09f; empuje *= 0.93f; mece += empuje
        val sx = sin(mece); val sy = -cos(mece); val y0 = y - h
        val px = x + sx * 0.16f * u; val py = y0 + sy * 0.16f * u
        gris(0.75f, 0.72f, 0.65f)
        rafaga.linea(x, y0, -1f, px, py, -1f, 0.0028f * u)
        gris(0.16f, 0.55f, 0.24f)
        for (k in 0..2) {
            val d = k * 0.042f * u; val w = (0.028f + k * 0.014f) * u
            val bx = px + sx * (d + 0.062f * u); val by = py + sy * (d + 0.062f * u); val tx = px + sx * d; val ty = py + sy * d
            plano(bx + sy * w, by - sx * w, bx - sy * w, by + sx * w, tx, ty, tx, ty)
        }
    }

    private companion object {
        const val LADOS = 16
        const val PASO_ARO = 0.3926991f
        const val PASO_ABANICO = 0.62831855f
    }
}
