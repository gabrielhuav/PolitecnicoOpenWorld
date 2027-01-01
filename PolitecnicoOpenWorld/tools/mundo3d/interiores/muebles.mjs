// Muebles sueltos de los interiores → app/src/main/assets/WORLD3D/interiores/muebles.p3d.   node muebles.mjs
// Kit normal de p3d.mjs, sin cierre. Cada modelo mira a +z (su frente) y trae otro `_lejos` de 12 triángulos o menos. Va pintado con
// luzObjeto, como kit_objetos.mjs, porque PaqueteP3d.modelo la divide. Textura: la 2 (interiores), capas 8 y 9.
import path from 'node:path';
import fs from 'node:fs';
import { fileURLToPath } from 'node:url';
import { escribirKit, compactar, luzCara } from '../p3d.mjs';
import { luzMovil } from '../kit_vehiculos.mjs';
import { Lienzo, AQUI } from './lienzo.mjs';

const luzObjeto = (n) => 0.5 * luzCara(n) + 0.5 * luzMovil(n), TUBO = '#4a4d52', TUBO_CLARO = '#8d9296', MELAMINA = '#d9c19a', CANTO = '#5d4630';

/** Barra de tres caras entre dos puntos del mismo eje vertical: una pata con 6 triángulos. */
function pata(l, x, z, y0, y1, g = 0.022, tinte = TUBO, dx = 0, dz = 0) {
  const P = (k, y, a, b) => [x + a + Math.sin(k * 2.0944) * g, y, z + b + Math.cos(k * 2.0944) * g];
  for (let k = 0; k < 3; k++) l.quad(P(k, y0, 0, 0), P(k + 1, y0, 0, 0), P(k + 1, y1, dx, dz), P(k, y1, dx, dz), { celda: 'metal_n', tinte, uv: [0.1, 0.1, 0.5, 0.9] });
}
const tabla = (l, x, y, z, w, g, d, celda, tinte, canto = tinte, uv) => l.caja(x, y, z, w, g, d, { celda, tinte: canto, uv: [0.05, 0.05, 0.95, 0.15], caras: { arriba: { tinte, uv: uv ?? [0, 0, 1, 1] } } });
/** Plano que se ve por los dos lados. */
const hoja = (l, a, b, c, d, o) => l.quad(a, b, c, d, { ...o, dobleCara: true });
/** Costado que solo se ve por fuera: 2 triángulos. */
const costado = (l, x, z0, z1, y0, y1, o) => (x > 0 ? l.quad([x, y0, z1], [x, y0, z0], [x, y1, z0], [x, y1, z1], o) : l.quad([x, y0, z0], [x, y0, z1], [x, y1, z1], [x, y1, z0], o));

function sillaEn(l, x, z, asiento, respaldo) {
  for (const [a, b] of [[-0.19, 0.19], [0.19, 0.19]]) pata(l, x + a, z + b, 0, 0.44, 0.014, TUBO_CLARO);
  for (const a of [-0.19, 0.19]) pata(l, x + a, z - 0.2, 0, 0.82, 0.014, TUBO_CLARO, 0, -0.05);
  tabla(l, x, 0.43, z, 0.44, 0.035, 0.42, 'liso_n', asiento, asiento);
  l.caja(x, 0.58, z - 0.235, 0.42, 0.27, 0.03, { celda: 'liso_n', tinte: respaldo, caras: { arriba: {} } });
}
const sillaLejos = (l, x, z, t) => { l.quad([x - 0.22, 0.46, z + 0.21], [x + 0.22, 0.46, z + 0.21], [x + 0.22, 0.46, z - 0.21], [x - 0.22, 0.46, z - 0.21], { celda: 'liso_n', tinte: t }); hoja(l, [x - 0.21, 0.5, z - 0.23], [x + 0.21, 0.5, z - 0.23], [x + 0.21, 0.85, z - 0.24], [x - 0.21, 0.85, z - 0.24], { celda: 'liso_n', tinte: t }); };
/** Recorte de pie con dos planos cruzados. */
const cruz = (l, celda, w, h, y = 0) => { for (const [dx, dz] of [[1, 0], [0, 1]]) hoja(l, [-dx * w / 2, y, -dz * w / 2], [dx * w / 2, y, dz * w / 2], [dx * w / 2, y + h, dz * w / 2], [-dx * w / 2, y + h, -dz * w / 2], { celda, recorte: true, n: [0, 1, 0] }); };
const maquina = (celda, tinte) => ({ huella: [0.95, 0.8, 1.85], alto: 1.85, dibuja(l) { l.caja(0, 0, 0, 0.95, 1.85, 0.8, { celda: 'metal_n', tinte, caras: { frente: { celda, tinte: '#ffffff', marca: 0 }, atras: null } }); }, lejos(l) { this.dibuja(l); } });

