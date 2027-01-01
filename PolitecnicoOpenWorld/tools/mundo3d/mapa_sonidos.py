# A qué evento del juego va cada sonido del pedido 02 (T12). Lo usa preparar_sonidos.py.
# Estado: "ya" = el evento existe hoy en el código; "dato" = el juego ya sabe cuándo, falta escribir el disparo;
#         "falta" = el juego no tiene todavía ese evento.
# Las rutas cortas: VM = app/…/map_exterior/viewmodel, W3 = app/…/map_exterior/world3d, S3 = shared/…/map_exterior/world3d.

# Dudosos para GPT. Solo entran los tres cuyo evento existe hoy y que ningún otro sonido puede cubrir.
DUDOSOS = {
    "motor_deportivo_marcha_alta": "lo cubre motor_deportivo_marcha_media, que Android puede acelerar hasta el doble",
    "raspon_lamina": "no hay evento de raspar; el golpe lateral lo cubre choque_contra_lamina",
    "limpiaparabrisas": "no hay lluvia dibujada ni limpiadores en el mundo 3D",
    "comer": None,
    "perro_ladra_1": "no hay perros en el juego",
    "perro_ladra_2": "no hay perros en el juego",
    "gato": None,
    "gallo": "no hay gallos ni evento de amanecer",
    "ambiente_campus_murmullo_lejano_sin": "el campus lo cubren ambiente_parque_pajaros de día y ambiente_noche_grillos de noche",
    "ambiente_mercado_sin_palabras": "los tianguis los cubre ambiente_fonda_platos",
    "ambiente_lluvia_sobre_lamina": "lo cubre ambiente_lluvia_fuerte",
    "ambiente_estadio_lejano": "no hay evento de estadio",
    "fuego": None,
    "musica_radio_rock_urbano": "la radio tiene otras siete piezas",
}
# No es dudoso para GPT, pero no se pone por defecto.
RESERVA = {"alarma_sismica_generica_inventada_que":
           "no hay evento de sismo y un sonido de alerta puede asustar a alguien en la CDMX: que el dueño lo oiga y decida"}

# Nombres más claros que los que salieron cortados de la lista.
NOMBRES = {
    "motor_compacto_enfriado_por_aire": "motor_aire_ralenti", "motor_compacto_enfriado_por_aire_2": "motor_aire_marcha_media",
    "motor_compacto_enfriado_por_aire_3": "motor_aire_marcha_alta", "motor_compacto_enfriado_por_aire_4": "motor_aire_arranque",
    "motor_compacto_enfriado_por_aire_5": "motor_aire_apagado", "ambiente_campus_murmullo_lejano_sin": "ambiente_campus",
    "ambiente_mercado_sin_palabras": "ambiente_mercado", "alarma_sismica_generica_inventada_que": "alarma_sismica_inventada",
    "aviso_metro_tono_original": "aviso_metro",
}

# Vueltas por minuto con las que suena cada bucle (ralentí, media, alta), medidas por la separación de sus armónicos. Lo de los
# motores que existen hoy (26 Hz = 780, 96 Hz = 2880) salió igual que las constantes de ReglasSonido3d, así que la cuenta cuadra.
# El ralentí de camioneta, deportivo y patrulla es aproximado: depende de cuántos cilindros se supongan.
RPM = {
    "sedan_viejo": (810, 2160, 4020), "aire": (880, 2290, 3800), "camioneta": (900, 1880, 3680), "microbus": (675, 1600, 2930),
    "camion_carga": (835, 2105, 3650), "motocicleta": (1440, 3640, 9300), "deportivo": (925, 2960, 6830),
    "patrulla": (1010, 2350, 4920), "autobus": (900, 2340, 4020), "taxi": (840, 2445, 4640),
}
MODELOS = {
    "sedan_viejo": "tsuru, chevy, jetta, vento, versa, aveo, march, spark", "aire": "vocho, combi, taxi_vocho",
    "camioneta": "camioneta, camioneta_grande, pickup, urvan, vagoneta", "microbus": "pesero", "camion_carga": "camion_caja, trailer",
    "motocicleta": "sin modelo: la moto de hoy es un objeto de banqueta",
    "deportivo": "deportivo, corvette, charger, superdeportivo, superdeportivo_v12",
    "patrulla": "patrullas (Actor3d.torreta)", "autobus": "camion", "taxi": "taxi, taxi_aveo",
}

