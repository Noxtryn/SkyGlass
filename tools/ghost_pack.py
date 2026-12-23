#!/usr/bin/env python3
"""The block pictures of the built-in Ghost area pack, made here from numbers: nothing taken from another pack or from Minecraft. Needs Pillow.
Quiet, flat ground in the Mist, so that ghosts and gemstones stand out. python3 tools/ghost_pack.py"""
import pathlib, random
from PIL import Image
OUT = pathlib.Path(__file__).resolve().parents[1] / 'src/main/resources/resourcepacks/ghost_area/assets/minecraft/textures'
FLAT = {'blue_ice packed_ice frosted_ice_0 frosted_ice_1 frosted_ice_2 frosted_ice_3': '3d7a92', 'brown_terracotta': '38241f', 'clay': 'bcc1c6', 'cobblestone': '55585c', 'stone cyan_terracotta': '404347',
        'dark_prismarine': '22352e', 'gray_wool ice': '383e44', 'powder_snow snow': '32383d', 'light_blue_wool': '1f6a90', 'light_gray_terracotta': '564844', 'light_gray_wool': '4f514f', 'prismarine': '49685e', 'prismarine_bricks': '335e50', 'red_sand': 'a8590f', 'terracotta': '7c4f3c'}
rgb = lambda h: tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))
def put(name, img): p = OUT / f'{name}.png'; p.parent.mkdir(parents=True, exist_ok=True); img.save(p, optimize=True)
def grain(base, spread, seed, n=16):
    """Soft speckle that repeats without a seam: every pixel is mixed with its neighbours round the edge."""
    r = random.Random(seed); v = [[r.uniform(-1, 1) for _ in range(n)] for _ in range(n)]; img = Image.new('RGBA', (n, n)); b = rgb(base)
    for y in range(n):
        for x in range(n): k = (2 * v[y][x] + v[y][(x + 1) % n] + v[(y + 1) % n][x]) / 4 * spread; img.putpixel((x, y), (*(max(0, min(255, round(c + k))) for c in b), 255))
    return img
for names, h in FLAT.items():
    for n in names.split(): put('block/' + n, Image.new('RGBA', (16, 64 if n == 'prismarine' else 16), (*rgb(h), 255)))
put('block/granite', grain('8d5b49', 20, 11)); put('block/polished_diorite', grain('8d9195', 7, 12)); put('block/bedrock', grain('2a2a34', 16, 13))
def gem(edge, body, light):
    """A dark cut stone: a seam, four bevels lit from the upper left, a table with a slanted gleam."""
    img = Image.new('RGBA', (16, 16)); mix = lambda a, b, k: tuple(round(p + (q - p) * k) for p, q in zip(rgb(a), rgb(b)))
    for y in range(16):
        for x in range(16):
            d = min(x, y, 15 - x, 15 - y); up = x + y < 15
            c = rgb(edge) if d == 0 else mix(body, light, .75 - .15 * d) if d < 4 and up else mix(edge, body, .25 + .15 * d) if d < 4 else mix(body, light, .55 if x + y in (13, 14) else .30 if x + y == 12 else .12)
            img.putpixel((x, y), (*c, 255))
    return img
for n in ('white_stained_glass', 'white_stained_glass_e'): put('block/' + n, gem('101018', '23232f', '4c4c62'))
for n, h in {'creeper_armor2': 'ff2fb0', 'creeper_armor_e': 'ff2fb0', 'creeper_armor3': '24c2ff', 'creeper_armor3_e': '24c2ff'}.items(): put('entity/creeper/' + n, Image.new('RGBA', (64, 32), (*rgb(h), 255)))
