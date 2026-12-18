# CalcStudioPro — FUNC02

## Synthèse

FUNC02 active les appels de fonctions personnelles en base décimale, leur composition, la lecture des mémoires, l’insertion depuis FUNC et le test d’un brouillon. Les signatures apparaissent dans la ligne de statut existante. Les dialogues de renommage et de suppression présentent les dépendances identifiées et les analyses incertaines.

## Choix techniques

- Extension de l’analyseur de `CalculatorEngine` et réutilisation des opérations scientifiques et des valeurs `Double`. Chaque appel possède ses paramètres locaux et partage une chaîne active de fonctions.
- Les mémoires sont fournies sous forme d’un instantané en lecture seule. Seule une validation réussie depuis la calculatrice met à jour ANS. Le test utilise un contexte de brouillon et ne persiste aucune donnée.
- L’analyse des dépendances relève les positions des noms d’appels dans le texte original. Les remplacements se font de droite à gauche sur les seules références certaines. Le stockage atomique de FUNC01 conserve le format JSON existant.
- Le curseur traite les noms d’appels comme des éléments atomiques. La suppression d’un appel vide retire aussi ses séparateurs et sa parenthèse fermante.
- La grammaire et les limites figurent dans [FUNC02-Grammaire.md](FUNC02-Grammaire.md). La recette physique figure dans [FUNC02-Recette.md](FUNC02-Recette.md).

## Fichiers

Créés

- `app/src/test/java/com/example/calcstudiopro/personal/PersonalFunctionEngineTest.kt`
- `app/src/androidTest/java/com/example/calcstudiopro/personal/PersonalFunctionIntegrationUiTest.kt`
- `FUNC02-Grammaire.md`, `FUNC02-Recette.md` et `FUNC02-Rapport.md`
- `CSP-FUNC02-debug.apk` conservé localement, hors versionnement
- `docs/qualification/FUNC02/FUNC02-android.txt` et `FUNC02-jvm.xml`

Modifiés

- `app/src/main/java/com/example/calcstudiopro/domain/CalculatorEngine.kt`
- `app/src/main/java/com/example/calcstudiopro/ExpressionCursor.kt`
- `app/src/main/java/com/example/calcstudiopro/MainActivity.kt`
- `app/src/main/java/com/example/calcstudiopro/personal/PersonalFunctionServices.kt`
- `app/src/main/java/com/example/calcstudiopro/personal/PersonalFunctionLibraryUi.kt`
- `app/src/androidTest/java/com/example/calcstudiopro/CalculatorErgonomicsTest.kt` pour corriger quatre appels dont le préfixe du sélecteur était doublé.
- `app/src/androidTest/java/com/example/calcstudiopro/SettingsNavigationTest.kt` et `TrigFunctionEntryTest.kt` pour adapter les attentes de résultat vide et de factorielle au clavier existant.
- `app/src/androidTest/java/com/example/calcstudiopro/functions/analysis/ui/FunctionAnalysisScreenTest.kt` et `functions/graph/ui/FunctionGraphAnalysisOverlayCanvasTest.kt` pour vérifier un résultat défilant et retirer une synchronisation imbriquée dans le thread principal.
- `app/src/androidTest/java/com/example/calcstudiopro/functions/FunctionStudyNavigationTest.kt` et `geometry/GeometryResultScrollTest.kt` pour tenir compte du mode angulaire initial et du chargement différé des listes.

## Limites et suites

Les limites techniques sont détaillées dans la grammaire. Les dépendances d’une définition non analysable restent incertaines et ne sont jamais réécrites automatiquement. Les comparaisons, conditions, itérations et budgets avancés restent prévus pour FUNC03 et FUNC04. L’analyseur récursif existant devra être étendu avec soin pour ces constructions et leurs budgets. L’aide complète et la coloration avancée restent prévues pour FUNC05.

## Maquettes

Les écrans de test et les dialogues de dépendances suivent les parcours Figma FUNC V1. Les champs et dialogues réutilisent les composants Compose de l’application. La présentation des choix de dépendances utilise des boutons textuels. La ligne de statut garde la typographie et la hauteur existantes. Stefan a validé intégralement la recette physique Xiaomi, y compris les messages d’erreur. Les éventuels ajustements visuels sont réservés à FUNC05.

## Qualification

- Compilation debug et compilation des tests Android réussies.
- Suite JVM complète réexécutée avec `testDebugUnitTest --rerun` et réussie, 563 tests, aucun échec ni test ignoré. La référence FUNC01 était de 556 tests.
- Émulateur Android API 37, résolution de travail 612 × 1362, densité 240. Les quatre tests du paquet personnel avaient réussi lors du passage précédent.
- Le passage Android de clôture, lancé après la correction du test de géométrie, prévoyait 159 tests. Il a terminé 99 tests, dont 98 réussis et un en échec. Le test 100 est resté bloqué et les 59 suivants n’ont pas démarré.
- Échec de `SettingsNavigationTest.permanentPresentationFormatsLiveAndValidatedResultsWithoutChangingExpression` à `SettingsNavigationTest.kt:125`. Après bascule de présentation du calcul `1÷3+1÷4`, l’assertion attendait `0.5833333333` et le nœud `calculator-result` affichait `7/12`. La cause reste à déterminer.
- Le test `FunctionGraphCanvasDemoTest.resetCommandRestoresInitialViewportAfterPan` a démarré puis n’a plus produit de résultat pendant plus de 14 minutes. L’instrumentation a été arrêtée sur l’émulateur isolé. Le lanceur a signalé `Process crashed` après cet arrêt. La cause du blocage reste à déterminer.
- Le [journal Android](docs/qualification/FUNC02/FUNC02-android.txt) conserve la sortie d’instrumentation de clôture. Le [rapport JVM](docs/qualification/FUNC02/FUNC02-jvm.xml) regroupe les rapports XML des 78 suites, avec les noms d’hôtes retirés. Aucune qualification supplémentaire n’a été lancée après les incidents.
- Les passages précédents ont permis de corriger des sélecteurs et des attentes obsolètes dans les tests existants. Les modifications correspondantes concernent les tests.
- Durée écoulée estimée à environ 2 h 30, passages répétés compris. La durée active exacte et la consommation de tokens ne sont pas disponibles.
- APK local `CSP-FUNC02-debug.apk`, SHA-256 `64DF3B4E98E6835C24914669BA04F261F63EE412C22BCD65987BDD9C9008D82F`.

## Décision de clôture

**GO avec réserves techniques non bloquantes**, sur arbitrage explicite de Stefan. La recette physique Xiaomi est intégralement validée. L’anomalie FRAC/DEC du test instrumenté n’est pas reproductible sur l’appareil physique.

Les incidents de présentation et de réinitialisation du viewport restent ouverts. Une fragilité des tests instrumentés est suspectée, sans preuve. Leur origine exacte reste à déterminer. Stefan autorise la publication avec ces réserves.
