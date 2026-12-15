# Nissan Launcher — audit, contrôles et réserves (v1.1 à v2.0)

## 1. Contrats préservés (vérifiés automatiquement sur toutes les variantes de layout)

| Vue | Type exigé par le Kotlin | Remarque |
|---|---|---|
| `favGrid` | LinearLayout **vertical** | le code y ajoute 2 rangées de 3 tuiles |
| `btnPlay` | ImageButton | icône lecture/pause changée par le code |
| `mediaArt`, `favIcon`, `icon` | ImageView | |
| `weatherIcon`, `weatherText`, `mediaTitle`, `mediaArtist`, `mediaSource`, `favLabel`, `label` | TextView (ou sous-classe) | |
| `search` / `grid` | EditText / GridView | |
| `btnApps`, `btnSettings`, `btnPrev`, `btnNext`, `btnClose`, `mediaCard` | n'importe quelle vue cliquable | `btnApps` et `btnSettings` gardent icône + libellé |
| `clockTime`, `clockDate` | libres (non lus par le code) | restent des TextClock |

**Ressources lues par le code** : `tile_margin`, `ic_add`, `ic_music`, `ic_play`, `ic_pause`, les 4 layouts et 14 chaînes. Toutes présentes.

**LayoutParams des favoris** : `MainActivity.buildFavorites()` impose à chaque tuile largeur 0, hauteur `match_parent`, poids 1 et marge `tile_margin`. Les dimensions du XML racine de `item_favorite` sont donc ignorées. Le design passe par `minHeight`, `padding`, le fond et les enfants.

**`ic_music`** : le code l'utilise comme **pochette par défaut**, et non comme icône « Musique ». J'y ai donc mis le disque `album_default` de la collection. `ic_album_default` n'a pas été ajouté, car aucun code ne le lit.

## 2. Écarts corrigés par rapport aux XML de la collection

- **Boutons du bas** : `btnApps` et `btnSettings` étaient des ImageButton sans libellé. Je garde des boutons icône + libellé, conformes à la maquette.
- **Textes** : ceux qui étaient écrits en dur (« Rechercher une application », descriptions « btnClose »…) passent par `strings.xml`.
- **Cible tactile** : le bouton lecture a la même forme que la maquette, avec une cible de 64 dp minimum, et 72 dp sur grand écran.
- **Icônes non reprises** : les 7 icônes métier (navigation, téléphone, radio, vidéo, véhicule, Bluetooth, album) n'ont pas été reprises. Le launcher affiche les vraies icônes des applications installées, et ces fichiers n'auraient été lus par aucun code. Elles pourront servir en phase 4, avec le choix individuel d'icône.
- **Aucun PNG/SVG de maquette embarqué** dans l'APK.

## 3. Ce qui a changé (res/ uniquement, aucun fichier Kotlin touché)

- **Palette NTG Chrome** (`nl_*`) dans `colors.xml`, avec des alias pour les noms existants.
- **Fonds** : dégradé nuit → bande bleue → nuit avec halo, cartes en verre bleu avec liseré chrome et reflet supérieur, tuiles favorites quasi transparentes avec halo lumineux sous l'icône.
- **10 icônes métalliques** en couches vectorielles : ombre portée, dégradé chrome ou glacier, liseré de reflet. Les dégradés `aapt:attr` sont pris en charge par VectorDrawable dès l'API 24.
- **Deux paliers de mise en page**, choisis par Android selon la hauteur, sans code :

| Palier | Dossiers | Écrans concernés (exemples) | Mise en page |
|---|---|---|---|
| Compact | `layout/`, `values/` | 800×480 en hdpi (533×320 dp), 1024×600 en hdpi/tvdpi, 1280×720 en xhdpi | horloge + carte musique en ligne ; favoris 2×3 + colonne Applications/Paramètres |
| Complet | `layout-h500dp/`, `values-h500dp/` | 1024×600 en mdpi, 1280×720 en mdpi/tvdpi | maquette NTG Chrome fidèle |

