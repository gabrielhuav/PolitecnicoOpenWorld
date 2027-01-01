package ovh.gabrielhuav.pow.features.map_exterior.world3d.interior

import ovh.gabrielhuav.pow.features.map_exterior.world3d.Seguido3d
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.test.assertTrue

/** Un interior hecho de cajas, sin archivo: cada prueba arma el rincón que le interesa. Todo empieza vacío, con su suelo y su techo. */
internal class SalaDePrueba(override val ancho: Float, override val fondo: Float, pisos: List<Pair<Float, Float>>, override val escaleras: List<EscaleraInterior> = emptyList()) : TerrenoInterior {
    private val c = (ancho / P).roundToInt(); private val f = (fondo / P).roundToInt()
    override val nNiveles = pisos.size
    private val suelos = Array(nNiveles) { n -> FloatArray(c * f) { pisos[n].first } }
    private val techos = Array(nNiveles) { n -> FloatArray(c * f) { pisos[n].second } }
    private val muros = Array(nNiveles) { BooleanArray(c * f) }
    private val altos = Array(nNiveles) { FloatArray(c * f) }
    private val topa = Array(nNiveles) { BooleanArray(c * f) }

    private inline fun cada(x0: Float, z0: Float, x1: Float, z1: Float, hacer: (Int, Float, Float) -> Unit) {
        for (j in (z0 / P).roundToInt() until (z1 / P).roundToInt()) for (i in (x0 / P).roundToInt() until (x1 / P).roundToInt()) hacer(j * c + i, (i + 0.5f) * P, (j + 0.5f) * P)
    }

    fun muro(n: Int, x0: Float, z0: Float, x1: Float, z1: Float, hay: Boolean = true) = apply { cada(x0, z0, x1, z1) { k, _, _ -> muros[n][k] = hay } }
    /** Abre un vano en un muro, con su dintel. */
    fun puerta(n: Int, x0: Float, z0: Float, x1: Float, z1: Float, dintel: Float) = muro(n, x0, z0, x1, z1, false).techo(n, x0, z0, x1, z1) { _, _ -> dintel }
    fun mueble(n: Int, x0: Float, z0: Float, x1: Float, z1: Float, alto: Float) = apply { cada(x0, z0, x1, z1) { k, _, _ -> altos[n][k] = alto } }
    fun suelo(n: Int, x0: Float, z0: Float, x1: Float, z1: Float, y: (Float, Float) -> Float) = apply { cada(x0, z0, x1, z1) { k, x, z -> suelos[n][k] = y(x, z) } }
    fun techo(n: Int, x0: Float, z0: Float, x1: Float, z1: Float, y: (Float, Float) -> Float) = apply { cada(x0, z0, x1, z1) { k, x, z -> techos[n][k] = y(x, z) } }

    /** Engorda muros y muebles con el cuerpo, como la herramienta: 25 cm, y 15 donde a 25 no se cabría (las puertas). */
    fun cerrar() = apply {
        for (n in 0 until nNiveles) for (j in 0 until f) for (i in 0 until c) {
            val k = j * c + i; val y = suelos[n][k]; var t = techos[n][k] - y < 1.95f
            for (b in -2..2) for (a in -2..2) if (a * a + b * b <= 4) {
                val q = i + a; val r = j + b
                if (q !in 0 until c || r !in 0 until f) { t = true; continue }
                // Del otro lado de la línea de una escalera se pisa el otro piso, que ahí está a la misma altura.
                val p = Nivel3d.cruzar(this, n, (i + 0.5f) * P, (j + 0.5f) * P, (q + 0.5f) * P, (r + 0.5f) * P)
                if (muros[p][r * c + q] || altos[p][r * c + q] > 0f || abs(suelos[p][r * c + q] - y) > 0.5f) t = true
            }
            topa[n][k] = t
        }
    }

