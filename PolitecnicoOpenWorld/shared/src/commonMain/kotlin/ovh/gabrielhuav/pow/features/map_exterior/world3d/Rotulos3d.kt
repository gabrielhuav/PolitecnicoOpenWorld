package ovh.gabrielhuav.pow.features.map_exterior.world3d

/**
 * Qué rótulo le toca a cada fachada, según `tools/mundo3d/salida/lotes/T05/colocacion.json` (lo arma `lote_letreros.py`). Igual que en
 * [ArteCiudad], se escoge con la semilla del lote y sin gastar números de los [Azar] del plano: las casas no se mueven.
 * Los de temporada (pan de muerto, rosca de reyes) no salen: la ciudad es la misma para todos y todo el año.
 */
object Rotulos3d {
    /** Lugar libre de una fachada: centro en fracción de la celda (v hacia abajo), lado en metros y lo que puede decir. */
    class Placa(val u: Float, val v: Float, val lado: Float, val dicen: List<Celda>)

    private val DE_CASA = listOf(
        Celda.letrero_se_vende, Celda.letrero_se_renta_cuarto, Celda.letrero_clases_guitarra, Celda.letrero_clases_matematicas,
        Celda.letrero_reparo_lavadoras, Celda.letrero_plomero, Celda.letrero_cuidado_perro,
    )
    private val COCHERA = listOf(Celda.letrero_no_estacionarse_se_ponchan_llantas)
    private val CERRADO = Placa(0.5f, 0.42f, 0.6f, listOf(Celda.letrero_cerrado))

    private val PLACAS: Map<Celda, Placa> = mapOf(
        Celda.casa_casa_planta_baja_amarillo_mango to Placa(0.29f, 0.14f, 0.5f, DE_CASA),
        Celda.casa_casa_planta_baja_azul_anil to Placa(0.5f, 0.14f, 0.6f, COCHERA),
        Celda.casa_casa_planta_baja_rosa_mexicano to Placa(0.3f, 0.125f, 0.5f, DE_CASA),
        Celda.casa_casa_planta_baja_terracota_zaguan to Placa(0.3f, 0.145f, 0.5f, DE_CASA),
        Celda.casa_casa_planta_baja_blanco_guardapolvo to Placa(0.66f, 0.12f, 0.5f, DE_CASA),
        Celda.casa_casa_planta_baja_naranja_cochera to Placa(0.62f, 0.165f, 0.5f, COCHERA),
        Celda.casa_casa_planta_baja_verde_bandera to Placa(0.27f, 0.135f, 0.5f, DE_CASA),
        Celda.casa_casa_planta_baja_crema_cantera to Placa(0.77f, 0.115f, 0.45f, DE_CASA),
        Celda.casa_casa_planta_baja_tabique_aparente to Placa(0.5f, 0.185f, 0.42f, DE_CASA + Celda.letrero_albanil),
        Celda.casa_casa_planta_baja_block_gris to Placa(0.18f, 0.165f, 0.5f, listOf(Celda.letrero_albanil, Celda.letrero_se_vende)),
        Celda.casa_casa_planta_baja_rojo_oxido to Placa(0.3f, 0.125f, 0.45f, DE_CASA),
        Celda.casa_casa_planta_baja_turquesa_nicho to Placa(0.76f, 0.125f, 0.5f, DE_CASA),
        Celda.casa_casa_planta_baja_gris_moderno to Placa(0.17f, 0.17f, 0.6f, COCHERA),
        Celda.casa_casa_planta_baja_durazno_dos to Placa(0.66f, 0.155f, 0.6f, DE_CASA),
        Celda.casa_casa_planta_baja_azul_cielo to Placa(0.35f, 0.12f, 0.5f, DE_CASA),
        Celda.casa_casa_planta_baja_mostaza_reja to Placa(0.7f, 0.11f, 0.45f, listOf(Celda.letrero_cuidado_perro)),
        Celda.casa_casa_planta_baja_beige_herreria to Placa(0.33f, 0.13f, 0.5f, DE_CASA),
        Celda.casa_casa_planta_baja_cafe_cortina to Placa(0.18f, 0.15f, 0.6f, DE_CASA + COCHERA),
        Celda.casa_casa_planta_baja_blanco_percudido to Placa(0.3f, 0.13f, 0.5f, DE_CASA),
        Celda.casa_casa_planta_baja_verde_olivo to Placa(0.73f, 0.745f, 0.42f, DE_CASA),
        Celda.casa_casa_planta_baja_coral_azulejo to Placa(0.28f, 0.125f, 0.5f, DE_CASA),
        Celda.casa_casa_planta_baja_vino_puerta to Placa(0.76f, 0.135f, 0.5f, DE_CASA),
        Celda.muro_nave_industrial_lamina_porton to Placa(0.5f, 0.14f, 0.6f, listOf(Celda.letrero_solo_personal_autorizado, Celda.letrero_no_estacionarse_se_ponchan_llantas)),
        Celda.muro_bodega_tabique_ventanas_altas_rotas to Placa(0.5f, 0.68f, 1.2f, listOf(Celda.letrero_compro_fierro_viejo, Celda.letrero_fletes_mudanzas, Celda.letrero_no_tirar_basura)),
        Celda.muro_fabrica_antigua_letrero_borrado to Placa(0.5f, 0.56f, 0.9f, listOf(Celda.letrero_fletes_mudanzas, Celda.letrero_compro_fierro_viejo)),
        Celda.muro_clinica_barrio to Placa(0.7f, 0.83f, 0.6f, listOf(Celda.letrero_enfermeria, Celda.letrero_se_ponen_inyecciones)),
        Celda.obj_cortina_metalica_cerrada to CERRADO, Celda.persiana to CERRADO,
    )
    /** Estas fachadas siempre llevan su placa; las casas, una de cada tres. */
    private val FIJAS = setOf(Celda.muro_clinica_barrio, Celda.muro_nave_industrial_lamina_porton)

