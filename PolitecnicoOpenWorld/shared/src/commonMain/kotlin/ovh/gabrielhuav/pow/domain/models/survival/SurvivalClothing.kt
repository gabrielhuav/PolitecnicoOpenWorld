package ovh.gabrielhuav.pow.domain.models.survival

// Ropa que se gasta (t25, pieza 2): el abrigo se desgasta a la intemperie con lluvia y con el frío de la noche; a 100 se rompe
// y deja de abrigar. Se remienda gastando una venda (tela). Reglas puras. Ver README for IAS/MUNDO/04_MAP_EXTERIOR.md.

object ClothingRules {
    const val MAX = 100.0
    /** Desgaste por segundo a la intemperie: con lluvia (unos 8 min de lluvia lo rompen) y con el frío de la noche. */
    const val WEAR_RAIN_PER_SECOND = 0.2
    const val WEAR_COLD_PER_SECOND = 0.05
    /** Cuánto desgaste quita un remiendo y cuántas vendas cuesta. */
    const val MEND_AMOUNT = 40.0
    const val MEND_BANDAGES = 1

    /** Desgaste tras [seconds]: solo sube si el abrigo está puesto y expuesto (lluvia pesa más que el frío nocturno). */
    fun wearStep(wear: Double, rainExposed: Boolean, coldExposed: Boolean, seconds: Double): Double {
        val rate = when {
            rainExposed -> WEAR_RAIN_PER_SECOND
            coldExposed -> WEAR_COLD_PER_SECOND
            else -> 0.0
        }
        return (wear + rate * seconds).coerceIn(0.0, MAX)
    }

    fun isWornOut(wear: Double): Boolean = wear >= MAX

    fun canMend(coat: Boolean, wear: Double, bandages: Int): Boolean = coat && wear > 0.0 && bandages >= MEND_BANDAGES

    fun mend(wear: Double): Double = (wear - MEND_AMOUNT).coerceAtLeast(0.0)

    fun sanitized(wear: Double): Double = if (wear.isNaN()) 0.0 else wear.coerceIn(0.0, MAX)

    // t98 (auditoría vs Zomboid): la ropa también defiende de las mordidas, como BiteDefense de PZ (chamarra de cuero 20-40 %).
    /** Defensa máxima del abrigo nuevo contra una mordida (fracción 0..1); baja con el desgaste. */
    const val BITE_DEFENSE = 0.4
    /** Desgaste que se come el abrigo cada vez que para una mordida. */
    const val BITE_WEAR = 3.0

    /** Fracción de la mordida que el abrigo detiene: 0 sin abrigo o roto; [BITE_DEFENSE] nuevo; lineal con el desgaste. */
    fun biteDefense(coat: Boolean, wear: Double): Double =
        if (!coat || isWornOut(wear)) 0.0 else BITE_DEFENSE * (1.0 - sanitized(wear) / MAX)

    /** Daño de la mordida tras la defensa. */
    fun biteDamage(damage: Float, defense: Double): Float = (damage * (1.0 - defense)).toFloat()

    fun woreOnBite(wear: Double, defense: Double): Double = if (defense > 0.0) (wear + BITE_WEAR).coerceAtMost(MAX) else wear

    // t98 ranuras: el torso es el abrigo de siempre; cabeza, manos y pies son prendas nuevas con su propio desgaste.
    /** Zona a la que llega una mordida. TORSO usa el abrigo ([Gear] guarda las otras tres). */
    enum class BiteZone { TORSO, CABEZA, MANOS, PIES }

    /** Zona de la mordida con una tirada 0..1: el torso recibe la mitad (como el reparto de golpes de Project Zomboid). */
    fun zoneOf(roll: Double): BiteZone = when {
        roll < 0.50 -> BiteZone.TORSO
        roll < 0.65 -> BiteZone.CABEZA
        roll < 0.85 -> BiteZone.MANOS
        else -> BiteZone.PIES
    }

