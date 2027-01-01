// Banco de pruebas: recorre en la PC el mismo mundo que dibuja POW (campus horneado + ciudad exportada por CiudadRealTest).
// Parámetros: ?x= &z= &rumbo=(grados, 0 norte) &pitch= &vista=tercera|primera|chinatown &hora= &coche=modelo &lineas= &limpio
import { Ligero, paquete, imagen, ambiente, alturaEn } from './ligero.js';

const A = '../../../app/src/main/assets/WORLD3D/', SALIDA = '../salida/';
const q = new URLSearchParams(location.search), num = (k, d) => (q.has(k) ? parseFloat(q.get(k)) : d), rad = Math.PI / 180;
const $ = (id) => document.getElementById(id);
if (q.has('limpio')) document.body.classList.add('limpio');

const m = new Ligero($('c'), { lineas: num('lineas', 400), lejos: num('lejos', 320) });
const v = `?t=${Date.now()}`, opcional = (p) => p.catch((e) => { console.warn(String(e)); return null; });
/** ?campus=escom revisa la ESCOM; sin nada, la UAM Azcapotzalco. */
const ID = q.get('campus') || 'uam_azc';
const [atlas, cielo, tper, campus, kit, gente, ciudad, calles, fachadas, objetos, barrio] = await Promise.all([
  imagen(A + 'atlas.webp' + v), imagen(A + 'cielo.webp' + v), imagen(A + 'personajes.webp' + v),
  paquete(A + ID + '.p3d' + v), paquete(A + 'kit.p3d' + v), paquete(A + 'personajes.p3d' + v),
  opcional(paquete(SALIDA + (ID === 'uam_azc' ? 'ciudad' : 'ciudad_' + ID) + '.p3d' + v)), fetch(A + 'calles_' + ID + '.json' + v).then((r) => r.json()),
  imagen(A + 'fachadas.webp' + v), imagen(A + 'objetos.webp' + v), imagen(A + 'barrio.webp' + v),
]);
m.atlas = m.textura(atlas); m.fachadas = m.textura(fachadas); m.objetos = m.textura(objetos); m.barrio = m.textura(barrio); m.texCielo = m.textura(cielo, true);
m.agregar(campus); if (ciudad) m.agregar(ciudad);
m.registrar(kit, m.atlas); m.registrar(gente, m.textura(tper));

// ── Gente y coches de muestra sobre las calles reales ────────────────────────
const TIPOS = ['estudiante', 'alumno_rojo', 'alumna_verde', 'trenzas', 'lentes', 'bata', 'profesora', 'darketa', 'atleta', 'profesor', 'senora', 'abuelo', 'obrero', 'taquero', 'luchador', 'vendedor'];
const COCHES = ['tsuru', 'vocho', 'taxi', 'pickup', 'vagoneta', 'combi', 'microbus'].filter((n) => m.modelos.has(n));
const COLORES = [0xC83232, 0x3264C8, 0xF0F0F0, 0x323232, 0xC8A032, 0x329650, 0xA0A0A0];
const actores = [];
let azar = 7; const r01 = () => (azar = (azar * 16807) % 2147483647) / 2147483647;
for (const c of calles.calles) {
  const p = []; let x = 0, z = 0;
  for (let i = 4; i < c.length; i += 2) { x += c[i]; z += c[i + 1]; p.push([x / 10, z / 10]); }
  const autos = c[3] & 1, clase = calles.clases[c[1]];
  for (let i = 1; i < p.length; i++) {
    const [ax, az] = p[i - 1], [bx, bz] = p[i], l = Math.hypot(bx - ax, bz - az), tx = (bx - ax) / l, tz = (bz - az) / l;
    if (l < 6 || Math.hypot(ax, az) > 520) continue;
    if (autos && r01() < Math.min(0.8, l / 90)) {
      const f = r01(), lado = r01() < 0.5 ? 1 : -1;
      actores.push({ modelo: COCHES[Math.floor(r01() * COCHES.length)], coche: true, x: ax + tx * l * f - tz * 1.7 * lado, z: az + tz * l * f + tx * 1.7 * lado, y: 0, rumbo: Math.atan2(tx * lado, -tz * lado), tinte: COLORES[Math.floor(r01() * COLORES.length)] });
    }
    const n = clase === 'campus' ? l / 16 : l / 60;
    for (let k = 0; k < Math.floor(n + r01()); k++) {
      const f = r01(), lado = r01() < 0.5 ? 1 : -1, d = (autos ? 5.2 : 0.7) * lado, px = ax + tx * l * f - tz * d, pz = az + tz * l * f + tx * d;
      const y = alturaEn(campus, px, pz);
      actores.push({ modelo: TIPOS[Math.floor(r01() * (clase === 'campus' ? 10 : TIPOS.length))], x: px, z: pz, y: y ?? 0.12, rumbo: Math.atan2(tx * lado, -tz * lado), fase: r01() * 6, vel: 1.1 });
    }
  }
}

