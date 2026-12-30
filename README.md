# Noctis

Journal de la vie nocturne et pratique de l'éveil : rêves, rêves lucides, cauchemars, cauchemars lucides, sorties astrales, paralysies du sommeil, résumé de chaque nuit, tests de la réalité, analyse de la réalité, présence au corps, et leurs rappels.

Tout reste sur l'appareil. L'application Android ne demande pas l'accès à Internet.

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

- `./gradlew :shared:jvmTest` : les essais. `ScreensTest` parcourt l'application et range une image de chaque écran dans `shared/build/captures`. Sous Linux, régler `LC_ALL=C.UTF-8`, car les essais ont des noms accentués.
- `./gradlew :androidApp:assembleEssaiRelease` : l'APK d'essai. `assemblePubliqueRelease` : l'APK public.
- `./gradlew :desktopApp:run` : l'ébauche Windows.

## Version d'essai et version publique

- Essai : `nc.kasup.noctis.essai`, « Noctis Essai », icône verte. Publique : `nc.kasup.noctis`, « Noctis », icône bleu nuit. Les deux s'installent côte à côte et ne partagent rien.
- Numéro dans `gradle.properties` : quatre nombres pour un essai (0.1.0.1), trois pour une version publique. `noctis.versionCode` doit augmenter à chaque fois.
- Dépôts : le code ici, les APK d'essai dans `noctis-test`, les versions publiées dans `noctis-download`, seulement après validation des essais par l’équipe.

## Signature

La variable `NOCTIS_SIGNATURE` donne le chemin d'un fichier `signature.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`), gardé hors du dépôt. Un téléphone n'accepte une mise à jour que signée par la même clé : la perdre oblige à désinstaller, donc à perdre un journal non sauvegardé.

## Règles à garder

- Le nom des valeurs de `DreamType`, `PracticeKind` et `Outcome` est écrit dans la base et les sauvegardes : changer seulement leur texte affiché.
- Tout changement des tables demande une migration Room et une nouvelle version ; les schémas sont dans `shared/schemas`.
- Une nuit porte la date du soir où elle commence. Avant 18 h, on raconte la nuit passée.
- Une seule alarme Android est posée à la fois ; celle qui sonne pose la suivante (`Reminders.kt`). Les heures « par surprise » sont tirées d'après la date, donc toujours recalculables.
