#!/usr/bin/env bash
# Compilar, probar y ver el mundo 3D en un teléfono conectado (Git Bash, desde la carpeta que tiene gradlew).
#   bash tools/mundo3d/telefono/pow.sh todo        pruebas de los dos módulos + detekt + APK .prueba (≈1 a 2 min)
#   bash tools/mundo3d/telefono/pow.sh instalar    copia e instala; una persona toca «Instalar» en el teléfono
#   bash tools/mundo3d/telefono/pow.sh abrir       abre el juego y entra a Mundo Libre
#   bash tools/mundo3d/telefono/pow.sh esc --es x 404 --es z 40 --es mirar 0 --es hora 9 --es vista TERCERA
#   bash tools/mundo3d/telefono/pow.sh foto calle  captura en tools/mundo3d/salida/calle.png
#   bash tools/mundo3d/telefono/pow.sh log         fps, avisos y cierres de la app
# Con más de un aparato conectado: TEL=<número de serie> antes del comando.
set -u
export MSYS_NO_PATHCONV=1
cd "$(dirname "$0")/../../.." || exit 1
SDK="${ANDROID_HOME:-$(cygpath -u "$LOCALAPPDATA")/Android/Sdk}"; S=tools/mundo3d/salida; PKG=ovh.gabrielhuav.pow.prueba
APK=app/build/outputs/apk/debug/app-debug.apk; mkdir -p "$S"
adbx() { if [ -n "${TEL:-}" ]; then "$SDK/platform-tools/adb.exe" -s "$TEL" "$@"; else "$SDK/platform-tools/adb.exe" -d "$@"; fi; }
libre() { adbx shell dumpsys window | grep -q "isKeyguardShowing=false"; }
O=${1:-}; shift || true
# El emulador se comparte entre agentes: si lo tiene otro, aquí se espera o se avisa (turno.sh). Pon tu nombre en TURNO.
case "${TEL:-}:$O" in emulator-*:instalar|emulator-*:abrir|emulator-*:esc|emulator-*:foto) bash tools/mundo3d/telefono/turno.sh tomar "${TURNO:-anonimo}" 4 || exit 3;; esac
case "$O" in
todo)
  (cd .. && ./detekt-cli-1.23.8/bin/detekt-cli --config PolitecnicoOpenWorld/config/detekt/detekt.yml --build-upon-default-config \
    --input PolitecnicoOpenWorld/app/src/main/java,PolitecnicoOpenWorld/shared/src/commonMain/kotlin \
    --baseline PolitecnicoOpenWorld/config/detekt/baseline.xml > "PolitecnicoOpenWorld/$S/detekt.log" 2>&1); d=$?
  ./gradlew -I tools/mundo3d/telefono/prueba.init.gradle --parallel --continue :app:testDebugUnitTest :shared:testAndroidHostTest :app:assembleDebug --console=plain -q > "$S/compila.log" 2>&1; g=$?
  echo "detekt $d, gradle $g (0 = bien). Detalle en $S/detekt.log y $S/compila.log"; grep -n "^e: \|FAILED\|What went wrong" -A 1 "$S/compila.log" | head -30; [ $((d + g)) = 0 ];;
instalar)
  # Candado: `assembleDebug` a secas sale con el id de la Play Store y borraría las partidas del dueño.
  P=$("$(ls -d "$SDK"/build-tools/*/ | tail -1)aapt2.exe" dump packagename "$APK" | tr -d '\r')
  [ "$P" = "$PKG" ] || { echo "ALTO: el APK es $P, no $PKG"; exit 1; }
  libre || { echo "El teléfono está bloqueado: lo desbloquea su dueño."; exit 1; }
  adbx push "$APK" /data/local/tmp/pow3d.apk | tail -1 && adbx shell pm install -r /data/local/tmp/pow3d.apk;;
abrir)
  adbx shell am force-stop $PKG; adbx logcat -c; adbx shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; sleep 10
  # Botón «Mundo Libre» en una pantalla de 2460×1080, acostada o parada.
  if adbx shell dumpsys window displays | grep -q "cur=1080x"; then adbx shell input tap 541 885; else adbx shell input tap 1800 165; fi; sleep 18;;
esc) adbx shell am broadcast -a ovh.gabrielhuav.pow.DEBUG_SCENARIO -p $PKG --es name mundo3d "$@" >/dev/null;;
foto) adbx exec-out screencap -p > "$S/${1:-foto}.png"; echo "$S/${1:-foto}.png";;
log) adbx logcat -d -s Mundo3d Mundo3dGL AndroidRuntime DebugScenario | tail -25; echo "cierres: $(adbx logcat -d | grep -c 'FATAL EXCEPTION')";;
*) sed -n 2,10p "$0";;
esac