    /** Defensa máxima de la prenda nueva de cada zona (el torso es [BITE_DEFENSE]). */
    fun maxDefense(zone: BiteZone): Double = when (zone) {
        BiteZone.TORSO -> BITE_DEFENSE
        BiteZone.CABEZA -> 0.6
        BiteZone.MANOS -> 0.5
        BiteZone.PIES -> 0.3
    }

    /** Defensa de la zona con lo que lleva puesto el jugador. */
    fun biteDefense(zone: BiteZone, coat: Boolean, coatWear: Double, gear: Gear): Double = when (zone) {
        BiteZone.TORSO -> biteDefense(coat, coatWear)
        else -> gear.defense(zone)
    }

    /** Estado de la ropa tras parar una mordida en [zone]: el desgaste sube (el torso lo lleva `coatWear`, que se trata aparte). */
    fun gearAfterBite(gear: Gear, zone: BiteZone): Gear = gear.worn(zone, BITE_WEAR)
}

/**
 * Prendas de cabeza, manos y pies (t98). Cada una guarda su desgaste 0..100; [ABSENT] = no la lleva. Una prenda rota (100) deja
 * de defender y se pierde. Va al final de `SurvivalSubState` y del guardado con valor por defecto.
 */
data class Gear(
    val head: Double = ABSENT,
    val hands: Double = ABSENT,
    val feet: Double = ABSENT,
) {
    fun wearOf(zone: ClothingRules.BiteZone): Double = when (zone) {
        ClothingRules.BiteZone.CABEZA -> head
        ClothingRules.BiteZone.MANOS -> hands
        ClothingRules.BiteZone.PIES -> feet
        ClothingRules.BiteZone.TORSO -> ABSENT
    }

    fun has(zone: ClothingRules.BiteZone): Boolean = wearOf(zone) != ABSENT

    /** Defensa de la prenda de [zone]: máxima nueva, lineal con el desgaste, 0 sin ella. */
    fun defense(zone: ClothingRules.BiteZone): Double {
        val wear = wearOf(zone)
        return if (wear == ABSENT) 0.0 else ClothingRules.maxDefense(zone) * (1.0 - ClothingRules.sanitized(wear) / ClothingRules.MAX)
    }

    fun with(zone: ClothingRules.BiteZone, wear: Double): Gear = when (zone) {
        ClothingRules.BiteZone.CABEZA -> copy(head = wear)
        ClothingRules.BiteZone.MANOS -> copy(hands = wear)
        ClothingRules.BiteZone.PIES -> copy(feet = wear)
        ClothingRules.BiteZone.TORSO -> this
    }

    /** Suma desgaste a la prenda de [zone] si la lleva; al llegar a 100 se rompe y se pierde. */
    fun worn(zone: ClothingRules.BiteZone, amount: Double): Gear {
        if (!has(zone)) return this
        val next = wearOf(zone) + amount
        return with(zone, if (next >= ClothingRules.MAX) ABSENT else next)
    }

    fun sanitized(): Gear = Gear(clean(head), clean(hands), clean(feet))

    val count: Int get() = listOf(head, hands, feet).count { it != ABSENT }

    companion object {
        const val ABSENT = -1.0

        /** Para el guardado: 0 = no la lleva; si la lleva, desgaste + 1 (un guardado viejo trae 0, o sea sin prendas). */
        fun encode(wear: Double): Double = if (wear == ABSENT) 0.0 else wear + 1.0
        fun decode(saved: Double): Double = if (saved.isNaN() || saved <= 0.0) ABSENT else saved - 1.0
        private fun clean(wear: Double): Double = if (wear.isNaN() || wear < 0.0) ABSENT else wear.coerceAtMost(ClothingRules.MAX - 1.0)

        /** Pieza que se encuentra con una tirada 0..99; null = nada. */
        const val FIND_PERCENT = 6
        fun foundZone(roll: Int): ClothingRules.BiteZone = when {
            roll < 34 -> ClothingRules.BiteZone.CABEZA
            roll < 67 -> ClothingRules.BiteZone.MANOS
            else -> ClothingRules.BiteZone.PIES
        }
    }
}
