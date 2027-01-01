// Mallas de la gente hecha a partir de las hojas de GPT (gente.p3d) y sus vistas previas.
// Antes hay que correr `python gente.py`, que mide las hojas y deja la textura y salida/gente.json.
// Uso: node gente.mjs [--solo nombre,nombre] [--hojas] [--cerca] [--juego]
//   --hojas = frente, tres cuartos, perfil, espalda y pasos de cada quien   --cerca = cabeza y cuerpo de cerca
//   --juego = 640x360 con la cámara y los mipmaps del juego
// Esqueleto, luz horneada, poses y visor son los de personajes.mjs.
import fs from 'node:fs';
import path from 'node:path';
import { Figura, modelo, retrato, escena, mosaico, mitad, guardaPng, SALIDA } from './personajes.mjs';
import { escribirKit, compactar, leerP3d, leerPng } from './p3d.mjs';

const DESTINO = path.join(import.meta.dirname, '..', '..', 'app', 'src', 'main', 'assets', 'WORLD3D', 'gente.p3d');
const HUESOS = ['cadera', 'cabeza', 'brazo_izq', 'antebrazo_izq', 'brazo_der', 'antebrazo_der', 'muslo_izq', 'espinilla_izq', 'muslo_der', 'espinilla_der'];
const arg = (n) => { const i = process.argv.indexOf(n); return i < 0 ? null : process.argv[i + 1] ?? ''; }, hay = (f) => process.argv.includes(f);
const G = JSON.parse(fs.readFileSync(path.join(SALIDA, 'gente.json'), 'utf8'));

function persona({ parches, piezas, huesos, datos }) {
  const F = new Figura(parches, G.lado);
  for (const { t, parche, ...o } of piezas) {
    if (t === 'tubo') F.tubo(parche, o.us, o.anillos, o);
    else if (o.p.length === 3) F.tri(o.p, o.uv.map((q) => F.uv(parche, ...q)), o.w, o);
    else F.quad(o.p, o.uv.map((q) => F.uv(parche, ...q)), o.w, o);
  }
  return modelo(F, huesos, datos);
}

const modelos = Object.fromEntries(Object.entries(G.gente).map(([n, g]) => [n, persona(g)]));
// Los nombres comparten mapa con los demás paquetes del juego: uno repetido taparía al otro.
for (const otro of ['personajes.p3d', 'kit.p3d']) for (const m of leerP3d(path.join(path.dirname(DESTINO), otro)).json.modelos) if (modelos[m.n]) throw new Error(`${m.n} ya existe en ${otro}`);
const completo = !arg('--parcial') && !hay('--parcial'), ruta = completo ? DESTINO : path.join(SALIDA, 'gente.p3d');
// La hoja de un --solo no es la del juego: su paquete pisaría al bueno.
if (completo && !G.completo) throw new Error('gente.json viene de --solo: corre python gente.py completo, o usa --parcial');
escribirKit(ruta + '.tmp', modelos, { textura: 'WORLD3D/gente.webp', huesos: HUESOS });
compactar(ruta + '.tmp'); fs.renameSync(ruta + '.tmp', ruta);

const p3d = leerP3d(ruta), tex = leerPng(path.join(SALIDA, 'gente.png')), solo = arg('--solo')?.split(',') ?? p3d.json.modelos.map((m) => m.n);
let tri = 0, ver = 0;
for (const m of p3d.json.modelos) { tri += m.ni / 3; ver += m.nv; if (m.ni / 3 > 300 || hay('--lista')) console.log(m.n.padEnd(44), 'tri', m.ni / 3, m.ni / 3 > 300 ? 'EXCEDE' : '', 'vert', m.nv, 'alto', m.alto); }
const N = p3d.json.modelos.length, kb = fs.statSync(ruta).size / 1024;
console.log(`gente.p3d ${kb.toFixed(0)} KB, ${N} personas, ${(kb / N).toFixed(1)} KB, ${(tri / N).toFixed(0)} triángulos y ${(ver / N).toFixed(0)} vértices cada una`);

const VISTAS = [['quieto', 0], ['quieto', -40], ['quieto', 90], ['quieto', 180], ['paso1', 0], ['paso1', -50], ['paso3', 90], ['paso1', 150]];
if (hay('--hojas')) for (const n of solo) guardaPng(`gente/v_${n}.png`, mosaico(VISTAS.map(([v, y]) => retrato(p3d, tex, n, v, y, { w: 230, h: 460, campo: 2.06, mira: .93 })), VISTAS.length));
if (hay('--cerca')) for (const n of solo) { const a = p3d.json.modelos.find((m) => m.n === n).alto; guardaPng(`gente/c_${n}.png`, mosaico([0, -35, -70, 90, 135, 180].map((y) => retrato(p3d, tex, n, 'quieto', y, { w: 330, h: 400, campo: .72, mira: a - .26, sube: .10, dist: 5 })), 6)); }
if (hay('--juego')) {
  const mips = [tex], T = [], sitios = [['paso1', 0, 0, 180], ['quieto', -1.35, -1.2, 25], ['paso1', 1.5, -.9, -30], ['quieto', -.75, -3.4, 10], ['paso3', .95, -3, 200], ['telefono', 2.4, -4, -20]];
  for (let i = 0; i < 4; i++) mips.push(mitad(mips[i]));
  for (let i = 0; i < solo.length; i += 6) T.push(escena(p3d, mips, solo.slice(i, i + 6).map((n, j) => [n, ...sitios[j]])));
  guardaPng('gente/juego.png', mosaico(T, 3));
}
