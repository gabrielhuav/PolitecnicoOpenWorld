package ovh.gabrielhuav.pow.features.map_exterior.world3d

import ovh.gabrielhuav.pow.domain.models.campaign.MissionCatalog
import ovh.gabrielhuav.pow.domain.models.map.CarModel
import ovh.gabrielhuav.pow.domain.models.map.NpcType
import ovh.gabrielhuav.pow.domain.models.survival.BlackoutRules
import ovh.gabrielhuav.pow.domain.models.survival.Weather
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.WorldMapState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Un canal en bucle: qué suena, cuánto por cada oído y a qué ritmo. Los volúmenes ya traen el de fábrica del sonido. */
class Voz3d internal constructor(inicial: SonidoMundo3d) {
    var sonido = inicial
        private set
    /** Todavía no suena pero puede sonar en cualquier momento: conviene tenerlo ya en memoria. */
    var lista = false
        internal set
    var izquierda = 0f
        private set
    var derecha = 0f
        private set
    var ritmo = 1f
        private set
    val suena: Boolean get() = izquierda > SILENCIO || derecha > SILENCIO

    /**
     * Se acerca a lo pedido sin saltos, que se oirían como chasquidos. Si el canal traía otro sonido, primero lo apaga. Al empezar
     * toma el ritmo de una vez.
     */
    internal fun acercar(s: SonidoMundo3d, volumen: Float, lado: Float, nuevoRitmo: Float, k: Float) {
        if (s !== sonido) {
            if (suena) { apagar(k); return }
            sonido = s
        }
        val v = volumen * s.volumen
        ritmo = if (suena) ritmo + (nuevoRitmo - ritmo) * k else nuevoRitmo
        izquierda += (v * ReglasSonido3d.izquierda(lado) - izquierda) * k
        derecha += (v * ReglasSonido3d.derecha(lado) - derecha) * k
    }

    internal fun apagar(k: Float) { izquierda -= izquierda * k; derecha -= derecha * k }
    internal fun callar() { izquierda = 0f; derecha = 0f; lista = false }

    private companion object { const val SILENCIO = 0.004f }
}

/** Los sonidos sueltos que tocan en esta vuelta, cada uno con su volumen por oído y los milisegundos que espera. */
class Sueltos3d {
    val sonido = Array(TOPE) { SonidoMundo3d.CHOQUE }
    val izquierda = FloatArray(TOPE)
    val derecha = FloatArray(TOPE)
    val espera = IntArray(TOPE)
    /** De puro adorno: si no queda canal no suena, en vez de callar un choque o un paso. */
    val adorno = BooleanArray(TOPE)
    var n = 0
        private set

    internal fun vaciar() { n = 0 }

    internal fun agregar(s: SonidoMundo3d, fuerza: Float, lado: Float = 0f, esperaMs: Int = 0, deAdorno: Boolean = false) {
        val v = fuerza * s.volumen
        if (n == TOPE || v <= MINIMO) return
        sonido[n] = s; espera[n] = esperaMs; adorno[n] = deAdorno
        izquierda[n] = v * ReglasSonido3d.izquierda(lado); derecha[n] = v * ReglasSonido3d.derecha(lado)
        n++
    }

    private companion object { const val TOPE = 20; const val MINIMO = 0.004f }
}

/** Quién escucha, qué hace y qué pasa a su alrededor. Se reutiliza para no crear basura. */
class Oyente3d {
    var x = 0f; var z = 0f
    /** Hacia dónde mira la cámara: de ahí salen izquierda y derecha. */
    var yaw = 0f
    var conduciendo = false
    /** Metros por segundo; negativo = reversa. */
    var velocidad = 0f
    var rumbo = 0f
    var familia = FamiliaMotor.SEDAN
    var coche = ""
    /** Dentro del coche y viendo por el parabrisas. */
    var enCabina = false
    /** Metros por segundo que lleva a pie; 0 = parado, en el aire o golpeando. */
    var aPie = 0f
    var saltando = false
    /** Hay un poste o un árbol justo enfrente del coche. */
    var contraPoste = false
    /** Metros a la orilla de la calle más cercana; negativos = encima de ella. */
    var orilla = LugarSonido3d.LEJOS
    /** El coche ya no da más (solo en supervivencia se maltrata). */
    var maltratado = false
    var hora = 12
    var lluvia = false
    var niebla = false
    /** La ciudad se quedó sin luz. */
    var apagon = false
    /** Modo zombi. */
    var zombis = false
    /** Anda agachado para que no lo oigan. */
    var sigilo = false
    /** Está al calor de una fogata. */
    var fogata = false
    /** Está pidiendo en una taquería, que también fríe quesadillas y gorditas. */
    var friendo = false
    var estrellas = 0
    /** Policías a pie a menos de [CERCA_POLICIA] metros. */
    var policias = 0
    var objetivo: String? = null
    var cumplido = false
    var misiones = 0
    var leyendo = false
    /** Alguien está hablando: la música baja. */
    var platica = false
    var derrota = false
    private var vuelta = 0

    /** El volante y la velocidad salen del juego y no de [escena], que los suaviza y taparía los golpes. */
    fun leer(e: WorldMapState, escena: Escena3d, yawCamara: Float, mundo: Mundo3d? = null, primeraPersona: Boolean = false) {
        val j = escena.jugador
        x = j.x; z = j.z; yaw = yawCamara
        conduciendo = e.isDriving
        velocidad = (e.vehicleSpeed * METROS_POR_GRADO / Movimiento3d.TICK).toFloat()
        rumbo = (e.vehicleRotation * PI / 180.0).toFloat()
        // Al bajar se conserva el último coche: su motor todavía tiene que apagarse. El modelo sale del juego y no de [escena], que lo
        // cambia hasta dibujar el siguiente cuadro: al subir se oirían la puerta y el arranque del coche anterior.
        if (conduciendo) {
            coche = e.currentVehicleId.orEmpty()
            familia = FamiliaMotor.de(if (e.isDrivingPoliceCar) "patrulla" else Escena3d.modeloCoche(e.currentVehicleModel ?: CarModel.SEDAN, coche))
        }
        enCabina = conduciendo && primeraPersona
        saltando = escena.saltoDesde >= 0f
        aPie = if (!conduciendo && !saltando && (j.pose == Pose3d.CAMINAR || j.pose == Pose3d.CORRER)) j.velocidad else 0f
        contraPoste = conduciendo && mundo != null && posteEnfrente(mundo)
        orilla = mundo?.plan?.rejilla?.borde(x, z) ?: LugarSonido3d.LEJOS
        eventos(e)
    }

    private fun eventos(e: WorldMapState) {
        val clima = Cielos3d.clima(e)
        hora = e.gameHour; lluvia = clima == Weather.RAIN; niebla = clima == Weather.FOG
        apagon = e.survivalMode && BlackoutRules.active(e.survivalDay)
        zombis = e.globalZombieMode
        sigilo = e.survivalMode && e.survivalSneaking
        fogata = e.survivalMode && e.survivalWarm
        maltratado = e.survivalMode && e.survivalVehicleHealth < COCHE_MALTRATADO
        friendo = e.streetFoodStall?.startsWith("puesto_tacos") == true
        estrellas = e.wantedLevel
        if (estrellas == 0) policias = 0 else if (vuelta++ % CADA_POLICIAS == 0) contarPolicias(e)
        objetivo = e.currentObjective?.id; cumplido = e.objectiveDone; misiones = e.completedMissions.size
        leyendo = e.showClaimedPopupFor != null
        platica = e.storyConvoText != null
    }

    private fun contarPolicias(e: WorldMapState) {
        val l = e.currentLocation ?: return
        val aLon = cos(l.latitude * PI / 180.0)
        policias = 0
        for (i in e.npcs.indices) {
            val n = e.npcs[i]
            if (n.type != NpcType.POLICE_COP) continue
            val dz = (n.location.latitude - l.latitude) * METROS_POR_GRADO; val dx = (n.location.longitude - l.longitude) * METROS_POR_GRADO * aLon
            if (dx * dx + dz * dz < CERCA_POLICIA * CERCA_POLICIA) policias++
        }
    }

