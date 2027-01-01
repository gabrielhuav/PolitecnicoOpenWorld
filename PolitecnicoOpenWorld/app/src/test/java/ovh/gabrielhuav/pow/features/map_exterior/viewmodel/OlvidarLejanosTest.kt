package ovh.gabrielhuav.pow.features.map_exterior.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint
import ovh.gabrielhuav.pow.domain.models.map.Npc
import ovh.gabrielhuav.pow.domain.models.map.NpcType
import java.util.concurrent.ConcurrentHashMap

class OlvidarLejanosTest {
    private fun mundo() = ConcurrentHashMap(
        listOf("cerca", "lejos").associateWith { Npc(id = it, type = NpcType.PERSON, location = GeoPoint(19.5, -99.14), speed = 0.0, isRemote = false) },
    )

    @Test
    fun `en linea el lejano se conserva como del servidor`() {
        val m = mundo()
        m.olvidarLejanos(listOf("lejos", "ya_no_existe"), enLinea = true)
        assertEquals(setOf("cerca", "lejos"), m.keys.toSet())
        assertTrue(m.getValue("lejos").isRemote)
        assertTrue(!m.getValue("cerca").isRemote)
    }

    @Test
    fun `sin conexion el lejano se borra`() {
        val m = mundo()
        m.olvidarLejanos(listOf("lejos"), enLinea = false)
        assertEquals(setOf("cerca"), m.keys.toSet())
    }
}
