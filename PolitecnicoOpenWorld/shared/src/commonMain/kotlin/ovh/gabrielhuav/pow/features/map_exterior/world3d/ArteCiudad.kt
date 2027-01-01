package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.math.floor

/**
 * Variedad de la ciudad: qué árbol le toca a cada calle, qué puesto a cada esquina y de qué es cada piso, techo y muro.
 * Dónde va cada cosa lo sigue decidiendo [CiudadPlan]; aquí solo se escoge CUÁL. Se escoge con la semilla de siempre (calle,
 * lote o parque) y sin gastar números de los [Azar] del plano: así las casas y los lugares no se mueven.
 */
internal object ArteCiudad {
    /** Número de 0 a [n] - 1, siempre el mismo para la misma semilla. [uso] separa lo que se escoge con una sola semilla. */
    fun cual(semilla: Long, uso: Int, n: Int): Int {
        var z = semilla + (uso + 1) * -7046029254386353131L
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        return ((z xor (z ushr 31)) ushr 33).toInt() % n
    }

    fun <T> de(l: List<T>, semilla: Long, uso: Int = 0): T = l[cual(semilla, uso, l.size)]

    // ── Árboles ─────────────────────────────────────────────────────────────
    /** Metros de lado de una colonia: ahí las calles se parecen en sus árboles. */
    private const val COLONIA = 384f
    /** Cada renglón es lo que se planta en una calle. Las vecinas toman renglones seguidos, por eso van de parecido a parecido. */
    private val DE_CALLE = listOf(
        listOf("arbol_jacaranda_flor", "arbol_jacaranda_flor", "arbol_jacaranda_verde", "arbol_jacaranda"),
        listOf("arbol_fresno", "arbol_fresno_joven", "arbol_fresno", "arbol_trueno"),
        listOf("arbol_ficus_podado", "arbol_ficus_podado", "arbol_trueno", "arbol_ficus_alto"),
        listOf("arbol_naranjo", "arbol_nispero", "arbol_naranjo", "arbol_trueno"),
        listOf("arbol_colorin_flor", "arbol_colorin", "arbol_fresno_joven", "arbol_colorin_flor"),
        listOf("arbol_liquidambar", "arbol_liquidambar", "arbol_fresno", "arbol_jacaranda_verde"),
        listOf("arbol_cipres", "arbol_alamo", "arbol_cipres", "arbol_trueno"),
        listOf("arbol_aguacate", "arbol_nispero", "arbol_platano", "arbol_naranjo"),
        listOf("arbol_pirul", "arbol_tepozan", "arbol_pirul_grande", "arbol_tepozan"),
        listOf("arbol_washingtonia", "arbol_palmera", "arbol_yuca", "arbol_washingtonia"),
        listOf("arbol_eucalipto", "arbol_casuarina", "arbol_eucalipto_alto", "arbol_fresno"),
    )
    private val DE_AVENIDA = listOf(
        listOf("arbol_jacaranda_flor", "arbol_jacaranda_flor", "arbol_jacaranda", "arbol_jacaranda_verde"),
        listOf("arbol_palma_canaria", "arbol_washingtonia", "arbol_palma_canaria", "arbol_palmera"),
        listOf("arbol_fresno", "arbol_fresno", "arbol_liquidambar", "arbol_fresno_joven"),
        listOf("arbol_eucalipto_alto", "arbol_eucalipto", "arbol_casuarina", "arbol_pirul"),
        listOf("arbol_alamo", "arbol_ficus_alto", "arbol_alamo", "arbol_cipres"),
    )
    /** Copa angosta: para las banquetas pegadas a un campus, donde nada nuestro debe asomarse. */
    private val ANGOSTOS = listOf("arbol_cipres", "arbol_alamo", "arbol_ficus_podado", "arbol_trueno")
    private val DE_PARQUE = listOf(
        "arbol_fresno", "arbol_jacaranda", "arbol_colorin", "arbol_pirul", "arbol_eucalipto", "arbol_palmera", "arbol_jacaranda_flor",
        "arbol_jacaranda_verde", "arbol_cedro", "arbol_pino", "arbol_casuarina", "arbol_liquidambar", "arbol_sauce", "arbol_pirul_grande",
        "arbol_laurel", "arbol_hule", "arbol_ficus_alto", "arbol_fresno_joven", "arbol_colorin_flor", "arbol_cipres", "arbol_palma_canaria", "arbol_ahuehuete",
    )
    private val DE_PATIO = listOf(
        "arbol_fresno", "arbol_jacaranda", "arbol_eucalipto", "arbol_colorin", "arbol_pirul", "arbol_aguacate", "arbol_nispero", "arbol_naranjo",
        "arbol_platano", "arbol_hule", "arbol_pirul_grande", "arbol_tepozan", "arbol_jacaranda_flor", "arbol_cedro", "arbol_pino", "arbol_yuca", "arbol_ficus_alto",
    )
    private val DE_PLAZA = listOf("arbol_laurel", "arbol_jacaranda_flor", "arbol_fresno", "arbol_palma_canaria", "arbol_hule", "arbol_ficus_podado", "arbol_liquidambar")
    /** Especies distintas en un mismo parque. */
    private const val EN_PARQUE = 5

    /** Árbol de banqueta en (x, z). [v] = 0..1, el número que ya se sorteaba para escoger árbol. */
    fun arbolDeCalle(c: Calle3d, x: Float, z: Float, v: Float): String {
        val l = if (c.tipo == TipoCalle.AVENIDA) DE_AVENIDA else DE_CALLE
        val colonia = RejillaCalles.clave(floor(x / COLONIA).toInt(), floor(z / COLONIA).toInt())
        return en(l[(cual(colonia, 1, l.size) + cual(c.arte, 2, 3)) % l.size], v)
    }
    fun arbolAngosto(v: Float): String = en(ANGOSTOS, v)
    fun arbolDeParque(id: Long, v: Float): String = de(DE_PARQUE, id, 10 + (v * EN_PARQUE).toInt())
    fun arbolDePatio(v: Float): String = en(DE_PATIO, v)
    fun arbolDePlaza(id: Long): String = de(DE_PLAZA, id, 3)
    private fun en(l: List<String>, v: Float): String = l[(v * l.size).toInt().coerceIn(0, l.size - 1)]

