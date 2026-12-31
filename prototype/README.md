# NoCiv prototype

The whole interface as pages in the browser: http://localhost:8150

| Look at | Address |
|---|---|
| The game, from the map on | `#map`, then click like a player |
| All screens as small pictures | `#all` |
| Every part, with its file | `#parts` |

In the repository of the game this folder is only the design: nothing here is part of the build. `pictures/` has every screen in full size. How it gets into the game: [docs/REDESIGN.md](../docs/REDESIGN.md). Start it with `python3 server.py`.

Or in the background: `systemd-run --user --unit=nociv-prototype --working-directory=$PWD python3 $PWD/server.py` in this folder. The page reloads when you save a file. There is nothing to install and nothing to build.

## I want to change …

| What | Where |
|---|---|
| a colour or the size of letters | `ui/tokens.css` |
| a number, a name, who is at war, the colour of an empire | `data/game.js` |
| what one screen shows (saves, spies, wonders …) | its file in `data/`, named at the top of the screen's file |
| one thing on the map, for example the tracker | its file in `hud/` |
| what is round the map, on every map screen | `hud/map-view.js` |
| a whole screen | its file in `screens/`, the pages of your empire in `screens/empire/` |
| how every button, board, ring or list looks | its file in `ui/`, see `#parts` |
| the picture of one technology, unit, building … | put it into `art/pictures/`, name it in `OWN` in `ui/thing.js` |
| a sign the game has not, or has badly | draw it in `make/own_signs.py`, name it in `OWN_RELIEF` in `ui/thing.js` |
| the banner of an empire | its line in `make/banners.sh` (13 seconds each) |
| wood, brass, leather, enamel | `make/pieces.py`; its first lines say how to render each |
| the signs on the land of the game's map | `make/ground.py`, from the goods and the flat signs |
| which screens exist | a line in `screens/index.js` and a file in `screens/`; a way to it, for example in `hud/more.js` |

**You don't know which file?** Press **E** on any screen and point at the thing: it tells you its name and its file. You can also move it with the mouse or the arrow keys, and change its words. What you change there is kept in `data/edits.json` until somebody writes it into the file.

## How a file looks

Every part is one file with its look and its code together. Positions are points on a screen of 1600 x 900:

    <${Board} x=4 y=90 w=342 h=210 screws="tr br">
      <${Well} kind="enamel-blue" x=8 y=32 w=326 h=84> … <//>
    <//>

It is React in the browser without a build step (Preact and htm, `vendor/`).

`go('city/buy')` opens a screen, `back()` goes to where the player came from. What the player does is remembered in `play` (`data/game.js`) until the page is loaded again: end a turn on the map, and it is turn 30.

## Checking

    python3 make/look.py --all            errors, missing pictures, words cut off or too small, on every screen
    python3 make/look.py city click:1340,870 shot:/tmp/a.png
    make/shot.sh /tmp/pictures map city   pictures; SIZE=1280,720 in front for a small window
    make/overview.sh                      new small pictures for #all

The rules of the look are in [RULES.md](RULES.md). Where the pictures come from: [art/SOURCES.md](art/SOURCES.md).
