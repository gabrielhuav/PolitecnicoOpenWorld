# Convierte los 324 WAV del pedido 03 a OGG mono, con el método de la tanda T12, y dice a qué evento del juego va cada uno.
# Uso: python lote_sonidos_03.py  ->  salida/lotes/03/{juego,reserva}/ + mapa.csv + entradas_kotlin.txt
# No toca los originales, ni la tanda T12, ni los archivos del juego. Después: python meter_sonidos.py salida/lotes/03
#
# Estado: "ya" = el evento existe hoy en el código; "dato" = el juego ya sabe cuándo, falta escribir el disparo;
#         "falta" = el juego no tiene todavía ese evento (el archivo se prepara, pero meter_sonidos.py no lo copia).
# Uso: "juego" = listo para entrar; "reserva" = no entra, y porque_no dice la razón.
import csv, math, re, shutil, struct, subprocess
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
import numpy as np
from scipy.signal import resample_poly
from medir_sonidos import db, empalme, leer, medir
from sonoridad_sonidos import decodificar, sonoridad

AQUI = Path(__file__).parent
RAIZ = AQUI.parents[1]
ORIGEN = AQUI / "fuentes_gpt/03"
LISTA = AQUI / "pedidos_gpt/03_lista.csv"
T12 = AQUI / "salida/lotes/T12/mapa.csv"
SALIDA = AQUI / "salida/lotes/03"
TOPE_LOTE = 9_000_000      # lo más que pueden pesar juntos los [ya] y los [dato]
TOPE_MUESTRA = 1024 * 1024  # SoundPool corta ahí, ya descomprimido
PICO_TOPE = -1.0           # dBFS ya codificado; el peor de T12 quedó en -1.4
COSTURA_TOPE = 1.0         # dB de error pegado a la costura sobre el resto; el peor de T12

# ── Dónde está el código. Las rutas cortas VM, W3 y S3 son las del mapa de T12. ───────────────────────────────────────────
APP, SHARED = "app/src/main/java/ovh/gabrielhuav/pow/features/", "shared/src/commonMain/kotlin/ovh/gabrielhuav/pow/"
RUTAS = {
    "VM": APP + "map_exterior/viewmodel/", "W3": APP + "map_exterior/world3d/", "S3": SHARED + "features/map_exterior/world3d/",
    "UI": APP + "map_exterior/ui/", "AU": APP + "audio/", "IN": APP + "interiores/", "ST": SHARED + "features/map_exterior/viewmodel/",
}
GOLPE, COMPRA, PUERTA = "VM/WorldMapSonidos.kt#sonarGolpe", "VM/WorldMapSonidos.kt#sonarCompra", "VM/WorldMapSonidos.kt#sonarPuerta"
MEZCLA = "S3/MezclaSonido3d.kt#"
LUGAR = "S3/LugarSonido3d.kt#objeto"
TUMBAR = MEZCLA + "alCaer"
RATO = MEZCLA + "deRatoEnRato"
FONDOS = MEZCLA + "fondos"
MUSICA = MEZCLA + "musica"
MUNDO = "VM/WorldMap3d.kt#"

FILAS = {}  # archivo -> lo que se sabe de él


def varios(nombres):
    """'golpe_*3 otro' -> golpe_1, golpe_2, golpe_3, otro."""
    r = []
    for n in nombres.split():
        base, _, cuantos = n.partition("*")
        r += [f"{base}{i}" for i in range(1, int(cuantos) + 1)] if cuantos else [n]
    return r


def P(familia, archivos, nivel, estado, evento, donde="", sigue=0, prio=1, dist=0, sustituye="", no="", nota="", ogg=None, aparte=False):
    """
    [nivel] = dBA que se buscan, ya con el volumen de fábrica; None = el de las piezas de T12 que llevan el nombre de la familia.
    [prio] = la de SoundPool: 2 bucles, 1 lo que responde a algo que pasó, 0 adorno de rato en rato (es lo primero que se pierde si no hay
    canal). Ningún suelto pasa de 1: le quitaría el canal a un bucle y BancoSonidos3d no se entera. [dist] = metros a los que se deja de oír;
    0 = del jugador o de la interfaz, sin lugar en el mundo.
    [sigue] = número con el que siguen las variantes de una familia que ya existe. [aparte] = se manda a reserva/ por lo que diga [no].
    """
    for i, a in enumerate(varios(archivos)):
        assert a not in FILAS, f"{a} está dos veces"
        FILAS[a] = {"familia": familia, "ogg": (ogg or (f"{familia}_{sigue + i}" if sigue else a)), "nivel": nivel, "estado": estado, "evento": evento,
                    "donde": donde, "prioridad": prio, "distancia_m": dist, "sustituye": sustituye, "porque_no": no or (evento if estado == "falta" else ""),
                    "nota": nota, "uso": "reserva" if aparte else "juego"}


def R(familia, archivos, nivel, no, evento="", donde="", estado="falta", **k):
    P(familia, archivos, nivel, estado, evento or no, donde, no=no, aparte=True, **k)


# ── A1: las 24 que mejoran a las de T12. Conservan el nombre. ───────────────────────────────────────────────────────────
MISMO = "T12, mismo nombre"
PILAS = "la radio de pilas (WorldMapLoot.updateRadio) hoy solo da texto y un clic: no toca música"
P("comer", "comer", -28, "ya", "comprar en un puesto (menos el atole) y comer de la mochila", COMPRA + " VM/WorldMapLoot.kt#eatRaw", sustituye=MISMO)
P("choque_leve", "choque_leve", -17, "ya", "choque flojo manejando, según la velocidad que se pierde", MEZCLA + "chocar", sustituye=MISMO)
P("choque_medio", "choque_medio", -17, "ya", "choque medio manejando", MEZCLA + "chocar", sustituye=MISMO)
P("choque_fuerte", "choque_fuerte", -17, "ya", "choque fuerte manejando", MEZCLA + "chocar", sustituye=MISMO)
P("choque_contra_poste", "choque_contra_poste", -18, "ya", "choque contra poste o árbol", MEZCLA + "chocar", sustituye=MISMO)
P("choque_contra_lamina", "choque_contra_lamina", -19, "ya", "tumbar tambos, teléfonos, señales y buzones", TUMBAR, dist=30, sustituye=MISMO)
P("trueno", "trueno_*3", -20, "ya", "con lluvia, cada 20 a 60 s", RATO + " VM/WorldMapSonidos.kt#sonarSupervivencia", sustituye=MISMO,
  nota="duran el doble que los de T12; ya se oyen en la bocina de un teléfono")
P("fuego", "fuego", -31, "ya", "junto a una fogata encendida", "VM/WorldMapSonidos.kt#sonarSupervivencia", prio=2, dist=15, sustituye=MISMO)
P("ambiente_noche_grillos", "ambiente_noche_grillos", -33, "ya", "de noche en parques, campus y calles tranquilas", FONDOS, prio=2, sustituye=MISMO)
P("musica_radio", "musica_radio_rock_urbano", -24, "ya", "radio del coche: toda entrada RADIO_ suena sola", MUSICA,
  sustituye="T12, mismo nombre (estaba en reserva)", nota=PILAS)
P("motor_deportivo", "motor_deportivo_marcha_alta", -26.5, "dato", "deportivo a más de 5 100 vueltas; hoy DEPORTIVO repite la marcha media", "S3/ReglasSonido3d.kt#DEPORTIVO(",
  prio=2, sustituye="T12, mismo nombre (estaba en reserva)", nota="ponerlo como alta de FamiliaMotor.DEPORTIVO con rpmAlta 6 100: la vuelta medida va de 5 650 a 6 400 porque cambia de carga")
P("raspon_lamina", "raspon_lamina", -25, "dato", "rozar una pared sin pararse: el coche sigue porque uno de los ROCES cupo", MUNDO + "conducir3dTick", sustituye="T12, mismo nombre (estaba en reserva)",
  nota="descanso de 1.5 s: el roce se repite en cada vuelta")
