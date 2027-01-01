package ovh.gabrielhuav.pow.features.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Piso3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.SonidoMundo3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Variantes3d

class SoundManager private constructor(context: Context) {
    private var soundPool: SoundPool? = null

    // ─── Volumen (Ajustes → Audio), 0f..1f. Persistido en SettingsRepository. ─────────────
    //   sfxVolume   = efectos (SoundPool): se multiplica en cada play() y se aplica en vivo
    //                 a los streams en loop (caminar/correr/carro/…) vía setSfxVolume.
    //   musicVolume = música de fondo (MediaPlayer): se aplica con setVolume a cada pista.
    @Volatile private var sfxVolume = 1f
    @Volatile private var musicVolume = 1f

    // Background Music MediaPlayers
    private var investigarMediaPlayer: MediaPlayer? = null
    private var lugarSeguroMediaPlayer: MediaPlayer? = null
    private var mainSoundMediaPlayer: MediaPlayer? = null
    // Música de fondo del CÓMIC de la intro (IntroPOW1..8 del Modo Historia).
    private var prankedyRemixMediaPlayer: MediaPlayer? = null
    
    private var walkSoundId = -1
    private var runSoundId = -1
    private var carSoundId = -1
    private var shootSoundId = -1
    private var punchSoundId = -1
    private var itemSoundId = -1
    private var zombieSoundId = -1
    private var hornSoundId = -1

    // Story Sounds
    private var flashSoundId = -1
    private var runningSoundId = -1
    private var crystalSoundId = -1
    private var hitSoundId = -1
    private var police1SoundId = -1
    private var police2SoundId = -1
    private var bottleSoundId = -1
    private var doorOpenSoundId = -1
    private var scareSoundId = -1
    private var queTeTraesSoundId = -1
    private var contestameSoundId = -1
    private var paraleSoundId = -1
    private var puerquitoSoundId = -1        // SFX en IntroPOW5 del cómic
    private var misionCumplidaSoundId = -1   // jingle al cumplir la misión
    private var zombiesAreComingSoundId = -1 // SFX "los zombis vienen" en IntroPOW8 del cómic

    private var walkStreamId = -1
    private var runStreamId = -1
    private var carStreamId = -1

    // Samples YA cargados. SoundPool.load() es ASÍNCRONO; reproducir antes de que termine devuelve 0
    // y en algunos equipos deja un loop HUÉRFANO (sin streamId capturado) → "siempre se escuchan pasos".
    // Solo lanzamos un loop cuando su sample ya cargó (ver OnLoadCompleteListener). (2026-06-22)
    private val loadedSounds = java.util.Collections.synchronizedSet(mutableSetOf<Int>())
    private val oneShotLoads = OneShotSoundLoadGate()
    private var roundSoundStreamId = 0
    @Volatile private var inBackground = false

    // Story Streams
    private var storyStreamIds = mutableListOf<Int>()
    private var storyRunningStreamId = -1
    private var police2StreamId = -1

    private var startRoundSoundId = -1
    private var victorySoundId = -1
    private var loseSoundId = -1

