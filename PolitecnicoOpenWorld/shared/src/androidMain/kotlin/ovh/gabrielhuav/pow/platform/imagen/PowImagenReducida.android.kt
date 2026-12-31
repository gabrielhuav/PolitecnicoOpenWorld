package ovh.gabrielhuav.pow.platform.imagen

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap

/**
 * Android usa `inSampleSize`, que es lo que ya hacía el juego: el decodificador **nunca llega a
 * materializar el bitmap grande**, así que no hay pico de memoria. Es justo la propiedad que se
 * necesita en gama baja y la razón de que esta función exista.
 */
actual fun decodificarReducido(bytes: ByteArray, reduccion: Int): ImageBitmap {
    val opciones = BitmapFactory.Options().apply {
        inSampleSize = reduccion.coerceAtLeast(1)
        // ARGB_8888 obligatorio: los sprites necesitan canal alfa.
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opciones)
        ?: error("No se pudo decodificar la imagen (${bytes.size} bytes)")
    return bitmap.asImageBitmap().also { it.prepareToDraw() }
}

actual fun decodificarAtlasGpu(bytes: ByteArray, reduccion: Int): ImageBitmap {
    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O) {
        return decodificarReducido(bytes, reduccion)
    }
    val opciones = BitmapFactory.Options().apply {
        inSampleSize = reduccion.coerceAtLeast(1)
        inPreferredConfig = Bitmap.Config.HARDWARE
    }
    // Si la GPU no acepta la textura (tamaño/memoria), cae al decodificado normal.
    val bitmap = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opciones) }.getOrNull()
        ?: return decodificarReducido(bytes, reduccion)
    return bitmap.asImageBitmap()
}

actual fun subirAGpu(imagen: ImageBitmap, liberarOriginal: Boolean): ImageBitmap {
    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O) return imagen
    val original = imagen.asAndroidBitmap()
    // copy(HARDWARE) sube la textura AQUÍ (hilo de fondo), no en el primer cuadro de la pelea.
    val gpu = runCatching { original.copy(Bitmap.Config.HARDWARE, false) }.getOrNull()
    if (gpu == null) {
        // Se queda en RAM: se subirá en el primer cuadro (vuelve el tirón al iniciar la pelea).
        android.util.Log.w("SfPerf", "subirAGpu: la GPU rechazó ${original.width}x${original.height}; queda en RAM")
        return imagen
    }
    if (liberarOriginal) original.recycle()
    return gpu.asImageBitmap()
}

actual fun minimumAtlasSampleSize(): Int =
    if (android.os.Build.VERSION.SDK_INT <= android.os.Build.VERSION_CODES.M) 2 else 1

actual val recortarAtlas: Boolean = false

actual fun fijarImagen(imagen: ImageBitmap): ImageBitmap = imagen

actual fun liberarImagen(imagen: ImageBitmap) = Unit
