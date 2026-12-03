#!/usr/bin/env python3
"""Génère res/values/attrs.xml et res/values/styles.xml : 6 thèmes × jour/nuit (12 styles).

Chaque thème a sa propre mise en page (layout/activity_main_<famille>.xml) et ses propres fonds
(drawable/<famille>_*.xml). Ici, on ne définit que les couleurs lues via ?attr/… par ces fichiers.
Usage : python3 scripts/gen_themes.py
"""
from pathlib import Path

RES = Path(__file__).resolve().parent.parent / "app/src/main/res/values"

ATTRS = [
    # fond de fenêtre (haut, centre, bas) et taches de couleur (iOS, Aurora)
    "nlBgTop", "nlEnd", "nlBg", "nlBlob1", "nlBlob2", "nlBlob3",
    # textes
    "nlText", "nlSecondary", "nlHint",
    # surfaces
    "nlCardTop", "nlCard", "nlStroke", "nlHighlight", "nlTile", "nlFavFill", "nlRipple", "nlGlow", "nlHalo",
    # boutons
    "nlButtonTop", "nlButtonBottom", "nlAccent", "nlAccentTop", "nlAccentBottom", "nlAccentStroke", "nlOnAccent",
    # icônes vectorielles
    "nlIconBase", "nlIconAccent", "nlIconShadow",
    # icônes automatiques des favoris (thèmes autres que NTG) : glyphe et fond du glyphe
    "nlFavGlyph", "nlGlyphBgTop", "nlGlyphBgBottom",
    # barre de progression, lignes d'ambiance
    "nlProgress", "nlProgressTrack", "nlAmbient",
]

# Valeurs communes (surchargées par thème)
COMMON = dict(nlHighlight="#33FFFFFF", nlFavFill="#00000000", nlIconShadow="#73000814", nlHalo="#00000000",
              nlBlob1="#00000000", nlBlob2="#00000000", nlBlob3="#00000000", nlAmbient="#00000000")

T = {}

# ---------------------------------------------------------------- 01 Mercedes NTG Chrome
T["Ntg"] = {
    "Jour": dict(nlBgTop="#FF2F63B4", nlEnd="#FF3A6CB8", nlBg="#FF1F4B8F", nlText="#FFFFFFFF", nlSecondary="#FFEEF4FF",
                 nlHint="#FFE0EAF8", nlCardTop="#26FFFFFF", nlCard="#33102E66", nlStroke="#61FFFFFF", nlTile="#1FFFFFFF",
                 nlRipple="#40FFFFFF", nlGlow="#40FFFFFF", nlButtonTop="#59FFFFFF", nlButtonBottom="#14FFFFFF",
                 nlAccent="#FFEEF4FF", nlAccentTop="#FFFFFFFF", nlAccentBottom="#FFB9C6D6", nlAccentStroke="#99FFFFFF",
                 nlOnAccent="#FF16325E", nlIconBase="#FFF2F7FF", nlIconAccent="#FFFFFFFF", nlFavGlyph="#FFFFFFFF",
                 nlGlyphBgTop="#00000000", nlGlyphBgBottom="#00000000", nlProgress="#FFFFFFFF", nlProgressTrack="#47FFFFFF"),
    "Nuit": dict(nlBgTop="#FF071A44", nlEnd="#FF0F3A8A", nlBg="#FF040E26", nlText="#FFFFFFFF", nlSecondary="#FFD6E6FF",
                 nlHint="#FFA9BEDD", nlCardTop="#800C2460", nlCard="#730A1E50", nlStroke="#4D8CBEFF", nlTile="#330C2460",
                 nlRipple="#408CBEFF", nlGlow="#408CBEFF", nlButtonTop="#4DFFFFFF", nlButtonBottom="#0DFFFFFF",
                 nlAccent="#FFCFE3FF", nlAccentTop="#FFFFFFFF", nlAccentBottom="#FFB9C6D6", nlAccentStroke="#99FFFFFF",
                 nlOnAccent="#FF16325E", nlIconBase="#FFF2F7FF", nlIconAccent="#FFFFFFFF", nlFavGlyph="#FFFFFFFF",
                 nlGlyphBgTop="#00000000", nlGlyphBgBottom="#00000000", nlProgress="#FFFFFFFF", nlProgressTrack="#40FFFFFF"),
}

