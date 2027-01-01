// Lo que llevan adentro los cuartos que se repiten: salones, baños, vestíbulos. Trabaja sobre un Cuarto de malla_interior.mjs.
const PI = Math.PI, MIRA = { '+x': PI / 2, '-x': -PI / 2, '+z': PI, '-z': 0 };
const TABLEROS = ['pizarron_verde', 'pizarron_blanco', 'pizarron_verde_borrado', 'pizarron_circuito'], CARTELES = ['cartel_mapa', 'cartel_elementos'], AVISOS = ['cartel_luz', 'cartel_alimentos'];

/**
 * Salón rectangular: orilla 0 = ventanas (z0), 1 = x1, 2 = pasillo (z1), 3 = x0. [lado] = 'min' si el pizarrón va en x0 y 'max' si va en x1.
 * Los alumnos miran al pizarrón y la ventana les queda de lado. [k] varía lo que cambia de un salón a otro.
 */
export function salon(c, { lado = 'min', k = 0, zMin = c.z0, sinFondo = false } = {}) {
  const s = lado === 'min' ? 1 : -1, xp = lado === 'min' ? c.x0 : c.x1, op = lado === 'min' ? 3 : 1, of = lado === 'min' ? 1 : 3, W = c.x1 - c.x0, D = c.z1 - zMin, zm = (zMin + c.z1) / 2;
  c.muros = { 1: 'muro_salon', 3: 'muro_salon', [of]: k % 2 ? 'muro_salon_usado' : 'muro_salon_contactos', ...c.muros };
  const en = (o, z) => c.sobre(o, o === 3 ? c.x0 : c.x1, z);
  // Frente: pizarrón grande al centro, otro al lado, reloj arriba.
  c.cuelga(op, en(op, zm - 0.9), 1.62, 3.3, 1.4, TABLEROS[k % 4], { grueso: 0.05, canto: '#7d6a50' });
  c.cuelga(op, en(op, zm + 2.15), 1.62, 2.2, 1.1, TABLEROS[(k + 1) % 4], { grueso: 0.05, canto: '#9a9a96' });
  c.cuelga(op, en(op, zm + 0.9), 2.66, 0.36, 0.36, 'reloj', { recorte: true, grueso: 0.02 });
  c.cuelga(op, en(op, zMin + 1.1), 1.75, 0.62, 0.93, AVISOS[k % 2]);
  // Tarima baja pintada no: el piso es plano y así nadie se atora.
  c.mueble('escritorio', xp + s * 1.35, zm - 2.6, s > 0 ? MIRA['+x'] : MIRA['-x']); c.mueble('silla', xp + s * 0.62, zm - 2.6, s > 0 ? MIRA['+x'] : MIRA['-x']); c.mueble('bote', xp + s * 0.3, c.z1 - 2.7);
  // Fondo del salón: corcho, mapa y cartel.
  c.cuelga(of, en(of, zm + 1.6), 1.65, 1.5, 1.2, 'tablero_avisos', { canto: '#6b4a2c' }); if (!sinFondo) c.cuelga(of, en(of, zm - 1.6), 1.7, 1.8, 1.05, CARTELES[k % 2], { canto: '#c8bda2' }); c.cuelga(of, en(of, zm - 3.6), 1.65, 0.6, 0.9, ['cartel_feria', 'cartel_ajedrez', 'cartel_cine'][k % 3]);
  // Mesas de dos con su banca: tres bloques de dos mesas y pasillos de 0.95 entre ellos.
  const filas = Math.floor((W - 3.1 - 0.75) / 1.13) + 1, mesas = [], mira = s > 0 ? MIRA['-x'] : MIRA['+x'], ancho = 1.2, bloque = 2 * ancho, hueco = Math.min(1.1, (D - 1.3 - 3 * bloque) / 3); let z = zMin + 0.75;
  for (let b = 0; b < 3; b++) { for (let q = 0; q < 2; q++) mesas.push(z + ancho * (q + 0.5)); z += bloque + hueco; }
  for (let f = 0; f < filas; f++) for (const [q, zz] of mesas.entries()) { if (sinFondo && f === filas - 1 && (q === 2 || q === 3)) continue; // ahí da una puerta
    const x = xp + s * (3.1 + f * 1.13); c.mueble('mesa_banca', x, zz, mira); if ((f * 7 + q * 5 + k * 3) % 11 === 0) c.persona(x + s * 0.42, zz + 0.3, mira, 'sentado', 0.45); }
  // Techo: trabes, tubos en dos filas y ventiladores.
  const n = D > 9 ? 4 : 3; for (let i = 0; i < n; i++) for (const t of [0.27, 0.73]) c.lampara(c.x0 + W * t, zMin + D * (i + 0.5) / n, { eje: 'z', ancho: 0.4, I: 0.95 });
  for (const t of [0.25, 0.75]) c.ventilador(c.x0 + W / 2, zMin + D * t); for (const t of [0.5]) c.trabe(c.x0, zMin + D * t - 0.14, c.x1, zMin + D * t + 0.14, 0.32);
  // Ventanas corridas al fondo.
  c.ventana(0, 0.45, c.orilla(0).l - 0.45, 1.05, 2.72, { modulo: 1.7 });
  c.persona(xp + s * 1.5, zm + 0.3, s > 0 ? MIRA['+x'] : MIRA['-x'], 'atiende'); return c;
}

