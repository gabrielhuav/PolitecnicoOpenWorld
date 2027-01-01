package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.concurrent.Volatile
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan

/** Las tres cámaras del mundo 3D. Se guarda por nombre: los valores nuevos van AL FINAL. */
enum class Vista3d {
    /** Detrás del personaje o del coche. */
    TERCERA,
    /** A la altura de los ojos. */
    PRIMERA,
    /** Desde arriba e inclinada, como GTA Chinatown Wars. */
    CHINATOWN;

    fun siguiente(): Vista3d = entries[(ordinal + 1) % entries.size]
}

/** Lo que la cámara sigue en este cuadro. Se reutiliza para no crear basura. */
class Seguido3d {
    var x = 0f; var y = 0f; var z = 0f
    /** Hacia dónde mira el personaje o el coche. */
    var rumbo = 0f
    var velocidad = 0f
    var conduciendo = false
    /** Altura de los ojos y posición del asiento (adelante, derecha) cuando va en coche. */
    var ojos = 1.62f
    var asientoAdelante = 0f; var asientoDerecha = 0f
    var alto = 1.75f
}

/** Lo que tapa la vista. Es una interfaz y no una función suelta para no crear un objeto por cada número en cada cuadro. */
fun interface Obstaculos3d {
    /** Fracción libre (0..1) del segmento a-b antes de tocar una pared. */
    fun libre(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float): Float
}

/**
 * Cámara del mundo 3D. [yaw] = hacia dónde mira (0 = norte, + este) y [pitch] = arriba/abajo; los controles de movimiento
 * leen [yaw] desde otro hilo para que "adelante" sea siempre hacia donde se ve.
 */
class Camara3d {
    @Volatile var vista: Vista3d = Vista3d.TERCERA
    @Volatile var yaw: Float = 0f
        private set
    var pitch = PITCH_TERCERA
        private set
    var x = 0f; var y = 0f; var z = 0f
        private set
    /** Campo de visión vertical (radianes), ya corregido para pantallas en vertical. */
    var fov = 0.9f
        private set
    private var pitchLibre = 0f
    private var distancia = 4f
    /** Tercera persona: inclinación sin contar lo que una pared obliga a subir, y cuánto sube por ella (radianes). */
    private var cabeceo = PITCH_TERCERA
    private var alza = 0f
    private var hombro = 0f
    private var desdePared = 10f
    /** Resultado de [buscarLugar]. */
    private var alzaMeta = 0f; private var distanciaMeta = 4f

    // El rayo con el que se busca lugar: de dónde sale, hacia dónde va por cada metro, qué dirección es "a la derecha" y
    // cuántos metros de rayo son uno sobre el piso.
    private var ejeX = 0f; private var ejeY = 0f; private var ejeZ = 0f; private var piso = 0f
    private var atrasX = 0f; private var atrasY = 0f; private var atrasZ = 1f
    private var ladoX = 1f; private var ladoZ = 0f; private var porMetro = 1f
    /** Metros que hay a cada lado de lo que se sigue; negativo = falta medirlo en este cuadro. */
    private var izquierda = -1f; private var derecha = -1f

    /** Encerrada sin lugar ni por arriba, la cámara quedó contra el cuerpo: dibujarlo solo taparía la pantalla. */
    val encima: Boolean get() = vista == Vista3d.TERCERA && distancia < ENCIMA
    private var desdeToque = 10f
    private var iniciada = false
    @Volatile private var golpe = 0f
    private var reloj = 0f

    /** Sacude la imagen (choque, golpe): [fuerza] 1 = choque fuerte. */
    fun sacudir(fuerza: Float) { golpe = max(golpe, fuerza.coerceIn(0f, 1.5f)) }

    /** ¿Queda (x, z) dentro de lo que se ve, a menos de [hasta] metros? Aproximado y con margen: sirve para no aparecer gente a la vista. */
    fun veria(px: Float, pz: Float, hasta: Float): Boolean {
        val dx = px - x; val dz = pz - z
        val d2 = dx * dx + dz * dz
        if (d2 > hasta * hasta) return false
        if (d2 < 100f) return true
        val adelante = dx * sin(yaw) - dz * cos(yaw)
        return adelante > 0f && adelante * adelante > d2 * 0.25f
    }

    /** Cambia de cámara conservando hacia dónde se mira. */
    fun cambiarVista(v: Vista3d) { vista = v; pitchLibre = 0f; iniciada = false }

