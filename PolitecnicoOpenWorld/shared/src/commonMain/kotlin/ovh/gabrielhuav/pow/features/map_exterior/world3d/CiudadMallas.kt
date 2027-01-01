package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

// Convierte una zona del plano (CiudadPlan) en una malla. Corre en segundo plano, una zona a la vez.

class CiudadMallas(private val plan: CiudadPlan, private val kit: (String) -> Modelo3d?) {

    fun construir(ix: Int, iz: Int): MallaLista {
        val x0 = ix * CiudadPlan.ZONA; val z0 = iz * CiudadPlan.ZONA
        val m = Malla3d(x0, z0, plan.faroles(ix, iz))
        terreno(m, ix, iz, x0, z0)
        val zona = plan.zona(ix, iz) ?: return m.lista()
        for (i in 0 until zona.tramos.n step 3) tramo(m, zona.tramos[i], zona.tramos[i + 1], zona.tramos[i + 2])
        for (c in zona.cruces) cruce(m, c)
        for (p in zona.pintas) pinta(m, p)
        for (h in zona.huellas) huella(m, h)
        for (l in zona.lotes) lote(m, l)
        for (c in zona.cables) cable(m, c)
        for (o in zona.objetos) if (!m.llena && !o.tirado) (kit(o.dibujo) ?: kit(o.modelo))?.let {
            val poste = o.modelo in POSTES
            m.modelo(it, o.x, o.y, o.z, o.rumbo, o.k, o.tinte, o.detalle || poste)
            piel(m, o.modelo, o.x, o.y, o.z, o.rumbo, o.k)
            if (poste) m.prisma(Capa.LEJOS, Celda.concreto, o.x, o.z, o.y, o.y + it.parte.max[1] * 0.97f, 0.1f, 0xCFC8BC, tapa = false)
        }
        return m.lista()
    }

    /** Suelo de fondo: tapa lo que no cubren calles, lotes ni parques. Bajo la orilla de un campus sigue un poco, más hondo que su suelo, para que no se vea el cielo por la rendija. */
    private fun terreno(m: Malla3d, ix: Int, iz: Int, x0: Float, z0: Float) {
        // Una loseta de más por lado: la franja entre dos zonas la dibuja la primera.
        val n1 = LOSETAS + 1
        val usos = Array(n1 * n1) { plan.terreno(x0 + (it / n1 + 0.5f) * LOSETA, z0 + (it % n1 + 0.5f) * LOSETA) }
        val l = LuzPs1.ARRIBA
        val tapadas = BooleanArray(LOSETAS * LOSETAS) { tapado(x0 + it / LOSETAS * LOSETA, z0 + it % LOSETAS * LOSETA, LOSETA) }
        // Las esquinas que se ven se corren un poco: en cuadrícula exacta, el pasto y el cemento se cortaban en escuadra, a escalones de ocho metros.
        fun esquina(i: Int, j: Int, eje: Int): Float {
            val recta = if (eje == 0) x0 + i * LOSETA else z0 + j * LOSETA
            if (i !in 1 until LOSETAS || j !in 1 until LOSETAS) return recta
            for (a in i - 1..i) for (b in j - 1..j) if (tapadas[a * LOSETAS + b]) return recta
            return recta + (ArteCiudad.cual((ix * LOSETAS + i) * 73_856_093L xor (iz * LOSETAS + j) * 19_349_663L, 232 + eje, 100) / 50f - 1f) * CORRE_ESQUINA
        }
        fun loseta(i: Int, j: Int, n: Int, piso: ArteCiudad.Material) = cuadPiso(
            m, Capa.SUELO, piso.celda,
            floatArrayOf(
                esquina(i, j + n, 0), esquina(i, j + n, 1), 0f, 1f, esquina(i + n, j + n, 0), esquina(i + n, j + n, 1), 1f, 1f,
                esquina(i + n, j, 0), esquina(i + n, j, 1), 1f, 0f, esquina(i, j, 0), esquina(i, j, 1), 0f, 0f,
            ),
            -0.04f, piso.rgb, plan.predios,
        )
        for (i in 0 until LOSETAS) for (j in 0 until LOSETAS) {
            val a = x0 + i * LOSETA; val b = z0 + j * LOSETA
            val uso = usos[i * n1 + j]
            // Cuatro losetas iguales que ya quedan debajo de calles y casas van en una sola: ahí nadie ve la textura.
            val e = i / 2 * 2 * n1 + j / 2 * 2
            val junta = usos[e] == usos[e + 1] && usos[e] == usos[e + n1] && usos[e] == usos[e + n1 + 1] && (0..3).all { tapadas[(i / 2 * 2 + it / 2) * LOSETAS + j / 2 * 2 + it % 2] }
            if (!junta) loseta(i, j, 1, if (tapadas[i * LOSETAS + j]) bajoCalle(a, b, LOSETA) ?: uso.piso else uso.piso)
            if (junta && i % 2 == 0 && j % 2 == 0) loseta(i, j, 2, bajoCalle(a, b, LOSETA * 2f) ?: uso.piso)
            if (usos[(i + 1) * n1 + j] != uso) franjaDeTerreno(m, esquina(i + 1, j, 0), esquina(i + 1, j, 1), esquina(i + 1, j + 1, 0), esquina(i + 1, j + 1, 1), uso, usos[(i + 1) * n1 + j])
            if (usos[i * n1 + j + 1] != uso) franjaDeTerreno(m, esquina(i, j + 1, 0), esquina(i, j + 1, 1), esquina(i + 1, j + 1, 0), esquina(i + 1, j + 1, 1), uso, usos[i * n1 + j + 1])
            // Junto a una calle la rendija se ve contra el asfalto: de pasto parecía una raya amarilla pintada.
            if (enOrilla(a, b)) {
                val calle = plan.rejilla.cerca(a + LOSETA / 2f, b + LOSETA / 2f, LOSETA)
                m.cuad(Capa.SUELO, if (calle) Celda.asfalto else Celda.pasto, a, BAJO_CAMPUS, b + LOSETA, a + LOSETA, BAJO_CAMPUS, b + LOSETA, a + LOSETA, BAJO_CAMPUS, b, a, BAJO_CAMPUS, b, if (calle) 0xAEB1B8 else 0xD8D2B0, l)
            }
        }
        // Hierba y maleza donde no está encementado; en los patios, coladeras, remiendos y manchas de humedad.
        val az = Azar(RejillaCalles.clave(ix, iz) * 41 + 3)
        for (k in usos.indices) {
            if (k / n1 == LOSETAS || k % n1 == LOSETAS) continue
            if (usos[k] == ArteCiudad.Terreno.PATIO) {
                if (az.prob(0.28f)) manchaDePatio(m, x0 + (k / n1 + 0.5f) * LOSETA, z0 + (k % n1 + 0.5f) * LOSETA, az)
                continue
            }
            val x = x0 + (k / n1 + az.f()) * LOSETA; val z = z0 + (k % n1 + az.f()) * LOSETA; val cual = az.de(HIERBAS); val giro = az.entre(0f, 6.28f)
            if (plan.pelon(x, z)) kit(cual)?.let { m.modelo(it, x, -0.04f, z, giro, az.entre(0.8f, 1.3f), detalle = true) }
        }
        // El canto del terreno visto desde el campus.
        for (o in plan.orillas) {
            val n = max(1, (sqrt((o[2] - o[0]) * (o[2] - o[0]) + (o[3] - o[1]) * (o[3] - o[1])) / LOSETA).toInt())
            for (k in 0 until n) {
                val ax = o[0] + (o[2] - o[0]) * k / n; val z = o[1] + (o[3] - o[1]) * k / n; val bx = o[0] + (o[2] - o[0]) * (k + 1) / n; val zb = o[1] + (o[3] - o[1]) * (k + 1) / n
                if (CiudadPlan.indice((ax + bx) / 2f) == ix && CiudadPlan.indice((z + zb) / 2f) == iz) m.pared(Capa.SUELO, Celda.concreto, ax, z, bx, zb, BAJO_CAMPUS, -0.04f, 0xB8B0A0, 0, 0f, 0f, 1f, 0.1f)
            }
        }
    }

    /** ¿Nada del terreno asoma en el cuadro de [lado] metros que empieza en (x, z)? */
    private fun tapado(x: Float, z: Float, lado: Float): Boolean =
        (0 until 64).none { plan.asoma(x + (it / 8 + 0.5f) * lado / 8f, z + (it % 8 + 0.5f) * lado / 8f) } && (0 until 81).none { plan.asoma(x + (it / 9) * lado / 8f, z + (it % 9) * lado / 8f) }

    /** Lo que trae cualquier patio de cemento en el piso. Solo de cerca. */
    private fun manchaDePatio(m: Malla3d, x: Float, z: Float, az: Azar) {
        if (!plan.pelon(x, z)) return
        val cual = az.n(5); val a = if (cual == 0) 0.45f else az.entre(0.4f, 0.8f); val b = if (cual == 0) 0.45f else a * 0.8f
        if (cual == 4) { kit("maleza")?.let { m.modelo(it, x, -0.04f, z, az.entre(0f, 6.28f), az.entre(0.35f, 0.6f), detalle = true) }; return }
        // Calcas de orilla rota: con una textura de piso completa el remiendo era un rectángulo perfecto.
        val celda = when (cual) { 0 -> Celda.coladera; 1 -> Celda.parche_asfalto; else -> Celda.mancha_aceite }
        cuadPiso(m, Capa.DETALLE, celda, floatArrayOf(x - a, z + b, 0f, 1f, x + a, z + b, 1f, 1f, x + a, z - b, 1f, 0f, x - a, z - b, 0f, 0f), -0.02f, 0xD6D2CA, plan.predios)
    }

    /**
     * Donde cambia el terreno, una orilla chueca de tierra: dos pisos no se cortan con regla. Solo donde asoma, y de cerca. Contra el cemento es
     * un hilo de 10 a 40 cm y entre pasto verde y seco llega a 1.1 m: más ancha parecía un camino que no va a ningún lado.
     */
    private fun franjaDeTerreno(m: Malla3d, ax: Float, az: Float, bx: Float, bz: Float, uno: ArteCiudad.Terreno, otro: ArteCiudad.Terreno) {
        if ((0..4).none { plan.pelon(ax + (bx - ax) * it / 4f, az + (bz - az) * it / 4f) }) return
        val largo = sqrt((bx - ax) * (bx - ax) + (bz - az) * (bz - az)); val dx = (bx - ax) / largo; val dz = (bz - az) / largo
        val cemento = uno == ArteCiudad.Terreno.PATIO || otro == ArteCiudad.Terreno.PATIO
        fun chueco(x: Float, z: Float, lado: Int): Float { val s = ArteCiudad.cual((x * 4f).toLong() * 73_856_093L xor (z * 4f).toLong(), 230 + lado, 100) / 100f; return if (cemento) 0.05f + 0.15f * s else 0.15f + 0.4f * s }
        val a0 = chueco(ax, az, 0); val a1 = chueco(ax, az, 1); val b0 = chueco(bx, bz, 0); val b1 = chueco(bx, bz, 1)
        val p = floatArrayOf(ax - dz * a0, az + dx * a0, 0f, 0.2f, bx - dz * b0, bz + dx * b0, 1f, 0.2f, bx + dz * b1, bz - dx * b1, 1f, 0f, ax + dz * a1, az - dx * a1, 0f, 0f)
        cuadPiso(m, Capa.DETALLE, ArteCiudad.TRANSICION.celda, p, -0.03f, ArteCiudad.TRANSICION.rgb, plan.predios)
    }

    /** El asfalto de la calle que pasa sobre este cuadro. El terreno queda a 4 cm: del mismo material, lo que de lejos se asome entre el asfalto no parpadea de otro color. */
    private fun bajoCalle(x: Float, z: Float, lado: Float): ArteCiudad.Material? {
        for (k in 0 until 16) {
            val px = x + (k / 4 + 0.5f) * lado / 4f; val pz = z + (k % 4 + 0.5f) * lado / 4f
            if (plan.rejilla.enArroyo(px, pz)) return plan.suelos.arroyo(plan.rejilla.calleEn(px, pz, true))
        }
        return null
    }

    /** ¿La orilla de un campus pasa por esta loseta o a menos de [RENDIJA] metros? */
    private fun enOrilla(x: Float, z: Float): Boolean = plan.orillas.any { o ->
        CorteSuelo.tramosFuera(o[0], o[1], o[2], o[3], listOf(floatArrayOf(x - RENDIJA, z - RENDIJA, x + LOSETA + RENDIJA, z - RENDIJA, x + LOSETA + RENDIJA, z + LOSETA + RENDIJA, x - RENDIJA, z + LOSETA + RENDIJA))) != ENTERO
    }

    /** Cuadro plano (x, z, u, v por esquina) sin lo que tapan los [huecos]. */
    private fun cuadPiso(m: Malla3d, capa: Int, celda: Celda, p: FloatArray, y: Float, rgb: Int, huecos: List<FloatArray>) {
        for (r in CorteSuelo.restar(p, 4, huecos)) m.retazo(capa, celda, r, y, rgb)
    }

