"""Drafts of SkyGlass's own sky (1.1.2027, docs/VISUAL-PLAN.md phase 1): four looks, each by day, evening and night. All of it is worked out from the
direction you look in, no pictures - the same sums go into the shader later.   python3 tools/dev/sky_drafts.py <out.png> [width]"""
import sys
from concurrent.futures import ProcessPoolExecutor
import numpy as np
from PIL import Image, ImageDraw, ImageFont

W = int(sys.argv[2]) if len(sys.argv) > 2 else 620
H, SS = W * 9 // 16, 2


def rgb(h): return np.array([int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)]) ** 2.2
def mix(a, b, t): return a + (b - a) * (t[..., None] if np.ndim(t) else t)
def step(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)
def unit(v): return v / np.linalg.norm(v, axis=-1, keepdims=True)
def hash2(x, y, s=0):
    v = np.sin(x * 127.1 + y * 311.7 + s * 74.7) * 43758.5453
    return v - np.floor(v)
def noise(x, y, s=0):
    i, j = np.floor(x), np.floor(y); u, v = x - i, y - j
    u, v = u * u * (3 - 2 * u), v * v * (3 - 2 * v)
    return (hash2(i, j, s) * (1 - u) + hash2(i + 1, j, s) * u) * (1 - v) + (hash2(i, j + 1, s) * (1 - u) + hash2(i + 1, j + 1, s) * u) * v
def fbm(x, y, n=4, s=0):
    a, o = .5, 0
    for k in range(n): o = o + a * noise(x, y, s + k); x, y, a = x * 2.03 + 7.1, y * 2.03 + 3.3, a * .5
    return o / (1 - .5 ** n)


def rays():
    y, x = np.mgrid[0:H * SS, 0:W * SS]
    x, y = (x + .5) / (W * SS) * 2 - 1, 1 - (y + .5) / (H * SS) * 2
    t = np.tan(np.radians(36)); p = np.radians(21)
    d = np.stack([x * t * 16 / 9, y * t, np.ones_like(x)], -1)
    return unit(np.stack([d[..., 0], d[..., 1] * np.cos(p) + d[..., 2] * np.sin(p), d[..., 2] * np.cos(p) - d[..., 1] * np.sin(p)], -1))


def at(az, el):
    az, el = np.radians(az), np.radians(el)
    return np.array([np.sin(az) * np.cos(el), np.sin(el), np.cos(az) * np.cos(el)])


def gradient(d, stops):
    """Evenly from one colour to the next, without a band where two meet."""
    h = np.clip(d[..., 1], 0, 1); xs = [a for a, _ in stops]; cs = np.stack([rgb(c) ** (1 / 2.2) for _, c in stops]); out = 0
    for o, w in ((-.09, .1), (-.045, .25), (0, .3), (.045, .25), (.09, .1)):
        out = out + w * np.stack([np.interp(np.abs(h + o), xs, cs[:, k]) for k in range(3)], -1)
    return out ** 2.2


def stars(d, many, size=.135, tint=True):
    p = d * 90; c = np.floor(p); out = np.zeros(d.shape)
    r = [hash2(c[..., 0] + c[..., 2] * 57, c[..., 1], k) for k in range(5)]
    q = unit(c + .3 + .4 * np.stack(r[:3], -1)) * 90
    g = np.exp(-((q - p) ** 2).sum(-1) / (size * (.5 + r[3])) ** 2) * (r[4] > 1 - many) * (.35 + .9 * r[3] ** 3)
    col = mix(rgb('a9c4ff'), rgb('ffe6d0'), r[3]) if tint else np.ones(3)
    return g[..., None] * col * step(.02, .3, d[..., 1])[..., None]


def disc(d, to, deg):
    """How far inside a disc (0 outside), and where on it."""
    r = np.radians(deg); a = np.arccos(np.clip((d * to).sum(-1), -1, 1))
    side = unit(np.cross(to, [0, 1, 0])); up = np.cross(side, to)
    return 1 - step(r * .965, r * 1.0, a), (d * side).sum(-1) / r, (d * up).sum(-1) / r, a


