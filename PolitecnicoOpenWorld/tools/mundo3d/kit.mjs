// Arma el kit de vehículos, objetos y recogibles del mundo 3D.
//   node kit.mjs            -> WORLD3D/kit.p3d y salida/kit.glb
//   node kit.mjs --previa   -> además, hojas de contacto y una calle de prueba en salida/kit_*.png (unos diez segundos)
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { CAPA, Malla, compactar, dibujar, escribirKit, escribirPng, leerP3d, leerPng, objetosDe, objetosDeP3d } from './p3d.mjs';
import { VEHICULOS as PROPIOS } from './kit_vehiculos.mjs';
import { COCHES } from './kit_coches.mjs';
import { OBJETOS, RECOGIBLES } from './kit_objetos.mjs';

const AQUI = path.dirname(fileURLToPath(import.meta.url)), SALIDA = path.join(AQUI, 'salida');
const RUTA = path.join(AQUI, '..', '..', 'app', 'src', 'main', 'assets', 'WORLD3D', 'kit.p3d'), ATLAS_PNG = path.join(SALIDA, 'atlas.png');

/** Los coches vienen de Salones; de aquí quedan la moto, el mototaxi, la bici y el triciclo, y lo que Salones no reemplace. */
const VEHICULOS = { ...PROPIOS, ...COCHES };

/** Arma todos los modelos: { nombre: { malla, huesos?, datos, tipo } }. */
export function armar() {
  const m = {};
  for (const [tipo, grupo] of [['vehiculo', VEHICULOS], ['objeto', OBJETOS], ['recogible', RECOGIBLES]]) for (const [n, f] of Object.entries(grupo)) { const r = f(); m[n] = { malla: r.malla, huesos: r.huesos, datos: { tipo, ...(r.datos ?? {}) } }; }
  return m;
}

