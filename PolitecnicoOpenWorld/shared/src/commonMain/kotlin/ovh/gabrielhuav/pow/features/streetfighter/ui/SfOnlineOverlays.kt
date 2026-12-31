package ovh.gabrielhuav.pow.features.streetfighter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import ovh.gabrielhuav.pow.domain.platform.sfDescubrimientoLanDisponible
import ovh.gabrielhuav.pow.domain.streetfighter.SfLanIp
import ovh.gabrielhuav.pow.features.streetfighter.data.SfBtDevice
import ovh.gabrielhuav.pow.features.streetfighter.data.SfLanGame
import ovh.gabrielhuav.pow.features.streetfighter.data.SfRoomSummary
import ovh.gabrielhuav.pow.features.streetfighter.data.SfTheme
import ovh.gabrielhuav.pow.features.streetfighter.viewmodel.SfOnlineStatus
import ovh.gabrielhuav.pow.features.streetfighter.viewmodel.StreetFighterState
import ovh.gabrielhuav.pow.shared.recursos.*
import ovh.gabrielhuav.pow.ui.components.PowButton

@Composable
internal fun SfOnlineStatusContent(
    state: StreetFighterState,
    theme: SfTheme,
    lowEnd: Boolean,
    controller: StreetFighterController,
) {
    when (state.onlineStatus) {
        SfOnlineStatus.CONNECTING -> OnlineInfoOverlay(
            title = stringResource(Res.string.sf_mp_connecting_title),
            subtitle = stringResource(
                when {
                    (state.btMode || state.lanMode) && state.btHandshaking ->
                        Res.string.sf_bt_handshake_sub
                    state.lanMode -> Res.string.sf_lan_connecting_sub
                    state.btMode -> Res.string.sf_bt_connecting_sub
                    state.onlineWaking -> Res.string.sf_mp_connecting_sub
                    else -> Res.string.sf_mp_connecting_fast
                },
            ),
            onCancel = controller::cancelOnline,
        )
        SfOnlineStatus.WAITING_OPPONENT -> if (state.lanMode) {
            val ips = state.lanLocalIps.ifEmpty { listOfNotNull(state.lanLocalIp) }
            OnlineInfoOverlay(
                title = stringResource(Res.string.sf_lan_host_title),
                subtitle = if (ips.isNotEmpty()) {
                    stringResource(Res.string.sf_lan_host_sub, ips.joinToString("  •  "))
                } else {
                    stringResource(Res.string.sf_lan_no_ip)
                },
                onCancel = controller::cancelOnline,
            )
        } else if (state.btMode) {
            OnlineInfoOverlay(
                title = stringResource(Res.string.sf_bt_host_title),
                subtitle = stringResource(Res.string.sf_bt_host_sub),
                onCancel = controller::cancelOnline,
            )
        } else if (state.roomCode != null) {
            OnlineInfoOverlay(
                title = stringResource(Res.string.sf_mp_room, state.roomCode),
                subtitle = stringResource(Res.string.sf_mp_waiting_sub),
                onCancel = controller::cancelOnline,
            )
        } else {
            PublicQueueOverlay(
                rooms = state.activeRooms,
                queueCount = state.queueCount,
                awaitingHost = state.awaitingJoinOk,
                notice = state.queueNotice,
                onJoinRoom = controller::requestJoinRoom,
                onCancel = controller::cancelOnline,
            )
        }
        SfOnlineStatus.SELECTING -> CharacterSelectOverlay(
            fighters = controller.selectableFighters(),
            lockedFighters = controller.lockedFighters(),
            subtitle = stringResource(Res.string.sf_mp_pick_sub, state.roomCode ?: ""),
            onSelect = { controller.selectCharacter(it) },
            lowEnd = lowEnd,
            isActuallyUnlocked = controller::isFighterActuallyUnlocked,
        )
        SfOnlineStatus.WAITING_MAP -> if (state.isHost) {
            StageSelectOverlay(
                theme = theme,
                unlockedMaps = if (controller.devUnlockAll()) null else controller.unlockedMaps(),
                onSelect = controller::chooseMapOnline,
                onBack = null,
                lowEnd = lowEnd,
            )
        } else {
            OnlineInfoOverlay(
                title = stringResource(Res.string.sf_mp_room, state.roomCode ?: ""),
                subtitle = stringResource(Res.string.sf_mp_host_choosing_map),
                onCancel = controller::cancelOnline,
            )
        }
        else -> Unit
    }
}

