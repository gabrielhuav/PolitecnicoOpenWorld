// Del plano (cuartos, vanos, ventanas, escaleras) a las mallas con su luz, los mapas y el objeto `interior` del paquete.
import fs from 'node:fs';
import path from 'node:path';
import zlib from 'node:zlib';
import { escribirMundo, compactar } from '../p3d.mjs';
import { Lienzo, TEXTURAS, AQUI } from './lienzo.mjs';
import { luzDe } from './luces.mjs';
import { huellaDe, MUEBLES } from './muebles.mjs';
import { mapear, rejilla, PASO } from './niveles.mjs';

export const PAQUETES = path.join(AQUI, '../../../app/src/main/assets/WORLD3D/interiores');
export const rect = (x0, z0, x1, z1) => [[x0, z0], [x1, z0], [x1, z1], [x0, z1]];
const r3 = (v) => Math.round(v * 1000) / 1000;
/** Contorno ortogonal movido [d] metros hacia afuera, menos en las orillas abiertas. */
export const engordar = (p, d, abiertos = []) => p.map((q, i) => {
  const N = (k) => { if (abiertos.includes(k)) return [0, 0]; const a = p[k], b = p[(k + 1) % p.length], l = Math.hypot(b[0] - a[0], b[1] - a[1]); return [(b[1] - a[1]) / l * d, -(b[0] - a[0]) / l * d]; };
  const a = N((i + p.length - 1) % p.length), b = N(i); return [q[0] + a[0] + b[0], q[1] + a[1] + b[1]];
});

