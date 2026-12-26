# Rayx 0.1.0 pour Minecraft Java • Fabric

**G** ouvre les réglages. **X** affiche ou masque les contours des blocs choisis. Quand le réticule touche un filon, son icône et le nombre de blocs apparaissent au-dessus. Rayx fonctionne uniquement sur le client et démarre désactivé à chaque connexion.

![Le filon cyan de cinq blocs est visé, le filon violet reste visible sans étiquette.](docs/filons.png)

## Installer sous Windows

1. Vérifiez la version **exacte** de Minecraft Java dans votre lanceur. Utilisez Java 25 et installez [Fabric Loader](https://fabricmc.net/use/installer/) 0.20.1 pour cette version du jeu.
2. Fermez Minecraft. Dans le dossier de l’instance, ouvrez ou créez `mods`. Avec le lanceur standard, utilisez **Windows + R** et entrez `%APPDATA%\.minecraft\mods`. Les lanceurs avec plusieurs profils ont souvent un dossier par instance.
3. Retirez les anciennes versions de Rayx et gardez `config/rayx.json` et `options.txt`. Placez **un seul** JAR Rayx et la version de Fabric API de la même ligne dans `mods`. Les liens Fabric API ci-dessous pointent vers les fichiers du dépôt Maven Fabric.
4. Lancez le profil Fabric. Aucun fichier ne doit être installé sur le serveur. Les archives ZIP et les fichiers `-sources.jar` servent au développement.

| Minecraft | JAR Rayx à installer | Fabric API testée |
| --- | --- | --- |
| 26.4.1 | `rayx-0.1.0+26.4.1.jar` | [0.170.1+26.4.1](https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/0.170.1+26.4.1/fabric-api-0.170.1+26.4.1.jar) |
| 26.4 | `rayx-0.1.0+26.4.jar` | [0.170.1+26.4.1](https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/0.170.1+26.4.1/fabric-api-0.170.1+26.4.1.jar) |
| 26.3 | `rayx-0.1.0+26.3.jar` | [0.170.0+26.3](https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/0.170.0+26.3/fabric-api-0.170.0+26.3.jar) |
| 26.2 | `rayx-0.1.0+26.2.jar` | [0.161.2+26.2](https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/0.161.2+26.2/fabric-api-0.161.2+26.2.jar) |
| 26.1.2 | `rayx-0.1.0+26.1.2.jar` | [0.155.5+26.1.2](https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/0.155.5+26.1.2/fabric-api-0.155.5+26.1.2.jar) |
| 26.1.1 | `rayx-0.1.0+26.1.1.jar` | [0.155.5+26.1.2](https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/0.155.5+26.1.2/fabric-api-0.155.5+26.1.2.jar) |
| 26.1 | `rayx-0.1.0+26.1.jar` | [0.155.5+26.1.2](https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/0.155.5+26.1.2/fabric-api-0.155.5+26.1.2.jar) |

Les versions 26.1 à 26.1.2 partagent la même dépendance Fabric API, tout comme 26.4 et 26.4.1. Les métadonnées de compatibilité reprennent ces familles du projet Stonecutter. Les builds et les tests utilisent systématiquement le JAR nommé pour la version exécutée.

## Premier essai

1. Appuyez sur **G**. Dans **Ajouter un bloc**, recherchez `diamant`, `abimes` ou `diamond_ore`. Ajoutez les deux minerais de diamant. Le catalogue reste ouvert.
2. Dans **Ma sélection**, cliquez sur une pastille et choisissez une couleur. Les deux premières entrées reçoivent par défaut le cyan `#00E5FF` puis le violet `#B388FF`. **Appliquer** valide. **Échap** ou **Annuler** revient à l’ancienne teinte.
3. Fermez avec **Échap**, puis appuyez sur **X**. Visez une partie pleine du filon. Un bloc isolé donne `x1`, un filon de douze blocs donne [`x12`](docs/douze.png). [Entre deux filons](docs/entre-filons.png), [dans un creux](docs/creux.png) et [au-dessus d’une dalle](docs/vide-dalle.png), les contours restent seuls, sauf si un autre bloc choisi est visé derrière. Sur deux filons alignés, le plus proche est identifié.
4. Appuyez à nouveau sur **X** pour tout masquer. La sélection est conservée. Le petit interrupteur désactive un type en gardant sa couleur. La croix rouge le retire.

![Ma sélection](docs/selection.png)

[Recherche](docs/recherche.png) · [Couleurs](docs/couleur.png) · [Affichage](docs/affichage.png) · [Fenêtre compacte](docs/compact.png)

**Affichage** règle la portée de 8 à 64 blocs (32 par défaut), l’épaisseur de 1 à 6 pixels par pas de 0,5 (2 par défaut) et le halo de 0 à 100 % (70 % par défaut). Le halo à [0 %](docs/sans-halo.png) conserve le trait net. Si une sélection très dense comme la pierre ralentit le jeu, réduisez d’abord la portée.

La molette et Page précédente / Page suivante font défiler les listes. **Tab** et les flèches permettent de naviguer au clavier. Réassignez les touches dans **Options → Contrôles → Attribution des touches → Rayx** en cas de conflit. Les raccourcis sont inactifs dans les écrans de saisie.

## Données et limites

Rayx n’examine que les états reçus par le client dans les chunks chargés. Il ne demande aucun chunk au serveur et ne peut pas retrouver un bloc masqué ou remplacé par le serveur. Respectez les règles du serveur. L’étiquette compte seulement les blocs connus dont le centre est dans la portée. Des membres hors champ peuvent en faire partie. Deux blocs du même identifiant se rejoignent par une face, une arête ou un coin, même à la limite d’un chunk. Retirer un bloc de liaison peut [séparer le groupe](docs/separation.png).

`config/rayx.json` garde les réglages et l’ordre des entrées. Le format reprend les champs `range`, `width`, `glow` et `blocks`, ce dernier associant chaque identifiant complet à `color` et `enabled`. Une entrée d’un mod absent reste récupérable. Rayx tente de copier un JSON illisible avec le suffixe `.invalid-<horodatage>` avant de revenir aux valeurs par défaut. Les touches sont sauvegardées par Minecraft. L’état général et les coordonnées restent en mémoire uniquement.

## Recompiler avec Stonecutter

La version active du dépôt est **26.4.1**. Le modèle garde le nom Rayx, le paquet `nzlz`, le Wrapper Gradle 9.9.4, Stonecutter 0.10.1, loom-back-compat 0.4.4 et Loom 1.20.2. La compilation utilise une toolchain Java 25 sans contrainte de fournisseur. JUnit Jupiter 5.13.4 sert aux tests uniquement.

Décompressez l’archive du projet et ouvrez PowerShell dans le dossier contenant `gradlew.bat`. Le premier build nécessite l’accès aux dépôts Maven et aux ressources Minecraft.

```powershell
java -version
.\gradlew.bat projects
.\gradlew.bat tasks --all
.\gradlew.bat clean build buildAndCollect --no-parallel
```

Les JAR et leurs archives de sources se trouvent dans `build\libs\0.1.0\`. Pour compiler uniquement 26.4.1, utilisez le chemin du sous-projet. Remplacez-le par la cible voulue pour les autres versions.

```powershell
.\gradlew.bat :26.4.1:clean :26.4.1:build :26.4.1:buildAndCollect
.\gradlew.bat :26.4.1:runClient
```

Le lancement normal utilise `run\26.4.1`. Éditez les sources communes dans `src`, puis compilez les sous-projets. Stonecutter régénère leurs fichiers sous `versions`. Les paramètres de versions et dépendances restent dans `stonecutter.properties.toml`.

### Rejouer les tests en jeu

La tâche `build` exécute les tests JUnit, y compris les contrôles du contenu de l’archive. Le rapport de chaque cible est sous `versions\<version>\build\reports\tests\test\index.html`. Le scénario graphique demande un bureau Windows et un GPU utilisable par Minecraft. Laissez le premier client se fermer avant de lancer le second.

```powershell
.\gradlew.bat :26.4.1:runClient -PrayxGameTest --no-configuration-cache
.\gradlew.bat :26.4.1:runClient -PrayxGameTest -PrayxRestart --no-configuration-cache
```

Ces deux commandes utilisent un profil isolé sous `run\gametest\26.4.1`. Le premier lancement crée un monde de test et modifie uniquement les préférences de ce profil. Le second contrôle la relecture des touches et de la sélection. Les captures sont dans son dossier `screenshots`. Le mod de test charge le **JAR de production** et vérifie son origine avant de lancer le scénario. Les commandes de préparation de la scène et le code du banc de test ne font pas partie du JAR Rayx.

Voir [le rapport de validation](docs/validation.md) pour les résultats par version, les mesures et leurs limites.

## Organisation du code

| Composant | Rôle |
| --- | --- |
| `RayxClient`, `RayxScreen`, `Preferences` | Initialisation client, raccourcis, catalogue, écran et stockage JSON. |
| `BlockIndex`, `ClientLevelMixin` | Index des sections déjà chargées, changements de blocs et de chunks. Au plus 16 sections par tick, échéance de 1,5 ms vérifiée entre deux sections. Une section commencée est terminée. |
| `Veins` | Segments sur X, réunion des lignes voisines et appartenance exacte par recherche dans les segments triés. |
| `GridEdges`, `NeonRenderer` | Arêtes externes et angles rentrants, projection des segments en quads. Un tampon de profondeur privé conserve la couverture maximale avant une unique composition sur le monde. |
| `VeinLabels`, `LabelLayout`, `GameRendererAccessor` | Rayon de la caméra interpolée, test de la forme de sélection, projection de la seule étiquette visée, placement fractionnaire de l’icône et du texte. |

Les conditions Stonecutter adaptent les signatures des écrans, du HUD et des événements, les entrées clavier et le pipeline de rendu. Le traitement des ressources traduit les imports GLSL, les emplacements et l’identifiant des sommets pour 26.1 à 26.2. L’entrée Fabric et les deux mixins sont exclusivement clients. Les modules Fabric API sont fournis par l’installation du joueur.

## Licence

Le projet Stonecutter est distribué sous [licence MIT](LICENSE). Les sources du Rayx fourni comme référence sont accompagnées de [CC0 1.0](NOTICE-Rayx-CC0.txt). Les captures montrent les ressources de Minecraft chargées par le client de test.
