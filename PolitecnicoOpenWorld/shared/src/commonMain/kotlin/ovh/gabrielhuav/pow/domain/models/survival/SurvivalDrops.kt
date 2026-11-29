package ovh.gabrielhuav.pow.domain.models.survival

// Objetos caídos (t95, auditoría vs Zomboid): lo que suelta un cadáver y lo que el jugador deja en el suelo. Son `LootPoint`
// temporales de los tipos de siempre; esto solo decide qué cae y cuánto dura. Reglas puras. Ver README for IAS/MUNDO/04_MAP_EXTERIOR.md.

object DropRules {
    /** Probabilidad (%) de que un cadáver deje algo. */
    const val CORPSE_DROP_PERCENT = 30

    /** Un objeto caído se queda en el suelo este tiempo (ms). */
    const val LIFETIME_MS = 600_000L

    /** Objetos caídos recordados a la vez (el más viejo se pierde). */
    const val MAX_DROPS = 12

    /** Las armas caídas llevan su tipo en la variante: [WEAPON_VARIANT_BASE] + el orden en `WeaponKind` (las del mapa usan 0..9). */
    const val WEAPON_VARIANT_BASE = 100

    data class CorpseDrop(val kind: LootKind, val variant: Int)

    /** Qué deja el cadáver con esta semilla (estable): nada la mayoría de las veces; vendas, balas o comida el resto. */
    fun corpseDrop(seed: Int): CorpseDrop? {
        val mixed = seed * -1640531527
        val h = (mixed xor (mixed ushr 15)) and 0x7fffffff
        if (h % 100 >= CORPSE_DROP_PERCENT) return null
        return when ((h / 100) % 10) {
            0, 1, 2, 3 -> CorpseDrop(LootKind.VENDA, 0)
            4, 5 -> CorpseDrop(LootKind.MUNICION, (h / 1000) % 10)
            6, 7 -> CorpseDrop(LootKind.PIZZA, 0)
            8 -> CorpseDrop(LootKind.REFRESCO, 0)
            else -> CorpseDrop(LootKind.SUERO, 0)
        }
    }

    fun weaponVariant(weapon: WeaponKind): Int = WEAPON_VARIANT_BASE + weapon.ordinal

    /** El arma exacta de un arma caída (variante >= [WEAPON_VARIANT_BASE]); null si es un punto de armas del mapa. */
    fun weaponOf(kind: LootKind, variant: Int): WeaponKind? =
        if ((kind == LootKind.ARMA_BLANCA || kind == LootKind.ARMA_FUEGO) && variant >= WEAPON_VARIANT_BASE) WeaponKind.entries.getOrNull(variant - WEAPON_VARIANT_BASE) else null

    fun isExpired(nowMs: Long, expiresAtMs: Long): Boolean = nowMs >= expiresAtMs
}