    // ── Objetos ─────────────────────────────────────────────────────────────
    /** Lo que puede salir donde el plano pide cada cosa. El original sigue en la lista: el mundo no cambia de estilo, se mezcla. */
    private val FAMILIAS: Map<String, List<String>> = mapOf(
        "puesto_tacos" to listOf("puesto_tacos", "puesto_tacos_rojo", "puesto_tacos_blanco", "puesto_tortas"),
        "puesto_elotes" to listOf("puesto_elotes", "carrito_elotes", "carrito_camotes", "carrito_hot_dogs"),
        "puesto_tamales" to listOf("puesto_tamales", "puesto_jugos", "puesto_dulces"),
        "puesto_periodicos" to listOf("puesto_periodicos", "puesto_flores", "puesto_periodicos_cerrado"),
        "puesto_tianguis" to listOf("puesto_tianguis", "puesto_frutas", "puesto_ropa", "puesto_juguetes", "puesto_mascaras", "puesto_fundas", "puesto_dulces", "puesto_flores"),
        "carrito_helados" to listOf("carrito_helados", "carrito_paletas"),
        "bote_basura" to listOf("bote_basura", "bote_gris", "bote_naranja", "contenedor_reciclaje"),
        "tambo" to listOf("tambo", "tambo_azul", "trafitambo", "barrera_obra", "ladrillos", "contenedor_verde"),
        "bulto_basura" to listOf("bulto_basura", "bolsas_basura", "bolsas_basura", "cajas_carton", "costales"),
        "telefono" to listOf("telefono", "telefono_verde", "buzon", "parquimetro"),
        "jardinera" to listOf("jardinera", "maceton", "maceton", "macetas_geranio", "tocon"),
        "banca" to listOf("banca", "banca_herreria"),
        "bugambilia" to listOf("bugambilia_magenta", "bugambilia_blanca", "bugambilia_naranja"),
        "bafles" to listOf("bafles", "bafles_grandes"),
        "tinaco" to listOf("tinaco", "tinaco_negro", "tinaco_negro", "tinaco_gris"),
        "tanque_gas" to listOf("tanque_gas", "tanque_estacionario", "cilindros_gas"),
        "tendedero" to listOf("tendedero", "tendedero", "tendedero", "macetas_geranio"),
        "refrigerador" to listOf("refrigerador", "refrigerador_refrescos", "maquina_refrescos", "garrafones", "cajas_refresco"),
        "huacales" to listOf("huacales", "huacales_vacios", "costales"),
        "llantas" to listOf("llantas", "llantas_apiladas"),
    )

    /** Un modelo de la familia de [modelo]; el mismo si no tiene. */
    fun variante(modelo: String, semilla: Long): String = FAMILIAS[modelo]?.let { de(it, semilla, 20) } ?: modelo

    /** Lo que adorna un parque, además de los árboles. */
    val ADORNOS_PARQUE = listOf(
        "banca", "bugambilia", "maguey", "nopal", "arbusto", "jardinera", "bote_basura", "globero", "carrito_helados",
        "banca", "arbusto_redondo", "arrayan", "rosal", "hortensia", "lavanda", "agapando", "maguey_grande", "nopal_tunas", "organo", "pasto_seco_alto", "maleza",
    )

    // ── Pisos ───────────────────────────────────────────────────────────────
    /** Un material con el tinte que pide. */
    data class Material(val celda: Celda, val rgb: Int)

    // El arroyo va oscuro, la banqueta clara y las dos grises: así la calle se lee de un vistazo y el color queda para las fachadas.
    private val ARROYO_CALLE = listOf(
        Material(Celda.asfalto, 0xAEB1B8), Material(Celda.asfalto, 0xAEB1B8), Material(Celda.piso_asfalto_bacheo, 0xAEB1B8), Material(Celda.piso_asfalto_recien_puesto, 0xB8BBC2),
    )
    /** Sin nombre no se sabe de qué calle es pedazo: solo lo que combina con cualquiera. */
    private val ARROYO_SIN_NOMBRE = listOf(Material(Celda.asfalto, 0xAEB1B8), Material(Celda.asfalto, 0xAEB1B8), Material(Celda.piso_asfalto_bacheo, 0xAEB1B8))
    private val ARROYO_AVENIDA = listOf(Material(Celda.asfalto, 0x9EA2AB), Material(Celda.piso_asfalto_recien_puesto, 0xA8ACB5))
    /** 7 de cada 10 calles llevan banqueta de losas de concreto, 2 de concreto lavado y 1 de adoquín gris. Ninguna roja ni de laja. */
    private val BANQUETAS = List(7) { Celda.banqueta_losas } + List(2) { Celda.piso_banqueta_concreto_lavado } + Celda.piso_adoquin_hexagonal_gris
    private val ANDADORES = listOf(Celda.adoquin_gris, Celda.piso_adoquin_hexagonal_gris, Celda.adoquin_gris, Celda.piso_cantera_gris, Celda.piso_empedrado_rio)
    private val PLAZAS = listOf(
        Material(Celda.piso_cantera_gris, 0xFFFDF6), Material(Celda.adoquin_gris, 0xFFFCF6), Material(Celda.piso_cantera_gris, 0xFFFDF6),
    )
    /** El rojo de una plaza es solo el dibujo del piso. */
    private val DIBUJOS_PLAZA = listOf(Celda.adoquin_rojo, Celda.piso_cantera_rosa, Celda.piso_adoquin_hexagonal_rojo)
    // Los tintes azulados le bajan el color al pasto y a la tierra, que salían de juguete.
    // Casi todos llevan el mismo pasto que el terreno: un parque y el camellón de junto se tocan, y con dos verdes se veía la raya.
    private val PARQUES = listOf(Material(Celda.pasto, 0xD6D2FF), Material(Celda.pasto, 0xD6D2FF), Material(Celda.pasto, 0xD6D2FF), Material(Celda.piso_pasto_flores, 0xDCD0FF))
    private val CANCHAS = listOf(Celda.cancha, Celda.piso_cancha_concreto_verde)
    private val ESTACIONAMIENTOS = listOf(Material(Celda.asfalto, 0xC4C4C8), Material(Celda.piso_asfalto_bacheo, 0xC4C4C8), Material(Celda.piso_carretera_concreto, 0xD2D6DC))
    private val BALDIOS = listOf(Material(Celda.patio_tierra, 0xFFFAF0), Material(Celda.piso_tierra_hojas, 0xCCDCFA), Material(Celda.piso_tierra_seca_agrietada, 0xC2D2FA), Material(Celda.piso_pasto_seco, 0xC0C6FF), Material(Celda.piso_grava, 0xE4DED2))

