#!/usr/bin/env python3
"""Génère les mises en page des 6 familles (v1.4).

  layout-h400dp/activity_main_<famille>.xml : maquettes validées (paliers moyen et grand)
  layout/activity_main_<famille>.xml        : version compacte (< 400 dp de haut), même identité graphique
  layout/item_fav_<famille>.xml             : tuile de favori propre à chaque famille

Identifiants exigés par MainActivity (types conservés) :
  clockTime, clockDate (TextClock) · weatherIcon, weatherText (TextView) · mediaCard (cliquable)
  mediaArt (ImageView) · mediaSource, mediaTitle, mediaArtist (TextView) · btnPrev, btnNext (View)
  btnPlay (ImageButton) · favGrid (LinearLayout vertical) · btnApps, btnSettings (View cliquable)
Facultatifs (v1.4) : mediaProgress (ProgressBar), mediaPosition, mediaDuration (TextView).
Usage : python3 scripts/gen_layouts.py
"""
from pathlib import Path

RES = Path(__file__).resolve().parent.parent / "app/src/main/res"
NS = 'xmlns:android="http://schemas.android.com/apk/res/android"'


def save(folder, name, body, comment):
    (RES / folder).mkdir(exist_ok=True)
    body = body.replace("<ROOT_NS>", NS, 1)
    # rangées horizontales : pas d'alignement sur la ligne de base (évite l'écrasement des boutons)
    body = body.replace('android:orientation="horizontal"', 'android:baselineAligned="false" android:orientation="horizontal"')
    (RES / folder / f"{name}.xml").write_text(
        f'<?xml version="1.0" encoding="utf-8"?>\n<!-- {comment}\n     Généré par scripts/gen_layouts.py — identifiants du moteur conservés. -->\n{body}\n',
        encoding="utf-8")


# ---------------------------------------------------------------- briques communes
def clock(size, font="sans-serif-light", gravity="start", color="?attr/nlText", shadow=False, date_caps=False,
          date_size="@dimen/text_main", date_color="?attr/nlSecondary", weather_color="?attr/nlText", date_first=False,
          weather=True, date_letter="0"):
    sh = ('\n        android:shadowColor="#66000814" android:shadowDy="2" android:shadowRadius="5"' if shadow else "")
    caps = ' android:textAllCaps="true" android:fontFamily="sans-serif"' if date_caps else ""
    t = f'''    <TextClock android:id="@+id/clockTime" android:layout_width="wrap_content" android:layout_height="wrap_content"
        android:layout_gravity="{gravity}" android:format12Hour="HH:mm" android:format24Hour="HH:mm" android:fontFamily="{font}"
        android:includeFontPadding="false" android:maxLines="1" android:textColor="{color}" android:textSize="{size}"{sh} />'''
    d = f'''    <TextClock android:id="@+id/clockDate" android:layout_width="wrap_content" android:layout_height="wrap_content"
        android:layout_gravity="{gravity}" android:format12Hour="EEEE d MMMM" android:format24Hour="EEEE d MMMM"
        android:maxLines="1" android:ellipsize="end" android:letterSpacing="{date_letter}" android:textColor="{date_color}" android:textSize="{date_size}"{caps} />'''
    wx = f'''    <LinearLayout android:layout_width="wrap_content" android:layout_height="wrap_content" android:layout_gravity="{gravity}"
        android:layout_marginTop="2dp" android:gravity="center_vertical" android:orientation="horizontal">
        <TextView android:id="@+id/weatherIcon" android:layout_width="wrap_content" android:layout_height="wrap_content"
            android:layout_marginEnd="6dp" android:text="🌡️" android:textSize="@dimen/text_main" />
        <TextView android:id="@+id/weatherText" android:layout_width="wrap_content" android:layout_height="wrap_content"
            android:maxLines="1" android:ellipsize="end" android:text="@string/weather_loading"
            android:textColor="{weather_color}" android:textSize="@dimen/text_main" />
    </LinearLayout>'''
    parts = [d, t] if date_first else [t, d]
    if weather:
        parts.append(wx)
    return "\n".join(parts)


def texts(title_size="@dimen/text_title", source=True, source_color="?attr/nlAccent", title_font="sans-serif-medium",
          artist_size="@dimen/text_sec", gravity="start", maxw=None):
    g = f' android:gravity="{gravity}"'
    out = []
    if source:
        out.append(f'''    <TextView android:id="@+id/mediaSource" android:layout_width="match_parent" android:layout_height="wrap_content"{g}
        android:maxLines="1" android:ellipsize="end" android:textAllCaps="true" android:letterSpacing="0.1"
        android:fontFamily="sans-serif-medium" android:textColor="{source_color}" android:textSize="@dimen/text_small" />''')
    out.append(f'''    <TextView android:id="@+id/mediaTitle" android:layout_width="match_parent" android:layout_height="wrap_content"{g}
        android:maxLines="1" android:ellipsize="end" android:fontFamily="{title_font}" android:text="@string/media_idle_title"
        android:textColor="?attr/nlText" android:textSize="{title_size}" />''')
    out.append(f'''    <TextView android:id="@+id/mediaArtist" android:layout_width="match_parent" android:layout_height="wrap_content"{g}
        android:maxLines="1" android:ellipsize="end" android:textColor="?attr/nlSecondary" android:textSize="{artist_size}" />''')
    return "\n".join(out)


