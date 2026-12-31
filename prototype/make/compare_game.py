#!/usr/bin/env python3
"""Place checked-in prototype references next to --look screenshots."""

from argparse import ArgumentParser
from io import BytesIO
from pathlib import Path

from PIL import Image, ImageDraw


MAX_BYTES = 300_000
PICTURES = Path(__file__).resolve().parents[1] / "pictures"


def compare(reference, capture):
    with Image.open(capture) as game, Image.open(reference) as prototype:
        width, height = game.size
        for scale in (1, .875, .75, .625, .5, .375, .25):
            panel = (round(width * scale), round(height * scale))
            gutter, header = 8, 24
            pair = Image.new("RGB", (2 * panel[0] + gutter, panel[1] + header), "#111111")
            draw = ImageDraw.Draw(pair)
            for left, name, original in ((0, "Prototype", prototype), (panel[0] + gutter, "Game", game)):
                draw.text((left + 8, 5), name, fill="white")
                picture = original.copy()
                picture.thumbnail(panel, Image.Resampling.LANCZOS)
                pair.paste(picture, (left + (panel[0] - picture.width) // 2, header + (panel[1] - picture.height) // 2))
            for quality in (88, 80, 70, 60):
                with BytesIO() as buffer:
                    pair.save(buffer, "JPEG", quality=quality, optimize=True)
                    if buffer.tell() < MAX_BYTES:
                        return buffer.getvalue()
    raise ValueError(f"Could not fit {capture.name} below {MAX_BYTES} bytes")


def main():
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("captures", type=Path, help="Directory containing the PNGs written by --look")
    parser.add_argument("output", type=Path, help="Directory for side-by-side JPEGs")
    parser.add_argument("names", nargs="*", help="Which picture stems to compare (default: all matching PNGs)")
    args = parser.parse_args()
    references = {path.stem: path for path in PICTURES.glob("*.jpg")}
    captures = {path.stem: path for path in args.captures.glob("*.png")}
    names = args.names or sorted(references.keys() & captures.keys())
    missing = sorted(set(names) - (references.keys() & captures.keys()))
    if missing:
        parser.error(f"Missing reference or game screenshot: {', '.join(missing)}")
    if not names:
        parser.error(f"No matching game screenshots in {args.captures}")
    args.output.mkdir(parents=True, exist_ok=True)
    for name in names:
        (args.output / f"{name}.jpg").write_bytes(compare(references[name], captures[name]))
    print(f"Wrote {len(names)} pairs to {args.output}")


if __name__ == "__main__":
    main()
