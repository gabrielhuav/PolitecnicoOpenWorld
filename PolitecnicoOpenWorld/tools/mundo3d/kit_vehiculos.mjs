// Vehículos del kit 3D estilo PS1. Frente = +z, ruedas en y = 0, centrados en x/z, medidas reales en metros.
// Aquí vive también `Pieza`, el armador de caras con luz suavizada que comparte kit_objetos.mjs.
import { Malla, CAPA, luzCara, norma, resta, cruz, punto } from './p3d.mjs';

/** Huesos de los vehículos: el juego los reconoce por este número en `w`. */
export const H = { FIJO: 0, PINTURA: 1, EJE_D: 2, EJE_T: 3, FAROS: 4, CALAVERAS: 5, ROJA: 6, AZUL: 7 };
const PLANAS = new Set(['liso', 'negro']);
const mezcla = (a, b, t) => a.map((x, i) => x + ((b[i] ?? x) - x) * t);
const lejos = (a, b) => Math.hypot(a[0] - b[0], a[1] - b[1], a[2] - b[2]);

/** Luz simétrica para lo que gira en el juego: el horneado no puede delatar hacia dónde apunta el coche. */
export function luzMovil(n) {
  const lado = 1 - Math.abs(n[1]);
  return 0.66 + 0.34 * Math.max(0, n[1]) - 0.2 * Math.max(0, -n[1]) + lado * (0.09 * Math.abs(n[0]) + 0.05 * Math.max(0, n[2]));
}

/** Junta caras y al cerrar reparte la luz por vértice: con pocos triángulos las láminas se ven curvas. */
export class Pieza {
  constructor(escalaM, { luz = luzCara, angulo = 50 } = {}) {
    this.m = new Malla(escalaM); this.luz = luz; this.corte = Math.cos(angulo * Math.PI / 180); this.caras = []; this.par = 0;
  }
  con(t, fn) { this.m.con(t, () => fn(this)); return this; }
  /** Hace `fn` dos veces, la segunda reflejada en x (con las caras volteadas para que sigan mirando hacia afuera). */
  espejo(fn) {
    fn(this, 1);
    this.m.pila.push((p) => [-p[0], p[1], p[2]]); this.par ^= 1;
    fn(this, -1);
    this.m.pila.pop(); this.par ^= 1;
    return this;
  }
  /** Enteros de la malla. El empujoncito deja siempre del mismo lado los empates: el mismo punto calculado por dos caminos no abre rendija. */
  _rejilla(p) { const e = this.m.escala; return p.map((x) => Math.sign(x) * Math.round(Math.abs(x) / e + 1e-4) + 0); }
  /** Polígono antihorario visto de frente. Un 4º número en el punto es su factor de sombra. o.uv: pares o función del punto. */
  cara(pts, o = {}) {
    const uv = typeof o.uv === 'function' ? pts.map((p) => o.uv(p)) : o.uv ?? pts.map(() => [0.5, 0.5]);
    const V = pts.map((p, i) => { const t = this.m._t(p); return { p: t, r: this._rejilla(t), uv: uv[i], ao: (p[3] ?? 1) * (Array.isArray(o.ao) ? o.ao[i] : o.ao ?? 1) }; });
    if (this.par) V.reverse();
    const n = [0, 0, 0];
    for (let i = 0; i < V.length; i++) { const a = V[i].p, b = V[(i + 1) % V.length].p; n[0] += (a[1] - b[1]) * (a[2] + b[2]); n[1] += (a[2] - b[2]) * (a[0] + b[0]); n[2] += (a[0] - b[0]) * (a[1] + b[1]); }
    if (Math.hypot(...n) < 1e-8) return this;
    this.caras.push({ V, o, n, u: norma(n) });
    return this;
  }
  /** Cuadro: abajo-izq, abajo-der, arriba-der, arriba-izq. o.uv puede ser [x0,y0,x1,y1] en fracción de celda. */
  quad(a, b, c, d, o = {}) {
    let uv = o.uv;
    if (typeof uv !== 'function') {
      if (!uv && PLANAS.has(o.celda ?? 'liso')) uv = undefined;
      else if (!Array.isArray(uv?.[0])) { const [x0, y0, x1, y1] = uv ?? [0, 0, 1, 1]; uv = [[x0, y1], [x1, y1], [x1, y0], [x0, y0]]; }
    }
    return this.cara([a, b, c, d], { ...o, uv });
  }
  /**
   * Cose dos líneas (abajo y arriba, de izquierda a derecha vistas de frente) con el mínimo de triángulos. Avanza por la diagonal
   * más corta; si así alguna cara queda volteada (pasa en los arcos de las ruedas) busca la mejor costura completa.
   */
  coser(A, B, o = {}) {
    const N = A.length - 1, M = B.length - 1, q = [...A, ...[...B].reverse()], R = [0, 0, 0];
    q.forEach((a, i) => { const b = q[(i + 1) % q.length]; R[0] += (a[1] - b[1]) * (a[2] + b[2]); R[1] += (a[2] - b[2]) * (a[0] + b[0]); R[2] += (a[0] - b[0]) * (a[1] + b[1]); });
    const r = norma(R), mal = (a, b, c) => { const d = punto(cruz(resta(b, a), resta(c, a)), r); return d < -1e-5 ? 10 - d : 0; };
    let T = [], i = 0, j = 0;
    while (i < N || j < M) {
      const av = i === N ? false : j === M ? true : lejos(A[i + 1], B[j]) <= lejos(A[i], B[j + 1]);
      T.push([A[i], av ? A[i + 1] : B[j + 1], B[j]]); if (av) i++; else j++;
    }
    if (T.some((t) => mal(...t))) {
      const c = Array.from({ length: N + 1 }, () => Array(M + 1).fill(Infinity)), de = c.map((f) => [...f]); c[0][0] = 0;
      for (i = 0; i <= N; i++) for (j = 0; j <= M; j++) for (const d of [1, 0]) {
        if (d ? !i : !j) continue;
        const v = c[i - d][j - 1 + d] + lejos(A[i], B[j]) + (d ? mal(A[i - 1], A[i], B[j]) : mal(A[i], B[j], B[j - 1])); if (v < c[i][j]) { c[i][j] = v; de[i][j] = d; }
      }
      for (T = [], i = N, j = M; i || j;) if (de[i][j]) { T.unshift([A[i - 1], A[i], B[j]]); i--; } else { T.unshift([A[i], B[j], B[j - 1]]); j--; }
    }
    for (const t of T) this.cara(t, o);
    return this;
  }
  /** Caja con (x, z) al centro y base en y. o.caras = { frente|atras|izq|der|arriba|abajo: opciones | null }. */
  caja(x, y, z, sx, sy, sz, o = {}) {
    const a = x - sx / 2, b = x + sx / 2, c = z - sz / 2, d = z + sz / 2, e = y, f = y + sy, C = o.caras ?? {};
    const L = (n, ...p) => { if (C[n] === null) return; const k = { ...o, ...(C[n] ?? {}) }; delete k.caras; this.quad(...p, k); };
    L('frente', [a, e, d], [b, e, d], [b, f, d], [a, f, d]);
    L('atras', [b, e, c], [a, e, c], [a, f, c], [b, f, c]);
    L('der', [b, e, d], [b, e, c], [b, f, c], [b, f, d]);
    L('izq', [a, e, c], [a, e, d], [a, f, d], [a, f, c]);
    L('arriba', [a, f, d], [b, f, d], [b, f, c], [a, f, c]);
    if (C.abajo) L('abajo', [a, e, c], [b, e, c], [b, e, d], [a, e, d]);
    return this;
  }
  /** Tronco de cono vertical (r1 = 0: cono). o.tapa = opciones de la tapa o false. o.base = true u opciones: cierra por abajo. */
  cilindro(x, y, z, r0, r1, alto, lados = 8, o = {}) {
    const P = (i, r, h) => { const t = ((i + (o.giro ?? 0)) / lados) * 2 * Math.PI; return [x + Math.sin(t) * r, y + h, z + Math.cos(t) * r]; };
    const flat = PLANAS.has(o.celda ?? 'liso'), [u0, v0, u1, v1] = Array.isArray(o.uv) ? o.uv : [0, 0, 1, 1];
    for (let i = 0; i < lados; i++) {
      const [a, b] = o.us?.[i] ?? [u0 + (u1 - u0) * (i / lados), u0 + (u1 - u0) * ((i + 1) / lados)];
      if (r1 > 1e-4) this.cara([P(i, r0, 0), P(i + 1, r0, 0), P(i + 1, r1, alto), P(i, r1, alto)], { ...o, uv: flat ? undefined : [[a, v1], [b, v1], [b, v0], [a, v0]] });
      else this.cara([P(i, r0, 0), P(i + 1, r0, 0), [x, y + alto, z]], { ...o, uv: flat ? undefined : [[a, v1], [b, v1], [(a + b) / 2, v0]] });
    }
    const T = o.tapa;
    if (T !== false && r1 > 1e-4) {
      const k = { ...o, ...(T ?? {}) }, pl = PLANAS.has(k.celda ?? 'liso');
      const pts = Array.from({ length: lados }, (_, i) => P(i, r1, alto));
      this.cara(pts, { ...k, uv: pl ? undefined : pts.map((_, i) => { const t = (i / lados) * 2 * Math.PI; return [0.5 + Math.sin(t) * 0.48, 0.5 + Math.cos(t) * 0.48]; }) });
    }
    if (o.base) this.cara(Array.from({ length: lados }, (_, i) => P(lados - i, r0, 0)), { color: o.color, ...(o.base === true ? {} : o.base), celda: 'liso', uv: undefined });
    return this;
  }
  /** Tubo recto entre dos puntos con sección regular (3 lados = 6 triángulos). */
  tubo(a, b, r, lados = 4, o = {}) {
    const d = norma(resta(b, a)), e = norma(cruz(d, Math.abs(d[1]) > 0.9 ? [1, 0, 0] : [0, 1, 0])), f = cruz(e, d), r2 = o.r2 ?? r;
    const P = (c, i, q) => { const t = ((i + (o.giro ?? 0.5)) / lados) * 2 * Math.PI, x = Math.cos(t) * q, y = Math.sin(t) * q; return [c[0] + e[0] * x + f[0] * y, c[1] + e[1] * x + f[1] * y, c[2] + e[2] * x + f[2] * y]; };
    for (let i = 0; i < lados; i++) this.quad(P(a, i + 1, r), P(a, i, r), P(b, i, r2), P(b, i + 1, r2), o);
    if (o.puntas) { this.cara(Array.from({ length: lados }, (_, i) => P(b, lados - i, r2)), o); this.cara(Array.from({ length: lados }, (_, i) => P(a, i, r)), o); }
    return this;
  }
  /** Disco vertical u horizontal: normal = 'x' | 'y' | 'z'. o.uvc = [centro u, centro v, radio] dentro de la celda. */
  disco(x, y, z, r, lados = 8, eje = 'z', o = {}) {
    const pts = [], uv = [];
    for (let i = 0; i < lados; i++) {
      const t = ((i + (o.giro ?? 0)) / lados) * 2 * Math.PI, c = Math.cos(t), s = Math.sin(t);
      pts.push(eje === 'z' ? [x + c * r, y + s * r, z] : eje === 'x' ? [x, y + s * r, z - c * r] : [x + c * r, y, z - s * r]);
      const [ux, uy, ur] = o.uvc ?? [0.5, 0.5, 0.49]; uv.push([ux + c * ur, uy - s * ur]);
    }
    if (o.voltear) { pts.reverse(); uv.reverse(); }
    return this.cara(pts, { ...o, uv: PLANAS.has(o.celda ?? 'liso') ? undefined : uv });
  }

  _partir(V, n, o) {
    const N = V.length;
    if (N === 3) return [[0, 1, 2]];
    if (N === 4) return (o.diag ?? (lejos(V[0].p, V[2].p) <= lejos(V[1].p, V[3].p) + 1e-6 ? 0 : 1)) === 0 ? [[0, 1, 2], [0, 2, 3]] : [[0, 1, 3], [1, 2, 3]];
    // Recorte de orejas: siempre la oreja más chica en diagonal, para no dejar astillas.
    const k = Math.abs(n[0]) > Math.abs(n[1]) && Math.abs(n[0]) > Math.abs(n[2]) ? 0 : Math.abs(n[1]) > Math.abs(n[2]) ? 1 : 2, s = Math.sign(n[k]);
    const D = V.map(({ p }) => k === 0 ? [p[1] * s, p[2]] : k === 1 ? [p[2] * s, p[0]] : [p[0] * s, p[1]]);
    const area = (a, b, c) => (D[b][0] - D[a][0]) * (D[c][1] - D[a][1]) - (D[c][0] - D[a][0]) * (D[b][1] - D[a][1]);
    const id = V.map((_, i) => i), T = [];
    while (id.length > 3) {
      let mejor = -1, md = Infinity;
      for (let i = 0; i < id.length; i++) {
        const a = id[(i + id.length - 1) % id.length], b = id[i], c = id[(i + 1) % id.length];
        if (area(a, b, c) <= 1e-10) continue;
        if (id.some((q) => q !== a && q !== b && q !== c && area(a, b, q) >= -1e-10 && area(b, c, q) >= -1e-10 && area(c, a, q) >= -1e-10)) continue;
        const d = lejos(V[a].p, V[c].p); if (d < md) { md = d; mejor = i; }
      }
      if (mejor < 0) mejor = 0;
      T.push([id[(mejor + id.length - 1) % id.length], id[mejor], id[(mejor + 1) % id.length]]); id.splice(mejor, 1);
    }
    T.push(id); return T;
  }
  /**
   * Levanta cada calca (o.calca = metros libres) por delante de la lámina que cubre. Un paño se parte en diagonal y se abomba
   * fuera de sus líneas guía: sin esto la calca se hunde a pedazos o parpadea. Van de la más grande a la más chica, así la chica
   * siempre queda encima (calavera sobre franja, manija sobre puerta); o.nivel la adelanta (la placa sobre la junta). Tope de 25 mm para que nada quede flotando.
   */
  asentar() {
    const planos = (c) => this._partir(c.V, c.n, c.o).map((t) => t.map((i) => c.V[i].p)).map((p) => ({ p, n: norma(cruz(resta(p[1], p[0]), resta(p[2], p[0]))) })), T = this.caras.map(planos);
    const puestas = new Set(), area = (k) => Math.hypot(...this.caras[k].n), orden = this.caras.map((_, k) => k).filter((k) => this.caras[k].o.calca).sort((a, b) => (this.caras[a].o.nivel ?? 0) - (this.caras[b].o.nivel ?? 0) || area(b) - area(a) || a - b);
    orden.forEach((k) => {
      const c = this.caras[k], libre = c.o.calca; puestas.add(k);
      const u = c.u, e = norma(cruz(u, Math.abs(u[1]) > 0.9 ? [1, 0, 0] : [0, 1, 0])), f = cruz(u, e), D = (p) => [punto(p, e), punto(p, f)], gira = (a, b, q) => (b[0] - a[0]) * (q[1] - a[1]) - (b[1] - a[1]) * (q[0] - a[0]);
      const altura = (t, [x, y]) => (punto(t.n, t.p[0]) - punto(t.n, e.map((v, i) => v * x + f[i] * y))) / punto(t.n, u); let falta = 0;
      for (let j = 0; j < this.caras.length; j++) {
        if (j === k || punto(this.caras[j].u, u) < 0.9 || (this.caras[j].o.calca ? !puestas.has(j) : j > k)) continue;
        for (const A of T[j]) for (const B of T[k]) {
          let q = B.p.map(D); const t = A.p.map(D);
          for (let i = 0; i < 3 && q.length; i++) q = q.flatMap((r, m) => { const s = q[(m + 1) % q.length], a = gira(t[i], t[(i + 1) % 3], r), b = gira(t[i], t[(i + 1) % 3], s), z = []; if (a >= 0) z.push(r); if (a >= 0 !== b >= 0) { const h = a / (a - b); z.push([r[0] + (s[0] - r[0]) * h, r[1] + (s[1] - r[1]) * h]); } return z; });
          if (q.length < 3 || Math.abs(q.reduce((h, r, m) => { const s = q[(m + 1) % q.length]; return h + r[0] * s[1] - s[0] * r[1]; }, 0)) < 3e-4) continue;
          for (const r of q) { const h = altura(B, r) - altura(A, r); if (h > -0.04 && h < libre) falta = Math.max(falta, libre - h); }
        }
      }
      if (falta < 5e-4) return;
      const sube = Math.min(0.025, falta); for (const v of c.V) { v.p = v.p.map((x, i) => x + u[i] * sube); v.r = this._rejilla(v.p); }
      T[k] = planos(c); this.alzas?.push([sube, c.V[0].p, c.o.celda ?? 'liso']);
    });
  }
  /** Calcula normales por vértice y vuelca todo a la malla. */
  fin() {
    this.asentar();
    const e = this.m.escala, clave = (r, g) => `${r}|${g ?? ''}`, mapa = new Map();
    for (const c of this.caras) for (const v of c.V) { const k = clave(v.r, c.o.grupo); (mapa.get(k) ?? mapa.set(k, []).get(k)).push(c); }
    for (const c of this.caras) {
      const o = c.o, f = c.V.map((v) => {
        if (o.sombra !== undefined) return o.sombra * v.ao;
        let n = c.u;
        if (!o.plano) { n = [0, 0, 0]; for (const d of mapa.get(clave(v.r, o.grupo))) if (!d.o.plano && punto(d.u, c.u) > this.corte) for (let k = 0; k < 3; k++) n[k] += d.n[k]; n = norma(n); }
        return this.luz(n) * v.ao;
      });
      for (const t of this._partir(c.V, c.n, o)) this.m.tri(...t.map((i) => c.V[i].r.map((x) => x * e)), t.map((i) => c.V[i].uv), { celda: o.celda, color: o.color, capa: o.capa, w: o.w, luz: o.luz, dobleCara: o.dobleCara, sombra: 1, ao: t.map((i) => f[i]) });
    }
    this.caras = [];
    return this.m;
  }
}

