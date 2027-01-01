package ovh.gabrielhuav.pow.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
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
    BATE("bate"),
    BILLETE("billete_inventado"),
    BOLETO_METRO("boleto_metro"),
    BOLSA_DINERO("bolsa_dinero"),
    BOTELLA_AGUA("botella_agua"),
    BOTIQUIN("botiquin"),
    CAJA_HERRAMIENTAS("caja_herramientas"),
    CANDADO("candado"),
    CASCO("casco"),
    CELULAR("celular"),
    CORAZON("corazon_salud"),
    ESTRELLA("estrella_busqueda"),
    GASOLINA("gasolina"),
    GUANTES_BOX("guantes_box"),
    LIBRO("libro"),
    LINTERNA("linterna"),
    LLAVE("llave"),
    LLAVE_COCHE("llave_coche"),
    LLAVE_INGLESA("llave_inglesa"),
    MAPA("mapa"),
    MARTILLO("martillo"),
    MEGAFONO("megafono"),
    MOCHILA("mochila"),
    MOTOR("motor"),
    PILA("pila"),
    PIZZA("pizza"),
    RADIO("radio"),
    RADIO_POLICIA("radio_policia"),
    RAYO("rayo_energia"),
    REFRESCO("refresco_sin_marca"),
    TACO("taco_al_pastor"),
    VENDAS("vendas");

    val ruta = "SPRITES/ICONS/icono_$archivo.webp"
}

/** Un lugar del texto que ocupa un dibujo: en [en], tapando [emoji], o delante de todo si no hay emoji. */
internal data class Hueco(val en: Int, val emoji: String?, val icono: IconoPow)

/** Los dibujos de [texto] en orden. [otros] = más emojis del mismo renglón; el que no aparece se ignora. */
internal fun huecosDe(texto: String, icono: IconoPow?, emoji: String?, otros: Map<String, IconoPow>): List<Hueco> = buildList {
    if (icono != null) add(Hueco(if (emoji == null) 0 else texto.indexOf(emoji), emoji, icono))
    otros.forEach { (otro, dibujo) -> add(Hueco(texto.indexOf(otro), otro, dibujo)) }
}.filter { it.en >= 0 }.sortedBy { it.en }

/**
 * Un `Text` que pinta [icono] en el lugar de [emoji], o delante del texto si no hay emoji. Con [otros] cambia más emojis del renglón.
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
    letterSpacing: TextUnit = TextUnit.Unspecified,
    otros: Map<String, IconoPow> = emptyMap(),
) {
    val huecos = huecosDe(texto, icono, emoji, otros)
    if (huecos.isEmpty()) {
        Text(
            texto, modifier, color, fontSize = fontSize, fontWeight = fontWeight, letterSpacing = letterSpacing,
            textAlign = textAlign, maxLines = maxLines,
        )
        return
    }
    val imagenes = huecos.map { key(it.icono) { rememberIcono(it.icono.ruta) } }
    // El dibujo se apaga igual que el texto: botón deshabilitado, estrella sin ganar.
    val opacidad = color.takeOrElse { LocalContentColor.current }.alpha
    Text(
        text = buildAnnotatedString {
            var leido = 0
            huecos.forEach { hueco ->
                append(texto.substring(leido, hueco.en))
                appendInlineContent(hueco.icono.name, hueco.emoji ?: " ")
                if (hueco.emoji == null) append(" ")
                leido = hueco.en + (hueco.emoji?.length ?: 0)
            }
            append(texto.substring(leido))
        },
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        letterSpacing = letterSpacing,
        textAlign = textAlign,
        maxLines = maxLines,
        inlineContent = huecos.indices.associate { i ->
            val imagen = imagenes[i]
            val respaldo = huecos[i].emoji
            huecos[i].icono.name to InlineTextContent(Placeholder(1.2.em, 1.15.em, PlaceholderVerticalAlign.TextCenter)) {
                if (imagen != null) {
                    Image(imagen, contentDescription = null, modifier = Modifier.fillMaxSize(), alpha = opacidad)
                } else if (respaldo != null) {
                    Text(respaldo, Modifier.wrapContentSize(unbounded = true).clearAndSetSemantics { }, color, fontSize = fontSize, maxLines = 1)
                }
            }
        },
    )
}

/**
 * Los emojis con que empiezan los avisos y su dibujo. Solo están los que nombran el mismo objeto en todos los avisos del mapa y de los
 * interiores: un aviso nuevo de otra cosa lleva otro emoji. La llave depende de dónde se lee (coche o laboratorio).
 */
private val DIBUJOS_DE_AVISO = mapOf(
    "💊" to IconoPow.BOTIQUIN,
    "🩹" to IconoPow.VENDAS,
    "🎒" to IconoPow.MOCHILA,
    "📻" to IconoPow.RADIO,
    "📖" to IconoPow.LIBRO,
    "🧢" to IconoPow.CASCO,
    "⛽" to IconoPow.GASOLINA,
    "⚙️" to IconoPow.MOTOR,
    "🔧" to IconoPow.LLAVE_INGLESA,
    "🔨" to IconoPow.MARTILLO,
    "🧰" to IconoPow.CAJA_HERRAMIENTAS,
    "🔦" to IconoPow.LINTERNA,
    "🔒" to IconoPow.CANDADO,
    "💵" to IconoPow.BILLETE,
    "🗺️" to IconoPow.MAPA,
    "🍗" to IconoPow.TACO,
    "⚡" to IconoPow.RAYO,
)

private const val EMOJI_LLAVE = "🔑"
private val EMOJIS_DE_AVISO = DIBUJOS_DE_AVISO.keys + EMOJI_LLAVE

/** La mochila de Prankedy es morada y la del dibujo no: los avisos que hablan de ella (Misión 2) se quedan con el emoji. */
private val MOCHILA_DE_PRANKEDY = listOf("Prankedy", "Misión 2", "en clases")

internal fun emojiDeAviso(texto: String): String? = EMOJIS_DE_AVISO.firstOrNull { texto.startsWith(it) }
    ?.takeUnless { it == "🎒" && MOCHILA_DE_PRANKEDY.any { pista -> texto.contains(pista, ignoreCase = true) } }

/** Aviso del juego: el emoji con que empieza se cambia por su dibujo. [llave] = la que se ve en los avisos de llaves. */
@Composable
fun TextoDeAviso(
    texto: String,
    llave: IconoPow,
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
) {
    val emoji = emojiDeAviso(texto)
    TextoConIcono(
        texto, if (emoji == EMOJI_LLAVE) llave else DIBUJOS_DE_AVISO[emoji], emoji, modifier, color,
        fontSize = fontSize, fontWeight = fontWeight, textAlign = textAlign, maxLines = maxLines,
    )
}
