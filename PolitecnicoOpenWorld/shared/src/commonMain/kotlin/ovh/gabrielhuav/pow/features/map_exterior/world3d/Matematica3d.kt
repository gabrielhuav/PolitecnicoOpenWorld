package ovh.gabrielhuav.pow.features.map_exterior.world3d

import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

// Matemática del mundo 3D (sin Android ni OpenGL: se prueba en JVM y sirve para iOS).
// Ejes: x = este, y = arriba, z = SUR (el norte es -z). Metros desde un origen lat/lon.
// Rumbo (yaw) en radianes: 0 = norte, crece hacia el este (como `vehicleRotation`).

const val METROS_POR_GRADO = 111_320.0

/** Convierte entre lat/lon (lo que usa el ViewModel) y metros locales (lo que se dibuja). */
class Proyeccion3d(val lat0: Double, val lon0: Double) {
    private val kLon = METROS_POR_GRADO * cos(lat0 * PI / 180.0)
    fun x(lon: Double): Float = ((lon - lon0) * kLon).toFloat()
    fun z(lat: Double): Float = (-(lat - lat0) * METROS_POR_GRADO).toFloat()
    fun lat(z: Float): Double = lat0 - z / METROS_POR_GRADO
    fun lon(x: Float): Double = lon0 + x / kLon
    fun geo(x: Float, z: Float): GeoPoint = GeoPoint(lat(z), lon(x))
}

/** Lleva un ángulo en radianes a (-PI, PI]. */
fun normalizarAngulo(a: Float): Float {
    val dos = (2 * PI).toFloat()
    var r = a % dos
    if (r > PI.toFloat()) r -= dos
    if (r <= -PI.toFloat()) r += dos
    return r
}

/** Fracción de acercamiento por cuadro que no depende de los fps ([tau] = segundos para recorrer ~63 %). */
fun suavizado(dt: Float, tau: Float): Float = if (tau <= 0f) 1f else 1f - exp(-dt / tau)

/** Ángulo matemático de POW (`playerMoveAngle`: cos = este, sin = norte) → rumbo (0 = norte, + hacia el este). */
fun rumboDeAnguloMatematico(a: Double): Float = normalizarAngulo((PI / 2 - a).toFloat())

/** Dirección del joystick (0 = derecha, PI/2 = arriba) vista con la cámara girada [yaw] → ángulo matemático del mundo. */
fun anguloMundoDeJoystick(anguloJoystick: Double, yawCamara: Float): Double = anguloJoystick - yawCamara

/** Matrices 4×4 por columnas, como las espera OpenGL. Todas escriben en [out] para no crear basura por cuadro. */
object Mat4 {
    fun identidad(out: FloatArray) {
        out.fill(0f); out[0] = 1f; out[5] = 1f; out[10] = 1f; out[15] = 1f
    }

    fun perspectiva(out: FloatArray, fovVertical: Float, aspecto: Float, cerca: Float, lejos: Float) {
        val f = 1f / tan(fovVertical / 2f)
        out.fill(0f)
        out[0] = f / aspecto; out[5] = f
        out[10] = (lejos + cerca) / (cerca - lejos); out[11] = -1f
        out[14] = 2f * lejos * cerca / (cerca - lejos)
    }

    /** Vista SOLO de giro (la traslación se resta antes, en metros locales: así no se pierde precisión lejos del origen). */
    fun vista(out: FloatArray, yaw: Float, pitch: Float) {
        val sy = sin(yaw); val cy = cos(yaw); val sp = sin(pitch); val cp = cos(pitch)
        // adelante = (sy*cp, sp, -cy*cp); derecha = (cy, 0, sy); arriba = derecha x adelante
        val ux = -sy * sp; val uy = cp; val uz = cy * sp
        out[0] = cy; out[4] = 0f; out[8] = sy; out[12] = 0f
        out[1] = ux; out[5] = uy; out[9] = uz; out[13] = 0f
        out[2] = -sy * cp; out[6] = -sp; out[10] = cy * cp; out[14] = 0f
        out[3] = 0f; out[7] = 0f; out[11] = 0f; out[15] = 1f
    }

    fun multiplicar(out: FloatArray, a: FloatArray, b: FloatArray) {
        for (c in 0..3) for (f in 0..3) {
            out[c * 4 + f] = a[f] * b[c * 4] + a[4 + f] * b[c * 4 + 1] + a[8 + f] * b[c * 4 + 2] + a[12 + f] * b[c * 4 + 3]
        }
    }
}

/** Los seis planos de recorte de una matriz vista-proyección, para no dibujar lo que no se ve. */
class Frustum {
    private val p = FloatArray(24)

