// Mallas de los personajes 3D estilo PS1 (personajes.p3d) y visor de poses.
// Antes hay que correr `python personajes.py`, que deja la textura y salida/personajes_uv.json.
// Uso: node personajes.mjs [--solo nombre,nombre] [--fila] [--hojas] [--cerca] [--caras] [--juego]
//   --fila = alineación de todos   --hojas = todas las poses de cada uno   --cerca / --caras = acercamientos
//   --juego = 640x360 con la cámara y los mipmaps del juego
// Cada modelo es una sola malla; `w` = hueso del vértice. Los codos y rodillas son un anillo inclinado sobre la
// bisectriz de la articulación: el mismo triángulo usa vértices de dos huesos y por eso nunca se abre un hueco.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { Malla, CAPA, SOL, norma, cruz, resta, escribirKit, leerPng, escribirPng, dibujar, leerP3d, objetosDeP3d, compactar } from './p3d.mjs';

const AQUI = path.dirname(fileURLToPath(import.meta.url));
const SALIDA = path.join(AQUI, 'salida');
const DESTINO = path.join(AQUI, '..', '..', 'app', 'src', 'main', 'assets', 'WORLD3D', 'personajes.p3d');
const RUTA_UV = path.join(SALIDA, 'personajes_uv.json');
/** Falta si solo se corre gente.mjs, que trae sus propias medidas. */
const UV = fs.existsSync(RUTA_UV) ? JSON.parse(fs.readFileSync(RUTA_UV, 'utf8')) : { lado: 1024, cols: { torso: [1], pierna: [1], brazo: [1] } };

// ── Secciones: puntos [x, z] en orden antihorario visto desde arriba (iguales a las de personajes.py) ─────────
const SEC_CUERPO = [[-1, 0], [-.6, 1], [.6, 1], [1, 0], [.6, -1], [-.6, -1], [-1, 0]];
const SEC_BRAZO = [[-1, 0], [-.5, .87], [.5, .87], [1, 0], [.5, -.87], [-.5, -.87], [-1, 0]];
// Puño y bastilla: casi rectangulares, del tamaño exacto de la mano y del zapato, para que tapen la boca de la tela.
const SEC_PUNO = [[-.80, 0], [-.76, .80], [.76, .80], [.80, 0], [.76, -.80], [-.76, -.80], [-.80, 0]];
const SEC_PIE = [[-.77, 0], [-.74, .92], [.74, .92], [.77, 0], [.74, -.92], [-.74, -.92], [-.77, 0]];
const OCHO = Array.from({ length: 9 }, (_, i) => { const a = (-157.5 + 45 * i) * Math.PI / 180; return [Math.sin(a), Math.cos(a)]; });
const acumula = (cols) => { const t = cols.reduce((a, b) => a + b, 0); let s = 0; return [0, ...cols.map((c) => (s += c) / t)]; };
const U_TORSO = acumula(UV.cols.torso), U_PIERNA = acumula(UV.cols.pierna), U_BRAZO = acumula(UV.cols.brazo);
const mz = (a, b, t) => a + (b - a) * t, G = Math.PI / 180;

/**
 * Luz horneada de un personaje. No es la del mundo (sol fijo del sur-poniente): el personaje gira y la luz va pegada a
 * él, así que aquí manda la luz de arriba, con el frente y la espalda parejos y un costado apenas más claro.
 */
function luz(n) {
  return .82 + .20 * Math.max(0, n[1]) - .24 * Math.max(0, -n[1]) + .10 * Math.max(0, n[2]) + .08 * Math.max(0, -n[2]) + .05 * n[0] * Math.sign(SOL[0]);
}

/** Acumula triángulos con hueso por vértice y los pasa a la Malla con luz suave (normales promediadas por grupo). */
class Figura {
  constructor(parches, lado = UV.lado) { this.t = []; this.p = parches; this.lado = lado; this.grupo = 0; }
  /** Punto (fx, fy) 0..1 dentro de un parche -> uv de la textura (0 y 1 = centro del texel de la orilla). */
  uv(parche, fx, fy) {
    const r = this.p[parche]; if (!r) throw new Error(`Falta el parche ${parche}`);
    return [(r[0] + .5 + fx * (r[2] - 1)) / this.lado, (r[1] + .5 + fy * (r[3] - 1)) / this.lado];
  }
  nuevoGrupo() { return ++this.grupo; }
  /** o: g = grupo de luz suave, ao = 3 factores de sombra, brillo = alfa del vértice (0..255, luz propia). */
  tri(p, uv, w, o = {}) { this.t.push({ p, uv, w: Array.isArray(w) ? w : [w, w, w], g: o.g ?? 0, ao: o.ao ?? [1, 1, 1], brillo: o.brillo }); }
  /** p0 abajo-izq, p1 abajo-der, p2 arriba-der, p3 arriba-izq (visto de afuera). */
  quad(p, uv, w, o = {}) {
    // o.cruza = partir por la otra diagonal (lado derecho reflejado), para que la textura se doble igual que en el izquierdo
    const W = Array.isArray(w) ? w : [w, w, w, w], a = o.ao ?? [1, 1, 1, 1];
    for (const t of o.cruza ? [[0, 1, 3], [1, 2, 3]] : [[0, 1, 2], [0, 2, 3]]) this.tri(t.map((i) => p[i]), t.map((i) => uv[i]), t.map((i) => W[i]), { ...o, ao: t.map((i) => a[i]) });
  }
  /** Quad con el parche completo o el rectángulo [x0, y0, x1, y1] de él. */
  cara(parche, p, w, o = {}) { const [a, b, c, d] = o.uv ?? [0, 0, 1, 1]; this.quad(p, [[a, d], [c, d], [c, b], [a, b]].map(([x, y]) => this.uv(parche, x, y)), w, o); }
  /**
   * Tubo de anillos (de arriba abajo). anillos = [{ p: puntos en orden antihorario visto desde arriba, v, w, ao }].
   * `us` = u de cada columna, o us[anillo][faceta] = [u izquierda, u derecha] si cada faceta es un trapecio aparte.
   * espejo = true para el lado derecho (los puntos ya vienen reflejados). reves = cara interior.
   */
  tubo(parche, us, anillos, o = {}) {
    const g = o.g ?? this.nuevoGrupo(), trap = Array.isArray(us[0]), de = (x, c, no) => (Array.isArray(x) ? x[c] : x ?? no);
    for (let j = 0; j + 1 < anillos.length; j++) {
      const A = anillos[j], B = anillos[j + 1];
      for (let k = 0; k + 1 < A.p.length; k++) {
        if (o.salta?.(j, k)) continue;
        const [i, d] = o.espejo || o.reves ? [k + 1, k] : [k, k + 1];
        const q = (R, c) => ({ p: R.p[c], uv: this.uv(parche, trap ? us[R === A ? j : j + 1][k][c - k] : us[c], de(R.v, c)), w: de(R.w, c), ao: de(R.ao, c, 1) * (o.ao ?? 1) });
        const V = [q(B, i), q(B, d), q(A, d), q(A, i)];
        this.quad(V.map((x) => x.p), V.map((x) => x.uv), V.map((x) => x.w), { g, ao: V.map((x) => x.ao), cruza: !!o.espejo, brillo: o.brillo });
      }
    }
    return g;
  }
  aMalla() {
    const m = new Malla(.002), N = new Map(), red = (p) => p.map((x) => Math.round(x * 500));
    const llave = (p, g) => `${g}|${red(p)}`;
    this.t = this.t.filter(({ p }) => { const a = p.map((q) => red(q).join()); return a[0] !== a[1] && a[1] !== a[2] && a[0] !== a[2]; });
    for (const t of this.t) {
      const n = cruz(resta(t.p[1], t.p[0]), resta(t.p[2], t.p[0]));
      for (const p of t.p) { const k = llave(p, t.g), s = N.get(k) ?? [0, 0, 0]; N.set(k, [s[0] + n[0], s[1] + n[1], s[2] + n[2]]); }
    }
    for (const t of this.t) m.capas[CAPA.SOLIDO].push(...t.p.map((p, i) => {
      const f = t.brillo ? t.ao[i] : luz(norma(N.get(llave(p, t.g)))) * t.ao[i], c = Math.max(0, Math.min(255, Math.round(255 * f)));
      return m._vert(p, t.w[i], t.uv[i][0], t.uv[i][1], c, c, c, t.brillo ?? 0);
    }));
    return m;
  }
}

const anillo = (sec, cx, cy, cz, rx, rz, incl = 0) => sec.map(([sx, sz]) => [cx + sx * rx, cy + sz * incl, cz + sz * rz]);
const reflejo = (ps) => ps.map(([x, y, z]) => [-x, y, z]);
const redondea = (x, k = 1000) => Math.round(x * k) / k;
function modelo(F, huesos, datos = {}) {
  const malla = F.aMalla();
  return { malla, huesos: huesos.map((q) => ({ p: q.p.map((x) => redondea(x)), padre: q.padre })), datos: { alto: redondea(malla.limites()[1][1], 100), mochila: false, ...datos } };
}

// ── Cuerpo base ──────────────────────────────────────────────────────────────
const BASE = {
  alto: 1.76, cabeza: .345,                 // alto a la coronilla y de la cabeza con pelo
  hombro: .162, pecho: .172, cadera: .154,  // medios anchos: punta del trapecio, pecho y borde de la ropa
  fondo: .114, panza: .112,                 // medios fondos: pecho y borde
  // Anillo del pecho: [bajo la barbilla, medio ancho, z] del costado, de las esquinas del frente y de las de la espalda.
  // No es plano: así una sola vuelta de caras alcanza para el pecho (o el busto), la cintura y los omóplatos.
  talle: { lado: .250, frente: .215, espalda: .195, xF: .106, xE: .112 },
  brazo: .060, muneca: .043, rodilla: .070, tobillo: .066, mano: 1.08, pie: 1,
  dobladillo: .87,                          // y del borde de la chamarra
};

