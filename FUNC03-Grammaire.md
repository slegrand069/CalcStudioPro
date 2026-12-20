# FUNC03 — Grammaire des définitions personnelles

Cette grammaire complète FUNC02. Elle s’applique aux définitions personnelles et au test de leur brouillon. La saisie scientifique ordinaire et les champs d’arguments du test conservent leur grammaire.

## Constructions

| Construction | Notations | Résultat |
|---|---|---|
| Constantes | `TRUE`, `FALSE` | Booléen |
| Comparaison | `=`, `==`, `≠`, `!=`, `<`, `>`, `≤`, `<=`, `≥`, `>=` | Booléen |
| Conjonction | `AND`, `&&`, `∧` | Booléen |
| Disjonction | `OR`, `||`, `∨` | Booléen |
| Négation | `NOT`, `!`, `¬` en préfixe | Booléen |
| Condition | `IF(condition, vrai, faux)` | Type de la branche choisie |
| Proximité | `APPROX(a, b, tolérance)` | Booléen |

Les mots sont sensibles à la casse et reconnus comme des identifiants complets. Le point sépare les décimales et la virgule sépare les arguments. Les commentaires commencent par `//` et se terminent en fin de ligne. Les espaces et sauts de ligne séparent les éléments.

## Priorités

De la plus forte à la plus faible, les opérations arithmétiques existantes, les comparaisons, la négation, la conjonction et la disjonction. Les parenthèses modifient cet ordre. AND et OR s’associent à gauche. Les négations préfixes s’appliquent de droite à gauche. Le point d’exclamation postfixé conserve sa fonction de factorielle.

Une chaîne comme `0<=N<10` compare les voisins de gauche à droite. Chaque opérande est évalué au plus une fois. La première comparaison fausse arrête la chaîne. AND et OR court-circuitent leur opérande droit. IF évalue sa condition puis une seule branche. Toute l’expression doit rester syntaxiquement analysable.

## Valeurs et frontières

Une valeur numérique finie est fausse si elle vaut zéro, vraie sinon. Les booléens deviennent 1 ou 0 lorsqu’une opération demande un nombre. Une comparaison numérique est stricte. APPROX exige une tolérance numérique finie, positive ou nulle et compare `abs(a-b)<=tolérance`.

Les résultats booléens restent typés dans les appels composés et s’affichent TRUE/FALSE en décimal, indépendamment de FRAC/DEC et NRM/SCI. ANS, les mémoires et les autres bases utilisent les représentations numériques existantes, avec 1 ou 0. Une valeur relue depuis ANS ou une mémoire est donc numérique. Une erreur laisse ANS inchangé.

TRUE, FALSE, AND, OR, NOT, IF et APPROX sont réservés aux nouveaux enregistrements, y compris pour les paramètres. Les données antérieures restent chargées sans modification. Une indication apparaît dans la bibliothèque en cas de conflit. Renommer la fonction ou ses paramètres permet de lever le conflit. Les mots réservés gardent leur sens dans les définitions et peuvent donc rendre ambigu un ancien identifiant.

Les références de fonctions sont recherchées dans les conditions et les deux branches. Les commentaires ne sont jamais réécrits. Une définition impossible à analyser reste signalée comme incertaine pendant la gestion des dépendances.

Les itérations et leurs budgets avancés restent prévus pour FUNC04.
