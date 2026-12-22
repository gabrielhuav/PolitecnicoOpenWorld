package ovh.gabrielhuav.pow.features.main_menu.gallery

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GallerySearchRulesTest {

    @Test
    fun matchesAccentedTitleWhenQueryHasNoAccents() {
        assertTrue(matchesGallerySearch("Mictlán", "mictlan"))
        assertTrue(matchesGallerySearch("Policía CDMX", "policia"))
        assertTrue(matchesGallerySearch("Pirámide del Sol", "piramide"))
    }

    @Test
    fun matchesUnaccentedTitleWhenQueryHasAccents() {
        assertTrue(matchesGallerySearch("zocalo 1", "zócalo"))
    }

    @Test
    fun matchesSpanishTildeAndDiaeresis() {
        assertTrue(matchesGallerySearch("El Señor de la Tienda", "senor"))
        assertTrue(matchesGallerySearch("Isla de las Muñecas", "munecas"))
        assertTrue(matchesGallerySearch("Pingüino", "pinguino"))
    }

    @Test
    fun matchesUnicodeCombiningAccents() {
        assertTrue(matchesGallerySearch("Mictla\u0301n", "mictlan"))
        assertTrue(matchesGallerySearch("Mictlán", "mictla\u0301n"))
    }

    @Test
    fun normalizesCaseAndExtraWhitespace() {
        assertEquals("el senor", normalizeGallerySearch("  EL   SEÑOR  "))
        assertTrue(matchesGallerySearch("El Señor de la Tienda", "  el   senor "))
    }

    @Test
    fun blankQueryMatchesAnyTitle() {
        assertTrue(matchesGallerySearch("Mictlán", ""))
        assertTrue(matchesGallerySearch("Mictlán", "   "))
    }

    @Test
    fun rejectsNonMatchingQuery() {
        assertFalse(matchesGallerySearch("Mictlán", "escom"))
        assertFalse(matchesGallerySearch("Policía CDMX", "charro"))
    }
}