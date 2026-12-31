package ovh.gabrielhuav.pow.features.streetfighter.data

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFighterData
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFrameDef

/** De dónde se corta cada cuadro. Que se DIBUJE igual lo prueba `RecortesRealesIosTest` con los atlas de verdad. */
class SfRecortesTest {

    private val celda = SfRectangulo(256, 512, 256, 256)

    @Test
    fun se_corta_a_lo_dibujado_mas_un_pixel_de_margen() {
        val hoja = HojaFalsa(1024, 1024).apply { pintar(300, 600, ancho = 20, alto = 90) }
        assertEquals(SfRectangulo(299, 599, 22, 92), cajaConDibujo(hoja, celda))
    }

    @Test
    fun el_dibujo_que_toca_el_borde_no_lleva_margen() {
        // Con margen leería el cuadro vecino.
        val hoja = HojaFalsa(1024, 1024).apply { pintar(0, 0, ancho = 1024, alto = 1024) }
        assertEquals(celda, cajaConDibujo(hoja, celda))
    }

    @Test
    fun lo_que_hay_en_la_celda_de_al_lado_no_cuenta() {
        val hoja = HojaFalsa(1024, 1024).apply {
            pintar(400, 700, ancho = 5, alto = 5)
            pintar(255, 512, ancho = 1, alto = 256) // pegado por la izquierda, fuera de la celda
        }
        assertEquals(SfRectangulo(399, 699, 7, 7), cajaConDibujo(hoja, celda))
    }

    @Test
    fun una_celda_vacia_ocupa_un_solo_pixel() {
        assertEquals(SfRectangulo(256, 512, 1, 1), cajaConDibujo(HojaFalsa(1024, 1024), celda))
    }

    @Test
    fun a_media_resolucion_se_redondea_hacia_afuera() {
        // Hacia adentro, el sprite perdería su borde y temblaría medio píxel entre un cuadro y otro.
        val cuadro = SfFrameDef(src = listOf(301, 7, 141, 1), origin = listOf(70, 1))
        assertEquals(SfRectangulo(301, 7, 141, 1), cuadro.celdaEn(HojaFalsa(1024, 1024), 1f))
        assertEquals(SfRectangulo(150, 3, 71, 1), cuadro.celdaEn(HojaFalsa(512, 512), 0.5f))
    }

    @Test
    fun el_ultimo_cuadro_de_una_hoja_impar_cabe_a_media_resolucion() {
        // Una hoja de 1025 de alto se decodifica a 512: al último cuadro le falta medio píxel.
        val cuadro = SfFrameDef(src = listOf(0, 1000, 100, 25), origin = listOf(50, 25))
        assertEquals(SfRectangulo(0, 500, 50, 12), cuadro.celdaEn(HojaFalsa(512, 512), 0.5f))
    }

    @Test
    fun un_cuadro_que_se_sale_de_la_hoja_deja_la_hoja_entera() {
        val hoja = HojaFalsa(1024, 1024)
        listOf(listOf(900, 0, 256, 256), listOf(-1, 0, 10, 10), listOf(0, 0, 0, 10), listOf(0, 0)).forEach { src ->
            val data = SfFighterData(
                frames = mapOf("malo" to SfFrameDef(src = src, origin = listOf(0, 0))),
                animations = emptyMap(),
            )
            assertNull(recortarCuadros(hoja, data, escala = 1f), "$src")
        }
    }

    /** Una hoja transparente en la que se pintan rectángulos casi transparentes: también cuentan. */
    private class HojaFalsa(override val width: Int, override val height: Int) : ImageBitmap {
        override val config = ImageBitmapConfig.Argb8888
        override val colorSpace get() = ColorSpaces.Srgb
        override val hasAlpha = true
        override fun prepareToDraw() = Unit

        private val pintado = mutableListOf<SfRectangulo>()
        fun pintar(x: Int, y: Int, ancho: Int, alto: Int) { pintado += SfRectangulo(x, y, ancho, alto) }

        override fun readPixels(
            buffer: IntArray, startX: Int, startY: Int, width: Int, height: Int, bufferOffset: Int, stride: Int,
        ) {
            for (r in pintado) {
                for (y in maxOf(r.y, startY) until minOf(r.y + r.alto, startY + height)) {
                    for (x in maxOf(r.x, startX) until minOf(r.x + r.ancho, startX + width)) {
                        buffer[bufferOffset + (y - startY) * stride + (x - startX)] = 0x01FFFFFF
                    }
                }
            }
        }
    }
}