    /** Lo que asoma del terreno entre calles y construcciones, según para qué se usa esa manzana ([CiudadPlan.terreno]). */
    enum class Terreno(internal val piso: Material) {
        PATIO(Material(Celda.patio_cemento, 0xDAD5CA)), TIERRA(Material(Celda.piso_pasto_seco, 0xC8E0DC)), PASTO(Material(Celda.pasto, 0xD6D2FF)),
    }
    /** La franja de tierra suelta entre dos terrenos distintos. */
    val TRANSICION = Material(Celda.patio_tierra, 0xFFF8EC)

    fun arroyo(c: Calle3d): Material = when {
        c.nombre == null -> if (c.tipo == TipoCalle.AVENIDA) ARROYO_AVENIDA[0] else de(ARROYO_SIN_NOMBRE, c.id, 30)
        else -> de(if (c.tipo == TipoCalle.AVENIDA) ARROYO_AVENIDA else ARROYO_CALLE, c.arte, 30)
    }
    fun banqueta(c: Calle3d): Celda = de(BANQUETAS, c.arte, 31)
    /** El concreto lavado viene arenoso: va más frío para que se lea como banqueta y no como terracería. */
    fun tinteDeBanqueta(b: Celda, gastada: Boolean): Int = if (b == Celda.piso_banqueta_concreto_lavado) (if (gastada) 0xC2C6CE else 0xD2D6DE) else if (gastada) 0xE2DFD8 else 0xF6F4EE
    /** La misma banqueta donde ya la levantaron las raíces (solo las de concreto). */
    fun rota(b: Celda): Celda = if (b == Celda.banqueta_losas) Celda.banqueta_parchada else if (b == Celda.banqueta || b == Celda.piso_banqueta_concreto_lavado) Celda.piso_banqueta_rota_raices else b
    fun andador(c: Calle3d): Celda = de(ANDADORES, c.arte, 32)
    fun plaza(id: Long): Material = de(PLAZAS, id, 33)
    fun dibujoDePlaza(id: Long): Celda = de(DIBUJOS_PLAZA, id, 200)
    fun parque(id: Long): Material = de(PARQUES, id, 34)
    /** El pasto sintético solo en las de futbol, que son las grandes. */
    fun cancha(id: Long, area: Float): Celda = if (area > 1200f && cual(id, 35, 2) == 0) Celda.piso_cancha_futbol_sintetica else de(CANCHAS, id, 36)
    fun estacionamiento(id: Long): Material = de(ESTACIONAMIENTOS, id, 37)
    fun baldio(semilla: Long): Material = de(BALDIOS, semilla, 38)

    // ── Techos y muros ──────────────────────────────────────────────────────
    private val AZOTEAS_ROJAS = listOf(Celda.azotea_roja, Celda.azotea_parchada, Celda.piso_impermeabilizante_rojo, Celda.azotea_parchada)
    private val AZOTEAS_GRISES = listOf(Celda.piso_impermeabilizante_blanco, Celda.azotea_gris_charcos, Celda.azotea_gris_charcos, Celda.piso_azotea_concreto_grietas, Celda.piso_concreto_manchado_humedad)
    private val LAMINAS = listOf(Celda.lamina, Celda.nave_lamina_ventanas, Celda.nave_lamina_ventanas, Celda.piso_lamina_galvanizada, Celda.piso_lamina_galvanizada, Celda.piso_lamina_oxidada)
    /** Lo que se pinta del color de la casa: viene en blanco en las texturas. */
    private val APLANADO = Celda.piso_aplanado_rugoso_blanco
    private val SE_PINTAN = setOf(
        Celda.muro_blanco, Celda.piso_tabique_pintado_blanco, Celda.piso_aplanado_rugoso_blanco, Celda.piso_blanco, Celda.alto_piso_alto_blanco_aire_acondicionado,
        Celda.alto_piso_alto_edificio_vivienda_blanco, Celda.casa_casa_planta_baja_blanco_percudido, Celda.casa_casa_planta_baja_blanco_guardapolvo,
    ) + Celda.entries.filter { "_n_" in it.name }
    /** Con qué tinte va [c] en una casa pintada de [color]; [propio] = el de las texturas que ya traen su pintura. */
    fun tinte(c: Celda, color: Int, propio: Int = 0xFFFFFF): Int = if (c in SE_PINTAN) color else propio

    /**
     * Qué tanto grita una construcción: seis de cada diez van tranquilas (pero pintadas, no grises), tres con color franco y una de acento. El
     * sorteo pide más acentos de los que quedan: los que tocarían a otro bajan a medio ([CiudadPlan]).
     */
    enum class Tono { APAGADO, MEDIO, ACENTO }
    fun tono(semilla: Long): Tono = cual(semilla, 201, 100).let { if (it < 60) Tono.APAGADO else if (it < 84) Tono.MEDIO else Tono.ACENTO }

    private val PINTURAS = mapOf(
        Tono.APAGADO to listOf(0xFFF4DA, 0xFFDE96, 0xF8BE8A, 0xAEDCAE, 0xFFB496, 0xFFDA6A, 0x9ED0F2, 0xFFB6BC, 0xC8DE92, 0xD4BCF0, 0x8CCCDC, 0x98DCCA),
        Tono.MEDIO to listOf(0xFFBE46, 0x52C6AE, 0xFF9160, 0x5AB0EC, 0xFF86A4, 0xA2D454, 0xC08CE6, 0xF8A238),
        Tono.ACENTO to listOf(0xD63A2A, 0x2456B8, 0xF29A12, 0xE0307E, 0x0E9484, 0x7C3CAE, 0xF0641E),
    )

