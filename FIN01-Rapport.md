# CalcStudioPro — V2.2 — Rapport du lot FIN01

## 1. Analyse préalable

Sur `main`, le commit de départ était `50533da`, aligné avec la référence locale `origin/main` et précédé du lot FIN00. Les fichiers non suivis préexistants étaient les dossiers de pièces jointes, deux fichiers IDE et `F4.0-Audit.md`. FIN00 disposait déjà d’une session par outil, d’un formulaire réversible à une inconnue, d’un historique versionné et des composants de tableau, d’export, de graphique et de pédagogie. Le formulaire de FIN01 a demandé un second champ calculé et des unités dépendantes des options.

## 2. Architecture et composants réutilisés

- `finance/interest` porte les conventions, le moteur Kotlin et les modèles de restitution. Le moteur peut être testé indépendamment de Compose.
- Les sessions FIN00 conservent les textes saisis et recalculent après chaque changement. Les résultats valides sont transférés avec leur valeur décimale lors du changement d’inconnue.
- Les composants communs prennent en charge le champ complémentaire en lecture seule et les unités dynamiques. FIN01 réutilise le stockage DataStore, le codec de l’historique, la liste paresseuse des tableaux, le sélecteur d’export Android, le moteur graphique et la page Comprendre.

## 3. Fonctionnalités

- Finances → Intérêts ouvre le formulaire avec cinq inconnues et trois champs éditables. Les réglages initiaux donnent 16 288,95 de capital final pour 10 000 à 5 % sur 10 ans en capitalisation annuelle.
- Les mécanismes simples et composés partagent les données du formulaire. Les conventions composées sont conservées lors des bascules. Années, mois, jours et conventions fixes 360/365 sont disponibles. La réinitialisation remet le formulaire Intérêts et ses options aux valeurs initiales.
- L’historique enregistre le calcul sur action explicite et restaure le mécanisme, l’inconnue, les valeurs et les conventions. L’export CSV porte sur le tableau complet, en UTF-8 et avec les séparateurs de FIN00.
- La navigation MODE est disponible sur les écrans du lot. FIN01-UI01 remplace la flèche Retour de l’accueil Fonctions par MODE. Les flèches des écrans secondaires sont conservées.

## 4. Contrats mathématiques

| Mécanisme | Facteur d’évolution |
|---|---|
| Simple | `1 + r × t` |
| Composé périodique exponentiel | `(1 + j/m)^(m × t)` |
| Composé périodique avec prorata | `(1 + j/m)^n × (1 + f × j/m)` |
| Continu | `exp(δ × t)` |

Les durées internes sont en années. Les taux internes sont décimaux. Les contrats et l’historique exposent les taux en points de pourcentage. Le capital initial, le capital final et la durée sont positifs ou nuls. Le facteur simple peut être nul. Le facteur périodique doit être strictement positif. Le rendement global est indéfini pour un capital initial nul.

## 5. Résolution

Les inversions du modèle simple sont décimales. Le moteur composé et continu emploie les inverses logarithmiques. Avec le prorata, la durée se décompose en périodes complètes, puis en fraction obtenue par inversion linéaire. Pour le taux au prorata, les cas analytiques sont traités directement. Les autres cas utilisent une dichotomie bornée dans l’espace logarithmique du facteur périodique.

## 6. Précisions et tolérances

- Les calculs décimaux emploient `MathContext.DECIMAL128` (34 chiffres significatifs). Les valeurs saisies, calculées, transférées et enregistrées sont des `BigDecimal`.
- Les logarithmes et exponentielles utilisent la double précision, avec `log1p` et `expm1` près de zéro. Les résultats composés à taux non nul sont signalés comme approchés. L’affichage seul utilise les décimales des paramètres financiers.
- Frontières de période reconnues à 8 ULP pour les opérations en double. Le découpage décimal utilise le maximum de 10⁻³⁰ période et de 10⁻³² fois le nombre de périodes. Vérification des inverses par réinjection avec tolérance relative de 2 × 10⁻¹⁰ sur le capital final. La tolérance absolue du résidu est nulle, afin de préserver les cas de petits capitaux.
- La dichotomie s’arrête à l’égalité du résidu, à la limite du pas représentable ou après 180 itérations. Les débordements, sous-dépassements et conversions non représentables mènent à un état numérique explicite. La validation protège aussi les opérations décimales des entrées au-delà de 1 000 chiffres de précision ou d’amplitude décimale.

## 7. Cas particuliers

Le moteur distingue saisie incomplète, donnée hors domaine, solution, résultat approché, absence de solution, infinité de solutions et limite numérique. La durée nulle, le taux nul, le capital initial nul, le facteur simple nul, le capital composé final nul et les durées inverses négatives font l’objet de messages distincts.

## 8. Pédagogie

Comprendre présente les formules directes et inverses, les trois modèles, les taux nominaux et effectifs, le prorata, les hypothèses, les taux négatifs, la comparaison sur 20 ans, la règle des 72 et les conventions de jours. Les exemples chargent les données et options nécessaires à leur reproduction. Ils n’ajoutent aucune entrée à l’historique.

## 9. Fichiers

Les chemins Kotlin sont relatifs à `app/src/<source set>/java/com/example/calcstudiopro`.