/** Acciones que requieren permisos y un adaptador Bluetooth en Android. */
class SfBluetoothActions(
    val host: () -> Unit,
    val scan: () -> Unit,
    val reconnect: (String) -> Unit,
)

@Composable
internal fun SfOnlinePlatformOverlays(
    state: StreetFighterState,
    showOnlineMenu: Boolean,
    onShowOnlineMenuChange: (Boolean) -> Unit,
    controller: StreetFighterController,
    bluetooth: SfBluetoothActions? = null,
) {
    if (showOnlineMenu && state.onlineStatus == SfOnlineStatus.OFF) {
        fun closeMenu() = onShowOnlineMenuChange(false)
        fun menuAction(action: () -> Unit): () -> Unit = {
            closeMenu()
            action()
        }
        OnlineMenuOverlay(
            onCreate = menuAction { controller.startOnline(create = true) },
            onJoin = { code ->
                closeMenu()
                controller.startOnline(create = false, code = code)
            },
            onQuickMatch = menuAction(controller::startOnlineQuick),
            onBtHost = bluetooth?.host?.let(::menuAction),
            onBtScan = bluetooth?.scan?.let(::menuAction),
            onLanHost = menuAction(controller::startLanHost),
            onLanJoin = { ip ->
                closeMenu()
                controller.connectLanHost(ip)
            },
            lanDiscovered = if (sfDescubrimientoLanDisponible()) state.lanDiscovered else null,
            onLanScanStart = controller::startLanDiscovery,
            onLanScanStop = controller::stopLanDiscovery,
            onDismiss = ::closeMenu,
        )
    }
    if (bluetooth != null && state.btPicking) {
        BtDevicePickerOverlay(state.btDevices, controller::connectBtDevice, controller::cancelBtScan)
    }
    if (state.joinRequestPending) {
        JoinRequestOverlay(
            onAccept = { controller.respondJoin(true) },
            onReject = { controller.respondJoin(false) },
        )
    }
    if (state.onlineStatus == SfOnlineStatus.OFF && state.btError != null) {
        LocalConnectionRetryOverlay(
            titleRes = if (state.lanMode) Res.string.sf_lan_error_title else Res.string.sf_bt_error_title,
            error = state.btError,
            hintRes = if (state.lanMode) Res.string.sf_lan_error_hint else Res.string.sf_bt_error_hint,
            onRetry = {
                when {
                    state.lanMode && state.lanHostAddress != null -> controller.connectLanHost(state.lanHostAddress)
                    state.lanMode -> controller.startLanHost()
                    state.btRetryAddress != null -> bluetooth?.reconnect?.invoke(state.btRetryAddress)
                    else -> bluetooth?.host?.invoke()
                }
            },
            onCancel = controller::dismissBtError,
        )
    } else if (state.onlineStatus == SfOnlineStatus.OFF && state.onlineError != null && !state.btPicking) {
        AlertDialog(
            onDismissRequest = controller::cancelOnline,
            title = { Text(stringResource(Res.string.sf_mp_title)) },
            text = { Text(state.onlineError) },
            confirmButton = {
                TextButton(onClick = controller::cancelOnline) { Text(stringResource(Res.string.sf_mp_cancel)) }
            },
        )
    }
}

