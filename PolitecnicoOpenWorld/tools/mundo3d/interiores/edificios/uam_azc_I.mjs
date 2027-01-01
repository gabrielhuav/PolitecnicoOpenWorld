// UAM Azcapotzalco, Edificio I: la sala de lectura publicada (16 × 15.1 m, nave alta entre dos alas de estantes, mural al fondo) y un vestíbulo
// con mostrador para llegar desde la calle. x a lo ancho, z del mural (-7.55) a la calle (12.7).
import fs from 'node:fs';
import path from 'node:path';
import { Lienzo, AQUI } from '../lienzo.mjs';
import { Edificio, Cuarto, rect, vano } from '../malla_interior.mjs';
import { MIRA } from '../amueblar.mjs';

export const ficha = JSON.parse(fs.readFileSync(path.join(AQUI, 'fichas/uam_azc_I.json'), 'utf8'));
const D = 9, E = 8.9, X = (x) => x + D, Z = (z) => z + E, R = (x0, z0, x1, z1) => rect(X(x0), Z(z0), X(x1), Z(z1)), ALA = 3.2, NAVE = 6.2;

export function construir() {
  const [u, q] = [ficha.fuente.eje, ficha.fuente.puerta], g = Math.atan2(u[1], u[0]), c = Math.cos(g), s = Math.sin(g), px = X(0), pz = Z(12.7);
  const ed = new Edificio({ id: 'uam_azc_I', campus: 'uam_azc', clave: 'I', nombre: 'Edificio I · Biblioteca', ancho: 18, fondo: 23, giro: g, ox: q[0] - px * c + pz * s, oz: q[1] - px * s - pz * c, notas: ficha.arreglos.map((a) => `${a.que}: ${a.porque}`),
    niveles: [{ ...ficha.niveles[0], y: 0, techo: ALA, entrada: { x: X(0), z: Z(10.6), rumbo: 0 } }] });
  const nave = new Cuarto(ed, 0, { n: 'sala de lectura', tipo: 'biblioteca', letrero: 'Sala de lectura', zona: 'sala', p: R(-4.5, -7.55, 4.5, 7.5), techo: NAVE, muro: 'muro_blanco', piso: 'piso_biblioteca', cielo: 'techo', luzAbiertos: [1, 3], luz: { ambiente: 0.4, kL: 0.95 }, paso: 1.8 });
  const ala = (n, l, x0, x1, ab) => new Cuarto(ed, 0, { n, tipo: 'biblioteca', letrero: l, zona: 'sala', p: R(x0, -7.55, x1, 7.5), muro: 'muro_blanco', piso: 'piso_biblioteca', cielo: 'techo_plafon', abiertos: [ab], paso: 1.8 });
  const izq = ala('acervo poniente', 'Acervo poniente', -8, -4.5, 1), der = ala('acervo oriente', 'Acervo oriente', 4.5, 8, 3);
  const ves = new Cuarto(ed, 0, { n: 'vestibulo', tipo: 'vestibulo', letrero: 'Vestíbulo de la biblioteca', inventado: true, p: R(-8, 7.7, 8, 12.7), muro: 'muro_blanco', piso: 'piso_rojo', cielo: 'techo_plafon', fondo: true });
  const L = nave.orilla(1).l; for (const i of [1, 3]) (nave.huecos[i] ??= []).push([0, 0, L, ALA]);
  // Dintel entre la nave y las alas, visto por debajo, y columnas.
  for (const s of [-1, 1]) for (const z of [-7.35, -3.7, 0, 3.7, 7.3]) nave.columna(X(s * 4.5) - 0.19, Z(z) - 0.19, X(s * 4.5) + 0.19, Z(z) + 0.19, 'muro_escalera', 0, ALA + 0.02);

  // ── Nave: mural, friso, ventanas altas ──
  const C = { celda: 'panel_madera' }, k = (tinte, o = {}) => ({ celda: 'muro_salon_n', tinte, uv: [0.05, 0.05, 0.95, 0.85], ...o });
  nave.pared(0, 4.5, 2.75, 7.9, 5.2, (l) => { // Mural de franjas: marco de madera y planos de color como en la sala real.
    const P = [[7.9, 5.2, 0.04, null], [7.5, 4.9, 0.07, '#c98a2c'], [6.5, 4.35, 0.09, '#8f4a24'], [6.3, 4.15, 0.1, '#d79a3a'], [5.2, 3.85, 0.12, '#24406e'], [4.9, 3.6, 0.13, '#3d79ad'], [4.0, 3.15, 0.15, '#2f5f98'], [3.0, 2.7, 0.17, '#1f3a68']];
    P.forEach(([w, h, z, t], i) => l.placa(0, (i > 3 ? -0.18 : 0) + (i ? 0 : 0), z, w, h, t ? k(t) : { celda: 'madera_n', tinte: '#7a4a2a' }));
    for (const s of [-1, 1]) { l.placa(s * 2.95, -0.3, 0.14, 0.34, 3.5, k('#1f7f84')); l.placa(s * 3.45, -0.75, 0.13, 0.26, 2.5, k('#b0402a')); } l.placa(0, 2.0, 0.14, 5.6, 0.1, k('#8f3a22')); l.placa(0, -2.3, 0.2, 7.4, 0.28, k('#17618a'));
  });
  for (const i of [1, 3]) { const M = L / 2;
    nave.pared(i, M, 3.62, 0, 0, (l) => { l.caja(0, -0.36, 0.06, L, 0.72, 0.12, { ...k('#24597f'), caras: { frente: { uv: [0, 0.1, 1, 0.3] }, abajo: {} } }); for (let j = 0; j < 7; j++) { const x = (j - 3) * 2.05; l.placa(x, 0.02, 0.13, 1.7, 0.42, k(['#2a8d92', '#3f78ad', '#c07a2c'][j % 3])); l.placa(x, j % 2 ? 0.14 : -0.12, 0.14, 1.3, 0.1, k(['#d79a3a', '#b04a2a', '#e6d9bd'][j % 3])); } l.placa(0, 0.4, 0.13, L, 0.06, k('#c98a2c')); l.placa(0, -0.34, 0.13, L, 0.06, k('#c98a2c')); });
    nave.ventana(i, 0.9, L - 0.9, 4.35, 5.75, { modulo: 1.35, celda: 'bloque_vidrio', tinte: '#ffffff', I: 1.1 }); }
  nave.pared(2, 4.5, 3.9, 6.0, 0.9, (l) => { l.placa(0, 0, 0.04, 6.0, 0.9, { celda: 'colgante_uam' }); l.texto('SALA DE LECTURA', 0, 0, 0.055, 0.5, { tinte: '#f6efe0' }); }); nave.cuelga(2, 1.5, 1.7, 0.6, 0.6, 'silencio'); nave.cuelga(2, 7.6, 1.7, 0.6, 0.6, 'no_fumar'); nave.cuelga(2, 4.5, 2.75, 0.6, 0.6, 'reloj', { recorte: true, grueso: 0.02 });
  for (const x of [-2.25, 2.25]) for (const z of [-5.6, -2, 1.6, 5.2]) nave.lampara(X(x), Z(z), { celda: 'luz_gabinete', largo: 1.2, ancho: 1.2, I: 2.1, baja: 0.5, datos: { alcance: 8 } });
  // Mesas de lectura: tres columnas y cuatro filas, dos redondas como en la sala.
  for (const [i, x] of [-2.95, 0, 2.95].entries()) for (const [j, z] of [-4.55, -1.8, 0.95, 3.7].entries()) { const red = (i === 0 && j === 1) || (i === 1 && j === 2); nave.mueble(red ? 'mesa_redonda' : 'mesa_lectura', X(x), Z(z));
    for (const s of [-1, 1]) for (const a of red ? [0] : [-0.5, 0.5]) { const r = s > 0 ? MIRA['-z'] : MIRA['+z'], zs = z + s * (red ? 0.9 : 0.74); nave.mueble('silla_azul', X(x + a), Z(zs), r); if ((i * 5 + j * 3 + s + a * 2 + 9) % 5 === 0) nave.persona(X(x + a), Z(zs), r, 'sentado', 0.46); } }
  // ── Alas de estantes ──
  for (const [c, s] of [[izq, -1], [der, 1]]) { const o = s < 0 ? 3 : 1;
    for (let j = 0; j < 8; j++) c.mueble(j % 2 ? 'estante' : 'estante_b', X(s * 7.05), Z(-6.55 + j * 1.58), 0, { registrable: true }); for (let j = 0; j < 4; j++) c.lampara(X(s * 6.2), Z(-5.7 + j * 3.8), { celda: 'luz_gabinete', largo: 1.15, ancho: 1.15, I: 1.05 });
    c.cuelga(0, 1.75 - s * 0.9, 1.6, 0.66, 0.99, s < 0 ? 'cartel_feria' : 'cartel_ajedrez'); c.cuelga(2, 1.75, 1.55, 1.5, 1.2, s < 0 ? 'tablero_avisos_uam' : 'cuadro_paisaje'); void o; }
  izq.mueble('carrito_libros', X(-5.4), Z(6.6), MIRA['+x']); der.mueble('carrito_libros', X(5.5), Z(-7.1), MIRA['+x']); der.cuelga(2, 3.0, 1.1, 0.5, 0.5, 'gabinete_hidrante', { grueso: 0.18, canto: '#8e1c1c' });
  for (const x of [-3.5, -2.15, 2.15, 3.5]) { nave.mueble('mesa_pc', X(x), Z(6.95), MIRA['-z'], { registrable: true }); nave.mueble('silla', X(x), Z(6.35), MIRA['+z']); } nave.persona(X(-2.15), Z(6.35), MIRA['+z'], 'sentado', 0.46);

  // ── Vestíbulo ──
  vano(ed, 0, X(-0.95), Z(7.5), X(0.95), Z(7.7), { h: 2.4, marco: '#8a8f92' });
  for (const [a, b] of [[-7.5, -1.6], [1.6, 7.5]]) ves.ventana(2, ves.sobre(2, X(b), 0), ves.sobre(2, X(a), 0), 0.9, 2.65, { modulo: 1.48 });
  ves.pared(2, 8, 1.2, 2.3, 2.4, (l) => { l.placa(0, 0, 0.05, 2.2, 2.4, { celda: 'puerta_cristal', L: 0.72, V: 0.9 }); for (const s of [-1, 1]) l.placa(s * 1.14, 0, 0.06, 0.08, 2.4, { celda: 'metal_n', tinte: '#9aa0a3' }); l.placa(0, 1.24, 0.06, 2.36, 0.08, { celda: 'metal_n', tinte: '#9aa0a3' }); }); ves.cuelga(2, 8, 2.78, 0.66, 0.36, 'salida');
  // Mostrador de préstamo, con quien atiende detrás.
  const mx = -5.2, mz = 9.55; ves.pintar.push((l) => l.en(X(mx), 0, Z(mz), MIRA['+z'], () => { for (let j = 0; j < 3; j++) l.quad([-2.1 + j * 1.4, 0, 0.3], [-0.7 + j * 1.4, 0, 0.3], [-0.7 + j * 1.4, 1.02, 0.3], [-2.1 + j * 1.4, 1.02, 0.3], { celda: 'mostrador' }); l.caja(0, 1.02, 0, 4.3, 0.06, 0.72, { celda: 'madera_n', tinte: '#8a5532', uv: [0, 0, 1, 0.15], caras: { arriba: { tinte: '#b87a4a', uv: [0, 0, 1, 0.4] } } }); l.quad([2.1, 0, 0.3], [2.1, 0, -0.3], [2.1, 1.02, -0.3], [2.1, 1.02, 0.3], { celda: 'panel_madera', uv: [0, 0.2, 0.4, 0.8] }); l.quad([-2.1, 0, -0.3], [-2.1, 0, 0.3], [-2.1, 1.02, 0.3], [-2.1, 1.02, -0.3], { celda: 'panel_madera', uv: [0, 0.2, 0.4, 0.8] }); l.quad([2.1, 0, -0.3], [-2.1, 0, -0.3], [-2.1, 1.02, -0.3], [2.1, 1.02, -0.3], { celda: 'panel_madera' });
    l.caja(0.9, 1.1, -0.05, 0.5, 0.34, 0.05, { celda: 'liso_n', tinte: '#26282c', caras: { atras: { celda: 'pantalla', marca: 2, tinte: '#ffffff' } } }); for (const [x, h, t] of [[-1.2, 0.18, '#8b3038'], [-1.15, 0.12, '#2f55a8']]) l.caja(x, 1.08, 0.05, 0.3, h, 0.22, { celda: 'liso_n', tinte: t }); }));
  ves.bloques.push({ x0: X(mx - 2.15), z0: Z(mz - 0.36), x1: X(mx + 2.15), z1: Z(mz + 0.36), alto: 1.1 }); ves.persona(X(mx + 0.9), Z(8.75), MIRA['+z'], 'atiende').persona(X(mx - 0.6), Z(10.5), MIRA['-z'], 'de_pie').persona(X(6.9), Z(11.9), MIRA['-z'], 'sentado', 0.45);
  ves.pared(0, ves.sobre(0, X(mx), 0), 2.35, 3.4, 0.62, (l) => { l.placa(0, 0, 0.04, 3.4, 0.62, { celda: 'colgante_uam' }); l.texto('PRÉSTAMO', 0, 0, 0.055, 0.4, { tinte: '#f6efe0' }); }); ves.pared(0, ves.sobre(0, X(mx), 0), 1.35, 3.6, 1.15, (l) => { l.caja(0, -0.58, 0.14, 3.6, 1.15, 0.28, { celda: 'madera_n', tinte: '#7a4a2a', caras: { frente: { celda: 'libros_lomos', tinte: '#f0f0f0', uv: [0, 0.01, 1, 0.5] } } }); });
  // Lockers para mochilas, del otro lado.
  ves.pared(0, ves.sobre(0, X(5.3), 0), 0.95, 4.2, 1.9, (l) => { for (let i = 0; i < 7; i++) for (let j = 0; j < 2; j++) l.placa((i - 3) * 0.6, -0.475 + j * 0.95, 0.4, 0.6, 0.95, { celda: 'locker', tinte: '#a9d0bf' }); l.caja(0, -0.95, 0.2, 4.2, 1.9, 0.4, { celda: 'metal_n', tinte: '#4f7a68', caras: { frente: null, atras: null } }); }); ves.bloques.push({ x0: X(3.2), z0: Z(7.7), x1: X(7.4), z1: Z(8.1), alto: 1.9 });
  ves.cuelga(0, ves.sobre(0, X(1.7), 0), 1.7, 0.66, 0.99, 'cartel_cine'); ves.cuelga(0, ves.sobre(0, X(-1.7), 0), 1.7, 0.6, 0.6, 'biblioteca'); ves.cuelga(1, 2.5, 1.5, 1.5, 1.2, 'tablero_avisos_uam'); ves.cuelga(1, 4.1, 1.6, 0.66, 0.99, 'cartel_feria'); ves.cuelga(3, 1.2, 1.55, 1.0, 1.0, 'directorio_uam'); ves.cuelga(3, 3.2, 1.55, 1.5, 1.5, 'vitrina', { grueso: 0.25 });
  ves.mueble('banca', X(6.8), Z(12.2), MIRA['-z']).mueble('banca', X(4.6), Z(12.2), MIRA['-z']).mueble('maceta', X(7.5), Z(8.7)).mueble('maceta', X(-7.5), Z(12.2)).mueble('maceta', X(2.0), Z(12.2)).mueble('garrafon', X(-1.9), Z(8.0), MIRA['+z']).mueble('bote', X(7.7), Z(10.0));
  for (const x of [-5.4, -1.8, 1.8, 5.4]) for (const z of [9.1, 11.5]) ves.lampara(X(x), Z(z), { celda: 'luz_gabinete', largo: 1.1, ancho: 1.1, I: 0.9 });
  ed.puertas.push({ id: 'calle', nivel: 0, x: X(0), z: Z(12.6), rumbo: 0, ancho: 2.0, nombre: 'Salida a la plaza COSEI', llegada: { x: X(0), z: Z(11.3), rumbo: 0 } }); ves.fondo = false;
  return ed;
}

export function VISTAS() {
  const O = (x, z, ax, az, ay = 1.4, oy = 1.6, fov = 70) => ({ nivel: 0, ojo: [X(x), oy, Z(z)], a: [X(ax), ay, Z(az)], fov });
  return { planta: { planta: 0, ojo: [X(0), 50, Z(2.6)], a: [X(0), 0, Z(2.5)], fov: 27 }, entrada: O(0.3, 12.2, -2.5, 8), mostrador: O(1.5, 11.8, -5, 9.3, 1.1), lockers: O(-2.5, 11.9, 5, 8, 1.1), sala: O(0.6, 7.2, -0.2, -5, 2.0), desde_mural: O(-1.4, -6.7, 1.5, 5, 1.8), lado: O(3.9, -6.5, -4.5, 1, 2.0), estantes: O(-5.1, 4.6, -7, -4, 1.2), pasillo_estantes: O(-5.6, -0.9, -8, -0.9, 1.2) };
}
