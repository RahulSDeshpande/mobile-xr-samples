#!/usr/bin/env python3
"""Generates Sprig's plants: glTF models for the room and portraits for the shelf.

    python3 -m pip install numpy pillow
    python3 sprig/tools/generate_plants.py

Outputs
    src/main/assets/plants/<species>.glb          real-world size, standing on y = 0
    src/main/res/drawable-nodpi/plant_<species>.webp

Each model has two nodes. "pot" stays as it is; "foliage" has its origin at the soil, so the app can
scale it to make the plant grow. Colours are per vertex, so there are no textures.
"""

import json
import struct
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
RNG = np.random.default_rng(7)


def rgb(hex_value):
    """sRGB hex to linear, which is what glTF vertex colours are in."""
    c = np.array([int(hex_value[i : i + 2], 16) for i in (1, 3, 5)]) / 255
    return np.where(c <= 0.04045, c / 12.92, ((c + 0.055) / 1.055) ** 2.4)


def mix(a, b, t):
    return a + (b - a) * np.clip(t, 0, 1)[..., None]


# --- meshes: (positions, normals, colours, faces) ----------------------------------------------


def grid_mesh(points, colours, closed=False):
    """Skins a rows x columns grid of points. closed joins the last column to the first."""
    rows, cols = points.shape[:2]
    du = np.gradient(points, axis=1)
    if closed:
        du = (np.roll(points, -1, 1) - np.roll(points, 1, 1)) / 2
    dv = np.gradient(points, axis=0)
    normals = np.cross(du, dv)
    length = np.linalg.norm(normals, axis=-1, keepdims=True)
    normals = np.where(length > 1e-12, normals / np.maximum(length, 1e-12), [0, 1, 0])
    faces = []
    for r in range(rows - 1):
        for c in range(cols if closed else cols - 1):
            a, b = r * cols + c, r * cols + (c + 1) % cols
            faces += [[a, b, a + cols], [b, b + cols, a + cols]]
    return (
        points.reshape(-1, 3), normals.reshape(-1, 3),
        np.broadcast_to(colours, points.shape).reshape(-1, 3), np.array(faces),
    )


def lathe(profile, colours, sides=40, ribs=0, rib_depth=0.0):
    """Turns a list of (radius, height) around the vertical axis."""
    profile = np.array(profile, float)
    angle = np.arange(sides) / sides * 2 * np.pi
    radius = profile[:, :1] * (1 + rib_depth * np.cos(angle * ribs))
    points = np.stack(
        [radius * np.sin(angle), np.repeat(profile[:, 1:], sides, 1), radius * np.cos(angle)], -1
    )
    colours = np.array(colours, float)
    if colours.ndim == 1:
        colours = np.repeat(colours[None], len(profile), 0)
    shade = 1 - 0.28 * (0.5 - 0.5 * np.cos(angle * ribs)) if ribs else np.ones(sides)
    return grid_mesh(points, colours[:, None] * shade[None, :, None], closed=True)


def tube(path, radii, colour, sides=10):
    path, radii = np.array(path, float), np.broadcast_to(radii, len(path))
    tangent = np.gradient(path, axis=0)
    tangent /= np.linalg.norm(tangent, axis=1, keepdims=True)
    side = np.cross(tangent, [0.31, 0.12, 0.94])
    side /= np.linalg.norm(side, axis=1, keepdims=True)
    up = np.cross(side, tangent)
    angle = np.arange(sides) / sides * 2 * np.pi
    ring = side[:, None] * np.cos(angle)[:, None] + up[:, None] * np.sin(angle)[:, None]
    return grid_mesh(path[:, None] + ring * radii[:, None, None], colour, closed=True)


def leaf(base, heading, length, width, rise, droop, outline, paint, curl=0.0, twist=0.0):
    """A blade that leaves `base` at angle `rise`, bends down by `droop`, and is painted by `paint`.

    outline(v) is the half width from 0 to 1 along the leaf; paint(v, u) its colour.
    """
    v = np.linspace(0, 1, 22)
    u = np.linspace(-1, 1, 11)
    pitch = rise - droop * v**1.4
    step = length / (len(v) - 1)
    out = np.concatenate([[0], np.cumsum(np.cos(pitch[:-1]) * step)])
    up = np.concatenate([[0], np.cumsum(np.sin(pitch[:-1]) * step)])
    forward = np.array([np.sin(heading), 0, np.cos(heading)])
    across = np.array([np.cos(heading), 0, -np.sin(heading)])
    spine = np.array(base) + out[:, None] * forward + up[:, None] * np.array([0, 1, 0])
    lift = -np.sin(pitch)[:, None] * forward + np.cos(pitch)[:, None] * np.array([0, 1, 0])
    half = width / 2 * outline(v)
    turn = twist * v
    axis = np.cos(turn)[:, None] * across + np.sin(turn)[:, None] * lift
    normal = -np.sin(turn)[:, None] * across + np.cos(turn)[:, None] * lift
    points = (
        spine[:, None]
        + (half[:, None] * u)[..., None] * axis[:, None]
        + (curl * half[:, None] * u**2)[..., None] * normal[:, None]
    )
    vv, uu = np.meshgrid(v, u, indexing="ij")
    return grid_mesh(points, paint(vv, uu))


