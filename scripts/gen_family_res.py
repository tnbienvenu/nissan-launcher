#!/usr/bin/env python3
"""Génère les ressources propres aux 6 familles graphiques (v1.4) :
  - drawable/<famille>_*.xml : fonds de fenêtre, cartes, boutons, pilules (couleurs via ?attr/…)
  - drawable/ic_app_*.xml    : glyphes des applications (icônes automatiques hors NTG)
  - drawable/nl_progress.xml : barre de progression
  - values*/dimens.xml       : 3 paliers (compact < 400 dp, moyen 400–539 dp, grand ≥ 540 dp)
  - values*/integers.xml     : nombre de colonnes des favoris par famille et par palier
Usage : python3 scripts/gen_family_res.py
"""
from pathlib import Path

RES = Path(__file__).resolve().parent.parent / "app/src/main/res"
D = RES / "drawable"
A = 'xmlns:android="http://schemas.android.com/apk/res/android"'


def w(name, body):
    (D / f"{name}.xml").write_text(f'<?xml version="1.0" encoding="utf-8"?>\n<!-- Généré par scripts/gen_family_res.py -->\n{body}\n',
                                   encoding="utf-8")


def rect(fill=None, grad=None, stroke=None, sw="1dp", radius=None, angle=270, extra=""):
    g = ""
    if grad:
        s, *rest = grad
        c = f' android:centerColor="{rest[0]}"' if len(rest) == 2 else ""
        e = rest[-1]
        g = f'<gradient android:angle="{angle}" android:startColor="{s}"{c} android:endColor="{e}" />'
    f = f'<solid android:color="{fill}" />' if fill else ""
    st = f'<stroke android:width="{sw}" android:color="{stroke}" />' if stroke else ""
    r = f'<corners android:radius="{radius}" />' if radius else ""
    return f"{f}{g}{st}{r}{extra}"


def ripple(inner, shape="rectangle", mask_radius=None):
    return (f'<ripple {A} android:color="?attr/nlRipple">\n'
            f'  <item><shape android:shape="{shape}">{inner}</shape></item>\n</ripple>')


def oval_ripple(inner):
    return ripple(inner, "oval")


def shape(inner, kind="rectangle"):
    return f'<shape {A} android:shape="{kind}">{inner}</shape>'


def window_linear(name, angle=270):
    w(name, shape(rect(grad=("?attr/nlBgTop", "?attr/nlEnd", "?attr/nlBg"), angle=angle)))


def window_blobs(name, blobs):
    """Fond à taches de couleur : une version jour et une version nuit à couleurs FIXES.
    Android 7 perd le rayon d'un dégradé radial dont la couleur vient du thème (?attr) et plante."""
    import importlib.util
    spec = importlib.util.spec_from_file_location("gen_themes", Path(__file__).with_name("gen_themes.py"))
    themes = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(themes)
    fam = {"ios_window": "Ios", "aurora_window": "Aurora"}[name]
    for mode, colors in themes.T[fam].items():
        items = [f'  <item><shape android:shape="rectangle"><solid android:color="{colors["nlBg"]}" /></shape></item>']
        for attr, cx, cy, r in blobs:
            items.append(f'  <item><shape android:shape="rectangle"><gradient android:type="radial" android:centerX="{cx}" '
                         f'android:centerY="{cy}" android:gradientRadius="{r}" android:startColor="{colors[attr]}" '
                         f'android:endColor="#00000000" /></shape></item>')
        w(f"{name}_{mode.lower()}", f'<layer-list {A}>\n' + "\n".join(items) + "\n</layer-list>")


def hline(name, color_attr, height="2dp"):
    w(name, shape(f'<gradient android:angle="0" android:startColor="#00000000" android:centerColor="?attr/{color_attr}" '
                  f'android:endColor="#00000000" /><size android:height="{height}" />'))


# ============================================================== NTG Chrome
window_linear("ntg_window")
w("ntg_glass", ripple(rect(grad=("?attr/nlCardTop", "?attr/nlCard"), stroke="?attr/nlStroke", radius="@dimen/corner_l")))
w("ntg_btn", oval_ripple(rect(grad=("?attr/nlButtonTop", "?attr/nlButtonBottom"), stroke="#99FFFFFF", sw="1.5dp")))
w("ntg_btn_main", f'''<ripple {A} android:color="?attr/nlRipple">
  <item><shape android:shape="oval"><gradient android:angle="270" android:startColor="#FFFFFFFF" android:centerColor="#FF9AA9BE" android:endColor="#FFE9EEF5" /></shape></item>
  <item android:left="3dp" android:right="3dp" android:top="3dp" android:bottom="3dp"><shape android:shape="oval"><gradient android:angle="270" android:startColor="#FFFFFFFF" android:centerColor="#FFC9D6E6" android:endColor="#FFDDE5EF" /></shape></item>
</ripple>''')
w("ntg_pill", ripple(rect(grad=("?attr/nlButtonTop", "?attr/nlButtonBottom"), stroke="#8CFFFFFF", sw="1.5dp", radius="@dimen/dock_h_half")))
hline("ntg_horizon", "nlStroke", "1dp")

