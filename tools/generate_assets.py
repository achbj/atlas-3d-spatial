#!/usr/bin/env python3
"""Museum-Grade Multi-Part Textured PBR OpenUSD (.usdz) Generator for Atlas 3D.

Produces 25 individually pinchable & explodable PBR OpenUSD .usdz components across
4 universal spatial learning assemblies + shared holographic plinth & selection halo:

  Shared Studio Rig (2):
    - holo_plinth.usdz       : Obsidian/titanium floating compass pedestal
    - select_halo.usdz       : Glowing cyan/gold active-part selection ring

  1. High-Bypass Jet Turbofan Engine (7 parts, aligned along X axis):
    - jet_cowling.usdz       : Aerodynamic split-shell nacelle cowling (X-ray shell!)
    - jet_fan_rotor.usdz     : 14-blade swept titanium intake fan + spiral spinner
    - jet_compressor.usdz    : 4-stage tapered axial high-pressure compressor
    - jet_combustor.usdz     : Annular Inconel combustor with glowing plasma-orange core
    - jet_turbine.usdz       : Copper-gold superalloy high-pressure turbine wheel
    - jet_nozzle.usdz        : Convergent exhaust chevron nozzle & central cone
    - jet_shaft.usdz         : Coaxial machined-steel high-pressure drive shaft

  2. Human Cardiovascular Heart (6 organic anatomical parts):
    - heart_left_ventricle.usdz  : Sculpted muscular crimson left ventricular apex
    - heart_right_ventricle.usdz : Sculpted burgundy-violet right ventricular wall
    - heart_atria.usdz           : Dual upper atrial chambers & auricles
    - heart_aorta.usdz           : Curved scarlet Aortic Arch + 3 carotid branches
    - heart_pulmonary.usdz       : Branching royal-blue Pulmonary Artery & Vena Cava
    - heart_valves.usdz          : Luminous gold/ivory internal Mitral & Aortic valves

  3. Brushless 3-Phase EV Electric Motor (5 parts, aligned along X axis):
    - motor_housing.usdz     : Finned anodized aluminum CNC stator housing (X-ray shell!)
    - motor_windings.usdz    : 12 radial brushed-copper electromagnetic stator coils
    - motor_rotor.usdz       : Laminated steel rotor with alternating N (red) / S (blue) magnets
    - motor_shaft.usdz       : Chrome spline drive shaft + twin ceramic bearings
    - motor_endbell.usdz     : Cast-titanium encoder end-bell & cyan Hall sensor ring

  4. Frontier Transformer Neural Network (5 parts, stacked along Y axis):
    - ai_embeddings.usdz     : Glowing etched Token + Positional Embedding tensor slab
    - ai_attention_qkv.usdz  : Multi-Head Q (cyan) / K (amber) / V (emerald) attention core
    - ai_ffn_mlp.usdz        : Cobalt/violet SwiGLU Feed-Forward MLP expansion strata
    - ai_layernorm.usdz      : Brushed-gold Residual Skip-Connection & RMSNorm gates
    - ai_logits_head.usdz    : Luminous Softmax Output Probability bars & token spire
"""

from __future__ import annotations

import json
import math
import os
import shutil
import struct
import subprocess
import sys
import zlib
from pathlib import Path
from typing import Dict, List, Optional, Tuple

PROJECT_ROOT = Path(__file__).resolve().parent.parent
SKILL_ROOT = Path.home() / ".gemini" / "config" / "plugins" / "pico-general-agentic-tools" / "skills" / "pico-openusd-mesh"
PREPARE_ENV = SKILL_ROOT / "scripts" / "prepare_env.py"
ASSETS_SRC = PROJECT_ROOT / "assets_src"
ANDROID_MODELS_DIR = PROJECT_ROOT / "app" / "src" / "main" / "assets" / "models"
ANDROID_TEXTURES_DIR = PROJECT_ROOT / "app" / "src" / "main" / "assets" / "textures"


def resolve_openusd_python() -> str:
    for sibling_name in ("roomcraft-spatial", "gravitas-spatial", "nedo-spatial"):
        sibling = PROJECT_ROOT.parent / sibling_name / ".pico-cache" / "openusd"
        if sibling.exists():
            for py in sibling.glob("*/venv/bin/python"):
                if py.exists():
                    return str(py)
    proc = subprocess.run([sys.executable, str(PREPARE_ENV), "--workspace", str(PROJECT_ROOT)], capture_output=True, text=True, check=True)
    info = json.loads(proc.stdout)
    if not info.get("ready"):
        raise RuntimeError(f"OpenUSD prepare_env failed: {info}")
    return str(info["interpreterPath"])


if "--in-usd-venv" not in sys.argv:
    usd_py = resolve_openusd_python()
    raise SystemExit(subprocess.run([usd_py, __file__, "--in-usd-venv"], check=False).returncode)

from pxr import Gf, Sdf, Usd, UsdGeom, UsdShade, UsdUtils, Vt  # noqa: E402


def clamp_u8(v: float) -> int:
    return 0 if v < 0 else (255 if v > 255 else int(v))


def write_png_rgb(path: Path, width: int, height: int, rgb_bytes: bytes) -> None:
    def chunk(tag: bytes, data: bytes) -> bytes:
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)
    stride = width * 3
    raw = bytearray()
    for y in range(height):
        raw.append(0)
        raw.extend(rgb_bytes[y * stride : (y + 1) * stride])
    ihdr = struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(bytes(raw), 6)) + chunk(b"IEND", b"")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(png)


def write_png_rgba(path: Path, width: int, height: int, rgba_bytes: bytes) -> None:
    def chunk(tag: bytes, data: bytes) -> bytes:
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)
    stride = width * 4
    raw = bytearray()
    for y in range(height):
        raw.append(0)
        raw.extend(rgba_bytes[y * stride : (y + 1) * stride])
    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(bytes(raw), 6)) + chunk(b"IEND", b"")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(png)


# ---------- Procedural PBR Textures ----------