    fun mirarA(rumbo: Float) { yaw = normalizarAngulo(rumbo); pitchLibre = 0f; desdeToque = 10f }

    /** Arrastre del dedo, en radianes. */
    fun girar(dYaw: Float, dPitch: Float) {
        yaw = normalizarAngulo(yaw + dYaw)
        val tope = if (vista == Vista3d.PRIMERA) 1.25f else if (vista == Vista3d.TERCERA) 0.75f else 0.28f
        pitchLibre = (pitchLibre + dPitch).coerceIn(-tope, tope)
        desdeToque = 0f
    }

    fun actualizar(dt: Float, o: Seguido3d, aspecto: Float, libre: Obstaculos3d) {
        desdeToque += dt
        seguirRumbo(dt, o)
        when (vista) {
            Vista3d.TERCERA -> tercera(dt, o, libre)
            Vista3d.PRIMERA -> primera(dt, o)
            Vista3d.CHINATOWN -> chinatown(dt, o)
        }
        // En vertical el campo horizontal quedaría muy angosto: se abre hasta un mínimo.
        val h = tan(FOV_HORIZONTAL_MINIMO / 2f) / max(0.2f, aspecto)
        fov = max(fov, 2f * atan(h)).coerceAtMost(1.9f)
        iniciada = true
        reloj += dt
        if (golpe > 0.01f) {
            val a = golpe * if (vista == Vista3d.CHINATOWN) 0.5f else 0.16f
            x += sin(reloj * 71f) * a; y += sin(reloj * 59f + 1f) * a * 0.6f; z += sin(reloj * 83f + 2f) * a
            golpe *= 1f - suavizado(dt, 0.13f)
        }
    }

    /** Si nadie toca la cámara, vuelve sola detrás de quien se mueve (rápido en coche, suave a pie). */
    private fun seguirRumbo(dt: Float, o: Seguido3d) {
        val dif = normalizarAngulo(o.rumbo - yaw)
        val tau = when {
            o.conduciendo && vista == Vista3d.PRIMERA -> if (desdeToque > 1.2f) 0.10f else return
            o.conduciendo -> if (desdeToque > 1.4f && abs(o.velocidad) > 0.8f) (if (vista == Vista3d.CHINATOWN) 0.75f else 0.32f) else return
            vista == Vista3d.CHINATOWN -> return
            // A pie: solo corrige desvíos chicos; si siguiera a quien camina de lado, daría vueltas en círculo.
            vista == Vista3d.TERCERA && desdeToque > 1.6f && o.velocidad > 0.6f && abs(dif) < 0.9f -> 1.5f
            else -> return
        }
        val objetivo = if (o.conduciendo && o.velocidad < -0.8f && vista != Vista3d.PRIMERA) return else dif
        yaw = normalizarAngulo(yaw + objetivo * suavizado(dt, tau))
        if (desdeToque > 2.5f) pitchLibre *= 1f - suavizado(dt, 1.2f)
    }

    private fun acercar(actual: Float, meta: Float, dt: Float, tau: Float) = if (iniciada) actual + (meta - actual) * suavizado(dt, tau) else meta

