#!/usr/bin/env python3
"""Generate the QChat resource-pack pixel art and its visual catalogue.

The output is deliberately drawn on the integer pixel grid.  No font file,
random source, resampling filter, or platform-specific drawing primitive is
used, so repeated runs produce the same pixels on every Pillow-supported OS.
"""

from __future__ import annotations

import json
import shutil
from dataclasses import dataclass
from pathlib import Path
from typing import Iterable

try:
    from PIL import Image, ImageColor, ImageDraw
except ImportError as exc:  # pragma: no cover - developer convenience
    raise SystemExit("Pillow is required: py -3 -m pip install Pillow") from exc


ROOT = Path(__file__).resolve().parents[1]
PACK = ROOT / "resource-pack"
QCHAT = PACK / "assets" / "qchat"
FONT_DIR = QCHAT / "font"
TEXTURE_DIR = QCHAT / "textures" / "font"
BACKGROUND_DIR = TEXTURE_DIR / "backgrounds"
PREFIX_DIR = TEXTURE_DIR / "prefixes"
SUFFIX_DIR = TEXTURE_DIR / "suffixes"
FRAME_DIR = TEXTURE_DIR / "frames"
DOCS = ROOT / "docs"

TEXTURE_HEIGHT = 10
FONT_ASCENT = 8
FONT_HEIGHT = 10
SEGMENT_WIDTHS = (1, 2, 4, 8, 16, 32, 64)
BACKGROUND_BASE = 0xE100
POSITIVE_SPACE_BASE = 0xE200
NEGATIVE_SPACE_BASE = 0xE210
PREFIX_BASE = 0xE300
PREFIX_EXTRA_BASE = 0xE700
SUFFIX_BASE = 0xE400
ANIMATED_PREFIX_BASE = 0xE500
ANIMATED_SUFFIX_BASE = 0xE520
ANIMATED_BACKGROUND_BASE = 0xE600
CONCEPT_STATIC_BACKGROUND_BASE = 0xE940

FRAME_STATES = ("idle", "tear", "echo", "fragment", "recovery")
LOOP_STATES = tuple(f"loop_{index}" for index in range(8))
CLIENT_MARKER_RGB_NIBBLES = (0x5, 0xA, 0x3)
GLITCH_PREFIX_NAMES: tuple[str, ...] = ()
GLITCH_SUFFIX_NAMES = ("glitch", "glitch_red", "glitch_blue", "glitch_purple")


def color(value: str) -> tuple[int, int, int, int]:
    return (*ImageColor.getrgb(value), 255)


TRANSPARENT = (0, 0, 0, 0)


@dataclass(frozen=True)
class Theme:
    id: str
    display_name: str
    group: str
    shape: str
    outline: str
    base: str
    highlight: str
    shadow: str
    accent: str
    pattern: str
    text_color: str


@dataclass(frozen=True)
class ShaderEffect:
    """Explicit semantic contract shared by YAML, marker generation and shader docs."""

    animation_type: str
    shader_id: int
    marker_alpha: int
    period_ticks: int
    animation_class: str


THEMES = (
    Theme("admin_red", "Admin Red", "clean", "angled", "#310407", "#c4141f", "#ff4a3f", "#770711", "#ffd05a", "admin", "#ffffff"),
    Theme("white", "Pure White", "clean", "round", "#343943", "#e8edf2", "#ffffff", "#aab2bd", "#cbd4df", "clean", "#ffffff"),
    Theme("black", "Obsidian Black", "clean", "square", "#05070a", "#151a21", "#303946", "#080a0e", "#667386", "rivets", "#f2f4f8"),
    Theme("gray", "Steel Gray", "clean", "notched", "#20252c", "#626b76", "#939da8", "#343a43", "#bac3cc", "brushed", "#ffffff"),
    Theme("orange", "Ember Orange", "clean", "round", "#4c1900", "#e65d00", "#ffad24", "#8f2c00", "#ffe36a", "ember", "#ffffff"),
    Theme("yellow", "Sun Yellow", "clean", "angled", "#5b3d00", "#e9b900", "#ffe45a", "#9c6d00", "#fff7a8", "rays", "#ffffff"),
    Theme("green", "Forest Green", "clean", "round", "#072d16", "#13843f", "#45ce68", "#075527", "#9df27b", "vine", "#ffffff"),
    Theme("lime", "Slime Lime", "clean", "soft", "#234800", "#73c900", "#c2ff38", "#397d00", "#ecff84", "bubbles", "#ffffff"),
    Theme("cyan", "Aqua Circuit", "clean", "notched", "#003c48", "#008fa5", "#30e6eb", "#005867", "#9fffff", "circuit", "#ffffff"),
    Theme("blue", "Royal Blue", "clean", "round", "#071d55", "#164fbd", "#4c92ff", "#0b2d79", "#8fc7ff", "wave", "#ffffff"),
    Theme("dark_blue", "Midnight Blue", "clean", "angled", "#040d2b", "#132f72", "#2856ad", "#081940", "#5189dd", "deep", "#ffffff"),
    Theme("purple", "Arcane Purple", "clean", "notched", "#260642", "#7221aa", "#b84fe1", "#420b68", "#e990ff", "runes", "#ffffff"),
    Theme("pink", "Rose Pink", "clean", "round", "#57112f", "#d63d82", "#ff8fbe", "#8d1d53", "#ffd0df", "sparkle", "#ffffff"),
    Theme("crimson", "Crimson", "premium", "spike", "#26000c", "#8e0f32", "#e12a55", "#52051b", "#ff718c", "slashes", "#ffffff"),
    Theme("void", "Void", "premium", "void", "#08030f", "#180d2b", "#48206e", "#08050f", "#a641f4", "void", "#f1dcff"),
    Theme("glitch_red", "Red Glitch", "glitch", "glitch", "#190309", "#520914", "#d31834", "#25030b", "#ff4962", "glitch_red", "#ffffff"),
    Theme("glitch_blue", "Blue Glitch", "glitch", "glitch", "#020d21", "#062e69", "#087fe0", "#031633", "#25e1ff", "glitch_blue", "#ffffff"),
    Theme("glitch_purple", "Purple Glitch", "glitch", "glitch", "#13051f", "#3f115f", "#9d20cf", "#240832", "#f03dff", "glitch_purple", "#ffffff"),
    Theme("silver", "Silver", "premium", "gem", "#2d333b", "#89929c", "#e7edf2", "#555d66", "#ffffff", "metal", "#ffffff"),
    Theme("gold", "Royal Gold", "premium", "gem", "#4f2c00", "#c88700", "#ffd83d", "#805000", "#fff1a0", "jewel", "#ffffff"),
    Theme("ice", "Glacial Ice", "premium", "crystal", "#044463", "#25a6ca", "#a7f6ff", "#087493", "#e5ffff", "crystal", "#062c3d"),
    Theme("toxic", "Toxic", "premium", "hazard", "#182900", "#4e8e00", "#b7f116", "#2d5800", "#e9ff57", "hazard", "#ffffff"),
    Theme("aqua_float", "Aqua Float", "concept", "notched", "#022a33", "#087f8d", "#66e7df", "#034752", "#b9fff6", "aqua_float", "#ffffff"),
    Theme("rainbow_flow", "Rainbow Flow", "concept", "round", "#24152d", "#8e315e", "#ffd15c", "#341a45", "#ffffff", "rainbow_flow", "#ffffff"),
    Theme("slime_flow", "Slime Flow", "concept", "soft", "#102b08", "#237a19", "#8edb35", "#174b0d", "#caff58", "slime_flow", "#ffffff"),
    Theme("lava_flow", "Lava Flow", "concept", "spike", "#2b0702", "#8e2208", "#ff7b13", "#4b0d03", "#ffd34b", "lava_flow", "#ffffff"),
    Theme("void_drift", "Void Drift", "concept", "void", "#050209", "#140920", "#6c2b91", "#090411", "#c36cff", "void_drift", "#ffffff"),
    Theme("ice_shimmer", "Ice Shimmer", "concept", "crystal", "#073443", "#2c91aa", "#b9f6ff", "#0c5b70", "#ffffff", "ice_shimmer", "#ffffff"),
    Theme("toxic_bubbles", "Toxic Bubbles", "concept", "hazard", "#152505", "#456d0b", "#b9ef38", "#263d08", "#e7ff75", "toxic_bubbles", "#ffffff"),
    Theme("neon_scan", "Neon Scan", "concept", "square", "#050b17", "#112c45", "#18d8e8", "#071426", "#b8ffff", "neon_scan", "#ffffff"),
)

GLITCH_BACKGROUND_NAMES = tuple(theme.id for theme in THEMES if theme.group == "glitch")
CONCEPT_BACKGROUND_NAMES = tuple(theme.id for theme in THEMES if theme.group == "concept")

BACKGROUND_SHADER_EFFECTS = {
    "aqua_float": ShaderEffect("AQUA_FLOAT", 1, 240, 80, "CONTINUOUS_PROCEDURAL"),
    "rainbow_flow": ShaderEffect("RAINBOW_FLOW", 2, 241, 150, "CONTINUOUS_PROCEDURAL"),
    "slime_flow": ShaderEffect("SLIME_FLOW", 3, 242, 160, "CONTINUOUS_PROCEDURAL"),
    "lava_flow": ShaderEffect("LAVA_FLOW", 4, 243, 120, "CONTINUOUS_PROCEDURAL"),
    "void_drift": ShaderEffect("VOID_DRIFT", 5, 244, 300, "CONTINUOUS_PROCEDURAL"),
    "ice_shimmer": ShaderEffect("ICE_SHIMMER", 6, 245, 100, "CONTINUOUS_PROCEDURAL"),
    "toxic_bubbles": ShaderEffect("TOXIC_BUBBLES", 7, 246, 400, "CONTINUOUS_PROCEDURAL"),
    "neon_scan": ShaderEffect("NEON_SCAN", 8, 247, 120, "CONTINUOUS_PROCEDURAL"),
    "glitch_red": ShaderEffect("GLITCH_RED", 21, 232, 80, "GLITCH_BURST"),
    "glitch_blue": ShaderEffect("GLITCH_BLUE", 22, 233, 80, "GLITCH_BURST"),
    "glitch_purple": ShaderEffect("GLITCH_PURPLE", 23, 234, 80, "GLITCH_BURST"),
}

SUFFIX_SHADER_EFFECTS = {
    "glitch": ShaderEffect("GLITCH", 20, 235, 80, "GLITCH_BURST"),
    "glitch_red": ShaderEffect("GLITCH_RED", 21, 236, 80, "GLITCH_BURST"),
    "glitch_blue": ShaderEffect("GLITCH_BLUE", 22, 237, 80, "GLITCH_BURST"),
    "glitch_purple": ShaderEffect("GLITCH_PURPLE", 23, 238, 80, "GLITCH_BURST"),
}

if set(CONCEPT_BACKGROUND_NAMES) != {
        name for name, effect in BACKGROUND_SHADER_EFFECTS.items()
        if effect.animation_class == "CONTINUOUS_PROCEDURAL"
}:
    raise AssertionError("Every concept background needs one explicit shader effect")
if set(GLITCH_BACKGROUND_NAMES) != {
        name for name, effect in BACKGROUND_SHADER_EFFECTS.items()
        if effect.animation_class == "GLITCH_BURST"
}:
    raise AssertionError("Every glitch background needs one explicit shader effect")
