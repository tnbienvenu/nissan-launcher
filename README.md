# Nissan Launcher

Écran d'accueil Android pour l'AI Box OttoAibox P3 Pro branché sur l'écran 8 pouces de la Nissan Rogue 2021 (affichage paysage).

## Ce que fait l'écran d'accueil (v2.0 « Glacier Smart Cockpit »)

Une seule interface en style « liquid glass » (panneaux translucides, sans flou ni animation), en mode **jour** et **nuit**, à trois tailles d'écran (compact, AI Box, grand).

- **Rail gauche** : Navigation (Google Maps ou Waze), Musique, Téléphone, Applications, Paramètres.
- **En haut** : assistant vocal (si le boîtier en propose un), météo d'Abidjan (Open-Meteo, sans clé), horloge et date en français, icônes Wi-Fi, Bluetooth et données mobiles réelles.
- **Carte OpenStreetMap intégrée** (osmdroid, gratuite, sans clé ni facturation) : votre position (point bleu), recentrage, rendu nuit, attribution « © OpenStreetMap contributors ». Bandeaux « Localisation non autorisée », « Hors connexion » et « Position GPS indisponible ». Pas d'info trafic. Toucher le titre « Carte » ouvre Google Maps ou Waze pour le guidage.
- **Domicile / Bureau** : adresses saisies par vous, conservées sur le boîtier seulement ; le guidage s'ouvre dans Google Maps ou Waze.
- **Musique** : pochette, titre, artiste, précédent / lecture-pause / suivant, progression et durée si le lecteur les fournit.
- **Véhicule** : silhouette neutre, remplaçable par votre photo (aucune donnée du véhicule n'est lue ni inventée).
- **6 favoris** : favori 1 = carte Maps, favori 2 = carte musique (Nissan Média par défaut), favoris 3 à 6 = raccourcis (VLC, YouTube, Waze, Chrome par défaut, à la première installation seulement).
- **Tiroir d'applications** avec recherche.

## Personnaliser (à l'arrêt)

- **Appui long** sur un raccourci, sur le titre « Carte » ou sur la carte musique : changer l'application, renommer, choisir une icône (25 icônes NTG, pictogrammes, icône d'origine, automatique), importer une image, rétablir, vider.
- **Appui long sur Domicile / Bureau** : modifier l'adresse ou enregistrer la position actuelle.
- **Appui long sur la carte véhicule** : choisir une photo, revenir à la silhouette, masquer la carte.
- **Paramètres** :
  - Modifier l'accueil : transparence des panneaux, carte véhicule, photo, Domicile, Bureau, application de guidage ;
  - Mode d'affichage : automatique (jour de 6 h 30 à 18 h 30), jour ou nuit ;
  - Sauvegarder / Restaurer les favoris (fichier choisi par vous) ;
  - Réinitialiser les raccourcis ; Diagnostic ; Paramètres Android.
- Ces réglages sont à faire véhicule à l'arrêt : le boîtier ne fournit aucun signal fiable de l'état du véhicule, l'application ne peut donc pas les bloquer automatiquement en roulant.

## Clés et secrets (compilation GitHub)

| Secret GitHub | Rôle |
|---|---|
| `KEYSTORE_B64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` | signature fixe : chaque mise à jour s'installe par-dessus la précédente sans perte de réglages |
| _(aucune clé carte)_ | la carte intégrée utilise OpenStreetMap (osmdroid), gratuit et sans clé |

Sans ces secrets, la compilation fonctionne quand même : signature de debug (changeante). La clé de signature n'est jamais placée dans le dépôt.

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
- de l'accueil en jour et en nuit, dans 4 configurations ;
- du tiroir, du menu Paramètres, de « Modifier l'accueil », du Diagnostic, de la saisie de Domicile, du menu de personnalisation et de la grille d'icônes.

Il vérifie aussi que toutes les zones tactiles font au moins 64 dp.

Pour récupérer les résultats : onglet **Actions** → l'exécution → **Summary** pour le rapport. Les captures sont publiées sur les branches `captures-v2-api24`, `-api29` et `-api33` (v1.4 : `captures-api*`). Le détail des contrôles et des réserves est dans `AUDIT.md`.

## Modifier le design

Tout l'aspect visuel est généré par **`scripts/gen_cockpit.py`** (à relancer après modification) : couleurs jour/nuit (`values/attrs.xml`, `styles.xml`), dimensions des 3 paliers (`values*/dimens.xml`, `bools.xml`), fonds en verre `drawable/ck_*.xml`, pictogrammes `ic_ck_*`, silhouette `ck_suv`. Les mises en page sont `layout/activity_main.xml` (compact, < 400 dp de haut) et `layout-h400dp/activity_main.xml` (AI Box et grand). `scripts/contrast.py` contrôle les contrastes.

Règles Android 7 à respecter (plantages constatés) : pas de dégradé radial coloré par `?attr`, dégradés `?attr` à deux couleurs seulement, angles multiples de 45°.

Garder tous les `android:id` exigés par le code (liste en tête de `layout-h400dp/activity_main.xml`).

## Réglages dans le code

- Position météo : `Weather.kt` (`LATITUDE`, `LONGITUDE`).
- Correspondance application → icône automatique : `FavoriteStore.kt` (`NTG_BY_PACKAGE`).
- Horaires du mode automatique jour/nuit : `ThemeManager.kt` (`DAY_START_MIN`, `DAY_END_MIN`).
- Favoris de démonstration : `MainActivity.kt` (`DEFAULT_MAP_APP`, `DEFAULT_SHORTCUTS`).
