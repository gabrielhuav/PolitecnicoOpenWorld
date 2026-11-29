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
}
