package ovh.gabrielhuav.pow.features.map_exterior.world3d

import ovh.gabrielhuav.pow.domain.models.campaign.side.SideMissions
import ovh.gabrielhuav.pow.domain.models.map.Npc
import ovh.gabrielhuav.pow.domain.models.map.NpcTrait
import ovh.gabrielhuav.pow.domain.models.survival.DayRules

// QUIÉN ANDA EN CADA LUGAR del mundo 3D (reparto por lugar y hora: decisión del dueño, 31 dic). Aquí solo hay listas y cuentas, sin
// dibujo ni estado: para cambiar quién sale en una avenida basta con cambiar su número. Los nombres son los modelos de
// `gente.p3d` (los largos) y de `personajes.p3d` (los cortos, de siempre). `GenteRealTest` revisa que no falte ni sobre ninguno.

enum class LugarGente { CAMPUS, AVENIDA, CALLE, PLAZA }

enum class Momento { DIA, NOCHE, FIN_DIA, FIN_NOCHE }

/** Modelos con su peso: uno de peso 4 sale el doble que uno de 2. Los números de una lista no tienen que sumar 100. */
class Reparto(vararg val pesos: Pair<String, Int>) {
    private val total = pesos.sumOf { it.second }

    /** La misma lista sin niños; ver [ReglasGente.quienes]. */
    val adultos: Reparto by lazy { if (pesos.none { it.first in ReglasGente.NINOS }) this else Reparto(*pesos.filter { it.first !in ReglasGente.NINOS }.toTypedArray()) }

    /** Parte (0..1) de la lista que le toca a los modelos de [quienes]. */
    fun parte(quienes: Set<String>): Float = pesos.sumOf { if (it.first in quienes) it.second else 0 } / total.toFloat()

    /**
     * Siempre el mismo modelo para la misma [semilla]. Quienes están juntos comparten semilla y llevan [turno] seguido: la razón
     * áurea los reparte por toda la lista y así no se repiten.
     */
    fun elegir(semilla: Int, turno: Int = 0): String {
        val f = (ReglasGente.mezclar(semilla) ushr 8) / 16777216.0 + turno * 0.6180339887498949
        var k = ((f - f.toLong()) * total).toInt()
        for (p in pesos) { k -= p.second; if (k < 0) return p.first }
        return pesos[0].first
    }
}

object ReglasGente {
    /**
     * ¿Salen niños entre la gente de la calle? Apagado hasta que el dueño lo decida: a esa gente el jugador le puede pegar, disparar y
     * echar el coche encima. Las listas ya los traen con su peso; para encenderlos basta con cambiar esto.
     */
    const val CON_NINOS = false

    val NINOS = setOf("nina_uniforme_escolar", "nina_vestido_amarillo", "nino_playera_rayas", "nino_uniforme_escolar")
    /** Ropa que llama la atención: pocos en la calle, más en una plaza en fin de semana. */
    val LLAMATIVOS = setOf(
        "luchador", "luchador_mascara_plateada_inventada", "luchadora_mascara_morada_inventada", "danzante_penacho_plumas", "punk_cresta_chamarra",
        "bombero_traje_amarillo", "mariachi_traje_charro_negro", "cumbiera_vestido_baile", "sonidero_camisa_brillante", "organillero_uniforme_caqui",
    )

