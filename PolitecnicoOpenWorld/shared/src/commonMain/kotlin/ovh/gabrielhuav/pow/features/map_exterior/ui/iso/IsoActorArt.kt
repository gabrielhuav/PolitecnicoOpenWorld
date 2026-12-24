package ovh.gabrielhuav.pow.features.map_exterior.ui.iso

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.atan2
import kotlin.math.PI
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ovh.gabrielhuav.pow.domain.models.campaign.mission3.Mission3
import ovh.gabrielhuav.pow.domain.models.campaign.side.SideMissions
import ovh.gabrielhuav.pow.domain.models.map.CarModel
import ovh.gabrielhuav.pow.domain.models.map.CarVariantRules
import ovh.gabrielhuav.pow.domain.models.map.WagonVariant
import ovh.gabrielhuav.pow.domain.models.map.NpcType
import ovh.gabrielhuav.pow.domain.models.map.isoScreenSector
import ovh.gabrielhuav.pow.domain.models.map.isoSpriteHeading
import ovh.gabrielhuav.pow.platform.assets.PowAssets
import ovh.gabrielhuav.pow.platform.imagen.decodificarReducido

// Arte isométrico de NPC, zombis, policía y vehículos (hojas cortadas con tools/slice_iso_actor.py).
// Los personajes cargan SOLO idle y caminar (4 cuadros x 5 direcciones) bajo demanda; los vehículos, sus 5 vistas.
// Paramédico, Prankedy y granaderos vienen en UNA hoja WebP por personaje (8 columnas x 5 filas, ver SHEET_SKINS).
// Ver README for IAS/MUNDO/04_MAP_EXTERIOR.md.

private const val SKIN_REDUCTION = 2
private const val VEHICLE_REDUCTION = 2
private const val MAX_RESIDENT_SKINS = 16
private const val MAX_RESIDENT_RUN_SKINS = 6
/** Las 11 skins de zombi caben todas: con el tope de correr (6) la pose de ataque se descargaba y recargaba en bucle. */
private const val MAX_RESIDENT_ATTACK_SKINS = 11
/** Un rastro sin verse más de esto (ms) se poda al llenarse la tabla. */
private const val TRACK_STALE_MS = 5_000L
private const val TRACK_CAPACITY = 600
private const val MOVE_EPSILON_METERS = 0.04
private const val METERS_PER_DEGREE = 111_320.0
private const val TRACK_IDLE_MS = 350L

/** Cuadros que se cargan por dirección: idle + 3 de caminar. */
internal const val SKIN_SLOTS = 4

/** Dirección de la fila de la hoja (S, SE, E, NE, N) para cada sector de pantalla (0 = N ... 7 = NW). */
private val SECTOR_ROW = ISO_SECTOR_ROW
private val DIRS = arrayOf("s", "se", "e", "ne", "n")
private val STEP_ORDER = intArrayOf(1, 2, 3, 2)

private val PERSON_SKINS = arrayOf(
    "NPC/Iso/student_red_jacket", "NPC/Iso/student_woman", "NPC/Iso/professor", "NPC/Iso/vendor",
    "NPC/Iso/woman_athlete", "NPC/Iso/woman_braids", "NPC/Iso/woman_glasses", "NPC/Iso/woman_lab", "NPC/Iso/woman_professor",
)
private val ZOMBIE_SKINS = arrayOf(
    "ZOMBIE/Iso/zombie_01_chamarra_roja", "ZOMBIE/Iso/zombie_02_turquesa", "ZOMBIE/Iso/zombie_03_polo",
    "ZOMBIE/Iso/zombie_04_bata_lila", "ZOMBIE/Iso/zombie_05_profesor", "ZOMBIE/Iso/zombie_06_guardia",
    "ZOMBIE/Iso/zombie_07_deportista", "ZOMBIE/Iso/zombie_08_vendedor", "ZOMBIE/Iso/zombie_09_profesora",
    "ZOMBIE/Iso/zombie_10_mantenimiento",
)
/** Prankedy ya convertido (Misión 3): fuera de [ZOMBIE_SKINS] para que no le toque a otro infectado. */
internal const val PRANKEDY_ZOMBIE_SKIN = "ZOMBIE/Iso/zombie_prankedy"
private const val COP_SKIN = "POLICE/Iso/police_officer"
// Skins añadidas sin quitar las anteriores (t22, arte provisional generado por código; ver tools/make_iso_derived_sheets.py):
// paramédico como peatón raro, granaderos como parte de la policía a pie y el gato del campus.
private const val PARAMEDIC_SKIN = "NPC/Iso/paramedico"
/** Exclusiva del personaje: no entra en el reparto de peatones. La dibuja [IsoWorldView] cuando Prankedy está en el mapa. */
internal const val PRANKEDY_SKIN = "NPC/Iso/prankedy"
private const val CAT_SKIN = "NPC/Iso/cat"
private val RIOT_COP_SKINS = arrayOf("POLICE/Iso/granadero_hombre", "POLICE/Iso/granadero_mujer")