    /** Lo mismo para una banqueta o un andador: además sin islotes ni púas donde los corta el arroyo. */
    private fun cuadPavimento(m: Malla3d, celda: Celda, p: FloatArray, y: Float, rgb: Int, huecos: List<FloatArray>) {
        val l = CorteSuelo.restar(p, 4, huecos)
        pulidas = l.size != 1 || l[0] !== p || abs(PulidoSuelo.area(p)) < PulidoSuelo.ISLOTE
        if (!pulidas) { m.retazo(Capa.SUELO, celda, p, y, rgb); return }
        pisos.clear()
        for (r in l) {
            val q = PulidoSuelo.sinPuas(r, p, huecos) ?: continue
            var x = 0f; var z = 0f
            for (i in q.indices step 4) { x += q[i]; z += q[i + 1] }
            if (PulidoSuelo.islote(x * 4f / q.size, z * 4f / q.size, plan, isla)) { tapar(m); continue }
            pisos.add(q); m.retazo(Capa.SUELO, celda, q, y, rgb)
        }
    }

    private val isla = FloatArray(4)

    /** En lugar del islote, asfalto de la calle de al lado: va debajo de los arroyos y solo asoma por el hueco. */
    private fun tapar(m: Malla3d) {
        val ci = plan.rejilla.calleEn((isla[0] + isla[2]) / 2f, (isla[1] + isla[3]) / 2f, conArroyo = true)
        if (ci < 0) return
        val piso = plan.suelos.arroyo(ci); val u = min(1f, (isla[2] - isla[0]) / 8f); val v = min(1f, (isla[3] - isla[1]) / 8f)
        cuadPiso(m, Capa.SUELO, piso.celda, floatArrayOf(isla[0], isla[3], 0f, v, isla[2], isla[3], u, v, isla[2], isla[1], u, 0f, isla[0], isla[1], 0f, 0f), BAJO_ARROYO, piso.rgb, plan.predios)
    }

    /** Lo que quedó de la última banqueta, si hubo que cortarla o limpiarla: su guarnición va solo ahí. */
    private val pisos = ArrayList<FloatArray>()
    private var pulidas = false

    /** ¿Hay banqueta de la última pieza pegada a (x, z)? */
    private fun quedaPiso(x: Float, z: Float): Boolean = pisos.any { p ->
        p.indices.any { it % 4 == 0 && distancia2Segmento(x, z, p[it], p[it + 1], p[(it + 4) % p.size], p[(it + 5) % p.size]) < 0.0025f }
    }

    // ── Calles ──────────────────────────────────────────────────────────────
    private val a = FloatArray(4)

    /** Punto del segmento [i] de la calle a fracción [f], corrido [d] metros a la derecha. */
    private fun punto(c: Calle3d, i: Int, f: Float, d: Float, o: Int) {
        val k = i * 2
        val ax = c.p[k] + c.inglete[k] * d; val az = c.p[k + 1] + c.inglete[k + 1] * d
        val bx = c.p[k + 2] + c.inglete[k + 2] * d; val bz = c.p[k + 3] + c.inglete[k + 3] * d
        a[o] = ax + (bx - ax) * f; a[o + 1] = az + (bz - az) * f
    }

    private fun franja(
        m: Malla3d, capa: Int, celda: Celda, c: Calle3d, i: Int, f0: Float, f1: Float, d0: Float, d1: Float, y: Float, rgb: Int, u0: Float, v0: Float, u1: Float, v1: Float,
        sin: List<FloatArray> = plan.predios, pavimento: Boolean = false,
    ) {
        // d0 (izquierda) y d1 (derecha) vistos en el sentido de la calle; el frente del cuadro mira hacia arriba.
        punto(c, i, f0, d0, 0); val ax = a[0]; val az = a[1]
        punto(c, i, f0, d1, 0); val bx = a[0]; val bz = a[1]
        punto(c, i, f1, d1, 0); val cx = a[0]; val cz = a[1]
        punto(c, i, f1, d0, 0)
        val p = floatArrayOf(ax, az, u0, v1, bx, bz, u1, v1, cx, cz, u1, v0, a[0], a[1], u0, v0)
        if (pavimento) cuadPavimento(m, celda, p, y, rgb, sin) else cuadPiso(m, capa, celda, p, y, rgb, sin)
    }

    /** Ocho lados de un cruce (x, z, radio, calle), con su radio por [k]. */
    private fun octagono(c: FloatArray, k: Float): FloatArray {
        val r = c[2] * 1.1f * k
        return FloatArray(16) { val t = (it / 2 + 0.5f) * 0.7853982f; if (it % 2 == 0) c[0] + kotlin.math.cos(t) * r else c[1] + kotlin.math.sin(t) * r }
    }

    /**
     * Lo que no pisa un arroyo de material [piso]: los campus y el cruce cercano, si es de otro material. Van a un centímetro uno del otro y
     * de lejos parpadean. Se mete un poco debajo del cruce para que no quede rendija.
     */
    private fun huecosDeCruce(x: Float, z: Float, piso: ArteCiudad.Material): List<FloatArray> {
        val l = plan.crucesCerca(x, z, ALCANCE_PIEZA).filter { plan.suelos.arroyo(it[3].toInt()) != piso }
        return if (l.isEmpty()) plan.predios else plan.predios + l.map { octagono(it, 0.93f) }
    }

    /** Lo que una banqueta o un andador no pisa: los campus y el arroyo de las otras calles. Se llena para cada pieza. */
    private val huecos = ArrayList<FloatArray>()

    private fun huecosDe(c: Calle3d, ci: Int, i: Int, f: Float, d: Float): List<FloatArray> {
        huecos.clear(); huecos.addAll(plan.predios)
        punto(c, i, f, d, 2)
        plan.rejilla.arroyosCerca(a[2], a[3], ALCANCE_PIEZA, ci, huecos)
        return huecos
    }

    private fun tramo(m: Malla3d, ci: Int, i: Int, k: Int) {
        val c = plan.calles[ci]
        val n = CiudadPlan.piezas(c.p[i * 2], c.p[i * 2 + 1], c.p[i * 2 + 2], c.p[i * 2 + 3])
        val f0 = k / n.toFloat(); val f1 = (k + 1) / n.toFloat()
        val par = (k + i) and 1
        if (c.tipo == TipoCalle.PEATONAL) {
            franja(m, Capa.SUELO, plan.suelos.acera(ci), c, i, f0, f1, -c.mitad, c.mitad, plan.suelos.altoAcera(ci), 0xE8DCCB, 0f, par * 0.5f, 1f, par * 0.5f + 0.5f, huecosDe(c, ci, i, (f0 + f1) / 2f, 0f), true)
            return
        }
        // Un poco azulado: la luz de la tarde ya es cálida y con un gris neutro el asfalto parecía tierra.
        val piso = plan.suelos.arroyo(ci); val y = plan.suelos.altoArroyo(ci)
        // Cada 8 metros la textura empieza otra vez: se voltea al azar a lo largo y a lo ancho, que si no la misma grieta marca el paso.
        val vuelta = ArteCiudad.cual(c.id * 31 + i * 7L + ((k + i) shr 1), 241, 4)
        val u0 = (vuelta and 1).toFloat(); val u1 = 1f - u0; val v0 = if (vuelta < 2) par * 0.5f else 1f - par * 0.5f; val v1 = if (vuelta < 2) v0 + 0.5f else v0 - 0.5f
        punto(c, i, (f0 + f1) / 2f, 0f, 0)
        val sin = huecosDeCruce(a[0], a[1], piso)
        franja(m, Capa.SUELO, piso.celda, c, i, f0, f1, -c.mitad, 0f, y, piso.rgb, u0, v0, 0.5f, v1, sin)
        franja(m, Capa.SUELO, piso.celda, c, i, f0, f1, 0f, c.mitad, y, piso.rgb, 0.5f, v0, u1, v1, sin)
        val largo = (c.largo[i + 1] - c.largo[i]) / n
        if (c.tipo != TipoCalle.SERVICIO && par == 0) {
            punto(c, i, (f0 + f1) / 2f, 0f, 0)
            if (plan.rejilla.borde(a[0], a[1], ci) > 4f) {
                val fin = f0 + (f1 - f0) * min(1f, 2.4f / largo)
                val doble = c.tipo == TipoCalle.AVENIDA
                franja(m, Capa.MARCAS, if (doble) Celda.raya_blanca else Celda.raya_amarilla, c, i, f0, fin, -0.08f, 0.08f, y + 0.012f, 0xFFFFFF, 0.4f, 0f, 0.6f, 1f)
            }
        }
        remiendo(m, c, ci, i, k, (f0 + f1) / 2f, y, sin)
        if (c.tipo == TipoCalle.SERVICIO && c.acera <= 0f) for (lado in intArrayOf(-1, 1)) bordillo(m, c, ci, i, f0, f1, lado)
        if (c.acera <= 0f) return
        for (lado in intArrayOf(-1, 1)) banqueta(m, c, ci, i, k, f0, f1, lado, largo, par)
    }

    /** La calle de servicio no lleva banqueta: un cordón de concreto separa su asfalto del pasto. Solo de cerca, y nunca donde entra otra calle. */
    private fun bordillo(m: Malla3d, c: Calle3d, ci: Int, i: Int, f0: Float, f1: Float, lado: Int) {
        val d = lado * (c.mitad + BORDILLO / 2f)
        for (k in 0..4) { punto(c, i, f0 + (f1 - f0) * k / 4f, d, 2); if (plan.rejilla.borde(a[2], a[3], ci) < 0.3f || !plan.asoma(a[2], a[3]) && !plan.excluido(a[2], a[3])) return }
        if (plan.crucesCerca(a[2], a[3], ALCANCE_PIEZA).any { (it[0] - a[2]) * (it[0] - a[2]) + (it[1] - a[3]) * (it[1] - a[3]) < (it[2] * 1.1f + BORDILLO) * (it[2] * 1.1f + BORDILLO) }) return
        val x = lado * (c.mitad - 0.03f); val z = lado * (c.mitad + BORDILLO)
        franja(m, Capa.DETALLE, Celda.guarnicion_gris, c, i, f0, f1, min(x, z), max(x, z), ALTO_BORDILLO, 0xE8E4DA, 0f, 0f, 0.1f, 1f)
    }

    /** De vez en cuando el arroyo trae un parche más negro o una mancha de aceite. */
    private fun remiendo(m: Malla3d, c: Calle3d, ci: Int, i: Int, k: Int, f: Float, y: Float, sin: List<FloatArray>) {
        val s = c.id * 17 + i * 101L + k; val cual = ArteCiudad.cual(s, 244, 14)
        if (cual > 1 || c.mitad < 2.6f) return
        punto(c, i, f, (ArteCiudad.cual(s, 245, 100) / 50f - 1f) * (c.mitad - 1.4f), 0)
        if (plan.rejilla.borde(a[0], a[1], ci) < 1.2f) return
        val r = if (cual == 0) 1f else 0.7f; val x = a[0]; val z = a[1]
        cuadPiso(m, Capa.MARCAS, if (cual == 0) Celda.parche_asfalto else Celda.mancha_aceite, floatArrayOf(x - r, z + r, 0f, 1f, x + r, z + r, 1f, 1f, x + r, z - r, 1f, 0f, x - r, z - r, 0f, 0f), y + 0.012f, 0xFFFFFF, sin)
    }

    private fun libre(c: Calle3d, ci: Int, i: Int, f: Float, d: Float): Boolean {
        punto(c, i, f, d, 2)
        return plan.rejilla.borde(a[2], a[3], ci) > 0f
    }

    /** ¿Ninguna otra banqueta llega a la orilla [d] de esta pieza? Ni la de la misma calle donde dobla. */
    private fun sola(c: Calle3d, ci: Int, i: Int, f0: Float, f1: Float, d: Float): Boolean {
        if (f0 <= 0f || f1 >= 1f) return false
        for (k in 0..2) { punto(c, i, f0 + (f1 - f0) * k / 2f, d, 2); if (plan.rejilla.borde(a[2], a[3], ci) < SIN_VECINAS) return false }
        return true
    }

    /** Lo que se ensancha una banqueta para alcanzar a la de la calle de junto: entre las dos asomaba una rayita de pasto. */
    private fun rendija(c: Calle3d, ci: Int, i: Int, f0: Float, f1: Float, d: Float): Float {
        var r = 0f
        for (k in 0..2) {
            punto(c, i, f0 + (f1 - f0) * k / 2f, d, 2)
            val otra = plan.rejilla.calleEn(a[2], a[3], excepto = ci)
            if (otra < 0) continue
            val falta = plan.rejilla.borde(a[2], a[3], ci) - plan.calles[otra].acera
            if (falta > 0f && falta < RENDIJA_ACERA) r = max(r, falta + 0.06f)
        }
        return r
    }