**Budget de hauteur estimé** :
- Palier compact (533×320 dp) : rangées favorites d'environ 100 dp, ou 89 dp avec une police à 130 %.
- Palier complet (500 dp) : rangées d'environ 86 dp, ou 77 dp avec une police à 130 %.

Ces chiffres sont des estimations. Seules les captures du banc de test font foi.

## 4. Contrôles

**Faits ici (statiques)** :
- 30 XML bien formés.
- Aucune référence manquante, y compris pour chaque palier de dimensions.
- Contrats d'IDs et de types respectés dans toutes les variantes.
- 10 icônes sur 10 en couches à dégradé.
- Aucune image embarquée.
- Contrastes WCAG (`scripts/contrast.py`), tous au-dessus du seuil :

| Couple | Rapport |
|---|---|
| Heure / titres sur carte | 13,0:1 |
| Date, artiste | 9,2:1 |
| Source (accent) | 8,9:1 |
| Indice de recherche | 7,3:1 |
| Libellé favori sur le fond le plus clair | 7,2:1 |
| Icône lecture sur bouton accent | 6,7:1 |

**À faire sur GitHub (workflow « Tests visuels »)** :
- Compilation réelle (AAPT2 + Kotlin).
- Émulateurs **API 24, 29 et 33**.
- Pour chaque API, **9 couples résolution/densité** (800×480, 1024×600 et 1280×720, en 160, 213, 240 ou 320 dpi), × **2 tailles de police** (100 % et 130 %).
- Pour chacune de ces configurations :
  - capture réelle de l'accueil et du tiroir ;
  - vérification de la présence des vues et de l'absence de débordement ;
  - vérification des **zones tactiles ≥ 64 dp** ;
  - détection de plantage ;
  - vérification que le tiroir liste bien des applications (PackageManager) ;
  - vérification que le launcher est candidat à l'écran d'accueil.
- Rapport dans le résumé de l'exécution ; captures en pièces jointes (`captures-api24/29/33`).

## 5. Réserves

1. **Pas d'APK ni de captures réelles à ce stade.** L'atelier où ce travail a été fait n'a pas accès aux serveurs Android et Gradle. Le Kotlin a été compilé (voir § 7), mais pas les ressources : AAPT2 n'a pas tourné. L'APK, les captures et le rapport tactile sortent des workflows GitHub, au premier envoi sur le dépôt.
2. **Émulateurs ≠ AI Box.** La densité réelle de l'OttoAibox et la présence d'une barre de navigation déterminent le palier choisi. Une capture prise sur la voiture reste nécessaire.
3. **Émojis météo** : leur rendu dépend de la police de l'appareil, et certains Android 7 les affichent en noir et blanc.
4. **Effet métallique** : il est obtenu par aplats en dégradé, pas par un vrai rendu 3D (même limite que celle signalée par la collection).
5. **Tuiles favorites à 130 % de police (palier complet)** : la marge de sécurité tombe à environ 3 dp au-dessus des 64 dp. À vérifier sur les captures.

## 6. Phase 4 (v1.2) — personnalisation et thèmes : réalisé

**Moteur inchangé** : `Apps.kt`, `Weather.kt` et `MediaListenerService.kt` ne sont pas touchés. Dans `MainActivity`, le lancement, la musique et la météo restent identiques. Seuls changent l'affichage des tuiles, les menus et l'application du thème.