# ---------------------------------------------------------------- 02 MBUX Sapphire
T["Mbux"] = {
    "Jour": dict(nlBgTop="#FF2B4466", nlEnd="#FF1A2D48", nlBg="#FF122238", nlText="#FFF2F8FF", nlSecondary="#FFDBE9FF",
                 nlHint="#FFAFC3DD", nlCardTop="#24FFFFFF", nlCard="#1AFFFFFF", nlStroke="#73AAD2FF", nlTile="#0DFFFFFF",
                 nlRipple="#407FD0FF", nlGlow="#557FD0FF", nlButtonTop="#1AFFFFFF", nlButtonBottom="#05FFFFFF",
                 nlAccent="#FF7FD0FF", nlAccentTop="#667FD0FF", nlAccentBottom="#1A7FD0FF", nlAccentStroke="#FF7FD0FF",
                 nlOnAccent="#FFFFFFFF", nlIconBase="#FFF2F8FF", nlIconAccent="#FF7FD0FF", nlFavGlyph="#FF7FD0FF",
                 nlGlyphBgTop="#00000000", nlGlyphBgBottom="#00000000", nlProgress="#FF7FD0FF", nlProgressTrack="#24FFFFFF",
                 nlAmbient="#FF7FD0FF"),
    "Nuit": dict(nlBgTop="#FF05080F", nlEnd="#FF060B16", nlBg="#FF03050A", nlText="#FFF2F8FF", nlSecondary="#FFC9DCF5",
                 nlHint="#FF93A9C6", nlCardTop="#263C6EC8", nlCard="#1A3C6EC8", nlStroke="#665AA0FF", nlTile="#0DFFFFFF",
                 nlRipple="#403FA9FF", nlGlow="#553FA9FF", nlButtonTop="#14FFFFFF", nlButtonBottom="#05FFFFFF",
                 nlAccent="#FF3FA9FF", nlAccentTop="#663FA9FF", nlAccentBottom="#1A3FA9FF", nlAccentStroke="#FF3FA9FF",
                 nlOnAccent="#FFFFFFFF", nlIconBase="#FFF2F8FF", nlIconAccent="#FF3FA9FF", nlFavGlyph="#FF4FB4FF",
                 nlGlyphBgTop="#00000000", nlGlyphBgBottom="#00000000", nlProgress="#FF3FA9FF", nlProgressTrack="#24FFFFFF",
                 nlAmbient="#FF3FA9FF"),
}

# ---------------------------------------------------------------- 03 Obsidian Black
T["Obsidian"] = {
    "Jour": dict(nlBgTop="#FF45484F", nlEnd="#FF3A3D43", nlBg="#FF2A2C31", nlText="#FFF0F3F6", nlSecondary="#FFBCC2CA",
                 nlHint="#FFB4BAC2", nlCardTop="#14FFFFFF", nlCard="#0DFFFFFF", nlStroke="#FFBCC2CA", nlTile="#0DFFFFFF",
                 nlRipple="#33FFFFFF", nlGlow="#00000000", nlButtonTop="#0DFFFFFF", nlButtonBottom="#05FFFFFF",
                 nlAccent="#FFF0F3F6", nlAccentTop="#FFF7F9FB", nlAccentBottom="#FFD9DDE3", nlAccentStroke="#00000000",
                 nlOnAccent="#FF22252A", nlIconBase="#FFF0F3F6", nlIconAccent="#FFF0F3F6", nlFavGlyph="#FFF0F3F6",
                 nlGlyphBgTop="#00000000", nlGlyphBgBottom="#00000000", nlProgress="#FFF0F3F6", nlProgressTrack="#26FFFFFF"),
    "Nuit": dict(nlBgTop="#FF000000", nlEnd="#FF06070A", nlBg="#FF15181D", nlText="#FFD4D9E0", nlSecondary="#FF959BA5",
                 nlHint="#FF858B95", nlCardTop="#0DFFFFFF", nlCard="#08FFFFFF", nlStroke="#FF959BA5", nlTile="#08FFFFFF",
                 nlRipple="#26FFFFFF", nlGlow="#00000000", nlButtonTop="#0DFFFFFF", nlButtonBottom="#05FFFFFF",
                 nlAccent="#FFD4D9E0", nlAccentTop="#FFF7F9FB", nlAccentBottom="#FFD9DDE3", nlAccentStroke="#00000000",
                 nlOnAccent="#FF22252A", nlIconBase="#FFD4D9E0", nlIconAccent="#FFD4D9E0", nlFavGlyph="#FFD4D9E0",
                 nlGlyphBgTop="#00000000", nlGlyphBgBottom="#00000000", nlProgress="#FFD4D9E0", nlProgressTrack="#26FFFFFF"),
}

