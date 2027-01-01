package ovh.gabrielhuav.pow.features.map_exterior.world3d.interior

import ovh.gabrielhuav.pow.features.map_exterior.world3d.Seguido3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Vista3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.normalizarAngulo
import ovh.gabrielhuav.pow.features.map_exterior.world3d.suavizado
import kotlin.concurrent.Volatile
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * La cámara de adentro de los edificios. Mismos ángulos y mismas tres vistas que `Camara3d`, que aquí no sirve: afuera ignora lo angosto y
 * atraviesa los muros junto a una puerta. Esta no atraviesa ninguno, ni el techo, ni un librero.
 *
 * Detrás del jugador busca lugar con una esfera que sale de su hombro. El techo y los muebles bajos no la acercan: pasa por debajo o por
 * encima de ellos. Con poco lugar se pega, sube y se abre hacia el hombro, para que el cuerpo quede a un lado y no tape la pantalla.
 *
 * Quien dibuja debe usar un plano cercano de [PLANO_CERCANO] o menos: a esa distancia están calculados los márgenes.
 */
class CamaraSala3d(private val o: ObstaculosSala) {
    private val t = o.t
    @Volatile var vista: Vista3d = Vista3d.TERCERA
        private set
    /** Hacia dónde mira: 0 = -z, + hacia +x. Lo lee el control de movimiento desde otro hilo. */
    @Volatile var yaw: Float = 0f
        private set
    var pitch = PITCH_TERCERA
        private set
    var x = 0f; var y = 0f; var z = 0f
        private set
    /** Campo de visión vertical (radianes), ya corregido para pantallas en vertical. */
    var fov = FOV
        private set
    /** Piso en el que está la lente. En el descanso de una escalera puede no ser el del jugador. */
    var nivel = 0
        private set
    /** La lente quedó contra el cuerpo: dibujarlo solo taparía la pantalla. */
    var encima = false
        private set

    private var pitchLibre = 0f
    private var cabeceo = PITCH_TERCERA
    private var distancia = LEJOS
    /** Cuánto sube la lente por cada metro que se aleja, ya suave. */
    private var sube = 0f
    /** Metros a la derecha del cuerpo desde donde mira (negativo = izquierda) y qué hombro prefiere: 1 = derecho. */
    private var hombro = 0f; private var lado = 1f
    private var estorbado = 0f; private var derechoLibre = 0f
    /** 0 = hay lugar de sobra atrás, 1 = la pared está encima. */
    private var apretado = 0f
    private var desdePared = 10f; private var desdeToque = 10f
    private var iniciada = false
    /** Entre qué pendientes conviene ir ya, por lo que viene al girar o al caminar. */
    private var subeMin = -TOPE; private var subeMax = TOPE
    /** El lugar que habrá a los lados: el hombro se empieza a mover antes de que falte. */
    private var derViene = LADOS; private var izqViene = LADOS; private var derLuego = 0f; private var izqLuego = 0f
    // De dónde salió el último [brazo].
    private var brazoX = 0f; private var brazoY = 0f; private var brazoZ = 0f; private var brazoN = 0
    private var giro = 0f; private var yawPrevio = 0f
    /** A qué velocidad camina (m/s), suave. */
    private var vx = 0f; private var vz = 0f
    private var previoX = 0f; private var previoZ = 0f
    @Volatile private var golpe = 0f
    private var reloj = 0f

    // Resultado del último [recorrer]: entre qué pendientes puede ir la lente y en qué piso acaba.
    private var desde = 0f; private var hasta = 0f; private var nivelFin = 0
    private var ultimoBajo = 0f; private var ultimoTecho = 0f
    // Lo que pide la mirada: pendiente natural y lo que se puede torcer sin que el jugador se salga de cuadro.
    private var natural = 0f; private var minima = 0f; private var maxima = 0f

    fun sacudir(fuerza: Float) { golpe = max(golpe, fuerza.coerceIn(0f, 1.5f)) }

    /** Cambia de cámara conservando hacia dónde se mira. */
    fun cambiarVista(v: Vista3d) { vista = v; pitchLibre = 0f; lado = 1f; iniciada = false }

    /** Se aparece en otro lugar mirando hacia [rumbo]: nada se acomoda poco a poco. */
    fun mirarA(rumbo: Float) { yaw = normalizarAngulo(rumbo); derViene = LADOS; izqViene = LADOS; pitchLibre = 0f; desdeToque = 10f; lado = 1f; iniciada = false }

