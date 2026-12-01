#!/usr/bin/env bash
# Banc de test visuel : installe l'APK de debug sur l'émulateur en cours,
# fait varier résolution, densité et taille de police, prend une capture réelle
# de l'accueil et du tiroir, et vérifie IDs, zones tactiles et débordements.
set -u

PKG=com.optimum.nissanlauncher
APK=app/build/outputs/apk/debug/app-debug.apk
API=$(adb shell getprop ro.build.version.sdk | tr -d '\r')
OUT="ui-report/api$API"
mkdir -p "$OUT"
REPORT="$OUT/rapport.md"
FAILS=0

echo "# API $API" > "$REPORT"
echo "" >> "$REPORT"

adb install -r -g "$APK" || { echo "Installation impossible" >> "$REPORT"; exit 1; }

# Accès aux notifications : le widget musique s'affiche dans son état réel
adb shell cmd notification allow_listener "$PKG/$PKG.MediaListenerService" >/dev/null 2>&1 || true

# PackageManager : le launcher doit être candidat à l'écran d'accueil
{
  echo "## Écran d'accueil disponible (PackageManager)"
  echo '```'
  adb shell cmd package query-activities -a android.intent.action.MAIN -c android.intent.category.HOME 2>/dev/null \
    | grep -E "packageName=|name=" | head -20 \
    || adb shell pm resolve-activity -a android.intent.action.MAIN -c android.intent.category.HOME 2>/dev/null
  echo '```'
  echo ""
  echo "| Configuration | Résultat |"
  echo "|---|---|"
} >> "$REPORT"

# résolution:densité  (800×480 / 1024×600 / 1280×720, plusieurs densités)
CONFIGS="800x480:160 800x480:213 800x480:240 1024x600:160 1024x600:213 1024x600:240 1280x720:160 1280x720:240 1280x720:320"
FONTS="1.0 1.3"

for cfg in $CONFIGS; do
  SIZE=${cfg%%:*}; DPI=${cfg##*:}
  W=${SIZE%%x*}; H=${SIZE##*x}
  adb shell wm size "$SIZE"
  adb shell wm density "$DPI"
  for FONT in $FONTS; do
    TAG="${SIZE}_${DPI}dpi_font${FONT}"
    LABEL="$SIZE · ${DPI} dpi ($(( W * 160 / DPI ))×$(( H * 160 / DPI )) dp) · police ×$FONT"
    adb shell settings put system font_scale "$FONT"
    adb shell am force-stop "$PKG"
    adb logcat -c
    adb shell am start -W -n "$PKG/.MainActivity" >/dev/null
    sleep 3

    # Accueil
    adb exec-out screencap -p > "$OUT/home_$TAG.png"
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml "$OUT/home_$TAG.xml" >/dev/null 2>&1
    python3 scripts/ui_check.py "$OUT/home_$TAG.xml" "$DPI" "$W" "$H" home "Accueil · $LABEL" >> "$REPORT" \
      || FAILS=$((FAILS + 1))

    # Tiroir : appui sur btnApps (coordonnées lues dans le dump)
    XY=$(python3 - "$OUT/home_$TAG.xml" <<'PY'
import re, sys, xml.etree.ElementTree as ET
for n in ET.parse(sys.argv[1]).getroot().iter("node"):
    if n.get("resource-id", "").endswith(":id/btnApps"):
        a, b, c, d = map(int, re.findall(r"\d+", n.get("bounds")))
        print((a + c) // 2, (b + d) // 2)
        break
PY
)
    if [ -n "$XY" ]; then
      adb shell input tap $XY
      sleep 2
      adb exec-out screencap -p > "$OUT/drawer_$TAG.png"
      adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      adb pull /sdcard/ui.xml "$OUT/drawer_$TAG.xml" >/dev/null 2>&1
      python3 scripts/ui_check.py "$OUT/drawer_$TAG.xml" "$DPI" "$W" "$H" drawer "Tiroir · $LABEL" >> "$REPORT" \
        || FAILS=$((FAILS + 1))
      adb shell input keyevent 4
    else
      echo "| Tiroir · $LABEL | ❌ bouton Applications introuvable |" >> "$REPORT"
      FAILS=$((FAILS + 1))
    fi

    # Plantages éventuels
    if adb logcat -d -b crash | grep -q "$PKG"; then
      adb logcat -d -b crash > "$OUT/crash_$TAG.txt"
      echo "| $LABEL | ❌ plantage, voir crash_$TAG.txt |" >> "$REPORT"
      FAILS=$((FAILS + 1))
    fi
  done
done

adb shell settings put system font_scale 1.0
adb shell wm size reset
adb shell wm density reset

echo "" >> "$REPORT"
echo "**Configurations avec anomalie : $FAILS**" >> "$REPORT"
cat "$REPORT"
# Le job ne doit pas échouer : le rapport et les captures sont le livrable.
exit 0