# ---------------------------------------------------------------- 04 Glacier Day
T["Glacier"] = {
    "Jour": dict(nlBgTop="#FFF4F8FC", nlEnd="#FFECF2F9", nlBg="#FFE3ECF6", nlText="#FF16273C", nlSecondary="#FF4F6680",
                 nlHint="#FF5D7189", nlCardTop="#FFFFFFFF", nlCard="#FFFFFFFF", nlStroke="#FFDBE5F0", nlTile="#FFF3F7FC",
                 nlRipple="#333F7FDC", nlGlow="#00000000", nlButtonTop="#47FFFFFF", nlButtonBottom="#47FFFFFF",
                 nlAccent="#FF2F6CC4", nlAccentTop="#FF3672CC", nlAccentBottom="#FF2A63B8", nlAccentStroke="#00000000",
                 nlOnAccent="#FF2F6CC4", nlIconBase="#FF2F6CC4", nlIconAccent="#FF2F6CC4", nlFavGlyph="#FFFFFFFF",
                 nlGlyphBgTop="#FFBFE3FF", nlGlyphBgBottom="#FF5AA2F0", nlProgress="#FFFFFFFF", nlProgressTrack="#66FFFFFF",
                 nlIconShadow="#00000000"),
    "Nuit": dict(nlBgTop="#FF1B2633", nlEnd="#FF17202B", nlBg="#FF121A24", nlText="#FFEEF4FA", nlSecondary="#FFA9BCCF",
                 nlHint="#FF93A6BA", nlCardTop="#FF243243", nlCard="#FF243243", nlStroke="#FF2C3B4D", nlTile="#FF2B3B4F",
                 nlRipple="#408CB8FF", nlGlow="#00000000", nlButtonTop="#33FFFFFF", nlButtonBottom="#33FFFFFF",
                 nlAccent="#FF8CB8FF", nlAccentTop="#FF25507A", nlAccentBottom="#FF22407A", nlAccentStroke="#00000000",
                 nlOnAccent="#FF3F7FDC", nlIconBase="#FF8CB8FF", nlIconAccent="#FF8CB8FF", nlFavGlyph="#FFFFFFFF",
                 nlGlyphBgTop="#FF7FB4F0", nlGlyphBgBottom="#FF3D6FC4", nlProgress="#FFFFFFFF", nlProgressTrack="#4DFFFFFF",
                 nlIconShadow="#00000000"),
}

# ---------------------------------------------------------------- 05 iOS Glass
T["Ios"] = {
    "Jour": dict(nlBgTop="#FFEEF3FF", nlEnd="#FFEEF3FF", nlBg="#FFEEF3FF", nlBlob1="#FFB9D3FF", nlBlob2="#FFC9D2FF",
                 nlBlob3="#FFBFE7FF", nlText="#FF13203D", nlSecondary="#FF3D4F72", nlHint="#FF4D5F82",
                 nlCardTop="#80FFFFFF", nlCard="#66FFFFFF", nlStroke="#BFFFFFFF", nlTile="#8CFFFFFF",
                 nlRipple="#331F3566", nlGlow="#00000000", nlButtonTop="#99FFFFFF", nlButtonBottom="#80FFFFFF",
                 nlAccent="#FF2F6FD8", nlAccentTop="#99FFFFFF", nlAccentBottom="#80FFFFFF", nlAccentStroke="#BFFFFFFF",
                 nlOnAccent="#FF1F3566", nlIconBase="#FF1F3566", nlIconAccent="#FF1F3566", nlFavGlyph="#FFFFFFFF",
                 nlGlyphBgTop="#FFA6D8FF", nlGlyphBgBottom="#FF3F8FF0", nlProgress="#FF1F3566", nlProgressTrack="#4D7887B4",
                 nlIconShadow="#00000000"),
    "Nuit": dict(nlBgTop="#FF0A1024", nlEnd="#FF0A1024", nlBg="#FF0A1024", nlBlob1="#FF1D3A78", nlBlob2="#FF272F6E",
                 nlBlob3="#FF16426E", nlText="#FFFFFFFF", nlSecondary="#FFC9D4EE", nlHint="#FFA9B6D6",
                 nlCardTop="#24FFFFFF", nlCard="#1AFFFFFF", nlStroke="#40FFFFFF", nlTile="#24FFFFFF",
                 nlRipple="#40FFFFFF", nlGlow="#00000000", nlButtonTop="#24FFFFFF", nlButtonBottom="#1AFFFFFF",
                 nlAccent="#FF9FC4FF", nlAccentTop="#24FFFFFF", nlAccentBottom="#1AFFFFFF", nlAccentStroke="#40FFFFFF",
                 nlOnAccent="#FFFFFFFF", nlIconBase="#FFFFFFFF", nlIconAccent="#FFFFFFFF", nlFavGlyph="#FFFFFFFF",
                 nlGlyphBgTop="#FF7FB8FF", nlGlyphBgBottom="#FF2F64D0", nlProgress="#FFFFFFFF", nlProgressTrack="#4DFFFFFF",
                 nlIconShadow="#00000000"),
}