| Fonction | Où | Détail |
|---|---|---|
| Menu d'édition | appui long sur une tuile remplie | titre « … — à utiliser à l'arrêt » ; actions : changer l'application, renommer, choisir une icône, importer une image, rétablir le nom et l'icône d'origine (si personnalisés), vider l'emplacement |
| Libellé | `FavoriteStore.setLabel` | 40 caractères maximum ; vide = nom d'origine |
| Icône | `FavoriteStore` | icône d'origine de l'app (toujours proposée en premier), ou 7 icônes vectorielles du thème : navigation, musique, téléphone, vidéo, radio, véhicule, Bluetooth |
| Import d'image | sélecteur de fichiers Android | `ACTION_OPEN_DOCUMENT`, repli sur `ACTION_GET_CONTENT`, aucune permission de stockage ; voir les contrôles ci-dessous |
| 6 thèmes | Paramètres → « Thème : … » | NTG Chrome, MBUX Sapphire, Obsidian, Glacier (clair), iOS Glass, Samsung Aurora ; l'écran redémarre au changement ; le tiroir suit le thème |
| Réinitialisation | Paramètres | « Réinitialiser les raccourcis » (avec confirmation, supprime aussi les images importées) ; « Revenir au thème NTG Chrome » |
| Persistance | SharedPreferences `launcher` | `fav_N` (clé historique inchangée), `favLabel_N`, `favIcon_N` (`theme:<clé>` ou `file:<nom>`), `theme` |

**Contrôles de l'import d'image** :
- taille déclarée **et** taille réellement lue limitées à 2 Mo ;
- refus au-delà de 40 mégapixels ;
- décodage sous-échantillonné, réduction à 256 px, enregistrement en PNG dans `files/icons/` ;
- suppression de l'ancienne image au remplacement ;
- import exécuté hors du thread principal.

**Changement de comportement** : un appui sur **Paramètres** ouvre désormais le menu du launcher, et les Paramètres Android sont la dernière ligne de ce menu. Un **appui long** sur Paramètres ouvre directement les Paramètres Android.

**Thèmes sans duplication de fichiers** : les six thèmes de la collection ont les mêmes formes et ne diffèrent que par leurs couleurs. Chaque thème est donc un style Android qui définit 24 couleurs (`values/attrs.xml`). Les fonds et icônes lisent ces couleurs via `?attr/…`. Il n'y a qu'un jeu de fichiers, sans renommage par thème. Les reflets métalliques des icônes sont des dégradés à couleurs fixes, superposés à une base aux couleurs du thème : ce montage évite les dégradés vectoriels thémés, moins sûrs sur Android 7. `ic_launcher` garde des couleurs fixes, car le système l'affiche hors du thème de l'app.

## 7. Contrôles de la v1.2

- **Compilation Kotlin réelle** : Kotlin 1.9.24, contre `android.jar` (API 29), avec une classe `R` générée à partir des ressources. 0 erreur, 2 avertissements cosmétiques (« cast inutile »).
- **Ressources** :
  - 39 XML bien formés ;
  - aucune référence manquante (`@drawable`, `@string`, `@dimen`, `@style`, `?attr`) ;
  - les 24 attributs sont définis dans le thème de base ;
  - aucun `?attr` dans `ic_launcher` ni dans un dégradé vectoriel.
- **Contrastes WCAG des 6 thèmes** (`scripts/contrast.py`, pire cas entre les deux bandes du fond) : tous conformes. Le minimum est 4,5:1 pour l'icône chrome de Glacier, au seuil exact de 3:1 requis pour une icône. L'indice de recherche de Glacier a été assombri pour passer de 4,2 à 5,7:1.
- **Banc de test GitHub étendu** :
  - capture de chacun des 6 thèmes en 1024×600 mdpi et en 800×480 hdpi ;
  - capture du menu d'édition ouvert par appui long ;
  - détection de plantage.

**Réserves propres à la v1.2** :
- les couleurs `?attr` dans les dégradés de formes (`GradientDrawable`) sont prises en charge depuis Android 5 ; leur rendu effectif sur Android 7 sera confirmé par les captures API 24 ;
- le sélecteur de fichiers dépend de l'AI Box : certaines ROM d'autoradio n'en ont pas, et l'app l'indique alors par un message ;
- les boîtes de dialogue restent sombres dans tous les thèmes, Glacier compris.

