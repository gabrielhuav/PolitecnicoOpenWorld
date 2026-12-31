package ovh.gabrielhuav.pow.features.map_exterior.world3d

import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint
import ovh.gabrielhuav.pow.domain.models.map.StickDriveInput
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Reglas de movimiento del mundo 3D. Visto a la altura de los ojos, el paso del mapa plano (10 m/s caminando, 200 km/h en
 * coche) se ve absurdo: aquí las velocidades son las de una persona que trota y un coche de ciudad.
 */
object Movimiento3d {
    /** Segundos entre dos pasos: lo que tardan en repetirse el joystick y el bucle del juego. */
    const val TICK = 0.033
    const val CAMINAR = 2.7
    const val CORRER = 6.6
    /** Velocidad tope del coche en m/s (~100 km/h). */
    const val COCHE_MAX = 28.0
    private const val COCHE_ACELERA = 6.5
    private const val COCHE_FRENA = 17.0

    /** Las mismas cantidades en las unidades del juego: grados de latitud por tick. */
    const val COCHE_MAX_GRADOS = COCHE_MAX * TICK / METROS_POR_GRADO
    const val COCHE_ACELERA_GRADOS = COCHE_ACELERA * TICK * TICK / METROS_POR_GRADO
    const val COCHE_FRENA_GRADOS = COCHE_FRENA * TICK * TICK / METROS_POR_GRADO

    /** Policías, multitudes y zombis guardan con el jugador la misma proporción que en el mapa plano (donde corre a 20 m/s). */
    const val ESCALA_A_PIE = CORRER * TICK / METROS_POR_GRADO / 0.000006
    /** Las patrullas del mapa plano van a 62 m/s; aquí a ~25: alcanzan a quien va despacio, no a quien maneja bien. */
    const val ESCALA_PATRULLA = 0.41

    /** Direcciones que se prueban al chocar, para resbalar por la pared en vez de quedarse pegado. */
    val DESVIOS = doubleArrayOf(0.0, 0.3, -0.3, 0.6, -0.6, 0.9, -0.9, 1.2, -1.2, 1.45, -1.45)

    /** Destino de un paso a pie de [metros] hacia [angulo] (0 = este, PI/2 = norte). */
    fun destino(desde: GeoPoint, angulo: Double, metros: Double): GeoPoint = GeoPoint(
        desde.latitude + sin(angulo) * metros / METROS_POR_GRADO,
        desde.longitude + cos(angulo) * metros / (METROS_POR_GRADO * cos(desde.latitude * PI / 180.0)),
    )

    /** Primer paso posible hacia [angulo], resbalando si hay pared; `null` si no cabe por ningún lado. */
    inline fun paso(desde: GeoPoint, angulo: Double, metros: Double, choca: (GeoPoint) -> Boolean): GeoPoint? {
        for (d in DESVIOS) {
            val t = destino(desde, angulo + d, metros * cos(d))
            if (!choca(t)) return t
        }
        return null
    }

    fun kmh(gradosPorTick: Double): Int = (abs(gradosPorTick) * METROS_POR_GRADO / TICK * 3.6 + 0.5).toInt()

    private const val ZONA_MUERTA = 0.16f
    private const val PEDAL = 0.42f

    /**
     * Palanca de conducción vista desde atrás del coche: a los lados gira, arriba acelera y abajo frena o da reversa.
     * `null` si está suelta (mandan los botones).
     */
    fun palanca(x: Float, y: Float): StickDriveInput? {
        if (abs(x) < ZONA_MUERTA && abs(y) < PEDAL) return null
        return StickDriveInput(
            gas = y < -PEDAL, brake = y > PEDAL,
            steerLeft = x < -ZONA_MUERTA, steerRight = x > ZONA_MUERTA,
            steerAmount = ((abs(x) - ZONA_MUERTA) / (0.92f - ZONA_MUERTA)).coerceIn(0.08f, 1f),
        )
    }
}
