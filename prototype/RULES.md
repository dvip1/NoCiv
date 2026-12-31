# Rules of the look

It is a game, not a website. Everything on the screen is a thing that could lie on a captain's desk.

## Materials

- **Walnut boards with brass edges** carry everything. **Leather** is let in for information, **enamel** for what matters (blue: science and normal, violet: culture, red: war), **bone** for what is on.
- **Pale is on, dark is off.** The chosen key, the citizen at work, the known technology are pale. What is free, off or later is dark.
- **Round with a relief** is something to press. **Flat** signs only say whose something is or what it unlocks.
- Everything is a little worn. No strong shine, no gold everywhere. Real gold only for coins, and for what is most important at this moment.
- A glow only in a golden age.
- A **red** button only for what can't be undone.

## Never

- Dark cards with thin borders, tick boxes, input fields, drop-down lists, pills, gradients in rainbow colours, emoji, equal rows of tabs with eleven entries.
- Sentences that explain the interface ("Choose an item from the list"). Use the game's own words: Yields, Citizens, Resources.
- One sign for two meanings. The signs we have are fixed: apple food, hammer production, coin gold, flask science, note culture, dove faith.
- A row of many signs. Three or four, then three dots, and the rest behind them.
- Art, frames or ornaments of Civilization. Arrangement may be learned from it, nothing else. No faces made by a script, no portraits.
- Anything the game can't do. Look it up in the code (`core/src/com/unciv`) or in `data/rules.json`. Numbers must add up.

## Words

Short, plain, what a player says. Numbers explain themselves: "3 turns", not "3". A button that can't be pressed says why when you point at it. The rest of an explanation goes into the card that appears when you point.

That card is small and only appears if it says something new: the full name of a sign, what a number is made of, what a unit costs. Never what a button is for ("What the map shows", "Take it off"), never a name which is already written there.

## Arrangement

- The screen is 1600 x 900 points and is scaled. No letters under 14.5 points, normal is 16 to 18.
- A large screen uses `Screen` (`ui/screen.js`): title in the middle, the red X at the top right, Escape closes. The black strip at the top stays.
- One thing on every screen is the most important. It is the largest, or the only one with colour.
- What matters now is on the screen, the rest one click or one pointing away.
- Room at the edges: at least 12 points between words and the edge of their board, the same room on both sides.
- An empty state is a real state: say what will be there and how to get it, in one line.
