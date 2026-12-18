# CSP-EVO02 — Rapport de réalisation

## Synthèse

EVO-0013 ajoute les panneaux STO, RCL et CLM pour 26 mémoires possibles. EVO-0015 ajoute ANS, disponible après une validation réussie. Le clavier conserve ses neuf lignes et quatre colonnes.

## Architecture et persistance

Le modèle `CalculatorMemories` protège x, y et z. Les lettres a à w sont créées à la validation STO, sans doublon. Les listes affichent les permanentes en premier, puis les facultatives par ordre alphabétique. CLM permet les RAZ et suppressions autorisées, avec confirmation pour les actions globales.

Un espace SharedPreferences privé conserve les mémoires et ANS dans un état versionné. Les entiers sont enregistrés en `Long` et les décimaux sous forme de bits IEEE 754. Une lecture invalide bloque l’écriture pour éviter d’écraser des données existantes.

CSP-EVO01 utilisait une mémoire temporaire en session, sans stockage persistant ni format à migrer. Aucune donnée persistante antérieure de mémoire n’a été trouvée. Les préférences des autres modules restent intactes.

## Valeur interne et rappel

STO et ANS conservent le type numérique interne. RCL et ANS construisent une expression parenthésée à partir de cette valeur, sans utiliser le texte affiché. Une base incompatible refuse l’insertion et conserve la mémoire. Le moteur décimal conserve sa précision Double existante. Les fractions calculées restent donc représentées par leur valeur Double.

ANS change après une validation réussie par = ou sa fonction secondaire. La saisie, les erreurs, AC et les changements de présentation le laissent intact. Pour Q/R, Q est enregistré par défaut. Une sélection explicite de Q ou R du dernier couple validé actualise ANS.

## Interface

Les panneaux modaux remontent du bas. Ils utilisent les couleurs du thème, une liste défilante, une sélection unique et des actions accessibles en bas. Les actions de suppression sont absentes pour x, y et z. ANS figure à droite des indicateurs.

## Qualification

La suite JVM complète réussit avec 544 tests, sans échec, erreur ni omission. Les APK Debug et de tests instrumentés sont compilés. Les tests Compose couvrent les panneaux, les thèmes, la sélection Q/R, ANS et la précision de poursuite.

Les tests instrumentés n’ont pas été exécutés. Sur l’émulateur Pixel_8_Pro identifié comme QEMU, le service de paquets a renvoyé « Broken pipe (32) ». Aucune capture réelle des panneaux n’a pu être produite.

## Checklist Xiaomi

- [ ] Vérifier STO, RCL et CLM en clair et sombre, avec les barres système.
- [ ] Créer les 23 mémoires facultatives, vérifier le tri et les valeurs longues.
- [ ] Écraser, rappeler dans une expression, remettre à zéro et supprimer.
- [ ] Vérifier la protection de x, y et z et les confirmations globales.
- [ ] Redémarrer et vérifier les mémoires et ANS.
- [ ] Vérifier ANS avant la première validation, après erreur, AC et changement de base.
- [ ] Vérifier Q/R avec sélection et sans sélection, puis STO et ANS.
- [ ] Vérifier les fractions, les valeurs négatives, les grands nombres et les bases incompatibles.

## Limitations

Les captures et la recette tactile restent à réaliser. Une valeur non représentable dans la base courante doit être rappelée dans une base compatible. Les limites numériques du moteur existant sont conservées.

## Complexité et état Git

Estimation de 5 points maintenue. Le commit local CSP-EVO01 `b41eb48` est préservé. Aucun commit, push ou tag pour CSP-EVO02. Version inchangée. CSP-EVO03 et les modules hors périmètre restent intacts.

**Proposition GO pour la recette Xiaomi**, sous réserve de la qualification instrumentée et de la validation de Stefan.

APK Debug `CSP-EVO02-debug.apk`, SHA-256 `1E768D926E3431DA1191E3351A3535DBA89BE88E4D625C178761556AE156380B`.