export class Cuarto {
  /** o: { n, tipo, letrero, p, y, techo, muro, piso, cielo, muros: {orilla: material}, abiertos: [orillas], zona ('abierta' comparte luz), sinTecho } */
  constructor(ed, nivel, o) {
    Object.assign(this, { muros: {}, abiertos: [], lamparas: [], ventanas: [], vanos: [], bloques: [], solidos: [], huecos: {}, muebles: [], gente: [], piso: 'piso_salon', cielo: 'techo', muro: 'muro_salon', tipo: 'aula' }, o);
    this.ed = ed; this.nivel = nivel; this.y = o.y ?? ed.niveles[nivel].y; this.techo = o.techo ?? ed.niveles[nivel].techo; this.pintar = []; this.pintarTecho = []; this.ocupado = {};
    const X = this.p.map((q) => q[0]), Z = this.p.map((q) => q[1]); this.x0 = Math.min(...X); this.x1 = Math.max(...X); this.z0 = Math.min(...Z); this.z1 = Math.max(...Z); ed.cuartos.push(this);
  }
  orilla(i) { const a = this.p[i], b = this.p[(i + 1) % this.p.length], l = Math.hypot(b[0] - a[0], b[1] - a[1]), u = [(b[0] - a[0]) / l, (b[1] - a[1]) / l]; return { a, b, l, u, n: [-u[1], u[0]] }; }
  /** Distancia sobre la orilla [i] de un punto del edificio. */
  sobre(i, x, z) { const o = this.orilla(i); return (x - o.a[0]) * o.u[0] + (z - o.a[1]) * o.u[1]; }
  /** ¿Cabe algo entre s0 y s1, de h0 a h1? Lo aparta si sí. */
  aparta(i, s0, s1, h0, h1, fuerza) { const L = this.ocupado[i] ??= []; if (!fuerza && (s0 < 0.05 || s1 > this.orilla(i).l - 0.05 || L.some((q) => s0 < q[1] && s1 > q[0] && h0 < q[3] && h1 > q[2]))) return false; L.push([s0, s1, h0, h1]); return true; }
  /** Dibuja en la pared [i], a [s] metros de su principio y [h] del piso; +z sale del muro. Si [w] no cabe, no lo pone. */
  pared(i, s, h, w, alto, fn) { if (w && !this.aparta(i, s - w / 2, s + w / 2, h - alto / 2, h + alto / 2)) { this.ed.sobran = (this.ed.sobran ?? []).concat(`${this.nivel} ${this.n}, orilla ${i}, s ${s.toFixed(1)}, ${w}×${alto} a ${h}`); return false; } const o = this.orilla(i); this.pintar.push((l) => l.en(o.a[0] + o.u[0] * s, this.y + h, o.a[1] + o.u[1] * s, Math.atan2(o.n[0], -o.n[1]), fn)); return true; }
  /** Cartel, tablero o placa: una lámina con canto. */
  cuelga(i, s, h, w, alto, celda, o = {}) { return this.pared(i, s, h, w, alto, (l) => { const g = o.grueso ?? (o.canto ? 0.03 : 0.015); l.placa(0, 0, g, w, alto, { celda, ...o }); if (g > 0.02) { const c = { celda: 'liso_n', tinte: o.canto ?? '#8a8478' }; l.quad([-w / 2, alto / 2, g], [w / 2, alto / 2, g], [w / 2, alto / 2, 0], [-w / 2, alto / 2, 0], c); l.quad([w / 2, -alto / 2, g], [w / 2, -alto / 2, 0], [w / 2, alto / 2, 0], [w / 2, alto / 2, g], c); l.quad([-w / 2, -alto / 2, 0], [-w / 2, -alto / 2, g], [-w / 2, alto / 2, g], [-w / 2, alto / 2, 0], c); } }); }
  /** Ventana de fachada, remetida: deja el hueco, mete luz y dibuja el vidrio con su repisa. */
  ventana(i, s0, s1, h0, h1, { celda = 'ventana_salon', modulo = 1.6, fondo = 0.14, I = 1, tinte } = {}) {
    const o = this.orilla(i), n = Math.max(1, Math.round((s1 - s0) / modulo)), w = (s1 - s0) / n; (this.huecos[i] ??= []).push([s0, h0, s1, h1]); this.aparta(i, s0, s1, h0, h1, true);
    const m = (s0 + s1) / 2; this.ventanas.push({ x: o.a[0] + o.u[0] * m, y: this.y + (h0 + h1) / 2, z: o.a[1] + o.u[1] * m, n: o.n, w: s1 - s0, h: h1 - h0, I });
    this.pintar.push((l) => l.en(o.a[0] + o.u[0] * m, this.y, o.a[1] + o.u[1] * m, Math.atan2(o.n[0], -o.n[1]), () => {
      const A = s0 - m, B = s1 - m, f = -fondo, c = { celda: 'liso_n', tinte: '#e4dccb', L: 0.72, V: 0.62 };
      for (let k = 0; k < n; k++) { const a = A + k * w; l.quad([a, h0, f], [a + w, h0, f], [a + w, h1, f], [a, h1, f], { celda, tinte, L: 0.62, V: 1, uv: k % 2 ? [1, 0, 0, 1] : [0, 0, 1, 1] }); }
      l.quad([A, h0, 0.03], [B, h0, 0.03], [B, h0, f], [A, h0, f], { ...c, L: 0.8, V: 0.95 }); l.quad([A, h1, f], [B, h1, f], [B, h1, 0], [A, h1, 0], { ...c, L: 0.6, V: 0.35 });
      l.quad([A, h0, 0], [A, h0, f], [A, h1, f], [A, h1, 0], c); l.quad([B, h0, f], [B, h0, 0], [B, h1, 0], [B, h1, f], c); l.quad([A, h0 - 0.06, 0.03], [B, h0 - 0.06, 0.03], [B, h0, 0.03], [A, h0, 0.03], { ...c, L: 0.75, V: 0.4 });
    })); return this;
  }
  lampara(x, z, { largo = 1.24, ancho = 0.34, eje = 'x', I = 1, celda = 'luz_tubos', baja = 0.07, datos = {} } = {}) {
    const y = this.techo - baja; this.lamparas.push({ x, y: y - 0.03, z, largo, eje, I, ...datos });
    this.pintarTecho.push((l) => { const g = Math.min(baja, 0.12), w = (eje === 'x' ? largo : ancho) / 2, d = (eje === 'x' ? ancho : largo) / 2, c = { celda: 'liso_n', tinte: '#e8e6e0', L: 0.95, V: 0.1 }, P = [[x - w, y, z - d], [x + w, y, z - d], [x + w, y, z + d], [x - w, y, z + d]], q = eje === 'x' ? P : [P[1], P[2], P[3], P[0]];
      l.quad(...q, { celda, marca: 2, L: 1.15, V: 0.1 }); for (let k = 0; k < 4; k++) { const a = P[k], b = P[(k + 1) % 4]; l.quad([b[0], y, b[2]], [a[0], y, a[2]], [a[0], y + g, a[2]], [b[0], y + g, b[2]], c); } if (baja > g) { l.quad([x - w, y + g, z + d], [x + w, y + g, z + d], [x + w, y + g, z - d], [x - w, y + g, z - d], c); for (const q of [-w * 0.7, w * 0.7]) l.quad([x + q - 0.012, y + g, z], [x + q + 0.012, y + g, z], [x + q + 0.012, this.techo, z], [x + q - 0.012, this.techo, z], { ...c, tinte: '#77797a', dobleCara: true }); } }); return this;
  }
  ventilador(x, z) { this.pintarTecho.push((l) => { const y = this.techo - 0.42; l.quad([x - 0.65, y, z - 0.65], [x + 0.65, y, z - 0.65], [x + 0.65, y, z + 0.65], [x - 0.65, y, z + 0.65], { celda: 'ventilador', recorte: true, L: 0.78, V: 0.3 }); for (const [a, b] of [[0.03, 0], [0, 0.03]]) l.quad([x - a, y, z - b], [x + a, y, z + b], [x + a, this.techo, z + b], [x - a, this.techo, z - b], { celda: 'liso_n', tinte: '#d8d4c8', L: 0.7, V: 0.2, dobleCara: true }); }); return this; }
  /** Trabe colgada del techo, de muro a muro. */
  trabe(x0, z0, x1, z1, alto = 0.3, mat = 'trabe') { this.pintarTecho.push((l) => { const y = this.techo - alto, W = x1 - x0, D = z1 - z0, q = { mat, orilla: 0, paso: 2.4 };
    l.pano([x0, y, z0], [1, 0, 0], [0, 0, 1], W, D, { ...q, orilla: 0 }); if (W > D) { l.pano([x0, y, z1], [1, 0, 0], [0, 1, 0], W, alto, { ...q, sinOrillaV: true }); l.pano([x1, y, z0], [-1, 0, 0], [0, 1, 0], W, alto, { ...q, sinOrillaV: true }); } else { l.pano([x1, y, z1], [0, 0, -1], [0, 1, 0], D, alto, { ...q, sinOrillaV: true }); l.pano([x0, y, z0], [0, 0, 1], [0, 1, 0], D, alto, { ...q, sinOrillaV: true }); } }); return this; }
  mueble(m, x, z, rumbo = 0, o = {}) { const h = huellaDe(m, x, z, rumbo); this.bloques.push(h); this.muebles.push({ m, nivel: this.nivel, x: r3(x), z: r3(z), ...(rumbo ? { rumbo: r3(rumbo) } : {}), ...o }); return this; }
  persona(x, z, rumbo, pose = 'de_pie', asiento = 0) { this.gente.push({ nivel: this.nivel, x: r3(x), z: r3(z), rumbo: r3(rumbo), pose, ...(asiento ? { asiento } : {}) }); return this; }
  /** Columna que sí se ve y sí estorba. */
  columna(x0, z0, x1, z1, mat = 'concreto', y0 = this.y, y1 = this.techo) { this.solidos.push({ x0, z0, x1, z1 }); this.pintar.push((l) => { const q = { mat, paso: 1.6, orilla: 0 }; l.pano([x0, y0, z1], [1, 0, 0], [0, 1, 0], x1 - x0, y1 - y0, q); l.pano([x1, y0, z0], [-1, 0, 0], [0, 1, 0], x1 - x0, y1 - y0, q); l.pano([x1, y0, z1], [0, 0, -1], [0, 1, 0], z1 - z0, y1 - y0, q); l.pano([x0, y0, z0], [0, 0, 1], [0, 1, 0], z1 - z0, y1 - y0, q); }); return this; }
}

