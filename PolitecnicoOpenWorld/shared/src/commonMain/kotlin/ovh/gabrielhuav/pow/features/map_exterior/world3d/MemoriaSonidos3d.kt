package ovh.gabrielhuav.pow.features.map_exterior.world3d

/** Cuánto ocupa un OGG ya descomprimido, leído de sus propias cabeceras: los archivos se cambian y nada debe suponer su largo. */
object LargoOgg {
    /** Muestras por segundo; 0 = no es un OGG Vorbis. */
    fun ritmo(b: ByteArray): Int { val i = buscar(b); return if (i < 0) 0 else entero(b, i + 12).toInt() }
    fun canales(b: ByteArray): Int { val i = buscar(b); return if (i < 0) 0 else b[i + 11].toInt() }

    /** Muestras en total: las dice la última página del archivo. */
    fun muestras(b: ByteArray): Long {
        for (i in b.size - 14 downTo 0) {
            if (b[i] == 'O'.code.toByte() && b[i + 1] == 'g'.code.toByte() && b[i + 2] == 'g'.code.toByte() && b[i + 3] == 'S'.code.toByte()) return entero(b, i + 6)
        }
        return 0L
    }

    fun milisegundos(b: ByteArray): Long { val r = ritmo(b); return if (r <= 0) 0L else muestras(b) * 1000L / r }

    /** Android guarda 16 bits por muestra. */
    fun bytes(b: ByteArray): Int = (muestras(b) * 2L * canales(b)).toInt()

    private fun buscar(b: ByteArray): Int {
        for (i in 0..b.size - 20) if (b[i].toInt() == 1 && MARCA.indices.all { b[i + 1 + it] == MARCA[it] }) return i
        return -1
    }

    private fun entero(b: ByteArray, i: Int): Long = (0..3).sumOf { (b[i + it].toLong() and 0xFF) shl (8 * it) }

    private val MARCA = "vorbis".encodeToByteArray()
}

/**
 * Qué sonidos están en memoria. Se cargan cuando hacen falta y, si ya no caben en [tope] bytes, sale el que lleva más tiempo sin
 * usarse; lo que está sonando nunca sale. No sabe de Android: quien reproduce le pregunta y obedece.
 */
class MemoriaSonidos3d(cuantos: Int, private val tope: Int) {
    private val bytes = IntArray(cuantos)
    /** Hasta cuándo está en uso cada uno. */
    private val hasta = LongArray(cuantos)
    var total = 0
        private set

    fun esta(i: Int): Boolean = bytes[i] > 0
    fun entra(i: Int, peso: Int) { sale(i); bytes[i] = peso; total += peso }
    fun sale(i: Int) { total -= bytes[i]; bytes[i] = 0; hasta[i] = 0L }
    fun enUso(i: Int, ms: Long) { if (ms > hasta[i]) hasta[i] = ms }

    /** A quién hay que sacar para que quepan [peso] bytes más: -1 = ya caben, -2 = no hay forma. */
    fun sobra(peso: Int, ahora: Long): Int {
        if (total + peso <= tope) return CABE
        var mejor = NO_CABE
        for (i in bytes.indices) if (bytes[i] > 0 && hasta[i] < ahora && (mejor < 0 || hasta[i] < hasta[mejor])) mejor = i
        return mejor
    }

    companion object { const val CABE = -1; const val NO_CABE = -2 }
}
