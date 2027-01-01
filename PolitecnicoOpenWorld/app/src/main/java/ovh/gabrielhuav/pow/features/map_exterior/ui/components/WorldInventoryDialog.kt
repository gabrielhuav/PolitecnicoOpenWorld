package ovh.gabrielhuav.pow.features.map_exterior.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ovh.gabrielhuav.pow.R
import ovh.gabrielhuav.pow.domain.models.survival.Occupation
import ovh.gabrielhuav.pow.domain.models.survival.RecipeRules
import ovh.gabrielhuav.pow.domain.models.survival.TrapRules
import ovh.gabrielhuav.pow.domain.models.survival.Skill
import ovh.gabrielhuav.pow.domain.models.survival.SkillRules
import ovh.gabrielhuav.pow.domain.models.survival.SleepRules
import ovh.gabrielhuav.pow.domain.models.survival.SurvivalSkills
import ovh.gabrielhuav.pow.domain.models.survival.BackpackKind
import ovh.gabrielhuav.pow.domain.models.survival.SurvivalCrafting
import ovh.gabrielhuav.pow.domain.models.survival.SurvivalArsenal
import ovh.gabrielhuav.pow.domain.models.survival.SurvivalPack
import ovh.gabrielhuav.pow.domain.models.survival.WeaponCatalog
import ovh.gabrielhuav.pow.domain.models.survival.WeaponKind
import ovh.gabrielhuav.pow.domain.models.zombie.KeyDrop
import ovh.gabrielhuav.pow.ui.components.IconoPow
import ovh.gabrielhuav.pow.ui.components.TextoConIcono

