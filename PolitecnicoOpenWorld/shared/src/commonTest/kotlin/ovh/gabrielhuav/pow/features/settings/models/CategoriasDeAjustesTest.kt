package ovh.gabrielhuav.pow.features.settings.models

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class CategoriasDeAjustesTest {

    @Test
    fun `ios sin mundo ni cuenta muestra interfaz audio y privacidad`() {
        assertEquals(
            listOf(SettingsCategory.Interface, SettingsCategory.Audio, SettingsCategory.Privacy),
            categoriasDeAjustes(mundoDisponible = false, conCuenta = false, conPoliticaDePrivacidad = true),
        )
    }

    @Test
    fun `android queda igual que antes y sin pestana de privacidad`() {
        // Android ya enlaza su política desde Cuenta: no pasa URL y no gana pestaña nueva.
        assertEquals(
            listOf(
                SettingsCategory.Map,
                SettingsCategory.Controls,
                SettingsCategory.Gameplay,
                SettingsCategory.Interface,
                SettingsCategory.Audio,
                SettingsCategory.Account,
            ),
            categoriasDeAjustes(mundoDisponible = true, conCuenta = true, conPoliticaDePrivacidad = false),
        )
    }

    @Test
    fun `sin url de privacidad nunca aparece la pestana`() {
        for (mundo in listOf(true, false)) {
            for (cuenta in listOf(true, false)) {
                val pestanas = categoriasDeAjustes(mundo, cuenta, conPoliticaDePrivacidad = false)
                assertFalse(SettingsCategory.Privacy in pestanas, "mundo=$mundo cuenta=$cuenta")
            }
        }
    }
}
