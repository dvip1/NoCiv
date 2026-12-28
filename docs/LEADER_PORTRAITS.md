# Making a leader portrait in Blender

**Proposed art direction.** Treat each leader as a hand-painted miniature bust. Sculpt the head, shoulders and upper chest in Blender. Keep the editable model and render a square portrait for the game. The player should recognize the face and posture even at the size of a diplomacy greeting.

The [design references](DESIGN_REFERENCES.md) explain the tabletop approach. This is an art workflow proposal. NoCiv shows still portraits. The base game has one so far, of George Washington.

## What the game already does

A nation defines a `leaderName`. The interface looks for an image under `LeaderIcons/<leaderName>`. For Rome the key is `LeaderIcons/Augustus Caesar`. It uses the original name, including spaces and capitalization, regardless of the player's language or the leader's current title.

- [Diplomacy and introductions](../core/src/com/unciv/ui/screens/diplomacyscreen/LeaderIntroTable.kt) show a portrait at 100 × 100 interface units alongside the name and national emblem. Without a portrait the name and emblem still work. [Trade requests](../core/src/com/unciv/ui/screens/worldscreen/TradePopup.kt) use the same component.
- [Civilopedia](../core/src/com/unciv/ui/objectdescriptions/NationDescriptions.kt) asks for a 200-unit image. The [detailed nation picker](../core/src/com/unciv/ui/screens/newgamescreen/NationTable.kt) also uses this description.
- Both map modes share this interface. One image can serve both. A mod that uses the same leader name can share the image too. Two nations with the same leader name cannot select distinct portraits through this key alone.

The [unit exporter](3D_MODELS.md) is for figures on the map. It has different scale, material and movement constraints. A portrait needs no rig, game mesh export or change to the rules. A live 3D bust would require a new viewer in the interface, including lighting, camera, model loading and a fallback for systems without 3D.

## Faces for moods

Next to `George Washington.png` there can be more faces, named like `George Washington - Angry.png`. All are optional, and only AI leaders change theirs.

| File ends in | Shown when the leader |
|---|---|
| `- Angry` | is at war with you |
| `- Disdainful` | finds you unforgivable |
| `- Stern` | is your enemy |
| `- Doubtful` | sees you as a competitor |
| `- Concerned` | is afraid |
| `- Pleased` | is your friend or ally |
| `- Sad` | has been defeated |

A mod which replaces a portrait doesn't get the base game's faces for it; it brings its own.

## Make one first

Try **Augustus Caesar** for the first study. Then compare **Wu Zetian** and **Haile Selassie** in the same scene. Use the three to decide how much facial modelling, costume detail and paint texture remain visible. These are suggested studies, not a production order.

