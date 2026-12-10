# F1 — Contrat d'interactions et états

| Déclencheur | Comportement attendu |
|---|---|
| Taper vignette couleur | Ouvrir palette fixe ; choisir applique couleur immédiatement à la fonction, sans changer l'expression |
| Taper ligne ou crayon | Ouvrir brouillon de la fonction dans l'éditeur |
| Taper œil | Inverser visibilité, y compris si emplacement vide ; ne rien supprimer |
| Retour éditeur | Conserver brouillon sans toucher à l'expression validée |
| Valider | Compiler ; succès : activer expression et retour liste ; échec : rester, afficher diagnostic |
| Shift | Actif pour la prochaine touche concernée ; deuxième appui désactive |
| Fonction avec sélection | Entourer la sélection ; sans sélection, insérer fonction et parenthèse ouvrante |
| AC | Confirmer ; effacer ; opération Undo possible |
| a–z / ƒ | Palette temporaire superposée, clavier fixe inchangé |
| Clavier Android | Bascule, mémorisation du mode ; ne pas perdre l'historique Undo |
| Ouvrir une autre étude | Si modifications, avertir et préserver récupération avant remplacement |
| Restaurer récupération | Protéger la session actuelle et toute récupération existante contre un écrasement silencieux |

**Priorité de fidélité** : spécifications validées > planche conceptuelle générée > détails décoratifs. La planche d'illustration précédente comportait un clavier divergent : elle ne doit pas servir de référence pour K1.

**Contrôle avant livraison** : confronter l'UI sur le téléphone cible, vérifier six lignes sans scroll, 35 touches sans scroll, zone d'expression lisible, taille tactile et palette non intrusive.