P("limpiaparabrisas", "limpiaparabrisas", -32, "dato", "manejar en primera persona con lluvia, una ida y vuelta cada 1.7 s", FONDOS, prio=0, sustituye="T12, mismo nombre (estaba en reserva)")
P("perro_ladra", "perro_ladra_*2", -27, "dato", "pasar frente a una casa con el letrero «cuidado con el perro»", "S3/Rotulos3d.kt#placa", prio=0, dist=12,
  sustituye="T12, mismo nombre (estaba en reserva)", nota="la fachada y su placa salen de una cuenta fija con la semilla del lote; que ladre una vez por casa")
P("ambiente_campus", "ambiente_campus_murmullo_lejano_sin", -31, "dato", "campus en horas de clase; hoy suenan los pájaros del parque", FONDOS, prio=2, ogg="ambiente_campus",
  sustituye="T12, mismo nombre (estaba en reserva)")
P("ambiente_mercado", "ambiente_mercado_sin_palabras", -31, "dato", "junto a la hilera de puesto_tianguis; hoy suena la fonda", LUGAR, prio=2, dist=20, ogg="ambiente_mercado",
  sustituye="T12, mismo nombre (estaba en reserva)")
P("ambiente_lluvia_sobre_lamina", "ambiente_lluvia_sobre_lamina", -31, "dato", "lluvia estando a menos de 3 m de un puesto o del parabús", FONDOS, prio=2, dist=3,
  sustituye="T12, mismo nombre (estaba en reserva)")
P("explosion_lejana", "explosion_lejana", -16, "falta", "no hay explosiones", sustituye=MISMO)
P("ambiente_estadio_lejano", "ambiente_estadio_lejano", -33, "falta", "no hay partidos; del Estadio Azteca solo existe el punto de viaje en TeleportCatalog", prio=2, sustituye="T12, mismo nombre (estaba en reserva)")
R("gato", "gato", -29, "se queda el de T12: el nuevo no mejora. Un solo tono lleva el 58 % de la energía (en T12, el 47 %) y trae 2 dB menos de aire, o sea que suena más a síntesis",
  "acariciar al gato", "VM/WorldMapInteractions.kt#handleInteraction", "ya")
R("gallo", "gallo", -30, "dudoso y sin evento. Es mejor que el de T12 (en la nota final un solo tono baja del 70 % al 55 % de la energía), pero todavía recuerda a un instrumento de viento. Si se "
  "aprueba de oído, cabe al amanecer en deRatoEnRato", "amanecer en calles tranquilas", RATO, "dato")

# ── A2: puestos y oficios ───────────────────────────────────────────────────────────────────────────────────────────────
JUNTO = "pasar junto al puesto; hoy todos suenan a fonda en la voz «junto»"
CUAL = "LugarSonido3d.objeto ya ve el modelo: que guarde cuál es el más cercano, no solo los metros"
P("puesto_tacos_plancha", "puesto_tacos_plancha", -31, "dato", JUNTO + " (puesto_tacos, puesto_tortas y carrito_hot_dogs)", LUGAR + " " + FONDOS, prio=2, dist=16, nota=CUAL)
P("puesto_trompo_pastor", "puesto_trompo_pastor", -31, "dato", JUNTO + " (puesto_tacos_rojo y puesto_tacos_blanco)", LUGAR + " " + FONDOS, prio=2, dist=16, nota=CUAL)
P("puesto_tamales_vapor", "puesto_tamales_vapor", -31, "dato", JUNTO + " (puesto_tamales y carrito_camotes)", LUGAR + " " + FONDOS, prio=2, dist=16, nota=CUAL)
P("puesto_elotes", "puesto_elotes", -31, "dato", JUNTO + " (puesto_elotes y carrito_elotes)", LUGAR + " " + FONDOS, prio=2, dist=16, nota=CUAL)
P("puesto_fritura", "puesto_fritura", -31, "dato", "al abrir el menú de un puesto que vende quesadillas o gorditas", "VM/WorldMapStreetFood.kt#openStreetFoodMenu", prio=2, dist=8,
  nota="entra por la voz «junto» mientras streetFoodStall sea de tacos")
P("puesto_jugos", "puesto_jugos", -31, "dato", JUNTO + " (puesto_jugos)", LUGAR + " " + FONDOS, prio=2, dist=16, nota=CUAL)
P("puesto_herramienta_taller", "puesto_herramienta_taller", -31, "falta", "no hay taller de banqueta: en 3D solo hay fachadas de taller", prio=2)
P("cuchillo_tabla", "cuchillo_tabla_*3", -29, "dato", "de rato en rato junto a un puesto de tacos o tortas abierto", RATO, prio=0, dist=12)
P("plancha_voltear", "plancha_voltear_*2", -30, "dato", "de rato en rato junto a un puesto de tacos abierto", RATO, prio=0, dist=12)
P("licuadora", "licuadora", -29, "dato", "de rato en rato junto a puesto_jugos", RATO, prio=0, dist=14)
P("servir_plato", "servir_plato_*2", -28, "ya", "comprar en un puesto, antes de comer", COMPRA)
P("destapar_vaporera", "destapar_vaporera", -28, "ya", "comprar un tamal, en vez del plato", COMPRA)
P("servir_atole", "servir_atole", -28, "ya", "comprar atole, antes de beber", COMPRA)
P("moneda", "monedas_pago_*3", None, "ya", "pagar en un puesto", COMPRA, sigue=2, nota="se suman a MONEDA de T12")
P("billete", "billete", -30, "ya", "pagar de $28 para arriba (torta y hamburguesa) o a un vendedor del campus", COMPRA + " VM/WorldMapViewModel.kt#buyItemFromVendor")
P("comprar_comida", "comprar_comida", -29, "ya", "aviso de compra hecha en un puesto", COMPRA)
P("sin_dinero", "sin_dinero", -28, "ya", "querer comprar sin dinero (FoodSale.NO_MONEY y la tienda de supervivencia)",
  "VM/WorldMapStreetFood.kt#buyStreetFood VM/WorldMapSurvival.kt#buySurvivalItem VM/WorldMapSurvival.kt#buyBoards")
P("comer", "masticar_1 masticar_2 masticar_4", -28, "ya", "comer: una mordida distinta cada vez", COMPRA + " VM/WorldMapLoot.kt#eatRaw", sigue=2, nota="se suman a COMER")
P("beber", "sorber_*2", None, "ya", "beber atole en el puesto", COMPRA, sigue=2, nota="se suman a BEBER de T12; el sorbo caliente va mejor con el atole")
P("campana_paletero", "campana_paletero_*2", -29, "dato", "de día cerca de carrito_paletas o carrito_helados, como el silbato de camotes", LUGAR + " " + RATO, prio=0, dist=40)
P("silbato_globero", "silbato_globero", -29, "dato", "de día cerca de un globero de parque o plaza", LUGAR + " " + RATO, prio=0, dist=40)
P("carrito_ruedas", "carrito_ruedas_*2", -30, "falta", "los carritos no se mueven", prio=0)
P("puesto_cae", "puesto_cae_*2", -19, "ya", "llevarse un puesto o un carrito con el coche", TUMBAR, dist=30, sustituye="choque_contra_lamina en puesto_* y carrito_*")
P("puesto_cae", "atropello_puesto_*2", -19, "ya", "llevarse un puesto o un carrito con el coche", TUMBAR, sigue=3, dist=30, sustituye="choque_contra_lamina en puesto_* y carrito_*")
R("exprimir_limon", "exprimir_limon", -30, "dudoso y sin evento: nadie exprime limón en el juego")
R("comer", "masticar_3", -28, "dudoso: el chasquido parece burbuja, y comer ya tiene otras cuatro variantes", "comer", COMPRA, "ya")

