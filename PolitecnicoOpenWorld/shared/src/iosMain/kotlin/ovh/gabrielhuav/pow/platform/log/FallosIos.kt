@file:OptIn(kotlin.experimental.ExperimentalNativeApi::class)

package ovh.gabrielhuav.pow.platform.log

import kotlin.native.setUnhandledExceptionHook
import platform.Foundation.NSException
import platform.Foundation.NSLog

/**
 * 🍏 Que un cierre por excepción de Kotlin traiga el MENSAJE en el informe de fallo de iOS.
 *
 * ## Por qué existe
 *
 * Sin esto, cuando una excepción de Kotlin nadie la captura, Kotlin/Native escribe el mensaje en
 * `stderr` (que en un iPhone no ve nadie) y aborta. El `.ips` del informe solo trae la pila de
 * aborto, sin el tipo ni el texto de la excepción. Medido el 2026-11-21: un cierre en
 * `SurfaceMetalRedrawer.draw` al pulsar "Cambiar personaje" llegó así, imposible de diagnosticar.
 *
 * El gancho hace dos cosas (medidas el 2026-11-21 con un fallo forzado en el simulador):
 * 1. Escribe la excepción completa —tipo, mensaje y pila de Kotlin— en el registro del sistema con la
 *    marca `POW-CRASH` (Console.app con el iPhone conectado, o
 *    `xcrun simctl spawn <sim> log show --predicate 'eventMessage CONTAINS "POW-CRASH"'`).
 * 2. La relanza como `NSException`, con lo que el informe de fallo (también los de TestFlight en el
 *    Organizer de Xcode) gana un "Last Exception Backtrace" con el camino por el que escapó. El texto
 *    del motivo NO llega al `.ips`: el mensaje se lee en el registro del punto 1.
 *
 * ⚠️ No evita el cierre (no debe: el estado ya es inconsistente); solo lo hace legible.
 */
fun instalarRegistroDeFallosIos() {
    if (instalado) return
    instalado = true
    setUnhandledExceptionHook { error ->
        val texto = "Excepción de Kotlin sin capturar: $error\n${error.stackTraceToString()}"
        // ⚠️ NO `NSLog("%@", texto)`: en Kotlin/Native los argumentos variádicos no convierten un
        // String de Kotlin en NSString y NSLog lee el texto como puntero → SIGSEGV dentro del propio
        // gancho (medido el 2026-11-21). El texto va como formato, con los % escapados.
        NSLog("POW-CRASH $texto".replace("%", "%%"))
        NSException.exceptionWithName(
            name = "KotlinException",
            reason = texto.take(MAX_RAZON),
            userInfo = null,
        ).raise()
    }
}

private var instalado = false

/** El informe recorta razones muy largas; 4000 caracteres alcanzan para tipo, mensaje y pila. */
private const val MAX_RAZON = 4000