/** Skins en una sola hoja `SPRITES/<skin>_sheet.webp`: fila = dirección (S..N), columna 0 idle, 1-3 caminar, 4-6 correr, 7 acción. */
private val SHEET_SKINS = setOf(PARAMEDIC_SKIN, PRANKEDY_SKIN, RIOT_COP_SKINS[0], RIOT_COP_SKINS[1], CAT_SKIN)
private const val SHEET_COLUMNS = 8
private const val SHEET_RUN_FIRST = 4

/** Cuadros de una hoja única: caminar (idle + 3) y correr (mismo índice, sin idle). */
private class SheetFrames(val walk: Array<ImageBitmap?>, val run: Array<ImageBitmap?>)

/** Vehículos isométricos: carpeta y largo en metros con el que se dibuja el lienzo (ancho del sprite). */
internal enum class IsoVehicle(val folder: String, val drawMeters: Float, val tintable: Boolean) {
    SEDAN("sedan", 5.2f, true),
    PICKUP("pickup", 5.6f, true),
    VAN("van", 5.8f, true),
    BUS("bus", 11.5f, true),
    BOX_TRUCK("box_truck", 7.8f, true),
    SEMI_TRACTOR("semi_tractor", 6.8f, true),
    POLICE("police", 5.2f, false),
}

/** Cinco vistas de un vehículo: N, NE, E, SE, S (las del oeste salen espejando). */
internal class IsoVehicleViews(val frames: Array<ImageBitmap?>, val bottoms: FloatArray = FloatArray(frames.size) { 1f })

/** Elige el sprite según el modelo del coche del juego; los camiones y el autobús se reparten por id. */
internal fun isoVehicleFor(type: NpcType?, model: CarModel, id: String): IsoVehicle = when {
    type == NpcType.POLICE_CAR -> IsoVehicle.POLICE
    model == CarModel.VAN -> IsoVehicle.VAN
    model == CarModel.SUV -> IsoVehicle.PICKUP
    id.isNotEmpty() && model == CarModel.WAGON -> when (CarVariantRules.wagonVariant(id)) {
        WagonVariant.BOX_TRUCK -> IsoVehicle.BOX_TRUCK
        WagonVariant.SEMI_TRACTOR -> IsoVehicle.SEMI_TRACTOR
        WagonVariant.BUS -> IsoVehicle.BUS
        WagonVariant.SEDAN -> IsoVehicle.SEDAN
    }
    else -> IsoVehicle.SEDAN
}

/** Carpeta de la skin de un personaje (estable por id) o null si el tipo no usa hojas. */
internal fun isoSkinFor(type: NpcType?, id: String): String? = when (type) {
    NpcType.PERSON -> personSkin(id)
    NpcType.ZOMBIE -> if (id == Mission3.PRANKEDY_ZOMBIE_ID) PRANKEDY_ZOMBIE_SKIN else ZOMBIE_SKINS[id.hashCode().mod(ZOMBIE_SKINS.size)]
    NpcType.POLICE_COP -> copSkin(id)
    NpcType.CAT -> CAT_SKIN
    else -> null
}

/** Peatón: 1 de cada 24 es paramédico, y el de la secundaria 1 siempre; el resto conserva el reparto de siempre por id. */
internal fun personSkin(id: String): String =
    if (id == SideMissions.S1_PARAMEDIC_ID || (id.hashCode() ushr 7).mod(24) == 0) PARAMEDIC_SKIN else PERSON_SKINS[id.hashCode().mod(PERSON_SKINS.size)]

