# CalcStudioPro — V2.2 — FIN01.1

## Corrections et arbitrages

- **Formulaire.** Tableau et Graphique occupent deux colonnes de même largeur. Comprendre occupe une rangée entière. Enregistrer, Copier et Réinitialiser partagent une rangée dédiée avec pictogrammes. Les actions liées au résultat exigent un calcul valide. Comprendre et Réinitialiser restent disponibles.
- **Affichage.** Montants et durées sont limités à deux décimales, taux et rendements à quatre. Les durées retirent les zéros inutiles. Les montants utilisent une espace fine insécable comme séparateur de milliers. Les très grandes valeurs passent en notation scientifique. Un petit résultat arrondi à zéro est identifié par `≈` ou, dans un champ éditable, par l’aide sous le champ.
- **Conventions.** L’unité de durée et le nombre de jours par an restent visibles avec les options fermées. Le changement de convention reste dans les options.
- **CSV.** Le nom proposé est `CalcStudioPro_InteretsSimples_YYYY-MM-DD_HH-mm-ss.csv` ou `CalcStudioPro_InteretsComposes_YYYY-MM-DD_HH-mm-ss.csv`, à l’heure locale du clic. Le sélecteur Android garde le nom modifiable. L’encodage, les séparateurs et la précision d’origine des données exportées sont inchangés.
- **Graphique.** Les intitulés d’axes apparaissent uniquement dans le tracé. La légende associe chaque série disponible à un échantillon de son trait. Le panneau de lecture et le bilan permanent à échéance sont distincts. L’écart est toujours exprimé en capital composé moins capital simple. Si le mécanisme comparé sort de son domaine, le panneau l’indique à la durée sélectionnée et le bilan laisse les valeurs correspondantes vides si nécessaire.

## Précision et rétrocompatibilité

Le brouillon canonique de `FinanceSessions` conserve le texte numérique complet dont le moteur lit le `BigDecimal`. Le formulaire construit sa représentation séparément. La prise de focus ne réécrit pas le brouillon. Une modification effective du texte est enregistrée, et la perte de focus réactive la présentation arrondie. Lorsqu’une inconnue redevient éditable, sa valeur exacte alimente donc le moteur alors que le champ présente une valeur courte. Les conversions d’unité et de taux continuent de travailler sur les données canoniques.

Les limites des paramètres sont désormais 0–2 pour les montants et 0–4 pour les taux. Les préférences précédemment enregistrées au-delà de ces bornes sont plafonnées à la lecture. Il en va de même pour les préférences d’affichage des anciennes entrées d’historique. Le format versionné et les données de calcul des entrées sont conservés.

## Lecture graphique

L’instruction générique du canevas provenait de la sélection d’éléments de `InteractiveGraphCanvas`. Pour une série `LINE`, `GraphHitTesting.pointsNear` ne sélectionne pas les sommets de la ligne. Les courbes financières ordinaires ne pouvaient donc pas répondre comme le promettait l’instruction.

Le graphique financier s’ouvre en **Lecture** à la durée finale. Un appui dans la zone de tracé ou un glissement horizontal déplace le curseur vertical. Un curseur horizontal sous le tracé offre aussi un réglage temporel. En **Navigation**, le pincement et le déplacement du tracé retrouvent leurs gestes habituels. Réinitialiser le cadrage remet la fenêtre en place et conserve la durée lue.

La position graphique sert uniquement à déterminer la durée. Les capitaux et les marqueurs sont calculés par `InterestEvolution` pour cette durée, avec les conventions du scénario. Le bilan relit toujours l’échéance et reprend la valeur finale enregistrée par le formulaire. Une durée nulle affiche son résultat à l’origine et rend le curseur horizontal superflu.

Les nouveaux paramètres du canevas sont facultatifs. Les autres graphiques conservent leurs gestes, leurs graduations, leur sélection et leurs légendes.

## Composants communs et fichiers

| Zone | Fichiers |
|---|---|
| Formatage, brouillons et préférences | `FinanceModels.kt`, `FinanceSessions.kt`, `FinancePreferences.kt`, `FinanceHistoryCodec.kt`, `ui/FinanceHistoryScreens.kt`, `ui/FinanceScreens.kt` |
| Formulaire et actions | `ui/FinanceForm.kt`, `ui/FinanceFormActions.kt`, `ui/InterestScreens.kt` |
| Export et tableaux | `FinanceExportName.kt`, `ui/FinanceTableScreen.kt`, `interest/InterestTool.kt` |
| Lecture et synthèses | `interest/InterestRestitution.kt`, `ui/FinanceGraphScreen.kt`, `ui/FinanceGraphSummary.kt`, `statistics/graph/ui/InteractiveGraphCanvas.kt`, `statistics/graph/render/GraphCanvasRenderer.kt` |
| Tests | `FinanceDisplayPolishTest.kt`, `FinancePreferencesTest.kt`, `InterestGraphReadingTest.kt`, `FinanceFormTest.kt`, `FinanceGraphReadingTest.kt` |

Le composant de présentation, les actions du formulaire, le nommage CSV, la légende, le curseur graphique et le tableau compact de synthèse sont réutilisables. Le moteur financier `InterestEngine.kt` ne fait pas partie des modifications de ce lot.

## Qualification

| Contrôle | Résultat |
|---|---|
| FIN01 et FIN01.1 | **27 tests JVM ciblés réussis** |
| Non-régression | **504 tests JVM réussis sur 70 classes**, dont les tests graphiques existants |
| Compilation et assemblage | `:app:assembleDebug` et `:app:assembleDebugAndroidTest` réussis. Signatures vérifiées. Les 259 fichiers sources de la copie de build correspondent aux fichiers du projet. |
| Tests instrumentés de FIN01.1 | Compilés et assemblés, notamment le test de focus et de saisie et le test tactile du curseur. Aucun émulateur en cours d’exécution n’était accessible dans cette session. Ces tests restent à exécuter. |

Gradle a compilé les classes et fourni le chemin de classes JVM. Les suites ciblée et complète ont été exécutées dans cet ordre avec JUnit 4.13.2, selon la procédure de qualification déjà documentée dans TECH-TEST01. La validation visuelle des rangées de boutons et des gestes reste du ressort de la recette manuelle.

## Recette manuelle proposée

1. Sur un écran étroit, vérifier les trois groupes et la lisibilité de leurs pictogrammes. Retirer une donnée pour vérifier que Comprendre et Réinitialiser restent accessibles.
2. À partir de 10 000 à 5,5 %, sélectionner successivement le capital final et la durée. Vérifier la présentation courte, la conservation de la précision à la prise de focus, puis saisir une valeur réellement différente. Basculer entre jours, mois et années et vérifier l’affichage de la convention.
3. Exporter un tableau simple puis composé. Vérifier le nom proposé, sa modification dans le sélecteur, puis la présence des chiffres complets dans le CSV.
4. Afficher la comparaison à 5 % et −5 % sur 10 ans. Déplacer le curseur et vérifier que le bilan reste fixe. Tester le tracé au prorata, la durée nulle et la comparaison dont l’alternative s’arrête au capital nul.
5. Basculer en Navigation, zoomer et déplacer le tracé, puis revenir à Lecture. Vérifier les thèmes, Retour et MODE.

## Git

Les changements préexistants de FIN01 et TECH-TEST01 sont conservés. Version applicative intacte. Aucun commit, push ni tag.