/** Las mismas posturas que `Animacion3d.kt` (las que usan los vecinos), para revisar que cada quien quede en su lugar. */
function posar(pose, fase, t) {
  const r = Array.from({ length: 10 }, () => [0, 0, 0]), S = Math.sin; let dy = 0;
  if (pose === 'SENTADO') { r[6][0] = r[8][0] = -1.45; r[7][0] = r[9][0] = 1.25; r[6][2] = 0.12; r[8][2] = -0.12; r[2][0] = r[4][0] = -1; r[3][0] = r[5][0] = -0.45; }
  else if (pose === 'ATENDER') { const k = t + fase; r[2] = [-0.55 + S(k * 2.1) * 0.12, 0, -0.12]; r[3][0] = -1.15; r[4] = [-0.6, 0, 0.14]; r[5][0] = -1.05 + S(k * 4.6) * 0.32; r[1][0] = 0.24; r[0][1] = S(k * 0.8) * 0.09; }
  else if (pose === 'BAILAR') { const k = t * 5.4 + fase, q = S(k), a = Math.max(0, q), b = Math.max(0, -q); r[0] = [0, S(k / 2) * 0.32, q * 0.08]; dy = Math.abs(q) * 0.03; r[6][0] = -a * 0.55; r[7][0] = a * 0.95; r[8][0] = -b * 0.55; r[9][0] = b * 0.95; r[2] = [-0.85 + q * 0.3, 0, 0.28]; r[4] = [-0.85 - q * 0.3, 0, -0.28]; r[3][0] = r[5][0] = -1.2; }
  else if (pose === 'TELEFONO') { r[4] = [-0.75, 0, -0.25]; r[5] = [-2.05, 0.3, 0]; r[2] = [0.04, 0, 0.05]; r[1][2] = -0.12; }
  else if (pose === 'CAMINAR' || pose === 'CORRER') { const c = pose === 'CORRER', s = S(fase), k = S(fase + 1.5708), pi = c ? 0.95 : 0.55, ro = c ? 1.45 : 0.75, br = c ? 1 : 0.45, co = c ? 1.35 : 0.25; r[6][0] = -s * pi; r[8][0] = s * pi; r[7][0] = Math.max(0, k) * ro; r[9][0] = Math.max(0, -k) * ro; r[2][0] = s * br; r[4][0] = -s * br; r[3][0] = r[5][0] = -co; }
  else { r[2] = [0.04, 0, 0.05]; r[4] = [0.04, 0, -0.05]; r[3][0] = r[5][0] = -0.16; }
  const g = m.modelos.get('estudiante').m.huesos, M = [];
  const por = (A, B) => { const o = []; for (let f = 0; f < 3; f++) for (let c = 0; c < 4; c++) o.push(A[f * 4] * B[c] + A[f * 4 + 1] * B[4 + c] + A[f * 4 + 2] * B[8 + c] + (c === 3 ? A[f * 4 + 3] : 0)); return o; };
  for (let i = 0; i < 10; i++) {
    const [x, y, z] = r[i], [px, py, pz] = g[i].p, cx = Math.cos(x), sx = S(x), cy = Math.cos(y), sy = S(y), cz = Math.cos(z), sz = S(z), d = i ? 0 : dy;
    const R = [cz * cy, cz * sy * sx - sz * cx, cz * sy * cx + sz * sx, 0, sz * cy, sz * sy * sx + cz * cx, sz * sy * cx - cz * sx, 0, -sy, cy * sx, cy * cx, 0];
    R[3] = px - (R[0] * px + R[1] * py + R[2] * pz); R[7] = py + d - (R[4] * px + R[5] * py + R[6] * pz); R[11] = pz - (R[8] * px + R[9] * py + R[10] * pz);
    M[i] = g[i].padre >= 0 ? por(M[g[i].padre], R) : R;
  }
  // `h` llega con el modelo ya puesto en el mundo: se le aplica primero la postura.
  return (h, o, i) => { const q = por(Array.from(h.slice(o, o + 12)), M[i]); for (let k = 0; k < 12; k++) h[o + k] = q[k]; };
}
for (const v of ciudad?.cabecera.vecinos || []) {
  const a = { modelo: v.m, x: v.x, y: v.y, z: v.z, rumbo: v.r, fase: (v.x * 1.7 + v.z * 2.3) % 6.28, pose: v.p, vecino: v };
  if (v.v > 0) { a.x += Math.sin(v.r) * v.v; a.z -= Math.cos(v.r) * v.v; a.rumbo += v.s > 0 ? Math.PI / 2 : -Math.PI / 2; }
  actores.push(a);
}