/** Policía a pie: 1 de cada 3 es granadero (hombre o mujer); el resto, el oficial de siempre. En el cordón de la M3, todos granaderos. */
internal fun copSkin(id: String): String {
    if (id.startsWith(Mission3.GRANADERO_ID_PREFIX)) {
        val post = id.removePrefix(Mission3.GRANADERO_ID_PREFIX).toIntOrNull() ?: 0
        return RIOT_COP_SKINS[post.mod(RIOT_COP_SKINS.size)]
    }
    val h = (id.hashCode() ushr 5).mod(6)
    return if (h < 2) RIOT_COP_SKINS[h] else COP_SKIN
}

/** Última posición y sector de pantalla de un actor, para elegir dirección y animar sin que el modelo traiga rumbo. */
internal class IsoTrack {
    var lat = 0.0
    var lon = 0.0
    var sector = 4
    var movingUntilMs = 0L
    var anchorMs = 0L
    var lastSeenMs = 0L
    var speedMps = 0f
    /** Cuadro del ciclo (0..): avanza según la velocidad, sin saltos al cambiar de ritmo. */
    var phase = 0f
    /** Reacción a golpes (t90): última vida vista (-1 = ninguna), fin del destello y momento de la muerte (-1 = viva). */
    var lastHealth = -1f
    var hurtUntilMs = 0L
    var dyingSinceMs = -1L
}

internal class IsoActorArt(private val scope: CoroutineScope) {
    private val skins = LinkedHashMap<String, Array<ImageBitmap?>>()
    private val loading = HashSet<String>()
    private val tracks = HashMap<String, IsoTrack>()
    private val runSkins = LinkedHashMap<String, Array<ImageBitmap?>>()
    private val sheetRuns = HashMap<String, Array<ImageBitmap?>>()
    private val runLoading = HashSet<String>()
    private val attackSkins = LinkedHashMap<String, Array<ImageBitmap?>>()
    private val attackLoading = HashSet<String>()
    private val vehicles = HashMap<IsoVehicle, IsoVehicleViews>()
    private var vehiclesRequested = false

    /** Cuadros de una skin (20 = 5 direcciones x 4), o null mientras se cargan en segundo plano. */
    fun skinFrames(skin: String): Array<ImageBitmap?>? {
        skins[skin]?.let { return it }
        if (loading.add(skin)) {
            scope.launch {
                try {
                    val sheet = if (skin in SHEET_SKINS) withContext(Dispatchers.Default) { runCatching { loadSheet(skin) }.getOrNull() } else null
                    val frames = sheet?.walk ?: withContext(Dispatchers.Default) { loadSkin(skin) }
                    if (skins.size >= MAX_RESIDENT_SKINS) skins.remove(skins.keys.first { it != PRANKEDY_SKIN })?.let { sheetRuns.keys.retainAll(skins.keys) }
                    skins[skin] = frames
                    if (sheet != null) sheetRuns[skin] = sheet.run
                } finally {
                    loading.remove(skin)
                }
            }
        }
        return null
    }

    /** Cuadros de correr (mismo índice que [skinFrames], sin idle), cargados solo cuando alguien de esa skin corre. */
    private fun runFrames(skin: String): Array<ImageBitmap?>? {
        if (skin in SHEET_SKINS) return sheetRuns[skin]
        runSkins[skin]?.let { return it }
        if (runLoading.add(skin)) {
            scope.launch {
                try {
                    val frames = withContext(Dispatchers.Default) { loadRun(skin) }
                    if (runSkins.size >= MAX_RESIDENT_RUN_SKINS) runSkins.remove(runSkins.keys.first())
                    runSkins[skin] = frames
                } finally {
                    runLoading.remove(skin)
                }
            }
        }
        return null
    }

    /** Pose de ataque (carpeta Special: brazos al frente, boca abierta) de un zombi, cargada solo cuando alguien la necesita. */
    fun attackFrame(skin: String, t: IsoTrack): ImageBitmap? {
        if (!skin.startsWith(ZOMBIE_PREFIX)) return null
        attackSkins[skin]?.let { return it.getOrNull(SECTOR_ROW[t.sector]) }
        if (attackLoading.add(skin)) {
            scope.launch {
                try {
                    val frames = withContext(Dispatchers.Default) { loadAttack(skin) }
                    if (attackSkins.size >= MAX_RESIDENT_ATTACK_SKINS) attackSkins.remove(attackSkins.keys.first())
                    attackSkins[skin] = frames
                } finally {
                    attackLoading.remove(skin)
                }
            }
        }
        return null
    }

