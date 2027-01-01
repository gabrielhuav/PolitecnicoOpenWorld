package ovh.gabrielhuav.pow.features.map_exterior.world3d

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/** Cielo por vértice: degradado según la hora (y encima el cielo pintado), sol o luna, estrellas y la franja de cerros y ciudad en el horizonte. */
internal class Cielo3d {
    private val d = FloatArray(LADOS * (ANILLOS.size - 1) * 6 * 9)
    private val b: FloatBuffer = ByteBuffer.allocateDirect(d.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
    private var n = 0
    private val c = FloatArray(3)

    private fun v(ang: Float, elev: Float, u: Float, w: Float, r: Float, g: Float, bl: Float, a: Float) {
        val h = cos(elev)
        d[n++] = sin(ang) * h; d[n++] = sin(elev); d[n++] = -cos(ang) * h
        d[n++] = u; d[n++] = w; d[n++] = r; d[n++] = g; d[n++] = bl; d[n++] = a
    }

    private fun color(amb: Ambiente3d, elev: Float) {
        val f = max(0f, sin(elev)).toDouble().pow(0.55).toFloat()
        for (i in 0..2) c[i] = amb.horizonte[i] + (amb.cenit[i] - amb.horizonte[i]) * f
    }

    private fun emitir() {
        b.position(0); b.put(d, 0, n)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0); GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)
        b.position(0); GLES20.glVertexAttribPointer(0, 3, GLES20.GL_FLOAT, false, 36, b)
        b.position(3); GLES20.glVertexAttribPointer(1, 2, GLES20.GL_FLOAT, false, 36, b)
        b.position(5); GLES20.glVertexAttribPointer(2, 4, GLES20.GL_FLOAT, false, 36, b)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, n / 9)
        n = 0
    }

    /**
     * Degradado de la hora. El alfa dice cuánto lo tapa el cielo pintado ([fuerza] = 0: nada): en el horizonte deja ver el color de la
     * niebla y arriba se pierde en el cenit. Una imagen cubre medio horizonte, así que da dos vueltas.
     */
    fun degradado(amb: Ambiente3d, fuerza: Float) {
        n = 0
        for (k in 0 until ANILLOS.size - 1) for (i in 0 until LADOS) {
            val a0 = i * PASO; val a1 = (i + 1) * PASO; val e0 = ANILLOS[k]; val e1 = ANILLOS[k + 1]
            color(amb, e0); val r0 = c[0]; val g0 = c[1]; val b0 = c[2]
            color(amb, e1)
            val u0 = i * VUELTAS / LADOS; val u1 = (i + 1) * VUELTAS / LADOS
            val w0 = (1f - e0 / ALTO_PINTADO).coerceIn(0f, 1f); val w1 = (1f - e1 / ALTO_PINTADO).coerceIn(0f, 1f)
            val o0 = pintado(k, amb) * fuerza; val o1 = pintado(k + 1, amb) * fuerza
            v(a0, e0, u0, w0, r0, g0, b0, o0); v(a1, e0, u1, w0, r0, g0, b0, o0); v(a1, e1, u1, w1, c[0], c[1], c[2], o1)
            v(a0, e0, u0, w0, r0, g0, b0, o0); v(a1, e1, u1, w1, c[0], c[1], c[2], o1); v(a0, e1, u0, w1, c[0], c[1], c[2], o1)
        }
        emitir()
    }

    /** Con neblina, lo bajo del cielo es del mismo color que la niebla: si no, los edificios se recortan contra él. */
    private fun pintado(k: Int, amb: Ambiente3d): Float = if (k <= 4) PINTADO[k] * (1f - 0.7f * amb.bruma) else PINTADO[k]

    /** Cerros y ciudad lejana (el de respaldo trae también nubes); de noche las ventanitas se quedan más claras porque la textura ya las trae. */
    fun franja(amb: Ambiente3d) {
        n = 0
        val r = amb.lejos[0]; val g = amb.lejos[1]; val bl = amb.lejos[2]; val a = 1f - 0.92f * amb.bruma
        for (i in 0 until LADOS) {
            val a0 = i * PASO; val a1 = (i + 1) * PASO; val u0 = i / LADOS.toFloat(); val u1 = (i + 1) / LADOS.toFloat()
            v(a0, BAJO, u0, 1f, r, g, bl, a); v(a1, BAJO, u1, 1f, r, g, bl, a); v(a1, ALTO, u1, 0f, r, g, bl, a)
            v(a0, BAJO, u0, 1f, r, g, bl, a); v(a1, ALTO, u1, 0f, r, g, bl, a); v(a0, ALTO, u0, 0f, r, g, bl, a)
        }
        emitir()
    }

    /** Sol de oriente a poniente, luna del otro lado y estrellas fijas. Se dibujan con luz sumada; las nubes de lluvia los tapan y las pintadas apagan un poco las estrellas. */
    fun astros(r: Rafaga3d, amb: Ambiente3d, der: FloatArray, arr: FloatArray, pintado: Float) {
        val h = amb.hora; val claro = 1f - amb.cubierto
        if (claro < 0.02f) return
        r.celda(Celda.halo)
        if (h in 5.8f..19.7f) {
            // El disco va donde dicen las sombras: los dos salen de [Ambiente3d.discoSol].
            val s = amb.discoSol; val alto = max(0f, s[1]); val y = max(-0.05f, s[1])
            r.color(1f, 0.66f + 0.30f * alto, 0.34f + 0.50f * alto, 0.95f * claro); r.cartel(s[0], y, s[2], 0.20f, der, arr)
            r.color(1f, 0.90f + 0.08f * alto, 0.70f + 0.25f * alto, claro); r.cartel(s[0], y, s[2], 0.07f, der, arr)
        }
        if (amb.noche < 0.4f) return
        val k = (amb.noche - 0.4f) / 0.6f * claro
        val l = amb.discoLuna; val ly = max(0.1f, l[1])
        r.color(0.60f, 0.72f, 1f, 0.55f * k); r.cartel(l[0], ly, l[2], 0.13f, der, arr)
        r.color(0.95f, 0.97f, 1f, k); r.cartel(l[0], ly, l[2], 0.045f, der, arr)
        r.celda(Celda.liso)
        for (i in 0 until ESTRELLAS) {
            val e = ESTRELLA; val o = i * 3
            r.color(1f, 1f, 1f, (0.55f - 0.2f * pintado) * k * e[o + 2])
            r.cartel(sin(e[o]) * cos(e[o + 1]), sin(e[o + 1]), -cos(e[o]) * cos(e[o + 1]), 0.0022f, der, arr)
        }
    }

    private companion object {
        const val LADOS = 20
        const val PASO = (2 * PI / LADOS).toFloat()
        const val BAJO = -0.045f
        const val ALTO = 0.33f
        val ANILLOS = floatArrayOf(-1.5f, -0.02f, 0.05f, 0.14f, 0.30f, 0.55f, 0.80f, 1.20f, 1.5707f)
        /** Cuánto tapa el cielo pintado en cada anillo, y las medidas de su imagen (`lote_cielos.py`). */
        val PINTADO = floatArrayOf(0f, 0f, 0.45f, 0.65f, 1f, 1f, 1f, 0f, 0f)
        const val ALTO_PINTADO = 1.20f
        const val VUELTAS = 2f
        const val ESTRELLAS = 70
        val ESTRELLA = FloatArray(ESTRELLAS * 3).also { val z = Azar(77L); for (i in it.indices) it[i] = when (i % 3) { 0 -> z.entre(0f, 6.28f); 1 -> z.entre(0.3f, 1.4f); else -> z.entre(0.35f, 1f) } }
    }
}
