# Recette téléphone · L1

Installer l’APK debug 1.2 / code 3 par-dessus la version 1.1 en conservant les données. Vérifier les réglages et les fonctions personnelles avant et après redémarrage.

| Action | Résultat attendu |
|---|---|
| En REAL, saisir `sqrt(-1)` | Erreur de domaine |
| Ouvrir la palette REAL, activer CPLX, saisir `sqrt(-1)` | ⅈ |
| Saisir `ⅈ^2` | −1 |
| Saisir `(2+3*ⅈ)*CONJ(2+3*ⅈ)` | 13 |
| Saisir `(2+3*ⅈ)/(2+3*ⅈ)` | 1 |
| Saisir `ln(-1)` en DEG puis RAD | πⅈ dans les deux modes |
| En DEG, saisir `ARG(ⅈ)`, puis `POLAR(2,90)` | 90 puis environ 2ⅈ |
| Saisir `CPLX(1,-0.0)` puis consulter la forme et copier | Valeur réutilisable sans arrondi |
| Saisir `sqrt(CPLX(-1,-0.0))` | −ⅈ |
| Saisir `ARG(0)`, puis `ⅈ/0` | Erreurs, ANS inchangé |
| Stocker `2+3*ⅈ`, redémarrer, rappeler en REAL | Proposition de passage en CPLX, valeur conservée |
| Tenter une base entière avec un complexe non réel | Conversion refusée |
| Créer une fonction `F(x)` définie par `WHILE(x,FALSE,ACC)`, tester avec `ⅈ` | ⅈ, zéro tour |
| Évaluer `LET(a,LIST(1,ⅈ),APPEND(a,GET(a,2)))` dans une fonction | Liste [1, ⅈ, ⅈ] |
| Évaluer `SUM(i,1,3,i*ⅈ)` dans une fonction | 6ⅈ |
| Évaluer `IF(FALSE,1/0,ⅈ)` dans une fonction | ⅈ |
| Consulter une liste historique après modification de la fonction | Anciennes valeurs conservées |
| Après validation d’une liste, saisir un chiffre | Nouvelle expression sans suffixe résiduel |
| Annuler une boucle longue | Calcul interrompu, ANS et mémoires inchangés |
| Changer de forme et de mode après validation | Valeur conservée, présentation adaptée |

Vérifier également le focus, le curseur, les thèmes clair et sombre, les barres système et la lecture des résultats de liste. Signaler toute collision de nom dans la bibliothèque personnelle.