# ── A3: golpes y objetos ────────────────────────────────────────────────────────────────────────────────────────────────
MANO = "golpe con las manos que sí alcanza a alguien"
SUMA = "se suman a las de T12: sube el número de nextInt en sonarGolpe"
P("golpe_puno", "golpe_puno_cuerpo_*5", None, "ya", MANO, GOLPE, sigue=4, nota=SUMA)
P("golpe_puno", "golpe_puno_cara_*4", None, "ya", MANO, GOLPE, sigue=9, nota=SUMA)
P("golpe_patada", "golpe_patada_cuerpo_*4", None, "ya", "uno de cada cuatro golpes con las manos", GOLPE, sigue=3, nota=SUMA)
P("bate", "golpe_bate_*3", None, "ya", "golpe con bate, martillo o palanca", GOLPE, sigue=2, nota="se suman a BATE de T12")
P("bate_lamina", "bate_lamina_*2", -21, "dato", "golpe con arma de mano cuando lo más cercano es un coche", GOLPE, nota="sonarGolpe ya recorre npcs, que trae coches: falta mirar el tipo")
P("bate_madera", "bate_madera_*2", -23, "dato", "zombis que golpean una puerta con tablas, uno por segundo", "VM/WorldMapDoors.kt#updateBarricadeWear", dist=25)
P("filo_aire", "filo_aire_*3", -27, "ya", "fallar con cuchillo, machete o hacha", GOLPE, nota="hoy suena GOLPE_FALLADO")
P("filo_golpe", "filo_golpe_*3", -22, "ya", "pegar con cuchillo, machete o hacha", GOLPE, sustituye="AUDIO/golpemano.mp3 (playPunch) en cuchillo y machete, BATE en el hacha")
P("sarten_golpe", "sarten_golpe_*2", -22, "ya", "pegar con el sartén", GOLPE, sustituye="bate en WeaponKind.SARTEN")
P("palo_golpe", "palo_golpe_*3", -23, "ya", "pegar con el palo o el palo con clavos", GOLPE, sustituye="bate en WeaponKind.PALO y PALO_CLAVOS")
P("bloqueo", "bloqueo_*3", -24, "falta", "en el mundo nadie se cubre: no hay bloqueo")
P("golpe_fallado", "fallo_aire_*4", None, "ya", "golpe sin nadie al alcance", GOLPE, sigue=3, nota=SUMA)
P("caida_cuerpo", "caida_concreto_*3", None, "ya", "alguien cerca cae al suelo", MEZCLA + "caidas", sigue=3, dist=30, nota="se suman a las de T12: nextInt(2) pasa a nextInt(5)")
P("caida_pasto", "caida_pasto_*2", -25, "dato", "alguien cae en pasto o tierra", MEZCLA + "caidas", dist=30, nota="usar LugarSonido3d.piso.suelto")
P("caida_lamina", "caida_lamina_*2", -22, "dato", "atropellar a alguien: cae sobre el cofre", MUNDO + "conducir3dTick " + MEZCLA + "caidas", dist=30, nota="caída a menos de 4 m mientras se maneja")
P("disparo_cercano", "disparo_cercano_*3", -17, "ya", "disparar pistola o escopeta", "VM/WorldMapCombat.kt#performPlayerAttack IN/zombies/viewmodel/ZombieCombat.kt#playShoot",
  sustituye="AUDIO/disparo.mp3 (playShoot)")
P("disparo_lejano", "disparo_lejano_*2", -25, "ya", "la policía le dispara al jugador o a un zombi",
  "VM/WorldMapWanted.kt#runPoliceTick VM/WorldMapSurvival.kt#updatePoliceSweep VM/WorldMapViewModel.kt#pendingPoliceShots", dist=140)
P("bala_lamina", "bala_lamina_*2", -22, "dato", "disparar sin darle a nadie, con un coche al alcance y de frente", "VM/WorldMapCombat.kt#performPlayerAttack", dist=40,
  nota="en vez de bala_concreto si hay un coche en remoteEntities; la policía nunca le tira a un coche: PoliceManager solo dispara si el jugador va a pie")
P("bala_concreto", "bala_concreto_*2", -24, "dato", "disparar sin darle a nadie", "VM/WorldMapCombat.kt#performPlayerAttack", dist=40, nota="el blanco se busca 60 ms después del disparo: ahí se sabe si falló")
P("arma_sin_balas", "arma_sin_balas", -28, "ya", "disparar sin balas (ShotOutcome.NO_AMMO)", "VM/WorldMapCombat.kt#performPlayerAttack", sustituye="ERROR en ShotOutcome.NO_AMMO")
P("arma_recarga", "arma_recarga", -27, "ya", "recoger balas", "VM/WorldMapLoot.kt#pickUpSurvivalLoot", sustituye="RECOGER_OBJETO en LootKind.MUNICION")
P("vidrio_ventana", "vidrio_ventana_*3", -21, "ya", "romper una ventana con la mano", "VM/WorldMapLoot.kt#breakWindowByHand")
P("vidrio_pisar", "vidrio_pisar_*2", -28, "ya", "trepar por una ventana rota", "VM/WorldMapLoot.kt#climbWindowByHand")
P("madera_rompe", "madera_rompe_1 madera_rompe_3", -21, "ya", "los zombis tiran la puerta con tablas, o se rompe el palo o el bate", "VM/WorldMapDoors.kt#updateBarricadeWear VM/WorldMapCombat.kt#performPlayerAttack", dist=25)
P("maceta_rompe", "maceta_rompe_*2", -22, "ya", "llevarse macetas_geranio con el coche; hoy no suena", TUMBAR, dist=30)
P("bote_basura", "bote_basura_cae_1", None, "ya", "tumbar un bote de basura", TUMBAR, sigue=2, dist=30, nota="se suma a BOTE_BASURA de T12")
P("caja_carton", "caja_carton_*2", -27, "ya", "llevarse cajas_carton o huacales; hoy no suena", TUMBAR, dist=30)
P("reja_golpe", "reja_golpe_*2", -23, "ya", "forzar una puerta con la palanca", PUERTA, nota="antes de REJA_OXIDADA")
P("poste_cae", "poste_cae", -19, "falta", "los postes de luz no se tumban (no están en Bultos3d.DERRIBABLES)", dist=60)
P("hidrante", "hidrante", -25, "falta", "no hay hidrantes", dist=25)
R("madera_rompe", "madera_rompe_2", -21, "dudoso: se confunde con una palmada, y las variantes 1 y 3 cubren el evento", "se rompe una puerta con tablas", "VM/WorldMapDoors.kt#updateBarricadeWear", "ya")
R("bote_basura", "bote_basura_cae_2", -23, "dudoso: la rodadura suena a máquina, y bote_basura ya tiene dos variantes", "tumbar un bote de basura", TUMBAR, "ya")

# ── A4: coches y bicicletas ─────────────────────────────────────────────────────────────────────────────────────────────
P("choque_medio", "choque_cofre_*3", -17, "ya", "choque medio de frente", MEZCLA + "chocar", sigue=2, nota="se suman a CHOQUE_MEDIO")
P("choque_medio", "choque_lateral_*3", -17, "ya", "choque medio de costado contra otro coche", MEZCLA + "chocar", sigue=5,
  nota="se suman a CHOQUE_MEDIO; si se quiere separar el costado, runOverNpcs devuelve hacia dónde se empujó al otro coche")
