"""Draws the mod's icon: a small floating cherry island in front of the sun. Usage: python3 tools/icon.py"""
import os
import numpy as np
from PIL import Image, ImageFilter
os.chdir(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
N, K, C = 128, 4, 12  # canvas in pixels, enlargement, half the width of a block
rng = np.random.default_rng(5)
yy, xx = np.mgrid[0:N, 0:N].astype(float)

# Sky from violet to pink with a big sun and its rays
t = (yy / N)[..., None]
top, mid, low = (np.array(c, float) for c in ((92, 66, 190), (214, 120, 214), (255, 190, 196)))
sky = np.where(t < 0.55, top + (mid - top) * t / 0.55, mid + (low - mid) * (t - 0.55) / 0.45)
dx, dy = xx - 63.5, yy - 52; r = np.hypot(dx, dy); a = np.arctan2(dy, dx)
ray = np.clip((np.sin(a * 12 + 0.4) - 0.1) * 3, 0, 1) * np.clip(1 - r / 92, 0, 1) * 0.42
glow = np.clip(np.exp(-(r / 46) ** 2) * 0.75 + ray, 0, 1)[..., None]
sky = sky + (np.array((255, 240, 200)) - sky) * glow
sky[np.maximum(abs(dx), abs(dy)) < 31] = (255, 246, 214)
sky = np.round(sky / 6) * 6

# Blocks, from the back to the front, each side with its own pixels
tones = {"grass": (0x8FCB5A, 0x8A6242, 0x6C4A33), "dirt": (0x8A6242, 0x8A6242, 0x6C4A33), "stone": (0x9A9AA6, 0x84848F, 0x666672),
         "log": (0x6B3B46, 0x5A2F3B, 0x43222D), "leaf": (0xFFB9DC, 0xF592C4, 0xCF6CA8), "gem": (0xB9F6FF, 0x6FE3F2, 0x3FB4D6)}
rgb = lambda c: np.array((c >> 16 & 255, c >> 8 & 255, c & 255), float)
img = np.dstack([sky, np.full((N, N), 255.0)])
def cube(x, y, z, kind):
    cx, cy = 64 + (x - z) * C, 75 + (x + z) * C / 2 - y * C
    noise = 1 + np.round(rng.uniform(-1, 1, (3, 6, 6)) * 2) / 2 * (0.09 if kind != "leaf" else 0.13)
    for py in range(int(cy) - C, int(cy) + C * 2):
        for px in range(int(cx) - C, int(cx) + C):
            if not (0 <= px < N and 0 <= py < N): continue
            u, v = px + 0.5 - cx, py + 0.5 - cy
            s, q = (u / C + 2 * v / C) / 2, (2 * v / C - u / C) / 2
            if -0.5 <= s < 0.5 and -0.5 <= q < 0.5: f, i, j = 0, int((s + 0.5) * 6), int((q + 0.5) * 6)
            else:
                h = (v - (C / 2 - abs(u) / 2)) / C
                if not 0 <= h < 1: continue
                f, i, j = (1 if u < 0 else 2), int((u % C) / C * 6), int(h * 6)
            c = rgb(tones[kind][f])
            if kind == "grass" and f and j < 2 - (i * 7 + f) % 2: c = rgb((0x78B54A, 0x5F973C)[f - 1])
            img[py, px, :3] = np.clip(c * noise[f, j, i], 0, 255)
W = {}
for x in range(-1, 2):
    for z in range(-1, 2):
        W[x, 0, z] = "grass"
        if (x, z) != (1, -1) and (x, z) != (-1, 1): W[x, -1, z] = "dirt"
W[0, -2, 0] = "stone"; W[0, 5, 0] = "leaf"; W[1, -1, 1] = "gem"; W[0, -2, 1] = "dirt"
W[0, 1, 0] = W[0, 2, 0] = "log"
for x in range(-1, 2):
    for z in range(-1, 2):
        W[x, 3, z] = "leaf"
        if abs(x) + abs(z) < 2: W[x, 4, z] = "leaf"
for (x, y, z), k in sorted(W.items(), key=lambda e: (e[0][0] + e[0][2] + e[0][1], e[0][1])): cube(x, y, z, k)
# Petals in the wind
for x, y in ((18, 40), (26, 70), (104, 62), (112, 88), (98, 104), (14, 98), (38, 108), (108, 30)):
    img[y:y + 2, x:x + 3, :3] = (255, 196, 226); img[y + 2, x + 1:x + 3, :3] = (236, 140, 190)
# Rounded pixel frame in the mod's colours
m = np.minimum(np.minimum(xx, N - 1 - xx), np.minimum(yy, N - 1 - yy))
for i in range(N):
    img[i, m[i] < 3, :3] = np.array((255, 150, 205)) + (np.array((150, 130, 255)) - np.array((255, 150, 205))) * i / N
img[((m < 1) & (np.minimum(xx, N - 1 - xx) + np.minimum(yy, N - 1 - yy) < 3)), 3] = 0
im = Image.fromarray(np.clip(img, 0, 255).astype("uint8"), "RGBA")
im.resize((N * K, N * K), Image.NEAREST).save("publish/icon.png")
im.save("src/main/resources/bettergraphics_logo.png")
