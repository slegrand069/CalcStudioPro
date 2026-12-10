# CalcStudioPro V2 — Fonctions — F1 : spécifications validées

Statut : règles fonctionnelles validées le 23/11/2026 ; maquettes de référence jointes. Aucun développement autorisé par ce document seul.

## Périmètre
F1 : moteur compilé indépendant de `CalculatorEngine`, éditeur, six fonctions, paramètres et études. F2 : graphes. F3 : tableaux et évaluation ponctuelle. F4 : racines, intersections, extrema, dérivées et tangentes. F5 : intégrales. F6 : curseurs interactifs des paramètres. F7 éventuel : fonctions paramétriques avec `t`.

## Moteur
- Analyse en AST compilé une fois, évalué en `Double` sans arrondis intermédiaires ; erreurs typées, contrôles de domaine, formatage séparé. Aucune nouvelle bibliothèque tierce.
- Multiplication implicite `2x`, `3(x+1)`, `(x+1)(x-1)`, `sin(x)cos(x)`, `xsin(x)` ; division et multiplication de même priorité, associativité gauche (`6/2(1+2)=9`). Puissances associatives à droite (`2^3^2=512`), moins unaire moins prioritaire que puissance (`-2^2=-4`).
- sin, cos, tan, asin, acos, atan, ln, log, exp, puissance de 10, sqrt, cbrt, puissance, racine n-ième, abs, floor, ceil, sign, min/max à au moins deux arguments. Pas de fonctions par morceaux F1.
- Décimales françaises `,` et arguments séparés par `;` ; point décimal collé/saisi converti en virgule sans perdre sélection ou curseur. RAD par défaut, choix DEG/RAD propre au module et persistant.
- `x` variable indépendante, `e` et `π` constantes ; `t` réservé et désactivé jusqu'à F7 ; autres lettres simples paramètres partagés par les six fonctions, valeur initiale `1`, insensibles à la casse. Valeurs persistées par étude.

## Écran A1
- Six emplacements fixes f₁ à f₆ visibles sans défilement sur téléphone cible, même vides ; aucun compactage ni réordonnancement.
- Ligne : vignette de couleur (palette prédéfinie), nom/expression tronquée visuellement si besoin, œil **toujours visible même pour emplacement vide**, crayon. Taper expression ou crayon ouvre éditeur.
- Masquer une fonction n'efface ni expression ni paramètres. Couleurs personnalisables, doublons permis, synchronisées entre tous les écrans.
- Ouverture du module sur liste. Boutons Graphe/Tableau visibles, fonctionnels seulement F2/F3. Pas de bouton paramètres sur A1.

## Éditeur E1 et clavier K1
- Plein écran, zone d'expression multiligne à retour visuel, défilement interne si nécessaire ; sélection, copier/coller, curseur tactile. Présentation mathématique enrichie uniquement si elle ne perturbe pas l'édition.
- K1 exactement **7 rangées × 5 colonnes**, disposition décrite dans `F1_02_Maquettes_UX.pdf`. Coins : Shift jaune haut gauche, Back orange clair haut droit, AC rouge bas gauche, Valider vert bas droit. Touches visuellement compactes, zones tactiles confortables.
- Shift temporaire : deuxième appui annule, action pertinente consomme Shift. Palette alphabétique fixe a–z, paramètres utilisés teintés ; `t` désactivé, `e` et `x` distincts. Palette avancée : abs, cbrt, floor, ceil, sign, min, max.
- Insertion `sin(` sans fermeture automatique, ou `sin(sélection)` ; `x²` insère `^2`, sélection `(sélection)^2` ; `xʸ` insère `^(`, ou `(sélection)^(` avec curseur dans l'exposant. Flèches avec répétition à l'appui long ; Undo/Redo, y compris après AC confirmé. Clavier Android alternatif, dernier mode mémorisé.
- Aucune erreur pendant la frappe. Valider compile ; en cas d'erreur, conserve texte et éditeur, message clair, position et action « Aller à l’erreur » si possible.
- Deux versions par fonction : expression validée active et brouillon autosauvegardé. Retour sans validation préserve brouillon et ancienne version active ; indicateur discret si différentes.

## Études S1
- Session globale autosauvegardée, restaurée au lancement : six expressions validées, brouillons, visibilités, couleurs, paramètres, angle.
- Études nommées : enregistrer, enregistrer sous, ouvrir, renommer, supprimer avec confirmation. Les modifications de session n'écrasent pas automatiquement une étude nommée ; indicateur discret.
- Ouvrir une autre étude avec modifications : avertir et préserver la session précédente dans un emplacement de récupération distinct, persistant après redémarrage. Confirmation avant écrasement d'une récupération existante.
- Pas d'import/export F1.

## Arbitrages
R1 : œil toujours visible ; R2 : évaluation ponctuelle reportée à F3 ; R3 : récupération persistante de session précédente.

## Non-régression
Préserver calculatrice classique et Statistiques, moteur historique et ses tests. Toute divergence entre une illustration conceptuelle ancienne et la disposition K1 décrite ici se résout en faveur de K1.
