# 🟠 Moteur DX-Ball pour Android

[English](README.md) · **Français**

**Joue à DX-Ball, le casse-briques Windows de 1996, sur ton téléphone Android, avec ta propre copie du jeu.**

### [⬇️ Télécharger l'APK](https://github.com/MrSamafu/dx-ball-android/releases/latest) · [Nouveautés](CHANGELOG.fr.md) · [Signaler un bug](https://github.com/MrSamafu/dx-ball-android/issues)

| | |
| :---: | :---: |
| ![Menu principal avec la liste des bonus](docs/menu.png) | ![Premier tableau, avec deux bonus qui tombent](docs/board-1.png) |
| ![Quatrième tableau](docs/board-4.png) | ![Tableau 41, avec un bonus qui tombe](docs/board-41.png) |

*Images dessinées par ce moteur à partir d'une copie de DX-Ball 1.09. Graphismes du jeu © 1996-1998 Michael P. Welch.*

> [!IMPORTANT]
> **Projet non officiel**, sans lien avec les auteurs du jeu. DX-Ball est © 1996-1998 Michael P. Welch.
> Ni ce dépôt ni l'APK ne contiennent de fichier de DX-Ball : pas de graphisme, de son, de musique, de tableau ni de programme. Les graphismes du jeu n'apparaissent que dans les captures ci-dessus. Merci de ne pas ajouter de fichiers du jeu ici, même convertis.

## Installer

1. Télécharge l'APK de la [dernière version](https://github.com/MrSamafu/dx-ball-android/releases/latest) sur ton téléphone (Android 7 ou plus récent).
2. Ouvre-le. Android te demande d'autoriser l'installation depuis cette source.
3. Au premier lancement, donne ta copie de DX-Ball à l'application :

| Tu as… | Appuie sur… |
| --- | --- |
| Rien encore | **Télécharger DX-Ball** : une [page d'Abandonware France](https://www.abandonware-france.org/telechargement/18855/) s'ouvre. Lance le téléchargement, le jeu s'importe tout seul. |
| L'installateur d'origine (`DXBall19.EXE`), ou un zip ou 7z | **Choisir l'installateur, le zip ou le 7z** |
| Le dossier du jeu installé sur un PC | **Ou choisir le dossier DX-Ball** |

L'installateur est lu, jamais exécuté. Les fichiers restent dans l'espace privé de l'application, qui n'utilise Internet que pour la page de téléchargement. Abandonware France est un site indépendant de ce projet.

DX-Ball 1.07 et 1.09 fonctionnent tous les deux ; les sons de la 1.09 sont meilleurs. La lecture de l'installateur n'a été vérifiée qu'avec la 1.09 : pour la 1.07, choisis le dossier installé.

L'application parle français et anglais.

## Commandes

| Geste | Effet |
| --- | --- |
| Glisser le doigt | Déplacer la raquette |
| Toucher brièvement, ou poser un deuxième doigt | Lancer la balle, tirer |
| Garder le doigt posé | Tir continu, avec la raquette qui tire |
| Retour | Pause, puis menu |

Une souris fonctionne aussi. Le bouton **GAME FILES** du menu permet de changer de copie du jeu.

## Fidélité à l'original

Le moteur est écrit de zéro en Java, sans copier ni décompiler l'original. Les règles viennent du Readme du jeu et de l'observation de la version 1.09 en marche.

- **Mesuré sur l'original** : taille et position des briques et de la raquette, départ et rebonds de la balle, points, types de briques, chute des bonus, descente des briques, éclair sur la dernière brique, animations de couleurs, la plupart des sons.
- **Approché** : fréquence des bonus, effet exact des bonus de vitesse, de division et de traversée, vitesse des tirs, vies supplémentaires, son de certains bonus, balle à très grande vitesse.
- **Différent** : les textes du menu.

Tu as repéré une différence ? [Signale-la](https://github.com/MrSamafu/dx-ball-android/issues).

## Crédits

**DX-Ball**, le jeu d'origine, selon son Readme :

- **Michael P. Welch** : auteur ([sa page DX-Ball d'époque](https://classic.blitwise.com/Scorched_Reality/index.html), [BlitWise, sa société](https://blitwise.com))
- **Seumas McNally** : graphismes 3D ([Longbow Games, son studio](https://longbowgames.com/dx-ball))
- **Sarah Welch** : conception des tableaux
- Musiques et effets sonores issus du domaine public

DX-Ball s'inspire de **MegaBall**, le jeu Amiga d'**Ed et Al Mackey**.

Si tu aimes DX-Ball, soutiens ses auteurs : les jeux plus récents de Michael P. Welch sont chez BlitWise, et la suite par Longbow est sur Steam, [DX-Ball 2: 20th Anniversary Edition](https://store.steampowered.com/app/922400/DXBall_2_20th_Anniversary_Edition/).

**Portage Android** : [MrSamafu](https://github.com/MrSamafu), avec Claude Code.

## Pour les développeurs

Avec Android Studio, ouvre le dossier : c'est un projet Gradle ordinaire (compilation par Gradle pas encore vérifiée).

Sans Android Studio, `build-apk.sh` produit un APK signé avec les outils d'Ubuntu ; le mode d'emploi est en tête du script. C'est ainsi que sont faits les APK publiés.

| Dossier | Contenu |
| --- | --- |
| `app/src/main/java/…/core` | Formats de fichiers, règles, dessin et mixage, sans dépendance à Android |
| `app/src/main/java/…` | Écran, tactile, son, musique, téléchargement et import |
| `app/src/test` | Tests sur des fichiers fabriqués, sans rien de l'original |

`Preview`, dans les tests, joue tout seul sur un PC à partir d'un dossier DX-Ball.
