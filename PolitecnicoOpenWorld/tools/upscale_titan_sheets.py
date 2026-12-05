"""Reconstruye en alta resolucion las hojas del Titan del Bienestar.

Las hojas originales (newSFAssets/TitanBienestar/*.png) tienen poca resolucion
(el idle/caminata mide ~100 px de alto) y arrastran restos del croma verde.
Este script:
  1. Recorta el fondo con el mismo load_sheet() del importador.
  2. Quita el derrame verde del croma en las hojas 0, 1 y 3.
  3. Escala x4 con Real-ESRGAN (modelo realesrgan-x4plus-anime, via ncnn en CPU).
  4. Limpia el borde (matte claro, motas sueltas) y guarda en
     newSFAssets/TitanBienestar_HD/<n>.webp, que import_titan_bienestar.py usa
     automaticamente.

Requisitos:  pip install ncnn
Modelos:     realesrgan-ncnn-vulkan-20220424 (carpeta models/) de
             https://github.com/xinntao/Real-ESRGAN/releases/tag/v0.2.5.0
             -> exporta REALESRGAN_MODELS=/ruta/a/models
Uso:         python tools/upscale_titan_sheets.py [n ...]   (sin args = las 14)
             python tools/import_titan_bienestar.py
"""
import os
import sys
import time
from pathlib import Path

import ncnn
import numpy as np
from PIL import Image, ImageFilter
from scipy import ndimage as nd
from scipy.ndimage import distance_transform_edt

sys.path.insert(0, str(Path(__file__).resolve().parent))
import import_titan_bienestar as T  # noqa: E402
from import_titan_bienestar import load_sheet  # noqa: E402

M = os.environ.get("REALESRGAN_MODELS", "models") + "/"
OUT = T.SOURCE_HD
OUT.mkdir(exist_ok=True)
SOFT_ALPHA = {5, 6, 7, 8, 12}  # hojas con efectos de brillo/humo semitransparentes


def load(name='realesrgan-x4plus-anime'):
    net=ncnn.Net(); net.opt.use_vulkan_compute=False; net.opt.num_threads=2
    net.load_param(M+name+'.param'); net.load_model(M+name+'.bin'); return net
def run_tile(net,arr):  # arr HxWx3 float 0..1
    ex=net.create_extractor()
    inp=np.ascontiguousarray(arr.transpose(2,0,1),dtype=np.float32)
    m=ncnn.Mat(inp).clone()
    ex.input('data', m)
    _,out=ex.extract('output'); res=np.array(out,copy=True).transpose(1,2,0)
    del ex, m, inp
    return res
def upscale(net,img,tile=200,pad=10,s=4):
    h,w,_=img.shape; out=np.zeros((h*s,w*s,3),np.float32)
    for y in range(0,h,tile):
        for x in range(0,w,tile):
            y0,x0=max(0,y-pad),max(0,x-pad); y1,x1=min(h,y+tile+pad),min(w,x+tile+pad)
            r=run_tile(net,img[y0:y1,x0:x1])
            ty1,tx1=min(h,y+tile),min(w,x+tile)
            out[y*s:ty1*s,x*s:tx1*s]=r[(y-y0)*s:(y-y0+ty1-y)*s,(x-x0)*s:(x-x0+tx1-x)*s]
    return np.clip(out,0,1)

def clean(img, peel=5):
    p=np.array(img); rgb=p[...,:3].astype(int); a=p[...,3].astype(np.float32)
    m=a>127
    m=nd.binary_opening(m,structure=np.ones((3,3)))
    light=(rgb.min(2)>=135)&(np.ptp(rgb,2)<=45)
    for _ in range(peel):
        border=m & ~nd.binary_erosion(m,structure=np.ones((3,3)))
        drop=border&light
        if not drop.any(): break
        m&=~drop
    # smooth jagged silhouette: median then remove specks
    m=nd.median_filter(m.astype(np.uint8),size=5).astype(bool)
    lab,n=nd.label(m)
    if n:
        sizes=nd.sum(m,lab,range(1,n+1)); keep=np.zeros(n+1,bool); keep[1:]=sizes>=60
        m=keep[lab]
    al=Image.fromarray((m*255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(1.1))
    al=np.asarray(al).astype(np.float32)
    al=np.clip((al-30)*255/(225-30),0,255)
    p[...,3]=np.minimum(al, a*0+255).astype(np.uint8)
    p[...,3][~nd.binary_dilation(m,iterations=2)]=0
    return Image.fromarray(p)


DESPILL={0,1,3}
FACTOR={5:2,6:2,7:2,8:2}


def upscale_masked(net, rgb, alpha, tile=150, pad=10, s=4):
    h,w,_=rgb.shape; out=np.zeros((h*s,w*s,3),np.float32)
    for y in range(0,h,tile):
        for x in range(0,w,tile):
            ty1,tx1=min(h,y+tile),min(w,x+tile)
            y0,x0=max(0,y-pad),max(0,x-pad); y1,x1=min(h,ty1+pad),min(w,tx1+pad)
            if alpha[y0:y1,x0:x1].max()==0: continue
            r=run_tile(net,rgb[y0:y1,x0:x1])
            out[y*s:ty1*s,x*s:tx1*s]=r[(y-y0)*s:(ty1-y0)*s,(x-x0)*s:(tx1-x0)*s]
    return np.clip(out,0,1)

def main(sheets):
  net=load('realesrgan-x4plus-anime')
  for i in sheets:
      t=time.time()
      p=np.array(load_sheet(i, hd=False)).astype(np.float32)
      rgb,a=p[...,:3],p[...,3]
      if i in DESPILL:
          r,g,b=rgb[...,0],rgb[...,1],rgb[...,2]
          lim=np.maximum(r,b)
          spill=(g>lim+8)
          # chroma-key leftovers: clamp green to the stronger of red/blue
          rgb[...,1]=np.where(spill,lim,g)
          # pure green fringe pixels at the silhouette edge -> drop
          edge=np.asarray(Image.fromarray(a.astype('uint8')).filter(ImageFilter.MinFilter(5)))<200
          a[(g>lim+40)&edge]=0
      a[a<22]=0
      # bleed colours into transparent pixels to avoid halos
      idx=distance_transform_edt(a==0,return_distances=False,return_indices=True)
      rgb=rgb[idx[0],idx[1]]
      rgb/=255.0
      up=upscale_masked(net,rgb,a)
      H,W=up.shape[:2]
      al=Image.fromarray(a.astype('uint8')).resize((W,H),Image.Resampling.LANCZOS)
      al=np.asarray(al).astype(np.float32)
      al=np.clip((al-40)*255/(215-40),0,255)  # crisp edge
      img=Image.fromarray(np.dstack([(up*255).round(),al]).astype('uint8'),'RGBA')
      f=FACTOR.get(i,4)
      if f!=4: img=img.resize((W*f//4,H*f//4),Image.Resampling.LANCZOS)
      if i in SOFT_ALPHA:
          a2=load_sheet(i,hd=False).getchannel('A').resize(img.size,Image.Resampling.LANCZOS)
          img.putalpha(a2.point(lambda v: 0 if v<10 else v))
      else:
          img=clean(img)
      img.save(OUT/f'{i}.webp', lossless=True, method=3)
      print(i,img.size,'%.0fs'%(time.time()-t),flush=True)


if __name__ == '__main__':
    main([int(a) for a in sys.argv[1:]] or range(14))
