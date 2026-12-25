# FUNC05 — Aide et finalisation ergonomique

Base locale `0f139fc`, extension Listes + WHILE. Branche `feat/func05-finalisation`.

## Livraison

1. Une ligne de catégories défilante, avec maintien de la sélection visible, dans les deux états du clavier.
2. Aide plein écran ouverte sur la catégorie active, avec syntaxe, arguments et résultats d’exemples. Les exemples incluent les racines, les nombres premiers et Fibonacci.
3. Zone de définition extensible, police 14 sp, défilement intérieur et suivi du curseur. Les actions restent sous la barre d’outils.
4. Bouton Paramètre suivant, recherche de la virgule hors commentaire et saut des espaces suivants.
5. Coloration des parenthèses par profondeur, paire active renforcée et parenthèses isolées signalées. Aperçu sur la largeur disponible, avec retour visuel à la ligne et défilement vertical.
6. Après validation d’une liste, la nouvelle saisie remplace toute l’expression. Les insertions ANS et mémoire repartent également d’une expression vide. Retour arrière permet de reprendre volontairement l’édition de la source.
7. Le texte de définition reste inchangé par les transformations visuelles.

Le correctif de reprise de saisie relève du lot Listes + WHILE. Les aides et insertions déjà livrées sont réutilisées. Aucun changement de grammaire ni de schéma de stockage.

## RAF

Le périmètre indépendant FUNC05 est implémenté. Les 3 points évoqués étaient une estimation indicative, à consolider par le BDP sur le périmètre complet. Aucun nouveau chiffrage ni double comptage ne sont déduits de cette livraison. Le reste porte sur la recette physique et la validation de Stefan. La clôture attend cette validation.

## Qualification

Gradle Windows en mode hors ligne, JBR Android Studio. **611 tests JVM réussis**, 85 suites, zéro échec et zéro test ignoré. APK debug et APK de tests Android générés. Les tests instrumentés sont compilés sans campagne sur émulateur, conformément au brief.

La signature de `CSP-FUNC05-debug.apk` a été vérifiée avec apksigner. Son certificat SHA-256 est `22a036d263b9c06c144511d8a9c722fced22b911c87431c569ec9b61c11fed96`, identique à celui de la livraison FUNC04.

Les interactions visuelles avec le clavier et les thèmes restent à valider sur téléphone. L’inventaire automatisé de la compétence d’analyse n’a pas pu démarrer avec le lanceur Python Windows disponible. L’examen des composants concernés a été réalisé manuellement.
