// El pincel de los interiores: pone cuadros y paños en una Malla de p3d.mjs con el recorte de la textura de interiores, el color ya
// multiplicado por la luz de ese vértice, la luz de ventana en el alfa y la marca con su normal en `w` (x-vertices de esquema.json).
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { Malla, color, cruz, resta, norma } from '../p3d.mjs';

export const AQUI = path.dirname(fileURLToPath(import.meta.url));
export const MATERIALES = JSON.parse(fs.readFileSync(path.join(AQUI, 'materiales.json'), 'utf8'));
const ARTE = MATERIALES.artes[MATERIALES.arte];
export const HOJA = JSON.parse(fs.readFileSync(path.join(AQUI, ARTE.celdas), 'utf8'));
export const TEXTURAS = MATERIALES.texturas.map((t) => (t === '@arte' ? ARTE.archivo : t));
/** Capas de la textura 2: sólido y recortado. */
export const SOLIDO = 8, RECORTE = 9;
export const MARCA = { NORMAL: 0, VENTANA: 1, ENCENDIDO: 2, VAIVEN: 3 };

const sg = (v) => (v < 0 ? -1 : 1);
/** La cuenta de Normal3d.pegar. */
export function pegar(x, y, z) {
  const l = Math.abs(x) + Math.abs(y) + Math.abs(z) || 1; let a = x / l, b = z / l;
  if (y < 0) { const t = a; a = (1 - Math.abs(b)) * sg(t); b = (1 - Math.abs(t)) * sg(b); }
  return Math.round(a * 31) + 31 + (Math.round(b * 31) + 31) * 64;
}
export const material = (m) => { const q = typeof m === 'string' ? MATERIALES.materiales[m] : m; if (!q) throw new Error(`Material desconocido: ${m}`); return q; };
const unico = (l) => [...new Set(l.map((v) => Math.round(v * 1000) / 1000))].sort((a, b) => a - b);

/** Parte [0, total] en las líneas obligadas y, entre ellas, en pedazos de [paso] o menos. */
export function partir(total, obligadas, paso) {
  const l = unico([0, total, ...obligadas.filter((v) => v > 0.02 && v < total - 0.02)]), s = [];
  for (let i = 0; i + 1 < l.length; i++) { const n = Math.max(1, Math.ceil((l[i + 1] - l[i]) / paso - 0.05)); for (let k = 0; k < n; k++) s.push(l[i] + (l[i + 1] - l[i]) * k / n); }
  s.push(total); return s;
}

export class Lienzo {
  /** [luz] = (punto, normal) → [lámparas 0..1.2, ventana 0..1]. */
  constructor(luz = () => [1, 0], escala = 0.01, kit = false) {
    this.kit = kit; // en un kit `w` es solo la marca: la normal la calcula PaqueteP3d.modelo
    this.malla = new Malla(escala); this.malla.capas = Array.from({ length: 12 }, () => []); this.luz = luz;
  }
  get triangulos() { return this.malla.triangulos; }

  /** Coloca lo que dibuje [fn] en (x, y, z) con su frente (+z) mirando a [rumbo], igual que Malla3d.modelo. */
  en(x, y, z, rumbo, fn) {
    const c = -Math.cos(rumbo), s = Math.sin(rumbo);
    this.malla.pila.push((p) => [x + p[0] * c + p[2] * s, y + p[1], z - p[0] * s + p[2] * c]);
    fn(this); this.malla.pila.pop(); return this;
  }

  /**
   * Polígono convexo visto de frente. [uvs] en fracción del recorte. o: { celda, tinte, tintes (uno por vértice), marca, recorte, n (normal
   * obligada), L, V (luz fija), k (factor), luz (otra función), dobleCara }
   */
  poli(puntos, uvs, o = {}) {
    const P = puntos.map((p) => this.malla._t(p)), r = HOJA.celdas[o.celda ?? 'liso_n']; if (!r) throw new Error(`Recorte desconocido: ${o.celda}`);
    let n = null; for (let i = 2; i < P.length && !n; i++) { const c = cruz(resta(P[i - 1], P[0]), resta(P[i], P[0])); if (Math.hypot(...c) > 1e-9) n = norma(c); } if (!n) return;
    const no = o.n ?? n, w = (o.marca ?? 0) | (this.kit ? 0 : pegar(...no) << 3), e = 0.5, id = P.map((p, i) => {
      const [L, V] = o.L !== undefined ? [o.L, o.V ?? 0] : (o.luz ?? this.luz)(p, no), t = color(o.tintes ? o.tintes[i] : o.tinte), k = L * (o.k ?? 1), f = (x) => Math.max(0, Math.min(255, Math.round(x * k)));
      return this.malla._vert(p, w, (r[0] + e + uvs[i][0] * (r[2] - 2 * e)) / HOJA.ancho, (r[1] + e + uvs[i][1] * (r[3] - 2 * e)) / HOJA.alto, f(t[0]), f(t[1]), f(t[2]), Math.max(0, Math.min(255, Math.round((o.V ?? V) * 255))));
    });
    const capa = this.malla.capas[o.capa ?? (o.recorte ? RECORTE : SOLIDO)];
    for (let i = 2; i < id.length; i++) { capa.push(id[0], id[i - 1], id[i]); if (o.dobleCara) capa.push(id[0], id[i], id[i - 1]); }
  }
  /** p0 abajo-izquierda, p1 abajo-derecha, p2 arriba-derecha, p3 arriba-izquierda; uv = [x0, y0, x1, y1]. */
  quad(p0, p1, p2, p3, o = {}) { const [a, b, c, d] = o.uv ?? [0, 0, 1, 1]; this.poli([p0, p1, p2, p3], [[a, d], [c, d], [c, b], [a, b]], o); }

