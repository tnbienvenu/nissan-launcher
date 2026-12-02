#!/usr/bin/env python3
"""Génère les icônes vectorielles « chrome 3D » du launcher (res/drawable/ic_*.xml).

Chaque forme est rendue en couches compatibles API 24 :
  1. ombre portée (couleur du thème)
  2. base (couleur du thème : ?attr/nlIconBase, nlIconAccent ou nlOnAccent)
  3. dégradé chromé à couleurs FIXES (blanc / noir translucides) : reflet haut,
     ligne d'horizon sombre, reflet bas — donne l'aspect métal poli
  4. arête sombre fine pour le relief
Les ?attr ne sont jamais placés dans un dégradé (sûr sur Android 7).

Usage : python3 scripts/gen_icons.py   (réécrit les fichiers)
"""
from pathlib import Path

OUT = Path(__file__).resolve().parent.parent / "app/src/main/res/drawable"

CHROME = [  # (position, couleur ARGB) — métal poli avec horizon
    (0.00, "#B3FFFFFF"),
    (0.44, "#26FFFFFF"),
    (0.50, "#66000814"),
    (0.60, "#26000814"),
    (0.86, "#0DFFFFFF"),
    (1.00, "#59FFFFFF"),
]


def chrome_overlay(d, y0, y1, fill_type=None):
    ft = f' android:fillType="{fill_type}"' if fill_type else ""
    stops = "\n".join(
        f'                <item android:offset="{o}" android:color="{c}" />' for o, c in CHROME
    )
    return f'''    <path android:pathData="{d}"{ft}>
        <aapt:attr name="android:fillColor">
            <gradient android:type="linear" android:startX="0" android:startY="{y0}" android:endX="0" android:endY="{y1}">
{stops}
            </gradient>
        </aapt:attr>
    </path>'''


def solid(d, color, fill_type=None):
    ft = f' android:fillType="{fill_type}"' if fill_type else ""
    return f'    <path android:fillColor="{color}"{ft} android:pathData="{d}" />'


def edge(d, fill_type=None):
    ft = f' android:fillType="{fill_type}"' if fill_type else ""
    return (f'    <path android:fillColor="#00000000"{ft} android:strokeColor="#59000814" '
            f'android:strokeWidth="0.3" android:strokeLineJoin="round" android:pathData="{d}" />')


def shadow(d, fill_type=None):
    ft = f' android:fillType="{fill_type}"' if fill_type else ""
    return (f'    <group android:translateY="0.7">\n'
            f'        <path android:fillColor="?attr/nlIconShadow"{ft} android:pathData="{d}" />\n'
            f'    </group>')


def metal(d, color, y0, y1, fill_type=None):
    """Une forme métallique complète (base + chrome + arête)."""
    return "\n".join([solid(d, color, fill_type), chrome_overlay(d, y0, y1, fill_type), edge(d, fill_type)])


def write(name, title, layers, size=24, shadow_paths=()):
    body = "\n".join([shadow(d, ft) for d, ft in shadow_paths] + layers)
    xml = f'''<?xml version="1.0" encoding="utf-8"?>
<!-- {title} — chrome 3D (généré par scripts/gen_icons.py, ne pas éditer à la main) -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="{size}dp" android:height="{size}dp"
    android:viewportWidth="24" android:viewportHeight="24">
{body}
</vector>
'''
    (OUT / f"{name}.xml").write_text(xml, encoding="utf-8")


BASE, ACC, ON_ACC, DARK = "?attr/nlIconBase", "?attr/nlIconAccent", "?attr/nlOnAccent", "?attr/nlButtonBottom"

