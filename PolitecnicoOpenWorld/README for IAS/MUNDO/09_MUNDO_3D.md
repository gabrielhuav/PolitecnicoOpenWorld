# 09 · Mundo 3D (estilo PS1)

> **Para qué.** Cómo está hecho el mundo abierto en 3D de Android, qué no hay que romper y cómo regenerar sus archivos.
> Nació el 2026-12-31 a petición del dueño: «jugarlo en 3ra persona tipo China Wars y también en primera persona», con
> aspecto PS1, elementos mexicanos, muy ligero para gama baja y apareciendo en la UAM Azcapotzalco.

## 1. Qué es

- **Una vista más del mismo juego**, no otro juego. Usa el mismo `WorldMapViewModel` y `WorldMapState` (latitud y longitud):
  tráfico, policía, campaña, coleccionables e interiores corren igual que en los mapas 2D.
- Se elige con `GameStyle.MUNDO_3D` → `MapProvider.WORLD_3D`. Es el estilo de fábrica; quien ya había elegido otro lo conserva.
  El modo supervivencia no existe en este estilo.
- Tres cámaras con el botón **Vista**: tercera persona, primera persona y desde arriba (como *Chinatown Wars*). Se recuerda la última.
- El jugador aparece en la plaza de la UAM Azcapotzalco (`Inicio3d`). Los otros estilos siguen apareciendo en ESCOM.

## 2. De los datos a la pantalla

1. `Recursos3d` lee `assets/WORLD3D/` una sola vez: campus horneado, kit de coches y objetos, y personajes.
2. `PaqueteCalles` trae las calles y edificios reales de la zona (OpenStreetMap). Fuera de ella se usan las calles de internet.
3. `CiudadPlan` reparte lotes, comercios, postes, puestos y árboles junto a las calles, y rellena el centro de las manzanas.
   Es **determinista**: la misma zona siempre queda igual.
4. `CiudadMallas` convierte cada zona de 64 × 64 m en una malla, en segundo plano. `Motor3d` las encola.
5. `Render3d` (hilo de OpenGL) sube pocas mallas por cuadro y dibuja: actores → sólidos → suelo → recortes → cielo → luces.
   Todo va a una imagen chica que se amplía sin suavizar por un número entero: de ahí el aspecto PS1.
6. `Escena3d` suaviza las posiciones del juego (llegan cada 33–100 ms) y elige pose y modelo.
7. `WorldMap3d.kt` es la única parte del ViewModel que sabe de 3D: velocidades, choques, población y compuerta de carga.

| Archivo | Qué contiene |
|---|---|
| `shared/.../world3d/AtlasPs1.kt` | Nombres de las celdas del atlas y capas de dibujo |
| `shared/.../world3d/Malla3d.kt` | Constructor de mallas (16 bytes por vértice) |
| `shared/.../world3d/PaqueteP3d.kt` | Lector del formato `.p3d` |
| `shared/.../world3d/CiudadPlan.kt`, `CiudadMallas.kt` | Qué se pone en la ciudad y cómo se dibuja |
| `shared/.../world3d/ArteCiudad.kt` | Variedad: qué árbol, puesto, piso, techo o muro le toca a cada lugar |
| `shared/.../world3d/SuelosCiudad.kt` | Material y altura del arroyo y la banqueta de cada calle, para que no parpadeen donde se enciman |
| `shared/.../world3d/Cielos3d.kt` | Qué cielo pintado toca por hora, día y clima, y el relevo de uno a otro |
| `shared/.../world3d/Rotulos3d.kt` | Qué rótulo le toca a cada local, casa, barda y señal |
| `shared/.../world3d/PulidoSuelo.kt` | Quita islotes y púas de las banquetas cortadas |
| `app/.../world3d/Texturas3d.kt` | Lee y sube texturas. `DePaso` lleva lo leído al hilo de dibujo |
| `shared/.../world3d/ReglasGente.kt` | Qué persona sale en cada lugar y a qué hora |
| `shared/.../world3d/CorteSuelo.kt` | Quita a un piso de la ciudad lo que cae en un campus o en el arroyo de otra calle |
| `shared/.../world3d/CalleViva.kt` | Gente de los puestos, cosas sólidas de la banqueta y cuáles tumba un coche |
| `shared/.../world3d/Camara3d.kt`, `Escena3d.kt`, `Animacion3d.kt`, `Ambiente3d.kt` | Cámaras, actores, poses, hora del día y calidad |
| `shared/.../world3d/Caminantes3d.kt` | Vecinos que recorren su banqueta |
| `shared/.../world3d/Movimiento3d.kt` | Velocidades reales a pie y en coche, volante, tope de giro, sacudida y coche atorado |
| `shared/.../domain/models/ai/Trafico3d.kt` | Reparto de coches del 3D (3.5 % deportivos, 0.5 % superdeportivos) |
| `app/.../world3d/Motor3d.kt`, `Render3d.kt`, `Sombreadores3d.kt` | Carga en segundo plano, dibujo y sombreadores |
| `app/.../world3d/Hud3d.kt`, `Cabina3d.kt`, `Espejo3d.kt`, `MundoVista3d.kt` | Minimapa y botones, interior del coche y sus espejos, vista de Compose |
| `shared/.../world3d/Cofre3d.kt`, `Retrovisor3d.kt` | Miden en la malla de cada coche dónde van el cofre y el vidrio del retrovisor |
| `shared/.../world3d/Letrero3d.kt` | Qué nombre de lugar se enseña y cuándo cambia; centros de las colonias |
| `shared/.../ui/components/ControlesTenues.kt` | Controles casi transparentes del mundo 3D y cuándo se apagan |
| `app/.../viewmodel/WorldMap3d.kt` | Conexión con el juego |

### Variedad de la ciudad

`CiudadPlan` decide **dónde** va algo; `ArteCiudad` decide **cuál**. Escoge con una semilla fija (calle, lote, parque) y no gasta números
de los `Azar` del plano: así se puede agregar una pieza sin mover las casas ni los lugares.

- **Árboles.** Cada colonia (384 m) y cada calle tienen su lista (`DE_CALLE`, `DE_AVENIDA`); parques, patios y plazas, la suya. Los pedazos de una
  misma avenida comparten semilla por su nombre (`Calle3d.arte`). Junto a un campus solo van de copa angosta (`juntoACampus`).