    private fun cuadro(x: Float, z: Float) = if (!(x >= 0f && z >= 0f && x < ancho && z < fondo)) -1 else min(f - 1, (z / P).toInt()) * c + min(c - 1, (x / P).toInt())
    override fun suelo(nivel: Int, x: Float, z: Float) = cuadro(x, z).let { if (it < 0) suelos[nivel][0] else suelos[nivel][it] }
    override fun techo(nivel: Int, x: Float, z: Float) = cuadro(x, z).let { if (it < 0) techos[nivel][0] else techos[nivel][it] }
    override fun muro(nivel: Int, x: Float, z: Float) = cuadro(x, z).let { it < 0 || muros[nivel][it] }
    override fun mueble(nivel: Int, x: Float, z: Float) = cuadro(x, z).let { if (it < 0) 0f else altos[nivel][it] }
    override fun bloquea(nivel: Int, x: Float, z: Float) = cuadro(x, z).let { it < 0 || topa[nivel][it] }

    companion object {
        const val P = PaqueteInterior.PASO

        /** Un cuarto pelón de [a] × [b] metros por dentro, con muros de 12 cm. */
        fun cuarto(a: Float, b: Float, techo: Float) = SalaDePrueba(a + 2 * P, b + 2 * P, listOf(0f to techo)).bordes(0)

        fun SalaDePrueba.bordes(n: Int) = muro(n, 0f, 0f, ancho, P).muro(n, 0f, fondo - P, ancho, fondo).muro(n, 0f, 0f, P, fondo).muro(n, ancho - P, 0f, ancho, fondo)

        /** Cuatro pisos de 3.4 m unidos por tres escaleras en U, una sobre otra, y un salón grande al frente. El tramo de salida es el izquierdo. */
        fun cuatroPisos(): SalaDePrueba {
            val n = 4; val h = 3.4f
            val s = SalaDePrueba(8f, 10f, (0 until n).map { it * h to it * h + 3.15f }, (0 until n - 1).map { EscaleraInterior("U$it", TipoEscalera.U, it, it + 1, floatArrayOf(MEDIO, 2.25f, MEDIO, 1f), floatArrayOf(4f, 1f, 6.625f, 5f)) })
            for (k in 0 until n) {
                val y = k * h
                s.bordes(k).muro(k, P, P, 3.875f, 5f).muro(k, 6.75f, P, 8f - P, 5f).muro(k, 3.875f, P, 6.75f, 1f)
                s.muro(k, 3.875f, 1f, 4f, 5f).muro(k, 6.625f, 1f, 6.75f, 5f)
                // Izquierda: de este piso al descanso de arriba. Derecha: del descanso de abajo a este piso.
                val sube = { _: Float, z: Float -> if (z < 2.25f) y + h / 2 else y + h / 2 * (5f - z) / 2.75f }
                val llega = { _: Float, z: Float -> if (z < 2.25f) y - h / 2 else y - h / 2 * (5f - z) / 2.75f }
                if (k < n - 1) s.suelo(k, 4f, 1f, MEDIO, 5f, sube).techo(k, 4f, 1f, MEDIO, 5f) { x, z -> if (k + 1 < n - 1) sube(x, z) + h - 0.25f else (n - 1) * h + 3.15f } else s.muro(k, 4f, 2.25f, 5.25f, 5f)
                if (k > 0) s.suelo(k, MEDIO, 1f, 6.625f, 5f, llega).techo(k, MEDIO, 1f, 6.625f, 5f) { x, z -> if (k < n - 1) llega(x, z) + h - 0.25f else y + 3.15f }
                // Bajo el primer tramo que llega queda un rincón al que sí se entra, hasta donde se cabe de pie.
                else s.suelo(k, MEDIO, 1f, 6.625f, 2.25f) { _, _ -> h / 2 }.techo(k, MEDIO, 2.25f, 6.625f, 5f) { _, z -> h - h / 2 * (5f - z) / 2.75f - 0.25f }.muro(k, MEDIO, 2.25f, 6.625f, 2.375f)
                s.mueble(k, 5.25f, 2.25f, 5.375f, 5f, 1f)
            }
            return s.cerrar()
        }
        /** En la orilla de un cuadro: en los pisos de en medio cada mitad del descanso está a su altura, y un cuadro no puede tener dos. */
        const val MEDIO = 5.25f

        /** Dos salones de 6 × 5 a los lados de un pasillo de 2 m, con puertas de 1 m y dintel a 2.1. Hay un librero junto a una de ellas. */
        fun pasillo(): SalaDePrueba = SalaDePrueba(12f, 7.5f, listOf(0f to 3f)).bordes(0)
            .muro(0, 5f, 0f, 5.125f, 7.5f).muro(0, 7f, 0f, 7.125f, 7.5f)
            .puerta(0, 5f, 2f, 5.125f, 3f, 2.1f).puerta(0, 7f, 4f, 7.125f, 5f, 2.1f)
            .mueble(0, 4.5f, 3.25f, 5f, 5f, 2f).mueble(0, 2f, 2f, 3.25f, 2.625f, 0.75f).mueble(0, 9f, 2f, 10.25f, 2.625f, 0.75f)
            .mueble(0, 2f, 4f, 2.5f, 4.5f, 0.85f).cerrar()
    }
}

