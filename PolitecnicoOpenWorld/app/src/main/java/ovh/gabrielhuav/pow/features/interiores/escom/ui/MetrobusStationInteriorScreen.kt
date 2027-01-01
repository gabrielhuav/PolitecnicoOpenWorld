package ovh.gabrielhuav.pow.features.interiores.escom.ui

import android.content.res.Configuration
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInQuart
import androidx.compose.animation.core.EaseOutQuart
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import ovh.gabrielhuav.pow.features.interiores.core.ui.CollisionMatrixDesignerLayer
import ovh.gabrielhuav.pow.features.interiores.core.ui.WaypointDesignerLayer
import ovh.gabrielhuav.pow.features.interiores.core.viewmodel.CameraTransform
import ovh.gabrielhuav.pow.features.interiores.core.viewmodel.DesignerTarget
import ovh.gabrielhuav.pow.features.interiores.escom.viewmodel.TransitInteriorState
import ovh.gabrielhuav.pow.features.interiores.escom.viewmodel.TransitInteriorViewModel
import ovh.gabrielhuav.pow.features.interiores.escom.viewmodel.TransitSystems
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.ActionButtonsController
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.DPadController
import ovh.gabrielhuav.pow.ui.components.JoystickController
import ovh.gabrielhuav.pow.ui.components.WithShoulderTriggers
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.PlayerAction
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.GameAction
import ovh.gabrielhuav.pow.features.settings.models.ControlType

private val MB_RED = Color(0xFFC21D24)
private const val BACKGROUND_MB_ASSET = "TRANSIT/METROBUS/inside.webp"