function humano(nombre, cfg = {}) {
  const c = { ...BASE, ...cfg, talle: { ...BASE.talle, ...cfg.talle } }, U = UV.personajes[c.arte ?? nombre], F = new Figura(U.p), cab = U.cabeza;
  const e = c.alto / 1.76, Y = (y) => y * e;
  const yNuca = c.alto - c.cabeza;                            // altura de la barbilla
  const hx = c.hombro + .024;
  const J = {
    cadera: [0, Y(.88), 0], cuello: [0, yNuca + .01, 0],
    hombro: [hx, yNuca - .102, -.004], codo: [hx + .026, yNuca - .336, -.014], muneca: [hx + .038, yNuca - .548, .012],
    muslo: [.084, Y(.875), 0], rodilla: [.088, Y(.475), .012], tobillo: [.093, Y(.105), -.012],
  };
  const an = cabeza(F, c, cab);
  if (c.sombrero) sombrero(F, an, c.sombrero);
  if (c.casco) casco(F, an, c.casco);
  if (c.visera) visera(F, an, c.visera);

  // Torso: cuello (más alto atrás, se mete en la nuca), hombros, pecho y borde de la ropa. El anillo de los hombros sube en
  // la espalda (trapecio) y en las puntas, para que del cuello al brazo haya una curva y no una rampa.
  const VT = UV.vt, yD = Y(c.dobladillo), Q = c.talle, porY = [yNuca - .098, yNuca - .285, yD];
  const vT = (y) => (y > porY[1] ? mz(VT[1], VT[2], (porY[0] - y) / (porY[0] - porY[1])) : mz(VT[2], VT[3], (porY[1] - y) / (porY[1] - porY[2])));
  const boca = anillo(SEC_CUERPO, 0, yNuca + .044, .002, .064, .062, -.024).map((q, i) => (i % 3 ? q : [q[0], q[1] + .026, q[2]]));
  if (!cab.melena && !c.sinCuello) F.quad([1, 2, 4, 5].map((i) => boca[i]), [[.41, .96], [.43, .96], [.43, .98], [.41, .98]].map((q) => F.uv('cabeza', ...q)), 0, { ao: [.4, .4, .62, .62] });   // cuello, por si la cabeza se agacha
  const pecho = SEC_CUERPO.map(([sx, sz]) => (sz === 0 ? [sx * c.pecho, yNuca - Q.lado, -.002] : sz > 0 ? [Math.sign(sx) * Q.xF, yNuca - Q.frente, .002 + c.fondo + (c.busto ?? 0)] : [Math.sign(sx) * Q.xE, yNuca - Q.espalda, .002 - c.fondo * .93]));
  F.tubo('torso', UV.uTorso, [
    { p: boca, v: VT[0], w: 0, ao: .74 },
    { p: SEC_CUERPO.map(([sx, sz], i) => [sx * c.hombro, yNuca - .098 + UV.alza[i], sz > 0 ? c.fondo * .62 : sz * c.fondo * .72 - .002]), v: UV.alza.map((d) => VT[1] - d / .55), w: 0 },
    { p: pecho, v: pecho.map((q) => vT(q[1])), w: 0, ao: [.80, 1, 1, .80, 1, 1, .80] },
    { p: anillo(SEC_CUERPO, 0, yD, .002, c.cadera, c.panza), v: VT[3], w: 0, ao: [.88, .97, .97, .88, .97, .97, .88] },
  ]);
  if (c.falda) falda(F, c, yD, Y, c.falda);

  // Piernas: el anillo de arriba es de la cadera (pliegue alto al frente, bajo atrás), el de la rodilla del muslo y el
  // del tobillo de la espinilla. Atrás se agrega el "asiento" que cierra entre la chamarra y el pliegue.
  // Las caras del muslo que tapa la ropa no se dibujan: todas con falda a la rodilla, las de atrás con abrigo a la rodilla.
  const oculto = c.falda && Y(c.falda.y) < J.rodilla[1] ? { falda: 0, abrigo: 3 }[c.falda.tipo] ?? 9 : 9;
  for (const s of [1, -1]) {
    const h = s > 0 ? 6 : 8, R = s > 0 ? (p) => p : reflejo, espejo = s < 0, g = F.nuevoGrupo();
    const yA = yD + .036, yB = Y(.80), yT = J.tobillo[1] - .012, v = (y) => Math.max(0, (yA - y) / (yA - yT)), pz = c.panza - .010, xc = c.cadera;
    const xs = [0, 0, xc * .56, xc - .014, xc * .56, 0, 0], ys = [yB - .01, yA, yA, Y(.87), yB, yB, yB - .01];
    const cad = SEC_CUERPO.map(([, sz], i) => [xs[i], ys[i], sz * pz]);
    F.tubo('pierna', U_PIERNA, [
      { p: R(cad), v: ys.map(v), w: 0, ao: [.6, .85, .88, .88, .9, .8, .6] },
      { p: R(anillo(SEC_CUERPO, J.rodilla[0], J.rodilla[1], J.rodilla[2], c.rodilla, c.rodilla * 1.08, -.045)), v: SEC_CUERPO.map(([, sz]) => v(J.rodilla[1] - .045 * sz)), w: h, ao: [.8, 1, 1, 1, 1, 1, .8] },
      { p: R(anillo(SEC_PIE, J.tobillo[0], yT, J.tobillo[2], c.tobillo, c.tobillo * 1.12)), v: 1, w: h + 1, ao: [.75, .9, .9, .9, .9, .9, .75] },
    ], { espejo, g, salta: (j, k) => j === 0 && k >= oculto });
    if (!c.falda || c.falda.tipo === 'mandil') {                  // la falda y el abrigo ya lo tapan
      const top = [3, 4, 5].map((i) => [xs[i], yA, i === 3 ? 0 : -pz]), low = [3, 4, 5].map((i) => cad[i]);
      F.tubo('pierna', U_PIERNA.slice(3, 6), [{ p: R(top), v: 0, w: 0, ao: .8 }, { p: R(low), v: [3, 4, 5].map((i) => v(ys[i])), w: 0, ao: [.88, .9, .8] }], { espejo, g });
    }
    zapato(F, s, [J.tobillo[0], yT, J.tobillo[2]], h + 1, e * c.pie, c.suela ?? 0, c.tobillo);
  }

  // Brazos: domo del hombro, codo inclinado, muñeca y mano.
  for (const s of [1, -1]) {
    const h = s > 0 ? 2 : 4, R = s > 0 ? (p) => p : reflejo, g = F.nuevoGrupo(), espejo = s < 0, [H, C, M] = [J.hombro, J.codo, J.muneca];
    const a0 = R(anillo(SEC_BRAZO, H[0], H[1] + .014, H[2], c.brazo * 1.08, c.brazo * 1.16).map(([x, y, z]) => [x, y - (x - H[0]) * .16, z]));   // el deltoides cae hacia afuera
    F.tubo('brazo', U_BRAZO, [
      { p: a0, v: .11, w: h, ao: [.72, .9, 1, 1, 1, .9, .72] },
      { p: R(anillo(SEC_BRAZO, C[0], C[1], C[2], c.brazo * .90, c.brazo * 1.0, .034)), v: SEC_BRAZO.map(([, z]) => .55 - z * .07), w: h, ao: [.8, 1, 1, 1, 1, 1, .8] },
      { p: R(anillo(SEC_PUNO, M[0], M[1], M[2], c.muneca * 1.10, c.muneca * 1.18)), v: 1, w: h + 1, ao: [.75, .95, .95, .95, .95, .95, .75] },
    ], { g, espejo });
    const punta = R([[H[0] - .012, H[1] + .042, H[2]]])[0];
    for (let i = 0; i < 6; i++) {
      const [a, b] = espejo ? [i + 1, i] : [i, i + 1];
      F.tri([a0[a], a0[b], punta], [F.uv('brazo', U_BRAZO[a], .11), F.uv('brazo', U_BRAZO[b], .11), F.uv('brazo', (U_BRAZO[a] + U_BRAZO[b]) / 2, .005)], h, { g });
    }
    mano(F, s, M, h + 1, c.muneca / .047 * c.mano, 1, c.muneca);
  }

  for (const [f, o] of c.piezas ?? []) f(F, { c, J, Y, yNuca, an, yD }, o);
  const huesos = [
    { p: J.cadera, padre: -1 }, { p: J.cuello, padre: 0 },
    { p: J.hombro, padre: 0 }, { p: J.codo, padre: 2 }, { p: reflejo([J.hombro])[0], padre: 0 }, { p: reflejo([J.codo])[0], padre: 4 },
    { p: J.muslo, padre: 0 }, { p: J.rodilla, padre: 6 }, { p: reflejo([J.muslo])[0], padre: 0 }, { p: reflejo([J.rodilla])[0], padre: 8 },
  ];
  if (c.fijo) {                                                 // brazo izquierdo doblado y pegado al torso: siempre carga el escudo
    const r = Array.from({ length: 10 }, (_, i) => c.fijo[i] ?? [0, 0, 0]), q = poser(huesos, { r, dy: 0, dz: 0 }), si = (w) => w === 2 || w === 3;
    for (const t of F.t) { t.p = t.p.map((p, i) => (si(t.w[i]) ? q(p, t.w[i]) : p)); t.w = t.w.map((w) => (si(w) ? 0 : w)); }
  }
  return modelo(F, huesos, { mochila: !!c.piezas?.some(([f, o]) => f === mochila && !o.chaleco) });
}

