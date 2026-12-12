#!/usr/bin/env python3
"""Generates every 3D and 2D planet asset used by Orrery.

All textures are procedural: they evoke each planet, they are not survey data.

    python3 -m pip install numpy pillow
    python3 orrery/tools/generate_assets.py

Outputs
    src/main/assets/models/<planet>.glb       unit sphere (diameter 1 m)
    src/main/assets/environments/starfield.glb  inward facing, unlit sky sphere
    src/main/res/drawable-nodpi/planet_<planet>.webp  2D portraits for the panels

Every planet has one node called "planet". The app rotates that node, so Saturn's ring is a child
of it and tilts along with the globe.
"""

import io
import json
import struct
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
MODELS = ROOT / "src/main/assets/models"
ENVIRONMENTS = ROOT / "src/main/assets/environments"
DRAWABLES = ROOT / "src/main/res/drawable-nodpi"

TEX_W, TEX_H = 2048, 1024
SKY_W, SKY_H = 4096, 2048
SKY_RADIUS_M = 60.0


# --- noise -------------------------------------------------------------------------------------


def sphere_points(width, height):
    """Unit vector for each texel of an equirectangular map. Sampling 3D noise here is seamless."""
    lon = (np.arange(width) + 0.5) / width * 2 * np.pi
    lat = np.pi / 2 - (np.arange(height) + 0.5) / height * np.pi
    lon, lat = np.meshgrid(lon, lat)
    return np.stack(
        [np.cos(lat) * np.sin(lon), np.sin(lat), np.cos(lat) * np.cos(lon)], axis=-1
    ).astype(np.float32)


def value_noise(points, seed):
    size = 64
    lattice = np.random.default_rng(seed).random((size, size, size), dtype=np.float32)
    base = np.floor(points).astype(np.int32)
    t = points - base
    t = t * t * (3 - 2 * t)
    out = np.zeros(points.shape[:-1], dtype=np.float32)
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                weight = (
                    (t[..., 0] if dx else 1 - t[..., 0])
                    * (t[..., 1] if dy else 1 - t[..., 1])
                    * (t[..., 2] if dz else 1 - t[..., 2])
                )
                out += weight * lattice[
                    (base[..., 0] + dx) % size,
                    (base[..., 1] + dy) % size,
                    (base[..., 2] + dz) % size,
                ]
    return out


def fbm(points, seed, scale=2.0, octaves=6, gain=0.5):
    total, amplitude, norm = 0.0, 1.0, 0.0
    for octave in range(octaves):
        total = total + amplitude * value_noise(points * scale + 17.3 * octave, seed + octave)
        norm += amplitude
        amplitude *= gain
        scale *= 2.03
    return total / norm


def ramp(values, stops):
    """Maps values to colour. stops = [(position, "#rrggbb"), ...] in ascending order."""
    positions = [p for p, _ in stops]
    colours = np.array([[int(c[i : i + 2], 16) for i in (1, 3, 5)] for _, c in stops], float)
    return np.stack([np.interp(values, positions, colours[:, i]) for i in range(3)], axis=-1)


def mix(a, b, amount):
    return a + (b - a) * np.clip(amount, 0, 1)[..., None]


def smoothstep(low, high, x):
    t = np.clip((x - low) / (high - low), 0, 1)
    return t * t * (3 - 2 * t)


def colour(hex_value):
    return np.array([int(hex_value[i : i + 2], 16) for i in (1, 3, 5)], float)


def add_craters(shade, points, seed, count, min_radius, max_radius):
    rng = np.random.default_rng(seed)
    for _ in range(count):
        centre = rng.normal(size=3)
        centre /= np.linalg.norm(centre)
        radius = min_radius + (max_radius - min_radius) * rng.random() ** 4
        distance = np.arccos(np.clip(points @ centre.astype(np.float32), -1, 1)) / radius
        floor = (1 - smoothstep(0.55, 0.95, distance)) * -0.16
        rim = np.exp(-(((distance - 1.0) / 0.12) ** 2)) * 0.16
        shade += (floor + rim) * (0.5 + 0.5 * rng.random())
    return shade