    private fun posteEnfrente(m: Mundo3d): Boolean {
        val s = if (velocidad < 0f) -1f else 1f
        return m.plan.bultos.cerca(x + sin(rumbo) * TROMPA * s, z - cos(rumbo) * TROMPA * s, 0.9f)
    }

    private companion object {
        const val CERCA_POLICIA = 35.0
        const val CADA_POLICIAS = 5
        /** Metros del centro del coche a su defensa. */
        const val TROMPA = 2.4f
        /** Salud del coche (de 100) bajo la que su motor suena roto. */
        const val COCHE_MALTRATADO = 30.0
    }
}

/**
 * Decide qué se oye en el mundo 3D. Cada décima de segundo recibe al oyente, su lugar y la escena, y deja listos los canales
 * ([voces]), los sonidos sueltos ([sueltos]) y la música; reproducirlos le toca a cada plataforma. No crea objetos al correr.
 */
class MezclaSonido3d(private val azar: Random = Random.Default) {
    private val variantes = Variantes3d(azar)
    private val ralenti = Voz3d(SonidoMundo3d.MOTOR_SEDAN_VIEJO_RALENTI)
    private val media = Voz3d(SonidoMundo3d.MOTOR_SEDAN_VIEJO_MARCHA_MEDIA)
    private val alta = Voz3d(SonidoMundo3d.MOTOR_SEDAN_VIEJO_MARCHA_ALTA)
    private val fondo = Voz3d(SonidoMundo3d.AMBIENTE_CALLE_TRANQUILA)
    /** Lo que hace ruido a unos pasos: un puesto de comida, una obra, una fogata o la alarma del coche que se acaba de tomar. */
    private val junto = Voz3d(SonidoMundo3d.AMBIENTE_FONDA_PLATOS)
    private val clima = Voz3d(SonidoMundo3d.AMBIENTE_LLUVIA_LIGERA)
    private val sirena = Voz3d(SonidoMundo3d.SIRENA_POLICIA_LEJANA)
    private val helicoptero = Voz3d(SonidoMundo3d.AMBIENTE_HELICOPTERO_LEJANO)
    /** Las llantas contra el suelo o, a toda velocidad, el viento. */
    private val llantas = Voz3d(SonidoMundo3d.LLANTA_ASFALTO)
    private val trafico = Array(ReglasSonido3d.TRAFICO) { Voz3d(SonidoMundo3d.MOTOR_SEDAN_VIEJO_MARCHA_MEDIA) }

    /**
     * Siempre los mismos canales y en el mismo orden: quien reproduce guarda uno por índice. Son [ReglasSonido3d.VOCES]; un bucle nuevo
     * comparte canal con otro que no suene al mismo tiempo.
     */
    val voces: List<Voz3d> = listOf(ralenti, media, alta, fondo, junto, clima, sirena, helicoptero, llantas) + trafico
    /** Vale solo para esta vuelta. */
    val sueltos = Sueltos3d()
    /** La música que toca ahora, con su fuerza (0..1); `null` = ninguna. */
    var musica: MusicaMundo3d? = null
        private set
    var volumenMusica = 1f
        private set
    /** El arranque que se acaba de pedir: quien reproduce contesta cuánto dura con [arranqueDura]. */
    var arranque: SonidoMundo3d? = null
        private set
    private val ultimo = LongArray(SonidoMundo3d.entries.size) { NUNCA }

    /** Coche al que pertenece cada canal del tráfico: lo conserva mientras se oiga, para que no brinque de uno a otro. */
    private val duenios = arrayOfNulls<Actor3d>(ReglasSonido3d.TRAFICO)
    private val familias = Array(ReglasSonido3d.TRAFICO) { FamiliaMotor.SEDAN }
    private val cercanos = arrayOfNulls<Actor3d>(ReglasSonido3d.TRAFICO)
    private val distancias = FloatArray(ReglasSonido3d.TRAFICO)
    private var nCercanos = 0

    /** Falso hasta la primera vuelta: sin un "antes" no hay puertas, choques ni avisos. */
    private var hayAntes = false
    private var ahora = 0L
    private var conducia = false
    private var velAntes = 0f
    private var rumboAntes = 0f
    private var giro = 0f
    private var frenado = 0f
    private var derrapando = 0f
    private var marchaAntes = 0f
    private var iba = false
    private var saltaba = false
    private var estrellasAntes = 0
    private var policiasAntes = 0
    private var horaAntes = 0
    private var objetivoAntes: String? = null
    private var cumplidoAntes = false
    private var misionesAntes = 0
    private var leia = false
    private var tipoAntes = TipoLugar.CALLE
    private var tiempoAntes = -1f
    private var porPuerta = false
    /** El motor propio se oye hasta que acaba de arrancar. */
    private var motorDesde = NUNCA
    private var arrancaEn = 0L
    private var alarmaHasta = NUNCA
    private var proximoPaso = 0L
    private var victoriaDesde = NUNCA
    private var paseoDesde = 0L
    private var estacion = 0

    /** El coche parado más cercano, por si el jugador se sube a él, y los que ya manejó: esos no tienen por qué sonar la alarma. */
    private var parado: String? = null
    private val propios = arrayOfNulls<String>(PROPIOS)
    private var nPropios = 0
    private val caidos = arrayOfNulls<Actor3d>(CAIDOS)
    private var nCaidos = 0
    /** Cuándo toca otra vez cada adorno, y hasta cuándo ninguno: nunca suenan dos. */
    private val ratos = LongArray(Adorno.entries.size)
    private var otroAdorno = 0L
    private var leToca = -1
    /** Cuánto se oyen los adornos: dentro del coche, menos. */
    private var afuera = 1f
    private var volaron = false
    private val ladraron = LongArray(PERROS) { Long.MIN_VALUE }
    private var nLadraron = 0

    /** El coche de la calle más cercano que venía andando y se paró: acelera en neutral o le pita a quien le estorba. */
    private var enAlto: Actor3d? = null
    private var altoDesde = 0L
    private var altoVisto = false
    private var xAntes = 0f
    private var zAntes = 0f
    private var enTope = false
    private var enColadera = false
    private var enCalle = false
    private var proximoBache = 0L
    private var proximaLimpiada = 0L
    /** Metros a los músicos que andan entre la gente. */
    private var mariachi = LugarSonido3d.LEJOS
    private var danzante = LugarSonido3d.LEJOS
    private var organillero = LugarSonido3d.LEJOS
    private var zombi: Actor3d? = null
    private var dZombi = LugarSonido3d.LEJOS
    private var zombisHasta = NUNCA
    private var fuerzaPlaza = 0f
    private var mejorPlaza = 0f
    /** Las persecuciones se turnan dos temas. Cambia al empezar cada una: la que acaba con el jugador muerto nunca llega a terminar. */
    private var otraPersecucion = true

    /** Todo callado y sin memoria de lo anterior: al volver no suena una puerta ni un choque de hace rato. */
    fun silencio() {
        for (i in voces.indices) voces[i].callar()
        duenios.fill(null); cercanos.fill(null); caidos.fill(null); ratos.fill(0L)
        sueltos.vaciar()
        musica = null; parado = null; arranque = null
        alarmaHasta = NUNCA; motorDesde = NUNCA; victoriaDesde = NUNCA; zombisHasta = NUNCA
        enAlto = null; zombi = null; otroAdorno = 0L
        hayAntes = false
    }

    /** Con el mundo ya callado (ver [ReglasSonido3d.callado]): la puerta por la que se sale y, si se perdió, su música. */
    fun despedida(porUnaPuerta: Boolean, derrota: Boolean) {
        sueltos.vaciar()
        if (porUnaPuerta && !porPuerta) sueltos.agregar(SonidoMundo3d.PUERTA_METALICA_ABRIR, 1f)
        porPuerta = porPuerta || porUnaPuerta
        musica = if (derrota) MusicaMundo3d.TEMA_DERROTA else null
        volumenMusica = 1f
    }