/** Cabeza de 5 anillos medidos en el sprite (frente, perfil y espalda), con coronilla, quijada y nariz. */
function cabeza(F, c, cab) {
  const k = c.cabeza, g = F.nuevoGrupo(), desde = c.sombrero || c.casco ? 1 : 0;
  const an = cab.p.map((f, j) => ({ p: f.map(([x, y, z]) => [x * k, c.alto - y * k, z * k]), v: cab.v[j], w: 1, ao: [1, 1, .98, .92, .82][j] }));
  F.tubo('cabeza', cab.u, an, { g, salta: (j) => j < desde });
  if (!desde) {
    const r = an[0].p, zc = (r[3][2] + r[0][2]) / 2, hz = (r[3][2] - r[0][2]) / 2 / .97, hx = r[5][0] / .95, punta = [0, c.alto, zc];
    const uvT = (p) => F.uv('coronilla', .5 + (p[0] / hx) * .46, .5 + ((p[2] - zc) / hz) * .46);
    for (let i = 0; i < 8; i++) F.tri([r[i], r[i + 1], punta], [uvT(r[i]), uvT(r[i + 1]), uvT(punta)], 1, { g });
  }
  // Por abajo: la quijada siempre; con melena también el pelo de atrás, todo hacia un punto de la nuca (el cuello lo tapa).
  const q = an[4].p, mel = cab.melena, N = mel ? [0, q[3][1] + .004, -.035] : q[0];
  for (let i = mel ? 0 : c.sinNariz ? 1 : 2; i < (mel ? 8 : c.sinNariz ? 7 : 5); i++) {
    const piel = i > 1 && i < 5 && !c.sinNariz, u = piel ? .42 : .92;
    F.tri([N, q[i + 1], q[i]], [u, u + .012, u - .012].map((x) => F.uv('cabeza', x, piel ? .97 : .90)), 1, { ao: piel ? [.42, .62, .62] : [.45, .6, .6] });
  }
  if (c.sinNariz) return an;
  // Nariz: dos triángulos con la misma textura de la cara (por debajo se ve la cara, no hace falta base).
  const [r2, r3] = [an[2], an[3]], [y2, y3] = [r2.p[3][1], r3.p[3][1]], f = (y) => (y2 - y) / (y2 - y3);
  const z = (y) => mz(r2.p[3][2], r3.p[3][2], f(y)), a = (c.narizAncho ?? .020) * k / .34;
  const uvC = (p) => { const t = f(p[1]), [i, d] = [0, 1].map((n) => mz(cab.u[2][3][n], cab.u[3][3][n], t)); return F.uv('cabeza', mz(i, d, .5 + p[0] / (2 * mz(r2.p[4][0], r3.p[4][0], t))), mz(r2.v, r3.v, t)); };
  const yT = mz(y2, y3, .02), yB = mz(y2, y3, .74), P = [0, yT, z(yT) - .002], L = [-a, yB, z(yB) - .003], R = [a, yB, z(yB) - .003], T = [0, yB + .008, z(yB) + (c.nariz ?? .020)];
  F.tri([L, T, P], [L, T, P].map(uvC), 1, { ao: [.95, 1.04, 1] }); F.tri([T, R, P], [T, R, P].map(uvC), 1, { ao: [1.04, .95, 1] });
  return an;
}

function zapato(F, s, [cx, yB, cz], w, e, suela, tob) {
  const g = F.nuevoGrupo(), X = (x) => s * x, L = .300 * e, z0 = -.100 * e, a = .054 * e, y1 = yB + .004, bx = .73 * tob, bz = 1.02 * tob;
  // perfil: talón, empeine y punta. u del parche "zap": 0 = talón, 1 = punta.
  const zP = z0 + L * .97, yP = .058 * e + suela;
  const P = { t0: [0, z0 + .004], t1: [y1, cz - bz], e1: [y1, cz + bz], p1: [yP, zP], p0: [0, zP + .008] };
  const pt = (k, d) => [X(cx + d * (k === 't1' || k === 'e1' ? bx : k[0] === 'p' ? a * .88 : a)), P[k][0], P[k][1]];
  const uvL = (k) => F.uv('zap', Math.max(0, Math.min(1, (P[k][1] - z0) / L)), k === 't1' || k === 'e1' ? .02 : k === 'p1' ? .45 : .98);
  const ks = ['p0', 't0', 't1', 'e1', 'p1'];
  for (const d of [1, -1]) for (let i = 1; i < 4; i++) {
    const q = d * s > 0 ? [ks[0], ks[i], ks[i + 1]] : [ks[0], ks[i + 1], ks[i]];
    F.tri(q.map((k) => pt(k, d)), q.map(uvL), w, { g, ao: q.map((k) => (P[k][0] ? 1 : .82)) });
  }
  const I = s > 0 ? -1 : 1, D = -I;                           // izquierda y derecha vistas de frente
  const cara = (p, n, uv, o) => F.quad(p.map(([k, d]) => pt(k, d)), uv.map((q) => F.uv(n, ...q)), w, o);
  cara([['p1', I], ['p1', D], ['e1', D], ['e1', I]], 'zapF', [[.1, .70], [.9, .70], [.85, .02], [.15, .02]], { g });
  cara([['p0', I], ['p0', D], ['p1', D], ['p1', I]], 'zapF', [[.08, .98], [.92, .98], [.9, .70], [.1, .70]], { g });
  cara([['t0', D], ['t0', I], ['t1', I], ['t1', D]], 'zap', [[.02, .98], [.16, .98], [.16, .02], [.02, .02]], { g });
  cara([['t0', I], ['t0', D], ['p0', D], ['p0', I]], 'zap', [[.30, .80], [.70, .80], [.70, .86], [.30, .86]], { ao: [1.1, 1.1, 1.1, 1.1] });
}

/** Mano de mitón: caja que se afina hacia los dedos; la palma mira al muslo. */
function mano(F, s, M, w, k, largo = 1, puno) {
  const g = F.nuevoGrupo(), y0 = M[1] + .002, y1 = M[1] - .150 * k * largo, cx = M[0], [ax, az] = puno ? [.88 * puno / k, .944 * puno / k] : [.0355, .040];
  const P = (x, y, z) => [s * (cx + x * k), y, M[2] + z * k];
  const A = [P(ax, y0, az), P(ax, y0, -az), P(-ax, y0, -az), P(-ax, y0, az)];
  const B = [P(.019, y1, .044), P(.019, y1, -.026), P(-.021, y1, -.026), P(-.021, y1, .044)];
  const cara = (i, j, ui, uj) => {
    const [a, b, ua, ub] = s > 0 ? [i, j, ui, uj] : [j, i, uj, ui];
    F.quad([B[a], B[b], A[b], A[a]], [[ua, .97], [ub, .97], [ub, .03], [ua, .03]].map((q) => F.uv('mano', ...q)), w, { g });
  };
  cara(0, 1, .66, .02); cara(1, 2, .10, .02); cara(2, 3, .02, .66); cara(3, 0, .70, .98);
  F.quad((s > 0 ? [0, 3, 2, 1] : [1, 2, 3, 0]).map((i) => B[i]), [[.6, .8], [.6, .95], [.1, .95], [.1, .8]].map((q) => F.uv('mano', ...q)), w, { g, ao: [.8, .8, .8, .8] });
}

// ── Piezas extra ─────────────────────────────────────────────────────────────
/**
 * Falda ('falda'), abrigo abierto al frente ('abrigo') o mandil ('mandil', solo el frente). Es una sola tela que nace justo
 * en el borde del torso (sin escalón). La orilla de abajo va con cada muslo (6 y 8) y el centro con la cadera: al caminar la
 * tela se estira entre las piernas, no se parte en dos ni la atraviesan.
 */
function falda(F, c, yD, Y, o) {
  const y1 = Y(o.y), k = o.vuelo ?? 1.2, U = U_TORSO, f = o.abre ?? .24, t = .3, g = F.nuevoGrupo();
  const uF = (x) => mz(U[1], U[2], .5 + x / 1.2), uA = (x) => mz(U[4], U[5], .5 - x / 1.2);     // u de un punto del frente o de atrás
  // [x, z, u]: antihorario visto desde arriba. El costado derecho lleva la costura (u = 0 y 1).
  const der = [[-1, 0, U[0]], [-.6, 1, U[1]]], izq = [[.6, 1, U[2]], [1, 0, U[3]]], atras = [[.6, -1, U[4]], [0, -1, uA(0)], [-.6, -1, U[5]], [-1, 0, U[6]]];
  const S = { falda: [...der, [0, 1, uF(0)], ...izq, ...atras], abrigo: [[f, 1, uF(f)], ...izq, ...atras, der[1], [-f, 1, uF(-f)]],
    mandil: [[-mz(1, .6, t), t, mz(U[0], U[1], t)], der[1], [-.2, 1, uF(-.2)], [.2, 1, uF(.2)], izq[0], [mz(1, .6, t), t, mz(U[3], U[2], t)]] }[o.tipo];
  const w = (x) => (x > .05 ? 6 : x < -.05 ? 8 : 0), u = S.slice(1).map((q, i) => [S[i][0] === -1 && S[i][2] > .5 ? 0 : S[i][2], q[2]]);
  const A = { p: S.map(([x, z]) => [x * c.cadera, yD, .002 + z * c.panza]), v: 0, w: 0, ao: S.map(([x]) => .97 - .09 * Math.max(0, Math.abs(x) - .6) / .4) };   // la misma luz que el borde del torso
  const D = { p: S.map(([x, z]) => [x * c.cadera * k, y1, .002 + z * c.panza * k * (x ? 1 : 1.05)]), v: 1, w: S.map(([x]) => w(x)), ao: 1 };
  F.tubo('fal', [u, u], [A, D], { g });
  if (o.tipo === 'mandil') { F.tubo('fal', [u, u], [A, D], { reves: true, ao: .50 }); return; }     // revés del mandil
  const n = S.length - 1, uv = (x) => F.uv('fal', uA(x / 9), .5), C = [0, y1 + .05, 0], sombra = (q, W) => F.tri(q, q.map(([x]) => uv(x)), W, { ao: [.4, .4, .4] });
  if (o.tipo === 'falda') { for (let i = 0; i < n; i++) sombra([C, D.p[i + 1], D.p[i]], [0, D.w[i + 1], D.w[i]]); return; }                   // fondo oscuro, por si se ve desde los pies
  for (const [i, j, q] of [[4, 0, [4, 1, 2, 3]], [n, 4, [4, 5, 6, 7]]]) {                          // forro: cierra por dentro, entre las piernas
    F.quad([D.p[i], D.p[j], A.p[j], A.p[i]], [[-.04, 1], [.04, 1], [.04, 0], [-.04, 0]].map(([x, v]) => F.uv('fal', uA(x), v)), [D.w[i], D.w[j], 0, 0], { ao: [.55, .55, .45, .45] });
    const B = i === 4 ? [4, 3, 2, 1, 0] : [4, 8, 7, 6, 5]; for (let m = 1; m < 4; m++) sombra([D.p[B[0]], D.p[B[m]], D.p[B[m + 1]]], [D.w[B[0]], D.w[B[m]], D.w[B[m + 1]]]);
  }
}

