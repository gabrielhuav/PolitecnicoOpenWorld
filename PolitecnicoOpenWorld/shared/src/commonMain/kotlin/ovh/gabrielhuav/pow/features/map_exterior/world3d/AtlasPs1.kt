package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.math.abs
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
    anuncio_sonidero, lona_menu, letrero_hielo, letrero_grua, letrero_tienda, bandera, pantalla, letrero_taxi,

    // Desde aquí, la segunda textura (fachadas.webp).
    local_tienda_abarrotes_cortina_medio_subir, local_miscelanea_azul_reja_ventanilla, local_tortilleria_fila_mesas, local_molino_nixtamal,
    local_panaderia_tradicional_charolas, local_pasteleria_rosa, local_carniceria_azulejo_blanco, local_polleria_amarilla,
    local_pescaderia_azul, local_fruteria_toldo_verde, local_jugueria_licuados, local_taqueria_pastor_trompo,
    local_taqueria_suadero, local_torta_jugos, local_fonda_comida_corrida_mesas, local_cocina_economica,
    local_mariscos_mural, local_pozoleria, local_birria, local_cafeteria_barrio,
    local_paleteria_neveria, local_dulceria, local_cantina_puertas_batientes, local_pulqueria_mural,
    local_farmacia_genericos, local_optica, local_veterinaria, local_estetica_unisex,
    local_barberia, local_papeleria_escolar, local_copias_e_impresiones_cerca_universidad, local_libreria_viejo,
    local_ciber_cafe, local_local_videojuegos, local_reparacion_celulares, local_ferreteria,
    local_tlapaleria, local_herreria, local_carpinteria, local_taller_mecanico,
    local_vulcanizadora_llantas, local_refaccionaria, local_estacionamiento_publico, local_lavanderia,
    local_sastreria, local_zapateria, local_ropa_paca, local_novias_quinceaneras,
    local_joyeria, local_floreria, local_artesanias, local_pinateria,
    local_jugueteria, local_bicicletas, local_gimnasio_barrio, local_purificadora_agua,
    casa_casa_planta_baja_amarillo_mango, casa_casa_planta_baja_azul_anil, casa_casa_planta_baja_rosa_mexicano, casa_casa_planta_baja_verde_menta,
    casa_casa_planta_baja_terracota_zaguan, casa_casa_planta_baja_blanco_guardapolvo, casa_casa_planta_baja_lila_ventana, casa_casa_planta_baja_naranja_cochera,
    casa_casa_planta_baja_verde_bandera, casa_casa_planta_baja_crema_cantera, casa_casa_planta_baja_tabique_aparente, casa_casa_planta_baja_block_gris,
    casa_casa_planta_baja_rojo_oxido, casa_casa_planta_baja_turquesa_nicho, casa_casa_planta_baja_gris_moderno, casa_casa_planta_baja_durazno_dos,
    casa_casa_planta_baja_azul_cielo, casa_casa_planta_baja_mostaza_reja, casa_casa_planta_baja_beige_herreria, casa_casa_planta_baja_cafe_cortina,
    casa_casa_planta_baja_blanco_percudido, casa_casa_planta_baja_verde_olivo, casa_casa_planta_baja_coral_azulejo, casa_casa_planta_baja_vino_puerta,
    alto_piso_alto_amarillo_mango_balcon, alto_piso_alto_azul_anil_dos, alto_piso_alto_rosa_mexicano_balcon, alto_piso_alto_verde_menta_ropa,
    alto_piso_alto_terracota_ventana_arco, alto_piso_alto_blanco_aire_acondicionado, alto_piso_alto_lila_persiana_cerrada, alto_piso_alto_naranja_antena_cables,
    alto_piso_alto_tabique_aparente_ventana, alto_piso_alto_block_gris_varillas, alto_piso_alto_crema_cornisa_cantera, alto_piso_alto_turquesa_celosia,
    alto_piso_alto_gris_moderno_ventanal, alto_piso_alto_durazno_terraza_barandal, alto_piso_alto_mostaza_toldo_lona, alto_piso_alto_beige_ventana_bano,
    alto_piso_alto_concreto_setenta_ventana, alto_piso_alto_mosaico_veneciano_azul, alto_piso_alto_mosaico_veneciano_verde, alto_piso_alto_ladrillo_rojo_barnizado,
    alto_piso_alto_edificio_vivienda_blanco, alto_piso_alto_edificio_vivienda_ocre, alto_piso_alto_oficina_vidrio_marcos, alto_piso_alto_oficina_vieja_persianas,
    muro_nave_industrial_lamina_porton, muro_bodega_tabique_ventanas_altas_rotas, muro_fabrica_antigua_letrero_borrado, muro_barda_block_bugambilia_pintada,
    muro_barda_anuncio_baile_sonidero_inventado, muro_barda_blanca_grafiti, muro_mural_ajolotes, muro_mural_luchadores_inventados,
    muro_mural_maiz_volcanes, muro_mural_catrina, muro_mural_estudiantes, muro_mural_metro_naranja,
    muro_escuela_primaria_publica, muro_clinica_barrio, muro_mercado_publico_arcos, muro_unidad_habitacional_planta_baja,
    muro_unidad_habitacional_piso_tipo, muro_entrada_vecindad, muro_edificio_aulas_escaleras, muro_biblioteca_vidrio_concreto,
    muro_parque_juegos_barda, muro_plaza_comercial_chica, muro_cine_viejo_barrio, muro_hotel_paso,
    piso_banqueta_concreto_lavado, piso_banqueta_rota_raices, piso_adoquin_hexagonal_gris, piso_adoquin_hexagonal_rojo,
    piso_adoquin_espiga_amarillo, piso_empedrado_rio, piso_piedra_laja, piso_loseta_podotactil_amarilla,
    piso_asfalto_bacheo, piso_asfalto_recien_puesto, piso_carretera_concreto, piso_grava,
    piso_tezontle_triturado, piso_tierra_hojas, piso_tierra_seca_agrietada, piso_pasto_seco,
    piso_pasto_alto, piso_pasto_flores, piso_cancha_concreto_verde, piso_cancha_futbol_sintetica,
    piso_impermeabilizante_rojo, piso_impermeabilizante_blanco, piso_azotea_concreto_grietas, piso_teja_barro,
    piso_lamina_galvanizada, piso_lamina_oxidada, piso_concreto_manchado_humedad, piso_concreto_aparente_cimbra,
    piso_aplanado_amarillo, piso_aplanado_descarapelado_azul, piso_aplanado_descarapelado_rosa, piso_aplanado_rugoso_blanco,
    piso_block_enjarre_medias, piso_tabique_rojo_limpio, piso_tabique_pintado_blanco, piso_piedra_braza,
    piso_cantera_gris, piso_cantera_rosa, obj_cortina_metalica_cerrada, obj_cortina_metalica_grafiti,
    obj_porton_cochera, obj_registro_electrico, obj_tinaco_negro, obj_tinaco_gris,
    obj_tambo_azul_agua, obj_tanque_estacionario, obj_cilindro_gas, obj_bocina_sonidera_grande,
    obj_puesto_dulces, obj_puesto_flores, obj_puesto_frutas, obj_puesto_fundas_celular,
    obj_puesto_jugos, obj_puesto_juguetes, obj_puesto_lucha_libre_mascaras, obj_puesto_periodicos_cerrado,
    obj_puesto_ropa, obj_puesto_tacos_lamina_blanca, obj_puesto_tacos_lamina_roja, obj_puesto_tortas,
    obj_carrito_camotes, obj_carrito_elotes, obj_carrito_helados, obj_carrito_hot_dogs,
    obj_bote_basura_gris, obj_bote_basura_naranja, obj_contenedor_verde, obj_contenedor_reciclaje,
    obj_bolsas_basura, obj_caseta_telefonica, obj_buzon, obj_parquimetro,
    obj_banca_herreria, obj_trafitambo, obj_barrera_obra, obj_monton_ladrillos,
    obj_maquina_refrescos, obj_refrigerador_refrescos_genericos, obj_llantas_apiladas, obj_cajas_refresco_apiladas,
    obj_garrafones_apilados, obj_huacales_vacios, obj_costales, obj_cajas_carton,
    planta_maceton_concreto, planta_maceta_barro_geranio, planta_arbusto_redondo, planta_arrayan_recortado,
    planta_bugambilia_blanca, planta_bugambilia_magenta, planta_bugambilia_naranja, planta_rosal,
    planta_hortensia, planta_lavanda, planta_agapando, planta_maguey_grande,
    planta_nopal_tunas, planta_organo, planta_pasto_alto_seco, planta_maleza_banqueta,
    planta_tronco_cortado, planta_aguacate, planta_ahuehuete, planta_alamo,
    planta_casuarina, planta_cedro, planta_cipres, planta_colorin_flor,
    planta_eucalipto_alto, planta_ficus_alto, planta_ficus_podado_redondo, planta_fresno_joven,
    planta_hule_grande, planta_jacaranda_flor, planta_jacaranda_sin_flor, planta_laurel_india,
    planta_liquidambar_otono, planta_naranjo, planta_nispero, planta_palma_yuca,
    planta_palmera_canaria, planta_palmera_washingtonia, planta_pino, planta_pirul_grande,
    planta_platano, planta_sauce_lloron, planta_tepozan, planta_trueno_podado,

    // Desde aquí, la cuarta textura (letreros.webp): la lista está en `tools/mundo3d/celdas_letreros.json` y le sobran celdas.
    senal_senal_alto, senal_senal_ceda_paso, senal_limite_velocidad_20, senal_limite_velocidad_40,
    senal_limite_velocidad_60, senal_vuelta_prohibida_izquierda, senal_vuelta_prohibida_derecha, senal_vuelta_u_prohibida,
    senal_no_entrar, senal_sentido_unico, senal_doble_sentido, senal_no_estacionar,
    senal_zona_grua, senal_estacionamiento_permitido, senal_altura_maxima_4_metros, senal_accesible_silla_ruedas,
    senal_cruce_peatones, senal_cruce_escolar, senal_tope_adelante, senal_semaforo_adelante,
    senal_glorieta, senal_curva, senal_obras_via, senal_ciclovia,
    senal_parada_autobus, senal_hospital, senal_gasolinera, senal_telefono_emergencia,
    senal_flecha_derecha, senal_flecha_recta, senal_ruta_evacuacion, senal_punto_reunion,
    letrero_tacos_al_pastor, letrero_tortas_gigantes, letrero_quesadillas, letrero_tlacoyos_gorditas,
    letrero_elotes_esquites, letrero_tamales_oaxaquenos, letrero_atole_champurrado, letrero_jugos_licuados,
    letrero_aguas_frescas, letrero_paletas_hielo, letrero_nieves_garrafa, letrero_churros_rellenos,
    letrero_pan_muerto, letrero_rosca_reyes, letrero_tortillas_calientitas, letrero_mariscos_frescos,
    letrero_comida_corrida_65, letrero_hoy_pozole, letrero_barbacoa_domingos, letrero_carnitas,
    letrero_se_vende, letrero_se_renta_cuarto, letrero_se_solicita_ayudante, letrero_abierto,
    letrero_cerrado, letrero_cuidado_perro, letrero_no_tirar_basura, letrero_no_estacionarse_se_ponchan_llantas,
    letrero_se_ponen_inyecciones, letrero_recargas_aqui, letrero_copias_50_centavos, letrero_impresiones_engargolados,
    letrero_tesis_urgentes, letrero_clases_matematicas, letrero_clases_guitarra, letrero_reparo_lavadoras,
    letrero_fletes_mudanzas, letrero_cerrajero_24_horas, letrero_plomero, letrero_albanil,
    letrero_compro_fierro_viejo, letrero_baile_sonidero_sabado, letrero_lucha_libre_domingo, letrero_torneo_futbol,
    letrero_feria_libro, letrero_toquin_explanada, letrero_asamblea_estudiantil, letrero_parada_autobus,
    letrero_pesero_ruta_23, letrero_taxi_sitio, letrero_estacionamiento, letrero_bicicletas,
    letrero_biblioteca, letrero_cafeteria, letrero_laboratorio, letrero_aulas,
    letrero_banos_hombres, letrero_banos_mujeres, letrero_salida, letrero_ruta_evacuacion,
    letrero_punto_reunion, letrero_extintor, letrero_caso_sismo, letrero_solo_personal_autorizado,
    letrero_silencio, letrero_no_fumar, letrero_no_correr, letrero_casilleros,
    letrero_canchas, letrero_gimnasio, letrero_enfermeria, letrero_servicios_escolares,
    letrero_liso,

    // Y la quinta (barrio.webp): su orden sale de celdas_barrio.json; las dieciséis últimas son calcas, de media celda.
    casa_n_liso, casa_n_medidor, casa_n_porton_cochera, casa_n_porton_herreria, casa_n_ventana_reja, casa_n_dos_ventanas,
    casa_n_puerta_servicio, casa_n_patio_reja, alto_n_dos_ventanas, alto_n_ventanal, alto_n_balcon, alto_n_ventana_chica,
    alto_n_liso, alto_obra_negra,
    med_n_manchas, med_n_losas, med_n_ventilas, med_n_tubos, med_tabique_castillos, med_block_castillos,
    med_block_enjarre, med_casa_demolida, med_anuncio_viejo, med_lona,
    bajo_entrada, bajo_ventana_reja, bajo_cochera, bajo_celosia, bajo_oficina, bajo_servicio,
    bajo_local_vacio,
    mural_hormigas_1, mural_hormigas_2, mural_industria_1, mural_industria_2, mural_mercado_1, mural_mercado_2,
    barda_blanca_vieja, barda_guardapolvo_rojo, barda_block_encalada, barda_firmas, barda_porton, barda_se_vende,
    banqueta_losas, banqueta_parchada, banqueta_cochera, guarnicion_gris,
    nave_lamina_ventanas, nave_block_lamina, nave_muro_ciego, nave_porton_corredizo,
    azotea_parchada, azotea_gris_charcos, azotea_pretiles, patio_cemento, patio_tierra,
    piel_postes, piel_tendedero,
    calca_ventana_cuarto, calca_medidores, calca_mufa, calca_aire, calca_carteles, calca_humedad,
    orilla_mugre, orilla_hierba, mancha_aceite, parche_asfalto,
    piel_sombrilla_roja_crema, piel_sombrilla_azul_crema, piel_kiosco_techo, piel_kiosco_cielo, piel_mesa_cubierta, piel_semaforo_espalda;

    /** Esquina de la celda en el atlas, 0..1, metida medio texel para que nunca sangre la vecina. */
    val u0: Float get() = if (textura == 4) Barrio3d.u(deBarrio) else (px + 0.5f) / AtlasPs1.ANCHO
    val v0: Float get() = if (textura == 4) Barrio3d.v(deBarrio) else (py + 0.5f) / AtlasPs1.ALTO
    val lado: Float get() = AtlasPs1.CELDA - 1f
    /** Lo que mide la celda en su textura, 0..1. */
    val ku: Float get() = if (textura == 4) Barrio3d.lado(deBarrio) else lado / AtlasPs1.ANCHO
    val kv: Float get() = if (textura == 4) Barrio3d.lado(deBarrio) else lado / AtlasPs1.ALTO
    /** En cuál de las cinco texturas vive: 0 atlas, 1 fachadas, 2 objetos, 3 letreros, 4 barrio. */
    val textura: Int get() = if (ordinal > letrero_liso.ordinal) 4 else ordinal / AtlasPs1.CELDAS
    private val deBarrio: Int get() = ordinal - letrero_liso.ordinal - 1
    /** Vive en la segunda textura: su malla va siempre en [Capa.FACHADA]. */
    val esFachada: Boolean get() = textura == 1
    private val px: Int get() = ((ordinal shr 4) % 4) * 4 * AtlasPs1.CELDA + (ordinal and 3) * AtlasPs1.CELDA
    private val py: Int get() = (((ordinal shr 4) shr 2) % 2) * 4 * AtlasPs1.CELDA + ((ordinal and 15) shr 2) * AtlasPs1.CELDA
}