    fun actualizar(o: Oyente3d, lugar: LugarSonido3d, actores: List<Actor3d>, ahoraMs: Long, dt: Float) {
        ahora = ahoraMs
        sueltos.vaciar()
        if (!hayAntes) empezar(o, lugar)
        val k = suavizado(dt, SUAVE)
        subirYBajar(o)
        motor(o, k)
        rodar(o, lugar, k)
        trafico(o, actores, k)
        fondos(o, lugar, dt)
        policia(o, actores, k, dt)
        golpes(o, lugar, dt)
        suelo(o, lugar)
        aPie(o, lugar, dt)
        caidas(o, lugar, actores)
        gente(o, lugar, actores)
        deRatoEnRato(o, lugar)
        avisos(o, lugar)
        musica(o, lugar)
        hayAntes = true; conducia = o.conduciendo; velAntes = o.velocidad; rumboAntes = o.rumbo; xAntes = o.x; zAntes = o.z
    }

    /** Quien vuelve de un interior cierra la puerta tras de sí. */
    private fun empezar(o: Oyente3d, lugar: LugarSonido3d) {
        if (porPuerta) { porPuerta = false; sueltos.agregar(SonidoMundo3d.PUERTA_METALICA_CERRAR, 0.7f) }
        conducia = o.conduciendo; saltaba = o.saltando; estrellasAntes = o.estrellas; policiasAntes = o.policias; horaAntes = o.hora
        objetivoAntes = o.objetivo; cumplidoAntes = o.cumplido; misionesAntes = o.misiones; leia = o.leyendo; tipoAntes = lugar.tipo
        tiempoAntes = -1f; proximoPaso = 0L; paseoDesde = ahora; marchaAntes = 0f; iba = false
        if (o.conduciendo) sintonizar(o.coche)
    }

    // ── El coche propio ─────────────────────────────────────────────────────
    private fun subirYBajar(o: Oyente3d) {
        if (o.conduciendo == conducia) return
        val f = o.familia
        if (o.conduciendo) {
            puerta(f, 0)
            sueltos.agregar(SonidoMundo3d.CINTURON, 1f, esperaMs = 800)
            sueltos.agregar(f.arranque, 1f, esperaMs = ESPERA_ARRANQUE_MS)
            arranque = f.arranque; arrancaEn = ahora + ESPERA_ARRANQUE_MS
            motorDesde = arrancaEn + ARRANQUE_SIN_MEDIR_MS
            if (o.coche == parado && o.coche !in propios && o.coche.hashCode().mod(CON_ALARMA) == 0) alarmaHasta = ahora + ALARMA_MS
            propios[nPropios++ % PROPIOS] = o.coche
            sintonizar(o.coche)
        } else {
            sueltos.agregar(SonidoMundo3d.FRENO_MANO, 1f)
            sueltos.agregar(f.apagado, 1f, esperaMs = 150)
            puerta(f, 650)
            paseoDesde = ahora
        }
    }

    /** El motor entra encima del final de su arranque, que ya trae al motor acelerando. [ms] = 0 si no se pudo leer. */
    fun arranqueDura(ms: Long) {
        if (arranque != null && ms > 0L) motorDesde = arrancaEn + maxOf(ms - ENCIMA_MS, ms / 3)
        arranque = null
    }

    private fun puerta(f: FamiliaMotor, espera: Int) {
        if (f.pesada) { sueltos.agregar(SonidoMundo3d.PUERTA_CAMION, 1f, esperaMs = espera); return }
        sueltos.agregar(SonidoMundo3d.PUERTA_COCHE_ABRIR, 1f, esperaMs = espera)
        sueltos.agregar(SonidoMundo3d.PUERTA_COCHE_CERRAR, 0.85f, esperaMs = espera + 450)
    }

    private fun motor(o: Oyente3d, k: Float) {
        val f = o.familia; val rpm = ReglasSonido3d.rpm(o.velocidad, f)
        val prendido = o.conduciendo && ahora >= motorDesde
        val m = if (o.conduciendo) ReglasSonido3d.marcha(rpm, f) else 0f
        // El motor roto se oye siempre, encima de sus marchas: toma el canal del ralentí.
        if (o.conduciendo && o.maltratado) {
            val v = if (prendido) maxOf(ReglasSonido3d.volumenBucle(0, m), ROTO_ANDANDO) * MOTOR_PROPIO else 0f
            ralenti.acercar(SonidoMundo3d.MOTOR_DANADO, v, 0f, 1f + 0.3f * ReglasSonido3d.rodada(o.velocidad), k)
        } else bucle(ralenti, f.ralenti, prendido, 0, m, ReglasSonido3d.ritmo(rpm, f.rpmRalenti), 1f, k)
        bucle(media, f.media, prendido, 1, m, ReglasSonido3d.ritmo(rpm, f.rpmMedia), ReglasSonido3d.empuje(o.velocidad), k)
        bucle(alta, f.alta, prendido && f.tieneAlta, 2, m, ReglasSonido3d.ritmo(rpm, f.rpmAlta), ReglasSonido3d.empuje(o.velocidad), k)
        ralenti.lista = o.conduciendo; media.lista = o.conduciendo; alta.lista = o.conduciendo && f.tieneAlta
        if (hayAntes && o.conduciendo && conducia) {
            // Meter reversa es pasar por casi cero: el rebote de un choque brinca de golpe a menos de cero y no cambia nada.
            val cambia = (marchaAntes <= 1f && m > 1f) || (velAntes in 0f..CASI_PARADO && o.velocidad < -0.3f)
            if (cambia) soltar(SonidoMundo3d.CAMBIO_VELOCIDAD, 1f, 2_500L)
            if (abs(o.velocidad) > 4f) iba = true
            if (iba && abs(o.velocidad) < 0.5f) { iba = false; if (f.pesada) soltar(SonidoMundo3d.FRENADO_AIRE, 1f, 3_000L) }
        }
        marchaAntes = m
    }

    private fun bucle(v: Voz3d, s: SonidoMundo3d, prendido: Boolean, cual: Int, marcha: Float, ritmo: Float, fuerza: Float, k: Float) =
        v.acercar(s, if (prendido) ReglasSonido3d.volumenBucle(cual, marcha) * fuerza * MOTOR_PROPIO else 0f, 0f, ritmo, k)

    /** Las llantas contra lo que pisan y, ya muy rápido, el viento. */
    private fun rodar(o: Oyente3d, l: LugarSonido3d, k: Float) {
        if (!o.conduciendo) { llantas.apagar(k); return }
        val v = ReglasSonido3d.rodada(o.velocidad)
        llantas.acercar(ReglasSonido3d.llanta(l.rodado, o.lluvia, o.velocidad, llantas.sonido), if (o.enCabina) v * 0.7f else v, 0f, 0.85f + 0.3f * v, k)
    }

    /** Topes, coladeras, baches y banquetas: suenan al pasarles encima, no por pararse en ellos. */
    private fun suelo(o: Oyente3d, l: LugarSonido3d) {
        val dx = o.x - xAntes; val dz = o.z - zAntes
        if (!hayAntes || !o.conduciendo || !conducia || dx * dx + dz * dz > BRINCO * BRINCO) {
            enTope = false; enColadera = false; enCalle = o.orilla < 0f; proximoBache = 0L
            return
        }
        val v = abs(o.velocidad)
        val tope = pisa(l.topes, l.nTopes, o, ANCHO_TOPE); val coladera = pisa(l.coladeras, l.nColaderas, o, ANCHO_COLADERA)
        if (tope && !enTope && v > 1f) soltar(SonidoMundo3d.TOPE_1, 0.35f + 0.65f * min(1f, v / 10f), 700L)
        if (coladera && !enColadera && v > 3f) soltar(SonidoMundo3d.BACHE_1, 0.3f + 0.5f * min(1f, v / 15f), 900L)
        enTope = tope; enColadera = coladera
        if (!l.bacheada || v < 5f) proximoBache = 0L else if (ahora >= proximoBache) {
            if (proximoBache != 0L) soltar(SonidoMundo3d.BACHE_1, 0.3f + 0.6f * min(1f, v / 15f), 900L)
            proximoBache = ahora + 2_500 + azar.nextInt(7_000)
        }
        // En parques y campus los andadores no tienen banqueta que subir.
        if (if (enCalle) o.orilla > AL_RAS else o.orilla < -AL_RAS) {
            enCalle = !enCalle
            if (v > 2f && (l.tipo == TipoLugar.CALLE || l.tipo == TipoLugar.AVENIDA)) soltar(SonidoMundo3d.BANQUETA_SUBIR_1, 0.4f + 0.6f * min(1f, v / 10f), 600L)
        }
    }