    fun desde(m: FloatArray) {
        for (i in 0..2) for (s in 0..1) {
            val k = (i * 2 + s) * 4
            val signo = if (s == 0) 1f else -1f
            var x = m[3] + signo * m[i]
            var y = m[7] + signo * m[4 + i]
            var z = m[11] + signo * m[8 + i]
            var w = m[15] + signo * m[12 + i]
            val l = sqrt(x * x + y * y + z * z)
            if (l > 0f) { x /= l; y /= l; z /= l; w /= l }
            p[k] = x; p[k + 1] = y; p[k + 2] = z; p[k + 3] = w
        }
    }

    fun caja(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float): Boolean {
        for (i in 0..5) {
            val k = i * 4
            val x = if (p[k] > 0f) x1 else x0
            val y = if (p[k + 1] > 0f) y1 else y0
            val z = if (p[k + 2] > 0f) z1 else z0
            if (p[k] * x + p[k + 1] * y + p[k + 2] * z + p[k + 3] < 0f) return false
        }
        return true
    }

    fun esfera(x: Float, y: Float, z: Float, r: Float): Boolean {
        for (i in 0..5) {
            val k = i * 4
            if (p[k] * x + p[k + 1] * y + p[k + 2] * z + p[k + 3] < -r) return false
        }
        return true
    }
}

/** Transformación afín 3×4 por filas (12 floats): los huesos de personajes y coches. */
object Afin {
    fun identidad(out: FloatArray, o: Int) {
        for (i in 0..11) out[o + i] = 0f
        out[o] = 1f; out[o + 5] = 1f; out[o + 10] = 1f
    }

    /** out = padre · T(p + desp) · Rz · Ry · Rx · T(-p). Giros en radianes. [padre] < 0 = sin padre. */
    fun hueso(
        out: FloatArray, o: Int, padre: Int, px: Float, py: Float, pz: Float,
        rx: Float, ry: Float, rz: Float, dx: Float = 0f, dy: Float = 0f, dz: Float = 0f,
    ) {
        val cx = cos(rx); val sx = sin(rx); val cy = cos(ry); val sy = sin(ry); val cz = cos(rz); val sz = sin(rz)
        val a00 = cz * cy; val a01 = cz * sy * sx - sz * cx; val a02 = cz * sy * cx + sz * sx
        val a10 = sz * cy; val a11 = sz * sy * sx + cz * cx; val a12 = sz * sy * cx - cz * sx
        val a20 = -sy; val a21 = cy * sx; val a22 = cy * cx
        val tx = px + dx - (a00 * px + a01 * py + a02 * pz)
        val ty = py + dy - (a10 * px + a11 * py + a12 * pz)
        val tz = pz + dz - (a20 * px + a21 * py + a22 * pz)
        if (padre < 0) {
            out[o] = a00; out[o + 1] = a01; out[o + 2] = a02; out[o + 3] = tx
            out[o + 4] = a10; out[o + 5] = a11; out[o + 6] = a12; out[o + 7] = ty
            out[o + 8] = a20; out[o + 9] = a21; out[o + 10] = a22; out[o + 11] = tz
            return
        }
        for (f in 0..2) {
            val q = padre + f * 4
            val m0 = out[q]; val m1 = out[q + 1]; val m2 = out[q + 2]; val m3 = out[q + 3]
            val d = o + f * 4
            out[d] = m0 * a00 + m1 * a10 + m2 * a20
            out[d + 1] = m0 * a01 + m1 * a11 + m2 * a21
            out[d + 2] = m0 * a02 + m1 * a12 + m2 * a22
            out[d + 3] = m0 * tx + m1 * ty + m2 * tz + m3
        }
    }

    /** Lleva un hueso (espacio del modelo) al mundo relativo a la cámara: giro por rumbo, escala y posición. */
    fun alMundo(out: FloatArray, o: Int, yaw: Float, k: Float, x: Float, y: Float, z: Float) {
        // El frente del modelo es +z; rumbo 0 mira al norte (-z): giro de PI - rumbo alrededor de y.
        val c = -cos(yaw) * k; val s = sin(yaw) * k
        val m0 = out[o]; val m1 = out[o + 1]; val m2 = out[o + 2]; val m3 = out[o + 3]
        val n0 = out[o + 8]; val n1 = out[o + 9]; val n2 = out[o + 10]; val n3 = out[o + 11]
        out[o] = m0 * c + n0 * s; out[o + 1] = m1 * c + n1 * s; out[o + 2] = m2 * c + n2 * s; out[o + 3] = m3 * c + n3 * s + x
        for (i in 4..7) out[o + i] *= k
        out[o + 7] += y
        out[o + 8] = -m0 * s + n0 * c; out[o + 9] = -m1 * s + n1 * c; out[o + 10] = -m2 * s + n2 * c; out[o + 11] = -m3 * s + n3 * c + z
    }
}