    private fun banqueta(m: Malla3d, c: Calle3d, ci: Int, i: Int, k: Int, f0: Float, f1: Float, lado: Int, largo: Float, par: Int) {
        val dm = lado * (c.mitad + c.acera * 0.4f)
        val a0 = libre(c, ci, i, f0, dm); val a1 = libre(c, ci, i, f1, dm)
        if (!a0 && !a1) return
        var g0 = f0; var g1 = f1
        if (a0 != a1) {
            // La orilla de la otra calle cae dentro de la pieza: se busca por bisección para cortar justo ahí.
            var lo = f0; var hi = f1
            repeat(6) { val mid = (lo + hi) / 2f; if (libre(c, ci, i, mid, dm) == a0) lo = mid else hi = mid }
            if (a0) g1 = lo else g0 = hi
        }
        if ((g1 - g0) * largo < 0.02f * (f1 - f0)) return
        val y = plan.suelos.altoAcera(ci)
        val d0 = lado * c.mitad; val d1 = lado * (c.mitad + c.acera + rendija(c, ci, i, g0, g1, lado * (c.mitad + c.acera)))
        val vieja = Azar(c.id * 7 + i * 13L + k * 3L + lado)
        val gastada = vieja.f()
        val losa = plan.suelos.acera(ci).let { if (gastada < 0.07f && sola(c, ci, i, f0, f1, d1)) ArteCiudad.rota(it) else it }
        val rgb = ArteCiudad.tinteDeBanqueta(plan.suelos.acera(ci), gastada < 0.2f)
        // Las losas de concreto miden 1 x 2 m; los demás materiales llenan la celda en cada pieza, que estirados parecen grava.
        val largas = losa == Celda.banqueta || losa == Celda.piso_banqueta_rota_raices; val v = if (largas) par * 0.5f else 0f; val w = if (largas) v + 0.5f else 1f
        val sin = huecosDe(c, ci, i, (g0 + g1) / 2f, (d0 + d1) / 2f)
        val u = abs(d1 - d0) / 4f
        if (lado > 0) franja(m, Capa.SUELO, losa, c, i, g0, g1, d0, d1, y, rgb, 0f, v, u, w, sin, true)
        else franja(m, Capa.SUELO, losa, c, i, g0, g1, d1, d0, y, rgb, 0f, v, u, w, sin, true)
        // Guarnición: amarilla solo en las esquinas; lo demás, concreto.
        val amarilla = a0 != a1
        val cel = if (amarilla) Celda.guarnicion else Celda.guarnicion_gris
        punto(c, i, if (lado > 0) g0 else g1, d0, 0); val px = a[0]; val pz = a[1]
        punto(c, i, if (lado > 0) g1 else g0, d0, 0)
        // Vista desde el arroyo: en el lado derecho la calle avanza hacia la derecha… el muro mira a la calle.
        val dx = px - a[0]; val dz = pz - a[1]; val t = CorteSuelo.tramosFuera(a[0], a[1], px, pz, sin)
        for (q in t.indices step 2) {
            val x0 = a[0] + dx * t[q]; val z0 = a[1] + dz * t[q]; val x1 = a[0] + dx * t[q + 1]; val z1 = a[1] + dz * t[q + 1]
            if (pulidas && !quedaPiso((x0 + x1) / 2f, (z0 + z1) / 2f)) continue
            m.pared(Capa.SUELO, cel, x0, z0, x1, z1, -0.02f, y, if (amarilla) 0xE4DCC4 else 0xF4EFE4, 0, t[q], 0f, t[q + 1], 0.45f)
        }
    }

    private fun cruce(m: Malla3d, c: FloatArray) {
        val piso = plan.suelos.arroyo(c[3].toInt())
        m.piso(Capa.SUELO, piso.celda, octagono(c, 1f), SuelosCiudad.ALTO_CRUCE, piso.rgb, 8f, plan.predios)
    }

    private fun pinta(m: Malla3d, p: Pinta3d) {
        val lx = -p.dz; val lz = p.dx
        val a2 = p.ancho / 2f; val l2 = p.largo / 2f
        val y = p.y
        val ax = p.x - lx * a2 - p.dx * l2; val az = p.z - lz * a2 - p.dz * l2
        val bx = p.x + lx * a2 - p.dx * l2; val bz = p.z + lz * a2 - p.dz * l2
        val cx = p.x + lx * a2 + p.dx * l2; val cz = p.z + lz * a2 + p.dz * l2
        val dx = p.x - lx * a2 + p.dx * l2; val dz = p.z - lz * a2 + p.dz * l2
        cuadPiso(m, Capa.MARCAS, p.celda, floatArrayOf(ax, az, 0f, 1f, bx, bz, 1f, 1f, cx, cz, 1f, 0f, dx, dz, 0f, 0f), y, p.rgb, plan.predios)
    }

    private fun cable(m: Malla3d, c: Cable3d) {
        for (h in ALTURAS_CABLE) {
            var px = c.ax; var pz = c.az; var py = h
            for (k in 1..5) {
                val f = k / 5f
                val x = c.ax + (c.bx - c.ax) * f; val z = c.az + (c.bz - c.az) * f
                val y = h - 3.2f * f * (1f - f)
                m.cuad(Capa.RECORTE, Celda.negro, px, py - 0.05f, pz, x, y - 0.05f, z, x, y, z, px, py, pz, 0x55555A, 1f)
                px = x; pz = z; py = y
            }
        }
    }

    // ── Construcciones ──────────────────────────────────────────────────────
    private fun lote(m: Malla3d, l: Lote) {
        val az = l.azar()
        when (l.uso) {
            UsoLote.BARDA -> barda(m, l, az)
            UsoLote.BODEGA -> bodega(m, l, az)
            else -> casa(m, l, az)
        }
    }

    private fun casa(m: Malla3d, l: Lote, az: Azar) {
        val e = l.esquinas
        val y0 = -0.04f; val h = l.alto + CiudadPlan.ALTO_ACERA
        val edificio = l.uso == UsoLote.EDIFICIO
        val fachada = l.fachada; val color = ArteCiudad.pintura(fachada, l.semilla, l.tono); val altos = ArteCiudad.altos(fachada)
        val modulos = Lote.modulos(l.ancho)
        val negocioEn = if (l.uso == UsoLote.NEGOCIO) az.n(modulos) else if (edificio) modulos / 2 else -1
        val vanos = ArteCiudad.ventanas(l.semilla, edificio)
        // Ningún local sale dos veces en el mismo frente.
        val puestos = HashSet<Celda>()
        fun local(): Celda { var k = NEGOCIOS.indexOf(az.de(NEGOCIOS)); while (!puestos.add(NEGOCIOS[k])) k = (k + 1) % NEGOCIOS.size; return NEGOCIOS[k] }
        val balconEn = ArteCiudad.cual(l.semilla, 213, modulos)
        for (i in 0 until modulos) {
            val f0 = i / modulos.toFloat(); val f1 = (i + 1) / modulos.toFloat()
            val ax = e[0] + (e[2] - e[0]) * f0; val azz = e[1] + (e[3] - e[1]) * f0
            val bx = e[0] + (e[2] - e[0]) * f1; val bz = e[1] + (e[3] - e[1]) * f1
            val abajo = when {
                l.cara == 0 && l.enMural(i) -> l.ilustrado!!
                i == negocioEn && edificio -> ArteCiudad.de(fachada.puerta, l.semilla, 214).let { if (it == Celda.entrada_deptos && !l.rotulado) fachada.liso else it }
                l.uso == UsoLote.NEGOCIO && (i == negocioEn || az.prob(0.35f)) -> local()
                edificio && az.prob(0.45f) -> local()
                edificio && !l.interior && i % 2 == 0 && ArteCiudad.cual(l.semilla, 228, 3) == 0 -> Celda.obj_cortina_metalica_cerrada
                !edificio && l.esPuerta(i) -> ArteCiudad.de(fachada.puerta, l.semilla, 214)
                // La casa vistosa repite su dibujo un módulo sí y otro no, aunque su fachada pida muro liso en lo demás.
                l.vestido != null && !edificio && i % 2 == 0 -> fachada.puerta[0]
                else -> ArteCiudad.de(fachada.bajo, l.semilla, 215 + i % 3).let { if (it == Celda.bajo_local_vacio && !puestos.add(it)) Celda.bajo_ventana_reja else it }
            }
            val pared = if (abajo == Celda.obj_porton_cochera) fachada.liso else abajo
            val tinte = if (abajo in DE_NEGOCIO || abajo == l.ilustrado) 0xFFFFFF else if (pared == fachada.liso) ArteCiudad.tinteDeMuro(pared, color) else ArteCiudad.tinte(pared, color, fachada.propio)
            if (pared == fachada.liso) {
                // Muro liso: lo que se abre en él va recortado y encima.
                vano(m, if (i == negocioEn) ArteCiudad.entrada(l.semilla) else if (pared == abajo) una(vanos, l.semilla, i, 0) else ArteCiudad.porton(l.semilla), ax, azz, bx, bz, CiudadPlan.ALTO_ACERA)
                if (!l.interior) m.pared(Capa.DETALLE, Celda.pintura, ax + l.nx * 0.02f, azz + l.nz * 0.02f, bx + l.nx * 0.02f, bz + l.nz * 0.02f, CiudadPlan.ALTO_ACERA, 0.72f, ArteCiudad.guardapolvo(l.semilla))
            }
            if (l.cara == 0 && l.enMural(i)) mural(m, l, i, ax, azz, bx, bz, CiudadPlan.ALTO_ACERA - 0.02f, CiudadPlan.ALTO_ACERA + Lote.ALTO_PISO)
            else modulo(m, l.semilla, pared, ax, azz, bx, bz, CiudadPlan.ALTO_ACERA - 0.02f, CiudadPlan.ALTO_ACERA + Lote.ALTO_PISO, tinte, Marca3d.VENTANA, luzAbajo = 0.86f)
            for (p in 1 until l.pisos) {
                val y = CiudadPlan.ALTO_ACERA + p * Lote.ALTO_PISO; val conBalcon = l.balcon && p == 1 && i == balconEn
                // La casa de block que espera otro piso: el último va en obra negra.
                if (fachada.liso == Celda.block && p == l.pisos - 1) {
                    m.pared(Capa.SOLIDO, Celda.alto_obra_negra, ax + l.nx * SALE_VANO, azz + l.nz * SALE_VANO, bx + l.nx * SALE_VANO, bz + l.nz * SALE_VANO, y, y + Lote.ALTO_PISO, 0xFFFFFF)
                    continue
                }
                if (fachada.alto.isEmpty() && !conBalcon) {
                    vano(m, una(vanos, l.semilla, i, p), ax, azz, bx, bz, y)
                    continue
                }
                val arriba = if (conBalcon) fachada.balcon!! else if (modulos > 4) ArteCiudad.alterna(altos, l.semilla, i, p) else una(altos, l.semilla, i, p)
                val (u0, u1) = if (ArteCiudad.cual(l.semilla, 240 + i, 2) == 0) DERECHA else VOLTEADA
                val sx = if (conBalcon) l.nx * SALE_VANO else 0f; val sz = if (conBalcon) l.nz * SALE_VANO else 0f
                modulo(m, l.semilla, arriba, ax + sx, azz + sz, bx + sx, bz + sz, y, y + Lote.ALTO_PISO, if (arriba == fachada.liso) ArteCiudad.tinteDeMuro(arriba, color) else ArteCiudad.tinte(arriba, color, fachada.propio), if (az.prob(0.6f)) Marca3d.VENTANA else 0, u0, 0f, u1, 1f)
                if (arriba == fachada.liso) vano(m, una(vanos, l.semilla, i, p), ax, azz, bx, bz, y)
            }
            if (abajo in CON_TOLDO && az.prob(0.75f)) toldo(m, l, ax, azz, bx, bz, az)
            sacan(m, abajo, l, ax, azz, bx, bz, az)
            if (!l.interior) rampa(m, l, abajo, ax, azz, bx, bz)
            if (!l.interior) letrero(m, l, abajo, i, ax, azz, bx, bz)
        }
        if (fachada.alto.isEmpty() && l.pisos > 1) {
            val grande = ArteCiudad.seEstira(fachada.liso)
            if (edificio) losas(m, e[0], e[1], e[2], e[3], l.pisos, 0f)
            m.paredRepetida(Capa.SOLIDO, fachada.liso, e[0], e[1], e[2], e[3], CiudadPlan.ALTO_ACERA + Lote.ALTO_PISO, h, ArteCiudad.tinteDeMuro(fachada.liso, color), if (grande) 8f else 4f, if (grande) 6f else 3f)
        }
        // Lo que ya tapa la casa de junto no se dibuja.
        val muro = ArteCiudad.medianera(l.semilla, edificio); val deLado = ArteCiudad.colorDeCostado(l.semilla, l.tono, color)
        for (cara in 1..3) costado(m, l, cara, if (cara == 1) l.tapaDer else if (cara == 3) l.tapaIzq else 0f, muro, deLado, vanos)
        azotea(m, l, e, h, color, az)
    }

    /** Un módulo pintado. De cerca, su herrería, sus vidrios y sus puertas van encima con su propio color: el tinte de la pared los dejaba rosas o naranjas. En la espalda de una casa de adentro de la manzana no va ([conPiezas]). */
    private fun modulo(m: Malla3d, semilla: Long, c: Celda, ax: Float, az: Float, bx: Float, bz: Float, y0: Float, y1: Float, rgb: Int, marca: Int, u0: Float = 0f, v0: Float = 0f, u1: Float = 1f, v1: Float = 1f, luzAbajo: Float = 1f, conPiezas: Boolean = true) {
        m.pared(Capa.SOLIDO, c, ax, az, bx, bz, y0, y1, rgb, marca, u0, v0, u1, v1, luzAbajo)
        if (!conPiezas) return
        val cosas = ArteCiudad.PIEZAS[c] ?: return
        val dx = bx - ax; val dz = bz - az; val largo = sqrt(dx * dx + dz * dz)
        if (largo < 1f || v1 < 0.99f) return
        val sx = -dz / largo * 0.02f; val sz = dx / largo * 0.02f
        for (k in cosas.indices) {
            val q = cosas[k]; val f0 = (q.u0 - u0) / (u1 - u0); val f1 = (q.u1 - u0) / (u1 - u0); val a = min(f0, f1); val b = max(f0, f1); val volteado = f0 > f1
            m.pared(
                Capa.DETALLE, c, ax + dx * a + sx, az + dz * a + sz, ax + dx * b + sx, az + dz * b + sz, y1 - (y1 - y0) * q.v1, y1 - (y1 - y0) * q.v0,
                if (q.puerta) ArteCiudad.colorDePuerta(semilla) else 0xFFFFFF, marca, if (volteado) q.u1 else q.u0, q.v0, if (volteado) q.u0 else q.u1, q.v1,
            )
        }
    }

