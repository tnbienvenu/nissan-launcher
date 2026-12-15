#!/usr/bin/env python3
"""Analyse un dump uiautomator du launcher.

Usage : ui_check.py <dump.xml> <densité dpi> <largeur px> <hauteur px> <écran: home|drawer> <libellé>
Écrit une ligne de rapport Markdown sur la sortie standard.
Code de sortie : nombre d'anomalies (0 = OK).
"""
import re
import sys
import xml.etree.ElementTree as ET

PKG = "com.optimum.nissanlauncher"
MIN_TOUCH_DP = 64.0
TOLERANCE_DP = 0.75  # arrondis de conversion px → dp

REQUIRED = {
    # mediaSource et la progression existent partout mais sont masquées au palier compact (absentes du relevé)
    # mediaArt et btnPrev sont volontairement masqués au palier compact (et la pochette sur colonne étroite)
    "home": ["clockTime", "clockDate", "weatherIcon", "weatherText", "mediaCard",
             "mediaTitle", "btnPlay", "btnNext", "favGrid", "btnApps", "btnSettings",
             "railNav", "railPhone", "mapCard", "btnHome", "btnWork"],
    "drawer": ["search", "btnClose", "grid"],
}


def bounds(node):
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
    return tuple(int(v) for v in m.groups()) if m else None


def main():
    path, dpi, width, height, screen, label = sys.argv[1:7]
    scale = 160.0 / float(dpi)
    width, height = int(width), int(height)
    problems = []

    try:
        root = ET.parse(path).getroot()
    except Exception as exc:  # dump absent ou illisible
        print(f"| {label} | ❌ dump illisible ({exc}) |")
        return 1

    nodes = list(root.iter("node"))
    if not any(n.get("package") == PKG for n in nodes):
        print(f"| {label} | ❌ launcher absent de l'écran (plantage ?) |")
        return 1

    ids = {}
    for n in nodes:
        rid = n.get("resource-id", "")
        if rid.startswith(PKG + ":id/"):
            ids.setdefault(rid.split("/", 1)[1], []).append(n)

    # 1. Contrats : vues attendues présentes, visibles et dans l'écran
    for name in REQUIRED[screen]:
        if name not in ids:
            problems.append(f"`{name}` absent")
            continue
        b = bounds(ids[name][0])
        if not b or b[2] - b[0] <= 0 or b[3] - b[1] <= 0:
            problems.append(f"`{name}` de taille nulle")
        elif b[0] < 0 or b[1] < 0 or b[2] > width or b[3] > height:
            problems.append(f"`{name}` hors écran {b}")

    # 2. Zones tactiles ≥ 64 dp
    small = []
    for n in nodes:
        if n.get("package") != PKG or n.get("clickable") != "true":
            continue
        b = bounds(n)
        if not b:
            continue
        w_dp, h_dp = (b[2] - b[0]) * scale, (b[3] - b[1]) * scale
        if min(w_dp, h_dp) + TOLERANCE_DP < MIN_TOUCH_DP:
            rid = n.get("resource-id", "").split("/")[-1] or n.get("class", "").split(".")[-1]
            small.append(f"{rid} {w_dp:.0f}×{h_dp:.0f} dp")
    if small:
        problems.append("cibles < 64 dp : " + ", ".join(small[:6]) + (" …" if len(small) > 6 else ""))

    # 3. Textes écrasés (< 9 dp de haut). On ignore les cases du tiroir coupées
    #    par le bord de la grille déroulante : elles sont simplement à moitié visibles.
    grid_b = bounds(ids["grid"][0]) if "grid" in ids else None
    for n in nodes:
        if n.get("package") != PKG or not n.get("class", "").endswith(("TextView", "TextClock")):
            continue
        b = bounds(n)
        if grid_b and b and (b[3] >= grid_b[3] - 2 or b[1] <= grid_b[1] + 2):
            continue
        if b and n.get("text") and (b[3] - b[1]) * scale < 9:
            rid = n.get("resource-id", "").split("/")[-1] or "texte"
            problems.append(f"`{rid}` écrasé ({(b[3]-b[1])*scale:.0f} dp de haut)")

    # 4. Tiroir : au moins une application listée (comportement PackageManager)
    if screen == "drawer":
        grid = ids.get("grid", [None])[0]
        count = len(list(grid.iter("node"))) - 1 if grid is not None else 0
        if count <= 0:
            problems.append("aucune application listée dans le tiroir")
        else:
            label += f" ({count} vues dans la grille)"

    status = "✅ OK" if not problems else "⚠️ " + " ; ".join(problems)
    print(f"| {label} | {status} |")
    return len(problems)


if __name__ == "__main__":
    sys.exit(min(main(), 100))