def join(meshes):
    positions, normals, colours, faces, offset = [], [], [], [], 0
    for p, n, c, f in meshes:
        positions.append(p), normals.append(n), colours.append(c), faces.append(f + offset)
        offset += len(p)
    return tuple(np.concatenate(x) for x in (positions, normals, colours, faces))


# --- pots --------------------------------------------------------------------------------------

SOIL = rgb("#3a2a20")


def pot(radius, height, glaze, rim, feet=False):
    """Returns the meshes and the height of the soil."""
    profile = [(0, 0), (radius * 0.70, 0), (radius * 0.74, height * 0.03), (radius * 0.95, height * 0.80),
               (radius * 0.955, height * 0.82), (radius * 1.04, height * 0.83), (radius * 1.05, height * 0.98),
               (radius * 1.02, height), (radius * 0.93, height), (radius * 0.90, height * 0.96), (radius * 0.88, height * 0.88)]
    colours = [glaze] * 5 + [rim] * 6
    soil = lathe([(radius * 0.89, height * 0.89), (radius * 0.5, height * 0.905), (0, height * 0.91)], SOIL, 32)
    return [lathe(profile, colours, 48), soil], height * 0.9


# --- plants ------------------------------------------------------------------------------------


def snake_plant():
    dark, light, edge = rgb("#1f4a35"), rgb("#5f8f63"), rgb("#d9c96a")
    blades = []
    for i in range(13):
        wave = RNG.uniform(0, 9)

        def paint(v, u, wave=wave):
            bands = 0.5 + 0.5 * np.sin(v * 46 + wave + 1.6 * np.sin(u * 2.4 + v * 9))
            return mix(mix(dark, light, bands**1.6 * 0.85), edge, np.clip((np.abs(u) - 0.74) * 9, 0, 1))

        ring = i / 13
        blades.append(leaf(
            base=(0.055 * np.sin(i * 2.4) * ring**0.5, 0, 0.055 * np.cos(i * 2.4) * ring**0.5),
            heading=i * 2.4 + RNG.uniform(-0.2, 0.2), length=RNG.uniform(0.42, 0.74) * (1.12 - 0.35 * ring),
            width=0.062, rise=np.radians(89 - 17 * ring), droop=np.radians(RNG.uniform(-4, 7)),
            outline=lambda v: np.clip(0.62 + 0.9 * v, 0, 1) * np.clip((1 - v) * 5, 0, 1) ** 0.7,
            paint=paint, curl=0.55, twist=RNG.uniform(-0.9, 0.9),
        ))
    return pot(0.135, 0.23, rgb("#e9e3d8"), rgb("#f4f0e8")), blades


def cactus():
    body, tip = rgb("#2f6b45"), rgb("#7fae66")

    def column(radius, height, ribs=12):
        t = np.linspace(0, 1, 26)
        r = radius * np.sqrt(np.clip(1 - np.clip((t - 0.72) / 0.28, 0, 1) ** 2, 0, 1)) * (0.86 + 0.14 * np.sin(np.pi * np.clip(t * 1.3, 0, 1)))
        return lathe(np.stack([r, t * height], 1), mix(body, tip, t**3), 72, ribs, 0.10)

    def moved(mesh, offset):
        return (mesh[0] + np.array(offset), *mesh[1:])

    parts = [column(0.040, 0.215)]
    for side, y, h in ((1, 0.085, 0.085), (-1, 0.060, 0.105)):
        bend = [(side * 0.030, y, 0), (side * 0.050, y, 0), (side * 0.064, y + 0.006, 0), (side * 0.071, y + 0.020, 0), (side * 0.072, y + 0.034, 0)]
        parts += [tube(bend, 0.0175, body, 14), moved(column(0.0215, h, 9), (side * 0.072, y + 0.016, 0))]
    petal_in, petal_out = rgb("#f7c948"), rgb("#e8557f")
    for ring, (count, rise, size) in enumerate(((9, 18, 0.036), (8, 48, 0.030), (6, 72, 0.022))):
        for i in range(count):
            parts.append(leaf((0, 0.212, 0), i / count * 2 * np.pi + ring * 0.35, size, 0.016, np.radians(rise), np.radians(-20),
                              lambda v: np.sin(np.pi * np.clip(v * 0.86 + 0.14, 0, 1)) ** 0.7,
                              lambda v, u: mix(petal_in, petal_out, v * 1.7), curl=0.3))
    return pot(0.062, 0.085, rgb("#c4643c"), rgb("#d27a50")), parts


