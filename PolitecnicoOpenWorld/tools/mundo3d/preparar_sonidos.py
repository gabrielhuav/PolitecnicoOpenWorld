# Convierte los WAV del pedido 02 (T12) a OGG mono, deja el mapa de eventos y comprueba que los bucles sigan empalmando.
# Uso: python preparar_sonidos.py  ->  salida/lotes/T12/{juego,reserva}/ + mapa.csv + entradas_kotlin.txt
# No toca los originales ni los archivos del juego.
import csv, json, math, shutil, struct, subprocess
from concurrent.futures import ThreadPoolExecutor
import numpy as np
from scipy.signal import resample_poly
from mapa_sonidos import DUDOSOS, NOMBRES, RESERVA, RPM, mapa
from medir_sonidos import ORIGEN, SALIDA, db, empalme, leer, lista, medir
from sonoridad_sonidos import decodificar, sonoridad

# Calidad: los efectos casi no tienen nada arriba de 11 kHz (medido: 0.11 % en el peor), así que 22 050 Hz no les quita.
CALIDAD = {"corto": (22050, 3), "motor": (22050, 3), "ambiente": (22050, 2), "musica": (32000, 0.5)}


def clase(nombre, tipo):
    return "musica" if "musica" in tipo else "corto" if "corto" in tipo else "motor" if nombre.startswith("motor") else "ambiente"


def a_ritmo(m, hz, bucle):
    n, d = hz // math.gcd(hz, 44100), 44100 // math.gcd(hz, 44100)
    if not bucle:
        return resample_poly(m, n, d)
    # Se remuestrea con una vuelta antes y otra después: el filtro ve la costura como si fuera continua.
    largo = len(m) * n // d
    assert len(m) * n % d == 0, "el bucle no cae en muestras enteras"
    return resample_poly(np.tile(m, 3), n, d)[largo:2 * largo]


def recortar(m, hz):
    """Quita el silencio de las puntas (menos de −60 dB) y cierra con un desvanecido de 8 ms."""
    v = np.nonzero(np.abs(m) > 10 ** (-60 / 20))[0]
    m = m[max(0, v[0] - int(hz * 0.001)):min(len(m), v[-1] + int(hz * 0.008))].copy()
    n = int(hz * 0.008)
    m[-n:] *= np.linspace(1, 0, n)
    return m


def hacer(pieza):
    archivo, tipo, desc = pieza
    nombre = NOMBRES.get(archivo, archivo)
    c = clase(nombre, tipo)
    hz, q = CALIDAD[c]
    bucle = c != "corto"
    x, _ = leer(ORIGEN / f"{archivo}.wav")
    m = a_ritmo(x.mean(1), hz, bucle)
    if not bucle:
        m = recortar(m, hz)
    excepcion = archivo in DUDOSOS and DUDOSOS[archivo] is None
    porque = DUDOSOS.get(archivo) or RESERVA.get(archivo) or ""
    uso = "reserva" if porque else "juego"
    ruta = SALIDA / uso / f"{nombre}.ogg"
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-f", "f32le", "-ar", str(hz), "-ac", "1", "-i", "-", "-c:a", "libvorbis", "-q:a", str(q),
                    "-map_metadata", "-1", "-bitexact", str(ruta)], input=m.astype("<f4").tobytes(), check=True)
    b = ruta.read_bytes()
    # El largo bueno es el que declara el archivo (lo lee también la prueba del juego): en los muy cortos ffmpeg decodifica
    # hasta 23 ms de más o de menos, y con los que ya trae el juego hace lo mismo.
    largo = struct.unpack("<q", b[b.rfind(b"OggS") + 6:][:8])[0]
    d = decodificar(ruta, hz)
    med = medir(ORIGEN / f"{archivo}.wav", tipo)
    # Chillón: mucho entre 2 y 5 kHz, mucho siseo, o un tono agudo que manda. Se le baja el volumen, no se le cambia el sonido.
    chillon = med["pct_2a5k"] + med["pct_5k"] > 40 or med["pitido_pct"] >= 3
    nivel, estado, evento, donde = MAPA[nombre]
    fuerza = sonoridad(d, hz)
    pedido = 10 ** ((nivel - 3 * chillon - fuerza) / 20)
    r = {"archivo": archivo, "ogg": f"{nombre}.ogg", "clase": c, "uso": uso, "dudoso": archivo in DUDOSOS, "excepcion": excepcion,
         "porque_no": porque, "estado": estado, "evento": evento, "donde": donde, "bytes": ruta.stat().st_size, "s": round(largo / hz, 3),
         "dba": round(fuerza, 1), "volumen": round(min(1.0, max(pedido, 0.01)), 2), "le_falta_db": round(max(0, 20 * math.log10(pedido)), 1),
         "chillon": chillon, "pico_ogg": db(np.abs(d).max()), "muestras_ok": largo == len(m),
         "graves_pct": graves(d, hz), "descansoMs": int(math.ceil(largo / hz * 100 + 1) * 10)}
    if bucle:
        antes, despues = empalme(m, hz), empalme(d, hz)
        r |= {"salto_antes": antes["salto_p999"], "salto_ogg": despues["salto_p999"], "nivel_costura": despues["nivel_costura_db"],
              "error_costura_db": error_costura(m, d, hz)}
    return r