- **Objetos.** `FAMILIAS` dice qué puede salir en lugar de cada modelo de siempre (puestos, botes, bancas, tinacos…). Si el nuevo no cabe en
  la banqueta, queda el de siempre. Uno nuevo de banqueta necesita además su renglón en `FORMAS` (`CalleViva.kt`).
- **Dentro de un campus no se pone nada**: su mapa es el oficial. Lo revisa `CiudadRealTest`.

### Cómo se ve la ciudad

Reglas medidas sobre los triángulos que se dibujan (`CiudadNuevaTest`, en `shared/src/androidHostTest`, con `ReglaCiudad` como regla).
Si cambias algo de esto, esa prueba dice qué se rompió.

- **Pisos.** Arroyo oscuro, banqueta gris clara: 7 de cada 10 calles de concreto, 2 de concreto lavado y 1 de adoquín gris. Ninguna roja
  ni de laja; así, aunque `SuelosCiudad` copie el material entre vecinas, solo copia grises. La guarnición es gris y amarilla en la
  esquina. El rojo de una plaza es dibujo (`dibujoDePlaza`): menos de 15 % de su piso.
- **Ningún muro ciego.** Un muro que se ve desde la calle no pasa de 8 m sin ventana, puerta, medidor o mural. `ArteCiudad.Vano` es una ventana o una
  puerta **recortada** de una fachada, en pixeles de su celda de 256: `CiudadMallas.vano` la pone 3 cm delante de cualquier muro liso. El
  muro de atrás va en cuadros grandes (`paredRepetida`), y por eso pesa menos que poner una fachada entera por módulo. Para agregar una
  ventana basta su renglón en `VENTANAS` o `VENTANALES`. Cada construcción usa tres, 60/25/15.
- **Huecos del paño.** `CiudadPlan.cerrar` tapa con una barda (`Lote.cierre`) lo que dejaba ver traseras. No cierra frente a un campus, parque,
  cancha, camellón ni puerta.
- **Murales, grafiti y balcones vistosos.** Uno por lote y a más de 40 m de otro igual (`ilustrar`, `ENTRE_IGUALES`). No los pongas desde la malla:
  ahí no se sabe qué hay en la casa de junto. Van enteros: los de 8 m piden dos módulos (`ArteCiudad.mitad`), en un costado de tres pisos o más suben a dos
  (`Lote.muralAlto`) y la puerta de la casa se recorre. `PEDIDOS` fija los dos que quiere el dueño: el baile sonidero y el de los estudiantes.
- **Color.** El dueño lo pidió vivo. `ArteCiudad.Tono`: 60 % calmado, 28 % medio y 12 % de acento, nunca dos de acento a menos de 12 m. Calmado no es gris:
  es mantequilla, durazno, menta, cielo. Los costados llevan el color de su casa; los de una de acento, la mitad de las veces. Las bodegas, sin acento.
- **Lo que se pinta (`_n_`).** Esas celdas traen el muro casi blanco y el color lo pone el vértice. Como también tiñe vidrios y puertas, de cerca van encima
  otra vez con su color (`ArteCiudad.PIEZAS`, en partes de su celda). Una celda `_n_` nueva con ventana o puerta necesita su renglón ahí.
- **Quinta textura, `barrio.webp`.** `Celda.textura` = 4; 2048 × 2048 en ALTA y 1024 en MEDIA y BAJA. Casas que se pintan, medianeras, plantas bajas, murales,
  banquetas, naves, azoteas y calcas. Se arma con `tools/mundo3d/atlas_barrio.py`; su orden está en `celdas_barrio.json` y es el de `Celda`. Quedan dos lugares:
  ocho calcas de 128 px. `Capa.BARRIO` es lo sólido y `BARRIO_CERCA` lo pegado: solo de cerca y nunca de espaldas. La piel de postes, kiosco, sombrillas,
  mesas y semáforos (`CiudadMallas.piel`) se mide sobre su modelo de `kit_objetos.mjs`: si cambia uno, cambia el otro.
- **Terreno.** `CiudadPlan.terreno(x, z)`: cemento junto a las casas, pasto en parques y jardines, pasto seco en lo baldío, con una franja de tierra
  entre uno y otro. De cerca salen hierba, manchas con orilla rota y coladeras. Debajo de una calle el fondo es de su asfalto solo si no se ve nada de él
  (`CiudadPlan.asoma`, sin holgura; `pelon` es para sembrar y sí la tiene). La calle de servicio lleva un cordón de concreto (`bordillo`). Las esquinas que se ven
  se corren hasta 2 m (`CORRE_ESQUINA`) para que pasto y cemento no se corten en escuadra.
- **Frentes largos y letreros.** Un frente largo se parte en tramos de unos 16 m con fachada y color distintos, sin tres módulos iguales seguidos. Cada edificio
  lleva un solo letrero con nombre, del lado de la calle, y dos iguales quedan a más de 80 m. Las casas de esquina, con mural o junto a uno usan fachadas ricas.
- **Orilla del pasto.** Junto al cemento la tierra mide de 10 a 40 cm: más ancha parecía un camino.
- **Tramos pelones.** `rellenar` pone macetas, botes, bancas o un árbol donde pasan 9 m de banqueta sin nada.

### La calle viva

- **Plazas.** `CiudadPlan.plaza` arma una frente a cada puerta peatonal de un campus (kiosco, papel picado, puestos, sonidero) y
  otra en cada parque grande donde quepa. Afuera de la puerta van los puestos de comida; en las canchas, porterías o canastas.
- **Vecinos (`Vecino3d`).** Quien atiende, come, baila, juega o pasea. **No son NPC del juego:** existen solo en el dibujo, cerca
  del jugador, y no viajan por la red en multijugador. Corren si les echan el coche encima; atropellarlos sube la búsqueda
  (`Escena3d.atropellos`). Quién atiende qué está en la tabla `OFICIOS`.