if set(GLITCH_SUFFIX_NAMES) != set(SUFFIX_SHADER_EFFECTS):
    raise AssertionError("Every glitch suffix needs one explicit shader effect")


PREFIX_NAMES = ("admin", "ltn", "mtn", "htn", "chad")

SUFFIX_NAMES = (
    "heart", "flame", "spark", "star", "diamond", "cross", "glitch",
    "glitch_red", "glitch_blue", "glitch_purple", "eye", "moon", "void",
    "lightning", "pixel_wing", "crown", "pentagram", "wing", "skull",
)

PREFIX_GLYPHS = {
    "admin": PREFIX_BASE,
    # E301-E306 in the historical prefix range are claimed by migrated suffix
    # glyphs (crown/pentagram/wing/skull), so new general-access prefixes use
    # the free E700 block instead of extending PREFIX_BASE.
    "ltn": PREFIX_EXTRA_BASE,
    "mtn": PREFIX_EXTRA_BASE + 1,
    "htn": PREFIX_EXTRA_BASE + 2,
    "chad": PREFIX_EXTRA_BASE + 3,
}
SUFFIX_GLYPHS = {
    **{name: SUFFIX_BASE + index for index, name in enumerate(SUFFIX_NAMES[:15])},
    # Preserve the original prefix glyphs for migrated cosmetics.
    "crown": PREFIX_BASE + 1,
    "pentagram": PREFIX_BASE + 2,
    "wing": PREFIX_BASE + 5,
    "skull": PREFIX_BASE + 6,
}


PIECE_NAMES = ("left", *(str(width) for width in SEGMENT_WIDTHS), "right")


def shade_rows(theme: Theme) -> tuple[tuple[int, int, int, int], ...]:
    return (
        color(theme.outline),
        color(theme.highlight),
        color(theme.base),
        color(theme.base),
        color(theme.base),
        color(theme.base),
        color(theme.base),
        color(theme.base),
        color(theme.shadow),
        color(theme.outline),
    )


GLITCH_NOISE_SALTS = {"glitch_red": 101, "glitch_blue": 102, "glitch_purple": 103}
GLITCH_SUFFIX_NOISE_SALTS = {"rgb": 201, "red": 202, "blue": 203, "purple": 204}


def qchat_static_bucket(x: int, y: int, salt: int, buckets: int) -> int:
    """Deterministic pseudo-random bucket, stable across OS/interpreter/run.

    A pure integer hash (no `random` module) keeps generator output
    byte-identical on every rerun while still looking like TV-static noise.
    """
    h = (x * 374761393 + y * 668265263 + salt * 2246822519) & 0xFFFFFFFF
    h = (h ^ (h >> 13)) * 1274126177 & 0xFFFFFFFF
    h ^= h >> 16
    return h % buckets


