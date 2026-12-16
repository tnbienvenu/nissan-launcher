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

# Applications factices (Maps, Waze, VLC, YouTube, Chrome, « Nissan Média ») : les favoris
# de démonstration et leurs icônes automatiques apparaissent comme sur l'AI Box.
for STUB in stubs/build/outputs/apk/*/debug/*.apk; do
  [ -f "$STUB" ] && adb install -r "$STUB" >/dev/null
done

adb install -r -g "$APK" || { echo "Installation impossible" >> "$REPORT"; exit 1; }

# Nissan Launcher devient l'écran d'accueil par défaut, et le launcher d'origine de l'émulateur
# est désactivé : sinon il peut reprendre la main ou afficher « … ne répond pas » par-dessus.
adb shell cmd package set-home-activity "$PKG/.MainActivity" >/dev/null 2>&1 || true
for STOCK in com.google.android.apps.nexuslauncher com.android.launcher3; do
  adb shell pm disable-user --user 0 "$STOCK" >/dev/null 2>&1 || true
done
adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 || true
adb shell input keyevent 3
sleep 2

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
CONFIGS="800x480:160 800x480:240 1024x600:160 1024x600:213 1280x720:240 1280x720:320"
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
      sleep 3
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

# ---------- Les 6 thèmes × jour/nuit (préférences écrites via run-as, APK de debug) ----------
{
  echo ""
  echo "## Thèmes (jour / nuit)"
  echo ""
  echo "| Configuration | Résultat |"
  echo "|---|---|"
} >> "$REPORT"
adb shell settings put system font_scale 1.0

set_prefs() {  # $1 = ancien thème v1.4 (doit être ignoré : test de migration), $2 = jour|nuit
  adb shell am force-stop "$PKG"
  printf '<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map>\n    <string name="theme">%s</string>\n    <string name="day_night">%s</string>\n</map>\n' "$1" "$2" \
    | adb shell "run-as $PKG sh -c 'mkdir -p shared_prefs && cat > shared_prefs/launcher.xml'"
}

snap() {  # $1 = nom du fichier
  adb exec-out screencap -p > "$OUT/$1.png"
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml "$OUT/$1.xml" >/dev/null 2>&1
}

# 800×480 compact (240 dpi) · 800×480 (160 dpi) · 1024×600 (160 dpi) · 1280×720 (240 dpi, proche de l'AI Box)
for cfg in 800x480:240 800x480:160 1024x600:160 1280x720:240; do
  SIZE=${cfg%%:*}; DPI=${cfg##*:}; W=${SIZE%%x*}; H=${SIZE##*x}
  adb shell wm size "$SIZE"
  adb shell wm density "$DPI"
  sleep 3  # laisser l'écran se redessiner après le changement de résolution (sinon 1re capture noire)
  for THEME in ios_glass; do  # v2.0 : une seule interface ; ancienne valeur « ios_glass » conservée pour tester la migration
    for MODE in jour nuit; do
      TAG="cockpit_${MODE}_${SIZE}_${DPI}dpi"
      set_prefs "$THEME" "$MODE"
      adb logcat -c
      adb shell am start -W -n "$PKG/.MainActivity" >/dev/null
      sleep 4
      snap "$TAG"
      python3 scripts/ui_check.py "$OUT/$TAG.xml" "$DPI" "$W" "$H" home "Cockpit $MODE · $SIZE · ${DPI} dpi" >> "$REPORT" \
        || FAILS=$((FAILS + 1))
      if adb logcat -d -b crash | grep -q "$PKG"; then
        adb logcat -d -b crash > "$OUT/crash_$TAG.txt"
        echo "| $TAG | ❌ plantage, voir crash_$TAG.txt |" >> "$REPORT"
        FAILS=$((FAILS + 1))
      fi
    done
  done
done

# ---------- Écrans secondaires (1280×720, 240 dpi) ----------
{
  echo ""
  echo "## Tiroir, menus et sélecteur d'icônes"
  echo ""
} >> "$REPORT"
adb shell wm size 1280x720
adb shell wm density 240
tap() {  # $1 = dump, $2 = id|text, $3 = valeur ; renvoie 1 si introuvable
  XY=$(python3 scripts/ui_tap.py "$1" "$2" "$3")
  [ -n "$XY" ] || return 1
  adb shell input tap $XY
}
for THEME in jour nuit; do
  set_prefs ntg_chrome "$THEME"
  adb shell am start -W -n "$PKG/.MainActivity" >/dev/null
  sleep 3
  snap "${THEME}_home"
  # Tiroir d'applications
  if tap "$OUT/${THEME}_home.xml" id btnApps; then sleep 3; snap "${THEME}_drawer"
    echo "- ${THEME}_drawer.png : tiroir d'applications" >> "$REPORT"
    # Clavier : la recherche doit rester visible (pas de saisie plein écran en paysage)
    if tap "$OUT/${THEME}_drawer.xml" id search; then sleep 3; snap "${THEME}_drawer_clavier"
      echo "- ${THEME}_drawer_clavier.png : recherche avec le clavier ouvert" >> "$REPORT"; adb shell input keyevent 4; sleep 1; fi
    adb shell input keyevent 4; sleep 1; fi
  # Carte plein écran
  if tap "$OUT/${THEME}_home.xml" id btnMapFull; then sleep 6; snap "${THEME}_carte_plein_ecran"
    echo "- ${THEME}_carte_plein_ecran.png : carte OpenStreetMap plein écran" >> "$REPORT"; adb shell input keyevent 4; sleep 2; fi
  # Menu Paramètres puis sélecteur de thème
  if tap "$OUT/${THEME}_home.xml" id btnSettings; then sleep 2; snap "${THEME}_settings"
    echo "- ${THEME}_settings.png : menu Paramètres" >> "$REPORT"
    if tap "$OUT/${THEME}_settings.xml" text "Modifier l"; then sleep 2; snap "${THEME}_edit_home"
      echo "- ${THEME}_edit_home.png : modifier l'accueil" >> "$REPORT"; adb shell input keyevent 4; sleep 1
    else adb shell input keyevent 4; sleep 1; fi
    if tap "$OUT/${THEME}_home.xml" id btnSettings; then sleep 2
      adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml "$OUT/_menu.xml" >/dev/null 2>&1
      if tap "$OUT/_menu.xml" text "Changer les applications"; then sleep 2; snap "${THEME}_changer_applis"
        echo "- ${THEME}_changer_applis.png : changer les applications et le lecteur audio" >> "$REPORT"; adb shell input keyevent 4; sleep 1
        tap "$OUT/${THEME}_home.xml" id btnSettings; sleep 2
        adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml "$OUT/_menu.xml" >/dev/null 2>&1
      fi
      if tap "$OUT/_menu.xml" text "Diagnostic"; then sleep 3; snap "${THEME}_diagnostic"
        echo "- ${THEME}_diagnostic.png : écran Diagnostic" >> "$REPORT"; adb shell input keyevent 4; sleep 1
      else adb shell input keyevent 4; sleep 1; fi
    fi
  fi
  # Domicile non défini : la saisie s'ouvre
  if tap "$OUT/${THEME}_home.xml" id btnHome; then sleep 2; snap "${THEME}_domicile"
    echo "- ${THEME}_domicile.png : saisie de l'adresse Domicile" >> "$REPORT"; adb shell input keyevent 4; sleep 1; adb shell input keyevent 4; sleep 1
  fi
  # Appui long sur le 1er favori → menu de personnalisation → grille d'icônes
  XY=$(python3 scripts/ui_tap.py "$OUT/${THEME}_home.xml" id favIcon)
  if [ -n "$XY" ]; then
    set -- $XY
    adb shell input swipe "$1" "$2" "$1" "$2" 1200
    sleep 2; snap "${THEME}_edit_menu"
    echo "- ${THEME}_edit_menu.png : menu de personnalisation" >> "$REPORT"
    if tap "$OUT/${THEME}_edit_menu.xml" text "Choisir une icône"; then sleep 2; snap "${THEME}_icon_grid"
      echo "- ${THEME}_icon_grid.png : grille des icônes (début)" >> "$REPORT"
      # défilement dans la grille : de la 2e rangée (« Bluetooth ») vers le titre de la boîte
      FROM=$(python3 scripts/ui_tap.py "$OUT/${THEME}_icon_grid.xml" text "Bluetooth")
      TO=$(python3 scripts/ui_tap.py "$OUT/${THEME}_icon_grid.xml" text "Choisir une icône")
      if [ -n "$FROM" ] && [ -n "$TO" ]; then
        set -- $FROM $TO
        adb shell input swipe "$1" "$2" "$1" "$4" 600; sleep 2; snap "${THEME}_icon_grid_2"
        adb shell input swipe "$1" "$2" "$1" "$4" 600; sleep 2; snap "${THEME}_icon_grid_3"
        adb shell input swipe "$1" "$2" "$1" "$4" 600; sleep 2; snap "${THEME}_icon_grid_4"
      fi
      echo "- ${THEME}_icon_grid_2/3.png : grille des icônes (suite)" >> "$REPORT"
      adb shell input keyevent 4; sleep 1
    else
      echo "- ⚠️ ${THEME} : entrée « Choisir une icône » introuvable" >> "$REPORT"; adb shell input keyevent 4
    fi
  else
    echo "- ⚠️ ${THEME} : aucune tuile favorite trouvée" >> "$REPORT"
  fi
done
if adb logcat -d -b crash | grep -q "$PKG"; then
  adb logcat -d -b crash > "$OUT/crash_secondaires.txt"
  echo "- ❌ plantage, voir crash_secondaires.txt" >> "$REPORT"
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