/** nombre: { huella: [x, z, alto] en metros y sin girar, dibuja(l), lejos(l), datos } */
export const MUEBLES = {
  // Mesa de dos con su banca: el frente (+z) es hacia donde mira quien se sienta. El asiento queda en z = -0.42.
  mesa_banca: {
    huella: [1.2, 0.95, 0.75], datos: { alto_asiento: 0.45, asientos: [[-0.3, -0.42], [0.3, -0.42]] },
    dibuja(l) {
      tabla(l, 0, 0.72, 0.22, 1.2, 0.03, 0.46, 'melamina_n', MELAMINA, CANTO);
      for (const [x, z] of [[-0.55, 0.02], [0.55, 0.02], [-0.55, 0.41], [0.55, 0.41]]) pata(l, x, z, 0, 0.72);
      hoja(l, [-0.55, 0.42, 0.42], [0.55, 0.42, 0.42], [0.55, 0.72, 0.42], [-0.55, 0.72, 0.42], { celda: 'metal_n', tinte: '#7f8488', uv: [0, 0.2, 0.9, 0.7] });
      l.quad([-0.55, 0.56, 0.4], [0.55, 0.56, 0.4], [0.55, 0.56, 0.08], [-0.55, 0.56, 0.08], { celda: 'metal_n', tinte: '#6c7074' });
      tabla(l, 0, 0.42, -0.42, 1.2, 0.03, 0.3, 'melamina_n', MELAMINA, CANTO, [0, 0.3, 1, 0.9]);
      for (const x of [-0.5, 0.5]) { hoja(l, [x, 0, -0.53], [x, 0, -0.49], [x, 0.42, -0.49], [x, 0.42, -0.53], { celda: 'metal_n', tinte: TUBO }); hoja(l, [x, 0, -0.35], [x, 0, -0.31], [x, 0.42, -0.31], [x, 0.42, -0.35], { celda: 'metal_n', tinte: TUBO }); }
    },
    lejos(l) {
      l.quad([-0.6, 0.75, 0.45], [0.6, 0.75, 0.45], [0.6, 0.75, -0.01], [-0.6, 0.75, -0.01], { celda: 'melamina_n', tinte: MELAMINA });
      hoja(l, [-0.55, 0.36, 0.42], [0.55, 0.36, 0.42], [0.55, 0.74, 0.42], [-0.55, 0.74, 0.42], { celda: 'metal_n', tinte: '#6c7074' });
      l.quad([-0.6, 0.45, -0.27], [0.6, 0.45, -0.27], [0.6, 0.45, -0.57], [-0.6, 0.45, -0.57], { celda: 'melamina_n', tinte: MELAMINA });
      for (const x of [-0.56, 0.56]) costado(l, x, 0.36, 0.42, 0, 0.74, { celda: 'metal_n', tinte: TUBO });
    },
  },
  escritorio: {
    huella: [1.3, 0.62, 0.76],
    dibuja(l) {
      // El frente (+z) da a los alumnos: panel cerrado. Del otro lado, los cajones.
      tabla(l, 0, 0.73, 0, 1.3, 0.035, 0.64, 'madera_n', '#a8794e', '#6d4a2c');
      l.caja(0, 0.06, 0.02, 1.22, 0.67, 0.54, { celda: 'madera_n', tinte: '#8a6040', uv: [0, 0, 1, 0.5], caras: { atras: { celda: 'escritorio', tinte: '#ffffff', uv: [0, 0, 1, 1] }, arriba: null } });
      l.caja(0.42, 0.765, 0.06, 0.24, 0.05, 0.3, { celda: 'liso_n', tinte: '#3f5f8a', caras: { atras: null } }); l.quad([-0.5, 0.77, 0.16], [-0.24, 0.77, 0.2], [-0.2, 0.77, -0.12], [-0.46, 0.77, -0.16], { celda: 'liso_n', tinte: '#f4f1e6' });
    },
    lejos(l) { l.caja(0, 0.06, 0, 1.3, 0.7, 0.62, { celda: 'madera_n', tinte: '#8a6040', uv: [0, 0, 1, 0.5], caras: { arriba: { tinte: '#a8794e' }, atras: { celda: 'escritorio', tinte: '#ffffff', uv: [0, 0, 1, 1] } } }); },
  },
  silla: { huella: [0.46, 0.48, 0.45], datos: { alto_asiento: 0.46, asientos: [[0, 0]] }, dibuja(l) { sillaEn(l, 0, 0, '#3a3d44', '#3a3d44'); }, lejos(l) { sillaLejos(l, 0, 0, '#3a3d44'); } },
  silla_azul: { huella: [0.46, 0.48, 0.45], datos: { alto_asiento: 0.46, asientos: [[0, 0]] }, dibuja(l) { sillaEn(l, 0, 0, '#2f55a8', '#2f55a8'); }, lejos(l) { sillaLejos(l, 0, 0, '#2f55a8'); } },
  banca: {
    huella: [1.6, 0.42, 0.45], datos: { alto_asiento: 0.45, asientos: [[-0.45, 0], [0.45, 0]] },
    dibuja(l) {
      for (const z of [-0.13, 0, 0.13]) l.caja(0, 0.41, z, 1.6, 0.035, 0.11, { celda: 'madera_n', tinte: '#9a6b40', uv: [0, 0.1, 1, 0.3] });
      for (const x of [-0.62, 0.62]) l.caja(x, 0, 0, 0.06, 0.41, 0.34, { celda: 'metal_n', tinte: '#3c4045', caras: { arriba: null } });
    },
    lejos(l) { l.quad([-0.8, 0.445, 0.19], [0.8, 0.445, 0.19], [0.8, 0.445, -0.19], [-0.8, 0.445, -0.19], { celda: 'madera_n', tinte: '#9a6b40' }); for (const x of [-0.62, 0.62]) hoja(l, [x, 0, 0.17], [x, 0, -0.17], [x, 0.42, -0.17], [x, 0.42, 0.17], { celda: 'metal_n', tinte: '#3c4045' }); },
  },
  mesa_lectura: {
    huella: [1.98, 1.1, 0.78],
    dibuja(l) {
      tabla(l, 0, 0.74, 0, 1.98, 0.04, 1.1, 'madera_n', '#a0623c', '#5e3520');
      for (const x of [-0.84, 0.84]) { l.caja(x, 0, 0, 0.07, 0.74, 0.8, { celda: 'madera_n', tinte: '#744428', uv: [0, 0, 0.4, 1], caras: { arriba: null } }); }
      hoja(l, [-0.8, 0.5, 0], [0.8, 0.5, 0], [0.8, 0.74, 0], [-0.8, 0.74, 0], { celda: 'madera_n', tinte: '#744428', uv: [0, 0, 1, 0.2] });
    },
    lejos(l) { l.quad([-0.99, 0.78, 0.55], [0.99, 0.78, 0.55], [0.99, 0.78, -0.55], [-0.99, 0.78, -0.55], { celda: 'madera_n', tinte: '#a0623c' }); for (const x of [-0.84, 0.84]) hoja(l, [x, 0, 0.4], [x, 0, -0.4], [x, 0.74, -0.4], [x, 0.74, 0.4], { celda: 'madera_n', tinte: '#744428' }); },
  },
  mesa_redonda: {
    huella: [1.3, 1.3, 0.78],
    dibuja(l) {
      const P = (i, r, y) => [Math.sin(i * Math.PI / 5) * r, y, Math.cos(i * Math.PI / 5) * r];
      l.poli(Array.from({ length: 10 }, (_, i) => P(i, 0.72, 0.78)), Array.from({ length: 10 }, (_, i) => [0.5 + Math.sin(i * Math.PI / 5) / 2, 0.5 + Math.cos(i * Math.PI / 5) / 2]), { celda: 'madera_n', tinte: '#a0623c' });
      for (let i = 0; i < 10; i++) l.quad(P(i, 0.72, 0.74), P(i + 1, 0.72, 0.74), P(i + 1, 0.72, 0.78), P(i, 0.72, 0.78), { celda: 'madera_n', tinte: '#5e3520', uv: [0, 0, 0.3, 0.05] });
      pata(l, 0, 0, 0.03, 0.75, 0.07, '#3c4045'); l.caja(0, 0, 0, 0.6, 0.03, 0.6, { celda: 'metal_n', tinte: '#3c4045' });
    },
    lejos(l) { l.poli(Array.from({ length: 8 }, (_, i) => [Math.sin(i * Math.PI / 4) * 0.72, 0.78, Math.cos(i * Math.PI / 4) * 0.72]), Array.from({ length: 8 }, (_, i) => [0.5 + Math.sin(i * Math.PI / 4) / 2, 0.5 + Math.cos(i * Math.PI / 4) / 2]), { celda: 'madera_n', tinte: '#a0623c' }); pata(l, 0, 0, 0, 0.77, 0.08, '#3c4045'); },
  },
  // Consulta del catálogo: el frente (+z) es donde se sienta quien la usa.
  mesa_pc: {
    huella: [1.2, 0.68, 0.76],
    dibuja(l) {
      tabla(l, 0, 0.72, 0, 1.2, 0.035, 0.68, 'melamina_n', '#cdb48a', '#5d4630'); for (const x of [-0.56, 0.56]) l.caja(x, 0, 0, 0.04, 0.72, 0.6, { celda: 'melamina_n', tinte: '#a88d66', caras: { arriba: null } });
      hoja(l, [-0.54, 0.3, -0.26], [0.54, 0.3, -0.26], [0.54, 0.72, -0.26], [-0.54, 0.72, -0.26], { celda: 'melamina_n', tinte: '#9b825d' });
      l.caja(0, 0.84, -0.14, 0.52, 0.34, 0.05, { celda: 'liso_n', tinte: '#2a2c30', caras: { frente: { celda: 'pantalla', tinte: '#ffffff', marca: 2 } } }); l.caja(0, 0.755, -0.15, 0.2, 0.09, 0.1, { celda: 'liso_n', tinte: '#2a2c30' });
      l.caja(0, 0.755, 0.14, 0.42, 0.02, 0.15, { celda: 'liso_n', tinte: '#34363b' });
    },
    lejos(l) { l.quad([-0.6, 0.76, 0.34], [0.6, 0.76, 0.34], [0.6, 0.76, -0.34], [-0.6, 0.76, -0.34], { celda: 'melamina_n', tinte: '#cdb48a' }); l.quad([-0.26, 0.84, -0.12], [0.26, 0.84, -0.12], [0.26, 1.18, -0.12], [-0.26, 1.18, -0.12], { celda: 'pantalla', marca: 2 }); l.quad([0.26, 0.8, -0.15], [-0.26, 0.8, -0.15], [-0.26, 1.18, -0.15], [0.26, 1.18, -0.15], { celda: 'liso_n', tinte: '#2a2c30' }); for (const x of [-0.56, 0.56]) costado(l, x, -0.3, 0.3, 0, 0.74, { celda: 'melamina_n', tinte: '#a88d66' }); },
  },
  carrito_libros: {
    huella: [0.9, 0.42, 1.05],
    dibuja(l) {
      for (const y of [0.18, 0.62]) { l.caja(0, y, 0, 0.86, 0.03, 0.4, { celda: 'metal_n', tinte: '#8b3038' }); for (const s of [1, -1]) l.en(0, y + 0.03, 0, s > 0 ? Math.PI : 0, (q) => q.quad([-0.4, 0, 0.17], [0.34, 0, 0.17], [0.34, 0.29, 0.13], [-0.4, 0.29, 0.13], { celda: 'libros_lomos', uv: [0.05, s > 0 ? 0.01 : 0.51, 0.62, s > 0 ? 0.25 : 0.75] })); }
      for (const x of [-0.44, 0.44]) l.caja(x, 0.1, 0, 0.03, 0.95, 0.4, { celda: 'metal_n', tinte: '#8b3038' });
    },
    lejos(l) { l.caja(0, 0.12, 0, 0.9, 0.85, 0.36, { celda: 'libros_lomos', uv: [0, 0, 0.7, 0.5], caras: { der: { celda: 'metal_n', tinte: '#8b3038' }, izq: { celda: 'metal_n', tinte: '#8b3038' }, arriba: { celda: 'metal_n', tinte: '#8b3038' } } }); },
  },
  bote: { huella: [0.34, 0.34, 0.6], dibuja(l) { l.caja(0, 0, 0, 0.34, 0.6, 0.34, { celda: 'bote', caras: { arriba: { celda: 'liso_n', tinte: '#22262e' } } }); }, lejos(l) { this.dibuja(l); } },
  maceta: { huella: [0.5, 0.5, 1.5], dibuja(l) { cruz(l, 'planta_maceta', 0.95, 1.6); }, lejos(l) { this.dibuja(l); } },
  maceton: { huella: [1.0, 0.55, 0.75], dibuja(l) { l.caja(0, 0, 0, 1, 0.5, 0.55, { celda: 'concreto_n', tinte: '#b8ae9c', caras: { arriba: { tinte: '#5a4634' } } }); for (const z of [-0.1, 0.12]) hoja(l, [-0.5, 0.42, z], [0.5, 0.42, z], [0.5, 0.95, z], [-0.5, 0.95, z], { celda: 'maceton', recorte: true, uv: [0, 0, 1, 0.42], n: [0, 1, 0] }); }, lejos(l) { l.caja(0, 0, 0, 1, 0.5, 0.55, { celda: 'concreto_n', tinte: '#b8ae9c', caras: { arriba: { tinte: '#4c6238' } } }); } },
  garrafon: { huella: [0.36, 0.36, 1.25], dibuja(l) { l.caja(0, 0, 0, 0.34, 0.85, 0.34, { celda: 'liso_n', tinte: '#e6e2d6', caras: { frente: { celda: 'garrafon', tinte: '#ffffff', uv: [0.08, 0.5, 0.92, 1] } } }); l.caja(0, 0.85, 0, 0.27, 0.4, 0.27, { celda: 'garrafon', tinte: '#ffffff', uv: [0.15, 0.02, 0.85, 0.46], caras: { arriba: { celda: 'liso_n', tinte: '#9cc4d8' } } }); }, lejos(l) { l.caja(0, 0, 0, 0.34, 1.25, 0.34, { celda: 'garrafon', caras: { atras: null } }); } },
  refrescos: maquina('maquina_refrescos', '#2b8f93'), botanas: maquina('maquina_botanas', '#2b3350'),
  cajas: { huella: [0.9, 0.45, 0.85], dibuja(l) { l.caja(-0.18, 0, 0, 0.5, 0.42, 0.42, { celda: 'caja_carton', uv: [0.1, 0.62, 0.9, 1], caras: { arriba: { uv: [0.1, 0.66, 0.9, 0.8] } } }); l.caja(0.3, 0, 0.02, 0.4, 0.34, 0.38, { celda: 'caja_carton', uv: [0.55, 0.35, 0.95, 0.62], caras: { arriba: {} } }); l.caja(-0.14, 0.42, -0.02, 0.36, 0.3, 0.34, { celda: 'caja_carton', uv: [0.12, 0.05, 0.5, 0.3], caras: { arriba: {} } }); }, lejos(l) { l.caja(-0.1, 0, 0, 0.7, 0.45, 0.42, { celda: 'caja_carton', uv: [0.1, 0.62, 0.9, 1] }); } },
  // Estante de biblioteca lleno, con libros por los dos lados. `estante_b` es el mismo con los libros en otro orden.
  ...Object.fromEntries([['estante', [0, 0, 1, 1], '#5f7480'], ['estante_b', [1, 0, 0, 1], '#5f7480']].map(([n, uv, metal]) => [n, {
    huella: [1.8, 0.5, 2.05],
    dibuja(l) {
      for (const x of [-0.88, 0.88]) l.caja(x, 0, 0, 0.04, 2.05, 0.5, { celda: 'metal_n', tinte: metal });
      for (const g of [0, Math.PI]) l.en(0, 0, 0, g, (q) => { const u = g ? uv : [uv[2], 0, uv[0], 1];
        for (let k = 0; k < 4; k++) { const y = 0.16 + k * 0.455, a = u[0] + (u[2] - u[0]) * 0.5; for (const [x0, x1, u0, u1] of [[-0.86, 0, u[0], a], [0, 0.86, a, u[2]]]) q.quad([x0, y, 0.19], [x1, y, 0.19], [x1, y + 0.37, 0.17], [x0, y + 0.37, 0.17], { celda: 'libros_lomos', uv: [u0, ((k + (g ? 2 : 0)) % 4) / 4 + 0.008, u1, ((k + (g ? 2 : 0)) % 4 + 1) / 4 - 0.012] });
          q.quad([-0.86, y - 0.05, 0.25], [0.86, y - 0.05, 0.25], [0.86, y, 0.25], [-0.86, y, 0.25], { celda: 'metal_n', tinte: '#8b9aa2', uv: [0, 0.1, 1, 0.3] }); q.quad([-0.86, y, 0.25], [0.86, y, 0.25], [0.86, y, 0.17], [-0.86, y, 0.17], { celda: 'metal_n', tinte: '#6c7d87', uv: [0, 0.3, 1, 0.5] }); }
        q.quad([-0.86, 1.95, 0.25], [0.86, 1.95, 0.25], [0.86, 2.05, 0.25], [-0.86, 2.05, 0.25], { celda: 'metal_n', tinte: metal }); });
      hoja(l, [-0.86, 0.1, 0], [0.86, 0.1, 0], [0.86, 2.05, 0], [-0.86, 2.05, 0], { celda: 'metal_n', tinte: '#39464e' });
      l.quad([-0.9, 2.05, 0.25], [0.9, 2.05, 0.25], [0.9, 2.05, -0.25], [-0.9, 2.05, -0.25], { celda: 'metal_n', tinte: metal });
    },
    lejos(l) { l.caja(0, 0, 0, 1.8, 2.05, 0.46, { celda: 'metal_n', tinte: metal, caras: { frente: { celda: 'libros_lomos', tinte: '#e6e6e6', uv: [uv[2], 0, uv[0], 1] }, atras: { celda: 'libros_lomos', tinte: '#e6e6e6', uv } } }); },
  }])),
  archivero: { huella: [0.5, 0.6, 1.32], dibuja(l) { l.caja(0, 0, 0, 0.48, 1.32, 0.6, { celda: 'metal_n', tinte: '#8f9390', caras: { frente: { celda: 'archivero', tinte: '#ffffff' } } }); }, lejos(l) { this.dibuja(l); } },
};

