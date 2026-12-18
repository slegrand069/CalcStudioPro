# CalcStudioPro — FUNC01

## Synthèse

Bibliothèque de fonctions personnelles accessible par FUNC en base décimale. Recherche, aperçu intégral, création, modification, duplication, suppression confirmée, import et export sont disponibles. Les définitions restent libres et sont conservées sans transformation.

## Choix techniques

- Écrans Jetpack Compose, thème existant et panneau inférieur Material. La liste utilise `LazyColumn`.
- Identités UUID, noms et paramètres sensibles à la casse. Les noms réservés sont contrôlés à l’enregistrement.
- Stockage privé dans `personal-functions.json`, séparé des mémoires et d’ANS. Écriture dans un fichier temporaire synchronisé puis remplacement atomique. Un échec de lecture bloque les écritures pour préserver les données.
- Sélecteurs Android OpenDocument et CreateDocument. Le format versionné et les conflits sont décrits dans [la documentation](FUNC01-Format-et-recette.md).
- Contrats de recherche, dépendances et évaluation préparés dans le paquet `personal`. Aucun moteur de calcul personnel n’est activé.

## Fichiers

Créés

- `app/src/main/java/com/example/calcstudiopro/personal/PersonalFunctions.kt`
- `app/src/main/java/com/example/calcstudiopro/personal/PersonalFunctionServices.kt`
- `app/src/main/java/com/example/calcstudiopro/personal/PersonalFunctionLibraryUi.kt`
- `app/src/test/java/com/example/calcstudiopro/personal/PersonalFunctionsTest.kt`
- `app/src/androidTest/java/com/example/calcstudiopro/personal/PersonalFunctionUiTest.kt`
- `FUNC01-Format-et-recette.md` et `FUNC01-Rapport.md`

Modifiés

- `app/src/main/java/com/example/calcstudiopro/MainActivity.kt`
- `app/build.gradle.kts` pour la bibliothèque JSON des tests JVM
- `app/src/androidTest/java/com/example/calcstudiopro/CspEvo01KeyboardTest.kt`
- `app/src/androidTest/java/com/example/calcstudiopro/ProgrammerModeTest.kt`

Les tests historiques ont été adaptés à l’ouverture de FUNC et au parcours STO/RCL avec sélection d’une mémoire.

## Maquettes et reports

Les variantes claires et sombres, les états vides, l’éditeur, les aperçus et les annotations Figma ont été consultés. Les contrôles utilisent les composants et couleurs du thème Android du projet. Les icônes sont celles de Material.

Le bouton Tester reste désactivé. Les catégories Logique, Itérations et Fonctions et mémoires indiquent leur disponibilité future. Les insertions simples sont disponibles dans Paramètres et Maths. L’analyse des dépendances, la réécriture des références et l’insertion dans la calculatrice sont différées à FUNC02. La coloration avancée et l’aide complète restent prévues pour FUNC05.

## Qualification

La compilation debug et les tests JVM passent. Les 556 tests JVM réussissent, dont 8 tests FUNC01.

Sur un AVD Android 37 indépendant, les 19 tests ciblés FUNC, mémoires, curseur, bases et clavier ont réussi. Après correction des insets, les 5 tests FUNC et clavier ont réussi à nouveau. Les 2 tests FUNC ont également réussi après l’ajustement final des icônes. La suite instrumentée complète n’a pas été exécutée.

La vérification visuelle sur l’AVD a confirmé l’accès aux commandes avec le clavier ouvert. Une fonction GOLDEN sans paramètre et sa définition ont été retrouvées après arrêt forcé et relance. L’export puis le réimport via les sélecteurs Android ont produit le bilan attendu, avec zéro import et un conflit ignoré.

Les captures de vérification se trouvent dans `build/func01-*.png`. Les journaux instrumentés sont dans `build/func01-instrumentation.log`, `build/func01-final-instrumentation.log` et `build/func01-personal-final.log`.

L’APK debug est disponible dans `app/build/outputs/apk/debug/app-debug.apk`.

La recette physique Xiaomi figure dans [la procédure](FUNC01-Format-et-recette.md). La validation de FUNC01 a été confirmée par l’utilisateur.

## Durée

Environ 57 minutes écoulées, compilation et qualification comprises. La consommation de tokens n’est pas disponible.

## Statut proposé

**GO — FUNC01 validé.**
