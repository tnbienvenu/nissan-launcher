#!/usr/bin/env python3
"""Centre d'une vue dans un dump uiautomator.
Usage : ui_tap.py <dump.xml> id <nom>      → 1re vue dont l'identifiant finit par :id/<nom>
        ui_tap.py <dump.xml> text <début>  → 1re vue dont le texte commence par <début>
Affiche « x y » (rien si introuvable)."""
import re, sys, xml.etree.ElementTree as ET
path, mode, value = sys.argv[1:4]
try:
    nodes = ET.parse(path).getroot().iter("node")
except Exception:
    sys.exit(0)
for n in nodes:
    hit = n.get("resource-id", "").endswith(":id/" + value) if mode == "id" else n.get("text", "").startswith(value)
    if hit:
        a, b, c, d = map(int, re.findall(r"\d+", n.get("bounds")))
        print((a + c) // 2, (b + d) // 2)
        break