/** Dónde va cada celda de barrio.webp (2048 x 2048): las enteras de 256 pixeles, 8 por fila, y luego las calcas de 128, cuatro por lugar. */
object Barrio3d {
    const val ENTERAS = 58
    private const val MARGEN = 4f
    private fun lugar(k: Int) = if (k < ENTERAS) k else ENTERAS + (k - ENTERAS) / 4
    private fun media(k: Int) = k >= ENTERAS
    private fun orilla(k: Int) = if (media(k)) MARGEN / 2f + 0.5f else MARGEN + 0.5f
    fun u(k: Int): Float = (lugar(k) % 8 * 256f + (if (media(k)) (k - ENTERAS) % 2 * 128f else 0f) + orilla(k)) / 2048f
    fun v(k: Int): Float = (lugar(k) / 8 * 256f + (if (media(k)) (k - ENTERAS) % 4 / 2 * 128f else 0f) + orilla(k)) / 2048f
    fun lado(k: Int): Float = ((if (media(k)) 128f else 256f) - orilla(k) * 2f) / 2048f
}

object AtlasPs1 {
    const val ANCHO = 2048
    const val ALTO = 1024
    const val CELDA = 128
    /** Celdas que caben en cada textura. */
    const val CELDAS = 128
    const val RUTA = "WORLD3D/atlas.webp"
    /** Fachadas de la ciudad. Va aparte para no tocar las coordenadas de los paquetes ya horneados. */
    const val RUTA_FACHADAS = "WORLD3D/fachadas.webp"
    /** Árboles, puestos, pisos y techos de la calle. También aparte, y con su propio paquete de modelos (objetos.p3d). */
    const val RUTA_OBJETOS = "WORLD3D/objetos.webp"
    /** Rótulos y señales. Mide la mitad que las demás y no trae transparencia: la lámina la recorta su modelo (letreros.p3d). */
    const val RUTA_LETREROS = "WORLD3D/letreros.webp"
    /** Casas que se pintan de cualquier color, medianeras, murales enteros, bardas, banquetas y calcas (tanda 04). Mide 2048 x 2048. */
    const val RUTA_BARRIO = "WORLD3D/barrio.webp"
    /** Cielo de respaldo, con sus nubes pintadas: se usa si faltan los de [Cielos3d]. */
    const val RUTA_CIELO = "WORLD3D/cielo.webp"
    const val RUTA_PERSONAJES = "WORLD3D/personajes.webp"
    /** Las 81 personas de GPT (gente.p3d). Mide 2048×2048 y no trae transparencia. */
    const val RUTA_GENTE = "WORLD3D/gente.webp"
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
    /** Muros sólidos con la segunda textura. */
    const val FACHADA = 7
    /** Lo sólido de la tercera textura: pisos, techos, muros y troncos. */
    const val OBJETO = 8
    /** Lo recortado de la tercera textura que se ve de lejos: copas de los árboles. */
    const val HOJAS = 9
    /**
     * Lo de la tercera textura que solo se dibuja de cerca: puestos, botes, macetas y marcas del piso. Va pegada a [HOJAS]
     * en los índices: de cerca las dos salen en una sola llamada.
     */
    const val OBJETO_CERCA = 10
    /** Rótulos y señales de la cuarta textura: sólidos y solo de cerca. */
    const val LETRERO = 11
    /** Lo sólido de la quinta textura: muros, bardas, pisos y azoteas. */
    const val BARRIO = 12
    /** Sus calcas recortadas y adornos, solo de cerca. */
    const val BARRIO_CERCA = 13
    const val TOTAL = 14