P("choque_moto", "choque_moto_*2", -20, "ya", "llevarse una moto, una bici o un triciclo", TUMBAR, dist=30, sustituye="choque_contra_lamina en moto, bici y triciclo")
P("defensa_cae", "defensa_cae", -24, "ya", "golpazo, 300 ms después", MEZCLA + "chocar")
P("vidrio_roto", "parabrisas_rompe_*2", None, "ya", "golpazo, encima del golpe", MEZCLA + "chocar", sigue=2, nota="se suman a VIDRIO_ROTO de T12")
P("atropello_cono", "atropello_cono_*2", -26, "ya", "llevarse un cono; hoy no suena", TUMBAR, dist=30)
P("tope", "tope_*3", -24, "dato", "pasar sobre un tope, más fuerte si se va rápido", "S3/CiudadPlan.kt#tope " + LUGAR, nota="es Objeto3d(\"tope\"): basta con la distancia al centro del coche")
P("bache", "bache_*3", -25, "dato", "pasar por una coladera, o de rato en rato en calles de piso_asfalto_bacheo", "S3/CiudadPlan.kt#pinta S3/ArteCiudad.kt#arroyo",
  nota="las coladeras son Zona.pintas con Celda.coladera")
P("banqueta_subir", "banqueta_subir_*2", -25, "dato", "el coche sube a la banqueta: rejilla.borde cambia de signo", MUNDO + "conducir3dTick S3/LugarSonido3d.kt#mirar")
P("cambio_velocidad", "cambio_velocidad_*3", None, "ya", "pasar de marcha media a alta o meter reversa", MEZCLA + "motor", sigue=2, nota="se suman a CAMBIO_VELOCIDAD de T12")
P("motor_tose", "motor_tose_*2", -25, "ya", "el puente falla y el coche no arranca (BoardingMethod.HOTWIRE_FAILED)", "VM/WorldMapSurvival.kt#resolveBoarding")
P("motor_muere", "motor_muere", -25, "ya", "se acaba la gasolina o la batería, o el coche queda destruido",
  "VM/WorldMapVehicleSurvival.kt#burnFuel VM/WorldMapVehicleSurvival.kt#stepBattery VM/WorldMapVehicleSurvival.kt#damageVehicle")
P("acelerones", "acelerones_*3", -30, "dato", "un coche detenido cerca acelera en neutral, muy de vez en cuando", MEZCLA + "seDetuvo", prio=0, dist=30)
P("claxon_lejano", "claxon_lejano_*4", -32, "dato", "de rato en rato junto a una avenida, de día", RATO, prio=0, dist=150)
P("claxon_largo", "claxon_largo_*2", -24, "dato", "un coche lleva 3 s parado detrás del jugador que estorba en la calle", MEZCLA + "elegir", dist=35)
P("robar_coche_jalon", "robar_coche_jalon_*2", -22, "ya", "sacar a un conductor de su coche, o que te saquen", "VM/WorldMapInteractions.kt#onInteractButtonPressed VM/WorldMapWanted.kt#forceExitVehicle")
P("radio_policia_estatica", "radio_policia_estatica_*3", -31, "dato", "de rato en rato al manejar una patrulla, que no lleva música", MUSICA + " " + RATO, prio=0)
RUEDA = "manejar sobre {}, más fuerte con la velocidad"
VOZ = "pide una voz de bucle más en la mezcla, para las llantas"
P("llanta_asfalto", "llanta_asfalto", -34, "dato", RUEDA.format("pavimento"), MEZCLA + "motor", prio=2, nota=VOZ)
P("llanta_tierra", "llanta_tierra", -33, "dato", RUEDA.format("tierra o grava"), MEZCLA + "motor", prio=2, nota=VOZ)
P("llanta_pasto", "llanta_pasto", -33, "dato", RUEDA.format("pasto"), MEZCLA + "motor", prio=2, nota=VOZ)
P("llanta_adoquin", "llanta_adoquin", -33, "dato", "manejar sobre una plaza (Piso3d.LOSETA); ningún arroyo es de adoquín", MEZCLA + "motor", prio=2, nota=VOZ)
P("llanta_mojada", "llanta_mojada", -33, "dato", RUEDA.format("calle mojada, con lluvia"), MEZCLA + "motor", prio=2, nota=VOZ)
P("viento_velocidad", "viento_velocidad", -33, "dato", "manejar a más del 70 % de la velocidad máxima", MEZCLA + "motor", prio=2, nota="puede ocupar la voz de las llantas a alta velocidad")
P("motor_danado", "motor_danado", -29, "dato", "manejar con el coche a menos del 30 % de salud", "VM/WorldMapVehicleSurvival.kt#damageVehicle " + MEZCLA + "motor", prio=2, nota="puede ocupar la voz del ralentí")
P("llanta_ponchada_rueda", "llanta_ponchada_rueda", -28, "falta", "no se ponchan llantas", prio=2)
R("bicicleta_pedaleo", "bicicleta_pedaleo", -33, "dudoso y sin evento: nadie pedalea, las bicis son objetos de banqueta", prio=2)

# ── A5: ciudad, clima y zombis ──────────────────────────────────────────────────────────────────────────────────────────
P("ambiente_avenida_amanecer", "ambiente_avenida_amanecer", -31, "dato", "avenida de 5 a 7 de la mañana", FONDOS, prio=2)
P("ambiente_hora_pico", "ambiente_hora_pico", -29.5, "dato", "avenida de 7 a 9 y de 18 a 20", FONDOS, prio=2)
P("ambiente_colonia_noche", "ambiente_colonia_noche", -33, "dato", "calle que no es avenida, de noche; los grillos quedan para parques y campus", FONDOS, prio=2, sustituye="ambiente_noche_grillos en TipoLugar.CALLE")
P("ambiente_plaza_tarde", "ambiente_plaza_tarde", -31, "dato", "a menos de 30 m del centro de una plaza, de día", "S3/LugarSonido3d.kt#mirar " + FONDOS, prio=2, dist=30)
P("ambiente_campus_pasillo", "ambiente_campus_pasillo", -36, "dato", "cuarto za_edificio de la ESCOM en paz: tiene pasillo y salones", "IN/zombies/ui/ZombieGameScreen.kt#ZombieGameScreen AU/SonidoDeLugar.kt#SonidoDeLugar",
  prio=2, nota="con room.id == \"za_edificio\" y sin zombieModeActivated; EdificioScreen existe, pero ninguna puerta lleva ahí")
P("ambiente_laboratorio_computo", "ambiente_laboratorio_computo", -36, "falta", "no hay sala de cómputo a donde entrar: los laboratorios de la ENCB son de química", prio=2)
P("ambiente_cancha", "ambiente_cancha", -31, "dato", "cancha de la ESCOM en paz, campo de futbol del deportivo, y en 3D sobre una huella CANCHA",
  "IN/zombies/ui/ZombieGameScreen.kt#ZombieGameScreen IN/escom/ui/DeportivoFutbolScreen.kt#DeportivoFutbolScreen S3/LugarSonido3d.kt#mirar", prio=2, dist=20,
  nota="en la ESCOM, con room.id == \"za_canchas_futbol\"; CanchasFutbolScreen existe, pero ninguna puerta lleva ahí")