def glow(a, deg, k=1): return np.exp(-(a / np.radians(deg)) ** k)


def moon(img, d, to, deg, light, shade, halo, power=.35):
    m, x, y, a = disc(d, to, deg)
    img = img + rgb(halo) * (glow(a, deg * 2.4) * power)[..., None]
    lit = step(-.55, .5, -x * .75 + y * .65 + .25)
    spots = sum(1 - step(r * .8, r, np.hypot(x - a_, y - b)) for a_, b, r in ((-.3, .3, .24), (.25, -.1, .32), (-.2, -.45, .17), (.45, .48, .13)))
    body = mix(rgb(shade), rgb(light), lit) * (1 - .17 * np.clip(spots, 0, 1))[..., None]
    return mix(img, body, m)


def sun(img, d, to, deg, core, halo, near=2.2, far=14, power=.5):
    m, x, y, a = disc(d, to, deg)
    img = img + rgb(halo) * (glow(a, deg * near) * power + glow(a, far) * power * .45)[..., None]
    return mix(img, rgb(core) * (1.05 - .12 * np.hypot(x, y)[..., None]), m)


def plane(d, k=.16): return d[..., 0] / (d[..., 1] + k), d[..., 2] / (d[..., 1] + k)


def veils(d, s, amount, scale=.55):
    x, y = plane(d); n = fbm(x * scale + .8 * fbm(x * .5, y * .5, 3, s + 9), y * scale * 2.6, 4, s)
    return step(.48, .86, n) * step(.03, .24, d[..., 1]) * amount


CLOUDS = [(-36, 21, 1.15, 1), (5, 13.5, .95, 2), (43, 23, 1.2, 3), (-15, 37, .8, 4), (21, 45, .7, 5), (-50, 9, .8, 6), (33, 8.5, .6, 7)]


def puffs(d, to):
    """Round clouds with a flat foot in three tones: how much cloud, and how much of it the light reaches."""
    A = np.zeros(d.shape[:2]); B, C = A.copy(), A.copy()
    for a, e, size, seed in CLOUDS:
        a, e = np.radians(a), np.radians(e); z = d[..., 0] * np.sin(a) * .35 + d[..., 2] * (1 - .35 * (1 - np.cos(a))); z = np.where(z > .05, z, .05)  # upright in front of you
        x, y = (d[..., 0] / z - np.tan(a) * .95) * 57 / size, (d[..., 1] / z - np.tan(e) / np.cos(a) ** .5) * 57 / size; rnd = np.random.default_rng(seed)
        balls = [(px, 1.0 + rnd.uniform(-.2, .5) + 2.3 * np.exp(-(px / 5.5) ** 2), 1.9 + 2.0 * np.exp(-(px / 5.5) ** 2) + rnd.uniform(-.3, .3)) for px in np.linspace(-9.5, 9.5, 8) + rnd.uniform(-.6, .6, 8)]
        def inside(u, v, less): return -np.log(sum(np.exp(-2.2 * (np.hypot(u - p, v - q) - (k - less))) for p, q, k in balls)) / 2.2
        foot = step(-.55, -.25, y); lx = -.5 if to[0] < .2 else .55
        a0 = (1 - step(-.12, .12, inside(x, y, 0))) * foot
        b0 = (1 - step(-.14, .14, inside(x - lx, y - .75, .55))) * step(.3, .9, y); c0 = (1 - step(-.16, .16, inside(x - 1.5 * lx, y - 1.5, 1.25))) * step(1.2, 2, y)
        B, C = B * (1 - a0) + b0 * a0, C * (1 - a0) + c0 * a0; A = np.maximum(A, a0)
    return A, B, C


