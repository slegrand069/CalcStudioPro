# CSP-EVO01 — Rapport de réalisation

## 1. Synthèse

Les quatre évolutions du clavier sont intégrées. L’arbitrage A2 révisé autorise la poursuite immédiate avec le quotient par défaut. Le reste reste sélectionnable.

## 2. Qualification des évolutions

| Référence | Réalisation |
| --- | --- |
| EVO-0009 | Shift + × appelle la factorielle existante, avec ses validations. |
| EVO-0010 | Shift + ÷ insère ⊘. Un résultat final euclidien affiche Q et R séparément. |
| EVO-0011 | FUNC occupe l’ancienne touche x!, en turquoise atténué et sans action. |
| EVO-0012 | Shift + % insère ‰, avec le contexte relatif du pourcentage existant. |

## 3. Architecture du résultat

`EuclideanResult` conserve Q et R sous forme de deux `Long`. `resolve()` fournit Q par défaut et accepte un composant explicite. Les évaluations exposent la valeur scalaire et, lorsque l’opération finale est euclidienne, le couple. La sélection transforme la valeur interne en expression de continuation.

La mémoire existante reçoit le scalaire résolu. Après sélection de R, elle reçoit R. Le même contrat de résolution pourra servir à ANS. Aucune nouvelle fonction mémoire ni ANS n’est implémentée.

## 4. Conventions mathématiques

La division satisfait a = b × Q + R et 0 ≤ R < |b|. Le diviseur nul, les opérandes non entiers et les dépassements sont refusés. Les calculs intermédiaires de la division utilisent `BigInteger`. En B10, les opérandes restent dans la plage entière sûre de Double, de −(2⁵³−1) à 2⁵³−1. La précision des expressions décimales reste celle du moteur existant.

Le pour mille vaut x/1 000. Une addition ou soustraction dont le terme droit se termine par ‰ applique une variation relative, comme pour %. Les règles de % restent inchangées.

## 5. Intégration

⊘ est un opérateur distinct de ÷. Sa priorité est celle de × et ÷, avec associativité à gauche. Dans une expression composée, le moteur résout chaque opération euclidienne en quotient. Les parenthèses et les fonctions utilisent cette même règle. Un couple est affiché lorsque l’opération euclidienne constitue le résultat final, y compris entre parenthèses.

Les moteurs décimal et entier appliquent la même résolution. Les bases B2, B8 et B16 conservent les conventions d’entiers signés existantes. Le changement de base et les formats NRM, SCI et FRAC préservent les valeurs internes. Après validation, poursuivre ou mémoriser utilise Q, sauf sélection explicite de R.

## 6. Tests

La suite JVM complète réussit avec 539 tests, sans échec, erreur ni omission. Les cas A2, les signes, les erreurs, les bases et la résolution scalaire sont couverts. Les APK Debug et de tests instrumentés sont compilés. Des tests Compose couvrent la poursuite par 1/x et la mémorisation avec et sans sélection.

## 7. Fichiers

- `MainActivity.kt` — poursuite, sélection et affichage.
- `domain/CalculatorEngine.kt` et `domain/ProgrammerCalculatorEngine.kt` — évaluation de ⊘ dans les expressions.
- `domain/EuclideanDivision.kt` — calcul et résolution centralisée.
- `CspEvo01Test.kt` et `CspEvo01KeyboardTest.kt` — non-régression.
- `CSP-EVO01-Rapport.md` et `CSP-EVO01-debug.apk` — livrables.

## 8. Réserves

Les tests instrumentés restent à exécuter. Le précédent contrôle du service de paquets de l’émulateur avait renvoyé « Broken pipe (32) ». La recette tactile finale reste à valider sur Xiaomi. Les couples ne sont pas persistés dans l’historique.

## 9. Checklist Xiaomi

- [ ] Vérifier 6 ⊘ 4 et −17 ⊘ 5, avec Q et R affichés.
- [ ] Vérifier 1 ÷ (6 ⊘ 4), (17 ⊘ 5) + 10 et (17 ⊘ 5) × (11 ⊘ 3).
- [ ] Vérifier l’erreur de division par zéro pour 1 ÷ (3 ⊘ 5).
- [ ] Vérifier 1/x après 6 ⊘ 4, puis après sélection de R.
- [ ] Mémoriser sans sélection puis avec R, rappeler chaque valeur.
- [ ] Vérifier les bases, les formats, Shift et FUNC dans les deux thèmes.

## 10. Complexité

Estimation de 3 points maintenue. A2 ajoute la gestion de priorité et la résolution scalaire dans les deux moteurs.

## 11. État Git

Branche `main`, HEAD initial `2aa0b45`. Les modifications locales préexistantes de CSP-EVO01 sont conservées et complétées. Aucun commit, push ou tag. Version inchangée.

## 12. Proposition

**GO pour la recette finale de Stefan**. CSP-EVO02 reste hors périmètre.

APK Debug, SHA-256 `EA0FFF6D93151D853AC69D895EB8B18CC98D83E371020647B67BBD4FF8F78F3F`.