    // ── Campus de la UAM y la ESCOM: alumnos y profesores ───────────────────
    private val ALUMNADO = arrayOf(
        "estudiante_hombre_bata_lentes" to 3, "estudiante_hombre_cabello_largo_audifonos" to 4, "estudiante_hombre_chamarra_mezclilla" to 4,
        "estudiante_hombre_gorra_patineta_espalda" to 3, "estudiante_hombre_playera_banda_inventada" to 4, "estudiante_hombre_ropa_deportiva" to 3,
        "estudiante_mujer_bata_laboratorio" to 3, "estudiante_mujer_cabello_corto_tenido" to 4, "estudiante_mujer_falda_botas" to 4,
        "estudiante_mujer_hiyab_mochila" to 3, "estudiante_mujer_overol_tenis" to 4, "estudiante_mujer_sudadera_guinda_mochila" to 4,
        "estudiante" to 3, "alumno_rojo" to 3, "alumna_verde" to 3, "trenzas" to 3, "lentes" to 3, "darketa" to 2, "atleta" to 2,
    )
    private val CAMPUS_DIA = Reparto(
        *ALUMNADO, "bata" to 2, "profesor" to 2, "profesora" to 2, "profesor_joven_camisa_arremangada" to 3, "profesor_sueter_rombos" to 3,
        "profesora_saco_lentes" to 3, "profesora_mayor_cabello_cano_chal" to 2, "guardia_seguridad_uniforme_gris" to 1,
        "barrendera_uniforme_naranja_gorra" to 1, "basquetbolista_uniforme_guinda_inventado" to 1, "futbolista_uniforme_verde_inventado" to 1,
    )
    private val CAMPUS_NOCHE = Reparto(
        *ALUMNADO, "profesor" to 2, "profesor_joven_camisa_arremangada" to 2, "profesora_saco_lentes" to 2, "profesor_sueter_rombos" to 1,
        "guardia_seguridad_uniforme_gris" to 5, "barrendero_uniforme_naranja" to 2,
    )
    private val CAMPUS_FIN = Reparto(
        *ALUMNADO, "profesor_joven_camisa_arremangada" to 2, "profesora" to 1, "guardia_seguridad_uniforme_gris" to 3,
        "basquetbolista_uniforme_guinda_inventado" to 5, "futbolista_uniforme_verde_inventado" to 5, "corredora_ropa_deportiva" to 5, "ciclista_casco_licra" to 3,
    )

