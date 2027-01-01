package ovh.gabrielhuav.pow.features.map_exterior.world3d

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Mide la ciudad ya convertida en triángulos: qué textura hay en cada pared y cuánto muro queda sin nada. */
internal class ReglaCiudad(private val m: Mundo3d, private val radio: Int = 9) {
    /** Un triángulo con su celda; x, y, z de sus tres esquinas, en metros. */
    class Pieza(val celda: Celda, val capa: Int, val x: FloatArray, val y: FloatArray, val z: FloatArray) {
        val parada: Boolean get() { val a = (x[1] - x[0]) * (z[2] - z[0]) - (x[2] - x[0]) * (z[1] - z[0]); return abs(a) < 0.02f }
        val area: Float get() {
            val ax = x[1] - x[0]; val ay = y[1] - y[0]; val az = z[1] - z[0]; val bx = x[2] - x[0]; val by = y[2] - y[0]; val bz = z[2] - z[0]
            val i = ay * bz - az * by; val j = az * bx - ax * bz; val k = ax * by - ay * bx
            return sqrt(i * i + j * j + k * k) / 2f
        }
    }

    private val porLugar = Celda.entries.filter { it.textura < 4 }.associateBy { it.textura * 1000 + (it.u0 * 16f).toInt() * 8 + (it.v0 * 8f).toInt() }
    /** La quinta textura, en casillas de 128 pixeles: una celda entera ocupa cuatro. */
    private val deBarrio = HashMap<Int, Celda>().apply {
        for (c in Celda.entries) if (c.textura == 4) { val n = if (c.ku > 0.1f) 2 else 1; for (i in 0 until n) for (j in 0 until n) put(((c.u0 * 16f).toInt() + i) * 16 + (c.v0 * 16f).toInt() + j, c) }
    }
    private fun textura(capa: Int) = when (capa) { Capa.FACHADA -> 1; Capa.OBJETO, Capa.HOJAS, Capa.OBJETO_CERCA -> 2; Capa.LETRERO -> 3; Capa.BARRIO, Capa.BARRIO_CERCA -> 4; else -> 0 }

    fun piezas(z: MallaLista): List<Pieza> {
        val b = ByteBuffer.wrap(z.vertices).order(ByteOrder.LITTLE_ENDIAN); val t = ByteBuffer.wrap(z.indices).order(ByteOrder.LITTLE_ENDIAN)
        val l = ArrayList<Pieza>()
        for (capa in 0 until Capa.TOTAL) for (k in z.capas[capa * 2] until z.capas[capa * 2] + z.capas[capa * 2 + 1] step 3) {
            val v = IntArray(3) { z.vDesde + (t.getShort(z.iDesde + (k + it) * 2).toInt() and 0xFFFF) * BYTES_VERTICE }
            fun uv(o: Int, celdas: Int) = (v.sumOf { b.getShort(it + o).toInt() and 0xFFFF } / 3 * celdas) shr 16
            val c = (if (textura(capa) == 4) deBarrio[uv(8, 16) * 16 + uv(10, 16)] else porLugar[textura(capa) * 1000 + uv(8, 16) * 8 + uv(10, 8)]) ?: continue
            l.add(Pieza(c, capa, FloatArray(3) { z.ox + b.getShort(v[it]) * z.escala }, FloatArray(3) { b.getShort(v[it] + 2) * z.escala }, FloatArray(3) { z.oz + b.getShort(v[it] + 4) * z.escala }))
        }
        return l
    }

    val zonas: List<Pair<ZonaPlan, MallaLista>> by lazy { (-radio..radio).flatMap { i -> (-radio..radio).mapNotNull { j -> m.plan.zona(i, j)?.let { it to m.zonaCiudad(i, j) } } } }

    /** Un muro que se ve desde la calle: cuántos metros mide y cuántos hay, lo más, entre una cosa y otra. */
    class Muro(val lote: Lote, val cara: Int, val largo: Float, val hueco: Float)