/** Piernas y brazos que se balancean: bastante para juzgar tamaños y siluetas. */
function andar(fase, mueve) {
  return (h, o, i) => {
    if (!mueve || i < 2) return;
    const g = m.modelos.get('estudiante').m.huesos, base = i & ~1, pv = (g[base] || g[i]).p, izq = i % 4 >= 2;
    const a = Math.sin(fase + (izq ? 0 : Math.PI)) * (i >= 6 ? 0.55 : -0.45), c = Math.cos(a), s = Math.sin(a);
    // Giro alrededor de x en el espacio del modelo, antes de llevarlo al mundo.
    for (let f = 0; f < 3; f++) {
      const k = o + f * 4, b = h[k + 1], d = h[k + 2];
      h[k + 1] = b * c + d * s; h[k + 2] = -b * s + d * c; h[k + 3] += b * pv[1] + d * pv[2] - (h[k + 1] * pv[1] + h[k + 2] * pv[2]);
    }
  };
}

// ── Jugador y cámaras (mismos números que Camara3d.kt) ───────────────────────
const ap = campus.cabecera.aparicion || { x: 0, z: 0, yaw: 0 };
const yo = { x: num('x', ap.x), z: num('z', ap.z), y: 0.12, rumbo: num('rumbo', 180 - (ap.yaw || 0)) * rad, vel: 0, fase: 0, coche: q.get('coche') };
yo.y = alturaEn(campus, yo.x, yo.z) ?? 0.12;
const e = window.visor = { yo, m, campus, vista: q.get('vista') || 'tercera', hora: num('hora', 17.4), yaw: yo.rumbo, libre: num('pitch', 0) * rad, actores, listo: false, quieto: q.has('quieto') };
const teclas = new Set();
addEventListener('keydown', (k) => { teclas.add(k.key.toLowerCase()); if (k.key === 'v') siguiente(); if (k.key === 'c') coche(); });
addEventListener('keyup', (k) => teclas.delete(k.key.toLowerCase()));
let dedo = null;
$('c').addEventListener('pointerdown', (p) => { dedo = [p.clientX, p.clientY]; $('c').setPointerCapture(p.pointerId); });
$('c').addEventListener('pointermove', (p) => { if (!dedo) return; e.yaw += (p.clientX - dedo[0]) * 0.005; e.libre = Math.min(1.2, Math.max(-1.2, e.libre - (p.clientY - dedo[1]) * 0.004)); dedo = [p.clientX, p.clientY]; });
$('c').addEventListener('pointerup', () => { dedo = null; });
const siguiente = () => { const l = ['tercera', 'primera', 'chinatown']; e.vista = l[(l.indexOf(e.vista) + 1) % 3]; e.libre = 0; };
const coche = () => { yo.coche = yo.coche ? null : COCHES[0]; yo.vel = 0; };
$('vista').onclick = siguiente; $('coche').onclick = coche;
$('hora').value = e.hora; $('hora').oninput = () => { e.hora = +$('hora').value; };

