package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.random.Random

/**
 * Los sonidos sueltos y en bucle del mundo 3D. El archivo se llama como su renglón, en minúsculas, y va en `assets/AUDIO/MUNDO3D/`
 * (OGG Vorbis mono a 22 050 Hz). Cada uno se lee del disco la primera vez que hace falta. Quién lo hace sonar en el mundo lo
 * decide [MezclaSonido3d]; los de menús, interiores y acciones del juego los pide quien los provoca.
 *
 * Los que se llaman igual salvo el número del final son variantes de una familia y **van seguidos**: cuántas hay sale de esta lista
 * ([variantes]) y cuál toca la escoge [Variantes3d].
 *
 * Nada depende de cuánto dura un archivo: se puede cambiar por otro con el mismo nombre. El tope es de 1 MB ya descomprimido
 * (unos 23 segundos), donde Android lo corta; lo revisa `SonidosMundo3dTest`.
 */
enum class SonidoMundo3d(
    /** Volumen de fábrica, antes de la distancia y del ajuste de efectos. */
    val volumen: Float,
    /** Se repite hasta que la mezcla lo calla; si no, suena una vez. */
    val bucle: Boolean = false,
) {
    // Motores en bucle: ralentí, marcha media y marcha alta de cada tipo (ver FamiliaMotor)
    MOTOR_SEDAN_VIEJO_RALENTI(0.63f, bucle = true), MOTOR_SEDAN_VIEJO_MARCHA_MEDIA(0.61f, bucle = true),
    MOTOR_SEDAN_VIEJO_MARCHA_ALTA(0.55f, bucle = true), MOTOR_AIRE_RALENTI(0.58f, bucle = true),
    MOTOR_AIRE_MARCHA_MEDIA(0.60f, bucle = true), MOTOR_AIRE_MARCHA_ALTA(0.65f, bucle = true), MOTOR_CAMIONETA_RALENTI(0.70f, bucle = true),
    MOTOR_CAMIONETA_MARCHA_MEDIA(0.81f, bucle = true), MOTOR_CAMIONETA_MARCHA_ALTA(0.73f, bucle = true),
    MOTOR_MICROBUS_RALENTI(0.58f, bucle = true), MOTOR_MICROBUS_MARCHA_MEDIA(0.71f, bucle = true),
    MOTOR_MICROBUS_MARCHA_ALTA(0.64f, bucle = true), MOTOR_CAMION_CARGA_RALENTI(0.52f, bucle = true),
    MOTOR_CAMION_CARGA_MARCHA_MEDIA(0.70f, bucle = true), MOTOR_CAMION_CARGA_MARCHA_ALTA(0.63f, bucle = true),
    MOTOR_DEPORTIVO_RALENTI(0.61f, bucle = true), MOTOR_DEPORTIVO_MARCHA_MEDIA(0.76f, bucle = true),
    MOTOR_DEPORTIVO_MARCHA_ALTA(0.26f, bucle = true), MOTOR_PATRULLA_RALENTI(0.67f, bucle = true),
    MOTOR_PATRULLA_MARCHA_MEDIA(0.82f, bucle = true), MOTOR_PATRULLA_MARCHA_ALTA(0.72f, bucle = true),
    MOTOR_AUTOBUS_RALENTI(0.59f, bucle = true), MOTOR_AUTOBUS_MARCHA_MEDIA(0.69f, bucle = true),
    MOTOR_AUTOBUS_MARCHA_ALTA(0.62f, bucle = true), MOTOR_TAXI_RALENTI(0.64f, bucle = true), MOTOR_TAXI_MARCHA_MEDIA(0.66f, bucle = true),
    MOTOR_TAXI_MARCHA_ALTA(0.49f, bucle = true),
    // Motores al encender y al apagar
    MOTOR_SEDAN_VIEJO_ARRANQUE(0.97f), MOTOR_SEDAN_VIEJO_APAGADO(0.79f), MOTOR_AIRE_ARRANQUE(0.90f), MOTOR_AIRE_APAGADO(0.78f),
    MOTOR_CAMIONETA_ARRANQUE(1.00f), MOTOR_CAMIONETA_APAGADO(0.99f), MOTOR_MICROBUS_ARRANQUE(0.94f), MOTOR_MICROBUS_APAGADO(0.80f),
    MOTOR_CAMION_CARGA_ARRANQUE(1.00f), MOTOR_CAMION_CARGA_APAGADO(0.86f), MOTOR_DEPORTIVO_ARRANQUE(1.00f), MOTOR_DEPORTIVO_APAGADO(0.83f),
    MOTOR_PATRULLA_ARRANQUE(1.00f), MOTOR_PATRULLA_APAGADO(1.00f), MOTOR_AUTOBUS_ARRANQUE(1.00f), MOTOR_AUTOBUS_APAGADO(0.98f),
    MOTOR_TAXI_ARRANQUE(0.99f), MOTOR_TAXI_APAGADO(0.82f),
    // Pasos: las cuatro variantes de cada uno van seguidas (ver Piso3d)
    PASO_CAMINANDO_CONCRETO_1(0.47f), PASO_CAMINANDO_CONCRETO_2(0.44f), PASO_CAMINANDO_CONCRETO_3(0.44f), PASO_CAMINANDO_CONCRETO_4(0.38f),
    PASO_CORRIENDO_CONCRETO_1(0.62f), PASO_CORRIENDO_CONCRETO_2(0.68f), PASO_CORRIENDO_CONCRETO_3(0.71f), PASO_CORRIENDO_CONCRETO_4(0.67f),
    PASO_CAMINANDO_PASTO_1(0.35f), PASO_CAMINANDO_PASTO_2(0.35f), PASO_CAMINANDO_PASTO_3(0.35f), PASO_CAMINANDO_PASTO_4(0.35f),
    PASO_CORRIENDO_PASTO_1(0.46f), PASO_CORRIENDO_PASTO_2(0.53f), PASO_CORRIENDO_PASTO_3(0.47f), PASO_CORRIENDO_PASTO_4(0.44f),
    PASO_CAMINANDO_TIERRA_1(0.41f), PASO_CAMINANDO_TIERRA_2(0.40f), PASO_CAMINANDO_TIERRA_3(0.46f), PASO_CAMINANDO_TIERRA_4(0.42f),
    PASO_CORRIENDO_TIERRA_1(0.60f), PASO_CORRIENDO_TIERRA_2(0.61f), PASO_CORRIENDO_TIERRA_3(0.55f), PASO_CORRIENDO_TIERRA_4(0.61f),
    PASO_CAMINANDO_GRAVA_1(0.25f), PASO_CAMINANDO_GRAVA_2(0.28f), PASO_CAMINANDO_GRAVA_3(0.27f), PASO_CAMINANDO_GRAVA_4(0.28f),
    PASO_CORRIENDO_GRAVA_1(0.40f), PASO_CORRIENDO_GRAVA_2(0.37f), PASO_CORRIENDO_GRAVA_3(0.35f), PASO_CORRIENDO_GRAVA_4(0.38f),
    PASO_CAMINANDO_LOSETA_1(0.46f), PASO_CAMINANDO_LOSETA_2(0.40f), PASO_CAMINANDO_LOSETA_3(0.42f), PASO_CAMINANDO_LOSETA_4(0.41f),
    PASO_CORRIENDO_LOSETA_1(0.59f), PASO_CORRIENDO_LOSETA_2(0.57f), PASO_CORRIENDO_LOSETA_3(0.53f), PASO_CORRIENDO_LOSETA_4(0.58f),
    PASO_CAMINANDO_AGUA_1(0.29f), PASO_CAMINANDO_AGUA_2(0.26f), PASO_CAMINANDO_AGUA_3(0.25f), PASO_CAMINANDO_AGUA_4(0.24f),
    PASO_CORRIENDO_AGUA_1(0.39f), PASO_CORRIENDO_AGUA_2(0.38f), PASO_CORRIENDO_AGUA_3(0.36f), PASO_CORRIENDO_AGUA_4(0.37f),
    // Manejar
    CLAXON_SEDAN(0.95f), CLAXON_COMPACTO(0.91f), CLAXON_CAMION_AIRE(1.00f), CLAXON_MICROBUS(1.00f), CLAXON_MUSICAL_ORIGINAL(1.00f),
    DERRAPE_CORTO(0.89f), DERRAPE_LARGO(0.98f), DERRAPE_TIERRA(0.68f), FRENADO_AIRE(0.39f), CHOQUE_LEVE(1.00f), CHOQUE_MEDIO(1.00f),
    CHOQUE_MEDIO_2(1.00f), CHOQUE_MEDIO_3(1.00f), CHOQUE_MEDIO_4(1.00f), CHOQUE_MEDIO_5(1.00f), CHOQUE_MEDIO_6(1.00f),
    CHOQUE_MEDIO_7(1.00f), CHOQUE_FUERTE(0.89f), CHOQUE(1.00f), CHOQUE_CONTRA_POSTE(0.99f), CHOQUE_CONTRA_LAMINA(0.83f), VIDRIO_ROTO(0.36f),
    VIDRIO_ROTO_2(0.38f), VIDRIO_ROTO_3(0.38f), FARO_ROTO(0.52f), PUERTA_COCHE_ABRIR(0.87f), PUERTA_COCHE_CERRAR(1.00f),
    PUERTA_CAMION(1.00f), CINTURON(0.30f), FRENO_MANO(0.28f), CAMBIO_VELOCIDAD(0.26f), CAMBIO_VELOCIDAD_2(0.29f), CAMBIO_VELOCIDAD_3(0.29f),
    CAMBIO_VELOCIDAD_4(0.28f),
    // Rodar: las llantas según el suelo, el viento a toda velocidad y el motor de un coche maltratado
    LLANTA_ASFALTO(0.20f, bucle = true), LLANTA_TIERRA(0.18f, bucle = true), LLANTA_PASTO(0.21f, bucle = true),
    LLANTA_ADOQUIN(0.24f, bucle = true), LLANTA_MOJADA(0.18f, bucle = true), VIENTO_VELOCIDAD(0.15f, bucle = true),
    MOTOR_DANADO(0.39f, bucle = true),
    // Lo demás de los coches: topes, baches, raspones, lo que se atropella y el de atrás que pita
    TOPE_1(1.00f), TOPE_2(0.82f), TOPE_3(0.87f), BACHE_1(0.80f), BACHE_2(0.89f), BACHE_3(0.87f), BANQUETA_SUBIR_1(0.66f),
    BANQUETA_SUBIR_2(0.62f), RASPON_LAMINA(0.35f), CHOQUE_MOTO_1(0.82f), CHOQUE_MOTO_2(0.83f), DEFENSA_CAE(0.58f), ATROPELLO_CONO_1(0.44f),
    ATROPELLO_CONO_2(0.46f), PUESTO_CAE_1(0.76f), PUESTO_CAE_2(0.94f), PUESTO_CAE_3(0.85f), PUESTO_CAE_4(0.88f), MACETA_ROMPE_1(0.28f),
    MACETA_ROMPE_2(0.25f), CAJA_CARTON_1(0.23f), CAJA_CARTON_2(0.19f), MOTOR_TOSE_1(0.60f), MOTOR_TOSE_2(0.46f), MOTOR_MUERE(0.68f),
    ACELERONES_1(0.47f), ACELERONES_2(0.49f), ACELERONES_3(0.38f), CLAXON_LEJANO_1(0.12f), CLAXON_LEJANO_2(0.11f), CLAXON_LEJANO_3(0.11f),
    CLAXON_LEJANO_4(0.11f), CLAXON_LARGO_1(0.29f), CLAXON_LARGO_2(0.28f), ROBAR_COCHE_JALON_1(0.51f), ROBAR_COCHE_JALON_2(0.63f),
    RADIO_POLICIA_ESTATICA_1(0.11f), RADIO_POLICIA_ESTATICA_2(0.10f), RADIO_POLICIA_ESTATICA_3(0.11f), COMBATE_SIRENA(0.78f),
    LIMPIAPARABRISAS(0.19f),
    // Lugares y bucles de fondo
    AMBIENTE_AVENIDA_DIA(0.35f, bucle = true), AMBIENTE_AVENIDA_NOCHE(0.30f, bucle = true), AMBIENTE_CALLE_TRANQUILA(0.23f, bucle = true),
    AMBIENTE_PARQUE_PAJAROS(0.20f, bucle = true), AMBIENTE_FONDA_PLATOS(0.25f, bucle = true), AMBIENTE_CANTINA(0.27f, bucle = true),
    AMBIENTE_SALON_CLASES_VACIO(0.25f, bucle = true), AMBIENTE_BIBLIOTECA(0.31f, bucle = true), AMBIENTE_CAFETERIA(0.26f, bucle = true),
    AMBIENTE_ANDEN_METRO(0.23f, bucle = true), AMBIENTE_VAGON_MOVIMIENTO(0.34f, bucle = true), AMBIENTE_CONSTRUCCION(0.24f, bucle = true),
    AMBIENTE_NOCHE_GRILLOS(0.18f, bucle = true), AMBIENTE_LLUVIA_LIGERA(0.26f, bucle = true), AMBIENTE_LLUVIA_FUERTE(0.25f, bucle = true),
    AMBIENTE_DENTRO_COCHE(0.32f, bucle = true), AMBIENTE_DENTRO_COCHE_LLUVIA(0.23f, bucle = true),
    AMBIENTE_HELICOPTERO_LEJANO(0.54f, bucle = true), SIRENA_POLICIA_LEJANA(0.45f, bucle = true),
    SIRENA_POLICIA_CERCANA(0.37f, bucle = true), ALARMA_COCHE(0.27f, bucle = true), FUEGO(0.35f, bucle = true),
    AMBIENTE_CAMPUS(0.19f, bucle = true), AMBIENTE_CAMPUS_PASILLO(0.10f, bucle = true), AMBIENTE_CANCHA(0.24f, bucle = true),
    AMBIENTE_MERCADO(0.16f, bucle = true), AMBIENTE_PLAZA_TARDE(0.13f, bucle = true), AMBIENTE_AVENIDA_AMANECER(0.16f, bucle = true),
    AMBIENTE_HORA_PICO(0.24f, bucle = true), AMBIENTE_COLONIA_NOCHE(0.14f, bucle = true), AMBIENTE_VIENTO_ARBOLES(0.21f, bucle = true),
    AMBIENTE_LLUVIA_SOBRE_LAMINA(0.20f, bucle = true), AMBIENTE_TORMENTA(0.50f, bucle = true), AMBIENTE_APAGON(0.27f, bucle = true),
    AMBIENTE_ZOMBIS_LEJOS(0.10f, bucle = true), AMBIENTE_METRO_TAQUILLA(0.32f, bucle = true), AMBIENTE_METRO_FRENADO(0.34f, bucle = true),
    PLANTA_LUZ_MARCHA(0.37f, bucle = true),
    // Personas, avisos y cosas sueltas; las variantes con número también van seguidas
    GOLPE_PUNO_1(0.99f), GOLPE_PUNO_2(1.00f), GOLPE_PUNO_3(0.96f), GOLPE_PUNO_4(1.00f), GOLPE_PUNO_5(0.94f), GOLPE_PUNO_6(0.99f),
    GOLPE_PUNO_7(1.00f), GOLPE_PUNO_8(1.00f), GOLPE_PUNO_9(0.71f), GOLPE_PUNO_10(0.72f), GOLPE_PUNO_11(0.70f), GOLPE_PUNO_12(0.71f),
    GOLPE_PUNO_13(1.00f), GOLPE_PUNO_14(1.00f), GOLPE_PUNO_15(0.82f), GOLPE_PUNO_16(1.00f), GOLPE_PUNO_17(0.68f), GOLPE_PUNO_18(1.00f),
    GOLPE_PATADA_1(1.00f), GOLPE_PATADA_2(1.00f), GOLPE_PATADA_3(0.81f), GOLPE_PATADA_4(0.81f), GOLPE_PATADA_5(0.83f),
    GOLPE_PATADA_6(0.75f), GOLPE_PATADA_7(0.79f), GOLPE_PATADA_8(1.00f), GOLPE_PATADA_9(0.77f), GOLPE_PATADA_10(0.79f),
    GOLPE_PATADA_11(0.71f), GOLPE_PATADA_12(0.99f), GOLPE_FALLADO_1(0.29f), GOLPE_FALLADO_2(0.30f), GOLPE_FALLADO_3(0.43f),
    GOLPE_FALLADO_4(0.42f), GOLPE_FALLADO_5(0.39f), GOLPE_FALLADO_6(0.43f), GOLPE_FALLADO_7(0.38f), GOLPE_FALLADO_8(0.38f),
    GOLPE_FALLADO_9(0.40f), GOLPE_FALLADO_10(0.36f), GOLPE_FALLADO_11(0.46f), GOLPE_FALLADO_12(0.38f), CAIDA_CUERPO_1(1.00f),
    CAIDA_CUERPO_2(1.00f), CAIDA_CUERPO_3(0.47f), CAIDA_CUERPO_4(0.48f), CAIDA_CUERPO_5(0.52f), SALTO(0.46f), ATERRIZAJE(0.84f),
    ATERRIZAJE_2(0.70f), ATERRIZAJE_3(0.61f), EMPUJON(0.56f), PUERTA_MADERA_ABRIR(0.63f), PUERTA_MADERA_CERRAR(1.00f),
    PUERTA_METALICA_ABRIR(0.56f), PUERTA_METALICA_CERRAR(1.00f), REJA_OXIDADA(0.33f), TOCAR_PUERTA(1.00f), CAMPANA_ESCOLAR(0.34f),
    CAMPANA_IGLESIA(0.43f), SILBATO_POLICIA(0.46f), SILBATO_CAMOTES_VAPOR(0.30f), SILBATO_AFILADOR(0.32f), MONEDA(0.13f), MONEDA_2(0.16f),
    MONEDA_3(0.16f), MONEDA_4(0.18f), CAJA_REGISTRADORA(0.28f), RECOGER_OBJETO(0.22f), GUARDAR_OBJETO(0.47f), ABRIR_MOCHILA(0.26f),
    COMER(0.32f), COMER_2(0.31f), COMER_3(0.27f), COMER_4(0.30f), BEBER(0.38f), BEBER_2(0.26f), BEBER_3(0.22f), ABRIR_REFRESCO(0.17f),
    PAPEL(0.12f), NOTIFICACION_CELULAR(0.22f), ERROR(0.55f), CONFIRMAR(0.27f), MISION_NUEVA(0.45f), OBJETIVO_CUMPLIDO(0.40f),
    SUBE_NIVEL_BUSQUEDA(0.54f), SUBE_NIVEL_BUSQUEDA_2(0.39f), SUBE_NIVEL_BUSQUEDA_3(0.44f), SUBE_NIVEL_BUSQUEDA_4(0.35f),
    BAJA_NIVEL_BUSQUEDA(0.50f), BAJA_NIVEL_BUSQUEDA_2(0.27f), ENERGIA_BAJA(1.00f), CURACION(0.46f), BATE(0.51f), BATE_2(0.92f),
    BATE_3(0.99f), BATE_4(0.93f), MARTILLO(0.41f), TALADRO(0.22f), TRUENO_1(0.87f), TRUENO_2(1.00f), TRUENO_3(1.00f), GATO(0.29f),
    ZANATE(0.13f), INTERRUPTOR(0.29f), TRANSFORMADOR_TRUENA(0.96f), TORNIQUETE(0.89f), PUERTAS_METRO(0.50f), AVISO_METRO(0.42f),
    BOLSA_PLASTICO(0.10f), BOTE_BASURA(1.00f), BOTE_BASURA_2(0.31f),
    // Puestos: su bucle, lo que se oye de rato en rato y la compra
    PUESTO_TACOS_PLANCHA(0.11f, bucle = true), PUESTO_TROMPO_PASTOR(0.19f, bucle = true), PUESTO_TAMALES_VAPOR(0.17f, bucle = true),
    PUESTO_ELOTES(0.16f, bucle = true), PUESTO_FRITURA(0.11f, bucle = true), PUESTO_JUGOS(0.24f, bucle = true), CUCHILLO_TABLA_1(0.28f),
    CUCHILLO_TABLA_2(0.26f), CUCHILLO_TABLA_3(0.29f), PLANCHA_VOLTEAR_1(0.16f), PLANCHA_VOLTEAR_2(0.15f), LICUADORA(0.20f),
    SERVIR_PLATO_1(0.28f), SERVIR_PLATO_2(0.31f), DESTAPAR_VAPORERA(0.29f), SERVIR_ATOLE(0.28f), BILLETE(0.15f), COMPRAR_COMIDA(0.15f),
    SIN_DINERO(0.23f), CAMPANA_PALETERO_1(0.17f), CAMPANA_PALETERO_2(0.16f), SILBATO_GLOBERO(0.23f),
    // Armas, caídas y lo que se rompe
    FILO_AIRE_1(0.19f), FILO_AIRE_2(0.19f), FILO_AIRE_3(0.19f), FILO_GOLPE_1(0.37f), FILO_GOLPE_2(0.38f), FILO_GOLPE_3(0.38f),
    SARTEN_GOLPE_1(0.57f), SARTEN_GOLPE_2(0.62f), PALO_GOLPE_1(0.68f), PALO_GOLPE_2(0.68f), PALO_GOLPE_3(0.68f), BATE_LAMINA_1(0.72f),
    BATE_LAMINA_2(0.72f), BATE_MADERA_1(0.70f), BATE_MADERA_2(0.66f), CAIDA_PASTO_1(0.49f), CAIDA_PASTO_2(0.59f), CAIDA_LAMINA_1(0.77f),
    CAIDA_LAMINA_2(0.73f), DISPARO_CERCANO_1(1.00f), DISPARO_CERCANO_2(1.00f), DISPARO_CERCANO_3(1.00f), DISPARO_LEJANO_1(0.58f),
    DISPARO_LEJANO_2(0.56f), BALA_LAMINA_1(0.61f), BALA_LAMINA_2(0.60f), BALA_CONCRETO_1(0.45f), BALA_CONCRETO_2(0.44f),
    ARMA_SIN_BALAS(0.19f), ARMA_RECARGA(0.35f), VIDRIO_VENTANA_1(0.29f), VIDRIO_VENTANA_2(0.27f), VIDRIO_VENTANA_3(0.31f),
    VIDRIO_PISAR_1(0.20f), VIDRIO_PISAR_2(0.18f), MADERA_ROMPE_1(0.42f), MADERA_ROMPE_3(0.42f), REJA_GOLPE_1(0.32f), REJA_GOLPE_2(0.31f),
    COMBATE_POLICIA_H_ATAQUE(0.35f), COMBATE_POLICIA_H_ATAQUE_2(0.41f), COMBATE_POLICIA_H_ATAQUE_3(0.43f),
    COMBATE_POLICIA_M_ATAQUE_1(0.28f), COMBATE_POLICIA_M_ATAQUE_2(0.34f), COMBATE_ROBOT_ATAQUE(0.28f), COMBATE_ROBOT_DOLOR(0.32f),
    // La ciudad de rato en rato: animales, cielo, lluvia y puertas; y el apagón
    PERRO_LADRA_1(0.23f), PERRO_LADRA_2(0.22f), PERRO_LEJANO_1(0.09f), PERRO_LEJANO_2(0.08f), PERRO_LEJANO_3(0.09f), GATO_RONRONEO(0.29f),
    GATO_BUFA(0.10f), AVE_CANTO_1(0.05f), AVE_CANTO_2(0.05f), AVE_CANTO_3(0.05f), AVE_CANTO_4(0.05f), AVE_CANTO_5(0.05f),
    PALOMA_ARRULLO_1(0.11f), PALOMA_ARRULLO_2(0.09f), PALOMA_VUELO_1(0.13f), PALOMA_VUELO_2(0.13f), AVION_PASA(0.13f),
    HELICOPTERO_PASA(0.24f), PORTON_LAMINA_1(0.65f), PORTON_LAMINA_2(0.62f), CORTINA_LOCAL_1(0.24f), CORTINA_LOCAL_2(0.32f),
    LLUVIA_GOTA_1(0.21f), LLUVIA_GOTA_2(0.22f), LLUVIA_GOTA_3(0.20f), CHARCO_1(0.35f), CHARCO_2(0.33f), CHARCO_3(0.33f),
    APAGON_GOLPE(0.72f), LUZ_REGRESA(0.47f), PLANTA_LUZ_ARRANCA(0.60f),
    // Zombis
    ZOMBI_GEMIDO_1(0.26f), ZOMBI_GEMIDO_2(0.27f), ZOMBI_GEMIDO_3(0.24f), ZOMBI_GEMIDO_4(0.25f), ZOMBI_GEMIDO_5(0.24f),
    ZOMBI_GEMIDO_6(0.24f), ZOMBI_ATAQUE_1(0.51f), ZOMBI_ATAQUE_2(0.52f), ZOMBI_ATAQUE_3(0.50f), ZOMBI_ATAQUE_4(0.56f), ZOMBI_CAE_1(0.70f),
    ZOMBI_CAE_2(0.63f), ZOMBI_CAE_3(0.68f), ZOMBI_ARRASTRA_1(0.14f), ZOMBI_ARRASTRA_2(0.15f), ZOMBI_ARRASTRA_3(0.15f),
    // Menús y avisos
    UI_TOQUE_1(0.23f), UI_TOQUE_2(0.22f), UI_TOQUE_3(0.25f), UI_ATRAS(0.29f), UI_GUARDAR(0.25f), UI_MAPA_ABRIR(0.25f),
    UI_MAPA_CERRAR(0.23f), UI_DINERO_SUBE(0.16f), UI_DINERO_BAJA(0.21f), UI_OBJETO_NUEVO(0.25f), UI_ARMA_CAMBIAR_1(0.31f),
    UI_ARMA_CAMBIAR_2(0.31f), UI_HAMBRE(0.65f), UI_SED(0.32f), UI_CANSANCIO(0.43f), UI_FABRICAR(0.16f), UI_MISION_FALLA(0.50f),
    UI_ZONA_NUEVA(0.24f);

    val archivo: String = name.lowercase() + ".ogg"
    val ruta: String get() = CARPETA + archivo
    /** Su nombre sin el número de variante. */
    val familia: String get() = name.trimEnd { it.isDigit() }.removeSuffix("_")
    /** Cuántas variantes hay contando desde este renglón; 1 = es único. Se pregunta al primero de la familia. */
    val variantes: Int get() = VARIANTES[ordinal]

    companion object {
        const val CARPETA = "AUDIO/MUNDO3D/"
        private val TODOS = entries.toTypedArray()
        private val VARIANTES = IntArray(TODOS.size) { 1 }.also {
            for (i in TODOS.size - 2 downTo 0) if (TODOS[i].familia == TODOS[i + 1].familia) it[i] = it[i + 1] + 1
        }

        /** El sonido que está [n] lugares después de [primero], para cuando la variante no va al azar. */
        fun variante(primero: SonidoMundo3d, n: Int): SonidoMundo3d = TODOS[primero.ordinal + n]
    }
}