- **Caminantes (`Caminantes3d`).** Vecinos que van y vienen por un pedazo de banqueta de 10 a 40 m: un lugar cada 11 m de avenida o 15 m
  de calle, solos, en pareja o de tres. El trazo (`trazar`) se corta donde hay otra calle, campus, casa o una banqueta llena. Dónde va cada
  quien sale del número de la calle y del reloj de la escena: nada se guarda. A cada hora anda una parte (`ReglasGente.densidad`), siempre
  adultos. Con los de los puestos suman 9, 20 o 32 según la calidad (`Caminantes3d.tope`), y nadie aparece ni se borra donde la cámara lo ve.
  Se hacen a un lado (`ceder`) por el jugador, por otra persona y por la línea entre la cámara y el jugador, del lado que no tiene pared.
- **Posturas (`Animacion3d`).** `persona` apoya el zapato más bajo en el piso, mezcla 0.15 s con la postura anterior y, en reposo, carga una
  pierna y luego la otra. Los pasos salen de los metros que de veras avanza (`zancada`), así que no patina. Trotar es `CORRER` con poca fuerza.
  `avance` guarda en un solo número la postura anterior, la fuerza y cuánto falta; `CAIDO` es la excepción: ahí es el avance de la caída.
- **Bultos (`Bultos3d`).** Postes, troncos y puestos son círculos sólidos **solo para el jugador**. La demás gente conserva su
  línea y los rodea al dibujarse (`rodeo`), siempre por el lado de la calle.
- **Lo que se tumba (`DERRIBABLES`).** Botes, letreros y puestos vuelan al pasarles el coche encima (`Motor3d.derribar`): se marca
  el objeto, se rehace la malla de su zona con una `revision` más alta y `Resto3d` anima el vuelo. Se levantan solos después de
  40 s, si el jugador está a más de 130 m. Un modelo nuevo de banqueta se agrega a `FORMAS` y, si es ligero, a `DERRIBABLES`.

### Sonido
`ReglasSonido3d.kt` y `MezclaSonido3d.kt` (`:shared`, puras) deciden qué se oye, unas diez veces por segundo; `Sonido3d.kt` lo reproduce con `BancoSonidos3d` (efectos y bucles) y `Musica3d` (música, de a una). `LugarSonido3d` mira el plano cada segundo: qué se pisa a pie y con las llantas (el mismo `CiudadPlan.terreno` que se dibuja), qué lugar es, cuál puesto está más cerca y qué suena en él, y a cuántos metros hay una obra, la plaza, un organillo, unos bafles, un techo o una casa con perro. También apunta los topes y las coladeras de alrededor.
- **Coches:** `FamiliaMotor` da a cada modelo sus bucles (ralentí, media, alta), arranque, apagado y claxon. Un modelo nuevo suena a sedán hasta agregarlo a `DE_MODELO`. El modelo se toma del juego y no de la escena, que va un cuadro atrás.
- **Choques:** cuatro fuerzas; el más fuerte es siempre `choque.ogg`. Lo que se tumba suena a su material en `alCaer`; lo que no está en sus listas suena a lámina. El rebote de un choque no cuenta como meter reversa (`CASI_PARADO`).
- **Memoria:** cada archivo se lee al pedirlo (si trae espera, desde que se pide), en el hilo del banco. Tope de 5 MB descomprimidos; sale el que lleva más sin usarse, nunca un bucle que esté sonando. En una pelea larga se lee cerca de 1 MB por minuto. Se suelta al salir del mundo, en segundo plano y cuando Android pide memoria.
- **Canales:** 16 a la vez (`CANALES`): 12 bucles de la mezcla (`VOCES`) y el resto para los sueltos. Con 14, un choque con lluvia y policía se cortaba a la mitad. Lo cuida `EscenaCargadaTest`, que imita a SoundPool con los archivos reales: a pie no se pierde nada y manejando solo se pierden truenos, la defensa o el helicóptero. Un bucle nuevo no agrega canal: comparte uno con otro que no suene al mismo tiempo (la alarma y la fogata usan el del puesto; el viento, el de las llantas). Lo que puede faltar sin que se note va con `deAdorno = true`: sin canal libre no suena, en vez de callar a otro.
- **Variantes:** los sonidos que se llaman igual salvo el número del final (`GOLPE_PUNO_1`, `GOLPE_PUNO_2`…) son una familia y **van en renglones seguidos**. Cuántas hay sale de la lista (`SonidoMundo3d.variantes`); nunca se escribe el número. Se piden por el primero: `soundManager.playVariant(Son.X_1)` fuera de la mezcla, `variantes.otra(...)` o `soltar(...)` dentro. Ninguna suena dos veces seguidas. `SUBE_NIVEL_BUSQUEDA` no va al azar: cada variante es un número de estrellas.
- **Fondo del lugar:** lo escoge `ReglasSonido3d.fondo` por lugar, hora, clima, apagón y modo zombi. Un puesto nuevo suena al agregarlo a `LugarSonido3d.DE_COMIDA`.
- **Pasos y llantas:** los pasos salen de `Animacion3d.largoDePaso`, así que siguen a las piernas. El derrape se mide contra el agarre de `Movimiento3d.giroMaximo`: si cambia uno, hay que revisar el otro. La voz «llantas» cambia con el piso, la lluvia y la velocidad; a más del 70 % de la máxima la toma el viento. Topes, coladeras y banquetas suenan al pasarles encima. Con el coche a menos del 30 % de salud, el canal del ralentí lo toma el motor roto.
- **Adornos (`deRatoEnRato`):** aves, pregones, perros, avión, claxon lejano… Nunca suenan dos: entre uno y otro pasan `ENTRE_ADORNOS_MS` (7 s; 1.5 s después de una gota o de un zombi que se arrastra) y le toca al que lleva más esperando. Huyendo de la policía o de los zombis se callan, menos truenos, gotas, zombis y la radio de la patrulla. Uno nuevo es un renglón en `Adorno` y su `rato(...)`, y debe durar menos que esa espera. El perro solo ladra en las casas con letrero (`Lote.conPerro`), una vez por casa.
- **Música:** nunca suena encima de la del menú, la campaña o Prankedy: `SoundManager` lleva la cuenta de las suyas y la corta. Orden: búsqueda (dos temas que se turnan al empezar cada persecución; con cuatro estrellas, el intenso), victoria, zombis cerca, radio del coche (14 estaciones), sigilo, músicos de la plaza (gana el que se oiga más) y paseo (apagón, lluvia, noche, campus o día). La derrota suena en la pantalla de haber perdido.
- **Lo que se pide desde la app:** `soundManager.playEffect(Son.X)` para un sonido suelto y `playVariant(Son.X_1)` para una familia. Los eventos del mapa pasan por `WorldMapSonidos.kt`: cada función `sonar…` decide qué suena y quien la llama solo avisa que algo pasó. Los sonidos nuevos suenan en 3D y con supervivencia (`conSonidosNuevos`). El mapa plano clásico suena como siempre, salvo más variantes de puños y patadas y los avisos de menú, guardar y misión fallida. Lo que pasa solo en la calle revisa `worldMapForeground`, porque el juego sigue corriendo detrás de los menús y los interiores. En 3D la caída de un zombi la pone la mezcla al verlo caer, no el ViewModel.
  - **Combate:** cada arma tiene su golpe (`sonidoDeGolpe`). Del golpe de un policía solo se sabe el daño: la voz es la del más cercano, y solo en 3D se distingue hombre o mujer. De los personajes del jugador, solo el robot tiene voz.
  - **Comida y dinero:** primero se paga (billete desde $28), luego se sirve (`sonidoAlServir`) y al final se come. `addMoney(…, suena = false)` es para quien ya hizo sonar el pago.
  - **Interiores:** `SonidoDeLugar` pone el fondo. En las salas de la ESCOM lo pide `SonidoDeSala` (`fondoDeSala`), solo en paz; la ENCB no lleva porque trae su música. Si la planta de luz tiene gasolina, su marcha toma el lugar del fondo. En las estaciones, `fondoDeEstacion`: taquilla hasta el torniquete, andén, tren que llega (solo metro) y vagón.
