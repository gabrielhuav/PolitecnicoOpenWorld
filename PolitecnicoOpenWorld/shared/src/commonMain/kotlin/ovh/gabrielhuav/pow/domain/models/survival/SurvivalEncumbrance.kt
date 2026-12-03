package ovh.gabrielhuav.pow.domain.models.survival

// Peso de lo que se lleva encima (t94, auditoría vs Zomboid): las armas y la munición también pesan y frenan; antes solo contaba la
// mochila. Reglas puras; el tope y la curva de frenado siguen en SurvivalCrafting. Ver README for IAS/MUNDO/04_MAP_EXTERIOR.md.

object EncumbranceRules {
    /** Peso de cada bala o cartucho. */
    const val AMMO_WEIGHT = 0.02

    /** Peso de un arma (valores de Project Zomboid: bate 2, hacha 3, escopeta 4, cuchillo 0,7); las nuevas usan [DEFAULT_WEAPON_WEIGHT]. */
    fun weaponWeight(kind: WeaponKind): Double = when (kind) {
        WeaponKind.PUNOS -> 0.0
        WeaponKind.CUCHILLO -> 0.7
        WeaponKind.PALO, WeaponKind.PISTOLA, WeaponKind.PALO_CLAVOS -> 1.5
        WeaponKind.BATE -> 2.0
        WeaponKind.ESCOPETA -> 4.0
        else -> DEFAULT_WEAPON_WEIGHT
    }

    const val DEFAULT_WEAPON_WEIGHT = 2.0

    /** Peso de las armas que se llevan y de su munición. */
    fun armsWeight(arsenal: SurvivalArsenal): Double =
        arsenal.weapons.sumOf { weaponWeight(it.kind) } + (arsenal.balas + arsenal.cartuchos) * AMMO_WEIGHT

    /** Todo lo que se carga: mochila más armas y munición. */
    fun carried(pack: SurvivalPack, arsenal: SurvivalArsenal): Double = SurvivalCrafting.weightOf(pack) + armsWeight(arsenal)

    /** Factor de velocidad a pie por el peso total (1 = sin frenar). */
    fun speedFactor(pack: SurvivalPack, arsenal: SurvivalArsenal): Double =
        SurvivalCrafting.speedFactor(BackpackRules.feltWeight(carried(pack, arsenal), pack.mochila))
}