def decorate_background(img: Image.Image, theme: Theme) -> None:
    """Add low-contrast, tile-safe detail without opening alpha holes."""
    width = img.width
    px = img.load()
    outline = color(theme.outline)
    accent = color(theme.accent)
    highlight = color(theme.highlight)
    shadow = color(theme.shadow)
    pattern = theme.pattern

    for x in range(width):
        if pattern == "admin":
            if x % 8 in (1, 2):
                px[x, 1] = accent
            if x % 8 == 6:
                px[x, 7] = shadow
        elif pattern == "clean":
            if x % 8 == 3:
                px[x, 2] = accent
        elif pattern == "rivets":
            if x % 8 == 1:
                px[x, 2] = accent
                px[x, 7] = shadow
        elif pattern == "brushed":
            if x % 4 in (0, 1):
                px[x, 3] = highlight
            if x % 4 == 2:
                px[x, 6] = shadow
        elif pattern == "ember":
            if x % 8 in (1, 5):
                px[x, 2 + (x % 3)] = accent
            if x % 8 == 3:
                px[x, 7] = shadow
        elif pattern == "rays":
            if x % 8 in (0, 4):
                px[x, 2] = accent
            if x % 8 in (2, 6):
                px[x, 7] = highlight
        elif pattern == "vine":
            px[x, 6 if x % 4 < 2 else 5] = shadow
            if x % 8 in (1, 6):
                px[x, 3] = accent
        elif pattern == "bubbles":
            if x % 8 in (1, 5):
                px[x, 3 if x % 8 == 1 else 6] = accent
        elif pattern == "circuit":
            if x % 8 in (0, 1, 4):
                px[x, 2] = accent
            if x % 8 in (4, 5, 6):
                px[x, 7] = shadow
            if x % 8 == 4:
                px[x, 3] = accent
        elif pattern == "wave":
            px[x, 2 if x % 8 < 4 else 3] = accent
            px[x, 7 if x % 8 < 4 else 6] = shadow
        elif pattern == "deep":
            if x % 8 in (2, 3):
                px[x, 2] = accent
            if x % 8 in (0, 5):
                px[x, 7] = shadow
        elif pattern == "runes":
            if x % 8 in (1, 2, 5):
                px[x, 2 + ((x // 2) % 2)] = accent
            if x % 8 == 5:
                px[x, 6] = highlight
        elif pattern == "sparkle":
            if x % 8 == 2:
                px[x, 2] = accent
                px[x, 3] = accent
            if x % 8 == 6:
                px[x, 6] = highlight
        elif pattern == "slashes":
            if x % 8 in (1, 2):
                px[x, 2 + (x % 2)] = accent
            if x % 8 in (5, 6):
                px[x, 6 + (x % 2)] = shadow
        elif pattern == "void":
            if x % 8 == 1:
                px[x, 3] = accent
            if x % 8 == 5:
                px[x, 6] = highlight
            if x % 8 == 7:
                px[x, 2] = shadow
        elif pattern in ("glitch_red", "glitch_blue", "glitch_purple"):
            salt = GLITCH_NOISE_SALTS[pattern]
            for y in range(2, 8):
                bucket = qchat_static_bucket(x, y, salt, 10)
                if bucket < 3:
                    continue  # let the base fill show through as dark cells
                elif bucket < 5:
                    px[x, y] = accent
                elif bucket < 7:
                    px[x, y] = highlight
                elif bucket < 9:
                    px[x, y] = shadow
                else:
                    px[x, y] = outline
        elif pattern == "metal":
            if x % 8 < 4:
                px[x, 2] = accent
            if x % 8 in (3, 7):
                px[x, 7] = shadow
        elif pattern == "jewel":
            if x % 8 in (0, 1, 2):
                px[x, 2] = accent
            if x % 8 in (4, 5):
                px[x, 7] = shadow
            if x % 8 == 6:
                px[x, 3] = highlight
        elif pattern == "crystal":
            if x % 8 in (0, 4):
                px[x, 2] = accent
                px[x, 3] = accent
            if x % 8 in (2, 6):
                px[x, 7] = highlight
        elif pattern == "hazard":
            if x % 8 in (0, 1, 2):
                px[x, 2] = accent
            if x % 8 in (4, 5, 6):
                px[x, 7] = shadow
            if x % 8 == 3:
                px[x, 3] = highlight


def clip_cap(img: Image.Image, side: str, shape: str) -> None:
    outer_x = 0 if side == "left" else img.width - 1
    next_x = 1 if side == "left" else img.width - 2
    clear: set[tuple[int, int]] = set()

    if shape in {"round", "soft"}:
        clear.update((outer_x, y) for y in (0, 1, 8, 9))
    elif shape in {"angled", "gem"}:
        clear.update((outer_x, y) for y in (0, 1, 8, 9))
        clear.update((next_x, y) for y in (0, 9))
    elif shape == "notched":
        clear.update((outer_x, y) for y in (0, 4, 5, 9))
    elif shape == "spike":
        clear.update((outer_x, y) for y in (0, 1, 3, 6, 8, 9))
        clear.update((next_x, y) for y in (0, 9))
    elif shape == "void":
        clear.update((outer_x, y) for y in (0, 1, 2, 7, 8, 9))
    elif shape == "glitch":
        clear.update((outer_x, y) for y in ((0, 1, 4, 8, 9) if side == "left" else (0, 1, 5, 8, 9)))
    elif shape == "crystal":
        clear.update((outer_x, y) for y in (0, 1, 3, 6, 8, 9))
        clear.update((next_x, y) for y in (0, 9))
    elif shape == "hazard":
        clear.update((outer_x, y) for y in (0, 2, 5, 8, 9))

    for point in clear:
        img.putpixel(point, TRANSPARENT)


def make_background_piece(theme: Theme, piece: str) -> Image.Image:
    width = 3 if piece in {"left", "right"} else int(piece)
    img = Image.new("RGBA", (width, TEXTURE_HEIGHT), TRANSPARENT)
    rows = shade_rows(theme)
    px = img.load()
    for y, row_color in enumerate(rows):
        for x in range(width):
            px[x, y] = row_color
    decorate_background(img, theme)
    if piece in {"left", "right"}:
        clip_cap(img, piece, theme.shape)
        inner_x = width - 1 if piece == "left" else 0
        accent = color(theme.accent)
        img.putpixel((inner_x, 1), accent)
        img.putpixel((inner_x, 8), color(theme.shadow))
    return img


TINY_FONT = {
    "A": ("010", "101", "111", "101", "101"),
    "C": ("011", "100", "100", "100", "011"),
    "D": ("110", "101", "101", "101", "110"),
    "H": ("101", "101", "111", "101", "101"),
    "I": ("111", "010", "010", "010", "111"),
    "L": ("100", "100", "100", "100", "111"),
    "M": ("10001", "11011", "10101", "10001", "10001"),
    "N": ("1001", "1101", "1011", "1001", "1001"),
    "T": ("111", "010", "010", "010", "010"),
}


def text_pixel_width(text: str) -> int:
    width = 0
    for index, char in enumerate(text):
        width += len(TINY_FONT[char][0])
        if index != len(text) - 1:
            width += 1
    return width


def draw_tiny_text(draw: ImageDraw.ImageDraw, xy: tuple[int, int], text: str, fill: tuple[int, int, int, int]) -> None:
    x, y = xy
    for char in text:
        rows = TINY_FONT[char]
        for row_y, row in enumerate(rows):
            for col_x, bit in enumerate(row):
                if bit == "1":
                    draw.point((x + col_x, y + row_y), fill=fill)
        x += len(rows[0]) + 1


def crop_horizontal(img: Image.Image) -> Image.Image:
    alpha = img.getchannel("A")
    bbox = alpha.getbbox()
    if bbox is None:
        raise ValueError("Generated an empty sprite")
    return img.crop((bbox[0], 0, bbox[2], TEXTURE_HEIGHT))


def make_admin() -> Image.Image:
    img = Image.new("RGBA", (29, 10), TRANSPARENT)
    draw = ImageDraw.Draw(img)
    outline = color("#270306")
    red = color("#d21520")
    light = color("#ff5144")
    dark = color("#71060d")
    draw.polygon(((1, 0), (27, 0), (28, 1), (28, 8), (27, 9), (1, 9), (0, 8), (0, 1)), fill=outline)
    draw.rectangle((1, 1, 27, 8), fill=red)
    draw.line((2, 1, 26, 1), fill=light)
    draw.line((2, 8, 26, 8), fill=dark)
    draw.point((1, 2), fill=color("#ffb228"))
    draw.point((27, 7), fill=color("#ffb228"))
    draw_tiny_text(draw, (3, 2), "ADMIN", color("#fff2c7"))
    return crop_horizontal(img)


def make_prefix_badge(
    text: str,
    outline_hex: str,
    base_hex: str,
    light_hex: str,
    dark_hex: str,
    accent_hex: str,
    text_hex: str,
) -> Image.Image:
    """General-access prefix badge, drawn with the same bevel geometry as `make_admin`."""
    width = text_pixel_width(text) + 7
    img = Image.new("RGBA", (width, 10), TRANSPARENT)
    draw = ImageDraw.Draw(img)
    outline, base, light, dark, accent, text_color = (
        color(value) for value in (outline_hex, base_hex, light_hex, dark_hex, accent_hex, text_hex)
    )
    right = width - 1
    draw.polygon(
        ((1, 0), (right - 1, 0), (right, 1), (right, 8), (right - 1, 9), (1, 9), (0, 8), (0, 1)), fill=outline
    )
    draw.rectangle((1, 1, right - 1, 8), fill=base)
    draw.line((2, 1, right - 2, 1), fill=light)
    draw.line((2, 8, right - 2, 8), fill=dark)
    draw.point((1, 2), fill=accent)
    draw.point((right - 1, 7), fill=accent)
    draw_tiny_text(draw, (3, 2), text, text_color)
    return crop_horizontal(img)


def make_crown(width: int = 13) -> Image.Image:
    img = Image.new("RGBA", (width, 10), TRANSPARENT)
    d = ImageDraw.Draw(img)
    o, gold, hi, dark, jewel = map(color, ("#3b2100", "#e6a500", "#fff04a", "#8c5000", "#ef344c"))
    d.polygon(((0, 2), (2, 4), (3, 0), (6, 4), (9, 0), (10, 4), (12, 2), (11, 8), (1, 8)), fill=o)
    d.polygon(((1, 3), (3, 5), (4, 2), (6, 5), (8, 2), (9, 5), (11, 3), (10, 7), (2, 7)), fill=gold)
    d.line((3, 6, 9, 6), fill=hi)
    d.line((2, 8, 10, 8), fill=dark)
    d.point((6, 6), fill=jewel)
    d.point((0, 2), fill=hi)
    d.point((12, 2), fill=hi)
    return crop_horizontal(img)


def make_pentagram(width: int = 13) -> Image.Image:
    img = Image.new("RGBA", (width, 10), TRANSPARENT)
    d = ImageDraw.Draw(img)
    o, red, hi = map(color, ("#250208", "#b80c24", "#ff3b4c"))
    d.ellipse((1, 0, 11, 9), fill=o)
    d.ellipse((2, 1, 10, 8), outline=red)
    points = ((6, 1), (8, 7), (2, 3), (10, 3), (4, 7), (6, 1))
    d.line(points, fill=hi, width=1)
    d.point((0, 5), fill=red)
    d.point((12, 4), fill=red)
    return crop_horizontal(img)


def make_star(width: int = 11) -> Image.Image:
    img = Image.new("RGBA", (width, 10), TRANSPARENT)
    d = ImageDraw.Draw(img)
    o, gold, hi, dark = map(color, ("#3a2100", "#e9a900", "#fff35b", "#9b5900"))
    outer = ((5, 0), (7, 3), (10, 3), (8, 5), (9, 9), (5, 7), (1, 9), (2, 5), (0, 3), (3, 3))
    inner = ((5, 1), (6, 4), (9, 4), (7, 5), (8, 8), (5, 6), (2, 8), (3, 5), (1, 4), (4, 4))
    d.polygon(outer, fill=o)
    d.polygon(inner, fill=gold)
    d.line((4, 2, 6, 2), fill=hi)
    d.point((8, 8), fill=dark)
    return crop_horizontal(img)


def make_diamond(width: int = 11) -> Image.Image:
    img = Image.new("RGBA", (width, 10), TRANSPARENT)
    d = ImageDraw.Draw(img)
    o, cyan, hi, blue, dark = map(color, ("#002a3e", "#1acded", "#b5ffff", "#1687d2", "#075387"))
    d.polygon(((2, 0), (8, 0), (10, 3), (5, 9), (0, 3)), fill=o)
    d.polygon(((2, 1), (8, 1), (9, 3), (5, 8), (1, 3)), fill=cyan)
    d.polygon(((2, 2), (5, 1), (4, 4), (1, 3)), fill=hi)
    d.polygon(((5, 1), (8, 2), (9, 3), (6, 4)), fill=blue)
    d.polygon(((4, 4), (6, 4), (5, 8)), fill=dark)
    return crop_horizontal(img)


def make_wing(width: int = 15) -> Image.Image:
    img = Image.new("RGBA", (width, 10), TRANSPARENT)
    d = ImageDraw.Draw(img)
    o, blue, white, hi = map(color, ("#07152d", "#308bd6", "#d9efff", "#ffffff"))
    d.polygon(((14, 0), (11, 1), (8, 3), (5, 2), (6, 5), (2, 4), (4, 7), (0, 7), (5, 9), (9, 8), (12, 5)), fill=o)
    d.polygon(((13, 1), (10, 2), (8, 4), (6, 3), (7, 6), (3, 5), (5, 7), (2, 7), (6, 8), (9, 7), (11, 4)), fill=white)
    d.line((4, 6, 9, 5, 12, 2), fill=blue)
    d.line((7, 7, 10, 6), fill=hi)
    return crop_horizontal(img)


def make_skull(width: int = 11) -> Image.Image:
    img = Image.new("RGBA", (width, 10), TRANSPARENT)
    d = ImageDraw.Draw(img)
    o, bone, hi, shade = map(color, ("#12151a", "#dce2e6", "#ffffff", "#87909a"))
    d.polygon(((2, 0), (8, 0), (10, 2), (10, 6), (8, 8), (8, 9), (2, 9), (2, 8), (0, 6), (0, 2)), fill=o)
    d.polygon(((2, 1), (8, 1), (9, 3), (9, 6), (7, 7), (7, 8), (3, 8), (3, 7), (1, 6), (1, 3)), fill=bone)
    d.rectangle((2, 3, 4, 5), fill=o)
    d.rectangle((6, 3, 8, 5), fill=o)
    d.point((5, 6), fill=o)
    d.point((3, 1), fill=hi)
    d.line((4, 8, 6, 8), fill=shade)
    return crop_horizontal(img)


def make_eye(width: int = 15) -> Image.Image:
    img = Image.new("RGBA", (width, 10), TRANSPARENT)
    d = ImageDraw.Draw(img)
    o, teal, pale, green, dark = map(color, ("#031b22", "#1d9aa8", "#9cfff2", "#58dc38", "#073e22"))
    d.polygon(((0, 5), (3, 1), (7, 0), (11, 1), (14, 5), (11, 8), (7, 9), (3, 8)), fill=o)
    d.polygon(((2, 5), (4, 2), (7, 1), (10, 2), (12, 5), (10, 7), (7, 8), (4, 7)), fill=pale)
    d.ellipse((4, 1, 10, 8), fill=teal)
    d.rectangle((6, 2, 8, 7), fill=green)
    d.rectangle((7, 3, 8, 6), fill=dark)
    d.point((6, 2), fill=color("#ffffff"))
    return crop_horizontal(img)


def make_lightning(width: int = 9) -> Image.Image:
    img = Image.new("RGBA", (width, 10), TRANSPARENT)
    d = ImageDraw.Draw(img)
    o, gold, hi, orange = map(color, ("#3b2200", "#f2b500", "#fff760", "#e56800"))
    outer = ((5, 0), (8, 0), (6, 3), (8, 3), (2, 9), (3, 5), (0, 5))
    inner = ((5, 1), (7, 1), (5, 4), (6, 4), (3, 7), (4, 4), (2, 4))
    d.polygon(outer, fill=o)
    d.polygon(inner, fill=gold)
    d.line((5, 1, 6, 1), fill=hi)
    d.point((2, 8), fill=orange)
    return crop_horizontal(img)


def make_flame(width: int = 10) -> Image.Image:
    img = Image.new("RGBA", (width, 10), TRANSPARENT)
    d = ImageDraw.Draw(img)
    o, red, orange, yellow, pale = map(color, ("#330906", "#df2608", "#ff7509", "#ffc928", "#fff275"))
    d.polygon(((5, 0), (7, 3), (9, 4), (9, 7), (7, 9), (2, 9), (0, 7), (1, 4), (3, 5), (3, 2)), fill=o)
    d.polygon(((5, 1), (6, 4), (8, 4), (8, 7), (6, 8), (2, 8), (1, 7), (2, 5), (4, 6), (4, 3)), fill=red)
    d.polygon(((5, 3), (7, 6), (6, 8), (3, 8), (2, 7), (4, 5)), fill=orange)
    d.polygon(((5, 5), (6, 7), (5, 8), (4, 8), (3, 7)), fill=yellow)
    d.point((5, 6), fill=pale)
    return crop_horizontal(img)


def make_glitch(width: int = 15, variant: str = "rgb") -> Image.Image:
    """A dense, deterministic static/corruption noise block, not a clean icon silhouette."""
    img = Image.new("RGBA", (width, 10), TRANSPARENT)
    palettes = {
        "rgb": ("#03070b", "#11deed", "#ed28dc", "#fafafa"),
        "red": ("#190307", "#ff213f", "#851020", "#ffd5d8"),
        "blue": ("#020c22", "#22bcff", "#1d4fdd", "#d8f7ff"),
        "purple": ("#10021c", "#d62fff", "#6414b9", "#f4c9ff"),
    }
    dark, primary, secondary, hi = map(color, palettes[variant])
    salt = GLITCH_SUFFIX_NOISE_SALTS[variant]
    px = img.load()
    for y in range(10):
        for x in range(width):
            bucket = qchat_static_bucket(x, y, salt, 10)
            if bucket < 4:
                px[x, y] = dark
            elif bucket < 6:
                px[x, y] = secondary
            elif bucket < 8:
                px[x, y] = primary
            else:
                px[x, y] = hi
    return crop_horizontal(img)


def make_void(width: int = 12) -> Image.Image:
    img = Image.new("RGBA", (width, 10), TRANSPARENT)
    d = ImageDraw.Draw(img)
    o, dark, purple, hi = map(color, ("#08030f", "#160722", "#7b18b6", "#d744ff"))
    d.ellipse((1, 0, 10, 9), fill=o)
    d.ellipse((2, 1, 9, 8), fill=purple)
    d.ellipse((3, 2, 8, 7), fill=dark)
    d.arc((1, 0, 10, 9), 190, 320, fill=hi)
    d.point((0, 2), fill=purple)
    d.point((11, 7), fill=hi)
    return crop_horizontal(img)


def make_heart(width: int = 10) -> Image.Image:
    img = Image.new("RGBA", (width, 10), TRANSPARENT)
    d = ImageDraw.Draw(img)
    o, pink, red, hi = map(color, ("#41091c", "#ff3f7a", "#d3154e", "#ffb0c7"))
    d.polygon(((1, 1), (4, 1), (5, 3), (6, 1), (9, 1), (9, 5), (5, 9), (0, 5), (0, 2)), fill=o)
    d.polygon(((1, 2), (4, 2), (5, 4), (6, 2), (8, 2), (8, 5), (5, 8), (1, 5)), fill=pink)
    d.polygon(((5, 5), (8, 3), (8, 5), (5, 8)), fill=red)
    d.point((2, 2), fill=hi)
    return crop_horizontal(img)


def make_spark(width: int = 9) -> Image.Image:
    img = Image.new("RGBA", (width, 10), TRANSPARENT)
    d = ImageDraw.Draw(img)
    o, gold, hi, cyan = map(color, ("#372100", "#ffc91c", "#fff7a0", "#43eaff"))
    d.polygon(((4, 0), (5, 3), (8, 4), (5, 5), (4, 9), (3, 5), (0, 4), (3, 3)), fill=o)
    d.polygon(((4, 1), (4, 4), (7, 4), (4, 5), (4, 8), (3, 5), (1, 4), (4, 4)), fill=gold)
    d.point((4, 2), fill=hi)
    d.point((8, 1), fill=cyan)
    d.point((0, 8), fill=cyan)
    return crop_horizontal(img)


def make_cross(width: int = 9) -> Image.Image:
    img = Image.new("RGBA", (width, 10), TRANSPARENT)
    d = ImageDraw.Draw(img)
    o, gold, hi, shadow = map(color, ("#3a2400", "#eab20b", "#fff07a", "#946200"))
    d.polygon(((3, 0), (6, 0), (6, 3), (8, 3), (8, 6), (6, 6), (6, 9), (3, 9), (3, 6), (0, 6), (0, 3), (3, 3)), fill=o)
    d.polygon(((4, 1), (5, 1), (5, 4), (7, 4), (7, 5), (5, 5), (5, 8), (4, 8), (4, 5), (1, 5), (1, 4), (4, 4)), fill=gold)
    d.line((4, 1, 5, 1), fill=hi)
    d.line((5, 6, 5, 8), fill=shadow)
    return crop_horizontal(img)


def make_moon(width: int = 9) -> Image.Image:
    img = Image.new("RGBA", (width, 10), TRANSPARENT)
    d = ImageDraw.Draw(img)
    o, blue, pale, white = map(color, ("#071b42", "#228ee1", "#9deaff", "#e8ffff"))
    d.ellipse((0, 0, 8, 9), fill=o)
    d.ellipse((1, 1, 7, 8), fill=blue)
    d.ellipse((4, 0, 8, 6), fill=TRANSPARENT)
    d.line((2, 2, 3, 1), fill=pale)
    d.point((1, 4), fill=white)
    return crop_horizontal(img)


def make_pixel_wing(width: int = 13) -> Image.Image:
    img = Image.new("RGBA", (width, 10), TRANSPARENT)
    d = ImageDraw.Draw(img)
    o, blue, white, hi = map(color, ("#081a3a", "#3188d5", "#d8f0ff", "#ffffff"))
    d.polygon(((0, 1), (3, 2), (5, 4), (7, 4), (9, 2), (12, 1), (11, 5), (9, 8), (7, 6), (5, 6), (3, 8), (1, 5)), fill=o)
    d.polygon(((1, 2), (4, 3), (5, 5), (3, 6), (2, 4)), fill=white)
    d.polygon(((11, 2), (8, 3), (7, 5), (9, 6), (10, 4)), fill=white)
    d.line((2, 3, 4, 4), fill=hi)
    d.line((8, 4, 10, 3), fill=blue)
    return crop_horizontal(img)


def make_prefix(name: str) -> Image.Image:
    # White background / black letters, matching the "white" background theme's bevel palette.
    white_badge = ("#343943", "#e8edf2", "#ffffff", "#aab2bd", "#cbd4df", "#151a21")
    makers = {
        "admin": make_admin,
        "ltn": lambda: make_prefix_badge("LTN", *white_badge),
        "mtn": lambda: make_prefix_badge("MTN", *white_badge),
        "htn": lambda: make_prefix_badge("HTN", *white_badge),
        "chad": lambda: make_prefix_badge("CHAD", *white_badge),
        "crown": make_crown,
        "pentagram": make_pentagram,
        "star": make_star,
        "diamond": make_diamond,
        "wing": make_wing,
        "skull": make_skull,
        "eye": make_eye,
        "lightning": make_lightning,
        "flame": make_flame,
        "glitch": make_glitch,
        "void": make_void,
    }
    return makers[name]()


def make_suffix(name: str) -> Image.Image:
    makers = {
        "heart": make_heart,
        "flame": lambda: make_flame(10),
        "spark": make_spark,
        "star": lambda: make_star(11),
        "diamond": lambda: make_diamond(11),
        "cross": make_cross,
        "glitch": lambda: make_glitch(15, "rgb"),
        "glitch_red": lambda: make_glitch(15, "red"),
        "glitch_blue": lambda: make_glitch(15, "blue"),
        "glitch_purple": lambda: make_glitch(15, "purple"),
        "eye": lambda: make_eye(15),
        "moon": make_moon,
        "void": lambda: make_void(12),
        "lightning": lambda: make_lightning(9),
        "pixel_wing": make_pixel_wing,
        "crown": make_crown,
        "pentagram": make_pentagram,
        "wing": make_wing,
        "skull": make_skull,
    }
    return makers[name]()


GLITCH_PALETTES = {
    "glitch": ("#071018", "#11deed", "#ed28dc", "#fafafa"),
    "glitch_red": ("#190307", "#ff213f", "#851020", "#ffd5d8"),
    "glitch_blue": ("#020c22", "#22bcff", "#1d4fdd", "#d8f7ff"),
    "glitch_purple": ("#10021c", "#d62fff", "#6414b9", "#f4c9ff"),
}


def make_glitch_frame(base: Image.Image, cosmetic_id: str, state: str, salt: str = "") -> Image.Image:
    """Create one static server-selected frame without changing glyph geometry.

    Only RGB values underneath the original binary alpha mask are altered. This
    makes every state keep exactly the same bitmap dimensions, ink bounds and
    Minecraft advance while still producing a visible, short glitch burst.
    """
    if state not in FRAME_STATES:
        raise ValueError(f"Unknown glitch frame state: {state}")
    frame = base.copy()
    if state == "idle":
        return frame

    dark, primary, secondary, highlight = (color(value) for value in GLITCH_PALETTES[cosmetic_id])
    palette = (dark, primary, secondary, highlight)
    source = base.load()
    pixels = frame.load()
    ink = [
        (x, y)
        for y in range(frame.height)
        for x in range(frame.width)
        if source[x, y][3] == 255
    ]
    if not ink:
        raise ValueError(f"Cannot animate empty glyph {cosmetic_id}/{salt}")

    seed = sum(ord(char) for char in f"{cosmetic_id}:{salt}")
    state_index = FRAME_STATES.index(state)

    if state == "tear":
        tear_row = 2 + seed % 5
        direction = -1 if seed % 2 else 1
        for x, y in ink:
            if y not in (tear_row, tear_row + 1):
                continue
            source_x = x - direction
            shifted = source[source_x, y] if 0 <= source_x < frame.width else TRANSPARENT
            pixels[x, y] = shifted if shifted[3] == 255 else primary
        for x, y in ink:
            if y == tear_row and (x + seed) % 5 == 0:
                pixels[x, y] = highlight
    elif state == "echo":
        for x, y in ink:
            marker = (x + y * 3 + seed) % 9
            if marker == 0:
                pixels[x, y] = primary
            elif marker == 1:
                pixels[x, y] = secondary
        echo_row = 1 if seed % 2 else 8
        for x, y in ink:
            if y == echo_row and (x + seed) % 4 in (0, 1):
                pixels[x, y] = highlight
    elif state == "fragment":
        for x, y in ink:
            marker = (x * 5 + y * 7 + seed) % 17
            if marker == 0:
                pixels[x, y] = highlight
            elif marker == 1:
                pixels[x, y] = dark
            elif marker == 2:
                pixels[x, y] = secondary
    else:  # recovery
        recovery_row = 6 + seed % 2
        for x, y in ink:
            if y == recovery_row and (x + seed) % 5 in (0, 1):
                pixels[x, y] = secondary
            elif (x + y + seed) % 23 == 0:
                pixels[x, y] = primary

    # Guarantee a deterministic visible marker even on one-pixel-wide segments.
    # Each non-idle state uses a different anchor and palette entry.
    anchor = ink[(seed + state_index * 7) % len(ink)]
    marker = palette[state_index - 1]
    if marker == source[anchor[0], anchor[1]]:
        marker = palette[state_index % len(palette)]
    pixels[anchor[0], anchor[1]] = marker
    return frame


RAINBOW_ANCHORS = tuple(map(color, (
    "#ba3d52", "#d26a36", "#d0a936", "#55a85d",
    "#2e9e9e", "#4274bd", "#7450ae", "#a64789",
)))


def rainbow_flow_color(position: int) -> tuple[int, int, int, int]:
    period = len(RAINBOW_ANCHORS) * 8
    position %= period
    anchor = position // 8
    progress = (position % 8) / 8.0
    start = RAINBOW_ANCHORS[anchor]
    end = RAINBOW_ANCHORS[(anchor + 1) % len(RAINBOW_ANCHORS)]
    return tuple(round(start[channel] + (end[channel] - start[channel]) * progress)
                 for channel in range(3)) + (255,)


def tone(pixel: tuple[int, int, int, int], factor: float) -> tuple[int, int, int, int]:
    return tuple(min(255, max(0, round(channel * factor))) for channel in pixel[:3]) + (255,)


def mark_shader_animation(image: Image.Image, marker_alpha: int) -> Image.Image:
    """Tag opaque pixels for the time-based text shader with a subtle fallback-safe marker."""
    result = image.copy()
    pixels = result.load()
    for y in range(result.height):
        for x in range(result.width):
            red, green, blue, alpha = pixels[x, y]
            if alpha == 0:
                continue
            pixels[x, y] = (
                (red & 0xF0) | CLIENT_MARKER_RGB_NIBBLES[0],
                (green & 0xF0) | CLIENT_MARKER_RGB_NIBBLES[1],
                (blue & 0xF0) | CLIENT_MARKER_RGB_NIBBLES[2],
                marker_alpha,
            )
    return result


def concept_marker_alpha(theme_id: str) -> int:
    effect = BACKGROUND_SHADER_EFFECTS[theme_id]
    if effect.animation_class != "CONTINUOUS_PROCEDURAL":
        raise ValueError(f"{theme_id} is not a continuous procedural background")
    return effect.marker_alpha


def glitch_background_marker_alpha(theme_id: str) -> int:
    effect = BACKGROUND_SHADER_EFFECTS[theme_id]
    if effect.animation_class != "GLITCH_BURST":
        raise ValueError(f"{theme_id} is not a glitch background")
    return effect.marker_alpha


def glitch_suffix_marker_alpha(suffix_id: str) -> int:
    return SUFFIX_SHADER_EFFECTS[suffix_id].marker_alpha


def make_concept_loop_frame(
    base: Image.Image,
    theme: Theme,
    state: str,
    salt: str = "",
) -> Image.Image:
    """Draw a quiet, theme-specific loop while preserving the exact alpha geometry."""
    if state not in LOOP_STATES:
        raise ValueError(f"Unknown loop frame: {state}")
    phase = LOOP_STATES.index(state)
    result = base.copy()
    source = base.load()
    pixels = result.load()
    primary = color(theme.base)
    highlight = color(theme.highlight)
    shadow = color(theme.shadow)
    accent = color(theme.accent)
    ink = []

    for y in range(base.height):
        for x in range(base.width):
            if source[x, y][3] == 0:
                continue
            ink.append((x, y))
            edge = y in (0, base.height - 1)
            if theme.id == "rainbow_flow":
                value = rainbow_flow_color(x + phase * 8)
                pixels[x, y] = tone(value, 0.48 if edge else 1.12 if y == 1 else 0.78)
            elif theme.id == "aqua_float":
                wave = (x + phase) % 8
                value = primary
                if y == 2 + (wave // 4) and wave in (0, 1, 4, 5):
                    value = highlight
                elif y == 6 - (wave // 4) and wave in (2, 3, 6, 7):
                    value = accent
                elif (x * 3 + y + phase) % 13 == 0:
                    value = shadow
                pixels[x, y] = tone(value, 0.55 if edge else 0.92)
            elif theme.id == "slime_flow":
                local_x = (x - phase) % 8
                blob = (local_x - 1) ** 2 + (y - 3) ** 2 <= 2 \
                    or (local_x - 6) ** 2 + (y - 6) ** 2 <= 2
                value = accent if blob else highlight if y == 2 and local_x in (3, 4) else primary
                pixels[x, y] = tone(value, 0.50 if edge else 0.82)
            elif theme.id == "lava_flow":
                crack = (x + phase + y * 2) % 9
                value = accent if crack == 0 else highlight if crack == 1 else primary
                if y in (3, 7) and (x - phase) % 7 == 0:
                    value = accent
                pixels[x, y] = tone(value, 0.46 if edge else 0.88)
            elif theme.id == "void_drift":
                drift = (x - phase + y * 3) % 17
                value = accent if drift == 0 else highlight if drift == 1 else primary
                pixels[x, y] = tone(value, 0.58 if edge else 0.72)
            elif theme.id == "ice_shimmer":
                sweep = (x + y + phase) % 8
                value = accent if sweep == 0 else highlight if sweep == 1 else primary
                if (x * 2 - y + phase) % 19 == 0:
                    value = color("#ffffff")
                pixels[x, y] = tone(value, 0.62 if edge else 0.92)
            elif theme.id == "toxic_bubbles":
                local_x = (x + phase) % 8
                ring = (local_x, y) in {
                    (1, 2), (0, 3), (2, 3), (1, 4),
                    (6, 5), (5, 6), (7, 6), (6, 7),
                }
                value = accent if ring else highlight if (local_x + y) % 17 == 0 else primary
                pixels[x, y] = tone(value, 0.50 if edge else 0.78)
            elif theme.id == "neon_scan":
                scan_y = 1 + phase
                value = accent if y == scan_y else highlight if y == scan_y - 1 else primary
                pixels[x, y] = tone(value, 0.48 if edge else 0.74)
            else:
                raise ValueError(f"No concept animation painter for {theme.id}")

    if not ink:
        raise ValueError(f"Cannot animate empty concept glyph {theme.id}/{salt}")
    # A subtle deterministic phase pixel also guarantees distinct tiny 1px segment frames.
    anchor = ink[(phase * 3 + sum(map(ord, salt))) % len(ink)]
    phase_tones = (shadow, primary, highlight, accent, shadow, primary, accent, highlight)
    pixels[anchor[0], anchor[1]] = phase_tones[phase]
    return result


def animated_codepoints() -> tuple[
    dict[tuple[str, str], int],
    dict[tuple[str, str], int],
    dict[tuple[str, str, str], int],
]:
    prefixes = {
        (name, state): ANIMATED_PREFIX_BASE + name_index * len(FRAME_STATES) + state_index
        for name_index, name in enumerate(GLITCH_PREFIX_NAMES)
        for state_index, state in enumerate(FRAME_STATES)
    }
    suffixes = {
        (name, state): ANIMATED_SUFFIX_BASE + name_index * len(FRAME_STATES) + state_index
        for name_index, name in enumerate(GLITCH_SUFFIX_NAMES)
        for state_index, state in enumerate(FRAME_STATES)
    }
    backgrounds = {
        (name, state, piece): ANIMATED_BACKGROUND_BASE
        + ((name_index * len(FRAME_STATES) + state_index) * len(PIECE_NAMES))
        + piece_index
        for name_index, name in enumerate(GLITCH_BACKGROUND_NAMES)
        for state_index, state in enumerate(FRAME_STATES)
        for piece_index, piece in enumerate(PIECE_NAMES)
    }
    return prefixes, suffixes, backgrounds


def save_png(img: Image.Image, path: Path) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path, format="PNG", optimize=False, compress_level=9)


def codepoint(value: int) -> str:
    return f"U+{value:04X}"


def background_codepoints() -> dict[str, dict[str, int]]:
    result: dict[str, dict[str, int]] = {}
    legacy_cursor = BACKGROUND_BASE
    concept_cursor = CONCEPT_STATIC_BACKGROUND_BASE
    for theme in THEMES:
        result[theme.id] = {}
        for piece in PIECE_NAMES:
            if theme.group == "concept":
                result[theme.id][piece] = concept_cursor
                concept_cursor += 1
            else:
                result[theme.id][piece] = legacy_cursor
                legacy_cursor += 1
    return result


def write_json(path: Path, payload: object) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(payload, indent=2, ensure_ascii=True) + "\n", encoding="utf-8", newline="\n")


def make_font_jsons(
    bg_codes: dict[str, dict[str, int]],
) -> None:
    background_providers = []
    for theme in THEMES:
        for piece in PIECE_NAMES:
            background_providers.append({
                "type": "bitmap",
                "file": f"qchat:font/backgrounds/{theme.id}/{piece}.png",
                "ascent": FONT_ASCENT,
                "height": FONT_HEIGHT,
                "chars": [chr(bg_codes[theme.id][piece])],
            })

    model_providers = []
    for name in PREFIX_NAMES:
        model_providers.append({
            "type": "bitmap",
            "file": f"qchat:font/prefixes/{name}.png",
            "ascent": FONT_ASCENT,
            "height": FONT_HEIGHT,
            "chars": [chr(PREFIX_GLYPHS[name])],
        })
    for name in SUFFIX_NAMES:
        model_providers.append({
            "type": "bitmap",
            "file": f"qchat:font/suffixes/{name}.png",
            "ascent": FONT_ASCENT,
            "height": FONT_HEIGHT,
            "chars": [chr(SUFFIX_GLYPHS[name])],
        })

    animated_prefix_codes, animated_suffix_codes, animated_background_codes = animated_codepoints()
    animation_providers = []
    for name in GLITCH_PREFIX_NAMES:
        for state in FRAME_STATES:
            animation_providers.append({
                "type": "bitmap",
                "file": f"qchat:font/frames/prefixes/{name}/{state}.png",
                "ascent": FONT_ASCENT,
                "height": FONT_HEIGHT,
                "chars": [chr(animated_prefix_codes[(name, state)])],
            })
    for name in GLITCH_SUFFIX_NAMES:
        for state in FRAME_STATES:
            animation_providers.append({
                "type": "bitmap",
                "file": f"qchat:font/frames/suffixes/{name}/{state}.png",
                "ascent": FONT_ASCENT,
                "height": FONT_HEIGHT,
                "chars": [chr(animated_suffix_codes[(name, state)])],
            })
    for name in GLITCH_BACKGROUND_NAMES:
        for state in FRAME_STATES:
            for piece in PIECE_NAMES:
                animation_providers.append({
                    "type": "bitmap",
                    "file": f"qchat:font/frames/backgrounds/{name}/{state}/{piece}.png",
                    "ascent": FONT_ASCENT,
                    "height": FONT_HEIGHT,
                    "chars": [chr(animated_background_codes[(name, state, piece)])],
                })
    positive = {chr(POSITIVE_SPACE_BASE + index): width for index, width in enumerate((*SEGMENT_WIDTHS, 128))}
    negative = {chr(NEGATIVE_SPACE_BASE + index): -width for index, width in enumerate((*SEGMENT_WIDTHS, 128))}

    write_json(FONT_DIR / "backgrounds.json", {"providers": background_providers})
    write_json(FONT_DIR / "models.json", {"providers": model_providers})
    write_json(FONT_DIR / "animations.json", {"providers": animation_providers})
    write_json(FONT_DIR / "spaces.json", {"providers": [{"type": "space", "advances": {**positive, **negative}}]})


PIXEL_FONT = {
    "A": ("01110", "10001", "10001", "11111", "10001", "10001", "10001"),
    "B": ("11110", "10001", "10001", "11110", "10001", "10001", "11110"),
    "C": ("01111", "10000", "10000", "10000", "10000", "10000", "01111"),
    "D": ("11110", "10001", "10001", "10001", "10001", "10001", "11110"),
    "E": ("11111", "10000", "10000", "11110", "10000", "10000", "11111"),
    "F": ("11111", "10000", "10000", "11110", "10000", "10000", "10000"),
    "G": ("01111", "10000", "10000", "10111", "10001", "10001", "01111"),
    "H": ("10001", "10001", "10001", "11111", "10001", "10001", "10001"),
    "I": ("1", "1", "1", "1", "1", "1", "1"),
    "J": ("00111", "00010", "00010", "00010", "00010", "10010", "01100"),
    "K": ("10001", "10010", "10100", "11000", "10100", "10010", "10001"),
    "L": ("10000", "10000", "10000", "10000", "10000", "10000", "11111"),
    "M": ("10001", "11011", "10101", "10101", "10001", "10001", "10001"),
    "N": ("10001", "11001", "10101", "10011", "10001", "10001", "10001"),
    "O": ("01110", "10001", "10001", "10001", "10001", "10001", "01110"),
    "P": ("11110", "10001", "10001", "11110", "10000", "10000", "10000"),
    "Q": ("01110", "10001", "10001", "10001", "10101", "10010", "01101"),
    "R": ("11110", "10001", "10001", "11110", "10100", "10010", "10001"),
    "S": ("01111", "10000", "10000", "01110", "00001", "00001", "11110"),
    "T": ("11111", "00100", "00100", "00100", "00100", "00100", "00100"),
    "U": ("10001", "10001", "10001", "10001", "10001", "10001", "01110"),
    "V": ("10001", "10001", "10001", "10001", "10001", "01010", "00100"),
    "W": ("10001", "10001", "10001", "10101", "10101", "11011", "10001"),
    "X": ("10001", "10001", "01010", "00100", "01010", "10001", "10001"),
    "Y": ("10001", "10001", "01010", "00100", "00100", "00100", "00100"),
    "Z": ("11111", "00001", "00010", "00100", "01000", "10000", "11111"),
    "0": ("01110", "10001", "10011", "10101", "11001", "10001", "01110"),
    "1": ("010", "110", "010", "010", "010", "010", "111"),
    "2": ("11110", "00001", "00001", "01110", "10000", "10000", "11111"),
    "3": ("11110", "00001", "00001", "01110", "00001", "00001", "11110"),
    "4": ("10010", "10010", "10010", "11111", "00010", "00010", "00010"),
    "5": ("11111", "10000", "10000", "11110", "00001", "00001", "11110"),
    "6": ("01111", "10000", "10000", "11110", "10001", "10001", "01110"),
    "7": ("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
    "8": ("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
    "9": ("01110", "10001", "10001", "01111", "00001", "00001", "11110"),
    "_": ("00000", "00000", "00000", "00000", "00000", "00000", "11111"),
    "-": ("000", "000", "000", "111", "000", "000", "000"),
    "/": ("00001", "00010", "00010", "00100", "01000", "01000", "10000"),
    "+": ("000", "010", "010", "111", "010", "010", "000"),
    ":": ("0", "1", "0", "0", "1", "0", "0"),
    ".": ("0", "0", "0", "0", "0", "0", "1"),
    " ": ("000", "000", "000", "000", "000", "000", "000"),
    "a": ("0000", "0000", "0110", "0001", "0111", "1001", "0111"),
    "e": ("0000", "0000", "0110", "1001", "1111", "1000", "0111"),
    "f": ("0011", "0100", "1110", "0100", "0100", "0100", "0100"),
    "h": ("1000", "1000", "1010", "1101", "1001", "1001", "1001"),
    "i": ("1", "0", "1", "1", "1", "1", "1"),
    "m": ("00000", "00000", "11010", "10101", "10101", "10101", "10101"),
    "o": ("0000", "0000", "0110", "1001", "1001", "1001", "0110"),
    "p": ("0000", "0000", "1110", "1001", "1110", "1000", "1000"),
    "r": ("0000", "0000", "1011", "1100", "1000", "1000", "1000"),
    "u": ("0000", "0000", "1001", "1001", "1001", "1011", "0111"),
}

def pixel_text_width(text: str) -> int:
    if not text:
        return 0
    return sum(len(PIXEL_FONT.get(char, PIXEL_FONT[char.upper()])[0]) + 1 for char in text) - 1


def draw_pixel_text(
    image: Image.Image,
    xy: tuple[int, int],
    text: str,
    fill: tuple[int, int, int, int],
    max_width: int | None = None,
) -> None:
    x, y = xy
    origin = x
    for char in text:
        rows = PIXEL_FONT.get(char, PIXEL_FONT.get(char.upper(), PIXEL_FONT[" "]))
        glyph_width = len(rows[0])
        if max_width is not None and x + glyph_width - origin > max_width:
            break
        for row_y, row in enumerate(rows):
            for col_x, bit in enumerate(row):
                if bit == "1":
                    image.putpixel((x + col_x, y + row_y), fill)
        x += glyph_width + 1


def decompose_width(width: int) -> list[int]:
    parts: list[int] = []
    remaining = width
    for segment in reversed(SEGMENT_WIDTHS):
        while remaining >= segment:
            parts.append(segment)
            remaining -= segment
    if remaining:
        raise AssertionError(f"Could not decompose {width}")
    return parts


def compose_badge(theme: Theme, name: str, background_images: dict[tuple[str, str], Image.Image]) -> Image.Image:
    text_width = pixel_text_width(name)
    padding_left = 5
    padding_right = 5
    left_cap = background_images[(theme.id, "left")]
    right_cap = background_images[(theme.id, "right")]
    target_width = text_width + padding_left + padding_right
    body_width = target_width - left_cap.width - right_cap.width
    parts = [left_cap]
    parts.extend(background_images[(theme.id, str(width))] for width in decompose_width(body_width))
    parts.append(right_cap)
    result = Image.new("RGBA", (sum(part.width for part in parts), TEXTURE_HEIGHT), TRANSPARENT)
    cursor = 0
    for part in parts:
        result.alpha_composite(part, (cursor, 0))
        cursor += part.width
    if result.width != target_width:
        raise AssertionError(f"Preview/runtime background width mismatch for {name}: {result.width} != {target_width}")
    draw_pixel_text(result, (padding_left, 1), name, color(theme.text_color))
    return result


def draw_panel(img: Image.Image, box: tuple[int, int, int, int]) -> None:
    d = ImageDraw.Draw(img)
    d.rectangle(box, fill=color("#111a29"), outline=color("#33465d"))
    x0, y0, x1, _ = box
    d.line((x0 + 1, y0 + 1, x1 - 1, y0 + 1), fill=color("#465d78"))


def make_preview(
    background_images: dict[tuple[str, str], Image.Image],
    prefixes: dict[str, Image.Image],
    suffixes: dict[str, Image.Image],
    animated_prefixes: dict[tuple[str, str], Image.Image],
    animated_suffixes: dict[tuple[str, str], Image.Image],
    animated_backgrounds: dict[tuple[str, str, str], Image.Image],
) -> None:
    logical_width = 840
    prefix_rows = (len(PREFIX_NAMES) + 3) // 4
    suffix_rows = (len(SUFFIX_NAMES) + 4) // 5
    prefix_top = 30
    suffix_title = prefix_top + prefix_rows * 18 + 4
    suffix_top = suffix_title + 12
    animation_title = suffix_top + suffix_rows * 18 + 6
    animation_top = animation_title + 18
    animation_rows = (
        len(GLITCH_PREFIX_NAMES) + len(GLITCH_SUFFIX_NAMES)
        + len(GLITCH_BACKGROUND_NAMES) + 1 + len(CONCEPT_BACKGROUND_NAMES)
    )
    background_title = animation_top + animation_rows * 15 + 6
    backgrounds_top = background_title + 14
    logical_height = backgrounds_top + len(THEMES) * 13 + 20
    img = Image.new("RGBA", (logical_width, logical_height), color("#09101c"))
    d = ImageDraw.Draw(img)

    for y in range(logical_height):
        stripe = 1 if (y // 8) % 2 else 0
        shade = (9 + stripe * 2, 16 + stripe * 2, 28 + stripe * 3, 255)
        d.line((0, y, logical_width - 1, y), fill=shade)

    draw_panel(img, (4, 4, logical_width - 5, 19))
    draw_pixel_text(img, (10, 8), "QCHAT COSMETIC LIBRARY / MC 1.21.11", color("#f4f8ff"))

    draw_pixel_text(img, (6, 22), "PREFIX MODELS", color("#58ddff"))
    card_w = 138
    for index, name in enumerate(PREFIX_NAMES):
        col, row = index % 4, index // 4
        x, y = 4 + col * card_w, prefix_top + row * 18
        draw_panel(img, (x, y, x + card_w - 3, y + 14))
        sprite = prefixes[name]
        img.alpha_composite(sprite, (x + 4, y + 2))
        draw_pixel_text(img, (x + 38, y + 4), name.upper(), color("#e8eef7"), card_w - 44)

    draw_pixel_text(img, (6, suffix_title), "SUFFIX MODELS", color("#ff78dc"))
    suffix_card_w = 110
    for index, name in enumerate(SUFFIX_NAMES):
        col, row = index % 5, index // 5
        x, y = 4 + col * suffix_card_w, suffix_top + row * 18
        draw_panel(img, (x, y, x + suffix_card_w - 3, y + 14))
        sprite = suffixes[name]
        img.alpha_composite(sprite, (x + 3, y + 2))
        draw_pixel_text(img, (x + 23, y + 4), name.upper(), color("#e8eef7"), suffix_card_w - 28)

    draw_pixel_text(img, (6, animation_title), "LEGACY FRAMES / STABLE GEOMETRY", color("#a969ff"))
    frame_x = (118, 203, 288, 373, 458)
    for x, state in zip(frame_x, FRAME_STATES):
        draw_pixel_text(img, (x, animation_title + 9), state.upper(), color("#8fa6c2"), 78)

    animation_row = 0
    for name in GLITCH_PREFIX_NAMES:
        y = animation_top + animation_row * 15
        draw_panel(img, (4, y, logical_width - 5, y + 12))
        draw_pixel_text(img, (8, y + 3), f"PFX {name}".upper(), color("#45e8f2"), 102)
        for x, state in zip(frame_x, FRAME_STATES):
            img.alpha_composite(animated_prefixes[(name, state)], (x + 25, y + 1))
        animation_row += 1
    for name in GLITCH_SUFFIX_NAMES:
        y = animation_top + animation_row * 15
        draw_panel(img, (4, y, logical_width - 5, y + 12))
        draw_pixel_text(img, (8, y + 3), f"SFX {name}".upper(), color("#ff69dc"), 102)
        for x, state in zip(frame_x, FRAME_STATES):
            img.alpha_composite(animated_suffixes[(name, state)], (x + 25, y + 1))
        animation_row += 1
    themes_by_id = {theme.id: theme for theme in THEMES}
    for name in GLITCH_BACKGROUND_NAMES:
        y = animation_top + animation_row * 15
        theme = themes_by_id[name]
        draw_panel(img, (4, y, logical_width - 5, y + 12))
        draw_pixel_text(img, (8, y + 3), f"BG {name}".upper(), color(theme.accent), 102)
        for x, state in zip(frame_x, FRAME_STATES):
            frame_pieces = {
                (name, piece): animated_backgrounds[(name, state, piece)]
                for piece in PIECE_NAMES
            }
            badge = compose_badge(theme, "GLITCH", frame_pieces)
            img.alpha_composite(badge, (x + 8, y + 1))
        animation_row += 1
    y = animation_top + animation_row * 15
    draw_panel(img, (4, y, logical_width - 5, y + 12))
    draw_pixel_text(img, (8, y + 3), "CONTINUOUS SHADER SAMPLES: 0 / 2 / 3 / 6 / 7", color("#58ddff"), 400)
    animation_row += 1
    loop_preview_states = ("loop_0", "loop_2", "loop_3", "loop_6", "loop_7")
    for name in CONCEPT_BACKGROUND_NAMES:
        y = animation_top + animation_row * 15
        theme = themes_by_id[name]
        draw_panel(img, (4, y, logical_width - 5, y + 12))
        draw_pixel_text(img, (8, y + 3), f"GPU {name}".upper(), color(theme.accent), 102)
        for x, state in zip(frame_x, loop_preview_states):
            frame_pieces = {
                (name, piece): animated_backgrounds[(name, state, piece)]
                for piece in PIECE_NAMES
            }
            badge = compose_badge(theme, "FLOW", frame_pieces)
            img.alpha_composite(badge, (x + 8, y + 1))
        animation_row += 1

    draw_pixel_text(img, (6, background_title), "DYNAMIC BACKGROUNDS / FOUR WIDTH CASES", color("#ffd45a"))
    names = ("Kaufmoo", "The_Trap", "Tovarish_Teto", "iiiiiiii", "WWWWWWWW", "Player_123")
    columns = (122, 230, 342, 472, 578, 700)
    for x, name in zip(columns, names):
        draw_pixel_text(img, (x, background_title + 7), name, color("#96a7bb"))

    for row, theme in enumerate(THEMES):
        y = backgrounds_top + row * 13
        if row % 2 == 0:
            d.rectangle((3, y - 1, logical_width - 4, y + 10), fill=color("#0d1725"))
        draw_pixel_text(img, (7, y + 1), theme.display_name.upper(), color(theme.accent), 106)
        for x, name in zip(columns, names):
            badge = compose_badge(theme, name, background_images)
            img.alpha_composite(badge, (x, y))

    footer_y = logical_height - 12
    draw_pixel_text(img, (7, footer_y), "8X NEAREST / TEXTURE HEIGHT 10 / ADVANCE INK WIDTH + 1", color("#7f93aa"))
    scaled = img.resize((logical_width * 8, logical_height * 8), Image.Resampling.NEAREST)
    save_png(scaled, DOCS / "cosmetics-preview.png")


def write_glyph_map(
    bg_codes: dict[str, dict[str, int]],
    prefixes: dict[str, Image.Image],
    suffixes: dict[str, Image.Image],
) -> None:
    animated_prefix_codes, animated_suffix_codes, animated_background_codes = animated_codepoints()
    glitch_background_codes = {
        key: value for key, value in animated_background_codes.items()
        if key[0] in GLITCH_BACKGROUND_NAMES
    }
    lines = [
        "# QChat glyph map",
        "",
        "> Generated by `tools/generate_assets.py`. Do not allocate glyphs ad hoc; update the generator and regenerate this file.",
        "",
        "All PUA allocations are collision-free. Continuous backgrounds use their static glyphs and a client shader, so they need no frame codepoints.",
        "",
        "## Rendering contract",
        "",
        f"- Every bitmap texture is exactly {TEXTURE_HEIGHT}px high; every bitmap provider uses `height: {FONT_HEIGHT}` and `ascent: {FONT_ASCENT}`.",
        "- Minecraft's bitmap provider gives a glyph whose rightmost ink column is `W - 1` a raw advance of `W + 1` pixels.",
        "- Every generated PNG is horizontally cropped to ink, so its texture width and ink width are identical.",
        "- The background renderer emits a `-1` space glyph after **every** cap or segment. Its logical contribution is therefore exactly the PNG ink width.",
        "- Prefix/suffix configuration uses the unmodified raw advance: `configured width = texture width + 1`.",
        "- Background pieces are opaque through their joining edges; only the outward cap silhouettes contain transparent pixels.",
        "",
        "## Allocation ranges",
        "",
        "| Range | Purpose | Font |",
        "|---|---|---|",
        f"| `U+{BACKGROUND_BASE:04X}`–`U+{BACKGROUND_BASE + (len(THEMES) - len(CONCEPT_BACKGROUND_NAMES)) * len(PIECE_NAMES) - 1:04X}` | Legacy-compatible static background families | `qchat:backgrounds` |",
        f"| `U+{CONCEPT_STATIC_BACKGROUND_BASE:04X}`–`U+{CONCEPT_STATIC_BACKGROUND_BASE + len(CONCEPT_BACKGROUND_NAMES) * len(PIECE_NAMES) - 1:04X}` | Static fallbacks for concept backgrounds | `qchat:backgrounds` |",
        "| `U+E200`–`U+E207` | Positive spaces (+1 through +128) | `qchat:spaces` |",
        "| `U+E210`–`U+E217` | Negative spaces (-1 through -128) | `qchat:spaces` |",
        f"| `U+{min(PREFIX_GLYPHS.values()):04X}`–`U+{max(PREFIX_GLYPHS.values()):04X}` | Prefix models | `qchat:models` |",
        f"| `U+{min(SUFFIX_GLYPHS.values()):04X}`–`U+{max(SUFFIX_GLYPHS.values()):04X}` | Suffix model allocations (with reserved gaps) | `qchat:models` |",
        f"| `U+{ANIMATED_SUFFIX_BASE:04X}`–`U+{max(animated_suffix_codes.values()):04X}` | Animated glitch suffix frames | `qchat:animations` |",
        f"| `U+{ANIMATED_BACKGROUND_BASE:04X}`–`U+{max(glitch_background_codes.values()):04X}` | Animated glitch background frames | `qchat:animations` |",
        "",
        "## Backgrounds",
        "",
        "All background pieces live at `assets/qchat/textures/font/backgrounds/<id>/`. Segment numbers are their logical widths after the renderer's `-1` compensation.",
        "",
        "| ID | Shape | Left | 1 | 2 | 4 | 8 | 16 | 32 | 64 | Right | Text |",
        "|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|",
    ]
    for theme in THEMES:
        codes = bg_codes[theme.id]
        glyphs = [f"`{codepoint(codes[piece])}`" for piece in PIECE_NAMES]
        lines.append(f"| `{theme.id}` | {theme.shape} | " + " | ".join(glyphs) + f" | `{theme.text_color}` |")

    lines.extend((
        "",
        "## Prefix models",
        "",
        "| ID | Glyph | PNG size | Raw/configured advance | Texture |",
        "|---|---:|---:|---:|---|",
    ))
    for name in PREFIX_NAMES:
        image = prefixes[name]
        lines.append(f"| `{name}` | `{codepoint(PREFIX_GLYPHS[name])}` | {image.width}×{image.height} | {image.width + 1} | `font/prefixes/{name}.png` |")

    lines.extend((
        "",
        "## Suffix models",
        "",
        "| ID | Glyph | PNG size | Raw/configured advance | Texture |",
        "|---|---:|---:|---:|---|",
    ))
    for name in SUFFIX_NAMES:
        image = suffixes[name]
        lines.append(f"| `{name}` | `{codepoint(SUFFIX_GLYPHS[name])}` | {image.width}×{image.height} | {image.width + 1} | `font/suffixes/{name}.png` |")

    lines.extend((
        "",
        "## Legacy-compatible glitch frame assets (runtime scheduler disabled)",
        "",
        "These static glyphs in the `qchat:animations` font are retained only for compatibility with older QChat builds. QChat 2.2 never switches them at runtime: current glitch bursts are evaluated by the client text shader. State order is `idle`, `tear`, `echo`, `fragment`, `recovery`; the static model/background glyph remains the safe fallback.",
        "",
        "| Category | ID | State | Glyph(s) | Raw advance | Texture |",
        "|---|---|---|---:|---:|---|",
    ))
    for name in GLITCH_PREFIX_NAMES:
        for state in FRAME_STATES:
            image = prefixes[name]
            lines.append(
                f"| Prefix | `{name}` | `{state}` | `{codepoint(animated_prefix_codes[(name, state)])}` "
                f"| {image.width + 1} | `font/frames/prefixes/{name}/{state}.png` |"
            )
    for name in GLITCH_SUFFIX_NAMES:
        for state in FRAME_STATES:
            image = suffixes[name]
            lines.append(
                f"| Suffix | `{name}` | `{state}` | `{codepoint(animated_suffix_codes[(name, state)])}` "
                f"| {image.width + 1} | `font/frames/suffixes/{name}/{state}.png` |"
            )
    for name in GLITCH_BACKGROUND_NAMES:
        for state in FRAME_STATES:
            first = animated_background_codes[(name, state, PIECE_NAMES[0])]
            last = animated_background_codes[(name, state, PIECE_NAMES[-1])]
            lines.append(
                f"| Background | `{name}` | `{state}` | `{codepoint(first)}`–`{codepoint(last)}` "
                f"| per piece | `font/frames/backgrounds/{name}/{state}/<piece>.png` |"
            )

    lines.extend((
        "",
        "## Continuous client-side backgrounds",
        "",
        "The eight concept backgrounds use their normal `qchat:backgrounds` glyphs. A reserved, almost opaque pixel marker selects one of eight time-based shader effects. The shader reads `GameTime`, so TAB and every already-sent chat line animate continuously at the client's render FPS without server frame packets.",
        "",
        "| ID | Type | Shader ID | Class | Marker alpha | Period | Texture |",
        "|---|---|---:|---|---:|---:|---|",
    ))
    for name in CONCEPT_BACKGROUND_NAMES:
        effect = BACKGROUND_SHADER_EFFECTS[name]
        lines.append(
            f"| `{name}` | `{effect.animation_type}` | `{effect.shader_id}` | `{effect.animation_class}` "
            f"| `{effect.marker_alpha}` | `{effect.period_ticks}` ticks "
            f"| `font/backgrounds/{name}/<piece>.png` |"
        )

    lines.extend((
        "",
        "## Client-side glitch bursts",
        "",
        "Glitch cosmetics remain visually stable for more than 90% of the time. The text shader derives short deterministic idle/tear/echo/fragment/recovery bursts from `GameTime`; no server frame resend is required, including for old chat history.",
        "",
        "| Target | ID | Type | Shader ID | Marker alpha |",
        "|---|---|---|---:|---:|",
    ))
    for name in GLITCH_BACKGROUND_NAMES:
        effect = BACKGROUND_SHADER_EFFECTS[name]
        lines.append(f"| Background | `{name}` | `{effect.animation_type}` | `{effect.shader_id}` | `{effect.marker_alpha}` |")
    for name in GLITCH_SUFFIX_NAMES:
        effect = SUFFIX_SHADER_EFFECTS[name]
        lines.append(f"| Suffix | `{name}` | `{effect.animation_type}` | `{effect.shader_id}` | `{effect.marker_alpha}` |")

    lines.extend((
        "",
        "The pack overrides the four text shader programs; Gradle builds separate core interfaces for Minecraft 1.20.6 and 1.21.11, sharing the same animation includes. Aqua Float keeps the vanilla `minecraft:default` nickname font and applies only a small vertex displacement to explicitly marked nickname characters.",
    ))

    lines.extend((
        "",
        "## Spaces",
        "",
        "| Magnitude | Positive glyph | Advance | Negative glyph | Advance |",
        "|---:|---:|---:|---:|---:|",
    ))
    for index, width in enumerate((*SEGMENT_WIDTHS, 128)):
        lines.append(f"| {width} | `{codepoint(POSITIVE_SPACE_BASE + index)}` | +{width} | `{codepoint(NEGATIVE_SPACE_BASE + index)}` | -{width} |")

    lines.extend((
        "",
        "## Adding an allocation",
        "",
        "Keep legacy static backgrounds below `U+E200`, spaces in `U+E2xx`, models in `U+E3xx`/`U+E4xx`, burst frames in `U+E5xx`/`U+E6xx`, and continuous concept glyphs from `U+E940`. `U+E700`–`U+E93F` is now free. The generator fails on collisions, missing files, wrong heights, unsupported alpha markers, unstable frame geometry/advance, identical preview phases, or an un-inked final texture column.",
        "",
    ))
    DOCS.mkdir(parents=True, exist_ok=True)
    (DOCS / "glyph-map.md").write_text("\n".join(lines), encoding="utf-8", newline="\n")


def validate(
    bg_codes: dict[str, dict[str, int]],
    backgrounds: dict[tuple[str, str], Image.Image],
    prefixes: dict[str, Image.Image],
    suffixes: dict[str, Image.Image],
    animated_prefixes: dict[tuple[str, str], Image.Image],
    animated_suffixes: dict[tuple[str, str], Image.Image],
    animated_backgrounds: dict[tuple[str, str, str], Image.Image],
) -> None:
    if len(THEMES) < 30 or len(PREFIX_NAMES) < 5 or len(SUFFIX_NAMES) < 19:
        raise AssertionError("Minimum cosmetic counts were not met")

    allocations: list[int] = []
    for codes in bg_codes.values():
        allocations.extend(codes.values())
    allocations.extend(POSITIVE_SPACE_BASE + i for i in range(8))
    allocations.extend(NEGATIVE_SPACE_BASE + i for i in range(8))
    allocations.extend(PREFIX_GLYPHS.values())
    allocations.extend(SUFFIX_GLYPHS.values())
    animated_prefix_codes, animated_suffix_codes, animated_background_codes = animated_codepoints()
    allocations.extend(animated_prefix_codes.values())
    allocations.extend(animated_suffix_codes.values())
    allocations.extend(animated_background_codes.values())
    if len(allocations) != len(set(allocations)):
        raise AssertionError("PUA glyph collision")

    all_images: Iterable[tuple[str, Image.Image]] = (
        *((f"background:{theme}/{piece}", image) for (theme, piece), image in backgrounds.items()),
        *((f"prefix:{name}", image) for name, image in prefixes.items()),
        *((f"suffix:{name}", image) for name, image in suffixes.items()),
        *((f"animated-prefix:{name}/{state}", image) for (name, state), image in animated_prefixes.items()),
        *((f"animated-suffix:{name}/{state}", image) for (name, state), image in animated_suffixes.items()),
        *((f"animated-background:{name}/{state}/{piece}", image) for (name, state, piece), image in animated_backgrounds.items()),
    )
    for label, image in all_images:
        if image.mode != "RGBA" or image.height != TEXTURE_HEIGHT:
            raise AssertionError(f"{label}: expected RGBA and height {TEXTURE_HEIGHT}, got {image.mode} {image.size}")
        alpha_values = set(image.getchannel("A").tobytes())
        opaque_values = alpha_values - {0}
        marker_values = {
            *(effect.marker_alpha for effect in BACKGROUND_SHADER_EFFECTS.values()),
            *(effect.marker_alpha for effect in SUFFIX_SHADER_EFFECTS.values()),
        }
        if len(opaque_values) != 1 or not opaque_values <= ({255} | marker_values):
            raise AssertionError(f"{label}: contains unsupported alpha values {sorted(alpha_values)}")
        bbox = image.getchannel("A").getbbox()
        if bbox is None or bbox[0] != 0 or bbox[2] != image.width:
            raise AssertionError(f"{label}: texture width does not equal ink width")

    def validate_shader_marker(label: str, image: Image.Image, marker_alpha: int) -> None:
        pixels = image.load()
        for y in range(image.height):
            for x in range(image.width):
                red, green, blue, alpha = pixels[x, y]
                if alpha == 0:
                    continue
                if alpha != marker_alpha or (
                        red & 0x0F, green & 0x0F, blue & 0x0F
                ) != CLIENT_MARKER_RGB_NIBBLES:
                    raise AssertionError(f"{label}: invalid client shader marker")

    for theme in THEMES:
        for width in SEGMENT_WIDTHS:
            image = backgrounds[(theme.id, str(width))]
            if image.width != width or 0 in image.getchannel("A").tobytes():
                raise AssertionError(f"{theme.id}/{width}: body segment must be fully opaque and exact-width")
        if theme.group in {"concept", "glitch"}:
            marker_alpha = concept_marker_alpha(theme.id) if theme.group == "concept" \
                else glitch_background_marker_alpha(theme.id)
            for piece in PIECE_NAMES:
                validate_shader_marker(
                    f"{theme.id}/{piece}", backgrounds[(theme.id, piece)], marker_alpha
                )
    for name in GLITCH_SUFFIX_NAMES:
        validate_shader_marker(name, suffixes[name], glitch_suffix_marker_alpha(name))

    def validate_frame_family(
        label: str, idle: Image.Image, frames: list[Image.Image], expected_count: int
    ) -> None:
        sizes = {frame.size for frame in frames}
        advances = {frame.width + 1 for frame in frames}
        alpha_masks = {frame.getchannel("A").tobytes() for frame in frames}
        pixel_frames = {frame.tobytes() for frame in frames}
        if sizes != {idle.size} or len(advances) != 1:
            raise AssertionError(f"{label}: frame dimensions/advances differ: {sizes}/{advances}")
        if len(alpha_masks) != 1 or frames[0].getchannel("A").tobytes() != idle.getchannel("A").tobytes():
            raise AssertionError(f"{label}: frame alpha geometry differs")
        if frames[0].tobytes() != idle.tobytes():
            raise AssertionError(f"{label}: animated idle must equal the static fallback")
        if len(pixel_frames) != expected_count:
            raise AssertionError(f"{label}: animation states are not visually distinct")

    for name in GLITCH_PREFIX_NAMES:
        validate_frame_family(
            f"prefix:{name}", prefixes[name],
            [animated_prefixes[(name, state)] for state in FRAME_STATES], len(FRAME_STATES),
        )
    for name in GLITCH_SUFFIX_NAMES:
        validate_frame_family(
            f"suffix:{name}", suffixes[name],
            [animated_suffixes[(name, state)] for state in FRAME_STATES], len(FRAME_STATES),
        )
    for name in GLITCH_BACKGROUND_NAMES:
        for piece in PIECE_NAMES:
            validate_frame_family(
                f"background:{name}/{piece}", backgrounds[(name, piece)],
                [animated_backgrounds[(name, state, piece)] for state in FRAME_STATES], len(FRAME_STATES),
            )
    for name in CONCEPT_BACKGROUND_NAMES:
        for piece in PIECE_NAMES:
            validate_frame_family(
                f"concept-background:{name}/{piece}", backgrounds[(name, piece)],
                [animated_backgrounds[(name, state, piece)] for state in LOOP_STATES], len(LOOP_STATES),
            )

    expected_paths = [
        FONT_DIR / "backgrounds.json",
        FONT_DIR / "models.json",
        FONT_DIR / "animations.json",
        FONT_DIR / "spaces.json",
        QCHAT.parent / "minecraft" / "shaders" / "include" / "qchat_animation.glsl",
        QCHAT.parent / "minecraft" / "shaders" / "include" / "qchat_aqua_vertex.glsl",
        QCHAT.parent / "minecraft" / "shaders" / "core" / "rendertype_text.fsh",
        QCHAT.parent / "minecraft" / "shaders" / "core" / "rendertype_text_see_through.fsh",
        QCHAT.parent / "minecraft" / "shaders" / "core" / "rendertype_text_intensity.fsh",
        QCHAT.parent / "minecraft" / "shaders" / "core" / "rendertype_text_intensity_see_through.fsh",
        QCHAT.parent / "minecraft" / "shaders" / "core" / "rendertype_text.vsh",
        QCHAT.parent / "minecraft" / "shaders" / "core" / "rendertype_text_see_through.vsh",
        QCHAT.parent / "minecraft" / "shaders" / "core" / "rendertype_text_intensity.vsh",
        QCHAT.parent / "minecraft" / "shaders" / "core" / "rendertype_text_intensity_see_through.vsh",
        PACK / "pack.mcmeta",
        DOCS / "glyph-map.md",
        DOCS / "cosmetics-preview.png",
        DOCS / "animation-preview.html",
    ]
    expected_paths.extend(
        FRAME_DIR / "prefixes" / name / f"{state}.png"
        for name in GLITCH_PREFIX_NAMES
        for state in FRAME_STATES
    )
    expected_paths.extend(
        FRAME_DIR / "suffixes" / name / f"{state}.png"
        for name in GLITCH_SUFFIX_NAMES
        for state in FRAME_STATES
    )
    expected_paths.extend(
        FRAME_DIR / "backgrounds" / name / state / f"{piece}.png"
        for name in GLITCH_BACKGROUND_NAMES
        for state in FRAME_STATES
        for piece in PIECE_NAMES
    )
    missing = [str(path.relative_to(ROOT)) for path in expected_paths if not path.is_file()]
    if missing:
        raise AssertionError(f"Missing generated outputs: {missing}")


def clean_obsolete_generated_assets() -> None:
    """Remove generated frame/font assets replaced by the continuous client shader."""
    for name in CONCEPT_BACKGROUND_NAMES:
        path = FRAME_DIR / "backgrounds" / name
        if path.is_dir():
            shutil.rmtree(path)
    nickname_dir = TEXTURE_DIR / "nickname"
    if nickname_dir.is_dir():
        shutil.rmtree(nickname_dir)
    for name in ("nickname_normal.json", "nickname_up.json", "nickname_down.json"):
        path = FONT_DIR / name
        if path.is_file():
            path.unlink()


def main() -> None:
    clean_obsolete_generated_assets()
    background_images: dict[tuple[str, str], Image.Image] = {}
    background_bases: dict[tuple[str, str], Image.Image] = {}
    for theme in THEMES:
        for piece in PIECE_NAMES:
            base = make_background_piece(theme, piece)
            background_bases[(theme.id, piece)] = base
            if theme.group == "concept":
                image = mark_shader_animation(
                    make_concept_loop_frame(base, theme, LOOP_STATES[0], piece),
                    concept_marker_alpha(theme.id),
                )
            elif theme.group == "glitch":
                image = mark_shader_animation(base, glitch_background_marker_alpha(theme.id))
            else:
                image = base
            background_images[(theme.id, piece)] = image
            save_png(image, BACKGROUND_DIR / theme.id / f"{piece}.png")

    prefixes = {name: make_prefix(name) for name in PREFIX_NAMES}
    suffix_bases = {name: make_suffix(name) for name in SUFFIX_NAMES}
    suffixes = {
        name: mark_shader_animation(image, glitch_suffix_marker_alpha(name))
        if name in GLITCH_SUFFIX_NAMES else image
        for name, image in suffix_bases.items()
    }
    for name, image in prefixes.items():
        save_png(image, PREFIX_DIR / f"{name}.png")
    for name, image in suffixes.items():
        save_png(image, SUFFIX_DIR / f"{name}.png")

    animated_prefixes = {
        (name, state): make_glitch_frame(prefixes[name], name, state, "prefix")
        for name in GLITCH_PREFIX_NAMES
        for state in FRAME_STATES
    }
    animated_suffixes = {
        (name, state): mark_shader_animation(
            make_glitch_frame(suffix_bases[name], name, state, "suffix"),
            glitch_suffix_marker_alpha(name),
        )
        for name in GLITCH_SUFFIX_NAMES
        for state in FRAME_STATES
    }
    animated_backgrounds = {
        (name, state, piece): mark_shader_animation(
            make_glitch_frame(
                background_bases[(name, piece)], name, state, f"background:{piece}",
            ),
            glitch_background_marker_alpha(name),
        )
        for name in GLITCH_BACKGROUND_NAMES
        for state in FRAME_STATES
        for piece in PIECE_NAMES
    }
    animated_backgrounds.update({
        (name, state, piece): mark_shader_animation(
            make_concept_loop_frame(
                background_bases[(name, piece)],
                next(theme for theme in THEMES if theme.id == name),
                state,
                piece,
            ),
            concept_marker_alpha(name),
        )
        for name in CONCEPT_BACKGROUND_NAMES
        for state in LOOP_STATES
        for piece in PIECE_NAMES
    })
    for (name, state), image in animated_prefixes.items():
        save_png(image, FRAME_DIR / "prefixes" / name / f"{state}.png")
    for (name, state), image in animated_suffixes.items():
        save_png(image, FRAME_DIR / "suffixes" / name / f"{state}.png")
    for (name, state, piece), image in animated_backgrounds.items():
        if name in GLITCH_BACKGROUND_NAMES:
            save_png(image, FRAME_DIR / "backgrounds" / name / state / f"{piece}.png")

    bg_codes = background_codepoints()
    make_font_jsons(bg_codes)
    write_json(PACK / "pack.mcmeta", {
        "pack": {
            "description": "Пиксельная косметика QChat для Minecraft 1.21.11",
            "pack_format": 75,
            "min_format": [75, 0],
            "max_format": [75, 0],
        }
    })
    write_glyph_map(bg_codes, prefixes, suffixes)
    make_preview(
        background_images, prefixes, suffixes,
        animated_prefixes, animated_suffixes, animated_backgrounds,
    )
    validate(
        bg_codes, background_images, prefixes, suffixes,
        animated_prefixes, animated_suffixes, animated_backgrounds,
    )
    print(
        f"Generated {len(THEMES)} backgrounds ({len(THEMES) * len(PIECE_NAMES)} PNGs), "
        f"{len(prefixes)} prefixes, {len(suffixes)} suffixes, "
        f"{len(animated_prefixes) + len(animated_suffixes) + len(GLITCH_BACKGROUND_NAMES) * len(FRAME_STATES) * len(PIECE_NAMES)} legacy frame assets, "
        f"{len(CONCEPT_BACKGROUND_NAMES)} continuous shader backgrounds, four fonts, and an 8x preview."
    )


if __name__ == "__main__":
    main()