    /** Arrastre del dedo, en radianes. */
    fun girar(dYaw: Float, dPitch: Float) {
        yaw = normalizarAngulo(yaw + dYaw)
        val tope = when (vista) { Vista3d.PRIMERA -> 1.25f; Vista3d.TERCERA -> 0.75f; Vista3d.CHINATOWN -> 0.22f }
        pitchLibre = (pitchLibre + dPitch).coerceIn(-tope, tope)
        desdeToque = 0f
    }

    /** ¿Queda (px, pz) dentro de lo que se ve? Aproximado y con margen: sirve para no aparecer a nadie a la vista. */
    fun veria(px: Float, pz: Float): Boolean {
        val dx = px - x; val dz = pz - z; val d2 = dx * dx + dz * dz
        if (vista == Vista3d.CHINATOWN) return d2 < 144f
        val adelante = dx * sin(yaw) - dz * cos(yaw)
        return d2 < 1f || (adelante > 0f && adelante * adelante > d2 * 0.25f)
    }

    /** [s] = a quién sigue, con `y` en sus pies; [piso] = en qué nivel está. [aspecto] = ancho entre alto de la pantalla. */
    fun actualizar(dt: Float, s: Seguido3d, piso: Int, aspecto: Float) {
        desdeToque += dt
        seguirRumbo(dt, s)
        if (iniciada && dt > 0f) {
            val k = suavizado(dt, 0.08f); val dx = s.x - previoX; val dz = s.z - previoZ
            // Un giro que empieza se nota al instante; al soltar se olvida despacio.
            val g = normalizarAngulo(yaw - yawPrevio) / dt
            giro += (g - giro) * if (abs(g) > abs(giro)) suavizado(dt, 0.02f) else k
            val p = suavizado(dt, 0.04f); vx += (dx / dt - vx) * p; vz += (dz / dt - vz) * p
        } else { giro = 0f; vx = 0f; vz = 0f }
        yawPrevio = yaw; previoX = s.x; previoZ = s.z
        when (vista) {
            Vista3d.TERCERA -> tercera(dt, s, piso, aspecto)
            Vista3d.PRIMERA -> primera(dt, s, piso)
            Vista3d.CHINATOWN -> arriba(dt, s, piso)
        }
        val h = tan(FOV_HORIZONTAL_MINIMO / 2f) / max(0.2f, aspecto)
        fov = max(fov, 2f * atan(h)).coerceAtMost(1.9f)
        iniciada = true
        reloj += dt
        if (golpe > 0.01f) {
            // Adentro solo se sacude la mirada: mover la lente la metería en un muro.
            val a = golpe * if (vista == Vista3d.CHINATOWN) 0.012f else 0.03f
            pitch += sin(reloj * 71f) * a
            golpe *= 1f - suavizado(dt, 0.13f)
        }
    }

    /** Si nadie toca la cámara, corrige desvíos chicos de quien camina. Si siguiera a quien camina de lado, daría vueltas en círculo. */
    private fun seguirRumbo(dt: Float, s: Seguido3d) {
        if (vista != Vista3d.TERCERA || desdeToque < 1.6f || s.velocidad < 0.6f) return
        val dif = normalizarAngulo(s.rumbo - yaw)
        if (abs(dif) < 0.9f) yaw = normalizarAngulo(yaw + dif * suavizado(dt, 1.5f))
        if (desdeToque > 2.5f) pitchLibre *= 1f - suavizado(dt, 1.2f)
    }

