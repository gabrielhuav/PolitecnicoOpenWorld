package ovh.gabrielhuav.pow.features.map_exterior.world3d

import android.opengl.GLES20
import android.util.Log

/**
 * Programas de OpenGL ES 2.0 del mundo 3D. Imitan a la PS1 con trucos baratos: vértices que saltan a la rejilla de
 * pixeles, colores de 5 bits con tramado y luz por vértice. Sin luces dinámicas ni sombras calculadas.
 */
internal object Sombreadores3d {
    /** Las coordenadas del atlas necesitan precisión alta: con media, una textura de 2048 brinca de dos en dos texeles. */
    private const val CABEZA = """
#ifdef GL_FRAGMENT_PRECISION_HIGH
#define UVP highp
#else
#define UVP mediump
#endif
"""

    /** Lleva el vértice a la rejilla de la imagen interna (el temblor de la PS1). */
    private const val REJILLA = """
  if (c.w > 0.1) c.xy = floor(c.xy / c.w * u_rejilla + 0.5) / u_rejilla * c.w;
"""

    private const val VERTICE_MUNDO = """
attribute vec4 a_pos; attribute vec2 a_uv; attribute vec4 a_col;
uniform mat4 u_vp; uniform vec4 u_org; uniform vec3 u_luz; uniform vec3 u_farol; uniform vec2 u_niebla;
uniform vec2 u_rejilla; uniform vec2 u_tiempo; uniform vec4 u_corte; uniform vec2 u_hacia;
varying UVP vec2 v_uv; varying mediump vec4 v_col; varying mediump float v_b;
#ifdef CORTE
varying mediump vec3 v_c;
#endif
void main() {
  vec3 p = a_pos.xyz * u_org.w + u_org.xyz;
#ifdef CORTE
  // Vista Chinatown: de lo que queda entre la cámara y el jugador, qué tan adelante, qué tan al lado y qué tan alto está.
  vec2 d = p.xz - u_corte.xy;
  v_c = vec3(dot(d, u_hacia.xy), dot(d, vec2(-u_hacia.y, u_hacia.x)), p.y - u_corte.z);
#endif
#ifdef RECORTE
  p.xz += step(2.5, a_pos.w) * vec2(sin(u_tiempo.x + p.x * 0.5), cos(u_tiempo.x * 0.8 + p.z * 0.5)) * 0.07;
#endif
  vec4 c = u_vp * vec4(p, 1.0);
$REJILLA
  gl_Position = c;
  v_uv = a_uv;
  float f = clamp((length(p.xz) - u_niebla.x) * u_niebla.y, 0.0, 1.0);
  float enc = step(1.5, a_pos.w) * step(a_pos.w, 2.5) * u_tiempo.y;
  v_col = vec4(a_col.rgb * mix(u_luz + a_col.a * u_farol, vec3(1.35, 1.25, 1.0), enc), f * f);
  v_b = step(0.5, a_pos.w) * step(a_pos.w, 1.5) * u_tiempo.y;
#ifdef RECORTE
  // Follaje: se marca con 2 para que el fragmento lo abra cuando la cámara queda metida en la copa.
  v_b += step(2.5, a_pos.w) * 2.0;
#endif
}
"""

    private const val VERTICE_ACTOR = """
attribute vec4 a_pos; attribute vec2 a_uv; attribute vec4 a_col;
uniform mat4 u_vp; uniform vec4 u_h[36]; uniform vec4 u_t[12]; uniform float u_esc; uniform vec3 u_luz; uniform vec2 u_niebla;
uniform vec2 u_rejilla;
varying UVP vec2 v_uv; varying mediump vec4 v_col; varying mediump float v_b;
void main() {
  int i = int(a_pos.w + 0.5);
  vec4 q = vec4(a_pos.xyz * u_esc, 1.0);
  vec3 p = vec3(dot(u_h[i * 3], q), dot(u_h[i * 3 + 1], q), dot(u_h[i * 3 + 2], q));
  vec4 c = u_vp * vec4(p, 1.0);
$REJILLA
  gl_Position = c;
  v_uv = a_uv;
  vec4 t = u_t[i];
  float f = clamp((length(p.xz) - u_niebla.x) * u_niebla.y, 0.0, 1.0);
  v_col = vec4(a_col.rgb * t.rgb * mix(u_luz, vec3(1.25), t.a), f * f);
  v_b = 0.0;
}
"""