// ─── INVENTARIO EN EL MAPA GLOBAL (🆕 2026-07-13, mantener Y a pie) ───────────
// Panel de SOLO LECTURA: muestra los mismos objetos que el inventario de interiores
// (currentInteriorInventory: llave de la M1, lata de la M2…) con sus assets reales.
// Probar/desechar viven en INTERIORES (ahí está la lógica del puzzle); aquí solo consultas
// qué llevas. Mismo look que el panel de ZombieHud (slots dorados, bloqueados en rojo).
@Composable
fun WorldInventoryDialog(
    inventoryKeys: List<String>,
    unlockedSlots: Int,
    onDismiss: () -> Unit,
    survivalPack: SurvivalPack? = null,
    onCraftKit: () -> Unit = {},
    onUseKit: () -> Unit = {},
    arsenal: SurvivalArsenal? = null,
    onEquip: (WeaponKind) -> Unit = {},
    onDropWeapon: () -> Unit = {},
    onDropItem: (ovh.gabrielhuav.pow.domain.models.survival.LootKind) -> Unit = {},
    fuel: Double = 0.0,
    onUseFuelCan: () -> Unit = {},
    bleeding: Boolean = false,
    onUseBandage: () -> Unit = {},
    woundDirt: Double = 0.0,
    onDisinfect: () -> Unit = {},
    onSuture: () -> Unit = {},
    carHealth: Double = 100.0,
    boards: Int = 0,
    onRepairCar: () -> Unit = {},
    onRepairWithPart: () -> Unit = {},
    onPlant: () -> Unit = {},
    onBuildBarrel: () -> Unit = {},
    onBuildFence: () -> Unit = {},
    onDismantleCar: () -> Unit = {},
    onReadMap: () -> Unit = {},
    coatWear: Double = 0.0,
    grime: Double = 0.0,
    onWash: () -> Unit = {},
    radioOn: Boolean = false,
    carBattery: Double = 100.0,
    onReplaceBattery: () -> Unit = {},
    onToggleRadio: () -> Unit = {},
    sneaking: Boolean = false,
    onToggleSneak: () -> Unit = {},
    hunger: Double = 100.0,
    thirst: Double = 100.0,
    onEatRaw: () -> Unit = {},
    onDrinkDirty: () -> Unit = {},
    flashlightOn: Boolean = false,
    flashlightCharge: Double = 0.0,
    onToggleFlashlight: () -> Unit = {},
    onSwapBatteries: () -> Unit = {},
    onMendCoat: () -> Unit = {},
    torchLit: Boolean = false,
    onLightTorch: () -> Unit = {},
    energy: Double = 100.0,
    onSleep: () -> Unit = {},
    onRest: () -> Unit = {},
    onTrain: () -> Unit = {},
    onReadBook: () -> Unit = {},
    skills: SurvivalSkills = SurvivalSkills(),
    occupation: Occupation = Occupation.NINGUNO,
    onChooseOccupation: (Occupation) -> Unit = {},
    onCraftNailBat: () -> Unit = {},
    fractured: Boolean = false,
    onCraftSplint: () -> Unit = {},
    onCraftCampfire: () -> Unit = {},
    onCraftTrap: () -> Unit = {},
    coat: Boolean = false,
    gear: ovh.gabrielhuav.pow.domain.models.survival.Gear = ovh.gabrielhuav.pow.domain.models.survival.Gear(),
) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0x88000000))
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null
            ) { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Box(modifier = Modifier.systemBarsPadding()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .background(Color(0xFF1E1E24), RoundedCornerShape(16.dp))
                    .border(1.dp, Color(0xFFD4AF37), RoundedCornerShape(16.dp))
                    .verticalScroll(androidx.compose.foundation.rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 20.dp)
            ) {
                Text(
                    stringResource(R.string.zhud_inventory),
                    color = Color(0xFFD4AF37), fontWeight = FontWeight.Bold, fontSize = 16.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val totalSlots = 4
                    for (i in 0 until totalSlots) {
                        val unlocked = i < unlockedSlots
                        val held = inventoryKeys.getOrNull(i)
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .background(
                                    if (unlocked) Color(0xFF2A2A33) else Color(0x55B71C1C),
                                    RoundedCornerShape(10.dp)
                                )
                                .border(
                                    2.dp,
                                    if (unlocked) Color(0xFFD4AF37) else Color(0xFFB71C1C),
                                    RoundedCornerShape(10.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                !unlocked -> TextoConIcono("🔒", IconoPow.CANDADO, "🔒", fontSize = 24.sp)
                                held != null -> WorldInventoryItemIcon(
                                    KeyDrop.entryAsset(held), modifier = Modifier.size(46.dp)
                                )
                                else -> {}
                            }
                        }
                    }
                }
                Text(
                    if (inventoryKeys.isEmpty()) stringResource(R.string.zhud_inv_empty)
                    else stringResource(R.string.wm_inv_readonly_hint),
                    color = Color(0xFFB0BEC5), fontSize = 12.sp,
                    modifier = Modifier.widthIn(max = 260.dp)
                )
                // Mochila de supervivencia (solo con el modo encendido): guarda lo que no servía al recogerlo.
                if (survivalPack != null) {
                    Text(stringResource(R.string.pack_title), color = Color(0xFFD4AF37), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    TextoConIcono(
                        stringResource(R.string.pack_counts, survivalPack.pizza, survivalPack.refresco, survivalPack.botiquin),
                        IconoPow.BOTIQUIN, "🩹", color = Color.White, fontSize = 14.sp, otros = ComidaDeLaMochila,
                    )
                    if (survivalPack.cruda > 0 || survivalPack.sucia > 0) {
                        Text(stringResource(R.string.pack_raw_counts, survivalPack.cruda, survivalPack.sucia), color = Color.White, fontSize = 14.sp)
                    }
                    Text(
                        stringResource(R.string.pack_weight, SurvivalCrafting.weightOf(survivalPack).toFloat(), SurvivalCrafting.maxWeightOf(survivalPack).toFloat()),
                        color = if (SurvivalCrafting.weightOf(survivalPack) >= SurvivalCrafting.maxWeightOf(survivalPack)) Color(0xFFE57373) else Color(0xFFB0BEC5), fontSize = 12.sp,
                    )
                    if (survivalPack.mochila != BackpackKind.NINGUNA) {
                        TextoConIcono(
                            stringResource(R.string.pack_backpack, stringResource(backpackNameRes(survivalPack.mochila))),
                            IconoPow.MOCHILA, "🎒", color = Color(0xFFB0BEC5), fontSize = 12.sp,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for ((kind, label) in listOf(
                            ovh.gabrielhuav.pow.domain.models.survival.LootKind.VENDA to R.string.pack_drop_bandage,
                            ovh.gabrielhuav.pow.domain.models.survival.LootKind.PIZZA to R.string.pack_drop_pizza,
                            ovh.gabrielhuav.pow.domain.models.survival.LootKind.REFRESCO to R.string.pack_drop_soda,
                        )) {
                            Button(
                                onClick = { onDropItem(kind) },
                                enabled = ovh.gabrielhuav.pow.domain.models.survival.DropRules.canDropFromPack(survivalPack, kind),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF5D4037), contentColor = Color.White),
                            ) { Text(stringResource(label), fontSize = 12.sp) }
                        }
                    }
                    // Con letra grande no caben los dos en una pantalla angosta: el segundo baja entero en vez de partirse en tres renglones.
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onCraftKit,
                            contentPadding = MargenBotonConIcono,
                            enabled = SurvivalCrafting.canCraftKit(survivalPack),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6B1C3A), contentColor = Color.White),
                        ) { TextoConIcono(stringResource(R.string.pack_craft_kit), IconoPow.BOTIQUIN, fontSize = 12.sp, otros = ComidaDeLaMochila) }
                        Button(
                            onClick = onUseKit,
                            contentPadding = MargenBotonConIcono,
                            enabled = survivalPack.botiquin > 0,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32), contentColor = Color.White),
                        ) { TextoConIcono(stringResource(R.string.pack_use_kit), IconoPow.BOTIQUIN, fontSize = 12.sp) }
                    }
                    Button(
                        onClick = onCraftNailBat,
                        enabled = boards >= RecipeRules.NAIL_BAT_BOARDS,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF5D4037), contentColor = Color.White),
                    ) { Text(stringResource(R.string.pack_craft_nailbat), fontSize = 12.sp) }
                    Button(
                        onClick = onCraftCampfire,
                        enabled = boards >= RecipeRules.CAMPFIRE_BOARDS,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFBF360C), contentColor = Color.White),
                    ) { Text(stringResource(R.string.pack_craft_campfire), fontSize = 12.sp) }
                    Button(
                        onClick = onCraftTrap,
                        enabled = boards >= TrapRules.BOARDS && survivalPack.refresco >= TrapRules.SODAS,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF546E7A), contentColor = Color.White),
                    ) { Text(stringResource(R.string.pack_craft_trap), fontSize = 12.sp) }
                    if (fractured) Button(
                        onClick = onCraftSplint,
                        enabled = boards >= 1 && survivalPack.vendas >= 1,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6D4C41), contentColor = Color.White),
                    ) { Text(stringResource(R.string.pack_craft_splint), fontSize = 12.sp) }
                    if (coat) Text(stringResource(R.string.pack_coat_on), color = Color(0xFF80CBC4), fontSize = 12.sp)
                    if (gear.has(ovh.gabrielhuav.pow.domain.models.survival.ClothingRules.BiteZone.CABEZA)) TextoConIcono(stringResource(R.string.pack_gear_head), IconoPow.CASCO, "🧢", color = Color(0xFF80CBC4), fontSize = 12.sp)
                    if (gear.has(ovh.gabrielhuav.pow.domain.models.survival.ClothingRules.BiteZone.MANOS)) Text(stringResource(R.string.pack_gear_hands), color = Color(0xFF80CBC4), fontSize = 12.sp)
                    if (gear.has(ovh.gabrielhuav.pow.domain.models.survival.ClothingRules.BiteZone.PIES)) Text(stringResource(R.string.pack_gear_feet), color = Color(0xFF80CBC4), fontSize = 12.sp)
                }
                // Libro de recetas (t16): qué se puede hacer y con qué; las que piden estufa o fogata se hacen con X.
                if (survivalPack != null) {
                    TextoConIcono(stringResource(R.string.recipes_title), IconoPow.LIBRO, "📖", color = Color(0xFFD4AF37), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(stringResource(R.string.recipes_body), color = Color(0xFFCFD8DC), fontSize = 12.sp)
                    // Cómo jugar (t81): controles y sistemas de supervivencia en un solo lugar.
                    Text(stringResource(R.string.howto_title), color = Color(0xFFD4AF37), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(stringResource(R.string.howto_body), color = Color(0xFFCFD8DC), fontSize = 12.sp)
                }
                if (survivalPack != null) {
                    Text(stringResource(R.string.car_health_counts, carHealth.toInt(), boards), color = Color.White, fontSize = 14.sp)
                    Button(
                        onClick = onRepairCar,
                        contentPadding = MargenBotonConIcono,
                        enabled = boards > 0 && carHealth < 100.0,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF455A64), contentColor = Color.White),
                    ) { TextoConIcono(stringResource(R.string.pack_repair_car), IconoPow.LLAVE_INGLESA, fontSize = 12.sp) }
                    Button(
                        onClick = onReplaceBattery,
                        enabled = ovh.gabrielhuav.pow.domain.models.survival.BatteryRules.canReplace(carBattery, survivalPack.refacciones),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF455A64), contentColor = Color.White),
                    ) { Text(stringResource(R.string.pack_replace_battery, carBattery.toInt()), fontSize = 12.sp) }
                    Button(
                        onClick = onRepairWithPart,
                        contentPadding = MargenBotonConIcono,
                        enabled = survivalPack.refacciones > 0 && carHealth < 100.0,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF37474F), contentColor = Color.White),
                    ) { TextoConIcono(stringResource(R.string.pack_repair_part, survivalPack.refacciones), IconoPow.LLAVE_INGLESA, fontSize = 12.sp) }
                    Button(
                        onClick = onPlant,
                        enabled = survivalPack.semillas > 0,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32), contentColor = Color.White),
                    ) { Text(stringResource(R.string.pack_plant, survivalPack.semillas), fontSize = 12.sp) }
                    Button(
                        onClick = onBuildBarrel,
                        enabled = boards >= 2,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0277BD), contentColor = Color.White),
                    ) { Text(stringResource(R.string.pack_build_barrel), fontSize = 12.sp) }
                    Button(
                        onClick = onDismantleCar,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF5D4037), contentColor = Color.White),
                    ) { Text(stringResource(R.string.pack_dismantle_car), fontSize = 12.sp) }
                    Button(
                        onClick = onReadMap,
                        contentPadding = MargenBotonConIcono,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF455A64), contentColor = Color.White),
                    ) { TextoConIcono(stringResource(R.string.pack_read_map), IconoPow.MAPA, fontSize = 12.sp) }
                    Button(
                        onClick = onBuildFence,
                        enabled = boards >= ovh.gabrielhuav.pow.domain.models.survival.FenceRules.BOARD_COST,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6D4C41), contentColor = Color.White),
                    ) { Text(stringResource(R.string.pack_build_fence), fontSize = 12.sp) }
                    Button(
                        onClick = onToggleRadio,
                        contentPadding = MargenBotonConIcono,
                        enabled = radioOn || ovh.gabrielhuav.pow.domain.models.survival.RadioRules.canTurnOn(survivalPack.pilas),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF546E7A), contentColor = Color.White),
                    ) { TextoConIcono(stringResource(if (radioOn) R.string.pack_radio_off else R.string.pack_radio_on, survivalPack.pilas), IconoPow.RADIO, fontSize = 12.sp) }
                    Button(
                        onClick = onToggleSneak,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF37474F), contentColor = Color.White),
                    ) { Text(stringResource(if (sneaking) R.string.pack_sneak_off else R.string.pack_sneak_on), fontSize = 12.sp) }
                    Button(
                        onClick = onEatRaw,
                        enabled = ovh.gabrielhuav.pow.domain.models.survival.PoisonRules.canEatRaw(survivalPack, ovh.gabrielhuav.pow.domain.models.survival.SurvivalNeeds(hunger = hunger, thirst = thirst, energy = energy)),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8D6E63), contentColor = Color.White),
                    ) { Text(stringResource(R.string.pack_eat_raw, survivalPack.cruda), fontSize = 12.sp) }
                    Button(
                        onClick = onDrinkDirty,
                        enabled = ovh.gabrielhuav.pow.domain.models.survival.PoisonRules.canDrinkDirty(survivalPack, ovh.gabrielhuav.pow.domain.models.survival.SurvivalNeeds(hunger = hunger, thirst = thirst, energy = energy)),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6D8C5F), contentColor = Color.White),
                    ) { Text(stringResource(R.string.pack_drink_dirty, survivalPack.sucia), fontSize = 12.sp) }
                    Button(
                        onClick = onWash,
                        enabled = ovh.gabrielhuav.pow.domain.models.survival.GrimeRules.canWash(grime, 1),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0277BD), contentColor = Color.White),
                    ) { Text(stringResource(R.string.pack_wash, grime.toInt()), fontSize = 12.sp) }
                    if (coat) {
                        Button(
                            onClick = onMendCoat,
                            enabled = ovh.gabrielhuav.pow.domain.models.survival.ClothingRules.canMend(coat, coatWear, survivalPack.vendas),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00796B), contentColor = Color.White),
                        ) { Text(stringResource(R.string.pack_mend_coat, coatWear.toInt()), fontSize = 12.sp) }
                    }
                    Button(
                        onClick = onToggleFlashlight,
                        contentPadding = MargenBotonConIcono,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF455A64), contentColor = Color.White),
                    ) { TextoConIcono(stringResource(if (flashlightOn) R.string.pack_flashlight_off else R.string.pack_flashlight_on, flashlightCharge.toInt()), IconoPow.LINTERNA, fontSize = 12.sp) }
                    Button(
                        onClick = onSwapBatteries,
                        contentPadding = MargenBotonConIcono,
                        enabled = ovh.gabrielhuav.pow.domain.models.survival.FlashlightRules.canSwap(survivalPack.pilas, flashlightCharge),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF37474F), contentColor = Color.White),
                    ) { TextoConIcono(stringResource(R.string.pack_swap_batteries, survivalPack.pilas), IconoPow.PILA, fontSize = 12.sp) }
                    Button(
                        onClick = onLightTorch,
                        enabled = boards >= 1 && !torchLit,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF6C00), contentColor = Color.White),
                    ) { Text(stringResource(R.string.pack_light_torch), fontSize = 12.sp) }
                    TextoConIcono(stringResource(R.string.bandage_counts, survivalPack.vendas), IconoPow.VENDAS, "🩹", color = Color.White, fontSize = 14.sp)
                    Button(
                        onClick = onUseBandage,
                        contentPadding = MargenBotonConIcono,
                        enabled = survivalPack.vendas > 0 && bleeding,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8E1B1B), contentColor = Color.White),
                    ) { TextoConIcono(stringResource(R.string.pack_use_bandage), IconoPow.VENDAS, fontSize = 12.sp) }
                    Text(stringResource(R.string.antiseptic_counts, survivalPack.antisepticos, woundDirt.toInt()), color = Color.White, fontSize = 14.sp)
                    TextoConIcono(stringResource(R.string.padlock_counts, survivalPack.candados), IconoPow.CANDADO, "🔒", color = Color.White, fontSize = 14.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = onDisinfect,
                            enabled = ovh.gabrielhuav.pow.domain.models.survival.WoundRules.canDisinfect(survivalPack, woundDirt, bleeding),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00695C), contentColor = Color.White),
                        ) { Text(stringResource(R.string.pack_disinfect), fontSize = 12.sp) }
                        Button(
                            onClick = onSuture,
                            enabled = ovh.gabrielhuav.pow.domain.models.survival.WoundRules.canSuture(survivalPack, bleeding),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6A1B9A), contentColor = Color.White),
                        ) { Text(stringResource(R.string.pack_suture), fontSize = 12.sp) }
                    }
                    TextoConIcono(stringResource(R.string.fuel_counts, survivalPack.bidones, fuel.toInt()), IconoPow.GASOLINA, "⛽", color = Color.White, fontSize = 14.sp)
                    Text(stringResource(R.string.plates_count, survivalPack.chapas), color = Color.White, fontSize = 14.sp)
                    TextoConIcono(stringResource(R.string.keys_count, survivalPack.llaves), IconoPow.LLAVE_COCHE, "🔑", color = Color.White, fontSize = 14.sp)
                    Button(
                        onClick = onUseFuelCan,
                        contentPadding = MargenBotonConIcono,
                        enabled = survivalPack.bidones > 0 && fuel < 100.0,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6B4A1C), contentColor = Color.White),
                    ) { TextoConIcono(stringResource(R.string.pack_use_fuel), IconoPow.GASOLINA, fontSize = 12.sp) }
                    Button(
                        onClick = onSleep,
                        enabled = energy < SleepRules.TOO_RESTED_AT,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF283593), contentColor = Color.White),
                    ) { Text(stringResource(R.string.pack_sleep), fontSize = 12.sp) }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = onRest,
                            enabled = energy < SleepRules.TOO_RESTED_AT,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3949AB), contentColor = Color.White),
                        ) { Text(stringResource(R.string.pack_rest), fontSize = 12.sp) }
                        Button(
                            onClick = onTrain,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32), contentColor = Color.White),
                        ) { Text(stringResource(R.string.pack_train), fontSize = 12.sp) }
                        Button(
                            onClick = onReadBook,
                            enabled = survivalPack.libros > 0,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6D4C41), contentColor = Color.White),
                        ) { TextoConIcono(stringResource(R.string.pack_read_book, survivalPack.libros), IconoPow.LIBRO, fontSize = 12.sp) }
                    }
                    // Habilidades y oficio (t15): suben con el uso; el oficio se elige una sola vez.
                    Text(stringResource(R.string.skills_title), color = Color(0xFFD4AF37), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    for (skill in Skill.entries) {
                        val name = stringResource(
                            when (skill) {
                                Skill.COMBATE -> R.string.skill_combate
                                Skill.PUNTERIA -> R.string.skill_punteria
                                Skill.CARPINTERIA -> R.string.skill_carpinteria
                                Skill.FITNESS -> R.string.skill_fitness
                                Skill.COCINA -> R.string.skill_cocina
                            },
                        )
                        Text(
                            stringResource(R.string.skill_line, name, SkillRules.levelOf(skills, skill), skills.xpOf(skill)),
                            color = Color.White, fontSize = 13.sp,
                        )
                    }
                    if (occupation == Occupation.NINGUNO) {
                        Text(stringResource(R.string.occupation_pick), color = Color(0xFFB0BEC5), fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (option in listOf(Occupation.BOXEADOR, Occupation.SOLDADO, Occupation.CARPINTERO)) {
                                Button(
                                    onClick = { onChooseOccupation(option) },
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF37474F), contentColor = Color.White),
                                ) { TextoConIcono(stringResource(occupationNameRes(option)), dibujoDe(option), fontSize = 12.sp) }
                            }
                        }
                    } else {
                        Text(stringResource(R.string.occupation_current, stringResource(occupationNameRes(occupation))), color = Color.White, fontSize = 13.sp)
                    }
                }
                // Armas (solo con el modo encendido): toca una para equiparla; las de fuego piden munición.
                if (arsenal != null) {
                    Text(stringResource(R.string.weapons_title), color = Color(0xFFD4AF37), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(stringResource(R.string.weapons_ammo, arsenal.balas, arsenal.cartuchos), color = Color.White, fontSize = 14.sp)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (kind in listOf(WeaponKind.PUNOS) + arsenal.weapons.map { it.kind }) {
                            val uses = arsenal.weapons.firstOrNull { it.kind == kind }?.uses ?: 0
                            val name = stringResource(weaponNameRes(kind))
                            Button(
                                onClick = { onEquip(kind) },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (kind == arsenal.equipped) Color(0xFFD4AF37) else Color(0xFF3A3A44),
                                    contentColor = if (kind == arsenal.equipped) Color.Black else Color.White,
                                ),
                            ) {
                                TextoConIcono(
                                    if (WeaponCatalog.of(kind).durability > 0) "$name $uses" else name,
                                    dibujoDe(kind),
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                    if (arsenal.equipped != WeaponKind.PUNOS) Button(
                        onClick = onDropWeapon,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF5D4037), contentColor = Color.White),
                    ) { Text(stringResource(R.string.weapons_drop), fontSize = 12.sp) }
                }
            }
            // ✕ CERRAR — esquina superior derecha del panel (mismo patrón que ZombieHud).
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(32.dp)
                    .background(Color(0x66000000), CircleShape)
                    .clickable { onDismiss() },
                contentAlignment = Alignment.Center
            ) { Text("✕", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

/** El icono ocupa unos 16 dp: con 16 dp por lado en vez de 24, el botón conserva su ancho. */
private val MargenBotonConIcono = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp)

/** Lo que se come y se bebe de la mochila, con el emoji que llevan sus textos. */
private val ComidaDeLaMochila = mapOf("🍕" to IconoPow.PIZZA, "🥤" to IconoPow.REFRESCO)

/** Dibujo propio del arma; las que no tienen uno se quedan con su nombre. */
private fun dibujoDe(kind: WeaponKind): IconoPow? = when (kind) {
    WeaponKind.BATE -> IconoPow.BATE
    WeaponKind.MARTILLO -> IconoPow.MARTILLO
    else -> null
}

private fun dibujoDe(occupation: Occupation): IconoPow? = when (occupation) {
    Occupation.BOXEADOR -> IconoPow.GUANTES_BOX
    Occupation.CARPINTERO -> IconoPow.MARTILLO
    else -> null
}

private fun backpackNameRes(kind: BackpackKind): Int = when (kind) {
    BackpackKind.NINGUNA -> R.string.backpack_none
    BackpackKind.ESCOLAR -> R.string.backpack_escolar
    BackpackKind.DEPORTIVA -> R.string.backpack_deportiva
    BackpackKind.EXCURSION -> R.string.backpack_excursion
}

private fun weaponNameRes(kind: WeaponKind): Int = when (kind) {
    WeaponKind.PUNOS -> R.string.weapon_punos
    WeaponKind.PALO -> R.string.weapon_palo
    WeaponKind.BATE -> R.string.weapon_bate
    WeaponKind.CUCHILLO -> R.string.weapon_cuchillo
    WeaponKind.PISTOLA -> R.string.weapon_pistola
    WeaponKind.ESCOPETA -> R.string.weapon_escopeta
    WeaponKind.PALO_CLAVOS -> R.string.weapon_palo_clavos
    WeaponKind.MARTILLO -> R.string.weapon_martillo
    WeaponKind.PALANCA -> R.string.weapon_palanca
    WeaponKind.HACHA -> R.string.weapon_hacha
    WeaponKind.MACHETE -> R.string.weapon_machete
    WeaponKind.SARTEN -> R.string.weapon_sarten
}

// Icono del ítem: carga la IMAGEN REAL del asset (PNG submuestreado); si falla, cae a un 🔑.
// (Copia local del InventoryKeyIcon privado de ZombieHud — mantiene los features desacoplados.)
@Composable
private fun WorldInventoryItemIcon(assetPath: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var bmp by remember(assetPath) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(assetPath) {
        bmp = withContext(Dispatchers.IO) {
            try {
                context.assets.open(assetPath).use {
                    val o = BitmapFactory.Options().apply { inSampleSize = 4 }
                    BitmapFactory.decodeStream(it, null, o)?.asImageBitmap()
                }
            } catch (e: Exception) { null }
        }
    }
    val img = bmp
    if (img != null) {
        Image(img, contentDescription = stringResource(R.string.cd_key), modifier = modifier)
    } else {
        Text("🔑", fontSize = 24.sp)
    }
}

private fun occupationNameRes(occupation: Occupation): Int = when (occupation) {
    Occupation.NINGUNO -> R.string.occupation_none
    Occupation.BOXEADOR -> R.string.occupation_boxeador
    Occupation.SOLDADO -> R.string.occupation_soldado
    Occupation.CARPINTERO -> R.string.occupation_carpintero
}
