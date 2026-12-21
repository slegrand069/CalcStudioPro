# FUNC04 — Sommes, produits, itérations et primitives

Référence de départ `2025c7f43ddb6f6ea8986dafaf7e5030a8d4920f`.

## Périmètre

SUM, PROD, ITERATE et ACC sont disponibles dans les définitions personnelles. Les primitives complémentaires, les modèles d’insertion, les budgets persistants et le calcul asynchrone sont intégrés. La saisie scientifique ordinaire conserve sa grammaire.

## Architecture

- Le parseur de CalculatorEngine construit des expressions exécutables pour les définitions. Chaque définition est compilée une fois par évaluation et réutilisée par les appels et les boucles. Les branches sont analysées avant exécution. Le moteur scientifique existant fournit les opérations numériques.
- Chaque corps reçoit une portée locale. Les indices et ACC sont restaurés à la sortie par séparation des portées. Un appel de fonction repart avec ses seuls paramètres et les mémoires en lecture seule.
- Un contrôle partagé compte les itérations et les étapes, vérifie le temps et l’annulation. Les calculs de primitives coûteuses vérifient également ce contrôle.
- Les calculs personnels validés par = et les tests de brouillons s’exécutent sur un thread de travail. Les appels simples disposent d’un aperçu asynchrone différé. Les définitions comportant des opérations potentiellement longues attendent la validation. Le panneau apparaît après 500 ms et les mises à jour sont espacées d’au moins 100 ms.
- Le total est affiché pour une boucle racine sans appels ou boucles imbriqués. Les autres calculs affichent le nombre d’itérations réalisées. Une annulation invalide le travail en cours et empêche la publication de son résultat. ANS et les mémoires ne sont modifiés qu’après validation réussie.
- Les trois budgets sont conservés dans le DataStore des paramètres. Les valeurs sont contrôlées avant enregistrement. Les limites structurelles de source, de profondeur et de chaîne d’appels restent actives.
- Les mesures JVM confirment que les sommes de 100 000 termes restent sous les budgets initiaux. Les défauts proposés sont conservés pour une protection indépendante sur téléphone. La recette Xiaomi a confirmé un résultat correct et rapide pour SUM sur 100 000 termes.
- Les dépendances proviennent des appels analysés, y compris dans les bornes, le pas et les corps. Les anciens noms devenus réservés restent stockés et sont signalés.

## Primitives

Le moteur fournit déjà les opérations arithmétiques, la factorielle, les pourcentages, la division euclidienne et les primitives `sqrt`, `pow`, `ln`, `log`, `exp`, `sin`, `cos`, `tan`, `asin`, `acos`, `atan`. FUNC03 fournit les comparaisons, la logique, IF et APPROX.

FUNC04 ajoute MOD, QUOT, FLOOR, CEIL, TRUNC, ROUND, GCD, LCM, ISINT, ISPRIME, COMB, PERM et ATAN2 dans les définitions personnelles. MOD et QUOT réutilisent la division euclidienne. ISPRIME utilise un test de Miller-Rabin déterministe pour la plage d’entiers acceptée. COMB et PERM utilisent des entiers intermédiaires exacts et contrôlent la capacité du résultat.

Les domaines, conventions d’arrondi et limites sont détaillés dans [la grammaire](FUNC04-Grammaire.md).

## Fichiers

Modifiés

- `app/src/main/java/com/example/calcstudiopro/MainActivity.kt`
- `app/src/main/java/com/example/calcstudiopro/domain/CalculatorEngine.kt`
- `app/src/main/java/com/example/calcstudiopro/domain/ScientificValue.kt`
- `app/src/main/java/com/example/calcstudiopro/personal/PersonalFunctionLibraryUi.kt`
- `app/src/main/java/com/example/calcstudiopro/personal/PersonalFunctionServices.kt`
- `app/src/main/java/com/example/calcstudiopro/personal/PersonalFunctions.kt`
- `app/src/main/java/com/example/calcstudiopro/settings/AppSettings.kt`
- `app/src/main/java/com/example/calcstudiopro/settings/SettingsRepository.kt`
- `app/src/main/java/com/example/calcstudiopro/settings/SettingsScreen.kt`
- `app/src/main/java/com/example/calcstudiopro/settings/SettingsViewModel.kt`
- `app/src/androidTest/java/com/example/calcstudiopro/personal/PersonalLogicUiTest.kt` (attente du résultat asynchrone)

