package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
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
            if (poste) m.prisma(Capa.LEJOS, Celda.concreto, o.x, o.z, o.y, o.y + it.parte.max[1] * 0.97f, 0.1f, 0xCFC8BC, tapa = false)
        }
        return m.lista()
    }

    /** Suelo de fondo: tapa lo que no cubren calles, lotes ni parques. Bajo la orilla de un campus sigue un poco, más hondo que su suelo, para que no se vea el cielo por la rendija. */
    private fun terreno(m: Malla3d, ix: Int, iz: Int, x0: Float, z0: Float) {
        val clave = RejillaCalles.clave(ix shr 1, iz shr 1)
        val v = Azar(clave).f()
        val c = if (v < 0.30f) ArteCiudad.terrenoTierra(clave) else if (v < 0.52f) ArteCiudad.terrenoPasto(clave) else ArteCiudad.terrenoFirme(clave)
        val rgb = if (v < 0.30f) 0xE6D9C4 else if (v < 0.52f) 0xD8D2B0 else 0xCFC9BE
        val l = LuzPs1.ARRIBA
        for (i in 0 until LOSETAS) for (j in 0 until LOSETAS) {
            val a = x0 + i * LOSETA; val b = z0 + j * LOSETA
            cuadPiso(m, Capa.SUELO, c, floatArrayOf(a, b + LOSETA, 0f, 1f, a + LOSETA, b + LOSETA, 1f, 1f, a + LOSETA, b, 1f, 0f, a, b, 0f, 0f), -0.04f, rgb, plan.predios)
            if (enOrilla(a, b)) m.cuad(Capa.SUELO, Celda.pasto, a, BAJO_CAMPUS, b + LOSETA, a + LOSETA, BAJO_CAMPUS, b + LOSETA, a + LOSETA, BAJO_CAMPUS, b, a, BAJO_CAMPUS, b, 0xD8D2B0, l)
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

    private fun franja(m: Malla3d, capa: Int, celda: Celda, c: Calle3d, i: Int, f0: Float, f1: Float, d0: Float, d1: Float, y: Float, rgb: Int, u0: Float, v0: Float, u1: Float, v1: Float, pavimento: List<FloatArray>? = null) {
        // d0 (izquierda) y d1 (derecha) vistos en el sentido de la calle; el frente del cuadro mira hacia arriba.
        punto(c, i, f0, d0, 0); val ax = a[0]; val az = a[1]
        punto(c, i, f0, d1, 0); val bx = a[0]; val bz = a[1]
        punto(c, i, f1, d1, 0); val cx = a[0]; val cz = a[1]
        punto(c, i, f1, d0, 0)
        val p = floatArrayOf(ax, az, u0, v1, bx, bz, u1, v1, cx, cz, u1, v0, a[0], a[1], u0, v0)
        if (pavimento != null) cuadPavimento(m, celda, p, y, rgb, pavimento) else cuadPiso(m, capa, celda, p, y, rgb, plan.predios)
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
            franja(m, Capa.SUELO, plan.suelos.acera(ci), c, i, f0, f1, -c.mitad, c.mitad, plan.suelos.altoAcera(ci), 0xE8DCCB, 0f, par * 0.5f, 1f, par * 0.5f + 0.5f, huecosDe(c, ci, i, (f0 + f1) / 2f, 0f))
            return
        }
        // Un poco azulado: la luz de la tarde ya es cálida y con un gris neutro el asfalto parecía tierra.
        val piso = plan.suelos.arroyo(ci); val y = plan.suelos.altoArroyo(ci)
        franja(m, Capa.SUELO, piso.celda, c, i, f0, f1, -c.mitad, 0f, y, piso.rgb, 0f, par * 0.5f, 0.5f, par * 0.5f + 0.5f)
        franja(m, Capa.SUELO, piso.celda, c, i, f0, f1, 0f, c.mitad, y, piso.rgb, 0.5f, par * 0.5f, 1f, par * 0.5f + 0.5f)
        val largo = (c.largo[i + 1] - c.largo[i]) / n
        if (c.tipo != TipoCalle.SERVICIO && par == 0) {
            punto(c, i, (f0 + f1) / 2f, 0f, 0)
            if (plan.rejilla.borde(a[0], a[1], ci) > 4f) {
                val fin = f0 + (f1 - f0) * min(1f, 2.4f / largo)
                val doble = c.tipo == TipoCalle.AVENIDA
                franja(m, Capa.MARCAS, if (doble) Celda.raya_blanca else Celda.raya_amarilla, c, i, f0, fin, -0.08f, 0.08f, y + 0.012f, 0xFFFFFF, 0.4f, 0f, 0.6f, 1f)
            }
        }
        if (c.acera <= 0f) return
        for (lado in intArrayOf(-1, 1)) banqueta(m, c, ci, i, k, f0, f1, lado, largo, par)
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
        val d0 = lado * c.mitad; val d1 = lado * (c.mitad + c.acera)
        val vieja = Azar(c.id * 7 + i * 13L + k * 3L + lado)
        val gastada = vieja.f()
        val rgb = if (gastada < 0.2f) 0xD9D0C2 else 0xF2EADF
        val losa = plan.suelos.acera(ci).let { if (gastada < 0.07f && sola(c, ci, i, f0, f1, d1)) ArteCiudad.rota(it) else it }
        val v = par * 0.5f
        val sin = huecosDe(c, ci, i, (g0 + g1) / 2f, (d0 + d1) / 2f)
        if (lado > 0) franja(m, Capa.SUELO, losa, c, i, g0, g1, d0, d1, y, rgb, 0f, v, c.acera / 4f, v + 0.5f, sin)
        else franja(m, Capa.SUELO, losa, c, i, g0, g1, d1, d0, y, rgb, 0f, v, c.acera / 4f, v + 0.5f, sin)
        // Guarnición: amarilla en las esquinas y a ratos; el resto, concreto.
        val amarilla = a0 != a1 || Azar(c.id + i * 5L + k / 3 + lado * 11L).prob(0.42f)
        val cel = if (amarilla) Celda.guarnicion else Celda.concreto
        punto(c, i, if (lado > 0) g0 else g1, d0, 0); val px = a[0]; val pz = a[1]
        punto(c, i, if (lado > 0) g1 else g0, d0, 0)
        // Vista desde el arroyo: en el lado derecho la calle avanza hacia la derecha… el muro mira a la calle.
        val dx = px - a[0]; val dz = pz - a[1]; val t = CorteSuelo.tramosFuera(a[0], a[1], px, pz, sin)
        for (q in t.indices step 2) {
            val x0 = a[0] + dx * t[q]; val z0 = a[1] + dz * t[q]; val x1 = a[0] + dx * t[q + 1]; val z1 = a[1] + dz * t[q + 1]
            if (pulidas && !quedaPiso((x0 + x1) / 2f, (z0 + z1) / 2f)) continue
            m.pared(Capa.SUELO, cel, x0, z0, x1, z1, -0.02f, y, if (amarilla) 0xFFFFFF else 0xD8D0C4, 0, t[q], 0f, t[q + 1], 0.45f)
        }
    }

    private fun cruce(m: Malla3d, c: FloatArray) {
        val r = c[2] * 1.02f
        val p = FloatArray(16)
        for (i in 0..7) {
            val t = (i + 0.5f) * 0.7853982f
            p[i * 2] = c[0] + kotlin.math.cos(t) * r * 1.08f; p[i * 2 + 1] = c[1] + kotlin.math.sin(t) * r * 1.08f
        }
        val piso = plan.suelos.arroyo(c[3].toInt())
        m.piso(Capa.SUELO, piso.celda, p, SuelosCiudad.ALTO_CRUCE, piso.rgb, 8f, plan.predios)
    }

    private fun pinta(m: Malla3d, p: Pinta3d) {
        val lx = -p.dz; val lz = p.dx
        val a2 = p.ancho / 2f; val l2 = p.largo / 2f
        val y = p.y
        val ax = p.x - lx * a2 - p.dx * l2; val az = p.z - lz * a2 - p.dz * l2
        val bx = p.x + lx * a2 - p.dx * l2; val bz = p.z + lz * a2 - p.dz * l2
        val cx = p.x + lx * a2 + p.dx * l2; val cz = p.z + lz * a2 + p.dz * l2
        val dx = p.x - lx * a2 + p.dx * l2; val dz = p.z - lz * a2 + p.dz * l2
        cuadPiso(m, Capa.MARCAS, p.celda, floatArrayOf(ax, az, 0f, 1f, bx, bz, 1f, 1f, cx, cz, 1f, 0f, dx, dz, 0f, 0f), y, 0xF4F0E6, plan.predios)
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
        val az = Azar(l.semilla xor 0x5DEECE66DL)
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
        val pintada = if (!edificio && az.prob(0.6f)) az.de(PINTADAS) else null
        val color = pintada?.color ?: az.de(COLORES)
        val modulos = max(1, (l.ancho / 4f + 0.4f).toInt())
        val arriba = pintada?.arriba ?: if (edificio) az.de(PISOS_EDIFICIO) else az.de(PISOS_CASA)
        val negocioEn = if (l.uso == UsoLote.NEGOCIO) az.n(modulos) else if (edificio) modulos / 2 else -1
        for (i in 0 until modulos) {
            val f0 = i / modulos.toFloat(); val f1 = (i + 1) / modulos.toFloat()
            val ax = e[0] + (e[2] - e[0]) * f0; val azz = e[1] + (e[3] - e[1]) * f0
            val bx = e[0] + (e[2] - e[0]) * f1; val bz = e[1] + (e[3] - e[1]) * f1
            val abajo = when {
                i == negocioEn && edificio -> Celda.entrada_deptos
                l.uso == UsoLote.NEGOCIO && (i == negocioEn || az.prob(0.35f)) -> az.de(NEGOCIOS)
                edificio -> if (az.prob(0.4f)) az.de(NEGOCIOS) else ArteCiudad.cortina(l.semilla, i)
                else -> pintada?.abajo ?: az.de(BAJOS_CASA)
            }
            m.pared(Capa.SOLIDO, abajo, ax, azz, bx, bz, CiudadPlan.ALTO_ACERA - 0.02f, CiudadPlan.ALTO_ACERA + Lote.ALTO_PISO, 0xFFFFFF, Marca3d.VENTANA, luzAbajo = 0.86f)
            for (p in 1 until l.pisos) {
                val y = CiudadPlan.ALTO_ACERA + p * Lote.ALTO_PISO
                m.pared(Capa.SOLIDO, arriba, ax, azz, bx, bz, y, y + Lote.ALTO_PISO, 0xFFFFFF, if (az.prob(0.6f)) Marca3d.VENTANA else 0)
            }
            if (abajo in CON_TOLDO && az.prob(0.75f)) toldo(m, l, ax, azz, bx, bz, az)
            sacan(m, abajo, l, ax, azz, bx, bz, az)
            if (!l.interior) letrero(m, l, abajo, i, ax, azz, bx, bz)
        }
        // Costados y fondo: aplanado pintado, tabique o block. Lo que ya tapa la casa de junto no se dibuja.
        val muro = if (pintada != null && az.prob(0.6f)) Celda.muro_blanco else az.de(ArteCiudad.MUROS)
        val tinte = if (muro in ArteCiudad.SE_PINTAN) color else 0xF0E8DC
        val mu = if (l.interior) 8f else 4f; val mv = if (l.interior) 6f else 3f
        m.paredRepetida(Capa.SOLIDO, muro, e[2], e[3], e[4], e[5], desde(l.tapaDer, y0), h, tinte, mu, mv, 0.82f)
        m.paredRepetida(Capa.SOLIDO, muro, e[6], e[7], e[0], e[1], desde(l.tapaIzq, y0), h, tinte, mu, mv, 0.82f)
        m.paredRepetida(Capa.SOLIDO, muro, e[4], e[5], e[6], e[7], y0, h, tinte, 8f, 6f, 0.82f)
        // Rótulo pintado en el costado de las casas que hacen esquina.
        if (l.fondo > 7f && !l.interior) {
            if (l.tapaDer == 0f) rotulo(m, l, e[2], e[3], e[4], e[5], false, az)
            if (l.tapaIzq == 0f) rotulo(m, l, e[6], e[7], e[0], e[1], true, az)
        }
        azotea(m, l, e, h, color, az)
    }

    private fun desde(tapa: Float, y0: Float): Float = if (tapa > 0f) tapa + CiudadPlan.ALTO_ACERA - 0.02f else y0

    private fun azotea(m: Malla3d, l: Lote, e: FloatArray, h: Float, color: Int, az: Azar) {
        m.piso(Capa.SOLIDO, ArteCiudad.azotea(az.prob(0.62f), l.semilla), e, h, 0xFFFFFF, 6f)
        // Pretil del frente: se ve desde la calle y tapa la azotea.
        val alto = az.entre(0.45f, 1.0f)
        m.paredRepetida(Capa.SOLIDO, Celda.muro_blanco, e[0], e[1], e[2], e[3], h, h + alto, color, 4f, 3f)
        val bx = l.nx * 0.18f; val bz = l.nz * 0.18f
        m.paredRepetida(Capa.DETALLE, Celda.muro_blanco, e[2] - bx, e[3] - bz, e[0] - bx, e[1] - bz, h, h + alto, color, 8f, 3f)
        val luz = LuzPs1.ARRIBA
        m.cuad(Capa.DETALLE, Celda.concreto, e[0], h + alto, e[1], e[2], h + alto, e[3], e[2] - bx, h + alto, e[3] - bz, e[0] - bx, h + alto, e[1] - bz, 0xE0D8CC, luz)
        val n = if (l.interior) 1 else if (l.uso == UsoLote.EDIFICIO) 3 else if (l.ancho < 5f) 1 else 2
        val rumbo = CiudadPlan.rumboDe(l.nx, l.nz)
        for (i in 0 until n) {
            val f = az.entre(-0.34f, 0.34f) * l.ancho; val d = az.entre(0.25f, 0.8f) * l.fondo
            val x = l.cx + l.ux * f - l.nx * d; val z = l.cz + l.uz * f - l.nz * d
            val pieza = ArteCiudad.variante(if (i == 0) "tinaco" else az.de(AZOTEA), l.semilla + i)
            kit(pieza)?.let { m.modelo(it, x, h, z, rumbo, 1f, 0xFFFFFF, detalle = pieza != "cuarto_azotea") }
            TINACOS[pieza]?.let { m.prisma(Capa.LEJOS, Celda.tinaco, x, z, h, h + 1.5f, 0.5f, it, tapa = true) }
        }
    }

    private fun rotulo(m: Malla3d, l: Lote, ax: Float, z0: Float, bx: Float, z1: Float, alFinal: Boolean, r: Azar) {
        if (!r.prob(0.6f)) return
        val dx = (bx - ax) / l.fondo; val dz = (z1 - z0) / l.fondo
        val s = if (alFinal) l.fondo - 5.2f else 1.2f
        val ox = -dz * 0.03f; val oz = dx * 0.03f
        val x = ax + dx * s + ox; val z = z0 + dz * s + oz
        m.pared(Capa.SOLIDO, r.de(ROTULOS), x, z, x + dx * 4f, z + dz * 4f, CiudadPlan.ALTO_ACERA, CiudadPlan.ALTO_ACERA + 2.8f, 0xF4EEE2, luzAbajo = 0.86f)
    }

    /** El rótulo de un módulo del frente: en bandera si es negocio, para leerlo por los dos lados al ir por la banqueta; si es casa o nave, su placa. */
    private fun letrero(m: Malla3d, l: Lote, abajo: Celda, i: Int, ax: Float, z0: Float, bx: Float, z1: Float) {
        if (abajo !in DE_NEGOCIO) {
            Rotulos3d.placa(abajo, l.semilla, i)?.let { placa(m, it, Rotulos3d.dice(it, l.semilla, i), ax, z0, bx, z1, CiudadPlan.ALTO_ACERA, Lote.ALTO_PISO) }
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
        val frente = az.de(BARDAS)
        val modulos = max(1, (l.ancho / 4f + 0.4f).toInt())
        for (i in 0 until modulos) {
            val f0 = i / modulos.toFloat(); val f1 = (i + 1) / modulos.toFloat()
            m.pared(Capa.SOLIDO, frente, e[0] + (e[2] - e[0]) * f0, e[1] + (e[3] - e[1]) * f0, e[0] + (e[2] - e[0]) * f1, e[1] + (e[3] - e[1]) * f1, -0.04f, h, 0xFFFFFF, luzAbajo = 0.85f)
        }
        Rotulos3d.placaDeBarda(frente, l.semilla, plan.cercaDeCampus(l.cx, l.cz))?.let {
            val k = ArteCiudad.cual(l.semilla, 95, modulos); val f0 = k / modulos.toFloat(); val f1 = (k + 1) / modulos.toFloat()
            placa(m, it, Rotulos3d.dice(it, l.semilla, 0), e[0] + (e[2] - e[0]) * f0, e[1] + (e[3] - e[1]) * f0, e[0] + (e[2] - e[0]) * f1, e[1] + (e[3] - e[1]) * f1, 0f, h)
        }
        val bx = l.nx * 0.2f; val bz = l.nz * 0.2f
        val lado = ArteCiudad.costadoDeBarda(l.semilla)
        m.paredRepetida(Capa.SOLIDO, lado, e[2] - bx, e[3] - bz, e[0] - bx, e[1] - bz, -0.04f, h, 0xE8E0D4, 4f, 3f)
        m.cuad(Capa.SOLIDO, Celda.concreto, e[0], h, e[1], e[2], h, e[3], e[2] - bx, h, e[3] - bz, e[0] - bx, h, e[1] - bz, 0xD8D0C4, LuzPs1.ARRIBA)
        m.paredRepetida(Capa.SOLIDO, lado, e[2], e[3], e[4], e[5], -0.04f, h, 0xE8E0D4)
        m.paredRepetida(Capa.SOLIDO, lado, e[4], e[5], e[6], e[7], -0.04f, h, 0xE8E0D4)
        m.paredRepetida(Capa.SOLIDO, lado, e[6], e[7], e[0], e[1], -0.04f, h, 0xE8E0D4)
        m.piso(Capa.SUELO, ArteCiudad.baldio(l.semilla), e, 0.03f, 0xE8E0C8, 6f, plan.predios)
        val x = l.cx - l.nx * l.fondo * 0.5f; val z = l.cz - l.nz * l.fondo * 0.5f
        kit(if (plan.juntoACampus(x, z)) ArteCiudad.arbolAngosto(az.f()) else ArteCiudad.arbolDePatio(az.f()))?.let { m.modelo(it, x, 0f, z, az.entre(0f, 6.28f), 1f) }
        // Sembrada adentro, pegada a la barda: lo que se ve desde la calle son sus flores asomándose.
        if (az.prob(0.5f)) kit(ArteCiudad.variante("bugambilia", l.semilla))?.let { m.modelo(it, e[0] + l.ux * 1.6f - l.nx * 1.1f, 0f, e[1] + l.uz * 1.6f - l.nz * 1.1f, CiudadPlan.rumboDe(l.nx, l.nz), 1.25f, detalle = true) }
    }

    private fun bodega(m: Malla3d, l: Lote, az: Azar) {
        val e = l.esquinas
        val h = CiudadPlan.ALTO_ACERA + l.alto
        val color = az.de(COLORES_BODEGA)
        val lamina = ArteCiudad.lamina(l.semilla)
        val nave = if (az.prob(0.5f)) az.de(NAVES) else null
        val modulos = max(1, (l.ancho / 4f + 0.4f).toInt())
        for (i in 0 until modulos) {
            val f0 = i / modulos.toFloat(); val f1 = (i + 1) / modulos.toFloat()
            val ax = e[0] + (e[2] - e[0]) * f0; val z0 = e[1] + (e[3] - e[1]) * f0
            val bx = e[0] + (e[2] - e[0]) * f1; val z1 = e[1] + (e[3] - e[1]) * f1
            m.pared(Capa.SOLIDO, nave ?: if (i == modulos / 2) Celda.persiana else Celda.block, ax, z0, bx, z1, -0.04f, 3.4f, 0xFFFFFF, luzAbajo = 0.85f)
            m.pared(Capa.SOLIDO, lamina, ax, z0, bx, z1, 3.4f, h, color)
            if (nave != null && !l.interior && i == modulos / 2) Rotulos3d.placa(nave, l.semilla, i)?.let { placa(m, it, Rotulos3d.dice(it, l.semilla, i), ax, z0, bx, z1, -0.04f, 3.44f) }
        }
        for (k in 0..2) {
            val i = (k * 2 + 2) % 8; val j = (k * 2 + 4) % 8
            val y0 = desde(if (k == 0) l.tapaDer else if (k == 2) l.tapaIzq else 0f, -0.04f)
            m.paredRepetida(Capa.SOLIDO, lamina, e[i], e[i + 1], e[j], e[j + 1], y0, h, color, 8f, 6f, 0.85f)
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
            ClaseHuella.PARQUE -> m.piso(Capa.SUELO, ArteCiudad.parque(h.raiz.id), h.p, 0.10f, 0xF0F0E0, 8f, plan.predios)
            ClaseHuella.PLAZA -> m.piso(Capa.SUELO, ArteCiudad.plaza(h.raiz.id), h.p, 0.11f, 0xF4E6DA, 4f, plan.predios)
            ClaseHuella.CANCHA -> m.piso(Capa.SUELO, ArteCiudad.cancha(h.raiz.id, abs(areaPoligono(h.raiz.p))), h.p, 0.11f, 0xFFFFFF, 8f, plan.predios)
            ClaseHuella.ESTACIONAMIENTO -> m.piso(Capa.SUELO, ArteCiudad.estacionamiento(h.raiz.id), h.p, 0.09f, 0xE8E2DA, 8f, plan.predios)
            ClaseHuella.AGUA -> m.piso(Capa.SUELO, Celda.agua, h.p, 0.05f, 0xFFFFFF, 8f, plan.predios)
            ClaseHuella.TECHO -> techo(m, h)
            else -> edificioReal(m, h)
        }
    }

    private fun edificioReal(m: Malla3d, h: Huella3d) {
        val az = Azar(h.id * 13 + 5)
        val escuela = h.clase == ClaseHuella.ESCUELA
        val pisos = max(1, (h.alto / 3f + 0.4f).toInt())
        val alto = h.alto; val hp = alto / pisos
        val arriba = if (escuela) Celda.piso_aula else if (pisos >= 4) az.de(PISOS_EDIFICIO) else az.de(PISOS_CASA)
        val entrada = when {
            escuela -> if (az.prob(0.5f)) Celda.muro_escuela_primaria_publica else Celda.puerta_doble
            pisos <= 2 && az.prob(0.3f) -> az.de(PLANTA_BAJA_PUBLICA)
            else -> null
        }
        val color = az.de(COLORES)
        val n = h.p.size / 2
        val inverso = areaPoligono(h.p) < 0
        for (i in 0 until n) {
            // Las paredes miran hacia fuera: se recorre el polígono en el sentido que deja el interior a la espalda.
            val i0 = if (inverso) i else (i + 1) % n; val i1 = if (inverso) (i + 1) % n else i
            val ax = h.p[i0 * 2]; val z0 = h.p[i0 * 2 + 1]; val bx = h.p[i1 * 2]; val z1 = h.p[i1 * 2 + 1]
            val largo = sqrt((bx - ax) * (bx - ax) + (z1 - z0) * (z1 - z0))
            if (largo < 0.3f) continue
            if (largo < 2.4f) { m.paredRepetida(Capa.SOLIDO, Celda.muro_blanco, ax, z0, bx, z1, -0.04f, alto, color); continue }
            val mods = max(1, (largo / 4f + 0.5f).toInt())
            for (k in 0 until mods) for (p in 0 until pisos) {
                val f0 = k / mods.toFloat(); val f1 = (k + 1) / mods.toFloat()
                val cel = when {
                    p > 0 -> arriba
                    entrada != null && k == mods / 2 -> entrada
                    escuela -> Celda.piso_aula
                    k % 3 == 1 -> Celda.zaguan
                    else -> arriba
                }
                m.pared(
                    Capa.SOLIDO, cel, ax + (bx - ax) * f0, z0 + (z1 - z0) * f0, ax + (bx - ax) * f1, z0 + (z1 - z0) * f1,
                    if (p == 0) -0.02f else p * hp, (p + 1) * hp, 0xFFFFFF, if (az.prob(0.55f)) Marca3d.VENTANA else 0, luzAbajo = if (p == 0) 0.86f else 1f,
                )
                if (p == 0 && cel == Celda.muro_clinica_barrio) Rotulos3d.placa(cel, h.id, k)?.let {
                    placa(m, it, Rotulos3d.dice(it, h.id, k), ax + (bx - ax) * f0, z0 + (z1 - z0) * f0, ax + (bx - ax) * f1, z0 + (z1 - z0) * f1, 0f, hp)
                }
            }
            m.paredRepetida(Capa.SOLIDO, Celda.concreto, ax, z0, bx, z1, alto, alto + 0.5f, 0xE8E2D8, 6f, 3f)
        }
        m.piso(Capa.SOLIDO, ArteCiudad.azotea(!(escuela || az.prob(0.5f)), h.id), h.p, alto + 0.02f, 0xFFFFFF, 8f)
    }

    private fun techo(m: Malla3d, h: Huella3d) {
        val y = max(3f, h.alto)
        m.piso(Capa.SUELO, Celda.concreto, h.p, 0.07f, 0xD8D2C8, 4f, plan.predios)
        for (i in h.columnas.indices step 2) m.prisma(Capa.SOLIDO, Celda.concreto, h.columnas[i], h.columnas[i + 1], 0.07f, y, 0.16f, 0xB8B4AC, tapa = false)
        m.piso(Capa.RECORTE, Celda.lamina, h.p, y, 0xF0E8DC, 6f)
        val n = h.p.size / 2
        for (i in 0 until n) {
            val j = (i + 1) % n
            m.cuad(Capa.RECORTE, Celda.lamina, h.p[i * 2], y - 0.4f, h.p[i * 2 + 1], h.p[j * 2], y - 0.4f, h.p[j * 2 + 1], h.p[j * 2], y, h.p[j * 2 + 1], h.p[i * 2], y, h.p[i * 2 + 1], 0xD04038, 0.95f, v1 = 0.2f)
        }
    }

    companion object {
        private const val LOSETAS = 8
        /** El asfalto que tapa un islote: debajo de los arroyos y encima del terreno, que va a -0.04. */
        private const val BAJO_ARROYO = -0.01f
        /** Más hondo que el suelo de cualquier campus. */
        private const val BAJO_CAMPUS = -0.14f
        private const val RENDIJA = 3f
        private val ENTERO = listOf(0f, 1f)
        /** Del centro de una pieza de banqueta o andador a su esquina más lejana, con holgura. */
        private const val ALCANCE_PIEZA = 5f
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
        /** Metros que una placa se separa de su muro. */
        private const val PEGADA = 0.04f
        private val CON_TOLDO = setOf(Celda.tortilleria, Celda.taqueria, Celda.papeleria, Celda.estetica, Celda.fonda, Celda.panaderia)
        private val SACAN = mapOf(
            Celda.abarrotes to listOf("arcade", "refrigerador"), Celda.conveniencia to listOf("arcade", "refrigerador"),
            Celda.fonda to listOf("mesa_plastico", "rockola"), Celda.taqueria to listOf("mesa_plastico", "tanque_gas"),
            Celda.vulcanizadora to listOf("llantas", "tambo"), Celda.tortilleria to listOf("huacales"), Celda.panaderia to listOf("huacales"),
        )
        private val ROTULOS = listOf(Celda.barda_sonidero, Celda.mural_maguey, Celda.ciego_anuncio, Celda.barda_sonidero, Celda.cortina_grafiti,
            Celda.muro_barda_anuncio_baile_sonidero_inventado, Celda.muro_barda_blanca_grafiti, Celda.muro_mural_ajolotes,
            Celda.muro_mural_luchadores_inventados, Celda.muro_mural_maiz_volcanes, Celda.muro_mural_catrina,
            Celda.muro_mural_estudiantes, Celda.muro_mural_metro_naranja)
        /** Casa pintada pareja: planta baja, pisos de arriba y color de sus costados. */
        private class Pintada(val abajo: Celda, val arriba: Celda, val color: Int)
        private val PINTADAS = listOf(
            Pintada(Celda.casa_casa_planta_baja_amarillo_mango, Celda.alto_piso_alto_amarillo_mango_balcon, 0xE9A64A),
            Pintada(Celda.casa_casa_planta_baja_azul_anil, Celda.alto_piso_alto_azul_anil_dos, 0x2F5FB0),
            Pintada(Celda.casa_casa_planta_baja_rosa_mexicano, Celda.alto_piso_alto_rosa_mexicano_balcon, 0xD8397F),
            Pintada(Celda.casa_casa_planta_baja_verde_menta, Celda.alto_piso_alto_verde_menta_ropa, 0x9ED8BF),
            Pintada(Celda.casa_casa_planta_baja_terracota_zaguan, Celda.alto_piso_alto_terracota_ventana_arco, 0xB9643F),
            Pintada(Celda.casa_casa_planta_baja_blanco_guardapolvo, Celda.alto_piso_alto_blanco_aire_acondicionado, 0xEDE8DC),
            Pintada(Celda.casa_casa_planta_baja_lila_ventana, Celda.alto_piso_alto_lila_persiana_cerrada, 0xB9A0D0),
            Pintada(Celda.casa_casa_planta_baja_naranja_cochera, Celda.alto_piso_alto_naranja_antena_cables, 0xE07B39),
            Pintada(Celda.casa_casa_planta_baja_tabique_aparente, Celda.alto_piso_alto_tabique_aparente_ventana, 0xB0705A),
            Pintada(Celda.casa_casa_planta_baja_block_gris, Celda.alto_piso_alto_block_gris_varillas, 0xA9A79F),
            Pintada(Celda.casa_casa_planta_baja_crema_cantera, Celda.alto_piso_alto_crema_cornisa_cantera, 0xE8DAB4),
            Pintada(Celda.casa_casa_planta_baja_turquesa_nicho, Celda.alto_piso_alto_turquesa_celosia, 0x35A79C),
            Pintada(Celda.casa_casa_planta_baja_gris_moderno, Celda.alto_piso_alto_gris_moderno_ventanal, 0x8E9196),
            Pintada(Celda.casa_casa_planta_baja_durazno_dos, Celda.alto_piso_alto_durazno_terraza_barandal, 0xF0B48C),
            Pintada(Celda.casa_casa_planta_baja_mostaza_reja, Celda.alto_piso_alto_mostaza_toldo_lona, 0xD6A02E),
            Pintada(Celda.casa_casa_planta_baja_beige_herreria, Celda.alto_piso_alto_beige_ventana_bano, 0xD9C6A0),
        )
        private val BAJOS_CASA = listOf(Celda.zaguan, Celda.casa_ventana, Celda.zaguan, Celda.casa_ventana, Celda.cortina_grafiti, Celda.zaguan,
            Celda.casa_casa_planta_baja_verde_bandera, Celda.casa_casa_planta_baja_rojo_oxido, Celda.casa_casa_planta_baja_azul_cielo,
            Celda.casa_casa_planta_baja_cafe_cortina, Celda.casa_casa_planta_baja_blanco_percudido, Celda.casa_casa_planta_baja_verde_olivo,
            Celda.casa_casa_planta_baja_coral_azulejo, Celda.casa_casa_planta_baja_vino_puerta, Celda.obj_porton_cochera)
        private val PISOS_CASA = listOf(Celda.piso_mamey, Celda.piso_azul, Celda.piso_tabique, Celda.piso_block, Celda.piso_menta, Celda.piso_amarillo, Celda.piso_blanco, Celda.piso_rosa)
        private val PISOS_EDIFICIO = listOf(Celda.piso_unidad, Celda.piso_setentas, Celda.piso_unidad, Celda.piso_oficina, Celda.piso_blanco,
            Celda.alto_piso_alto_concreto_setenta_ventana, Celda.alto_piso_alto_mosaico_veneciano_azul, Celda.alto_piso_alto_mosaico_veneciano_verde,
            Celda.alto_piso_alto_ladrillo_rojo_barnizado, Celda.alto_piso_alto_edificio_vivienda_blanco, Celda.alto_piso_alto_edificio_vivienda_ocre,
            Celda.alto_piso_alto_oficina_vidrio_marcos, Celda.alto_piso_alto_oficina_vieja_persianas, Celda.muro_unidad_habitacional_piso_tipo)
        private val BARDAS = listOf(Celda.barda_sonidero, Celda.mural_maguey, Celda.cortina_grafiti, Celda.tabique, Celda.block, Celda.barda_sonidero,
            Celda.muro_barda_block_bugambilia_pintada, Celda.muro_barda_anuncio_baile_sonidero_inventado, Celda.muro_barda_blanca_grafiti,
            Celda.muro_mural_ajolotes, Celda.muro_mural_luchadores_inventados, Celda.muro_mural_maiz_volcanes,
            Celda.muro_mural_catrina, Celda.muro_mural_estudiantes, Celda.muro_mural_metro_naranja,
            Celda.muro_parque_juegos_barda, Celda.piso_piedra_braza, Celda.piso_block_enjarre_medias, Celda.piso_tabique_pintado_blanco)
        private val NAVES = listOf(Celda.muro_nave_industrial_lamina_porton, Celda.muro_bodega_tabique_ventanas_altas_rotas, Celda.muro_fabrica_antigua_letrero_borrado)
        private val PLANTA_BAJA_PUBLICA = listOf(Celda.muro_clinica_barrio, Celda.muro_mercado_publico_arcos, Celda.muro_plaza_comercial_chica, Celda.muro_cine_viejo_barrio, Celda.muro_hotel_paso, Celda.muro_entrada_vecindad)
        private val AZOTEA = listOf("tendedero", "antena", "varillas", "cuarto_azotea", "tanque_gas", "jaula_azotea", "tinaco", "tendedero")
        /** Tinte del prisma que hace de tinaco cuando queda lejos. */
        private val TINACOS = mapOf("tinaco" to 0xFFFFFF, "tinaco_negro" to 0x6E6E74, "tinaco_gris" to 0xA8A8AC)
        /** Colores de fachada: rosa mexicano, azul rey, mamey, amarillo, verde agua, morado, blanco, terracota. */
        private val COLORES = listOf(0xE86AA6, 0x4F7FD0, 0xF0A070, 0xF2C84B, 0x7CCDB0, 0xA986C9, 0xF5F0E6, 0xC96A4A, 0x9CC46A, 0xEFE0C0)
        private val COLORES_TOLDO = listOf(0xFF7FB0, 0xE84A3C, 0x3F8FD8, 0xF2C230, 0x46B06A)
        private val COLORES_BODEGA = listOf(0xC8CCD0, 0x9FB4C8, 0xB8C4A8, 0xD8B090)
    }
}