    init {
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
            
        soundPool = SoundPool.Builder()
            .setMaxStreams(10)
            .setAudioAttributes(audioAttributes)
            .build()

        // Marca cada sample como LISTO al terminar su carga asíncrona (status 0 = éxito). Las funciones
        // de loop (caminar/correr/carro) no reproducen hasta que su sample esté aquí.
        soundPool?.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) loadedSounds.add(sampleId)
            oneShotLoads.onLoadComplete(sampleId, status)
        }

        try {
            val assetManager = context.assets
            walkSoundId = soundPool?.load(assetManager.openFd("AUDIO/caminar.mpeg"), 1) ?: -1
            runSoundId = soundPool?.load(assetManager.openFd("AUDIO/correr.mpeg"), 1) ?: -1
            carSoundId = soundPool?.load(assetManager.openFd("AUDIO/carro.mpeg"), 1) ?: -1
            shootSoundId = soundPool?.load(assetManager.openFd("AUDIO/disparo.mp3"), 1) ?: -1
            punchSoundId = soundPool?.load(assetManager.openFd("AUDIO/golpemano.mp3"), 1) ?: -1
            itemSoundId = soundPool?.load(assetManager.openFd("AUDIO/items.mpeg"), 1) ?: -1
            zombieSoundId = soundPool?.load(assetManager.openFd("AUDIO/zombie.mpeg"), 1) ?: -1
            hornSoundId = soundPool?.load(assetManager.openFd("AUDIO/claxon.wav"), 1) ?: -1

            // Load Story Sounds
            flashSoundId = soundPool?.load(assetManager.openFd("AUDIO/COMIC/CamaraFlash.mp3"), 1) ?: -1
            runningSoundId = soundPool?.load(assetManager.openFd("AUDIO/COMIC/running.mp3"), 1) ?: -1
            crystalSoundId = soundPool?.load(assetManager.openFd("AUDIO/COMIC/Cristal.mp3"), 1) ?: -1
            hitSoundId = soundPool?.load(assetManager.openFd("AUDIO/COMIC/golpe.mp3"), 1) ?: -1
            police1SoundId = soundPool?.load(assetManager.openFd("AUDIO/COMIC/policia1.mp3"), 1) ?: -1
            police2SoundId = soundPool?.load(assetManager.openFd("AUDIO/COMIC/policia2.mp3"), 1) ?: -1
            bottleSoundId = soundPool?.load(assetManager.openFd("AUDIO/COMIC/botella_cayendo.mp3"), 1) ?: -1
            doorOpenSoundId = soundPool?.load(assetManager.openFd("AUDIO/COMIC/puertaabriendose.mp3"), 1) ?: -1
            scareSoundId = soundPool?.load(assetManager.openFd("AUDIO/COMIC/susto.mp3"), 1) ?: -1
            
            // Mission 1 Sounds
            queTeTraesSoundId = soundPool?.load(assetManager.openFd("AUDIO/que_te_traes.m4a"), 1) ?: -1
            contestameSoundId = soundPool?.load(assetManager.openFd("AUDIO/contestame.m4a"), 1) ?: -1
            paraleSoundId = soundPool?.load(assetManager.openFd("AUDIO/parale.m4a"), 1) ?: -1
            // SFX del cómic (IntroPOW5) y jingle de misión cumplida.
            puerquitoSoundId = soundPool?.load(assetManager.openFd("AUDIO/COMIC/Puerquito.mp3"), 1) ?: -1
            misionCumplidaSoundId = soundPool?.load(assetManager.openFd("AUDIO/MisionCumplida.mp3"), 1) ?: -1
            zombiesAreComingSoundId = soundPool?.load(assetManager.openFd("AUDIO/zombiesAreComing.mp3"), 1) ?: -1

            startRoundSoundId = assetManager.openFd("AUDIO/start_round_effect.mp3").use { soundPool?.load(it, 1) ?: -1 }
            victorySoundId = assetManager.openFd("AUDIO/victory_effect.mp3").use { soundPool?.load(it, 1) ?: -1 }
            loseSoundId = assetManager.openFd("AUDIO/lose_effect.wav").use { soundPool?.load(it, 1) ?: -1 }
        } catch (e: Exception) {
            Log.e("SoundManager", "Error loading sounds", e)
        }

        try {
            context.assets.openFd("AUDIO/BGM/investigar.wav").use { afd ->
                investigarMediaPlayer = MediaPlayer().apply {
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    prepare()
                    isLooping = true
                }
            }
            context.assets.openFd("AUDIO/BGM/lugarseguro.wav").use { afd ->
                lugarSeguroMediaPlayer = MediaPlayer().apply {
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    prepare()
                    isLooping = true
                }
            }
            context.assets.openFd("AUDIO/BGM/mainsound.wav").use { afd ->
                mainSoundMediaPlayer = MediaPlayer().apply {
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    prepare()
                    isLooping = true
                }
            }
        } catch (e: Exception) {
            Log.e("SoundManager", "Error loading background music", e)
        }

        // Música del cómic de la intro (en su propio try: si el archivo aún no existe, el
        // resto del audio sigue funcionando). Colócalo en:
        //   app/src/main/assets/AUDIO/BGM/musicaPrankedyRemix.mp3
        try {
            context.assets.openFd("AUDIO/BGM/musicaPrankedyRemix.mp3").use { afd ->
                prankedyRemixMediaPlayer = MediaPlayer().apply {
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    prepare()
                    isLooping = true
                }
            }
        } catch (e: Exception) {
            Log.e("SoundManager", "Error loading musicaPrankedyRemix.mp3 (¿falta el archivo en assets/AUDIO/BGM/?)", e)
        }

        // Carga el volumen guardado (Ajustes → Audio) y lo aplica a la música ya cargada.
        try {
            val repo = ovh.gabrielhuav.pow.data.repository.SettingsRepository(context)
            sfxVolume = repo.getSfxVolume()
            musicVolume = repo.getMusicVolume()
            applyMusicVolume()
        } catch (e: Exception) {
            Log.e("SoundManager", "Error loading saved volumes", e)
        }
    }

    // ─── Volumen: API para Ajustes → Audio ────────────────────────────────────
    private val bancoListo = lazy { BancoSonidos3d(context) { sfxVolume } }
    /** Los sonidos de `AUDIO/MUNDO3D/`. Se crea al pedir el primero. */
    internal val banco3d by bancoListo
    internal val musica3d by lazy { Musica3d(context, { musicVolume }, { ownMusic != 0 || inBackground }) }

    // ─── Sonidos del mundo 3D que también piden menús, interiores y acciones ──────────────
    /** Uno suelto dentro de [delayMs]. Se lee del disco la primera vez, así que se puede pedir desde cualquier hilo. */
    fun playEffect(sound: SonidoMundo3d, delayMs: Long = 0L, volume: Float = 1f) {
        if (!inBackground && sfxVolume > 0f) banco3d.pedir(sound, delayMs, volume)
    }

    private val variants = Variantes3d()

    /** Una variante al azar de la familia que empieza en [first] (`GOLPE_PUNO_1`, `COMER`…), nunca la misma dos veces seguidas. */
    @Synchronized
    fun playVariant(first: SonidoMundo3d, delayMs: Long = 0L, volume: Float = 1f) = playEffect(variants.otra(first), delayMs, volume)

    private var placeOwner: Any? = null
    private var place: SonidoMundo3d? = null
    private var sky: SonidoMundo3d? = null
    private var raining = false
    private var fire = false

    /** El ruido de fondo del interior [owner]. Al pasar de uno a otro, el segundo entra antes de que el primero salga. */
    @Synchronized
    fun enterPlace(owner: Any, sound: SonidoMundo3d) {
        if (placeOwner === owner && place == sound) return
        placeOwner = owner; place = sound
        banco3d.pedirBucle(BancoSonidos3d.LUGAR, sound)
    }

    @Synchronized
    fun leavePlace(owner: Any) {
        if (placeOwner !== owner) return
        placeOwner = null; place = null
        banco3d.pedirBucle(BancoSonidos3d.LUGAR, null)
    }

    /**
     * La lluvia o la noche sin luz ([skySound], `null` = ninguna) y la fogata del mapa plano; si [raining], los pasos chapotean. No usa el
     * canal de los interiores: durante el cambio de pantalla siguen vivos el mapa y el interior. Se puede llamar en cada tick.
     */
    @Synchronized
    fun setWeatherSounds(skySound: SonidoMundo3d?, raining: Boolean, nearFire: Boolean) {
        if (skySound != sky) {
            sky = skySound
            banco3d.pedirBucle(BancoSonidos3d.CLIMA, skySound)
        }
        if (raining != this.raining) {
            this.raining = raining
            if (raining) { stopWalk(); stopRun() }
        }
        if (nearFire != fire) {
            fire = nearFire
            banco3d.pedirBucle(BancoSonidos3d.FOGATA, if (nearFire) SonidoMundo3d.FUEGO else null)
        }
    }

    private var nextWetStep = 0L
    private var wetStep = 0

    private fun playWetStep(first: SonidoMundo3d, everyMs: Long) {
        val now = SystemClock.uptimeMillis()
        if (now < nextWetStep) return
        nextWetStep = now + everyMs
        wetStep = (wetStep + 1) % first.variantes
        playEffect(SonidoMundo3d.variante(first, wetStep))
    }

    /** Claxon del coche que se maneja en el mundo 3D; `null` = no se está en él. */
    @Volatile private var world3dHorn: (() -> SonidoMundo3d)? = null

    /** Con el mundo 3D a la vista, los pasos los marca su piso y el claxon es el de cada coche. */
    fun setWorld3dSounds(horn: (() -> SonidoMundo3d)?) {
        world3dHorn = horn
        if (horn != null) { stopWalk(); stopRun() }
    }

    /** Un bit por cada pista de este archivo que está sonando: mientras haya una, la música del mundo 3D calla. */
    @Volatile private var ownMusic = 0

    @Synchronized
    private fun markMusic(track: Int, on: Boolean) {
        ownMusic = if (on) ownMusic or track else ownMusic and track.inv()
        if (on && bancoListo.isInitialized()) banco3d.turno.post { musica3d.soltar() }
    }

    private fun applyMusicVolume() {
        listOfNotNull(investigarMediaPlayer, lugarSeguroMediaPlayer, mainSoundMediaPlayer, prankedyRemixMediaPlayer).forEach { mp ->
            try { mp.setVolume(musicVolume, musicVolume) } catch (e: Exception) { /* ignora */ }
        }
    }

    /** Volumen de la MÚSICA de fondo (0f..1f). Se aplica a todas las pistas en vivo. */
    fun setMusicVolume(v: Float) {
        musicVolume = v.coerceIn(0f, 1f)
        applyMusicVolume()
    }

    /** Volumen de los EFECTOS (0f..1f). Afecta los nuevos play() y los streams en loop activos. */
    fun setSfxVolume(v: Float) {
        sfxVolume = v.coerceIn(0f, 1f)
        // Actualiza en vivo los streams en loop (respetando su volumen base relativo).
        if (walkStreamId != -1) soundPool?.setVolume(walkStreamId, sfxVolume, sfxVolume)
        if (runStreamId != -1) soundPool?.setVolume(runStreamId, sfxVolume, sfxVolume)
        if (carStreamId != -1) soundPool?.setVolume(carStreamId, 0.5f * sfxVolume, 0.5f * sfxVolume)
        if (storyRunningStreamId != -1) soundPool?.setVolume(storyRunningStreamId, sfxVolume, sfxVolume)
        if (police2StreamId != -1) soundPool?.setVolume(police2StreamId, 0.7f * sfxVolume, 0.7f * sfxVolume)
        if (bancoListo.isInitialized()) banco3d.ajustarVolumen()
    }

    // @Synchronized: SoundManager es singleton compartido por el mapa exterior (game loop, hilo
    // Dispatchers.Default) Y los interiores (drivers en coroutines). Sin sincronizar, play/stop podían
    // entrelazarse y dejar un loop sin parar ("siempre pasos"). Además solo se reproduce si el sample YA
    // cargó (loadedSounds): elimina el reintento de play()=0 que generaba loops huérfanos. (2026-06-22)
    @Synchronized
    fun playWalk() {
        if (world3dHorn != null) return
        if (raining) { playWetStep(Piso3d.AGUA.caminar, 480L); return }
        if (walkSoundId <= 0 || walkSoundId !in loadedSounds) return
        if (walkStreamId <= 0) {
            val sid = soundPool?.play(walkSoundId, sfxVolume, sfxVolume, 1, -1, 1f) ?: 0
            if (sid > 0) walkStreamId = sid
        }
    }

    @Synchronized
    fun stopWalk() {
        if (walkStreamId != -1) {
            soundPool?.stop(walkStreamId)
            walkStreamId = -1
        }
    }

    @Synchronized
    fun playRun() {
        if (world3dHorn != null) return
        if (raining) { playWetStep(Piso3d.AGUA.correr, 320L); return }
        if (runSoundId <= 0 || runSoundId !in loadedSounds) return
        if (runStreamId <= 0) {
            val sid = soundPool?.play(runSoundId, sfxVolume, sfxVolume, 1, -1, 1f) ?: 0
            if (sid > 0) runStreamId = sid
        }
    }

    @Synchronized
    fun stopRun() {
        if (runStreamId != -1) {
            soundPool?.stop(runStreamId)
            runStreamId = -1
        }
    }

    @Volatile private var externalCarEngine = false

    /**
     * El mundo 3D trae su propio motor, que sigue la velocidad: mientras mande, el bucle genérico calla. Se resuelve aquí y
     * no en quien pide el sonido para que los mapas 2D sigan llamando a [playCar] igual que siempre.
     */
    fun setExternalCarEngine(active: Boolean) {
        if (active == externalCarEngine) return
        externalCarEngine = active
        if (active) stopCar()
    }

    @Synchronized
    fun playCar() {
        if (externalCarEngine) return
        if (carSoundId <= 0 || carSoundId !in loadedSounds) return
        if (carStreamId <= 0) {
            val sid = soundPool?.play(carSoundId, 0.5f * sfxVolume, 0.5f * sfxVolume, 1, -1, 1f) ?: 0
            if (sid > 0) carStreamId = sid
        }
    }

    @Synchronized
    fun stopCar() {
        if (carStreamId != -1) {
            soundPool?.stop(carStreamId)
            carStreamId = -1
        }
    }

    fun playShoot() {
        soundPool?.play(shootSoundId, sfxVolume, sfxVolume, 1, 0, 1f)
    }

    fun playPunch() {
        soundPool?.play(punchSoundId, sfxVolume, sfxVolume, 1, 0, 1f)
    }

    fun playItem() {
        soundPool?.play(itemSoundId, sfxVolume, sfxVolume, 1, 0, 1f)
    }

    fun playZombieNear() {
        soundPool?.play(zombieSoundId, sfxVolume, sfxVolume, 1, 0, 1f)
    }

    fun playHorn() {
        world3dHorn?.let { playEffect(it()); return }
        if (hornSoundId <= 0 || hornSoundId !in loadedSounds) return
        soundPool?.play(hornSoundId, sfxVolume, sfxVolume, 2, 0, 1f)
    }

    // Story Methods
    fun playFlash() {
        soundPool?.play(flashSoundId, sfxVolume, sfxVolume, 1, 0, 1f)
    }

    fun playStoryRunning(loop: Boolean = false) {
        if (loop && storyRunningStreamId != -1) return // already playing loop
        val streamId = soundPool?.play(runningSoundId, sfxVolume, sfxVolume, 1, if (loop) -1 else 0, 1f) ?: -1
        if (streamId != -1) {
            storyStreamIds.add(streamId)
            if (loop) storyRunningStreamId = streamId
        }
    }

    fun stopStoryRunning() {
        if (storyRunningStreamId != -1) {
            soundPool?.stop(storyRunningStreamId)
            storyStreamIds.remove(storyRunningStreamId)
            storyRunningStreamId = -1
        }
    }

    fun playCrystal() {
        val streamId = soundPool?.play(crystalSoundId, sfxVolume, sfxVolume, 1, 0, 1f) ?: -1
        if (streamId != -1) storyStreamIds.add(streamId)
    }

    fun playHitWall() {
        soundPool?.play(hitSoundId, sfxVolume, sfxVolume, 1, 0, 1f)
    }

    fun playPolice1() {
        val streamId = soundPool?.play(police1SoundId, sfxVolume, sfxVolume, 1, 0, 1f) ?: -1
        if (streamId != -1) storyStreamIds.add(streamId)
    }

    fun playPolice2(loop: Boolean = false) {
        if (loop && police2StreamId != -1) return // already playing loop
        val streamId = soundPool?.play(police2SoundId, 0.7f * sfxVolume, 0.7f * sfxVolume, 1, if (loop) -1 else 0, 1f) ?: -1
        if (streamId != -1) {
            storyStreamIds.add(streamId)
            if (loop) police2StreamId = streamId
        }
    }

    fun stopPolice2() {
        if (police2StreamId != -1) {
            soundPool?.stop(police2StreamId)
            storyStreamIds.remove(police2StreamId)
            police2StreamId = -1
        }
    }

    fun playBottleFalling() {
        soundPool?.play(bottleSoundId, sfxVolume, sfxVolume, 1, 0, 1f)
    }

    fun playDoorOpen() {
        soundPool?.play(doorOpenSoundId, sfxVolume, sfxVolume, 1, 0, 1f)
    }

    fun playScare() {
        soundPool?.play(scareSoundId, sfxVolume, sfxVolume, 1, 0, 1f)
    }

    /** SFX "Zombies Are Coming" — suena en el panel IntroPOW8 del cómic de la intro. */
    fun playZombiesAreComing() {
        val streamId = soundPool?.play(zombiesAreComingSoundId, sfxVolume, sfxVolume, 1, 0, 1f) ?: -1
        if (streamId != -1) storyStreamIds.add(streamId)
    }

    // Mission 1 Methods
    fun playQueTeTraes() {
        val streamId = soundPool?.play(queTeTraesSoundId, sfxVolume, sfxVolume, 1, 0, 1f) ?: -1
        if (streamId != -1) storyStreamIds.add(streamId)
    }

    fun playContestame() {
        val streamId = soundPool?.play(contestameSoundId, sfxVolume, sfxVolume, 1, 0, 1f) ?: -1
        if (streamId != -1) storyStreamIds.add(streamId)
    }

    fun playParale() {
        val streamId = soundPool?.play(paraleSoundId, sfxVolume, sfxVolume, 1, 0, 1f) ?: -1
        if (streamId != -1) storyStreamIds.add(streamId)
    }

    // SFX del panel IntroPOW5 del cómic (se detiene con stopAllStorySounds al cambiar de panel).
    fun playPuerquito() {
        val streamId = soundPool?.play(puerquitoSoundId, sfxVolume, sfxVolume, 1, 0, 1f) ?: -1
        if (streamId != -1) storyStreamIds.add(streamId)
    }

    // Jingle al CUMPLIR la misión. Se REGISTRA en storyStreamIds para que `stopAllStorySounds`
    // lo corte cuando arranca el cómic (si no, seguía sonando durante toda la secuencia).
    fun playMisionCumplida() {
        val streamId = soundPool?.play(misionCumplidaSoundId, sfxVolume, sfxVolume, 1, 0, 1f) ?: -1
        if (streamId != -1) storyStreamIds.add(streamId)
    }

    fun stopAllStorySounds() {
        storyStreamIds.forEach { soundPool?.stop(it) }
        storyStreamIds.clear()
        storyRunningStreamId = -1
        police2StreamId = -1
        stopWalk()
        stopRun()
    }

    // Background Music Methods
    fun playInvestigarMusic() {
        investigarMediaPlayer?.let { markMusic(1, true); if (!it.isPlaying) it.start() }
    }
    
    fun stopInvestigarMusic() {
        markMusic(1, false)
        investigarMediaPlayer?.let {
            if (it.isPlaying) {
                it.pause()
                it.seekTo(0)
            }
        }
    }

    fun playLugarSeguroMusic() {
        lugarSeguroMediaPlayer?.let { markMusic(2, true); if (!it.isPlaying) it.start() }
    }
    
    fun stopLugarSeguroMusic() {
        markMusic(2, false)
        lugarSeguroMediaPlayer?.let {
            if (it.isPlaying) {
                it.pause()
                it.seekTo(0)
            }
        }
    }

    fun playMainMusic() {
        mainSoundMediaPlayer?.let { markMusic(4, true); if (!it.isPlaying) it.start() }
    }

    fun stopMainMusic() {
        markMusic(4, false)
        mainSoundMediaPlayer?.let {
            if (it.isPlaying) {
                it.pause()
                it.seekTo(0)
            }
        }
    }

    // Música de fondo del cómic de la intro (IntroPOW1..8). Suena en bucle mientras se ve la
    // secuencia y se detiene al salir de ella.
    fun playPrankedyRemixMusic() {
        prankedyRemixMediaPlayer?.let { markMusic(8, true); if (!it.isPlaying) it.start() }
    }

    fun stopPrankedyRemixMusic() {
        markMusic(8, false)
        prankedyRemixMediaPlayer?.let {
            if (it.isPlaying) {
                it.pause()
                it.seekTo(0)
            }
        }
    }

    // ── Pausa/Reanudación al salir/volver de la app (Activity.onPause/onResume) ──
    // Pistas de fondo (MediaPlayer) que estaban sonando al irse a segundo plano, para
    // reanudar exactamente las mismas al volver.
    private val pausedForBackground = mutableListOf<MediaPlayer>()

    /**
     * Pausa TODO el audio porque la app pasa a segundo plano. Antes, la música del
     * Modo Historia (MediaPlayer en loop) seguía sonando aunque salieras de la app.
     * Recuerda qué pistas estaban activas para reanudarlas en [resumeAllFromBackground].
     */
    fun pauseAllForBackground() {
        inBackground = true
        // SFX/streams (caminar, correr, sonidos de historia en loop, etc.)
        soundPool?.autoPause()
        if (bancoListo.isInitialized()) banco3d.pausar(true)
        // Música de fondo
        pausedForBackground.clear()
        listOfNotNull(investigarMediaPlayer, lugarSeguroMediaPlayer, mainSoundMediaPlayer, prankedyRemixMediaPlayer).forEach { mp ->
            try {
                if (mp.isPlaying) {
                    mp.pause()
                    pausedForBackground.add(mp)
                }
            } catch (e: Exception) {
                Log.e("SoundManager", "Error pausing music for background", e)
            }
        }
    }

    /** Reanuda el audio que se pausó al ir a segundo plano (Activity.onResume). */
    fun resumeAllFromBackground() {
        inBackground = false
        soundPool?.autoResume()
        if (bancoListo.isInitialized()) synchronized(this) {
            banco3d.pausar(false)
            // Al irse se soltó todo: lo que seguía sonando fuera del mundo 3D se vuelve a pedir.
            place?.let { banco3d.pedirBucle(BancoSonidos3d.LUGAR, it) }
            sky?.let { banco3d.pedirBucle(BancoSonidos3d.CLIMA, it) }
            if (fire) banco3d.pedirBucle(BancoSonidos3d.FOGATA, SonidoMundo3d.FUEGO)
        }
        pausedForBackground.forEach { mp ->
            try { mp.start() } catch (e: Exception) { Log.e("SoundManager", "Error resuming music", e) }
        }
        pausedForBackground.clear()
    }

    suspend fun playStartRound(): Boolean = playRoundSound(startRoundSoundId)

    suspend fun playVictory(): Boolean = playRoundSound(victorySoundId)

    suspend fun playLose(): Boolean = playRoundSound(loseSoundId)

    private suspend fun playRoundSound(sampleId: Int): Boolean {
        if (!oneShotLoads.awaitReady(sampleId)) return false
        currentCoroutineContext().ensureActive()
        if (inBackground) return false
        stopRoundSounds()
        val streamId = soundPool?.play(sampleId, sfxVolume, sfxVolume, 1, 0, 1f) ?: 0
        roundSoundStreamId = streamId
        return streamId > 0
    }

    fun stopRoundSounds() {
        if (roundSoundStreamId > 0) soundPool?.stop(roundSoundStreamId)
        roundSoundStreamId = 0
    }

    fun release() {
        if (bancoListo.isInitialized()) banco3d.turno.post { musica3d.soltar(); banco3d.cerrar() }
        oneShotLoads.release()
        stopRoundSounds()
        soundPool?.release()
        soundPool = null
        investigarMediaPlayer?.release()
        investigarMediaPlayer = null
        lugarSeguroMediaPlayer?.release()
        lugarSeguroMediaPlayer = null
        mainSoundMediaPlayer?.release()
        mainSoundMediaPlayer = null
        prankedyRemixMediaPlayer?.release()
        prankedyRemixMediaPlayer = null
        synchronized(Companion) {
            if (INSTANCE === this) INSTANCE = null
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: SoundManager? = null

        fun getInstance(context: Context): SoundManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: SoundManager(context).also { INSTANCE = it }
            }
        }
    }
}
