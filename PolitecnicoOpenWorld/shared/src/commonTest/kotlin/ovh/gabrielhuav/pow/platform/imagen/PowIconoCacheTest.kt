package ovh.gabrielhuav.pow.platform.imagen

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.colorspace.ColorSpace
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlin.concurrent.Volatile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

class PowIconoCacheTest {
    private class Falsa : ImageBitmap {
        override val colorSpace: ColorSpace = ColorSpaces.Srgb
        override val config = androidx.compose.ui.graphics.ImageBitmapConfig.Argb8888
        override val hasAlpha = true
        override val height = 1
        override val width = 1
        override fun prepareToDraw() = Unit
        override fun readPixels(buffer: IntArray, startX: Int, startY: Int, width: Int, height: Int, bufferOffset: Int, stride: Int) = Unit
    }

    @Volatile private var lecturas = 0
    @Volatile private var abierto = true
    private val cache = CacheIconos(tope = 3) {
        lecturas++
        while (!abierto) Unit
        if (it == "falta") null else Falsa()
    }

    @Test
    fun `cinco estrellas a la vez leen el archivo una vez`() = runBlocking {
        abierto = false
        val piden = List(5) { async { cache.cargar("estrella") } }
        delay(50)
        abierto = true
        val imagenes = piden.awaitAll()
        assertEquals(1, lecturas)
        imagenes.forEach { assertSame(assertNotNull(imagenes[0]), it) }
        assertSame(imagenes[0], cache.cargar("estrella"))
        assertEquals(1, lecturas)
    }

    @Test
    fun `lo que falta no se guarda y el tope se respeta`() = runBlocking {
        assertNull(cache.cargar("falta"))
        for (i in 1..9) assertNotNull(cache.cargar("icono$i"))
        assertEquals(3, cache.tamano())
        assertNotNull(cache.enMemoria("icono9"))
        cache.limpiar()
        assertEquals(0, cache.tamano())
        assertNull(cache.enMemoria("icono9"))
    }
}