function camara() {
  const sy = Math.sin(e.yaw), cy = Math.cos(e.yaw), c = yo.coche && m.modelos.get(yo.coche)?.m;
  const alto = c ? c.alto || 1.45 : 1.75, rapidez = Math.min(1, Math.abs(yo.vel) / 26);
  if (e.vista === 'primera') {
    const a = c?.asiento?.length >= 3 ? [-c.asiento[0], c.asiento[1], c.asiento[2]] : [-0.35, alto * 0.8, 0.15], s = Math.sin(yo.rumbo), k = Math.cos(yo.rumbo);
    return c ? { x: yo.x + s * a[2] + k * a[0], z: yo.z - k * a[2] + s * a[0], y: yo.y + a[1], yaw: e.yaw, pitch: e.libre, fov: 1.12 } : { x: yo.x, z: yo.z, y: yo.y + 1.62, yaw: e.yaw, pitch: e.libre, fov: 1.05 };
  }
  const china = e.vista === 'chinatown', pitch = (china ? -0.96 : c ? -0.17 : -0.13) + e.libre;
  const d = china ? (c ? 25 + rapidez * 9 : 19) : c ? 6.4 + alto * 0.8 + rapidez * 1.8 : 3.7 + Math.min(1, yo.vel / 7) * 0.7, sp = Math.sin(pitch), cp = Math.cos(pitch);
  const h = china || c ? 0 : 0.32, px = yo.x + cy * h, pz = yo.z + sy * h, py = yo.y + (china ? 0.8 : c ? Math.max(1.35, alto * 0.85) : 1.52);
  return { x: px - sy * cp * d, z: pz + cy * cp * d, y: china ? py - sp * d : Math.max(yo.y + 0.28, py - sp * d), yaw: e.yaw, pitch, fov: china ? 0.72 : c ? 0.9 + rapidez * 0.16 : 0.9 };
}

function mover(dt) {
  const f = (teclas.has('w') ? 1 : 0) - (teclas.has('s') ? 1 : 0), l = (teclas.has('d') ? 1 : 0) - (teclas.has('a') ? 1 : 0);
  if (yo.coche) {
    yo.vel += f * 9 * dt; yo.vel -= yo.vel * (f ? 0.15 : 0.9) * dt; yo.vel = Math.min(28, Math.max(-6, yo.vel));
    const g = l * dt * 1.6 * Math.min(1, Math.abs(yo.vel) / 6) * Math.sign(yo.vel); yo.rumbo += g; e.yaw += g;
    yo.x += Math.sin(yo.rumbo) * yo.vel * dt; yo.z -= Math.cos(yo.rumbo) * yo.vel * dt;
  } else if (f || l) {
    yo.vel = teclas.has('shift') ? 6.6 : 2.7; yo.rumbo = e.yaw + Math.atan2(l, f);
    yo.x += Math.sin(yo.rumbo) * yo.vel * dt; yo.z -= Math.cos(yo.rumbo) * yo.vel * dt; yo.fase += yo.vel * dt * 2.3;
  } else yo.vel = 0;
  yo.y = alturaEn(campus, yo.x, yo.z) ?? (yo.coche ? 0.02 : 0.12);
}