    /**
     * Detrás de quien se sigue. Lo angosto (postes, troncos) y lo bajo no mueven la cámara. Ante una pared se acerca y sube
     * mirando hacia abajo, sin meterse al edificio ni pasar de una distancia mínima.
     */
    private fun tercera(dt: Float, o: Seguido3d, libre: Obstaculos3d) {
        cabeceo = acercar(cabeceo, (if (o.conduciendo) -0.17f else PITCH_TERCERA) + pitchLibre, dt, 0.06f)
        val rapidez = min(1f, abs(o.velocidad) / 26f)
        val quiere = if (o.conduciendo) 6.4f + o.alto * 0.8f + rapidez * 1.8f else 3.7f + min(1f, abs(o.velocidad) / 7f) * 0.7f
        val minimo = if (o.conduciendo) MINIMO_COCHE + o.alto * 0.8f else MINIMO_A_PIE
        fov = acercar(fov, if (o.conduciendo) 0.90f + rapidez * 0.16f else 0.90f, dt, 0.35f)
        ladoX = cos(yaw); ladoZ = sin(yaw); piso = o.y
        ejeY = o.y + if (o.conduciendo) max(1.35f, o.alto * 0.85f) else 1.52f
        recorrerHombro(dt, o, libre)
        ejeX = o.x + ladoX * hombro; ejeZ = o.z + ladoZ * hombro
        izquierda = -1f

        buscarLugar(libre, quiere, minimo)
        val pared = distanciaMeta
        distanciaMeta = destapar(libre, inclinacion(alzaMeta), pared, max(MINIMO_A_PIE, minimo * CERCA_DE_LO_ANGOSTO))
        val alza0 = alza; val distancia0 = distancia
        if (!iniciada) { alza = alzaMeta; distancia = distanciaMeta } else {
            // Entra rápido; para salir espera un momento (así no va y viene al pasar junto a varias paredes) y luego va despacio.
            val entra = alzaMeta > alza + 0.005f || distanciaMeta < distancia - 0.02f
            desdePared = if (entra) 0f else desdePared + dt
            val sale = if (desdePared > ESPERA_SALIR) suavizado(dt, 0.45f) else 0f
            alza += (alzaMeta - alza) * if (alzaMeta > alza) suavizado(dt, 0.09f) else sale
            // Por un tronco no hay prisa: la lente no se mete a ningún edificio.
            distancia += (distanciaMeta - distancia) * if (distanciaMeta < distancia) suavizado(dt, if (distancia > pared) 0.06f else 0.16f) else sale
        }
        if (!cabeEn(libre, alza, distancia)) {
            // El movimiento suave cruzaría una pared: se queda donde estaba o adelanta camino hacia el lugar libre.
            var k = 0f; var halla = false
            while (!halla && k <= 1.01f) {
                alza = alza0 + (alzaMeta - alza0) * k; distancia = distancia0 + (distanciaMeta - distancia0) * k
                halla = cabeEn(libre, alza, distancia)
                k += 0.25f
            }
            if (!halla) { alza = alzaMeta; distancia = max(0.2f, min(distanciaMeta, alcance(libre, inclinacion(alza), distanciaMeta))) }
        }
        val p = inclinacion(alza)
        x = ejeX - ladoZ * cos(p) * distancia
        z = ejeZ + ladoX * cos(p) * distancia
        y = max(piso + ALTO_MINIMO, ejeY - sin(p) * distancia)
        // Al subir mira un poco menos hacia abajo de lo que sube: se ve también lo que hay adelante.
        pitch = cabeceo + (p - cabeceo) * MIRADA
    }

    /**
     * A pie la cámara va sobre el hombro derecho. Con algo pegado a ese lado se recorre hacia el cuerpo: si no, miraría desde
     * dentro del muro. Se mueve suave para que un poste no la haga brincar, pero nunca queda del otro lado de lo que toca.
     */
    private fun recorrerHombro(dt: Float, o: Seguido3d, libre: Obstaculos3d) {
        if (o.conduciendo) { hombro = 0f; return }
        val busca = HOMBRO * 1.8f
        val hay = busca * libre.libre(o.x, ejeY, o.z, o.x + ladoX * busca, ejeY, o.z + ladoZ * busca)
        val cabe = (hay - HOMBRO * 0.8f).coerceIn(0f, HOMBRO)
        hombro = if (cabe < hombro) min(acercar(hombro, cabe, dt, 0.1f), max(cabe, hay - 0.08f)) else acercar(hombro, cabe, dt, 0.2f)
    }

    private fun inclinacion(a: Float): Float = max(min(INCLINACION_MAXIMA, cabeceo), cabeceo - a)

    private fun cabeEn(libre: Obstaculos3d, a: Float, d: Float): Boolean = alcance(libre, inclinacion(a), d) >= d

    /**
     * La menor subida con la que cabe. Mientras más sube, menos distancia pide (de [quiere] a [minimo]): se acerca y sube a la vez.
     * El resultado cambia poco a poco al moverse: por eso no brinca ni tiembla.
     */
    private fun buscarLugar(libre: Obstaculos3d, quiere: Float, minimo: Float) {
        alzaMeta = 0f; distanciaMeta = quiere
        if (holgado(libre, 0f, quiere) >= quiere) return
        val tope = max(0f, cabeceo - INCLINACION_MAXIMA)
        var mal = 0f; var bien = -1f; var k = 1
        while (bien < 0f && k <= PASOS) {
            val a = tope * k / PASOS
            if (holgado(libre, a, quiere) >= pide(a, quiere, minimo)) bien = a else { mal = a; k++ }
        }
        if (bien < 0f) bien = tope else repeat(5) {
            val a = (mal + bien) / 2f
            if (holgado(libre, a, quiere) >= pide(a, quiere, minimo)) bien = a else mal = a
        }
        alzaMeta = bien; distanciaMeta = pide(bien, quiere, minimo)
    }