/** glTF 2.0 binario: un nodo por modelo, color por vértice ya en lineal (three.js lo espera así) y el atlas dentro, sin filtrar. */
export function escribirGlb(ruta, modelos, png) {
  const trozos = [], vistas = [], acc = [], mallas = [], nodos = []; let largo = 0;
  const vista = (b, destino) => { const relleno = (4 - (b.length % 4)) % 4; vistas.push({ buffer: 0, byteOffset: largo, byteLength: b.length, ...(destino ? { target: destino } : {}) }); trozos.push(b, Buffer.alloc(relleno)); largo += b.length + relleno; return vistas.length - 1; };
  const lin = (c) => { const x = c / 255; return x <= 0.04045 ? x / 12.92 : ((x + 0.055) / 1.055) ** 2.4; };
  const MAT = { [CAPA.SOLIDO]: 0, [CAPA.SUELO]: 0, [CAPA.RECORTE]: 1, [CAPA.MARCAS]: 1, [CAPA.LUZ]: 2 };
  for (const [n, { malla, huesos, datos }] of Object.entries(modelos)) {
    const prims = [];
    malla.capas.forEach((idx, capa) => {
      if (!idx.length) return;
      const mapa = new Map(), lista = []; const ids = idx.map((i) => { let k = mapa.get(i); if (k === undefined) { k = lista.length; mapa.set(i, k); lista.push(i); } return k; });
      const p = Buffer.alloc(lista.length * 12), uv = Buffer.alloc(lista.length * 8), c = Buffer.alloc(lista.length * 8), w = Buffer.alloc(lista.length * 4), ib = Buffer.alloc(ids.length * 2), a = [1e9, 1e9, 1e9], b = [-1e9, -1e9, -1e9];
      lista.forEach((i, k) => {
        // El juego SUMA la luz; aquí se mezcla: color a tope y la fuerza en el alfa, para que se desvanezca en vez de oscurecer.
        const o = i * 10, v = malla.v, fuerza = capa === CAPA.LUZ ? Math.max(v[o + 6], v[o + 7], v[o + 8]) / 255 : 1;
        for (let j = 0; j < 3; j++) { const x = Math.fround(v[o + j]); p.writeFloatLE(x, k * 12 + j * 4); a[j] = Math.min(a[j], x); b[j] = Math.max(b[j], x); c.writeUInt16LE(Math.round(lin(v[o + 6 + j] / (fuerza || 1)) * 65535), k * 8 + j * 2); }
        c.writeUInt16LE(Math.round(fuerza * 65535), k * 8 + 6); uv.writeFloatLE(v[o + 4], k * 8); uv.writeFloatLE(v[o + 5], k * 8 + 4); w.writeFloatLE(v[o + 3], k * 4);
      });
      ids.forEach((i, k) => ib.writeUInt16LE(i, k * 2));
      const A = (bv, ct, n2, tipo, mas = {}) => { acc.push({ bufferView: bv, componentType: ct, count: n2, type: tipo, ...mas }); return acc.length - 1; };
      prims.push({ attributes: { POSITION: A(vista(p, 34962), 5126, lista.length, 'VEC3', { min: a, max: b }), TEXCOORD_0: A(vista(uv, 34962), 5126, lista.length, 'VEC2'), COLOR_0: A(vista(c, 34962), 5123, lista.length, 'VEC4', { normalized: true }), _HUESO: A(vista(w, 34962), 5126, lista.length, 'SCALAR') }, indices: A(vista(ib, 34963), 5123, ids.length, 'SCALAR'), material: MAT[capa], mode: 4 });
    });
    mallas.push({ name: n, primitives: prims }); nodos.push({ name: n, mesh: mallas.length - 1, extras: { ...datos, ...(huesos ? { huesos } : {}) } });
  }
  const conImagen = png && fs.existsSync(png), extra = {};
  if (conImagen) { const bv = vista(fs.readFileSync(png)); Object.assign(extra, { images: [{ bufferView: bv, mimeType: 'image/png', name: 'atlas' }], samplers: [{ magFilter: 9728, minFilter: 9728, wrapS: 33071, wrapT: 33071 }], textures: [{ source: 0, sampler: 0 }] }); }
  const mat = (name, mas) => ({ name, pbrMetallicRoughness: { metallicFactor: 0, roughnessFactor: 1, ...(conImagen ? { baseColorTexture: { index: 0 } } : {}) }, extensions: { KHR_materials_unlit: {} }, ...mas });
  const json = { asset: { version: '2.0', generator: 'POW tools/mundo3d/kit.mjs' }, extensionsUsed: ['KHR_materials_unlit'], scene: 0, scenes: [{ name: 'kit', nodes: nodos.map((_, i) => i) }], nodes: nodos, meshes: mallas, accessors: acc, bufferViews: vistas, buffers: [{ byteLength: largo }], materials: [mat('solido', {}), mat('recorte', { alphaMode: 'MASK', alphaCutoff: 0.4, doubleSided: true }), mat('luz', { alphaMode: 'BLEND', doubleSided: true })], ...extra };
  let j = Buffer.from(JSON.stringify(json), 'utf8'); j = Buffer.concat([j, Buffer.alloc((4 - (j.length % 4)) % 4, 32)]);
  const bin = Buffer.concat(trozos), cab = Buffer.alloc(12), cj = Buffer.alloc(8), cb = Buffer.alloc(8);
  cab.write('glTF', 0, 'latin1'); cab.writeUInt32LE(2, 4); cab.writeUInt32LE(12 + 8 + j.length + 8 + bin.length, 8); cj.writeUInt32LE(j.length, 0); cj.write('JSON', 4, 'latin1'); cb.writeUInt32LE(bin.length, 0); cb.write('BIN\0', 4, 'latin1');
  fs.mkdirSync(path.dirname(ruta), { recursive: true }); fs.writeFileSync(ruta, Buffer.concat([cab, cj, j, cb, bin]));
}