    /**
     * Una ventana o una puerta recortada de una fachada (en pixeles de su celda de 256) para ponerla sobre cualquier muro liso: así un
     * costado de block o de tabique también tiene herrería. Conserva su tamaño y su altura: la celda mide 4 x 3 m.
     */
    class Vano(val celda: Celda, private val x0: Int, private val y0: Int, private val x1: Int, private val y1: Int, val rgb: Int = 0xFFFFFF, private val entera: Boolean = false) {
        val u0: Float get() = if (entera) 0.04f else x0 / 256f
        val u1: Float get() = if (entera) 0.96f else x1 / 256f
        val v0: Float get() = if (entera) 0.04f else y0 / 256f
        val v1: Float get() = if (entera) 0.96f else y1 / 256f
        val ancho: Float get() = (x1 - x0) / 64f
        val pie: Float get() = (256 - y1) * 3f / 256f
        val alto: Float get() = (256 - y0) * 3f / 256f
    }
    /** La ventana de cuarto de servicio viene suelta: toda su calca es la ventana. */
    private val DE_CUARTO = Vano(Celda.calca_ventana_cuarto, 64, 66, 192, 178, entera = true)
    private val VENTANAS = listOf(
        Vano(Celda.casa_casa_planta_baja_blanco_percudido, 18, 62, 132, 165), Vano(Celda.casa_casa_planta_baja_blanco_guardapolvo, 97, 60, 239, 164), Vano(Celda.casa_casa_planta_baja_beige_herreria, 12, 60, 156, 168),
        Vano(Celda.casa_casa_planta_baja_azul_cielo, 26, 58, 155, 170), Vano(Celda.casa_casa_planta_baja_tabique_aparente, 17, 62, 134, 170), Vano(Celda.casa_casa_planta_baja_cafe_cortina, 95, 60, 237, 172),
        Vano(Celda.casa_casa_planta_baja_rojo_oxido, 26, 58, 129, 172), Vano(Celda.alto_piso_alto_gris_moderno_ventanal, 15, 54, 245, 158), Vano(Celda.alto_piso_alto_blanco_aire_acondicionado, 46, 52, 148, 154),
        Vano(Celda.ventana_sola, 30, 28, 228, 222), DE_CUARTO, Vano(Celda.piso_tabique, 74, 60, 177, 176), Vano(Celda.alto_piso_alto_crema_cornisa_cantera, 32, 52, 224, 192), Vano(Celda.piso_blanco, 26, 60, 110, 190),
        Vano(Celda.alto_piso_alto_oficina_vieja_persianas, 10, 50, 246, 162), Vano(Celda.casa_casa_planta_baja_durazno_dos, 111, 74, 168, 170), Vano(Celda.casa_ventana, 48, 60, 210, 172),
    )
    private val VENTANALES = listOf(
        Vano(Celda.alto_piso_alto_concreto_setenta_ventana, 0, 66, 256, 160), Vano(Celda.alto_piso_alto_gris_moderno_ventanal, 15, 54, 245, 158), Vano(Celda.alto_piso_alto_oficina_vieja_persianas, 10, 50, 246, 162),
        Vano(Celda.piso_blanco, 26, 60, 110, 190), Vano(Celda.alto_piso_alto_blanco_aire_acondicionado, 46, 52, 148, 154), Vano(Celda.casa_casa_planta_baja_azul_cielo, 26, 58, 155, 170), Vano(Celda.ventana_sola, 30, 28, 228, 222),
    )
    /** Tres ventanas distintas para una construcción, la más común primero. */
    fun ventanas(semilla: Long, edificio: Boolean): List<Vano> {
        val l = if (edificio) VENTANALES else VENTANAS; val a = cual(semilla, 224, l.size); val b = 1 + cual(semilla, 225, l.size - 2)
        return listOf(l[a], l[(a + b) % l.size], l[(a + l.size - 1) % l.size])
    }
    /** Portones y zaguanes; el verde se pinta de otros colores. */
    private val PORTONES = listOf(
        Vano(Celda.obj_porton_cochera, 24, 20, 232, 256), Vano(Celda.casa_casa_planta_baja_gris_moderno, 84, 78, 246, 256), Vano(Celda.zaguan, 38, 38, 218, 256), Vano(Celda.obj_porton_cochera, 24, 20, 232, 256, 0xFFD8C8),
        Vano(Celda.casa_casa_planta_baja_gris_moderno, 84, 78, 246, 256, 0xE8D0B8), Vano(Celda.zaguan, 38, 38, 218, 256), Vano(Celda.casa_casa_planta_baja_blanco_percudido, 160, 62, 240, 256), Vano(Celda.casa_casa_planta_baja_beige_herreria, 168, 62, 244, 256),
    )
    fun porton(semilla: Long): Vano = de(PORTONES, semilla, 209)
    /** Puertas de edificio sin su rótulo ni su muro, para las que se repetirían a la vista: la de cristal y la verde de la unidad. */
    private val ENTRADAS = listOf(Vano(Celda.entrada_deptos, 81, 48, 196, 252), Vano(Celda.muro_unidad_habitacional_planta_baja, 62, 75, 193, 256))
    fun entrada(semilla: Long): Vano = de(ENTRADAS, semilla, 227)

    /**
     * Una construcción pareja: la planta baja con [puerta], lo demás de abajo, los pisos de arriba (el más común primero) y su color; 0 = el
     * que le toque de [PINTURAS]. Donde dice [liso] va el muro con ventanas recortadas ([VENTANAS]), y donde dice portón, uno de [PORTONES];
     * sin [alto], los pisos de arriba son así. [balcon] = el que llama la atención: va uno por casa y lejos de otro igual ([CiudadPlan]).
     * [propio] = tinte de las texturas que no se pintan, para bajarles el color.
     */
    class Fachada(
        val puerta: List<Celda>, val bajo: List<Celda>, val alto: List<Celda> = emptyList(), val color: Int = 0, val balcon: Celda? = null, val propio: Int = 0xFFFFFF, val liso: Celda = APLANADO,
    )