// ── Piezas de coche ──────────────────────────────────────────────────────────
export const PINT = [246, 246, 244], GOMA = [40, 40, 43], NEG = [34, 34, 37], CROMO = [212, 215, 219], VID = [235, 240, 245];
const AMBAR = [245, 150, 40], PLAST = [92, 94, 97], ACERO = [150, 153, 158];
// Recortes de las celdas de frente y cola: faro, calavera (ámbar hacia afuera), placa y defensas.
const FARO = { w: H.FAROS, celda: 'auto_frente', uv: [0.056, 0.17, 0.258, 0.372], color: [255, 255, 252], sombra: 1 };
const FARO_R = { w: H.FAROS, celda: 'auto_frente', uvc: [0.156, 0.27, 0.085], color: [255, 255, 252], sombra: 1 };
const CALA = { w: H.CALAVERAS, celda: 'auto_atras', uv: [0.02, 0.178, 0.29, 0.385], color: [255, 255, 255], sombra: 1 };
const ROJA = { w: H.CALAVERAS, celda: 'auto_atras', uv: [0.03, 0.19, 0.2, 0.28], color: [255, 255, 255], sombra: 1 };
const PLACA = { celda: 'auto_frente', uv: [0.346, 0.55, 0.654, 0.702], color: [255, 255, 255], sombra: 0.95, nivel: 1 };
const PARRILLA = { celda: 'auto_frente', uv: [0.285, 0.165, 0.715, 0.375], color: [235, 235, 235], sombra: 0.9 };
const VIDRIO = { celda: 'vidrio_auto', color: VID, grupo: 'vidrio' };
const c01 = (x) => Math.max(0, Math.min(1, x));

/** Punto de una línea (adelante -> atrás) a la altura z. */
export function enZ(linea, z) {
  for (let i = 0; i + 1 < linea.length; i++) { const a = linea[i], b = linea[i + 1]; if (z <= a[2] + 1e-9 && z >= b[2] - 1e-9 && a[2] - b[2] > 1e-9) return mezcla(a, b, (a[2] - z) / (a[2] - b[2])); }
  return z > linea[0][2] ? linea[0] : linea[linea.length - 1];
}
/** Mete los arcos de las salpicaderas en la línea baja del costado. */
export function conArcos(linea, ejes, ra, yc, { vuelo = 0, puntos = 5 } = {}) {
  const out = []; let i = 0;
  ejes.forEach((zc, e) => {
    const R = Array.isArray(ra) ? ra[e] : ra, Y = Array.isArray(yc) ? yc[e] : yc;
    while (i < linea.length && linea[i][2] > zc + R * 0.98) out.push(linea[i++]);
    while (i < linea.length && linea[i][2] > zc - R * 0.98) i++;
    const yb = enZ(linea, zc)[1], t0 = Math.asin(Math.max(-0.9, Math.min(0.9, (yb - Y) / R)));
    for (let k = 0; k < puntos; k++) {
      const t = t0 + (Math.PI - 2 * t0) * (k / (puntos - 1)), z = zc + R * Math.cos(t), p = enZ(linea, z), m = Math.sin(Math.PI * k / (puntos - 1));
      out.push([p[0] + vuelo * (0.4 + 0.6 * m), Y + R * Math.sin(t), z, p[3] ?? 1]);
    }
  });
  while (i < linea.length) out.push(linea[i++]);
  return out;
}
/** Rueda con el eje en x. x = cara de afuera; crece hacia adentro. La luz es pareja porque gira. */
export function rueda(P, { x, y, z, r, ancho, w, lados = 10, color, dentro = false }) {
  const A = (i, X) => { const t = (i / lados) * 2 * Math.PI; return [X, y + r * Math.sin(t), z - r * Math.cos(t)]; };
  for (let i = 0; i < lados; i++) P.quad(A(i, x), A(i, x - ancho), A(i + 1, x - ancho), A(i + 1, x), { w, color: GOMA, sombra: 0.72 });
  const pts = Array.from({ length: lados }, (_, i) => A(i, x)), uv = pts.map((_, i) => { const t = (i / lados) * 2 * Math.PI; return [0.5 + 0.48 * Math.cos(t), 0.5 - 0.48 * Math.sin(t)]; });
  P.cara(pts, { w, celda: 'llanta', uv, sombra: 0.95, color });
  if (dentro) P.cara(pts.map((p) => [x - ancho, p[1], p[2]]).reverse(), { w, celda: 'llanta', uv: [...uv].reverse(), sombra: 0.6, color });
}
/** Hueco oscuro de la salpicadera: un tapón apenas por dentro de la lámina, la llanta lo atraviesa. A lo largo sobra 8 cm para que tape también en diagonal
 * (`medio` = lo que sobra a media altura; casi 0 si la salpicadera es muy baja). */
export function hueco(P, x, zc, yc, ra, yb, medio = 0.08, punta = 0.08) {
  const pts = [], R = ra + 0.03, t0 = Math.asin(Math.max(-0.9, (yb - yc) / R));
  for (let k = 0; k < 5; k++) { const t = t0 + (Math.PI - 2 * t0) * (k / 4); pts.push([x, yc + R * Math.sin(t), zc - (R + (k % 4 ? medio : punta)) * Math.cos(t)]); }
  P.cara(pts, { color: [20, 20, 22], sombra: 0.8 });
}
/**
 * Bajos: faldones metidos con las puntas en rampa (rectos asoman como patines) y un piso casi negro a diez centímetros del suelo.
 * Ese piso es lo que se ve por debajo de las defensas: hace de sombra de contacto y el coche deja de flotar.
 */
export function panza(P, x, y0, y1, z0, z1) {
  const r = Math.min(0.55, (z0 - z1) * 0.13), a = x + 0.03, b = a * 0.72, c = z0 - 0.08, d = z1 + 0.08, e = 0.34;
  P.espejo(() => P.quad([x, y0, z0 - r], [x, y0, z1 + r], [x, y1, z1], [x, y1, z0], { color: [24, 24, 27], sombra: 0.8 }));
  P.cara([[-b, c], [b, c], [a, c - e], [a, d + e], [b, d], [-b, d], [-a, d + e], [-a, c - e]].map(([u, v]) => [u, 0.09, v]), { color: [30, 29, 29], sombra: 1 });
}
/** Lleva el punto en x hasta la lámina ya puesta: la junta sigue las facetas de verdad y no las líneas guía. */
function alRas(P, [x, y, z]) {
  const q = P.m._t([x, y, z]), s = Math.sign(q[0]) || 1; let m = -Infinity;
  for (const c of P.caras) if (!c.o.calca && c.u[0] * s > 0.3) for (const t of P._partir(c.V, c.n, c.o)) {
    const [a, b, d] = t.map((i) => c.V[i].p), D = (b[1] - a[1]) * (d[2] - a[2]) - (b[2] - a[2]) * (d[1] - a[1]); if (Math.abs(D) < 1e-7) continue;
    const u = ((q[1] - a[1]) * (d[2] - a[2]) - (q[2] - a[2]) * (d[1] - a[1])) / D, v = ((b[1] - a[1]) * (q[2] - a[2]) - (b[2] - a[2]) * (q[1] - a[1])) / D;
    if (u > -1e-4 && v > -1e-4 && u + v < 1.0002) { const X = s * (a[0] + (b[0] - a[0]) * u + (d[0] - a[0]) * v); if (Math.abs(X - x) < 0.08) m = Math.max(m, X); }
  }
  return m > 0 ? [m, y, z] : [x, y, z];
}
/** Línea oscura de puerta sobre el costado: baja por los puntos dados, `a` = ancho en z. */
export function junta(P, pts, a = 0.022, color = [38, 38, 42], sal = 0.008) {
  pts = pts.map((p) => alRas(P, p));
  for (let i = 0; i + 1 < pts.length; i++) { const p = pts[i], q = pts[i + 1]; P.quad([q[0] + sal, q[1], q[2] + a / 2], [q[0] + sal, q[1], q[2] - a / 2], [p[0] + sal, p[1], p[2] - a / 2], [p[0] + sal, p[1], p[2] + a / 2], { color, sombra: 0.8, calca: 0.005 }); }
}
/** Defensa envolvente: s = 1 frente, -1 cola. Planta [[x, z] de la mitad +x, del costado al centro]; repisa metida arriba. */
export function defensa(P, s, mitad, y0, y1, o = {}) {
  const pl = [...mitad.map(([x, z]) => [-x * s, z * s]), ...[...mitad].reverse().map(([x, z]) => [x * s, z * s])], n = pl.length, { centro, mete = 0.05, abajo, ...k } = o;
  const m = ([x, z]) => [x - Math.sign(x) * mete, y1 + 0.008, z - s * mete];
  for (let i = 0; i + 1 < n; i++) {
    const a = pl[i], b = pl[i + 1], c = i === (n >> 1) - 1;
    P.quad([a[0], y0, a[1], 0.86], [b[0], y0, b[1], 0.86], [b[0], y1, b[1]], [a[0], y1, a[1]], c && centro ? { ...k, ...centro } : k);
    if (mete) P.quad([a[0], y1, a[1]], [b[0], y1, b[1]], m(b), m(a), k);
  }
}
/** Espejo lateral: el cristal mira hacia atrás y la concha es una pirámide con la punta abajo al frente, cerrada por los dos lados. */
export function espejo(P, x, y, z, { an = 0.18, al = 0.13, fo = 0.13, w = 0, color = NEG } = {}) {
  const a = x + 0.02, b = a + an, p = [a + an * 0.42, y + 0.012, z + fo], k = { w, color };
  P.quad([b, y, z], [a, y, z], [a, y + al, z], [b, y + al, z], VIDRIO);
  P.cara([p, [b, y, z], [b, y + al, z]], k); P.cara([p, [b, y + al, z], [a, y + al, z]], k); P.cara([p, [a, y + al, z], [a, y, z]], k);
}
/** Cuadro mirando al frente (s = 1) o atrás (s = -1): (x0..x1), plano en z (zb abajo, zt arriba); zb1/zt1 = z del lado x1. */
export function lamina(P, s, x0, x1, y0, y1, zb, zt, o = {}) {
  o = { calca: 0.005, ...o };
  if (s > 0) P.quad([x0, y0, zb], [x1, y0, o.zb1 ?? zb], [x1, y1, o.zt1 ?? zt], [x0, y1, zt], o); else P.quad([x1, y0, o.zb1 ?? zb], [x0, y0, zb], [x0, y1, zt], [x1, y1, o.zt1 ?? zt], o);
}
/** Riel del toldo: dos caras en techito; la de abajo no se ve nunca. */
const riel = (P, x, y, z0, z1, a, o) => { P.quad([x + a, y - a, z0], [x + a, y - a, z1], [x, y + a * 0.6, z1], [x, y + a * 0.6, z0], o); P.quad([x - a, y - a, z1], [x - a, y - a, z0], [x, y + a * 0.6, z0], [x, y + a * 0.6, z1], o); };
/** Tapa oscura bajo el parabrisas: solo se ve desde el asiento, donde sin ella se vería la calle entre el cofre y el tablero. */
const guantera = (P, centro, lado, baja = 0.2, larga = 0.36) => { const [x, y, z] = lado, o = { color: [46, 46, 50] }; P.cara([[x, y - baja, z - larga], [-x, y - baja, z - larga], [-x, y, z]], o); P.cara([[x, y - baja, z - larga], [-x, y, z], centro], o); P.cara([[x, y - baja, z - larga], centro, [x, y, z]], o); };
const placa = (P, y, z, s, an = 0.32, al = 0.155) => lamina(P, s, -an / 2, an / 2, y, y + al, z, z, PLACA);

/**
 * Coche de tres líneas (bajo, quiebre, cintura) + cofre + cabina + cajuela. Todas las líneas van de adelante hacia atrás en el lado +x.
 * c.postes = [[zAbajo, zArriba], ...] cortes de la cabina; c.paneles = 'pvpvp' dice cuáles son poste y cuáles vidrio.
 * c.texFrente / c.texCola = [v arriba, v abajo] para vestir el frente o la cola con su celda, teñida de pintura.
 */
export function sedan(c) {
  const P = new Pieza(0.002, { luz: luzMovil, angulo: c.angulo ?? 46 });
  const zf = c.L / 2, [zd, zt] = c.ejes, rt = c.rt ?? c.r, ras = Array.isArray(c.ra) ? c.ra : [c.ra, c.ra], col = c.color ?? PINT, wp = c.fijo ? 0 : H.PINTURA;
  const yT = enZ(c.cintura, 0)[1] + 0.07, yB = enZ(c.bajo, 0)[1] - 0.02, uvL = (p) => [c01((zf - p[2]) / c.L), c01((yT - p[1]) / (yT - yB))];
  const pin = { w: wp, color: col, celda: 'pintura', uv: uvL }, pit = { w: wp, color: c.colorTecho ?? col }, pic = { w: wp, color: c.colorCofre ?? col };
  const bajo = conArcos(c.bajo, c.ejes, ras, [c.r, rt], { vuelo: c.vuelo ?? 0.012 }), n = c.postes.length - 1, pan = c.paneles ?? 'pvpvpvpvp';
  const iA = c.postes[0][0], iC = c.postes[n][0], antes = [...c.cintura.filter((p) => p[2] > iA + 0.02), enZ(c.cintura, iA)], despues = [enZ(c.cintura, iC), ...c.cintura.filter((p) => p[2] < iC - 0.02)];
  const cofre = c.cofre.map(([y, z]) => [0, y, z]), caj = (c.cajuela ?? []).map(([y, z]) => [0, y, z]), lomo = c.lomo.map(([y, z]) => [0, y, z]);
  P.espejo((_, lado) => {
    const uF = lado > 0 ? 1 : 0, uT = lado > 0 ? 0 : 1;
    P.coser(bajo, c.quiebre, { ...pin, color: c.colorBajo ?? col });
    P.coser(c.quiebre, c.cintura, { ...pin, color: c.colorAlto ?? col });
    P.coser(antes, cofre, pic);
    if (caj.length) P.coser(despues, caj, pic);
    c.ejes.forEach((z, i) => hueco(P, enZ(c.bajo, z)[0] - 0.02, z, i ? rt : c.r, ras[i], enZ(c.bajo, z)[1] - 0.03, c.medio));
    rueda(P, { x: c.xr, y: c.r, z: zd, r: c.r, ancho: c.ancho ?? 0.18, w: H.EJE_D, lados: c.lados ?? 10 });
    rueda(P, { x: c.xr + (c.xrt ?? 0), y: rt, z: zt, r: rt, ancho: c.anchoT ?? c.ancho ?? 0.18, w: H.EJE_T, lados: c.lados ?? 10 });
    // Costado de la cabina: postes de lámina y vidrios en el mismo plano. Los de en medio van un pelo bajo la cintura; los de las puntas
    // comparten punto exacto con cofre y cajuela, y así no queda rendija al pie del parabrisas ni del medallón vistos desde arriba.
    const ab = c.postes.map(([z], i) => { const p = enZ(c.cintura, z), m = i && i < n ? 1 : 0; return [p[0] - 0.004 * m, p[1] - 0.012 * m, z]; }), ar = c.postes.map(([, z]) => enZ(c.techo, z));
    for (let i = 0; i < n; i++) P.quad(ab[i], ab[i + 1], ar[i + 1], ar[i], pan[i] === 'v' ? { ...VIDRIO, uv: [0, 0, 1, 1] } : { ...pit, color: c.colorPoste ?? c.colorTecho ?? col, w: c.colorPoste ? 0 : wp });
    P.coser(ar, c.toldo, pit); P.coser(c.toldo, lomo, pit);
    // Parabrisas y medallón en dos paños con el reflejo corrido de lado a lado.
    const [pb, pt] = c.parabrisas, [mb, mt] = c.medallon, b0 = [0, pb[0], pb[1]], t0 = [0, pt[0], pt[1]], b1 = [0, mb[0], mb[1]], t1 = [0, mt[0], mt[1]], F = c.toldo.length - 1, zz = (u, v0 = 0, v1 = 1) => [[0.5, v1], [u, v1], [u, v0], [0.5, v0]];
    P.cara([b0, ab[0], ar[0], t0], { ...VIDRIO, uv: zz(uF) });
    P.cara([ab[n], b1, t1, ar[n]], { ...VIDRIO, ...(c.vidrioAtras ?? {}), uv: [[uT, 1], [0.5, 1], [0.5, 0], [uT, 0]] });
    P.quad(t0, ar[0], c.toldo[0], lomo[0], pit); P.quad(ar[n], t1, lomo[lomo.length - 1], c.toldo[F], pit);
    // Tapas de frente y cola entre las tres líneas.
    const nb = c.bajo.length - 1, nq = c.quiebre.length - 1, nc = c.cintura.length - 1, f = c.frente, t = c.cola, tf = c.texFrente, tc = c.texCola;
    P.quad([0, c.bajo[0][1], f[0], 0.85], c.bajo[0], c.quiebre[0], [0, c.quiebre[0][1], f[1]], { ...pin, color: c.colorBajo ?? col });
    P.cara([[0, c.quiebre[0][1], f[1]], c.quiebre[0], c.cintura[0], cofre[0]], { ...pin, color: c.colorFrente ?? c.colorAlto ?? col, ...(tf ? { celda: 'auto_frente', uv: zz(uF, tf[0], tf[1]) } : {}) });
    P.quad(c.bajo[nb], [0, c.bajo[nb][1], t[0], 0.85], [0, c.quiebre[nq][1], t[1]], c.quiebre[nq], { ...pin, color: c.colorBajo ?? col });
    if (caj.length) P.cara([c.quiebre[nq], [0, c.quiebre[nq][1], t[1]], caj[caj.length - 1], c.cintura[nc]], { ...pin, color: c.colorFrente ?? c.colorAlto ?? col, ...(tc ? { celda: 'auto_atras', uv: [[uT, tc[1]], [0.5, tc[1]], [0.5, tc[0]], [uT, tc[0]]] } : {}) });
    // La junta termina en el arco (bajo ya lo trae): si sigue derecho cuelga por delante de la rueda.
    for (const z of c.puertas ?? []) junta(P, [enZ(c.cintura, z), enZ(c.quiebre, z), enZ(bajo, z)]);
    for (const [z, y] of c.manijas ?? []) { const p = mezcla(enZ(c.cintura, z), enZ(c.quiebre, z), y); P.quad([p[0] + 0.012, p[1], z], [p[0] + 0.012, p[1], z - 0.14], [p[0] + 0.01, p[1] + 0.04, z - 0.14], [p[0] + 0.01, p[1] + 0.04, z], { color: c.colorManija ?? NEG, calca: 0.01 }); }
    if (c.moldura) { const [z0, z1, dy, al] = c.moldura, a = enZ(c.quiebre, z0), b = enZ(c.quiebre, z1); P.quad([a[0] + 0.012, a[1] + dy, z0], [b[0] + 0.012, b[1] + dy, z1], [b[0] + 0.012, b[1] + dy + al, z1], [a[0] + 0.012, a[1] + dy + al, z0], { color: NEG, calca: 0.008 }); }
    if (c.espejos) { const p = enZ(c.cintura, c.espejos[0]); espejo(P, p[0] - 0.03, p[1] + 0.02, c.espejos[0], c.espejos[1]); }
    c.porLado?.(P, lado, { pin, pit, pic });
  });
  panza(P, c.xPanza ?? (c.xr - 0.21), c.yPanza ?? 0.17, c.yPanza1 ?? 0.42, zf - 0.2, -zf + 0.2);
  if (c.guantera !== false) guantera(P, [0, ...c.cofre[c.cofre.length - 1]], enZ(c.cintura, iA));
  c.extra?.(P, { pin, pit, pic });
  return cerrar(P, c);
}
export function cerrar(P, c) {
  const nada = () => ({ p: [0, 0, 0], padre: -1 }), [zd, zt] = c.ejes, huesos = Array.from({ length: 8 }, nada);
  huesos[2].p = [0, c.r, zd]; huesos[3].p = [0, c.rt ?? c.r, zt];
  return { malla: P.fin(), huesos, datos: { largo: c.L, ancho: c.W, alto: c.H, asiento: c.asiento, pintable: !c.fijo, radio: c.r } };
}

