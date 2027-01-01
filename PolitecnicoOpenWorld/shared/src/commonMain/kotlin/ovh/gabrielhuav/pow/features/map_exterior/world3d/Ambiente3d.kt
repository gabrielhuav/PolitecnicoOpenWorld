package ovh.gabrielhuav.pow.features.map_exterior.world3d

import ovh.gabrielhuav.pow.domain.models.survival.Weather
import kotlin.math.abs
import kotlin.math.max

/** Colores del cielo, la niebla y la luz según la hora. Atardeceres morados y noches azules, sin negro total. */
class Ambiente3d {
    /** Hora mostrada (0..24), que persigue despacio a la del juego para que no brinque cada hora. */
    var hora = -1f
        private set
    val cenit = FloatArray(3)
    val horizonte = FloatArray(3)
    /** Multiplicador de la luz horneada. */
    val luz = FloatArray(3)
    /** 0 = día, 1 = noche cerrada: enciende faroles, ventanas y calaveras. */
    var noche = 0f
        private set
    /** Tinte de la franja del horizonte (cerros y ciudad lejana). */
    val lejos = FloatArray(3)

    /** Cuánto tapan el sol las nubes: 0 despejado, 1 lluvia. Apaga los colores y esconde sol, luna y estrellas. */
    var cubierto = 0f
        private set

    fun actualizar(horaJuego: Float, dt: Float, clima: Weather = Weather.CLEAR) {
        val tapa = when (clima) { Weather.RAIN -> 1f; Weather.FOG -> 0.5f; Weather.CLEAR -> 0f }
        cubierto = if (hora < 0f) tapa else cubierto + (tapa - cubierto) * suavizado(dt, 3f)
        if (abs(tapa - cubierto) < 0.004f) cubierto = tapa
        if (hora < 0f) hora = horaJuego
        var d = horaJuego - hora
        if (d > 12f) d -= 24f
        if (d < -12f) d += 24f
        // Un salto grande (dormir, cargar partida) se aplica de una vez.
        hora = if (abs(d) > 3f) horaJuego else (hora + d * suavizado(dt, 14f) + 24f) % 24f
        var i = 0
        while (i < CLAVES.size - 1 && CLAVES[i + 1][0] <= hora) i++
        val a = CLAVES[i]; val b = CLAVES[(i + 1) % CLAVES.size]
        val fin = if (b[0] <= a[0]) b[0] + 24f else b[0]
        val f = ((hora - a[0]) / max(0.01f, fin - a[0])).coerceIn(0f, 1f)
        for (k in 0..2) {
            cenit[k] = a[1 + k] + (b[1 + k] - a[1 + k]) * f
            horizonte[k] = a[4 + k] + (b[4 + k] - a[4 + k]) * f
            luz[k] = a[7 + k] + (b[7 + k] - a[7 + k]) * f
        }
        if (cubierto > 0f) { apagar(cenit); apagar(horizonte); apagar(luz) }
        for (k in 0..2) lejos[k] = horizonte[k] * 0.55f + luz[k] * 0.36f
        noche = a[10] + (b[10] - a[10]) * f
    }

    /** Hacia un gris azulado y más oscuro, según [cubierto]: bajo la tormenta los edificios no pueden seguir asoleados. */
    private fun apagar(c: FloatArray) {
        val k = 0.8f * cubierto; val m = (c[0] + c[1] + c[2]) / 3f * 0.85f
        c[0] += (m * 0.93f - c[0]) * k; c[1] += (m - c[1]) * k; c[2] += (m * 1.08f - c[2]) * k
    }

    companion object {
        /** hora · cenit rgb · horizonte rgb · luz rgb · noche */
        private val CLAVES = arrayOf(
            floatArrayOf(0f, 0.035f, 0.045f, 0.13f, 0.16f, 0.14f, 0.28f, 0.34f, 0.36f, 0.55f, 1f),
            floatArrayOf(5f, 0.07f, 0.08f, 0.21f, 0.33f, 0.24f, 0.36f, 0.42f, 0.42f, 0.58f, 1f),
            floatArrayOf(6.3f, 0.30f, 0.34f, 0.56f, 0.93f, 0.63f, 0.50f, 0.82f, 0.70f, 0.70f, 0.45f),
            floatArrayOf(7.6f, 0.36f, 0.55f, 0.82f, 0.84f, 0.82f, 0.76f, 1.00f, 0.93f, 0.84f, 0f),
            floatArrayOf(12f, 0.30f, 0.55f, 0.86f, 0.76f, 0.84f, 0.88f, 1.10f, 1.07f, 1.00f, 0f),
            floatArrayOf(16.5f, 0.33f, 0.53f, 0.82f, 0.86f, 0.82f, 0.74f, 1.10f, 1.00f, 0.86f, 0f),
            floatArrayOf(18f, 0.36f, 0.33f, 0.64f, 0.97f, 0.62f, 0.42f, 1.02f, 0.78f, 0.66f, 0.25f),
            floatArrayOf(19f, 0.24f, 0.17f, 0.43f, 0.80f, 0.40f, 0.44f, 0.70f, 0.52f, 0.66f, 0.8f),
            floatArrayOf(20.2f, 0.09f, 0.08f, 0.25f, 0.34f, 0.22f, 0.40f, 0.42f, 0.38f, 0.60f, 1f),
            floatArrayOf(22f, 0.04f, 0.05f, 0.15f, 0.18f, 0.15f, 0.30f, 0.35f, 0.36f, 0.56f, 1f),
        )
    }
}

/** Niveles de calidad. BAJA es la meta de gama baja: menos pixeles, menos distancia y 30 fps fijos. */
enum class Calidad3d(
    /** Pixeles del lado corto de la imagen interna (se amplía sin suavizar: aspecto PS1). */
    val lineas: Int,
    val lejos: Float,
    val lejosDetalle: Float,
    val maxPersonas: Int,
    val maxCoches: Int,
    val fps: Int,
    /** Entre cuánto se divide el atlas (4096×2048) al leerlo: solo la gama alta gasta los 32 MB del tamaño completo. */
    val reduccion: Int,
    /** Si el teléfono da menos fotogramas que estos de forma sostenida, se baja un nivel. */
    val fpsMinimo: Int,
) {
    BAJA(240, 150f, 45f, 18, 14, 30, 4, 0),
    MEDIA(300, 220f, 75f, 30, 24, 30, 2, 24),
    ALTA(400, 320f, 110f, 48, 36, 60, 1, 34);

    fun menor(): Calidad3d = entries[(ordinal - 1).coerceAtLeast(0)]

    companion object {
        /** Con ≤3 GB de RAM o ≤4 núcleos, BAJA; hasta 6 GB, MEDIA. */
        fun paraEquipo(ramMb: Long, nucleos: Int, pocaMemoria: Boolean): Calidad3d = when {
            pocaMemoria || ramMb <= 3200 || nucleos <= 4 -> BAJA
            ramMb <= 6200 -> MEDIA
            else -> ALTA
        }
    }
}
