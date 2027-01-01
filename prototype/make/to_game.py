#!/usr/bin/env python3
"""Pack the prototype art used by the desktop interface."""

from pathlib import Path
from shutil import copyfile

from PIL import Image


PROTOTYPE = Path(__file__).resolve().parents[1]
ART = PROTOTYPE / "art"
DESTINATION = PROTOTYPE.parent / "renderer-3d/resources/interface"
PAGE = 2048
GUTTER = 4

# Slices in original pixels, as in ui/pieces.css.
# The scroll rail is separate because its source has a shorter cap on the sides.
PATCHES = {
    "edge": (24, 24, 24, 24),
    "inlay": (20, 20, 20, 20),
    "picture": (28, 28, 28, 28),
    "screen": (96, 96, 96, 96),
    "seam": (20, 20, 20, 20),
    "key-dark": (28, 28, 28, 28),
    "key-blue": (28, 28, 28, 28),
    "key-bone": (28, 28, 28, 28),
    "key-red": (28, 28, 28, 28),
    "key-green": (28, 28, 28, 28),
    "key-violet": (28, 28, 28, 28),
    "nameplate": (52, 52, 24, 24),
    "strip": (2, 2, 6, 6),
    "rail": (12, 12, 12, 12),
    "scroll": (12, 12, 12, 12),
}

PARTS = [
    *(f"pieces/{key}.png" for key in PATCHES),
    "pieces/screw.png", "pieces/rim.png", "pieces/rim-pale.png", "pieces/ring.png",
    "pieces/knob.png", "pieces/fill.png", "pieces/slide.png",
    "outside/toggle-on.webp", "outside/toggle-off.webp",
    "painted/tech/Bronze Working.webp", "painted/tech/Writing.webp",
    "painted/policy/Legalism.webp",
    "relief/tech/Radio.webp", "relief/building/Big Ben.webp", "painted/building/Library.webp",
    "relief/unit/Tank.webp", "relief/branch/Tradition.webp", "relief/promotion/Medic.webp",
    "painted/resource/Horses.webp", "relief/resource/Wine.webp", "painted/improvement/Farm.webp",
    "relief/religion/Buddhism.webp", "relief/religion/Shinto.webp",
    "relief/citystate/Maritime.webp", "relief/victory/Cultural.webp",
    "relief/own/wreath.webp", "painted/unit/Great Artist.webp",
    "relief/other/Spy_White.webp", "relief/tech/Globalization.webp",
    "painted/belief/Pilgrimage.webp",
    "flat/unit/Spearman.webp", "flat/building/Barracks.webp", "flat/building/Statue of Zeus.webp",
    "flat/improvement/Farm.webp", "flat/resource/Iron.webp",
    "symbols/steps.png", "symbols/warrior.png", "symbols/archer.png", "symbols/shield.png",
    "symbols/jungle.png", "symbols/worker.png",
    *(f"pictures/{name}.png" for name in (
        "archer", "granary", "monument", "scout", "settler", "shrine", "temple", "warrior", "worker",
    )),
    *(f"discs/{name}.png" for name in (
        "science-sky", "policies-violet", "faith-slate", "castle-blue", "units-grey", "chart-brown",
        "bell-blue", "politics-blue", "archer-red", "build-steel", "alert-blue", "more-blue",
        "trade-blue", "wonders-blue", "resources-blue", "talk-blue",
        "world-blue", "options-blue", "worked-blue",
        "auto-steel", "more-steel", "more-on", "out-steel", "skip-steel", "sleep-steel",
        "tile-on", "tile-off", "land-blue", "land-on", "specialists-blue", "specialists-on", "plus-blue",
    )),
    *(f"moments/{name}-steel.png" for name in ("explore", "fortify", "found", "promote")),
    "moments/accuracy.png",
    *(f"moments/{name}.png" for name in ("puppet", "annex", "raze", "town")),
    "painted/other/Science.webp", "painted/other/Culture.webp",
    "city/lock.png",
    *(f"city/land-{name}.webp" for name in ("deer", "hill", "ne", "plains", "river", "se")),
    "relief/other/Timer.webp", "relief/other/Pencil.webp", "relief/other/Question.webp", "relief/other/Star.webp",
    *(f"relief/other/{name}.webp" for name in ("Score", "Options", "CityState", "Resume", "Pause", "ForwardArrow", "Cities")),
    *(f"relief/own/{name}.webp" for name in ("b17", "drawer", "zero")),
    "relief/building/The Great Library.webp",
    "flat/other/New.webp", "flat/other/Star.webp",
    *(f"diplomacy/{name}.webp" for name in (
        "blade", "coins1", "coins2", "coins3", "copper", "horseshoe", "horseshoe1",
        "purse", "salt", "silk", "sword", "treaty", "tusks",
    )),
]

