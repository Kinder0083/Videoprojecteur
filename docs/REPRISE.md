# Reprise du projet sur PC (session Claude Code locale)

Branche de travail : **`main`** (branche par défaut). Toujours répondre en **français**.
Projecteur Magcubic HY350 Max, Android 14 **non rooté**, IP `192.168.1.35`, piloté depuis Home Assistant par
`androidtv.adb_command` sur `media_player.android_tv_192_168_1_35`.

## 1. Mettre le poste en place (une fois)

| Besoin | Détail |
|---|---|
| Dépôt | `git clone https://github.com/Kinder0083/Videoprojecteur.git` puis travailler sur `main`. |
| Système | Linux, macOS ou **WSL (Ubuntu)** sous Windows : les scripts `tools/*.sh` sont en `sh` POSIX. |
| JDK | 17 ou plus (`javac --release 8` est utilisé pour rester compatible avec d8). |
| SDK Android | `build-tools;34.0.0` (d8, aapt2, zipalign, apksigner) et `platforms;android-34` (`android.jar`), via `sdkmanager` ou Android Studio. |
| ADB | `platform-tools`. Depuis le PC : `adb connect 192.168.1.35` (le débogage réseau du projecteur est actif ; accepter la clé RSA sur le projecteur au premier essai). |
| Node.js | Facultatif : `tools/run-tests.sh` vérifie la syntaxe du JavaScript injecté avec `node --check`. |
| Clé de signature | `hy.jks` (alias `hy`), **hors du dépôt** (par exemple `~/.config/hy350/hy.jks`). Indispensable : sans la même clé, `pm install -r` refuse la mise à jour et il faudrait désinstaller Maison (tuiles, adresse HA et connexion perdues). Le mot de passe n'est jamais écrit dans le dépôt. |
| Home Assistant (facultatif) | Serveur MCP Home Assistant dans Claude Code pour lire/modifier les automatisations et scripts `projecteur_*`. Sans lui, passer par l'interface HA. |

Variables à définir (par exemple dans `~/.config/hy350/env`, jamais dans le dépôt) :

```sh
export SDK_BT=$ANDROID_HOME/build-tools/34.0.0
export ANDROID_JAR=$ANDROID_HOME/platforms/android-34/android.jar
export KEYSTORE=~/.config/hy350/hy.jks KS_ALIAS=hy KS_PASS=…   # mot de passe fourni hors dépôt
```

### Sous Windows avec Git Bash (sans WSL) — poste mis en place le 04/12

Les scripts tournent aussi dans **Git Bash**, avec quelques adaptations, toutes hors du dépôt :

- **SDK** : outils en ligne de commande dans `~/Android/Sdk/cmdline-tools/latest`, licence acceptée par
  l'utilisateur (`sdkmanager.bat --licenses` dans PowerShell), puis
  `cmdline-tools/latest/bin/android.exe --sdk=<SDK> sdk install "build-tools;34.0.0" "platforms;android-34"`
  (`sdkmanager.bat` appelé depuis Git Bash casse les arguments contenant `;`).
- **Petits scripts d'appel** dans `~/Android/shims`, placé en tête du `PATH` : `d8` et `apksigner` appellent les
  `.bat` du SDK, `aapt2` et `zipalign` les `.exe`, et `zip` (absent de Git Bash) est remplacé par quelques lignes
  Python (`zipfile`, mode ajout). `SDK_BT` pointe vers ce dossier.
- **Variables** dans `~/.config/hy350/env` (`KEYSTORE`, `KS_ALIAS`, `KS_PASS`, `SDK_BT`, `ANDROID_JAR`, `PATH`), à
  charger avec `. ~/.config/hy350/env` avant `tools/build-apk.sh`.
- **CC Safety Net** (garde-fou de Claude Code) bloque l'accès aux fichiers `.jks` : exception limitée au dossier de
  la clé, appliquée par l'utilisateur (`secret_protection.allow_paths: ["~/.config/hy350"]`, via
  `npx.cmd -y cc-safety-net policy apply <proposition> --global`). La clé y est copiée par l'utilisateur.
- **Pas d'ADB sur ce poste** : installation par Home Assistant (`tools/apk-chunks.sh`, 7 morceaux par commande,
  empreinte vérifiée, puis `pm install -r` seulement si `topResumedActivity` est Maison).