    // ── Avenidas: oficina, repartos, limpieza, policía, niños y mayores ─────
    private val AVENIDA_DIA = Reparto(
        "oficinista_hombre_traje_gris" to 5, "oficinista_mujer_traje_sastre" to 5, "ejecutiva_abrigo" to 4, "secretaria_blusa_falda" to 4,
        "repartidor_casco_moto_mochila_cuadrada" to 4, "repartidora_chamarra_reflejante" to 4, "barrendero_uniforme_naranja" to 3,
        "barrendera_uniforme_naranja_gorra" to 3, "recolector_basura_guantes_chaleco" to 2, "policia_transito_chaleco_reflejante" to 3,
        "guardia_seguridad_uniforme_gris" to 2, "chofer_microbus_playera_toalla_al" to 2, "taxista_camisa_chaleco_tejido" to 3,
        "motociclista_chamarra_cuero" to 2, "electricista_casco_cinturon_herramientas" to 2, "abuela_mandil_cuadros" to 2, "abuelo_sombrero_baston" to 3,
        "profesora_mayor_cabello_cano_chal" to 2, "abuelo" to 2, "nina_uniforme_escolar" to 2, "nino_uniforme_escolar" to 2, "nina_vestido_amarillo" to 1,
        "nino_playera_rayas" to 1, "senora" to 3, "senora_bolsa_mandado" to 3, "mama_vestido_floreado" to 3, "papa_camisa_futbol_inventada" to 2,
        "senor_chamarra_piel" to 3, "obrero" to 3, "vendedor" to 2, "estudiante" to 2, "lentes" to 2, "profesora" to 2, "profesor" to 1,
        "turista_camara_sombrero" to 2, "doctor_bata_blanca" to 1, "enfermera_filipina" to 2, "paramedica_uniforme_rojo" to 1, "ciclista_casco_licra" to 1,
        "monja_habito" to 1, "sacerdote_sotana" to 1, "musico_callejero_guitarra_espalda" to 1, "persona_situacion_calle_cobija_barba" to 1,
        "bombero_traje_amarillo" to 1,
    )
    private val AVENIDA_NOCHE = Reparto(
        "repartidor_casco_moto_mochila_cuadrada" to 5, "repartidora_chamarra_reflejante" to 5, "taxista_camisa_chaleco_tejido" to 4,
        "chofer_microbus_playera_toalla_al" to 3, "motociclista_chamarra_cuero" to 4, "guardia_seguridad_uniforme_gris" to 4,
        "policia_transito_chaleco_reflejante" to 3, "recolector_basura_guantes_chaleco" to 3, "oficinista_hombre_traje_gris" to 3,
        "oficinista_mujer_traje_sastre" to 2, "secretaria_blusa_falda" to 2, "ejecutiva_abrigo" to 3, "senor_chamarra_piel" to 4, "obrero" to 3,
        "vendedor" to 3, "joven_barrio_pantalon_ancho_paliacate" to 3, "metalero_playera_negra" to 3, "darketa" to 3, "estudiante" to 3, "alumno_rojo" to 2,
        "lentes" to 2, "papa_camisa_futbol_inventada" to 2, "enfermera_filipina" to 2, "paramedica_uniforme_rojo" to 2, "doctor_bata_blanca" to 1,
        "musico_callejero_guitarra_espalda" to 2, "persona_situacion_calle_cobija_barba" to 2, "ladron_sudadera_capucha" to 2,
        "punk_cresta_chamarra" to 1, "mariachi_traje_charro_negro" to 1, "bombero_traje_amarillo" to 1,
    )
    private val AVENIDA_FIN = Reparto(
        "mama_vestido_floreado" to 4, "papa_camisa_futbol_inventada" to 4, "nina_vestido_amarillo" to 3, "nino_playera_rayas" to 3, "abuela_mandil_cuadros" to 2,
        "abuelo_sombrero_baston" to 3, "abuelo" to 2, "senora" to 3, "senora_bolsa_mandado" to 3, "ama_casa_pants" to 3, "turista_camara_sombrero" to 4,
        "senor_chamarra_piel" to 3, "ciclista_casco_licra" to 3, "corredora_ropa_deportiva" to 3, "atleta" to 2, "repartidor_casco_moto_mochila_cuadrada" to 3,
        "repartidora_chamarra_reflejante" to 3, "taxista_camisa_chaleco_tejido" to 2, "chofer_microbus_playera_toalla_al" to 2,
        "policia_transito_chaleco_reflejante" to 2, "barrendero_uniforme_naranja" to 2, "barrendera_uniforme_naranja_gorra" to 2, "trenzas" to 2,
        "estudiante" to 2, "alumna_verde" to 2, "darketa" to 1, "metalero_playera_negra" to 2, "joven_barrio_pantalon_ancho_paliacate" to 2, "obrero" to 2,
        "vendedor" to 2, "artista_boina_pintura_ropa" to 1, "musico_callejero_guitarra_espalda" to 2, "monja_habito" to 1, "sacerdote_sotana" to 1,
        "persona_situacion_calle_cobija_barba" to 1, "motociclista_chamarra_cuero" to 2, "mariachi_traje_charro_negro" to 1, "organillero_uniforme_caqui" to 1,
    )

