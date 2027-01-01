package ovh.gabrielhuav.pow.features.map_exterior.world3d

import android.opengl.GLES20
import android.os.Debug
import android.util.Log

/**
 * Cuánto cuesta cada cuadro, para medir en un teléfono. Apagado no hace nada; se prende con `adb shell setprop log.tag.Mundo3dGasto DEBUG`
 * y escribe un renglón cada cinco segundos y otro por cada tirón, con lo que tardó cada parte. Espera a que la tarjeta termine, así que
 * prendido baja un poco los cuadros por segundo.
 */
internal class Gasto3d {
    private var prendido = false
    private var inicio = 0L; private var marca = 0L; private var desde = 0L; private var revisado = 0L
    private var cuadros = 0; private var total = 0L; private var sombras = 0L; private var conMosaico = 0; private var peor = 0L
    private var antes = 0; private var primero = 0
    private var maximo = 0L; private var maximoConSombra = 0L; private var conSombra = false; private var tirones = 0
    /** Índices dibujados de lo fijo desde el último renglón, y los de los mosaicos de sombra. */
    var indices = 0L
    private var indicesSombra = 0L; private var indicesAntes = 0L; private var peorIndices = 0L
    /** Lo que tardó cada parte de este cuadro; la última es lo que pasó fuera del dibujo (esperar la pantalla, otros hilos). */
    private val partes = LongArray(NOMBRES.size); private var corte = 0L; private var termino = 0L
    private var limpiezas = 0

    fun cuadro(ahora: Long) {
        if (prendido && inicio > 0 && ahora - inicio > TIRON) { tirones++; partes[NOMBRES.size - 1] = ahora - termino; tiron(ahora - inicio) }
        inicio = ahora; corte = ahora; conSombra = false
        if (ahora - revisado < CINCO) return
        revisado = ahora; val p = Log.isLoggable(ETIQUETA, Log.DEBUG)
        if (p && !prendido) { limpiar(ahora); limpiezas = basura() }
        prendido = p
    }

    /** Terminó la parte [i] del cuadro. */
    fun etapa(i: Int) { if (prendido) { val t = System.nanoTime(); partes[i] = t - corte; corte = t } }

    private fun tiron(t: Long) {
        val b = basura(); val s = StringBuilder("Tirón de ").append(t / 1_000_000).append(" ms:")
        for (i in partes.indices) s.append(' ').append(NOMBRES[i]).append(' ').append(partes[i] / 1_000_000)
        Log.d(ETIQUETA, s.append("; limpiezas de memoria ").append(b - limpiezas).toString()); limpiezas = b
    }

    private fun basura(): Int = Debug.getRuntimeStat("art.gc.gc-count")?.toIntOrNull() ?: 0

    fun antesDeSombras() { if (prendido) { GLES20.glFinish(); marca = System.nanoTime() } }

    fun trasSombras(pintados: Int, mandados: Long) {
        if (prendido && pintados != antes) {
            GLES20.glFinish(); val t = System.nanoTime() - marca; sombras += t; conMosaico++; conSombra = true; if (t > peor) peor = t
            indicesSombra += mandados - indicesAntes; peorIndices = maxOf(peorIndices, mandados - indicesAntes)
        }
        antes = pintados; indicesAntes = mandados
    }

    fun fin(motor: Motor3d) {
        if (!prendido) return
        GLES20.glFinish(); etapa(4)
        val t = System.nanoTime(); termino = t; total += t - inicio; cuadros++
        if (conSombra) maximoConSombra = maxOf(maximoConSombra, t - inicio) else maximo = maxOf(maximo, t - inicio)
        if (t - desde < CINCO) return
        Log.d(ETIQUETA, "%s: %.0f fps, %.2f ms por cuadro; %d pasos de sombra, %.2f ms cada vez, el peor %.2f; cuadro más largo %.1f ms, %.1f si pinta sombra; %d tirones; miles de triángulos: %d por cuadro, %d por cuadro con sombra, %d el peor".format(motor.calidad, cuadros * 1e9 / (t - desde), total / 1e6 / cuadros, antes - primero, if (conMosaico == 0) 0.0 else sombras / 1e6 / conMosaico, peor / 1e6, maximo / 1e6, maximoConSombra / 1e6, tirones, indices / 3000 / cuadros, if (conMosaico == 0) 0 else indicesSombra / 3000 / conMosaico, peorIndices / 3000))
        limpiar(t)
    }

    private fun limpiar(t: Long) {
        desde = t; cuadros = 0; total = 0; sombras = 0; conMosaico = 0; peor = 0; primero = antes; maximo = 0; maximoConSombra = 0; tirones = 0
        indices = 0; indicesSombra = 0; peorIndices = 0
    }

    private companion object {
        const val ETIQUETA = "Mundo3dGasto"; const val CINCO = 5_000_000_000L; const val TIRON = 50_000_000L
        val NOMBRES = arrayOf("recursos", "escena", "zonas", "sombras", "dibujo", "fuera")
    }
}
