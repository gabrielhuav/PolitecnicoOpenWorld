// Dibujo ligero estilo PS1 para mapas horneados (.p3d). WebGL puro, sin bibliotecas: es el mismo motor que usa POW en
// Android (mismos sombreadores, misma malla de 16 bytes por vértice, una sola textura), pensado para teléfonos de gama baja.
import { SOMBRA as S, CLAVES } from './sombreadores.js';

export const CAPA = { SUELO: 0, MARCAS: 1, SOLIDO: 2, RECORTE: 3, LUZ: 4, DETALLE: 5, LEJOS: 6, FACHADA: 7, OBJETO: 8, HOJAS: 9, OBJETO_CERCA: 10 };
const PASO = 16;
const mezclar = (a, b, f) => a + (b - a) * f;

/** P3D2 guarda cada malla por diferencias (ver `cifrar` en ../p3d.mjs); aquí se deshace en su lugar. */
function descifrar(b, q) {
  const { nv, ni } = q, vb = b.slice(q.v, q.v + nv * PASO), ib = b.slice(q.i, q.i + ni * 2); let o = 0, tope = 0;
  for (let c = 0; c < 6; c++) { let a = 0; for (let i = 0; i < nv; i++) { const z = vb[o + i] | (vb[o + nv + i] << 8), s = q.v + i * PASO + c * 2; a = (a + ((z >> 1) ^ -(z & 1))) & 65535; b[s] = a & 255; b[s + 1] = a >> 8; } o += nv * 2; }
  for (let c = 12; c < PASO; c++) { let a = 0; for (let i = 0; i < nv; i++) { a = (a + vb[o + i]) & 255; b[q.v + i * PASO + c] = a; } o += nv; }
  for (let i = 0; i < ni; i++) { const v = (tope - (ib[i] | (ib[ni + i] << 8))) & 65535; if (v >= tope) tope = v + 1; b[q.i + i * 2] = v & 255; b[q.i + i * 2 + 1] = v >> 8; }
}

/** Lee un paquete P3D1 o P3D2: cabecera JSON + bloque binario. */
export function leerP3d(buf) {
  const d = new DataView(buf);
  const marca = buf.byteLength < 8 ? 0 : d.getUint32(0, true);
  if (marca !== 0x31443350 && marca !== 0x32443350) throw new Error('No es un paquete P3D1');
  const n = d.getUint32(4, true);
  const cabecera = JSON.parse(new TextDecoder().decode(new Uint8Array(buf, 8, n)));
  if (marca === 0x32443350) { const b = new Uint8Array(buf, 8 + n); for (const q of cabecera.zonas ?? cabecera.modelos) descifrar(b, q); d.setUint32(0, 0x31443350, true); }
  return { cabecera, buf, base: 8 + n };
}

/** Altura del suelo que se pisa dentro del paquete; `null` fuera de la rejilla. */
export function alturaEn(p, x, z) {
  const a = p.cabecera.alturas;
  if (!a) return null;
  const i = Math.floor((x - a.x0) / a.paso), j = Math.floor((z - a.z0) / a.paso);
  if (i < 0 || j < 0 || i >= a.ancho || j >= a.alto) return null;
  return a.y0 + a.k * new Uint8Array(p.buf, p.base + a.v + j * a.ancho + i, 1)[0];
}

/** Colores del cielo y de la luz a cierta hora (0..24). */
export function ambiente(hora) {
  let i = 0;
  while (i < CLAVES.length - 1 && CLAVES[i + 1][0] <= hora) i++;
  const a = CLAVES[i], b = CLAVES[(i + 1) % CLAVES.length], fin = b[0] <= a[0] ? b[0] + 24 : b[0];
  const f = Math.min(1, Math.max(0, (hora - a[0]) / Math.max(0.01, fin - a[0])));
  const v = a.map((x, k) => mezclar(x, b[k], f));
  const horizonte = v.slice(4, 7), luz = v.slice(7, 10);
  return { hora, cenit: v.slice(1, 4), horizonte, luz, noche: v[10], lejos: horizonte.map((h, k) => h * 0.55 + luz[k] * 0.36) };
}

export async function imagen(url) {
  const r = await fetch(url);
  if (!r.ok) throw new Error(`${url}: ${r.status}`);
  // El alfa marca qué cristales se encienden de noche: no se puede premultiplicar.
  return createImageBitmap(await r.blob(), { premultiplyAlpha: 'none', colorSpaceConversion: 'none' });
}