    /** Bardas sin dibujo propio, donde cabe una manta. */
    private val LISAS = setOf(Celda.tabique, Celda.block, Celda.piso_piedra_braza, Celda.piso_block_enjarre_medias, Celda.piso_tabique_pintado_blanco)
    private val DE_BARDA = Placa(0.5f, 0.45f, 1.1f, listOf(
        Celda.letrero_no_tirar_basura, Celda.letrero_compro_fierro_viejo, Celda.letrero_fletes_mudanzas, Celda.letrero_albanil,
        Celda.letrero_se_vende, Celda.letrero_baile_sonidero_sabado, Celda.letrero_lucha_libre_domingo,
    ))
    private val DE_BARDA_ESCOLAR = Placa(0.5f, 0.45f, 1.1f, listOf(
        Celda.letrero_toquin_explanada, Celda.letrero_asamblea_estudiantil, Celda.letrero_feria_libro, Celda.letrero_torneo_futbol,
        Celda.letrero_baile_sonidero_sabado, Celda.letrero_lucha_libre_domingo,
    ))

    /** Lo que vende o hace cada local. El que no está aquí no tiene rótulo propio y dice «Abierto». */
    private val NEGOCIOS: Map<Celda, List<Celda>> = buildMap {
        fun di(l: Celda, vararg locales: Celda) { for (c in locales) put(c, getOrElse(c) { emptyList() } + l) }
        di(Celda.letrero_tacos_al_pastor, Celda.taqueria, Celda.local_taqueria_pastor_trompo)
        di(Celda.letrero_tortas_gigantes, Celda.local_torta_jugos)
        di(Celda.letrero_quesadillas, Celda.fonda, Celda.local_cocina_economica)
        di(Celda.letrero_tlacoyos_gorditas, Celda.local_molino_nixtamal)
        di(Celda.letrero_jugos_licuados, Celda.local_jugueria_licuados)
        di(Celda.letrero_aguas_frescas, Celda.local_fruteria_toldo_verde, Celda.fonda)
        di(Celda.letrero_paletas_hielo, Celda.local_paleteria_neveria, Celda.conveniencia)
        di(Celda.letrero_nieves_garrafa, Celda.local_paleteria_neveria)
        di(Celda.letrero_churros_rellenos, Celda.local_cafeteria_barrio)
        di(Celda.letrero_tortillas_calientitas, Celda.tortilleria, Celda.local_tortilleria_fila_mesas)
        di(Celda.letrero_mariscos_frescos, Celda.local_mariscos_mural, Celda.local_pescaderia_azul)
        di(Celda.letrero_comida_corrida_65, Celda.fonda, Celda.local_fonda_comida_corrida_mesas)
        di(Celda.letrero_hoy_pozole, Celda.local_pozoleria)
        di(Celda.letrero_barbacoa_domingos, Celda.local_birria)
        di(Celda.letrero_carnitas, Celda.local_carniceria_azulejo_blanco, Celda.local_taqueria_suadero)
        di(Celda.letrero_se_solicita_ayudante, Celda.local_taller_mecanico, Celda.local_carpinteria, Celda.local_herreria, Celda.local_refaccionaria,
            Celda.vulcanizadora, Celda.local_vulcanizadora_llantas)
        di(Celda.letrero_se_ponen_inyecciones, Celda.farmacia, Celda.local_farmacia_genericos)
        di(Celda.letrero_recargas_aqui, Celda.abarrotes, Celda.conveniencia, Celda.local_tienda_abarrotes_cortina_medio_subir,
            Celda.local_miscelanea_azul_reja_ventanilla, Celda.local_reparacion_celulares)
        di(Celda.letrero_copias_50_centavos, Celda.papeleria, Celda.local_copias_e_impresiones_cerca_universidad, Celda.local_ciber_cafe)
        di(Celda.letrero_impresiones_engargolados, Celda.papeleria, Celda.local_papeleria_escolar)
        di(Celda.letrero_tesis_urgentes, Celda.local_copias_e_impresiones_cerca_universidad)
        di(Celda.letrero_feria_libro, Celda.local_libreria_viejo)
        di(Celda.letrero_reparo_lavadoras, Celda.local_lavanderia)
        di(Celda.letrero_cerrajero_24_horas, Celda.local_ferreteria)
        di(Celda.letrero_plomero, Celda.local_tlapaleria)
        di(Celda.letrero_albanil, Celda.local_tlapaleria)
        di(Celda.letrero_estacionamiento, Celda.local_estacionamiento_publico)
        di(Celda.letrero_bicicletas, Celda.local_bicicletas)
        di(Celda.letrero_gimnasio, Celda.local_gimnasio_barrio)
    }
    private val ABIERTO = listOf(Celda.letrero_abierto)

