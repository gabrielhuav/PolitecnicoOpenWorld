package ovh.gabrielhuav.pow.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import ovh.gabrielhuav.pow.R

/** Pregunta antes de salir de una pantalla de juego. Atrás o tocar fuera cuentan como «No». */
@Composable
fun ConfirmLeaveDialog(title: String, text: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.common_yes)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_no)) } }
    )
}

/**
 * Botón Atrás del sistema en cómics e interiores: pregunta y solo sale si se confirma (Q-06, C-13). [onLeave]
 * debe ser la salida NORMAL de la pantalla; dejar que la navegación la cierre sola se salta lo que esa salida
 * deshace (D-11).
 */
@Composable
fun ConfirmLeaveOnBack(
    title: String = stringResource(R.string.leave_interior_title),
    text: String = stringResource(R.string.leave_interior_text),
    onLeave: () -> Unit,
) {
    var asking by remember { mutableStateOf(false) }
    BackHandler(enabled = !asking) { asking = true }
    if (asking) {
        ConfirmLeaveDialog(title, text, onConfirm = { asking = false; onLeave() }, onDismiss = { asking = false })
    }
}
