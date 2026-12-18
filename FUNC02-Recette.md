# FUNC02 — Recette Xiaomi

Préparer une bibliothèque de travail sauvegardée par export. Utiliser la base décimale sauf indication contraire.

1. Créer `GOLDEN()` avec `(1+sqrt(5))/2`, puis calculer `GOLDEN()` et vérifier environ 1.61803398875.
2. Créer `TTC(HT,TVA)` avec `HT*(1+TVA/100)`. Vérifier `TTC(100,20.6)` = 120.6 et `2*TTC(100,20.6)` = 241.2.
3. Créer `TOTAL(HT,TVA,Q)` avec `Q*TTC(HT,TVA)`. Vérifier `TOTAL(100,20.6,2)` = 241.2 et `TTC(TTC(100,10),20)` = 132.
4. Créer `DISTANCE(X1,Y1,X2,Y2)` avec `sqrt((X2-X1)^2+(Y2-Y1)^2)`. Vérifier `DISTANCE(0,0,3,4)` = 5 et `TTC(50+50,20.6)` = 120.6.
5. Avec la mémoire x = 10, créer `DOUBLE(x)` avec `2*x` et `AJOUT(N)` avec `N+x`. Vérifier respectivement 6 et 13 pour l’argument 3.
6. Créer `TRIGO(A)` avec `sin(A)`. Vérifier 0.5 pour 30 en DEG et 1 pour π/2 en RAD. Créer `INVERSE(N)` avec `1/N` et vérifier l’erreur pour zéro.
7. Depuis FUNC, insérer une fonction de zéro, un, deux puis quatre paramètres. Insérer au milieu d’une expression et dans un argument. Vérifier la position du curseur, la navigation et la suppression du squelette.
8. Vérifier la signature dans la ligne de statut, y compris dans un appel imbriqué. Valider un appel d’arité incorrecte et vérifier la priorité de l’erreur.
9. Modifier TTC sans enregistrer. Tester avec des arguments exprimés sous forme de calculs, puis corriger une définition invalide. Vérifier que la bibliothèque, ANS et les mémoires restent inchangés. Annuler la modification.
10. Renommer TTC avec mise à jour des références, puis renommer sans mise à jour. Vérifier les définitions et commentaires. Supprimer une fonction utilisée après consultation des dépendantes, puis vérifier l’erreur de l’appel restant.
11. Enregistrer une définition multiligne avec commentaires. Vérifier sa fidélité dans l’aperçu. Tester un cycle direct et un cycle indirect.
12. Vérifier les thèmes clair et sombre, le clavier Android et les boutons de l’éditeur. Vérifier que FUNC est désactivé hors B10.
13. Vérifier les calculs scientifiques ordinaires, le curseur, ANS après succès puis échec, et les panneaux STO, RCL et CLM.
