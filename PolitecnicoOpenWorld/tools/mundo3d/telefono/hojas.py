# Junta las capturas de recorrido.sh en hojas de 8: python tools/mundo3d/telefono/hojas.py <carpeta dentro de salida> [otra para comparar]
import glob, os, sys
from PIL import Image, ImageDraw
R = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'salida')
d = [os.path.join(R, x) for x in sys.argv[1:]]
f = sorted(os.path.basename(x) for x in glob.glob(d[0] + '/*.png'))
pares = [(c, n) for n in f for c in d] if len(d) > 1 else [(d[0], n) for n in f]
for k in range(0, len(pares), 8):
    o = Image.new('RGB', (1920, 1728))
    for i, (c, n) in enumerate(pares[k:k + 8]):
        if not os.path.exists(os.path.join(c, n)): continue
        o.paste(Image.open(os.path.join(c, n)).convert('RGB').resize((960, 432), Image.LANCZOS), (i % 2 * 960, i // 2 * 432))
        ImageDraw.Draw(o).text((i % 2 * 960 + 300, i // 2 * 432 + 6), os.path.basename(c) + ' ' + n[:-4], fill=(255, 255, 0))
    o.save(os.path.join(d[-1], f'hoja{k // 8 + 1}.jpg'), quality=90)