P("ambiente_estacionamiento", "ambiente_estacionamiento", -34, "falta", "no hay estacionamiento techado: el de la ESCOM está al aire libre", prio=2)
P("ambiente_metro_taquilla", "ambiente_metro_taquilla", -32, "dato", "estación de metro antes de pasar el torniquete", "AU/SonidoDeLugar.kt#SonidoDeEstacion", prio=2)
P("ambiente_metro_frenado", "ambiente_metro_frenado", -32, "dato", "andén mientras llega el tren, antes de abordar", "AU/SonidoDeLugar.kt#SonidoDeEstacion", prio=2)
P("ambiente_viento_arboles", "ambiente_viento_arboles", -33, "dato", "parque con niebla (Weather.FOG) o por la tarde", FONDOS, prio=2)
P("ambiente_tormenta", "ambiente_tormenta", -29, "dato", "lluvia de noche; lluviaDe ya escoge entre ligera y fuerte por la hora", MEZCLA + "lluviaDe", prio=2)
P("ambiente_granizo", "ambiente_granizo", -28, "falta", "el clima no tiene granizo: Weather solo trae CLEAR, RAIN y FOG", prio=2)
P("ambiente_apagon", "ambiente_apagon", -35, "dato", "de noche, sin luz en la ciudad (BlackoutRules.active)", "VM/WorldMapSurvival.kt#announceBlackout " + FONDOS, prio=2, nota="la mezcla 3D no recibe todavía el apagón")
P("ambiente_zombis_lejos", "ambiente_zombis_lejos", -34, "dato", "modo zombi, de noche (globalZombieMode)", "ST/WorldMapState.kt#globalZombieMode " + FONDOS, prio=2, nota="la mezcla 3D no recibe todavía el modo zombi")
P("ave_canto", "ave_canto_*5", -33, "dato", "de día en parques, campus y calles, un ave cada vez", RATO, prio=0, dist=40)
P("paloma_arrullo", "paloma_arrullo_*2", -33, "dato", "de día cerca de una plaza", RATO, prio=0, dist=30)
P("paloma_vuelo", "paloma_vuelo_1 paloma_vuelo_2", -30, "dato", "de día, al llegar corriendo a una plaza", RATO, prio=0, dist=25, sustituye="T12 paloma_vuela (no está en el juego)")
P("perro_lejano", "perro_lejano_*3", -35, "dato", "de noche en calles que no son avenida, cada 1 a 4 minutos", RATO, prio=0, dist=150)
P("gato_ronroneo", "gato_ronroneo", -31, "ya", "acariciar al gato, después del maullido", "VM/WorldMapInteractions.kt#handleInteraction", nota="se suma a GATO: no quita nada")
P("gato_bufa", "gato_bufa", -29, "dato", "pegar o disparar con un gato a menos de 5 m", GOLPE + " S3/Escena3d.kt#GATO", dist=10)
P("avion_pasa", "avion_pasa", -35, "dato", "de rato en rato, cada 3 a 8 minutos", RATO, prio=0, dist=400)
P("helicoptero_pasa", "helicoptero_pasa", -30, "dato", "al llegar a 4 estrellas, antes del helicóptero fijo de las 5", MEZCLA + "policia", dist=200)
P("camion_basura", "camion_basura_*2", -27, "falta", "no hay camión de basura", prio=0)
P("porton_lamina", "porton_lamina_*2", -25, "dato", "entrar a una bodega, cochera o taller en supervivencia (SearchProfile.TALLER)", "VM/WorldMapLoot.kt#enterBuildingInterior",
  nota="building.profile ya lo dice; no va en sonarPuerta: solo ve las puertas del campus, y todas son de escuela")
P("cortina_local", "cortina_local_*2", -30, "dato", "a las 9 y a las 21 en calles con negocios, lejos y de un lado", RATO, prio=0, dist=50, sustituye="T12 cortina_metalica_subir y cortina_metalica_bajar (no están en el juego)")
P("lluvia_gota", "lluvia_gota_*3", -33, "dato", "con lluvia, a menos de 3 m de un puesto o del parabús", RATO, prio=0, dist=3)
P("charco", "charco_*3", -27, "dato", "uno de cada seis pasos con lluvia, en vez de PASO_…_AGUA", MEZCLA + "aPie", nota="aparte de Piso3d: VARIANTES es 4 para todos los pisos")
P("apagon_golpe", "apagon_golpe", -24, "ya", "empieza el apagón, 600 ms después de TRANSFORMADOR_TRUENA", "VM/WorldMapSurvival.kt#announceBlackout")
PLANTA = "IN/zombies/viewmodel/ZombieGeneratedInterior.kt#searchNearbyFurniture"
P("luz_regresa", "luz_regresa", -27, "ya", "vuelve la luz de un interior al encender su generador, 1 s después de PLANTA_LUZ_ARRANCA", PLANTA,
  nota="solo en GeneratorResult.STARTED; en la calle la luz nunca regresa: el apagón solo se quita con una partida nueva")
P("planta_luz_arranca", "planta_luz_arranca", -27, "ya", "encender el generador de un interior con un bidón, durante el apagón", PLANTA, nota="solo en GeneratorResult.STARTED")
P("planta_luz_marcha", "planta_luz_marcha", -32, "dato", "estar en un interior con el generador encendido (dura 10 minutos)", PLANTA + " IN/zombies/ui/ZombieGameScreen.kt#ZombieGameScreen AU/SonidoDeLugar.kt#SonidoDeLugar",
  prio=2, nota="mientras PowerRules.powered(ahora, InteriorLootBridge.poweredUntil[edificio])")
P("zombi_gemido", "zombi_gemido_*6", -28, "ya", "hay un zombi cerca (cada 150 vueltas del juego)", "VM/WorldMapViewModel.kt#playZombieNear IN/zombies/viewmodel/ZombieGameTick.kt#playZombieNear",
  dist=40, sustituye="AUDIO/zombie.mpeg (playZombieNear)")
P("zombi_ataque", "zombi_ataque_*4", -22, "ya", "un zombi muerde al jugador", "VM/WorldMapSurvival.kt#onZombieBite VM/WorldMapCombat.kt#applyNpcContactDamage")
P("zombi_cae", "zombi_cae_*3", -24, "ya", "un zombi muere", "VM/WorldMapSurvival.kt#onZombieKilled", dist=30, nota="en vez de CAIDA_CUERPO cuando el que cae es un zombi")
P("zombi_arrastra", "zombi_arrastra_*3", -33, "dato", "un zombi camina cerca (Pose3d.ZOMBI)", MEZCLA + "caidas S3/Escena3d.kt#Pose3d.ZOMBI", prio=0, dist=15)
R("paloma_vuelo", "paloma_vuelo_3", -30, "dudoso: suena a tela sacudida, y las variantes 1 y 2 cubren el evento", "al llegar corriendo a una plaza", RATO, "dato", prio=0)

