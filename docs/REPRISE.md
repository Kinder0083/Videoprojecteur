# Reprise du travail (session suivante)

Branche : `ccr-b5bf406e-tej1rh`. Projecteur Magcubic HY350 Max (Android 14, non rooté) piloté depuis Home Assistant
par `androidtv.adb_command` sur `media_player.android_tv_192_168_1_35`. Toujours répondre en français.

## Où lire l'historique
- Journal de suivi : `.superpowers/sdd/2026-11-24-launcher-maison/progress.md` (décisions « Ruling », mesures).
- Objets HA et mesures : `ha/README.md` (netteté, calibration, chauffe Netflix, enregistreur).
- Plan : `docs/superpowers/plans/2026-11-24-launcher-maison.md` (tâches 1–11).

## État au 04/12
- Launcher « Maison » (`com.hy.home`) = accueil par défaut ; repasse devant l'accueil Magcubic au démarrage
  (BootReceiver + `appops set com.hy.home SYSTEM_ALERT_WINDOW allow`) ; message « Connexion au réseau… » au réveil.
- Netteté : ne jamais bouger le moteur au démarrage (le compteur repart à 400, l'objectif ne bouge pas).
- Chauffe pendant Netflix : 70–79 °C, cause non logicielle identifiée à ce jour (voir `ha/README.md`).
  En place : régulation de luminosité (moyenne 3 min), sécurité thermique corrigée, **enregistreur**
  `/data/local/tmp/journal.sh` → après une coupure, lire `/data/local/tmp/journal.prev/temp.log` et `log*`
  (chercher `ShutdownThread`, `shutdown`, `reboot`) pour savoir qui a coupé et à quelle température.

## Reste à faire (tâche 11, mise en service)
- Étape 5 : test « Revenir à l'accueil d'origine » (Réglages) puis `script.projecteur_accueil_maison` ;
  test à distance `script.projecteur_accueil_origine` puis retour Maison.
- Étape 6 : `pm uninstall com.hy.web`.
- Étape 7 : README de mise en service (installation, mise à jour, restauration à distance).
- Revue finale de toute la branche par un relecteur neuf.

## Pièges connus
- La réponse ADB est dans l'attribut `adb_response` ; le relevé de chaque minute peut l'écraser → écrire dans un
  fichier sur le projecteur puis le relire.
- Commandes courtes (< 8 s) ; ne jamais laisser une appli désactivée ; vérifier `topResumedActivity`
  avant tout `am start` (ne pas interrompre un film).
- Transfert d'APK : `tools/apk-chunks.sh` (gzip + base64, morceaux de 740 caractères, 7 par commande).
- Dépôt PUBLIC : jamais l'adresse DuckDNS réelle, de mot de passe, de jeton ni de keystore.