/** Puerta o vano entre dos cuartos. [eje] = hacia dónde se cruza. hoja: cuarto donde se recarga la hoja abierta. */
function partirMalla(l, cortes) {
  return [...cortes, 1e9].map((_, i) => { const n = new Lienzo(), de = new Map(), M = l.malla; M.capas.forEach((idx, c) => { for (let t = 0; t < idx.length; t += 3) { const x = (M.v[idx[t] * 10] + M.v[idx[t + 1] * 10] + M.v[idx[t + 2] * 10]) / 3; if (cortes.filter((q) => x > q).length !== i) continue; for (let k = 0; k < 3; k++) { const a = idx[t + k]; if (!de.has(a)) { de.set(a, n.malla._vert(M.v.slice(a * 10, a * 10 + 3), ...M.v.slice(a * 10 + 3, a * 10 + 10))); } n.malla.capas[c].push(de.get(a)); } } }); return n; });
}
export function vano(ed, nivel, x0, z0, x1, z1, { h = 2.15, hoja, celda = 'puerta_ocre', tinte, marco = '#5f5a52', eje } = {}) {
  eje ??= x1 - x0 > z1 - z0 ? 'z' : 'x'; const v = { x0, z0, x1, z1, eje, h }; ed.niveles[nivel].vanos.push(v); let dueno = null;
  for (const c of ed.cuartos.filter((q) => q.nivel === nivel)) c.p.forEach((_, i) => {
    const o = c.orilla(i), hor = Math.abs(o.u[0]) > 0.5; if (hor !== (eje === 'z')) return; const q = hor ? o.a[1] : o.a[0], lados = hor ? [z0, z1] : [x0, x1]; if (!lados.some((t) => Math.abs(t - q) < 0.03)) return;
    const a = c.sobre(i, x0, z0), b = c.sobre(i, x1, z1), s0 = Math.min(a, b), s1 = Math.max(a, b); if (s0 < -0.01 || s1 > o.l + 0.01) return;
    (c.huecos[i] ??= []).push([s0, 0, s1, h]); c.aparta(i, s0 - 0.1, s1 + 0.1, 0, h + 0.1, true); dueno ??= c;
    // Marco por los dos lados del muro.
    c.pared(i, (s0 + s1) / 2, 0, 0, 0, (l) => { const w = (s1 - s0) / 2, m = { celda: 'metal_n', tinte: marco, uv: [0.1, 0.1, 0.3, 0.9] }; l.placa(-w - 0.035, h / 2 + 0.03, 0.02, 0.07, h + 0.07, m); l.placa(w + 0.035, h / 2 + 0.03, 0.02, 0.07, h + 0.07, m); l.placa(0, h + 0.035, 0.02, w * 2, 0.07, m); });
    if (hoja === c) {
      const w = s1 - s0, der = o.l - s1 > s0, s = der ? s1 + w / 2 + 0.03 : s0 - w / 2 - 0.03; c.aparta(i, s - w / 2, s + w / 2, 0, h, true);
      c.pared(i, s, 0, 0, 0, (l) => l.caja(0, 0.01, 0.08, w, h - 0.03, 0.045, { celda: 'metal_n', tinte: '#a8741c', caras: { frente: { celda, tinte, uv: der ? [1, 0, 0, 1] : [0, 0, 1, 1] }, atras: null } }));
    }
  });
  if (!dueno) throw new Error(`El vano ${[x0, z0, x1, z1]} del piso ${nivel} no toca ningún cuarto`);
  const y = ed.niveles[nivel].y; dueno.pintar.push((l) => { const c = { celda: 'liso_n', tinte: '#d8ceba', L: 0.62, V: 0.2 }, H = y + h;
    l.pano([x0, y + 0.002, z1], [1, 0, 0], [0, 0, -1], x1 - x0, z1 - z0, { mat: 'piso_vestibulo', orilla: 0, extra: { L: 0.6, V: 0.2 } }); l.quad([x0, H, z0], [x1, H, z0], [x1, H, z1], [x0, H, z1], { ...c, L: 0.5 });
    if (eje === 'z') { l.quad([x0, y, z1], [x0, y, z0], [x0, H, z0], [x0, H, z1], c); l.quad([x1, y, z0], [x1, y, z1], [x1, H, z1], [x1, H, z0], c); } else { l.quad([x0, y, z0], [x1, y, z0], [x1, H, z0], [x0, H, z0], c); l.quad([x1, y, z1], [x0, y, z1], [x0, H, z1], [x1, H, z1], c); } });
  return v;
}

