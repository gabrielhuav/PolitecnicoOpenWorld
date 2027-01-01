// Escribe WORLD3D/interiores/indice.json con los paquetes que hay y el campus que está instalado.   node indexar.mjs
// Los puntos de afuera salen de las 'puertas' del campus (por nombre); si se instala otro campus basta con correrlo otra vez.
import fs from 'node:fs';
import path from 'node:path';
import zlib from 'node:zlib';
import { AQUI } from './lienzo.mjs';
import { PAQUETES } from './malla_interior.mjs';
import { dentro } from './luces.mjs';

const MUNDO = path.join(PAQUETES, '..'), r2 = (v) => Math.round(v * 100) / 100, campus = {}, avisos = [];
function abrirCampus(c) { if (campus[c]) return campus[c]; const b = fs.readFileSync(path.join(MUNDO, `${c}.p3d`)), j = JSON.parse(b.subarray(8, 8 + b.readUInt32LE(4)).toString('utf8')); return (campus[c] = { json: j, suma: zlib.crc32(b) }); }
const choca = (j, x, z) => j.colisiones.some(({ p }) => { const q = []; for (let i = 0; i < p.length; i += 2) q.push([p[i], p[i + 1]]); return dentro(q, x, z) || q.some((a, i) => { const b = q[(i + 1) % q.length], dx = b[0] - a[0], dz = b[1] - a[1], t = Math.max(0, Math.min(1, ((x - a[0]) * dx + (z - a[1]) * dz) / (dx * dx + dz * dz || 1))); return Math.hypot(x - a[0] - dx * t, z - a[1] - dz * t) < 0.45; }); });

const edificios = fs.readdirSync(path.join(AQUI, 'fichas')).filter((f) => f.endsWith('.json')).sort().map((f) => {
  const fi = JSON.parse(fs.readFileSync(path.join(AQUI, 'fichas', f), 'utf8')), base = { id: fi.id, campus: fi.campus, clave: fi.clave, nombre: fi.nombre, nombres: fi.nombres };
  if (fi.sin_entrada) return { ...base, sin_entrada: true, ...(fi.motivo ? { motivo: fi.motivo } : {}) };
  const ruta = path.join(PAQUETES, `${fi.id}.p3d`), b = fs.readFileSync(ruta), I = JSON.parse(b.subarray(8, 8 + b.readUInt32LE(4)).toString('utf8')).interior, { json: j } = abrirCampus(fi.campus);
  const pc = j.puertas.find((p) => fi.nombres.includes(p.n)); if (!pc) avisos.push(`${fi.id}: el campus instalado no tiene puerta con ninguno de estos nombres: ${fi.nombres.join(' | ')}`);
  const puertas = I.puertas.map((p, k) => {
    const obligado = fi.puertas.find((q) => q.id === p.id)?.afuera, sale = p.rumbo + Math.PI + I.giro, c = Math.cos(I.giro), s = Math.sin(I.giro);
    // La primera puerta usa la del campus; las demás, su lugar en el edificio pasado a los ejes del campus.
    let [x, z] = obligado ? [obligado.x, obligado.z] : k === 0 && pc ? [pc.x, pc.z] : [I.ox + p.x * c - p.z * s, I.oz + p.x * s + p.z * c], n = 0;
    while (!obligado && choca(j, x, z) && n++ < 24) { x += Math.sin(sale) * 0.25; z -= Math.cos(sale) * 0.25; } if (choca(j, x, z)) avisos.push(`${fi.id} ${p.id}: el punto de afuera sigue dentro de un choque (${r2(x)}, ${r2(z)})`); else if (n) avisos.push(`${fi.id} ${p.id}: se movió ${(n * 0.25).toFixed(2)} m hacia la calle`);
    let rumbo = obligado?.rumbo ?? sale; rumbo = Math.atan2(Math.sin(rumbo), Math.cos(rumbo)); return { id: p.id, ...(p.nombre ? { nombre: p.nombre } : {}), nivel: p.nivel, afuera: { x: r2(x), z: r2(z), rumbo: +rumbo.toFixed(4) }, adentro: p.llegada };
  });
  return { ...base, ancho: I.columnas * I.paso, fondo: I.filas * I.paso, bytes: b.length, niveles: I.niveles.map(({ sala, piso, nombre, corto, entrada }) => ({ sala, piso, nombre, corto, entrada })), puertas, puentes: (I.puentes ?? []).map(({ id, nivel, hacia, par }) => ({ id, nivel, hacia, par, ...(fs.existsSync(path.join(PAQUETES, `${hacia}.p3d`)) ? {} : { cerrado: true }) })) };
});
const sal = { version: 1, campus: Object.fromEntries(Object.entries(campus).map(([c, q]) => [c, { archivo: `${c}.p3d`, suma: q.suma }])), edificios };
fs.writeFileSync(path.join(PAQUETES, 'indice.json'), JSON.stringify(sal, null, 1) + '\n'); console.log(edificios.map((e) => `${e.id}: ${JSON.stringify(e.puertas?.map((p) => p.afuera))}`).join('\n')); for (const a of avisos) console.log('aviso:', a);