def gen_plinth_tex(path: Path, size: int = 256) -> None:
    buf = bytearray(size * size * 3)
    c = size * 0.5
    for y in range(size):
        for x in range(size):
            dx, dy = (x - c) / c, (y - c) / c
            r = math.hypot(dx, dy)
            ang = math.atan2(dy, dx)
            rr, gg, bb = 18.0, 22.0, 32.0
            if any(abs(r - q) < 0.018 for q in (0.35, 0.68, 0.90)):
                rr, gg, bb = 48.0, 205.0, 255.0
            elif abs(math.sin(ang * 6.0)) < 0.03 and 0.35 < r < 0.90:
                rr, gg, bb = 35.0, 120.0, 165.0
            i = (y * size + x) * 3
            buf[i], buf[i + 1], buf[i + 2] = clamp_u8(rr), clamp_u8(gg), clamp_u8(bb)
    write_png_rgb(path, size, size, bytes(buf))


def gen_brushed_metal_tex(path: Path, base: Tuple[int, int, int], stripe_col: Optional[Tuple[int, int, int]] = None, size: int = 256) -> None:
    buf = bytearray(size * size * 3)
    for y in range(size):
        streak = math.sin(y * 0.9) * 7.0 + math.cos(y * 2.5) * 4.0
        for x in range(size):
            if stripe_col and 108 <= y <= 148:
                rr, gg, bb = stripe_col[0] + streak * 0.5, stripe_col[1] + streak * 0.5, stripe_col[2] + streak * 0.5
            else:
                panel = -14.0 if (x % 64 < 2 or y % 64 < 2) else 0.0
                g = math.sin(x * 0.12 + y * 0.05) * 4.0 + streak + panel
                rr, gg, bb = base[0] + g, base[1] + g, base[2] + g
            i = (y * size + x) * 3
            buf[i], buf[i + 1], buf[i + 2] = clamp_u8(rr), clamp_u8(gg), clamp_u8(bb)
    write_png_rgb(path, size, size, bytes(buf))


def gen_cardiac_muscle_tex(path: Path, base: Tuple[int, int, int], vein: Tuple[int, int, int], size: int = 256) -> None:
    buf = bytearray(size * size * 3)
    for y in range(size):
        for x in range(size):
            u, v = x / size, y / size
            fiber = math.sin((u * 18.0 + v * 6.0) * math.pi) * 12.0 + math.cos((u * 7.0 - v * 14.0) * math.pi) * 8.0
            vessel = abs(math.sin((u * 4.0 + math.sin(v * 6.28) * 0.35) * math.pi)) < 0.045
            if vessel:
                rr, gg, bb = vein[0], vein[1], vein[2]
            else:
                rr, gg, bb = base[0] + fiber, base[1] + fiber * 0.6, base[2] + fiber * 0.6
            i = (y * size + x) * 3
            buf[i], buf[i + 1], buf[i + 2] = clamp_u8(rr), clamp_u8(gg), clamp_u8(bb)
    write_png_rgb(path, size, size, bytes(buf))


def gen_copper_coil_tex(path: Path, size: int = 256) -> None:
    buf = bytearray(size * size * 3)
    for y in range(size):
        wire = math.sin(y * 1.45) * 28.0
        for x in range(size):
            sheen = math.cos(x * 0.08) * 12.0
            i = (y * size + x) * 3
            buf[i] = clamp_u8(205 + wire + sheen)
            buf[i + 1] = clamp_u8(116 + wire * 0.65 + sheen * 0.5)
            buf[i + 2] = clamp_u8(54 + wire * 0.35)
    write_png_rgb(path, size, size, bytes(buf))


