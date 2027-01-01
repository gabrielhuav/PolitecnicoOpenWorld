package ovh.gabrielhuav.pow.features.map_exterior.ui

// REFACTOR: extensiones del VM (Prankedy / fade puerta ESCOM) → import explícito.
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.CollectibleClaimDialog
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.PrankedyHireDialog
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.WorldInventoryDialog
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.WorldMapState
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.WorldMapViewModel
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.consumeMission3EnterEncb
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.dismissClaimedPopup
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.dismissPrankedyDialog
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.dismissVideo
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.onEscomDoorFadeComplete
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.onHirePrankedy
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.craftSurvivalKit
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.dropEquippedWeapon
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.dropPackItem
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.equipSurvivalWeapon
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.repairVehicle
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.useBandage
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.chooseSurvivalOccupation
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.startCraft
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.startSleep
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.startTraining
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.disinfectWound
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.sutureWound
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.repairVehicleWithPart
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.plantSeed
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.buildBarrel
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.buildFence
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.dismantleNearestCar
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.readMap
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.lightTorch
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.mendCoat
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.washSelf
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.toggleRadio
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.eatRaw
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.toggleSneak
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.drinkDirty
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.replaceBattery
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.swapBatteries
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.toggleFlashlight
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.useFuelCan
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.toggleWorldInventory
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.useSurvivalKit
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.worldInventoryUnlockedSlots
import ovh.gabrielhuav.pow.ui.components.IconoPow
import ovh.gabrielhuav.pow.ui.components.TextoConIcono
import ovh.gabrielhuav.pow.ui.components.TextoDeAviso

/**
 * Overlays y diálogos superpuestos de [WorldMapScreen] (pantalla WASTED, vídeo zombi,
 * prompts de interacción, diálogo de Prankedy, popup de coleccionable y los fades de
 * puerta ESCOM / metro / metrobús). Extraído de WorldMapScreen.kt para reducir su tamaño
 * (Compose, mismo paquete `ui`). MVVM: solo observa `uiState` y emite intenciones al VM.
 */