def aurora(d, s, low, high, power):
    """Three wide curtains: a clear waving foot, rays that rise from it and fade. Each is one look at the height over its foot - nothing is walked through."""
    az, el = np.arctan2(d[..., 0], d[..., 2]), np.arcsin(np.clip(d[..., 1], -1, 1)); out = np.zeros(d.shape)
    for k, (foot, wave, tall, much) in enumerate(((.235, .075, .30, 1.), (.42, .10, .34, .6), (.155, .035, .16, .4))):
        q = az * (1 + .25 * k) + k * 2.1 + s
        h = el - foot - wave * (np.sin(q * 2.3) + .55 * np.sin(q * 4.7 + 1.3)) - .012 * np.sin(q * 15)
        fine = noise(q * 46, 0 * q + k, s + k) * .55 + noise(q * 17, 0 * q + k, s + 3 + k) * .45
        up = np.clip(h, 0, None) / (tall * (.45 + .9 * noise(q * 7, 0 * q, s + 8 + k)))
        light = step(-.012, .022, h) * np.exp(-2.6 * up) * (.45 + .75 * fine) * step(.22, .62, noise(q * 1.9 + 4, 0 * q, s + 5 + k))
        out += (light * much)[..., None] * mix(rgb(low), rgb(high), step(.12, .95, up))
    return out * power


def nebula(d, s, colours, power):
    u = d @ unit(np.array([.55, .62, -.25])); v = d @ unit(np.array([.7, -.35, .6])); w = d @ unit(np.array([-.3, .6, .75]))
    band = np.exp(-(u / .34) ** 2); n = fbm(v * 2.6 + 4, w * 2.6 + u * 2, 5, s); m = fbm(v * 4 + 1, w * 4 - u * 3, 4, s + 20)
    a = band * step(.3, .8, n); col = mix(mix(rgb(colours[0]), rgb(colours[1]), step(.3, .62, m)), rgb(colours[2]), step(.6, .85, n))
    return col * (a * power)[..., None], band


SUN, LOW, MOON = at(24, 33), at(14, 5.5), at(25, 32)


