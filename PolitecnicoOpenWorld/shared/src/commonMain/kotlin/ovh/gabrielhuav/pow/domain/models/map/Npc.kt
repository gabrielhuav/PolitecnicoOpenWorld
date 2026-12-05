package ovh.gabrielhuav.pow.domain.models.map

import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * Catálogo de modelos de vehículo. Cada entrada = UN set de assets de sprites top-down.
 *
 * CÓMO AÑADIR UN VEHÍCULO NUEVO (forma sencilla, sin tocar nada más):
 *  1) Pon sus frames de rotación en `assets/SPRITES/VEHICLES/<dirName>/` nombrados
 *     `<prefix>000.webp` .. `<prefix>0NN.webp` (NN = frameCount-1, índice a 3 dígitos).
 *  2) Añade UNA línea aquí con su `dirName`/`prefix` (y `frameCount`/`tintable` si difieren
 *     de los valores por defecto).
 *  Listo: el modelo aparece AUTOMÁTICAMENTE en el tráfico (`CarModel.entries.random()`),
 *  en el estacionamiento del lobby (`ParkedCarsLayer`) y donde se itere el enum.
 *
 *  ⚠️ El NOMBRE del enum es el id que viaja por la red (`CarModel.valueOf`) y en el guardado:
 *  puedes AÑADIR entradas libremente, pero NO renombres/elimines las existentes (rompería
 *  partidas guardadas y la compatibilidad multijugador con clientes viejos).
 *
 *  - [dirName]/[prefix]: carpeta y prefijo de archivo del asset.
 *  - [frameCount]: nº de frames de rotación (default 48 = uno cada 7.5°).
 *  - [tintable]: true = base BLANCA repintable por color (palette swap en `VehicleSpriteManager`);
 *    false = el asset YA trae su color y se dibuja tal cual (ignora `carColor`).
 */
enum class CarModel(
    val dirName: String,
    val prefix: String,
    val frameCount: Int = 48,
    val tintable: Boolean = true,
    /** Cuerpo sólido, calibrado un poco dentro del contorno pintado del sprite (caja de [CAR_BOX_METERS], ver WorldScale.kt). */
    val collisionDimensions: VehicleDimensions,
) {
    SEDAN("WHITE_SEDAN", "White_SEDAN_CLEAN_All_", collisionDimensions = VehicleDimensions(4.8, 2.0)),
    SPORT("WHITE_SPORT", "White_SPORT_CLEAN_All_", collisionDimensions = VehicleDimensions(4.8, 2.0)),
    SUPERCAR("WHITE_SUPERCAR", "White_SUPERCAR_CLEAN_All_", collisionDimensions = VehicleDimensions(4.9, 2.1)),
    SUV("WHITE_SUV", "White_SUV_CLEAN_All_", collisionDimensions = VehicleDimensions(5.2, 2.2)),
    VAN("WHITE_VAN", "White_VAN_CLEAN_All_", collisionDimensions = VehicleDimensions(5.4, 2.25)),
    WAGON("WHITE_WAGON", "White_WAGON_CLEAN_All_", collisionDimensions = VehicleDimensions(4.9, 2.1))
    // Ejemplos para sumar a futuro (descomenta cuando subas el asset):
    // , PICKUP("WHITE_PICKUP", "White_PICKUP_CLEAN_All_")          // tintable, 48 frames
    // , TAXI("TAXI_CDMX", "taxi_", frameCount = 36, tintable = false) // pre-coloreado, 36 frames
}

enum class NpcNavState {
    MACRO_OSM,      // Usa calles reales
    MICRO_LANDMARK, // Usa el dibujo del asset
    PARKED          // Detenido en un cajón de estacionamiento
}

/** Los tipos con carrocería usan el collider rectangular de su [CarModel]. */
fun NpcType.usesVehicleFootprint(): Boolean = this == NpcType.CAR || this == NpcType.POLICE_CAR

