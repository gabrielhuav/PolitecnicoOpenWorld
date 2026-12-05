package ovh.gabrielhuav.pow.features.main_menu.gallery

import androidx.compose.ui.graphics.ImageBitmap
import org.jetbrains.skia.Image
import ovh.gabrielhuav.pow.platform.imagen.PowImagen
import ovh.gabrielhuav.pow.platform.imagen.decodificarReducido

internal actual fun decodeGalleryImage(
    bytes: ByteArray,
    maxDimension: Int,
    portraitCellSize: Int?,
    portraitRect: List<Int>?,
): ImageBitmap {
    val encoded = Image.makeFromEncoded(bytes)
    val reduction = try {
        when {
            portraitRect != null -> 2
            portraitCellSize != null -> 4
            else -> gallerySampleSize(encoded.width, encoded.height, maxDimension)
        }
    } finally {
        encoded.close()
    }
    // Conserva el decodificador Skia del proyecto y su liberación determinista del buffer nativo.
    val bitmap = decodificarReducido(bytes, reduction)
    if (portraitRect != null && portraitRect.size >= 4) {
        val x = (portraitRect[0] / reduction).coerceIn(0, bitmap.width - 1)
        val y = (portraitRect[1] / reduction).coerceIn(0, bitmap.height - 1)
        return PowImagen.recortar(
            bitmap, x, y,
            (portraitRect[2] / reduction).coerceIn(1, bitmap.width - x),
            (portraitRect[3] / reduction).coerceIn(1, bitmap.height - y),
        )
    }
    return if (portraitCellSize == null) bitmap else PowImagen.recortar(
        bitmap, 0, 0, minOf(portraitCellSize / reduction, bitmap.width), minOf(portraitCellSize / reduction, bitmap.height),
    )
}
