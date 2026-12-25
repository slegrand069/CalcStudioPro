# FUNC — Recette commune listes et WHILE

Date : 25/12/2026. La qualification technique ne remplace pas la recette de Stefan sur Xiaomi.

## Exemples structurants

Créer `RACINES(a,b,c)` avec :

```text
LET(d,b^2-4*a*c,
    IF(d<0,LIST(),
        IF(d=0,LIST(-b/(2*a)),
            LIST((-b-sqrt(d))/(2*a),(-b+sqrt(d))/(2*a)))))
```

| Appel | Attendu |
|---|---|
| `RACINES(1,-3,2)` | Liste [1,2], deux éléments |
| `RACINES(1,-2,1)` | Liste [1], un élément |
| `RACINES(1,0,1)` | LIST(), zéro élément, consultation possible |

Le cas a=0 reste exclu de cet exemple, qui ne prétend pas résoudre une équation linéaire.

Créer `PREMIERS()` avec chacune de ces deux définitions et comparer les résultats :

```text
COLLECT(i,100,200,i,ISPRIME(i))
```

```text
ITERATE(i,100,200,LIST(),
    IF(SUM(j,2,FLOOR(sqrt(i)),IF(MOD(i,j)=0,1,0))=0,
        APPEND(ACC,i),ACC))
```

Attendu : **101, 103, 107, 109, 113, 127, 131, 137, 139, 149, 151, 157, 163, 167, 173, 179, 181, 191, 193, 197, 199**.

## WHILE et composition

| Définition | Attendu |
|---|---|
| `WHILE(1,ACC<100,ACC*2)` | 128 |
| `WHILE(7,FALSE,1/0)` | 7, aucun corps exécuté |
| `WHILE(LIST(),SIZE(ACC)<5,APPEND(ACC,SIZE(ACC)+1))` | [1,2,3,4,5] |
| `LET(L,LIST(1),SIZE(APPEND(L,2))+SIZE(L))` | 3, liste initiale intacte |
| `COLLECT(i,1,5,1/0,FALSE)` | Liste vide, aucune division |
| `WHILE(0,TRUE,ACC+1)` | Annulation ou erreur de budget, application réactive |

Créer `COMPTE(L)` = `SIZE(L)`. Dans le test, saisir `LIST(10,20)` pour L : résultat 2. Vérifier également `COMPTE(PREMIERS())` depuis une autre définition et un GET de sa première valeur : 21 et 101.

## Interface et persistance

1. Préparer ANS=7 et une mémoire connue. Exécuter PREMIERS() : ces valeurs restent intactes, le stockage d'une liste est indisponible.
2. Toucher le résultat : parcourir les 21 éléments, numérotés de 1 à 21. Fermer puis vérifier le résultat vide de RACINES.
3. Vérifier FRAC/DEC et changement de base indisponibles pour une liste ; un GET donnant un nombre conserve les possibilités numériques habituelles.
4. Valider le calcul, ouvrir l'historique, toucher sa liste. Modifier ensuite PREMIERS, tuer puis relancer l'application : l'ancienne entrée conserve ses 21 valeurs sans recalcul.
5. Vérifier qu'une entrée liste n'affiche pas l'action de réutilisation scalaire de l'historique. Une ancienne entrée numérique reste lisible et réutilisable.
6. Après un résultat liste validé, saisir un chiffre : un nouveau calcul commence. Rouvrir l'expression pour l'éditer et vérifier le curseur.
7. Créer une liste de 10 000 valeurs avec COLLECT ; vérifier l'accès au dernier élément et la fluidité de la consultation. Avec 10 001, obtenir une erreur sans résultat partiel.
8. Vérifier les boutons Listes et liaisons et WHILE, l'aide déroulante, la coloration en thèmes clair/sombre et la conservation exacte du texte après sauvegarde.
9. Vérifier barres système, retour Android, fermeture des dialogues et écran de test avec clavier ouvert.

## Erreurs et non-régression

GET sur liste vide, indice zéro/non entier/hors limites, élément liste/booléen, liste utilisée comme condition ou scalaire : messages explicites. Un LET local ne fuit pas dans une autre fonction. Vérifier une fonction numérique, une booléenne et une itération FUNC04 existantes. REPEAT et récursivité ne deviennent pas disponibles.
