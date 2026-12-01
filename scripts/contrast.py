#!/usr/bin/env python3
"""Contrastes WCAG des couples texte / fond du thème (lit res/values/colors.xml).

Les fonds semi-transparents sont composés sur le fond réel le plus clair
(bande bleue centrale nl_end), donc le cas le plus défavorable.
"""
import re
from pathlib import Path

COLORS = Path(__file__).resolve().parent.parent / "app/src/main/res/values/colors.xml"


def load():
    raw = dict(re.findall(r'<color name="(\w+)">([^<]+)</color>', COLORS.read_text(encoding="utf-8")))

    def resolve(value):
        while value.startswith("@color/"):
            value = raw[value[7:]]
        return value

    return {k: resolve(v) for k, v in raw.items()}


def argb(hex_color):
    h = hex_color.lstrip("#")
    if len(h) == 6:
        h = "FF" + h
    return [int(h[i:i + 2], 16) for i in (0, 2, 4, 6)]


def over(top, bottom):
    a = top[0] / 255
    return [255] + [round(top[i] * a + bottom[i] * (1 - a)) for i in (1, 2, 3)]


def luminance(c):
    def ch(v):
        v /= 255
        return v / 12.92 if v <= 0.03928 else ((v + 0.055) / 1.055) ** 2.4
    return 0.2126 * ch(c[1]) + 0.7152 * ch(c[2]) + 0.0722 * ch(c[3])


def ratio(a, b):
    la, lb = sorted((luminance(a), luminance(b)), reverse=True)
    return (la + 0.05) / (lb + 0.05)


def main():
    c = load()
    worst_bg = argb(c["nl_end"])                       # bande la plus claire du fond
    card = over(argb(c["card_fill"]), worst_bg)        # carte sur le fond
    fav = over(argb(c["fav_fill"]), worst_bg)          # tuile favorite sur le fond
    accent_btn = argb(c["accent_dark"])

    pairs = [
        ("Heure / titres sur carte", "text_primary", card, 4.5),
        ("Date, artiste sur carte", "text_secondary", card, 4.5),
        ("Source (accent) sur carte", "accent", card, 4.5),
        ("Indice de recherche", "text_hint", card, 4.5),
        ("Libellé favori sur fond", "text_primary", fav, 4.5),
        ("Icône lecture sur bouton accent", "chrome_light", accent_btn, 3.0),
    ]
    print("| Couple | Rapport | Seuil | Verdict |")
    print("|---|---|---|---|")
    failures = 0
    for name, fg, bg, need in pairs:
        r = ratio(over(argb(c[fg]), bg), bg)
        ok = r >= need
        failures += not ok
        print(f"| {name} | {r:.1f}:1 | {need}:1 | {'✅' if ok else '❌'} |")
    return failures


if __name__ == "__main__":
    raise SystemExit(main())
