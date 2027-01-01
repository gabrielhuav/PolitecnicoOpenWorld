// Convierte los coches de Salones (coches_salones.json.gz) a modelos del kit: mismas formas, luz horneada y los huesos que mueve el juego.
import fs from 'node:fs';
import zlib from 'node:zlib';
import { CAPA, Malla, uvCelda } from './p3d.mjs';
import { H, luzMovil } from './kit_vehiculos.mjs';
import { RUTA_COCHES } from './importar_coches.mjs';

const LLANTA = '23,24,26';
/** Vidrio: refleja cielo arriba y calle abajo, para que no sea una mancha plana. */
const vidrio = (n) => { const t = Math.max(0, Math.min(1, 0.45 + n[1] * 0.75)); return [30 + 62 * t, 42 + 80 * t, 52 + 92 * t]; };

/** Su color es parte de lo que son: el juego no los tiñe. */
const LIBREA = { patrulla: '#f2f3f1', ambulancia: '#f4f4f1', pesero: '#f2f2ee', camion: '#f1efe6' };

function convertir(clave, { p, n, c, a, i, nombre, ojos }) {
  const librea = LIBREA[clave.replace('_fino', '')];
  if (librea) for (let k = 0; k < a.length; k++) if (a[k] === 1) { const v = parseInt(librea.slice(1), 16), s = c[k * 3] / 255; a[k] = 3; c[k * 3] = (v >> 16) * s; c[k * 3 + 1] = ((v >> 8) & 255) * s; c[k * 3 + 2] = (v & 255) * s; }
  const m = new Malla(0.002), V = (k) => [p[k * 3] / 1000, p[k * 3 + 1] / 1000, p[k * 3 + 2] / 1000], N = (k) => [n[k * 3] / 100, n[k * 3 + 1] / 100, n[k * 3 + 2] / 100], K = (k) => [c[k * 3], c[k * 3 + 1], c[k * 3 + 2]];
  let alto = 0, zd = -9, zt = 9, xl = 9; const lo = [9, 9, 9], hi = [-9, -9, -9];
  for (let k = 0; k < a.length; k++) {
    const q = V(k); for (let e = 0; e < 3; e++) { lo[e] = Math.min(lo[e], q[e]); hi[e] = Math.max(hi[e], q[e]); }
    if (a[k] === 0 && K(k).join() === LLANTA) { alto = Math.max(alto, q[1]); zd = Math.max(zd, q[2]); zt = Math.min(zt, q[2]); xl = Math.min(xl, Math.abs(q[0])); }
  }
  const r = alto / 2, ejes = [zd - r, zt + r], medio = (lo[2] + hi[2]) / 2;
  const hueso = (t) => {
    const q = t.map(V), f = a[t[0]];
    if (f === 1) return H.PINTURA;
    if (f === 0) for (const [j, z] of ejes.entries()) if (q.every((v) => Math.hypot(v[1] - r, v[2] - z) < r * 1.03 && Math.abs(v[0]) > xl - 0.02)) return j ? H.EJE_T : H.EJE_D;
    const [R, G, B] = K(t[0]), z = q[0][2] - medio, orilla = (hi[2] - lo[2]) * 0.36;
    if (z > orilla && R > 215 && G > 215 && B > 215 && q[0][1] < 1.4) return H.FAROS;
    if (z < -orilla && R > 140 && G < 60 && B < 70) return H.CALAVERAS;
    if (q[0][1] > hi[1] - 0.15) { if (R > 170 && G < 60) return H.ROJA; if (B > 170 && R < 80) return H.AZUL; }
    return H.FIJO;
  };
  for (let k = 0; k < i.length; k += 3) {
    const t = [i[k], i[k + 1], i[k + 2]], w = hueso(t), rueda = w === H.EJE_D || w === H.EJE_T;
    const color = t.map((x) => {
      const nn = N(x), y = V(x)[1], base = a[x] === 2 ? vidrio(nn) : K(x);
      // Las ruedas giran: su luz no puede depender de hacia dónde mira cada cara. Los bajos se oscurecen por la calle.
      const s = rueda ? 0.95 : a[x] === 2 ? 0.78 + 0.3 * Math.max(0, Math.min(1, (y - 0.8) / 0.6)) : luzMovil(nn) * (0.72 + 0.28 * Math.min(1, y / 0.75));
      return base.map((v) => Math.max(0, Math.min(255, Math.round(v * s))));
    });
    // Un color por vértice: `tri` acepta uno por cara, así que se escribe directo.
    m.capas[CAPA.SOLIDO].push(...t.map((x, e) => { const [U, W] = LISO(); return m._vert(V(x), w, U, W, ...color[e], 0); }));
  }
  const huesos = Array.from({ length: 8 }, () => ({ p: [0, 0, 0], padre: -1 })); huesos[2].p = [0, r, ejes[0]]; huesos[3].p = [0, r, ejes[1]];
  const red = (x) => Math.round(x * 100) / 100;
  return { malla: m, huesos, datos: { largo: red(hi[2] - lo[2]), ancho: red(2 * hi[0]), alto: red(hi[1]), pintable: a.includes(1), radio: red(r), origen: nombre, asiento: ojos.map(red) } };
}

let liso; const LISO = () => { if (!liso) { const q = uvCelda('liso'); liso = [(q.u0 + q.u1) / 2, (q.v0 + q.v1) / 2]; } return liso; };

export const COCHES = Object.fromEntries(Object.entries(JSON.parse(zlib.gunzipSync(fs.readFileSync(RUTA_COCHES)))).map(([n, g]) => [n, () => convertir(n, g)]));
