# FUNC — Listes et WHILE

Date : 25/12/2026. Lot unique autorisé : **15 points** (listes 13 + WHILE 2), qualification et recette communes.

Complète les grammaires FUNC02 à FUNC04. Une fonction reste une expression, sans assignation, retour explicite ni effet de bord. Aucun changement de syntaxe des fonctions existantes.

## Valeurs et primitives

Le moteur conserve nombres, booléens et listes comme valeurs distinctes. Les listes sont plates, ordonnées, avec doublons, constituées de nombres réels finis. Ni booléens ni listes comme éléments. Une liste d'un élément ne devient jamais automatiquement un nombre. Les nombres complexes ne sont pas livrés.

| Expression | Résultat et contraintes |
|---|---|
| `LIST()` | Liste vide |
| `LIST(v1,v2,...)` | Liste des nombres fournis, dans leur ordre |
| `APPEND(liste,nombre)` | Nouvelle liste ; l'ancienne reste intacte |
| `GET(liste,indice)` | Nombre à la position entière **1..SIZE(liste)** ; sinon erreur |
| `SIZE(liste)` | Nombre d'éléments, zéro pour la liste vide |
| `LET(nom,valeur,expression)` | Valeur liée une fois, résultat de l'expression finale |
| `COLLECT(i,début,fin,expression[,condition[,pas]])` | Liste des nombres produits lorsque la condition est vraie |
| `WHILE(initial,condition,expression)` | Valeur finale d'ACC, initiale si aucun tour |

Les quatre primitives de manipulation LIST/APPEND/GET/SIZE sont aussi acceptées dans les arguments du test et dans une expression de calculatrice possédant le contexte FUNC. LET, COLLECT et WHILE sont des constructions de définition, comme les itérations existantes. Aucune extension du parseur scientifique historique sans contexte FUNC.

Les opérations arithmétiques, comparaisons, conditions et primitives numériques demandent toujours un scalaire : une liste produit une erreur explicite. Les conversions booléen/nombre existantes restent inchangées hors des éléments de liste.

IF ne calcule que la branche choisie et conserve son type. ITERATE peut recevoir et retourner une liste ; son accumulateur peut changer de type, conformément à FUNC04. SUM et PROD restent numériques.

## Portées et parcours

LET évalue sa valeur une fois dans la portée extérieure. Son nom est visible uniquement dans l'expression finale, peut masquer un nom extérieur et disparaît à la sortie. Les LET imbriqués permettent plusieurs liaisons. Une fonction appelée ne reçoit pas les noms locaux de l'appelant, seulement ses arguments et ses propres paramètres ; la lecture des mémoires reste inchangée.

COLLECT reprend les bornes entières inclusives, le sens et la validation du pas de FUNC04. Les bornes et le pas sont évalués une fois, sans le nouvel indice. L'indice est visible dans l'expression et la condition. La condition facultative est évaluée **avant** l'expression à collecter. Si aucun élément ne passe, le résultat est LIST(). Pour spécifier seulement un pas : `COLLECT(i,1,9,i,TRUE,2)`.

WHILE évalue initial une fois dans la portée extérieure, puis lie ACC pour la condition et le corps. Avant chaque tour, la condition est testée. Si elle est vraie, le corps fournit le nouvel ACC. ACC est numérique ou liste ; les booléens comme accumulateur WHILE sont refusés. Aucun compteur implicite : un compteur ou un état composé peut être représenté par une liste et lu avec GET.

Dans des ITERATE/WHILE imbriqués, ACC désigne la boucle la plus proche. L'initialisation d'une boucle peut lire l'ACC extérieur. SUM, PROD et COLLECT n'introduisent pas d'ACC et peuvent lire celui de la boucle extérieure. Toutes les branches doivent être syntaxiquement analysables, même lorsqu'elles ne sont pas exécutées.

Les noms LIST, APPEND, GET, SIZE, LET, COLLECT et WHILE deviennent réservés. Les anciennes définitions conflictuelles restent conservées, avec signalement dans la bibliothèque, selon le mécanisme existant. Les noms locaux sont soumis aux mêmes exclusions de mots réservés que les indices.

## Résultats, historique et frontières

- Aperçu compact, nombre d'éléments et appui ouvrant une consultation complète, numérotée à partir de 1 et défilante. Même composant dans le test de fonction et l'historique.
- Les listes ne sont ni stockées dans ANS ni dans les mémoires. Un résultat liste laisse leurs valeurs intactes. Les commandes de stockage et de représentation incompatibles sont indisponibles ; l'extraction d'un élément produit un nombre ordinaire.
- L'historique conserve un instantané de toutes les valeurs numériques originales, sans recalcul et sans valeur scalaire réutilisable. Le codec interne passe en version 2 et relit la version 1. Le schéma Room ne change pas.
- Les outils d'études numériques disposent d'un moteur indépendant, scalaire ; aucun pont nouveau avec les fonctions personnelles, aucun tracé multiple ni conversion automatique des listes dans ce lot.
- L'aide de l'éditeur et les boutons d'insertion comprennent les nouvelles constructions. La coloration lexicale distingue commentaires, nombres, constructions, appels et noms locaux ; le texte enregistré et les positions du curseur restent identiques.

## Protections

10 000 éléments par liste. Budget conservateur **cumulé d'un million de nœuds de stockage alloués** par évaluation, partagé entre fonctions et arguments du test. Il couvre aussi les listes intermédiaires ; ce n'est pas une mesure de mémoire vive. APPEND alloue 15 nœuds d'un arbre persistant et partage les autres avec son entrée ; il ne recopie pas tous les éléments.

Budgets FUNC04 d'itérations, étapes, temps et annulation conservés. WHILE consomme une itération par corps exécuté et peut faire zéro tour. Ses conditions consomment des étapes ; un parcours sans fin atteint un budget. COLLECT consomme une itération par indice visité, même rejeté. Les appels imbriqués partagent leurs budgets. Aucune troncature silencieuse ; les erreurs ne produisent pas de liste partielle validée.

## FUNC05 : mutualisation et RAF indépendant

Le dernier rapport FUNC04 identifie FUNC05 comme **5 points différés, non démarrés**. Aucun cadrage FUNC05 autonome plus détaillé n'est présent dans ce dépôt.

Ce lot de 15 points absorbe l'aide des listes/WHILE, leurs exemples, leurs insertions et le socle de coloration réutilisable. Ces éléments ne doivent pas être refacturés dans FUNC05.

**RAF indépendant proposé : 3 points Fibonacci, à confirmer par le BDP.** Il correspond à une aide exhaustive et structurée des constructions antérieures FUNC02–04 (syntaxe et domaines des primitives mathématiques/logiques, interactions et erreurs), à l'intégration contextuelle de cette aide dans l'éditeur et à sa qualification ergonomique sur téléphone. La simple aide textuelle de ce lot et la coloration livrée ne signifient pas que FUNC05 complet est terminé.

Ce RAF est une nouvelle estimation du travail restant, pas une soustraction arithmétique validée du devis initial. Il n'ajoute aucun engagement aux 15 points autorisés. REPEAT, récursivité, complexes, matrices, listes imbriquées et traitements avancés restent hors périmètre.
