# CalcStudioPro — TECH-TEST01

## Conclusion

Deux incidents distincts ont été observés. Dans la session Windows utilisée par Codex, la connexion TCP locale est refusée par le système. Cette restriction bloque le daemon Gradle, ses processus de tests JVM et ADB. Sur le PowerShell Windows de Stefan, le Xiaomi a déjà reçu et démarré une instrumentation. Le test de formulaire a ensuite été interrompu sans résultat exploitable. Sa cause exacte reste à isoler sur l’appareil.

## A. Environnement qualifié

| Point | Constat |
|---|---|
| PowerShell et Java | `JAVA_HOME` et les entrées Java/Android du `PATH` n’étaient pas présents dans le processus Codex. La configuration utilisateur contient le JBR d’Android Studio et son répertoire `bin`. Java est exécutable quand le chemin est défini pour le processus. |
| Versions | JBR 25.0.2, Gradle 9.5.0, AGP 9.3.3, `compileSdk`/`targetSdk` 37. Le Wrapper a confirmé le JBR comme JVM du lanceur. |
| Compatibilité | AGP 9.3 demande Gradle 9.5.0 et un JDK 17 au minimum. Gradle accepte Java 25 à partir de 9.1. Le build observé fonctionne avec ces versions. [Android Developers](https://developer.android.com/build/releases/agp-9-3-0-release-notes) · [Gradle](https://docs.gradle.org/current/userguide/compatibility.html) |
| Android SDK | `ANDROID_HOME` et `ANDROID_SDK_ROOT` absents du processus. `local.properties` indique le SDK Windows. `platform-tools\adb.exe version` identifie ADB 1.0.41, Platform Tools 37.0.1. |
| Communication locale | Un `TcpListener` a pu écouter sur `127.0.0.1`. Une connexion IPv4 au même port depuis le même processus a échoué avec Winsock `10013 / AccessDenied`. |
| ADB et USB | `adb devices -l` et `adb shell pm list instrumentation` échouent avant d’atteindre le périphérique. En premier plan, ADB rapporte le défaut de création du `fdevent interrupt socketpair`. Les fichiers produits par l’essai sur le poste de Stefan attestent que l’exécution instrumentée a démarré sur le Xiaomi sous Android 15. |

Le JBR utilisateur règle la résolution de Java dans un nouveau PowerShell utilisateur. Dans la session Codex, l’ajout de ce même JBR au processus a laissé le refus du socket intact. Le test local de réseau exclut une explication propre au téléphone, à Compose ou au JDK pour le refus Gradle. Le mécanisme Windows précis qui applique le refus n’a pas été modifié. Cette session ne propose pas d’autorisation de commande hors sandbox.

## B. Tests JVM

1. Avec le JBR injecté dans la session, le Wrapper a échoué sur le verrou `.zip.lck` du répertoire Gradle utilisateur, que le processus ne peut pas écrire.
2. Avec une copie du Wrapper dans un répertoire temporaire accessible, `gradlew --version` a réussi. Le daemon Gradle a ensuite écouté sur 127.0.0.1 et le client a reçu `Permission denied: getsockopt`.
3. Le même build a été lancé avec le lanceur Gradle dans le processus courant, sur une copie de travail et avec le cache temporaire déjà utilisé par FIN01. La tâche normale `:app:testDebugUnitTest` s’est lancée et a compilé ses classes. Les processus enfants ont échoué sur les connexions à 127.0.0.1 avec `Permission denied: getsockopt`, puis Gradle a marqué la tâche en échec.
4. Les mêmes classes Debug ont été exécutées en contrôle par JUnit 4.13.2 avec le chemin de classes Gradle. Résultat de contrôle : **495 tests réussis**. L’exécution via le processus de tests Gradle reste bloquée dans cet environnement.

## C. Diagnostic du Xiaomi

La sortie Gradle de Stefan, sous `app/build/outputs/androidTest-results/connected/debug`, contient un événement `TestRunner: started` pour `FinanceFormTest` à 18 h 20 min 51 s. Le processus a enregistré la ressource d’inactivité Espresso, puis a été tué à la fin de la tentative. Après **73,831 s**, UTP a classé le résultat `TEST_INTERRUPTED` avec l’erreur d’infrastructure 4003. Le XML indique zéro échec d’assertion tout en enregistrant une annulation dans `system-err`. Ce test a commencé et son résultat est indéterminé.

Le runner, l’installation et la sélection de la méthode ont donc fonctionné lors de cette tentative. Les accès réflexifs Espresso au `MessageQueue` étaient signalés comme autorisés. Le journal disponible ne contient ni exception fatale Java ni verdict d’assertion pour ce processus. L’initialisation de l’activité, `setContent`, la synchronisation Espresso/Compose et le nettoyage du runner restent à départager. Le blocage signalé sur `FinanceNavigationTest` n’a pas de trace équivalente dans les résultats locaux disponibles.

La configuration utilise `AndroidJUnitRunner`, le manifeste de test cible `com.example.calcstudiopro`, et le manifeste Debug déclare l’hôte `androidx.activity.ComponentActivity` livré par `ui-test-manifest`. `FinanceFormTest` et `FunctionStudyScreenTest` utilisent `createComposeRule`. `FinanceNavigationTest` lance `MainActivity` via `createAndroidComposeRule`. Un appel à la sémantique ou à `setContent` peut attendre l’inactivité de l’interface. Le délai qui entoure une boucle de sondage ne borne pas nécessairement le travail effectué dans son prédicat.

## D. Corrections et sondes TECH-TEST01

- `InstrumentationSmokeTest.kt` vérifie le runner sans interface puis, dans une méthode indépendante, l’état `RESUMED` d’une `ComponentActivity` vide.
- `ComposeSmokeTest.kt` monte un bouton et vérifie sa mise à jour après un clic. Les étapes utiles sont enregistrées sous `CalcTestStep` pour distinguer l’entrée dans le corps du test, le montage et l’interaction.
- `FinanceFormTest.kt` initialise les données de la fixture avant la composition, évitant une écriture dans le flux au montage de la fixture, et journalise ses étapes. Les assertions sont conservées.
- `FinanceNavigationTest.kt` vérifie la navigation Historique avec le titre et MODE. La vérification d’un historique vide dépendait de l’état réel du téléphone et utilisait une recherche de sémantique dans une attente. Le test de retour en session conserve les vérifications du mécanisme et de l’inconnue. La recherche d’un écran éventuellement restauré récupère désormais la liste de nœuds, ce qui laisse remonter les vrais échecs de synchronisation.
- `FunctionStudyScreenTest.kt` construit ses fixtures de session avant le montage. Les vérifications de limites d’écran, de copie et de collage utilisent des assertions JUnit explicites.
- `tools/Invoke-AndroidTestDiagnostics.ps1` exécute les six étapes sur des APK déjà installés, via ADB direct et avec une durée bornée par étape. Il capture le résultat brut, les messages d’erreur et Logcat filtré pendant chaque tentative. Un délai dépassé interrompt la progression et tente de récupérer l’état de l’instrumentation. Le script détecte le runner installé, distingue succès et verdict incomplet, et accepte un runner et des sélecteurs personnalisés. Sa syntaxe et la remontée de l’erreur ADB ont été vérifiées dans cette session. Le parcours connecté reste à qualifier.

Les changements TECH-TEST01 concernent les tests, le script et le rapport. Le code fonctionnel FIN01, la configuration de l’application et son numéro de version sont préservés.

## E. Qualification

| Qualification | Résultat |
|---|---|
| `gradlew :app:testDebugUnitTest` | Échec d’infrastructure avant exécution des cas, puis reproduction au niveau du processus de tests Gradle. |
| Contrôle JVM direct JUnit | **495 réussis**. |
| `:app:assembleDebug` | Réussi, assemblage Debug à jour sur la copie qualifiée. |
| `:app:assembleDebugAndroidTest` | Réussi avec les sondes TECH-TEST01 et les tests modifiés. Les signatures des deux APK ont été vérifiées et concordent. |
| Tentative Xiaomi antérieure `FinanceFormTest` | Démarré et interrompu, verdict inconnu. |
| Sondes, `FinanceFormTest`, `FinanceNavigationTest`, `FunctionStudyScreenTest` après corrections | Compilés et assemblés. Exécution bloquée avant la détection du téléphone depuis Codex. |
| Autres tests Android | Non exécutés. La suite complète comprend des tests qui réinitialisent des réglages et un test de navigation qui efface l’historique existant. Réserver cette suite à un appareil ou un émulateur dont les données sont jetables. |

## Reproduction et suite

Depuis un **PowerShell Windows utilisateur nouvellement ouvert**, à la racine du dépôt, ces commandes qualifient le Wrapper et préparent les APK.

```powershell
Get-Command java
java -version
.\gradlew.bat --version
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
```

Avec le Xiaomi autorisé, installer les APK du même build en conservant les données. Si l’installation refuse la signature de l’application installée, arrêter à ce point. Le script se limite au runner déjà installé et écrit ses résultats dans un répertoire temporaire.

```powershell
$adb = Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe'
& $adb devices -l
& $adb install -r -t app\build\outputs\apk\debug\app-debug.apk
if ($LASTEXITCODE -eq 0) {
    & $adb install -r -t app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk
    if ($LASTEXITCODE -eq 0) {
        .\tools\Invoke-AndroidTestDiagnostics.ps1 -AdbPath $adb
    }
}
```

Pour isoler une seule étape, passer par exemple `-TestSelector 'com.example.calcstudiopro.diagnostics.InstrumentationSmokeTest#runnerWithoutUi'`. Si l’exécution locale réussit mais qu’Android Studio reste bloqué, comparer la sortie du runner direct et UTP. Si elle s’interrompt à nouveau, le dernier marqueur `CalcTestStep` et les fichiers de l’étape localisent la prochaine investigation. L’accès autonome pour les prochains lots nécessite un environnement d’exécution approuvé qui laisse les processus Gradle communiquer en local et ADB accéder à l’appareil de test.

## Git

Les modifications FIN01 présentes au départ et les fichiers non suivis préexistants sont conservés. Les modifications TECH-TEST01 sont les trois tests ajustés, les deux nouvelles classes de diagnostic, le script PowerShell et ce rapport. Aucun commit, push ni tag.
