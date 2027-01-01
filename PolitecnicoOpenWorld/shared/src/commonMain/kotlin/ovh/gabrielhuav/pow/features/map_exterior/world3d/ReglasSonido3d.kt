package ovh.gabrielhuav.pow.features.map_exterior.world3d

import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.WorldMapState
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** Lo que suena en cada tipo de coche. [rpm] = vueltas con las que se grabó cada bucle: subirles el ritmo es subirles las vueltas. */
enum class FamiliaMotor(
    val ralenti: SonidoMundo3d, val media: SonidoMundo3d, val alta: SonidoMundo3d,
    val arranque: SonidoMundo3d, val apagado: SonidoMundo3d, val claxon: SonidoMundo3d,
    val rpmRalenti: Float, val rpmMedia: Float, val rpmAlta: Float,
    /** Camiones y peseros: puerta de aire y frenos que resoplan. */
    val pesada: Boolean = false,
) {
    SEDAN(
        SonidoMundo3d.MOTOR_SEDAN_VIEJO_RALENTI, SonidoMundo3d.MOTOR_SEDAN_VIEJO_MARCHA_MEDIA, SonidoMundo3d.MOTOR_SEDAN_VIEJO_MARCHA_ALTA,
        SonidoMundo3d.MOTOR_SEDAN_VIEJO_ARRANQUE, SonidoMundo3d.MOTOR_SEDAN_VIEJO_APAGADO, SonidoMundo3d.CLAXON_SEDAN, 810f, 2160f, 4020f,
    ),
    AIRE(
        SonidoMundo3d.MOTOR_AIRE_RALENTI, SonidoMundo3d.MOTOR_AIRE_MARCHA_MEDIA, SonidoMundo3d.MOTOR_AIRE_MARCHA_ALTA,
        SonidoMundo3d.MOTOR_AIRE_ARRANQUE, SonidoMundo3d.MOTOR_AIRE_APAGADO, SonidoMundo3d.CLAXON_COMPACTO, 880f, 2290f, 3800f,
    ),
    CAMIONETA(
        SonidoMundo3d.MOTOR_CAMIONETA_RALENTI, SonidoMundo3d.MOTOR_CAMIONETA_MARCHA_MEDIA, SonidoMundo3d.MOTOR_CAMIONETA_MARCHA_ALTA,
        SonidoMundo3d.MOTOR_CAMIONETA_ARRANQUE, SonidoMundo3d.MOTOR_CAMIONETA_APAGADO, SonidoMundo3d.CLAXON_SEDAN, 900f, 1880f, 3680f,
    ),
    MICROBUS(
        SonidoMundo3d.MOTOR_MICROBUS_RALENTI, SonidoMundo3d.MOTOR_MICROBUS_MARCHA_MEDIA, SonidoMundo3d.MOTOR_MICROBUS_MARCHA_ALTA,
        SonidoMundo3d.MOTOR_MICROBUS_ARRANQUE, SonidoMundo3d.MOTOR_MICROBUS_APAGADO, SonidoMundo3d.CLAXON_MICROBUS, 675f, 1600f, 2930f, pesada = true,
    ),
    CARGA(
        SonidoMundo3d.MOTOR_CAMION_CARGA_RALENTI, SonidoMundo3d.MOTOR_CAMION_CARGA_MARCHA_MEDIA, SonidoMundo3d.MOTOR_CAMION_CARGA_MARCHA_ALTA,
        SonidoMundo3d.MOTOR_CAMION_CARGA_ARRANQUE, SonidoMundo3d.MOTOR_CAMION_CARGA_APAGADO, SonidoMundo3d.CLAXON_CAMION_AIRE, 835f, 2105f, 3650f, pesada = true,
    ),

    /** Su marcha alta se grabó cambiando de carga, entre 5650 y 6400 vueltas: 6100 es lo de en medio. */
    DEPORTIVO(
        SonidoMundo3d.MOTOR_DEPORTIVO_RALENTI, SonidoMundo3d.MOTOR_DEPORTIVO_MARCHA_MEDIA, SonidoMundo3d.MOTOR_DEPORTIVO_MARCHA_ALTA,
        SonidoMundo3d.MOTOR_DEPORTIVO_ARRANQUE, SonidoMundo3d.MOTOR_DEPORTIVO_APAGADO, SonidoMundo3d.CLAXON_SEDAN, 925f, 2960f, 6100f,
    ),
    PATRULLA(
        SonidoMundo3d.MOTOR_PATRULLA_RALENTI, SonidoMundo3d.MOTOR_PATRULLA_MARCHA_MEDIA, SonidoMundo3d.MOTOR_PATRULLA_MARCHA_ALTA,
        SonidoMundo3d.MOTOR_PATRULLA_ARRANQUE, SonidoMundo3d.MOTOR_PATRULLA_APAGADO, SonidoMundo3d.CLAXON_SEDAN, 1010f, 2350f, 4920f,
    ),
    AUTOBUS(
        SonidoMundo3d.MOTOR_AUTOBUS_RALENTI, SonidoMundo3d.MOTOR_AUTOBUS_MARCHA_MEDIA, SonidoMundo3d.MOTOR_AUTOBUS_MARCHA_ALTA,
        SonidoMundo3d.MOTOR_AUTOBUS_ARRANQUE, SonidoMundo3d.MOTOR_AUTOBUS_APAGADO, SonidoMundo3d.CLAXON_CAMION_AIRE, 900f, 2340f, 4020f, pesada = true,
    ),
    TAXI(
        SonidoMundo3d.MOTOR_TAXI_RALENTI, SonidoMundo3d.MOTOR_TAXI_MARCHA_MEDIA, SonidoMundo3d.MOTOR_TAXI_MARCHA_ALTA,
        SonidoMundo3d.MOTOR_TAXI_ARRANQUE, SonidoMundo3d.MOTOR_TAXI_APAGADO, SonidoMundo3d.CLAXON_SEDAN, 840f, 2445f, 4640f,
    );

    /** Sin bucle propio de marcha alta se repite la media, que se acelera hasta el doble. */
    val tieneAlta: Boolean get() = alta !== media

    companion object {
        private val DE_MODELO: Map<String, FamiliaMotor> = HashMap<String, FamiliaMotor>().apply {
            for (m in listOf("vocho", "combi", "taxi_vocho")) put(m, AIRE)
            for (m in listOf("camioneta", "camioneta_grande", "pickup", "urvan", "vagoneta")) put(m, CAMIONETA)
            for (m in listOf("deportivo", "corvette", "charger", "superdeportivo", "superdeportivo_v12")) put(m, DEPORTIVO)
            for (m in listOf("taxi", "taxi_aveo")) put(m, TAXI)
            for (m in listOf("camion_caja", "trailer")) put(m, CARGA)
            put("pesero", MICROBUS); put("camion", AUTOBUS); put("patrulla", PATRULLA)
        }

        /** El resto de la flota son sedanes. */
        fun de(modelo: String): FamiliaMotor = DE_MODELO[modelo] ?: SEDAN
    }
}

