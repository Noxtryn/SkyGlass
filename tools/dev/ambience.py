"""The air of the islands (sound/Ambience): seven quiet loops, worked out from noise, nothing recorded.
  python3 tools/dev/ambience.py [sample.mp3]
Everything is drawn on a circle of LENGTH seconds, so the end runs into the beginning without a seam. No melody, little below 120 Hz."""
import os, subprocess, sys, zlib
import numpy as np
RATE, LENGTH = 48000, 20
N = RATE * LENGTH
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources', 'assets', 'skyglass', 'sounds')
HZ = np.fft.rfftfreq(N, 1 / RATE)
T = np.arange(N) / RATE


def bump(centre, octaves):
    """A soft hill around one pitch."""
    return np.exp(-(np.log2(np.maximum(HZ, 1) / centre) / octaves) ** 2)


def noise(shape, same=.35):
    """Two ears that share a part of what they hear."""
    a, b, c = (np.fft.rfft(rng.standard_normal(N)) for _ in range(3))
    x = np.stack([np.fft.irfft((np.sqrt(same) * c + np.sqrt(1 - same) * e) * shape, N) for e in (a, b)])
    return x / x.std()


def swell(slow, low, ears=True):
    """Gusts: between low and 1, a few times in the loop, a little different in each ear."""
    def one():
        x = sum(rng.normal() / k ** .5 * np.cos(2 * np.pi * (k * T / LENGTH + rng.random())) for k in range(1, slow + 1))
        x = (x - x.min()) / (x.max() - x.min()); return low + (1 - low) * x ** 1.4
    a = one(); return np.stack([a, .6 * a + .4 * one()]) if ears else a


def drops(count, make):
    """Small things at chance moments, wrapped around the end."""
    x = np.zeros((2, N))
    for _ in range(count):
        d = make(); p = rng.uniform(.25, .75); at = rng.integers(N); i = (at + np.arange(len(d))) % N
        x[0, i] += d * np.sqrt(1 - p); x[1, i] += d * np.sqrt(p)
    return x


def echo(x, length, bright):
    """The room, around the circle as well."""
    m = int(length * RATE); t = np.arange(m) / RATE; out = np.zeros_like(x)
    for e in (0, 1):
        r = np.zeros(N); r[:m] = rng.standard_normal(m) * np.exp(-t / length * 6) * (1 - np.exp(-t / .03))
        f = np.fft.rfft(r) * bump(bright, 1.6); out[e] = np.fft.irfft(np.fft.rfft(x[e]) * f, N)
    return out / (out.std() + 1e-9)


def crackle():
    n = int(rng.uniform(.002, .010) * RATE); return rng.standard_normal(n) * np.exp(-np.arange(n) / n * 6) * rng.uniform(.15, 1) ** 2


def drip():
    n = int(.09 * RATE); t = np.arange(n) / RATE; f = rng.uniform(900, 1700); return np.sin(2 * np.pi * (f * t + 1800 * t * t)) * np.exp(-t * 60) * (1 - np.exp(-t * 2500)) * rng.uniform(.3, 1)


def tick():
    n = int(.25 * RATE); t = np.arange(n) / RATE; f = rng.uniform(2600, 5200); return np.sin(2 * np.pi * f * t) * np.exp(-t * 28) * (1 - np.exp(-t * 900)) * rng.uniform(.2, 1)


AIR = {
    'wind': lambda: noise(bump(420, 1.1)) * swell(5, .25) + .35 * noise(bump(1500, .7)) * swell(7, .05),
    'cave': lambda: noise(bump(230, .8)) * swell(3, .55) + .18 * noise(bump(900, .8)) * swell(4, .2) + .55 * echo(drops(7, drip), 2.2, 1300),
    'ice': lambda: .8 * noise(bump(900, .8)) * swell(4, .2) + .5 * noise(bump(3200, .6)) * swell(6, .05) + .22 * echo(drops(9, tick), 1.8, 3500),
    'forest': lambda: .7 * noise(bump(3000, .9)) * swell(6, .12) + .55 * noise(bump(480, 1.0)) * swell(4, .3),
    'ember': lambda: noise(bump(260, .9)) * swell(4, .5) + .25 * noise(bump(1200, .9)) * swell(7, .1) + 1.0 * drops(260, crackle) * 1.6,
    'void': lambda: noise(bump(300, .5)) * swell(2, .45) + .45 * noise(bump(620, .25)) * swell(3, .1) + .12 * noise(bump(2400, .5)) * swell(4, .05),
    'water': lambda: .9 * noise(bump(700, .9)) * swell(6, .2) + .35 * noise(bump(2300, .8)) * swell(8, .05) + .15 * echo(drops(16, drip), .5, 1400),
}


def save(x, *args):
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 's16le', '-ar', str(RATE), '-ac', '2', '-i', '-', '-map_metadata', '-1', '-fflags', '+bitexact', *args],
                   input=np.clip(x.T * 32767, -32768, 32767).round().astype('<i2').tobytes(), check=True)


sample = []
for name, make in AIR.items():
    rng = np.random.default_rng(zlib.crc32(name.encode()))
    f = np.fft.rfft(make()); f *= 1 / (1 + (110 / np.maximum(HZ, 1)) ** 4)
    x = np.fft.irfft(f, N); x *= .085 / x.std(); x = np.tanh(x / .5) * .5
    e = (np.abs(np.fft.rfft(x)) ** 2).sum(0); seam = np.abs(x[:, 0] - x[:, -1]).max() / np.abs(np.diff(x)).max()
    print(f'{name:7} peak {np.abs(x).max():.2f}  under 150 Hz {100 * e[HZ < 150].sum() / e.sum():4.1f} %  centre {(HZ * e).sum() / e.sum():5.0f} Hz  seam {seam:.2f} of the largest step')
    save(x, '-c:a', 'libvorbis', '-q:a', '2', os.path.join(OUT, f'air_{name}.ogg'))
    cut = x[:, :6 * RATE].copy(); k = RATE // 2; cut[:, :k] *= np.linspace(0, 1, k); cut[:, -k:] *= np.linspace(1, 0, k); sample.append(cut)
if len(sys.argv) > 1: save(np.concatenate(sample, 1) * 1.6, '-c:a', 'libmp3lame', '-b:a', '192k', sys.argv[1])
