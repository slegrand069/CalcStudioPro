# FUNC03 — Recette Xiaomi

1. En base décimale, ouvrir FUNC. Créer les fonctions ci-dessous. Enregistrer chaque définition telle quelle.

   | Fonction | Définition |
   |---|---|
   | POSITIF(N) | `N>0` |
   | ABSOLU(N) | `IF(N<0,-N,N)` |
   | MAXIMUM(A,B) | `IF(A>B,A,B)` |
   | SIGNE(N) | `IF(N<0,-1,IF(N=0,0,1))` |
   | BORNE(N,A,B) | `IF(N<A,A,IF(N>B,B,N))` |
   | INTERVALLE(N,A,B) | `A<=N<=B` |
   | DIVSAFE(A,B) | `IF(B=0,0,A/B)` |
   | PRESQUE(A,B,T) | `APPROX(A,B,T)` |
   | XOR(A,B) | `(A OR B) AND NOT(A AND B)` |
   | SECURITE(N) | `N!=0 AND 1/N>2` |

2. Saisir successivement les expressions suivantes et vérifier les résultats.

   | Expression | Résultat |
   |---|---|
   | POSITIF(5), POSITIF(-5), 2*POSITIF(5) | TRUE, FALSE, 2 |
   | ABSOLU(-12), MAXIMUM(5,8) | 12, 8 |
   | SIGNE(-3), SIGNE(0), SIGNE(3) | -1, 0, 1 |
   | BORNE(15,0,10) | 10 |
   | INTERVALLE(5,0,10), INTERVALLE(15,0,10) | TRUE, FALSE |
   | DIVSAFE(10,0), DIVSAFE(10,2) | 0, 5 |
   | PRESQUE(0.1+0.2,0.3,0.000001) | TRUE |
   | XOR(1,0), XOR(1,1), SECURITE(0) | TRUE, FALSE, FALSE |

3. Dans un brouillon testé, vérifier les équivalences AND/&&/∧, OR/||/∨ et NOT/!/¬. Vérifier `TRUE OR FALSE AND FALSE`, `(TRUE OR FALSE) AND FALSE` et `5!`. Attendre TRUE, FALSE et 120.
4. Tester `IF(TRUE,42,1/0)`, puis `IF(FALSE,42,1/0)`. Vérifier 42 puis l’erreur de division. Vérifier aussi `3<2<1/0` donne FALSE.
5. Modifier POSITIF sans enregistrer et tester le brouillon. Revenir à l’éditeur puis annuler. Vérifier la définition enregistrée, ANS et les mémoires.
6. Vérifier la barre Logique et l’insertion de IF et APPROX. Vérifier les résultats booléens avec FRAC/DEC et NRM/SCI, puis l’utilisation numérique dans `2*POSITIF(5)`. Valider TRUE avec = et vérifier ANS et une mémoire à 1.
7. Vérifier les thèmes clair et sombre, le clavier ouvert, l’accès aux actions et les barres système. Vérifier que FUNC reste indisponible hors base décimale et que les calculs scientifiques ordinaires fonctionnent.
