"""Makes assets/skyglass/sounds/tone_<pack>_<name>.ogg: SkyGlass's own sounds (sound/Tones). Synthesised here, no foreign sample.

  python tools/dev/tones.py [folder]      needs numpy and ffmpeg; the folder gets one mp3 a pack with all of it in a row

27.12.2026: four packs to choose from, after four takes of a single one were turned down. Neon: a sliding lead of the eighties with a big short
snare. Click: touch, steel and air, no melody, and the rave's drop for what is rare. Rave: hard techno. Choir: a cut choir over a dark piano. All in
C minor, so two that meet are in tune."""
import multiprocessing, os, subprocess, sys, zlib
import numpy as np

RATE, OVER = 48000, 2
FAST = RATE * OVER
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources', 'assets', 'skyglass', 'sounds')
rng = np.random.default_rng(7)


def note(name):
    """'F5', 'Ab4' -> Hz."""
    step = {'C': 0, 'D': 2, 'E': 4, 'F': 5, 'G': 7, 'A': 9, 'B': 11}[name[0]] - (name[1] == 'b')
    return 440 * 2 ** ((step - 9) / 12 + int(name[-1]) - 4)


def clock(n, at):
    t = np.arange(n) / FAST - at
    return np.clip(t, 0, None), t >= 0


def band(x, low, high):
    """Only what lies between two frequencies, with soft edges."""
    f = np.fft.rfft(x)
    hz = np.fft.rfftfreq(x.shape[-1], 1 / FAST)
    f *= 1 / np.sqrt(1 + (low / np.maximum(hz, 1)) ** 8) / np.sqrt(1 + (hz / high) ** 8)
    return np.fft.irfft(f, x.shape[-1])


def ears(pan):
    """-1 left .. 1 right, as loud wherever it is."""
    a = (pan + 1) * np.pi / 4
    return np.array([[np.cos(a)], [np.sin(a)]]) * np.sqrt(2)


def soft(u, attack):
    """A start without a click: half a cosine."""
    return .5 - .5 * np.cos(np.pi * np.clip(u / attack, 0, 1))


def saw(n, at, names, gain=1.0, length=.4, open_=5000, shut=700, close=.12, pan=0.0, attack=.004, voices=5, spread=9, glide=0):
    """Analogue saws, built from their overtones so nothing folds back: several a few cents apart, through a filter that falls from open_ to shut."""
    names, out = (names,) if isinstance(names, str) else names, np.zeros((2, n))
    u, on = clock(n, at)
    a = int(at * FAST)
    m = min(n - a, int((length * 1.6 + .03) * FAST))
    u = u[a:a + m]
    cut = shut + (open_ - shut) * np.exp(-u / close)
    env = np.exp(-u / length * 3.2) * soft(u, attack) * np.cos(np.pi / 2 * np.clip(u / u[-1], 0, 1) ** 6)
    for name in names:
        base = note(name)
        for v in range(voices):
            place = 0 if voices < 2 else 2 * v / (voices - 1) - 1
            f, x = base * 2 ** (place * spread / 1200), np.zeros(m)
            turn = 2 * np.pi * (f * u + rng.random() + (np.cumsum(f * (2 ** (glide * np.exp(-u * 40) / 12) - 1)) / FAST if glide else 0))
            for k in range(1, int(min(open_ * 2.2, 13000) / f) + 1):
                x += np.sin(k * turn) / k / np.sqrt(1 + (k * f / cut) ** 6)
            out[:, a:a + m] += x * env * ears(np.clip(pan + place * .55, -1, 1))
    return gain * out / np.sqrt(len(names) * voices)


def keys(n, at, names, gain=1.0, length=1.2, pan=0.0):
    """A dark felted piano: overtones a little too high as on a real string, two strings a note, the hammer only just heard."""
    names, out = (names,) if isinstance(names, str) else names, np.zeros((2, n))
    u, on = clock(n, at)
    for i, name in enumerate(names):
        f, x = note(name), np.zeros((2, n))
        for k in range(1, 15):
            fk = f * k * np.sqrt(1 + .0004 * k * k)
            if fk > 6000: break
            g = np.exp(-k * .42) * (1 if k % 7 else .3)
            for ear in (0, 1):
                x[ear] += g * (np.sin(2 * np.pi * fk * u) + .7 * np.sin(2 * np.pi * fk * (1.0006 + .0003 * ear) * u)) * np.exp(-u / length * (1.6 + .55 * k))
        out += x * ears(pan + (i / max(1, len(names) - 1) - .5) * .5 if len(names) > 1 else pan)
    hit = band(rng.standard_normal(n), 300, 1600) * np.exp(-u * 130) * .5
    return gain * (out / np.sqrt(len(names)) + hit) * soft(u, .002) * on


