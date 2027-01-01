// Modelos en poste con la CUARTA textura (letreros.webp): las 32 señales de tránsito y los rótulos que van de pie en la banqueta (T05).
//   python -B lote_letreros.py   antes: arma la textura y la lista de celdas
//   node kit_letreros.mjs        -> salida/lotes/T05/letreros.p3d y letreros_modelos.png (no toca assets/WORLD3D)
// La lámina se recorta con la forma del modelo, no con transparencia: todo va en SOLIDO. Base en y = 0, frente = +z.
import fs from 'node:fs';
import path from 'node:path';
import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import { CAPA, CELDA, Malla, compactar, dibujar, escribirKit, escribirPng, leerP3d, objetosDeP3d } from './p3d.mjs';

const AQUI = path.dirname(fileURLToPath(import.meta.url)), SAL = path.join(AQUI, 'salida', 'lotes', 'T05'), RUTA = path.join(SAL, 'letreros.p3d');
const json = (n) => JSON.parse(fs.readFileSync(path.join(SAL, n), 'utf8'));
// Mientras celdas.json no tenga la lista `letreros`, sus números se agregan aquí: cuarta textura = 3 × 128.
json('celdas_letreros.json').letreros.forEach((h, s) => h.celdas.forEach((n, c) => { const i = 3 * 128 + s * 16 + c; if (CELDA[n] !== undefined && CELDA[n] !== i) throw new Error(`${n} ya tiene otro número`); CELDA[n] = i; }));
const PIEZAS = json('colocacion.json').piezas, LISO = 'letrero_liso', GALV = [150, 154, 154], REVERSO = [142, 146, 146];

/** Contorno de la lámina en fracción de su cuadro (x a la derecha, y hacia arriba), antihorario y apenas metido para no tocar la orilla vacía. */
const META = 0.028, dentro = (l) => l.map(([x, y]) => [0.5 + (x - 0.5) * (1 - 2 * META), 0.5 + (y - 0.5) * (1 - 2 * META)]);
const CONTORNO = {
  octagono: dentro([[0.293, 0], [0.707, 0], [1, 0.293], [1, 0.707], [0.707, 1], [0.293, 1], [0, 0.707], [0, 0.293]]),
  cuadro: dentro([[0.08, 0], [0.92, 0], [1, 0.08], [1, 0.92], [0.92, 1], [0.08, 1], [0, 0.92], [0, 0.08]]),
  rombo: dentro([[0.45, 0.03], [0.55, 0.03], [0.97, 0.45], [0.97, 0.55], [0.55, 0.97], [0.45, 0.97], [0.03, 0.55], [0.03, 0.45]]),
  triangulo: dentro([[0.46, 0.04], [0.54, 0.04], [0.975, 0.9], [0.93, 0.985], [0.07, 0.985], [0.025, 0.9]]),
  disco: dentro(Array.from({ length: 12 }, (_, i) => { const t = (i + 0.5) / 12 * 2 * Math.PI; return [0.5 + Math.sin(t) * 0.5, 0.5 - Math.cos(t) * 0.5]; })),
  rectangulo: [[0.004, 0.004], [0.996, 0.004], [0.996, 0.996], [0.004, 0.996]],
};

/** Lámina de [an] × [al] m con su base a [y] m, en poste galvanizado. El reverso es gris y no lleva dibujo. */
function enPoste(n, an, al, y) {
  const P = new Malla(0.004), c = CONTORNO[PIEZAS[n].forma], z = 0.05;
  P.cilindro(0, 0, 0, 0.035, 0.035, y + al * 0.9, 5, { celda: LISO, color: GALV, uv: [0.2, 0.2, 0.8, 0.8] });
  const abanico = (l, o, uv) => { for (let i = 1; i < l.length - 1; i++) P.tri(...[l[0], l[i], l[i + 1]].map(([a, b]) => [(a - 0.5) * an, y + b * al, z]), [l[0], l[i], l[i + 1]].map(uv), o); };
  abanico(c, { celda: n, sombra: 0.96 }, ([a, b]) => [a, 1 - b]);
  abanico([...c].reverse(), { celda: LISO, color: REVERSO, sombra: 0.8 }, () => [0.5, 0.5]);
  return { malla: P, datos: { tipo: 'letrero' } };
}

