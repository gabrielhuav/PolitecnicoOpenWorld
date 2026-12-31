package ovh.gabrielhuav.pow.domain.models.settings

import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.MapProvider

/**
 * Estilo de juego del mundo libre. Un solo ajuste que separa las tres versiones sin quitar contenido:
 * CLASICO = la experiencia de `main` (mapa no isométrico, sin supervivencia, combate original, interiores 2D) y
 * ZOMBOID = vista isométrica, supervivencia estilo Project Zomboid y su combate; MUNDO_3D = la ciudad en 3D (tercera
 * persona, primera persona y vista aérea) con tráfico, policía y campaña, sin supervivencia.
 * Se guarda por nombre; los valores nuevos van AL FINAL. Misiones, sonidos e imágenes son los mismos en ambos.
 */
enum class GameStyle { CLASICO, ZOMBOID, MUNDO_3D }

object GameStyleRules {
    /** El estilo que se usa si no hay nada guardado. Quien ya eligió otro conserva el suyo. */
    val DEFAULT = GameStyle.MUNDO_3D

    /** Proveedor de mapa que implica el estilo (el clásico es el que traía `main`). */
    fun mapProvider(style: GameStyle): MapProvider = when (style) {
        GameStyle.CLASICO -> MapProvider.OSM_WEB
        GameStyle.ZOMBOID -> MapProvider.ISOMETRIC
        GameStyle.MUNDO_3D -> MapProvider.WORLD_3D
    }

    /** La supervivencia solo existe en el estilo Zomboid; en el clásico queda apagada aunque haya un interruptor guardado. */
    fun survivalAllowed(style: GameStyle): Boolean = style == GameStyle.ZOMBOID

    /** Supervivencia efectiva: el estilo la permite y el interruptor guardado la pide. */
    fun survivalEffective(style: GameStyle, survivalSwitch: Boolean): Boolean = survivalAllowed(style) && survivalSwitch

    /** Lee un estilo guardado por nombre; lo desconocido o ausente cae al valor por defecto. */
    fun fromName(name: String?): GameStyle = GameStyle.entries.firstOrNull { it.name == name } ?: DEFAULT
}