export class Edificio {
  constructor(o) { Object.assign(this, { cuartos: [], escaleras: [], puertas: [], puentes: [], fondos: [], extra: [] }, o); this.niveles.forEach((n) => { n.vanos = []; n.suelos = []; n.techos = []; n.solidos = []; }); this.columnas = Math.round(this.ancho / PASO); this.filas = Math.round(this.fondo / PASO); }

  /** Todo lo que se dibuja de un cuarto, en dos mallas: lo de abajo y lo del techo. */
  mallas(c) {
    const abiertas = c.zona ? this.cuartos.filter((q) => q.zona === c.zona && q.nivel === c.nivel) : [c];
    const luz = luzDe({ p: c.p, y: c.y, techo: c.techo, abiertos: c.luzAbiertos ?? c.abiertos }, { lamparas: abiertas.flatMap((q) => q.lamparas), ventanas: abiertas.flatMap((q) => q.ventanas), sombras: c.bloques.map((b) => ({ ...b, f: 0.58, r: 0.45 })), ...(c.luz ?? {}) });
    const l = new Lienzo(luz), t = new Lienzo(luz), W = c.x1 - c.x0, D = c.z1 - c.z0, den = (fx, fz) => (x, y) => dentroDe(c.p, fx(x), fz(y)), cx = c.p.map((q) => q[0] - c.x0), paso = c.paso ?? 1.9;
    if (c.piso) l.pano([c.x0, c.y, c.z1], [1, 0, 0], [0, 0, -1], W, D, { mat: c.piso, paso, cu: cx, cv: c.p.map((q) => c.z1 - q[1]), dentro: den((x) => c.x0 + x, (y) => c.z1 - y) });
    if (!c.sinTecho) t.pano([c.x0, c.techo, c.z0], [1, 0, 0], [0, 0, 1], W, D, { mat: c.cielo, paso: paso * 1.25, cu: cx, cv: c.p.map((q) => q[1] - c.z0), dentro: den((x) => c.x0 + x, (y) => c.z0 + y) });
    c.p.forEach((_, i) => { if (c.abiertos.includes(i)) return; const o = c.orilla(i); l.pano([o.a[0], c.y, o.a[1]], [o.u[0], 0, o.u[1]], [0, 1, 0], o.l, c.techo - c.y, { mat: c.muros[i] ?? c.muro, huecos: c.huecos[i], paso: paso * 1.15, pasoV: 2, orilla: c.zona === 'pasillo' ? 0 : 0.45, sinOrillaV: true, cv: [0.32] }); });
    for (const f of c.pintar) f(l); for (const f of c.pintarTecho) f(t); return [l, t];
  }

