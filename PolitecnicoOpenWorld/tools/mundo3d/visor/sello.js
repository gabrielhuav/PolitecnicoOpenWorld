// Le quita a una malla de un .p3d la luz con la que viene pintada y le guarda la normal en `w`. Es la misma cuenta que Normal3d.kt y
// PaqueteP3d.kt del juego: si cambia allá, cambia aquí. Lo usan el visor y previa_ciudad.mjs.
const PASO = 16, { abs, max, min, floor, round, hypot } = Math, signo = (v) => (v < 0 ? -1 : 1);
export const MUNDO = 31, ACTOR = 15;
const NORMAL = 0, VENTANA = 1, ENCENDIDO = 2, APAGADA = 4, FRIA = 5;

/** Normal -> octaedro de (pasos * 2 + 1) por lado. */
export function pegar(nx, ny, nz, pasos) {
  const l = abs(nx) + abs(ny) + abs(nz);
  if (l < 1e-9) return pasos + pasos * 2 * (pasos + 1);
  let a = nx / l, b = nz / l;
  if (ny < 0) { const x = a; a = (1 - abs(b)) * signo(x); b = (1 - abs(x)) * signo(b); }
  return floor(a * pasos + 0.5) + pasos + (floor(b * pasos + 0.5) + pasos) * 2 * (pasos + 1);
}
export function abrir(q, pasos) {
  const lado = 2 * (pasos + 1); let a = (q % lado - pasos) / pasos, b = (floor(q / lado) - pasos) / pasos; const y = 1 - abs(a) - abs(b);
  if (y < 0) { const x = a; a = (1 - abs(b)) * signo(x); b = (1 - abs(x)) * signo(b); }
  const l = hypot(a, y, b); return [a / l, y / l, b / l];
}

/** Las fórmulas con que cada archivo pintó su luz (LuzPs1 en AtlasPs1.kt). */
export const cara = (x, y, z) => 0.56 + 0.44 * max(0, x * -0.448991 + y * 0.778251 + z * 0.439013) + 0.05 * max(0, y);
export const movil = (x, y, z) => 0.66 + 0.34 * max(0, y) - 0.2 * max(0, -y) + (1 - abs(y)) * (0.09 * abs(x) + 0.05 * max(0, z));
export const objeto = (x, y, z) => 0.5 * cara(x, y, z) + 0.5 * movil(x, y, z);
export const persona = (x, y, z) => 0.82 + 0.20 * max(0, y) - 0.24 * max(0, -y) + 0.10 * max(0, z) + 0.08 * max(0, -z) - 0.05 * x;

/** `Azar` de Matematica3d.kt: un número de 0 a 99. */
function azar100(semilla) {
  const u = (v) => BigInt.asUintN(64, v), G = -7046029254386353131n; let s = u(semilla * G + 0x632BE59BD9B4E019n + G), z = s;
  z = u((z ^ (z >> 30n)) * -4658895280553007687n); z = u((z ^ (z >> 27n)) * -7723592293110705685n); z ^= z >> 31n;
  return min(99, floor(Number(z >> 40n) / 16777216 * 100));
}
/** Qué ventana está prendida de noche (Ventanas3d en Normal3d.kt). */
export function ventana(x, y, z) {
  const c = (v) => BigInt(floor(v / 3.1)), n = azar100(BigInt.asIntN(64, (c(x) * 73856093n) ^ (c(y * 1.3) * 19349663n) ^ (c(z) * 83492791n)));
  const k = y < 2.6 ? 42 : 30; return n < k ? VENTANA : n < k + 9 ? FRIA : APAGADA;
}

