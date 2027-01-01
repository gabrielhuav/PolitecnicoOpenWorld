package ovh.gabrielhuav.pow.ui.components

import ovh.gabrielhuav.pow.domain.models.survival.StreetFood
import ovh.gabrielhuav.pow.platform.imagen.TOPE_ICONOS
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IconoPowTest {
    private val comida = mapOf("🍕" to IconoPow.PIZZA, "🥤" to IconoPow.REFRESCO)

    @Test
    fun varios_dibujos_salen_en_el_orden_del_texto() {
        val huecos = huecosDe("🍕 1   🥤 2   🩹 3", IconoPow.BOTIQUIN, "🩹", comida)
        assertEquals(listOf(IconoPow.PIZZA, IconoPow.REFRESCO, IconoPow.BOTIQUIN), huecos.map { it.icono })
        assertEquals(listOf("🍕", "🥤", "🩹"), huecos.map { it.emoji })
    }

    @Test
    fun sin_emoji_el_dibujo_va_delante_y_lo_que_no_aparece_se_ignora() {
        val huecos = huecosDe("Craftear botiquín (2 🥤)", IconoPow.BOTIQUIN, null, comida)
        assertEquals(listOf(Hueco(0, null, IconoPow.BOTIQUIN), Hueco(21, "🥤", IconoPow.REFRESCO)), huecos)
        assertEquals(emptyList(), huecosDe("Guardado manual", IconoPow.CANDADO, "🔒", emptyMap()))
        assertEquals(emptyList(), huecosDe("Pistola", null, null, emptyMap()))
    }

    @Test
    fun el_aviso_solo_cambia_el_emoji_con_que_empieza() {
        assertEquals("🎒", emojiDeAviso("🎒 GUARDADO EN LA MOCHILA"))
        assertEquals("🔑", emojiDeAviso("🔑 Hay una llave"))
        assertEquals("💊", emojiDeAviso("💊 Botiquín creado"))
        assertNull(emojiDeAviso("📦 Contenedor saqueado"))
        assertNull(emojiDeAviso("Pulsa X 🎒"))
        assertNull(emojiDeAviso("🎒 ¡MOCHILA DE PRANKEDY! INVENTARIO DESBLOQUEADO"))
        assertNull(emojiDeAviso("🎒 Ve a la ESCOM: la mochila está en un salón EN CLASES del Edificio Principal."))
        assertNull(emojiDeAviso("🎒 ¡MISIÓN 2 COMPLETADA! Nueva misión disponible en Opciones → Misiones"))
    }

    @Test
    fun la_memoria_de_iconos_alcanza_para_todos() {
        val rutas = (IconoPow.entries.map { it.ruta } + StreetFood.entries.map { it.icon }).toSet()
        assertTrue(rutas.size <= TOPE_ICONOS, "${rutas.size} iconos y caben $TOPE_ICONOS")
    }
}
