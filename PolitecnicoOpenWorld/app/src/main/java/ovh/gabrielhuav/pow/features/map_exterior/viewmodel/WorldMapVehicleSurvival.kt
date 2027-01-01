package ovh.gabrielhuav.pow.features.map_exterior.viewmodel

import android.os.SystemClock
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import ovh.gabrielhuav.pow.domain.models.survival.FuelRules
import ovh.gabrielhuav.pow.domain.models.survival.BatteryRules
import ovh.gabrielhuav.pow.domain.models.survival.BailoutRules
import ovh.gabrielhuav.pow.domain.models.survival.CrashInjuryRules
import ovh.gabrielhuav.pow.domain.models.survival.FractureRules
import ovh.gabrielhuav.pow.domain.models.survival.VehicleHealthRules
import ovh.gabrielhuav.pow.shared.recursos.survival_car_repaired
import ovh.gabrielhuav.pow.shared.recursos.survival_bail_hit
import ovh.gabrielhuav.pow.shared.recursos.survival_bleeding
import ovh.gabrielhuav.pow.shared.recursos.survival_fracture
import ovh.gabrielhuav.pow.shared.recursos.survival_car_wrecked
import ovh.gabrielhuav.pow.shared.recursos.survival_battery_dead
import ovh.gabrielhuav.pow.shared.recursos.survival_battery_replaced
import ovh.gabrielhuav.pow.domain.models.survival.Skill
import ovh.gabrielhuav.pow.domain.models.survival.SkillRules
import ovh.gabrielhuav.pow.shared.recursos.survival_fuel_empty
import ovh.gabrielhuav.pow.shared.recursos.survival_fuel_filled
import ovh.gabrielhuav.pow.shared.recursos.Res

// Supervivencia del coche del jugador (choques, reparación, batería y gasolina). Salido de WorldMapLoot.kt (auditoría 2026-11-28).

private const val VEHICLE_CRASH_COOLDOWN_MS = 400L

/** Un choque a [speed]: baja la salud del coche (con enfriamiento) y avisa una vez al destruirse. */
internal fun WorldMapViewModel.damageVehicle(speed: Double, againstWall: Boolean) {
    val now = SystemClock.elapsedRealtime()
    if (now - lastVehicleCrashMs < VEHICLE_CRASH_COOLDOWN_MS) return
    val after = VehicleHealthRules.crash(vehicleHealth, speed, MAX_SPEED, againstWall)
    if (after == vehicleHealth) return
    lastVehicleCrashMs = now
    vehicleHealth = after
    if (survivalManager.state.value.enabled) {
        // t04: un choque fuerte también lastima al jugador (nunca por debajo del piso de vida del modo).
        val hurt = CrashInjuryRules.damage(speed, MAX_SPEED, againstWall)
        if (hurt > 0.0) combatManager.updateHealth { h -> CrashInjuryRules.healthAfter(h.toDouble(), hurt).toFloat() }
    }
    if (survivalManager.state.value.enabled && FractureRules.fracturesOnCrash(speed, MAX_SPEED, kotlin.random.Random.nextDouble())) {
        val st = survivalManager.state.value
        if (!FractureRules.isFractured(st.activeMs, st.fractureHealsAtMs)) {
            survivalManager.setFractureHealsAt(FractureRules.healsAt(st.activeMs))
            viewModelScope.launch { showSurvivalPrompt(getString(Res.string.survival_fracture), ovh.gabrielhuav.pow.domain.models.survival.PromptPriority.HIGH) }
        }
    }
    if (VehicleHealthRules.isWrecked(after) && !vehicleWreckAnnounced) {
        vehicleWreckAnnounced = true
        sonarMotorMuerto()
        viewModelScope.launch { showSurvivalPrompt(getString(Res.string.survival_car_wrecked)) }
    }
}

/** t10: bajar de un coche en movimiento lastima según la velocidad: golpe (vida), corte (sangrado) o caída (fractura). */
internal fun WorldMapViewModel.applyBailoutInjury(speed: Double) {
    if (!survivalManager.state.value.enabled) return
    val injury = BailoutRules.injuryOnBailout(speed, MAX_SPEED, kotlin.random.Random.nextDouble()) ?: return
    combatManager.updateHealth { h -> CrashInjuryRules.healthAfter(h.toDouble(), injury.damage).toFloat() }
    when {
        BailoutRules.causesBleeding(injury.kind) -> {
            survivalManager.setBleeding(true)
            viewModelScope.launch { showSurvivalPrompt(getString(Res.string.survival_bleeding), ovh.gabrielhuav.pow.domain.models.survival.PromptPriority.HIGH) }
        }
        BailoutRules.causesFracture(injury.kind) -> {
            val st = survivalManager.state.value
            if (!FractureRules.isFractured(st.activeMs, st.fractureHealsAtMs)) survivalManager.setFractureHealsAt(FractureRules.healsAt(st.activeMs))
            viewModelScope.launch { showSurvivalPrompt(getString(Res.string.survival_fracture), ovh.gabrielhuav.pow.domain.models.survival.PromptPriority.HIGH) }
        }
        else -> viewModelScope.launch { showSurvivalPrompt(getString(Res.string.survival_bail_hit)) }
    }
}

