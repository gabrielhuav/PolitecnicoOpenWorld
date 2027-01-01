package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.test.Test
import kotlin.test.assertEquals

class Malla3dTest {
    private fun indices(m: MallaLista, capa: Int) = m.capas[capa * 2 + 1]

    @Test
    fun cada_celda_va_a_la_capa_que_se_dibuja_con_su_textura() {
        val m = Malla3d(0f, 0f)
        m.pared(Capa.SOLIDO, Celda.abarrotes, 0f, 0f, 4f, 0f, 0f, 3f, 0xFFFFFF)
        m.pared(Capa.SOLIDO, Celda.local_barberia, 4f, 0f, 8f, 0f, 0f, 3f, 0xFFFFFF)
        m.pared(Capa.DETALLE, Celda.muro_mural_catrina, 8f, 0f, 12f, 0f, 0f, 3f, 0xFFFFFF)
        val l = m.lista()
        assertEquals(6, indices(l, Capa.SOLIDO), "la primera textura")
        assertEquals(12, indices(l, Capa.FACHADA), "la segunda textura")
        assertEquals(0, indices(l, Capa.DETALLE), "una fachada nunca se dibuja con la primera textura")
    }

    @Test
    fun lo_de_la_tercera_textura_se_reparte_en_sus_tres_capas() {
        val m = Malla3d(0f, 0f)
        m.piso(Capa.SUELO, Celda.piso_grava, floatArrayOf(0f, 0f, 4f, 0f, 4f, 4f, 0f, 4f), 0f, 0xFFFFFF, 4f)
        m.pared(Capa.SOLIDO, Celda.piso_tabique_rojo_limpio, 0f, 0f, 4f, 0f, 0f, 3f, 0xFFFFFF)
        m.pared(Capa.RECORTE, Celda.planta_pino, 0f, 0f, 4f, 0f, 0f, 3f, 0xFFFFFF)
        m.pared(Capa.MARCAS, Celda.obj_registro_electrico, 0f, 0f, 1f, 0f, 0f, 1f, 0xFFFFFF)
        val l = m.lista()
        assertEquals(12, indices(l, Capa.OBJETO), "pisos y muros")
        assertEquals(6, indices(l, Capa.HOJAS), "copas")
        assertEquals(6, indices(l, Capa.OBJETO_CERCA), "marcas del piso")
        for (c in intArrayOf(Capa.SUELO, Capa.SOLIDO, Capa.RECORTE, Capa.MARCAS)) assertEquals(0, indices(l, c), "nada de la tercera textura en la capa $c")
        // De cerca el renderer dibuja las dos últimas de un jalón: sus índices tienen que ir seguidos.
        assertEquals(l.capas[Capa.HOJAS * 2] + l.capas[Capa.HOJAS * 2 + 1], l.capas[Capa.OBJETO_CERCA * 2])
    }

    @Test
    fun un_modelo_de_la_tercera_textura_va_completo_a_lo_lejos_o_a_lo_cercano() {
        val capas = IntArray(Capa.TOTAL * 2).also { it[Capa.SOLIDO * 2 + 1] = 3; it[Capa.RECORTE * 2] = 3; it[Capa.RECORTE * 2 + 1] = 3 }
        val mata = Modelo3d("mata", 3, FloatArray(9), FloatArray(6), ByteArray(12), ByteArray(3), intArrayOf(0, 1, 2, 0, 1, 2), capas, emptyList(), ParteP3d(), textura = 2)
        val arbol = Malla3d(0f, 0f).also { it.modelo(mata, 0f, 0f, 0f, 0f) }.lista()
        assertEquals(3, indices(arbol, Capa.OBJETO)); assertEquals(3, indices(arbol, Capa.HOJAS))
        val puesto = Malla3d(0f, 0f).also { it.modelo(mata, 0f, 0f, 0f, 0f, detalle = true) }.lista()
        assertEquals(6, indices(puesto, Capa.OBJETO_CERCA)); assertEquals(6, puesto.nIndices)
    }

    @Test
    fun a_un_piso_se_le_quita_exactamente_lo_que_tapa_otro() {
        fun area(l: List<FloatArray>) = l.sumOf { p -> kotlin.math.abs(areaPoligono(FloatArray(p.size / 2) { p[it / 2 * 4 + it % 2] })).toDouble() }
        val piso = floatArrayOf(0f, 4f, 0f, 1f, 4f, 4f, 1f, 1f, 4f, 0f, 1f, 0f, 0f, 0f, 0f, 0f)
        val franja = floatArrayOf(1f, -1f, 2f, -1f, 2f, 5f, 1f, 5f)
        val queda = CorteSuelo.restar(piso, 4, listOf(franja))
        assertEquals(12.0, area(queda), 1e-3)
        for (p in queda) for (i in p.indices step 4) assertEquals(p[i] / 4f, p[i + 2], 1e-4f, "la textura no se corre")
        // Da igual en qué sentido venga el hueco; el que no lo toca lo deja como estaba y el que lo cubre no deja nada.
        assertEquals(12.0, area(CorteSuelo.restar(piso, 4, listOf(floatArrayOf(1f, 5f, 2f, 5f, 2f, -1f, 1f, -1f)))), 1e-3)
        assertEquals(piso, CorteSuelo.restar(piso, 4, listOf(floatArrayOf(5f, 0f, 9f, 0f, 9f, 4f))).single())
        assertEquals(0, CorteSuelo.restar(piso, 4, listOf(floatArrayOf(-1f, -1f, 5f, -1f, 5f, 5f, -1f, 5f))).size)
        assertEquals(listOf(0f, 0.25f, 0.5f, 1f), CorteSuelo.tramosFuera(0f, 0f, 4f, 0f, listOf(franja)))
    }

    @Test
    fun las_tres_texturas_tienen_el_mismo_acomodo() {
        val (primera, segunda, tercera) = Celda.entries.groupBy { it.textura }.values.map { t -> t.map { it.u0 to it.v0 } }
        assertEquals(primera, segunda); assertEquals(primera, tercera)
    }
}