    // ── Calles de barrio: vecinos y oficios ─────────────────────────────────
    private val CALLE_DIA = Reparto(
        "ama_casa_pants" to 4, "senora" to 4, "senora_bolsa_mandado" to 4, "mama_vestido_floreado" to 3, "papa_camisa_futbol_inventada" to 3,
        "abuela_mandil_cuadros" to 3, "abuelo_sombrero_baston" to 3, "abuelo" to 3, "nina_uniforme_escolar" to 2, "nino_uniforme_escolar" to 2,
        "nina_vestido_amarillo" to 1, "nino_playera_rayas" to 1, "albanil_casco_camisa_vieja" to 3, "plomero_gorra_caja_herramientas" to 3,
        "electricista_casco_cinturon_herramientas" to 2, "mecanico_overol_azul_grasa" to 3, "obrero" to 3, "recolector_basura_guantes_chaleco" to 2,
        "barrendera_uniforme_naranja_gorra" to 2, "barrendero_uniforme_naranja" to 1, "repartidor_casco_moto_mochila_cuadrada" to 2,
        "repartidora_chamarra_reflejante" to 2, "taxista_camisa_chaleco_tejido" to 2, "senor_chamarra_piel" to 3, "vendedor" to 2,
        "joven_barrio_pantalon_ancho_paliacate" to 2, "metalero_playera_negra" to 2, "trenzas" to 2, "estudiante" to 2, "lentes" to 2, "alumno_rojo" to 2,
        "darketa" to 1, "profesora" to 1, "profesor" to 1, "secretaria_blusa_falda" to 1, "oficinista_hombre_traje_gris" to 1, "enfermera_filipina" to 1,
        "artista_boina_pintura_ropa" to 1, "corredora_ropa_deportiva" to 1, "monja_habito" to 1, "sacerdote_sotana" to 1,
        "persona_situacion_calle_cobija_barba" to 1, "punk_cresta_chamarra" to 1, "luchador" to 1,
    )
    private val CALLE_NOCHE = Reparto(
        "senor_chamarra_piel" to 4, "obrero" to 4, "joven_barrio_pantalon_ancho_paliacate" to 4, "metalero_playera_negra" to 3, "darketa" to 3,
        "motociclista_chamarra_cuero" to 3, "repartidor_casco_moto_mochila_cuadrada" to 4, "repartidora_chamarra_reflejante" to 3,
        "taxista_camisa_chaleco_tejido" to 3, "mecanico_overol_azul_grasa" to 2, "ama_casa_pants" to 2, "senora" to 2, "papa_camisa_futbol_inventada" to 3,
        "mama_vestido_floreado" to 2, "abuelo" to 2, "vendedor" to 3, "estudiante" to 3, "alumno_rojo" to 2, "trenzas" to 2, "lentes" to 2, "atleta" to 2,
        "secretaria_blusa_falda" to 2, "enfermera_filipina" to 1, "guardia_seguridad_uniforme_gris" to 2, "recolector_basura_guantes_chaleco" to 2,
        "persona_situacion_calle_cobija_barba" to 2, "ladron_sudadera_capucha" to 2, "musico_callejero_guitarra_espalda" to 1,
        "punk_cresta_chamarra" to 1, "luchador" to 1, "mariachi_traje_charro_negro" to 1,
    )
    private val CALLE_FIN = Reparto(
        "ama_casa_pants" to 4, "senora" to 3, "senora_bolsa_mandado" to 4, "mama_vestido_floreado" to 4, "papa_camisa_futbol_inventada" to 4,
        "abuela_mandil_cuadros" to 3, "abuelo_sombrero_baston" to 3, "abuelo" to 3, "nina_vestido_amarillo" to 3, "nino_playera_rayas" to 3,
        "joven_barrio_pantalon_ancho_paliacate" to 3, "metalero_playera_negra" to 2, "futbolista_uniforme_verde_inventado" to 2,
        "basquetbolista_uniforme_guinda_inventado" to 2, "corredora_ropa_deportiva" to 2, "ciclista_casco_licra" to 2, "atleta" to 2, "obrero" to 2,
        "mecanico_overol_azul_grasa" to 2, "plomero_gorra_caja_herramientas" to 1, "senor_chamarra_piel" to 3, "vendedor" to 2, "trenzas" to 2,
        "estudiante" to 2, "alumna_verde" to 2, "lentes" to 2, "darketa" to 1, "repartidor_casco_moto_mochila_cuadrada" to 2, "repartidora_chamarra_reflejante" to 2,
        "artista_boina_pintura_ropa" to 1, "monja_habito" to 1, "sacerdote_sotana" to 2, "musico_callejero_guitarra_espalda" to 1,
        "mariachi_traje_charro_negro" to 1, "luchador_mascara_plateada_inventada" to 1, "sonidero_camisa_brillante" to 1,
    )

