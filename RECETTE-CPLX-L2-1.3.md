# Recette commune Plan + Résolution — 1.3 / code 4

Installer l’APK signé de recette sur le téléphone. Conserver les données existantes lors de la mise à jour. Pour chaque essai, relever le résultat observé et le statut.

## Plan

1. Ouvrir MODE → Complexes → Plan. Vérifier les axes Re/Im, l’origine, la grille et les graduations. Ajouter les points (1,0), (0,1), puis (1,0) une seconde fois. Sélectionner les deux points superposés successivement. Vérifier les indices distincts.
2. Créer un point polaire de module 2 et angle 90° en DEG. Attendre environ 2ⅈ. Vérifier module, argument et superposition du cercle et du vecteur. Pour zéro, l’argument est indéfini.
3. Pincer et déplacer le fond, cadrer puis tourner le téléphone. Un cercle doit rester circulaire. Déplacer un point manuel sélectionné. Modifier ses coordonnées.
4. Transformer une série par translation, multiplication puis conjugaison. La source reste présente. Sur un point (1,2), ajouter (3,-1) donne (4,1), multiplier par ⅈ donne (-2,1), diviser par zéro produit une erreur.
5. Depuis la calculatrice, envoyer 2+3ⅈ et une liste à plusieurs éléments au plan. Vérifier l’ordre et les doublons. Sur un import, créer une copie manuelle avant modification. Répéter depuis le test FUNC et l’historique.
6. Définir une fonction personnelle F(t)=1/t. Tracer de -1 à 1 avec 3 points. Le point central est en erreur, sans segment traversant la coupure. Vérifier le diagnostic et l’export explicite des deux valeurs valides avec une omission annoncée.
7. Modifier F sans actualiser la courbe. L’ancien tracé reste identique. Actualiser explicitement et vérifier le nouveau tracé. Enregistrer une scène nommée, quitter puis rouvrir l’application et la scène. Vérifier vue, visibilité, couleurs et objets.
8. Vérifier le refus d’un dépassement de 16 séries ou 10 000 points. Une liste importée ne doit jamais être tronquée silencieusement.

## Résolution

1. Résoudre les coefficients [1,0,1]. Attendre ±ⅈ, deux racines et de faibles résidus.
2. Résoudre [1,-3,CPLX(3,1)]. Attendre 1+ⅈ et 2−ⅈ. Vérifier les diagnostics et envoyer les solutions au plan.
3. Résoudre [1,-3,3,-1]. Attendre trois candidats proches de 1 et une multiplicité estimée avec avertissement. Vérifier que les trois points restent sélectionnables.
4. Résoudre [1,-2,0,0]. Attendre 0 deux fois et 2. Vérifier la multiplicité exacte du facteur nul. Une constante non nulle donne une liste vide, un polynôme nul signale une infinité de solutions.
5. Essayer UNITYROOTS(4) et NROOTS(0,3) en CPLX. Attendre respectivement 1, ⅈ, -1, -ⅈ dans cet ordre, puis trois zéros superposés. Vérifier aussi les mêmes primitives dans FUNC.
6. Vérifier l’historique d’une résolution et ses diagnostics. Ouvrir le plan sans recalcul. Une entrée invalide, un dépassement ou une annulation doit laisser ANS et les mémoires inchangés.

## Non-régression L1

Vérifier x² après π, e et ⅈ, 3ⅈ^2 = -3 et (3ⅈ)^2 = -9. En DEG, ARG(ⅈ)=90 et POLAR(2,90) ≈ 2ⅈ. Vérifier CPLX(2,3), les appels imbriqués, WHILE(x,FALSE,ACC) avec x=ⅈ, ANS, STO/RCL, RAZ/SUPPR et l’historique. Contrôler le glyphe ⅈ en NRM/SCI dans les deux thèmes.

Les résidus faibles ne garantissent pas la précision en position des racines mal conditionnées. Un échantillonnage fini ne détecte pas toutes les singularités.
