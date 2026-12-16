#!/usr/bin/env python3
"""
Convert ElectricalAge 1.7.10 Wavefront OBJ/MTL/PNG assets into Forge 1.20.1 `forge:obj` assets.

Handles:
- Stripping Blender helper objects (`Minecraft_*`) and optional excluded parts (e.g. `lightAlphaNoDepth`).
- Re-indexing vertices/UVs/normals cleanly after filtering.
- Transforming coordinates from ELN 1.7.10 space to Minecraft 1.20.1 block space [0..1]:
  - `center`: shifts (-0.5..0.5) by (+0.5, +0.5, +0.5)
  - `floor`: rotates +90 deg around Z ((x, y, z) -> (-y, x, z)) so +X faces +Y (up), then shifts (+0.5, 0, +0.5)
- Optional per-part Y-axis rotation around an origin (e.g., switch lever open/closed states).
- Rewriting `.mtl` `map_Kd` references to `eln:block/<texture_name>` (lowercase) and copying/renaming PNGs.
- Generating Forge 1.20.1 model wrapper `.json` (`"loader": "forge:obj"`, `"flip_v": true`).
"""

from __future__ import annotations

import argparse
import json
import math
import pathlib
import re
import shutil
from dataclasses import dataclass, field


def to_snake_case(name: str) -> str:
    s = re.sub(r"[^a-zA-Z0-9]+", "_", name)
    s = re.sub(r"([a-z0-9])([A-Z])", r"\1_\2", s)
    return s.strip("_").lower()


@dataclass
class ObjFace:
    part: str
    material: str
    tokens: list[str]


@dataclass
class ObjData:
    vertices: list[tuple[float, float, float]] = field(default_factory=list)
    uvs: list[tuple[float, float]] = field(default_factory=list)
    normals: list[tuple[float, float, float]] = field(default_factory=list)
    faces: list[ObjFace] = field(default_factory=list)


def parse_obj(path: pathlib.Path) -> ObjData:
    data = ObjData()
    cur_part = "default"
    cur_mtl = "default"

    for raw in path.read_text(encoding="utf-8", errors="ignore").splitlines():
        line = raw.strip()
        if not line or line.startswith("#"):
            continue
        if line.startswith("o ") or line.startswith("g "):
            cur_part = line.split(None, 1)[1].strip()
        elif line.startswith("usemtl "):
            cur_mtl = line.split(None, 1)[1].strip()
        elif line.startswith("v "):
            parts = line.split()
            data.vertices.append((float(parts[1]), float(parts[2]), float(parts[3])))
        elif line.startswith("vt "):
            parts = line.split()
            data.uvs.append((float(parts[1]), float(parts[2])))
        elif line.startswith("vn "):
            parts = line.split()
            data.normals.append((float(parts[1]), float(parts[2]), float(parts[3])))
        elif line.startswith("f "):
            data.faces.append(ObjFace(cur_part, cur_mtl, line.split()[1:]))
    return data


def rotate_y_around(
    v: tuple[float, float, float],
    origin: tuple[float, float, float],
    deg: float,
) -> tuple[float, float, float]:
    rad = math.radians(deg)
    c, s = math.cos(rad), math.sin(rad)
    dx, dy, dz = v[0] - origin[0], v[1] - origin[1], v[2] - origin[2]
    rx = dx * c + dz * s
    rz = -dx * s + dz * c
    return (origin[0] + rx, origin[1] + dy, origin[2] + rz)


def rotate_y_normal(n: tuple[float, float, float], deg: float) -> tuple[float, float, float]:
    rad = math.radians(deg)
    c, s = math.cos(rad), math.sin(rad)
    return (n[0] * c + n[2] * s, n[1], -n[0] * s + n[2] * c)


def transform_point(v: tuple[float, float, float], mode: str) -> tuple[float, float, float]:
    x, y, z = v
    if mode == "center":
        return (x + 0.5, y + 0.5, z + 0.5)
    if mode == "floor":
        # Rotate +90 deg around Z: +X (1.7.10 outward) -> +Y (1.20.1 up)
        return (-y + 0.5, x, z + 0.5)
    return v


def transform_normal(n: tuple[float, float, float], mode: str) -> tuple[float, float, float]:
    nx, ny, nz = n
    if mode == "floor":
        return (-ny, nx, nz)
    return n


