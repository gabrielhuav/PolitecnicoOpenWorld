// ESCOM, Edificio 4: tres pisos de salones sobre un corredor abierto al patio. Medidas del plano de Salones-IPN (ficha escom_4.json): x corre
// a lo largo del corredor desde su principio y z del muro del corredor (0) hacia el patio (+). D y E lo mueven a los ejes del paquete.
import fs from 'node:fs';
import path from 'node:path';
import { Lienzo, AQUI } from '../lienzo.mjs';
import { Edificio, Cuarto, rect, vano, escaleraU, cerrarSuelos } from '../malla_interior.mjs';
import { salon, bano, MIRA } from '../amueblar.mjs';

export const ficha = JSON.parse(fs.readFileSync(path.join(AQUI, 'fichas/escom_4.json'), 'utf8'));
const D = 14.8, E = 13.9, H = 3.4, G = 0.075; // G = medio muro
const X = (x) => x + D, Z = (z) => z + E, R = (x0, z0, x1, z1) => rect(X(x0), Z(z0), X(x1), Z(z1));

export function construir() {
  const A = ficha.fuente.origen, B = ficha.fuente.fin, L = Math.hypot(B[0] - A[0], B[1] - A[1]), u = [(B[0] - A[0]) / L, (B[1] - A[1]) / L], n = [-u[1], u[0]];
  const ed = new Edificio({ id: 'escom_4', campus: 'escom', clave: '4', nombre: 'Edificio 4', ancho: 70, fondo: 25, giro: Math.atan2(u[1], u[0]), ox: A[0] - D * u[0] - E * n[0], oz: A[1] - D * u[1] - E * n[1], notas: ficha.arreglos.map((a) => `${a.que}: ${a.porque}`),
    niveles: ficha.niveles.map((q, k) => ({ ...q, y: k * H, techo: k * H + 3.1, entrada: k ? { x: X(21.5), z: Z(0.95), rumbo: 0 } : { x: X(21.9), z: Z(0.85), rumbo: 0 } })) });
  for (let k = 0; k < 3; k++) piso(ed, k);
  escaleraU(ed, 'U0', 0, [X(23.05), Z(-4.6), X(25.35), Z(G)]); escaleraU(ed, 'U1', 1, [X(23.05), Z(-4.6), X(25.35), Z(G)]); cerrarSuelos(ed);
  ed.puertas.push({ id: 'calle', nivel: 0, x: X(21.9), z: Z(1.98), rumbo: 0, ancho: 1.6, nombre: 'Salida al patio', llegada: { x: X(21.9), z: Z(0.8), rumbo: 0 } });
  const g = ed.cuartos.flatMap((c) => c.gente.map((p) => ({ ...p, c }))), orden = (p) => (p.c.zona ? 0 : p.pose === 'atiende' ? 1 : 2); ed.gente = g.sort((a, b) => orden(a) - orden(b)).map(({ c, ...p }) => p);
  return ed;
}

