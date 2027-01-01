#!/usr/bin/env bash
# Las mismas vistas siempre, para comparar antes y después: bash tools/mundo3d/telefono/recorrido.sh <carpeta dentro de salida> [desde] [hasta]
# Con el juego ya en Mundo Libre. Usa TEL=<serie>. Cada renglón: nombre x z mirar hora vista coche
set -u
cd "$(dirname "$0")/../../.." || exit 1
D=$1; A=${2:-1}; B=${3:-99}; n=0; mkdir -p "tools/mundo3d/salida/$D"
while read -r nombre x z mirar hora vista coche; do
  [ -z "$nombre" ] && continue
  n=$((n + 1)); { [ "$n" -lt "$A" ] || [ "$n" -gt "$B" ]; } && continue
  bash tools/mundo3d/telefono/pow.sh esc --es calidad "${CALIDAD:-ALTA}" --es coche "$coche" --es estrellas 0 --es x "$x" --es z "$z" --es mirar "$mirar" --es hora "$hora" --es vista "$vista" < /dev/null
  sleep "${ESPERA:-5}"; bash tools/mundo3d/telefono/pow.sh foto "$D/$nombre" > /dev/null < /dev/null
done <<'VISTAS'
01_plaza_dia 440 -10 20 13 TERCERA no
02_plaza_tarde 440 -10 20 19 TERCERA no
03_calle_dia 416 40 180 13 TERCERA no
04_calle_noche 416 40 180 22 TERCERA no
05_puestos 405 45 0 10 TERCERA no
06_avenida_coche 425 -50 180 13 TERCERA SEDAN
07_primera_persona 430 -5 300 16 PRIMERA no
08_desde_arriba 430 -5 0 13 CHINATOWN no
09_campus_pista 0 0 0 9 TERCERA no
10_campus_edificio -60 60 90 12 TERCERA no
11_campus_tarde 120 -60 200 18 TERCERA no
12_casas_dia -500 300 45 12 TERCERA no
13_casas_coche -700 -450 135 17 TERCERA VOCHO
14_barrio_noche 650 400 90 21 TERCERA no
15_techumbre 438 61 188 15 TERCERA no
16_avenida_larga -280 -250 90 11 TERCERA no
VISTAS
