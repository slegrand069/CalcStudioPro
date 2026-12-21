# FUNC04 — Recette Xiaomi

1. En base décimale, ouvrir FUNC et créer une fonction sans paramètre pour chaque définition ci-dessous. Tester depuis l’éditeur puis enregistrer.

   | Définition | Résultat |
   |---|---:|
   | `SUM(i,1,100,i)` | 5050 |
   | `SUM(i,1,10,i^2)` | 385 |
   | `SUM(i,1,10,i,2)` | 25 |
   | `SUM(i,10,1,i,-2)` | 30 |
   | `PROD(i,1,5,i)` | 120 |
   | `ITERATE(i,1,4,10,ACC*2+i)` | 186 |
   | `SUM(i,1,3,SUM(j,1,i,j))` | 10 |
   | `SUM(i,1,3,SUM(i,1,5,i))` | 45 |
   | `SUM(i,1,3,i+SUM(i,1,2,i)+i)` | 21 |
   | `SUM(i,1,10,ISPRIME(i))` | 4 |
   | `ITERATE(i,1,10,TRUE,ACC AND i<8)` | FALSE |
   | `IF(FALSE,SUM(i,1,1000000000,i),42)` | 42 |
   | `FLOOR(-2.3)`, `CEIL(-2.3)` | -3, -2 |
   | `MOD(-7,3)`, `QUOT(-7,3)` | 2, -3 |
   | `GCD(48,18)`, `LCM(12,18)` | 6, 36 |
   | `COMB(10,3)`, `PERM(10,3)` | 120, 720 |

2. Vérifier la barre Itérations, les modèles avec pas et l’insertion d’ACC. Tester un brouillon modifié, revenir puis annuler. Vérifier la définition enregistrée.
3. Dans les paramètres, modifier et enregistrer les trois limites. Fermer puis rouvrir les paramètres. Vérifier les valeurs et rétablir les défauts.
4. Régler 2 000 000 itérations, 50 000 000 étapes et 60 secondes. Créer une fonction contenant `SUM(i,1,10000,SUM(j,1,100,i+j))`. La valider avec =. Vérifier le panneau si le calcul dépasse 500 ms et le résultat 5 051 000 000. Relancer puis annuler pendant le calcul. Vérifier que l’expression, ANS et les mémoires restent inchangés.
5. Régler 10 itérations puis calculer `SUM(i,1,100,i)`. Refaire avec 1 étape. Pour le délai, régler 1 seconde et lancer une somme imbriquée assez longue avec les deux autres budgets augmentés. Vérifier le message correspondant et l’absence de résultat partiel. Rétablir les défauts.
6. Vérifier les thèmes clair et sombre, le clavier et les barres système. Contrôler un appel FUNC02, une condition FUNC03 et un calcul scientifique ordinaire. Vérifier que SUM saisi directement est refusé.
