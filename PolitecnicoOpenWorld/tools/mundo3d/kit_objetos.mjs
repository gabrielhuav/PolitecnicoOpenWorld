// Objetos de calle, azotea y plaza del kit 3D estilo PS1, más los recogibles. Base en y = 0, frente = +z, metros.
// En el juego los puestos atienden hacia la banqueta: su espalda da a la calle y por eso también va vestida.
// El juego redondea estas mallas al centímetro: calcomanías a 2 cm de la pared y nada más delgado que 2 cm.
import { CAPA, W, luzCara, norma, resta, cruz } from './p3d.mjs';
import { Pieza, luzMovil } from './kit_vehiculos.mjs';

/** Sol del horneado a medias: los objetos se colocan con cualquier giro y la espalda no debe quedar negra. */
const luzObjeto = (n) => 0.5 * luzCara(n) + 0.5 * luzMovil(n);
const nueva = (angulo = 50) => new Pieza(0.004, { luz: luzObjeto, angulo });
const REC = { capa: CAPA.RECORTE }, VIENTO = { capa: CAPA.RECORTE, w: W.VAIVEN }, LUZ = { capa: CAPA.LUZ, w: W.ENCENDIDO, sombra: 1, celda: 'halo' }, PRENDE = { w: W.ENCENDIDO, sombra: 1 };
const CLARO = [255, 255, 255], FIERRO = [72, 80, 80], GALV = [170, 175, 177], CONC = [206, 201, 190], CAL = [240, 238, 228], NEG = [38, 38, 41], ROJO = [204, 42, 36], AMAR = [246, 190, 44], BLANCO = [240, 238, 230], ROSA = [232, 62, 140], MADERA = [142, 94, 54], NARANJA = [240, 112, 32], BARRO = [122, 76, 54];
const cerrar = (P, datos = {}) => ({ malla: P.fin(), datos });

/** Cartel plano que mira a +z (s = 1) o a -z (s = -1), con su base en y. */
const cartel = (P, s, x, y, z, an, al, celda, uv, o = {}) => P.quad([x - s * an / 2, y, z], [x + s * an / 2, y, z], [x + s * an / 2, y + al, z], [x - s * an / 2, y + al, z], { celda, uv, color: CLARO, sombra: 0.94, ...o });
/** Rectángulo plano mirando arriba. */
const piso = (P, x, y, z, sx, sz, o) => P.quad([x - sx / 2, y, z + sz / 2], [x + sx / 2, y, z + sz / 2], [x + sx / 2, y, z - sz / 2], [x - sx / 2, y, z - sz / 2], o);
/** Tarjeta vertical girada `yaw` grados; en la capa de recorte se ve por los dos lados. */
const carta = (P, x, y, z, an, al, yaw, o) => P.con({ x, y, z, yaw }, () => P.quad([-an / 2, 0, 0], [an / 2, 0, 0], [an / 2, al, 0], [-an / 2, al, 0], o));
/** Cuatro patas de tubo. */
function patas(P, x, z, sx, sz, alto, r, o) { for (const [i, k] of [[-1, -1], [1, -1], [1, 1], [-1, 1]]) P.tubo([x + i * sx / 2, 0, z + k * sz / 2], [x + i * sx / 2, alto, z + k * sz / 2], r, 3, o); }
/** Varilla delgada: dos tiras cruzadas en recorte (4 triángulos), se ve desde cualquier lado. */
function vara(P, a, b, r, o) {
  const d = norma(resta(b, a)), e = norma(cruz(d, Math.abs(d[1]) > 0.9 ? [1, 0, 0] : [0, 1, 0])), f = cruz(e, d), m = (p, q, s) => p.map((x, i) => x + q[i] * r * s);
  for (const q of [e, f]) P.quad(m(a, q, -1), m(b, q, -1), m(b, q, 1), m(a, q, 1), { ...REC, ...o });
}
/** Una tabla acostada (k = 0..7): la veta de la celda va vertical, aquí corre a lo largo y se salta las juntas con clavos. */
const SIN_JUNTA = [[0.16, 1], [0.44, 1], [0, 0.65], [0, 0.94], [0.32, 1], [0, 0.52], [0, 0.81], [0.18, 1]];
const tabla = (k) => { const a = k / 8 + 0.014, b = (k + 1) / 8 - 0.014, [c, d] = SIN_JUNTA[k]; return [[b, d], [b, c], [a, c], [a, d]]; };
/** Sombrilla de gajos con caída y fondo cerrado. Va sólida: de lejos el juego apaga lo sólido de los adornos, no el recorte, y quedaría flotando. */
function carpa(P, x, y, z, r, alto, n, colores, caida = 0) {
  const A = (i, h) => { const t = ((i + 0.5) / n) * 2 * Math.PI; return [x + Math.sin(t) * r, h, z + Math.cos(t) * r]; };
  for (let i = 0; i < n; i++) {
    const o = { color: colores[i % colores.length] };
    P.cara([A(i, y), A(i + 1, y), [x, y + alto, z]], o);
    if (caida) P.quad(A(i, y - caida), A(i + 1, y - caida), A(i + 1, y), A(i, y), { ...o, ao: 0.9 });
  }
  P.cara(Array.from({ length: n }, (_, i) => A(n - i, y - caida)), { color: colores[0], sombra: 0.5 });
}
/**
 * Domo de follaje: visto de lado su cara cercana tapa a la lejana y no queda la raya de una tarjeta acostada.
 * `parches` = triángulos de pura hoja en la celda [izq, der, punta] que se turnan entre los gajos.
 */
function domo(P, x, y, r, alto, celda, parches, sombra = 1, giro = 0, n = 8) {
  const A = (i, q) => { const t = ((i + giro) / n) * 2 * Math.PI; return [x + Math.sin(t) * q, y, Math.cos(t) * q]; };
  for (let i = 0; i < n; i++) P.cara([A(i, r), A(i + 1, r), [x, y + alto, 0]], { ...VIENTO, celda, sombra, uv: parches[i % parches.length], ao: [0.84, 0.84, 1.06] });
}
/** Hoja limpia, sin tronco ni ramas, de cada celda de vegetación. */
const parche = (a, b, v, u, w) => [[a, v], [b, v], [u, w]];
const HOJA = {
  fresno: [parche(0.02, 0.37, 0.76, 0.22, 0.32), parche(0.57, 0.92, 0.73, 0.74, 0.28)], jacaranda: [parche(0.62, 0.97, 0.8, 0.8, 0.28), parche(0.97, 0.62, 0.8, 0.78, 0.24)],
  // El abanico de la izquierda, al derecho y al revés: las hojas empatan de gajo en gajo y desde arriba queda una estrella.
  palmera: [[0.09, 0.42], [0.42, 0.09]].map(([a, b]) => [[0.12, a], [0.12, b], [0.5, 0.25]]),
  eucalipto: [parche(0.26, 0.46, 0.5, 0.4, 0.07), parche(0.46, 0.26, 0.5, 0.36, 0.08)], colorin: [parche(0.05, 0.38, 0.54, 0.25, 0.14), parche(0.6, 0.95, 0.66, 0.72, 0.14)], pirul: [parche(0.04, 0.36, 0.73, 0.26, 0.2), parche(0.62, 0.96, 0.8, 0.74, 0.2)],
  arbusto: [parche(0.04, 0.44, 0.86, 0.27, 0.26), parche(0.56, 0.95, 0.86, 0.72, 0.24)], bugambilia: [parche(0.08, 0.44, 0.66, 0.3, 0.12), parche(0.56, 0.92, 0.66, 0.7, 0.12)],
};
/** Resplandor nocturno: un cuadro de la celda `halo`; el juego lo suma pesado por el alfa de la textura. */
const halo = (P, x, y, z, r, yaw = 0, fuerza = 1) => P.con({ x, y, z, yaw }, () => P.quad([-r, -r, 0], [r, -r, 0], [r, r, 0], [-r, r, 0], { ...LUZ, uv: [0, 0, 1, 1], ao: fuerza }));
/** Señal en poste: lámina y reverso gris en el mismo plano (sin rendija); `ocho` la recorta en octágono. */
function letrero(P, celda, an, al, y, { uv = [0, 0, 1, 1], ocho = false } = {}) {
  P.cilindro(0, 0, 0, 0.035, 0.035, y + al - 0.03, 5, { color: GALV });
  const k = ocho ? 0.293 : 0, pts = ocho ? [[k, 0], [1 - k, 0], [1, k], [1, 1 - k], [1 - k, 1], [k, 1], [0, 1 - k], [0, k]] : [[0, 0], [1, 0], [1, 1], [0, 1]], Q = (z) => pts.map(([a, b]) => [(a - 0.5) * an, y + b * al, z]);
  P.cara(Q(0.05), { celda, color: CLARO, sombra: 0.96, uv: pts.map(([a, b]) => [uv[0] + (uv[2] - uv[0]) * a, uv[3] + (uv[1] - uv[3]) * b]) }); P.cara(Q(0.05).reverse(), { color: [142, 146, 146], sombra: 0.8 });
}
/** Costado de llanta: anillo de hule y fondo negro a ras, sin huecos por donde se vea la calle. */
function costado(P, x, y, z, r, hondo, n, giro = 0) {
  const A = (i, q, h) => { const t = ((i + giro) / n) * 2 * Math.PI; return [x + Math.sin(t) * q, y + h, z + Math.cos(t) * q]; };
  for (let i = 0; i < n; i++) P.quad(A(i, r, 0), A(i + 1, r, 0), A(i + 1, r * 0.58, -hondo), A(i, r * 0.58, -hondo), { color: [74, 74, 78] });
  P.cara(Array.from({ length: n }, (_, i) => A(i, r * 0.58, -hondo)), { color: [18, 18, 20], sombra: 0.8 });
}
/** Rueda de bicicleta en el plano x-y local: aro en recorte y los rayos cruzados salen de la celda `malla`; se ve por los dos lados. */
function aroBici(P, x, y, z, r, n = 8) {
  const A = (i, q) => { const t = ((i + 0.5) / n) * 2 * Math.PI; return [x + Math.cos(t) * q, y + Math.sin(t) * q, z]; }, o = { ...REC, color: [44, 44, 47], sombra: 0.85 };
  for (let i = 0; i < n; i++) P.quad(A(i, r), A(i + 1, r), A(i + 1, r - 0.055), A(i, r - 0.055), o);
  P.disco(x, y, z, r - 0.05, n, 'z', { ...REC, celda: 'malla', color: CLARO, sombra: 1, giro: 0.5, uvc: [0.5, 0.5, 0.15] });
}
/** Rueda chica de carrito (s = 1 mira a +z, -1 a -z). `doble`: también se ve por dentro, debajo del carrito. */
const rueda = (P, x, y, z, r, s, n = 8, doble = false) => P.disco(x, y, z, r, n, 'z', { celda: 'llanta', sombra: 0.95, giro: 0.5, voltear: s < 0, dobleCara: doble });

/** Árbol: tronco de cinco caras encalado abajo, copa en tarjetas cruzadas y un domo que la llena vista desde arriba. */
function arbol(c) {
  const P = nueva(), t = c.tronco, h = c.fork, cal = t.cal === false ? 0 : Math.min(1.1, h * 0.46), dx = t.dx ?? 0, n = 5, k = c.cartas ?? 3;
  const A = (i, r, x, y) => { const q = (i / n) * 2 * Math.PI; return [x + Math.sin(q) * r, y, Math.cos(q) * r]; }, rc = t.r + (t.r2 - t.r) * (cal / h), xc = dx * (cal / h);
  for (let i = 0; i < n; i++) { if (cal) P.quad(A(i, t.r * 1.12, 0, 0), A(i + 1, t.r * 1.12, 0, 0), A(i + 1, rc, xc, cal), A(i, rc, xc, cal), { color: CAL }); P.quad(A(i, rc, xc, cal), A(i + 1, rc, xc, cal), A(i + 1, t.r2, dx, h), A(i, t.r2, dx, h), { color: t.color }); }
  // `falda` = [x, alto] recorta las esquinas de abajo de cada tarjeta: enteras cuelgan como patas de hojas alrededor del tronco.
  const [u0, v0, u1, v1] = c.uv, { y0, y1, ancho: an, falda } = c, F = [...(!falda ? [[-0.5, 0], [0.5, 0]] : falda[0] ? [[-0.5, falda[1]], [-falda[0], 0], [falda[0], 0], [0.5, falda[1]]] : [[-0.5, falda[1]], [0, 0], [0.5, falda[1]]]), [0.5, 1], [-0.5, 1]];
  for (let i = 0; i < k; i++) P.con({ x: dx, yaw: (180 / k) * i + 15 }, () => P.cara(F.map(([a, b]) => [a * an, y0 + b * (y1 - y0), 0]), { ...VIENTO, celda: c.celda, uv: F.map(([a, b]) => [u0 + (u1 - u0) * (i % 2 ? 0.5 - a : 0.5 + a), v1 + (v0 - v1) * b]), sombra: 1, ao: F.map(([, b]) => 0.76 + 0.28 * b) }));
  for (const [y, r, alto, s, giro = 0] of c.domos) domo(P, dx, y, r, alto, c.celda, HOJA[c.celda], s, giro);
  return cerrar(P, { copa: +(an / 2).toFixed(2) });
}
/** Mata baja: tarjetas cruzadas. */
function mata(celda, an, al, n, { uv = [0, 0, 1, 1], quieta, extra } = {}) {
  const P = nueva(), o = quieta ? REC : VIENTO; for (let k = 0; k < n; k++) carta(P, 0, 0, 0, an, al, (180 / n) * k + 20, { ...o, celda, sombra: 1, ao: [0.8, 0.8, 1.02, 1.02], uv: k % 2 ? [uv[2], uv[1], uv[0], uv[3]] : uv });
  extra?.(P); return cerrar(P);
}

