# CalcStudioPro · CPLX01 et CPLX02

## Livraison

Version Android 1.2, code 3. Branche locale `feature/cplx-l1`, créée depuis le commit audité `85ccafd2c709a7ee461a03743ec87616f21c6b31`.

Le calcul scientifique dispose d’un domaine REAL par défaut et d’un domaine CPLX mémorisé. Depuis les corrections de recette, l’indicateur change directement le domaine, la touche CPLX ouvre la palette de saisie et un appui sur le résultat scalaire ouvre les formes et le détail. Les identifiants i et I restent disponibles. Les fonctions personnelles existantes homonymes gardent la priorité. L’accès `CSP.CPLX`, et les autres primitives préfixées par `CSP.`, permettent de choisir explicitement une primitive native.

Les valeurs complexes finies sont transportées dans les expressions FUNC, les accumulateurs et les listes persistantes. Les opérations d’ordre exigent un réel. Les mémoires et ANS acceptent les scalaires complexes. Le codec mémoire version 2 relit la version 1. Le codec d’historique lit les versions 1 à 3 et conserve les composantes complexes dans la version 3. Les résultats historiques sont des instantanés.

Le moteur d’études réelles reste séparé. Le plan complexe et les solveurs relèvent de L2 et restent à réaliser après validation et publication de L1.

## Dépendance

Apache Commons Numbers Complex 1.3 est figé dans Gradle. Le domaine CSP impose des composantes finies, l’erreur pour ARG(0) et la convention 0^0 = 1. Les conventions de branche reposent sur le moteur Apache. Les fichiers LICENSE et NOTICE de la distribution figurent dans `app/src/main/assets/third-party/commons-numbers-complex-1.3`.

SHA-256 du JAR qualifié `E17A88366BAAB35EA6C926C7AC76FF6BE333E9A0E57008D1DC0A8456CF9E01E7`.

## Qualification

Les commandes de qualification sont `:app:testDebugUnitTest`, `:app:assembleDebug` et `:app:assembleRelease`. Les rapports détaillés sont disponibles dans `app/build/reports/tests/testDebugUnitTest`.

Les tests JVM couvrent le calcul complexe, les coupures, les angles, les listes et boucles, les domaines réels, la persistance et la priorité des noms existants. La suite historique réelle et FUNC est également exécutée. Aucune campagne sur émulateur n’a été lancée. Les scénarios physiques sont dans `CSP-CPLX-L1-Recette.md`.

Résultat JVM final · 616 tests, 0 échec, 0 erreur. La référence FUNC mentionnait 611 tests.

APK livré · `CalcStudioPro-1.2-code3-debug.apk` à la racine du dépôt. Android confirme le paquet `com.example.calcstudiopro`, le code 3, minSdk 29 et targetSdk 37.

SHA-256 APK `FCA61B49B7E873FBC695EC539F6179A936A0FEA762BFAD7CC878CD4EBC00553B`.

La vérification apksigner donne le même certificat SHA-256 pour cet APK et `CalcStudioPro-1.1-code2-debug.apk`, soit `22a036d263b9c06c144511d8a9c722fced22b911c87431c569ec9b61c11fed96`. La compatibilité de signature est vérifiée sur les fichiers. L’installation par mise à jour reste à vérifier sur le téléphone.

Le JAR Apache utilise des méthodes Math disponibles sur la cible Android minimale 29. Les compilations et l’analyse Android de livraison complètent les tests JVM. Le comportement sur appareil reste soumis à la recette physique.

La recette sur téléphone, la fusion et la publication restent à valider par Stefan. Aucun fichier de signature ni donnée privée n’est ajouté au dépôt.