// ── Los coches ───────────────────────────────────────────────────────────────
const ROSA = [226, 34, 122], BLANCO = [242, 241, 236], AZUL_P = [34, 52, 104], VERDE = [40, 120, 74], RJO = [196, 34, 32];
const TSURU = {
  L: 4.32, W: 1.67, H: 1.39, ejes: [1.3, -1.13], r: 0.285, ra: 0.35, xr: 0.795, ancho: 0.17,
  bajo: [[0.64, 0.33, 2.1, 0.85], [0.79, 0.29, 1.9, 0.85], [0.81, 0.23, 0.9, 0.82], [0.81, 0.23, -0.75, 0.82], [0.79, 0.29, -1.88, 0.85], [0.66, 0.33, -2.1, 0.85]],
  quiebre: [[0.7, 0.6, 2.11], [0.815, 0.63, 1.9], [0.835, 0.67, 1.0], [0.835, 0.68, -1.1], [0.82, 0.66, -1.92], [0.74, 0.62, -2.12]],
  cintura: [[0.69, 0.755, 2.06], [0.785, 0.79, 1.85], [0.795, 0.875, 0.82], [0.795, 0.9, -0.4], [0.785, 0.93, -1.46], [0.775, 0.935, -1.95], [0.73, 0.915, -2.1]],
  cofre: [[0.775, 2.1], [0.815, 1.86], [0.905, 0.94]], cajuela: [[0.95, -1.58], [0.955, -1.95], [0.935, -2.13]],
  postes: [[0.82, 0.12], [0.7, 0.04], [-0.26, -0.3], [-0.34, -0.38], [-1.12, -0.94], [-1.46, -1.1]],
  techo: [[0.6, 1.3, 0.12], [0.61, 1.31, -0.4], [0.6, 1.3, -1.1]],
  toldo: [[0.53, 1.345, 0.02], [0.54, 1.36, -0.45], [0.53, 1.35, -1.02]], lomo: [[1.37, 0.05], [1.39, -0.45], [1.375, -1.04]],
  parabrisas: [[0.905, 0.94], [1.325, 0.17]], medallon: [[0.95, -1.58], [1.325, -1.14]],
  frente: [2.13, 2.145], cola: [-2.13, -2.15], texFrente: [0.13, 0.42], texCola: [0.03, 0.47], puertas: [0.72, -0.3, -1.12], manijas: [[-0.12, 0.42], [-0.95, 0.42]],
  moldura: [0.92, -0.76, -0.03, 0.05], espejos: [0.62, {}], asiento: [0.36, 1.13, -0.12],
};
/** Sedán cuadrado de los noventa, el que está en todas las calles. */
function tsuru(mas = {}) {
  return sedan({ ...TSURU, ...mas,
    porLado(P, lado, o) {
      lamina(P, 1, 0.385, 0.665, 0.605, 0.735, 2.148, 2.098, { ...FARO, zb1: 2.128, zt1: 2.078 });
      P.quad([0.69, 0.605, 2.122], [0.812, 0.62, 1.93], [0.8, 0.74, 1.9], [0.69, 0.735, 2.075], { color: AMBAR, sombra: 0.95 });
      lamina(P, -1, 0.31, 0.73, 0.66, 0.825, -2.158, -2.148, { ...CALA, zb1: -2.134, zt1: -2.122 });
      P.quad([0.832, 0.66, -1.95], [0.742, 0.66, -2.13], [0.738, 0.825, -2.12], [0.818, 0.825, -1.95], { ...ROJA });
      mas.lado?.(P, lado, o);
    },
    extra(P, o) {
      const g = { color: PLAST };
      defensa(P, 1, [[0.838, 1.72], [0.838, 1.98], [0.68, 2.17]], 0.31, 0.53, { ...g, centro: { celda: 'auto_frente', uv: [0.0, 0.44, 1, 0.72], color: [255, 255, 255] } });
      defensa(P, -1, [[0.838, 1.62], [0.838, 1.98], [0.7, 2.18]], 0.33, 0.56, { ...g, centro: { celda: 'auto_atras', uv: [0, 0.484, 1, 0.734], color: [255, 255, 255] } });
      placa(P, 0.655, -2.172, -1);
      mas.encima?.(P, o);
    } });
}
/** Taxi de la ciudad: el mismo sedán cuadrado con la cromática rosa y blanca y su copete en el toldo. */
function taxi() {
  return tsuru({
    fijo: true, color: ROSA, colorBajo: BLANCO, colorAlto: ROSA, colorTecho: BLANCO, colorCofre: ROSA,
    // La tapa del copete va amarilla: desde la cámara alta es lo único que lo despega del toldo blanco.
    encima(P) { const c = { celda: 'letrero_taxi', uv: [0, 0.18, 1, 0.8], color: [255, 255, 255], sombra: 1, w: 4 }, a = { color: [255, 206, 48], sombra: 1, w: 4 }; P.caja(0, 1.385, -0.42, 0.7, 0.2, 0.2, { color: [240, 190, 44], caras: { frente: c, atras: c, arriba: a } }); },
  });
}
/** Letrero pegado al costado entre dos cortes z, siguiendo la lámina. */
function pegote(P, abajo, arriba, z0, z1, o, sal = 0.008) { const q = (l, z) => { const p = typeof l === 'function' ? l(z) : enZ(l, z); return [p[0] + sal, p[1], z]; }; P.quad(q(abajo, z0), q(abajo, z1), q(arriba, z1), q(arriba, z0), { calca: 0.005, ...o }); }

const PATRULLA = {
  L: 4.95, W: 1.9, H: 1.61, ejes: [1.52, -1.4], r: 0.345, ra: 0.402, xr: 0.915, ancho: 0.22, lados: 9,
  bajo: [[0.72, 0.3, 2.42, 0.85], [0.9, 0.27, 2.16, 0.85], [0.925, 0.24, 1.0, 0.82], [0.93, 0.24, -0.9, 0.82], [0.91, 0.3, -2.1, 0.85], [0.76, 0.36, -2.42, 0.85]],
  quiebre: [[0.78, 0.64, 2.45], [0.93, 0.725, 2.12], [0.945, 0.785, 1.1], [0.94, 0.8, -0.4], [0.955, 0.84, -1.35], [0.93, 0.8, -2.15], [0.84, 0.74, -2.46]],
  cintura: [[0.76, 0.86, 2.36], [0.88, 0.9, 2.08], [0.9, 0.99, 0.98], [0.9, 1.02, -0.5], [0.9, 1.07, -1.66], [0.87, 1.07, -2.1], [0.8, 1.05, -2.42]],
  cofre: [[0.88, 2.42], [0.95, 2.05], [1.03, 1.06]], cajuela: [[1.1, -1.72], [1.1, -2.1], [1.08, -2.47]],
  postes: [[0.98, 0.12], [0.82, 0.02], [-0.3, -0.34], [-0.4, -0.44], [-1.16, -0.96], [-1.66, -1.18]],
  techo: [[0.63, 1.38, 0.12], [0.65, 1.41, -0.4], [0.62, 1.37, -1.18]],
  toldo: [[0.54, 1.43, 0.0], [0.56, 1.46, -0.45], [0.54, 1.42, -1.1]], lomo: [[1.455, 0.04], [1.49, -0.45], [1.445, -1.14]],
  parabrisas: [[1.03, 1.06], [1.41, 0.17]], medallon: [[1.1, -1.72], [1.4, -1.22]],
  frente: [2.46, 2.48], cola: [-2.46, -2.5], puertas: [0.86, -0.94], espejos: [0.72, { an: 0.2 }], texCola: [0.02, 0.47], colorManija: AZUL_P, manijas: [[-0.16, 0.36], [-1.0, 0.36]],
  asiento: [0.4, 1.2, -0.12],
};
/** Patrulla sin escudos: azul marino, puertas y toldo blancos, burrera al frente y torreta de dos colores. */
function patrulla() {
  const c = PATRULLA, baja = (z) => { const p = enZ(c.quiebre, z); return [p[0] - 0.008, 0.44, z]; };
  return sedan({ ...c, fijo: true, color: AZUL_P, colorTecho: BLANCO,
    porLado(P) {
      lamina(P, 1, 0.5, 0.77, 0.66, 0.84, 2.482, 2.405, { ...FARO, zb1: 2.462, zt1: 2.38 });
      lamina(P, -1, 0.33, 0.83, 0.82, 1.0, -2.508, -2.492, { ...CALA, zb1: -2.475, zt1: -2.45 });
      const o = { color: BLANCO, celda: 'pintura', sombra: 0.86 };
      pegote(P, c.quiebre, c.cintura, 0.85, -0.93, { ...o, uv: [0.1, 0.05, 0.9, 0.3] }, 0.007); pegote(P, baja, c.quiebre, 0.85, -0.93, { ...o, uv: [0.1, 0.3, 0.9, 0.8] }, 0.007); junta(P, [enZ(c.cintura, -0.35), enZ(c.quiebre, -0.35), baja(-0.35)], 0.022, [38, 38, 42], 0.014);
      lamina(P, 1, 0.3, 0.38, 0.32, 0.9, 2.59, 2.57, { color: NEG }); P.quad([0.38, 0.32, 2.59], [0.38, 0.32, 2.5], [0.38, 0.9, 2.48], [0.38, 0.9, 2.57], { color: NEG });
    },
    extra(P) {
      const a = { color: [42, 60, 112] };
      defensa(P, 1, [[0.948, 1.95], [0.935, 2.28], [0.76, 2.5]], 0.32, 0.57, a); defensa(P, -1, [[0.957, 1.9], [0.9, 2.53]], 0.36, 0.64, { ...a, centro: { celda: 'auto_atras', uv: [0, 0.484, 1, 0.734], color: [110, 130, 190] } });
      lamina(P, 1, -0.46, 0.46, 0.6, 0.83, 2.492, 2.43, PARRILLA); P.tubo([-0.37, 0.84, 2.54], [0.37, 0.84, 2.54], 0.035, 3, { color: NEG });
      placa(P, 0.83, -2.514, -1); placa(P, 0.37, 2.512, 1);
      // Torreta: dos domos y su base.
      P.caja(0, 1.47, -0.36, 0.24, 0.1, 0.28, { color: [60, 62, 68], caras: { izq: null, der: null } }); for (const [x, w, k] of [[0.36, H.AZUL, [44, 96, 240]], [-0.36, H.ROJA, [240, 38, 36]]]) P.caja(x, 1.48, -0.36, 0.48, 0.13, 0.28, { w, color: k });
    } });
}

const DEPORTIVO = {
  L: 4.62, W: 1.88, H: 1.31, ejes: [1.42, -1.27], r: 0.335, rt: 0.345, ra: [0.395, 0.4], xr: 0.905, ancho: 0.24, anchoT: 0.3, xrt: 0.03, vuelo: 0.022, lados: 9,
  bajo: [[0.72, 0.24, 2.24, 0.8], [0.88, 0.2, 2.0, 0.8], [0.9, 0.17, 0.95, 0.78], [0.92, 0.18, -0.8, 0.78], [0.93, 0.24, -1.95, 0.8], [0.8, 0.32, -2.25, 0.8]],
  quiebre: [[0.76, 0.54, 2.28], [0.9, 0.62, 1.95], [0.925, 0.75, 1.4], [0.89, 0.66, 0.35], [0.9, 0.68, -0.6], [0.955, 0.79, -1.27], [0.94, 0.76, -1.95], [0.84, 0.66, -2.28]],
  cintura: [[0.7, 0.7, 2.2], [0.83, 0.77, 1.9], [0.86, 0.86, 1.35], [0.85, 0.88, 0.54], [0.85, 0.92, -0.6], [0.87, 0.97, -1.52], [0.85, 0.97, -2.0], [0.78, 0.95, -2.24]],
  cofre: [[0.74, 2.27], [0.84, 1.9], [0.925, 1.25], [0.945, 0.62]], cajuela: [[0.995, -1.62], [0.99, -2.0], [0.975, -2.3]],
  postes: [[0.54, -0.2], [0.38, -0.3], [-0.62, -0.7], [-0.7, -0.77], [-1.0, -0.92], [-1.52, -1.02]],
  techo: [[0.59, 1.18, -0.2], [0.6, 1.2, -0.55], [0.57, 1.16, -1.02]],
  toldo: [[0.51, 1.23, -0.3], [0.52, 1.265, -0.55], [0.49, 1.225, -0.98]], lomo: [[1.27, -0.26], [1.305, -0.55], [1.26, -1.02]],
  parabrisas: [[0.945, 0.62], [1.225, -0.16]], medallon: [[0.995, -1.62], [1.205, -1.07]],
  frente: [2.3, 2.33], cola: [-2.3, -2.33], puertas: [0.42, -0.72], espejos: [0.34, { an: 0.16, w: 1, color: PINT }],
  asiento: [0.38, 1.08, -0.5],
};
/** Deportivo de cofre largo y caída corta: franjas en cofre, toldo y cajuela para reconocerlo desde arriba. */
function deportivo() {
  const f = { color: [32, 32, 35], calca: 0.006 }, tira = (P, z0, y0, z1, y1) => P.quad([0.09, y0, z0], [0.26, y0 - 0.01, z0], [0.26, y1 - 0.01, z1], [0.09, y1, z1], f);
  return sedan({ ...DEPORTIVO,
    porLado(P) {
      lamina(P, 1, 0.46, 0.75, 0.55, 0.685, 2.322, 2.262, { ...FARO, zb1: 2.294, zt1: 2.215 });
      tira(P, 2.2, 0.775, 1.9, 0.852); tira(P, 1.9, 0.852, 1.25, 0.935); tira(P, 1.25, 0.935, 0.66, 0.952); tira(P, -0.28, 1.276, -0.55, 1.31); tira(P, -0.55, 1.31, -1.0, 1.268); tira(P, -1.66, 1.003, -2.26, 0.985);
      P.disco(0.52, 0.3, -2.34, 0.06, 5, 'z', { color: ACERO, voltear: true, calca: 0.006 });
      P.quad([0.925, 0.4, -0.62], [0.955, 0.46, -0.86], [0.945, 0.68, -0.86], [0.915, 0.62, -0.66], { color: [28, 28, 31], calca: 0.006 });
      P.quad([0.6, 0.97, -2.27], [0.6, 0.97, -2.1], [0.6, 1.08, -2.12], [0.6, 1.08, -2.28], { color: PINT, w: 1, dobleCara: true });
    },
    extra(P) {
      const p = { color: PINT, w: 1 };
      defensa(P, 1, [[0.93, 1.85], [0.905, 2.05], [0.74, 2.32]], 0.2, 0.45, { ...p, mete: 0.03 }); lamina(P, 1, -0.44, 0.44, 0.47, 0.68, 2.352, 2.306, PARRILLA); lamina(P, 1, -0.5, 0.5, 0.24, 0.36, 2.328, 2.328, { color: [28, 28, 31] });
      lamina(P, -1, -0.8, 0.8, 0.67, 0.93, -2.334, -2.322, { color: [34, 34, 37] }); lamina(P, -1, -0.66, 0.66, 0.24, 0.42, -2.29, -2.325, { color: [34, 34, 37] });
      P.espejo(() => { for (const x of [0.34, 0.49, 0.64]) lamina(P, -1, x, x + 0.11, 0.7, 0.9, -2.342, -2.33, { ...ROJA, zb1: -2.334, zt1: -2.32 }); });
      P.caja(0, 1.08, -2.2, 1.62, 0.04, 0.22, { ...p, caras: { abajo: {} } }); placa(P, 0.45, -2.34, -1);
    } });
}