def kick(n, at, gain=1.0, drive=2.2, length=.13):
    """Short, dry and hard: more knock than boom."""
    u, on = clock(n, at)
    f = 62 + 130 * np.exp(-u * 55) + 900 * np.exp(-u * 520)
    x = np.tanh(drive * np.sin(2 * np.pi * np.cumsum(f * on) / FAST) * np.exp(-u / length * 2.6)) * on * soft(u, .0008)
    x = band(x, 58, 9000)
    return gain * np.stack([x, x])


def snap(n, at, gain=1.0, low=1300, high=7500, length=.05):
    """Fingers, not a drum kit: three grains a hair apart and out."""
    out = np.zeros((2, n))
    for i, (late, g) in enumerate(((0, .6), (.009, .7), (.019, 1))):
        u, on = clock(n, at + late)
        out += np.stack([band(rng.standard_normal(n), low, high) for _ in (0, 1)]) * g * np.exp(-u / (length if i == 2 else .004)) * on * soft(u, .0005)
    return gain * out * .4


def hat(n, at, gain=1.0, pan=0.0, length=.014):
    u, on = clock(n, at)
    return gain * .4 * band(rng.standard_normal(n), 6500, 13000) * np.exp(-u / length) * on * soft(u, .0004) * ears(pan)


def noise(n): return rng.standard_normal(n)
def thock(n, at, f=420, gain=1., length=.03, pan=0.):
    "a small hard body that is struck: a few modes that are gone at once"
    u, on = clock(n, at); x = 0
    for r, g, d in ((1, 1, 1), (1.83, .6, 1.5), (2.71, .45, 2.1), (4.3, .3, 3.2), (6.9, .16, 5)): x = x + g * np.sin(2*np.pi*f*r*u) * np.exp(-u/length*d)
    return gain * (x + .5 * band(noise(n), 1500, 9000) * np.exp(-u/.003)) * soft(u, .0004) * on * ears(pan)
def steel(n, at, gain=1., length=.12, pan=0., f=2300):
    "a lighter's lid"
    u, on = clock(n, at); x = 0
    for r, g, d in ((1, 1, 1), (1.51, .7, 1.3), (2.27, .5, 1.7), (3.13, .35, 2.4)): x = x + g * np.sin(2*np.pi*f*r*u + r) * np.exp(-u/length*3*d)
    return gain * .6 * (x + .7*band(noise(n), 3000, 12000)*np.exp(-u/.004)) * soft(u, .0004) * on * ears(pan)
def whoosh(n, at, length, lo, hi, gain=1., pan0=-.4, pan1=.4):
    "air that moves: noise through a band that travels"
    u, on = clock(n, at); p = np.clip(u/length, 0, 1); out = np.zeros((2, n)); e = np.sin(np.pi*p**.7)**2 * on * (p < 1)
    raw = noise(n)
    for i in range(8):
        f = lo*(hi/lo)**(i/7); g = np.exp(-((p*7 - i)/1.1)**2)
        out += band(raw, f*.75, f*1.3) * g * e
    a = (pan0 + (pan1-pan0)*p + 1)*np.pi/4
    return gain * out * np.stack([np.cos(a), np.sin(a)]) * 1.4
def boom(n, at, gain=1., length=.3):
    u, on = clock(n, at); x = np.tanh(1.8*np.sin(2*np.pi*np.cumsum((52 + 90*np.exp(-u*28))*on)/FAST))*np.exp(-u/length*2.6)*soft(u, .001)*on
    return gain*np.stack([x, x])
def tape(n, at, name, gain=1., length=.5, pan=0., slide=-5, wob=5):
    "a soft lead that slides into its note, eighties chorus on both sides"
    u, on = clock(n, at); out = np.zeros((2, n)); f = note(name)
    for ear, s in ((0, -1), (1, 1)):
        for v in (0, s):
            fr = f*2**((slide*np.exp(-u*26) + v*.10 + .05*np.sin(2*np.pi*wob*u + s)*np.clip(u*4, 0, 1))/12)
            ph = 2*np.pi*np.cumsum(fr*on)/FAST
            for m in range(1, 12): out[ear] += np.sin(m*ph)/m*(1 if m % 2 else .35)*np.exp(-(m-1)*(.18 + .5*np.clip(u/length, 0, 1)))
    return gain*.7*out*np.exp(-u/length*2.6)*soft(u, .006)*on*ears(pan)