# ============================================================== MBUX Sapphire
window_linear("mbux_window")
w("mbux_panel", ripple(rect(grad=("?attr/nlCardTop", "?attr/nlCard"), stroke="?attr/nlStroke", radius="@dimen/corner_l")))
w("mbux_tile", ripple(rect(fill="?attr/nlTile", stroke="?attr/nlStroke", radius="@dimen/corner_m")))
w("mbux_btn", oval_ripple(rect(fill="#00000000", stroke="?attr/nlStroke", sw="1.5dp")))
w("mbux_btn_main", f'''<ripple {A} android:color="?attr/nlRipple">
  <item><shape android:shape="oval"><gradient android:angle="270" android:startColor="?attr/nlAccentTop" android:endColor="?attr/nlAccentBottom" /><stroke android:width="2dp" android:color="?attr/nlAccent" /></shape></item>
</ripple>''')
w("mbux_pill", ripple(rect(fill="#00000000", stroke="?attr/nlStroke", sw="1.5dp", radius="@dimen/dock_h_half")))
hline("mbux_ambient", "nlAmbient", "2dp")
w("mbux_ambient_glow", shape('<gradient android:angle="90" android:startColor="#00000000" android:centerColor="?attr/nlGlow" android:endColor="#00000000" />'))

# ============================================================== Obsidian Black
window_linear("obsidian_window")
w("obsidian_alu", shape(rect(grad=("#FFF7F9FB", "#FF6E757E", "#FFD9DDE3"), radius="3dp")))
w("obsidian_alu_h", shape('<gradient android:angle="0" android:startColor="#00D9DDE3" android:centerColor="#FFC3C8CF" android:endColor="#00D9DDE3" />'))
w("obsidian_frame", shape(rect(grad=("#FFF7F9FB", "#FF8A919B", "#FFD9DDE3"), radius="8dp")))
w("obsidian_btn", oval_ripple(rect(fill="#00000000", stroke="?attr/nlStroke", sw="1.5dp")))
w("obsidian_btn_main", oval_ripple(rect(grad=("#FFF7F9FB", "#FF8A919B", "#FFD9DDE3"))))
w("obsidian_pill", ripple(rect(fill="?attr/nlCard", stroke="?attr/nlText", sw="1.5dp", radius="@dimen/dock_h_half")))

# ============================================================== Glacier Day
window_linear("glacier_window", angle=315)
w("glacier_card", f'''<layer-list {A}>
  <item android:top="3dp"><shape android:shape="rectangle"><solid android:color="#0F3C5A82" /><corners android:radius="@dimen/corner_l" /></shape></item>
  <item android:bottom="3dp"><shape android:shape="rectangle"><solid android:color="?attr/nlCard" /><corners android:radius="@dimen/corner_l" /></shape></item>
</layer-list>''')
w("glacier_rail", shape(rect(fill="?attr/nlCard", stroke="?attr/nlStroke")))
w("glacier_tile", ripple(rect(fill="?attr/nlTile", radius="@dimen/corner_m")))
w("glacier_media", ripple(rect(grad=("?attr/nlAccentTop", "?attr/nlAccentBottom"), radius="@dimen/corner_l"), "rectangle"))
w("glacier_btn", oval_ripple(rect(fill="?attr/nlButtonTop")))
w("glacier_btn_main", oval_ripple(rect(fill="#FFFFFFFF")))
w("glacier_glyph_bg", shape(rect(grad=("?attr/nlGlyphBgTop", "?attr/nlGlyphBgBottom"), angle=315), "oval"))

# ============================================================== iOS Glass
window_blobs("ios_window", [("nlBlob1", "0.15", "0.2", "420dp"), ("nlBlob2", "0.85", "0.3", "380dp"), ("nlBlob3", "0.6", "1.0", "440dp")])
w("ios_glass", f'''<layer-list {A}>
  <item><shape android:shape="rectangle"><gradient android:angle="270" android:startColor="?attr/nlCardTop" android:endColor="?attr/nlCard" /><stroke android:width="1dp" android:color="?attr/nlStroke" /><corners android:radius="@dimen/corner_l" /></shape></item>
</layer-list>''')
w("ios_side_btn", ripple(rect(fill="?attr/nlTile", radius="@dimen/corner_m")))
w("ios_btn", oval_ripple(rect(fill="?attr/nlButtonTop")))
w("ios_squircle", f'''<layer-list {A}>
  <item><shape android:shape="rectangle"><gradient android:angle="270" android:startColor="?attr/nlGlyphBgTop" android:endColor="?attr/nlGlyphBgBottom" /><corners android:radius="@dimen/squircle_radius" /></shape></item>
  <item android:left="2dp" android:right="2dp" android:top="2dp" android:bottom="@dimen/squircle_gloss_bottom"><shape android:shape="rectangle"><gradient android:angle="270" android:startColor="#66FFFFFF" android:endColor="#00FFFFFF" /><corners android:radius="@dimen/squircle_radius" /></shape></item>
</layer-list>''')