# ── A6: música e interfaz ───────────────────────────────────────────────────────────────────────────────────────────────
RADIO = "radio del coche: toda entrada RADIO_ suena sola"
P("musica_radio", "musica_radio_cumbia_2 musica_radio_norteno_2 musica_radio_hiphop musica_radio_banda musica_radio_trova musica_radio_mambo", -24, "ya", RADIO, MUSICA, nota=PILAS)
P("musica_plaza", "musica_plaza_sonidero", -24, "ya", "junto a los bafles de una plaza, de 10 a 22 h", MUSICA, dist=45, sustituye="musica_radio_cumbia_sonidera en la plaza (sigue en la radio)")
P("musica_plaza", "musica_plaza_organillero", -24, "dato", "junto al organillo de una plaza o al organillero", "S3/CiudadPlan.kt#armarPlaza " + MUSICA, dist=25)
P("musica_plaza", "musica_plaza_mariachi", -24, "dato", "hay un mariachi entre la gente de la plaza", "S3/ReglasGente.kt#mariachi_traje_charro_negro " + MUSICA, dist=25)
P("musica_plaza", "musica_plaza_danzante", -24, "dato", "hay un danzante entre la gente de la plaza", "S3/ReglasGente.kt#danzante_penacho_plumas " + MUSICA, dist=25)
P("musica_tema_exploracion", "musica_tema_exploracion_lluvia", -29, "dato", "a pie con lluvia", MUSICA)
P("musica_tema_campus", "musica_tema_campus", -29, "dato", "a pie dentro de un campus, de día", MUSICA)
P("musica_tema_persecucion", "musica_tema_persecucion_2", -25, "ya", "búsqueda de 1 a 3 estrellas, alternada con TEMA_PERSECUCION", MUSICA)
P("musica_tema_zombis", "musica_tema_zombis", -29, "dato", "modo zombi con zombis cerca", "ST/WorldMapState.kt#globalZombieMode " + MUSICA, nota="la mezcla 3D no recibe todavía el modo zombi")
P("musica_tema_apagon", "musica_tema_apagon", -31, "dato", "a pie de noche con apagón", "VM/WorldMapSurvival.kt#announceBlackout " + MUSICA, nota="la mezcla 3D no recibe todavía el apagón")
P("musica_tema_sigilo", "musica_tema_sigilo", -31, "dato", "andar agachado en supervivencia", "VM/WorldMapLoot.kt#toggleSneak " + MUSICA, nota="la mezcla 3D no recibe todavía el sigilo")
P("ui_toque", "ui_toque_*3", -32, "dato", "tocar una opción de menú; hoy los menús son mudos", "UI/components/OptionsMenu.kt#OptionsMenu", nota="cada botón tiene su onClick: falta un solo lugar por donde pasen")
P("ui_atras", "ui_atras", -32, "dato", "cerrar un menú", "UI/components/OptionsMenu.kt#OptionsMenu")
P("ui_guardar", "ui_guardar", -29, "ya", "se guarda la partida", "VM/WorldMapSaveGame.kt#saveGame", nota="solo con auto = false; el guardado solo corre cada rato")
P("ui_foto", "ui_foto", -30, "falta", "no hay cámara de fotos en el mundo 3D")
P("ui_mapa_abrir", "ui_mapa_abrir", -29, "ya", "leer el mapa de papel y abrir el mapa del metro", "VM/WorldMapLoot.kt#readMap IN/escom/ui/MetroStationInteriorScreen.kt#MetroMapOverlay(")
P("ui_mapa_cerrar", "ui_mapa_cerrar", -29, "ya", "cerrar el mapa del metro (showTransitMap pasa a falso)", "IN/escom/ui/MetroStationInteriorScreen.kt#MetroMapOverlay(")
P("ui_dinero_sube", "ui_dinero_sube", -30, "ya", "entra dinero (coleccionable o misión)", "VM/WorldMapEconomy.kt#addMoney")
P("ui_dinero_baja", "ui_dinero_baja", -30, "ya", "sale dinero", "VM/WorldMapEconomy.kt#addMoney", nota="en los puestos ya suenan MONEDA y COMPRAR_COMIDA: ahí, callarlo")
P("ui_objeto_nuevo", "ui_objeto_nuevo", -28, "ya", "recoger un coleccionable", "VM/WorldMapInteractions.kt#onClaimCollectiblePressed")
P("ui_arma_cambiar", "ui_arma_cambiar_*2", -28, "ya", "equipar otra arma", "VM/WorldMapLoot.kt#equipSurvivalWeapon", sustituye="ABRIR_MOCHILA al equipar")
P("ui_hambre", "ui_hambre", -28, "ya", "aviso de hambre", "VM/WorldMapSurvival.kt#announceConditions")
P("ui_sed", "ui_sed", -28, "ya", "aviso de sed", "VM/WorldMapSurvival.kt#announceConditions")
P("ui_cansancio", "ui_cansancio", -28, "ya", "aviso de cansancio", "VM/WorldMapSurvival.kt#announceConditions")
P("ui_fabricar", "ui_fabricar", -28, "ya", "se termina de fabricar algo", "VM/WorldMapSurvival.kt#finishCraft", sustituye="AUDIO/items.mpeg (playItem) al fabricar")
P("ui_mision_falla", "ui_mision_falla", -25, "ya", "aparece la pantalla de misión fallida", "UI/WorldMapScreen.kt#(uiState.showMissionFailed)", nota="antes de TEMA_DERROTA")
P("ui_zona_nueva", "ui_zona_nueva", -28, "ya", "cambia el nombre del lugar en pantalla", MUNDO + "mundo3dTick", nota="descanso de 60 s: en las orillas el nombre va y viene")
P("sube_nivel_busqueda", "ui_estrella_sube_*3", None, "ya", "sube una estrella", MEZCLA + "policia", sigue=2, nota="no al azar: 1 estrella SUBE_NIVEL_BUSQUEDA, 2 la _2, 3 la _3, 4 y 5 la _4")
P("baja_nivel_busqueda", "ui_estrella_baja", None, "ya", "baja una estrella", MEZCLA + "policia", sigue=2, nota="se suma a BAJA_NIVEL_BUSQUEDA de T12")

# ── A7: lo que viene de Titulación por Combate ──────────────────────────────────────────────────────────────────────────
RING = "el ring sigue usando el suyo"
P("golpe_puno", "combate_puno_leve_*2", None, "ya", MANO, GOLPE, sigue=13, nota=SUMA + "; " + RING)
P("golpe_puno", "combate_puno_medio_*2", None, "ya", MANO, GOLPE, sigue=15, nota=SUMA + "; " + RING)
P("golpe_puno", "combate_puno_fuerte_*2", None, "ya", MANO, GOLPE, sigue=17, nota=SUMA + "; " + RING)
P("golpe_patada", "combate_patada_leve_*2", None, "ya", "uno de cada cuatro golpes con las manos", GOLPE, sigue=7, nota=SUMA + "; " + RING)
P("golpe_patada", "combate_patada_media_*2", None, "ya", "uno de cada cuatro golpes con las manos", GOLPE, sigue=9, nota=SUMA + "; " + RING)
P("golpe_patada", "combate_patada_fuerte_*2", None, "ya", "uno de cada cuatro golpes con las manos", GOLPE, sigue=11, nota=SUMA + "; " + RING)
P("golpe_fallado", "combate_aire_leve_*2", None, "ya", "golpe sin nadie al alcance", GOLPE, sigue=7, nota=SUMA + "; " + RING)
P("golpe_fallado", "combate_aire_medio_*2", None, "ya", "golpe sin nadie al alcance", GOLPE, sigue=9, nota=SUMA + "; " + RING)
P("golpe_fallado", "combate_aire_fuerte_*2", None, "ya", "golpe sin nadie al alcance", GOLPE, sigue=11, nota=SUMA + "; " + RING)
P("aterrizaje", "combate_caer_*2", None, "ya", "caer de pie al terminar el salto", MEZCLA + "aPie", sigue=2, nota="se suman a ATERRIZAJE de T12")
P("combate_sirena", "combate_sirena", -20, "ya", "tocar el claxon en una patrulla", "VM/WorldMapViewModel.kt#honkHorn", sustituye="AUDIO/COMIC/policia1.mp3 (playPolice1) en la patrulla; el cómic lo sigue usando")
PEGA = "un policía a pie le pega al jugador"
SEXO = "el cuerpo sale de ReglasGente.policia(id); PoliceTick trae el daño, pero no qué policía pegó, y junta golpes con balazos: si shots viene vacío fue golpe"
P("combate_policia_h_ataque", "combate_policia_h_ataque", -24, "dato", PEGA + ", y es hombre", "VM/WorldMapWanted.kt#runPoliceTick S3/ReglasGente.kt#policia", dist=10, nota=SEXO)
P("combate_policia_h_ataque", "combate_esfuerzo_*2", -24, "dato", PEGA + ", y es hombre", "VM/WorldMapWanted.kt#runPoliceTick S3/ReglasGente.kt#policia", sigue=2, dist=10,
  nota="el grito de origen (maleGruntClip) es en el ring el de repuesto del policía hombre y el de todo hombre sin voz propia. " + SEXO)
P("combate_policia_m_ataque", "combate_policia_m_ataque_*2", -24, "dato", PEGA + ", y es mujer", "VM/WorldMapWanted.kt#runPoliceTick S3/ReglasGente.kt#policia", dist=10, nota=SEXO)
ROBOT = "; el robot sí está en el mundo 3D, con cuerpo propio, cuando el jugador lo elige"
P("combate_robot_ataque", "combate_robot_ataque", -25, "dato", "el jugador pega siendo el robot", GOLPE + " S3/Escena3d.kt#modeloSkin", nota="con e.selectedSkin == PlayerSkin.robot" + ROBOT)
P("combate_robot_dolor", "combate_robot_dolor", -25, "dato", "lastiman al jugador siendo el robot", "VM/WorldMapHealth.kt#takeDamage S3/Escena3d.kt#modeloSkin", nota="con e.selectedSkin == PlayerSkin.robot" + ROBOT)
CUERPO = "su personaje no está en el mundo 3D: "
R("combate_policia_m_dolor", "combate_policia_m_dolor", -25, "dudoso: la petición de calma se confunde con una orden, y el golpe a un policía ya suena con golpe_puno",
  "el jugador golpea a una policía", "VM/WorldMapCombat.kt#performPlayerAttack", "dato")