// ── Vista previa: se dibuja leyendo el kit ya escrito, así comprueba el archivo y no la memoria ──
const PINTURAS = [[0.74, 0.16, 0.13], [0.94, 0.94, 0.92], [0.16, 0.34, 0.62], [0.95, 0.75, 0.2], [0.2, 0.45, 0.3], [0.62, 0.64, 0.68], [0.13, 0.5, 0.52], [0.45, 0.12, 0.18]];
/** Letras de 3x5 para rotular las hojas: cada número son sus 15 pixeles, de arriba abajo. */
const LETRAS = Object.fromEntries([...'abcdefghijklmnopqrstuvwxyz0123456789_'].map((c, i) => [c, [11245, 27566, 14627, 27502, 31143, 31140, 14699, 23533, 29847, 4714, 23469, 18727, 24557, 27501, 11114, 27556, 11123, 27565, 14478, 29842, 23403, 23402, 23549, 23213, 23186, 29351, 31599, 11415, 29671, 29391, 23497, 31183, 31215, 29330, 31727, 31695, 7][i]]));
function rotular(im, W, x, y, texto, k = 2) {
  [...texto].forEach((c, n) => { for (let q = 0; q < 15; q++) if ((LETRAS[c] >> (14 - q)) & 1) for (let a = 0; a < k; a++) for (let b = 0; b < k; b++) { const o = ((y + Math.floor(q / 3) * k + a) * W + x + (n * 4 + (q % 3)) * k + b) * 4; im[o] = im[o + 1] = im[o + 2] = 20; } });
}
/** Pega vistas en una hoja: vistas = [{ objetos, cam, nombre }]. */
function hoja(archivo, vistas, cols, cw, ch, atlas) {
  const W = cols * cw, im = new Uint8Array(W * Math.ceil(vistas.length / cols) * ch * 4).fill(255);
  vistas.forEach((v, n) => {
    const r = dibujar({ ...v, objetos: v.objetos.filter((o) => o.capa !== CAPA.LUZ), w: cw, h: ch, atlas }), x = (n % cols) * cw, y = Math.floor(n / cols) * ch;
    if (v.objetos.some((o) => o.capa === CAPA.LUZ)) { // La luz se suma, como en el juego.
      const c = dibujar({ ...v, w: cw, h: ch, atlas }).d;
      for (let i = 0; i < c.length; i += 4) if (c[i] !== r.d[i] || c[i + 1] !== r.d[i + 1] || c[i + 2] !== r.d[i + 2]) for (let k = 0; k < 3; k++) r.d[i + k] = Math.min(255, r.d[i + k] + c[i + k]);
    }
    for (let j = 0; j < ch; j++) im.set(r.d.subarray(j * cw * 4, (j + 1) * cw * 4), ((y + j) * W + x) * 4);
    if (v.nombre) rotular(im, W, x + 8, y + 8, v.nombre);
  });
  escribirPng(path.join(SALIDA, archivo), W, im.length / 4 / W, im); console.log('  ' + archivo);
}
function previa() {
  const atlas = leerPng(ATLAS_PNG), kit = leerP3d(RUTA), Q = Object.fromEntries(kit.json.modelos.map((q) => [q.n, q])), de = (tipo) => kit.json.modelos.filter((q) => q.tipo === tipo).map((q) => q.n);
  const plano = (celda, metros) => { const m = new Malla(0.01); m.losetas([-20, 0, 20], [20, 0, 20], [-20, 0, -20], { celda, metros, capa: CAPA.SUELO, sombra: 1 }); return objetosDe(m); };
  /** Modelo puesto en el mundo: rumbo de brújula como en el juego (180 = tal cual, frente al sur). */
  const poner = (n, x = 0, z = 0, rumbo = 180, { k = 1, y = 0, pintura, luz = false } = {}) => {
    const r = rumbo * Math.PI / 180, c = -Math.cos(r) * k, s = Math.sin(r) * k, pinta = pintura && Q[n].pintable;
    return objetosDeP3d(kit, Q[n], { m: ([a, b, e]) => [x + a * c + e * s, y + b * k, z - a * s + e * c], tinte: (w) => (pinta && w === 1 ? pintura : [1, 1, 1]) }).filter((o) => luz || o.capa !== CAPA.LUZ);
  };
  /** Encuadre justo: la distancia sale de lo que mide la caja del modelo vista desde ahí. */
  const ver = (n, yaw, pit, piso, pintura, aspecto = 1) => {
    const obs = poner(n, 0, 0, 180, { pintura, luz: n === 'aro_objetivo' }), lo = [1e9, 1e9, 1e9], hi = [-1e9, -1e9, -1e9];
    for (const o of obs) for (const i of o.idx) for (let k = 0; k < 3; k++) { lo[k] = Math.min(lo[k], o.v[i * 10 + k]); hi[k] = Math.max(hi[k], o.v[i * 10 + k]); }
    const a = yaw * Math.PI / 180, p = pit * Math.PI / 180, S = Math.sin(a), C = Math.cos(a), s = Math.sin(p), c = Math.cos(p), D = [S * c, s, C * c], medio = lo.map((x, i) => (x + hi[i]) / 2), semi = (E) => E.reduce((t, x, i) => t + Math.abs(x) * (hi[i] - lo[i]) / 2, 0);
    const d = Math.max(semi([-S * s, c, -C * s]), semi([C, 0, -S]) / aspecto, 0.2) / Math.tan(13 * Math.PI / 180) * 1.1 + semi(D);
    return { nombre: n, objetos: [...piso, ...obs], cam: { ojo: medio.map((x, i) => x + D[i] * d), a: medio, fov: 26 } };
  };
  const calle = plano('asfalto', 4), acera = plano('banqueta', 4), autos = de('vehiculo'), cosas = de('objeto');
  for (let i = 0; i < autos.length; i += 5) hoja(`kit_vehiculos_${i / 5 + 1}.png`, autos.slice(i, i + 5).flatMap((n, j) => [[32, 16], [212, 18], [90, 5], [90, 80]].map(([y, p]) => ver(n, y, p, calle, PINTURAS[(i + j) % 8], 480 / 330))), 4, 480, 330, atlas);
  for (let i = 0; i < cosas.length; i += 22) hoja(`kit_objetos_${i / 22 + 1}.png`, cosas.slice(i, i + 22).flatMap((n) => [28, 205].map((y) => ver(n, y, 16, acera))), 8, 320, 320, atlas);
  hoja('kit_recogibles.png', de('recogible').map((n) => ver(n, 28, 16, acera)), 6, 320, 320, atlas);
  hoja('kit_calle.png', callePrueba(poner), 2, 960, 540, atlas);
}
/** Calle de barrio con fachadas del atlas para juzgar todo junto y a escala. */
function callePrueba(poner) {
  const m = new Malla(0.01), L = 48, B = [255, 255, 255], obs = [], P = (n, x, z, r, o = {}) => obs.push(...poner(n, x, z, r, { y: 0.12, ...o })), C = (n, x, z, r, p) => obs.push(...poner(n, x, z, r, { y: 0.02, pintura: PINTURAS[p] }));
  const bajos = ['abarrotes', 'taqueria', 'casa_ventana', 'tortilleria', 'zaguan', 'farmacia', 'cortina_grafiti', 'papeleria', 'panaderia', 'vulcanizadora', 'estetica', 'fonda', 'mural_maguey'], altos = ['piso_mamey', 'piso_azul', 'piso_tabique', 'piso_menta', 'piso_amarillo', 'piso_rosa', 'piso_blanco', 'piso_block'];
  for (let x = -L; x < L; x += 4) {
    for (const z of [-4, 0]) m.quad([x, 0, z + 4], [x + 4, 0, z + 4], [x + 4, 0, z], [x, 0, z], { capa: CAPA.SUELO, celda: 'asfalto', color: B, sombra: 1 });
    m.quad([x + 0.6, 0.02, 0.07], [x + 2.6, 0.02, 0.07], [x + 2.6, 0.02, -0.07], [x + 0.6, 0.02, -0.07], { capa: CAPA.MARCAS, celda: 'raya_amarilla', color: B, sombra: 1 });
    for (const s of [-1, 1]) {
      const a = s > 0 ? 4 : -6.6, i = (x + 200) / 4 + (s > 0 ? 3 : 0), z = s * 6.6, muro = (y0, y1, celda) => m.quad([x + (s > 0 ? 4 : 0), y0, z], [x + (s > 0 ? 0 : 4), y0, z], [x + (s > 0 ? 0 : 4), y1, z], [x + (s > 0 ? 4 : 0), y1, z], { celda, color: B, sombra: s > 0 ? 0.74 : 0.95 });
      m.quad([x, 0.12, a + 2.6], [x + 4, 0.12, a + 2.6], [x + 4, 0.12, a], [x, 0.12, a], { capa: CAPA.SUELO, celda: 'banqueta', color: B, sombra: 1, uv: [0, 0, 1, 0.65] });
      m.quad([x + (s > 0 ? 4 : 0), 0, s * 4], [x + (s > 0 ? 0 : 4), 0, s * 4], [x + (s > 0 ? 0 : 4), 0.12, s * 4], [x + (s > 0 ? 4 : 0), 0.12, s * 4], { capa: CAPA.SUELO, celda: 'guarnicion', color: B, uv: [0, 0, 1, 0.2] });
      muro(0.12, 3.32, bajos[i % 13]); for (let k = 0; k < [2, 1, 3, 2, 1, 2][i % 6]; k++) muro(3.32 + k * 2.8, 6.12 + k * 2.8, altos[(i * 3 + 1) % 8]);
    }
  }
  obs.push(...objetosDe(m));
  for (const [x, s] of [[-21, 1], [0, 1], [21, 1], [-10.5, -1], [10.5, -1], [31.5, -1]]) P('poste_luz', x, s * 4.45, s > 0 ? 0 : 180);
  for (const [n, x, z, r, k = 1] of [['puesto_tacos', 4.2, 5, 180], ['puesto_elotes', 9, 5, 180], ['puesto_tamales', 13.5, 5, 180], ['arbol_jacaranda', 16.8, 4.9, 40, 0.85], ['bote_basura', 1.8, 4.6, 180], ['telefono', -3, 4.6, 180], ['arbol_fresno', -7, 4.9, 70, 0.9], ['tambo', 19.4, 4.5, 180], ['puesto_tianguis', 25, 5.2, 180], ['semaforo', 29.5, 4.5, 270], ['senal_alto', -14, 4.5, 270],
    ['senal_no_estacionar', -4, -4.5, 270], ['bulto_basura', -1.5, -4.6, 0], ['poste_cables', 1, -4.45, 180], ['puesto_periodicos', 5.5, -5.1, 0], ['arbol_colorin', 9.8, -4.8, 10, 0.9], ['parabus', 15, -5.2, 0], ['carrito_helados', 21, -5.2, 0], ['jardinera', 25.5, -5, 0], ['poste_cables', 28, -4.45, 180]]) P(n, x, z, r, { k });
  for (const x of [11, 18]) P('papel_picado_calle', x, 0, 90, { k: 1.3, y: 0 }); P('coladera', 2, 1.2, 0, { y: 0.01 }); P('cono', 6.6, 3.2, 0, { y: 0 }); for (const z of [-2.6, 0.4]) P('tope', 22, z, 90, { y: 0.02 });
  C('tsuru', 6, 2.1, 90, 1); C('taxi', 13.5, 2.1, 90, 0); C('pesero', 31, 2.1, 90, 0); C('vocho', 9, -2.1, 270, 4); C('combi', 19, -2.1, 270, 2); C('camioneta', 30, -2.1, 270, 6); C('pickup', -12, -2.1, 270, 0);
  return [[[-6, 2.6, 0.6], [12, 1.6, 1.2]], [[2.2, 1.7, 6.2], [14, 1.3, 4.4]], [[-2, 2.4, 1.5], [9.5, 1.5, -5.4]], [[30, 2.4, 0.4], [12, 1.5, -1.5]]].map(([ojo, a]) => ({ objetos: obs, cam: { ojo, a, fov: 52 }, niebla: [60, 260] }));
}

