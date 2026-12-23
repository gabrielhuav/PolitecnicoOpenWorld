import io
import json
import math
import sys
import tempfile
import unittest
from contextlib import redirect_stderr, redirect_stdout
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from generar_celdas_edificios import (  # noqa: E402
    MARGEN_DEG, celda, celdas_de_edificio, generar, leer_bbox, limites_completos, main, problemas,
)

# Un edificio de ESCOM, uno junto al borde norte de su celda (lat 19.52) y un way abierto.
OSM = '''<osm version="0.6">
  <node id="1" lat="19.5040" lon="-99.1470"/><node id="2" lat="19.5040" lon="-99.1460"/>
  <node id="3" lat="19.5050" lon="-99.1460"/><node id="4" lat="19.5050" lon="-99.1470"/>
  <node id="5" lat="19.5210" lon="-99.1470"/><node id="6" lat="19.5210" lon="-99.1468"/>
  <node id="7" lat="19.5212" lon="-99.1468"/><node id="8" lat="19.5212" lon="-99.1470"/>
  <way id="10"><nd ref="1"/><nd ref="2"/><nd ref="3"/><nd ref="4"/><nd ref="1"/>
    <tag k="building" v="university"/><tag k="name" v="ESCOM"/><tag k="building:levels" v="3"/>
    <tag k="source" v="survey"/><tag k="addr:street" v="Juan de Dios Bátiz"/></way>
  <way id="11"><nd ref="5"/><nd ref="6"/><nd ref="7"/><nd ref="8"/><nd ref="5"/><tag k="building" v="yes"/></way>
  <way id="12"><nd ref="1"/><nd ref="2"/><nd ref="3"/><tag k="building" v="yes"/></way>
  <way id="13"><nd ref="1"/><nd ref="2"/><nd ref="3"/><nd ref="4"/><nd ref="1"/><tag k="landuse" v="grass"/></way>
</osm>'''
BBOX = (-99.16, 19.50, -99.14, 19.54)


class EdificiosTest(unittest.TestCase):
    def generar(self, root):
        fuente = root / 'test.osm'
        fuente.write_text(OSM, encoding='utf-8')
        return generar(str(fuente), str(root / 'out'), BBOX, 'fixture')

    def test_clave_escom_coincide_con_kotlin(self):
        self.assertEqual((975, -4958), celda(19.504603, -99.145985))
        self.assertEqual((975, -4958), celda(19.5199, -99.1599))

    def test_margen_mayor_que_el_radio_de_450_m(self):
        # Peor caso: la longitud en el borde norte de la zona (19.70°).
        self.assertGreater(MARGEN_DEG * 111_320 * math.cos(math.radians(19.70)), 450)
        self.assertGreater(MARGEN_DEG * 111_320, 450)

    def test_edificio_junto_al_borde_entra_en_ambas_celdas(self):
        caja = (19.5210, -99.1470, 19.5212, -99.1468)
        self.assertEqual({(975, -4958), (976, -4958)}, set(celdas_de_edificio(caja, (975, 976, -4958, -4958))))

    def test_edificio_lejano_no_entra(self):
        caja = (19.5100, -99.1470, 19.5101, -99.1469)  # a ~0.01° del borde: fuera del margen de la celda norte
        self.assertEqual([(975, -4958)], celdas_de_edificio(caja, (975, 976, -4958, -4958)))

    def test_solo_celdas_enteras_dentro_de_la_zona(self):
        self.assertEqual((952, 984, -4970, -4946), limites_completos((-99.40, 19.04, -98.90, 19.70)))
        self.assertEqual((975, 975, -4957, -4957), limites_completos((-99.15, 19.49, -99.11, 19.53)))

    def test_salida_tiene_formato_del_paquete_y_solo_etiquetas_del_juego(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            resumen = self.generar(root)
            data = json.loads((root / 'out/v1/celdas/975_-4958.json').read_text(encoding='utf-8'))
            self.assertEqual('© OpenStreetMap contributors, ODbL', data['source'])
            ids = sorted(w['id'] for w in data['ways'])
            self.assertEqual([10, 11], ids)  # sin el way abierto ni el que no es edificio
            escom = next(w for w in data['ways'] if w['id'] == 10)
            self.assertEqual({'building': 'university', 'name': 'ESCOM', 'building:levels': '3'}, escom['tags'])
            self.assertEqual(escom['pts'][0], escom['pts'][-1])
            self.assertEqual([19.504, -99.147], escom['pts'][0])
            norte = json.loads((root / 'out/v1/celdas/976_-4958.json').read_text(encoding='utf-8'))
            self.assertEqual([11], [w['id'] for w in norte['ways']])
            indice = json.loads((root / 'out/v1/indice.json').read_text(encoding='utf-8'))
            self.assertEqual(['975_-4958', '976_-4958'], indice['celdas'])
            self.assertIn('ODbL', indice['fuente'])
            self.assertEqual(2, indice['porCelda']['975_-4958']['edificios'])
            self.assertEqual(1, indice['porCelda']['976_-4958']['edificios'])
            self.assertGreater(indice['porCelda']['975_-4958']['bytes'], 0)
            self.assertEqual(2, resumen['edificios'])
            self.assertEqual(2, resumen['escom'])

    def test_falla_sin_publicar_si_el_extracto_sale_casi_vacio(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            (root / 'test.osm').write_text(OSM, encoding='utf-8')
            with redirect_stdout(io.StringIO()), redirect_stderr(io.StringIO()) as err:
                codigo = main([str(root / 'test.osm'), str(root / 'out'), '--bbox=' + ','.join(map(str, BBOX))])
            self.assertEqual(1, codigo)
            self.assertIn('casi vacío', err.getvalue())

    def test_pasa_con_umbrales_bajos(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            (root / 'test.osm').write_text(OSM, encoding='utf-8')
            with redirect_stdout(io.StringIO()):
                codigo = main([str(root / 'test.osm'), str(root / 'out'), '--bbox=' + ','.join(map(str, BBOX)),
                               '--min-edificios=1', '--min-celdas=1', '--min-escom=1'])
            self.assertEqual(0, codigo)

    def test_problemas_lista_cada_umbral(self):
        self.assertEqual([], problemas({'edificios': 5, 'celdas': 5, 'escom': 5}, 5, 5, 5))
        self.assertEqual(3, len(problemas({'edificios': 0, 'celdas': 0, 'escom': 0}, 1, 1, 1)))

    def test_bbox_invalido(self):
        with self.assertRaises(ValueError):
            leer_bbox('-99,19,-100,20')
        with self.assertRaises(ValueError):
            leer_bbox('1,2,3')


if __name__ == '__main__':
    unittest.main()
