# F1 — Plan d'acceptation

## Parser / calcul
- `6/2(1+2)` -> 9 ; `2^3^2` -> 512 ; `-2^2` -> -4 ; `(-2)^2` -> 4.
- Multiplications implicites `2x`, `3(x+1)`, `(x+1)(x-1)`, `sin(x)cos(x)` et `ax²+bx+c`.
- Trigonométrie RAD/DEG, domaines ln/sqrt/asin, division par zéro, résultats non finis, min/max variadiques >=2, séparateur `;`.
- Point décimal collé/saisi converti en virgule sans déplacer sélection ; paramètres partagés et initialisés à 1 ; `t` non utilisable.

## Éditeur
- Sélection et insertion intelligente, Shift temporaire et annulation par deuxième appui ; Undo/Redo, AC confirmé puis Undo ; backspace et curseur ; brouillon incomplet après Retour.
- Validation erronée conserve le texte ; diagnostic et position ; validation correcte remplace seule l'expression active.
- Changement clavier Android/mathématique préserve expression et historique.

## Liste / persistance
- Six slots toujours présents, indépendants ; œil même sur slot vide ; masquer n'efface pas ; palette couleur répercutée ; couleurs identiques autorisées.
- Restauration session et brouillons après fermeture ; RAD/DEG persistant ; étude nommée non écrasée par autosauvegarde ; récupération de session précédente après ouverture d'une autre étude et redémarrage ; confirmation avant écrasement.

## Non-régression et UI
- Tests calculatrice classique et Statistiques inchangés et verts ; compilation Android ; vérification manuelle sur téléphone de la disposition K1 exacte, des six lignes et de l'absence de défilement du clavier.

**Critère de sortie** : chaque fonctionnalité implémentée est testée, compilée, vérifiée sur appareil avant passage au lot suivant.