    private val LISA = Fachada(
        listOf(Celda.casa_casa_planta_baja_blanco_percudido, Celda.casa_casa_planta_baja_blanco_guardapolvo, Celda.obj_porton_cochera), listOf(APLANADO, Celda.obj_porton_cochera, APLANADO, Celda.casa_casa_planta_baja_blanco_guardapolvo),
    )
    /** La misma con el aplanado viejo, percudido. */
    private val LISA_VIEJA = Fachada(LISA.puerta, listOf(Celda.muro_blanco, Celda.casa_casa_planta_baja_blanco_percudido, Celda.obj_porton_cochera), liso = Celda.muro_blanco)
    // Las que se pintan de cualquier color, con su ventana, su reja y su guardapolvo ya dibujados en cada módulo.
    private val DE_REJA = Fachada(
        listOf(Celda.casa_n_porton_herreria, Celda.casa_n_puerta_servicio, Celda.casa_n_porton_cochera), listOf(Celda.casa_n_ventana_reja, Celda.casa_n_dos_ventanas, Celda.casa_n_medidor),
        listOf(Celda.alto_n_dos_ventanas, Celda.alto_n_ventana_chica, Celda.alto_n_balcon),
    )
    private val DE_COCHERA = Fachada(
        listOf(Celda.casa_n_porton_cochera, Celda.casa_n_puerta_servicio), listOf(Celda.casa_n_dos_ventanas, Celda.casa_n_patio_reja, Celda.casa_n_ventana_reja),
        listOf(Celda.alto_n_ventanal, Celda.alto_n_dos_ventanas, Celda.alto_n_ventana_chica),
    )
    private val DE_BALCON = Fachada(
        listOf(Celda.casa_n_puerta_servicio, Celda.casa_n_porton_herreria), listOf(Celda.casa_n_ventana_reja, Celda.casa_n_medidor, Celda.casa_n_dos_ventanas),
        listOf(Celda.alto_n_balcon, Celda.alto_n_dos_ventanas, Celda.alto_n_liso),
    )
    private val CASAS = mapOf(
        Tono.APAGADO to listOf(
            DE_REJA, DE_COCHERA, DE_BALCON, LISA, DE_REJA, LISA_VIEJA, DE_COCHERA,
            Fachada(listOf(Celda.casa_casa_planta_baja_verde_menta), listOf(Celda.casa_casa_planta_baja_verde_menta, Celda.piso_menta), listOf(Celda.piso_menta), 0xA6DCB0, Celda.alto_piso_alto_verde_menta_ropa, 0xFFECF8),
            Fachada(listOf(Celda.casa_casa_planta_baja_lila_ventana), listOf(Celda.casa_casa_planta_baja_lila_ventana), listOf(Celda.alto_piso_alto_lila_persiana_cerrada), 0xC9A8DC, propio = 0xF4FFF4),
            Fachada(listOf(Celda.casa_casa_planta_baja_block_gris), listOf(Celda.block, Celda.obj_porton_cochera), color = 0xF6D9A0, liso = Celda.block),
            Fachada(listOf(Celda.casa_casa_planta_baja_gris_moderno), listOf(Celda.ciego_gris), listOf(Celda.alto_piso_alto_gris_moderno_ventanal), 0xBFD6E6, liso = Celda.ciego_gris),
            Fachada(listOf(Celda.casa_casa_planta_baja_crema_cantera), listOf(Celda.casa_casa_planta_baja_crema_cantera, Celda.alto_piso_alto_crema_cornisa_cantera), listOf(Celda.alto_piso_alto_crema_cornisa_cantera, Celda.alto_piso_alto_oficina_vieja_persianas), 0xFFDD9C),
        ),
        Tono.MEDIO to listOf(
            DE_BALCON, DE_COCHERA, DE_REJA, LISA, DE_BALCON, DE_REJA,
            Fachada(listOf(Celda.casa_casa_planta_baja_azul_cielo), listOf(APLANADO), color = 0x9CCBE8),
            Fachada(listOf(Celda.casa_casa_planta_baja_beige_herreria), listOf(APLANADO), color = 0xF0D09C),
            Fachada(listOf(Celda.casa_casa_planta_baja_durazno_dos), listOf(APLANADO, Celda.casa_casa_planta_baja_durazno_dos), color = 0xF8B092, balcon = Celda.alto_piso_alto_durazno_terraza_barandal),
            Fachada(listOf(Celda.casa_casa_planta_baja_tabique_aparente), listOf(Celda.tabique, Celda.obj_porton_cochera), color = 0xF4B088, liso = Celda.tabique),
            Fachada(listOf(Celda.casa_casa_planta_baja_tabique_aparente, Celda.muro_entrada_vecindad), listOf(Celda.casa_casa_planta_baja_tabique_aparente), listOf(Celda.alto_piso_alto_tabique_aparente_ventana), 0xF4B088, liso = Celda.tabique),
            Fachada(listOf(Celda.casa_casa_planta_baja_verde_olivo), listOf(APLANADO), color = 0xC6C862),
            Fachada(listOf(Celda.casa_casa_planta_baja_cafe_cortina), listOf(APLANADO), color = 0xF0AE88),
        ),
        Tono.ACENTO to listOf(
            DE_REJA, DE_BALCON, DE_COCHERA,
            Fachada(listOf(Celda.casa_casa_planta_baja_amarillo_mango), listOf(Celda.piso_amarillo), listOf(Celda.piso_amarillo), 0xE0AE50, Celda.alto_piso_alto_amarillo_mango_balcon),
            Fachada(listOf(Celda.casa_casa_planta_baja_azul_anil), listOf(Celda.alto_piso_alto_azul_anil_dos), listOf(Celda.alto_piso_alto_azul_anil_dos), 0x3C5C92, Celda.piso_azul),
            Fachada(listOf(Celda.casa_casa_planta_baja_rosa_mexicano), listOf(Celda.piso_rosa), listOf(Celda.piso_rosa), 0xC2557F, Celda.alto_piso_alto_rosa_mexicano_balcon),
            Fachada(listOf(Celda.casa_casa_planta_baja_turquesa_nicho), listOf(Celda.casa_ventana), listOf(Celda.alto_piso_alto_turquesa_celosia), 0x4E9C90),
            Fachada(listOf(Celda.casa_casa_planta_baja_terracota_zaguan), listOf(Celda.casa_casa_planta_baja_terracota_zaguan), listOf(Celda.alto_piso_alto_terracota_ventana_arco), 0xB5573C),
            Fachada(listOf(Celda.casa_casa_planta_baja_naranja_cochera), listOf(Celda.zaguan), listOf(Celda.piso_mamey, Celda.alto_piso_alto_naranja_antena_cables), 0xD88A52),
            Fachada(listOf(Celda.casa_casa_planta_baja_mostaza_reja), listOf(Celda.casa_casa_planta_baja_mostaza_reja), listOf(Celda.alto_piso_alto_mostaza_toldo_lona), 0xCE9E46),
            Fachada(listOf(Celda.casa_casa_planta_baja_rojo_oxido), listOf(APLANADO), color = 0xB4543F),
            Fachada(listOf(Celda.casa_casa_planta_baja_vino_puerta), listOf(APLANADO), color = 0x8E4650),
            Fachada(listOf(Celda.casa_casa_planta_baja_coral_azulejo), listOf(APLANADO), color = 0xF0806C),
            Fachada(listOf(Celda.casa_casa_planta_baja_verde_bandera), listOf(APLANADO), color = 0x4E8C66),
        ),
    )
    // Edificios: la planta baja trae su propia pintura y los pisos se pintan.
    private val DE_DEPARTAMENTOS = Fachada(
        listOf(Celda.bajo_entrada), listOf(Celda.bajo_ventana_reja, Celda.bajo_cochera, Celda.bajo_local_vacio), listOf(Celda.alto_n_dos_ventanas, Celda.alto_n_balcon, Celda.alto_n_ventana_chica),
    )
    private val DE_OFICINAS = Fachada(
        listOf(Celda.bajo_entrada), listOf(Celda.bajo_oficina, Celda.bajo_servicio, Celda.bajo_celosia), listOf(Celda.alto_n_ventanal, Celda.alto_n_dos_ventanas, Celda.alto_n_ventana_chica),
    )
    private val DE_BALCONES = Fachada(
        listOf(Celda.bajo_entrada), listOf(Celda.bajo_ventana_reja, Celda.bajo_celosia, Celda.bajo_cochera), listOf(Celda.alto_n_balcon, Celda.alto_n_ventanal, Celda.alto_n_dos_ventanas),
    )
    private val EDIFICIOS = mapOf(
        Tono.APAGADO to listOf(
            DE_DEPARTAMENTOS, DE_OFICINAS, DE_BALCONES, DE_DEPARTAMENTOS,
            Fachada(listOf(Celda.entrada_deptos), listOf(Celda.ventana_sola), listOf(Celda.piso_setentas, Celda.alto_piso_alto_concreto_setenta_ventana, Celda.ventana_sola), 0xF0CE94),
            Fachada(listOf(Celda.entrada_deptos), listOf(Celda.ventana_sola), listOf(Celda.alto_piso_alto_concreto_setenta_ventana, Celda.piso_setentas, Celda.ventana_sola), 0xA9D3D8),
            Fachada(listOf(Celda.entrada_deptos), listOf(Celda.alto_piso_alto_oficina_vieja_persianas), listOf(Celda.alto_piso_alto_oficina_vieja_persianas, Celda.alto_piso_alto_crema_cornisa_cantera, Celda.alto_piso_alto_beige_ventana_bano), 0xFFDD9C),
            Fachada(listOf(Celda.casa_casa_planta_baja_gris_moderno), listOf(Celda.ciego_gris), listOf(Celda.alto_piso_alto_gris_moderno_ventanal, Celda.piso_oficina, Celda.alto_piso_alto_gris_moderno_ventanal), 0xBFD6E6, liso = Celda.ciego_gris),
        ),
        Tono.MEDIO to listOf(
            DE_BALCONES, DE_DEPARTAMENTOS, DE_OFICINAS, DE_DEPARTAMENTOS,
            Fachada(listOf(Celda.muro_unidad_habitacional_planta_baja), listOf(Celda.muro_unidad_habitacional_piso_tipo), listOf(Celda.muro_unidad_habitacional_piso_tipo, Celda.piso_tabique, Celda.alto_piso_alto_tabique_aparente_ventana), 0xF0BE8C),
            Fachada(listOf(Celda.muro_unidad_habitacional_planta_baja), listOf(Celda.piso_tabique), listOf(Celda.piso_unidad, Celda.muro_unidad_habitacional_piso_tipo, Celda.piso_tabique), 0xF0BE8C),
            Fachada(listOf(Celda.entrada_deptos), listOf(APLANADO), listOf(Celda.alto_piso_alto_mosaico_veneciano_azul), 0x8CB4DC),
            Fachada(listOf(Celda.entrada_deptos), listOf(Celda.piso_menta), listOf(Celda.piso_menta), 0xA8CCB0, Celda.alto_piso_alto_mosaico_veneciano_verde),
        ),
        Tono.ACENTO to listOf(
            DE_DEPARTAMENTOS, DE_BALCONES, DE_OFICINAS,
            Fachada(listOf(Celda.entrada_deptos), listOf(Celda.alto_piso_alto_ladrillo_rojo_barnizado), listOf(Celda.alto_piso_alto_ladrillo_rojo_barnizado), 0x9C4A3A),
            Fachada(listOf(Celda.entrada_deptos), listOf(Celda.alto_piso_alto_oficina_vidrio_marcos), listOf(Celda.alto_piso_alto_edificio_vivienda_ocre, Celda.alto_piso_alto_oficina_vidrio_marcos, Celda.alto_piso_alto_edificio_vivienda_ocre), 0xCE9A4C),
        ),
    )
    /** Escogido para que las cuadras donde arranca el juego no salgan todas de block ni de gris. */
    private const val USO_FACHADA = 30_745
    fun fachada(semilla: Long, edificio: Boolean, tono: Tono): Fachada = de((if (edificio) EDIFICIOS else CASAS).getValue(tono), semilla, USO_FACHADA)
    /**
     * Las que traen cantera, arco, macetas o azulejo, para la casa de la esquina y la que lleva mural o está junto a uno: son las que más se
     * miran. En las calmadas entran también las claras de color medio, que si no son tres.
     */
    private val RICAS: Map<Tono, List<Fachada>> by lazy {
        fun hay(t: Tono) = CASAS.getValue(t).filter { it.puerta[0].name.startsWith("casa_casa_") && it.puerta[0] !in SENCILLAS }.distinct()
        mapOf(Tono.APAGADO to hay(Tono.APAGADO) + hay(Tono.MEDIO).filter { it.liso == APLANADO }, Tono.MEDIO to hay(Tono.MEDIO), Tono.ACENTO to hay(Tono.ACENTO))
    }
    private val SENCILLAS = setOf(Celda.casa_casa_planta_baja_blanco_percudido, Celda.casa_casa_planta_baja_blanco_guardapolvo, Celda.casa_casa_planta_baja_block_gris, Celda.casa_casa_planta_baja_gris_moderno)
    fun esRica(f: Fachada): Boolean = RICAS.values.any { f in it }
    /** Una de las [RICAS] que no esté en [usadas] (las de junto). */
    fun rica(semilla: Long, tono: Tono, usadas: List<Fachada>): Fachada {
        val l = RICAS.getValue(tono); val a = cual(semilla, 229, l.size)
        return l.indices.map { l[(a + it) % l.size] }.firstOrNull { it !in usadas } ?: l[a]
    }
    private fun dePuerta(c: Celda): Fachada = RICAS.values.flatten().first { it.puerta[0] == c }
    /** La morada del arco con herrería y la crema de cantera. */
    val MORADA: Fachada by lazy { dePuerta(Celda.casa_casa_planta_baja_lila_ventana) }
    val CREMA: Fachada by lazy { dePuerta(Celda.casa_casa_planta_baja_crema_cantera) }