def progress(times=True, height="@dimen/progress_h", margin_top="8dp"):
    p = f'''    <ProgressBar android:id="@+id/mediaProgress" style="?android:attr/progressBarStyleHorizontal"
        android:layout_width="match_parent" android:layout_height="{height}" android:layout_marginTop="{margin_top}"
        android:max="1000" android:progress="0" android:progressDrawable="@drawable/nl_progress" android:visibility="gone" />'''
    if not times:
        return p
    return p + '''
    <LinearLayout android:layout_width="match_parent" android:layout_height="wrap_content" android:orientation="horizontal">
        <TextView android:id="@+id/mediaPosition" android:layout_width="0dp" android:layout_height="wrap_content" android:layout_weight="1"
            android:textColor="?attr/nlSecondary" android:textSize="@dimen/text_small" android:visibility="gone" />
        <TextView android:id="@+id/mediaDuration" android:layout_width="wrap_content" android:layout_height="wrap_content"
            android:textColor="?attr/nlSecondary" android:textSize="@dimen/text_small" android:visibility="gone" />
    </LinearLayout>'''


def buttons(bg, bg_main, tint=None, tint_main=None, size="@dimen/touch", size_main="@dimen/touch", gap="10dp",
            gravity="center_vertical", margin_top="8dp", pad="@dimen/media_icon_padding"):
    t = f' android:tint="{tint}"' if tint else ""
    tm = f' android:tint="{tint_main}"' if tint_main else ""

    def b(i, src, bgx, sz, tt, extra=""):
        return (f'''        <ImageButton android:id="@+id/{i}" android:layout_width="{sz}" android:layout_height="{sz}"
            android:background="@drawable/{bgx}" android:src="@drawable/{src}" android:scaleType="fitCenter"
            android:padding="{pad}" android:contentDescription="@string/{ {"btnPrev": "previous", "btnPlay": "play_pause", "btnNext": "next"}[i]}"{tt}{extra} />''')
    return f'''    <LinearLayout android:layout_width="wrap_content" android:layout_height="wrap_content" android:layout_marginTop="{margin_top}"
        android:layout_gravity="{gravity}" android:gravity="center_vertical" android:orientation="horizontal">
{b("btnPrev", "ic_prev", bg, size, t)}
{b("btnPlay", "ic_play", bg_main, size_main, tm, f' android:layout_marginStart="{gap}" android:layout_marginEnd="{gap}"')}
{b("btnNext", "ic_next", bg, size, t)}
    </LinearLayout>'''


def art(size, bg=None, pad="0dp"):
    b = f' android:background="@drawable/{bg}" android:padding="{pad}"' if bg else ""
    return f'''<ImageView android:id="@+id/mediaArt" android:layout_width="{size}" android:layout_height="{size}"
            android:contentDescription="@string/album_art" android:scaleType="centerCrop" android:src="@drawable/ic_music"{b} />'''


def pill(i, bg, icon, label, icon_size="@dimen/pill_icon", tint=None, text_color="?attr/nlText", width="wrap_content",
         height="@dimen/dock_h", weight=None, pad_h="18dp", text_size="@dimen/text_main", caps=False, vertical=False, margin=""):
    tt = f' android:tint="{tint}"' if tint else ""
    wt = f' android:layout_weight="{weight}"' if weight else ""
    c = ' android:textAllCaps="true" android:letterSpacing="0.08"' if caps else ""
    orient = "vertical" if vertical else "horizontal"
    lm = 'android:layout_marginTop="6dp"' if vertical else 'android:layout_marginStart="10dp"'
    return f'''<LinearLayout android:id="@+id/{i}" android:layout_width="{width}" android:layout_height="{height}"{wt}{margin}
            android:minHeight="64dp" android:background="@drawable/{bg}" android:clickable="true" android:focusable="true"
            android:gravity="center" android:orientation="{orient}" android:paddingStart="{pad_h}" android:paddingEnd="{pad_h}">
            <ImageView android:layout_width="{icon_size}" android:layout_height="{icon_size}" android:contentDescription="@null"
                android:scaleType="fitCenter" android:src="@drawable/{icon}"{tt} />
            <TextView android:layout_width="wrap_content" android:layout_height="wrap_content" {lm}
                android:maxLines="1" android:text="@string/{label}" android:textColor="{text_color}" android:textSize="{text_size}"{c} />
        </LinearLayout>'''