# ============================================================== Samsung Aurora
window_blobs("aurora_window", [("nlBlob1", "0.2", "0.1", "520dp"), ("nlBlob2", "0.9", "0.9", "520dp")])
w("aurora_chip", ripple(rect(fill="?attr/nlTile", stroke="?attr/nlStroke", radius="@dimen/corner_m")))
w("aurora_dock", shape(rect(fill="?attr/nlTile", radius="@dimen/corner_l")))
w("aurora_btn", oval_ripple(rect(fill="#00000000")))
w("aurora_btn_main", oval_ripple(rect(fill="?attr/nlAccent")))
w("aurora_pill", ripple(rect(fill="?attr/nlTile", stroke="?attr/nlStroke", radius="@dimen/corner_m")))
w("aurora_cover", shape(rect(fill="#00000000", radius="@dimen/corner_l")))

# ============================================================== commun
w("nl_progress", f'''<layer-list {A}>
  <item android:id="@android:id/background"><shape android:shape="rectangle"><solid android:color="?attr/nlProgressTrack" /><corners android:radius="3dp" /></shape></item>
  <item android:id="@android:id/progress"><clip><shape android:shape="rectangle"><solid android:color="?attr/nlProgress" /><corners android:radius="3dp" /></shape></clip></item>
</layer-list>''')

# glyphes des applications (icônes automatiques des thèmes autres que NTG)
GLYPHS = {
    "music": "M12,3v10.55c-0.59,-0.34 -1.27,-0.55 -2,-0.55 -2.21,0 -4,1.79 -4,4s1.79,4 4,4 4,-1.79 4,-4V7h4V3h-6z",
    "map": "M20.5,3l-0.16,0.03L15,5.1 9,3 3.36,4.9c-0.21,0.07 -0.36,0.25 -0.36,0.48V20.5c0,0.28 0.22,0.5 0.5,0.5l0.16,-0.03L9,18.9l6,2.1 5.64,-1.9c0.21,-0.07 0.36,-0.25 0.36,-0.48V3.5c0,-0.28 -0.22,-0.5 -0.5,-0.5zM15,19l-6,-2.11V5l6,2.11V19z",
    "nearme": "M21,3L3,10.53v0.98l6.84,2.65L12.48,21h0.98L21,3z",
    "cone": "M10,3h4l1.3,5H8.7zM8.2,10h7.6l1.1,4.2H7.1zM6.6,16.2h10.8l1,3.8H5.6zM4,20.6h16V22H4z",
    "playrect": "M20,4H4c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V6c0,-1.1 -0.9,-2 -2,-2zM9.5,16.5v-9l7,4.5 -7,4.5z",
    "globe": ("M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM18.92,8h-2.95c-0.32,-1.25 -0.78,-2.45 -1.38,-3.56 1.84,0.63 3.37,1.91 4.33,3.56z"
              "M12,4.04c0.83,1.2 1.48,2.53 1.91,3.96h-3.82c0.43,-1.43 1.08,-2.76 1.91,-3.96zM4.26,14C4.1,13.36 4,12.69 4,12s0.1,-1.36 0.26,-2h3.38c-0.08,0.66 -0.14,1.32 -0.14,2s0.06,1.34 0.14,2H4.26z"
              "M5.08,16h2.95c0.32,1.25 0.78,2.45 1.38,3.56 -1.84,-0.63 -3.37,-1.9 -4.33,-3.56zM8.03,8H5.08c0.96,-1.66 2.49,-2.93 4.33,-3.56C8.81,5.55 8.35,6.75 8.03,8z"
              "M12,19.96c-0.83,-1.2 -1.48,-2.53 -1.91,-3.96h3.82c-0.43,1.43 -1.08,2.76 -1.91,3.96zM14.34,14H9.66c-0.09,-0.66 -0.16,-1.32 -0.16,-2s0.07,-1.35 0.16,-2h4.68c0.09,0.65 0.16,1.32 0.16,2s-0.07,1.34 -0.16,2z"
              "M14.59,19.56c0.6,-1.11 1.06,-2.31 1.38,-3.56h2.95c-0.96,1.65 -2.49,2.93 -4.33,3.56zM16.36,14c0.08,-0.66 0.14,-1.32 0.14,-2s-0.06,-1.34 -0.14,-2h3.38c0.16,0.64 0.26,1.31 0.26,2s-0.1,1.36 -0.26,2h-3.38z"),
    "chat": "M20,2H4c-1.1,0 -2,0.9 -2,2v18l4,-4h14c1.1,0 2,-0.9 2,-2V4c0,-1.1 -0.9,-2 -2,-2z",
}
for k, p in GLYPHS.items():
    w(f"ic_app_{k}", f'''<vector {A} android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">
    <path android:fillColor="?attr/nlFavGlyph" android:pathData="{p}" />
</vector>''')

