package com.example.calcstudiopro.personal

internal data class FunctionHelpEntry(val title: String, val syntax: String, val explanation: String, val example: String, val result: String)
internal data class FunctionHelpSection(val title: String, val entries: List<FunctionHelpEntry>)

private fun entry(title: String, syntax: String, explanation: String, example: String, result: String) =
    FunctionHelpEntry(title, syntax, explanation, example, result)

internal val functionHelpSections = listOf(
    FunctionHelpSection("Paramètres", listOf(
        entry("Définir et appeler", "NOM(paramètres) = expression",
            "Saisir le nom et les paramètres dans leurs champs, puis l’expression dans Définition. Les identifiants sont sensibles à la casse. Les arguments sont séparés par des virgules et le point marque les décimales.",
            "CARRE(x) = x^2 ; puis CARRE(3)", "9"),
        entry("Appels composés", "NOM(expression,expression,...)",
            "Chaque argument est évalué dans la portée appelante. La fonction reçoit ses propres paramètres. Les mémoires sont lisibles. Les appels circulaires sont refusés.",
            "CARRE(2+CARRE(2))", "36"),
        entry("Commentaires", "// commentaire jusqu’à la fin de la ligne",
            "Les espaces et retours à la ligne sont conservés dans la définition. Un commentaire est ignoré pendant le calcul.",
            "2+3 // somme", "5"),
        entry("Priorités", "(a+b)*c",
            "Les parenthèses regroupent les expressions. La puissance s’associe à droite. Les produits et quotients précèdent les sommes. Les comparaisons précèdent NOT, puis AND et OR.",
            "2+3*4 ; (2+3)*4", "14 ; 20")
    )),
    FunctionHelpSection("Maths", listOf(
        entry("Nombres complexes", "ⅈ, CPLX(re,im), POLAR(r,angle), RE(z), IM(z), CONJ(z), ABS(z), ARG(z)",
            "Activez le domaine CPLX et ouvrez la touche CPLX. Construisez un nombre avec CPLX(re,im) ou POLAR(module,angle). Le symbole ⅈ reste distinct des variables i et I. RE, IM, ABS et ARG extraient une information. ARG(0) est indéfini. DEG/RAD gouverne POLAR, ARG et les fonctions trigonométriques.",
            "CPLX(2,3)*CONJ(CPLX(2,3))", "13"),
        entry("Présentation des complexes", "CPLX(2,3) = 2+3ⅈ",
            "Touchez le résultat scalaire en domaine CPLX pour choisir une présentation cartésienne, polaire ou exponentielle. POLAR(z) ne change pas la présentation et exige deux arguments. Une petite composante réelle résiduelle dans POLAR(2,90) peut provenir du calcul flottant.",
            "RE(CPLX(2,3)), IM(CPLX(2,3)), ABS(CPLX(2,3)), ARG(CPLX(2,3))", "2 ; 3 ; ≈ 3.606 ; ≈ 56.31° en DEG"),
        entry("Opérations", "a+b, a-b, a*b, a/b, a^b, a!, a%, a‰, a⊘b",
            "Les signes × et ÷ sont aussi acceptés. ! calcule la factorielle, % et ‰ divisent par 100 et 1 000. ⊘ donne le quotient euclidien.",
            "5!+50%", "120,5"),
        entry("Constantes et racines", "π, pi, e, sqrt(x), pow(x,y)",
            "sqrt donne la racine carrée réelle et pow élève x à la puissance y.",
            "sqrt(9)+pow(2,3)", "11"),
        entry("Logarithmes", "ln(x), log(x), exp(x)",
            "ln est le logarithme naturel, log le logarithme décimal et exp l’exponentielle.",
            "ln(exp(2))", "2"),
        entry("Trigonométrie", "sin(x), cos(x), tan(x), asin(x), acos(x), atan(x), ATAN2(y,x)",
            "Les angles suivent le mode DEG ou RAD. Les fonctions inverses retournent un angle dans ce mode.",
            "sin(30) en DEG", "0,5"),
        entry("Arrondis", "FLOOR(x), CEIL(x), TRUNC(x), ROUND(x), ISINT(x)",
            "Arrondir vers −∞, +∞, zéro ou à l’entier le plus proche. ROUND éloigne de zéro en cas d’égalité. ISINT teste strictement l’intégralité.",
            "FLOOR(-1.2)+CEIL(1.2)", "0"),
        entry("Arithmétique entière", "MOD(a,b), QUOT(a,b), GCD(a,b), LCM(a,b), ISPRIME(n)",
            "MOD donne le reste euclidien positif ou nul, QUOT le quotient. GCD et LCM donnent le PGCD et le PPCM. ISPRIME teste la primalité.",
            "MOD(7,3)+GCD(12,8)", "5"),
        entry("Dénombrement", "COMB(n,k), PERM(n,k)",
            "Nombre de choix sans ordre ou avec ordre, pour 0 ≤ k ≤ n.",
            "COMB(5,2)+PERM(5,2)", "30")
    )),
    FunctionHelpSection("Logique", listOf(
        entry("Booléens et comparaisons", "TRUE, FALSE, a=b, a!=b, a<b, a<=b, a>b, a>=b",
            "Les signes ≠, ≤ et ≥ sont aussi acceptés. Les comparaisons sont strictes. Une chaîne compare les voisins. Un nombre nul est faux.",
            "0<=3<10", "TRUE"),
        entry("Opérateurs logiques", "NOT a, a AND b, a OR b",
            "¬ ou ! représente NOT, ∧ ou && représente AND, ∨ ou || représente OR. AND et OR arrêtent l’évaluation dès que le résultat est connu.",
            "FALSE AND (1/0)", "FALSE"),
        entry("Condition", "IF(condition,vrai,faux)",
            "Seule la branche choisie est évaluée. Elle peut produire un nombre, un booléen ou une liste.",
            "IF(2>1,7,1/0)", "7"),
        entry("Proximité", "APPROX(a,b,tolérance)",
            "Teste si la différence absolue est inférieure ou égale à une tolérance finie positive ou nulle.",
            "APPROX(1,1.01,0.02)", "TRUE")
    )),
    FunctionHelpSection("Itérations", listOf(
        entry("Somme", "SUM(i,début,fin,expression[,pas])",
            "Additionne les valeurs de l’expression pour chaque indice. Les bornes sont inclusives si le pas les atteint. Le pas implicite suit leur sens.",
            "SUM(i,1,4,i)", "10"),
        entry("Produit", "PROD(i,début,fin,expression[,pas])",
            "Multiplie les valeurs de l’expression. Le pas est non nul et dirigé vers la borne finale.",
            "PROD(i,1,4,i)", "24"),
        entry("Accumulateur", "ITERATE(i,début,fin,initial,expression[,pas])",
            "ACC contient la valeur du tour précédent. L’expression fournit la suivante. L’indice et ACC sont locaux à la boucle.",
            "ITERATE(i,1,7,0,ACC+i)", "28"),
        entry("Fibonacci", "ITERATE(i,1,n,LIST(0,1),LIST(GET(ACC,2),GET(ACC,1)+GET(ACC,2)))",
            "Pour n ≥ 1, l’état contient deux termes consécutifs. GET(état,1) fournit F(n). Une boucle interne masque l’ACC extérieur dans son corps.",
            "GET(ITERATE(i,1,6,LIST(0,1),LIST(GET(ACC,2),GET(ACC,1)+GET(ACC,2))),1)", "8"),
        entry("Boucle conditionnelle", "WHILE(initial,condition,expression)",
            "Initialise ACC une fois. Teste la condition avant chaque tour puis remplace ACC par l’expression. ACC est un nombre ou une liste. Zéro tour renvoie initial.",
            "WHILE(1,ACC<100,ACC*2)", "128")
    )),
    FunctionHelpSection("Listes et liaisons", listOf(
        entry("Créer une liste", "LIST(v1,v2,...) ou LIST()",
            "Liste plate et immuable de nombres finis. L’ordre et les doublons sont conservés. Une liste vide est autorisée.",
            "LIST(3,1,3)", "[3,1,3]"),
        entry("Ajouter", "APPEND(liste,nombre)",
            "Retourne une nouvelle liste avec le nombre ajouté à la fin.",
            "APPEND(LIST(1),2)", "[1,2]"),
        entry("Lire et compter", "GET(liste,indice), SIZE(liste)",
            "Les indices entiers vont de 1 à SIZE(liste). La taille de LIST() est zéro.",
            "GET(LIST(4,8),2)+SIZE(LIST())", "8"),
        entry("Liaison locale", "LET(nom,valeur,expression)",
            "Évalue valeur une fois. Le nom est visible uniquement dans l’expression finale et peut masquer un nom extérieur.",
            "LET(x,3,LET(x,2,x)+x)", "5"),
        entry("Collecte", "COLLECT(i,début,fin,expression[,condition[,pas]])",
            "Teste la condition avant de calculer chaque élément. Le pas explicite sans filtre s’écrit avec TRUE.",
            "COLLECT(i,100,200,i,ISPRIME(i))", "21 nombres premiers de 101 à 199"),
        entry("Racines réelles", "LET(d,b^2-4*a*c,IF(d<0,LIST(),IF(d=0,LIST(-b/(2*a)),LIST((-b-sqrt(d))/(2*a),(-b+sqrt(d))/(2*a)))))",
            "Pour a non nul, la liste contient zéro, une ou deux racines réelles.",
            "RACINES(1,-3,2)", "[1,2] avec cette définition"),
        entry("Liste par boucle", "WHILE(LIST(),SIZE(ACC)<5,APPEND(ACC,SIZE(ACC)+1))",
            "Un accumulateur liste peut porter un état composé. GET extrait un nombre utilisable dans une opération.",
            "WHILE(LIST(),SIZE(ACC)<5,APPEND(ACC,SIZE(ACC)+1))", "[1,2,3,4,5]")
    )),
    FunctionHelpSection("Fonctions et mémoires", listOf(
        entry("Résultats et historique", "GET(PREMIERS(),1)",
            "Une liste validée est consultable en touchant son aperçu. L’historique conserve ses valeurs sans recalcul. Une liste ne remplace ni ANS ni une mémoire et ne change pas de base.",
            "GET(LIST(10,20),1)", "10, utilisable comme nombre"),
        entry("Mémoires", "x+A",
            "Une mémoire existante est lisible par son nom. ANS et les mémoires conservent leurs valeurs scalaires. Les booléens validés correspondent à 1 ou 0.",
            "x+A avec x=2 et A=3", "5"),
        entry("Budgets et erreurs", "WHILE(0,TRUE,ACC+1)",
            "Les limites de temps, étapes et itérations sont partagées entre appels. Le calcul est annulable. Une liste est limitée à 10 000 éléments. Indice invalide, division par zéro, type incompatible ou budget dépassé produisent une erreur sans résultat partiel.",
            "WHILE(0,TRUE,ACC+1)", "Erreur de budget ou annulation")
    ))
)