/** Atropellar a un zombi abolla el coche un poco (t04); sin enfriamiento porque cada zombi muerto cuenta una vez. */
internal fun WorldMapViewModel.damageVehicleRunOver(speed: Double) {
    if (!survivalManager.state.value.enabled) return
    val after = VehicleHealthRules.runOver(vehicleHealth, speed, MAX_SPEED)
    if (after == vehicleHealth) return
    vehicleHealth = after
    if (VehicleHealthRules.isWrecked(after) && !vehicleWreckAnnounced) {
        vehicleWreckAnnounced = true
        sonarMotorMuerto()
        viewModelScope.launch { showSurvivalPrompt(getString(Res.string.survival_car_wrecked)) }
    }
}

/** Repara el coche con un tablón (desde el inventario): +[VehicleHealthRules.REPAIR_PER_BOARD] % de salud. */
internal fun WorldMapViewModel.repairVehicle() {
    val state = survivalManager.state.value
    if (state.boards <= 0 || vehicleHealth >= VehicleHealthRules.MAX) return
    survivalManager.addBoards(-1)
    vehicleHealth = (VehicleHealthRules.repair(vehicleHealth) + ovh.gabrielhuav.pow.domain.models.survival.SkillRules.repairBonus(skillLevel(ovh.gabrielhuav.pow.domain.models.survival.Skill.CARPINTERIA))).coerceAtMost(VehicleHealthRules.MAX)
    onSkillUse(ovh.gabrielhuav.pow.domain.models.survival.Skill.CARPINTERIA, 2)
    vehicleWreckAnnounced = false
    survivalManager.setVehicleHealth(vehicleHealth)
    soundManager.playItem()
    viewModelScope.launch { showSurvivalPrompt(getString(Res.string.survival_car_repaired)) }
}

/** Repara el coche con una refacción (t87): +[VehicleHealthRules.REPAIR_PER_PART] % y sirve aunque esté destruido. */
internal fun WorldMapViewModel.repairVehicleWithPart() {
    val state = survivalManager.state.value
    if (state.pack.refacciones <= 0 || vehicleHealth >= VehicleHealthRules.MAX) return
    survivalManager.setPack(state.pack.copy(refacciones = state.pack.refacciones - 1))
    vehicleHealth = VehicleHealthRules.repairWithPart(vehicleHealth)
    vehicleWreckAnnounced = false
    survivalManager.setVehicleHealth(vehicleHealth)
    soundManager.playItem()
    viewModelScope.launch { showSurvivalPrompt(getString(Res.string.survival_car_repaired)) }
}

/** Un paso del bucle de conduccion: gasta la bateria parado con el motor en marcha, la recarga rodando y avisa una vez al quedarse sin ella. */
internal fun WorldMapViewModel.stepBattery(speed: Double) {
    vehicleBattery = BatteryRules.step(vehicleBattery, speed, MAX_SPEED)
    if (BatteryRules.isDead(vehicleBattery) && !batteryDeadAnnounced) {
        batteryDeadAnnounced = true
        sonarMotorMuerto()
        viewModelScope.launch { showSurvivalPrompt(getString(Res.string.survival_battery_dead)) }
    }
}

/** Cambia la bateria del coche gastando una refaccion (t25). */
internal fun WorldMapViewModel.replaceBattery() {
    val state = survivalManager.state.value
    if (!state.enabled || !BatteryRules.canReplace(vehicleBattery, state.pack.refacciones)) return
    survivalManager.setPack(state.pack.copy(refacciones = state.pack.refacciones - BatteryRules.PARTS_TO_REPLACE))
    vehicleBattery = BatteryRules.replaced()
    batteryDeadAnnounced = false
    survivalManager.setVehicleBattery(vehicleBattery)
    soundManager.playItem()
    viewModelScope.launch { showSurvivalPrompt(getString(Res.string.survival_battery_replaced)) }
}

/** Un paso del bucle de conducción: baja el tanque y avisa una vez al quedarse sin gasolina. */
internal fun WorldMapViewModel.burnFuel(speed: Double) {
    fuelTank = FuelRules.burn(fuelTank, speed, MAX_SPEED)
    if (FuelRules.isEmpty(fuelTank) && !fuelEmptyAnnounced) {
        fuelEmptyAnnounced = true
        sonarMotorMuerto()
        viewModelScope.launch { showSurvivalPrompt(getString(Res.string.survival_fuel_empty)) }
    }
}

/** Usa un bidón guardado (desde el inventario): +[FuelRules.CAN_FILL] % de tanque. */
internal fun WorldMapViewModel.useFuelCan() {
    val pack = survivalManager.state.value.pack
    if (pack.bidones <= 0 || fuelTank >= FuelRules.MAX) return
    survivalManager.setPack(pack.copy(bidones = pack.bidones - 1))
    fuelTank = FuelRules.refill(fuelTank)
    fuelEmptyAnnounced = false
    survivalManager.setFuel(fuelTank)
    soundManager.playItem()
    viewModelScope.launch { showSurvivalPrompt(getString(Res.string.survival_fuel_filled)) }
}