/** Número pseudoaleatorio estable (misma semilla = misma ciudad en todos los teléfonos). */
class Azar(semilla: Long) {
    private var s = semilla * -7046029254386353131L + 0x632BE59BD9B4E019L
    fun largo(): Long {
        s += -7046029254386353131L
        var z = s
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        return z xor (z ushr 31)
    }
    /** 0 (incluido) a 1 (excluido). */
    fun f(): Float = ((largo() ushr 40).toInt()) / 16777216f
    fun entre(a: Float, b: Float): Float = a + (b - a) * f()
    fun n(tope: Int): Int = (f() * tope).toInt().coerceAtMost(tope - 1)
    fun <T> de(l: List<T>): T = l[n(l.size)]
    fun de(l: IntArray): Int = l[n(l.size)]
    fun prob(p: Float): Boolean = f() < p
}

/** Distancia al cuadrado de (px, pz) al segmento a-b. */
fun distancia2Segmento(px: Float, pz: Float, ax: Float, az: Float, bx: Float, bz: Float): Float {
    val dx = bx - ax; val dz = bz - az
    val l2 = dx * dx + dz * dz
    val t = if (l2 < 1e-9f) 0f else (((px - ax) * dx + (pz - az) * dz) / l2).coerceIn(0f, 1f)
    val qx = ax + dx * t - px; val qz = az + dz * t - pz
    return qx * qx + qz * qz
}

/** Metros entre los segmentos ab y cd; 0 = se cruzan. */
fun distanciaSegmentos(ax: Float, az: Float, bx: Float, bz: Float, cx: Float, cz: Float, dx: Float, dz: Float): Float {
    fun lado(px: Float, pz: Float, qx: Float, qz: Float, x: Float, z: Float) = (qx - px) * (z - pz) - (qz - pz) * (x - px)
    if (lado(ax, az, bx, bz, cx, cz) * lado(ax, az, bx, bz, dx, dz) < 0f && lado(cx, cz, dx, dz, ax, az) * lado(cx, cz, dx, dz, bx, bz) < 0f) return 0f
    return sqrt(minOf(
        minOf(distancia2Segmento(ax, az, cx, cz, dx, dz), distancia2Segmento(bx, bz, cx, cz, dx, dz)),
        minOf(distancia2Segmento(cx, cz, ax, az, bx, bz), distancia2Segmento(dx, dz, ax, az, bx, bz)),
    ))
}

/** ¿(px, pz) dentro del polígono [p] = x,z,x,z…? */
fun dentroPoligono(p: FloatArray, px: Float, pz: Float): Boolean {
    var d = false
    val n = p.size / 2
    var j = n - 1
    for (i in 0 until n) {
        val xi = p[i * 2]; val zi = p[i * 2 + 1]; val xj = p[j * 2]; val zj = p[j * 2 + 1]
        if ((zi > pz) != (zj > pz) && px < (xj - xi) * (pz - zi) / (zj - zi) + xi) d = !d
        j = i
    }
    return d
}

/** Área con signo de un polígono x,z,x,z… (positiva = horario visto desde arriba con z hacia el sur). */
fun areaPoligono(p: FloatArray): Float {
    var s = 0f
    val n = p.size / 2
    for (i in 0 until n) { val j = (i + 1) % n; s += p[i * 2] * p[j * 2 + 1] - p[j * 2] * p[i * 2 + 1] }
    return s / 2f
}

/** Triangula un polígono simple por orejas. Devuelve índices de vértice de tres en tres, vistos desde ARRIBA antihorarios. */
fun triangular(p: FloatArray): IntArray {
    val n = p.size / 2
    if (n < 3) return IntArray(0)
    val orden = ArrayList<Int>(n)
    // En pantalla (x derecha, z abajo) el área positiva es horaria: para que la cara mire hacia arriba se recorre al revés.
    if (areaPoligono(p) > 0) for (i in n - 1 downTo 0) orden.add(i) else for (i in 0 until n) orden.add(i)
    val r = ArrayList<Int>((n - 2) * 3)
    fun cruz(a: Int, b: Int, c: Int): Float =
        (p[b * 2] - p[a * 2]) * (p[c * 2 + 1] - p[a * 2 + 1]) - (p[b * 2 + 1] - p[a * 2 + 1]) * (p[c * 2] - p[a * 2])
    var guardia = n * n + 8
    while (orden.size > 3 && guardia-- > 0) {
        var corte = false
        for (i in orden.indices) {
            val a = orden[(i + orden.size - 1) % orden.size]; val b = orden[i]; val c = orden[(i + 1) % orden.size]
            val k = cruz(a, b, c)
            if (k >= 0f) { if (abs(k) < 1e-6f) { orden.removeAt(i); corte = true; break } else continue }
            var libre = true
            for (q in orden) {
                if (q == a || q == b || q == c) continue
                if (cruz(a, b, q) <= 0f && cruz(b, c, q) <= 0f && cruz(c, a, q) <= 0f) { libre = false; break }
            }
            if (!libre) continue
            r.add(a); r.add(b); r.add(c); orden.removeAt(i); corte = true
            break
        }
        if (!corte) break
    }
    if (orden.size == 3) { r.add(orden[0]); r.add(orden[1]); r.add(orden[2]) }
    return r.toIntArray()
}
