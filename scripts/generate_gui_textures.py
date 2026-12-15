#!/usr/bin/env python3
"""
Generates 3 genuinely distinct Minecraft-native pixel-art 256x256 PNG GUI textures
showcasing 3 architectural GUI concepts for ElectricalAge 1.20.1:
  - heat_furnace.png:       Concept 1 (Split Instrument Panel + Wooden Workbench Inventory Drawer)
  - electrical_machine.png: Concept 2 (Live Animated Mechanical/Electrical Schematic)
  - lamp_socket.png:        Concept 3 (Compact DIN-Rail Module + Live Sparkline + Slide-out Side Tab)
"""

from __future__ import annotations

import pathlib
import struct
import zlib

OUT_DIR = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/eln/textures/gui"


class Canvas:
    def __init__(self, width: int = 256, height: int = 256) -> None:
        self.w = width
        self.h = height
        self.buf = bytearray(width * height * 4)

    def set_px(self, x: int, y: int, rgba: tuple[int, int, int, int]) -> None:
        if 0 <= x < self.w and 0 <= y < self.h:
            i = (y * self.w + x) * 4
            r, g, b, a = rgba
            if a == 255 or self.buf[i + 3] == 0:
                self.buf[i] = r
                self.buf[i + 1] = g
                self.buf[i + 2] = b
                self.buf[i + 3] = a
            elif a > 0:
                inv = 255 - a
                self.buf[i] = (r * a + self.buf[i] * inv) // 255
                self.buf[i + 1] = (g * a + self.buf[i + 1] * inv) // 255
                self.buf[i + 2] = (b * a + self.buf[i + 2] * inv) // 255
                self.buf[i + 3] = min(255, a + (self.buf[i + 3] * inv) // 255)

    def fill(self, x0: int, y0: int, x1: int, y1: int, rgba: tuple[int, int, int, int]) -> None:
        for y in range(max(0, y0), min(self.h, y1)):
            for x in range(max(0, x0), min(self.w, x1)):
                self.set_px(x, y, rgba)

    def fill_grain(
        self,
        x0: int,
        y0: int,
        x1: int,
        y1: int,
        base: tuple[int, int, int],
        amplitude: int = 4,
        seed: int = 1337,
    ) -> None:
        br, bg, bb = base
        for y in range(max(0, y0), min(self.h, y1)):
            for x in range(max(0, x0), min(self.w, x1)):
                h = ((x * 374761393 + y * 668265263 + seed * 1442695041) ^ (x * y * 1274126177)) & 0xFFFFFFFF
                h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
                delta = ((h >> 24) % (amplitude * 2 + 1)) - amplitude
                r = max(0, min(255, br + delta))
                g = max(0, min(255, bg + delta))
                b = max(0, min(255, bb + delta))
                self.set_px(x, y, (r, g, b, 255))

    def fill_wood_grain(
        self,
        x0: int,
        y0: int,
        x1: int,
        y1: int,
        base: tuple[int, int, int],
        seed: int = 42,
    ) -> None:
        """Warm horizontal oak/walnut plank grain for workbench drawer (Concept 1)."""
        br, bg, bb = base
        for y in range(max(0, y0), min(self.h, y1)):
            plank_shift = ((y // 8) * 7) % 11 - 5
            for x in range(max(0, x0), min(self.w, x1)):
                h = ((x * 1103515245 + y * 12345 + seed * 997) >> 16) & 7
                delta = plank_shift + (h - 3)
                if y % 8 == 0:
                    delta -= 10
                r = max(0, min(255, br + delta))
                g = max(0, min(255, bg + delta - 1))
                b = max(0, min(255, bb + delta - 2))
                self.set_px(x, y, (r, g, b, 255))

    def draw_sprite(
        self,
        x: int,
        y: int,
        rows: list[str],
        palette: dict[str, tuple[int, int, int, int]],
    ) -> None:
        for dy, row in enumerate(rows):
            for dx, ch in enumerate(row):
                col = palette.get(ch)
                if col is not None:
                    self.set_px(x + dx, y + dy, col)

    def save_png(self, path: pathlib.Path) -> None:
        path.parent.mkdir(parents=True, exist_ok=True)
        raw = bytearray()
        stride = self.w * 4
        for y in range(self.h):
            raw.append(0)
            raw.extend(self.buf[y * stride : (y + 1) * stride])

        def chunk(tag: bytes, data: bytes) -> bytes:
            return (
                struct.pack("!I", len(data))
                + tag
                + data
                + struct.pack("!I", zlib.crc32(tag + data) & 0xFFFFFFFF)
            )

        ihdr = struct.pack("!IIBBBBB", self.w, self.h, 8, 6, 0, 0, 0)
        idat = zlib.compress(bytes(raw), level=9)
        png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", idat) + chunk(b"IEND", b"")
        path.write_bytes(png)


def draw_mc_box(
    c: Canvas,
    x0: int,
    y0: int,
    w: int,
    h: int,
    base: tuple[int, int, int],
    light: tuple[int, int, int],
    shadow: tuple[int, int, int],
    grain: int = 4,
    seed: int = 1,
    wood: bool = False,
) -> None:
    """Rounded-corner Minecraft beveled panel at arbitrary (x0, y0, w, h)."""
    border = (20, 20, 22, 255)
    lt = (*light, 255)
    sh = (*shadow, 255)

    if wood:
        c.fill_wood_grain(x0 + 2, y0 + 2, x0 + w - 2, y0 + h - 2, base, seed=seed)
    else:
        c.fill_grain(x0 + 2, y0 + 2, x0 + w - 2, y0 + h - 2, base, amplitude=grain, seed=seed)

    # Outer border with rounded corners
    c.fill(x0 + 3, y0, x0 + w - 3, y0 + 1, border)
    c.fill(x0 + 3, y0 + h - 1, x0 + w - 3, y0 + h, border)
    c.fill(x0, y0 + 3, x0 + 1, y0 + h - 3, border)
    c.fill(x0 + w - 1, y0 + 3, x0 + w, y0 + h - 3, border)
    for cx, cy in [
        (x0 + 1, y0 + 1), (x0 + 2, y0 + 1), (x0 + 1, y0 + 2),
        (x0 + w - 2, y0 + 1), (x0 + w - 3, y0 + 1), (x0 + w - 2, y0 + 2),
        (x0 + 1, y0 + h - 2), (x0 + 2, y0 + h - 2), (x0 + 1, y0 + h - 3),
        (x0 + w - 2, y0 + h - 2), (x0 + w - 3, y0 + h - 2), (x0 + w - 2, y0 + h - 3),
    ]:
        c.set_px(cx, cy, border)

    # Highlight & shadow bevels
    c.fill(x0 + 3, y0 + 1, x0 + w - 3, y0 + 3, lt)
    c.fill(x0 + 1, y0 + 3, x0 + 3, y0 + h - 3, lt)
    c.set_px(x0 + 2, y0 + 2, lt)

    c.fill(x0 + 3, y0 + h - 3, x0 + w - 3, y0 + h - 1, sh)
    c.fill(x0 + w - 3, y0 + 3, x0 + w - 1, y0 + h - 3, sh)
    c.set_px(x0 + w - 3, y0 + h - 3, sh)

    mid = ((light[0] + shadow[0]) // 2, (light[1] + shadow[1]) // 2, (light[2] + shadow[2]) // 2, 255)
    c.fill(x0 + w - 3, y0 + 1, x0 + w - 1, y0 + 3, mid)
    c.fill(x0 + 1, y0 + h - 3, x0 + 3, y0 + h - 1, mid)


def draw_mc_slot(
    c: Canvas,
    slot_x: int,
    slot_y: int,
    bg: tuple[int, int, int] = (139, 139, 139),
    dark: tuple[int, int, int] = (55, 55, 55),
    light: tuple[int, int, int] = (255, 255, 255),
    rim_accent: tuple[int, int, int] | None = None,
) -> None:
    x = slot_x - 1
    y = slot_y - 1
    c.fill_grain(x + 1, y + 1, x + 17, y + 17, bg, amplitude=2, seed=slot_x * 31 + slot_y)
    c.fill(x, y, x + 17, y + 1, (*dark, 255))
    c.fill(x, y, x + 1, y + 17, (*dark, 255))
    c.fill(x + 1, y + 17, x + 18, y + 18, (*light, 255))
    c.fill(x + 17, y + 1, x + 18, y + 18, (*light, 255))
    c.set_px(x + 17, y, (*bg, 255))
    c.set_px(x, y + 17, (*bg, 255))
    if rim_accent is not None:
        r, g, b = rim_accent
        c.fill(x - 1, y - 1, x + 19, y, (r, g, b, 210))
        c.fill(x - 1, y + 18, x + 19, y + 19, (r, g, b, 210))
        c.fill(x - 1, y, x, y + 18, (r, g, b, 210))
        c.fill(x + 18, y, x + 19, y + 18, (r, g, b, 210))


def draw_recessed_bay(
    c: Canvas,
    x0: int,
    y0: int,
    x1: int,
    y1: int,
    bg: tuple[int, int, int],
    dark: tuple[int, int, int],
    light: tuple[int, int, int],
    grain: int = 3,
) -> None:
    c.fill_grain(x0 + 1, y0 + 1, x1 - 1, y1 - 1, bg, amplitude=grain, seed=x0 * 17 + y0)
    c.fill(x0, y0, x1 - 1, y0 + 1, (*dark, 255))
    c.fill(x0, y0, x0 + 1, y1 - 1, (*dark, 255))
    c.fill(x0 + 1, y1 - 1, x1, y1, (*light, 255))
    c.fill(x1 - 1, y0 + 1, x1, y1, (*light, 255))


def draw_player_inventory(
    c: Canvas,
    inv_y: int,
    hotbar_y: int,
    bg: tuple[int, int, int] = (139, 139, 139),
    dark: tuple[int, int, int] = (55, 55, 55),
    light: tuple[int, int, int] = (255, 255, 255),
) -> None:
    for row in range(3):
        for col in range(9):
            draw_mc_slot(c, 8 + col * 18, inv_y + row * 18, bg, dark, light)
    for col in range(9):
        draw_mc_slot(c, 8 + col * 18, hotbar_y, bg, dark, light)


def draw_screw(c: Canvas, x: int, y: int, dark: tuple[int, int, int], light: tuple[int, int, int]) -> None:
    c.fill(x, y, x + 3, y + 3, (*dark, 255))
    c.set_px(x, y, (*light, 255))
    c.set_px(x + 1, y, (*light, 255))
    c.set_px(x, y + 1, (*light, 255))
    c.set_px(x + 1, y + 1, (*dark, 255))


# --- Ghost slot icons (12x12) ---
ICON_COAL = [
    "....####....",
    "..##.##.##..",
    ".#..#..#..#.",
    ".#.##..##.#.",
    "#..#....#..#",
    "#.##.##.##.#",
    "#..#.##.#..#",
    "#..#....#..#",
    ".#.##..##.#.",
    ".#..####..#.",
    "..##....##..",
    "....####....",
]

ICON_CHAMBER = [
    ".##########.",
    "#..........#",
    "#.##.##.##.#",
    "#.##.##.##.#",
    "#..........#",
    "#.##.##.##.#",
    "#.##.##.##.#",
    "#..........#",
    "#.##.##.##.#",
    "#.##.##.##.#",
    "#..........#",
    ".##########.",
]

ICON_INSULATION = [
    "............",
    ".##########.",
    ".#........#.",
    ".###.##.###.",
    ".#..#..#..#.",
    ".##########.",
    ".#..#..#..#.",
    ".###.##.###.",
    ".#........#.",
    ".##########.",
    "............",
    "............",
]

ICON_REGULATOR = [
    "....####....",
    "..##....##..",
    ".#...##...#.",
    ".#..#..#..#.",
    "#...#.##...#",
    "#..##..##..#",
    "#..##..##..#",
    "#...####...#",
    ".#........#.",
    ".#..#..#..#.",
    "..##....##..",
    "....####....",
]

ICON_LIGHTNING = [
    "......###...",
    ".....###....",
    "....###.....",
    "...###......",
    "..########..",
    "..#######...",
    ".....###....",
    "....###.....",
    "...###......",
    "..###.......",
    "..##........",
    "............",
]

ICON_INGOT = [
    "............",
    "............",
    "....#####...",
    "..##.....##.",
    ".#..#####..#",
    "#..#.....#.#",
    "#.##.....#.#",
    "#.#.......##",
    ".##.......#.",
    "..#########.",
    "............",
    "............",
]

ICON_BULB = [
    "....####....",
    "..##....##..",
    ".#...##...#.",
    ".#..#..#..#.",
    ".#..#..#..#.",
    "..#..##..#..",
    "...#....#...",
    "...######...",
    "...#....#...",
    "...######...",
    "....####....",
    "............",
]

ICON_CABLE = [
    "............",
    "..###.......",
    ".#...#......",
    ".#.#..#.....",
    "..#..#.#....",
    "....#..#....",
    "....#..#....",
    ".....#..#.#.",
    "......#...#.",
    ".......###..",
    "............",
    "............",
]

ICON_CANISTER = [
    ".....####...",
    "....#....#..",
    "..########..",
    ".#........#.",
    ".#.##..##.#.",
    ".#..####..#.",
    ".#..####..#.",
    ".#.##..##.#.",
    ".#........#.",
    ".#........#.",
    "..########..",
    "............",
]

ICON_BATTERY = [
    "....####....",
    "..########..",
    ".#........#.",
    ".#...##...#.",
    ".#..####..#.",
    ".#...##...#.",
    ".#........#.",
    ".#..####..#.",
    ".#........#.",
    ".#........#.",
    "..########..",
    "............",
]

ICON_COIL = [
    "............",
    "..########..",
    ".#........#.",
    "..########..",
    ".#........#.",
    "..########..",
    ".#........#.",
    "..########..",
    ".#........#.",
    "..########..",
    "............",
    "............",
]

ICON_DUST = [
    "............",
    ".....##.....",
    "....####....",
    "...######...",
    "..###..###..",
    ".####..####.",
    ".##########.",
    "..########..",
    "...######...",
    "............",
    "............",
    "............",
]

ICON_COMPASS = [
    "....####....",
    "..##....##..",
    ".#...##...#.",
    ".#..###...#.",
    "#..###.#...#",
    "#..##..##..#",
    "#...#..##..#",
    "#...####...#",
    ".#...##...#.",
    ".#........#.",
    "..##....##..",
    "....####....",
]

ICON_PLATE = [
    "............",
    "............",
    ".##########.",
    "#..........#",
    "#..######..#",
    "#..........#",
    "#..######..#",
    "#..........#",
    ".##########.",
    "............",
    "............",
    "............",
]

FLAME_14 = [
    "......o.......",
    ".....ooo......",
    "....ooYo......",
    "....oYYo..o...",
    "...ooYYo.oo...",
    "..ooYYYo.oYo..",
    "..oYYYYoooYo..",
    ".ooYYYYYoYYo..",
    ".oYYWWWWYYYoo.",
    ".oYWWWWWWYYYo.",
    ".oYYWWWWYYYYo.",
    "..ooYYYYYYoo..",
    "...oooYYooo...",
    ".....oooo.....",
]


def build_heat_furnace_concept1() -> None:
    """
    CONCEPT 1: Split Instrument Panel (Top: Stone/Brass Faceplate with Analog Thermometer Dial)
             + Separate Wooden Workbench Inventory Drawer (Bottom).
    """
    c = Canvas(256, 256)

    # 1) Top instrument faceplate (0, 0, 176, 94) — warm limestone & brass
    draw_mc_box(
        c, 0, 0, 176, 94,
        base=(198, 190, 178),
        light=(246, 240, 230),
        shadow=(98, 90, 80),
        grain=4,
        seed=101,
    )
    # Brass corner bolts on top faceplate
    for sx, sy in [(5, 5), (168, 5), (5, 86), (168, 86)]:
        draw_screw(c, sx, sy, (124, 96, 48), (242, 220, 168))

    # Recessed firebox bay for 4 top slots
    draw_recessed_bay(c, 6, 18, 170, 44, bg=(172, 163, 152), dark=(104, 96, 86), light=(234, 228, 218), grain=4)

    ghost_pal = {"#": (104, 98, 90, 190)}
    draw_mc_slot(c, 26, 22, bg=(136, 130, 122), rim_accent=(196, 102, 42))
    c.draw_sprite(28, 24, ICON_COAL, ghost_pal)

    draw_mc_slot(c, 62, 22, bg=(136, 130, 122))
    c.draw_sprite(64, 24, ICON_CHAMBER, ghost_pal)

    draw_mc_slot(c, 98, 22, bg=(136, 130, 122))
    c.draw_sprite(100, 24, ICON_INSULATION, ghost_pal)

    draw_mc_slot(c, 134, 22, bg=(136, 130, 122))
    c.draw_sprite(136, 24, ICON_REGULATOR, ghost_pal)

    # Unlit flame left of fuel slot
    unlit_flame = {"o": (118, 110, 102, 210), "Y": (132, 124, 116, 210), "W": (146, 138, 130, 210)}
    c.draw_sprite(9, 23, FLAME_14, unlit_flame)

    # Brass engraved plaque for mode & power (6, 47) -> (88, 68)
    draw_recessed_bay(c, 6, 47, 88, 68, bg=(218, 210, 196), dark=(114, 102, 84), light=(248, 244, 236), grain=2)

    # 2) Visual connector brackets between top faceplate and bottom wooden drawer (y=94..96)
    c.fill(18, 94, 26, 97, (72, 62, 48, 255))
    c.fill(19, 94, 25, 97, (132, 108, 66, 255))
    c.fill(150, 94, 158, 97, (72, 62, 48, 255))
    c.fill(151, 94, 157, 97, (132, 108, 66, 255))

    # 3) Bottom wooden workbench drawer (0, 96, 176, 94)
    draw_mc_box(
        c, 0, 96, 176, 94,
        base=(158, 122, 84),
        light=(204, 166, 122),
        shadow=(88, 62, 38),
        seed=505,
        wood=True,
    )
    # Iron corner clasps on wooden drawer
    for sx, sy in [(4, 100), (169, 100), (4, 183), (169, 183)]:
        draw_screw(c, sx, sy, (62, 54, 48), (186, 176, 164))

    # Inventory slots in warm wooden drawer
    draw_player_inventory(c, 108, 166, bg=(126, 106, 84), dark=(64, 46, 28), light=(214, 182, 142))

    # Active lit flame sprite at (176, 0)
    lit_flame = {
        "o": (214, 72, 16, 255),
        "Y": (246, 168, 32, 255),
        "W": (255, 242, 168, 255),
    }
    c.draw_sprite(176, 0, FLAME_14, lit_flame)

    c.save_png(OUT_DIR / "heat_furnace.png")


def draw_wooden_inventory_drawer(c: Canvas, top_y: int, inv_y: int, hotbar_y: int, total_h: int) -> None:
    """Shared Concept 1 oak workbench inventory drawer with brass mounting brackets."""
    # Brass mounting brackets bridging the 2px gap
    c.fill(18, top_y - 2, 26, top_y + 1, (72, 62, 48, 255))
    c.fill(19, top_y - 2, 25, top_y + 1, (132, 108, 66, 255))
    c.fill(150, top_y - 2, 158, top_y + 1, (72, 62, 48, 255))
    c.fill(151, top_y - 2, 157, top_y + 1, (132, 108, 66, 255))

    drawer_h = total_h - top_y
    draw_mc_box(
        c, 0, top_y, 176, drawer_h,
        base=(158, 122, 84),
        light=(204, 166, 122),
        shadow=(88, 62, 38),
        seed=505 + top_y,
        wood=True,
    )
    for sx, sy in [(4, top_y + 4), (169, top_y + 4), (4, total_h - 7), (169, total_h - 7)]:
        draw_screw(c, sx, sy, (62, 54, 48), (186, 176, 164))

    draw_player_inventory(c, inv_y, hotbar_y, bg=(126, 106, 84), dark=(64, 46, 28), light=(214, 182, 142))


def draw_hazard_stripe(c: Canvas, x0: int, y0: int, w: int, h: int) -> None:
    c.fill(x0, y0, x0 + w, y0 + h, (32, 32, 34, 255))
    for dy in range(h):
        for dx in range(w):
            if ((dx + dy) // 3) % 2 == 0:
                c.set_px(x0 + dx, y0 + dy, (218, 164, 38, 255))


def build_fuel_generator_concept1() -> None:
    """
    CONCEPT 1 adaptation for Fuel Generator (176x166):
    Top olive-brass powerhouse panel (0..70) with glass fuel sight-tube, canister slot,
    engraved readout plate, and dual analog dial bay + bottom wooden workbench drawer (72..166).
    """
    c = Canvas(256, 256)

    # Top olive-steel generator faceplate (0, 0, 176, 70)
    draw_mc_box(
        c, 0, 0, 176, 70,
        base=(184, 190, 176),
        light=(236, 240, 230),
        shadow=(88, 94, 82),
        grain=4,
        seed=601,
    )
    for sx, sy in [(5, 5), (168, 5), (5, 62), (168, 62)]:
        draw_screw(c, sx, sy, (118, 92, 46), (242, 220, 168))

    # Left glass fuel sight-tube bay (11, 17) -> (25, 65) with brass collars
    draw_recessed_bay(c, 11, 17, 25, 65, bg=(66, 62, 56), dark=(38, 36, 32), light=(220, 224, 214), grain=1)
    # Top & bottom brass tube collars
    c.fill(10, 16, 26, 19, (168, 134, 68, 255))
    c.fill(10, 63, 26, 66, (168, 134, 68, 255))

    # Fuel canister slot (34, 36) with copper rim & canister icon
    draw_mc_slot(c, 34, 36, bg=(134, 138, 128), rim_accent=(196, 138, 48))
    c.draw_sprite(36, 38, ICON_CANISTER, {"#": (96, 100, 90, 195)})

    # Center engraved telemetry plaque (55, 36) -> (125, 66)
    draw_recessed_bay(c, 55, 36, 125, 66, bg=(220, 214, 198), dark=(104, 98, 84), light=(248, 244, 234), grain=2)

    # Bottom wooden workbench drawer (72..166)
    draw_wooden_inventory_drawer(c, 72, 84, 142, 166)

    c.save_png(OUT_DIR / "fuel_generator.png")


def build_electrical_breaker_concept1() -> None:
    """
    CONCEPT 1 adaptation for Electrical Breaker (176x148, no inventory):
    Wall-mounted substation enamel cabinet with HV hazard stripe, copper busbar,
    threshold input bay, telemetry plaque, and analog thermal-trip dial.
    """
    c = Canvas(256, 256)

    draw_mc_box(
        c, 0, 0, 176, 148,
        base=(190, 194, 200),
        light=(244, 246, 250),
        shadow=(88, 92, 98),
        grain=3,
        seed=701,
    )
    for sx, sy in [(5, 5), (168, 5), (5, 140), (168, 140)]:
        draw_screw(c, sx, sy, (118, 92, 46), (242, 220, 168))

    # HV caution hazard stripe in top-right header
    draw_hazard_stripe(c, 130, 5, 34, 7)

    # Threshold configuration bay (8, 41) -> (168, 86)
    draw_recessed_bay(c, 8, 41, 168, 86, bg=(174, 178, 184), dark=(98, 102, 110), light=(234, 238, 244), grain=2)

    # Horizontal copper busbar divider (y=89..91)
    c.fill(8, 89, 168, 91, (192, 116, 56, 255))
    c.fill(8, 91, 168, 92, (112, 66, 30, 255))

    # Bottom-left engraved telemetry plaque (8, 95) -> (118, 140)
    draw_recessed_bay(c, 8, 95, 118, 140, bg=(222, 218, 206), dark=(104, 100, 90), light=(250, 248, 240), grain=2)

    c.save_png(OUT_DIR / "electrical_breaker.png")


def build_electrical_machine_concept2() -> None:
    """
    CONCEPT 1 unified adaptation for Electrical Machines (176x166):
    Top brushed-steel workshop faceplate (0..70) with drafting-grid schematic bay,
    animated central mechanism chamber, analog load dial + bottom wooden workbench drawer (72..166).
    """
    c = Canvas(256, 256)

    # Top brushed workshop steel housing (0, 0, 176, 70)
    draw_mc_box(
        c, 0, 0, 176, 70,
        base=(194, 198, 204),
        light=(246, 248, 252),
        shadow=(88, 92, 98),
        grain=3,
        seed=202,
    )
    for sx, sy in [(5, 5), (168, 5), (5, 62), (168, 62)]:
        draw_screw(c, sx, sy, (118, 92, 46), (242, 220, 168))

    # Recessed engineering blueprint/schematic bay (7, 17) -> (148, 58)
    draw_recessed_bay(c, 7, 17, 148, 58, bg=(214, 222, 232), dark=(94, 106, 122), light=(244, 248, 254), grain=1)
    grid_col = (196, 208, 222, 255)
    for gx in range(15, 148, 8):
        c.fill(gx, 18, gx + 1, 57, grid_col)
    for gy in range(25, 58, 8):
        c.fill(8, gy, 147, gy + 1, grid_col)

    # Central animated mechanism housing chamber (68, 24) -> (104, 54)
    draw_recessed_bay(c, 68, 24, 104, 54, bg=(166, 172, 180), dark=(82, 88, 96), light=(232, 236, 242), grain=2)

    ghost_pal = {"#": (96, 104, 114, 195)}

    # Booster slot (16, 34) with copper rim + lightning icon
    draw_mc_slot(c, 16, 34, bg=(138, 142, 148), rim_accent=(196, 124, 52))
    c.draw_sprite(18, 36, ICON_LIGHTNING, ghost_pal)

    # Input slot (44, 34) with ingot icon
    draw_mc_slot(c, 44, 34, bg=(138, 142, 148), rim_accent=(76, 114, 156))
    c.draw_sprite(46, 36, ICON_INGOT, ghost_pal)

    # 2x2 Output tray (112, 25) .. (130, 43) — wait: 43+17=60, so keep bay cleanly framing it
    draw_mc_slot(c, 112, 25, bg=(138, 142, 148))
    draw_mc_slot(c, 130, 25, bg=(138, 142, 148))
    draw_mc_slot(c, 112, 43, bg=(138, 142, 148))
    draw_mc_slot(c, 130, 43, bg=(138, 142, 148))

    # Compact cream telemetry strip (8, 59) -> (110, 68)
    draw_recessed_bay(c, 8, 59, 110, 68, bg=(226, 224, 214), dark=(106, 104, 96), light=(250, 248, 242), grain=1)

    # Bottom wooden workbench drawer (72..166)
    draw_wooden_inventory_drawer(c, 72, 84, 142, 166)

    c.save_png(OUT_DIR / "electrical_machine.png")


def build_lamp_socket_concept3() -> None:
    """
    CONCEPT 3: Compact DIN-Rail Industrial Module + Live Sparkline + Slide-out Diagnostic Side Tab.
    """
    c = Canvas(256, 256)

    # Main DIN-rail module body (176x166)
    draw_mc_box(
        c, 0, 0, 176, 166,
        base=(200, 204, 208),
        light=(246, 248, 250),
        shadow=(92, 96, 102),
        grain=2,
        seed=303,
    )

    # Top DIN-rail aluminum clip profile along top bar (y=3..14, right side)
    c.fill(118, 5, 168, 12, (164, 170, 178, 255))
    c.fill(118, 5, 168, 6, (232, 236, 242, 255))
    c.fill(118, 11, 168, 12, (108, 114, 122, 255))
    for rx in range(122, 166, 8):
        c.fill(rx, 7, rx + 5, 10, (124, 130, 138, 255))

    # Left terminal block bay (7, 17) -> (48, 66)
    draw_recessed_bay(c, 7, 17, 48, 66, bg=(178, 183, 188), dark=(104, 109, 116), light=(236, 240, 244), grain=2)

    ghost_pal = {"#": (100, 106, 114, 195)}
    draw_mc_slot(c, 26, 20, bg=(138, 142, 146), rim_accent=(212, 160, 48))
    c.draw_sprite(28, 22, ICON_BULB, ghost_pal)

    draw_mc_slot(c, 26, 44, bg=(138, 142, 146), rim_accent=(186, 106, 56))
    c.draw_sprite(28, 46, ICON_CABLE, ghost_pal)

    # Unlit status icons left of slots
    c.draw_sprite(10, 22, ICON_BULB, {"#": (124, 130, 138, 210)})
    c.draw_sprite(10, 46, ICON_CABLE, {"#": (124, 130, 138, 210)})

    # DIN-rail separator groove above inventory
    c.fill(6, 71, 170, 72, (124, 130, 138, 255))
    c.fill(6, 72, 170, 73, (238, 242, 246, 255))

    # Player inventory (84, 142)
    draw_player_inventory(c, 84, 142, bg=(139, 142, 146), dark=(56, 59, 64), light=(248, 250, 252))

    # --- Active sprites on right side of sheet (x=176..255) ---
    # Lit glowing bulb (176, 0, 12x12)
    c.draw_sprite(176, 0, ICON_BULB, {"#": (246, 194, 48, 255)})
    # Lit connected cable (176, 16, 12x12)
    c.draw_sprite(176, 16, ICON_CABLE, {"#": (208, 112, 46, 255)})

    # Collapsed slide-out side tab bookmark (176, 32, 18x26) — steel-blue industrial tab
    draw_mc_box(
        c, 176, 32, 18, 26,
        base=(76, 118, 158),
        light=(126, 168, 206),
        shadow=(42, 68, 96),
        grain=2,
        seed=404,
    )
    # Info 'i' icon on tab
    c.fill(184, 39, 186, 41, (245, 250, 255, 255))
    c.fill(184, 43, 186, 51, (245, 250, 255, 255))

    # Expanded slide-out diagnostic drawer (176, 64, 78x62)
    draw_mc_box(
        c, 176, 64, 78, 62,
        base=(76, 118, 158),
        light=(126, 168, 206),
        shadow=(42, 68, 96),
        grain=2,
        seed=405,
    )
    draw_recessed_bay(c, 180, 78, 250, 121, bg=(224, 232, 240), dark=(46, 72, 100), light=(156, 190, 222), grain=1)

    c.save_png(OUT_DIR / "lamp_socket.png")


def build_electrical_furnace_concept1() -> None:
    """Electrical Furnace (176x166): warm stone/iron top faceplate (0..73) + oak workbench drawer (74..166)."""
    c = Canvas(256, 256)
    draw_mc_box(c, 0, 0, 176, 73, base=(198, 190, 180), light=(246, 240, 232), shadow=(96, 88, 80), grain=4, seed=111)
    for sx, sy in [(5, 5), (168, 5), (5, 65), (168, 65)]:
        draw_screw(c, sx, sy, (124, 96, 48), (242, 220, 168))

    ghost = {"#": (104, 96, 88, 190)}
    # Upgrade bay: Heater (62,28), Regulator (82,28), Insulation (102,28)
    draw_recessed_bay(c, 59, 25, 121, 47, bg=(174, 166, 156), dark=(104, 96, 88), light=(236, 230, 222), grain=3)
    draw_mc_slot(c, 62, 28, bg=(136, 130, 122), rim_accent=(202, 108, 42))
    c.draw_sprite(64, 30, ICON_COIL, ghost)
    draw_mc_slot(c, 82, 28, bg=(136, 130, 122))
    c.draw_sprite(84, 30, ICON_REGULATOR, ghost)
    draw_mc_slot(c, 102, 28, bg=(136, 130, 122))
    c.draw_sprite(104, 30, ICON_INSULATION, ghost)

    # Smelting input (12,54) & output (72,54)
    draw_mc_slot(c, 12, 54, bg=(136, 130, 122))
    c.draw_sprite(14, 56, ICON_INGOT, ghost)
    draw_mc_slot(c, 72, 54, bg=(136, 130, 122), rim_accent=(196, 136, 56))

    # Recessed smelting bar track (34, 58) -> (66, 66)
    draw_recessed_bay(c, 34, 58, 66, 66, bg=(72, 66, 60), dark=(42, 38, 34), light=(226, 220, 212), grain=1)

    # Cream readout plaque (91, 51) -> (131, 70)
    draw_recessed_bay(c, 91, 51, 131, 70, bg=(220, 212, 198), dark=(108, 100, 88), light=(248, 244, 236), grain=1)

    # Wooden drawer slightly compact top_y=74
    draw_wooden_inventory_drawer(c, 74, 84, 142, 166)
    c.save_png(OUT_DIR / "electrical_furnace.png")


def build_battery_charger_concept1() -> None:
    """Battery Charger (176x166): cool teal-steel faceplate (0..70) + oak workbench drawer (72..166)."""
    c = Canvas(256, 256)
    draw_mc_box(c, 0, 0, 176, 70, base=(184, 196, 196), light=(236, 244, 244), shadow=(86, 98, 98), grain=3, seed=112)
    for sx, sy in [(5, 5), (168, 5), (5, 62), (168, 62)]:
        draw_screw(c, sx, sy, (118, 92, 46), (242, 220, 168))

    # + / - terminal caps in top right
    c.fill(144, 5, 150, 11, (196, 66, 58, 255))
    c.fill(153, 5, 159, 11, (64, 124, 196, 255))

    # Left telemetry plaque (7, 17) -> (102, 49)
    draw_recessed_bay(c, 7, 17, 102, 49, bg=(220, 226, 224), dark=(94, 108, 108), light=(248, 252, 250), grain=1)

    # Right 4-slot charger bay (111, 17) -> (160, 66)
    draw_recessed_bay(c, 111, 17, 160, 66, bg=(164, 176, 176), dark=(90, 102, 102), light=(230, 240, 240), grain=2)
    ghost = {"#": (94, 108, 108, 195)}
    for sx, sy in [(116, 20), (138, 20), (116, 44), (138, 44)]:
        draw_mc_slot(c, sx, sy, bg=(134, 144, 144), rim_accent=(68, 148, 106))
        c.draw_sprite(sx + 2, sy + 2, ICON_BATTERY, ghost)

    draw_wooden_inventory_drawer(c, 72, 84, 142, 166)
    c.save_png(OUT_DIR / "battery_charger.png")


def build_power_capacitor_concept1() -> None:
    """Power Capacitor (176x166): substation enamel faceplate (0..70) + HV stripe + oak drawer (72..166)."""
    c = Canvas(256, 256)
    draw_mc_box(c, 0, 0, 176, 70, base=(190, 194, 200), light=(244, 246, 250), shadow=(88, 92, 98), grain=3, seed=113)
    for sx, sy in [(5, 5), (168, 5), (5, 62), (168, 62)]:
        draw_screw(c, sx, sy, (118, 92, 46), (242, 220, 168))
    draw_hazard_stripe(c, 130, 5, 34, 7)

    # Left cream telemetry plaque (6, 16) -> (108, 68)
    draw_recessed_bay(c, 6, 16, 108, 68, bg=(222, 218, 206), dark=(102, 98, 88), light=(250, 248, 240), grain=1)

    # Charge glass tube bay (112, 17) -> (126, 66)
    draw_recessed_bay(c, 112, 17, 126, 66, bg=(56, 60, 66), dark=(34, 38, 42), light=(226, 230, 236), grain=1)

    # Config slots: Redstone (132,18), Dielectric (152,18)
    ghost = {"#": (96, 102, 110, 195)}
    draw_mc_slot(c, 132, 18, bg=(136, 140, 146), rim_accent=(192, 68, 58))
    c.draw_sprite(134, 20, ICON_DUST, ghost)
    draw_mc_slot(c, 152, 18, bg=(136, 140, 146), rim_accent=(186, 142, 56))
    c.draw_sprite(154, 20, ICON_INSULATION, ghost)

    draw_wooden_inventory_drawer(c, 72, 84, 142, 166)
    c.save_png(OUT_DIR / "power_capacitor.png")


def build_solar_panel_concept1() -> None:
    """Solar Panel (176x166): brushed aluminum + photovoltaic blue trim (0..70) + oak drawer (72..166)."""
    c = Canvas(256, 256)
    draw_mc_box(c, 0, 0, 176, 70, base=(192, 200, 210), light=(242, 248, 254), shadow=(86, 98, 112), grain=3, seed=114)
    for sx, sy in [(5, 5), (168, 5), (5, 62), (168, 62)]:
        draw_screw(c, sx, sy, (118, 92, 46), (242, 220, 168))

    # Mini silicon cell grid badge top-right
    c.fill(134, 5, 164, 13, (34, 68, 108, 255))
    for gx in range(134, 165, 10):
        c.fill(gx, 5, gx + 1, 13, (150, 198, 238, 255))
    c.fill(134, 9, 164, 10, (150, 198, 238, 255))

    # Left telemetry plaque (6, 17) -> (62, 68)
    draw_recessed_bay(c, 6, 17, 62, 68, bg=(222, 228, 236), dark=(92, 106, 122), light=(248, 252, 255), grain=1)

    # Tracker slot (68, 35) with brass rim & compass/tracker icon
    draw_mc_slot(c, 68, 35, bg=(136, 144, 154), rim_accent=(76, 136, 198))
    c.draw_sprite(70, 37, ICON_COMPASS, {"#": (92, 102, 116, 195)})

    # Tilt trackbar housing (100, 8) -> (120, 68)
    draw_recessed_bay(c, 100, 8, 120, 68, bg=(54, 64, 78), dark=(32, 40, 52), light=(226, 234, 244), grain=1)

    # Right sky-light plaque (124, 34) -> (168, 52)
    draw_recessed_bay(c, 124, 34, 168, 52, bg=(222, 228, 236), dark=(92, 106, 122), light=(248, 252, 255), grain=1)

    draw_wooden_inventory_drawer(c, 72, 84, 142, 166)
    c.save_png(OUT_DIR / "solar_panel.png")


def build_lamp_socket_concept1() -> None:
    """Lamp Socket (176x166): warm architectural brass/limestone faceplate (0..70) + oak drawer (72..166)."""
    c = Canvas(256, 256)
    draw_mc_box(c, 0, 0, 176, 70, base=(204, 198, 188), light=(248, 245, 238), shadow=(96, 90, 82), grain=3, seed=303)
    for sx, sy in [(5, 5), (168, 5), (5, 62), (168, 62)]:
        draw_screw(c, sx, sy, (132, 104, 58), (242, 224, 178))

    # Left fixture socket bay (7, 17) -> (48, 66)
    draw_recessed_bay(c, 7, 17, 48, 66, bg=(182, 174, 162), dark=(110, 102, 92), light=(238, 233, 224), grain=3)
    ghost = {"#": (106, 98, 88, 195)}
    draw_mc_slot(c, 26, 20, bg=(140, 134, 126), rim_accent=(204, 152, 56))
    c.draw_sprite(28, 22, ICON_BULB, ghost)
    draw_mc_slot(c, 26, 44, bg=(140, 134, 126), rim_accent=(178, 108, 64))
    c.draw_sprite(28, 46, ICON_CABLE, ghost)

    # Unlit status icons left of slots
    c.draw_sprite(10, 22, ICON_BULB, {"#": (132, 124, 114, 210)})
    c.draw_sprite(10, 46, ICON_CABLE, {"#": (132, 124, 114, 210)})

    # Recessed status readout plate (52, 53) -> (140, 67)
    draw_recessed_bay(c, 52, 53, 140, 67, bg=(222, 216, 204), dark=(112, 104, 94), light=(250, 246, 240), grain=1)

    draw_wooden_inventory_drawer(c, 72, 84, 142, 166)

    # Lit sprites
    c.draw_sprite(176, 0, ICON_BULB, {"#": (246, 194, 48, 255)})
    c.draw_sprite(176, 16, ICON_CABLE, {"#": (208, 112, 46, 255)})
    c.save_png(OUT_DIR / "lamp_socket.png")


def build_rolling_shaft_concept1() -> None:
    """Rolling Shaft Machine (176x166): brushed steel faceplate (0..70) + oak workbench drawer (72..166)."""
    c = Canvas(256, 256)
    draw_mc_box(c, 0, 0, 176, 70, base=(194, 198, 204), light=(246, 248, 252), shadow=(88, 92, 98), grain=3, seed=115)
    for sx, sy in [(5, 5), (168, 5), (5, 62), (168, 62)]:
        draw_screw(c, sx, sy, (118, 92, 46), (242, 220, 168))

    # Drafting bay (8, 17) -> (138, 57)
    draw_recessed_bay(c, 8, 17, 138, 57, bg=(214, 222, 232), dark=(94, 106, 122), light=(244, 248, 254), grain=1)
    for gx in range(16, 138, 8):
        c.fill(gx, 18, gx + 1, 56, (196, 208, 222, 255))
    for gy in range(25, 57, 8):
        c.fill(9, gy, 137, gy + 1, (196, 208, 222, 255))

    # Input (56,35) & Output (116,35) slots + center rolling chamber (77, 25) -> (111, 53)
    draw_recessed_bay(c, 77, 25, 111, 53, bg=(166, 172, 180), dark=(82, 88, 96), light=(232, 236, 242), grain=2)
    ghost = {"#": (96, 104, 114, 195)}
    draw_mc_slot(c, 56, 35, bg=(138, 142, 148), rim_accent=(76, 114, 156))
    c.draw_sprite(58, 37, ICON_INGOT, ghost)
    draw_mc_slot(c, 116, 35, bg=(138, 142, 148), rim_accent=(196, 124, 52))
    c.draw_sprite(118, 37, ICON_PLATE, ghost)

    # Telemetry strip (8, 59) -> (138, 68)
    draw_recessed_bay(c, 8, 59, 138, 68, bg=(226, 224, 214), dark=(106, 104, 96), light=(250, 248, 242), grain=1)

    draw_wooden_inventory_drawer(c, 72, 84, 142, 166)
    c.save_png(OUT_DIR / "rolling_shaft_machine.png")


def build_wall_panel(
    filename: str,
    w: int,
    h: int,
    base: tuple[int, int, int],
    light: tuple[int, int, int],
    shadow: tuple[int, int, int],
    seed: int,
    hazard: bool = False,
    busbar_y: int | None = None,
    plaque: tuple[int, int, int, int] | None = None,
    extra_bay: tuple[int, int, int, int] | None = None,
    terminals: bool = False,
    cal_ticks: bool = False,
) -> None:
    """Builds a Concept 1 wall-mounted / benchtop instrument panel (no inventory)."""
    c = Canvas(256, 256)
    draw_mc_box(c, 0, 0, w, h, base=base, light=light, shadow=shadow, grain=3, seed=seed)
    for sx, sy in [(5, 5), (w - 8, 5), (5, h - 8), (w - 8, h - 8)]:
        draw_screw(c, sx, sy, (118, 92, 46), (242, 220, 168))
    if hazard:
        draw_hazard_stripe(c, w - 46, 5, 34, 7)
    if terminals:
        c.fill(w - 32, 5, w - 26, 11, (196, 66, 58, 255))
        c.fill(w - 23, 5, w - 17, 11, (64, 124, 196, 255))
    if cal_ticks:
        for i in range(6):
            tx = w - 36 + i * 4
            th = 6 if i % 2 == 0 else 3
            c.fill(tx, 12 - th, tx + 1, 12, (74, 88, 92, 255))
    if extra_bay is not None:
        draw_recessed_bay(c, *extra_bay, bg=(base[0] - 16, base[1] - 16, base[2] - 16),
                          dark=(shadow[0] + 10, shadow[1] + 10, shadow[2] + 10),
                          light=(min(255, light[0] - 8), min(255, light[1] - 8), min(255, light[2] - 8)), grain=2)
    if busbar_y is not None:
        c.fill(8, busbar_y, w - 8, busbar_y + 2, (192, 116, 56, 255))
        c.fill(8, busbar_y + 2, w - 8, busbar_y + 3, (112, 66, 30, 255))
    if plaque is not None:
        draw_recessed_bay(c, *plaque, bg=(222, 218, 206), dark=(104, 100, 90), light=(250, 248, 240), grain=1)
    c.save_png(OUT_DIR / filename)


def main() -> None:
    # Split faceplate + wooden workbench drawer screens (with player inventory)
    build_heat_furnace_concept1()
    build_fuel_generator_concept1()
    build_electrical_machine_concept2()
    build_electrical_furnace_concept1()
    build_battery_charger_concept1()
    build_power_capacitor_concept1()
    build_solar_panel_concept1()
    build_lamp_socket_concept1()
    build_rolling_shaft_concept1()

    # Wall-mounted / benchtop instrument panels (no player inventory)
    build_electrical_breaker_concept1()
    build_wall_panel("dc_generator.png", 176, 110, (184, 190, 176), (236, 240, 230), (88, 94, 82), 801,
                     plaque=(70, 64, 134, 100))
    build_wall_panel("transformer.png", 186, 148, (190, 194, 200), (244, 246, 250), (88, 92, 98), 802,
                     hazard=True, busbar_y=73, plaque=(8, 19, 132, 70))
    build_wall_panel("electrical_relay.png", 176, 96, (190, 194, 200), (244, 246, 250), (88, 92, 98), 803,
                     hazard=True, plaque=(10, 44, 126, 89))
    build_wall_panel("storage_battery.png", 236, 128, (184, 196, 196), (236, 244, 244), (86, 98, 98), 804,
                     terminals=True, plaque=(10, 49, 172, 112))
    build_wall_panel("lamp_supply.png", 196, 122, (204, 198, 188), (248, 245, 238), (96, 90, 82), 805,
                     plaque=(10, 96, 144, 114))
    build_wall_panel("sensor.png", 176, 148, (190, 198, 198), (242, 248, 248), (86, 96, 96), 806,
                     cal_ticks=True, plaque=(8, 116, 128, 140))
    build_wall_panel("signal_trimmer.png", 176, 96, (190, 198, 198), (242, 248, 248), (86, 96, 96), 807,
                     cal_ticks=True, plaque=(12, 18, 86, 42))
    build_wall_panel("tachometer.png", 196, 132, (190, 198, 198), (242, 248, 248), (86, 96, 96), 808,
                     cal_ticks=True, plaque=(10, 72, 136, 98))
    build_wall_panel("mqtt_energy_meter.png", 176, 132, (188, 194, 202), (240, 244, 250), (84, 90, 98), 809,
                     cal_ticks=True, plaque=(8, 66, 124, 122))
    build_wall_panel("mqtt_signal_controller.png", 176, 148, (188, 194, 202), (240, 244, 250), (84, 90, 98), 810,
                     cal_ticks=True, plaque=(8, 128, 168, 142))
    build_wall_panel("fe_converter.png", 176, 132, (188, 194, 202), (240, 244, 250), (84, 90, 98), 811,
                     busbar_y=39, plaque=(10, 44, 124, 92))
    print(f"Generated all 21 Concept 1 GUI textures in {OUT_DIR}")


if __name__ == "__main__":
    main()