    /** Tramado 4x4 de Bayer calculado (sin arreglos, que ES 2.0 no permite indexar) y salida de 5 bits por canal. */
    private const val FRAGMENTO = """
precision mediump float;
varying UVP vec2 v_uv; varying mediump vec4 v_col; varying mediump float v_b;
uniform sampler2D u_tex; uniform vec3 u_fog;
#ifdef CORTE
varying mediump vec3 v_c;
#endif
float b2(vec2 a) { a = floor(a); return fract(a.x / 2.0 + a.y * a.y * 0.75); }
void main() {
  vec4 t = texture2D(u_tex, v_uv);
#ifdef HALO
  gl_FragColor = vec4(t.rgb * v_col.rgb * (t.a * (1.0 - v_col.a)), 1.0);
  return;
#endif
#ifdef RECORTE
  if (t.a < 0.5) discard;
  if (v_b > 1.5 && 1.0 / gl_FragCoord.w < 2.2 + 2.6 * b2(gl_FragCoord.xy)) discard;
#endif
#ifdef CORTE
  // Se corta por punto y no por vértice: un techo grande tiene esquinas a los dos lados del jugador y se doblaría.
#ifdef RECORTE
  if (v_c.x > -3.0 && abs(v_c.y) < 5.0 + v_c.x * 0.45 && v_c.z > 1.3 + max(v_c.x, 0.0) * 0.4) discard;
#else
  if (v_c.x > 0.3 && abs(v_c.y) < 26.0 && v_c.z > max(0.35, (v_c.x - 1.5) * 0.95)) discard;
#endif
#endif
  vec3 c = t.rgb * v_col.rgb;
#ifdef VENTANAS
  c = mix(c, (t.rgb * 0.45 + 0.62) * vec3(1.05, 0.84, 0.46), v_b * step(v_b, 1.5) * step(t.a, 0.9));
#endif
  c = mix(c, u_fog, v_col.a);
  vec2 g = mod(gl_FragCoord.xy, 4.0);
  float d = b2(0.5 * g) * 0.25 + b2(g);
  gl_FragColor = vec4(floor(c * 31.0 + d) / 31.0, 1.0);
}
"""

    private const val VERTICE_SUELTO = """
attribute vec3 a_pos; attribute vec2 a_uv; attribute vec4 a_col;
uniform mat4 u_vp;
varying UVP vec2 v_uv; varying mediump vec4 v_col;
void main() { gl_Position = u_vp * vec4(a_pos, 1.0); v_uv = a_uv; v_col = a_col; }
"""
    private const val FRAGMENTO_SUELTO = """
precision mediump float;
varying UVP vec2 v_uv; varying mediump vec4 v_col; uniform sampler2D u_tex;
void main() { gl_FragColor = texture2D(u_tex, v_uv) * v_col; }
"""

    /**
     * Cielo, siempre al fondo (z = w): degradado por vértice y, con NUBES, el cielo pintado encima (el alfa del vértice dice cuánto).
     * Todo en una pasada, con MEZCLA también el que sigue: pintar tres veces media pantalla le cuesta a la gama baja.
     */
    private const val VERTICE_CIELO = """
attribute vec3 a_pos; attribute vec2 a_uv; attribute vec4 a_col;
uniform mat4 u_vp;
varying UVP vec2 v_uv; varying mediump vec4 v_col;
void main() { vec4 c = u_vp * vec4(a_pos, 1.0); gl_Position = c.xyww; v_uv = a_uv; v_col = a_col; }
"""
    private const val FRAGMENTO_CIELO = """
precision mediump float;
varying UVP vec2 v_uv; varying mediump vec4 v_col;
#ifdef NUBES
uniform sampler2D u_tex; uniform float u_tinte;
#ifdef MEZCLA
uniform sampler2D u_tex2; uniform float u_mezcla;
#endif
#endif
float b2(vec2 a) { a = floor(a); return fract(a.x / 2.0 + a.y * a.y * 0.75); }
void main() {
  vec3 c = v_col.rgb;
#ifdef NUBES
  vec3 s = texture2D(u_tex, v_uv).rgb;
#ifdef MEZCLA
  s = mix(s, texture2D(u_tex2, v_uv).rgb, u_mezcla);
#endif
  c = mix(c, s * u_tinte, v_col.a);
#endif
  vec2 g = mod(gl_FragCoord.xy, 4.0);
  float d = b2(0.5 * g) * 0.25 + b2(g);
  gl_FragColor = vec4(floor(c * 31.0 + d) / 31.0, 1.0);
}
"""

