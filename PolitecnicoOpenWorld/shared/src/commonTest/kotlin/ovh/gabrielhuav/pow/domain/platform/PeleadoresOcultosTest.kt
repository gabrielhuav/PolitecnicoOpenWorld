package ovh.gabrielhuav.pow.domain.platform

import ovh.gabrielhuav.pow.data.local.room.entity.CollectibleEntity
import ovh.gabrielhuav.pow.data.repository.CollectibleRepository
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfArcadeLadder
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfCpuDifficulty
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFighterId
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfStageCatalog
import ovh.gabrielhuav.pow.features.main_menu.gallery.GalleryCatalog
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 🍏 Los paramédicos no se enseñan en iOS (su arte lleva el emblema y el nombre de la Cruz Roja;
 * decisión del dueño, 2026-11-28) y Android queda exactamente igual.
 */
class PeleadoresOcultosTest {

    private val paramedicos = setOf(SfFighterId.PARAMEDICO_CRUZ_ROJA, SfFighterId.PARAMEDICO)

    @Test
    fun `en ios se ocultan los dos paramedicos y en android nadie`() {
        assertEquals(paramedicos, peleadoresOcultosEn(PowPlataforma.IOS))
        assertTrue(peleadoresOcultosEn(PowPlataforma.ANDROID).isEmpty())
    }

    @Test
    fun `los participantes de ios no traen paramedicos y los de android no cambian`() {
        val ios = SfArcadeLadder.participantes(PowPlataforma.IOS)
        assertTrue(ios.none { it in paramedicos })
        assertEquals(SfArcadeLadder.ALL_PARTICIPANTS.size - 1, ios.size)
        assertEquals(SfArcadeLadder.ALL_PARTICIPANTS, SfArcadeLadder.participantes(PowPlataforma.ANDROID))
    }

    @Test
    fun `la escalera de ios omite el paramedico y conserva jefes y final`() {
        SfCpuDifficulty.entries.forEach { dificultad ->
            repeat(10) { semilla ->
                val escalera = SfArcadeLadder.build(
                    SfFighterId.ESCOMBOY, dificultad, Random(semilla), PowPlataforma.IOS,
                )
                assertEquals(SfArcadeLadder.TOTAL_FIGHTS - 1, escalera.size)
                assertTrue(escalera.none { it.rival in paramedicos })
                assertEquals((1..escalera.size).toList(), escalera.map { it.index })
                assertEquals(
                    listOf(SfFighterId.LA_TZITZIMIME, SfFighterId.LA_PRESIDENTA, SfFighterId.YOALLI_EHECATL),
                    escalera.filter { it.isBoss }.map { it.rival },
                )
                assertEquals(SfFighterId.YOALLI_EHECATL, escalera.single { it.isFinal }.rival)
            }
        }
    }

    @Test
    fun `en ios la primera pelea tambien abre el escenario del paramedico`() {
        // Sin esto, Facultad de Medicina (solo es "casa" de los paramédicos) quedaría bloqueada para siempre.
        SfCpuDifficulty.entries.forEach { dificultad ->
            val escalera = SfArcadeLadder.build(SfFighterId.ESCOMBOY, dificultad, Random(3), PowPlataforma.IOS)
            assertEquals(
                listOf(SfStageCatalog.mapForRival(SfFighterId.PARAMEDICO_CRUZ_ROJA, dificultad)),
                escalera.first().extraMaps,
            )
            assertTrue(escalera.drop(1).all { it.extraMaps.isEmpty() })
        }
    }

    @Test
    fun `en android ninguna pelea trae mapas extra`() {
        val escalera = SfArcadeLadder.build(
            SfFighterId.ESCOMBOY, SfCpuDifficulty.NORMAL, Random(1), PowPlataforma.ANDROID,
        )
        assertTrue(escalera.all { it.extraMaps.isEmpty() })
    }

    @Test
    fun `la escalera de android sigue empezando con el paramedico`() {
        val escalera = SfArcadeLadder.build(
            SfFighterId.ESCOMBOY, SfCpuDifficulty.NORMAL, Random(1), PowPlataforma.ANDROID,
        )
        assertEquals(SfArcadeLadder.TOTAL_FIGHTS, escalera.size)
        assertEquals(SfFighterId.PARAMEDICO_CRUZ_ROJA, escalera.first().rival)
    }

    @Test
    fun `la galeria de ios no muestra a los paramedicos`() {
        val rutas = listOf(
            SfFighterId.PARAMEDICO_CRUZ_ROJA.spriteAsset,
            "SPRITES/NPC/Paramedico/Idle/pmd_i_1.webp",
            SfFighterId.LA_LLORONA.spriteAsset,
        )
        val ios = GalleryCatalog.fromPaths(rutas, PowPlataforma.IOS).map { it.id }
        assertTrue(ios.none { it == "fighter:PARAMEDICO_CRUZ_ROJA" || it == "fighter:PARAMEDICO" })
        assertTrue("fighter:LA_LLORONA" in ios)
        val android = GalleryCatalog.fromPaths(rutas, PowPlataforma.ANDROID).map { it.id }
        assertTrue("fighter:PARAMEDICO_CRUZ_ROJA" in android)
        assertTrue("fighter:PARAMEDICO" in android)
    }

    @Test
    fun `los coleccionables de ios no traen el del paramedico`() {
        fun fila(id: String) = CollectibleEntity(
            id = id, name = id, description = "", assetPath = "", isCollected = false,
        )
        val paramedico = fila(CollectibleRepository.fighterCollectibleId(SfFighterId.PARAMEDICO_CRUZ_ROJA.name))
        val llorona = fila(CollectibleRepository.fighterCollectibleId(SfFighterId.LA_LLORONA.name))
        val lista = listOf(paramedico, llorona)
        assertEquals(listOf(llorona), CollectibleRepository.sinPeleadoresOcultos(lista, PowPlataforma.IOS))
        assertEquals(lista, CollectibleRepository.sinPeleadoresOcultos(lista, PowPlataforma.ANDROID))
    }
}
