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


def build_electrical_machine_concept2() -> None:
    """
    CONCEPT 2: Live Interactive Mechanical/Electrical Schematic.
    Blueprint/workshop plate with millimeter schematic grid, copper busbar channels,
    and central live-animated machine chamber.
    """
    c = Canvas(256, 256)

    # Brushed workshop steel housing (176x166)
    draw_mc_box(
        c, 0, 0, 176, 166,
        base=(194, 198, 204),
        light=(246, 248, 252),
        shadow=(88, 92, 98),
        grain=3,
        seed=202,
    )
    for sx, sy in [(5, 5), (168, 5), (5, 158), (168, 158)]:
        draw_screw(c, sx, sy, (112, 118, 126), (240, 244, 250))

    # Recessed engineering blueprint/schematic bay (8, 18) -> (168, 60)
    draw_recessed_bay(c, 8, 18, 168, 60, bg=(214, 222, 232), dark=(94, 106, 122), light=(244, 248, 254), grain=1)
    # Subtle 8x8 drafting grid lines inside schematic bay
    grid_col = (196, 208, 222, 255)
    for gx in range(16, 168, 8):
        c.fill(gx, 19, gx + 1, 59, grid_col)
    for gy in range(26, 60, 8):
        c.fill(9, gy, 167, gy + 1, grid_col)

    # Central animated mechanism housing chamber (68, 25) -> (104, 55)
    draw_recessed_bay(c, 68, 25, 104, 55, bg=(166, 172, 180), dark=(82, 88, 96), light=(232, 236, 242), grain=2)

    ghost_pal = {"#": (96, 104, 114, 195)}

    # Booster slot (16, 34) with copper rim + lightning icon
    draw_mc_slot(c, 16, 34, bg=(138, 142, 148), rim_accent=(196, 124, 52))
    c.draw_sprite(18, 36, ICON_LIGHTNING, ghost_pal)

    # Input slot (44, 34) with ingot icon
    draw_mc_slot(c, 44, 34, bg=(138, 142, 148), rim_accent=(76, 114, 156))
    c.draw_sprite(46, 36, ICON_INGOT, ghost_pal)

    # 2x2 Output tray (112, 25) .. (130, 43)
    draw_mc_slot(c, 112, 25, bg=(138, 142, 148))
    draw_mc_slot(c, 130, 25, bg=(138, 142, 148))
    draw_mc_slot(c, 112, 43, bg=(138, 142, 148))
    draw_mc_slot(c, 130, 43, bg=(138, 142, 148))

    # Recessed brass/enamel telemetry tag (8, 62) -> (168, 72)
    draw_recessed_bay(c, 8, 62, 168, 72, bg=(226, 224, 214), dark=(106, 104, 96), light=(250, 248, 242), grain=1)

    # Player inventory (84, 142)
    draw_player_inventory(c, 84, 142, bg=(139, 142, 147), dark=(56, 59, 64), light=(248, 250, 252))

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


def main() -> None:
    build_heat_furnace_concept1()
    build_electrical_machine_concept2()
    build_lamp_socket_concept3()
    print(f"Generated 3 distinct concept GUI textures in {OUT_DIR}")


if __name__ == "__main__":
    main()