    // ── Plazas y parques: paseo y, sobre todo en fin de semana, los artistas ─
    private val PASEO = arrayOf(
        "senora" to 3, "abuelo" to 3, "abuelo_sombrero_baston" to 3, "profesora_mayor_cabello_cano_chal" to 2, "senora_bolsa_mandado" to 2,
        "mama_vestido_floreado" to 4, "papa_camisa_futbol_inventada" to 3, "ama_casa_pants" to 2, "turista_camara_sombrero" to 3,
        "artista_boina_pintura_ropa" to 2, "musico_callejero_guitarra_espalda" to 3, "senor_chamarra_piel" to 3, "trenzas" to 2, "lentes" to 2,
        "estudiante" to 2, "alumna_verde" to 2, "darketa" to 2, "metalero_playera_negra" to 2, "joven_barrio_pantalon_ancho_paliacate" to 2,
        "obrero" to 2, "vendedor" to 2,
    )
    private val PLAZA_DIA = Reparto(
        *PASEO, "abuela_mandil_cuadros" to 3, "nina_uniforme_escolar" to 2, "nino_uniforme_escolar" to 2, "nina_vestido_amarillo" to 2,
        "nino_playera_rayas" to 2, "corredora_ropa_deportiva" to 2, "barrendera_uniforme_naranja_gorra" to 2, "profesora" to 2, "monja_habito" to 1,
        "sacerdote_sotana" to 1, "persona_situacion_calle_cobija_barba" to 1, "organillero_uniforme_caqui" to 2, "danzante_penacho_plumas" to 1,
        "mariachi_traje_charro_negro" to 1, "punk_cresta_chamarra" to 1,
    )
    private val PLAZA_NOCHE = Reparto(
        *PASEO, "secretaria_blusa_falda" to 2, "oficinista_hombre_traje_gris" to 2, "guardia_seguridad_uniforme_gris" to 2, "alumno_rojo" to 2,
        "motociclista_chamarra_cuero" to 2, "persona_situacion_calle_cobija_barba" to 2, "ladron_sudadera_capucha" to 1,
        "mariachi_traje_charro_negro" to 2, "sonidero_camisa_brillante" to 1, "cumbiera_vestido_baile" to 1, "punk_cresta_chamarra" to 1,
    )
    private val FIESTA = arrayOf(
        "mariachi_traje_charro_negro" to 4, "danzante_penacho_plumas" to 3, "organillero_uniforme_caqui" to 3, "sonidero_camisa_brillante" to 3,
        "cumbiera_vestido_baile" to 2, "luchador" to 1, "luchador_mascara_plateada_inventada" to 1, "luchadora_mascara_morada_inventada" to 1,
        "punk_cresta_chamarra" to 1,
    )
    private val PLAZA_FIN_DIA = Reparto(
        *PASEO, *FIESTA, "abuela_mandil_cuadros" to 3, "nina_vestido_amarillo" to 4, "nino_playera_rayas" to 4, "ciclista_casco_licra" to 1,
        "corredora_ropa_deportiva" to 1, "monja_habito" to 1, "sacerdote_sotana" to 1,
    )
    private val PLAZA_FIN_NOCHE = Reparto(*PASEO, *FIESTA, "secretaria_blusa_falda" to 2, "alumno_rojo" to 2, "motociclista_chamarra_cuero" to 2, "atleta" to 1)