    /** ¿El coche pasó a menos de [ancho] metros de alguno de estos puntos desde la vuelta anterior? */
    private fun pisa(puntos: FloatArray, n: Int, o: Oyente3d, ancho: Float): Boolean {
        for (i in 0 until n) if (distancia2Segmento(puntos[i * 2], puntos[i * 2 + 1], xAntes, zAntes, o.x, o.z) < ancho * ancho) return true
        return false
    }

    // ── Tráfico ─────────────────────────────────────────────────────────────
    private fun trafico(o: Oyente3d, actores: List<Actor3d>, k: Float) {
        elegir(o, actores)
        for (i in trafico.indices) {
            val a = duenios[i] ?: continue
            if (esCercano(a)) { oir(i, a, o, k); continue }
            trafico[i].apagar(k)
            if (!trafico[i].suena) { trafico[i].callar(); duenios[i] = null }
        }
        for (i in 0 until nCercanos) {
            val a = cercanos[i] ?: continue
            if (duenios.indexOf(a) >= 0) continue
            // Sin canal libre espera a que se apague el que ya se va: tarda medio segundo.
            val libre = duenios.indexOf(null)
            if (libre < 0) break
            duenios[libre] = a; familias[libre] = FamiliaMotor.de(a.modelo)
            oir(libre, a, o, k)
        }
    }

    /** Los coches en marcha más cercanos. Quien ya suena lleva ventaja, para que dos coches parejos no se roben el canal. */
    private fun elegir(o: Oyente3d, actores: List<Actor3d>) {
        nCercanos = 0
        var dParado = ALCANCE_SUBIR
        if (!o.conduciendo) parado = null
        altoVisto = false
        for (i in actores.indices) {
            val a = actores[i]
            if (a.clase != ClaseActor.COCHE) continue
            var d = distancia(a, o)
            if (abs(a.velocidad) < ReglasSonido3d.ANDANDO) {
                if (!o.conduciendo && d < dParado) { dParado = d; parado = a.id }
                seDetuvo(a, d, o)
                continue
            }
            if (d >= ReglasSonido3d.ALCANCE) continue
            if (duenios.indexOf(a) >= 0) d *= VENTAJA
            if (nCercanos == cercanos.size && d >= distancias[nCercanos - 1]) continue
            var p = if (nCercanos < cercanos.size) nCercanos++ else nCercanos - 1
            while (p > 0 && distancias[p - 1] > d) { cercanos[p] = cercanos[p - 1]; distancias[p] = distancias[p - 1]; p-- }
            cercanos[p] = a; distancias[p] = d
        }
        if (!altoVisto) enAlto = null
        estorba(o)
    }

    /** El de atrás pita si el jugador lleva tres segundos atravesado en la calle. */
    private fun estorba(o: Oyente3d) {
        val a = enAlto ?: return
        if (ahora - altoDesde < PACIENCIA_MS || o.orilla >= 0f || abs(o.velocidad) > 1f || o.aPie > ANDA) return
        val dx = o.x - a.x; val dz = o.z - a.z
        val delante = dx * sin(a.rumbo) - dz * cos(a.rumbo); val aUnLado = dx * cos(a.rumbo) + dz * sin(a.rumbo)
        if (delante !in 0f..ESTORBA || abs(aUnLado) > 2.5f) return
        soltar(SonidoMundo3d.CLAXON_LARGO_1, 1f - delante / ALCANCE_CLAXON, 9_000L, ReglasSonido3d.lado(-dx, -dz, distancia(a, o), o.yaw))
    }

    /** Uno que se venía oyendo y se paró; si es camión o pesero, suelta el aire de los frenos. */
    private fun seDetuvo(a: Actor3d, d: Float, o: Oyente3d) {
        if (a === enAlto) altoVisto = true
        val i = duenios.indexOf(a)
        if (i < 0 || !trafico[i].suena) return
        val otro = enAlto
        if (a !== otro && (otro == null || d < distancia(otro, o))) { enAlto = a; altoDesde = ahora; altoVisto = true }
        if (!familias[i].pesada) return
        soltar(SonidoMundo3d.FRENADO_AIRE, ReglasSonido3d.volumenPorDistancia(d), 3_000L, ReglasSonido3d.lado(a.x - o.x, a.z - o.z, d, o.yaw))
    }

    private fun esCercano(a: Actor3d): Boolean {
        for (i in 0 until nCercanos) if (cercanos[i] === a) return true
        return false
    }

    private fun oir(i: Int, a: Actor3d, o: Oyente3d, k: Float) {
        val f = familias[i]
        val d = distancia(a, o); val rapidez = min(1f, abs(a.velocidad) / RAPIDO)
        // Cada coche un poco más grave o más agudo: tres motores idénticos sonarían a uno solo.
        val afinado = 0.92f + (a.id.hashCode() and 15) * 0.011f
        trafico[i].acercar(
            f.media, ReglasSonido3d.volumenPorDistancia(d) * (0.35f + 0.35f * rapidez), ReglasSonido3d.lado(a.x - o.x, a.z - o.z, d, o.yaw),
            (ReglasSonido3d.ritmo(ReglasSonido3d.rpm(a.velocidad, f), f.rpmMedia) * afinado).coerceIn(0.5f, 2f), k,
        )
    }

    private fun distancia(a: Actor3d, o: Oyente3d): Float { val dx = a.x - o.x; val dz = a.z - o.z; return sqrt(dx * dx + dz * dz) }

    // ── Fondos ──────────────────────────────────────────────────────────────
    private fun fondos(o: Oyente3d, l: LugarSonido3d, dt: Float) {
        val k = suavizado(dt, SUAVE_FONDO); val noche = ReglasSonido3d.deNoche(o.hora)
        afuera = if (o.conduciendo) CALLE_EN_COCHE else 1f
        fondo.acercar(ReglasSonido3d.fondo(o, l, fondo.sonido), if (o.enCabina) 1f else afuera, 0f, 1f, k)
        // Los trabajadores de la obra descansan de noche; los puestos, de madrugada y cuando no hay luz.
        val obra = if (noche) 0f else cerca(l.obra, ALCANCE_OBRA)
        val comida = if (!abierto(o)) 0f else cerca(l.comida, if (l.puesto === SonidoMundo3d.AMBIENTE_MERCADO) ALCANCE_MERCADO else ALCANCE_COMIDA)
        // La alarma toma ese canal: lo taparía de todos modos, dura unos segundos y el coche ya se va de ahí.
        val conAlarma = ahora < alarmaHasta
        val cual = when {
            conAlarma -> SonidoMundo3d.ALARMA_COCHE
            o.fogata -> SonidoMundo3d.FUEGO
            obra > comida -> SonidoMundo3d.AMBIENTE_CONSTRUCCION
            o.friendo && l.comida < ALCANCE_FRITURA -> SonidoMundo3d.PUESTO_FRITURA
            else -> l.puesto
        }
        val deGolpe = conAlarma || junto.sonido === SonidoMundo3d.ALARMA_COCHE
        junto.acercar(cual, if (conAlarma) 1f else if (o.fogata) afuera else maxOf(obra, comida) * afuera, 0f, 1f, if (deGolpe) suavizado(dt, SUAVE) else k)
        val lluvia = if (bajoTecho(o, l)) SonidoMundo3d.AMBIENTE_LLUVIA_SOBRE_LAMINA else lluviaDe(o.hora)
        clima.acercar(lluvia, if (o.lluvia && !o.enCabina) afuera else 0f, 0f, 1f, k)
        if (!o.lluvia || !o.enCabina) proximaLimpiada = 0L else if (ahora >= proximaLimpiada) {
            proximaLimpiada = ahora + LIMPIADA_MS
            sueltos.agregar(SonidoMundo3d.LIMPIAPARABRISAS, 1f, deAdorno = true)
        }
    }