def gate(n, at, gain=1., length=.17):
    "the snare of the eighties: big, then cut off"
    u, on = clock(n, at); x = np.sin(2*np.pi*(185*u + 5*(1-np.exp(-u*40))))*np.exp(-u*22)
    e = np.exp(-u*5)*(1/(1+np.exp(np.clip((u-length)*260, -60, 60))))
    return gain*np.stack([.7*x + .55*band(noise(n), 500, 9000)*e for _ in (0, 1)])*soft(u, .0006)*on
def acid(n, at, name, gain=1., length=.16, top=3800, bottom=350, close=.06, drive=2.5, slide=0, pan=0., q=5):
    u, on = clock(n, at); f = note(name); cut = bottom + (top-bottom)*np.exp(-u/close)
    ph = 2*np.pi*np.cumsum(f*2**(slide*np.exp(-u*30)/12)*on)/FAST; x = np.zeros(n)
    for m in range(1, int(9000/f)): r = m*f/cut; x += np.sin(m*ph)/m*(1/np.sqrt(1 + r**6) + q*np.exp(-((r-1)/.16)**2)*.5)
    return gain*np.tanh(drive*x*.6)*np.exp(-u/length*2.8)*soft(u, .0015)*on*ears(pan)
def rumble(n, at, gain=1., length=.16):
    "a kick of hard techno, short: clipped, its tail cut"
    u, on = clock(n, at); x = np.tanh(6*np.sin(2*np.pi*np.cumsum((58 + 190*np.exp(-u*48) + 1500*np.exp(-u*600))*on)/FAST)*np.exp(-u/length*1.7))
    x = band(x, 62, 8000)*soft(u, .0006)*on/(1+np.exp((u-length*1.5)*160))
    return gain*np.stack([x, x])
def voice(n, at, names, gain=1., length=.5, vowel='ah', attack=.015):
    "a cut choir: voices from overtones and the formants of a mouth"
    F = {'ah': ((730, 1, 90), (1090, .55, 110), (2440, .30, 170), (3400, .16, 250)), 'oh': ((450, 1, 80), (800, .5, 100), (2830, .12, 170), (3500, .08, 250))}[vowel]
    u, on = clock(n, at); out = np.zeros((2, n))
    for i, name in enumerate(names):
        for v in (-1, 0, 1):
            f = note(name)*2**(v*.09/12); ph = 2*np.pi*(f*u + .012*np.sin(2*np.pi*(5.1+.3*v)*u)*f/60) + v; x = np.zeros(n)
            for m in range(1, int(5000/f)):
                g = sum(a/(1+((m*f-c0)/bw)**2) for c0, a, bw in F) + .05
                x += g*np.sin(m*ph + m*m)/m**.35
            out += x*ears(v*.6)
    return gain*out/np.sqrt(len(names)*3)*np.exp(-u/length*2.6)*soft(u, attack)*on

def hall(x, gain, length=1.0, bright=6500):
    """A clear wide room behind it, without the low end."""
    m = int(length * FAST)
    t = np.arange(m) / FAST
    out, size, dry = np.zeros_like(x), x.shape[1] + m, band(x, 320, 12000)
    for ear in (0, 1):
        tail = band(rng.standard_normal(m), 350, bright) * np.exp(-t / length * 6.2) * soft(t - .012, .05) * (t > .012)
        tail /= np.sqrt((tail ** 2).sum())
        out[ear] = np.fft.irfft(np.fft.rfft(dry[ear], size) * np.fft.rfft(tail, size), size)[:x.shape[1]]
    return x + gain * out