    private fun acercar(actual: Float, meta: Float, dt: Float, tau: Float) = if (iniciada) actual + (meta - actual) * suavizado(dt, tau) else meta
    private fun estrechez(atras: Float): Float { val k = ((AMPLIO - atras) / (AMPLIO - ESTRECHO)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }

    // ── Detrás del jugador ──────────────────────────────────────────────────
    private fun tercera(dt: Float, s: Seguido3d, piso: Int, aspecto: Float) {
        cabeceo = acercar(cabeceo, PITCH_TERCERA + pitchLibre, dt, 0.06f)
        val dx = cos(yaw); val dz = sin(yaw) // a la derecha; hacia atrás es (-dz, dx)
        val ojos = bajoTecho(piso, s.x, s.z, s.y + OJOS)
        // Cuánto hay a cada lado, para no asomarse del otro lado de un muro.
        apuntar(0f)
        val der = recorrer(s.x, ojos, s.z, piso, dx, dz, LADOS); val izq = recorrer(s.x, ojos, s.z, piso, -dx, -dz, LADOS)
        apuntar(cabeceo)
        // Se mide desde el cuerpo y no desde el hombro: si dependiera de lo que mueve, iría y vendría.
        val atras = recorrer(s.x, ojos, s.z, piso, -dz, dx, AMPLIO)
        apretado = acercar(apretado, estrechez(atras), dt, APRIETA)
        fov = acercar(fov, FOV + 0.10f * apretado, dt, 0.3f)
        val quiere = LEJOS + 0.25f * min(1f, abs(s.velocidad) / 3.5f)
        val alto = ojos + SUBE_APRETADO * apretado + s.salto * 0.3f

        elegirHombro(dt, s, piso, der, izq, ojos, alto, quiere)
        // En metros de verdad: si mira muy de arriba o muy de abajo, cada metro hacia atrás también sube o baja.
        val entraA = (ENTRA + ENTRA_GIRANDO * abs(giro)) / sqrt(1f + min(1f, natural * natural))
        val cruza = moverHombro(dt, s, piso, der, izq, ojos, alto, quiere, entraA)
        val libre = brazo(s.x, s.z, piso, yaw, hombro, ojos, alto, quiere)
        val px = brazoX; val py = brazoY; val pz = brazoZ; val pn = brazoN
        val meta = min(max(0f, min(libre, cruza) - PEGADA), anticipar(s, piso, ojos, quiere, entraA, libre))
        // La última en medir debe ser la dirección en la que de verdad está la lente.
        recorrer(px, py, pz, pn, -dz, dx, min(libre, max(distancia, meta)))
        if (!iniciada) { distancia = meta; sube = natural.coerceIn(desde, hasta) } else {
            desdePared = if (meta < distancia - 0.02f) 0f else desdePared + dt
            // Hacia adentro nunca más rápido que el paso con el que se cuenta al anticipar, y al final se asienta sin temblar.
            if (meta < distancia) distancia = max(distancia - entraA * AL_PASO * dt, distancia + (meta - distancia) * suavizado(dt, ASIENTA))
            else if (desdePared > ESPERA) distancia += (meta - distancia) * suavizado(dt, 0.45f)
            // Lo suave nunca atraviesa un muro.
            distancia = min(distancia, libre)
            val q = natural.coerceIn(min(subeMin, subeMax), subeMax).coerceIn(desde, hasta); val rapido = entraA * AL_PASO * dt / quiere
            sube = (sube + ((q - sube) * suavizado(dt, if (q == natural) 0.07f else 0.03f)).coerceIn(-rapido, rapido)).coerceIn(desde, hasta)
        }
        x = px - dz * distancia; z = pz + dx * distancia; y = py + sube * distancia
        nivel = Nivel3d.cruzar(t, pn, px, pz, x, z)
        // Si el techo o un mueble la obligan a ir más plana, la mirada cede un poco para que el jugador no se salga de cuadro.
        pitch = cabeceo + (-atan(sube) - cabeceo) * CEDE * min(1f, distancia)
        val lejos = sqrt(distancia * distancia + hombro * hombro)
        encima = lejos < (if (encima) ENCIMA + 0.10f else ENCIMA) || fueraDeCuadro(s, aspecto, if (encima) 0.85f else 0.96f)
    }

    /** Con la lente pegada, la cabeza puede salirse de la pantalla: quedaría un hombro suelto en la orilla. */
    private fun fueraDeCuadro(s: Seguido3d, aspecto: Float, margen: Float): Boolean {
        val dx = s.x - x; val dz = s.z - z; val dy = s.y + OJOS - y
        val adelante = dx * sin(yaw) - dz * cos(yaw); val der = dx * cos(yaw) + dz * sin(yaw)
        val f = adelante * cos(pitch) + dy * sin(pitch); val u = dy * cos(pitch) - adelante * sin(pitch)
        val alto = max(tan(fov / 2f), tan(FOV_HORIZONTAL_MINIMO / 2f) / max(0.2f, aspecto)) * f * margen
        return f <= 0f || abs(u) > alto || abs(der) > alto * aspecto
    }

    /**
     * Lleva la lente hacia el hombro que toca. En medio, con la cabeza delante de una esquina, suele haber menos lugar que a los lados: no
     * pasa hasta estar tan cerca como haga falta. Devuelve cuánto lugar hay en el camino.
     */
    private fun moverHombro(dt: Float, s: Seguido3d, piso: Int, der: Float, izq: Float, ojos: Float, alto: Float, quiere: Float, entraA: Float): Float {
        val a = alHombro(lado, min(der, derViene), min(izq, izqViene))
        if (!iniciada) { hombro = a; return quiere }
        val rapido = entraA * 0.5f * dt
        val h = (hombro + ((a - hombro) * suavizado(dt, HOMBRO_TARDA)).coerceIn(-rapido, rapido)).coerceIn(-izq, der)
        var cabe = quiere
        if (abs(a - hombro) > 0.08f) {
            for (k in 1..3) cabe = min(cabe, brazo(s.x, s.z, piso, yaw, hombro + (a - hombro) * k / 3f, ojos, alto, quiere))
            if (brazo(s.x, s.z, piso, yaw, h, ojos, alto, quiere) < distancia - entraA * AL_PASO * dt) { hombro = hombro.coerceIn(-izq, der); return cabe }
        }
        hombro = h
        return cabe
    }

    /** Hasta dónde se corre hacia un hombro: se separa de la pared de ese lado aunque tenga que pasar al otro. Cambia parejo al moverse. */
    private fun alHombro(s: Float, der: Float, izq: Float): Float {
        val quiere = HOMBRO + (HOMBRO_APRETADO - HOMBRO) * apretado
        return if (s > 0f) max(min(quiere, der - COLCHON), -max(0f, izq - COLCHON)) else -max(min(quiere, izq - COLCHON), -max(0f, der - COLCHON))
    }

    /** Prefiere el hombro derecho. Se cambia si del otro lado se ve bastante más lejos, y solo tras un momento: pasar junto a un poste no la mueve. */
    private fun elegirHombro(dt: Float, s: Seguido3d, piso: Int, der: Float, izq: Float, ojos: Float, alto: Float, quiere: Float) {
        val aqui = brazo(s.x, s.z, piso, yaw, alHombro(lado, der, izq), ojos, alto, quiere)
        val cambia = aqui < quiere - 0.3f && brazo(s.x, s.z, piso, yaw, alHombro(-lado, der, izq), ojos, alto, quiere) > aqui + 0.5f
        estorbado = if (cambia) estorbado + dt else 0f
        derechoLibre = if (lado < 0f && brazo(s.x, s.z, piso, yaw, alHombro(1f, der, izq), ojos, alto, quiere) >= aqui - 0.05f) derechoLibre + dt else 0f
        if (estorbado > ESPERA_HOMBRO || derechoLibre > ESPERA_DERECHO || (cambia && !iniciada)) { lado = -lado; estorbado = 0f; derechoLibre = 0f }
    }

    /**
     * Metros que se puede alejar la lente de quien está en (cx, cz) viendo hacia [g], desde [h] metros a su derecha. Además de caber, tiene
     * que verlo: si una esquina le tapa medio cuerpo, hasta ahí llega. Deja en [brazoX]… de dónde sale.
     */
    private fun brazo(cx: Float, cz: Float, piso: Int, g: Float, h: Float, ojos: Float, alto: Float, quiere: Float): Float {
        val dx = cos(g); val dz = sin(g); val px = cx + dx * h; val pz = cz + dz * h; val n = Nivel3d.cruzar(t, piso, cx, cz, px, pz); val py = bajoTecho(n, px, pz, alto)
        brazoX = px; brazoY = py; brazoZ = pz; brazoN = n
        val l = recorrer(px, py, pz, n, -dz, dx, quiere)
        val m = if (h > 0f) -MEDIO_CUERPO else MEDIO_CUERPO; val mx = cx + dx * m; val mz = cz + dz * m; val q = natural.coerceIn(desde, hasta)
        // El hombro contrario puede estar ya del otro lado de la línea de una escalera.
        o.nivel = Nivel3d.cruzar(t, piso, cx, cz, mx, mz)
        if (o.libre(mx, ojos, mz, px - dz * l, py + q * l, pz + dx * l) > 0.999f) return l
        var bien = 0f; var mal = l
        repeat(7) { val k = (bien + mal) / 2f; if (o.libre(mx, ojos, mz, px - dz * k, py + q * k, pz + dx * k) > 0.999f) bien = k else mal = k }
        return bien
    }

    private fun bajoTecho(n: Int, px: Float, pz: Float, alto: Float): Float = min(alto, o.techoBajo(n, px, pz) - AIRE - 0.05f)

    /**
     * Mira por dónde va a pasar el brazo de la cámara en el siguiente instante, con el giro y el paso que se llevan, y se acerca ANTES de
     * que una esquina tape la vista: entra a [entraA] m/s y no de golpe. Quieta no cambia nada.
     */
    private fun anticipar(s: Seguido3d, piso: Int, ojos: Float, quiere: Float, entraA: Float, libre: Float): Float {
        subeMin = -TOPE; subeMax = TOPE; derViene = LADOS; izqViene = LADOS
        if (abs(giro) < 0.05f && vx * vx + vz * vz < 0.01f) return quiere
        var meta = quiere; var antes = 0f; var previo = libre
        for (k in 1..MIRADAS) {
            var seg = quiere / entraA * k / MIRADAS; var l = dentroDe(seg, s, piso, ojos, quiere)
            // Hacia allá ya no cabe el cuerpo: va a detenerse antes.
            if (l < 0f) break
            val sigue = l; val fin = seg
            if (l < previo - 0.15f) {
                // Una esquina: se busca cuándo empieza a tapar, para acercarse parejo y no a escalones.
                var bien = antes
                repeat(4) { val m = (bien + seg) / 2f; val q = dentroDe(m, s, piso, ojos, quiere); if (q >= 0f && q < previo - 0.15f) { seg = m; l = min(l, q) } else bien = m }
                seg = bien
                dentroDe(fin, s, piso, ojos, quiere)
            }
            val falta = entraA * max(0f, seg - ASIENTA)
            meta = min(meta, l - PEGADA + falta)
            // Lo mismo con lo que obliga a subir o a bajar: una mesa que ya viene, un techo más bajo.
            val margen = entraA * max(0f, antes - 2f * ASIENTA) / quiere
            subeMin = max(subeMin, desde - margen + DE_MAS); subeMax = min(subeMax, hasta + margen - DE_MAS)
            val cede = entraA * 0.5f * max(0f, antes - ASIENTA); derViene = min(derViene, derLuego + cede); izqViene = min(izqViene, izqLuego + cede)
            previo = sigue; antes = fin
        }
        return max(0f, meta)
    }

    /** El largo que tendrá el brazo dentro de [seg] segundos, con el hombro donde irá entonces. -1 = ahí no cabe el jugador. */
    private fun dentroDe(seg: Float, s: Seguido3d, piso: Int, ojos: Float, quiere: Float): Float {
        val g = yaw + giro * seg; val fx = s.x + vx * seg; val fz = s.z + vz * seg; val m = Nivel3d.cruzar(t, piso, s.x, s.z, fx, fz)
        if (o.holgura(m, fx, fz) < 0.12f) return -1f
        val sube = Nivel3d.altura(t, m, fx, fz) - Nivel3d.altura(t, piso, s.x, s.z)
        // El hombro gira con él, y ahí puede haber menos lugar. También lo que se aprieta atrás, que la sube.
        apuntar(0f)
        val der = recorrer(fx, ojos + sube, fz, m, cos(g), sin(g), LADOS); val izq = recorrer(fx, ojos + sube, fz, m, -cos(g), -sin(g), LADOS)
        apuntar(cabeceo)
        derLuego = der; izqLuego = izq
        val alto = ojos + (apretado + (estrechez(recorrer(fx, ojos + sube, fz, m, -sin(g), cos(g), AMPLIO)) - apretado) * suavizado(seg, APRIETA)) * SUBE_APRETADO
        val h = (hombro + (alHombro(lado, der, izq) - hombro) * suavizado(seg, HOMBRO_TARDA)).coerceIn(-izq, der)
        return brazo(fx, fz, m, g, h, ojos + sube, alto + sube, quiere)
    }

    /** Lo que permite la mirada: la lente sube lo que pide [inclina] (radianes, negativo = ve hacia abajo), y se puede torcer hasta [TORCIDA]. */
    private fun apuntar(inclina: Float) {
        natural = tan(-inclina); minima = tan(-inclina - TORCIDA); maxima = tan(-inclina + TORCIDA + if (iniciada && distancia > 1.2f) AGUANTA else 0f)
    }

    /**
     * Metros que se puede alejar una esfera desde (px, py, pz) en la dirección (dx, dz) del piso, hasta [tope]. Los muros y los muebles
     * altos la paran. El techo y los muebles bajos solo la obligan a ir más baja o más alta, que queda anotado en [desde] y [hasta]; la
     * paran cuando habría que torcerla demasiado. La recta entre el principio y el final queda libre.
     */
    private fun recorrer(px: Float, py: Float, pz: Float, n0: Int, dx: Float, dz: Float, tope: Float): Float {
        desde = -TOPE; hasta = TOPE; nivelFin = n0
        // Quien cruza una puerta va más cerca del marco que la esfera: al salir se le permite y se abre poco a poco.
        val r0 = min(RADIO, o.holgura(n0, px, pz) - 0.01f)
        if (r0 <= 0f) return 0f
        var h = 0f; var n = n0; var x = px; var z = pz
        var bajo = t.suelo(n0, px, pz) + o.bulto(n0, px, pz); var techo = o.techoBajo(n0, px, pz)
        while (h < tope) {
            val paso = min(tope - h, (o.holgura(n, x, z) - RADIO).coerceIn(0.05f, 0.12f))
            if (!cabe(px, py, pz, dx, dz, h + paso, n, x, z, r0)) {
                var bien = h; var mal = h + paso
                repeat(5) { val m = (bien + mal) / 2f; if (cabe(px, py, pz, dx, dz, m, n, x, z, r0)) bien = m else mal = m }
                return bien
            }
            val m = nivelFin; val bajo1 = ultimoBajo; val techo1 = ultimoTecho
            if (abs(bajo1 - bajo) > RELIEVE || abs(techo1 - techo) > RELIEVE) {
                // La orilla de un mueble, de un escalón o de un techo: aprieta justo donde empieza, no donde cayó el paso.
                var a = h; var b = h + paso
                repeat(5) { val c = (a + b) / 2f; if (distinto(px + dx * c, pz + dz * c, n, x, z, bajo, techo)) b = c else a = c }
                if (!cabe(px, py, pz, dx, dz, a.coerceAtLeast(0.01f), n, x, z, r0) || !cabe(px, py, pz, dx, dz, b, n, x, z, r0)) return a
            }
            h += paso; x = px + dx * h; z = pz + dz * h; n = m; nivelFin = m; bajo = bajo1; techo = techo1
        }
        return tope
    }

    /** ¿Ya cambió de golpe lo que hay debajo o encima, viniendo de (ax, az)? */
    private fun distinto(x: Float, z: Float, n: Int, ax: Float, az: Float, bajo: Float, techo: Float): Boolean {
        val m = Nivel3d.cruzar(t, n, ax, az, x, z)
        return abs(t.suelo(m, x, z) + o.bulto(m, x, z) - bajo) > RELIEVE || abs(o.techoBajo(m, x, z) - techo) > RELIEVE
    }

    /** ¿Cabe a los [h] metros, viniendo de (ax, az) en el piso [n]? Si cabe, anota el piso y lo que aprieta la pendiente. */
    private fun cabe(px: Float, py: Float, pz: Float, dx: Float, dz: Float, h: Float, n: Int, ax: Float, az: Float, r0: Float): Boolean {
        val x = px + dx * h; val z = pz + dz * h; val m = Nivel3d.cruzar(t, n, ax, az, x, z)
        if (o.holgura(m, x, z) < min(RADIO, r0 + h * ABRE)) return false
        val piso = t.suelo(m, x, z); val mueble = o.bulto(m, x, z)
        if (mueble > MUEBLE_BAJO && py < piso + mueble + SOBRE_ALTO) return false
        val lo = max(desde, ((if (mueble > 0f) piso + mueble + SOBRE else piso + SOBRE_PISO) - py) / h)
        if (lo > maxima) return false
        val techo = o.techoBajo(m, x, z); val hi = min(hasta, (techo - AIRE - py) / h)
        if (hi < minima || lo > hi) return false
        desde = lo; hasta = hi; nivelFin = m; ultimoBajo = piso + mueble; ultimoTecho = techo
        return true
    }

    // ── A la altura de los ojos y desde arriba ──────────────────────────────
    private fun primera(dt: Float, s: Seguido3d, piso: Int) {
        pitch = acercar(pitch, pitchLibre, dt, 0.03f); cabeceo = pitch
        fov = acercar(fov, 1.05f, dt, 0.25f)
        val ojos = min(s.y + s.salto + s.ojos, o.techoBajo(piso, s.x, s.z) - AIRE)
        apuntar(0f)
        // Los ojos van un poco adelante del cuello, menos si hay una pared enfrente.
        val k = recorrer(s.x, ojos, s.z, piso, sin(yaw), -cos(yaw), 0.10f)
        x = s.x + sin(yaw) * k; z = s.z - cos(yaw) * k; y = ojos
        nivel = nivelFin; encima = true
    }

    private fun arriba(dt: Float, s: Seguido3d, piso: Int) {
        pitch = acercar(pitch, PITCH_ARRIBA + pitchLibre, dt, 0.12f); cabeceo = pitch
        fov = acercar(fov, 0.72f, dt, 0.3f)
        // No choca con nada: los muros se cortan al dibujar y los techos no se dibujan.
        val h = cos(pitch) * ALTO_ARRIBA
        x = s.x - sin(yaw) * h; z = s.z + cos(yaw) * h; y = s.y + 0.8f - sin(pitch) * ALTO_ARRIBA
        nivel = piso; encima = false
    }

    companion object {
        /** Plano cercano para el que están hechos los márgenes: con 0.08 la esquina de la pantalla queda a 13 cm de la lente. */
        const val PLANO_CERCANO = 0.08f
        /** La lente nunca queda a menos de esto de un muro. */
        const val RADIO = 0.14f
        /** Ni a menos de esto del techo. */
        const val AIRE = 0.20f
        const val PITCH_TERCERA = -0.10f
        const val PITCH_ARRIBA = -1.22f
        private const val FOV = 0.92f
        /** Metros detrás del jugador, y desde la cámara de arriba. */
        private const val LEJOS = 2.6f
        private const val ALTO_ARRIBA = 10.5f
        /** Con este lugar atrás ya va normal, y con este otro ya va sobre el hombro del todo. */
        private const val AMPLIO = 1.9f
        private const val ESTRECHO = 0.8f
        private const val OJOS = 1.50f
        private const val SUBE_APRETADO = 0.18f
        private const val HOMBRO = 0.30f
        private const val HOMBRO_APRETADO = 0.44f
        private const val LADOS = 0.66f
        private const val APRIETA = 0.22f
        private const val HOMBRO_TARDA = 0.13f
        /** Lo que procura dejar libre entre el hombro y la pared. */
        private const val COLCHON = 0.18f
        /** Más cerca que esto del cuerpo, ya no se le dibuja. */
        private const val ENCIMA = 0.46f
        private const val PEGADA = 0.06f
        private const val ESPERA = 0.2f
        private const val ESPERA_HOMBRO = 0.15f
        private const val ESPERA_DERECHO = 2f
        /** Con qué velocidad se acerca (m/s), y cuánto más por cada radián por segundo que se gira. */
        private const val ENTRA = 3.6f
        private const val ENTRA_GIRANDO = 4f
        /** Un poco más rápido que lo que se cuenta al anticipar, para llegar. */
        private const val AL_PASO = 1.15f
        /** Pasa un poco más arriba o más abajo de lo justo: lo que viene nunca se adivina exacto. */
        private const val DE_MAS = 0.05f
        private const val MIRADAS = 5
        private const val ASIENTA = 0.05f
        /** Lo que debe verse del jugador hacia el lado contrario del hombro. */
        private const val MEDIO_CUERPO = 0.10f
        /** Cuánto se abre la esfera por cada metro cuando sale pegada a un marco. */
        private const val ABRE = 0.7f
        /** Lo más que la lente se aparta (radianes) de donde la pondría la mirada. */
        private const val TORCIDA = 0.30f
        /** La que ya está lejos aguanta un poco más antes de acercarse: pasar un instante sobre un barandal no la mete y la saca. */
        private const val AGUANTA = 0.10f
        /** Desnivel a partir del cual se busca la orilla exacta. */
        private const val RELIEVE = 0.15f
        private const val CEDE = 0.35f
        /** Por encima de un mueble de hasta esta altura se pasa; los demás tapan como un muro. */
        private const val MUEBLE_BAJO = 1.25f
        private const val SOBRE = 0.14f
        /** Sobre uno alto solo cuando el jugador está mucho más arriba, como en una escalera: si no, el mueble quedaría en medio. */
        private const val SOBRE_ALTO = 0.35f
        private const val SOBRE_PISO = 0.22f
        private const val TOPE = 100f
        private const val FOV_HORIZONTAL_MINIMO = (56 * PI / 180).toFloat()
    }
}
