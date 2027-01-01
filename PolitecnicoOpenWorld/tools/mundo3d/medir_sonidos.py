# Mide los WAV del pedido 02 (T12): nivel, recorte, silencio, continua, duración, empalme del bucle y agudos molestos.
# Uso: python medir_sonidos.py  ->  salida/lotes/T12/medidas.json
import csv, json, wave
from pathlib import Path
import numpy as np

RAIZ = Path(__file__).parent
ORIGEN = RAIZ / "fuentes_gpt/02/T12"
SALIDA = RAIZ / "salida/lotes/T12"


def db(x):
    return round(20 * np.log10(max(float(x), 1e-7)), 1)


def leer(ruta):
    with wave.open(str(ruta)) as w:
        assert w.getsampwidth() == 2, ruta
        canales, ritmo = w.getnchannels(), w.getframerate()
        x = np.frombuffer(w.readframes(w.getnframes()), "<i2").reshape(-1, canales) / 32768
    return x, ritmo


def empalme(m, ritmo):
    """Salto en la costura comparado con los saltos normales del archivo, y diferencia de nivel entre la punta y la cola."""
    d = np.abs(np.diff(m))
    salto = abs(m[0] - m[-1])
    n = int(ritmo * 0.05)
    return {"salto": round(float(salto), 4), "salto_p999": round(float(salto / max(np.quantile(d, 0.999), 1e-5)), 2),
            "nivel_costura_db": round(db(np.sqrt(np.mean(m[:n] ** 2))) - db(np.sqrt(np.mean(m[-n:] ** 2))), 1)}


def espectro(m, ritmo):
    n = 2048
    if len(m) < n:
        m = np.pad(m, (0, n - len(m)))
    t = np.lib.stride_tricks.sliding_window_view(m, n)[::n // 2] * np.hanning(n)
    p = (np.abs(np.fft.rfft(t, axis=1)) ** 2).mean(0)
    return np.fft.rfftfreq(n, 1 / ritmo), p


def medir(ruta, tipo=""):
    x, ritmo = leer(ruta)
    m = x.mean(1)
    f, p = espectro(m, ritmo)
    total = p[f > 30].sum() + 1e-12
    agudo = (f >= 2000) & (f < 9000)
    fondo = np.median(p[agudo]) + 1e-12
    fuerte = np.nonzero(np.abs(m) > 10 ** (-50 / 20))[0]
    ini, fin = (fuerte[0], fuerte[-1]) if len(fuerte) else (0, 0)
    r = {"s": round(len(m) / ritmo, 3), "hz": ritmo, "canales": x.shape[1], "pico_db": db(np.abs(x).max()),
         "pico_mono_db": db(np.abs(m).max()), "rms_db": db(np.sqrt(np.mean(m ** 2))),
         "recortadas": int((np.abs(x) >= 0.999).sum()), "continua": round(float(np.abs(x.mean(0)).max()), 5),
         "silencio_ini_ms": round(ini / ritmo * 1000, 1), "silencio_fin_ms": round((len(m) - 1 - fin) / ritmo * 1000, 1),
         "centroide_hz": int((f * p)[f > 30].sum() / total), "pct_2a5k": round(float(p[(f >= 2000) & (f < 5000)].sum() / total * 100), 1),
         "pct_5k": round(float(p[f >= 5000].sum() / total * 100), 1), "pct_11k": round(float(p[f >= 11025].sum() / total * 100), 2),
         # Pitido: cuánto sobresale el tono agudo más fuerte sobre lo que lo rodea, y cuánto pesa en todo el sonido.
         "pitido_hz": int(f[agudo][p[agudo].argmax()]), "pitido_pct": round(float(p[agudo].max() / total * 100), 1),
         "pitido_sobre_db": round(float(10 * np.log10(p[agudo].max() / fondo)), 1)}
    if "bucle" in tipo or "musica" in tipo:
        r["empalme"] = empalme(m, ritmo)
    return r


def lista():
    with open(RAIZ / "pedidos_gpt/02_lista.csv", encoding="utf-8-sig") as f:
        return [(q["archivo"], q["tipo"], q["descripcion"]) for q in csv.DictReader(f) if q["tanda"] == "T12"]


if __name__ == "__main__":
    SALIDA.mkdir(parents=True, exist_ok=True)
    todo = {a: {"tipo": t, "desc": d, **medir(ORIGEN / f"{a}.wav", t)} for a, t, d in lista()}
    (SALIDA / "medidas.json").write_text(json.dumps(todo, ensure_ascii=False, indent=1), encoding="utf-8")
    for a, r in todo.items():
        e = r.get("empalme", {})
        print(a[:38].ljust(38), r["tipo"][6:13], *(str(r[k]).rjust(6) for k in ("s", "pico_db", "pico_mono_db", "rms_db", "recortadas", "continua",
              "silencio_ini_ms", "silencio_fin_ms", "centroide_hz", "pct_2a5k", "pct_5k", "pct_11k", "pitido_hz", "pitido_pct", "pitido_sobre_db")), *e.values())