const SUPER = {
  L: 4.46, W: 2.02, H: 1.12, ejes: [1.3, -1.33], r: 0.325, rt: 0.35, ra: [0.37, 0.395], xr: 0.965, ancho: 0.24, anchoT: 0.34, xrt: 0.025, vuelo: 0.018, angulo: 38, lados: 9, medio: 0.015,
  bajo: [[0.8, 0.16, 2.16, 0.75], [0.95, 0.14, 1.88, 0.75], [0.965, 0.12, 0.9, 0.72], [0.93, 0.13, 0.0, 0.72], [0.98, 0.14, -0.85, 0.72], [0.98, 0.2, -1.92, 0.75], [0.87, 0.28, -2.18, 0.75]],
  quiebre: [[0.82, 0.36, 2.2], [0.96, 0.5, 1.8], [0.985, 0.72, 1.3], [0.93, 0.6, 0.6], [0.92, 0.6, -0.4], [1.005, 0.78, -1.3], [0.99, 0.78, -1.9], [0.9, 0.72, -2.18]],
  cintura: [[0.62, 0.45, 2.17], [0.8, 0.62, 1.76], [0.86, 0.78, 1.3], [0.805, 0.78, 0.86], [0.78, 0.81, -0.2], [0.83, 0.87, -0.85], [0.88, 0.93, -1.3], [0.86, 0.92, -1.9], [0.8, 0.9, -2.14]],
  cofre: [[0.44, 2.23], [0.56, 1.76], [0.68, 1.24], [0.78, 0.98]], cajuela: [[0.92, -1.55], [0.9, -1.95], [0.88, -2.18]],
  postes: [[0.86, 0.02], [0.68, -0.08], [-0.48, -0.42], [-0.58, -0.5], [-0.62, -0.52], [-1.3, -0.62]],
  techo: [[0.52, 1.02, 0.02], [0.53, 1.04, -0.3], [0.5, 1.01, -0.62]],
  toldo: [[0.44, 1.06, -0.06], [0.45, 1.08, -0.3], [0.42, 1.06, -0.58]], lomo: [[1.09, -0.02], [1.12, -0.3], [1.09, -0.62]],
  parabrisas: [[0.78, 0.98], [1.05, 0.06]], medallon: [[0.92, -1.55], [1.05, -0.68]],
  frente: [2.22, 2.25], cola: [-2.2, -2.22], puertas: [0.72, -0.52], espejos: [0.55, { an: 0.2, al: 0.1, w: 1, color: PINT }], vidrioAtras: { celda: 'liso', color: [38, 38, 42] },
  asiento: [0.38, 0.94, -0.12],
};
/** Superdeportivo de motor central: cuña bajísima, tomas laterales, persianas del motor y alerón. */
function superdeportivo() {
  const n = { color: [28, 28, 31] };
  return sedan({ ...SUPER,
    porLado(P) {
      lamina(P, 1, 0.16, 0.74, 0.18, 0.31, 2.225, 2.25, { ...n, zb1: 2.185, zt1: 2.215 });
      P.quad([0.56, 0.42, 2.2], [0.83, 0.43, 2.02], [0.83, 0.585, 1.84], [0.6, 0.52, 2.06], { ...FARO, calca: 0.006 });
      P.quad([0.94, 0.28, -0.4], [0.985, 0.28, -0.86], [0.985, 0.68, -0.9], [0.925, 0.58, -0.46], { ...n, calca: 0.006 });
      P.disco(0.17, 0.33, -2.243, 0.08, 6, 'z', { color: ACERO, voltear: true, calca: 0.006 });
      for (let i = 0; i < 3; i++) { const z = -0.82 - i * 0.23, y = 1.048 - i * 0.037; P.quad([0, y + 0.012, z], [0.44 + i * 0.05, y - 0.012, z - 0.01], [0.46 + i * 0.05, y - 0.024, z - 0.1], [0, y + 0.002, z - 0.09], { w: 1, color: [205, 205, 205] }); }
      P.quad([0.62, 0.9, -2.12], [0.62, 0.9, -1.9], [0.62, 1.1, -1.94], [0.62, 1.1, -2.16], { ...n, dobleCara: true });
    },
    extra(P) {
      lamina(P, -1, -0.88, 0.88, 0.5, 0.81, -2.232, -2.232, n); lamina(P, -1, -0.72, 0.72, 0.16, 0.36, -2.18, -2.232, n); P.espejo(() => lamina(P, -1, 0.42, 0.85, 0.61, 0.75, -2.24, -2.24, CALA));
      P.caja(0, 1.1, -2.04, 1.78, 0.04, 0.3, { color: PINT, w: 1, caras: { abajo: {} } }); placa(P, 0.52, -2.24, -1);
    } });
}

const CAMIONETA = {
  L: 4.9, W: 1.98, H: 1.9, ejes: [1.48, -1.42], r: 0.39, ra: 0.465, xr: 0.945, ancho: 0.25, lados: 9,
  bajo: [[0.8, 0.46, 2.36, 0.85], [0.94, 0.42, 2.12, 0.85], [0.95, 0.36, 1.0, 0.8], [0.95, 0.36, -0.9, 0.8], [0.94, 0.44, -2.15, 0.85], [0.84, 0.48, -2.36, 0.85]],
  quiebre: [[0.86, 0.82, 2.39], [0.97, 0.88, 2.1], [0.99, 0.92, 1.1], [0.99, 0.94, -1.2], [0.98, 0.92, -2.12], [0.92, 0.8, -2.38]],
  cintura: [[0.82, 1.06, 2.32], [0.92, 1.1, 2.06], [0.93, 1.17, 1.02], [0.93, 1.19, -0.4], [0.93, 1.2, -2.05], [0.88, 1.2, -2.34]],
  cofre: [[1.09, 2.38], [1.15, 2.02], [1.2, 1.08]], cajuela: [[1.2, -2.4]],
  postes: [[1.02, 0.42], [0.86, 0.32], [-0.14, -0.16], [-0.24, -0.26], [-1.06, -1.06], [-1.18, -1.18], [-2.06, -1.98], [-2.34, -2.16]],
  techo: [[0.78, 1.71, 0.42], [0.8, 1.73, -0.4], [0.78, 1.71, -2.16]],
  toldo: [[0.7, 1.785, 0.3], [0.72, 1.81, -0.4], [0.7, 1.79, -2.08]], lomo: [[1.81, 0.34], [1.84, -0.4], [1.815, -2.12]],
  parabrisas: [[1.2, 1.08], [1.74, 0.47]], medallon: [[1.2, -2.4], [1.735, -2.2]],
  frente: [2.42, 2.44], cola: [-2.4, -2.42], puertas: [0.88, -0.2, -1.12], manijas: [[-0.02, 0.36], [-0.94, 0.36]], espejos: [0.78, { an: 0.22, al: 0.17 }],
  asiento: [0.42, 1.5, 0.05], xPanza: 0.7, yPanza: 0.26, yPanza1: 0.52,
};
/** Camioneta alta de tres filas: estribos, canastilla y refacción colgada atrás. */
function camioneta() {
  return sedan({ ...CAMIONETA,
    porLado(P) {
      lamina(P, 1, 0.5, 0.84, 0.82, 1.04, 2.446, 2.385, { ...FARO, zb1: 2.408, zt1: 2.335 });
      lamina(P, -1, 0.68, 0.905, 0.82, 1.2, -2.43, -2.405, { ...CALA, uv: [0.02, 0.178, 0.2, 0.385], zb1: -2.4, zt1: -2.36 });
      P.quad([1.03, 0.36, 0.9], [1.03, 0.36, -0.86], [0.93, 0.38, -0.86], [0.93, 0.38, 0.9], { color: [66, 66, 70] }); P.quad([1.03, 0.31, 0.9], [1.03, 0.31, -0.86], [1.03, 0.36, -0.86], [1.03, 0.36, 0.9], { color: [40, 40, 43] });
      riel(P, 0.6, 1.9, 0.1, -1.95, 0.035, { color: [70, 70, 74] });
    },
    extra(P) {
      const g = { color: [70, 71, 75], mete: 0.06 };
      defensa(P, 1, [[0.995, 2.0], [0.98, 2.22], [0.84, 2.46]], 0.46, 0.75, g); defensa(P, -1, [[0.995, 2.0], [0.93, 2.46]], 0.48, 0.74, { ...g, centro: { celda: 'auto_atras', uv: [0, 0.484, 1, 0.734], color: [220, 220, 224] } });
      lamina(P, 1, -0.47, 0.47, 0.8, 1.05, 2.452, 2.402, { color: CROMO }); lamina(P, 1, -0.42, 0.42, 0.83, 1.02, 2.46, 2.42, PARRILLA);
      for (const z of [-0.1, -1.82]) P.quad([-0.6, 1.9, z + 0.035], [0.6, 1.9, z + 0.035], [0.6, 1.9, z - 0.035], [-0.6, 1.9, z - 0.035], { color: [70, 70, 74] });
      // Refacción con funda del color de la camioneta.
      const L = 8, q = (i, r, z) => { const t = ((i + 0.5) / L) * 2 * Math.PI; return [0.14 - Math.cos(t) * r, 1.02 + Math.sin(t) * r, z]; };
      for (let i = 0; i < L; i++) P.quad(q(i + 1, 0.36, -2.59), q(i, 0.36, -2.59), q(i, 0.36, -2.4), q(i + 1, 0.36, -2.4), { color: GOMA, sombra: 0.75 });
      P.cara(Array.from({ length: L }, (_, i) => q(i, 0.36, -2.59)), { color: GOMA, sombra: 0.85 }); P.cara(Array.from({ length: L }, (_, i) => q(i, 0.31, -2.6)), { color: [232, 232, 230], w: 1, sombra: 0.88 });
      lamina(P, -1, -0.62, -0.3, 0.8, 0.955, -2.432, -2.415, PLACA); placa(P, 0.53, 2.468, 1);
    } });
}

const VAGONETA = {
  L: 4.6, W: 1.7, H: 1.5, ejes: [1.42, -1.2], r: 0.285, ra: 0.35, xr: 0.81, ancho: 0.17, lados: 9,
  bajo: [[0.66, 0.33, 2.24, 0.85], [0.81, 0.29, 2.02, 0.85], [0.825, 0.23, 1.0, 0.82], [0.825, 0.23, -0.8, 0.82], [0.81, 0.3, -2.06, 0.85], [0.72, 0.34, -2.24, 0.85]],
  quiebre: [[0.72, 0.6, 2.25], [0.83, 0.63, 2.02], [0.85, 0.67, 1.1], [0.85, 0.68, -1.2], [0.84, 0.67, -2.06], [0.79, 0.58, -2.26]],
  cintura: [[0.7, 0.76, 2.18], [0.8, 0.79, 1.98], [0.81, 0.88, 0.94], [0.81, 0.9, -0.4], [0.81, 0.91, -1.95], [0.77, 0.91, -2.22]],
  cofre: [[0.78, 2.22], [0.82, 1.98], [0.91, 1.06]], cajuela: [[0.92, -2.27]],
  postes: [[0.94, 0.22], [0.82, 0.14], [-0.16, -0.2], [-0.24, -0.28], [-1.02, -1.0], [-1.1, -1.08], [-1.98, -1.84], [-2.22, -1.98]],
  techo: [[0.62, 1.33, 0.22], [0.63, 1.35, -0.6], [0.62, 1.33, -1.98]],
  toldo: [[0.55, 1.385, 0.12], [0.56, 1.4, -0.6], [0.55, 1.385, -1.92]], lomo: [[1.41, 0.15], [1.43, -0.6], [1.41, -1.96]],
  parabrisas: [[0.91, 1.06], [1.355, 0.27]], medallon: [[0.92, -2.27], [1.35, -2.03]],
  frente: [2.27, 2.285], cola: [-2.27, -2.29], texFrente: [0.13, 0.42], puertas: [0.84, -0.2, -1.06], manijas: [[-0.02, 0.4], [-0.86, 0.4]], espejos: [0.74, {}],
  asiento: [0.37, 1.14, 0.0],
};
/** Guayín: vagoneta larga con costados de madera, filo cromado y canastilla en el toldo. */
function vagoneta() {
  const c = VAGONETA, m = { celda: 'madera', color: [250, 226, 200], sombra: 0.86 }, alta = (z) => { const a = enZ(c.cintura, z), b = enZ(c.quiebre, z); return mezcla(a, b, 0.34); }, baja = (z) => [enZ(c.quiebre, z)[0] - 0.006, 0.43, z];
  // La veta corre a lo largo: la celda va girada un cuarto de vuelta.
  const veta = (a, b) => [[1, a], [1, b], [0, b], [0, a]];
  return sedan({ ...c,
    porLado(P) {
      lamina(P, 1, 0.4, 0.69, 0.605, 0.735, 2.288, 2.23, { ...FARO, zb1: 2.272, zt1: 2.212 });
      lamina(P, -1, 0.62, 0.785, 0.56, 0.92, -2.298, -2.285, { ...CALA, uv: [0.02, 0.178, 0.18, 0.385], zb1: -2.268, zt1: -2.232 });
      pegote(P, c.quiebre, alta, 1.0, -0.98, { ...m, uv: [[0.5, 0], [0.5, 1], [0.25, 1], [0.25, 0]] }); pegote(P, baja, c.quiebre, 0.98, -0.8, { ...m, uv: veta(0, 0.92) }); pegote(P, c.quiebre, alta, -0.98, -2.05, { ...m, uv: [[0.5, 0], [0.5, 0.6], [0.25, 0.6], [0.25, 0]] });
      pegote(P, (z) => mezcla(alta(z), enZ(c.quiebre, z), 0.0), (z) => { const p = alta(z); return [p[0], p[1] + 0.022, z]; }, 1.02, -2.06, { color: CROMO }, 0.012);
      riel(P, 0.46, 1.485, -0.3, -1.8, 0.03, { color: CROMO });
    },
    extra(P) {
      const k = { color: CROMO };
      defensa(P, 1, [[0.855, 1.84], [0.855, 2.1], [0.7, 2.32]], 0.35, 0.5, k); defensa(P, -1, [[0.855, 1.8], [0.855, 2.12], [0.76, 2.33]], 0.36, 0.52, k);
      lamina(P, -1, -0.6, 0.6, 0.58, 0.9, -2.302, -2.286, { ...m, uv: [[1, 0], [1, 1], [0, 1], [0, 0]] });
      for (const z of [-0.32, -0.8, -1.28, -1.78]) P.quad([-0.47, 1.49, z + 0.025], [0.47, 1.49, z + 0.025], [0.47, 1.49, z - 0.025], [-0.47, 1.49, z - 0.025], k);
      placa(P, 0.63, -2.318, -1); placa(P, 0.34, 2.328, 1);
    } });
}

