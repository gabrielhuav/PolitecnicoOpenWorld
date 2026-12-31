// Trae a POW los coches de la carpeta carros/ de Salones IPN / Salones UAM (es la misma en los dos) y los deja en coches_salones.json.gz.
//   node importar_coches.mjs [carpeta de Salones]     después: node kit.mjs --previa
// Solo hace falta correrlo al cambiar FLOTA o cuando Salones redibuja un coche; kit.mjs lee el .gz y no necesita el otro repositorio.
import fs from 'node:fs';
import path from 'node:path';
import zlib from 'node:zlib';
import { register } from 'node:module';
import { fileURLToPath, pathToFileURL } from 'node:url';

const AQUI = path.dirname(fileURLToPath(import.meta.url));
export const RUTA_COCHES = path.join(AQUI, 'coches_salones.json.gz');
/** Nombre en POW -> clave en el catálogo de Salones. Los nombres viejos se conservan: el juego y los guardados los usan. */
export const FLOTA = {
  tsuru: 'd001', vocho: 'd197', taxi: 'taxi5', taxi_aveo: 'taxi3', taxi_vocho: 'tz12', aveo: 'd015', versa: 'd013', jetta: 'd007', vento: 'd109', chevy: 'd045', march: 'd052', spark: 'd047',
  pickup: 'd096', deportivo: 'd200', corvette: 'd1149', charger: 'd019', superdeportivo: 'd1123', superdeportivo_v12: 'd1124', camioneta: 'd186', camioneta_grande: 'd080',
  combi: 'd216', urvan: 'd105', vagoneta: 'd085', patrulla: 's01', ambulancia: 's19', pesero: 'v02', camion: 'v03', camion_caja: 'v19', trailer: 'v27',
};

/** El catálogo viene en luz lineal; el juego pinta en sRGB. */
const srgb = (x) => Math.round(255 * Math.min(1, x <= 0.0031308 ? x * 12.92 : 1.055 * x ** (1 / 2.4) - 0.055));

/** Ojos de quien maneja (izquierda = +x), para la vista en primera persona. En los coches salen de la cabina; en lo demás, de la trompa. */
const ojos = (d) => d.cabina?.length === 4 ? [d.ancho * 0.21, d.alto * 0.81, d.cabina[2] - 0.35] : [d.ancho * 0.24, Math.min(2.1, d.H * 0.72), (d.partes?.[0]?.[0] ? d.partes[0][1] / 2 - 2.5 : d.largo / 2 - 0.9)];

async function importar(salones) {
  const tres = ['campus-escom/vendor/three.module.js', 'campus/vendor/three.module.min.js'].map((p) => path.join(salones, p)).find((p) => fs.existsSync(p));
  if (!tres) throw new Error(`No encuentro three.js dentro de ${salones}`);
  register('data:text/javascript,' + encodeURIComponent(`export async function resolve(s,c,n){return s==='three'?{url:${JSON.stringify(pathToFileURL(tres).href)},shortCircuit:true}:n(s,c)}`));
  const m = await import(pathToFileURL(path.join(salones, 'carros', 'muestrario.mjs')).href), fuera = {};
  for (const [n, id] of Object.entries(FLOTA)) {
    for (const fino of [false, true]) {
    const g = m.geometriaDe(id, fino), a = g.attributes, mm = (x) => Array.from(x, (v) => Math.round(v * 1000));
    fuera[fino ? n + '_fino' : n] = { id, nombre: m.datoDe(id).nombre, ojos: ojos(m.datoDe(id)), p: mm(a.position.array), n: Array.from(a.normal.array, (v) => Math.round(v * 100)), c: Array.from(a.color.array, srgb), a: Array.from(a.acabado.array), i: Array.from(g.index.array) };
    }
  }
  fs.writeFileSync(RUTA_COCHES, zlib.gzipSync(JSON.stringify(fuera), { level: 9 }));
  console.log(`${Object.keys(fuera).length} coches, ${(fs.statSync(RUTA_COCHES).size / 1024).toFixed(0)} KB`);
}

if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) await importar(path.resolve(process.argv[2] ?? path.join(AQUI, '../../../../../../../Salones-IPN')));