@Composable
fun MetrobusStationInteriorScreen(
    stationName: String,
    spawnX: Float = -1f,
    spawnY: Float = -1f,
    onExit: (String) -> Unit,
    onTeleportToStation: (String, Float, Float) -> Unit
) {
    val context = LocalContext.current
    val viewModel: TransitInteriorViewModel = androidx.hilt.navigation.compose.hiltViewModel<TransitInteriorViewModel, TransitInteriorViewModel.Factory>(
        creationCallback = { factory -> factory.create(TransitSystems.METROBUS, stationName, spawnX, spawnY) }
    )
    val state by viewModel.state.collectAsState()
    ovh.gabrielhuav.pow.features.audio.SonidoDeEstacion(
        conBoleto = state.hasRechargedTicket,
        cruzando = !state.areControlsEnabled && !state.isBoardingWalkActive && !state.isDisembarkingWalkActive && !state.isVehicle1Animating && !state.showTransitMap,
        abordando = state.isBoardingWalkActive, viajando = state.showTransitMap,
    )
    val configuration = LocalConfiguration.current
    val isPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT
    val density = LocalDensity.current

    var background by remember { mutableStateOf<ImageBitmap?>(null) }
    var bus1Bitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var bus2Bitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(BACKGROUND_MB_ASSET) {
        withContext(Dispatchers.IO) {
            try { context.assets.open(BACKGROUND_MB_ASSET).use { background = BitmapFactory.decodeStream(it)?.asImageBitmap() } } catch (_: Exception) {}
            try { context.assets.open("TRANSIT/METROBUS/bus1.webp").use { bus1Bitmap = BitmapFactory.decodeStream(it)?.asImageBitmap() } } catch (_: Exception) {}
            try { context.assets.open("TRANSIT/METROBUS/bus2.webp").use { bus2Bitmap = BitmapFactory.decodeStream(it)?.asImageBitmap() } } catch (_: Exception) {}
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json"))
        { uri -> uri?.let { viewModel.exportMatricesToUri(it) } }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument())
        { uri -> uri?.let { viewModel.importMatricesFromUri(it) } }
    val exportWpLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json"))
        { uri -> uri?.let { viewModel.exportWaypointsToUri(it) } }
    val importWpLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument())
        { uri -> uri?.let { viewModel.importWaypointsFromUri(it) } }
    val exportGlobalWpLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json"))
        { uri -> uri?.let { viewModel.exportGlobalWaypointsToUri(it) } }
    val importGlobalWpLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument())
        { uri -> uri?.let { viewModel.importGlobalWaypointsFromUri(it) } }

    ovh.gabrielhuav.pow.ui.components.ConfirmLeaveOnBack { onExit(stationName) }

    LaunchedEffect(state.exitStationRequested) {
        if (state.exitStationRequested) {
            viewModel.consumeExitStation()
            onExit(stationName)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0D0202))) {

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val viewW = with(density) { maxWidth.toPx() }
            val viewH = with(density) { maxHeight.toPx() }

            val bgImg = background
            val worldW = bgImg?.width?.toFloat() ?: 1920f
            val worldH = bgImg?.height?.toFloat() ?: 1080f

            // El bus llega desde la IZQUIERDA (animación horizontal, diferente al metro vertical)
            val bus1XOffset = remember { Animatable(-worldW) }
            val bus2XOffset = remember { Animatable(worldW) }

            LaunchedEffect(state.isVehicle1Animating, state.spawnWithAnimation) {
                if (state.isVehicle1Animating || state.spawnWithAnimation) {
                    bus1XOffset.snapTo(-worldW)
                    bus1XOffset.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 1800, easing = EaseOutQuart)
                    )
                    viewModel.onVehicle1AnimationFinished()
                }
            }

            LaunchedEffect(state.isVehicle1Departing) {
                if (state.isVehicle1Departing) {
                    bus1XOffset.snapTo(0f)
                    bus1XOffset.animateTo(
                        targetValue = worldW,
                        animationSpec = tween(durationMillis = 2000, easing = EaseInQuart)
                    )
                }
            }

            var isBus2Visible by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                while (true) {
                    isBus2Visible = true
                    bus2XOffset.snapTo(worldW)
                    bus2XOffset.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 1800, easing = EaseOutQuart)
                    )
                    delay(5000)
                    bus2XOffset.animateTo(
                        targetValue = -worldW,
                        animationSpec = tween(durationMillis = 1800, easing = EaseInQuart)
                    )
                    isBus2Visible = false
                    delay(6000)
                }
            }

            val playerWorldX = state.playerX * worldW
            val playerWorldY = state.playerY * worldH

            val zoom = 1.0f
            val cam = computeMetrobusCam(playerWorldX, playerWorldY, worldW, worldH, viewW, viewH, zoom)

            fun toScreenX(nx: Float) = cam.offsetX + (nx * worldW) * cam.scale
            fun toScreenY(ny: Float) = cam.offsetY + (ny * worldH) * cam.scale

            // Fondo
            if (bgImg != null) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    translate(cam.offsetX, cam.offsetY) {
                        scale(cam.scale, cam.scale, pivot = Offset.Zero) {
                            drawImage(bgImg, dstOffset = IntOffset.Zero, dstSize = IntSize(worldW.toInt(), worldH.toInt()))

                            // Bus 2 (fondo - llega desde derecha)
                            if (isBus2Visible) {
                                bus2Bitmap?.let { b2 ->
                                    drawImage(
                                        image = b2,
                                        dstOffset = IntOffset(bus2XOffset.value.toInt(), 0),
                                        dstSize = IntSize(worldW.toInt(), worldH.toInt())
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Modo diseñador – matriz
            CollisionMatrixDesignerLayer(
                enabled = state.designerMode && state.designerTarget == DesignerTarget.MATRIX,
                rows = state.designerRows,
                worldWidth = worldW, worldHeight = worldH,
                camOffsetX = cam.offsetX, camOffsetY = cam.offsetY, camScale = cam.scale,
                onPaintWorld = { x, y -> viewModel.paintCellAtWorld(x / worldW, y / worldH) },
                modifier = Modifier.matchParentSize()
            )

            // Modo diseñador – waypoints
            WaypointDesignerLayer(
                enabled = state.designerMode && state.designerTarget == DesignerTarget.WAYPOINTS,
                doors = state.doors,
                selectedIndex = state.selectedDoorIndex,
                worldWidth = worldW, worldHeight = worldH,
                camOffsetX = cam.offsetX, camOffsetY = cam.offsetY, camScale = cam.scale,
                onSelectWorld = { x, y -> viewModel.selectDoor(x / worldW, y / worldH) },
                onDragWorld = { x, y -> viewModel.dragDoor(x / worldW, y / worldH) },
                modifier = Modifier.matchParentSize()
            )

            // Jugador
            val playerSizePx = 300f * cam.scale
            val playerPxX = toScreenX(state.playerX)
            val playerPxY = toScreenY(state.playerY)

            if (state.isPlayerVisible) {
                Box(
                    modifier = Modifier
                        .absoluteOffset(
                            x = with(density) { playerPxX.toDp() } - with(density) { (playerSizePx / 2).toDp() },
                            y = with(density) { playerPxY.toDp() } - with(density) { (playerSizePx / 2).toDp() }
                        )
                        .size(with(density) { playerSizePx.toDp() })
                ) {
                    MetrobusPlayerSprite(state)
                }
            }

            // Bus 1 (frente – llega desde izquierda, pasa delante del jugador)
            val isBus1Visible = state.isVehicle1Animating || state.spawnWithAnimation ||
                    state.showTransitMap || state.isVehicle1Departing ||
                    state.isBoardingWalkActive || state.isDisembarkingWalkActive
            if (isBus1Visible && bus1Bitmap != null) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    translate(cam.offsetX, cam.offsetY) {
                        scale(cam.scale, cam.scale, pivot = Offset.Zero) {
                            bus1Bitmap?.let { b1 ->
                                drawImage(
                                    image = b1,
                                    dstOffset = IntOffset(bus1XOffset.value.toInt(), 0),
                                    dstSize = IntSize(worldW.toInt(), worldH.toInt())
                                )
                            }
                        }
                    }
                }
            }
        }

        if (background == null) {
            Box(Modifier.fillMaxSize(), Alignment.Center) {
                CircularProgressIndicator(color = MB_RED)
            }
        }

        // Controles
        if (!state.designerMode) {
            val sidePadding = if (isPortrait) 8.dp else 32.dp
            val bottomPadding = if (isPortrait) 32.dp else 20.dp
            val maxScale = if (isPortrait) 0.95f else 1.3f
            val ctrlScale = state.controlsScale.coerceIn(0.6f, maxScale)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(bottom = bottomPadding, start = sidePadding, end = sidePadding)
                    .systemBarsPadding()
                    .graphicsLayer { alpha = if (state.areControlsEnabled) 1f else 0.4f },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val movement = @Composable {
                    // 🆕 (2026-07-26) Gatillos L1/L2/R1/R2 opcionales (Ajustes → Interfaz, OFF por defecto).
            // Con la opción apagada esto no dibuja NADA extra y el HUD queda igual que siempre.
                    WithShoulderTriggers(isLeft = !state.swapControls, scale = ctrlScale) {
                        if (state.controlType == ControlType.DPAD)
                            DPadController(modifier = Modifier.scale(ctrlScale), onDirectionPressed = { viewModel.moveDirection(it) })
                        else
                            JoystickController(modifier = Modifier.scale(ctrlScale), onMove = { viewModel.moveByAngle(it) })
                    }
                }
                val actions = @Composable {
                    // 🆕 (2026-07-26) Gatillos L1/L2/R1/R2 opcionales (Ajustes → Interfaz, OFF por defecto).
            // Con la opción apagada esto no dibuja NADA extra y el HUD queda igual que siempre.
                    WithShoulderTriggers(isLeft = state.swapControls, scale = ctrlScale) {
                        ActionButtonsController(
                            modifier = Modifier.scale(ctrlScale),
                            onActionChanged = { action, pressed ->
                                when (action) {
                                    GameAction.A -> viewModel.setRunning(pressed)
                                    GameAction.X -> if (pressed) viewModel.interactWithHotspot()
                                    else -> {}
                                }
                            },
                        )
                    }
                }
                if (state.swapControls) { actions(); movement() } else { movement(); actions() }
            }
        }

        // Prompt de interacción
        if (!state.designerMode) {
            state.activeDoor?.let { door ->
                Box(Modifier.fillMaxSize().padding(top = 110.dp), Alignment.TopCenter) {
                    Text(
                        text = androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.int_press_x_door, door.label.uppercase()),
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp,
                        modifier = Modifier
                            .background(MB_RED.copy(alpha = 0.88f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 18.dp, vertical = 9.dp)
                    )
                }
            }
        }

        // Toast mensajes
        state.messageToast?.let { msg ->
            Box(Modifier.fillMaxWidth().padding(top = 80.dp), contentAlignment = Alignment.TopCenter) {
                Text(
                    text = msg,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .background(Color(0xAA000000), RoundedCornerShape(8.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        // Barra superior
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .systemBarsPadding()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { onExit(stationName) },
                modifier = Modifier.background(Color.Black.copy(alpha = 0.6f), CircleShape)
            ) {
                Icon(Icons.Default.ArrowBack, androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.cd_exit), tint = Color.White)
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.int_metrobus_header, stationName).uppercase(),
                color = MB_RED,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        // Botón Diseñador
        IconButton(
            onClick = { viewModel.toggleDesignerMode() },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .systemBarsPadding()
                .padding(12.dp)
                .background(Color.White.copy(alpha = 0.85f), CircleShape)
        ) {
            Icon(Icons.Default.Architecture, androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.int_designer), tint = Color.Black)
        }

        // Toolbar Diseñador
        if (state.designerMode) {
            val gridRows = state.designerRows.size
            val gridCols = state.designerRows.maxOfOrNull { it.length } ?: 0
            MetrobusDesignerToolbar(
                target = state.designerTarget,
                brushWall = state.designerBrushWall,
                dirty = state.designerDirty,
                roomName = stationName,
                hasSelectedDoor = state.selectedDoorIndex != -1,
                gridCols = gridCols,
                gridRows = gridRows,
                onResize = viewModel::resizeDesignerMatrixBy,
                onResizeWaypoint = viewModel::resizeDoor,
                onSelectTarget = viewModel::setDesignerTarget,
                onBrush = viewModel::setDesignerBrushWall,
                onSave = viewModel::saveDesignerMatrix,
                onReset = viewModel::resetDesignerMatrix,
                onExport = {
                    if (state.designerTarget == DesignerTarget.WAYPOINTS)
                        exportWpLauncher.launch("metrobus_waypoints_$stationName.json")
                    else
                        exportLauncher.launch("metrobus_matrix_$stationName.json")
                },
                onImport = {
                    if (state.designerTarget == DesignerTarget.WAYPOINTS)
                        importWpLauncher.launch(arrayOf("application/json"))
                    else
                        importLauncher.launch(arrayOf("application/json"))
                },
                onExit = viewModel::toggleDesignerMode,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        if (state.showTransitMap) {
            MetrobusMapOverlay(
                state = state,
                viewModel = viewModel,
                onTeleportToStation = onTeleportToStation,
                onExportGlobal = { exportGlobalWpLauncher.launch("metrobus_global_waypoints.json") },
                onImportGlobal = { importGlobalWpLauncher.launch(arrayOf("application/json")) }
            )
        }
    }
}

@Composable
private fun MetrobusDesignerToolbar(
    target: DesignerTarget,
    brushWall: Boolean,
    dirty: Boolean,
    roomName: String,
    hasSelectedDoor: Boolean,
    gridCols: Int,
    gridRows: Int,
    onResize: (Int, Int) -> Unit,
    onResizeWaypoint: (Float, Float) -> Unit = { _, _ -> },
    onSelectTarget: (DesignerTarget) -> Unit,
    onBrush: (Boolean) -> Unit,
    onSave: () -> Unit,
    onReset: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isWaypoints = target == DesignerTarget.WAYPOINTS
    Column(
        modifier = modifier
            .systemBarsPadding()
            .padding(12.dp)
            .fillMaxWidth(0.96f)
            .background(Color(0xFF1E0808).copy(alpha = 0.95f), RoundedCornerShape(12.dp))
            .border(1.dp, MB_RED, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.int_designer_metrobus, roomName.uppercase()),
            color = MB_RED, fontWeight = FontWeight.Bold, fontSize = 12.sp
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MbToolButton(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.int_matrix), !isWaypoints, Color(0xFF3A86FF), Modifier.weight(1f)) { onSelectTarget(DesignerTarget.MATRIX) }
            MbToolButton(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.int_waypoints), isWaypoints, MB_RED, Modifier.weight(1f)) { onSelectTarget(DesignerTarget.WAYPOINTS) }
        }
        Text(
            if (isWaypoints)
                if (hasSelectedDoor) androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.int_drag_door)
                else androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.int_touch_door)
            else androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.int_grid_paint),
            color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp
        )
        if (isWaypoints && hasSelectedDoor) {
            Text(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.int_waypoint_size), color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MbToolButton(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.int_w_minus), false, MB_RED, Modifier.weight(1f)) { onResizeWaypoint(-0.02f, 0f) }
                MbToolButton(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.int_w_plus), false, MB_RED, Modifier.weight(1f)) { onResizeWaypoint(0.02f, 0f) }
                MbToolButton(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.int_h_minus), false, MB_RED, Modifier.weight(1f)) { onResizeWaypoint(0f, -0.02f) }
                MbToolButton(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.int_h_plus), false, MB_RED, Modifier.weight(1f)) { onResizeWaypoint(0f, 0.02f) }
            }
        }
        if (!isWaypoints) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MbToolButton(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.int_wall), brushWall, Color(0xFFD32F2F), Modifier.weight(1f)) { onBrush(true) }
                MbToolButton(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.int_erase), !brushWall, Color(0xFF4CAF50), Modifier.weight(1f)) { onBrush(false) }
            }
            Text(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.int_size_grid, gridCols, gridRows), color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MbToolButton(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.int_col_minus), false, Color(0xFF3A86FF), Modifier.weight(1f)) { onResize(-1, 0) }
                MbToolButton(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.int_col_plus), false, Color(0xFF3A86FF), Modifier.weight(1f)) { onResize(1, 0) }
                MbToolButton(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.int_row_minus), false, Color(0xFF3A86FF), Modifier.weight(1f)) { onResize(0, -1) }
                MbToolButton(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.int_row_plus), false, Color(0xFF3A86FF), Modifier.weight(1f)) { onResize(0, 1) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = onSave, modifier = Modifier.weight(1f).height(40.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50)), shape = RoundedCornerShape(8.dp)) {
                Text(if (dirty) androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.int_save_unsaved) else androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.int_save), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Button(onClick = onReset, modifier = Modifier.weight(1f).height(40.dp), colors = ButtonDefaults.buttonColors(containerColor = MB_RED), shape = RoundedCornerShape(8.dp)) {
                Text(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.ig_reset), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = onExport, modifier = Modifier.weight(1f).height(40.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2196F3)), shape = RoundedCornerShape(8.dp)) {
                Text(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.ig_export), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Button(onClick = onImport, modifier = Modifier.weight(1f).height(40.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF9C27B0)), shape = RoundedCornerShape(8.dp)) {
                Text(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.ig_import), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onExit, modifier = Modifier.height(40.dp)) {
                Text(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.ig_exit), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun MbToolButton(label: String, selected: Boolean, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier.height(40.dp),
        colors = ButtonDefaults.buttonColors(containerColor = if (selected) color else Color(0xFF2A0A0A)),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

private fun computeMetrobusCam(
    playerX: Float, playerY: Float, worldW: Float, worldH: Float,
    viewW: Float, viewH: Float, zoom: Float
): CameraTransform {
    if (viewW <= 0f || viewH <= 0f) return CameraTransform(0f, 0f, 1f)
    val scale = (viewH / worldH) * zoom
    val scaledW = worldW * scale
    val scaledH = worldH * scale
    var offsetX = viewW / 2f - playerX * scale
    var offsetY = viewH / 2f - playerY * scale
    offsetX = if (scaledW <= viewW) (viewW - scaledW) / 2f else offsetX.coerceIn(viewW - scaledW, 0f)
    offsetY = if (scaledH <= viewH) (viewH - scaledH) / 2f else offsetY.coerceIn(viewH - scaledH, 0f)
    return CameraTransform(offsetX, offsetY, scale)
}

@Composable
private fun MetrobusPlayerSprite(state: TransitInteriorState) {
    val context = LocalContext.current
    val action = state.playerAction
    val isFacingRight = state.isFacingRight
    val skin = state.selectedSkin

    // AUDIO de pasos en la estación de metrobús (su VM no toca SoundManager). El game loop del mapa global
    // está gateado (worldMapForeground=false en interiores) → no interfiere. onDispose para al salir.
    val soundManager = remember { ovh.gabrielhuav.pow.features.audio.SoundManager.getInstance(context) }
    LaunchedEffect(action) {
        when (action) {
            PlayerAction.WALK -> { soundManager.playWalk(); soundManager.stopRun() }
            PlayerAction.RUN  -> { soundManager.playRun(); soundManager.stopWalk() }
            else -> { soundManager.stopWalk(); soundManager.stopRun() }
        }
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { soundManager.stopWalk(); soundManager.stopRun() }
    }

    var currentFrame by remember { mutableIntStateOf(1) }
    var currentImage by remember { mutableStateOf<ImageBitmap?>(null) }
    val bitmapCache = remember { mutableMapOf<String, ImageBitmap?>() }

    LaunchedEffect(action, skin) {
        currentFrame = 1
        while (true) {
            val maxFrames = when (action) {
                PlayerAction.IDLE -> skin.idleFrames
                PlayerAction.WALK -> skin.walkFrames
                PlayerAction.SPECIAL -> skin.specialFrames
                PlayerAction.RUN -> skin.runFrames
            }
            // Respeta la skin elegida (hombre/mujer/robot…) en lugar de Lázaro fijo. Las rutas de la skin
            // apuntan a "SPRITES/PLAYER/<skin>..." (la antigua "PRINCIPAL/" estaba vacía → jugador invisible).
            val assetPath = when (action) {
                PlayerAction.IDLE    -> skin.idlePath(currentFrame)
                PlayerAction.WALK    -> skin.walkPath(currentFrame)
                PlayerAction.SPECIAL -> skin.specialPath(currentFrame)
                PlayerAction.RUN     -> skin.runPath(currentFrame)
            }
            if (!bitmapCache.containsKey(assetPath)) {
                val bmp = withContext(Dispatchers.IO) {
                    try { context.assets.open(assetPath).use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }
                    catch (e: Exception) { null }
                }
                bitmapCache[assetPath] = bmp
            }
            currentImage = bitmapCache[assetPath]
            val frameDelay = when (action) {
                PlayerAction.IDLE -> 1000L
                PlayerAction.WALK -> 100L
                PlayerAction.RUN  -> 100L
                PlayerAction.SPECIAL -> 300L
            }
            delay(frameDelay)
            currentFrame = (currentFrame % maxFrames) + 1
        }
    }

    val img = currentImage
    if (img != null) {
        Image(
            bitmap = img,
            contentDescription = androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.cd_metrobus_player),
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { scaleX = if (isFacingRight) 1f else -1f }
        )
    }
}