# --- planets -----------------------------------------------------------------------------------


def mercury(p):
    shade = fbm(p, 11, 3.0, 7) * 0.9 + 0.05
    shade = add_craters(shade, p, 12, 170, 0.015, 0.16)
    return ramp(shade, [(0.2, "#4b4642"), (0.5, "#8d857c"), (0.8, "#c9beb0")])


def venus(p):
    warp = fbm(p, 21, 1.6, 4)
    q = p * np.array([1.0, 3.4, 1.0], np.float32) + (warp[..., None] - 0.5) * 2.4
    shade = fbm(q, 25, 1.7, 6)
    return ramp(shade, [(0.28, "#b5803f"), (0.5, "#dfb56e"), (0.72, "#f7e3b4")])


def earth(p):
    height = fbm(p, 37, 1.55, 8, 0.55)
    latitude = np.abs(p[..., 1])
    sea = ramp(height, [(0.3, "#06203f"), (0.47, "#0d4470"), (0.515, "#2a7f9b")])
    dryness = smoothstep(0.12, 0.34, latitude) * (1 - smoothstep(0.42, 0.62, latitude))
    dryness = dryness * smoothstep(0.42, 0.58, fbm(p, 41, 3.0, 4))
    land = mix(
        ramp(height, [(0.515, "#3f6b35"), (0.62, "#5f7442"), (0.75, "#8c7a5c")]),
        colour("#c09a5f"),
        dryness,
    )
    base = mix(sea, land, smoothstep(0.512, 0.52, height))
    ice = smoothstep(0.86, 0.92, latitude + (fbm(p, 43, 4.0, 5) - 0.5) * 0.22)
    base = mix(base, colour("#eef4f7"), ice)
    swirl = p * np.array([1.0, 2.1, 1.0], np.float32) + (fbm(p, 47, 2.0, 4)[..., None] - 0.5)
    clouds = smoothstep(0.53, 0.72, fbm(swirl, 53, 2.6, 7, 0.55))
    return mix(base, colour("#ffffff"), clouds * 0.88)


def mars(p):
    shade = fbm(p, 61, 1.8, 7, 0.55)
    shade = add_craters(shade, p, 62, 60, 0.012, 0.09)
    base = ramp(shade, [(0.3, "#5a2a1b"), (0.48, "#a94f2c"), (0.68, "#d98a5a")])
    ice = smoothstep(0.945, 0.965, np.abs(p[..., 1]) + (fbm(p, 67, 5.0, 4) - 0.5) * 0.05)
    return mix(base, colour("#f4ece6"), ice)


def banded(p, seed, stops, turbulence, detail):
    """Gas giant: colour depends on latitude, pushed around by stretched noise."""
    stretched = p * np.array([1.0, 5.0, 1.0], np.float32)
    flow = fbm(stretched, seed, 2.2, 6, 0.55) - 0.5
    latitude = p[..., 1] + flow * turbulence
    base = ramp(latitude, stops)
    streaks = fbm(p * np.array([1.0, 14.0, 1.0], np.float32), seed + 9, 2.0, 5) - 0.5
    return np.clip(base * (1 + streaks * detail)[..., None], 0, 255)


