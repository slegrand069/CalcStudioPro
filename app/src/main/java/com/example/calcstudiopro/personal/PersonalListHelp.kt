package com.example.calcstudiopro.personal

internal val PERSONAL_LIST_HELP = """
Une fonction = une expression = un résultat. Le point sépare les décimales, la virgule sépare les arguments. Les noms sont sensibles à la casse. // introduit un commentaire.

LIST() : liste vide.
LIST(3,1,3) : conserve l’ordre et les doublons.
APPEND(liste,nombre) : nouvelle liste, sans modifier l’ancienne.
GET(liste,indice) : élément à la position 1..SIZE(liste). Un indice non entier ou hors limites est une erreur.
SIZE(liste) : nombre d’éléments.

Les listes contiennent uniquement des nombres réels finis. Ni listes imbriquées ni booléens comme éléments. Une liste d’un élément reste une liste. Les opérations numériques et les conditions refusent une liste : utilisez GET ou SIZE.

LET(nom,valeur,expression) : valeur évaluée une fois ; liaison locale immuable visible uniquement dans l’expression finale. Un nom intérieur masque le nom extérieur. Les fonctions appelées ne voient que leurs propres arguments. Imbriquez LET pour plusieurs liaisons.

IF(condition,vrai,faux) : seule la branche choisie est évaluée ; elle peut retourner une liste.
ITERATE(i,début,fin,initial,expression[,pas]) : ACC est l’accumulateur courant, numérique, booléen ou liste. La valeur de l’expression devient le prochain ACC, puis le résultat final.

COLLECT(i,début,fin,expression[,condition[,pas]]) : collecte les nombres produits. La condition est testée avant l’expression. Les bornes sont inclusives ; le pas implicite suit leur sens. Pour préciser le pas sans filtrer, utilisez TRUE comme condition.

WHILE(initial,condition,expression) : initialise ACC une seule fois, puis teste la condition avant chaque tour. ACC peut être un nombre ou une liste. Si la condition est fausse au départ, le résultat est la valeur initiale. À chaque tour l’expression fournit le nouvel ACC. Dans des boucles imbriquées, ACC désigne la boucle ITERATE ou WHILE la plus proche ; l’initialisation peut lire l’ACC extérieur.

Exemples
COLLECT(i,100,200,i,ISPRIME(i))
→ les 21 nombres premiers entre 100 et 200.

LET(d,b^2-4*a*c,IF(d<0,LIST(),IF(d=0,LIST(-b/(2*a)),LIST((-b-sqrt(d))/(2*a),(-b+sqrt(d))/(2*a)))))
→ les racines réelles, pour a différent de zéro.

WHILE(1,ACC<100,ACC*2)
→ 128.

WHILE(LIST(),SIZE(ACC)<5,APPEND(ACC,SIZE(ACC)+1))
→ [1,2,3,4,5].

Touchez un résultat liste pour consulter toutes les valeurs numérotées. L’historique conserve le résultat complet sans recalcul. Les listes ne sont pas utilisables dans ANS, les mémoires ou les autres bases. Une valeur extraite par GET reste un nombre utilisable normalement.

Limites : 10 000 éléments par liste et protection mémoire des calculs intermédiaires ; budgets de temps, d’étapes et d’itérations configurables. Un dépassement produit une erreur, jamais une liste tronquée. Le calcul peut être annulé. Une condition WHILE qui reste vraie finit par atteindre un budget.
""".trimIndent()
