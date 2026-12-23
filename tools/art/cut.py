#!/usr/bin/env python3
"""Cuts a card out of the game with its real transparency: cut.py <folder with *-b.png and *-w.png> <out folder>
The same card is filmed once on black (-b) and once on white (-w); what differs between the two is what shines through."""
import glob, os, sys, numpy as np
from PIL import Image
for f in sorted(glob.glob(os.path.join(sys.argv[1], '*-b.png'))):
    if not os.path.exists(f[:-5] + 'w.png'): continue
    b, w = (np.asarray(Image.open(p).convert('RGB')).astype(np.float32) for p in (f, f[:-5] + 'w.png')); B, W = (np.median(x[-12:, -400:], axis=(0, 1)) for x in (b, w))
    if (W - B).min() < 20: print('no difference:', f); continue
    a = np.clip(1 - ((w - b) / (W - B)).mean(2), 0, 1); a[a < .012] = 0; m = a > .02
    if not m.any(): print('empty:', f); continue
    c = np.clip((b - (1 - a[..., None]) * B) / np.maximum(a[..., None], .02), 0, 255); y, x = np.where(m.any(1))[0], np.where(m.any(0))[0]
    Image.fromarray(np.dstack([c, a * 255]).astype(np.uint8)[y[0]:y[-1] + 1, x[0]:x[-1] + 1], 'RGBA').save(os.path.join(sys.argv[2], os.path.basename(f)[:-6].removeprefix('sg-') + '.png'))