    private fun pide(a: Float, quiere: Float, minimo: Float): Float = quiere - (quiere - minimo) * min(1f, a / ALZA_DEL_MINIMO)

    /** Hasta dónde puede ir, con un margen para que la lente no asome dentro de la pared. */
    private fun holgado(libre: Obstaculos3d, a: Float, quiere: Float): Float = min(quiere, alcance(libre, inclinacion(a), quiere + MARGEN) - MARGEN)

    /** Metros libres hacia atrás, hasta [d]. Lo angosto no cuenta: se sigue buscando detrás, como si no estuviera. */
    private fun alcance(libre: Obstaculos3d, p: Float, d: Float): Float {
        apuntar(p, d)
        var c = tramo(libre, 0f, d, 0f); var pasados = 0
        while (c < d && pasados++ < SEGUIDOS) {
            val g = grueso(libre, c)
            if (g > GRUESO || ancho(libre, c + max(FONDO, g + MARGEN) * porMetro) > ANGOSTO) return c
            c = tramo(libre, c + g * porMetro + PASADA, d, 0f)
        }
        return c
    }

    /**
     * Un tronco justo delante de la lente taparía la pantalla: si hay lugar (a más de [cerca] metros), la cámara se queda del
     * lado del coche. Lo que queda más lejos de la lente se ve chico y no la mueve.
     */
    private fun destapar(libre: Obstaculos3d, p: Float, d: Float, cerca: Float): Float {
        apuntar(p, d)
        val fin = d + DELANTE / 2f
        var c = tramo(libre, 0f, fin, 0f); var pasados = 0
        while (c < fin && pasados++ < SEGUIDOS) {
            val atras = c + grueso(libre, c) * porMetro
            if (d - atras < if (ancho(libre, c + FONDO * porMetro) <= DELGADO) CLARO_DELGADO else CLARO) return if (c - DELANTE >= cerca) c - DELANTE else d
            c = tramo(libre, atras + PASADA, fin, 0f)
        }
        return d
    }

    /** Dirección del rayo: hacia atrás y con la inclinación [p], sin bajar del suelo a los [d] metros. */
    private fun apuntar(p: Float, d: Float) {
        val h = cos(p)
        atrasX = -ladoZ * h; atrasZ = ladoX * h
        atrasY = max(piso + ALTO_MINIMO - ejeY, -sin(p) * d) / d
        porMetro = 1f / max(0.05f, h)
    }

    /** Recorre el rayo de [desde] a [hasta], corrido [lado] metros a la derecha: dónde toca algo, o [hasta] si no toca nada. */
    private fun tramo(libre: Obstaculos3d, desde: Float, hasta: Float, lado: Float): Float {
        if (desde >= hasta) return hasta
        val ox = ejeX + ladoX * lado; val oz = ejeZ + ladoZ * lado
        val f = libre.libre(ox + atrasX * desde, ejeY + atrasY * desde, oz + atrasZ * desde, ox + atrasX * hasta, ejeY + atrasY * hasta, oz + atrasZ * hasta)
        return if (f >= 1f) hasta else desde + (hasta - desde) * f
    }

    /** Metros de grueso (sobre el piso) de lo que el rayo toca a los [c] metros; más de [GRUESO] = un edificio. */
    private fun grueso(libre: Obstaculos3d, c: Float): Float {
        val ax = ejeX + atrasX * c - ladoZ * PASADA; val ay = ejeY + atrasY * c; val az = ejeZ + atrasZ * c + ladoX * PASADA
        val f = libre.libre(ax, ay, az, ax - ladoZ * GRUESO, ay, az + ladoX * GRUESO)
        return if (f >= 1f) GRUESO * 2f else PASADA + GRUESO * f
    }

    /**
     * Ancho de lo que estorba, en pasos de [PASO] metros: cuánto hay que correrse a la izquierda y a la derecha para pasar de
     * largo hasta los [hasta] metros. Cuenta los dos lados juntos: un tronco mide lo mismo aunque no quede justo en medio.
     */
    private fun ancho(libre: Obstaculos3d, hasta: Float): Int {
        val a = orilla(libre, -PASO, hasta, ANGOSTO - 1)
        return a + orilla(libre, PASO, hasta, ANGOSTO - a)
    }