    /** Los pisos de arriba de [f]; a la que solo trae uno o dos dibujos se le suma su muro liso, que lleva ventanas sueltas distintas. */
    fun altos(f: Fachada): List<Celda> = if (f.alto.isEmpty() || f.alto.distinct().size > 2) f.alto else f.alto.distinct() + f.liso
    /** La planta baja de un edificio largo: sin más puertas que las de sus entradas, ni «se renta», que repetidos se notan. */
    fun bajos(f: Fachada): List<Celda> {
        val l = f.bajo.distinct() - Celda.obj_porton_cochera - Celda.bajo_local_vacio - f.puerta.toSet()
        return (if (l.firstOrNull()?.textura == 4) l + f.liso else l.take(1) + f.liso + f.alto.take(2)).distinct()
    }
    /** El dibujo del módulo [k] en el piso [p], repartido parejo: nunca hay tres iguales seguidos. */
    fun <T> alterna(l: List<T>, semilla: Long, k: Int, p: Int): T = l[(k + cual(semilla, 3000 + k / 2 * 31 + p, l.size)) % l.size]

    /** De qué color va pintada: el de la fachada o, si es de las que se pintan, el que le toque a la casa. */
    fun pintura(f: Fachada, semilla: Long, tono: Tono): Int = if (f.color != 0) f.color else de(PINTURAS.getValue(tono), semilla, 203)