def look(kind, when, d):
    hor = np.exp(-np.clip(d[..., 1], 0, 1) / .09)
    if kind == 'A':  # glass: hardly more than light
        if when == 0: return sun(gradient(d, [(0, 'bfe0f5'), (.28, '6fb2e8'), (.9, '2f6fc4')]), d, SUN, 3.1, 'fffaf0', 'fff0d2', power=.35) + (veils(d, 4, .22))[..., None] * .55
        if when == 1: return sun(gradient(d, [(0, 'ffb98a'), (.13, 'e88a93'), (.38, '7e6bb0'), (.95, '2c3568')]), d, LOW, 3.6, 'fff0dc', 'ff9a5c', far=20, power=.55) + veils(d, 4, .2)[..., None] * rgb('ffb4a0')
        return moon(gradient(d, [(0, '2b3a5e'), (.25, '18233f'), (.9, '0a1020')]) + stars(d, .035), d, MOON, 3.4, 'eef3ff', '93a3c4', '7f9be0', .22)
    if kind == 'B':  # soft: large calm clouds
        to = (SUN, LOW, MOON)[when]
        img = (gradient(d, [(0, 'cfeaf6'), (.3, '7cc3ee'), (.95, '3c86d2')]), gradient(d, [(0, 'ffcf9a'), (.14, 'f59a8e'), (.42, '9a6fb5'), (.95, '3a3f7d')]), gradient(d, [(0, '31466f'), (.3, '1d2b50'), (.95, '0e1530')]))[when]
        if when == 2: img = moon(img + stars(d, .03), d, to, 4.2, 'f6f2e4', 'a9a9c0', '8fa8e8', .25)
        else: img = sun(img, d, to, 3.8, 'fff6dc', 'ffe2a8' if when == 0 else 'ff9c5e', power=.4 if when == 0 else .55, far=18)
        a, b, c = puffs(d, to); t = (('a9cbe6', 'dcecf7', 'ffffff'), ('96669c', 'e08a92', 'ffcaa4'), ('26365f', '384b7c', '5a6fa3'))[when]
        return mix(img, mix(mix(rgb(t[0]), rgb(t[1]), b), rgb(t[2]), c), a * .96)
    if kind == 'C':  # aurora: dark and clear, colour that moves slowly
        if when == 0: return sun(gradient(d, [(0, 'a8e0dc'), (.25, '4fa6cf'), (.9, '1f4f97')]), d, SUN, 3, 'ffffff', 'dffcff', power=.33) + veils(d, 8, .5, .4)[..., None] * rgb('c9f6f0') * .6
        if when == 1: return sun(gradient(d, [(0, 'f7a58c'), (.11, 'b96f9c'), (.34, '43508f'), (.95, '131f48')]), d, LOW, 3.2, 'ffe9dc', 'ff8f78', power=.45, far=17) + stars(d, .02) * .5 + aurora(d, 1.2, '3fd9b4', '8a6bff', .3)
        return moon(gradient(d, [(0, '163a4a'), (.22, '0f2138'), (.9, '060b1a')]) + stars(d, .06) + aurora(d, 1.2, '37e6b0', '8f5cff', .95), d, at(30, 34), 2.7, 'eafcff', '86a9b8', '6fd8d0', .18)
    img = (gradient(d, [(0, 'c9c6f2'), (.28, '7f8fe0'), (.95, '3a3f9e')]), gradient(d, [(0, 'ff9f8f'), (.13, 'c763a0'), (.4, '5b3c96'), (.95, '1b1745')]), gradient(d, [(0, '2f2456'), (.25, '171338'), (.9, '070714')]))[when]  # cosmos
    neb, band = nebula(d, 31, ('6a4dff', 'd958c8', '7fe3ff'), (.13, .32, .62)[when]); img = img + neb + stars(d, (.0, .03, .075)[when]) * (1 + band[..., None])
    if when < 2: img = sun(img, d, (at(-24, 30), LOW)[when], 2.8, 'fff7ee', ('ffe6ff', 'ff8f9a')[when], power=.38)
    to = at(24, 33); R = (8.5, 8.5, 9.5)[when]; m, x, y, a = disc(d, to, R); fade = (.5, .75, 1)[when]
    lit = step(-.6, .75, -x * .8 + y * .5); bands = step(.45, .55, noise(y * 5 + x * .6 + .25 * np.sin(x * 3), 0 * x, 77))
    body = mix(rgb('2b2560'), mix(rgb('7f78d8'), rgb('b7a6f2'), bands), lit)
    rx, ry = x * .94 + y * .34, (-x * .34 + y * .94) / .27; q = np.hypot(rx, ry)
    ring = step(1.3, 1.34, q) * (1 - step(1.95, 2.0, q)) * (1 - .55 * step(.6, .7, noise(q * 9, 0 * q, 5))) * .8
    img = img + rgb('8f7cff') * (glow(a, R * 1.5) * .12)[..., None]
    img = mix(img, rgb('cfc4ff'), ring * fade * (ry > 0) * .7); img = mix(img, body, m * fade)
    return mix(img, rgb('e6deff'), ring * fade * (ry <= 0) * .85)


ICE = {  # his wish: the light blue of a clear day, mixed with a deep cold evening blue; no clouds, no stars
    'E': (((0, 'd6f0f8'), (.12, 'a5dcee'), (.36, '5fb2d8'), (.95, '2a6ca6')), ((0, 'ffd9c2'), (.1, 'e6b4b8'), (.32, '7196c2'), (.95, '23507f')), ((0, '6f9dbb'), (.14, '41688d'), (.42, '213f63'), (.95, '10233f'))),
    'F': (((0, 'c4e8f3'), (.12, '86c6de'), (.36, '3f88b4'), (.95, '163f6b')), ((0, 'f6cdb9'), (.1, 'c89aa9'), (.32, '4d6f9b'), (.95, '14325a')), ((0, '517f9f'), (.14, '2c4d70'), (.42, '152a47'), (.95, '0a1629'))),
    'G': (((0, 'a9d8e8'), (.12, '5f9fbe'), (.36, '27587f'), (.95, '0c223f')), ((0, 'e0b3a6'), (.1, '9c7c92'), (.32, '31486e'), (.95, '0b1a34')), ((0, '37607f'), (.14, '1c3552'), (.42, '0e1c32'), (.95, '060d1a'))),
}


