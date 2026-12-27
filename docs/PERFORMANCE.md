# Performance

How fast the game is, measured. What is to be done about it is in the [release plan, step 4](RELEASE_PLAN.md#step-4-fast-on-weak-computers).

## Measuring

    SIZE=2560x1440 renderer-3d/dev/headless.sh ./gradlew :renderer-3d:gameHarness -Pharness.args="--data-dir=/tmp/unciv-data --out=/tmp/benchmark --benchmark --window=2560x1440"

On Windows, or to see it, without the first two words and with `gradlew.bat`. The screen must be at least as large as the window. `--benchmark=Low,High` measures only those. It takes about 5 minutes for all four, and writes `benchmark.md` with the tables below and a `.csv` for each with every single frame.

It shows the crowded late game of `--late` (40 cities, 222 units), animated. The camera moves the same way every time: 480 frames of scrolling, then 120 of quick dragging, which needs new shadows all the time.

- **Median, 95%, Worst:** milliseconds from one finished frame to the next, by the clock of the graphics card. 60 frames per second are 16.7 ms.
- **Processor:** preparing a frame, including the driver. It works at the same time as the graphics card, so the slower of the two decides.
- **Parts:** what the graphics card needs for each, on average, as shadows are not drawn in every frame. "Copy" is the finished picture without water, copied for the water to refract, and smoothed. Low has no antialiasing and doesn't need it. "Final" puts all together.

**To compare fairly:**

- On mains power, with nothing else running, and the laptop on a hard surface.
- Laptops get hot and then slow down. There is a rest before each measurement, but runs in a row still differ by up to about 5%. So for a small gain run **before, after, before, after**, and compare the averages.
- Within one run, qualities and parts can be compared directly.

## Results

### Radeon 860M laptop

AMD Ryzen AI 7 350 (16 threads), Fedora 45, Mesa 26.3.2, Java 25, mains power, "balanced" profile. 27 December 2026, commit `dea8ae2c5`. Medium was measured again after it was changed on the same day.

| | 1920x1080 | 2560x1440 |
|---|---|---|
| Next turn until one can play, median (worst) of 7 | 0.7 s (1.0 s) | 0.8 s (1.1 s) |
| Start until the main menu | 1.4 s | 1.3 s |
| Loading the late game, until the map is complete | 0.8 s | 0.4 s |
| Memory: Java objects, altogether | 65 MB, 987 MB | 66 MB, 971 MB |

**1920x1080**

| Quality | Zoom | Median | 95% | Worst | Processor | Graphics card | Draw calls | Triangles |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Low | near | 2.02 | 3.07 | 9.97 | 1.31 | 2.01 | 145 | 1.01M |
| Low | middle | 2.07 | 3.59 | 5.97 | 1.45 | 2.02 | 177 | 1.06M |
| Low | far | 2.55 | 4.72 | 6.78 | 1.76 | 2.53 | 224 | 1.81M |
| Medium | near | 5.41 | 5.91 | 9.08 | 1.88 | 5.40 | 173 | 1.63M |
| Medium | middle | 5.23 | 5.77 | 7.20 | 2.19 | 5.22 | 216 | 1.44M |
| Medium | far | 5.93 | 6.87 | 9.12 | 2.86 | 5.92 | 268 | 2.35M |
| High | near | 8.45 | 9.00 | 9.45 | 2.03 | 8.45 | 171 | 1.61M |
| High | middle | 9.52 | 10.02 | 10.30 | 2.45 | 9.52 | 214 | 2.13M |
| High | far | 9.02 | 9.88 | 10.49 | 2.93 | 9.02 | 265 | 2.34M |
| Ultra | near | 10.28 | 11.00 | 11.83 | 2.17 | 10.27 | 171 | 1.62M |
| Ultra | middle | 11.88 | 12.54 | 12.95 | 2.66 | 11.87 | 214 | 2.13M |
| Ultra | far | 11.34 | 12.56 | 12.96 | 3.57 | 11.34 | 265 | 2.34M |

| Quality | Zoom | Interface | Shadows | Units | Props | Ground | Copy | Water | Effects | Final |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Low | near | 0.24 | 0.22 | 0.10 | 0.51 | 0.66 | 0.00 | 0.26 | 0.00 | 0.18 |
| Low | middle | 0.23 | 0.26 | 0.09 | 0.64 | 0.55 | 0.00 | 0.25 | 0.00 | 0.19 |
| Low | far | 0.25 | 0.38 | 0.14 | 0.82 | 0.69 | 0.00 | 0.33 | 0.00 | 0.19 |
| Medium | near | 0.23 | 0.69 | 0.20 | 1.54 | 1.51 | 0.41 | 0.39 | 0.00 | 0.20 |
| Medium | middle | 0.22 | 0.83 | 0.18 | 1.22 | 1.50 | 0.41 | 0.36 | 0.00 | 0.21 |
| Medium | far | 0.24 | 1.10 | 0.22 | 1.34 | 1.50 | 0.42 | 0.49 | 0.00 | 0.21 |
| High | near | 0.23 | 0.68 | 0.35 | 2.35 | 2.76 | 1.01 | 0.58 | 0.01 | 0.26 |
| High | middle | 0.22 | 0.99 | 0.30 | 1.94 | 3.62 | 1.08 | 0.68 | 0.01 | 0.26 |
| High | far | 0.25 | 1.08 | 0.34 | 2.06 | 2.90 | 1.07 | 0.73 | 0.00 | 0.26 |
| Ultra | near | 0.23 | 1.66 | 0.36 | 2.50 | 2.89 | 1.01 | 0.61 | 0.01 | 0.26 |
| Ultra | middle | 0.22 | 2.22 | 0.30 | 2.13 | 3.82 | 1.08 | 0.72 | 0.01 | 0.27 |
| Ultra | far | 0.24 | 2.38 | 0.34 | 2.23 | 3.08 | 1.07 | 0.76 | 0.00 | 0.26 |

**2560x1440**

| Quality | Zoom | Median | 95% | Worst | Processor | Graphics card | Draw calls | Triangles |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Low | near | 2.94 | 3.68 | 9.86 | 1.45 | 2.93 | 148 | 1.04M |
| Low | middle | 3.06 | 4.15 | 7.67 | 1.71 | 3.05 | 179 | 1.11M |
| Low | far | 3.52 | 5.38 | 6.20 | 2.13 | 3.51 | 226 | 1.86M |
| Medium | near | 7.49 | 8.01 | 8.36 | 2.15 | 7.49 | 174 | 1.65M |
| Medium | middle | 7.29 | 7.79 | 8.16 | 2.40 | 7.28 | 219 | 1.46M |
| Medium | far | 7.98 | 8.65 | 9.27 | 3.17 | 7.96 | 270 | 2.37M |
| High | near | 12.56 | 13.16 | 13.51 | 2.99 | 12.55 | 174 | 1.65M |
| High | middle | 13.99 | 14.59 | 15.24 | 4.16 | 13.99 | 218 | 2.19M |
| High | far | 13.38 | 14.40 | 14.77 | 4.77 | 13.38 | 268 | 2.41M |
| Ultra | near | 14.53 | 15.28 | 15.70 | 4.20 | 14.53 | 174 | 1.65M |
| Ultra | middle | 16.55 | 17.28 | 18.01 | 4.51 | 16.55 | 218 | 2.19M |
| Ultra | far | 15.79 | 17.10 | 17.71 | 4.76 | 15.78 | 268 | 2.41M |

| Quality | Zoom | Interface | Shadows | Units | Props | Ground | Copy | Water | Effects | Final |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Low | near | 0.39 | 0.23 | 0.12 | 0.70 | 0.95 | 0.00 | 0.38 | 0.00 | 0.31 |
| Low | middle | 0.39 | 0.28 | 0.12 | 0.85 | 0.92 | 0.00 | 0.37 | 0.00 | 0.32 |
| Low | far | 0.40 | 0.36 | 0.16 | 1.03 | 1.02 | 0.00 | 0.51 | 0.00 | 0.31 |
| Medium | near | 0.37 | 0.68 | 0.30 | 2.01 | 2.26 | 0.70 | 0.58 | 0.01 | 0.35 |
| Medium | middle | 0.37 | 0.82 | 0.26 | 1.58 | 2.35 | 0.69 | 0.56 | 0.00 | 0.36 |
| Medium | far | 0.39 | 1.11 | 0.29 | 1.73 | 2.21 | 0.72 | 0.74 | 0.00 | 0.35 |
| High | near | 0.38 | 0.70 | 0.55 | 3.31 | 4.25 | 1.74 | 0.95 | 0.01 | 0.45 |
| High | middle | 0.38 | 1.01 | 0.47 | 2.74 | 5.60 | 1.90 | 1.03 | 0.01 | 0.46 |
| High | far | 0.40 | 1.11 | 0.52 | 2.87 | 4.80 | 1.85 | 1.09 | 0.00 | 0.45 |
| Ultra | near | 0.39 | 1.70 | 0.57 | 3.51 | 4.44 | 1.74 | 0.97 | 0.01 | 0.45 |
| Ultra | middle | 0.39 | 2.27 | 0.48 | 3.00 | 5.84 | 1.90 | 1.09 | 0.01 | 0.46 |
| Ultra | far | 0.40 | 2.43 | 0.51 | 3.07 | 5.01 | 1.85 | 1.11 | 0.00 | 0.45 |

**Before "[make Low really low](RELEASE_PLAN.md#2-make-low-really-low)"**, commit `a90ca0374`, median / 95%. All its numbers are in the history of this file.

| Zoom | Low, 1080p | High, 1080p | High, 1440p | Ultra, 1440p | Draw calls |
|---|---|---|---|---|---|
| near | 7.57 / 9.47 | 11.02 / 12.71 | 16.44 / 18.52 | 20.27 / 23.32 | about 520 |
| middle | 7.56 / 9.19 | 11.45 / 14.07 | 16.81 / 19.31 | 20.20 / 26.24 | about 940 |
| far | 7.70 / 9.23 | 11.75 / 14.14 | 17.37 / 19.61 | 20.48 / 25.95 | about 1,750 |

### Still to be measured

- RTX 5060 Ti, Fedora
- Windows computer with a 12th generation i5
- A weak laptop of about 2017 to 2019

## What the numbers say

- **High at 1440p meets its target:** 95% of frames take at most 14.6 ms, of 16.7.
- **Low at 1080p needs 2.0 to 2.6 ms**, a third of what it did. That is about where it should be for a weak computer, but this is an estimate. Only a real one can tell.
- **Zoomed out is the slowest on Low**, for the graphics card and the processor. The slow frames are those with new shadows.
- **Medium is in the middle:** about 2.5 times as long as Low, and 0.6 times as long as High. It draws the 3D picture at 0.75 of the size, but keeps the full ground and both shadow maps, and is hard to tell from High.
- **A weak computer may still miss its target on Low.** If it is seven times as slow as this one, a typical frame takes 14 to 18 ms, but the slow ones 22 to 33 ms. These are the ones with new shadows while dragging the map quickly.
- **The processor** needs 1.3 to 5 ms. An old one may need several times that.
- **The first look at a place stutters:** one or two single frames of 10 ms on Low and up to 28 ms on Medium, only close up, and only after the start or a change of quality. No part of the picture accounts for it, so it probably is the driver moving models into graphics memory. Not proven.

### What helped, and what didn't

For Low at 1080p, median of near / middle / far:

| Change | Afterwards |
|---|---|
| Before | 7.57 / 7.56 / 7.70 |
| Smaller 3D picture (0.6), one shadow map, fewer texture reads, no copy without antialiasing, never two shadow maps in one frame | 3.41 / 3.13 / 3.77 |
| All props of a kind in one draw call (`PropLayer`) | 2.13 / 2.21 / 2.90 |
| Room for borders in forests made once on the processor, not for each corner of each tree | 2.03 / 2.08 / 2.55 |
| Shadows only drawn anew for units that move, not for those that come into sight | The same, but 95% when zoomed out 6.1 to 5.6 |

Tried and dropped: simpler light on props (0.1 ms).

### How the game chooses a quality

At the first start of a new player, `QualityChooser` draws the hand-made `FixtureMap` in the size of the screen where nobody sees it, from Low upwards, and stops at what is too slow. That takes about 1.5 s here, half of it for building the map.

That map is less crowded than a late game. The difference is about the same at every quality, 2.5 times what Low takes. So a quality is good enough if its time plus that is below 16.7 ms. On this laptop:

| | Low | Medium | High | Ultra | Chosen |
|---|---|---|---|---|---|
| 1920x1080, measured | 1.2 | 3.2 | 7.5 | 8.6 | |
| Late game expected / 95% in the benchmark | | 6.2 / 6.9 | 10.5 / 10.0 | 11.6 / 12.6 | Ultra |
| 2560x1440, measured | 1.8 | 5.0 | 11.4 | 12.6 | |
| Late game expected / 95% in the benchmark | | 9.5 / 8.7 | 15.9 / 14.6 | 17.1 / 17.3 | High |

`benchmark.md` says what would be chosen, so every new computer that is measured also shows whether this is right. It was only compared on this one so far.

### Texture reads for each pixel

Counted in the shaders, at least and at most. The most is only reached where everything comes together.

| Ground | Water | Props, units | Smoke | Final picture |
|---|---|---|---|---|
| 16 to 61, unexplored 6 to 7 | 32 to 45 | 12 to 22 | 0 to 6 | 2 |

- Shadows are 9 of these, or 18 where both shadow maps meet.
- These are for Medium and up. Low reads fewer: `SIMPLE` takes 4 instead of 9 for shadows and one texture for the ground, `ONE_SHADOW_MAP` leaves out the second.
- Setting the strength of shadows, clouds or foam to 0 hides them, but still reads the textures.
