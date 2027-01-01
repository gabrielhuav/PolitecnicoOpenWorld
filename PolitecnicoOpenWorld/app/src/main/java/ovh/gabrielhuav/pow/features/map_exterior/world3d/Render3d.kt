package ovh.gabrielhuav.pow.features.map_exterior.world3d

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.util.Log
import ovh.gabrielhuav.pow.domain.models.survival.Weather
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.WorldMapState
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Un pedazo del mundo estático en la tarjeta gráfica. */
internal class ZonaGpu(val ix: Int, val iz: Int, val m: MallaLista, val vb: Int, val ib: Int, var version: Int) {
    var d2 = 0f
}

/** Terminación de las mallas de cerca de los coches y hasta qué parte de la distancia de detalle se usan. */
private const val FINO = "_fino"
private const val CERCA_FINO = 0.22f

/** Modelo del kit o personaje: dónde está dentro del búfer común y su esqueleto. */
internal class ModeloGpu(val parte: ParteP3d, val vb: Int, val ib: Int, val textura: Int, huesos: List<HuesoP3d>) {
    val esqueleto = Esqueleto3d(huesos.ifEmpty { listOf(HuesoP3d()) })
    val fino = parte.n.endsWith(FINO)
    val radio = max(1.2f, max(parte.max[2] - parte.min[2], parte.max[0] - parte.min[0]) * 0.6f + 0.3f)
    val alto = parte.max[1]
}

/** Metros a los que una flecha deja de dibujarse frente al jugador. */
private const val FLECHA_ENCIMA = 3.5f

/** Lo que el juego quiere señalar en el mundo: objetivos, coleccionables, botín. Lo publica la interfaz, lo lee el dibujo. */
class Marcador3d(val modelo: String, val lat: Double, val lon: Double, val r: Float, val g: Float, val b: Float, val columna: Boolean)

/**
 * Dibuja el mundo 3D en una imagen pequeña que luego se amplía sin suavizar. Todo corre en el hilo de OpenGL: lee el
 * estado del juego una vez por fotograma y no toca la interfaz.
 */
internal class Render3d(private val motor: Motor3d, private val estado: () -> WorldMapState) : GLSurfaceView.Renderer {
    @Volatile var marcadores: List<Marcador3d> = emptyList()
    /** Ruta a seguir (lat, lon, lat, lon…). */
    @Volatile var ruta: DoubleArray = DoubleArray(0)

    private val proy = FloatArray(16); private val vista = FloatArray(16); private val vp = FloatArray(16)
    private val frustum = Frustum()
    private val der = FloatArray(3); private val arr = FloatArray(3)
    private val huesos = FloatArray(Animacion3d.MAX_HUESOS * 12); private val tintes = FloatArray(Animacion3d.MAX_HUESOS * 4)
    /** Luz del actor que se está dibujando. */
    private val luz = FloatArray(3)
    private val rafaga = Rafaga3d(900)
    private val cielo = Cielo3d()
    private val cabina = Cabina3d(rafaga)

    private var pMundo: Programa3d? = null; private var pMundoHueco: Programa3d? = null
    private var pCorte: Programa3d? = null; private var pCorteHueco: Programa3d? = null
    private var pActor: Programa3d? = null; private var pActorHueco: Programa3d? = null
    private var pHalo: Programa3d? = null
    private var pSuelto: Programa3d? = null; private var pCielo: Programa3d? = null; private var pNubes: Programa3d? = null; private var pNubesDos: Programa3d? = null; private var pAstros: Programa3d? = null; private var pFranja: Programa3d? = null; private var pCopia: Programa3d? = null
    private var tAtlas = 0; private var tFachadas = 0; private var tObjetos = 0; private var tLetreros = 0; private var tPersonajes = 0; private var tGente = 0; private var tCielo = 0
    private var hayTexturas = false
    /** Mientras no llegue la textura de objetos sus pisos salen grises y sus recortes no se dibujan (serían cuadros llenos). */
    private var hayObjetos = false
    /** Sin su textura, las láminas saldrían grises: mejor no dibujarlas. */
    private var hayLetreros = false
    /** Cielos pintados: como mucho dos, y el segundo solo mientras releva al primero. */
    private val tCielos = IntArray(2)
    private val eleccion = Cielos3d.Eleccion()
    private val relevo = RelevoCielos(pedir = motor::pedirCielo) { i -> if (tCielos[i] != 0) { GLES20.glDeleteTextures(1, tCielos, i); tCielos[i] = 0 } }
    private var versionCielo = 0
    /** A qué medida se leen los cielos: si la calidad la cambia, los que ya están en la tarjeta se reemplazan. */
    private var reduccionCielo = 0
    private val modelos = HashMap<String, ModeloGpu>()
    private val finos = HashMap<String, String>()
    private var hayModelos = false

    private val zonas = HashMap<Long, ZonaGpu>()
    private var zonasCampus = arrayOfNulls<ZonaGpu>(0)
    private val visibles = ArrayList<ZonaGpu>(96)
    private var versionVista = -1
    /** El mundo y su versión se publican por separado: se comparan los dos para no quedarse con un arreglo de otro mundo. */
    private var mundoVisto: Mundo3d? = null
    private var cuadro = 0

