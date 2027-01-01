package ovh.gabrielhuav.pow.features.map_exterior.viewmodel

import android.os.SystemClock
import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint
import ovh.gabrielhuav.pow.domain.models.survival.DropRules
import ovh.gabrielhuav.pow.domain.models.survival.LootKind
import ovh.gabrielhuav.pow.domain.models.survival.SurvivalLoot
import ovh.gabrielhuav.pow.domain.models.survival.WeaponCatalog
import ovh.gabrielhuav.pow.domain.models.survival.WeaponKind

// Objetos caídos (t95): botín de los cadáveres y armas que el jugador suelta. Solo memoria, como las trampas y los cuerpos.

internal const val LOOT_DROP_PREFIX = SurvivalLoot.ID_PREFIX + DropRules.ID_MARK

/** Un objeto en el suelo: [uses] = usos que le quedaban si es un arma que se soltó (no se repara al recogerla). */
internal data class DroppedLoot(
    val latitude: Double,
    val longitude: Double,
    val kind: LootKind,
    val variant: Int,
    val expiresAtMs: Long,
    val uses: Int? = null,
)

/** Un paso (~1 m) al norte del cuerpo: el botín no tapa al cadáver ni se confunde con él. */
private const val DROP_OFFSET_DEGREES = 0.00001

internal fun WorldMapViewModel.addDrop(latitude: Double, longitude: Double, kind: LootKind, variant: Int, uses: Int? = null) {
    val now = SystemClock.elapsedRealtime()
    synchronized(drops) {
        drops.entries.removeAll { DropRules.isExpired(now, it.value.expiresAtMs) }
        while (drops.size >= DropRules.MAX_DROPS) drops.remove(drops.keys.first())
        dropCounter++
        drops["$LOOT_DROP_PREFIX$dropCounter"] = DroppedLoot(latitude, longitude, kind, variant, now + DropRules.LIFETIME_MS, uses)
    }
    lootCellKey = Long.MIN_VALUE
    refreshSurvivalLoot()
}

/** El cadáver de un zombi puede dejar algo (vendas, balas o comida); la suerte sale del id del NPC y del contador de cuerpos. */
internal fun WorldMapViewModel.rollCorpseDrop(at: GeoPoint, npcId: String, serial: Int) {
    val drop = DropRules.corpseDrop(npcId.hashCode() xor serial) ?: return
    addDrop(at.latitude + DROP_OFFSET_DEGREES, at.longitude, drop.kind, drop.variant)
}

/** Suelta una unidad de [kind] de la mochila (t95): queda en el suelo como objeto caído y se recoge con X. */
internal fun WorldMapViewModel.dropPackItem(kind: LootKind): Boolean {
    val state = survivalManager.state.value
    if (!state.enabled) return false
    val next = DropRules.dropFromPack(state.pack, kind) ?: return false
    val here = _uiState.value.currentLocation ?: return false
    survivalManager.setPack(next)
    addDrop(here.latitude, here.longitude, kind, 0)
    soundManager.playEffect(Son.GUARDAR_OBJETO)
    return true
}

/** Suelta el arma equipada en el suelo (no los puños); se recoge de nuevo con X y conserva sus usos. */
internal fun WorldMapViewModel.dropEquippedWeapon(): Boolean {
    val state = survivalManager.state.value
    val arsenal = state.arsenal
    val kind = arsenal.equipped
    if (!state.enabled || kind == WeaponKind.PUNOS) return false
    val owned = arsenal.weapons.firstOrNull { it.kind == kind } ?: return false
    val here = _uiState.value.currentLocation ?: return false
    survivalManager.setArsenal(arsenal.copy(weapons = arsenal.weapons.filterNot { it.kind == kind }, equipped = WeaponKind.PUNOS))
    val lootKind = if (WeaponCatalog.of(kind).isFirearm) LootKind.ARMA_FUEGO else LootKind.ARMA_BLANCA
    addDrop(here.latitude, here.longitude, lootKind, DropRules.weaponVariant(kind), owned.uses)
    soundManager.playEffect(Son.GUARDAR_OBJETO)
    return true
}
