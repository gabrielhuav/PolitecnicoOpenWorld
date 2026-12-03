package ovh.gabrielhuav.pow.features.streetfighter.ui

import ovh.gabrielhuav.pow.features.streetfighter.viewmodel.AndroidStreetFighterViewModel
import ovh.gabrielhuav.pow.features.streetfighter.viewmodel.cancelBtScan
import ovh.gabrielhuav.pow.features.streetfighter.viewmodel.connectBtDevice
import ovh.gabrielhuav.pow.features.streetfighter.viewmodel.startBtHost
import ovh.gabrielhuav.pow.features.streetfighter.viewmodel.startBtScan
import ovh.gabrielhuav.pow.features.streetfighter.viewmodel.startLanDiscovery
import ovh.gabrielhuav.pow.features.streetfighter.viewmodel.stopLanDiscovery

/** Android aporta el descubrimiento Wi-Fi y el transporte Bluetooth a los controles comunes. */
class AndroidStreetFighterController(
    private val viewModel: AndroidStreetFighterViewModel,
) : StreetFighterController by StreetFighterGameController(viewModel) {
    override fun startBtHost() = viewModel.startBtHost()
    override fun startBtScan() = viewModel.startBtScan()
    override fun cancelBtScan() = viewModel.cancelBtScan()
    override fun connectBtDevice(address: String) = viewModel.connectBtDevice(address)
    override fun startLanDiscovery() = viewModel.startLanDiscovery()
    override fun stopLanDiscovery() = viewModel.stopLanDiscovery()
}