    /** Pasos de [paso] metros hasta donde ya no estorba; más de [ANGOSTO] si en los primeros [tope] no lo hay. */
    private fun orilla(libre: Obstaculos3d, paso: Float, hasta: Float, tope: Int): Int {
        if (izquierda < 0f) { izquierda = hueco(libre, -PASO); derecha = hueco(libre, PASO) }
        val hay = if (paso < 0f) izquierda else derecha
        for (k in 1..min(tope, (hay / PASO + 0.01f).toInt())) if (tramo(libre, 0f, hasta, paso * k) >= hasta) return k
        return ANGOSTO + 1
    }

    private fun hueco(libre: Obstaculos3d, paso: Float): Float {
        val l = paso * ANGOSTO
        return abs(l) * libre.libre(ejeX, ejeY, ejeZ, ejeX + ladoX * l, ejeY, ejeZ + ladoZ * l)
    }

    private fun primera(dt: Float, o: Seguido3d) {
        pitch = acercar(pitch, pitchLibre, dt, 0.03f)
        fov = acercar(fov, if (o.conduciendo) 1.12f else 1.05f, dt, 0.25f)
        val sr = sin(o.rumbo); val cr = cos(o.rumbo)
        x = o.x + sr * o.asientoAdelante + cr * o.asientoDerecha
        z = o.z - cr * o.asientoAdelante + sr * o.asientoDerecha
        y = o.y + o.ojos
    }

    private fun chinatown(dt: Float, o: Seguido3d) {
        pitch = acercar(pitch, PITCH_CHINATOWN + pitchLibre, dt, 0.12f)
        val rapidez = min(1f, abs(o.velocidad) / 24f)
        distancia = acercar(distancia, if (o.conduciendo) 25f + rapidez * 9f else 19f, dt, 0.5f)
        fov = acercar(fov, 0.72f, dt, 0.3f)
        val sy = sin(yaw); val cy = cos(yaw); val sp = sin(pitch); val cp = cos(pitch)
        // Mira un poco por delante para ver lo que viene.
        val adelanta = if (o.conduciendo) rapidez * 5f else 0.6f
        x = o.x + sin(o.rumbo) * adelanta - sy * cp * distancia
        z = o.z - cos(o.rumbo) * adelanta + cy * cp * distancia
        y = o.y + 0.8f - sp * distancia
    }

    companion object {
        const val PITCH_TERCERA = -0.13f
        private const val HOMBRO = 0.32f
        private const val ENCIMA = 1f
        /** Lo más cerca que llega del centro del coche (más parte de su altura) y de quien va a pie. */
        const val MINIMO_COCHE = 4.2f
        const val MINIMO_A_PIE = 1.6f
        private const val INCLINACION_MAXIMA = -1.5f
        private const val MIRADA = 0.82f
        private const val MARGEN = 0.35f
        private const val ALTO_MINIMO = 0.28f
        /** Lo que `Mundo3d` suma al alto de un edificio: se dibuja con banqueta y pretil, y por encima hay que ver el coche completo. */
        const val PRETIL = 1.5f
        /** Angosto: lo que se libra corriéndose en total estos pasos (todo lo de hasta 1 m de ancho). Un poste cabe en [DELGADO]. */
        private const val PASO = 0.35f
        private const val ANGOSTO = 5
        private const val DELGADO = 3
        /** El mayor grueso de algo angosto y cuánto debe seguir libre a sus lados: una esquina no es un poste. */
        private const val GRUESO = 2f
        private const val FONDO = 1.05f
        private const val PASADA = 0.02f
        /** Cuántas cosas angostas seguidas se pasan por alto. */
        private const val SEGUIDOS = 4
        /** Metros que necesita la lente detrás de un tronco, o de un poste, para que no tape la pantalla. */
        private const val CLARO = 1.5f
        private const val CLARO_DELGADO = 0.5f
        private const val DELANTE = 0.2f
        /** Parte de la distancia mínima a la que se permite llegar por un tronco. */
        private const val CERCA_DE_LO_ANGOSTO = 0.8f
        private const val PASOS = 8
        /** Cuánto sube (radianes) cuando ya está a la distancia mínima. */
        private const val ALZA_DEL_MINIMO = 0.7f
        private const val ESPERA_SALIR = 0.25f
        const val PITCH_CHINATOWN = -0.96f
        private const val FOV_HORIZONTAL_MINIMO = (56 * PI / 180).toFloat()
    }
}
