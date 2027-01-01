package ovh.gabrielhuav.pow.features.map_exterior.world3d

import ovh.gabrielhuav.pow.domain.models.survival.Weather
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Colores del cielo, la niebla y la luz según la hora, y de dónde viene esa luz. Son dos: la del astro ([sol], cálida de día; de noche
 * es la luna) y la del cielo ([cielo] arriba, [rebote] abajo), azulada, que es la que queda en la sombra.
 */
class Ambiente3d {
    /** Hora mostrada (0..24), que persigue despacio a la del juego para que no brinque cada hora. */
    var hora = -1f
        private set
    val cenit = FloatArray(3)
    val horizonte = FloatArray(3)
    /** Lo que suma el astro a una cara que lo mira de frente. Ya viene apagado cuando se mete o lo tapan las nubes. */
    val sol = FloatArray(3)
    /** Luz de sombra para lo que mira al cielo y, más cálida, para lo que mira al piso. */
    val cielo = FloatArray(3)
    val rebote = FloatArray(3)
    /** Luz media de algo a la intemperie: lo que usan la cabina, la franja de cerros y lo que no tiene normal. */
    val luz = FloatArray(3)
    /** Hacia el astro que alumbra (x este, y arriba, z sur), ya sin bajar de [ELEVACION_MINIMA]: las sombras no pueden ser infinitas. */
    val dir = floatArrayOf(0f, 1f, 0f)
    /** Dónde se dibujan el sol y la luna en el cielo. */
    val discoSol = FloatArray(3); val discoLuna = FloatArray(3)
    /** 0 = no hay sombras (nublado, o entre que se mete el sol y sale la luna), 1 = marcadas. */
    var fuerza = 0f
        private set
    /** 0 = día, 1 = noche cerrada: enciende faroles, ventanas y calaveras. */
    var noche = 0f
        private set
    /** Tinte de la franja del horizonte (cerros y ciudad lejana). */
    val lejos = FloatArray(3)

    /** Cuánto tapan el sol las nubes: 0 despejado, 1 lluvia. Apaga los colores y esconde sol, luna y estrellas. */
    var cubierto = 0f
        private set

    /** Neblina: 0 = aire limpio, 1 = no se ve más allá de [VE_EN_NIEBLA] metros. La lluvia trae un poco. */
    var bruma = 0f
        private set

    /** Metros a los que empieza la niebla y en cuántos más se cierra, para un mundo que se dibuja hasta [lejos]. */
    fun nieblaDesde(lejos: Float): Float = lejos * 0.10f * (1f - 0.8f * bruma)
    fun nieblaAncho(lejos: Float): Float = lejos * 0.82f + (min(lejos * 0.82f, VE_EN_NIEBLA) - lejos * 0.82f) * bruma

    fun actualizar(horaJuego: Float, dt: Float, clima: Weather = Weather.CLEAR) {
        val aire = when (clima) { Weather.FOG -> 1f; Weather.RAIN -> 0.4f; Weather.CLEAR -> 0f }
        bruma = if (hora < 0f) aire else bruma + (aire - bruma) * suavizado(dt, 3f)
        if (abs(aire - bruma) < 0.004f) bruma = aire
        val tapa = when (clima) { Weather.RAIN -> 1f; Weather.FOG -> 0.5f; Weather.CLEAR -> 0f }
        cubierto = if (hora < 0f) tapa else cubierto + (tapa - cubierto) * suavizado(dt, 3f)
        if (abs(tapa - cubierto) < 0.004f) cubierto = tapa
        if (hora < 0f) hora = horaJuego
        var d = horaJuego - hora
        if (d > 12f) d -= 24f
        if (d < -12f) d += 24f
        // Un salto grande (dormir, cargar partida) se aplica de una vez.
        hora = if (abs(d) > 3f) horaJuego else (hora + d * suavizado(dt, 14f) + 24f) % 24f
        astro()
        var i = 0
        while (i < CLAVES.size - 1 && CLAVES[i + 1][0] <= hora) i++
        val a = CLAVES[i]; val b = CLAVES[(i + 1) % CLAVES.size]
        val fin = if (b[0] <= a[0]) b[0] + 24f else b[0]
        val f = ((hora - a[0]) / max(0.01f, fin - a[0])).coerceIn(0f, 1f)
        for (k in 0..2) {
            cenit[k] = a[1 + k] + (b[1 + k] - a[1 + k]) * f
            horizonte[k] = a[4 + k] + (b[4 + k] - a[4 + k]) * f
            sol[k] = (a[7 + k] + (b[7 + k] - a[7 + k]) * f) * fuerza
            // Sin sol, la luz se reparte: el cielo gris alumbra parejo, y la neblina todavía más.
            cielo[k] = (a[10 + k] + (b[10 + k] - a[10 + k]) * f) * (1f + 0.30f * cubierto + 0.25f * bruma)
        }
        noche = a[13] + (b[13] - a[13]) * f
        if (cubierto > 0f) { apagar(cenit); apagar(horizonte); apagar(cielo) }
        for (k in 0..2) {
            rebote[k] = cielo[k] * REBOTE[k] + sol[k] * dir[1] * DEVUELVE
            luz[k] = cielo[k] * 0.97f + sol[k] * 0.62f
            lejos[k] = horizonte[k] * 0.60f + luz[k] * 0.32f
        }
    }