  hornear() {
    const zonas = [], partes = [], mapas = [], celdas = [], aqui = [];
    const zona = (l, parte) => { if (!l.triangulos) return; zonas.push({ x: 0, z: 0, malla: l.malla }); partes.push(parte); aqui.push(l); };
    // Un cuarto largo (c.cortes, en x) se parte en varias celdas: así desde una punta del corredor no se dibujan los salones de la otra.
    this.trozos = []; for (const c of this.cuartos) { c.celda = celdas.length; const q = [-1e9, ...(c.cortes ?? []), 1e9], P = engordar(c.p, 0.07, c.luzAbiertos ?? c.abiertos); c.celdas = q.slice(1).map((b, i) => { const a = q[i], p = (L) => L.map(([x, z]) => [Math.max(a, Math.min(b, x)), z]); this.trozos.push({ c, p: p(c.p), x0: Math.max(a, c.x0), x1: Math.min(b, c.x1) }); celdas.push({ nivel: c.nivel, n: c.cortes ? `${c.n} ${i + 1}` : c.n, p: p(P).flat().map(r3), ve: [] }); return celdas.length - 1; }); }
    for (const f of this.fondos) { f.celda = celdas.length; celdas.push({ nivel: f.nivel, n: 'exterior', ve: [] }); }
    for (const c of this.cuartos) { const [l, t] = this.mallas(c); c.tris = l.triangulos + t.triangulos; for (const [m, tipo] of [[l, undefined], [t, 'techo']]) (c.cortes ? partirMalla(m, c.cortes) : [m]).forEach((q, i) => zona(q, { nivel: c.nivel, celda: c.celdas[i], ...(tipo ? { tipo } : {}) })); }
    for (const e of this.extra) zona(e.l, { nivel: e.nivel, ...(e.hasta !== undefined ? { hasta: e.hasta } : {}), celda: e.cuarto.celda });
    for (const f of this.fondos) { zona(f.fondo, { nivel: f.nivel, celda: f.celda, tipo: 'fondo' }); zona(f.lamina, { nivel: f.nivel, celda: f.celda, tipo: 'lamina' }); }
    let p = zonas.reduce((s, q) => { const i = q.malla.capas.reduce((a, c) => a + c.length, 0) * 2; return s + q.malla.nv * 16 + i + (4 - i % 4) % 4; }, 0);
    const mete = (b) => { const a = p; mapas.push(b); p += b.length; return a; }, pon = (r) => { const { datos, ...q } = r; return { v: mete(datos), ...q }; };
    const niveles = this.niveles.map((n, k) => {
      const cs = this.cuartos.filter((c) => c.nivel === k), M = mapear(this.columnas, this.filas, { cuartos: cs.map((c) => c.p), vanos: n.vanos, solidos: [...n.solidos, ...cs.flatMap((c) => c.solidos)], bloques: cs.flatMap((c) => c.bloques) }); n.real = M.mapa;
      return { sala: n.sala, piso: n.piso, nombre: n.nombre, corto: n.corto, y: n.y, techo: n.techo, mapa: mete(M.mapa), entrada: n.entrada, suelos: n.suelos.map(pon), techos: [...n.techos, ...n.vanos.filter((v) => n.y + v.h < n.techo).map((v) => rejilla(v, n.y, () => n.y + v.h))].map(pon), altos: [{ v: mete(Buffer.from(M.altos)), columnas: M.c2, filas: M.f2, paso: 0.25, k: 0.02 }] };
    });
    this.verse(celdas);
    const giro = this.giro, interior = { version: 1, campus: this.campus, clave: this.clave, giro: +giro.toFixed(6), ox: r3(this.ox), oz: r3(this.oz), columnas: this.columnas, filas: this.filas, paso: PASO, niveles, celdas, partes, puertas: this.puertas, puentes: this.puentes, escaleras: this.escaleras,
      lugares: this.cuartos.map((c) => ({ nivel: c.nivel, tipo: c.tipo, p: c.p.flat().map(r3), ...(c.letrero ? { letrero: c.letrero } : {}), ...(c.inventado ? { inventado: true } : {}) })),
      lamparas: this.cuartos.flatMap((c) => c.lamparas.map((l) => ({ nivel: c.nivel, x: r3(l.x), y: r3(l.y), z: r3(l.z), alcance: l.alcance ?? 5, ...(l.tipo ? { tipo: l.tipo } : {}) }))), gente: this.gente ?? this.cuartos.flatMap((c) => c.gente), muebles: this.cuartos.flatMap((c) => c.muebles), texturas: TEXTURAS, notas: this.notas };
    const ruta = path.join(PAQUETES, `${this.id}.p3d`); escribirMundo(ruta, zonas, { tipo: 'interior', id: this.id, nombre: this.nombre, interior }); compactar(ruta);
    const todo = Buffer.concat([fs.readFileSync(ruta), ...mapas]), fin = Buffer.alloc(8); fin.write('FIN1'); fin.writeUInt32LE(zlib.crc32(todo), 4); fs.writeFileSync(ruta, Buffer.concat([todo, fin]));
    this.zonas = aqui; this.partes = partes; this.celdas = celdas; this.interior = interior; return ruta;
  }

