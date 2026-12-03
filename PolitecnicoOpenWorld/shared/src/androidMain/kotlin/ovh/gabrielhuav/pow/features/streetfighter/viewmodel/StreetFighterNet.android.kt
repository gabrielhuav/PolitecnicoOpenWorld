package ovh.gabrielhuav.pow.features.streetfighter.viewmodel

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ovh.gabrielhuav.pow.features.streetfighter.data.SfBtClient
import ovh.gabrielhuav.pow.features.streetfighter.data.SfLanClient
import ovh.gabrielhuav.pow.features.streetfighter.data.SfLanDiscovery
import ovh.gabrielhuav.pow.features.streetfighter.data.SfNetMsg
import ovh.gabrielhuav.pow.features.streetfighter.data.SfWebRtcClient

/**
 * 🆕 (2026-07-26) Intenta subir la pelea a una conexión DIRECTA teléfono-a-teléfono. A partir
 * de aquí Render solo hace de CUPIDO: intercambia el SDP y los candidatos ICE de los dos y se
 * aparta. La pelea deja de dar el rodeo hasta Oregón, que era de donde salía casi todo el lag.
 *
 * Solo ONLINE: en BT/LAN los teléfonos YA están conectados directo, no hay nada que mejorar.
 * El HOST hace la oferta y el invitado contesta (si ofrecieran los dos habría colisión).
 *
 * Si algo falla —WebRTC no arranca, el NAT es simétrico, el canal se cae a media pelea— no
 * pasa NADA visible: [SfWebRtcClient] reenvía por el relay de siempre. Por eso no hace falta
 * un TURN de pago y el online sigue siendo gratis.
 */
internal actual fun StreetFighterViewModel.maybeUpgradeToP2p(offerer: Boolean) {
    val s = _state.value
    if (s.btMode || s.lanMode) return
    (webRtc as? SfWebRtcClient)?.let {
        // Ya negociado. Si el que entra es un rival NUEVO (se fue uno y llegó otro), el canal
        // directo apunta al que se fue: se marca muerto para que todo salga por el relay.
        it.markPeerChanged()
        return
    }
    val relay = relayClient ?: return
    val client = SfWebRtcClient(appContext as Context, relay, isOfferer = offerer)
    webRtc = client
    transport = client
    client.start(makeNetListener())
    Log.d(StreetFighterViewModel.SF_NET_TAG, "P2P: negociando conexión directa (offerer=$offerer)")
}
/** ANFITRIÓN Bluetooth: visible + accept; el flujo sigue como online (ROOM_CREATED "BT"). */
fun StreetFighterViewModel.startBtHost() {
    if (isOnline) return
    stopBtScanInternal()
    _state.value = _state.value.copy(
        onlineStatus = SfOnlineStatus.CONNECTING, onlineError = null, btMode = true,
        btError = null, btRetryAddress = null, btHandshaking = false,
        lanMode = false, lanLocalIp = null, lanHostAddress = null,
    )
    val client = SfBtClient(appContext as Context)
    transport = client
    client.startHost(makeNetListener())
}

/** BUSCAR RIVAL: abre el selector y llena btDevices (emparejados + discovery). */
fun StreetFighterViewModel.startBtScan() {
    if (isOnline) return
    stopBtScanInternal()
    _state.value = _state.value.copy(
        btPicking = true, btMode = true, btDevices = emptyList(), onlineError = null,
    )
    val scanner = SfBtClient(appContext as Context)
    btScanner = scanner
    val ok = scanner.startScan { dev ->
        _state.update { s ->
            if (s.btDevices.any { it.address == dev.address }) s
            else s.copy(btDevices = s.btDevices + dev)
        }
    }
    if (!ok) {
        stopBtScanInternal()
        _state.value = _state.value.copy(
            btPicking = false, btMode = false,
            onlineError = "Bluetooth apagado o no disponible: enciéndelo e intenta de nuevo.",
        )
    }
}

/** Cierra el selector de dispositivos sin conectar. */
fun StreetFighterViewModel.cancelBtScan() {
    stopBtScanInternal()
    _state.value = _state.value.copy(btPicking = false, btMode = false, btDevices = emptyList())
}

/** INVITADO Bluetooth: conecta al host elegido (el flujo sigue como online). */
fun StreetFighterViewModel.connectBtDevice(address: String) {
    if (isOnline) return
    stopBtScanInternal()
    _state.value = _state.value.copy(
        btPicking = false, onlineStatus = SfOnlineStatus.CONNECTING, onlineError = null,
        btMode = true, btError = null, btRetryAddress = address, btHandshaking = false,
        lanMode = false, lanLocalIp = null, lanHostAddress = null,
    )
    val client = SfBtClient(appContext as Context)
    transport = client
    client.connectToHost(address, makeNetListener())
}