    /** Cuadro a dibujar de [skin] para el actor [t]: idle, caminar o correr según su velocidad real. */
    fun frame(skin: String, t: IsoTrack, nowMs: Long): ImageBitmap? {
        val walk = skinFrames(skin) ?: return null
        val moving = nowMs < t.movingUntilMs
        val step = STEP_ORDER[t.phase.toInt() and 3]
        val index = SECTOR_ROW[t.sector] * SKIN_SLOTS + if (moving) step else 0
        if (moving && IsoGait.isRunning(t.speedMps)) runFrames(skin)?.get(index)?.let { return it }
        return walk[index]
    }

    fun vehicleViews(vehicle: IsoVehicle): IsoVehicleViews? {
        if (!vehiclesRequested) {
            vehiclesRequested = true
            scope.launch {
                for (v in IsoVehicle.entries) {
                    // La lectura de píxeles (opaqueBottomFraction) también va fuera del hilo principal; un vehículo que falla no frena a los demás.
                    val views = withContext(Dispatchers.Default) {
                        runCatching {
                            val frames = loadVehicle(v)
                            IsoVehicleViews(frames, FloatArray(frames.size) { opaqueBottomFraction(frames[it]) })
                        }.getOrNull()
                    }
                    if (views != null) vehicles[v] = views
                }
            }
        }
        return vehicles[vehicle]
    }

    /** Anota la vida del actor: destello al bajar, y al morir lo deja quieto (reposo) y empieza su caída. */
    fun observe(t: IsoTrack, health: Float, dying: Boolean, nowMs: Long) {
        if (IsoHitRules.tookDamage(t.lastHealth, health)) t.hurtUntilMs = nowMs + IsoHitRules.HURT_FLASH_MS
        t.lastHealth = health
        if (dying || health <= 0f) {
            if (t.dyingSinceMs < 0L) t.dyingSinceMs = nowMs
            t.movingUntilMs = 0L
        } else {
            t.dyingSinceMs = -1L
        }
    }

    /** Actualiza el rumbo y el movimiento del actor desde su posición actual. */
    fun track(id: String, lat: Double, lon: Double, nowMs: Long): IsoTrack {
        var t = tracks[id]
        if (t == null) {
            if (tracks.size >= TRACK_CAPACITY) {
                // Poda los que ya no se ven; solo si todos siguen vivos se vacía la tabla (antes se vaciaba siempre y reiniciaba las animaciones).
                tracks.values.removeAll { nowMs - it.lastSeenMs > TRACK_STALE_MS }
                if (tracks.size >= TRACK_CAPACITY) tracks.clear()
            }
            t = IsoTrack().also { it.lat = lat; it.lon = lon; it.anchorMs = nowMs; it.lastSeenMs = nowMs }
            tracks[id] = t
            return t
        }
        val dt = (nowMs - t.lastSeenMs).coerceIn(0L, 100L)
        t.lastSeenMs = nowMs
        val north = (lat - t.lat) * METERS_PER_DEGREE
        val east = (lon - t.lon) * METERS_PER_DEGREE * cos(lat * PI / 180.0)
        val moved = hypot(north, east)
        if (moved >= MOVE_EPSILON_METERS) {
            t.movingUntilMs = nowMs + TRACK_IDLE_MS
            // Los empujones chicos (separación entre cuerpos) mueven el cuerpo, pero no giran al actor ni cuentan como velocidad.
            if (moved >= IsoGait.HEADING_MIN_METERS) {
                val headingDeg = (atan2(east, north) * 180.0 / PI + 360.0) % 360.0
                t.sector = isoScreenSector(isoSpriteHeading(headingDeg))
                val seconds = (nowMs - t.anchorMs) / 1000f
                if (seconds > 0f) t.speedMps = IsoGait.smooth(t.speedMps, (moved / seconds).toFloat())
                t.anchorMs = nowMs
                t.lat = lat
                t.lon = lon
            }
        } else if (nowMs >= t.movingUntilMs) {
            t.speedMps = 0f
            t.anchorMs = nowMs
        }
        if (nowMs < t.movingUntilMs) t.phase += dt / IsoGait.stepMs(t.speedMps.coerceAtLeast(1.0f))
        return t
    }

    companion object {
        /** Índice del cuadro: fila de dirección x SKIN_SLOTS + (0 = idle, 1..3 = caminar). */
        fun frameIndex(sector: Int, moving: Boolean, elapsedMs: Long): Int =
            SECTOR_ROW[sector] * SKIN_SLOTS + if (moving) STEP_ORDER[((elapsedMs / 130) % 4).toInt()] else 0

        fun mirrored(sector: Int): Boolean = sector >= 5
    }
}

