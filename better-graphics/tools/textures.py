"""Draws the mod's own art: the layered backpack, its table top and the rune circle. Run from the better-graphics folder.
Coordinates are GUI pixels; the backpack is painted with K texels per pixel."""
import math, random
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

OUT = "src/main/resources/assets/bettergraphics/textures/"
K = 3
INK = (0x33, 0x14, 0x10)
rng = np.random.default_rng(5)
random.seed(5)

def rgb(h): return np.array([h >> 16 & 255, h >> 8 & 255, h & 255], float)

def shift(m, dx, dy):
    out = np.zeros_like(m)
    h, w = m.shape
    out[max(0, dy):h + min(0, dy), max(0, dx):w + min(0, dx)] = m[max(0, -dy):h - max(0, dy), max(0, -dx):w - max(0, dx)]
    return out

def blotches(h, w, size, amount):
    small = rng.uniform(-1, 1, (h // size + 2, w // size + 2))
    im = Image.fromarray(((small + 1) * 127).astype("uint8")).resize((w + size, h + size), Image.BICUBIC)
    v = np.asarray(im, float)[:h, :w] / 127 - 1
    return np.round(v * 3) / 3 * amount

class Layer:
    def __init__(self, w, h):
        self.w, self.h = w * K, h * K
        self.px = np.zeros((self.h, self.w, 4))

    def mask(self, draw, soft=0):
        im = Image.new("L", (self.w, self.h)); draw(ImageDraw.Draw(im))
        if soft: im = im.filter(ImageFilter.GaussianBlur(soft * K))
        return np.asarray(im) > 127

    def paint(self, m, base, top=1.12, bottom=0.8, edge=2, grain=0.05, ink=2, weave=None, hi=1.22, lo=0.72):
        """Stepped shading from top to bottom, a lit upper left edge, a dark lower right edge and an ink outline."""
        ys, xs = np.where(m)
        if not len(ys): return
        y0, y1 = ys.min(), ys.max() + 1
        t = np.clip((np.arange(self.h) - y0) / max(1, y1 - y0), 0, 1)
        t = np.round(t * 5) / 5
        k = (top + (bottom - top) * t)[:, None] * np.ones((1, self.w))
        k = k * (1 + blotches(self.h, self.w, 7 * K, grain))
        if weave == "plank":
            rows = rng.uniform(-1, 1, self.h // K + 1)
            k = k * (1 + 0.05 * np.repeat(rows, K)[:self.h][:, None])
        e = edge * K // 2 + 1
        inner = m & shift(m, 1, 1) & shift(m, -1, -1)
        k = np.where(m & ~shift(m, e, e), k * hi, k)
        k = np.where(m & ~shift(m, -e, -e), k * lo, k)
        col = np.clip(rgb(base)[None, None] * k[..., None], 0, 255)
        self.px[m, :3] = col[m]; self.px[m, 3] = 255
        if ink:
            core = m.copy()
            for dx, dy in ((ink, 0), (-ink, 0), (0, ink), (0, -ink)): core &= shift(m, dx, dy)
            self.px[m & ~core, :3] = INK

    def shadow(self, m, dx, dy, k=0.62):
        """Darkens what lies below a shape that is painted next."""
        s = shift(m, dx * K, dy * K) & ~m & (self.px[..., 3] > 0)
        self.px[s, :3] *= k

    def poly(self, pts, base, soft=1.2, drop=0, **kw):
        m = self.mask(lambda d: d.polygon([(x * K, y * K) for x, y in pts], fill=255), soft)
        if drop: self.shadow(m, drop, drop)
        self.paint(m, base, **kw)
        return m

    def box(self, x0, y0, x1, y1, base, r=3, drop=0, **kw):
        m = self.mask(lambda d: d.rounded_rectangle((x0 * K, y0 * K, x1 * K - 1, y1 * K - 1), r * K, fill=255))
        if drop: self.shadow(m, drop, drop)
        self.paint(m, base, **kw)
        return m

    def line(self, pts, color, width=1.0):
        m = self.mask(lambda d: d.line([(x * K, y * K) for x, y in pts], fill=255, width=max(1, round(width * K)), joint="curve"))
        self.px[m, :3] = rgb(color); self.px[m, 3] = 255

    def ring(self, cx, cy, rx, ry, color, width=1.0):
        m = self.mask(lambda d: d.ellipse(((cx - rx) * K, (cy - ry) * K, (cx + rx) * K, (cy + ry) * K), outline=255, width=max(1, round(width * K))))
        self.px[m, :3] = rgb(color); self.px[m, 3] = 255

    def slots(self, x, y, cols, rows):
        """Deep pockets with a shaded inside and thin leather dividers."""
        for r in range(rows):
            for c in range(cols):
                x0, y0 = (x + c * 18) * K, (y + r * 18) * K
                n = 18 * K
                yy, xx = np.mgrid[0:n, 0:n]
                depth = np.minimum(1, np.minimum(xx, yy * 1.0) / (5 * K))
                depth = np.round(depth * 4) / 4
                col = rgb(0x34110D) + (rgb(0x5C241B) - rgb(0x34110D)) * depth[..., None]
                rim = (xx < K) | (yy < K) | (xx >= n - 1) | (yy >= n - 1)
                col[rim] = rgb(0x8A5533); col[(yy < 1) | (xx < 1)] = rgb(0xAC7347)
                self.px[y0:y0 + n, x0:x0 + n, :3] = col; self.px[y0:y0 + n, x0:x0 + n, 3] = 255

    def stitches(self, pts, color=0xE6B987, step=3.2, size=1.5):
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            n = max(1, int(math.hypot(x1 - x0, y1 - y0) / step))
            for i in range(n):
                a, b = i / n, i / n + size / max(1, math.hypot(x1 - x0, y1 - y0))
                self.line([(x0 + (x1 - x0) * a, y0 + (y1 - y0) * a), (x0 + (x1 - x0) * b, y0 + (y1 - y0) * b)], color, 0.5)

    def buckle(self, cx, cy, w=15, h=11):
        self.box(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2, 0xC4CBD8, r=2, drop=1, top=1.25, bottom=0.75, ink=2)
        self.box(cx - w / 2 + 3, cy - h / 2 + 3, cx + w / 2 - 3, cy + h / 2 - 3, 0x5E1C18, r=1, ink=1, top=0.8, bottom=1)
        self.line([(cx, cy - h / 2 + 1), (cx, cy + 2)], 0xEFF3FA, 1.4)

    def save(self, name): Image.fromarray(np.clip(self.px, 0, 255).astype("uint8"), "RGBA").save(OUT + "gui/" + name + ".png")

W, H = 236, 184
CANVAS, LEATHER, ROLL = 0xA47646, 0x9A3F2C, 0x2F8562

# --- Behind: side bags, their bands and the rolled blanket
back = Layer(W, H)
back.poly([(52, 150), (184, 150), (196, 156), (197, 172), (186, 179), (50, 179), (39, 172), (40, 156)], ROLL, soft=2, top=1.3, bottom=0.65, grain=0.08)
for x in (47, 189): back.line([(x, 153), (x - 1 if x < 100 else x + 1, 177)], 0x1B513B, 1)
for y in (161, 168): back.line([(60, y), (176, y + 1)], 0x256F51, 0.7)
for x in (72, 164):
    back.poly([(x - 3, 150), (x + 3, 150), (x + 3, 180), (x - 3, 180)], LEATHER, soft=0.6, drop=1)
    back.line([(x + 2, 170), (x + 7, 176)], 0xE9E1CF, 1); back.line([(x - 2, 170), (x - 6, 177)], 0xE9E1CF, 1)
for s in (0, 1):
    f = (lambda x: x) if s == 0 else (lambda x: W - x)
    pts = [(f(x), y) for x, y in ((34, 26), (16, 32), (12, 48), (5, 56), (5, 112), (16, 130), (40, 146), (50, 140), (50, 26))]
    back.poly(pts, CANVAS, soft=1.5, top=1.08, bottom=0.62, grain=0.07)
    back.line([(f(20), 36), (f(17), 58), (f(18), 120)], 0x6A4323, 0.8)
    band = [(f(x), y) for x, y in ((3, 66), (34, 62), (34, 82), (3, 86))]
    back.poly(band, LEATHER, soft=0.8, drop=1, top=1.15, bottom=0.8)
    back.stitches([(f(6), 69), (f(28), 66)]); back.stitches([(f(6), 83), (f(28), 80)])
    back.box(*sorted((f(8), f(16)))[:1], 70, sorted((f(8), f(16)))[1], 79, 0xD8AE58, r=1.5, ink=2, top=1.25, bottom=0.7)
back.save("pack_back")

# --- Front: body and two padded slot frames
front = Layer(W, H)
front.poly([(30, 3), (206, 3), (212, 10), (212, 108), (204, 122), (180, 150), (170, 156), (66, 156), (56, 150), (32, 122), (24, 108), (24, 10)], CANVAS, soft=1.6, top=1.1, bottom=0.72, grain=0.07)
front.line([(36, 118), (58, 145), (70, 151), (166, 151), (178, 145), (200, 118)], 0x6A4323, 0.8)
front.stitches([(39, 117), (61, 143), (71, 148), (165, 148), (175, 143), (197, 117)], 0xD9B07A)
for y0, y1, rows in ((7, 73, 3), (76, 106, 1)):
    front.box(29, y0, 207, y1, 0xB4804E, r=6, drop=2, top=1.18, bottom=0.82, grain=0.05)
    front.box(34, y0 + 4, 202, y1 - 4 - (4 if rows == 1 else 0), 0x6B3A20, r=3, ink=1, top=0.7, bottom=1.1)
front.slots(37, 12, 9, 3)
front.slots(37, 81, 9, 1)
front.save("pack_front")

# --- Gear in front of the body: pocket, straps, rope, lantern and a cherry charm
gear = Layer(W, H)
gear.poly([(80, 112), (156, 112), (160, 118), (158, 144), (150, 152), (86, 152), (78, 144), (76, 118)], 0x96683A, soft=1.4, top=1.1, bottom=0.75, grain=0.07)
gear.poly([(76, 107), (160, 107), (163, 112), (161, 124), (140, 133), (96, 133), (75, 124), (73, 112)], 0xB98850, soft=1.4, drop=2, top=1.12, bottom=0.82, grain=0.05)
gear.stitches([(78, 122), (97, 130), (139, 130), (158, 122)], 0xEBCB98)
gear.poly([(110, 105), (126, 105), (126, 143), (118, 150), (110, 143)], LEATHER, soft=0.8, drop=1, top=1.15, bottom=0.8)
gear.stitches([(112, 107), (112, 124)]); gear.stitches([(124, 107), (124, 124)])
gear.buckle(118, 133, 20, 13)
for x, d in ((52, 6), (184, -6)):
    gear.poly([(x - 8, 106), (x + 8, 106), (x + 8 + d, 140), (x - 8 + d, 140)], LEATHER, soft=0.8, drop=1, top=1.15, bottom=0.75)
    gear.poly([(x - 9, 104), (x + 9, 104), (x + 10, 112), (x - 10, 112)], 0x7C2C20, soft=0.8, top=1.15, bottom=0.85)
    gear.buckle(x + d / 2, 122, 19, 12)
for i in range(5):
    a = i * 0.7
    gear.ring(27 + math.cos(a) * 1.5, 126 + math.sin(a) * 2, 12 - i * 1.3, 15 - i * 1.6, 0x4A3220, 2.4)
    gear.ring(27 + math.cos(a) * 1.5, 126 + math.sin(a) * 2, 12 - i * 1.3, 15 - i * 1.6, (0xE0C391, 0xC5A36C, 0xD5B47E)[i % 3], 1.4)
gear.line([(30, 138), (33, 150), (29, 157)], 0x4A3220, 2.6); gear.line([(30, 138), (33, 150), (29, 157)], 0xD5B47E, 1.4)
# Lantern
gear.line([(213, 108), (213, 116)], 0x2A2B33, 1.4)
gear.ring(213, 118, 4, 3, 0x2A2B33, 1.2)
gear.box(206, 120, 220, 124, 0x4B4F5C, r=1.5, top=1.3, bottom=0.9)
gear.box(207, 123, 219, 139, 0xFFB43A, r=1, top=1.15, bottom=0.9, grain=0.02, hi=1.1, lo=0.85)
gear.box(210.5, 127, 215.5, 137, 0xFFF3B0, r=2, ink=0, top=1, bottom=1, hi=1, lo=1, grain=0)
for x in (207.7, 218.3): gear.line([(x, 124), (x, 139)], 0x3A3D48, 1.2)
gear.line([(213, 123), (213, 126)], 0x3A3D48, 1)
gear.box(205, 138, 221, 143, 0x4B4F5C, r=1.5, top=1.3, bottom=0.8)
# Cherry blossom on the pocket
for i in range(5):
    a = math.radians(-90 + i * 72)
    gear.box(147 + 3.4 * math.cos(a) - 3, 141 + 3.4 * math.sin(a) - 3, 147 + 3.4 * math.cos(a) + 3, 141 + 3.4 * math.sin(a) + 3, 0xFFB4DB, r=3, ink=1, top=1.05, bottom=0.92, grain=0, hi=1.05, lo=0.9)
gear.box(145, 139, 149, 143, 0xFFE27A, r=2, ink=0, grain=0)
gear.save("pack_gear")

# --- Table top for the player's own inventory
BW, BH = 212, 92
board = Layer(BW, BH)
rows = [2, 14, 25, 37, 48, 60, 71, 88]
for i, (a, b) in enumerate(zip(rows, rows[1:])):
    x0, x1 = 6 - i * 0.7 + random.uniform(-1.6, 1.6), BW - 6 + i * 0.7 + random.uniform(-1.6, 1.6)
    board.poly([(x0, a), (x1, a), (x1 + 0.5, b + 1), (x0 - 0.5, b + 1)], 0xD7A95C, soft=0.5, top=1.08, bottom=0.88, grain=0.04, weave="plank", ink=1, hi=1.1, lo=0.75)
    for _ in range(4):
        x, y = random.uniform(12, BW - 40), random.uniform(a + 3, b - 2)
        board.line([(x, y), (x + random.uniform(8, 26), y + random.uniform(-0.6, 0.6))], 0xA9793A, 0.5)
    for x in (x0 + 4, x1 - 4): board.box(x - 1, a + 5, x + 1, a + 7, 0x6B4420, r=1, ink=0)
# Armour rack
board.box(6, 5, 30, 83, 0x8A5533, r=4, drop=2, top=1.15, bottom=0.85)
board.slots(9, 8, 1, 4)
# Mirror for the figure
board.box(33, 5, 77, 83, 0x8A5533, r=5, drop=2, top=1.15, bottom=0.85)
board.box(37, 9, 73, 79, 0x3A2536, r=3, ink=1, top=0.8, bottom=1.4, grain=0.03)
board.box(79, 59, 103, 83, 0x8A5533, r=4, drop=2, top=1.15, bottom=0.85)
board.slots(82, 62, 1, 1)
# Round crafting board
board.poly([(100, 8), (136, 8), (147, 18), (147, 48), (136, 57), (100, 57), (89, 48), (89, 18)], 0xB5622F, soft=1.5, drop=2, top=1.15, bottom=0.85)
for x in range(2):
    for y in range(2): board.box(99 + x * 19, 14 + y * 19, 117 + x * 19, 32 + y * 19, 0x8F4A22, r=1.5, ink=1, top=0.8, bottom=1.12, hi=0.7, lo=1.25)
# Cloth for the result
cloth = [(180, 10), (205, 34), (180, 58), (155, 34)]
board.poly(cloth, 0xDDE9F6, soft=0.8, drop=2, top=1.06, bottom=0.94, grain=0.03, hi=1.04, lo=0.85)
inner = [(180, 15), (200, 34), (180, 53), (160, 34), (180, 15)]
board.stitches(inner, 0x7FA6D6, 4, 2.4)
for x, y in ((180, 19), (196, 34), (180, 49), (164, 34)): board.ring(x, y, 2.2, 2.2, 0x7FA6D6, 0.7)
# Hammer
board.poly([(121, 66), (125, 64), (143, 81), (140, 85)], 0x7A4326, soft=0.6, drop=1)
board.poly([(110, 66), (121, 57), (129, 65), (118, 75)], 0xC4CBD8, soft=0.9, drop=1, top=1.2, bottom=0.75)
# Thread and shavings
pts = [(168 + 13 * math.sin(i * 0.5) * (1 - i / 34) + i * 0.7, 66 + i * 0.55 + 3 * math.cos(i * 0.9)) for i in range(24)]
board.line(pts, 0xA88F5C, 1.6); board.line(pts, 0xFFF6DF, 0.9)
board.save("table")

# --- Padded frame for chests (nine-slice, 36 x 36 with 12 px corners) and a single slot
frame = Layer(36, 36)
frame.box(0, 0, 36, 36, 0xB4804E, r=6, top=1.12, bottom=0.9, grain=0.04)
frame.box(5, 5, 31, 31, 0x8A5533, r=3, ink=1, top=0.85, bottom=1.05)
frame.save("frame")
slot = Layer(18, 18); slot.slots(0, 0, 1, 1); slot.save("slot")

# --- Rune circle, white on transparent, tinted in game
N = 128
rune = Image.new("RGBA", (N, N))
r = ImageDraw.Draw(rune)
def ring(rad, w, a): r.ellipse((64 - rad, 64 - rad, 63 + rad, 63 + rad), outline=(255, 255, 255, a), width=w)
ring(62, 3, 255); ring(55, 1, 210); ring(42, 2, 255)
for k in range(2):
    pts = [(64 + 42 * math.cos(math.radians(90 + 180 * k + 120 * i)), 64 + 42 * math.sin(math.radians(90 + 180 * k + 120 * i))) for i in range(3)]
    r.polygon(pts, outline=(255, 255, 255, 235), width=2)
for i in range(16):  # small angular signs between the rings
    a = math.radians(i * 22.5); cx, cy = 64 + 48.5 * math.cos(a), 64 + 48.5 * math.sin(a)
    for _ in range(3):
        x0, y0 = cx + random.choice((-4, 0, 4)), cy + random.choice((-4, 0, 4))
        r.line((x0, y0, cx + random.choice((-4, 0, 4)), cy + random.choice((-4, 0, 4))), fill=(255, 255, 255, 230), width=1)
r.ellipse((44, 44, 83, 83), fill=(0, 0, 0, 0)); r.ellipse((44, 44, 83, 83), outline=(255, 255, 255, 255), width=2)
rune.save(OUT + "fx/rune.png")
disc = Image.new("RGBA", (64, 64)); ImageDraw.Draw(disc).ellipse((0, 0, 63, 63), fill=(255, 255, 255, 255)); disc.save(OUT + "fx/disc.png")
yy, xx = np.mgrid[0:128, 0:128]; rr = np.hypot(xx - 63.5, yy - 63.5) / 63.5
ring = np.full((128, 128, 4), 255.0); ring[..., 3] = 255 * np.where(rr < 0.9, np.clip((rr - 0.6) / 0.3, 0, 1) ** 3, np.clip((1 - rr) / 0.1, 0, 1))
Image.fromarray(ring.astype("uint8")).save(OUT + "fx/ring.png")
ax, ay = np.abs(xx - 63.5) / 63.5, np.abs(yy - 63.5) / 63.5
rays = sum(np.clip(1 - p, 0, 1) ** 2 * np.exp(-(q / (0.035 * np.clip(1.05 - p, 0.05, 1))) ** 2) for p, q in ((ax, ay), (ay, ax), ((ax + ay) * 0.95, np.abs(ax - ay) * 0.9)))
flare = np.full((128, 128, 4), 255.0); flare[..., 3] = 255 * np.clip(np.exp(-(rr / 0.3) ** 2) + rays, 0, 1) * np.clip((1 - rr) / 0.1, 0, 1)
Image.fromarray(flare.astype("uint8")).save(OUT + "fx/flare.png")

# --- The smith's hammer: every pixel is one pixel of the model. Parts as (left, top) and their rows of colours
ham = Image.new("RGBA", (16, 16)); iron = {"c": 0xBDC0C4, "a": 0x94979C, "e": 0x8A8D92, "d": 0x686B71, "k": 0x54575D, "b": 0x8C6A35, "n": 0x6E5026, "o": 0x50391A}
def part(left, top, *rows):
    for y, row in enumerate(rows):
        for x, c in enumerate(row): ham.putpixel((left + x, top + y), (*[int(v) for v in rgb(iron[c])], 255))
part(0, 0, "cccc", "aeaa", "dddk")   # block, side
part(4, 0, "caac", "eaac", "caec")   # block, top
part(8, 0, "ccc", "cae", "add")      # block, striking face
part(0, 4, "de")                     # narrow back, side
part(4, 4, "ea", "aa", "ea")         # narrow back, top
part(8, 4, "dda")                    # narrow back, end
part(12, 0, "b", "n", "b", "b", "n", "b", "n", "o", "n", "o")  # handle
part(13, 0, "n")                     # handle, end
ham.save(OUT + "fx/hammer.png")