1. **Gather references.** Keep a short record of the historical objects, portraits or photographs you consulted. Separate contemporary evidence from later interpretations. If no reliable likeness survives, label your study as an interpretation. Look up clothing and headwear for the person and period. Avoid borrowing another game's character design.
2. **Block out the head.** Start with a sphere for the cranium, add the jaw, neck and shoulders, then establish the brow, cheekbones, nose and chin. Check the front, profile and three-quarter view. Blender Studio's [head sculpting lessons](https://studio.blender.org/training/stylized-character-workflow/2-head-sculpting/) and [base mesh notes](https://studio.blender.org/training/stylized-character-workflow/base-meshes/) are useful starting points.
3. **Build the likeness.** Work from the largest shapes down. Compare the forehead, jaw, nose profile, eye spacing and posture with the references. Try hiding the hair and clothing. If the heads look interchangeable, spend another pass on those proportions.
4. **Add the silhouette.** Keep hair, headwear, collars and other costume pieces as separate objects. Check the outline at a glance. A distinct hairline or shoulder shape often carries further than fine embroidery.
5. **Paint the bust.** Start with broad, matte colour areas. Use gentle variations in the paint and a few deliberate highlights. Keep the strongest contrast around the face. The interface already supplies the national emblem and name, so leave text, flags and frames out of the portrait.
6. **Set a shared camera and light.** Try an orthographic camera near eye level, with the head turned about 20 degrees. Use a broad area light above and to one side, a softer fill opposite it and enough separation to see dark hair against a dark panel. Keep the eyes at a consistent height. Leave a little transparent space around the silhouette, including tall headwear.
7. **Render.** Set a square output, enable [Film → Transparent](https://docs.blender.org/manual/en/latest/render/cycles/render_settings/film.html) and save as PNG with RGBA. Keep a 1024 × 1024 master for revision. Export a 256 × 256 copy for the game. Review at 100 and 200 pixels on light and dark backgrounds. Check the edges for halos.

Save a clean copy of the scene with the camera and lights for the next artist. Give each leader a separate editable file. Share the framing and materials across the set while varying facial structure, expression and posture. Keep the master files outside the game's image folders.

## Try the portrait without changing the base game

For a desktop run from source, put the exported PNG here, relative to the repository root.

```text
android/assets/mods/NoCiv Portraits/
└── Images/
    └── LeaderIcons/
        └── Augustus Caesar.png
```

1. Start the desktop game from source with `./gradlew :desktop:run`. The [desktop packer](../desktop/src/com/unciv/app/desktop/ImagePacker.kt) builds the mod's texture atlas at startup. Restart after replacing a PNG.
2. In **Mods**, select **NoCiv Portraits** and enable **Permanent audiovisual mod**. For a packaged desktop build, use the same folder structure under that installation's data directory instead of `android/assets`.
3. Look up Rome in the Civilopedia. Check a greeting or trade with Rome and compare a nation for which you supplied no image. Verify both 2D and 3D, including a small window.
4. If the portrait is missing, check the exact filename, the generated atlas entry and whether another visual mod supplies the same key. Disable the portrait mod to return to the default presentation.

For sharing, follow [Images and Audio](Modders/Images-and-Audio.md#adding-leader-portraits) for atlas files and [Contributing](../CONTRIBUTING.md) for licensing and attribution. The local mods folder is ignored by Git. Keep the editable artwork and source credits separately.

## Figures built by script

[Gandhi](../renderer-3d/assets-src/leaders/gandhi) is a whole figure. [George Washington](../renderer-3d/assets-src/leaders/washington/README.md) has sliders for emotions too. Both use the sculpting tools in `renderer-3d/assets-src/leaders/common`.

## Built-in roster

The [Vanilla ruleset](../android/assets/jsons/Civ%20V%20-%20Vanilla/Nations.json) has 25 named leaders. [Gods & Kings](../android/assets/jsons/Civ%20V%20-%20Gods%20%26%20Kings/Nations.json) includes those same 25 and nine more. A single set of 34 images covers both. Built-in city-states have no named leader. Mods may supply additional leaders.

| Civilization | Exact PNG filename | Rulesets |
|---|---|---|
| America | `George Washington.png` | Both |
| Arabia | `Harun al-Rashid.png` | Both |
| Austria | `Maria Theresa.png` | Gods & Kings |
| Aztecs | `Montezuma I.png` | Both |
| Babylon | `Nebuchadnezzar II.png` | Both |
| Byzantium | `Theodora.png` | Gods & Kings |
| Carthage | `Dido.png` | Gods & Kings |
| Celts | `Boudicca.png` | Gods & Kings |
| China | `Wu Zetian.png` | Both |
| Denmark | `Harald Bluetooth.png` | Both |
| Egypt | `Ramesses II.png` | Both |
| England | `Elizabeth.png` | Both |
| Ethiopia | `Haile Selassie.png` | Gods & Kings |
| France | `Napoleon.png` | Both |
| Germany | `Otto von Bismarck.png` | Both |
| Greece | `Alexander.png` | Both |
| Inca | `Pachacuti.png` | Both |
| India | `Gandhi.png` | Both |
| Iroquois | `Hiawatha.png` | Both |
| Japan | `Oda Nobunaga.png` | Both |
| Korea | `Sejong.png` | Both |
| Mongolia | `Genghis Khan.png` | Both |
| Persia | `Darius I.png` | Both |
| Polynesia | `Kamehameha I.png` | Both |
| Rome | `Augustus Caesar.png` | Both |
| Russia | `Catherine.png` | Both |
| Siam | `Ramkhamhaeng.png` | Both |
| Songhai | `Askia.png` | Both |
| Spain | `Isabella.png` | Both |
| Sweden | `Gustavus Adolphus.png` | Gods & Kings |
| The Huns | `Attila the Hun.png` | Gods & Kings |
| The Maya | `Pacal.png` | Gods & Kings |
| The Netherlands | `William of Orange.png` | Gods & Kings |
| The Ottomans | `Suleiman I.png` | Both |