def jupiter(p):
    stops = [
        (-1.0, "#7d6a5b"), (-0.72, "#a58c74"), (-0.55, "#d9c6a8"), (-0.42, "#b78a63"),
        (-0.30, "#e9dcc2"), (-0.22, "#a5603c"), (-0.10, "#b87850"), (-0.05, "#f0e6d0"),
        (0.08, "#f3ead6"), (0.13, "#a7643f"), (0.24, "#8f5233"), (0.29, "#e6d5b5"),
        (0.45, "#c9a67d"), (0.58, "#dccaae"), (0.75, "#9c8570"), (1.0, "#746558"),
    ]
    base = banded(p, 71, stops, 0.11, 0.30)
    # Great Red Spot: 22 degrees south.
    lat, lon = np.radians(-22), np.radians(35)
    d_lat = (np.arcsin(p[..., 1]) - lat) / 0.10
    d_lon = (np.arctan2(p[..., 0], p[..., 2]) - lon) / 0.21
    wobble = (fbm(p, 79, 9.0, 4) - 0.5) * 0.5
    distance = np.sqrt(d_lat**2 + d_lon**2) + wobble
    base = mix(base, colour("#f0e2cb"), (1 - smoothstep(1.0, 1.45, distance)) * 0.8)
    return mix(base, colour("#b4482c"), 1 - smoothstep(0.7, 1.0, distance))


def saturn(p):
    stops = [
        (-1.0, "#a08a62"), (-0.6, "#cdb587"), (-0.35, "#e3cd9d"), (-0.12, "#d3b98a"),
        (0.0, "#f1e2bb"), (0.16, "#dcc493"), (0.4, "#e8d4a6"), (0.65, "#c7ae80"), (1.0, "#948260"),
    ]
    return banded(p, 83, stops, 0.035, 0.12)


def uranus(p):
    return banded(p, 91, [(-1.0, "#8fc9d2"), (0.0, "#a9dde2"), (0.6, "#bfe9ea"), (1.0, "#d8f4f1")], 0.04, 0.03)


def neptune(p):
    stops = [(-1.0, "#1f3f8f"), (-0.4, "#2f62bd"), (0.0, "#3f7bd4"), (0.45, "#2c5cb6"), (1.0, "#1d3a86")]
    base = banded(p, 97, stops, 0.12, 0.16)
    streak = fbm(p * np.array([1.0, 11.0, 1.0], np.float32), 101, 2.0, 6)
    return mix(base, colour("#e6f1ff"), smoothstep(0.64, 0.78, streak) * 0.7)


PLANETS = {
    "mercury": mercury, "venus": venus, "earth": earth, "mars": mars,
    "jupiter": jupiter, "saturn": saturn, "uranus": uranus, "neptune": neptune,
}


def ring_texture():
    """1D radial profile. u = 0 at the inner edge, 1 at the outer edge."""
    width = 1024
    u = np.linspace(0, 1, width)
    rng = np.random.default_rng(111)
    grain = np.interp(u, np.linspace(0, 1, 160), rng.random(160)) * 0.5
    grain += np.interp(u, np.linspace(0, 1, 420), rng.random(420)) * 0.3
    alpha = 0.55 + 0.45 * grain
    alpha *= smoothstep(0.0, 0.22, u) * 0.85 + 0.15
    alpha *= 1 - 0.93 * np.exp(-(((u - 0.70) / 0.022) ** 2))  # Cassini Division
    alpha *= 1 - 0.8 * np.exp(-(((u - 0.93) / 0.006) ** 2))  # Encke Gap
    alpha *= smoothstep(0.0, 0.015, u) * (1 - smoothstep(0.985, 1.0, u))
    rgb = ramp(grain + u * 0.2, [(0.1, "#8d7a5c"), (0.5, "#cdb98f"), (0.9, "#f1e4c4")])
    rgba = np.concatenate([rgb, alpha[:, None] * 255], axis=-1).clip(0, 255).astype(np.uint8)
    return np.repeat(rgba[None], 8, axis=0)


