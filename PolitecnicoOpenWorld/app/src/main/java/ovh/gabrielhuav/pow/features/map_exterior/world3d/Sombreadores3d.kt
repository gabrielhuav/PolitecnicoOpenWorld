package ovh.gabrielhuav.pow.features.map_exterior.world3d

import android.opengl.GLES20
import android.util.Log

/**
 * Programas de OpenGL ES 2.0 del mundo 3D. Imitan a la PS1 con trucos baratos: vértices que saltan a la rejilla de pixeles y colores de
 * 5 bits con tramado. La luz son dos colores por vértice (sol y cielo) y un mapa de sombras visto desde arriba que dibuja [Sombras3d].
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

    /**
     * Luz de un vértice, igual para lo fijo y lo que se mueve. v_col lleva la del cielo ya con el color; v_sol, la del sol aparte, para que
     * el fragmento la quite donde cae sombra. v_s y v_g son el mismo punto en los dos mapas vistos desde arriba: el de sombras está
     * corrido según la altura, a lo largo del rayo de sol; el del piso no. v_h: altura, cuánto cuenta aquí la sombra y cuánto el piso.
     */
    private const val LUZ = """
uniform vec3 u_sol; uniform vec3 u_cielo; uniform vec3 u_rebote; uniform vec3 u_dir;
uniform vec3 u_cam; uniform vec4 u_mapa; uniform vec3 u_orilla; uniform vec4 u_cerca; uniform vec2 u_niebla;
varying mediump vec3 v_sol; varying UVP vec2 v_s; varying UVP vec2 v_g; varying mediump vec3 v_h;
vec3 octaedro(float q, float lado, float pasos) {
  vec2 e = vec2(mod(q, lado), floor(q / lado)) / pasos - 1.0;
  vec3 n = vec3(e.x, 1.0 - abs(e.x) - abs(e.y), e.y);
  if (n.y < 0.0) n.xz = (1.0 - abs(n.zx)) * vec2(n.x < 0.0 ? -1.0 : 1.0, n.z < 0.0 ? -1.0 : 1.0);
  return normalize(n);
}
vec3 ambiente(vec3 n, vec3 p) {
  // Las caras de sombra no quedan todas iguales: la que mira al sur recibe un poco más, y las esquinas se siguen viendo.
  float k = 1.0 - 0.07 * n.x + 0.06 * n.z;
  vec3 q = p - u_cerca.xyz; float c = max(0.0, 1.0 - dot(q, q) * 0.0065);
  return mix(u_rebote, u_cielo, n.y * 0.5 + 0.5) * k + vec3(0.62, 0.74, 1.0) * (c * c * u_cerca.w);
}
void mapas(vec3 p, vec3 n) {
  float y = p.y + u_cam.y;
  // Un muro se busca un palmo por delante de su cara: sobre la orilla misma, con el sol casi de canto, se llenaba de manchas de su propia sombra.
  vec2 q = p.xz + n.xz * 0.25 - y * u_mapa.xy;
  v_g = (p.xz + u_cam.xz) * u_mapa.z; v_s = (q + u_cam.xz) * u_mapa.z;
  float lejos = clamp((length(q) - u_orilla.x) * u_orilla.y, 0.0, 1.0), aqui = clamp((length(p.xz) - u_orilla.x) * u_orilla.y, 0.0, 1.0);
  v_h = vec3(y, u_mapa.w * (1.0 - lejos), u_orilla.z * (1.0 - aqui) * (n.y > 0.9 ? 1.0 - clamp(y - 0.5, 0.0, 1.0) : 1.0 - clamp(y * 0.65, 0.0, 1.0)));
}
float niebla(vec3 p) {
  float f = clamp((length(p.xz) - u_niebla.x) * u_niebla.y, 0.0, 1.0);
  return f * (0.40 + 0.60 * f) * (1.0 - 0.30 * clamp((p.y + u_cam.y) / 30.0, 0.0, 1.0) * (1.0 - f));
}
"""

    private const val VERTICE_MUNDO = """
attribute vec4 a_pos; attribute vec2 a_uv; attribute vec4 a_col;
uniform mat4 u_vp; uniform vec4 u_org; uniform vec3 u_farol;
uniform vec2 u_rejilla; uniform vec2 u_tiempo; uniform vec4 u_corte; uniform vec2 u_hacia;
varying UVP vec2 v_uv; varying mediump vec4 v_col;
#ifdef CORTE
varying mediump vec3 v_c;
#endif
#ifdef RECORTE
varying mediump float v_b;
#else
varying mediump vec4 v_foco; uniform mediump vec3 u_fog; uniform vec3 u_cenit;
#endif
$LUZ
void main() {
  // w: 3 bits de marca y 12 de normal.
  float marca = mod(a_pos.w, 8.0);
  vec3 n = octaedro(floor(a_pos.w / 8.0), 64.0, 31.0);
  vec3 p = a_pos.xyz * u_org.w + u_org.xyz;
#ifdef CORTE
  // Vista Chinatown: de lo que queda entre la cámara y el jugador, qué tan adelante, qué tan al lado y qué tan alto está.
  vec2 d = p.xz - u_corte.xy;
  v_c = vec3(dot(d, u_hacia.xy), dot(d, vec2(-u_hacia.y, u_hacia.x)), p.y - u_corte.z);
#endif
#ifdef RECORTE
  float hoja = step(2.5, marca) * step(marca, 3.5);
  p.xz += hoja * vec2(sin(u_tiempo.x + p.x * 0.5), cos(u_tiempo.x * 0.8 + p.z * 0.5)) * 0.07;
  // Una lámina recortada se ilumina por los dos lados; las hojas, parejo.
  float s = mix(abs(dot(n, u_dir)) * 0.9, 0.66, hoja);
  n = mix(n, vec3(0.0, 1.0, 0.0), hoja);
  // Con signo contrario al de las ventanas: el fragmento abre el follaje cuando la cámara queda metida en la copa.
  v_b = -hoja;
#else
  float s = max(0.0, dot(n, u_dir));
#endif
  vec4 c = u_vp * vec4(p, 1.0);
$REJILLA
  gl_Position = c;
  v_uv = a_uv;
  mapas(p, n);
  float enc = step(1.5, marca) * step(marca, 2.5) * u_tiempo.y, f = niebla(p);
  v_col = vec4(a_col.rgb * mix(ambiente(n, p) + a_col.a * u_farol, vec3(1.35, 1.25, 1.0), enc), f);
  v_sol = a_col.rgb * u_sol * (s * (1.0 - enc));
#ifndef RECORTE
  // Cristales: de día reflejan el cielo; de noche, los prendidos dan luz cálida (1) o blanca (5) y el resto se queda oscuro (4).
  float fria = step(4.5, marca) * step(marca, 5.5), calida = step(0.5, marca) * step(marca, 1.5), vidrio = calida + step(3.5, marca) * step(marca, 5.5);
#ifdef LIGERO
  // En una Mali-400 el límite son los vértices: el cristal toma un tono de cielo fijo en vez de calcular su reflejo.
  vec4 cielo = vec4(mix(u_fog, u_cenit, 0.5) * 1.1, 0.24 * vidrio);
#else
  vec3 e = normalize(p); float de = max(0.0, -dot(e, n)), fr = 1.0 - de; vec3 r = e + 2.0 * de * n;
  vec4 cielo = vec4(mix(u_fog, u_cenit, clamp(r.y * 1.5, 0.0, 1.0)) * 1.1, (0.16 + 0.55 * fr * fr) * vidrio);
#endif
  v_foco = mix(cielo, vec4(mix(vec3(1.32, 0.94, 0.46), vec3(0.78, 1.0, 1.12), fria), 1.0), (calida + fria) * u_tiempo.y);
#endif
}
"""

    private const val VERTICE_ACTOR = """
attribute vec4 a_pos; attribute vec2 a_uv; attribute vec4 a_col;
uniform mat4 u_vp; uniform vec4 u_h[36]; uniform vec4 u_t[12]; uniform float u_esc; uniform vec3 u_luz; uniform vec2 u_rejilla;
varying UVP vec2 v_uv; varying mediump vec4 v_col;
#ifdef RECORTE
varying mediump float v_b;
#endif
#ifdef BRILLO
varying mediump vec3 v_ref; uniform mediump vec3 u_fog; uniform vec3 u_cenit;
#endif
$LUZ
void main() {
  // w: 4 bits de hueso y 10 de normal.
  float w = floor(a_pos.w + 0.5); int i = int(mod(w, 16.0) + 0.5);
  vec4 q = vec4(a_pos.xyz * u_esc, 1.0), m = vec4(octaedro(floor(w / 16.0), 32.0, 15.0), 0.0);
  vec3 p = vec3(dot(u_h[i * 3], q), dot(u_h[i * 3 + 1], q), dot(u_h[i * 3 + 2], q));
  vec3 n = vec3(dot(u_h[i * 3], m), dot(u_h[i * 3 + 1], m), dot(u_h[i * 3 + 2], m)); n /= max(length(n), 0.0001);
  vec4 c = u_vp * vec4(p, 1.0);
$REJILLA
  gl_Position = c;
  v_uv = a_uv;
  mapas(p, n);
  vec4 t = u_t[i];
  vec3 alb = a_col.rgb * t.rgb;
#ifdef BRILLO
  // Ni la pintura más blanca devuelve toda la luz: con el sol de frente se quemaba y perdía sus formas.
  alb *= 0.86;
#endif
  // De noche, una orilla de luna alrededor de la figura: un traje negro sobre el asfalto no se pierde.
  vec3 e = normalize(p); float de = max(0.0, -dot(e, n)), fr = 1.0 - de;
  vec3 orla = vec3(0.55, 0.70, 1.0) * (fr * fr * u_cerca.w * 3.4);
  v_col = vec4(alb * mix(ambiente(n, p) + u_luz + orla, vec3(1.25), t.a), niebla(p));
  v_sol = alb * u_sol * (max(0.0, dot(n, u_dir)) * (1.0 - t.a));
#ifdef RECORTE
  v_b = 0.0;
#endif
#ifdef BRILLO
  // Lámina y cristal reflejan el cielo, más mientras más de lado se ven, y un destello del sol.
  vec3 r = e + 2.0 * de * n;
  float k = a_col.a * (0.16 + 0.84 * fr * fr) * (1.0 - t.a), g = max(0.0, dot(r, u_dir)); g *= g; g *= g; g *= g;
  v_ref = (mix(u_fog, u_cenit, clamp(r.y * 1.6, 0.0, 1.0)) * (0.35 + 0.65 * step(-0.02, r.y)) * k + u_sol * (g * g * a_col.a * 0.9)) * (1.0 - v_col.a);
  v_col.rgb *= 1.0 - k; v_sol *= 1.0 - k;
#endif
}
"""

    /** Tramado 4x4 de Bayer calculado (sin arreglos, que ES 2.0 no permite indexar) y salida de 5, 6 y 5 bits. */
    private const val FRAGMENTO = """
precision mediump float;
varying UVP vec2 v_uv; varying mediump vec4 v_col;
varying mediump vec3 v_sol; varying UVP vec2 v_s; varying UVP vec2 v_g; varying mediump vec3 v_h;
uniform sampler2D u_tex; uniform sampler2D u_sombra; uniform sampler2D u_piso; uniform vec3 u_fog; uniform float u_noche;
#ifdef CORTE
varying mediump vec3 v_c;
#endif
#ifdef RECORTE
varying mediump float v_b;
#endif
#ifdef VENTANAS
varying mediump vec4 v_foco;
#endif
#ifdef BRILLO
varying mediump vec3 v_ref;
#endif
float b2(vec2 a) { a = floor(a); return fract(a.x / 2.0 + a.y * a.y * 0.75); }
void main() {
  vec4 t = texture2D(u_tex, v_uv);
#ifdef RECORTE
  if (t.a < 0.5) discard;
  if (v_b < -0.75 && 1.0 / gl_FragCoord.w < 2.2 + 2.6 * b2(gl_FragCoord.xy)) discard;
#endif
#ifdef CORTE
  // Se corta por punto y no por vértice: un techo grande tiene esquinas a los dos lados del jugador y se doblaría.
#ifdef RECORTE
  if (v_c.x > -3.0 && abs(v_c.y) < 5.0 + v_c.x * 0.45 && v_c.z > 1.3 + max(v_c.x, 0.0) * 0.4) discard;
#else
  if (v_c.x > 0.3 && abs(v_c.y) < 26.0 && v_c.z > max(0.35, (v_c.x - 1.5) * 0.95)) discard;
#endif
#endif
  // Mapa de sombras: rojo, qué tanto tapa; verde, a qué altura está lo que tapa (lo más alto en ese rayo de sol).
  vec2 m = texture2D(u_sombra, v_s).rg;
  float alto = m.g / max(m.r, 0.04) * 32.0 - v_h.x;
#ifdef RECORTE
  // Una copa no se corta a sí misma con una raya: solo cuenta lo que le queda bastante arriba.
  float tapa = mix(clamp(alto * 4.0 - 1.4, 0.0, 1.0), clamp(alto * 0.45, 0.0, 0.75), step(v_b, -0.02));
#else
  float tapa = clamp(alto * 4.0 - 1.4, 0.0, 1.0);
#endif
#ifdef CORTE
  // Lo que se quitó para ver al jugador sigue dando sombra, pero a medias: si no, quedaría en un cuarto oscuro sin techo.
  tapa *= 1.0 - 0.6 * clamp(alto - 0.5, 0.0, 1.0) * step(abs(v_c.y), 26.0) * step(-26.0, v_c.x);
#endif
  float luz = 1.0 - smoothstep(0.28, 0.72, m.r) * tapa * v_h.y;
  // Mapa del piso: luz de postes y locales, y en el alfa lo oscuro al pie de las cosas.
  vec4 g = texture2D(u_piso, v_g) * v_h.z;
  vec3 c = t.rgb * ((v_col.rgb + g.rgb * (1.9 * u_noche)) * (1.0 - 0.52 * g.a) + v_sol * (luz * (1.0 - 0.30 * g.a)));
#ifdef BRILLO
  c += v_ref * (0.45 + 0.55 * luz);
#endif
#ifdef VENTANAS
  c = mix(c, v_foco.rgb * (t.rgb * 0.55 + 0.50), v_foco.a * step(0.6, t.a) * step(t.a, 0.9));
#endif
  c = mix(c, u_fog, v_col.a);
  vec2 f = mod(gl_FragCoord.xy, 4.0);
  float d = b2(0.5 * f) * 0.25 + b2(f);
  gl_FragColor = vec4(floor(c * vec3(31.0, 63.0, 31.0) + d) / vec3(31.0, 63.0, 31.0), 1.0);
}
"""

    /** Destellos y conos de luz. Se apagan vistos de canto: un cono de cinco lados se ve redondo y sin orilla. */
    private const val VERTICE_HALO = """
attribute vec4 a_pos; attribute vec2 a_uv; attribute vec4 a_col;
uniform mat4 u_vp; uniform vec4 u_org; uniform vec2 u_rejilla; uniform vec3 u_luz;
varying UVP vec2 v_uv; varying mediump vec3 v_col;
$LUZ
void main() {
  vec3 n = octaedro(floor(a_pos.w / 8.0), 64.0, 31.0), p = a_pos.xyz * u_org.w + u_org.xyz;
  vec4 c = u_vp * vec4(p, 1.0);
$REJILLA
  gl_Position = c;
  v_uv = a_uv;
  float k = abs(dot(normalize(p), n));
  v_col = a_col.rgb * u_luz * (k * k * (1.0 - niebla(p)) * clamp(length(p) * 0.35 - 0.3, 0.0, 1.0));
}
"""
    private const val FRAGMENTO_HALO = """
precision mediump float;
varying UVP vec2 v_uv; varying mediump vec3 v_col; uniform sampler2D u_tex;
void main() { vec4 t = texture2D(u_tex, v_uv); gl_FragColor = vec4(t.rgb * v_col * t.a, 1.0); }
"""

    /** La sombra de gente y coches: el mismo modelo con los huesos aplastados contra el piso. Donde ya había sombra no oscurece más. */
    private const val VERTICE_APLANA = """
attribute vec4 a_pos; attribute vec2 a_uv; attribute vec4 a_col;
uniform mat4 u_vp; uniform vec4 u_h[36]; uniform float u_esc; uniform vec2 u_rejilla;
$LUZ
void main() {
  int i = int(mod(floor(a_pos.w + 0.5), 16.0) + 0.5);
  vec4 q = vec4(a_pos.xyz * u_esc, 1.0);
  vec3 p = vec3(dot(u_h[i * 3], q), dot(u_h[i * 3 + 1], q), dot(u_h[i * 3 + 2], q));
  vec4 c = u_vp * vec4(p, 1.0);
$REJILLA
  gl_Position = c;
  mapas(p, vec3(0.0, 1.0, 0.0));
  v_sol = vec3(1.0 - niebla(p));
}
"""
    private const val FRAGMENTO_APLANA = """
precision mediump float;
varying UVP vec2 v_s; varying mediump vec3 v_h; varying mediump vec3 v_sol; uniform sampler2D u_sombra; uniform vec4 u_tono;
void main() {
  vec2 m = texture2D(u_sombra, v_s).rg;
  float luz = 1.0 - smoothstep(0.28, 0.72, m.r) * step(v_h.x + 0.35, m.g / max(m.r, 0.04) * 32.0) * v_h.y;
  gl_FragColor = vec4(mix(vec3(1.0), u_tono.rgb, u_tono.a * luz * v_sol.x), 1.0);
}
"""

    /** Un mosaico del mapa de sombras: la zona vista desde arriba y corrida según el sol. Gana lo más alto (va más cerca). */
    private const val VERTICE_MOSAICO = """
attribute vec4 a_pos; attribute vec2 a_uv; attribute vec4 a_col;
uniform vec4 u_org; uniform vec4 u_corre; uniform vec2 u_rango;
varying UVP vec2 v_uv; varying mediump float v_alto;
void main() {
  vec3 p = a_pos.xyz * u_org.w + u_org.xyz;
  v_uv = a_uv; v_alto = p.y / 32.0;
  gl_Position = vec4((p.xz - p.y * u_corre.xy) * u_corre.z, u_rango.x - p.y * u_rango.y, 1.0);
}
"""
    private const val FRAGMENTO_MOSAICO = """
precision mediump float;
varying UVP vec2 v_uv; varying mediump float v_alto;
#ifdef RECORTE
uniform sampler2D u_tex;
#endif
void main() {
#ifdef RECORTE
  if (texture2D(u_tex, v_uv).a < 0.5) discard;
#endif
  gl_FragColor = vec4(1.0, v_alto, 0.0, 1.0);
}
"""

    /** La luz que sale de ventanas y locales prendidos: cada pared se tiende sobre la banqueta que tiene enfrente, con sus mismos cristales. */
    private const val VERTICE_DERRAME = """
attribute vec4 a_pos; attribute vec2 a_uv; attribute vec4 a_col;
uniform vec4 u_org; uniform vec4 u_corre;
varying UVP vec2 v_uv; varying mediump vec3 v_col;
$LUZ
void main() {
  float marca = mod(a_pos.w, 8.0);
  vec3 n = octaedro(floor(a_pos.w / 8.0), 64.0, 31.0), p = a_pos.xyz * u_org.w + u_org.xyz;
  float fria = step(4.5, marca) * step(marca, 5.5), calida = step(0.5, marca) * step(marca, 1.5);
  v_uv = a_uv;
  v_col = mix(vec3(1.0, 0.70, 0.36), vec3(0.62, 0.84, 1.0), fria) * clamp(1.0 - p.y * 0.19, 0.0, 1.0);
  // Lo que no es ventana se manda fuera de la imagen; la marca es de la pared entera, así que ningún triángulo queda a medias.
  gl_Position = calida + fria > 0.5 ? vec4((p.xz + normalize(n.xz + 0.0001) * (0.25 + p.y * 1.25)) * u_corre.z, 0.0, 1.0) : vec4(3.0, 3.0, 3.0, 1.0);
}
"""
    private const val FRAGMENTO_DERRAME = """
precision mediump float;
varying UVP vec2 v_uv; varying mediump vec3 v_col; uniform sampler2D u_tex;
void main() { vec4 t = texture2D(u_tex, v_uv); gl_FragColor = vec4(v_col * (t.rgb * 0.5 + 0.5) * ((1.0 - smoothstep(0.84, 0.98, t.a)) * step(0.5, t.a) * 0.85), 0.0); }
"""

    /** Suaviza un mosaico recién pintado y lo deja en su lugar del mapa. u_px = paso entre muestras; u_trozo = qué parte de la imagen. */
    private const val VERTICE_JUNTA = """
attribute vec2 a_pos; varying UVP vec2 v_uv; uniform vec2 u_trozo;
void main() { v_uv = (a_pos * 0.5 + 0.5) * u_trozo.y + u_trozo.x; gl_Position = vec4(a_pos, 0.0, 1.0); }
"""
    private const val FRAGMENTO_JUNTA = """
precision mediump float;
varying UVP vec2 v_uv; uniform sampler2D u_tex; uniform float u_px;
void main() {
#ifdef PISO
  vec4 s = vec4(0.0);
  for (int i = -2; i <= 2; i++) for (int j = -2; j <= 2; j++) {
    vec2 o = vec2(float(i), float(j));
    s += texture2D(u_tex, v_uv + o * u_px) * (3.0 - abs(o.x)) * (3.0 - abs(o.y));
  }
  gl_FragColor = s / 81.0 * vec4(1.0, 1.0, 1.0, 1.35);
#else
  vec4 s = texture2D(u_tex, v_uv) * 2.0;
  s += texture2D(u_tex, v_uv + vec2(u_px, 0.0)) + texture2D(u_tex, v_uv - vec2(u_px, 0.0)) + texture2D(u_tex, v_uv + vec2(0.0, u_px)) + texture2D(u_tex, v_uv - vec2(0.0, u_px));
  gl_FragColor = s / 6.0;
#endif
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
uniform sampler2D u_tex; uniform vec3 u_tinte;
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
  gl_FragColor = vec4(floor(c * vec3(31.0, 63.0, 31.0) + d) / vec3(31.0, 63.0, 31.0), 1.0);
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
    /** Ampliación final y el revelado: contraste (aclara lo claro sin hundir lo oscuro), saturación, tono de las sombras y las orillas un poco más oscuras. */
    private const val FRAGMENTO_COPIA = """