# Nivel buscado en dBA (ya con el volumen de fábrica). Referencia, los de hoy: calle −29, motor −26, puerta −22, choque −15.
# (archivos, nivel, estado, evento, dónde)
SUELTOS = [
    ("claxon_sedan claxon_compacto claxon_microbus claxon_camion_aire", -18, "ya", "tocar el claxon, según el modelo que se maneja", "VM/WorldMapViewModel.kt:1588"),
    ("claxon_moto", -18, "falta", "claxon de moto: no hay motos que se manejen", ""),
    ("claxon_musical_original", -20, "dato", "claxon del pesero, una de cada tantas veces", "VM/WorldMapViewModel.kt:1588"),
    ("derrape_corto derrape_largo", -18, "ya", "derrape: corto al empezar, largo si se sostiene más de 0.6 s", "S3/MezclaSonido3d.kt:175"),
    ("derrape_tierra", -20, "dato", "derrape fuera del pavimento (falta saber qué piso se pisa)", "S3/MezclaSonido3d.kt:175"),
    ("frenado_aire", -24, "dato", "pesero, camión o tráiler que se detiene", "S3/Escena3d.kt:328"),
    ("choque_leve choque_medio choque_fuerte", -17, "ya", "choque, según la fuerza de 0.4 a 1", "S3/MezclaSonido3d.kt:166"),
    ("choque_contra_poste", -18, "dato", "choque de frente contra un poste o árbol (Bultos3d)", "VM/WorldMap3d.kt:285"),
    ("choque_contra_lamina", -19, "ya", "tumbar tambos, señales, teléfonos, puestos y buzones", "W3/Motor3d.kt:268"),
    ("vidrio_roto", -22, "dato", "choque fuerte, encima del golpe", "S3/MezclaSonido3d.kt:166"),
    ("faro_roto", -23, "dato", "choque medio, encima del golpe", "S3/MezclaSonido3d.kt:166"),
    ("llanta_ponchada", -23, "falta", "no se ponchan llantas", ""),
    ("explosion_lejana explosion_cercana", -16, "falta", "no hay explosiones", ""),
    ("puerta_coche_abrir puerta_coche_cerrar", -23, "ya", "subir o bajar del coche: abrir y, 450 ms después, cerrar", "S3/MezclaSonido3d.kt:161"),
    ("puerta_camion", -23, "ya", "subir o bajar de pesero, camión o tráiler", "S3/MezclaSonido3d.kt:161"),
    ("cajuela", -24, "falta", "existe desde antes: en supervivencia se registran las cajuelas (WorldMapLoot.kt, LootKind.COCHE); lo decide el dueño", ""),
    ("cinturon", -29, "dato", "al subir, después de la puerta", "S3/MezclaSonido3d.kt:161"),
    ("freno_mano", -28, "dato", "al bajar, antes de la puerta", "S3/MezclaSonido3d.kt:161"),
    ("cambio_velocidad", -31, "dato", "al pasar de la marcha media a la alta o meter reversa", "S3/MezclaSonido3d.kt:99"),
    ("direccional", -32, "falta", "no hay direccionales", ""),
    ("limpiaparabrisas", -32, "falta", "no hay limpiadores", ""),
    ("raspon_lamina", -25, "falta", "no hay evento de raspar", ""),
    ("golpe_puno_1 golpe_puno_2 golpe_puno_3", -22, "ya", "golpe con las manos, al azar", "VM/WorldMapCombat.kt:108"),
    ("golpe_patada_1 golpe_patada_2", -22, "dato", "golpe con las manos que derriba", "VM/WorldMapCombat.kt:108"),
    ("golpe_fallado_1 golpe_fallado_2", -27, "dato", "golpe sin nadie al alcance (hoy suena igual que si pegara)", "VM/WorldMapCombat.kt:108"),
    ("caida_cuerpo_1 caida_cuerpo_2", -23, "ya", "alguien pasa a la pose CAIDO o es atropellado", "S3/Escena3d.kt:101"),
    ("salto", -28, "ya", "botón de saltar del mundo 3D", "S3/Escena3d.kt:140"),
    ("aterrizaje", -25, "ya", "fin del salto", "S3/Escena3d.kt:409"),
    ("empujon", -25, "ya", "empujar a los zombis (toque largo de X)", "VM/WorldMapCombat.kt:75"),
    ("puerta_madera_abrir puerta_madera_cerrar", -24, "ya", "abrir y cerrar puertas de casas", "VM/WorldMapDoors.kt:100"),
    ("puerta_metalica_abrir puerta_metalica_cerrar", -24, "dato", "abrir y cerrar puertas de negocios y de los campus", "VM/WorldMapDoors.kt:100"),
    ("reja_oxidada", -27, "dato", "abrir el acceso de un campus", "VM/WorldMapDoors.kt:100"),
    ("cortina_metalica_subir cortina_metalica_bajar", -27, "falta", "los negocios no abren ni cierran", ""),
    ("porton_electrico", -29, "falta", "no hay portones que se muevan", ""),
    ("timbre_casa", -27, "falta", "no se toca el timbre", ""),
    ("tocar_puerta", -24, "ya", "poner o quitar el seguro y forzar una puerta", "VM/WorldMapDoors.kt:69"),
    ("campana_escolar", -28, "dato", "hora en punto de clases dentro de un campus", "S3/Mundo3d.kt:131"),
    ("campana_iglesia", -30, "dato", "horas en punto, lejos", "VM/WorldMapSurvival.kt:848"),
    ("campana_camion_basura", -28, "falta", "no hay camión de basura", ""),
    ("silbato_policia", -25, "dato", "un policía a pie te empieza a perseguir", "VM/WorldMapWanted.kt:23"),
    ("silbato_camotes_vapor", -29, "dato", "de noche junto al carrito_camotes", "S3/CalleViva.kt:145"),
    ("silbato_afilador", -30, "dato", "de día, suelto y lejos en calles tranquilas", "S3/MezclaSonido3d.kt:93"),
    ("silbato_transito", -30, "falta", "ya hay policías de tránsito entre la gente, pero nada que los haga silbar", ""),
    ("moneda", -29, "dato", "recargar el boleto del Metro o Metrobús", "app/…/interiores/escom/viewmodel/TransitInteriorViewModel.kt:249"),
    ("caja_registradora", -27, "ya", "comprar a un vendedor", "VM/WorldMapViewModel.kt:1798 y VM/WorldMapSurvival.kt:718"),
    ("recoger_objeto", -28, "ya", "recoger algo del suelo", "VM/WorldMapDrops.kt:54 y VM/WorldMapLoot.kt:443"),
    ("guardar_objeto", -28, "ya", "soltar o guardar algo", "VM/WorldMapDrops.kt:69"),
    ("abrir_mochila", -28, "ya", "equipar un arma", "VM/WorldMapLoot.kt:1191"),
    ("comer", -28, "ya", "comer (hoy suena un clic genérico)", "VM/WorldMapLoot.kt:1106"),
    ("beber", -28, "ya", "beber agua sucia o del barril", "VM/WorldMapLoot.kt:1117"),
    ("abrir_refresco", -29, "ya", "tomar una bebida en ShineCTO (hoy es mudo), seguido de beber", "app/…/interiores/shinecto/viewmodel/ShineCTOViewModel.kt:252"),
    ("papel", -30, "dato", "leer una pista o un coleccionable", "VM/WorldMapInteractions.kt:259"),
    ("escribir_gis", -31, "falta", "no hay clases en el pizarrón", ""),
    ("teclado", -31, "falta", "no se usan computadoras", ""),
    ("clic_camara", -28, "falta", "no hay cámara de fotos en el mundo 3D", ""),
    ("notificacion_celular", -30, "dato", "aviso de objetivo nuevo", "VM/WorldMapSaveGame.kt:387 (objetivo nuevo)"),
    ("llamada_celular", -30, "falta", "no hay llamadas", ""),
    ("error", -28, "dato", "acción no permitida (sin balas, cansado)", "VM/WorldMapCombat.kt:89"),
    ("confirmar", -29, "ya", "elegir personaje", "app/…/main_menu/ui/NewGameCharacterDialog.kt:111"),
    ("mover_menu abrir_menu cerrar_menu", -31, "falta", "los menús hoy son mudos", ""),
    ("mision_nueva", -25, "dato", "empieza una misión", "VM/WorldMapMissionLog.kt:77, WorldMapMission2.kt:56 y WorldMapMission3.kt:67"),
    ("objetivo_cumplido", -25, "dato", "objetivo intermedio; el final sigue con MisionCumplida.mp3", "donde objectiveDone pasa a true"),
    ("sube_nivel_busqueda", -25, "ya", "sube una estrella", "VM/WorldMapWanted.kt:28"),
    ("baja_nivel_busqueda", -28, "ya", "baja una estrella", "VM/WorldMapWanted.kt:33"),
    ("cuenta_regresiva", -27, "falta", "no hay cuentas regresivas en el mundo 3D", ""),
    ("energia_baja", -26, "dato", "vida por debajo del 25 %, una sola vez (LowHealthAura)", "app/…/map_exterior/ui/WorldMapWidgets.kt:39"),
    ("curacion", -27, "ya", "venda o botiquín", "VM/WorldMapLoot.kt:798 y 1205"),
    ("pelota_futbol", -26, "falta", "en las canchas corren unos vecinos, pero sin balón", ""),
    ("balon_basquetbol", -27, "falta", "en las canchas corren unos vecinos, pero sin balón", ""),
    ("bate", -23, "dato", "golpe con bate, palo o palanca", "VM/WorldMapCombat.kt:108"),
    ("aerosol", -32, "falta", "no se pinta", ""),
    ("martillo", -26, "ya", "reja, barril y tablones en puertas", "VM/WorldMapLoot.kt:851 y 969"),
    ("taladro", -31, "ya", "desarmar un coche", "VM/WorldMapLoot.kt:925"),
    ("soldadura", -32, "falta", "no se suelda", ""),
    ("trueno_1 trueno_2 trueno_3", -20, "dato", "con clima RAIN, cada 20 a 60 s", "S3/MezclaSonido3d.kt:93"),
    ("perro_ladra_1 perro_ladra_2", -27, "falta", "no hay perros", ""),
    ("gato", -29, "ya", "acariciar al gato (hoy suena un clic genérico)", "VM/WorldMapInteractions.kt:245"),
    ("gallo", -30, "falta", "no hay gallos", ""),
    ("paloma_vuela", -28, "falta", "no hay palomas", ""),
    ("zanate", -33, "dato", "al atardecer en parques y campus, muy de vez en cuando", "S3/MezclaSonido3d.kt:93"),
    ("interruptor", -29, "ya", "encender la linterna y cambiarle pilas", "VM/WorldMapLoot.kt:981 y 990"),
    ("corto_electrico", -29, "falta", "no hay cortos", ""),
    ("transformador_truena", -22, "ya", "empieza el apagón de supervivencia", "VM/WorldMapSurvival.kt:337"),
    ("elevador_llega", -28, "falta", "no hay elevadores", ""),
    ("torniquete", -26, "ya", "pasar los torniquetes", "app/…/interiores/escom/viewmodel/TransitInteriorViewModel.kt:252 y 280"),
    ("puertas_metro", -26, "ya", "subir al tren", "app/…/interiores/escom/viewmodel/TransitInteriorViewModel.kt:274"),
    ("aviso_metro", -28, "ya", "antes de las puertas del tren", "app/…/interiores/escom/viewmodel/TransitInteriorViewModel.kt:274"),
    ("bolsa_plastico", -31, "dato", "tumbar bolsas de basura", "W3/Motor3d.kt:268"),
    ("bote_basura", -23, "ya", "tumbar un bote de basura", "W3/Motor3d.kt:268"),
    ("botella_rueda", -30, "falta", "no hay botellas sueltas", ""),
    ("lata_pateada", -30, "falta", "no hay latas sueltas", ""),
]
LUGAR = "app/…/interiores/"
BUCLES = [
    ("ambiente_avenida_dia ambiente_avenida_noche", -29.5, "ya", "junto a una avenida, según Ambiente3d.noche; hoy suena ambiente_calle siempre", "S3/MezclaSonido3d.kt:93"),
    ("ambiente_calle_tranquila", -31, "ya", "calles que no son avenida", "S3/MezclaSonido3d.kt:93"),
    ("ambiente_campus", -31, "dato", "dentro de un campus", "S3/Mundo3d.kt:131"),
    ("ambiente_parque_pajaros", -31, "dato", "parques y campus de día", "S3/Mundo3d.kt:131"),
    ("ambiente_mercado", -31, "dato", "junto a un tianguis", "S3/CiudadPlan.kt:796"),
    ("ambiente_fonda_platos", -31, "dato", "puestos de comida, tianguis y locales", "S3/CiudadPlan.kt:796"),
    ("ambiente_cantina", -31, "dato", "pantalla de ShineCTO", LUGAR + "shinecto/ui/ShineCTOScreen.kt"),
    ("ambiente_salon_clases_vacio", -36, "dato", "pantalla de edificio y auditorio", LUGAR + "escom/ui/EdificioScreen.kt"),
    ("ambiente_biblioteca", -36, "dato", "pantalla de biblioteca", LUGAR + "escom/ui/BibliotecaScreen.kt"),
    ("ambiente_laboratorio_ventilacion", -36, "falta", "no hay laboratorio a donde entrar en paz", ""),
    ("ambiente_cafeteria", -32, "dato", "pantalla de cafetería y palapas", LUGAR + "escom/ui/CafeteriaScreen.kt"),
    ("ambiente_anden_metro", -32, "dato", "estación de Metro y Metrobús", LUGAR + "escom/ui/MetroStationInteriorScreen.kt:650"),
    ("ambiente_vagon_movimiento", -32, "dato", "traslado en tren (fundido de viaje)", LUGAR + "escom/viewmodel/TransitInteriorViewModel.kt:274"),
    ("ambiente_taller_mecanico", -33, "falta", "en 3D solo hay fachadas de taller, sin lugar que mirar; en supervivencia sí se entra a talleres", ""),
    ("ambiente_construccion", -33, "dato", "junto a barrera_obra y trafitambo", "S3/CalleViva.kt:147"),
    ("ambiente_azotea_viento", -33, "falta", "no se sube a azoteas", ""),
    ("ambiente_noche_grillos", -33, "dato", "parques, campus y calles tranquilas de noche", "S3/Ambiente3d.kt:16"),
    ("ambiente_lluvia_ligera ambiente_lluvia_fuerte", -29, "dato", "clima RAIN de supervivencia", "VM/WorldMapSurvival.kt:848"),
    ("ambiente_lluvia_sobre_lamina", -31, "falta", "bajo un techo de lámina", ""),
    ("ambiente_dentro_coche", -33, "dato", "manejar en primera persona, en vez de la calle", "S3/MezclaSonido3d.kt:93"),
    ("ambiente_dentro_coche_lluvia", -31, "dato", "lo mismo con clima RAIN", "S3/MezclaSonido3d.kt:93"),
    ("ambiente_transformador_zumbando", -38, "falta", "zumbido continuo junto a un transformador; cansa", ""),
    ("ambiente_refrigerador", -38, "falta", "en 3D no se entra a tiendas; en supervivencia sí", ""),
    ("ambiente_fuente_agua", -32, "falta", "ya hay lugar: CiudadPlan.parque pone fuentes en los parques grandes sin plaza; lo decide el dueño", ""),
    ("ambiente_estadio_lejano", -33, "falta", "no hay evento de estadio", ""),
    ("ambiente_helicoptero_lejano", -31, "dato", "búsqueda de 5 estrellas", "VM/WantedManager.kt:58"),
    ("sirena_policia_lejana sirena_policia_cercana", -27, "ya", "patrulla con torreta: la cercana a menos de 25 m, la lejana después", "S3/Escena3d.kt:314"),
    ("sirena_ambulancia", -28, "falta", "no hay ambulancias", ""),
    ("alarma_coche", -31, "dato", "subirse a un coche ajeno estacionado, 8 s y se apaga", "VM/WorldMapInteractions.kt:78"),
    ("alarma_sismica_inventada", -31, "falta", "no hay sismos", ""),
    ("gas_silbando", -35, "falta", "no hay fugas", ""),
    ("fuego", -31, "ya", "fogata encendida, por distancia", "VM/WorldMapSurvival.kt:366"),
]
RADIO = "radio al manejar en 3D (falta) y radio de pilas de supervivencia"
MUSICA = [
    *[(f"musica_radio_{n}", -24, "dato", RADIO, "VM/WorldMapLoot.kt:1058")
      for n in ("salsa", "norteno", "rock_urbano", "electronica", "tropical_lenta", "bolero", "ska")],
    ("musica_radio_cumbia_sonidera", -24, "dato", "sonidero de las plazas, por distancia, y radio", "S3/CiudadPlan.kt:987"),
    ("musica_tema_persecucion", -25, "dato", "búsqueda de 1 a 3 estrellas", "VM/WorldMapWanted.kt:28"),
    ("musica_tema_persecucion_intensa", -24, "dato", "búsqueda de 4 o 5 estrellas", "VM/WorldMapWanted.kt:28"),
    ("musica_tema_exploracion_dia musica_tema_exploracion_noche", -29, "dato", "a pie y sin búsqueda, según la hora; el mapa hoy no tiene música", "S3/Ambiente3d.kt:16"),
    ("musica_tema_misterio", -28, "falta", "escenas de investigación: hoy ya suena investigar.wav", "app/…/AppNavGraph.kt:404"),
    ("musica_tema_victoria", -25, "dato", "pantalla de misión cumplida, después del jingle", "VM/WorldMapInteractions.kt:207"),
    ("musica_tema_derrota", -26, "dato", "muerte, arresto o misión fallida", "VM/WorldMapMisc.kt:54"),
    ("musica_tema_menu", -26, "falta", "el menú ya tiene mainsound.wav; elegir es del dueño", ""),
]


