// Los mapas de cada piso (x-mapas de esquema.json): qué es muro, qué es mueble, dónde cabe una persona y a qué altura se pisa.
import { dentro } from './luces.mjs';
export const PASO = 0.125, CUERPO = 0.25, JAMBA = 0.15, BLOQUEA = 1, MURO = 2, MUEBLE = 4, K = 0.02;
const en = (r, x, z) => x > r.x0 && x < r.x1 && z > r.z0 && z < r.z1;

/** Cuadros vecinos que toca un cuerpo de radio [r] parado en el centro de un cuadro. */
const disco = (r) => { const s = [], n = Math.ceil(r / PASO) + 1; for (let j = -n; j <= n; j++) for (let i = -n; i <= n; i++) if (Math.hypot(Math.max(0, Math.abs(i) - 0.5), Math.max(0, Math.abs(j) - 0.5)) * PASO < r - 1e-6) s.push([i, j]); return s; };
const D_CUERPO = disco(CUERPO), D_JAMBA = disco(JAMBA);

/**
 * piso: { cuartos: [contornos], vanos: [{x0,z0,x1,z1,eje}], solidos: [rect], bloques: [{…rect, alto}], suelos: [{…rect, f: (x,z) => altura o null}] }
 * Devuelve { mapa: Buffer, altos: Uint8Array de 0.25 m }.
 */
export function mapear(columnas, filas, piso) {
  const real = new Uint8Array(columnas * filas), libre = (x, z) => piso.cuartos.some((p) => dentro(p, x, z)) || piso.vanos.some((v) => en(v, x, z));
  for (let j = 0; j < filas; j++) for (let i = 0; i < columnas; i++) { const x = (i + 0.5) * PASO, z = (j + 0.5) * PASO; real[j * columnas + i] = !libre(x, z) || piso.solidos.some((r) => en(r, x, z)) ? MURO : piso.bloques.some((r) => en(r, x, z)) ? MUEBLE : 0; }
  const mapa = Buffer.alloc(columnas * filas);
  for (let j = 0; j < filas; j++) for (let i = 0; i < columnas; i++) {
    const k = j * columnas + i, x = (i + 0.5) * PASO, z = (j + 0.5) * PASO; let b = real[k] ? 1 : 0;
    if (!b) {
      const jamba = piso.vanos.some((v) => (v.eje === 'z' ? x > v.x0 && x < v.x1 && z > v.z0 - 0.4 && z < v.z1 + 0.4 : z > v.z0 && z < v.z1 && x > v.x0 - 0.4 && x < v.x1 + 0.4));
      const toca = (d, que) => d.some(([a, c]) => { const p = i + a, q = j + c; return p < 0 || q < 0 || p >= columnas || q >= filas ? que === MURO : real[q * columnas + p] === que; });
      b = toca(jamba ? D_JAMBA : D_CUERPO, MURO) || toca(D_CUERPO, MUEBLE) ? 1 : 0;
    }
    mapa[k] = real[k] | b;
  }
  const c2 = columnas / 2, f2 = filas / 2, altos = new Uint8Array(c2 * f2).fill(255);
  for (const r of piso.bloques) for (let j = Math.floor(r.z0 / 0.25); j <= Math.min(f2 - 1, Math.floor((r.z1 - 1e-6) / 0.25)); j++) for (let i = Math.floor(r.x0 / 0.25); i <= Math.min(c2 - 1, Math.floor((r.x1 - 1e-6) / 0.25)); i++) { const k = j * c2 + i, v = Math.min(254, Math.round(r.alto / K)); altos[k] = altos[k] === 255 ? v : Math.max(altos[k], v); }
  return { mapa, altos, c2, f2 };
}
/** Rejilla de alturas sobre un rectángulo. f(x, z) = altura absoluta o null. */
export function rejilla(r, y0, f) {
  const i0 = Math.floor(r.x0 / PASO), j0 = Math.floor(r.z0 / PASO), columnas = Math.ceil(r.x1 / PASO) - i0, filas = Math.ceil(r.z1 / PASO) - j0, b = Buffer.alloc(columnas * filas, 255);
  for (let j = 0; j < filas; j++) for (let i = 0; i < columnas; i++) { const x = (i0 + i + 0.5) * PASO, z = (j0 + j + 0.5) * PASO, h = x < r.x0 || x > r.x1 || z < r.z0 || z > r.z1 ? null : f(x, z); if (h !== null) b[j * columnas + i] = Math.max(0, Math.min(254, Math.round((h - y0) / K))); }
  return { datos: b, columnas, filas, x0: i0 * PASO, z0: j0 * PASO, paso: PASO, y0, k: K };
}