/** Lo que se pisa, con la primera variante de cada paso. */
enum class Piso3d(val caminar: SonidoMundo3d, val correr: SonidoMundo3d) {
    CONCRETO(SonidoMundo3d.PASO_CAMINANDO_CONCRETO_1, SonidoMundo3d.PASO_CORRIENDO_CONCRETO_1),
    PASTO(SonidoMundo3d.PASO_CAMINANDO_PASTO_1, SonidoMundo3d.PASO_CORRIENDO_PASTO_1),
    TIERRA(SonidoMundo3d.PASO_CAMINANDO_TIERRA_1, SonidoMundo3d.PASO_CORRIENDO_TIERRA_1),
    GRAVA(SonidoMundo3d.PASO_CAMINANDO_GRAVA_1, SonidoMundo3d.PASO_CORRIENDO_GRAVA_1),
    LOSETA(SonidoMundo3d.PASO_CAMINANDO_LOSETA_1, SonidoMundo3d.PASO_CORRIENDO_LOSETA_1),
    AGUA(SonidoMundo3d.PASO_CAMINANDO_AGUA_1, SonidoMundo3d.PASO_CORRIENDO_AGUA_1);

    /** Sin pavimento: las llantas avientan tierra en vez de rechinar. */
    val suelto: Boolean get() = this == PASTO || this == TIERRA || this == GRAVA
}

/** Cuentas del sonido del mundo 3D: sin estado y sin Android, para probarlas en la PC y usarlas igual en iOS. */
object ReglasSonido3d {
    /** Coches de la calle que se oyen a la vez. Más no se distinguen y cada uno cuesta un canal. */
    const val TRAFICO = 3
    /** Bucles de la mezcla, cada uno con su canal. Los de fuera del mundo (interiores, lluvia del mapa plano) esperan mientras él suena. */
    const val VOCES = 12
    /**
     * Lo más que suena a la vez, contando bucles y sueltos: cada uno es una pista que el teléfono tiene que mezclar. Un golpazo son cuatro
     * sueltos encimados: con menos de cuatro libres, el vidrio y la defensa callarían al choque mismo (`EscenaCargadaTest`).
     */
    const val CANALES = 16