FAVGRID = '''<LinearLayout android:id="@+id/favGrid" android:layout_width="match_parent" android:layout_height="0dp"
        android:layout_weight="1" android:orientation="vertical"{extra} />'''


def favgrid(extra=""):
    return FAVGRID.format(extra=extra)


# ================================================================ 01 NTG Chrome
def ntg():
    return f'''<LinearLayout <ROOT_NS> android:layout_width="match_parent" android:layout_height="match_parent"
    android:orientation="vertical" android:padding="@dimen/pad">
    <LinearLayout android:layout_width="match_parent" android:layout_height="wrap_content" android:orientation="horizontal">
        <LinearLayout android:layout_width="0dp" android:layout_height="wrap_content" android:layout_weight="0.42" android:orientation="vertical">
{clock("@dimen/text_clock_xl", shadow=True, date_color="?attr/nlSecondary")}
        </LinearLayout>
        <LinearLayout android:id="@+id/mediaCard" android:layout_width="0dp" android:layout_height="wrap_content" android:layout_weight="0.58"
            android:background="@drawable/ntg_glass" android:clickable="true" android:focusable="true" android:gravity="center_vertical"
            android:orientation="horizontal" android:padding="@dimen/card_pad">
            {art("@dimen/cover_ntg")}
            <LinearLayout android:layout_width="0dp" android:layout_height="wrap_content" android:layout_weight="1"
                android:layout_marginStart="@dimen/card_pad" android:orientation="vertical">
{texts()}
{progress(times=False, margin_top="4dp")}
                <LinearLayout android:layout_width="match_parent" android:layout_height="wrap_content" android:gravity="center_vertical" android:orientation="horizontal">
{buttons("ntg_btn", "ntg_btn_main", margin_top="0dp")}
                    <View android:layout_width="0dp" android:layout_height="1dp" android:layout_weight="1" />
                    <TextView android:id="@+id/mediaPosition" android:layout_width="wrap_content" android:layout_height="wrap_content"
                        android:textColor="?attr/nlSecondary" android:textSize="@dimen/text_small" android:visibility="gone" />
                    <TextView android:id="@+id/mediaDuration" android:layout_width="wrap_content" android:layout_height="wrap_content"
                        android:textColor="?attr/nlSecondary" android:textSize="@dimen/text_small" android:visibility="gone" />
                </LinearLayout>
            </LinearLayout>
        </LinearLayout>
    </LinearLayout>
    <View android:layout_width="match_parent" android:layout_height="1dp" android:layout_marginTop="@dimen/gap" android:background="@drawable/ntg_horizon" />
    {favgrid(' android:layout_marginTop="@dimen/gap"')}
    <LinearLayout android:layout_width="match_parent" android:layout_height="wrap_content" android:orientation="horizontal">
        {pill("btnApps", "ntg_pill", "ntg_applications", "apps")}
        <View android:layout_width="0dp" android:layout_height="1dp" android:layout_weight="1" />
        {pill("btnSettings", "ntg_pill", "ntg_parametres", "settings")}
    </LinearLayout>
</LinearLayout>'''


