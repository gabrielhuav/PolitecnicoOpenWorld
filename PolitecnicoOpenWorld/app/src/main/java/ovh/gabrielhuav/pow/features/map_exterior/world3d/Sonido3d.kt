package ovh.gabrielhuav.pow.features.map_exterior.world3d

import android.content.Context
import android.os.SystemClock
import ovh.gabrielhuav.pow.features.audio.SoundManager
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.WorldMapState

/**
 * Hace sonar en Android lo que decide [MezclaSonido3d], con los archivos que le presta `BancoSonidos3d`.
 *
 * Tres hilos: el de dibujo calcula ([tick], ahí viven los actores), el del banco lee y reproduce (arrancar un canal puede tardar
 * varios milisegundos y se vería como un tirón) y el principal enciende y apaga. El de dibujo y el del banco se turnan la mezcla con
 * [ocupado]. El banco hace las cosas en orden: lo que llegue después de [apagar] ve que no hay [pantalla] y no suena.
 */
internal class Sonido3d(contexto: Context) {
    private val app = contexto.applicationContext
    private val audio by lazy { SoundManager.getInstance(app) }
    private val banco by lazy { audio.banco3d }
    private val mezcla = MezclaSonido3d()
    private val oyente = Oyente3d()
    private val lugar = LugarSonido3d()

    /** Superficie que está mostrando el mundo; `null` = callado. */
    @Volatile private var pantalla: Any? = null
    /** La mezcla es del hilo de dibujo: desde fuera solo se le pide empezar de cero. */
    @Volatile private var deCero = true
    /** El hilo del banco todavía lee la mezcla anterior: esa vuelta se salta. */
    @Volatile private var ocupado = false
    private var antes = 0L
    @Volatile private var mundo: Mundo3d? = null
    private var lugarVisto = 0L

    /** Ya se puede callar el motor genérico: el de aquí está listo para sonar. */
    @Volatile var disponible = false
        private set

    /** El claxon del coche que se maneja; el del pesero a veces es musical. Lo lee quien toca el botón. */
    private val claxon: () -> SonidoMundo3d = {
        val f = oyente.familia
        if (f === FamiliaMotor.MICROBUS && SystemClock.uptimeMillis() % 4 == 0L) SonidoMundo3d.CLAXON_MUSICAL_ORIGINAL else f.claxon
    }

    /** El mundo ya se puede ver. Los archivos se leen cuando hacen falta, no aquí. */
    @Synchronized fun cargar() { disponible = true }

    /** [quien] ya muestra el mundo. */
    @Synchronized fun encender(quien: Any) {
        deCero = true; pantalla = quien
        audio.setWorld3dSounds(claxon)
        banco.turno.post { if (pantalla != null) { lugarVisto = 0L; banco.entraMundo() } }
    }

    /**
     * [quien] dejó de mostrarlo (interior, menú, otro mapa, app en segundo plano): silencio y memoria libre. Si otra superficie ya
     * tomó su lugar no hace nada, porque Android puede soltar la vieja después de crear la nueva.
     */
    @Synchronized fun apagar(quien: Any) {
        if (pantalla !== quien) return
        pantalla = null; deCero = true
        audio.setWorld3dSounds(null)
        banco.turno.post { if (pantalla == null) { mundo = null; audio.musica3d.soltar(); banco.saleMundo() } }
    }

    /** Unas diez veces por segundo, en el hilo de dibujo. No crea objetos ni espera a nadie. */
    fun tick(e: WorldMapState, escena: Escena3d, yaw: Float, mundo: Mundo3d? = null, primeraPersona: Boolean = false) {
        if (pantalla == null || ocupado) return
        val ahora = SystemClock.uptimeMillis()
        val dt = (ahora - antes).coerceAtLeast(1L) / 1000f
        antes = ahora
        if (ReglasSonido3d.callado(e)) {
            deCero = false
            mezcla.silencio()
            mezcla.despedida(e.showEscomDoorFade, e.showWastedScreen || e.showMissionFailed)
        } else {
            if (deCero) { deCero = false; mezcla.silencio() }
            oyente.leer(e, escena, yaw, mundo, primeraPersona)
            mezcla.actualizar(oyente, lugar, escena.actores, ahora, dt)
            mezcla.tumbado(escena.restos, escena.tiempo)
        }
        this.mundo = mundo
        ocupado = true
        if (!banco.turno.post(reproducir)) ocupado = false
    }

    private val reproducir = Runnable {
        if (pantalla != null) aplicar()
        ocupado = false
    }

    private fun aplicar() {
        val voces = mezcla.voces
        for (i in voces.indices) {
            val v = voces[i]; val s = v.sonido.ordinal
            if (v.suena) banco.bucle(i, s, v.izquierda, v.derecha, v.ritmo) else {
                banco.bucle(i, -1, 0f, 0f, 1f)
                if (v.lista) banco.tener(s)
            }
        }
        val q = mezcla.sueltos
        for (i in 0 until q.n) {
            val s = q.sonido[i].ordinal; val prioridad = if (q.adorno[i]) 0 else 1
            if (q.espera[i] == 0) banco.tocar(s, q.izquierda[i], q.derecha[i], prioridad) else luego(s, q.izquierda[i], q.derecha[i], q.espera[i], prioridad)
        }
        // Lo que dura un archivo se sabe hasta que el banco lo lee; el arranque ya se mandó leer aquí arriba.
        mezcla.arranque?.let { mezcla.arranqueDura(banco.largo(it.ordinal)) }
        audio.musica3d.pedir(mezcla.musica, mezcla.volumenMusica)
        if (audio.musica3d.termino(MusicaMundo3d.TEMA_VICTORIA)) mezcla.acaboVictoria()
        val m = mundo ?: return
        val ahora = SystemClock.uptimeMillis()
        if (ahora - lugarVisto < CADA_LUGAR_MS) return
        lugarVisto = ahora
        lugar.mirar(m, oyente.x, oyente.z)
    }

    // ── Sonidos que esperan ─────────────────────────────────────────────────
    private val cuales = IntArray(EN_ESPERA) { -1 }
    private val izq = FloatArray(EN_ESPERA)
    private val der = FloatArray(EN_ESPERA)
    private val cuando = LongArray(EN_ESPERA)
    private val prioridades = IntArray(EN_ESPERA)
    private val revisar = Runnable { vencidos() }

    private fun luego(s: Int, i: Float, d: Float, espera: Int, prioridad: Int) {
        val libre = cuales.indexOf(-1)
        if (libre < 0) return
        banco.tener(s)
        cuales[libre] = s; izq[libre] = i; der[libre] = d; cuando[libre] = SystemClock.uptimeMillis() + espera; prioridades[libre] = prioridad
        banco.turno.postAtTime(revisar, cuando[libre])
    }

    private fun vencidos() {
        val ahora = SystemClock.uptimeMillis()
        for (k in cuales.indices) {
            if (cuales[k] < 0) continue
            if (pantalla == null) cuales[k] = -1
            else if (cuando[k] <= ahora) { banco.tocar(cuales[k], izq[k], der[k], prioridades[k]); cuales[k] = -1 }
        }
    }

    @Synchronized fun cerrar() {
        disponible = false
        pantalla?.let(::apagar)
    }

    private companion object {
        const val EN_ESPERA = 16
        /** Recorrer las zonas de alrededor cuesta: una vez por segundo basta a pie y en coche. */
        const val CADA_LUGAR_MS = 900L
    }
}