    private fun abierto(o: Oyente3d) = !o.apagon && ReglasSonido3d.puestosAbiertos(o.hora)
    /** Junto a un puesto o bajo un parabús. El segundo número es para salir: sin él, en la orilla iría y vendría. */
    private fun bajoTecho(o: Oyente3d, l: LugarSonido3d) = !o.conduciendo && l.techo < if (clima.sonido === SonidoMundo3d.AMBIENTE_LLUVIA_SOBRE_LAMINA) 4f else 3f

    private fun cerca(metros: Float, alcance: Float): Float { val f = 1f - (metros / alcance).coerceIn(0f, 1f); return min(1f, f * 1.6f) }

    // ── Policía ─────────────────────────────────────────────────────────────
    private fun policia(o: Oyente3d, actores: List<Actor3d>, k: Float, dt: Float) {
        var patrulla: Actor3d? = null; var d = ALCANCE_SIRENA
        for (i in actores.indices) {
            val a = actores[i]
            if (!a.torreta) continue
            val m = distancia(a, o)
            if (m < d) { d = m; patrulla = a }
        }
        if (patrulla == null) sirena.apagar(k) else {
            val eraCercana = sirena.sonido === SonidoMundo3d.SIRENA_POLICIA_CERCANA
            val cercana = d < if (eraCercana) SIRENA_CERCA + 8f else SIRENA_CERCA
            val s = if (cercana) SonidoMundo3d.SIRENA_POLICIA_CERCANA else SonidoMundo3d.SIRENA_POLICIA_LEJANA
            sirena.acercar(s, if (cercana) 1f - 0.5f * d / SIRENA_CERCA.coerceAtLeast(d) else 1f - d / ALCANCE_SIRENA, ReglasSonido3d.lado(patrulla.x - o.x, patrulla.z - o.z, d, o.yaw), 1f, k)
        }
        helicoptero.acercar(SonidoMundo3d.AMBIENTE_HELICOPTERO_LEJANO, if (o.estrellas >= 5) 1f else 0f, 0f, 1f, suavizado(dt, SUAVE_FONDO))
        if (o.estrellas >= 4 && estrellasAntes < 4) soltar(SonidoMundo3d.HELICOPTERO_PASA, 1f, 20_000L, unLado())
        if (o.estrellas > 0 && estrellasAntes == 0) otraPersecucion = !otraPersecucion
        if (o.estrellas > estrellasAntes) soltar(SonidoMundo3d.SUBE_NIVEL_BUSQUEDA, 1f, 500L, cual = ReglasSonido3d.sonidoDeEstrellas(o.estrellas))
        if (o.estrellas < estrellasAntes) soltar(SonidoMundo3d.BAJA_NIVEL_BUSQUEDA, 1f, 500L)
        if (o.estrellas > 0 && o.policias > 0 && policiasAntes == 0) soltar(SonidoMundo3d.SILBATO_POLICIA, 1f, 12_000L)
        estrellasAntes = o.estrellas; policiasAntes = o.policias
    }

    // ── Choques y derrapes ──────────────────────────────────────────────────
    private fun golpes(o: Oyente3d, l: LugarSonido3d, dt: Float) {
        if (!hayAntes || !o.conduciendo || !conducia || dt <= 0f) { giro = 0f; frenado = 0f; derrapando = 0f; return }
        val choque = ReglasSonido3d.choque(velAntes, o.velocidad, dt)
        if (choque > 0f) { giro = 0f; frenado = 0f; derrapando = 0f; chocar(choque, o.contraPoste); return }
        // Entre dos revisiones caben de dos a cuatro pasos del juego: sin suavizar, el giro y el freno saldrían a brincos.
        val k = suavizado(dt, SUAVE)
        giro += (normalizarAngulo(o.rumbo - rumboAntes) / dt - giro) * k
        frenado += ((abs(velAntes) - abs(o.velocidad)) / dt - frenado) * k
        val fuerza = ReglasSonido3d.derrape(o.velocidad, giro, frenado)
        derrapando = if (fuerza > 0f) derrapando + dt else 0f
        when {
            derrapando < ReglasSonido3d.DERRAPE_SOSTENIDO -> Unit
            l.rodado.suelto -> soltar(SonidoMundo3d.DERRAPE_TIERRA, fuerza, 1_000L)
            derrapando > DERRAPE_LARGO -> soltar(SonidoMundo3d.DERRAPE_LARGO, fuerza, 1_700L)
            derrapando < DERRAPE_LARGO / 2f + ReglasSonido3d.DERRAPE_SOSTENIDO / 2f -> soltar(SonidoMundo3d.DERRAPE_CORTO, fuerza, 900L)
        }
    }

    private fun chocar(fuerza: Float, contraPoste: Boolean) {
        val s = ReglasSonido3d.sonidoDeChoque(fuerza)
        // El golpazo es siempre el mismo; los demás cambian si fue contra un poste o un árbol.
        if (!soltar(if (contraPoste && s !== SonidoMundo3d.CHOQUE) SonidoMundo3d.CHOQUE_CONTRA_POSTE else s, fuerza, 850L)) return
        if (s === SonidoMundo3d.CHOQUE) {
            sueltos.agregar(variantes.otra(SonidoMundo3d.VIDRIO_ROTO), 1f, esperaMs = 70)
            // Llega al final: si ya no hay canal se queda callada, en vez de cortar el choque que la tiró.
            sueltos.agregar(SonidoMundo3d.DEFENSA_CAE, 1f, esperaMs = 300, deAdorno = true)
        } else if (s !== SonidoMundo3d.CHOQUE_LEVE) sueltos.agregar(SonidoMundo3d.FARO_ROTO, 1f, esperaMs = 50)
    }

    /** Lo que el coche acaba de mandar a volar. [tiempo] es el reloj de la escena: solo cuenta lo que salió desde la vuelta pasada. */
    fun tumbado(restos: List<Resto3d>, tiempo: Float) {
        val desde = if (tiempoAntes < 0f) 0f else tiempo - tiempoAntes
        tiempoAntes = tiempo
        if (!hayAntes || desde <= 0f) return
        for (i in restos.indices) if (restos[i].edad <= desde + 0.001f) soltar(alCaer(restos[i].modelo) ?: continue, 1f, 250L)
    }

    private fun alCaer(modelo: String): SonidoMundo3d? = when {
        modelo.startsWith("puesto_") || modelo.startsWith("carrito_") -> SonidoMundo3d.PUESTO_CAE_1
        modelo == "cono" -> SonidoMundo3d.ATROPELLO_CONO_1
        modelo == "macetas_geranio" -> SonidoMundo3d.MACETA_ROMPE_1
        modelo in CAJAS -> SonidoMundo3d.CAJA_CARTON_1
        modelo in MOTOS -> SonidoMundo3d.CHOQUE_MOTO_1
        modelo in BOTES -> SonidoMundo3d.BOTE_BASURA
        modelo in BOLSAS -> SonidoMundo3d.BOLSA_PLASTICO
        modelo in LIGEROS -> null
        else -> SonidoMundo3d.CHOQUE_CONTRA_LAMINA
    }

    // ── A pie ───────────────────────────────────────────────────────────────
    private fun aPie(o: Oyente3d, l: LugarSonido3d, dt: Float) {
        if (hayAntes && !o.conduciendo) {
            if (o.saltando && !saltaba) sueltos.agregar(SonidoMundo3d.SALTO, 1f)
            if (!o.saltando && saltaba && !conducia) sueltos.agregar(variantes.otra(SonidoMundo3d.ATERRIZAJE), 0.8f)
        }
        saltaba = o.saltando
        if (o.aPie < ANDA) { proximoPaso = 0L; return }
        val piso = if (o.lluvia) Piso3d.AGUA else l.piso
        val corre = o.aPie > CORRE
        val cada = ReglasSonido3d.entrePasos(o.aPie)
        // Se agendan los pasos que caen antes de la próxima vuelta: si no, el compás iría a brincos de una décima.
        if (proximoPaso < ahora - cada) proximoPaso = ahora + cada / 3
        val hasta = ahora + (dt * 1000f).toLong().coerceIn(80L, 200L)
        while (proximoPaso < hasta) {
            val paso = if (o.lluvia && azar.nextInt(PASOS_POR_CHARCO) == 0) SonidoMundo3d.CHARCO_1 else if (corre) piso.correr else piso.caminar
            sueltos.agregar(variantes.otra(paso), 1f, esperaMs = (proximoPaso - ahora).toInt().coerceAtLeast(0))
            proximoPaso += cada
        }
    }

