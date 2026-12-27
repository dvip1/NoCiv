#!/usr/bin/env python3
"""Cuts the scenes of `gameHarness --clip=` together, with the sounds of the game and music. See docs/CLIP.md.

    clip.py FOLDER_OF_THE_SCENES RESULT.mp4
"""
import pathlib
import subprocess
import sys

ASSETS = pathlib.Path(__file__).parents[2] / "android/assets"
MUSIC, MUSIC_START = "music3d/Polonaise in C minor.ogg", 0
# Scene, where to begin, seconds
CUT = [("sea", 0.3, 4.4), ("old", 0.3, 4.6), ("move", 0.2, 3.1), ("city", 0.2, 2.2), ("tech", 0.2, 1.8), ("modern", 0.3, 5.6), ("flight", 0.0, 5.0)]
END = 3.8  # Seconds for the last picture
FADE = 0.5
GOLD, IVORY = "0xf0d48c", "0xece5d3"
TEXTS = [("NoCiv", 150, GOLD, -130), ("A free and open source strategy game with a 3D map, based on Unciv", 46, IVORY, 20), ("github.com/dvip1/NoCiv", 54, GOLD, 120)]


def main(folder, result):
    scenes = sum(seconds for _, _, seconds in CUT)
    total = scenes + END - FADE
    inputs, graph, sounds = [], [], []
    start = 0
    for i, (name, begin, seconds) in enumerate(CUT):
        inputs += ["-ss", str(begin), "-t", str(seconds), "-i", str(folder / f"{name}.mp4")]
        graph.append(f"[{i}:v]setpts=PTS-STARTPTS,fps=60,format=yuv420p[v{i}]")
        for line in (folder / f"{name}.sounds").read_text().splitlines():
            at, volume, file = line.split(" ", 2)
            if begin <= float(at) < begin + seconds:
                sounds.append((start + float(at) - begin, float(volume), file))
        start += seconds
    graph.append("".join(f"[v{i}]" for i in range(len(CUT))) + f"concat=n={len(CUT)},settb=1/60[scenes]")
    # The end goes on with the last picture, out of focus
    last = folder / "last.png"
    name, begin, seconds = CUT[-1]
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-ss", str(begin + seconds - 0.05), "-i", folder / f"{name}.mp4", "-frames:v", "1", last], check=True)
    inputs += ["-loop", "1", "-t", str(END), "-r", "60", "-i", str(last)]
    lines = ",".join(f"drawtext=font='Noto Sans\\:style={"Bold" if size > 50 else "Regular"}':text='{text}':fontsize={size}:fontcolor={color}:shadowcolor=black@0.6:shadowx=3:shadowy=3:x=(w-text_w)/2:y=(h-text_h)/2+{y}"
                     for text, size, color, y in TEXTS)
    graph.append(f"[{len(CUT)}:v]gblur=sigma=14,eq=brightness=-0.22:saturation=0.8,{lines},format=yuv420p,settb=1/60[end]")
    graph.append(f"[scenes][end]xfade=transition=fade:duration={FADE}:offset={scenes - FADE}[v]")
    n = len(CUT) + 1
    inputs += ["-ss", str(MUSIC_START), "-t", str(total), "-i", str(ASSETS / MUSIC)]
    graph.append(f"[{n}:a]loudnorm=I=-19:TP=-2,aresample=48000,aformat=channel_layouts=stereo,afade=t=out:st={total - 2.5}:d=2.5[music]")
    for i, (at, volume, file) in enumerate(sounds):
        inputs += ["-i", str(ASSETS / file)]
        graph.append(f"[{n + 1 + i}:a]aresample=48000,aformat=channel_layouts=stereo,volume={volume * 0.4:.2f},adelay={int(at * 1000)}:all=1[s{i}]")
    graph.append("[music]" + "".join(f"[s{i}]" for i in range(len(sounds))) + f"amix=inputs={len(sounds) + 1}:normalize=0:duration=first,alimiter=limit=0.9[a]")
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", *inputs, "-filter_complex", ";".join(graph), "-map", "[v]", "-map", "[a]", "-t", str(total),
                    "-c:v", "libx264", "-preset", "slow", "-crf", "19", "-pix_fmt", "yuv420p", "-c:a", "aac", "-b:a", "192k", "-movflags", "+faststart", result], check=True)
    print(f"{result}: {total:.1f} s, {len(sounds)} sounds, {pathlib.Path(result).stat().st_size / 1e6:.0f} MB")


main(pathlib.Path(sys.argv[1]), sys.argv[2])