    /** Pared de costados y fondos: pintada, o el material a la vista con sus castillos. */
    private val MEDIANERAS = listOf(Celda.med_n_manchas, Celda.med_n_losas, Celda.med_n_manchas, Celda.med_n_losas, Celda.med_n_manchas, Celda.med_tabique_castillos, Celda.med_block_castillos, Celda.med_n_manchas, Celda.med_n_losas, Celda.med_block_enjarre, Celda.med_n_manchas, Celda.med_n_losas)
    /** Un edificio nunca va de block: tanto gris apaga la cuadra. */
    fun medianera(semilla: Long, edificio: Boolean): Celda = de(MEDIANERAS, semilla, 226).let { if (edificio && it.name.startsWith("med_block")) Celda.med_n_manchas else it }
    /** Módulos completos para un costado pintado: abajo y arriba, con ventana, y las columnas de baños y de bajadas. */
    private val DE_ABAJO = listOf(Celda.casa_n_ventana_reja, Celda.casa_n_dos_ventanas, Celda.casa_n_medidor)
    private val DE_ARRIBA = listOf(Celda.alto_n_dos_ventanas, Celda.alto_n_ventana_chica, Celda.alto_n_ventanal)
    fun modulo(semilla: Long, k: Int, piso: Int): Celda = if (piso == 0) de(DE_ABAJO, semilla, 250 + k) else de(DE_ARRIBA, semilla, 256 + k % 2)
    /** Lo que no es pared en un módulo que se pinta, en partes de su celda. La [puerta] lleva su propia pintura; lo demás, la del dibujo. */
    class Pieza(val u0: Float, val v0: Float, val u1: Float, val v1: Float, val puerta: Boolean = false)
    val PIEZAS: Map<Celda, List<Pieza>> = mapOf(
        Celda.casa_n_porton_cochera to listOf(Pieza(0.142f, 0.235f, 0.86f, 1f, puerta = true)),
        Celda.casa_n_porton_herreria to listOf(Pieza(0.2f, 0.275f, 0.8f, 1f)),
        Celda.casa_n_puerta_servicio to listOf(Pieza(0.675f, 0.282f, 0.87f, 1f, puerta = true)),
        Celda.casa_n_ventana_reja to listOf(Pieza(0.145f, 0.175f, 0.46f, 0.63f)),
        Celda.casa_n_dos_ventanas to listOf(Pieza(0.272f, 0.242f, 0.42f, 0.667f), Pieza(0.58f, 0.242f, 0.728f, 0.667f)),
        Celda.casa_n_patio_reja to listOf(Pieza(0.125f, 0.18f, 0.875f, 0.746f)),
        Celda.alto_n_dos_ventanas to listOf(Pieza(0.174f, 0.22f, 0.436f, 0.6f), Pieza(0.565f, 0.22f, 0.827f, 0.6f)),
        Celda.alto_n_ventanal to listOf(Pieza(0.118f, 0.228f, 0.884f, 0.625f)),
        Celda.alto_n_balcon to listOf(Pieza(0.37f, 0.072f, 0.63f, 0.76f)),
        Celda.alto_n_ventana_chica to listOf(Pieza(0.236f, 0.235f, 0.468f, 0.396f)),
    )
    private val PUERTAS = listOf(0x7A4A30, 0x2F6B58, 0xE8E4DA, 0x8C3430, 0x3C5C88, 0xA8B0B4, 0x5A6A3C)
    fun colorDePuerta(semilla: Long): Int = de(PUERTAS, semilla, 217)
    /** ¿La pared aguanta la textura al doble de tamaño? Un aplanado sí; un tabique de medio metro, no. */
    fun seEstira(c: Celda): Boolean = c == APLANADO || c == Celda.muro_blanco || c == Celda.ciego_gris
    /** El color de un costado: casi siempre el de la casa; el de las de acento, solo la mitad de las veces, que es mucho muro. */
    fun colorDeCostado(semilla: Long, tono: Tono, color: Int): Int = if (cual(semilla, 205, 4) >= if (tono == Tono.ACENTO) 2 else 1) color else de(PINTURAS.getValue(Tono.APAGADO), semilla, 206)
    /** Qué tan fuerte es un color: 0 es gris y 1, puro. */
    fun saturacion(rgb: Int): Float { val r = rgb shr 16 and 255; val g = rgb shr 8 and 255; val b = rgb and 255; val x = maxOf(r, g, b); return if (x == 0) 0f else (x - minOf(r, g, b)) / x.toFloat() }
    fun colorDeBarda(semilla: Long): Int = de(PINTURAS.getValue(if (cual(semilla, 205, 2) == 0) Tono.MEDIO else Tono.APAGADO), semilla, 206)
    fun tinteDeMuro(c: Celda, color: Int): Int = if (c == Celda.tabique) 0xE0D4D0 else tinte(c, color)

