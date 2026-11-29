package ovh.gabrielhuav.pow.domain.models.survival

// Alcances cuerpo a cuerpo (t93, auditoría vs Zomboid): ~2-3 m (antes 8-10 m; en PZ el bate llega a 1,25 casillas).
// Armas y munición del modo supervivencia (t01): catálogo, arsenal del jugador y reglas puras. Las armas cuerpo a
// cuerpo se desgastan; las de fuego gastan munición y hacen ruido de disparo. Ver README for IAS/MUNDO/04_MAP_EXTERIOR.md.

/** Los valores nuevos van AL FINAL (se guardan por nombre). */
// Los valores nuevos van AL FINAL: el arma se guarda por nombre (partidas y red).
enum class WeaponKind { PUNOS, PALO, BATE, CUCHILLO, PISTOLA, ESCOPETA, PALO_CLAVOS, MARTILLO, PALANCA, HACHA, MACHETE, SARTEN }

enum class AmmoKind { BALAS, CARTUCHOS }

data class WeaponSpec(
    val kind: WeaponKind,
    val damage: Float,
    val rangeMeters: Double,
    val cooldownMs: Long,
    /** null = cuerpo a cuerpo. */
    val ammo: AmmoKind?,
    /** Usos antes de romperse; 0 = no se desgasta. */
    val durability: Int,
    /** Probabilidad de golpe crítico (PZ 10-40 %): daño x[WeaponRules.CRIT_FACTOR]. */
    val critChance: Double = 0.0,
    /** Blancos que alcanza un golpe cuerpo a cuerpo (PZ MaxHitCount 1-3); las armas de fuego pegan a uno. */
    val maxTargets: Int = 1,
) {
    val isFirearm: Boolean get() = ammo != null
}

object WeaponCatalog {
    private val specs = mapOf(
        WeaponKind.PUNOS to WeaponSpec(WeaponKind.PUNOS, 15f, 2.5, 1200L, null, 0, critChance = 0.05),
        WeaponKind.PALO to WeaponSpec(WeaponKind.PALO, 25f, 2.8, 1100L, null, 18, critChance = 0.10),
        WeaponKind.BATE to WeaponSpec(WeaponKind.BATE, 40f, 3.0, 1300L, null, 30, critChance = 0.15, maxTargets = 2),
        WeaponKind.CUCHILLO to WeaponSpec(WeaponKind.CUCHILLO, 30f, 2.2, 800L, null, 24, critChance = 0.25),
        WeaponKind.PISTOLA to WeaponSpec(WeaponKind.PISTOLA, 35f, 28.0, 700L, AmmoKind.BALAS, 0),
        WeaponKind.ESCOPETA to WeaponSpec(WeaponKind.ESCOPETA, 80f, 16.0, 1500L, AmmoKind.CARTUCHOS, 0),
        WeaponKind.PALO_CLAVOS to WeaponSpec(WeaponKind.PALO_CLAVOS, 35f, 2.8, 1100L, null, 22, critChance = 0.15),
        // t97: herramientas y armas nuevas (arte propio; sin assets de PZ). Hacha y machete cortan, el resto es contundente.
        WeaponKind.MARTILLO to WeaponSpec(WeaponKind.MARTILLO, 28f, 2.4, 1000L, null, 40, critChance = 0.10),
        WeaponKind.PALANCA to WeaponSpec(WeaponKind.PALANCA, 32f, 2.6, 1000L, null, 50, critChance = 0.20, maxTargets = 2),
        WeaponKind.HACHA to WeaponSpec(WeaponKind.HACHA, 55f, 2.8, 1500L, null, 35, critChance = 0.30, maxTargets = 2),
        WeaponKind.MACHETE to WeaponSpec(WeaponKind.MACHETE, 42f, 2.6, 900L, null, 30, critChance = 0.30, maxTargets = 2),
        WeaponKind.SARTEN to WeaponSpec(WeaponKind.SARTEN, 22f, 2.2, 900L, null, 40, critChance = 0.10),
    )

    fun of(kind: WeaponKind): WeaponSpec = specs.getValue(kind)
}

/** Arma guardada: [uses] = usos que le quedan (solo importa en las que se desgastan). */
data class OwnedWeapon(val kind: WeaponKind, val uses: Int)

/** Lo que carga el jugador. Los puños siempre están disponibles y no se guardan en [weapons]. */
data class SurvivalArsenal(
    val weapons: List<OwnedWeapon> = emptyList(),
    val equipped: WeaponKind = WeaponKind.PUNOS,
    val balas: Int = 0,
    val cartuchos: Int = 0,
) {
    fun ammoOf(kind: AmmoKind): Int = if (kind == AmmoKind.BALAS) balas else cartuchos
    fun has(kind: WeaponKind): Boolean = kind == WeaponKind.PUNOS || weapons.any { it.kind == kind }
}

enum class ShotOutcome { OK, NO_AMMO, BROKE }

data class ShotResult(val arsenal: SurvivalArsenal, val outcome: ShotOutcome)

object WeaponRules {
    const val MAX_AMMO = 60

    /** Multiplicador del daño de un golpe crítico. */
    const val CRIT_FACTOR = 2f

    /** ¿Un tiro de dado `roll` (0..1) es crítico con esta arma? */
    fun isCrit(spec: WeaponSpec, roll: Double): Boolean = roll < spec.critChance

    /** Blancos de un golpe: las armas de fuego pegan a uno; las cuerpo a cuerpo, lo que diga su ficha. */
    fun targetsPerSwing(spec: WeaponSpec): Int = if (spec.isFirearm) 1 else spec.maxTargets.coerceAtLeast(1)
    const val METERS_PER_DEGREE = 111_320.0

