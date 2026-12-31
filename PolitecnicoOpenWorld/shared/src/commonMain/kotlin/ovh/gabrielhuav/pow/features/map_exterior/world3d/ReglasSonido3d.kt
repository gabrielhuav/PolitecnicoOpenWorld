package ovh.gabrielhuav.pow.features.map_exterior.world3d

import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.WorldMapState
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Los sonidos propios del mundo 3D. Para agregar uno: el archivo va en `assets/AUDIO/MUNDO3D/` (OGG Vorbis mono a 22 050 Hz)
 * y aquí su renglón; el reproductor lo carga solo y `SonidosMundo3dTest` revisa que quepa. Quién lo hace sonar lo decide
 * [MezclaSonido3d].
 *
 * Android guarda cada sonido ya descomprimido y corta lo que pase de 1 MB: a 22 050 Hz son unos 23 segundos.
 */
enum class SonidoMundo3d(
    val archivo: String,
    /** Se repite hasta que la mezcla lo calla; si no, suena una vez. */
    val bucle: Boolean,
    /** Volumen de fábrica, antes de la distancia y del ajuste de efectos. */
    val volumen: Float,
    /** Lo menos que pasa entre dos veces seguidas: nunca menos de lo que dura, para que no se encime consigo mismo. */
    val descansoMs: Long = 0L,
) {
    MOTOR_RALENTI("motor_ralenti.ogg", bucle = true, volumen = 0.42f),
    MOTOR_MARCHA("motor_marcha.ogg", bucle = true, volumen = 0.46f),
    AMBIENTE_CALLE("ambiente_calle.ogg", bucle = true, volumen = 0.30f),
    DERRAPE("derrape.ogg", bucle = false, volumen = 0.55f, descansoMs = 1_100L),
    CHOQUE("choque.ogg", bucle = false, volumen = 1f, descansoMs = 850L),
    PUERTA_COCHE("puerta_coche.ogg", bucle = false, volumen = 0.85f, descansoMs = 950L);

    val ruta: String get() = CARPETA + archivo

    companion object { const val CARPETA = "AUDIO/MUNDO3D/" }
}

/** Cuentas del sonido del mundo 3D: sin estado y sin Android, para probarlas en la PC y usarlas igual en iOS. */
object ReglasSonido3d {
    /** Coches de la calle que se oyen a la vez. Más no se distinguen y cada uno cuesta un canal. */
    const val TRAFICO = 3

    // ── Motor ───────────────────────────────────────────────────────────────
    /** Vueltas por minuto con las que se grabó cada bucle: subirles el ritmo es subirles las vueltas. */
    private const val RPM_RALENTI = 780f
    private const val RPM_MARCHA = 2880f
    private const val RPM_TOPE = 4700f
    /** Entre estas vueltas se pasa de un bucle al otro. Los dos van a las mismas vueltas, así el cambio no se nota. */
    private const val RPM_CRUCE_DESDE = 1150f
    private const val RPM_CRUCE_HASTA = 1700f
    /** Lo que Android puede estirar un sonido sin que se rompa. */
    private const val RITMO_MINIMO = 0.5f
    private const val RITMO_MAXIMO = 2f

    /** Vueltas del motor a [velocidad] m/s: suben rápido al arrancar y poco a poco en carretera. */
    fun rpm(velocidad: Float): Float {
        val r = (abs(velocidad) / Movimiento3d.COCHE_MAX.toFloat()).coerceIn(0f, 1f)
        return RPM_RALENTI + (RPM_TOPE - RPM_RALENTI) * r.pow(0.8f)
    }

    fun ritmoRalenti(rpm: Float): Float = (rpm / RPM_RALENTI).coerceIn(RITMO_MINIMO, RITMO_MAXIMO)
    fun ritmoMarcha(rpm: Float): Float = (rpm / RPM_MARCHA).coerceIn(RITMO_MINIMO, RITMO_MAXIMO)