def convert_obj(
    src_obj: pathlib.Path,
    dst_obj: pathlib.Path,
    mtl_filename: str,
    mode: str,
    exclude_prefixes: tuple[str, ...] = ("Minecraft_",),
    exclude_parts: set[str] | None = None,
    part_rot_y: dict[str, tuple[tuple[float, float, float], float]] | None = None,
) -> set[str]:
    exclude_parts = exclude_parts or set()
    part_rot_y = part_rot_y or {}
    parsed = parse_obj(src_obj)

    kept_faces = [
        f
        for f in parsed.faces
        if len(f.tokens) >= 3
        and not any(f.part.startswith(p) for p in exclude_prefixes)
        and f.part not in exclude_parts
    ]

    # Collect vertex indices per part for per-part rotation (shared indices are duplicated if needed)
    out_v: list[tuple[float, float, float]] = []
    out_vt: list[tuple[float, float]] = []
    out_vn: list[tuple[float, float, float]] = []

    v_map: dict[tuple[str, int], int] = {}
    vt_map: dict[int, int] = {}
    vn_map: dict[tuple[str, int], int] = {}
    used_materials: set[str] = set()

    lines = [
        f"# Ported from {src_obj.name} for Forge 1.20.1",
        f"mtllib {mtl_filename}",
    ]

    cur_part = None
    cur_mtl = None
    has_any_vt = any(
        len(tok.split("/")) > 1 and tok.split("/")[1]
        for face in kept_faces
        for tok in face.tokens
    )
    fallback_vti = None

    for face in kept_faces:
        if face.part != cur_part:
            cur_part = face.part
            lines.append(f"o {cur_part}")
            cur_mtl = None
        if face.material != cur_mtl:
            cur_mtl = face.material
            lines.append(f"usemtl {cur_mtl}")
            used_materials.add(cur_mtl)

        rot = part_rot_y.get(face.part)
        new_tokens = []
        for tok in face.tokens:
            segs = tok.split("/")
            vi = int(segs[0])
            vti = int(segs[1]) if len(segs) > 1 and segs[1] else None
            vni = int(segs[2]) if len(segs) > 2 and segs[2] else None

            vkey = (face.part if rot else "", vi)
            if vkey not in v_map:
                pt = parsed.vertices[vi - 1]
                if rot:
                    pt = rotate_y_around(pt, rot[0], rot[1])
                pt = transform_point(pt, mode)
                out_v.append(pt)
                v_map[vkey] = len(out_v)
            new_vi = v_map[vkey]

            new_vti = ""
            if vti is not None:
                if vti not in vt_map:
                    out_vt.append(parsed.uvs[vti - 1])
                    vt_map[vti] = len(out_vt)
                new_vti = str(vt_map[vti])
            elif has_any_vt:
                if fallback_vti is None:
                    out_vt.append((0.0, 0.0))
                    fallback_vti = str(len(out_vt))
                new_vti = fallback_vti

            new_vni = ""
            if vni is not None:
                nkey = (face.part if rot else "", vni)
                if nkey not in vn_map:
                    nm = parsed.normals[vni - 1]
                    if rot:
                        nm = rotate_y_normal(nm, rot[1])
                    nm = transform_normal(nm, mode)
                    out_vn.append(nm)
                    vn_map[nkey] = len(out_vn)
                new_vni = str(vn_map[nkey])

            if new_vti and new_vni:
                new_tokens.append(f"{new_vi}/{new_vti}/{new_vni}")
            elif new_vti:
                new_tokens.append(f"{new_vi}/{new_vti}")
            elif new_vni:
                new_tokens.append(f"{new_vi}//{new_vni}")
            else:
                new_tokens.append(str(new_vi))

        if len(new_tokens) <= 4:
            lines.append("f " + " ".join(new_tokens))
        else:
            # Fan-triangulate ngons (>4 vertices) for Forge OBJ loader compatibility
            for i in range(1, len(new_tokens) - 1):
                lines.append(f"f {new_tokens[0]} {new_tokens[i]} {new_tokens[i + 1]}")

    header = lines[:2]
    body = lines[2:]
    v_lines = [f"v {x:.6f} {y:.6f} {z:.6f}" for x, y, z in out_v]
    vt_lines = [f"vt {u:.6f} {v:.6f}" for u, v in out_vt]
    vn_lines = [f"vn {nx:.6f} {ny:.6f} {nz:.6f}" for nx, ny, nz in out_vn]

    dst_obj.parent.mkdir(parents=True, exist_ok=True)
    dst_obj.write_text("\n".join(header + v_lines + vt_lines + vn_lines + body) + "\n", encoding="utf-8")
    return used_materials