- **Clima y supervivencia:** en los mapas planos, lluvia, truenos, fogata y noche sin luz van por `setWeatherSounds`, en un canal aparte del fondo del lugar; con el mundo 3D a la vista todo eso lo pone la mezcla. Los bucles de fuera (lugar, clima y fogata) esperan mientras se vea el mundo 3D y empiezan solos al salir. El estilo 3D no trae supervivencia, pero el mapa 3D se puede escoger en Ajustes con el estilo Zomboid: solo así se oyen en 3D la lluvia, los charcos, el limpiaparabrisas, el motor roto y los temas de lluvia, apagón y sigilo.
- **Agregar uno:** el archivo en `assets/AUDIO/MUNDO3D/`, un renglón en `SonidoMundo3d` (el archivo se llama igual, en minúsculas; si es variante, junto a su familia) y quien lo pida. `SonidosMundo3dTest` falla si sobra un archivo, si alguna familia se queda sin quien la pida o si la carpeta pasa de 13.5 MB (hoy, 13.3). Esa prueba solo ve que el nombre aparezca en el código: que el evento de verdad ocurra hay que comprobarlo a mano.
- **Meter un lote o cambiar archivos con el mismo nombre:** `python tools/mundo3d/meter_sonidos.py <carpeta del lote>`. Copia los que tienen evento, deja fuera los marcados «falta» y avisa de lo que no sea mono o pase del límite de SoundPool. El código no supone cuánto duran: el motor entra al final de su arranque y la victoria termina con su archivo (o al minuto). `--renglones` escribe los volúmenes nuevos.
- **Las pruebas de la PC no saben si Android carga los archivos.** Eso lo revisa `BancoSonidos3dTest` (`androidTest`), **solo en un emulador**, porque Gradle desinstala la app al terminar: `./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=ovh.gabrielhuav.pow.features.audio.BancoSonidos3dTest`. En el juego, un archivo que no carga sale en el registro con la etiqueta `Mundo3d`.
- OGG Vorbis mono; los efectos, a 22 050 Hz: `SoundPool` corta a 1 MB ya descomprimido (unos 23 s).
- Suelto: `ffmpeg -i x.wav -ac 1 -ar 22050 -c:a libvorbis -q:a 3 -map_metadata -1 -bitexact x.ogg`. Bucle de N muestras de salida, para que
  empalme: `ffmpeg -stream_loop 2 -i x.wav -af "aresample=22050,atrim=start_sample=N:end_sample=2N,asetpts=PTS-STARTPTS" -ac 1 …`

### Cielos y rótulos
- **Texturas.** Son cinco; la quinta se explica en «Cómo se ve la ciudad». La cuarta, `letreros.webp` (`Celda.textura` = 3, `Capa.LETRERO`), mide la mitad (2048×1024), no trae transparencia y se sube a 16 bits por pixel: 5,3 MB en la tarjeta en ALTA y MEDIA, 1,3 MB en BAJA. Sus celdas están en `tools/mundo3d/celdas_letreros.json` y siguen a las de `celdas.json`; no llena las 128.
- **Texturas de paso (`DePaso`).** Objetos, rótulos y cielos no se quedan en la memoria del teléfono: un hilo los lee, el de dibujo los sube y los suelta. Manda lo último que se pidió: lo que ya viene en camino no se lee dos veces y lo que llega tarde se recicla. Si falta memoria se suelta lo que espera y `Motor3d.reponerTexturas` lo vuelve a pedir. Una textura nueva de este tipo debe pasar por ahí.
- **Rótulos.** Cada local lleva un rótulo en bandera que dice lo que vende; el que no tiene uno propio dice «Abierto». Las casas llevan placa una de cada tres veces. Con toldo, la bandera va arriba de la lona. Se eligen con la semilla del lote y sin gastar números de `Azar`: las casas no se mueven. Ninguno entra a un campus. Solo se dibujan dentro de la distancia de detalle. Las señales en poste conservan el nombre de siempre en `Objeto3d.modelo` (de él salen su bulto y su caída) y solo cambian de lámina en `Objeto3d.dibujo`. No usar en la calle `senal_sentido_unico` (el mapa aún no trae el sentido) ni `senal_gasolinera`.
- **Cielos.** `WORLD3D/cielos/` trae 12 cielos y `franja.webp` (cerros y ciudad sin nubes). La tabla de horas es la de `lote_cielos.py`; `RotulosYCielosTest` las compara. El día del cielo cambia a las 8 de la mañana, no a medianoche. En memoria hay uno, o dos mientras se relevan: 2 MB cada uno en ALTA y MEDIA, 0,5 MB en BAJA. Si la calidad baja sola a BAJA, los que se ven se leen otra vez a la mitad y entran en su mismo lugar. Se dibujan en la misma pasada que el degradado. `cielo.webp` queda de respaldo.
- **Clima.** Se pregunta siempre con `Cielos3d.clima(estado)`, nunca con `survivalWeather` directo: al apagar la supervivencia ese campo se queda con el último clima. Como el estilo 3D no tiene supervivencia, hoy siempre sale despejado.
- **Banquetas.** Donde una calle corta una banqueta o un andador se quitan las puntas de menos de 25 cm y los islotes de menos de 3 m² rodeados de arroyo. En su lugar va asfalto de la calle para coches más cercana (`calleEn(x, z, conArroyo = true)`).

