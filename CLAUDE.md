# NoCiv

A fork of [Unciv](https://github.com/yairm210/Unciv) with a 3D world map and a new interface for desktop.

**On this branch (`redesign`): the new interface**, step by step in [docs/REDESIGN.md](docs/REDESIGN.md). Nothing that isn't in there. The design is [prototype/](prototype/README.md), its rules are in [prototype/RULES.md](prototype/RULES.md). The first release goes on in `renderer-3d`.

This file holds rules and links only. Details go in `docs/`.

## Always

- 2D mode, existing saves and mods keep working.
- 3D code lives in `:renderer-3d`. `:core`, `:android` and `:web` never depend on it; keep changes to `:core` small.
- Fog of war never leaks: show only what the player may know.
- Never use or change the player's real saves and settings for testing.
- One improvement at a time: build it, look at it, test it, then commit. Tick it off in [docs/IMPROVEMENT_PLAN.md](docs/IMPROVEMENT_PLAN.md), and update [docs/PHASES.md](docs/PHASES.md) when a phase moves on.

## Assets

**Before making or downloading any picture, model or sound, look for one:** first in `prototype/art`, then `python3 scripts/find_asset.py granary` (only on the owner's computer). More in [docs/ASSETS.md](docs/ASSETS.md).

- Only open licenses, listed in [docs/Credits.md](docs/Credits.md). Sounds and music are real recordings.
- Never commit `assets_staging/` or `scripts/`, they are only on this computer. Copy only what is used.
- Models and textures of the 3D map are generated: change the scripts in `renderer-3d/assets-src`, not the files. Never overwrite a unit made by hand ([docs/3D_MODELS.md](docs/3D_MODELS.md)).

## Interface

[docs/DESIGN.md](docs/DESIGN.md), [docs/SIMPLICITY.md](docs/SIMPLICITY.md), [open points](docs/DESIGN_ISSUES.md), [references](docs/DESIGN_REFERENCES.md)

- Where these differ from the prototype, the prototype is right.
- Reuse the shared parts in `hud3d/`. They only apply while `Hud3D.isActive`; 2D mode and other skins keep theirs.
- Pale is on, dark is off. Real gold only for coins and what is most important now.
- Show what matters now, the rest on hover or one click deeper. Remove clutter before adding to it.
- Numbers and disabled buttons explain themselves in plain words.
- Look at pictures of every change, also in small and upright windows and in 2D.
- New texts go into `template.properties`. Name, version and links of the app come from `AppInfo`.

## 3D map

[renderer-3d/README.md](renderer-3d/README.md), [docs/PERFORMANCE.md](docs/PERFORMANCE.md)

- No bloom, no glossy materials, calm colors.
- 60 frames per second, also on weak computers. Run the benchmark before and after larger changes.

## Rules of the game and AI (later)

Needs its own plan first ([sections 5 and 7](docs/IMPROVEMENT_PLAN.md#5-ai-and-depth-of-play-biggest-effort-needs-its-own-plan)). Changes to the rules are optional or a mod, and the AI must be able to use them.

## Testing

[docs/DESIGN.md](docs/DESIGN.md#checking-a-change)

    ./gradlew :desktop:run
    ./gradlew :tests:test :renderer-3d:test :desktop:classes --parallel --continue
    ./gradlew :renderer-3d:newPlayerCheck -Pharness.args="--out=/some/dir"

## Git

- `renderer-3d` is the default branch, on `dvip1/NoCiv`, which is public. There is no `main`.
- Push only when asked. GitHub Actions builds and tests; nothing publishes by itself.
