# Finding assets

Before you make or download a picture, model or sound, see whether there is one already. The script and its list are not in Git (`scripts/` is ignored), so this only works on the owner's computer:

    python3 scripts/find_asset.py granary
    python3 scripts/find_asset.py war elephant --kind model
    python3 scripts/find_asset.py hammer --sheet /tmp/hammer.png

It searches three places, in the order in which you should prefer them:

1. **The game:** everything in Git, also the models inside of the `.glb` files.
2. **Checked matches:** `scripts/0ad_matches.json` lists 704 things of our game (technologies, units, buildings, resources, policies, leaders, music and more) with the best file from 0 A.D., or says that there is none. `good` shows the thing itself, `acceptable` only something close.
3. **`assets_staging/`:** 14,104 files of 0 A.D., and any other folder put there. Names mislead, so look at the pictures with `--sheet` (needs Pillow).

Nothing found? Try another word, then make it: 3D models with the scripts in `renderer-3d/assets-src`.

## The staging folder

`assets_staging/` is not in Git and must never be. Without it the first two places still work.

| What | Where |
|---|---|
| Models, pictures | `0ad_repo/binaries/data/mods/public/art/` |
| Music, sounds | `0ad_repo/binaries/data/mods/public/audio/` |
| List of all files, previews | `0ad_browser/catalog.json`, `0ad_browser/previews/` |
| How to download it again, license | `0ad_browser/SOURCE_LICENSE.md` |

To browse it: `python3 -m http.server 8770 --bind 127.0.0.1` in `assets_staging`, then open `http://127.0.0.1:8770/0ad_browser/`.

A new source gets a folder of its own there, with a note on where it is from and its license. The script then finds it.

## Using a file from 0 A.D.

- Its folders `art` and `audio` are CC BY-SA 3.0. Name Wildfire Games in [Credits](Credits.md) with links to their site and the license, and keep changed files under the same license. Don't use its folder `gui`, which is GPL code.
- A building is put together from several files: follow the actor (`art/actors/….xml`), not a single `.dae`.
- It covers the ancient and classical eras well, the medieval era partly, and almost nothing later.
- For the map, count the triangles first. Its soldiers have about 1,270 to 2,900 with weapon and shield, our limit is 1,000.
- We don't use its frames, buttons and emblems of civilizations.

## Keeping it current

Found a better match, or that one is wrong? Change its line in `scripts/0ad_matches.json`. If the script misses a word, add it to `SAME` in `scripts/find_asset.py`.