### Pantalla: controles, letrero y cabina
- **Controles tenues.** Solo el mundo 3D pone `LocalEstiloTenue`; sin él (2D, interiores, Titulación por Combate) la palanca y los botones
  se dibujan como siempre. A los 3 s sin tocar la pantalla se atenúan y cualquier toque los regresa (`ReglasTenue`). El tamaño, el lugar y la
  opacidad que guardó el jugador se respetan. Lo que se toca nunca mide menos de 48 dp aunque se dibuje más chico.
- **Margen.** Todo empieza a 12 dp de la orilla (`ORILLA` en `Hud3d.kt`). Un solo botón cambia de cámara y dice el nombre de la vista 1.5 s.
- **Letrero del lugar (`Mundo3d.lugar`).** Por orden: el campus, solo dentro de su perímetro; el parque o la plaza donde se está parado; la calle
  con nombre más cercana, a 30 m de su orilla como mucho; y si no hay, la colonia. Las plazas no traen nombre en OpenStreetMap: se llaman como
  su calle. La colonia es la del **centro más cercano**, así que cerca de un límite puede decir la de junto.
- **Cabina.** `Cabina3d` se dibuja encima del mundo. Los dobleces del cofre y el vidrio del retrovisor se pintan sobre la malla del propio coche, en
  el lugar que miden `Cofre3d` y `Retrovisor3d`: un coche nuevo no necesita nada. Los espejos no vuelven a dibujar el mundo; son una calle
  sencilla que avanza con el coche, y en el de en medio salen los coches que de verdad vienen atrás.
- **Infectados en la calle.** `pesoDelBrote` (`WorldMapDynamicEvents.kt`) es el único lugar que decide la hora. De 6 a 20 h no salen en Mundo Libre:
  es una **propuesta que el dueño todavía no confirma**.

## 3. Medidas y convenciones

- **Ejes:** x = este, y = arriba, z = **sur**. Metros desde `lat0`/`lon0`. **Rumbo** en radianes: 0 = norte, + hacia el este.
  En los `.p3d` el yaw va en grados con 0 = sur y 90 = este, o sea `rumbo = 180 − yaw`.
- **Alturas:** calle 0, banqueta y campus 0.12, terreno −0.04. La malla guarda centímetros enteros: dos pisos de distinto material a menos
  de 1 cm parpadean. Por eso cada calle va en un escalón (`SuelosCiudad`: arroyo 0 a 0.02, cruce 0.03, banqueta 0.12 a 0.15) distinto
  al de las que toca o, si no alcanzan, con el mismo material; los parques, plazas y cruces encimados comparten el suyo (`Huella3d.raiz`,
  `emparejar`). Lo cuida `CiudadRealTest.los_pisos_que_se_enciman_no_parpadean`.
- **Orilla de un campus:** todo piso o raya de la ciudad se corta justo en el perímetro (`CorteSuelo`, `CiudadPlan.predios`); adentro solo se
  ve el suelo del campus. Por debajo sigue una franja de pasto a −0.14 para que no asome el cielo: ningún suelo de campus puede ir más hondo.
  Con el mismo corte, banquetas y andadores se interrumpen en el arroyo de las otras calles.
- **Vértice (16 bytes):** x, y, z, w en int16 · u, v en uint16 · rgba en 8 bits. `rgb` = color **sin luz** (la pone el sombreador según la
  hora); `a` = luz de farol de noche, y en los coches qué tanto refleja. `w` trae dos cosas (`Normal3d`): en el mundo, 3 bits de marca y 12 de
  normal; en lo que se mueve, 4 de hueso y 10 de normal. Marcas: 0 normal, 1 ventana con luz cálida, 2 siempre encendido de noche, 3 se mece,
  4 ventana apagada, 5 ventana con luz blanca.
- **Los `.p3d` no cambiaron:** siguen trayendo la luz pintada y `w` sin normal. `PaqueteP3d.sellarMundo` / `sellarActores` les quitan esa luz con la
  fórmula que usó cada convertidor (`LuzPs1`) y les guardan la normal, una sola vez, al cargar y en segundo plano. Si un convertidor cambia su
  fórmula de luz, hay que cambiar la de `LuzPs1`. Un convertidor nuevo no debe pintar sombras en los vértices: se dibujan en el juego.
- **Capas:** `SUELO, MARCAS, SOLIDO, RECORTE, LUZ, DETALLE, LEJOS`. `DETALLE` solo se dibuja de cerca y `LEJOS` es su versión
  simple, que se dibuja justo donde el detalle ya no. `FACHADA` lleva lo de la segunda textura; `OBJETO` (sólido), `HOJAS` (con huecos) y
  `OBJETO_CERCA` (solo de cerca), lo de la tercera. `Malla3d` cambia sola de capa según la celda (`Capa.con`). La tercera textura cuesta como
  mucho dos llamadas más por zona visible: de cerca, `HOJAS` y `OBJETO_CERCA` van en una sola.
- **Coches:** son los de `carros/` de Salones IPN/UAM; allá se dibujan y aquí solo se importan (`FLOTA` en `importar_coches.mjs` dice
  cuáles). Cada uno trae malla sencilla (~600 triángulos) y `_fino` (~3000), que `Render3d.modeloDe` usa solo de cerca. La moto, el
  mototaxi, la bici y el triciclo siguen en `kit_vehiculos.mjs`. `CochesKitTest` revisa que no falte ninguno.
