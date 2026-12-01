# Nissan Launcher 1.1 — intégration NTG Chrome : audit, contrôles et réserves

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
| Complet | `layout-h460dp/`, `values-h460dp/` | 1024×600 en mdpi, 1280×720 en mdpi/tvdpi | maquette NTG Chrome fidèle |

**Budget de hauteur estimé** :
- Palier compact (533×320 dp) : rangées favorites d'environ 100 dp, ou 89 dp avec une police à 130 %.
- Palier complet (460 dp) : rangées d'environ 86 dp, ou 77 dp avec une police à 130 %.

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

1. **Aucune compilation ni capture réelle produite à ce stade.** L'atelier où ce travail a été fait n'a pas accès aux serveurs Android et Gradle. Les captures, le rapport tactile et l'APK sortent des workflows GitHub, au premier envoi sur le dépôt.
2. **Émulateurs ≠ AI Box.** La densité réelle de l'OttoAibox et la présence d'une barre de navigation déterminent le palier choisi. Une capture prise sur la voiture reste nécessaire.
3. **Émojis météo** : leur rendu dépend de la police de l'appareil, et certains Android 7 les affichent en noir et blanc.
4. **Effet métallique** : il est obtenu par aplats en dégradé, pas par un vrai rendu 3D (même limite que celle signalée par la collection).
5. **Tuiles favorites à 130 % de police (palier complet)** : la marge de sécurité tombe à environ 3 dp au-dessus des 64 dp. À vérifier sur les captures.

## 6. Phase 4 — périmètre Kotlin proposé (à valider avant tout code)

À ajouter **sans changer le moteur existant** (liste, lancement, musique, météo) :

1. **Menu d'édition** (appui long sur une tuile, à utiliser à l'arrêt). Il propose : changer l'app, renommer le libellé, choisir l'icône, importer une icône, rétablir l'icône d'origine, vider l'emplacement.
2. **Libellé personnalisé** par tuile. Les préférences gardent le nom de paquet, le libellé et la source de l'icône.
3. **Choix d'icône** parmi l'icône d'origine de l'application (toujours disponible) ou les icônes vectorielles du thème (navigation, musique, téléphone, vidéo, radio, véhicule, Bluetooth…).
4. **Import d'icône personnelle** via le sélecteur de fichiers Android (SAF, sans permission de stockage) :
   - copie dans le stockage interne de l'app ;
   - refus des fichiers de plus de 2 Mo ;
   - redimensionnement à 256 px maximum ;
   - formats PNG, JPG et WebP.
5. **Sélecteur des 6 thèmes** (NTG Chrome, MBUX Sapphire, Obsidian, Glacier, iOS Glass, Samsung Aurora) : le thème est appliqué au démarrage par des styles Android, avec un redémarrage de l'écran au changement. Point à trancher : dans les XML de la collection, les dégradés et icônes de chaque thème portent les mêmes noms de fichiers. Pour coexister dans un seul APK, ils devront être renommés par thème (ex. `bg_card_sapphire`) et sélectionnés via des attributs de thème. C'est faisable, mais cela touche tous les layouts.
6. **Réinitialisation** (tous les favoris, ou le thème seul) et persistance dans SharedPreferences.