def make(length, peak, *parts, room=0.0, wide=1.0):
    n = int(length * FAST)
    x = sum(p[0](n, *p[1:]) for p in parts)
    if room: x = hall(x, room, wide)
    f = np.fft.rfft(x)[:, :int(length * RATE) // 2 + 1]
    hz = np.fft.rfftfreq(int(length * RATE), 1 / RATE)
    up, air = (hz / 2200) ** 2, (hz / 7000) ** 2
    f *= (1 + 1.1 * up / (1 + up) + .9 * air / (1 + air)) * (1 - .38 / (1 + ((hz - 330) / 160) ** 2))  # clear at the top, no mud in the middle
    x = np.fft.irfft(f, int(length * RATE)) / OVER
    x = np.tanh(1.5 * x / np.abs(x).max())  # the same glue on every one
    x = x / np.abs(x).max()
    end = int(min(.25, length / 2.5) * RATE)
    x[:, -end:] *= np.cos(np.linspace(0, np.pi / 2, end)) ** 2
    return x / np.abs(x).max() * peak


w, k, o, c, h = saw, keys, kick, snap, hat
q, r = 60 / 140, 60 / 160  # a quarter of the slow ones, and of the rave
# what you hear a hundred times a day is short and quiet, what calls you is not
PACKS = {
 'click': {  # touch and air, no melody
  'on': lambda: make(.16, .30, (thock, 0, 480, .7, .014, -.1), (thock, .04, 760, 1, .016, .1)),
  'off': lambda: make(.16, .28, (thock, 0, 760, .7, .014, .1), (thock, .04, 440, 1, .018, -.1)),
  'close': lambda: make(.30, .24, (thock, 0, 340, .8, .025), (whoosh, .01, .20, 4000, 400, .7, .4, -.4)),
  'glint': lambda: make(.8, .30, (steel, 0, .6, .22, -.5, 1050), (steel, .07, .7, .28, .5, 1400), (steel, .14, .8, .42, 0, 1570), room=.22, wide=.8),
  'news': lambda: make(.5, .46, (thock, 0, 520, .9, .03, -.2), (thock, .10, 780, 1, .035, .2), (steel, .10, .35, .12, .2, 2600), room=.12, wide=.4),
  'no': lambda: make(.24, .34, (thock, 0, 260, 1, .03), (thock, .08, 200, 1, .035)),
  'tick': lambda: make(.05, .26, (thock, 0, 900, 1, .008)),
  'open': lambda: make(.34, .28, (whoosh, 0, .20, 500, 5000, .8), (thock, .15, 340, .9, .03)),
  'pick': lambda: make(.22, .34, (thock, 0, 560, .9, .02, -.2), (thock, .055, 840, 1, .022, .2)),
  'ready': lambda: make(.6, .5, (steel, 0, 1, .10, -.2), (thock, .09, 300, 1, .04, .1), (boom, .09, .5, .16), room=.10, wide=.4),
  'done': lambda: make(1.0, .58, (whoosh, 0, .24, 300, 6000, .7, 0, 0), (boom, .22, .9, .32), (steel, .22, .8, .30, .1), (thock, .22, 240, .8, .05), room=.22, wide=.9),
  'alert': lambda: make(.7, .52, *[x for i in range(3) for x in ((steel, i*.12, .9, .05, 0, 1700), (thock, i*.12, 620, 1, .025))], room=.06, wide=.3),},
 'neon': {  # the eighties: a sliding lead, big short snare
  'on': lambda: make(.26, .24, (tape, 0, 'G5', .7, .09, -.1, 0), (tape, .055, 'C6', 1, .15, .1, -2), room=.08, wide=.3),
  'off': lambda: make(.24, .22, (tape, 0, 'C6', .7, .08, .1, 0), (tape, .055, 'G5', 1, .14, -.1, 2), room=.08, wide=.3),
  'close': lambda: make(.34, .20, (tape, 0, 'C5', 1, .2, 0, 7), room=.12, wide=.4),
  'glint': lambda: make(1.1, .36, *[(tape, i*q/4, m, .6 + .1*i, .4, .45*(-1)**i, 0) for i, m in enumerate(('G5', 'C6', 'Eb6', 'G6'))], room=.34, wide=1.1),
  'news': lambda: make(.9, .46, (tape, 0, 'Eb5', .8, .25, -.25, 0), (tape, q/3, 'Bb5', 1, .5, .25, -5), room=.26, wide=.9),
  'no': lambda: make(.36, .28, (tape, 0, 'Eb4', .9, .12, 0, 0), (tape, .09, 'C4', 1, .2, 0, 3), room=.06, wide=.3),
  'tick': lambda: make(.05, .20, (tape, 0, 'C6', 1, .03, 0, 0)),
  'open': lambda: make(.5, .20, (tape, 0, 'C5', 1, .32, 0, -12), room=.24, wide=.8),
  'pick': lambda: make(.36, .32, (tape, 0, 'G5', .8, .12, -.2, 0), (tape, .08, 'C6', 1, .22, .2, -2), room=.14, wide=.5),
  'ready': lambda: make(.95, .52, (gate, 0, .8), (tape, 0, 'G5', .7, .3, -.2, -4), (tape, 0, 'C5', .7, .5, .2, 0), (tape, q/2, 'C6', .9, .5, .1, -5), room=.26, wide=.9),
  'done': lambda: make(1.9, .58, (tape, 0, 'Eb5', .8, .25, -.2, 0), (tape, q/2, 'G5', .8, .25, .2, 0), (gate, q, .9), (w, q, ('C3', 'G3', 'Eb4', 'Bb4'), .9, 1.0, 2600, 500, .4, 0, .01), (tape, q, 'Bb5', 1, 1.0, 0, -3), room=.36, wide=1.5),
  'alert': lambda: make(.9, .54, (tape, 0, 'C6', 1, .16, -.1, -7), (gate, q/2, .7, .10), (tape, q/2, 'C6', 1, .16, .1, -7), (tape, q, 'Eb6', 1, .3, 0, -7), room=.14, wide=.6),
  'rare': lambda: make(3.4, .60, *[x for i, m, bass in ((0, 'G5', 'Ab2'), (1, 'Bb5', 'Bb2')) for x in ((o, i*q, .7), (gate, (i+.5)*q, .6, .12), (tape, i*q, m, .9, .3, .1, -5), (w, i*q, (bass, bass[:-1]+'3'), .8, .25, 1800, 400, .1))],
     (o, 2*q, .8), (gate, 2*q, .9), (w, 2*q, ('C3', 'G3', 'Eb4', 'G4', 'D5'), 1.1, 1.8, 4200, 500, .6, 0, .01, 5, 12), (tape, 2*q, 'C6', 1.1, 1.0, 0, -5), (tape, 3*q, 'D6', .7, .5, -.3, 0), (tape, 3.5*q, 'G6', .7, 1.2, .3, -5), room=.46, wide=1.9)},
 'rave': {  # hard techno
  'on': lambda: make(.20, .24, (acid, 0, 'G4', .8, .05, 2600, 600, .03, 2, 0, -.1), (acid, .05, 'C5', 1, .09, 4200, 700, .03, 2, 0, .1)),
  'off': lambda: make(.20, .22, (acid, 0, 'C5', .8, .05, 2600, 600, .03, 2, 0, .1), (acid, .05, 'G4', 1, .09, 2000, 400, .03, 2, 0, -.1)),
  'close': lambda: make(.26, .20, (acid, 0, 'C4', 1, .15, 2600, 300, .05, 2), room=.08, wide=.3),
  'glint': lambda: make(.9, .36, *[(acid, i*r/4, m, .6 + .1*i, .10, 3500 + 800*i, 700, .05, 1.6, 0, .4*(-1)**i) for i, m in enumerate(('C5', 'G5', 'Eb5', 'C6', 'G5', 'Eb6'))], room=.26, wide=.9),
  'news': lambda: make(.7, .46, (w, 0, ('G4', 'C5'), .8, .13, 6000, 900, .05, 0, .002, 7, 14), (w, r/2, ('Bb4', 'Eb5'), 1, .28, 7000, 900, .09, 0, .002, 7, 14), (h, r/4, .5), room=.18, wide=.6),
  'no': lambda: make(.28, .30, (acid, 0, 'Eb4', 1, .07, 1700, 400, .03, 3), (acid, .08, 'C4', 1, .12, 1500, 380, .04, 3)),
  'tick': lambda: make(.05, .20, (h, 0, 1, 0, .010), (thock, 0, 700, .4, .006)),
  'open': lambda: make(.36, .28, (acid, 0, 'C4', 1, .26, 400, 3800, .10, 2), room=.12, wide=.4),
  'pick': lambda: make(.26, .32, (acid, 0, 'C5', .9, .07, 4500, 700, .03, 2, 0, -.2), (acid, .07, 'Eb5', 1, .12, 5500, 700, .04, 2, 0, .2), room=.08, wide=.3),
  'ready': lambda: make(.7, .54, (rumble, 0, .8, .10), (w, r/2, ('C4', 'G4', 'C5', 'Eb5'), 1.2, .28, 9000, 900, .09, 0, .002, 7, 16, 3), room=.18, wide=.6),
  'done': lambda: make(1.5, .58, *[(acid, i*r/4, m, .7, .09, 3000 + 700*i, 500, .04, 2.5, 0, .3*(-1)**i) for i, m in enumerate(('C4', 'C4', 'Eb4', 'G4'))], (rumble, 0, .6, .09), (rumble, r, 1, .13), (w, r, ('C3', 'G3', 'C4', 'Eb4', 'G4', 'C5'), 1.3, .9, 8500, 700, .25, 0, .003, 7, 17), room=.28, wide=1.1),
  'alert': lambda: make(.8, .54, *[(w, i*r/2, ('C5', 'Gb5', 'C6'), 1, .13, 9000, 1200, .06, 0, .002, 5, 16, 5) for i in range(3)], (rumble, r, .4, .08), room=.10, wide=.4),
  'rare': lambda: make(3.0, .60, *[(rumble, i*r, .9, .11) for i in range(3)], *[(w, (i+.5)*r, ('C4', 'G4', 'C5', m), 1, .13, 6000 + 1500*i, 800, .06, 0, .002, 7, 16, 2) for i, m in enumerate(('Eb5', 'F5', 'G5'))],
     (whoosh, 0, 3*r, 400, 10000, .5, -.6, .6), (rumble, 3*r, 1.1, .15), (w, 3*r, ('C3', 'G3', 'C4', 'Eb4', 'G4', 'C5', 'G5'), 1.6, 1.6, 10000, 700, .45, 0, .003, 7, 18), (c, 3*r, .5), room=.34, wide=1.6)},
 'choir': {  # a cut choir, a dark piano, much room
  'on': lambda: make(.28, .26, (k, 0, 'G5', .7, .16, -.1), (k, .055, 'C6', 1, .24, .1), room=.08, wide=.3),
  'off': lambda: make(.28, .24, (k, 0, 'C6', .7, .16, .1), (k, .055, 'G5', 1, .22, -.1), room=.08, wide=.3),
  'close': lambda: make(.44, .20, (voice, 0, ('C4', 'Eb4'), 1, .2, 'oh', .012), room=.22, wide=.7),
  'glint': lambda: make(1.3, .38, *[(k, i*q/4, m, .6 + .1*i, .6, .4*(-1)**i) for i, m in enumerate(('C6', 'Eb6', 'G6', 'D6'))], (voice, .1, ('G5',), .3, .6, 'oh', .1), room=.44, wide=1.4),
  'news': lambda: make(1.0, .46, (k, 0, 'Eb5', .8, .4, -.2), (k, q/3, 'Bb5', 1, .6, .2), (voice, q/3, ('Bb4', 'Eb5'), .4, .4, 'oh', .02), room=.30, wide=1.0),
  'no': lambda: make(.42, .32, (k, 0, ('Eb3', 'Gb3'), 1, .2), (k, .10, ('C3', 'Eb3'), 1, .3), room=.08, wide=.3),
  'tick': lambda: make(.05, .22, (k, 0, 'C6', 1, .05)),
  'open': lambda: make(.6, .26, (voice, 0, ('C4', 'G4'), 1, .34, 'oh', .05), room=.34, wide=1.0),
  'pick': lambda: make(.40, .34, (k, 0, 'G5', .8, .3, -.2), (k, .07, 'C6', 1, .4, .2), room=.18, wide=.6),
  'ready': lambda: make(1.1, .50, (o, 0, .5), (k, 0, ('C3', 'G3', 'Eb4'), 1, .7), (voice, q/2, ('G4', 'C5', 'Eb5'), .9, .45), (c, q/2, .3), room=.34, wide=1.1),
  'done': lambda: make(2.1, .56, (k, 0, ('Ab2', 'Eb4'), .9, .5), (k, q/2, ('Bb2', 'F4'), .9, .5), (o, q, .7), (k, q, ('C3', 'G3', 'G4'), 1.1, 1.3), (voice, q, ('C4', 'G4', 'C5', 'Eb5'), 1.1, 1.0, 'ah', .02), room=.46, wide=1.7),
  'alert': lambda: make(1.0, .54, *[x for i in (0, 1, 2) for x in ((voice, i*q/2, ('C5', 'Eb5', 'G5'), 1, .14, 'ah', .005), (k, i*q/2, 'C5', .6, .3))], (o, q, .25), room=.18, wide=.7),
  'rare': lambda: make(3.8, .60, *[x for i, n1, n2 in ((0, ('Ab2', 'Eb3', 'C4'), ('Ab3', 'Eb4', 'C5')), (1, ('Bb2', 'F3', 'D4'), ('Bb3', 'F4', 'D5'))) for x in ((o, i*q, .6), (k, i*q, n1, .9, .6), (voice, i*q, n2, .8, .4, 'oh'), (c, (i+.5)*q, .35))],
     (o, 2*q, .9), (boom, 2*q, .35, .5), (k, 2*q, ('C3', 'G3', 'Eb4'), 1, 1.8), (voice, 2*q, ('C4', 'G4', 'C5', 'Eb5', 'G5'), 1.5, 1.8, 'ah', .02), (k, 3*q, 'G5', .5, 1, .3), (k, 3.5*q, 'C6', .5, 1.3, -.3), room=.55, wide=2.2)}}
PACKS['click']['rare'] = PACKS['rave']['rare']  # asked for: steel and touch, and then the drop
ORDER = ('tick', 'on', 'off', 'open', 'close', 'pick', 'glint', 'ready', 'news', 'done', 'alert', 'no', 'rare')


def sound(args, pcm):
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 's16le', '-ar', str(RATE), '-ac', '2', '-i', '-', '-map_metadata', '-1', '-fflags', '+bitexact', *args], input=pcm, check=True)


