# Junta varias vistas en una hoja para revisarlas de un vistazo.   python hoja.py salida.jpg a.png b.png …
import sys
from PIL import Image, ImageDraw
r = sys.argv[2:]
W, H = 800, 450
n = len(r)
s = Image.new('RGB', (W * 2, H * ((n + 1) // 2)))
for i, p in enumerate(r):
    im = Image.open(p).convert('RGB').resize((W, H))
    ImageDraw.Draw(im).text((6, 6), p.replace('\\', '/').split('/')[-1], (255, 60, 60))
    s.paste(im, (i % 2 * W, i // 2 * H))
s.save(sys.argv[1], quality=86)
