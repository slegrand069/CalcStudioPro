# CalcStudioPro — Extension FUNC : listes et WHILE

**25/12/2026 — Lot unique de 15 points autorisé par Stefan et le BDP.**

## Livraison

- Listes numériques plates, immuables, ordonnées ; liste vide et doublons admis.
- LIST, APPEND, GET (indices à partir de 1), SIZE et LET.
- COLLECT avec condition facultative, testée avant l'expression, et pas facultatif.
- WHILE sous forme d'expression : initialisation une fois, condition avant le corps, ACC numérique ou liste, zéro tour possible et retour implicite.
- IF et ITERATE conservent les listes ; appels composés et arguments de test typés.
- Aperçu compact, consultation complète numérotée par appui, dans la calculatrice, le test et l'historique.
- ANS et mémoires préservés après un résultat liste ; commandes incompatibles indisponibles. Un chiffre après validation commence un nouveau calcul.
- Historique complet, sans recalcul ; nouveau codec interne relisant les anciennes entrées. Pas de modification du schéma Room.
- Aide des nouvelles constructions, boutons d'insertion et coloration préservant le texte et les positions du curseur.

La grammaire complète et les scénarios de recette figurent dans [la grammaire](FUNC-Listes-While-Grammaire.md) et [la recette commune](FUNC-Listes-While-Recette.md).

## Choix techniques et limites

Le moteur CalculatorEngine et ScientificValue est élargi. Les interfaces numériques existantes restent disponibles. Les arguments du test et la définition partagent un même contrôle de calcul. Le modèle CalculatorValue des mémoires demeure scalaire ; il est isolé dans son propre fichier sans changement de contenu.

APPEND utilise un arbre immuable à indexation binaire : 15 nouveaux nœuds par ajout, partage des autres branches. Plafond de 10 000 éléments par liste et budget conservateur cumulé d'un million de nœuds par évaluation. Ce budget compte les allocations, pas la mémoire vive instantanée ; plusieurs listes intermédiaires peuvent l'épuiser avant d'atteindre les autres budgets. Les budgets FUNC04 et l'annulation restent actifs dans les boucles et appels imbriqués. Aucun résultat partiel n'est validé en cas de dépassement.

Le codec d'historique version 2 conserve les valeurs Double originales, y compris le zéro négatif, et prend en charge les longues expressions. Sa lecture accepte la version 1. Les listes ne sont pas proposées comme valeurs scalaires réutilisables.

Le moteur des études numériques reste indépendant et scalaire. Aucun pont nouveau FUNC–études, aucun tracé multiple ni conversion implicite. La mutualisation avec les complexes concerne le transport de résultats typés et les frontières d'affichage ; l'arithmétique complexe n'est pas implémentée.

## Qualification

Environnement : Linux, JDK 25, Gradle 9.5.0, AGP 9.3.3, SDK Android 37.0. Configuration du projet conservée ; les outils manquants ont été installés hors du dépôt.

Commande de référence :

```text
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
```

| Contrôle | Résultat |
|---|---|
| Suite JVM complète | **606 tests, 83 suites, zéro échec, zéro erreur, zéro test ignoré** |
| Nouveaux tests listes/WHILE | 14 méthodes, incluses dans les 606 tests |
| Historique | Compatibilité binaire ancienne version, liste vide, 10 000 valeurs exactes, zéro négatif, longue expression et rejets de données invalides |
| Application debug | Compilation et génération de l'APK réussies |
| APK des tests Android | Compilation et génération réussies |
| Tests d'interface exécutés | Non exécutés : essais sur émulateur arrêtés à la demande de Stefan ; recette sur téléphone à sa charge |
| Contrôle Git des espaces | Réussi |
| Recette physique Xiaomi | À effectuer par Stefan |

Les tests JVM couvrent les 21 nombres premiers avec COLLECT et ITERATE, les trois cas de racines réelles, les portées et leur restauration, l'immuabilité, les appels composés, les types, les branches non exécutées, la taille maximale, les budgets partagés, les dépassements de temps et l'annulation de WHILE pendant son exécution.

Les trois nouveaux scénarios Android couvrent l'ouverture de la liste complète avec préservation d'ANS/mémoires et reprise de saisie, une liste vide historique sans action de réutilisation, et un argument liste dans le test de fonction.

Preuves : [synthèse de toutes les suites JVM](docs/qualification/FUNC-Listes-While/jvm-summary.json), [tests listes/WHILE](docs/qualification/FUNC-Listes-While/PersonalListsWhileTest.xml), [tests du codec](docs/qualification/FUNC-Listes-While/HistoryStructuredDataCodecTest.xml).

### Mesures ponctuelles JVM

Compilation et évaluation incluses ; deux échauffements COLLECT à 100 éléments. Les assertions vérifient ensuite toutes les valeurs obtenues. Aucun seuil de temps n'est utilisé comme critère de réussite.

| Construction | 1 000 éléments | 10 000 éléments |
|---|---:|---:|
| COLLECT | 1,93 ms | 15,76 ms |
| WHILE et APPEND | 6,72 ms | 15,77 ms |

Ces mesures ponctuelles dépendent de l'échauffement JVM et de la charge ; elles ne prédisent pas les performances sur Xiaomi. Une première passe complète avait mesuré respectivement 15,26 et 32,74 ms à 10 000 éléments.

## FUNC05 : RAF indépendant

Le rapport FUNC04 indiquait 5 points différés et aucun démarrage de FUNC05. Ce lot absorbe la coloration livrée, les insertions et l'aide des listes/WHILE, ainsi que leurs exemples. Ils ne doivent pas être recomptés.

**RAF indépendant proposé : 3 points Fibonacci, à confirmer par le BDP**, pour structurer et compléter l'aide générale FUNC02–04, son accès contextuel et sa qualification ergonomique. Ce n'est pas une nouvelle autorisation de charge. FUNC05 complet n'est pas déclaré terminé.

## Intégration et statut

Base examinée : `61d28a5fa63362dcb86bb2fcbba8cf563b37e6c8`. Le travail est réalisé dans une copie locale du dépôt et livré sous forme de correctif Git. La connexion GitHub a refusé la création d'une branche avec HTTP 403 « Resource not accessible by integration » ; aucun changement n'a été publié sur le dépôt distant.

Le correctif doit être appliqué au dépôt Windows puis compilé avec la chaîne et la signature Android habituelles de Stefan. Les APK générés ici utilisent la signature debug de cet environnement et ne constituent pas une mise à jour signée de son installation personnelle.

**Statut : implémentation et qualification JVM terminées, compilation Android validée. GO recette utilisateur avec la réserve explicite des tests d’interface non exécutés.** La clôture fonctionnelle reste conditionnée à la recette de Stefan.
