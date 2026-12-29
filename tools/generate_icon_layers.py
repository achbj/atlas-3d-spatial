#!/usr/bin/env python3
"""Generate 1024x1024 2-Layer 3D Spatial Launcher Icon for Atlas 3D.

Layer 0 (Background): Deep sapphire-indigo museum globe grid with subtle celestial glow.
Layer 1 (Foreground, true RGBA alpha): Crisp 3D exploded precision gyroscopic sphere &
three floating exploded orbital shell arcs in luminous cyan, coral-red, and brushed gold.
"""

from __future__ import annotations

import math
import struct
import zlib
from pathlib import Path

PROJECT_ROOT = Path(__file__).resolve().parent.parent
OUT_DIR = PROJECT_ROOT / "assets_src" / "icon_layers"
SIZE = 1024


def clamp(v: float) -> int:
    return 0 if v < 0 else (255 if v > 255 else int(v))


def write_png_rgba(path: Path, w: int, h: int, buf: bytes) -> None:
    def chunk(tag: bytes, data: bytes) -> bytes:
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)
    stride = w * 4
    raw = bytearray()
    for y in range(h):
        raw.append(0)
        raw.extend(buf[y * stride : (y + 1) * stride])
    ihdr = struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(bytes(raw), 6)) + chunk(b"IEND", b"")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(png)


def make_bg(path: Path) -> None:
    buf = bytearray(SIZE * SIZE * 4)
    c = SIZE * 0.5
    for y in range(SIZE):
        dy = (y - c) / c
        for x in range(SIZE):
            dx = (x - c) / c
            r = math.hypot(dx, dy)
            glow = math.exp(-r * r * 2.0)
            ring = 1.0 if abs(r - 0.78) < 0.012 else 0.0
            i = (y * SIZE + x) * 4
            buf[i] = clamp(12 + 24 * glow + 42 * ring)
            buf[i + 1] = clamp(18 + 52 * glow + 185 * ring)
            buf[i + 2] = clamp(36 + 115 * glow + 245 * ring)
            buf[i + 3] = 255
    write_png_rgba(path, SIZE, SIZE, bytes(buf))


def make_fg(path: Path) -> None:
    buf = bytearray(SIZE * SIZE * 4)

    def blend(px: int, py: int, r: int, g: int, b: int, a: float) -> None:
        if px < 0 or py < 0 or px >= SIZE or py >= SIZE or a <= 0:
            return
        i = (py * SIZE + px) * 4
        oa = buf[i + 3] / 255.0
        na = a + oa * (1.0 - a)
        if na <= 1e-6:
            return
        buf[i] = clamp((r * a + buf[i] * oa * (1.0 - a)) / na)
        buf[i + 1] = clamp((g * a + buf[i + 1] * oa * (1.0 - a)) / na)
        buf[i + 2] = clamp((b * a + buf[i + 2] * oa * (1.0 - a)) / na)
        buf[i + 3] = clamp(na * 255.0)

    def disc(cx: float, cy: float, rad: float, col: tuple[int, int, int], shade: bool = False) -> None:
        for y in range(max(0, int(cy - rad - 2)), min(SIZE, int(cy + rad + 3))):
            for x in range(max(0, int(cx - rad - 2)), min(SIZE, int(cx + rad + 3))):
                d = math.hypot(x - cx, y - cy)
                if d <= rad + 1.5:
                    a = max(0.0, min(1.0, (rad + 1.0 - d) / 1.5))
                    if shade:
                        nx = (x - cx) / max(1.0, rad)
                        ny = (y - cy) / max(1.0, rad)
                        nz = math.sqrt(max(0.0, 1.0 - nx * nx - ny * ny))
                        lit = max(0.35, min(1.3, 0.45 + 0.85 * (-0.35 * nx - 0.45 * ny + 0.82 * nz)))
                        blend(x, y, clamp(col[0] * lit), clamp(col[1] * lit), clamp(col[2] * lit), a)
                    else:
                        blend(x, y, col[0], col[1], col[2], a)

    def ellipse_ring(cx: float, cy: float, rx: float, ry: float, tilt: float, thickness: float, col: tuple[int, int, int]) -> None:
        ct, st = math.cos(tilt), math.sin(tilt)
        steps = 220
        for s in range(steps):
            ang = 2.0 * math.pi * s / steps
            lx, ly = rx * math.cos(ang), ry * math.sin(ang)
            px = cx + lx * ct - ly * st
            py = cy + lx * st + ly * ct
            disc(px, py, thickness * 0.5, col)

    # Outer cyan & gold exploded orbital learning rings
    ellipse_ring(512, 512, 345, 138, -0.52, 26, (42, 218, 255))
    ellipse_ring(512, 512, 345, 138, 0.52, 26, (248, 194, 72))

    # Central shaded 3D learning core + 3 exploded satellite subsystem spheres
    disc(512, 512, 148, (54, 155, 255), shade=True)
    disc(512, 512, 62, (255, 232, 165), shade=True)
    disc(245, 345, 58, (240, 74, 88), shade=True)   # Anatomy coral node
    disc(785, 345, 58, (58, 232, 178), shade=True)  # Engineering emerald node
    disc(512, 815, 58, (248, 190, 68), shade=True)  # AI gold node

    write_png_rgba(path, SIZE, SIZE, bytes(buf))


def main() -> int:
    bg, fg = OUT_DIR / "atlas_icon_bg.png", OUT_DIR / "atlas_icon_fg.png"
    make_bg(bg)
    make_fg(fg)
    print(f"Generated 1024x1024 Atlas 3D icon layers: {bg.stat().st_size}B, {fg.stat().st_size}B")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
