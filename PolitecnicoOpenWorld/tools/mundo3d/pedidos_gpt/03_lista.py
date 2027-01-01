# Escribe 03_lista.csv: los sonidos del pedido 03 (03_audios.md). Uso: python 03_lista.py
import csv
from pathlib import Path

AQUI = Path(__file__).parent
filas = []
C, B3, B12, M = 'audio_corto', 'audio_bucle_3s', 'audio_bucle_12s', 'audio_musica_40s'

def pon(tanda, tipo, texto):
    """Cada renglón: nombre*variantes | descripción | referencia (opcional)."""
    for r in texto.strip().splitlines():
        p = [x.strip() for x in r.split('|')]
        n, _, k = p[0].partition('*')
        for i in range(int(k or 1)):
            filas.append([tanda, f'{n}_{i + 1}' if k else n, tipo, p[2] if len(p) > 2 else '', p[1] + (f', variante {i + 1}' if k else '')])

# A1: se repiten sonidos del pedido 02 (mismo nombre).
pon('A1', C, '''
comer | mordida y masticación húmeda, no seca
gato | maullido suave, sin timbre nasal de síntesis
perro_ladra_1 | ladrido de perro mediano, con cuerpo
perro_ladra_2 | ladrido de perro chico, cada ladrido distinto
gallo | canto de gallo sin silbato en la nota final
limpiaparabrisas | ida y vuelta de la goma sobre vidrio mojado
raspon_lamina | lámina que raspa contra un muro, sin traqueteo de máquina
trueno_1 | trueno cercano: chasquido y cola; debe oírse en la bocina de un teléfono (energía entre 300 y 3000 Hz)
trueno_2 | trueno medio, igual de audible en un teléfono
trueno_3 | trueno lejano, igual de audible en un teléfono
explosion_lejana | explosión a varias calles, audible en un teléfono
choque_leve | choque leve con cuerpo y presencia
choque_medio | choque medio: lámina que se dobla y plásticos
choque_fuerte | choque fuerte: golpe, lámina y vidrio, mucho más contundente que el medio
choque_contra_poste | golpe seco contra un poste de metal
choque_contra_lamina | golpe contra una cortina o barda de lámina''')
pon('A1', B3, '''
motor_deportivo_marcha_alta | motor deportivo a muchas revoluciones, con pulsos irregulares, sin tono continuo''')
pon('A1', B12, '''
fuego | fogata: soplo grave continuo y chispas de distinto tamaño, sin madera que se rompe
ambiente_campus_murmullo_lejano_sin | patio de escuela a lo lejos, sin palabras, que no parezca viento
ambiente_mercado_sin_palabras | tianguis: bolsas, básculas, diablitos y murmullo sin palabras, sin tránsito
ambiente_lluvia_sobre_lamina | gotas de varios tamaños sobre techo de lámina
ambiente_estadio_lejano | multitud lejana que sube y baja, sin palabras
ambiente_noche_grillos | grillos claros (2 a 5 kHz) por turnos, con noche tranquila al fondo''')
pon('A1', M, 'musica_radio_rock_urbano | rock urbano original: batería, bajo y guitarra con distorsión más viva')

# A2: puestos y oficios de la calle (los puestos ya venden comida).
pon('A2', B12, '''
puesto_tacos_plancha | carne que chisporrotea en la plancha y espátula
puesto_trompo_pastor | trompo con gas encendido y cuchillo que rebana
puesto_tamales_vapor | vaporera que burbujea y suelta vapor
puesto_elotes | olla de elotes hirviendo
puesto_fritura | aceite de quesadillas y gorditas
puesto_jugos | exprimidor y licuadora a ratos
puesto_herramienta_taller | taller de banqueta: llaves, aire y golpes sueltos''')
pon('A2', C, '''
cuchillo_tabla*3 | picar cilantro y cebolla en tabla, ráfaga corta
plancha_voltear*2 | voltear carne en plancha caliente
servir_plato*2 | plato de plástico con papel que se pone en la barra
destapar_vaporera | tapa de vaporera y golpe de vapor
servir_atole | líquido espeso que cae en un vaso
exprimir_limon | limón exprimido
licuadora | licuadora que arranca y para
monedas_pago*3 | monedas sobre mostrador
billete | billete que se cuenta
comprar_comida | aviso corto y alegre de compra hecha
sin_dinero | aviso corto de que no alcanza, sin regañar
masticar*4 | masticación corta y natural
sorber*2 | sorbo de bebida caliente
campana_paletero*2 | campanitas de carrito de paletas
silbato_globero | silbato de globero, melodía original
carrito_ruedas*2 | carrito metálico empujado en banqueta
puesto_cae*2 | puesto de lámina y trastes que se viene abajo''')