def monstera():
    dark, light, vein, stem = rgb("#1d5a34"), rgb("#3f8a4a"), rgb("#8fbf7a"), rgb("#4d7f43")
    parts = []

    def outline(v):  # heart, with the cuts monstera leaves are known for
        heart = np.sin(np.pi * np.clip(v * 0.90 + 0.10, 0, 1)) ** 0.62
        cuts = 1 - 0.34 * np.clip(np.sin(v * 36 - 1.2), 0, 1) ** 3 * np.clip((v - 0.16) * 6, 0, 1) * np.clip((0.9 - v) * 8, 0, 1)
        return heart * cuts

    def paint(v, u):
        ribs = np.clip(1 - np.abs(u) * 16, 0, 1) + 0.35 * np.clip(np.sin((v - np.abs(u) * 0.22) * 36) - 0.82, 0, 1) * 4
        return mix(mix(dark, light, 0.35 + 0.4 * v + 0.25 * np.abs(u)), vein, ribs * 0.75)

    for i in range(10):
        level = i / 9
        heading = i * 2.399 + 0.4
        reach, top = 0.10 + 0.20 * (1 - level) + 0.03 * np.sin(i * 5), 0.30 + 0.52 * level
        t = np.linspace(0, 1, 14)
        path = np.stack([np.sin(heading) * reach * t**1.5, top * np.sin(t * np.pi / 2), np.cos(heading) * reach * t**1.5], 1)
        parts.append(tube(path, np.linspace(0.0075, 0.0045, 14), stem))
        size = 0.30 - 0.09 * level
        parts.append(leaf(path[-1], heading, size, size * 0.86, np.radians(22 + 22 * level), np.radians(74), outline, paint, curl=0.20))
    return pot(0.155, 0.27, rgb("#39444f"), rgb("#4a5763")), parts


def echeveria():
    core, outer, tip = rgb("#a9d3b4"), rgb("#6fa596"), rgb("#d9738a")
    parts = []
    for i in range(46):
        age = i / 45
        size = 0.018 + 0.052 * age**0.9
        parts.append(leaf(
            (0.004 * np.sin(i * 2.399), 0.016 * (1 - age) + 0.004, 0.004 * np.cos(i * 2.399)), i * 2.399, size, size * 0.60,
            np.radians(80 - 66 * age**0.8), np.radians(-34 * age),
            lambda v: np.clip(0.42 + 0.95 * v, 0, 1) * np.clip((1 - v) * 4.2, 0, 1) ** 0.55,
            lambda v, u, age=age: mix(mix(core, outer, np.full_like(v, age)), tip, np.clip((v - 0.80) * 4.5 + (np.abs(u) - 0.8) * 1.2, 0, 0.9)),
            curl=0.45,
        ))
    return pot(0.058, 0.062, rgb("#f2efe9"), rgb("#ffffff")), parts


SPECIES = {"snake_plant": snake_plant, "cactus": cactus, "monstera": monstera, "echeveria": echeveria}


# --- glTF --------------------------------------------------------------------------------------


def save_glb(path, pot_mesh, foliage_mesh, soil):
    blob, views, accessors = bytearray(), [], []

    def add(array, component, kind, target, bounds=False):
        while len(blob) % 4:
            blob.append(0)
        views.append({"buffer": 0, "byteOffset": len(blob), "byteLength": array.nbytes, "target": target})
        blob.extend(array.tobytes())
        accessor = {"bufferView": len(views) - 1, "componentType": component, "type": kind,
                    "count": array.size if kind == "SCALAR" else len(array)}
        if bounds:
            accessor |= {"min": array.min(0).tolist(), "max": array.max(0).tolist()}
        accessors.append(accessor)
        return len(accessors) - 1

    def mesh(name, data, material):
        p, n, c, f = data
        return {"name": name, "primitives": [{
            "attributes": {
                "POSITION": add(p.astype("<f4"), 5126, "VEC3", 34962, True),
                "NORMAL": add(n.astype("<f4"), 5126, "VEC3", 34962),
                "COLOR_0": add(np.c_[c, np.ones(len(c))].astype("<f4"), 5126, "VEC4", 34962),
            },
            "indices": add(f.astype("<u4").ravel(), 5125, "SCALAR", 34963), "material": material,
        }]}

    meshes = [mesh("pot", pot_mesh, 0), mesh("foliage", foliage_mesh, 1)]
    while len(blob) % 4:
        blob.append(0)
    doc = {
        "asset": {"version": "2.0", "generator": "sprig generate_plants.py"},
        "scene": 0, "scenes": [{"nodes": [0, 1]}],
        "nodes": [{"name": "pot", "mesh": 0}, {"name": "foliage", "mesh": 1, "translation": [0, soil, 0]}],
        "meshes": meshes,
        "materials": [
            {"name": "ceramic", "pbrMetallicRoughness": {"metallicFactor": 0, "roughnessFactor": 0.45}},
            {"name": "leaf", "doubleSided": True, "pbrMetallicRoughness": {"metallicFactor": 0, "roughnessFactor": 0.6}},
        ],
        "accessors": accessors, "bufferViews": views, "buffers": [{"byteLength": len(blob)}],
    }
    text = json.dumps(doc, separators=(",", ":")).encode()
    text += b" " * (-len(text) % 4)
    path.parent.mkdir(parents=True, exist_ok=True)
    with open(path, "wb") as out:
        out.write(struct.pack("<4sII", b"glTF", 2, 28 + len(text) + len(blob)))
        out.write(struct.pack("<I4s", len(text), b"JSON") + text)
        out.write(struct.pack("<I4s", len(blob), b"BIN\0") + blob)
    print(f"{path.relative_to(ROOT)}  {path.stat().st_size / 1e6:.2f} MB")