export const OBJETOS = {
  // ── Postes, señales y mobiliario ───────────────────────────────────────────
  poste_luz() {
    // Hay uno cada veinte metros de calle: lleva lo justo para la silueta de cobra.
    const P = nueva(), c = { color: [92, 104, 100] }, k = { color: [124, 134, 130] };
    P.caja(0, 0, 0, 0.27, 0.7, 0.27, { color: [80, 90, 86] }); P.cilindro(0, 0.7, 0, 0.09, 0.055, 5.74, 5, { ...c, tapa: false });
    P.tubo([0, 6.4, 0], [0, 6.94, 0.5], 0.055, 3, c); P.tubo([0, 6.94, 0.5], [0, 7.04, 1.36], 0.05, 3, c);
    // Cabeza: carcasa que se ensancha al frente y vidrio por abajo, que de noche brilla solo.
    const [a, b, d, e] = [[0.08, 6.97, 1.28], [0.17, 6.93, 2.14], [0.12, 7.04, 2.14], [0.06, 7.1, 1.28]], q = ([x, y, z]) => [-x, y, z];
    P.espejo(() => P.quad(b, a, e, d, k)); P.quad(q(d), d, e, q(e), k); P.quad(q(b), b, d, q(d), k); P.quad(q(a), a, b, q(b), { ...PRENDE, color: [255, 238, 190] });
    // De noche: resplandor en la lámpara y un cono tenue de luz hasta el piso.
    halo(P, 0, 6.9, 1.72, 1.3); halo(P, 0, 6.9, 1.72, 1.3, 90);
    const n = 5, A = (i, r, y, f) => { const t = (i / n) * 2 * Math.PI; return [Math.sin(t) * r, y, 1.72 + Math.cos(t) * r, f]; }; for (let i = 0; i < n; i++) P.quad(A(i, 2.4, 0.1, 0), A(i + 1, 2.4, 0.1, 0), A(i + 1, 0.16, 6.86, 0.13), A(i, 0.16, 6.86, 0.13), { ...LUZ, uv: [0.5, 0.5, 0.5, 0.5] });
    return cerrar(P, { luz: [0, 6.9, 1.72], radioLuz: 9 });
  },
  poste_cables() {
    // Los cables del juego corren a lo largo de x y tocan el poste a 8.18, 7.78 y 6.48 m: ahí van los carretes y la grapa.
    const P = nueva(), p = { color: [140, 82, 56] };
    P.cilindro(0, 0, 0, 0.18, 0.1, 9, 5, { celda: 'muro_blanco', color: [206, 204, 194], uv: [0, 0, 0.5, 1], tapa: { celda: 'liso', color: [180, 176, 164] } });
    P.tubo([0, 8.58, -0.96], [0, 8.58, 0.96], 0.08, 3, { color: MADERA, puntas: true }); for (const s of [-1, 1]) P.quad([0, 8.02, s * 0.06], [0, 8.1, s * 0.06], [0, 8.56, s * 0.62], [0, 8.48, s * 0.62], { ...REC, color: FIERRO });
    for (const [y, z] of [[8.62, -0.84], [8.62, 0.84], [9, 0]]) P.cilindro(0, y, z, 0.075, 0, 0.24, 3, p);
    for (const y of [8.18, 7.78]) vara(P, [-0.22, y, 0], [0.22, y, 0], 0.05, p); vara(P, [-0.21, 6.48, 0], [0.21, 6.48, 0], 0.07, { color: NEG });
    P.cilindro(0, 6.72, 0.47, 0.27, 0.27, 0.82, 6, { celda: 'transformador', color: CLARO, giro: -1.5, base: { color: [104, 108, 106] }, tapa: { celda: 'liso', color: [158, 162, 158] } }); P.caja(0, 7.02, 0.16, 0.1, 0.3, 0.14, { color: [70, 74, 76], caras: { frente: null, atras: null, arriba: null } });
    for (const x of [-0.12, 0.12]) { P.cilindro(x, 7.54, 0.47, 0.055, 0, 0.24, 3, p); P.quad([x - 0.012, 7.72, 0.47], [x + 0.012, 7.72, 0.47], [0.012, 8.8, x > 0 ? 0.84 : 0], [-0.012, 8.8, x > 0 ? 0.84 : 0], { ...REC, color: NEG }); }
    // El rollo de cable que siempre queda colgando y los carteles pegados con engrudo.
    P.con({ x: 0.2, y: 5.6, yaw: 90 }, () => { const n = 5, A = (i, r) => { const t = (i / n) * 2 * Math.PI; return [Math.cos(t) * r, Math.sin(t) * r * 1.15, 0]; }; for (let i = 0; i < n; i++) P.quad(A(i, 0.27), A(i + 1, 0.27), A(i + 1, 0.18), A(i, 0.18), { ...REC, color: NEG }); });
    cartel(P, 1, 0, 1.45, 0.19, 0.3, 0.4, 'anuncio_sonidero'); cartel(P, -1, 0, 1.5, -0.19, 0.3, 0.38, 'se_renta');
    return cerrar(P, { ganchos: [[0, 8.18, 0], [0, 7.78, 0], [0, 6.48, 0]] });
  },
  semaforo() {
    // Va en la banqueta derecha de quien llega: el brazo sale hacia -x, sobre los carriles.
    const P = nueva(), v = { color: [104, 112, 66] }, n = { color: [38, 40, 38] };
    // El juego no lo anima: queda en verde (los coches pasan) y las otras dos luces apagadas. 0 = rojo, 1 = ámbar, 2 = verde.
    const PRENDIDA = 2, corte = [0, 0.335, 0.665, 1], brillo = [[255, 70, 50], [255, 190, 60], [90, 255, 130]][PRENDIDA];
    const cabeza = (x, y, z) => {
      P.caja(x, y, z, 0.42, 1.08, 0.2, { ...n, caras: { frente: null, abajo: {} } });
      for (let i = 0; i < 3; i++) { const a = corte[i], b = corte[i + 1]; cartel(P, 1, x, y + 1.08 * (1 - b), z + 0.1, 0.42, 1.08 * (b - a), 'semaforo', [0.23, a, 0.77, b], i === PRENDIDA ? PRENDE : { color: [104, 98, 96] }); }
      P.con({ x, y: y + 1.08 * (1 - (PRENDIDA + 0.5) / 3), z: z + 0.34 }, () => P.quad([-0.5, -0.5, 0], [0.5, -0.5, 0], [0.5, 0.5, 0], [-0.5, 0.5, 0], { ...LUZ, uv: [0, 0, 1, 1], color: brillo, ao: 0.7 }));
      for (const t of [0.01, 0.335, 0.665]) { const a = y + 1.08 * (1 - t) - 0.01, f = z + 0.1; P.quad([x - 0.13, a - 0.06, f + 0.2], [x + 0.13, a - 0.06, f + 0.2], [x + 0.18, a, f], [x - 0.18, a, f], { ...n, dobleCara: true }); }
    };
    P.caja(0, 0, 0, 0.4, 0.14, 0.4, { color: CONC }); P.cilindro(0, 0.14, 0, 0.1, 0.075, 5.6, 6, v); P.tubo([0, 5.3, 0], [-3.1, 5.78, 0], 0.06, 4, { ...v, puntas: true }); P.tubo([0, 4.6, 0], [-1.0, 5.42, 0], 0.035, 3, v);
    // Placa de contraste con orilla amarilla detrás de la cabeza del brazo.
    cartel(P, 1, -2.72, 4.36, 0.068, 0.8, 1.42, 'liso', undefined, { color: AMAR }); cartel(P, 1, -2.72, 4.42, 0.092, 0.68, 1.3, 'liso', undefined, n); cartel(P, -1, -2.72, 4.36, 0.05, 0.8, 1.42, 'liso', undefined, { color: [84, 86, 82] });
    cabeza(-2.72, 4.53, 0.17); cabeza(0, 2.7, 0.22);
    return cerrar(P);
  },
  senal_alto() { const P = nueva(); letrero(P, 'alto', 0.76, 0.76, 1.95, { ocho: true }); return cerrar(P); },
  senal_no_estacionar() { const P = nueva(); letrero(P, 'no_estacionar', 0.56, 0.62, 1.95, { uv: [0.04, 0.02, 0.96, 0.98] }); return cerrar(P); },
  senal_flecha() { const P = nueva(); letrero(P, 'flecha', 0.96, 0.42, 2.0, { uv: [0, 0.29, 1, 0.71] }); return cerrar(P); },
  placa_calle() {
    // Dos placas cruzadas en la punta del poste, legibles por los dos lados.
    const P = nueva(); P.cilindro(0, 0, 0, 0.04, 0.04, 2.02, 5, { color: [62, 76, 70] }); P.cilindro(0, 2.94, 0, 0.04, 0, 0.08, 4, { color: [62, 76, 70] });
    for (const [yaw, y] of [[0, 2.48], [90, 2.0]]) P.con({ yaw }, () => { cartel(P, 1, 0, y, 0, 0.66, 0.46, 'placa_calle'); cartel(P, -1, 0, y, 0, 0.66, 0.46, 'placa_calle'); });
    return cerrar(P);
  },
  parabus() {
    // Se ve igual de bien por delante que por detrás: el anuncio va en la cabecera, de canto a la calle.
    const P = nueva(), m = { color: [66, 82, 78] }, z = -0.55;
    for (const x of [-1.9, 0, 1.9]) P.caja(x, 0, z, 0.09, 2.42, 0.09, { ...m, caras: { arriba: null } });
    const T = [[-0.72, 2.42], [-0.35, 2.58], [0.3, 2.62], [0.85, 2.5]]; for (let i = 0; i < 3; i++) P.quad([-2.1, T[i + 1][1], T[i + 1][0]], [2.1, T[i + 1][1], T[i + 1][0]], [2.1, T[i][1], T[i][0]], [-2.1, T[i][1], T[i][0]], { color: [96, 128, 116] });
    P.quad([-2.1, 2.36, -0.72], [2.1, 2.36, -0.72], [2.1, 2.42, 0.85], [-2.1, 2.42, 0.85], { color: [150, 152, 146] }); P.espejo(() => P.cara([[2.1, 2.42, 0.85], [2.1, 2.36, -0.72], [2.1, 2.42, -0.72], [2.1, 2.58, -0.35], [2.1, 2.62, 0.3], [2.1, 2.5, 0.85]], m));
    P.quad([-2.1, 2.4, 0.85], [2.1, 2.4, 0.85], [2.1, 2.5, 0.85], [-2.1, 2.5, 0.85], { color: AMAR, sombra: 0.9 }); P.quad([2.1, 2.34, -0.72], [-2.1, 2.34, -0.72], [-2.1, 2.42, -0.72], [2.1, 2.42, -0.72], { color: AMAR, sombra: 0.85 });
    for (const x of [-0.95, 0.95]) for (const s of [1, -1]) cartel(P, s, x, 0.5, z + s * 0.02, 1.8, 1.55, 'vidrio_auto', [0, 0.02, 1, 0.98], { color: [250, 255, 255] });
    P.caja(-0.45, 0.42, -0.26, 2.5, 0.06, 0.38, { celda: 'madera', color: CLARO, uv: tabla(2), caras: { arriba: { uv: [[0.36, 1], [0.36, 0], [0.13, 0], [0.13, 1]] } } }); for (const x of [-1.4, 0.5]) P.caja(x, 0, -0.26, 0.07, 0.42, 0.3, { ...m, caras: { arriba: null } });
    P.caja(1.96, 0.24, 0.06, 0.12, 1.86, 1.2, { ...m, caras: { der: { celda: 'parabus', color: CLARO, ...PRENDE }, izq: { celda: 'cartel_lucha', color: CLARO, ...PRENDE } } });
    // Placa azul con el dibujo de un camión.
    P.cilindro(-1.9, 2.42, z, 0.03, 0.03, 0.3, 3, { ...m, tapa: false }); for (const s of [1, -1]) { cartel(P, s, -1.9, 2.72, z + s * 0.02, 0.5, 0.5, 'liso', undefined, { color: [30, 92, 178] }); cartel(P, s, -1.9, 2.84, z + s * 0.04, 0.32, 0.28, 'liso', undefined, { color: BLANCO }); cartel(P, s, -1.9, 2.97, z + s * 0.06, 0.25, 0.09, 'liso', undefined, { color: [30, 92, 178] }); }
    return cerrar(P);
  },
  banca() {
    const P = nueva(), f = { color: [44, 80, 66] }, t = (k) => ({ celda: 'madera', color: [255, 238, 214], uv: tabla(k) });
    for (const x of [-0.72, 0.72]) { P.tubo([x, 0, 0.2], [x, 0.62, 0.2], 0.032, 3, f); P.tubo([x, 0, -0.32], [x, 0.94, -0.36], 0.034, 3, f); P.caja(x, 0.6, -0.06, 0.07, 0.04, 0.58, { ...f, caras: { frente: null, atras: null } }); }
    P.quad([-0.88, 0.4, 0.26], [0.88, 0.4, 0.26], [0.88, 0.45, 0.26], [-0.88, 0.45, 0.26], t(1)); P.quad([-0.88, 0.45, 0.26], [0.88, 0.45, 0.26], [0.88, 0.45, 0.04], [-0.88, 0.45, 0.04], t(1)); P.quad([-0.88, 0.45, 0.0], [0.88, 0.45, 0.0], [0.88, 0.44, -0.22], [-0.88, 0.44, -0.22], t(4)); P.quad([0.88, 0.39, -0.22], [-0.88, 0.39, -0.22], [-0.88, 0.44, -0.22], [0.88, 0.44, -0.22], t(4));
    for (const [y, z, k] of [[0.54, -0.28, 5], [0.76, -0.31, 3]]) { P.quad([-0.88, y, z], [0.88, y, z], [0.88, y + 0.17, z - 0.02], [-0.88, y + 0.17, z - 0.02], t(k)); P.quad([0.88, y, z - 0.05], [-0.88, y, z - 0.05], [-0.88, y + 0.17, z - 0.02], [0.88, y + 0.17, z - 0.02], t(k)); }
    return cerrar(P);
  },
  bote_basura() {
    const P = nueva(), m = { color: [66, 74, 72] };
    for (const x of [-0.6, 0.6]) P.tubo([x, 0, 0], [x, 1.06, 0], 0.04, 3, m); P.caja(0, 1.02, 0, 1.26, 0.06, 0.07, { ...m, caras: { abajo: {} } }); vara(P, [-0.6, 0.55, 0], [0.6, 0.55, 0], 0.025, m);
    // La palabra ocupa dos caras juntas, con la arista al centro: así se lee completa con seis lados.
    P.cilindro(-0.29, 0.24, 0, 0.17, 0.235, 0.68, 6, { celda: 'tambo', uv: [0, 0.3, 1, 0.68], us: [[0.25, 0.417], [0.417, 0.583], [0.583, 0.745], [0.745, 0.91], [0.417, 0.583], [0.085, 0.25]], color: CLARO, tapa: { celda: 'liso', color: [26, 26, 28] } });
    P.cilindro(0.29, 0.24, 0, 0.17, 0.235, 0.68, 6, { color: [92, 176, 104], tapa: { color: [26, 26, 28] } });
    return cerrar(P);
  },
  tambo() {
    const P = nueva(); P.cilindro(0, 0, 0, 0.29, 0.29, 0.88, 10, { celda: 'tambo', color: CLARO, giro: -2.5, tapa: { celda: 'liso', color: [34, 30, 28] } });
    P.cilindro(-0.05, 0.86, 0.02, 0.22, 0.07, 0.2, 6, { color: [58, 60, 66] }); P.con({ x: 0.13, y: 0.84, z: -0.08, yaw: 30, roll: 16 }, () => P.caja(0, 0, 0, 0.16, 0.2, 0.12, { color: [186, 144, 96] }));
    return cerrar(P);
  },
  cono() {
    const P = nueva(), n = 6; P.caja(0, 0, 0, 0.4, 0.05, 0.4, { color: [44, 44, 46] });
    const k = [[0.05, 0.15, NARANJA], [0.28, 0.108, BLANCO], [0.44, 0.078, NARANJA], [0.72, 0.026, null]]; for (let i = 0; i < 3; i++) P.cilindro(0, k[i][0], 0, k[i][1], k[i + 1][1], k[i + 1][0] - k[i][0], n, { color: k[i][2], tapa: i === 2 ? {} : false });
    return cerrar(P);
  },
  poste_amarillo() { const P = nueva(); P.cilindro(0, 0, 0, 0.095, 0.095, 0.98, 8, { celda: 'tope', color: CLARO, uv: [0, 0, 0.6, 1], tapa: false }); P.cilindro(0, 0.98, 0, 0.095, 0.04, 0.06, 8, { color: AMAR }); return cerrar(P); },
  tope() {
    const P = nueva(), z = 0.36, k = 0.14, h = 0.09;
    for (let i = 0; i < 3; i++) { const a = -1.5 + i, b = a + 1, t = { celda: 'tope', color: CLARO }; P.quad([a, 0, z], [b, 0, z], [b, h, k], [a, h, k], { ...t, uv: [0, 0.62, 1, 0.9] }); P.quad([a, h, k], [b, h, k], [b, h, -k], [a, h, -k], { ...t, uv: [0, 0.3, 1, 0.62] }); P.quad([b, 0, -z], [a, 0, -z], [a, h, -k], [b, h, -k], { ...t, uv: [1, 0.02, 0, 0.3] }); }
    P.espejo(() => P.cara([[1.5, 0, z], [1.5, 0, -z], [1.5, h, -k], [1.5, h, k]], { color: AMAR }));
    return cerrar(P);
  },
  coladera() { const P = nueva(); piso(P, 0, 0.012, 0, 0.76, 0.76, { celda: 'coladera', capa: CAPA.MARCAS, color: CLARO }); return cerrar(P); },
  telefono() {
    // Dos aparatos espalda con espalda: siempre hay uno de frente a la calle y otro a la banqueta.
    const P = nueva(), a = { color: [34, 92, 170] };
    P.caja(0, 0, 0, 0.36, 0.07, 0.36, { color: CONC }); P.cilindro(0, 0.07, 0, 0.07, 0.07, 0.98, 5, { color: GALV, tapa: false });
    for (const yaw of [0, 180]) P.con({ yaw }, () => {
      cartel(P, 1, 0, 1.04, 0.02, 0.68, 0.92, 'liso', undefined, { color: [26, 70, 132] }); cartel(P, 1, 0, 1.12, 0.06, 0.58, 0.5, 'telefono', [0.02, 0.2, 0.98, 1], { sombra: 1 });
      // Concha: costados y techo caídos hacia el frente, con el rótulo que se prende de noche.
      P.espejo(() => { const L = [[0.36, 1.02, 0.36], [0.36, 1.0, 0], [0.36, 2.02, 0], [0.36, 1.96, 0.44], [0.36, 1.5, 0.46]]; P.cara(L, a); P.cara([...L].reverse(), { ...a, sombra: 0.6 }); });
      P.quad([-0.36, 1.96, 0.44], [0.36, 1.96, 0.44], [0.36, 2.02, 0], [-0.36, 2.02, 0], { color: [64, 126, 200] }); cartel(P, 1, 0, 1.76, 0.44, 0.72, 0.2, 'telefono', [0.04, 0.035, 0.96, 0.185], PRENDE);
    });
    return cerrar(P);
  },

  // ── Puestos ────────────────────────────────────────────────────────────────
  puesto_tacos() {
    const P = nueva(), t = { color: GALV }, x = 'puesto_tacos', raya = (o) => ({ celda: x, uv: [0, 0.012, 1, 0.0125], color: CLARO, ...o });
    P.caja(0, 0.16, -0.06, 2.1, 0.8, 0.74, { color: [204, 208, 210], caras: { frente: { celda: x, uv: [0, 0.475, 1, 0.93], color: CLARO, sombra: 0.95 }, atras: { celda: 'persiana', uv: [0, 0, 1, 0.5], color: [232, 236, 238] }, arriba: { color: [196, 200, 201] } } });
    P.quad([-1.12, 0.92, 0.64], [1.12, 0.92, 0.64], [1.12, 0.97, 0.64], [-1.12, 0.97, 0.64], { color: [176, 180, 182] }); P.quad([-1.12, 0.97, 0.64], [1.12, 0.97, 0.64], [1.12, 0.97, 0.28], [-1.12, 0.97, 0.28], { color: [204, 208, 208] });
    for (const s of [-1, 1]) { P.tubo([s * 1.2, 0, 0.86], [s * 1.2, 2.14, 0.86], 0.028, 3, t); P.tubo([s * 1.2, 0, -0.62], [s * 1.2, 2.46, -0.62], 0.028, 3, t); rueda(P, s * 0.66, 0.2, -0.45, 0.2, -1); }
    // Lona rayada: por arriba, por abajo y sus caídas.
    P.quad([-1.32, 2.1, 1.02], [1.32, 2.1, 1.02], [1.32, 2.5, -0.74], [-1.32, 2.5, -0.74], raya()); P.quad([1.32, 2.1, 1.02], [-1.32, 2.1, 1.02], [-1.32, 2.5, -0.74], [1.32, 2.5, -0.74], raya({ sombra: 0.62 }));
    cartel(P, 1, 0, 1.94, 1.02, 2.64, 0.16, x, [0, 0.012, 1, 0.0125]); cartel(P, -1, 0, 1.94, 1.02, 2.64, 0.16, x, [0, 0.012, 1, 0.0125], { sombra: 0.62 }); cartel(P, -1, 0, 2.32, -0.74, 2.64, 0.18, x, [0, 0.012, 1, 0.0125], { dobleCara: true });
    // Rótulo al frente y la lona del menú tapando la espalda: es lo que se lee desde la calle.
    cartel(P, 1, 0, 1.74, 1.06, 1.5, 0.35, 'lona_menu', [0.02, 0.01, 0.98, 0.215], { sombra: 1 }); cartel(P, -1, 0, 1.74, 1.06, 1.5, 0.35, 'liso', undefined, { color: [150, 34, 30], sombra: 0.7 }); cartel(P, -1, 0, 1.0, -0.67, 1.72, 1.28, 'lona_menu', [0, 0, 1, 0.985], { sombra: 0.98 }); cartel(P, 1, 0, 1.0, -0.65, 1.72, 1.28, 'liso', undefined, { color: [214, 200, 178], sombra: 0.72 });
    // Trompo al pastor con su piña y el quemador encendido.
    const u = -0.7, v = -0.04; for (const s of [1, -1]) cartel(P, s, u, 1.02, v - 0.26, 0.3, 0.56, 'liso', undefined, s > 0 ? { ...PRENDE, color: [255, 122, 44] } : { color: [120, 122, 124] });
    P.cilindro(u, 1.02, v, 0.08, 0.19, 0.48, 6, { celda: x, uv: [0.12, 0.225, 0.27, 0.38], color: CLARO, tapa: { celda: 'liso', color: [176, 74, 36] } }); P.cilindro(u, 1.5, v, 0.09, 0.065, 0.16, 4, { color: [246, 188, 48], tapa: false }); P.cilindro(u, 1.66, v, 0.07, 0, 0.14, 4, { color: [72, 138, 58] });
    P.disco(0.05, 0.99, -0.06, 0.27, 8, 'y', { color: [44, 44, 46] }); P.disco(0.05, 1.01, -0.06, 0.19, 6, 'y', { celda: x, color: [255, 235, 215], uvc: [0.2, 0.3, 0.075] });
    for (const [a, c] of [[0.42, [86, 158, 56]], [0.78, [206, 44, 32]]]) P.cilindro(a, 0.97, 0.45, 0.075, 0.105, 0.09, 4, { color: [66, 66, 70], tapa: { color: c } });
    for (const a of [-0.55, 0.3]) P.cilindro(a, 0, 1.2, 0.19, 0.15, 0.44, 4, { color: ROJO, giro: 0.6 });
    P.cilindro(0.25, 1.78, 0.5, 0.06, 0, 0.12, 3, { ...PRENDE, color: [255, 238, 180] }); halo(P, 0.25, 1.8, 0.5, 0.9, 0, 0.8);
    return cerrar(P);
  },
  puesto_elotes() {
    const P = nueva(), e = 'carrito_elotes', L = (uv) => ({ frente: { celda: e, uv, color: CLARO, sombra: 0.96 }, atras: { celda: e, uv, color: CLARO, sombra: 0.94 } });
    P.caja(0, 0.36, 0, 1.36, 0.52, 0.72, { color: [30, 132, 188], caras: L([0, 0.565, 1, 0.9]) }); P.caja(0, 0.88, 0, 1.24, 0.5, 0.56, { color: [204, 210, 212], caras: L([0, 0.135, 1, 0.53]) });
    // Olla humeante y elotes parados en su palo.
    P.cilindro(0.34, 1.38, 0, 0.22, 0.23, 0.24, 7, { color: [186, 192, 196], tapa: { color: [150, 154, 158] } }); for (const [x, z, a] of [[-0.46, 0.08, 9], [-0.3, -0.08, -7], [-0.16, 0.1, 5]]) P.con({ x, y: 1.36, z, roll: a }, () => P.cilindro(0, 0, 0, 0.05, 0.035, 0.24, 4, { color: [252, 212, 78], giro: 0.5 }));
    for (const s of [1, -1]) rueda(P, -0.4, 0.3, s * 0.39, 0.3, s, 8, true); for (const z of [-0.3, 0.3]) P.tubo([0.5, 0, z], [0.5, 0.38, z], 0.03, 3, { color: FIERRO });
    for (const z of [-0.3, 0.3]) P.tubo([0.66, 0.78, z], [0.96, 0.94, z], 0.026, 3, { color: FIERRO }); P.tubo([0.96, 0.94, -0.34], [0.96, 0.94, 0.34], 0.03, 3, { color: NEG });
    P.tubo([0, 1.38, -0.16], [0, 2.5, -0.16], 0.028, 3, { color: GALV }); carpa(P, 0, 2.08, -0.16, 1.18, 0.44, 8, [[244, 196, 44], [208, 46, 38], [246, 240, 224], [44, 132, 82]], 0.13);
    return cerrar(P);
  },
  puesto_tamales() {
    // Triciclo tamalero estacionado a lo largo de la banqueta: cajón hacia +x, botes encima y bocina para el pregón.
    const P = nueva(), a = { color: [40, 104, 184] }, u = { color: GALV };
    aroBici(P, 0.6, 0.33, 0.47, 0.33); aroBici(P, 0.6, 0.33, -0.47, 0.33); aroBici(P, -0.84, 0.33, 0, 0.33);
    P.caja(0.62, 0.42, 0, 1.08, 0.32, 0.86, { ...a, celda: 'pintura', caras: { arriba: { celda: 'liso', color: [78, 138, 206] } } }); for (const s of [1, -1]) cartel(P, s, 0.62, 0.5, s * 0.45, 0.98, 0.16, 'liso', undefined, { color: AMAR });
    // Botes con su letrero hacia la banqueta y hacia la calle.
    P.cilindro(0.86, 0.74, 0, 0.27, 0.27, 0.58, 8, { celda: 'bote_tamales', color: CLARO, giro: -0.5, us: Array.from({ length: 8 }, (_, i) => { const a = (i * 0.125 + 0.1875) % 1; return [a, Math.min(1, a + 0.125)]; }), tapa: { celda: 'liso', color: [216, 220, 222] } }); P.cilindro(0.34, 0.74, 0.02, 0.19, 0.19, 0.42, 5, { celda: 'bote_tamales', uv: [0, 0, 0.5, 0.3], color: CLARO, tapa: { celda: 'liso', color: [198, 202, 206] } });
    P.quad([-0.36, 0.3, 0], [0.12, 0.42, 0], [0.12, 0.49, 0], [-0.36, 0.37, 0], { ...REC, ...a }); vara(P, [-0.36, 0.34, 0], [-0.54, 0.95, 0], 0.03, a); P.quad([-0.87, 0.33, 0.025], [-0.81, 0.33, 0.025], [-0.48, 0.82, 0.025], [-0.54, 0.82, 0.025], { ...REC, ...a });
    P.quad([0.02, 1.02, -0.36], [0.02, 1.02, 0.36], [-0.02, 1.07, 0.36], [-0.02, 1.07, -0.36], { ...REC, ...u }); P.quad([0.08, 0.74, -0.04], [0.08, 0.74, 0.04], [0, 1.04, 0.04], [0, 1.04, -0.04], { ...REC, ...u });
    P.cara([[-0.38, 0.95, 0.05], [-0.38, 0.95, -0.05], [-0.68, 0.97, -0.12], [-0.68, 0.97, 0.12]], { ...REC, color: NEG });
    P.tubo([0.12, 0.74, -0.36], [0.46, 2.38, -0.1], 0.028, 3, u); carpa(P, 0.46, 1.98, -0.1, 1.12, 0.42, 8, [[234, 62, 140], [250, 214, 70], [58, 164, 204], [246, 240, 224]]);
    P.con({ x: 0.29, y: 1.64, z: -0.22, yaw: -62, pitch: 90 }, () => P.cilindro(0, 0, 0, 0.05, 0.2, 0.32, 4, { color: [226, 228, 224], giro: 0.5, tapa: { color: [88, 90, 96] } }));
    return cerrar(P);
  },
  puesto_periodicos() {
    const P = nueva(), v = [44, 104, 80], p = 'periodicos', rot = { celda: p, uv: [0.02, 0.006, 0.98, 0.092], color: CLARO, ...PRENDE };
    P.caja(0, 0, -0.14, 2.2, 2.1, 0.92, { color: v, caras: { frente: { celda: p, uv: [0, 0.105, 1, 0.99], color: CLARO, sombra: 0.95 }, atras: { celda: 'metal', color: [120, 196, 152] }, arriba: null } });
    P.caja(0, 2.1, -0.1, 2.36, 0.34, 1.16, { color: [36, 88, 68], caras: { frente: rot, atras: rot, abajo: {} } });
    cartel(P, -1, -0.54, 0.5, -0.63, 0.98, 1.36, 'cartel_lucha'); cartel(P, -1, 0.54, 0.5, -0.63, 0.98, 1.36, 'anuncio_sonidero'); P.con({ yaw: 90 }, () => { cartel(P, 1, 0.14, 0.6, 1.12, 0.72, 1.0, 'letrero_tienda'); cartel(P, -1, 0.14, 0.6, -1.12, 0.72, 1.0, 'letrero_grua'); });
    P.quad([-1.18, 1.96, 1.12], [1.18, 1.96, 1.12], [1.18, 2.16, 0.46], [-1.18, 2.16, 0.46], { color: [222, 62, 48] }); P.quad([1.18, 1.96, 1.12], [-1.18, 1.96, 1.12], [-1.18, 2.16, 0.46], [1.18, 2.16, 0.46], { color: [150, 46, 38], sombra: 0.7 });
    // Puertas abiertas llenas de revistas y la mesa de los diarios.
    P.espejo((_, s) => { const uv = s > 0 ? [0.5, 0.105, 1, 0.82] : [0.5, 0.105, 0, 0.82]; P.quad([1.1, 0.3, 0.34], [1.66, 0.3, 0.78], [1.66, 1.9, 0.78], [1.1, 1.9, 0.34], { celda: p, uv, color: CLARO, sombra: 0.92 }); P.quad([1.66, 0.3, 0.78], [1.1, 0.3, 0.34], [1.1, 1.9, 0.34], [1.66, 1.9, 0.78], { color: v }); });
    P.caja(0, 0, 0.62, 1.7, 0.46, 0.42, { celda: 'madera', color: CLARO, caras: { arriba: { celda: p, uv: [0.03, 0.82, 0.97, 0.98] }, atras: null } });
    return cerrar(P);
  },
  puesto_tianguis() {
    const P = nueva(), t = { color: [130, 134, 136] }, lona = (o) => ({ celda: 'lona_rosa', color: CLARO, ...o });
    for (const [x, z] of [[-1.6, -1.2], [1.6, -1.2], [-1.6, 1.25], [1.6, 1.25]]) P.tubo([x, 0, z], [x, z > 0 ? 2.2 : 2.52, z], 0.028, 3, t);
    // Lona rosa colgada: se ve por los dos lados y se mece en las orillas.
    const A = [[-1.8, 2.16, 1.5], [0, 2.24, 1.56], [1.8, 2.16, 1.5]], C = [[-1.74, 2.62, 0], [0, 2.46, 0], [1.74, 2.62, 0]], D = [[-1.8, 2.46, -1.45], [0, 2.38, -1.5], [1.8, 2.46, -1.45]];
    for (const [p, q, a, b] of [[A, C, 0.5, 1], [C, D, 0, 0.5]]) for (let i = 0; i < 2; i++) P.quad(p[i], p[i + 1], q[i + 1], q[i], lona({ ...REC, uv: [i / 2, a, (i + 1) / 2, b] })); for (let i = 0; i < 2; i++) P.quad([A[i][0], A[i][1] - 0.24, 1.56], [A[i + 1][0], A[i + 1][1] - 0.24, 1.6], A[i + 1], A[i], lona({ ...REC, uv: [i / 2, 0.8, (i + 1) / 2, 1], ao: 0.86 }));
    // Mesa en declive con cuatro huacales de fruta teñidos y sus montones.
    P.quad([-1.52, 0, 1.12], [1.52, 0, 1.12], [1.52, 0.6, 1.1], [-1.52, 0.6, 1.1], lona({ uv: [0, 0.3, 1, 0.75] })); P.espejo(() => P.cara([[1.52, 0, 1.12], [1.52, 0, 0], [1.52, 0.96, 0], [1.52, 0.6, 1.1]], lona({ uv: [[0, 1], [1, 1], [1, 0], [0, 0.4]] }))); P.quad([1.52, 0, 0], [-1.52, 0, 0], [-1.52, 0.96, 0], [1.52, 0.96, 0], { celda: 'madera', color: CLARO });
    [[-1.14, [255, 255, 255]], [-0.38, [255, 92, 110]], [0.38, [120, 255, 200]], [1.14, [255, 240, 120]]].forEach(([x, c]) => { P.quad([x - 0.38, 0.6, 1.1], [x + 0.38, 0.6, 1.1], [x + 0.38, 0.96, 0], [x - 0.38, 0.96, 0], { celda: 'huacal', color: c }); P.cilindro(x, 0.78, 0.46, 0.25, 0, 0.3, 6, { celda: 'huacal', uv: [0.1, 0.12, 0.9, 0.8], color: c }); });
    P.caja(-1.1, 0, -0.75, 0.62, 0.36, 0.44, { celda: 'huacal', color: CLARO }); P.caja(-1.02, 0.36, -0.72, 0.6, 0.34, 0.42, { celda: 'huacal', color: [255, 92, 110] });
    // Báscula colgada.
    P.quad([0.71, 1.72, 0.95], [0.73, 1.72, 0.95], [0.73, 2.3, 0.95], [0.71, 2.3, 0.95], { ...REC, color: NEG }); P.cilindro(0.72, 1.66, 0.95, 0.1, 0.1, 0.14, 6, { color: BLANCO }); P.cilindro(0.72, 1.42, 0.95, 0.06, 0.2, 0.1, 6, { color: [206, 210, 212], tapa: { color: [150, 154, 158] } });
    return cerrar(P);
  },
  carrito_helados() {
    const P = nueva(); P.caja(0, 0.3, 0, 1.16, 0.62, 0.64, { color: [250, 248, 242], caras: { arriba: { color: [226, 230, 230] } } });
    for (const yaw of [0, 180]) P.con({ yaw }, () => {
      cartel(P, 1, 0, 0.36, 0.34, 1.16, 0.12, 'liso', undefined, { color: [238, 92, 146] }); cartel(P, 1, 0, 0.48, 0.34, 1.16, 0.06, 'liso', undefined, { color: [92, 192, 214] });
      // Barquillo de dos bolas y paleta pintados.
      P.cara([[-0.26, 0.55, 0.34], [-0.17, 0.73, 0.34], [-0.35, 0.73, 0.34]], { color: [222, 164, 84], sombra: 0.95 }); P.disco(-0.26, 0.77, 0.36, 0.105, 7, 'z', { color: [246, 146, 180], sombra: 1 });
      cartel(P, 1, 0.26, 0.6, 0.36, 0.17, 0.27, 'liso', undefined, { color: [226, 52, 60] }); cartel(P, 1, 0.26, 0.55, 0.34, 0.04, 0.06, 'liso', undefined, { color: [226, 190, 130] }); rueda(P, -0.3, 0.24, 0.36, 0.24, 1, 7, true);
    });
    for (const x of [-0.12, 0.32]) P.cilindro(x, 0.92, 0, 0.17, 0.16, 0.07, 7, { color: GALV }); P.tubo([0.44, 0, 0], [0.44, 0.3, 0], 0.04, 4, { color: FIERRO });
    for (const z of [-0.26, 0.26]) P.tubo([0.56, 0.84, z], [0.88, 1.0, z], 0.026, 3, { color: GALV }); P.tubo([0.88, 1.0, -0.3], [0.88, 1.0, 0.3], 0.03, 3, { color: [238, 92, 146] });
    P.tubo([-0.46, 0.92, 0], [-0.46, 2.24, 0], 0.028, 3, { color: GALV }); carpa(P, -0.4, 1.86, 0, 1.0, 0.38, 8, [[238, 92, 146], [250, 246, 236]], 0.12);
    return cerrar(P);
  },
  globero() {
    const P = nueva(); P.cilindro(0, 0, 0, 0.19, 0.16, 0.26, 6, { color: [44, 118, 186], tapa: { color: [120, 108, 90] } }); P.tubo([0, 0.2, 0], [0, 1.46, 0], 0.03, 4, { color: MADERA });
    for (const y of [0, 60, 120]) carta(P, 0, 1.2, 0, 2.1, 2.1, y, { ...VIENTO, celda: 'globos', sombra: 1, color: CLARO });
    return cerrar(P);
  },
  organillo() {
    const P = nueva(), c = { color: [118, 64, 36] };
    P.tubo([0, 0, 0], [0, 0.84, 0], 0.035, 5, { color: [96, 60, 36] }); P.caja(0, 0.84, 0, 0.64, 0.5, 0.38, { celda: 'madera', color: [255, 206, 170], uv: [0, 0, 1, 0.6], caras: { abajo: {} } }); P.caja(0, 1.34, 0, 0.7, 0.05, 0.44, c); P.caja(0, 0.8, 0, 0.7, 0.05, 0.44, { ...c, caras: { abajo: {} } });
    // Flautas doradas al frente y guirnalda atrás.
    cartel(P, 1, 0, 0.9, 0.21, 0.5, 0.4, 'liso', undefined, { color: [150, 30, 34] }); for (let i = 0; i < 6; i++) { const h = 0.32 - Math.abs(i - 2.5) * 0.045; cartel(P, 1, -0.19 + i * 0.076, 0.93, 0.23, 0.05, h, 'liso', undefined, { color: i % 2 ? [250, 212, 104] : [222, 172, 62] }); }
    cartel(P, -1, 0, 0.92, -0.21, 0.44, 0.36, 'uam_mural', [0, 0, 0.8, 0.7]);
    P.tubo([0.32, 1.08, 0], [0.45, 1.08, 0], 0.022, 3, { color: GALV }); P.tubo([0.44, 1.08, 0], [0.44, 1.24, 0.08], 0.022, 3, { color: GALV }); P.tubo([0.42, 1.24, 0.08], [0.56, 1.24, 0.08], 0.03, 4, { color: [96, 60, 36], puntas: true });
    // El sombrero boca arriba para la cooperación, con sus monedas.
    P.cilindro(0.5, 0, 0.42, 0.1, 0.14, 0.09, 6, { color: [186, 150, 96], tapa: false }); P.cilindro(0.5, 0.09, 0.42, 0.14, 0.25, 0.03, 6, { color: [214, 178, 118], tapa: false, dobleCara: true }); P.disco(0.5, 0.08, 0.42, 0.15, 6, 'y', { color: [70, 48, 34], sombra: 0.9 });
    for (const [x, z] of [[0.46, 0.45], [0.54, 0.4]]) P.disco(x, 0.1, z, 0.035, 4, 'y', { color: [252, 214, 90], sombra: 1 });
    return cerrar(P);
  },
  arcade() {
    const P = nueva(), x = 0.36, l = { color: [196, 30, 34] }, d = { color: [34, 34, 40] }, q = (a, b, o) => P.quad([-x, a[1], a[0]], [x, a[1], a[0]], [x, b[1], b[0]], [-x, b[1], b[0]], o), t = (v0, v1, o = {}) => ({ celda: 'arcade', uv: [0, v0, 1, v1], color: CLARO, sombra: 0.96, ...o });
    P.espejo(() => { P.cara([[0.34, 0], [-0.36, 0], [-0.36, 1.82], [0.32, 1.82], [0.32, 1.56], [0.1, 1.5], [0.18, 1.04], [0.46, 0.92], [0.46, 0.84], [0.34, 0.74]].map(([z, y]) => [x, y, z]), l); P.quad([x + 0.02, 0.2, 0.3], [x + 0.02, 0.2, -0.32], [x + 0.02, 0.44, -0.32], [x + 0.02, 0.74, 0.3], { color: AMAR }); });
    q([0.34, 0], [0.34, 0.34], d); q([0.34, 0.34], [0.34, 0.74], t(0.79, 1)); q([0.34, 0.74], [0.46, 0.84], d); q([0.46, 0.84], [0.46, 0.92], l); q([0.46, 0.92], [0.18, 1.04], t(0.63, 0.785)); q([0.18, 1.04], [0.1, 1.5], t(0.215, 0.625, PRENDE)); q([0.1, 1.5], [0.32, 1.56], d); q([0.32, 1.56], [0.32, 1.82], t(0.01, 0.2, PRENDE)); q([0.32, 1.82], [-0.36, 1.82], l);
    P.quad([x, 0, -0.36], [-x, 0, -0.36], [-x, 1.82, -0.36], [x, 1.82, -0.36], d);
    return cerrar(P);
  },
  refrigerador() {
    // Azul y con letrero de HIELO: la franja roja con ola de su celda recuerda demasiado a una marca y no se usa.
    const P = nueva(), c = { color: [40, 96, 164] }; P.caja(0, 0.06, 0, 0.78, 1.94, 0.68, { ...c, caras: { frente: null } }); P.caja(0, 0, 0, 0.7, 0.06, 0.6, { color: NEG, caras: { arriba: null } });
    cartel(P, 1, 0, 0.06, 0.34, 0.78, 1.56, 'refrigerador', [0, 0.2, 1, 1], { w: W.VENTANA, sombra: 1 }); cartel(P, 1, 0, 1.62, 0.34, 0.78, 0.38, 'letrero_hielo', [0, 0.14, 1, 0.58], PRENDE);
    P.con({ yaw: 90 }, () => { cartel(P, 1, 0, 0.9, 0.41, 0.56, 0.62, 'letrero_hielo'); cartel(P, -1, 0, 0.9, -0.41, 0.56, 0.62, 'letrero_hielo'); }); return cerrar(P);
  },
  rockola() {
    const P = nueva(), x = 0.44, n = 7, arco = Array.from({ length: n }, (_, i) => { const t = (i / (n - 1)) * Math.PI; return [Math.cos(t) * x, 1.1 + Math.sin(t) * 0.42]; }), S = [[-x, 0], [x, 0], ...arco], k = (p, q, z) => [p[0] * q, 1.1 + (p[1] - 1.1) * q, z], w = { color: [128, 66, 36] };
    P.cara([...S].reverse().map(([a, b]) => [a, b, -0.3]), { color: [84, 46, 30] }); P.cara(S.map(([a, b]) => [a, b, 0.24]), { color: [150, 82, 44] }); for (let i = 1; i < S.length; i++) { const a = S[i], b = S[(i + 1) % S.length]; P.quad([a[0], a[1], 0.24], [a[0], a[1], -0.3], [b[0], b[1], -0.3], [b[0], b[1], 0.24], w); }
    // Arco de colores y pantalla de discos que brillan de noche.
    [[255, 76, 60], [255, 176, 50], [120, 226, 110], [80, 170, 255], [255, 176, 50], [255, 76, 60]].forEach((c, i) => P.quad(k(arco[i], 0.76, 0.26), k(arco[i], 0.98, 0.26), k(arco[i + 1], 0.98, 0.26), k(arco[i + 1], 0.76, 0.26), { ...PRENDE, color: c }));
    P.cara(arco.map((p) => k(p, 0.76, 0.26)), { ...PRENDE, celda: 'pantalla', color: [255, 236, 190], uv: arco.map(([a, b]) => [0.5 + a, 0.98 - (b - 1.1) * 2.1]) }); P.espejo(() => P.quad([0.35, 0.1, 0.27], [0.43, 0.1, 0.27], [0.43, 1.08, 0.27], [0.35, 1.08, 0.27], { ...PRENDE, color: [255, 150, 56] }));
    cartel(P, 1, 0, 0.1, 0.26, 0.64, 0.62, 'bocina', [0, 0, 1, 1], PRENDE); P.quad([-0.33, 0.78, 0.38], [0.33, 0.78, 0.38], [0.33, 1.06, 0.26], [-0.33, 1.06, 0.26], { ...PRENDE, celda: 'tablero_avisos', uv: [0.1, 0.3, 0.9, 0.8], color: CLARO }); P.quad([-0.33, 0.74, 0.26], [0.33, 0.74, 0.26], [0.33, 0.78, 0.38], [-0.33, 0.78, 0.38], { color: GALV });
    P.espejo(() => P.cara([[0.33, 0.78, 0.38], [0.33, 0.74, 0.26], [0.33, 1.06, 0.26]], w));
    return cerrar(P);
  },
  mesa_plastico() {
    const P = nueva(), r = { color: [222, 42, 38] }, o = { color: [196, 32, 32], sombra: 0.86 }, f = { ...REC, color: [186, 30, 32] };
    P.caja(0, 0.7, 0, 0.86, 0.05, 0.86, { ...r, caras: { arriba: { color: [236, 56, 48] } } }); for (let k = 0; k < 4; k++) P.con({ yaw: k * 90 }, () => { P.quad([-0.4, 0.6, 0.4], [0.4, 0.6, 0.4], [0.4, 0.7, 0.4], [-0.4, 0.7, 0.4], o); P.con({ x: 0.37, z: 0.37, yaw: 45 }, () => P.quad([-0.035, 0, 0], [0.035, 0, 0], [0.055, 0.7, 0], [-0.055, 0.7, 0], { ...f, sombra: 0.8 })); });
    // Sillas: asiento con faldón, cuatro patas y respaldo abierto abajo.
    for (const yaw of [5, 96, 183, 268]) P.con({ yaw, z: 0 }, () => P.con({ z: 0.74 }, () => {
      const a = 0.21, t = 0.43, w = 0.2; P.quad([-a, t, w], [a, t, w], [a, t + 0.01, -w], [-a, t + 0.01, -w], { ...r, sombra: 1.02 }); P.quad([a, t - 0.07, -w], [-a, t - 0.07, -w], [-a, t, -w], [a, t, -w], o); P.espejo(() => P.quad([a, t - 0.07, w], [a, t - 0.07, -w], [a, t, -w], [a, t, w], o));
      P.espejo((_, s) => { for (const [z, d] of [[-w, -0.03], [w, 0.05]]) P.con({ x: a - 0.02, z, yaw: 45 * (z > 0 ? 1 : -1) }, () => P.quad([-0.03 , 0, d], [0.03, 0, d], [0.035, t, 0], [-0.035, t, 0], { ...f, sombra: 0.84 })); P.quad([a - 0.055, t, w], [a, t, w], [a - 0.01, 0.6, w + 0.045], [a - 0.065, 0.6, w + 0.045], { ...f, sombra: 0.9 }); });
      P.quad([-a, 0.6, w + 0.045], [a, 0.6, w + 0.045], [a - 0.03, 0.88, w + 0.11], [-a + 0.03, 0.88, w + 0.11], { ...f, color: [214, 40, 38], sombra: 0.94 });
    }));
    P.cilindro(0.2, 0.75, 0.12, 0.045, 0.045, 0.16, 5, { color: [120, 58, 28], tapa: false }); P.cilindro(0.2, 0.91, 0.12, 0.045, 0.02, 0.09, 5, { color: [120, 58, 28] }); P.cilindro(-0.16, 0.75, -0.1, 0.09, 0.14, 0.04, 6, { color: [246, 238, 220], tapa: { color: [214, 140, 60] } });
    return cerrar(P);
  },
  sombrilla() {
    const P = nueva(); P.cilindro(0, 0, 0, 0.26, 0.2, 0.14, 6, { color: CONC }); P.tubo([0, 0.14, 0], [0, 2.58, 0], 0.03, 4, { color: GALV }); carpa(P, 0, 2.1, 0, 1.35, 0.46, 8, [[212, 40, 38], BLANCO], 0.15); return cerrar(P);
  },

  // ── Azotea ─────────────────────────────────────────────────────────────────
  tanque_gas() {
    const P = nueva(), n = 6, g = { color: [188, 182, 166], tapa: false }; P.cilindro(0, 0, 0, 0.2, 0.2, 0.56, n, g); P.cilindro(0, 0.56, 0, 0.2, 0.2, 0.09, n, { color: [190, 66, 40], tapa: false }); P.cilindro(0, 0.65, 0, 0.2, 0.2, 0.3, n, g); P.cilindro(0, 0.95, 0, 0.2, 0.05, 0.12, n, { ...g, tapa: { color: [214, 172, 70] } });
    // Cuello protector con su ventana para la válvula.
    const A = (i, y) => { const t = ((i + 0.5) / 4) * 2 * Math.PI; return [Math.sin(t) * 0.14, y, Math.cos(t) * 0.14]; }; for (let i = 0; i < 3; i++) P.quad(A(i, 1.0), A(i + 1, 1.0), A(i + 1, 1.2), A(i, 1.2), { ...REC, color: [164, 158, 142] });
    return cerrar(P);
  },
  tinaco() {
    // El adorno más repetido: hay uno en cada casa y se dibuja hasta el fondo de la calle.
    const P = nueva(), n = 7; P.caja(0, 0, 0, 1.36, 0.72, 1.36, { celda: 'block', color: CLARO, uv: [0, 0.2, 0.5, 0.45], caras: { arriba: { celda: 'concreto', uv: [0, 0, 1, 1] } } });
    P.cilindro(0, 0.72, 0, 0.57, 0.6, 1.02, n, { celda: 'tinaco', color: CLARO, giro: -1.75, tapa: false }); P.cilindro(0, 1.74, 0, 0.6, 0.25, 0.32, n, { color: [58, 60, 64], giro: -1.75, tapa: { color: [92, 94, 98] } });
    return cerrar(P);
  },
  antena() {
    const P = nueva(), g = { color: [176, 180, 182] }, t = { color: [120, 122, 124] };
    P.caja(0, 0, 0, 0.3, 0.16, 0.3, { celda: 'block', color: CLARO, uv: [0, 0, 0.25, 0.12] }); P.tubo([0, 0.1, 0], [0, 2.95, 0], 0.03, 3, g);
    // Espinazo, varillas y plato; los tirantes bajan a la azotea.
    vara(P, [-0.8, 2.86, 0], [0.8, 2.86, 0], 0.022, g); [-0.72, -0.26, 0.22, 0.7].forEach((x, i) => vara(P, [x, 2.88, i * 0.1 - 0.68], [x, 2.88, 0.68 - i * 0.1], 0.016, g));
    P.con({ y: 1.6, z: 0.1, pitch: -26 }, () => { const n = 7, A = (i) => { const q = ((i + 0.5) / n) * 2 * Math.PI; return [Math.cos(q) * 0.38, Math.sin(q) * 0.42, 0.12]; }; for (let i = 0; i < n; i++) P.cara([[0, 0, 0], A(i), A(i + 1)], { color: [222, 222, 216], dobleCara: true }); vara(P, [0, -0.36, 0.12], [0, -0.04, 0.48], 0.03, t); });
    for (const [x, z] of [[0.9, 0.55], [-0.9, 0.55], [0, -1]]) { const l = Math.hypot(x, z), a = -z / l * 0.012, b = x / l * 0.012; P.quad([-a, 2.1, -b], [x - a, 0.02, z - b], [x + a, 0.02, z + b], [a, 2.1, b], { ...REC, ...t }); }
    return cerrar(P);
  },
  tendedero() {
    const P = nueva(), g = { color: [132, 122, 106] }; for (const x of [-1.9, 1.9]) { P.tubo([x, 0, 0], [x, 2.04, 0], 0.045, 3, g); vara(P, [x, 1.94, -0.5], [x, 1.94, 0.5], 0.03, g); }
    for (const z of [-0.42, 0.42]) P.quad([-1.9, 1.92, z], [1.9, 1.92, z], [1.9, 1.94, z], [-1.9, 1.94, z], { ...REC, color: [214, 212, 204] });
    const v = (x, z, pts, c) => P.cara(pts.map(([a, b]) => [x + a, 1.94 + b, z + 0.02]), { ...VIENTO, color: c, sombra: 0.94, ao: pts.map(([, b]) => 1 + b * 0.18) });
    const playera = [[-0.17, -0.66], [0.17, -0.66], [0.18, -0.24], [0.32, -0.28], [0.27, 0], [-0.27, 0], [-0.32, -0.28], [-0.18, -0.24]], pantalon = [[-0.2, -0.94], [-0.05, -0.94], [0, -0.3], [0.05, -0.94], [0.2, -0.94], [0.18, 0], [-0.18, 0]], sabana = (a, b) => [[-a, -b], [a, -b], [a, 0], [-a, 0]];
    v(-1.4, 0.42, playera, [214, 48, 44]); v(-0.7, 0.42, pantalon, [58, 88, 146]); v(0.32, 0.42, sabana(0.58, 1.08), [246, 232, 198]); v(1.42, 0.42, playera, [72, 160, 96]); v(-1.12, -0.42, sabana(0.6, 1.12), [122, 178, 218]); v(-0.06, -0.42, playera, [244, 242, 236]); v(0.66, -0.42, pantalon, [104, 82, 64]); v(1.38, -0.42, sabana(0.28, 0.54), [240, 118, 152]);
    return cerrar(P);
  },
  varillas() {
    // Castillo a medio colar con envases en las puntas: "por si luego echamos otro piso".
    const P = nueva(), o = { color: [150, 82, 50] }; P.caja(0, 0, 0, 0.3, 0.36, 0.3, { celda: 'concreto', color: CLARO, uv: [0, 0, 0.3, 0.4] });
    [[-0.09, -0.09, -0.1, -0.03, 1.5], [0.09, -0.09, 0.08, -0.08, 1.74], [0.09, 0.09, 0.13, 0.05, 1.4], [-0.09, 0.09, -0.14, 0.09, 1.62]].forEach(([x, z, a, b, h], i) => { vara(P, [x, 0.34, z], [x + a, h, z + b], 0.02, o); const c = [null, [132, 74, 34], [58, 134, 72], [156, 200, 206]][i]; if (c) P.cilindro(x + a, h - 0.06, z + b, 0.05, 0.075, 0.21, 3, { color: c }); });
    for (const [y, r] of [[0.62, 0.125], [0.96, 0.145]]) for (let k = 0; k < 4; k++) P.con({ yaw: k * 90 }, () => P.quad([-r, y, r], [r, y, r], [r, y + 0.03, r], [-r, y + 0.03, r], { ...REC, ...o }));
    return cerrar(P);
  },
  caja_agua() {
    const P = nueva(), t = { color: [206, 128, 72] }; for (const x of [-0.44, 0.44]) P.caja(x, 0, 0, 0.22, 0.42, 0.9, { celda: 'tabique', color: CLARO, uv: [0, 0, 0.6, 0.3], caras: { arriba: null, frente: { uv: [0, 0, 0.18, 0.3] }, atras: { uv: [0, 0, 0.18, 0.3] } } });
    P.caja(0, 0.42, 0, 1.4, 0.84, 1.04, { celda: 'concreto', color: CLARO, caras: { abajo: { celda: 'liso', color: [96, 96, 92] } } }); P.caja(0, 1.26, 0, 1.52, 0.08, 1.16, { color: [190, 186, 176], caras: { abajo: {} } }); P.caja(0.3, 1.34, 0.1, 0.46, 0.05, 0.46, { celda: 'metal', color: [220, 224, 224] });
    vara(P, [-0.7, 0.58, 0.3], [-0.88, 0.58, 0.3], 0.03, t); vara(P, [-0.86, 0.6, 0.3], [-0.86, 0, 0.3], 0.03, t);
    return cerrar(P);
  },
  cuarto_azotea() {
    const P = nueva(), x = 1.4, z = 1.2, h = 2.25, b = { celda: 'block', color: CLARO };
    P.caja(0, 0, 0, x * 2, h, z * 2, { ...b, caras: { frente: null, arriba: null } });
    P.quad([-x, 0, z], [-0.35, 0, z], [-0.35, h, z], [-x, h, z], { ...b, uv: [0, 0, 0.42, 1] }); P.quad([-0.35, 0, z], [0.45, 0, z], [0.45, 2.0, z], [-0.35, 2.0, z], { celda: 'puerta_doble', uv: [0.1, 0.05, 0.5, 1], color: [150, 190, 230] }); P.quad([-0.35, 2.0, z], [0.45, 2.0, z], [0.45, h, z], [-0.35, h, z], { ...b, uv: [0.42, 0, 0.7, 0.11] }); P.quad([0.45, 0, z], [x, 0, z], [x, h, z], [0.45, h, z], { ...b, uv: [0.66, 0, 1, 1] });
    cartel(P, 1, -0.87, 0.98, z + 0.02, 0.76, 0.78, 'ventana_sola', [0.13, 0.11, 0.88, 0.88], { w: W.VENTANA });
    // Techo de lámina en una sola agua, con tabiques encima para que no vuele.
    P.quad([-x - 0.2, h, z + 0.32], [x + 0.2, h, z + 0.32], [x + 0.2, h + 0.26, -z - 0.16], [-x - 0.2, h + 0.26, -z - 0.16], { celda: 'lamina', color: CLARO }); P.quad([x + 0.2, h, z + 0.32], [-x - 0.2, h, z + 0.32], [-x - 0.2, h + 0.26, -z - 0.16], [x + 0.2, h + 0.26, -z - 0.16], { color: [120, 116, 110], sombra: 0.6 }); P.espejo(() => P.cara([[x, h, z], [x, h, -z], [x, h + 0.24, -z]], { ...b, uv: [[0, 0.1], [1, 0.1], [1, 0]] })); P.quad([x, h, -z], [-x, h, -z], [-x, h + 0.24, -z], [x, h + 0.24, -z], { ...b, uv: [0, 0, 1, 0.1] });
    for (const [a, c] of [[-1.0, 0.1], [0.7, -0.5]]) P.caja(a, h + 0.1, c, 0.32, 0.17, 0.22, { celda: 'tabique', color: CLARO, uv: [0, 0, 0.3, 0.2] });
    return cerrar(P);
  },
  jaula_azotea() {
    const P = nueva(), g = { color: [150, 156, 158] }, x = 1.15, h = 2.05, m = x - 0.03, t = h - 0.03; for (const [a, b] of [[-x, -x], [x, -x], [x, x], [-x, x]]) P.tubo([a, 0, b], [a, h + 0.03, b], 0.04, 3, g);
    for (let k = 0; k < 4; k++) P.con({ yaw: k * 90 }, () => { P.quad([-x, 0, m], [x, 0, m], [x, h, m], [-x, h, m], { ...REC, celda: 'malla', color: CLARO, sombra: 0.95 }); vara(P, [-x, h, x], [x, h, x], 0.03, g); });
    P.quad([-x, t, x], [x, t, x], [x, t, -x], [-x, t, -x], { ...REC, celda: 'malla', color: CLARO, sombra: 1 }); for (const z of [0.1, -0.35]) P.quad([-x, 1.86, z], [x, 1.86, z], [x, 1.88, z], [-x, 1.88, z], { ...REC, color: BLANCO });
    const s = (x0, x1, y0, z0, c, z = z0 + 0.02) => P.quad([x0, y0, z], [x1, y0, z], [x1, 1.87, z], [x0, 1.87, z], { ...VIENTO, color: c, sombra: 0.92, ao: [0.84, 0.84, 1, 1] }); s(-0.86, 0.08, 0.9, 0.1, [240, 214, 120]); s(0.26, 0.84, 1.2, 0.1, [214, 70, 60]); s(-0.5, 0.5, 1.05, -0.35, [126, 172, 214]);
    return cerrar(P);
  },

  // ── Plaza y fiesta ─────────────────────────────────────────────────────────
  altar() {
    const P = nueva(), bl = { color: [244, 240, 228] }, oro = { color: [234, 194, 84] }; P.caja(0, 0, 0, 1.36, 0.16, 1.0, { celda: 'concreto', color: CLARO, uv: [0, 0, 1, 0.15] }); P.caja(0, 0.16, -0.05, 1.12, 0.74, 0.74, { celda: 'azulejo', color: CLARO, uv: [0, 0, 1, 0.66], caras: { arriba: { celda: 'liso', color: [232, 226, 210] } } });
    P.caja(0, 0.9, -0.12, 0.96, 1.02, 0.5, { ...bl, caras: { frente: { celda: 'nicho', color: CLARO, sombra: 1 } } });
    P.cara([[-0.58, 1.92, 0.2], [0.58, 1.92, 0.2], [0, 2.32, 0.2]], { color: [66, 130, 190] }); P.quad([0.58, 1.92, 0.2], [0.58, 1.92, -0.42], [0, 2.32, -0.42], [0, 2.32, 0.2], { celda: 'azulejo', color: CLARO, uv: [0, 0, 0.6, 0.7] }); P.quad([-0.58, 1.92, -0.42], [-0.58, 1.92, 0.2], [0, 2.32, 0.2], [0, 2.32, -0.42], { celda: 'azulejo', color: CLARO, uv: [0, 0, 0.6, 0.7] }); P.cara([[0.58, 1.92, -0.42], [-0.58, 1.92, -0.42], [0, 2.32, -0.42]], bl);
    P.caja(0, 2.3, -0.1, 0.05, 0.32, 0.05, oro); P.caja(0, 2.44, -0.1, 0.22, 0.05, 0.05, oro);
    P.espejo(() => { P.cilindro(0.44, 0.9, 0.22, 0.05, 0.08, 0.14, 5, { color: [204, 104, 60], tapa: { color: [84, 58, 42] } }); for (const y of [0, 90]) carta(P, 0.44, 0.98, 0.22, 0.36, 0.38, y, { ...REC, celda: 'bugambilia', color: CLARO, sombra: 1, uv: [0, 0, 1, 0.8] }); P.cilindro(0.22, 0.9, 0.25, 0.03, 0.03, 0.12, 4, { color: [250, 244, 226] }); P.cilindro(0.22, 1.02, 0.25, 0.025, 0, 0.06, 3, { ...PRENDE, color: [255, 212, 90] }); });
    const c = [ROJO, AMAR, [70, 180, 90], [70, 140, 230]]; for (let i = 0; i < 7; i++) { const t = i / 6; P.cilindro(-0.56 + t * 1.12, 1.94 + (1 - Math.abs(t - 0.5) * 2) * 0.36, 0.23, 0.03, 0, 0.06, 3, { ...PRENDE, color: c[i % 4] }); }
    return cerrar(P);
  },
  papel_picado_calle() {
    const P = nueva(), n = 8, y = (t) => 5.2 - Math.sin(t * Math.PI) * 0.44; for (let i = 0; i < n; i++) { const a = i / n, b = (i + 1) / n, A = -5 + a * 10, B = -5 + b * 10; P.quad([A, y(a) - 0.66, 0], [B, y(b) - 0.66, 0], [B, y(b), 0], [A, y(a), 0], { ...VIENTO, celda: 'papel_picado', color: CLARO, sombra: 1, uv: [0, 0.03, 1, 0.98] }); }
    return cerrar(P);
  },
  kiosco() {
    const P = nueva(30), n = 8, R = 3.1, A = (i, r, y) => { const t = ((i + 0.5) / n) * 2 * Math.PI; return [Math.sin(t) * r, y, Math.cos(t) * r]; }, v = { ...REC, color: [44, 120, 92] }, cr = [238, 222, 176], tj = (i) => ({ color: i % 2 ? [186, 70, 46] : [164, 58, 40] });
    for (let i = 0; i < n; i++) {
      const s = (i + 0.5) / n * 2 * Math.PI, px = Math.sin(s) * (R - 0.2), pz = Math.cos(s) * (R - 0.2), c = Math.cos(s) * 0.09, d = -Math.sin(s) * 0.09;
      P.quad(A(i, R, 0), A(i + 1, R, 0), A(i + 1, R, 0.95), A(i, R, 0.95), { celda: 'piedra_volcanica', color: CLARO, uv: [0, 0, 1, 0.42] });
      // Columna de fierro: dos tiras cruzadas; barandal en todos los lados menos el de la escalera.
      P.quad([px - c, 0.95, pz - d], [px + c, 0.95, pz + d], [px + c, 3.4, pz + d], [px - c, 3.4, pz - d], v); P.quad([px - d, 0.95, pz + c], [px + d, 0.95, pz - c], [px + d, 3.4, pz - c], [px - d, 3.4, pz + c], v);
      if (i !== n - 1) P.quad(A(i, R - 0.2, 0.97), A(i + 1, R - 0.2, 0.97), A(i + 1, R - 0.2, 1.85), A(i, R - 0.2, 1.85), { ...REC, celda: 'uam_reja', color: [110, 255, 220], sombra: 0.95, uv: [0, 0, 1, 0.98] });
      P.quad(A(i, R + 0.12, 3.28), A(i + 1, R + 0.12, 3.28), A(i + 1, R + 0.34, 3.56), A(i, R + 0.34, 3.56), { color: cr }); P.quad(A(i, R + 0.34, 3.56), A(i + 1, R + 0.34, 3.56), A(i + 1, 1.0, 4.5), A(i, 1.0, 4.5), tj(i)); P.quad(A(i, 1.0, 4.5), A(i + 1, 1.0, 4.5), A(i + 1, 1.16, 4.84), A(i, 1.16, 4.84), { color: cr }); P.cara([A(i, 1.16, 4.84), A(i + 1, 1.16, 4.84), [0, 5.7, 0]], tj(i));
    }
    P.cara(Array.from({ length: n }, (_, i) => A(i, R, 0.95)), { celda: 'adoquin_rojo', color: CLARO, uv: Array.from({ length: n }, (_, i) => { const p = A(i, 0.49, 0); return [0.5 + p[0], 0.5 + p[2]]; }) }); P.cara(Array.from({ length: n }, (_, i) => A(n - i, R + 0.12, 3.28)), { color: [196, 176, 134], sombra: 0.72 });
    for (let k = 0; k < 2; k++) P.caja(0, 0, 3.02 + 0.36 * k, 1.8, 0.64 - 0.32 * k, 0.36, { celda: 'concreto', color: CLARO, uv: [0, 0, 1, 0.2], caras: { atras: null } }); P.cilindro(0, 5.62, 0, 0.09, 0, 0.62, 4, { color: [240, 200, 90] });
    return cerrar(P);
  },
  fuente() {
    const P = nueva(), n = 10, A = (i, r, y) => { const t = (i / n) * 2 * Math.PI; return [Math.sin(t) * r, y, Math.cos(t) * r]; }, k = [218, 210, 192], ag = { celda: 'agua', color: CLARO, sombra: 1.05 };
    for (let i = 0; i < n; i++) { P.quad(A(i, 2.02, 0), A(i + 1, 2.02, 0), A(i + 1, 2.0, 0.54), A(i, 2.0, 0.54), { celda: 'piedra_volcanica', color: CLARO, uv: [i % 2 ? 0.5 : 0, 0, i % 2 ? 1 : 0.5, 0.24] }); P.quad(A(i, 2.0, 0.54), A(i + 1, 2.0, 0.54), A(i + 1, 1.64, 0.54), A(i, 1.64, 0.54), { color: k }); P.quad(A(i + 1, 1.64, 0.4), A(i, 1.64, 0.4), A(i, 1.64, 0.54), A(i + 1, 1.64, 0.54), { color: k, sombra: 0.6 }); }
    P.cara(Array.from({ length: n }, (_, i) => A(i, 1.66, 0.42)), { ...ag, uv: Array.from({ length: n }, (_, i) => { const p = A(i, 0.49, 0); return [0.5 + p[0], 0.5 + p[2]]; }) });
    P.cilindro(0, 0.36, 0, 0.28, 0.18, 0.86, 6, { color: k, tapa: false }); P.cilindro(0, 1.2, 0, 0.2, 0.86, 0.24, 8, { color: k, tapa: ag }); P.cilindro(0, 1.44, 0, 0.12, 0.08, 0.42, 5, { color: k });
    // Chorros: uno al centro y seis arcos que caen al plato grande.
    const j = { ...VIENTO, w: 0, color: [214, 238, 246], sombra: 1 }; for (const yaw of [0, 60, 120]) P.con({ yaw }, () => { P.quad([-0.04, 1.84, 0], [0.04, 1.84, 0], [0.02, 2.4, 0], [-0.02, 2.4, 0], j); P.espejo(() => { P.quad([0.8, 1.42, 0], [0.88, 1.42, 0], [1.14, 1.2, 0], [1.08, 1.12, 0], j); P.quad([1.08, 1.12, 0], [1.14, 1.2, 0], [1.34, 0.44, 0], [1.24, 0.44, 0], j); }); });
    return cerrar(P);
  },
  jardinera() {
    const P = nueva(), c = { celda: 'jardinera', color: CLARO }; P.caja(0, 0, 0, 2.2, 0.5, 0.8, { ...c, uv: [0, 0.5, 1, 1], caras: { izq: { uv: [0, 0.5, 0.36, 1] }, der: { uv: [0.6, 0.5, 0.96, 1] }, arriba: { celda: 'tierra', uv: [0, 0, 1, 0.4] } } });
    for (const z of [0.24, -0.24]) P.quad([-1.02, 0.46, z], [1.02, 0.46, z], [1.02, 0.88, z * 1.3], [-1.02, 0.88, z * 1.3], { ...VIENTO, ...c, uv: [0, 0.02, 1, 0.48], sombra: 1 });
    for (const [x, y, k, s] of [[-0.6, 20, 'arbusto', 0.95], [0.62, -15, 'bugambilia', 1.1]]) for (const g of [0, 90]) carta(P, x, 0.46, 0, s, s, y + g, { ...VIENTO, celda: k, color: CLARO, sombra: 1, uv: [0, 0, 1, 0.96] });
    return cerrar(P);
  },
  bandera_asta() {
    const P = nueva(); P.caja(0, 0, 0, 1.6, 0.3, 1.6, { celda: 'concreto', color: CLARO, uv: [0, 0, 1, 0.2] }); P.caja(0, 0.3, 0, 0.9, 0.44, 0.9, { celda: 'piedra_volcanica', color: CLARO, uv: [0, 0, 0.6, 0.3], caras: { arriba: { celda: 'liso', color: CONC } } }); P.cilindro(0, 0.74, 0, 0.1, 0.05, 10.5, 6, { color: [226, 228, 228] }); P.cilindro(0, 11.24, 0, 0.1, 0, 0.2, 5, { color: [240, 200, 90] });
    const n = 5, z = (t) => Math.sin(t * 5.4) * 0.26 * t; for (let i = 0; i < n; i++) { const a = i / n, b = (i + 1) / n, p = (t, y) => [0.06 + t * 3.1, y - t * 0.34, z(t)]; P.quad(p(a, 9.1), p(b, 9.1), p(b, 11.0), p(a, 11.0), { ...VIENTO, celda: 'bandera', color: CLARO, uv: [a, 0, b, 1], sombra: [1, 0.86, 0.96, 1.04, 0.9][i] }); }
    return cerrar(P);
  },
  letras_uam() {
    // Letras turísticas de dos metros: caras de mosaico y cantos de color.
    const P = nueva(30), H = 2.0, f = 0.27, letra = (x0, partes, borde, c, du) => {
      const uv = (p) => [Math.max(0, Math.min(1, du + (p[0] - x0) / 2.6)), Math.max(0, Math.min(1, 1 - p[1] / 2.1))], o = { celda: 'uam_mural', color: CLARO, uv, sombra: 0.98 };
      for (const p of partes) { P.cara(p.map(([x, y]) => [x0 + x, y, f]), o); P.cara(p.map(([x, y]) => [x0 + x, y, -f]).reverse(), { ...o, sombra: 0.88 }); }
      borde.forEach((a, i) => { const b = borde[(i + 1) % borde.length]; if (a[1] < 0.01 && b[1] < 0.01) return; P.quad([x0 + a[0], a[1], f], [x0 + a[0], a[1], -f], [x0 + b[0], b[1], -f], [x0 + b[0], b[1], f], { color: c }); });
    };
    const g = 0.44, w = 1.55, U = [[0.32, 0], [w - 0.32, 0], [w, 0.36], [w, H], [w - g, H], [w - g, 0.52], [w - g - 0.1, 0.42], [g + 0.1, 0.42], [g, 0.52], [g, H], [0, H], [0, 0.36]]; letra(-2.72, [[U[0], U[1], U[2], U[5], U[6], U[7], U[8], U[11]], [U[11], U[8], U[9], U[10]], [U[2], U[3], U[4], U[5]]], U, [222, 48, 44], 0);
    const aw = 1.7, A = [[0, 0], [g, 0], [0.56, 0.42], [aw - 0.56, 0.42], [aw - g, 0], [aw, 0], [1.12, H], [0.58, H]], c = [0.85, 1.42]; letra(-0.88, [[A[0], A[1], c, A[7]], [A[4], A[5], A[6], c], [A[7], c, A[6]], [A[2], A[3], [aw - 0.67, 0.8], [0.67, 0.8]]], A, [250, 184, 40], 0.3);
    { const H3 = [[0.67, 0.8], [aw - 0.67, 0.8], c].map(([x, y]) => [x - 0.88, y]); for (let i = 0; i < 3; i++) { const a = H3[i], b = H3[(i + 1) % 3]; P.quad([b[0], b[1], f], [b[0], b[1], -f], [a[0], a[1], -f], [a[0], a[1], f], { color: [226, 160, 34] }); } }
    const m = 1.8, M = [[0, 0], [g, 0], [g, 1.1], [m / 2, 0.42], [m - g, 1.1], [m - g, 0], [m, 0], [m, H], [m - g, H], [m / 2, 1.12], [g, H], [0, H]]; letra(1.0, [[M[0], M[1], M[2], M[10], M[11]], [M[5], M[6], M[7], M[8], M[4]], [M[2], M[3], M[9], M[10]], [M[3], M[4], M[8], M[9]]], M, [40, 124, 204], 0.12);
    return cerrar(P);
  },
  escultura() {
    // Aro de acero rojo que se tuerce sobre sí mismo, facetado como las esculturas geométricas de los setenta. Invento propio.
    const P = nueva(12), n = 10, A = (i, j) => { const a = (i / n) * 2 * Math.PI, f = a + j * Math.PI / 2 + Math.PI / 4, q = 1.5 + Math.cos(f) * 0.6; return [Math.cos(a) * q, 2.3 + Math.sin(a) * q, Math.sin(f) * 0.6]; };
    P.caja(0, 0, 0, 3.4, 0.36, 2.4, { celda: 'piedra_volcanica', color: CLARO, uv: [0, 0, 1, 0.14], caras: { arriba: { celda: 'muro_blanco', color: [198, 192, 180], uv: [0, 0, 1, 0.7] } } });
    for (let i = 0; i < n; i++) for (let j = 0; j < 4; j++) P.quad(A(i + 1, j), A(i + 1, j + 1), A(i, j + 1), A(i, j), { color: j % 2 ? [236, 58, 42] : [200, 36, 30] });
    return cerrar(P);
  },
  porteria() {
    const P = nueva(), b = { color: [248, 248, 244] }, x = 3.66, h = 2.44, z = -1.6, red = { ...REC, celda: 'malla', color: CLARO, sombra: 1 }; P.espejo(() => { P.tubo([x, 0, 0], [x, h + 0.05, 0], 0.07, 4, b); { const t = 0.05, y = h + 0.05; P.quad([x - t, y, t], [x + t, y, t], [x + t, y, -t], [x - t, y, -t], b); } vara(P, [x, 0, z], [x, 1.9, -0.9], 0.035, { color: GALV }); vara(P, [x, h, 0], [x, 1.9, -0.9], 0.035, { color: GALV }); P.cara([[x - 0.03, 0, 0], [x - 0.03, 0, z], [x - 0.03, 1.9, -0.9], [x - 0.03, h, 0]], { ...red, uv: [[0, 1], [0.8, 1], [0.45, 0.1], [0, 0]] }); });
    P.tubo([-x, h, 0], [x, h, 0], 0.07, 4, b); for (let i = 0; i < 3; i++) { const a = -x + i * 2.44, c = a + 2.44; P.quad([a, 0, z + 0.04], [c, 0, z + 0.04], [c, 1.9, -0.86], [a, 1.9, -0.86], red); P.quad([a, 1.86, -0.9], [c, 1.86, -0.9], [c, h - 0.04, 0], [a, h - 0.04, 0], { ...red, uv: [0, 0, 1, 0.45] }); }
    return cerrar(P);
  },
  canasta() {
    const P = nueva(), g = { color: [52, 92, 150] }, m = { color: ROJO, sombra: 0.95 }; P.cilindro(0, 0, -1.2, 0.11, 0.09, 3.0, 6, g); P.tubo([0, 2.95, -1.2], [0, 3.35, -0.1], 0.07, 4, g); P.tubo([0, 2.3, -1.2], [0, 3.0, -0.12], 0.045, 3, g);
    P.caja(0, 2.9, -0.06, 1.8, 1.05, 0.05, { color: [246, 244, 236], caras: { abajo: {} } }); const q = (x0, y0, x1, y1) => P.quad([x0, y0, -0.01], [x1, y0, -0.01], [x1, y1, -0.01], [x0, y1, -0.01], m); q(-0.32, 3.05, 0.32, 3.11); q(-0.32, 3.46, 0.32, 3.52); q(-0.32, 3.11, -0.26, 3.46); q(0.26, 3.11, 0.32, 3.46);
    const n = 8, A = (i, r, y) => { const t = (i / n) * 2 * Math.PI; return [Math.sin(t) * r, y, 0.3 + Math.cos(t) * r]; }; for (let i = 0; i < n; i++) { P.quad(A(i, 0.24, 3.02), A(i + 1, 0.24, 3.02), A(i + 1, 0.24, 3.07), A(i, 0.24, 3.07), { ...REC, color: NARANJA }); P.quad(A(i, 0.14, 2.6), A(i + 1, 0.14, 2.6), A(i + 1, 0.23, 3.02), A(i, 0.23, 3.02), { ...REC, celda: 'malla', color: CLARO, uv: [i / n, 0, (i + 1) / n, 0.4], sombra: 1 }); }
    return cerrar(P);
  },
  bafles() {
    const P = nueva(), c = { color: [50, 50, 55] }, foco = { ...PRENDE, celda: 'bocina', color: CLARO }, b = (x, y, sx, sy, sz = 0.8) => P.caja(x, y, 0, sx, sy, sz, { ...c, caras: { frente: foco } });
    b(-0.74, 0, 1.44, 1.16); b(0.74, 0, 1.44, 1.16); b(-0.98, 1.16, 0.96, 0.96, 0.7); b(0, 1.16, 0.96, 0.96, 0.7); b(0.98, 1.16, 0.96, 0.96, 0.7); P.caja(0, 2.12, 0, 1.5, 0.9, 0.4, { ...c, caras: { frente: { ...PRENDE, celda: 'anuncio_sonidero', color: CLARO, uv: [0, 0, 1, 0.62] } } }); cartel(P, -1, 0, 0.5, -0.42, 1.1, 1.2, 'anuncio_sonidero');
    [[255, 70, 60], [90, 226, 110], [80, 150, 255], [255, 200, 60]].forEach((q, i) => { const x = [-1.25, -0.95, 0.95, 1.25][i]; P.caja(x, 2.12, 0.05, 0.22, 0.22, 0.26, { color: NEG, caras: { frente: { ...PRENDE, color: q }, abajo: null } }); });
    halo(P, 0, 1.75, 0.6, 1.7, 0, 0.5); return cerrar(P);
  },
  llantas() {
    const P = nueva(64), n = 7, g = { color: [52, 52, 56] };
    // Pila de tres: una sola piel con cinturas, sin rendijas entre llanta y llanta.
    const L = [[0, 0.3, 0, 0, 0.7], [0.11, 0.35, 0, 0, 1], [0.215, 0.305, 0.015, 0.015, 0.55], [0.325, 0.35, 0.03, 0.03, 1], [0.43, 0.305, 0.01, 0.01, 0.55], [0.54, 0.35, -0.02, -0.02, 1], [0.64, 0.31, -0.02, -0.02, 0.95]], A = (k, i) => { const t = (i / n) * 2 * Math.PI, [y, r, x, z, f] = L[k]; return [-0.32 + x + Math.sin(t) * r, y, z + Math.cos(t) * r, f]; };
    for (let k = 0; k < 6; k++) for (let i = 0; i < n; i++) P.quad(A(k, i), A(k, i + 1), A(k + 1, i + 1), A(k + 1, i), g); costado(P, -0.34, 0.64, -0.02, 0.31, 0.03, n);
    P.con({ x: 0.24, y: 0.35, z: 0.07, roll: -76 }, () => { P.cilindro(0, -0.1, 0, 0.335, 0.335, 0.2, n, { ...g, tapa: false }); costado(P, 0, 0.1, 0, 0.335, 0.03, n); P.con({ roll: 180 }, () => costado(P, 0, 0.1, 0, 0.335, 0.03, n)); });
    return cerrar(P);
  },
  huacales() {
    // Huacales de tablitas: fondo oscuro y dos tablas por lado.
    const P = nueva(), h = (x, y, z, yaw, fruta, c) => P.con({ x, y, z, yaw }, () => {
      for (let k = 0; k < 4; k++) P.con({ yaw: k * 90 }, () => { const a = k % 2 ? 0.215 : 0.32, d = k % 2 ? 0.32 : 0.215; P.quad([-a, 0, d - 0.02], [a, 0, d - 0.02], [a, 0.32, d - 0.02], [-a, 0.32, d - 0.02], { color: [84, 58, 38], sombra: 0.7 }); for (const [b, t] of [[0.02, 0.13], [0.19, 0.13]]) P.quad([-a, b, d], [a, b, d], [a, b + t, d], [-a, b + t, d], { celda: 'madera', color: c, uv: tabla((k * 2 + (b > 0.1 ? 1 : 0)) % 8) }); });
      P.quad([-0.32, 0.32, 0.215], [0.32, 0.32, 0.215], [0.32, 0.32, -0.215], [-0.32, 0.32, -0.215], { celda: 'huacal', color: fruta });
    });
    h(-0.35, 0, 0, 4, CLARO, [255, 236, 200]); h(0.37, 0, 0.04, -7, [120, 255, 200], [255, 220, 176]); h(0.0, 0.33, 0, 10, [255, 92, 110], [255, 240, 210]); h(-0.03, 0.66, 0.02, -4, CLARO, [255, 226, 186]); return cerrar(P);
  },
  bulto_basura() {
    const P = nueva(70), b = (x, z, r, h, c, g) => { P.cilindro(x, 0, z, r * 0.9, r, h * 0.36, 6, { color: c, tapa: false, giro: g }); P.cilindro(x, h * 0.36, z, r, r * 0.24, h * 0.46, 6, { color: c.map((q) => q * 1.2), tapa: false, giro: g }); P.cilindro(x, h * 0.8, z, r * 0.23, r * 0.42, h * 0.2, 5, { color: c.map((q) => q * 1.6), giro: g, tapa: { color: c.map((q) => q * 1.1) } }); };
    b(-0.28, 0, 0.35, 0.68, [48, 48, 54], 0.2); b(0.3, 0.08, 0.31, 0.58, [58, 60, 68], 0.5); b(0.04, -0.3, 0.3, 0.62, [66, 100, 78], 0.1); P.con({ x: 0.06, z: 0.36, yaw: 24 }, () => P.caja(0, 0, 0, 0.38, 0.22, 0.26, { color: [196, 152, 100], caras: { arriba: { color: [120, 88, 56] } } }));
    return cerrar(P);
  },
  coche_tapado() {
    // Coche que lleva años tapado: lona gris amarrada con mecate, llantas ponchadas y tabiques encima.
    const P = nueva(62), c = { color: [188, 194, 198] };
    const bajo = [[0.62, 0.2, 2.12], [0.88, 0.24, 1.86], [0.91, 0.36, 1.34], [0.92, 0.22, 0.6], [0.92, 0.3, -0.3], [0.92, 0.38, -1.2], [0.89, 0.24, -1.8], [0.64, 0.22, -2.14]], medio = [[0.64, 0.72, 2.06], [0.86, 0.84, 1.7], [0.88, 0.92, 0.9], [0.87, 0.98, -0.5], [0.87, 0.98, -1.5], [0.7, 0.92, -2.12]];
    const alto = [[0.56, 0.84, 2.0], [0.66, 0.94, 1.5], [0.68, 1.02, 0.92], [0.58, 1.42, 0.08], [0.58, 1.46, -0.8], [0.68, 1.08, -1.6], [0.6, 1.0, -2.06]], eje = [[0, 0.88, 2.04], [0, 0.98, 1.5], [0, 1.07, 0.92], [0, 1.5, 0.04], [0, 1.53, -0.8], [0, 1.12, -1.62], [0, 1.03, -2.1]], s = (l) => l.map((p) => [...p, 0.8]);
    P.espejo(() => { P.coser(s(bajo), medio, c); P.coser(medio, alto, c); P.coser(alto, eje, c); P.cara([[0, 0.24, 2.16, 0.8], s(bajo)[0], medio[0], alto[0], eje[0]], c); P.cara([s(bajo)[7], [0, 0.26, -2.18, 0.8], eje[6], alto[6], medio[5]], c); for (const z of [1.34, -1.2]) P.disco(0.88, 0.28, z, 0.28, 8, 'x', { celda: 'llanta', color: [210, 206, 196] }); });
    P.caja(0, 0.1, 0, 1.6, 0.2, 3.7, { color: [22, 22, 24], sombra: 0.7, caras: { arriba: null } });
    // Mecates: siguen el lomo de la lona dos centímetros por encima.
    for (const l of [[[0.93, 0.3, 0.98], [0.9, 0.93, 0.98], [0.7, 1.04, 0.96], [0, 1.09, 0.96]], [[0.93, 0.36, -1.02], [0.9, 1.0, -1.02], [0.62, 1.36, -1.04], [0, 1.42, -1.04]]]) P.espejo(() => { for (let i = 0; i < 3; i++) { const [a, b] = [l[i], l[i + 1]], d = 0.022; P.quad([a[0], a[1], a[2] + d], [a[0], a[1], a[2] - d], [b[0], b[1], b[2] - d], [b[0], b[1], b[2] + d], { ...REC, color: [92, 70, 48], sombra: 0.95 }); } });
    P.caja(0.3, 0.99, 1.3, 0.26, 0.13, 0.2, { celda: 'tabique', color: CLARO, uv: [0, 0, 0.3, 0.2] }); P.caja(-0.24, 1.49, -0.4, 0.26, 0.13, 0.2, { celda: 'tabique', color: CLARO, uv: [0, 0, 0.3, 0.2] });
    return cerrar(P);
  },
  barda_block() {
    const P = nueva(), h = 2.4, k = { celda: 'concreto', color: [236, 232, 222] }; for (const s of [0, 180]) P.con({ yaw: s }, () => { for (const x of [-1, 1]) P.quad([x - 1, 0, 0.08, 0.86], [x + 1, 0, 0.08, 0.86], [x + 1, h, 0.08], [x - 1, h, 0.08], { celda: 'block', color: CLARO, sombra: s ? 0.82 : 0.94 }); P.quad([-2, 0, 0.1], [-1.8, 0, 0.1], [-1.8, h, 0.1], [-2, h, 0.1], { ...k, uv: [0, 0, 0.15, 1] }); P.quad([-1.8, 0, 0.1], [-1.8, 0, 0.08], [-1.8, h, 0.08], [-1.8, h, 0.1], { ...k, uv: [0, 0, 0.05, 1] }); });
    P.quad([-2, h, 0.1], [2, h, 0.1], [2, h, -0.1], [-2, h, -0.1], { ...k, uv: [0, 0, 1, 0.1] }); P.espejo(() => P.quad([2, 0, 0.1], [2, 0, -0.1], [2, h, -0.1], [2, h, 0.1], { ...k, uv: [0, 0, 0.15, 1] }));
    // Vidrios de botella en el canto.
    for (let i = 0; i < 14; i++) { const x = -1.85 + i * 0.285, a = 0.06 + (i * 7 % 3) * 0.012; P.cara([[x - a, h, 0], [x + a, h, 0.02], [x + a * 0.3, h + 0.15 + (i * 5 % 4) * 0.025, 0.01]], { ...REC, color: [[74, 146, 84], [150, 96, 50], [150, 190, 180]][i % 3], sombra: 1 }); }
    return cerrar(P);
  },
  reja_zaguan() {
    const P = nueva(), r = { color: [168, 42, 34] }; for (const x of [-1.6, 1.6]) { P.caja(x, 0, 0, 0.28, 2.5, 0.28, { celda: 'muro_blanco', color: [250, 204, 146], uv: [0, 0, 0.12, 1], caras: { arriba: null } }); P.caja(x, 2.5, 0, 0.36, 0.09, 0.36, { color: [186, 82, 52] }); }
    for (const x of [-0.73, 0.73]) P.quad([x - 0.71, 0.1, 0], [x + 0.71, 0.1, 0], [x + 0.71, 2.34, 0], [x - 0.71, 2.34, 0], { ...REC, celda: 'reja_roja', color: CLARO, sombra: 1 });
    for (const x of [-0.73, 0.73]) P.caja(x, 0.08, 0, 1.38, 0.72, 0.05, { ...r, caras: { izq: null, der: null } }); P.caja(0.08, 1.02, 0, 0.14, 0.2, 0.12, { color: [58, 58, 62], caras: { izq: null } });
    return cerrar(P);
  },

  // ── Vegetación ─────────────────────────────────────────────────────────────
  arbol_fresno: () => arbol({ celda: 'fresno', uv: [0, 0, 1, 0.76], y0: 1.95, y1: 7.7, ancho: 7.2, falda: [0.3, 0.2], fork: 2.7, tronco: { r: 0.23, r2: 0.16, color: [122, 92, 68] }, domos: [[3.5, 3.3, 2.2, 0.98]] }),
  arbol_jacaranda: () => arbol({ celda: 'jacaranda', uv: [0, 0.02, 1, 0.8], y0: 1.8, y1: 7.6, ancho: 7.4, falda: [0, 0.3], fork: 2.7, tronco: { r: 0.22, r2: 0.16, color: [112, 90, 80] }, domos: [[3.6, 3.4, 3.1, 1]] }),
  arbol_palmera: () => arbol({ celda: 'palmera', uv: [0.1, 0.06, 0.9, 0.62], y0: 5.3, y1: 9.0, ancho: 5.3, fork: 7.6, tronco: { r: 0.23, r2: 0.15, color: [142, 114, 84], dx: 0.35 }, domos: [[7.15, 2.55, 0.95, 1]] }),
  arbol_eucalipto: () => arbol({ celda: 'eucalipto', uv: [0.21, 0.02, 0.81, 0.74], y0: 2.6, y1: 10, ancho: 5.4, fork: 5.4, tronco: { r: 0.21, r2: 0.12, color: [216, 206, 184] }, domos: [[3.7, 1.5, 3.4, 0.92], [6.3, 1.65, 3.2, 1.02, 0.5]] }),
  arbol_colorin: () => arbol({ celda: 'colorin', uv: [0, 0, 1, 0.78], y0: 1.25, y1: 5.6, ancho: 5.6, falda: [0, 0.3], fork: 1.95, tronco: { r: 0.19, r2: 0.15, color: [160, 136, 110] }, domos: [[2.6, 2.6, 1.8, 1]] }),
  arbol_pirul: () => arbol({ celda: 'pirul', uv: [0, 0.1, 1, 0.82], y0: 1.35, y1: 6.7, ancho: 7.0, fork: 2.6, tronco: { r: 0.24, r2: 0.17, color: [132, 108, 86] }, domos: [[3.4, 3.2, 2.1, 0.98]] }),
  arbusto: () => mata('arbusto', 1.35, 1.3, 3, { extra: (P) => domo(P, 0, 0.45, 0.62, 0.62, 'arbusto', HOJA.arbusto) }),
  bugambilia: () => mata('bugambilia', 2.9, 2.8, 3, { extra: (P) => domo(P, 0, 1.2, 1.3, 1.2, 'bugambilia', HOJA.bugambilia) }),
  maguey: () => mata('maguey', 2.0, 1.26, 3, { quieta: true, uv: [0, 0.37, 1, 1] }),
  nopal: () => mata('nopal', 1.9, 1.6, 3, { quieta: true, uv: [0, 0.2, 1, 1] }),
  seto() {
    const P = nueva(), s = { celda: 'seto', color: CLARO }; P.caja(0, 0, 0, 2.0, 0.92, 0.7, { ...s, uv: [0, 0.1, 1, 1], caras: { izq: { uv: [0, 0.1, 0.35, 1] }, der: { uv: [0, 0.1, 0.35, 1] }, arriba: { uv: [0, 0.15, 1, 0.5], sombra: 1.05 } } });
    for (const z of [0.3, -0.3]) P.quad([-1.0, 0.88, z], [1.0, 0.88, z], [1.0, 1.06, z], [-1.0, 1.06, z], { ...REC, ...s, uv: [0, 0, 1, 0.16], sombra: 1 });
    return cerrar(P);
  },
};