  /** Cuadro plano de frente a +z, con centro en (x, y). Para pegar cosas en un muro. */
  placa(x, y, z, w, h, o = {}) { this.quad([x - w / 2, y - h / 2, z], [x + w / 2, y - h / 2, z], [x + w / 2, y + h / 2, z], [x - w / 2, y + h / 2, z], o); }

  /** Caja con centro en (x, z) y base en y. caras: { frente, atras, izq, der, arriba, abajo }; null = no se dibuja. `abajo` hay que pedirla. */
  caja(x, y, z, sx, sy, sz, o = {}) {
    const a = x - sx / 2, b = x + sx / 2, c = z - sz / 2, d = z + sz / 2, e = y, f = y + sy, C = o.caras ?? {};
    const cara = (n, ...p) => { if (C[n] === null) return; const k = { ...o, ...(C[n] ?? {}) }; delete k.caras; this.quad(...p, k); };
    cara('frente', [a, e, d], [b, e, d], [b, f, d], [a, f, d]); cara('atras', [b, e, c], [a, e, c], [a, f, c], [b, f, c]);
    cara('der', [b, e, d], [b, e, c], [b, f, c], [b, f, d]); cara('izq', [a, e, c], [a, e, d], [a, f, d], [a, f, c]);
    cara('arriba', [a, f, d], [b, f, d], [b, f, c], [a, f, c]); if (C.abajo) cara('abajo', [a, e, c], [b, e, c], [b, e, d], [a, e, d]);
  }

  /**
   * Paño plano de W × H desde la esquina [o] (abajo a la izquierda, visto de frente), con U a la derecha y V hacia arriba. Se parte donde
   * cambia la luz y donde la textura vuelve a empezar, porque un recorte no puede repetirse solo.
   * q: { mat, huecos: [[x0, y0, x1, y1]], cu, cv (cortes obligados), paso, pasoV, orilla (corte junto a las orillas), du, dv (corrimiento de la
   * textura), dentro: (x, y) => bool, tinte, extra (opciones de poli) }
   */
  pano(o, U, V, W, H, q = {}) {
    const m = material(q.mat), mu = m.metros, mv = m.alto ? H : m.metros, du = q.du ?? 0, dv = q.dv ?? 0, h = q.huecos ?? [], orilla = q.orilla ?? 0.35, cu = [...(q.cu ?? [])], cv = [...(q.cv ?? [])];
    for (const [a, b, c, d] of h) { cu.push(a, c); cv.push(b, d); }
    for (let k = Math.floor(du / mu) + 1; k * mu - du < W; k++) cu.push(k * mu - du);
    if (!m.alto) for (let k = Math.floor(dv / mv) + 1; k * mv - dv < H; k++) cv.push(k * mv - dv);
    if (m.raya && !q.sinRaya) cv.push(m.raya); if (m.raya_arriba) cv.push(m.raya_arriba);
    if (orilla && W > orilla * 3) cu.push(orilla, W - orilla); if (orilla && H > orilla * 3 && !q.sinOrillaV) cv.push(orilla, H - orilla);
    const X = partir(W, cu, q.paso ?? 1.6), Y = partir(H, cv, q.pasoV ?? q.paso ?? 1.6), P = (x, y) => [0, 1, 2].map((i) => o[i] + U[i] * x + V[i] * y), base = color(q.tinte ?? m.tinte);
    for (let j = 0; j + 1 < Y.length; j++) for (let i = 0; i + 1 < X.length; i++) {
      const a = X[i], b = X[i + 1], c = Y[j], d = Y[j + 1], mx = (a + b) / 2, my = (c + d) / 2;
      if (d - c < 1e-4 || b - a < 1e-4 || h.some((r) => mx > r[0] && mx < r[2] && my > r[1] && my < r[3]) || (q.dentro && !q.dentro(mx, my))) continue;
      const u0 = Math.floor((mx + du) / mu) * mu, v0 = m.alto ? 0 : Math.floor((my + dv) / mv) * mv, tinte = !q.tinte && m.abajo && my < m.raya ? m.abajo : !q.tinte && m.arriba && my > m.raya_arriba ? m.arriba : base;
      this.quad(P(a, c), P(b, c), P(b, d), P(a, d), { celda: m.celda, tinte, ...(q.extra ?? {}), uv: [(a + du - u0) / mu, 1 - (d + dv - v0) / mv, (b + du - u0) / mu, 1 - (c + dv - v0) / mv] });
    }
  }

  /** Renglón de letras recortadas, centrado en (x, y) y de frente a +z. [alto] = metros de la letra. Devuelve su ancho. */
  texto(t, x, y, z, alto, o = {}) {
    const [cx, cy] = HOJA.celdas.letras, paso = alto * 0.53, w = paso * t.length; let px = x - w / 2;
    for (const c of t.toUpperCase()) {
      const i = HOJA.letras.indexOf(c);
      if (i >= 0) { const r = [cx + (i % 16) * 32, cy + (i >> 4) * 64, 32, 64], f = HOJA.celdas.letras, uv = [(r[0] - f[0]) / f[2], (r[1] - f[1]) / f[3], (r[0] + 32 - f[0]) / f[2], (r[1] + 64 - f[1]) / f[3]]; this.quad([px, y - alto / 2, z], [px + alto / 2, y - alto / 2, z], [px + alto / 2, y + alto / 2, z], [px, y + alto / 2, z], { celda: 'letras', recorte: true, tinte: '#ffffff', ...o, uv }); }
      px += paso;
    }
    return w;
  }
}