/** Lleva la cámara como en el juego y revisa en cada cuadro lo que nunca debe pasar. */
internal class Paseo(val t: TerrenoInterior, nivel: Int, x: Float, z: Float, rumbo: Float = 0f, private val aspecto: Float = 2.1f) {
    val obstaculos = ObstaculosSala(t); val camara = CamaraSala3d(obstaculos); val piso = Nivel3d(t).apply { poner(nivel, x, z) }
    private val exacto = ObstaculosSala(t); private val s = Seguido3d()
    var cuadros = 0; var tapados = 0; var afuera = 0
    /** Lo más que se movió la lente en un cuadro, sin contar lo que se movió el jugador, y cuántas veces fue y vino. */
    var tiron = 0f; var tiembla = 0; var masCerca = 9f; var menosDistancia = 9f
    private var ax = 0f; private var ay = 0f; private var az = 0f; private var vx = 0f; private var vy = 0f; private var vz = 0f; private var hay = 0

    init { s.rumbo = rumbo; camara.mirarA(rumbo); cuadro(0f) }

    val distancia: Float get() = hypot(camara.x - piso.x, camara.z - piso.z)

    fun olvidar() { hay = 0; tiron = 0f; tiembla = 0; cuadros = 0; tapados = 0; afuera = 0; menosDistancia = 9f }

    fun quieto(segundos: Float) { s.velocidad = 0f; repeat((segundos * 60f).roundToInt()) { cuadro(1f / 60f) } }

    /** Camina si cabe. Devuelve si se movió. */
    fun paso(dx: Float, dz: Float, dt: Float = 1f / 60f): Boolean {
        val n = Nivel3d.cruzar(t, piso.nivel, piso.x, piso.z, piso.x + dx, piso.z + dz)
        val cabe = !t.bloquea(n, piso.x + dx, piso.z + dz)
        if (cabe) { piso.mover(piso.x + dx, piso.z + dz, dt); s.velocidad = hypot(dx, dz) / dt; s.rumbo = atan2(dx, -dz) } else s.velocidad = 0f
        cuadro(dt)
        return cabe
    }

    fun cuadro(dt: Float) {
        s.x = piso.x; s.y = piso.y; s.z = piso.z
        camara.actualizar(dt, s, piso.nivel, aspecto)
        revisar()
        val c = camara
        // En relación con el jugador: así no cuenta lo que avanza.
        val x = c.x - piso.x; val y = c.y - piso.y; val z = c.z - piso.z
        if (hay > 0) {
            val dx = x - ax; val dy = y - ay; val dz = z - az; val d = sqrt(dx * dx + dy * dy + dz * dz)
            tiron = max(tiron, d)
            if (hay > 1 && d > 0.004f && sqrt(vx * vx + vy * vy + vz * vz) > 0.004f && dx * vx + dy * vy + dz * vz < 0f) tiembla++
            vx = dx; vy = dy; vz = dz
        }
        ax = x; ay = y; az = z; hay++
    }

