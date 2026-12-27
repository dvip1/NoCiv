# Making a unit by hand

All units were made by a script, and look like it. You can replace any of them with your own, made in [Blender](https://www.blender.org) 5.3 or newer. They are seen from above and are small on the screen, so a clear outline counts more than details.

## In four steps

You need this repository (see [Contributing](../CONTRIBUTING.md)), Blender, and Java 21 or newer. From the main folder:

1. **Open a unit.** This makes `renderer-3d/assets-src/units/swordsman.blend` from the generated one. A wrong name lists all there are.

       blender --python renderer-3d/assets-src/edit_unit.py -- swordsman

2. **Change it, or delete it and make a new one** in the same file. Save.
3. **Write it for the game.** This says what is wrong, if anything is.

       blender --background --python renderer-3d/assets-src/edit_unit.py -- --export swordsman

4. **Look at it.** It walks and attacks, a bit closer than in the game. Then play with it.

       ./gradlew :renderer-3d:sandbox -Psandbox.args="--unit=swordsman"
       ./gradlew :desktop:run

To send it, make a pull request with the `.blend` file, the `.glb` file in `renderer-3d/resources/models3d/units`, and a picture from step 4. Add yourself and the license to [Credits](Credits.md): your own work, under CC BY 4.0 or CC0.

To get the generated unit back, delete these two files.

## Rules

- **Size:** as large as the one you started with, in meters. It stands on the ground at height 0 in the middle, and faces the front view (-Y).
- **Triangles:** at most 1,000 for a soldier, 1,500 for a rider, 2,500 for machines and ships. There are up to six soldiers on a tile, and hundreds of units on a map.
- **Large heads, hands and weapons.** Thin things vanish from above.
- **No glossy or glowing materials**, and calm colors.

All visible objects are used, with their modifiers. Hide what is only for reference.

## Colors

| Material | In the game |
|---|---|
| `Nation` | The main color of the nation. **Every unit needs some**, so one can see whose it is. |
| `Nation 2` | Its second color |
| `Own colors` | What was painted, see below |
| Any other | Its "Base Color", if that is a plain color. This is the easiest way for something new. |

Shadows in corners are added in step 3, so don't paint them.

**With texture:** all units share one picture, `renderer-3d/resources/textures3d/props.png`, with fields for cloth, metal, planks and so on. No other textures are possible. Place faces on it with the UV map `Texture`, and tint them with the color attribute `Color`. What has neither gets no texture. New shapes in Blender bring a UV map of another name, which is ignored.

## Movement

There is no skeleton. What moves is marked with a vertex group of a certain name, with full weight. The game turns it as a whole, so let parts overlap at the joints.

| Vertex group | For |
|---|---|
| `Left leg`, `Right leg` | People |
| `Diagonal legs 1`, `Diagonal legs 2` | Horses: front left with back right, and the other two |
| `Arm` | The right arm with sword, spear or the string of a bow. It turns around the right shoulder. |
| `Both arms` | Both arms and the gun they hold |
| `Barrel` | What recoils |
| `Thrower` | The arm of a catapult or trebuchet |
| `Flag` | Cloth in the wind |
| `Rotor` | What spins around the middle of the unit |

Keep shoulders and axles where they are in the generated unit. How a unit attacks and how many stand on a tile is in `UnitMotion.kt` and `UnitModel.kt`.

## Not possible yet

Buildings, trees and wonders by hand (they are made by the other scripts in `renderer-3d/assets-src`), models in mods, and units the game doesn't have.