def pcm(x):
    grain = rng.random(x.shape) - rng.random(x.shape)  # a breath of noise far below hearing: quiet tails stay smooth
    return np.clip(x.T * 32767 + grain.T, -32768, 32767).round().astype('<i2').tobytes()


def one(what):
    global rng
    rng = np.random.default_rng(zlib.crc32('.'.join(what).encode()))  # each on its own: changing one leaves the others as they are
    x = PACKS[what[0]][what[1]]()
    sound(['-c:a', 'libvorbis', '-q:a', '6', os.path.join(OUT, f'tone_{what[0]}_{what[1]}.ogg')], pcm(x))
    return what, x


def gemstone():
    """Four complete one-shots. The kick stays in tune as the short glass resonances change."""
    global rng
    for i, (suffix, pitch) in enumerate((('', None), ('_low', 'C4'), ('_mid', 'Eb4'), ('_high', 'G4'))):
        rng = np.random.default_rng(726 + i)
        parts = [(kick, 0, .85, 1.85, .092),
                 (thock, .001, 345, .24, .011),
                 (snap, .001, .26, 900, 3600, .012)]
        # Small shards fall in quick succession, with the brightest ones dying first.
        for delay, freq, gain in ((.002, 1260, .16), (.014, 1780, .115), (.030, 940, .105), (.049, 1430, .058)):
            parts.append((steel, delay + rng.uniform(0, .003), gain, .047, 0, freq * rng.uniform(.94, 1.06)))
        if pitch:
            parts.extend([(saw, .004, pitch, .21, .095, 1320, 360, .018, 0, .002, 2, 5, .45),
                          (steel, .008, .29, .115, 0, note(pitch) * 2)])
        x = make(.18, .77, *parts)
        sound(['-af', 'pan=mono|c0=0.5*c0+0.5*c1,lowpass=f=3200', '-c:a', 'libvorbis', '-q:a', '6',
               os.path.join(OUT, f'gemstone_break{suffix}.ogg')], pcm(x))