    /** Ventana o puerta [v] al centro del módulo de (ax, az) a (bx, bz), sobre un muro liso. [y] = nivel del piso. */
    private fun vano(m: Malla3d, v: ArteCiudad.Vano, ax: Float, az: Float, bx: Float, bz: Float, y: Float, marca: Int = Marca3d.VENTANA) {
        val dx = bx - ax; val dz = bz - az; val largo = sqrt(dx * dx + dz * dz)
        if (largo < 1.2f) return
        val k = min(1f, largo / 4f); val a = v.ancho * k / 2f / largo; val sx = -dz / largo * SALE_VANO; val sz = dx / largo * SALE_VANO
        m.pared(Capa.SOLIDO, v.celda, ax + dx * (0.5f - a) + sx, az + dz * (0.5f - a) + sz, ax + dx * (0.5f + a) + sx, az + dz * (0.5f + a) + sz, y + v.pie, y + v.alto, v.rgb, marca, v.u0, v.v0, v.u1, v.v1)
    }

    /** El canto de las losas de un edificio, piso por piso: sin esa raya un muro alto no dice cuánto mide. */
    private fun losas(m: Malla3d, ax: Float, az: Float, bx: Float, bz: Float, pisos: Int, desde: Float, hp: Float = Lote.ALTO_PISO, y0: Float = CiudadPlan.ALTO_ACERA) {
        val dx = bx - ax; val dz = bz - az; val largo = sqrt(dx * dx + dz * dz); val sx = -dz / largo * 0.02f; val sz = dx / largo * 0.02f
        for (p in 1 until pisos) { val y = y0 + p * hp; if (y > desde + 0.3f) m.pared(Capa.SOLIDO, Celda.pintura, ax + sx, az + sz, bx + sx, bz + sz, y - 0.14f, y + 0.1f, 0xA8A298) }
    }

    /** Una de las tres ventanas de la construcción: 60, 25 y 15 de cada cien. Cada columna tiene la suya y a veces un piso cambia. */
    private fun <T> una(l: List<T>, semilla: Long, modulo: Int, piso: Int): T {
        val v = ArteCiudad.cual(semilla, if (ArteCiudad.cual(semilla, 300 + modulo * 31 + piso, 4) == 0) 2000 + modulo * 31 + piso else 260 + modulo, 100)
        return l[(if (v < 60) 0 else if (v < 85) 1 else 2).coerceAtMost(l.size - 1)]
    }

    /**
     * Costado (1 y 3) o fondo (2) de una construcción. Va por módulos completos, con su ventana o su muro ya dibujados, y pintado del color de la casa;
     * si es de tabique o de block, el material con sus castillos y las ventanas encima. Aquí va el mural, entero, y las calcas de cerca. Con ventana en un
     * módulo sí y otro no ninguno queda ciego. [tapa] = alto que ya cubre la casa de junto.
     */
    private fun costado(m: Malla3d, l: Lote, cara: Int, tapa: Float, muro: Celda, color: Int, vanos: List<ArteCiudad.Vano>) {
        val e = l.esquinas; val i = cara * 2; val j = (i + 2) % 8; val dx = e[j] - e[i]; val dz = e[j + 1] - e[i + 1]; val largo = sqrt(dx * dx + dz * dz)
        val mods = Lote.modulos(largo); val y0 = desde(tapa, -0.04f); val conMural = l.cara == cara && l.ilustrado != null
        // Con tres módulos la ventana de abajo va en medio: en las puntas quedarían más de ocho metros lisos entre las dos.
        val salto = if (mods == 3) 1 else ArteCiudad.cual(l.semilla, 216 + cara, 2)
        val pintado = muro.name.startsWith("med_n")
        // En un color fuerte la ventana va encima y de su color: dibujada en el módulo, el vidrio y la herrería saldrían naranjas o morados.
        val suelta = !pintado || ArteCiudad.saturacion(color) > 0.45f
        val edificio = l.uso == UsoLote.EDIFICIO; val tinte = ArteCiudad.tinte(muro, color)
        // Los baños quedan uno sobre otro y la bajada de agua corre de arriba abajo.
        val banos = if (edificio && mods > 2) ArteCiudad.cual(l.semilla, 246 + cara, mods) else -1; val bajada = if (mods > 2) (banos + 2 + mods) % mods else -1
        val ux = dx / largo; val uz = dz / largo; val nx = -uz; val nz = ux
        fun calca(c: Celda, x: Float, z: Float, ancho: Float, yA: Float, yB: Float) =
            m.pared(Capa.DETALLE, c, x - ux * ancho / 2f + nx * PEGADA, z - uz * ancho / 2f + nz * PEGADA, x + ux * ancho / 2f + nx * PEGADA, z + uz * ancho / 2f + nz * PEGADA, yA, yB, 0xFFFFFF)
        for (k in 0 until mods) for (p in 0 until l.pisos) {
            val y = CiudadPlan.ALTO_ACERA + p * Lote.ALTO_PISO; val yA = if (p == 0) y0 else max(y, y0); val yB = y + Lote.ALTO_PISO
            if (yB <= y0 + 0.2f) continue
            val x0 = e[i] + dx * k / mods; val za = e[i + 1] + dz * k / mods; val x1 = e[i] + dx * (k + 1) / mods; val zb = e[i + 1] + dz * (k + 1) / mods
            val pisosDeMural = if (l.muralAlto) 2 else 1
            if (conMural && l.enMural(k) && p < pisosDeMural) {
                if (p == 0) mural(m, l, k, x0, za, x1, zb, yA, yB + (pisosDeMural - 1) * Lote.ALTO_PISO)
                continue
            }
            val ventana = (k + p + salto) % 2 == 0 || (edificio && (k + salto) % 3 != 0)
            val celda = if (!pintado) muro else if (k == banos && p > 0) Celda.med_n_ventilas else if (k == bajada && p > 0) Celda.med_n_tubos else if (ventana && !suelta) ArteCiudad.modulo(l.semilla + cara, k, p) else if (p == 0) Celda.casa_n_liso else muro
            modulo(m, l.semilla, celda, x0, za, x1, zb, yA, yB, tinte, if ((k + p) % 3 == 0) Marca3d.VENTANA else 0, 0f, 0f, 1f, (yB - yA).coerceAtMost(Lote.ALTO_PISO) / Lote.ALTO_PISO, if (p == 0) 0.86f else 1f, conPiezas = !l.interior || cara != 2)
            if (suelta && ventana && celda != Celda.med_n_ventilas && celda != Celda.med_n_tubos) vano(m, una(vanos, l.semilla, k + cara * 7, p), x0, za, x1, zb, y, if ((k + p) % 3 == 0) Marca3d.VENTANA else 0)
            if (l.interior) continue
            // Lo que se le va pegando a un muro con los años.
            val x = (x0 + x1) / 2f; val z = (za + zb) / 2f; val suerte = ArteCiudad.cual(l.semilla + k * 7L + p * 131L, 247 + cara, 12)
            if (p > 0 && ventana && edificio && suerte < 2) calca(Celda.calca_aire, x + ux * 1.25f, z + uz * 1.25f, 1f, y + 0.35f, y + 1.25f)
            if (p == l.pisos - 1 && !ventana && suerte in 2..6) calca(Celda.calca_humedad, x, z, 3f, yB - 2f, yB)
            if (p == 0 && cara != 2 && !ventana && suerte > 7 && plan.rejilla.cerca(x + nx * 2f, z + nz * 2f, 3f)) calca(Celda.calca_carteles, x, z, 2f, 0.85f, 2.45f)
            val deMedidor = if (conMural && l.modulo == 0) mods - 1 else 0; val libre = !conMural || !l.enMural(k)
            if (p == 0 && cara != 2 && y0 < 0f && k == deMedidor && libre) {
                calca(Celda.calca_medidores, x - ux * 1.35f, z - uz * 1.35f, 0.9f, 0.9f, 1.95f); calca(Celda.calca_mufa, x - ux * 0.75f, z - uz * 0.75f, 0.8f, l.alto - 1.5f, l.alto + 1.3f)
            }
        }
        if (edificio) losas(m, e[i], e[i + 1], e[j], e[j + 1], l.pisos, y0)
    }

    /** El módulo [k] del frente o costado donde va el mural de [l], de [y0] a [y1]. */
    private fun mural(m: Malla3d, l: Lote, k: Int, ax: Float, az: Float, bx: Float, bz: Float, y0: Float, y1: Float) {
        val c = l.ilustrado!!; val otra = ArteCiudad.mitad(c); val q = k - l.modulo
        // De dos pisos: media celda en cada módulo.
        if (l.muralAlto) { m.pared(Capa.SOLIDO, c, ax, az, bx, bz, y0, y1, 0xFFFFFF, 0, q * 0.5f, 0f, q * 0.5f + 0.5f, 1f); return }
        if (otra == null) { m.pared(Capa.SOLIDO, c, ax, az, bx, bz, y0, y1, 0xFFFFFF, luzAbajo = 0.9f); return }
        // Las de ocho metros miden 2.5 de alto: lo que sobra se completa con la cal de su orilla, para no estirar a nadie.
        val celda = if (q == 0) c else otra; val y = y1 - min(0.25f, max(0f, y1 - y0 - 2.5f))
        m.pared(Capa.SOLIDO, celda, ax, az, bx, bz, y0, y, 0xFFFFFF, luzAbajo = 0.9f)
        if (y1 - y > 0.02f) m.pared(Capa.SOLIDO, celda, ax, az, bx, bz, y, y1, 0xFFFFFF, v0 = 0.01f, v1 = 0.06f)
    }

    /** La entrada de coches: cemento rayado entre el portón y la banqueta. */
    private fun rampa(m: Malla3d, l: Lote, abajo: Celda, ax: Float, az: Float, bx: Float, bz: Float) {
        if (abajo != Celda.casa_n_porton_cochera && abajo != Celda.casa_n_porton_herreria && abajo != Celda.bajo_cochera && abajo != Celda.obj_porton_cochera) return
        val d = plan.rejilla.borde((ax + bx) / 2f + l.nx * 0.6f, (az + bz) / 2f + l.nz * 0.6f)
        if (d < 0.6f || d > 3f) return
        val s = min(d + 0.5f, 2.4f); val x = l.nx * s; val z = l.nz * s
        cuadPiso(m, Capa.DETALLE, Celda.banqueta_cochera, floatArrayOf(ax + x, az + z, 0f, s / 4f, bx + x, bz + z, 1f, s / 4f, bx, bz, 1f, 0f, ax, az, 0f, 0f), CiudadPlan.ALTO_ACERA + 0.03f, 0xFFFFFF, plan.predios)
    }

    private fun desde(tapa: Float, y0: Float): Float = if (tapa > 0f) tapa + CiudadPlan.ALTO_ACERA - 0.02f else y0

    private fun azotea(m: Malla3d, l: Lote, e: FloatArray, h: Float, color: Int, az: Azar) {
        // Con la textura al doble: desde la calle no se ve y cuesta la cuarta parte.
        m.piso(Capa.SOLIDO, ArteCiudad.azotea(az.prob(0.62f), l.semilla), e, h, 0xFFFFFF, 12f)
        // Pretil del frente: se ve desde la calle y tapa la azotea.
        val alto = az.entre(0.45f, 1.0f); val remate = ArteCiudad.cual(l.semilla, 219, 6)
        // Una tira de la hoja de pretiles: tabique, celosía, aplanado descarapelado o barandal; los demás, del color de la casa.
        val tira = when (remate) { 0 -> 1; 1 -> 0; 4 -> 2; 5 -> if (l.interior) -1 else 3; else -> -1 }
        if (tira < 0) m.paredRepetida(Capa.SOLIDO, Celda.muro_blanco, e[0], e[1], e[2], e[3], h, h + alto, color, 4f, 3f)
        else {
            val n = Lote.modulos(l.ancho); val dx = e[2] - e[0]; val dz = e[3] - e[1]; val calado = tira == 3
            for (k in 0 until n) m.pared(if (calado) Capa.DETALLE else Capa.SOLIDO, Celda.azotea_pretiles, e[0] + dx * k / n, e[1] + dz * k / n, e[0] + dx * (k + 1) / n, e[1] + dz * (k + 1) / n, h, h + alto, if (tira == 2) color else 0xFFFFFF, 0, 0f, tira / 4f + 0.005f, 1f, (tira + 1) / 4f - 0.005f)
        }
        if (!l.interior) silueta(m, l, h, h + alto, remate, color)
        if (tira == 3) return tinacos(m, l, h, az)
        // Su espalda y su tapa solo se ven desde otra azotea.
        val bx = l.nx * 0.18f; val bz = l.nz * 0.18f; val luz = LuzPs1.ARRIBA
        if (!l.interior) m.paredRepetida(Capa.DETALLE, Celda.muro_blanco, e[2] - bx, e[3] - bz, e[0] - bx, e[1] - bz, h, h + alto, color, 8f, 3f)
        if (!l.interior) m.cuad(Capa.DETALLE, Celda.concreto, e[0], h + alto, e[1], e[2], h + alto, e[3], e[2] - bx, h + alto, e[3] - bz, e[0] - bx, h + alto, e[1] - bz, 0xE0D8CC, luz)
        tinacos(m, l, h, az)
    }

