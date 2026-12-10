# CalcStudioPro — FIN02.1 — Moteur mathématique des emprunts

## 1. Synthèse

Le moteur calcule les emprunts à échéances constantes, à capital constant et in fine. Il restitue un échéancier détaillé et une synthèse dans les deux modes d’arrondi, pour quatre périodicités et les conventions de taux annuel nominal et effectif.

## 2. Architecture et analyse préalable

FIN01 utilise `BigDecimal`, `MathContext` et la famille des résultats métier `FinanceResult`. Son convertisseur compose taux, fréquence et conventions de capitalisation propres aux intérêts. FIN02.1 reprend le type `FinancePeriodicity`, la représentation décimale et le principe de résultats structurés. Les requêtes d’emprunt sont typées, car leur échéancier et leurs unités de taux diffèrent du contrat de restitution de FIN01. La conversion des taux de FIN01 reste propre à ce module. Le résolveur d’emprunts applique directement la convention de périodes régulières et préserve les seuils décimaux nécessaires à l’arrondi bancaire.

| Fichier | Responsabilité |
| --- | --- |
| `LoanModels.kt` | Requêtes, conventions, résultats, erreurs, synthèse et lignes. |
| `LoanMath.kt` | Facteur d’annuité, conversions de taux, durée réelle, résolution du taux et contrôles numériques. |
| `LoanEngine.kt` | Validation des entrées, calcul théorique et choix du nombre d’échéances. |
| `LoanSchedule.kt` | Construction de l’échéancier, arrondis, vérifications et synthèse. |

L’entrée est `LoanEngine.calculate(terms, request)`. Les taux d’entrée et de sortie sont des nombres décimaux au sens financier, avec `0.06` pour 6 %. Un flux positif est payé par l’emprunteur et un flux négatif est reçu. Chaque ligne expose ce sens via `borrowerReceivesFlow`.

## 3. Formules

| Notation | Signification |
| --- | --- |
| C | Capital emprunté. |
| j, e | Taux annuel nominal et effectif, en ratios décimaux. |
| i, m, n | Taux effectif par période, périodes par an et nombre d’échéances. |
| A | Échéance de référence, propre au type d’amortissement. |
| B(k), I(k), P(k) | Capital restant dû, intérêts et capital remboursé à l’échéance k. |

Les paiements interviennent en fin de période, avec B(0) = C. Avec q = 1 + i et F(n) = Σ q⁻ᵏ, pour k de 1 à n, l’échéance constante vaut A = C/F(n). Pour i ≠ 0, F(n) = [1 − q⁻ⁿ]/i. Pour i = 0, F(n) = n. Le regroupement des termes de la somme géométrique par blocs évite la soustraction de valeurs proches lorsque i est petit. Le capital inverse vaut C = A × F(n). La durée théorique vaut C/A à taux nul ou −ln(1 − Ci/A)/ln(1 + i).

À capital constant, P = C/n, I(k) = B(k−1) × i et A(k) = P(k) + I(k). Les inverses depuis la première échéance sont C = A/(1/n + i), i = A/C − 1/n et n = C/(A − Ci). En in fine, A = Ci, le capital C est remboursé à la dernière période et l’échéance finale vaut C + Ci.

En précision mathématique, la récurrence B(k−1) = [B(k) + A]/q reconstruit les soldes de l’annuité à rebours. La dernière période est ancrée par q × B(n−1) = A, ou par le solde de l’annuité imposée quand la durée inverse est fractionnaire. Les lignes contrôlent le calcul des intérêts avant de solder le capital. À capital constant, le dernier remboursement du principal vaut le solde résiduel. Cette méthode préserve les identités monétaires et vérifie que l’ajustement final reste cohérent avec le modèle.

## 4. Inverses et durée