let antes = performance.now(), cuadros = 0, desde = antes, reloj = 3;
function escena(dt) {
  reloj += dt;
  for (const a of actores) {
    if (a.coche || Math.abs(a.x - yo.x) > 120 || Math.abs(a.z - yo.z) > 120) continue;
    if (a.vecino) { a.huesos = posar(a.pose, a.fase, reloj); continue; }
    if (!e.quieto) a.fase += dt * 4;
    a.huesos = andar(a.fase, true);
  }
  const cam = camara(), mio = yo.coche ? { modelo: yo.coche, coche: true, x: yo.x, y: yo.y, z: yo.z, rumbo: yo.rumbo, tinte: 0xC83232 } : { modelo: q.get('skin') || 'escomboy', x: yo.x, y: yo.y, z: yo.z, rumbo: yo.rumbo, huesos: andar(yo.fase, yo.vel > 0) };
  const cerca = actores.filter((a) => Math.abs(a.x - cam.x) < 230 && Math.abs(a.z - cam.z) < 230);
  m.dibujar(cam, ambiente(e.hora), dt, { actores: e.vista === 'primera' ? cerca : [...cerca, mio], corte: e.vista === 'chinatown' ? yo : null, seguido: yo, deGolpe: !dt });
}

function cuadro(t) {
  const dt = Math.min(0.1, (t - antes) / 1000); antes = t;
  if (!e.quieto) mover(dt);
  escena(dt); cuadros++;
  if (t - desde > 500) {
    $('datos').textContent = `${e.vista}  x ${yo.x.toFixed(1)}  z ${yo.z.toFixed(1)}  rumbo ${(((yo.rumbo / rad) % 360 + 360) % 360).toFixed(0)}°  ${e.hora.toFixed(1)} h\n${Math.round(cuadros * 1000 / (t - desde))} fps · ${Math.round(m.triangulos / 1000)} mil triángulos · ${m.llamadas} dibujos · ${m.w}×${m.h}`;
    cuadros = 0; desde = t;
  }
  e.listo = true; requestAnimationFrame(cuadro);
}
requestAnimationFrame(cuadro);

/** Hoja de contactos: dibuja varias vistas [x, z, rumbo, vista, hora, pitch, coche] en una sola imagen, para revisar rápido. */
e.hoja = (vistas, columnas = 3) => {
  const H = document.getElementById('hoja') || document.body.appendChild(Object.assign(document.createElement('canvas'), { id: 'hoja', style: 'position:fixed;inset:0;width:100%;height:100%;background:#000' }));
  const filas = Math.ceil(vistas.length / columnas), W = innerWidth / columnas, A = innerHeight / filas, g = H.getContext('2d');
  H.width = innerWidth; H.height = innerHeight; H.style.display = 'block'; g.imageSmoothingEnabled = true; g.font = '12px sans-serif';
  vistas.forEach(([x, z, r, vista = 'tercera', hora = 17.4, libre = 0, auto = null], i) => {
    Object.assign(yo, { x, z, rumbo: r * rad, coche: auto, vel: 0 }); Object.assign(e, { yaw: r * rad, vista, hora, libre: libre * rad });
    yo.y = alturaEn(campus, x, z) ?? (auto ? 0.02 : 0.12);
    escena(0);
    const cx = (i % columnas) * W, cy = Math.floor(i / columnas) * A, k = Math.max(W / m.W, A / m.H);
    g.save(); g.beginPath(); g.rect(cx, cy, W, A); g.clip(); g.drawImage($('c'), cx + (W - m.W * k) / 2, cy + (A - m.H * k) / 2, m.W * k, m.H * k); g.restore();
    g.fillStyle = '#000a'; g.fillRect(cx, cy, 230, 16); g.fillStyle = '#fff'; g.fillText(`${i + 1}: ${x},${z} r${r} ${vista} ${hora}h ${Math.round(m.triangulos / 1000)}k`, cx + 4, cy + 12);
  });
};
// ?hoja=[[x,z,rumbo,vista,hora,pitch,coche],…]&columnas=3 la dibuja al abrir: sirve para capturas sin ventana.
if (q.has('hoja')) setTimeout(() => e.hoja(JSON.parse(q.get('hoja')), num('columnas', 3)), 300);
e.cerrar = () => { const h = document.getElementById('hoja'); if (h) h.style.display = 'none'; };
