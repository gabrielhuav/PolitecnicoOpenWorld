package ovh.gabrielhuav.pow.domain.models.ai

import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint
import ovh.gabrielhuav.pow.domain.models.map.MapNode
import ovh.gabrielhuav.pow.domain.models.map.MapWay
import ovh.gabrielhuav.pow.domain.models.map.Npc
import ovh.gabrielhuav.pow.domain.models.map.NpcType
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** En el mundo 3D los peatones van por la banqueta; en los demás mapas siguen por el centro de la calle, como siempre. */
class Peatones3dTest {
    private val lat = 19.5000
    private val calle = MapWay(7, listOf(MapNode(1, lat, -99.1410), MapNode(2, lat, -99.1395), MapNode(3, lat, -99.1380)), isForCars = true, isForPeople = true)
    private val andador = calle.copy(id = 8, isForCars = false)
    private val banqueta = 5.1 / 111_320.0

    /** Camina [pasos] y devuelve la mayor y la menor separación (en grados, + al norte) una vez que ya se acomodó. */
    private fun caminar(via: MapWay, id: String, enBanqueta: Boolean, pasos: Int = 900): Pair<Double, Double> {
        val m = NpcAiManager().apply { updateRoadNetwork(listOf(via)); banquetaDe = if (enBanqueta) ({ banqueta }) else null }
        var n = Npc(id = id, type = NpcType.PERSON, location = GeoPoint(lat, -99.1410), speed = NpcAiManager.PERSON_SPEED, currentWay = via, targetNodeIndex = 1)
        var menor = Double.MAX_VALUE; var mayor = -Double.MAX_VALUE
        for (i in 0 until pasos) {
            n = m.moveNpc(n, listOf(via), 0L, 1f) ?: error("desapareció en el paso $i")
            if (i < 120) continue
            menor = minOf(menor, n.location.latitude - lat); mayor = maxOf(mayor, n.location.latitude - lat)
        }
        return Pair(menor, mayor)
    }

    @Test
    fun el_peaton_camina_por_la_banqueta_y_no_por_el_arroyo() {
        for (id in listOf("ana", "beto", "carla", "dani")) {
            val (menor, mayor) = caminar(calle, id, enBanqueta = true)
            val lado = if (id.hashCode() and 1 == 0) -1.0 else 1.0
            assertEquals(banqueta * lado, menor, banqueta * 0.35, "$id se sale de su banqueta")
            assertEquals(banqueta * lado, mayor, banqueta * 0.35, "$id se sale de su banqueta")
        }
    }

    @Test
    fun sin_mundo_3d_o_en_un_andador_todo_sigue_igual() {
        for ((via, en3d) in listOf(calle to false, andador to true)) {
            val (menor, mayor) = caminar(via, "ana", en3d)
            assertTrue(abs(menor) < 1e-9 && abs(mayor) < 1e-9)
        }
    }
}
