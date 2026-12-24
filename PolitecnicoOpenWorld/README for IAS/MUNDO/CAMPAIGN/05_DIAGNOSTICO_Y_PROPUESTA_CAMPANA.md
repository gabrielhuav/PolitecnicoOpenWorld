# CAMPAIGN · 05 · Diagnóstico del Modo Historia y propuesta de campaña

> **ES:** Análisis del mundo abierto y del Modo Historia tal como están en `main`, y propuesta de cómo
> debería ser la campaña. Es un documento de **análisis y diseño**: no cambia código del juego. Las
> decisiones de diseño son del dueño y aparecen como preguntas `Q-xx` (§9). Lo que aquí se llama
> «propuesta» es una recomendación para decidir, no una decisión tomada.
>
> **EN:** Analysis of the open world and Story Mode as they are on `main`, plus a campaign proposal.
> Analysis and design only: no game code changes. Design decisions belong to the owner and are listed
> as questions `Q-xx` (§9).

| | |
|---|---|
| Fecha | 2026-12-19 |
| Base | `main` @ `91db59e4` (Android 1.0.0.28). El mundo abierto y el Modo Historia son solo de Android |
| Fuera de alcance | Titulación por Combate (`features/streetfighter`): no se tocó ni se analiza |
| Documentos hermanos | `PROMPT_GPT_ASSETS_CAMPANA_M2.md` (misma carpeta): prompts para generar el arte que falta hasta la M2. `PROMPT_GPT_COMIC_M3_M4.md`: el del cómic de la M3 y la M4 (paneles 19 a 30). `PROMPT_GPT_ASSETS_FINAL.md`: el encargo único con lo que faltaba (hecho). `MUNDO/CONTEXTO_MUNDO_Y_CAMPANA.md` (entra en el mismo PR, #216): la foto del código de la que parte este análisis |
| Regla | Si un doc contradice al código, manda el código. Cada afirmación lleva `archivo:línea` y una etiqueta de evidencia (§1) |
| Seguimiento | Este documento entra en el PR #216 junto con los cambios C-01, C-02, C-05, C-06, C-07, C-09, C-10, C-11, C-12, C-28 y parte de C-03 y C-14, que arreglan D-01, D-02, D-03, D-06 a D-10, D-14, D-18 y D-29, D-13, D-17 y D-27, y con el arreglo del personaje al cargar una partida. El análisis describe `main` @ `91db59e4`, antes de esos cambios; qué está hecho y qué salió al revisarlo está al final de los Hitos 0 y 1 (§8) |

---

## 0. Resumen para decidir

### 0.1 El bug de la Misión 3 (§8.1 del contexto): confirmado y reproducido

Durante el asalto de la M3, la puerta del fondo de `encb_lab2` sigue siendo la salida de la Misión 1. Al
cruzarla se ve otra vez el cómic de la M1 y el jugador vuelve al mapa con el objetivo «Lleva a Prankedy a
la puerta de la ESCOM» y la M3 en fase 0. Es peor de lo que decía el contexto: no solo reinicia la M3,
también vuelve a armar la escolta de la M1. Tiene tres parientes que salen del mismo diseño (D-08, D-09
y D-10). Traza, receta y arreglo en §4.

### 0.2 Hoy la campaña no se puede jugar de corrido hasta la Misión 2

El dueño pidió, como primer paso, rehacer con GPT el arte de campaña que haga falta «para que esto
funcione hasta la misión 2». El arte no basta: estos seis puntos son de código y están comprobados
sobre `main`.

| Id | Qué le pasa al jugador | Dónde | Evidencia |
|---|---|---|---|
| **D-01** | La M2 no se puede terminar: la puerta «Salón 2009» no existe en el Edificio Principal | `app/src/main/assets/waypoints.json:264-292` sustituye las puertas de `CAT:100-102` | [E] con Modo Desarrollador apagado |
| **D-02** | La escolta de la M1 se pierde sola: si el jugador se queda donde aparece, los policías lo tumban unos 20 s después. El margen de 70 s que prevé el código no existe | `SH/domain/models/ai/CampaignEscortPolice.kt:162` y `:243` restan dos relojes distintos (`VM/WorldMapCampaignPolice.kt:124`) | [E] + [C] |
| **D-18** | Ese fallo ocurre detrás del aviso «Tutorial de controles», que no pausa el juego | `ME/ui/WorldMapScreen.kt:1659-1663`; `APP/features/settings/ui/AndroidControlsTutorialFirstRun.kt:16-52` | [E] + [C] |
| **D-03** | En la vista por defecto (isométrica) Prankedy no se dibuja: se escolta a un personaje invisible | `ME/ui/WorldMapScreen.kt:584-617`; `SH/features/map_exterior/ui/iso/IsoWorldView.kt:244-276` | [E] + [C] |
| **D-04** | El texto de los cómics se pinta sin recuadro encima del dibujo y casi no se lee | `APP/features/campaign/ui/StoryIntroScreen.kt:307-313` | [E] + [C] |
| **D-05** | Al salir al mapa por primera vez, un edificio tapa al jugador | Punto `MISSION1_SPAWN` (`SH/domain/models/campaign/mission1/Mission1.kt:30-31`) | [E]; causa probable en §5 [T] |

Hay dos puntos más que no impiden llegar a la M2, pero la tuercen. Una partida nueva empezada sin cerrar
la app hereda las misiones completadas de la anterior (D-29, [E] + [C]; arreglado en el PR #216).
Y salir de un interior con el botón Atrás del sistema, en vez de por la
puerta, dejaba al juego creyendo que el jugador seguía dentro: las misiones del mapa quedaban en pausa
hasta que se salía de otro interior por la puerta (D-11; [E] la salida, la sala guardada y la pausa de la
M2; [C] las demás pausas; arreglado en el PR #216).

### 0.3 La propuesta, en una pantalla

1. **Premisa.** La que ya cuentan los cómics y el diálogo de la M2: una broma de Prankedy en un
   laboratorio de la ENCB derrama un compuesto que atraviesa el látex. El jugador saca a Prankedy de
   ahí y es el único que sabe dónde empezó todo. Se propone como tema «nadie te cree hasta que es
   tarde» (§7.1, Q-38).
2. **Una sola regla de contagio.** Hoy hay ocho sistemas con ocho reglas distintas (§6.2). Se propone
   un único objeto de reglas en `:shared` que usen todos (§7.2).
3. **Una «etapa del brote» global.** Un número de 0 a 5. Se recomienda calcularlo solo con las
   misiones completadas, que ya se guardan (Q-25 deja abierta esa elección). Es lo que hoy falta para
   que el mundo abierto, los interiores y la supervivencia cuenten la misma historia (§7.3).
4. **Prankedy y el Rey Grupero.** Tres arcos posibles para Prankedy y cuatro papeles posibles para el
   Rey Grupero, cada uno con lo que reutiliza y lo que cuesta (§7.4 y §7.5).
5. **Escalada.** M1 a M3 se conservan y se arreglan. La M4 ya tiene guion en el catálogo de cómics
   («Código Rojo en Zacatenco»). Se proponen M5, M6 y tres finales posibles (§7.6).
6. **Qué sobra.** Lista de lo que hoy contradice la «regla rectora» de `00_OVERVIEW.md` (§6.3 y §7.8).

### 0.4 Orden recomendado

| Hito | Qué se consigue | Cambios (§8) | Depende de decisiones |
|---|---|---|---|
| **0** | La campaña se juega de corrido hasta la M2 y el arte es coherente | C-01 a C-08 más las tandas de arte A, B y C | P-1 y P-9 del doc de prompts |
| **1** | Empezar partida, cargarla y jugar la M3 dejan de romper el progreso (incluye D-07, el bug §8.1 del contexto) | C-14, C-15 y C-26 (C-09 a C-13 y C-28 ya están hechos) | Q-13 |
| **2** | Los primeros minutos se entienden | C-16 a C-19 y C-27 | Q-01 a Q-05, Q-07 a Q-09, Q-35, Q-36 |
| **3** | Una regla de contagio y una etapa del brote | C-20 a C-22 | Q-19 a Q-27, Q-37 |
| **4** | Misión 4 | C-23 a C-25 | Q-15, Q-18, Q-28 a Q-31, Q-38 |
| **5** | M5 en adelante, final y supervivencia | Diseño primero | Q-27, Q-28, Q-30, Q-38 y cómo quede el hito 3 |

Los identificadores `C-xx` no son un orden: C-26, C-27 y C-28 salieron de la revisión del borrador y
van en los hitos 1 y 2. El orden dentro de cada hito está en §8.

### 0.5 Las decisiones que más trabajo desbloquean

Q-38 (si vale la premisa propuesta), Q-01 (quién es el jugador y por qué está en la ENCB), Q-12 (qué es
la evidencia de la mochila), Q-15 (si Prankedy se convierte de verdad), Q-19 a Q-21 (vector, incubación y
si el jugador se infecta en campaña), Q-25 (qué hace avanzar el brote), Q-27 (qué es el modo
supervivencia respecto a la campaña), Q-28 (el final) y Q-31 (el papel del Rey Grupero). Están en §9 con
sus opciones. Ninguna de ellas hace falta para el hito 0: de las de §9 solo lo tocaba Q-32, por la hoja nueva
de Prankedy, y en el mapa isométrico ya está respondida. Las dos decisiones que sí necesita, P-1 y P-9, están en el doc de prompts.

---

## 1. Método, etiquetas y límites

**Qué se hizo.** Se leyeron los docs pedidos (`CONTEXTO_MUNDO_Y_CAMPANA.md`, `CAMPAIGN/00` a `04`,
`09_CONVENTIONS_GOTCHAS.md` y `10_ARQUITECTURA_SEPARACION.md`) y el código de `main`. Se compiló el APK
de depuración con `./gradlew :app:assembleDebug` (BUILD SUCCESSFUL) y se instaló en un emulador propio
de la sesión (AVD `Medium_Phone_API_35`, instancia de solo lectura, idioma del sistema en inglés). No se
ejecutaron los tests ni detekt, porque no se cambió código.

**Revisión.** El borrador pasó una verificación adversarial: nueve lectores independientes intentaron
refutar cada tramo contra el código y buscaron incoherencias entre secciones. Dejaron 64 objeciones (1
alta, 23 medias y 40 bajas). Cada una se comprobó en el código y las válidas están corregidas aquí. La
traza del bug §8.1 del contexto y los hallazgos D-01 a D-28 resistieron el intento de refutarlos. De esa
revisión salieron además una prueba nueva en el emulador (el botón Atrás durante el asalto, D-10) y el
hallazgo D-29. Las correcciones pasaron una segunda revisión, de cinco lectores, que dejó otras 15
objeciones (1 alta, 3 medias y 11 bajas), también comprobadas y corregidas. La alta amplió D-11: salir de
un interior con Atrás deja en pausa las misiones del mapa. Esa pausa se reprodujo después en el emulador
con la M2 (receta R12 de §11).

**Etiquetas de evidencia.**

| Etiqueta | Significa |
|---|---|
| **[E]** | Reproducido en el emulador con el APK de `main` @ `91db59e4`. La receta está en §11 |
| **[C]** | Verificado en el código: las líneas citadas dicen exactamente eso |
| **[T]** | Trazado o deducido del código, sin reproducir. Puede fallar por algo que no se leyó |

**Abreviaturas de rutas** (todas relativas a `PolitecnicoOpenWorld/`).

| Abrev. | Ruta |
|---|---|
| `APP` | `app/src/main/java/ovh/gabrielhuav/pow` |
| `SH` | `shared/src/commonMain/kotlin/ovh/gabrielhuav/pow` |
| `VM` | `APP/features/map_exterior/viewmodel` |
| `ME` | `APP/features/map_exterior` |
| `ZI` | `APP/features/interiores/zombies` |
| `NAV` | `APP/AppNavGraph.kt` |
| `CAT` | `APP/domain/models/zombie/ZombieRoomCatalog.kt` |
| `ZVM` | `ZI/viewmodel/ZombieInteriorViewModel.kt` |
| `ZGS` | `ZI/ui/ZombieGameScreen.kt` |
| `AS` | `app/src/main/assets` |
| `RES` | `app/src/main/res/values/strings.xml` |
| `CRES` | `shared/src/commonMain/composeResources/values/strings.xml` |

**Sobre el Modo Desarrollador.** El emulador tenía el Modo Desarrollador encendido en las primeras
reproducciones (D-07, D-08, D-09 y el primer arranque con el cómic). El modo se lee en estos sitios [C]:

| Dónde | Qué añade con el modo encendido |
|---|---|
| `NAV:323` | Dos personajes más en el diálogo de partida nueva (`NewGameCharacterDialog.kt:67-70`) |
| `APP/features/campaign/ui/StoryIntroScreen.kt:145, 345` | Botón «Editar» en los cómics |
| `ME/ui/WorldMapScreen.kt:209` | Opciones del menú del mapa (`:1208-1252`): cambiar de personaje, mapa estilizado, teletransporte, el submenú de diseñador y depuración de interiores, apocalipsis y Prankedy hostil |
| `ME/ui/components/MissionLogDialog.kt:81, 184-192` | Seguir misiones bloqueadas y saltar al objetivo desde el registro |
| `ZGS:205` | En interiores: elegir personaje, diseñador, la «Mano Misteriosa» y «Salir al mapa» durante la M1 (`ZGS:980, 1397, 1407, 1411`) |
| `ZVM:850, 994` | Encender el modo zombi del lobby con la «Mano Misteriosa» |

Ninguna de esas lecturas está en `VM/*` ni interviene en lo reproducido: la puerta del laboratorio 2,
la carga de partida y el arranque de la escolta no pasan por ellas. Las tablas de §2 describen lo que
ve un jugador con el modo apagado. D-01 se repitió con el modo apagado, y D-02, D-03, D-05, D-18, D-29,
el botón Atrás de D-10 y un segundo arranque de partida nueva se hicieron solo con el modo apagado.

**Lo que no se hizo.** No se jugó la campaña completa de principio a fin en una sola partida: se llegó
a cada punto con partidas guardadas escritas a mano (§11). No se probó en un teléfono real ni en gama
baja. No se midió nada con cronómetro salvo los tiempos de D-02. No se revisó el servidor multijugador
(la campaña desconecta del servidor en `NAV:419`).

---

## 2. El arranque de la historia

### 2.1 Cómo se supone que empieza

- **El origen** (`00_OVERVIEW.md` §2): Prankedy, haciendo una broma en la ENCB, provoca por accidente un
  compuesto infeccioso que atraviesa el látex. Ese es el paciente cero.
- **El prólogo que lee el jugador** (`RES:41`): «Cierto día, en la ENCB, Prankedy llegó haciendo de las
  suyas y, por una broma, terminó accidentalmente en mitad de un experimento que provocó la creación de
  un compuesto desconocido e infeccioso, capaz de penetrar el látex. El error pasa desapercibido… y el
  tiempo pasa.»
- **La Misión 1 según su doc** (`01_MISSION_1.md`, logline): el jugador «baja a investigar», encuentra
  a Prankedy atrapado, lo escolta de vuelta a la ESCOM mientras aparece la policía y se mete a la ESCOM
  para ponerse a salvo.

### 2.2 Cómo empieza hoy, paso a paso

| # | Momento | Qué ve y hace el jugador | Evidencia |
|---|---|---|---|
| 0 | Menú principal | Botón «MODO HISTORIA» | `NAV:276-278` [E] |
| 1 | Pantalla `story_mode` | Prólogo, tres tarjetas de escuela (solo IPN disponible; UNAM y UAM dicen «Próximamente»), «NUEVA PARTIDA» y «CARGAR PARTIDA» | `APP/features/campaign/ui/StoryModeScreen.kt:71-166` [E] |
| 2 | Diálogo «Elige tu personaje» | Hombre, Mujer o No binario. Tocar una tarjeta ya avanza y guarda la skin en los ajustes globales. Con el sistema en inglés este diálogo sale en español | `APP/features/main_menu/ui/NewGameCharacterDialog.kt:62-123` [E] |
| 3 | Selector de ranura | Elige una ranura manual | `NAV:336-351` [E] |
| 4 | Cómic del prólogo | 8 paneles `IntroPOW1..8`, sin opción de saltar. El texto se pinta sin recuadro sobre el dibujo (D-04) | `APP/features/campaign/ui/StoryIntroScreen.kt:118-206, 307-313` [E] |
| 5 | «Iniciar» | Sin pantalla intermedia: guarda, fija la posición del mundo en la **ESCOM**, pone el objetivo `ir_encb` y abre el Lobby de la ENCB | `NAV:405-438` [C] |
| 6 | Primer control | Interior «Lobby ENCB» con el letrero «Objetivo: Investiga qué pasó». Se ofrece el tutorial de controles de interiores | `ZGS:1158-1175, 1469-1473` [E] |
| 7 | Cadena ENCB | Cuatro salas sin personas, sin zombis y sin salida al mapa: lobby, salón, laboratorio 1 y laboratorio 2. En el laboratorio 1 hay cinco llaves; se prueban en el laboratorio 2 y solo una abre la puerta del fondo | `CAT:183-196`; `ZVM:877-883, 1109-1125` [C] |
| 8 | Puerta del fondo del laboratorio 2 | Cómic de 3 paneles `IntroPOW9..11`: Prankedy sale de un casillero y pide ayuda. Aquí «< Volver» salta el cómic | `ZVM:655-658`; `NAV:477-483, 502-528` [C] |
| 9 | Primera vista del mapa | Aparece en `MISSION1_SPAWN`, junto a la ENCB. En la vista isométrica un edificio tapa al jugador (D-05) | `NAV:506-517`; `SH/domain/models/campaign/mission1/Mission1.kt:30-31` [E] |
| 10 | Primer tick en el mapa | Se enciende Prankedy como acompañante, el objetivo pasa a «Lleva a Prankedy a la puerta de la ESCOM», sale la línea GPS y 60 peatones sobre ella. Prankedy no se ve (D-03) | `VM/WorldMapPrankedy.kt:50-78` [E] |
| 11 | Mapa cargado | Se ofrece el tutorial de controles del exterior. El juego sigue corriendo detrás (D-18) y dos policías llegan en segundos (D-02) | `ME/ui/WorldMapScreen.kt:1659-1663` [E] |

Cuentas: son 12 toques hasta el primer control (menú, «NUEVA PARTIDA», personaje, ranura y ocho en el
cómic; contados en el emulador [E]), más uno para cerrar el aviso del tutorial de interiores. En la
campaña, si el jugador sigue la historia, el primer infectado que ve es el brote guionizado de la M2,
fase 3: los eventos ambientales no corren en interiores ni durante las misiones principales
(`VM/WorldMapDynamicEvents.kt:69-74`) [T]. Si deja de seguir la M2 desde el registro antes del brote,
puede ver antes el mini-brote ambiental (D-23). El personaje elegido solo cambia cuatro paneles del cómic
(`StoryIntroScreen.kt:453-458`) [C].

### 2.3 Qué funciona, qué sobra y qué falta en el arranque

**Funciona**

- La cadena menú, personaje, ranura, cómic y primer control no tiene pantallas de carga intermedias [E].
- Los paneles 1 a 15 son arte final, de un solo estilo, y el panel 8 enseña el origen sin palabras: el
  líquido verde atraviesa el guante de la investigadora.
- Se guarda desde el primer momento: partida inicial en la ranura elegida (`NAV:427-429`) y autoguardado
  al pausar la app (`APP/MainActivity.kt:140-146`) [C].
- El acertijo de las llaves no se puede atascar: las llaves vuelven a aparecer al regresar al
  laboratorio 1 y la incorrecta siempre se puede tirar (`ZVM:507-510, 1134-1153`) [T].
- Hay música por tramo y efectos de sonido por panel (`StoryIntroScreen.kt:130, 149-206`) [C].

**Sobra**

- El objetivo `ir_encb` en la partida nueva. El jugador aparece ya dentro de la ENCB, así que nunca viaja
  hasta ella. Su coordenada (`Mission1.kt:39-46`) queda a unos 440 m del centro de la ENCB que usa el
  resto del código (`VM/WorldMapPrankedy.kt:23-24`) [T]. Solo guía de verdad cuando el jugador ya está en
  el mapa: al rejugar la M1 desde el registro, donde aparece en la escuela
  (`VM/WorldMapMissionLog.kt:143-146`), o al volver a seguirla desde el registro después de dejarla a
  medias (`VM/WorldMapMissionLog.kt:86-92`) [C].
- El bucle del mundo abierto corriendo en la ESCOM mientras el jugador está dentro de la ENCB: el
  bucle no se detiene en los interiores (`VM/WorldMapViewModel.kt:600-603, 637`) y la posición del
  mundo se fijó en la ESCOM (`NAV:420`) [C].
- El botón «< Volver» de los cómics de misión, que en realidad los salta (`NAV:519-527`). El texto
  «Saltar» existe y no se usa (`RES:325`) [C].
- Las tarjetas de UNAM y UAM. Están deshabilitadas (`StoryModeScreen.kt:188-190`;
  `SH/domain/models/campaign/SchoolCatalog.kt:23-24`) y, si se habilitaran, verían el prólogo de la
  ESCOM: `StoryComicCatalog.forSchool` devuelve siempre el mismo
  (`SH/domain/models/campaign/StoryComicCatalog.kt:61-63`) [C].
- La página «Teletransporte» del tutorial del exterior (`CRES:339`;
  `SH/features/settings/ui/ControlsTutorial.kt:68`). Explica una opción del menú que solo existe con
  Modo Desarrollador (`ME/ui/WorldMapScreen.kt:1220-1221`) [C].

**Falta**

- **Quién es el jugador y por qué está en la ENCB.** El juego dice qué hacer («Objetivo: Investiga qué
  pasó», `RES:353`; «Investiga la ENCB, escolta a Prankedy…» en el registro de misiones, `CRES:367`),
  pero no quién es el jugador ni por qué entra a investigar (Q-01).
- **El salto entre el panel 8 y el panel 10.** En el 8 dos policías se llevan a Prankedy; en el 10 está
  escondido en un casillero del mismo laboratorio (Q-02).
- **Algo que investigar.** Las cuatro salas están vacías de personas
  (`ZI/viewmodel/ZombieAmbientNpcs.kt:72-73`) y el letrero «Investiga qué pasó» no cambia de una sala a
  otra. El fondo del laboratorio 1 muestra el derrame, pero nada lo señala ni se puede examinar (Q-03).
- **Una señal de contagio que se vea.** El texto habla de un brote desde la primera pantalla («El brote
  del Politécnico», `RES:39`; el prólogo, `RES:41`; «Misión 1 · El origen del brote», `CRES:368`), pero
  el jugador no ve a ningún enfermo ni ninguna consecuencia hasta la M2 (Q-04).
- **Por qué la policía persigue a Prankedy y por qué la ESCOM es «lugar seguro»** (Q-07).
- Los arreglos D-04 (recuadro del texto), D-11 (botón Atrás), D-12 (idioma) y D-18 (tutorial).

### 2.4 Los primeros minutos, vistos de corrido

Los tiempos son estimaciones [T]; los de la escolta se midieron en el emulador [E].

1. **Minuto 0 a 1,5.** Menús y cómic. El texto del cómic cuesta leerlo.
2. **Hasta que resuelva las llaves.** Cuatro salas vacías con un letrero que no dice qué hacer. Si pulsa
   Atrás en el lobby, la app se cierra (D-11).
3. **Primera vista del mundo abierto.** Un tejado llena la pantalla y el personaje no se ve. Encima
   aparece el aviso del tutorial. Mientras lo lee, dos policías llegan y le quitan la vida: de 100 a 0
   en unos 10 s. La primera pantalla del mundo abierto que ve un jugador que no se mueva es
   «MISIÓN FALLIDA» [E].
4. **Si sobrevive.** Tiene que escoltar a un Prankedy que no se dibuja, con un personaje que no es el
   que eligió (D-06).

---

## 3. Diagnóstico por misión

### 3.1 Misión 1 · «El origen del brote»

**Flujo real.** Cuatro objetivos (`Mission1.kt:98`): `ir_encb`, `escoltar_prankedy`, `ingresar_escom` y
`buscar_pistas_escom`.

| Tramo | Qué pasa | Evidencia |
|---|---|---|
| ENCB | Lo descrito en §2.2, pasos 6 a 8 | — |
| Escolta | Se arma sola cuando el jugador está a 0,002° o menos del centro de la ENCB. Destino: la puerta norte de la ESCOM. Se cumple a 25 m de la puerta y con Prankedy a 60 m o menos. Dos policías, una estrella de búsqueda, línea GPS por calles y 60 peatones de relleno. Falla si cae el jugador («BUSTED») o si los policías matan a Prankedy | `VM/WorldMapPrankedy.kt:50-78`; `VM/WorldMapSaveGame.kt:414-428`; `VM/WorldMapCampaignPolice.kt:111-148` [C] |
| Cómic de llegada | `IntroPOW12..15`, con el texto vacío en el catálogo | `StoryComicCatalog.kt:87-92` [C] |
| Persecución | Seis policías desde un punto fijo, multitud saliendo de la ESCOM, Prankedy camina a la puerta. Morir aquí o en la escolta muestra «BUSTED» y falla la misión | `VM/WorldMapCampaignPolice.kt:150-175`; `VM/WorldMapMisc.kt:45-87` [C] |
| Cierre | Interactuar con la puerta de la ESCOM completa la M1 y arranca la M2 sola, salvo que se esté rejugando la M1 | `VM/WorldMapInteractions.kt:199-214` [C] |

| Funciona | Sobra | Falta |
|---|---|---|
| La cadena escolta, cómic, persecución y puerta, y el enlace con la M2 | Los 60 peatones de la ruta, que el propio código llama «NPCs DE PRUEBA» (`VM/WorldMapCampaignRouteNpcs.kt:12-33`) | Que la escolta dé tiempo a reaccionar (D-02, D-18) |
| El reintento de la escolta vuelve a su punto de control, no al último guardado (`VM/WorldMapSaveGame.kt:318-325`) | `buscar_pistas_escom`: solo aparece al rejugar y no se puede cumplir (`NAV:1030-1034`) [T] | Ver a Prankedy (D-03) y verse a uno mismo (D-05, D-06) |
| La escolta no se cumple llegando solo a la puerta (`VM/WorldMapSaveGame.kt:418-428`) | Las frases de Prankedy hostil que también dice el acompañante (`SH/domain/models/ai/PrankedyManager.kt:102-139`) | El motivo de la persecución y del «lugar seguro» (Q-07) |
| «BUSTED» en vez de «WASTED»: la policía arresta, no mata | El objetivo `ir_encb` en la partida nueva (§2.3) | Texto en los paneles 12 a 15 (P-8 del doc de prompts) |
| — | — | Un punto de control para la persecución: fallar en `ingresar_escom` recarga la ranura guardada y vuelve a poner el objetivo de la escolta (`VM/WorldMapSaveGame.kt:347-362`; `VM/WorldMapPrankedy.kt:284-289`) [T] |

Riesgos al guardar y cargar [T]: una escolta guardada a más de 220 m de la ENCB se reanuda con policías
y sin Prankedy, y se cumple llegando solo, porque un Prankedy inexistente no bloquea
(`VM/WorldMapSaveGame.kt:419-427`). Los avisos de cómic pendientes no se guardan (D-25).

### 3.2 Misión 2 · «El rumor»

**Flujo real.** Fases en `SH/domain/models/campaign/mission2/Mission2.kt:48-54`.

| Fase | Dónde | Cómo se cumple | Evidencia |
|---|---|---|---|
| 1 Esconderse | Lobby de la ESCOM | Aguantar 35 s sin que un policía esté a menos de 120 px durante 2,5 s seguidos. Cuatro policías; uno va hacia el jugador cada 7 s. A los 35 s se rinden y salen; la fase se cumple al salir el último, o 10 s después | `Mission2.kt:79-90`; `ZI/viewmodel/ZombieGameTick.kt:174-200` [C] |
| 2 Rumor | Lobby (versión normal) o campus | Quedarse cerca de dos estudiantes mientras dicen 7 líneas, una cada 3,4 s: a 180 px o menos del centro del lobby, o a unos 18 m en el campus | `ZI/viewmodel/ZombieGameTick.kt:204-231`; `ZGS:1123-1152`; `Mission2.kt:91-94, 162-170` [C] |
| 3 Brote | Campus | Mirar una escena de 5 etapas: un estudiante se convierte al acercarse el jugador, llegan dos policías, lo someten, hablan por radio y se lo llevan | `VM/WorldMapMission2.kt:257-447` [C] |
| 4 Plática | Campus | Quedarse cerca de Prankedy mientras dice 10 líneas. Entrega la lata apestosa | `VM/WorldMapMission2.kt:450-499`; `Mission2.kt:183-194` [C] |
| 5 Mochila | Salón 2009 | Lanzar la lata, esperar a que salgan los 8 alumnos y recoger la mochila. El inventario pasa de 2 a 4 espacios | `ZVM:808-832`; `NAV:1105-1108` [C] |

| Funciona | Sobra | Falta |
|---|---|---|
| El sigilo de la fase 1 es legible: cuenta atrás, barridos y frases de búsqueda | La versión exterior del rumor: solo corre si el jugador sale del lobby a medias o carga la partida en el mapa, y lleva un contador aparte (`VM/WorldMapMission2.kt:202-253`) [T] | **Poder llegar al salón (D-01)** |
| La radio policial prepara la M3: «código rojo en la ENCB» (`Mission2.kt:175-180`) | El aviso que dice «(X)» cuando en la sala el botón se llama «ACCIÓN» (`VM/WorldMapMission2.kt:139`, `RES:395`) | Una razón para que la policía se rinda a los 35 s (Q-10) |
| El diálogo con Prankedy da el motivo de la broma y presenta al Rey Grupero | Los comentarios y el doc `02` que describen el rumor como exterior | Un vector: el estudiante se convierte por coordenada, nadie lo mordió (Q-11) |
| Cada fase se reconstruye sola al cargar | — | Que el brote contagie: el infectado no muerde ni a los civiles ni al jugador (`VM/WorldMapMission2.kt:307-327`) |
| La lata se gasta de verdad y la mochila tiene arte propio | — | Decisiones del jugador: las fases 2 a 4 son acercarse y esperar unos 90 s en total |
| — | — | Cerrar el hilo de la mochila: Prankedy dice que dentro está «la evidencia de la broma» (`Mission2.kt:191`), pero el juego no enseña qué es ni vuelve a usarla (Q-12) |
| — | — | Reintento por fase: fallar en cualquier fase devuelve a la fase 1 (D-19) |
| — | — | Fondo propio del salón (D-14) y paneles 16 a 18 en el estilo de los 15 primeros (D-13) |

Incoherencia de la fase 3 [C]: los dos policías que llegan al brote pasan junto al jugador sin
reconocerlo (`VM/WorldMapMission2.kt:311-321`), un minuto después de que cuatro compañeros suyos lo
buscaran en el lobby.

### 3.3 Misión 3 · «Regreso a la ENCB»

**Flujo real.** Fases en `SH/domain/models/campaign/mission3/Mission3.kt:37-41`.

| Fase | Qué pasa | Evidencia |
|---|---|---|
| 1 Viaje | Ir a la ENCB. A 0,0009° (unos 100 m) empieza la fase 2 | `VM/WorldMapMission3.kt:87-97`; `Mission3.kt:48` [C] |
| 2 Infiltración | Seis granaderos en un anillo de unos 60 m y tres paparazzi quietos. Si un granadero está a menos de unos 21 m durante 2,5 s, misión fallida | `VM/WorldMapMission3.kt:116-218`; `Mission3.kt:50-59` [C] |
| 2b Zona de guerra | A unos 38 m aparecen 5 infectados y 4 policías de contención en una refriega que no termina nunca. Cada mordida al jugador quita 14 de vida. Si un infectado toca a Prankedy 2,5 s, Prankedy se convierte y persigue al jugador | `VM/WorldMapMission3.kt:41-54, 281-411` [C] |
| 3 Asalto | Dentro de la ENCB, 4 infectados por sala. La evidencia está en el laboratorio 1 | `ZVM:482-503, 559-562`; `Mission3.kt:66` [E] |
| 4 Final | Recoger la evidencia saca al jugador al mapa a los 2,6 s, da `hasFirearm` y abre el cómic de cierre | `ZVM:836-846`; `VM/WorldMapMission3.kt:226-241` [C] |

| Funciona | Sobra | Falta |
|---|---|---|
| Es la misión con más atmósfera: cordón, prensa y refriega | Los paparazzi: están quietos y no hacen nada (`VM/WorldMapMission3.kt:139-150, 182-187`) | — (la puerta del laboratorio 2 ya está cerrada: D-07) |
| La máquina de fases se guarda y el reintento está protegido contra la escolta de la M1 (`VM/WorldMapSaveGame.kt:336-346`) | Los policías de contención se ven igual que los granaderos, pero no detectan (`VM/WorldMapMission3.kt:124, 298`) | — (cargar partida ya no pierde la misión: D-08 y D-09 están arreglados) |
| Los infectados y Prankedy convertido tienen arte propio en los mapas 2D (`zombieSpriteSet`) | La inmortalidad de Prankedy convertido: no tiene ninguna consecuencia (D-20) | — (la salida del asalto y el punto de control al morir ya están: D-10) |
| El cierre deja una pregunta clara: «¿Y ahora a QUIÉN se lo llevamos?» | — | Sigilo con cobertura o línea de visión: hoy es distancia y tiempo, y en coche se cruza sin que cuente [T] |
| La lógica para volver a entrar a la ENCB (`VM/WorldMapMission3.kt:100-110`) ya se alcanza: se sale por el lobby (C-12) o con el botón Atrás (C-13) | — | Que el arma de fuego sirva fuera de los interiores de campaña (D-21) |
| — | — | Saber qué es de Prankedy al terminar: desaparece del mundo sin explicación (Q-15) |

### 3.4 Después de la M3 y la Misión 4

- **Nada lleva a la M4.** Solo existen sus dos secuencias de cómic con paneles provisionales
  (`StoryComicCatalog.kt:146-177`). No hay misión en `SH/domain/models/campaign/MissionCatalog.kt:70-74`,
  ni ruta, ni bandera [C].
- **El mundo casi no cambia al terminar la M3.** El único efecto es que el evento ambiental
  «mini-brote» pesa 0,15 más en el sorteo (`VM/WorldMapDynamicEvents.kt:113-123`) [C]. Ese peso mira
  las misiones completadas y no el modo de juego, así que vale igual en Mundo Libre si se entra sin
  cerrar la app (la lista no se borra al cambiar de modo, D-29).
- **El guion de la M4 ya está escrito** en el comentario del catálogo (`StoryComicCatalog.kt:146-151`):
  nadie cree la evidencia, la radio médica confirma mordidas, primera horda en Av. IPN, la paramédica
  jefa recluta al jugador para evacuar, y el cierre siembra la M5 («Doctora… este viene MORDIDO.»).

### 3.5 Secundarias

| | side1 «Suministros médicos» | side2 «Contención en Zacatenco» |
|---|---|---|
| Requisito y pago | M2 completada; $150 | M3 completada; $250 |
| Qué se hace | Llegar a un punto («recoger el botiquín») y llegar a otro («entregarlo») | Llegar a una zona y matar a 5 infectados: a puñetazos o, con la supervivencia encendida, con el arma equipada (`VM/WorldMapCombat.kt:83`) |
| Evidencia | `SH/domain/models/campaign/side/SideMissions.kt`; `VM/WorldMapSideMissions.kt:42-100` [C] | `VM/WorldMapSideMissions.kt:115-165` [C] |
| Funciona | Usa el mismo registro, guardado y pago que las principales | Son los únicos infectados del exterior que un jugador normal puede matar. Muerden por la vía normal del juego (`VM/WorldMapCombat.kt:540-549`); los de la zona de guerra de la M3 muerden más fuerte, pero por guion |
| Sobra o falta | No hay botiquín que se vea ni paramédico reconocible: es un civil de camisa blanca en la vista 2D (`VM/WorldMapSideMissions.kt:79-86, 192-199`) y un peatón cualquiera en la isométrica, que elige la hoja por el id (`IsoActorArt.kt:106-119`). El arte de paramédico existe, pero esta misión no lo usa | El arma que da la M3 no sirve aquí (D-21): sin supervivencia se mata a puñetazos después de «conseguir tu primera arma de fuego». Sus mordidas no infectan, porque la supervivencia está en pausa durante la misión (`VM/WorldMapSurvival.kt:135-141`), y los peatones a los que matan no se levantan (§6.2) |

Ninguna de las dos toca a Prankedy ni al Rey Grupero, y las dos pagan dinero sin decir quién paga (Q-35).

---

## 4. El bug de la Misión 3 (§8.1 del contexto)

### 4.1 Veredicto

**Confirmado leyendo el código y reproducido dos veces en el emulador.** El contexto lo daba como
probable y lo describía como «la M3 se reinicia sola». El efecto real es mayor: el jugador vuelve a la
escolta de la Misión 1.

### 4.2 Traza [C]

1. Al terminar la M1 la bandera `lab1KeyFound` queda en `true`. `onInteriorProgress` la copia al
   ViewModel del mundo (`NAV:487-490`), se guarda con la partida (`VM/WorldMapSaveGame.kt:95, 186`) y
   solo se borra al empezar una campaña nueva (`NAV:424`).
2. El asalto de la M3 abre el motor de interiores con esa bandera ya encendida (`NAV:1089`).
3. La puerta del fondo de `encb_lab2` es la misma de la M1: en `AS/waypoints.json` se llama
   «Continuar →» y lleva a `__STORY_OUTRO__` (`AS/waypoints.json:30`). Su única condición es
   `!s.lab1KeyFound` (`ZVM:877-883`).
   No mira si se está en el asalto.
4. Al cruzarla, `goToRoom` marca `isExitingToStoryOutro` (`ZVM:655-658`) y la navegación abre el cómic
   `story_outro` (`NAV:1078-1085`).
5. Al terminar o saltar ese cómic se llama a `setStorySpawn(MISSION1_SPAWN…)` (`NAV:511, 521`), que
   pone `mission2Phase = 0`, `mission3Phase = 0` y `prankedyCompanionActivated = false`
   (`VM/WorldMapCampaign.kt:32, 39-42`).
6. `MISSION1_SPAWN` está a unos 130 m de la ENCB, dentro del radio de 0,002°
   (`VM/WorldMapPrankedy.kt:28`). En el siguiente tick, `maybeSpawnPrankedyCompanion`
   (`VM/WorldMapViewModel.kt:836-838`) fija el objetivo `ESCOLTAR_PRANKEDY`
   (`VM/WorldMapPrankedy.kt:54-61`).

### 4.3 Reproducción [E]

Partida escrita a mano con `mission3Phase: 3`, `objectiveId: "m3_recuperar_evidencia"`,
`interiorRoomId: "encb_lobby"`, `lab1KeyFound: true` y `completedMissions: ["mission1","mission2"]`
(receta completa en §11). Al cargarla aparecen los infectados y el objetivo de la M3. Caminando lobby,
salón, laboratorio 1 y laboratorio 2 hasta la puerta del fondo sale el aviso «CONTINUAR → (X)». Al pulsar
X se ve el cómic `IntroPOW9..11` y después el mapa con el objetivo «Take Prankedy to the ESCOM gate».
El autoguardado siguiente contiene `objectiveId: 'escoltar_prankedy'` y `mission3Phase: 0`. El
resultado fue el mismo las dos veces.

Un matiz: la reproducción parte de una partida cargada junto a la ENCB, así que D-08 ya había cambiado el
objetivo del mundo a `escoltar_prankedy` en el primer tick (el interior seguía mostrando el de la M3). Lo
que añade la puerta, y lo que prueba la reproducción, es el cómic de la M1 y la fase de la M3 a 0: sin
cruzarla, el autoguardado conserva `mission3Phase: 3` (receta R10). Ni la puerta (`ZVM:877-883`) ni la
navegación al cómic (`NAV:1078-1085`) miran el objetivo, así que por código el resultado es el mismo en
una partida sin cargar. Eso no se reprodujo jugando la M3 entera de corrido.

### 4.4 Por qué le pasará a un jugador real

- La evidencia está en el laboratorio 1 (`ZVM:559-562`). Un jugador que no la vea sigue avanzando y la
  siguiente puerta es esa.
- Mientras no tenga la evidencia, es la **única salida visible** de la ENCB durante el asalto: la
  cadena no tiene puerta al mapa ni en el catálogo (`CAT:186-187, 229`) ni en `AS/waypoints.json`, y la
  opción «Salir al mapa» se oculta en esas salas (`ZGS:1389, 1411`). El objetivo dice «sal con vida»
  (`CRES:391`), y sin la evidencia solo se sale con el botón Atrás del sistema, que el juego no anuncia
  (D-10).

### 4.5 Tres parientes con el mismo origen

La cadena ENCB y la escolta de la M1 no saben en qué misión está el jugador.

| Id | Qué pasa | Por qué | Evidencia |
|---|---|---|---|
| **D-08** | Tras **cargar** cualquier partida, acercarse a 220 m de la ENCB vuelve a armar la escolta de la M1 y sustituye el objetivo que hubiera (M3, secundaria o ninguno) | `loadGame` llama a `setStorySpawn`, que apaga `prankedyCompanionActivated` (`VM/WorldMapSaveGame.kt:292-298`, `VM/WorldMapCampaign.kt:32`), y `restoreSaveData` no la restaura. `maybeSpawnPrankedyCompanion` solo mira esa bandera y la distancia (`VM/WorldMapPrankedy.kt:54-57`) | [E] en tres casos: M3 guardada a 167 m (se pisa al instante), M3 guardada fuera del radio (se pisa al entrar caminando) y campaña terminada |
| **D-09** | Cargar una partida guardada dentro de `encb_salon1`, `encb_lab1` o `encb_lab2` durante el asalto abre la sala sin infectados y sin evidencia, con el letrero de la M1 | `mission3Assault` exige `startRoom == encb_lobby` (`NAV:1000-1003`) y no se recalcula al cambiar de sala | [E] cargando en `encb_lab1` |
| **D-10** | En el asalto no hay salida visible y morir no cuesta nada: a los 4 s se revive en el mismo sitio con 100 de vida. Sin la evidencia solo se sale con el botón Atrás del sistema, que devuelve al mapa sin pasar por la salida normal: la partida sigue creyendo que el jugador está dentro (consecuencias en D-11) | Sin puerta al mapa (`CAT:186-187`); la evidencia saca sola a los 2,6 s (`ZVM:836-846`); toda sala de tipo `LOBBY` revive en el sitio (`ZVM:746-751`); la ruta de interiores no tiene `BackHandler` (`NAV:733` es el del mapa) y la sala guardada solo se borra en `onExitToWorld` (`NAV:1054-1058`) | [C]. En el emulador [E]: «WASTED» dentro del asalto, y Atrás lleva al mapa sin diálogo; el autoguardado siguiente conserva `interiorRoomId: 'encb_lobby'` |

El reintento de la M3 se protegía a mano de D-08 con `prankedyCompanionActivated = true`
(`VM/WorldMapSaveGame.kt:344`) y cargar partida no. Arreglado en el PR #216 para los dos casos (Hito 1, §8).

### 4.6 Arreglo propuesto

El arreglo que sugería el contexto (cerrar la puerta si `mission3Assault`) es necesario pero no
suficiente: no cubre cargar partida. Se proponen tres cambios pequeños y uno mediano (detalle y tamaños
en §8): C-09 (la puerta del fondo no lleva al cómic de la M1 si la M1 ya está completada), C-10 (la
escolta de la M1 no se arma si la M1 ya está completada), C-11 (`mission3Assault` se decide por fase y
sala, no por la sala de entrada) y C-14 (reglas puras con tests para que no vuelva a pasar). C-09
se apoya en «M1 completada», un dato que se heredaba de una partida a otra (D-29) hasta C-28, ya hecho. C-10
se hizo mirando el objetivo activo. El dueño decidió que esa puerta esté cerrada durante
el asalto (Q-16) y está hecho; el resultado, en el Hito 1 (§8).

---

## 5. Hallazgos

Prioridad: **P0** impide avanzar o destruye progreso; **P1** rompe la experiencia; **P2** incoherencia
o deuda. La columna «Arreglo» remite a §8.

| Id | P | Qué pasa | Evidencia | Arreglo |
|---|---|---|---|---|
| **D-01** | P0 | M2, fase 5: en el Edificio Principal no existe la puerta «Salón 2009». El código la añade (`CAT:100-102`), pero al arrancar el motor de interiores las puertas de cada sala presente en `AS/waypoints.json` **sustituyen** a las del catálogo (`ZVM:229-233`), y la entrada `za_edificio` del JSON solo trae tres (`AS/waypoints.json:264-292`). Sin Modo Desarrollador no hay otra forma de entrar al salón | [E] dos veces, la segunda con el modo apagado; [C] | C-01 |
| **D-02** | P0 | M1, escolta: los policías llegan a contacto en segundos. `spawnTimeMs` se toma de un reloj monótono (`CampaignEscortPolice.kt:162`) y se resta de la hora del sistema que pasa quien llama (`:243`; `VM/WorldMapCampaignPolice.kt:124`). El resultado es enorme, `t` vale siempre 1,0 y la rampa de 70 s (`CLOSE_IN_MS`, `:57`) no existe. En contacto, el jugador a pie pierde 10 de vida cada 0,9 s (`VM/WorldMapCombat.kt:556-566`) y Prankedy 7 cada 1,1 s por policía (`CampaignEscortPolice.kt:258-264`). La rampa falta siempre; que la misión se pierda en 20 s depende de que los policías puedan llegar, y se mueven por la red de calles (`CampaignEscortPolice.kt:344-371`) [T] | [E] dos veces sin tocar nada: vida de 100 a 0 en unos 10 s y «MISSION FAILED» a los 21 a 24 s de cargar. En un tercer intento, con el jugador quieto en campo abierto a unos 45 m, no llegaron al contacto en más de tres minutos. [C] | C-02 |
| **D-03** | P1 | En la vista isométrica, que es la de fábrica (`SH/domain/models/settings/GameStyle.kt:15, 20`), Prankedy no se dibuja. La rama isométrica no pasa ningún dato de Prankedy (`ME/ui/WorldMapScreen.kt:584-617`), `IsoWorldView` no tiene parámetro para él (`IsoWorldView.kt:244-276`) y la lista de NPC no lo incluye (`VM/WorldMapMultiplayer.kt:276-287`). Afecta a la escolta de la M1, a la plática de la M2 y al viaje de la M3 | [E] + [C] | C-03 |
| **D-04** | P1 | El texto de los cómics no tiene fondo cuando el panel tiene imagen (`StoryIntroScreen.kt:307-313`): letras oscuras sobre el dibujo | [E] + [C] | C-04 |
| **D-05** | P1 | Primera vista del mapa en isométrico: un edificio llena la pantalla y el jugador no se ve. Caminando unos 45 m al este se sale a campo abierto. Causa probable [T]: `MISSION1_SPAWN` no cae dentro de ninguna de las 353 huellas de `AS/CONFIG/outer_buildings_pack.json`, pero está a 6 m del borde de una y tiene otras cuatro a menos de 36 m, y en `SH/features/map_exterior/ui/iso/` no se encontró ningún recorte ni transparencia para el edificio que tapa al jugador | [E] | C-08 |
| **D-06** | P2 | En isométrico el jugador es siempre la misma figura (`ISO_PLAYER_PATH = "SPRITES/PLAYER/EstudianteIso/"`, `IsoWorldView.kt:130`), que no se parece a ninguno de los tres protagonistas que se eligen al empezar | [C] + [E] | C-07 |
| **D-07** | P0 | Bug §8.1 del contexto: la puerta del fondo del laboratorio 2 devuelve a la escolta de la M1 durante el asalto de la M3 (§4) | [E] + [C] | C-09 |
| **D-08** | P0 | Tras cargar partida, la escolta de la M1 se vuelve a armar cerca de la ENCB (§4.5) | [E] + [C] | C-10 |
| **D-09** | P1 | Cargar dentro de la ENCB durante el asalto deja la sala vacía (§4.5) | [E] + [C] | C-11 |
| **D-10** | P1 | **Arreglado (C-12 y C-13).** En el asalto no hay salida visible y morir no cuesta nada. El botón Atrás del sistema saca al mapa y la partida sigue creyendo que el jugador está dentro (§4.5) | [E] + [C] | C-12, C-13 |
| **D-11** | P1 | **Arreglado (C-13).** Recién empezada la partida, el botón Atrás del sistema en el Lobby de la ENCB cierra la app. La pila de navegación solo tiene esa pantalla (`NAV:436-438`) y el único `BackHandler` del grafo es el del mapa (`NAV:733`). En los interiores a los que se entra desde el mapa, Atrás devuelve al mapa sin pasar por la salida normal (`NAV:1054-1058`) y la sala sigue puesta: el siguiente guardado dice que el jugador está dentro (visto en el asalto, D-10). Mientras siga puesta, en el mapa no corren la M2, la M3, las secundarias, los eventos ambientales ni la vida del campus, y la supervivencia queda en pausa (`VM/WorldMapMission2.kt:82`; `VM/WorldMapMission3.kt:84`; `VM/WorldMapSideMissions.kt:55`; `VM/WorldMapDynamicEvents.kt:69`; `VM/WorldMapCampusLife.kt:87`; `VM/WorldMapSurvival.kt:139`). También espera el cómic que abre la M3, y la M3 arranca al terminar ese cómic (`NAV:580-593, 793-802`). Se destraba al salir de otro interior por la puerta o al cargar partida [T] | [E] la salida, la sala guardada y la pausa de la M2 (receta R12: con Atrás la escena del brote no arranca; saliendo por la puerta, sí); [C] lo demás | C-13 |
| **D-12** | P2 | Idiomas mezclados con el sistema en inglés: «Elige tu personaje» (`NewGameCharacterDialog.kt:64-66, 93`), el texto de los cómics (`StoryComicCatalog.kt`) y los avisos de misión salen en español. Están escritos en el código: 18 avisos en `VM/WorldMapMission2.kt`, `WorldMapMission3.kt` y `WorldMapSideMissions.kt`, igual que el rumor y la plática (`Mission2.kt:162-194`) | [E] + [C] | C-17 |
| **D-13** | P2 | **Resuelto (2026-12-23).** Los paneles 16 a 30 estaban en otro estilo que los 15 primeros y el 30 era una tarjeta de texto. Ya tienen todos arte final; los 25 a 30 siguen sin verse porque la M4 no está en código | Medido sobre `AS/STORY/INTRO/` | C-05 y P-7 |
| **D-14** | P2 | El Salón 2009 de la ESCOM usa el fondo de un salón de la ENCB (`CAT:206`), con carteles de la ENCB | [C] | C-06 |
| **D-15** | P2 | `ir_encb` no guía a nadie en la partida nueva (solo al rejugar la M1 o al volver a seguirla desde el registro) y `buscar_pistas_escom` solo aparece al rejugar y no se puede cumplir (§2.3, §3.1) | [T] | C-18 |
| **D-16** | P2 | La tienda del campus no cobra sin el modo supervivencia: cualquier artículo deja la vida al 100 % gratis (`VM/WorldMapViewModel.kt:1753-1778`). Las recompensas en dinero de las misiones no sirven para nada en ese caso | [C] | C-27 (Q-35) |
| **D-17** | P1 | La vista isométrica elige el dibujo de cada NPC solo por tipo e identificador (`isoSkinFor(npc.type, npc.id)`, `IsoWorldView.kt:568`; `IsoActorArt.kt:106-125`). No distingue a nadie del reparto: Prankedy convertido es un infectado cualquiera, los granaderos del cordón salen mezclados con policías normales, el paramédico de side1 es un peatón, y 1 de cada 24 peatones se dibuja con la hoja de Prankedy | [C] | C-03 |
| **D-18** | P1 | El aviso «Tutorial de controles» del exterior no pausa el juego: el componente no conoce el ViewModel (`AndroidControlsTutorialFirstRun.kt:16-52`). La primera vez que el jugador sale al mapa lo lee mientras la escolta ya corre | [E] + [C] | C-02 |
| **D-19** | P2 | M2: reintentar tras fallar en cualquier fase devuelve a la fase 1 y a la entrada exterior del campus (`VM/WorldMapSaveGame.kt:326-335`) | [C] | C-26 (Q-13) |
| **D-20** | P2 | M3: la conversión de Prankedy no se guarda ni cambia nada. Se deshace al entrar a la ENCB y al reintentar (`VM/WorldMapMission3.kt:209, 415-419`); el cómic de cierre habla en plural como si siguiera vivo | [C] | C-24, Q-15 |
| **D-21** | P2 | La recompensa de la M3, `hasFirearm`, solo se lee en `NAV:1109`, para los interiores de campaña, y dispara sin munición (`ZI/viewmodel/ZombieCombat.kt:120-125`). El exterior tiene otro arsenal con munición (`SH/domain/models/survival/SurvivalWeapons.kt:36-37`) que no se conecta con ella | [C] | C-25, Q-18 |
| **D-22** | P2 | Con supervivencia y sin apocalipsis sale el aviso «Una horda llegó a esta zona» y no llega nadie: `forceHorde` solo se consume con el apocalipsis encendido (`VM/WorldMapSurvival.kt:455-469`; `SH/domain/models/ai/NpcAiManager.kt:724, 738-746`) | [T] | C-22 |
| **D-23** | P2 | El evento ambiental «¡Un infectado atacó a alguien en la calle!» puede salir desde el primer minuto en Mundo Libre, antes de que la historia presente a los infectados, y en la campaña siempre que no haya una misión principal en curso (`VM/WorldMapDynamicEvents.kt:38, 63-74, 113-123`) | [C] | C-20 |
| **D-24** | P2 | La M2 se puede completar sin estar siguiéndola, y rejugarla vuelve a abrir el cómic de la M3 (`VM/WorldMapMission2.kt:512-525`) | [T] | C-14 |
| **D-25** | P2 | Los avisos de cómic pendientes no se guardan (`APP/data/repository/SaveGameRepository.kt:22-137`). Cerrar la app entre un objetivo cumplido y su cómic puede saltarse el cómic o dejar la M1 sin persecución | [T] | C-15 |
| **D-26** | P2 | 60 peatones de prueba sobre la ruta de la escolta (`VM/WorldMapCampaignRouteNpcs.kt:12-33`) | [C] | C-18 (Q-08) |
| **D-27** | P2 | La tienda muestra al jugador un texto para desarrolladores (`ME/ui/VendorMenuDialog.kt:143-149`). Quitado el 2026-12-23 | [C] | C-18 |
| **D-28** | P2 | La vida del interior no es la del mundo: el motor de interiores arranca siempre con 100 (`ZI/viewmodel/ZombieGameState.kt:21`) y `NAV` no pasa la vida en ningún sentido. Con 10 de vida en la calle se tienen 100 dentro de un edificio | [T] | C-21 |
| **D-29** | P1 | Una partida nueva empezada sin cerrar la app hereda las misiones completadas de la anterior. La lista vive en un gestor del ViewModel del mundo, que dura lo que la actividad (`VM/WorldMapViewModel.kt:164`), y solo se sustituye al cargar (`VM/WorldMapSaveGame.kt:261`): ni «NUEVA PARTIDA» (`NAV:405-429`) ni `setStorySpawn` (`VM/WorldMapCampaign.kt:23-69`) la vacían. Por el mismo motivo se heredan el arma (`VM/WorldMapViewModel.kt:443`) y el dinero, que solo se asignan al cargar (`VM/WorldMapSaveGame.kt:191, 273`) [C]. Efectos: el registro da por hechas misiones sin jugar, sus recompensas no se pagan (`VM/WorldMapMissionLog.kt:52-56`) y, si la anterior había completado la M2, el inventario del mapa y de los interiores a los que se entra desde el mapa tiene 4 espacios desde el principio (`NAV:1105-1108`; `VM/WorldMapInteractions.kt:37-39`); el Lobby inicial de la ENCB sigue con 2 (`ZGS:183`) [T] | [E]: tras cargar una partida con la M1 y la M2 completadas y volver al menú, la partida nueva guardó `completedMissions: ['mission1','mission2']` y `mission2Phase: 6` (el guardado sube la fase a «hecha» si la M2 consta como completada, `VM/WorldMapSaveGame.kt:70-72`). [C] | C-28 |

---

## 6. Mundo abierto, interiores y supervivencia hoy

### 6.1 Qué ve un jugador normal (sin Modo Desarrollador)

| Dónde | Qué hay | Qué no hay | Evidencia |
|---|---|---|---|
| Mundo Libre | Tráfico, peatones, policía con nivel de búsqueda, vendedores, gatos, coleccionables, metro y metrobús, día y noche. Cada 40 a 80 s un evento ambiental; uno de cada cuatro, de día, es el «mini-brote» | Infectados de la IA. El del mini-brote no muerde ni se puede golpear | `VM/WorldMapDynamicEvents.kt:25-28, 45-46, 113-123` [C] |
| Campaña sin misión principal en curso | Lo mismo. Durante side2, que es una misión secundaria, cinco infectados que sí muerden | Cualquier cambio del mundo según la misión, salvo +0,15 de peso al mini-brote con la M3 completada | `VM/WorldMapDynamicEvents.kt:63-74, 113-123` [C] |
| Supervivencia (estilo Zomboid más el interruptor) | Hambre, sed, botín, clima, apagón el día 3 y corte de agua el día 5, radio. Edificios registrables con interior propio (`gen_*`), donde entran infectados por las ventanas rotas: uno cada 12 s por ventana, hasta 5 dentro | Infectados en la calle. La infección por mordida existe, pero en la calle nada muerde y la mordida de los interiores no infecta | `SH/domain/models/survival/SurvivalWeather.kt:49-61`; `SH/domain/models/survival/SurvivalWater.kt:10-24`; `VM/WorldMapLoot.kt:610-612`; `SH/domain/models/interior/WindowRules.kt:45-50`; `ZI/viewmodel/ZombieGeneratedInterior.kt:120-152`; §6.2 [C] |
| Interiores de la ESCOM | Edificios en paz, con 25 estudiantes en el lobby | El modo zombi de los edificios: solo lo enciende la «Mano Misteriosa», que solo se ve con Modo Desarrollador. La cadena ENCB sí tiene infectados sin ese modo durante el asalto de la M3 | `ZI/viewmodel/ZombieAmbientNpcs.kt:127`; `ZVM:482-491, 849-861` [C] |
| Apocalipsis global | — | Solo se enciende desde el menú de desarrollador | `ME/ui/WorldMapScreen.kt:1241-1246` [C] |

**Conclusión.** Fuera de un guion, el jugador normal nunca ve a un infectado contagiar a otra persona.
Las tres conversiones que puede ver están escritas a mano. La de Prankedy en la M3 es la única por
contacto con un infectado (`VM/WorldMapMission3.kt:376-411`). En las otras dos la persona se convierte
sola, sin que nadie la muerda: el estudiante del brote de la M2 (`VM/WorldMapMission2.kt:256-297`) y el
mini-brote ambiental (`VM/WorldMapDynamicEvents.kt:231-247`). La conversión general existe en el código
(`NpcAiManager.kt:803-816`), pero vive dentro del apocalipsis, y el apocalipsis solo lo enciende el Modo
Desarrollador. El juego tiene una simulación de brote que su campaña no usa.

### 6.2 Las reglas de contagio de hecho: ocho sistemas, ocho reglas

| Sistema | Daño al jugador por mordida | ¿El jugador se infecta? | ¿Los NPC se convierten? | Evidencia |
|---|---|---|---|---|
| Supervivencia en el mundo | 3 × (1 − defensa de la ropa) | Sí: probabilidad 0,25 × (1 − defensa), incubación de 10 min, después pierde vida poco a poco hasta un suelo de 10. Se cura con suero o muriendo | — | `SH/domain/models/survival/ZombieBiteRules.kt:11`; `SH/domain/models/survival/SurvivalClothing.kt:44`; `VM/WorldMapCombat.kt:540-549`; `VM/WorldMapSurvival.kt:299-318`; `SH/domain/models/survival/SurvivalNeeds.kt:33-34, 129-135`; `InfectionState.kt:5, 18` |
| Apocalipsis global (solo desarrollador) | Igual | Solo con supervivencia | Sí: un civil al que matan a mordidas se levanta a los 1,5 s, hasta 35 infectados | `NpcAiManager.kt:219-228, 803-816` |
| Mini-brote ambiental | 0 | No | No por contagio: una persona se convierte sola, por guion; la policía la somete y se la lleva | `VM/WorldMapDynamicEvents.kt:218-319` |
| Brote de la M2 | 0 | No | No por contagio: igual que el anterior | `VM/WorldMapMission2.kt:257-447` |
| Zona de guerra de la M3 | 14 | No | Solo Prankedy, por 2,5 s de contacto | `VM/WorldMapMission3.kt:45-47, 376-411` |
| side2 | 3 | No (supervivencia en pausa) | No. Matan peatones a mordidas (8 por mordida), pero no se levantan: la conversión está dentro del apocalipsis | `VM/WorldMapSurvival.kt:135-141`; `SH/domain/models/ai/NpcAiManagerMovement.kt:119-126`; `NpcAiManager.kt:803-816, 845` |
| Interiores de salas | 12 cada 3 s, una sola mordida a la vez; los objetos Furia y Debilidad Zombi lo multiplican | No | No | `ZI/viewmodel/ZombieGameConstants.kt:17-19`; `ZI/viewmodel/ZombieGameTick.kt:76-95` |
| Interiores generados (`gen_*`) | Igual que el anterior; los infectados entran por las ventanas rotas | No | No | `ZI/viewmodel/ZombieGeneratedInterior.kt:120-152`; `SH/domain/models/interior/WindowRules.kt:45-50`; mismo tick [T] |

Otras diferencias: la policía mata infectados a tiros en el apocalipsis, los «somete y se los lleva» en
el mini-brote y en la M2, y los «somete» sin fin en la M3. Morir cura la infección
(`VM/SurvivalManager.kt:162-164`). Existe además otra «infección», la de una herida sucia
(`SH/domain/models/survival/SurvivalWound.kt:53-54`), que no tiene que ver con el contagio.

`00_OVERVIEW.md` §2 ya pedía fijar estas reglas («vector de transmisión, si hay incubación y si el
jugador puede infectarse») y respetarlas «en mundo abierto e interiores por igual». Siguen sin fijar.

### 6.3 Lo que hoy choca con la regla rectora

La regla dice: «TODO debe ser lógico DENTRO de la fantasía» de una simulación de brote
(`00_OVERVIEW.md` §1).

| Elemento | Estado | Evidencia |
|---|---|---|
| Gatos que curan 10 de vida | Activo | `VM/WorldMapInteractions.kt:240-251` |
| Vendedores que curan al 100 % gratis | Activo sin supervivencia (D-16) | `VM/WorldMapViewModel.kt:1753-1778` |
| Dinero por leer datos curiosos (+$25) y por misión, sin nadie que pague | Activo | `VM/WorldMapEconomy.kt:11-31` |
| Marcador «Shine CTO» | Activo | `VM/WorldMapViewModel.kt:636` |
| Mini-brote que nunca contagia y que la policía siempre controla | Activo | `VM/WorldMapDynamicEvents.kt:218-319` |
| Infectados de side2 que muerden sin contagiar | Activo | §6.2 |
| Aviso de horda sin horda (D-22) | Activo con supervivencia | §5 |
| Objetos de poder de los interiores (Cura Total, Reloj de Arena, Furia Zombi…) | Activo en interiores con zombis | `APP/domain/models/zombie/ZombieModels.kt:27-39` |
| Prankedy hostil que persigue al jugador | Solo desarrollador | `ME/ui/WorldMapScreen.kt:1247-1252` |
| Menú «Activar Apocalipsis» | Solo desarrollador | `ME/ui/WorldMapScreen.kt:1241-1246` |
| Peatones dibujados como Prankedy en isométrico (D-17) | Activo | `IsoActorArt.kt:114-119` |
| Rey Grupero elegible como protagonista de la historia | Solo desarrollador | `NewGameCharacterDialog.kt:67-68` |
| Personajes míticos del modo de pelea como skins del mundo abierto | Solo desarrollador | `ME/ui/SkinSelectorDialog.kt:94-101` |

---

## 7. Propuesta de campaña

Todo lo de esta sección es una recomendación. Cada punto que exige elegir remite a su pregunta en §9.

### 7.1 Premisa

**Lo que el juego ya cuenta** (no hay que inventarlo):

- Una broma en la ENCB, una persecución, un laboratorio que parecía vacío y un derrame que atraviesa el
  guante de la investigadora (paneles 1 a 8; `RES:41`).
- Prankedy competía con el Rey Grupero por el título de «Rey de las Bromas» y el reto era hacer una
  broma ese mismo día (`Mission2.kt:187-188`).
- La policía cree que es violencia, no una infección (`Mission2.kt:175-180`).
- La ENCB acaba acordonada con granaderos (`StoryComicCatalog.kt:121-122`).
- El jugador consigue la prueba y no sabe a quién llevársela (`StoryComicCatalog.kt:138-143`).

Ya está escrito, pero el jugador todavía no lo ve: cuando enseña la prueba, no le creen («Ajá.
Siguiente.», `StoryComicCatalog.kt:155-157`). Es el primer panel de la M4, que no está cableada (§3.4).

**Premisa propuesta, en una frase.** Tú sacaste del laboratorio al culpable y dejaste atrás el foco;
eres el único que sabe dónde empezó, y nadie te cree hasta que es tarde. Confirmarla o cambiarla es la
pregunta Q-38.

**Tres relojes que avanzan juntos.** Cada misión mueve un paso los tres:

1. La **etapa del brote** (§7.3).
2. La **respuesta de las autoridades**, que `00_OVERVIEW.md` §2 ya ordena: policía local, refuerzos y
   granaderos, emergencias médicas, fuerza mayor.
3. Lo que el jugador **sabe y puede probar**: testigo en la M1, rumor en la M2, evidencia en la M3,
   credibilidad en la M4.

**Lo que la premisa exige y hoy falta:** un motivo para que el jugador esté en la ENCB (Q-01), que la
primera infectada exista como personaje (P-5 del doc de prompts) y que el mundo quede distinto después
de cada misión (§7.3).

### 7.2 Reglas de contagio

Se propone un único juego de reglas, escrito en un solo objeto de `:shared` (junto a
`SH/domain/models/survival/ZombieBiteRules.kt`), que lean los ocho sistemas de §6.2.

| Regla | Propuesta | Hoy | Pregunta |
|---|---|---|---|
| R1 Vector | La mordida. El compuesto original solo contagia por contacto y solo en el foco: el laboratorio de la ENCB | Mordida con daño en seis de los ocho sistemas; conversión espontánea, sin mordida, en el mini-brote y en la M2 | Q-19 |
| R2 NPC mordido | Queda herido y se convierte tras una incubación corta y **visible** (cojea, huye, pide ayuda) | 1,5 s tras morir en el apocalipsis; 0 s en los guiones; 2,5 s de contacto para Prankedy | Q-20 |
| R3 Jugador mordido | La misma regla en la calle, en interiores y en campaña: daño, probabilidad de infección, incubación y síntomas | La infección solo existe con supervivencia, y con ella nada muerde en la calle (§6.1) | Q-21 |
| R4 Fin de la incubación del jugador | Tres opciones: debilita sin matar (como hoy); desmayo y despertar en el último lugar seguro con un coste; o fin de la partida en un modo difícil | Pierde vida sin morir. Morir cura | Q-21, Q-22 |
| R5 Daño de mordida | Un solo valor base con multiplicadores declarados por contexto | 3, 12, 14 o 0 según el sistema | Q-24 |
| R6 Autoridades | Policías y paramédicos pueden ser mordidos y convertirse a partir de la etapa 3 | No se convierten: el bucle de conversión solo mira civiles (`NpcAiManager.kt:805`) | Q-23 |
| R7 Una sola vida | La vida del interior es la del mundo | El interior arranca siempre con 100 (D-28) | Q-24 |
| R8 Cura | El suero tiene origen en la historia y no se vende antes de que exista | A la venta por $40 con supervivencia (`SH/domain/models/survival/SurvivalNeeds.kt:63`) | Q-28 |

**Por qué importa R2.** Con una incubación que se ve, lo que la policía ya hace en la M2 y en el
mini-brote («nos llevamos a un detenido para investigación», `Mission2.kt:180`) deja de ser una
incoherencia y pasa a ser la causa de la escalada: se lo llevan mordido y se convierte donde lo tengan.
El brote se extiende por los propios protocolos de quien intenta contenerlo, sin simular nada fuera de
pantalla.

### 7.3 La etapa del brote

**Qué es.** Un número de 0 a 5. Se recomienda calcularlo solo con las misiones completadas (Q-25):
sería una función pura en `:shared` que no añade campos al guardado, porque `completedMissions` ya se
guarda (`APP/data/repository/SaveGameRepository.kt:57`), y todos los sistemas la consultarían en vez de
mirar misiones sueltas. Si la etapa avanzara también con el tiempo de juego, la otra opción de Q-25,
habría que guardar ese tiempo. Hoy no existe nada parecido: el único enlace entre la campaña y el mundo
es el peso del mini-brote (§3.4). La etapa depende de que la lista de misiones completadas sea fiable,
y lo es al empezar una partida nueva desde el PR #216 (D-29).

| Etapa | Se llega al | Autoridades | Mundo abierto | Interiores | Supervivencia |
|---|---|---|---|---|---|
| 0 · Día normal | Empezar | Policía de siempre | Ciudad normal y sin mini-brotes (hoy salen: D-23) | Edificios en paz | — |
| 1 · Incidente | Completar la M1 | Patrullas cerca de la ENCB, prensa | Rumores en las burbujas del campus | Policías de paso en el lobby de la ESCOM | — |
| 2 · Brotes públicos | Completar la M2 | Refuerzos, detenidos | Mini-brotes, ahora con una mordida real a un civil (R2). side1 | — | — |
| 3 · Cuarentena | Completar la M3 | Granaderos | Cordón fijo en la ENCB. Infectados reales, pocos y con tope, alrededor del foco. side2 | Un edificio de la ESCOM con infectados | La radio habla del brote |
| 4 · Código rojo | Completar la M4 | Paramédicos desbordados | Hordas en avenidas, menos coches, se van vendedores y gatos, la tienda cierra | Los edificios de la ESCOM en su versión de apocalipsis (`AS/INTERIORS/ESCOM_APOCALYPSE/za_*.webp`, ya dibujada) | Apagón (hoy llega el día 3) |
| 5 · Colapso | M5 o M6 | Fuerza mayor (no hay arte) | El apocalipsis global como estado normal | Todos | Corte de agua (hoy llega el día 5) |

**La mayoría de las casillas tiene un enganche que ya existe** [C]:

| Para | Enganche |
|---|---|
| Frecuencia de mini-brotes | Pesos del sorteo, `VM/WorldMapDynamicEvents.kt:113-123` |
| Calles más vacías o más llenas | `maxActiveNpcs` y `maxTotalNpcs`, `NpcAiManager.kt:192-193`; coches, `:211-212` |
| Quitar vendedores y gatos | Siembra condicionada, `NpcAiManager.kt:583-596` |
| Gente que huye de un punto | `triggerFear`, `NpcAiManager.kt:382` |
| Lanzar una horda | `forceHorde`, `NpcAiManager.kt:232, 738-746` (hoy solo dentro del apocalipsis) |
| Infectados reales sin apocalipsis | Prefijo `SMZ_` que ya usa side2, `NpcAiManager.kt:68, 845` |
| Vaciar el campus | `VM/WorldMapCampusLife.kt:89-95` |
| Más o menos policía | `VM/WorldMapWanted.kt:23-29, 74-155`; `SH/domain/models/ai/PoliceManager.kt:43, 72` |
| Apagón y corte de agua | `SurvivalWeather.kt:49-61`; `SurvivalWater.kt:10-24` |
| Edificios de la ESCOM en paz o con infectados | Modo zombi de los interiores y sus dos fondos, `ZVM:482-491`; `ZGS:280-287` |
| Noticias del brote | Radio de supervivencia, `SH/domain/models/survival/SurvivalRadio.kt:3` |

Con una pieza que se puede reutilizar, aunque no sea un sistema: los policías de paso en el lobby (los de
la fase 1 de la M2, `ZI/viewmodel/ZombieAmbientNpcs.kt:117-122, 236-237`), los rumores (las burbujas con
frase de los NPC del lobby, `ZI/viewmodel/ZombieAmbientNpcs.kt:52, 103-113`; las del campus exterior no
llevan texto, `VM/WorldMapCampusLife.kt:145-152`), la prensa (los paparazzi de la M3,
`VM/WorldMapMission3.kt:136-151`) y el paramédico (el de side1, `VM/WorldMapSideMissions.kt:81-86`). Sin
enganche hoy, es decir, contenido nuevo: que los paramédicos se vean desbordados y la «fuerza mayor», que
tampoco tiene arte.

**Riesgos conocidos.** Encender `globalZombieMode` cambia de instancia multijugador y vacía las entidades
remotas (`VM/WorldMapInteractions.kt:329-342`). En la campaña, que juega desconectada (`NAV:419`), el
cambio de instancia no molesta, pero falta comprobar que ese vaciado no se lleve a los NPC de misión [T].
Para un Mundo Libre en línea no sirve tal cual. Y cualquier población nueva necesita su propio tope
(`09_CONVENTIONS_GOTCHAS.md`, «Excluir de un cupo exige un tope propio») para no romper la gama baja.

Preguntas: qué hace avanzar la etapa (Q-25), qué etapa tiene Mundo Libre (Q-26) y qué es la
supervivencia respecto a esto (Q-27).

### 7.4 Prankedy

**Hoy** tiene tres papeles y tres aspectos. Papeles: acompañante en la campaña, enemigo en Mundo Libre
(`SH/domain/models/ai/PrankedyManager.kt:22-27`; solo se enciende desde el menú de desarrollador,
`ME/ui/WorldMapScreen.kt:1247-1252`) y peleador en el modo de combate. Aspectos: el del cómic (paneles 1
a 15), el de los sprites del mapa 2D y el de la hoja isométrica, los dos con una cámara al hombro. Desde el
2026-12-23 es uno solo, el del cómic. Al terminar la M3 desaparece del mundo sin explicación [T].

| Arco | Qué cuenta | Qué reutiliza | Qué cuesta | Final con el que encaja |
|---|---|---|---|---|
| **A · El culpable que se queda** | Es el compañero hasta el final. Su culpa es el motor cómico y moral. Si lo muerden en la M3, la misión falla | El acompañante y la escolta de la M3 | Poco: la conversión pasa a ser un fallo de misión (`VM/WorldMapMission3.kt:376-411`) | Evacuación o cura |
| **B · El mordido que lo oculta** | En la M3 lo muerden por guion, lo esconde y se convierte al final de la M4 o en la M5. El «este viene MORDIDO» del cierre de la M4 puede ser él | La conversión y el arte `AS/SPRITES/ZOMBIE/PRANKEDY/`, que ya existen; la incubación de R2 | Medio: guardar su estado, un cómic y una escena final | Caída, o cura que llega tarde |
| **C · El portador que no enferma** | Estuvo en el derrame y no se convierte. Es la pista de una cura, y por eso lo busca todo el mundo | La escolta como mecánica recurrente, ahora con motivo | Medio o alto: cambia la M3 (no se convierte: lo hieren o lo capturan) y da destino a la M6 | Cura |

En cualquiera de los tres se recomienda un solo diseño, el de los paneles 1 a 15 (Q-32). Ya
es así en el mapa isométrico y en el 2D, y su hoja salió del reparto de peatones al azar (D-17).
Queda por decidir qué se hace con el Prankedy hostil del menú de desarrollador.
Preguntas Q-15, Q-30 y Q-32.

### 7.5 El Rey Grupero

**Hoy**, en la campaña solo se le nombra en dos líneas de la plática de la M2 (`Mission2.kt:187, 189`).
Tiene sprites (`AS/SPRITES/NPC/ReyGrupero/`) y es elegible como protagonista solo con Modo
Desarrollador (`NewGameCharacterDialog.kt:67-68`): jugando con él, Prankedy le pide ayuda a su propio
rival. Fuera de la campaña, él y Prankedy ya son peleadores del modo de combate y cada uno tiene su
carta coleccionable (`SH/data/repository/CollectibleRepository.kt:169, 173`). Ese modo queda fuera de
este análisis; solo se anota que el personaje ya existe en el juego.

| Papel | Qué cuenta | Qué reutiliza | Qué cuesta |
|---|---|---|---|
| **1 · Fuera de cuadro** | Sigue siendo una voz: mensajes, radio, un cartel | Nada | Casi nada |
| **2 · El que tiene el video** | Grabó la broma o tiene la grabación. Es la otra evidencia y la razón para buscarlo. Une la mochila de la M2 con el frasco de la M3 | Sus sprites y la plática por proximidad (`VM/WorldMapMission2.kt:465-499`) | Una escena y un cómic |
| **3 · El rival que estorba** | Sigue compitiendo en pleno brote: transmite en vivo, junta gente y provoca una horda. Los paparazzi de la M3 pasan a tener un motivo | Paparazzi (`VM/WorldMapMission3.kt:139-150`), `triggerFear`, `forceHorde` | Una secundaria o una fase de la M4 |
| **4 · Segundo acompañante** | Se une tras la M4 y discute con Prankedy durante las escoltas | El acompañante, generalizado | Alto: IA de un segundo compañero y hoja isométrica |

Preguntas Q-31 y, para el arte, P-6. Los papeles 2 y 3 se pueden combinar.

### 7.6 Escalada por actos

| Acto | Misión | Etapa | Qué cuenta | Mecánica principal | Estado |
|---|---|---|---|---|---|
| I | M1 · El origen del brote | 0 → 1 | Sacas al culpable del foco | Exploración, escolta, persecución | Existe; hitos 0 a 2 |
| II | M2 · El rumor | 1 → 2 | El primer infectado en público, y nadie lo llama por su nombre | Sigilo, escuchar, recuperar | Existe; hitos 0 a 2 |
| III | M3 · Regreso a la ENCB | 2 → 3 | El foco está en cuarentena; sales con la prueba | Sigilo y combate interior | Existe; hito 1 |
| IV | M4 · Código Rojo en Zacatenco | 3 → 4 | Nadie te cree; la primera horda te da la razón | Evacuación | Guion escrito, sin código |
| V | M5 · «Viene mordido» | 4 | El lugar seguro cae desde dentro | Interiores, edificio por edificio | Propuesta |
| VI | M6 · «¿A quién se lo llevamos?» | 4 → 5 | Cruzar una ciudad que se cae para entregar la prueba | Conducción y bloqueos | Propuesta |
| VII | Final | 5 | Depende de Q-28 | — | Propuesta |

**M1 a M3: qué cambiar además de los arreglos.**

- **M1.** Dar al jugador un motivo de entrada (Q-01). Que la ENCB tenga algo que encontrar: examinar el
  derrame, el guante roto, la investigadora (Q-03). Decir por qué buscan a Prankedy (Q-07). Texto en los
  paneles 12 a 15 (P-8).
- **M2.** Que la policía deje el lobby porque la radio la llama a la ENCB: une la fase 1 con la fase 3
  sin inventar nada (Q-10). Que el infectado del campus tenga un vector, por ejemplo alguien que estuvo
  en la ENCB (Q-11). Abrir la mochila (Q-12). Al menos una decisión del jugador (Q-14).
- **M3.** Resolver la conversión de Prankedy (Q-15), dar salida y consecuencias al asalto (Q-16) y
  decidir el sigilo (Q-17) y el arma (Q-18).

**M4 · «Código Rojo en Zacatenco».** Se propone en cinco fases sobre los seis paneles ya escritos (la
última usa los dos del cierre; `StoryComicCatalog.kt:155-177`):

| Fase | Panel | Qué hace el jugador |
|---|---|---|
| 1 Nadie te cree | 25 | Lleva el frasco a alguien con autoridad y lo despachan |
| 2 La radio | 26 | Mordidas en Av. IPN: va hacia allá |
| 3 ¡Corran! | 27 | Primera horda con infectados reales. Es la primera vez que la campaña usa en la calle la regla completa: muerden, infectan y convierten |
| 4 Evacuar | 28 | La paramédica jefa lo recluta: lleva a un grupo hasta un punto seguro |
| 5 Cierre | 29 y 30 | «Salimos todos» y «Doctora… este viene MORDIDO.» |

Reutiliza la máquina de fases de la M3 (`VM/WorldMapMission3.kt:56-58, 83-113`), los infectados reales de
side2, `triggerFear`, `forceHorde`, la multitud de la persecución de la M1 y las secuencias de cómic ya
declaradas. Le falta todo el código. El arte ya está (2026-12-23) y nada lo usa todavía: paneles 25 a 30,
paramédica jefa y evacuado (`AS/SPRITES/NPC/Iso/paramedica_jefa_sheet.webp`, `evacuado_sheet.webp`) y
ambulancia (`AS/SPRITES/VEHICLES/Iso/ambulance/`), los tres solo en isométrico. Sobre todo le falta la regla de contagio: **la M4 es la primera misión que no se puede hacer
sin el hito 3.** Escenarios con punto de referencia ya en el juego: Plaza Torres y el CIC
(`AS/CONFIG/default_landmarks.json`).

**M5 · «Viene mordido» (propuesta).** El evacuado mordido se convierte dentro del refugio. Si el refugio
es la ESCOM, cae el «lugar seguro» de la M1, y hay dos piezas hechas que hoy solo ve el desarrollador:
los fondos de la ESCOM en apocalipsis y el modo zombi de sus edificios (`ZVM:482-491`). La mecánica
natural es la incubación de R2 convertida en juego: encontrar al mordido antes de que se levante, o
limpiar edificio por edificio si no se llega a tiempo.

**M6 · «¿A quién se lo llevamos?» (propuesta).** Entregar el frasco (y a Prankedy, en el arco C) a
quien pueda usarlo, cruzando en coche una ciudad en etapa 4. Destinos con punto de referencia ya en el
juego: Deportivo Miguel Alemán, Plaza Lindavista y Autobuses del Norte
(`AS/CONFIG/default_landmarks.json`).

**Final.** Tres opciones (Q-28):

| Final | Qué pasa | Qué deja para después |
|---|---|---|
| Evacuación | Sales de la ciudad con quien hayas salvado | El mundo queda en etapa 5: es el modo supervivencia |
| Cura | Defiendes el laboratorio mientras se fabrica el suero | El suero pasa a existir y las zonas se pueden recuperar (`zoneKills`, `NpcAiManager.kt:174`) |
| Caída | Nada lo detiene; cambia según a quién salvaste | Igual que la evacuación, con el reparto que haya sobrevivido |

**Secundarias.** Se propone una por etapa y atada al reparto: side1 pasa a ser un encargo de la
paramédica de la M4, y side2 una contención real cuyo resultado se nota en la zona.

### 7.7 Cómo encajan el mundo abierto, los interiores y la supervivencia

- **Mundo abierto: donde se ve la etapa.** Entre misiones el jugador debe notar en qué etapa está sin
  leerlo: más policía, menos tráfico, calles vacías, sirenas.
- **Interiores: donde la infección se ve de cerca.** Cada edificio de la ESCOM ya tiene dos caras
  dibujadas, la pacífica (`z_*`) y la de apocalipsis (`za_*`), y el código ya elige entre ellas
  (`ZGS:280-287`). Se propone que decida la etapa y no una bandera de desarrollador.
- **Supervivencia: las mismas reglas con los recursos encendidos.** Tres formas de encajarla (Q-27):
  seguir como modo aparte pero con la misma regla de contagio; que la campaña la encienda sola al llegar
  a la etapa 4 («desde aquí hay que comer y beber»); o que sea lo que se desbloquea al terminar. En las
  tres conviene atar sus hitos a la etapa (apagón en la 4, corte de agua en la 5) para que no haya dos
  calendarios.
- **Mundo Libre** (Q-26): siempre en etapa 0; o reflejando la etapa de la partida de campaña; o con un
  selector al entrar («elige el día del brote»). Con el selector, el menú de desarrollador «Activar
  Apocalipsis» deja de hacer falta.

### 7.8 Qué quitar o justificar

| Elemento | Salida barata | Salida dentro de la historia |
|---|---|---|
| Gatos que curan | Quitar la cura | — |
| Vendedores que curan gratis | Cobrar siempre | Trueque cuando la tienda cierre |
| Dinero por misión y por coleccionable | Quitarlo de los coleccionables | Que pague alguien del reparto, con suministros en vez de pesos |
| Mini-brote desde el minuto 1 | Peso 0 en la etapa 0 | Es justo lo que hace la etapa |
| Objetos de poder de los interiores | Renombrarlos como consumibles reales | Botiquín, bebida, adrenalina |
| Paparazzi de la M3 | Quitarlos | Papel 3 del Rey Grupero |
| 60 peatones de prueba de la escolta | Quitarlos | Alumnos saliendo de clase, en menor número |
| Peatones con la hoja de Prankedy | Sacarla del reparto al azar | — |
| «Shine CTO» y personajes míticos | Ocultarlos en campaña | — |

---

## 8. Plan de cambios: archivos, tamaño y orden

**Tamaños.** Miden solo el código y los datos; el arte se cuenta aparte y se indica con «más arte».
**S**: 1 a 3 archivos, se comprueba con un test o una captura. **M**: 4 a 10 archivos, o un sistema
existente que cambia de forma. **L**: sistema nuevo o más de 10 archivos; pide el diseño cerrado antes
de empezar.

**Identificadores.** `C-xx` nombra el cambio, no su orden. El orden lo dan los hitos y la línea de
orden de cada uno. C-26, C-27 y C-28 salieron de la revisión del borrador.

### Hito 0 · La campaña se juega de corrido hasta la M2

| Id | Cambio | Archivos | Tamaño | Arregla | Decidir antes |
|---|---|---|---|---|---|
| **C-01** | Añadir la puerta «Salón 2009» a `za_edificio` en el JSON de puertas, con el rectángulo del catálogo (`CAT:100-102`), y un test que falle si una sala del catálogo se queda sin entrada | `AS/waypoints.json`; test nuevo en `app/src/test/java/ovh/gabrielhuav/pow/` | S | D-01 | — |
| **C-02** | Un solo reloj en la escolta, con test. Y que la escolta no empiece hasta que el jugador cierre el aviso del tutorial | Reloj: `SH/domain/models/ai/CampaignEscortPolice.kt:36, 87, 162, 188, 243` y quien le pasa la hora, `VM/WorldMapCampaignPolice.kt:111-126`; test en `shared/src/commonTest/kotlin/ovh/gabrielhuav/pow/domain/models/ai/`. Espera: `APP/features/settings/ui/AndroidControlsTutorialFirstRun.kt:16-52` (hoy no avisa a nadie), `ME/ui/WorldMapScreen.kt:1659-1663`, un campo nuevo en `SH/features/map_exterior/viewmodel/WorldMapState.kt` y la condición de `VM/WorldMapViewModel.kt:1089-1091` | M (dos partes S) | D-02, D-18 | — (Q-07 puede ajustar la dificultad después) |
| **C-03** | Dibujar a Prankedy en la vista isométrica y elegir el dibujo de los NPC de campaña por quién son, no por su identificador | `ME/ui/WorldMapScreen.kt:584-617`; `SH/features/map_exterior/ui/iso/IsoWorldView.kt:244-276, 568`; `SH/features/map_exterior/ui/iso/IsoActorArt.kt:106-125` | M | D-03, D-17 | — |
| **C-04** | Recuadro detrás del texto del cómic. Un solo cambio vale para los 30 paneles (40 imágenes con las variantes por personaje) | `APP/features/campaign/ui/StoryIntroScreen.kt:307-313` | S | D-04 | P-1 |
| **C-05** | Paneles 16 a 18 nuevos y variantes del 16 por personaje | 5 imágenes en `AS/STORY/INTRO/` (tanda A); `StoryIntroScreen.kt:453-458`; quitar el aviso de provisional y reajustar la caja de texto en `SH/domain/models/campaign/StoryComicCatalog.kt:94-110` | S más arte | D-13 | — |
| **C-06** | Fondo propio del Salón 2009 | 1 imagen en `AS/INTERIORS/ESCOM/` (tanda B); `CAT:206`; rehacer la matriz `escom_salon_m2` de `AS/collision_matrices.json`, hecha para el fondo actual, y revisar la posición de la mochila (`ZI/viewmodel/ZombieGameConstants.kt:54-55`) | S más arte | D-14 | P-9 |
| **C-07** | Avatar isométrico según el personaje elegido | `IsoWorldView.kt:130, 141-152, 279`; `SH/features/map_exterior/ui/iso/IsoInteriorActors.kt:37`; quien llama, que es quien sabe qué personaje se eligió: `ME/ui/WorldMapScreen.kt:590` y `ZGS:432`; 3 carpetas nuevas en `AS/SPRITES/PLAYER/` (tanda C) | M más arte | D-06 | — |
| **C-08** | Que el jugador se vea al salir al mapa. Dos caminos: mover el punto de aparición, o que el edificio que tapa al jugador se recorte o se vuelva transparente | Mover: `Mission1.kt:30-31` y `Mission3.kt:63-64`, que repite los mismos valores en constantes propias (hay que cambiar las dos). Recortar: el dibujo de edificios de `SH/features/map_exterior/ui/iso/`, sin asignar memoria por cuadro (`09` §6) | S el primero; M el segundo, que sirve para todo el mapa | D-05 | — |

Orden dentro del hito: C-01 y C-02 primero, porque sin ellos no existe «hasta la M2». Después C-04 (es
un cambio de pocas líneas) y C-03 (no depende de arte: la hoja isométrica de Prankedy ya existe).
Las tandas de arte A y B pueden ir en paralelo desde el primer día; C-05 y C-06 se cierran cuando
lleguen. C-07 espera a la tanda C.

Dos avisos sobre C-01. Quien haya editado puertas con el Diseñador tiene un archivo propio que manda
sobre el de fábrica (`APP/data/repository/WaypointRepository.kt:92-98`); eso solo afecta a quien usó
el Modo Desarrollador. Y la alternativa de fondo, fusionar las puertas del catálogo con las del JSON
en vez de sustituirlas (`ZVM:229-233`), es de tamaño M y cambia el comportamiento del Diseñador.

**Seguimiento (2026-12-22).** C-01 y C-02 están hechos en el PR #216, el mismo que trae este
documento. Al revisarlos salieron tres cosas que este análisis no podía ver, porque sin la puerta
nadie pasaba por ese código. Las líneas citadas son de `main` @ `91db59e4`.

- **C-01 tocaba un archivo más. Arreglado.** Al cruzar la puerta nueva, `goToRoom` trataba el salón
  como si fuera el lobby del campus, porque el salón es de tipo `LOBBY` (`CAT:205`) y se llega desde
  un edificio (`ZVM:676-679`). El punto de aparición se calculaba con la puerta «Edificio Principal»
  de `lobby_campus` (`ZVM:412-429`) y el jugador aparecía fuera del aula dibujada. La regla está
  ahora en `ZombieDoorSpawn`, con su test, y se aparece junto a la puerta de vuelta del salón [E].
- **Con la puerta se puede volver al salón sin salir al mapa. Sin decidir.** Si el jugador lanza la
  lata, vuelve al edificio sin la mochila y entra otra vez, la escena se rearma (`ZVM:549-557`), pero
  la lata ya se gastó (`ZVM:808-822`) y solo se repone al entrar a interiores desde el mapa
  (`NAV:1015-1020`). Hasta que salga al mapa y vuelva no hay nada que hacer en el salón, y el juego no
  lo dice. Qué debe pasar ahí es decisión del dueño; la pregunta está en la descripción del PR #216.
- **Un pariente de D-02. Arreglado, sin ver en pantalla.** Durante la escolta el daño a Prankedy se
  aplicaba sin pasar la hora (`VM/WorldMapCampaignPolice.kt:129`), así que `takeDamage` usaba el
  reloj monótono de `SH/domain/models/ai/PrankedyManager.kt:28-31, 514-519`, mientras el resto de su
  ciclo recibe la hora del sistema (`VM/WorldMapViewModel.kt:1049-1059`). La frase de pánico de
  Prankedy caducaba antes de pintarse (`VM/WorldMapPrankedy.kt:226-227`). Ahora recibe la misma hora.

**El arte (2026-12-22).** C-05, C-06 y C-07 están hechos en el mismo PR, cada uno en su commit.

- **C-05.** Los cinco paneles nuevos, y el 16 cambia con el personaje. La caja del texto no se movió:
  el arte deja libre la franja donde se escribe.
- **C-06.** El Salón 2009 usa `z_salon_2009.webp`. En la matriz `escom_salon_m2` cambian 32 celdas: 29
  se cierran (la puerta y el entrante del salón de la ENCB, que aquí son pared) y 3 se abren. La mochila
  no se movió. La paleta es la propuesta en el prompt B; P-9 sigue abierta.
- **C-07.** La carpeta sale de `skinFolder`; las skins sin hoja propia conservan la figura de antes.
- **C-03, en parte.** El dueño aprobó el 2026-12-22 la hoja nueva de Prankedy (tanda C4, con la ropa del
  cómic y sin cámara) y sacarlo de los peatones. `IsoWorldView` recibe su posición y su vida y lo dibuja
  cuando `prankedyVisible` es verdadero, con destello al recibir un golpe. También se ve así el hostil del
  menú de desarrollador, pero no el tanque que lanza. Visto en el emulador [E]: la escolta de la M1, la
  plática de la M2 y la escolta de la M3 lejos de la ENCB. No se vio el destello, subir al coche, la huida a la puerta
  ni el brote de la M3. Desde el 2026-12-23 Prankedy convertido tiene hoja propia (`zombie_prankedy`, por
  `Mission3.PRANKEDY_ZOMBIE_ID`) y el botiquín de side1 se dibuja. Desde el 2026-12-24
  también se eligen por quién son los granaderos del cordón (`Mission3.GRANADERO_ID_PREFIX`) y el paramédico de
  side1 (`SideMissions.S1_PARAMEDIC_ID`), con lo que D-17 queda cerrado en la vista isométrica.
- **Quedan, y ya estaban con el fondo anterior.** La matriz deja pasar por encima de la mesa 8 (segunda
  fila, la cuarta) y salir por el paso de la puerta al exterior dibujado.
- **Visto en el emulador [E].** Las viñetas 16 a 18 y el avatar del mapa, con Lázaro, el chico, la chica
  y el robot. En el salón: entrar, empujar contra las dos esquinas corregidas sin pasar, lanzar la lata,
  recoger la mochila y salir por la puerta. No se vio el avatar en los interiores generados.
- **Nuevo: al cargar una partida no volvía su personaje. Arreglado.** `restoreSaveData` ponía el personaje
  guardado solo en el estado del mapa (`VM/WorldMapSaveGame.kt:177, 269`), y al abrirse el mapa
  `refreshSkin` lo cambiaba por el último elegido en el teléfono (`ME/ui/WorldMapScreen.kt:313`;
  `VM/WorldMapSettings.kt:31-33`). Los interiores (`ZVM:97`) y el cómic (`StoryIntroScreen.kt:226-228`) leen
  ese mismo ajuste. Una partida guardada con la chica se abría con Lázaro [E]. Ahora la carga lo escribe en
  el ajuste (`SettingsRepository.restorePlayerSkin`, con test) y el guardado lo lee de ahí. Un guardado sin
  personaje, o con uno que ya no existe, conserva el actual. Comprobado en el mapa, en el Edificio
  Principal y en el cómic [E].

### Hito 1 · Empezar partida, cargarla y jugar la M3 dejan de romper el progreso

| Id | Cambio | Archivos | Tamaño | Arregla | Decidir antes |
|---|---|---|---|---|---|
| **C-28** | **Hecho.** Empezar una partida nueva con el progreso de campaña en blanco: misiones completadas, arma y dinero | `NAV:405-429`; `VM/CampaignManager.kt:55-57` (el método para fijar la lista ya existe); `VM/WorldMapViewModel.kt:443`; test | S | D-29 | — |
| **C-09** | **Hecho**, cerrándola durante el asalto. La puerta del fondo del laboratorio 2 no abre el cómic de la M1 si la M1 ya está completada | La condición va en `ZVM:877-883`: `goToRoom` para el bucle del juego antes de avisar a la navegación (`ZVM:655-658`), así que no basta con no navegar en `NAV:477-483, 1078-1085`. El dato de «M1 completada» no llega hoy al interior: habría que pasarlo por la fábrica, como `mission3Assault` (`ZVM:80, 1225-1234`; `ZGS:187, 209-212`) | S | D-07 (bug §8.1 del contexto) | Q-16 |
| **C-10** | **Hecho.** La escolta de la M1 solo se arma con un objetivo de la M1 que lleve a ella | `VM/WorldMapPrankedy.kt:54-57` | S | D-08 | — |
| **C-11** | **Hecho.** `mission3Assault` se decide por fase y sala actual | `NAV:1000-1003`; `ZVM:482, 559-562` | S | D-09 | — |
| **C-12** | **Hecho.** Salida de la ENCB y muerte con consecuencias durante el asalto | `ZGS:1389, 1411`; `ZVM:746-751`; un aviso nuevo del interior al mundo, con el patrón de `onMission3EvidenceRecovered` (`ZGS:189, 253`; `NAV:1111`); quizá `AS/waypoints.json` | S o M | D-10 | Q-16 |
| **C-13** | **Hecho.** Botón Atrás en los cómics y en los interiores: que no cierre la app ni saque al mapa dejando la sala guardada | `StoryIntroScreen.kt`; `ZGS`; `NAV:436-438, 733, 1054-1058` | S | D-10, D-11 | Q-06 |
| **C-14** | Sacar las reglas de campaña a funciones puras con tests: cuándo se arma la escolta, cuándo hay asalto, cuándo se puede abrir el cómic de la M1, cuándo se completa la M2 | Nuevo `SH/domain/models/campaign/CampaignRules.kt`; tests en `shared/src/commonTest/kotlin/ovh/gabrielhuav/pow/domain/models/campaign/` | M | D-24. Evita que vuelvan D-07, D-08 y D-09 | — |
| **C-15** | Guardar los cómics pendientes o deducirlos al cargar | `APP/data/repository/SaveGameRepository.kt:22-137`; `VM/WorldMapSaveGame.kt:76-156, 175-287` | S o M | D-25 | — |
| **C-26** | Reintento de la M2 desde la fase en la que se falló | `VM/WorldMapSaveGame.kt:326-335`. La fase hay que leerla antes de `setStorySpawn`, que la pone a 0 (`VM/WorldMapCampaign.kt:40`), o deducirla del objetivo fallido. `resumeMission2Objective` (`VM/WorldMapMission2.kt:68-78`) vuelve a fijar el objetivo de una fase, pero no el punto de aparición, y las fases 1 y 5 se juegan en interiores | S o M | D-19 | Q-13 |

**Seguimiento (2026-12-22).** C-10 está hecho en el PR #216, con una regla distinta de la propuesta: mira
el objetivo activo y no «M1 completada». El objetivo va en el guardado, vale igual al rejugar la M1 y no
depende de D-29, así que no hizo falta C-28. La regla es la primera de C-14 (`CampaignRules`, con test).

- El cómic de salida de la ENCB contaba con que la escolta se armara con cualquier objetivo; ahora fija
  el de la M1 (`startMission1EscortCheckpoint`).
- `loadGame` suelta el objetivo y la ruta de la partida anterior antes de fijar el punto de aparición,
  porque el bucle del juego corre en otro hilo.
- Quien deje de seguir la M1, guarde y cargue ya no la recupera por acercarse a la ENCB: la vuelve a
  seguir desde el registro.
- Visto en el emulador [E]: las recetas R3 y R5 y una secundaria, cargadas junto a la ENCB, conservan su
  objetivo; la escolta de la M1 se arma al cargarla y al salir del cómic; cargar la M3 después de la
  escolta, sin cerrar la app, no deja la ruta roja; el brote de la M3 sale y su reintento sigue en la M3.
  No se vio rejugar la M1.
- **C-28, hecho en el mismo PR.** «NUEVA PARTIDA» llama a `resetProgressForNewGame` antes del primer
  guardado. Al reproducir D-29 con el arma y $777 se vio que también se heredaban la vida (empezaba con
  40) y el coche (empezaba conduciendo), así que se reinician con lo demás, junto con las estrellas [E].
  Mundo Libre no cambia: al entrar sin cerrar la app conserva la lista de misiones y el dinero.
  Repetida la prueba con el arreglo, la ranura nueva se guarda sin nada de eso y la anterior sigue igual [E].
- **C-09 y C-11, hechos en el mismo PR.** En el asalto la puerta del fondo del laboratorio 2 no se abre y
  el aviso manda al laboratorio 1. La regla mira si hay asalto y no «M1 completada», para no cerrarla al
  rejugar la M1. C-11 tenía que ir a la vez: al cargar en una sala que no fuera el lobby el juego no
  reconocía el asalto, la puerta habría seguido abierta y, sin evidencia, cerrarla dejaba al jugador
  atrapado. Ahora hay asalto en las cuatro salas (`CampaignRules`, con test). D-10 se trata en
  C-12, más abajo.
  Comprobado en el emulador: cargando el asalto en el laboratorio 2 la puerta no se abre y avisa; cargando
  en el laboratorio 1 hay infectados, se recoge la evidencia y la misión termina; en la M1 la puerta
  sigue abriendo el cómic. Sin probar: el recorrido entero desde el lobby (R1) y rejugar la M1.
- **C-12, hecho en el mismo PR.** El dueño pidió una salida en el lobby. Está en el portón de
  abajo, «Salir al mapa», y solo existe durante el asalto (`ZombieRoomCatalog.activeDoors`, con test); en la
  M1 el lobby sigue sin salida. Se conserva la M3 y se vuelve a entrar alejándose unos 30 m y regresando al
  objetivo, como ya estaba escrito. Como se sale justo encima del objetivo, un aviso lo explica. Al volver a
  entrar los infectados salen de nuevo. Comprobado en el emulador: salir, ver el aviso, alejarse y volver a
  entrar. Morir en cualquiera de las cuatro salas devuelve al lobby con toda la vida, como un punto de
  control: se pierde el camino, no la misión (`ZombieRoomCatalog.assaultCheckpoint`, con test).
- **C-13.** Atrás pregunta antes de salir en todos los cómics e interiores, y al confirmar usa la salida
  normal de la pantalla (`ConfirmLeaveOnBack`; en las salas del motor de interiores,
  `ZombieInteriorViewModel.onSystemBack`, que además detiene el juego mientras pregunta). En la ENCB de la
  M1 no hay salida al mapa, así que ahí guarda y vuelve al menú (`ZombieRoomCatalog.backLeadsToMap`, con
  test). En los cómics hace lo mismo que «< Volver». Comprobado en el emulador: el lobby de una partida
  nueva, el cómic de la intro y el de salida de la ENCB, el asalto y la pasada (b) de R12, donde la escena
  del brote ya empieza. Los demás cómics e interiores no se probaron ahí; `BotonAtrasTest` revisa que
  pregunten.

Orden de lo que queda: C-14 es el que evita que los fallos vuelvan: hoy la campaña solo tiene tests del modelo de guardado,
del catálogo y del gestor de misiones completadas
(`app/src/test/java/ovh/gabrielhuav/pow/data/repository/GameSaveDataTest.kt` y tres más), y ninguno cubre
empezar, cargar, reintentar ni rejugar. C-26 espera a su pregunta.

### Hito 2 · Los primeros minutos se entienden

| Id | Cambio | Archivos | Tamaño | Arregla | Decidir antes |
|---|---|---|---|---|---|
| **C-16** | Objetivos y pistas por sala en la ENCB | `ZGS:1158-1175`; `ZI/viewmodel/ZombieAmbientNpcs.kt`; `CAT:183-275`; `RES`, `CRES` | M | §2.3 | Q-01 a Q-04, Q-07 |
| **C-17** | Textos de campaña a recursos, en español e inglés | `Mission2.kt:162-194`; `VM/WorldMapMission2.kt`, `VM/WorldMapMission3.kt`, `VM/WorldMapSideMissions.kt`; `ZVM:780-799`; `SH/domain/models/ai/PrankedyManager.kt:102-139`; `SH/domain/models/campaign/StoryComicCatalog.kt` (el texto de los paneles); `APP/features/main_menu/ui/NewGameCharacterDialog.kt:64-66, 93`; `ME/ui/VendorMenuDialog.kt`; `RES`, `CRES` | M | D-12 | Q-05 |
| **C-18** | Limpieza: `ir_encb`, `buscar_pistas_escom`, versión exterior del rumor, textos sin uso, texto de desarrollador de la tienda y peatones de prueba | `Mission1.kt`; `SH/domain/models/campaign/MissionCatalog.kt:45, 114`; `NAV:421, 1030-1034`; `VM/WorldMapMissionLog.kt:91, 146, 237`; `VM/WorldMapMission2.kt:202-253`; `RES`; `ME/ui/VendorMenuDialog.kt:143-149`; `VM/WorldMapCampaignRouteNpcs.kt` | S cada una | D-15, D-26, D-27 | Q-08, Q-09, Q-36 |
| **C-19** | El «< Volver» de los cómics de misión pasa a decir «Saltar» | `StoryIntroScreen.kt:337`, eligiendo el texto según la secuencia: en el prólogo «Volver» sí vuelve (`NAV:440`); `RES:324-325` y `app/src/main/res/values-en/strings.xml:322-323` | S | §2.3 | — |
| **C-27** | La tienda del campus: cobrar siempre, o lo que se decida | `VM/WorldMapViewModel.kt:1753-1778`; el cobro ya existe con supervivencia (`VM/WorldMapSurvival.kt:700-725`) | S | D-16 | Q-35 |

Orden dentro del hito: C-19 no depende de nada más y C-27 solo espera a Q-35. C-17 conviene antes que
C-16, para que los textos nuevos de la ENCB nazcan ya como recursos. C-18 va al final. `ir_encb` no se
puede quitar sin más: es el objetivo con el que empieza la partida nueva y con el que se rejuega la M1
(`MissionCatalog.first`), donde sí guía al jugador hasta la ENCB. Quitarlo exige decir qué lo sustituye
(Q-09).

### Hito 3 · Una regla de contagio y una etapa del brote

| Id | Cambio | Archivos | Tamaño | Arregla | Decidir antes |
|---|---|---|---|---|---|
| **C-20** | Etapa del brote: función pura con test y primeras lecturas (eventos, densidad, campus, vendedores) | Nuevo `SH/domain/models/campaign/OutbreakStage.kt`; `VM/WorldMapDynamicEvents.kt:113-123`; `SH/domain/models/ai/NpcAiManager.kt:192-193, 211-212, 583-596`; `VM/WorldMapCampusLife.kt:89-95` | M | D-23, §7.3 | Q-25, Q-26, Q-37 |
| **C-21** | Una sola regla de contagio leída por los ocho sistemas, y una sola vida | Objeto nuevo junto a `SH/domain/models/survival/ZombieBiteRules.kt`; `VM/WorldMapCombat.kt:540-549`; `VM/WorldMapMission3.kt:45-47, 354-362`; `ZI/viewmodel/ZombieGameConstants.kt:17-19`; `ZI/viewmodel/ZombieGameTick.kt:54-61, 90-95`; `VM/WorldMapSurvival.kt:135-141, 299-318`; `ZI/viewmodel/ZombieGameState.kt:21` | L | §6.2, D-28 | Q-19 a Q-22, Q-24, Q-27 |
| **C-22** | Conversión de NPC y hordas fuera del apocalipsis, con tope propio | `NpcAiManager.kt:724-817`; `VM/WorldMapSurvival.kt:455-469` | M | D-22 | Q-20, Q-23 |

Orden dentro del hito: C-20 primero. Es el más pequeño y da valor solo, porque quita el mini-brote de
la etapa 0. Después C-21, que fija la regla. Al final C-22, que la aplica a los NPC y necesita la
incubación y el tope ya decididos.

### Hito 4 · Misión 4

| Id | Cambio | Archivos | Tamaño | Arregla | Decidir antes |
|---|---|---|---|---|---|
| **C-23** | Misión 4 completa | Nuevos `SH/domain/models/campaign/mission4/Mission4.kt` y `VM/WorldMapMission4.kt`; `SH/domain/models/campaign/MissionCatalog.kt:70-74`; rama nueva en `VM/WorldMapViewModel.kt:1087-1137`; `VM/WorldMapMissionLog.kt`; fase y reintento en `VM/WorldMapSaveGame.kt`; qué objetivos cuentan como misión al morir, `VM/WorldMapMisc.kt:63-73`; campo nuevo en `SaveGameRepository.kt`; bandera de cómic pendiente en `SH/features/map_exterior/viewmodel/WorldMapState.kt` y ruta en `NAV` con el patrón de `:793-816` (las secuencias ya existen, `StoryComicCatalog.kt:152-153`); `VM/WorldMapEconomy.kt:22-31`; `RES`, `CRES`; tests de catálogo y de guardado | L más arte | §7.6 | Q-28 a Q-31, Q-38 |
| **C-24** | Estado de Prankedy después de la M3 | `VM/WorldMapMission3.kt:226-241, 376-428`; `SaveGameRepository.kt` | S o M | D-20 | Q-15, Q-30 |
| **C-25** | El arma de la M3 pasa a ser un arma real, con munición | `NAV:1109`; `ZI/viewmodel/ZombieCombat.kt:120-125`; `SH/domain/models/survival/SurvivalWeapons.kt:36-37`; `VM/WorldMapMission3.kt:229` | M | D-21 | Q-18 |

Orden dentro del hito: C-24 y C-25 antes que C-23, porque la M4 arranca con el estado de Prankedy y
con el arma ya resueltos. C-23 necesita el hito 3 completo.

### Hito 5 · M5 en adelante, final y supervivencia

No se desglosa todavía: depende de Q-27, Q-28, Q-30 y Q-38, y de cómo quede el hito 3.

### Reglas que valen para todos los cambios

Son las de `09_CONVENTIONS_GOTCHAS.md` y `10_ARQUITECTURA_SEPARACION.md`:

- La lógica nueva del mundo va en un parcial `WorldMap*.kt` y los campos se quedan en la clase
  (`10` §4). No se recrea en la clase una función que ya vive en un parcial.
- Todo campo nuevo del guardado lleva valor por defecto (`10` §7, punto 4). C-15, C-23 y C-24 añaden
  campos.
- Nada de Android en `:shared` (`10` §7, punto 2). D-02 enseña lo que cuesta hacerlo a medias: la
  clase usa un reloj monótono (`CampaignEscortPolice.kt:10-11, 36`) y quien la llama le sigue pasando
  la hora del sistema (`VM/WorldMapCampaignPolice.kt:124`) [C].
- Sin asignaciones de memoria por cuadro en render ni en el bucle de NPC (`09` §6), y cada población
  nueva con su propio tope.
- Antes de dar un cambio por bueno: `./gradlew :app:assembleDebug :app:testDebugUnitTest
  :shared:testAndroidHostTest` y detekt (`10` §6).
- Los docs se actualizan en el mismo cambio (`09` §13): `CAMPAIGN/01` a `04`, `05_ZOMBIE_MINIGAME.md`,
  `07_OTHER_FEATURES.md` y el README público en inglés.

---

## 9. Preguntas para el dueño

Cada pregunta dice qué bloquea. Donde hay una recomendación, es eso: una recomendación. Los números
son identificadores, no un orden: Q-38 se añadió en la revisión y está en el grupo F.

### A. Arranque

| Id | Pregunta | Opciones | Bloquea |
|---|---|---|---|
| **Q-01** | ¿Quién es el jugador y por qué está en la ENCB al empezar? ¿Cambia algo según el personaje elegido? | Alumno de la ESCOM que fue por un trámite o una práctica; alumno que vio el alboroto y entró; alguien a quien Prankedy conoce. Recomendación: la primera, con una línea en el prólogo. Hoy el personaje solo cambia cuatro paneles | C-16 |
| **Q-02** | ¿Qué pasa entre el panel 8 (la policía se lleva a Prankedy) y el panel 10 (está en un casillero)? | Se soltó y volvió a esconderse; el panel 8 es lo que él temía que pasara; se redibuja el panel 8 | C-16, arte |
| **Q-03** | ¿Qué se investiga en la ENCB antes de encontrar a Prankedy? | Solo las llaves, como hoy; o pistas del derrame (la mesa, el guante roto, la investigadora) que el jugador examina | C-16 |
| **Q-04** | ¿Cuándo debe ver el jugador al primer infectado? | En la M2, como hoy; o una señal en la propia ENCB (alguien enfermo, no convertido) | C-16 |
| **Q-05** | ¿En qué idioma está el guion? | Español de México siempre, con la interfaz traducida; o todo traducible | C-17 |
| **Q-06** | **Respondida (2026-12-22): confirmar la salida.** ¿Qué hace el botón Atrás en un cómic y dentro de un interior? | Menú de pausa; confirmar salida; nada | C-13 |

### B. Misión 1

| Id | Pregunta | Opciones | Bloquea |
|---|---|---|---|
| **Q-07** | ¿Por qué busca la policía a Prankedy, por qué la ESCOM es «lugar seguro» y qué dificultad debe tener la escolta? | Lo buscan por la agresión del prólogo; por los daños del laboratorio; o porque ya saben del derrame. Sobre la dificultad: ¿quedarse quieto debe hacer perder? ¿son 70 s el margen deseado? | C-16; el ajuste fino de C-02 |
| **Q-08** | ¿Se quedan los 60 peatones de la ruta? | Quitarlos; o dejarlos como alumnos saliendo de clase, en menor número | C-18 |
| **Q-09** | ¿Qué se hace con `ir_encb`, con `buscar_pistas_escom` y con la versión exterior del rumor? | Quitarlos; o darles uso (por ejemplo, empezar la partida en la ESCOM y caminar a la ENCB). `ir_encb` hoy solo guía al rejugar la M1 o al volver a seguirla desde el registro: si se quita, hay que decir qué lo sustituye | C-18 |

### C. Misión 2

| Id | Pregunta | Opciones | Bloquea |
|---|---|---|---|
| **Q-10** | ¿Por qué se rinde la policía en el lobby? | Un temporizador, como hoy; o la radio los llama a la ENCB. Recomendación: la radio | Contenido de la M2 |
| **Q-11** | ¿Cómo llega la infección a la ESCOM? | Alguien que estuvo en la ENCB; un detenido que se convirtió bajo custodia; no se explica | Q-19, contenido |
| **Q-12** | Prankedy dice que en la mochila está «la evidencia de la broma». ¿Qué es exactamente y qué se hace con ella? | La grabación de la broma; material del laboratorio que Prankedy se llevó; nada importante. ¿Se esconde, se destruye o se entrega? Es la P-3 del doc de prompts | M2, M4, arte |
| **Q-13** | ¿El reintento vuelve a la fase en la que se falló? | Sí; o a la fase 1, como hoy | C-26 |
| **Q-14** | ¿Debe la M2 dar alguna decisión al jugador? | No; o una (encubrir a Prankedy o delatarlo, acercarse al brote o no) con efecto más adelante | Contenido |

### D. Misión 3

| Id | Pregunta | Opciones | Bloquea |
|---|---|---|---|
| **Q-15** | Si a Prankedy lo alcanzan en la M3, ¿qué pasa? ¿Y dónde está al terminar la misión? | Misión fallida; se convierte de verdad y la historia lo recoge; se quita la mecánica | C-24, Q-30 |
| **Q-16** | **Respondida (2026-12-22): la puerta está cerrada, se sale por el lobby y al morir se vuelve al lobby.** Durante el asalto, ¿qué hace la puerta del fondo del laboratorio 2, por dónde se sale y qué cuesta morir? | Puerta cerrada o salida al mapa. Morir: misión fallida, volver al lobby de la ENCB o revivir en el sitio como hoy | C-09, C-12 |
| **Q-17** | ¿Cómo es el sigilo del cordón? | Distancia y tiempo, como hoy; con cobertura y línea de visión; ¿se permite entrar en coche? | Contenido |
| **Q-18** | ¿El arma de la M3 es un arma del arsenal del exterior, con munición, y sirve en la calle? | Sí; o sigue siendo solo de interiores | C-25 |

### E. Reglas de contagio

| Id | Pregunta | Opciones | Bloquea |
|---|---|---|---|
| **Q-19** | ¿Cuál es el vector? | Solo mordida; mordida y contacto con fluidos; el compuesto original como caso aparte | C-21 |
| **Q-20** | ¿Cuánto tarda un NPC mordido en convertirse? | Segundos, como hoy; del orden de un minuto y visible; depende de la etapa | C-21, C-22 |
| **Q-21** | ¿El jugador puede infectarse en la campaña? ¿Qué pasa al acabar la incubación? | No; sí con síntomas que no matan; sí con desmayo y coste; sí con fin de partida en un modo difícil | C-21 |
| **Q-22** | ¿Morir cura la infección? | Sí, como hoy; no | C-21 |
| **Q-23** | ¿Policías y paramédicos se convierten? | No; sí desde cierta etapa (pide arte de infectados con uniforme) | C-22, arte |
| **Q-24** | ¿Un solo daño de mordida? ¿Y una sola vida para el mundo y los interiores (hoy el interior arranca siempre con 100, D-28)? | Daño: uno con multiplicadores declarados; o los valores por sistema. Vida: compartida; o separada, como hoy | C-21 |

### F. Estructura

| Id | Pregunta | Opciones | Bloquea |
|---|---|---|---|
| **Q-25** | ¿Qué hace avanzar la etapa del brote? | Solo las misiones; también el tiempo de juego; ambas con un mínimo por misión. Recomendación: solo las misiones, para que no haya que guardar nada nuevo | C-20 |
| **Q-26** | ¿En qué etapa está Mundo Libre? | Siempre en la 0; la de la partida de campaña; se elige al entrar | C-20 |
| **Q-27** | ¿Qué es la supervivencia respecto a la campaña? | Un modo aparte; la campaña la enciende al llegar a la etapa 4; es lo que se desbloquea al terminar | C-21, hito 5 |
| **Q-28** | ¿Cómo termina la campaña y de dónde sale la cura? | Evacuación; cura; caída | C-23, hito 5 |
| **Q-29** | ¿Cuántas misiones principales y secundarias tendrá la campaña completa? | Seis principales como en §7.6; menos; más | C-23, planificación |
| **Q-38** | ¿Vale la premisa propuesta en §7.1 y su tema, «nadie te cree hasta que es tarde»? | Sí; sí con cambios; otra | C-23; de la M5 en adelante |

### G. Reparto

| Id | Pregunta | Opciones | Bloquea |
|---|---|---|---|
| **Q-30** | ¿Cuál es el arco de Prankedy? | A, B o C de §7.4 | C-23, C-24, M5 y M6 |
| **Q-31** | ¿Qué papel tiene el Rey Grupero? | 1, 2, 3 o 4 de §7.5 | C-23, arte |
| **Q-32** | **Respondida en parte (2026-12-22): sí en el isométrico, y fuera de los peatones.** En el mapa 2D también (2026-12-23). Queda el hostil. ¿Un solo diseño de Prankedy, el de los paneles 1 a 15, para cómic, mapa 2D e isométrico? ¿Qué se hace con el Prankedy hostil del menú de desarrollador? | Unificar; o mantener los tres. Quitar el hostil; o darle un sitio en la historia | Sprites del mapa 2D |
| **Q-33** | ¿Quién es el hombre del polo azul del prólogo, y la investigadora es la paciente cero? | Son P-4 y P-5 del doc de prompts | Arte, Q-11 |
| **Q-34** | Prankedy y el Rey Grupero llevan nombres de creadores reales. ¿Hay algún límite acordado sobre cómo se les representa? | Condiciona los arcos B y C y los papeles 3 y 4 | Q-30, Q-31 |

### H. Coherencia

| Id | Pregunta | Opciones | Bloquea |
|---|---|---|---|
| **Q-35** | ¿Quién paga las recompensas y para qué sirve el dinero? | La tienda cobra siempre; se cambia dinero por suministros; se quita el dinero de la campaña | C-27 |
| **Q-36** | ¿Qué se hace con cada elemento de §7.8? | Quitar, justificar o dejar | C-18 |
| **Q-37** | ¿Qué funciones del Modo Desarrollador pasan a ser del juego? | El apocalipsis (como etapa 5), el modo zombi de los edificios (como etapa 4), el teletransporte a la misión | C-20 |

---

## 10. Correcciones a otros docs

Siguen pendientes, salvo la puerta «Salón 2009» de `CAMPAIGN/02`, que ya está corregida con C-01.
`CAMPAIGN/00` a `04` describen comportamiento y se actualizan junto con el código (`09` §13). El
contexto entra en el mismo PR que este documento y se deja como se escribió: es la foto de la que
parte el análisis, y estas son las diferencias.

**`MUNDO/CONTEXTO_MUNDO_Y_CAMPANA.md`**

| Dónde | Dice | El código hace |
|---|---|---|
| §8.1 | Bug probable; tras el cómic «el objetivo `m3_*` sigue activo»; el arreglo es cerrar la puerta | Confirmado y reproducido. El objetivo pasa a `escoltar_prankedy`. Cerrar la puerta no cubre cargar partida (§4) |
| §4.2, fila 5 | Edificio Principal → «Salón 2009» | La puerta no existe al ejecutar (D-01) |
| §4.2, fila 2 | El rumor está «en el lobby y también en el exterior» | En una partida normal corre la del lobby (§3.2) |
| §4.3, fila 3 | Al recoger la evidencia sales al mapa | Cierto. Entonces era la única salida prevista; ahora se sale también por el lobby (C-12) |
| §4.3, fila 2 | Prankedy se convierte y te caza | Cierto, pero no se guarda ni cambia nada (D-20) |
| §4.5 | `IntroPOW16..30` son placeholders | Del 16 al 29 son ilustraciones en otro estilo; solo el 30 es una tarjeta de texto (D-13) |
| §8.2 | Los vendedores no cobran | No cobran sin supervivencia (`VM/WorldMapViewModel.kt:1753-1778`); con ella sí (`VM/WorldMapSurvival.kt:700-725`) |
| §8.2 | El exterior no tiene ruta de render para granaderos y paramédicos | En isométrico hay hojas de granadero, paramédico y Prankedy, pero se reparten al azar (D-17) |
| — | No lo recoge | D-02, D-03, D-05, D-06, D-08, D-09, D-11, D-18 y D-29 |

**`CAMPAIGN/00_OVERVIEW.md`**: §3 dice 5 ranuras de guardado y son 7 (ya lo señala el contexto). §2
lista `ReyBromas` y `PepeRey` entre los personajes de la trama, pero se eliminaron como personajes
(`SH/features/map_exterior/ui/components/PlayerSkin.kt:201-203`).

**`CAMPAIGN/01_MISSION_1.md`**: §2.2 dice que el inventario tiene 1 espacio; son 2 (`ZGS:183`; la ruta
del lobby de la ENCB, `NAV:452-493`, no pasa otro valor). §2.4 atribuye `setStorySpawn(MISSION1_SPAWN)` a
`MainActivity`; está en `NAV:511`.

**`CAMPAIGN/02_MISSION_2.md`**: §1 sitúa las fases 2 a 4 «en la zona libre», cuando el rumor normal es en
el lobby; §2 da por hecha la puerta «Salón 2009» (D-01) y nombra los assets de misión como `.png` cuando
son `.webp` (`SH/domain/models/zombie/KeyDrop.kt:27`); y §1 y §6 dicen que las misiones se siguen desde
el registro y ya no arrancan solas, cuando la M2 y la M3 se encadenan
(`VM/WorldMapInteractions.kt:212-214`, `NAV:580-594`).

**`CAMPAIGN/03_MISSION_3.md`**: §3 dice que morir con un objetivo `m3_*` es misión fallida; dentro de
la ENCB se revive sin fallar (`ZVM:746-751`). §1 nombra la evidencia como `.png` y es `.webp`.

**Comentarios del código que ya no son ciertos**: `CAT:98-99` («La puerta existe SIEMPRE»);
`StoryComicCatalog.kt:96-97` (paneles 16 a 18 como «imágenes horizontales con recuadro blanco»);
`VM/WorldMapViewModel.kt:840-841` («Las Misiones 2 y 3 ya NO arrancan solas»).

---

## 11. Recetas de reproducción y evidencia

**Entorno.** Emulador `Medium_Phone_API_35`, APK de depuración de `main` @ `91db59e4`, idioma del
sistema en inglés, vista isométrica (la de fábrica) y modo supervivencia apagado (el de fábrica).

**Cómo se llega a cada punto.** La partida es un JSON por ranura,
`files/pow_campaign_save_<n>.json`, dentro de los datos de la app (ranuras manuales 3 a 7). En un APK
de depuración se escribe con `adb shell run-as ovh.gabrielhuav.pow`. Todas las recetas parten de este
JSON y cambian solo los campos de la tabla:

```json
{"schoolId":"escom","lat":19.5001588,"lon":-99.1450298,"health":100.0,"skin":"escomboy",
 "objectiveId":null,"objectiveDone":false,"interiorRoomId":null,"inventoryKeys":[],
 "lab1KeyFound":true,"mission2Phase":0,"mission3Phase":0,"hasFirearm":false,"playerMoney":0,
 "completedMissions":[],"saveType":"MANUAL","savedAt":1797710400000}
```

`lab1KeyFound: true` es el valor que deja una Misión 1 jugada de verdad (`NAV:487-490`).

| Receta | Campos que cambian | Pasos | Resultado observado |
|---|---|---|---|
| **R1** · D-07 (bug §8.1 del contexto) | `objectiveId: "m3_recuperar_evidencia"`, `interiorRoomId: "encb_lobby"`, `mission2Phase: 6`, `mission3Phase: 3`, `completedMissions: ["mission1","mission2"]` | Cargar. Caminar hasta la puerta del fondo del laboratorio 2 y pulsar X | Cómic de la M1 y mapa con la escolta de la M1. Autoguardado con `mission3Phase: 0` |
| **R2** · D-09 | Como R1, con `interiorRoomId: "encb_lab1"` | Cargar | Laboratorio 1 sin infectados y sin evidencia, con el letrero «Investigate what happened» |
| **R3** · D-08 | `lat: 19.5016588`, `objectiveId: "m3_ir_encb"`, `mission2Phase: 6`, `mission3Phase: 1`, `completedMissions` como R1 | Cargar, sin tocar nada | El objetivo pasa a «Take Prankedy to the ESCOM gate» en el primer tick |
| **R4** · D-08 | Como R3, con `lat: 19.5025588` (fuera del radio) | Cargar y caminar hacia la ENCB | El objetivo de la M3 se sustituye al cruzar el radio de 0,002° |
| **R5** · D-08 | `lat: 19.5016588`, `mission2Phase: 6`, `mission3Phase: 4`, `hasFirearm: true`, las tres misiones completadas | Cargar | Aparecen la ruta y el objetivo de la escolta con la campaña ya terminada |
| **R6** · D-01 | `lat: 19.504603`, `lon: -99.145985`, `objectiveId: "m2_recuperar_mochila"`, `interiorRoomId: "za_edificio"`, `mission2Phase: 5`, `completedMissions: ["mission1"]` | Cargar y recorrer el Edificio Principal | Tres puertas (lobby, estacionamiento y cafetería). Ningún aviso «Salón 2009» |
| **R7** · D-02, D-03, D-05 | `lat: 19.50102`, `lon: -99.14421`, `objectiveId: "escoltar_prankedy"` | Cargar y no tocar nada | Tejado tapando al jugador; vida de 100 a 0 en unos 10 s; «BUSTED» a los 21 s y «MISSION FAILED» a los 24 s. Prankedy no se ve aunque el registro lo sitúa junto al jugador |
| **R8** · D-18 | Como R7, con `TUTORIAL_EXTERIOR_SEEN` en `false` en `shared_prefs/pow_game_settings.xml` | Cargar y no tocar nada | Aviso «Controls tutorial» a los 8 s; debajo, la vida baja de 100 a 0 y sale «MISSION FAILED» sin que el aviso se cierre |
| **R9** · D-04, D-11, D-12 | Ninguno: partida nueva desde el menú | Jugar hasta el Lobby de la ENCB y pulsar Atrás | Diálogo de personaje en español, texto del cómic sin recuadro, la app se cierra |
| **R10** · D-10 | Como R1 | Cargar y pulsar el botón Atrás del sistema en el lobby de la ENCB. Después, Atrás otra vez y «Back to Menu» | Pasa al mapa sin diálogo, con el objetivo de la escolta (D-08). El autoguardado conserva `interiorRoomId: 'encb_lobby'` y `mission3Phase: 3` |
| **R11** · D-29 | Ninguno: sigue a R10 sin cerrar la app | En el menú: «NEW GAME», personaje, una ranura manual vacía y pasar el cómic | La ranura nueva se guarda con `completedMissions: ['mission1','mission2']` y `mission2Phase: 6` |
| **R12** · D-11 | `lat: 19.50410`, `lon: -99.14614`, `objectiveId: "m2_pista_brote"`, `mission2Phase: 3`, `completedMissions: ["mission1"]`. En las pasadas (b) y (c), además `interiorRoomId: "lobby_campus"` | Tres pasadas, cerrando la app entre una y otra. (a) Cargar y esperar. (b) Cargar y pulsar el botón Atrás del sistema. (c) Cargar y salir por la puerta del lobby («SALIR AL MAPA (X)») | (a) y (c): el jugador queda a 15 m del punto del brote, la escena empieza sola (en (c), a los 5 s de salir) y la M2 pasa a la fase 4 en algo más de medio minuto (36 s en (c)). (b): mismo sitio y mismo objetivo en pantalla, pero en más de minuto y medio no hay escena ni cambio de fase, tampoco al acercarse a 5 m del punto. El reloj del juego avanza y el jugador se mueve |

Sobre R7: en un tercer intento, caminando unos 45 m al este hasta campo abierto y quedándose quieto
allí, la misión no falló en más de tres minutos. El fallo es seguro si el jugador se queda en el punto
de aparición, no en cualquier sitio: los policías se mueven por la red de calles
(`CampaignEscortPolice.kt:344-371`) y allí no llegaron al contacto [T]. No se midió si un jugador que
echa a andar de inmediato por la calle los deja atrás.

**Capturas.** Las capturas de estas reproducciones no se versionan, para no engordar el repositorio.
Se entregaron al dueño en la sesión, agrupadas en seis hojas de contacto.

**Lo que queda sin comprobar en el emulador.** Todo lo marcado [T]. Lo principal: D-15, D-22, D-24, D-25
y D-28; el bug §8.1 del contexto en una M3 jugada de corrido, sin cargar partida (§4.3); de la pausa de
D-11, todo salvo la M2 (R12): la M3, las secundarias, los eventos ambientales, la vida del campus y la
supervivencia se leyeron en el código, y no se probó que se destrabe al salir de otro interior; el
reintento de la persecución de la M1; la escolta guardada lejos de la ENCB (§3.1); la versión exterior
del rumor; los interiores `gen_*`; el cruce del cordón de la M3 en coche; la causa de D-05; y el primer infectado de §2.2 y los tiempos de §2.4.
