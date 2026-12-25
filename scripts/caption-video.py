#!/usr/bin/env python3
"""Puts the explanations next to the declaration video (#75, docs/PLAY.md).

For every NAME.mp4 with a NAME.tsv in the input folder, as DeclarationVideo.kt leaves them, it writes NAME.mp4 to the
output folder: 1920 x 1080, the phone on the left with a ring where the finger touches, the text on the right. Nothing
covers or cuts the recording. Needs ffmpeg with libass, and the DejaVu Sans font.

Usage: scripts/caption-video.py INPUT OUTPUT
"""

import subprocess
import sys
import tempfile
from pathlib import Path

WIDTH, HEIGHT = 1920, 1080
PHONE_HEIGHT = 1020
PHONE_LEFT = 140
TOP = (HEIGHT - PHONE_HEIGHT) // 2
TEXT_LEFT = 740
TAP_SECONDS = 0.6
DRAG_SECONDS = 0.5
TITLES = {
    "accessibility": "Accessibility API: PixelBuddy lock",
}
NOTE = "PixelBuddy · screen recording on an Android emulator"

# Colors in ASS are &HAABBGGRR.
HEADER = f"""[Script Info]
ScriptType: v4.00+
PlayResX: {WIDTH}
PlayResY: {HEIGHT}
WrapStyle: 0

[V4+ Styles]
Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, \
StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
Style: Title,DejaVu Sans,38,&H00408CFF,&H0,&H0,&H0,1,0,0,0,100,100,0,0,1,0,0,7,{TEXT_LEFT},100,120,1
Style: Say,DejaVu Sans,54,&H00FFFFFF,&H0,&H0,&H0,0,0,0,0,100,100,0,0,1,0,0,4,{TEXT_LEFT},100,0,1
Style: Note,DejaVu Sans,26,&H00C0B0B0,&H0,&H0,&H0,0,0,0,0,100,100,0,0,1,0,0,1,{TEXT_LEFT},100,60,1
Style: Finger,DejaVu Sans,20,&H60FFFFFF,&H0,&H00408CFF,&H0,0,0,0,0,100,100,0,0,1,4,0,7,0,0,0,1

[Events]
Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
"""

# A circle of radius 22 around its own middle, drawn from the top left of its box.
CIRCLE = "m 22 0 b 34 0 44 10 44 22 b 44 34 34 44 22 44 b 10 44 0 34 0 22 b 0 10 10 0 22 0"


def clock(seconds: float) -> str:
    centis = round(seconds * 100)
    return f"{centis // 360000}:{centis // 6000 % 60:02}:{centis // 100 % 60:02}.{centis % 100:02}"


def event(start: float, end: float, style: str, text: str) -> str:
    return f"Dialogue: 0,{clock(start)},{clock(end)},{style},,0,0,0,,{text}\n"


def read_marks(path: Path) -> tuple[list[tuple[float, str, list[str]]], float]:
    marks = []
    for line in path.read_text(encoding="utf-8").splitlines():
        millis, kind, *rest = line.split("\t")
        marks.append((int(millis) / 1000, kind, rest))
    return marks, marks[-1][0]


def subtitles(name: str, marks: list, end: float, scale: float) -> str:
    def place(x: str, y: str) -> str:
        return f"{PHONE_LEFT + int(x) * scale - 22:.0f},{TOP + int(y) * scale - 22:.0f}"

    out = [HEADER, event(0, end, "Title", TITLES.get(name, name)), event(0, end, "Note", NOTE)]
    says = [(at, rest[0]) for at, kind, rest in marks if kind == "say"]
    for (at, text), until in zip(says, [at for at, _ in says[1:]] + [end]):
        out.append(event(at, until, "Say", text))
    for at, kind, rest in marks:
        if kind == "tap":
            out.append(event(at, at + TAP_SECONDS, "Finger", f"{{\\pos({place(*rest)})\\fad(0,250)\\p1}}{CIRCLE}"))
        elif kind == "drag":
            move = f"\\move({place(*rest[:2])},{place(*rest[2:])})"
            out.append(event(at, at + DRAG_SECONDS, "Finger", f"{{{move}\\p1}}{CIRCLE}"))
    return "".join(out)


def recorded_height(video: Path) -> int:
    probe = ["ffprobe", "-v", "error", "-select_streams", "v:0", "-show_entries", "stream=height", "-of", "csv=p=0"]
    return int(subprocess.run([*probe, str(video)], check=True, capture_output=True, text=True).stdout.split()[0])


def render(video: Path, target: Path) -> None:
    marks, end = read_marks(video.with_suffix(".tsv"))
    text = subtitles(video.stem, marks, end, PHONE_HEIGHT / recorded_height(video))
    with tempfile.TemporaryDirectory() as folder:
        Path(folder, "text.ass").write_text(text, encoding="utf-8")
        # A still screen records no frames: the last one stays until the end.
        filters = (
            f"fps=30,tpad=stop_mode=clone:stop_duration=60,scale=-2:{PHONE_HEIGHT}:flags=lanczos,"
            f"pad={WIDTH}:{HEIGHT}:{PHONE_LEFT}:{TOP}:color=0x141432,subtitles=text.ass"
        )
        encode = ["-c:v", "libx264", "-crf", "20", "-pix_fmt", "yuv420p", "-movflags", "+faststart"]
        command = ["ffmpeg", "-v", "error", "-y", "-i", str(video.resolve()), "-vf", filters, "-t", f"{end:.2f}"]
        subprocess.run([*command, *encode, str(target.resolve())], check=True, cwd=folder)
    print(f"{target}: {end:.0f} s")


def main() -> None:
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    source, output = Path(sys.argv[1]), Path(sys.argv[2])
    output.mkdir(parents=True, exist_ok=True)
    videos = [video for video in sorted(source.glob("*.mp4")) if video.with_suffix(".tsv").exists()]
    if not videos:
        sys.exit(f"No recordings in {source}")
    for video in videos:
        render(video, output / video.name)


if __name__ == "__main__":
    main()
