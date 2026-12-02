# SPDX-FileCopyrightText: 2026 Sam Lin
# SPDX-License-Identifier: GPL-3.0-or-later
"""Draws the 512 x 512 F-Droid icon from the same geometry as the adaptive icon.

The geometry matches app/src/main/res/drawable/ic_launcher_foreground.xml (108-unit canvas)
and the background color in res/values/colors.xml; change them together.

Usage: python scripts/render_icon.py   (needs Pillow)
"""
from pathlib import Path

from PIL import Image, ImageDraw

SIZE = 512
SUPERSAMPLE = 4
BACKGROUND = (0x00, 0x6A, 0x6A, 255)
WHITE = (255, 255, 255, 255)
TRACK_ALPHA = round(0.45 * 255)

# Visible part of the 108-unit adaptive canvas (the inner 72 units), cut to a rounded square.
VIEW_ORIGIN = 18
VIEW_SIZE = 72
CORNER_RADIUS = 22

TRACK_XS = (40, 54, 68)
TRACK_TOP, TRACK_BOTTOM, TRACK_WIDTH = 34, 74, 3
KNOBS = ((33, 56), (47, 39), (61, 49))  # top-left corners
KNOB_WIDTH, KNOB_HEIGHT = 14, 9

OUTPUT = Path(__file__).resolve().parent.parent / "fastlane/metadata/android/en-US/images/icon.png"


def main() -> None:
    px = SIZE * SUPERSAMPLE
    scale = px / VIEW_SIZE

    def box(x0: float, y0: float, x1: float, y1: float) -> tuple[float, float, float, float]:
        return (
            (x0 - VIEW_ORIGIN) * scale,
            (y0 - VIEW_ORIGIN) * scale,
            (x1 - VIEW_ORIGIN) * scale,
            (y1 - VIEW_ORIGIN) * scale,
        )

    icon = Image.new("RGBA", (px, px), BACKGROUND)

    tracks = Image.new("RGBA", (px, px), (0, 0, 0, 0))
    draw = ImageDraw.Draw(tracks)
    half = TRACK_WIDTH / 2
    for x in TRACK_XS:
        # A rounded rectangle as wide as the stroke gives the round line caps.
        draw.rounded_rectangle(
            box(x - half, TRACK_TOP - half, x + half, TRACK_BOTTOM + half),
            radius=half * scale,
            fill=(255, 255, 255, TRACK_ALPHA),
        )
    icon = Image.alpha_composite(icon, tracks)

    draw = ImageDraw.Draw(icon)
    for x, y in KNOBS:
        draw.rounded_rectangle(
            box(x, y, x + KNOB_WIDTH, y + KNOB_HEIGHT),
            radius=KNOB_HEIGHT / 2 * scale,
            fill=WHITE,
        )

    mask = Image.new("L", (px, px), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, px - 1, px - 1), radius=CORNER_RADIUS * scale, fill=255)
    icon.putalpha(mask)

    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    icon.resize((SIZE, SIZE), Image.Resampling.LANCZOS).save(OUTPUT, optimize=True)
    print(f"Wrote {OUTPUT}")


if __name__ == "__main__":
    main()