    private fun tinacos(m: Malla3d, l: Lote, h: Float, az: Azar) {
        val n = if (l.interior) 1 else if (l.uso == UsoLote.EDIFICIO) 3 else if (l.ancho < 5f) 1 else 2
        val rumbo = CiudadPlan.rumboDe(l.nx, l.nz)
        for (i in 0 until n) {
            val f = az.entre(-0.34f, 0.34f) * l.ancho; val d = az.entre(0.25f, 0.8f) * l.fondo
            val x = l.cx + l.ux * f - l.nx * d; val z = l.cz + l.uz * f - l.nz * d
            val pieza = ArteCiudad.variante(if (i == 0) "tinaco" else az.de(AZOTEA), l.semilla + i)
            if (pieza == "tendedero") { tendedero(m, x, h, z, rumbo); continue }
            kit(pieza)?.let { m.modelo(it, x, h, z, rumbo, 1f, 0xFFFFFF, detalle = pieza != "cuarto_azotea") }
            TINACOS[pieza]?.let { m.prisma(Capa.LEJOS, Celda.tinaco, x, z, h, h + 1.5f, 0.5f, it, tapa = true) }
        }
    }

    /** Lo que rompe la línea del techo: un remate al centro, o los castillos con varilla de la casa que espera otro piso. */
    private fun silueta(m: Malla3d, l: Lote, y0: Float, y1: Float, remate: Int, color: Int) {
        val e = l.esquinas; val dx = e[2] - e[0]; val dz = e[3] - e[1]
        if (remate == 2) {
            val a = 0.3f; val b = 0.7f; val sx = -l.nx * 0.18f; val sz = -l.nz * 0.18f
            m.pared(Capa.SOLIDO, Celda.muro_blanco, e[0] + dx * a, e[1] + dz * a, e[0] + dx * b, e[1] + dz * b, y1, y0 + ALTO_REMATE, color, v1 = 0.2f)
            m.pared(Capa.DETALLE, Celda.muro_blanco, e[0] + dx * b + sx, e[1] + dz * b + sz, e[0] + dx * a + sx, e[1] + dz * a + sz, y1, y0 + ALTO_REMATE, color, v1 = 0.2f)
        } else if (remate == 3 && l.uso != UsoLote.EDIFICIO) for (f in CASTILLOS) for (d in CASTILLOS) {
            if (d != CASTILLOS[0] && l.fondo < 7f) continue
            val x = e[0] + dx * f - l.nx * l.fondo * d; val z = e[1] + dz * f - l.nz * l.fondo * d
            m.prisma(Capa.DETALLE, Celda.concreto, x, z, y0, y0 + 0.85f, 0.11f, 0xD0CAC0, tapa = false)
            m.pared(Capa.DETALLE, Celda.pintura, x - 0.07f, z, x - 0.03f, z, y0 + 0.8f, y0 + ALTO_REMATE, 0x6A4434); m.pared(Capa.DETALLE, Celda.pintura, x + 0.07f, z, x + 0.03f, z, y0 + 0.8f, y0 + ALTO_REMATE, 0x6A4434)
        }
    }

    /** El rótulo de un módulo del frente: en bandera si es negocio, para leerlo por los dos lados al ir por la banqueta; si es casa o nave, su placa. */
    private fun letrero(m: Malla3d, l: Lote, abajo: Celda, i: Int, ax: Float, z0: Float, bx: Float, z1: Float) {
        if (abajo !in DE_NEGOCIO) {
            Rotulos3d.placa(abajo, l.semilla, i)?.let {
                val dice = Rotulos3d.dice(it, l.semilla, i)
                if (dice == Celda.letrero_cuidado_perro) l.conPerro = true
                placa(m, it, dice, ax, z0, bx, z1, CiudadPlan.ALTO_ACERA, Lote.ALTO_PISO)
            }
            return
        }
        val x = ax + (bx - ax) * ORILLA_BANDERA; val z = z0 + (z1 - z0) * ORILLA_BANDERA
        val fx = x + l.nx * (SALE_BANDERA + LADO_BANDERA); val fz = z + l.nz * (SALE_BANDERA + LADO_BANDERA)
        if (plan.excluido(fx, fz) || plan.excluido(x, z)) return
        // Con toldo va arriba de la lona, que si no la tapa.
        val y = CiudadPlan.ALTO_ACERA + if (abajo in CON_TOLDO) 2.95f else 2.3f
        val cx = x + l.nx * SALE_BANDERA; val cz = z + l.nz * SALE_BANDERA
        val dice = Rotulos3d.deNegocio(abajo, l.semilla, i)
        m.pared(Capa.DETALLE, dice, cx, cz, fx, fz, y, y + LADO_BANDERA, 0xFFFFFF)
        m.pared(Capa.DETALLE, dice, fx, fz, cx, cz, y, y + LADO_BANDERA, 0xFFFFFF)
        // Los dos brazos que la sostienen del muro.
        for (b in floatArrayOf(0.1f, 0.56f)) {
            m.pared(Capa.DETALLE, Celda.letrero_liso, x, z, cx, cz, y + b, y + b + 0.05f, 0x505050)
            m.pared(Capa.DETALLE, Celda.letrero_liso, cx, cz, x, z, y + b, y + b + 0.05f, 0x505050)
        }
    }

    /** Placa pegada a un muro de (ax, z0) a (bx, z1) que empieza en [y0] y mide [alto]. */
    private fun placa(m: Malla3d, p: Rotulos3d.Placa, dice: Celda, ax: Float, z0: Float, bx: Float, z1: Float, y0: Float, alto: Float) {
        val dx = bx - ax; val dz = z1 - z0; val largo = sqrt(dx * dx + dz * dz)
        // En un módulo angosto la fachada se encoge y con ella el lugar libre.
        val lado = p.lado * min(1f, largo / 4f)
        if (largo < 1.5f) return
        val ux = dx / largo; val uz = dz / largo; val s = p.u * largo - lado / 2f; val y = y0 + (1f - p.v) * alto - lado / 2f
        val x = ax + ux * s - uz * PEGADA; val z = z0 + uz * s + ux * PEGADA
        if (plan.excluido(x, z) || plan.excluido(x + ux * lado, z + uz * lado)) return
        m.pared(Capa.DETALLE, dice, x, z, x + ux * lado, z + uz * lado, y, y + lado, 0xFFFFFF)
    }

    /** Lo que cada negocio saca a la banqueta: maquinitas y refri de la tienda, mesas de la fonda, llantas de la vulcanizadora. */
    private fun sacan(m: Malla3d, abajo: Celda, l: Lote, ax: Float, z0: Float, bx: Float, z1: Float, r: Azar) {
        val piezas = SACAN[abajo] ?: return
        val rumbo = CiudadPlan.rumboDe(l.nx, l.nz)
        piezas.forEachIndexed { i, pieza ->
            if (!r.prob(0.55f)) return@forEachIndexed
            val mesa = pieza == "mesa_plastico"
            val f = if (i == 0) 0.14f else 0.86f; val sale = if (mesa) 0.8f else 0.45f
            val x = ax + (bx - ax) * f; val z = z0 + (z1 - z0) * f
            // Las mesas solo caben en las banquetas anchas: en las demás la gente tendría que atravesarlas.
            if (mesa && plan.rejilla.cerca(x, z, 2.7f)) return@forEachIndexed
            kit(ArteCiudad.variante(pieza, l.semilla + (x * 4f).toLong()))?.let { m.modelo(it, x + l.nx * sale, CiudadPlan.ALTO_ACERA, z + l.nz * sale, rumbo, if (mesa) 0.8f else 1f, detalle = true) }
            if (mesa) piel(m, pieza, x + l.nx * sale, CiudadPlan.ALTO_ACERA, z + l.nz * sale, rumbo, 0.8f)
        }
    }

    /** Lo que se le pega de cerca a un mueble del kit, medido sobre su modelo ([kit_objetos.mjs]): la lona de la sombrilla, la lámina del kiosco, el fuste del poste. */
    private fun piel(m: Malla3d, modelo: String, x: Float, y: Float, z: Float, rumbo: Float, k: Float) {
        when (modelo) {
            "bafles_grandes" -> espaldaDeBafles(m, x, y, z, rumbo, k, 1.62f, 0.42f, 3.24f, 3)
            "bafles" -> { espaldaDeBafles(m, x, y, z, rumbo, k, 1.46f, 0.4f, 1.16f, 2); espaldaDeBafles(m, x, y + 1.16f * k, z, rumbo, k, 1.46f, 0.35f, 0.96f, 3) }
            "sombrilla" -> cono(m, if (((x + z).toInt() and 1) == 0) Celda.piel_sombrilla_roja_crema else Celda.piel_sombrilla_azul_crema, x, y, z, rumbo, k, 1.35f, 1.35f, 2.11f, 0f, 2.57f)
            "kiosco" -> {
                cono(m, Celda.piel_kiosco_techo, x, y, z, rumbo, k, 3.44f, 3.44f, 3.58f, 1f, 4.52f); cono(m, Celda.piel_kiosco_techo, x, y, z, rumbo, k, 3.44f, 1.16f, 4.86f, 0f, 5.72f)
                cono(m, Celda.piel_kiosco_cielo, x, y, z, rumbo, k, 3.22f, 3.22f, 3.26f, 0f, 3.26f, haciaAbajo = true)
            }
            "mesa_plastico" -> {
                val a = -cos(rumbo) * k * 0.43f; val b = sin(rumbo) * k * 0.43f; val h = y + 0.765f * k
                m.cuad(Capa.DETALLE, Celda.piel_mesa_cubierta, x - a + b, h, z + b + a, x + a + b, h, z - b + a, x + a - b, h, z - b - a, x - a - b, h, z + b - a, 0xFFFFFF, LuzPs1.ARRIBA)
            }
            "poste_cables" -> fuste(m, 0, x, y, z, rumbo, 0.18f, 0.118f, 0f, 7f)
            "poste_luz" -> fuste(m, 1, x, y, z, rumbo, 0.09f, 0.055f, 0.7f, 6.4f)
            "semaforo" -> {
                fuste(m, 2, x, y, z, rumbo, 0.1f, 0.075f, 0.14f, 5.7f, 6)
                // La espalda de la cabeza que va al final del brazo.
                val c = -cos(rumbo); val s = sin(rumbo); val ax = -2.32f; val bx = -3.12f; val d = 0.03f
                m.pared(Capa.DETALLE, Celda.piel_semaforo_espalda, x + ax * c + d * s, z - ax * s + d * c, x + bx * c + d * s, z - bx * s + d * c, y + 4.36f, y + 5.78f, 0xFFFFFF)
            }
        }
    }

    /** Ocho gajos de [r0] a [r1] con un dibujo visto desde arriba: el radio [todo] es la orilla del octágono pintado. */
    private fun cono(m: Malla3d, c: Celda, x: Float, y: Float, z: Float, rumbo: Float, k: Float, todo: Float, r0: Float, y0: Float, r1: Float, y1: Float, haciaAbajo: Boolean = false) {
        val co = -cos(rumbo) * k; val si = sin(rumbo) * k; val luz = (LuzPs1.ARRIBA * 255f).toInt().coerceAtMost(255)
        fun punto(i: Int, r: Float, h: Float): Int {
            val t = (i + 0.5f) * 0.7853982f; val a = sin(t); val b = cos(t); val q = r / todo * 0.495f
            return m.vertice(x + a * r * co + b * r * si, y + h * k, z - a * r * si + b * r * co, 0, c.u0 + (0.5f + a * q) * c.ku, c.v0 + (0.5f + b * q) * c.kv, luz, luz, luz)
        }
        val abajo = IntArray(8) { punto(it, r0, y0) }; val capa = Capa.con(Capa.DETALLE, c.textura)
        if (r1 == 0f) { val p = punto(0, 0f, y1); for (i in 0..7) if (haciaAbajo) m.triangulo(capa, abajo[(i + 1) % 8], abajo[i], p) else m.triangulo(capa, abajo[i], abajo[(i + 1) % 8], p); return }
        val arriba = IntArray(8) { punto(it, r1, y1) }
        for (i in 0..7) { val j = (i + 1) % 8; m.triangulo(capa, abajo[i], abajo[j], arriba[j]); m.triangulo(capa, abajo[i], arriba[j], arriba[i]) }
    }

