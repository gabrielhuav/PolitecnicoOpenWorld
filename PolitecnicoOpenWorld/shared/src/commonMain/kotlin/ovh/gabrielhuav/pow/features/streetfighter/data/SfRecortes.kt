package ovh.gabrielhuav.pow.features.streetfighter.data

import androidx.compose.ui.graphics.ImageBitmap
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFighterData
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFrameDef
import ovh.gabrielhuav.pow.platform.imagen.PowImagen
import kotlin.math.ceil
import kotlin.math.floor

// ────────────────────────────────────────────────────────────────────────────
// ✂️ RECORTES: cada cuadro del atlas como su propia imagen, sin el espacio vacío.
//
// Resuelve dos problemas que hacían que iOS cerrara la app (medidos el 2026-12-30, README for IAS/09 §14):
//
// 1. RAM. Los atlas de rejilla guardan cada cuadro en una celda de 256×256 y el peleador ocupa
//    ~100×100: cerca del 90 % es transparente. Una hoja de 65-80 MB se queda en 6-10 MB.
// 2. GPU. Skia guarda las texturas en una caché con tope, y con atlas de 50-80 MB no cabían: las
//    volvía a subir ENTERAS en cada cuadro de la pelea. Un recorte pesa ~0.1 MB y se sube una vez.
//
// No se pierde ni un píxel: `RecortesRealesIosTest` lo comprueba con los atlas de verdad.
// ────────────────────────────────────────────────────────────────────────────

/**
 * La parte con dibujo de un cuadro.
 *
 * [dx] y [dy]: a cuántos píxeles de la esquina de su celda empieza. Llevan decimales en una hoja
 * reducida a la mitad, donde la esquina de una celda impar cae a medio píxel.
 */
class SfRecorte(val imagen: ImageBitmap, val dx: Float, val dy: Float)

/** Rectángulo en píxeles de una hoja. */
internal data class SfRectangulo(val x: Int, val y: Int, val ancho: Int, val alto: Int)

/** Un píxel transparente alrededor, para que al suavizar el borde se vea igual que en la celda. */
private const val MARGEN = 1

/**
 * Los píxeles de [hoja] que cubren la celda de este cuadro. Null si la celda se sale de la hoja.
 *
 * El JSON habla de la hoja completa. Con [escala] 0.5 la hoja se decodificó a la mitad y una celda
 * impar empieza a medio píxel: se redondea HACIA AFUERA para no perder el borde del dibujo (entre
 * cuadros vecinos hay hueco de sobra).
 */
internal fun SfFrameDef.celdaEn(hoja: ImageBitmap, escala: Float): SfRectangulo? {
    if (src.size < 4 || src[0] < 0 || src[1] < 0) return null
    val x = floor(src[0] * escala).toInt()
    val y = floor(src[1] * escala).toInt()
    // Una hoja de lado impar pierde medio píxel al reducirse: ahí el final se queda en el borde.
    val sobra = if (escala < 1f) 1 else 0
    val finX = ceil((src[0] + src[2]) * escala).toInt()
    val finY = ceil((src[1] + src[3]) * escala).toInt()
    if (finX > hoja.width + sobra || finY > hoja.height + sobra) return null
    val ancho = minOf(finX, hoja.width) - x
    val alto = minOf(finY, hoja.height) - y
    return if (ancho < 1 || alto < 1) null else SfRectangulo(x, y, ancho, alto)
}

/**
 * Recorta todos los cuadros de [hoja]. La clave es `SfFrameDef.src`: varios cuadros pueden usar la
 * misma celda y entonces comparten el recorte.
 *
 * Null si algún cuadro del JSON se sale de la hoja: hay que seguir dibujando con la hoja entera.
 *
 * ⚠️ Lee píxeles: no sirve con una imagen que ya vive solo en la GPU (HARDWARE en Android).
 */
internal fun recortarCuadros(hoja: ImageBitmap, data: SfFighterData, escala: Float): Map<List<Int>, SfRecorte>? {
    // Primero se comprueban todas: a medio recortar ya no habría vuelta atrás.
    val celdas = data.frames.values.associate { cuadro ->
        cuadro.src to (cuadro.celdaEn(hoja, escala) ?: return null)
    }
    return celdas.mapValues { (src, celda) ->
        val caja = cajaConDibujo(hoja, celda)
        SfRecorte(
            imagen = PowImagen.recortar(hoja, caja.x, caja.y, caja.ancho, caja.alto),
            dx = caja.x - src[0] * escala,
            dy = caja.y - src[1] * escala,
        )
    }
}

/**
 * El rectángulo que encierra los píxeles no transparentes de [celda] más [MARGEN], sin salirse de
 * ella (fuera está el cuadro vecino). Una celda vacía se queda en un solo píxel, transparente.
 */
internal fun cajaConDibujo(hoja: ImageBitmap, celda: SfRectangulo): SfRectangulo {
    val pixeles = IntArray(celda.ancho * celda.alto)
    hoja.readPixels(pixeles, celda.x, celda.y, celda.ancho, celda.alto)
    var minX = celda.ancho
    var maxX = -1
    var minY = -1
    var maxY = -1
    for (y in 0 until celda.alto) {
        val fila = y * celda.ancho
        var primero = 0
        while (primero < celda.ancho && pixeles[fila + primero] ushr 24 == 0) primero++
        if (primero == celda.ancho) continue
        var ultimo = celda.ancho - 1
        while (pixeles[fila + ultimo] ushr 24 == 0) ultimo--
        minX = minOf(minX, primero)
        maxX = maxOf(maxX, ultimo)
        if (minY < 0) minY = y
        maxY = y
    }
    if (maxX < 0) return SfRectangulo(celda.x, celda.y, 1, 1)
    val x = maxOf(0, minX - MARGEN)
    val y = maxOf(0, minY - MARGEN)
    return SfRectangulo(
        x = celda.x + x,
        y = celda.y + y,
        ancho = minOf(celda.ancho, maxX + 1 + MARGEN) - x,
        alto = minOf(celda.alto, maxY + 1 + MARGEN) - y,
    )
}
