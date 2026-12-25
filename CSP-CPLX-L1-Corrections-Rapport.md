# CPLX L1 · Corrections de recette

La livraison reste en version Android 1.2, code 3, sur `feature/cplx-l1`.

## Corrections

- L’indicateur REAL/CPLX change directement le domaine. La touche CPLX ouvre la palette de saisie. Le résultat scalaire en domaine CPLX ouvre son détail et ses formes. Le résultat liste conserve son accès dédié.
- RCL propose des actions distinctes de rappel, RAZ et SUPPR. Les mémoires permanentes restent protégées contre la suppression. Les actions globales demandent confirmation.
- Les puissances reconnaissent les constantes, les parenthèses fermées, les appels et les valeurs rappelées.
- Le résultat dispose d’une marge de rendu pour les glyphes et le défilement.
- Le coefficient imaginaire implicite est accepté. La puissance porte sur ⅈ dans `3ⅈ^2` et sur le produit dans `(3ⅈ)^2`.
- Les constructeurs guidés insèrent deux emplacements. Shift puis point permet de franchir ou saisir le séparateur, y compris dans les appels imbriqués. Les noms qualifiés CSP restent disponibles.
- L’aide distingue construction, extraction et présentation, et explique les résidus flottants de POLAR.

## Qualification

Les tests JVM couvrent les priorités, les appels qualifiés, les angles, les règles de mémoire et les régressions FUNC. Les tests instrumentés du clavier et des mémoires ont été adaptés et compilés. Ils restent à exécuter sur appareil si souhaité.

Qualification réussie avec 617 tests JVM, zéro échec et zéro erreur. Les tâches `:app:assembleDebug`, `:app:assembleRelease` et `:app:assembleDebugAndroidTest` ont réussi.

APK corrigé · `CalcStudioPro-1.2-code3-recette-debug.apk` à la racine du dépôt.

SHA-256 APK `60718DDABC20A0B577BB8F7D6B21D314F526502482293234C26BCE1D898C2999`.

Le paquet et la version sont confirmés par aapt. Le certificat vérifié par apksigner conserve le SHA-256 `22a036d263b9c06c144511d8a9c722fced22b911c87431c569ec9b61c11fed96`, identique à la livraison précédente.

La recette physique reste à effectuer par Stefan. Aucune campagne sur émulateur n’a été lancée. L2, la fusion et la publication restent en attente.
