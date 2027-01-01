package ovh.gabrielhuav.pow.features.map_exterior.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ovh.gabrielhuav.pow.platform.imagen.rememberImagenDeAsset

@Composable
fun VendorMenuDialog(
    onBuyItem: (String) -> Unit,
    onDismiss: () -> Unit,
    survivalMode: Boolean = false,
) {
    VendorMenuFrame("TIENDA DEL CAMPUS", onDismiss) {
        // Lista de Items
        Text(
            text = if (survivalMode) androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.vendor_survival_hint)
            else "Elige un consumible para recuperar salud:",
            color = Color.LightGray,
            fontSize = 16.sp,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        // Item 1: Pizza
        VendorItemRow(
            image = objectArt("pizza"),
            name = "Rebanada de Pizza",
            description = if (survivalMode) androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.vendor_pizza_survival_desc)
            else "Restaura la salud al máximo.",
            price = "$15",
            onClick = { onBuyItem("Pizza") }
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Item 2: Refresco
        VendorItemRow(
            image = objectArt("refresco"),
            name = "Refresco Frío",
            description = if (survivalMode) androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.vendor_drink_survival_desc)
            else "Te refresca y cura tus heridas.",
            price = "$12",
            onClick = { onBuyItem("Refresco") }
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        if (survivalMode) {
            VendorItemRow(
                image = objectArt("suero"),
                name = androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.vendor_serum_name),
                description = androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.vendor_serum_desc),
                price = "$40",
                onClick = { onBuyItem("Suero") }
            )
            Spacer(modifier = Modifier.height(12.dp))
            VendorItemRow(
                image = objectArt("tablones"),
                name = androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.vendor_boards_name),
                description = androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.vendor_boards_desc),
                price = "$20",
                onClick = { onBuyItem("Tablones") }
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

/**
 * Ventana de una tienda: título, botón de cerrar y [content] debajo. La comparten la del campus y los puestos de la calle.
 * Con [pinned], el título y ese bloque se quedan fijos y solo se desplaza [content]; sin él se desplaza todo junto.
 */
@Composable
internal fun VendorMenuFrame(
    title: String,
    onDismiss: () -> Unit,
    pinned: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scroll = rememberScrollState()
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false // Para que ocupe casi toda la pantalla en landscape
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.6f)),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.6f) // 60% del ancho de la pantalla (ideal para landscape)
                    .background(Color(0xFF1E1E1E), RoundedCornerShape(12.dp))
                    .border(2.dp, Color(0xFFFBC02D), RoundedCornerShape(12.dp))
                    .then(if (pinned == null) Modifier.verticalScroll(scroll) else Modifier)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Cabecera
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        color = Color(0xFFFBC02D),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar",
                            tint = Color.White
                        )
                    }
                }
                
                Divider(color = Color.DarkGray, modifier = Modifier.padding(vertical = 12.dp))

                if (pinned == null) {
                    content()
                } else {
                    pinned()
                    Column(
                        modifier = Modifier.weight(1f, fill = false).verticalScroll(scroll),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        content = content,
                    )
                }
            }
        }
    }
}

/** Los mismos dibujos que en el mapa (`SPRITES/OBJECTS`). */
@Composable
private fun objectArt(name: String): ImageBitmap? = rememberImagenDeAsset("SPRITES/OBJECTS/$name.webp", reduccion = 2)

@Composable
internal fun VendorItemRow(
    image: ImageBitmap?,
    name: String,
    description: String,
    price: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF2C2C2C), RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(Color.Black, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            image?.let {
                Image(bitmap = it, contentDescription = null, modifier = Modifier.fillMaxSize().padding(4.dp))
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        // Info
        Column(modifier = Modifier.weight(1f)) {
            Text(text = name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(text = description, color = Color.Gray, fontSize = 14.sp)
        }

        // Precio / Botón
        Button(
            onClick = onClick,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))
        ) {
            Text(text = price, color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}