# ================================================================ 02 MBUX Sapphire
def mbux():
    amb = '''<View android:layout_width="match_parent" android:layout_height="14dp" android:layout_gravity="{g}" android:background="@drawable/mbux_ambient_glow" />
    <View android:layout_width="match_parent" android:layout_height="2dp" android:layout_gravity="{g}" android:layout_marginTop="{mt}" android:layout_marginBottom="{mb}" android:background="@drawable/mbux_ambient" />'''
    return f'''<FrameLayout <ROOT_NS> android:layout_width="match_parent" android:layout_height="match_parent">
    {amb.format(g="top", mt="6dp", mb="0dp")}
    {amb.format(g="bottom", mt="0dp", mb="6dp")}
    <LinearLayout android:layout_width="match_parent" android:layout_height="match_parent" android:orientation="horizontal"
        android:paddingStart="@dimen/pad" android:paddingEnd="@dimen/pad" android:paddingTop="16dp" android:paddingBottom="16dp">
        <LinearLayout android:layout_width="0dp" android:layout_height="match_parent" android:layout_weight="0.29" android:orientation="vertical">
            <LinearLayout android:layout_width="match_parent" android:layout_height="0dp" android:layout_weight="0.44"
                android:background="@drawable/mbux_panel" android:gravity="center_vertical" android:orientation="vertical" android:padding="@dimen/card_pad">
{clock("@dimen/text_clock_xl", font="sans-serif-thin", weather_color="?attr/nlAccent")}
            </LinearLayout>
            <LinearLayout android:id="@+id/mediaCard" android:layout_width="match_parent" android:layout_height="0dp" android:layout_weight="0.56"
                android:layout_marginTop="@dimen/gap" android:background="@drawable/mbux_panel" android:clickable="true" android:focusable="true"
                android:gravity="center" android:orientation="vertical" android:padding="@dimen/card_pad">
                {art("@dimen/cover_mbux")}
                <LinearLayout android:layout_width="match_parent" android:layout_height="wrap_content" android:layout_marginTop="6dp" android:orientation="vertical">
{texts(source=False, gravity="center", title_font="sans-serif")}
                </LinearLayout>
            </LinearLayout>
        </LinearLayout>
        <LinearLayout android:layout_width="0dp" android:layout_height="match_parent" android:layout_weight="0.71"
            android:layout_marginStart="@dimen/gap" android:orientation="vertical">
            <LinearLayout android:layout_width="match_parent" android:layout_height="0dp" android:layout_weight="0.6"
                android:background="@drawable/mbux_panel" android:orientation="vertical" android:padding="@dimen/gap">
                {favgrid()}
            </LinearLayout>
            <LinearLayout android:layout_width="match_parent" android:layout_height="0dp" android:layout_weight="0.4"
                android:layout_marginTop="@dimen/gap" android:background="@drawable/mbux_panel" android:gravity="center_vertical"
                android:orientation="vertical" android:paddingStart="@dimen/card_pad" android:paddingEnd="@dimen/card_pad">
                <LinearLayout android:layout_width="match_parent" android:layout_height="wrap_content" android:orientation="horizontal">
                    <TextView android:id="@+id/mediaSource" android:layout_width="0dp" android:layout_height="wrap_content" android:layout_weight="1"
                        android:maxLines="1" android:ellipsize="end" android:textAllCaps="true" android:letterSpacing="0.15"
                        android:fontFamily="sans-serif-medium" android:textColor="?attr/nlAccent" android:textSize="@dimen/text_small" />
                    <TextView android:id="@+id/mediaPosition" android:layout_width="wrap_content" android:layout_height="wrap_content"
                        android:layout_marginEnd="8dp" android:textColor="?attr/nlSecondary" android:textSize="@dimen/text_small" android:visibility="gone" />
                    <TextView android:id="@+id/mediaDuration" android:layout_width="wrap_content" android:layout_height="wrap_content"
                        android:textColor="?attr/nlSecondary" android:textSize="@dimen/text_small" android:visibility="gone" />
                </LinearLayout>
{progress(times=False, height="3dp")}
                <LinearLayout android:layout_width="match_parent" android:layout_height="wrap_content" android:layout_marginTop="8dp"
                    android:gravity="center_vertical" android:orientation="horizontal">
{buttons("mbux_btn", "mbux_btn_main", tint="?attr/nlText", tint_main="?attr/nlText", margin_top="0dp")}
                    <View android:layout_width="0dp" android:layout_height="1dp" android:layout_weight="1" />
                    {pill("btnApps", "mbux_pill", "ic_apps", "apps", icon_size="@dimen/small_icon", tint="?attr/nlAccent", pad_h="12dp")}
                    {pill("btnSettings", "mbux_pill", "ic_settings", "settings", icon_size="@dimen/small_icon", tint="?attr/nlAccent", pad_h="12dp", margin=' android:layout_marginStart="8dp"')}
                </LinearLayout>
            </LinearLayout>
        </LinearLayout>
    </LinearLayout>
</FrameLayout>'''


# ================================================================ 03 Obsidian Black
def obsidian():
    return f'''<LinearLayout <ROOT_NS> android:layout_width="match_parent" android:layout_height="match_parent"
    android:orientation="vertical" android:padding="@dimen/pad">
    <LinearLayout android:layout_width="match_parent" android:layout_height="wrap_content" android:orientation="horizontal">
        <LinearLayout android:layout_width="0dp" android:layout_height="wrap_content" android:layout_weight="0.33"
            android:layout_gravity="center_vertical" android:orientation="vertical">
{clock("@dimen/text_clock_xl", font="sans-serif", date_caps=True, date_size="@dimen/text_sec", date_letter="0.12")}
        </LinearLayout>
        <View android:layout_width="@dimen/obs_arc_w" android:layout_height="match_parent" android:layout_marginStart="10dp"
            android:layout_marginEnd="18dp" android:rotation="4" android:background="@drawable/obsidian_alu" />
        <LinearLayout android:id="@+id/mediaCard" android:layout_width="0dp" android:layout_height="wrap_content" android:layout_weight="0.67"
            android:clickable="true" android:focusable="true" android:gravity="center_vertical" android:orientation="horizontal">
            {art("@dimen/cover_obs", bg="obsidian_frame", pad="3dp")}
            <LinearLayout android:layout_width="0dp" android:layout_height="wrap_content" android:layout_weight="1"
                android:layout_marginStart="16dp" android:orientation="vertical">
{texts(source_color="?attr/nlSecondary", title_size="@dimen/text_title_xl")}
{progress()}
{buttons("obsidian_btn", "obsidian_btn_main", tint="?attr/nlText", margin_top="2dp")}
            </LinearLayout>
        </LinearLayout>
    </LinearLayout>
    <View android:layout_width="match_parent" android:layout_height="1dp" android:layout_marginTop="@dimen/gap" android:background="@drawable/obsidian_alu_h" />
    {favgrid(' android:layout_marginTop="@dimen/gap"')}
    <LinearLayout android:layout_width="match_parent" android:layout_height="wrap_content" android:orientation="horizontal">
        {pill("btnApps", "obsidian_pill", "ic_apps", "apps", icon_size="@dimen/small_icon", tint="?attr/nlText")}
        <View android:layout_width="0dp" android:layout_height="1dp" android:layout_weight="1" />
        {pill("btnSettings", "obsidian_pill", "ic_settings", "settings", icon_size="@dimen/small_icon", tint="?attr/nlText")}
    </LinearLayout>
</LinearLayout>'''