const PICKUP = {
  L: 4.95, W: 1.8, H: 1.7, ejes: [1.5, -1.36], r: 0.35, ra: 0.42, xr: 0.86, ancho: 0.21, lados: 9,
  bajo: [[0.72, 0.44, 2.4, 0.85], [0.86, 0.4, 2.16, 0.85], [0.87, 0.34, 1.0, 0.8], [0.87, 0.36, -0.9, 0.8], [0.87, 0.44, -2.2, 0.85], [0.85, 0.46, -2.42, 0.85]],
  quiebre: [[0.78, 0.74, 2.43], [0.89, 0.8, 2.14], [0.9, 0.83, 1.1], [0.9, 0.84, -1.2], [0.9, 0.84, -2.42]],
  cintura: [[0.74, 0.94, 2.34], [0.84, 0.98, 2.08], [0.85, 1.05, 1.0], [0.86, 1.06, -0.62], [0.87, 1.06, -2.42]],
  cofre: [[0.97, 2.4], [1.02, 2.04], [1.08, 1.06]],
  postes: [[1.0, 0.36], [0.86, 0.27], [-0.3, -0.34], [-0.62, -0.5]],
  techo: [[0.68, 1.55, 0.36], [0.69, 1.565, -0.1], [0.67, 1.55, -0.5]],
  toldo: [[0.6, 1.615, 0.26], [0.61, 1.63, -0.1], [0.6, 1.615, -0.44]], lomo: [[1.64, 0.3], [1.66, -0.1], [1.64, -0.46]],
  parabrisas: [[1.08, 1.06], [1.575, 0.41]], medallon: [[1.06, -0.64], [1.57, -0.53]],
  frente: [2.45, 2.475], cola: [-2.42, -2.42], texFrente: [0.1, 0.43], puertas: [0.84, -0.42], manijas: [[-0.22, 0.4]], espejos: [0.74, { an: 0.2, al: 0.18 }],
  asiento: [0.38, 1.38, 0.0], yPanza: 0.24,
};
/** Pickup de una cabina con la batea abierta de verdad, sus tolvas y arco tubular. */
function pickup() {
  const pi = { w: 1, color: PINT, celda: 'pintura' }, pl = { w: 1, color: PINT }, d = { w: 1, color: [128, 128, 130] };
  return sedan({ ...PICKUP,
    porLado(P) {
      P.quad([0.79, 0.62, -2.36], [0.79, 0.62, -0.72], [0.79, 1.06, -0.72], [0.79, 1.06, -2.36], d); P.quad([0.79, 1.06, -0.72], [0.87, 1.06, -0.72], [0.87, 1.06, -2.42], [0.79, 1.06, -2.42], pl);
      // Tolva de la llanta dentro de la batea.
      P.quad([0.6, 0.62, -1.78], [0.6, 0.62, -0.94], [0.6, 0.82, -1.04], [0.6, 0.82, -1.68], d); P.quad([0.6, 0.82, -1.04], [0.79, 0.82, -1.04], [0.79, 0.82, -1.68], [0.6, 0.82, -1.68], { w: 1, color: [150, 150, 152] }); P.quad([0.79, 0.62, -1.78], [0.6, 0.62, -1.78], [0.6, 0.82, -1.68], [0.79, 0.82, -1.68], d);
      lamina(P, 1, 0.45, 0.74, 0.75, 0.91, 2.478, 2.415, { ...FARO, zb1: 2.448, zt1: 2.375 }); lamina(P, -1, 0.7, 0.87, 0.6, 1.0, -2.43, -2.43, { ...CALA, uv: [0.02, 0.178, 0.17, 0.385] });
      P.tubo([0.72, 1.04, -0.86], [0.64, 1.68, -0.8], 0.035, 4, { color: [52, 52, 56] });
    },
    extra(P, { pin }) {
      defensa(P, 1, [[0.905, 2.0], [0.89, 2.26], [0.76, 2.5]], 0.42, 0.63, { color: CROMO, mete: 0.06 });
      P.quad([-0.79, 0.62, -0.72], [0.79, 0.62, -0.72], [0.79, 0.62, -2.36], [-0.79, 0.62, -2.36], { celda: 'metal', color: [190, 190, 195] });
      P.quad([0.79, 0.62, -0.72], [-0.79, 0.62, -0.72], [-0.79, 1.06, -0.72], [0.79, 1.06, -0.72].map((x) => x), { ...d, dobleCara: true }); P.quad([-0.79, 0.62, -2.36], [0.79, 0.62, -2.36], [0.79, 1.06, -2.36], [-0.79, 1.06, -2.36], d);
      P.quad([-0.87, 1.06, -2.36], [0.87, 1.06, -2.36], [0.87, 1.06, -2.42], [-0.87, 1.06, -2.42], pl); P.quad([-0.86, 1.06, -0.6], [0.86, 1.06, -0.6], [0.87, 1.06, -0.72], [-0.87, 1.06, -0.72], pl);
      P.quad([0.9, 0.84, -2.42], [-0.9, 0.84, -2.42], [-0.87, 1.06, -2.42], [0.87, 1.06, -2.42], pin); lamina(P, -1, -0.62, 0.62, 0.62, 0.98, -2.428, -2.428, { w: 1, color: [206, 206, 204], celda: 'pintura', uv: [0, 0.4, 1, 1] });
      P.caja(0, 0.38, -2.47, 1.78, 0.17, 0.12, { color: CROMO }); P.tubo([-0.66, 1.67, -0.8], [0.66, 1.67, -0.8], 0.035, 4, { color: [52, 52, 56] });
      placa(P, 0.39, -2.536, -1); placa(P, 0.45, 2.508, 1);
    } });
}

/** Ambulancia tipo furgón de techo alto: trompa corta, franja roja corrida y torretas en las esquinas. */
const AMBULANCIA = {
  L: 5.7, W: 2.02, H: 2.72, ejes: [1.86, -1.66], r: 0.36, ra: 0.435, xr: 0.965, ancho: 0.22, lados: 9, fijo: true, color: BLANCO, colorAlto: RJO, colorFrente: BLANCO,
  bajo: [[0.74, 0.42, 2.72, 0.85], [0.94, 0.4, 2.44, 0.85], [0.96, 0.32, 1.3, 0.8], [0.96, 0.32, -1.1, 0.8], [0.96, 0.4, -2.7, 0.85], [0.92, 0.42, -2.8, 0.85]],
  quiebre: [[0.8, 0.86, 2.78], [0.98, 0.9, 2.42], [1.0, 0.92, 1.4], [1.01, 0.92, -1.2], [1.01, 0.92, -2.72], [0.95, 0.92, -2.82]],
  cintura: [[0.78, 1.04, 2.7], [0.94, 1.1, 2.36], [0.98, 1.24, 1.72], [1.0, 1.26, 0.6], [1.0, 1.26, -2.74], [0.94, 1.26, -2.82]],
  cofre: [[1.07, 2.78], [1.17, 2.36], [1.29, 1.86]], cajuela: [[1.26, -2.86]],
  postes: [[1.72, 0.98], [1.56, 0.88], [0.62, 0.56], [0.5, 0.46], [-2.74, -2.68]], paneles: 'pvpp',
  techo: [[0.82, 2.06, 0.98], [0.87, 2.16, 0.46], [0.89, 2.3, -0.1], [0.89, 2.32, -2.68]],
  toldo: [[0.7, 2.3, 0.66], [0.74, 2.5, 0.1], [0.74, 2.54, -2.58]], lomo: [[2.38, 0.68], [2.57, 0.1], [2.6, -2.62]],
  parabrisas: [[1.29, 1.86], [2.12, 1.06]], medallon: [[1.26, -2.86], [2.32, -2.74]], vidrioAtras: { celda: 'pintura', color: BLANCO },
  frente: [2.78, 2.83], cola: [-2.84, -2.86], texFrente: [0.1, 0.43], puertas: [1.5, 0.56], espejos: [1.36, { an: 0.2, al: 0.26 }], asiento: [0.46, 1.74, 1.0], xPanza: 0.7, yPanza: 0.24, guantera: false,
};
function ambulancia() {
  return sedan({ ...AMBULANCIA,
    porLado(P, lado) {
      lamina(P, 1, 0.46, 0.77, 0.86, 1.02, 2.834, 2.756, { ...FARO, zb1: 2.8, zt1: 2.72 }); lamina(P, -1, 0.8, 0.94, 0.5, 0.88, -2.862, -2.866, { ...CALA, uv: [0.02, 0.178, 0.17, 0.385], zb1: -2.83, zt1: -2.838 });
      pegote(P, (z) => [0.955, 1.5, z], (z) => [0.905, 2.06, z], -0.1, -1.2, { ...VIDRIO, uv: [0, 0, 1, 1] }, 0.012);
      // Cruz azul lisa en el costado: sin emblemas de verdad.
      const xl = (y) => (z) => [0.996 - (y - 1.248) * 0.107, y, z], az = { color: [32, 88, 184] }; pegote(P, xl(1.5), xl(2.06), -1.87, -2.03, az, 0.016); pegote(P, xl(1.7), xl(1.86), -1.67, -2.23, az, 0.016);
      lamina(P, -1, 0.1, 0.74, 1.46, 2.04, -2.852, -2.792, { ...VIDRIO, uv: [0, 0, 1, 1], zb1: -2.81, zt1: -2.755 });
      P.caja(0.56, 2.545, -2.5, 0.3, 0.13, 0.22, { w: lado > 0 ? H.ROJA : H.AZUL, color: lado > 0 ? [240, 38, 36] : [44, 96, 240], caras: { abajo: null } });
      P.caja(0.38, 2.5, 0.18, 0.56, 0.16, 0.26, { w: lado > 0 ? H.AZUL : H.ROJA, color: lado > 0 ? [44, 96, 240] : [240, 38, 36] });
    },
    extra(P) {
      defensa(P, 1, [[1.005, 2.3], [0.98, 2.54], [0.8, 2.87]], 0.4, 0.68, { color: [214, 214, 210], mete: 0.06 }); P.caja(0, 0.4, -2.9, 1.92, 0.17, 0.18, { color: [78, 80, 84] });
      lamina(P, -1, -0.014, 0.014, 0.6, 1.26, -2.872, -2.872, { color: [96, 96, 98] }); lamina(P, -1, -0.014, 0.014, 1.26, 2.24, -2.87, -2.76, { color: [96, 96, 98] }); P.caja(0, 2.5, 0.18, 0.2, 0.12, 0.24, { color: [80, 82, 88] }); placa(P, 0.46, 2.878, 1); placa(P, 1.0, -2.878, -1);
    } });
}

// ── Vehículos de una pieza (anillos) ─────────────────────────────────────────
/** Llantas, huecos y panza de los vehículos de una pieza. */
function rodada(P, c) {
  P.espejo(() => c.ejes.forEach((z, i) => {
    const r = i ? c.rt ?? c.r : c.r;
    if (c.ra) hueco(P, c.xh, z, r, c.ra, c.yh ?? 0.3);
    rueda(P, { x: c.xr, y: r, z, r, ancho: i ? c.anchoT ?? c.ancho : c.ancho, w: i ? H.EJE_T : H.EJE_D, lados: c.lados ?? 10 });
  }));
  panza(P, c.xPanza ?? c.xr - c.ancho - 0.03, c.yPanza ?? 0.2, c.yPanza1 ?? 0.5, c.L / 2 - 0.2, -c.L / 2 + 0.2);
}
/**
 * Franja de ventanas entre dos anillos de seis puntos: centro y esquina del frente, costado, esquina y centro de la cola.
 * zs = [[zAbajo, zArriba], ...] por pares: principio y fin de cada vidrio. Lo demás es poste (`o`).
 */
function ventanal(P, lado, A, B, zs, o, { esquina = true, medallon = true } = {}) {
  const uF = lado > 0 ? 1 : 0, uT = lado > 0 ? 0 : 1, m = (u) => 0.5 + (u - 0.5) * 0.7, V = (a, b, c, d, u0, u1) => P.cara([a, b, c, d], { ...VIDRIO, uv: [[u0, 1], [u1, 1], [u1, 0], [u0, 0]] });
  V(A[0], A[1], B[1], B[0], 0.5, m(uF)); if (esquina) V(A[1], A[2], B[2], B[1], m(uF), uF); else P.quad(A[1], A[2], B[2], B[1], o);
  const a = [A[2], ...zs.map(([z]) => enZ([A[2], A[3]], z)), A[3]], b = [B[2], ...zs.map(([, z]) => enZ([B[2], B[3]], z)), B[3]];
  for (let i = 0; i + 1 < a.length; i++) P.quad(a[i], a[i + 1], b[i + 1], b[i], i % 2 ? { ...VIDRIO, uv: [0, 0, 1, 1] } : o);
  P.quad(A[3], A[4], B[4], B[3], o);
  if (medallon) V(A[4], A[5], B[5], B[4], uT, 0.5); else P.quad(A[4], A[5], B[5], B[4], o);
}

/** Combi: trompa plana y redondeada, dos tonos y ventanal corrido. */
function combi() {
  const c = { L: 4.5, W: 1.74, H: 1.98, ejes: [1.2, -1.2], r: 0.325, ra: 0.395, xr: 0.825, ancho: 0.17, xh: 0.8, yh: 0.32, lados: 9, asiento: [0.4, 1.42, 1.25] };
  const P = new Pieza(0.002, { luz: luzMovil, angulo: 50 }), uv = (p) => [c01((2.25 - p[2]) / 4.5), c01((1.16 - p[1]) / 0.86)];
  const pin = { w: 1, color: PINT, celda: 'pintura', uv }, bl = { color: BLANCO };
  const L0 = [[0, 0.38, 2.14, 0.85], [0.6, 0.38, 2.1, 0.85], [0.8, 0.36, 1.82, 0.85], [0.83, 0.32, 0.6, 0.82], [0.83, 0.32, -0.6, 0.82], [0.82, 0.36, -1.86, 0.85], [0.7, 0.38, -2.12, 0.85], [0, 0.38, -2.16, 0.85]];
  const L1 = [[0, 0.8, 2.25], [0.6, 0.8, 2.19], [0.85, 0.82, 1.84], [0.87, 0.84, 0.0], [0.86, 0.84, -1.92], [0.74, 0.84, -2.2], [0, 0.84, -2.25]];
  const L2 = [[0, 1.12, 2.21], [0.6, 1.12, 2.13], [0.835, 1.13, 1.78], [0.835, 1.14, -1.9], [0.72, 1.14, -2.16], [0, 1.14, -2.2]];
  const L3 = [[0, 1.67, 1.94], [0.54, 1.67, 1.86], [0.75, 1.67, 1.56], [0.755, 1.68, -1.84], [0.65, 1.68, -2.04], [0, 1.68, -2.08]];
  const L4 = [[0, 1.88, 1.64], [0.46, 1.875, 1.58], [0.6, 1.865, 1.36], [0.61, 1.885, -0.2], [0.6, 1.87, -1.74], [0.5, 1.87, -1.88], [0, 1.88, -1.92]];
  P.espejo((_, lado) => {
    P.coser(conArcos(L0, c.ejes, c.ra, c.r, { vuelo: 0.02 }), L1, pin); P.coser(L1, L2, pin);
    ventanal(P, lado, L2, L3, [[1.68, 1.46], [0.86, 0.8], [0.76, 0.7], [-0.32, -0.32], [-0.42, -0.42], [-1.58, -1.54]], bl);
    P.coser(L3, L4, bl); P.coser(L4, [L4[0], [0, 1.96, 1.1], [0, 1.98, -0.2], [0, 1.95, -1.5], L4[6]], bl);
    P.disco(0.56, 0.74, 2.212, 0.125, 8, 'z', { color: CROMO }); P.disco(0.56, 0.74, 2.22, 0.1, 8, 'z', FARO_R);
    lamina(P, 1, 0.42, 0.62, 0.95, 1.02, 2.2, 2.19, { color: AMBAR, sombra: 1, zb1: 2.175, zt1: 2.16 }); lamina(P, -1, 0.585, 0.735, 0.6, 0.96, -2.244, -2.244, { ...CALA, uv: [0.02, 0.178, 0.17, 0.385], zb1: -2.212, zt1: -2.212 });
    for (const [z, y] of [[1.7, 0.62], [0.81, 0.34]]) junta(P, [enZ(L2, z), enZ(L1, z), [enZ(L0, z)[0] + 0.004, y, z]]);
    P.quad([0.852, 1.02, 0.98], [0.852, 1.02, 0.85], [0.85, 1.06, 0.85], [0.85, 1.06, 0.98], { color: NEG });
    for (const z of [-1.65, -1.74]) P.quad([0.838, 1.2, z], [0.836, 1.2, z - 0.05], [0.768, 1.6, z - 0.05], [0.77, 1.6, z], { color: [92, 92, 94] });
    espejo(P, 0.8, 1.17, 1.6, { an: 0.16, al: 0.15 });
  });
  defensa(P, 1, [[0.865, 1.78], [0.845, 2.02], [0.62, 2.29]], 0.36, 0.5, { color: BLANCO }); defensa(P, -1, [[0.865, 1.8], [0.845, 2.06], [0.72, 2.29]], 0.38, 0.52, { color: BLANCO });
  // Respiradero, aro liso al frente y tapa del motor atrás.
  lamina(P, 1, -0.4, 0.4, 1.03, 1.1, 2.24, 2.225, { color: NEG }); P.disco(0, 0.88, 2.258, 0.145, 8, 'z', { color: CROMO }); P.disco(0, 0.88, 2.264, 0.11, 8, 'z', { w: 1, color: PINT });
  lamina(P, -1, -0.56, 0.56, 0.52, 1.0, -2.262, -2.25, { w: 1, color: [206, 206, 204] }); lamina(P, -1, -0.62, 0.62, 1.07, 1.09, -2.235, -2.232, { color: NEG }); placa(P, 0.68, -2.272, -1); placa(P, 0.355, 2.298, 1);
  P.caja(0, 1.95, -0.3, 0.62, 0.06, 0.66, { color: [214, 213, 208] }); guantera(P, [0, 1.12, 2.18], [0.78, 1.13, 1.82]); rodada(P, c);
  return cerrar(P, c);
}