def mining():
    """1.1.2027: breaks without the kick's bass - a crystal that is tapped, a soft thock - and what answers a mark, an empty vein, a corpse."""
    global rng
    flat = ['-af', 'pan=mono|c0=0.5*c0+0.5*c1', '-c:a', 'libvorbis', '-q:a', '6']
    for i in range(4):
        rng = np.random.default_rng(1101 + i)
        bend = (1, 1.018, .985, 1.008)[i]  # one note, four strokes: the climb has to stay in tune
        sound([*flat, os.path.join(OUT, f'gem_crystal_{i + 1}.ogg')], pcm(make(.24, .62, (thock, 0, 640 * bend, .5, .010), (snap, 0, .16, 2200, 9000, .010),
            (steel, .001, .55, .13, 0, note('C6')), (steel, .002, .20, .09, 0, note('G6') * bend), (steel, rng.uniform(.018, .030), .12, .05, 0, note('C7') * bend))))
        sound([*flat, os.path.join(OUT, f'gem_thock_{i + 1}.ogg')], pcm(make(.16, .66, (thock, 0, note('C5') * .8 * bend, 1, .026), (thock, .002, 980 * bend, .30, .008), (snap, 0, .10, 1500, 6000, .006))))
    rng = np.random.default_rng(1120)
    two = ['-c:a', 'libvorbis', '-q:a', '6']
    sound([*two, os.path.join(OUT, 'mining_mark.ogg')], pcm(make(.7, .46, (thock, 0, 520, .35, .018), (steel, 0, .8, .34, -.15, note('C6')), (keys, 0, 'C5', .5, .5, .1), (steel, .045, .35, .26, .25, note('G6')), room=.16, wide=.6)))
    sound([*two, os.path.join(OUT, 'mining_vein.ogg')], pcm(make(.9, .46, (whoosh, 0, .16, 900, 7000, .35), (keys, .05, 'G5', .6, .5, -.2), (steel, .05, .4, .22, -.2, note('G5')), (keys, .15, 'C6', .8, .7, .2), (steel, .15, .6, .40, .2, note('C6')), room=.22, wide=.8)))
    sound([*two, os.path.join(OUT, 'mining_corpse.ogg')], pcm(make(1.1, .48, (thock, 0, 300, .7, .035), *[(keys, .07 + i * .075, m, .55 + .12 * i, .7, .25 * (-1) ** i) for i, m in enumerate(('Eb5', 'G5', 'Bb5', 'C6'))], (steel, .295, .4, .42, 0, note('C6')), room=.24, wide=.9)))


