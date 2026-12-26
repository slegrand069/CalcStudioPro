# CalcStudioPro — reprise de recette CPLX L2

Version Android 1.3 / code 4, branche feature/cplx-l2.

## Corrections

- Insets Android appliqués à l’espace Complexes, avec défilement et adaptation au clavier. Le manifeste conserve la politique portrait de l’application. La vue agrandie utilise la surface disponible et conserve la vue mathématique et la sélection. Retour Android réduit d’abord le plan.
- Tracés limités au rectangle du canevas. Graduations adaptatives, axes Re/Im et cadrage des données visibles à environ 60 % de la dimension utile limitante. Les scènes vides et dégénérées disposent d’une vue stable.
- Sélection de point et sélection de série distinguées, mise en évidence indépendante des couleurs. Les opérations créent des objets sélectionnés. Les limites sont vérifiées avant saisie et à l’ajout.
- Provenance automatique conservée avec les séries, définition FUNC et contexte des instantanés. Les anciennes scènes restent lisibles. Les courbes modifiées signalent une actualisation disponible dans Options.
- Diagnostics de résolution repliés par défaut. Les valeurs complètes restent consultables et copiables. Le dernier sous-onglet de résolution est mémorisé.
- Palettes et aide FUNC complétées, notamment CPLX, NROOTS, UNITYROOTS et POLYROOTS. Les fonctions personnelles gardent la priorité et CSP. permet l’accès natif.

## Qualification

628 tests JVM réussis, aucun échec ni test ignoré. Commande `:app:testDebugUnitTest --max-workers=1`. Une première exécution a détecté une section d’aide FUNC manquante. Elle a été corrigée avant la relance réussie.

Les tests couvrent les moteurs existants, le cadrage à 60 %, les scènes anciennes, la provenance, les instantanés et la priorité des appels personnels et natifs qualifiés.

Compilations Android debug, release et AndroidTest réalisées. Aucun test sur émulateur. APK de recette `CalcStudioPro-1.3-code4-reprise-debug.apk` signé avec le certificat habituel, identique à celui de L1.

- SHA-256 APK `734102C294ACFA66FB14118607A60AF14EE8550BF1FD188289A579E97C362586`
- Taille 73 543 093 octets
- Certificat SHA-256 `22a036d263b9c06c144511d8a9c722fced22b911c87431c569ec9b61c11fed96`
- Identifiant `com.example.calcstudiopro`, versionName 1.3, versionCode 4

La recette sur téléphone reste nécessaire pour les insets, gestes, thèmes, accessibilité et annulation d’une résolution longue. Aucun émulateur n’est utilisé. La fusion et la publication attendent la validation finale de Stefan.
