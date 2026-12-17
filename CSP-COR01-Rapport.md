# CalcStudioPro — CSP-COR01

## Dernière reprise — valeur interne et représentation

La cause était la conversion successive de la valeur vers un entier et l’effacement de la valeur lors d’un échec. La reprise conserve désormais un `Double` décimal ou un `Long` entier avec l’expression et la base d’origine. Chaque affichage est recalculé depuis cette valeur. Les erreurs mathématiques restent gérées séparément.

| Base | Limite de représentation |
| --- | --- |
| B10 | Calcul décimal en `Double`, ou entier signé conservé en `Long`. |
| B2, B8, B16 | 64 bits, entier signé de −2⁶³ à 2⁶³−1. Les négatifs utilisent le complément à deux existant. |

`30!` dépasse les 64 bits dans les trois bases entières. « Dépassement de capacité » apparaît dans chacune et B10 retrouve la valeur initiale. Pour une valeur fractionnaire dans une base entière, la partie entière est tronquée vers zéro et accompagnée de « Partie entière affichée ». FRAC/DEC et NRM/SCI restent mémorisés.

Une opération sur une représentation partielle ou hors capacité demande un retour en B10. Le moteur entier ne sait pas poursuivre une fraction sans perte. La valeur est conservée pendant cette demande. Une nouvelle saisie ou AC démarre un nouveau calcul. Pour une valeur entière représentable, la poursuite utilise la valeur numérique conservée. Une conversion vers `Double` insuffisamment précise est refusée pour la poursuite ou la mémoire.

Fichiers de reprise — `CalculatorBaseTransition.kt`, `MainActivity.kt`, `ResultFormatter.kt`, `CalculatorBaseTransitionTest.kt` et `CalculatorErgonomicsTest.kt`.

### Qualification finale

- Suite JVM complète réussie, **532 tests** dans 73 classes, sans échec, erreur ni omission.
- APK Debug et tests instrumentés compilés. Tests instrumentés non exécutés pendant cette reprise.
- APK de validation `CSP-COR01-valeur-debug.apk`, SHA-256 `F16C0C44B8C18AC15BECB5D0417BB23AFEEBAFF90434FABB06567468BFEADD03`.
- Tests de conservation pour 11!, 30!, 16÷7, −16÷7, 1÷3, zéro, valeurs signées et limites 64 bits, cycles répétés et erreurs mathématiques.
- Recette Xiaomi proposée pour la poursuite après fraction, la nouvelle saisie après dépassement et les préférences FRAC/DEC et NRM/SCI. Aucun commit, push ni tag.

---

## Reprise précédente — historique

## Reprise après première recette Xiaomi

### Affichage et Shift

La première livraison partageait la hauteur disponible à parts égales entre saisie et résultat. Le défilement automatique pouvait couper la première ligne et le résultat ou l’erreur disposait d’une hauteur insuffisante. La zone de résultat utilise maintenant sa hauteur naturelle, plafonnée et défilante. La saisie reçoit l’espace restant, avec une hauteur de ligne explicite et un défilement pour les textes longs.

Les indicateurs ont un fond visuel plus bas dans une cible tactile de 44 dp, élargie par le mécanisme tactile de Compose. Les marges verticales sont réduites, les insets de Scaffold conservés et la hauteur des touches est adaptée à l’espace disponible entre 48 et 59 dp. Les tailles de police des zones de saisie, résultat et erreur sont conservées. Les deux tailles des libellés de touches sont permutées avec Shift, à leurs positions habituelles. La taille des touches et les actions Shift restent indépendantes de cette sélection.

### Cycle des bases

Le calcul décimal utilise `Double`. La conversion vers les bases entières requiert un `Long` signé de −2⁶³ à 2⁶³−1. Les bases binaires, octales et hexadécimales utilisent également les 64 bits en complément à deux. Le retour en décimal exige une représentation exacte du `Long` en `Double`. Les valeurs fractionnaires sont refusées. `30!` dépasse la plage de `Long` et l’exception de conversion empêchait auparavant de changer de base.

La base cible est sélectionnée dans tous les cas. Si la conversion est impossible, la saisie et les résultats précédents sont effacés et un message explicite est affiché. Une nouvelle saisie et le cycle restent disponibles. Pour une conversion possible, l’expression est conservée si son évaluation dans la cible donne le même résultat. Sinon, le résultat entier converti devient la nouvelle expression. Une expression incomplète sans résultat est effacée avec un avertissement. Aucun chiffre n’est réinterprété silencieusement.

### Qualification de la reprise

- Suite JVM complète réussie, **530 tests**, 73 classes, aucun échec ni omission.
- APK Debug et APK de tests instrumentés compilés.
- Capture indisponible. L’émulateur a répondu à ADB, mais l’installation a échoué avec « Broken pipe (32) » sur le service package. Aucun contrôle visuel sur émulateur effectué.
- APK de reprise — `CSP-COR01-reprise-debug.apk`. SHA-256 `1411633CF40DCAE3BEE5D70B9AAFD334F904C451A7D44C0D25885C5BE58824FE`.
- Fichiers supplémentaires concernés par la reprise — `CalculatorBaseTransition.kt`, `CalculatorBaseTransitionTest.kt`, `CalculatorKeyPresentation.kt`, `MainActivity.kt` et `domain/ProgrammerExpressionConverter.kt`.