def gen_tensor_grid_tex(path: Path, base: Tuple[int, int, int], line: Tuple[int, int, int], size: int = 256) -> None:
    buf = bytearray(size * size * 3)
    for y in range(size):
        for x in range(size):
            cell_edge = (x % 32 < 3) or (y % 32 < 3)
            cell_val = ((x // 32) * 7 + (y // 32) * 13) % 5 / 5.0
            if cell_edge:
                rr, gg, bb = line
            else:
                rr = base[0] + cell_val * 35
                gg = base[1] + cell_val * 45
                bb = base[2] + cell_val * 55
            i = (y * size + x) * 3
            buf[i], buf[i + 1], buf[i + 2] = clamp_u8(rr), clamp_u8(gg), clamp_u8(bb)
    write_png_rgb(path, size, size, bytes(buf))


def gen_particle_glow_png(path: Path, size: int = 64) -> None:
    buf = bytearray(size * size * 4)
    c = (size - 1) * 0.5
    for y in range(size):
        for x in range(size):
            r = math.hypot((x - c) / c, (y - c) / c)
            a = max(0.0, 1.0 - r) ** 2.0
            core = max(0.0, 1.0 - r * 1.5) ** 1.4
            i = (y * size + x) * 4
            buf[i], buf[i + 1], buf[i + 2], buf[i + 3] = clamp_u8(215 + 40 * core), clamp_u8(235 + 20 * core), 255, clamp_u8(a * 255)
    write_png_rgba(path, size, size, bytes(buf))


# ---------- Sculptural Mesh Primitives ----------

class MeshBuilder:
    def __init__(self) -> None:
        self.pts: List[Tuple[float, float, float]] = []
        self.uvs: List[Tuple[float, float]] = []
        self.tris: List[Tuple[int, int, int]] = []
        self.mat_groups: Dict[str, List[int]] = {}

    def _tri(self, a: int, b: int, c: int, mat: str) -> None:
        idx = len(self.tris)
        self.tris.append((a, b, c))
        self.mat_groups.setdefault(mat, []).append(idx)

    def add_quad(self, p0, p1, p2, p3, uv0, uv1, uv2, uv3, mat: str) -> None:
        b = len(self.pts)
        self.pts.extend([p0, p1, p2, p3])
        self.uvs.extend([uv0, uv1, uv2, uv3])
        self._tri(b, b + 1, b + 2, mat)
        self._tri(b, b + 2, b + 3, mat)

    def add_box(self, cx: float, cy: float, cz: float, sx: float, sy: float, sz: float, mat: str, top_mat: Optional[str] = None) -> None:
        hx, hy, hz = sx * 0.5, sy * 0.5, sz * 0.5
        x0, x1, y0, y1, z0, z1 = cx - hx, cx + hx, cy - hy, cy + hy, cz - hz, cz + hz
        u = ((0.0, 0.0), (1.0, 0.0), (1.0, 1.0), (0.0, 1.0))
        self.add_quad((x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1), *u, mat)
        self.add_quad((x1, y0, z0), (x0, y0, z0), (x0, y1, z0), (x1, y1, z0), *u, mat)
        self.add_quad((x1, y0, z1), (x1, y0, z0), (x1, y1, z0), (x1, y1, z1), *u, mat)
        self.add_quad((x0, y0, z0), (x0, y0, z1), (x0, y1, z1), (x0, y1, z0), *u, mat)
        self.add_quad((x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0), *u, top_mat or mat)
        self.add_quad((x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1), *u, mat)

    def add_ellipsoid(self, cx: float, cy: float, cz: float, rx: float, ry: float, rz: float, rings: int, segs: int, mat: str, taper_y: float = 0.0) -> None:
        for ri in range(rings):
            v0, v1 = ri / rings, (ri + 1) / rings
            p0, p1 = math.pi * v0, math.pi * v1
            for si in range(segs):
                u0, u1 = si / segs, (si + 1) / segs
                t0, t1 = 2.0 * math.pi * u0, 2.0 * math.pi * u1

                def pt(phi, th):
                    ny = math.cos(phi)
                    scale = max(0.35, 1.0 + taper_y * ny)
                    return (
                        cx + rx * scale * math.sin(phi) * math.cos(th),
                        cy + ry * ny,
                        cz + rz * scale * math.sin(phi) * math.sin(th),
                    )
                self.add_quad(pt(p0, t0), pt(p1, t0), pt(p1, t1), pt(p0, t1), (u0, v0), (u0, v1), (u1, v1), (u1, v0), mat)

    def add_cylinder_y(self, cx: float, y0: float, y1: float, cz: float, r0: float, r1: float, segs: int, mat: str, cap_mat: Optional[str] = None) -> None:
        cm = cap_mat or mat
        for i in range(segs):
            a0, a1 = 2.0 * math.pi * i / segs, 2.0 * math.pi * (i + 1) / segs
            c0, s0, c1, s1 = math.cos(a0), math.sin(a0), math.cos(a1), math.sin(a1)
            self.add_quad(
                (cx + r0 * c0, y0, cz + r0 * s0), (cx + r0 * c1, y0, cz + r0 * s1),
                (cx + r1 * c1, y1, cz + r1 * s1), (cx + r1 * c0, y1, cz + r1 * s0),
                (i / segs, 0.0), ((i + 1) / segs, 0.0), ((i + 1) / segs, 1.0), (i / segs, 1.0), mat,
            )
            b = len(self.pts)
            self.pts.extend([(cx, y1, cz), (cx + r1 * c1, y1, cz + r1 * s1), (cx + r1 * c0, y1, cz + r1 * s0)])
            self.uvs.extend([(0.5, 0.5), (0.5 + 0.5 * c1, 0.5 + 0.5 * s1), (0.5 + 0.5 * c0, 0.5 + 0.5 * s0)])
            self._tri(b, b + 1, b + 2, cm)
            b2 = len(self.pts)
            self.pts.extend([(cx, y0, cz), (cx + r0 * c0, y0, cz + r0 * s0), (cx + r0 * c1, y0, cz + r0 * s1)])
            self.uvs.extend([(0.5, 0.5), (0.5 + 0.5 * c0, 0.5 + 0.5 * s0), (0.5 + 0.5 * c1, 0.5 + 0.5 * s1)])
            self._tri(b2, b2 + 1, b2 + 2, mat)

    def add_cylinder_x(self, x0: float, x1: float, cy: float, cz: float, r0: float, r1: float, segs: int, mat: str, caps: bool = True) -> None:
        for i in range(segs):
            a0, a1 = 2.0 * math.pi * i / segs, 2.0 * math.pi * (i + 1) / segs
            c0, s0, c1, s1 = math.cos(a0), math.sin(a0), math.cos(a1), math.sin(a1)
            self.add_quad(
                (x0, cy + r0 * c0, cz + r0 * s0), (x1, cy + r1 * c0, cz + r1 * s0),
                (x1, cy + r1 * c1, cz + r1 * s1), (x0, cy + r0 * c1, cz + r0 * s1),
                (0.0, i / segs), (1.0, i / segs), (1.0, (i + 1) / segs), (0.0, (i + 1) / segs), mat,
            )
            if caps:
                if r0 > 0.002:
                    b = len(self.pts)
                    self.pts.extend([(x0, cy, cz), (x0, cy + r0 * c1, cz + r0 * s1), (x0, cy + r0 * c0, cz + r0 * s0)])
                    self.uvs.extend([(0.5, 0.5), (0.5 + 0.5 * c1, 0.5 + 0.5 * s1), (0.5 + 0.5 * c0, 0.5 + 0.5 * s0)])
                    self._tri(b, b + 1, b + 2, mat)
                if r1 > 0.002:
                    b2 = len(self.pts)
                    self.pts.extend([(x1, cy, cz), (x1, cy + r1 * c0, cz + r1 * s0), (x1, cy + r1 * c1, cz + r1 * s1)])
                    self.uvs.extend([(0.5, 0.5), (0.5 + 0.5 * c0, 0.5 + 0.5 * s0), (0.5 + 0.5 * c1, 0.5 + 0.5 * s1)])
                    self._tri(b2, b2 + 1, b2 + 2, mat)

    def add_hollow_tube_x(self, x0: float, x1: float, r_in0: float, r_out0: float, r_in1: float, r_out1: float, segs: int, outer_mat: str, inner_mat: str, arc_rad: float = 2.0 * math.pi, start_rad: float = 0.0) -> None:
        for i in range(segs):
            a0 = start_rad + arc_rad * i / segs
            a1 = start_rad + arc_rad * (i + 1) / segs
            c0, s0, c1, s1 = math.cos(a0), math.sin(a0), math.cos(a1), math.sin(a1)
            u0, u1 = i / segs, (i + 1) / segs
            # Outer wall
            self.add_quad((x0, r_out0 * c0, r_out0 * s0), (x1, r_out1 * c0, r_out1 * s0), (x1, r_out1 * c1, r_out1 * s1), (x0, r_out0 * c1, r_out0 * s1), (0.0, u0), (1.0, u0), (1.0, u1), (0.0, u1), outer_mat)
            # Inner wall (reversed winding)
            self.add_quad((x0, r_in0 * c1, r_in0 * s1), (x1, r_in1 * c1, r_in1 * s1), (x1, r_in1 * c0, r_in1 * s0), (x0, r_in0 * c0, r_in0 * s0), (0.0, u1), (1.0, u1), (1.0, u0), (0.0, u0), inner_mat)
            # Front lip
            self.add_quad((x0, r_in0 * c0, r_in0 * s0), (x0, r_out0 * c0, r_out0 * s0), (x0, r_out0 * c1, r_out0 * s1), (x0, r_in0 * c1, r_in0 * s1), (0.0, u0), (1.0, u0), (1.0, u1), (0.0, u1), outer_mat)
            # Rear lip
            self.add_quad((x1, r_out1 * c0, r_out1 * s0), (x1, r_in1 * c0, r_in1 * s0), (x1, r_in1 * c1, r_in1 * s1), (x1, r_out1 * c1, r_out1 * s1), (0.0, u0), (1.0, u0), (1.0, u1), (0.0, u1), outer_mat)

    def add_torus_y(self, cx: float, cy: float, cz: float, major_r: float, minor_r: float, segs: int, tube_segs: int, mat: str) -> None:
        for i in range(segs):
            u0, u1 = i / segs, (i + 1) / segs
            a0, a1 = 2.0 * math.pi * u0, 2.0 * math.pi * u1
            for j in range(tube_segs):
                v0, v1 = j / tube_segs, (j + 1) / tube_segs
                b0, b1 = 2.0 * math.pi * v0, 2.0 * math.pi * v1

                def tp(a, b):
                    rr = major_r + minor_r * math.cos(b)
                    return (cx + rr * math.cos(a), cy + minor_r * math.sin(b), cz + rr * math.sin(a))
                self.add_quad(tp(a0, b0), tp(a1, b0), tp(a1, b1), tp(a0, b1), (u0, v0), (u1, v0), (u1, v1), (u0, v1), mat)

    def add_curved_tube(self, centers: List[Tuple[float, float, float]], radii: List[float], segs: int, mat: str) -> None:
        """Sweep a smooth organic vascular tube along any 3D centerline curve."""
        rings = []
        for idx, p in enumerate(centers):
            prev_p = centers[max(0, idx - 1)]
            next_p = centers[min(len(centers) - 1, idx + 1)]
            tx, ty, tz = next_p[0] - prev_p[0], next_p[1] - prev_p[1], next_p[2] - prev_p[2]
            tl = math.sqrt(tx * tx + ty * ty + tz * tz) + 1e-8
            tx, ty, tz = tx / tl, ty / tl, tz / tl
            # Build orthonormal frame
            up = (0.0, 0.0, 1.0) if abs(tz) < 0.85 else (1.0, 0.0, 0.0)
            nx = ty * up[2] - tz * up[1]
            ny = tz * up[0] - tx * up[2]
            nz = tx * up[1] - ty * up[0]
            nl = math.sqrt(nx * nx + ny * ny + nz * nz) + 1e-8
            nx, ny, nz = nx / nl, ny / nl, nz / nl
            bx, by, bz = ty * nz - tz * ny, tz * nx - tx * nz, tx * ny - ty * nx
            r = radii[idx]
            ring = []
            for s in range(segs):
                a = 2.0 * math.pi * s / segs
                ca, sa = math.cos(a), math.sin(a)
                ring.append((p[0] + r * (ca * nx + sa * bx), p[1] + r * (ca * ny + sa * by), p[2] + r * (ca * nz + sa * bz)))
            rings.append(ring)

        for i in range(len(rings) - 1):
            v0, v1 = i / (len(rings) - 1), (i + 1) / (len(rings) - 1)
            for s in range(segs):
                s2 = (s + 1) % segs
                self.add_quad(rings[i][s], rings[i + 1][s], rings[i + 1][s2], rings[i][s2], (s / segs, v0), (s / segs, v1), ((s + 1) / segs, v1), ((s + 1) / segs, v0), mat)

    def add_twisted_blades_x(self, cx: float, count: int, r_in: float, r_out: float, chord: float, pitch_rad: float, mat: str) -> None:
        """Aerodynamic twisted fan/compressor/turbine rotor blades around X axis."""
        for i in range(count):
            ang = 2.0 * math.pi * i / count
            ca, sa = math.cos(ang), math.sin(ang)
            ta_y, ta_z = -sa, ca
            dx = chord * 0.5 * math.cos(pitch_rad)
            dt = chord * 0.5 * math.sin(pitch_rad)
            p0 = (cx - dx, r_in * ca - dt * ta_y, r_in * sa - dt * ta_z)
            p1 = (cx + dx, r_in * ca + dt * ta_y, r_in * sa + dt * ta_z)
            # Slight aerodynamic tip twist
            dx2 = chord * 0.65 * math.cos(pitch_rad + 0.28)
            dt2 = chord * 0.65 * math.sin(pitch_rad + 0.28)
            p2 = (cx + dx2, r_out * ca + dt2 * ta_y, r_out * sa + dt2 * ta_z)
            p3 = (cx - dx2, r_out * ca - dt2 * ta_y, r_out * sa - dt2 * ta_z)
            # Double-sided thin blade
            self.add_quad(p0, p1, p2, p3, (0, 0), (1, 0), (1, 1), (0, 1), mat)
            self.add_quad(p3, p2, p1, p0, (0, 1), (1, 1), (1, 0), (0, 0), mat)


def make_material(stage, root_path: str, name: str, spec: dict):
    mat_path = f"{root_path}/Materials/{name}"
    mat = UsdShade.Material.Define(stage, mat_path)
    pbr = UsdShade.Shader.Define(stage, f"{mat_path}/PBRShader")
    pbr.CreateIdAttr("UsdPreviewSurface")
    pbr.CreateInput("metallic", Sdf.ValueTypeNames.Float).Set(spec["metallic"])
    pbr.CreateInput("roughness", Sdf.ValueTypeNames.Float).Set(spec["roughness"])
    if "emissive" in spec:
        pbr.CreateInput("emissiveColor", Sdf.ValueTypeNames.Color3f).Set(Gf.Vec3f(*spec["emissive"]))
    if "tex" in spec:
        st = UsdShade.Shader.Define(stage, f"{mat_path}/stReader")
        st.CreateIdAttr("UsdPrimvarReader_float2")
        st.CreateInput("varname", Sdf.ValueTypeNames.Token).Set("st")
        tex = UsdShade.Shader.Define(stage, f"{mat_path}/DiffuseTex")
        tex.CreateIdAttr("UsdUVTexture")
        tex.CreateInput("file", Sdf.ValueTypeNames.Asset).Set(Sdf.AssetPath(f"./{spec['tex']}"))
        tex.CreateInput("wrapS", Sdf.ValueTypeNames.Token).Set("repeat")
        tex.CreateInput("wrapT", Sdf.ValueTypeNames.Token).Set("repeat")
        tex.CreateInput("st", Sdf.ValueTypeNames.Float2).ConnectToSource(st.CreateOutput("result", Sdf.ValueTypeNames.Float2))
        pbr.CreateInput("diffuseColor", Sdf.ValueTypeNames.Color3f).ConnectToSource(tex.CreateOutput("rgb", Sdf.ValueTypeNames.Float3))
    else:
        pbr.CreateInput("diffuseColor", Sdf.ValueTypeNames.Color3f).Set(Gf.Vec3f(*spec["color"]))
    mat.CreateSurfaceOutput().ConnectToSource(pbr.CreateOutput("surface", Sdf.ValueTypeNames.Token))
    return mat


def export_usdz(name: str, mb: MeshBuilder, mat_lib: Dict[str, dict], tex_lib: Dict[str, Path]) -> Tuple[str, int, int]:
    work = ASSETS_SRC / name
    if work.exists():
        shutil.rmtree(work)
    work.mkdir(parents=True, exist_ok=True)
    used_mats = list(mb.mat_groups.keys())
    for m in used_mats:
        tf = mat_lib[m].get("tex")
        if tf:
            shutil.copy2(tex_lib[tf], work / tf)

    usda = work / f"{name}.usda"
    stage = Usd.Stage.CreateNew(str(usda))
    UsdGeom.SetStageUpAxis(stage, UsdGeom.Tokens.y)
    UsdGeom.SetStageMetersPerUnit(stage, 1.0)
    root_xf = UsdGeom.Xform.Define(stage, f"/{name}")
    stage.SetDefaultPrim(root_xf.GetPrim())

    mesh = UsdGeom.Mesh.Define(stage, f"/{name}/Geometry")
    mesh.CreatePointsAttr(Vt.Vec3fArray([Gf.Vec3f(*p) for p in mb.pts]))
    mesh.CreateFaceVertexCountsAttr(Vt.IntArray([3] * len(mb.tris)))
    mesh.CreateFaceVertexIndicesAttr(Vt.IntArray([i for t in mb.tris for i in t]))
    mesh.CreateSubdivisionSchemeAttr("none")
    pv = UsdGeom.PrimvarsAPI(mesh).CreatePrimvar("st", Sdf.ValueTypeNames.TexCoord2fArray, UsdGeom.Tokens.vertex)
    pv.Set(Vt.Vec2fArray([Gf.Vec2f(u, v) for u, v in mb.uvs]))

    usd_mats = {m: make_material(stage, f"/{name}", m, mat_lib[m]) for m in used_mats}
    if len(used_mats) == 1:
        UsdShade.MaterialBindingAPI.Apply(mesh.GetPrim()).Bind(usd_mats[used_mats[0]])
    else:
        UsdShade.MaterialBindingAPI.Apply(mesh.GetPrim())
        for m, fids in mb.mat_groups.items():
            sub = UsdGeom.Subset.Define(stage, f"/{name}/Geometry/sub_{m}")
            sub.CreateElementTypeAttr("face")
            sub.CreateFamilyNameAttr("materialBind")
            sub.CreateIndicesAttr(Vt.IntArray(fids))
            UsdShade.MaterialBindingAPI.Apply(sub.GetPrim()).Bind(usd_mats[m])
    stage.GetRootLayer().Save()

    ANDROID_MODELS_DIR.mkdir(parents=True, exist_ok=True)
    out = ANDROID_MODELS_DIR / f"{name}.usdz"
    prev = Path.cwd()
    try:
        os.chdir(work)
        if not UsdUtils.CreateNewUsdzPackage(Sdf.AssetPath(f"{name}.usda"), str(out)):
            raise RuntimeError(f"Failed USDZ package {name}")
    finally:
        os.chdir(prev)
    return out.name, len(mb.tris), out.stat().st_size


def main() -> int:
    tdir = ASSETS_SRC / "_textures"
    tdir.mkdir(parents=True, exist_ok=True)
    tex_lib = {
        "plinth.png": tdir / "plinth.png",
        "titanium.png": tdir / "titanium.png",
        "nacelle.png": tdir / "nacelle.png",
        "copper_coil.png": tdir / "copper_coil.png",
        "cardiac_red.png": tdir / "cardiac_red.png",
        "cardiac_dark.png": tdir / "cardiac_dark.png",
        "tensor_cyan.png": tdir / "tensor_cyan.png",
        "tensor_violet.png": tdir / "tensor_violet.png",
    }
    gen_plinth_tex(tex_lib["plinth.png"])
    gen_brushed_metal_tex(tex_lib["titanium.png"], (138, 148, 165))
    gen_brushed_metal_tex(tex_lib["nacelle.png"], (215, 224, 236), stripe_col=(30, 128, 225))
    gen_copper_coil_tex(tex_lib["copper_coil.png"])
    gen_cardiac_muscle_tex(tex_lib["cardiac_red.png"], (196, 46, 58), (118, 22, 34))
    gen_cardiac_muscle_tex(tex_lib["cardiac_dark.png"], (148, 38, 68), (58, 92, 198))
    gen_tensor_grid_tex(tex_lib["tensor_cyan.png"], (22, 86, 138), (56, 228, 255))
    gen_tensor_grid_tex(tex_lib["tensor_violet.png"], (72, 36, 132), (188, 118, 255))
    gen_particle_glow_png(ANDROID_TEXTURES_DIR / "particle_glow.png")

    mats = {
        "plinth_top": {"color": (1, 1, 1), "metallic": 0.35, "roughness": 0.30, "tex": "plinth.png"},
        "obsidian": {"color": (0.11, 0.13, 0.18), "metallic": 0.48, "roughness": 0.30},
        "titanium": {"color": (1, 1, 1), "metallic": 0.88, "roughness": 0.25, "tex": "titanium.png"},
        "nacelle": {"color": (1, 1, 1), "metallic": 0.55, "roughness": 0.24, "tex": "nacelle.png"},
        "chrome": {"color": (0.88, 0.92, 0.96), "metallic": 0.96, "roughness": 0.12},
        "copper": {"color": (1, 1, 1), "metallic": 0.88, "roughness": 0.28, "tex": "copper_coil.png"},
        "gold": {"color": (0.94, 0.75, 0.30), "metallic": 0.90, "roughness": 0.22},
        "cyan_glow": {"color": (0.16, 0.90, 1.0), "metallic": 0.1, "roughness": 0.2, "emissive": (0.20, 0.92, 1.0)},
        "plasma_fire": {"color": (1.0, 0.44, 0.08), "metallic": 0.15, "roughness": 0.2, "emissive": (1.0, 0.46, 0.10)},
        "amber_glow": {"color": (1.0, 0.76, 0.18), "metallic": 0.2, "roughness": 0.25, "emissive": (0.85, 0.60, 0.10)},
        "emerald_glow": {"color": (0.18, 0.92, 0.62), "metallic": 0.2, "roughness": 0.25, "emissive": (0.16, 0.78, 0.50)},
        "cardiac_red": {"color": (1, 1, 1), "metallic": 0.08, "roughness": 0.38, "tex": "cardiac_red.png"},
        "cardiac_dark": {"color": (1, 1, 1), "metallic": 0.08, "roughness": 0.40, "tex": "cardiac_dark.png"},
        "aorta_scarlet": {"color": (0.88, 0.16, 0.20), "metallic": 0.08, "roughness": 0.32},
        "vein_blue": {"color": (0.18, 0.42, 0.88), "metallic": 0.10, "roughness": 0.34},
        "valve_ivory": {"color": (0.96, 0.88, 0.64), "metallic": 0.25, "roughness": 0.28, "emissive": (0.45, 0.36, 0.16)},
        "magnet_n": {"color": (0.90, 0.20, 0.24), "metallic": 0.55, "roughness": 0.28},
        "magnet_s": {"color": (0.16, 0.52, 0.96), "metallic": 0.55, "roughness": 0.28},
        "tensor_cyan": {"color": (1, 1, 1), "metallic": 0.35, "roughness": 0.25, "tex": "tensor_cyan.png", "emissive": (0.06, 0.24, 0.34)},
        "tensor_violet": {"color": (1, 1, 1), "metallic": 0.35, "roughness": 0.25, "tex": "tensor_violet.png", "emissive": (0.18, 0.08, 0.32)},
    }

    results = []

    # ---- SHARED STUDIO RIG ----
    m = MeshBuilder()
    m.add_cylinder_y(0, 0.0, 0.06, 0, 0.62, 0.58, 32, "obsidian", "plinth_top")
    m.add_cylinder_y(0, 0.06, 0.075, 0, 0.60, 0.59, 32, "titanium", "plinth_top")
    m.add_torus_y(0, 0.045, 0, 0.615, 0.012, 32, 8, "cyan_glow")
    results.append(export_usdz("holo_plinth", m, mats, tex_lib))

    m = MeshBuilder()
    m.add_torus_y(0, 0, 0, 0.24, 0.012, 28, 8, "cyan_glow")
    m.add_torus_y(0, 0, 0, 0.27, 0.006, 28, 6, "amber_glow")
    results.append(export_usdz("select_halo", m, mats, tex_lib))

    # ---- MODULE 1: HIGH-BYPASS JET TURBOFAN ENGINE (7 PARTS) ----
    # 1. Outer nacelle cowling (cutaway 260-deg aerodynamic shroud so internal mechanics peek out + hides in X-ray!)
    m = MeshBuilder()
    m.add_hollow_tube_x(-0.48, 0.34, 0.285, 0.325, 0.255, 0.295, 24, "nacelle", "obsidian", arc_rad=1.55 * math.pi, start_rad=-0.28 * math.pi)
    m.add_hollow_tube_x(-0.52, -0.47, 0.280, 0.322, 0.285, 0.325, 28, "chrome", "titanium")
    results.append(export_usdz("jet_cowling", m, mats, tex_lib))

    # 2. Front titanium intake fan rotor (14 swept blades + spiral nose spinner)
    m = MeshBuilder()
    m.add_cylinder_x(-0.44, -0.30, 0, 0, 0.025, 0.10, 18, "obsidian")
    m.add_cylinder_x(-0.42, -0.39, 0, 0, 0.04, 0.058, 18, "cyan_glow")
    m.add_cylinder_x(-0.30, -0.22, 0, 0, 0.10, 0.105, 18, "titanium")
    m.add_twisted_blades_x(-0.26, 14, 0.098, 0.272, 0.075, 0.52, "titanium")
    results.append(export_usdz("jet_fan_rotor", m, mats, tex_lib))

    # 3. 4-stage tapered high-pressure axial compressor
    m = MeshBuilder()
    m.add_cylinder_x(-0.18, 0.08, 0, 0, 0.115, 0.088, 20, "titanium")
    for s_idx, sx in enumerate([-0.15, -0.08, -0.01, 0.05]):
        r_out = 0.225 - s_idx * 0.015
        m.add_twisted_blades_x(sx, 14, 0.092, r_out, 0.036, 0.65, "chrome")
    results.append(export_usdz("jet_compressor", m, mats, tex_lib))

    # 4. Annular Inconel combustion chamber with glowing plasma-orange fire core!
    m = MeshBuilder()
    m.add_hollow_tube_x(0.10, 0.26, 0.135, 0.185, 0.135, 0.185, 22, "obsidian", "plasma_fire")
    m.add_hollow_tube_x(0.12, 0.24, 0.105, 0.145, 0.105, 0.145, 20, "plasma_fire", "plasma_fire")
    for i in range(8):
        a = 2.0 * math.pi * i / 8
        m.add_box(0.10, 0.165 * math.cos(a), 0.165 * math.sin(a), 0.05, 0.025, 0.025, "gold")
    results.append(export_usdz("jet_combustor", m, mats, tex_lib))

    # 5. High-pressure copper-gold turbine rotor
    m = MeshBuilder()
    m.add_cylinder_x(0.28, 0.38, 0, 0, 0.095, 0.090, 20, "gold")
    m.add_twisted_blades_x(0.31, 16, 0.092, 0.215, 0.042, -0.58, "copper")
    m.add_twisted_blades_x(0.36, 16, 0.090, 0.225, 0.042, -0.58, "gold")
    results.append(export_usdz("jet_turbine", m, mats, tex_lib))

    # 6. Convergent exhaust nozzle & central plug cone
    m = MeshBuilder()
    m.add_hollow_tube_x(0.40, 0.62, 0.185, 0.235, 0.135, 0.165, 22, "obsidian", "copper")
    m.add_cylinder_x(0.40, 0.68, 0, 0, 0.088, 0.015, 18, "titanium")
    results.append(export_usdz("jet_nozzle", m, mats, tex_lib))

    # 7. Central coaxial titanium drive shaft
    m = MeshBuilder()
    m.add_cylinder_x(-0.34, 0.42, 0, 0, 0.036, 0.036, 16, "chrome")
    m.add_cylinder_x(-0.02, 0.04, 0, 0, 0.052, 0.052, 16, "cyan_glow")
    results.append(export_usdz("jet_shaft", m, mats, tex_lib))

    # ---- MODULE 2: HUMAN CARDIOVASCULAR HEART (6 ORGANIC PARTS) ----
    # 1. Left Ventricle (thick muscular crimson apex)
    m = MeshBuilder()
    m.add_ellipsoid(0.06, -0.08, 0.02, 0.145, 0.20, 0.135, 14, 20, "cardiac_red", taper_y=0.30)
    results.append(export_usdz("heart_left_ventricle", m, mats, tex_lib))

    # 2. Right Ventricle (anterior burgundy-violet muscular chamber)
    m = MeshBuilder()
    m.add_ellipsoid(-0.075, -0.06, 0.055, 0.125, 0.175, 0.115, 14, 20, "cardiac_dark", taper_y=0.25)
    results.append(export_usdz("heart_right_ventricle", m, mats, tex_lib))

    # 3. Left & Right Atria
    m = MeshBuilder()
    m.add_ellipsoid(0.085, 0.10, -0.02, 0.105, 0.095, 0.095, 12, 18, "cardiac_red")
    m.add_ellipsoid(-0.085, 0.095, 0.015, 0.105, 0.095, 0.095, 12, 18, "cardiac_dark")
    results.append(export_usdz("heart_atria", m, mats, tex_lib))

    # 4. Curved Aortic Arch + 3 Carotid/Subclavian arterial branches!
    m = MeshBuilder()
    arch_pts = [
        (0.02, 0.06, 0.01), (0.04, 0.18, 0.01), (0.01, 0.28, 0.0),
        (-0.06, 0.30, -0.03), (-0.11, 0.22, -0.06), (-0.10, 0.06, -0.08),
    ]
    m.add_curved_tube(arch_pts, [0.046, 0.046, 0.044, 0.042, 0.040, 0.038], 14, "aorta_scarlet")
    # 3 superior arterial branches rising from top of arch
    for bx in (-0.055, -0.005, 0.042):
        m.add_cylinder_y(bx, 0.28, 0.39, -0.01, 0.017, 0.014, 10, "aorta_scarlet")
    results.append(export_usdz("heart_aorta", m, mats, tex_lib))

    # 5. Branching Pulmonary Artery & Superior Vena Cava (royal sapphire blue!)
    m = MeshBuilder()
    pulm_l = [(-0.02, 0.04, 0.07), (0.01, 0.15, 0.06), (0.09, 0.20, 0.03), (0.18, 0.19, 0.0)]
    pulm_r = [(0.01, 0.15, 0.06), (-0.07, 0.18, 0.05), (-0.16, 0.17, 0.03)]
    m.add_curved_tube(pulm_l, [0.040, 0.038, 0.033, 0.028], 12, "vein_blue")
    m.add_curved_tube(pulm_r, [0.036, 0.032, 0.028], 12, "vein_blue")
    # Superior Vena Cava entering Right Atrium
    m.add_cylinder_y(-0.13, 0.12, 0.34, 0.02, 0.036, 0.034, 12, "vein_blue")
    results.append(export_usdz("heart_pulmonary", m, mats, tex_lib))

    # 6. Internal Golden Mitral & Aortic Valve Annulus Rings
    m = MeshBuilder()
    m.add_torus_y(0.05, 0.03, 0.01, 0.055, 0.014, 18, 8, "valve_ivory")
    m.add_torus_y(-0.04, 0.04, 0.03, 0.048, 0.013, 18, 8, "gold")
    m.add_cylinder_y(0.05, -0.02, 0.03, 0.01, 0.038, 0.012, 12, "valve_ivory")
    results.append(export_usdz("heart_valves", m, mats, tex_lib))

    # ---- MODULE 3: BRUSHLESS 3-PHASE EV ELECTRIC MOTOR (5 PARTS) ----
    # 1. Finned aluminum stator housing (X-ray cutaway shell)
    m = MeshBuilder()
    m.add_hollow_tube_x(-0.28, 0.28, 0.245, 0.285, 0.245, 0.285, 24, "obsidian", "titanium", arc_rad=1.55 * math.pi, start_rad=-0.28 * math.pi)
    for i in range(14):
        a = -0.25 * math.pi + 1.50 * math.pi * i / 13
        m.add_box(0.0, 0.305 * math.cos(a), 0.305 * math.sin(a), 0.50, 0.024, 0.024, "titanium")
    results.append(export_usdz("motor_housing", m, mats, tex_lib))

    # 2. 12 Radial Brushed-Copper Electromagnetic Stator Windings
    m = MeshBuilder()
    m.add_hollow_tube_x(-0.22, 0.22, 0.205, 0.238, 0.205, 0.238, 24, "titanium", "obsidian")
    for i in range(12):
        a = 2.0 * math.pi * i / 12
        cy, cz = 0.175 * math.cos(a), 0.175 * math.sin(a)
        m.add_cylinder_x(-0.24, 0.24, cy, cz, 0.036, 0.036, 12, "copper")
    results.append(export_usdz("motor_windings", m, mats, tex_lib))

    # 3. Permanent-Magnet Rotor Core with alternating North (Red) & South (Blue) poles!
    m = MeshBuilder()
    m.add_cylinder_x(-0.22, 0.22, 0, 0, 0.115, 0.115, 20, "titanium")
    for i in range(8):
        a = 2.0 * math.pi * i / 8
        mat_p = "magnet_n" if i % 2 == 0 else "magnet_s"
        m.add_box(0.0, 0.125 * math.cos(a), 0.125 * math.sin(a), 0.42, 0.048, 0.048, mat_p)
    results.append(export_usdz("motor_rotor", m, mats, tex_lib))

    # 4. Chrome Drive Shaft + Dual Ceramic Ball Bearings
    m = MeshBuilder()
    m.add_cylinder_x(-0.46, 0.42, 0, 0, 0.038, 0.038, 16, "chrome")
    m.add_hollow_tube_x(-0.32, -0.26, 0.042, 0.095, 0.042, 0.095, 18, "gold", "chrome")
    m.add_hollow_tube_x(0.26, 0.32, 0.042, 0.095, 0.042, 0.095, 18, "gold", "chrome")
    results.append(export_usdz("motor_shaft", m, mats, tex_lib))

    # 5. Rear Encoder End-Bell & Hall-Effect Sensor Bus
    m = MeshBuilder()
    m.add_hollow_tube_x(0.28, 0.36, 0.098, 0.282, 0.098, 0.240, 24, "titanium", "obsidian")
    m.add_hollow_tube_x(0.35, 0.38, 0.110, 0.165, 0.110, 0.165, 20, "cyan_glow", "cyan_glow")
    results.append(export_usdz("motor_endbell", m, mats, tex_lib))

    # ---- MODULE 4: FRONTIER TRANSFORMER NEURAL NETWORK (5 PARTS) ----
    # 1. Token & Positional Embedding Matrix Slab
    m = MeshBuilder()
    m.add_box(0, -0.26, 0, 0.72, 0.075, 0.52, "obsidian", "tensor_cyan")
    for x in (-0.24, -0.08, 0.08, 0.24):
        m.add_box(x, -0.21, 0, 0.10, 0.03, 0.42, "cyan_glow")
    results.append(export_usdz("ai_embeddings", m, mats, tex_lib))

    # 2. Multi-Head Self-Attention Q (Cyan), K (Amber), V (Emerald) Tensor Core
    m = MeshBuilder()
    m.add_box(-0.22, -0.05, 0, 0.18, 0.18, 0.40, "tensor_cyan", "cyan_glow")
    m.add_box(0.0, -0.05, 0, 0.18, 0.18, 0.40, "amber_glow", "amber_glow")
    m.add_box(0.22, -0.05, 0, 0.18, 0.18, 0.40, "emerald_glow", "emerald_glow")
    # Glowing attention bridge rails connecting Q-K-V heads
    m.add_box(0.0, 0.06, -0.14, 0.56, 0.022, 0.022, "cyan_glow")
    m.add_box(0.0, 0.06, 0.14, 0.56, 0.022, 0.022, "amber_glow")
    results.append(export_usdz("ai_attention_qkv", m, mats, tex_lib))

    # 3. SwiGLU Feed-Forward MLP Expansion Core
    m = MeshBuilder()
    m.add_box(0, 0.16, 0, 0.68, 0.13, 0.46, "tensor_violet", "tensor_violet")
    for z in (-0.14, 0.0, 0.14):
        m.add_box(0, 0.16, z, 0.72, 0.035, 0.04, "gold")
    results.append(export_usdz("ai_ffn_mlp", m, mats, tex_lib))

    # 4. Residual Skip-Connection & RMSNorm Golden Arch Gates
    m = MeshBuilder()
    m.add_box(-0.42, 0.02, 0, 0.045, 0.58, 0.08, "gold")
    m.add_box(0.42, 0.02, 0, 0.045, 0.58, 0.08, "gold")
    m.add_box(0.0, 0.06, 0, 0.88, 0.026, 0.06, "gold")
    m.add_box(0.0, 0.28, 0, 0.88, 0.026, 0.06, "gold")
    results.append(export_usdz("ai_layernorm", m, mats, tex_lib))

    # 5. Output Logits & Softmax Probability Bars Spire
    m = MeshBuilder()
    m.add_box(0, 0.34, 0, 0.60, 0.04, 0.34, "obsidian", "titanium")
    heights = [0.07, 0.14, 0.28, 0.11, 0.06]
    cols = ["tensor_cyan", "emerald_glow", "amber_glow", "tensor_cyan", "tensor_violet"]
    for i, (h, col) in enumerate(zip(heights, cols)):
        x = -0.22 + i * 0.11
        m.add_box(x, 0.36 + h * 0.5, 0, 0.075, h, 0.14, col)
    results.append(export_usdz("ai_logits_head", m, mats, tex_lib))

    total_tris = sum(r[1] for r in results)
    total_kb = sum(r[2] for r in results) / 1024.0
    print(f"Exported {len(results)} museum-grade PBR .usdz models ({total_tris:,} total tris, {total_kb:.1f} KB total):")
    for fname, tris, sz in results:
        print(f"  - {fname:28s} {tris:4d} tris  {sz/1024:5.1f} KB")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