R("combate_tendero_dolor", "combate_tendero_dolor_1", -25, CUERPO + "quien elige al señor de la tienda sale con el cuerpo genérico «vendedor», igual que cualquier vendedor de la calle", donde="S3/Escena3d.kt#modeloSkin")
R("combate_tendero_dolor", "combate_tendero_dolor_2", -25, "dudoso y " + CUERPO + "sale con el cuerpo genérico «vendedor»", donde="S3/Escena3d.kt#modeloSkin")
R("combate_llorona_lejos", "combate_llorona_lejos", -33, CUERPO + "la Llorona solo existe en Titulación por Combate")
R("combate_charro_lejos", "combate_charro_lejos", -33, "dudoso (se confunde con un motor) y " + CUERPO + "quien elige al Charro Negro sale con el cuerpo genérico «abuelo»", donde="S3/Escena3d.kt#modeloSkin")
R("combate_electricidad", "combate_electricidad", -24, "dudoso (se confunde con un impacto) y sin evento: en el mundo nadie ataca con electricidad")

# Lo que GPT marcó como dudoso. Ninguna entra: o no tiene evento, o la familia ya tiene otra variante que lo cubre.
DUDOSOS = set("gato gallo combate_electricidad combate_policia_m_dolor combate_tendero_dolor_2 combate_charro_lejos exprimir_limon masticar_3 madera_rompe_2 "
              "bote_basura_cae_2 bicicleta_pedaleo paloma_vuelo_3".split())

# ── El método de preparar_sonidos.py, copiado para no depender de un archivo que otros editan ───────────────────────────
CALIDAD = {"corto": (22050, 3), "motor": (22050, 3), "ambiente": (22050, 2), "musica": (32000, 0.5)}


def clase(nombre, tipo):
    """Los bucles de 3 s llevan la calidad de los motores: se repiten cuatro veces más seguido que un ambiente."""
    return "musica" if "musica" in tipo else "corto" if "corto" in tipo else "motor" if tipo == "audio_bucle_3s" else "ambiente"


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


