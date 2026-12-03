package ovh.gabrielhuav.pow.domain.models.streetfighter

import kotlin.math.floor
import kotlin.math.sin

// LLUVIA DE EXÁMENES (bonus stage): hojas que caen con gravedad desde arriba. Un golpe o proyectil que
// toca una en el aire la rompe (acierto); si llega al piso se pierde (fallo). Cada sexta hoja es dorada
// y vale doble. Modelo PURO e inmutable: todo depende del tiempo y de los golpes, nada de azar real, así
// los tests lo fijan exacto. Las posiciones son del MUNDO del escenario (px de juego).

/** Estado de una hoja: cayendo, rota por un golpe, o perdida al tocar el piso. */
enum class SfSheetState { FALLING, HIT, MISSED }

/**
 * Una hoja. [x], [y] son su CENTRO; [spin] son grados/s; [variant] 0..2 elige el dibujo de hoja normal;
 * [resolvedAtMs] es el tiempo de la partida en que se rompió o se perdió (-1 mientras cae).
 */
data class SfExamSheet(
    val id: Int,
    val x: Float,
    val y: Float,
    val vy: Float,
    val rotationDeg: Float,
    val spin: Float,
    val golden: Boolean,
    val variant: Int,
    val state: SfSheetState,
    val resolvedAtMs: Long = -1L,
)

/** Números de la lluvia. Todo son constantes ajustables jugando. */
object SfExamRainRules {
    const val SHEET_W = 36f
    const val SHEET_H = 46f

    /** Cuándo cae la primera hoja (ms de partida). */
    const val FIRST_SPAWN_MS = 500L

    /** Altura (centro) en que aparece cada hoja: justo sobre la parte visible. */
    const val SPAWN_Y = 0f
    const val INITIAL_VY = 25f

    /** Cuánto se queda en pantalla una hoja ya rota o perdida antes de retirarse. */
    const val KEEP_RESOLVED_MS = 900L

    /** Cada [GOLDEN_EVERY]-ésima hoja es dorada. */
    const val GOLDEN_EVERY = 6

    /** Las hojas aparecen a ±este valor del centro del escenario. */
    const val RAIN_HALF_WIDTH = 110f

    private const val CENTER_X = SfConstants.STAGE_PADDING + SfConstants.STAGE_WIDTH / 2f

    /** Tiempo entre hojas. Más corto = más difícil. */
    fun spawnIntervalMs(base: SfCpuDifficulty): Long = when (base) {
        SfCpuDifficulty.BASICA -> 1_100L
        SfCpuDifficulty.NORMAL -> 900L
        else -> 750L
    }

    /** Aceleración de caída (px/s²). Más alta = más difícil. */
    fun gravity(base: SfCpuDifficulty): Float = when (base) {
        SfCpuDifficulty.BASICA -> 120f
        SfCpuDifficulty.NORMAL -> 140f
        else -> 170f
    }

    /** Posición horizontal de la hoja número [index]: determinista, dentro de la franja de la lluvia. */
    fun spawnX(index: Int): Float {
        val v = sin(index * 12.9898 + 4.1414 * 78.233) * 43758.547
        val unit = (v - floor(v)).toFloat()
        return CENTER_X - RAIN_HALF_WIDTH + unit * 2f * RAIN_HALF_WIDTH
    }

    /** Giro de la hoja número [index] (grados/s, entre -45 y 45). */
    fun spin(index: Int): Float = ((index * 37) % 91 - 45).toFloat()

    fun isGolden(index: Int): Boolean = (index + 1) % GOLDEN_EVERY == 0

    fun points(golden: Boolean): Int = if (golden) 2 else 1

    /** Altura (centro) a la que una hoja toca el piso. */
    fun landingY(): Float = SfConstants.STAGE_FLOOR - SHEET_H / 2f

    /** Caja de golpe de una hoja, en coordenadas de mundo. */
    fun sheetBox(sheet: SfExamSheet): SfBox =
        SfBox(sheet.x - SHEET_W / 2f, sheet.y - SHEET_H / 2f, SHEET_W, SHEET_H)
}

/**
 * Estado de la lluvia: hojas visibles y contadores. [hits]/[misses] cuentan hojas y [hitPoints]/[missPoints]
 * cuentan puntos (la dorada vale 2).
 */
