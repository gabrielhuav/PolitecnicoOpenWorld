#!/usr/bin/env bash
# ─────────────────────────────────────────────────────────────────────────────
# 🍏 GUARDA: APIs de "razón requerida" del binario de iOS contra PrivacyInfo.xcprivacy.
#
# POR QUÉ EXISTE: App Store Connect escanea el binario al subirlo y, si usa una API de
# "razón requerida" (fechas de archivos, espacio en disco, tiempo desde el arranque,
# teclados activos, UserDefaults) que el manifiesto no declara, manda el aviso ITMS-91053
# y la subida no sirve. El framework de Kotlin es ESTÁTICO: trae dentro SQLite (Room),
# Skia e ICU, así que el binario usa APIs que nadie escribió a mano en este repo.
# Medido el 2026-11-21: stat/fstat/lstat (SQLite, Skia, ICU) y statfs/fstatfs (SQLite).
#
# Uso:  tools/check_ios_required_reason_apis.sh <ruta>/POW.app
#       (compila antes Release; para el simulador hace falta ARCHS=arm64, ver doc 14)
# Sale 1 si al manifiesto del .app le falta alguna categoría, 0 si cubre todo.
# Solo lee: no toca el proyecto. Necesita las herramientas de Xcode (nm, otool, plutil).
# ─────────────────────────────────────────────────────────────────────────────
set -uo pipefail

APP="${1:-}"
if [ -z "$APP" ] || [ ! -d "$APP" ]; then
  echo "Uso: $0 <ruta>/POW.app" >&2
  exit 2
fi

BIN="$APP/$(/usr/libexec/PlistBuddy -c 'Print :CFBundleExecutable' "$APP/Info.plist" 2>/dev/null || echo POW)"
MANIFEST="$APP/PrivacyInfo.xcprivacy"
if [ ! -f "$BIN" ]; then echo "❌ No existe el binario $BIN" >&2; exit 2; fi
if [ ! -f "$MANIFEST" ]; then echo "❌ El .app NO trae PrivacyInfo.xcprivacy" >&2; exit 1; fi

IMPORTS="$(nm -u "$BIN" 2>/dev/null)"
SELECTORS="$(otool -v -s __TEXT __objc_methname "$BIN" 2>/dev/null)"
DECLARED="$(plutil -p "$MANIFEST" | grep -o 'NSPrivacyAccessedAPICategory[A-Za-z]*' | sort -u)"

# categoría | símbolos C o constantes (nm -u, regex) | selectores de ObjC (regex)
REGLAS=(
  "FileTimestamp|^_(stat|fstat|fstatat|lstat|getattrlist|getattrlistbulk|fgetattrlist|getattrlistat)$|_NSFileCreationDate$|_NSFileModificationDate$|_NSURLContentModificationDateKey$|_NSURLCreationDateKey$|(^|[^A-Za-z])(creationDate|modificationDate|fileModificationDate)$"
  "DiskSpace|^_(statfs|statvfs|fstatfs|fstatvfs)$|_NSFileSystemFreeSize$|_NSFileSystemSize$|_NSURLVolume(AvailableCapacity|AvailableCapacityForImportantUsage|AvailableCapacityForOpportunisticUsage|TotalCapacity)Key$|attributesOfFileSystemForPath:error:"
  "SystemBootTime|^_mach_absolute_time$|systemUptime"
  "ActiveKeyboards|activeInputModes"
  "UserDefaults|_OBJC_CLASS_\\\$_NSUserDefaults$"
)

FALTAN=0
for regla in "${REGLAS[@]}"; do
  categoria="${regla%%|*}"
  patron="${regla#*|}"
  usos="$( { echo "$IMPORTS"; echo "$SELECTORS" | awk '{print $NF}'; } | grep -E "$patron" | sort -u | tr '\n' ' ')"
  if [ -n "$usos" ]; then
    if echo "$DECLARED" | grep -qx "NSPrivacyAccessedAPICategory$categoria"; then
      echo "✅ $categoria declarada — el binario usa: $usos"
    else
      echo "❌ $categoria FALTA en el manifiesto — el binario usa: $usos"
      FALTAN=1
    fi
  elif echo "$DECLARED" | grep -qx "NSPrivacyAccessedAPICategory$categoria"; then
    echo "ℹ️  $categoria declarada aunque el binario ya no la usa (no hace daño)"
  fi
done

if [ "$FALTAN" -ne 0 ]; then
  echo ""
  echo "Agrega la categoría con su razón en iosApp/POW/PrivacyInfo.xcprivacy y vuelve a compilar."
  echo "Razones: https://developer.apple.com/documentation/bundleresources/describing-use-of-required-reason-api"
  exit 1
fi
echo "Manifiesto completo para este binario."
