# Design: open points

What is wrong with the drawn screens (Penpot, "NoCiv, all screens"), to be fixed one by one. Written on 29 December 2026. Tick off what is done.

**First the [design language](#first-the-design-language), then the points.** Many of them disappear or change with it.

"Look D" means: solved in the drawn look "D. Brass and glass", but only on its two screens.

## First: the design language

**Decided on 31 December 2026:** the map table, as drawn in [the prototype](../prototype/RULES.md). It gets built by [this plan](REDESIGN.md), which also solves most of the points below.

The screens work, but look like a website: one navy material, thin lines, white symbols where pictures belong, and forms and lists instead of objects. Civilization V and VI are the owner's examples of what feels like a game. Take principles from them, never their art or ornaments.

- [ ] Choose a language. Proposed, not decided:

| Idea | In one line | Biggest risk |
|---|---|---|
| **Map table** (recommended) | You lean over a campaign table: wood at the edges, dark felt for information, bone tiles to press, your units as miniatures on a tray | Looks like a tavern |
| Survey atlas | A printed atlas that you fill in, from brush to satellite image | Paper and type are a website again |
| Living monument | The interface is built from what the era builds with: clay, marble, iron, steel | Six sets to draw, free art ends in 500 AD |
| Look D, as drawn | Brass, dark glass and round pictures | Close to Civilization VI |

- [ ] Test it with six pieces before any screen: unit tray, action tiles, turn button, technology card, one message, city label. On turn 29 and turn 246, at 1600x900 and 1280x720, next to look D.
- [ ] Then change [Design](DESIGN.md): it asks for flat panels and gold headings, which this replaces.

### Material from 0 A.D.

What it has, how to search it and its license: [Finding assets](ASSETS.md).

- **Good for:** pictures of ancient and classical technologies, ancient buildings, several wonders, animals, plants, sounds.
- **Not for:** almost anything after about 500 AD. Finished paintings next to our own renders look borrowed, and they run out in the middle of a game. Better to render the models with our camera and light.
- **Too heavy for the map:** its soldiers have about 1,270 to 2,900 triangles with weapon and shield, our limit is 1,000. Some large buildings have over 30,000. They have textures of their own, while our units share one.

## Hurts players

- [ ] 4\. The main button is too quiet. *Look D, but "End turn" isn't drawn there.*
- [ ] 5\. The four buttons for the large screens have no words and don't show when something waits. *Look D*
- [ ] 6\. The map never shows another empire's city, army or border, or where danger is.
- [ ] 7\. The city label is hard to read, has numbers without explanation that don't match the panels, and looks like another game. *Look D*
- [ ] 8\. Gold means five things: chosen, available, needs attention, heading, main button. *Look D has this, too.*
- [ ] 9\. The city screen has its main button and its exit in other places than the other screens.
- [ ] 10\. The build queue is hard to find, and to leave when it is full.
- [ ] 11\. Buying takes one press, with nothing against a slip.
- [ ] 12\. Nothing shows which empire is dangerous.
- [ ] 13\. "Why is my gold falling?" takes five steps and has no answer.
- [ ] 14\. News takes too much room, and its order changes between screens. *Partly look D, but not the crowded late game.*
- [ ] 15\. Ending a turn has three names and takes too many presses.
- [ ] 16\. The first minute is missing: the settler and the first city.
- [ ] 17\. Numbers of turns in the technology tree mean two things.
- [ ] 18\. Offers from other empires have no screen.
- [ ] 19\. Choices that can't be undone are already selected.
- [ ] 20\. The overview has eleven equal tabs, with Victory last.
- [ ] 21\. There are two designs for learning a technology.
- [ ] 22\. Nothing helps back into a game after a week.
- [ ] 23\. The large screens are flat, without map, color or a sense of place.
- [ ] 24\. Panels cover what they are about. At 1280x720 they cover nearly half of the late game (estimate).
- [ ] 36\. The same message is shown up to three times: "Pick a policy" in the goals, the news and the main button.
- [ ] 37\. "Attack" is where "Next unit" was, in the same color. Clicking through the units can start an attack.
- [ ] 38\. The movement range is too strong: the blue makes grass look like water and hides borders.
- [ ] 39\. "Save game" opens on an old save, with "Replace the save" on Enter. It should propose a new name.
- [ ] 40\. Title fonts lack letters. IM Fell English SC, as Google Fonts has it, covers Western Europe only. Cinzel (look D) covers Latin only. Russian, Greek, Chinese, Japanese, Korean, Persian and others need another one.

## Polish

- [ ] 27\. Going back has six names. "More settings" even has two buttons for it.
- [ ] 29\. Undo is easy to miss.
- [ ] 30\. Some icons have two meanings, in look D "Moves" and "Explore". "Load game" looks like waiting, "Continue" like undo.
- [ ] 31\. Check boxes and tabs differ between screens: at the left in "More settings", at the right in the options.
- [ ] 32\. Unit buttons change their place, and health has no number.
- [ ] 33\. Some locked policies don't say why.
- [ ] 34\. Prices of tiles are hard to read on sand.
- [ ] 35\. There are two main menus.
- [ ] 41\. The main menu's picture mixes knights, cannons, modern infantry and skyscrapers. One era and one thing to look at would be stronger.
- [ ] 42\. At the first start, "Load game" has nothing to load.
- [ ] 43\. The game menu centers its texts, the main menu doesn't. "Quit" is red although it saves first.
- [ ] 44\. "No barbarians" and "Raging barbarians" are two check boxes, but one choice.
- [ ] 45\. In the options, "Close" and "Done" do the same.
- [ ] 46\. The board "Game screen" is older than its variants: no arrow, no Space, and E instead of X for "Explore".
- [ ] 47\. Pictures of the map are stretched in "Load game", "Save game" and the upright game screen.

## Not drawn at all

- [ ] **Map:** zoomed out, yields of tiles, ships, aircraft, a unit in danger
- [ ] **City:** an empty one, a puppet, selling a building
- [ ] **Other empires:** first meeting, a refused trade, war declared on you
- [ ] **Outside the game:** losing, loading, a broken save, and the options for sound, language and controls

## Phones and tablets (later)

The [release plan](RELEASE_PLAN.md#scope) puts 3D on Android after the first public post.

- [ ] 1\. There is no arrangement for phones. Made smaller, buttons and texts are far too small.
- [ ] 2\. Eleven kinds of information only appear with a mouse.
- [ ] 3\. Moving, attacking and canceling by touch aren't drawn.
- [ ] 25\. The smallest buttons are too small for tablets.
- [ ] 26\. The keyboard on the screen would cover text fields.
- [ ] 28\. Texts say "click" and "computer" on touch devices.
