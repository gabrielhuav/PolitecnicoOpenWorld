// Convierte un extracto de OpenStreetMap (Overpass, `out body geom`) en el paquete compacto de calles y edificios que
// lee PaqueteCalles.kt. Así la zona del campus arranca sin internet y con nombres de calles.
// Uso: node empaquetar_calles.mjs <overpass.json> <salida.json> <nombre> <lat0> <lon0> <sur,oeste,norte,este> [rutas.json]
// rutas.json (opcional) = red de andadores del campus de Salones UAM / Salones IPN: por ahí caminan los alumnos.
// Datos © colaboradores de OpenStreetMap, licencia ODbL.
import fs from 'node:fs';

const [, , entrada, salida, nombre, lat0s, lon0s, cajaS, rutas] = process.argv;
const lat0 = +lat0s, lon0 = +lon0s, caja = cajaS.split(',').map(Number);
const KLAT = 111320, KLON = 111320 * Math.cos(lat0 * Math.PI / 180);
const dm = (lat, lon) => [Math.round((lon - lon0) * KLON * 10), Math.round(-(lat - lat0) * KLAT * 10)];

const AUTOS = /^(motorway|trunk|primary|secondary|tertiary|residential|unclassified|service|living_street)(_link)?$/;
const PEATONES = /^(footway|pedestrian|path|residential|living_street|service|steps|cycleway)$/;

const nombres = [''], clases = [];
const idx = (l, v) => { let i = l.indexOf(v); if (i < 0) { i = l.length; l.push(v); } return i; };
const delta = (pts) => { const s = []; let px = 0, pz = 0; for (const [x, z] of pts) { s.push(x - px, z - pz); px = x; pz = z; } return s; };
const limpia = (g) => {
  const s = [];
  for (const p of g) { const q = dm(p.lat, p.lon); const u = s[s.length - 1]; if (!u || Math.abs(u[0] - q[0]) + Math.abs(u[1] - q[1]) > 2) s.push(q); }
  return s;
};
const area2 = (p) => p.reduce((s, a, i) => { const b = p[(i + 1) % p.length]; return s + a[0] * b[1] - b[0] * a[1]; }, 0);

const e = JSON.parse(fs.readFileSync(entrada, 'utf8')).elements;
const calles = [], huellas = [];
for (const w of e) {
  if (w.type !== 'way' || !w.geometry) continue;
  const t = w.tags || {}, h = t.highway;
  if (h) {
    if (t.area === 'yes' || t.tunnel === 'yes') continue;
    const autos = AUTOS.test(h) && t.access !== 'no' ? 1 : 0, gente = PEATONES.test(h) ? 1 : 0;
    if (!autos && !gente) continue;
    const p = limpia(w.geometry);
    if (p.length < 2) continue;
    calles.push([w.id, idx(clases, h.replace(/_link$/, '')), idx(nombres, t.name || ''), autos | (gente << 1), ...delta(p)]);
    continue;
  }
  let p = limpia(w.geometry);
  if (p.length > 3 && Math.abs(p[0][0] - p[p.length - 1][0]) + Math.abs(p[0][1] - p[p.length - 1][1]) <= 2) p = p.slice(0, -1);
  if (p.length < 3 || Math.abs(area2(p)) / 2 < 1200) continue; // menos de 12 m² no aporta
  let clase = -1, alto = 0;
  if (t.building) {
    const niveles = parseFloat(t['building:levels']) || { industrial: 2, apartments: 5, office: 4, school: 3, residential: 3, transportation: 2, public: 3 }[t.building] || 0;
    alto = parseFloat(t.height) || (niveles ? niveles * 3.1 : 3.1 * (1 + (w.id % 3)));
    clase = t.building === 'roof' || t.building === 'grandstand' ? 2 : (/^(school|university|college|kindergarten)$/.test(t.building) || /^(school|university|college)$/.test(t.amenity || '')) ? 1 : 0;
    if (clase === 2) alto = Math.max(4, parseFloat(t.height) || 4.5);
  } else if (t.leisure === 'pitch') clase = 3;
  else if (t.amenity === 'parking') clase = 4;
  else if (t.leisure || t.natural) clase = t.natural === 'water' ? 6 : 5;
  if (clase < 0) continue;
  huellas.push([w.id, clase, Math.round(alto * 10), idx(nombres, t.name || ''), ...delta(p)]);
}
if (rutas) {
  const r = JSON.parse(fs.readFileSync(rutas, 'utf8')), nodo = new Map(r.nodos.map((n) => [n.id, n]));
  let k = 0;
  for (const a of r.aristas) {
    const p = nodo.get(a.de), q = nodo.get(a.a); k++;
    if (a.tipo === 'escalera' || p.nivel || q.nivel) continue;
    const u = dm(p.lat, p.lon), v = dm(q.lat, q.lon);
    if (Math.hypot(u[0] - v[0], u[1] - v[1]) > 5) calles.push([8e9 + k, idx(clases, 'campus'), 0, 2, ...delta([u, v])]);
  }
}
const o = { v: 1, fuente: '© OpenStreetMap contributors (ODbL)', nombre, lat0, lon0, caja, clases, nombres, calles, huellas };
fs.writeFileSync(salida, JSON.stringify(o));
console.log(`${calles.length} calles, ${huellas.length} huellas, ${nombres.length - 1} nombres, ${(fs.statSync(salida).size / 1024).toFixed(0)} KB`);