- **Huesos:** persona 0 cadera, 1 cabeza, 2–5 brazos, 6–9 piernas. Coche 0 fijo, 1 pintura, 2–3 ejes, 4 faros, 5 calaveras,
  6–7 torreta.
- **Atlas:** el archivo mide 4096 × 2048 (celdas de 256 px), pero el código cuenta en 2048 × 1024 y 128 px: las coordenadas son
  proporcionales. ALTA lo lee entero, MEDIA a la mitad y BAJA a la cuarta parte (`Calidad3d.reduccion`). Alfa 0 = hueco, 255 = sólido, 191 = cristal que se enciende de noche.
  Hay cuatro texturas: `atlas.webp`, `fachadas.webp` y `objetos.webp`, con el mismo acomodo de 128 celdas, y `letreros.webp`, a la mitad. `Celda.textura` dice en cuál está cada una.

### Luz y sombras
- **Dos luces** (`Ambiente3d`): la del sol o la luna (`sol`, cálida) y la del cielo (`cielo` arriba, `rebote` abajo, azulada), que es lo que queda en la
  sombra. La tabla `CLAVES` tiene cenit, horizonte, sol y sombra por hora. El sol sale a las 6 por el oriente, pasa por el sur y se mete a las
  19:30; la luna va de 19:48 a 5:48. Entre uno y otra no hay sombras, así la dirección nunca brinca a la vista. `horaSeguida` da la hora con minutos.
- **Sombras de lo fijo** (`Sombras3d`): un mapa del mundo visto desde arriba y **corrido a lo largo del rayo de sol**. Cada punto guarda si algo tapa ese
  rayo y a qué altura; un piso, un muro o una persona está en sombra si queda más abajo. Un solo mapa sirve para todo y solo cuesta una lectura por
  pixel. Un segundo mapa, sin correr, lleva los charcos de luz de postes y ventanas y lo oscuro al pie de las cosas.
- **Por mosaicos:** 4 × 4 de 64 m que dan la vuelta. Solo se pinta el renglón nuevo al avanzar, el mosaico al que llegó o del que se fue una zona y, de uno en
  uno, los que el sol dejó atrás. Como los texeles están fijos al mundo, la sombra no nada al girar la cámara. Una zona nueva no hace nada especial:
  `subirMalla` y `borrar` avisan con `Sombras3d.cambio`. Qué capas dan sombra está en `MACIZAS` y `CALADAS`.
- **Por pasos:** un mosaico se reparte en 6 cuadros, 2 de la mitad del sol y 4 de la del piso (`enCurso`, `PASOS_SOL`, `PASOS_PISO`), o en más si un paso se pasa de su `cupo` de índices: de un jalón son muchos
  vértices para una tarjeta vieja. Cada mitad tiene su propia entrada suave (`presencia`, `presenciaPiso`): al meterse el sol los charcos no se apagan.
- **Gente y coches:** el mismo modelo con los huesos aplastados contra el piso; la plantilla evita que se oscurezca dos veces y el mapa, que se oscurezca
  donde ya había sombra. Solo los más cercanos (16, 10 o 5). Si la tarjeta no da plantilla o no puede pintar en RGBA de 8 bits, queda la mancha.
- **Niebla:** empieza a una décima de lo que se ve y es más delgada en lo alto. Con clima de neblina (`Ambiente3d.bruma`) se cierra a menos de 90 m en
  cualquier calidad y se come cerros y cielo bajo (`Cielo3d`); la lluvia trae un poco.
- **Noche:** 30 a 42 % de las ventanas con luz cálida y 9 % blanca, siempre las mismas (`Ventanas3d`); un poste de cada cuatro es blanco
  (`Sombras3d.blanca`). El jugador lleva una claridad tenue (`u_cerca`).
- **Medir:** `adb shell setprop log.tag.Mundo3dGasto DEBUG` y `adb logcat -s Mundo3dGasto`: fps, ms por cuadro, ms de cada paso de sombra,
  miles de triángulos, y un renglón por tirón que dice qué parte tardó. `Mundo3dGL` escribe al abrir los límites de la tarjeta.

| | BAJA | MEDIA | ALTA |
|---|---|---|---|
| Mapa de sombras / del piso (pixeles) | 512 / 256 | 1024 / 512 | 1024 / 512 |
| Un pixel de sombra mide | 50 cm | 25 cm | 25 cm |
| Memoria de los dos mapas y el mosaico de trabajo | 1,4 MB | 5,4 MB | 5,4 MB |
| Pasos de mosaico por cuadro al llegar a un lugar (después, 1) | 2 | 6 | 12 |

## 4. Presupuesto

| | BAJA | MEDIA | ALTA |
|---|---|---|---|
| Líneas de la imagen interna | 240 | 300 | 400 |
| Distancia / detalle (m) | 150 / 45 | 220 / 75 | 320 / 110 |
| Personas / coches | 18 / 14 | 30 / 24 | 48 / 36 |
| Fotogramas por segundo | 30 | 30 | 60 |

`Calidad3d.paraEquipo` elige por memoria y núcleos; si el teléfono no llega al ritmo, `Motor3d.medido` baja un nivel solo.
Una zona no debe pasar de **9 000 triángulos** (`CiudadRealTest`). En el paquete de la tienda `WORLD3D/` ocupa unos 8,8 MB (6,7 son las tres texturas del mundo).
Cada textura del mundo ocupa en la tarjeta gráfica, con sus mipmaps, 42,7 MiB en ALTA, 10,7 en MEDIA y 2,7 en BAJA. La de objetos no se
queda además en la memoria del teléfono: `Render3d` la sube y suelta su mapa de bits; si pierde su contexto, `Motor3d.pedirObjetos` la lee otra vez.

## 5. Lo que no hay que romper

- **Nada de 3D se carga hasta abrir el mundo** (`Estado3d.abierto`): el juego corre desde el menú y quien solo pelea no debe
  pagar esa memoria. Las calles incluidas sí se leen, porque el tráfico las usa y pesan poco.
- **Las velocidades de los mapas 2D son irreales** (el coche va a unos 200 km/h). En 3D se usan metros por segundo y factores
  `ESCALA_A_PIE` y `ESCALA_PATRULLA`. Todo personaje nuevo que se mueva por grados debe multiplicarse por `pasoNpc`.