function piso(ed, k) {
  const num = ficha.salones[k], y = k * H, cuartos = [];
  const S = (i, x0, x1, puerta, lado, p) => { const c = new Cuarto(ed, k, { n: `salon ${num[i]}`, letrero: `Salón ${num[i]}`, p: p ?? R(x0 + G, -12.05, x1 - G, -G), ...(num[i].includes('bis') ? { inventado: true } : {}) }); cuartos.push([c, puerta, lado, i]); return c; };
  S(0, 0.15, 7.8, 1.3, 'min'); S(1, 7.8, 15.41, 9.0, 'min');
  // Los dos salones pegados a la escalera se meten detrás de ella: plano en L.
  S(2, 15.41, 22.98, 16.55, 'min'); S(3, 25.42, 31.7, 30.55, 'max'); S(4, 31.7, 38, 32.85, 'min'); S(5, 38, 44.3, 39.15, 'min');
  const bodega = new Cuarto(ed, k, { n: 'bodega', tipo: 'bodega', letrero: 'Bodega', inventado: true, p: R(22.98 + G, -12.05, 25.42 - G, -4.75), muro: 'muro_salon_usado', piso: 'piso_pasillo' });
  const esc = new Cuarto(ed, k, { n: 'escalera', tipo: 'escalera', letrero: 'Escalera', p: R(23.05, -4.6, 25.35, G), muro: 'muro_escalera', piso: null, sinTecho: k < 2, techo: y + (k < 2 ? H : 3.1), abiertos: [2], zona: 'pasillo' });
  const cor = new Cuarto(ed, k, { n: 'corredor', tipo: 'pasillo', letrero: 'Corredor', zona: 'pasillo', fondo: true, p: R(0.1, G, 45.78, 2.0), muro: 'muro_pasillo', piso: 'piso_pasillo', abiertos: [1, 2, 3], paso: 2.5, cortes: [X(11.6), X(20.5), X(31.7)] });
  const por = new Cuarto(ed, k, { n: 'portico', tipo: 'vestibulo', letrero: 'Pórtico norte', zona: 'pasillo', fondo: true, p: [[X(-10.8), Z(G)], [X(0.1), Z(G)], [X(0.1), Z(9.55)], [X(-10.8), Z(9.55)]], muro: 'muro_pasillo', piso: 'piso_portico', abiertos: [1, 2], paso: 2.5 });
  const cab = new Cuarto(ed, k, { n: 'vestibulo', tipo: 'vestibulo', letrero: 'Vestíbulo norte', p: R(-10.8, -11.85, 0, -G), muro: 'muro_vestibulo', piso: 'piso_vestibulo', paso: 2.5 });
  const col = new Cuarto(ed, k, { n: 'vestibulo sur', tipo: 'vestibulo', letrero: 'Vestíbulo sur', zona: 'pasillo', p: [[X(48.3), Z(-9.8)], [X(51.2), Z(-9.8)], [X(51.2), Z(1.75)], [X(45.78), Z(1.75)], [X(45.78), Z(G)], [X(48.3), Z(G)]], muro: 'muro_vestibulo', piso: 'piso_pasillo', abiertos: [4 - 0] });
  col.abiertos = [3]; // solo la orilla de x = 45.78, que da al corredor
  const bh = new Cuarto(ed, k, { n: 'banos hombres', letrero: 'Baños hombres', p: R(44.3 + G, -6.0, 48.15, -G) }), bm = new Cuarto(ed, k, { n: 'banos mujeres', letrero: 'Baños mujeres', p: R(44.3 + G, -12.05, 48.15, -6.15) });

  // ── Vanos ──
  for (const [c, px] of cuartos) { const v = vano(ed, k, X(px - 0.5), Z(-G), X(px + 0.5), Z(G), { hoja: c }); c.px = v; }
  vano(ed, k, X(25.42 - G), Z(-7.1), X(25.42 + G), Z(-6.1), { eje: 'x' }); // bodega: por el salón de junto
  vano(ed, k, X(-6.4), Z(-G), X(-4.6), Z(G), { h: 2.3 }); vano(ed, k, X(46.3), Z(-G), X(47.3), Z(G), { hoja: bh, celda: 'puerta_lamina_n', tinte: '#5d83a6' }); vano(ed, k, X(48.15), Z(-7.6), X(48.3), Z(-6.6), { hoja: bm, celda: 'puerta_lamina_n', tinte: '#a8657c' });
  const nv = ed.niveles[k];

  // ── Salones ──
  for (const [c, px, lado, i] of cuartos) {
    salon(c, { lado, k: i + k * 2, sinFondo: i === 3 });
    // Ventanas altas hacia el corredor, iguales por los dos lados.
    const libre = lado === 'min' ? [px + 1.75, c.x1 - D - 0.4] : [c.x0 - D + 0.4, px - 1.75], m = Math.max(1, Math.round((libre[1] - libre[0]) / 1.6)), w = (libre[1] - libre[0]) / m;
    for (const q of [c, cor]) { const o = q === c ? 2 : 0; for (let j = 0; j < m; j++) { const s = q.sobre(o, X(libre[0] + (j + 0.5) * w), 0); q.cuelga(o, s, 2.48, w - 0.04, 0.72, 'ventana_corredor', { L: q === c ? 0.85 : 0.8, V: q === c ? 0.75 : 0.55, tinte: '#e8f4f4' }); } }
    // Placa con el número, del lado libre de la puerta.
    const sp = cor.sobre(0, X(lado === 'min' ? px + 0.93 : px - 0.93), 0), t = num[i]; cor.pared(0, sp, 1.72, 0.52, 0.35, (l) => { l.placa(0, 0, 0.03, 0.52, 0.34, { celda: 'placa_escom_salon' }); l.texto(t.replace('bis', 'B'), 0.03, 0.0, 0.04, 0.21, { tinte: '#16324f' }); });
  }
  // ── Bodega ──
  bodega.mueble('cajas', X(23.6), Z(-11.4), 0).mueble('archivero', X(24.75), Z(-11.6), MIRA['+z']).mueble('cajas', X(24.6), Z(-5.2), 0).mueble('mesa_banca', X(23.75), Z(-9.6), MIRA['+x']); bodega.lampara(X(24.2), Z(-8.3), { I: 0.9 });

  // ── Baños ──
  bano(bh, { oe: 3 }); bano(bm, { mujeres: true, oe: 3 });
  col.cuelga(4, col.sobre(4, X(47.75), 0), 1.8, 0.5, 0.5, 'banos_hombres'); col.cuelga(5, col.sobre(5, X(48.3), Z(-8.1)), 1.8, 0.5, 0.5, 'banos_mujeres');

  // ── Corredor y pórtico ──
  const abierto = (c, i, huecoPB) => { // antepecho, trabe y luz de afuera en una orilla abierta
    const o = c.orilla(i), luzV = { x: (o.a[0] + o.b[0]) / 2, y: y + 1.9, z: (o.a[1] + o.b[1]) / 2, n: o.n, w: o.l, h: 1.7, I: 0.55 }; c.ventanas.push(...Array.from({ length: Math.ceil(o.l / 6) }, (_, j, N = Math.ceil(o.l / 6)) => ({ ...luzV, x: o.a[0] + o.u[0] * o.l * (j + 0.5) / N, z: o.a[1] + o.u[1] * o.l * (j + 0.5) / N, w: o.l / N })));
    const g = 0.14, tramos = huecoPB ? [[0, huecoPB[0]], [huecoPB[1], o.l]] : [[0, o.l]];
    for (const [a, b] of tramos) { c.pintar.push((l) => { const P = (s, h, d) => [o.a[0] + o.u[0] * s + o.n[0] * d, y + h, o.a[1] + o.u[1] * s + o.n[1] * d]; l.pano(P(a, 0, g), [o.u[0], 0, o.u[1]], [0, 1, 0], b - a, 0.92, { mat: 'concreto', paso: 1.5, orilla: 0, pasoV: 0.5 }); l.quad(P(a, 0.92, g), P(b, 0.92, g), P(b, 0.92, -0.06), P(a, 0.92, -0.06), { celda: 'concreto_n', tinte: '#e9e1d0', V: 0.8, L: 0.7, uv: [0, 0, 1, 0.1] });
        for (const e of [[a, 1], [b, -1]]) if (huecoPB) { const q = [P(e[0], 0, g), P(e[0], 0, 0), P(e[0], 0.92, 0), P(e[0], 0.92, g)]; if (e[1] > 0) l.quad(q[1], q[0], q[3], q[2], { celda: 'concreto_n', tinte: '#dcd3c2', uv: [0, 0, 0.1, 0.3] }); else l.quad(...q, { celda: 'concreto_n', tinte: '#dcd3c2', uv: [0, 0, 0.1, 0.3] }); }
        // Pasamanos de tubo.
        for (const [h, d] of [[1.03, 0.04]]) { l.quad(P(a, h, d + 0.03), P(b, h, d + 0.03), P(b, h + 0.06, d + 0.03), P(a, h + 0.06, d + 0.03), { celda: 'metal_n', tinte: '#8a1f2d', uv: [0, 0.2, 1, 0.5], dobleCara: true }); l.quad(P(a, h + 0.06, d + 0.03), P(b, h + 0.06, d + 0.03), P(b, h + 0.06, d - 0.03), P(a, h + 0.06, d - 0.03), { celda: 'metal_n', tinte: '#a32b3a', uv: [0, 0.2, 1, 0.5] }); } });
      const q = [o.a[0] + o.u[0] * a, o.a[1] + o.u[1] * a, o.a[0] + o.u[0] * b + o.n[0] * g, o.a[1] + o.u[1] * b + o.n[1] * g]; c.bloques.push({ x0: Math.min(q[0], q[2]), x1: Math.max(q[0], q[2]), z0: Math.min(q[1], q[3]), z1: Math.max(q[1], q[3]), alto: 1.1 }); }
    c.pintarTecho.push((l) => { const P = (s, h, d) => [o.a[0] + o.u[0] * s + o.n[0] * d, y + h, o.a[1] + o.u[1] * s + o.n[1] * d]; l.pano(P(0, 2.72, g), [o.u[0], 0, o.u[1]], [0, 1, 0], o.l, 0.38, { mat: 'concreto', paso: 2, orilla: 0, pasoV: 0.5 }); l.quad(P(0, 2.72, -0.05), P(o.l, 2.72, -0.05), P(o.l, 2.72, g), P(0, 2.72, g), { celda: 'concreto_n', tinte: '#cfc6b4', uv: [0, 0, 1, 0.1] }); });
  };
  const hueco = k === 0 ? [cor.sobre(2, X(22.7), Z(2)), cor.sobre(2, X(21.1), Z(2))] : null; abierto(cor, 2, hueco); abierto(por, 2); abierto(por, 1, null);
  // La orilla del pórtico que sigue en corredor (z de 0 a 2) queda libre: el antepecho empieza en z = 2.
  const b = por.bloques.at(-1); b.z0 = Z(2.0);
  for (const x of [0.3, 7.8, 15.41, 19.4, 24.2, 31.7, 38, 44.3]) cor.columna(X(x) - 0.17, Z(1.72), X(x) + 0.17, Z(2.02)); for (const x of [-10.6, -7.1, -3.6]) por.columna(X(x) - 0.2, Z(9.2), X(x) + 0.2, Z(9.57)); for (const z of [5.7, 9.38]) por.columna(X(0.1) - 0.37, Z(z) - 0.2, X(0.12), Z(z) + 0.2);
  for (let j = 0; j < 9; j++) { const x = 2.6 + j * 5.1; cor.lampara(X(x), Z(1.0), { ancho: 0.3, I: 0.85 }); } for (const x of [-8.1, -2.7]) for (const z of [2.6, 6.8]) por.lampara(X(x), Z(z), { I: 0.9 });
  por.trabe(X(-5.6), Z(G), X(-5.3), Z(9.4), 0.34, 'concreto'); for (const x of [7.8, 15.41, 22.9, 31.7, 38]) cor.trabe(X(x) - 0.12, Z(G), X(x) + 0.12, Z(1.86), 0.28, 'concreto');
  const C = (x, h, w, a, celda, o) => cor.cuelga(0, cor.sobre(0, X(x), 0), h, w, a, celda, o);
  C(5.5, 1.35, 1.5, 1.2, 'tablero_avisos'); C(14.2, 1.45, 0.42, 0.42, 'letrero_extintor'); C(14.2, 0.95, 0.36, 0.42, 'extintor', { grueso: 0.16 }); C(12.0, 1.45, 0.62, 0.93, ['cartel_feria', 'cartel_cine', 'cartel_sangre'][k]); C(20.2, 1.4, 0.62, 0.93, ['cartel_ajedrez', 'cartel_feria', 'cartel_cine'][k]); C(22.55, 1.7, 0.42, 0.42, 'ruta_evacuacion');
  C(26.3, 1.7, 0.5, 0.5, 'numero_piso'); C(27.6, 1.35, 1.3, 1.05, 'tablero_avisos'); C(36.2, 1.35, 0.62, 0.62, 'gabinete_hidrante', { grueso: 0.2, canto: '#8e1c1c' }); C(41.6, 1.4, 0.5, 0.75, 'cartel_sangre'); C(42.9, 1.5, 0.45, 0.45, 'caso_sismo'); C(43.7, 1.3, 0.55, 0.6, 'tablero_electrico', { grueso: 0.02 });
  // Número del piso encima de la placa de la escalera.
  cor.pared(0, cor.sobre(0, X(26.3), 0), 1.78, 0, 0, (l) => l.texto(['PB', 'P1', 'P2'][k], -0.06, 0.02, 0.045, 0.2, { tinte: '#1d3d5c' }));
  if (k === 0) esc.pintar.push((l) => l.en(X(24.78), 1.6, Z(G), MIRA['+z'], () => l.placa(0, 0, 0.02, 0.62, 0.93, { celda: 'cartel_luz' })));
  // Canto de la losa arriba de la boca de la escalera, visto desde adentro.
  if (k < 2) esc.pintar.push((l) => l.quad([X(25.35), y + 3.1, Z(G) - 0.01], [X(23.05), y + 3.1, Z(G) - 0.01], [X(23.05), y + 3.4, Z(G) - 0.01], [X(25.35), y + 3.4, Z(G) - 0.01], { celda: 'concreto_n', tinte: '#dcd3c2', uv: [0, 0, 1, 0.1] }));
  (cor.huecos[0] ??= []).push([cor.sobre(0, X(23.05), 0), 0, cor.sobre(0, X(25.35), 0), 3.1]); esc.lampara(X(24.2), Z(-4.1), { I: 0.8, baja: k < 2 ? 0.32 : 0.07 });
  por.pared(0, por.sobre(0, X(-5.5), 0), 2.6, 1.9, 0.34, (l) => { l.placa(0, 0, 0.03, 1.9, 0.34, { celda: 'liso_n', tinte: '#1d4f78' }); l.texto('EDIFICIO 4', 0, 0, 0.045, 0.24, { tinte: '#f4f1e6' }); });
  por.cuelga(0, por.sobre(0, X(-8.6), 0), 1.45, 1.6, 1.3, 'tablero_avisos', { grueso: 0.01 }); por.cuelga(0, por.sobre(0, X(-2.4), 0), 1.5, 0.66, 0.99, 'cartel_cine'); por.cuelga(0, por.sobre(0, X(-1.5), 0), 1.5, 0.66, 0.99, 'toquin_explanada'); por.cuelga(3, por.sobre(3, X(-10.8), Z(4)), 1.6, 0.5, 0.5, 'punto_reunion'); por.cuelga(3, por.sobre(3, X(-10.8), Z(6.4)), 1.5, 1.7, 1.1, 'tablero_avisos');
  por.mueble('banca', X(-10.4), Z(2.4), MIRA['+x']).mueble('banca', X(-10.4), Z(6.4), MIRA['+x']).mueble('maceton', X(-5.3), Z(9.0), MIRA['-z']).mueble('bote', X(-10.5), Z(8.6)).mueble('banca', X(-5.45), Z(5.4), MIRA['+z']);
  por.persona(X(-10.35), Z(2.0), MIRA['+x'], 'sentado', 0.45).persona(X(-3.4), Z(6.9), MIRA['-x'], 'platica').persona(X(-4.4), Z(6.9), MIRA['+x'], 'platica').persona(X(-1.0), Z(8.6), MIRA['+z'], 'telefono'); cor.persona(X(12.9), Z(0.45), MIRA['+z'], 'telefono').persona(X(34.5), Z(1.5), MIRA['-z'], 'platica').persona(X(35.2), Z(1.45), MIRA['-x'], 'platica');

  // ── Vestíbulo norte: la zona vacía de la que decide el dueño (decisión 3) ──
  cab.ventana(0, 0.6, 10.2, 1.05, 2.72, { modulo: 1.6 }); cab.ventana(3, 1.4, 9.9, 1.05, 2.72, { modulo: 1.7 }); for (const x of [-8.1, -2.7]) for (const z of [-10, -6, -2]) cab.lampara(X(x), Z(z), { I: 1.35, ancho: 0.45, largo: 1.5 });
  for (const z of [-8, -4]) cab.trabe(X(-10.8), Z(z) - 0.15, X(-0.0), Z(z) + 0.15, 0.34); for (const z of [-8, -4]) cab.columna(X(-5.6), Z(z) - 0.2, X(-5.2), Z(z) + 0.2, 'concreto');
  cab.mueble('bote', X(-5.4), Z(-4.5)).mueble('banca', X(-10.35), Z(-9.3), MIRA['+x']).mueble('banca', X(-10.35), Z(-3.5), MIRA['+x']).mueble('maceta', X(-10.4), Z(-0.55)).mueble('maceta', X(-0.5), Z(-11.35)).mueble('maceta', X(-10.35), Z(-11.35)).mueble(k === 1 ? 'botanas' : 'refrescos', X(-0.5), Z(-2.1), MIRA['-x']).mueble('bote', X(-0.35), Z(-1.3)).mueble('mesa_redonda', X(-2.9), Z(-8.9)).mueble('silla_azul', X(-2.9), Z(-7.9), MIRA['-z']).mueble('silla_azul', X(-2.9), Z(-9.9), MIRA['+z']).mueble('silla_azul', X(-1.9), Z(-8.9), MIRA['-x']);
  cab.cuelga(1, cab.sobre(1, X(0), Z(-5.6)), 1.5, 1.7, 1.3, 'tablero_avisos', { canto: '#6b4a2c' }); cab.cuelga(1, cab.sobre(1, X(0), Z(-8.4)), 1.55, 1.5, 1.0, 'cartel_mapa'); cab.cuelga(1, cab.sobre(1, X(0), Z(-10)), 1.55, 0.66, 0.99, 'cartel_feria'); cab.cuelga(2, cab.sobre(2, X(-8.2), 0), 1.6, 1.7, 1.5, 'vitrina', { grueso: 0.2 }); cab.cuelga(2, cab.sobre(2, X(-2.6), 0), 1.6, 0.66, 0.99, 'cartel_ajedrez'); cab.cuelga(2, cab.sobre(2, X(-5.5), 0), 2.72, 0.6, 0.4, 'salida');
  cab.persona(X(-10.3), Z(-9.0), MIRA['+x'], 'sentado', 0.45).persona(X(-2.9), Z(-7.9), MIRA['-z'], 'sentado', 0.46).persona(X(-1.4), Z(-2.2), MIRA['+x'], 'de_pie');

  // ── Vestíbulo sur ──
  col.ventana(1, 1.2, 10.4, 1.05, 2.72, { modulo: 1.55 }); col.ventana(0, 0.5, 2.4, 1.05, 2.72, { modulo: 1.9 }); for (const z of [-8, -4.4, -0.8]) col.lampara(X(49.8), Z(z), { I: 0.9, eje: 'z' }); col.lampara(X(47), Z(0.9), { I: 0.7 });
  col.mueble('banca', X(50.85), Z(-3), MIRA['-x']).mueble('banca', X(50.85), Z(-5.2), MIRA['-x']).mueble('maceta', X(50.75), Z(-9.35)).mueble('maceta', X(50.75), Z(1.3)).mueble('garrafon', X(48.55), Z(-1.0), MIRA['+x']).mueble('bote', X(48.52), Z(-1.5)); col.cuelga(5, col.sobre(5, X(48.3), Z(-3.6)), 1.5, 1.6, 1.3, 'tablero_avisos', { canto: '#6b4a2c' }); col.cuelga(2, col.sobre(2, X(48.6), Z(1.75)), 1.5, 0.66, 0.99, 'cartel_sangre'); col.cuelga(2, col.sobre(2, X(47), Z(1.75)), 1.5, 1.2, 1.0, 'cuadro_paisaje'); col.persona(X(50.8), Z(-3.4), MIRA['-x'], 'sentado', 0.45);

  // ── Lo de afuera ──
  const cielo = (l, a, c, h) => { const t = ['#e3edf2', '#e3edf2', '#7fa9d2', '#7fa9d2']; l.poli([[a[0], h, a[1]], [c[0], h, c[1]], [c[0], 60, c[1]], [a[0], 60, a[1]]], [[0, 1], [1, 1], [1, 0], [0, 0]], { celda: 'liso_n', tintes: t, L: 0.56, V: 0.9 }); };
  const mural = (l, a, c, t) => { const w = Math.hypot(c[0] - a[0], c[1] - a[1]), m = Math.round(w / 24); for (let j = 0; j < m; j++) { const P = (s, h) => [a[0] + (c[0] - a[0]) * s / m, h, a[1] + (c[1] - a[1]) * s / m]; l.quad(P(j, -0.2), P(j + 1, -0.2), P(j + 1, 11.6), P(j, 11.6), { celda: 'lamina_patio', recorte: true, L: 0.5, V: 0.85, tinte: t, uv: j % 2 ? [1, 0, 0, 1] : [0, 0, 1, 1] }); } };
  const f = new Lienzo(() => [0.45, 0.85]), lam = new Lienzo(() => [0.45, 0.85]);
  for (const l of [f, lam]) { cielo(l, [X(112), Z(33)], [X(-62), Z(33)], -1); cielo(l, [X(95), Z(-10)], [X(95), Z(40)], -1); cielo(l, [X(-54), Z(40)], [X(-54), Z(-10)], -1); mural(l, [X(93), Z(30)], [X(-51), Z(30)], '#e8ece6'); }
  f.pano([X(-52), -0.12, Z(32)], [1, 0, 0], [0, 0, -1], 146, 29.95, { mat: { celda: 'piso_corredor_n', metros: 8, tinte: '#b9b2a2' }, paso: 8, orilla: 0 }); f.pano([X(-52), -0.1, Z(29)], [1, 0, 0], [0, 0, -1], 146, 12, { mat: { celda: 'concreto_n', metros: 16, tinte: '#6f8a4c' }, paso: 16, orilla: 0 });
  // Jardineras con árboles, cruzados, para que el patio tenga algo cerca.
  for (const [a, b] of [[-9, 16], [27, 58]]) f.pano([X(a), -0.09, Z(15)], [1, 0, 0], [0, 0, -1], b - a, 7.5, { mat: { celda: 'concreto_n', metros: 16, tinte: '#6b8a45' }, paso: 16, orilla: 0 });
  for (const [i, [x, z, h]] of [[-4, 12, 6.5], [4, 10.5, 7.5], [12, 12.5, 6.8], [31, 11, 7.2], [39, 12.6, 6.6], [47, 10.6, 7.8], [55, 12.4, 6.9]].entries()) for (const [dx, dz] of [[1, 0.25], [-0.25, 1]]) { const w = h * 0.5; f.quad([X(x - dx * w), -0.1, Z(z - dz * w)], [X(x + dx * w), -0.1, Z(z + dz * w)], [X(x + dx * w), h, Z(z + dz * w)], [X(x - dx * w), h, Z(z - dz * w)], { celda: i % 3 === 1 ? 'arbol_jacaranda' : 'arbol_ficus', recorte: true, dobleCara: true, n: [0, 1, 0], L: 0.5, V: 0.85 }); }
  ed.fondos.push({ nivel: k, fondo: f, lamina: lam });
}

