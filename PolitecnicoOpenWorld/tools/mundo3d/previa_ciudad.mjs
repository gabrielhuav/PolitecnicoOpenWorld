// Fotos de la ciudad del juego sin teléfono ni navegador: lee lo que exporta CiudadRealTest y lo dibuja con las texturas del juego.
//   node previa_ciudad.mjs <ciudad.p3d> <salida.png> "x,z,rumbo[,alto[,cabeceo]]" …   (rumbo en grados: 0 = norte, 90 = este)
//   opciones: --campus uam_azc|escom   suma el campus horneado      --entre 1|2|4   textura completa, a la mitad o a la cuarta parte
//             --tam 800x400            tamaño de cada foto          --cols 2        fotos por renglón      --noche
// La ciudad se exporta con CiudadRealTest y -Dmundo3d.exportar (ver «Verlo en la PC» en 09_MUNDO_3D.md). Necesita Python con Pillow.
import path from 'node:path';
import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import { escribirPng, leerP3d } from './p3d.mjs';
import { ambiente } from './visor/ligero.js';
import { sellar, abrir, MUNDO as PASOS } from './visor/sello.js';

const AQUI = path.dirname(fileURLToPath(import.meta.url)), MUNDO = path.join(AQUI, '..', '..', 'app', 'src', 'main', 'assets', 'WORLD3D');
const args = process.argv.slice(2), op = (n, d) => { const i = args.indexOf(n); return i < 0 ? d : args.splice(i, 2)[1]; };
const campus = op('--campus'), entre = +op('--entre', 1), [W, H] = op('--tam', '800x400').split('x').map(Number), cols = +op('--cols', 2);
const noche = args.includes('--noche') && !!args.splice(args.indexOf('--noche'), 1), lejos = +op('--lejos', 320), cerca = +op('--cerca', 110);
const [ciudad, salida, ...vistas] = args;

/** Textura del juego con sus niveles chicos, como los arma la tarjeta gráfica. */
function textura(n, k = entre) {
  const py = `import sys\nfrom PIL import Image\nim=Image.open(sys.argv[1]).convert('RGBA'); k=int(sys.argv[2])\nim=im if k==1 else im.reduce(k)\nsys.stdout.buffer.write(im.width.to_bytes(4,'little')+im.height.to_bytes(4,'little')+im.tobytes())`;
  const b = execFileSync('python', ['-c', py, path.join(MUNDO, n + '.webp'), String(k)], { maxBuffer: 1 << 28 });
  let w = b.readUInt32LE(0), h = b.readUInt32LE(4), d = b.subarray(8); const niveles = [{ w, h, d }];
  while (w > 16) {
    const w2 = w >> 1, h2 = h >> 1, q = new Uint8Array(w2 * h2 * 4);
    for (let y = 0; y < h2; y++) for (let x = 0; x < w2; x++) for (let k = 0; k < 4; k++) { const o = ((y * 2) * w + x * 2) * 4 + k; q[(y * w2 + x) * 4 + k] = (d[o] + d[o + 4] + d[o + w * 4] + d[o + w * 4 + 4] + 2) >> 2; }
    niveles.push({ w: w2, h: h2, d: q }); w = w2; h = h2; d = q;
  }
  return niveles;
}
/** Con qué textura va cada capa de Capa (AtlasPs1.kt) y cuáles se recortan por transparencia. */
const TEX = [0, 0, 0, 0, 0, 0, 0, 1, 2, 2, 2, 3], HUECO = [0, 1, 0, 1, 0, 0, 0, 0, 0, 1, 1, 0], ORDEN = [2, 5, 6, 0, 7, 8, 1, 3, 9, 10, 11];
// La hoja de letreros ya mide la mitad: el juego solo la reduce en BAJA.
const T = [['atlas'], ['fachadas'], ['objetos'], ['letreros', Math.max(1, entre / 2)]].map((a) => { try { return textura(...a); } catch { return null; } });