def starfield():
    p = sphere_points(SKY_W, SKY_H)
    # Milky Way: a tilted great circle, brightened and broken up by noise.
    normal = np.array([0.45, 0.82, 0.35], np.float32)
    normal /= np.linalg.norm(normal)
    band = np.exp(-(((p @ normal) / 0.20) ** 2))
    cloud = fbm(p, 121, 2.4, 6, 0.55)
    dust = smoothstep(0.46, 0.66, fbm(p, 127, 4.2, 6, 0.6)) * np.exp(-(((p @ normal) / 0.09) ** 2))
    glow = band * (0.25 + cloud) * (1 - 0.75 * dust)
    sky = np.array([3.0, 4.0, 9.0]) + glow[..., None] * np.array([40.0, 40.0, 54.0])

    rng = np.random.default_rng(131)
    directions = rng.normal(size=(26000, 3))
    directions /= np.linalg.norm(directions, axis=1, keepdims=True)
    keep = rng.random(len(directions)) < 0.35 + 0.65 * np.exp(-(((directions @ normal) / 0.3) ** 2))
    directions = directions[keep]
    brightness = 45 + 210 * rng.random(len(directions)) ** 7
    tints = np.array([[1.0, 0.82, 0.66], [1.0, 0.95, 0.88], [1.0, 1.0, 1.0], [0.76, 0.86, 1.0]])
    tint = tints[rng.integers(0, 4, len(directions))]
    lat = np.arcsin(directions[:, 1])
    xs = np.arctan2(directions[:, 0], directions[:, 2]) % (2 * np.pi) / (2 * np.pi) * SKY_W
    ys = (np.pi / 2 - lat) / np.pi * SKY_H
    for x, y, b, t, la in zip(xs, ys, brightness, tint, lat):
        radius = 0.65 + 1.0 * (b / 255) ** 2
        stretch = 1 / max(np.cos(la), 0.08)  # undo the horizontal squeeze near the poles
        rx, ry = int(np.ceil(radius * 2.5 * stretch)), int(np.ceil(radius * 2.5))
        gx = np.arange(int(x) - rx, int(x) + rx + 1)
        gy = np.arange(max(0, int(y) - ry), min(SKY_H, int(y) + ry + 1))
        falloff = np.exp(
            -(((gx[None] - x) / (radius * stretch)) ** 2 + ((gy[:, None] - y) / radius) ** 2)
        )
        sky[np.ix_(gy, gx % SKY_W)] += falloff[..., None] * b * t
    return sky.clip(0, 255).astype(np.uint8)


# --- geometry and glTF -------------------------------------------------------------------------


def sphere_mesh(radius, columns=96, rows=48, inward=False):
    u, v = np.meshgrid(np.linspace(0, 1, columns + 1), np.linspace(0, 1, rows + 1))
    lon, lat = u * 2 * np.pi, np.pi / 2 - v * np.pi
    normals = np.stack([np.cos(lat) * np.sin(lon), np.sin(lat), np.cos(lat) * np.cos(lon)], -1)
    normals = normals.reshape(-1, 3)
    a = (np.arange(rows)[:, None] * (columns + 1) + np.arange(columns)).ravel()
    b, c, d = a + 1, a + columns + 1, a + columns + 2
    faces = np.concatenate([np.stack([a, c, b], 1), np.stack([b, c, d], 1)])
    if inward:
        faces = faces[:, ::-1]
    uvs = np.stack([u, v], -1).reshape(-1, 2)
    return normals * radius, (-normals if inward else normals), uvs, faces


def ring_mesh(inner, outer, segments=160):
    angle = np.linspace(0, 2 * np.pi, segments + 1)
    rim = np.stack([np.sin(angle), np.zeros_like(angle), np.cos(angle)], -1)
    positions = np.concatenate([rim * inner, rim * outer])
    normals = np.tile([0.0, 1.0, 0.0], (len(positions), 1))
    uvs = np.concatenate([np.full((segments + 1, 2), [0.0, 0.5]), np.full((segments + 1, 2), [1.0, 0.5])])
    a = np.arange(segments)
    b, c, d = a + 1, a + segments + 1, a + segments + 2
    return positions, normals, uvs, np.concatenate([np.stack([a, c, b], 1), np.stack([b, c, d], 1)])