/** Vocho: cascarón redondo, cuatro salpicaderas de bola, estribos y cola en caída. */
function vocho() {
  const c = { L: 4.07, W: 1.56, H: 1.5, ejes: [1.2, -1.2], r: 0.31, xr: 0.75, ancho: 0.15, asiento: [0.33, 1.2, 0.0] };
  const P = new Pieza(0.002, { luz: luzMovil, angulo: 64 }), pin = { w: 1, color: PINT }, pil = { ...pin, celda: 'pintura', uv: (p) => [c01((2.05 - p[2]) / 4.1), c01((1.04 - p[1]) / 0.78)] };
  const S = [[0.24, 0.34, 1.88, 0.85], [0.42, 0.34, 1.2, 0.8], [0.66, 0.3, 0.62, 0.8], [0.67, 0.3, -0.6, 0.8], [0.58, 0.34, -1.1, 0.8], [0.44, 0.34, -1.84, 0.85]];
  const M = [[0.18, 0.53, 2.01], [0.31, 0.71, 1.76], [0.42, 0.83, 1.26], [0.61, 0.96, 0.74], [0.69, 0.985, 0.3], [0.7, 0.99, -0.4], [0.66, 0.97, -0.86], [0.57, 0.86, -1.3], [0.44, 0.62, -1.7], [0.42, 0.46, -1.88]];
  const T = [[0.52, 1.33, 0.4], [0.56, 1.37, 0.0], [0.53, 1.33, -0.46], [0.49, 1.22, -0.78]], R = [[0.4, 1.41, 0.32], [0.42, 1.45, -0.02], [0.4, 1.4, -0.45], [0.34, 1.29, -0.76]];
  const C1 = [[0, 0.45, 2.05], [0, 0.71, 1.96], [0, 0.89, 1.66], [0, 0.985, 1.22], [0, 1.025, 0.84]], C2 = [[0, 1.45, 0.38], [0, 1.5, 0.0], [0, 1.46, -0.42], [0, 1.355, -0.76]], C3 = [[0, 0.88, -1.52], [0, 0.6, -1.84], [0, 0.42, -1.99]];
  const zs = [[0.72, 0.4], [0.62, 0.33], [-0.2, -0.2], [-0.28, -0.27], [-0.74, -0.62], [-0.86, -0.78]];
  P.espejo((_, lado) => {
    const uF = lado > 0 ? 1 : 0, uT = 1 - uF;
    P.coser(S, M, pil); P.cara([[0, 0.36, 2.0, 0.85], S[0], M[0], C1[0]], pin); P.cara([S[5], [0, 0.36, -1.96, 0.85], C3[2], M[9]], pin);
    P.coser([...M.slice(0, 3), enZ(M, 0.72)], C1, pin);
    const a = zs.map(([z], i) => { const p = enZ(M, z), m = i && i < 5 ? 1 : 0; return [p[0] - 0.004 * m, p[1] - 0.01 * m, z]; }), b = zs.map(([, z]) => enZ(T, z));
    for (let i = 0; i < 5; i++) P.quad(a[i], a[i + 1], b[i + 1], b[i], i % 2 ? { ...VIDRIO, uv: [0, 0, 1, 1] } : pin);
    P.coser(b, R, pin); P.coser(R, C2, pin);
    P.cara([C1[4], a[0], b[0], [0, 1.39, 0.47]], { ...VIDRIO, uv: [[0.5, 1], [uF, 1], [uF, 0], [0.5, 0]] }); P.quad([0, 1.39, 0.47], b[0], R[0], C2[0], pin);
    // Cola: medallón chico rodeado de lámina y caída hasta la defensa.
    const v0 = [0.31, 1.245, -0.86], v1 = [0.38, 1.07, -1.13], n0 = [0, 1.295, -0.88], n1 = [0, 1.09, -1.2], K = [[0.3, 0.86, -1.52], [0.2, 0.44, -1.97]];
    P.cara([v1, n1, n0, v0], { ...VIDRIO, uv: [[uT, 1], [0.5, 1], [0.5, 0], [uT, 0]] });
    P.quad(b[5], v0, n0, C2[3], { ...pin, diag: 0 }); P.cara([b[5], C2[3], R[3]], pin); P.cara([a[5], v1, v0, b[5]], pin);
    P.coser([a[5], M[7], M[8], M[9]], [v1, ...K], pin); P.coser([v1, ...K], [n1, ...C3], pin);
    // Salpicaderas: tres aros (labio, lomo y pegue) recorridos sobre la llanta.
    for (const [zc, g] of [[1.2, [4, 34, 66, 100, 140, 178]], [-1.2, [2, 40, 80, 114, 146, 175]]]) {
      const ar = (x, k) => g.map((d) => { const t = d * Math.PI / 180, e = 1 + 0.12 * Math.max(0, Math.sign(zc) * Math.cos(t)); return [x, c.r + Math.sin(t) * k, zc + Math.cos(t) * k * e]; });
      const lomo = zc > 0 ? ar(0.68, 0.51) : ar(0.66, 0.5), pegue = zc > 0 ? ar(0.33, 0.47) : ar(0.38, 0.47); P.coser(ar(0.78, 0.375), lomo, pin); P.coser(lomo, [pegue[0], pegue[2], pegue[3], pegue[5]], pin); hueco(P, 0.72, zc, c.r, 0.375, 0.24, 0.01, 0.01);
    }
    P.quad([0.785, 0.27, 0.74], [0.785, 0.27, -0.78], [0.785, 0.33, -0.78], [0.785, 0.33, 0.74], { color: NEG }); P.quad([0.785, 0.33, 0.74], [0.785, 0.33, -0.78], [0.64, 0.34, -0.78], [0.64, 0.34, 0.74], { color: [62, 62, 66] });
    // Faro saltón con su carcasa pintada.
    const q = (d, r, z, y) => { const t = d * Math.PI / 180; return [0.6 + Math.cos(t) * r, y + Math.sin(t) * r, z]; }, g = [-8, 55, 125, 188];
    P.coser(g.map((d) => q(d, 0.125, 1.7, 0.66)), g.map((d) => q(d, 0.11, 1.42, 0.7)), pin); P.disco(0.6, 0.66, 1.7, 0.125, 7, 'z', { color: CROMO, giro: 0.25 }); P.disco(0.6, 0.66, 1.712, 0.1, 7, 'z', { ...FARO_R, giro: 0.25 });
    P.quad([0.7, 0.53, -1.708], [0.54, 0.53, -1.72], [0.555, 0.74, -1.655], [0.685, 0.74, -1.645], { ...CALA, uv: [0.03, 0.178, 0.17, 0.385] });
    junta(P, [enZ(M, 0.6), enZ(S, 0.6)]); junta(P, [enZ(M, -0.25), enZ(S, -0.25)]); P.quad([0.707, 0.86, -0.02], [0.709, 0.86, -0.16], [0.705, 0.895, -0.16], [0.703, 0.895, -0.02], { color: CROMO });
    lamina(P, -1, 0.2, 0.27, 0.27, 0.33, -2.04, -2.04, { color: CROMO });
  });
  const cr = { color: CROMO, mete: 0.04 };
  defensa(P, 1, [[0.74, 1.8], [0.46, 2.1]], 0.36, 0.47, cr); defensa(P, -1, [[0.74, 1.8], [0.48, 2.07]], 0.36, 0.47, cr);
  for (let i = 0; i < 2; i++) { const y = 1.03 - i * 0.065, z = -1.3 - i * 0.09; lamina(P, -1, -0.24, 0.24, y - 0.03, y, z - 0.04, z - 0.004, { color: NEG }); }
  guantera(P, [0, 1.025, 0.84], enZ(M, 0.72));
  placa(P, 0.53, -1.955, -1, 0.3, 0.145); placa(P, 0.3, 2.108, 1, 0.3, 0.13);
  P.espejo(() => c.ejes.forEach((z, i) => rueda(P, { x: c.xr, y: c.r, z, r: c.r, ancho: c.ancho, w: i ? H.EJE_T : H.EJE_D, lados: 8 }))); panza(P, 0.56, 0.2, 0.42, 1.8, -1.8);
  return cerrar(P, c);
}

/** Autobús de una pieza: sirve al microbús y al camión urbano con distintas medidas. */
function colectivo(c) {
  const P = new Pieza(0.002, { luz: luzMovil, angulo: 50 }), F = c.L / 2, x = c.W / 2, e = c.esq ?? 0.22, [y0, y1, y2, y3, y4] = c.ys;
  // L1 lleva un punto entre los ejes: sin él la lámina no alcanza a rodear los dos arcos.
  const uv = (p) => [c01((F - p[2]) / c.L), c01((y2 - p[1]) / (y2 - y0))], L = (y, xs, zf, zt, ao = 1) => [[0, y, zf, ao], [xs - e, y, zf - 0.03, ao], [xs, y, zf - e - 0.04, ao], [xs, y, zt + e * 0.7, ao], [xs - e * 0.7, y, zt, ao], [0, y, zt - 0.02, ao]];
  const pA = { celda: 'pintura', uv, color: c.colBajo, w: c.wBajo ?? 0 }, pB = { celda: 'pintura', uv, color: c.colFranja, w: c.wFranja ?? 0 }, pC = { color: c.colAlto };
  const L0 = L(y0, x - 0.03, F - 0.05, -F + 0.04, 0.82), L1 = L(y1, x, F, -F).toSpliced(3, 0, [x, y1, (c.ejes[0] + c.ejes[1]) / 2]), L2 = L(y2, x - 0.01, F - 0.02, -F + 0.01), L3 = L(y3, x - 0.07, F - c.cae, -F + 0.05), L4 = L(y4, x - 0.24, F - c.cae - 0.18, -F + 0.2);
  P.espejo((_, lado) => {
    P.coser(conArcos(L0, c.ejes, c.ra, c.r, { vuelo: 0.01 }), L1, pA); P.coser(L1, L2, pB);
    ventanal(P, lado, L2, L3, c.vidrios.map((z) => [z, z]), pC);
    P.coser(L3, L4, pC); P.coser(L4, [L4[0], [0, c.H, F - c.cae - 0.7], [0, c.H, -F + 0.7], L4[5]], pC);
    c.porLado?.(P, lado, { L0, L1, L2, L3, F, x });
  });
  c.extra?.(P, { F, x }); rodada(P, c);
  return cerrar(P, c);
}
/** Puertas plegadizas de vidrio: van solo del lado de la banqueta (-x). */
function puertaBus(P, x, z0, z1, y0, y1) {
  P.quad([x + 0.012, y0, z0], [x + 0.012, y0, z1], [x + 0.012, y1, z1], [x + 0.012, y1, z0], { color: [52, 54, 58] });
  const m = (z0 + z1) / 2, a = 0.05; for (const [p, q] of [[z0 - a, m + a * 0.4], [m - a * 0.4, z1 + a]]) P.quad([x + 0.02, y0 + 0.14, p], [x + 0.02, y0 + 0.14, q], [x + 0.02, y1 - 0.08, q], [x + 0.02, y1 - 0.08, p], VIDRIO);
}
/** Espejo de brazo largo de camiones: el cristal mira hacia atrás. */
function retrovisor(P, desde, x, y, z, an, al) {
  const h = y + al * 0.8, m = 0.028, d = desde; P.quad([x, h - m, z], [d[0], d[1] - m, d[2]], [d[0], d[1] + m, d[2]], [x, h + m, z], { color: NEG, dobleCara: true });
  const a = x - an / 2, b = x + an / 2, g = z - 0.03, f = z + 0.07, k = { color: NEG };
  P.quad([b, y, g], [a, y, g], [a, y + al, g], [b, y + al, g], VIDRIO); P.cara([[a, y, g], [x, y, f], [x, y + al, f], [a, y + al, g]], k); P.cara([[x, y, f], [b, y, g], [b, y + al, g], [x, y + al, f]], k);
}
// Los copetes van en el hueso de los faros: de noche se encienden con ellos.
const METRO = { celda: 'letrero_metro', uv: [0.06, 0.555, 0.94, 0.83], color: [255, 255, 255], sombra: 1, w: 4 };

/** Microbús: el "micro" verde, blanco y gris, con copete de ruta, cartulinas en el parabrisas y defensa tumbada. */
function pesero() {
  return colectivo({
    L: 6.9, W: 2.16, H: 2.78, ejes: [2.1, -1.75], r: 0.4, ra: 0.49, xr: 1.045, ancho: 0.22, anchoT: 0.4, xh: 1.03, yh: 0.42, fijo: true, cae: 0.17, lados: 9,
    ys: [0.42, 0.98, 1.36, 2.24, 2.6], colBajo: VERDE, colFranja: BLANCO, colAlto: [190, 193, 192], asiento: [0.6, 1.85, 2.45], yPanza: 0.28, yPanza1: 0.6,
    vidrios: [2.96, 2.3, 2.2, 1.02, 0.92, -0.26, -0.36, -1.54, -1.64, -2.84],
    porLado(P, lado, { F, x }) {
      P.disco(0.62, 0.84, F + 0.008, 0.125, 8, 'z', { color: CROMO }); P.disco(0.62, 0.84, F + 0.014, 0.1, 8, 'z', FARO_R); lamina(P, 1, 0.77, 0.87, 0.76, 0.92, F + 0.0, F + 0.0, { color: AMBAR, sombra: 1 });
      lamina(P, -1, 0.74, 0.92, 0.72, 1.24, -F - 0.012, -F - 0.012, { ...CALA, uv: [0.02, 0.178, 0.17, 0.385] });
      if (lado < 0) { puertaBus(P, x, 3.12, 2.3, 0.5, 2.2); puertaBus(P, x, -2.2, -3.02, 0.5, 2.2); }
      retrovisor(P, [x - 0.06, 2.2, F - 0.3], x + 0.2, 1.68, F - 0.1, 0.2, 0.42);
    },
    extra(P, { F, x }) {
      const g = { color: PLAST, mete: 0.08 }; defensa(P, 1, [[x + 0.03, F - 0.5], [x + 0.03, F - 0.2], [x - 0.2, F + 0.1]], 0.4, 0.66, g); defensa(P, -1, [[x + 0.02, F - 0.4], [x - 0.02, F + 0.08]], 0.42, 0.66, g);
      lamina(P, 1, -0.44, 0.44, 0.74, 0.96, F + 0.012, F + 0.012, PARRILLA);
      P.caja(0, 2.41, F - 0.41, 1.36, 0.3, 0.34, { color: [226, 112, 38], caras: { frente: METRO } });
      lamina(P, 1, -0.8, -0.3, 1.4, 1.62, F + 0.002, F - 0.04, { color: [250, 214, 60], sombra: 1 }); lamina(P, 1, 0.34, 0.8, 1.4, 1.58, F + 0.002, F - 0.035, { color: [240, 120, 60], sombra: 1 });
      for (const z of [0.9, -1.5]) P.caja(0, 2.74, z, 0.7, 0.12, 0.7, { color: [168, 171, 171] });
      lamina(P, -1, -0.5, 0.5, 0.74, 0.94, -F - 0.03, -F - 0.03, { color: [48, 50, 52] }); placa(P, 1.06, -F - 0.028, -1, 0.4, 0.2); placa(P, 0.44, F + 0.112, 1);
    },
  });
}
/** Camión urbano: largo, dos puertas, copete luminoso y aire acondicionado en el toldo. */
function camion() {
  return colectivo({
    L: 10.6, W: 2.5, H: 3.02, ejes: [3.0, -2.55], r: 0.48, ra: 0.58, xr: 1.22, ancho: 0.27, anchoT: 0.5, xh: 1.21, yh: 0.36, cae: 0.12, esq: 0.26, lados: 9,
    ys: [0.36, 1.09, 1.33, 2.4, 2.82], colBajo: PINT, wBajo: 1, colFranja: BLANCO, colAlto: BLANCO, asiento: [0.68, 1.95, 4.35], yPanza: 0.26, yPanza1: 0.6,
    vidrios: [4.84, 3.6, 3.5, 2.1, 2.0, 0.6, 0.5, -0.9, -1.0, -2.4, -2.5, -3.9, -4.0, -4.86],
    porLado(P, lado, { F, x }) {
      lamina(P, 1, 0.64, 0.98, 0.68, 0.92, F + 0.0, F + 0.006, { ...FARO, zb1: F - 0.022, zt1: F - 0.016 }); lamina(P, -1, 0.86, 1.06, 0.76, 1.44, -F - 0.012, -F - 0.012, { ...CALA, uv: [0.02, 0.178, 0.17, 0.385] });
      if (lado < 0) { puertaBus(P, x, 4.92, 3.86, 0.42, 2.36); puertaBus(P, x, 0.4, -0.86, 0.42, 2.36); }
      retrovisor(P, [x - 0.1, 2.6, F - 0.3], x + 0.18, 1.98, F + 0.1, 0.22, 0.48);
    },
    extra(P, { F, x }) {
      const g = { color: [70, 72, 76] }; defensa(P, 1, [[x + 0.035, F - 0.66], [x + 0.035, F - 0.26], [x - 0.26, F + 0.07]], 0.34, 0.6, g); defensa(P, -1, [[x + 0.02, F - 0.5], [x + 0.02, F - 0.2], [x - 0.2, F + 0.07]], 0.36, 0.62, g);
      lamina(P, 1, -0.98, 0.98, 2.44, 2.78, F - 0.128, F - 0.27, METRO); lamina(P, 1, -0.5, 0.5, 0.72, 0.9, F + 0.012, F + 0.012, PARRILLA);
      P.caja(0, 2.98, -0.6, 1.5, 0.22, 2.3, { color: [206, 208, 208] }); for (const z of [2.9, -3.7]) P.caja(0, 2.98, z, 0.8, 0.09, 0.8, { color: [186, 188, 188] });
      lamina(P, -1, -0.78, 0.78, 0.72, 1.2, -F - 0.026, -F - 0.026, { ...PARRILLA, color: [150, 150, 155] }); placa(P, 0.42, -F - 0.076, -1, 0.42, 0.18); placa(P, 0.38, F + 0.078, 1);
    },
  });
}

