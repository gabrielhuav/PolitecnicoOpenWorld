package ovh.gabrielhuav.pow.features.map_exterior.world3d

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLUtils
import android.util.Log
import ovh.gabrielhuav.pow.platform.assets.PowAssets

/**
 * Imagen decodificada SIN premultiplicar el alfa: ahí va qué cristales se encienden de noche. Se guarda como mapa de bits porque
 * sus pixeles no cuentan en la memoria de Java (desde Android 8), y hay que volver a subirla cada vez que se recrea la superficie.
 */
internal class Imagen3d(val mapa: Bitmap)

internal object Texturas3d {
    /** Bloqueante: llamar en segundo plano. [entre] = cuántas veces más chica se lee (1, 2 o 4). */
    fun leer(ruta: String, entre: Int): Imagen3d? = try {
        val b = PowAssets.bytes(ruta)
        val o = BitmapFactory.Options().apply {
            inPremultiplied = false; inScaled = false; inPreferredConfig = Bitmap.Config.ARGB_8888; inSampleSize = entre
        }
        BitmapFactory.decodeByteArray(b, 0, b.size, o)?.let(::Imagen3d)
    } catch (e: Exception) {
        Log.e("Mundo3dGL", "Textura $ruta: ${e.message}")
        null
    }

    /**
     * Sube la imagen con mipmaps y sin suavizar (pixel nítido de cerca, sin hormigueo de lejos). [nitida] = sin mipmaps.
     * Con [en] se cambia la imagen de una textura que ya existe: los modelos que la usan no se enteran.
     */
    fun subir(i: Imagen3d, repetirX: Boolean = false, nitida: Boolean = false, en: Int = 0): Int {
        val t = intArrayOf(en)
        if (en == 0) GLES20.glGenTextures(1, t, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, t[0])
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 4)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, i.mapa, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, if (nitida) GLES20.GL_NEAREST else GLES20.GL_NEAREST_MIPMAP_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, if (repetirX) GLES20.GL_REPEAT else GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        return t[0]
    }

    /** Un pixel gris: mientras falte una textura el mundo se ve, sin ella. */
    fun lisa(): Int = subir(Imagen3d(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFFC8C8C8.toInt()) }))
}
