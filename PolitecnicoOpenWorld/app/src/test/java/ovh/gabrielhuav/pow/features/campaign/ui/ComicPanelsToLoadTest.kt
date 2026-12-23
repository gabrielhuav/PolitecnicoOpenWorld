package ovh.gabrielhuav.pow.features.campaign.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** Qué paneles del cómic se tienen en memoria: el que se ve, primero, y el siguiente. */
class ComicPanelsToLoadTest {

    @Test
    fun `carga primero el panel que se ve y adelanta el siguiente`() {
        assertEquals(listOf(0, 1), comicPanelsToLoad(index = 0, count = 8))
        assertEquals(listOf(4, 5), comicPanelsToLoad(index = 4, count = 8))
    }

    @Test
    fun `en el ultimo panel no pide uno que no existe`() {
        assertEquals(listOf(7), comicPanelsToLoad(index = 7, count = 8))
        assertEquals(listOf(0), comicPanelsToLoad(index = 0, count = 1))
    }
}
