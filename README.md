# 🟠 DX-Ball Engine for Android

**English** · [Français](README.fr.md)

**Play DX-Ball, the 1996 Windows brick breaker, on your Android phone, with your own copy of the game.**

### [⬇️ Download the APK](https://github.com/MrSamafu/dx-ball-android/releases/latest) · [What's new](CHANGELOG.md) · [Report a bug](https://github.com/MrSamafu/dx-ball-android/issues)

| | |
| :---: | :---: |
| ![Main menu with the list of bonuses](docs/menu.png) | ![First board, with two bonuses falling](docs/board-1.png) |
| ![Fourth board](docs/board-4.png) | ![Board 41, with a bonus falling](docs/board-41.png) |

*Pictures drawn by this engine from a copy of DX-Ball 1.09. Game art © 1996-1998 Michael P. Welch.*

> [!IMPORTANT]
> **Unofficial project**, not linked to the authors of the game. DX-Ball is © 1996-1998 Michael P. Welch.
> Neither this repository nor the APK contains any file of DX-Ball: no graphics, sound, music, board or program. The game art appears only in the screenshots above. Please do not add game files here, even converted ones.

## Install

1. Download the APK of the [latest version](https://github.com/MrSamafu/dx-ball-android/releases/latest) on your phone (Android 7 or later).
2. Open it. Android asks you to allow installs from this source.
3. On first launch, give the app your copy of DX-Ball:

| You have… | Tap… |
| --- | --- |
| Nothing yet | **Download DX-Ball**: a [page of Abandonware France](https://www.abandonware-france.org/telechargement/18855/) opens. Start the download, and the game imports itself. |
| The original installer (`DXBall19.EXE`), or a zip or 7z | **Choose the installer, zip or 7z** |
| The folder of the game installed on a PC | **Or choose the DX-Ball folder** |

The installer is read, never run. The files stay in the app's private storage, and the app uses the internet only for the download page. Abandonware France is not part of this project.

DX-Ball 1.07 and 1.09 both work; 1.09 has better sounds. Reading the installer was checked with 1.09 only: for 1.07, choose the installed folder.

The app speaks English and French.

## Controls

| Gesture | Effect |
| --- | --- |
| Drag a finger | Move the paddle |
| Tap, or touch with a second finger | Release the ball, shoot |
| Keep the finger down | Shoot continuously, with the shooting paddle |
| Back | Pause, then menu |

A mouse works too. The **GAME FILES** button of the menu lets you change to another copy of the game.

## How close is it to the original?

The engine is written from scratch in Java, without copying or decompiling the original. Its rules come from the game's Readme and from watching version 1.09 run.

- **Measured on the original**: size and position of bricks and paddle, start and bounces of the ball, points, kinds of bricks, falling bonuses, falling bricks, lightning on the last brick, colour animations, most sounds.
- **Approximate**: how often bonuses appear, the exact effect of the speed, split and thru-brick bonuses, bullet speed, extra lives, the sound of some bonuses, the ball at very high speed.
- **Different**: the texts of the menu.

Did you spot a difference? [Tell us](https://github.com/MrSamafu/dx-ball-android/issues).

## Credits

**DX-Ball**, the original game, according to its Readme:

- **Michael P. Welch**: author ([his classic DX-Ball page](https://classic.blitwise.com/Scorched_Reality/index.html), [BlitWise, his company](https://blitwise.com))
- **Seumas McNally**: 3D graphics ([Longbow Games, his studio](https://longbowgames.com/dx-ball))
- **Sarah Welch**: board design
- Music and sound effects from the public domain

DX-Ball is based on **MegaBall**, the Amiga game by **Ed and Al Mackey**.

If you like DX-Ball, support its authors: Michael P. Welch's newer games are at BlitWise, and the sequel by Longbow is on Steam as [DX-Ball 2: 20th Anniversary Edition](https://store.steampowered.com/app/922400/DXBall_2_20th_Anniversary_Edition/).

**Android port**: [MrSamafu](https://github.com/MrSamafu), with Claude Code.

## For developers

With Android Studio, open the folder: it is an ordinary Gradle project (the Gradle build has not been checked yet).

Without Android Studio, `build-apk.sh` makes a signed APK with Ubuntu's tools; how to use it is explained at the top of the script. The published APKs are made this way.

| Folder | Contents |
| --- | --- |
| `app/src/main/java/…/core` | File formats, rules, drawing and mixing, with no dependency on Android |
| `app/src/main/java/…` | Screen, touch, sound, music, download and import |
| `app/src/test` | Tests on made-up files, with nothing from the original |

`Preview`, among the tests, plays by itself on a PC from a DX-Ball folder.
