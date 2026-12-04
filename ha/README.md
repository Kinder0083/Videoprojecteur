# Objets Home Assistant du launcher « Maison »

Tous créés via l'API de Home Assistant (pas de YAML à éditer).

| Objet | Rôle |
|---|---|
| Tableau de bord `projecteur-maison` (vues `accueil`, `cameras`) | Ce que la WebView du launcher affiche sur l'Accueil et l'onglet Caméras. Export : `projecteur-maison.dashboard.json`. Le dashboard `ma-maison` n'est **pas** modifié : les onglets Lumières / Volets / Climat l'ouvrent directement. |
| `input_button.projecteur_accueil_origine` | Pressé par le launcher (menu Réglages → « Revenir à l'accueil d'origine »). |
| Automatisation « Projecteur – retour à l'accueil d'origine demandé » | Sur appui du bouton → `script.projecteur_accueil_origine`. Elle tourne sans utilisateur : marche même si le launcher est connecté avec le compte non administrateur « Projecteur ». Garde `not_from`/`not_to` `unavailable`/`unknown` : un redémarrage de HA ne déclenche rien (le tout premier appui d'un bouton neuf ne fait qu'initialiser son état). |
| `script.projecteur_accueil_origine` | **Filet de sécurité** : remet l'accueil Magcubic (`com.htc.magcubicos/.activity.MainActivity`) par défaut et l'ouvre, via ADB. À lancer à distance si le launcher pose problème. |
| `script.projecteur_accueil_maison` | Fait du launcher (`com.hy.home/.HomeActivity`) l'accueil par défaut et l'ouvre. |
| Automatisation « Projecteur – Calibration au démarrage » (modifiée) | Au retour du projecteur : luminosité préférée ; mise au point caméra du fabricant **désactivée** (`persist.sys.vafocus 0`, `hotack.vaf.runEnable 0`) car elle échoue au-delà de 15° d'inclinaison ; puis **une fois par démarrage** (marque `debug.hy.calib`, propriété non persistante effacée à chaque redémarrage) trapèze et zoom du préréglage 0 via `hyscreen.sh load 0 sansfocus`. La netteté n'est jamais touchée au démarrage. |
| `script.projecteur_prereglage` (modifié) | « Appliquer » ne remet que le zoom et le trapèze (`load N sansfocus`). |
| `sensor.projecteur_temperature_processeur_moyenne` (statistics, moyenne 3 min) | Lisse le capteur processeur, qui saute de ±5 °C en quelques secondes. |
| Automatisation « Projecteur – Régulation luminosité selon température » | Moyenne > 75 °C : luminosité −10 points (plancher 40 %), message à l'écran, pause 2 min. Moyenne < 70 °C : +5 points jusqu'à la luminosité préférée (jamais modifiée). |
| Automatisation « Projecteur – Sécurité thermique ventilateur » (modifiée) | Dernier recours : moyenne > 78 °C ou relevé > 80 °C → luminosité 20 %. L'ancien « > 75 °C pendant 2 min » ne se déclenchait jamais (relevés oscillants). |
| Enregistreur `tools/projecteur/journal.sh` (copié en `/data/local/tmp/journal.sh`) | Lancé en premier par la calibration au démarrage : journal système (6 × 1 Mo) + relevé thermique toutes les 10 s dans `/data/local/tmp/journal/`. Le démarrage précédent est gardé dans `journal.prev` pour diagnostiquer une coupure. |
| **Chauffe pendant Netflix : mesures du 04/12** | Film Netflix : processeur 70–79 °C (59 °C au repos), charge ~1,2 cœur, ventilateur toujours au maximum (vitesse fixe). Launcher figé : 3,6 % CPU. Luminosité 85 → 60 % : pas d'effet mesurable en 3 min. Protection thermique Android inactive (`HAL Ready: false`) ; noyau : ralentissement à 80 °C ; protection du pilote `/sys/class/prj` inactive (capteurs à 1024). Coupure du 28/11 enregistrée comme arrêt normal. |
| **Essai « scènes d'économie » du fabricant (04/12)** | `dumpsys android.hardware.power.IPower/default -b video_play 600000` et `-b enable_uclamp_limit 600000` sont acceptés (sched_util_clamp_min 1024 → 0 ; le fil CommitThread du compositeur n'impose plus la fréquence max). Effet mesuré sur 5 min de film : répartition des fréquences inchangée (≈ 50 % à 1,128 GHz, ≈ 42 % à 1,608 GHz) et température toujours 70–78 °C par paliers de quelques minutes. Non retenu. |
| **Netteté : comportement mesuré le 26/11** | Le compteur du moteur (`motor_ctrl`) repart à **400 à chaque démarrage** alors que l'objectif ne bouge pas : l'image reste nette d'un allumage à l'autre, mais une position chiffrée enregistrée avant un redémarrage ne veut plus rien dire. Limite haute logicielle à 511 (aucune butée mécanique entendue) ; aller-retour 392→511→392 sans perte de pas. Aucun capteur de fin de course. |
| `script.projecteur_launcher_configurer` | Envoie au launcher l'adresse HTTPS de HA (`am broadcast -n com.hy.home/.ConfigReceiver --es ha_url "<adresse-https-de-HA>"`). Le récepteur exige une permission que seul le shell ADB détient : une appli installée ne peut pas rediriger Maison. L'adresse réelle n'existe que dans ce script, **jamais dans ce dépôt public**. |