## 8. v1.4 — six identités graphiques (maquettes validées)

**Moteur inchangé** : `Apps.kt`, `Weather.kt`, `MediaListenerService.kt` ; lancement, musique, météo, import d'image et préférences historiques (`fav_N`, `favLabel_N`, `favIcon_N`, `theme`) conservés.

| Changement | Où | Détail |
|---|---|---|
| Une mise en page par thème | `layout-h400dp/` et `layout/activity_main_<thème>.xml`, `item_fav_<thème>.xml` | générées par `scripts/gen_layouts.py` ; les 15 vues exigées par le code sont présentes partout (contrôle automatique) |
| Jour / nuit | `ThemeManager`, 12 styles | préférence `day_night` : automatique (jour 6 h 30 – 18 h 30, vérifié chaque minute sur l'accueil), jour ou nuit ; Paramètres → « Mode d'affichage » |
| Colonnes des favoris | `values*/integers.xml` | 6 en une rangée (NTG, Obsidian, Aurora) ou 2 × 3 (MBUX, Glacier, iOS), selon la maquette |
| Icônes NTG | `drawable-nodpi/ntg_*.png` | les 25 PNG fournis, copiés octet pour octet, affichés en `fitCenter`, sans écrin ni teinte |
| Icônes automatiques | `FavoriteStore` | `favIcon_N` absent = icône du thème associée à l'application (PNG en NTG, pictogramme ailleurs), sinon icône de l'app ; `app` et `ntg:<nom>` = choix explicites, qui ne changent jamais avec le thème |
| Sélecteur d'icônes | grille | icône de l'application, automatique, 25 PNG NTG, 7 pictogrammes ; le choix actuel est encadré |
| Progression | `MainActivity.renderProgress` | position et durée lues dans `PlaybackState` et `METADATA_KEY_DURATION`, mises à jour chaque seconde pendant la lecture ; masquées si le lecteur ne donne pas la durée |
| Français | `attachBaseContext` | date et jours en français quelle que soit la langue de l'AI Box |
| Favoris de démonstration | 1re installation | Nissan Média, Google Maps, Waze, VLC, YouTube, Google Chrome (s'ils sont installés) ; une installation existante n'est pas modifiée |

**Retiré à la demande** : pagination, lecture aléatoire, « j'aime », commandes système dupliquées (Glacier). Aucun bouton sans fonction.

**Contrôles** :
- Kotlin compilé localement (0 erreur), puis APK compilé par GitHub (AAPT2 réel) ;
- contrastes WCAG des 12 styles : 0 échec après correction (bleu de jour NTG un peu plus profond derrière les textes, accents Glacier et Aurora plus soutenus, carte média Glacier assombrie) ;
- banc GitHub : applications factices aux vrais noms de paquets (module `stubs/`, jamais livré), captures des 6 thèmes × jour/nuit × 4 configurations, du tiroir, du menu Paramètres, du sélecteur de thèmes, du menu de personnalisation et de la grille d'icônes, sur Android 7, 10 et 13.

**Résultat final du banc (commit c7e4d82)** : Android 7 et Android 10 : 0 anomalie, toutes configurations. Android 13 : 8 remarques, toutes en 1024×600 à 160 dpi. Cet écran de 600 dp de large est traité comme une tablette : Android 13 y superpose par moments sa barre des tâches au moment du relevé, alors que la capture d'écran est correcte. L'AI Box (environ 853×432 dp) n'est pas concernée.

**Corrections apportées grâce aux captures** :
- plantages sous Android 7 (dégradés radiaux colorés par le thème, police héritée du thème sur des textes en majuscules) ;
- vue manquante dans le palier compact ;
- boutons média rognés ;
- date repassée en anglais après un changement de configuration ;
- favoris compacts sur une rangée ;
- barre de navigation à icônes sombres sur les thèmes clairs (Android 8.1+).

**Réserves v1.4** :
- polices : sans-serif du système uniquement (pas de police embarquée) ;
- pas de flou réel derrière les panneaux MBUX et iOS : transparences et dégradés ;
- palier compact (écrans de moins de 400 dp de haut) : disposition simplifiée commune, aux couleurs de chaque thème ;
- Aurora reste turquoise ; la variante bleu pastel n'est pas intégrée ;
- une capture prise sur l'AI Box elle-même reste nécessaire pour confirmer le palier choisi et l'absence de barre système.

## 9. v2.0 — Glacier Smart Cockpit

Jalons : 1) audit et étude Google Maps, 2) maquettes liquid glass validées, 3) périmètre Kotlin/Gradle validé, 4) développement sur la branche `glacier-cockpit` (retour arrière : branche `release-1.4`).

