#!/usr/bin/env bash
# Emulator smoke test: installs the debug APK, seeds a favourite, walks through the
# main screens, simulates GPS movement into the alert radius and captures screenshots.
set -u
PKG=com.miparada.app
OUT=smoke
APK=app/build/outputs/apk/debug/app-debug.apk
mkdir -p "$OUT"
FAIL=0

log() { echo "[smoke] $*" | tee -a "$OUT/smoke.log"; }
shot() { adb exec-out screencap -p > "$OUT/$1.png"; log "screenshot $1"; }
geo() { adb emu geo fix "$2" "$1" >/dev/null; log "gps -> $1,$2"; }   # geo LAT LON
dump_ui() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml "$OUT/ui.xml" >/dev/null 2>&1; }
find_text() {
  dump_ui
  python3 - "$1" "$OUT/ui.xml" <<'PY'
import re, sys
want, path = sys.argv[1], sys.argv[2]
xml = open(path, encoding="utf-8").read()
for m in re.finditer(r"<node [^>]*>", xml):
    n = m.group(0)
    t = re.search(r' text="([^"]*)"', n)
    d = re.search(r' content-desc="([^"]*)"', n)
    if (t and want in t.group(1)) or (d and want in d.group(1)):
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
        if b:
            x1, y1, x2, y2 = map(int, b.groups())
            print((x1 + x2) // 2, (y1 + y2) // 2)
            break
PY
}
tap_text() {
  local xy; xy=$(find_text "$1")
  if [ -z "$xy" ]; then log "NOT FOUND: $1"; FAIL=1; return 1; fi
  adb shell input tap $xy; log "tap '$1' at $xy"
}
expect_text() {
  if [ -n "$(find_text "$1")" ]; then log "OK: '$1' on screen"; else log "MISSING: '$1'"; FAIL=1; fi
}

log "installing"
adb install -r "$APK" | tee -a "$OUT/smoke.log"
for p in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION POST_NOTIFICATIONS; do adb shell pm grant $PKG android.permission.$p; done
adb shell appops set $PKG USE_FULL_SCREEN_INTENT allow || true
adb shell dumpsys deviceidle whitelist +$PKG >/dev/null || true
adb shell settings put secure location_mode 3 || true

# Start at Puerta del Sol, Madrid; the favourite is Cibeles (~930 m away).
geo 40.4169 -3.7035
adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 4; adb shell am force-stop $PKG

NOW=$(($(date +%s) * 1000))
cat > "$OUT/seed.json" <<JSON
{"favorites":[{"id":"f1","label":"Casa","icon":"home","place":{"name":"Cibeles","address":"Plaza de Cibeles, Madrid","lat":40.4193,"lon":-3.6930}},
 {"id":"f2","label":"Trabajo","icon":"work","place":{"name":"Atocha","address":"Madrid","lat":40.4066,"lon":-3.6892}}],
 "trips":[{"id":"t1","origin":"Atocha","destination":{"name":"Gran Vía","address":"Madrid","lat":40.4200,"lon":-3.7050},
   "startedAt":$((NOW - 90000000)),"endedAt":$((NOW - 89000000)),"distanceM":2300,"status":"COMPLETED"},
  {"id":"t2","origin":"Moncloa","destination":{"name":"Plaza de España","address":"Madrid","lat":40.4233,"lon":-3.7122},
   "startedAt":$((NOW - 3600000)),"endedAt":$((NOW - 3000000)),"distanceM":1800,"status":"CANCELLED"}],
 "settings":{"name":"Alex"}}
JSON
adb push "$OUT/seed.json" /data/local/tmp/seed.json >/dev/null
adb shell chmod 644 /data/local/tmp/seed.json
adb shell "run-as $PKG sh -c 'mkdir -p files && cp /data/local/tmp/seed.json files/data.json'" && log "seeded data"

geo 40.4169 -3.7035
adb shell am start -W -n $PKG/.MainActivity >/dev/null
sleep 25
shot 01-inicio
expect_text "Alex"

tap_text "Nuevo destino"; sleep 15
shot 02-elegir-destino
tap_text "Buscar parada o dirección"; sleep 1
adb shell input text "Atocha"; sleep 8
shot 03-busqueda
adb shell input keyevent 4; sleep 1; adb shell input keyevent 4; sleep 2

tap_text "Casa"; sleep 15
shot 04-viaje
expect_text "Cibeles"

geo 40.4180 -3.6985; sleep 8
geo 40.4186 -3.6962; sleep 8
geo 40.4190 -3.6948; sleep 10
shot 05-alarma
expect_text "Tu parada"

tap_text "Ya voy"; sleep 3
tap_text "Viajes"; sleep 3
shot 06-viajes
tap_text "Ajustes"; sleep 3
shot 07-ajustes
tap_text "Oscuro"; sleep 2
tap_text "Inicio"; sleep 12
shot 08-inicio-oscuro

adb logcat -d -b crash > "$OUT/crash.log" || true
if [ -s "$OUT/crash.log" ]; then log "CRASHES FOUND:"; head -40 "$OUT/crash.log" | tee -a "$OUT/smoke.log"; FAIL=1; else log "no crashes"; fi
adb logcat -d | grep -i -E "miparada|maplibre|AndroidRuntime" | tail -200 > "$OUT/app.log" || true
log "result: $([ $FAIL = 0 ] && echo PASS || echo FAIL)"
exit 0
