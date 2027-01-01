package ovh.gabrielhuav.pow.features.map_exterior.world3d

/**
 * Los sonidos sueltos y en bucle del mundo 3D. El archivo se llama como su renglón, en minúsculas, y va en `assets/AUDIO/MUNDO3D/`
 * (OGG Vorbis mono a 22 050 Hz). Cada uno se lee del disco la primera vez que hace falta. Quién lo hace sonar en el mundo lo
 * decide [MezclaSonido3d]; los de menús, interiores y acciones del juego los pide quien los provoca.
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
    MOTOR_SEDAN_VIEJO_MARCHA_ALTA(0.55f, bucle = true), MOTOR_AIRE_RALENTI(0.58f, bucle = true), MOTOR_AIRE_MARCHA_MEDIA(0.60f, bucle = true),
    MOTOR_AIRE_MARCHA_ALTA(0.65f, bucle = true), MOTOR_CAMIONETA_RALENTI(0.70f, bucle = true), MOTOR_CAMIONETA_MARCHA_MEDIA(0.81f, bucle = true),
    MOTOR_CAMIONETA_MARCHA_ALTA(0.73f, bucle = true), MOTOR_MICROBUS_RALENTI(0.58f, bucle = true),
    MOTOR_MICROBUS_MARCHA_MEDIA(0.71f, bucle = true), MOTOR_MICROBUS_MARCHA_ALTA(0.64f, bucle = true),
    MOTOR_CAMION_CARGA_RALENTI(0.52f, bucle = true), MOTOR_CAMION_CARGA_MARCHA_MEDIA(0.70f, bucle = true),
    MOTOR_CAMION_CARGA_MARCHA_ALTA(0.63f, bucle = true), MOTOR_DEPORTIVO_RALENTI(0.61f, bucle = true),
    MOTOR_DEPORTIVO_MARCHA_MEDIA(0.76f, bucle = true), MOTOR_PATRULLA_RALENTI(0.67f, bucle = true),
    MOTOR_PATRULLA_MARCHA_MEDIA(0.82f, bucle = true), MOTOR_PATRULLA_MARCHA_ALTA(0.72f, bucle = true),
    MOTOR_AUTOBUS_RALENTI(0.59f, bucle = true), MOTOR_AUTOBUS_MARCHA_MEDIA(0.69f, bucle = true), MOTOR_AUTOBUS_MARCHA_ALTA(0.62f, bucle = true),
    MOTOR_TAXI_RALENTI(0.64f, bucle = true), MOTOR_TAXI_MARCHA_MEDIA(0.66f, bucle = true), MOTOR_TAXI_MARCHA_ALTA(0.49f, bucle = true),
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
    CHOQUE_FUERTE(1.00f), CHOQUE(1.00f), CHOQUE_CONTRA_POSTE(1.00f), CHOQUE_CONTRA_LAMINA(1.00f), VIDRIO_ROTO(0.36f), FARO_ROTO(0.52f),
    PUERTA_COCHE_ABRIR(0.87f), PUERTA_COCHE_CERRAR(1.00f), PUERTA_CAMION(1.00f), CINTURON(0.30f), FRENO_MANO(0.28f), CAMBIO_VELOCIDAD(0.26f),
    // Lugares y bucles de fondo
    AMBIENTE_AVENIDA_DIA(0.35f, bucle = true), AMBIENTE_AVENIDA_NOCHE(0.30f, bucle = true), AMBIENTE_CALLE_TRANQUILA(0.23f, bucle = true),
    AMBIENTE_PARQUE_PAJAROS(0.20f, bucle = true), AMBIENTE_FONDA_PLATOS(0.25f, bucle = true), AMBIENTE_CANTINA(0.27f, bucle = true),
    AMBIENTE_SALON_CLASES_VACIO(0.25f, bucle = true), AMBIENTE_BIBLIOTECA(0.31f, bucle = true), AMBIENTE_CAFETERIA(0.26f, bucle = true),
    AMBIENTE_ANDEN_METRO(0.23f, bucle = true), AMBIENTE_VAGON_MOVIMIENTO(0.34f, bucle = true), AMBIENTE_CONSTRUCCION(0.24f, bucle = true),
    AMBIENTE_NOCHE_GRILLOS(0.30f, bucle = true), AMBIENTE_LLUVIA_LIGERA(0.26f, bucle = true), AMBIENTE_LLUVIA_FUERTE(0.25f, bucle = true),
    AMBIENTE_DENTRO_COCHE(0.32f, bucle = true), AMBIENTE_DENTRO_COCHE_LLUVIA(0.23f, bucle = true),
    AMBIENTE_HELICOPTERO_LEJANO(0.54f, bucle = true), SIRENA_POLICIA_LEJANA(0.45f, bucle = true), SIRENA_POLICIA_CERCANA(0.37f, bucle = true),
    ALARMA_COCHE(0.27f, bucle = true), FUEGO(0.29f, bucle = true),
    // Personas, avisos y cosas sueltas; las variantes con número también van seguidas
    GOLPE_PUNO_1(0.99f), GOLPE_PUNO_2(1.00f), GOLPE_PUNO_3(0.96f), GOLPE_PATADA_1(1.00f), GOLPE_PATADA_2(1.00f), GOLPE_FALLADO_1(0.29f),
    GOLPE_FALLADO_2(0.30f), CAIDA_CUERPO_1(1.00f), CAIDA_CUERPO_2(1.00f), SALTO(0.46f), ATERRIZAJE(0.84f), EMPUJON(0.56f),
    PUERTA_MADERA_ABRIR(0.63f), PUERTA_MADERA_CERRAR(1.00f), PUERTA_METALICA_ABRIR(0.56f), PUERTA_METALICA_CERRAR(1.00f), REJA_OXIDADA(0.33f),
    TOCAR_PUERTA(1.00f), CAMPANA_ESCOLAR(0.34f), CAMPANA_IGLESIA(0.43f), SILBATO_POLICIA(0.46f), SILBATO_CAMOTES_VAPOR(0.30f),
    SILBATO_AFILADOR(0.32f), MONEDA(0.13f), CAJA_REGISTRADORA(0.28f), RECOGER_OBJETO(0.22f), GUARDAR_OBJETO(0.47f), ABRIR_MOCHILA(0.26f),
    COMER(0.26f), BEBER(0.38f), ABRIR_REFRESCO(0.17f), PAPEL(0.12f), NOTIFICACION_CELULAR(0.22f), ERROR(0.55f), CONFIRMAR(0.27f),
    MISION_NUEVA(0.45f), OBJETIVO_CUMPLIDO(0.40f), SUBE_NIVEL_BUSQUEDA(0.54f), BAJA_NIVEL_BUSQUEDA(0.50f), ENERGIA_BAJA(1.00f), CURACION(0.46f),
    BATE(0.51f), MARTILLO(0.41f), TALADRO(0.22f), TRUENO_1(1.00f), TRUENO_2(1.00f), TRUENO_3(1.00f), GATO(0.29f), ZANATE(0.13f),
    INTERRUPTOR(0.29f), TRANSFORMADOR_TRUENA(0.96f), TORNIQUETE(0.89f), PUERTAS_METRO(0.50f), AVISO_METRO(0.42f), BOLSA_PLASTICO(0.10f),
    BOTE_BASURA(1.00f);

    val archivo: String = name.lowercase() + ".ogg"
    val ruta: String get() = CARPETA + archivo

    companion object {
        const val CARPETA = "AUDIO/MUNDO3D/"
        private val TODOS = entries.toTypedArray()

        /** El sonido que está [n] lugares después de [primero]: así se escogen las variantes `_1`, `_2`… sin crear nada. */
        fun variante(primero: SonidoMundo3d, n: Int): SonidoMundo3d = TODOS[primero.ordinal + n]
    }
}

/** Música del mundo 3D (`musica_…ogg`). Suena de a una, leída del disco poco a poco, y nunca encima de la que ya traía el juego. */
enum class MusicaMundo3d(val volumen: Float, val bucle: Boolean = true) {
    RADIO_CUMBIA_SONIDERA(0.59f), RADIO_SALSA(0.45f), RADIO_NORTENO(0.51f), RADIO_ELECTRONICA(0.55f), RADIO_TROPICAL_LENTA(0.56f),
    RADIO_BOLERO(0.46f), RADIO_SKA(0.58f), TEMA_PERSECUCION(0.57f), TEMA_PERSECUCION_INTENSA(0.68f),
    TEMA_EXPLORACION_DIA(0.29f), TEMA_EXPLORACION_NOCHE(0.30f), TEMA_VICTORIA(0.54f, bucle = false), TEMA_DERROTA(0.34f, bucle = false);

    val archivo: String = "musica_" + name.lowercase() + ".ogg"
    val ruta: String get() = SonidoMundo3d.CARPETA + archivo

    companion object {
        /** Estaciones de la radio del coche. */
        val RADIO: List<MusicaMundo3d> = entries.filter { it.name.startsWith("RADIO_") }
    }
}