private const val ZOMBIE_PREFIX = "ZOMBIE/"

private fun loadAttack(skin: String): Array<ImageBitmap?> = Array(DIRS.size) { d ->
    runCatching { decodificarReducido(PowAssets.bytes("SPRITES/$skin/Special/iso_${DIRS[d]}_s_1.webp"), SKIN_REDUCTION) }.getOrNull()
}

private fun loadSkin(skin: String): Array<ImageBitmap?> {
    val out = arrayOfNulls<ImageBitmap>(DIRS.size * SKIN_SLOTS)
    for (d in DIRS.indices) {
        for (slot in 0 until SKIN_SLOTS) {
            val path = if (slot == 0) "SPRITES/$skin/Idle/iso_${DIRS[d]}_i_1.webp"
            else "SPRITES/$skin/Walk/iso_${DIRS[d]}_w_$slot.webp"
            out[d * SKIN_SLOTS + slot] = runCatching { decodificarReducido(PowAssets.bytes(path), SKIN_REDUCTION) }.getOrNull()
        }
    }
    return out
}

/** Divide la hoja única de [skin] en celdas iguales (8 x 5) y las copia a bitmaps sueltos. */
private fun loadSheet(skin: String): SheetFrames? {
    val sheet = runCatching { decodificarReducido(PowAssets.bytes("SPRITES/${skin}_sheet.webp"), SKIN_REDUCTION) }.getOrNull()
        ?: return null
    val cw = sheet.width / SHEET_COLUMNS
    val ch = sheet.height / DIRS.size
    if (cw <= 0 || ch <= 0) return null
    val paint = Paint()
    fun cell(row: Int, col: Int): ImageBitmap {
        val out = ImageBitmap(cw, ch)
        Canvas(out).drawImageRect(sheet, IntOffset(col * cw, row * ch), IntSize(cw, ch), IntOffset.Zero, IntSize(cw, ch), paint)
        return out
    }
    val walk = arrayOfNulls<ImageBitmap>(DIRS.size * SKIN_SLOTS)
    val run = arrayOfNulls<ImageBitmap>(DIRS.size * SKIN_SLOTS)
    for (d in DIRS.indices) {
        for (slot in 0 until SKIN_SLOTS) {
            walk[d * SKIN_SLOTS + slot] = cell(d, slot)
            if (slot > 0) run[d * SKIN_SLOTS + slot] = cell(d, SHEET_RUN_FIRST + slot - 1)
        }
    }
    return SheetFrames(walk, run)
}

private fun loadRun(skin: String): Array<ImageBitmap?> {
    val out = arrayOfNulls<ImageBitmap>(DIRS.size * SKIN_SLOTS)
    for (d in DIRS.indices) {
        for (slot in 1 until SKIN_SLOTS) {
            out[d * SKIN_SLOTS + slot] = runCatching { decodificarReducido(PowAssets.bytes("SPRITES/$skin/Run/iso_${DIRS[d]}_r_$slot.webp"), SKIN_REDUCTION) }.getOrNull()
        }
    }
    return out
}

/** Fracción (0..1) de la altura del sprite donde está su última fila con píxeles visibles; 1 si no se puede leer. */
private fun opaqueBottomFraction(image: ImageBitmap?): Float {
    if (image == null || image.width <= 0 || image.height <= 0) return 1f
    val width = image.width
    val height = image.height
    val pixels = IntArray(width * height)
    runCatching { image.readPixels(pixels) }.getOrElse { return 1f }
    for (row in height - 1 downTo 0) {
        val base = row * width
        for (col in 0 until width) if ((pixels[base + col] ushr 24) > 40) return (row + 1f) / height
    }
    return 1f
}

private val VEHICLE_VIEW_NAMES = arrayOf("n", "ne", "e", "se", "s")

private fun loadVehicle(vehicle: IsoVehicle): Array<ImageBitmap?> = Array(VEHICLE_VIEW_NAMES.size) { i ->
    runCatching {
        decodificarReducido(PowAssets.bytes("SPRITES/VEHICLES/Iso/${vehicle.folder}/${VEHICLE_VIEW_NAMES[i]}.webp"), VEHICLE_REDUCTION)
    }.getOrNull()
}
