# Qué tan fuerte se oye un sonido (ponderación A, los 200 ms más fuertes), para repartir volúmenes de fábrica parejos.
import subprocess
import numpy as np


def decodificar(ruta, ritmo=44100):
    b = subprocess.run(["ffmpeg", "-v", "error", "-i", str(ruta), "-f", "f32le", "-ac", "1", "-ar", str(ritmo), "-"],
                       capture_output=True, check=True).stdout
    return np.frombuffer(b, "<f4").astype(float)


def curva_a(f):
    f2 = np.maximum(f, 1.0) ** 2
    r = 12194 ** 2 * f2 ** 2 / ((f2 + 20.6 ** 2) * np.sqrt((f2 + 107.7 ** 2) * (f2 + 737.9 ** 2)) * (f2 + 12194 ** 2))
    return r * 10 ** 0.1


def sonoridad(m, ritmo):
    x = np.pad(m, (0, ritmo // 5))
    y = np.fft.irfft(np.fft.rfft(x) * curva_a(np.fft.rfftfreq(len(x), 1 / ritmo)), len(x)) ** 2
    n = ritmo // 5
    c = np.concatenate([[0], np.cumsum(y)])
    return float(10 * np.log10(max((c[n:] - c[:-n]).max() / n, 1e-9)))


if __name__ == "__main__":
    from pathlib import Path
    juego = Path(__file__).parents[2] / "app/src/main/assets/AUDIO"
    for r in sorted((juego / "MUNDO3D").glob("*.ogg")) + sorted(juego.glob("*.*")):
        m = decodificar(r)
        print(r.name.ljust(28), round(len(m) / 44100, 2), "s", round(sonoridad(m, 44100), 1), "dBA pico", round(20 * np.log10(abs(m).max()), 1))