    /** La espalda y los costados de una pared de bafles: triplay, y una rejilla de ventilación por cajón. El modelo la trae negra y lisa. [a] = medio ancho, [f] = medio fondo, [h] = alto, [n] = cajones a lo ancho. */
    private fun espaldaDeBafles(m: Malla3d, x: Float, y: Float, z: Float, rumbo: Float, k: Float, a: Float, f: Float, h: Float, n: Int) {
        val co = -cos(rumbo); val si = sin(rumbo)
        fun tabla(c: Celda, ax: Float, az: Float, bx: Float, bz: Float, y0: Float, y1: Float, rgb: Int) =
            m.pared(Capa.DETALLE, c, x + (ax * co + az * si) * k, z + (az * co - ax * si) * k, x + (bx * co + bz * si) * k, z + (bz * co - bx * si) * k, y + y0 * k, y + y1 * k, rgb)
        val filas = max(1, (h / 1.08f + 0.3f).toInt()); val q = f + 0.02f; val w = a * 2f / n
        tabla(Celda.madera, a, -q, -a, -q, 0f, h, 0xC8A888)
        for (s in SIGNOS) tabla(Celda.madera, s * (a + 0.02f), f * s, s * (a + 0.02f), -f * s, 0f, h, 0xA88C70)
        for (i in 0 until n) for (j in 0 until filas) { val c = a - w * (i + 0.5f); val y0 = h / filas * (j + 0.3f); tabla(Celda.persiana, c + w * 0.3f, -q - 0.03f, c - w * 0.3f, -q - 0.03f, y0, y0 + h / filas * 0.4f, 0x50505A) }
    }

    /** El fuste de un poste con una de las cuatro columnas de [Celda.piel_postes], un centímetro por fuera de su modelo. */
    private fun fuste(m: Malla3d, columna: Int, x: Float, y: Float, z: Float, rumbo: Float, r0: Float, r1: Float, y0: Float, y1: Float, lados: Int = 5) {
        val co = -cos(rumbo); val si = sin(rumbo)
        for (i in 0 until lados) {
            val t0 = i * 6.2831855f / lados; val t1 = (i + 1) * 6.2831855f / lados; val a = sin(t0); val b = cos(t0); val c = sin(t1); val d = cos(t1); val p = r0 + 0.01f; val q = r1 + 0.01f
            val nx = (a + c) * co + (b + d) * si; val nz = -(a + c) * si + (b + d) * co; val n = sqrt(nx * nx + nz * nz)
            m.cuad(
                Capa.DETALLE, Celda.piel_postes, x + (a * co + b * si) * p, y + y0, z + (b * co - a * si) * p, x + (c * co + d * si) * p, y + y0, z + (d * co - c * si) * p,
                x + (c * co + d * si) * q, y + y1, z + (d * co - c * si) * q, x + (a * co + b * si) * q, y + y1, z + (b * co - a * si) * q,
                0xFFFFFF, LuzPs1.cara(nx / n, 0f, nz / n), 0, (columna + 0.06f + 0.88f * i / lados) / 4f, 0f, (columna + 0.06f + 0.88f * (i + 1) / lados) / 4f, 1f,
            )
        }
    }

    /** Dos lazos de ropa entre dos palos: cada uno es media celda. */
    private fun tendedero(m: Malla3d, x: Float, y: Float, z: Float, rumbo: Float) {
        val c = -cos(rumbo); val s = sin(rumbo)
        for (k in 0..1) {
            val d = if (k == 0) 0.42f else -0.42f
            // Por los dos lados: lo de esta capa no se ve de espaldas.
            for (v in floatArrayOf(1.9f, -1.9f)) m.pared(Capa.RECORTE, Celda.piel_tendedero, x - v * c + d * s, z + v * s + d * c, x + v * c + d * s, z - v * s + d * c, y + 0.1f, y + 2f, 0xFFFFFF, v0 = k * 0.5f, v1 = k * 0.5f + 0.5f)
        }
        for (f in floatArrayOf(-1.9f, 1.9f)) {
            m.prisma(Capa.DETALLE, Celda.liso, x + f * c, z - f * s, y, y + 2.02f, 0.035f, 0x847A6A, tapa = false)
            m.pared(Capa.DETALLE, Celda.liso, x + f * c - 0.5f * s, z - f * s - 0.5f * c, x + f * c + 0.5f * s, z - f * s + 0.5f * c, y + 1.9f, y + 1.97f, 0x847A6A)
        }
    }

    private fun toldo(m: Malla3d, l: Lote, ax: Float, az: Float, bx: Float, bz: Float, r: Azar) {
        val y = CiudadPlan.ALTO_ACERA + 2.55f; val sale = r.entre(1.0f, 1.5f); val cae = 0.45f
        val px = l.nx * sale; val pz = l.nz * sale
        val color = r.de(COLORES_TOLDO)
        val i = 0.15f
        val x0 = ax + (bx - ax) * i * 0.3f; val z0 = az + (bz - az) * i * 0.3f
        val x1 = bx - (bx - ax) * i * 0.3f; val z1 = bz - (bz - az) * i * 0.3f
        // Lona inclinada (se ve por arriba y por abajo) y su caída al frente.
        m.cuad(Capa.RECORTE, Celda.lona_rosa, x0 + px, y - cae, z0 + pz, x1 + px, y - cae, z1 + pz, x1, y + 0.25f, z1, x0, y + 0.25f, z0, color, 1.0f)
        m.cuad(Capa.RECORTE, Celda.lona_rosa, x0 + px, y - cae - 0.28f, z0 + pz, x1 + px, y - cae - 0.28f, z1 + pz, x1 + px, y - cae, z1 + pz, x0 + px, y - cae, z0 + pz, color, 0.82f, 0, 0f, 0.7f, 1f, 1f)
    }

    private fun barda(m: Malla3d, l: Lote, az: Azar) {
        val e = l.esquinas
        val h = CiudadPlan.ALTO_ACERA + l.alto
        val lisa = ArteCiudad.barda(l.semilla); val color = ArteCiudad.colorDeBarda(l.semilla); val deTanda = lisa.textura == 4
        val modulos = Lote.modulos(l.ancho); val dx = e[2] - e[0]; val dz = e[3] - e[1]
        for (i in 0 until modulos) {
            val f0 = i / modulos.toFloat(); val f1 = (i + 1) / modulos.toFloat()
            val puerta = l.esPuerta(i); val deLamina = puerta && ArteCiudad.cual(l.semilla + i, 248, 3) != 0
            val celda = if (deLamina) Celda.barda_porton else lisa
            val tinte = if (celda == lisa) ArteCiudad.tinteDeMuro(lisa, color) else 0xFFFFFF
            val ax = e[0] + dx * f0; val z0 = e[1] + dz * f0; val bx = e[0] + dx * f1; val z1 = e[1] + dz * f1
            if (l.enMural(i)) { mural(m, l, i, ax, z0, bx, z1, -0.04f, h); continue }
            m.pared(Capa.SOLIDO, celda, ax, z0, bx, z1, -0.04f, h, tinte, luzAbajo = 0.85f)
            if (puerta && !deLamina) vano(m, ArteCiudad.porton(l.semilla + i), ax, z0, bx, z1, -0.3f, 0)
            if (puerta) continue
            alPie(m, l, i, ax, z0, bx, z1)
            if (!deTanda) m.pared(Capa.DETALLE, Celda.pintura, ax + l.nx * 0.02f, z0 + l.nz * 0.02f, bx + l.nx * 0.02f, z1 + l.nz * 0.02f, -0.04f, 0.62f, ArteCiudad.guardapolvo(l.semilla))
            // Castillo entre módulo y módulo.
            if (i > 0 && !deTanda) m.pared(Capa.DETALLE, Celda.concreto, ax - l.ux * 0.12f + l.nx * 0.04f, z0 - l.uz * 0.12f + l.nz * 0.04f, ax + l.ux * 0.12f + l.nx * 0.04f, z0 + l.uz * 0.12f + l.nz * 0.04f, -0.04f, h, 0xDAD4CA, u1 = 0.1f)
        }
        Rotulos3d.placaDeBarda(lisa, l.semilla, plan.cercaDeCampus(l.cx, l.cz))?.let {
            val k = (0 until modulos).firstOrNull { k -> !l.esPuerta(k) && !l.enMural(k) } ?: return@let
            val f0 = k / modulos.toFloat(); val f1 = (k + 1) / modulos.toFloat()
            placa(m, it, Rotulos3d.dice(it, l.semilla, 0), e[0] + dx * f0, e[1] + dz * f0, e[0] + dx * f1, e[1] + dz * f1, 0f, h)
        }
        val bx = l.nx * 0.2f; val bz = l.nz * 0.2f; val atras = if (lisa == Celda.tabique || lisa == Celda.piso_piedra_braza) lisa else Celda.piso_block_enjarre_medias
        m.paredRepetida(Capa.SOLIDO, atras, e[2] - bx, e[3] - bz, e[0] - bx, e[1] - bz, -0.04f, h, 0xD8D2C8, 4f, 3f)
        m.cuad(Capa.SOLIDO, Celda.concreto, e[0], h, e[1], e[2], h, e[3], e[2] - bx, h, e[3] - bz, e[0] - bx, h, e[1] - bz, 0xD8D0C4, LuzPs1.ARRIBA)
        for (k in 1..3) if (!l.cierre || k != 2) m.paredRepetida(Capa.SOLIDO, atras, e[k * 2], e[k * 2 + 1], e[(k * 2 + 2) % 8], e[(k * 2 + 3) % 8], -0.04f, h, 0xD8D2C8)
        // Por atrás, una puerta a la mitad si es larga: también da a otra calle.
        if (l.ancho > 7.5f) { val s = if (l.cierre) 0f else 1f; vano(m, ArteCiudad.porton(l.semilla + 7), e[2] - bx + (e[4] - e[2] + bx) * s, e[3] - bz + (e[5] - e[3] + bz) * s, e[0] - bx + (e[6] - e[0] + bx) * s, e[1] - bz + (e[7] - e[1] + bz) * s, -0.3f, 0) }
        if (l.cierre) return
        val piso = ArteCiudad.baldio(l.semilla)
        m.piso(Capa.SUELO, piso.celda, e, 0.03f, piso.rgb, 12f, plan.predios)
        val x = l.cx - l.nx * l.fondo * 0.5f; val z = l.cz - l.nz * l.fondo * 0.5f
        kit(if (plan.juntoACampus(x, z)) ArteCiudad.arbolAngosto(az.f()) else ArteCiudad.arbolDePatio(az.f()))?.let { m.modelo(it, x, 0f, z, az.entre(0f, 6.28f), 1f) }
        // Sembrada adentro, pegada a la barda: lo que se ve desde la calle son sus flores asomándose.
        if (az.prob(0.5f)) kit(ArteCiudad.variante("bugambilia", l.semilla))?.let { m.modelo(it, e[0] + l.ux * 1.6f - l.nx * 1.1f, 0f, e[1] + l.uz * 1.6f - l.nz * 1.1f, CiudadPlan.rumboDe(l.nx, l.nz), 1.25f, detalle = true) }
    }

    /** Lo que se junta al pie de una barda: hierba, hojas con basura o carteles pegados. */
    private fun alPie(m: Malla3d, l: Lote, i: Int, ax: Float, az: Float, bx: Float, bz: Float) {
        val s = ArteCiudad.cual(l.semilla + i * 13L, 249, 8); val y = CiudadPlan.ALTO_ACERA
        if (s < 3) m.pared(Capa.DETALLE, Celda.orilla_hierba, ax + l.nx * 0.07f, az + l.nz * 0.07f, bx + l.nx * 0.07f, bz + l.nz * 0.07f, y - 0.03f, y + 0.55f, 0xFFFFFF, v0 = 0.5f)
        else if (s < 6) cuadPiso(m, Capa.DETALLE, Celda.orilla_mugre, floatArrayOf(ax + l.nx * 0.7f, az + l.nz * 0.7f, 0f, 0.5f, bx + l.nx * 0.7f, bz + l.nz * 0.7f, 1f, 0.5f, bx, bz, 1f, 0f, ax, az, 0f, 0f), y + 0.03f, 0xFFFFFF, plan.predios)
        else if (s == 6) { val f = 0.25f; m.pared(Capa.DETALLE, Celda.calca_carteles, ax + (bx - ax) * f + l.nx * PEGADA, az + (bz - az) * f + l.nz * PEGADA, bx - (bx - ax) * f + l.nx * PEGADA, bz - (bz - az) * f + l.nz * PEGADA, 0.75f, 2.1f, 0xFFFFFF) }
    }

