package ovh.gabrielhuav.pow.features.settings.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.stringResource
import ovh.gabrielhuav.pow.shared.recursos.Res
import ovh.gabrielhuav.pow.shared.recursos.settings_privacy_desc
import ovh.gabrielhuav.pow.shared.recursos.settings_privacy_open

/**
 * 🍏 Pestaña "Privacidad": un texto corto y el botón que abre la política en el navegador.
 *
 * Existe porque la Guideline 5.1.1(i) pide el enlace a la política también DENTRO de la app, y en
 * iOS no hay sección de Cuenta (que es donde Android lo tiene). `LocalUriHandler` abre Safari en iOS.
 * El `runCatching` es para que un enlace que no se pueda abrir nunca tumbe la app.
 */
@Composable
internal fun SettingsSectionPrivacy(privacyPolicyUrl: String) {
    val uriHandler = LocalUriHandler.current
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            stringResource(Res.string.settings_privacy_desc),
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 14.sp,
        )
        Button(
            onClick = { runCatching { uriHandler.openUri(privacyPolicyUrl) } },
            shape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF6B1C3A),
                contentColor = Color.White,
            ),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text(
                stringResource(Res.string.settings_privacy_open),
                fontWeight = FontWeight.Bold,
                color = Color(0xFFD4AF37),
            )
        }
    }
}