    /** Guardapolvo de costados y bardas. */
    private val GUARDAPOLVOS = listOf(0x5C2C26, 0x2F3839, 0x54504A, 0x3A4652)
    fun guardapolvo(semilla: Long): Int = de(GUARDAPOLVOS, semilla, 207)

    // ── Bardas y naves ──────────────────────────────────────────────────────
    private val BARDAS_LISAS = listOf(
        Celda.piso_aplanado_rugoso_blanco, Celda.barda_block_encalada, Celda.barda_guardapolvo_rojo, Celda.piso_tabique_pintado_blanco, Celda.tabique, Celda.barda_blanca_vieja, Celda.piso_aplanado_rugoso_blanco, Celda.piso_piedra_braza,
    )
    fun barda(semilla: Long): Celda = de(BARDAS_LISAS, semilla, 208)
    /** Muralla pintada con ganas. De estas va una por lote y a [CiudadPlan.ENTRE_IGUALES] metros de otra igual. */
    val EN_BARDA = listOf(
        Celda.mural_mercado_1, Celda.mural_hormigas_1, Celda.mural_industria_1, Celda.barda_se_vende, Celda.barda_firmas,
        Celda.barda_sonidero, Celda.mural_maguey, Celda.muro_barda_block_bugambilia_pintada, Celda.muro_barda_anuncio_baile_sonidero_inventado, Celda.muro_barda_blanca_grafiti,
        Celda.muro_mural_ajolotes, Celda.muro_mural_luchadores_inventados, Celda.muro_mural_maiz_volcanes, Celda.muro_mural_catrina, Celda.muro_mural_estudiantes, Celda.muro_mural_metro_naranja, Celda.muro_parque_juegos_barda,
    )
    /** En el frente de una casa: solo los de un módulo. */
    val EN_CASA by lazy { EN_BARDA.filter { mitad(it) == null && it.name.startsWith("mu") } }
    val EN_COSTADO = listOf(
        Celda.med_lona, Celda.med_anuncio_viejo, Celda.med_casa_demolida, Celda.mural_mercado_1, Celda.mural_industria_1, Celda.mural_hormigas_1,
        Celda.barda_sonidero, Celda.mural_maguey, Celda.ciego_anuncio, Celda.muro_barda_anuncio_baile_sonidero_inventado, Celda.muro_barda_blanca_grafiti, Celda.muro_mural_ajolotes,
        Celda.muro_mural_luchadores_inventados, Celda.muro_mural_maiz_volcanes, Celda.muro_mural_catrina, Celda.muro_mural_estudiantes, Celda.muro_mural_metro_naranja,
    )
    /** Los murales de ocho metros van en dos celdas: la segunda mitad de cada uno. */
    private val MITADES = mapOf(Celda.mural_mercado_1 to Celda.mural_mercado_2, Celda.mural_hormigas_1 to Celda.mural_hormigas_2, Celda.mural_industria_1 to Celda.mural_industria_2)
    fun mitad(c: Celda): Celda? = MITADES[c]
    val EN_CORTINA = listOf(Celda.cortina_grafiti, Celda.obj_cortina_metalica_grafiti)
    /** Los balcones que se reconocen: tampoco se repiten juntos. */
    val BALCONES = CASAS.values.flatten().mapNotNull { it.balcon } + Celda.alto_piso_alto_mosaico_veneciano_verde

    /** Muro de abajo de una nave: liso y con sus ventanas altas. */
    private val NAVES = listOf(Celda.tabique to Celda.muro_bodega_tabique_ventanas_altas_rotas, Celda.nave_block_lamina to Celda.piso_block, Celda.nave_muro_ciego to Celda.muro_bodega_tabique_ventanas_altas_rotas)
    fun nave(semilla: Long): Pair<Celda, Celda> = de(NAVES, semilla, 210)
    private val COLORES_NAVE = listOf(0xD0D2D2, 0xC9C3B8, 0xB9B6AC, 0xB2BBAE)
    fun colorDeNave(semilla: Long): Int = de(COLORES_NAVE, semilla, 211)

    fun azotea(roja: Boolean, semilla: Long): Celda = de(if (roja) AZOTEAS_ROJAS else AZOTEAS_GRISES, semilla, 42)
    fun lamina(semilla: Long): Celda = de(LAMINAS, semilla, 43)
}
