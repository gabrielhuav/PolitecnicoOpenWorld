package ovh.gabrielhuav.pow.features.map_exterior.world3d

import android.opengl.GLES20
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Lo que necesita un mosaico para dibujarse: las mallas que hay y con qué texturas. Lo llena el renderer una sola vez. */
internal class MallasSombra(val ciudad: Collection<ZonaGpu>) {
    var campus: Array<ZonaGpu?> = arrayOfNulls(0)
    var atlas = 0; var fachadas = 0; var barrio = 0; var objetos = 0
    /** Sin la textura de objetos sus recortes echarían sombra de cuadro lleno. */
    var hayObjetos = false
    /** Imagen del campus que trae la suya. Mientras no llega, sus recortes tampoco cuentan. */
    var hoja = 0; var hayHoja = false
}

/**
 * Sombras y luz de lo que no se mueve, en dos mapas del mundo visto desde arriba:
 *  - [texSol]: cada punto del piso mira hacia el sol y guarda qué hay en ese rayo y a qué altura. Vale para pisos, muros y gente: quien
 *    esté más abajo de eso, a lo largo del mismo rayo, está en la sombra.
 *  - [texPiso]: luz de postes y de ventanas prendidas, y lo oscuro al pie de las cosas.
 * Los dos son una rejilla de mosaicos de una zona (64 m) que da la vuelta: al caminar solo se pinta el renglón nuevo, y un mosaico se
 * repite cuando llega o cambia una zona o cuando el sol ya se movió. Los texeles están fijos al mundo, así que la sombra no nada al mover
 * la cámara. En cada cuadro se pinta muy poco ([Medida.porCuadro]). Todo corre en el hilo de dibujo.
 */
internal class Sombras3d(private val rafaga: Rafaga3d, private val mallas: MallasSombra) {
    /**
     * [sol] y [piso] = pixeles por lado de cada mapa; [porCuadro] = cuántos pasos de mosaico ([paso]) se dan como mucho en un
     * cuadro mientras falte lo de alrededor de la cámara (después, uno); [giro] = cuánto puede moverse el sol (en tangente) antes de repetir un mosaico; [orilla] = hasta dónde se ve entera;
     * [cupo] = índices que se mandan como mucho en un paso: si no alcanza (los campus traen cientos de miles), el paso sigue en el otro cuadro.
     */
    private class Medida(val sol: Int, val piso: Int, val porCuadro: Int, val giro: Float, val orilla: Float, val cupo: Int)

    private class Mosaico {
        var ix = Int.MIN_VALUE; var iz = Int.MIN_VALUE
        /** Ya se pintó alguna vez en este lugar del mundo. */
        var hay = false
        /** Lo mismo para la mitad del piso, que no depende del sol: sus charcos no se apagan cuando el sol se mete. */
        var hayPiso = false
        var faltaSol = true; var faltaPiso = true
        /** Cuadro en que cambió algo: se espera un poco por si siguen llegando zonas vecinas. */
        var desde = 0
        var kx = 0f; var kz = 0f
    }

    /** 0 mientras lo que rodea a la cámara no esté pintado; luego sube en medio segundo. */
    var presencia = 0f
        private set
    /** Igual que [presencia], para el mapa del piso. En 0 también cuando la tarjeta no puede con los mapas: su memoria trae basura. */
    var presenciaPiso = 0f
        private set
    var texSol = 0; private set
    var texPiso = 0; private set
    /** Corrido de la sombra por metro de altura, hacia el este y hacia el sur. */
    var kx = 0f; private set
    var kz = 0f; private set
    /** Pasos de mosaico dados desde que se abrió: para medir. */
    var pintados = 0; private set
    /** Índices que se mandaron para pintarlos: es lo que más le pesa a una Mali-400. */
    var indices = 0L; private set
    /** A estos metros de la cámara la sombra empieza a desvanecerse; [DESVANECE] más allá ya no hay. */
    val orilla: Float get() = medida.orilla