# ---------------------------------------------------------------- tracés
P = {
    "play": "M8,5v14l11,-7z",
    "pause": "M6,19h4V5H6v14zM14,5v14h4V5h-4z",
    "prev": "M6,6h2v12H6zM9.5,12l8.5,6V6z",
    "next": "M6,18l8.5,-6L6,6v12zM16,6v12h2V6h-2z",
    "add": "M19,13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z",
    "close": "M19,6.41L17.59,5 12,10.59 6.41,5 5,6.41 10.59,12 5,17.59 6.41,19 12,13.41 17.59,19 19,17.59 13.41,12z",
    "apps": ("M4,8h4V4H4v4zM10,20h4v-4h-4v4zM4,20h4v-4H4v4zM4,14h4v-4H4v4zM10,14h4v-4h-4v4z"
             "M16,4v4h4V4h-4zM10,8h4V4h-4v4zM16,14h4v-4h-4v4zM16,20h4v-4h-4v4z"),
    "gear": ("M19.14,12.94c0.04,-0.3 0.06,-0.61 0.06,-0.94c0,-0.32 -0.02,-0.64 -0.07,-0.94l2.03,-1.58"
             "c0.18,-0.14 0.23,-0.41 0.12,-0.61l-1.92,-3.32c-0.12,-0.22 -0.37,-0.29 -0.59,-0.22l-2.39,0.96"
             "c-0.5,-0.38 -1.03,-0.7 -1.62,-0.94L14.4,2.81c-0.04,-0.24 -0.24,-0.41 -0.48,-0.41h-3.84"
             "c-0.24,0 -0.43,0.17 -0.47,0.41L9.25,5.35C8.66,5.59 8.12,5.92 7.63,6.29L5.24,5.33"
             "c-0.22,-0.08 -0.47,0 -0.59,0.22L2.74,8.87C2.62,9.08 2.66,9.34 2.86,9.48l2.03,1.58"
             "C4.84,11.36 4.8,11.69 4.8,12s0.02,0.64 0.07,0.94l-2.03,1.58c-0.18,0.14 -0.23,0.41 -0.12,0.61"
             "l1.92,3.32c0.12,0.22 0.37,0.29 0.59,0.22l2.39,-0.96c0.5,0.38 1.03,0.7 1.62,0.94l0.36,2.54"
             "c0.05,0.24 0.24,0.41 0.48,0.41h3.84c0.24,0 0.44,-0.17 0.47,-0.41l0.36,-2.54"
             "c0.59,-0.24 1.13,-0.56 1.62,-0.94l2.39,0.96c0.22,0.08 0.47,0 0.59,-0.22l1.92,-3.32"
             "c0.12,-0.22 0.07,-0.47 -0.12,-0.61L19.14,12.94z"
             "M12,15.6c-1.98,0 -3.6,-1.62 -3.6,-3.6s1.62,-3.6 3.6,-3.6s3.6,1.62 3.6,3.6S13.98,15.6 12,15.6z"),
    "hub": "M12,9.9a2.1,2.1 0,1 1,0 4.2a2.1,2.1 0,1 1,0 -4.2z",
    "nav": "M12,2L4.5,20.29l0.71,0.71L12,18l6.79,3 0.71,-0.71z",
    "nav_left": "M12,2L4.5,20.29l0.71,0.71L12,18z",
    "note": ("M12,3v10.55c-0.59,-0.34 -1.27,-0.55 -2,-0.55c-2.21,0 -4,1.79 -4,4s1.79,4 4,4"
             "s4,-1.79 4,-4V7h4V3h-6z"),
    "note_flag": "M14,3h4v4h-4z",
    "phone": ("M6.62,10.79c1.44,2.83 3.76,5.14 6.59,6.59l2.2,-2.2c0.27,-0.27 0.67,-0.36 1.02,-0.24"
              "c1.12,0.37 2.33,0.57 3.57,0.57c0.55,0 1,0.45 1,1V20c0,0.55 -0.45,1 -1,1"
              "c-9.39,0 -17,-7.61 -17,-17c0,-0.55 0.45,-1 1,-1h3.5c0.55,0 1,0.45 1,1"
              "c0,1.25 0.2,2.45 0.57,3.57c0.11,0.35 0.03,0.74 -0.25,1.02l-2.2,2.2z"),
    "waves": "M14.5,6.2a3.6,3.6 0,0 1,3.3 3.3M14.8,2.6a7.1,7.1 0,0 1,6.6 6.6",
    "screen": "M2,4h20v15H2zM4,6v11h16V6z",
    "screen_play": "M10,8.2v6.6l5.4,-3.3z",
    "stand": "M8,20h8v1.6H8z",
    "radio": ("M3.24,6.15C2.51,6.43 2,7.17 2,8v12c0,1.1 0.89,2 2,2h16c1.11,0 2,-0.9 2,-2V8"
              "c0,-1.11 -0.89,-2 -2,-2H8.3l8.26,-3.34L15.88,1 3.24,6.15z"),
    "radio_panel": "M4,8h16v4H4zM4,14h6v1.3H4zM4,16.8h6v1.3H4z",
    "speaker": "M16.5,13.5a3,3 0,1 1,0 6a3,3 0,1 1,0 -6z",
    "speaker_core": "M16.5,15.6a0.9,0.9 0,1 1,0 1.8a0.9,0.9 0,1 1,0 -1.8z",
    "car": ("M18.92,6.01C18.72,5.42 18.16,5 17.5,5h-11c-0.66,0 -1.21,0.42 -1.42,1.01L3,12v8"
            "c0,0.55 0.45,1 1,1h1c0.55,0 1,-0.45 1,-1v-1h12v1c0,0.55 0.45,1 1,1h1c0.55,0 1,-0.45 1,-1"
            "v-8l-2.08,-5.99z"),
    "windshield": "M5,11l1.5,-4.5h11L19,11H5z",
    "lights": "M6.5,13a1.5,1.5 0,1 1,0 3a1.5,1.5 0,1 1,0 -3zM17.5,13a1.5,1.5 0,1 1,0 3a1.5,1.5 0,1 1,0 -3z",
    "bt": ("M17.71,7.71L12,2h-1v7.59L6.41,5 5,6.41 10.59,12 5,17.59 6.41,19 11,14.41V22h1"
           "l5.71,-5.71 -4.3,-4.29 4.3,-4.29zM13,5.83l1.88,1.88L13,9.59V5.83z"
           "M14.88,16.29L13,18.17v-3.76l1.88,1.88z"),
}