    private val POR_LUGAR: Map<LugarGente, List<Reparto>> = mapOf(
        // En el orden de [Momento].
        LugarGente.CAMPUS to listOf(CAMPUS_DIA, CAMPUS_NOCHE, CAMPUS_FIN, CAMPUS_NOCHE),
        LugarGente.AVENIDA to listOf(AVENIDA_DIA, AVENIDA_NOCHE, AVENIDA_FIN, AVENIDA_NOCHE),
        LugarGente.CALLE to listOf(CALLE_DIA, CALLE_NOCHE, CALLE_FIN, CALLE_NOCHE),
        LugarGente.PLAZA to listOf(PLAZA_DIA, PLAZA_NOCHE, PLAZA_FIN_DIA, PLAZA_FIN_NOCHE),
    )

    // ── Quien atiende cada puesto ───────────────────────────────────────────
    private val TAQUERIA = Reparto("taquero_mandil_gorro" to 2, "taquera_mandil_rojo" to 2, "taquero" to 1)
    private val ELOTERO = Reparto("vendedor_elotes_sombrero_palma" to 1)
    private val HELADERO = Reparto("vendedor" to 2, "panadero_ropa_blanca" to 1)
    private val MARCHANTE = Reparto("senora" to 2, "vendedor" to 2, "ama_casa_pants" to 1, "abuela_mandil_cuadros" to 1, "joven_barrio_pantalon_ancho_paliacate" to 1)
    private val TIANGUIS = Reparto("carnicero_mandil_manchado_harina" to 2, "panadero_ropa_blanca" to 1, "senora" to 1, "vendedor" to 1, "abuela_mandil_cuadros" to 1, "abuelo" to 1)
    /** El vendedor que camina o espera dentro de un campus: no tiene puesto que diga qué vende. */
    private val VENDEDOR_CAMPUS = Reparto("tamalera_rebozo_delantal" to 1, "taquera_mandil_rojo" to 1, "panadero_ropa_blanca" to 1, "vendedor" to 1)
    val VENDEDORES: Map<String, Reparto> = mapOf(
        "puesto_tacos" to TAQUERIA, "puesto_tacos_rojo" to TAQUERIA, "puesto_tacos_blanco" to TAQUERIA,
        "puesto_tortas" to Reparto("carnicero_mandil_manchado_harina" to 1, "taquera_mandil_rojo" to 1, "panadero_ropa_blanca" to 1),
        "puesto_tamales" to Reparto("tamalera_rebozo_delantal" to 1),
        "puesto_elotes" to ELOTERO, "carrito_elotes" to ELOTERO, "carrito_camotes" to ELOTERO,
        "carrito_hot_dogs" to Reparto("taquera_mandil_rojo" to 1, "taquero_mandil_gorro" to 1, "vendedor" to 1),
        "carrito_helados" to HELADERO, "carrito_paletas" to HELADERO,
        "puesto_flores" to Reparto("vendedora_flores_vestido_mandil" to 1),
        "puesto_dulces" to Reparto("panadero_ropa_blanca" to 1, "abuela_mandil_cuadros" to 1, "vendedor" to 1),
        "puesto_jugos" to Reparto("taquera_mandil_rojo" to 1, "abuela_mandil_cuadros" to 1, "senora" to 1),
        "puesto_frutas" to Reparto("senora" to 1, "vendedor" to 1, "abuela_mandil_cuadros" to 1, "abuelo" to 1),
        "puesto_ropa" to MARCHANTE, "puesto_juguetes" to MARCHANTE, "puesto_fundas" to MARCHANTE,
        "puesto_mascaras" to Reparto("vendedor" to 2, "luchador" to 1, "luchadora_mascara_morada_inventada" to 1),
        "puesto_tianguis" to TIANGUIS,
        "globero" to Reparto("vendedor" to 1, "abuelo" to 1),
        "organillo" to Reparto("organillero_uniforme_caqui" to 1),
    )

