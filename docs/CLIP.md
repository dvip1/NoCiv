# The clip

30 seconds for showing the game to others. Everything in it is the game itself, drawn picture by picture, so it is smooth on any computer. The battles are set up, the scenes with the interface are from a game played by the computer.

It needs `ffmpeg`, and about 5 minutes:

1. **A game to show the interface with.** It saves the last ten turns. Take one before the end of the game.

       renderer-3d/dev/headless.sh ./gradlew :renderer-3d:gameHarness -Pharness.args="--data-dir=/tmp/clip/played --out=/tmp/clip/pictures --whole-game=115 --radius=20"

2. **Film the scenes.** Any of them can be left out: `--clip=sea`.

       renderer-3d/dev/headless.sh ./gradlew :renderer-3d:gameHarness -Pharness.args="--data-dir=/tmp/clip/data --out=/tmp/clip/scenes --clip=interface,old,modern,sea,flight --save=/tmp/clip/played/SaveFiles/Autosave-Rome-115"

3. **Cut them,** with sounds and music. Order, lengths and texts are at the top of the script.

       renderer-3d/dev/clip.py /tmp/clip/scenes NoCiv.mp4

The scenes are in `Clip.kt`, the camera and mouse with them. The music is the Polonaise in C minor by Chopin from the game, in the public domain.
