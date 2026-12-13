# Colony Drawers 0.2

Minecraft 1.21.1, NeoForge 21.1.268, MineColonies 1.1.1420, Functional Storage.
Compile avec GitHub Actions ; pas encore testé en jeu.

## Fabriquer le .jar avec GitHub
1. Crée un dépôt sur github.com.
2. Envoie tout le contenu de ce dossier, y compris le dossier caché `.github`.
   S'il manque : "Add file > Create new file", nom `.github/workflows/build.yml`, et colle son contenu.
3. Onglet "Actions" > build. En cas de réussite, télécharge `colonydrawers-jar` en bas de la page.
   En cas d'échec, copie les lignes d'erreur.

## Tester (dans un monde de test)
1. Mets le .jar dans `mods`.
2. Pose un drawer 1x1 dans les limites de l'entrepôt et remplis-le d'un objet absent des racks.
3. Avec un coursier affecté, fais demander cet objet par un ouvrier : le coursier doit le prendre dans le drawer.
4. Recommence avec l'upgrade creative : le stock ne doit pas diminuer.

## Pas encore fait
Relance des demandes en attente, liste d'inventaire, drawers à la construction, compacting drawers, Storage Controller.