// Sin sombras proyectadas: aquí solo van las dos luces de la hora (sol y cielo) según hacia dónde mira cada cara.
const leer = (r) => { const p = leerP3d(r); sellar(p.json, p.bin); return p; }, AMB = ambiente(noche ? 22 : 13);
const pack = leer(ciudad), partes = pack.json.zonas.map((q) => ({ bin: pack.bin, q }));
if (campus) { const p = leer(path.join(MUNDO, campus + '.p3d')); partes.push(...p.json.zonas.map((q) => ({ bin: p.bin, q }))); }

function foto(cx, cz, rumbo, alto = 1.7, cabeceo = 0) {
  const im = new Uint8Array(W * H * 4), zb = new Float32Array(W * H).fill(Infinity);
  const cielo = AMB.horizonte.map((c) => c * 255), farol = noche ? [1.15, 0.76, 0.38] : [0, 0, 0];
  for (let i = 0; i < W * H; i++) im.set([...cielo, 255], i * 4);
  const r = rumbo * Math.PI / 180, p = cabeceo * Math.PI / 180, S = Math.sin(r), C = Math.cos(r);
  const F = [S * Math.cos(p), Math.sin(p), -C * Math.cos(p)], R = [C, 0, S], U = [-S * Math.sin(p), Math.cos(p), C * Math.sin(p)], k = H / 2 / Math.tan(30 * Math.PI / 180);
  let tris = 0;
  for (const c of ORDEN) for (const { bin, q } of partes) {
    const [ini, n] = q.capas[c] ?? [0, 0]; if (!n || !T[TEX[c]]) continue;
    const dx = Math.max(q.min[0] - cx, 0, cx - q.max[0]), dz = Math.max(q.min[2] - cz, 0, cz - q.max[2]), d = Math.hypot(dx, dz);
    if (d > lejos || ((c === 5 || c === 10 || c === 11) && d > cerca) || (c === 6 && d <= cerca)) continue;
    const V = new Map(), v = (i) => {
      let a = V.get(i); if (a) return a;
      const b = q.v + i * 16, x = bin.readInt16LE(b) * q.escala + q.x - cx, y = bin.readInt16LE(b + 2) * q.escala - alto, z = bin.readInt16LE(b + 4) * q.escala + q.z - cz, l = bin[b + 15] / 255, w = bin.readUInt16LE(b + 6), m = w & 7;
      const n = abrir(w >> 3, PASOS), enc = noche && m === 2 ? [1.35, 1.25, 1] : null, s = Math.max(0, n[0] * AMB.dir[0] + n[1] * AMB.dir[1] + n[2] * AMB.dir[2]);
      const luz = [0, 1, 2].map((j) => AMB.rebote[j] + (AMB.cielo[j] - AMB.rebote[j]) * (n[1] * 0.5 + 0.5) + AMB.sol[j] * s);
      a = [x * R[0] + y * R[1] + z * R[2], x * U[0] + y * U[1] + z * U[2], x * F[0] + y * F[1] + z * F[2], bin.readUInt16LE(b + 8) / 65535, bin.readUInt16LE(b + 10) / 65535,
        ...[0, 1, 2].map((j) => bin[b + 12 + j] / 255 * (enc ? enc[j] : luz[j] + l * farol[j])), m === 1 || m === 5 ? 1 : 0];
      V.set(i, a); return a;
    };
    const cl = 0.15, tx = T[TEX[c]];
    for (let t = 0; t < n; t += 3) {
      let po = [0, 1, 2].map((j) => v(bin.readUInt16LE(q.i + (ini + t + j) * 2)));
      if (po.every((a) => a[2] < cl) || po.every((a) => a[0] * k > a[2] * W / 2) || po.every((a) => -a[0] * k > a[2] * W / 2)) continue;
      if (po.some((a) => a[2] < cl)) { const s = []; po.forEach((a, i) => { const b = po[(i + 1) % 3]; if (a[2] >= cl) s.push(a); if ((a[2] >= cl) !== (b[2] >= cl)) { const f = (cl - a[2]) / (b[2] - a[2]); s.push(a.map((x, j) => x + (b[j] - x) * f)); } }); po = s; }
      const P = po.map((a) => [W / 2 + a[0] / a[2] * k, H / 2 - a[1] / a[2] * k, 1 / a[2], a]); tris++;
      for (let i = 1; i + 1 < P.length; i++) triangulo(im, zb, P[0], P[i], P[i + 1], tx, HUECO[c], c === 1, cielo);
    }
  }
  console.log(`(${cx}, ${cz}) rumbo ${rumbo}: ${tris} triángulos`);
  return im;
}