SEPARATE = ["maps/city.jpg", "maps/world-small.jpg",
            "font/Jost-Regular.ttf", "font/Jost-Medium.ttf", "font/OFL.txt", "pieces/minimap.png",
            "start/desk.jpg", "start/name.png", "start/near.jpg", "victory/wreath.png",
            *(f"outside/views/{name}.jpg" for name in ("america", "soldiers", "greece")),
            *(f"clock/{gold}{face}.png" for gold in ("", "gold-") for face in ("build", "alert", "next")),
            *(f"moments/{name}.jpg" for name in ("bronze", "library", "classical", "captured", "ruins", "nile", "first"))]

SEPARATE_WEBP_PNG = [
    "diplomacy/blade.webp",
    "diplomacy/pole.webp",
    "diplomacy/scales-stand.webp",
    "diplomacy/scales-beam.webp",
    "diplomacy/scales-pan.webp",
    "outside/shelf.webp",
    "outside/drawer.webp",
    "outside/dial.webp",
    "outside/knob.webp",
    "empire/letter.webp",
    "empire/paper.webp",
    "empire/weight-brass.webp",
    "empire/weight-iron.webp",
]

SEPARATE_WEBP_JPG = [
    "victory/won.webp",
    "victory/lost.webp",
    "empire/desk.webp",
]


def load(path):
    name = path.relative_to(ART).with_suffix("").as_posix()
    with Image.open(path) as original:
        bitmap = original.convert("RGBA")
    if name.startswith("flat/nation/"):
        bitmap.thumbnail((96, 96), Image.Resampling.LANCZOS)
    elif name.startswith("flat/"):
        bitmap.thumbnail((48, 48), Image.Resampling.LANCZOS)
    elif name.startswith("diplomacy/"):
        bitmap.thumbnail((256, 256), Image.Resampling.LANCZOS)
    elif name.startswith(("discs/", "goods/", "pictures/", "painted/unit/", "moments/")):
        bitmap.thumbnail((144, 144), Image.Resampling.LANCZOS)
    elif name.startswith(("relief/building/", "relief/tech/", "relief/policy/", "relief/unit/", "relief/resource/")):
        bitmap.thumbnail((96, 96), Image.Resampling.LANCZOS)
    elif name.startswith(("painted/", "culture/", "relief/", "city/")):
        bitmap.thumbnail((128, 128), Image.Resampling.LANCZOS)
    if name.startswith(("symbols/", "flat/")):
        alpha = bitmap.getchannel("A")
        bitmap = Image.new("RGBA", bitmap.size, "white")
        bitmap.putalpha(alpha)
    return name, bitmap


def paste_with_gutter(page, bitmap, x, y):
    width, height = bitmap.size
    page.paste(bitmap, (x, y))
    for start, end, left in ((0, 1, x - GUTTER), (width - 1, width, x + width)):
        sample = bitmap.crop((start, 0, end, height))
        page.paste(sample.resize((GUTTER, height)), (left, y))
    for start, end, top in ((y, y + 1, y - GUTTER), (y + height - 1, y + height, y + height)):
        sample = page.crop((x - GUTTER, start, x + width + GUTTER, end))
        page.paste(sample.resize((width + GUTTER * 2, GUTTER)), (x - GUTTER, top))


def make_atlas(images):
    pages, entries = [], []
    page = Image.new("RGBA", (PAGE, PAGE))
    x = y = GUTTER
    row_height = 0
    for name, image in sorted(images, key=lambda item: (-item[1].height, item[0])):
        if max(image.size) + GUTTER * 2 > PAGE:
            raise ValueError(f"Asset does not fit an atlas page: {name}")
        if x + image.width + GUTTER > PAGE:
            x = GUTTER
            y += row_height + GUTTER * 2
            row_height = 0
        if y + image.height + GUTTER > PAGE:
            pages.append((page, entries))
            page, entries = Image.new("RGBA", (PAGE, PAGE)), []
            x = y = GUTTER
        paste_with_gutter(page, image, x, y)
        entries.append((name, x, y, image.width, image.height))
        x += image.width + GUTTER * 2
        row_height = max(row_height, image.height)
    pages.append((page, entries))

    lines = []
    for index, (page, entries) in enumerate(pages):
        filename = f"parts-{index}.png"
        page.save(DESTINATION / filename, optimize=True)
        lines.extend((filename, f"size: {PAGE}, {PAGE}", "format: RGBA8888",
                      "filter: MipMapLinearLinear, Linear", "repeat: none"))
        for name, x, y, width, height in entries:
            lines.extend((name, f"  bounds: {x}, {y}, {width}, {height}"))
            if name.startswith("pieces/") and name[7:] in PATCHES:
                lines.append("  split: " + ", ".join(map(str, PATCHES[name[7:]])))
        lines.append("")
    (DESTINATION / "parts.atlas").write_text("\n".join(lines), encoding="utf-8")
    for old_page in DESTINATION.glob("parts-*.png"):
        if old_page.name not in {f"parts-{index}.png" for index in range(len(pages))}:
            old_page.unlink()


