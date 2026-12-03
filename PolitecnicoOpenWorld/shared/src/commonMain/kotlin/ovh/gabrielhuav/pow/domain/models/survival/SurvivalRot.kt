package ovh.gabrielhuav.pow.domain.models.survival

// Comida cruda que se pudre (t25, tanda 4): la pescada o cosechada se echa a perder si la llevas mucho tiempo sin cocinarla. Un solo
// reloj para toda la mochila (no hay marca de tiempo por pieza): cada vez que cumple se pudre UNA pieza. La habilidad de Cocina lo
// retrasa. No se guarda. Reglas puras. Ver README for IAS/MUNDO/04_MAP_EXTERIOR.md.

object RotRules {
    /** Tiempo que aguanta una pieza cruda sin pudrirse (ms de supervivencia activa). */
    const val SPOIL_MS = 8L * 60L * 1000L
    /** Cada nivel de Cocina alarga ese tiempo en este porcentaje. */
    const val PER_COOK_LEVEL = 0.15

    fun spoilMs(cookLevel: Int): Long = (SPOIL_MS * (1.0 + PER_COOK_LEVEL * cookLevel.coerceIn(0, SkillRules.MAX_LEVEL))).toLong()

    /** Reloj tras [deltaMs]: solo corre con comida cruda en la mochila; sin ella vuelve a 0. */
    fun age(ageMs: Long, hasRaw: Boolean, deltaMs: Long): Long = if (hasRaw) ageMs + deltaMs.coerceAtLeast(0L) else 0L

    fun rots(ageMs: Long, cookLevel: Int): Boolean = ageMs >= spoilMs(cookLevel)
}
