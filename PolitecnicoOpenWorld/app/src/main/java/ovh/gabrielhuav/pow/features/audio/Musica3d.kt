package ovh.gabrielhuav.pow.features.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import ovh.gabrielhuav.pow.features.map_exterior.world3d.MusicaMundo3d
import kotlin.math.abs

/**
 * La música del mundo 3D: una pieza a la vez, que el sistema lee del disco poco a poco. Cede ante la del menú, la campaña y Prankedy
 * ([ocupado]). Salvo [cortar], todo corre en el hilo de [BancoSonidos3d].
 */
internal class Musica3d(contexto: Context, private val volumen: () -> Float, private val ocupado: () -> Boolean) {
    private val app = contexto.applicationContext
    private var aparato: MediaPlayer? = null
    private var pieza: MusicaMundo3d? = null
    /** Terminó y no se repite, o no se pudo abrir: no vuelve a empezar hasta que se pida otra. */
    private var acabada = false
    private var nivel = 0f
    private var puesto = -1f

    /** Unas diez veces por segundo: qué debería sonar y con qué fuerza. Al cambiar de pieza, la de antes se apaga primero. */
    fun pedir(que: MusicaMundo3d?, fuerza: Float) {
        val quiere = if (ocupado() || volumen() <= 0f) null else que
        if (pieza != quiere) {
            if (aparato != null && nivel > CALLADO) { nivel -= minOf(PASO_APAGAR, nivel); poner(); return }
            soltar()
            pieza = quiere
            if (quiere != null) abrir(quiere)
        }
        if (aparato == null || acabada) return
        nivel += (fuerza - nivel).coerceIn(-PASO_APAGAR, PASO_SUBIR)
        poner()
    }

    /** ¿[m] ya se tocó completa? */
    fun termino(m: MusicaMundo3d): Boolean = acabada && pieza == m

    private fun abrir(m: MusicaMundo3d) {
        val nuevo = MediaPlayer()
        try {
            nuevo.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            app.assets.openFd(m.ruta).use { nuevo.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            nuevo.isLooping = m.bucle
            nuevo.setOnCompletionListener { acabada = true }
            nuevo.setVolume(0f, 0f)
            nuevo.prepare(); nuevo.start()
            aparato = nuevo
        } catch (e: Exception) {
            Log.e("Mundo3d", "No se pudo abrir ${m.ruta}", e)
            nuevo.release()
            acabada = true
        }
    }

    private fun poner() {
        val m = pieza ?: return
        val v = nivel * m.volumen * volumen()
        if (abs(v - puesto) < 0.002f) return
        puesto = v
        aparato?.setVolume(v, v)
    }

    fun soltar() {
        aparato?.release(); aparato = null
        pieza = null; acabada = false; nivel = 0f; puesto = -1f
    }

    private companion object {
        const val CALLADO = 0.02f
        const val PASO_SUBIR = 0.06f
        const val PASO_APAGAR = 0.12f
    }
}
