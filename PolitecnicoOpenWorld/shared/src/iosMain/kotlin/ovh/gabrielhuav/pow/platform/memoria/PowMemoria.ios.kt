@file:OptIn(kotlin.native.runtime.NativeRuntimeApi::class)

package ovh.gabrielhuav.pow.platform.memoria

import kotlin.native.runtime.GC
import ovh.gabrielhuav.pow.platform.PowCaches
import ovh.gabrielhuav.pow.platform.log.powLog
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIApplicationDidReceiveMemoryWarningNotification
import platform.darwin.DISPATCH_TIME_NOW
import platform.darwin.NSEC_PER_SEC
import platform.darwin.dispatch_after
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_time

/**
 * Espera un segundo antes de pasar el recolector: quien llama acaba de soltar las imágenes, pero la
 * pantalla todavía las retiene hasta que se vuelve a dibujar.
 */
actual fun pedirLimpiezaDeMemoria() {
    dispatch_after(dispatch_time(DISPATCH_TIME_NOW, NSEC_PER_SEC.toLong()), dispatch_get_main_queue()) {
        GC.schedule()
    }
}

/**
 * Cuando iOS avisa de que falta memoria, se suelta todo lo que se puede volver a cargar.
 *
 * Es el último aviso antes de cerrar la app, y hasta el 2026-12-30 nadie lo escuchaba. Es el mismo
 * [PowCaches.liberarTodo] que Android llama desde `MainActivity.onTrimMemory`.
 */
fun instalarAvisoDeMemoriaIos() {
    if (instalado) return
    instalado = true
    NSNotificationCenter.defaultCenter.addObserverForName(
        name = UIApplicationDidReceiveMemoryWarningNotification,
        `object` = null,
        queue = NSOperationQueue.mainQueue,
    ) {
        powLog("PowMemoria", "iOS avisa de poca memoria: se sueltan las cachés")
        PowCaches.liberarTodo()
        GC.schedule()
    }
}

private var instalado = false
