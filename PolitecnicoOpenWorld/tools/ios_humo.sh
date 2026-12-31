#!/usr/bin/env bash
# ─────────────────────────────────────────────────────────────────────────────
# 🍏 PRUEBA DE HUMO: la app de verdad peleando sola en un simulador, para ver que NO SE CIERRA.
#
#   bash tools/ios_humo.sh <UDID del simulador ya encendido> <POW.app Debug> <carpeta de evidencia>
#
# La app juega sola (AutojuegoDePrueba.kt): 3 contra 3, IA contra IA con remates, pausa, salir al menú y
# volver a entrar. Mientras tanto este script la manda a segundo plano y la trae de vuelta.
#
# Sale 1 si POW se cierra, si al volver es otro proceso, si deja la marca POW-CRASH (FallosIos.kt), si
# hay un informe de cierre (.ips), si pasa del tope de memoria o si no llegó a terminar los combates.
#
# ⚠️ El simulador NO cierra las apps por memoria como un iPhone: por eso aquí se mide y se compara.
# Por qué se cerraba y de dónde sale el tope: README for IAS/09 §14.
# ─────────────────────────────────────────────────────────────────────────────
set -euo pipefail

SIM=$1; APP=$2; OUT=$3
MINUTOS=${MINUTOS:-8}
# Combates que tienen que terminar en ese tiempo. En una Mac rápida, el 3 contra 3 acaba a los 2 min, el de
# IA contra IA (con remates) a los 3,5 y el tercero a los 6,5: dos deja margen para las Mac lentas de GitHub.
COMBATES=${COMBATES:-2}
MEMORIA_MAX_MB=${MEMORIA_MAX_MB:-700}
FONDO=${FONDO:-12}                   # segundos en segundo plano: el cierre de la 1.0 (2) tardaba 10
ID=ovh.gabrielhuav.POW
INFORMES=${INFORMES:-$HOME/Library/Logs/DiagnosticReports}
# La RAM que ve el simulador es la de la computadora, así que el perfil de iPhone viejo hay que pedirlo.
# MEMORIA_JUSTA=NO prueba el de los iPhone de 4 GB o más.
ARGUMENTOS=(-SF_AUTOJUEGO YES -DEVELOPER_MODE YES -SF_MEMORIA_JUSTA "${MEMORIA_JUSTA:-YES}")

mkdir -p "$OUT"
touch "$OUT/inicio"
rm -f "$OUT/memoria.csv"
MAX=0

registro() {
  # Filtrar por este proceso es obligatorio: `log show` guarda su propia línea de comandos (la búsqueda
  # se encontraría a sí misma) y los combates de una prueba anterior contarían como de esta.
  xcrun simctl spawn "$SIM" log show --last "$((MINUTOS + 5))m" --style compact \
    --predicate "processID == $PID AND (eventMessage CONTAINS 'POW-CRASH' OR eventMessage CONTAINS 'POW-HUMO')" \
    > "$OUT/registro.log" || true
}
fallo() {
  echo "::error::$1"
  xcrun simctl io "$SIM" screenshot "$OUT/fallo.png" > /dev/null 2>&1 || true
  sleep 5 # el .ips tarda en escribirse
  find "$INFORMES" -name 'POW-*.ips' -newer "$OUT/inicio" -exec cp {} "$OUT/" \; 2>/dev/null || true
  registro
  cat "$OUT/registro.log"
  exit 1
}
abrir() { xcrun simctl launch "$SIM" "$ID" "${ARGUMENTOS[@]}" | awk '{print $NF}'; }
vivo() { kill -0 "$PID" 2>/dev/null || fallo "POW se cerró $1"; }
medir() {
  local mb
  mb=$(footprint -p "$PID" 2>/dev/null \
    | awk '$1 == "phys_footprint:" { v = $2; if ($3 == "KB") v /= 1024; if ($3 == "GB") v *= 1024; printf "%d", v }') || true
  [ -n "$mb" ] || return 0
  echo "$SECONDS,$mb" >> "$OUT/memoria.csv"
  if [ "$mb" -gt "$MAX" ]; then MAX=$mb; fi
}

xcrun simctl terminate "$SIM" "$ID" 2>/dev/null || true
xcrun simctl install "$SIM" "$APP"
PID=$(abrir)
echo "POW jugando sola $MINUTOS min en $SIM (proceso $PID)"

SECONDS=0
FIN=$((MINUTOS * 60))
SALIDA=60
while [ "$SECONDS" -lt "$FIN" ]; do
  sleep 2
  vivo "en primer plano, a los $SECONDS s"
  medir
  if [ "$SECONDS" -ge "$SALIDA" ]; then
    xcrun simctl io "$SIM" screenshot "$OUT/a-los-$SECONDS-s.png" > /dev/null 2>&1 || true
    xcrun simctl launch "$SIM" com.apple.Preferences > /dev/null
    sleep "$FONDO"
    vivo "en segundo plano, a los $SECONDS s"
    NUEVO=$(abrir)
    [ "$NUEVO" = "$PID" ] || fallo "POW se había cerrado en segundo plano, a los $SECONDS s"
    SALIDA=$((SECONDS + 75))
  fi
done

registro
if grep -q 'POW-CRASH' "$OUT/registro.log"; then fallo "el registro trae POW-CRASH"; fi
if [ -n "$(find "$INFORMES" -name 'POW-*.ips' -newer "$OUT/inicio" 2>/dev/null)" ]; then
  fallo "quedó un informe de cierre de POW"
fi
TERMINADOS=$(grep -c 'POW-HUMO combate' "$OUT/registro.log" || true)
[ "$TERMINADOS" -ge "$COMBATES" ] || fallo "solo terminó $TERMINADOS combates de $COMBATES: algo se quedó colgado"
[ "$MAX" -gt 0 ] || fallo "no se pudo medir la memoria"
[ "$MAX" -le "$MEMORIA_MAX_MB" ] || fallo "POW llegó a $MAX MB (máximo $MEMORIA_MAX_MB)"
xcrun simctl terminate "$SIM" "$ID" || true
echo "Humo correcto: $TERMINADOS combates, el mismo proceso de principio a fin y $MAX MB como máximo"