/** Rectángulo que ocupa un mueble ya puesto, en los ejes del edificio. Los giros son de 90° (o casi). */
export function huellaDe(m, x, z, rumbo) { const [w, d, h] = MUEBLES[m].huella, s = Math.abs(Math.sin(rumbo)), c = Math.abs(Math.cos(rumbo)), a = (w * c + d * s) / 2, b = (w * s + d * c) / 2, z0 = m === 'mesa_banca' ? [Math.sin(rumbo) * -0.06, Math.cos(rumbo) * 0.06] : [0, 0]; return { x0: x + z0[0] - a, z0: z + z0[1] - b, x1: x + z0[0] + a, z1: z + z0[1] + b, alto: h }; }
export const kitMalla = (m, lejos) => { const l = new Lienzo((p, n) => [luzObjeto(n), 0], 0.004, true); MUEBLES[m][lejos ? 'lejos' : 'dibuja'](l); return l; };

export function hornearMuebles(ruta) {
  const modelos = {};
  for (const [n, m] of Object.entries(MUEBLES)) { const a = kitMalla(n, false), b = kitMalla(n, true); if (b.triangulos > 12) throw new Error(`${n}_lejos tiene ${b.triangulos} triángulos: máximo 12`); modelos[n] = { malla: a.malla, datos: { huella: m.huella, ...(m.datos ?? {}) } }; modelos[`${n}_lejos`] = { malla: b.malla }; }
  escribirKit(ruta, modelos); compactar(ruta);
  return Object.entries(modelos).map(([n, m]) => `${n} ${m.malla.triangulos}`).join(', ');
}
if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  const ruta = path.join(AQUI, '../../../app/src/main/assets/WORLD3D/interiores/muebles.p3d'); console.log(hornearMuebles(ruta)); console.log(fs.statSync(ruta).size, 'bytes');
}