@Composable
fun OnlineMenuOverlay(
    onCreate: () -> Unit,
    onJoin: (String) -> Unit,
    onQuickMatch: () -> Unit,
    onBtHost: (() -> Unit)?,
    onBtScan: (() -> Unit)?,
    onLanHost: () -> Unit,
    onLanJoin: (String) -> Unit,
    lanDiscovered: List<SfLanGame>?,
    onLanScanStart: () -> Unit,
    onLanScanStop: () -> Unit,
    onDismiss: () -> Unit,
) {
    var code by remember { mutableStateOf("") }
    var lanIp by remember { mutableStateOf("") }
    // 🆕 (2026-07-26) Mientras el menú online está abierto, escucha balizas LAN (autodescubrimiento).
    if (lanDiscovered != null) {
        DisposableEffect(Unit) {
            onLanScanStart()
            onDispose { onLanScanStop() }
        }
    }
    Box(
        // Opaco: con transparencia se leían los botones del menú de modos detrás del diálogo.
        modifier = Modifier.fillMaxSize().background(Color(0xFF101018)),
        contentAlignment = Alignment.Center,
    ) {
        // Cancelar queda fuera del scroll para que el error de IP no lo oculte en landscape.
        // Márgenes laterales de la zona segura: en un iPhone en horizontal el campo "Código"
        // quedaba pegado al borde, debajo de la Dynamic Island (1.0.1).
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = 16.dp)
                .imePadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(Res.string.sf_mp_title),
                    color = Color(0xFFD4AF37),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 3.sp,
                )
                Spacer(modifier = Modifier.height(16.dp))
                PowButton(text = stringResource(Res.string.sf_mp_public), onClick = onQuickMatch)
                Spacer(modifier = Modifier.height(10.dp))
                PowButton(text = stringResource(Res.string.sf_mp_create), onClick = onCreate)
                Spacer(modifier = Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it.uppercase().take(4) },
                        label = { Text(stringResource(Res.string.sf_mp_code_label)) },
                        singleLine = true,
                        modifier = Modifier.width(140.dp),
                        // Paridad con el tema vino/dorado del modo (no el M3 default morado)
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFFD4AF37),
                            unfocusedBorderColor = Color(0xFF6B1C3A),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            cursorColor = Color(0xFFD4AF37),
                            focusedLabelColor = Color(0xFFD4AF37),
                            unfocusedLabelColor = Color.White.copy(alpha = 0.6f),
                        ),
                    )
                    PowButton(
                        text = stringResource(Res.string.sf_mp_join),
                        onClick = { if (code.length == 4) onJoin(code) },
                        enabled = code.length == 4,
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                if (onBtHost != null && onBtScan != null) {
                    // ─── BLUETOOTH (sin internet): anfitrión visible / buscar al anfitrión ───
                    Text(
                        text = stringResource(Res.string.sf_bt_section),
                        color = Color(0xFFD4AF37).copy(alpha = 0.8f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PowButton(text = stringResource(Res.string.sf_bt_host), onClick = onBtHost, modifier = Modifier.weight(1f))
                        PowButton(text = stringResource(Res.string.sf_bt_scan), onClick = onBtScan, modifier = Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
                // ─── 🆕 SERVIDOR LOCAL (LAN): el jugador hostea su sala en la misma red Wi-Fi ───
                Text(
                    text = stringResource(Res.string.sf_lan_section),
                    color = Color(0xFFD4AF37).copy(alpha = 0.8f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                )
                Spacer(modifier = Modifier.height(8.dp))
                PowButton(text = stringResource(Res.string.sf_lan_host), onClick = onLanHost)
                Spacer(modifier = Modifier.height(10.dp))
                if (lanDiscovered != null) {
                    // 🆕 (2026-07-26) AUTODESCUBRIMIENTO: partidas encontradas en la MISMA red Wi-Fi (sin
                    // teclear IP). Tocar una tarjeta se une directo por la IP de su baliza.
                    Text(
                        text = stringResource(Res.string.sf_lan_discovered_label),
                        color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, letterSpacing = 1.sp,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    if (lanDiscovered.isEmpty()) {
                        Text(
                            text = stringResource(Res.string.sf_lan_searching),
                            color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp,
                        )
                    } else {
                        lanDiscovered.forEach { game ->
                            PowButton(text = "▶  ${game.name}", onClick = { onLanJoin(game.ip) })
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(Res.string.sf_lan_or_ip),
                        color = Color.White.copy(alpha = 0.5f), fontSize = 11.sp,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
                val lanIpValid = SfLanIp.esIpv4Valida(lanIp)
                val lanIpShowError = SfLanIp.debeMostrarError(lanIp)
                Row(
                    modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = lanIp,
                        onValueChange = { lanIp = SfLanIp.filtrarEntrada(it) },
                        label = { Text(stringResource(Res.string.sf_lan_ip_label)) },
                        singleLine = true,
                        // Teclado con números y separador: antes abría el de letras.
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = lanIpShowError,
                        supportingText = if (lanIpShowError) {
                            { Text(stringResource(Res.string.sf_lan_ip_invalid)) }
                        } else {
                            null
                        },
                        modifier = Modifier.weight(1f).testTag("sf-lan-ip"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFFD4AF37),
                            unfocusedBorderColor = Color(0xFF6B1C3A),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            cursorColor = Color(0xFFD4AF37),
                            focusedLabelColor = Color(0xFFD4AF37),
                            unfocusedLabelColor = Color.White.copy(alpha = 0.6f),
                            errorBorderColor = Color(0xFFFF6B6B),
                            errorTextColor = Color.White,
                            errorLabelColor = Color(0xFFFF6B6B),
                            errorSupportingTextColor = Color(0xFFFF6B6B),
                            errorCursorColor = Color(0xFFFF6B6B),
                        ),
                    )
                    PowButton(
                        text = stringResource(Res.string.sf_mp_join),
                        onClick = { if (SfLanIp.esIpv4Valida(lanIp)) onLanJoin(lanIp) },
                        enabled = lanIpValid,
                        modifier = Modifier.width(112.dp).padding(top = 8.dp).testTag("sf-lan-join"),
                    )
                }
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.padding(vertical = 8.dp).testTag("sf-online-cancel"),
            ) {
                Text(stringResource(Res.string.sf_mp_cancel), color = Color(0xFFD4AF37))
            }
        }
    }
}

@Composable
private fun OnlineInfoOverlay(title: String, subtitle: String, onCancel: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xF0101018)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = title,
                color = Color(0xFFD4AF37),
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 4.sp,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(300.dp),
            )
            Spacer(modifier = Modifier.height(14.dp))
            TextButton(onClick = onCancel) { Text(stringResource(Res.string.sf_mp_cancel), color = Color(0xFFD4AF37)) }
        }
    }
}

