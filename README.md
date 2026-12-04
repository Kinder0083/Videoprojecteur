# Launcher « Maison » pour vidéoprojecteur Magcubic HY350 Max

Écran d'accueil Android (`com.hy.home`) qui remplace l'accueil Magcubic : barre du haut (salutation, date, heure,
météo, onglets Accueil / Caméras / Lumières / Volets / Climat), page Home Assistant au centre, barre d'applis en bas
(Netflix, Prime Video, Disney+, USB + « Ajouter » + « Réglages »). Projecteur Android 14 **non rooté**, piloté par ADB
depuis Home Assistant (`androidtv.adb_command` sur `media_player.android_tv_192_168_1_35`).

> Dépôt public : l'adresse réelle de Home Assistant, les mots de passe, jetons et le keystore n'y figurent jamais.
> Dans ce document, `<adresse-https-de-HA>` désigne l'adresse HTTPS de la maison.

## Utilisation au quotidien

| Action | Comment |
|---|---|
| Lancer une appli | Flèches de la télécommande sur la barre du bas, OK. |
| Ajouter une appli à la barre | « + Ajouter », puis choisir dans la liste. |
| Retirer une tuile (y compris Netflix, Prime Video, Disney+, USB) | Appui long sur OK sur la tuile → « Retirer ». L'appli n'est pas désinstallée ; « + Ajouter » la repropose (les 4 d'origine reviennent à leur place). |
| Menu | Tuile « Réglages » : recharger l'écran Maison, réglages du projecteur, paramètres Android, **revenir à l'accueil d'origine**. |
| Veille de l'écran Maison | Après 5 min sans touche, la page est figée et l'écran s'assombrit ; une touche la réveille. |
| Carte énergie | Animée 10 s après une touche ou un retour sur l'accueil, puis figée (limite la chauffe). |

Au démarrage, le firmware affiche d'abord l'accueil Magcubic ; « Maison » repasse devant une vingtaine de secondes
plus tard. Au réveil de veille, le Wi-Fi met environ une minute à revenir : le launcher affiche
« Connexion au réseau… » puis recharge la page tout seul.

## Revenir à l'accueil d'origine (filet de sécurité)

1. **Depuis le projecteur** : Réglages → « Revenir à l'accueil d'origine ». « Maison » reste installé.
2. **À distance, depuis Home Assistant** : lancer le script **« Projecteur – accueil d'origine (Magcubic) »**
   (`script.projecteur_accueil_origine`).
3. **Sans Home Assistant**, depuis un ordinateur sur le même réseau (débogage ADB du projecteur actif) :
   ```sh
   adb connect 192.168.1.35
   adb shell cmd package set-home-activity com.htc.magcubicos/.activity.MainActivity
   adb shell am start -n com.htc.magcubicos/.activity.MainActivity
   ```

Pour remettre « Maison » : script **« Projecteur – accueil Maison (launcher) »** (`script.projecteur_accueil_maison`).

## Installation (ou réinstallation complète)

Prérequis côté Home Assistant : voir [`ha/README.md`](ha/README.md) (tableau de bord `projecteur-maison`, bouton,
automatisations, scripts, compte non administrateur « Projecteur »).

1. **Construire l'APK** (Java 8, sans Gradle ; pas de classes anonymes ni de lambdas, refusées par d8) :
   ```sh
   SDK_BT=<build-tools> ANDROID_JAR=<android-34/android.jar> KEYSTORE=<clé.jks> KS_PASS=<…> KS_ALIAS=<…> \
     tools/build-apk.sh launcher build/hyhome.apk
   tools/run-tests.sh        # tests JVM de la logique (doivent tous passer)
   ```
   La clé de signature doit rester la même d'une version à l'autre (sinon `pm install -r` refuse la mise à jour).
2. **Copier l'APK sur le projecteur.**
   - Avec un ordinateur (recommandé) : `adb connect 192.168.1.35` puis `adb install -r build/hyhome.apk`.
   - Uniquement via Home Assistant : `tools/apk-chunks.sh build/hyhome.apk` (gzip + base64, morceaux de 740
     caractères), envoyer les morceaux par `androidtv.adb_command` en les ajoutant à
     `/data/local/tmp/hyhome.b64` (7 morceaux par commande), vérifier l'empreinte, puis
     `base64 -d hyhome.b64 | gzip -d > hyhome.apk && pm install -r hyhome.apk`.
3. **Autoriser le retour au premier plan au démarrage** (une fois) :
   `appops set com.hy.home SYSTEM_ALERT_WINDOW allow`.
4. **Configurer l'adresse de Home Assistant** : script **« Projecteur – configurer le launcher »**
   (`script.projecteur_launcher_configurer`, qui envoie `<adresse-https-de-HA>`), puis se connecter une fois sur le
   projecteur avec le compte **Projecteur** en cochant « Rester connecté ».
5. **En faire l'accueil par défaut** : script `script.projecteur_accueil_maison`.
   Vérification : `cmd role get-role-holders android.app.role.HOME` → `com.hy.home`.
6. **Enregistreur de diagnostic** : copier `tools/projecteur/journal.sh` en `/data/local/tmp/journal.sh`
   (l'automatisation « Calibration au démarrage » le lance à chaque allumage).
7. **Outils du projecteur utilisés par Home Assistant** (déjà en place, à réinstaller seulement après une remise à
   zéro) : appli de messages à l'écran `osd/` (`tools/build-apk.sh osd build/hyosd.apk`), `tools/projecteur/hyscreen.sh`
   et son service `tools/projecteur/HyKs.java` (→ `/data/local/tmp/hyks.jar`). Détails dans [`docs/REPRISE.md`](docs/REPRISE.md).

## Mise à jour

Étapes 1 et 2 ci-dessus (`pm install -r` garde les réglages : tuiles, adresse HA, connexion). Ne pas lancer
`am start` pendant qu'un film est regardé : vérifier d'abord
`dumpsys activity activities | grep topResumedActivity`.

## Diagnostic

- Journal du launcher : `logcat -s hy-home` (statut, connexion, veille, démarrage).
- Chauffe / coupure : l'enregistreur garde le démarrage précédent dans `/data/local/tmp/journal.prev/`
  (`temp.log` : processeur, GPU, luminosité, ventilateur, fréquence toutes les 10 s ; `log*` : journal système).
- Mesures, décisions et limites connues (netteté, calibration, chauffe pendant Netflix) : [`ha/README.md`](ha/README.md).
- Historique détaillé du développement : `.superpowers/sdd/2026-11-24-launcher-maison/progress.md`.
- **Reprise du projet sur un PC** (prérequis, clé de signature, construction, état, reste à faire) :
  [`docs/REPRISE.md`](docs/REPRISE.md).