| Source set | Fichiers |
|---|---|
| `main`, créés | `finance/interest/InterestTool.kt`, `InterestEngine.kt`, `InterestRestitution.kt`. `finance/ui/InterestScreens.kt`, `InterestEducation.kt`. |
| `main`, modifiés | `finance/FinanceModels.kt`, `FinanceSessions.kt`, `FinanceViewModel.kt`, `FinanceHistory.kt`. `finance/ui/FinanceForm.kt`, `FinanceNavigation.kt`, `FinanceHistoryScreens.kt`, `FinanceTableScreen.kt`, `FinanceGraphScreen.kt`. |
| `main`, intégration | `MainActivity.kt`, `functions/FunctionStudyScreen.kt`, `statistics/graph/model/GraphModels.kt`, `statistics/graph/render/GraphCanvasRenderer.kt`, `statistics/graph/ui/InteractiveGraphCanvas.kt`. |
| `test`, créé | `finance/interest/InterestEngineTest.kt`. |
| `androidTest`, modifiés | `finance/FinanceNavigationTest.kt`, `functions/FunctionStudyScreenTest.kt`. |

Ce rapport est à la racine du dépôt.

## 10. Références numériques

| Scénario | Capital final |
|---|---:|
| Simple, 5 %, 10 ans | 15 000,00 |
| Composé annuel, 5 %, 10 ans | 16 288,95 |
| Composé mensuel, 12 % nominal, un an | 11 268,25 |
| Continu, 5 %, un an | 10 512,71 |
| Simple, −5 %, 2 ans | 9 000,00 |
| Composé annuel, −5 %, 2 ans | 9 025,00 |
| Simple, −50 %, 2 ans | 0,00 |
| Composé annuel exponentiel, 5 %, 2,5 ans | 11 297,26 |
| Composé annuel au prorata, 5 %, 2,5 ans | 11 300,63 |

Tous les scénarios partent de 10 000. Les références entières proviennent de produits indépendants. Pour la durée fractionnaire exponentielle, la référence est obtenue par `10 000 × 1,05² × √1,05`. Le prorata remplace la racine par `1 + 0,5 × 0,05`.

## 11. Tests ciblés

18 tests Finances réussis sur 4 classes, dont 6 méthodes nouvelles. Ces méthodes couvrent les valeurs de référence, les 210 combinaisons d’inversion (7 variantes × 2 signes × 3 durées × 5 inconnues), les cas dégénérés, les taux faibles, les changements d’unités, le rappel et le cas limite des 10 000 lignes.

## 12. Suite JVM complète

495 tests réussis sur 68 classes. Le processus JVM enfant de Gradle avait rencontré un refus de connexion locale lors du lot précédent dans cet environnement. Gradle a compilé la variante Debug et les classes JVM. Une tâche d’initialisation temporaire a exporté `testDebugUnitTest.classpath` et `testClassesDirs`. Les classes JUnit de ces répertoires ont ensuite été exécutées avec `java -cp <classpath> org.junit.runner.JUnitCore <classes>`, d’abord pour les classes Finances, puis pour la suite complète.

## 13. Tests Android

`:app:assembleDebugAndroidTest` réussi. L’APK de tests inclut la navigation Finances, le formulaire réversible et l’accès à MODES depuis l’accueil Fonctions. Après le feu vert de Stefan, ADB a échoué avant la détection du téléphone. Son serveur ne démarre pas dans la session Windows utilisée pour les tests. La tentative en premier plan échoue à la création de la paire de sockets locale (`failed to create fdevent interrupt socketpair`). Le pilotage d’Android Studio était également indisponible dans cette session. Aucun APK n’a été installé et aucun test instrumenté n’a été exécuté sur le téléphone.

## 14. Compilation Debug

`:app:assembleDebug` réussi hors ligne avec Gradle 9.5.0. La signature APK v2 a été vérifiée avec `apksigner`. La compilation et le conditionnement ont été réalisés sur une copie de travail temporaire. Le contrôle Windows de l’écriture sur les répertoires et les fichiers existants a nécessité un script d’initialisation local et la régénération de l’APK dans cette copie. La configuration du dépôt n’a pas été modifiée.

## 15. Arbitrages techniques

Le tableau et le graphique travaillent sur le même scénario que le formulaire et reprennent ses valeurs terminales. Le tableau est calculé hors du thread d’interface et vérifie la limite de 10 000 lignes avant allocation. Les granularités de restitution sont indépendantes de la fréquence de capitalisation. Le graphique effectue une comparaison facultative et conserve les derniers choix de la session.

## 16. Limites

Pour les durées comportant beaucoup de périodes, la courbe au prorata relie un échantillon de frontières et le mentionne. Une comparaison simple peut s’arrêter à un facteur nul. Le graphique signale les valeurs situées hors de sa plage de représentation en double précision.

## 17. Recette manuelle Xiaomi

1. Vérifier les cinq sélecteurs radio, les trois champs éditables et la réinjection précise après changement d’inconnue.
2. Basculer entre simple et composé, changer d’unité et de nature de taux, puis contrôler le résultat et les options restaurées.
3. Vérifier la dernière ligne partielle et le CSV, puis comparer les deux courbes sur les mêmes données.
4. Charger un exemple, enregistrer un calcul, redémarrer l’application et rappeler l’entrée.
5. Contrôler MODE sur les pages Finances et sur l’accueil Fonctions, puis les flèches Retour des pages secondaires.
6. Contrôler le formulaire en clair et sombre en portrait. La recette Xiaomi est réservée à Stefan.

## 18. État Git final

Travail local sur `main`, base `50533da`, clôture Git en attente de la validation de Stefan.