def ice(kind, when, d):
    img = gradient(d, ICE[kind][when]); to = (SUN, LOW, MOON)[when]
    el = np.arcsin(np.clip(d[..., 1], -1, 1)); az = np.arctan2(d[..., 0], d[..., 2])  # one thin edge of light low in the sky, as of a far world
    h = el - .1 - .035 * np.cos(az * 1.3 - .5); near = np.exp(-((az - .38) / .75) ** 2)
    edge = (np.exp(-(h / .013) ** 2) * .3 + np.exp(-np.clip(-h, 0, 9) / .05) * (h < 0) * .3 + np.exp(-np.clip(h, 0, 9) / .02) * (h >= 0) * .22) * near
    img = img + edge[..., None] * rgb(('e9fbff', 'ffd9c8', 'a9dcf5')[when]) * (.5, .5, .42)[when]
    if when < 2: return sun(img, d, to, 2.7, 'fffdf8', ('7cc8f2', 'ff9f86')[when], near=2.4, far=16, power=(.5, .4)[when])
    return moon(img, d, to, 2.9, 'eef7ff', '8fa9c2', '5fa6d8', .22)


def ground(img, when, seed):
    """Two rows of blocks in front, so the sky is seen as in the game."""
    h, w = img.shape[:2]; yy = np.arange(h)[:, None]
    for k, (n, base, amp, dark) in enumerate(((46, .855, .07, .55), (26, .93, .075, .25))):
        cols = (np.arange(w) * n // w); top = (base - amp * np.round(6 * fbm(cols * .17, cols * 0 + k * 9., 3, seed)) / 6 + .02) * h
        c = mix(img[int(h * .8)].mean(0), rgb(('4a5f58', '3a3348', '141b2a')[when]), 1 - dark * .6) * (1 - .35 * k)
        m = yy >= top; rim = m & (yy < top + h * .007)
        img[m] = np.broadcast_to(c, img.shape)[m]; img[rim] = np.broadcast_to(c * 1.5, img.shape)[rim]
    return img


def one(a):
    kind, when = a; img = ground((ice if kind in ICE else look)(kind, when, rays()), when, 3)
    img = np.clip(img, 0, None); img = np.where(img > .8, .8 + .2 * (1 - np.exp(-(img - .8) / .2)), img)
    img = img.reshape(H, SS, W, SS, 3).mean((1, 3)) ** (1 / 2.2) * 255 + np.random.default_rng(1).random((H, W, 1)) - .5
    return Image.fromarray(np.clip(img, 0, 255).astype('uint8'))


if __name__ == '__main__':
    N = [('E', 'Hell'), ('F', 'Mitte'), ('G', 'Tief')] if 'ice' in sys.argv else [('A', 'Glas'), ('B', 'Weich'), ('C', 'Aurora'), ('D', 'Kosmos')]; jobs = [(k, w) for k, _ in N for w in range(3)]
    with ProcessPoolExecutor(4) as ex: pics = list(ex.map(one, jobs))
    L, T, G = 46, 44, 10; S = Image.new('RGB', (L + 3 * (W + G), T + len(N) * (H + G)), (18, 20, 26)); g = ImageDraw.Draw(S)
    import subprocess
    font = ImageFont.truetype(subprocess.run(['fc-match', '-f', '%{file}', 'sans:bold'], capture_output=True, text=True).stdout, 24)
    for i, t in enumerate(('Tag', 'Abend', 'Nacht')): g.text((L + i * (W + G) + W // 2, T // 2), t, (225, 230, 240), font, 'mm')
    for i, p in enumerate(pics): S.paste(p, (L + i % 3 * (W + G), T + i // 3 * (H + G)))
    for i, (k, n) in enumerate(N):
        t = Image.new('RGB', (H, L), (18, 20, 26)); ImageDraw.Draw(t).text((H // 2, L // 2), f'{k}  {n}', (225, 230, 240), font, 'mm'); S.paste(t.rotate(90, expand=True), (0, T + i * (H + G)))
    S.save(sys.argv[1])
