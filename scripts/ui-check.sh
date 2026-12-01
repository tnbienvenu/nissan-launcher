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

# Orientation figée : sans cela certains émulateurs restent en portrait
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 0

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

# ---------- Les 6 thèmes (préférences écrites via run-as, APK de debug) ----------
{
  echo ""
  echo "## Thèmes"
  echo ""
  echo "| Configuration | Résultat |"
  echo "|---|---|"
} >> "$REPORT"
adb shell settings put system font_scale 1.0
for cfg in 1024x600:160 800x480:240; do
  SIZE=${cfg%%:*}; DPI=${cfg##*:}; W=${SIZE%%x*}; H=${SIZE##*x}
  adb shell wm size "$SIZE"
  adb shell wm density "$DPI"
  for THEME in ntg_chrome mbux_sapphire obsidian glacier ios_glass samsung_aurora; do
    TAG="theme_${THEME}_${SIZE}_${DPI}dpi"
    adb shell am force-stop "$PKG"
    printf '<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map>\n    <string name="theme">%s</string>\n</map>\n' "$THEME" \
      | adb shell "run-as $PKG sh -c 'mkdir -p shared_prefs && cat > shared_prefs/launcher.xml'"
    adb shell am start -W -n "$PKG/.MainActivity" >/dev/null
    sleep 3
    adb exec-out screencap -p > "$OUT/$TAG.png"
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml "$OUT/$TAG.xml" >/dev/null 2>&1
    python3 scripts/ui_check.py "$OUT/$TAG.xml" "$DPI" "$W" "$H" home "Thème $THEME · $SIZE · ${DPI} dpi" >> "$REPORT" \
      || FAILS=$((FAILS + 1))
  done
done

# ---------- Menu d'édition : appui long sur la 1re tuile favorite ----------
adb shell wm size 1024x600
adb shell wm density 160
adb shell am force-stop "$PKG"
adb shell am start -W -n "$PKG/.MainActivity" >/dev/null
sleep 3
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
adb pull /sdcard/ui.xml "$OUT/edit_home.xml" >/dev/null 2>&1
XY=$(python3 - "$OUT/edit_home.xml" <<'PY'
import re, sys, xml.etree.ElementTree as ET
for n in ET.parse(sys.argv[1]).getroot().iter("node"):
    if n.get("resource-id", "").endswith(":id/favIcon"):
        a, b, c, d = map(int, re.findall(r"\d+", n.get("bounds")))
        print((a + c) // 2, (b + d) // 2)
        break
PY
)
if [ -n "$XY" ]; then
  set -- $XY
  adb shell input swipe "$1" "$2" "$1" "$2" 1200   # appui long
  sleep 2
  adb exec-out screencap -p > "$OUT/edit_menu.png"
  echo "| Menu d'édition (appui long) | capture edit_menu.png |" >> "$REPORT"
  adb shell input keyevent 4
else
  echo "| Menu d'édition | ⚠️ aucune tuile trouvée |" >> "$REPORT"
fi
if adb logcat -d -b crash | grep -q "$PKG"; then
  adb logcat -d -b crash > "$OUT/crash_themes.txt"
  echo "| Thèmes / édition | ❌ plantage, voir crash_themes.txt |" >> "$REPORT"
  FAILS=$((FAILS + 1))
fi

adb shell settings put system font_scale 1.0
adb shell wm size reset
adb shell wm density reset

echo "" >> "$REPORT"
echo "**Configurations avec anomalie : $FAILS**" >> "$REPORT"
cat "$REPORT"
# Le job ne doit pas échouer : le rapport et les captures sont le livrable.
exit 0
