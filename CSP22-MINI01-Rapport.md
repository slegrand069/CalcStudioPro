# CalcStudioPro — CSP22-MINI01

## Évolutions livrées

| Point | Comportement |
| --- | --- |
| MINI01-A | FRAC reformate le résultat courant, pendant la saisie et après `=`. DEC restaure la présentation décimale. |
| MINI01-B | L’indicateur de base affiche B10, B2, B8 et B16. |
| MINI01-C | Les quatre emplacements sont de largeur stable. Hors B10, DEG/RAD, NRM/SCI et FRAC/DEC restent visibles, atténués et désactivés. Le sélecteur de base reste utilisable. |
| MINI01-D | Identité A2 intégrée en icônes adaptative, classique et monochrome. |
| Écran principal | Le titre affiché est **CalcStudioPro**. |

## Format et préférences

Le résultat dynamique et le résultat après validation partagent le même rendu. Le calculateur conserve la valeur numérique que l’écran utilisait déjà. La bascule de présentation travaille sur cette valeur, sans écrire dans l’expression. Les calculs en base non décimale gardent leur restitution habituelle.

FRAC utilise `ContinuedFractionApproximator` et `formatFraction`, avec la tolérance et les limites déjà réglables. Le format existant donne notamment `2/1` et `0/1`. Si l’approximation échoue en mode permanent, le résultat suit NRM ou SCI sans produire d’avertissement. La préférence NRM/SCI reste indépendante.

Shift + = bascule ponctuellement entre les deux représentations lorsque la fraction existe. En cas d’échec, l’action explicite conserve le diagnostic existant. Une nouvelle saisie, une validation par `=` ou un changement de présentation rend la main au format permanent. La validation et l’enregistrement dans l’historique continuent selon le fonctionnement existant.

Le réglage FRAC/DEC utilise la préférence DataStore `result_presentation`. Les valeurs déjà enregistrées sont relues. En l’absence de valeur exploitable, DEC devient le réglage par défaut. Les trois préférences restent mémorisées durant l’utilisation des autres bases.

## Identité Android

Les ressources sont dérivées du fichier définitif `CalcStudioPro-A2.png` de 655 × 655 px. Le dessin couleur conserve ses proportions, les teintes d’origine, les axes et la courbe, la grille, les symboles et le monogramme CSP. Le bord clair extérieur du PNG a été éliminé et le contour du dessin fondu dans un fond bleu nuit. Le dessin est centré sur 64 dp dans les couches adaptatives de 108 dp (432 × 432 px). La couche monochrome reprend les traits et lettres de l’A2 dans un masque alpha que le lanceur peut teinter. Pour les pixels du motif ayant un alpha d’au moins 40 sur 255, le rayon maximal mesuré est de 32,75 dp dans la zone de sécurité de 33 dp.

Les variantes classiques carrée arrondie et circulaire possèdent un fond transparent à l’extérieur du masque. Elles sont fournies de mdpi à xxxhdpi, en 48, 72, 96, 144 et 192 px. Le manifeste continue de référencer `@mipmap/ic_launcher` et `@mipmap/ic_launcher_round`. Le nom de l’application, son identifiant et sa configuration de signature sont conservés.

Quatre masques ont été simulés pour la vérification visuelle, avec des rendus en couleur et en monochrome à 152, 48 et 32 px. La courbe, les axes et le monogramme restent dans le cadre sous les masques circulaire, carré arrondi, superellipse et goutte. À 32 px, CSP reste lisible et les petits symboles deviennent plus fins. Le rendu dans le lanceur Xiaomi et la validation esthétique finale restent à vérifier sur l’appareil de Stefan.

## Fichiers du lot

