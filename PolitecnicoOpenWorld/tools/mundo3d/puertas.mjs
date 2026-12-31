// Puertas para entrar a los edificios de un campus: una por edificio con nombre, junto a su pared y solo donde se llega caminando
// desde el punto de aparición. Las lee el juego de la cabecera (`puertas`).  node puertas.mjs archivo.p3d…
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const PASO = 0.5, CUERPO = 0.45, AFUERA = 1.3, FRENTE = 2.6;
const ES_EDIFICIO = /edificio|biblioteca|cafeter|auditorio|gimnasio|gobierno|laborator/i, SIN_ENTRADA = /en obra|estacionamiento/i;

const area = (p) => { let s = 0; for (let i = 0, j = p.length - 2; i < p.length; j = i, i += 2) s += p[j] * p[i + 1] - p[i] * p[j + 1]; return Math.abs(s) / 2; };
const dentro = (p, x, z) => { let d = false; for (let i = 0, j = p.length - 2; i < p.length; j = i, i += 2) if ((p[i + 1] > z) !== (p[j + 1] > z) && x < (p[j] - p[i]) * (z - p[i + 1]) / (p[j + 1] - p[i + 1]) + p[i]) d = !d; return d; };
const aSegmento = (x, z, a, b, c, d) => { const dx = c - a, dz = d - b, t = Math.max(0, Math.min(1, ((x - a) * dx + (z - b) * dz) / (dx * dx + dz * dz || 1))); return Math.hypot(x - a - dx * t, z - b - dz * t); };
const aBorde = (p, x, z) => { let m = Infinity; for (let i = 0, j = p.length - 2; i < p.length; j = i, i += 2) m = Math.min(m, aSegmento(x, z, p[j], p[j + 1], p[i], p[i + 1])); return m; };

/** Celdas a las que llega una persona desde la aparición. */
function alcance(c) {
  const xs = c.perimetro.filter((_, i) => !(i % 2)), zs = c.perimetro.filter((_, i) => i % 2), x0 = Math.min(...xs), z0 = Math.min(...zs);
  const W = Math.ceil((Math.max(...xs) - x0) / PASO), H = Math.ceil((Math.max(...zs) - z0) / PASO), lleno = new Uint8Array(W * H), pasa = new Uint8Array(W * H);
  const tapar = (a, b, d, e, f) => { for (let j = Math.max(0, Math.floor((b - CUERPO - z0) / PASO)); j <= Math.min(H - 1, (e + CUERPO - z0) / PASO); j++) for (let i = Math.max(0, Math.floor((a - CUERPO - x0) / PASO)); i <= Math.min(W - 1, (d + CUERPO - x0) / PASO); i++) if (!lleno[j * W + i] && f(x0 + (i + 0.5) * PASO, z0 + (j + 0.5) * PASO)) lleno[j * W + i] = 1; };
  for (const { p } of c.colisiones) { const X = p.filter((_, i) => !(i % 2)), Z = p.filter((_, i) => i % 2); tapar(Math.min(...X), Math.min(...Z), Math.max(...X), Math.max(...Z), (x, z) => dentro(p, x, z) || aBorde(p, x, z) < CUERPO); }
  for (const [a, b, d, e] of c.muros) tapar(Math.min(a, d), Math.min(b, e), Math.max(a, d), Math.max(b, e), (x, z) => aSegmento(x, z, a, b, d, e) < CUERPO);
  for (const [x, z] of [...c.arboles, ...c.faroles]) tapar(x, z, x, z, (a, b) => Math.hypot(a - x, b - z) < CUERPO + 0.15);
  const celda = (x, z) => { const i = Math.floor((x - x0) / PASO), j = Math.floor((z - z0) / PASO); return i < 0 || j < 0 || i >= W || j >= H ? -1 : j * W + i; };
  const ini = celda(c.aparicion.x, c.aparicion.z), cola = [ini]; pasa[ini] = 1;
  while (cola.length) { const k = cola.pop(), i = k % W; for (const n of [i > 0 ? k - 1 : -1, i < W - 1 ? k + 1 : -1, k - W, k + W]) if (n >= 0 && n < W * H && !pasa[n] && !lleno[n] && dentro(c.perimetro, x0 + (n % W + 0.5) * PASO, z0 + (Math.floor(n / W) + 0.5) * PASO)) { pasa[n] = 1; cola.push(n); } }
  return (x, z) => { const k = celda(x, z); return k >= 0 && pasa[k] === 1; };
}

