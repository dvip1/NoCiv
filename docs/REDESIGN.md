# The redesign: from the prototype into the game

## Work report

- Branch `redesign`, started at `origin/redesign` commit `81fad40e1` in a separate worktree.
- Established the desktop baseline and built `--look`. The first full run produced 82 named game captures. The parts gallery now has its own capture.
- The fixture uses an inland stretch of a seeded game with America on turn 29, Washington and New York, known rivals, and real ruleset data. The generated land and game values differ from the prototype.
- Baseline Gradle tests passed. The 3D screens, layout, city, turn, menus, and 2D screen harnesses reported zero failures.
- Added shared walnut, brass, leather, enamel and bone pieces, two Jost weights, and standard keys, levers, list rails, framed desks, pictures, badges and rings. Existing small, upright and 2D screens still use their existing material and fonts.
- Compared the parts gallery at 1600 × 900 and 1280 × 720 and exercised a key, a disabled key, a lever and a slider. The gallery uses live yields and diplomacy; some text spacing and lighting differ from the prototype.
- After the materials, the 2D screens and 3D menus harnesses reported zero failures. The 2D captures have visible fixture and animation variation; a pixel-identical final comparison is still pending.
- The late-game baseline used 140, 164 and 219 draw calls at near, middle and far zoom. After the parts it used 146, 169 and 223. The map run used 140, 163 and 218. After step 3 it used 139, 162 and 219. After step 5 it used 141, 164 and 220. After step 7 it used 140, 164 and 218. After step 8 it used 139, 161 and 219. After step 9 it used 138 and 220 (near/far). After step 10 it used 136 and 217 (near/far).
- Rebuilt the map’s top strip, shortcuts, tracker, known empires, three-news stack, turn dial, tile readout, map shelf, world map, city labels and unit flags with current game state.
- Rebuilt the unit panel (single, multi-unit group, city, spy), steel order discs with the More orders walnut board, the walnut combat forecast board (hiding the unit panel while open), and the Build and Promotion walnut drawers.
- Rebuilt the desktop city screen (`CityHud`) with the right walnut/dark-slate panel, growth emblem ring, 6-yield bar, Build/Buy/Queue/Specialists/Land modes, citizen focus discs, building detail & sell board, live minimap shelf, and prototype map citizen discs and tile purchase badges.
- Rebuilt Research (`ResearchDesk`) and Policies (`PoliciesDesk`) on framed leather and violet-leather desks with era header strips, brass prerequisite wires, painted/relief portraits, flat unlock icons, gold path step medals, luminous adopted/ready rims, quiet-branch walnut overlays, and the bottom ChoiceBar.
- Verified Research and Policies at 1600 × 900, 1280 × 720, `--stress` and `--late` with zero failures.
- Reviewed Steps 3–5 pairs with a fresh visual reviewer and fixed every UI finding: promotion descriptions now wrap cleanly without truncation, unit/city cycling and queue-reorder arrows use crisp vector icons, World Tracker turn counts have generous right margin, unaffordable Buy-mode rows dim with red cost, negative food uses legible coral text, the idle-citizen badge sits on a walnut board, Research step medals clear tech titles while locked techs dim properly, and Policies 5-column labels fit without collisions with aligned "With all five" baselines and brass quiet-row medallions.
- Reviewed seven map pairs with a fresh visual reviewer. The revision adds a news rail, tighter city plaques, a muted cartographic palette and darker parchment. The minimaps still lack the prototype's etched compass and trapezoidal viewport.
- Kept the map's existing visible-territory, movement, attack, and city-border renderer overlays, Golden Age land lighting, and standard Settler founding via the Found City order disc (without touching `renderer-3d`).
- Rebuilt start-of-turn news (`TurnNews` expandable walnut board), waiting progress (`WaitingGlass` brass-ringed nation emblem on the turn dial), event popups (`EventBoard` in `AlertPopup` covering all `AlertType`s with framed paintings, brass nameplates, unlock rows, tech quick-pick, and two-step choice medals), and small popups (`Popup`, `ConfirmPopup`, `ToastPopup`, `AskTextPopup`).
- Verified Step 6 (`turn`, `turn-wait`, `event`, `event-wonder`, `event-captured`, `event-choice`) at 1600 × 900, 1280 × 720, `--stress`, `--turn`, and Gradle unit tests with zero failures.
- Rebuilt Diplomacy, City-State diplomacy, War declaration, active Trade (`DiplomacyDesk` / `DiplomacyParts` in `DiplomacyScreen`), and incoming trade offers (`TradeOfferDesk` in `TradePopup`) on framed brown-leather desks with hanging nation/city-state banners (brass-rimmed heraldic medallion fallback for other city-states and mods; no leader portraits), top-aligned known-empires rail, brass opinion/influence gauges with gold-gift hover previews, red-leather war consequences board, and animated brass scales with clickable trade objects.
- Verified Step 7 (`diplomacy-nobody`, `diplomacy-egypt`, `diplomacy-greece`, `diplomacy-japan`, `diplomacy-war`, `diplomacy-citystate`, `trade`, `trade-offer`) at 1600 × 900, 1280 × 720, `--stress`, `--turn`, `--late`, `--2d --screens`, and Gradle unit tests with zero failures.
- Rebuilt Step 8 outside-of-game screens: Main menu (`MainMenuDesk` on captain's desk with cast-brass title and live/first-game preview), In-game menu (`GameMenuBoard` walnut modal keeping top strip bright), Saved games (`SavesDesk` two-shelf Load/Save/Empty cabinet with engraved brass nameplate & autosave drawer), New game (`NewGameDesk` + `WorldPainter` 3-page Your empire / The world / Rules desk keeping all rules, mods, and multi-player controls reachable), Options (`OptionsDesk` 5-page Display/Sound/Game/Keys/Language walnut cabinet with brass rotary dials, physical QWERTY rebinding keyboard, live translated preview, and full legacy fallback), and Loading / Hotseat handover (`LoadingDesk` & `PlayerReadyDesk`).
- Reviewed all 16 Step 8 pairs (plus Steps 6–7 spot checks) with a fresh visual reviewer and fixed findings: centered walnut desk header titles, synced `Size of everything` slider ticks with `ScreenSize`, muted disabled `Reset` keys, muted antique enamel nation medallions with legible contrast across all 30+ civs (including Japan/Aztecs/Mongolia), fixed bottom-bar map-size consistency and active hex selection outline, wrapped Game option labels, upgraded Options Keys keycap spacing/padding/wrapping, sculpted the Language city plaque, zoomed `title-first` terrain, strengthened loading quote scrim, and kept the top strip un-dimmed behind the game menu.
- Verified Step 8 (all 16 states at 1600 × 900, 9 key states at 1280 × 720, `--late`, `--2d --screens`, and `:tests:test :renderer-3d:test`) with zero failures.
- Rebuilt Step 9 large screens: Religion (`ReligionPickerDesk` for Pantheon/Found/Enhance + `ReligionOverviewDesk` for world religions), Great People (`GreatPeopleDesk` for progress, free-person picker, and breakdown), Spies (`SpyDesk` for the sealed pre-Renaissance desk and active espionage assignment/coup/recall), and Victory & Votes (`VictoryDesk`, `VictoryEnding` with turn-history graph, and `VoteDesk` for diplomatic ballots & results).
- Verified all 13 Step 9 states at 1600 × 900, 1280 × 720 `--stress`, `--late`, `--2d --screens`, and `:tests:test :renderer-3d:test` with zero failures.
- Rebuilt Step 10 empire overview (`EmpireDesk` in `EmpireOverviewScreen` with 8 round page discs plus Religion/Projects support): Cities (`CitiesEmpirePage`), Units (`UnitsEmpirePage`), Statistics (`StatisticsEmpirePage` with live brass balance scales & Golden Age ring), Politics (`PoliticsEmpirePage` with fog-of-war-safe circular relation wires), Trades (`TradesEmpirePage` with hanging banners & parchment sheets), Wonders (`WondersEmpirePage` gallery wall + Natural Wonders), Resources (`ResourcesEmpirePage` shelves), and News (`NewsEmpirePage` open red-leather ledger book).
- Verified all 12 Step 10 states at 1600 × 900 and 1280 × 720 `--stress` (15 cities, 40 notifications, long names), plus `--late`, `--2d --screens`, and `:tests:test :renderer-3d:test` with zero failures.
- Steps 0–10 are complete and pushed; Steps 11–12 (Civilopedia, Mods, and final verification across sizes/languages/whole-game) remain.
- The owner played steps 0–7 and found three things, all changed since: what appears on pointing is now a small card (`HoverCard`) in the look of the prototype and only appears if it says something new; the signs of yields, resources and improvements lie on the land (`GroundSign`, `prototype/make/ground.py`); the flat map can't be chosen any more, it only remains where a computer can't show the 3D map (`--2d` when starting, also for tests).
- `--look=point-map,point-city,point-research,point-policies` rests the mouse on things and checks that the card stays small. Pictures without a mouse never showed the large ones.
- A code review of steps 0–7 against the old screens found 20 differences in what can be done, 19 of them are fixed. In the city: a click on a tile says what it is and locks its citizen, a tile with a price opens Buy land, several tiles at once, specialists automatic or by hand, all citizen focuses, taking away what is being built, every currency, all keys. City-states: who protects them, all bonuses, asking before a pledge ends, and what they think of paying tribute. Learned technologies tell their effects, captured cities what each choice means, fortified units carry a shield. The one left on purpose: several selected units have no common orders, as in the prototype.
- `--late` prints which code draws how often. On the owner's computer steps 0–7 take 162, 195 and 250 draw calls, now it is 162, 196 and 255. The numbers further up were measured elsewhere.
- No questions for the owner at this point.

The owner likes the look of the prototype. This branch (`redesign`) builds it into the game, screen by screen. It is not part of the next release and is only merged when the owner says so.

**The prototype is the design.** Where it differs from [Design](DESIGN.md) or [the open points](DESIGN_ISSUES.md), the prototype is right.

| What | Where |
|---|---|
| How every screen has to look, 1600 x 900 | [`prototype/pictures/`](../prototype/pictures): `map.jpg`, `city-buy.jpg` … |
| Rules of the look. Read them first | [`prototype/RULES.md`](../prototype/RULES.md) |
| Which file draws what | [`prototype/README.md`](../prototype/README.md), `prototype/screens/index.js`, `pictures/parts.jpg` |
| Positions, sizes, colours, words, what appears on pointing | the code of the screen in `prototype/screens`, `hud`, `ui`. Exact points, nothing to guess |
| Pictures and pieces | `prototype/art`, where they come from in [`SOURCES.md`](../prototype/art/SOURCES.md) |
| Numbers of the example | `prototype/data`. **In the game every number comes from the game**, never from there |

To click through it: `cd prototype && python3 server.py`, then http://localhost:8150/#map.

## Where it stands

*Whoever works on this keeps this part up to date with every commit, so that anybody can go on from here.*

- **Now:** steps 0–10 are implemented and verified. [Cities](redesign/empire-cities.jpg), [units](redesign/empire-units.jpg), [late units](redesign/empire-units-late.jpg), [statistics](redesign/empire-statistics.jpg), [politics](redesign/empire-politics.jpg), [trades](redesign/empire-trades.jpg), [late trades](redesign/empire-trades-late.jpg), [wonders](redesign/empire-wonders.jpg), [late wonders](redesign/empire-wonders-late.jpg), [resources](redesign/empire-resources.jpg), [late resources](redesign/empire-resources-late.jpg), and [news](redesign/empire-news.jpg).
- **Next:** step 11, books and boxes (`CivilopediaScreen` and `ModManagementScreen`).

## How to work

1. One step after the other. Within a step: build it, take its picture, put it **next to the picture of the prototype**, fix what differs, test, commit, push, tick it off here.
2. A screen is done when somebody who sees both pictures says "the same design", its buttons do what they did before, and nothing on it is made up.
3. The game has more cases than the example: long names, 15 cities, 40 messages, no gold, other languages, mods with things nobody drew. The arrangement must hold. A thing without a picture gets its game icon as a relief, like in the prototype.
4. Whatever the game could do before must still be possible, if need be one click deeper.
5. Better one screen that is right than three that are nearly right. What only looks half good is left as it was, and noted under "Left out".

## On a rented computer

Tried on a clean Ubuntu 24.04 with 8 processors and no graphics card: 71 seconds to build, 50 seconds for 20 pictures of the screens.

    renderer-3d/dev/cloud_setup.sh
    env -u ANDROID_HOME -u ANDROID_SDK_ROOT ./gradlew :desktop:classes :renderer-3d:testClasses
    SIZE=1600x900 renderer-3d/dev/software.sh ./gradlew :renderer-3d:gameHarness "-Pharness.args=--data-dir=/tmp/data --out=/tmp/shots --screens --quality=Low"
    ./gradlew :tests:test :renderer-3d:test :desktop:classes --parallel --continue

- `--quality=Low` always: it only changes the map, and drawing is slow without a graphics card. Speed can't be judged there, only counted (`--late`).
- `SIZE` is the screen, `--window=1280x720` the window in it.
- Each run needs a `--data-dir` of its own when two run at once. Not more than two.
- If Maven Central refuses because of too many requests, wait or use Google's mirror in an init script of the user, not in the repository.

### Comparing the game with the prototype

Use an empty data directory and an empty output directory for each run. The commands below worked on the Fedora workstation using the isolated Mutter session. On a rented machine, use `software.sh` instead of `headless.sh`.

    run_dir=$(mktemp -d)
    SIZE=1920x1080 ALSOFT_DRIVERS=null XDG_DATA_HOME="$run_dir/xdg" renderer-3d/dev/headless.sh ./gradlew :renderer-3d:gameHarness "-Pharness.args=--data-dir=$run_dir/data --out=$run_dir/shots --quality=Low --look=map,city"
    python3 prototype/make/compare_game.py "$run_dir/shots" "$run_dir/pairs" map city

Plain `--look` tries all the picture names and writes `look-missing.txt` alongside the PNGs. Add `--window=1280x720` for a smaller window and `--stress` for 15 cities, 40 notifications and a long city name. The comparison script uses the matching checked-in pictures and keeps each JPG under 300 KB.

## Technical ground rules

- **Only while `Hud3D.isActive`.** The 2D map, other skins, and small or upright windows (`MenuFrame.isFor`) keep what they have. Phones and tablets come later.
- **Pictures:** what the game needs goes to `renderer-3d/resources/interface/`, which is in the desktop jar, but not in Android or the web. `:core` reads it with `Gdx.files.internal("interface/…")` and falls back to the painted `PanelShape` if it isn't there. They are made from `prototype/art` by one script (`prototype/make/to_game.py`), so that a changed picture is one command. Copy only what is used.
- **libGDX can't read WebP.** The script turns it into PNG, or into JPG where nothing is transparent.
- **Small pieces and signs in atlases** of at most 2048 x 2048 with mip maps (they are shown at 22 to 98 points). **Large pictures** (desk, wood, paintings, banners) one by one, loaded when their screen opens and disposed of when it closes.
- **Stretched pieces** are nine-patches. Their slices are in `prototype/ui/pieces.css`: pixels are twice the points, and most reach 2 points outside of their box. Shadows are drawn into the piece or lie outside of the bounds, as `PanelShape` does it now.
- **Sizes:** the prototype counts in points on 1600 x 900. The stage of the game has other sizes, by window and by the option for the size of the interface. Convert in one place, so that "Large" (what the harness uses) looks like the pictures at 1600 x 900, and the other sizes scale from there. In 1280 x 720 letters shrink less than the rest (`#stage.small` in `tokens.css`).
- **Letters:** Jost, `prototype/art/font/Jost-Medium.ttf` and `Jost-Regular.ttf`. Java can't choose the weight of the variable `Jost.ttf`. It has no Greek, Arabic, Chinese, Japanese or Korean, and only part of Vietnamese, so other letters must come from the fonts of the system as now (`DesktopFont.findFallbackFont`), at a fitting size. A font chosen in the options or by a mod wins.
- **Texts** go into `template.properties` once, and get translated with `.tr()`. Reuse the game's words where they exist. No text inside of pictures.
- **Blur** (map behind the menu and behind events): draw the map once, small, and stretch it. Not a blur in every frame.
- **Shared parts first.** The parts of the prototype (`ui/*.js`) become as many classes in `hud3d/`, with the same names. A screen only puts them together. If a screen is arranged altogether differently, it gets a new file, chosen in one place; no `if (Hud3D.isActive)` all over the old one.
- **Rules of the game, saves, AI and the code of the map stay as they are.** Fog of war: a screen only shows what `CivView` and the old screen showed.
- **Fast:** no new textures or objects in every frame, few texture changes. `gameHarness --late` counts draw calls and time on the processor: note it before step 1 and after each large step. Not more than 10% worse.

## Steps

In the order in which a player sees things. Stopping after any of them must leave a game that works.

### 0. Prepare
- [x] Build and run all tests before changing the game. This run used Fedora and `headless.sh`; `cloud_setup.sh` is for Debian or Ubuntu.
- [x] Pictures of today: `--screens`, `--layout`, `--city`, `--turn`, `--menus`, and `--2d` with `--screens`. The local baseline is in `/tmp/nociv-baseline.xANlTO`. The 2D pictures are compared at the end: **they must not have changed.**
- [x] A new harness option `--look[=map,city,…]` creates game PNGs with the reference names. The first full run captured 82 of the 86 states. The missing states are reported explicitly. A script puts the two pictures side by side.

### 1. The parts
- [x] `to_game.py`, loading, fallback
- [x] Letters and colours (`ui/tokens.css`)
- [x] Board, Well, Note, Nameplate, Heading, Picture (`ui/board.js`)
- [x] Button with its reason when it can't be pressed, Close, Keys (`ui/button.js`)
- [x] Disc, Symbol, Good, Amount, Nation (`ui/disc.js`), Round and Ring that fills (`ui/ring.js`), Thing with an installed game icon for missing artwork (`ui/thing.js`)
- [x] Lever, Slider, Bar, Scroll, Across (`ui/control.js`), rows (`ui/row.js`), medals (`ui/medal.js`)
- [x] Screen: the framed desk with title and X (`ui/screen.js`), ChoiceBar (`ui/choice.js`), and hover text through the game's tooltip system (`ui/hover.js`)
- [x] The shared-parts gallery and the [comparison](redesign/parts.jpg). Map labels, unit badges and banners belong to their screen steps.
- [x] Existing panels, check boxes and sliders use the shared materials in supported windows. Legacy lists retain their arrangement until rebuilt.

### 2. The map (`screens/map.js`, `hud/`)
- [x] Black strip at the top: `WorldScreenTopBar*`
- [x] Round buttons for the large screens, three dots for the rest: `Launcher3D` in `Tracker3D.kt`, `TechPolicyDiplomacyButtons`
- [x] World tracker: `Goals3D` in `Tracker3D.kt`
- [x] Empires with their lamp, at the top right
- [x] News: `NotificationsScroll`. Three, then three dots; no matter how many there are
- [x] The large round button: `NextTurnButton`. All actions of `NextTurnAction`, golden age, waiting. Opens the same menus as now
- [x] Small map with its shelf, what the map shows, the world map: `Minimap*`, `MapOverlayToggleButton`
- [x] The land you point at: `TileInfoTable`
- [x] City labels: `CityTable`, `CityButton`. Badges of units: `ui/unit.js`
- [x] Arrangement: `HudLayout3D`

### 3. Units (`screens/units.js`)
- [x] Panel and orders: `UnitTable`, `UnitActionsTable`, `SummaryPresenter`. Several units, spies and cities, too
- [x] The forecast of a fight: `BattleTable`
- [x] What a worker can build, promotions: `ImprovementDrawer`, `PromotionDrawer`

### 4. The city (`screens/city.js`)
- [x] Panel, what it can build, what it builds: `CityScreen`, `CityProductionPanel`, `CityStatsTable`, `ConstructionInfoCard`
- [x] Buying, the queue, specialists and buildings, land
- [x] Citizens on their land: `CityMapHolder` and the tile groups of the city

### 5. Science and culture
- [x] Research: `TechPickerScreen`, `TechButton`
- [x] Policies: `PolicyPickerScreen`

### 6. What comes up
- [x] Start of a turn and waiting (`screens/turn.js`)
- [x] Events (`screens/event.js`): `AlertPopup`, every `AlertType`. Those without a picture in the prototype get the closest one
- [x] All other small windows: `Popup`, `ConfirmPopup`, `ToastPopup`, `AskTextPopup`

### 7. Other empires
- [x] Diplomacy: `DiplomacyScreen`, `MajorCivDiplomacyTable`, `CityStateDiplomacyTable`. Banners for all, no portraits
- [x] Trade and offers: `TradeTable`, `OfferColumnsTable`, `OffersListScroll`, `TradePopup`

### 8. Outside of the game
- [x] Main menu: `MainMenuScreen`. Menu in the game: `WorldScreenMenuPopup`
- [x] Saved games: `LoadOrSaveScreen` and its two screens
- [x] New game: `NewGameScreen`, `GameOptionsTable`, `MapOptionsTable`, `NationPickerPopup`. Every setting of today stays reachable
- [x] Options: `OptionsPopup` and its pages
- [x] Loading and the next player: `LoadingScreen`, `PlayerReadyScreen`

### 9. The other large screens
- [x] Religion: `PantheonPickerScreen`, `ReligiousBeliefsPickerScreen`, `ReligionOverviewTab`
- [x] Great people: `GreatPersonPickerScreen`, `GreatPersonPointsBreakdownPopup`
- [x] Spies: `EspionageScreen`
- [x] Victory, vote, won and lost: `VictoryScreen*`, `DiplomaticVotePickerScreen`, `DiplomaticVoteResultScreen`

### 10. Your empire (`screens/empire/`)
- [x] The frame with the round buttons: `EmpireOverviewScreen`
- [x] Cities, units, statistics, politics, trades, wonders, resources, news: the `…OverviewTab`s

### 11. Books and boxes
- [ ] Civilopedia: `CivilopediaScreen`, all its categories, also for mods
- [ ] Mods: `ModManagementScreen`

### 12. The end
- [ ] Every screen once more next to the prototype, in 1600 x 900 and 1280 x 720, a look at 2560 x 1440
- [ ] German and Russian for long words and other letters, one language written from right to left or in Chinese for the fallback
- [ ] 2D, small and upright windows as before
- [ ] A whole game played by the computer (`--whole-game`), hotseat, `newPlayerCheck`, all tests
- [ ] [Credits](Credits.md) name every picture that is now in the game. [Design](DESIGN.md) describes the new look
- [ ] Code and pictures nobody uses any more are gone

## Not now

- Leader portraits, the map editor (it gets the new material, nothing else), online multiplayer, phones and tablets
- Paintings for later eras. The reliefs are used there
- Anything the prototype shows that the game can't do yet. Known: words for the outcome of a fight ("Victory likely"), a window for a new era, a window for ruins, pictures of saved games. If one is easy without touching rules or saves, do it. Otherwise leave it out and note it
- Pictures from a generator, new models, new sounds

## Left out

*What was left as it was, and why.*

- The world and inset maps use the existing navigable map geometry. Compass engraving and the tapered footprint are pending. The prototype's atlas artwork contains fictional geography.
- World terrain, border effects, and reachable-area geometry use the existing renderer. Changing those fell outside the interface work.
- New-era and ruins event pictures have no dedicated popups in the original game. The harness records them as unavailable.

## Questions for the owner

*Only what somebody else can't decide.*