/** z de la parte de atrás de la cabeza a la altura y (para pegarle chongos, colas y trenzas). */
function nuca(an, y) {
  for (let j = 0; j < 4; j++) { const [a, b] = [an[j].p[0], an[j + 1].p[0]]; if (y <= a[1] && y >= b[1]) return mz(a[2], b[2], (a[1] - y) / (a[1] - b[1])); }
  return an[y > an[0].p[0][1] ? 0 : 4].p[0][2];
}

/** Medidas de la cabeza en el anillo de la frente: [altura, centro z, medio ancho, medio fondo]. */
const frente = (an) => { const r = an[1].p; return [r[0][1], (r[3][2] + r[0][2]) / 2, r[5][0] / .95, (r[3][2] - r[0][2]) / 2 / .97]; };

/** Sombrero de ala: copa hundida arriba y ala levantada a los lados. an = anillos de la cabeza. */
function sombrero(F, an, o) {
  const [yF, zc, ax, az] = frente(an), y = yF + (o.y ?? 0), rx = ax * (o.rx ?? 1.06), rz = az * (o.rz ?? 1.06), g = F.nuevoGrupo(), LX = rx + o.ala, LZ = rz + o.ala * (o.largo ?? 1);
  const P = OCHO.map(([x, z]) => [x * LX, y + (o.levanta ?? .03) * x * x - (o.cae ?? .012) * z * z, zc + z * LZ]), C = [0, y + .004, zc];
  const uv = (p) => F.uv('ala', .5 + p[0] / LX * .49, .5 + (p[2] - zc) / LZ * .49);
  for (let i = 0; i < 8; i++) { F.tri([P[i], P[i + 1], C], [P[i], P[i + 1], C].map(uv), 1, { g }); F.tri([P[i + 1], P[i], C], [P[i + 1], P[i], C].map(uv), 1, { ao: [.62, .62, .5] }); }
  const t = o.punta ?? .80, base = OCHO.map(([x, z]) => [x * rx, y - .004, zc + z * rz]), alto = OCHO.map(([x, z]) => [x * rx * t, y + o.copa - (o.pellizco ?? .012) * Math.max(0, z), zc + z * rz * t]);
  const h = F.tubo('copa', OCHO.map((_, i) => i / 8), [{ p: alto, v: 0, w: 1 }, { p: base, v: 1, w: 1, ao: .86 }]), D = [0, y + o.copa - (o.hunde ?? .03), zc];
  for (let i = 0; i < 8; i++) F.tri([alto[i], alto[i + 1], D], [alto[i], alto[i + 1], D].map((p) => F.uv('ala', .5 + p[0] / rx * .3, .5 + (p[2] - zc) / rz * .3)), 1, { g: h + 1000, ao: [1, 1, .72] });
}

/** Casco de obra: domo con ceja alrededor y visera corta al frente. */
function casco(F, an, o) {
  const [yF, zc, ax, az] = frente(an), rx = ax + .016, rz = az + .016, y = yF - .012, g = F.nuevoGrupo(), U = OCHO.map((_, i) => i / 8);
  const A = OCHO.map(([x, z]) => [x * rx * .78, y + o.alto * .72, zc + z * rz * .80]), B = OCHO.map(([x, z]) => [x * rx, y, zc + z * rz]);
  const C = OCHO.map(([x, z]) => [x * (rx + .022), y - .008 - (z > .5 ? .010 : 0), zc + z * (rz + .022) + (z > .5 ? .045 : 0)]), T = [0, y + o.alto, zc];
  F.tubo('copa', U, [{ p: A, v: .22, w: 1 }, { p: B, v: .80, w: 1 }], { g });
  for (let i = 0; i < 8; i++) F.tri([A[i], A[i + 1], T], [F.uv('copa', U[i], .22), F.uv('copa', U[i + 1], .22), F.uv('copa', (U[i] + U[i + 1]) / 2, 0)], 1, { g });
  F.tubo('copa', U, [{ p: B, v: .84, w: 1, ao: .92 }, { p: C, v: 1, w: 1 }]);
  for (let i = 0; i < 8; i++) F.tri([C[i + 1], C[i], [0, y + .01, zc]], [U[i + 1], U[i], U[i]].map((u) => F.uv('copa', u, .95)), 1, { ao: [.6, .6, .4] });
}

/** Visera de gorra: sale del anillo de la frente. */
function visera(F, an, o) {
  const r = an[1].p.map((p, i) => p.map((x, k) => mz(x, an[2].p[i][k], o.t ?? 0))), L = o.largo ?? .075, cae = o.cae ?? .016, y = o.y ?? 0, q = [2, 3, 4, 5].map((i) => [r[i][0] * 1.01, r[i][1] + y, r[i][2] + .002]);
  const a = [q[1][0] * .92, q[1][1] - cae, q[1][2] + L], b = [q[2][0] * .92, q[2][1] - cae, q[2][2] + L], [ux, uy] = o.uv ?? [.42, .10];
  const uv = (p) => F.uv('cabeza', ux + p[0] * .30, uy + (p[2] - q[1][2]) * .6);
  // Por dentro la orilla recta queda metida en la frente: con cuatro triángulos se ve la misma silueta.
  for (const t of [[q[0], a, b], [q[0], b, q[3]]]) { F.tri(t, t.map(uv), 1, { ao: [1.02, 1.08, 1.02] }); const i = [t[0], t[2], t[1]]; F.tri(i, i.map(uv), 1, { ao: [.55, .55, .55] }); }
}

function mochila(F, { c, yNuca }, o) {
  const W = o.ancho ?? .135, H = o.alto ?? .40, D = o.fondo ?? .15, y1 = yNuca - (o.baja ?? .10), y0 = y1 - H, z0 = -c.fondo * (o.mete ?? .42), zB = -c.fondo * .80;
  const A = [[-W, y0 + .02, z0], [W, y0 + .02, z0], [W, y1, z0], [-W, y1, z0]];
  const B = [[-W * .84, y0, zB - D], [W * .84, y0, zB - D], [W * .78, y1 - .055, zB - D * .86], [-W * .78, y1 - .055, zB - D * .86]];
  const q = (p, n, uv, ao) => F.quad(p, uv.map((t) => F.uv(n, ...t)), 0, { ao });
  // visto por detrás, +x queda a la izquierda
  q([B[1], B[0], B[3], B[2]], 'moc', [[.04, .97], [.96, .97], [.92, .12], [.08, .12]]);
  q([B[0], A[0], A[3], B[3]], 'mocL', [[.03, .97], [.97, .97], [.97, .02], [.12, .12]], [.9, .8, .85, .95]);
  q([A[1], B[1], B[2], A[2]], 'mocL', [[.97, .97], [.03, .97], [.12, .12], [.97, .02]], [.8, .9, .95, .85]);
  q([B[2], B[3], A[3], A[2]], 'moc', [[.08, .12], [.92, .12], [.9, .01], [.1, .01]]);
  q([A[1], A[0], B[0], B[1]], 'moc', [[.1, .9], [.9, .9], [.9, .98], [.1, .98]], [.7, .7, .7, .7]);
}

/** Cola de caballo: huso de 3 caras, con la arista hacia la nuca. filas = [y desde la coronilla, z desde la nuca, medio ancho, medio fondo, v]. */
function cola(F, { c, an }, o) {
  const g = F.nuevoGrupo(), E = [[0, 1.15], [1, -.75], [-1, -.75]], zN = Math.min(...an.map((r) => r.p[0][2])), Q = o.filas.map(([y, z, a, b, v]) => ({ y: c.alto - y, z: zN + z, a, b, v }));
  const pt = (q, i) => [E[i][0] * q.a, q.y, q.z + E[i][1] * q.b];
  for (const [i, d, n] of [[0, 1, 'colaL'], [1, 2, 'cola'], [2, 0, 'colaL']]) {                   // izquierda, atrás, derecha
    const u = i === 0 ? [1, 0] : [0, 1];                                                         // en el perfil, el frente es la derecha del parche
    for (let j = 0; j + 1 < Q.length; j++) {
      const [A, B] = [Q[j], Q[j + 1]], uv = (x, v) => F.uv(n, x, v);
      if (!A.a) F.tri([pt(B, i), pt(B, d), pt(A, i)], [uv(u[0], B.v), uv(u[1], B.v), uv(.5, A.v)], 1, { g });
      else if (!B.a) F.tri([pt(B, i), pt(A, d), pt(A, i)], [uv(.5, B.v), uv(u[1], A.v), uv(u[0], A.v)], 1, { g });
      else F.quad([pt(B, i), pt(B, d), pt(A, d), pt(A, i)], [uv(u[0], B.v), uv(u[1], B.v), uv(u[1], A.v), uv(u[0], A.v)], 1, { g });
    }
  }
}

