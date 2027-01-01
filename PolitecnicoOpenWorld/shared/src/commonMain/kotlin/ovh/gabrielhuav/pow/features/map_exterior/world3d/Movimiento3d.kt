package ovh.gabrielhuav.pow.features.map_exterior.world3d

import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint
import ovh.gabrielhuav.pow.domain.models.map.StickDriveInput
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Reglas de movimiento del mundo 3D. Visto a la altura de los ojos, el paso del mapa plano (10 m/s caminando, 200 km/h en
 * coche) se ve absurdo: aquí las velocidades son las de una persona que trota y un coche de ciudad.
 */
object Movimiento3d {
    /** Segundos entre dos pasos: lo que tardan en repetirse el joystick y el bucle del juego. */
    const val TICK = 0.033
    /** A pie: con la palanca a medias camina, a fondo trota y con el botón de correr va a todo lo que da. */
    const val CAMINAR = 1.5
    const val TROTAR = 3.2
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

    /** ¿La palanca a pie, empujada [fuerza] (0..1), pide trotar? Con margen: el pulgar tiembla y el paso no debe ir y venir. */
    fun trota(fuerza: Float, trotaba: Boolean): Boolean = fuerza > if (trotaba) 0.55f else 0.65f

    // ── Manejo ──────────────────────────────────────────────────────────────
    /** Lo que aguantan las llantas de lado (m/s²) y lo que tarda el volante en llegar a donde se le pide (segundos). */
    private const val AGARRE = 8.0
    private const val VOLANTE = 0.12f
    /** Más rápido que esto (m/s, 10 km/h) nadie se baja: primero frena. */
    const val PARA_BAJAR = 10.0 / 3.6
    private const val CHOQUE = 5.0

    /** Metros por segundo de una velocidad en las unidades del juego. */
    fun metrosPorSegundo(gradosPorTick: Double): Double = gradosPorTick * METROS_POR_GRADO / TICK

    /** Grados que el coche puede girar en un tick a [v] m/s: mientras más rápido va, más abierta la curva. */
    fun giroMaximo(v: Double): Float = if (abs(v) < 1.0) Float.MAX_VALUE else (AGARRE / abs(v) * TICK * 180.0 / PI).toFloat()

    /** El volante (-1 izquierda, 1 derecha) un tick después de pedirle [pide]. */
    fun volante(va: Float, pide: Float): Float { val n = va + (pide - va) * suavizado(TICK.toFloat(), VOLANTE); return if (pide == 0f && abs(n) < 0.02f) 0f else n }

    /** Cuánto sacude un choque a [v] m/s; 0 = ni se siente. */
    fun sacudida(v: Double): Float = if (abs(v) < CHOQUE) 0f else (0.35 + (abs(v) - CHOQUE) / 23.0 * 0.85).coerceAtMost(1.2).toFloat()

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

/** Se da cuenta de que un coche lleva rato acelerando sin moverse. Se le pregunta en cada tick. */
class Atorado3d {
    private var x = 0f; private var z = 0f; private var segundos = 0.0

    /** [pisa] = el jugador acelera o da reversa. Verdadero una vez cada [ESPERA] segundos mientras siga sin avanzar. */
    fun revisar(nx: Float, nz: Float, pisa: Boolean): Boolean {
        if (!pisa || (nx - x) * (nx - x) + (nz - z) * (nz - z) > AVANCE * AVANCE) { x = nx; z = nz; segundos = 0.0; return false }
        segundos += Movimiento3d.TICK
        if (segundos < ESPERA) return false
        segundos = 0.0
        return true
    }

    companion object {
        private const val ESPERA = 1.0
        private const val AVANCE = 0.3f
        /** Metros que se le empuja para zafarlo. */
        const val EMPUJON = 0.6f
    }
}

/** Rumbo desde (x, z) hacia el centro de la calle más cercana; 0 si no hay ninguna. */
fun CiudadPlan.haciaLaCalle(x: Float, z: Float): Float {
    val p = calles.getOrNull(rejilla.calleEn(x, z))?.p ?: return 0f
    var mejor = Float.MAX_VALUE; var mx = x; var mz = z - 1f
    for (i in 0 until p.size / 2 - 1) {
        val ax = p[i * 2]; val az = p[i * 2 + 1]; val dx = p[i * 2 + 2] - ax; val dz = p[i * 2 + 3] - az
        val t = (((x - ax) * dx + (z - az) * dz) / (dx * dx + dz * dz).coerceAtLeast(1e-6f)).coerceIn(0f, 1f)
        val qx = ax + dx * t; val qz = az + dz * t; val d = (qx - x) * (qx - x) + (qz - z) * (qz - z)
        if (d < mejor) { mejor = d; mx = qx; mz = qz }
    }
    return atan2(mx - x, z - mz)
}