# --- portraits: a small software renderer ------------------------------------------------------


def portrait(meshes, size=384, supersample=2):
    n = size * supersample
    p, normals, colours, faces = join(meshes)
    yaw, pitch = np.radians(28), np.radians(16)
    turn = np.array([[np.cos(yaw), 0, np.sin(yaw)], [0, 1, 0], [-np.sin(yaw), 0, np.cos(yaw)]])
    nod = np.array([[1, 0, 0], [0, np.cos(pitch), -np.sin(pitch)], [0, np.sin(pitch), np.cos(pitch)]])
    view = nod @ turn
    q, m = p @ view.T, normals @ view.T
    low, high = q[:, :2].min(0), q[:, :2].max(0)
    scale = n * 0.92 / (high - low).max()
    xy = (q[:, :2] - (low + high) / 2) * scale * [1, -1] + n / 2
    m = np.where(m[:, 2:] < 0, -m, m)
    light = np.array([-0.45, 0.7, 0.55]) / np.linalg.norm([-0.45, 0.7, 0.55])
    lit = colours * (0.30 + 0.85 * np.clip(m @ light, 0, 1))[:, None]
    image, depth = np.zeros((n, n, 4)), np.full((n, n), -1e9)
    for a, b, c in faces:
        pa, pb, pc = xy[a], xy[b], xy[c]
        area = (pb[0] - pa[0]) * (pc[1] - pa[1]) - (pb[1] - pa[1]) * (pc[0] - pa[0])
        if abs(area) < 1e-9:
            continue
        x0, y0 = np.floor(np.minimum(np.minimum(pa, pb), pc)).astype(int).clip(0, n - 1)
        x1, y1 = np.ceil(np.maximum(np.maximum(pa, pb), pc)).astype(int).clip(0, n - 1)
        gx, gy = np.meshgrid(np.arange(x0, x1 + 1) + 0.5, np.arange(y0, y1 + 1) + 0.5)
        wb = ((gx - pa[0]) * (pc[1] - pa[1]) - (gy - pa[1]) * (pc[0] - pa[0])) / area
        wc = ((pb[0] - pa[0]) * (gy - pa[1]) - (pb[1] - pa[1]) * (gx - pa[0])) / area
        wa = 1 - wb - wc
        z = wa * q[a, 2] + wb * q[b, 2] + wc * q[c, 2]
        region = (slice(y0, y1 + 1), slice(x0, x1 + 1))
        hit = (wa >= -1e-6) & (wb >= -1e-6) & (wc >= -1e-6) & (z > depth[region])
        if hit.any():
            depth[region][hit] = z[hit]
            rgb_ = wa[..., None] * lit[a] + wb[..., None] * lit[b] + wc[..., None] * lit[c]
            image[region][hit] = np.c_[rgb_[hit], np.ones(hit.sum())]
    c = np.clip(image[..., :3], 0, 1)
    image[..., :3] = np.where(c <= 0.0031308, c * 12.92, 1.055 * c ** (1 / 2.4) - 0.055)
    return Image.fromarray((image * 255).astype(np.uint8)).resize((size, size), Image.LANCZOS)


def main():
    drawables = ROOT / "src/main/res/drawable-nodpi"
    drawables.mkdir(parents=True, exist_ok=True)
    for name, build in SPECIES.items():
        (pot_parts, soil), foliage_parts = build()
        save_glb(ROOT / f"src/main/assets/plants/{name}.glb", join(pot_parts), join(foliage_parts), soil)
        lifted = [(m[0] + [0, soil, 0], *m[1:]) for m in foliage_parts]
        portrait(pot_parts + lifted).save(drawables / f"plant_{name}.webp", quality=90, method=6)


if __name__ == "__main__":
    main()
