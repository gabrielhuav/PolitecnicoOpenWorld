package ovh.gabrielhuav.pow.platform.imagen

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Codec
import org.jetbrains.skia.Data
import org.jetbrains.skia.Image
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.impl.use
import kotlin.math.max

/**
 * En iOS decodifica **directo al bitmap destino**, ya a la medida pedida.
 *
 * El códec WebP de Skia sabe escalar mientras decodifica: basta con pasarle un destino más chico
 * (`SkCodec` lo llama "a request to scale"). Hasta 2026-12-30 esto se hacía en dos pasos
 * (`Image.makeFromEncoded` + `scalePixels`), que decodificaba el atlas COMPLETO en un buffer aparte
 * y luego lo copiaba al destino: con un atlas de 2560×6656 eran 65 MB de más en el peor momento, el
 * de cargar la pelea. En un iPhone de 2-3 GB ese pico es justo lo que hace que iOS cierre la app.
 *
 * Los formatos cuyo códec no sabe escalar (PNG, o JPEG a medidas que no soporta) caen al camino de
 * dos pasos: mismo resultado, con el pico de siempre. Todos los atlas del juego son WebP.
 */
actual fun decodificarReducido(bytes: ByteArray, reduccion: Int): ImageBitmap {
    val factor = reduccion.coerceAtLeast(1)
    val destino = decodificarDirecto(bytes, factor) ?: decodificarYEscalar(bytes, factor)
    // Inmutable = Compose comparte los píxeles al dibujar en vez de copiarlos (ver [fijarImagen]).
    destino.setImmutable()
    return destino.asComposeImageBitmap()
}

/** Null si el formato no permite escalar al decodificar o si el códec falla. */
private fun decodificarDirecto(bytes: ByteArray, factor: Int): Bitmap? = runCatching {
    Data.makeFromBytes(bytes).use { datos ->
        Codec.makeFromData(datos).use { codec ->
            val destino = nuevoDestino(codec.imageInfo.width, codec.imageInfo.height, factor)
            try {
                codec.readPixels(destino)
                destino
            } catch (e: Throwable) {
                // Sin esto, el buffer a medio llenar esperaría al recolector.
                destino.close()
                throw e
            }
        }
    }
}.getOrNull()

private fun decodificarYEscalar(bytes: ByteArray, factor: Int): Bitmap =
    Image.makeFromEncoded(bytes).use { codificada ->
        val destino = nuevoDestino(codificada.width, codificada.height, factor)
        val pixeles = destino.peekPixels()
            ?: error("Skia no entregó el pixmap destino de ${destino.width}x${destino.height}")
        // Bilineal, el mismo filtrado que usa `PowImagen.escalar` (FilterQuality.Low).
        check(codificada.scalePixels(pixeles, SamplingMode.LINEAR, false)) {
            "Skia no pudo escalar la imagen a ${destino.width}x${destino.height} (reducción $factor)"
        }
        destino
    }

private fun nuevoDestino(ancho: Int, alto: Int, factor: Int) = Bitmap().apply {
    // N32 con alfa (`opaque = false`, el valor por omisión): equivale al ARGB_8888 de Android, que
    // es obligatorio aquí porque los sprites recortan por transparencia.
    allocN32Pixels(max(1, ancho / factor), max(1, alto / factor))
}

actual fun decodificarAtlasGpu(bytes: ByteArray, reduccion: Int): ImageBitmap =
    decodificarReducido(bytes, reduccion)

actual fun subirAGpu(imagen: ImageBitmap, liberarOriginal: Boolean): ImageBitmap = imagen

actual fun minimumAtlasSampleSize(): Int = 1

/**
 * Skia guarda las texturas en una caché con tope de 256 MB (el valor por omisión, y Compose no deja
 * cambiarlo), y en ese tope cuentan también los buffers con los que las sube. Medido el 2026-12-30:
 * con los atlas enteros, ~80 % del hilo de dibujo era volver a subirlos en cada cuadro.
 */
actual val recortarAtlas: Boolean = true

actual fun fijarImagen(imagen: ImageBitmap): ImageBitmap = imagen.also { it.asSkiaBitmap().setImmutable() }

actual fun liberarImagen(imagen: ImageBitmap) {
    val bitmap = imagen.asSkiaBitmap()
    if (!bitmap.isClosed) bitmap.close()
}