| Changement | Détail |
|---|---|
| Interface | une mise en page par palier (`layout/` compact, `layout-h400dp/` AI Box et grand), style jour/nuit unique ; les six anciens thèmes et leurs générateurs sont retirés |
| Dépendance | `play-services-maps:20.1.0`, seule ajoutée ; minSdk 24, targetSdk 34 inchangés |
| Carte | `MapCard.kt` : MapView et son cycle de vie, position (LocationManager, sans bibliothèque supplémentaire), recentrage, trafic, style nuit, marges pour l'attribution Google ; bandeaux d'état ; raccourci explicite sans clé ou sans services Google Play |
| Destinations | `Destinations.kt` : Domicile/Bureau saisis par l'utilisateur, stockés localement, guidage par intent `google.navigation:` ou `waze://` |
| États réseau | `StatusIndicators.kt` : Wi-Fi, données, Bluetooth (sans permission d'exécution) |
| Véhicule | `VehicleCard.kt` : illustration seulement, photo de l'utilisateur en option |
| Sauvegarde | `Backup.kt` : export/import JSON des favoris (images comprises) et réglages |
| Diagnostic | `DiagnosticActivity.kt` : Android, écran, services Google Play, clé Maps, GPS, assistant, téléphone |
| Migration | `theme` ignoré mais conservé ; `fav_N`, `favLabel_N`, `favIcon_N`, `day_night` inchangés |
| Signature | clé fixe lue dans les secrets CI ; repli sur la clé de debug |

**Défauts trouvés par le banc et corrigés** :
- plantage Android 7 : angle de dégradé non multiple de 45° ;
- plantage Android 7 : dégradé à couleur centrale coloré par le thème ;
- bandeau de carte de 48 dp au lieu de 64 dp ;
- bouton « Suivant » rogné sur colonne étroite ;
- raccourcis compacts sous 64 dp avec la barre de navigation ;
- date écrasée avec la police à 130 %.

**Réserves v2.0** :
- Sans le secret `MAPS_API_KEY`, la carte n'est pas testée en conditions réelles : le banc vérifie l'état « Ouvrir Google Maps ».
- La carte vivante et ses bandeaux restent à vérifier sur le boîtier, ou au banc une fois la clé fournie.
- Le bandeau de guidage (« Dans 400 m… ») n'est pas reproduit : seul le Navigation SDK, payant au-delà de 1 000 destinations par mois, le permettrait.
- Les widgets Android tiers (AppWidgetHost) sont reportés au lot 2.
- L'édition de l'accueil se fait par menu (transparence, véhicule, photo, adresses), et non par la surcouche de la maquette.
- Pas de blocage automatique en roulant : aucun signal fiable de l'état du véhicule n'est disponible.
- Palier compact : pochette, source, bouton précédent et progression masqués faute de hauteur. L'assistant et le véhicule sont masqués.
- Première installation de la v2.0 : désinstaller la v1.4 (changement de clé de signature). Les mises à jour suivantes conservent les réglages.