/** Chongo: media bola facetada pegada atrás de la cabeza. */
function chongo(F, { c, an }, o) {
  const g = F.nuevoGrupo(), y = c.alto - o.y, z0 = Math.max(nuca(an, y + o.ry * .5), nuca(an, y - o.ry * .5)) + .006, S = Array.from({ length: 7 }, (_, i) => { const a = (30 + 60 * i) * G; return [Math.cos(a), Math.sin(a)]; });
  const P = (k, z) => S.map(([x, t]) => [x * o.rx * k, y + t * o.ry * k, z0 + z]), A = P(1, 0), B = P(.62, -o.rz), uv = (p) => F.uv('chongo', .5 - p[0] / o.rx * .48, .5 - (p[1] - y) / o.ry * .48);
  for (let i = 0; i < 6; i++) { const q = [A[i + 1], A[i], B[i], B[i + 1]]; F.quad(q, q.map(uv), 1, { g }); }
  for (let i = 1; i < 5; i++) { const q = [B[0], B[i + 1], B[i]]; F.tri(q, q.map(uv), 1, { g }); }
}

/** Trenzas: dos prismas de 3 caras que salen de atrás de las orejas y caen al frente, sobre el pecho. */
function trenzas(F, { yNuca, c }, o) {
  for (const s of [1, -1]) {
    const g = F.nuevoGrupo(), T = [[-1, -.6], [0, 1], [1, -.6], [-1, -.6]], r = ([x, y, z], a, b) => T.map(([i, k]) => [s * x + i * a, y, z + k * b]);
    const A = r([.074, yNuca + .135, -.046], .026, .030), B = r([.114, yNuca - .058, .056], .032, .030), P = [s * .098, yNuca - (o.largo ?? .27), c.fondo + .030];
    F.tubo('trenza', [0, .5, 1, 0], [{ p: A, v: 0, w: 1 }, { p: B, v: .5, w: 1 }], { g });
    for (let i = 0; i < 3; i++) F.tri([P, B[i + 1], B[i]], [F.uv('trenza', .5, 1), F.uv('trenza', [.5, 1, 0][i], .5), F.uv('trenza', [0, .5, 1][i], .5)], 1, { g });
  }
}

/**
 * Caja con el parche `bol` en la cara grande: bolsas al costado (hueso 0) o portafolio (mano). m = [grueso x, alto, largo z].
 * cuna = la espalda sale en diagonal de la orilla de atrás al cuerpo: cierra por todos lados con menos triángulos.
 */
function bolsa(F, _, { p, m, w = 0, parche = 'bol', sin = '', cuna }) {
  const [a, h, l] = m.map((x) => x / 2), [x, y, z] = p, t = .86, q = (i, j, k) => [x + i * a * (j > 0 ? t : 1), y + j * h, z + k * l * (j > 0 ? t : 1)];
  const cara = (n, ps, uv, ao) => { if (!sin.includes(n)) F.cara(parche, ps, w, { uv, ao: Array(4).fill(ao) }); };
  cara('d', [q(-1, -1, -1), q(-1, -1, 1), q(-1, 1, 1), q(-1, 1, -1)], [0, 0, 1, 1], 1);
  if (cuna) {
    cara('c', [q(1, -1, 1), q(-1, -1, -1), q(-1, 1, -1), q(1, 1, 1)], [.55, 0, 0, 1], .86);
    F.tri([q(-1, 1, -1), q(-1, 1, 1), q(1, 1, 1)], [[.2, .02], [.8, .02], [.8, .12]].map((t) => F.uv(parche, ...t)), w);
    if (cuna > 1) F.tri([q(-1, -1, 1), q(-1, -1, -1), q(1, -1, 1)], [[.7, .9], [.3, .9], [.7, .96]].map((t) => F.uv(parche, ...t)), w, { ao: [.6, .6, .6] });
    return cara('f', [q(-1, -1, 1), q(1, -1, 1), q(1, 1, 1), q(-1, 1, 1)], [.70, .06, .84, .84], .92);
  }
  cara('i', [q(1, -1, 1), q(1, -1, -1), q(1, 1, -1), q(1, 1, 1)], [1, 0, 0, 1], .85);
  cara('f', [q(-1, -1, 1), q(1, -1, 1), q(1, 1, 1), q(-1, 1, 1)], [.70, .06, .84, .84], .92);
  cara('a', [q(1, -1, -1), q(-1, -1, -1), q(-1, 1, -1), q(1, 1, -1)], [.16, .06, .30, .84], .92);
  cara('s', [q(-1, 1, 1), q(1, 1, 1), q(1, 1, -1), q(-1, 1, -1)], [.2, .02, .8, .12], 1);
  cara('b', [q(-1, -1, -1), q(1, -1, -1), q(1, -1, 1), q(-1, -1, 1)], [.2, .9, .8, .98], .6);
}

/** Escudo curvo del granadero, fijo al torso delante del lado izquierdo, y tolete en la mano derecha. */
function escudo(F, { Y, J }) {
  const [y0, y1] = [Y(.62), Y(1.38)], X = [[.075, .296], [.262, .312], [.440, .222]];
  for (const d of [0, 1]) for (let i = 0; i < 2; i++) {
    const [a, b] = d ? [X[i + 1], X[i]] : [X[i], X[i + 1]], u = d ? [(i + 1) / 2, i / 2] : [i / 2, (i + 1) / 2], z = 0;
    F.cara(d ? 'escudoR' : 'escudo', [[a[0], y0, a[1] + z], [b[0], y0, b[1] + z], [b[0], y1, b[1] + z], [a[0], y1, a[1] + z]], 0, { uv: [u[0], 0, u[1], 1], ao: d ? [.72, .72, .85, .85] : [.95, .95, 1.05, 1.05] });
  }
  const [x, y, z] = [-J.muneca[0], J.muneca[1] - .085, J.muneca[2]], T = [[-1, -.6], [0, 1], [1, -.6], [-1, -.6]].map(([a, b]) => [a * .019, b * .019]);
  const R = (t) => T.map(([a, b]) => [x + a, y + .10 - t * .20 + b * .8, z - .16 + t * .46 + b * .6]);
  F.tubo('zap', [.3, .34, .38, .42], [{ p: R(0), v: .5, w: 5 }, { p: R(1), v: .6, w: 5 }]);
  for (const [t, i] of [[0, [0, 1, 2]], [1, [0, 2, 1]]]) F.tri(i.map((k) => R(t)[k]), [.30, .34, .32].map((u) => F.uv('zap', u, .6)), 5);
}

/** Capa corta de luchador, fija al torso: tres paños por fuera y por dentro. */
function capa(F, { c, yNuca, Y }, o) {
  const S = [[1, -.12], [.6, -1], [-.6, -1], [-1, -.12]], A = (y, rx, rz) => S.map(([x, z]) => [x * rx, y, z * rz]);
  const R = [{ p: A(yNuca - .050, c.hombro * .94, c.fondo + .022), v: 0, w: 0 }, { p: A(yNuca - .30, c.pecho + .040, c.fondo + .055), v: .45, w: 0 }, { p: A(Y(o.y), c.pecho + .085, c.fondo + .125), v: 1, w: 0 }], us = [0, .3, .7, 1];
  F.tubo('capa', us, R);
  F.tubo('capa', [.02, .03, .03, .02], R.map((r) => ({ ...r, v: .5 })), { reves: true, ao: .62 });
}