data class SfExamRain(
    val sheets: List<SfExamSheet> = emptyList(),
    val spawned: Int = 0,
    val hits: Int = 0,
    val misses: Int = 0,
    val hitPoints: Int = 0,
    val missPoints: Int = 0,
) {
    /** Puntaje 0..1: fracción de puntos acertados (0 si todavía no se resolvió ninguna hoja). */
    val score: Float
        get() = if (hitPoints + missPoints == 0) 0f else hitPoints.toFloat() / (hitPoints + missPoints).toFloat()

    /**
     * Avanza la lluvia a [elapsedMs] (tiempo de partida) tras [dtMs]: hace aparecer las hojas que ya
     * tocan, integra la caída de las que caen (las que llegan al piso se pierden) y retira las ya
     * resueltas hace más de [SfExamRainRules.KEEP_RESOLVED_MS].
     */
    fun advance(elapsedMs: Long, dtMs: Long, base: SfCpuDifficulty): SfExamRain {
        val interval = SfExamRainRules.spawnIntervalMs(base)
        var spawnedNow = spawned
        val current = sheets.toMutableList()
        while (SfExamRainRules.FIRST_SPAWN_MS + spawnedNow * interval <= elapsedMs) {
            current += SfExamSheet(
                id = spawnedNow,
                x = SfExamRainRules.spawnX(spawnedNow),
                y = SfExamRainRules.SPAWN_Y,
                vy = SfExamRainRules.INITIAL_VY,
                rotationDeg = 0f,
                spin = SfExamRainRules.spin(spawnedNow),
                golden = SfExamRainRules.isGolden(spawnedNow),
                variant = spawnedNow % 3,
                state = SfSheetState.FALLING,
            )
            spawnedNow++
        }
        val seconds = dtMs / 1000f
        val gravity = SfExamRainRules.gravity(base)
        var missesNow = misses
        var missPointsNow = missPoints
        val out = ArrayList<SfExamSheet>(current.size)
        for (sheet in current) {
            if (sheet.state == SfSheetState.FALLING) {
                val vy = sheet.vy + gravity * seconds
                val y = sheet.y + vy * seconds
                val rotation = sheet.rotationDeg + sheet.spin * seconds
                if (y >= SfExamRainRules.landingY()) {
                    missesNow++
                    missPointsNow += SfExamRainRules.points(sheet.golden)
                    out += sheet.copy(
                        y = SfExamRainRules.landingY(), vy = 0f, rotationDeg = rotation,
                        state = SfSheetState.MISSED, resolvedAtMs = elapsedMs,
                    )
                } else {
                    out += sheet.copy(y = y, vy = vy, rotationDeg = rotation)
                }
            } else if (elapsedMs - sheet.resolvedAtMs <= SfExamRainRules.KEEP_RESOLVED_MS) {
                out += sheet
            }
        }
        return copy(
            sheets = out, spawned = spawnedNow, misses = missesNow, missPoints = missPointsNow,
        )
    }

    /** ¿La caja [box] (de un golpe o un proyectil, en mundo) toca alguna hoja que aún cae? */
    fun touches(box: SfBox): Boolean =
        sheets.any { it.state == SfSheetState.FALLING && SfExamRainRules.sheetBox(it).overlaps(box) }

    /**
     * Rompe todas las hojas en el aire que toca [box]; cada una suma un acierto y sus puntos. Devuelve esta
     * misma instancia si no tocó ninguna (una hoja ya rota no cuenta dos veces).
     */
    fun hit(box: SfBox, elapsedMs: Long): SfExamRain {
        var broken = 0
        var points = 0
        val out = sheets.map { sheet ->
            if (sheet.state == SfSheetState.FALLING && SfExamRainRules.sheetBox(sheet).overlaps(box)) {
                broken++
                points += SfExamRainRules.points(sheet.golden)
                sheet.copy(state = SfSheetState.HIT, resolvedAtMs = elapsedMs)
            } else {
                sheet
            }
        }
        return if (broken == 0) this else copy(sheets = out, hits = hits + broken, hitPoints = hitPoints + points)
    }
}