- **El 3D no pega al jugador a la calle.** Camina libre y choca con lo que se dibuja: `refrescarChoques3d` suma casas y campus
  a `exteriorCollisions` con el prefijo `Mundo3d.PREFIJO`, y los quita al cambiar de mapa.
- **Los campos que poseen los managers no se escriben con `_uiState.update`** (ver doc 09).
- **Sombreadores:** el visor de PC usa los mismos. Si cambian `Sombreadores3d.kt` o `Ambiente3d.kt`, corre
  `node tools/mundo3d/visor/generar.mjs`. Lo que no es sombreador está copiado a mano: `Sombras3d.kt` en `visor/sombras.js`, `Normal3d.kt` en
  `visor/sello.js` y los números de `Render3d.comunes` y `Ambiente3d.astro` en `visor/ligero.js`.
- **Unidades de textura:** la 1 y la 2 las ocupan todo el cuadro los mapas de `Sombras3d`. Lo que necesite otra textura usa de la 3 en adelante.
- **Como mucho 8 `varying` de 4 números:** es lo que garantiza ES 2.0 y el sombreador del mundo ya usa 7.
- **Hilos:** el renderer solo lee; las mallas llegan por `Motor3d.listas` con su versión y las viejas se descartan.
- **La cámara de tercera persona no se pega al coche.** Los campus traen como sólidos sus postes, troncos y barandales, no solo edificios. `Camara3d` no hace caso de lo angosto (hasta 1 m de ancho, aunque haya una pared u otro poste detrás) ni de lo bajo; solo si un tronco queda justo delante de la lente, y hay lugar, se pone del lado del coche. Ante una pared se acerca y sube a la vez, mirando hacia abajo, sin pasar de `MINIMO_COCHE` (más 0.8 × el alto del vehículo) o `MINIMO_A_PIE`; por un tronco puede acercarse un poco más al coche, nunca a menos de `MINIMO_COCHE`. Entra rápido, espera 0.25 s y sale despacio.
- **Lo que tapa la vista es lo que se dibuja.** `Mundo3d.libre` cuenta cada edificio hasta `Camara3d.PRETIL` (1.5 m) más arriba que su sólido, por la banqueta y el pretil: sin eso la cámara queda detrás del pretil y el coche no se ve. Si un techo se dibuja más alto, hay que subir ese número. Los edificios del mapa que caen dentro de un campus no se dibujan y tampoco cuentan. Lo cuidan `Camara3dTest` y, con los dos campus reales, `CamaraCampusTest`.

- **A pie la cámara va en este orden:** cambia de hombro, se acerca hasta `MINIMO_A_PIE` y solo entonces se alza, sin pasar de
  `INCLINACION_A_PIE`; con una pared alta a la espalda mira por encima de la cabeza y no dibuja el cuerpo (`encima`). El salto no cuenta como
  piso: va en `Seguido3d.salto` y la mirada sube solo el 30 %. De reversa a más de 3 m/s voltea a ver atrás; el volante no se invierte.
- **El manejo del 3D es aparte del 2D** (`conducir3dTick`): `VehicleDriving` no cambia; aquí solo se le da un volante suave con tope de
  8 m/s² de lado. Un coche que acelera 1 s sin moverse 30 cm recibe un empujón de 60 cm hacia la calle (`Atorado3d`). Bajarse a más de
  10 km/h primero frena.
- **La gente es sólida para el jugador** (`Escena3d.topaGente`, 0.48 m) si está quieta o camina tranquila. Alejarse siempre se permite, para que
  nadie lo encierre; quien huye o pelea y el acompañante no estorban.
- **Llegar dentro de una casa** (mapa, partida guardada, hospital) saca a la banqueta más cercana, o al carril si va en coche (`sacarDeCasa`,
  `Mundo3d.afuera`). En campaña no, porque la misión pone el lugar.
- **Coches y patrullas no usan las calles que quedaron dentro de un campus** (`Mundo3d.callesDeCampus`): cruzaban el pasto y la barda. Las patrullas
  tienen su propio grafo (`grafoPatrullas`); el de siempre (`grafoCalles`) guía al GPS y la escolta, que sí van por andadores.
- **En 3D una patrulla va de nodo a nodo**, sin ajustarse a la calle más cercana y sin volver por el nodo que dejó atrás al recalcular. Con lo de
  los mapas planos iba y venía a 150 m y nunca llegaba. Con `DEBUG_SCENARIO` y `estrellas`, el registro dice a cuántos metros va cada una.
- **Un puesto o un tronco grueso también tapan al jugador** (`Bulto3d.tapa`, `Obstaculos3d.vista`): al medio segundo la cámara pasa adelante. A menos
  de unos 2.5 m del puesto todavía puede quedar tapado.

## 6. Regenerar los archivos (`tools/mundo3d/`)

| Archivo | Cómo |
|---|---|
| `atlas.webp` | `python -B atlas_ps1.py --sin-cielo` (celdas pintadas de 128 px, ≈1 min) y luego `python atlas_gpt.py`, que les pone encima el arte de `celdas_gpt/` a 256 px. Con `--importar` toma piezas nuevas de `fuentes_gpt/` |
| `fachadas.webp` | La escribe el mismo `atlas_gpt.py`: segunda textura, con las 128 fachadas de la lista `fachadas` de `celdas.json`. Solo la usa la ciudad que arma el juego (`Capa.FACHADA`); los `.p3d` de los campus nunca apuntan aquí |
| `objetos.webp` | También `atlas_gpt.py`: tercera textura, con las 128 piezas de la lista `objetos` (suelos, techos y muros `piso_*`, cosas de la calle `obj_*`, plantas `planta_*`). La pieza que falta se ve como su `PARIENTE` de la primera textura, y de él toma la claridad. `VECES` repite un material dentro de su celda: los suelos abiertos cubren 6 u 8 m por celda |
| `objetos.p3d` | `node kit_arte.mjs`: los 86 modelos hechos con esa textura (árboles de tarjetas cruzadas con tronco sólido, puestos que se ven por los dos lados, botes, tinacos). Con `--previa` los retrata en `salida/arte_*.png`. Avisa si un costado sólido toma parte transparente |
| `cielos/`, `letreros.webp`, `letreros.p3d`, `celdas_letreros.json` | `python -B tools/mundo3d/publicar_lotes.py`, después de `lote_cielos.py`, `lote_letreros.py` y `kit_letreros.mjs` |
| `gente.p3d`, `gente.webp` | `python gente.py` y luego `node gente.mjs --hojas --juego` (las 81 personas de GPT) |
| `cielo.webp` | `python -B atlas_ps1.py --solo-cielo` |
| `kit.p3d` | `node kit.mjs` |
| `tools/mundo3d/coches_salones.json.gz` | `node importar_coches.mjs <carpeta de Salones>` y luego `node kit.mjs` |
| `personajes.p3d`, `personajes.webp` | `python -B personajes.py` y `node personajes.mjs` |
| `escom.p3d` y `.webp`, `uam_azc.p3d` y `.webp` | Importador de Salones, ver la sección 7. `hornear_campus.mjs` y `hornear_escom.mjs` hacían los anteriores |
| `calles_uam_azc.json`, `calles_escom.json` | `node empaquetar_calles.mjs` con datos de Overpass y la red de caminos del campus |