def gems():
    """1.1.2027: seven more ways a gemstone breaks. Small, dry and without bass; all on C, so the chain's climb stays in tune. Equally loud."""
    global rng
    C5, C6, G6, C7 = note('C5'), note('C6'), note('G6'), note('C7')
    styles = {
        'glass': lambda b: (.26, (thock, 0, C6 * b, .35, .008), (snap, 0, .10, 3000, 10000, .006), (steel, .001, .5, .10, 0, G6), (steel, .016, .30, .09, 0, C7 * b), (steel, .034, .16, .07, 0, C7 * 1.5)),
        'marble': lambda b: (.15, (thock, 0, note('G5') * b, .8, .014), (thock, .017, C6, .5, .010), (snap, 0, .08, 2500, 8000, .004)),
        'bubble': lambda b: (.17, (tape, 0, 'C6', .8, .07, 0, -9, 0), (thock, .001, C6 * b, .22, .006)),
        'drop': lambda b: (.24, (tape, 0, 'G6', .6, .05, 0, -12, 0), (tape, .045, 'C7', .30, .05, 0, -7, 0), (thock, 0, C7 * b, .14, .004)),
        'chime': lambda b: (.38, (thock, 0, C5 * 2 * b, .35, .012), (keys, 0, 'C6', .8, .32), (steel, .001, .12, .16, 0, C7)),
        'ice': lambda b: (.18, (snap, 0, .42, 3500, 11000, .010), (steel, .001, .42, .05, 0, C7 * b), (thock, .011, G6, .30, .007), (snap, .020, .16, 5000, 12000, .008)),
        'wood': lambda b: (.20, (thock, 0, C5 * b, .9, .045), (thock, .001, C6, .35, .020), (snap, 0, .05, 1200, 4000, .005)),
    }
    for s, (name, parts) in enumerate(styles.items()):
        for i in range(4):
            rng = np.random.default_rng(1200 + 10 * s + i)
            length, *p = parts((1, 1.016, .986, 1.007)[i])
            x = make(length, .62, *p)
            m = x.mean(0)
            loud = max(np.sqrt(np.mean(m[a:a + RATE // 20] ** 2)) for a in range(0, max(1, len(m) - RATE // 20), RATE // 200))
            x = x * min(.19 / loud, .80 / np.abs(x).max())
            hz, e = np.fft.rfftfreq(x.shape[1], 1 / RATE), (np.abs(np.fft.rfft(x)) ** 2).sum(0)
            print(f'{name}_{i + 1} loud {20 * np.log10(min(.19, loud * .80 / .62)):.1f} dB  under 250 Hz {100 * e[hz < 250].sum() / e.sum():.1f} %  centre {(hz * e).sum() / e.sum():.0f} Hz')
            sound(['-af', 'pan=mono|c0=0.5*c0+0.5*c1', '-c:a', 'libvorbis', '-q:a', '6', os.path.join(OUT, f'gem_{name}_{i + 1}.ogg')], pcm(x))


if __name__ == '__main__':
    if sys.argv[1:] == ['mining']: sys.exit(mining())
    if sys.argv[1:] == ['gems']: sys.exit(gems())
    mining()
    gems()
    gemstone()
    with multiprocessing.Pool(min(4, os.cpu_count())) as pool:
        made = dict(pool.map(one, [(p, n) for p in PACKS for n in ORDER], 1))
    for p in PACKS:
        row = []
        for n in ORDER:
            x = made[p, n]
            hz, e = np.fft.rfftfreq(x.shape[1], 1 / RATE), (np.abs(np.fft.rfft(x)) ** 2).sum(0)
            loud = 20 * np.log10(max(np.sqrt(np.mean(x[:, i:i + RATE // 10] ** 2)) for i in range(0, max(1, x.shape[1] - RATE // 10), RATE // 50)))
            print(f'{p:6} {n:6} {x.shape[1] / RATE:.2f} s  loudest {loud:4.0f} dB  under 150 Hz {100 * e[hz < 150].sum() / e.sum():3.0f} %  2.5 to 8 kHz {100 * e[(hz > 2500) & (hz < 8000)].sum() / e.sum():3.0f} %')
            row += [x, np.zeros((2, int(.5 * RATE)))]
        if len(sys.argv) > 1: sound(['-c:a', 'libmp3lame', '-b:a', '320k', os.path.join(sys.argv[1], p + '.mp3')], pcm(np.concatenate(row, 1)))