    /** Alguien cerca acaba de caer: sobre el cofre si lo atropellaron, o al suelo que haya. Los zombis suenan a zombi. */
    private fun caidas(o: Oyente3d, l: LugarSonido3d, actores: List<Actor3d>) {
        for (i in actores.indices) {
            val a = actores[i]
            if (a.pose != Pose3d.CAIDO || a.avance > RECIEN_CAIDO || caidos.indexOf(a) >= 0) continue
            val d = distancia(a, o)
            if (d > ALCANCE_CAIDA) continue
            caidos[nCaidos++ % CAIDOS] = a
            val s = when {
                a.traje?.tipo == NpcType.ZOMBIE -> SonidoMundo3d.ZOMBI_CAE_1
                o.conduciendo && d < EN_EL_COFRE -> SonidoMundo3d.CAIDA_LAMINA_1
                l.piso.suelto -> SonidoMundo3d.CAIDA_PASTO_1
                else -> SonidoMundo3d.CAIDA_CUERPO_1
            }
            if (hayAntes) sueltos.agregar(variantes.otra(s), 1f - d / ALCANCE_CAIDA, ReglasSonido3d.lado(a.x - o.x, a.z - o.z, d, o.yaw))
        }
        for (i in caidos.indices) { val a = caidos[i]; if (a != null && a.pose != Pose3d.CAIDO) caidos[i] = null }
    }

    // ── La ciudad y los avisos ──────────────────────────────────────────────
    private enum class Adorno {
        TRUENO, GOTA, CAMOTES, AFILADOR, ZANATE, AVE, PALOMA, PERRO, AVION, CORTINA, PALETERO, GLOBERO, CUCHILLO, PLANCHA, LICUADORA, CLAXON, RADIO, ACELERON, ARRASTRE,
    }

    private fun deRatoEnRato(o: Oyente3d, l: LugarSonido3d) {
        val noche = ReglasSonido3d.deNoche(o.hora); val verde = l.tipo == TipoLugar.VERDE || l.tipo == TipoLugar.CAMPUS
        // Huyendo de la policía o de los zombis nadie está para pajaritos.
        val calma = o.estrellas == 0 && ahora >= zombisHasta; val dia = calma && !noche
        if (hayAntes && o.hora != horaAntes) campanas(o, l)
        horaAntes = o.hora
        espantar(o, l, calma, dia)
        leToca = elQueMasEspera()
        rato(Adorno.TRUENO, o.lluvia, 20_000, 60_000) { adornar(SonidoMundo3d.TRUENO_1, 0.4f + azar.nextFloat() * 0.5f) }
        rato(Adorno.ARRASTRE, dZombi < ALCANCE_ARRASTRE, 1_500, 5_000, 1_500L) {
            zombi?.let { adornar(SonidoMundo3d.ZOMBI_ARRASTRA_1, 1f - dZombi / ALCANCE_ARRASTRE, haciaDonde(it.x, it.z, o)) }
        }
        // La trae el coche: no se oye de lejos ni se calla porque lo persigan.
        rato(Adorno.RADIO, o.conduciendo && o.familia === FamiliaMotor.PATRULLA, 6_000, 22_000) { sueltos.agregar(variantes.otra(SonidoMundo3d.RADIO_POLICIA_ESTATICA_1), 1f, deAdorno = true) }
        rato(Adorno.GOTA, o.lluvia && bajoTecho(o, l), 1_500, 5_000, 1_500L) { adornar(SonidoMundo3d.LLUVIA_GOTA_1, 1f, unLado()) }
        // Los puestos y quien pregona
        val puesto = calma && abierto(o) && !o.conduciendo
        val tacos = l.puesto === SonidoMundo3d.PUESTO_TACOS_PLANCHA || l.puesto === SonidoMundo3d.PUESTO_TROMPO_PASTOR
        rato(Adorno.CUCHILLO, puesto && tacos && l.comida < ALCANCE_COCINA, 6_000, 20_000) { adornar(SonidoMundo3d.CUCHILLO_TABLA_1, cerca(l.comida, ALCANCE_COCINA)) }
        rato(Adorno.PLANCHA, puesto && tacos && l.comida < ALCANCE_COCINA, 9_000, 26_000) { adornar(SonidoMundo3d.PLANCHA_VOLTEAR_1, cerca(l.comida, ALCANCE_COCINA)) }
        val jugos = l.puesto === SonidoMundo3d.PUESTO_JUGOS
        rato(Adorno.LICUADORA, puesto && jugos && l.comida < ALCANCE_LICUADORA, 10_000, 35_000) { adornar(SonidoMundo3d.LICUADORA, cerca(l.comida, ALCANCE_LICUADORA)) }
        rato(Adorno.CAMOTES, calma && noche && l.camotes < ALCANCE_CAMOTES, 5_000, 40_000) { adornar(SonidoMundo3d.SILBATO_CAMOTES_VAPOR, 1f - l.camotes / ALCANCE_CAMOTES) }
        rato(Adorno.PALETERO, dia && l.paletas < ALCANCE_PREGON, 8_000, 40_000) { adornar(SonidoMundo3d.CAMPANA_PALETERO_1, 1f - l.paletas / ALCANCE_PREGON) }
        rato(Adorno.GLOBERO, dia && l.globero < ALCANCE_PREGON, 12_000, 50_000) { adornar(SonidoMundo3d.SILBATO_GLOBERO, 1f - l.globero / ALCANCE_PREGON) }
        rato(Adorno.AFILADOR, calma && o.hora in 9..17 && l.tipo == TipoLugar.CALLE, 90_000, 300_000) { adornar(SonidoMundo3d.SILBATO_AFILADOR, 0.5f, unLado()) }
        rato(Adorno.CORTINA, calma && ReglasSonido3d.tocaCortina(o.hora) && !verde && l.negocio < ALCANCE_CORTINA, 5_000, 40_000) { adornar(SonidoMundo3d.CORTINA_LOCAL_1, 0.5f, unLado()) }
        // Los animales: con lluvia no cantan.
        rato(Adorno.ZANATE, calma && !o.lluvia && o.hora in 17..19 && verde, 8_000, 30_000) { adornar(SonidoMundo3d.ZANATE, 1f, unLado()) }
        rato(Adorno.AVE, dia && !o.lluvia && l.tipo != TipoLugar.AVENIDA, 12_000, 45_000) { adornar(SonidoMundo3d.AVE_CANTO_1, 1f, unLado()) }
        rato(Adorno.PALOMA, dia && !o.lluvia && l.plaza < ALCANCE_PALOMAS, 12_000, 45_000) { adornar(SonidoMundo3d.PALOMA_ARRULLO_1, 1f, unLado()) }
        rato(Adorno.PERRO, calma && noche && l.tipo == TipoLugar.CALLE, 60_000, 240_000) { adornar(SonidoMundo3d.PERRO_LEJANO_1, 1f, unLado()) }
        // La ciudad
        rato(Adorno.AVION, calma, 180_000, 480_000) { adornar(SonidoMundo3d.AVION_PASA, 1f, unLado()) }
        rato(Adorno.CLAXON, dia && l.tipo == TipoLugar.AVENIDA, 10_000, 45_000) { adornar(SonidoMundo3d.CLAXON_LEJANO_1, 1f, unLado()) }
        // Un coche casi nunca espera más de doce segundos: con más demora nadie los oiría.
        val a = enAlto
        val metros = if (a == null) LugarSonido3d.LEJOS else distancia(a, o)
        rato(Adorno.ACELERON, calma && metros < ALCANCE_ACELERON, 3_000, 12_000) {
            if (a != null) adornar(SonidoMundo3d.ACELERONES_1, 1f - metros / ALCANCE_ACELERON, haciaDonde(a.x, a.z, o))
        }
    }