class Glb:
    def __init__(self):
        self.blob = bytearray()
        self.doc = {
            "asset": {"version": "2.0", "generator": "orrery generate_assets.py"},
            "scene": 0, "scenes": [{"nodes": [0]}],
            "nodes": [], "meshes": [], "materials": [], "textures": [], "images": [],
            "samplers": [{"magFilter": 9729, "minFilter": 9987, "wrapS": 10497, "wrapT": 33071}],
            "accessors": [], "bufferViews": [],
        }

    def _view(self, data, target=None):
        self.blob += b"\0" * (-len(self.blob) % 4)
        view = {"buffer": 0, "byteOffset": len(self.blob), "byteLength": len(data)}
        if target:
            view["target"] = target
        self.blob += data
        self.doc["bufferViews"].append(view)
        return len(self.doc["bufferViews"]) - 1

    def _accessor(self, array, component, kind, target, bounds=False):
        accessor = {
            "bufferView": self._view(array.tobytes(), target),
            "componentType": component, "count": len(array) if kind != "SCALAR" else array.size, "type": kind,
        }
        if bounds:
            accessor["min"], accessor["max"] = array.min(0).tolist(), array.max(0).tolist()
        self.doc["accessors"].append(accessor)
        return len(self.doc["accessors"]) - 1

    def texture(self, pixels, mime, **save_options):
        buffer = io.BytesIO()
        Image.fromarray(pixels).save(buffer, mime.split("/")[1].upper(), **save_options)
        self.doc["images"].append({"bufferView": self._view(buffer.getvalue()), "mimeType": mime})
        self.doc["textures"].append({"sampler": 0, "source": len(self.doc["images"]) - 1})
        return len(self.doc["textures"]) - 1

    def node(self, name, mesh, material, children=()):
        positions, normals, uvs, faces = mesh
        self.doc["materials"].append(material)
        primitive = {
            "attributes": {
                "POSITION": self._accessor(positions.astype("<f4"), 5126, "VEC3", 34962, True),
                "NORMAL": self._accessor(normals.astype("<f4"), 5126, "VEC3", 34962),
                "TEXCOORD_0": self._accessor(uvs.astype("<f4"), 5126, "VEC2", 34962),
            },
            "indices": self._accessor(faces.astype("<u2"), 5123, "SCALAR", 34963),
            "material": len(self.doc["materials"]) - 1,
        }
        self.doc["meshes"].append({"name": name, "primitives": [primitive]})
        node = {"name": name, "mesh": len(self.doc["meshes"]) - 1}
        if children:
            node["children"] = list(children)
        self.doc["nodes"].append(node)

    def save(self, path):
        self.blob += b"\0" * (-len(self.blob) % 4)
        self.doc["buffers"] = [{"byteLength": len(self.blob)}]
        text = json.dumps(self.doc, separators=(",", ":")).encode()
        text += b" " * (-len(text) % 4)
        path.parent.mkdir(parents=True, exist_ok=True)
        with open(path, "wb") as out:
            out.write(struct.pack("<4sII", b"glTF", 2, 28 + len(text) + len(self.blob)))
            out.write(struct.pack("<I4s", len(text), b"JSON") + text)
            out.write(struct.pack("<I4s", len(self.blob), b"BIN\0") + self.blob)
        print(f"{path.relative_to(ROOT)}  {path.stat().st_size / 1e6:.2f} MB")


def save_planet(name, texture, ring):
    glb = Glb()
    surface = glb.texture(texture, "image/jpeg", quality=90)
    glb.node(
        "planet", sphere_mesh(0.5),
        {
            "name": "surface",
            "pbrMetallicRoughness": {
                "baseColorTexture": {"index": surface}, "metallicFactor": 0, "roughnessFactor": 0.85,
            },
        },
        children=[1] if ring is not None else (),
    )
    if ring is not None:
        glb.node(
            "ring", ring_mesh(0.62, 1.13),
            {
                "name": "ring", "doubleSided": True, "alphaMode": "BLEND",
                "pbrMetallicRoughness": {
                    "baseColorTexture": {"index": glb.texture(ring, "image/png")},
                    "metallicFactor": 0, "roughnessFactor": 1,
                },
            },
        )
    glb.save(MODELS / f"{name}.glb")