# ================================================================ 04 Glacier Day
def glacier():
    rail_btn = lambda i, icon, label: pill(i, "glacier_tile", icon, label, icon_size="@dimen/small_icon", tint="?attr/nlAccent",
                                          width="match_parent", height="wrap_content", vertical=True, pad_h="6dp",
                                          margin=' android:layout_marginBottom="@dimen/gap" android:paddingTop="14dp" android:paddingBottom="14dp"')
    return f'''<LinearLayout <ROOT_NS> android:layout_width="match_parent" android:layout_height="match_parent" android:orientation="horizontal">
    <LinearLayout android:layout_width="@dimen/rail_w" android:layout_height="match_parent" android:background="@drawable/glacier_rail"
        android:orientation="vertical" android:padding="@dimen/gap">
        {rail_btn("btnApps", "ic_apps", "apps")}
        {rail_btn("btnSettings", "ic_settings", "settings")}
    </LinearLayout>
    <LinearLayout android:layout_width="0dp" android:layout_height="match_parent" android:layout_weight="0.42" android:orientation="vertical"
        android:paddingStart="@dimen/pad" android:paddingTop="@dimen/pad" android:paddingBottom="@dimen/pad">
        <LinearLayout android:layout_width="match_parent" android:layout_height="wrap_content" android:background="@drawable/glacier_card"
            android:orientation="vertical" android:padding="@dimen/card_pad">
{clock("@dimen/text_clock_l")}
        </LinearLayout>
        <LinearLayout android:id="@+id/mediaCard" android:layout_width="match_parent" android:layout_height="0dp" android:layout_weight="1"
            android:layout_marginTop="@dimen/gap" android:background="@drawable/glacier_media" android:clickable="true" android:focusable="true"
            android:gravity="center_vertical" android:orientation="vertical" android:padding="@dimen/card_pad">
            <LinearLayout android:layout_width="match_parent" android:layout_height="wrap_content" android:gravity="center_vertical" android:orientation="horizontal">
                {art("@dimen/cover_glacier")}
                <LinearLayout android:layout_width="0dp" android:layout_height="wrap_content" android:layout_weight="1"
                    android:layout_marginStart="10dp" android:orientation="vertical">
{texts(source_color="#E6FFFFFF").replace('android:textColor="?attr/nlText"', 'android:textColor="#FFFFFFFF"').replace('android:textColor="?attr/nlSecondary"', 'android:textColor="#F2FFFFFF"')}
                </LinearLayout>
            </LinearLayout>
{progress().replace('android:textColor="?attr/nlSecondary"', 'android:textColor="#F2FFFFFF"')}
{buttons("glacier_btn", "glacier_btn_main", tint="#FFFFFFFF", tint_main="?attr/nlOnAccent", gravity="center_horizontal", gap="8dp", margin_top="4dp")}
        </LinearLayout>
    </LinearLayout>
    <LinearLayout android:layout_width="0dp" android:layout_height="match_parent" android:layout_weight="0.58" android:layout_margin="@dimen/pad"
        android:background="@drawable/glacier_card" android:orientation="vertical" android:padding="@dimen/card_pad">
        <LinearLayout android:layout_width="match_parent" android:layout_height="wrap_content" android:gravity="center_vertical" android:orientation="horizontal">
            <TextView android:layout_width="0dp" android:layout_height="wrap_content" android:layout_weight="1" android:fontFamily="sans-serif-medium"
                android:text="@string/shortcuts" android:textColor="?attr/nlText" android:textSize="@dimen/text_title" />
            <TextView android:layout_width="wrap_content" android:layout_height="wrap_content" android:text="@string/long_press_hint"
                android:textColor="?attr/nlSecondary" android:textSize="@dimen/text_small" />
        </LinearLayout>
        {favgrid(' android:layout_marginTop="@dimen/gap"')}
    </LinearLayout>
</LinearLayout>'''