// ------------------------------------------------------------------
// LISTA DE ESPERA de la sala pública: resumen de partidas + salas activas
// como tarjetas; las que están en 'waiting' (falta rival) son TOCABLES y
// te unen directo (pendientes 2 y 3 del AUDIT: lista rica + refresh 5 s).
// ------------------------------------------------------------------

@Composable
private fun PublicQueueOverlay(
    rooms: List<SfRoomSummary>,
    queueCount: Int?,
    awaitingHost: Boolean,
    notice: String?,
    onJoinRoom: (String) -> Unit,
    onCancel: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xF0101018)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(Res.string.sf_mp_queue_title),
                color = Color(0xFFD4AF37),
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 4.sp,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(
                    if (awaitingHost) Res.string.sf_mp_awaiting_host else Res.string.sf_mp_queue_sub,
                ),
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(300.dp),
            )
            // Aviso del lobby (p. ej. "el anfitrión rechazó tu solicitud")
            notice?.let {
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = it, color = Color(0xFFFFB74D), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            // Resumen (LIST_ROOMS): null = aún sin datos del servidor
            queueCount?.let { q ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(Res.string.sf_mp_rooms_summary, rooms.size, q),
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 11.sp,
                )
            }
            if (rooms.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rooms.forEach { room ->
                        RoomCard(room = room, enabled = !awaitingHost, onJoin = onJoinRoom)
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            TextButton(onClick = onCancel) { Text(stringResource(Res.string.sf_mp_cancel), color = Color(0xFFD4AF37)) }
        }
    }
}