    fun active(arsenal: SurvivalArsenal): WeaponSpec = WeaponCatalog.of(arsenal.equipped)

    /** Rango del arma en grados (como el resto del combate del mundo libre). */
    fun rangeDegrees(spec: WeaponSpec): Double = spec.rangeMeters / METERS_PER_DEGREE

    /** Recoge un arma; si ya se tenía, solo repone sus usos. Equipa la nueva si se estaba con los puños. */
    fun pickUp(arsenal: SurvivalArsenal, kind: WeaponKind): SurvivalArsenal {
        if (kind == WeaponKind.PUNOS) return arsenal
        val uses = WeaponCatalog.of(kind).durability
        val owned = arsenal.weapons.firstOrNull { it.kind == kind }
        val weapons = if (owned == null) arsenal.weapons + OwnedWeapon(kind, uses)
        else arsenal.weapons.map { if (it.kind == kind) it.copy(uses = uses) else it }
        val equipped = if (arsenal.equipped == WeaponKind.PUNOS) kind else arsenal.equipped
        return arsenal.copy(weapons = weapons, equipped = equipped)
    }

    fun addAmmo(arsenal: SurvivalArsenal, kind: AmmoKind, count: Int): SurvivalArsenal = when (kind) {
        AmmoKind.BALAS -> arsenal.copy(balas = (arsenal.balas + count).coerceIn(0, MAX_AMMO))
        AmmoKind.CARTUCHOS -> arsenal.copy(cartuchos = (arsenal.cartuchos + count).coerceIn(0, MAX_AMMO))
    }

    /** Equipa un arma que se tiene; null si no está en el arsenal. */
    fun equip(arsenal: SurvivalArsenal, kind: WeaponKind): SurvivalArsenal? =
        if (arsenal.has(kind)) arsenal.copy(equipped = kind) else null

    /** Siguiente arma del ciclo (puños → armas en el orden recogido → puños). */
    fun next(arsenal: SurvivalArsenal): SurvivalArsenal {
        val order = listOf(WeaponKind.PUNOS) + arsenal.weapons.map { it.kind }
        val index = order.indexOf(arsenal.equipped).coerceAtLeast(0)
        return arsenal.copy(equipped = order[(index + 1) % order.size])
    }

    /** ¿Se puede atacar con el arma equipada? (las de fuego piden munición). */
    fun canUse(arsenal: SurvivalArsenal): Boolean {
        val ammo = active(arsenal).ammo ?: return true
        return arsenal.ammoOf(ammo) > 0
    }

    /** Gasta un uso: una bala/cartucho en las de fuego, un uso de desgaste en las blancas (se rompen al llegar a 0). */
    fun consumeShot(arsenal: SurvivalArsenal): ShotResult {
        val spec = active(arsenal)
        val ammo = spec.ammo
        if (ammo != null) {
            if (arsenal.ammoOf(ammo) <= 0) return ShotResult(arsenal, ShotOutcome.NO_AMMO)
            return ShotResult(addAmmo(arsenal, ammo, -1), ShotOutcome.OK)
        }
        if (spec.durability <= 0) return ShotResult(arsenal, ShotOutcome.OK)
        val owned = arsenal.weapons.firstOrNull { it.kind == spec.kind } ?: return ShotResult(arsenal, ShotOutcome.OK)
        if (owned.uses > 1) {
            val weapons = arsenal.weapons.map { if (it.kind == spec.kind) it.copy(uses = it.uses - 1) else it }
            return ShotResult(arsenal.copy(weapons = weapons), ShotOutcome.OK)
        }
        val weapons = arsenal.weapons.filterNot { it.kind == spec.kind }
        return ShotResult(arsenal.copy(weapons = weapons, equipped = WeaponKind.PUNOS), ShotOutcome.BROKE)
    }

    /** `PALO:12;PISTOLA:0` — vacío si no hay armas. */
    fun encode(weapons: List<OwnedWeapon>): String = weapons.joinToString(";") { "${it.kind.name}:${it.uses}" }

    /** Tolerante: ignora entradas desconocidas o dañadas y las repetidas. */
    fun decode(text: String): List<OwnedWeapon> {
        if (text.isBlank()) return emptyList()
        val out = ArrayList<OwnedWeapon>()
        for (part in text.split(';')) {
            val pieces = part.split(':')
            val kind = WeaponKind.entries.firstOrNull { it.name == pieces.getOrNull(0) } ?: continue
            if (kind == WeaponKind.PUNOS || out.any { it.kind == kind }) continue
            val max = WeaponCatalog.of(kind).durability
            val uses = (pieces.getOrNull(1)?.toIntOrNull() ?: max).coerceIn(if (max > 0) 1 else 0, maxOf(max, 0))
            out.add(OwnedWeapon(kind, uses))
        }
        return out
    }

    /** Un guardado viejo o editado a mano dentro de rango. */
    fun sanitized(arsenal: SurvivalArsenal): SurvivalArsenal {
        val weapons = decode(encode(arsenal.weapons))
        val equipped = if (arsenal.equipped == WeaponKind.PUNOS || weapons.any { it.kind == arsenal.equipped }) arsenal.equipped else WeaponKind.PUNOS
        return SurvivalArsenal(weapons, equipped, arsenal.balas.coerceIn(0, MAX_AMMO), arsenal.cartuchos.coerceIn(0, MAX_AMMO))
    }
}
