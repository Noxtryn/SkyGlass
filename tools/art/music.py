#!/usr/bin/env python3
"""The film's music, cut to its length: music.py <track.mp3> <out.wav>
The track is "Mozart - Lacrimosa (Hardstyle Remix)" by Rave & Gains, https://soundcloud.com/raveandgains/mozart-lacrimosa-hardstyle-remix,
CC BY-NC-SA 3.0 - it is not in this repository (download it there). 155 beats a minute, so a bar is 240/155 s; film.html cuts on the same bars."""
import subprocess, sys
import numpy as np
SR, BAR, START = 48000, 240 / 155, .058                                   # START: where bar 0 begins in the file
PARTS = [(17, 29), (30, 31), (31, 39), (43, 47), (51, 59), (71, 75), (76, 77), (77, 85), (89, 95), (51, 55)]  # bars of the track, 56 in all
raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', sys.argv[1], '-f', 'f32le', '-ac', '2', '-ar', str(SR), '-'], capture_output=True, check=True).stdout
x = np.frombuffer(raw, 'f4').reshape(-1, 2); x = np.vstack([x, np.zeros((SR * 4, 2), 'f4')])
out = np.zeros((int(56 * BAR * SR) + 1, 2)); at = 0
for i, (a, b) in enumerate(PARTS):
    hard = (a, b) in ((31, 39), (77, 85)) or a in (43, 89)                 # onto a drop or inside one: a short seam; else the last part rings out over the next
    n0, n1 = int((START + a * BAR) * SR), int((START + b * BAR) * SR); pre = int(.004 * SR); tail = int((.006 if i + 1 < len(PARTS) and PARTS[i + 1][0] in (31, 43, 77, 89) else .9) * SR)
    s = x[n0 - pre:n1 + tail].astype('f8').copy(); up = pre * 2 if hard or i == 0 else int(.05 * SR)
    s[:up] *= np.sin(np.linspace(0, np.pi / 2, up))[:, None]; s[-tail:] *= np.cos(np.linspace(0, np.pi / 2, tail))[:, None] ** 2
    p = int(at * BAR * SR) - pre; q = max(p, 0); s = s[q - p:]; s = s[:len(out) - q]; out[q:q + len(s)] += s; at += b - a
t = np.arange(len(out)) / SR; out *= np.clip(t / 2.2, 0, 1)[:, None] ** 1.5; out *= np.clip((t[-1] - t) / 3, 0, 1)[:, None]
out *= min(1, .89 / np.abs(out).max())
subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'f32le', '-ac', '2', '-ar', str(SR), '-i', '-', sys.argv[2]], input=out.astype('f4').tobytes(), check=True)
