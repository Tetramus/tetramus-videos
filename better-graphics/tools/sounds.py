"""Makes the furnace sounds from noise and sine waves: python3 tools/sounds.py (needs numpy and ffmpeg)."""
import os, subprocess
import numpy as np

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../src/main/resources/assets/bettergraphics/sounds/")
os.makedirs(OUT, exist_ok=True)
R = 44100
rng = np.random.default_rng(26)
t_ = lambda d: np.arange(int(d * R)) / R

def band(x, low, high):
    f = np.fft.rfft(x); q = np.fft.rfftfreq(len(x), 1 / R)
    return np.fft.irfft(f / (1 + (low / np.maximum(q, 1)) ** 4) / (1 + (q / high) ** 4), len(x))

def noise(d, low, high):
    x = band(rng.standard_normal(int(d * R)), low, high)
    return x / abs(x).max()

def put(out, at, x, gain=1.0):
    i = int(at * R); x = x[:max(0, len(out) - i)]
    out[i:i + len(x)] += x * gain

def bell(f, d, decay, partials=((1, 1), (2.01, .5), (2.99, .22), (4.2, .16), (5.4, .09))):
    t = t_(d)
    return sum(g * np.sin(2 * np.pi * f * k * t) * np.exp(-t * decay * (0.7 + 0.3 * k)) for k, g in partials) * np.minimum(1, t / .003)

def save(name, x, peak=.8):
    end = min(len(x), int(.04 * R)); x = x.copy(); x[-end:] *= np.linspace(1, 0, end)
    x = np.tanh(x / abs(x).max() * 1.2); x = x / abs(x).max() * peak
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "s16le", "-ar", str(R), "-ac", "1", "-i", "-", "-c:a", "libvorbis", "-q:a", "5",
                    "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact", OUT + name + ".ogg"],
                   input=(x * 32767).astype("<i2").tobytes(), check=True)

def crackle(d, rate):
    """Fire: a low rumble with many short snaps."""
    t = t_(d); x = noise(d, 60, 420) * .22 * (1 + .4 * np.sin(2 * np.pi * 3.1 * t) * np.sin(2 * np.pi * 1.3 * t)) + noise(d, 600, 2600) * .05
    for at in np.sort(rng.uniform(0, d, int(rate * d))):
        n = rng.uniform(.004, .022); k = t_(n * 4)
        put(x, at, noise(n * 4, rng.uniform(900, 2200), 9000) * np.exp(-k / n * 2.5), rng.uniform(.08, .6) ** 1.5)
    return x

# --- Furnace
t = t_(.32); x = noise(.32, 120, 900) * np.exp(-t * 26) + .7 * np.sin(2 * np.pi * (150 * t - 110 * t * t)) * np.exp(-t * 20)
put(x, .05, bell(1900, .25, 26), .1); put(x, .11, noise(.1, 800, 5000) * np.exp(-t_(.1) * 50), .25); save("furnace_put", x, .7)

x = np.zeros(int(.55 * R))  # lumps of coal tumbling in
for at, g in ((0, 1), (.07, .6), (.13, .75), (.21, .4), (.27, .3)):
    k = t_(.14); put(x, at, (noise(.14, 250, 2600) + .6 * np.sin(2 * np.pi * rng.uniform(190, 300) * k)) * np.exp(-k * 42), g)
save("furnace_fuel", x, .75)

d = 1.3; t = t_(d); whoosh = noise(d, 90, 1400) * np.minimum(1, t / .12) * np.exp(-np.maximum(0, t - .12) * 3.6)
save("furnace_ignite", whoosh + .7 * np.sin(2 * np.pi * (70 * t + 8 * np.exp(-t * 6))) * np.minimum(1, t / .06) * np.exp(-t * 4) + .7 * crackle(d, 26) * np.minimum(1, t / .3))

d = 3.0; x = crackle(d, 17); t = t_(d); save("furnace_fire", x * np.minimum(1, t / .35) * np.minimum(1, (d - t) / .6), .6)