| Fichier | Modification |
| --- | --- |
| `app/src/main/java/com/example/calcstudiopro/MainActivity.kt` | Présentation du résultat, barre fixe et titre. |
| `app/src/main/java/com/example/calcstudiopro/settings/ContinuedFractionSettings.kt` | Présentation DEC par défaut. |
| `app/src/test/java/com/example/calcstudiopro/FractionFormatterTest.kt` | Exemples calculés couvrant fractions, signes, entiers et zéro. |
| `app/src/test/java/com/example/calcstudiopro/settings/ContinuedFractionSettingsTest.kt` | Vérification du nouveau défaut. |
| `app/src/androidTest/java/com/example/calcstudiopro/SettingsNavigationTest.kt` | Résultat dynamique et validé, bascules successives, recréation de l’activité, Shift + = et repli SCI. |
| `app/src/androidTest/java/com/example/calcstudiopro/ProgrammerModeTest.kt` | Nouveaux libellés, positions, état désactivé et conservation des préférences en changeant de base. |
| `app/src/androidTest/java/com/example/calcstudiopro/settings/SettingsRepositoryTest.kt` | Lecture et écriture explicites d’une préférence FRAC. |
| `app/src/main/res/drawable/ic_launcher_background.xml` | Fond bleu nuit adaptatif A2. |
| `app/src/main/res/drawable-nodpi/ic_launcher_foreground.png` et `ic_launcher_monochrome.png` | Couches couleur et monochrome. Le PNG couleur remplace l’ancien premier plan vectoriel. |
| `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` et `ic_launcher_round.xml` | Déclarations adaptatives relocalisées dans le dossier qualifié Android 8+, avec couche monochrome dédiée. |
| `app/src/main/res/mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher*.png` | Dix PNG de compatibilité en remplacement des WebP précédents. |
| `CSP22-MINI01-Rapport.md` | Rapport du lot. |

## Qualification

| Vérification | Résultat |
| --- | --- |
| JVM ciblés | **56 tests réussis** dans 8 classes, exécutés avec JUnit 4.13.2 à partir des classes Debug compilées par Gradle. |
| Suite JVM complète | **505 tests réussis** dans 70 classes via `:app:testDebugUnitTest`, sans échec, erreur ni test ignoré. Le contrôle par JUnit direct a également réussi. |
| Compilation Android Debug | `:app:assembleDebug` réussie. |
| Compilation des tests instrumentés | `:app:assembleDebugAndroidTest` réussie. |
| Exécution des tests instrumentés | Aucun test lancé. Le démarrage d’un AVD temporaire x86_64 a échoué sur l’accélération matérielle dans cette session. Le Xiaomi est resté hors du périmètre de cette qualification. |
| Contrôle Git | `git diff --check` réussi. |

La reprise MINI01-D a recompilé et signé l’APK Debug avec les ressources A2 finales. AAPT2 a confirmé dans l’APK les deux références du manifeste, les deux définitions adaptatives, les trois couches et les dix PNG classiques. `apksigner verify` a validé la signature Debug. Les résultats JVM et AndroidTest ci-dessus proviennent de la qualification initiale MINI01-A à C. Cette reprise concernait uniquement les ressources d’icône et le rapport.

Gradle 9.5.0 a été lancé avec le JBR d’Android Studio sur une copie de travail temporaire. Sur un poste où le Wrapper et un émulateur de test sont opérationnels, les commandes de qualification sont les suivantes.

```powershell
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest
```

Les classes instrumentées à rejouer sur un émulateur de test sont `SettingsNavigationTest`, `ProgrammerModeTest`, `ScientificDisplayTest` et `settings.SettingsRepositoryTest` sous `com.example.calcstudiopro`. Les tests de navigation réinitialisent des préférences.

## Recette manuelle proposée

1. Confirmer le titre **CalcStudioPro** et le défaut DEC sur un profil de test neuf.
2. Saisir `1÷3+1÷4`, puis basculer FRAC/DEC avant et après `=`. Vérifier `7/12`, le retour au décimal et la conservation de l’expression.
3. En DEC, vérifier que Shift + = affiche ponctuellement la fraction. Avec FRAC actif, vérifier la bascule ponctuelle vers le décimal. Régler la limite à 4 et vérifier le repli SCI pour `10001÷8`, puis rétablir les réglages de recette.
4. Avec RAD, SCI et FRAC sélectionnés, passer par B2, B8 et B16. Vérifier la stabilité et l’atténuation des trois premiers indicateurs en thèmes clair et sombre, leur absence de réaction au toucher et leur réactivation au retour en B10.
5. Fermer puis relancer l’application avec FRAC sélectionné.
6. Installer l’APK Debug et vérifier l’icône dans le lanceur Xiaomi, sur l’écran d’accueil et dans le tiroir d’applications. Contrôler le masque Xiaomi, le rendu thématique si le lanceur le propose et la lisibilité à petite taille.

## État Git

Branche `main`, HEAD `50533da`. Les fichiers préexistants, suivis ou non suivis, ont été conservés, y compris les travaux FIN01, FIN01.1 et TECH-TEST01. Les modifications MINI01 restent dans l’arbre de travail, sans commit, push ni tag. Le numéro de version et le périmètre FIN02 sont hors des changements de ce lot.
