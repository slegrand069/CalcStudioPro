# FUNC04 — Grammaire des fonctions personnelles

Complète [FUNC03](FUNC03-Grammaire.md). Les constructions ci-dessous sont disponibles dans les définitions et leurs brouillons. La saisie scientifique ordinaire conserve sa grammaire.

## Itérations

```text
SUM(indice,debut,fin,expression[,pas])
PROD(indice,debut,fin,expression[,pas])
ITERATE(indice,debut,fin,initial,expression[,pas])
```

Les bornes et le pas sont des entiers représentables exactement entre −9007199254740991 et 9007199254740991. Les bornes sont incluses si le pas les atteint. Le pas implicite vaut +1 ou −1 selon le sens. Un pas nul ou dirigé à l’opposé de la borne est refusé. Pour des bornes égales, tout pas non nul donne une seule itération.

Les bornes, le pas et l’initialisation sont évalués une seule fois dans la portée englobante. L’indice le plus proche masque un paramètre ou une mémoire homonyme. La portée extérieure est restaurée à la sortie. Un appel de fonction personnelle reçoit uniquement ses arguments et ses propres paramètres.

SUM commence à 0, PROD à 1. Les booléens sont convertis en 1 ou 0 pour ces deux opérations. ITERATE conserve le type du dernier résultat. ACC désigne la valeur de l’accumulateur de l’ITERATE englobant le plus proche. Un SUM ou PROD imbriqué peut lire cet ACC. Aucun état n’est enregistré.

Les branches non exécutées sont analysées syntaxiquement sans consommer d’itérations. PROD poursuit le parcours même après un produit nul.

## Primitives

| Primitives | Domaine et résultat |
|---|---|
| FLOOR, CEIL, TRUNC | Arrondi vers −∞, vers +∞, ou vers zéro |
| ROUND | Entier le plus proche, demi-entiers éloignés de zéro |
| MOD, QUOT | Reste euclidien positif ou nul et quotient, deux entiers représentables, diviseur non nul |
| GCD, LCM | Entiers représentables, résultat non négatif, zéro admis |
| ISINT | Booléen, comparaison stricte sans tolérance |
| ISPRIME | Booléen, entier représentable, faux pour les entiers inférieurs à 2 |
| COMB, PERM | Entiers représentables, 0 ≤ K ≤ N |
| ATAN2(Y,X) | Angle selon DEG/RAD, convention du moteur Kotlin pour (0,0) |

Les calculs ordinaires utilisent les Double du moteur. GCD, LCM, COMB, PERM et le test de primalité emploient des entiers intermédiaires exacts. Le résultat exposé au moteur peut être arrondi au format Double. Un résultat non fini est refusé. COMB et PERM interrompent le calcul en cas de dépassement de capacité ou de budget.

## Limites

Les budgets cumulés par évaluation sont configurables dans les paramètres. Valeurs initiales 100 000 itérations, 1 000 000 étapes et 10 secondes. Plafonds respectifs 10 000 000, 100 000 000 et 120 secondes. Les étapes comptent les nœuds exécutés et les opérations internes coûteuses. Les appels circulaires, la profondeur excessive, les sources trop longues et les dépassements produisent une erreur.

Les protections structurelles limitent l’analyse à 96 niveaux, l’évaluation des nœuds à 128 niveaux, la chaîne d’appels personnels à 32 et chaque source à 100 000 caractères. L’analyse conserve également une limite de 100 000 opérations de parcours syntaxique par évaluation.

Les identifiants SUM, PROD, ITERATE, ACC et les noms des primitives sont réservés. Les anciennes données restent conservées et les conflits sont signalés dans la bibliothèque.