// Lado en metros. Las de tránsito de ciudad miden cerca de 61 cm; van un poco más grandes, como el ALTO de siempre (0.76).
const LADO = { senal_senal_alto: 0.76, senal_senal_ceda_paso: 0.82, senal_sentido_unico: 0.96, senal_ruta_evacuacion: 0.8 };
const ROTULOS = { letrero_pesero_ruta_23: 0.62, letrero_taxi_sitio: 0.7, letrero_estacionamiento: 0.8, letrero_canchas: 0.8 };
/** senal_senal_alto → poste_alto; letrero_taxi_sitio → poste_taxi_sitio. */
const nombre = (n) => 'poste_' + n.replace(/^senal_(senal_)?/, 's_').replace(/^letrero_/, 'r_');

export function armar() {
  const m = {};
  for (const [n, p] of Object.entries(PIEZAS)) {
    if (p.modo !== 'poste') continue;
    const rombo = p.forma === 'rombo', an = LADO[n] ?? ROTULOS[n] ?? (rombo ? 0.84 : 0.62);
    m[nombre(n)] = enPoste(n, an, an / p.proporcion, rombo ? 1.9 : 2);
  }
  return m;
}

const leerWebp = (ruta) => {
  const b = execFileSync('python', ['-c', 'import sys\nfrom PIL import Image\nim=Image.open(sys.argv[1]).convert("RGBA")\nsys.stdout.buffer.write(im.width.to_bytes(4,"little")+im.height.to_bytes(4,"little")+im.tobytes())', ruta], { maxBuffer: 1 << 28 });
  return { w: b.readUInt32LE(0), h: b.readUInt32LE(4), d: b.subarray(8) };
};

const modelos = armar();
escribirKit(RUTA, modelos); compactar(RUTA);
const T = Object.values(modelos).map((m) => m.malla.triangulos ?? m.malla.capas[CAPA.SOLIDO].length / 3);
console.log(`letreros.p3d ${(fs.statSync(RUTA).size / 1024).toFixed(1)} KB, ${T.length} modelos, ${T.reduce((a, b) => a + b, 0)} triángulos (máx. ${Math.max(...T)})`);

// Retrato: los 36 por el frente y, en el último renglón, el reverso de uno de cada forma; y revisa que ningún triángulo tome parte transparente de su celda.
const atlas = leerWebp(path.join(SAL, 'letreros.webp')), kit = leerP3d(RUTA), S = 240, cols = 9, malos = [];
const formaDe = Object.fromEntries(Object.entries(PIEZAS).map(([n, p]) => [nombre(n), p.forma])), vistas = new Set();
const reversos = kit.json.modelos.filter((p) => !vistas.has(formaDe[p.n]) && vistas.add(formaDe[p.n])), filaReversos = Math.ceil(kit.json.modelos.length / cols);
const filas = filaReversos + Math.ceil(reversos.length / cols), im = new Uint8Array(cols * S * filas * S * 4).fill(255);
const retrato = (p, celda, grados) => {
  const a = grados * Math.PI / 180, d = 4.2, r = dibujar({ objetos: objetosDeP3d(kit, p), cam: { ojo: [Math.sin(a) * d, 1.75, Math.cos(a) * d], a: [0, 1.75, 0], fov: 30 }, w: S, h: S, atlas });
  const x = (celda % cols) * S, y = Math.floor(celda / cols) * S;
  for (let j = 0; j < S; j++) im.set(r.d.subarray(j * S * 4, (j + 1) * S * 4), ((y + j) * cols * S + x) * 4);
};
kit.json.modelos.forEach((p, n) => {
  const ob = objetosDeP3d(kit, p);
  for (const o of ob) for (let i = 0; i < o.idx.length; i += 3) {
    const q = [0, 1, 2].map((k) => o.idx[i + k] * 10).map((v) => [o.v[v + 4], o.v[v + 5]]);
    for (let a = 0; a <= 16; a++) for (let b = 0; b <= 16 - a; b++) {
      const f = a / 16, g = b / 16, e = 1 - f - g, x = Math.floor((q[0][0] * f + q[1][0] * g + q[2][0] * e) * atlas.w), y = Math.floor((q[0][1] * f + q[1][1] * g + q[2][1] * e) * atlas.h);
      if (atlas.d[(y * atlas.w + x) * 4 + 3] < 128 && !malos.includes(p.n)) malos.push(p.n);
    }
  }
  retrato(p, n, 22);
});
reversos.forEach((p, k) => retrato(p, filaReversos * cols + k, 205));
escribirPng(path.join(SAL, 'letreros_modelos.png'), cols * S, filas * S, im);
console.log(malos.length ? 'TOMAN PARTE VACÍA: ' + malos.join(', ') : 'ninguna lámina toma parte vacía'); console.log(kit.json.modelos.map((p) => p.n).join(' '));
