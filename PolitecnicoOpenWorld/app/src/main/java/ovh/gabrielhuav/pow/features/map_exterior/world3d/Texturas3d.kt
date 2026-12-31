package ovh.gabrielhuav.pow.features.map_exterior.world3d

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.util.Log
import ovh.gabrielhuav.pow.platform.assets.PowAssets
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Imagen decodificada SIN premultiplicar el alfa: ahí va qué cristales se encienden de noche. */
internal class Imagen3d(val ancho: Int, val alto: Int, val pixeles: ByteBuffer)

internal object Texturas3d {
    /** Bloqueante: llamar en segundo plano. [mitad] = a la mitad de tamaño (gama baja). */
    fun leer(ruta: String, mitad: Boolean): Imagen3d? = try {
        val b = PowAssets.bytes(ruta)
        val o = BitmapFactory.Options().apply {
            inPremultiplied = false; inScaled = false; inPreferredConfig = Bitmap.Config.ARGB_8888; inSampleSize = if (mitad) 2 else 1
        }
        BitmapFactory.decodeByteArray(b, 0, b.size, o)?.let { m ->
            val buf = ByteBuffer.allocateDirect(m.width * m.height * 4).order(ByteOrder.nativeOrder())
            m.copyPixelsToBuffer(buf); buf.position(0)
            Imagen3d(m.width, m.height, buf).also { m.recycle() }
        }
    } catch (e: Exception) {
        Log.e("Mundo3dGL", "Textura $ruta: ${e.message}")
        null
    }

    /** Sube la imagen con mipmaps y sin suavizar (pixel nítido de cerca, sin hormigueo de lejos). [nitida] = sin mipmaps. */
    fun subir(i: Imagen3d, repetirX: Boolean = false, nitida: Boolean = false): Int {
        val t = IntArray(1)
        GLES20.glGenTextures(1, t, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, t[0])
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 4)
        i.pixeles.position(0)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, i.ancho, i.alto, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, i.pixeles)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, if (nitida) GLES20.GL_NEAREST else GLES20.GL_NEAREST_MIPMAP_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, if (repetirX) GLES20.GL_REPEAT else GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        return t[0]
    }

    /** Un pixel gris: mientras falte una textura el mundo se ve, sin ella. */
    fun lisa(): Int = subir(Imagen3d(1, 1, ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder()).apply { put(byteArrayOf(-56, -56, -56, -1)); position(0) }))
}
