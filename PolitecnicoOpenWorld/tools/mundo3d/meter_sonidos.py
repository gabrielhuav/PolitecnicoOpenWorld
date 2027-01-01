# Pasa al juego los sonidos ya preparados (preparar_sonidos.py) cuyo evento existe y avisa de lo que no cuadre.
# Uso: python meter_sonidos.py [carpeta del lote]   (por omisión salida/lotes/T12)
#      --renglones  además escribe los renglones de SonidoMundo3d y MusicaMundo3d, para cuando cambie un volumen.
# Sirve igual para un lote que solo reemplaza algunos archivos con el mismo nombre: copia los que traiga y deja los demás.
import csv, shutil, struct, sys
from pathlib import Path

AQUI = Path(__file__).parent
DESTINO = AQUI.parents[1] / "app/src/main/assets/AUDIO/MUNDO3D"
TOPE_MUESTRA = 1024 * 1024  # SoundPool corta ahí, ya descomprimido


def ogg(ruta):
    """Canales, muestras por segundo y muestras en total, como los lee el juego."""
    b = ruta.read_bytes()
    i = b.index(b"\x01vorbis")
    return b[i + 11], struct.unpack("<i", b[i + 12:i + 16])[0], struct.unpack("<q", b[b.rindex(b"OggS") + 6:][:8])[0]


def renglon(f):
    nombre, vol = f["ogg"][:-4].upper(), f"{float(f['volumen']):.2f}f"
    if f["clase"] == "musica":
        return f"    {nombre.removeprefix('MUSICA_')}({vol}),"
    return f"    {nombre}({vol}{'' if f['clase'] == 'corto' else ', bucle = true'}),"


if __name__ == "__main__":
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    lote = Path(args[0]) if args else AQUI / "salida/lotes/T12"
    filas = list(csv.DictReader(open(lote / "mapa.csv", encoding="utf-8-sig")))
    entran = [f for f in filas if f["uso"] == "juego" and f["estado"] != "falta"]
    fuera = [f["ogg"] for f in filas if f["uso"] == "juego" and f["estado"] == "falta"]
    copiados = peso = 0
    for f in entran:
        origen = lote / "juego" / f["ogg"]
        if not origen.exists():
            continue
        canales, ritmo, n = ogg(origen)
        assert canales == 1, f"{f['ogg']}: tiene que ser mono para dar el lado"
        assert f["clase"] == "musica" or n * 2 < TOPE_MUESTRA, f"{f['ogg']}: {n / ritmo:.1f} s, Android lo cortaría"
        shutil.copyfile(origen, DESTINO / f["ogg"])
        copiados += 1; peso += origen.stat().st_size
    print(f"{copiados} copiados, {peso} bytes; fuera {len(fuera)}: {', '.join(fuera)}")
    sobran = {p.name for p in DESTINO.glob("*.ogg")} - {f["ogg"] for f in entran}
    print("en la carpeta y no en el lote:", ", ".join(sorted(sobran)) or "nada")
    print("total de la carpeta:", sum(p.stat().st_size for p in DESTINO.glob("*")))
    if "--renglones" in sys.argv:
        print("\n".join(renglon(f) for f in entran))