    // ── Motor ───────────────────────────────────────────────────────────────
    /** Lo que Android puede estirar un sonido sin que se rompa. */
    private const val RITMO_MINIMO = 0.5f
    private const val RITMO_MAXIMO = 2f

    /** Vueltas del motor a [velocidad] m/s: suben rápido al arrancar y poco a poco en carretera. */
    fun rpm(velocidad: Float, f: FamiliaMotor): Float {
        val r = (abs(velocidad) / Movimiento3d.COCHE_MAX.toFloat()).coerceIn(0f, 1f)
        return f.rpmRalenti + (f.rpmAlta * 1.12f - f.rpmRalenti) * r.pow(0.8f)
    }

    /** Ritmo de un bucle grabado a [grabado] vueltas para que suene a [rpm]. */
    fun ritmo(rpm: Float, grabado: Float): Float = (rpm / grabado).coerceIn(RITMO_MINIMO, RITMO_MAXIMO)

    /** Entre qué bucles va el motor: 0 = solo ralentí, 1 = solo marcha media, 2 = solo marcha alta. */
    fun marcha(rpm: Float, f: FamiliaMotor): Float {
        val a = paso(rpm, f.rpmRalenti * 1.25f, min(f.rpmMedia * 0.85f, f.rpmRalenti * RITMO_MAXIMO))
        return if (a < 1f || !f.tieneAlta) a else 1f + paso(rpm, f.rpmMedia * 1.15f, min(f.rpmAlta * 0.9f, f.rpmMedia * RITMO_MAXIMO))
    }

