# CSP-EVO04 — EVO-0018

## Implémentation

Le convertisseur enregistre automatiquement son état dans les préférences privées Android, selon le mécanisme SharedPreferences déjà utilisé pour les mémoires de la calculatrice. Les identifiants de catégorie et d’unités, les deux textes et le champ actif sont conservés. Les textes restent inchangés, y compris les décimales longues, les saisies intermédiaires et les champs vides. Le résultat et les erreurs sont recalculés à la restauration. Une donnée absente, mal formée ou incompatible ramène à l’état initial.

L’écriture utilise `commit()` pour assurer la présence sur disque avant un arrêt forcé immédiat. Elle est synchrone à chaque modification.

L’interface et le comportement de première utilisation restent inchangés. Aucun autre module ne lit ces préférences.

## Qualification

Compilation debug et APK de tests Android réussies. Les 15 tests JVM ciblés du convertisseur réussissent, dont 3 tests de persistance. Sur l’émulateur Pixel 8 Pro, le test d’interface ciblé réussit pour la sélection, la saisie, la navigation, l’inversion et l’effacement. Les trois phases Android de persistance réussissent dans des processus distincts séparés par un arrêt forcé, y compris après effacement. La campagne instrumentée historique complète n’a pas été lancée.

## Fichiers

- `app/src/main/java/com/example/calcstudiopro/MainActivity.kt`
- `app/src/main/java/com/example/calcstudiopro/converter/ConverterViewModel.kt`
- `app/src/main/java/com/example/calcstudiopro/converter/ConverterPersistence.kt`
- `app/src/test/java/com/example/calcstudiopro/converter/ConverterPersistenceTest.kt`
- `app/src/androidTest/java/com/example/calcstudiopro/converter/ConverterPersistenceUiTest.kt`
- `app/src/androidTest/java/com/example/calcstudiopro/converter/ConverterProcessPersistenceTest.kt`

## Livrable

`CSP-EVO04-debug.apk` à la racine du projet.

## Recette physique Xiaomi

1. Installer l’APK debug et ouvrir Convertisseur.
2. Choisir Température, puis Kelvin et Fahrenheit. Saisir 298,123456789 et vérifier le résultat.
3. Passer en Calculatrice puis revenir. Vérifier les unités et la saisie.
4. Forcer l’arrêt depuis les paramètres Android, relancer et revenir au convertisseur.
5. Inverser les unités, modifier plusieurs fois la valeur et vérifier après un nouvel arrêt.
6. Effacer la valeur, forcer l’arrêt et relancer. Vérifier que le champ reste vide.

Validation physique Xiaomi à effectuer sur appareil.
