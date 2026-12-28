# NoCiv on Android

**Recommendation** — Keep one game and one Android app. Get the inherited 2D build into continuous testing first. Offer 3D as an option in the same app until it passes sustained tests on phones. Keep 2D available for recovery and for less capable devices.

## What worked on 28 December 2026

Tested a clean export of `e0d56c2f2` and a temporary experiment. The experiment is outside the project. The branch still builds the inherited 2D app.

| Check | Result |
|---|---|
| `./gradlew :android:assembleDebug :android:lintDebug` with JDK 25 and SDK platform 37 | Passed with 38 lint warnings and no errors. The 57 MiB debug APK identifies itself as Unciv 5.0.9, `com.unciv.app`. Its menu includes Multiplayer. |
| Shader compilation on Mesa software OpenGL ES | All ten program pairs compiled and linked with both the Low and regular switches after changing the header to GLSL ES 3.00 and supplying precision declarations. |
| Temporary 3D debug APK, 82 MiB | Android 14 x86_64 emulator, host graphics, OpenGL ES 3.1, 1560 × 720 landscape. Quickstart drew terrain, water, units, fog and the NoCiv interface. Tapping a tile and confirming moved a warrior. |
| Recovery | Home and return worked. After backgrounding, force-stopping and restarting, Resume loaded the autosave with the warrior in its new position. The unchanged 2D app also loaded that save. |

**Regression to investigate first.** In Quickstart as Ethiopia, move the warrior on turn zero, leave the settler without a city, then background the app and reload the autosave. The happiness display went from 12 before reload to 0 after reload in both renderers. Compare the calculated stats with the display before and after loading in a shared core test. The cause is still unknown.

The experiment used a separate application ID, requested libGDX `useGL30`, supplied the existing renderer through `AndroidGame`, and started directly on Low with idle animation off. It excluded the desktop sandbox and LWJGL, bypassed the desktop window focus check and changed shader headers. The existing classpath assets loaded from the APK. No rules or save format changes were needed.

The emulator used the computer's GPU. Two attempts to boot with software graphics crashed the emulator before app testing. Both APKs logged texture parameter errors on the working emulator. Recheck those on hardware. APK sizes are for debug builds with four CPU architectures.

## Small changes in order

1. **Give the app its own identity.** In [Android Gradle configuration](../android/build.gradle.kts) separate `applicationId` from the existing Kotlin namespace. Update the run task, label, icons, archive name and Android versioning. Share NoCiv's displayed version with [AppInfo](../core/src/com/unciv/AppInfo.kt). Preserve `UncivGame.VERSION` for save compatibility. Keep release signing credentials outside the repository. Test installing alongside Unciv and updating over a prior NoCiv build.
2. **Match desktop's offline scope.** Override `supportsOnlineMultiplayer` in `AndroidGame`. Remove the upstream app links, friend handling, notification worker and associated permissions from the Android launch path. Keep mod downloads and file import/export working. Build from clean sources because local desktop runs also use `android/assets` for player data.
3. **Test Android on every change.** The [current workflow](../.github/workflows/build.yml) unsets `ANDROID_HOME`. Keep that desktop job and add a separate SDK-enabled one for the two Gradle tasks above. Use a disposable emulator for launch, Quickstart, move, save, restart and reload. Also assemble the release variant before distribution. Check the packaged assets and native libraries.
4. **Share the renderer.** Keep [WorldMapRenderer3D](../core/src/com/unciv/ui/screens/worldscreen/worldmap/WorldMapRenderer3D.kt) as the contract. Extract the portable game renderer and its resources into a shared library depending on core, libGDX and gdx-gltf. Keep the existing `:renderer-3d` sandbox, desktop drivers and harness desktop-only. Both launchers can then use the shared library without pulling LWJGL into Android or graphics code into core or web. Pass in visibility from each launcher. Generate the desktop or ES header in `ShaderLibrary` and keep one shader body, model set and quality table.
5. **Make failures recoverable.** Before enabling 3D, test the ES context, shader programs and actual color/depth targets. Even Low uses floating-point scene and water buffers in [MapRenderer3D](../renderer-3d/src/com/unciv/renderer3d/render/MapRenderer3D.kt). Select Low before allocating resources. Stop frame requests in the background and rebuild GPU resources after context loss, including the raw overlay texture. Exercise the existing session fallback and offer a safe 2D start if the previous initialization crashed.
6. **Make a whole turn possible by touch.** Reuse map taps, pan, pinch and long-press movement. Give hover explanations, the decisions list and Shift selection touch equivalents. Start with landscape. Check small buttons, tutorial overlays, cutouts, Back, resizing and tablet layouts. Keep changes in shared widgets and layout rules.

## When to call 3D stable

- Finish a game on a physical phone. Include at least one Adreno and one Mali device across testing, a lower-memory device, and a tablet layout. Record OS, GPU, build and settings.
- Reuse the [crowded game benchmark](PERFORMANCE.md). A proposed starting target is 95% of moving-camera frames within 33.3 ms on Low after 30 minutes. Measure memory, heat, battery use, load time and next-turn delay. Keep idle animation off during the first trial.
- Test interruptions during loading, moves and end turn. Force graphics context loss and process death separately. Repeat loads and check that memory settles. Force 3D initialization and drawing failures and verify that 2D can continue the save.
- Round-trip a desktop save and a modded save. Verify units, cities, yields and happiness before and after loading. Check hotseat handoffs for hidden terrain or units from the previous player.
