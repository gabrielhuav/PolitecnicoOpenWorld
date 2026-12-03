package ovh.gabrielhuav.pow.features.streetfighter.ui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFrameDef

class SfFrameContentHeightsTest {
    @Test
    fun mide_alturas_entre_franjas_con_un_solo_buffer() {
        val sheet = TestAtlas()
        fun frame(x: Int, y: Int, w: Int, h: Int) =
            SfFrameDef(src = listOf(x, y, w, h), origin = listOf(0, 0))

        val heights = measureFrameContentHeights(sheet, mapOf(
            "walking" to frame(1, 251, 5, 11),
            "empty" to frame(5, 257, 3, 4),
            "clipped" to frame(-1, 511, 4, 21),
            "proj-1" to frame(0, 0, 1, 1),
            "return" to frame(1, 253, 2, 1),
        ))

        // Muestreo relativo al origen del recorte, con alfa > 16 y la altura original si está vacío.
        assertEquals(mapOf("walking" to 7, "empty" to 4, "clipped" to 1, "return" to 1), heights)
        assertEquals(listOf(0 to 256, 256 to 256, 512 to 3, 0 to 256), sheet.reads)
    }

    private class TestAtlas : ImageBitmap {
        override val width = 11
        override val height = 515
        override val config = ImageBitmapConfig.Argb8888
        override val colorSpace get() = ColorSpaces.Srgb
        override val hasAlpha = true
        override fun prepareToDraw() = Unit

        val reads = mutableListOf<Pair<Int, Int>>()
        private var firstBuffer: IntArray? = null
        private val alpha = mapOf(
            (1 to 251) to 16, (2 to 251) to 255, // El segundo píxel queda fuera del muestreo.
            (1 to 253) to 17, (3 to 259) to 255, (1 to 261) to 16,
            (2 to 513) to 255,
        )

        override fun readPixels(
            buffer: IntArray, startX: Int, startY: Int, width: Int, height: Int,
            bufferOffset: Int, stride: Int,
        ) {
            assertTrue(buffer.size <= this.width * 256)
            if (firstBuffer == null) firstBuffer = buffer
            assertTrue(buffer === firstBuffer)
            reads += startY to height
            for (y in 0 until height) {
                for (x in 0 until width) {
                    val opacity = alpha[(startX + x) to (startY + y)] ?: 0
                    buffer[bufferOffset + y * stride + x] = opacity shl 24
                }
            }
        }
    }
}