# ================================================================ 05 iOS Glass
def ios():
    side_btn = lambda i, icon, label: f'''<LinearLayout android:id="@+id/{i}" android:layout_width="match_parent" android:layout_height="wrap_content"
            android:layout_marginBottom="18dp" android:clickable="true" android:focusable="true" android:gravity="center" android:orientation="vertical">
            <FrameLayout android:layout_width="@dimen/touch_main" android:layout_height="@dimen/touch_main" android:background="@drawable/ios_side_btn">
                <ImageView android:layout_width="@dimen/small_icon" android:layout_height="@dimen/small_icon" android:layout_gravity="center"
                    android:contentDescription="@null" android:src="@drawable/{icon}" android:tint="?attr/nlIconBase" />
            </FrameLayout>
            <TextView android:layout_width="wrap_content" android:layout_height="wrap_content" android:layout_marginTop="4dp"
                android:fontFamily="sans-serif-medium" android:maxLines="1" android:text="@string/{label}"
                android:textColor="?attr/nlText" android:textSize="@dimen/text_caption" />
        </LinearLayout>'''
    return f'''<LinearLayout <ROOT_NS> android:layout_width="match_parent" android:layout_height="match_parent"
    android:orientation="horizontal" android:padding="@dimen/pad">
    <LinearLayout android:layout_width="@dimen/side_w" android:layout_height="match_parent" android:background="@drawable/ios_glass"
        android:gravity="center" android:orientation="vertical" android:paddingTop="18dp">
        {side_btn("btnApps", "ic_apps", "apps")}
        {side_btn("btnSettings", "ic_settings", "settings")}
    </LinearLayout>
    <LinearLayout android:layout_width="0dp" android:layout_height="match_parent" android:layout_weight="0.42"
        android:layout_marginStart="@dimen/gap" android:orientation="vertical">
        <LinearLayout android:layout_width="match_parent" android:layout_height="wrap_content" android:background="@drawable/ios_glass"
            android:orientation="vertical" android:padding="@dimen/card_pad">
{clock("@dimen/text_clock_xl", font="sans-serif-thin", date_first=True, date_size="@dimen/text_sec")}
        </LinearLayout>
        <LinearLayout android:id="@+id/mediaCard" android:layout_width="match_parent" android:layout_height="0dp" android:layout_weight="1"
            android:layout_marginTop="@dimen/gap" android:background="@drawable/ios_glass" android:clickable="true" android:focusable="true"
            android:gravity="center_vertical" android:orientation="vertical" android:padding="@dimen/card_pad">
            <LinearLayout android:layout_width="match_parent" android:layout_height="wrap_content" android:gravity="center_vertical" android:orientation="horizontal">
                {art("@dimen/cover_ios")}
                <LinearLayout android:layout_width="0dp" android:layout_height="wrap_content" android:layout_weight="1"
                    android:layout_marginStart="10dp" android:orientation="vertical">
{texts(source_color="?attr/nlSecondary")}
                </LinearLayout>
            </LinearLayout>
{progress(times=False)}
{buttons("ios_btn", "ios_btn", tint="?attr/nlIconBase", tint_main="?attr/nlIconBase", gravity="center_horizontal", gap="16dp", margin_top="6dp")}
        </LinearLayout>
    </LinearLayout>
    <LinearLayout android:layout_width="0dp" android:layout_height="match_parent" android:layout_weight="0.58"
        android:layout_marginStart="@dimen/gap" android:orientation="vertical" android:paddingTop="@dimen/pad" android:paddingBottom="@dimen/pad">
        {favgrid()}
    </LinearLayout>
</LinearLayout>'''


# ================================================================ 06 Samsung Aurora
def aurora():
    return f'''<LinearLayout <ROOT_NS> android:layout_width="match_parent" android:layout_height="match_parent"
    android:orientation="vertical" android:padding="@dimen/pad">
    <LinearLayout android:layout_width="match_parent" android:layout_height="0dp" android:layout_weight="1" android:orientation="horizontal">
        <FrameLayout android:id="@+id/mediaCard" android:layout_width="wrap_content" android:layout_height="wrap_content"
            android:clickable="true" android:focusable="true" android:foreground="?android:attr/selectableItemBackground">
            {art("@dimen/cover_aurora")}
        </FrameLayout>
        <LinearLayout android:layout_width="0dp" android:layout_height="wrap_content" android:layout_weight="1"
            android:layout_marginStart="@dimen/card_pad" android:layout_marginEnd="@dimen/card_pad" android:orientation="vertical">
{texts(title_size="@dimen/text_title_xl", title_font="sans-serif-medium", artist_size="@dimen/text_main")}
{progress(height="5dp", margin_top="12dp")}
{buttons("aurora_btn", "aurora_btn_main", tint="?attr/nlText", tint_main="?attr/nlOnAccent", size_main="@dimen/touch_main", gravity="center_horizontal", gap="22dp", margin_top="2dp")}
        </LinearLayout>
        <LinearLayout android:layout_width="wrap_content" android:layout_height="wrap_content" android:gravity="end" android:orientation="vertical">
{clock("@dimen/text_clock_l", gravity="end", date_size="@dimen/text_sec")}
            {pill("btnApps", "aurora_pill", "ic_apps", "apps", icon_size="@dimen/small_icon", tint="?attr/nlAccent", margin=' android:layout_marginTop="@dimen/gap"', pad_h="14dp")}
            {pill("btnSettings", "aurora_pill", "ic_settings", "settings", icon_size="@dimen/small_icon", tint="?attr/nlAccent", margin=' android:layout_marginTop="@dimen/gap"', pad_h="14dp")}
        </LinearLayout>
    </LinearLayout>
    <LinearLayout android:layout_width="match_parent" android:layout_height="@dimen/aurora_dock_h" android:layout_marginTop="@dimen/gap"
        android:background="@drawable/aurora_dock" android:orientation="vertical" android:padding="4dp">
        {favgrid()}
    </LinearLayout>
</LinearLayout>'''


