# Contributing

Thank you for looking at this! Small changes are welcome right away. For anything larger, please open an [issue](https://github.com/dvip1/NoCiv/issues) first, so no work is lost.

## What fits

- **Yes:** how the game looks, sounds and feels. The 3D map, models, the interface, speed on weak computers, making things easier to understand, and fixing what is broken.
- **Better in [Unciv](https://github.com/yairm210/Unciv):** rules, the AI, mods, Android and translations of the game itself. What is improved there comes to us, too.
- **Not now:** new panels, options and rules. Depth should come from fewer and clearer things, not from more ([Simplicity](docs/SIMPLICITY.md)).

## Build and test

You need a JDK, 21 or newer. The whole history is 1.4 GB, so leave it out:

    git clone --depth 1 https://github.com/dvip1/NoCiv.git
    ./gradlew :desktop:run
    ./gradlew :tests:test :renderer-3d:test :desktop:classes --parallel --continue

In IntelliJ IDEA or Android Studio, open the folder. Run from the sources, the game keeps saves and settings in `android/assets`.

## Where things are

| To change | Look at |
|---|---|
| A unit's model | [Making a unit by hand](docs/3D_MODELS.md), no code needed |
| The 3D map: ground, water, cities, movement | `renderer-3d`, and its [README](renderer-3d/README.md). `./gradlew :renderer-3d:sandbox` shows it without a game. |
| Panels, menus, colors | `core/src/com/unciv/ui`, mostly `screens/worldscreen/hud3d`, and [Design](docs/DESIGN.md) |
| Sounds | `renderer-3d/assets-src/make_sounds.py` and `Soundscape.kt` |
| Speed | [Performance](docs/PERFORMANCE.md) says how to measure |
| What is planned | [Release plan](docs/RELEASE_PLAN.md) |

## Pull requests

- **One thing at a time**, with a sentence on why.
- **With a picture** if it can be seen, also of a small window. Everything has to keep working in 2D, with old saves and with mods.
- **Fog of war never leaks:** show only what the player may know.
- New texts go into `android/assets/jsons/translations/template.properties`.
- Tests run by themselves on every pull request, and offer the finished game to try.

## Models, pictures, sounds and music

Your own work, or something with an open license that allows changing and sharing it (CC0, CC BY, CC BY-SA). Add who made it, where it is from and its license to [Credits](docs/Credits.md). Nothing from other games. Say so if AI made any of it.

## Code made with AI

Much of NoCiv was, so of course you may use it. Say so in the pull request, try the change yourself in the game, and be able to explain it. Whoever sends it is responsible for it.
