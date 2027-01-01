#!/usr/bin/env bash
# Una sola compilación a la vez en este árbol: dos Gradle juntos se borran las clases uno al otro.
#   compilar.sh <argumentos de gradlew>     espera su turno hasta 9 min y luego compila; si sale 75, no le tocó: reintenta
# El turno guarda el número de proceso; si su dueño ya no vive, se toma.
set -u
R="$(cd "$(dirname "$0")/../../.." && pwd)"; D="$R/tools/mundo3d/salida/turno_gradle"; mkdir -p "$(dirname "$D")"
for _ in $(seq 1 108); do
  if mkdir "$D" 2>/dev/null; then
    echo $$ > "$D/pid"; trap 'rm -f "$D/pid"; rmdir "$D" 2>/dev/null' EXIT
    cd "$R" && ./gradlew "$@"; exit $?
  fi
  p=$(cat "$D/pid" 2>/dev/null); if [ -n "$p" ] && ! kill -0 "$p" 2>/dev/null; then rm -f "$D/pid"; rmdir "$D" 2>/dev/null; fi
  sleep 5
done
echo "Otra compilación sigue en marcha: haz otra cosa y reintenta."; exit 75