if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  const modelos = armar(), tmp = RUTA + '.tmp', fuera = [];
  for (const [n, { malla, datos }] of Object.entries(modelos)) { const t = malla.triangulos, tope = datos.tipo === 'vehiculo' ? (n.endsWith('_fino') ? 4200 : 860) : datos.tipo === 'recogible' ? 60 : 160; if (t > tope) fuera.push(`${n} (${t} > ${tope})`); }
  escribirKit(tmp, modelos); leerP3d(tmp); compactar(tmp); fs.renameSync(tmp, RUTA);
  const glb = path.join(SALIDA, 'kit.glb'); escribirGlb(glb + '.tmp', modelos, ATLAS_PNG); fs.renameSync(glb + '.tmp', glb);
  const s = Object.values(modelos).reduce((a, m) => [a[0] + m.malla.triangulos, a[1] + m.malla.nv], [0, 0]);
  console.log(`kit.p3d ${(fs.statSync(RUTA).size / 1024).toFixed(1)} KB, kit.glb ${(fs.statSync(glb).size / 1024).toFixed(0)} KB, ${Object.keys(modelos).length} modelos, ${s[0]} triángulos, ${s[1]} vértices`);
  if (fuera.length) console.log('PASADOS DE PRESUPUESTO:', fuera.join(', '));
  if (process.argv.includes('--previa')) previa();
}
