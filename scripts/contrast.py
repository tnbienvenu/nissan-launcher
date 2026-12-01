#!/usr/bin/env python3
"""Contrastes WCAG des couples texte/fond et icône/fond, pour chacun des 6 thèmes.

Lit res/values/styles.xml (attributs nl* de LauncherTheme et des Theme.Nissan.*).
Les fonds semi-transparents sont composés sur la bande la plus contrastée
défavorablement (nlEnd ou nlBg selon le thème) : c'est le cas le plus difficile.
"""
import re
import xml.etree.ElementTree as ET
from pathlib import Path

STYLES = Path(__file__).resolve().parent.parent / "app/src/main/res/values/styles.xml"


def load_themes():
    root = ET.parse(STYLES).getroot()
    styles = {}
    for s in root.findall("style"):
        items = {i.get("name"): (i.text or "").strip() for i in s.findall("item")}
        styles[s.get("name")] = (s.get("parent"), {k: v for k, v in items.items() if k.startswith("nl")})
    themes = {}
    for name, (parent, items) in styles.items():
        if not name.startswith("Theme.Nissan."):
            continue
        merged = dict(styles["LauncherTheme"][1])
        merged.update(items)
        themes[name.split(".")[-1]] = merged
    return themes


def argb(c):
    h = c.lstrip("#")
    h = "FF" + h if len(h) == 6 else h
    return [int(h[i:i + 2], 16) for i in (0, 2, 4, 6)]


def over(top, bottom):
    a = top[0] / 255
    return [255] + [round(top[i] * a + bottom[i] * (1 - a)) for i in (1, 2, 3)]


def lum(c):
    f = lambda v: (v / 255) / 12.92 if v / 255 <= 0.03928 else (((v / 255) + 0.055) / 1.055) ** 2.4
    return 0.2126 * f(c[1]) + 0.7152 * f(c[2]) + 0.0722 * f(c[3])


def ratio(a, b):
    x, y = sorted((lum(a), lum(b)), reverse=True)
    return (x + 0.05) / (y + 0.05)


def main():
    failures = 0
    print("| Thème | Titres | Secondaire | Accent | Indice | Favori | Icône chrome | Lecture | Précédent/suivant |")
    print("|---|---|---|---|---|---|---|---|---|")
    for name, t in load_themes().items():
        bands = [argb(t["nlBg"]), argb(t["nlEnd"])]

        def worst(fg_key, bg_layers, need):
            nonlocal failures
            values = []
            for band in bands:
                bg = band
                for layer in bg_layers:
                    bg = over(argb(t[layer]), bg)
                values.append(ratio(over(argb(t[fg_key]), bg), bg))
            r = min(values)
            ok = r >= need
            failures += not ok
            return f"{r:.1f} {'✅' if ok else '❌'}"

        print("| " + " | ".join([
            name,
            worst("nlText", ["nlCard"], 4.5),
            worst("nlSecondary", ["nlCard"], 4.5),
            worst("nlAccent", ["nlCard"], 4.5),
            worst("nlHint", ["nlCard"], 4.5),
            worst("nlText", ["nlFavFill"], 4.5),
            worst("nlIconBase", ["nlCard"], 3.0),
            worst("nlOnAccent", ["nlAccentBottom"], 3.0),
            worst("nlIconAccent", ["nlButtonBottom"], 3.0),
        ]) + " |")
    print(f"\nSeuils WCAG : 4,5:1 pour le texte, 3:1 pour les icônes. Échecs : {failures}")
    return failures


if __name__ == "__main__":
    raise SystemExit(main())