    /** Rótulo que sale del muro de un local. */
    fun deNegocio(local: Celda, semilla: Long, i: Int): Celda = ArteCiudad.de(NEGOCIOS[local] ?: ABIERTO, semilla, 60 + i)

    /** Lugar de la placa de una fachada, o nada si no le toca. */
    fun placa(fachada: Celda, semilla: Long, i: Int): Placa? {
        val p = PLACAS[fachada] ?: return null
        return if (fachada in FIJAS || ArteCiudad.cual(semilla, 80 + i, 3) == 0) p else null
    }
    fun placaDeBarda(frente: Celda, semilla: Long, cercaDeEscuela: Boolean): Placa? =
        if (frente !in LISAS || ArteCiudad.cual(semilla, 90, 5) > 2) null else if (cercaDeEscuela) DE_BARDA_ESCOLAR else DE_BARDA

    // Señales en poste: qué lámina de letreros.p3d lleva cada señal del plano. Solo las que no pueden mentir: el sentido único espera a
    // que el mapa traiga el sentido de las calles, y la gasolinera a que haya una.
    private val NO_SE_PUEDE = listOf("poste_s_no_estacionar", "poste_s_no_estacionar", "poste_s_limite_velocidad_40", "poste_s_cruce_peatones")
    private val SE_PUEDE = listOf("poste_s_estacionamiento_permitido", "poste_s_limite_velocidad_40", "poste_s_cruce_peatones")
    private val DE_AVENIDA = listOf("poste_s_no_estacionar", "poste_s_zona_grua", "poste_s_limite_velocidad_60", "poste_s_ciclovia")

    fun deCruce(x: Float, z: Float): String =
        if (ArteCiudad.cual((x * 2f).toLong() * 73_856_093L xor (z * 2f).toLong(), 110, 4) == 0) "poste_s_ceda_paso" else "poste_s_alto"

    /** Lámina para [modelo] a [s] metros del inicio de [c], o nada si no es una señal. En una calle nunca se prohíbe y se permite estacionarse a la vez. */
    fun deCalle(modelo: String, c: Calle3d, s: Float): String? = when (modelo) {
        "senal_flecha" -> "poste_s_flecha_recta"
        "senal_no_estacionar" -> {
            val l = if (c.tipo == TipoCalle.AVENIDA) DE_AVENIDA else if (ArteCiudad.cual(c.id, 111, 3) == 0) SE_PUEDE else NO_SE_PUEDE
            l[ArteCiudad.cual(c.id * 31 + (s * 8f).toLong(), 112, l.size)]
        }
        else -> null
    }

    fun dice(p: Placa, semilla: Long, i: Int): Celda = ArteCiudad.de(p.dicen, semilla, 100 + i)
}