def mapa():
    """nombre final -> (nivel, estado, evento, dónde)"""
    r = {n: f[1:] for f in SUELTOS + BUCLES + MUSICA for n in f[0].split()}
    for fam in RPM:
        hay = "falta" if fam == "motocicleta" else "ya"
        for cola, nivel in (("ralenti", -28.5), ("marcha_media", -26.5), ("marcha_alta", -26.5)):
            r[f"motor_{fam}_{cola}"] = (nivel, hay, f"motor: {MODELOS[fam]}", "S3/MezclaSonido3d.kt:99 y 146")
        r[f"motor_{fam}_arranque"] = (-25, hay, f"subir al coche: {MODELOS[fam]}", "S3/MezclaSonido3d.kt:161")
        r[f"motor_{fam}_apagado"] = (-27, hay, f"bajar del coche: {MODELOS[fam]}", "S3/MezclaSonido3d.kt:161")
    pisos = {"concreto": ("ya", "paso sobre calle o banqueta; hoy suena el bucle caminar.mpeg/correr.mpeg"), "pasto": ("dato", "paso en parque"),
             "tierra": ("dato", "paso en lote o parque"), "grava": ("dato", "paso en andador de parque"),
             "madera": ("falta", "no hay pisos de madera"), "loseta": ("dato", "paso en plaza, campus e interiores"),
             "metal": ("falta", "no hay pisos de metal"), "agua": ("dato", "paso en la calle con clima RAIN")}
    for p, (estado, que) in pisos.items():
        for i in range(1, 5):
            r[f"paso_caminando_{p}_{i}"] = (-29, estado, que, "S3/Escena3d.kt:398")
            r[f"paso_corriendo_{p}_{i}"] = (-26, estado, que, "S3/Escena3d.kt:398")
    return r
