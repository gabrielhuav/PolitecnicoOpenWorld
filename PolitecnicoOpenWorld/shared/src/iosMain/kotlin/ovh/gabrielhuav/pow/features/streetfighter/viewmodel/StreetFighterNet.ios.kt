package ovh.gabrielhuav.pow.features.streetfighter.viewmodel

import ovh.gabrielhuav.pow.domain.streetfighter.SfLanIp
import ovh.gabrielhuav.pow.features.streetfighter.data.IosSfLanClient
import ovh.gabrielhuav.pow.features.streetfighter.data.SfNetMsg

actual fun StreetFighterViewModel.startLanHost() {
    if (isOnline) return
    val addresses = IosSfLanClient.localIpAddresses()
    _state.value = StreetFighterState(
        onlineStatus = SfOnlineStatus.CONNECTING, lanMode = true,
        lanLocalIp = addresses.firstOrNull(), lanLocalIps = addresses,
    )
    val client = IosSfLanClient()
    transport = client
    client.startHost(makeNetListener())
}

actual fun StreetFighterViewModel.connectLanHost(addressRaw: String) {
    val address = addressRaw.trim()
    if (isOnline || !SfLanIp.esIpv4Valida(address)) return
    _state.value = StreetFighterState(
        onlineStatus = SfOnlineStatus.CONNECTING, lanMode = true, lanHostAddress = address,
    )
    val client = IosSfLanClient()
    transport = client
    client.connectToHost(address, makeNetListener())
}

// El relay WebSocket permanece activo para jugar con iOS. Android negocia WebRTC entre pares compatibles.
internal actual fun StreetFighterViewModel.maybeUpgradeToP2p(offerer: Boolean) = Unit
internal actual fun StreetFighterViewModel.consumePlatformSignaling(msg: SfNetMsg): Boolean = false

// La conexión local en iOS se hace directamente a la dirección que comparte el anfitrión.
internal actual fun StreetFighterViewModel.stopLanBeacon() = Unit
internal actual fun StreetFighterViewModel.stopBtScanInternal() = Unit