    private fun campanas(o: Oyente3d, l: LugarSonido3d) {
        if (l.tipo == TipoLugar.CAMPUS && ReglasSonido3d.tocaEscuela(o.hora)) sueltos.agregar(SonidoMundo3d.CAMPANA_ESCOLAR, 1f)
        else if (ReglasSonido3d.tocaIglesia(o.hora)) sueltos.agregar(SonidoMundo3d.CAMPANA_IGLESIA, 0.5f, unLado())
        else return
        otroAdorno = ahora + ReglasSonido3d.ENTRE_ADORNOS_MS
    }

    /** Lo que provoca el jugador al pasar: las palomas de la plaza alzan el vuelo y el perro de cada casa le ladra una vez. */
    private fun espantar(o: Oyente3d, l: LugarSonido3d, calma: Boolean, dia: Boolean) {
        if (l.plaza > ALCANCE_PALOMAS) volaron = false
        if (ahora < otroAdorno) return
        if (dia && !volaron && o.aPie > CORRE && l.plaza < ALCANCE_VUELO) {
            volaron = true; otroAdorno = ahora + ReglasSonido3d.ENTRE_ADORNOS_MS
            adornar(SonidoMundo3d.PALOMA_VUELO_1, 1f, unLado())
        } else if (calma && l.perro < LugarSonido3d.LEJOS && l.perroCasa !in ladraron) {
            val dx = l.perroX - o.x; val dz = l.perroZ - o.z; val d = sqrt(dx * dx + dz * dz)
            if (d > ALCANCE_LADRIDO) return
            ladraron[nLadraron++ % PERROS] = l.perroCasa; otroAdorno = ahora + ReglasSonido3d.ENTRE_ADORNOS_MS
            adornar(SonidoMundo3d.PERRO_LADRA_1, 1f - 0.5f * d / ALCANCE_LADRIDO, haciaDonde(l.perroX, l.perroZ, o))
        }
    }

    /**
     * Corre [suena] entre [min] y [max] milisegundos después de que empieza a valer, y otra vez mientras siga valiendo. Si acaba de
     * sonar otro adorno espera su turno ([leToca]), y el que sigue espera [aparta] milisegundos a este.
     */
    private inline fun rato(cual: Adorno, vale: Boolean, min: Int, max: Int, aparta: Long = ReglasSonido3d.ENTRE_ADORNOS_MS, suena: () -> Unit) {
        val i = cual.ordinal
        if (!vale) { ratos[i] = 0L; return }
        if (ratos[i] != 0L) {
            if (i != leToca) return
            otroAdorno = ahora + aparta
            suena()
        }
        ratos[i] = ahora + min + azar.nextInt(max - min)
    }

    /** El adorno que lleva más tiempo esperando: donde hay de todo, ninguno se queda sin sonar. -1 = ninguno, o acaba de sonar otro. */
    private fun elQueMasEspera(): Int {
        if (ahora < otroAdorno) return -1
        var cual = -1
        for (i in ratos.indices) if (ratos[i] in 1L..ahora && (cual < 0 || ratos[i] < ratos[cual])) cual = i
        return cual
    }

    private fun adornar(s: SonidoMundo3d, fuerza: Float, lado: Float = 0f) = sueltos.agregar(variantes.otra(s), fuerza * afuera, lado, deAdorno = true)

    private fun haciaDonde(x: Float, z: Float, o: Oyente3d): Float {
        val dx = x - o.x; val dz = z - o.z
        return ReglasSonido3d.lado(dx, dz, sqrt(dx * dx + dz * dz), o.yaw)
    }

    /** Los músicos y los zombis que andan cerca. */
    private fun gente(o: Oyente3d, l: LugarSonido3d, actores: List<Actor3d>) {
        mariachi = LugarSonido3d.LEJOS; danzante = LugarSonido3d.LEJOS; organillero = l.organillo; dZombi = LugarSonido3d.LEJOS; zombi = null
        for (i in actores.indices) {
            val a = actores[i]
            if (a.clase != ClaseActor.PERSONA) continue
            if (a.pose == Pose3d.ZOMBI) {
                val d = distancia(a, o)
                if (d < dZombi) { dZombi = d; zombi = a }
                continue
            }
            when (a.modelo) {
                "mariachi_traje_charro_negro" -> mariachi = min(mariachi, distancia(a, o))
                "danzante_penacho_plumas" -> danzante = min(danzante, distancia(a, o))
                "organillero_uniforme_caqui" -> organillero = min(organillero, distancia(a, o))
            }
        }
        if (dZombi < ZOMBIS_CERCA) zombisHasta = ahora + SUSTO_MS
    }

    private fun unLado(): Float = azar.nextFloat() * 1.4f - 0.7f

    private fun avisos(o: Oyente3d, l: LugarSonido3d) {
        if (hayAntes) {
            if (o.leyendo && !leia) sueltos.agregar(SonidoMundo3d.PAPEL, 1f)
            if (l.tipo == TipoLugar.CAMPUS && tipoAntes != TipoLugar.CAMPUS && !l.aparecio && !o.conduciendo) soltar(SonidoMundo3d.REJA_OXIDADA, 1f, 30_000L)
            if (o.objetivo != objetivoAntes && o.objetivo != null) objetivoNuevo(o.objetivo)
            if (o.misiones > misionesAntes) victoriaDesde = ahora + JINGLE_MS
        }
        leia = o.leyendo; tipoAntes = l.tipo; objetivoAntes = o.objetivo; cumplidoAntes = o.cumplido; misionesAntes = o.misiones
    }

    /** El final de una misión ya trae su propia fanfarria; aquí solo suenan la misión que empieza y los objetivos de en medio. */
    private fun objetivoNuevo(id: String?) {
        if (MissionCatalog.missionIdForObjective(id) != MissionCatalog.missionIdForObjective(objetivoAntes)) { sueltos.agregar(SonidoMundo3d.MISION_NUEVA, 1f); return }
        if (!cumplidoAntes) sueltos.agregar(SonidoMundo3d.OBJETIVO_CUMPLIDO, 1f)
        sueltos.agregar(SonidoMundo3d.NOTIFICACION_CELULAR, 1f, esperaMs = 1_000)
    }

    // ── Música ──────────────────────────────────────────────────────────────
    /** La música de victoria ya se tocó completa, dure lo que dure: vuelve la que toque. */
    fun acaboVictoria() { if (musica == MusicaMundo3d.TEMA_VICTORIA) victoriaDesde = NUNCA }

    private fun sintonizar(coche: String) { estacion = coche.hashCode().mod(MusicaMundo3d.RADIO.size) }

    private fun musica(o: Oyente3d, l: LugarSonido3d) {
        val desdeVictoria = ahora - victoriaDesde
        val plaza = enPlaza(o, l)
        var v = 1f
        musica = when {
            o.estrellas >= 4 -> MusicaMundo3d.TEMA_PERSECUCION_INTENSA
            o.estrellas > 0 -> if (otraPersecucion) MusicaMundo3d.TEMA_PERSECUCION_2 else MusicaMundo3d.TEMA_PERSECUCION
            victoriaDesde != NUNCA && desdeVictoria < 0L -> null
            victoriaDesde != NUNCA && desdeVictoria < TOPE_VICTORIA_MS -> MusicaMundo3d.TEMA_VICTORIA
            ahora < zombisHasta -> MusicaMundo3d.TEMA_ZOMBIS
            o.conduciendo -> {
                v = if (o.enCabina) 0.8f else 0.5f
                if (ahora < motorDesde || o.familia === FamiliaMotor.PATRULLA) null
                else MusicaMundo3d.RADIO[(estacion + (ahora / CAMBIA_ESTACION_MS).toInt()).mod(MusicaMundo3d.RADIO.size)]
            }
            o.sigilo -> MusicaMundo3d.TEMA_SIGILO
            plaza != null -> { v = fuerzaPlaza; plaza }
            // A pie la música va y viene: si no parara, cansaría.
            (ahora - paseoDesde) % PASEO_MS < PASEO_CON_MUSICA_MS -> dePaseo(o, l)
            else -> null
        }
        volumenMusica = if (o.platica) v * 0.35f else v
    }