export async function paquete(url) {
  const r = await fetch(url);
  if (!r.ok) throw new Error(`${url}: ${r.status}`);
  return leerP3d(await r.arrayBuffer());
}

export class Ligero {
  /** [lineas] = pixeles del lado corto de la imagen interna; se amplía sin suavizar. */
  constructor(lienzo, { lineas = 400, lejos = 320, lejosDetalle = 110 } = {}) {
    Object.assign(this, { lienzo, lineas, lejos, lejosDetalle });
    const op = { antialias: false, alpha: false, depth: false, stencil: false, powerPreference: 'high-performance', preserveDrawingBuffer: true };
    const gl = this.gl = lienzo.getContext('webgl2', op) || lienzo.getContext('webgl', op);
    if (!gl) throw new Error('Este equipo no tiene WebGL');
    this.dos = typeof WebGL2RenderingContext !== 'undefined' && gl instanceof WebGL2RenderingContext;
    this.zonas = []; this.modelos = new Map(); this.faroles = []; this.tiempo = 0;
    this.vp = new Float32Array(16); this.planos = new Float32Array(24);
    const def = (hueco, corte) => (hueco ? '#define RECORTE\n' : '') + (corte ? '#define CORTE\n' : '');
    const mundo = (h, c) => this.programa(def(h, c) + '#define VENTANAS\n' + S.CABEZA + S.VERTICE_MUNDO, def(h, c) + '#define VENTANAS\n' + S.CABEZA + S.FRAGMENTO);
    this.p = {
      mundo: mundo(false, false), mundoHueco: mundo(true, false), corte: mundo(false, true), corteHueco: mundo(true, true),
      halo: this.programa(S.CABEZA + S.VERTICE_MUNDO, '#define HALO\n' + S.CABEZA + S.FRAGMENTO),
      actor: this.programa(S.CABEZA + S.VERTICE_ACTOR, S.CABEZA + S.FRAGMENTO),
      actorHueco: this.programa('#define RECORTE\n' + S.CABEZA + S.VERTICE_ACTOR, '#define RECORTE\n' + S.CABEZA + S.FRAGMENTO),
      suelto: this.programa(S.CABEZA + S.VERTICE_SUELTO, S.CABEZA + S.FRAGMENTO_SUELTO),
      cielo: this.programa(S.CABEZA + S.VERTICE_CIELO, S.CABEZA + S.FRAGMENTO_CIELO),
      astros: this.programa(S.CABEZA + S.VERTICE_CIELO, S.CABEZA + S.FRAGMENTO_SUELTO),
      franja: this.programa(S.CABEZA + S.VERTICE_CIELO, S.CABEZA + S.FRAGMENTO_FRANJA),
      copia: this.programa(S.CABEZA + S.VERTICE_COPIA, S.CABEZA + S.FRAGMENTO_COPIA),
    };
    this.suelto = gl.createBuffer();
    this.cuadro = gl.createBuffer();
    gl.bindBuffer(gl.ARRAY_BUFFER, this.cuadro);
    gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 1, -1, -1, 1, 1, 1]), gl.STATIC_DRAW);
    for (let i = 0; i < 3; i++) gl.enableVertexAttribArray(i);
    this.estrellas = Array.from({ length: 70 }, (_, i) => [i * 2.399963, 0.3 + ((i * 0.618034) % 1) * 1.1, 0.35 + ((i * 0.7548777) % 1) * 0.65]);
    this.medir();
  }

  programa(vs, fs) {
    const gl = this.gl, id = gl.createProgram();
    for (const [t, c] of [[gl.VERTEX_SHADER, vs], [gl.FRAGMENT_SHADER, fs]]) {
      const s = gl.createShader(t);
      gl.shaderSource(s, c); gl.compileShader(s);
      if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(s) + '\n' + c);
      gl.attachShader(id, s);
    }
    ['a_pos', 'a_uv', 'a_col'].forEach((n, i) => gl.bindAttribLocation(id, i, n));
    gl.linkProgram(id);
    if (!gl.getProgramParameter(id, gl.LINK_STATUS)) throw new Error(gl.getProgramInfoLog(id));
    const u = {};
    return { id, u: (n) => (n in u ? u[n] : (u[n] = gl.getUniformLocation(id, n))) };
  }

  textura(img, repetirX = false) {
    const gl = this.gl, t = gl.createTexture();
    gl.bindTexture(gl.TEXTURE_2D, t);
    gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL, false);
    gl.pixelStorei(gl.UNPACK_COLORSPACE_CONVERSION_WEBGL, gl.NONE);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, img);
    gl.generateMipmap(gl.TEXTURE_2D);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, repetirX ? gl.NEAREST : gl.NEAREST_MIPMAP_NEAREST);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.NEAREST);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, repetirX ? gl.REPEAT : gl.CLAMP_TO_EDGE);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
    return t;
  }

  /** Agrega las zonas de un paquete (campus o ciudad) corridas (dx, dz) metros. */
  agregar(p, dx = 0, dz = 0) {
    const gl = this.gl;
    for (const z of p.cabecera.zonas) {
      if (!z.ni) continue;
      const vb = gl.createBuffer(), ib = gl.createBuffer();
      gl.bindBuffer(gl.ARRAY_BUFFER, vb); gl.bufferData(gl.ARRAY_BUFFER, new Uint8Array(p.buf, p.base + z.v, z.nv * PASO), gl.STATIC_DRAW);
      gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, ib); gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, new Uint8Array(p.buf, p.base + z.i, z.ni * 2), gl.STATIC_DRAW);
      this.zonas.push({ vb, ib, ox: z.x + dx, oz: z.z + dz, escala: z.escala, capas: z.capas, min: [z.min[0] + dx, z.min[1], z.min[2] + dz], max: [z.max[0] + dx, z.max[1], z.max[2] + dz], d2: 0 });
    }
    for (const f of p.cabecera.faroles || []) this.faroles.push([f[0] + dx, f[1] + dz]);
  }

  registrar(p, textura) {
    const gl = this.gl, datos = new Uint8Array(p.buf, p.base), vb = gl.createBuffer(), ib = gl.createBuffer();
    gl.bindBuffer(gl.ARRAY_BUFFER, vb); gl.bufferData(gl.ARRAY_BUFFER, datos, gl.STATIC_DRAW);
    gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, ib); gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, datos, gl.STATIC_DRAW);
    for (const m of p.cabecera.modelos) if (m.nv) this.modelos.set(m.n, { m, vb, ib, textura });
  }

  /** Ajusta la imagen interna al tamaño del lienzo: ampliación por un número entero, todos los pixeles miden lo mismo. */
  medir() {
    const gl = this.gl, dpr = Math.min(window.devicePixelRatio || 1, 3);
    const W = Math.max(1, Math.round(this.lienzo.clientWidth * dpr)), H = Math.max(1, Math.round(this.lienzo.clientHeight * dpr));
    if (W === this.W && H === this.H && this.lineasDe === this.lineas) return;
    this.lienzo.width = this.W = W; this.lienzo.height = this.H = H; this.lineasDe = this.lineas;
    const k = Math.max(1, Math.round(Math.min(W, H) / this.lineas));
    this.w = Math.ceil(W / k); this.h = Math.ceil(H / k);
    if (this.fbo) { gl.deleteFramebuffer(this.fbo); gl.deleteTexture(this.tex); gl.deleteRenderbuffer(this.prof); }
    this.tex = gl.createTexture();
    gl.bindTexture(gl.TEXTURE_2D, this.tex);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGB, this.w, this.h, 0, gl.RGB, gl.UNSIGNED_SHORT_5_6_5, null);
    for (const [a, v] of [[gl.TEXTURE_MIN_FILTER, gl.NEAREST], [gl.TEXTURE_MAG_FILTER, gl.NEAREST], [gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE], [gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE]]) gl.texParameteri(gl.TEXTURE_2D, a, v);
    this.fbo = gl.createFramebuffer(); this.prof = gl.createRenderbuffer();
    gl.bindFramebuffer(gl.FRAMEBUFFER, this.fbo);
    gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.COLOR_ATTACHMENT0, gl.TEXTURE_2D, this.tex, 0);
    gl.bindRenderbuffer(gl.RENDERBUFFER, this.prof);
    gl.renderbufferStorage(gl.RENDERBUFFER, this.dos ? gl.DEPTH_COMPONENT24 : gl.DEPTH_COMPONENT16, this.w, this.h);
    gl.framebufferRenderbuffer(gl.FRAMEBUFFER, gl.DEPTH_ATTACHMENT, gl.RENDERBUFFER, this.prof);
    gl.bindFramebuffer(gl.FRAMEBUFFER, null);
  }

  // ── Cámara y recorte ──────────────────────────────────────────────────────
  mirar(cam) {
    const { yaw, pitch, fov } = cam, asp = this.w / this.h, cerca = this.dos ? 0.25 : 0.45, lejos = this.lejos * 1.15;
    const f = 1 / Math.tan(fov / 2), sy = Math.sin(yaw), cy = Math.cos(yaw), sp = Math.sin(pitch), cp = Math.cos(pitch);
    const v = [cy, -sy * sp, -sy * cp, 0, 0, cp, -sp, 0, sy, cy * sp, cy * cp, 0, 0, 0, 0, 1];
    const p = [f / asp, 0, 0, 0, 0, f, 0, 0, 0, 0, (lejos + cerca) / (cerca - lejos), -1, 0, 0, 2 * lejos * cerca / (cerca - lejos), 0];
    const m = this.vp;
    for (let c = 0; c < 4; c++) for (let r = 0; r < 4; r++) m[c * 4 + r] = p[r] * v[c * 4] + p[4 + r] * v[c * 4 + 1] + p[8 + r] * v[c * 4 + 2] + p[12 + r] * v[c * 4 + 3];
    this.der = [v[0], v[4], v[8]]; this.arr = [v[1], v[5], v[9]];
    for (let i = 0; i < 3; i++) for (let s = 0; s < 2; s++) {
      const k = (i * 2 + s) * 4, q = s ? -1 : 1;
      const a = m[3] + q * m[i], b = m[7] + q * m[4 + i], c = m[11] + q * m[8 + i], w = m[15] + q * m[12 + i], l = Math.hypot(a, b, c) || 1;
      this.planos.set([a / l, b / l, c / l, w / l], k);
    }
    this.cam = cam;
  }

  seVe(mn, mx) {
    const p = this.planos, c = this.cam;
    for (let i = 0; i < 6; i++) {
      const k = i * 4, x = (p[k] > 0 ? mx[0] : mn[0]) - c.x, y = (p[k + 1] > 0 ? mx[1] : mn[1]) - c.y, z = (p[k + 2] > 0 ? mx[2] : mn[2]) - c.z;
      if (p[k] * x + p[k + 1] * y + p[k + 2] * z + p[k + 3] < 0) return false;
    }
    return true;
  }

  // ── Cuadro ────────────────────────────────────────────────────────────────
  /** [cam] = {x, y, z, yaw, pitch, fov}; [actores] = [{modelo, x, y, z, rumbo, tinte, sombra}]; [corte] = {x, y, z} para la vista desde arriba. */
  dibujar(cam, amb, dt = 0.016, { actores = [], corte = null } = {}) {
    const gl = this.gl;
    this.medir(); this.mirar(cam); this.tiempo += dt; this.triangulos = 0; this.llamadas = 0;
    this.visibles = this.zonas.filter((z) => {
      const dx = Math.max(0, z.min[0] - cam.x, cam.x - z.max[0]), dz = Math.max(0, z.min[2] - cam.z, cam.z - z.max[2]);
      z.d2 = dx * dx + dz * dz;
      return z.d2 < this.lejos * this.lejos && this.seVe(z.min, z.max);
    }).sort((a, b) => a.d2 - b.d2);
    gl.bindFramebuffer(gl.FRAMEBUFFER, this.fbo); gl.viewport(0, 0, this.w, this.h);
    gl.depthMask(true); gl.clear(gl.DEPTH_BUFFER_BIT);
    gl.enable(gl.DEPTH_TEST); gl.depthFunc(gl.LEQUAL); gl.enable(gl.CULL_FACE); gl.cullFace(gl.BACK); gl.disable(gl.BLEND); gl.disable(gl.DITHER);
    gl.activeTexture(gl.TEXTURE0);
    for (const a of actores) this.actor(a, amb);
    const liso = corte ? this.p.corte : this.p.mundo, hueco = corte ? this.p.corteHueco : this.p.mundoHueco;
    gl.bindTexture(gl.TEXTURE_2D, this.atlas);
    this.listo(liso, amb, corte);
    this.capa(liso, CAPA.SOLIDO); this.capa(liso, CAPA.DETALLE, this.lejosDetalle); this.capa(liso, CAPA.LEJOS, Infinity, this.lejosDetalle); this.capa(liso, CAPA.SUELO);
    // Los campus no usan esta capa: solo la ciudad exportada, con la segunda textura.
    if (this.fachadas) { gl.bindTexture(gl.TEXTURE_2D, this.fachadas); this.capa(liso, CAPA.FACHADA); gl.bindTexture(gl.TEXTURE_2D, this.atlas); }
    if (this.objetos) { gl.bindTexture(gl.TEXTURE_2D, this.objetos); this.capa(liso, CAPA.OBJETO); gl.bindTexture(gl.TEXTURE_2D, this.atlas); }
    this.listo(hueco, amb, corte);
    gl.enable(gl.POLYGON_OFFSET_FILL); gl.polygonOffset(-1.5, -3); this.capa(hueco, CAPA.MARCAS, this.lejos * 0.7); gl.disable(gl.POLYGON_OFFSET_FILL);
    gl.disable(gl.CULL_FACE); this.capa(hueco, CAPA.RECORTE);
    if (this.objetos) { gl.bindTexture(gl.TEXTURE_2D, this.objetos); this.capa(hueco, CAPA.HOJAS); this.capa(hueco, CAPA.OBJETO_CERCA, this.lejosDetalle); }
    this.cielo(amb); this.efectos(actores, amb);
    gl.bindFramebuffer(gl.FRAMEBUFFER, null); gl.viewport(0, 0, this.W, this.H); gl.disable(gl.DEPTH_TEST);
    gl.useProgram(this.p.copia.id); gl.uniform1i(this.p.copia.u('u_tex'), 0); gl.bindTexture(gl.TEXTURE_2D, this.tex);
    gl.bindBuffer(gl.ARRAY_BUFFER, this.cuadro); gl.vertexAttribPointer(0, 2, gl.FLOAT, false, 0, 0);
    gl.disableVertexAttribArray(1); gl.disableVertexAttribArray(2); gl.drawArrays(gl.TRIANGLE_STRIP, 0, 4);
    gl.enableVertexAttribArray(1); gl.enableVertexAttribArray(2);
  }

  comunes(p, amb) {
    const gl = this.gl;
    gl.useProgram(p.id);
    gl.uniformMatrix4fv(p.u('u_vp'), false, this.vp);
    gl.uniform2f(p.u('u_niebla'), this.lejos * 0.30, 1 / (this.lejos * 0.66));
    gl.uniform2f(p.u('u_rejilla'), this.w * 0.5, this.h * 0.5);
    gl.uniform3fv(p.u('u_fog'), amb.horizonte);
    gl.uniform1i(p.u('u_tex'), 0);
  }

  listo(p, amb, corte) {
    const gl = this.gl, n = amb.noche;
    this.comunes(p, amb);
    gl.uniform3fv(p.u('u_luz'), amb.luz); gl.uniform3f(p.u('u_farol'), 0.95 * n, 0.70 * n, 0.36 * n); gl.uniform2f(p.u('u_tiempo'), this.tiempo * 1.6, n);
    if (!corte) return;
    gl.uniform4f(p.u('u_corte'), corte.x - this.cam.x, corte.z - this.cam.z, corte.y - this.cam.y, 0);
    gl.uniform3f(p.u('u_hacia'), -Math.sin(this.cam.yaw), Math.cos(this.cam.yaw), 0.95);
  }

  atributos(desde) {
    const gl = this.gl;
    gl.vertexAttribPointer(0, 4, gl.SHORT, false, PASO, desde); gl.vertexAttribPointer(1, 2, gl.UNSIGNED_SHORT, true, PASO, desde + 8); gl.vertexAttribPointer(2, 4, gl.UNSIGNED_BYTE, true, PASO, desde + 12);
  }

  capa(p, c, hasta = Infinity, cerca = 0) {
    const gl = this.gl;
    for (const z of this.visibles) {
      const [desde, n] = z.capas[c] || [0, 0];
      if (!n || z.d2 > hasta * hasta || (cerca && z.d2 <= cerca * cerca)) continue;
      gl.uniform4f(p.u('u_org'), z.ox - this.cam.x, -this.cam.y, z.oz - this.cam.z, z.escala);
      gl.bindBuffer(gl.ARRAY_BUFFER, z.vb); gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, z.ib); this.atributos(0);
      gl.drawElements(gl.TRIANGLES, n, gl.UNSIGNED_SHORT, desde * 2); this.triangulos += n / 3; this.llamadas++;
    }
  }

  luzFarol(x, z) {
    let m = 0;
    for (const f of this.faroles) { const d = Math.hypot(f[0] - x, f[1] - z); if (d < 11) { const q = 1 - d / 11; m = Math.max(m, q * Math.sqrt(q)); } }
    return m;
  }

  actor(a, amb) {
    const g = this.modelos.get(a.modelo), gl = this.gl;
    if (!g) return;
    const x = a.x - this.cam.x, y = (a.y || 0) - this.cam.y, z = a.z - this.cam.z, k = a.k || 1;
    const c = -Math.cos(a.rumbo || 0) * k, s = Math.sin(a.rumbo || 0) * k, n = Math.max(1, (g.m.huesos || []).length);
    const h = new Float32Array(n * 12), t = new Float32Array(n * 4).fill(1);
    for (let i = 0; i < n; i++) {
      h.set([c, 0, s, x, 0, k, 0, y, -s, 0, c, z], i * 12); t[i * 4 + 3] = 0;
      if (a.huesos) a.huesos(h, i * 12, i);
    }
    if (a.tinte !== undefined && n > 1) t.set([(a.tinte >> 16 & 255) / 255, (a.tinte >> 8 & 255) / 255, (a.tinte & 255) / 255, 0], 4);
    if (a.coche && n > 5) { t.set([1.15, 1.1, 0.95, amb.noche], 16); t.set([0.75 + 0.33 * amb.noche, 0.6, 0.6, amb.noche * 0.55], 20); }
    const f = this.luzFarol(a.x, a.z) * amb.noche, luz = [amb.luz[0] + 0.85 * f, amb.luz[1] + 0.64 * f, amb.luz[2] + 0.34 * f];
    gl.bindTexture(gl.TEXTURE_2D, g.textura); gl.bindBuffer(gl.ARRAY_BUFFER, g.vb); gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, g.ib); this.atributos(g.m.v);
    for (const [p, capas] of [[this.p.actor, [CAPA.SOLIDO, CAPA.SUELO]], [this.p.actorHueco, [CAPA.RECORTE]]]) {
      const usar = capas.filter((q) => (g.m.capas[q] || [0, 0])[1]);
      if (!usar.length) continue;
      this.comunes(p, amb);
      gl.uniform3fv(p.u('u_luz'), luz); gl.uniform1f(p.u('u_esc'), g.m.escala); gl.uniform4fv(p.u('u_h[0]'), h); gl.uniform4fv(p.u('u_t[0]'), t);
      if (p === this.p.actorHueco) gl.disable(gl.CULL_FACE);
      for (const q of usar) { gl.drawElements(gl.TRIANGLES, g.m.capas[q][1], gl.UNSIGNED_SHORT, g.m.i + g.m.capas[q][0] * 2); this.triangulos += g.m.capas[q][1] / 3; this.llamadas++; }
      gl.enable(gl.CULL_FACE);
    }
  }

  // ── Cuadros sueltos: cielo, sombras, luces ────────────────────────────────
  /** Rectángulo de la celda (hoja, columna, fila) del atlas de 2048x1024. */
  celda(i) {
    const h = i >> 4, x = ((h % 4) * 4 + (i & 3)) * 128 + 0.5, y = ((h >> 2) * 4 + ((i & 15) >> 2)) * 128 + 0.5;
    this.uv = [x / 2048, y / 1024, (x + 127) / 2048, (y + 127) / 1024];
  }

  cuad(q, rgba) {
    const [u0, v0, u1, v1] = this.uv, uv = [[u0, v1], [u1, v1], [u1, v0], [u0, v0]];
    for (const i of [0, 1, 2, 0, 2, 3]) this.v.push(...q[i], ...uv[i], ...rgba);
  }

  piso(x, y, z, l, a, r, rgba) {
    const fx = Math.sin(r), fz = -Math.cos(r), rx = -fz, rz = fx;
    this.cuad([[x - fx * l - rx * a, y, z - fz * l - rz * a], [x - fx * l + rx * a, y, z - fz * l + rz * a], [x + fx * l + rx * a, y, z + fz * l + rz * a], [x + fx * l - rx * a, y, z + fz * l - rz * a]], rgba);
  }

  cartel(x, y, z, r, rgba) {
    const [a, b, c] = this.der.map((v) => v * r), [d, e, f] = this.arr.map((v) => v * r);
    this.cuad([[x - a - d, y - b - e, z - c - f], [x + a - d, y + b - e, z + c - f], [x + a + d, y + b + e, z + c + f], [x - a + d, y - b + e, z - c + f]], rgba);
  }

  emitir() {
    const gl = this.gl;
    if (!this.v.length) return;
    gl.bindBuffer(gl.ARRAY_BUFFER, this.suelto); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(this.v), gl.DYNAMIC_DRAW);
    gl.vertexAttribPointer(0, 3, gl.FLOAT, false, 36, 0); gl.vertexAttribPointer(1, 2, gl.FLOAT, false, 36, 12); gl.vertexAttribPointer(2, 4, gl.FLOAT, false, 36, 20);
    gl.drawArrays(gl.TRIANGLES, 0, this.v.length / 9); this.v = []; this.llamadas++;
  }

  cielo(amb) {
    const gl = this.gl, L = 20, P = 2 * Math.PI / L, anillos = [-1.5, -0.02, 0.10, 0.26, 0.55, 0.95, 1.5707];
    const en = (a, e) => [Math.sin(a) * Math.cos(e), Math.sin(e), -Math.cos(a) * Math.cos(e)];
    const color = (e) => { const f = Math.max(0, Math.sin(e)) ** 0.55; return [0, 1, 2].map((i) => mezclar(amb.horizonte[i], amb.cenit[i], f)).concat(1); };
    gl.depthMask(false); gl.useProgram(this.p.cielo.id); gl.uniformMatrix4fv(this.p.cielo.u('u_vp'), false, this.vp);
    this.v = [];
    for (let k = 0; k < anillos.length - 1; k++) for (let i = 0; i < L; i++) {
      const e0 = anillos[k], e1 = anillos[k + 1], c0 = color(e0), c1 = color(e1), a = i * P, b = (i + 1) * P;
      for (const [q, e, c] of [[a, e0, c0], [b, e0, c0], [b, e1, c1], [a, e0, c0], [b, e1, c1], [a, e1, c1]]) this.v.push(...en(q, e), 0, 0, ...c);
    }
    this.emitir();
    const usar = (p) => { gl.useProgram(p.id); gl.uniformMatrix4fv(p.u('u_vp'), false, this.vp); gl.uniform1i(p.u('u_tex'), 0); };
    usar(this.p.astros);
    gl.enable(gl.BLEND); gl.blendFunc(gl.SRC_ALPHA, gl.ONE); gl.bindTexture(gl.TEXTURE_2D, this.atlas);
    this.astros(amb); this.emitir();
    gl.blendFunc(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA);
    if (this.texCielo) {
      usar(this.p.franja); gl.uniform1f(this.p.franja.u('u_noche'), amb.noche);
      gl.bindTexture(gl.TEXTURE_2D, this.texCielo);
      const c = [...amb.lejos, 1];
      for (let i = 0; i < L; i++) {
        const a = i * P, b = (i + 1) * P, u = i / L, w = (i + 1) / L;
        for (const [q, e, s, t] of [[a, -0.045, u, 1], [b, -0.045, w, 1], [b, 0.46, w, 0], [a, -0.045, u, 1], [b, 0.46, w, 0], [a, 0.46, u, 0]]) this.v.push(...en(q, e), s, t, ...c);
      }
      this.emitir();
    }
    gl.disable(gl.BLEND);
  }

  astros(amb) {
    const h = amb.hora, sol = (h - 6) / 13 * Math.PI;
    this.v = []; this.celda(94);
    if (h >= 5.6 && h <= 19.4) {
      const alto = Math.sin(sol) * 0.95, y = Math.max(-0.05, alto);
      this.cartel(Math.cos(sol), y, 0.32, 0.17, [1, 0.90 - 0.25 * (1 - alto), 0.72 - 0.45 * Math.min(1, Math.max(0, 1 - alto)), 0.95]);
      this.cartel(Math.cos(sol), y, 0.32, 0.075, [1, 0.96, 0.85, 1]);
    }
    if (amb.noche < 0.4) return;
    const k = (amb.noche - 0.4) / 0.6, t = ((h + 6) % 24) / 13 * Math.PI, y = Math.max(0.1, Math.sin(t));
    this.cartel(Math.cos(t) * 0.9, y, -0.45, 0.10, [0.75, 0.82, 1, 0.8 * k]); this.cartel(Math.cos(t) * 0.9, y, -0.45, 0.05, [0.95, 0.97, 1, k]);
    this.celda(80);
    for (const [a, e, b] of this.estrellas) this.cartel(Math.sin(a) * Math.cos(e), Math.sin(e), -Math.cos(a) * Math.cos(e), 0.0022, [1, 1, 1, 0.55 * k * b]);
  }

  efectos(actores, amb) {
    const gl = this.gl, p = this.p.suelto, c = this.cam;
    gl.useProgram(p.id); gl.uniformMatrix4fv(p.u('u_vp'), false, this.vp); gl.uniform1i(p.u('u_tex'), 0); gl.bindTexture(gl.TEXTURE_2D, this.atlas);
    gl.enable(gl.BLEND); gl.enable(gl.POLYGON_OFFSET_FILL); gl.polygonOffset(-2, -6);
    this.v = []; this.celda(95);
    for (const a of actores) {
      const g = this.modelos.get(a.modelo), x = a.x - c.x, z = a.z - c.z;
      if (!g || a.sombra === false || Math.hypot(x, z) > this.lejosDetalle * 1.2) continue;
      if (a.coche) this.piso(x, (a.y || 0) + 0.025 - c.y, z, g.m.max[2] * 1.18, g.m.max[0] * 1.3, a.rumbo, [1, 1, 1, 0.62]);
      else this.piso(x, (a.y || 0) + 0.025 - c.y, z, 0.46, 0.46, a.rumbo, [1, 1, 1, 0.62]);
    }
    gl.blendFunc(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA); this.emitir();
    const n = amb.noche, hasta = this.lejosDetalle * 1.6;
    if (n > 0.05) {
      this.celda(94);
      for (const f of this.faroles) {
        const x = f[0] - c.x, z = f[1] - c.z, d = Math.hypot(x, z);
        if (d < hasta) this.piso(x, 0.16 - c.y, z, 4.6, 4.6, 0, [1, 0.74, 0.38, 0.34 * (1 - d / hasta) * n]);
      }
      for (const a of actores) {
        if (!a.coche) continue;
        const g = this.modelos.get(a.modelo), x = a.x - c.x, z = a.z - c.z, k = 1 - Math.hypot(x, z) / hasta;
        if (!g || k <= 0) continue;
        const fx = Math.sin(a.rumbo), fz = -Math.cos(a.rumbo), l = g.m.max[2], an = g.m.max[0] * 0.72;
        this.piso(x + fx * (l + 4.6), (a.y || 0) + 0.05 - c.y, z + fz * (l + 4.6), 5.2, 2.5, a.rumbo, [1, 0.92, 0.70, 0.42 * k * n]);
        for (const s of [-1, 1]) {
          this.cartel(x + fx * l - fz * an * s, (a.y || 0) + 0.65 - c.y, z + fz * l + fx * an * s, 0.34, [1, 0.95, 0.78, 0.8 * k * n]);
          this.cartel(x - fx * l - fz * an * s, (a.y || 0) + 0.75 - c.y, z - fz * l + fx * an * s, 0.3, [1, 0.12, 0.08, 0.45 * k * n]);
        }
      }
      gl.blendFunc(gl.SRC_ALPHA, gl.ONE); this.emitir();
    }
    gl.disable(gl.POLYGON_OFFSET_FILL);
    if (n > 0.05) {
      const m = this.p.halo;
      gl.blendFunc(gl.ONE, gl.ONE); this.comunes(m, amb);
      gl.uniform3f(m.u('u_luz'), 0.95 * n, 0.72 * n, 0.40 * n); gl.uniform3f(m.u('u_farol'), 0, 0, 0); gl.uniform2f(m.u('u_tiempo'), 0, 0);
      this.capa(m, CAPA.LUZ, this.lejosDetalle * 2);
    }
    gl.disable(gl.BLEND); gl.depthMask(true); gl.enable(gl.CULL_FACE);
  }
}
