# CSP-EVO03 — Rapport de réalisation

## Synthèse

EVO-0016 ajoute le curseur tactile, les flèches à appui court ou prolongé et l’édition à la position courante. La barre conserve sa hauteur et les neuf lignes du clavier restent en place.

Après recette, l’opacité du curseur a été fixée à 25 %. La lecture des mémoires accepte les lignes blanches anciennes et réenregistre le format sans saut de ligne final après une lecture réussie.

## Architecture

`ExpressionCursor` centralise les positions autorisées, les déplacements, l’insertion et la suppression. Les chiffres sont éditables individuellement. Les noms de fonctions avec leur parenthèse ouvrante et les opérateurs écrits en lettres constituent des unités indivisibles. Les parenthèses fermantes restent éditables séparément.

Le texte interne est aussi le texte affiché, avec les mêmes offsets. Le toucher utilise la disposition réelle du texte Compose pour obtenir un offset, puis l’ajuste à une frontière syntaxique. Les préfixes de base affichés lors d’une conversion sont exclus de ce calcul. Le curseur est dessiné sans champ de saisie Android.

## Insertion et suppression

Les règles existantes du clavier s’appliquent au préfixe situé avant le curseur. Le suffixe est conservé. RCL et ANS insèrent une valeur interne parenthésée avec multiplication explicite aux frontières nécessaires. Backspace retire l’unité précédente. AC ramène le curseur au début et conserve les mémoires et ANS.

Après validation, la poursuite habituelle reste disponible. Un déplacement explicite reprend l’édition de l’expression sans valider le calcul. ANS reste inchangé pendant cette édition.

## Expressions longues

Le texte conserve sa taille. Le défilement vertical suit la ligne du curseur à partir des mesures de disposition. Le résultat et les erreurs conservent leur zone de défilement. Les flèches permettent d’atteindre les deux extrémités.

## Qualification

La suite JVM complète réussit avec 548 tests, sans échec, erreur ni omission. Les APK Debug et de tests instrumentés sont compilés. Des tests Compose couvrent les flèches, le toucher multiligne, la reprise après validation, les fonctions et ANS.

Le service de paquets de l’émulateur Pixel_8_Pro identifié comme QEMU a renvoyé « Broken pipe (32) ». Les tests instrumentés n’ont pas été exécutés. Aucune capture réelle n’a été produite. Aucun test n’a été lancé sur le téléphone physique.

## Fichiers

- `MainActivity.kt` — barre, curseur tactile, défilement et intégration du clavier.
- `ExpressionCursor.kt` — opérations sur les positions et unités syntaxiques.
- `ExpressionCursorTest.kt` — cas de recette et invariants.
- `ExpressionCursorUiTest.kt` — interactions Compose.
- `CalculatorMemories.kt` et ses tests — correction de lecture des préférences et de la validation ANS.
- `CSP-EVO03-Rapport.md` — présent rapport.

## Checklist Xiaomi

- [ ] Vérifier le toucher sur chaque ligne et les appuis courts et prolongés.
- [ ] Rejouer les sept exemples de recette et vérifier la suppression au début.
- [ ] Modifier une fonction, des parenthèses imbriquées et un exposant.
- [ ] Corriger une division par zéro sans perdre le suffixe.
- [ ] Insérer une mémoire négative et ANS au milieu d’une expression.
- [ ] Reprendre après = et vérifier qu’ANS ne change qu’après validation.
- [ ] Vérifier Q/R, les bases et les formats dans les deux thèmes.
- [ ] Vérifier les expressions longues, le défilement et les barres système.

## Limitations

La recette tactile et visuelle a été validée par Stefan. Une expression dont la conversion de base serait imprécise reste protégée et demande une base compatible. La sélection de texte et le clavier système restent hors périmètre.

## Complexité et état Git

Estimation de 5 points maintenue. Les commits `b41eb48` et `4b2341c` sont conservés. Version inchangée. Validation de Stefan acquise.

**GO validé pour CSP-EVO03.**

APK Debug final `CSP-EVO03-curseur-25pct-debug.apk`, SHA-256 `6A0E26CEFC7800ED73502D89B28FF3E968BC134954C30247EC769C5AE4C5FD2A`.