/** Escoge al azar entre las variantes de una familia sin repetir la que acaba de sonar. */
class Variantes3d(private val azar: Random = Random.Default) {
    /** La última que salió de cada familia, contada desde 1; 0 = todavía ninguna. */
    private val ultima = IntArray(SonidoMundo3d.entries.size)

    /** Otra de la familia que empieza en [primero]; si es única, ella misma. */
    fun otra(primero: SonidoMundo3d): SonidoMundo3d {
        val n = primero.variantes
        if (n == 1) return primero
        val antes = ultima[primero.ordinal]
        val cual = if (antes == 0) azar.nextInt(n) else (antes + azar.nextInt(n - 1)) % n
        ultima[primero.ordinal] = cual + 1
        return SonidoMundo3d.variante(primero, cual)
    }
}

/** Música del mundo 3D (`musica_…ogg`). Suena de a una, leída del disco poco a poco, y nunca encima de la que ya traía el juego. */
enum class MusicaMundo3d(val volumen: Float, val bucle: Boolean = true) {
    RADIO_CUMBIA_SONIDERA(0.59f), RADIO_SALSA(0.45f), RADIO_NORTENO(0.51f), RADIO_ELECTRONICA(0.55f), RADIO_TROPICAL_LENTA(0.56f),
    RADIO_BOLERO(0.46f), RADIO_SKA(0.58f), RADIO_ROCK_URBANO(0.48f), RADIO_CUMBIA_2(0.43f), RADIO_NORTENO_2(0.40f), RADIO_HIPHOP(0.33f),
    RADIO_BANDA(0.35f), RADIO_TROVA(0.31f), RADIO_MAMBO(0.34f),
    PLAZA_MARIACHI(0.38f), PLAZA_ORGANILLERO(0.35f), PLAZA_DANZANTE(0.41f), PLAZA_SONIDERO(0.38f),
    TEMA_PERSECUCION(0.57f), TEMA_PERSECUCION_2(0.58f), TEMA_PERSECUCION_INTENSA(0.68f), TEMA_EXPLORACION_DIA(0.29f),
    TEMA_EXPLORACION_NOCHE(0.30f), TEMA_EXPLORACION_LLUVIA(0.29f), TEMA_CAMPUS(0.20f), TEMA_ZOMBIS(0.49f), TEMA_APAGON(0.43f),
    TEMA_SIGILO(0.29f), TEMA_VICTORIA(0.54f, bucle = false), TEMA_DERROTA(0.34f, bucle = false);

    val archivo: String = "musica_" + name.lowercase() + ".ogg"
    val ruta: String get() = SonidoMundo3d.CARPETA + archivo

    companion object {
        /** Estaciones de la radio del coche. */
        val RADIO: List<MusicaMundo3d> = entries.filter { it.name.startsWith("RADIO_") }
    }
}