    private fun revisar() {
        val c = camara; val n = c.nivel
        fun aqui() = "con la lente en (${c.x}, ${c.y}, ${c.z}) del piso $n, el jugador en (${piso.x}, ${piso.y}, ${piso.z}) del ${piso.nivel}, yaw ${c.yaw}, pitch ${c.pitch}"
        assertTrue(!t.muro(n, c.x, c.z), "dentro de un muro ${aqui()}")
        assertTrue(c.y < t.techo(n, c.x, c.z) - 0.14f, "arriba del techo ${t.techo(n, c.x, c.z)} ${aqui()}")
        assertTrue(c.y > t.suelo(n, c.x, c.z) + 0.15f, "bajo el piso ${aqui()}")
        // Del cuerpo a la lente, por el hombro, sin cruzar nada: si cruzara un muro estaría del otro lado.
        val dx = cos(c.yaw); val dz = sin(c.yaw); val h = (c.x - piso.x) * dx + (c.z - piso.z) * dz
        val px = piso.x + dx * h; val pz = piso.z + dz * h
        exacto.nivel = piso.nivel
        assertTrue(libreDeMuros(piso.nivel, piso.x, piso.z, px, pz), "el hombro cruza un muro ${aqui()}")
        assertTrue(libreDeMuros(Nivel3d.cruzar(t, piso.nivel, piso.x, piso.z, px, pz), px, pz, c.x, c.z), "la lente cruza un muro ${aqui()}")
        // La ventanita por la que ve no corta ningún muro ni el techo.
        val cerca = CamaraSala3d.PLANO_CERCANO; val v = tan(c.fov / 2f) * cerca; val a = v * aspecto
        for (i in -1..1 step 2) for (j in -1..1 step 2) {
            val f = cos(c.pitch) * cerca - j * v * sin(c.pitch); val u = sin(c.pitch) * cerca + j * v * cos(c.pitch)
            val qx = c.x + sin(c.yaw) * f + cos(c.yaw) * i * a; val qz = c.z - cos(c.yaw) * f + sin(c.yaw) * i * a; val qn = Nivel3d.cruzar(t, n, c.x, c.z, qx, qz)
            assertTrue(!t.muro(qn, qx, qz), "se ve el otro lado de un muro ${aqui()}")
            assertTrue(c.y + u < t.techo(qn, qx, qz) && c.y + u > t.suelo(qn, qx, qz), "se ve a través del techo o del piso ${aqui()}")
            val m = t.mueble(qn, qx, qz)
            assertTrue(m == 0f || c.y + u > t.suelo(qn, qx, qz) + m, "se ve el interior de un mueble ${aqui()}")
        }
        cuadros++; menosDistancia = min(menosDistancia, distancia)
        masCerca = min(masCerca, obstaculos.holgura(n, c.x, c.z))
        if (!c.encima) {
            if (exacto.libre(piso.x, piso.y + 1.5f, piso.z, c.x, c.y, c.z) < 0.999f) tapados++
            if (!enCuadro(piso.y + 1.5f)) afuera++
        }
    }

    /** ¿Cae la cabeza del jugador dentro de la pantalla? */
    private fun enCuadro(y: Float): Boolean {
        val c = camara; val dx = piso.x - c.x; val dz = piso.z - c.z; val dy = y - c.y
        val adelante = dx * sin(c.yaw) - dz * cos(c.yaw); val der = dx * cos(c.yaw) + dz * sin(c.yaw)
        val f = adelante * cos(c.pitch) + dy * sin(c.pitch); val u = dy * cos(c.pitch) - adelante * sin(c.pitch); val k = tan(c.fov / 2f) * f
        return f > 0f && abs(u) < k && abs(der) < k * aspecto
    }

    private fun libreDeMuros(n0: Int, ax: Float, az: Float, bx: Float, bz: Float): Boolean {
        var n = n0; var qx = ax; var qz = az; val k = max(1, ceil(hypot(bx - ax, bz - az) / 0.02f).toInt())
        for (i in 1..k) { val x = ax + (bx - ax) * i / k; val z = az + (bz - az) * i / k; n = Nivel3d.cruzar(t, n, qx, qz, x, z); if (t.muro(n, x, z)) return false; qx = x; qz = z }
        return true
    }

    companion object { const val VUELTA = (2 * PI).toFloat() }
}