    /** Capa que le toca a lo que se pidió en [capa] con una celda de la textura [textura]: cada capa se dibuja con una sola. */
    fun con(capa: Int, textura: Int): Int = when (textura) {
        0 -> capa
        1 -> FACHADA
        3 -> LETRERO
        4 -> when (capa) { RECORTE, HOJAS, DETALLE, MARCAS, OBJETO_CERCA -> BARRIO_CERCA; else -> BARRIO }
        else -> when (capa) { RECORTE, HOJAS -> HOJAS; DETALLE, MARCAS, OBJETO_CERCA -> OBJETO_CERCA; else -> OBJETO }
    }
}

/** Significado de los 3 bits bajos de `w` en las mallas estáticas; los otros 12 llevan la normal (ver [Normal3d]). */
object Marca3d {
    const val NORMAL = 0
    /** Cristal que se enciende de noche (solo los texeles con alfa 191). */
    const val VENTANA = 1
    /** Brilla por sí mismo de noche (faroles, neón). */
    const val ENCENDIDO = 2
    /** Se mece con el viento. */
    const val VAIVEN = 3
    /** Las dos que puede volverse una [VENTANA] al armar la malla: la que nadie prendió y la de luz blanca (tele, tubo). */
    const val VENTANA_APAGADA = 4
    const val VENTANA_FRIA = 5
}