    private var medida = Medida(0, 0, 1, 1f, 60f, 0)
    private var calidad: Calidad3d? = null
    private val mosaicos = Array(N * N) { Mosaico() }
    private var fboSol = 0; private var fboPiso = 0
    private var fboCrudo = 0; private var texCrudo = 0; private var profCrudo = 0; private var crudo = 0
    private var sirve = true
    private var pSolido: Programa3d? = null; private var pHueco: Programa3d? = null; private var pDerrame: Programa3d? = null
    private var pJuntaSol: Programa3d? = null; private var pJuntaPiso: Programa3d? = null; private var pSuelto: Programa3d? = null
    private var version = -1
    /**
     * El mosaico que se está pintando, qué mitad y en qué paso va. Cada mitad se reparte en varios cuadros (la del sol en 2, la del piso
     * en 4): de un jalón son cientos de miles de vértices, y una tarjeta de gama baja se trabaría al cruzar de una zona a otra.
     */
    private var enCurso: Mosaico? = null
    private var cursoX = 0; private var cursoZ = 0; private var cursoPiso = false; private var paso = 0; private var cursoKx = 0f; private var cursoKz = 0f
    /** Dentro de un paso: mallas ya dibujadas en cuadros anteriores, mallas revisadas en este, índices que quedan y si faltó alguna. */
    private var avance = 0; private var vistas = 0; private var queda = 0; private var faltaron = false
    private val plano = FloatArray(16)
    private val cuadro: FloatBuffer = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)) }

    /** Contexto nuevo: lo de antes ya no existe en la tarjeta. */
    fun reiniciar(suelto: Programa3d?) {
        fboSol = 0; fboPiso = 0; fboCrudo = 0; texSol = 0; texPiso = 0; texCrudo = 0; profCrudo = 0; calidad = null; sirve = true
        pSolido = Sombreadores3d.mosaico(false); pHueco = Sombreadores3d.mosaico(true); pDerrame = Sombreadores3d.derrame()
        pJuntaSol = Sombreadores3d.junta(false); pJuntaPiso = Sombreadores3d.junta(true); pSuelto = suelto
        todo()
    }

    /** Todo lo pintado dejó de valer (otro origen, otra calidad). */
    fun todo() { enCurso = null; for (m in mosaicos) { m.ix = Int.MIN_VALUE; m.hay = false; m.hayPiso = false }; presencia = 0f; presenciaPiso = 0f }

    /** Llegó, cambió o se fue una malla: se repiten los mosaicos a los que llega su sombra. */
    fun cambio(m: MallaLista, ahora: Int) {
        if (m.nIndices == 0) return
        val h = m.max[1]
        val x0 = m.min[0] - max(0f, kx * h); val x1 = m.max[0] - min(0f, kx * h); val z0 = m.min[2] - max(0f, kz * h); val z1 = m.max[2] - min(0f, kz * h)
        for (q in mosaicos) {
            if (q.ix == Int.MIN_VALUE) continue
            val a = q.ix * LADO; val b = q.iz * LADO
            if (x0 < a + LADO && x1 > a && z0 < b + LADO && z1 > b) { q.faltaSol = true; q.desde = ahora }
            if (m.min[0] - 2f < a + LADO && m.max[0] + 2f > a && m.min[2] - 2f < b + LADO && m.max[2] + 2f > b) { q.faltaPiso = true; q.desde = ahora }
        }
    }

    /** Pone al día los mapas alrededor de (x, z). Cambia de imagen de destino: se llama antes de empezar el cuadro. */
    fun actualizar(x: Float, z: Float, amb: Ambiente3d, c: Calidad3d, mundo: Mundo3d, versionMundo: Int, ahora: Int, dt: Float) {
        if (!preparar(c)) return
        if (version != versionMundo) { version = versionMundo; for (m in mosaicos) { m.faltaPiso = true; m.desde = ahora } }
        // El mapa corre con el sol sin brincos: lo que cada mosaico trae de atraso no llega a un texel.
        kx = amb.dir[0] / amb.dir[1]; kz = amb.dir[2] / amb.dir[1]
        var hechos = 0; var cerca = true; var cercaPiso = true
        val bx = floor(x / LADO + 0.5f).toInt() - N / 2; val bz = floor(z / LADO + 0.5f).toInt() - N / 2
        var pinto = false
        while (true) {
            var mejor: Mosaico? = null; var valor = Float.MAX_VALUE
            for (i in 0 until N) for (j in 0 until N) {
                val ix = bx + i; val iz = bz + j; val m = mosaicos[lugar(iz) * N + lugar(ix)]
                if (m.ix != ix || m.iz != iz) { m.ix = ix; m.iz = iz; m.hay = false; m.hayPiso = false; m.faltaSol = true; m.faltaPiso = true }
                val dx = max(0f, max(ix * LADO - x, x - (ix + 1) * LADO)); val dz = max(0f, max(iz * LADO - z, z - (iz + 1) * LADO)); val d = dx * dx + dz * dz
                if (d < CERCA * CERCA) { cerca = cerca && m.hay; cercaPiso = cercaPiso && m.hayPiso }
                val atraso = max(abs(m.kx - kx), abs(m.kz - kz))
                // El sol brincó (se durmió, cargó otra partida): lo pintado ya no sirve ni para mientras.
                if (m.hay && atraso > 0.25f) { m.hay = false; m.faltaSol = true; presencia = 0f }
                // Primero lo que nunca se ha pintado, luego lo que cambió y al final lo que el sol dejó atrás.
                val v = if (!m.hay || !m.hayPiso) d else if ((m.faltaSol || m.faltaPiso) && ahora - m.desde >= ESPERA) 1e6f + d else if (atraso > medida.giro) 2e6f - atraso * 1e5f else continue
                if (v < valor) { valor = v; mejor = m }
            }
            val m = enCurso?.takeIf { it.ix == cursoX && it.iz == cursoZ } ?: mejor ?: break
            // Si lo de alrededor ya está, lo de más allá no corre prisa: se pinta antes de que se alcance a ver.
            if (hechos++ >= (if (cerca) 1 else medida.porCuadro)) break
            if (!pinto) soltarMapas()
            pinto = true
            pintar(m, mundo)
            // Lo que solo movió el sol puede esperar: un paso por cuadro.
            if (valor > 1.5e6f) break
        }
        if (pinto) soltar()
        presencia = if (cerca) min(1f, presencia + dt * 2.5f) else max(0f, presencia - dt * 6f)
        presenciaPiso = if (cercaPiso) min(1f, presenciaPiso + dt * 2.5f) else max(0f, presenciaPiso - dt * 6f)
    }

    private fun lugar(i: Int): Int = i and (N - 1)

    private fun preparar(c: Calidad3d): Boolean {
        if (c == calidad) return sirve
        calidad = c; medida = medidaDe(c); todo()
        borrar()
        texSol = textura(medida.sol, true); fboSol = destino(texSol); texPiso = textura(medida.piso, true); fboPiso = destino(texPiso)
        crudo = medida.sol / N + MARGEN * 2
        texCrudo = textura(crudo, false); fboCrudo = destino(texCrudo)
        val t = IntArray(1)
        GLES20.glGenRenderbuffers(1, t, 0); profCrudo = t[0]
        GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, profCrudo); GLES20.glRenderbufferStorage(GLES20.GL_RENDERBUFFER, GLES20.GL_DEPTH_COMPONENT16, crudo, crudo)
        GLES20.glFramebufferRenderbuffer(GLES20.GL_FRAMEBUFFER, GLES20.GL_DEPTH_ATTACHMENT, GLES20.GL_RENDERBUFFER, profCrudo)
        sirve = true
        for (f in intArrayOf(fboSol, fboPiso, fboCrudo)) {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, f)
            if (GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) != GLES20.GL_FRAMEBUFFER_COMPLETE) sirve = false
            else { GLES20.glClearColor(0f, 0f, 0f, 0f); GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT) }
        }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        Log.i(ETIQUETA, "Sombras en $c: mapas de ${medida.sol} y ${medida.piso}, mosaico de $crudo${if (sirve) "" else " (la tarjeta no puede: se quedan las manchas)"}")
        return sirve
    }

    private fun borrar() {
        if (fboSol == 0) return
        GLES20.glDeleteFramebuffers(3, intArrayOf(fboSol, fboPiso, fboCrudo), 0); GLES20.glDeleteTextures(3, intArrayOf(texSol, texPiso, texCrudo), 0)
        GLES20.glDeleteRenderbuffers(1, intArrayOf(profCrudo), 0)
        fboSol = 0
    }

    private fun textura(lado: Int, repetir: Boolean): Int {
        val t = IntArray(1); GLES20.glGenTextures(1, t, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, t[0])
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, lado, lado, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
        for (p in intArrayOf(GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_TEXTURE_MAG_FILTER)) GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, p, GLES20.GL_LINEAR)
        for (p in intArrayOf(GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_TEXTURE_WRAP_T)) GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, p, if (repetir) GLES20.GL_REPEAT else GLES20.GL_CLAMP_TO_EDGE)
        return t[0]
    }

    private fun destino(t: Int): Int {
        val f = IntArray(1); GLES20.glGenFramebuffers(1, f, 0)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, f[0]); GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, t, 0)
        return f[0]
    }

    // ── Un mosaico ──────────────────────────────────────────────────────────
    private fun pintar(m: Mosaico, mundo: Mundo3d) {
        val cx = (m.ix + 0.5f) * LADO; val cz = (m.iz + 0.5f) * LADO
        // Medio lado en metros de lo que se pinta: el mosaico y un margen, para que el suavizado no deje costura.
        val medio = LADO / 2f * crudo / (crudo - MARGEN * 2)
        GLES20.glDisable(GLES20.GL_CULL_FACE); GLES20.glDisable(GLES20.GL_BLEND); GLES20.glDisable(GLES20.GL_POLYGON_OFFSET_FILL); GLES20.glDisable(GLES20.GL_STENCIL_TEST)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0); GLES20.glClearColor(0f, 0f, 0f, 0f)
        if (enCurso !== m || m.ix != cursoX || m.iz != cursoZ) {
            // Lo que falta se tacha al empezar: si a la mitad llega otra zona, se vuelve a anotar y el mosaico se repite.
            enCurso = m; cursoX = m.ix; cursoZ = m.iz; paso = 0; avance = 0; cursoKx = kx; cursoKz = kz; cursoPiso = m.faltaPiso && !m.faltaSol
            if (cursoPiso) m.faltaPiso = false else m.faltaSol = false
        }
        pintados++; vistas = 0; queda = medida.cupo; faltaron = false
        if (cursoPiso) {
            piso(cx, cz, medio, mundo, paso)
            if (faltaron) return
            avance = 0
            if (++paso < PASOS_PISO) return
            junta(pJuntaPiso, fboPiso, medida.piso, m, 1.25f); m.hayPiso = true
        } else {
            sol(cx, cz, medio, paso)
            if (faltaron) return
            avance = 0
            if (++paso < PASOS_SOL) return
            junta(pJuntaSol, fboSol, medida.sol, m, 1f); m.kx = cursoKx; m.kz = cursoKz; m.hay = true
        }
        enCurso = null
    }

    private fun crudo() { GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fboCrudo); GLES20.glViewport(0, 0, crudo, crudo); GLES20.glDepthMask(true) }

    private fun sol(cx: Float, cz: Float, medio: Float, paso: Int) {
        crudo()
        GLES20.glEnable(GLES20.GL_DEPTH_TEST); GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        if (paso == 0 && avance == 0) GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        // Lo que levanta menos de esto (banquetas, pisos del campus) queda fuera del rango y no echa sombra.
        if (paso == 0) opacas(cx, cz, medio, cursoKx, cursoKz, 0.26f, 40f) else recortadas(cx, cz, medio, cursoKx, cursoKz, 0.26f, 40f, conCopas = true)
    }

    /** Lo oscuro al pie de las cosas: lo que hay a la altura de las rodillas, inclinado hacia tres lados para que un muro se vea desde arriba. */
    private fun piso(cx: Float, cz: Float, medio: Float, mundo: Mundo3d, paso: Int) {
        crudo()
        if (paso == 0 && avance == 0) GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        if (paso < 3) {
            GLES20.glColorMask(false, false, false, true)
            opacas(cx, cz, medio, LADEO[paso * 2], LADEO[paso * 2 + 1], 0.16f, 1.3f); recortadas(cx, cz, medio, LADEO[paso * 2], LADEO[paso * 2 + 1], 0.16f, 1.3f, conCopas = false)
            GLES20.glColorMask(true, true, true, true)
            return
        }
        GLES20.glColorMask(true, true, true, false)
        GLES20.glEnable(GLES20.GL_BLEND); GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE)
        pDerrame?.let { p ->
            p.usar(); GLES20.glUniform1i(p.u("u_tex"), 0); GLES20.glUniform4f(p.u("u_corre"), 0f, 0f, 1f / medio, 0f)
            capas(p, cx, cz, medio, 0f, 0f, DERRAMAN)
        }
        if (!faltaron) faroles(cx, cz, medio, mundo)
        GLES20.glDisable(GLES20.GL_BLEND); GLES20.glColorMask(true, true, true, true)
    }

    /** Charco de cada poste: ancho y tenue, y otro chico y más claro justo debajo. Uno de cada cuatro ya es de luz blanca. */
    private fun faroles(cx: Float, cz: Float, medio: Float, mundo: Mundo3d) {
        val p = pSuelto ?: return
        plano.fill(0f); plano[0] = 1f / medio; plano[9] = 1f / medio; plano[15] = 1f
        p.usar(); GLES20.glUniformMatrix4fv(p.u("u_vp"), 1, false, plano, 0); GLES20.glUniform1i(p.u("u_tex"), 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, mallas.atlas); GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        rafaga.limpiar(); rafaga.celda(Celda.halo)
        mundo.plan.farolesCerca(cx, cz, medio * 1.42f + 12f) { fx, fz ->
            val x = fx - cx; val z = fz - cz; val blanco = blanca(fx, fz)
            if (blanco) rafaga.color(0.62f, 0.76f, 0.92f, 0.60f) else rafaga.color(1f, 0.62f, 0.27f, 0.66f)
            rafaga.piso(x, 0f, z, 11.5f, 11.5f, 0f)
            if (blanco) rafaga.color(0.80f, 0.90f, 1f, 0.50f) else rafaga.color(1f, 0.76f, 0.42f, 0.55f)
            rafaga.piso(x, 0f, z, 5.5f, 5.5f, 0f)
        }
        rafaga.dibujar(); rafaga.limpiar()
    }

    private fun opacas(cx: Float, cz: Float, medio: Float, kx: Float, kz: Float, abajo: Float, alto: Float) = pSolido?.let { listo(it, medio, kx, kz, abajo, alto); capas(it, cx, cz, medio, kx, kz, MACIZAS) }

    private fun recortadas(cx: Float, cz: Float, medio: Float, kx: Float, kz: Float, abajo: Float, alto: Float, conCopas: Boolean) = pHueco?.let {
        listo(it, medio, kx, kz, abajo, alto); GLES20.glUniform1i(it.u("u_tex"), 0)
        capas(it, cx, cz, medio, kx, kz, if (conCopas) CALADAS else CALADAS_BAJAS)
    }

    private fun listo(p: Programa3d, medio: Float, kx: Float, kz: Float, abajo: Float, alto: Float) {
        p.usar(); GLES20.glUniform4f(p.u("u_corre"), kx, kz, 1f / medio, 0f); GLES20.glUniform2f(p.u("u_rango"), 1f + abajo * 2f / alto, 2f / alto)
    }

    private fun capas(p: Programa3d, cx: Float, cz: Float, medio: Float, kx: Float, kz: Float, cuales: IntArray) {
        for (c in cuales) {
            val objetos = c == Capa.OBJETO || c == Capa.HOJAS || c == Capa.OBJETO_CERCA
            if (c != Capa.OBJETO && objetos && !mallas.hayObjetos) continue
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, if (objetos) mallas.objetos else if (c == Capa.FACHADA) mallas.fachadas else if (c == Capa.BARRIO) mallas.barrio else mallas.atlas)
            for (z in mallas.ciudad) zona(p, z, c, cx, cz, medio, kx, kz)
            var propia = false
            for (z in mallas.campus) {
                if (z == null || (z.propia && !mallas.hayHoja && c == Capa.RECORTE)) continue
                // Un campus con imagen propia solo usa capas del atlas: se cambia una textura por otra.
                if (z.propia != propia) { propia = z.propia; GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, if (propia) mallas.hoja else mallas.atlas) }
                zona(p, z, c, cx, cz, medio, kx, kz)
            }
        }
    }

    private fun zona(p: Programa3d, z: ZonaGpu, c: Int, cx: Float, cz: Float, medio: Float, kx: Float, kz: Float) {
        val m = z.m; val n = m.capas[c * 2 + 1]
        if (n == 0) return
        val h = m.max[1]
        if (m.min[0] - max(0f, kx * h) - cx > medio + 3f || m.max[0] - min(0f, kx * h) - cx < -medio - 3f || m.min[2] - max(0f, kz * h) - cz > medio + 3f || m.max[2] - min(0f, kz * h) - cz < -medio - 3f) return
        if (vistas++ < avance) return
        if (queda <= 0) { faltaron = true; return }
        avance++; queda -= n
        GLES20.glUniform4f(p.u("u_org"), m.ox - cx, 0f, m.oz - cz, m.escala)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, z.vb); GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, z.ib)
        Render3d.atributos(0); indices += n
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, n, GLES20.GL_UNSIGNED_SHORT, m.capas[c * 2] * 2)
    }

    /** Pasa lo recién pintado, suavizado y sin el margen, a su lugar del mapa. */
    private fun junta(p: Programa3d?, fbo: Int, lado: Int, m: Mosaico, paso: Float) {
        if (p == null) return
        val t = lado / N; val x = lugar(m.ix) * t; val y = lugar(m.iz) * t
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo)
        GLES20.glViewport(x, y, t, t); GLES20.glEnable(GLES20.GL_SCISSOR_TEST); GLES20.glScissor(x, y, t, t)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST); GLES20.glDepthMask(false)
        p.usar(); GLES20.glUniform1i(p.u("u_tex"), 0); GLES20.glUniform1f(p.u("u_px"), paso / crudo)
        GLES20.glUniform2f(p.u("u_trozo"), MARGEN / crudo.toFloat(), (crudo - MARGEN * 2) / crudo.toFloat())
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texCrudo)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0); cuadro.position(0)
        GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 0, cuadro)
        GLES20.glDisableVertexAttribArray(1); GLES20.glDisableVertexAttribArray(2)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glEnableVertexAttribArray(1); GLES20.glEnableVertexAttribArray(2)
        GLES20.glDisable(GLES20.GL_SCISSOR_TEST); GLES20.glDepthMask(true)
    }

    /** Los mapas siguen puestos en las unidades 1 y 2 desde el cuadro anterior: algunas tarjetas se atoran al pintar en una textura puesta para leer. */
    private fun soltarMapas() { for (i in 1..2) { GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + i); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0) }; GLES20.glActiveTexture(GLES20.GL_TEXTURE0) }

    private fun soltar() { GLES20.glEnable(GLES20.GL_DEPTH_TEST); GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0) }

    companion object {
        private const val ETIQUETA = "Mundo3dGL"
        /** Mosaicos por lado (potencia de dos) y metros de cada uno. */
        private const val N = 4
        const val LADO = CiudadPlan.ZONA
        /** Metros que cubre el mapa antes de dar la vuelta. */
        const val VUELTA = N * LADO
        /** Metros en que se desvanece. El mapa llega como mínimo a 96 de la cámara ([N] / 2 - 1/2 mosaicos). */
        const val DESVANECE = 28f
        /** Si falta algo a menos de esto, todavía no se enseñan las sombras. */
        private const val CERCA = 40f
        /** Cuadros que se espera tras un cambio, por si llegan más zonas juntas. */
        private const val ESPERA = 10
        private const val MARGEN = 4
        private const val PASOS_SOL = 2
        private const val PASOS_PISO = 4
        private val MACIZAS = intArrayOf(Capa.SOLIDO, Capa.DETALLE, Capa.FACHADA, Capa.OBJETO, Capa.BARRIO)
        private val CALADAS = intArrayOf(Capa.RECORTE, Capa.HOJAS, Capa.OBJETO_CERCA)
        private val CALADAS_BAJAS = intArrayOf(Capa.RECORTE, Capa.OBJETO_CERCA)
        private val DERRAMAN = intArrayOf(Capa.SOLIDO, Capa.FACHADA, Capa.BARRIO)
        /** Tres inclinaciones a 120 grados: cualquier muro asoma por los dos lados. */
        private val LADEO = floatArrayOf(0.46f, 0f, -0.23f, 0.40f, -0.23f, -0.40f)

        private fun medidaDe(c: Calidad3d): Medida = when (c) {
            Calidad3d.ALTA -> Medida(1024, 512, 12, 0.02f, 64f, 300_000)
            Calidad3d.MEDIA -> Medida(1024, 512, 6, 0.03f, 62f, 120_000)
            Calidad3d.BAJA -> Medida(512, 256, 2, 0.05f, 50f, 45_000)
        }

        /** ¿El poste de este lugar ya es de luz blanca? */
        fun blanca(x: Float, z: Float): Boolean = (floor(x * 0.7f).toInt() * 31 + floor(z * 0.7f).toInt() * 17) and 3 == 0
    }
}