    /** 0 = solo ralentí, 1 = solo marcha. */
    fun marcha(rpm: Float): Float {
        val t = ((rpm - RPM_CRUCE_DESDE) / (RPM_CRUCE_HASTA - RPM_CRUCE_DESDE)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /** Cruce a potencia constante: a la mitad los dos van a 0.71 y no se siente un bajón. */
    fun volumenRalenti(marcha: Float): Float = cos(marcha * CUARTO)
    fun volumenMarcha(marcha: Float, velocidad: Float): Float =
        sin(marcha * CUARTO) * (0.7f + 0.3f * min(1f, abs(velocidad) / Movimiento3d.COCHE_MAX.toFloat()))

    // ── Distancia y lado ────────────────────────────────────────────────────
    /** Desde aquí un coche ya no se oye. */
    const val ALCANCE = 55f
    private const val PEGADO = 3f
    /** Más despacio que esto un coche de la calle no suena: los estacionados son coches parados. */
    const val ANDANDO = 0.8f
    /** Más cerca que esto el sonido se va al centro, para que no brinque de un oído al otro al pasar. */
    private const val CERCA_LADO = 7f
    /** Aun con el coche justo a un lado, el otro oído algo escucha. */
    private const val SEPARACION = 0.8f

    /** 1 pegado al jugador, 0 en [ALCANCE]. */
    fun volumenPorDistancia(distancia: Float): Float {
        val f = 1f - ((distancia - PEGADO) / (ALCANCE - PEGADO)).coerceIn(0f, 1f)
        return f * f
    }

    /** Lado del que se oye algo que está a ([dx], [dz]) metros, con la cámara mirando a [yaw]: -1 izquierda, 1 derecha. */
    fun lado(dx: Float, dz: Float, distancia: Float, yaw: Float): Float =
        ((dx * cos(yaw) + dz * sin(yaw)) / max(distancia, CERCA_LADO)).coerceIn(-1f, 1f)

    fun izquierda(lado: Float): Float = 1f - max(0f, lado) * SEPARACION
    fun derecha(lado: Float): Float = 1f + min(0f, lado) * SEPARACION

    // ── Choque y derrape ────────────────────────────────────────────────────
    /** Lo más que frena el pedal (m/s²), con margen por los pasos del juego que caben entre dos revisiones. */
    private const val FRENO = 17f * 1.25f
    /** Lo que hay que perder de más (m/s) para que sea un golpe. */
    private const val GOLPE = 3f
    private const val GOLPE_FUERTE = 16f

    /**
     * Fuerza (0.4..1) del choque que explica pasar de [antes] a [ahora] m/s en [dt] segundos; 0 = no hubo. Frenar a fondo no
     * cuenta. Quedar en cero exacto tampoco: así detiene el juego al coche (al cargar, o en la escolta junto a la ESCOM); un
     * golpe siempre deja algo de velocidad o de rebote.
     */
    fun choque(antes: Float, ahora: Float, dt: Float): Float {
        if (ahora == 0f) return 0f
        val perdida = abs(antes) - if (antes < 0f) -ahora else ahora
        val deMas = perdida - FRENO * dt - GOLPE
        return if (deMas <= 0f) 0f else 0.4f + 0.6f * min(1f, deMas / GOLPE_FUERTE)
    }

    private const val DERRAPE_LATERAL = 11f
    private const val DERRAPE_FRENANDO = 12f
    private const val VELOCIDAD_VUELTA = 9f
    private const val VELOCIDAD_FRENON = 12f
    /** Hay que sostenerlo este rato: un toque al volante o al freno no rechina. */
    const val DERRAPE_SOSTENIDO = 0.22f

    /** Fuerza (0.5..1) del derrape al girar a [giro] rad/s o frenar a [frenado] m/s² yendo a [velocidad] m/s; 0 = no derrapa. */
    fun derrape(velocidad: Float, giro: Float, frenado: Float): Float {
        val v = abs(velocidad); val lateral = v * abs(giro)
        val vuelta = if (v > VELOCIDAD_VUELTA) lateral - DERRAPE_LATERAL else -1f
        val frenon = if (v > VELOCIDAD_FRENON) frenado - DERRAPE_FRENANDO else -1f
        val exceso = max(vuelta, frenon)
        return if (exceso <= 0f) 0f else 0.5f + 0.5f * min(1f, exceso / 7f)
    }

    // ── Cuándo callar ───────────────────────────────────────────────────────
    /** El jugador murió, falló la misión o está pasando a otro lado: el mundo sigue dibujado detrás, pero ya no se juega en él. */
    fun callado(e: WorldMapState): Boolean = e.showMissionFailed || e.showWastedScreen || saliendo(e)

    private fun saliendo(e: WorldMapState) = e.showZombiVideo || e.showEscomDoorFade || e.showMetroFade || e.showMetrobusFade

    private const val CUARTO = 1.5707964f
}
