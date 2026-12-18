# Grammaire FUNC02

Une définition contient une expression scalaire. Le texte enregistré reste intact. L’analyse se fait lors du calcul, du test ou de la recherche de références.

## Expressions

- Identifiants sensibles à la casse, de forme `[A-Za-z_][A-Za-z0-9_]*` pour les fonctions et leurs paramètres.
- Appels `NOM()`, `NOM(expression)`, `NOM(expression,expression,...)`. Le nombre d’arguments doit correspondre à la signature.
- Nombres décimaux avec point dans les définitions et les arguments. La calculatrice conserve aussi son séparateur décimal historique hors des listes d’arguments.
- Parenthèses, signes unaires, `+`, `-`, `*` ou `×`, `/` ou `÷`, puissance `^`, factorielle `!`, pourcentage `%` et pour mille `‰`. La puissance est associative à droite.
- `⊘` fournit le quotient euclidien dans un contexte scalaire. Les contraintes d’entiers représentables du moteur scientifique s’appliquent.
- Constantes `π`, `pi` et `e`. Fonctions natives disponibles `sqrt`, `ln`, `log` (base 10), `exp`, `sin`, `cos`, `tan`, `asin`, `acos`, `atan`, `pow`.
- Les fonctions trigonométriques utilisent le mode DEG/RAD courant. Les valeurs intermédiaires restent des nombres flottants du moteur scientifique.
- Les espaces et retours à la ligne séparent les éléments. `//` introduit un commentaire jusqu’à la fin de la ligne dans une définition.

## Résolution et limites

Un identifiant sans parenthèses désigne d’abord un paramètre local, puis une mémoire existante, puis une constante. Un identifiant minuscule d’une lettre absent des mémoires produit « Mémoire inconnue ». Les autres identifiants absents produisent « Variable inconnue ». Un nom suivi de parenthèses désigne une fonction.

Les appels imbriqués ont chacun leurs paramètres. Les mémoires sont accessibles en lecture seule. ANS et les commandes de modification ou de changement de mode sont exclus des définitions. Les comparaisons, conditions, affectations, boucles et itérations sont différées.

La chaîne active interdit les appels circulaires. Les garde-fous techniques limitent chaque source à 100 000 caractères, la profondeur des opérations imbriquées à 96, la chaîne à 32 fonctions et le travail à 100 000 entrées d’analyse. Ces limites peuvent se cumuler. Leur dépassement produit « Limite de calcul dépassée ».

## Références

Seuls les noms des appels reconnus par l’analyseur sont modifiés lors d’un renommage avec mise à jour. Les commentaires et les autres caractères sont préservés. Une définition impossible à analyser est signalée comme incertaine et reste inchangée. La suppression conserve les fonctions dépendantes.