// ── Recogibles: chicos, flotan con la base en y = 0.3 ────────────────────────
const F = 0.3;
/** Giran sin parar: luz casi pareja y viva, igual por los cuatro lados. */
const brillo = (n) => 0.93 + 0.13 * n[1] - 0.09 * Math.abs(n[0]);
const chico = (angulo = 50) => new Pieza(0.004, { luz: brillo, angulo });
export const RECOGIBLES = {
  dinero() {
    // Tres fajos cruzados con su faja de papel.
    const P = chico(), v = { color: [98, 176, 98] };
    for (let i = 0; i < 3; i++) P.con({ y: F + i * 0.095, yaw: [-16, 12, -4][i] }, () => { P.caja(0, 0, 0, 0.5, 0.085, 0.26, { ...v, caras: { abajo: i ? null : {}, arriba: { color: [134, 208, 126] } } }); P.caja(0, 0, 0, 0.12, 0.1, 0.3, { color: [252, 236, 178], caras: { izq: null, der: null } }); });
    return cerrar(P);
  },
  botiquin() {
    const P = chico(), g = { color: [84, 88, 92] }, v = { color: [30, 158, 88], sombra: 0.98 }; P.caja(0, F, 0, 0.52, 0.38, 0.2, { color: [250, 250, 246], caras: { abajo: {} } });
    for (const s of [1, -1]) { cartel(P, s, 0, F + 0.06, s * 0.12, 0.1, 0.27, 'liso', undefined, v); cartel(P, s, 0, F + 0.145, s * 0.12, 0.27, 0.1, 'liso', undefined, v); }
    for (const x of [-0.1, 0.1]) P.caja(x, F + 0.38, 0, 0.04, 0.07, 0.05, { ...g, caras: { arriba: null } }); P.caja(0, F + 0.44, 0, 0.24, 0.04, 0.05, { ...g, caras: { abajo: {} } }); return cerrar(P);
  },
  mochila() {
    const P = chico(60), c = { color: [46, 98, 190] }, n = { color: [30, 38, 62] };
    P.espejo(() => { P.quad([0, F, 0.13], [0.18, F, 0.1], [0.19, F + 0.38, 0.09], [0, F + 0.4, 0.12], c); P.quad([0.18, F, 0.1], [0.19, F, -0.1], [0.19, F + 0.38, -0.09], [0.19, F + 0.38, 0.09], c); P.quad([0, F + 0.4, 0.12], [0.19, F + 0.38, 0.09], [0.12, F + 0.52, -0.02], [0, F + 0.54, 0], c); P.quad([0, F + 0.54, 0], [0.12, F + 0.52, -0.02], [0.12, F + 0.52, -0.05], [0, F + 0.54, -0.06], c); P.quad([0.19, F + 0.38, 0.09], [0.19, F + 0.38, -0.09], [0.12, F + 0.52, -0.05], [0.12, F + 0.52, -0.02], c); P.cara([[0.19, F, -0.1], [0, F, -0.12], [0, F + 0.54, -0.06], [0.12, F + 0.52, -0.05], [0.19, F + 0.38, -0.09]], c); P.quad([0.13, F + 0.04, -0.13], [0.06, F + 0.04, -0.13], [0.06, F + 0.44, -0.1], [0.13, F + 0.44, -0.1], n); P.quad([0, F, -0.12], [0.19, F, -0.1], [0.18, F, 0.1], [0, F, 0.13], n); });
    P.caja(0, F + 0.05, 0.14, 0.26, 0.2, 0.08, { color: [246, 164, 44], caras: { atras: null, abajo: {} } }); cartel(P, 1, 0, F + 0.18, 0.2, 0.26, 0.03, 'liso', undefined, n); P.caja(0, F + 0.52, -0.03, 0.12, 0.06, 0.04, { ...n, caras: { izq: null, der: null } }); return cerrar(P);
  },
  coleccionable() {
    const P = chico(20), pts = Array.from({ length: 10 }, (_, i) => { const t = i * Math.PI / 5, r = i % 2 ? 0.13 : 0.31; return [Math.sin(t) * r, F + 0.3 + Math.cos(t) * r]; }), c = { color: [255, 208, 56] };
    for (let i = 0; i < 10; i++) { const a = pts[i], b = pts[(i + 1) % 10]; P.cara([[b[0], b[1], 0], [a[0], a[1], 0], [0, F + 0.3, 0.1]], c); P.cara([[a[0], a[1], 0], [b[0], b[1], 0], [0, F + 0.3, -0.1]], c); }
    return cerrar(P);
  },
  arma_bate() {
    const P = chico(); P.con({ y: F + 0.02, x: -0.2, roll: -38 }, () => { P.cilindro(0, 0, 0, 0.036, 0.036, 0.03, 6, { color: NEG, base: true }); P.cilindro(0, 0.03, 0, 0.02, 0.022, 0.2, 6, { color: [66, 66, 72], tapa: false }); P.cilindro(0, 0.23, 0, 0.022, 0.05, 0.26, 6, { color: [214, 154, 84], tapa: false }); P.cilindro(0, 0.49, 0, 0.05, 0.044, 0.24, 6, { color: [228, 168, 94] }); }); return cerrar(P);
  },
  llave() {
    // Anillo de sección triangular (cierra con pocas caras), tija y dos dientes.
    const P = chico(20), c = { color: [252, 206, 66] }, n = 6, A = (i, r, z) => { const t = ((i + 0.5) / n) * 2 * Math.PI; return [Math.cos(t) * r, F + 0.46 + Math.sin(t) * r, z]; };
    for (let i = 0; i < n; i++) { P.quad(A(i, 0.16, 0), A(i + 1, 0.16, 0), A(i + 1, 0.075, 0.035), A(i, 0.075, 0.035), c); P.quad(A(i + 1, 0.16, 0), A(i, 0.16, 0), A(i, 0.075, -0.035), A(i + 1, 0.075, -0.035), c); P.quad(A(i, 0.075, -0.035), A(i, 0.075, 0.035), A(i + 1, 0.075, 0.035), A(i + 1, 0.075, -0.035), { ...c, ao: 0.8 }); }
    P.caja(0, F, 0, 0.07, 0.36, 0.05, { ...c, caras: { arriba: null } }); for (const [y, l] of [[0.02, 0.1], [0.12, 0.08]]) P.caja(0.03 + l / 2, F + y, 0, l, 0.05, 0.05, { ...c, caras: { izq: null } }); return cerrar(P);
  },
  comida() {
    // Plato con dos tacos doblados: tortilla a los lados y el relleno asomando arriba.
    const P = chico(40), n = 5, taco = (z) => {
      const A = (i, r, d) => { const t = (i / n) * Math.PI; return [-Math.cos(t) * r * 1.25, F + 0.06 + Math.sin(t) * r, z + d]; }, W = (i) => 0.02 + 0.05 * Math.sin((i / n) * Math.PI), L = [0, 1, 2, 3, 4, 5];
      P.cara(L.map((i) => A(i, 0.18, W(i))).reverse(), { color: [252, 210, 112] }); P.cara(L.map((i) => A(i, 0.18, -W(i))), { color: [252, 210, 112] });
      const c = [[96, 172, 66], [222, 62, 42], [158, 88, 46], [96, 172, 66], [246, 240, 224]]; for (let i = 0; i < n; i++) P.quad(A(i, 0.18, W(i)), A(i + 1, 0.18, W(i + 1)), A(i + 1, 0.18, -W(i + 1)), A(i, 0.18, -W(i)), { color: c[i] });
    };
    P.cilindro(0, F, 0, 0.19, 0.31, 0.05, 7, { color: [66, 146, 200], tapa: { color: [232, 240, 244] }, base: true }); taco(0.1); taco(-0.1); return cerrar(P);
  },
  refresco() {
    const P = chico(), v = { color: [250, 134, 34] }, n = 6; P.cilindro(0, F, 0, 0.09, 0.1, 0.1, n, { ...v, tapa: false, base: true }); P.cilindro(0, F + 0.1, 0, 0.1, 0.1, 0.13, n, { color: [38, 108, 200], tapa: false }); P.cilindro(0, F + 0.23, 0, 0.1, 0.036, 0.17, n, { ...v, tapa: false }); P.cilindro(0, F + 0.4, 0, 0.036, 0.036, 0.1, n, { color: [240, 240, 234] }); return cerrar(P);
  },
  caja_misterio() {
    const P = chico(), c = { color: [255, 216, 66], sombra: 1 }; P.caja(0, F, 0, 0.5, 0.5, 0.5, { color: [160, 66, 204], caras: { abajo: {} } });
    for (let k = 0; k < 4; k++) P.con({ yaw: k * 90, y: F }, () => { const q = (a, b, d, e) => P.quad([a, b, 0.265], [d, b, 0.265], [d, e, 0.265], [a, e, 0.265], c); q(-0.14, 0.35, 0.14, 0.43); q(0.06, 0.25, 0.14, 0.35); q(-0.04, 0.18, 0.14, 0.25); q(-0.04, 0.06, 0.04, 0.13); }); return cerrar(P);
  },
  flecha_objetivo() {
    const P = chico(20), c = { color: [255, 208, 40] }, d = { color: [236, 168, 24] }, z = 0.15, S = [[0, 0], [0.44, 0.52], [0.2, 0.52], [0.2, 1.2], [-0.2, 1.2], [-0.2, 0.52], [-0.44, 0.52]];
    P.cara(S.map(([x, y]) => [x, F + y, z]), c); P.cara(S.map(([x, y]) => [x, F + y, -z]).reverse(), c); S.forEach((a, i) => { const b = S[(i + 1) % S.length]; P.quad([a[0], F + a[1], z], [a[0], F + a[1], -z], [b[0], F + b[1], -z], [b[0], F + b[1], z], d); }); return cerrar(P);
  },
  aro_objetivo() {
    const P = chico(), n = 16, A = (i, r, f) => { const t = (i / n) * 2 * Math.PI; return [Math.sin(t) * r, 0.05, Math.cos(t) * r, f]; }, o = { ...LUZ, color: [255, 210, 60], uv: [0.5, 0.5, 0.5, 0.5] };
    for (let i = 0; i < n; i++) { P.quad(A(i, 1.5, 1), A(i + 1, 1.5, 1), A(i + 1, 0.95, 0), A(i, 0.95, 0), o); } return cerrar(P);
  },
};
