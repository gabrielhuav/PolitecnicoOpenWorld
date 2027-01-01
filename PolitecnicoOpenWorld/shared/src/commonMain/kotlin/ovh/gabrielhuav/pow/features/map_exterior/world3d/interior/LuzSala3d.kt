package ovh.gabrielhuav.pow.features.map_exterior.world3d.interior

import ovh.gabrielhuav.pow.domain.models.survival.Weather
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Ambiente3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.suavizado
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * La luz de un edificio. Los muros ya traen pintada la de sus lámparas; aquí se decide cuánto cuenta ([lamparas], baja en un apagón) y
 * de qué color entra la de las ventanas a esta hora ([ventanas]). También cuánta lámpara le llega a una persona o a un mueble.
 */
class LuzSala3d(datos: DatosInterior) {
    /** r, g, b: multiplica el color del vértice. 1 = normal. */
    val lamparas = floatArrayOf(1f, 1f, 1f)
    /** r, g, b de `u_farol`: la reparte el alfa del vértice. */
    val ventanas = FloatArray(3)
    /** El cielo de afuera a esta hora: para el fondo que se ve por las galerías. */
    val ambiente = Ambiente3d()
    /** 1 = prendidas, 0 = apagadas; entre tanto, parpadean. */
    var prendidas = 1f
        private set

    private var apagon = false
    /** Segundos desde que se fue o volvió la luz. */
    private var desdeCambio = 100f
    private var iniciada = false

    /** Por piso: x, y, z, alcance, fuerza y 1 si es de emergencia, una tras otra. */
    private val focos: Array<FloatArray> = Array(datos.niveles.size) { n ->
        val l = datos.lamparas.filter { it.nivel == n }
        FloatArray(l.size * DATOS) { k ->
            val q = l[k / DATOS]
            when (k % DATOS) { 0 -> q.x; 1 -> q.y; 2 -> q.z; 3 -> max(0.5f, q.alcance); 4 -> q.luz; else -> if (q.tipo == "emergencia") 1f else 0f }
        }
    }

    fun actualizar(hora: Float, clima: Weather, sinLuz: Boolean, dt: Float) {
        ambiente.actualizar(hora, dt, clima)
        if (sinLuz != apagon) { apagon = sinLuz; desdeCambio = if (iniciada) 0f else 100f }
        iniciada = true
        desdeCambio += dt
        // Un apagón es de golpe; al volver, los tubos parpadean antes de agarrar.
        val meta = if (apagon) 0f else if (desdeCambio > PRENDEN) 1f else PARPADEO[min(PARPADEO.size - 1, (desdeCambio / PRENDEN * PARPADEO.size).toInt())]
        prendidas = if (desdeCambio > 50f) meta else prendidas + (meta - prendidas) * suavizado(dt, 0.035f)
        val a = ambiente; val dia = 1f - a.noche
        for (k in 0..2) {
            // De día el ojo se acostumbra a la ventana y la lámpara cuenta un poco menos.
            lamparas[k] = SIN_LUZ[k] + (1f - 0.05f * dia - SIN_LUZ[k]) * prendidas
            ventanas[k] = (a.cielo[k] * 0.50f + a.sol[k] * 0.45f) * (1f - 0.6f * a.noche)
        }
    }

    /** Cuánta lámpara llega a un punto (0..1), ya con el apagón. De las de emergencia queda algo siempre. */
    fun en(nivel: Int, x: Float, y: Float, z: Float): Float {
        val l = focos[nivel.coerceIn(0, focos.size - 1)]
        // Un edificio sin lista de lámparas está alumbrado parejo.
        if (l.isEmpty()) return PAREJO * prendidas
        var s = 0f
        for (i in l.indices step DATOS) s += llega(l, i, x, y, z) * if (l[i + 5] > 0f) 1f else prendidas
        return min(1f, s / (s + 0.45f) * 1.3f)
    }

    /**
     * Color (0..1) con el que se pinta un mueble que mira hacia (nx, ny, nz): la luz de sus lámparas, sin bajar de un tercio, y lo oscuro
     * al ras del piso. Es la que queda guardada en el vértice: no lleva apagón.
     */
    fun pintada(nivel: Int, x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, sobrePiso: Float): Float {
        val l = focos[nivel.coerceIn(0, focos.size - 1)]
        var s = if (l.isEmpty()) 0.75f + 0.25f * ny else 0f
        for (i in l.indices step DATOS) {
            val k = llega(l, i, x, y, z)
            if (k <= 0f) continue
            val dx = l[i] - x; val dy = l[i + 1] - y; val dz = l[i + 2] - z; val d = max(0.05f, sqrt(dx * dx + dy * dy + dz * dz))
            s += k * (0.35f + 0.65f * max(0f, (dx * nx + dy * ny + dz * nz) / d))
        }
        return min(1.1f, 0.42f + 0.95f * s / (s + 0.5f)) * (0.74f + 0.26f * min(1f, max(0f, sobrePiso) / 0.5f))
    }

    private fun llega(l: FloatArray, i: Int, x: Float, y: Float, z: Float): Float {
        val dx = l[i] - x; val dy = l[i + 1] - y; val dz = l[i + 2] - z; val a = l[i + 3]; val d2 = dx * dx + dy * dy + dz * dz
        if (d2 >= a * a) return 0f
        val k = 1f - d2 / (a * a)
        return k * k * l[i + 4]
    }

    private companion object {
        const val DATOS = 6
        /** Lo que le toca a una persona donde nadie puso lámparas. */
        const val PAREJO = 0.8f
        /** Lo que queda en un apagón: se alcanza a caminar, azulado. */
        val SIN_LUZ = floatArrayOf(0.13f, 0.15f, 0.21f)
        const val PRENDEN = 1.1f
        /** Solo dos destellos: más seguidos pueden hacer daño a quien tiene epilepsia. */
        val PARPADEO = floatArrayOf(0.1f, 0.1f, 0.8f, 0.3f, 0.25f, 0.9f, 0.8f, 1f)
    }
}
