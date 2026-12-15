#!/usr/bin/env python3
"""Génère les ressources de l'interface Glacier Smart Cockpit (v2.0), style liquid glass.

  values/attrs.xml, values/styles.xml, values-v27/styles.xml : couleurs jour / nuit (attributs nl*)
  values*/dimens.xml, values*/bools.xml                      : 3 paliers (compact < 400 dp, moyen, grand ≥ 540 dp)
  drawable/ck_*.xml                                            : fonds en verre, boutons, fond de fenêtre, silhouette SUV
  drawable/ic_ck_*.xml                                         : pictogrammes (blancs, teintés dans les mises en page)

Règles Android 7 (API 24) apprises en v1.4 :
  - aucun dégradé RADIAL coloré par ?attr (plantage) : fonds de fenêtre à couleurs fixes, une version jour et une nuit ;
  - dégradés LINÉAIRES avec ?attr autorisés, mais à DEUX couleurs seulement (centerColor + ?attr : plantage) ;
  - angles de dégradé multiples de 45°.
Effets uniquement statiques (pas de flou, pas d'animation).
Usage : python3 scripts/gen_cockpit.py
"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app/src/main/res"
D = RES / "drawable"
A = 'xmlns:android="http://schemas.android.com/apk/res/android"'
GLYPHS = json.loads((Path(__file__).with_name("cockpit_glyphs.json")).read_text(encoding="utf-8"))

ATTRS = [
    "nlBgTop", "nlEnd", "nlBg", "nlBlob1", "nlBlob2", "nlBlob3",
    "nlText", "nlSecondary", "nlHint",
    "nlCardTop", "nlCard", "nlStroke", "nlHighlight", "nlTile", "nlFavFill", "nlRipple", "nlGlow", "nlHalo",
    "nlButtonTop", "nlButtonBottom", "nlAccent", "nlAccentTop", "nlAccentBottom", "nlAccentStroke", "nlOnAccent",
    "nlIconBase", "nlIconAccent", "nlIconShadow",
    "nlFavGlyph", "nlGlyphBgTop", "nlGlyphBgBottom",
    "nlProgress", "nlProgressTrack", "nlAmbient",
    # v2.0 cockpit
    "nlAccentText", "nlAccentFill", "nlOnAccentFill", "nlPanel", "nlEdgeDark", "nlShadow", "nlMapHeader",
]

# Couleurs : maquettes validées (jalon 2), contrastes vérifiés sur les surfaces translucides composées.
PAL = {
    "Jour": dict(
        nlBgTop="#FFE6F1FB", nlEnd="#FFCADFF4", nlBg="#FFCADFF4", nlBlob1="#FF86BEF0", nlBlob2="#FFF2F8FE", nlBlob3="#FFA6D6F5",
        nlText="#FF26374C", nlSecondary="#FF4A5D74", nlHint="#FF4F627A",
        nlCardTop="#B3FFFFFF", nlCard="#85F0F7FC", nlStroke="#F2FFFFFF", nlHighlight="#66FFFFFF", nlTile="#CCF0F7FC",
        nlFavFill="#00000000", nlRipple="#33168DDF", nlGlow="#59168DDF", nlHalo="#00000000",
        nlButtonTop="#F2FFFFFF", nlButtonBottom="#D9F0F7FC", nlAccent="#FF168DDF", nlAccentTop="#FF3BA6EC",
        nlAccentBottom="#FF168DDF", nlAccentStroke="#66FFFFFF", nlOnAccent="#FFFFFFFF",
        nlIconBase="#FF26374C", nlIconAccent="#FF0B5E9C", nlIconShadow="#33000000",
        nlFavGlyph="#FF0B5E9C", nlGlyphBgTop="#00000000", nlGlyphBgBottom="#00000000",
        nlProgress="#FF0B5E9C", nlProgressTrack="#2426374C", nlAmbient="#00000000",
        nlAccentText="#FF0B5E9C", nlAccentFill="#FF0F6CB0", nlOnAccentFill="#FFFFFFFF", nlPanel="#FFF5FAFE",
        nlEdgeDark="#1A26374C", nlShadow="#2924568C", nlMapHeader="#CCF0F7FC"),
    "Nuit": dict(
        nlBgTop="#FF0E2138", nlEnd="#FF081321", nlBg="#FF081321", nlBlob1="#FF123C6B", nlBlob2="#FF0A1A2E", nlBlob3="#FF1A3A68",
        nlText="#FFF4F8FF", nlSecondary="#FFB9CADF", nlHint="#FF9FB3CB",
        nlCardTop="#29FFFFFF", nlCard="#9E162B45", nlStroke="#4DA8D4FF", nlHighlight="#1FFFFFFF", nlTile="#D9162B45",
        nlFavFill="#00000000", nlRipple="#33A8D4FF", nlGlow="#59A8D4FF", nlHalo="#00000000",
        nlButtonTop="#E61C3656", nlButtonBottom="#D9162B45", nlAccent="#FFA8D4FF", nlAccentTop="#FFBFE0FF",
        nlAccentBottom="#FF7FBCF2", nlAccentStroke="#4DFFFFFF", nlOnAccent="#FF081321",
        nlIconBase="#FFF4F8FF", nlIconAccent="#FFA8D4FF", nlIconShadow="#66000000",
        nlFavGlyph="#FFA8D4FF", nlGlyphBgTop="#00000000", nlGlyphBgBottom="#00000000",
        nlProgress="#FFA8D4FF", nlProgressTrack="#2EF4F8FF", nlAmbient="#00000000",
        nlAccentText="#FFA8D4FF", nlAccentFill="#FFA8D4FF", nlOnAccentFill="#FF081321", nlPanel="#FF13263D",
        nlEdgeDark="#40000000", nlShadow="#61000000", nlMapHeader="#D9162B45"),
}
WINDOW = {  # fonds de fenêtre : couleurs FIXES (dégradés radiaux)
    "Jour": dict(top="#FFE6F1FB", bottom="#FFCADFF4", b1="#FF86BEF0", b2="#FFA6D6F5", b3="#FFF2F8FE"),
    "Nuit": dict(top="#FF0E2138", bottom="#FF081321", b1="#FF123C6B", b2="#FF1A3A68", b3="#FF0A1A2E"),
}


def w(name, body):
    (D / f"{name}.xml").write_text(f'<?xml version="1.0" encoding="utf-8"?>\n<!-- Généré par scripts/gen_cockpit.py -->\n{body}\n',
                                   encoding="utf-8")


def write(rel, body, comment):
    p = RES / rel
    p.parent.mkdir(exist_ok=True)
    p.write_text(f'<?xml version="1.0" encoding="utf-8"?>\n<!-- {comment} Généré par scripts/gen_cockpit.py -->\n<resources>\n{body}</resources>\n',
                 encoding="utf-8")


# ------------------------------------------------------------------ attrs et styles
def gen_values():
    attrs = "".join(f'    <attr name="{a}" format="color" />\n' for a in ATTRS)
    attrs += '    <attr name="nlLightBars" format="boolean" />\n'
    write("values/attrs.xml", attrs, "Couleurs de l'interface, définies par Theme.Cockpit.Jour / Nuit.")

    base_items = [
        ("android:windowFullscreen", "true"),
        ("android:colorAccent", "?attr/nlAccent"), ("android:colorPrimary", "?attr/nlBg"),
        ("android:colorPrimaryDark", "?attr/nlBg"), ("android:statusBarColor", "?attr/nlBg"),
        ("android:navigationBarColor", "?attr/nlBg"),
        ("android:textColorPrimary", "?attr/nlText"), ("android:textColorSecondary", "?attr/nlSecondary"),
    ]

    def style(name, parent, items):
        body = "".join(f'        <item name="{k}">{v}</item>\n' for k, v in items)
        return f'    <style name="{name}" parent="{parent}">\n{body}    </style>\n\n'

    out = style("Theme.Nissan.Base", "android:Theme.Material.NoActionBar", base_items)
    for mode, pal in PAL.items():
        items = [("android:windowBackground", f"@drawable/ck_window_{mode.lower()}")]
        items += [(a, pal[a]) for a in ATTRS]
        items += [("nlLightBars", "true" if mode == "Jour" else "false")]
        out += style(f"Theme.Cockpit.{mode}", "Theme.Nissan.Base", items)
    out += '    <style name="LauncherTheme" parent="Theme.Cockpit.Jour" />\n\n'
    out += ('    <style name="LauncherDialog" parent="android:Theme.Material.Dialog.Alert">\n'
            '        <item name="android:colorAccent">#FFA8D4FF</item>\n    </style>\n\n')
    out += ('    <!-- Bouton rond du tiroir et des commandes musique -->\n'
            '    <style name="MediaButton">\n'
            '        <item name="android:layout_width">@dimen/media_button</item>\n'
            '        <item name="android:layout_height">@dimen/media_button</item>\n'
            '        <item name="android:minWidth">64dp</item>\n        <item name="android:minHeight">64dp</item>\n'
            '        <item name="android:background">@drawable/ck_btn</item>\n'
            '        <item name="android:scaleType">fitCenter</item>\n'
            '        <item name="android:padding">@dimen/media_icon_padding</item>\n'
            '        <item name="android:tint">?attr/nlIconBase</item>\n    </style>\n')
    write("values/styles.xml", out, "Thème Glacier Smart Cockpit, jour et nuit.")
    v27 = style("Theme.Nissan.Base", "android:Theme.Material.NoActionBar",
                base_items + [("android:windowLightNavigationBar", "?attr/nlLightBars")])
    write("values-v27/styles.xml", v27, "Android 8.1+ : icônes sombres de la barre de navigation en mode jour.")


# ------------------------------------------------------------------ dimensions (3 paliers)
DIMS = {  # nom : (compact, moyen, grand)
    "pad": (6, 12, 16), "gap": (6, 10, 12), "corner_l": (14, 18, 18), "corner_m": (12, 16, 16), "corner_chip": (16, 20, 20),
    "rail_w": (64, 84, 96), "top_h": (50, 76, 96), "touch": (64, 64, 64),
    "cover": (40, 96, 132), "cover_corner": (10, 16, 16), "mic_circle": (0, 52, 56),
    "shortcut_w": (0, 84, 96), "shortcut_icon": (28, 40, 52), "status_icon": (14, 18, 20),
    "map_header_h": (64, 64, 64), "map_pad_bottom": (74, 0, 0), "banner_top": (68, 72, 72),
    "map_controls_top": (66, 70, 70), "art_pad": (8, 22, 30),
    "glyph": (26, 28, 30), "rail_icon": (28, 30, 30), "media_icon_padding": (19, 19, 19), "media_button": (64, 64, 68),
    "card_pad": (8, 12, 14), "media_gap": (2, 10, 18),
    # horloge en dp : taille fixe, indépendante de la taille de police système (évite le débordement à 130 %)
    "text_clock": (24, 40, 52),
    # tiroir
    "search_height": (64, 64, 64), "drawer_column": (104, 120, 140), "drawer_icon": (44, 52, 60),
    "drawer_tile_min_height": (96, 112, 128), "card_gap": (5, 8, 10), "screen_padding": (6, 12, 16),
    "corner_card": (14, 18, 18), "corner_tile": (14, 16, 18), "corner_button": (18, 20, 22),
}
SP = {
    "text_date": (13, 15, 15), "text_title": (18, 20, 24), "text_main": (18, 18, 18),
    "text_sec": (14, 15, 16), "text_small": (12, 13, 13), "text_temp": (22, 30, 30), "text_weather_icon": (22, 30, 34),
    "text_body": (14, 16, 18), "text_caption": (12, 14, 16),
}
BOOLS = {"show_progress": (False, True, True), "show_weather_details": (False, False, True),
         "show_vehicle_hint": (False, False, True)}
TIERS = [("values", "compact (< 400 dp)"), ("values-h400dp", "moyen (400–539 dp, AI Box)"), ("values-h540dp", "grand (≥ 540 dp)")]


def gen_dimens():
    for i, (folder, label) in enumerate(TIERS):
        body = "".join(f'    <dimen name="{k}">{v[i]}dp</dimen>\n' for k, v in DIMS.items())
        body += "".join(f'    <dimen name="{k}">{v[i]}sp</dimen>\n' for k, v in SP.items())
        write(f"{folder}/dimens.xml", body, f"Palier {label}.")
        bools = "".join(f'    <bool name="{k}">{"true" if v[i] else "false"}</bool>\n' for k, v in BOOLS.items())
        write(f"{folder}/bools.xml", bools, f"Éléments affichés au palier {label}.")
    for folder, _ in TIERS:  # anciens fichiers de colonnes des 6 thèmes
        (RES / folder / "integers.xml").unlink(missing_ok=True)


# ------------------------------------------------------------------ drawables
def glass(name, fill, radius="@dimen/corner_l", hi=True, shadow=True):
    layers = []
    if shadow:
        layers.append(f'  <item android:top="2dp"><shape android:shape="rectangle"><solid android:color="?attr/nlShadow" />'
                      f'<corners android:radius="{radius}" /></shape></item>')
    b = ' android:bottom="2dp"' if shadow else ""
    layers.append(f'  <item{b}><shape android:shape="rectangle"><solid android:color="?attr/{fill}" />'
                  f'<stroke android:width="1dp" android:color="?attr/nlStroke" /><corners android:radius="{radius}" /></shape></item>')
    if hi:  # reflet : clair en haut, transparent à partir du milieu
        layers.append(f'  <item{b} android:left="1dp" android:top="1dp" android:right="1dp"><shape android:shape="rectangle">'
                      f'<gradient android:angle="270" android:type="linear" android:startColor="?attr/nlCardTop" '
                      f'android:endColor="#00FFFFFF" />'
                      f'<corners android:radius="{radius}" /></shape></item>')
    w(name, f'<layer-list {A}>\n' + "\n".join(layers) + "\n</layer-list>")


def gen_drawables():
    glass("ck_glass", "nlCard")
    glass("ck_glass_strong", "nlTile", radius="@dimen/corner_chip")
    glass("ck_tile", "nlTile", radius="@dimen/corner_m", shadow=False)
    w("ck_chip", f'''<ripple {A} android:color="?attr/nlRipple">
  <item><layer-list>
    <item android:top="2dp"><shape android:shape="rectangle"><solid android:color="?attr/nlShadow" /><corners android:radius="@dimen/corner_chip" /></shape></item>
    <item android:bottom="2dp"><shape android:shape="rectangle"><solid android:color="?attr/nlTile" /><stroke android:width="1dp" android:color="?attr/nlStroke" /><corners android:radius="@dimen/corner_chip" /></shape></item>
  </layer-list></item>
</ripple>''')
    w("ck_chip_accent", f'''<ripple {A} android:color="#40FFFFFF">
  <item><shape android:shape="rectangle"><solid android:color="?attr/nlAccentFill" /><corners android:radius="@dimen/corner_chip" /></shape></item>
</ripple>''')
    w("ck_btn", f'''<ripple {A} android:color="?attr/nlRipple">
  <item><shape android:shape="oval"><gradient android:angle="270" android:startColor="?attr/nlButtonTop" android:endColor="?attr/nlButtonBottom" />
    <stroke android:width="1dp" android:color="?attr/nlStroke" /></shape></item>
</ripple>''')
    w("ck_btn_main", f'''<ripple {A} android:color="#40FFFFFF">
  <item><shape android:shape="oval"><gradient android:angle="270" android:startColor="?attr/nlAccentTop" android:endColor="?attr/nlAccentBottom" /></shape></item>
</ripple>''')
    w("ck_rail_active", f'''<shape {A} android:shape="rectangle">
  <gradient android:angle="270" android:startColor="?attr/nlAccentTop" android:endColor="?attr/nlAccentBottom" />
  <corners android:radius="18dp" />
</shape>''')
    w("ck_rail_item", f'''<ripple {A} android:color="?attr/nlRipple">
  <item android:id="@android:id/mask"><shape android:shape="rectangle"><solid android:color="#FFFFFFFF" /><corners android:radius="18dp" /></shape></item>
</ripple>''')
    w("ck_map_header", f'''<shape {A} android:shape="rectangle">
  <gradient android:angle="270" android:startColor="?attr/nlMapHeader" android:endColor="#00FFFFFF" />
</shape>''')
    w("ck_banner", f'''<shape {A} android:shape="rectangle">
  <solid android:color="?attr/nlPanel" /><stroke android:width="1dp" android:color="?attr/nlStroke" /><corners android:radius="20dp" />
</shape>''')
    w("ck_art", f'''<shape {A} android:shape="rectangle">
  <gradient android:angle="315" android:startColor="#FF4FA3F7" android:centerColor="#FF7A5CF0" android:endColor="#FFE06AB0" />
  <corners android:radius="@dimen/cover_corner" />
</shape>''')
    w("ck_divider", f'''<shape {A} android:shape="rectangle"><solid android:color="?attr/nlEdgeDark" /></shape>''')
    w("ck_progress", f'''<layer-list {A}>
  <item android:id="@android:id/background"><shape android:shape="rectangle"><solid android:color="?attr/nlProgressTrack" /><corners android:radius="2dp" /></shape></item>
  <item android:id="@android:id/progress"><clip><shape android:shape="rectangle"><solid android:color="?attr/nlProgress" /><corners android:radius="2dp" /></shape></clip></item>
</layer-list>''')
    w("nl_progress", f'''<layer-list {A}>
  <item android:id="@android:id/background"><shape android:shape="rectangle"><solid android:color="?attr/nlProgressTrack" /><corners android:radius="2dp" /></shape></item>
  <item android:id="@android:id/progress"><clip><shape android:shape="rectangle"><solid android:color="?attr/nlProgress" /><corners android:radius="2dp" /></shape></clip></item>
</layer-list>''')
    for mode, c in WINDOW.items():
        w(f"ck_window_{mode.lower()}", f'''<layer-list {A}>
  <item><shape android:shape="rectangle"><gradient android:angle="315" android:startColor="{c['top']}" android:endColor="{c['bottom']}" /></shape></item>
  <item><shape android:shape="rectangle"><gradient android:type="radial" android:centerX="0.78" android:centerY="0.16" android:gradientRadius="520dp" android:startColor="{c['b1']}" android:endColor="#00000000" /></shape></item>
  <item><shape android:shape="rectangle"><gradient android:type="radial" android:centerX="0.16" android:centerY="0.92" android:gradientRadius="460dp" android:startColor="{c['b2']}" android:endColor="#00000000" /></shape></item>
  <item><shape android:shape="rectangle"><gradient android:type="radial" android:centerX="0.5" android:centerY="0.5" android:gradientRadius="320dp" android:startColor="{c['b3']}" android:endColor="#00000000" /></shape></item>
</layer-list>''')
    # pictogrammes blancs (teinte appliquée dans les mises en page)
    for k, path in GLYPHS.items():
        w(f"ic_ck_{k}", f'''<vector {A} android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">
  <path android:fillColor="#FFFFFFFF" android:pathData="{path}" />
</vector>''')
    # silhouette SUV générique (aucun logo, couleur neutre) — remplaçable par la photo de l'utilisateur
    def circle(cx, cy, r):
        return f"M{cx - r},{cy} a{r},{r} 0 1,0 {2 * r},0 a{r},{r} 0 1,0 {-2 * r},0z"
    dark = "#FF2C3846"
    paths = [
        ("#33000000", "M12,98 a90,7 0 1,0 180,0 a90,7 0 1,0 -180,0z"),
        ("#FF9EAABA", "M10,78 L10,64 C10,57 15,54 24,52 L44,49 L62,27 C66,22 71,20 80,20 L150,20 C158,20 163,23 167,29 L180,50 C188,52 192,56 192,63 L192,80 C192,84 189,86 185,86 L16,86 C12,86 10,83 10,78 Z"),
        ("#C72C3846", "M66,30 C69,26 72,25 78,25 L106,25 L106,49 L50,49 Z"),
        ("#C72C3846", "M112,25 L146,25 C152,25 156,27 159,32 L170,49 L112,49 Z"),
        ("#66FFFFFF", "M14,65.2 L190,65.2 L190,66.8 L14,66.8 Z"),
        ("#592C3846", "M10,73.5 L192,73.5 L192,78.5 L10,78.5 Z"),
        (dark, circle(50, 88, 17)), ("#FFB9C2CD", circle(50, 88, 8.5)),
        (dark, circle(156, 88, 17)), ("#FFB9C2CD", circle(156, 88, 8.5)),
        ("#FFF6F7F9", "M181,56 L191,56 L191,61 L181,61 Z"), ("#FFD9534F", "M11,56 L19,56 L19,62 L11,62 Z"),
        ("#992C3846", "M78,15 L142,15 L142,18 L78,18 Z"),
    ]
    body = "\n".join(f'  <path android:fillColor="{c}" android:pathData="{d}" />' for c, d in paths)
    w("ck_suv", f'''<vector {A} android:width="200dp" android:height="110dp" android:viewportWidth="200" android:viewportHeight="110">
{body}
</vector>''')


def clean_old():
    """Retire les ressources des six anciens thèmes (vérifié : plus aucune référence)."""
    prefixes = ("ntg_", "mbux_", "obsidian_", "glacier_", "ios_", "aurora_")
    removed = 0
    for f in D.glob("*.xml"):
        if f.name.startswith(prefixes):
            f.unlink(); removed += 1
    for folder in ("layout", "layout-h400dp"):
        for f in (RES / folder).glob("*.xml"):
            if f.name.startswith(("activity_main_", "item_fav_")):
                f.unlink(); removed += 1
    return removed


if __name__ == "__main__":
    n = clean_old()
    gen_values(); gen_dimens(); gen_drawables()
    print(f"ressources cockpit générées ({n} anciens fichiers retirés)")