// ══════════════════════════════════════════════════════════════════
// 🆕 SERVIDOR LOCAL (LAN/Wi-Fi): el jugador hostea su propia sala, estilo LAN party.
// Sin permisos nuevos (solo INTERNET) ni cambios de Play Console.
// ══════════════════════════════════════════════════════════════════

/** HOST LAN: abre el servidor y muestra la IP a compartir (misma red Wi-Fi/hotspot). */
actual fun StreetFighterViewModel.startLanHost() {
    if (isOnline) return
    stopBtScanInternal()
    (lanDiscovery as? SfLanDiscovery)?.close() // cierra cualquier escucha previa antes de emitir la baliza
    val ips = SfLanClient.localIpAddresses()
    _state.value = _state.value.copy(
        onlineStatus = SfOnlineStatus.CONNECTING, onlineError = null,
        btMode = false, lanMode = true,
        lanLocalIp = ips.firstOrNull(), lanLocalIps = ips, lanHostAddress = null,
        btError = null, btRetryAddress = null, btHandshaking = false,
    )
    val client = SfLanClient(appContext as Context)
    transport = client
    client.startHost(makeNetListener())
    // 🆕 (2026-07-26) Emite la baliza para que el invitado encuentre esta sala sin teclear IP.
    lanDiscovery = SfLanDiscovery(appContext as Context).also { it.startBeacon(android.os.Build.MODEL ?: "POW") }
}

/**
 * 🆕 (2026-07-26) INVITADO: escucha balizas LAN y va llenando `lanDiscovered` (tarjetas
 * tocables). Se llama al abrir la sección UNIRSE de LAN; `stopLanDiscovery` al salir/unirse.
 */
fun StreetFighterViewModel.startLanDiscovery() {
    if (isOnline) return
    (lanDiscovery as? SfLanDiscovery)?.close()
    _state.value = _state.value.copy(lanDiscovered = emptyList())
    lanDiscovery = SfLanDiscovery(appContext as Context).also { disc ->
        disc.startListening { game ->
            // Llega en hilo de fondo → re-postear a Main y deduplicar por IP.
            scope.launch {
                val cur = _state.value.lanDiscovered
                if (cur.none { it.ip == game.ip }) {
                    _state.value = _state.value.copy(lanDiscovered = cur + game)
                }
            }
        }
    }
}

/** Detiene la escucha/baliza LAN y limpia la lista de partidas halladas. */
fun StreetFighterViewModel.stopLanDiscovery() {
    (lanDiscovery as? SfLanDiscovery)?.close()
    lanDiscovery = null
    if (_state.value.lanDiscovered.isNotEmpty()) {
        _state.value = _state.value.copy(lanDiscovered = emptyList())
    }
}

/** INVITADO LAN: conecta a la IP que muestra la pantalla del host (tecleada o autodescubierta). */
actual fun StreetFighterViewModel.connectLanHost(addressRaw: String) {
    if (isOnline) return
    val address = addressRaw.trim()
    if (address.isEmpty()) return
    stopBtScanInternal()
    stopLanDiscovery() // ya elegiste una sala: deja de escuchar balizas
    _state.value = _state.value.copy(
        onlineStatus = SfOnlineStatus.CONNECTING, onlineError = null,
        btMode = false, lanMode = true,
        lanLocalIp = null, lanHostAddress = address,
        btError = null, btRetryAddress = null, btHandshaking = false,
    )
    val client = SfLanClient(appContext as Context)
    transport = client
    client.connectToHost(address, makeNetListener())
}

// Detiene los descubrimientos LOCALES en curso (scan BT + baliza/escucha LAN). Se llama en
// todos los teardown/reinicio de sesión (cancelOnline, onCleared, y al arrancar host/join).
internal actual fun StreetFighterViewModel.stopBtScanInternal() {
    (btScanner as? SfBtClient)?.stopScan()
    (btScanner as? SfBtClient)?.close()
    btScanner = null
    (lanDiscovery as? SfLanDiscovery)?.close()
    lanDiscovery = null
}

internal actual fun StreetFighterViewModel.consumePlatformSignaling(msg: SfNetMsg): Boolean =
    (webRtc as? SfWebRtcClient)?.consumeSignaling(msg) == true

internal actual fun StreetFighterViewModel.stopLanBeacon() {
    (lanDiscovery as? SfLanDiscovery)?.stopBeacon()
}