/** Vistas para revisar: cada piso en planta y a la altura de los ojos. */
export function VISTAS(ed) {
  const v = {}, O = (k, x, z, ax, az, ay = 1.35, oy = 1.6, fov = 68) => ({ nivel: k, ojo: [X(x), k * H + oy, Z(z)], a: [X(ax), k * H + ay, Z(az)], fov });
  for (let k = 0; k < 3; k++) v[`planta_${k}`] = { planta: k, ojo: [X(20), k * H + 62, Z(-1.4)], a: [X(20), k * H, Z(-1.5)], fov: 27 };
  Object.assign(v, { pb_2009_entrada: O(0, 9.3, -0.7, 12.5, -7), pb_2009_fondo: O(0, 14.9, -10.9, 8.5, -4.5), pb_corredor: O(0, 1.2, 1.2, 20, 0.75), pb_corredor_centro: O(0, 19, 1.3, 26, -0.4), pb_escalera: O(0, 23.7, 1.5, 24.1, -3, 1.7), p1_escalera: O(1, 23.5, 1.5, 24.3, -3, 1.2), p2_escalera: O(2, 22.9, 1.5, 24.4, -2.4, 0.2), descanso: O(0, 23.5, -4.2, 24.9, -0.5, 3.2, 3.3),
    pb_vestibulo: O(0, -0.9, -0.8, -7, -8), pb_portico: O(0, -9.9, 1.2, -2, 5.5), pb_bano_h: O(0, 46.3, -0.5, 46, -5), p1_bano_m: O(1, 47.8, -7.0, 45, -11), pb_vest_sur: O(0, 48.7, 1.3, 50, -6), p1_2111: O(1, 30.4, -0.7, 27.5, -7), p2_2212: O(2, 37.5, -11, 32.5, -3), p2_corredor: O(2, 44.5, 1.1, 25, 0.9), pb_bodega: O(0, 24.9, -7.7, 23.6, -11, 0.9) }); return v;
}
