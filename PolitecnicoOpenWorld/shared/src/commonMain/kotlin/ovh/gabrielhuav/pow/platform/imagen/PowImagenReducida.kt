package ovh.gabrielhuav.pow.platform.imagen

import androidx.compose.ui.graphics.ImageBitmap

/**
 * 🍏 DECODIFICAR UNA IMAGEN **A RESOLUCIÓN REDUCIDA**.
 *
 * POR QUÉ ESTO SÍ NECESITA `expect/actual` (y el resto de [PowImagen] no): el decodificador común
 * de Compose no deja pedir una resolución menor, y aquí eso NO es un lujo. Los atlas croma de
 * "Titulación por Combate" llegan a **2560×7168** — unos **73 MB en ARGB_8888 por peleador**, ×2 en
 * pantalla. En Android de gama baja eso era OOM directo (y muchas GPU viejas ni aceptan texturas
 * de ese tamaño). Por eso el juego ya decodificaba con `inSampleSize`, y perder eso al portar
 * sería una REGRESIÓN de memoria en la app que hoy está en producción.
 *
 * @param reduccion factor de reducción. 1 = tamaño original, 2 = mitad de ancho y alto (¼ de
 *   memoria), 4 = un cuarto… Valores < 1 se tratan como 1.
 *
 * ⚠️ Quien llame tiene que dividir por el MISMO factor las coordenadas que saque del JSON del
 * atlas (`src`, `origin`, cajas). En Android eso ya lo hacía `sheetSampleScale`.
 *
 * ⚠️ NO se puede usar un formato sin alfa (RGB_565 y similares): los sprites lo necesitan.
 */
expect fun decodificarReducido(bytes: ByteArray, reduccion: Int): ImageBitmap

/**
 * 🆕 (2026-12-01) Igual que [decodificarReducido], pero para atlas que SOLO se dibujan (nunca se
 * leen sus píxeles). En Android 8+ la imagen vive únicamente en la GPU (Bitmap HARDWARE): ocupa la
 * mitad de memoria (no hay copia en RAM) y la subida a la GPU ocurre aquí, en segundo plano, en vez
 * de trabar los primeros cuadros de la pelea. En versiones anteriores es [decodificarReducido].
 *
 * ⚠️ No usar si después se van a leer píxeles (readPixels, recortes): un bitmap HARDWARE no lo permite.
 */
expect fun decodificarAtlasGpu(bytes: ByteArray, reduccion: Int): ImageBitmap

/**
 * 🆕 (2026-12-02) Pasa un atlas YA decodificado (y ya medido con readPixels) a la GPU, en el hilo
 * que llama. Sin esto, los atlas normales (~70-84 MB cada uno) se subían a la GPU la primera vez que
 * se dibujaban: el inicio de cada pelea se congelaba ~1.7 s (logcat: "Skipped 90 frames", Davey).
 * Si [liberarOriginal], el bitmap en RAM se libera al instante (no esperar al recolector).
 * Si la GPU no lo acepta (o Android < 8 / iOS), devuelve [imagen] tal cual.
 */
expect fun subirAGpu(imagen: ImageBitmap, liberarOriginal: Boolean): ImageBitmap

/** Minimum atlas sampling for older graphics devices. */
expect fun minimumAtlasSampleSize(): Int

/**
 * ¿Conviene partir los atlas de la pelea en una imagen por cuadro?
 *
 * - **Android: false.** El atlas es un bitmap HARDWARE: vive solo en la GPU y se sube una vez (ver
 *   [subirAGpu]).
 * - **iOS: true.** Los píxeles se quedan en RAM y Skia guarda una COPIA en la GPU, dentro de un tope.
 *   Los atlas enteros no cabían y se volvían a subir en cada cuadro de la pelea.
 */
expect val recortarAtlas: Boolean

/**
 * Marca [imagen] como terminada: nadie va a volver a dibujar SOBRE ella. Devuelve la misma imagen.
 *
 * En iOS no es un detalle: al dibujar una imagen que todavía se puede modificar, Skia copia TODOS sus
 * píxeles (y sube una textura nueva) en cada cuadro. Ya fijada, los comparte. En Android no hace nada.
 */
expect fun fijarImagen(imagen: ImageBitmap): ImageBitmap

/**
 * Suelta YA la memoria de [imagen], sin esperar al recolector.
 *
 * El recolector de Kotlin/Native no ve lo que pesa un bitmap de Skia (para él son unos pocos bytes),
 * así que uno de 65 MB puede quedarse vivo un buen rato. En Android no hace nada: ahí ya lo libera
 * [subirAGpu].
 *
 * ⚠️ SOLO para imágenes que nunca llegaron a dibujarse en pantalla: el hilo de dibujo podría estar
 * usándola. Después de llamarla, la imagen ya no sirve.
 */
expect fun liberarImagen(imagen: ImageBitmap)
