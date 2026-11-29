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

    /** Lo que se puede soltar desde el inventario (t99): vendas, pizza y refresco; el resto de la mochila no tiene punto de botín equivalente. */
    fun canDropFromPack(pack: SurvivalPack, kind: LootKind): Boolean = when (kind) {
        LootKind.VENDA -> pack.vendas > 0
        LootKind.PIZZA -> pack.pizza > 0
        LootKind.REFRESCO -> pack.refresco > 0
        else -> false
    }

    /** La mochila sin una unidad de [kind]; null si no hay o no se puede soltar. */
    fun dropFromPack(pack: SurvivalPack, kind: LootKind): SurvivalPack? = if (!canDropFromPack(pack, kind)) null else when (kind) {
        LootKind.VENDA -> pack.copy(vendas = pack.vendas - 1)
        LootKind.PIZZA -> pack.copy(pizza = pack.pizza - 1)
        else -> pack.copy(refresco = pack.refresco - 1)
    }

    fun weaponVariant(weapon: WeaponKind): Int = WEAPON_VARIANT_BASE + weapon.ordinal

    /** El arma exacta de un arma caída (variante >= [WEAPON_VARIANT_BASE]); null si es un punto de armas del mapa. */
    fun weaponOf(kind: LootKind, variant: Int): WeaponKind? =
        if ((kind == LootKind.ARMA_BLANCA || kind == LootKind.ARMA_FUEGO) && variant >= WEAPON_VARIANT_BASE) WeaponKind.entries.getOrNull(variant - WEAPON_VARIANT_BASE) else null

    fun isExpired(nowMs: Long, expiresAtMs: Long): Boolean = nowMs >= expiresAtMs

    /** Trozo del id que llevan los puntos caídos (el prefijo completo lo arma `:app`); la vista isométrica los marca con un anillo. */
    const val ID_MARK = "suelto_"

    fun isDropId(id: String): Boolean = id.contains(ID_MARK)

    /** Periodo del latido del anillo (ms). */
    const val RING_PERIOD_MS = 1400L

    /** Fase 0..1 del anillo que late alrededor de un objeto caído. */
    fun ringPhase(nowMs: Long): Float = ((nowMs % RING_PERIOD_MS).toFloat() / RING_PERIOD_MS)
}