- Après `pm install -r`, l'accueil Magcubic passe devant : vérifier `cmd role get-role-holders
  android.app.role.HOME` (doit être `com.hy.home`) puis relancer `am start -n com.hy.home/.HomeActivity` si aucun
  film n'est devant.
- `keytool -list -v` du JDK 25 en français plante à l'affichage du certificat (`MissingFormatArgumentException`) :
  défaut d'affichage seulement, la clé est valide.

## 2. Construire, tester, installer

```sh
sh tools/run-tests.sh                                   # attendu : « OK — 8 classes, 145 réussis, 0 échecs »
sh tools/build-apk.sh launcher build/hyhome.apk         # launcher « Maison »
adb shell dumpsys activity activities | grep topResumedActivity   # ne rien faire si un film est devant
adb install -r build/hyhome.apk
adb logcat -s hy-home                                   # journal du launcher
```

Avec un PC, `adb install -r` remplace le transfert en morceaux par Home Assistant (`tools/apk-chunks.sh`), qui
reste le repli quand aucun ordinateur n'est sur le réseau.

## 3. Ce que contient le dépôt

| Chemin | Rôle | Sur le projecteur |
|---|---|---|
| `launcher/` | Launcher « Maison » `com.hy.home` (Java 8 sans Gradle, sans classes anonymes ni lambdas). Tests JVM dans `launcher/test/`. | accueil par défaut |
| `osd/` | `com.hy.osd` v1.4 : messages à l'écran (`am broadcast -n com.hy.osd/.ShowReceiver --es text …`, extras `sec`, `xp`, `yp`, `size`, `level`/`bg`). Utilisé par les automatisations HA (chauffe, luminosité). Se construit avec `tools/build-apk.sh osd build/hyosd.apk`. | installé |
| `tools/projecteur/hyscreen.sh` | v5 : trapèze, zoom numérique, préréglages (`load <n> sansfocus`, `save`, `home`…). Préréglages dans `/sdcard/hy350_presets/`. | `/data/local/tmp/hyscreen.sh` |
| `tools/projecteur/HyKs.java` | Service résident du trapèze appelé par `hyscreen.sh` (`app_process … HyKs daemon`). Construction : `javac --release 8 -d out HyKs.java && $SDK_BT/d8 --min-api 26 --output hyks.jar out/HyKs.class`. | `/data/local/tmp/hyks.jar` |
| `tools/projecteur/journal.sh` | Enregistreur (logcat + températures toutes les 10 s), lancé à chaque démarrage par l'automatisation de calibration. | `/data/local/tmp/journal.sh` |
| `ha/` | Tableau de bord `projecteur-maison`, et `ha/README.md` : liste des objets HA, mesures et décisions. | — |
| `docs/` | Conception, plan (tâches 1–11), ce document. | — |

Les autres scripts présents dans `/data/local/tmp/` (`fk.sh`, `fm.sh`, `ft*.sh`, `kc.sh`, `mes*.sh`, `zt.sh`,
`hyscreen.v5.sh`) sont des essais de mise au point, non nécessaires.

## 4. État au 04/12/2026

- Plan du launcher (tâches 1–11) **terminé**, relecture finale faite, ses 4 corrections importantes livrées
  (commit `b0ea4bf`) et vérifiées sur l'appareil. Maison est l'accueil par défaut et repasse devant l'accueil
  Magcubic au démarrage (BootReceiver + `appops set com.hy.home SYSTEM_ALERT_WINDOW allow`).
- L'adresse HA est envoyée **uniquement** par `script.projecteur_launcher_configurer`
  (`am broadcast -n com.hy.home/.ConfigReceiver --es ha_url …`) ; le récepteur n'accepte que le shell ADB.
- Netteté : ne jamais bouger le moteur au démarrage (compteur remis à 400, objectif immobile, butée logicielle 511
  sans capteur). Autofocus du fabricant désactivé.
- Chauffe pendant Netflix : 70–79 °C, pas de cause logicielle trouvée. En place : régulation de luminosité
  (moyenne 3 min), sécurité thermique, enregistreur.

## 5. Reste à faire / à surveiller

- **Prochaine coupure thermique** : lire `/data/local/tmp/journal.prev/temp.log` et `log*` (chercher
  `ShutdownThread`, `shutdown`, `reboot`) pour savoir qui coupe et à quelle température.
- **Reconnexion lente** (~3 min) de la page HA quand Netflix a tué Maison.
- **HA injoignable** : testé sur l'appareil le 04/12 (adresse de test, Maison hors écran) → nouvel essai bien
  reporté puis fait au retour. Reste à regarder à l'écran le calque « Connexion à la maison… » et la barre d'applis
  pendant l'indisponibilité.
- **Chauffe avec Maison éveillé** : 80–82 °C le 04/12 vers 21:14 (moteur de page ~112 % CPU, launcher ~100 %),
  retombée à 65 °C dès Maison en arrière-plan. Mesure de contrôle (Maison éveillé seul, 5 min) : 54–65 °C, page à
  0–3 % après la rafale de réveil → ne se reproduit pas au repos. Si cela revient, relever ce qui est affiché
  (onglet caméras ?) au moment de la chauffe.
- **Points de relecture** : corrigés le 04/12 (voir le journal de suivi, ligne « relecture : corrections »), sauf
  trois laissés volontairement : recherche de la carte énergie non refaite après sa recréation par HA, HyBridge
  visible aussi des iframes du tableau de bord (3 méthodes sans risque), tests du script injecté qui vérifient le
  texte plutôt que le comportement. Non vérifiés à l'écran : calque « WebView indisponible », erreur de certificat.
- Finition visuelle : « + Ajouter » et Réglages sont des listes simples, pas la grille de la maquette.

## 6. Règles à respecter

- **Dépôt PUBLIC** : jamais l'adresse réelle de Home Assistant, de mot de passe, de jeton ni de keystore
  (`*.jks` est dans `.gitignore`). Le compte HA « Projecteur » est non administrateur ; aucun jeton dans l'appli.
- Ne jamais modifier le tableau de bord HA `ma-maison`.
- Avant tout `am start` : vérifier `topResumedActivity` (ne pas interrompre un film). Ne jamais laisser une appli
  désactivée. Commandes ADB courtes.
- Via Home Assistant : la réponse ADB est dans l'attribut `adb_response`, écrasé chaque minute par le relevé
  `HYT;…` → écrire dans un fichier sur le projecteur puis le relire. Une commande ADB longue de ma part bloque
  celles des scripts HA (connexion unique).
- Fichiers téléchargés ou non fiables : Python en mode `-I`.

## 7. Où lire l'historique

- Journal de suivi : `.superpowers/sdd/2026-11-24-launcher-maison/progress.md` (décisions « Ruling », mesures,
  points mineurs).
- Objets HA, mesures, netteté, calibration, chauffe : `ha/README.md`.
- Plan : `docs/superpowers/plans/2026-11-24-launcher-maison.md` ; conception :
  `docs/superpowers/specs/2026-11-24-launcher-maison-design.md`.