/** [datos] = Uint8Array del bloque binario del paquete. */
export function sellar(cabecera, datos, pintada = movil) {
  if (cabecera.sellado) return;
  const d = new DataView(datos.buffer, datos.byteOffset, datos.byteLength), p16 = (o) => d.getInt16(o, true), u16 = (o) => d.getUint16(o, true);
  const aclarar = (o, k) => { for (let i = 12; i < 15; i++) datos[o + i] = min(255, max(0, round(datos[o + i] * k))); };
  const normales = (q) => {
    const n = new Float64Array(q.nv * 3);
    for (let t = 0; t < q.ni - 2; t += 3) {
      const i = [0, 1, 2].map((k) => u16(q.i + (t + k) * 2)), [a, b, c] = i.map((k) => [0, 2, 4].map((e) => p16(q.v + k * PASO + e)));
      const ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2], vx = c[0] - a[0], vy = c[1] - a[1], vz = c[2] - a[2], x = uy * vz - uz * vy, y = uz * vx - ux * vz, z = ux * vy - uy * vx;
      for (const k of i) {
        const o = k * 3, punto = n[o] * x + n[o + 1] * y + n[o + 2] * z;
        if (punto < 0 && punto * punto > 0.06 * (n[o] ** 2 + n[o + 1] ** 2 + n[o + 2] ** 2) * (x * x + y * y + z * z)) continue;
        n[o] += x; n[o + 1] += y; n[o + 2] += z;
      }
    }
    for (let o = 0; o < n.length; o += 3) { const l = hypot(n[o], n[o + 1], n[o + 2]); if (l < 1e-12) { n[o] = 0; n[o + 1] = 1; n[o + 2] = 0; } else { n[o] /= l; n[o + 1] /= l; n[o + 2] /= l; } }
    return n;
  };
  for (const q of cabecera.zonas || []) {
    const n = normales(q), hecho = new Uint8Array(q.nv);
    for (let t = 0; t < q.ni - 2; t += 3) {
      const i = [0, 1, 2].map((k) => u16(q.i + (t + k) * 2));
      if (i.some((k) => hecho[k] || u16(q.v + k * PASO + 6) !== VENTANA)) continue;
      const m = [0, 2, 4].map((e) => i.reduce((s, k) => s + p16(q.v + k * PASO + e), 0) / 3 * q.escala), w = ventana(q.x + m[0], m[1], q.z + m[2]);
      for (const k of i) { d.setUint16(q.v + k * PASO + 6, w, true); hecho[k] = 1; }
    }
    for (let k = 0; k < q.nv; k++) {
      const o = q.v + k * PASO, w = u16(o + 6) & 7, x = n[k * 3], y = n[k * 3 + 1], z = n[k * 3 + 2];
      if (w !== ENCENDIDO) aclarar(o, 1 / cara(x, y, z));
      d.setUint16(o + 6, w | (pegar(x, y, z, MUNDO) << 3), true);
    }
  }
  pisos(cabecera.zonas || [], datos, d, aclarar);
  for (const q of cabecera.modelos || []) {
    if (!q.nv) continue;
    const n = normales(q), coche = (q.huesos || []).length >= 8;
    for (let k = 0; k < q.nv; k++) {
      const o = q.v + k * PASO, h = u16(o + 6) & 15, x = n[k * 3], y = n[k * 3 + 1], z = n[k * 3 + 2];
      if (!coche || h < 4) aclarar(o, 1 / pintada(x, y, z));
      datos[o + 15] = !coche ? 0 : h === 1 ? 70 : h === 0 && datos[o + 14] > datos[o + 12] + 9 && datos[o + 13] > datos[o + 12] + 3 ? 220 : 0;
      d.setUint16(o + 6, h | (pegar(x, y, z, ACTOR) << 4), true);
    }
  }
  cabecera.sellado = true;
}

/** Al piso del campus se le deja solo una parte de la sombra de sol que traía pintada. 80 = celda `liso`. */
function pisos(zonas, datos, d, aclarar) {
  const claro = new Map();
  for (const vuelta of [0, 1]) for (const q of zonas) {
    const hecho = new Uint8Array(q.nv);
    for (const c of [0, 1]) {
      const [a, n] = q.capas[c] || [0, 0];
      for (let t = a; t < a + n; t++) {
        const k = d.getUint16(q.i + t * 2, true), o = q.v + k * PASO;
        if (hecho[k]) continue; hecho[k] = 1;
        const x = d.getUint16(o + 8, true) >> 12, y = d.getUint16(o + 10, true) >> 13;
        if ((x >> 2) + (y >> 2) * 4 === 5 && !(x & 3) && !(y & 3)) continue;
        const celda = x + y * 16, l = max(datos[o + 12], datos[o + 13], datos[o + 14]);
        if (!vuelta) { if (l > (claro.get(celda) || 0)) claro.set(celda, l); continue; }
        const f = l / max(1, claro.get(celda) || l);
        if (f >= 0.05 && f <= 1) aclarar(o, (f + (1 - f) * 0.7) / f);
      }
    }
  }
}
