// Luz pintada en los vértices: lámparas (r, g, b), ventanas (alfa) y oclusión en rincones y bajo los muebles. Sin dependencias.
// Un cuarto = { p: contorno interior ortogonal [[x, z]…], y, techo, abiertos: [índices de orillas sin muro] }.
const c01 = (v) => Math.max(0, Math.min(1, v));
export const dentro = (p, x, z) => { let d = false; for (let i = 0, j = p.length - 1; i < p.length; j = i++) if ((p[i][1] > z) !== (p[j][1] > z) && x < (p[j][0] - p[i][0]) * (z - p[i][1]) / (p[j][1] - p[i][1]) + p[i][0]) d = !d; return d; };
const aTramo = (x, z, a, b) => { const dx = b[0] - a[0], dz = b[1] - a[1], t = c01(((x - a[0]) * dx + (z - a[1]) * dz) / (dx * dx + dz * dz || 1)); return Math.hypot(x - a[0] - dx * t, z - a[1] - dz * t); };
/** ¿Se ven dos puntos dentro del contorno? Solo hace falta en cuartos en L. */
const seVen = (p, ax, az, bx, bz) => { if (p.length <= 4) return true; const n = Math.ceil(Math.hypot(bx - ax, bz - az) / 0.3); for (let i = 1; i < n; i++) if (!dentro(p, ax + (bx - ax) * i / n, az + (bz - az) * i / n)) return false; return true; };

/**
 * lamparas: [{ x, y, z, largo, eje: 'x'|'z', I }]. ventanas: [{ x, y, z (centro), n: [nx, nz] hacia adentro, w, h, I }].
 * sombras: [{ x0, z0, x1, z1, f (0..1 lo que queda de luz), r (difuminado) }] para el piso. Devuelve la función que usa Lienzo.
 */
export function luzDe(c, { lamparas = [], ventanas = [], sombras = [], ambiente = 0.44, ambienteV = 0.13, kL = 1, kV = 1 } = {}) {
  const orillas = c.p.map((a, i) => [a, c.p[(i + 1) % c.p.length], i]).filter(([, , i]) => !(c.abiertos ?? []).includes(i)).map(([a, b]) => { const l = Math.hypot(b[0] - a[0], b[1] - a[1]); return { a, b, n: [-(b[1] - a[1]) / l, (b[0] - a[0]) / l] }; });
  const focos = lamparas.flatMap((l) => { const n = (l.largo ?? 0) > 0.6 ? 3 : 1; return Array.from({ length: n }, (_, i) => { const t = n === 1 ? 0 : (i / (n - 1) - 0.5) * l.largo; return [l.x + (l.eje === 'x' ? t : 0), l.y, l.z + (l.eje === 'x' ? 0 : t), (l.I ?? 1) / n]; }); });
  const luces = ventanas.flatMap((v) => { const nu = Math.max(1, Math.min(6, Math.round(v.w / 1.1))), nv = v.h > 1 ? 2 : 1, s = []; for (let i = 0; i < nu; i++) for (let j = 0; j < nv; j++) { const t = ((i + 0.5) / nu - 0.5) * v.w; s.push([v.x + v.n[1] * t, v.y + ((j + 0.5) / nv - 0.5) * v.h, v.z + v.n[0] * t, v.n, v.w * v.h * (v.I ?? 1) / nu / nv]); } return s; });
  return (p, n) => {
    const [x, y, z] = p, q = [x + n[0] * 0.03, z + n[2] * 0.03]; let ao = 1;
    for (const o of orillas) { if (Math.abs(n[1]) < 0.5 && Math.abs(o.n[0] * n[0] + o.n[1] * n[2]) > 0.9 && aTramo(x, z, o.a, o.b) < 0.1) continue; const d = aTramo(q[0], q[1], o.a, o.b); if (d < 1.6) ao *= 1 - 0.30 * Math.exp(-d / 0.38); }
    if (n[1] < 0.5) { const d = Math.max(0, y - c.y); ao *= 1 - 0.26 * Math.exp(-d / 0.35); }
    if (n[1] > -0.5) { const d = Math.max(0, c.techo - y); ao *= 1 - 0.20 * Math.exp(-d / 0.30); }
    let L = ambiente, V = ambienteV;
    for (const [lx, ly, lz, I] of focos) {
      const dx = lx - x, dy = ly - y, dz = lz - z, r = Math.hypot(dx, dy, dz) || 0.05; if (r > 9 || !seVen(c.p, q[0], q[1], lx, lz)) continue;
      const g = n[1] < -0.5 ? 0.42 * Math.exp(-Math.hypot(dx, dz) / 0.9) : Math.max(0, ((n[0] * dx + n[1] * dy + n[2] * dz) / r + 0.22) / 1.22) / (1 + (r / 2.5) ** 2) * 0.92; L += I * g * kL;
    }
    for (const [vx, vy, vz, vn, A] of luces) {
      const dx = vx - x, dy = vy - y, dz = vz - z, r2 = dx * dx + dy * dy + dz * dz + 0.06, r = Math.sqrt(r2), cv = -(vn[0] * dx + vn[1] * dz) / r; if (cv <= 0.02 || !seVen(c.p, q[0], q[1], vx + vn[0] * 0.05, vz + vn[1] * 0.05)) continue;
      V += kV * A * cv * Math.max(0, ((n[0] * dx + n[1] * dy + n[2] * dz) / r + 0.3) / 1.3) / (r2 + A * 0.5) * 0.62;
    }
    if (n[1] < -0.5) L += 0.24 * kL; // lo que rebota del piso
    let f = 1;
    if (n[1] > 0.5 && y < c.y + 0.3) for (const s of sombras) { const d = Math.hypot(Math.max(0, s.x0 - x, x - s.x1), Math.max(0, s.z0 - z, z - s.z1)); f = Math.min(f, s.f + (1 - s.f) * c01(d / (s.r ?? 0.3))); }
    return [Math.max(0.34, Math.min(1.02, L * ao * f)), c01(V / (1 + 0.35 * V) * ao * f)];
  };
}
