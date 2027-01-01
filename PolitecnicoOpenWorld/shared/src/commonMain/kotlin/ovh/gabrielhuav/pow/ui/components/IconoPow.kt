package ovh.gabrielhuav.pow.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import ovh.gabrielhuav.pow.platform.imagen.rememberIcono

/** Iconos dibujados de la interfaz: `SPRITES/ICONS/icono_<archivo>.webp`, de 192x192. */
enum class IconoPow(archivo: String) {
    BOLETO_METRO("boleto_metro"),
    BOLSA_DINERO("bolsa_dinero"),
    BOTIQUIN("botiquin"),
    CANDADO("candado"),
    CORAZON("corazon_salud"),
    ESTRELLA("estrella_busqueda"),
    LINTERNA("linterna"),
    LLAVE_COCHE("llave_coche"),
    LLAVE_INGLESA("llave_inglesa"),
    MAPA("mapa"),
    MARTILLO("martillo"),
    MEGAFONO("megafono"),
    PILA("pila"),
    RAYO("rayo_energia"),
    TACO("taco_al_pastor"),
    VENDAS("vendas");

    val ruta = "SPRITES/ICONS/icono_$archivo.webp"
}

private const val MARCA = "icono"

/**
 * Un `Text` que pinta [icono] en el lugar de [emoji], o delante del texto si no hay emoji.
 *
 * El hueco del dibujo se aparta desde el principio: nada cambia de ancho cuando llega la imagen. Mientras carga, o si falta,
 * en el hueco se ve el emoji. El lector de pantalla sigue leyendo el texto de entrada.
 */
@Composable
fun TextoConIcono(
    texto: String,
    icono: IconoPow?,
    emoji: String? = null,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
) {
    val lugar = if (emoji == null) 0 else texto.indexOf(emoji)
    if (icono == null || lugar < 0) {
        Text(texto, modifier, color, fontSize = fontSize, fontWeight = fontWeight, textAlign = textAlign, maxLines = maxLines)
        return
    }
    val imagen = rememberIcono(icono.ruta)
    // El dibujo se apaga igual que el texto: botón deshabilitado, estrella sin ganar.
    val opacidad = color.takeOrElse { LocalContentColor.current }.alpha
    Text(
        text = buildAnnotatedString {
            append(texto.substring(0, lugar))
            appendInlineContent(MARCA, emoji ?: " ")
            if (emoji == null) append(" ")
            append(texto.substring(lugar + (emoji?.length ?: 0)))
        },
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        textAlign = textAlign,
        maxLines = maxLines,
        inlineContent = mapOf(
            MARCA to InlineTextContent(Placeholder(1.2.em, 1.15.em, PlaceholderVerticalAlign.TextCenter)) {
                if (imagen != null) {
                    Image(imagen, contentDescription = null, modifier = Modifier.fillMaxSize(), alpha = opacidad)
                } else if (emoji != null) {
                    Text(emoji, Modifier.wrapContentSize(unbounded = true).clearAndSetSemantics { }, color, fontSize = fontSize, maxLines = 1)
                }
            },
        ),
    )
}