# ================================================================ compact (< 400 dp)
COMPACT = {  # famille : (carte, bouton, bouton principal, teinte, teinte principal, pilule, icône apps, icône réglages, teinte pilule)
    "ntg": ("ntg_glass", "ntg_btn", "ntg_btn_main", None, None, "ntg_pill", "ntg_applications", "ntg_parametres", None),
    "mbux": ("mbux_panel", "mbux_btn", "mbux_btn_main", "?attr/nlText", "?attr/nlText", "mbux_pill", "ic_apps", "ic_settings", "?attr/nlAccent"),
    "obsidian": ("obsidian_pill", "obsidian_btn", "obsidian_btn_main", "?attr/nlText", None, "obsidian_pill", "ic_apps", "ic_settings", "?attr/nlText"),
    "glacier": ("glacier_card", "glacier_tile", "glacier_media", "?attr/nlAccent", "#FFFFFFFF", "glacier_tile", "ic_apps", "ic_settings", "?attr/nlAccent"),
    "ios": ("ios_glass", "ios_btn", "ios_btn", "?attr/nlIconBase", "?attr/nlIconBase", "ios_side_btn", "ic_apps", "ic_settings", "?attr/nlIconBase"),
    "aurora": ("aurora_pill", "aurora_btn", "aurora_btn_main", "?attr/nlText", "?attr/nlOnAccent", "aurora_pill", "ic_apps", "ic_settings", "?attr/nlAccent"),
}


def compact(fam):
    card, b, bm, t, tm, pl, ia, isx, tp = COMPACT[fam]
    small = "@dimen/small_icon" if tp else "@dimen/pill_icon"
    return f'''<LinearLayout <ROOT_NS> android:layout_width="match_parent" android:layout_height="match_parent"
    android:orientation="vertical" android:padding="@dimen/pad">
    <LinearLayout android:layout_width="match_parent" android:layout_height="wrap_content" android:orientation="horizontal">
        <LinearLayout android:layout_width="wrap_content" android:layout_height="wrap_content" android:background="@drawable/{card}"
            android:layout_gravity="center_vertical" android:gravity="center_vertical" android:orientation="vertical" android:paddingStart="@dimen/card_pad" android:paddingEnd="@dimen/card_pad">
            <TextClock android:id="@+id/clockTime" android:layout_width="wrap_content" android:layout_height="wrap_content"
                android:format12Hour="HH:mm" android:format24Hour="HH:mm" android:fontFamily="sans-serif-light" android:includeFontPadding="false"
                android:textColor="?attr/nlText" android:textSize="@dimen/text_clock_xl" />
            <TextClock android:id="@+id/clockDate" android:layout_width="wrap_content" android:layout_height="wrap_content"
                android:format12Hour="EEE d MMM" android:format24Hour="EEE d MMM" android:maxLines="1"
                android:textColor="?attr/nlSecondary" android:textSize="@dimen/text_sec" />
            <LinearLayout android:layout_width="wrap_content" android:layout_height="wrap_content" android:gravity="center_vertical" android:orientation="horizontal">
                <TextView android:id="@+id/weatherIcon" android:layout_width="wrap_content" android:layout_height="wrap_content"
                    android:layout_marginEnd="4dp" android:text="🌡️" android:textSize="@dimen/text_sec" />
                <TextView android:id="@+id/weatherText" android:layout_width="wrap_content" android:layout_height="wrap_content"
                    android:maxLines="1" android:text="@string/weather_loading" android:textColor="?attr/nlText" android:textSize="@dimen/text_sec" />
            </LinearLayout>
        </LinearLayout>
        <LinearLayout android:id="@+id/mediaCard" android:layout_width="0dp" android:layout_height="wrap_content" android:layout_weight="1"
            android:layout_marginStart="@dimen/gap" android:background="@drawable/{card}" android:clickable="true" android:focusable="true"
            android:gravity="center_vertical" android:orientation="horizontal" android:padding="4dp">
            {art("@dimen/cover_" + {"ntg": "ntg", "mbux": "mbux", "obsidian": "obs", "glacier": "glacier", "ios": "ios", "aurora": "aurora"}[fam]).replace("cover_aurora", "cover_ntg")}
            <LinearLayout android:layout_width="0dp" android:layout_height="wrap_content" android:layout_weight="1"
                android:layout_marginStart="8dp" android:orientation="vertical">
{texts(title_size="@dimen/text_main")}
{progress(times=False, margin_top="4dp")}
            </LinearLayout>
{buttons(b, bm, tint=t, tint_main=tm, margin_top="0dp", gap="2dp")}
        </LinearLayout>
    </LinearLayout>
    {favgrid(' android:layout_marginTop="@dimen/gap" android:layout_marginBottom="@dimen/gap"')}
    <LinearLayout android:layout_width="match_parent" android:layout_height="wrap_content" android:orientation="horizontal">
        {pill("btnApps", pl, ia, "apps", icon_size=small, tint=tp, width="0dp", weight="1")}
        {pill("btnSettings", pl, isx, "settings", icon_size=small, tint=tp, width="0dp", weight="1", margin=' android:layout_marginStart="@dimen/gap"')}
    </LinearLayout>
</LinearLayout>'''