/**
 * Luz con la que vienen pintados los colores de los archivos y de [Malla3d]. Misma fórmula que `luzCara` de `tools/mundo3d/p3d.mjs`.
 * El juego la quita al cargar (el vértice se queda con el color parejo y su normal) y pone la del sol de esa hora.
 */
object LuzPs1 {
    private const val SX = -0.448_991f
    private const val SY = 0.778_251f
    private const val SZ = 0.439_013f
    fun cara(nx: Float, ny: Float, nz: Float): Float =
        0.56f + 0.44f * max(0f, nx * SX + ny * SY + nz * SZ) + 0.05f * max(0f, ny)
    val ARRIBA: Float = cara(0f, 1f, 0f)

    /** `luzMovil` de `kit_vehiculos.mjs`: coches, y mitad y mitad con [cara] en los objetos. */
    fun movil(nx: Float, ny: Float, nz: Float): Float =
        0.66f + 0.34f * max(0f, ny) - 0.2f * max(0f, -ny) + (1f - abs(ny)) * (0.09f * abs(nx) + 0.05f * max(0f, nz))

    /** `luzObjeto` de `kit_objetos.mjs` y `kit_arte.mjs`. */
    fun objeto(nx: Float, ny: Float, nz: Float): Float = 0.5f * cara(nx, ny, nz) + 0.5f * movil(nx, ny, nz)

    /** Las láminas de `kit_letreros.mjs` van todas con la misma. */
    const val LETRERO = 0.96f

    /** `luz` de `personajes.mjs`. */
    fun persona(nx: Float, ny: Float, nz: Float): Float =
        0.82f + 0.20f * max(0f, ny) - 0.24f * max(0f, -ny) + 0.10f * max(0f, nz) + 0.08f * max(0f, -nz) - 0.05f * nx
}
