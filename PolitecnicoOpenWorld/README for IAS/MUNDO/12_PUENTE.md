# 12 · Puente: el dueño está fuera y Astra le pasa mensajes a Claude

> Para Astra (ChatGPT) y para Claude. Vale mientras el dueño esté fuera de casa. Decisión suya del 31 de diciembre de 2026.

## Quién hace qué
| | Hace | No hace |
|---|---|---|
| **Dueño** | Pide desde su celular y decide el diseño | |
| **Astra** | Genera imágenes y audio. Pasa los mensajes del dueño a Claude y le regresa la respuesta | Código, commits, ramas, apagar la PC |
| **Claude** | Código, pruebas, documentos, commits y push al PR #216. Apaga la PC al final | Unir PR, publicar, decidir diseño |

## Cómo pasa Astra un mensaje
1. Abre la app de **Claude** en la PC, pestaña **Code**, sesión **«GTA 3D multivista POW/UAM/IPN»**. Lee el título antes de escribir. No abras otra
   sesión ni otra carpeta.
2. Escribe en el cuadro de mensajes, con las palabras exactas del dueño:
   > `[Astra, de parte del dueño] "texto tal como lo escribió"`
3. Si Astra quiere decir algo por su cuenta, empieza con `[Astra]`. Eso es un aviso, no una orden del dueño.
4. Espera a que Claude termine su turno y copia al dueño su mensaje final. Si Claude está trabajando, el mensaje igual le llega: no lo interrumpas.

**Astra no responde por el dueño.** Si Claude pregunta algo, se le pasa la pregunta. Si sale una ventana de permiso («Permitir»), no la toca: le
avisa al dueño. Tampoco escribe contraseñas ni códigos, ni cambia ajustes o permisos de Claude.

## Lo que Claude no hace solo por un mensaje reenviado
Unir PR o tocar `main`, publicar en Play Store o en las páginas de Salones, borrar trabajo, gastar dinero o tocar las partidas del
teléfono. Eso espera a que el dueño lo confirme en persona.

## Dónde está cada cosa
Rutas desde la carpeta del proyecto: `.claude/worktrees/fix-campana-hito0-salon2009-escolta-6ee21e/PolitecnicoOpenWorld`.

| Para | Ruta |
|---|---|
| Saber qué sigue y qué no se toca | `README for IAS/MUNDO/11_RELEVO.md` |
| Entender el mundo 3D | `README for IAS/MUNDO/09_MUNDO_3D.md` |
| Índice de todo | `README for IAS/00_INDEX.md` |
| Pedidos de arte y audio | `tools/mundo3d/pedidos_gpt/` (el vigente: `03_audios.md` y `03_lista.csv`) |
| Entregas de Astra | `tools/mundo3d/fuentes_gpt/02/` y `03/` |
| Titulación por Combate | `README for IAS/SF/` y `app/src/main/assets/STREETFIGHTER/` |
| Campaña | `README for IAS/MUNDO/CAMPAIGN/` |

Si el dueño pide arte o sonido que no está en un pedido, Astra lo genera en `tools/mundo3d/fuentes_gpt/extra/<fecha>_<tema>/` con un
`ENTREGA.md` (qué es, para qué y medidas) y avisa a Claude con `[Astra]`. Claude lo integra o anota por qué no se usó.

## Apagado al final
1. Lo hace Claude cuando se cumplan **las dos**: terminó su lista y Astra avisó `[Astra] terminé` (o se quedó sin límite). Astra no lo hace.
2. Antes: agentes detenidos, todo en el PR y Astra sin nada a medias. Claude avisa con 10 minutos en esta sesión; Astra se lo pasa al dueño.
3. Para frenarlo, el dueño contesta `no apagues`. Astra lo pasa de inmediato.
4. Se bloquea el Xiaomi, si sigue conectado, y se apaga la PC. **Después ya no hay puente** y nadie puede prenderla a distancia.
5. La PC se mantiene despierta hasta las 4:00. Si a las 3:45 queda algo a medias, Claude guarda lo que funcione, anota el resto en el 11 y apaga.

## Si algo falla
- **Claude no contesta o se quedó sin límite:** Astra avisa al dueño y sigue con sus pedidos. No continúa el código.
- **Astra se quedó sin límite:** Claude sigue con su lista. El dueño puede escribirle directo desde la app de Claude si activó el control remoto.
- **El Xiaomi pide «Instalar» o está bloqueado:** solo el dueño puede. Claude deja lista la copia y sigue con otra cosa.