# ================================================================ tuiles de favoris
def item(fam):
    lab = lambda extra="", color="?attr/nlText", lines="2": f'''    <TextView android:id="@+id/favLabel" android:layout_width="match_parent" android:layout_height="wrap_content"
        android:layout_marginTop="4dp" android:ellipsize="end" android:gravity="center" android:maxLines="{lines}" android:lineSpacingMultiplier="0.95"
        android:textColor="{color}" android:textSize="@dimen/text_main"{extra} />'''
    icon = lambda size, bg="", pad="0dp": f'''    <ImageView android:id="@+id/favIcon" android:layout_width="{size}" android:layout_height="{size}" android:adjustViewBounds="false"
        android:contentDescription="@null" android:scaleType="fitCenter" android:padding="{pad}"{bg} />'''
    root = lambda bg, inner, pad="2dp": f'''<LinearLayout <ROOT_NS> android:layout_width="0dp" android:layout_height="match_parent"
    android:background="@drawable/{bg}" android:clickable="true" android:focusable="true" android:gravity="center"
    android:minHeight="64dp" android:orientation="vertical" android:padding="{pad}">
{inner}
</LinearLayout>'''
    if fam == "ntg":   # PNG 3D posée telle quelle, sans écrin
        return root("bg_fav", icon("@dimen/fav_png") + "\n" + lab(' android:shadowColor="#99000A28" android:shadowDy="2" android:shadowRadius="5"', lines="1"))
    if fam == "mbux":
        return root("mbux_tile", icon("@dimen/fav_glyph") + "\n" + lab(lines="1"), pad="4dp")
    if fam == "obsidian":
        return root("bg_fav", icon("@dimen/fav_glyph") + "\n" + lab())
    if fam == "glacier":
        return root("glacier_tile", icon("@dimen/fav_glyph_bg", ' android:background="@drawable/glacier_glyph_bg"', "@dimen/tile_margin").replace(
            'android:padding="@dimen/tile_margin"', 'android:padding="14dp"') + "\n" + lab(), pad="4dp")
    if fam == "ios":
        return root("bg_fav", icon("@dimen/fav_squircle", ' android:background="@drawable/ios_squircle"', "@dimen/fav_squircle_pad")
                    + "\n" + lab(' android:fontFamily="sans-serif-medium"', lines="1"))
    if fam == "aurora":
        return root("bg_fav", icon("@dimen/fav_chip", ' android:background="@drawable/aurora_chip"', "14dp") + "\n" + lab(' android:fontFamily="sans-serif-medium"'))


FAMS = {"ntg": ntg, "mbux": mbux, "obsidian": obsidian, "glacier": glacier, "ios": ios, "aurora": aurora}
NAMES = {"ntg": "Mercedes NTG Chrome", "mbux": "MBUX Sapphire", "obsidian": "Obsidian Black", "glacier": "Glacier Day",
         "ios": "iOS Glass", "aurora": "Samsung Aurora"}

if __name__ == "__main__":
    for fam, fn in FAMS.items():
        save("layout-h400dp", f"activity_main_{fam}", fn(), f"Accueil {NAMES[fam]} — paliers moyen et grand (maquette validée v1.4).")
        save("layout", f"activity_main_{fam}", compact(fam), f"Accueil {NAMES[fam]} — palier compact (< 400 dp de haut).")
        save("layout", f"item_fav_{fam}", item(fam), f"Tuile de favori {NAMES[fam]}.")
    print("18 mises en page générées")
