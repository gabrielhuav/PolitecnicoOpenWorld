package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.concurrent.Volatile
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan

/** Las tres cámaras del mundo 3D. Se guarda por nombre: los valores nuevos van AL FINAL. */
enum class Vista3d {
    /** Detrás del personaje o del coche. */
    TERCERA,
    /** A la altura de los ojos. */
    PRIMERA,
    /** Desde arriba e inclinada, como GTA Chinatown Wars. */
    CHINATOWN;

    fun siguiente(): Vista3d = entries[(ordinal + 1) % entries.size]
}

/** Lo que la cámara sigue en este cuadro. Se reutiliza para no crear basura. */
class Seguido3d {
    var x = 0f; var y = 0f; var z = 0f
    /** Hacia dónde mira el personaje o el coche. */
    var rumbo = 0f
    var velocidad = 0f
    var conduciendo = false
    /** Altura de los ojos y posición del asiento (adelante, derecha) cuando va en coche. */
    var ojos = 1.62f
    var asientoAdelante = 0f; var asientoDerecha = 0f
    var alto = 1.75f
}

/**
 * Cámara del mundo 3D. [yaw] = hacia dónde mira (0 = norte, + este) y [pitch] = arriba/abajo; los controles de movimiento
 * leen [yaw] desde otro hilo para que "adelante" sea siempre hacia donde se ve.
 */
class Camara3d {
    @Volatile var vista: Vista3d = Vista3d.TERCERA
    @Volatile var yaw: Float = 0f
        private set
    var pitch = PITCH_TERCERA
        private set
    var x = 0f; var y = 0f; var z = 0f
        private set
    /** Campo de visión vertical (radianes), ya corregido para pantallas en vertical. */
    var fov = 0.9f
        private set
    private var pitchLibre = 0f
    private var distancia = 4f

    /** Una pared empujó la cámara contra el cuerpo: dibujarlo solo taparía la pantalla. */
    val encima: Boolean get() = vista == Vista3d.TERCERA && distancia < ENCIMA
    private var desdeToque = 10f
    private var iniciada = false
    @Volatile private var golpe = 0f
    private var reloj = 0f

    /** Sacude la imagen (choque, golpe): [fuerza] 1 = choque fuerte. */
    fun sacudir(fuerza: Float) { golpe = max(golpe, fuerza.coerceIn(0f, 1.5f)) }

    /** ¿Queda (x, z) dentro de lo que se ve, a menos de [hasta] metros? Aproximado y con margen: sirve para no aparecer gente a la vista. */
    fun veria(px: Float, pz: Float, hasta: Float): Boolean {
        val dx = px - x; val dz = pz - z
        val d2 = dx * dx + dz * dz
        if (d2 > hasta * hasta) return false
        if (d2 < 100f) return true
        val adelante = dx * sin(yaw) - dz * cos(yaw)
        return adelante > 0f && adelante * adelante > d2 * 0.25f
    }

    /** Cambia de cámara conservando hacia dónde se mira. */
    fun cambiarVista(v: Vista3d) { vista = v; pitchLibre = 0f; iniciada = false }

    fun mirarA(rumbo: Float) { yaw = normalizarAngulo(rumbo); pitchLibre = 0f; desdeToque = 10f }

    /** Arrastre del dedo, en radianes. */
    fun girar(dYaw: Float, dPitch: Float) {
        yaw = normalizarAngulo(yaw + dYaw)
        val tope = if (vista == Vista3d.PRIMERA) 1.25f else if (vista == Vista3d.TERCERA) 0.75f else 0.28f
        pitchLibre = (pitchLibre + dPitch).coerceIn(-tope, tope)
        desdeToque = 0f
    }

    fun actualizar(dt: Float, o: Seguido3d, aspecto: Float, libre: (Float, Float, Float, Float, Float, Float) -> Float) {
        desdeToque += dt
        seguirRumbo(dt, o)
        when (vista) {
            Vista3d.TERCERA -> tercera(dt, o, libre)
            Vista3d.PRIMERA -> primera(dt, o)
            Vista3d.CHINATOWN -> chinatown(dt, o)
        }
        // En vertical el campo horizontal quedaría muy angosto: se abre hasta un mínimo.
        val h = tan(FOV_HORIZONTAL_MINIMO / 2f) / max(0.2f, aspecto)
        fov = max(fov, 2f * atan(h)).coerceAtMost(1.9f)
        iniciada = true
        reloj += dt
        if (golpe > 0.01f) {
            val a = golpe * if (vista == Vista3d.CHINATOWN) 0.5f else 0.16f
            x += sin(reloj * 71f) * a; y += sin(reloj * 59f + 1f) * a * 0.6f; z += sin(reloj * 83f + 2f) * a
            golpe *= 1f - suavizado(dt, 0.13f)
        }
    }

