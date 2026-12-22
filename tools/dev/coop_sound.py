"""Makes assets/skyglass/sounds/coop_message.ogg: the chime of a co-op message (chat/CoopChat). Synthesised here, no foreign sample.

  python tools/dev/coop_sound.py      needs numpy and ffmpeg

Three glass bells going up (G5, D6, B6), the last one doubled a fifth higher and slightly detuned, so it shimmers."""
import os, subprocess
import numpy as np

RATE = 44100
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources', 'assets', 'skyglass', 'sounds', 'coop_message.ogg')
t = np.arange(int(RATE * 1.25)) / RATE
mix = np.zeros_like(t)


def bell(start, freq, gain, decay):
    u = np.clip(t - start, 0, None)
    tone = sum(a * np.sin(2 * np.pi * freq * k * u) * np.exp(-u * decay * d)
               for k, a, d in ((1, 1, 1), (2.0, .35, 1.7), (2.76, .28, 2.6), (5.4, .12, 5)))
    return gain * tone * np.clip(u / 0.004, 0, 1) * (t >= start)


mix += bell(0.00, 783.99, .55, 7) + bell(0.09, 1174.66, .60, 6) + bell(0.20, 1975.53, .60, 4.5)
mix += bell(0.20, 1981.5, .30, 4.5) + bell(0.26, 2959.96, .22, 6)
mix *= np.clip((t[-1] - t) / 0.15, 0, 1)
pcm = (mix / np.abs(mix).max() * 0.7 * 32767).astype('<i2').tobytes()
subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 's16le', '-ar', str(RATE), '-ac', '1', '-i', '-', '-map_metadata', '-1', '-c:a', 'libvorbis', '-q:a', '5', OUT], input=pcm, check=True)