  /** Qué celda ve a cuál: rayos desde muchos puntos libres, que solo paran en muro. Por el cubo de la escalera se ven los pisos vecinos. */
  verse(celdas) {
    const C = this.columnas, T = this.trozos, V = celdas.map(() => new Set()), fondo = (k) => this.fondos.find((f) => f.nivel === k)?.celda;
    const de = this.niveles.map((n, k) => { const g = new Int16Array(C * this.filas).fill(-1); T.forEach((t, q) => { if (t.c.nivel !== k) return; for (let j = Math.floor(t.c.z0 / PASO); j < Math.ceil(t.c.z1 / PASO); j++) for (let i = Math.floor(t.x0 / PASO); i < Math.ceil(t.x1 / PASO); i++) if (dentroDe(t.p, (i + 0.5) * PASO, (j + 0.5) * PASO)) g[j * C + i] = q; }); return g; });
    T.forEach((t, q) => { const c = t.c, n = this.niveles[c.nivel], g = de[c.nivel], s = V[q], m = {};
      for (let z = c.z0 + 0.3; z < c.z1; z += 0.5) for (let x = t.x0 + 0.3; x < t.x1; x += 0.7) { if (!dentroDe(t.p, x, z) || n.real[Math.floor(z / PASO) * C + Math.floor(x / PASO)] & 2) continue;
        for (let k = 0; k < 180; k++) { const a = k * Math.PI / 90 + x, dx = Math.cos(a) * 0.1, dz = Math.sin(a) * 0.1; let px = x, pz = z; for (let w = 0; w < 700; w++) { px += dx; pz += dz; const i = Math.floor(px / PASO), j = Math.floor(pz / PASO); if (i < 0 || j < 0 || i >= C || j >= this.filas) break; const o = j * C + i; if (n.real[o] & 2) break; if (g[o] >= 0 && m[g[o]] !== k + x * 1000) { m[g[o]] = k + x * 1000; s.add(g[o]); } } } } });
    const esc = (q) => T[q]?.c.tipo === 'escalera';
    // De lejos la boca de la escalera se ve de canto: el tramo de otro piso solo cuenta a menos de 8 m.
    const cerca = (t, d) => t.x0 - d.x1 < 8 && d.x0 - t.x1 < 8;
    T.forEach((t, q) => { for (const o of [...V[q], q]) { if (T[o].c.fondo && fondo(t.c.nivel) !== undefined) V[q].add(fondo(t.c.nivel)); if (esc(o)) T.forEach((d, r) => { if (esc(r) && cerca(t, d) && (d.c.nivel < t.c.nivel || (esc(q) && d.c.nivel === t.c.nivel + 1))) V[q].add(r); }); } });
    celdas.forEach((c, i) => { V[i].delete(i); c.ve = [...V[i]].sort((a, b) => a - b); });
  }
}
function dentroDe(p, x, z) { let d = false; for (let i = 0, j = p.length - 1; i < p.length; j = i++) if ((p[i][1] > z) !== (p[j][1] > z) && x < (p[j][0] - p[i][0]) * (z - p[i][1]) / (p[j][1] - p[i][1]) + p[i][0]) d = !d; return d; }

/**
 * Escalera en U de un piso al siguiente. caja = [x0, z0, x1, z1] con la boca en z1. Sube por la mitad de x0 (la izquierda viendo hacia
 * adentro), da vuelta en el descanso y termina por la de x1. Deja mapas, línea de cambio y malla.
 */