Commandes ADB utilisées (Android 14, sans root, shell) :

```sh
cmd package set-home-activity <paquet>/<activité>
cmd role get-role-holders android.app.role.HOME
cmd role add-role-holder --user 0 android.app.role.HOME <paquet>   # si le rôle n'a pas suivi
```

## Sécurité du projecteur (BADBOX 2.0) — état au 04/12

Référence : dépôt `maximilian-sh/hy350max-badbox-removal` (HY350 Max, H726) et article floforge « HY350 Max CleanRom ».
Constat sur notre appareil (lecture seule par ADB) : H726, carte `h726_p1` (ne jamais flasher une image `h726_p2`),
firmware `Projector_20261027.152745`, bootloader déverrouillé (`ro.boot.flash.locked=0`, état `orange`), A/B (slot `_b`),
SELinux **permissive**.

| Élément | Présent ? | Action |
|---|---|---|
| `com.htc.storeos` (téléchargeur), `com.htc.htcotaupdate` (OTA qui réinstalle) | non | — |
| `/system/xbin/hotacksu` (`-rwsr-sr-x root:shell` : root pour tout processus) | **oui** | nécessite root ou ROM propre |
| Services init root `qw.rc` (démon type su), `gmsopt.rc`, `appsdisable.rc`, `systemmix.rc` | **oui** | nécessite root ou ROM propre |
| `com.android.vending` = Tubesky (faux Play Store, `/product/priv-app/Tubesky`) | oui | gardé pour l'instant (mises à jour des applis) |
| Diffusion `com.mphotool.airplay`, `com.mphotool.dlna`, `com.htc.samescreen` (serveurs en Chine) | oui | **désactivées le 04/12** (`pm disable-user --user 0`) ; `com.mphotool.usbcastserver` l'était déjà |

À ne jamais désactiver : `com.htc.magcubicos` (réglages, trapèze), `com.hysd.vafocus` (autofocus), `com.android.toofifi` (HDMI).
Revenir en arrière : `pm enable <paquet>`.
Domaines contactés par le firmware d'origine (à bloquer si un DNS filtrant est mis en place) : `store-api.aodintech.com`,
`server.mphotool.com`, `server2.mphotool.com`, `ota.triplesai.com`, `hmma.baidu.com`, `dxp.baidu.com`, `stat.visionular.cn`.
Non fait (décision du 04/12) : DNS filtrant (AdGuard Home dans HA), root, ROM propre.