/** Camión ligero de cabina chata con caja seca y cortina enrollable. */
function camionCaja() {
  const c = { L: 6.3, W: 2.2, H: 3.0, ejes: [2.2, -1.55], r: 0.39, ra: 0.475, xr: 1.0, ancho: 0.22, anchoT: 0.42, xh: 0.955, yh: 0.46, asiento: [0.5, 1.72, 2.15], yPanza: 0.34, yPanza1: 0.62, xPanza: 0.6 };
  const P = new Pieza(0.002, { luz: luzMovil, angulo: 48 }), pin = { w: 1, color: PINT, celda: 'pintura', uv: (p) => [c01((3.15 - p[2]) / 1.9), c01((1.4 - p[1]) / 0.95)] }, pl = { w: 1, color: PINT }, bl = { color: BLANCO }, gr = { color: [98, 100, 104] };
  const L0 = [[0, 0.46, 3.08, 0.85], [0.78, 0.46, 3.04, 0.85], [0.96, 0.46, 2.84, 0.85], [0.98, 0.46, 1.32, 0.85]], L1 = [[0, 1.0, 3.13], [0.8, 1.0, 3.09], [0.99, 1.0, 2.86], [1.0, 1.02, 1.32]], L2 = [[0, 1.3, 3.1], [0.78, 1.3, 3.05], [0.97, 1.32, 2.8], [0.98, 1.34, 1.32]];
  const L3 = [[0, 2.02, 2.8], [0.7, 2.02, 2.74], [0.86, 2.02, 2.52], [0.88, 2.04, 1.32]], L4 = [[0, 2.2, 2.52], [0.6, 2.2, 2.46], [0.7, 2.2, 2.3], [0.72, 2.22, 1.32]];
  P.espejo((_, lado) => {
    const uF = lado > 0 ? 1 : 0, m = 0.5 + (uF - 0.5) * 0.75, G = (a, b, q, d, u0, u1) => P.cara([a, b, q, d], { ...VIDRIO, uv: [[u0, 1], [u1, 1], [u1, 0], [u0, 0]] });
    P.coser(conArcos(L0, [2.2], c.ra, 0.39, { vuelo: 0.01 }), L1, pin); P.coser(L1, L2, pin);
    G(L2[0], L2[1], L3[1], L3[0], 0.5, m); G(L2[1], L2[2], L3[2], L3[1], m, uF);
    const a = [L2[2], enZ(L2, 2.66), enZ(L2, 1.6), L2[3]], b = [L3[2], enZ(L3, 2.4), enZ(L3, 1.6), L3[3]]; for (let i = 0; i < 3; i++) P.quad(a[i], a[i + 1], b[i + 1], b[i], i === 1 ? { ...VIDRIO, uv: [0, 0, 1, 1] } : pl);
    P.coser(L3, L4, pl); P.coser(L4, [L4[0], [0, 2.24, 2.3], [0, 2.26, 1.32]], pl);
    P.cara([[0.98, 0.46, 1.32], [0, 0.46, 1.32], [0, 2.26, 1.32], [0.72, 2.22, 1.32], [0.88, 2.04, 1.32], [0.98, 1.34, 1.32]], { color: [150, 150, 150], w: 1 });
    lamina(P, 1, 0.52, 0.86, 0.72, 0.94, 3.118, 3.138, { ...FARO, zb1: 3.03, zt1: 3.05 }); P.quad([0.87, 0.72, 3.025], [0.985, 0.72, 2.85], [0.995, 0.94, 2.87], [0.88, 0.94, 3.04], { color: AMBAR, sombra: 1 });
    junta(P, [enZ(L2, 2.7), enZ(L1, 2.7), [0.975, 0.62, 2.7]]); junta(P, [enZ(L2, 1.46), enZ(L1, 1.46), [0.98, 0.5, 1.46]]); retrovisor(P, [0.9, 1.94, 2.7], 1.14, 1.42, 2.9, 0.17, 0.42);
    // Caja: costado con el rótulo de la panadería, franja, larguero y defensa contra costados.
    { const u = lado > 0 ? [0.052, 0.036, 0.955, 0.208] : [0.955, 0.036, 0.052, 0.208]; P.quad([1.108, 1.62, 0.76], [1.108, 1.62, -2.7], [1.108, 2.36, -2.7], [1.108, 2.36, 0.76], { celda: 'panaderia', uv: u, color: [255, 255, 255], sombra: 0.94 }); }
    P.quad([1.1, 0.74, 1.18], [1.1, 0.74, -3.12], [1.1, 3.0, -3.12], [1.1, 3.0, 1.18], bl); P.quad([1.108, 1.02, 1.18], [1.108, 1.02, -3.12], [1.108, 1.26, -3.12], [1.108, 1.26, 1.18], { color: [222, 118, 36] }); P.quad([1.12, 0.62, 1.18], [1.12, 0.62, -3.12], [1.1, 0.74, -3.12], [1.1, 0.74, 1.18], gr);
    lamina(P, -1, 1.0, 1.1, 0.62, 3.0, -3.12, -3.12, { ...gr, calca: 0 }); lamina(P, -1, 0.72, 0.98, 0.44, 0.56, -3.15, -3.15, { ...CALA }); P.quad([1.0, 0.16, -2.18], [0.58, 0.16, -2.18], [0.58, 0.6, -2.18], [1.0, 0.6, -2.18], { color: NEG });
    P.quad([1.04, 0.34, 1.0], [1.04, 0.34, -0.96], [1.04, 0.5, -0.96], [1.04, 0.5, 1.0], gr);
  });
  P.quad([-1.1, 0.74, 1.18], [1.1, 0.74, 1.18], [1.1, 3.0, 1.18], [-1.1, 3.0, 1.18], bl); P.quad([-1.1, 3.0, 1.18], [1.1, 3.0, 1.18], [1.1, 3.0, -3.12], [-1.1, 3.0, -3.12], { celda: 'lamina', color: [250, 250, 246] });
  lamina(P, -1, -1.0, 1.0, 0.74, 2.88, -3.12, -3.12, { celda: 'persiana', color: [255, 255, 252], sombra: 0.95, calca: 0 }); lamina(P, -1, -1.0, 1.0, 2.88, 3.0, -3.12, -3.12, { ...gr, calca: 0 });
  P.caja(0, 0.58, -3.08, 2.2, 0.16, 0.14, { color: [70, 72, 76] }); placa(P, 0.4, -3.155, -1); P.caja(0, 0.46, -0.95, 1.1, 0.2, 4.3, { color: [44, 44, 48], caras: { arriba: null } });
  lamina(P, 1, -0.48, 0.48, 0.72, 0.94, 3.14, 3.145, PARRILLA); defensa(P, 1, [[1.0, 2.7], [0.98, 2.94], [0.8, 3.17]], 0.42, 0.66, { color: [226, 226, 222], mete: 0.04 }); placa(P, 0.46, 3.182, 1);
  rodada(P, c); return cerrar(P, c);
}

/** Tractocamión de trompa larga: escapes cromados, tanques, camarote y quinta rueda. */
function trailer() {
  const c = { L: 7.25, W: 2.5, H: 3.8, ejes: [2.6, -1.9], r: 0.52, asiento: [0.5, 2.35, 0.55] };
  const P = new Pieza(0.002, { luz: luzMovil, angulo: 48 }), pin = { w: 1, color: PINT, celda: 'pintura', uv: (p) => [c01((3.5 - p[2]) / 4.6), c01((2.0 - p[1]) / 1.3)] }, pl = { w: 1, color: PINT }, cr = { color: CROMO };
  P.espejo((_, lado) => {
    // Trompa: angosta al frente y ancha hacia la cabina.
    const b = [[0.58, 1.72, 3.42], [0.78, 1.92, 1.5]]; P.coser([[0.56, 0.86, 3.42], [0.72, 0.9, 1.5]], b, pin); P.coser(b, [[0, 1.8, 3.42], [0, 2.02, 1.5]], pl);
    // Salpicaderas largas que bajan hasta el estribo.
    const f = [[1.02, 3.5], [1.2, 3.2], [1.25, 2.7], [1.02, 2.05], [0.66, 1.62]], F = (x) => f.map(([y, z]) => [x, y, z]);
    P.coser(F(1.24), F(0.58), pl); P.coser([[1.24, 0.78, 3.5], [1.24, 0.8, 3.18], [1.24, 1.08, 2.95], [1.24, 1.12, 2.55], [1.24, 0.92, 2.14], [1.24, 0.5, 1.72]], F(1.24), pl); P.quad([0.56, 0.78, 3.5], [1.24, 0.78, 3.5], [1.24, 1.02, 3.5], [0.56, 1.02, 3.5], pl); hueco(P, 1.16, 2.6, 0.52, 0.58, 0.5);
    P.caja(0.92, 1.14, 3.32, 0.32, 0.26, 0.2, { ...cr, caras: { frente: FARO, izq: null } });
    // Cabina y camarote en una pieza, con copete aerodinámico.
    const x = 1.06, C2 = [[x - 0.06, 2.62, 1.28], [x - 0.06, 2.62, -0.95]], C3 = [[x - 0.2, 2.86, 1.08], [x - 0.2, 3.3, 0.2], [x - 0.2, 3.36, -0.95]];
    P.quad([x, 0.72, 1.5, 0.85], [x, 0.72, -0.95, 0.85], [x, 1.9, -0.95], [x, 1.9, 1.5], pin);
    const pa = [1.5, 1.42, 0.52, 0.0, -0.45, -0.95].map((z) => [x, 1.9, z]), pb = [1.28, 1.22, 0.5, 0.0, -0.45, -0.95].map((z) => [x - 0.06, 2.62, z]); [pl, VIDRIO, pl, VIDRIO, pl].forEach((o, i) => P.quad(pa[i], pa[i + 1], pb[i + 1], pb[i], o));
    P.coser(C2, C3, pl); P.coser(C3, [[0, 2.9, 1.14], [0, 3.36, 0.2], [0, 3.42, -0.95]], pl);
    const uF = lado > 0 ? 1 : 0; P.cara([[0, 1.98, 1.56], [x, 1.9, 1.5], [x - 0.06, 2.62, 1.28], [0, 2.66, 1.36]], { ...VIDRIO, uv: [[0.5, 1], [uF, 1], [uF, 0], [0.5, 0]] }); P.quad([0, 2.66, 1.36], [x - 0.06, 2.62, 1.28], [x - 0.2, 2.86, 1.08], [0, 2.9, 1.14], { color: [70, 72, 78] });
    P.quad([0.72, 0.9, 1.5], [x, 0.72, 1.5], [x, 1.9, 1.5], [0.78, 1.92, 1.5], pl); P.cara([[x, 0.72, -0.95], [0, 0.72, -0.95], [0, 3.42, -0.95], [x - 0.2, 3.36, -0.95], [x - 0.06, 2.62, -0.95], [x, 1.9, -0.95]], pl);
    junta(P, [[x, 1.9, 1.4], [x, 0.76, 1.4]]); junta(P, [[x, 1.9, 0.46], [x, 0.76, 0.46]]);
    P.quad([x + 0.006, 1.3, 1.5], [x + 0.006, 1.3, -0.95], [x + 0.006, 1.46, -0.95], [x + 0.006, 1.46, 1.5], cr);
    P.cilindro(0.98, 0.8, -1.12, 0.09, 0.09, 3.0, 5, { ...cr, tapa: { color: NEG } }); P.con({ x: 0.96, y: 0.62, z: -0.4, pitch: 90 }, () => P.cilindro(0, 0, 0, 0.28, 0.28, 1.5, 6, { ...cr })); P.disco(0.96, 0.62, -0.4, 0.28, 6, 'z', { color: ACERO, voltear: true, giro: 0.5 });
    P.quad([1.22, 0.2, -3.52], [0.62, 0.2, -3.52], [0.62, 1.0, -3.52], [1.22, 1.0, -3.52], { color: NEG }); lamina(P, -1, 0.26, 0.58, 0.76, 0.92, -3.61, -3.61, CALA);
    rueda(P, { x: 1.2, y: 0.52, z: 2.6, r: 0.52, ancho: 0.28, w: H.EJE_D, lados: 8 }); rueda(P, { x: 1.2, y: 0.52, z: -1.9, r: 0.52, ancho: 0.56, w: H.EJE_T, lados: 8 }); rueda(P, { x: 1.2, y: 0.52, z: -2.97, r: 0.52, ancho: 0.56, w: 0, lados: 8 });
    retrovisor(P, [1.02, 2.42, 1.42], 1.32, 1.86, 1.56, 0.19, 0.6);
  });
  lamina(P, 1, -0.57, 0.57, 0.86, 1.79, 3.436, 3.436, cr); lamina(P, 1, -0.47, 0.47, 0.94, 1.7, 3.448, 3.448, { ...PARRILLA, sombra: 0.8 });
  P.caja(0, 0.46, 3.52, 2.46, 0.34, 0.16, { ...cr, caras: { atras: null } }); placa(P, 0.54, 3.608, 1); P.caja(0, 0.62, -2.25, 0.8, 0.32, 2.7, { color: [48, 48, 52], caras: { frente: null } }); P.cilindro(0, 0.94, -2.42, 0.52, 0.46, 0.1, 5, { color: [84, 84, 88] }); guantera(P, [0, 2.02, 1.5], [1.0, 1.89, 1.49], 0.25, 0.5); for (const x of [-0.5, 0, 0.5]) lamina(P, 1, x - 0.07, x + 0.07, 2.72, 2.81, 1.335 - Math.abs(x) * 0.09, 1.29 - Math.abs(x) * 0.09, { color: AMBAR, sombra: 1 }); panza(P, 0.7, 0.4, 0.75, 3.2, -1.0);
  return cerrar(P, c);
}

/** Mototaxi: moto al frente, banca atrás y toldo de lona. */
function mototaxi() {
  const c = { L: 2.6, W: 1.36, H: 1.82, ejes: [1.0, -0.85], r: 0.26, asiento: [0, 1.32, 0.12] };
  const P = new Pieza(0.002, { luz: luzMovil, angulo: 50 }), pin = { w: 1, color: PINT, celda: 'pintura' }, pl = { w: 1, color: PINT }, fi = { color: [58, 58, 62] };
  P.espejo((_, lado) => {
    const uF = lado > 0 ? 1 : 0;
    // Trompa en cuña, estribo y salpicadera trasera.
    P.cara([[0, 0.36, 1.12, 0.85], [0.3, 0.36, 0.96, 0.85], [0.34, 0.98, 0.84], [0, 1.0, 0.98]], pl); P.quad([0.3, 0.36, 0.96, 0.85], [0.6, 0.34, 0.5, 0.85], [0.6, 0.86, 0.48], [0.34, 0.98, 0.84], pl); P.quad([0.6, 0.34, 0.5], [0, 0.34, 0.5], [0, 0.98, 0.6], [0.6, 0.86, 0.48], { w: 1, color: [120, 120, 122] });
    P.cara([[0, 1.0, 0.98], [0.34, 0.98, 0.84], [0.5, 1.6, 0.56], [0, 1.64, 0.66]], { ...VIDRIO, uv: [[0.5, 1], [uF, 1], [uF, 0], [0.5, 0]] });
    P.quad([0.6, 0.32, 0.5], [0.62, 0.32, -0.46], [0.62, 0.42, -0.46], [0.6, 0.42, 0.5], pl);
    P.coser([[0.62, 0.34, -0.42], [0.66, 0.34, -0.5], [0.67, 0.52, -0.64], [0.67, 0.6, -0.85], [0.67, 0.52, -1.06], [0.66, 0.36, -1.2], [0.62, 0.36, -1.32]], [[0.62, 0.82, -0.42], [0.64, 0.86, -1.3]], pin); hueco(P, 0.62, -0.85, 0.26, 0.33, 0.3);
    P.quad([0.64, 0.36, -1.32], [0, 0.36, -1.34], [0, 0.88, -1.32], [0.64, 0.86, -1.3], pin); P.quad([0.62, 0.42, -0.42], [0.62, 0.82, -0.42], [0, 0.82, -0.42], [0, 0.42, -0.42], fi);
    P.tubo([0.48, 0.96, 0.64], [0.52, 1.6, 0.52], 0.025, 3, fi); P.tubo([0.6, 0.8, -0.44], [0.54, 1.62, -0.44], 0.025, 3, fi);
    // Lona: techo con caída, cenefa clara, costado trasero y ventanita.
    const A = [[0.6, 1.62, 0.66], [0.62, 1.62, -1.24]], B = [[0.44, 1.76, 0.58], [0.46, 1.76, -1.16]], C = [[0, 1.82, 0.58], [0, 1.82, -1.14]]; P.quad(A[0], A[1], B[1], B[0], pl); P.quad(B[0], B[1], C[1], C[0], pl); P.quad([0, 1.66, 0.74], A[0], B[0], C[0], pl);
    P.quad([0.605, 1.52, 0.66], [0.625, 1.52, -0.86], [0.62, 1.62, -0.86], A[0], { color: [240, 226, 180], dobleCara: true });
    P.quad([0.63, 0.82, -0.86], [0.64, 0.86, -1.3], A[1], [0.61, 1.62, -0.86], pin); P.quad([0.64, 0.86, -1.3], [0, 0.88, -1.32], [0, 1.64, -1.26], A[1], pin); P.quad(A[1], [0, 1.64, -1.26], C[1], B[1], pl);
    // Forro: por los costados abiertos se ve el interior de la lona.
    { const o = { color: [150, 140, 116], sombra: 0.62 }, a = [0.6, 0.86, -1.28], b = [0.58, 1.6, -1.22], d = [0, 1.62, -1.24]; P.quad([0, 0.86, -1.3], a, b, d, o); P.quad(a, [0.61, 0.82, -0.87], [0.59, 1.6, -0.87], b, o); P.quad([0, 1.64, 0.62], d, b, [0.58, 1.6, 0.62], { ...o, sombra: 0.5 }); }
    P.cara([[0.3, 1.14, -1.318], [0, 1.14, -1.318], [0, 1.44, -1.296], [0.3, 1.44, -1.296]], { ...VIDRIO, uv: [[uF ? 0 : 1, 1], [0.5, 1], [0.5, 0], [uF ? 0 : 1, 0]] });
    lamina(P, -1, 0.42, 0.58, 0.5, 0.66, -1.338, -1.334, CALA);
    rueda(P, { x: 0.67, y: 0.26, z: -0.85, r: 0.26, ancho: 0.11, w: H.EJE_T, lados: 9 }); rueda(P, { x: 0.055, y: 0.26, z: 1.0, r: 0.26, ancho: 0.055, w: H.EJE_D, lados: 9 }); P.tubo([0, 1.02, 0.7], [0.34, 1.04, 0.6], 0.018, 3, { color: NEG });
  });
  P.caja(0, 0.28, -0.4, 1.16, 0.1, 1.8, { color: [50, 50, 54] }); P.caja(0, 0.38, 0.1, 0.36, 0.34, 0.5, { color: [44, 44, 48] }); const as = { color: [128, 38, 38] }; P.caja(0, 0.38, -0.86, 1.1, 0.34, 0.5, as); P.caja(0, 0.72, -1.16, 1.1, 0.5, 0.12, as);
  P.con({ y: 0.72, z: 0.98, pitch: 90 }, () => P.cilindro(0, 0, 0, 0.1, 0.13, 0.13, 7, { color: CROMO, tapa: false })); P.disco(0, 0.72, 1.11, 0.13, 7, 'z', { ...FARO_R, giro: -0.25 });
  placa(P, 0.52, -1.35, -1, 0.26, 0.13); return cerrar(P, c);
}