    // ── Los que ya estaban haciendo algo en la plaza o en la cancha ─────────
    private val BAILE = Reparto(
        "cumbiera_vestido_baile" to 2, "senora" to 2, "obrero" to 2, "trenzas" to 2, "darketa" to 2, "alumno_rojo" to 2, "abuelo" to 2, "alumna_verde" to 2,
        "vendedor" to 2, "estudiante" to 2, "mama_vestido_floreado" to 2, "papa_camisa_futbol_inventada" to 2, "joven_barrio_pantalon_ancho_paliacate" to 2,
        "senor_chamarra_piel" to 2, "secretaria_blusa_falda" to 2, "luchador" to 1, "sonidero_camisa_brillante" to 1,
    )
    private val JUEGO = Reparto(
        "futbolista_uniforme_verde_inventado" to 1, "basquetbolista_uniforme_guinda_inventado" to 1, "atleta" to 1, "estudiante_hombre_ropa_deportiva" to 1,
        "corredora_ropa_deportiva" to 1, "alumno_rojo" to 1, "papa_camisa_futbol_inventada" to 1, "trenzas" to 1, "lentes" to 1, "obrero" to 1, "estudiante" to 1,
    )

    // ── Papeles fijos: no dependen del lugar ni de la hora ──────────────────
    private val POLICIA = Reparto("policia" to 1, "policia_hombre_uniforme_azul_sin" to 1, "policia_mujer_uniforme_azul_sin" to 1)
    private val ZOMBIS = Reparto("zombi" to 1, "zombi_alumno" to 1, "zombi_estudiante_ropa_rota_sin" to 1, "zombi_oficinista_ropa_rota_sin" to 1)

    /** Las listas donde puede caer alguien que no es policía ni zombi. */
    internal val CIVILES: List<Reparto> = POR_LUGAR.values.flatten() + VENDEDORES.values + listOf(VENDEDOR_CAMPUS, BAILE, JUEGO)
    val TODOS: List<Reparto> = CIVILES + POLICIA + ZOMBIS

    /** Actores de misiones y de eventos con guion: conservan su aspecto de siempre. `CAMPAIGN_` = la gente de la ruta y los policías de la escolta. */
    private val DE_GUION = listOf(SideMissions.S1_PARAMEDIC_ID, "SMZ_", "M2_", "M3_", "DYN_", "CAMPAIGN_", "ESCOM_FLOOD_")
    fun deGuion(id: String): Boolean = DE_GUION.any { id.startsWith(it) }

    /** La lista completa de un lugar, con sus niños aunque [CON_NINOS] esté apagado. */
    fun lista(lugar: LugarGente, momento: Momento): Reparto = POR_LUGAR.getValue(lugar)[momento.ordinal]

    /** La lista de la que de verdad se escoge. */
    internal fun quienes(lugar: LugarGente, momento: Momento, adulto: Boolean): Reparto = lista(lugar, momento).let { if (adulto || !CON_NINOS) it.adultos else it }

    /**
     * ¿Tiene que ser un adulto? Sí quien bajó de un coche, pelea, huye o puede ponerse a pelear, y todo el que llega por la red: otro jugador, o
     * un NPC ajeno, del que no se sabe el carácter. Se pregunta una sola vez, al verlo: un niño que se asuste después sigue siendo niño.
     */
    fun soloAdulto(n: Npc, ahora: Long): Boolean = n.isRemote || !n.displayName.isNullOrEmpty() || n.trait == NpcTrait.AGGRESSIVE ||
        n.callingUntil > ahora || n.aggroUntil > ahora || n.fearUntil > ahora

    /** Civil de la calle. [adulto] = ver [soloAdulto]. */
    fun peaton(id: String, lugar: LugarGente, momento: Momento, adulto: Boolean): String =
        (if (id.startsWith("VENDOR_")) VENDEDOR_CAMPUS else quienes(lugar, momento, adulto)).elegir(id.hashCode())