    /** Los muros de la ciudad que se ven desde alguna calle, con el tramo liso más largo de sus primeros [alto] metros. */
    fun muros(alto: Float): List<Muro> {
        val r = ArrayList<Muro>()
        for ((zona, malla) in zonas) {
            if (zona.lotes.isEmpty()) continue
            val cosas = piezas(malla).filter { it.parada && it.celda !in LISAS && it.y.max() - it.y.min() > 0.3f && it.y.min() < alto }
            for (l in zona.lotes) for (cara in 0..3) {
                if ((cara == 1 && l.tapaDer > 0f) || (cara == 3 && l.tapaIzq > 0f) || (l.uso == UsoLote.BARDA && l.fondo < 1f && cara % 2 == 1)) continue
                val e = l.esquinas; val i = cara * 2; val j = (i + 2) % 8
                val dx = e[j] - e[i]; val dz = e[j + 1] - e[i + 1]; val largo = sqrt(dx * dx + dz * dz)
                if (largo < 3f) continue
                val ux = dx / largo; val uz = dz / largo; val nx = -uz; val nz = ux
                if (!visible(e[i] + dx / 2f, e[i + 1] + dz / 2f, nx, nz, largo, ux, uz)) continue
                // Lo que está pegado al muro (o sale de él hasta 15 cm), proyectado sobre su largo.
                val tramos = ArrayList<FloatArray>()
                for (p in cosas) {
                    var a = Float.MAX_VALUE; var b = -Float.MAX_VALUE; var pegada = true
                    for (k in 0..2) {
                        val px = p.x[k] - e[i]; val pz = p.z[k] - e[i + 1]; val d = px * nx + pz * nz
                        if (d < -0.12f || d > 0.15f) { pegada = false; break }
                        val s = px * ux + pz * uz; a = min(a, s); b = max(b, s)
                    }
                    if (pegada && b > 0f && a < largo) tramos.add(floatArrayOf(max(0f, a), min(largo, b)))
                }
                tramos.sortBy { it[0] }
                var hasta = 0f; var hueco = 0f
                for (t in tramos) { hueco = max(hueco, t[0] - hasta); hasta = max(hasta, t[1]) }
                r.add(Muro(l, cara, largo, max(hueco, largo - hasta)))
            }
        }
        return r
    }

    /** ¿Alguien parado en una calle a menos de 30 m ve el muro, de frente o de lado? */
    private fun visible(x: Float, z: Float, nx: Float, nz: Float, largo: Float, ux: Float, uz: Float): Boolean {
        for (f in floatArrayOf(0f, -0.35f, 0.35f)) for (g in floatArrayOf(0f, -0.9f, 0.9f)) {
            val ox = x + ux * largo * f; val oz = z + uz * largo * f
            for (k in 1..25) {
                val d = k * 1.2f; val px = ox + (nx + ux * g) * d; val pz = oz + (nz + uz * g) * d
                if (m.plan.rejilla.borde(px, pz) < 0f) return true
                if (m.plan.lotesCerca(px, pz, 1f).any { dentroPoligono(it.esquinas, px, pz) } || enHuella(px, pz)) break
            }
        }
        return false
    }

    private val huellas by lazy {
        val r = HashMap<Long, ArrayList<Huella3d>>()
        for (h in m.plan.huellas) if (h.clase !in DE_PISO) { val l = CiudadPlan.limites(h.p); for (i in CiudadPlan.indice(l[0])..CiudadPlan.indice(l[2])) for (j in CiudadPlan.indice(l[1])..CiudadPlan.indice(l[3])) r.getOrPut(RejillaCalles.clave(i, j)) { ArrayList() }.add(h) }
        r
    }
    private fun enHuella(x: Float, z: Float) = huellas[RejillaCalles.clave(CiudadPlan.indice(x), CiudadPlan.indice(z))]?.any { dentroPoligono(it.p, x, z) } == true

    companion object {
        private val DE_PISO = setOf(ClaseHuella.PARQUE, ClaseHuella.PLAZA, ClaseHuella.CANCHA, ClaseHuella.ESTACIONAMIENTO, ClaseHuella.AGUA)
        /** Las texturas que no traen nada: con una sola de estas un muro sigue ciego. */
        val LISAS = setOf(
            Celda.muro_blanco, Celda.block, Celda.tabique, Celda.ciego_gris, Celda.concreto, Celda.pintura, Celda.liso, Celda.lamina, Celda.piso_lamina_galvanizada, Celda.piso_lamina_oxidada,
            Celda.piso_aplanado_rugoso_blanco, Celda.piso_aplanado_amarillo, Celda.piso_aplanado_descarapelado_azul, Celda.piso_aplanado_descarapelado_rosa, Celda.piso_block_enjarre_medias,
            Celda.piso_tabique_pintado_blanco, Celda.piso_tabique_rojo_limpio, Celda.piso_concreto_aparente_cimbra, Celda.piso_concreto_manchado_humedad, Celda.piso_piedra_braza, Celda.azulejo, Celda.madera, Celda.celosia,
            Celda.casa_n_liso, Celda.alto_n_liso, Celda.med_n_manchas, Celda.med_n_losas, Celda.med_n_tubos, Celda.med_tabique_castillos, Celda.med_block_castillos, Celda.med_block_enjarre, Celda.calca_humedad,
            Celda.barda_blanca_vieja, Celda.barda_guardapolvo_rojo, Celda.barda_block_encalada, Celda.orilla_hierba, Celda.orilla_mugre, Celda.nave_lamina_ventanas, Celda.nave_muro_ciego, Celda.nave_block_lamina, Celda.azotea_pretiles,
        )
        /** Los pisos que tiñen la calle de rojo. */
        val ROJOS = setOf(Celda.adoquin_rojo, Celda.piso_adoquin_hexagonal_rojo, Celda.piso_piedra_laja, Celda.piso_cantera_rosa, Celda.piso_teja_barro, Celda.piso_tezontle_triturado, Celda.piso_adoquin_espiga_amarillo)
    }
}