    /** Horizonte pintado: las ventanitas (alfa 191) se encienden de noche. */
    private const val FRAGMENTO_FRANJA = """
precision mediump float;
varying UVP vec2 v_uv; varying mediump vec4 v_col; uniform sampler2D u_tex; uniform float u_noche;
void main() {
  vec4 t = texture2D(u_tex, v_uv);
  float v = step(0.70, t.a) * step(t.a, 0.80) * u_noche;
  gl_FragColor = vec4(mix(t.rgb * v_col.rgb, vec3(1.0, 0.80, 0.42), v), max(t.a, v) * v_col.a);
}
"""

    private const val VERTICE_COPIA = """
attribute vec2 a_pos; varying UVP vec2 v_uv;
void main() { v_uv = a_pos * 0.5 + 0.5; gl_Position = vec4(a_pos, 0.0, 1.0); }
"""
    private const val FRAGMENTO_COPIA = """
precision mediump float;
varying UVP vec2 v_uv; uniform sampler2D u_tex;
void main() { gl_FragColor = vec4(texture2D(u_tex, v_uv).rgb, 1.0); }
"""

    fun mundo(recorte: Boolean, corte: Boolean) = Programa3d(
        def(recorte, corte) + "#define VENTANAS\n" + CABEZA + VERTICE_MUNDO, def(recorte, corte) + "#define VENTANAS\n" + CABEZA + FRAGMENTO,
    )
    /** Destellos de las mallas: la textura pesa por su transparencia, para sumarse suave sobre la noche. */
    fun halo() = Programa3d(CABEZA + VERTICE_MUNDO, "#define HALO\n" + CABEZA + FRAGMENTO)
    fun actor(recorte: Boolean) = Programa3d(def(recorte, false) + CABEZA + VERTICE_ACTOR, def(recorte, false) + CABEZA + FRAGMENTO)
    fun suelto() = Programa3d(CABEZA + VERTICE_SUELTO, CABEZA + FRAGMENTO_SUELTO)
    fun cielo() = Programa3d(CABEZA + VERTICE_CIELO, CABEZA + FRAGMENTO_CIELO)
    /** El cielo pintado; con [mezcla], dos a la vez mientras uno releva al otro. */
    fun nubes(mezcla: Boolean) = Programa3d(CABEZA + VERTICE_CIELO, "#define NUBES\n" + (if (mezcla) "#define MEZCLA\n" else "") + CABEZA + FRAGMENTO_CIELO)
    fun astros() = Programa3d(CABEZA + VERTICE_CIELO, CABEZA + FRAGMENTO_SUELTO)
    fun franja() = Programa3d(CABEZA + VERTICE_CIELO, CABEZA + FRAGMENTO_FRANJA)
    fun copia() = Programa3d(CABEZA + VERTICE_COPIA, CABEZA + FRAGMENTO_COPIA)

    private fun def(recorte: Boolean, corte: Boolean) = (if (recorte) "#define RECORTE\n" else "") + (if (corte) "#define CORTE\n" else "")
}

/** Programa compilado; los atributos van siempre en 0 = posición, 1 = uv, 2 = color. */
internal class Programa3d(vs: String, fs: String) {
    val id: Int = GLES20.glCreateProgram()
    private val uniformes = HashMap<String, Int>()

    init {
        val v = compilar(GLES20.GL_VERTEX_SHADER, vs); val f = compilar(GLES20.GL_FRAGMENT_SHADER, fs)
        GLES20.glAttachShader(id, v); GLES20.glAttachShader(id, f)
        GLES20.glBindAttribLocation(id, 0, "a_pos"); GLES20.glBindAttribLocation(id, 1, "a_uv"); GLES20.glBindAttribLocation(id, 2, "a_col")
        GLES20.glLinkProgram(id)
        val ok = IntArray(1)
        GLES20.glGetProgramiv(id, GLES20.GL_LINK_STATUS, ok, 0)
        if (ok[0] == 0) Log.e(ETIQUETA, "Programa sin enlazar: ${GLES20.glGetProgramInfoLog(id)}")
        GLES20.glDeleteShader(v); GLES20.glDeleteShader(f)
    }

    fun usar() = GLES20.glUseProgram(id)
    fun u(n: String): Int = uniformes.getOrPut(n) { GLES20.glGetUniformLocation(id, n) }

    private fun compilar(tipo: Int, codigo: String): Int {
        val s = GLES20.glCreateShader(tipo)
        GLES20.glShaderSource(s, codigo); GLES20.glCompileShader(s)
        val ok = IntArray(1)
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0)
        if (ok[0] == 0) Log.e(ETIQUETA, "Sombreador con error: ${GLES20.glGetShaderInfoLog(s)}")
        return s
    }

    private companion object { const val ETIQUETA = "Mundo3dGL" }
}
