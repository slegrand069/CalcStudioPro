# FUNC03 — Comparaisons, logique et conditions

## Périmètre

Extension du langage des fonctions personnelles avec booléens, comparaisons strictes et chaînées, logique à court-circuit, IF paresseux et APPROX à tolérance explicite. La barre Logique est disponible dans l’éditeur. Les constructions restent interdites en saisie scientifique directe. Le test de brouillon conserve le type du résultat.

## Choix techniques

- Le parseur scientifique existant est étendu par des niveaux de priorité. Une première passe analyse intégralement la définition, puis la passe d’évaluation exécute uniquement les branches nécessaires.
- Les valeurs internes distinguent nombres et booléens. Les opérations numériques, ANS, mémoires et bases historiques utilisent 1 ou 0 aux frontières. La persistance JSON reste inchangée.
- Les dépendances utilisent les positions des appels analysés dans toutes les branches. Les commentaires et les définitions incertaines restent intacts.
- Les anciens identifiants devenus réservés restent stockés. La bibliothèque signale les fonctions concernées. Les paramètres réservés doivent être renommés avant évaluation. Les appels aux nouveaux noms natifs gardent leur sens dans les définitions.
- Les limites techniques existantes de profondeur (96 niveaux d’analyse), de chaîne d’appels (32), de travail (100 000 étapes) et de source (100 000 caractères) protègent l’évaluation. Aucun réglage utilisateur n’est ajouté.
- Le parseur actuel relit le texte avec un contexte local et un état de calcul partagé. Pour FUNC04, il faudra représenter les plages de sous-expressions réévaluables, définir la portée des indices et partager les budgets entre itérations.

## Fichiers

Modifiés

- `app/src/main/java/com/example/calcstudiopro/CalculatorBaseTransition.kt`
- `app/src/main/java/com/example/calcstudiopro/MainActivity.kt`
- `app/src/main/java/com/example/calcstudiopro/domain/CalculatorEngine.kt`
- `app/src/main/java/com/example/calcstudiopro/personal/PersonalFunctionLibraryUi.kt`
- `app/src/main/java/com/example/calcstudiopro/personal/PersonalFunctionServices.kt`
- `app/src/main/java/com/example/calcstudiopro/personal/PersonalFunctions.kt`

Créés

- `app/src/main/java/com/example/calcstudiopro/domain/ScientificValue.kt`
- `app/src/test/java/com/example/calcstudiopro/personal/PersonalLogicTest.kt`
- `app/src/androidTest/java/com/example/calcstudiopro/personal/PersonalLogicUiTest.kt`
- `FUNC03-Grammaire.md`, `FUNC03-Recette.md`, `FUNC03-Rapport.md`
- `CSP-FUNC03-debug.apk` (livrable local de compilation, hors versionnement Git)
- `docs/qualification/FUNC03/FUNC03-jvm.xml` et `FUNC03-android.txt` (résultats de qualification)

## Qualification

- Suite JVM complète `testDebugUnitTest` réussie, 574 tests, zéro échec, erreur ou test ignoré. La référence était de 563 tests. Les 11 nouveaux tests couvrent les comparaisons, la logique, les conditions, APPROX, les contextes et les dépendances.
- Compilation `assembleDebug` et `assembleDebugAndroidTest` réussie.
- Émulateur Android API 37 isolé, 4 tests ciblés réussis dans `PersonalLogicUiTest` et `PersonalFunctionIntegrationUiTest`. Ils couvrent le brouillon, la barre Logique, le résultat booléen, l’insertion, la signature et le renommage.
- Le premier passage Android avait une assertion visant le conteneur du résultat. Le test ciblé a été corrigé pour lire le texte du résultat et éviter de saisir une parenthèse déjà insérée. Le passage final réussit.
- La suite instrumentée historique complète n’a pas été relancée. Ses deux réserves antérieures restent ouvertes.
- APK debug SHA-256 `325022AB4C0F94D8A709BCE08A6D4CE893EB044C9322AD9D57285EF464888462`.

## Interface et réserves

Les composants Compose et thèmes existants sont conservés. Le référentiel Figma de la bibliothèque a été consulté. Aucune refonte visuelle n’a été entreprise. Stefan a validé intégralement la recette physique Xiaomi.

Les itérations et leurs budgets avancés restent réservés à FUNC04. L’aide complète et la coloration avancée restent réservées à FUNC05.

Les incidents historiques restent des réserves techniques non bloquantes

- Échec intermittent de SettingsNavigationTest sur la présentation des résultats.
- Blocage de FunctionGraphCanvasDemoTest lors de la réinitialisation du viewport.

Leur origine exacte reste indéterminée.

## Statut

**GO avec réserves historiques non bloquantes.** Validation physique définitive de FUNC03 par Stefan. Les réserves concernent uniquement les tests instrumentés Android historiques. Aucune mesure globale de durée ou de consommation de tokens n’est disponible.
