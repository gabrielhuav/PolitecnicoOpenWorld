package ovh.gabrielhuav.pow.features.audio

import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import ovh.gabrielhuav.pow.features.map_exterior.world3d.LargoOgg
import ovh.gabrielhuav.pow.features.map_exterior.world3d.MemoriaSonidos3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.ReglasSonido3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.SonidoMundo3d
import java.io.IOException

/**
 * Los sonidos de `AUDIO/MUNDO3D/`, para el mundo 3D y para quien quiera uno suelto (menús, interiores, acciones). Cada archivo se lee
 * la primera vez que se pide y se suelta cuando hace falta su lugar; sin mundo a la vista, a los pocos segundos no queda nada.
 *
 * **Todo corre en [turno]**, un solo hilo: no hay candados y quien pide un sonido nunca espera a que se lea. Las funciones
 * internas suponen que ya se está en él.
 */
internal class BancoSonidos3d(contexto: Context, private val volumen: () -> Float) {
    private val app = contexto.applicationContext
    val turno: Handler by lazy { Handler(HandlerThread("sonidos3d").also { it.start() }.looper) }

    private var bocinas: SoundPool? = null
    private val muestras = IntArray(SONIDOS.size)
    private val memoria = MemoriaSonidos3d(SONIDOS.size, TOPE_BYTES)
    /** Ya se puede tocar: hacerlo a media carga puede dejar un bucle que nadie sabe parar (ver [SoundManager]). */
    private val listas = BooleanArray(SONIDOS.size)
    private val roto = BooleanArray(SONIDOS.size)
    private val dura = LongArray(SONIDOS.size)
    private val suenaHasta = LongArray(SONIDOS.size)
    /** Lo que se pidió antes de que terminara de leerse: volumen de cada oído y hasta cuándo tiene caso tocarlo. */
    private val izqPendiente = FloatArray(SONIDOS.size)
    private val derPendiente = FloatArray(SONIDOS.size)
    private val prioridadPendiente = IntArray(SONIDOS.size)
    private val valeHasta = LongArray(SONIDOS.size)
    /** No cupo: no se vuelve a leer del disco hasta entonces. */
    private val noAntesDe = LongArray(SONIDOS.size)

    private val canal = IntArray(BUCLES)
    private val suenaEn = IntArray(BUCLES) { NADA }
    private val izquierda = FloatArray(BUCLES)
    private val derecha = FloatArray(BUCLES)

    /** El mundo 3D está a la vista: él lleva la cuenta de qué soltar. */
    private var conMundo = false
    private var enPausa = false
    private val limpieza = Runnable { limpiar() }

