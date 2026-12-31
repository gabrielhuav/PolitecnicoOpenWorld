# Pedido 01 · Muestra de texturas y audios para el mundo 3D de POW

Eres quien genera el arte y el sonido. **Solo crea archivos nuevos en `tools/mundo3d/fuentes_gpt/`** (junto a esta carpeta). No cambies
código, no hagas commits, no cambies de rama y no toques nada más del repositorio.

El juego es un mundo abierto en 3D en la Ciudad de México (UAM Azcapotzalco y ESCOM), para teléfonos sencillos. Hoy las texturas se ven
planas y repetidas: están en `atlas_actual.png` (celdas de 128 px). Queremos el aspecto de un juego de PlayStation 2 de mundo abierto:
materiales creíbles con desgaste, manchas y luz pintada suave, no pixel art ni caricatura.

## A. Texturas (genera cada imagen por separado, sin recortarla ni estirarla después)
Reglas para todas: PNG cuadrado de 1024×1024, vista totalmente de frente (sin perspectiva), luz pareja de día nublado, sin sombras
arrojadas, sin personas, sin texto, sin logotipos ni marcas de agua. Deben leerse bien reducidas a 256 px: detalle grande, no ruido fino.

1. `adoquin_rojo.png`: piso de plaza de loseta de barro rojo, 4×4 losetas, juntas claras, desgaste. **Se repite sin costura** en los 4 lados.
2. `asfalto.png`: asfalto gastado con grietas y parches discretos. Sin rayas pintadas. **Se repite sin costura** en los 4 lados.
3. `pasto.png`: pasto de camellón visto desde arriba, verde con zonas secas. **Se repite sin costura** en los 4 lados.
4. `uam_ventana_corrida.png`: un módulo de fachada universitaria de los setenta: concreto aparente abajo y arriba, al centro una ventana
   corrida con marcos de aluminio oscuro y vidrio con reflejo de cielo. **Se repite sin costura** a izquierda y derecha.
5. `casa_ventana.png`: fachada de casa popular mexicana de un piso: muro pintado de color vivo con guardapolvo de otro tono, una ventana
   con herrería blanca y pintura descarapelada. **Se repite sin costura** a izquierda y derecha.
6. `fresno.png`: copa de fresno completa vista de lado, hojas en racimos con luces y sombras, **fondo transparente de verdad** (canal
   alfa), sin tronco, sin tocar las orillas.

## B. Audios (WAV mono, 44.1 kHz, 16 bits, sin música ni voces, sin silencio al principio, pico en -3 dB)
Créalos tú (sintetizados con código está bien); nada descargado de internet. Los bucles deben empalmar sin clic.

1. `motor_ralenti.wav`: motor de sedán viejo en reposo, bucle de 2 s.
2. `motor_marcha.wav`: el mismo motor acelerado parejo, bucle de 2 s (el juego le cambia el tono según la velocidad).
3. `derrape.wav`: llantas derrapando en asfalto, 1 s.
4. `choque.wav`: golpe de lámina con vidrio, 0.8 s.
5. `puerta_coche.wav`: abrir y cerrar la puerta de un coche, 0.9 s.
6. `ambiente_calle.wav`: avenida lejana con viento en árboles y pájaros, bucle de 12 s.

## Al terminar
Escribe `fuentes_gpt/ENTREGA_01.md` con la lista de archivos, qué salió bien, qué no te convence y qué no pudiste hacer. Si un audio no
suena creíble, dilo ahí en vez de darlo por bueno.
