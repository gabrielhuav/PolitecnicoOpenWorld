# QA — persistir los widgets de caché y FPS

**Rama:** `feature/settings-persist-widgets`
**Antes:** `main` en `60660008`. **Después:** esta rama.
**Dispositivo:** emulador Medium_Phone, Android 17 / API 37, arm64, 1080×2400, build `assembleDebug` local (JDK 21, Gradle 9.5.0), idioma del sistema en inglés.

**Pasos:** Settings → Interface → bajar hasta los widgets → apagar **Cache widget** y encender **FPS widget** → cerrar la app por completo (force-stop) → abrirla y volver a Settings → Interface.
**Esperado:** los dos interruptores conservan el valor elegido, igual que Zoom, Speedometer y Coordinates.

| Antes (main) | Después (esta rama) |
|---|---|
| ![antes, cambiado](antes-1-cambiado.png) | ![después, cambiado](despues-1-cambiado.png) |
| Tras tocar los interruptores: Cache apagado y FPS encendido. | Igual. |
| ![antes, al reabrir](antes-2-al-reabrir.png) | ![después, al reabrir](despues-2-al-reabrir.png) |
| **Se perdieron:** Cache vuelve a encendido y FPS a apagado. | **Se conservan:** Cache apagado y FPS encendido. |

**Pruebas automáticas:** `SettingsViewModelWidgetsTest` (4 casos) y PR Quality Gate verde en el fork.
**Límite:** no se verificó el efecto de los widgets dentro del mundo abierto (requiere ubicación y mapa); solo el ajuste y su persistencia.
