# Rayx 0.1.0 • Validation du 26 décembre 2026

Les sept JAR ont été exécutés à partir des archives locales issues de Stonecutter. Fabric Loader a fourni le chemin d’origine de chaque mod au banc de test. Chaque fichier reconstruit par le build propre et collecté dans `build/libs/0.1.0/` a ensuite été comparé au JAR de la session en jeu avec SHA-256.

## Résultats par cible

| Minecraft | JUnit | JAR chargé en jeu | Visées contrôlées | Redémarrage | Fichier collecté identique |
| --- | ---: | --- | ---: | --- | --- |
| 26.4.1 | 25/25 | `rayx-0.1.0+26.4.1.jar` | 16/16 | Réussi | Oui |
| 26.4 | 25/25 | `rayx-0.1.0+26.4.jar` | 16/16 | Réussi | Oui |
| 26.3 | 25/25 | `rayx-0.1.0+26.3.jar` | 16/16 | Réussi | Oui |
| 26.2 | 25/25 | `rayx-0.1.0+26.2.jar` | 16/16 | Réussi | Oui |
| 26.1.2 | 25/25 | `rayx-0.1.0+26.1.2.jar` | 16/16 | Réussi | Oui |
| 26.1.1 | 25/25 | `rayx-0.1.0+26.1.1.jar` | 16/16 | Réussi | Oui |
| 26.1 | 25/25 | `rayx-0.1.0+26.1.jar` | 16/16 | Réussi | Oui |

Les 25 tests par cible couvrent les préférences et la recherche (6), les arêtes (4), l’appartenance aux filons et la portée (9), le placement des étiquettes (4) et la distribution (2). Les deux derniers ouvrent le JAR, vérifient les points d’entrée et les mixins clients, la compatibilité déclarée, les ressources, les deux traductions et la syntaxe des shaders.

Le premier lancement automatisé prépare en solo une paroi de trois blocs, place deux types de diamant et un minerai de fer, puis configure Rayx à travers son interface. Les essais couvrent les raccourcis maintenus et réassignés, la recherche, la couleur, les doublons, la désactivation individuelle, la suppression, la casse et la pose, l’éloignement et le retour, le passage par le Nether, le redimensionnement et la déconnexion. Les scénarios de visée vérifient aussi la présence ou l’absence de l’étiquette dans les captures. Le second processus contrôle la relecture du bloc et de sa couleur, des touches K et J de test et l’état initial désactivé.

### Rendu

- Sur chaque version, 17 captures à intervalles de 0,1° de lacet et d’inclinaison ont donné un pas maximal de 1 pixel par axe. Sur 6 captures de marche latérale, le centre de l’étiquette est resté aligné à 0,5 pixel près pour un déplacement de 76 à 83 pixels.
- À échelle 2, l’icône du diamant occupe 21 pixels visibles dans sa zone de 24 pixels. La largeur de l’étiquette est de 62 pixels pour x1 et x5, et 74 pour x12.
- Sur 26.4.1, comparaison des composantes RVB avec huit zones des captures fournies. Panneaux de sélection et d’affichage, palette, visée entre les deux blocs, creux du L, x5 avec et sans halo, x12. Écart maximal de 1 sur 255 par composante dans ces zones. Le décor hors des régions comparées et l’apparence de la main varient entre sessions.
- Le premier essai 26.2 avait révélé un fond noir. La passe privée est maintenant effacée avec un alpha explicitement nul. Le contrôle automatique de la paroi a ensuite réussi avec et sans halo sur les sept versions.

[Filon visé](filons.png) · [Creux sans étiquette](creux.png) · [Dalle visée](dalle.png) · [Formes non cubiques](formes.png) · [Filon violet](oblique.png)

## Mesure sur une sélection dense

Windows, NVIDIA GeForce RTX 2060, Fabric Loader 0.20.1, fenêtre de 854 × 480, échelle d’interface 2, portée 32, 20 418 positions de pierre en cache. Après 40 ticks de stabilisation, le test relève 100 valeurs à un tick d’intervalle par état. Les durées sont issues de `Minecraft.getFrameTimeNs()` et les fréquences du compteur du jeu.

| Version | Médiane désactivé / activé (ms) | 95e centile désactivé / activé (ms) | Moyenne désactivé / activé (images/s) |
| --- | ---: | ---: | ---: |
| 26.4.1 | 0,82 / 4,88 | 0,99 / 5,45 | 119,80 / 119,60 |
| 26.4 | 0,96 / 4,83 | 1,45 / 5,11 | 118,90 / 119,52 |
| 26.3 | 1,05 / 6,22 | 1,18 / 9,85 | 119,06 / 114,25 |
| 26.2 | 0,61 / 4,49 | 0,72 / 4,65 | 119,40 / 119,40 |
| 26.1.2 | 0,84 / 5,95 | 1,27 / 10,92 | 117,69 / 107,31 |
| 26.1.1 | 0,84 / 6,31 | 1,24 / 10,02 | 119,04 / 98,12 |
| 26.1 | 0,68 / 4,86 | 0,94 / 6,09 | 119,56 / 119,23 |

Ces chiffres donnent un ordre de grandeur local. D’autres compilations ou redémarrages de clients ont coïncidé avec certaines mesures, notamment sur 26.1.1 et 26.1.2. Ils ne permettent pas de classer les versions entre elles. Le temps de préparation des images n’est pas à lui seul la durée totale de rendu côté GPU.

## Commandes de validation

Depuis le dossier contenant le Wrapper, avec Java 25. Le build final a été exécuté avec le cache de configuration du modèle. Les commandes de test ci-dessous reprennent les groupes exécutés, en séparant le redémarrage 26.4.1 des tâches de compilation lancées dans la même invocation. L’ordre des sous-projets n’affecte pas les mondes, qui ont des répertoires distincts.

```powershell
.\gradlew.bat projects tasks --all --no-configuration-cache --max-workers=3
.\gradlew.bat clean build buildAndCollect --no-parallel --max-workers=3
$common = @('-PrayxGameTest','--continue','--no-parallel','--no-configuration-cache','--max-workers=3')
.\gradlew.bat :26.2:runClient :26.3:runClient :26.4.1:runClient :26.4:runClient :26.1.2:runClient :26.1.1:runClient :26.1:runClient @common
.\gradlew.bat :26.4.1:runClient -PrayxRestart @common
.\gradlew.bat :26.4:runClient :26.3:runClient :26.2:runClient -PrayxRestart @common
.\gradlew.bat :26.1.2:runClient :26.1.1:runClient :26.1:runClient -PrayxRestart @common
```

L’environnement de développement a émis des avertissements de connexion Realms et de redimensionnement des surfaces graphiques. Les parties solo et leurs assertions se sont terminées. Gradle signale également des fonctions dépréciées en vue de Gradle 10. Le Wrapper reste épinglé à la version 9.9.4.

### Limites

Il reste à vérifier les interactions avec d’autres mods graphiques, des blocs issus d’autres mods, les profils personnels, un serveur distant, d’autres pilotes GPU et la charge extrême à 64 blocs. Aucun monde personnel ni service de publication n’a été utilisé.
