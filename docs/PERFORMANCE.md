# Performance

How fast the game is, measured. What is to be done about it is in the [release plan, step 4](RELEASE_PLAN.md#step-4-fast-on-weak-computers).

## Measuring

    SIZE=2560x1440 renderer-3d/dev/headless.sh ./gradlew :renderer-3d:gameHarness -Pharness.args="--data-dir=/tmp/unciv-data --out=/tmp/benchmark --benchmark --window=2560x1440"

On Windows, or to see it, without the first two words and with `gradlew.bat`. The screen must be at least as large as the window. `--benchmark=Low,High` measures only those. It takes about 5 minutes for all four, and writes `benchmark.md` with the tables below and a `.csv` for each with every single frame.

It shows the crowded late game of `--late` (40 cities, 222 units), animated. The camera moves the same way every time: 480 frames of scrolling, then 120 of quick dragging, which needs both shadow maps in every frame.

- **Median, 95%, Worst:** milliseconds from one finished frame to the next, by the clock of the graphics card. 60 frames per second are 16.7 ms.
- **Processor:** preparing a frame, including the driver. It works at the same time as the graphics card, so the slower of the two decides.
- **Parts:** what the graphics card needs for each. "Copy" is the finished picture without water, copied for the water to refract. With antialiasing it also gets smoothed there. "Final" puts all together.

**To compare fairly:**

- On mains power, with nothing else running, and the laptop on a hard surface.
- Laptops get hot and then slow down. There is a rest before each measurement, but runs in a row still differ by up to about 5%. So for a small gain run **before, after, before, after**, and compare the averages.
- Within one run, qualities and parts can be compared directly.

## Results

### Radeon 860M laptop

AMD Ryzen AI 7 350 (16 threads), Fedora 45, Mesa 26.3.2, Java 25, mains power, "balanced" profile. 27 December 2026, commit `a90ca0374`.

| | 1920x1080 | 2560x1440 |
|---|---|---|
| Next turn until one can play, median (worst) of 7 | 1.1 s (1.5 s) | 1.1 s (1.5 s) |
| Start until the main menu | 1.5 s | 1.7 s |
| Loading the late game, until the map is complete | 1.5 s | 1.7 s |
| Memory: Java objects, altogether | 69 MB, 939 MB | 69 MB, 1,022 MB |

**1920x1080**

| Quality | Zoom | Median | 95% | Worst | Processor | Graphics card | Draw calls | Triangles |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Low | near | 7.57 | 9.47 | 24.94 | 2.27 | 7.47 | 528 | 1.90M |
| Low | middle | 7.56 | 9.19 | 12.90 | 2.76 | 7.50 | 917 | 2.65M |
| Low | far | 7.70 | 9.23 | 9.65 | 3.52 | 7.70 | 1,772 | 3.64M |
| Medium | near | 9.67 | 11.43 | 13.02 | 2.39 | 9.36 | 522 | 1.88M |
| Medium | middle | 9.69 | 12.27 | 14.47 | 2.92 | 9.68 | 948 | 2.73M |
| Medium | far | 9.90 | 12.26 | 12.68 | 3.81 | 9.90 | 1,773 | 3.64M |
| High | near | 11.02 | 12.71 | 14.26 | 2.44 | 10.82 | 523 | 1.88M |
| High | middle | 11.45 | 14.07 | 14.74 | 3.16 | 11.43 | 950 | 2.73M |
| High | far | 11.75 | 14.14 | 14.69 | 4.23 | 11.75 | 1,769 | 3.64M |
| Ultra | near | 14.34 | 18.14 | 20.71 | 2.72 | 14.00 | 522 | 1.88M |
| Ultra | middle | 14.99 | 21.03 | 21.91 | 3.73 | 14.99 | 947 | 2.73M |
| Ultra | far | 15.21 | 20.73 | 21.59 | 5.06 | 15.21 | 1,743 | 3.58M |

| Quality | Zoom | Interface | Shadows | Units | Props | Ground | Copy | Water | Effects | Final |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Low | near | 0.23 | 0.91 | 0.20 | 2.22 | 1.86 | 0.55 | 0.57 | 0.01 | 0.26 |
| Low | middle | 0.22 | 1.59 | 0.17 | 1.42 | 2.43 | 0.56 | 0.63 | 0.01 | 0.27 |
| Low | far | 0.24 | 2.01 | 0.21 | 1.79 | 1.79 | 0.55 | 0.66 | 0.00 | 0.26 |
| Medium | near | 0.24 | 1.68 | 0.31 | 2.63 | 2.26 | 0.70 | 0.59 | 0.01 | 0.26 |
| Medium | middle | 0.23 | 2.36 | 0.28 | 2.08 | 3.00 | 0.73 | 0.70 | 0.01 | 0.27 |
| Medium | far | 0.25 | 2.81 | 0.31 | 2.30 | 2.30 | 0.71 | 0.70 | 0.00 | 0.26 |
| High | near | 0.24 | 1.71 | 0.37 | 3.16 | 2.80 | 1.01 | 0.63 | 0.01 | 0.26 |
| High | middle | 0.23 | 2.43 | 0.33 | 2.53 | 3.75 | 1.08 | 0.73 | 0.01 | 0.27 |
| High | far | 0.25 | 2.91 | 0.39 | 2.78 | 3.02 | 1.07 | 0.73 | 0.00 | 0.26 |
| Ultra | near | 0.24 | 4.44 | 0.39 | 3.46 | 2.98 | 1.01 | 0.67 | 0.01 | 0.26 |
| Ultra | middle | 0.23 | 5.52 | 0.34 | 2.80 | 4.00 | 1.08 | 0.78 | 0.01 | 0.27 |
| Ultra | far | 0.25 | 5.89 | 0.40 | 2.98 | 3.21 | 1.07 | 0.76 | 0.00 | 0.26 |

**2560x1440**

| Quality | Zoom | Median | 95% | Worst | Processor | Graphics card | Draw calls | Triangles |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Low | near | 11.49 | 13.56 | 28.37 | 2.59 | 11.23 | 508 | 1.92M |
| Low | middle | 11.78 | 13.36 | 17.42 | 3.22 | 11.65 | 902 | 2.68M |
| Low | far | 11.75 | 13.20 | 13.51 | 3.97 | 11.75 | 1,729 | 3.59M |
| Medium | near | 14.55 | 16.24 | 18.05 | 2.84 | 13.98 | 508 | 1.92M |
| Medium | middle | 14.41 | 17.15 | 18.41 | 3.37 | 14.34 | 930 | 2.76M |
| Medium | far | 14.56 | 17.01 | 17.64 | 4.50 | 14.56 | 1,759 | 3.65M |
| High | near | 16.44 | 18.52 | 20.57 | 3.03 | 15.77 | 502 | 1.90M |
| High | middle | 16.81 | 19.31 | 20.21 | 3.94 | 16.79 | 932 | 2.76M |
| High | far | 17.37 | 19.61 | 23.04 | 5.01 | 17.37 | 1,729 | 3.59M |
| Ultra | near | 20.27 | 23.32 | 25.53 | 3.02 | 18.82 | 507 | 1.92M |
| Ultra | middle | 20.20 | 26.24 | 27.65 | 4.10 | 20.17 | 933 | 2.76M |
| Ultra | far | 20.48 | 25.95 | 27.05 | 5.53 | 20.48 | 1,729 | 3.59M |

| Quality | Zoom | Interface | Shadows | Units | Props | Ground | Copy | Water | Effects | Final |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Low | near | 0.39 | 0.95 | 0.32 | 3.21 | 3.12 | 0.99 | 1.00 | 0.01 | 0.45 |
| Low | middle | 0.39 | 1.78 | 0.26 | 2.10 | 3.95 | 1.01 | 1.08 | 0.01 | 0.46 |
| Low | far | 0.40 | 2.24 | 0.30 | 2.61 | 3.24 | 0.97 | 1.07 | 0.00 | 0.45 |
| Medium | near | 0.40 | 1.77 | 0.53 | 3.96 | 3.74 | 1.23 | 1.08 | 0.01 | 0.45 |
| Medium | middle | 0.39 | 2.63 | 0.46 | 2.97 | 4.80 | 1.29 | 1.16 | 0.01 | 0.46 |
| Medium | far | 0.41 | 3.08 | 0.51 | 3.30 | 4.01 | 1.25 | 1.14 | 0.00 | 0.45 |
| High | near | 0.41 | 1.87 | 0.61 | 4.41 | 4.44 | 1.74 | 1.12 | 0.01 | 0.45 |
| High | middle | 0.40 | 2.63 | 0.52 | 3.56 | 5.83 | 1.90 | 1.17 | 0.01 | 0.46 |
| High | far | 0.41 | 3.12 | 0.60 | 3.82 | 5.06 | 1.85 | 1.17 | 0.00 | 0.45 |
| Ultra | near | 0.40 | 4.74 | 0.62 | 4.75 | 4.62 | 1.74 | 1.14 | 0.01 | 0.46 |
| Ultra | middle | 0.40 | 5.79 | 0.53 | 3.80 | 6.04 | 1.91 | 1.23 | 0.01 | 0.46 |
| Ultra | far | 0.41 | 6.15 | 0.59 | 3.99 | 5.22 | 1.86 | 1.17 | 0.00 | 0.45 |

### Still to be measured

- RTX 5060 Ti, Fedora
- Windows computer with a 12th generation i5
- A weak laptop of about 2017 to 2019

## What the numbers say

- **The graphics card decides**, at every quality. The processor needs 2 to 6 ms. An old one may need several times that, most of all when zoomed out, with about 1,750 draw calls.
- **High at 1440p misses its target** by about 3 ms: 95% of frames take up to 19.6 ms.
- **Low at 1080p needs about 7.6 ms**, and should come down to about 2.
- **Drawing the 3D picture smaller helps most, but is not enough.** From 1080p to 1440p there are 1.8 times as many pixels, and Low takes 1.5 times as long. So about 2.4 ms don't depend on the size, mostly shadows and shapes. With half the width and height, Low would still need nearly 4 ms. This is a calculation, not a measurement.
- **On Low, ground, props and shadows** take about three quarters of the time.
- **Shadows on Ultra** take 4 to 6 ms, more than twice those of High.
- **The first look at a place stutters:** single frames of 20 to 28 ms, only the first time and close up. The cause is not known yet.

### Texture reads for each pixel

Counted in the shaders, at least and at most. The most is only reached where everything comes together.

| Ground | Water | Props, units | Smoke | Final picture |
|---|---|---|---|---|
| 16 to 61, unexplored 6 to 7 | 32 to 45 | 12 to 22 | 0 to 6 | 2 |

- Shadows are 9 of these, or 18 where both shadow maps meet.
- No shader has switches yet. Setting the strength of shadows, clouds or foam to 0 hides them, but still reads the textures.
