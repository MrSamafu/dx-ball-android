# Moteur DX-Ball pour Android

Un moteur Android, écrit de zéro en Java, qui fait tourner **DX-Ball** (le casse-briques Windows de 1996) à partir de **ta propre copie du jeu**.

> **Projet non officiel**, sans lien avec l'auteur du jeu. DX-Ball est (C) 1996-1998 Michael P. Welch.
> Ce dépôt et l'APK ne contiennent **aucun fichier de DX-Ball** : ni image, ni son, ni musique, ni tableau, ni programme. Sans une copie du jeu, l'application ne sert à rien. Merci de ne pas ajouter ces fichiers ici, même convertis.

*English: an unofficial Android engine for DX-Ball, written from scratch. It contains no file of the original game; you must supply your own copy. DX-Ball is (C) 1996-1998 Michael P. Welch.*

## Jouer

1. Si tu n'as pas DX-Ball, le premier bouton de l'application ouvre [cette page d'Abandonware France](https://www.abandonware-france.org/telechargement/18855/) dans l'application. Lances-y le téléchargement : le jeu est importé tout seul. Ce site est indépendant du projet. Sinon, copie sur le téléphone l'installateur d'origine de DX-Ball (par exemple `DXBall19.EXE`), ou le dossier du jeu installé sur PC (celui qui contient `Default.bds`). Une archive zip ou 7z de l'un ou de l'autre convient aussi, sans la décompresser.
2. Installe l'APK (Android 7 ou plus récent). Android demande d'autoriser l'installation depuis cette source.
3. Au premier lancement, choisis ce fichier ou ce dossier. L'installateur est lu, jamais exécuté. L'application copie les fichiers dans son espace privé ; elle n'utilise Internet que pour la page de téléchargement.

Les versions 1.07 et 1.09 de DX-Ball sont reconnues. Les sons de la 1.09 sont de meilleure qualité. L'extraction a été vérifiée avec l'installateur de la 1.09 ; pour la 1.07, choisis plutôt le dossier installé.

| Geste | Effet |
| --- | --- |
| Glisser le doigt | Déplacer la raquette |
| Toucher brièvement, ou poser un deuxième doigt | Lancer la balle, tirer |
| Garder le doigt posé | Tir continu, avec le pistolet |
| Retour | Pause, puis menu |

Une souris fonctionne aussi.

## Fidélité

Le code n'est ni copié ni décompilé de l'original. Les règles viennent du Readme du jeu et de l'observation de la version 1.09 en marche.

- **Mesuré sur l'original** : position et taille des briques et de la raquette, vitesse de départ et rebonds de la balle, points, briques à plusieurs coups, invisibles et explosives, chute des bonus, descente des briques, éclair sur la dernière brique, animations de couleurs, la plupart des sons.
- **Approché** : fréquence des bonus, effet exact des bonus de vitesse, de division et de traversée, vitesse des tirs, vies supplémentaires, son de certains bonus, comportement de la balle aux vitesses élevées.
- **Différent** : les textes du menu, et l'ajout d'un bouton pour changer de copie du jeu.

## Compiler

Avec Android Studio, ouvre le dossier : c'est un projet Gradle ordinaire (compilation par Gradle pas encore vérifiée).

Sans Android Studio, `build-apk.sh` produit un APK signé avec les outils d'Ubuntu ; le mode d'emploi est en tête du script.

- `app/src/main/java/.../core` : lecture des formats, règles, dessin et mixage, sans dépendance à Android.
- `app/src/main/java/...` : écran, tactile, son, musique et import.
- `app/src/test` : tests sur des fichiers fabriqués, sans rien de l'original. `Preview` joue tout seul sur un PC à partir d'un dossier DX-Ball.