# A3: golpes, objetos y superficies. Variantes para que no se note la repetición.
pon('A3', C, '''
golpe_puno_cuerpo*5 | puñetazo al cuerpo, seco y creíble
golpe_puno_cara*4 | puñetazo a la cara
golpe_patada_cuerpo*4 | patada al cuerpo
golpe_bate*3 | bate contra cuerpo
bate_lamina*2 | bate contra lámina de coche
bate_madera*2 | bate contra madera
filo_aire*3 | hoja que corta el aire
filo_golpe*3 | golpe de hoja, sin sonido sangriento
sarten_golpe*2 | sartenazo
palo_golpe*3 | palo de madera contra cuerpo
bloqueo*3 | golpe detenido con los brazos
fallo_aire*4 | golpe que no conecta
caida_concreto*3 | cuerpo que cae en concreto
caida_pasto*2 | cuerpo que cae en pasto
caida_lamina*2 | cuerpo que cae sobre un cofre
disparo_cercano*3 | disparo de pistola genérica
disparo_lejano*2 | disparo a varias calles
bala_lamina*2 | bala que pega en lámina
bala_concreto*2 | bala que pega en concreto
arma_sin_balas | clic de arma vacía
arma_recarga | recarga genérica
vidrio_ventana*3 | ventana que se rompe
vidrio_pisar*2 | pisar vidrio
madera_rompe*3 | tabla que truena
maceta_rompe*2 | maceta de barro que se rompe
bote_basura_cae*2 | bote de basura que cae y rueda
caja_carton*2 | caja de cartón golpeada
reja_golpe*2 | golpe contra malla o reja
poste_cae | poste de luz que cae
hidrante | chorro de agua a presión que empieza''')

# A4: coches.
pon('A4', C, '''
choque_cofre*3 | golpe de cofre con lámina
choque_lateral*3 | golpe de costado
choque_moto*2 | moto que cae y se desliza
defensa_cae | defensa que se desprende
parabrisas_rompe*2 | parabrisas estrellado
atropello_cono*2 | cono de plástico atropellado
atropello_puesto*2 | coche que se lleva un puesto
tope*3 | coche que pasa un tope
bache*3 | llanta en bache
banqueta_subir*2 | llanta que sube a la banqueta
cambio_velocidad*3 | palanca de velocidades
motor_tose*2 | motor que falla y no arranca
motor_muere | motor que se descompone y se apaga
acelerones*3 | acelerón corto en neutral
claxon_lejano*4 | claxon a una calle de distancia
claxon_largo*2 | claxonazo largo y desesperado
robar_coche_jalon*2 | puerta que se abre de un jalón
radio_policia_estatica*3 | estática de radio y pitidos, sin palabras''')
pon('A4', B3, '''
llanta_asfalto | rodado sobre asfalto
llanta_tierra | rodado sobre tierra
llanta_pasto | rodado sobre pasto
llanta_adoquin | rodado sobre adoquín
llanta_mojada | rodado sobre calle mojada
llanta_ponchada_rueda | rodado con llanta ponchada
viento_velocidad | viento a alta velocidad
motor_danado | motor golpeado que cascabelea
bicicleta_pedaleo | cadena y pedaleo de bicicleta''')

# A5: ciudad, campus, clima, noche y zombis.
pon('A5', B12, '''
ambiente_avenida_amanecer | avenida que despierta: pocos coches y pájaros
ambiente_hora_pico | tránsito denso y lento, claxon lejano
ambiente_colonia_noche | colonia de noche: perro muy lejano y transformador
ambiente_plaza_tarde | plaza con palomas, pasos y fuente, sin palabras
ambiente_campus_pasillo | pasillo de escuela con eco y pasos lejanos
ambiente_laboratorio_computo | sala de cómputo: ventiladores y teclas
ambiente_cancha | cancha: balón y tenis que rechinan
ambiente_estacionamiento | estacionamiento techado, eco y extractor
ambiente_metro_taquilla | vestíbulo de metro: torniquetes y tren lejano
ambiente_metro_frenado | tren que llega y frena a lo lejos
ambiente_viento_arboles | viento en árboles
ambiente_tormenta | lluvia fuerte con truenos lejanos
ambiente_granizo | granizo sobre calle y coches
ambiente_apagon | silencio de apagón: viento y crujidos
ambiente_zombis_lejos | gemidos lejanos hechos por síntesis, sin palabras''')
pon('A5', C, '''
ave_canto*5 | ave urbana distinta en cada variante
paloma_arrullo*2 | paloma
paloma_vuelo*3 | palomas que salen volando
perro_lejano*3 | perro a varias calles
gato_ronroneo | gato que ronronea
gato_bufa | gato que bufa
avion_pasa | avión alto que pasa
helicoptero_pasa | helicóptero que pasa
camion_basura*2 | compactador del camión
porton_lamina*2 | portón de lámina
cortina_local*2 | cortina de local que sube o baja
lluvia_gota*3 | gota gruesa sobre lámina
charco*3 | pisada en charco
apagon_golpe | la luz se va de golpe
luz_regresa | la luz regresa y zumba
planta_luz_arranca | planta de luz que arranca
zombi_gemido*6 | gemido de zombi por síntesis, sin palabras
zombi_ataque*4 | zombi que ataca
zombi_cae*3 | zombi que cae
zombi_arrastra*3 | pies que se arrastran''')
pon('A5', B3, 'planta_luz_marcha | planta de luz encendida')

