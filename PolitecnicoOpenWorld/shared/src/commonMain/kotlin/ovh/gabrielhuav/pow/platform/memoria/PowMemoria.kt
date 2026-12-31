package ovh.gabrielhuav.pow.platform.memoria

/**
 * Pide que se libere PRONTO la memoria que la app ya soltó (al salir de una pelea, por ejemplo).
 *
 * - **Android:** no hace nada. Su recolector sí sabe cuánto pesan los bitmaps y se adelanta solo.
 * - **iOS:** el recolector de Kotlin/Native decide cuándo pasar por lo que pesan los objetos de
 *   Kotlin, y un bitmap de Skia de 65 MB para él son unos pocos bytes. En un menú quieto podía tardar
 *   minutos: medido el 2026-12-30, tres minutos después de salir de una pelea seguían ocupados 270 MB.
 *
 * No bloquea: solo lo deja pedido.
 */
expect fun pedirLimpiezaDeMemoria()