def giro_callado(m, hz):
    """Cuántas muestras atrasar la costura de un bucle para que caiga en lo más callado de los 0.3 s de antes: justo antes del golpe, no en él."""
    n, atras = int(hz * 0.04), int(hz * 0.3)
    e = np.cumsum(np.concatenate([[0], np.roll(m, atras + n // 2)[:atras + n] ** 2]))
    return atras - int((e[n:] - e[:-n])[:atras + 1].argmin())


def hacer(q):
    """
    Del WAV al OGG con su volumen de fábrica. Se vuelve a codificar, una sola vez y siempre desde el WAV, si algo no quedó a la altura de T12:
    la costura más sucia que la peor de allá (se corre a un momento callado), un pico que Android recortaría (se baja) o una pieza que ni
    a todo volumen llega a su nivel (se sube lo que deje su pico).
    """
    r = codificar(q)
    falta = r["nivel"] - 3 * r["chillon"] - r["dba"]
    aire = PICO_TOPE - r["pico_ogg"]
    ganancia = min(falta, aire) if falta > 0 and aire > 0 else min(aire, 0)
    gira = r.get("error_costura_db", -99) > COSTURA_TOPE
    if abs(ganancia) >= 0.3 or gira:
        r = codificar(q, ganancia if abs(ganancia) >= 0.3 else 0.0, gira)
    pedido = 10 ** ((r["nivel"] - 3 * r["chillon"] - r["dba"]) / 20)
    r["volumen"] = round(min(1.0, max(pedido, 0.01)), 2)
    r["le_falta_db"] = round(max(0, 20 * math.log10(pedido)), 1)
    r["suena_dba"] = round(r["dba"] + 20 * math.log10(r["volumen"]), 1)
    return r


CHILLONAS = set()  # (uso, familia): se llena antes de convertir


def es_chillon(q):
    med = medir(ORIGEN / q["tanda"] / f"{q['archivo']}.wav", q["tipo"])
    return med["pct_2a5k"] + med["pct_5k"] > 40 or med["pitido_pct"] >= 3


def codificar(q, ganancia=0.0, gira=False):
    a, f = q["archivo"], FILAS[q["archivo"]]
    c = clase(a, q["tipo"])
    hz, calidad = CALIDAD[c]
    bucle = c != "corto"
    wav = ORIGEN / q["tanda"] / f"{a}.wav"
    x, _ = leer(wav)
    m = a_ritmo(x.mean(1), hz, bucle)
    if not bucle:
        m = recortar(m, hz)
    giro = giro_callado(m, hz) if gira else 0
    m = np.roll(m, giro) * 10 ** (ganancia / 20)
    ruta = SALIDA / f["uso"] / f"{f['ogg']}.ogg"
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-f", "f32le", "-ar", str(hz), "-ac", "1", "-i", "-", "-c:a", "libvorbis", "-q:a", str(calidad),
                    "-map_metadata", "-1", "-bitexact", str(ruta)], input=m.astype("<f4").tobytes(), check=True)
    b = ruta.read_bytes()
    largo = struct.unpack("<q", b[b.rfind(b"OggS") + 6:][:8])[0]  # el largo que declara el archivo, como lo lee el juego
    d = decodificar(ruta, hz)
    r = {"tanda": q["tanda"], "archivo": a, "ogg": f"{f['ogg']}.ogg", "clase": c, "uso": f["uso"], "familia": f["familia"], "dudoso": a in DUDOSOS,
         "estado": f["estado"], "evento": f["evento"], "donde": con_linea(f["donde"]), "sustituye": f["sustituye"], "volumen": 0.0,
         "prioridad": "" if c == "musica" else f["prioridad"], "distancia_m": f["distancia_m"], "porque_no": f["porque_no"], "nota": f["nota"],
         "origen": q["referencia"] if q["tanda"] == "A7" else "", "bytes": len(b), "s": round(largo / hz, 3), "dba": round(sonoridad(d, hz), 1), "nivel": f["nivel"], "suena_dba": 0.0, "le_falta_db": 0.0,
         # Chillón: mucho entre 2 y 5 kHz, mucho siseo, o un tono agudo que manda. Se le baja el volumen, no se le cambia el sonido.
         # Si una variante lo es, baja toda su familia: salen al azar, y con 3 dB entre una y otra se oiría el brinco.
         "chillon": (f["uso"], f["familia"]) in CHILLONAS, "pico_ogg": db(np.abs(d).max()), "muestras_ok": largo == len(m),
         "graves_pct": graves(d, hz), "ganancia_db": round(ganancia, 1), "giro_ms": round(giro / hz * 1000), "descansoMs": int(math.ceil(largo / hz * 100 + 1) * 10), "descomprimido": largo * 2}
    if bucle:
        antes, despues = empalme(m, hz), empalme(d, hz)
        r |= {"salto_antes": antes["salto_p999"], "salto_ogg": despues["salto_p999"], "nivel_costura_antes": antes["nivel_costura_db"],
              "nivel_costura": despues["nivel_costura_db"], "error_costura_db": error_costura(m, d, hz)}
    return r


def con_linea(donde):
    """Comprueba que cada archivo y cada función existan hoy y les pone su renglón: «VM/WorldMapCombat.kt:79 performPlayerAttack»."""
    r = []
    for lugar in re.findall(r"(?:^|(?<= ))(?=(?:%s)/)(\S+?\.kt#\S+)" % "|".join(RUTAS), donde):
        corta, _, que = lugar.partition("#")
        carpeta, _, archivo = corta.partition("/")
        renglones = (RAIZ / RUTAS[carpeta] / archivo).read_text(encoding="utf-8").splitlines()
        nombre = que.strip("()")
        es = re.compile(r"\bfun (?:[\w.<>]+\.)?%s\(" % re.escape(nombre))
        n = next((i for i, t in enumerate(renglones, 1) if es.search(t)), None) or next((i for i, t in enumerate(renglones, 1) if que in t), None)
        assert n, f"no está {que} en {corta}"
        r.append(f"{corta}:{n} {nombre}")
    return " · ".join(r)


def niveles():
    """
    Una variante que se suma a una familia de T12 se empareja con lo que esas piezas dan de verdad (las que llegaron a su tope se
    quedaron cortas), no con lo que se les pidió.
    """
    viejos = {}
    with open(T12, encoding="utf-8-sig") as g:
        for q in csv.DictReader(g):
            viejos[q["ogg"][:-4]] = float(q["dba"]) + 20 * math.log10(float(q["volumen"])) + 3 * (q["chillon"] == "True")
    for f in FILAS.values():
        if f["nivel"] is None:
            de = [v for k, v in viejos.items() if re.fullmatch(re.escape(f["familia"]) + r"(_\d+)?", k)]
            assert de, f["familia"]
            f["nivel"] = round(sum(de) / len(de), 1)


def kotlin(filas):
    """Los renglones en el formato de SonidoMundo3d y MusicaMundo3d, agrupados por lo que hay que hacer con ellos."""
    def nombre(f):
        return f["ogg"][:-4].upper()

    def renglon(f):
        if f["clase"] == "musica":
            return f"    {nombre(f).removeprefix('MUSICA_')}({f['volumen']:.2f}f), // {f['estado']}"
        return f"    {nombre(f)}({f['volumen']:.2f}f{'' if f['clase'] == 'corto' else ', bucle = true'}), // {f['estado']}"

    def numero(n):
        n = re.search(r"_(\d+)$", n)
        return int(n[1]) if n else 1

    def orden(f):
        return numero(nombre(f))

    with open(RAIZ / RUTAS["S3"] / "SonidoMundo3d.kt", encoding="utf-8") as g:
        estan = set(re.findall(r"\b([A-Z][A-Z0-9_]+)\(\d", g.read()))
    entran = [f for f in filas if f["uso"] == "juego" and f["estado"] != "falta"]
    sueltos = [f for f in entran if f["clase"] != "musica"]
    cambian = [f for f in sueltos if nombre(f) in estan]
    nuevos = [f for f in sueltos if nombre(f) not in estan]
    l = ["// Pedido 03. Las variantes de una familia tienen que ir seguidas: SonidoMundo3d.variante cuenta renglones.", "",
         "// 1. Ya están en SonidoMundo3d: mismo nombre y archivo nuevo, cambia el volumen."] + [renglon(f) for f in cambian]
    familias = list(dict.fromkeys(f["familia"] for f in nuevos))
    pegadas = {k: [f for f in nuevos if f["familia"] == k] for k in familias}
    ultimo = {}
    for k in familias:
        de = [n for n in estan if re.fullmatch(k.upper() + r"(_\d+)?", n)]
        if de:
            ultimo[k] = max(de, key=numero)
    l += ["", "// 2. Se suman a una familia que ya existe: van justo después del renglón que se dice."]
    for k in ultimo:
        l += [f"    // después de {ultimo[k]}"] + [renglon(f) for f in sorted(pegadas[k], key=orden)]
    l += ["", "// 3. Nuevos."]
    for k in familias:
        if k not in ultimo:
            l += [renglon(f) for f in sorted(pegadas[k], key=orden)]
    l += ["", "// 4. MusicaMundo3d. Las RADIO_ entran solas a la radio."] + [renglon(f) for f in entran if f["clase"] == "musica"]
    l += ["", "// 5. Todavía no: el juego no tiene el evento. No se copian a assets hasta que exista."]
    l += ["    //" + renglon(f)[3:] for f in filas if f["uso"] == "juego" and f["estado"] == "falta"]
    return "\n".join(l) + "\n"


if __name__ == "__main__":
    with open(LISTA, encoding="utf-8-sig") as g:
        piezas = list(csv.DictReader(g))
    nombres = [q["archivo"] for q in piezas]
    assert len(piezas) == 324 and set(nombres) == set(FILAS), set(nombres) ^ set(FILAS)
    assert len({(f["uso"], f["ogg"]) for f in FILAS.values()}) == 324, "dos piezas con el mismo nombre de salida"
    assert all(f["porque_no"] for f in FILAS.values() if f["uso"] == "reserva" or f["estado"] == "falta"), "hay una que no entra y no dice por qué"
    assert DUDOSOS <= {a for a, f in FILAS.items() if f["uso"] == "reserva"}
    niveles()
    for u in ("juego", "reserva"):
        shutil.rmtree(SALIDA / u, ignore_errors=True)
        (SALIDA / u).mkdir(parents=True)
    with ThreadPoolExecutor(8) as ex:
        for q, si in zip(piezas, ex.map(es_chillon, piezas)):
            if si:
                CHILLONAS.add((FILAS[q["archivo"]]["uso"], FILAS[q["archivo"]]["familia"]))
        filas = list(ex.map(hacer, piezas))
    with open(SALIDA / "mapa.csv", "w", newline="", encoding="utf-8-sig") as g:
        w = csv.DictWriter(g, dict.fromkeys(k for r in filas for k in r))
        w.writeheader(); w.writerows(filas)
    (SALIDA / "entradas_kotlin.txt").write_text(kotlin(filas), encoding="utf-8")

    def suma(g):
        return f"{len(g)} archivos, {sum(r['bytes'] for r in g)} bytes"
    juego = [r for r in filas if r["uso"] == "juego"]
    entran = [r for r in juego if r["estado"] != "falta"]
    for e in ("ya", "dato", "falta"):
        print(e, suma([r for r in juego if r["estado"] == e]))
    print("reserva", suma([r for r in filas if r["uso"] == "reserva"]))
    for c in CALIDAD:
        print("entran,", c, suma([r for r in entran if r["clase"] == c]))
    total = sum(r["bytes"] for r in entran)
    print("ya + dato", suma(entran)); assert total <= TOPE_LOTE, f"{total} bytes: hay que quitar piezas"
    largos = [r["ogg"] for r in filas if r["clase"] != "musica" and r["descomprimido"] >= TOPE_MUESTRA]
    assert not largos, f"Android los cortaría: {largos}"
    print("pico peor", max(r["pico_ogg"] for r in filas), "| largo distinto:", [r["ogg"] for r in filas if not r["muestras_ok"]])
    b = [r for r in filas if "salto_ogg" in r]
    print("salto peor", sorted(((r["salto_ogg"], r["salto_antes"], r["ogg"]) for r in b), reverse=True)[:5])
    print("error de costura peor", sorted(((r["error_costura_db"], r["ogg"]) for r in b), reverse=True)[:6])
    print("nivel de costura cambia más", sorted(((round(abs(r["nivel_costura"] - r["nivel_costura_antes"]), 1), r["ogg"]) for r in b), reverse=True)[:4])
    print("vueltas a codificar: nivel o pico", sum(r["ganancia_db"] != 0 for r in filas), "| costura", [(r["ogg"], r["giro_ms"]) for r in filas if r["giro_ms"]])
    print("chillones", [r["ogg"] for r in entran if r["chillon"]])
    print("quedan bajos", [(r["ogg"], r["le_falta_db"]) for r in entran if r["le_falta_db"] > 1])
    print("puro grave", [(r["ogg"], r["graves_pct"]) for r in entran if r["graves_pct"] >= 85 and r["clase"] != "musica"])