    private fun bodega(m: Malla3d, l: Lote, az: Azar) {
        val e = l.esquinas
        val h = CiudadPlan.ALTO_ACERA + l.alto
        val color = ArteCiudad.colorDeNave(l.semilla); val muro = ArteCiudad.nave(l.semilla)
        val lamina = ArteCiudad.lamina(l.semilla)
        val nave = if (az.prob(0.5f)) az.de(NAVES) else null
        val modulos = max(1, (l.ancho / 4f + 0.4f).toInt())
        for (i in 0 until modulos) {
            val f0 = i / modulos.toFloat(); val f1 = (i + 1) / modulos.toFloat()
            val ax = e[0] + (e[2] - e[0]) * f0; val z0 = e[1] + (e[3] - e[1]) * f0
            val bx = e[0] + (e[2] - e[0]) * f1; val z1 = e[1] + (e[3] - e[1]) * f1
            m.pared(Capa.SOLIDO, if (i == modulos / 2) nave ?: Celda.nave_porton_corredizo else if (i % 2 == 0) muro.second else muro.first, ax, z0, bx, z1, -0.04f, ALTO_MURO_NAVE, 0xE8E4DC, luzAbajo = 0.85f)
            m.pared(Capa.SOLIDO, lamina, ax, z0, bx, z1, ALTO_MURO_NAVE, h, color)
            if (nave != null && !l.interior && i == modulos / 2) Rotulos3d.placa(nave, l.semilla, i)?.let { placa(m, it, Rotulos3d.dice(it, l.semilla, i), ax, z0, bx, z1, -0.04f, 3.44f) }
        }
        for (k in 0..2) {
            val i = (k * 2 + 2) % 8; val j = (k * 2 + 4) % 8
            val y0 = desde(if (k == 0) l.tapaDer else if (k == 2) l.tapaIzq else 0f, -0.04f); val dx = e[j] - e[i]; val dz = e[j + 1] - e[i + 1]
            // Muro con ventanas altas abajo y lámina arriba: una nave toda de lámina se lee como bodega abandonada.
            val mods = Lote.modulos(sqrt(dx * dx + dz * dz))
            if (y0 < 0f) for (q in 0 until mods) m.pared(
                Capa.SOLIDO, if ((q + k) % 2 == 0) muro.second else muro.first, e[i] + dx * q / mods, e[i + 1] + dz * q / mods, e[i] + dx * (q + 1) / mods, e[i + 1] + dz * (q + 1) / mods,
                -0.04f, ALTO_MURO_NAVE, 0xE8E4DC, luzAbajo = 0.82f,
            )
            m.paredRepetida(Capa.SOLIDO, lamina, e[i], e[i + 1], e[j], e[j + 1], if (y0 < 0f) ALTO_MURO_NAVE else y0, h, color, 8f, 3f)
        }
        // Techo a dos aguas: la cumbrera corre del frente al fondo.
        val cx = (e[0] + e[2]) / 2f; val cz = (e[1] + e[3]) / 2f; val dx = (e[6] + e[4]) / 2f; val dz = (e[7] + e[5]) / 2f
        val y = h + l.ancho * 0.16f
        m.cuad(Capa.SOLIDO, lamina, e[6], h, e[7], e[0], h, e[1], cx, y, cz, dx, y, dz, color, 0.98f)
        m.cuad(Capa.SOLIDO, lamina, e[2], h, e[3], e[4], h, e[5], dx, y, dz, cx, y, cz, color, 0.9f)
        m.cuad(Capa.SOLIDO, lamina, e[0], h, e[1], e[2], h, e[3], cx, y, cz, cx, y, cz, color, 0.8f)
        m.cuad(Capa.SOLIDO, lamina, e[4], h, e[5], e[6], h, e[7], dx, y, dz, dx, y, dz, color, 0.7f)
    }

    // ── Huellas reales ──────────────────────────────────────────────────────
    private fun huella(m: Malla3d, h: Huella3d) {
        when (h.clase) {
            ClaseHuella.PARQUE -> ArteCiudad.parque(h.raiz.id).let { m.piso(Capa.SUELO, it.celda, h.p, 0.10f, it.rgb, 8f, sinCalles(h.p)) }
            ClaseHuella.PLAZA -> { ArteCiudad.plaza(h.raiz.id).let { m.piso(Capa.SUELO, it.celda, h.p, 0.11f, it.rgb, 4f, plan.predios) }; dibujoDePlaza(m, h) }
            ClaseHuella.CANCHA -> m.piso(Capa.SUELO, ArteCiudad.cancha(h.raiz.id, abs(areaPoligono(h.raiz.p))), h.p, 0.11f, 0xFFFFFF, 8f, sinCalles(h.p))
            ClaseHuella.ESTACIONAMIENTO -> ArteCiudad.estacionamiento(h.raiz.id).let { m.piso(Capa.SUELO, it.celda, h.p, 0.09f, it.rgb, 8f, plan.predios) }
            ClaseHuella.AGUA -> m.piso(Capa.SUELO, Celda.agua, h.p, 0.05f, 0xFFFFFF, 8f, plan.predios)
            ClaseHuella.TECHO -> techo(m, h)
            else -> edificioReal(m, h)
        }
    }

    /** Lo que un piso del mapa no cubre: los campus, los arroyos y los cruces. Un parque abarca las calles que lo atraviesan, y como va más alto las dejaba de pasto. */
    private fun sinCalles(p: FloatArray): List<FloatArray> {
        val k = CiudadPlan.limites(p); val l = ArrayList(plan.predios)
        for (c in plan.calles) if (c.autos) for (i in 0 until c.nPuntos - 1) {
            val o = i * 2; val r = c.mitad * 2f
            if (max(c.p[o], c.p[o + 2]) < k[0] - r || min(c.p[o], c.p[o + 2]) > k[2] + r || max(c.p[o + 1], c.p[o + 3]) < k[1] - r || min(c.p[o + 1], c.p[o + 3]) > k[3] + r) continue
            val q = FloatArray(8)
            for (e in 0..3) { punto(c, i, if (e == 0 || e == 1) 0f else 1f, if (e == 0 || e == 3) -c.mitad else c.mitad, 0); q[e * 2] = a[0]; q[e * 2 + 1] = a[1] }
            l.add(q)
        }
        for (i in CiudadPlan.indice(k[0])..CiudadPlan.indice(k[2])) for (j in CiudadPlan.indice(k[1])..CiudadPlan.indice(k[3])) plan.zona(i, j)?.cruces?.forEach { l.add(octagono(it, 1f)) }
        return l
    }

    /** El rojo de una plaza con kiosco es puro dibujo: un anillo a su alrededor y cuatro brazos hacia las orillas. */
    private fun dibujoDePlaza(m: Malla3d, h: Huella3d) {
        val p = h.p
        if (p.size != 8 || plan.plazas.none { abs(it[0] - (p[0] + p[4]) / 2f) < 0.1f && abs(it[1] - (p[1] + p[5]) / 2f) < 0.1f }) return
        val x = (p[0] + p[4]) / 2f; val z = (p[1] + p[5]) / 2f; val w = CiudadPlan.MEDIO_ANCHO_PLAZA * 2f
        val ux = (p[2] - p[0]) / w; val uz = (p[3] - p[1]) / w; val celda = ArteCiudad.dibujoDePlaza(h.raiz.id)
        // a = a lo ancho de la plaza, b = a lo hondo, desde el kiosco.
        fun pieza(vararg ab: Float) = m.piso(Capa.MARCAS, celda, FloatArray(8) { val a = ab[it / 2 * 2]; val b = ab[it / 2 * 2 + 1]; if (it % 2 == 0) x + ux * a - uz * b else z + uz * a + ux * b }, 0.12f, 0xE0D2CC, 4f, plan.predios)
        for (k in 0..7) {
            val c0 = kotlin.math.cos((k - 0.5f) * 0.7853982f); val s0 = kotlin.math.sin((k - 0.5f) * 0.7853982f); val c1 = kotlin.math.cos((k + 0.5f) * 0.7853982f); val s1 = kotlin.math.sin((k + 0.5f) * 0.7853982f)
            pieza(c0 * ANILLO, s0 * ANILLO, c0 * (ANILLO + 1.2f), s0 * (ANILLO + 1.2f), c1 * (ANILLO + 1.2f), s1 * (ANILLO + 1.2f), c1 * ANILLO, s1 * ANILLO)
        }
        val r0 = (ANILLO + 1.2f) * 0.92f
        for (s in SIGNOS) {
            val a = s * r0; val b = s * CiudadPlan.MEDIO_ANCHO_PLAZA; val d = s * CiudadPlan.MEDIO_FONDO_PLAZA
            pieza(a, -0.7f, b, -0.7f, b, 0.7f, a, 0.7f); pieza(-0.7f, a, 0.7f, a, 0.7f, d, -0.7f, d)
        }
    }

    private fun edificioReal(m: Malla3d, h: Huella3d) {
        val az = Azar(h.id * 13 + 5)
        val escuela = h.clase == ClaseHuella.ESCUELA
        val pisos = max(1, (h.alto / 3f + 0.4f).toInt())
        val alto = h.alto; val hp = alto / pisos
        // De acento solo si ningún lote de junto lo es.
        val tono = ArteCiudad.tono(h.id).let { if (it == ArteCiudad.Tono.ACENTO && juntoAAcento(h.p)) ArteCiudad.Tono.MEDIO else it }
        val fachada = (0..4).map { ArteCiudad.fachada(h.id + it, pisos >= 3, tono) }.let { l -> l.firstOrNull { it.liso != Celda.block && it.liso != Celda.ciego_gris } ?: l[0] }; val color = ArteCiudad.pintura(fachada, h.id, tono)
        // Un frente largo cambia de tratamiento por tramos, como si se hubiera hecho en varias etapas: la fachada, sus ventanas y su color.
        val trajes = ArrayList<Traje>().apply { add(Traje(fachada, color)) }
        if (!escuela) for (k in 5..44) {
            if (trajes.size == 3) break
            val suTono = if (tono == ArteCiudad.Tono.APAGADO && trajes.size == 1) ArteCiudad.Tono.MEDIO else ArteCiudad.Tono.APAGADO
            val f = ArteCiudad.fachada(h.id + k, pisos >= 3, suTono); val c = ArteCiudad.pintura(f, h.id + k, suTono)
            // Solo de las que se pintan (el tabique y el block apagan) y de un color vivo que se distinga de los otros tramos.
            if (ArteCiudad.seEstira(f.liso) && f.liso != Celda.ciego_gris && ArteCiudad.saturacion(c) >= 0.2f && trajes.none { it.fachada === f || contraste(it.color, c) < 120 }) trajes.add(Traje(f, c))
        }
        val vanos = ArteCiudad.ventanas(h.id, pisos >= 3); val entrada = entradaDe(h, az); val conNombre = entradas[h.id]
        val n = h.p.size / 2
        val inverso = areaPoligono(h.p) < 0
        for (i in 0 until n) {
            // Las paredes miran hacia fuera: se recorre el polígono en el sentido que deja el interior a la espalda.
            val i0 = if (inverso) i else (i + 1) % n; val i1 = if (inverso) (i + 1) % n else i
            val ax = h.p[i0 * 2]; val z0 = h.p[i0 * 2 + 1]; val bx = h.p[i1 * 2]; val z1 = h.p[i1 * 2 + 1]
            val largo = sqrt((bx - ax) * (bx - ax) + (z1 - z0) * (z1 - z0))
            if (largo < 0.3f) continue
            if (largo < 2.4f) { m.paredRepetida(Capa.SOLIDO, Celda.muro_blanco, ax, z0, bx, z1, -0.04f, alto, color); continue }
            val mods = max(1, (largo / 4f + 0.5f).toInt()); val tramos = if (escuela) 1 else max(1, (mods + 1) / DE_UN_TRAMO)
            // El letrero va una vez en el edificio, en el lado que da a la calle; por los demás se entra por una puerta cualquiera.
            val puerta = if (entrada == null) null else if (conNombre == i) entrada else if (escuela && largo > 12f) Celda.puerta_doble else null
            for (t in 0 until tramos) {
                val traje = trajes[t % trajes.size]; val f = traje.fachada; val ventanas = if (escuela) VENTANAS_ESCUELA else traje.altos; val desde = mods * t / tramos; val hasta = mods * (t + 1) / tramos
                for (k in desde until hasta) for (p in 0 until pisos) {
                    val f0 = k / mods.toFloat(); val f1 = (k + 1) / mods.toFloat()
                    val deEntrada = p == 0 && !escuela && k % 5 == 1
                    val cel = when {
                        p == 0 && puerta != null && k == mods / 2 -> puerta
                        // Sin rótulo: un edificio largo lleva varias entradas y todas dirían el mismo número.
                        deEntrada -> f.puerta[0].let { if (it == Celda.entrada_deptos) f.liso else it }
                        ventanas.isEmpty() -> f.liso
                        escuela -> una(ventanas, h.id + i * 97, k, p)
                        else -> ArteCiudad.alterna(if (p == 0) traje.bajos else ventanas, h.id + i * 97, k, p)
                    }
                    if (cel == f.liso) vano(m, if (deEntrada && f.puerta[0] == Celda.entrada_deptos) ArteCiudad.entrada(h.id) else ArteCiudad.alterna(vanos, h.id + i * 97, k, p), ax + (bx - ax) * f0, z0 + (z1 - z0) * f0, ax + (bx - ax) * f1, z0 + (z1 - z0) * f1, p * hp, if (az.prob(0.4f)) Marca3d.VENTANA else 0)
                    // Los pisos de arriba de un muro liso van en una sola pieza.
                    if (ventanas.isEmpty() && p > 0) continue
                    val volteada = p > 0 && ArteCiudad.cual(h.id + i, 240 + k, 2) == 1
                    modulo(
                        // Abajo, el muro liso que se pinta lleva el guardapolvo de sus vecinos.
                        m, h.id + i, if (p == 0 && cel == f.liso && ArteCiudad.seEstira(cel)) Celda.casa_n_liso else cel, ax + (bx - ax) * f0, z0 + (z1 - z0) * f0, ax + (bx - ax) * f1, z0 + (z1 - z0) * f1,
                        if (p == 0) -0.02f else p * hp, (p + 1) * hp, if (cel == puerta || escuela) 0xFFFFFF else if (cel == f.liso) ArteCiudad.tinteDeMuro(cel, traje.color) else ArteCiudad.tinte(cel, traje.color, f.propio), if (az.prob(0.55f)) Marca3d.VENTANA else 0,
                        if (volteada) 1f else 0f, 0f, if (volteada) 0f else 1f, 1f, if (p == 0) 0.86f else 1f,
                    )
                    if (p == 0 && cel == Celda.muro_clinica_barrio) Rotulos3d.placa(cel, h.id, k)?.let {
                        placa(m, it, Rotulos3d.dice(it, h.id, k), ax + (bx - ax) * f0, z0 + (z1 - z0) * f0, ax + (bx - ax) * f1, z0 + (z1 - z0) * f1, 0f, hp)
                    }
                }
                if (ventanas.isEmpty() && pisos > 1) {
                    val grande = ArteCiudad.seEstira(f.liso); val a = desde / mods.toFloat(); val b = hasta / mods.toFloat()
                    val xa = ax + (bx - ax) * a; val za = z0 + (z1 - z0) * a; val xb = ax + (bx - ax) * b; val zb = z0 + (z1 - z0) * b
                    m.paredRepetida(Capa.SOLIDO, f.liso, xa, za, xb, zb, hp, alto, ArteCiudad.tinteDeMuro(f.liso, traje.color), if (grande) 8f else 4f, if (grande) 6f else 3f)
                    losas(m, xa, za, xb, zb, pisos, 0f, hp, 0f)
                }
            }
            m.paredRepetida(Capa.SOLIDO, Celda.concreto, ax, z0, bx, z1, alto, alto + 0.5f, 0xE8E2D8, 6f, 3f)
        }
        m.piso(Capa.SOLIDO, ArteCiudad.azotea(!(escuela || az.prob(0.5f)), h.id), h.p, alto + 0.02f, 0xFFFFFF, 16f)
    }

