# FUNC01 — Format et recette Xiaomi

## Import et export

Les fichiers UTF-8 sont sélectionnés et créés via le sélecteur de documents Android. Aucune permission de stockage n’est requise.

```json
{
  "format": "CalcStudioPro.personalFunctions",
  "version": 1,
  "functions": [
    {
      "id": "c0a640ca-4096-4f16-a3aa-b606ce2c531d",
      "name": "TTC",
      "parameters": ["HT", "TVA"],
      "description": "Montant toutes taxes comprises",
      "definition": "HT*(1+TVA/100)"
    }
  ]
}
```

Les champs montrés sont requis. Une description absente se représente par une chaîne vide et une liste de paramètres vide par `[]`. La définition est une chaîne JSON libre, avec échappement JSON des retours à la ligne et caractères spéciaux. L’ordre des paramètres est conservé. Les identifiants sont stables lors du renommage et indépendants du nom. Les nouvelles fonctions reçoivent un UUID.

Les noms et paramètres suivent `[A-Za-z_][A-Za-z0-9_]*`. La comparaison des identités respecte la casse. Les noms natifs et les noms réservés aux futures constructions sont exclus selon la liste `nativeFunctionNames`. Les paramètres sont uniques dans une fonction. Le contenu mathématique reste libre.

Une enveloppe invalide ou une version inconnue annule l’import. Chaque entrée invalide est rejetée. Un nom déjà présent, y compris dans le même fichier, est ignoré. Si seul l’identifiant entre en conflit, l’entrée reçoit un nouvel identifiant. Les fonctions existantes restent intactes. Le bilan compte les entrées importées, ignorées et rejetées. Une erreur de lecture ou d’écriture conserve la bibliothèque précédente. Les propriétés supplémentaires sont ignorées en version 1.

## Recette sur Xiaomi

1. Sur une installation sans fonctions personnelles, ouvrir FUNC en base décimale et vérifier l’état vide.
2. Ajouter TTC, paramètres `HT, TVA`, définition `HT*(1+TVA/100)`, puis enregistrer.
3. Ajouter GOLDEN sans paramètre, définition `1.618`.
4. Ajouter INCOMPLETE avec une définition sur plusieurs lignes, par exemple `HT*(` puis un commentaire. Enregistrer et vérifier le texte exact dans l’aperçu.
5. Rechercher TTC par son nom, puis par sa description.
6. Ouvrir les aperçus et consulter les signatures et définitions intégrales.
7. Modifier TTC, puis le dupliquer sous un autre nom et vérifier l’indépendance.
8. Modifier une définition puis annuler. Vérifier la définition enregistrée.
9. Demander une suppression, annuler, puis confirmer une seconde demande sur la copie.
10. Fermer l’application, la forcer à s’arrêter dans les réglages Android, puis la relancer. Vérifier noms, ordre et définitions.
11. Exporter un fichier JSON puis le réimporter. Vérifier le bilan des conflits et l’absence de doublons.
12. Vérifier la bibliothèque, l’éditeur et les aperçus dans les thèmes clair et sombre.
13. Afficher le clavier dans chaque champ. Vérifier le défilement, les commandes Annuler et Enregistrer et les barres système.
14. Fermer FUNC. Vérifier un calcul, STO/RCL, ANS et les déplacements du curseur.
15. Passer en bases binaires, octales et hexadécimales. Vérifier que FUNC est indisponible.

Le calcul des fonctions personnelles est prévu dans FUNC02.