export function escaleraU(ed, id, de, [x0, z0, x1, z1], { frente = 0.3, huella = 0.3, escalones = 10 } = {}) {
  const A = ed.niveles[de], B = ed.niveles[de + 1], ya = A.y, yb = B.y, ym = (ya + yb) / 2, xm = (x0 + x1) / 2, za = z1 - frente, zd = za - huella * escalones, caja = { x0, z0, x1, z1 };
  const sube = (z) => (z >= za ? ya : z <= zd ? ym : ya + (za - z) / (za - zd) * (ym - ya)), llega = (z) => (z >= za ? yb : z <= zd ? ym : yb - (za - z) / (za - zd) * (yb - ym));
  const izq = { x0, z0, x1: xm, z1 }, der = { x0: xm, z0, x1, z1 }, media = { x0: xm, z0, x1, z1: zd };
  A.suelos.push(rejilla(izq, ya - 1.8, (x, z) => sube(z))); B.suelos.push(rejilla(der, yb - 1.8, (x, z) => llega(z)));
  // El descanso completo está en los dos pisos; en los de en medio gana la mitad que le toca a cada tramo, y por eso va después.
  (A.suelos2 ??= []).push(rejilla(media, ya - 1.8, () => ym)); (B.suelos2 ??= []).push(rejilla({ ...izq, z1: zd }, yb - 1.8, () => ym));
  A.techos.push(rejilla(izq, ya, (x, z) => Math.min(ya + 5, de + 2 < ed.niveles.length ? sube(z) + (yb - ya) - 0.3 : B.techo)));
  B.techos.push(rejilla(der, yb - 1.8, (x, z) => Math.min(llega(z) + 3.1, B.techo)));
  (A.techos2 ??= []).push(rejilla(media, ya, () => ym + 3.1)); (B.techos2 ??= []).push(rejilla({ ...izq, z1: zd }, yb - 1.8, () => Math.min(ym + 3.1, B.techo)));
  ed.escaleras.push({ id, tipo: 'u', de, a: de + 1, cambio: [xm - 1e-5, zd, xm - 1e-5, z0].map((v) => +v.toFixed(5)) /* un pelo antes de la orilla del cuadro: parado justo en ella ya cuenta el lado de arriba */, caja: [x0, z0, x1, z1].map(r3) });
  const c = ed.cuartos.find((q) => q.nivel === de && q.tipo === 'escalera'), d = ed.cuartos.find((q) => q.nivel === de + 1 && q.tipo === 'escalera'); c.bloques.push({ x0: xm - 0.1, z0: zd - 0.05, x1: xm + 0.1, z1, alto: 1 }); d.bloques.push({ x0: xm - 0.1, z0: zd - 0.05, x1: xm + 0.1, z1, alto: 1 });
  const luz = luzDe({ p: c.p, y: ya, techo: yb + 3, abiertos: c.abiertos }, { lamparas: ed.cuartos.filter((q) => q.nivel === de && (q.zona || q === c)).flatMap((q) => q.lamparas).concat(c.lamparas, d.lamparas), ventanas: ed.cuartos.filter((q) => q.nivel === de && q.zona).flatMap((q) => q.ventanas), ambiente: 0.62, ambienteV: 0.25 }), l = new Lienzo(luz), e = (ym - ya) / escalones, hu = { celda: 'escalones_interior', uv: [0, 0.01, 0.55, 0.235], tinte: '#efe8dc' }, pe = { celda: 'escalones_interior', uv: [0, 0.265, 0.55, 0.49], tinte: '#e6ddd0' };
  for (let k = 0; k < escalones; k++) { const z = za - k * huella, y = ya + k * e;
    l.quad([x0, y, z], [xm, y, z], [xm, y + e, z], [x0, y + e, z], pe); if (k < escalones - 1) l.quad([x0, y + e, z], [xm, y + e, z], [xm, y + e, z - huella], [x0, y + e, z - huella], { ...hu, uv: [0, 0.235, 0.55, 0.01] });
    const Y = ym + k * e, q = zd + k * huella; l.quad([x1, Y, q], [xm, Y, q], [xm, Y + e, q], [x1, Y + e, q], pe); if (k < escalones - 1) l.quad([x1, Y + e, q], [xm, Y + e, q], [xm, Y + e, q + huella], [x1, Y + e, q + huella], { ...hu, uv: [0, 0.235, 0.55, 0.01] }); }
  const losa = { mat: 'piso_pasillo', orilla: 0.3, paso: 0.9 }; l.pano([x0, ym, zd], [1, 0, 0], [0, 0, -1], x1 - x0, zd - z0, losa); l.pano([x0, ym, zd + huella], [1, 0, 0], [0, 0, -1], xm - x0, huella, { ...losa, orilla: 0 });
  if (de > 0) l.pano([x0, ya, z1], [1, 0, 0], [0, 0, -1], xm - x0, frente, losa); else l.pano([x0, ya, z1], [1, 0, 0], [0, 0, -1], x1 - x0, frente, losa);
  l.pano([xm, yb, z1], [1, 0, 0], [0, 0, -1], x1 - xm, frente + huella, losa);
  // Por abajo: la losa inclinada, con su canto.
  const g = 0.17, co = { celda: 'concreto_n', tinte: '#dcd3c2' }; l.quad([x0, ya - g, za], [x0, ym - g, zd], [xm, ym - g, zd], [xm, ya - g, za], co); l.quad([xm, yb - g, za], [xm, ym - g, zd], [x1, ym - g, zd], [x1, yb - g, za], co); l.quad([x0, ym - g, z0], [x1, ym - g, z0], [x1, ym - g, zd], [x0, ym - g, zd], co);
  l.quad([xm, yb - g, za], [x1, yb - g, za], [x1, yb - g, z1], [xm, yb - g, z1], co); if (de > 0) l.quad([x0, ya - g, za], [xm, ya - g, za], [xm, ya - g, z1], [x0, ya - g, z1], co);
  const canto = (x, y0, y1, lado) => { const P = [[x, y0 - g, za], [x, y1 - g, zd], [x, y1 + 0.02, zd], [x, y0 + 0.02, za]]; if (lado < 0) l.quad(P[1], P[0], P[3], P[2], co); else l.quad(...P, co); };
  canto(xm + 0.002, ya, ym, 1); canto(xm - 0.002, yb, ym, -1);
  // Barandal entre los dos tramos, uno por cada tramo.
  for (const [a, b, x] of [[ya, ym, xm - 0.05], [yb, ym, xm + 0.05]]) for (let k = 0; k < 2; k++) { const t0 = k / 2, t1 = (k + 1) / 2, Q = (t) => [x, a + (b - a) * t + 0.04, za + (zd - za) * t]; const p = Q(t0), q = Q(t1); l.quad(p, q, [q[0], q[1] + 0.95, q[2]], [p[0], p[1] + 0.95, p[2]], { celda: 'barandal_n', recorte: true, tinte: '#8a1f2d', dobleCara: true, n: [-1, 0, 0] }); }
  if (de === 0) { // Debajo del segundo tramo va cerrado con muro.
    A.solidos.push({ x0: xm, z0: zd, x1, z1: z1 + 0.01 }); l.pano([xm, ya, z1], [1, 0, 0], [0, 1, 0], x1 - xm, A.techo - ya + 0.3, { mat: 'muro_pasillo', paso: 1.2 }); l.quad([xm - 0.01, ya, z1], [xm + 0.02, ya, z1], [xm + 0.02, yb, z1], [xm - 0.01, yb, z1], { celda: 'liso_n', tinte: '#7b5f83' });
    l.poli([[xm - 0.01, ya, zd], [xm - 0.01, ya, za], [xm - 0.01, yb - g, za], [xm - 0.01, ym - g, zd]], [[0, 1], [0.9, 1], [0.9, 0], [0, 0.5]], { celda: 'muro_salon_n', tinte: '#efe6d2' });
    l.poli([[xm - 0.01, ya, za], [xm - 0.01, ya, z1], [xm - 0.01, yb - g, z1], [xm - 0.01, yb - g, za]], [[0.9, 1], [1, 1], [1, 0], [0.9, 0]], { celda: 'muro_salon_n', tinte: '#efe6d2' });
  }
  if (de + 2 === ed.niveles.length) { // En el último piso el hueco de subida queda detrás de un barandal.
    B.solidos.push({ x0, z0: zd, x1: xm, z1: z1 - 0.15 }); d.bloques.push({ x0, z0: z1 - 0.15, x1: xm, z1, alto: 1 }); l.quad([x0, yb, z1 - 0.08], [xm, yb, z1 - 0.08], [xm, yb + 1, z1 - 0.08], [x0, yb + 1, z1 - 0.08], { celda: 'barandal_n', recorte: true, tinte: '#8a1f2d', dobleCara: true, n: [0, 0, 1] }); l.quad([x0, yb - g, za], [xm, yb - g, za], [xm, yb, za], [x0, yb, za], co);
  }
  ed.extra.push({ l, nivel: de, hasta: de + 1, cuarto: c });
}
/** Después de todas las escaleras: el descanso ajeno va detrás del propio. */
export const cerrarSuelos = (ed) => ed.niveles.forEach((n) => { n.suelos.push(...(n.suelos2 ?? [])); n.techos.push(...(n.techos2 ?? [])); });
