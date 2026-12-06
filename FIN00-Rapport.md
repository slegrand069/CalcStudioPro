# CalcStudioPro — V2.2 — Rapport du lot FIN00

## 1. Analyse préalable

Le dépôt était sur `main` au commit `449226c`, avec une modification locale de `FunctionValueTableCalculatorTest.kt` et plusieurs fichiers locaux non suivis. L’application Android repose sur Jetpack Compose, un `NavHost` central et des ViewModels au niveau de l’activité pour les états partagés entre écrans. Les réglages de la calculatrice sont stockés dans Preferences DataStore. L’historique de la calculatrice et les sessions statistiques s’appuient sur Room. Les études Fonctions utilisent leur propre format binaire.

La Géométrie utilise des champs Material 3, des valeurs éditables ou imposées et le repositionnement du champ au-dessus du clavier. Son composant de saisie est lié aux variantes géométriques. Le tableau Fonctions combine une liste de lignes chargées à la demande, le défilement horizontal et une cellule visuelle réutilisable. Le moteur graphique des Statistiques prend en charge les courbes, les points et les barres. Le Convertisseur propose des explications en français et la Géométrie présente des formules associées aux figures.

## 2. Architecture retenue

Les contrats, sessions, données d’historique et règles de formatage sont séparés de Compose. Le moteur est une fonction injectée par outil et testable sur la JVM. Le ViewModel Finances appartient à l’activité, ce qui conserve les brouillons au fil de la navigation et des changements de mode. Un nouveau ViewModel démarre avec des formulaires initiaux.

Un fichier Preferences DataStore dédié contient les préférences et au plus 100 entrées d’historique. Chaque entrée possède un identifiant UUID, un horodatage et une charge utile versionnée. La lecture peut identifier une entrée incompatible et laisser l’utilisateur la supprimer. L’ajout, le tri et la purge se font dans une même transaction.

## 3. Fonctionnalités opérationnelles

- Menu modal MODES à huit entrées, avec grille à trois colonnes, relief vert clair et sombre, indication du mode actif, retour visuel à l’appui et défilement vertical.
- Accueil Finances avec six familles, accès aux paramètres et accès à l’historique. Les six écrans de famille annoncent les outils à venir.
- Paramètres d’affichage modifiables et persistants, avec restauration de `€`, `2` décimales pour les montants et `4` pour les taux.
- Historique financier avec affichage de l’état vide, liste, consultation détaillée, suppression individuelle, effacement confirmé et gestion des entrées incompatibles ou des outils indisponibles.
- Commande MODE sur toutes les pages Finances. Depuis une page secondaire de Finances, sélectionner la tuile active ramène à l’accueil du module.

## 4. Composants existants réutilisés

- Navigation Compose, ViewModel d’activité, Preferences DataStore, thème Material 3 et bibliothèque de pictogrammes déjà référencée.
- `bringFocusedFieldIntoView`, utilisé en Géométrie et dans les champs financiers.
- Cellule Material du tableau Fonctions, extraite telle quelle dans un composant commun. Les cellules existantes gardent leur réglage à une ligne.
- `GraphSnapshot`, `GraphRange`, `GraphPreview` et `InteractiveGraphCanvas` du module Statistiques.

## 5. Composants préparatoires

| Composant | Capacité préparée pour les prochains lots |
|---|---|
| Formulaires financiers | Champs avec unité et validation, sélection exclusive de l’inconnue, brouillons indépendants, recalcul et copie du résultat, variante sans inconnue. |
| Sessions et validation | Retour à la valeur précise précédemment calculée, invalidation immédiate à la modification, réinitialisation ciblée, enregistrement sur validation explicite. |
| Historique | Rappel des données et des options avec recalcul par un outil enregistré, conservation des précisions, critères de compatibilité et prise en charge des flux. |
| Tableaux | Colonnes configurables, en-têtes, alignement numérique, défilement horizontal, lignes en liste paresseuse et export CSV via le sélecteur de documents Android. |
| Graphiques | Page dédiée avec MODE, axes, légende et réutilisation du rendu interactif. |
| Comprendre | Six sections, texte, formules annotées, tableaux, images et graphiques. Chargement d’un exemple dans le formulaire et retour à celui-ci. |

## 6. Fichiers créés et modifiés

Les chemins Kotlin ci-dessous sont relatifs à `app/src/<source set>/java/com/example/calcstudiopro/`.

