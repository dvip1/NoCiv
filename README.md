# NoCiv

A free, open source, turn-based strategy game about building an empire, from the first settlers to the space age, on a **3D world map**. It is a fork of [Unciv](https://github.com/yairm210/Unciv) with the same rules, saves and mods, and a new map and interface for the desktop.

![Cities, improvements and resources around a capital](/docs/images/readme-map.jpg)

- A landscape with hills, mountains, rivers, forests and seas, where cities grow and change with their era and region
- Units as small groups of figures that march, fight and fall
- An interface made for a large screen and a mouse, which explains its numbers
- Runs on modest computers: it chooses its quality by itself, and has a classic 2D map as well

| | |
|---|---|
| ![City styles](/docs/images/city-styles.jpg) | ![Unique units](/docs/images/unique-units.jpg) |
| ![World wonders](/docs/images/wonders-0.jpg) | ![Units attacking](/docs/images/battle-b.jpg) |

## Play

There is no download yet. With [git](https://git-scm.com) and Java 21 or newer (a JDK, such as [Temurin](https://adoptium.net)), it takes three lines:

```bash
git clone --depth 1 https://github.com/dvip1/NoCiv.git
cd NoCiv
./gradlew :desktop:run
```

On Windows, the last one is `gradlew.bat :desktop:run`. If you had Unciv settings there already, turn the 3D map on under Options, Graphics.

**This is an early version.** It has only been tested on Linux so far. It should run on Windows, and macOS only has the 2D map. The 3D map needs OpenGL 3.3, which computers since about 2012 have. Single player and hotseat only, no online multiplayer. Please [report](https://github.com/dvip1/NoCiv/issues) what doesn't work, and whether it does on your computer.

## Help

| You are good at | Start here |
|---|---|
| **3D models** | The units were made by a script, and look like it. [Replace one with your own](/docs/3D_MODELS.md), with Blender and no code. |
| **Playing** | Play 100 turns, and [tell us](https://github.com/dvip1/NoCiv/issues) the three worst annoyances. |
| **Programming, design, sound** | [CONTRIBUTING.md](/CONTRIBUTING.md) |

## Credits and license

The game is the work of [Yair Morgenstern and the Unciv contributors](https://github.com/yairm210/Unciv/graphs/contributors); [their README](/docs/UNCIV_README.md) tells more about it. NoCiv adds the 3D map and the interface, which were made with a lot of help from AI. Like Unciv, it is licensed under the [Mozilla Public License 2.0](/LICENSE). Textures, sounds and music come from open sources, listed in [Credits](/docs/Credits.md).

NoCiv has nothing to do with the makers of Unciv, nor with Firaxis or 2K. Please report problems here, not to Unciv.
