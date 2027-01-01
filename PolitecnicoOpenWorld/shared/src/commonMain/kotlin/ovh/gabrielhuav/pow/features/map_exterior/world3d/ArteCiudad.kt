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

    private val ARROYO_CALLE = listOf(
        Material(Celda.asfalto, 0xDADDE6), Material(Celda.asfalto, 0xDADDE6), Material(Celda.piso_asfalto_bacheo, 0xDADDE6),
        Material(Celda.piso_asfalto_recien_puesto, 0xE6E8F0), Material(Celda.piso_carretera_concreto, 0xD0D6E0),
    )
    /** Sin nombre no se sabe de qué calle es pedazo: solo lo que combina con cualquiera. */
    private val ARROYO_SIN_NOMBRE = listOf(Material(Celda.asfalto, 0xDADDE6), Material(Celda.asfalto, 0xDADDE6), Material(Celda.piso_asfalto_bacheo, 0xDADDE6))
    private val ARROYO_AVENIDA = listOf(
        Material(Celda.asfalto, 0xC6CAD6), Material(Celda.piso_asfalto_recien_puesto, 0xD6D9E4), Material(Celda.piso_carretera_concreto, 0xC0C8D4),
    )
    private val BANQUETAS = listOf(
        Celda.banqueta, Celda.banqueta, Celda.piso_banqueta_concreto_lavado, Celda.piso_banqueta_concreto_lavado, Celda.piso_adoquin_hexagonal_gris,
        Celda.piso_adoquin_hexagonal_rojo, Celda.piso_piedra_laja,
    )
    private val ANDADORES = listOf(
        Celda.adoquin_gris, Celda.piso_adoquin_hexagonal_gris, Celda.piso_adoquin_hexagonal_rojo, Celda.piso_piedra_laja, Celda.piso_empedrado_rio, Celda.piso_adoquin_espiga_amarillo,
    )
    private val PLAZAS = listOf(
        Celda.adoquin_rojo, Celda.piso_adoquin_hexagonal_rojo, Celda.piso_piedra_laja, Celda.piso_cantera_rosa, Celda.piso_adoquin_espiga_amarillo, Celda.piso_adoquin_hexagonal_gris,
    )
    private val PARQUES = listOf(Celda.pasto, Celda.piso_pasto_flores, Celda.piso_pasto_alto, Celda.pasto)
    private val CANCHAS = listOf(Celda.cancha, Celda.piso_cancha_concreto_verde)
    private val ESTACIONAMIENTOS = listOf(Celda.asfalto, Celda.piso_asfalto_bacheo, Celda.piso_carretera_concreto)
    private val BALDIOS = listOf(
        Celda.pasto, Celda.piso_pasto_seco, Celda.piso_pasto_alto, Celda.piso_tierra_hojas, Celda.piso_tierra_seca_agrietada, Celda.piso_grava, Celda.piso_tezontle_triturado,
    )
    private val TERRENO_TIERRA = listOf(Celda.tierra, Celda.piso_tierra_seca_agrietada, Celda.piso_tierra_hojas)
    private val TERRENO_PASTO = listOf(Celda.pasto, Celda.piso_pasto_seco, Celda.piso_pasto_alto)
    private val TERRENO_FIRME = listOf(Celda.uam_azotea, Celda.piso_azotea_concreto_grietas, Celda.piso_grava)

    fun arroyo(c: Calle3d): Material = when {
        c.nombre == null -> if (c.tipo == TipoCalle.AVENIDA) ARROYO_AVENIDA[0] else de(ARROYO_SIN_NOMBRE, c.id, 30)
        else -> de(if (c.tipo == TipoCalle.AVENIDA) ARROYO_AVENIDA else ARROYO_CALLE, c.arte, 30)
    }
    fun banqueta(c: Calle3d): Celda = de(BANQUETAS, c.arte, 31)
    /** La misma banqueta donde ya la levantaron las raíces (solo las de concreto). */
    fun rota(b: Celda): Celda = if (b == Celda.banqueta || b == Celda.piso_banqueta_concreto_lavado) Celda.piso_banqueta_rota_raices else b
    fun andador(c: Calle3d): Celda = de(ANDADORES, c.arte, 32)
    fun plaza(id: Long): Celda = de(PLAZAS, id, 33)
    fun parque(id: Long): Celda = de(PARQUES, id, 34)
    /** El pasto sintético solo en las de futbol, que son las grandes. */
    fun cancha(id: Long, area: Float): Celda = if (area > 1200f && cual(id, 35, 2) == 0) Celda.piso_cancha_futbol_sintetica else de(CANCHAS, id, 36)
    fun estacionamiento(id: Long): Celda = de(ESTACIONAMIENTOS, id, 37)
    fun baldio(semilla: Long): Celda = de(BALDIOS, semilla, 38)
    fun terrenoTierra(zona: Long): Celda = de(TERRENO_TIERRA, zona, 39)
    fun terrenoPasto(zona: Long): Celda = de(TERRENO_PASTO, zona, 40)
    fun terrenoFirme(zona: Long): Celda = de(TERRENO_FIRME, zona, 41)

    // ── Techos y muros ──────────────────────────────────────────────────────
    private val AZOTEAS_ROJAS = listOf(Celda.azotea_roja, Celda.piso_impermeabilizante_rojo)
    private val AZOTEAS_GRISES = listOf(Celda.uam_azotea, Celda.piso_impermeabilizante_blanco, Celda.piso_azotea_concreto_grietas, Celda.piso_concreto_manchado_humedad)
    private val LAMINAS = listOf(Celda.lamina, Celda.lamina, Celda.piso_lamina_galvanizada, Celda.piso_lamina_galvanizada, Celda.piso_lamina_oxidada)
    private val COSTADOS_BARDA = listOf(Celda.block, Celda.piso_block_enjarre_medias, Celda.piso_tabique_rojo_limpio, Celda.piso_piedra_braza)
    /** Costados y fondos de casa. Los blancos se pintan del color de la casa ([SE_PINTAN]). */
    val MUROS = listOf(
        Celda.muro_blanco, Celda.muro_blanco, Celda.tabique, Celda.block, Celda.ciego_gris, Celda.piso_block_enjarre_medias, Celda.piso_tabique_rojo_limpio,
        Celda.piso_tabique_pintado_blanco, Celda.piso_aplanado_rugoso_blanco, Celda.piso_aplanado_rugoso_blanco, Celda.piso_aplanado_amarillo,
        Celda.piso_aplanado_descarapelado_azul, Celda.piso_aplanado_descarapelado_rosa, Celda.piso_concreto_aparente_cimbra, Celda.piso_cantera_gris,
    )
    val SE_PINTAN = setOf(Celda.muro_blanco, Celda.piso_tabique_pintado_blanco, Celda.piso_aplanado_rugoso_blanco)

    fun azotea(roja: Boolean, semilla: Long): Celda = de(if (roja) AZOTEAS_ROJAS else AZOTEAS_GRISES, semilla, 42)
    fun lamina(semilla: Long): Celda = de(LAMINAS, semilla, 43)
    fun costadoDeBarda(semilla: Long): Celda = de(COSTADOS_BARDA, semilla, 44)
    /** La cortina de abajo de un edificio: grafiteada o recién pintada. */
    fun cortina(semilla: Long, modulo: Int): Celda = de(CORTINAS, semilla, 45 + modulo)
    private val CORTINAS = listOf(Celda.cortina_grafiti, Celda.obj_cortina_metalica_cerrada, Celda.obj_cortina_metalica_grafiti)
}
