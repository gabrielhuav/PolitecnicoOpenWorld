package ovh.gabrielhuav.pow.features.map_exterior.world3d

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import ovh.gabrielhuav.pow.features.audio.SoundManager
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.WorldMapState
import java.io.IOException

/**
 * Hace sonar en Android lo que decide [MezclaSonido3d]. Tiene su propio [SoundPool] para no quitarle canales ni memoria a
 * los mapas 2D, que nunca lo abren.
 *
 * Tres hilos: el de dibujo calcula ([tick], ahí viven los actores), uno propio reproduce (arrancar un canal puede tardar
 * varios milisegundos y se vería como un tirón) y el principal enciende y apaga. **Todo lo que toca los canales va con el
 * candado y revisa [pantalla]:** así, después de [apagar], ninguna vuelta atrasada puede dejar un bucle sonando.
 */
internal class Sonido3d(contexto: Context) {
    private val app = contexto.applicationContext
    private val audio by lazy { SoundManager.getInstance(app) }
    private val mezcla = MezclaSonido3d()
    private val oyente = Oyente3d()

    private var bocinas: SoundPool? = null
    private var hilo: HandlerThread? = null
    @Volatile private var turno: Handler? = null
    private var cerrado = false
    /** Muestra de cada sonido y si ya cargó: tocar una a medias puede dejar un bucle que nadie sabe parar (ver [SoundManager]). */
    private val muestras = IntArray(SONIDOS.size)
    private val listas = BooleanArray(SONIDOS.size)
    /** Canal que ocupa cada voz de la mezcla y el último de cada sonido suelto; 0 = ninguno. */
    private val canales = IntArray(mezcla.voces.size)
    private val sueltos = IntArray(SONIDOS.size)

    /** Superficie que está mostrando el mundo; `null` = callado. */
    @Volatile private var pantalla: Any? = null
    /** La mezcla es del hilo de dibujo: desde fuera solo se le pide empezar de cero. */
    @Volatile private var deCero = true
    /** El hilo de audio todavía lee la mezcla anterior: esa vuelta se salta. */
    @Volatile private var ocupado = false
    private var antes = 0L

    /** Ya se puede callar el motor genérico: el de aquí está listo para sonar. */
    @Volatile var disponible = false
        private set

    /** Abre los archivos (una sola vez). Va en segundo plano, junto con el resto del mundo. */
    @Synchronized fun cargar() {
        if (cerrado || bocinas != null) return
        val nuevas = SoundPool.Builder()
            .setMaxStreams(mezcla.voces.size + SONIDOS.count { !it.bucle })
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
            ).build()
        nuevas.setOnLoadCompleteListener { _, muestra, estado -> if (estado == 0) cargada(muestra) }
        for (s in SONIDOS) {
            // Si falta uno, los demás suenan igual.
            try { app.assets.openFd(s.ruta).use { muestras[s.ordinal] = nuevas.load(it, 1) } } catch (e: IOException) { Log.e(ETIQUETA, "Falta ${s.ruta}", e) }
        }
        val h = HandlerThread("sonido3d").also { it.start() }
        bocinas = nuevas; hilo = h; turno = Handler(h.looper)
    }

    @Synchronized private fun cargada(muestra: Int) {
        val i = muestras.indexOf(muestra)
        if (i < 0) return
        listas[i] = true
        if (listas[SonidoMundo3d.MOTOR_RALENTI.ordinal] && listas[SonidoMundo3d.MOTOR_MARCHA.ordinal]) disponible = true
    }

    /** [quien] ya muestra el mundo. */
    @Synchronized fun encender(quien: Any) { deCero = true; pantalla = quien }

    /**
     * [quien] dejó de mostrarlo (interior, menú, otro mapa, app en segundo plano): silencio inmediato. Si otra superficie ya
     * tomó su lugar no hace nada, porque Android puede soltar la vieja después de crear la nueva.
     */
    @Synchronized fun apagar(quien: Any) {
        if (pantalla !== quien) return
        pantalla = null; deCero = true
        callar()
    }

    /** Unas diez veces por segundo, en el hilo de dibujo. No crea objetos ni espera a nadie. */
    fun tick(e: WorldMapState, escena: Escena3d, yaw: Float) {
        val h = turno
        if (h == null || pantalla == null || ocupado) return
        val ahora = SystemClock.uptimeMillis()
        val dt = (ahora - antes).coerceAtLeast(1L) / 1000f
        antes = ahora
        if (deCero || ReglasSonido3d.callado(e)) {
            deCero = false
            mezcla.silencio()
        } else {
            oyente.leer(e, escena, yaw)
            mezcla.actualizar(oyente, escena.actores, ahora, dt)
        }
        ocupado = true
        if (!h.post(reproducir)) ocupado = false
    }

    private val reproducir = Runnable { aplicar(); ocupado = false }

    @Synchronized private fun aplicar() {
        val b = bocinas ?: return
        if (pantalla == null) return
        val general = audio.sfxVolumeNow
        for (i in canales.indices) {
            val v = mezcla.voces[i]; val s = v.sonido.ordinal
            if (!v.suena || general <= 0f || !listas[s]) {
                if (canales[i] != 0) { b.stop(canales[i]); canales[i] = 0 }
            } else if (canales[i] == 0) {
                canales[i] = b.play(muestras[s], v.izquierda * general, v.derecha * general, 1, -1, v.ritmo)
            } else {
                b.setVolume(canales[i], v.izquierda * general, v.derecha * general)
                b.setRate(canales[i], v.ritmo)
            }
        }
        for (i in sueltos.indices) {
            val f = mezcla.sueltos[i] * SONIDOS[i].volumen * general
            if (f > 0f && listas[i]) sueltos[i] = b.play(muestras[i], f, f, 1, 0, 1f)
        }
    }

    /** Con el candado puesto. */
    private fun callar() {
        parar(canales)
        parar(sueltos)
    }

    private fun parar(cuales: IntArray) {
        for (c in cuales) if (c != 0) bocinas?.stop(c)
        cuales.fill(0)
    }

    @Synchronized fun cerrar() {
        cerrado = true; pantalla = null; disponible = false
        callar()
        turno = null
        hilo?.quitSafely(); hilo = null
        bocinas?.release(); bocinas = null
    }

    private companion object {
        const val ETIQUETA = "Mundo3d"
        val SONIDOS = SonidoMundo3d.entries
    }
}
