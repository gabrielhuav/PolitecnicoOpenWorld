package ovh.gabrielhuav.pow.features.streetfighter.ui

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

internal fun btHostPerms(): Array<String> = if (Build.VERSION.SDK_INT >= 31) {
    arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_ADVERTISE)
} else {
    emptyArray()
}

/** Permisos runtime de BUSCAR RIVAL (Android 12+): escanear + conectar. */
internal fun btScanPerms(): Array<String> = if (Build.VERSION.SDK_INT >= 31) {
    arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
} else {
    emptyArray()
}

@Composable
internal fun sfBluetoothActions(controller: StreetFighterController): SfBluetoothActions {
    val context = LocalContext.current
    var pendingBtAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val btEnableLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val action = pendingBtAction
        pendingBtAction = null
        if (result.resultCode == Activity.RESULT_OK) action?.invoke()
    }
    val whenBtEnabled: (() -> Unit) -> Unit = { action ->
        val adapter =
            (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
        when {
            adapter == null -> Unit
            adapter.isEnabled -> action()
            else -> {
                pendingBtAction = action
                runCatching {
                    btEnableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                }
            }
        }
    }
    val btPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val action = pendingBtAction
        pendingBtAction = null
        if (grants.values.all { it }) action?.invoke()
    }
    val withBtPerms: (Array<String>, () -> Unit) -> Unit = { permissions, action ->
        val granted = Build.VERSION.SDK_INT < 31 || permissions.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        if (granted) {
            whenBtEnabled(action)
        } else {
            pendingBtAction = { whenBtEnabled(action) }
            btPermLauncher.launch(permissions)
        }
    }

    return SfBluetoothActions(
        host = {
            withBtPerms(btHostPerms()) {
                runCatching {
                    context.startActivity(
                        Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
                            .putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300),
                    )
                }
                controller.startBtHost()
            }
        },
        scan = { withBtPerms(btScanPerms(), controller::startBtScan) },
        reconnect = { address -> withBtPerms(btScanPerms()) { controller.connectBtDevice(address) } },
    )
}