@Composable
fun WorldMapOverlays(
    uiState: WorldMapState,
    viewModel: WorldMapViewModel,
    onNavigateToInterior: (String) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current

    if (uiState.showWastedScreen) {
        Box(modifier = Modifier.fillMaxSize().background(Color(0x99000000)).clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null, onClick = {})) {
            var scale by remember { mutableStateOf(0.5f) }
            LaunchedEffect(Unit) {
                androidx.compose.animation.core.animate(initialValue = 0.5f, targetValue = 1.3f, animationSpec = tween(durationMillis = 3500, easing = LinearOutSlowInEasing)) { value, _ -> scale = value }
            }
            // BUSTED (azul, arresto policial en la Misión 1) vs WASTED (rojo, muerte normal)
            Text(
                text = androidx.compose.ui.res.stringResource(
                    if (uiState.wastedIsBusted) ovh.gabrielhuav.pow.R.string.wm_busted else ovh.gabrielhuav.pow.R.string.wm_wasted
                ),
                color = if (uiState.wastedIsBusted) Color(0xFF1E88E5) else Color(0xFFD32F2F),
                fontSize = 60.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Serif,
                letterSpacing = 6.sp, modifier = Modifier.align(Alignment.Center).scale(scale)
            )
        }
    }
    if (uiState.showZombiVideo) {
        ZombiVideoPlayer(
            context = context,
            onDismiss = { viewModel.dismissVideo() }
        )
    }

    uiState.interactionPrompt?.let { promptText ->
        // 🆕 2026-07-12: con un OBJETIVO de campaña visible (widget arriba-centro), el prompt
        // baja para quedar DEBAJO del widget — antes se encimaban (p. ej. "🧪 TP al checkpoint").
        // t31: aviso pequeño pegado al borde superior (debajo del widget de objetivo si lo hay), no una franja a media pantalla.
        // Con supervivencia, la fila de moodles ocupa los primeros ~84 dp del centro (medido en el Motorola, 280 dpi): el aviso baja como con un objetivo.
        val en3d = uiState.mapProvider == ovh.gabrielhuav.pow.features.map_exterior.viewmodel.MapProvider.WORLD_3D
        val promptTop = if (en3d) {
            ovh.gabrielhuav.pow.features.map_exterior.world3d.altoAviso3d(uiState.currentObjective != null, uiState.survivalMode)
        } else if (uiState.currentObjective != null || uiState.survivalMode) 84.dp else 36.dp
        Box(modifier = Modifier.fillMaxSize().padding(top = promptTop), contentAlignment = Alignment.TopCenter) {
            TextoDeAviso(promptText, IconoPow.LLAVE_COCHE, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.widthIn(max = if (en3d) ovh.gabrielhuav.pow.features.map_exterior.world3d.ANCHO_AVISO_3D else 420.dp).background(color = Color(0xFF3B0D1B).copy(alpha = 0.85f), shape = RoundedCornerShape(8.dp)).padding(horizontal = 14.dp, vertical = 6.dp))
        }
    }

    uiState.prankedyDialogue?.let { dialogueText ->
        Box(modifier = Modifier.fillMaxSize().padding(top = 130.dp), contentAlignment = Alignment.TopCenter) {
            Text(
                text = dialogueText,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier
                    .widthIn(max = 280.dp)
                    .background(color = Color(0xFF222222).copy(alpha = 0.9f), shape = RoundedCornerShape(12.dp))
                    .border(2.dp, Color(0xFFFFCC00), RoundedCornerShape(12.dp))
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            )
        }
    }

    // ─── MISIÓN 2 · SUBTÍTULOS de conversación (rumor / radio policial / plática con Prankedy).
    // Caja estilo subtítulo abajo-centro: NOMBRE del que habla (amarillo) + la línea. Los fija
    // WorldMapMission2.kt en el estado (storyConvoSpeaker/Text); aquí solo se dibujan.
    if (uiState.storyConvoText != null) {
        Box(modifier = Modifier.fillMaxSize().padding(bottom = 96.dp), contentAlignment = Alignment.BottomCenter) {
            androidx.compose.foundation.layout.Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .widthIn(max = 340.dp)
                    .background(color = Color(0xE0101018), shape = RoundedCornerShape(12.dp))
                    .border(2.dp, Color(0xFFFFCC00), RoundedCornerShape(12.dp))
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                uiState.storyConvoSpeaker?.let { speaker ->
                    TextoConIcono(
                        speaker, IconoPow.RADIO_POLICIA, "📻",
                        color = Color(0xFFFFCC00),
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        letterSpacing = 1.sp
                    )
                }
                Text(
                    text = uiState.storyConvoText ?: "",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }

    if (uiState.showPrankedyHireDialog) {
        PrankedyHireDialog(
            context = context,
            isHireable = uiState.prankedyIsHireable,
            hireableInSeconds = uiState.prankedyHireableInSeconds,
            onHire = { viewModel.onHirePrankedy() },
            onDismiss = { viewModel.dismissPrankedyDialog() }
        )
    }

    uiState.showClaimedPopupFor?.let { collectible ->
        CollectibleClaimDialog(collectible = collectible, onDismiss = { viewModel.dismissClaimedPopup() })
    }

    // ─── ESCOM Door Fade Overlay ─────────────────────────────────────────────
    val escomFadeAlpha = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(uiState.showEscomDoorFade) {
        if (uiState.showEscomDoorFade) {
            escomFadeAlpha.animateTo(1f, animationSpec = androidx.compose.animation.core.tween(600))
            viewModel.onEscomDoorFadeComplete()
            kotlinx.coroutines.delay(200)
            escomFadeAlpha.animateTo(0f, animationSpec = androidx.compose.animation.core.tween(400))
        }
    }

    if (escomFadeAlpha.value > 0f) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = escomFadeAlpha.value))
        )
    }

    // ─── Metro Door Fade Overlay ─────────────────────────────────────────────
    val metroFadeAlpha = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(uiState.showMetroFade) {
        if (uiState.showMetroFade) {
            metroFadeAlpha.animateTo(1f, animationSpec = androidx.compose.animation.core.tween(600))
            viewModel.onMetroFadeComplete()
            kotlinx.coroutines.delay(200)
            metroFadeAlpha.animateTo(0f, animationSpec = androidx.compose.animation.core.tween(400))
        }
    }
    if (metroFadeAlpha.value > 0f) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = metroFadeAlpha.value))
        )
    }

    LaunchedEffect(uiState.metroFadeCompleteStation) {
        val station = uiState.metroFadeCompleteStation
        if (station != null) {
            viewModel.consumeMetroFadeComplete()
            onNavigateToInterior("metro_station_interior/${station.name}")
        }
    }

    // ─── Metrobús Fade Overlay ───────────────────────────────────────────────
    val metrobusFadeAlpha = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(uiState.showMetrobusFade) {
        if (uiState.showMetrobusFade) {
            metrobusFadeAlpha.animateTo(1f, animationSpec = androidx.compose.animation.core.tween(600))
            viewModel.onMetrobusFadeComplete()
            kotlinx.coroutines.delay(200)
            metrobusFadeAlpha.animateTo(0f, animationSpec = androidx.compose.animation.core.tween(400))
        }
    }
    if (metrobusFadeAlpha.value > 0f) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFC21D24).copy(alpha = metrobusFadeAlpha.value))
        )
    }

    LaunchedEffect(uiState.metrobusFadeCompleteStation) {
        val station = uiState.metrobusFadeCompleteStation
        if (station != null) {
            viewModel.consumeMetrobusFadeComplete()
            onNavigateToInterior("metrobus_station_interior/${station.name}")
        }
    }

    // ─── MISIÓN 3: entrada al ASALTO interior de la ENCB (cruzaste el cordón) ───
    LaunchedEffect(uiState.mission3EnterEncb) {
        if (uiState.mission3EnterEncb) {
            viewModel.consumeMission3EnterEncb()
            onNavigateToInterior(
                "interiores_zombies?startRoom=" +
                    ovh.gabrielhuav.pow.domain.models.zombie.ZombieRoomCatalog.ENCB_LOBBY_ID
            )
        }
    }

    // ─── 🆕 INVENTARIO EN EL MAPA (mantener Y a pie, 2026-07-13) ───────────────
    // Panel de SOLO LECTURA con los objetos de misión (llave M1 / lata M2); los mismos datos
    // del inventario de interiores (currentInteriorInventory). Va al FINAL = encima de los
    // demás overlays.
    if (uiState.showWorldInventory) {
        WorldInventoryDialog(
            inventoryKeys = viewModel.currentInteriorInventory,
            unlockedSlots = viewModel.worldInventoryUnlockedSlots(),
            onDismiss = { viewModel.toggleWorldInventory(false) },
            survivalPack = if (uiState.survivalMode) uiState.survivalPack else null,
            onCraftKit = { viewModel.craftSurvivalKit() },
            onUseKit = { viewModel.useSurvivalKit() },
            arsenal = if (uiState.survivalMode) uiState.survivalArsenal else null,
            onEquip = { viewModel.equipSurvivalWeapon(it) },
            onDropWeapon = { viewModel.dropEquippedWeapon() },
            onDropItem = { viewModel.dropPackItem(it) },
            fuel = uiState.survivalFuel,
            onUseFuelCan = { viewModel.useFuelCan() },
            bleeding = uiState.survivalBleeding,
            onUseBandage = { viewModel.useBandage() },
            woundDirt = uiState.survivalWoundDirt,
            onDisinfect = { viewModel.disinfectWound() },
            onSuture = { viewModel.sutureWound() },
            carHealth = uiState.survivalVehicleHealth,
            boards = uiState.survivalBoards,
            onRepairCar = { viewModel.repairVehicle() },
            onRepairWithPart = { viewModel.repairVehicleWithPart() },
            onPlant = { viewModel.plantSeed() },
            onBuildBarrel = { viewModel.buildBarrel() },
            onBuildFence = { viewModel.buildFence() },
            onDismantleCar = { viewModel.dismantleNearestCar() },
            onReadMap = { viewModel.readMap() },
            torchLit = uiState.survivalTorch,
            onLightTorch = { viewModel.lightTorch() },
            coatWear = uiState.survivalCoatWear,
            grime = uiState.survivalGrime,
            onWash = { viewModel.washSelf() },
            radioOn = uiState.survivalRadio,
            carBattery = uiState.survivalVehicleBattery,
            onReplaceBattery = { viewModel.replaceBattery() },
            onToggleRadio = { viewModel.toggleRadio() },
            sneaking = uiState.survivalSneaking,
            onToggleSneak = { viewModel.toggleSneak() },
            hunger = uiState.survivalNeeds.hunger,
            thirst = uiState.survivalNeeds.thirst,
            onEatRaw = { viewModel.eatRaw() },
            onDrinkDirty = { viewModel.drinkDirty() },
            onMendCoat = { viewModel.mendCoat() },
            flashlightOn = uiState.survivalFlashlight,
            flashlightCharge = uiState.survivalFlashlightCharge,
            onToggleFlashlight = { viewModel.toggleFlashlight() },
            onSwapBatteries = { viewModel.swapBatteries() },
            energy = uiState.survivalNeeds.energy,
            onSleep = { viewModel.startSleep() },
            onRest = { viewModel.startTraining(ovh.gabrielhuav.pow.domain.models.survival.TrainKind.REST) },
            onTrain = { viewModel.startTraining(ovh.gabrielhuav.pow.domain.models.survival.TrainKind.FITNESS) },
            onReadBook = { viewModel.startTraining(ovh.gabrielhuav.pow.domain.models.survival.TrainKind.BOOK) },
            skills = uiState.survivalSkills,
            occupation = uiState.survivalOccupation,
            onChooseOccupation = { viewModel.chooseSurvivalOccupation(it) },
            onCraftNailBat = { viewModel.startCraft(ovh.gabrielhuav.pow.domain.models.survival.Recipe.PALO_CLAVOS) },
            fractured = uiState.survivalFractured,
            onCraftSplint = { viewModel.startCraft(ovh.gabrielhuav.pow.domain.models.survival.Recipe.FERULA) },
            onCraftCampfire = { viewModel.startCraft(ovh.gabrielhuav.pow.domain.models.survival.Recipe.FOGATA) },
            onCraftTrap = { viewModel.startCraft(ovh.gabrielhuav.pow.domain.models.survival.Recipe.TRAMPA) },
            coat = uiState.survivalCoat,
            gear = uiState.survivalGear,
        )
    }
}