def main():
    DESTINATION.mkdir(parents=True, exist_ok=True)
    paths = [ART / name for name in PARTS]
    for glob in (
        "nations/*.png", "goods/*.png", "discs/show-*.png", "discs/focus-*.png", "symbols/unit-*.png",
        "painted/improvement/*.webp", "painted/unit/*.webp", "painted/building/*.webp", "relief/promotion/*.webp",
        "painted/tech/*.webp", "culture/policy/*.webp", "culture/belief/*.webp", "culture/person/*.webp",
        "painted/resource/*.webp", "relief/religion/*.webp", "relief/branch/*.webp", "relief/citystate/*.webp",
        "relief/unit/*.webp", "relief/resource/*.webp",
        "flat/unit/*.webp", "flat/building/*.webp", "flat/improvement/*.webp", "flat/resource/*.webp",
        "flat/citystate/*.webp", "flat/nation/*.webp", "relief/victory/*.webp",
        "ground/*.webp", "ground/resource/*.webp", "ground/improvement/*.webp",
    ):
        paths.extend(sorted(ART.glob(glob)))
    for opt in ("relief/other/Trade.webp", "relief/other/Citizens.webp"):
        if (ART / opt).exists():
            paths.append(ART / opt)
    culture_beliefs = {p.stem for p in (ART / "culture/belief").glob("*.webp")}
    for path in sorted((ART / "painted/belief").glob("*.webp")):
        if path.stem not in culture_beliefs:
            paths.append(path)
    paths.append(ART / "flat/other/Timer.webp")
    painted_improvements = {p.stem for p in (ART / "painted/improvement").glob("*.webp")}
    for path in sorted((ART / "relief/improvement").glob("*.webp")):
        if path.stem not in painted_improvements:
            paths.append(path)
    painted_buildings = {p.stem for p in (ART / "painted/building").glob("*.webp")}
    for path in sorted((ART / "relief/building").glob("*.webp")):
        if path.stem not in painted_buildings:
            paths.append(path)
    painted_techs = {p.stem for p in (ART / "painted/tech").glob("*.webp")}
    for path in sorted((ART / "relief/tech").glob("*.webp")):
        if path.stem not in painted_techs:
            paths.append(path)
    culture_policies = {p.stem for p in (ART / "culture/policy").glob("*.webp")}
    painted_policies = set()
    for path in sorted((ART / "painted/policy").glob("*.webp")):
        if path.stem not in culture_policies:
            paths.append(path)
            painted_policies.add(path.stem)
    for path in sorted((ART / "relief/policy").glob("*.webp")):
        if path.stem not in culture_policies and path.stem not in painted_policies:
            paths.append(path)
    unique_paths = list(dict.fromkeys(paths))
    make_atlas(load(path) for path in unique_paths)
    separate = SEPARATE + [file.relative_to(ART) for file in ART.glob("pieces/sheet-*.jpg")]
    for name in separate:
        target = DESTINATION / Path(name)
        target.parent.mkdir(parents=True, exist_ok=True)
        if target.parent.name == "clock":
            with Image.open(ART / name) as face:
                face.thumbnail((512, 512), Image.Resampling.LANCZOS)
                face.save(target, optimize=True)
        else:
            copyfile(ART / name, target)
    with Image.open(ART / "empire/paper.webp") as paper:
        paper.crop((24, 24, paper.width - 24, paper.height - 24)).convert("RGB").save(
            DESTINATION / "pieces/map-paper.jpg", quality=93, optimize=True,
        )
    webp_pngs = list(SEPARATE_WEBP_PNG) + [
        p.relative_to(ART).as_posix() for p in sorted((ART / "diplomacy").glob("banner-*.webp"))
    ]
    for name in webp_pngs:
        target = (DESTINATION / Path(name)).with_suffix(".png")
        target.parent.mkdir(parents=True, exist_ok=True)
        with Image.open(ART / name) as img:
            rgba = img.convert("RGBA")
            if target.name.startswith("banner-") or target.name == "pole.png":
                rgba.thumbnail((510, 900), Image.Resampling.LANCZOS)
            elif target.name.startswith("scales-"):
                rgba.thumbnail((1020, 750), Image.Resampling.LANCZOS)
            elif target.name == "paper.png":
                rgba.thumbnail((760, 760), Image.Resampling.LANCZOS)
            elif target.name == "letter.png":
                rgba.thumbnail((320, 220), Image.Resampling.LANCZOS)
            rgba.save(target, optimize=True)
    empire_skip = {"desk", "letter", "paper", "weight-brass", "weight-iron"}
    webp_jpgs = list(SEPARATE_WEBP_JPG) + [
        p.relative_to(ART).as_posix()
        for p in sorted((ART / "empire").glob("*.webp"))
        if p.stem not in empire_skip
    ]
    for name in webp_jpgs:
        target = (DESTINATION / Path(name)).with_suffix(".jpg")
        target.parent.mkdir(parents=True, exist_ok=True)
        with Image.open(ART / name) as img:
            rgb = img.convert("RGB")
            if target.parent.name == "empire" and target.stem != "desk":
                rgb.thumbnail((720, 540), Image.Resampling.LANCZOS)
            else:
                rgb.thumbnail((1600, 900), Image.Resampling.LANCZOS)
            rgb.save(target, quality=88, optimize=True)


if __name__ == "__main__":
    main()
