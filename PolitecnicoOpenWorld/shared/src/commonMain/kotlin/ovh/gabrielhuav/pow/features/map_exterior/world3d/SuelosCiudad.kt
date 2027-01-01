package ovh.gabrielhuav.pow.features.map_exterior.world3d

/**
 * De qué es y a qué altura va el suelo de cada calle. Donde dos calles se juntan sus arroyos y sus banquetas se enciman, y dos
 * materiales a la misma altura parpadean. Las mallas guardan centímetros enteros: cada calle toma el primer escalón de 1 cm que no
 * usa ninguna de las que toca y, si no queda, el material de las de un escalón.
 */
internal class SuelosCiudad(private val calles: List<Calle3d>, rejilla: RejillaCalles, orden: List<Int>) {
    private val arroyos = Array(calles.size) { ArteCiudad.arroyo(calles[it]) }
    private val aceras = Array(calles.size) { if (calles[it].tipo == TipoCalle.PEATONAL) ArteCiudad.andador(calles[it]) else ArteCiudad.banqueta(calles[it]) }
    private val nivelArroyo = IntArray(calles.size) { -1 }
    private val nivelAcera = IntArray(calles.size) { -1 }

    init {
        val porArroyo = Array(calles.size) { ListaEnteros(4) }
        val porAcera = Array(calles.size) { ListaEnteros(4) }
        rejilla.vecinas(MARGEN + 2f * ACERA_MAXIMA) { a, b, d ->
            if (calles[a].autos && calles[b].autos && d < MARGEN) unir(porArroyo, a, b)
            if (calles[a].pisoAlto && calles[b].pisoAlto && d < calles[a].acera + calles[b].acera + MARGEN) unir(porAcera, a, b)
        }
        // Las avenidas van primero: su arroyo queda arriba y su banqueta al ras de lo que se para en ella.
        repartir(orden.filter { calles[it].autos }, porArroyo, arroyos, nivelArroyo)
        repartir(orden.filter { calles[it].pisoAlto }, porAcera, aceras, nivelAcera)
    }

    fun arroyo(ci: Int): ArteCiudad.Material = arroyos[ci]
    fun altoArroyo(ci: Int): Float = (ESCALONES - 1 - maxOf(0, nivelArroyo[ci])) * ESCALON
    /** La banqueta, o el piso entero de un andador. */
    fun acera(ci: Int): Celda = aceras[ci]
    fun altoAcera(ci: Int): Float = CiudadPlan.ALTO_ACERA + maxOf(0, nivelAcera[ci]) * ESCALON

    private val Calle3d.pisoAlto: Boolean get() = acera > 0f || tipo == TipoCalle.PEATONAL

    private fun unir(l: Array<ListaEnteros>, a: Int, b: Int) {
        for (k in 0 until l[a].n) if (l[a][k] == b) return
        l[a].add(b); l[b].add(a)
    }

    private fun <T> repartir(orden: List<Int>, tocan: Array<ListaEnteros>, material: Array<T>, nivel: IntArray) {
        for (i in orden) {
            var libre = -1; var igual = -1; var prestado = -1; var de = i
            for (e in ESCALONES - 1 downTo 0) {
                var hay = false; var iguales = true; var parejo = true; var uno = -1
                for (k in 0 until tocan[i].n) {
                    val j = tocan[i][k]
                    if (nivel[j] != e) continue
                    hay = true
                    if (material[j] != material[i]) iguales = false
                    if (uno >= 0 && material[uno] != material[j]) parejo = false
                    uno = j
                }
                if (!hay) libre = e else if (iguales) igual = e else if (parejo) { prestado = e; de = uno }
            }
            // Un andador larguísimo toca de todo: el escalón de más es para él.
            nivel[i] = if (libre >= 0) libre else if (igual >= 0) igual else if (prestado >= 0) prestado else ESCALONES
            if (nivel[i] == ESCALONES) for (k in 0 until tocan[i].n) if (nivel[tocan[i][k]] == ESCALONES) de = tocan[i][k]
            if (libre < 0 && igual < 0) material[i] = material[de]
        }
    }

    companion object {
        /** Lo que mide un centímetro de la malla: menos que esto, dos pisos quedan a la misma altura. */
        private const val ESCALON = 0.01f
        private const val ESCALONES = 3
        /** La de las avenidas ([Calle3d.acera]). */
        private const val ACERA_MAXIMA = 3f
        private const val MARGEN = 1.2f
        /** Los cruces van sobre cualquier arroyo. */
        const val ALTO_CRUCE = ESCALONES * ESCALON
    }
}