Todos los `.p3d` se guardan como **P3D2**: cada malla por diferencias, para que el APK comprimido pese la mitad. `compactar.mjs`
convierte uno viejo y a los campus les pone la luz de las ventanas en el piso. Lo leen `PaqueteP3d.kt`, `p3d.mjs` y `visor/ligero.js`.

Los textos, marcas y letreros son **parodias propias**; nada de logotipos reales (doc 15).

**Verlo en la PC sin teléfono:** sirve la carpeta del proyecto en `127.0.0.1` y abre `tools/mundo3d/visor/index.html`. Para ver
la ciudad, expórtala con `CiudadRealTest` y `-Dmundo3d.exportar=tools/mundo3d/salida/ciudad.p3d`. Parámetros: `x`, `z`,
`rumbo`, `vista`, `hora`, `coche` y `campus=escom`. `visor.hoja([[x,z,rumbo,vista,hora],…], columnas)` dibuja varias vistas juntas.
Sin navegador: `node previa_ciudad.mjs salida/ciudad.p3d salida/foto.png "445,-60,0" "445,-30,0,30,-45" --campus uam_azc` (x, z, rumbo, alto y
cabeceo; `--entre 2` o `4` para ver MEDIA o BAJA, `--noche`).

**Verlo en el teléfono (solo depuración):** escenario `mundo3d` de `WorldMapDebugScenarios.kt`, con `vista`, `hora`, `x`, `z`,
`mirar`, `coche`, `estrellas` y `calidad` (`baja`, `media` o `alta`, para medir gama baja en cualquier teléfono).

## 7. Agregar otro campus

> **Ojo (1 ene 2027):** los `.p3d` instalados siguen siendo los de `hornear_campus.mjs` / `hornear_escom.mjs`. Los del importador nuevo ya corren en el
> juego y sus edificios son más fieles, pero los árboles, el pasto y los coches estacionados se veían peor; se instalan cuando eso quede corregido.

**Los campus son los de Salones, con textura de GPT.** Forma, lugar y color salen del modelo de Salones; el arte de GPT solo pone grano al
piso, los muros y los árboles, sin cambiar el color promedio. No hay reglas por campus: Salones sigue cambiando y basta volver a importar.
Desde `tools/mundo3d/campus/`:

- `node importar.mjs <id>` y `node fidelidad.mjs <id>`: paquete con la luz de Salones y su revisión (muros, coches, colores, letreros, rutas).
- `node importar.mjs <id> --juego --salida ../salida/campus/juego`: el que se instala. Sin sol pintado, con normales (la luz la pone el
  motor) y con su propia textura, que se nombra en `hoja` de la cabecera. `Render3d.hojaDeCampus` cambia a ella al dibujar sus zonas.
- `node instalar.mjs <id>`: lo copia a `assets/WORLD3D/`. Guarda el anterior en `salida/campus/anteriores/` y hereda de él los nombres de
  edificios (de ellos depende qué interior toca a cada puerta), plazas, accesos de coche, cajones y faroles que aún tienen poste.
- **Marca de autor:** «copyright @gabrielhuav» va en el piso junto a cada letrero de Salones, donde se aparece y en los accesos. El
  importador falla si no pudo poner ninguna. Lo que no la trae no sale de `salida/`.
- ESCOM sale de `main` remoto de Salones IPN (`--local` lee una copia vieja) y UAM de `gh-pages`. El commit queda en `notas.fuente`.
- `camina.mjs` (`abrirCruces`) abre los choques donde la ruta de Salones pasa y una persona cabe; lo que Salones tapa se queda tapado.

1. Agrega el campus a `tools/mundo3d/campus/campus.json`, impórtalo y deja su `.p3d` y su `.webp` en `assets/WORLD3D/`.
2. Agrégalo a la lista `CAMPUS` de `Recursos3d`. El cargador lo coloca por su `lat0`/`lon0`.
3. Empaqueta sus calles y súmalas en `PaqueteCalles.incluidos`: sin eso esa zona necesita internet.
4. Revisa el peso del paquete (doc 13) y agrega una prueba como `CiudadRealTest`.

## 8. Lo que comparten las tres apps

El motor web (`tools/mundo3d/visor/ligero.js`), el formato `.p3d`, el atlas y los sombreadores también dibujarán la **vista
ligera** (sin terminar, ver [fases](10_FASES_MUNDO_3D.md)) de los mapas de Salones UAM y Salones IPN (carpeta `mundo-ligero/`, idéntica en esos dos repositorios). La fuente es
POW: se cambia aquí y allá se copia con su `actualizar.mjs`. La movilidad y las reglas del juego no se comparten.

## Puertas de los edificios
`puertas.mjs` → cabecera `puertas` → `Mundo3d.puertas` → `puertas3d()` / `entrarPorPuerta3d()` en `WorldMap3d.kt`. Las mallas P3D2 las
deshace `CompactoP3d.kt`. En `commonMain`, `@Volatile` necesita `import kotlin.concurrent.Volatile`: sin él Android compila y iOS no.
