package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.math.max

// Atlas de texturas estilo PS1 (WORLD3D/atlas.webp). El orden sale de `tools/mundo3d/celdas.json`, que es la única
// fuente de verdad: AtlasPs1Test compara esta lista contra ese archivo.

@Suppress("EnumEntryName", "unused")
enum class Celda {
    asfalto, banqueta, adoquin_rojo, adoquin_gris, pasto, tierra, piedra_volcanica, concreto,
    tabique, block, muro_blanco, lamina, azotea_roja, azulejo, madera, persiana,
    abarrotes, tortilleria, taqueria, farmacia, papeleria, conveniencia, estetica, vulcanizadora,
    cortina_grafiti, zaguan, casa_ventana, fonda, mural_maguey, barda_sonidero, panaderia, entrada_deptos,
    piso_mamey, piso_azul, piso_tabique, piso_block, piso_unidad, piso_setentas, piso_menta, piso_amarillo,
    piso_oficina, piso_aula, piso_blanco, piso_rosa, ciego_gris, ciego_anuncio, piso_noche, celosia,
    puesto_tacos, lona_rosa, arcade, telefono, tinaco, tambo, carrito_elotes, huacal,
    bote_tamales, periodicos, refrigerador, nicho, transformador, cartel_lucha, se_renta, bocina,
    fresno, jacaranda, palmera, eucalipto, colorin, pirul, arbusto, bugambilia,
    maguey, nopal, seto, pasto_alto, papel_picado, malla, reja_roja, globos,
    liso, pintura, vidrio_auto, llanta, auto_frente, auto_atras, metal, negro,
    raya_blanca, raya_amarilla, cebra, tope, guarnicion, coladera, halo, sombra,
    uam_ventana_corrida, uam_parteluz, uam_cancel, uam_plaza, uam_azotea, cancha, tartan, gradas,
    uam_reja, uam_mural, puerta_doble, ventana_sola, tablero_avisos, escalones, jardinera, agua,
    letrero_uam, alto, no_estacionar, flecha, placa_calle, semaforo, parabus, letrero_metro,
    anuncio_sonidero, lona_menu, letrero_hielo, letrero_grua, letrero_tienda, bandera, pantalla, letrero_taxi;

    /** Esquina de la celda en el atlas, 0..1, metida medio texel para que nunca sangre la vecina. */
    val u0: Float get() = (px + 0.5f) / AtlasPs1.ANCHO
    val v0: Float get() = (py + 0.5f) / AtlasPs1.ALTO
    val lado: Float get() = AtlasPs1.CELDA - 1f
    private val px: Int get() = ((ordinal shr 4) % 4) * 4 * AtlasPs1.CELDA + (ordinal and 3) * AtlasPs1.CELDA
    private val py: Int get() = ((ordinal shr 4) shr 2) * 4 * AtlasPs1.CELDA + ((ordinal and 15) shr 2) * AtlasPs1.CELDA
}

object AtlasPs1 {
    const val ANCHO = 2048
    const val ALTO = 1024
    const val CELDA = 128
    const val RUTA = "WORLD3D/atlas.webp"
    const val RUTA_CIELO = "WORLD3D/cielo.webp"
    const val RUTA_PERSONAJES = "WORLD3D/personajes.webp"
}

/**
 * Capas de dibujo de una malla. Las 5 primeras son las de `p3d.mjs`. [DETALLE] son adornos que solo se dibujan de cerca y
 * [LEJOS] su versión de unos cuantos triángulos, que se dibuja justo donde el detalle ya no.
 */
object Capa {
    const val SUELO = 0
    const val MARCAS = 1
    const val SOLIDO = 2
    const val RECORTE = 3
    const val LUZ = 4
    const val DETALLE = 5
    const val LEJOS = 6
    const val TOTAL = 7
}

/** Significado de `w` en las mallas estáticas. */
object Marca3d {
    const val NORMAL = 0
    /** Cristal que se enciende de noche (solo los texeles con alfa 191). */
    const val VENTANA = 1
    /** Brilla por sí mismo de noche (faroles, neón). */
    const val ENCENDIDO = 2
    /** Se mece con el viento. */
    const val VAIVEN = 3
}

/** Luz horneada por cara. Misma fórmula que `luzCara` de `tools/mundo3d/p3d.mjs`: el día y la noche solo la multiplican. */
object LuzPs1 {
    private const val SX = -0.448_991f
    private const val SY = 0.778_251f
    private const val SZ = 0.439_013f
    fun cara(nx: Float, ny: Float, nz: Float): Float =
        0.56f + 0.44f * max(0f, nx * SX + ny * SY + nz * SZ) + 0.05f * max(0f, ny)
    val ARRIBA: Float = cara(0f, 1f, 0f)
}