/** Baño: muros de mosaico, lavabos con espejo en la orilla [ol] y mamparas al fondo (z0). */
export function bano(c, { mujeres = false, lavabos = 3, oe = 1 } = {}) {
  Object.assign(c, { muro: 'muro_bano', piso: 'piso_bano', cielo: 'techo_plafon', tipo: 'bano', paso: 1.3 }); const W = c.x1 - c.x0;
  // Mamparas: cabinas de 0.9 contra z0.
  const n = Math.floor(W / 0.92), w = W / n, zf = c.z0 + 1.35, gris = mujeres ? '#a9808c' : '#7f95a3', y = c.y;
  c.pintar.push((l) => {
    for (let k = 1; k < n; k++) l.caja(c.x0 + k * w, y + 0.15, c.z0 + 0.675, 0.035, 1.75, 1.35, { celda: 'liso_n', tinte: gris });
    for (let k = 0; k < n; k++) { const x = c.x0 + (k + 0.5) * w; l.caja(x, y + 0.15, zf, w - 0.1, 1.75, 0.035, { celda: 'puerta_lamina_n', tinte: gris, uv: [0.02, 0.02, 0.98, 0.84], caras: { atras: { uv: [0.1, 0.1, 0.5, 0.5] }, arriba: { celda: 'liso_n' } } });
      l.caja(x, y, c.z0 + 0.4, 0.36, 0.4, 0.5, { celda: 'liso_n', tinte: '#f2f2ee' }); l.caja(x, y + 0.4, c.z0 + 0.12, 0.4, 0.36, 0.18, { celda: 'liso_n', tinte: '#f2f2ee' }); }
  }); c.bloques.push({ x0: c.x0, z0: c.z0, x1: c.x1, z1: zf + 0.03, alto: 1.9 });
  // Barra de lavabos con espejo.
  const o = c.orilla(oe), L = lavabos * 0.8, s0 = c.sobre(oe, oe === 1 ? c.x1 : c.x0, zf + 0.9 + L / 2), x = oe === 1 ? c.x1 : c.x0, sx = oe === 1 ? -1 : 1, za = zf + 0.9;
  c.pared(oe, s0, 0.45, L, 0.9, (l) => { l.caja(0, 0.3, 0.27, L, 0.1, 0.54, { celda: 'concreto_n', tinte: '#dfe2dc', caras: { abajo: {} } }); l.caja(0, -0.1, 0.46, L, 0.4, 0.05, { celda: 'piso_bano_n', tinte: '#8fae9c', uv: [0, 0, 1, 0.35] });
    for (let k = 0; k < lavabos; k++) { const q = (k + 0.5 - lavabos / 2) * 0.8; l.placa(q, 1.02, 0.02, 0.62, 0.78, { celda: 'espejo', tinte: '#dfeef2', L: 0.95, V: 0.25 }); l.caja(q, 0.4, 0.27, 0.46, 0.07, 0.36, { celda: 'liso_n', tinte: '#fbfbf8', caras: { arriba: { tinte: '#b9c4c6' } } }); l.caja(q, 0.47, 0.1, 0.05, 0.14, 0.05, { celda: 'metal_n', tinte: '#d5dadd' }); } });
  c.bloques.push({ x0: Math.min(x, x + sx * 0.54), x1: Math.max(x, x + sx * 0.54), z0: za, z1: za + L, alto: 0.85 });
  if (!mujeres) { // Mingitorios en la pared de enfrente.
    const od = oe === 1 ? 3 : 1, xd = oe === 1 ? c.x0 : c.x1; for (let k = 0; k < 3; k++) c.pared(od, c.sobre(od, xd, za + 0.3 + k * 0.75), 0.75, 0.4, 0.7, (l) => { l.caja(0, -0.3, 0.14, 0.36, 0.62, 0.28, { celda: 'liso_n', tinte: '#f4f4f0', caras: { frente: { tinte: '#dfe3e2' } } }); l.caja(0, 0.36, 0.05, 0.06, 0.16, 0.06, { celda: 'metal_n', tinte: '#cfd5d8' }); });
    c.bloques.push({ x0: Math.min(xd, xd - sx * 0.28), x1: Math.max(xd, xd - sx * 0.28), z0: za + 0.1, z1: za + 2.0, alto: 1.1 });
  }
  c.lampara((c.x0 + c.x1) / 2, zf + 0.9 + L / 2, { I: 1.25 }); c.lampara((c.x0 + c.x1) / 2, c.z0 + 1.0, { I: 0.85 }); return c;
}
export { MIRA };