    private val avisos = object : ComponentCallbacks2 {
        @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
        override fun onTrimMemory(level: Int) { if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) turno.post(limpieza) }
        @Deprecated("Lo pide la interfaz")
        override fun onLowMemory() { turno.post(limpieza) }
        override fun onConfigurationChanged(c: Configuration) = Unit
    }

    init { app.registerComponentCallbacks(avisos) }

    // ── Desde cualquier hilo ────────────────────────────────────────────────
    /** Un sonido suelto dentro de [esperaMs]. */
    fun pedir(s: SonidoMundo3d, esperaMs: Long = 0L, fuerza: Float = 1f) {
        val v = fuerza * s.volumen
        // Lo que espera se lee desde ahora: así suena a tiempo aunque sea la primera vez.
        if (esperaMs > 0L) turno.post { tener(s.ordinal) }
        turno.postDelayed({ tocar(s.ordinal, v, v); descansarLuego() }, esperaMs)
    }

    /** Un bucle fuera del mundo 3D (un interior, la lluvia): `null` lo calla. Mientras el mundo esté a la vista, espera. */
    fun pedirBucle(cual: Int, s: SonidoMundo3d?, fuerza: Float = 1f) {
        turno.post {
            val v = if (s == null) 0f else fuerza * s.volumen
            bucle(cual, s?.ordinal ?: NADA, v, v, 1f)
            descansarLuego()
        }
    }

    fun ajustarVolumen() {
        turno.post { for (c in 0 until BUCLES) if (canal[c] != 0) ponerVolumen(c) else if (suenaEn[c] != NADA) bucle(c, suenaEn[c], izquierda[c], derecha[c], 1f) }
    }

    /** La app se fue a segundo plano (se suelta todo) o volvió. */
    fun pausar(si: Boolean) { turno.post { enPausa = si; if (si) soltar() } }

    // ── En su hilo ──────────────────────────────────────────────────────────
    /** El mundo usa todos sus canales: los de fuera esperan, sin olvidar lo que sonaba en ellos. */
    fun entraMundo() {
        conMundo = true
        turno.removeCallbacks(limpieza)
        for (c in DEL_MUNDO until BUCLES) parar(c)
    }

    /** Se dejó de ver el mundo: se callan sus canales, se suelta lo que no use el interior al que se entró y este empieza a sonar. */
    fun saleMundo() {
        conMundo = false
        for (c in 0 until DEL_MUNDO) callarCanal(c)
        suenaHasta.fill(0L)
        limpiar()
        for (c in DEL_MUNDO until BUCLES) if (suenaEn[c] != NADA) bucle(c, suenaEn[c], izquierda[c], derecha[c], 1f)
    }

    /** Pone al día el canal [c]: [s] con estos volúmenes, o callado si es [NADA] o su volumen es cero. */
    fun bucle(c: Int, s: Int, izq: Float, der: Float, ritmo: Float) {
        if (suenaEn[c] != s) callarCanal(c)
        if (s == NADA || enPausa || (izq <= 0f && der <= 0f)) { callarCanal(c); return }
        suenaEn[c] = s; izquierda[c] = izq; derecha[c] = der
        if (conMundo && c >= DEL_MUNDO) return
        if (!tener(s)) return
        val b = bocinas ?: return
        if (volumen() <= 0f) { parar(c); return }
        if (canal[c] == 0) canal[c] = b.play(muestras[s], izq * volumen(), der * volumen(), 2, -1, ritmo) else { ponerVolumen(c); b.setRate(canal[c], ritmo) }
    }

    /** [prioridad] 0 = de adorno: si no queda canal no suena, en vez de callar a otro. */
    fun tocar(s: Int, izq: Float, der: Float, prioridad: Int = 1) {
        val ahora = SystemClock.uptimeMillis(); val v = volumen()
        // El mismo sonido no se encima consigo mismo, dure lo que dure.
        if (enPausa || v <= 0f || ahora < suenaHasta[s]) return
        if (!tener(s)) { izqPendiente[s] = izq; derPendiente[s] = der; prioridadPendiente[s] = prioridad; valeHasta[s] = ahora + ESPERA_CARGA_MS; return }
        // Con todos los canales ocupados Android calla el suelto más viejo; los bucles van con más prioridad y no se tocan.
        if ((bocinas ?: return).play(muestras[s], izq * v, der * v, prioridad, 0, 1f) == 0) return
        suenaHasta[s] = ahora + dura[s]
        memoria.enUso(s, suenaHasta[s])
    }

    /** ¿Ya está en memoria? Si no, lo manda leer; [cargada] avisa. */
    fun tener(s: Int): Boolean {
        if (enPausa) return false
        val ahora = SystemClock.uptimeMillis()
        memoria.enUso(s, ahora + RECIENTE_MS)
        if (memoria.esta(s) || roto[s] || ahora < noAntesDe[s]) return listas[s]
        try {
            // Se lee aparte: cerrar el `createInputStream()` de un `openFd` cierra también el archivo que SoundPool necesita abierto.
            val b = app.assets.open(SONIDOS[s].ruta).use { it.readBytes() }
            val peso = LargoOgg.bytes(b)
            // Un bucle sigue en uso aunque nadie lo vuelva a pedir: los de fuera del mundo se piden una sola vez y sacarlos los dejaría mudos.
            for (enUso in suenaEn) if (enUso != NADA) memoria.enUso(enUso, ahora + RECIENTE_MS)
            while (true) {
                val sale = memoria.sobra(peso, ahora)
                if (sale == MemoriaSonidos3d.CABE) break
                if (sale == MemoriaSonidos3d.NO_CABE) { noAntesDe[s] = ahora + RECIENTE_MS; return false }
                sacar(sale)
            }
            dura[s] = LargoOgg.milisegundos(b)
            muestras[s] = app.assets.openFd(SONIDOS[s].ruta).use { abrir().load(it, 1) }
            if (muestras[s] == 0) { fallo(s, "SoundPool no lo aceptó"); return false }
            memoria.entra(s, peso)
            memoria.enUso(s, ahora + RECIENTE_MS)
        } catch (e: IOException) {
            fallo(s, "falta", e)
        }
        return false
    }

    /** Milisegundos que dura, según su archivo; 0 = todavía no se ha leído. */
    fun largo(s: Int): Long = dura[s]

    /** Si uno no carga, los demás suenan igual. No se vuelve a intentar hasta que se suelte todo. */
    private fun fallo(s: Int, porque: String, e: Exception? = null) {
        Log.e(ETIQUETA, "Sin ${SONIDOS[s].ruta}: $porque", e)
        sacar(s); roto[s] = true
    }

    private fun abrir(): SoundPool = bocinas ?: SoundPool.Builder().setMaxStreams(ReglasSonido3d.CANALES).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
    ).build().also { nuevas ->
        // Android avisa en el hilo que lo registra, o sea en este.
        nuevas.setOnLoadCompleteListener { de, muestra, estado -> if (de === bocinas) cargada(muestra, estado) }
        bocinas = nuevas
    }

    private fun cargada(muestra: Int, estado: Int) {
        val s = muestras.indexOf(muestra)
        if (s < 0) return
        if (estado != 0) { fallo(s, "error $estado al cargarlo"); return }
        listas[s] = true
        if (SystemClock.uptimeMillis() < valeHasta[s]) tocar(s, izqPendiente[s], derPendiente[s], prioridadPendiente[s])
        valeHasta[s] = 0L
        // Los canales del mundo se ponen al día solos diez veces por segundo; los demás esperaban este aviso.
        for (c in DEL_MUNDO until BUCLES) if (suenaEn[c] == s) bucle(c, s, izquierda[c], derecha[c], 1f)
    }

    private fun sacar(s: Int) {
        for (c in 0 until BUCLES) if (suenaEn[c] == s) callarCanal(c)
        if (muestras[s] != 0) bocinas?.unload(muestras[s])
        muestras[s] = 0; listas[s] = false; valeHasta[s] = 0L; suenaHasta[s] = 0L
        memoria.sale(s)
    }

    private fun ponerVolumen(c: Int) { bocinas?.setVolume(canal[c], izquierda[c] * volumen(), derecha[c] * volumen()) }
    private fun parar(c: Int) {
        if (canal[c] != 0) bocinas?.stop(canal[c])
        canal[c] = 0
    }
    private fun callarCanal(c: Int) { parar(c); suenaEn[c] = NADA }

    private fun descansarLuego() {
        if (conMundo) return
        turno.removeCallbacks(limpieza)
        turno.postDelayed(limpieza, DESCANSO_MS)
    }

    /** Suelta todo lo que no esté sonando; si no queda nada, también el reproductor. */
    private fun limpiar() {
        val ahora = SystemClock.uptimeMillis()
        for (s in SONIDOS.indices) if (memoria.esta(s) && suenaHasta[s] < ahora && suenaEn.indexOf(s) < 0) sacar(s)
        if (memoria.total == 0 && suenaEn.all { it == NADA }) soltar()
    }

    /** El último: el hilo termina aquí. */
    fun cerrar() { app.unregisterComponentCallbacks(avisos); soltar(); turno.looper.quitSafely() }

    private fun soltar() {
        for (c in 0 until BUCLES) callarCanal(c)
        for (s in SONIDOS.indices) if (memoria.esta(s)) sacar(s)
        bocinas?.release(); bocinas = null
        roto.fill(false)
    }

    companion object {
        private const val ETIQUETA = "Mundo3d"
        const val NADA = -1
        /** Los primeros son las voces de la mezcla del mundo 3D; los demás, de quien esté fuera de él. Nunca suenan los dos grupos juntos. */
        const val DEL_MUNDO = ReglasSonido3d.VOCES
        const val LUGAR = DEL_MUNDO
        const val CLIMA = DEL_MUNDO + 1
        const val FOGATA = DEL_MUNDO + 2
        private const val BUCLES = DEL_MUNDO + 3
        /** Lo más que ocupan juntos, ya descomprimidos. Todos serían unos 41 MB. */
        const val TOPE_BYTES = 5 * 1024 * 1024
        /** Pasado esto desde que se pidió, el sonido ya no viene a cuento. */
        private const val ESPERA_CARGA_MS = 600L
        /** Lo recién usado no se saca: volvería a leerse enseguida. */
        private const val RECIENTE_MS = 1_500L
        private const val DESCANSO_MS = 15_000L
        private val SONIDOS = SonidoMundo3d.entries
    }
}