precision mediump float;
varying UVP vec2 v_uv; uniform sampler2D u_tex; uniform vec4 u_final; uniform vec3 u_tono;
void main() {
  vec3 c = texture2D(u_tex, v_uv).rgb; vec2 q = v_uv - 0.5;
  c += u_final.x * c * (1.0 - c) * (1.9 * c - 0.55);
  float l = dot(c, vec3(0.30, 0.59, 0.11));
  c = mix(vec3(l), c, min(1.06, u_final.y + u_final.w * l)) * mix(u_tono, vec3(1.0), l);
  gl_FragColor = vec4(c * (1.0 - u_final.z * dot(q, q)), 1.0);
}
"""

    /** [ligero] = menos cuentas por vértice, para BAJA. */
    fun mundo(recorte: Boolean, corte: Boolean, ligero: Boolean = false) = (def(recorte, corte) + if (ligero) "#define LIGERO\n" else "").let { d -> Programa3d(d + CABEZA + VERTICE_MUNDO, d + (if (recorte) "" else "#define VENTANAS\n") + CABEZA + FRAGMENTO) }
    /** Destellos de las mallas: la textura pesa por su transparencia, para sumarse suave sobre la noche. */
    fun halo() = Programa3d(CABEZA + VERTICE_HALO, CABEZA + FRAGMENTO_HALO)
    /** [brillo] = lámina y cristales que reflejan el cielo (coches, menos en BAJA). */
    fun actor(recorte: Boolean, brillo: Boolean = false) =
        (def(recorte, false) + if (brillo) "#define BRILLO\n" else "").let { d -> Programa3d(d + CABEZA + VERTICE_ACTOR, d + CABEZA + FRAGMENTO) }
    fun aplana() = Programa3d(CABEZA + VERTICE_APLANA, CABEZA + FRAGMENTO_APLANA)
    fun mosaico(recorte: Boolean) = Programa3d(CABEZA + VERTICE_MOSAICO, def(recorte, false) + CABEZA + FRAGMENTO_MOSAICO)
    fun derrame() = Programa3d(CABEZA + VERTICE_DERRAME, CABEZA + FRAGMENTO_DERRAME)
    fun junta(piso: Boolean) = Programa3d(CABEZA + VERTICE_JUNTA, (if (piso) "#define PISO\n" else "") + CABEZA + FRAGMENTO_JUNTA)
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
    /** Último cuadro en que se le pusieron la cámara y la luz: con una vez basta, aunque lo usen veinte actores. */
    var alDia = -1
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
