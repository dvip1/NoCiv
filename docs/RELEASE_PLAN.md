# Release plan: a base others can build on

**Goal:** a small, beautiful, playable release of Unciv in 3D that strangers can download, and that artists, designers and programmers can add to.

**In one sentence:** the game you know from Unciv, with a 3D map and a desktop interface.

Written on 25 December 2026. Reviewed by Claude and by GPT 6.3 Astra. The claims about the code that the steps depend on were checked by reading it.

## Continue here

Last worked on: 27 December 2026.

- **Done:** steps 1 and 2, and the first half of [step 3](#step-3-one-great-turn).
- **Next, for the owner:** play one full game and write down what annoys.
- **Next, for whoever codes:** the five worst annoyances, once they are known. Steps 5 and 6 are done as far as code goes.
- **On each other computer:** run the benchmark once and add its results.
- **Still open:** a weak computer to test on, and the name NoCiv in the trademark registers.
- **On another computer:** clone `https://github.com/dvip1/NoCiv.git`, then `./gradlew :desktop:run`. It needs JDK 21 or newer (25 is in use here), and the Android SDK only for Android. Saves and settings don't come along: from the sources they are in `android/assets`. The branch `experimental` is only on the owner's laptop.
- **How we work:** large things in the main thread, small ones by helpers. Test windows run invisibly with `renderer-3d/dev/headless.sh` (Linux with GNOME's `mutter`), not on the owner's desktop. The checks are listed in [Design](DESIGN.md#checking-a-change). Speed counts a lot: 60 frames per second on weak computers, with code that stays simple.

## Scope

| In | After the first public post |
|---|---|
| 3D map, interface, speed on weak computers | Rules, AI, new mechanics, trade routes |
| Handmade 3D models by pull request | Mods that bring their own 3D models |
| Downloads for Linux (tested) and Windows (not tested) | 3D on macOS and Android |
| Single player and hotseat | Online multiplayer |

**Rule while this plan runs:** no new panel, option or feature unless it is listed here. Taking something away is always allowed.

## Decisions for the owner

| # | Question | Recommendation | Needed for |
|---|---|---|---|
| 1 | Is there a Windows computer to test on? | **Decided:** not needed. The first post says that it was only tested on Linux. | Done |
| 2 | May models be made by hand? | **Yes**, [this is how](3D_MODELS.md). | Done |
| 3 | May GitHub Actions run? | **Yes**, one workflow that builds and tests pull requests. | Done |
| 4 | Is work made with AI welcome from others? | Yes, if they say so, have tested it and can explain it. `CONTRIBUTING.md` says this now. | Step 7 |
| 5 | What does the app call itself? | **NoCiv.** Look it up in the trademark registers before step 7. | Done |

A weak computer is needed as well, see step 4: about 2017 to 2019, with graphics inside the processor. Borrowed or used is fine.

---

## Step 1: Clean and correct (done)

- The AI and rules work is parked on the branch `experimental`. It exists **only on the owner's computer**, so back it up.
- Computer players follow Unciv's rules again: they judge tiles by their actual yield, nothing is remembered for them, and equal interceptors are chosen at random. The unused setting `enhancedAi` is gone.
- Fixed: previews of improvements that took a building out of the queue or moved citizens, rivers and fresh water in what is shown as adjacent, an air sweep naming an interceptor nobody saw, an endless search if two buildings of a mod need each other, headless tests saving settings.
- Tests are named after what they check, commits use the owner's GitHub address, and the documents agree with each other.

**Different from Unciv on purpose, for the release notes:** AI players drop from a trade offer what they meant to drop. A building can be queued behind one it needs. Messages, yields, defense and roads leave out what is out of sight. Copies of a game no longer share settings and roads. There are orders for groups, and suggestions for a fair deal with the AI.

**Worth offering to Unciv:** the previews, the trade offers, the interceptor.

## Step 2: An app of its own (done)

- The app is called **NoCiv**, version 0.1.0. Name, version and links are in one place, `AppInfo.kt`, plus `appName` in `BuildConfig.kt`. For another name, also run `extraImages/make_branding.py` for the banner and rename the files in `desktop/linuxFilesForJar`.
- An installed game keeps everything in a folder of its own (`%APPDATA%/NoCiv`, `~/.local/share/NoCiv`, `~/Library/Application Support/NoCiv`), and never looks for saves in the home folder. Run from the sources, it still uses `android/assets`.
- Online multiplayer and the Discord status are off, and nothing links to Unciv's Discord, issues or e-mail any more. Unciv is credited on the About page and in crash reports. Its version number stays, as it says which saves can be read.
- 3D is on for new players. Everybody else keeps the map they had.
- `./gradlew :renderer-3d:newPlayerCheck` plays the built jar as a new player: 20 turns, with saves of "another game" in the home folder.

**Left as it is:** Unciv's texts and translations still say "Unciv" in the files, and our name is put in when they are shown. Mods are still found by Unciv's topics on GitHub. The Android version was not touched. The packaged Windows version is not tested, see step 6.

## Step 3: One great turn

Only first start, map, units, city, technology tree and end of turn.

1. **Take away (done).**

   | What | Decision |
   |---|---|
   | Turn recap | Removed. It repeated the messages at the right, and kept Unciv's popups for a new technology, wonder or golden age from showing. These are back. |
   | List of decisions (right click on "Next turn") | Kept. It crashed whenever there was something to decide, which is fixed. |
   | Panels for improvements and promotions beside the map | Kept, as the map stays in view. Letter keys work in there now, like in the full screen. Technologies that are far away are only on the full screen. |
   | Suggest a fair deal | Kept, but only there when trading with the AI. |
   | Where numbers come from | Kept, only on hover. |
   | Orders for groups | Kept, only there with Shift and click. |

   `gameHarness --turn` plays such a turn and takes pictures of all of these.
2. **Play one full game** into the late eras. Write down every annoyance with turn and screenshot. Fix nothing while playing. Then fix the five worst.

   The computer played whole games already (`gameHarness --whole-game`), with every popup and screen shown, from the first settler to a victory and from the Modern era on. Nothing crashed. What showed up:
   - [x] The progress of what a city builds pushed its picture and the X out of the panel.
   - [ ] With ten cities or more, messages fill the whole right side, mostly "has started working on". Is it one of the five?

**Done when:** you have finished a game, and the five worst annoyances are gone.

**Early look:** now show a 30-second clip on Unciv's Discord. Say what it is, that bugs come to you, offer the fixes from step 1, and ask one question: what looks confusing? This costs little and may change what comes next.

## Step 4: Fast on weak computers

The big investment. Everybody whose computer can't run it is a player and a possible contributor lost. Unciv is praised for running on anything, so this has to be good.

**Targets**, in the crowded late game of `gameHarness --late` (40 cities, 222 units), 95% of frames below 16.7 ms:

| Computer | Setting | Size |
|---|---|---|
| **Weak:** laptop of about 2017 to 2019, like Intel UHD 620 with 8 GB | Low | 1080p |
| **Usual:** Radeon 860M laptop, on mains power | High | 1440p |
| **Strong:** RTX 5060 Ti | Ultra | 1440p |

The oldest that can work at all has OpenGL 3.3 (Intel: about 2012). Below that, and whenever 3D fails, the game goes on in 2D as now.

**Where we are:** Radeon 860M on mains power, 95% of frames below, from [Performance](PERFORMANCE.md):

| Zoom | Low, 1080p | High, 1440p | Ultra, 1440p |
|---|---|---|---|
| near | 3.1 ms (was 9.5) | 13.2 ms (was 18.5) | 15.3 ms (was 23.3) |
| middle | 3.6 ms (was 9.2) | 14.6 ms (was 19.3) | 17.3 ms (was 26.2) |
| far | 4.7 ms (was 9.2) | 14.4 ms (was 19.6) | 17.1 ms (was 26.0) |

**High on the usual computer is there.** By its specifications a UHD 620 has roughly a seventh of the computing power, so Low at 1080p should need about 2 ms here. Its median is 2.0 to 2.6 ms now, was 7.6. That is a rough guide until there is a real weak computer.

### 1. Measure properly first

- [x] Benchmark with a chosen quality and size, 600 frames for each zoom, a moving camera, and median, 95% and worst frame
- [x] Time on the graphics card for each part (shadows, props, ground, water, smoke, final picture), separate from the processor and the driver
- [x] Time from "next turn" until you can play again, time to load, and memory. Old computers have slow processors, too.
- [x] Results go into [Performance](PERFORMANCE.md), with computer, date and commit
- [ ] Write down the numbers of all computers we have before changing anything: the laptop is done, the RTX 5060 Ti and the Windows computer are missing

### 2. Make Low really low

What each change brought is in [Performance](PERFORMANCE.md#what-helped-and-what-didnt).

- [x] Draw the 3D picture smaller than the window and enlarge it. Interface and texts stay sharp.
- [x] One shadow map instead of two, and never more than one drawn anew in a frame, at any quality
- [x] Fewer texture reads for ground and shadows
- [x] Without antialiasing, no copy of the finished picture
- [x] Fewer draw calls: all props of a kind at once, at any quality. Zoomed out about 225 instead of 1,770.
- [ ] Try it on a real weak computer. **Nothing more before that**, as the last two changes brought little.

If that isn't enough there: simpler models far away, also for units, which have only one level now. Near chunks first, so hidden pixels are skipped. Water without refraction. Smaller texture formats, for memory.

- [x] A Medium that is in the middle: 3D picture of 0.75, some smaller things only closer up

### 3. Choose the setting by itself

- [x] At the first start, measure for a moment and choose the quality. The player can change it, and it never changes on its own later. [How it works](PERFORMANCE.md#how-the-game-chooses-a-quality)
- [ ] Compare the choice with the benchmark on the other computers

### Keep it maintainable

- **One change at a time**, with numbers and pictures before and after. A change that gains less than 5% of the frame at the setting it is for goes out again, unless it makes the code simpler.
- **Quality is one table.** What a setting does is in `QualitySettings` and nowhere else. No special cases for a single graphics card, except for a proven driver bug with a link to it.
- **Shaders stay one source** with a few named switches, not a copy for each setting.
- **Low still looks good.** It is what many see first. If a saving makes the map harder to read, it's not worth it.
- **Fog of war and 2D** stay as they are.
- **Budgets for models** follow from this: triangles for a unit, a building, a prop. Step 5 gives them to artists.
- Run the benchmark before every release. More than 10% slower needs a reason.

**Done when:** all three targets are met on real computers. If two changes in a row gain less than 5% and a target is still missed, stop and decide: lower what Low shows, or accept the number. Don't go on polishing blindly.

## Step 5: A way in for artists

Mods with their own models would need safe loading, checks, memory handling and a change to how mods are downloaded. That is too much before anybody has asked for it. A pull request with one model is enough to start.

- [x] Any unit can be opened in Blender, changed and written for the game: `edit_unit.py`. Limbs are vertex groups, the colors of the nation are materials. Tried with all 88 units: opened and written unchanged, they are the same as before.
- [x] It says what is wrong: too many triangles, floating above the ground, no color of the nation, misspelled names
- [x] `sandbox --unit=swordsman` shows one unit walking and attacking
- [x] The guide: [Making a unit by hand](3D_MODELS.md)
- [ ] **One real model made by hand**, best by somebody who has not seen the code. Only then it is known whether the guide is enough.

**Done when:** somebody else can replace a model with that page alone.

## Step 6: Ready for visitors

1. **Downloads (built, not published):** from a fresh checkout, so that no saves or mods of yours get in:

       ./gradlew :desktop:dist :desktop:zipLinux64 :desktop:zipWindows64

   They are in `deploy`, about 160 MB each, with Java, license and credits. The one for Linux starts. The one for Windows was never started by anybody, so say so next to it.
2. **Automatic tests (done):** `.github/workflows/build.yml` builds and tests every pull request, and offers the game to try. Unciv's workflows, which publish and close issues, are gone. The first run passed, in 5 minutes.
3. **README (done)**, still without a clip. Once there is a download, "Play" has to name it.
4. **`CONTRIBUTING.md` (done)**
5. **Three issues (done):** [a warrior made by hand](https://github.com/dvip1/NoCiv/issues/1), [a sound for adding a unit to the queue](https://github.com/dvip1/NoCiv/issues/2), [does it run on Windows](https://github.com/dvip1/NoCiv/issues/3).

   - [ ] One pinned thread: "Play 100 turns and tell us the three worst annoyances."
6. **Three testers** play 30 minutes from the download without help. Fix what stops them.

**Done when:** those three got through, and somebody else built the game from the README.

## Step 7: Show it

1. Read each subreddit's rules on self-promotion and AI first. Start where Unciv players are, then r/4Xgaming. r/civ comes once the first complaints are fixed.
2. **The post:** 30 seconds of play, map and interface ([the clip](CLIP.md), done, on the owner's laptop in `~/Videos`). Download and source. **One** request: "I'm looking for people who make better unit models than I can."
3. Say plainly: made with a lot of AI help, played and maintained by you, based on Unciv. Only tested on Linux so far. No online multiplayer, and mods and macOS are hardly tested. Windows will warn about an unknown publisher.
4. **Keep the two weeks after free.** Answer within a day, merge the first good contribution quickly, publish one update that names those who helped.

**Worked if, after a month:** somebody else has had something merged, and people finish games. Stars don't count.

## After that

What people ask for decides. The likely candidates:

- **Mods with their own 3D models.** Needs limits on size, checked indices and attributes, paths that stay inside the mod, a fixed order when two mods replace the same unit, freeing memory, and falling back per unit. The mod download also has to know the folder `models3d`.
- **Android.** Unciv's app is still in the source, but without the 3D map, and so without the new interface, which only comes with it. An app with only the 2D map would need a name and id of its own (it still says "Unciv" and `com.unciv.app`, the id of the real Unciv) and a key to sign it. For 3D: shaders for OpenGL ES (they are written for `#version 330`), one call in `GameMapRenderer3D` that only exists on desktop, touch, an interface for small screens, and speed on phones.
- Online multiplayer, if Unciv's developers agree
- Color themes, fewer `Hud3D.isActive` checks (117 in 29 files; don't add new ones)
- The AI and rules work on `experimental`

## Risks

| Risk | Answer |
|---|---|
| Promising more than works | Say what is untested. Don't call it extensible before somebody has extended it. |
| Polishing forever | Each step has an end. When it is reached, go on. Step 4 is the largest, so it has targets in numbers and a rule for when to stop. |
| New features creep in | The scope table. Ideas go into an issue, not into the code. |
| Dismissed as made by AI | Be open about it, have played it, be able to explain the code, small commits from now on. |
| Merging Unciv's changes gets hard | Merge once a month, offer general fixes to them. |
