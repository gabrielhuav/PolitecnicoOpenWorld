// Saca los sombreadores y la tabla de luz del código del juego y los deja en `sombreadores.js` para el visor web.
// Así el visor (y la vista ligera de Salones UAM / Salones IPN) dibuja IGUAL que POW: una sola fuente de verdad.
// Uso: node tools/mundo3d/visor/generar.mjs   (desde la carpeta de la app)
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const aqui = path.dirname(fileURLToPath(import.meta.url)), raiz = path.resolve(aqui, '../../..');
const kt = (r) => fs.readFileSync(path.join(raiz, r), 'utf8').replace(/\r\n/g, '\n');
const P = 'ovh/gabrielhuav/pow/features/map_exterior/world3d/';
const s = kt(`app/src/main/java/${P}Sombreadores3d.kt`), a = kt(`shared/src/commonMain/kotlin/${P}Ambiente3d.kt`);

const textos = Object.fromEntries([...s.matchAll(/private const val (\w+) = """([\s\S]*?)"""/g)].map((m) => [m[1], m[2]]));
const faltan = ['CABEZA', 'REJILLA', 'VERTICE_MUNDO', 'VERTICE_ACTOR', 'FRAGMENTO', 'LUZ', 'VERTICE_HALO', 'FRAGMENTO_HALO', 'VERTICE_APLANA', 'FRAGMENTO_APLANA', 'VERTICE_MOSAICO', 'FRAGMENTO_MOSAICO', 'VERTICE_DERRAME', 'FRAGMENTO_DERRAME', 'VERTICE_JUNTA', 'FRAGMENTO_JUNTA', 'VERTICE_SUELTO', 'FRAGMENTO_SUELTO', 'VERTICE_CIELO', 'FRAGMENTO_CIELO', 'FRAGMENTO_FRANJA', 'VERTICE_COPIA', 'FRAGMENTO_COPIA'].filter((k) => !textos[k]);
if (faltan.length) throw new Error(`Sombreadores3d.kt cambió de forma: no encuentro ${faltan}`);
for (const k in textos) textos[k] = textos[k].replace('$LUZ', () => textos.LUZ.trim()).replace('$REJILLA', () => textos.REJILLA.trim());
delete textos.REJILLA; delete textos.LUZ;

const claves = [...a.slice(a.indexOf('CLAVES = arrayOf(')).matchAll(/floatArrayOf\(([^)]*)\)/g)].map((m) => m[1].split(',').map((v) => parseFloat(v)));
if (claves.length < 5 || claves.some((c) => c.length !== 14)) throw new Error('La tabla de Ambiente3d.kt cambió de forma');

fs.writeFileSync(path.join(aqui, 'sombreadores.js'), `// GENERADO por generar.mjs a partir del código de POW. No editar a mano.
export const SOMBRA = ${JSON.stringify(textos, null, 1)};
/** hora · cenit rgb · horizonte rgb · sol (o luna) rgb · sombra rgb · noche */
export const CLAVES = ${JSON.stringify(claves)};
`);
console.log(`${Object.keys(textos).length} sombreadores, ${claves.length} horas`);
