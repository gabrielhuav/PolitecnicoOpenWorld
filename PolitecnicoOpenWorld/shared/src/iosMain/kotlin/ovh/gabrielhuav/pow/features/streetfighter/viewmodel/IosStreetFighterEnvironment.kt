package ovh.gabrielhuav.pow.features.streetfighter.viewmodel

import kotlinx.serialization.encodeToString
import ovh.gabrielhuav.pow.data.json.PowJson
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfArcadeLadder
import ovh.gabrielhuav.pow.domain.platform.binarioDebugDeIos
import ovh.gabrielhuav.pow.domain.platform.idiomaDelJuego
import ovh.gabrielhuav.pow.domain.platform.modoDesarrolladorDisponible
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFighterId
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfStageCatalog
import ovh.gabrielhuav.pow.features.streetfighter.ui.esMemoriaJusta
import platform.Foundation.NSLocale
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSUserDefaults
import platform.Foundation.preferredLanguages

class IosStreetFighterEnvironment : StreetFighterEnvironment {
    private val defaults = NSUserDefaults.standardUserDefaults

    // 🍏 En Release (App Store / TestFlight) siempre false, aunque un Debug anterior dejara la clave
    // en true: si no, el Arcade llegaría desbloqueado entero. Ver `modoDesarrolladorDisponible()`.
    override val developerMode: Boolean
        get() = modoDesarrolladorDisponible() && defaults.boolForKey("DEVELOPER_MODE")
    override val showHitboxes: Boolean get() = defaults.boolForKey("SHOW_HITBOXES")
    override val showSfFps: Boolean get() = defaults.boolForKey("SHOW_SF_FPS")
    override val showVoiceSubtitles: Boolean get() = defaults.boolForKey("SHOW_VOICE_SUBTITLES")

    // 🍏 iPhones de 2-3 GB (8, X, XR y SE de 2.ª). `lowEndDevice` se queda en false a propósito: también
    // baja la pelea a 30 fps y quita resolución a todo, y estos teléfonos van sobrados de procesador.
    // El simulador dice tener la RAM de la Mac: para probar este perfil en un Debug, lanzar la app
    // con `-SF_MEMORIA_JUSTA YES`.
    override val lowMemoryDevice: Boolean =
        esMemoriaJusta(NSProcessInfo.processInfo.physicalMemory.toLong()) ||
            (binarioDebugDeIos && defaults.boolForKey("SF_MEMORIA_JUSTA"))

    // 🍏 Sin esto valía siempre "es" (el valor por defecto de la interfaz): combos, tutorial,
    // remates y subtítulos salían en español con la app en inglés. Ver `idiomaDelJuego()`.
    override val languageTag: String
        get() = idiomaDelJuego(
            elegidoEnAjustes = defaults.stringForKey("APP_LANGUAGE"),
            idiomasDelSistema = NSLocale.preferredLanguages.mapNotNull { it as? String },
        )

    override val serverUrl: String = "wss://politecnicoopenworld-2.onrender.com"

    override val arcade: SfArcadeStore = IosSfArcadeStore(defaults)
}

private class IosSfArcadeStore(
    private val defaults: NSUserDefaults,
) : SfArcadeStore {
    private companion object {
        const val LEGACY_FIGHTERS = "POW_SF_UNLOCKED_FIGHTERS_V2"
        const val FIGHTERS = "POW_SF_UNLOCKED_FIGHTERS_V3"
        const val MAPS = "POW_SF_UNLOCKED_MAPS_V2"
        const val STEP = "POW_SF_LADDER_STEP"
        const val SESSION = "POW_SF_ARCADE_SESSION_JSON"
        val DEFAULT_FIGHTERS = SfArcadeLadder.STARTER_NAMES
    }

    private fun readSet(key: String): Set<String> =
        defaults.stringForKey(key)
            ?.let { runCatching { PowJson.decodeFromString<List<String>>(it).toSet() }.getOrNull() }
            .orEmpty()

    private fun writeSet(key: String, values: Set<String>) {
        defaults.setObject(PowJson.encodeToString(values.toList().sorted()), forKey = key)
    }

    override fun unlockedFighters(): Set<String> =
        (if (defaults.stringForKey(FIGHTERS) != null) readSet(FIGHTERS)
        else readSet(LEGACY_FIGHTERS) - SfArcadeLadder.FORMER_DEFAULT_NAMES).filterTo(mutableSetOf()) { name -> SfFighterId.entries.any { it.name == name } } + DEFAULT_FIGHTERS

    override fun unlockFighter(id: String): Boolean {
        val current = unlockedFighters()
        val added = id !in current
        if (added) writeSet(FIGHTERS, current + id)
        runCatching { SfFighterId.valueOf(id) }.getOrNull()?.let { fighter ->
            val maps = SfStageCatalog.unlockableMapsForFighter(fighter)
            writeSet(MAPS, readSet(MAPS) + maps)
        }
        return added
    }

    override fun unlockedMaps(): Set<String> =
        readSet(MAPS) + SfStageCatalog.filesForStage(SfStageCatalog.ESCOM) +
            setOf("fondo_escom_anim.webp")

    override fun unlockMap(file: String): Boolean {
        val normalized = SfStageCatalog.normalizeFile(file)
        val family = SfStageCatalog.stageForFile(normalized)
            ?.let(SfStageCatalog::filesForStage)
            ?: setOf(normalized)
        val current = readSet(MAPS)
        if (family.all { it in current }) return false
        writeSet(MAPS, current + family)
        return true
    }

    override fun setLadderStep(step: Int) {
        if (step > defaults.integerForKey(STEP).toInt()) defaults.setInteger(step.toLong(), forKey = STEP)
    }

    override fun saveSession(session: SfArcadeSession) {
        defaults.setObject(PowJson.encodeToString(session), forKey = SESSION)
    }

    override fun loadSession(): SfArcadeSession? = defaults.stringForKey(SESSION)
        ?.let { runCatching { PowJson.decodeFromString<SfArcadeSession>(it) }.getOrNull() }

    override fun hasSession(): Boolean = !defaults.stringForKey(SESSION).isNullOrEmpty()
    override fun clearSession() = defaults.removeObjectForKey(SESSION)
}