# ---------------------------------------------------------------- 06 Samsung Aurora
T["Aurora"] = {
    "Jour": dict(nlBgTop="#FFDFF3F0", nlEnd="#FFDFF3F0", nlBg="#FFDFF3F0", nlBlob1="#FFB8F0E6", nlBlob2="#FF9FD8FF",
                 nlBlob3="#00000000", nlText="#FF0E2E33", nlSecondary="#FF3F6D6F", nlHint="#FF41686A",
                 nlCardTop="#99FFFFFF", nlCard="#99FFFFFF", nlStroke="#400F8F7D", nlTile="#99FFFFFF",
                 nlRipple="#330F8F7D", nlGlow="#00000000", nlButtonTop="#00000000", nlButtonBottom="#00000000",
                 nlAccent="#FF0B7A6B", nlAccentTop="#FF0B7A6B", nlAccentBottom="#FF0B7A6B", nlAccentStroke="#00000000",
                 nlOnAccent="#FFFFFFFF", nlIconBase="#FF0E2E33", nlIconAccent="#FF0E2E33", nlFavGlyph="#FF0B7A6B",
                 nlGlyphBgTop="#99FFFFFF", nlGlyphBgBottom="#99FFFFFF", nlProgress="#FF0B7A6B", nlProgressTrack="#4D7F96AA",
                 nlIconShadow="#00000000"),
    "Nuit": dict(nlBgTop="#FF06171C", nlEnd="#FF06171C", nlBg="#FF06171C", nlBlob1="#FF1F6F6A", nlBlob2="#FF1A4F7A",
                 nlBlob3="#00000000", nlText="#FFE9FBF7", nlSecondary="#FF9FD0C9", nlHint="#FF8DBDB6",
                 nlCardTop="#14FFFFFF", nlCard="#14FFFFFF", nlStroke="#405FE0C8", nlTile="#14FFFFFF",
                 nlRipple="#405FE0C8", nlGlow="#00000000", nlButtonTop="#00000000", nlButtonBottom="#00000000",
                 nlAccent="#FF5FE0C8", nlAccentTop="#FF5FE0C8", nlAccentBottom="#FF5FE0C8", nlAccentStroke="#00000000",
                 nlOnAccent="#FF06171C", nlIconBase="#FFE9FBF7", nlIconAccent="#FFE9FBF7", nlFavGlyph="#FF5FE0C8",
                 nlGlyphBgTop="#14FFFFFF", nlGlyphBgBottom="#14FFFFFF", nlProgress="#FF5FE0C8", nlProgressTrack="#4D7F96AA",
                 nlIconShadow="#00000000"),
}

FAMILY_FILE = {"Ntg": "ntg", "Mbux": "mbux", "Obsidian": "obsidian", "Glacier": "glacier", "Ios": "ios", "Aurora": "aurora"}


