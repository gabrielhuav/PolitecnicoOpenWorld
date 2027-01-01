// Hornea los paquetes de interiores.   node hornear_interiores.mjs [escom_4 uam_azc_I …]
import fs from 'node:fs';
const ids = process.argv.slice(2).length ? process.argv.slice(2) : ['escom_4', 'uam_azc_I'];
for (const id of ids) {
  const { construir } = await import(`./edificios/${id}.mjs`), ed = construir(), ruta = ed.hornear();
  console.log(id, (fs.statSync(ruta).size / 1024).toFixed(0), 'KB,', ed.zonas.reduce((s, l) => s + l.triangulos, 0), 'triángulos,', ed.interior.muebles.length, 'muebles');
  for (const s of ed.sobran ?? []) console.log('   no cupo:', s);
  for (const c of ed.cuartos.filter((q) => q.nivel === 0)) console.log('  ', c.n.padEnd(18), c.tris);
}