/** Robot flotante: casco, torso, brazos y una base sin piernas sobre un halo. Usa los 10 huesos de siempre. */
function robot() {
  const U = UV.personajes.robot, F = new Figura(U.p), c = { alto: 1.62, cabeza: .46, sinNariz: true }, yN = c.alto - c.cabeza;
  const J = { cadera: [0, .50, 0], cuello: [0, yN + .03, 0], hombro: [.232, yN - .100, 0], codo: [.268, yN - .300, -.006], muneca: [.272, yN - .460, .022], muslo: [.09, .46, 0], rodilla: [.09, .26, 0] };
  const an = cabeza(F, c, U.cabeza);
  // discos de los oídos
  for (const s of [1, -1]) {
    const g = F.nuevoGrupo(), y = c.alto - .635 * c.cabeza, x0 = an[2].p[5][0] - .045, z0 = -.074, r = .088;
    const P = (x, k) => Array.from({ length: 7 }, (_, i) => { const a = s * i * 60 * G; return [s * x, y + r * k * Math.sin(a) * 1.15, z0 + r * k * Math.cos(a)]; }), A = P(x0 - .055, 1), B = P(x0 + .068, .84);
    const uv = (p) => F.uv('disco', .5 + (p[2] - z0) / r * .46, .5 - (p[1] - y) / r * .40);
    for (let i = 0; i < 6; i++) { const q = [A[i + 1], A[i], B[i], B[i + 1]]; F.quad(q, q.map(uv), 1, { g, ao: [.72, .72, .95, .95] }); }
    for (let i = 1; i < 5; i++) { const q = [B[0], B[i + 1], B[i]]; F.tri(q, q.map(uv), 1, { g: g + .5 }); }
  }
  const VT = UV.vt, sube = (ps) => ps.map((q, i) => [q[0], q[1] + UV.alza[i] * .6, q[2]]);
  F.tubo('torso', UV.uTorso, [
    { p: anillo(SEC_CUERPO, 0, yN + .045, 0, .100, .100), v: VT[0], w: 0, ao: .7 }, { p: sube(anillo(SEC_CUERPO, 0, yN - .085, 0, .178, .132)), v: UV.alza.map((d) => VT[1] - d / .55), w: 0 },
    { p: anillo(SEC_CUERPO, 0, yN - .32, 0, .186, .150), v: VT[2], w: 0, ao: [.8, 1, 1, .8, 1, 1, .8] }, { p: anillo(SEC_CUERPO, 0, .47, 0, .196, .160), v: 1, w: 0, ao: .85 }]);
  const uB = acumula(UV.cols.base), B = (y, r, v, ao) => ({ p: OCHO.map(([x, z]) => [x * r, y, z * r * .92]), v, w: 0, ao });
  F.tubo('base', uB, [B(.540, .200, 0, .9), B(.375, .292, .56, 1), B(.225, .172, 1, .72)]);
  const uH = OCHO.map((_, i) => i / 8), halo = [B(.262, .196, 0), B(.130, .184, .5)], g = F.tubo('halo', uH, halo, { brillo: 255 });
  for (let i = 0; i < 8; i++) F.tri([halo[1].p[i + 1], halo[1].p[i], [0, .045, 0]], [uH[i + 1], uH[i], .5].map((u, k) => F.uv('halo', u, k < 2 ? .5 : 1)), 0, { g, brillo: 255 });
  for (const s of [1, -1]) {
    const h = s > 0 ? 2 : 4, R = s > 0 ? (p) => p : reflejo, gb = F.nuevoGrupo(), espejo = s < 0, [H, C, M] = [J.hombro, J.codo, J.muneca], a0 = R(anillo(SEC_BRAZO, H[0], H[1] - .004, 0, .088, .094));
    F.tubo('brazo', U_BRAZO, [{ p: a0, v: .16, w: h, ao: [.72, .9, 1, 1, 1, .9, .72] }, { p: R(anillo(SEC_BRAZO, C[0], C[1], C[2], .066, .070, .034)), v: SEC_BRAZO.map(([, z]) => .72 - z * .05), w: h, ao: [.8, 1, 1, 1, 1, 1, .8] },
      { p: R(anillo(SEC_PUNO, M[0], M[1], M[2], .078, .084)), v: 1, w: h + 1, ao: [.75, .95, .95, .95, .95, .95, .75] }], { g: gb, espejo });
    const t = R([[H[0] - .008, H[1] + .070, 0]])[0];
    for (let i = 0; i < 6; i++) { const [a, b] = espejo ? [i + 1, i] : [i, i + 1]; F.tri([a0[a], a0[b], t], [F.uv('brazo', U_BRAZO[a], .16), F.uv('brazo', U_BRAZO[b], .16), F.uv('brazo', (U_BRAZO[a] + U_BRAZO[b]) / 2, .005)], h, { g: gb }); }
    mano(F, s, [M[0], M[1] + .022, M[2]], h + 1, 1.62, .66);
  }
  return modelo(F, [{ p: J.cadera, padre: -1 }, { p: J.cuello, padre: 0 }, { p: J.hombro, padre: 0 }, { p: J.codo, padre: 2 }, { p: reflejo([J.hombro])[0], padre: 0 }, { p: reflejo([J.codo])[0], padre: 4 },
    { p: J.muslo, padre: 0 }, { p: J.rodilla, padre: 6 }, { p: reflejo([J.muslo])[0], padre: 0 }, { p: reflejo([J.rodilla])[0], padre: 8 }]);
}

/** Gato de cuatro patas. Huesos: 0 cuerpo, 1 cabeza, 2 patas delanteras, 3 traseras, 4 cola. */
function gato() {
  const F = new Figura(UV.personajes.gato.p), HEX = [-90, -30, 30, 90, 150, 210, 270].map((a) => [Math.cos(a * G), Math.sin(a * G)]), u6 = [0, 1, 2, 3, 4, 5, 6].map((i) => i / 6);
  const A = (z, y, rx, ry, incl = 0) => HEX.map(([a, b]) => [a * rx, y + b * ry, z + b * incl]);
  const tapa = (n, p, uvs, w, o = {}, rev = false) => { for (let i = 1; i < 5; i++) { const q = rev ? [0, i + 1, i] : [0, i, i + 1]; F.tri(q.map((k) => p[k]), q.map((k) => uvs[k]), w, o); } };
  // cuerpo: del pecho (adelante) a la grupa
  const C = [A(.152, .192, .036, .044, .012), A(.082, .176, .056, .068), A(-.055, .172, .058, .060), A(-.140, .182, .060, .068), A(-.196, .196, .034, .040, -.012)], vs = [0, .2, .58, .85, 1], g = F.nuevoGrupo();
  F.tubo('lomo', u6, C.map((p, j) => ({ p, v: vs[j], w: 0, ao: [.72, .85, 1, 1, 1, .85, .72] })), { g });
  tapa('lomo', C[0], u6.map((u) => F.uv('lomo', u, 0)), 0, { g }); tapa('lomo', C[4], u6.map((u) => F.uv('lomo', u, 1)), 0, { g }, true);
  // cabeza: la cara se proyecta de frente; de la mitad para atrás lleva pelo
  const cy = .262, k = [A(.112, cy - .004, .036, .034), A(.160, cy, .058, .050), A(.198, cy - .008, .046, .036), A(.226, cy - .017, .019, .015)], gc = F.nuevoGrupo();
  F.tubo('lomo', u6.map((u) => .5 + (u - .5) * .55), [{ p: k[1], v: .30, w: 1 }, { p: k[0], v: .55, w: 1, ao: .9 }], { g: gc });
  tapa('lomo', k[0], u6.map((u) => F.uv('lomo', .5 + (u - .5) * .55, .6)), 1, { g: gc }, true);
  const uvC = (p) => F.uv('cara', .5 + p[0] / .122, .5 - (p[1] - cy) / .106), fr = (P, Q) => { for (let i = 0; i < 6; i++) { const q = [Q[i], Q[i + 1], P[i + 1], P[i]]; F.quad(q, q.map(uvC), 1, { g: gc }); } };
  fr(k[2], k[1]); fr(k[3], k[2]); tapa('cara', k[3], k[3].map(uvC), 1, { g: gc });
  for (const s of [1, -1]) {
    const a = [s * .016, cy + .040, .150], b = [s * .055, cy + .020, .146], t = [s * .046, cy + .098, .140], f = s > 0 ? [a, b, t] : [b, a, t], z = [s * .034, cy + .026, .122], at = s > 0 ? [[b, z, t], [z, a, t]] : [[z, b, t], [a, z, t]];
    F.tri(f, [[.1, 1], [.9, 1], [.5, .05]].map((q) => F.uv('oreja', ...q)), 1); for (const q of at) F.tri(q, [[.05, .3], [.2, .3], [.1, 0]].map((v) => F.uv('oreja', ...v)), 1, { ao: [.8, .8, .9] });
  }
  // patas: [x, z] de cada anillo de arriba abajo; las traseras llevan el corvejón hacia atrás
  const pata = (s, w, filas) => {
    const E = [[-1, 0], [0, 1], [1, 0], [0, -1], [-1, 0]], [y0, x0, z0, a0, b0] = filas.at(-1), S = E.map(([a, b]) => [s * x0 + a * a0, y0, z0 + b * b0]);
    for (const t of [[0, 2, 1], [0, 3, 2]]) F.tri(t.map((i) => S[i]), [.4, .5, .6].map((u) => F.uv('pata', u, .95)), w, { ao: [.8, .8, .8] });
    F.tubo('pata', [0, .25, .5, .75, 1], filas.map(([y, x, z, rx, rz, v]) => ({ p: E.map(([a, b]) => [s * x + a * rx, y, z + b * rz]), v, w, ao: v < .1 ? .8 : 1 })));
  };
  for (const s of [1, -1]) {
    pata(s, 2, [[.165, .030, .092, .021, .030, 0], [.030, .033, .096, .013, .015, .62], [0, .034, .106, .016, .026, 1]]);
    pata(s, 3, [[.190, .034, -.132, .026, .046, 0], [.075, .040, -.168, .014, .020, .42], [0, .040, -.146, .016, .030, 1]]);
  }
  const T = [[-1, -.6], [0, 1], [1, -.6], [-1, -.6]], q = (y, z, r) => T.map(([a, b]) => [a * r, y + b * r * .5, z - b * r * .8]), D = [q(.212, -.186, .017), q(.226, -.262, .016), q(.300, -.300, .015)], gt = F.nuevoGrupo();
  F.tubo('cola', [0, .33, .66, 1], D.map((p, i) => ({ p: [...p].reverse(), v: [0, .4, .75][i], w: 4 })), { g: gt });
  for (let i = 0; i < 3; i++) F.tri([D[2][i + 1], D[2][i], [0, .372, -.276]], [F.uv('cola', .6, .75), F.uv('cola', .2, .75), F.uv('cola', .5, 1)], 4, { g: gt });
  return modelo(F, [{ p: [0, .175, 0], padre: -1 }, { p: [0, .225, .128], padre: 0 }, { p: [0, .150, .092], padre: 0 }, { p: [0, .165, -.135], padre: 0 }, { p: [0, .210, -.180], padre: 0 }]);
}

