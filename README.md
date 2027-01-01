# Noctis

Journal de la vie nocturne et pratique de l'éveil : rêves, rêves lucides, cauchemars, cauchemars lucides, sorties astrales, paralysies du sommeil, résumé de chaque nuit, tests de la réalité, analyse de la réalité, présence au corps, et leurs rappels.

Tout reste sur l'appareil. L'application Android va sur Internet seulement pour chercher ses mises à jour sur GitHub.

**[Télécharger Noctis pour Android](https://github.com/KasupNC/noctis-download/raw/main/Noctis.apk)** (Android 8 et suivants, gratuit)

## Organisation

Kotlin et Compose Multiplatform : un seul code pour Android et, ensuite, Windows.

- `shared` : tout ce qui est commun.
  - `data` : base SQLite (Room), sauvegarde et reprise.
  - `domain` : nuits, lune, calcul des rappels, textes des tests. Sans écran, donc facile à tester.
  - `ui` : les écrans.
  - `Platform.kt` : ce que chaque système fait à sa manière (notifications, fichiers).
- `androidApp` : l'activité, les alarmes et les notifications.
- `desktopApp` : une ébauche pour Windows. Le journal fonctionne ; il manque les rappels et l'installateur.

## Fabriquer et tester

Il faut un JDK 21 et le SDK Android (chemin dans `local.properties` : `sdk.dir=…`).

- `./gradlew :shared:jvmTest :androidApp:testEssaiDebugUnitTest` : les essais. `ScreensTest` parcourt l'application et range une image de chaque écran dans `shared/build/captures`. Sous Linux, régler `LC_ALL=C.UTF-8`, car les essais ont des noms accentués.
- `./gradlew :androidApp:assembleEssaiRelease` : l'APK d'essai. `assemblePubliqueRelease` : l'APK public.
- `./gradlew :desktopApp:run` : l'ébauche Windows.

## Version d'essai et version publique

- Essai : `nc.kasup.noctis.essai`, « Noctis Essai », icône verte. Publique : `nc.kasup.noctis`, « Noctis », icône bleu nuit. Les deux s'installent côte à côte et ne partagent rien.
- Numéro dans `gradle.properties` : quatre nombres pour un essai (0.1.0.1), trois pour une version publique. `noctis.versionCode` doit augmenter à chaque fois.
- Dépôts : le code ici, les versions publiques dans [`noctis-download`](https://github.com/KasupNC/noctis-download), les essais dans `noctis-test`, privé.

## Mises à jour depuis l'application

- Publique : sans compte ni clé, dans `noctis-download`. L'application lit `version.json`, puis l'APK qu'il nomme (`Noctis-0.1.1.apk`). `Noctis.apk` est une copie de la dernière version, à une adresse fixe pour le site.
- Essai : `noctis-test` est privé. Chaque testeur crée un accès GitHub en lecture seule, limité à ce dépôt, et le colle dans « Mises à jour ». Il est chiffré par le téléphone (`TokenStore.kt`), jamais dans le code, l'APK ou une sauvegarde.
- `version.json` décrit l'APK (numéro, taille, empreinte SHA-256, nouveautés). Noctis vérifie l'empreinte ; Android vérifie le nom de l'application et la signature.
- Déposer un essai : augmenter les deux numéros dans `gradle.properties`, ajouter la section dans `NOTES-DE-VERSION.md`, puis `scripts/publier-essai.sh ../noctis-test`.
- Publier une version publique : numéro à trois nombres, section dans `NOTES-DE-VERSION.md`, code envoyé sur GitHub, puis `scripts/publier-publique.sh ../noctis-download`.
- Essayer une mise à jour entière : `scripts/faux-github.py`, avec une version `debug`.

## Signature

La variable `NOCTIS_SIGNATURE` donne le chemin d'un fichier `signature.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`), gardé hors du dépôt. Un téléphone n'accepte une mise à jour que signée par la même clé : la perdre oblige à désinstaller, donc à perdre un journal non sauvegardé.

## Règles à garder

- Le nom des valeurs de `DreamType`, `PracticeKind` et `Outcome` est écrit dans la base et les sauvegardes : changer seulement leur texte affiché.
- Tout changement des tables demande une migration Room et une nouvelle version ; les schémas sont dans `shared/schemas`.
- Une nuit porte la date du soir où elle commence. Avant 18 h, on raconte la nuit passée.
- Une seule alarme Android est posée à la fois ; celle qui sonne pose la suivante (`Reminders.kt`). Les heures « par surprise » sont tirées d'après la date, donc toujours recalculables.

## Contact

Noctis est réalisé par l'équipe Kasup.nc.

- Support technique : support@kasup.nc
- Toute autre question : contact@kasup.nc

## Licence

Copyright © 2026-2027 Équipe Kasup.nc.

Noctis est un logiciel libre : vous pouvez le redistribuer et le modifier selon les termes de la licence publique générale GNU Affero, version 3, publiée par la Free Software Foundation. Il est fourni sans aucune garantie. Le texte complet est dans [`LICENSE`](LICENSE).

Les polices Bricolage Grotesque et Literata sont sous SIL Open Font License 1.1 ; les bibliothèques Kotlin, Compose Multiplatform et AndroidX, sous Apache 2.0. Leurs textes sont dans `shared/src/commonMain/composeResources/files/licences`, et dans l'application.