def main():
    attrs = "\n".join(f'    <attr name="{a}" format="color" />' for a in ATTRS)
    attrs += '\n    <!-- true : fond clair, icônes sombres dans la barre de navigation (Android 8.1+) -->'
    attrs += '\n    <attr name="nlLightBars" format="boolean" />'
    (RES / "attrs.xml").write_text(f'''<?xml version="1.0" encoding="utf-8"?>
<!-- Généré par scripts/gen_themes.py — couleurs de thème lues via ?attr/… -->
<resources>
{attrs}
</resources>
''', encoding="utf-8")

    out = ['<?xml version="1.0" encoding="utf-8"?>',
           "<!-- Généré par scripts/gen_themes.py — 6 thèmes × jour/nuit. Ne pas éditer à la main. -->",
           "<resources>",
           '    <style name="Theme.Nissan.Base" parent="android:Theme.Material.NoActionBar">',
           '        <item name="android:windowFullscreen">true</item>',
           '        <item name="android:colorAccent">?attr/nlAccent</item>',
           '        <item name="android:colorPrimary">?attr/nlBg</item>',
           '        <item name="android:colorPrimaryDark">?attr/nlBg</item>',
           '        <item name="android:statusBarColor">?attr/nlBg</item>',
           '        <item name="android:navigationBarColor">?attr/nlBg</item>',
           '        <item name="android:textColorPrimary">?attr/nlText</item>',
           '        <item name="android:textColorSecondary">?attr/nlSecondary</item>',
           "    </style>", ""]
    for fam, modes in T.items():
        for mode, colors in modes.items():
            vals = dict(COMMON)
            vals.update(colors)
            missing = [a for a in ATTRS if a not in vals]
            assert not missing, (fam, mode, missing)
            out.append(f'    <style name="Theme.Nissan.{fam}.{mode}" parent="Theme.Nissan.Base">')
            window = FAMILY_FILE[fam] + "_window" + (f"_{mode.lower()}" if fam in ("Ios", "Aurora") else "")
            out.append(f'        <item name="android:windowBackground">@drawable/{window}</item>')
            for a in ATTRS:
                out.append(f'        <item name="{a}">{vals[a]}</item>')
            light = mode == "Jour" and fam in ("Glacier", "Ios", "Aurora")
            out.append(f'        <item name="nlLightBars">{"true" if light else "false"}</item>')
            out.append("    </style>")
        out.append("")
    out += ['    <!-- Thème de démarrage (manifeste) : NTG Chrome jour -->',
            '    <style name="LauncherTheme" parent="Theme.Nissan.Ntg.Jour" />', "",
            '    <style name="LauncherDialog" parent="android:Theme.Material.Dialog.Alert">',
            '        <item name="android:colorAccent">#FFA8D4FF</item>',
            "    </style>", "",
            "    <!-- Styles de composants (tiroir d'applications) -->",
            '    <style name="MediaButton">',
            '        <item name="android:layout_width">@dimen/media_button</item>',
            '        <item name="android:layout_height">@dimen/media_button</item>',
            '        <item name="android:minWidth">64dp</item>',
            '        <item name="android:minHeight">64dp</item>',
            '        <item name="android:background">@drawable/bg_round_button</item>',
            '        <item name="android:scaleType">fitCenter</item>',
            '        <item name="android:padding">@dimen/media_icon_padding</item>',
            "    </style>",
            "</resources>", ""]
    (RES / "styles.xml").write_text("\n".join(out), encoding="utf-8")
    print("12 styles générés,", len(ATTRS), "attributs")


def write_v27():
    """Android 8.1+ : barre de navigation à icônes sombres sur les thèmes clairs."""
    import re
    text = (RES / "styles.xml").read_text(encoding="utf-8")
    base = re.search(r'    <style name="Theme.Nissan.Base".*?</style>', text, re.S).group(0)
    base = base.replace("    </style>", '        <item name="android:windowLightNavigationBar">?attr/nlLightBars</item>\n    </style>')
    v27 = RES.parent / "values-v27"
    v27.mkdir(exist_ok=True)
    (v27 / "styles.xml").write_text('<?xml version="1.0" encoding="utf-8"?>\n'
        "<!-- Généré par scripts/gen_themes.py — thème de base pour Android 8.1 et plus. -->\n"
        f"<resources>\n{base}\n</resources>\n", encoding="utf-8")


if __name__ == "__main__":
    main()
    write_v27()