Créés

- `app/src/main/java/com/example/calcstudiopro/CalculationRunner.kt`
- `app/src/main/java/com/example/calcstudiopro/domain/CalculationBudget.kt`
- `app/src/main/java/com/example/calcstudiopro/domain/PersonalPrimitives.kt`
- `app/src/test/java/com/example/calcstudiopro/personal/PersonalIterationTest.kt`
- `app/src/test/java/com/example/calcstudiopro/personal/IterationPerformanceTest.kt`
- `app/src/androidTest/java/com/example/calcstudiopro/personal/PersonalIterationUiTest.kt`
- `app/src/androidTest/java/com/example/calcstudiopro/settings/CalculationBudgetUiTest.kt`
- `FUNC04-Rapport.md`, `FUNC04-Grammaire.md`, `FUNC04-Recette.md`, `FUNC04-Performances.md`
- `CSP-FUNC04-debug.apk` (livrable local)
- `docs/qualification/FUNC04/FUNC04-jvm.xml` et `FUNC04-android.txt`

## Qualification

- Suite JVM complète réussie, 586 tests, zéro échec, erreur ou test ignoré. Référence FUNC03 de 574 tests.
- Compilation debug et compilation des tests Android réussies.
- Émulateur isolé Android API 37, 7 tests ciblés réussis. Parcours de brouillon, barre Itérations, progression et annulation avec conservation d’ANS, réglages persistants et régressions FUNC03.
- Mesures détaillées dans [FUNC04-Performances.md](FUNC04-Performances.md).
- APK debug SHA-256 `CC65E69C88D192C51D308E3848B2D7972CBE818E92E43981BFA3A0ED4BAD7844`.

## Incidents pendant la qualification

- Un test de portée supposait à tort que la mémoire homonyme était absente. Il vérifie désormais la lecture de cette mémoire et l’absence de fuite d’un indice sans mémoire.
- Un passage JVM a rencontré un délai dépassé dans `StatisticsViewModelTest.clearCurrentDataKeepsEditorAndPersistsOnlyTheActiveDimension`. La suite complète a ensuite réussi. L’origine exacte du délai reste indéterminée.
- Le premier passage Android a échoué sur une assertion de résultat FUNC03 exécutée avant la fin de l’aperçu asynchrone. L’attente du texte a été ajoutée au test ciblé. Le passage final réussit.

## Réserves et statut

Stefan a validé intégralement la recette physique Xiaomi. Les itérations, imbrications, portées locales et primitives sont conformes. Les protections se déclenchent normalement avec les budgets par défaut. Les calculs longs ont été validés après augmentation des budgets de calcul et réglage de la durée maximale à 30 secondes. Aucune anomalie fonctionnelle ne reste ouverte.

**GO définitif avec réserves techniques historiques non bloquantes.** Les incidents Android de FUNC03 restent ouverts, avec un échec intermittent de SettingsNavigationTest sur la présentation des résultats et un blocage de FunctionGraphCanvasDemoTest lors de la réinitialisation du viewport. Leur origine exacte reste indéterminée. Le délai dépassé intermittent du test JVM Statistiques reste consigné dans les incidents de qualification.

Le périmètre fonctionnel immédiat du chantier FUNC est terminé avec 29 points acquis sur 29. Les 5 points de FUNC05 restent au RAF différé. FUNC05 n’a pas été démarré. La durée globale et la consommation de tokens n’ont pas été mesurées.
