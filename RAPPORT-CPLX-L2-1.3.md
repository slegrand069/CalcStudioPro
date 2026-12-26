# CalcStudioPro — CPLX L2 — 1.3 / code 4

## Livraison

La branche `feature/cplx-l2` contient CPLX03 et CPLX04. L1 1.2/code 3 a été fusionnée sur main et publiée sous le tag v1.2 après validation de Stefan. La fusion et la publication de L2 attendent sa recette.

APK de recette `CalcStudioPro-1.3-code4-debug.apk`, signé avec la configuration Android debug habituelle du poste. La compilation release est également vérifiée. Le protocole commun figure dans `RECETTE-CPLX-L2-1.3.md`.

## Contenu

- Espace Complexes accessible par MODE, avec Plan et Résolution.
- Plan à échelle identique sur Re et Im, gestes, cadrage, sélection des doublons, points et vecteurs, séries et transformations. Les copies et résultats d’opérations sont des objets distincts.
- Imports explicites depuis la calculatrice, le test FUNC et l’historique. Courbes FUNC échantillonnées avec coupures et diagnostics aux erreurs. Une exportation des seuls points valides annonce les omissions.
- Session et scènes nommées dans un fichier JSON versionné distinct des études réelles. Écriture par remplacement atomique. Limites de 16 séries et 10 000 points par scène.
- NROOTS, UNITYROOTS et POLYROOTS partagent le moteur avec l’écran Résolution. Les coefficients sont en puissances décroissantes. Le degré maximal est 20.
- Solveur simultané de type Aberth, mise à l’échelle logarithmique, évaluation de Horner et reprises bornées. Les diagnostics accompagnent les résultats et sont conservés dans l’historique. Les multiplicités par proximité restent des estimations.
- Marge supplémentaire autour du résultat de la calculatrice pour protéger le glyphe imaginaire.

## Qualification

Les tests JVM couvrent les racines analytiques réelles et complexes, les zéros exacts, les racines répétées, le degré 20, les coefficients d’échelles différentes, les limites de budget et l’annulation. Ils couvrent également la géométrie isotrope, les doublons, les transformations, les coupures, les instantanés et la persistance.

La qualification complète utilise `:app:testDebugUnitTest`, `:app:assembleDebug`, `:app:assembleRelease` et `:app:assembleDebugAndroidTest`. La compilation des tests instrumentés ne lance aucun appareil. Les tests existants de L1 restent inclus dans la suite JVM.

Résultat final sur ce poste le 26/12/2026

- JVM, relance isolée avec `--max-workers=1` — 625 tests réussis, aucun échec. Un essai précédent, pendant les compilations simultanées, avait dépassé le délai d’un test Statistiques existant.
- Compilations debug, release et AndroidTest réussies. Aucun émulateur utilisé.
- Signature de l’APK debug vérifiée avec apksigner et identique à celle de l’APK L1 de recette.
- Certificat SHA-256 `22a036d263b9c06c144511d8a9c722fced22b911c87431c569ec9b61c11fed96`.
- APK SHA-256 `89A470375022F54EFF74FEA9EA870C95EFF43355BC9CF0DE09527BFC893748E0`, 72 773 665 octets.
- Métadonnées vérifiées avec aapt — `com.example.calcstudiopro`, versionName 1.3, versionCode 4.

## Limites de la méthode

Un faible résidu ne garantit pas la précision en position, notamment pour des racines multiples ou proches. La convergence n’est pas garantie pour tout polynôme de degré 20. Une liste FUNC n’est renvoyée qu’en cas de réussite complète. Les courbes échantillonnées ne certifient pas la continuité entre les points. Les racines de zéro sont conservées avec leur multiplicité et se superposent dans le plan.

Stefan réalise la recette sur téléphone. Aucune campagne sur émulateur n’est demandée.
