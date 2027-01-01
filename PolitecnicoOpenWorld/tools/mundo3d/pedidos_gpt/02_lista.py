# Escribe 02_lista.csv: una fila por archivo del pedido 02. Uso: python 02_lista.py
import csv, json, os, re, unicodedata
AQUI = os.path.dirname(os.path.abspath(__file__))
filas = []


def slug(t):
    t = unicodedata.normalize('NFD', t.lower()).encode('ascii', 'ignore').decode()
    p = [x for x in re.split(r'[^a-z0-9]+', t) if x and x not in ('de', 'del', 'la', 'el', 'los', 'las', 'con', 'y', 'en', 'un', 'una', 'a', 'para')]
    return '_'.join(p[:5])


def pon(tanda, tipo, textos, ref='', pre=''):
    for t in (x.strip() for x in textos.replace('\n', ' ').split(';')):
        if t:
            n = base = pre + slug(t); k = 2
            while any(f[0] == tanda and f[1] == n for f in filas):
                n = f'{base}_{k}'; k += 1
            filas.append((tanda, n, tipo, ref, t))


# ── T01: las celdas que el juego ya usa ──
NO = set('liso pintura vidrio_auto llanta auto_frente auto_atras negro halo sombra bandera asfalto pasto adoquin_rojo uam_ventana_corrida casa_ventana fresno'.split())
TIPO = {'superficies': 'mosaico', 'fachadas_abajo': 'fachada', 'fachadas_arriba': 'fachada', 'objetos': 'frente', 'vegetacion': 'recorte', 'extra': 'como_referencia', 'campus': 'como_referencia', 'letreros': 'letrero'}
for h in json.load(open(os.path.join(AQUI, '..', 'celdas.json'), encoding='utf8'))['hojas']:
    for c in h['celdas']:
        if c not in NO:
            filas.append(('T01', c, TIPO[h['hoja']], f'referencias/celdas/{c}.png', 'La misma pieza de la referencia, con el mismo encuadre, posiciones y texto'))

