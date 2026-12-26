# Rayx

Mod Fabric pour Minecraft Java qui affiche les contours des blocs sélectionnés à travers le terrain. Visez un filon pour voir son icône et le nombre de blocs à portée.

## Installation

Rayx fonctionne uniquement côté client. Installez Java 25 et Fabric Loader 0.20.1, puis placez dans le dossier `mods` de votre instance le JAR Rayx correspondant à votre version de Minecraft et Fabric API.

| Minecraft | Fabric API |
| --- | --- |
| 26.4 et 26.4.1 | 0.170.1+26.4.1 |
| 26.3 | 0.170.0+26.3 |
| 26.2 | 0.161.2+26.2 |
| 26.1 à 26.1.2 | 0.155.5+26.1.2 |

## Utilisation

- **G** ouvre la sélection des blocs, le choix des couleurs et les réglages de portée, d’épaisseur et de halo.
- **X** affiche ou masque les contours. La vision est désactivée à chaque connexion.

Les raccourcis sont modifiables dans les contrôles de Minecraft. Les préférences sont enregistrées dans `config/rayx.json`.

Rayx utilise uniquement les blocs connus du client. Respectez les règles du serveur sur lequel vous jouez.

## Compilation

Les sources communes se trouvent dans `src/main`. Stonecutter gère les versions du jeu déclarées dans `settings.gradle.kts` et leurs dépendances dans `stonecutter.properties.toml`.

Avec un JDK 25, lancez la compilation depuis la racine du dépôt.

```powershell
.\gradlew.bat clean build buildAndCollect --no-parallel
```

Pour une seule version, utilisez par exemple `.\gradlew.bat :26.4.1:buildAndCollect`. Les fichiers sont regroupés sous `build/libs/0.1.0/`. Installez uniquement le JAR sans le suffixe `-sources`.

## Licence

[MIT](LICENSE)