# ============================================================== dimensions (3 paliers)
# valeur moyenne (AI Box ~853×432 dp) ; compact et grand explicites
DIMS = {
    #  nom               compact  moyen  grand
    "pad":              (6, 12, 16),
    "gap":              (5, 8, 10),
    "card_pad":         (8, 12, 16),
    "corner_l":         (14, 20, 24),
    "corner_m":         (12, 16, 18),
    "squircle_radius":  (12, 18, 22),
    "squircle_gloss_bottom": (22, 34, 42),
    "touch":            (64, 64, 72),
    "touch_main":       (64, 72, 84),
    "media_icon_padding": (19, 19, 21),
    "dock_h":           (64, 64, 72),
    "dock_h_half":      (32, 32, 36),
    "pill_icon":        (30, 40, 46),
    "small_icon":       (22, 24, 28),
    "rail_w":           (112, 136, 160),
    "side_w":           (96, 112, 132),
    "cover_ntg":        (64, 132, 170),
    "cover_mbux":       (64, 112, 150),
    "cover_obs":        (64, 146, 190),
    "cover_glacier":    (56, 80, 104),
    "cover_ios":        (56, 72, 96),
    "cover_aurora":     (96, 214, 280),
    "fav_png":          (52, 96, 120),
    "fav_glyph":        (30, 46, 56),
    "fav_glyph_bg":     (44, 62, 78),
    "fav_squircle":     (48, 78, 96),
    "fav_squircle_pad": (11, 18, 22),
    "fav_chip":         (48, 62, 76),
    "aurora_dock_h":    (88, 118, 140),
    "tile_margin":      (3, 4, 6),
    "progress_h":       (4, 4, 5),
    "obs_arc_w":        (3, 4, 5),
    # anciens noms conservés pour le tiroir d'applications
    "media_button":     (64, 64, 68),
    "search_height":    (64, 64, 64),
    "drawer_column":    (104, 120, 140),
    "drawer_icon":      (44, 52, 60),
    "drawer_tile_min_height": (96, 112, 128),
    "corner_card":      (18, 22, 24),
    "card_gap":         (5, 8, 10),
    "screen_padding":   (6, 12, 16),
    "corner_tile":      (14, 16, 18),
    "corner_button":    (18, 20, 22),
}
SP = {  # tailles de texte (sp) ; texte principal ≥ 18 sp
    "text_clock_xl":    (40, 76, 96),
    "text_clock_l":     (36, 62, 80),
    "text_title":       (18, 20, 24),
    "text_title_xl":    (22, 30, 38),
    "text_main":        (18, 18, 21),
    "text_sec":         (13, 15, 17),
    "text_small":       (11, 12, 14),
    "text_caption":     (12, 14, 16),
    # anciens noms (tiroir)
    "text_body":        (14, 16, 18),
}
COLS = {  # colonnes de favoris : compact / moyen / grand
    "cols_ntg": (6, 6, 6), "cols_mbux": (6, 3, 3), "cols_obsidian": (6, 6, 6),
    "cols_glacier": (6, 3, 3), "cols_ios": (6, 3, 3), "cols_aurora": (6, 6, 6),
}
for i, folder in enumerate(["values", "values-h400dp", "values-h540dp"]):
    (RES / folder).mkdir(exist_ok=True)
    lines = ['<?xml version="1.0" encoding="utf-8"?>',
             f'<!-- Généré par scripts/gen_family_res.py — palier {["compact (< 400 dp)", "moyen (400–539 dp, AI Box)", "grand (≥ 540 dp)"][i]} -->',
             "<resources>"]
    lines += [f'    <dimen name="{k}">{v[i]}dp</dimen>' for k, v in DIMS.items()]
    lines += [f'    <dimen name="{k}">{v[i]}sp</dimen>' for k, v in SP.items()]
    lines.append("</resources>")
    (RES / folder / "dimens.xml").write_text("\n".join(lines) + "\n", encoding="utf-8")
    ints = ['<?xml version="1.0" encoding="utf-8"?>', "<resources>"]
    ints += [f'    <integer name="{k}">{v[i]}</integer>' for k, v in COLS.items()]
    ints.append("</resources>")
    (RES / folder / "integers.xml").write_text("\n".join(ints) + "\n", encoding="utf-8")
print("ressources des familles générées")
