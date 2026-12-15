#!/usr/bin/env python3
"""Contrastes WCAG des couples texte/fond et icône/fond, pour les 6 thèmes en jour et en nuit.

Lit res/values/styles.xml (attributs nl* des 12 styles Theme.Nissan.<Famille>.<Jour|Nuit>).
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
        if not name.startswith(("Theme.Nissan.", "Theme.Cockpit.")) or "nlBg" not in items:
            continue
        themes[name.split(".", 1)[1]] = dict(items)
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
                    bg = over(argb(layer if layer.startswith("#") else t[layer]), bg)
                values.append(ratio(over(argb(t[fg_key]), bg), bg))
            r = min(values)
            ok = r >= need
            failures += not ok
            return f"{r:.1f} {'✅' if ok else '❌'}"

        print("| " + " | ".join([
            name,
            worst("nlText", ["nlCard"], 4.5),
            worst("nlSecondary", ["nlCard"], 4.5),
            worst("nlAccentText" if "nlAccentText" in t else "nlAccent", ["nlCard"], 4.5),
            worst("nlHint", ["nlCard"], 4.5),
            worst("nlText", ["nlFavFill"], 4.5),
            worst("nlIconBase", ["nlCard"], 3.0),
            # Glacier : bouton Lecture blanc posé sur la carte média bleue
            (worst("nlOnAccent", ["#FFFFFFFF"], 3.0) if name.startswith("Glacier") else worst("nlOnAccent", ["nlAccentBottom"], 3.0)),
            worst("nlIconAccent", ["nlButtonBottom"], 3.0),
        ]) + " |")
        if name.startswith("Glacier"):  # textes blancs de la carte média (gradient nlAccentTop → nlAccentBottom)
            r = min(ratio(argb("#FFFFFFFF"), argb(t[k])) for k in ("nlAccentTop", "nlAccentBottom"))
            failures += r < 3.0
            print(f"| {name} · carte média (texte blanc ≥ 18 sp) | {r:.1f} {'✅' if r >= 3.0 else '❌'} |||||||| ")
    print(f"\nSeuils WCAG : 4,5:1 pour le texte, 3:1 pour les icônes. Échecs : {failures}")
    return failures


if __name__ == "__main__":
    raise SystemExit(main())