    /** Cómo va un tramo de un edificio largo. El módulo sin ventana se cambia por el muro liso con una suelta: en un frente largo se veía pelón. */
    private class Traje(val fachada: ArteCiudad.Fachada, val color: Int) { val altos = ArteCiudad.altos(fachada).map { if (it == Celda.alto_n_liso) fachada.liso else it }; val bajos = ArteCiudad.bajos(fachada) }

    private fun contraste(a: Int, b: Int): Int = abs((a shr 16 and 255) - (b shr 16 and 255)) + abs((a shr 8 and 255) - (b shr 8 and 255)) + abs((a and 255) - (b and 255))

    /** La entrada que le sale a un edificio del mapa; es lo primero que se saca de su [az]. */
    private fun entradaDe(h: Huella3d, az: Azar): Celda? = when {
        h.clase == ClaseHuella.ESCUELA -> if (az.prob(0.5f)) Celda.muro_escuela_primaria_publica else Celda.puerta_doble
        max(1, (h.alto / 3f + 0.4f).toInt()) <= 2 && az.prob(0.3f) -> az.de(PLANTA_BAJA_PUBLICA)
        else -> null
    }

    /** En qué lado lleva su letrero cada edificio del mapa: el que da a la calle. El que tiene otro igual a menos de [ENTRE_LETREROS] metros no lo lleva. */
    private val entradas: Map<Long, Int> by lazy {
        val r = HashMap<Long, Int>(); val puestas = ArrayList<Triple<Celda, Float, Float>>()
        for (h in plan.huellas) {
            if (h.clase != ClaseHuella.EDIFICIO && h.clase != ClaseHuella.ESCUELA) continue
            val c = entradaDe(h, Azar(h.id * 13 + 5)) ?: continue
            val n = h.p.size / 2; val s = if (areaPoligono(h.p) < 0) 1f else -1f; var lado = -1; var mejor = Float.MAX_VALUE; var x = 0f; var z = 0f
            for (i in 0 until n) {
                val j = (i + 1) % n; val dx = h.p[j * 2] - h.p[i * 2]; val dz = h.p[j * 2 + 1] - h.p[i * 2 + 1]; val largo = sqrt(dx * dx + dz * dz)
                if (largo < 3f) continue
                val mx = h.p[i * 2] + dx / 2f; val mz = h.p[i * 2 + 1] + dz / 2f
                val lejos = (1..12).firstOrNull { plan.rejilla.borde(mx - dz / largo * s * it * 2.5f, mz + dx / largo * s * it * 2.5f) < 1f } ?: 16
                val nota = lejos * 2.5f - min(largo, 30f) * 0.3f
                if (nota < mejor) { mejor = nota; lado = i; x = mx; z = mz }
            }
            if (lado < 0 || (c != Celda.puerta_doble && puestas.any { it.first == c && (it.second - x) * (it.second - x) + (it.third - z) * (it.third - z) < ENTRE_LETREROS * ENTRE_LETREROS })) continue
            r[h.id] = lado; puestas.add(Triple(c, x, z))
        }
        r
    }

    private fun juntoAAcento(p: FloatArray): Boolean = (p.indices step 2).any { i ->
        val j = (i + 2) % p.size
        (0..3).any { k -> plan.lotesCerca(p[i] + (p[j] - p[i]) * k / 4f, p[i + 1] + (p[j + 1] - p[i + 1]) * k / 4f, 12f).any { it.tono == ArteCiudad.Tono.ACENTO } }
    }

    private fun techo(m: Malla3d, h: Huella3d) {
        val y = max(3f, h.alto)
        m.piso(Capa.SUELO, Celda.concreto, h.p, 0.07f, 0xD8D2C8, 4f, sinCalles(h.p))
        for (i in h.columnas.indices step 2) m.prisma(Capa.SOLIDO, Celda.concreto, h.columnas[i], h.columnas[i + 1], 0.07f, y, 0.16f, 0xB8B4AC, tapa = false)
        m.piso(Capa.RECORTE, Celda.lamina, h.p, y, 0xF0E8DC, 6f)
        val n = h.p.size / 2
        for (i in 0 until n) {
            val j = (i + 1) % n
            m.cuad(Capa.RECORTE, Celda.lamina, h.p[i * 2], y - 0.4f, h.p[i * 2 + 1], h.p[j * 2], y - 0.4f, h.p[j * 2 + 1], h.p[j * 2], y, h.p[j * 2 + 1], h.p[i * 2], y, h.p[i * 2 + 1], 0xD04038, 0.95f, v1 = 0.2f)
        }
    }

    companion object {
        /** Módulos de un tramo en un edificio largo. */
        private const val DE_UN_TRAMO = 4
        /** Metros entre dos edificios del mapa con el mismo letrero. */
        private const val ENTRE_LETREROS = 90f
        private const val LOSETAS = 8
        /** Hasta cuántos metros se corre la esquina de una loseta del terreno que se ve. */
        private const val CORRE_ESQUINA = 2f
        /** El asfalto que tapa un islote: debajo de los arroyos y encima del terreno, que va a -0.04. */
        private const val BAJO_ARROYO = -0.01f
        /** Más hondo que el suelo de cualquier campus. */
        private const val BAJO_CAMPUS = -0.14f
        private const val RENDIJA = 3f
        /** Ancho del cordón de una calle de servicio y su altura: arriba de cualquier arroyo y cruce. */
        private const val BORDILLO = 0.28f
        private const val ALTO_BORDILLO = 0.06f
        private val ENTERO = listOf(0f, 1f)
        /** Del centro de una pieza de banqueta o andador a su esquina más lejana, con holgura. */
        private const val ALCANCE_PIEZA = 5f
        /** La rendija más ancha que se tapa entre dos banquetas; de ahí en adelante ya es un camellón. */
        private const val RENDIJA_ACERA = 0.8f
        /** Metros del arroyo de otra calle a los que su banqueta ya no llega. */
        private const val SIN_VECINAS = 4.6f
        private const val LOSETA = CiudadPlan.ZONA / LOSETAS
        /** Modelos altos y delgados que de lejos se cambian por un simple prisma. */
        private val POSTES = setOf("poste_luz", "poste_cables", "semaforo")
        private val ALTURAS_CABLE = floatArrayOf(8.3f, 7.9f, 6.6f)
        private val NEGOCIOS = listOf(
            Celda.abarrotes, Celda.tortilleria, Celda.taqueria, Celda.farmacia, Celda.papeleria, Celda.conveniencia,
            Celda.estetica, Celda.vulcanizadora, Celda.fonda, Celda.panaderia, Celda.abarrotes, Celda.taqueria,
            Celda.local_tienda_abarrotes_cortina_medio_subir, Celda.local_miscelanea_azul_reja_ventanilla, Celda.local_tortilleria_fila_mesas,
            Celda.local_molino_nixtamal, Celda.local_panaderia_tradicional_charolas, Celda.local_pasteleria_rosa,
            Celda.local_carniceria_azulejo_blanco, Celda.local_polleria_amarilla, Celda.local_pescaderia_azul,
            Celda.local_fruteria_toldo_verde, Celda.local_jugueria_licuados, Celda.local_taqueria_pastor_trompo,
            Celda.local_taqueria_suadero, Celda.local_torta_jugos, Celda.local_fonda_comida_corrida_mesas,
            Celda.local_cocina_economica, Celda.local_mariscos_mural, Celda.local_pozoleria,
            Celda.local_birria, Celda.local_cafeteria_barrio, Celda.local_paleteria_neveria,
            Celda.local_dulceria, Celda.local_cantina_puertas_batientes, Celda.local_pulqueria_mural,
            Celda.local_farmacia_genericos, Celda.local_optica, Celda.local_veterinaria,
            Celda.local_estetica_unisex, Celda.local_barberia, Celda.local_papeleria_escolar,
            Celda.local_copias_e_impresiones_cerca_universidad, Celda.local_libreria_viejo, Celda.local_ciber_cafe,
            Celda.local_local_videojuegos, Celda.local_reparacion_celulares, Celda.local_ferreteria,
            Celda.local_tlapaleria, Celda.local_herreria, Celda.local_carpinteria,
            Celda.local_taller_mecanico, Celda.local_vulcanizadora_llantas, Celda.local_refaccionaria,
            Celda.local_estacionamiento_publico, Celda.local_lavanderia, Celda.local_sastreria,
            Celda.local_zapateria, Celda.local_ropa_paca, Celda.local_novias_quinceaneras,
            Celda.local_joyeria, Celda.local_floreria, Celda.local_artesanias,
            Celda.local_pinateria, Celda.local_jugueteria, Celda.local_bicicletas,
            Celda.local_gimnasio_barrio, Celda.local_purificadora_agua,
        )
        private val DE_NEGOCIO = NEGOCIOS.toSet()
        /** Rótulo en bandera: en qué fracción del frente va, a cuántos metros del muro empieza y cuánto mide. */
        private const val ORILLA_BANDERA = 0.03f
        private const val SALE_BANDERA = 0.08f
        private const val LADO_BANDERA = 0.7f
        /** Metros que una placa, un medidor o una bajada de agua se separan de su muro: por encima de cualquier ventana ([SALE_VANO]). */
        private const val PEGADA = 0.08f
        private val CON_TOLDO = setOf(Celda.tortilleria, Celda.taqueria, Celda.papeleria, Celda.estetica, Celda.fonda, Celda.panaderia)
        private val SACAN = mapOf(
            Celda.abarrotes to listOf("arcade", "refrigerador"), Celda.conveniencia to listOf("arcade", "refrigerador"),
            Celda.fonda to listOf("mesa_plastico", "rockola"), Celda.taqueria to listOf("mesa_plastico", "tanque_gas"),
            Celda.vulcanizadora to listOf("llantas", "tambo"), Celda.tortilleria to listOf("huacales"), Celda.panaderia to listOf("huacales"),
        )
        private val VENTANAS_ESCUELA = listOf(Celda.piso_aula, Celda.piso_setentas, Celda.muro_edificio_aulas_escaleras)
        private val DERECHA = Pair(0f, 1f)
        private val VOLTEADA = Pair(1f, 0f)
        /** De los remates y las varillas a la azotea: ni la mitad de lo que la cámara ya respeta ([Camara3d.PRETIL]). */
        private const val ALTO_REMATE = 1.35f
        private val CASTILLOS = floatArrayOf(0.03f, 0.97f)
        /** Metros que un vano se separa de su muro. Las mallas redondean a centímetros: con uno solo sobre el guardapolvo, algunos portones quedaban al ras y parpadeaban. */
        private const val SALE_VANO = 0.05f
        private const val ALTO_MURO_NAVE = 3.4f
        /** Radio del anillo de adoquín que rodea al kiosco. */
        private const val ANILLO = 4.6f
        private val SIGNOS = intArrayOf(1, -1)
        private val HIERBAS = listOf("maleza", "pasto_seco_alto", "maleza", "pasto_seco_alto", "nopal_tunas")
        private val NAVES = listOf(Celda.nave_porton_corredizo, Celda.muro_nave_industrial_lamina_porton, Celda.muro_bodega_tabique_ventanas_altas_rotas, Celda.muro_fabrica_antigua_letrero_borrado)
        private val PLANTA_BAJA_PUBLICA = listOf(Celda.muro_clinica_barrio, Celda.muro_mercado_publico_arcos, Celda.muro_plaza_comercial_chica, Celda.muro_cine_viejo_barrio, Celda.muro_hotel_paso, Celda.muro_entrada_vecindad)
        private val AZOTEA = listOf("tendedero", "antena", "varillas", "cuarto_azotea", "tanque_gas", "jaula_azotea", "tinaco", "tendedero")
        /** Tinte del prisma que hace de tinaco cuando queda lejos. */
        private val TINACOS = mapOf("tinaco" to 0xFFFFFF, "tinaco_negro" to 0x6E6E74, "tinaco_gris" to 0xA8A8AC)
        private val COLORES_TOLDO = listOf(0xFF7FB0, 0xE84A3C, 0x3F8FD8, 0xF2C230, 0x46B06A)
    }
}