export function calcularPuertas(c) {
  const llega = alcance(c), edificios = c.lugares.filter((l) => ES_EDIFICIO.test(l.n) && !SIN_ENTRADA.test(l.n)), suyos = new Map(edificios.map((l) => [l, []]));
  for (const q of c.colisiones) {
    if (q.h < 2.2 || area(q.p) < 12) continue;
    let x = 0, z = 0; for (let i = 0; i < q.p.length; i += 2) { x += q.p[i] * 2 / q.p.length; z += q.p[i + 1] * 2 / q.p.length; }
    const [d, l] = c.lugares.filter((o) => ES_EDIFICIO.test(o.n)).map((o) => [Math.hypot(o.x - x, o.z - z) / Math.max(12, o.r), o]).sort((a, b) => a[0] - b[0])[0]; if (d < 1 && suyos.has(l)) suyos.get(l).push(q);
  }
  const puertas = [], sin = [], r = (v) => Math.round(v * 100) / 100;
  for (const [l, cuerpos] of suyos) {
    let mejor = null;
    for (const { p } of cuerpos) for (let i = 0; i < p.length; i += 2) {
      const j = (i + 2) % p.length, dx = p[j] - p[i], dz = p[j + 1] - p[i + 1], largo = Math.hypot(dx, dz); if (largo < 1.6) continue;
      const n = Math.max(1, Math.round(largo / 2));
      for (let k = 0; k < n; k++) for (const s of [1, -1]) {
        const t = (k + 0.5) / n, ax = p[i] + dx * t, az = p[i + 1] + dz * t, nx = -dz / largo * s, nz = dx / largo * s, x = ax + nx * AFUERA, z = az + nz * AFUERA;
        if (dentro(p, x, z) || !llega(x, z) || !llega(ax + nx * FRENTE, az + nz * FRENTE)) continue;
        // La más cercana al centro del edificio y, entre parecidas, la que mira a la plaza.
        const nota = Math.hypot(x - l.x, z - l.z) + Math.hypot(x - c.aparicion.x, z - c.aparicion.z) * 0.15; if (!mejor || nota < mejor.nota) mejor = { nota, x, z };
      }
    }
    if (!mejor) { sin.push(l.n); continue; }
    const xs = cuerpos.flatMap((q) => q.p.filter((_, i) => !(i % 2))), zs = cuerpos.flatMap((q) => q.p.filter((_, i) => i % 2));
    puertas.push({ n: l.n, x: r(mejor.x), z: r(mejor.z), ancho: Math.round(Math.max(...xs) - Math.min(...xs)), fondo: Math.round(Math.max(...zs) - Math.min(...zs)) });
  }
  return { puertas, sin };
}

/** Escribe las puertas en la cabecera; las mallas no se tocan. Se puede repetir. */
export function ponerPuertas(ruta) {
  const b = fs.readFileSync(ruta), n = b.readUInt32LE(4), json = JSON.parse(b.toString('utf8', 8, 8 + n)), { puertas, sin } = calcularPuertas(json);
  json.puertas = puertas; let t = JSON.stringify(json); while (Buffer.byteLength(t) % 4) t += ' ';
  const j = Buffer.from(t), cab = Buffer.from(b.subarray(0, 8)); cab.writeUInt32LE(j.length, 4);
  fs.writeFileSync(ruta + '.pue', Buffer.concat([cab, j, b.subarray(8 + n)])); fs.renameSync(ruta + '.pue', ruta);
  console.log(`${path.basename(ruta)}: ${puertas.length} puertas${sin.length ? '; sin paso a pie: ' + sin.join(', ') : ''}`);
}

if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) for (const f of process.argv.slice(2)) ponerPuertas(f);
