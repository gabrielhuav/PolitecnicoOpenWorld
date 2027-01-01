package ovh.gabrielhuav.pow.features.map_exterior.world3d

// Formato P3D2. Salones UAM y Salones IPN copian este archivo con mundo-ligero/kotlin/actualizar.mjs.

private const val COLUMNAS_CORTAS = 6

/** Deshace las diferencias de una malla en su lugar (ver `cifrar` en tools/mundo3d/p3d.mjs). */
internal fun descifrar(b: ByteArray, v: Int, nv: Int, i: Int, ni: Int) {
    val vb = b.copyOfRange(v, v + nv * BYTES_VERTICE)
    var o = 0
    for (c in 0 until COLUMNAS_CORTAS) {
        var a = 0
        for (k in 0 until nv) {
            val z = (vb[o + k].toInt() and 255) or ((vb[o + nv + k].toInt() and 255) shl 8)
            a += (z shr 1) xor -(z and 1)
            b[v + k * BYTES_VERTICE + c * 2] = a.toByte(); b[v + k * BYTES_VERTICE + c * 2 + 1] = (a shr 8).toByte()
        }
        o += nv * 2
    }
    for (c in COLUMNAS_CORTAS * 2 until BYTES_VERTICE) {
        var a = 0
        for (k in 0 until nv) { a += vb[o + k]; b[v + k * BYTES_VERTICE + c] = a.toByte() }
        o += nv
    }
    val ib = b.copyOfRange(i, i + ni * 2)
    var tope = 0
    for (k in 0 until ni) {
        val n = (tope - ((ib[k].toInt() and 255) or ((ib[ni + k].toInt() and 255) shl 8))) and 65535
        if (n >= tope) tope = n + 1
        b[i + k * 2] = n.toByte(); b[i + k * 2 + 1] = (n shr 8).toByte()
    }
}
