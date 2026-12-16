# API 33

## Écran d'accueil disponible (PackageManager)
```
      name=com.optimum.nissanlauncher.MainActivity
      packageName=com.optimum.nissanlauncher
        packageName=com.optimum.nissanlauncher
      name=com.android.settings.FallbackHome
      packageName=com.android.settings
        name=com.android.settings.SettingsApplication
        packageName=com.android.settings
```

| Configuration | Résultat |
|---|---|
| Accueil · 800x480 · 160 dpi (800×480 dp) · police ×1.0 | ✅ OK |
| Tiroir · 800x480 · 160 dpi (800×480 dp) · police ×1.0 (54 vues dans la grille) | ✅ OK |
| Accueil · 800x480 · 160 dpi (800×480 dp) · police ×1.3 | ✅ OK |
| Tiroir · 800x480 · 160 dpi (800×480 dp) · police ×1.3 (54 vues dans la grille) | ✅ OK |
| Accueil · 800x480 · 240 dpi (533×320 dp) · police ×1.0 | ✅ OK |
| Tiroir · 800x480 · 240 dpi (533×320 dp) · police ×1.0 (24 vues dans la grille) | ✅ OK |
| Accueil · 800x480 · 240 dpi (533×320 dp) · police ×1.3 | ✅ OK |
| Tiroir · 800x480 · 240 dpi (533×320 dp) · police ×1.3 (24 vues dans la grille) | ✅ OK |
| Accueil · 1024x600 · 160 dpi (1024×600 dp) · police ×1.0 | ⚠️ cibles < 64 dp : btnSettings 64×14 dp, btnHome 140×14 dp, btnWork 125×14 dp ; `btnHomeLabel` écrasé (0 dp de haut) ; `btnWorkLabel` écrasé (0 dp de haut) |
| Tiroir · 1024x600 · 160 dpi (1024×600 dp) · police ×1.0 (54 vues dans la grille) | ✅ OK |
| Accueil · 1024x600 · 160 dpi (1024×600 dp) · police ×1.3 | ⚠️ cibles < 64 dp : btnSettings 64×14 dp, btnHome 158×14 dp, btnWork 141×14 dp ; `btnHomeLabel` écrasé (0 dp de haut) ; `btnWorkLabel` écrasé (0 dp de haut) |
| Tiroir · 1024x600 · 160 dpi (1024×600 dp) · police ×1.3 (54 vues dans la grille) | ✅ OK |
| Accueil · 1024x600 · 213 dpi (769×450 dp) · police ×1.0 | ✅ OK |
| Tiroir · 1024x600 · 213 dpi (769×450 dp) · police ×1.0 (54 vues dans la grille) | ✅ OK |
| Accueil · 1024x600 · 213 dpi (769×450 dp) · police ×1.3 | ✅ OK |
| Tiroir · 1024x600 · 213 dpi (769×450 dp) · police ×1.3 (54 vues dans la grille) | ✅ OK |
| Accueil · 1280x720 · 240 dpi (853×480 dp) · police ×1.0 | ✅ OK |
| Tiroir · 1280x720 · 240 dpi (853×480 dp) · police ×1.0 (54 vues dans la grille) | ✅ OK |
| Accueil · 1280x720 · 240 dpi (853×480 dp) · police ×1.3 | ⚠️ cibles < 64 dp : LinearLayout 84×58 dp, LinearLayout 84×58 dp, LinearLayout 84×59 dp, LinearLayout 84×59 dp |
| Tiroir · 1280x720 · 240 dpi (853×480 dp) · police ×1.3 (54 vues dans la grille) | ✅ OK |
| Accueil · 1280x720 · 320 dpi (640×360 dp) · police ×1.0 | ✅ OK |
| Tiroir · 1280x720 · 320 dpi (640×360 dp) · police ×1.0 (40 vues dans la grille) | ✅ OK |
| Accueil · 1280x720 · 320 dpi (640×360 dp) · police ×1.3 | ✅ OK |
| Tiroir · 1280x720 · 320 dpi (640×360 dp) · police ×1.3 (40 vues dans la grille) | ✅ OK |

## Thèmes (jour / nuit)

| Configuration | Résultat |
|---|---|
| Cockpit jour · 800x480 · 240 dpi | ✅ OK |
| Cockpit nuit · 800x480 · 240 dpi | ✅ OK |
| Cockpit jour · 800x480 · 160 dpi | ✅ OK |
| Cockpit nuit · 800x480 · 160 dpi | ✅ OK |
| Cockpit jour · 1024x600 · 160 dpi | ⚠️ cibles < 64 dp : btnSettings 64×38 dp, btnHome 140×38 dp, btnWork 125×38 dp |
| Cockpit nuit · 1024x600 · 160 dpi | ⚠️ cibles < 64 dp : btnSettings 64×38 dp, btnHome 140×38 dp, btnWork 125×38 dp |
| Cockpit jour · 1280x720 · 240 dpi | ✅ OK |
| Cockpit nuit · 1280x720 · 240 dpi | ✅ OK |

## Tiroir, menus et sélecteur d'icônes

- jour_drawer.png : tiroir d'applications
- jour_drawer_clavier.png : recherche avec le clavier ouvert
- jour_carte_plein_ecran.png : carte OpenStreetMap plein écran
- jour_settings.png : menu Paramètres
- jour_edit_home.png : modifier l'accueil
- jour_changer_applis.png : changer les applications et le lecteur audio
- jour_domicile.png : saisie de l'adresse Domicile
- jour_edit_menu.png : menu de personnalisation
- jour_icon_grid.png : grille des icônes (début)
- jour_icon_grid_2/3.png : grille des icônes (suite)
- nuit_drawer.png : tiroir d'applications
- nuit_drawer_clavier.png : recherche avec le clavier ouvert
- nuit_carte_plein_ecran.png : carte OpenStreetMap plein écran
- nuit_settings.png : menu Paramètres
- nuit_edit_home.png : modifier l'accueil
- nuit_changer_applis.png : changer les applications et le lecteur audio
- nuit_domicile.png : saisie de l'adresse Domicile
- nuit_edit_menu.png : menu de personnalisation
- nuit_icon_grid.png : grille des icônes (début)
- nuit_icon_grid_2/3.png : grille des icônes (suite)

**Configurations avec anomalie : 5**