// ── Personajes ───────────────────────────────────────────────────────────────
const DAMA = {
  hombro: .152, pecho: .130, cadera: .164, fondo: .100, panza: .112, busto: .022, brazo: .053, muneca: .039, rodilla: .066, tobillo: .058, mano: 1.02, pie: .93,
  talle: { lado: .360, frente: .200, espalda: .300, xF: .094, xE: .080 },
};
const PERSONAJES = {
  escomboy: { alto: 1.76, cabeza: .355, piezas: [[mochila, {}]] },
  escomgirl: { ...DAMA, alto: 1.70, cabeza: .345, piezas: [[mochila, { alto: .37, baja: .13, ancho: .122, mete: .2 }], [cola, { filas: [[.050, .040, 0, 0, 0], [.150, -.036, .074, .062, .26], [.310, -.058, .070, .054, .66], [.468, -.046, 0, 0, 1]] }]] },
  lazaro: { alto: 1.74, panza: .122, falda: { tipo: 'abrigo', y: .56, vuelo: 1.20, abre: .30 } },
  estudiante: { alto: 1.77, piezas: [[mochila, {}]] },
  profesor: { alto: 1.75, panza: .128, piezas: [[bolsa, { p: [-.262, .555, .01], m: [.075, .27, .38], w: 5 }]] },
  alumno_rojo: { alto: 1.78, piezas: [[mochila, {}]] },
  alumna_verde: { ...DAMA, alto: 1.70, piezas: [[mochila, { ancho: .124, mete: .2 }]] },
  vendedor: { alto: 1.75, falda: { tipo: 'mandil', y: .52, vuelo: 1.12 } },
  atleta: { ...DAMA, alto: 1.72, piezas: [[mochila, { ancho: .124, mete: .2 }]] },
  trenzas: { ...DAMA, alto: 1.71, sinCuello: true, piezas: [[trenzas, {}], [bolsa, { p: [-.162, .80, -.098], m: [.10, .19, .19], cuna: 1 }]] },
  lentes: { ...DAMA, alto: 1.68, cabeza: .35, piezas: [[mochila, { ancho: .124, mete: .2 }]] },
  bata: { ...DAMA, alto: 1.72, falda: { tipo: 'abrigo', y: .462, vuelo: 1.24, abre: .24 }, piezas: [[bolsa, { p: [-.186, .81, .055], m: [.062, .22, .15], cuna: 1 }]] },
  profesora: { ...DAMA, alto: 1.70, piezas: [[bolsa, { p: [-.162, .81, -.100], m: [.10, .20, .20], cuna: 2 }]] },
  evacuado: { alto: 1.77 },
  paramedica: { ...DAMA, alto: 1.72, hombro: .176, pecho: .168, cadera: .172, piezas: [[chongo, { y: .215, z: -.118, rx: .078, ry: .070, rz: .062 }]] },
  paramedico: { alto: 1.76, piezas: [[bolsa, { p: [-.165, .80, -.120], m: [.11, .25, .22] }]] },
  prankedy: { alto: 1.76, sombrero: { ala: .085, copa: .125, levanta: .022, cae: .010, punta: .82 } },
  policia: { alto: 1.76, visera: { t: .42 }, piezas: [[mochila, { chaleco: true, ancho: .150, alto: .36, fondo: .062, baja: .062 }]] },
  granadero: { alto: 1.80, hombro: .196, pecho: .190, cadera: .178, fondo: .124, panza: .126, brazo: .066, rodilla: .084, fijo: { 2: [.36, 0, .06], 3: [-1.76, 0, .06] }, piezas: [[escudo, {}]] },
  zombi: { alto: 1.76, falda: { tipo: 'mandil', y: .60, vuelo: 1.10 } },
  zombi_alumno: { alto: 1.76, piezas: [[mochila, {}]] },
  senora: { ...DAMA, tobillo: .056, alto: 1.68, hombro: .164, pecho: .170, cadera: .194, fondo: .122, panza: .146, busto: .030, brazo: .060, muneca: .042, talle: { lado: .340, frente: .205, espalda: .280, xF: .108, xE: .104 }, falda: { tipo: 'falda', y: .42, vuelo: 1.06 }, piezas: [[chongo, { y: .215, z: -.118, rx: .074, ry: .068, rz: .058 }]] },
  abuelo: { alto: 1.70, hombro: .164, panza: .142, cadera: .162, dobladillo: .84, sombrero: { ala: .080, copa: .115, levanta: .030, cae: .014, punta: .78 } },
  obrero: { alto: 1.75, casco: { alto: .135 }, pie: 1.05 },
  luchador: { alto: 1.78, hombro: .202, pecho: .200, cadera: .164, fondo: .138, panza: .116, brazo: .080, muneca: .054, rodilla: .080, tobillo: .070, talle: { lado: .215, frente: .205, espalda: .180, xF: .126, xE: .132 }, piezas: [[capa, { y: .80 }]] },
  taquero: { alto: 1.72, hombro: .176, pecho: .186, cadera: .184, fondo: .130, panza: .164, brazo: .066, muneca: .046, visera: { t: .42, uv: [.17, .12] }, falda: { tipo: 'mandil', y: .52, vuelo: 1.04 }, sinCuello: true },
  darketa: { ...DAMA, rodilla: .064, tobillo: .058, alto: 1.74, suela: .035, falda: { tipo: 'falda', y: .635, vuelo: 1.46 } },
  robot,
  gato,
};

// ── Poses: copia de Animacion3d.persona del juego ────────────────────────────
const seno = Math.sin;
/** Giros [rx, ry, rz] por hueso en radianes y desplazamiento de la raíz. fase = avance del paso, f = avance 0..1. */
function pose(nombre, fase = 0, f = 0, t = 0, cadera = .88) {
  const rx = Array(12).fill(0), ry = Array(12).fill(0), rz = Array(12).fill(0); let dy = 0, dz = 0;
  const s = seno(fase), c = seno(fase + Math.PI / 2), pon = (r, o) => { for (const [i, v] of Object.entries(o)) r[i] = v; };
  const respirar = () => { const r = seno(t * 1.9); pon(rx, { 2: .04 + r * .025, 4: .04 + r * .025, 3: -.16, 5: -.16, 1: r * .02 }); pon(rz, { 2: .05, 4: -.05 }); ry[1] = seno(t * .43) * .16; };
  const paso = (pi, ro, br, co, inc) => {
    pon(rx, { 0: inc, 6: -s * pi - inc, 8: s * pi - inc, 7: Math.max(0, c) * ro + .06, 9: Math.max(0, -c) * ro + .06, 2: s * br, 4: -s * br, 3: -co, 5: -co, 1: -inc * .8 });
    pon(rz, { 2: .07, 4: -.07 }); ry[0] = s * .08; ry[1] = -s * .05;
  };
  const P = {
    QUIETO: respirar,
    CAMINAR: () => { paso(.55, .75, .45, .25, .04); dy = Math.abs(c) * .025; },
    CORRER: () => { paso(.95, 1.45, 1, 1.35, .17); dy = Math.abs(c) * .07; },
    HUIR: () => { paso(1, 1.5, 0, 0, .12); dy = Math.abs(c) * .07; pon(rx, { 2: -2.7 + s * .25, 4: -2.7 - s * .25, 3: -.35, 5: -.35 }); pon(rz, { 2: .35, 4: -.35 }); },
    GOLPEAR: () => {
      const g = (f * 3) % 3, i = Math.floor(g), k = seno((g - i) * Math.PI);
      pon(rx, { 2: -1, 3: -1.9, 4: -1, 5: -1.9, 6: -.25, 7: .35, 8: .25, 9: .35 }); pon(rz, { 2: .1, 4: -.1 });
      if (i === 0) { rx[4] = -1 - .55 * k; rx[5] = -1.9 + 1.85 * k; ry[0] = .45 * k; } else if (i === 1) { rx[2] = -1 - .55 * k; rx[3] = -1.9 + 1.85 * k; ry[0] = -.45 * k; } else { pon(rx, { 8: .25 - 1.75 * k, 9: .9 - .85 * k, 0: -.28 * k, 6: -.25 + .28 * k }); ry[0] = .25 * k; }
    },
    SENTADO: () => { pon(rx, { 6: -1.45, 8: -1.45, 7: 1.25, 9: 1.25, 2: -1, 4: -1, 3: -.45, 5: -.45 }); pon(rz, { 6: .12, 8: -.12 }); },
    MANOS_ARRIBA: () => { respirar(); pon(rx, { 2: -2.8, 4: -2.8, 3: -.2, 5: -.2 }); pon(rz, { 2: .3, 4: -.3 }); },
    CAIDO: () => { const g = Math.min(1, f * 1.15), k = g * g; dy = -(cadera - .16) * k; dz = -.35 * k; pon(rx, { 0: -1.5 * k, 2: -.4 * k, 3: -.5 * k, 6: -.25 * k, 7: .5 * k, 1: .25 * k }); pon(rz, { 2: .9 * k, 4: -.7 * k }); },
    SALTAR: () => { const k = seno(Math.min(1, f) * Math.PI); pon(rx, { 6: -.9 * k, 7: 1.3 * k, 8: .35 * k, 9: .9 * k, 2: -1.5 * k, 4: .7 * k, 3: -.7, 5: -.7 }); },
    APUNTAR: () => { respirar(); pon(rx, { 2: -1.45, 4: -1.5, 3: -.12, 5: 0, 1: .05 }); ry[2] = -.42; ry[0] = -.15; },
    ZOMBI: () => { paso(.38, .45, 0, 0, .13); dy = Math.abs(c) * .02; pon(rx, { 2: -1.35 + s * .12, 4: -1.15 - s * .12, 3: -.25, 5: -.5 }); rz[1] = .22; rz[0] = s * .07; },
    TELEFONO: () => { respirar(); pon(rx, { 4: -.75, 5: -2.05 }); pon(rz, { 4: -.25, 1: -.12 }); ry[5] = .3; },
    GATO: () => { rx[2] = seno(fase * 1.6) * .6; rx[3] = -seno(fase * 1.6) * .6; rz[4] = seno(t * 2.3) * .35; ry[4] = seno(t * 1.7) * .3; },
  };
  P[nombre]?.();
  return { r: rx.map((x, i) => [x, ry[i], rz[i]]), dy, dz };
}
/** Las poses que se revisan: nombre -> [pose, fase, avance]. */
const VISTAS = {
  quieto: ['QUIETO'], paso1: ['CAMINAR', Math.PI / 2], paso2: ['CAMINAR', Math.PI], paso3: ['CAMINAR', Math.PI * 1.5], paso4: ['CAMINAR', 0],
  correr1: ['CORRER', 1.2], correr2: ['CORRER', 3.6], golpe: ['GOLPEAR', 0, 1 / 6], patada: ['GOLPEAR', 0, 5 / 6], manejar: ['SENTADO'], arriba: ['MANOS_ARRIBA'],
  huir: ['HUIR', 1], saltar: ['SALTAR', 0, .5], apuntar: ['APUNTAR'], zombi: ['ZOMBI', 1.2], telefono: ['TELEFONO'], caer: ['CAIDO', 0, .55], caido: ['CAIDO', 0, 1],
};
/** (punto, hueso) -> punto con la pose puesta: hijo = padre · T(p) · Rz·Ry·Rx · T(-p), igual que Afin.hueso. */
function poser(huesos, q) {
  const L = huesos.map((h, i) => {
    const [a, b, c] = q.r[i], [cx, sx, cy, sy, cz, sz] = [Math.cos(a), seno(a), Math.cos(b), seno(b), Math.cos(c), seno(c)], raiz = h.padre < 0;
    return (v) => {
      let [x, y, z] = resta(v, h.p);
      [y, z] = [y * cx - z * sx, y * sx + z * cx]; [x, z] = [x * cy + z * sy, -x * sy + z * cy]; [x, y] = [x * cz - y * sz, x * sz + y * cz];
      return [x + h.p[0], y + h.p[1] + (raiz ? q.dy : 0), z + h.p[2] + (raiz ? q.dz : 0)];
    };
  });
  return (v, w) => { for (let i = w; i >= 0; i = huesos[i].padre) v = L[i](v); return v; };
}

