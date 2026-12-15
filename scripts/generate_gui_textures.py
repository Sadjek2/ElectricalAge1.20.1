#!/usr/bin/env python3
"""
Generates authentic Minecraft-native pixel-art 256x256 PNG GUI textures
for ElectricalAge 1.20.1 (zero external dependencies — pure Python zlib/struct).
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
                # Alpha blend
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
        """Deterministic subtle Minecraft-style pixel grain."""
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
            raw.append(0)  # filter type 0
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


def draw_mc_panel(
    c: Canvas,
    w: int,
    h: int,
    base: tuple[int, int, int],
    light: tuple[int, int, int],
    shadow: tuple[int, int, int],
    grain: int = 4,
    seed: int = 1,
) -> None:
    """Authentic Minecraft 1.20 rounded-corner beveled GUI window with pixel grain."""
    border = (20, 20, 22, 255)
    lt = (*light, 255)
    sh = (*shadow, 255)

    c.fill_grain(2, 2, w - 2, h - 2, base, amplitude=grain, seed=seed)

    # Outer black border (classic MC 3px rounded corners)
    c.fill(3, 0, w - 3, 1, border)
    c.fill(3, h - 1, w - 3, h, border)
    c.fill(0, 3, 1, h - 3, border)
    c.fill(w - 1, 3, w, h - 3, border)
    for cx, cy in [
        (1, 1), (2, 1), (1, 2),
        (w - 2, 1), (w - 3, 1), (w - 2, 2),
        (1, h - 2), (2, h - 2), (1, h - 3),
        (w - 2, h - 2), (w - 3, h - 2), (w - 2, h - 3),
    ]:
        c.set_px(cx, cy, border)

    # Top & left 2px highlight bevel
    c.fill(3, 1, w - 3, 3, lt)
    c.fill(1, 3, 3, h - 3, lt)
    c.set_px(2, 2, lt)

    # Bottom & right 2px shadow bevel
    c.fill(3, h - 3, w - 3, h - 1, sh)
    c.fill(w - 3, 3, w - 1, h - 3, sh)
    c.set_px(w - 3, h - 3, sh)

    # Blend corner joints
    mid = ((light[0] + shadow[0]) // 2, (light[1] + shadow[1]) // 2, (light[2] + shadow[2]) // 2, 255)
    c.fill(w - 3, 1, w - 1, 3, mid)
    c.fill(1, h - 3, 3, h - 1, mid)


def draw_mc_slot(
    c: Canvas,
    slot_x: int,
    slot_y: int,
    bg: tuple[int, int, int] = (139, 139, 139),
    dark: tuple[int, int, int] = (55, 55, 55),
    light: tuple[int, int, int] = (255, 255, 255),
    rim_accent: tuple[int, int, int] | None = None,
) -> None:
    """Standard 18x18 recessed Minecraft slot centered on (slot_x, slot_y)."""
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
        c.fill(x - 1, y - 1, x + 19, y, (r, g, b, 190))
        c.fill(x - 1, y + 18, x + 19, y + 19, (r, g, b, 190))
        c.fill(x - 1, y, x, y + 18, (r, g, b, 190))
        c.fill(x + 18, y, x + 19, y + 18, (r, g, b, 190))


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


# --- Ghost slot icons (12x12 centered inside 16x16 slot at +2,+2) ---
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

# --- Active sprites ---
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

ARROW_24x17 = [
    "..............##........",
    "..............###.......",
    "..............####......",
    "..............#####.....",
    "###############.####....",
    "###############..####...",
    "###############...####..",
    "###############....####.",
    "###############.....####",
    "###############....####.",
    "###############...####..",
    "###############..####...",
    "###############.####....",
    "..............#####.....",
    "..............####......",
    "..............###.......",
    "..............##........",
]


def build_heat_furnace() -> None:
    c = Canvas(256, 256)
    # Warm Minecraft stone-masonry furnace panel (176x190)
    draw_mc_panel(
        c, 176, 190,
        base=(196, 189, 180),
        light=(244, 240, 234),
        shadow=(94, 88, 82),
        grain=4,
        seed=101,
    )

    # Subtle carved stone-brick border course at top & sides of firebox
    brick_line = (160, 152, 143, 180)
    c.fill(4, 16, 172, 17, brick_line)
    for bx in range(20, 168, 24):
        c.fill(bx, 4, bx + 1, 16, brick_line)

    # Firebox recessed chamber around the 4 top slots
    draw_recessed_bay(c, 6, 19, 170, 46, bg=(170, 162, 153), dark=(102, 95, 88), light=(232, 226, 218), grain=4)

    # 4 slots: Fuel (26,22), Combustion Chamber (62,22), Insulation (98,22), Regulator (134,22)
    ghost_pal = {"#": (104, 98, 92, 185)}
    draw_mc_slot(c, 26, 22, bg=(136, 130, 124), rim_accent=(196, 102, 42))
    c.draw_sprite(26 + 2, 22 + 2, ICON_COAL, ghost_pal)

    draw_mc_slot(c, 62, 22, bg=(136, 130, 124))
    c.draw_sprite(62 + 2, 22 + 2, ICON_CHAMBER, ghost_pal)

    draw_mc_slot(c, 98, 22, bg=(136, 130, 124))
    c.draw_sprite(98 + 2, 22 + 2, ICON_INSULATION, ghost_pal)

    draw_mc_slot(c, 134, 22, bg=(136, 130, 124))
    c.draw_sprite(134 + 2, 22 + 2, ICON_REGULATOR, ghost_pal)

    # Etched unlit flame next to fuel slot at (9, 23)
    unlit_flame = {"o": (118, 110, 103, 210), "Y": (132, 124, 117, 210), "W": (146, 139, 132, 210)}
    c.draw_sprite(9, 23, FLAME_14, unlit_flame)

    # Recessed parchment/slate telemetry bay (6, 48) -> (120, 70)
    draw_recessed_bay(c, 6, 48, 120, 70, bg=(214, 206, 194), dark=(104, 96, 88), light=(248, 244, 238), grain=2)

    # Subtle separator line above Inventory
    c.fill(7, 93, 169, 94, (132, 125, 117, 255))
    c.fill(7, 94, 169, 95, (238, 233, 226, 255))

    # Player inventory (108, 166)
    draw_player_inventory(c, 108, 166, bg=(139, 135, 130), dark=(60, 56, 52), light=(246, 242, 236))

    # --- Active sprites on right side of 256x256 sheet ---
    # Lit flame (176, 0, 14x14)
    lit_flame = {
        "o": (214, 72, 16, 255),
        "Y": (246, 168, 32, 255),
        "W": (255, 242, 168, 255),
    }
    c.draw_sprite(176, 0, FLAME_14, lit_flame)

    c.save_png(OUT_DIR / "heat_furnace.png")


def build_electrical_machine() -> None:
    c = Canvas(256, 256)
    # Classic Minecraft brushed steel machine housing (176x166)
    draw_mc_panel(
        c, 176, 166,
        base=(194, 198, 204),
        light=(246, 248, 252),
        shadow=(88, 92, 98),
        grain=3,
        seed=202,
    )

    # Corner machined screws
    for sx, sy in [(5, 5), (168, 5), (5, 158), (168, 158)]:
        draw_screw(c, sx, sy, (118, 122, 130), (238, 242, 248))

    # Recessed workshop bay around machine slots (8, 19) -> (168, 59)
    draw_recessed_bay(c, 8, 19, 168, 60, bg=(174, 179, 186), dark=(104, 109, 117), light=(234, 238, 244), grain=3)

    ghost_pal = {"#": (102, 108, 116, 195)}

    # Booster slot (16, 34) with copper accent rim & lightning ghost icon
    draw_mc_slot(c, 16, 34, bg=(136, 140, 146), rim_accent=(192, 128, 56))
    c.draw_sprite(16 + 2, 34 + 2, ICON_LIGHTNING, ghost_pal)

    # Input slot (44, 34) with ingot ghost icon
    draw_mc_slot(c, 44, 34, bg=(136, 140, 146))
    c.draw_sprite(44 + 2, 34 + 2, ICON_INGOT, ghost_pal)

    # 2x2 output tray (112, 25), (130, 25), (112, 43), (130, 43)
    draw_mc_slot(c, 112, 25, bg=(136, 140, 146))
    draw_mc_slot(c, 130, 25, bg=(136, 140, 146))
    draw_mc_slot(c, 112, 43, bg=(136, 140, 146))
    draw_mc_slot(c, 130, 43, bg=(136, 140, 146))

    # Etched unlit progress arrow at (73, 34)
    arrow_unlit = {"#": (122, 127, 135, 255), ".": None}
    # Fill interior of arrow softly
    for dy, row in enumerate(ARROW_24x17):
        inside = False
        for dx, ch in enumerate(row):
            if ch == "#":
                c.set_px(73 + dx, 34 + dy, (118, 123, 132, 255))
            elif 4 <= dy <= 12 and dx < 18 and "#" in row[dx:]:
                c.set_px(73 + dx, 34 + dy, (140, 145, 154, 255))

    # Unlit power bolt indicator at (152, 36)
    c.draw_sprite(152, 36, ICON_LIGHTNING, {"#": (122, 127, 135, 200)})

    # Clean recessed telemetry strip (8, 62) -> (168, 72)
    draw_recessed_bay(c, 8, 61, 168, 72, bg=(216, 220, 226), dark=(106, 112, 120), light=(248, 250, 254), grain=1)

    # Player inventory (84, 142)
    draw_player_inventory(c, 84, 142, bg=(139, 142, 147), dark=(56, 59, 64), light=(248, 250, 252))

    # --- Active sprites on right side of 256x256 sheet ---
    # Lit progress arrow (176, 0, 24x17) — crisp white/warm-amber industrial fill
    for dy, row in enumerate(ARROW_24x17):
        for dx, ch in enumerate(row):
            if ch == "#":
                c.set_px(176 + dx, 0 + dy, (218, 126, 36, 255))
            elif 4 <= dy <= 12 and dx < 20 and "#" in row[dx:]:
                c.set_px(176 + dx, 0 + dy, (246, 186, 68, 255))

    # Lit power bolt (176, 20, 12x12)
    c.draw_sprite(176, 20, ICON_LIGHTNING, {"#": (236, 172, 34, 255)})

    c.save_png(OUT_DIR / "electrical_machine.png")


def build_lamp_socket() -> None:
    c = Canvas(256, 256)
    # Warm architectural brass/limestone Minecraft panel (176x166)
    draw_mc_panel(
        c, 176, 166,
        base=(204, 198, 188),
        light=(248, 245, 238),
        shadow=(96, 90, 82),
        grain=3,
        seed=303,
    )

    # Brass screws in corners
    for sx, sy in [(5, 5), (168, 5), (5, 158), (168, 158)]:
        draw_screw(c, sx, sy, (132, 104, 58), (242, 224, 178))

    # Left fixture socket bay (7, 17) -> (48, 66)
    draw_recessed_bay(c, 7, 17, 48, 66, bg=(182, 174, 162), dark=(110, 102, 92), light=(238, 233, 224), grain=3)

    ghost_pal = {"#": (106, 98, 88, 195)}

    # Bulb slot (26, 20) with warm brass rim & bulb ghost icon
    draw_mc_slot(c, 26, 20, bg=(140, 134, 126), rim_accent=(204, 152, 56))
    c.draw_sprite(26 + 2, 20 + 2, ICON_BULB, ghost_pal)

    # Cable slot (26, 44) with copper rim & wire ghost icon
    draw_mc_slot(c, 26, 44, bg=(140, 134, 126), rim_accent=(178, 108, 64))
    c.draw_sprite(26 + 2, 44 + 2, ICON_CABLE, ghost_pal)

    # Unlit status icons left of slots: bulb at (10, 22), cable at (10, 46)
    c.draw_sprite(10, 22, ICON_BULB, {"#": (132, 124, 114, 210)})
    c.draw_sprite(10, 46, ICON_CABLE, {"#": (132, 124, 114, 210)})

    # Recessed status readout plate (52, 54) -> (168, 70) — well above "Inventory" at y=73!
    draw_recessed_bay(c, 52, 54, 168, 70, bg=(220, 214, 204), dark=(112, 104, 94), light=(250, 246, 240), grain=1)

    # Player inventory (84, 142)
    draw_player_inventory(c, 84, 142, bg=(142, 137, 130), dark=(58, 54, 48), light=(248, 244, 238))

    # --- Active sprites on right side of 256x256 sheet ---
    # Lit glowing bulb (176, 0, 12x12)
    c.draw_sprite(176, 0, ICON_BULB, {"#": (246, 194, 48, 255)})
    # Lit connected copper cable (176, 16, 12x12)
    c.draw_sprite(176, 16, ICON_CABLE, {"#": (208, 112, 46, 255)})

    c.save_png(OUT_DIR / "lamp_socket.png")


def main() -> None:
    build_heat_furnace()
    build_electrical_machine()
    build_lamp_socket()
    print(f"Generated 3 pixel-art GUI textures in {OUT_DIR}")


if __name__ == "__main__":
    main()