    fun policia(id: String): String = POLICIA.elegir(id.hashCode())
    fun zombi(id: String): String = ZOMBIS.elegir(id.hashCode())

    /**
     * Vecino de adorno. [puesto] = modelo del puesto que atiende, o `null` si solo compra, descansa o pasea. Los de una misma
     * [zona] llevan [turno] distinto.
     */
    fun vecino(puesto: String?, pose: Pose3d, caminaEnCirculo: Boolean, lugar: LugarGente, momento: Momento, zona: Int, turno: Int): String {
        val lista = VENDEDORES[puesto] ?: when {
            pose == Pose3d.BAILAR -> BAILE
            caminaEnCirculo && pose == Pose3d.CORRER -> JUEGO
            else -> quienes(lugar, momento, adulto = pose == Pose3d.SENTADO || pose == Pose3d.TELEFONO)
        }
        return lista.elegir(zona, turno)
    }

    // ── Reloj ───────────────────────────────────────────────────────────────
    /** Horas de sol: de noche ninguna lista trae niños. */
    fun esDeDia(hora: Int): Boolean = hora in 7..18

    /** Qué parte de la gente que recorre las banquetas anda en la calle a esa hora. */
    fun densidad(hora: Int): Float = when (hora.mod(24)) { in 7..20 -> 1f; in 21..23 -> 0.25f; 6 -> 0.35f; else -> 0.09f }

    /** Quien recorre la banqueta de una calle: [orden] distinto = persona distinta. */
    fun caminante(lugar: LugarGente, momento: Momento, calle: Int, orden: Int): String = quienes(lugar, momento, adulto = false).elegir(calle, orden)

    fun momento(hora: Int, finDeSemana: Boolean): Momento =
        if (finDeSemana) { if (esDeDia(hora)) Momento.FIN_DIA else Momento.FIN_NOCHE } else if (esDeDia(hora)) Momento.DIA else Momento.NOCHE

    /**
     * Número del día de juego que empezó en la última medianoche. El juego no lleva días de la semana: se cuentan ciclos de
     * 48 minutos del reloj del teléfono, igual que el clima, y de cada siete los dos últimos son sábado y domingo.
     */
    fun dia(ahoraMs: Long, hora: Int): Long = (ahoraMs - hora * (DayRules.DAY_MS / 24)).floorDiv(DayRules.DAY_MS)
    fun esFinDeSemana(dia: Long): Boolean = dia.mod(7L) >= 5L

    /** Revuelve un número para que ids parecidos no den modelos parecidos. Siempre igual en todos los teléfonos. */
    internal fun mezclar(n: Int): Int {
        var h = n xor (n ushr 16)
        h *= -2048144789
        h = h xor (h ushr 13)
        h *= -1028477387
        return h xor (h ushr 16)
    }

    // ── El reparto de antes: se usa con quien tiene guion y mientras `gente.p3d` no esté cargado ─
    private val GENTE = arrayOf(
        "senora", "abuelo", "obrero", "taquero", "vendedor", "trenzas", "atleta", "lentes", "senora", "abuelo", "obrero",
        "alumno_rojo", "profesora", "estudiante", "luchador", "senora", "vendedor", "darketa", "profesor",
    )
    private val ALUMNOS = arrayOf(
        "estudiante", "alumno_rojo", "alumna_verde", "trenzas", "lentes", "bata", "profesora", "estudiante", "alumna_verde", "darketa",
        "atleta", "profesor", "alumno_rojo", "trenzas", "lentes",
    )
    fun deAntes(id: String, enCampus: Boolean): String =
        if (id == SideMissions.S1_PARAMEDIC_ID) "paramedico" else (if (enCampus) ALUMNOS else GENTE).let { it[id.hashCode().mod(it.size)] }
    const val POLICIA_DE_ANTES = "policia"
    fun zombiDeAntes(id: String): String = if (id.hashCode() and 1 == 0) "zombi" else "zombi_alumno"
}