    /** Recorrido del sol de invierno de la Ciudad de México: sale al oriente, pasa por el sur sin subir mucho y se mete al poniente. */
    private fun astro() {
        val s = recorrido(hora, SALE_SOL, SE_METE_SOL, 0.62f, discoSol); val l = recorrido(hora, SALE_LUNA, SE_METE_LUNA, 0.50f, discoLuna)
        val d = if (s >= 0f) discoSol else discoLuna; val alto = if (s >= 0f) s else l
        val t = (alto / 0.10f).coerceIn(0f, 1f)
        fuerza = t * t * (3f - 2f * t) * (1f - cubierto) * (1f - cubierto)
        val plano = sqrt(d[0] * d[0] + d[2] * d[2]); val y = max(d[1], plano * ELEVACION_MINIMA); val n = sqrt(plano * plano + y * y)
        dir[0] = d[0] / n; dir[1] = y / n; dir[2] = d[2] / n
    }

    /** Pone en [d] hacia dónde está un astro que sale y se mete a esas horas. Devuelve su altura, negativa si está bajo el horizonte. */
    private fun recorrido(h: Float, sale: Float, mete: Float, sur: Float, d: FloatArray): Float {
        val largo = (mete - sale + 24f) % 24f; val a = (h - sale + 24f) % 24f
        // Fuera de sus horas se queda justo abajo de por donde va a salir.
        val t = if (a <= largo) a / largo else -0.01f
        val x = cos(t * PI.toFloat()); val y = sin(t * PI.toFloat()); val n = sqrt(x * x + y * y + sur * sur)
        d[0] = x / n; d[1] = y / n; d[2] = sur / n
        return y
    }

    /** Hacia un gris azulado y más oscuro, según [cubierto]: bajo la tormenta los edificios no pueden seguir asoleados. */
    private fun apagar(c: FloatArray) {
        val k = 0.8f * cubierto; val m = (c[0] + c[1] + c[2]) / 3f * 0.88f
        c[0] += (m * 0.93f - c[0]) * k; c[1] += (m - c[1]) * k; c[2] += (m * 1.08f - c[2]) * k
    }

    companion object {
        /** Tangente de lo más bajo que llega a alumbrar un astro: la sombra mide como mucho 1,75 veces el alto de lo que la echa. */
        const val ELEVACION_MINIMA = 1f / 1.75f
        const val VE_EN_NIEBLA = 78f
        private const val SALE_SOL = 6f
        private const val SE_METE_SOL = 19.5f
        private const val SALE_LUNA = 19.8f
        private const val SE_METE_LUNA = 5.8f
        /** El piso devuelve la luz del cielo más cálida y más poca, y algo de la del sol: los muros en sombra no quedan grises. */
        private val REBOTE = floatArrayOf(0.98f, 0.90f, 0.82f)
        private const val DEVUELVE = 0.28f

        /** hora · cenit rgb · horizonte rgb · sol (o luna) rgb · sombra rgb · noche */
        private val CLAVES = arrayOf(
            floatArrayOf(0f, 0.043f, 0.070f, 0.150f, 0.150f, 0.160f, 0.245f, 0.095f, 0.125f, 0.185f, 0.205f, 0.260f, 0.380f, 1f),
            floatArrayOf(5f, 0.070f, 0.100f, 0.210f, 0.260f, 0.230f, 0.330f, 0.095f, 0.125f, 0.185f, 0.225f, 0.275f, 0.390f, 1f),
            floatArrayOf(6.3f, 0.340f, 0.430f, 0.640f, 0.920f, 0.700f, 0.590f, 0.600f, 0.430f, 0.300f, 0.410f, 0.415f, 0.490f, 0.45f),
            floatArrayOf(7.6f, 0.320f, 0.500f, 0.740f, 0.870f, 0.800f, 0.730f, 0.740f, 0.610f, 0.450f, 0.540f, 0.560f, 0.620f, 0f),
            floatArrayOf(9f, 0.300f, 0.525f, 0.760f, 0.810f, 0.840f, 0.840f, 0.760f, 0.680f, 0.560f, 0.600f, 0.625f, 0.680f, 0f),
            floatArrayOf(13f, 0.330f, 0.570f, 0.810f, 0.830f, 0.855f, 0.830f, 0.760f, 0.700f, 0.590f, 0.640f, 0.660f, 0.700f, 0f),
            floatArrayOf(16.5f, 0.310f, 0.510f, 0.740f, 0.890f, 0.820f, 0.700f, 0.820f, 0.690f, 0.500f, 0.590f, 0.590f, 0.640f, 0f),
            floatArrayOf(18f, 0.320f, 0.370f, 0.620f, 0.950f, 0.690f, 0.500f, 1.000f, 0.670f, 0.390f, 0.660f, 0.590f, 0.640f, 0.2f),
            floatArrayOf(19f, 0.190f, 0.200f, 0.420f, 0.780f, 0.450f, 0.420f, 0.600f, 0.320f, 0.190f, 0.440f, 0.390f, 0.490f, 0.75f),
            floatArrayOf(20.2f, 0.071f, 0.095f, 0.220f, 0.250f, 0.215f, 0.320f, 0.100f, 0.120f, 0.180f, 0.235f, 0.265f, 0.390f, 1f),
            floatArrayOf(22f, 0.045f, 0.075f, 0.160f, 0.155f, 0.165f, 0.250f, 0.095f, 0.125f, 0.185f, 0.205f, 0.260f, 0.380f, 1f),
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