pon('T02', 'fachada', '''tienda de abarrotes con cortina a medio subir; miscelánea azul con reja y ventanilla; tortillería con fila de mesas; molino de nixtamal; panadería
tradicional con charolas; pastelería rosa; carnicería con azulejo blanco; pollería amarilla; pescadería azul; recaudería con huacales; frutería con toldo verde; juguería y licuados; taquería
de pastor con trompo; taquería de suadero; torta y jugos; fonda de comida corrida con mesas; cocina económica; mariscos con mural; pozolería; birria; antojitos y quesadillas; cafetería de
barrio; paletería y nevería; dulcería; cantina de puertas batientes; pulquería con mural; cervecería cerrada; farmacia de genéricos; consultorio dental; óptica; laboratorio clínico; veterinaria;
estética unisex; barbería; salón de uñas; papelería escolar; copias e impresiones cerca de la universidad; librería de viejo; ciber café; local de videojuegos; reparación de celulares; electrónica;
ferretería; tlapalería; pinturas; vidriería; plomería y eléctricos; herrería; carpintería; maderería; mueblería; colchones; taller mecánico; hojalatería y pintura; vulcanizadora con llantas;
refaccionaria; cambio de aceite; autolavado; estacionamiento público; gasolinera genérica tienda; lavandería; tintorería; sastrería; mercería; telas; zapatería; reparación de calzado; ropa de paca;
uniformes escolares; novias y quinceañeras; joyería; casa de empeño; florería; funeraria; artículos religiosos; artesanías; piñatería; fiestas y globos; juguetería; bicicletas; gimnasio de barrio;
escuela de baile; academia de computación; jardín de niños; notaría; inmobiliaria; agencia de viajes; mensajería y paquetería; purificadora de agua; gas doméstico oficina; plásticos y desechables;
abarrotes al mayoreo bodega; cerrajería''', pre='local_')
pon('T03', 'fachada', '; '.join(f'casa de planta baja {c}, {v}' for c, v in (x.split('|') for x in '''amarillo mango|ventana con herrería negra;azul añil|portón blanco;rosa mexicano|puerta de madera y farol;verde
menta|ventana y macetas;terracota|zaguán negro;blanco|guardapolvo azul;lila|ventana arqueada;naranja|cochera de lámina;verde bandera|medidor y buzón;crema|cantera en el marco;tabique aparente|ventana sin
aplanar;block gris|obra a medias;rojo óxido|puerta metálica;turquesa|nicho con flores;gris moderno|portón eléctrico;durazno|dos ventanas;azul cielo|puerta y ventana juntas;mostaza|reja y perro
pintado;beige|herrería de rombos;café|cortina de madera;blanco percudido|humedad;verde olivo|enredadera;coral|azulejo a media altura;vino|puerta doble'''.replace('\n', ' ').split(';'))), pre='casa_')
pon('T03', 'fachada', '; '.join(f'piso alto {c}, {v}' for c, v in (x.split('|') for x in '''amarillo mango|balcón con macetas;azul añil|dos ventanas;rosa mexicano|balcón de herrería;verde menta|ropa
tendida;terracota|ventana de arco;blanco|aire acondicionado;lila|persiana cerrada;naranja|antena y cables;tabique aparente|ventana chica;block gris|varillas y castillos;crema|cornisa de cantera;turquesa|celosía;
gris moderno|ventanal;durazno|terraza con barandal;mostaza|toldo de lona;beige|ventana de baño y tubos;concreto de los setenta|ventana corrida;mosaico veneciano azul|ventanas cuadradas;mosaico veneciano
verde|balcón corrido;ladrillo rojo barnizado|ventanas dobles;edificio de vivienda blanco|ventanas repetidas;edificio de vivienda ocre|cubo de escalera;oficina de vidrio|marcos de aluminio;oficina vieja|persianas'''.replace('\n', ' ').split(';'))), pre='alto_')
pon('T03', 'fachada', '''nave industrial de lámina con portón; bodega de tabique con ventanas altas rotas; fábrica antigua con letrero borrado; barda de block con bugambilia pintada; barda con anuncio de baile
sonidero inventado; barda blanca con grafiti; mural de ajolotes; mural de luchadores inventados; mural de maíz y volcanes; mural de catrina; mural de estudiantes; mural de metro naranja; escuela primaria pública;
secundaria técnica; clínica de barrio; mercado público con arcos; iglesia de barrio fachada baja; iglesia de barrio muro alto; módulo de policía; estación de bomberos; subestación eléctrica; unidad
habitacional planta baja; unidad habitacional piso tipo; entrada de vecindad; patio de vecindad con lavaderos; edificio de aulas con escaleras; edificio de laboratorios; auditorio de concreto; biblioteca de
vidrio y concreto; cafetería escolar; gimnasio escolar; caseta de vigilancia; baño público; parque de juegos barda; deportivo con reja; plaza comercial chica; cine viejo de barrio; hotel de paso; terminal de
autobuses; paradero techado''', pre='muro_')
pon('T04', 'mosaico', '''asfalto recién puesto; asfalto con bacheo; asfalto mojado; carretera de concreto; empedrado de río; adoquín hexagonal gris; adoquín hexagonal rojo; adoquín en espiga amarillo; banqueta de
concreto lavado; banqueta rota con raíces; loseta podotáctil amarilla; piedra laja; tezontle triturado; grava; tierra seca agrietada; tierra con hojas; lodo; arena; pasto seco; pasto con flores; pasto alto; tierra
de jardinera; cancha de concreto verde; duela de gimnasio; pista de tartán roja; cancha de futbol sintética; piso de terrazo; mosaico de pasta geométrico; mosaico de pasta floral; loseta blanca de baño; loseta café
de los setenta; loseta de barro hexagonal; granito negro pulido; mármol blanco; cemento pulido; vinil a cuadros; alfombra azul; alfombra vino; parquet viejo; tarima de madera; rejilla metálica; lámina antiderrapante;
concreto aparente con cimbra; concreto manchado de humedad; aplanado rugoso blanco; aplanado descarapelado azul; aplanado descarapelado rosa; aplanado amarillo; tabique rojo limpio; tabique pintado de blanco; block
con enjarre a medias; cantera rosa; cantera gris; piedra braza; azulejo de talavera; azulejo blanco de cocina; mosaico veneciano azul; mosaico veneciano verde; lámina galvanizada; lámina oxidada; teja de barro;
impermeabilizante rojo; impermeabilizante blanco; azotea de concreto con grietas; malla ciclónica cerrada; plafón de oficina; plafón manchado; techo de lámina por dentro; muro de tablarroca blanco; pizarrón verde; corcho''', pre='piso_')
pon('T05', 'letrero', '''TACOS AL PASTOR; TORTAS GIGANTES; QUESADILLAS; TLACOYOS Y GORDITAS; ELOTES Y ESQUITES; TAMALES OAXAQUEÑOS; ATOLE Y CHAMPURRADO; JUGOS Y LICUADOS; AGUAS FRESCAS; PALETAS DE HIELO; NIEVES DE GARRAFA;
CHURROS RELLENOS; PAN DE MUERTO; ROSCA DE REYES; TORTILLAS CALIENTITAS; MARISCOS FRESCOS; COMIDA CORRIDA $65; HOY POZOLE; BARBACOA DOMINGOS; CARNITAS; SE VENDE; SE RENTA CUARTO; SE SOLICITA AYUDANTE; ABIERTO; CERRADO;
CUIDADO CON EL PERRO; NO TIRAR BASURA; NO ESTACIONARSE SE PONCHAN LLANTAS GRATIS; SE PONEN INYECCIONES; RECARGAS AQUÍ; COPIAS 50 CENTAVOS; IMPRESIONES Y ENGARGOLADOS; TESIS URGENTES; CLASES DE MATEMÁTICAS; CLASES
DE GUITARRA; REPARO LAVADORAS; FLETES Y MUDANZAS; CERRAJERO 24 HORAS; PLOMERO; ALBAÑIL; COMPRO FIERRO VIEJO; BAILE SONIDERO SÁBADO; LUCHA LIBRE DOMINGO; TORNEO DE FUTBOL; FERIA DEL LIBRO; TOQUIN EN LA EXPLANADA;
ASAMBLEA ESTUDIANTIL; BIBLIOTECA; CAFETERÍA; LABORATORIO; AULAS; BAÑOS HOMBRES; BAÑOS MUJERES; SALIDA; RUTA DE EVACUACIÓN; PUNTO DE REUNIÓN; EXTINTOR; EN CASO DE SISMO; ESTACIONAMIENTO; SOLO PERSONAL
AUTORIZADO; SILENCIO; NO FUMAR; NO CORRER; CASILLEROS; CANCHAS; GIMNASIO; ENFERMERÍA; SERVICIOS ESCOLARES; PARADA DE AUTOBÚS; PESERO RUTA 23; TAXI SITIO; BICICLETAS''', pre='letrero_')
pon('T05', 'como_senal', '''señal de alto; señal de ceda el paso; límite de velocidad 20; límite de velocidad 40; límite de velocidad 60; vuelta prohibida a la izquierda; vuelta prohibida a la derecha; vuelta en U prohibida;
no entrar; sentido único; doble sentido; cruce de peatones; cruce escolar; tope adelante; semáforo adelante; glorieta; curva; obras en la vía; ciclovía; parada de autobús; estacionamiento permitido; no estacionar; zona
de grúa; altura máxima 4 metros; hospital; gasolinera; teléfono de emergencia; accesible silla de ruedas; flecha a la derecha; flecha recta; ruta de evacuación; punto de reunión''', pre='senal_')
pon('T06', 'frente', '''puesto de tacos de lámina roja; puesto de tacos de lámina blanca; puesto de jugos; puesto de tortas; puesto de periódicos cerrado; puesto de dulces; puesto de fundas de celular; puesto de flores; puesto de
frutas; puesto de ropa; puesto de juguetes; puesto de lucha libre máscaras; carrito de hot dogs; carrito de elotes; carrito de helados; carrito de camotes; triciclo de tamales; triciclo de pan; hielera; anafre con comal;
bote de basura gris; bote de basura naranja; contenedor verde; contenedor de reciclaje; bolsas de basura; tambo azul de agua; tinaco negro; tinaco gris; cilindro de gas; tanque estacionario; garrafones apilados; cajas de
refresco apiladas; huacales vacíos; tarimas; costales; cajas de cartón; llantas apiladas; caseta telefónica; buzón; hidrante; registro eléctrico; medidor de luz; medidor de agua; transformador; poste con anuncios pegados;
parada de autobús; banca de concreto; banca de herrería; mesa de picnic; juegos infantiles; barrera de obra; cono; trafitambo; valla metálica; caseta de vigilancia; pluma de estacionamiento; parquímetro; máquina de
refrescos; máquina de botanas; cajero automático genérico; refrigerador de refrescos genéricos; rockola; bocina sonidera grande; torre de luces; escenario de lona; mampara de avisos; carrito de supermercado; escalera de
aluminio; andamio; mezcladora de cemento; montón de ladrillos; montón de arena; puerta de vecindad; puerta de lámina; puerta de cristal; puerta de salón; puerta de emergencia; portón de cochera; cortina metálica cerrada;
cortina metálica con grafiti''', pre='obj_')
pon('T07', 'recorte', '''jacaranda en flor; jacaranda sin flor; fresno seco; fresno joven; ficus podado redondo; ficus alto; laurel de la India; pirul grande; eucalipto alto; colorín en flor; ahuehuete; sauce llorón; ciprés; cedro;
pino; trueno podado; hule grande; palmera canaria; palmera washingtonia; palma yuca; limonero; naranjo; aguacate; níspero; guayabo; tepozán; casuarina; liquidámbar otoño; álamo; plátano; bugambilia magenta; bugambilia
naranja; bugambilia blanca; arbusto redondo; arbusto seco; arrayán recortado; lavanda; romero; rosal; hortensia; cempasúchil; nochebuena; agapando; helecho; hiedra colgante; enredadera de muro; maguey grande; maguey chico;
nopal con tunas; órgano; biznaga; sábila; pasto alto verde; pasto alto seco; maleza de banqueta; maceta de barro con geranio; bote de pintura con planta; macetón de concreto; tronco cortado; montón de hojas secas''', pre='planta_')
pon('T08', 'persona', '; '.join(x + ', ' + y for x, y in (z.split('|') for z in '''estudiante mujer|sudadera guinda y mochila;estudiante hombre|playera de banda inventada;estudiante mujer|bata de laboratorio;estudiante hombre|bata y
lentes;estudiante mujer|overol y tenis;estudiante hombre|chamarra de mezclilla;estudiante mujer|falda y botas;estudiante hombre|ropa deportiva;estudiante mujer|cabello corto teñido;estudiante hombre|cabello largo y
audífonos;estudiante mujer|hiyab y mochila;estudiante hombre|gorra y patineta a la espalda;profesora|saco y lentes;profesor|suéter de rombos;profesora mayor|cabello cano y chal;profesor joven|camisa arremangada;
taquero|mandil y gorro;taquera|mandil rojo;tamalera|rebozo y delantal;vendedor de elotes|sombrero de palma;vendedora de flores|vestido y mandil;panadero|ropa blanca;carnicero|mandil manchado de harina;barrendero|uniforme
naranja;barrendera|uniforme naranja y gorra;recolector de basura|guantes y chaleco;albañil|casco y camisa vieja;electricista|casco y cinturón de herramientas;mecánico|overol azul con grasa;plomero|gorra y caja de
herramientas;taxista|camisa y chaleco tejido;chofer de microbús|playera y toalla al cuello;repartidor|casco de moto y mochila cuadrada;repartidora|chamarra reflejante;policía hombre|uniforme azul sin escudos;policía
mujer|uniforme azul sin escudos;policía de tránsito|chaleco reflejante;guardia de seguridad|uniforme gris;bombero|traje amarillo;paramédica|uniforme rojo;enfermera|filipina;doctor|bata blanca;oficinista hombre|traje
gris;oficinista mujer|traje sastre;secretaria|blusa y falda;ejecutiva|abrigo;abuela|mandil a cuadros;abuelo|sombrero y bastón;señora|bolsa de mandado;señor|chamarra de piel;ama de casa|pants;papá|camisa de
futbol inventada;mamá|vestido floreado;niño|uniforme escolar;niña|uniforme escolar;niño|playera a rayas;niña|vestido amarillo;punk|cresta y chamarra;metalero|playera negra;sonidero|camisa brillante;cumbiera|vestido de
baile;luchador|máscara plateada inventada;luchadora|máscara morada inventada;mariachi|traje de charro negro;organillero|uniforme caqui;danzante|penacho de plumas;ciclista|casco y licra;corredora|ropa deportiva;
futbolista|uniforme verde inventado;basquetbolista|uniforme guinda inventado;músico callejero|guitarra a la espalda;artista|boina y pintura en la ropa;turista|cámara y sombrero;monja|hábito;sacerdote|sotana;
persona en situación de calle|cobija y barba;ladrón|sudadera con capucha;joven de barrio|pantalón ancho y paliacate;motociclista|chamarra de cuero;zombi estudiante|ropa rota sin sangre;zombi oficinista|ropa rota sin sangre'''.replace('\n', ' ').split(';'))), 'referencias/gente/hoja_ejemplo.png', 'gente_')
pon('T09', 'frente', '''pizarrón verde con fórmulas; pizarrón blanco; pantalla de proyector; escritorio de profesor; pupitre de paleta; mesa de laboratorio; gabinete de laboratorio; campana de extracción; estante de reactivos; microscopio;
rack de servidores; computadora de escritorio; monitor viejo; impresora; copiadora; archivero metálico; librero lleno; librero medio vacío; mostrador de biblioteca; locker gris; locker guinda; banca de pasillo; tablero de
avisos; vitrina de trofeos; extintor en nicho; botiquín; reloj de pared; ventana de salón por dentro; puerta de salón por dentro; lámpara de techo; ventilador de techo; bote de basura interior; garrafón con despachador; barra de
cafetería; vitrina de comida; menú de cafetería; estufa industrial; refrigerador de cocina; fregadero industrial; mesa de cafetería; caja registradora; estante de abarrotes; estante de medicinas; mostrador de farmacia; trompo de
pastor; comal grande; barra de cantina; repisa de botellas sin marca; mesa de billar vista de lado; sillón viejo; sofá de vecindad; televisión de tubo; mesa con mantel de plástico; vitrina de vajilla; cama individual; ropero;
tocador; altar de muertos; cuadro de paisaje; calendario de carnicería; espejo; lavabo; excusado; regadera; lavadero de cemento; boiler; cortina de baño; muro de baño escolar rayado; torniquetes; taquilla de metro; andén de
metro muro naranja; andén de metro muro verde; mapa de red inventado; vagón por dentro ventana; vagón por dentro puerta; asientos de vagón; escalera eléctrica; elevador; oficina de policía mostrador; celda reja''', pre='interior_')
pon('T10', 'icono', '''taco al pastor; taco de suadero; torta; quesadilla; tamal; atole; elote; esquites; pozole; enchiladas; chilaquiles; tlacoyo; gordita; sope; flauta; churro; concha; oreja de pan; cuernito; pan de muerto; rosca;
paleta; nieve; agua de jamaica; agua de horchata; refresco sin marca; café de olla; café para llevar; jugo de naranja; botella de agua; papas fritas; cacahuates; mazapán; chicharrón preparado; mango con chile; pizza; hamburguesa;
sopa instantánea; manzana; plátano; naranja; botiquín; vendas; pastillas; termómetro; mochila; libreta; lápiz; pluma; calculadora; regla; compás; laptop; memoria usb; credencial escolar en blanco; examen; diploma; libro; tesis;
bata; lentes; audífonos; celular; cargador; cámara; radio; micrófono; bocina; llave; llavero; llave de coche; candado; ganzúa; linterna; pila; encendedor; cinta adhesiva; cuerda; martillo; desarmador; llave inglesa; pinzas;
taladro; extintor; lata de aerosol; brocha; balón de futbol; balón de basquetbol; bate; raqueta; patineta; bicicleta; casco; guantes de box; máscara de luchador; medalla; trofeo; monedas; billete inventado; cartera; bolsa de
dinero; boleto de metro; tarjeta de transporte en blanco; mapa; brújula; bandera de meta; estrella de búsqueda; corazón de salud; rayo de energía; escudo; megáfono; volante; pancarta; petardo; silbato; radio de policía; esposas;
placa de policía genérica; cono; llanta; motor; gasolina; caja de herramientas; paquete; regalo; carta; flor de cempasúchil; veladora; calavera de azúcar; papel picado; piñata''', pre='icono_')
pon('T11', 'cielo', '''mañana despejada; mediodía con nubes altas; tarde dorada; atardecer rosa y naranja; noche urbana con resplandor; noche con luna; amanecer con neblina; nublado de temporada de lluvias; tormenta; tarde con
esmog; día con el Popocatépetl y el Iztaccíhuatl al fondo; perfil lejano de la ciudad de noche''', pre='cielo_')
# ── T12: audio ──
V = 'sedán viejo;compacto enfriado por aire;camioneta;microbús;camión de carga;motocicleta;deportivo;patrulla;autobús;taxi'.split(';')
pon('T12', 'audio_bucle_3s', ';'.join(f'motor {v} {e}' for v in V for e in ('ralentí', 'marcha media', 'marcha alta')))
pon('T12', 'audio_corto', ';'.join(f'motor {v} {e}' for v in V for e in ('arranque', 'apagado')))
S = 'concreto;pasto;tierra;grava;madera;loseta;metal;agua'.split(';')
pon('T12', 'audio_corto', ';'.join(f'paso {m} {s} {k}' for s in S for m in ('caminando', 'corriendo') for k in (1, 2, 3, 4)))
pon('T12', 'audio_corto', '''claxon sedán; claxon compacto; claxon camión de aire; claxon microbús; claxon moto; claxon musical original; derrape corto; derrape largo; derrape en tierra; frenado de aire; choque leve; choque medio; choque fuerte;
choque contra poste; choque contra lámina; raspón de lámina; vidrio roto; faro roto; llanta ponchada; explosión lejana; explosión cercana; puerta de coche abrir; puerta de coche cerrar; puerta de camión; cajuela; cinturón; freno de
mano; cambio de velocidad; direccional; limpiaparabrisas; golpe puño 1; golpe puño 2; golpe puño 3; golpe patada 1; golpe patada 2; golpe fallado 1; golpe fallado 2; caída de cuerpo 1; caída de cuerpo 2; salto; aterrizaje; empujón;
puerta de madera abrir; puerta de madera cerrar; puerta metálica abrir; puerta metálica cerrar; reja oxidada; cortina metálica subir; cortina metálica bajar; portón eléctrico; timbre de casa; tocar puerta; campana escolar; campana de
iglesia; campana del camión de basura; silbato de policía; silbato de camotes de vapor; silbato del afilador; silbato de tránsito; moneda; caja registradora; recoger objeto; guardar objeto; abrir mochila; comer; beber; abrir refresco;
papel; escribir con gis; teclado; clic de cámara; notificación de celular; llamada de celular; error; confirmar; mover menú; abrir menú; cerrar menú; misión nueva; objetivo cumplido; sube nivel de búsqueda; baja nivel de búsqueda;
cuenta regresiva; energía baja; curación; pelota de futbol; balón de basquetbol; bate; aerosol; martillo; taladro; soldadura; trueno 1; trueno 2; trueno 3; perro ladra 1; perro ladra 2; gato; gallo; paloma vuela; zanate; interruptor;
corto eléctrico; transformador truena; elevador llega; torniquete; puertas de metro; aviso de metro tono original; bolsa de plástico; bote de basura; botella rueda; lata pateada''')
pon('T12', 'audio_bucle_12s', '''ambiente avenida de día; ambiente avenida de noche; ambiente calle tranquila; ambiente campus con murmullo lejano sin palabras; ambiente parque con pájaros; ambiente mercado sin palabras; ambiente
fonda con platos; ambiente cantina; ambiente salón de clases vacío; ambiente biblioteca; ambiente laboratorio con ventilación; ambiente cafetería; ambiente andén de metro; ambiente vagón en movimiento; ambiente taller mecánico; ambiente
construcción; ambiente azotea con viento; ambiente noche con grillos; ambiente lluvia ligera; ambiente lluvia fuerte; ambiente lluvia sobre lámina; ambiente dentro del coche; ambiente dentro del coche con lluvia; ambiente
transformador zumbando; ambiente refrigerador; ambiente fuente de agua; ambiente estadio lejano; ambiente helicóptero lejano; sirena de policía lejana; sirena de policía cercana; sirena de ambulancia; alarma de coche; alarma sísmica
genérica inventada que no imite la oficial; gas silbando; fuego''')
pon('T12', 'audio_musica_40s', '''radio cumbia sonidera; radio salsa; radio norteño; radio rock urbano; radio electrónica; radio tropical lenta; radio bolero; radio ska; tema de persecución; tema de persecución intensa; tema de
exploración de día; tema de exploración de noche; tema de misterio; tema de victoria; tema de derrota; tema de menú''', pre='musica_')

with open(os.path.join(AQUI, '02_lista.csv'), 'w', encoding='utf-8-sig', newline='') as f:
    w = csv.writer(f); w.writerow(('tanda', 'archivo', 'tipo', 'referencia', 'descripcion')); w.writerows(filas)
if __name__ == '__main__':
    from collections import Counter
    c = Counter(f[0] for f in filas); print(dict(c), 'total', len(filas), 'imagenes', len(filas) - c['T12'])
    assert len({(f[0], f[1]) for f in filas}) == len(filas)
