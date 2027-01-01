#!/usr/bin/env bash
# Turno del emulador: varios agentes lo comparten y solo uno puede instalar, mover la cámara o tomar fotos a la vez.
# pow.sh lo pide solo: cada uso aparta o alarga 4 minutos a nombre de $TURNO (o «anonimo»). A mano:
#   turno.sh tomar <nombre> [minutos]   espera hasta 50 s; si sale 1, haz otra cosa y vuelve a intentar
#   turno.sh soltar <nombre>            lo deja libre
#   turno.sh quien                      dice quién lo tiene y cuánto le queda
# Un turno vence solo, por si su dueño se cae sin soltarlo.
set -u
D="$(cd "$(dirname "$0")/.." && pwd)/salida/turno_emulador"; mkdir -p "$(dirname "$D")"
vence() { local v; v=$(cat "$D/vence" 2>/dev/null); echo "${v:-0}"; }
quien() { cat "$D/quien" 2>/dev/null; }
case "${1:-quien}" in
  tomar)
    hasta=$(( $(date +%s) + ${3:-20} * 60 ))
    for _ in 1 2 3 4 5 6 7 8 9 10; do
      if [ "$(quien)" = "$2" ]; then [ "$(vence)" -lt "$hasta" ] && echo "$hasta" > "$D/vence"; exit 0; fi
      if [ -d "$D" ] && [ "$(vence)" -lt "$(date +%s)" ]; then rm -f "$D/vence" "$D/quien"; rmdir "$D" 2>/dev/null; fi
      if mkdir "$D" 2>/dev/null; then echo "$hasta" > "$D/vence"; echo "$2" > "$D/quien"; exit 0; fi
      sleep 5
    done
    echo "El emulador lo tiene «$(quien)» $(( ($(vence) - $(date +%s)) / 60 + 1 )) min más: haz otra cosa y vuelve a intentar."; exit 1 ;;
  soltar) [ "$(quien)" = "$2" ] && { rm -f "$D/vence" "$D/quien"; rmdir "$D"; }; exit 0 ;;
  quien) if [ -d "$D" ]; then echo "$(quien), le quedan $(( ($(vence) - $(date +%s)) / 60 )) min"; else echo libre; fi ;;
esac