// ── Vistas previas ───────────────────────────────────────────────────────────
const objetos = (p3d, q, ps, yaw, x0 = 0, z0 = 0) => {
  const P = poser(q.huesos, ps), [ca, sa] = [Math.cos(yaw * G), seno(yaw * G)];
  return objetosDeP3d(p3d, q, { m: (p, w) => { const [x, y, z] = P(p, w); return [x * ca + z * sa + x0, y, -x * sa + z * ca + z0]; } });
};
const poseDe = (q, v) => { const [n, fase = 0, f = 0] = VISTAS[v] ?? ['QUIETO']; return q.n === 'gato' ? pose('GATO', fase, 0, fase) : pose(n, fase, f, 0, q.huesos[0].p[1]); };
/** Dibuja un modelo leído del P3D. yaw = giro del personaje (0 = de frente a la cámara). */
function retrato(p3d, tex, nombre, vista, yaw, o = {}) {
  const q = p3d.json.modelos.find((m) => m.n === nombre), w = o.w ?? 150, h = o.h ?? 230, d = o.dist ?? 6, mira = o.mira ?? .92;
  return dibujar({ objetos: objetos(p3d, q, poseDe(q, vista), yaw), cam: { ojo: [0, mira + (o.sube ?? .55), d], a: [0, mira, 0], fov: 2 * Math.atan((o.campo ?? 2.15) / 2 / d) / G }, w, h, atlas: tex, cielo: o.cielo ?? [122, 138, 150] });
}
function mosaico(celdas, cols) {
  const { w, h } = celdas[0], f = Math.ceil(celdas.length / cols), W = w * cols, H = h * f, d = new Uint8Array(W * H * 4).fill(255);
  celdas.forEach((c, i) => { const x0 = (i % cols) * w, y0 = Math.floor(i / cols) * h; for (let y = 0; y < h; y++) d.set(c.d.subarray(y * w * 4, (y + 1) * w * 4), ((y0 + y) * W + x0) * 4); });
  return { w: W, h: H, d };
}
/** Siguiente mipmap (promedio de 2x2), para ver la textura como la verá el juego. */
function mitad(t) {
  const w = t.w >> 1, h = t.h >> 1, d = new Uint8Array(w * h * 4);
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) for (let k = 0; k < 4; k++) { const i = (y * 2 * t.w + x * 2) * 4 + k; d[(y * w + x) * 4 + k] = (t.d[i] + t.d[i + 4] + t.d[i + t.w * 4] + t.d[i + t.w * 4 + 4] + 2) >> 2; }
  return { w, h, d };
}
/** Escena como en el juego: gente = [nombre, vista, x, z, yaw]; cámara de tercera persona, cada quien con su mipmap. */
function escena(p3d, mips, gente, o = {}) {
  const piso = { v: [[-30, 0, 30], [30, 0, 30], [30, 0, -60], [-30, 0, -60]].flatMap((p) => [...p, 0, 0, 0, 118, 114, 106, 0]), idx: [0, 1, 2, 0, 2, 3], capa: 0 };
  const w = o.w ?? 640, h = o.h ?? 360, cam = o.cam ?? { ojo: [.32, 1.52 + seno(.13) * 3.45, Math.cos(.13) * 3.45], a: [.32, 1.52, 0], fov: .9 / G }, magenta = [255, 0, 255];
  const im = dibujar({ objetos: [piso], cam, w, h, atlas: { w: 1, h: 1, d: new Uint8Array([255, 255, 255, 255]) }, cielo: [176, 190, 200] });
  for (const [n, v, x, z, yaw] of [...gente].sort((a, b) => a[3] - b[3])) {
    const q = p3d.json.modelos.find((m) => m.n === n), dist = Math.hypot(x - cam.ojo[0], z - cam.ojo[2]), pxm = h / (2 * dist * Math.tan(cam.fov * G / 2));
    const c = dibujar({ objetos: objetos(p3d, q, poseDe(q, v), yaw, x, z), cam, w, h, atlas: mips[Math.max(0, Math.min(mips.length - 1, Math.round(Math.log2(150 / pxm))))], cielo: magenta });
    for (let i = 0; i < w * h * 4; i += 4) if (!magenta.every((m, k) => c.d[i + k] === m)) im.d.set(c.d.subarray(i, i + 4), i);
  }
  return im;
}
const guardaPng = (n, im) => { const r = path.join(SALIDA, n); escribirPng(r, im.w, im.h, im.d); return r; };

export { Figura, modelo, retrato, objetos, poseDe, escena, mosaico, mitad, guardaPng, VISTAS, DESTINO, SALIDA };

// ── Programa ─────────────────────────────────────────────────────────────────
const arg = (n) => { const i = process.argv.indexOf(n); return i < 0 ? null : process.argv[i + 1] ?? ''; };
if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  const modelos = {};
  for (const [n, c] of Object.entries(PERSONAJES)) modelos[n] = typeof c === 'function' ? c() : humano(n, c);
  escribirKit(DESTINO + '.tmp', modelos, { textura: 'WORLD3D/personajes.webp', huesos: ['cadera', 'cabeza', 'brazo_izq', 'antebrazo_izq', 'brazo_der', 'antebrazo_der', 'muslo_izq', 'espinilla_izq', 'muslo_der', 'espinilla_der'] });
  compactar(DESTINO + '.tmp'); fs.renameSync(DESTINO + '.tmp', DESTINO);
  const p3d = leerP3d(DESTINO), tex = leerPng(path.join(SALIDA, 'personajes.png')), todos = p3d.json.modelos.map((m) => m.n), solo = arg('--solo')?.split(',') ?? todos, hay = (f) => process.argv.includes(f);
  for (const m of p3d.json.modelos) if (solo.includes(m.n)) console.log(m.n.padEnd(14), 'tri', String(m.ni / 3).padStart(4), m.ni / 3 > 300 ? 'EXCEDE' : '', 'vert', String(m.nv).padStart(4), 'alto', m.alto, 'caja', JSON.stringify(m.min), JSON.stringify(m.max));
  console.log('personajes.p3d', (fs.statSync(DESTINO).size / 1024).toFixed(0), 'KB');
  if (hay('--fila')) guardaPng('personajes_fila.png', mosaico(solo.flatMap((n) => [retrato(p3d, tex, n, 'quieto', 0), retrato(p3d, tex, n, 'quieto', 180)]), 12));
  if (hay('--hojas')) for (const n of solo) guardaPng(`personajes_${n}.png`, mosaico([0, 180, 90, -35].flatMap((yaw) => Object.keys(VISTAS).map((v) => retrato(p3d, tex, n, v, yaw, { w: 108, h: 176, campo: 2.45, mira: .98 }))), Object.keys(VISTAS).length));
  if (hay('--caras')) guardaPng('personajes_caras.png', mosaico(solo.flatMap((n) => { const a = p3d.json.modelos.find((m) => m.n === n).alto; return [0, -40, 90, 180].map((y) => retrato(p3d, tex, n, 'quieto', y, { w: 200, h: 230, campo: .60, mira: a - .22, sube: .12, dist: 5 })); }), 8));
  if (hay('--cerca')) for (const n of solo) guardaPng(`personajes_cerca_${n}.png`, mosaico([0, -35, 90, 180].map((y) => retrato(p3d, tex, n, 'quieto', y, { w: 400, h: 760, campo: 1.95, mira: .9 })), 4));
  if (hay('--juego')) {
    const mips = [tex], T = []; for (let i = 0; i < 4; i++) mips.push(mitad(mips[i]));
    const sitios = [['paso1', 0, 0, 180], ['quieto', -1.35, -1.2, 25], ['paso1', 1.5, -.9, -30], ['quieto', -.75, -3.4, 10], ['paso3', .95, -3, 200], ['telefono', 2.4, -4, -20]];
    for (let i = 0; i < solo.length; i += 6) T.push(escena(p3d, mips, solo.slice(i, i + 6).map((n, j) => [n, ...sitios[j]])));
    guardaPng('personajes_juego.png', mosaico(T, 2));
  }
}
