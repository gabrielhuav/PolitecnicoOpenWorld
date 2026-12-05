package ovh.gabrielhuav.pow.domain.models.settings

import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.MapProvider

/**
 * Estilo de juego del mundo libre. Un solo ajuste que separa las dos versiones sin quitar contenido:
 * CLASICO = la experiencia de `main` (mapa no isométrico, sin supervivencia, combate original, interiores 2D) y
 * ZOMBOID = la nueva (vista isométrica, supervivencia estilo Project Zomboid y su combate).
 * Se guarda por nombre; los valores nuevos van AL FINAL. Misiones, sonidos e imágenes son los mismos en ambos.
 */
enum class GameStyle { CLASICO, ZOMBOID }

object GameStyleRules {
    /** El estilo que se usa si no hay nada guardado: el actual de la rama. */
    val DEFAULT = GameStyle.ZOMBOID

    /** Proveedor de mapa que implica el estilo (el clásico es el que traía `main`). */
    fun mapProvider(style: GameStyle): MapProvider = when (style) {
        GameStyle.CLASICO -> MapProvider.OSM_WEB
        GameStyle.ZOMBOID -> MapProvider.ISOMETRIC
    }

    /** La supervivencia solo existe en el estilo Zomboid; en el clásico queda apagada aunque haya un interruptor guardado. */
    fun survivalAllowed(style: GameStyle): Boolean = style == GameStyle.ZOMBOID

    /** Supervivencia efectiva: el estilo la permite y el interruptor guardado la pide. */
    fun survivalEffective(style: GameStyle, survivalSwitch: Boolean): Boolean = survivalAllowed(style) && survivalSwitch

    /** Lee un estilo guardado por nombre; lo desconocido o ausente cae al valor por defecto. */
    fun fromName(name: String?): GameStyle = GameStyle.entries.firstOrNull { it.name == name } ?: DEFAULT
}
