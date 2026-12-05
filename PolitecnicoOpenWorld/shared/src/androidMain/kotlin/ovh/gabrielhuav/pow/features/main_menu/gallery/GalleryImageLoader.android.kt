package ovh.gabrielhuav.pow.features.main_menu.gallery

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Canvas
import android.graphics.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

internal actual fun decodeGalleryImage(
    bytes: ByteArray,
    maxDimension: Int,
    portraitCellSize: Int?,
    portraitRect: List<Int>?,
): ImageBitmap {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    // Recorte del retrato: el cuadro de guardia del JSON o, si no hay, la primera celda.
    val region = portraitRect?.takeIf { it.size >= 4 }?.let { r ->
        Rect(r[0], r[1], r[0] + r[2], r[1] + r[3]).takeIf { it.intersect(0, 0, bounds.outWidth, bounds.outHeight) && !it.isEmpty }
    } ?: portraitCellSize?.let {
        Rect(0, 0, it.coerceAtMost(bounds.outWidth), it.coerceAtMost(bounds.outHeight))
    }
    val width = region?.width() ?: bounds.outWidth
    val height = region?.height() ?: bounds.outHeight
    val options = BitmapFactory.Options().apply {
        inSampleSize = gallerySampleSize(width, height, maxDimension)
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val bitmap = if (region != null) {
        // Compatible con minSdk 24; decodifica solo la celda, no el atlas completo de ~80 MB.
        @Suppress("DEPRECATION")
        val decoder = requireNotNull(BitmapRegionDecoder.newInstance(bytes, 0, bytes.size, false))
        try {
            decoder.decodeRegion(region, options)
        } finally {
            decoder.recycle()
        }
    } else {
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }
    requireNotNull(bitmap) { "No se pudo cargar la vista previa" }
    // Cuadro de guardia de un atlas empacado: se coloca en una celda del mismo tamaño relativo que
    // la de los demás peleadores (256 px con los pies en 128,224, por la densidad del atlas), para
    // que en la galería todos se vean a la misma escala.
    val rect = portraitRect
    if (rect != null && rect.size >= 7 && region != null) {
        val sample = options.inSampleSize.coerceAtLeast(1)
        val cell = 256 * rect[6] / sample
        val framed = Bitmap.createBitmap(cell, cell, Bitmap.Config.ARGB_8888)
        val left = (128 * rect[6] - rect[4]) / sample.toFloat()
        val top = (224 * rect[6] - rect[5]) / sample.toFloat()
        Canvas(framed).drawBitmap(bitmap, left, top, null)
        bitmap.recycle()
        return framed.asImageBitmap()
    }
    return bitmap.asImageBitmap()
}
