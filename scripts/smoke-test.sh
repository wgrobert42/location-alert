#!/usr/bin/env bash
# Emulator smoke test: installs the debug APK, seeds a favourite, walks through the
# main screens, simulates GPS movement into the alert radius and captures screenshots.
set -u
PKG=com.miparada.app
OUT=smoke
APK=app/build/outputs/apk/qa/app-qa.apk
mkdir -p "$OUT"
FAIL=0

log() { echo "[smoke] $*" | tee -a "$OUT/smoke.log"; }
shot() { adb exec-out screencap -p > "$OUT/$1.png"; log "screenshot $1"; }
# geo LAT LON — sent a few times, as a real GPS keeps reporting
geo() { for i in 1 2 3; do adb emu geo fix "$2" "$1" >> "$OUT/geo.log" 2>&1; sleep 1; done; log "gps -> $1,$2"; }
dump_ui() {
  rm -f "$OUT/ui.xml"
  for attempt in 1 2 3 4; do
    local out; out=$(adb shell uiautomator dump /sdcard/ui.xml 2>&1)
    if echo "$out" | grep -q "dumped to"; then adb pull /sdcard/ui.xml "$OUT/ui.xml" >/dev/null 2>&1; return 0; fi
    log "ui dump attempt $attempt failed: $out"
    sleep 3
  done
  return 1
}
find_text() {
  dump_ui || return 0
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
# tap_text TEXT [FALLBACK_X FALLBACK_Y]
dismiss_system_dialogs() {
  local w; w=$(find_text "isn't responding")
  if [ -n "$w" ]; then
    local x; x=$(find_text "Wait")
    [ -n "$x" ] && adb shell input tap $x && log "dismissed a system 'not responding' dialog"
  fi
}
tap_text() {
  dismiss_system_dialogs
  local xy; xy=$(find_text "$1")
  if [ -z "$xy" ] && [ $# -ge 3 ]; then xy="$2 $3"; log "using fallback position for '$1'"; fi
  if [ -z "$xy" ]; then log "NOT FOUND: $1"; FAIL=1; return 1; fi
  adb shell input tap $xy; log "tap '$1' at $xy"
}
front() { adb shell am start -n $PKG/.MainActivity >/dev/null 2>&1; sleep 3; }
tap_xy() { adb shell input tap "$1" "$2"; log "tap $3 at $1 $2"; }
# Bottom bar slots on a 1080 px wide screen: Inicio, Favoritos, +, Viajes, Ajustes
TAB_Y=2205
expect_text() {
  if [ -n "$(find_text "$1")" ]; then log "OK: '$1' on screen"; else log "MISSING: '$1'"; FAIL=1; fi
}

# Emulator system dialogs ("X isn't responding") would block every tap: hide them.
adb shell settings put global hide_error_dialogs 1 || true
adb shell settings put secure anr_show_background 0 || true

log "installing"
adb install -r "$APK" | tee -a "$OUT/smoke.log"
for p in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION POST_NOTIFICATIONS; do adb shell pm grant $PKG android.permission.$p; done
adb shell appops set $PKG USE_FULL_SCREEN_INTENT allow || true
adb shell appops set $PKG SYSTEM_ALERT_WINDOW allow || true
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

tap_text "Nuevo destino"; sleep 25
shot 02-elegir-destino
tap_text "Buscar parada o dirección" 620 205; sleep 2
adb shell input text "Atocha"; sleep 10
shot 03-busqueda
adb shell input keyevent 4; sleep 2        # hide the keyboard
tap_text "Volver" 80 205; sleep 3          # leave the picker without closing the app
front

tap_text "Casa"; sleep 12
expect_text "Cibeles"
# Drive towards Cibeles with a fix every second: the bus should glide along.
for p in "40.4171 -3.7027" "40.4173 -3.7019" "40.4175 -3.7011" "40.4177 -3.7003" "40.4179 -3.6995"; do
  set -- $p; adb emu geo fix "$2" "$1" >> "$OUT/geo.log" 2>&1; sleep 1
done
shot 04-viaje-autobus
for p in "40.4181 -3.6987" "40.4183 -3.6979"; do
  set -- $p; adb emu geo fix "$2" "$1" >> "$OUT/geo.log" 2>&1; sleep 1
done
shot 04b-viaje-autobus-movido
# Home screen during the trip: the map card should show the bus too.
tap_text "Volver" 80 205; sleep 4
shot 04c-inicio-durante-viaje
tap_text "Ver viaje"; sleep 4

# Leave the app (as if watching another app) and arrive: the alarm must cover the screen.
adb shell input keyevent 3; sleep 3
geo 40.4186 -3.6962; sleep 3
geo 40.4190 -3.6948; sleep 8
shot 05-alarma-sobre-otras-apps
expect_text "Tu parada"
sleep 2
shot 05b-alarma-animada
tap_text "Ya voy" 540 2190; sleep 4

front
tap_xy 756 $TAB_Y Viajes; sleep 4
shot 06-viajes
expect_text "Cibeles"
tap_xy 972 $TAB_Y Ajustes; sleep 4
shot 07-ajustes
tap_text "Oscuro"; sleep 2
tap_xy 108 $TAB_Y Inicio; sleep 10
shot 08-inicio-oscuro

adb logcat -d -b crash > "$OUT/crash.log" || true
if [ -s "$OUT/crash.log" ]; then log "CRASHES FOUND:"; head -40 "$OUT/crash.log" | tee -a "$OUT/smoke.log"; FAIL=1; else log "no crashes"; fi
adb logcat -d -s MiParada:V Mbgl:V Mbgl-GeoJsonSource:V > "$OUT/miparada.log" || true
adb logcat -d | grep -i -E "AndroidRuntime|LocationManagerService|GnssLocationProvider|FusedLocation" | tail -200 > "$OUT/app.log" || true
log "result: $([ $FAIL = 0 ] && echo PASS || echo FAIL)"
exit 0
