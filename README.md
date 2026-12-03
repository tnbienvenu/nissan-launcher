# Nissan Launcher

Écran d'accueil Android pour l'AI Box OttoAibox P3 Pro branché sur l'écran 8 pouces de la Nissan Rogue 2021 (affichage paysage).

## Ce que fait l'écran d'accueil

- **Horloge, date et météo** (Abidjan, actualisée toutes les 30 minutes, sans clé API).
- **Widget musique** : pochette, titre, artiste, boutons précédent / lecture-pause / suivant, barre de progression et durée quand le lecteur les fournit. Fonctionne avec Nissan Média, Spotify, YouTube Music, VLC, etc.
- **6 raccourcis favoris** : appui = ouvrir l'app ; appui long = menu de personnalisation. À la première installation, Nissan Média, Google Maps, Waze, VLC, YouTube et Google Chrome sont placés automatiquement s'ils sont installés (une installation existante n'est jamais écrasée).
- **6 identités graphiques**, chacune avec sa propre disposition et un mode jour et nuit : NTG Chrome (par défaut), MBUX Sapphire, Obsidian Black, Glacier Day, iOS Glass, Samsung Aurora.
- Affichage **en français** (date, jours, mois), quelle que soit la langue de l'AI Box.
- **Tiroir d'applications** avec recherche (appui long sur une app = infos de l'app).
- Bouton **Paramètres** Android.

## Personnaliser (à l'arrêt)

- **Appui long sur un raccourci** ouvre un menu pour :
  - changer l'application ;
  - renommer la tuile ;
  - choisir une icône dans une grille : icône de l'application, icône automatique du thème, les 25 icônes NTG Chrome ou les 7 pictogrammes ;
  - importer une image depuis la carte SD ou une clé USB (2 Mo maximum) ;
  - revenir à l'origine ;
  - vider l'emplacement.
- **Paramètres** (barre du bas) ouvre un menu pour :
  - choisir le **thème** parmi 6 : NTG Chrome, MBUX Sapphire, Obsidian, Glacier, iOS Glass, Samsung Aurora ;
  - choisir le **mode d'affichage** : automatique (jour de 6 h 30 à 18 h 30), toujours jour ou toujours nuit ;
  - réinitialiser les raccourcis ;
  - revenir au thème par défaut ;
  - ouvrir les Paramètres Android.
- Un **appui long sur Paramètres** ouvre directement les Paramètres Android.
- **Changer de thème ne touche pas aux favoris** : applications, ordre, noms et icônes choisies sont conservés. Seules les icônes « automatiques » suivent le thème (par exemple, Waze affiche l'icône PNG Waze en NTG Chrome et un pictogramme dans les autres thèmes).

## Obtenir l'APK (compilation automatique GitHub)

1. Sur github.com, créer un dépôt privé **`nissan-launcher`**.
2. Envoyer tous les fichiers de ce dossier (bouton *Add file → Upload files*, glisser le contenu du dossier).
   - Le dossier `.github` est caché sur Mac/Windows : s'il n'apparaît pas dans le dépôt, créer le fichier à la main via *Add file → Create new file*, nom `.github/workflows/build-apk.yml`, et y coller le contenu du fichier fourni.
3. Onglet **Actions** → « Compiler l'APK » se lance tout seul (environ 2 minutes). Sinon : *Run workflow*.
4. L'APK est publié dans **Releases** (colonne de droite du dépôt) : télécharger `NissanLauncher.apk` sous la dernière version.

## Installer sur l'AI Box

1. Copier `NissanLauncher.apk` sur la carte microSD ou une clé USB, l'ouvrir depuis le gestionnaire de fichiers de l'AI Box et autoriser l'installation.
2. Appuyer sur le bouton **Accueil** → Android demande quel écran d'accueil utiliser → choisir **Nissan Launcher** puis **Toujours**.
   - Si la question n'apparaît pas : *Paramètres → Applications → Applications par défaut → Application d'accueil → Nissan Launcher*.
3. Toucher la **carte musique** → activer « Nissan Launcher » dans *Accès aux notifications* (obligatoire pour afficher la musique en cours).

Pour revenir à l'écran d'accueil d'origine : *Paramètres → Applications par défaut → Application d'accueil*.

## Tests visuels et captures

À chaque envoi sur GitHub, le workflow **« Tests visuels (API 24-33) »** lance trois émulateurs (Android 7, 10 et 13).

Il installe d'abord des applications factices (Maps, Waze, VLC, YouTube, Chrome, « Nissan Média », module `stubs/`, jamais livré) pour que les favoris de démonstration apparaissent. Puis il prend des captures réelles :
- de l'accueil et du tiroir en 800×480, 1024×600 et 1280×720, à plusieurs densités, police à 100 % et 130 % ;
- des 6 thèmes en jour et en nuit, dans 4 configurations ;
- du tiroir, du menu Paramètres, du sélecteur de thèmes, du menu de personnalisation et de la grille d'icônes.

Il vérifie aussi que toutes les zones tactiles font au moins 64 dp.

Pour récupérer les résultats : onglet **Actions** → l'exécution → **Summary** pour le rapport. Les captures sont publiées sur les branches `captures-api24`, `captures-api29` et `captures-api33`. Le détail des contrôles et des réserves est dans `AUDIT.md`.

## Modifier le design

Tout l'aspect visuel est dans `app/src/main/res/` et est **généré par des scripts** (à relancer après modification) :

| Script | Produit |
|---|---|
| `scripts/gen_themes.py` | `values/attrs.xml` et `values/styles.xml` : couleurs des 12 styles (6 thèmes × jour/nuit) |
| `scripts/gen_family_res.py` | fonds et boutons de chaque thème (`drawable/<thème>_*.xml`), pictogrammes `ic_app_*`, dimensions des 3 paliers, nombre de colonnes |
| `scripts/gen_layouts.py` | mises en page d'accueil `activity_main_<thème>.xml` et tuiles `item_fav_<thème>.xml` |
| `scripts/contrast.py` | contrôle des contrastes (WCAG) des 12 styles |

Trois paliers sont choisis automatiquement selon la hauteur de l'écran :

| Dossier | Palier |
|---|---|
| `layout/` + `values/` | **compact** (moins de 400 dp de haut) |
| `layout-h400dp/` + `values-h400dp/` | **moyen** (400 à 539 dp, cas de l'AI Box) |
| `values-h540dp/` | **grand** (540 dp et plus) |

Les 25 icônes NTG Chrome sont dans `drawable-nodpi/ntg_*.png`, copiées sans aucune modification.

Règle à respecter : **garder tous les `android:id`** et leur type de vue dans chaque mise en page, sinon l'app plante au démarrage.

## Réglages dans le code

- Position météo : `Weather.kt` (`LATITUDE`, `LONGITUDE`).
- Applications favorites par défaut : `MainActivity.kt` (`DEFAULT_FAVORITES`).
- Correspondance application → icône automatique : `FavoriteStore.kt` (`NTG_BY_PACKAGE`, `GLYPH_BY_NTG`).
- Horaires du mode automatique jour/nuit : `ThemeManager.kt` (`DAY_START_MIN`, `DAY_END_MIN`).