/** Motocicleta de trabajo: tanque de gota, asiento largo, faro redondo y parrilla. */
function moto() {
  const c = { L: 2.0, W: 0.74, H: 1.16, ejes: [0.66, -0.64], r: 0.3, asiento: [0, 1.5, -0.2] };
  const P = new Pieza(0.002, { luz: luzMovil, angulo: 58 }), pl = { w: 1, color: PINT }, fi = { color: [70, 72, 76] }, cr = { color: CROMO };
  P.espejo(() => {
    rueda(P, { x: 0.05, y: 0.3, z: 0.66, r: 0.3, ancho: 0.05, w: H.EJE_D }); rueda(P, { x: 0.065, y: 0.3, z: -0.64, r: 0.3, ancho: 0.065, w: H.EJE_T });
    P.tubo([0.085, 0.3, 0.66], [0.08, 0.96, 0.4], 0.025, 4, cr); P.tubo([0.1, 0.32, -0.64], [0.12, 0.74, -0.46], 0.024, 3, cr); P.tubo([0.09, 0.3, -0.64], [0.09, 0.34, 0.0], 0.024, 3, fi);
    // Tanque, costado y asiento.
    P.quad([0.13, 0.66, 0.32], [0.09, 0.66, -0.12], [0.11, 0.8, -0.14], [0.17, 0.85, 0.22], pl); P.quad([0.17, 0.85, 0.22], [0.11, 0.8, -0.14], [0, 0.86, -0.14], [0, 0.94, 0.17], pl); P.cara([[0, 0.7, 0.38], [0.13, 0.66, 0.32], [0.17, 0.85, 0.22], [0, 0.94, 0.17]], pl);
    P.quad([0.12, 0.52, -0.1], [0.1, 0.6, -0.72], [0.12, 0.75, -0.8], [0.13, 0.75, -0.12], pl);
    P.quad([0.13, 0.75, -0.1], [0.12, 0.76, -0.78], [0.1, 0.87, -0.76], [0.11, 0.83, -0.1], { color: NEG }); P.quad([0.11, 0.83, -0.1], [0.1, 0.87, -0.76], [0, 0.88, -0.76], [0, 0.84, -0.1], { color: [56, 56, 60] }); P.quad([0.12, 0.76, -0.78], [0, 0.76, -0.8], [0, 0.88, -0.76], [0.1, 0.87, -0.76], { color: NEG });
    P.tubo([0, 0.99, 0.37], [0.3, 1.04, 0.27], 0.017, 3, { color: NEG }); P.tubo([0.29, 1.04, 0.27], [0.38, 1.02, 0.18], 0.026, 4, { color: NEG }); P.tubo([0.24, 1.03, 0.29], [0.28, 1.14, 0.3], 0.01, 3, { color: NEG }); P.disco(0.29, 1.17, 0.29, 0.055, 6, 'z', { color: [140, 150, 160], voltear: true }); P.disco(0.29, 1.17, 0.295, 0.055, 6, 'z', { color: NEG });
    // Salpicaderas.
    P.coser([[0.06, 0.52, 0.95], [0.06, 0.63, 0.8], [0.06, 0.66, 0.6], [0.06, 0.6, 0.42]], [[0, 0.54, 0.97], [0, 0.66, 0.81], [0, 0.69, 0.6], [0, 0.63, 0.41]], pl); P.coser([[0.08, 0.68, -0.5], [0.08, 0.66, -0.82], [0.08, 0.5, -0.98]], [[0, 0.7, -0.5], [0, 0.68, -0.83], [0, 0.52, -1.0]], { color: NEG });
    P.tubo([0.09, 0.8, -0.74], [0.09, 0.84, -1.0], 0.012, 3, cr); P.quad([0.08, 0.7, -0.905], [0, 0.7, -0.905], [0, 0.79, -0.9], [0.08, 0.79, -0.9], { ...ROJA });
  });
  // Motor: cárter con sus tapas, cilindro de aletas echado al frente y un solo escape, del lado derecho.
  P.caja(0, 0.22, -0.02, 0.24, 0.2, 0.42, { color: [104, 106, 110], caras: { abajo: {} } }); P.espejo(() => P.disco(0.128, 0.32, -0.06, 0.085, 6, 'x', { color: [168, 170, 174] }));
  P.con({ y: 0.38, z: 0.1, pitch: 24 }, () => P.caja(0, 0, 0, 0.17, 0.27, 0.2, { celda: 'persiana', color: [168, 170, 172], uv: [0.02, 0.02, 0.4, 0.3], caras: { arriba: null } }));
  { const e = { color: [120, 122, 126] }, q = [[-0.05, 0.55, 0.28], [-0.1, 0.27, 0.27], [-0.13, 0.27, -0.24], [-0.14, 0.34, -0.92]]; P.tubo(q[0], q[1], 0.022, 3, e); P.tubo(q[1], q[2], 0.024, 3, e); P.tubo(q[2], q[3], 0.034, 5, { ...cr, r2: 0.05, puntas: true }); }
  P.disco(0, 0.93, 0.52, 0.095, 8, 'z', { ...FARO_R }); P.con({ y: 0.93, z: 0.52, pitch: -90 }, () => P.cilindro(0, 0, 0, 0.1, 0.05, 0.13, 6, { color: NEG })); P.caja(0, 0.5, -0.42, 0.15, 0.27, 0.62, { color: [44, 44, 48] });
  P.quad([-0.1, 0.845, -0.8], [0.1, 0.845, -0.8], [0.1, 0.85, -1.0], [-0.1, 0.85, -1.0], { color: [80, 82, 86], dobleCara: true }); lamina(P, -1, -0.09, 0.09, 0.55, 0.67, -0.99, -0.94, PLACA);
  return cerrar(P, c);
}

/** Llanta de bicicleta: aro delgado y rayos; se ve a través. */
function aro(P, x, y, z, r, w, lados = 12) {
  const A = (i, q, X) => { const t = (i / lados) * 2 * Math.PI; return [X, y + q * Math.sin(t), z - q * Math.cos(t)]; }, o = { w, color: GOMA, sombra: 0.8 }, g = 0.017;
  for (let i = 0; i < lados; i++) { P.quad(A(i, r, x + g), A(i, r, x - g), A(i + 1, r, x - g), A(i + 1, r, x + g), o); P.quad(A(i, r - 0.045, x + g), A(i, r, x + g), A(i + 1, r, x + g), A(i + 1, r - 0.045, x + g), o); P.quad(A(i, r, x - g), A(i, r - 0.045, x - g), A(i + 1, r - 0.045, x - g), A(i + 1, r, x - g), o); }
  for (let i = 0; i < 3; i++) { const t = i * Math.PI / 3 + 0.2, s = Math.sin(t), k = Math.cos(t), a = 0.007, q = r - 0.03; P.quad([x, y - s * q - k * a, z + k * q - s * a], [x, y + s * q - k * a, z - k * q - s * a], [x, y + s * q + k * a, z - k * q + s * a], [x, y - s * q + k * a, z + k * q + s * a], { w, color: [190, 192, 196], sombra: 0.9, dobleCara: true }); }
}
/** Asiento de bicicleta: nariz al frente, ancho atrás. */
function sillin(P, y, z) { const o = { color: NEG }; P.cara([[-0.025, y, z + 0.16], [0.025, y, z + 0.16], [0.1, y + 0.012, z - 0.1], [-0.1, y + 0.012, z - 0.1]], o); P.quad([0.1, y - 0.05, z - 0.1], [-0.1, y - 0.05, z - 0.1], [-0.1, y + 0.012, z - 0.1], [0.1, y + 0.012, z - 0.1], o); P.espejo(() => P.quad([0.025, y - 0.04, z + 0.16], [0.1, y - 0.05, z - 0.1], [0.1, y + 0.012, z - 0.1], [0.025, y, z + 0.16], o)); }
/** Bicicleta de barrio: cuadro de diamante, canastilla y salpicaderas. */
function bici() {
  const c = { L: 1.78, W: 0.6, H: 1.06, ejes: [0.55, -0.52], r: 0.335, asiento: [0, 1.55, -0.18] };
  const P = new Pieza(0.002, { luz: luzMovil, angulo: 70 }), pl = { w: 1, color: PINT }, cr = { color: CROMO }, t = (a, b, r, o) => P.tubo(a, b, r, 3, o);
  aro(P, 0, 0.335, 0.55, 0.335, H.EJE_D); aro(P, 0, 0.335, -0.52, 0.335, H.EJE_T);
  t([0, 0.3, 0], [0, 0.78, 0.36], 0.024, pl); t([0, 0.3, 0], [0, 0.82, -0.18], 0.022, pl); t([0, 0.76, -0.16], [0, 0.82, 0.36], 0.022, pl); t([0, 0.72, 0.385], [0, 1.0, 0.31], 0.018, cr); t([0, 0.8, -0.17], [0, 0.94, -0.21], 0.015, cr);
  P.espejo(() => {
    t([0.045, 0.335, -0.52], [0.015, 0.76, -0.16], 0.012, pl); t([0.045, 0.335, -0.52], [0.02, 0.3, 0], 0.013, pl); t([0.045, 0.335, 0.55], [0.03, 0.76, 0.38], 0.014, pl); t([0, 0.99, 0.32], [0.26, 1.02, 0.24], 0.014, cr); t([0.25, 1.02, 0.25], [0.29, 1.01, 0.12], 0.02, { color: NEG }); t([0.14, 0.72, 0.42], [0.14, 0.98, 0.36], 0.007, cr);
    t([0.02, 0.3, 0], [0.09, 0.2, 0.08], 0.011, cr);
  });
  sillin(P, 0.95, -0.24); P.caja(0, 0.72, 0.55, 0.34, 0.24, 0.26, { celda: 'malla', capa: CAPA.RECORTE, color: [150, 152, 156], uv: [0, 0, 0.42, 0.3], sombra: 0.8, caras: { arriba: null, abajo: { uv: [0, 0, 0.42, 0.32] } } });
  for (const z0 of [0.55, -0.52]) { const g = z0 > 0 ? [58, 95, 132] : [15, 60, 105], A = (d, x) => { const q = d * Math.PI / 180; return [x, 0.335 + Math.sin(q) * 0.365, z0 - Math.cos(q) * 0.365]; }; for (let i = 0; i < 2; i++) P.quad(A(g[i], 0.035), A(g[i], -0.035), A(g[i + 1], -0.035), A(g[i + 1], 0.035), { w: 1, color: PINT, dobleCara: true }); }
  P.disco(0.045, 0.3, 0, 0.085, 7, 'x', { ...cr, dobleCara: true }); lamina(P, -1, -0.035, 0.035, 0.56, 0.64, -0.9, -0.88, ROJA); P.disco(0, 0.79, 0.695, 0.05, 6, 'z', FARO_R);
  return cerrar(P, c);
}
/** Triciclo de carga: cajón al frente sobre dos ruedas y media bicicleta atrás. */
function triciclo() {
  const c = { L: 2.25, W: 1.04, H: 1.06, ejes: [0.55, -0.78], r: 0.33, asiento: [0, 1.55, -0.52] };
  const P = new Pieza(0.002, { luz: luzMovil, angulo: 60 }), pin = { w: 1, color: PINT, celda: 'pintura' }, pl = { w: 1, color: PINT }, cr = { color: CROMO }, t = (a, b, r, o) => P.tubo(a, b, r, 3, o);
  aro(P, 0, 0.33, -0.78, 0.33, H.EJE_T, 10); P.espejo(() => aro(P, 0.5, 0.33, 0.55, 0.33, H.EJE_D, 9));
  // Cajón de lámina abierto, con tablas al piso y huacales.
  const x = 0.44, z0 = 1.12, z1 = -0.02, y0 = 0.42, y1 = 0.8, d = { color: [140, 140, 142], w: 1, dobleCara: false }; P.caja(0, y0, (z0 + z1) / 2, x * 2, y1 - y0, z0 - z1, { ...pin, caras: { arriba: null } }); P.quad([-x + 0.02, 0.5, z0 - 0.02], [x - 0.02, 0.5, z0 - 0.02], [x - 0.02, 0.5, z1 + 0.02], [-x + 0.02, 0.5, z1 + 0.02], { celda: 'madera' });
  for (const [a, b] of [[[x, z1], [x, z0]], [[-x, z0], [-x, z1]], [[x, z0], [-x, z0]], [[-x, z1], [x, z1]]]) { const k = (p) => [p[0] - Math.sign(p[0]) * 0.02, p[1] + (p[1] === z0 ? -0.02 : 0.02)], [A, B] = [k(a), k(b)]; P.quad([A[0], 0.5, A[1]], [B[0], 0.5, B[1]], [B[0], y1, B[1]], [A[0], y1, A[1]], d); }
  { const e = (a, b) => [a * x, y1, b], i = (a, b) => [a * (x - 0.02), y1, b + (b > 0 ? -0.02 : 0.02)]; for (const [a, b] of [[[-1, z0], [1, z0]], [[1, z0], [1, z1]], [[1, z1], [-1, z1]], [[-1, z1], [-1, z0]]]) P.quad(e(...a), e(...b), i(...b), i(...a), pl); }
  P.caja(-0.2, 0.5, 0.76, 0.4, 0.4, 0.56, { celda: 'huacal' }); P.caja(0.2, 0.5, 0.4, 0.38, 0.3, 0.5, { celda: 'huacal' });
  t([0, 0.42, 0], [0, 0.32, -0.3], 0.024, pl); t([0, 0.32, -0.3], [0, 0.84, -0.48], 0.022, pl); t([0, 0.54, -0.02], [0, 0.78, -0.46], 0.022, pl); t([0, 0.8, -0.47], [0, 0.95, -0.52], 0.015, cr); t([-0.38, 1.02, -0.1], [0.38, 1.02, -0.1], 0.018, cr);
  P.espejo(() => { t([0.045, 0.33, -0.78], [0.015, 0.78, -0.46], 0.012, pl); t([0.045, 0.33, -0.78], [0.02, 0.32, -0.3], 0.013, pl); t([0.36, 0.78, 0.0], [0.36, 1.03, -0.1], 0.016, cr); lamina(P, -1, 0.29, 0.41, 0.46, 0.54, -0.03, -0.03, ROJA); lamina(P, 1, 0.26, 0.38, 0.62, 0.72, 1.128, 1.128, FARO); t([0.02, 0.32, -0.3], [0.09, 0.22, -0.22], 0.011, cr); });
  sillin(P, 0.96, -0.55); P.disco(0.045, 0.32, -0.3, 0.085, 7, 'x', { ...cr, dobleCara: true });
  return cerrar(P, c);
}

export const VEHICULOS = {
  tsuru: () => tsuru(), vocho, taxi, deportivo, superdeportivo, camioneta, combi, vagoneta, pickup, patrulla, pesero, camion,
  camion_caja: camionCaja, trailer, ambulancia, mototaxi, moto, bici, triciclo,
};