def convert_mtl(
    src_mtl: pathlib.Path,
    dst_mtl: pathlib.Path,
    used_materials: set[str],
    texture_prefix: str,
    src_dir: pathlib.Path,
    dst_tex_dir: pathlib.Path,
    mod_id: str = "eln",
) -> list[str]:
    out_lines = [f"# Ported from {src_mtl.name} for Forge 1.20.1", ""]
    blocks: list[tuple[str, list[str]]] = []
    cur_name = None
    cur_lines: list[str] = []

    for raw in src_mtl.read_text(encoding="utf-8", errors="ignore").splitlines():
        line = raw.strip()
        if not line or line.startswith("#"):
            continue
        if line.startswith("newmtl "):
            if cur_name is not None:
                blocks.append((cur_name, cur_lines))
            cur_name = line.split(None, 1)[1].strip()
            cur_lines = [line]
        elif cur_name is not None:
            cur_lines.append(line)
    if cur_name is not None:
        blocks.append((cur_name, cur_lines))

    copied_textures: list[str] = []
    for name, block in blocks:
        if used_materials and name not in used_materials:
            continue
        for line in block:
            if line.startswith("map_Kd "):
                tex_file = line.split(None, 1)[1].strip()
                tex_name = pathlib.Path(tex_file.replace("\\", "/")).name
                tex_stem = pathlib.Path(tex_name).stem
                snake_tex = f"{texture_prefix}_{to_snake_case(tex_stem)}" if texture_prefix else to_snake_case(tex_stem)
                src_tex = src_dir / tex_name
                if src_tex.exists():
                    dst_tex_dir.mkdir(parents=True, exist_ok=True)
                    shutil.copy2(src_tex, dst_tex_dir / f"{snake_tex}.png")
                    copied_textures.append(f"{mod_id}:block/{snake_tex}")
                out_lines.append(f"map_Kd {mod_id}:block/{snake_tex}")
            elif line.startswith("Ka "):
                # Ensure ambient is not pure black if Forge uses it
                out_lines.append("Ka 1.000000 1.000000 1.000000")
            else:
                out_lines.append(line)
        out_lines.append("")

    dst_mtl.parent.mkdir(parents=True, exist_ok=True)
    dst_mtl.write_text("\n".join(out_lines), encoding="utf-8")
    return copied_textures


def write_wrapper_json(
    dst_json: pathlib.Path,
    obj_rel_path: str,
    particle_tex: str,
    visibility: dict[str, bool] | None = None,
    mod_id: str = "eln",
) -> None:
    payload: dict[str, object] = {
        "parent": "minecraft:block/block",
        "loader": "forge:obj",
        "model": f"{mod_id}:{obj_rel_path}",
        "flip_v": True,
        "emissive_ambient": False,
        "textures": {
            "particle": particle_tex,
        },
    }
    if visibility:
        payload["visibility"] = visibility
    dst_json.parent.mkdir(parents=True, exist_ok=True)
    dst_json.write_text(json.dumps(payload, indent=2) + "\n", encoding="utf-8")


def main() -> None:
    parser = argparse.ArgumentParser(description="Port 1.7.10 OBJ/MTL/PNG model to Forge 1.20.1")
    parser.add_argument("--src-dir", required=True, type=pathlib.Path)
    parser.add_argument("--obj-name", required=True)
    parser.add_argument("--out-name", required=True)
    parser.add_argument("--mode", choices=["center", "floor", "raw"], default="center")
    parser.add_argument("--texture-prefix", default="")
    parser.add_argument("--exclude-part", action="append", default=[])
    parser.add_argument("--assets-root", type=pathlib.Path, default=pathlib.Path("src/main/resources/assets/eln"))
    args = parser.parse_args()

    src_obj = args.src_dir / f"{args.obj_name}.obj"
    src_mtl = args.src_dir / f"{args.obj_name}.mtl"
    dst_block_dir = args.assets_root / "models" / "block"
    dst_tex_dir = args.assets_root / "textures" / "block"

    dst_obj = dst_block_dir / f"{args.out_name}.obj"
    dst_mtl = dst_block_dir / f"{args.out_name}.mtl"
    dst_json = dst_block_dir / f"{args.out_name}.json"

    used = convert_obj(
        src_obj,
        dst_obj,
        f"{args.out_name}.mtl",
        args.mode,
        exclude_parts=set(args.exclude_part),
    )
    textures = convert_mtl(
        src_mtl,
        dst_mtl,
        used,
        args.texture_prefix,
        args.src_dir,
        dst_tex_dir,
    )
    particle = textures[0] if textures else f"eln:block/{args.out_name}"
    write_wrapper_json(dst_json, f"models/block/{args.out_name}.obj", particle)
    print(f"Ported {src_obj.name} -> {dst_json}")


if __name__ == "__main__":
    main()