    private fun dePaseo(o: Oyente3d, l: LugarSonido3d): MusicaMundo3d {
        val noche = ReglasSonido3d.deNoche(o.hora)
        return when {
            noche && o.apagon -> MusicaMundo3d.TEMA_APAGON
            o.lluvia -> MusicaMundo3d.TEMA_EXPLORACION_LLUVIA
            noche -> MusicaMundo3d.TEMA_EXPLORACION_NOCHE
            l.tipo == TipoLugar.CAMPUS -> MusicaMundo3d.TEMA_CAMPUS
            else -> MusicaMundo3d.TEMA_EXPLORACION_DIA
        }
    }

    /** La música en vivo que se oye más en la plaza, con su volumen en [fuerzaPlaza]; `null` = ninguna. */
    private fun enPlaza(o: Oyente3d, l: LugarSonido3d): MusicaMundo3d? {
        fuerzaPlaza = 0f; mejorPlaza = 0f
        var gana: MusicaMundo3d? = null
        // Sin luz no hay bocinas.
        if (o.hora in 10..22 && !o.apagon) gana = compite(MusicaMundo3d.PLAZA_SONIDERO, l.bafles, ALCANCE_SONIDERO, gana)
        if (ReglasSonido3d.puestosAbiertos(o.hora)) gana = compite(MusicaMundo3d.PLAZA_ORGANILLERO, organillero, ALCANCE_MUSICOS, gana)
        if (l.plaza < DE_LA_PLAZA) {
            gana = compite(MusicaMundo3d.PLAZA_MARIACHI, mariachi, ALCANCE_MUSICOS, gana)
            gana = compite(MusicaMundo3d.PLAZA_DANZANTE, danzante, ALCANCE_MUSICOS, gana)
        }
        return gana
    }

    /** Gana quien esté más adentro de su alcance. La que ya toca lleva ventaja: entre dos músicos parejos no se cambia a cada paso. */
    private fun compite(m: MusicaMundo3d, metros: Float, alcance: Float, gana: MusicaMundo3d?): MusicaMundo3d? {
        val suya = (1f - metros / alcance) * if (m === musica) LA_QUE_TOCA else 1f
        if (suya <= mejorPlaza) return gana
        mejorPlaza = suya; fuerzaPlaza = cerca(metros, alcance)
        return m
    }

    /** Una variante de la familia que empieza en [s], al azar si no se dice [cual]. Falso si esa familia sonó hace menos de [descansoMs]. */
    private fun soltar(s: SonidoMundo3d, fuerza: Float, descansoMs: Long, lado: Float = 0f, cual: SonidoMundo3d? = null): Boolean {
        if (ahora - ultimo[s.ordinal] < descansoMs) return false
        ultimo[s.ordinal] = ahora
        sueltos.agregar(cual ?: variantes.otra(s), fuerza, lado)
        return true
    }

    companion object {
        private const val NUNCA = Long.MIN_VALUE / 2
        /** Segundos que tarda un canal en llegar a su nuevo volumen o ritmo. */
        private const val SUAVE = 0.12f
        private const val SUAVE_FONDO = 0.5f
        private const val MOTOR_PROPIO = 0.8f
        /** Dentro del coche la calle se oye menos. */
        private const val CALLE_EN_COCHE = 0.5f
        private const val VENTAJA = 0.75f
        /** A esta velocidad (m/s) un coche de la calle ya suena a todo su volumen. */
        private const val RAPIDO = 12f
        private const val ANDA = 0.4f
        /** Desde aquí se le ve correr (`Animacion3d.andar`): quien trota ya pisa como quien corre. */
        private const val CORRE = 2.4f
        private const val CASI_PARADO = 2f
        /** Segundos de derrape tras los que rechina largo. */
        private const val DERRAPE_LARGO = 0.6f
        private const val ALCANCE_SUBIR = 20f
        private const val ALCANCE_COMIDA = 16f
        private const val ALCANCE_MERCADO = 20f
        private const val ALCANCE_FRITURA = 8f
        private const val ALCANCE_COCINA = 12f
        private const val ALCANCE_LICUADORA = 14f
        private const val ALCANCE_PREGON = 40f
        private const val ALCANCE_CORTINA = 50f
        private const val ALCANCE_PALOMAS = 30f
        private const val ALCANCE_VUELO = 25f
        private const val ALCANCE_LADRIDO = 12f
        private const val ALCANCE_ACELERON = 30f
        private const val ALCANCE_CLAXON = 35f
        private const val ALCANCE_ARRASTRE = 15f
        private const val ALCANCE_MUSICOS = 25f
        /** Un mariachi que va por la calle no viene tocando: solo cuentan los de alrededor de una plaza. */
        private const val DE_LA_PLAZA = 60f
        private const val LA_QUE_TOCA = 1.2f
        /** A esta distancia un zombi ya asusta, y el susto dura esto después de perderlo. */
        private const val ZOMBIS_CERCA = 30f
        private const val SUSTO_MS = 8_000L
        private const val ALCANCE_OBRA = 24f
        private const val ALCANCE_CAMOTES = 60f
        private const val ALCANCE_SONIDERO = 45f
        private const val ALCANCE_SIRENA = 140f
        private const val ALCANCE_CAIDA = 30f
        private const val SIRENA_CERCA = 25f
        /** Parte de la caída (0..1) en la que se cuenta como recién caído. */
        private const val RECIEN_CAIDO = 0.5f
        private const val CAIDOS = 8
        private const val PROPIOS = 8
        private const val PERROS = 8
        /** Metros a los que alguien recién atropellado cae sobre el coche, y cada cuántos pasos con lluvia se pisa un charco. */
        private const val EN_EL_COFRE = 4f
        private const val PASOS_POR_CHARCO = 6
        private const val LIMPIADA_MS = 1_700L
        /** Lo que espera el de atrás antes de pitar y hasta dónde se le estorba. */
        private const val PACIENCIA_MS = 3_000L
        private const val ESTORBA = 12f
        /** Metros del centro del coche a un tope (hay uno cada tres a lo ancho de la calle) o a una coladera para pisarlos. */
        private const val ANCHO_TOPE = 1.7f
        private const val ANCHO_COLADERA = 1f
        /** Más de esto entre dos vueltas no fue rodando. */
        private const val BRINCO = 12f
        private const val AL_RAS = 0.4f
        private const val ROTO_ANDANDO = 0.55f
        private const val ALARMA_MS = 8_000L
        /** Uno de cada tantos coches ajenos trae alarma. */
        private const val CON_ALARMA = 3
        /** De que se sube al coche a que gira la llave; lo que se espera al motor si no se sabe cuánto dura su arranque, y cuánto se enciman. */
        private const val ESPERA_ARRANQUE_MS = 1_000
        private const val ARRANQUE_SIN_MEDIR_MS = 900L
        private const val ENCIMA_MS = 600L
        /** Lo que se le deja a la fanfarria de misión cumplida antes de su música, y lo más que se espera a que esta acabe. */
        private const val JINGLE_MS = 3_500L
        private const val TOPE_VICTORIA_MS = 60_000L
        private const val CAMBIA_ESTACION_MS = 150_000L
        private const val PASEO_MS = 200_000L
        private const val PASEO_CON_MUSICA_MS = 80_000L

        private val BOTES = setOf("bote_basura", "bote_gris", "bote_naranja", "contenedor_reciclaje")
        private val BOLSAS = setOf("bolsas_basura", "bulto_basura")
        private val CAJAS = setOf("cajas_carton", "huacales", "huacales_vacios")
        private val MOTOS = setOf("moto", "bici", "triciclo")
        private val LIGEROS = setOf("sombrilla", "globero", "costales", "mesa_plastico", "organillo")

        /** De noche es tormenta; de día arrecia unas horas sí y otras no. */
        fun lluviaDe(hora: Int): SonidoMundo3d = when {
            ReglasSonido3d.deNoche(hora) -> SonidoMundo3d.AMBIENTE_TORMENTA
            hora % 5 < 2 -> SonidoMundo3d.AMBIENTE_LLUVIA_FUERTE
            else -> SonidoMundo3d.AMBIENTE_LLUVIA_LIGERA
        }
    }
}