    private fun paso(v: Float, desde: Float, hasta: Float): Float {
        val t = ((v - desde) / (hasta - desde)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /** Volumen del bucle [cual] (0, 1 o 2). Cruce a potencia constante: a la mitad los dos van a 0.71 y no se siente un bajón. */
    fun volumenBucle(cual: Int, marcha: Float): Float {
        val lejos = abs(marcha - cual)
        return if (lejos >= 1f) 0f else cos(lejos * CUARTO)
    }

    /** El motor trabajando se oye más que en ralentí. */
    fun empuje(velocidad: Float): Float = 0.7f + 0.3f * min(1f, abs(velocidad) / Movimiento3d.COCHE_MAX.toFloat())

    // ── Rodar ───────────────────────────────────────────────────────────────
    private const val RUEDA = 1f
    private const val RUEDA_RAPIDO = 15f
    /** Parte de la velocidad máxima desde la que el viento tapa a las llantas, y la que hay que bajar para volver a oírlas. */
    private const val CON_VIENTO = 0.7f
    private const val SIN_VIENTO = 0.64f

    /** Cuánto se oyen las llantas a [velocidad] m/s: nada parado, todo desde [RUEDA_RAPIDO]. */
    fun rodada(velocidad: Float): Float = ((abs(velocidad) - RUEDA) / (RUEDA_RAPIDO - RUEDA)).coerceIn(0f, 1f)

    /** Lo que suena debajo del coche. [antes] es lo que ya sonaba, para no ir y venir entre las llantas y el viento. */
    fun llanta(piso: Piso3d, lluvia: Boolean, velocidad: Float, antes: SonidoMundo3d): SonidoMundo3d {
        val viento = Movimiento3d.COCHE_MAX.toFloat() * if (antes === SonidoMundo3d.VIENTO_VELOCIDAD) SIN_VIENTO else CON_VIENTO
        return when {
            abs(velocidad) > viento -> SonidoMundo3d.VIENTO_VELOCIDAD
            lluvia -> SonidoMundo3d.LLANTA_MOJADA
            piso == Piso3d.PASTO -> SonidoMundo3d.LLANTA_PASTO
            piso.suelto -> SonidoMundo3d.LLANTA_TIERRA
            piso == Piso3d.LOSETA -> SonidoMundo3d.LLANTA_ADOQUIN
            else -> SonidoMundo3d.LLANTA_ASFALTO
        }
    }

    // ── Distancia y lado ────────────────────────────────────────────────────
    /** Desde aquí un coche ya no se oye. */
    const val ALCANCE = 55f
    private const val PEGADO = 3f
    /** Más despacio que esto un coche de la calle no suena: los estacionados son coches parados. */
    const val ANDANDO = 0.8f
    /** Más cerca que esto el sonido se va al centro, para que no brinque de un oído al otro al pasar. */
    private const val CERCA_LADO = 7f
    /** Aun con el coche justo a un lado, el otro oído algo escucha. */
    private const val SEPARACION = 0.8f

    /** 1 pegado al jugador, 0 en [ALCANCE]. */
    fun volumenPorDistancia(distancia: Float): Float {
        val f = 1f - ((distancia - PEGADO) / (ALCANCE - PEGADO)).coerceIn(0f, 1f)
        return f * f
    }

    /** Lado del que se oye algo que está a ([dx], [dz]) metros, con la cámara mirando a [yaw]: -1 izquierda, 1 derecha. */
    fun lado(dx: Float, dz: Float, distancia: Float, yaw: Float): Float =
        ((dx * cos(yaw) + dz * sin(yaw)) / max(distancia, CERCA_LADO)).coerceIn(-1f, 1f)

    fun izquierda(lado: Float): Float = 1f - max(0f, lado) * SEPARACION
    fun derecha(lado: Float): Float = 1f + min(0f, lado) * SEPARACION

    // ── Choque y derrape ────────────────────────────────────────────────────
    /** Lo más que frena el pedal (m/s²), con margen por los pasos del juego que caben entre dos revisiones. */
    private const val FRENO = 17f * 1.25f
    /** Lo que hay que perder de más (m/s) para que sea un golpe. */
    private const val GOLPE = 3f
    private const val GOLPE_FUERTE = 16f

    /**
     * Fuerza (0.4..1) del choque que explica pasar de [antes] a [ahora] m/s en [dt] segundos; 0 = no hubo. Frenar a fondo no
     * cuenta. Quedar en cero exacto tampoco: así detiene el juego al coche (al cargar, o en la escolta junto a la ESCOM); un
     * golpe siempre deja algo de velocidad o de rebote.
     */
    fun choque(antes: Float, ahora: Float, dt: Float): Float {
        if (ahora == 0f) return 0f
        val perdida = abs(antes) - if (antes < 0f) -ahora else ahora
        val deMas = perdida - FRENO * dt - GOLPE
        return if (deMas <= 0f) 0f else 0.4f + 0.6f * min(1f, deMas / GOLPE_FUERTE)
    }

    /** Desde estas fuerzas el choque sube de sonido; el más fuerte es el de siempre. */
    private const val CHOQUE_MEDIO = 0.52f
    private const val CHOQUE_FUERTE = 0.66f
    const val CHOQUE_TREMENDO = 0.8f

    fun sonidoDeChoque(fuerza: Float): SonidoMundo3d = when {
        fuerza >= CHOQUE_TREMENDO -> SonidoMundo3d.CHOQUE
        fuerza >= CHOQUE_FUERTE -> SonidoMundo3d.CHOQUE_FUERTE
        fuerza >= CHOQUE_MEDIO -> SonidoMundo3d.CHOQUE_MEDIO
        else -> SonidoMundo3d.CHOQUE_LEVE
    }

    /** El coche agarra hasta 8 m/s² en curva (`Movimiento3d.giroMaximo`): rechina cuando el volante ya va casi a tope. */
    private const val DERRAPE_LATERAL = 7f
    private const val DERRAPE_FRENANDO = 12f
    private const val VELOCIDAD_VUELTA = 9f
    private const val VELOCIDAD_FRENON = 12f
    /** Hay que sostenerlo este rato: un toque al volante o al freno no rechina. */
    const val DERRAPE_SOSTENIDO = 0.22f

    /** Fuerza (0.5..1) del derrape al girar a [giro] rad/s o frenar a [frenado] m/s² yendo a [velocidad] m/s; 0 = no derrapa. */
    fun derrape(velocidad: Float, giro: Float, frenado: Float): Float {
        val v = abs(velocidad); val lateral = v * abs(giro)
        val vuelta = if (v > VELOCIDAD_VUELTA) lateral - DERRAPE_LATERAL else -1f
        val frenon = if (v > VELOCIDAD_FRENON) frenado - DERRAPE_FRENANDO else -1f
        val exceso = max(vuelta, frenon)
        return if (exceso <= 0f) 0f else 0.5f + 0.5f * min(1f, exceso / 7f)
    }

    // ── Pasos ───────────────────────────────────────────────────────────────
    private const val PASO_MINIMO_MS = 240f

    /** Milisegundos entre pisadas yendo a [velocidad] m/s, al compás de las piernas ([Animacion3d]); muy rápido suena una de cada dos, para que no sea un tableteo. */
    fun entrePasos(velocidad: Float): Long {
        val v = max(velocidad, 0.9f)
        val ms = 1000f * Animacion3d.largoDePaso(v) / v
        return (if (ms < PASO_MINIMO_MS) max(ms * 2f, PASO_MINIMO_MS) else ms).toLong()
    }

    // ── Horario ─────────────────────────────────────────────────────────────
    fun deNoche(hora: Int): Boolean = hora >= 20 || hora < 6
    /** Cada minuto real es una hora de juego: la iglesia llama solo tres veces al día y la escuela, entre clase y clase. */
    fun tocaIglesia(hora: Int): Boolean = hora == 7 || hora == 12 || hora == 19
    fun tocaEscuela(hora: Int): Boolean = hora in 7..21 && hora % 2 == 1
    /** Los puestos descansan de madrugada. */
    fun puestosAbiertos(hora: Int): Boolean = hora !in 1..5
    /** Las cortinas de los negocios: al abrir y al cerrar. */
    fun tocaCortina(hora: Int): Boolean = hora == 9 || hora == 21

    // ── Adornos ─────────────────────────────────────────────────────────────
    /** De un adorno al siguiente: lo que dura el más largo (4 s), para que nunca haya dos, y un descanso. */
    const val ENTRE_ADORNOS_MS = 7_000L

    // ── Fondo del lugar ─────────────────────────────────────────────────────
    private const val EN_PLAZA = 30f
    private const val FUERA_DE_PLAZA = 35f

    /** El fondo que toca según el lugar, la hora y lo que esté pasando. [antes] es el que ya sonaba. */
    fun fondo(o: Oyente3d, l: LugarSonido3d, antes: SonidoMundo3d): SonidoMundo3d {
        val noche = deNoche(o.hora)
        val plaza = if (antes === SonidoMundo3d.AMBIENTE_PLAZA_TARDE) FUERA_DE_PLAZA else EN_PLAZA
        return when {
            o.enCabina -> if (o.lluvia) SonidoMundo3d.AMBIENTE_DENTRO_COCHE_LLUVIA else SonidoMundo3d.AMBIENTE_DENTRO_COCHE
            noche && o.apagon -> SonidoMundo3d.AMBIENTE_APAGON
            noche && o.zombis -> SonidoMundo3d.AMBIENTE_ZOMBIS_LEJOS
            l.tipo == TipoLugar.CAMPUS -> if (noche) SonidoMundo3d.AMBIENTE_NOCHE_GRILLOS else if (o.hora >= 7) SonidoMundo3d.AMBIENTE_CAMPUS else SonidoMundo3d.AMBIENTE_PARQUE_PAJAROS
            !noche && l.cancha -> SonidoMundo3d.AMBIENTE_CANCHA
            !noche && l.plaza < plaza -> SonidoMundo3d.AMBIENTE_PLAZA_TARDE
            l.tipo == TipoLugar.VERDE -> parque(o, noche)
            l.tipo == TipoLugar.AVENIDA -> avenida(o.hora)
            else -> if (noche) SonidoMundo3d.AMBIENTE_COLONIA_NOCHE else SonidoMundo3d.AMBIENTE_CALLE_TRANQUILA
        }
    }

    private fun parque(o: Oyente3d, noche: Boolean) = when {
        noche -> SonidoMundo3d.AMBIENTE_NOCHE_GRILLOS
        o.niebla || o.hora >= 16 -> SonidoMundo3d.AMBIENTE_VIENTO_ARBOLES
        else -> SonidoMundo3d.AMBIENTE_PARQUE_PAJAROS
    }

    private fun avenida(hora: Int) = when (hora) {
        5, 6 -> SonidoMundo3d.AMBIENTE_AVENIDA_AMANECER
        7, 8, 18, 19 -> SonidoMundo3d.AMBIENTE_HORA_PICO
        in 9..17 -> SonidoMundo3d.AMBIENTE_AVENIDA_DIA
        else -> SonidoMundo3d.AMBIENTE_AVENIDA_NOCHE
    }

    // ── Búsqueda ────────────────────────────────────────────────────────────
    /** Entre más estrellas, más urgente: una por cada variante, y de ahí en adelante la última. */
    fun sonidoDeEstrellas(estrellas: Int): SonidoMundo3d =
        SonidoMundo3d.variante(SonidoMundo3d.SUBE_NIVEL_BUSQUEDA, (estrellas - 1).coerceIn(0, SonidoMundo3d.SUBE_NIVEL_BUSQUEDA.variantes - 1))

    // ── Cuándo callar ───────────────────────────────────────────────────────
    /** El jugador murió, falló la misión o está pasando a otro lado: el mundo sigue dibujado detrás, pero ya no se juega en él. */
    fun callado(e: WorldMapState): Boolean = e.showMissionFailed || e.showWastedScreen || saliendo(e)

    private fun saliendo(e: WorldMapState) = e.showZombiVideo || e.showEscomDoorFade || e.showMetroFade || e.showMetrobusFade

    private const val CUARTO = 1.5707964f
}