Git reste sur `main` à `bd9e14d`. Les fichiers de la première livraison et les pièces jointes de recette sont conservés. Les modifications de reprise restent sans commit, push ni tag.

**GO pour une nouvelle recette Xiaomi.** La validation ergonomique reste ouverte.

### Recette complémentaire Xiaomi

- [ ] ANO-0019/0020 — Saisie sur deux lignes puis trois lignes ou plus, erreur de division par zéro, fraction 127/128 et grand résultat scientifique. Vérifier le défilement et l’ancrage dans les deux thèmes.
- [ ] EVO-0014 — Vérifier l’inversion des tailles sur toutes les touches doubles, y compris =, dans les deux thèmes.
- [ ] Bases — Vérifier 11! dans les quatre bases, puis 30!, le message, la poursuite du cycle et une nouvelle saisie. Tester 1÷2 et les limites entières.

---

## Première livraison

## Analyse et corrections

| Référence | Cause | Correction |
| --- | --- | --- |
| ANO-0018 | Les touches indisponibles utilisaient des couleurs transparentes peu distinctes en thème clair. | Fond atténué opaque, texte contrasté et bordure discrète. L’état cliquable suit les restrictions de base et de Shift. |
| ANO-0019 | Les erreurs étaient limitées à deux lignes. | Zone défilante verticalement, sans limite de lignes. |
| ANO-0020 | Le résultat décimal était rogné sur une ligne sans défilement. | Taille adaptée à la largeur et défilement horizontal pour tous les formats. |
| ANO-0021 | La colonne de saisie était alignée en bas, ce qui déplaçait l’expression à chaque changement de contenu. | Deux zones de hauteur stable. La saisie reste ancrée en haut et défile vers sa fin lors des modifications. |
| EVO-0014 | L’emphase des deux libellés restait identique après activation de Shift. | Le libellé sélectionné gagne en contraste et en graisse. Les positions restent identiques. La sélection est également exposée aux services d’accessibilité. |

## Choix

Le clavier conserve ses neuf lignes et ses dimensions. Les quatre indicateurs gardent leurs emplacements. Les restrictions hors B10 et la durée de Shift sont conservées. Shift + point reste disponible pour le séparateur de pow lorsqu’il peut être inséré. Le rendu utilise les couleurs du thème existant. Les formats NRM/SCI et FRAC/DEC ainsi que les valeurs internes restent inchangés.

## Fichiers

- `MainActivity.kt` — affichage, couleurs et emphase du clavier.
- `CalculatorKeyPresentation.kt` — disponibilité des touches.
- `CalculatorKeyPresentationTest.kt` — matrice des bases et états Shift.
- `CalculatorErgonomicsTest.kt` — thèmes, bases, Shift et stabilité de l’affichage.
- `.gitignore` — exclusion du cache Kotlin local.
- `CSP-COR01-debug.apk` — APK de validation Debug.
- `CSP-COR01-Rapport.md` — présent rapport.

## Qualification

- Suite JVM complète `:app:testDebugUnitTest` réussie, 526 tests, aucun échec, aucune erreur ni omission.
- `:app:assembleDebug` et `:app:assembleDebugAndroidTest` réussis.
- Exécution instrumentée non aboutie. L’installation sur l’émulateur a échoué avec « Broken pipe (32) » après un premier échec de démarrage ADB en environnement restreint. Aucun test instrumenté exécuté.
- Les tests existants de CSP22-MINI01 restent à rejouer avec `SettingsNavigationTest`, `ProgrammerModeTest` et `ScientificDisplayTest`.

## Recette manuelle sur Xiaomi

- [ ] ANO-0018 — En clair puis en sombre, parcourir B10, B2, B8 et B16. Vérifier les touches interdites, leur lisibilité, l’absence d’action et le retour des préférences en B10.
- [ ] ANO-0019 — Déclencher une division par zéro puis une erreur de syntaxe longue si disponible. Vérifier la lecture intégrale et le défilement.
- [ ] ANO-0020 — Vérifier un entier long, une fraction, un résultat SCI et un résultat de base. Faire défiler les valeurs longues et basculer FRAC/DEC et NRM/SCI.
- [ ] ANO-0021 — Saisir une expression courte puis longue, supprimer, valider, provoquer et effacer une erreur, utiliser AC. Vérifier l’ancrage et les neuf lignes.
- [ ] EVO-0014 — Dans les deux thèmes, contrôler les libellés STO/RCL, logarithmes, trigonométrie, constantes, puissances, racines et = avant et après Shift.
- [ ] Rejouer MINI01 — Bascule ponctuelle Shift + =, préférences après relance et repli SCI lorsque la fraction dépasse les limites.

## Bilan

Complexité révisée de 5 points. Aucun moteur mathématique ni module Finances, Statistiques ou Fonctions modifié. FIN02.2 et version inchangés. Validation visuelle Xiaomi encore nécessaire.

Git initial propre, branche `main`, HEAD `bd9e14d`. Les changements du lot restent dans l’arbre de travail, sans commit, push ni tag.

État final sur `main` à `bd9e14d` — `.gitignore` et `MainActivity.kt` modifiés, rapport, APK et trois fichiers Kotlin ajoutés. `git diff --check` réussi.

SHA-256 de l’APK `D6E59834A0817007A84639352932EF97D8C9689C4D241AD6AA32F3FD1E6430A3`.

**Proposition GO pour la recette Xiaomi**, sous réserve des résultats instrumentés ci-dessus. GO définitif après validation de Stefan.