    private var anchoP = 1; private var altoP = 1; private var ancho = 1; private var alto = 1
    /** Líneas con las que se creó la imagen: si la calidad cambia, se vuelve a crear. */
    private var lineas = 0
    private var versionTexturas = 0
    private var fbo = 0; private var texFbo = 0; private var prof = 0; private var prof24 = false
    private var antes = 0L; private var cuentaFps = 0; private var sumaFps = 0f
    private val copiaBuf = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)) }

    private var camX = 0f; private var camY = 0f; private var camZ = 0f
    private var tiempo = 0f
    private val porDistancia = Comparator<ZonaGpu> { a, b -> a.d2.compareTo(b.d2) }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        // Contexto nuevo: nada de lo anterior existe ya en la tarjeta.
        zonas.clear(); zonasCampus = arrayOfNulls(0); modelos.clear(); hayModelos = false; hayTexturas = false; versionVista = -1; mundoVisto = null
        fbo = 0; texFbo = 0; prof = 0
        motor.soltarTodas()
        pMundo = Sombreadores3d.mundo(recorte = false, corte = false); pMundoHueco = Sombreadores3d.mundo(recorte = true, corte = false)
        pCorte = Sombreadores3d.mundo(recorte = false, corte = true); pCorteHueco = Sombreadores3d.mundo(recorte = true, corte = true)
        pHalo = Sombreadores3d.halo()
        pActor = Sombreadores3d.actor(false); pActorHueco = Sombreadores3d.actor(true)
        pSuelto = Sombreadores3d.suelto(); pCielo = Sombreadores3d.cielo(); pNubes = Sombreadores3d.nubes(false); pNubesDos = Sombreadores3d.nubes(true); pAstros = Sombreadores3d.astros(); pFranja = Sombreadores3d.franja(); pCopia = Sombreadores3d.copia()
        tAtlas = Texturas3d.lisa(); tFachadas = tAtlas; tPersonajes = tAtlas; tGente = 0; tCielo = 0
        tObjetos = Texturas3d.lisa(); hayObjetos = false; motor.pedirObjetos()
        tLetreros = Texturas3d.lisa(); hayLetreros = false; motor.pedirLetreros()
        tCielos.fill(0); relevo.reiniciar()
        prof24 = GLES20.glGetString(GLES20.GL_EXTENSIONS).orEmpty().contains("GL_OES_depth24")
        for (i in 0..2) GLES20.glEnableVertexAttribArray(i)
        Log.i(ETIQUETA, "GPU ${GLES20.glGetString(GLES20.GL_RENDERER)}, profundidad ${if (prof24) 24 else 16} bits")
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        anchoP = max(1, w); altoP = max(1, h); lineas = motor.lineas
        // Ampliación por un número entero: todos los pixeles miden lo mismo.
        val k = max(1, (min(anchoP, altoP) / lineas.toFloat()).roundToInt())
        ancho = (anchoP + k - 1) / k; alto = (altoP + k - 1) / k
        crearImagen()
        Log.i(ETIQUETA, "Pantalla ${anchoP}x$altoP, imagen ${ancho}x$alto (x$k)")
    }

    private fun crearImagen() {
        val t = IntArray(1)
        if (fbo != 0) {
            t[0] = fbo; GLES20.glDeleteFramebuffers(1, t, 0); t[0] = texFbo; GLES20.glDeleteTextures(1, t, 0); t[0] = prof; GLES20.glDeleteRenderbuffers(1, t, 0)
        }
        GLES20.glGenTextures(1, t, 0); texFbo = t[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texFbo)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGB, ancho, alto, 0, GLES20.GL_RGB, GLES20.GL_UNSIGNED_SHORT_5_6_5, null)
        for (p in intArrayOf(GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_TEXTURE_MAG_FILTER)) GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, p, GLES20.GL_NEAREST)
        for (p in intArrayOf(GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_TEXTURE_WRAP_T)) GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, p, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glGenFramebuffers(1, t, 0); fbo = t[0]
        GLES20.glGenRenderbuffers(1, t, 0); prof = t[0]
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo)
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, texFbo, 0)
        GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, prof)
        for (formato in intArrayOf(if (prof24) DEPTH24 else GLES20.GL_DEPTH_COMPONENT16, GLES20.GL_DEPTH_COMPONENT16)) {
            GLES20.glRenderbufferStorage(GLES20.GL_RENDERBUFFER, formato, ancho, alto)
            GLES20.glFramebufferRenderbuffer(GLES20.GL_FRAMEBUFFER, GLES20.GL_DEPTH_ATTACHMENT, GLES20.GL_RENDERBUFFER, prof)
            if (GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) == GLES20.GL_FRAMEBUFFER_COMPLETE) break
            prof24 = false
        }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
    }

    override fun onDrawFrame(gl: GL10?) {
        val ahora = System.nanoTime()
        val dt = if (antes == 0L) 0.016f else ((ahora - antes) / 1e9f).coerceIn(0.001f, 0.1f)
        antes = ahora; cuadro++; tiempo += dt
        medir(dt)
        if (lineas != motor.lineas) onSurfaceChanged(gl, anchoP, altoP)
        val mundo = motor.mundo
        val e = estado()
        if (mundo == null || e.currentLocation == null) { GLES20.glClearColor(0.06f, 0.05f, 0.09f, 1f); GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT); return }
        subirRecursos()
        if (mundoVisto != null && mundoVisto?.proy !== mundo.proy) {
            // Otro origen: los metros de antes ya no significan lo mismo.
            motor.escena.reiniciar()
            zonas.values.forEach(::borrar); zonas.clear()
        }
        val esc = motor.escena; val cam = motor.camara; val amb = motor.ambiente; val clima = Cielos3d.clima(e)
        esc.actualizar(e, mundo, dt, System.currentTimeMillis(), motor.calidad)
        asiento(esc)
        cam.actualizar(dt, esc.seguido, ancho / alto.toFloat(), mundo.estorbos)
        amb.actualizar(if (motor.horaFija >= 0f) motor.horaFija else e.gameHour.toFloat(), dt, clima)
        cielos(clima, dt)
        camX = cam.x; camY = cam.y; camZ = cam.z
        val lejos = motor.calidad.lejos
        Mat4.perspectiva(proy, cam.fov, ancho / alto.toFloat(), planoCercano(cam.vista, e.isDriving), lejos * 1.15f)
        Mat4.vista(vista, cam.yaw, cam.pitch); Mat4.multiplicar(vp, proy, vista); frustum.desde(vp)
        der[0] = vista[0]; der[1] = vista[4]; der[2] = vista[8]; arr[0] = vista[1]; arr[1] = vista[5]; arr[2] = vista[9]
        zonas(mundo)

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo)
        GLES20.glViewport(0, 0, ancho, alto)
        GLES20.glDepthMask(true); GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST); GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glEnable(GLES20.GL_CULL_FACE); GLES20.glCullFace(GLES20.GL_BACK); GLES20.glDisable(GLES20.GL_BLEND); GLES20.glDisable(GLES20.GL_DITHER)
        actores(e, amb)
        estatico(cam, esc, amb)
        cielo(amb)
        efectos(e, mundo, esc, amb)
        if (cam.vista == Vista3d.PRIMERA && e.isDriving) cabina.dibujar(pSuelto, tAtlas, proy, motor)
        copiar()
    }

    /** En primera persona se puede quedar pegado a un muro: con el plano más lejos se vería a través por la orilla. */
    private fun planoCercano(v: Vista3d, enCoche: Boolean): Float = if (v == Vista3d.PRIMERA && !enCoche) 0.11f else if (prof24) 0.25f else 0.45f

    private fun medir(dt: Float) {
        cuentaFps++; sumaFps += dt
        if (sumaFps >= 1f) { motor.medido((cuentaFps / sumaFps).roundToInt()); cuentaFps = 0; sumaFps = 0f }
    }

    private fun asiento(esc: Escena3d) {
        val s = esc.seguido
        if (!s.conduciendo) return
        val p = modelos[esc.coche.modelo]?.parte ?: return
        s.alto = p.alto.takeIf { it > 0f } ?: 1.45f
        val a = p.asiento
        if (a.size >= 3) { s.asientoDerecha = -a[0]; s.ojos = a[1]; s.asientoAdelante = a[2] }
        else { s.asientoDerecha = -0.35f; s.ojos = s.alto * 0.8f; s.asientoAdelante = 0.15f }
    }

    // ── Carga ───────────────────────────────────────────────────────────────
    private fun subirRecursos() {
        if (hayTexturas && versionTexturas != motor.versionTexturas) {
            // Cambió la calidad: otra medida de imagen en las mismas texturas.
            versionTexturas = motor.versionTexturas
            motor.atlas?.let { Texturas3d.subir(it, en = tAtlas) }
            motor.texFachadas?.let { if (tFachadas != tAtlas) Texturas3d.subir(it, en = tFachadas) }
            motor.texGente?.let { if (tGente != 0) Texturas3d.subir(it, en = tGente) }
        }
        if (!hayTexturas) {
            versionTexturas = motor.versionTexturas
            motor.atlas?.let { tAtlas = Texturas3d.subir(it) }
            motor.texFachadas?.let { tFachadas = Texturas3d.subir(it) }
            motor.texPersonajes?.let { tPersonajes = Texturas3d.subir(it) } ?: run { tPersonajes = tAtlas }
            motor.texGente?.let { tGente = Texturas3d.subir(it) }
            motor.texCielo?.let { tCielo = Texturas3d.subir(it, repetirX = true, nitida = true) }
            // Con el mundo armado ya se intentó leer todo: lo que falte se queda gris, no se vuelve a subir en cada cuadro.
            versionCielo = motor.versionCielo; hayTexturas = true
        }
        if (versionCielo != motor.versionCielo) { versionCielo = motor.versionCielo; motor.texCielo?.let { tCielo = Texturas3d.subir(it, repetirX = true, nitida = true, en = tCielo) } }
        if (motor.reponer && motor.recursos != null) { motor.reponerTexturas(); relevo.perdido() }
        motor.tomarLetreros()?.let { Texturas3d.subir(it, en = tLetreros); it.mapa.recycle(); hayLetreros = true }
        // Siempre sobre la misma textura: los modelos ya registrados con ella no se enteran.
        motor.tomarObjetos()?.let { Texturas3d.subir(it, en = tObjetos); it.mapa.recycle(); hayObjetos = true }
        if (!hayModelos) {
            val r = motor.recursos ?: return
            r.kit?.let { registrar(it, tAtlas) }
            r.objetos?.let { registrar(it, tObjetos) }
            r.letreros?.let { registrar(it, tLetreros) }
            r.personajes?.let { registrar(it, tPersonajes) }
            // Sin su textura saldrían grises: entonces [Escena3d] sigue con los modelos de siempre.
            if (tGente != 0) r.gente?.let { registrar(it, tGente); motor.escena.disponibles = HashSet(modelos.keys) }
            hayModelos = true
        }
    }

    /** Qué cielo toca y, si ya se leyó alguno, a la tarjeta. */
    private fun cielos(clima: Weather, dt: Float) {
        if (reduccionCielo != motor.reduccionCielo) { reduccionCielo = motor.reduccionCielo; relevo.releer() }
        motor.tomarCielo()?.let { l ->
            if (l.imagen == null && relevo.abajo.isEmpty()) motor.cieloDeRespaldo()
            l.imagen?.let { im ->
                val i = relevo.llego(l.nombre)
                if (i >= 0) tCielos[i] = Texturas3d.subir(im, repetirX = true, suave = true, en = tCielos[i])
                im.mapa.recycle()
            }
        }
        Cielos3d.elegir(motor.ambiente.hora, motor.diaDeJuego(), clima, eleccion)
        relevo.actualizar(eleccion, dt)
    }

    private fun registrar(p: PaqueteP3d, textura: Int) {
        val datos = ByteBuffer.wrap(p.bytes, p.base, p.bytes.size - p.base)
        val b = IntArray(2)
        GLES20.glGenBuffers(2, b, 0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, b[0]); GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, datos.remaining(), datos, GLES20.GL_STATIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, b[1]); GLES20.glBufferData(GLES20.GL_ELEMENT_ARRAY_BUFFER, datos.remaining(), datos, GLES20.GL_STATIC_DRAW)
        for (m in p.cabecera.modelos) if (m.nv > 0) modelos[m.n] = ModeloGpu(m, b[0], b[1], textura, m.huesos)
    }

    private fun subirMalla(ix: Int, iz: Int, m: MallaLista, version: Int): ZonaGpu {
        val b = IntArray(2)
        GLES20.glGenBuffers(2, b, 0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, b[0])
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, m.nVertices * BYTES_VERTICE, ByteBuffer.wrap(m.vertices, m.vDesde, m.nVertices * BYTES_VERTICE), GLES20.GL_STATIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, b[1])
        GLES20.glBufferData(GLES20.GL_ELEMENT_ARRAY_BUFFER, m.nIndices * 2, ByteBuffer.wrap(m.indices, m.iDesde, m.nIndices * 2), GLES20.GL_STATIC_DRAW)
        // Ya vive en la tarjeta: se guarda solo la ficha, sin los bytes.
        val ficha = MallaLista(m.ox, m.oz, m.escala, SIN_BYTES, 0, m.nVertices, SIN_BYTES, 0, m.nIndices, m.capas, m.min, m.max)
        return ZonaGpu(ix, iz, ficha, b[0], b[1], version)
    }

    private fun borrar(z: ZonaGpu) { GLES20.glDeleteBuffers(2, intArrayOf(z.vb, z.ib), 0) }

    private fun zonas(mundo: Mundo3d) {
        val v = motor.version
        if (v != versionVista || mundo !== mundoVisto) {
            val antes = mundoVisto
            versionVista = v; mundoVisto = mundo
            // El campus no depende de las calles: si sigue en el mismo lugar se queda como está, sin parpadear.
            if (antes == null || !mismosCampus(antes, mundo)) {
                zonasCampus.forEach { it?.let(::borrar) }
                zonasCampus = arrayOfNulls(mundo.campus.sumOf { it.paquete.cabecera.zonas.size })
            }
        }
        var subidas = 0
        while (subidas < 2) {
            val l = motor.listas.poll() ?: break
            if (l.version != v || l.revision < motor.revision(l.ix, l.iz)) continue
            val k = RejillaCalles.clave(l.ix, l.iz)
            zonas.remove(k)?.let(::borrar)
            zonas[k] = subirMalla(l.ix, l.iz, l.malla, v)
            subidas++
        }
        // Primero lo que rodea a la cámara y luego lo lejano.
        subirCampus(mundo, subidas, 50f); subirCampus(mundo, subidas, motor.calidad.lejos + 40f)
        if (cuadro % 8 == 1) pedirZonas(mundo)
        visibles.clear()
        for (z in zonas.values) mirar(z)
        for (z in zonasCampus) z?.let(::mirar)
        visibles.sortWith(porDistancia)
    }

    private fun mismosCampus(a: Mundo3d, b: Mundo3d): Boolean = a.campus.size == b.campus.size &&
        a.campus.indices.all { a.campus[it].paquete === b.campus[it].paquete && a.campus[it].dx == b.campus[it].dx && a.campus[it].dz == b.campus[it].dz }

    private fun subirCampus(mundo: Mundo3d, ya: Int, lejos: Float) {
        var i = 0; var n = ya
        for (c in mundo.campus) for (p in c.paquete.cabecera.zonas) {
            val k = i++
            if (zonasCampus[k] != null || p.ni == 0) continue
            val dx = max(0f, max(p.min[0] + c.dx - camX, camX - p.max[0] - c.dx)); val dz = max(0f, max(p.min[2] + c.dz - camZ, camZ - p.max[2] - c.dz))
            if (dx * dx + dz * dz > lejos * lejos) continue
            zonasCampus[k] = subirMalla(-1, k, c.paquete.malla(p, c.dx, c.dz), motor.version)
            if (++n >= 3) return
        }
    }

    private fun mirar(z: ZonaGpu) {
        val m = z.m
        if (m.nIndices == 0) return
        val dx = max(0f, max(m.min[0] - camX, camX - m.max[0])); val dz = max(0f, max(m.min[2] - camZ, camZ - m.max[2]))
        z.d2 = dx * dx + dz * dz
        if (z.d2 > motor.calidad.lejos * motor.calidad.lejos) return
        if (frustum.caja(m.min[0] - camX, m.min[1] - camY, m.min[2] - camZ, m.max[0] - camX, m.max[1] - camY + 0.5f, m.max[2] - camZ)) visibles.add(z)
    }

    /** ¿Entra en [r] metros algún edificio que sale de la zona (ix, iz)? */
    private fun asoma(mundo: Mundo3d, ix: Int, iz: Int, r: Float): Boolean {
        val l = mundo.plan.grandes
        for (k in l.indices) { val g = l[k]; if (g.ix == ix && g.iz == iz && toca(g.caja, r)) return true }
        return false
    }

    private fun toca(c: FloatArray, r: Float): Boolean {
        val dx = max(0f, max(c[0] - camX, camX - c[2])); val dz = max(0f, max(c[1] - camZ, camZ - c[3]))
        return dx * dx + dz * dz <= r * r
    }

    private fun pedirZonas(mundo: Mundo3d) {
        val r = motor.calidad.lejos + 12f; val t = CiudadPlan.ZONA
        val cx = CiudadPlan.indice(camX); val cz = CiudadPlan.indice(camZ)
        val n = (r / t).toInt() + 1
        var pendientes = 0
        // Primero las que faltan; las del plano anterior siguen a la vista mientras llega su reemplazo.
        for (falta in 0..1) for (anillo in 0..n) for (i in -anillo..anillo) for (j in -anillo..anillo) {
            if (max(abs(i), abs(j)) != anillo || pendientes >= 5) continue
            val ix = cx + i; val iz = cz + j
            val dx = max(0f, max(ix * t - camX, camX - (ix + 1) * t)); val dz = max(0f, max(iz * t - camZ, camZ - (iz + 1) * t))
            if (dx * dx + dz * dz > r * r) continue
            val z = zonas[RejillaCalles.clave(ix, iz)]
            if (z != null && z.version == motor.version || (z == null) != (falta == 0)) continue
            motor.pedir(ix, iz); pendientes++
        }
        val l = mundo.plan.grandes
        for (k in l.indices) {
            val g = l[k]
            if (pendientes >= 5) break
            if (toca(g.caja, r) && zonas[RejillaCalles.clave(g.ix, g.iz)]?.version != motor.version) { motor.pedir(g.ix, g.iz); pendientes++ }
        }
        if (cuadro % 64 == 1) {
            val f = r + t * 1.5f
            val it = zonas.values.iterator()
            while (it.hasNext()) {
                val z = it.next()
                val dx = max(0f, max(z.ix * t - camX, camX - (z.ix + 1) * t)); val dz = max(0f, max(z.iz * t - camZ, camZ - (z.iz + 1) * t))
                if (dx * dx + dz * dz > f * f && !asoma(mundo, z.ix, z.iz, f)) { borrar(z); motor.soltar(z.ix, z.iz); it.remove() }
            }
        }
    }

    // ── Dibujo ──────────────────────────────────────────────────────────────
    private fun comunes(p: Programa3d, amb: Ambiente3d) {
        p.usar()
        GLES20.glUniformMatrix4fv(p.u("u_vp"), 1, false, vp, 0)
        val lejos = motor.calidad.lejos
        GLES20.glUniform2f(p.u("u_niebla"), lejos * 0.30f, 1f / (lejos * 0.66f))
        GLES20.glUniform2f(p.u("u_rejilla"), ancho * 0.5f, alto * 0.5f)
        GLES20.glUniform3f(p.u("u_fog"), amb.horizonte[0], amb.horizonte[1], amb.horizonte[2])
        GLES20.glUniform1i(p.u("u_tex"), 0)
    }

    private fun estatico(cam: Camara3d, esc: Escena3d, amb: Ambiente3d) {
        val corte = cam.vista == Vista3d.CHINATOWN
        val liso = (if (corte) pCorte else pMundo) ?: return
        val hueco = (if (corte) pCorteHueco else pMundoHueco) ?: return
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tAtlas)
        mundoListo(liso, corte, esc, amb)
        val cerca = motor.calidad.lejosDetalle
        capa(liso, Capa.SOLIDO, Float.MAX_VALUE); capa(liso, Capa.DETALLE, cerca); capa(liso, Capa.LEJOS, Float.MAX_VALUE, cerca); capa(liso, Capa.SUELO, Float.MAX_VALUE)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tFachadas)
        capa(liso, Capa.FACHADA, Float.MAX_VALUE)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tObjetos)
        capa(liso, Capa.OBJETO, Float.MAX_VALUE)
        if (hayLetreros) {
            // Las placas van pegadas al muro: sin este empujón, con 16 bits de profundidad parpadean de lejos.
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tLetreros)
            GLES20.glEnable(GLES20.GL_POLYGON_OFFSET_FILL); GLES20.glPolygonOffset(-1f, -2f)
            capa(liso, Capa.LETRERO, cerca)
            GLES20.glDisable(GLES20.GL_POLYGON_OFFSET_FILL)
        }
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tAtlas)
        mundoListo(hueco, corte, esc, amb)
        GLES20.glEnable(GLES20.GL_POLYGON_OFFSET_FILL); GLES20.glPolygonOffset(-1.5f, -3f)
        capa(hueco, Capa.MARCAS, motor.calidad.lejos * 0.7f)
        GLES20.glDisable(GLES20.GL_POLYGON_OFFSET_FILL)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        capa(hueco, Capa.RECORTE, Float.MAX_VALUE)
        if (hayObjetos) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tObjetos)
            capa(hueco, Capa.HOJAS, Float.MAX_VALUE, conSiguiente = cerca)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tAtlas)
        }
        GLES20.glEnable(GLES20.GL_CULL_FACE)
    }

    private fun mundoListo(p: Programa3d, corte: Boolean, esc: Escena3d, amb: Ambiente3d) {
        comunes(p, amb)
        GLES20.glUniform3f(p.u("u_luz"), amb.luz[0], amb.luz[1], amb.luz[2])
        GLES20.glUniform3f(p.u("u_farol"), 0.95f * amb.noche, 0.70f * amb.noche, 0.36f * amb.noche)
        GLES20.glUniform2f(p.u("u_tiempo"), tiempo * 1.6f, amb.noche)
        if (!corte) return
        val s = esc.seguido
        GLES20.glUniform4f(p.u("u_corte"), s.x - camX, s.z - camZ, s.y - camY, 0f)
        GLES20.glUniform2f(p.u("u_hacia"), -sin(motor.camara.yaw), cos(motor.camara.yaw))
    }

    /** Una llamada por zona visible. Las que están a menos de [conSiguiente] metros llevan en la misma la capa que sigue de [c]. */
    private fun capa(p: Programa3d, c: Int, hasta: Float, desde: Float = 0f, conSiguiente: Float = 0f) {
        val org = p.u("u_org"); val tope = if (hasta == Float.MAX_VALUE) hasta else hasta * hasta
        for (i in visibles.indices) {
            val z = visibles[i]; val m = z.m
            val n = m.capas[c * 2 + 1] + if (conSiguiente > 0f && z.d2 <= conSiguiente * conSiguiente) m.capas[c * 2 + 3] else 0
            if (n == 0 || z.d2 > tope || (desde > 0f && z.d2 <= desde * desde)) continue
            GLES20.glUniform4f(org, m.ox - camX, -camY, m.oz - camZ, m.escala)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, z.vb); GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, z.ib)
            atributos(0)
            GLES20.glDrawElements(GLES20.GL_TRIANGLES, n, GLES20.GL_UNSIGNED_SHORT, m.capas[c * 2] * 2)
        }
    }

    private fun atributos(desde: Int) {
        GLES20.glVertexAttribPointer(0, 4, GLES20.GL_SHORT, false, BYTES_VERTICE, desde)
        GLES20.glVertexAttribPointer(1, 2, GLES20.GL_UNSIGNED_SHORT, true, BYTES_VERTICE, desde + 8)
        GLES20.glVertexAttribPointer(2, 4, GLES20.GL_UNSIGNED_BYTE, true, BYTES_VERTICE, desde + 12)
    }

    private fun actores(e: WorldMapState, amb: Ambiente3d) {
        val p = pActor ?: return
        if (!hayModelos) return
        comunes(p, amb)
        val esc = motor.escena
        for (i in esc.actores.indices) actor(p, esc.actores[i], amb)
        if (e.isDriving) actor(p, esc.coche, amb)
        else if (!motor.camara.encima) actor(p, esc.jugador, amb, sinCabeza = motor.camara.vista == Vista3d.PRIMERA)
        for (i in esc.restos.indices) if (esc.restos[i].visible) resto(p, esc.restos[i], amb)
        val dLejos = motor.calidad.lejosDetalle * 2f
        for (m in marcadores) {
            val mu = motor.mundo ?: break
            val x = mu.proy.x(m.lon) - camX; val z = mu.proy.z(m.lat) - camZ
            if (x * x + z * z > dLejos * dLejos) continue
            // Con el jugador encima, la flecha taparía la pantalla (y ya salió el aviso de X).
            val jx = x + camX - esc.jugador.x; val jz = z + camZ - esc.jugador.z
            if (m.modelo == "flecha_objetivo" && jx * jx + jz * jz < FLECHA_ENCIMA * FLECHA_ENCIMA) continue
            val g = modelos[m.modelo] ?: continue
            val y = mu.suelo(x + camX, z + camZ) + 0.35f + sin(tiempo * 2.4f) * 0.12f - camY
            if (frustum.esfera(x, y + 0.5f, z, g.radio)) objeto(p, g, x, y, z, tiempo * 1.7f, amb)
        }
    }

    /** Un modelo del kit suelto, sin animación (coleccionables, botín). */
    private fun objeto(p: Programa3d, g: ModeloGpu, x: Float, y: Float, z: Float, rumbo: Float, amb: Ambiente3d) {
        for (i in 0 until MATERIALES) { Afin.identidad(huesos, i * 12); Afin.alMundo(huesos, i * 12, rumbo, 1.25f, x, y, z) }
        blancos(MATERIALES, 0.55f)
        for (i in 0..2) luz[i] = max(0.8f, amb.luz[i])
        GLES20.glUniform3f(p.u("u_luz"), luz[0], luz[1], luz[2])
        emitir(p, g, MATERIALES)
    }

    /** Algo que tumbó un coche, dando vueltas sobre su centro. */
    private fun resto(p: Programa3d, r: Resto3d, amb: Ambiente3d) {
        val g = modelos[r.modelo] ?: return
        val x = r.x - camX; val y = r.yDibujo - camY; val z = r.z - camZ
        if (!frustum.esfera(x, y + r.alto / 2f, z, g.radio + r.alto / 2f)) return
        for (i in 0 until MATERIALES) {
            Afin.hueso(huesos, i * 12, -1, 0f, r.alto / 2f / r.k, 0f, r.giro, 0f, 0f)
            Afin.alMundo(huesos, i * 12, r.rumbo, r.k, x, y, z)
        }
        blancos(MATERIALES, 0f); tinte(2, 1f, 1f, 1f, 1f)
        GLES20.glUniform3f(p.u("u_luz"), amb.luz[0] + 0.12f * amb.noche, amb.luz[1] + 0.10f * amb.noche, amb.luz[2] + 0.06f * amb.noche)
        emitir(p, g, MATERIALES)
    }

    private fun blancos(n: Int, brillo: Float) { for (i in 0 until n) tinte(i, 1f, 1f, 1f, brillo) }

    private fun tinte(i: Int, r: Float, g: Float, b: Float, brillo: Float) {
        val o = i * 4
        if (o + 3 < tintes.size) { tintes[o] = r; tintes[o + 1] = g; tintes[o + 2] = b; tintes[o + 3] = brillo }
    }

    /** Los coches tienen dos mallas: la fina (`_fino`) de cerca y la sencilla de lejos. El margen evita que brinquen de una a otra. */
    private fun modeloDe(a: Actor3d): ModeloGpu? {
        val r = a.recurso as? ModeloGpu
        var clave = a.modelo
        if (a.clase == ClaseActor.COCHE) {
            val dx = a.x - camX; val dz = a.z - camZ
            val tope = motor.calidad.lejosDetalle * CERCA_FINO * if (r?.fino == true) 1.15f else 1f
            val fino = dx * dx + dz * dz < tope * tope
            if (r != null && a.recursoDe == clave && r.fino == fino && modelos[r.parte.n] === r) return r
            if (fino) clave = finos.getOrPut(clave) { clave + FINO }
        } else if (r != null && a.recursoDe == clave && modelos[clave] === r) return r
        val n = modelos[clave] ?: modelos[a.modelo] ?: modelos[if (a.clase == ClaseActor.COCHE) "tsuru" else if (a.clase == ClaseActor.GATO) "gato" else "estudiante"]
        a.recurso = n; a.recursoDe = a.modelo
        return n
    }

    private fun actor(p: Programa3d, a: Actor3d, amb: Ambiente3d, sinCabeza: Boolean = false) {
        val g = modeloDe(a) ?: return
        val x = a.x - camX; val y = a.y - camY; val z = a.z - camZ
        if (!frustum.esfera(x, y + 0.9f, z, g.radio)) return
        val sk = g.esqueleto
        when (a.clase) {
            ClaseActor.PERSONA -> { Animacion3d.persona(huesos, sk, a.pose, a.fase, motor.escena.tiempo + (a.id.hashCode() and 255) * 0.1f, a.avance); blancos(sk.n, 0f) }
            ClaseActor.GATO -> { Animacion3d.gato(huesos, sk, a.fase, motor.escena.tiempo, a.velocidad > 0.2f); blancos(sk.n, 0f) }
            ClaseActor.COCHE -> { Animacion3d.coche(huesos, sk, a.rueda, a.cabeceo, a.balanceo); pintarCoche(a, g, amb) }
        }
        for (i in 0 until sk.n) Afin.alMundo(huesos, i * 12, a.rumbo, 1f, x, y, z)
        // En primera persona la cabeza propia taparía la vista: se encoge a un punto.
        if (sinCabeza && sk.n > 1) for (k in 12..23) if (k % 4 != 3) huesos[k] = 0f
        val f = a.farol * amb.noche
        luz[0] = amb.luz[0] + 0.85f * f; luz[1] = amb.luz[1] + 0.64f * f; luz[2] = amb.luz[2] + 0.34f * f
        GLES20.glUniform3f(p.u("u_luz"), luz[0], luz[1], luz[2])
        emitir(p, g, sk.n)
    }

    private fun pintarCoche(a: Actor3d, g: ModeloGpu, amb: Ambiente3d) {
        blancos(g.esqueleto.n, 0f)
        if (g.parte.pintable) tinte(1, ((a.color shr 16) and 255) / 255f, ((a.color shr 8) and 255) / 255f, (a.color and 255) / 255f, 0f)
        tinte(4, 1.15f, 1.1f, 0.95f, amb.noche)
        val f = if (a.frenando) 1f else amb.noche * 0.55f
        tinte(5, 0.75f + 0.6f * f, 0.55f + 0.1f * f, 0.55f + 0.1f * f, f)
        val fase = ((tiempo * 5f).toInt() + a.id.hashCode()) and 1
        val on = a.torreta
        tinte(6, if (on && fase == 0) 1.9f else 0.6f, 0.45f, 0.45f, if (on && fase == 0) 1f else 0f)
        tinte(7, 0.45f, 0.5f, if (on && fase == 1) 1.9f else 0.6f, if (on && fase == 1) 1f else 0f)
    }

    private fun emitir(p: Programa3d, g: ModeloGpu, n: Int) {
        GLES20.glUniform4fv(p.u("u_h[0]"), n * 3, huesos, 0)
        GLES20.glUniform4fv(p.u("u_t[0]"), n, tintes, 0)
        GLES20.glUniform1f(p.u("u_esc"), g.parte.escala)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, g.textura)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, g.vb); GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, g.ib)
        atributos(g.parte.v)
        val c = g.parte.capas
        for (k in intArrayOf(Capa.SOLIDO, Capa.SUELO)) if (k < c.size && c[k][1] > 0) GLES20.glDrawElements(GLES20.GL_TRIANGLES, c[k][1], GLES20.GL_UNSIGNED_SHORT, g.parte.i + c[k][0] * 2)
        if (Capa.RECORTE >= c.size || c[Capa.RECORTE][1] == 0) return
        // Rejas, letreros y plantas del modelo: mismo estado, con el programa que respeta los huecos.
        val h = pActorHueco ?: return
        comunes(h, motor.ambiente)
        GLES20.glUniform3f(h.u("u_luz"), luz[0], luz[1], luz[2]); GLES20.glUniform1f(h.u("u_esc"), g.parte.escala)
        GLES20.glUniform4fv(h.u("u_h[0]"), n * 3, huesos, 0); GLES20.glUniform4fv(h.u("u_t[0]"), n, tintes, 0)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, c[Capa.RECORTE][1], GLES20.GL_UNSIGNED_SHORT, g.parte.i + c[Capa.RECORTE][0] * 2)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        p.usar()
    }

    private fun cielo(amb: Ambiente3d) {
        val pintado = relevo.abajo.isNotEmpty(); val dos = pintado && relevo.mezcla > 0f
        val p = (if (dos) pNubesDos else if (pintado) pNubes else pCielo) ?: return
        GLES20.glDepthMask(false); GLES20.glDisable(GLES20.GL_CULL_FACE)
        p.usar(); GLES20.glUniformMatrix4fv(p.u("u_vp"), 1, false, vp, 0)
        if (pintado) {
            if (dos) {
                GLES20.glActiveTexture(GLES20.GL_TEXTURE1); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tCielos[1 - relevo.lugarAbajo])
                GLES20.glUniform1i(p.u("u_tex2"), 1); GLES20.glUniform1f(p.u("u_mezcla"), relevo.mezcla)
                GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            }
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tCielos[relevo.lugarAbajo]); GLES20.glUniform1i(p.u("u_tex"), 0)
            // Los de lluvia y niebla no tienen versión de noche: se oscurecen.
            GLES20.glUniform1f(p.u("u_tinte"), 1f - 0.75f * amb.noche * min(1f, amb.cubierto * 2f))
        }
        cielo.degradado(amb, if (pintado) relevo.fuerza else 0f)
        val s = pAstros ?: return; val f = pFranja ?: return
        s.usar(); GLES20.glUniformMatrix4fv(s.u("u_vp"), 1, false, vp, 0); GLES20.glUniform1i(s.u("u_tex"), 0)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tAtlas)
        rafaga.limpiar(); cielo.astros(rafaga, amb, der, arr, if (pintado) relevo.fuerza else 0f); rafaga.dibujar()
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        if (tCielo != 0) {
            f.usar(); GLES20.glUniformMatrix4fv(f.u("u_vp"), 1, false, vp, 0); GLES20.glUniform1i(f.u("u_tex"), 0); GLES20.glUniform1f(f.u("u_noche"), amb.noche)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tCielo); cielo.franja(amb)
        }
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun efectos(e: WorldMapState, mundo: Mundo3d, esc: Escena3d, amb: Ambiente3d) {
        val p = pSuelto ?: return
        p.usar(); GLES20.glUniformMatrix4fv(p.u("u_vp"), 1, false, vp, 0); GLES20.glUniform1i(p.u("u_tex"), 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tAtlas)
        GLES20.glEnable(GLES20.GL_BLEND); GLES20.glEnable(GLES20.GL_POLYGON_OFFSET_FILL); GLES20.glPolygonOffset(-2f, -6f)
        rafaga.limpiar(); sombras(e, esc)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA); rafaga.dibujar()
        rafaga.limpiar()
        rutaEnPiso(mundo); columnas(mundo)
        if (amb.noche > 0.05f) luces(e, mundo, esc, amb)
        disparos(e, mundo)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE); rafaga.dibujar()
        GLES20.glDisable(GLES20.GL_POLYGON_OFFSET_FILL)
        if (amb.noche > 0.05f) halosFijos(amb)
        GLES20.glDisable(GLES20.GL_BLEND); GLES20.glDepthMask(true); GLES20.glEnable(GLES20.GL_CULL_FACE)
    }

    private fun sombras(e: WorldMapState, esc: Escena3d) {
        rafaga.celda(Celda.sombra); rafaga.color(1f, 1f, 1f, 0.62f)
        val hasta = motor.calidad.lejosDetalle * 1.2f
        for (i in esc.actores.indices) sombra(esc.actores[i], hasta)
        sombra(if (e.isDriving) esc.coche else esc.jugador, hasta)
    }

    private fun sombra(a: Actor3d, hasta: Float) {
        val x = a.x - camX; val z = a.z - camZ
        if (x * x + z * z > hasta * hasta) return
        val y = (motor.mundo?.suelo(a.x, a.z) ?: a.y) + 0.025f - camY
        if (a.clase == ClaseActor.COCHE) {
            val g = modeloDe(a)?.parte ?: return
            rafaga.piso(x, y, z, g.max[2] * 1.18f, g.max[0] * 1.3f, a.rumbo)
        } else {
            val r = if (a.clase == ClaseActor.GATO) 0.28f else if (a.pose == Pose3d.CAIDO) 0.9f else 0.46f
            rafaga.piso(x, y, z, r, r, a.rumbo)
        }
    }

    private fun luces(e: WorldMapState, mundo: Mundo3d, esc: Escena3d, amb: Ambiente3d) {
        rafaga.celda(Celda.halo)
        val hasta = motor.calidad.lejosDetalle * 1.6f
        for (i in esc.actores.indices) if (esc.actores[i].clase == ClaseActor.COCHE) lucesCoche(esc.actores[i], hasta, amb.noche)
        if (e.isDriving) lucesCoche(esc.coche, hasta, amb.noche)
        mundo.plan.farolesCerca(camX, camZ, hasta) { fx, fz ->
            val x = fx - camX; val z = fz - camZ
            val k = 1f - sqrt(x * x + z * z) / hasta
            rafaga.color(1f, 0.74f, 0.38f, 0.34f * k * amb.noche)
            rafaga.piso(x, CiudadPlan.ALTO_ACERA + 0.04f - camY, z, 4.6f, 4.6f, 0f)
        }
    }

    private fun lucesCoche(a: Actor3d, hasta: Float, noche: Float) {
        val x = a.x - camX; val z = a.z - camZ
        val d2 = x * x + z * z
        if (d2 > hasta * hasta || abs(a.velocidad) < 0.05f && a !== motor.escena.coche) return
        val g = modeloDe(a)?.parte ?: return
        val k = 1f - sqrt(d2) / hasta
        val fx = sin(a.rumbo); val fz = -cos(a.rumbo); val rx = -fz; val rz = fx
        val largo = g.max[2]; val ancho = g.max[0] * 0.72f
        rafaga.color(1f, 0.92f, 0.70f, 0.42f * k * noche)
        rafaga.piso(x + fx * (largo + 4.6f), a.y + 0.05f - camY, z + fz * (largo + 4.6f), 5.2f, 2.5f, a.rumbo)
        for (s in LADOS) {
            rafaga.color(1f, 0.95f, 0.78f, 0.8f * k * noche)
            rafaga.cartel(x + fx * largo + rx * ancho * s, a.y + 0.65f - camY, z + fz * largo + rz * ancho * s, 0.34f, der, arr)
            rafaga.color(1f, 0.12f, 0.08f, (if (a.frenando) 0.9f else 0.45f) * k * noche)
            rafaga.cartel(x - fx * largo + rx * ancho * s, a.y + 0.75f - camY, z - fz * largo + rz * ancho * s, 0.3f, der, arr)
        }
        if (a.torreta) {
            val rojo = ((tiempo * 5f).toInt() + a.id.hashCode()) and 1 == 0
            rafaga.color(if (rojo) 1f else 0.15f, 0.12f, if (rojo) 0.1f else 1f, 0.75f * k)
            rafaga.cartel(x, a.y + 1.7f - camY, z, 1.5f, der, arr)
        }
    }

    private fun disparos(e: WorldMapState, mundo: Mundo3d) {
        if (e.policeShots.isEmpty()) return
        val ahora = System.currentTimeMillis()
        rafaga.celda(Celda.liso)
        for (s in e.policeShots) {
            val t = (ahora - s.at) / 180f
            if (t > 1f || t < 0f) continue
            rafaga.color(1f, 0.85f, 0.4f, 0.9f * (1f - t))
            rafaga.linea(
                mundo.proy.x(s.from.longitude) - camX, 1.35f - camY, mundo.proy.z(s.from.latitude) - camZ,
                mundo.proy.x(s.to.longitude) - camX, 1.2f - camY, mundo.proy.z(s.to.latitude) - camZ, 0.035f,
            )
        }
    }

    /** Flechas de luz sobre el piso cada pocos metros de la ruta. */
    private fun rutaEnPiso(mundo: Mundo3d) {
        val r = ruta
        if (r.size < 4) return
        rafaga.celda(Celda.halo)
        val hasta = 90f; var puestos = 0; var falta = 0f
        for (i in 0 until r.size / 2 - 1) {
            val ax = mundo.proy.x(r[i * 2 + 1]) - camX; val az = mundo.proy.z(r[i * 2]) - camZ
            val bx = mundo.proy.x(r[i * 2 + 3]) - camX; val bz = mundo.proy.z(r[i * 2 + 2]) - camZ
            val l = sqrt((bx - ax) * (bx - ax) + (bz - az) * (bz - az))
            if (l < 0.01f) continue
            var s = falta
            while (s < l) {
                val x = ax + (bx - ax) * s / l; val z = az + (bz - az) * s / l
                val d = sqrt(x * x + z * z)
                if (d < hasta && puestos < 60) {
                    rafaga.color(1f, 0.78f, 0.15f, 0.85f * (1f - d / hasta) * (0.65f + 0.35f * sin(tiempo * 5f - s)))
                    rafaga.piso(x, 0.2f - camY, z, 0.9f, 0.34f, CiudadPlan.rumboDe(bx - ax, bz - az)); puestos++
                }
                s += 3.2f
            }
            falta = s - l
        }
    }

    private fun columnas(mundo: Mundo3d) {
        rafaga.celda(Celda.halo)
        for (m in marcadores) {
            val x = mundo.proy.x(m.lon) - camX; val z = mundo.proy.z(m.lat) - camZ
            val d = sqrt(x * x + z * z)
            if (d > motor.calidad.lejos * 0.9f) continue
            val y = mundo.suelo(x + camX, z + camZ) + 0.06f - camY
            val pulso = 0.75f + 0.25f * sin(tiempo * 3f)
            rafaga.color(m.r, m.g, m.b, (if (m.columna) 0.95f else 0.6f) * pulso)
            val radio = if (m.columna) 1.7f else 0.75f
            rafaga.piso(x, y, z, radio, radio, 0f)
            if (m.columna) { rafaga.color(m.r, m.g, m.b, 0.55f * pulso); rafaga.cartel(x, y + 6f, z, 0.9f + d * 0.008f, der, arr, estira = 7f) }
        }
    }

    /** Destellos fijos del campus y de los postes (capa LUZ de las mallas). */
    private fun halosFijos(amb: Ambiente3d) {
        val m = pHalo ?: return
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE)
        comunes(m, amb)
        GLES20.glUniform3f(m.u("u_luz"), 0.95f * amb.noche, 0.72f * amb.noche, 0.40f * amb.noche)
        GLES20.glUniform3f(m.u("u_farol"), 0f, 0f, 0f); GLES20.glUniform2f(m.u("u_tiempo"), 0f, 0f)
        capa(m, Capa.LUZ, motor.calidad.lejosDetalle * 2f)
    }

    private fun copiar() {
        val p = pCopia ?: return
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glViewport(0, 0, anchoP, altoP)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST); GLES20.glDisable(GLES20.GL_CULL_FACE); GLES20.glDisable(GLES20.GL_BLEND)
        p.usar(); GLES20.glUniform1i(p.u("u_tex"), 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texFbo)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        copiaBuf.position(0)
        GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 0, copiaBuf)
        GLES20.glDisableVertexAttribArray(1); GLES20.glDisableVertexAttribArray(2)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glEnableVertexAttribArray(1); GLES20.glEnableVertexAttribArray(2)
    }

    private companion object {
        const val ETIQUETA = "Mundo3dGL"
        const val DEPTH24 = 0x81A6
        /** En las piezas sin esqueleto la cuarta coordenada no es un hueso: 0 normal, 1 ventana, 2 con luz propia, 3 se mece. */
        const val MATERIALES = 4
        val SIN_BYTES = ByteArray(0)
        val LADOS = floatArrayOf(-1f, 1f)
    }
}