// PERSONALIDAD del NPC (asignada al spawn, peso aleatorio). Un único campo que
// decide CÓMO reacciona ante el jugador (robo de coche, golpes). Casi gratis en CPU.
//  - PASSIVE: no reacciona (la mayoría).
//  - COWARD: huye (entra en estado de miedo) al ser provocado.
//  - AGGRESSIVE: contraataca (entra en estado de embestida hacia el jugador).
enum class NpcTrait { PASSIVE, COWARD, AGGRESSIVE }

// ROL del zombi (modo apocalipsis global). Bajo costo: solo cambia color (palette swap),
// velocidad, vida y comportamiento sobre el MISMO asset z_walk.
//  - NORMAL:  zombi estándar.
//  - RUNNER:  "El Corredor" — tinte rojizo, más rápido, menos vida (estudiante a clase).
//  - TANK:    "El Tanque" — tinte verdoso oscuro, más lento, más vida (3-4 golpes), más grande.
//  - SCOUT:   "El Explorador" — tinte amarillento, NO ataca; corre al humano más cercano,
//             grita (burbuja) y huye en dirección opuesta: alarma viviente de horda.
enum class ZombieRole { NORMAL, RUNNER, TANK, SCOUT }

data class Npc(
    /**
     * ⚠️ Era `java.util.UUID.randomUUID()`, que no existe en Kotlin/Native. `Uuid.random()` da el
     * MISMO formato de texto (8-4-4-4-12 en minúsculas), así que nada que compare o serialice este
     * id nota el cambio. Es un id de sesión: los NPC se generan al vuelo y no se guardan.
     */
    val id: String = nuevoIdDeNpc(),
    val type: NpcType,
    var location: GeoPoint,
    var rotationAngle: Float = 0f,
    val speed: Double,
    val currentWay: MapWay? = null,
    var targetNodeIndex: Int = 0,
    var moveDirection: Int = 1,
    val carColor: Int = 0xFFFFFFFF.toInt(),
    val carModel: CarModel = CarModel.SEDAN,
    val isRemote: Boolean = false, // Indica si el servidor nos mandó este NPC
    val ownerId: String? = null,    // El ID del jugador que controla la IA de este NPC


    var isMoving: Boolean = false,
    var facingRight: Boolean = true,
    var visualConfig: CharacterVisualConfig? = null, // Nullable para que no exploten los autos
    val displayName: String? = null,
    val isFirstTimeBoarded: Boolean = true,
    val health: Float = 100f,
    val isDying: Boolean = false,

    // ─── ROL DE ZOMBI (apocalipsis global) ───────────────────────────────────
    val zombieRole: ZombieRole = ZombieRole.NORMAL,
    val maxHealth: Float = 100f,        // para la barra de vida proporcional por rol
    val screamUntil: Long = 0L,         // SCOUT: mientras now < screamUntil muestra la burbuja de grito

    // Sprite premade OPCIONAL para ESTE zombi (carpeta en assets con z_walk_1..9.webp). null = usa
    // el genérico SPRITES/ZOMBIE + tinte por rol. Lo fijan conversiones de HISTORIA con arte propio
    // (p. ej. "SPRITES/ZOMBIE/ESTUDIANTE" en el brote de la Misión 2; "SPRITES/ZOMBIE/PRANKEDY" si
    // convierten a Prankedy). Al estar fijado se IGNORA el tinte por rol (el arte ya trae su color).
    // Cosmético/local: los NPCs de historia no viajan por red, así que NO se serializa.
    val zombieSpriteSet: String? = null,

    // ─── ESQUIVE estilo Midnight Club (peatón se aparta del coche) ────────────
    // Mientras now < dodgeUntil, el peatón se mueve hacia (dodgeDirLat, dodgeDirLon) — un sidestep
    // ANIMADO (no un teletransporte). Lo dispara el Host (runOverNpcs) y lo anima moveNpc.
    val dodgeUntil: Long = 0L,
    val dodgeDirLat: Double = 0.0,
    val dodgeDirLon: Double = 0.0,
    // TAMBALEO: mientras now < staggerUntil el zombi golpeado no avanza ni muerde (MeleeRules.STAGGER_MS).
    val staggerUntil: Long = 0L,
    // DERRIBO: mientras now < downedUntil el zombi está en el suelo (quieto, sin morder) y el golpe lo pisotea.
    val downedUntil: Long = 0L,

    // Navegación por landmarks / vías locales (rama de navegación):
    val navState: NpcNavState = NpcNavState.MACRO_OSM,
    val currentLocalWay: ovh.gabrielhuav.pow.domain.models.ai.LocalWay? = null,
    val currentLandmark: Landmark? = null,

    // ─── Estado transitorio de IA (vive SOLO en el host que simula; NO se serializa
    //     en MultiplayerNpc). El comportamiento se manifiesta como movimiento/rotación,
    //     así que los demás clientes lo ven sin cambiar el formato del cable.) ───
    // MIEDO AL COMBATE: mientras now < fearUntil el NPC huye (acelera y se aleja
    // del punto fearFrom). Se activa al ver un PLAYER_DAMAGE o un ataque cercano.
    val fearUntil: Long = 0L,
    val fearFromLat: Double = 0.0,
    val fearFromLon: Double = 0.0,
    // CHARLAS: mientras now < chatUntil el peatón se detiene mirando a su pareja.
    val chatUntil: Long = 0L,
    val chatCooldownUntil: Long = 0L,
    val chatPartnerId: String? = null,

    // PERSONALIDAD + EMBESTIDA (transitorio, solo en el host; NO se serializa):
    //  - trait: personalidad fija asignada al spawn.
    //  - aggroUntil: mientras now < aggroUntil el NPC (AGGRESSIVE) persigue al
    //    jugador en línea recta y le hace daño por contacto.
    val trait: NpcTrait = NpcTrait.PASSIVE,
    val aggroUntil: Long = 0L,

    // ─── POLICÍA (transitorio, lo simula el dueño del nivel de búsqueda) ──────
    //  - policeDisembarked: la patrulla ya llegó y soltó a los policías (se queda
    //    detenida). Los POLICE_COP nacen con este flag en true.
    //  - policeCanShoot: a 2+ estrellas los policías pueden dispararte.
    val policeDisembarked: Boolean = false,
    val policeCanShoot: Boolean = false,
    // Id de la patrulla a la que pertenece este policía (para volver a subirse a ella).
    val policeCarId: String? = null,
    // El policía va corriendo de regreso a su patrulla (porque te subiste a un coche).
    val policeReturning: Boolean = false,

    // Mientras now < callingUntil, el NPC muestra un 📞 (está "llamando a la policía"),
    // p. ej. el conductor al que le robaste el coche.
    val callingUntil: Long = 0L,

    // Mientras now < talkingUntil, el NPC muestra una burbuja ❓/💬 (está "platicando/reaccionando").
    // Lo usan los policías del REMATE de la Misión 2 cuando Prankedy se les escapa a la ESCOM.
    val talkingUntil: Long = 0L,

    // ─── TRÁFICO REALISTA (compromiso de intersección + variación de velocidad) ──
    // Compromiso de intersección: evita que el NPC "tiemble" decidiendo en cada tick.
    // Una vez que elige una salida en una bifurcación, se compromete a esa vía
    // durante commitmentTicks ticks, sin re-evaluar conexiones.
    val committedWayId: Long = -1L,
    val commitmentTicks: Int = 0,
    // Variación de velocidad: cada auto tiene un multiplicador aleatorio (0.8–1.2)
    // para que no todos viajen exactamente a la misma velocidad.
    val speedVariation: Float = 1.0f,

    // ─── SKIN DE PATRULLA en un coche tipo CAR ────────────────────────────────
    // true = aunque su `type` sea CAR (para que la IA lo conduzca como tráfico
    // normal y NO lo despawnee), se dibuja con el asset de patrulla. Lo activa el
    // coche que queda al BAJARTE de una patrulla robada, para que siga viéndose
    // como patrulla. Cosmético/local (no se serializa en MultiplayerNpc).
    val isPoliceSkin: Boolean = false
)
/** Id de sesión para un NPC. Multiplataforma: `java.util.UUID` no existe en Kotlin/Native. */
@OptIn(ExperimentalUuidApi::class)
internal fun nuevoIdDeNpc(): String = Uuid.random().toString()