# A6: música e interfaz.
pon('A6', M, '''
musica_plaza_mariachi | trompetas, violines y guitarrón; pieza original
musica_plaza_organillero | organillo algo desafinado; melodía original
musica_plaza_danzante | tambor, caracol y cascabeles; pieza original
musica_plaza_sonidero | cumbia sonidera original, sin voz
musica_radio_cumbia_2 | otra cumbia original
musica_radio_norteno_2 | otro norteño original
musica_radio_hiphop | base de hip hop urbano original
musica_radio_banda | banda de viento original
musica_radio_trova | guitarra tranquila original
musica_radio_mambo | mambo original
musica_tema_exploracion_lluvia | exploración con lluvia
musica_tema_campus | tema ligero para el campus
musica_tema_persecucion_2 | otra persecución
musica_tema_zombis | tensión para modo zombi
musica_tema_apagon | tensión baja para un apagón
musica_tema_sigilo | sigilo''')
pon('A6', C, '''
ui_toque*3 | toque de botón suave
ui_atras | regresar
ui_guardar | partida guardada
ui_foto | foto tomada
ui_mapa_abrir | mapa que se despliega
ui_mapa_cerrar | mapa que se dobla
ui_dinero_sube | dinero que entra
ui_dinero_baja | dinero que sale
ui_objeto_nuevo | objeto nuevo
ui_arma_cambiar*2 | cambiar de arma
ui_hambre | aviso de hambre
ui_sed | aviso de sed
ui_cansancio | aviso de cansancio
ui_fabricar | objeto fabricado
ui_mision_falla | misión fallida, corto
ui_zona_nueva | entras a una zona nueva
ui_estrella_sube*3 | sube la búsqueda, cada variante más tensa
ui_estrella_baja | baja la búsqueda''')

# A7: salen de Titulación por Combate (referencia = archivo de STREETFIGHTER/SOUNDS). Se trabaja sobre una copia.
pon('A7', C, '''
combate_puno_fuerte*2 | golpe para la calle: más seco y corto que el del ring | heavy-punch-hit.m4a
combate_puno_medio*2 | igual, medio | medium-punch-hit.m4a
combate_puno_leve*2 | igual, leve | light-punch-hit.m4a
combate_patada_fuerte*2 | patada para la calle | heavy-kick-hit.m4a
combate_patada_media*2 | patada media | medium-kick-hit.m4a
combate_patada_leve*2 | patada leve | light-kick-hit.m4a
combate_aire_fuerte*2 | golpe que no conecta | heavy-attack.m4a
combate_aire_medio*2 | golpe que no conecta | medium-attack.m4a
combate_aire_leve*2 | golpe que no conecta | light-attack.m4a
combate_caer*2 | caer de pie | land.m4a
combate_electricidad | descarga eléctrica corta | special_power_electricity.m4a
combate_sirena | sirena corta | special_power_siren.m4a
combate_esfuerzo*2 | esfuerzo de pelea sin palabras | special_male_attack_grunt.m4a
combate_policia_h_ataque | policía hombre, solo para policías | special_pol_h_attack.m4a
combate_policia_m_ataque_1 | policía mujer, solo para policías | special_pol_m_attack_1.m4a
combate_policia_m_ataque_2 | policía mujer, solo para policías | special_pol_m_attack_2.m4a
combate_policia_m_dolor | policía mujer golpeada | special_pol_m_hurt.m4a
combate_tendero_dolor_1 | señor de la tienda golpeado | special_senor_tienda_hurt_1.m4a
combate_tendero_dolor_2 | señor de la tienda golpeado | special_senor_tienda_hurt_2.m4a
combate_robot_ataque | robot | special_robot_attack.m4a
combate_robot_dolor | robot | special_robot_hurt.m4a
combate_llorona_lejos | la Llorona lejana, de noche y con eco | special_llorona_attack.m4a
combate_charro_lejos | el Charro Negro lejano, de noche y con eco | special_charro_attack_1.m4a''')

nombres = [f[1] for f in filas if f[0] != 'A1']
assert len(nombres) == len(set(nombres)), sorted({n for n in nombres if nombres.count(n) > 1})
viejo = {f[1]: f[2] for f in csv.reader(open(AQUI / '02_lista.csv', encoding='utf-8')) if f and f[0] == 'T12'}
assert not (choca := [n for n in nombres if n in viejo]), choca
assert not (malo := [f for f in filas if f[0] == 'A1' and viejo.get(f[1]) != f[2]]), malo
with open(AQUI / '03_lista.csv', 'w', encoding='utf-8', newline='') as s:
    w = csv.writer(s); w.writerow(['tanda', 'archivo', 'tipo', 'referencia', 'descripcion']); w.writerows(filas)
for t in sorted({f[0] for f in filas}): print(t, sum(f[0] == t for f in filas))
print('total', len(filas))
falta = [f[3] for f in filas if f[3] and not (AQUI.parents[2] / 'app/src/main/assets/STREETFIGHTER/SOUNDS' / f[3]).is_file()]
print('referencias que no existen:', falta)
