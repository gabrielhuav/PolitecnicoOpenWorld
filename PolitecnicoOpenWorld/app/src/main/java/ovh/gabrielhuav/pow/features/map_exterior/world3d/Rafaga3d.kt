package ovh.gabrielhuav.pow.features.map_exterior.world3d

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Cuadros sueltos que cambian en cada fotograma: sombras, destellos, luces de coche, disparos, flechas y el tablero.
 * Coordenadas relativas a la cámara. Reutiliza sus arreglos: no crea basura al dibujar.
 */
internal class Rafaga3d(private val maximo: Int) {
    private val d = FloatArray(maximo * 4 * POR_VERTICE)
    private val b: FloatBuffer = ByteBuffer.allocateDirect(d.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
    private val ib: ShortBuffer = ByteBuffer.allocateDirect(maximo * 12).order(ByteOrder.nativeOrder()).asShortBuffer().also {
        for (i in 0 until maximo) {
            val k = i * 4
            it.put(k.toShort()); it.put((k + 1).toShort()); it.put((k + 2).toShort())
            it.put(k.toShort()); it.put((k + 2).toShort()); it.put((k + 3).toShort())
        }
        it.position(0)
    }
    private var n = 0
    var r = 1f; var g = 1f; var bl = 1f; var a = 1f
    private var u0 = 0f; private var v0 = 0f; private var u1 = 0f; private var v1 = 0f

    fun limpiar() { n = 0 }
    fun color(r: Float, g: Float, b: Float, a: Float) { this.r = r; this.g = g; this.bl = b; this.a = a }

    fun celda(c: Celda) {
        u0 = c.u0; v0 = c.v0
        u1 = u0 + c.lado / AtlasPs1.ANCHO; v1 = v0 + c.lado / AtlasPs1.ALTO
    }

    private fun v(o: Int, x: Float, y: Float, z: Float, u: Float, w: Float) {
        d[o] = x; d[o + 1] = y; d[o + 2] = z; d[o + 3] = u; d[o + 4] = w
        d[o + 5] = r; d[o + 6] = g; d[o + 7] = bl; d[o + 8] = a
    }

    /** Cuadro libre: a abajo-izquierda, b abajo-derecha, c arriba-derecha, d arriba-izquierda. */
    fun cuadro(
        ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, cx: Float, cy: Float, cz: Float, dx: Float, dy: Float, dz: Float,
    ) {
        if (n >= maximo) return
        val o = n * 4 * POR_VERTICE
        v(o, ax, ay, az, u0, v1); v(o + POR_VERTICE, bx, by, bz, u1, v1)
        v(o + 2 * POR_VERTICE, cx, cy, cz, u1, v0); v(o + 3 * POR_VERTICE, dx, dy, dz, u0, v0)
        n++
    }

    /** Tumbado en el piso: centro, medio largo y medio ancho, girado hacia [rumbo]. */
    fun piso(x: Float, y: Float, z: Float, largo: Float, ancho: Float, rumbo: Float) {
        val fx = sin(rumbo); val fz = -cos(rumbo); val rx = -fz; val rz = fx
        cuadro(
            x - fx * largo - rx * ancho, y, z - fz * largo - rz * ancho, x - fx * largo + rx * ancho, y, z - fz * largo + rz * ancho,
            x + fx * largo + rx * ancho, y, z + fz * largo + rz * ancho, x + fx * largo - rx * ancho, y, z + fz * largo - rz * ancho,
        )
    }

    /** Mirando siempre a la cámara. [der] y [arr] = ejes de la vista. */
    fun cartel(x: Float, y: Float, z: Float, radio: Float, der: FloatArray, arr: FloatArray, estira: Float = 1f) {
        val rx = der[0] * radio; val ry = der[1] * radio; val rz = der[2] * radio
        val k = radio * estira
        val ux = arr[0] * k; val uy = arr[1] * k; val uz = arr[2] * k
        cuadro(x - rx - ux, y - ry - uy, z - rz - uz, x + rx - ux, y + ry - uy, z + rz - uz, x + rx + ux, y + ry + uy, z + rz + uz, x - rx + ux, y - ry + uy, z - rz + uz)
    }

    /** Línea gruesa entre dos puntos, ancha hacia la cámara (disparos, cables). */
    fun linea(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, medio: Float) {
        val dx = bx - ax; val dy = by - ay; val dz = bz - az
        // Perpendicular a la línea y a la mirada (la cámara está en el origen).
        var nx = dy * az - dz * ay; var ny = dz * ax - dx * az; var nz = dx * ay - dy * ax
        val l = sqrt(nx * nx + ny * ny + nz * nz)
        if (l < 1e-5f) return
        nx *= medio / l; ny *= medio / l; nz *= medio / l
        cuadro(ax - nx, ay - ny, az - nz, bx - nx, by - ny, bz - nz, bx + nx, by + ny, bz + nz, ax + nx, ay + ny, az + nz)
    }

    fun dibujar() {
        if (n == 0) return
        b.position(0); b.put(d, 0, n * 4 * POR_VERTICE)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0); GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)
        b.position(0); GLES20.glVertexAttribPointer(0, 3, GLES20.GL_FLOAT, false, POR_VERTICE * 4, b)
        b.position(3); GLES20.glVertexAttribPointer(1, 2, GLES20.GL_FLOAT, false, POR_VERTICE * 4, b)
        b.position(5); GLES20.glVertexAttribPointer(2, 4, GLES20.GL_FLOAT, false, POR_VERTICE * 4, b)
        ib.position(0); GLES20.glDrawElements(GLES20.GL_TRIANGLES, n * 6, GLES20.GL_UNSIGNED_SHORT, ib)
    }

    private companion object { const val POR_VERTICE = 9 }
}