function triangulo(im, zb, a, b, c, tx, hueco, marca, cielo) {
  const area = (b[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (b[1] - a[1]);
  if (Math.abs(area) < 1e-9 || (area > 0 && !hueco)) return;
  const x0 = Math.max(0, Math.floor(Math.min(a[0], b[0], c[0]))), x1 = Math.min(W - 1, Math.ceil(Math.max(a[0], b[0], c[0]))), y0 = Math.max(0, Math.floor(Math.min(a[1], b[1], c[1]))), y1 = Math.min(H - 1, Math.ceil(Math.max(a[1], b[1], c[1])));
  const A = a[3], B = b[3], D = c[3], w0 = tx[0].w, h0 = tx[0].h;
  // Lo que se divide entre z cambia parejo en la pantalla: valor en el origen y lo que sube por pixel en x y en y.
  const plano = (p, q, r) => { const gx = ((q - p) * (c[1] - a[1]) - (r - p) * (b[1] - a[1])) / area, gy = ((r - p) * (b[0] - a[0]) - (q - p) * (c[0] - a[0])) / area; return [p - gx * a[0] - gy * a[1], gx, gy]; };
  const Z = plano(a[2], b[2], c[2]), prende = A[8] + B[8] + D[8] > 1.5, G = [3, 4, 5, 6, 7].map((j) => plano(A[j] * a[2], B[j] * b[2], D[j] * c[2])), e = (g, x, y) => g[0] + g[1] * x + g[2] * y;
  for (let y = y0; y <= y1; y++) for (let x = x0; x <= x1; x++) {
    const px = x + 0.5, py = y + 0.5;
    const l1 = ((px - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (py - a[1])) / area, l2 = ((b[0] - a[0]) * (py - a[1]) - (px - a[0]) * (b[1] - a[1])) / area;
    if (l1 < 0 || l2 < 0 || l1 + l2 > 1) continue;
    const iz = e(Z, px, py), z = 1 / iz, o = y * W + x;
    if (z * (marca ? 0.998 : 1) >= zb[o]) continue;
    const u = e(G[0], px, py) * z, v = e(G[1], px, py) * z, zx = 1 / e(Z, px + 1, py), zy = 1 / e(Z, px, py + 1);
    const du = Math.max(Math.hypot((e(G[0], px + 1, py) * zx - u) * w0, (e(G[1], px + 1, py) * zx - v) * h0), Math.hypot((e(G[0], px, py + 1) * zy - u) * w0, (e(G[1], px, py + 1) * zy - v) * h0));
    const m = tx[Math.max(0, Math.min(tx.length - 1, Math.round(Math.log2(Math.max(1e-6, du)))))];
    const i = (Math.min(m.h - 1, Math.max(0, Math.floor(v * m.h))) * m.w + Math.min(m.w - 1, Math.max(0, Math.floor(u * m.w)))) * 4;
    if (hueco && m.d[i + 3] < 128) continue;
    zb[o] = z;
    const f = Math.max(0, Math.min(1, (z - lejos * 0.3) / (lejos * 0.66))) ** 2, vid = noche && prende && m.d[i + 3] > 180 && m.d[i + 3] < 200 && !hueco;
    for (let j = 0; j < 3; j++) { let s = m.d[i + j] * e(G[2 + j], px, py) * z; if (vid) s = [250, 200, 110][j]; im[o * 4 + j] = Math.max(0, Math.min(255, s * (1 - f) + cielo[j] * f)); }
  }
}

const fotos = vistas.map((v) => foto(...v.split(',').map(Number))), filas = Math.ceil(fotos.length / cols), todo = new Uint8Array(W * cols * H * filas * 4).fill(255);
fotos.forEach((im, i) => { for (let y = 0; y < H; y++) todo.set(im.subarray(y * W * 4, (y + 1) * W * 4), ((Math.floor(i / cols) * H + y) * W * cols + (i % cols) * W) * 4); });
escribirPng(salida, W * cols, H * filas, todo);