| Inconnue | Échéances constantes | Capital constant | In fine |
| --- | --- | --- | --- |
| Capital | Valeur actuelle des échéances | Première échéance, si le coefficient est déterminant | Intérêts de référence, si i ≠ 0 |
| Taux | Bissection monotone et réinjection, taux nul testé séparément | Première échéance | Intérêts de référence |
| Durée | Calcul logarithmique stable, puis ajustement | Depuis le capital périodique issu de la première échéance | Indéterminée si les données sont compatibles, sinon impossible |
| Échéance | Référence constante et dernière échéance | Première et dernière échéances | Intérêts périodiques et échéance finale |

Le facteur i est encadré par zéro et A/C du côté positif. Du côté négatif, la recherche travaille sur q dans l’intervalle ]0, 1[ pour conserver la précision près de i = −1. La bissection vérifie un résidu relatif de 10⁻⁴¹ sur le ratio de l’échéance au capital, avec un budget de 4 000 pas. La réinjection vérifie le résultat direct.

Les périodes mensuelles, trimestrielles, semestrielles et annuelles ont respectivement m = 12, 4, 2 et 1. En calcul direct, un nombre de périodes non entier est rejeté. Pour l’inverse, la valeur théorique est conservée et le nombre effectif est son plafond. Le calcul logarithmique de durée est affiné près d’un entier en unités de période. Une distance absolue au plus égale à 10⁻³⁰ période autorise le rattachement à un entier positif. Le moteur conserve A, ou le principal périodique déduit de A(1), pour les périodes ordinaires.

## 5. Taux et arrondis

- Convention nominale, i = j/m et j = mi. Convention effective, i = (1 + e)^(1/m) − 1 et e = (1 + i)^m − 1. Le moteur impose i > −1 et e > −1 pour une saisie effective. Les petits taux utilisent une graine `log1p`/`expm1`, raffinée en décimal. Près de −1, le facteur positif est conservé séparément pendant la conversion.
- Précision mathématique de 50 chiffres significatifs pour les divisions et les résolutions décimales. Les cumuls et les différences comptables sont exacts. La vérification des équations financières utilise une borne absolue égale à 10⁻³³ fois la grandeur de référence locale. La durée logarithmique utilise une approximation flottante puis un affinage décimal près d’un entier.
- Précision bancaire au centime en `HALF_UP`. Le moteur normalise indépendamment le capital d’ouverture et la quantité ordinaire issue du modèle théorique, échéance constante ou principal périodique. Il arrondit les intérêts de chaque ligne, déduit la composante restante et solde la dernière ligne. Pour un taux nominal, il arrondit directement B × j/m au centime. À proximité d’un demi-centime avec un taux effectif, il compare les facteurs annuels pour trancher le côté du seuil. Les valeurs théoriques restent disponibles dans le résultat.

## 6. Cas limites et erreurs

Les erreurs identifient le motif et, lorsque pertinent, le champ ou la première échéance concernée. Le moteur distingue le domaine du taux, les durées incompatibles, les échéances insuffisantes, une absence de solution, une indétermination, un défaut de convergence, une limite numérique et une incohérence d’arrondi.

Une annuité positive qui ne dépasse pas les intérêts initiaux ne peut pas amortir en durée finie. Pour un capital constant, un premier paiement négatif reste valide si le principal correspondant est positif. En in fine, un taux nul donne des flux intermédiaires nuls, un taux négatif donne des flux intermédiaires reçus et, pour n = 1, l’intérêt de référence n’est pas un versement intermédiaire. En banque, un arrondi qui consomme le solde avant la dernière période, empêche l’amortissement ordinaire ou modifie la première échéance imposée pour une durée inverse à capital constant renvoie une incohérence.

La limite est de **12 000 échéances**, pour borner le coût du calcul et la matérialisation des futures listes sur mobile. Aucun échéancier ne dépasse cette limite. L’enveloppe interne vérifiée pour les valeurs décimales accepte de −1 000 à +1 000 pour la grandeur `precision - scale`, avec des garde-fous sur les chiffres et l’échelle. Les scénarios extrêmes dont les arrondis de précision rendent les principaux indistinguables renvoient une limite numérique. Le contrat `BigDecimal` rend NaN et les infinis irreprésentables.

## 7. Invariants

Le moteur et les tests contrôlent le nombre et l’ordre des lignes, la continuité des soldes, l’identité échéance = principal + intérêts, la diminution du solde, les trois cumuls, le solde final et le rapprochement du total des paiements avec C + intérêts. Les lignes bancaires utilisent une échelle de deux décimales. Les tests comparent également les intérêts à B(k−1) × i et réinjectent les résultats inverses de la matrice.

## 8. Références de qualification

Les neuf références ont réussi lors de la qualification finale. Les valeurs sont issues des cas spécifiés et des formules indépendantes utilisées dans les assertions.

| Cas | Résultat de référence indépendant |
| --- | --- |
| REF01 | 12 échéances de 1 000, intérêts 0 et total 12 000. |
| REF02 | 120 échéances, taux périodique 0,005, A ≈ 1 110,205019 et intérêts ≈ 33 224,6023. |
| REF03 | Principal de 1 000 par période, première échéance 1 120, dernière 1 010, intérêts 780 et total 12 780. |
| REF04 | Intérêts périodiques 120, échéance finale 12 120, intérêts 1 440 et total 13 440. |
| REF05 | i = 0,01 et e = 0,126825030131969720661201. |
| REF06 | 3,333333… périodes théoriques, quatre échéances de 300, 300, 300 et 100. |
| REF07 | Première échéance 880, dernière 990, intérêts −780 et total 11 220. |
| REF08 | Flux intermédiaires −120, dernière échéance 11 880, intérêts −1 440 et total 10 560. |
| REF09 | Échéances 333,33, 333,33 et 333,34, solde 0,00. |

## 9. Exécutions

| Vérification Gradle | Résultat |
| --- | --- |
| JVM ciblés FIN02.1 | 19 tests réussis, dont les 9 références. |
| JVM Finances | 46 tests réussis dans 7 classes, dont 27 tests existants. |
| Suite JVM complète | 524 tests réussis dans 71 classes. Aucun échec, aucune erreur et aucun test ignoré. |
| Compilation Android | `:app:assembleDebug` réussie, APK Debug généré. |

Gradle a exécuté successivement `:app:testDebugUnitTest --tests 'com.example.calcstudiopro.finance.loan.*'`, `:app:testDebugUnitTest --tests 'com.example.calcstudiopro.finance.*'` et `:app:testDebugUnitTest`. L’exécution a utilisé une copie de travail temporaire. Les empreintes des 265 fichiers sous `app/src` étaient identiques à celles du projet. Le périmètre est un moteur JVM sans modification d’interface.

## 10. Fichiers

- Quatre fichiers de production sous `app/src/main/java/com/example/calcstudiopro/finance/loan/`, décrits dans la section Architecture.
- `app/src/test/java/com/example/calcstudiopro/finance/loan/LoanEngineTest.kt`.
- `FIN02.1-Rapport.md`.

## 11. Limitations et décisions

Les années décimales finies ne décrivent pas toujours exactement une durée exprimée en mois. Dans ce cas, le moteur accepte la durée exacte en mois ou en nombre d’échéances. Il n’applique aucune convention calendaire journalière. Les états de limite numérique sont préférés à un échéancier dont les intérêts ou le principal ne peuvent plus être vérifiés.

Aucun écart fonctionnel relevé sur les cas spécifiés et testés. Les seuils de précision, la limite de 12 000 échéances et les règles de normalisation sont les conventions techniques retenues pour FIN02.1.

## 12. Préparation de FIN02.2

L’étape de résolution produit le plan théorique avant la construction du flux. Les futurs enrichissements pourront s’appuyer sur les lignes et la synthèse typées, avec les montants comptables disponibles séparément.

## 13. État Git

Point de départ propre, sur `main` à `c4fbd3f`. Le lot comprend le moteur, ses tests, le présent rapport et le [suivi FIN02](FIN02-Suivi.md). Le numéro de version reste inchangé.

## 14. Clôture

**GO validé par Stefan le 11 décembre 2026.** Les neuf cas de référence, les tests du moteur, la non-régression Finances, la suite JVM complète et la compilation Debug sont validés. FIN02.2 attend ses spécifications.