def graves(d, hz):
    """Parte del sonido por debajo de 250 Hz, que la bocina de un teléfono casi no da."""
    p = np.abs(np.fft.rfft(d)) ** 2
    return int(round(100 * p[np.fft.rfftfreq(len(d), 1 / hz) < 250].sum() / p.sum()))


def error_costura(m, d, hz):
    """Error de la compresión pegado a la costura comparado con el resto: cerca de 0 dB = no se ensucia al repetir."""
    if len(m) != len(d):
        return 99.0
    e = (d - m) ** 2
    n = int(hz * 0.02)
    return round(float(10 * np.log10(np.concatenate([e[:n], e[-n:]]).mean() / e[n:-n].mean())), 1)


def kotlin(filas):
    def nombre(f):
        return f["ogg"][:-4].upper()
    renglones = []
    for f in filas:
        if f["uso"] != "juego" or f["clase"] == "musica":
            continue
        cola = "" if f["clase"] != "corto" else f", descansoMs = {f['descansoMs']:_}L"
        renglones.append(f"    {nombre(f)}(\"{f['ogg']}\", bucle = {'false' if f['clase'] == 'corto' else 'true'}, volumen = {f['volumen']:.2f}f{cola}), // {f['estado']}")
    rpm = [f"    // {fam}: ralentí {a}, media {b}, alta {c} rpm" for fam, (a, b, c) in RPM.items()]
    temas = [f"    // {f['ogg']} volumen {f['volumen']:.2f}" for f in filas if f["clase"] == "musica" and f["uso"] == "juego"]
    return "\n".join(renglones + ["", "    // Vueltas de cada bucle de motor:"] + rpm + ["", "    // Música (MediaPlayer, no SoundPool):"] + temas) + "\n"


MAPA = mapa()

if __name__ == "__main__":
    piezas = lista()
    nombres = [NOMBRES.get(a, a) for a, _, _ in piezas]
    assert len(piezas) == 277 and set(nombres) == set(MAPA), set(nombres) ^ set(MAPA)
    for u in ("juego", "reserva"):
        shutil.rmtree(SALIDA / u, ignore_errors=True)
        (SALIDA / u).mkdir(parents=True)
    with ThreadPoolExecutor(8) as ex:
        filas = list(ex.map(hacer, piezas))
    with open(SALIDA / "mapa.csv", "w", newline="", encoding="utf-8-sig") as f:
        w = csv.DictWriter(f, dict.fromkeys(k for r in filas for k in r))
        w.writeheader(); w.writerows(filas)
    (SALIDA / "mapa.json").write_text(json.dumps(filas, ensure_ascii=False, indent=1), encoding="utf-8")
    (SALIDA / "entradas_kotlin.txt").write_text(kotlin(filas), encoding="utf-8")
    juego = [r for r in filas if r["uso"] == "juego"]
    for c in CALIDAD:
        g = [r for r in juego if r["clase"] == c]
        print(c, len(g), sum(r["bytes"] for r in g))
    print("juego", len(juego), sum(r["bytes"] for r in juego), "| reserva", len(filas) - len(juego), sum(r["bytes"] for r in filas if r["uso"] != "juego"))
    for e in ("ya", "dato", "falta"):
        g = [r for r in juego if r["estado"] == e]
        print(e, len(g), sum(r["bytes"] for r in g))
    print("decodificado en memoria, sin música:", sum(int(r["s"] * 44100) for r in juego if r["clase"] != "musica"))
    print("pico peor", max(r["pico_ogg"] for r in filas), "| largo distinto:", [r["ogg"] for r in filas if not r["muestras_ok"]])
    b = [r for r in filas if "salto_ogg" in r]
    print("salto peor", max((r["salto_ogg"], r["ogg"]) for r in b), "| error costura peor", sorted(((r["error_costura_db"], r["ogg"]) for r in b), reverse=True)[:8])
    print("chillones", [(r["ogg"], r["uso"]) for r in filas if r["chillon"]])
    print("quedan bajos", [(r["ogg"], r["le_falta_db"]) for r in juego if r["le_falta_db"] > 1])
    print("puro grave", [(r["ogg"], r["graves_pct"]) for r in juego if r["graves_pct"] >= 85 and r["clase"] != "musica"])
