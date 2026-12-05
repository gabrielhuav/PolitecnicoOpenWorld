package ovh.gabrielhuav.pow.domain.models.survival

// Mochila equipable (t96, auditoría vs Zomboid): sin mochila se carga lo que cabe en las manos; con una se amplía la
// capacidad y se aligera lo que va dentro (PZ: capacidad 6-28 y reducción de peso 50-85 %). Reglas puras: el estado
// (qué mochila lleva el jugador) vive en el SurvivalManager y se guarda por nombre. Valores nuevos SOLO AL FINAL.

enum class BackpackKind { NINGUNA, ESCOLAR, DEPORTIVA, EXCURSION }

/** [capacityBonus] se suma al peso máximo base; [weightReduction] (0..1) es la fracción del peso que NO se siente al caminar. */
data class BackpackSpec(val kind: BackpackKind, val capacityBonus: Double, val weightReduction: Double)

object BackpackRules {
    private val specs = mapOf(
        BackpackKind.NINGUNA to BackpackSpec(BackpackKind.NINGUNA, 0.0, 0.0),
        BackpackKind.ESCOLAR to BackpackSpec(BackpackKind.ESCOLAR, 6.0, 0.40),
        BackpackKind.DEPORTIVA to BackpackSpec(BackpackKind.DEPORTIVA, 10.0, 0.55),
        BackpackKind.EXCURSION to BackpackSpec(BackpackKind.EXCURSION, 16.0, 0.70),
    )

    fun spec(kind: BackpackKind): BackpackSpec = specs.getValue(kind)

    /** Lee una mochila guardada por nombre; lo desconocido o ausente es «sin mochila». */
    fun fromName(name: String?): BackpackKind = BackpackKind.entries.firstOrNull { it.name == name } ?: BackpackKind.NINGUNA

    /** Peso máximo que se puede cargar con esta mochila. */
    fun maxWeight(baseMaxWeight: Double, kind: BackpackKind): Double = baseMaxWeight + spec(kind).capacityBonus

    /** Peso que se siente al caminar: la mochila aligera lo que lleva dentro. */
    fun feltWeight(rawWeight: Double, kind: BackpackKind): Double = rawWeight * (1.0 - spec(kind).weightReduction)

    /** ¿Cabe `extra` más con esta mochila? */
    fun fits(rawWeight: Double, extra: Double, baseMaxWeight: Double, kind: BackpackKind): Boolean =
        rawWeight + extra <= maxWeight(baseMaxWeight, kind)

    /** Probabilidad (%) de encontrar una mochila al registrar un contenedor. */
    const val FIND_PERCENT = 6

    /** Qué mochila aparece con un dado 0..99: la escolar es la común, la de excursión la rara. */
    fun foundKind(roll: Int): BackpackKind = when {
        roll < 60 -> BackpackKind.ESCOLAR
        roll < 90 -> BackpackKind.DEPORTIVA
        else -> BackpackKind.EXCURSION
    }

    /** Una mochila mejor reemplaza a la que ya se lleva; una igual o peor no. */
    fun isUpgrade(current: BackpackKind, found: BackpackKind): Boolean =
        spec(found).capacityBonus > spec(current).capacityBonus
}