@Composable
private fun RoomCard(room: SfRoomSummary, enabled: Boolean, onJoin: (String) -> Unit) {
    // Solo se puede SOLICITAR entrar a salas en 'waiting' con hueco (el anfitrión decide)
    val joinable = enabled && room.phase == "waiting" && room.players < 2
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (joinable) Color(0xFF6B1C3A) else Color(0xFF23233A))
            .let { m -> if (joinable) m.clickable { onJoin(room.code) } else m }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = room.code,
            color = if (joinable) Color(0xFFD4AF37) else Color.White.copy(alpha = 0.6f),
            fontSize = 18.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 2.sp,
        )
        Text(
            text = stringResource(if (joinable) Res.string.sf_mp_room_waiting else Res.string.sf_mp_room_busy),
            color = Color.White.copy(alpha = if (joinable) 0.9f else 0.5f),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

// ------------------------------------------------------------------
// (HOST) Solicitud de unión pendiente — lobby estilo AoE2: el anfitrión
// decide si el solicitante entra a la sala (ACEPTAR / RECHAZAR).
// ------------------------------------------------------------------

@Composable
private fun JoinRequestOverlay(onAccept: () -> Unit, onReject: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xB3000000)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF1A1016))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(Res.string.sf_mp_join_request),
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(280.dp),
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(modifier = Modifier.width(300.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PowButton(text = stringResource(Res.string.sf_mp_accept), onClick = onAccept, modifier = Modifier.weight(1f))
                PowButton(
                    text = stringResource(Res.string.sf_mp_reject),
                    onClick = onReject,
                    modifier = Modifier.weight(1f),
                    color = Color(0xFF2A1C21),
                )
            }
        }
    }
}

// ------------------------------------------------------------------
// Falla de conexión BLUETOOTH: overlay BLOQUEANTE (consume los toques —
// nada de tocar el selector de abajo por accidente) con el error claro
// y REINTENTAR / CANCELAR. Cancelar es la ÚNICA salida al selector.
// ------------------------------------------------------------------

@Composable
private fun LocalConnectionRetryOverlay(titleRes: StringResource, error: String, hintRes: StringResource, onRetry: () -> Unit, onCancel: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF101018)) // opaco, como el menú multijugador
            .clickable(enabled = true, onClick = {}), // bloquea los toques hacia abajo
        contentAlignment = Alignment.Center,
    ) {
        Column(
            // REINTENTAR iba de borde a borde, bajo la Dynamic Island en horizontal.
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(titleRes),
                color = Color(0xFFFFB74D),
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 3.sp,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = error,
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(320.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(hintRes),
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(320.dp),
            )
            Spacer(modifier = Modifier.height(14.dp))
            PowButton(text = stringResource(Res.string.sf_bt_retry), onClick = onRetry)
            Spacer(modifier = Modifier.height(10.dp))
            TextButton(onClick = onCancel) {
                Text(stringResource(Res.string.sf_mp_cancel), color = Color(0xFFD4AF37))
            }
        }
    }
}

// ------------------------------------------------------------------
// Selector de anfitrión BLUETOOTH: emparejados + hallados por discovery.
// ------------------------------------------------------------------

@Composable
private fun BtDevicePickerOverlay(
    devices: List<SfBtDevice>,
    onPick: (String) -> Unit,
    onCancel: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xF0101018)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(Res.string.sf_bt_pick_title),
                color = Color(0xFFD4AF37),
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 3.sp,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(Res.string.sf_bt_pick_sub),
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(300.dp),
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (devices.isEmpty()) {
                Text(
                    text = stringResource(Res.string.sf_bt_none),
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 12.sp,
                )
            } else {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    devices.forEach { dev ->
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF6B1C3A))
                                .clickable { onPick(dev.address) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = dev.name,
                                color = Color(0xFFD4AF37),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                            Text(
                                text = dev.address,
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 9.sp,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            TextButton(onClick = onCancel) { Text(stringResource(Res.string.sf_mp_cancel), color = Color(0xFFD4AF37)) }
        }
    }
}