# ---------------------------------------------------------------- icônes de commande
write("ic_play", "Lecture (sur bouton accent)", [metal(P["play"], ON_ACC, 5, 19)], shadow_paths=[(P["play"], None)])
write("ic_pause", "Pause (sur bouton accent)", [metal(P["pause"], ON_ACC, 5, 19)], shadow_paths=[(P["pause"], None)])
write("ic_prev", "Précédent", [metal(P["prev"], ACC, 6, 18)], shadow_paths=[(P["prev"], None)])
write("ic_next", "Suivant", [metal(P["next"], ACC, 6, 18)], shadow_paths=[(P["next"], None)])
write("ic_add", "Emplacement vide", [metal(P["add"], ACC, 5, 19)], shadow_paths=[(P["add"], None)])
write("ic_close", "Fermer", [metal(P["close"], ACC, 5, 19)], shadow_paths=[(P["close"], None)])
write("ic_apps", "Applications", [metal(P["apps"], BASE, 4, 20)], shadow_paths=[(P["apps"], None)])
write("ic_settings", "Paramètres", [
    metal(P["gear"], BASE, 2.4, 21.6),
    metal(P["hub"], ACC, 9.9, 14.1),
], shadow_paths=[(P["gear"], None)])

# ---------------------------------------------------------------- icônes de tuile (48 dp)
write("ic_tile_nav", "Navigation", [
    metal(P["nav"], BASE, 2, 21),
    metal(P["nav_left"], ACC, 2, 21),
], size=48, shadow_paths=[(P["nav"], None)])
write("ic_tile_music", "Musique", [
    metal(P["note"], BASE, 3, 21),
    metal(P["note_flag"], ACC, 3, 7),
], size=48, shadow_paths=[(P["note"], None)])
write("ic_tile_phone", "Téléphone", [
    metal(P["phone"], BASE, 3, 21),
    '    <path android:fillColor="#00000000" android:strokeColor="?attr/nlIconAccent" android:strokeWidth="1.6" '
    f'android:strokeLineCap="round" android:pathData="{P["waves"]}" />',
], size=48, shadow_paths=[(P["phone"], None)])
write("ic_tile_video", "Vidéo", [
    metal(P["screen"], BASE, 4, 19, "evenOdd"),
    solid("M4,6h16v11H4z", DARK),
    metal(P["screen_play"], ACC, 8.2, 14.8),
    metal(P["stand"], BASE, 20, 21.6),
], size=48, shadow_paths=[(P["screen"], "evenOdd")])
write("ic_tile_radio", "Radio", [
    metal(P["radio"], BASE, 1, 22),
    solid(P["radio_panel"], DARK),
    metal(P["speaker"], ACC, 13.5, 19.5),
    solid(P["speaker_core"], DARK),
], size=48, shadow_paths=[(P["radio"], None)])
write("ic_tile_car", "Véhicule", [
    metal(P["car"], BASE, 5, 21),
    solid(P["windshield"], DARK),
    metal(P["lights"], ACC, 13, 16),
], size=48, shadow_paths=[(P["car"], None)])
write("ic_tile_bluetooth", "Bluetooth", [metal(P["bt"], ACC, 2, 22)], size=48, shadow_paths=[(P["bt"], None)])

print("icônes générées dans", OUT)
