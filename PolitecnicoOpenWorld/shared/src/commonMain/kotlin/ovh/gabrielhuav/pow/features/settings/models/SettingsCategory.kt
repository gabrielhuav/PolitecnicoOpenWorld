package ovh.gabrielhuav.pow.features.settings.models

import org.jetbrains.compose.resources.StringResource
import ovh.gabrielhuav.pow.shared.recursos.Res
import ovh.gabrielhuav.pow.shared.recursos.settings_cat_account
import ovh.gabrielhuav.pow.shared.recursos.settings_cat_audio
import ovh.gabrielhuav.pow.shared.recursos.settings_cat_controls
import ovh.gabrielhuav.pow.shared.recursos.settings_cat_gameplay
import ovh.gabrielhuav.pow.shared.recursos.settings_cat_interface
import ovh.gabrielhuav.pow.shared.recursos.settings_cat_map
import ovh.gabrielhuav.pow.shared.recursos.settings_cat_privacy

// i18n: el título se guarda como recurso multiplataforma; la View lo
// resuelve con stringResource(category.titleRes). Así las categorías se traducen.
sealed class SettingsCategory(val titleRes: StringResource, val icon: SettingsCategoryIcon) {
    data object Map : SettingsCategory(Res.string.settings_cat_map, SettingsCategoryIcon.MAP)
    data object Controls : SettingsCategory(Res.string.settings_cat_controls, SettingsCategoryIcon.CONTROLS)
    data object Gameplay : SettingsCategory(Res.string.settings_cat_gameplay, SettingsCategoryIcon.GAMEPLAY)
    data object Interface : SettingsCategory(Res.string.settings_cat_interface, SettingsCategoryIcon.INTERFACE)
    data object Audio : SettingsCategory(Res.string.settings_cat_audio, SettingsCategoryIcon.AUDIO)
    data object Account : SettingsCategory(Res.string.settings_cat_account, SettingsCategoryIcon.ACCOUNT)
    data object Privacy : SettingsCategory(Res.string.settings_cat_privacy, SettingsCategoryIcon.PRIVACY)
}

enum class SettingsCategoryIcon { MAP, CONTROLS, GAMEPLAY, INTERFACE, AUDIO, ACCOUNT, PRIVACY }

/**
 * Las pestañas de Ajustes, en orden. Es una función pura para poder probarla sin Compose.
 *
 * - [mundoDisponible]: Mapa, Controles y Jugabilidad solo existen con el mundo abierto (Android).
 * - [conCuenta]: Android pasa su sección de Cuenta (Google Sign-In), que ya trae su enlace a la
 *   política de privacidad.
 * - [conPoliticaDePrivacidad]: iOS no tiene Cuenta, así que su enlace va en una pestaña propia.
 *   Android no pasa URL y se queda exactamente como estaba.
 */
internal fun categoriasDeAjustes(
    mundoDisponible: Boolean,
    conCuenta: Boolean,
    conPoliticaDePrivacidad: Boolean,
): List<SettingsCategory> = buildList {
    if (mundoDisponible) {
        add(SettingsCategory.Map)
        add(SettingsCategory.Controls)
        add(SettingsCategory.Gameplay)
    }
    add(SettingsCategory.Interface)
    add(SettingsCategory.Audio)
    if (conCuenta) add(SettingsCategory.Account)
    if (conPoliticaDePrivacidad) add(SettingsCategory.Privacy)
}