| Source set | Action | Fichiers |
|---|---|---|
| `main` | Modifiés | `MainActivity.kt`, `navigation/ModeDestination.kt`, `ui/components/ModeSelectorDialog.kt`, `functions/table/ui/FunctionValueTableScreen.kt` |
| `main` | Créé | `ui/components/TableCell.kt` |
| `main` | Créés dans `finance/` | `FinanceModels.kt`, `FinanceSessions.kt`, `FinanceHistory.kt`, `FinanceHistoryCodec.kt`, `FinancePreferences.kt`, `FinanceViewModel.kt`, `FinanceTable.kt` |
| `main` | Créés dans `finance/ui/` | `FinanceNavigation.kt`, `FinanceScreens.kt`, `FinanceHistoryScreens.kt`, `FinanceForm.kt`, `FinanceTableScreen.kt`, `FinanceGraphScreen.kt`, `FinanceEducationScreen.kt` |
| `test` | Créés dans `finance/` | `FinanceSessionsTest.kt`, `FinancePreferencesTest.kt`, `FinancePresentationTest.kt` |
| `androidTest` | Créés dans `finance/` | `FinanceNavigationTest.kt`, `FinanceFormTest.kt` |

Ce rapport est à la racine du dépôt.

## 7. Écarts et exceptions de navigation

L’accueil Fonctions, la gestion d’études, l’éditeur, l’analyse, le tableau et le graphe Fonctions disposent d’une flèche Retour et utilisent cette exception validée par Stefan. Même disposition pour les paramètres généraux, les pages graphiques Statistiques 1D et 2D et le prototype graphique. La fenêtre plein écran des Statistiques se ferme via son bouton de fermeture ou Retour Android avant de retrouver l’écran qui l’a ouverte.

## 8. Arbitrages techniques

- Les contrats emploient des `BigDecimal` pour stocker et transférer les valeurs décimales exactes. Le moteur choisit ses règles de calcul et signale les approximations. L’arrondi à l’affichage est appliqué selon le type de valeur et les préférences.
- La saisie accepte la virgule, le point, les états intermédiaires et les valeurs signées suivant le domaine de chaque champ. Le symbole monétaire est un réglage d’affichage.
- Les réglages proposent une précision d’affichage de 0 à 12 décimales et un symbole de 8 caractères au maximum. L’historique conserve les unités et les préférences utilisées au moment du calcul.
- L’export utilise un CSV UTF‑8, le point-virgule et la virgule décimale. Les cellules numériques sont exportées avec leur précision d’origine.
- Le stockage de l’historique est borné en nombre d’entrées. L’évolution des charges utiles est réservée à des versions explicites du format.

## 9. Tests ciblés

**12 tests réussis.** Les tests couvrent l’ordre des modes, la sélection de l’inconnue, le retour d’une valeur exacte en entrée, les brouillons, les résultats obsolètes, les exemples pédagogiques, les flux, le formatage, les préférences, l’historique et l’export CSV.

## 10. Suite complète de tests JVM

**489 tests réussis sur 67 classes JUnit**, après les tests ciblés. La suite inclut la modification locale préexistante de `FunctionValueTableCalculatorTest.kt`. Le processus de test Gradle a rencontré un refus de connexion locale. Les deux séries ont été exécutées avec JUnit 4.13.2 à partir des classes compilées et du chemin de classes fourni par Gradle.

## 11. Compilation Debug

**`:app:assembleDebug` réussi.** L’APK `app-debug.apk` a été généré hors ligne dans une copie de travail dont les sources ont été vérifiées à l’identique. La signature APK v2 a été vérifiée avec `apksigner`. Une clé Debug temporaire a servi à la qualification, avec la configuration du dépôt intacte.

`:app:compileDebugAndroidTestKotlin` a réussi pour les tests Android de navigation et de formulaire. Leur exécution sur appareil reste à faire.

## 12. Vérifications manuelles sur Xiaomi

- Comparer le relief, les bordures, la lisibilité et la sélection du menu en clair et en sombre. Vérifier la dernière rangée de deux tuiles, ainsi que l’ouverture, la fermeture et le défilement en paysage et avec une police agrandie.
- Parcourir les huit entrées, les six familles et les pages Paramètres et Historique. Vérifier le retour Android et l’accès à MODE lors de la navigation.
- Modifier puis restaurer les paramètres financiers. Relancer l’application pour vérifier la persistance. Vérifier l’état vide de l’historique.
- Vérifier les zones tactiles et les annonces TalkBack pour le menu, les cartes de famille et les boutons de navigation.

## 13. Limitations et suite

FIN01 enregistrera les premiers outils de production et branchera leurs calculs et leurs contenus pédagogiques. En FIN00, le parcours de validation, de rappel et de réinjection exacte est exercé avec des moteurs de test. L’export Android, les graphiques et la page Comprendre sont disponibles comme composants pour les futurs résultats. Les graphiques temporels et les histogrammes pourront s’appuyer sur les séries existantes. Les représentations sectorielles et les traitements de cumul relèvent des futurs lots. Les futurs moteurs dont la durée de calcul le nécessitera pourront choisir une exécution asynchrone.

## 14. État Git final

Arbre de travail local sur `main`, au commit `449226c` et au même niveau que la référence locale `origin/main`. Les fichiers préexistants, dont la modification de `FunctionValueTableCalculatorTest.kt`, ont été préservés. Le diff Git ne présente pas d’erreur d’espacement. La clôture Git attend la validation de Stefan.