    /** Si nadie toca la cámara, vuelve sola detrás de quien se mueve (rápido en coche, suave a pie). */
    private fun seguirRumbo(dt: Float, o: Seguido3d) {
        val dif = normalizarAngulo(o.rumbo - yaw)
        val tau = when {
            o.conduciendo && vista == Vista3d.PRIMERA -> if (desdeToque > 1.2f) 0.10f else return
            o.conduciendo -> if (desdeToque > 1.4f && abs(o.velocidad) > 0.8f) (if (vista == Vista3d.CHINATOWN) 0.75f else 0.32f) else return
            vista == Vista3d.CHINATOWN -> return
            // A pie: solo corrige desvíos chicos; si siguiera a quien camina de lado, daría vueltas en círculo.
            vista == Vista3d.TERCERA && desdeToque > 1.6f && o.velocidad > 0.6f && abs(dif) < 0.9f -> 1.5f
            else -> return
        }
        val objetivo = if (o.conduciendo && o.velocidad < -0.8f && vista != Vista3d.PRIMERA) return else dif
        yaw = normalizarAngulo(yaw + objetivo * suavizado(dt, tau))
        if (desdeToque > 2.5f) pitchLibre *= 1f - suavizado(dt, 1.2f)
    }

    private fun acercar(actual: Float, meta: Float, dt: Float, tau: Float) = if (iniciada) actual + (meta - actual) * suavizado(dt, tau) else meta

    private fun tercera(dt: Float, o: Seguido3d, libre: (Float, Float, Float, Float, Float, Float) -> Float) {
        pitch = acercar(pitch, (if (o.conduciendo) -0.17f else PITCH_TERCERA) + pitchLibre, dt, 0.06f)
        val rapidez = min(1f, abs(o.velocidad) / 26f)
        val quiere = if (o.conduciendo) 6.4f + o.alto * 0.8f + rapidez * 1.8f else 3.7f + min(1f, o.velocidad / 7f) * 0.7f
        fov = acercar(fov, if (o.conduciendo) 0.90f + rapidez * 0.16f else 0.90f, dt, 0.35f)
        val sy = sin(yaw); val cy = cos(yaw); val sp = sin(pitch); val cp = cos(pitch)
        val py = o.y + if (o.conduciendo) max(1.35f, o.alto * 0.85f) else 1.52f
        // Con una pared pegada al hombro la cámara se recorre hacia el cuerpo: si no, miraría desde dentro del muro.
        val hombro = if (o.conduciendo) 0f else HOMBRO * max(0f, libre(o.x, py, o.z, o.x + cy * HOMBRO * 1.8f, py, o.z + sy * HOMBRO * 1.8f) * 1.8f - 0.8f).coerceAtMost(1f)
        val px = o.x + cy * hombro; val pz = o.z + sy * hombro
        // La cámara se acerca de golpe si una pared estorba y se aleja despacio al quedar libre.
        val fx = px - sy * cp * quiere; val fy = py - sp * quiere; val fz = pz + cy * cp * quiere
        val f = libre(px, py, pz, fx, fy, fz)
        val tope = max(min(0.55f, quiere * f * 0.8f), quiere * f - 0.25f)
        distancia = if (tope < distancia) tope else acercar(distancia, tope, dt, 0.28f)
        x = px - sy * cp * distancia
        z = pz + cy * cp * distancia
        y = max(o.y + 0.28f, py - sp * distancia)
    }

    private fun primera(dt: Float, o: Seguido3d) {
        pitch = acercar(pitch, pitchLibre, dt, 0.03f)
        fov = acercar(fov, if (o.conduciendo) 1.12f else 1.05f, dt, 0.25f)
        val sr = sin(o.rumbo); val cr = cos(o.rumbo)
        x = o.x + sr * o.asientoAdelante + cr * o.asientoDerecha
        z = o.z - cr * o.asientoAdelante + sr * o.asientoDerecha
        y = o.y + o.ojos
    }

    private fun chinatown(dt: Float, o: Seguido3d) {
        pitch = acercar(pitch, PITCH_CHINATOWN + pitchLibre, dt, 0.12f)
        val rapidez = min(1f, abs(o.velocidad) / 24f)
        distancia = acercar(distancia, if (o.conduciendo) 25f + rapidez * 9f else 19f, dt, 0.5f)
        fov = acercar(fov, 0.72f, dt, 0.3f)
        val sy = sin(yaw); val cy = cos(yaw); val sp = sin(pitch); val cp = cos(pitch)
        // Mira un poco por delante para ver lo que viene.
        val adelanta = if (o.conduciendo) rapidez * 5f else 0.6f
        x = o.x + sin(o.rumbo) * adelanta - sy * cp * distancia
        z = o.z - cos(o.rumbo) * adelanta + cy * cp * distancia
        y = o.y + 0.8f - sp * distancia
    }

    companion object {
        const val PITCH_TERCERA = -0.13f
        private const val HOMBRO = 0.32f
        private const val ENCIMA = 1f
        const val PITCH_CHINATOWN = -0.96f
        private const val FOV_HORIZONTAL_MINIMO = (56 * PI / 180).toFloat()
    }
}
