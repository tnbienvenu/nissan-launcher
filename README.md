# Nissan Launcher

Écran d'accueil Android pour l'AI Box OttoAibox P3 Pro branché sur l'écran 8 pouces de la Nissan Rogue 2021 (affichage paysage).

## Ce que fait l'écran d'accueil

- **Horloge, date et météo** (Abidjan, actualisée toutes les 30 minutes, sans clé API).
- **Widget musique** : pochette, titre, artiste, boutons précédent / lecture-pause / suivant. Fonctionne avec Nissan Média, Spotify, YouTube Music, VLC, etc.
- **6 raccourcis favoris** : appui = ouvrir l'app ; appui long = menu de personnalisation. Au premier lancement, les apps « Nissan… » puis Maps, Waze, VLC, YouTube, Spotify, Chrome sont placées automatiquement si elles sont installées.
- **Tiroir d'applications** avec recherche (appui long sur une app = infos de l'app).
- Bouton **Paramètres** Android.

## Personnaliser (à l'arrêt)

- **Appui long sur un raccourci** ouvre un menu pour :
  - changer l'application ;
  - renommer la tuile ;
  - choisir une icône (celle d'origine de l'app ou l'une des 7 icônes du thème) ;
  - importer une image depuis la carte SD ou une clé USB (2 Mo maximum) ;
  - revenir à l'origine ;
  - vider l'emplacement.
- **Paramètres** (barre du bas) ouvre un menu pour :
  - choisir le **thème** parmi 6 : NTG Chrome, MBUX Sapphire, Obsidian, Glacier (clair), iOS Glass, Samsung Aurora ;
  - réinitialiser les raccourcis ;
  - revenir au thème par défaut ;
  - ouvrir les Paramètres Android.
- Un **appui long sur Paramètres** ouvre directement les Paramètres Android.

## Obtenir l'APK (compilation automatique GitHub)

1. Sur github.com, créer un dépôt privé **`nissan-launcher`**.
2. Envoyer tous les fichiers de ce dossier (bouton *Add file → Upload files*, glisser le contenu du dossier).
   - Le dossier `.github` est caché sur Mac/Windows : s'il n'apparaît pas dans le dépôt, créer le fichier à la main via *Add file → Create new file*, nom `.github/workflows/build-apk.yml`, et y coller le contenu du fichier fourni.
3. Onglet **Actions** → « Compiler l'APK » se lance tout seul (environ 4 minutes). Sinon : *Run workflow*.
4. Ouvrir l'exécution terminée (coche verte) → en bas, **Artifacts** → télécharger `NissanLauncher-apk` (fichier zip contenant `NissanLauncher.apk`).

## Installer sur l'AI Box

1. Copier `NissanLauncher.apk` sur la carte microSD ou une clé USB, l'ouvrir depuis le gestionnaire de fichiers de l'AI Box et autoriser l'installation.
2. Appuyer sur le bouton **Accueil** → Android demande quel écran d'accueil utiliser → choisir **Nissan Launcher** puis **Toujours**.
   - Si la question n'apparaît pas : *Paramètres → Applications → Applications par défaut → Application d'accueil → Nissan Launcher*.
3. Toucher la **carte musique** → activer « Nissan Launcher » dans *Accès aux notifications* (obligatoire pour afficher la musique en cours).

Pour revenir à l'écran d'accueil d'origine : *Paramètres → Applications par défaut → Application d'accueil*.

## Tests visuels et captures

À chaque envoi sur GitHub, le workflow **« Tests visuels (API 24-33) »** lance trois émulateurs (Android 7, 10 et 13).

Sur chacun, il prend des captures réelles de l'accueil et du tiroir :
- en 800×480, 1024×600 et 1280×720 ;
- avec plusieurs densités d'écran ;
- avec la police à 100 % et à 130 %.

Il vérifie aussi que toutes les zones tactiles font au moins 64 dp.

Pour récupérer les résultats : onglet **Actions** → l'exécution → **Summary** pour le rapport, et **Artifacts** pour les captures (`captures-api24`, `-api29`, `-api33`). Le détail des contrôles et des réserves est dans `AUDIT.md`.

## Modifier le design

Thème actuel : **NTG Chrome**. Tout l'aspect visuel est dans `app/src/main/res/`, avec deux paliers choisis automatiquement selon la hauteur de l'écran :

| Dossier | Contenu |
|---|---|
| `layout/` + `values/` | version **compacte** (écrans de moins de 500 dp de haut) |
| `layout-h500dp/` + `values-h500dp/` | version **complète** (maquette NTG Chrome) |
| `drawable/` | fonds (`bg_*`) et icônes métalliques (`ic_*`) |
| `values/` | `colors.xml` (palette), `styles.xml`, `strings.xml` |

Règle à respecter : **garder tous les `android:id`** et leur type de vue (TextClock, ImageView, ImageButton, LinearLayout, EditText, GridView), sinon l'app plante au démarrage. Le code Kotlin (`app/src/main/java/`) n'a pas à être modifié.

## Réglages dans le code

- Position météo : `Weather.kt` (`LATITUDE`, `LONGITUDE`).
- Applications favorites par défaut : `MainActivity.kt` (`DEFAULT_FAVORITES`).