def save_sky():
    glb = Glb()
    stars = glb.texture(starfield(), "image/jpeg", quality=88, subsampling=0)
    glb.doc["extensionsUsed"] = ["KHR_materials_unlit"]
    glb.node(
        "sky", sphere_mesh(SKY_RADIUS_M, inward=True),
        {
            "name": "sky",
            "pbrMetallicRoughness": {
                "baseColorTexture": {"index": stars}, "metallicFactor": 0, "roughnessFactor": 1,
            },
            "extensions": {"KHR_materials_unlit": {}},
        },
    )
    glb.save(ENVIRONMENTS / "starfield.glb")


# --- 2D portraits ------------------------------------------------------------------------------


def portrait(texture, ring, size=512, supersample=2):
    """Ray casts the textured globe so panels, phones and tablets show the same planet."""
    n = size * supersample
    extent = 1.0 if ring is None else 2.32  # half width of the view, in planet radii
    axis = np.linspace(-extent, extent, n) * 1.04
    x, y = np.meshgrid(axis, -axis)
    tilt = np.radians(20 if ring is None else 24)
    cos_t, sin_t = np.cos(tilt), np.sin(tilt)

    def to_planet(px, py, pz):  # camera space -> planet space (pitch towards the viewer)
        return px, py * cos_t - pz * sin_t, py * sin_t + pz * cos_t

    light = np.array([-0.55, 0.5, 0.67])
    light /= np.linalg.norm(light)
    r2 = x**2 + y**2
    inside = r2 <= 1
    z = np.sqrt(np.clip(1 - r2, 0, 1))
    mx, my, mz = to_planet(x, y, z)
    h, w = texture.shape[:2]
    column = ((np.arctan2(mx, mz) + 0.35) % (2 * np.pi) / (2 * np.pi) * w).astype(int) % w
    row = ((np.pi / 2 - np.arcsin(np.clip(my, -1, 1))) / np.pi * h).astype(int).clip(0, h - 1)
    lambert = np.clip(x * light[0] + y * light[1] + z * light[2], 0, 1)
    rgb = texture[row, column] * (0.05 + 1.1 * lambert**0.85)[..., None]
    alpha = inside * 255.0

    if ring is not None:
        # Ring plane is planet space y = 0: solve for camera z.
        ring_z = y * cos_t / sin_t
        distance = np.hypot(x, y * sin_t + ring_z * cos_t)
        u = (distance - 1.24) / (2.26 - 1.24)
        hit = (u >= 0) & (u <= 1)
        sample = ring[0, (u.clip(0, 1) * (ring.shape[1] - 1)).astype(int)].astype(float)
        visible = hit & (~inside | (ring_z > z))
        coverage = sample[..., 3] / 255 * visible
        rgb = np.where(inside[..., None], rgb, sample[..., :3])
        rgb = rgb * (1 - coverage[..., None]) + sample[..., :3] * coverage[..., None]
        alpha = np.maximum(alpha, coverage * 255)

    pixels = np.dstack([rgb, alpha]).clip(0, 255).astype(np.uint8)
    return Image.fromarray(pixels).resize((size, size), Image.LANCZOS)


def main():
    points = sphere_points(TEX_W, TEX_H)
    DRAWABLES.mkdir(parents=True, exist_ok=True)
    for name, paint in PLANETS.items():
        texture = np.asarray(paint(points)).clip(0, 255).astype(np.uint8)
        ring = ring_texture() if name == "saturn" else None
        save_planet(name, texture, ring)
        portrait(texture, ring).save(DRAWABLES / f"planet_{name}.webp", quality=88, method=6)
    save_sky()


if __name__ == "__main__":
    main()
