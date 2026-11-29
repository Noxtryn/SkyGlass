# Bilder für die README – Prompts für ChatGPT

Die README (Startseite auf GitHub) hat oben ein Banner, darunter vier Knöpfe und die Features als Karten mit Bild. Alle Bilder
liegen in `docs/readme/` und werden aus Code gebaut: ein Hintergrundbild + die Glas-Karte von SkyGlass darüber + die Schrift.
Deshalb gilt für alles, was ChatGPT malt: **kein Text, keine Oberfläche im Bild** – nur der Hintergrund. Den Rest setze ich.

## Stand (29.11.2026)

| README-Bild | Hintergrund jetzt | Neues Bild von dir? |
|---|---|---|
| Banner | `hero.webp` (deine Insel) | Prompt 2 – ein breiteres Bild nur für das Banner |
| Karte Scoreboard | `hero.webp` | Prompt 1, Bild 1 |
| Karte Menus | nur Farbverlauf | Prompt 1, Bild 2 |
| Karte Mining | `mines.webp` | fertig |
| Karte Fishing | `fishing.webp` | fertig |
| Karte Foraging | `forest.webp` | fertig |
| Karte Garden | `garden.webp` | fertig |
| Karte „One look“ | nur Farbverlauf | Prompt 1, Bild 3 |
| Karte Keys | nur Farbverlauf | Prompt 1, Bild 4 |
| noch ohne Karte: Slayer, Planner, Chat, Updates | – | Prompt 1, Bilder 5–8 (dann bekommen sie eigene Karten) |
| SkyAttribute, Aetherion („More by Freelocs“) | Farbverlauf mit Raute | Prompt 3 |

## So geht's

1. Den Prompt in ChatGPT einfügen. ChatGPT macht meist ein Bild pro Antwort: danach einfach **`next`** schreiben, bis alle da
   sind.
2. Die Bilder hier in den Chat ziehen (oder als PNG nach `brand-incoming/readme/` legen), mit dem Namen aus dem Prompt.
3. Ich baue sie ein und rendere die Karten neu (`tools/readme/art.html`, `tools/site/render.mjs`).

---

## Prompt 1 – alle Feature-Karten (ein Prompt, acht Bilder)

```
Create a series of 8 separate images, one after another, all in exactly the same style. Make image 1 now; each time I
write "next", make the next one.

STYLE FOR THE WHOLE SERIES: a blocky voxel world built from clean cubes, seen as a cinematic wide shot. Soft volumetric
light, gentle bloom, a little atmospheric haze. Colour grade: deep night blue (#0E0F14) in the shadows, sky blue (#64D2FF),
violet (#BF5AF2) and mint (#63E6E2) as lights, one warm accent. Calm and premium, like a still from an animated film.
Crisp cube edges, no noise, no clutter.
STRICT RULES: no text, no letters, no numbers, no user interface, no logos, no watermark, no people, no known characters.
The lower left third of every image stays dark and calm (a card will be placed there). Nothing important near the
edges. Aspect ratio 16:10, 1920x1200.

THE 8 IMAGES:
1. "overview" - a hub island at dusk seen from above, with small wooden bridges and paths leading out to four other
   floating islands in the distance: one with a mine entrance, one with farm fields, one with giant trees, one glowing
   with lava. A sense of knowing where everything is.
2. "storage" - a cosy voxel treasure vault: long wooden shelves and rows of chests, some open with a soft glow of gems,
   gold and enchanted items inside, warm lantern light, cool blue light from a high window.
3. "themes" - three large panes of glass standing side by side in a dark voxel hall: the first frosted and clear with a
   blue glow, the second deep night blue with a thin golden frame and tiny stars, the third dark graphite and matte.
   Reflections on a polished floor.
4. "keys" - a voxel desk at night with a row of large glowing key blocks (like oversized keyboard keys without any
   letters), one key pressed down and shining mint, cables of light running from it into the dark.
5. "slayer" - a ruined voxel arena at night, broken pillars, red embers in the air, far in the background the huge dark
   silhouette of a boss with two faint glowing eyes, seen from behind low cover in the foreground. Menacing but calm.
6. "forge" - a dwarven voxel forge: an anvil, a glowing furnace with molten metal, tools on the wall, and a wooden
   planning table with rolled maps and small ore samples lit by a lantern.
7. "square" - a small voxel town square at night with strings of warm lanterns between the houses, a wooden notice
   board (blank, no writing), cobblestone, light from windows, a calm friendly mood.
8. "lighthouse" - a voxel lighthouse on a small floating island, its beam of sky-blue light sweeping through the night
   sky above a sea of clouds, stars above.
```

Dateinamen: `overview`, `storage`, `themes`, `keys`, `slayer`, `forge`, `square`, `lighthouse` (+ `.png`).

## Prompt 2 – das Banner

Das Banner ist sehr breit (5:2). ChatGPT macht höchstens 3:2, deshalb schneide ich oben und unten ab – alles Wichtige muss im
mittleren Streifen liegen.

```
A very wide establishing shot for a banner, in a blocky voxel style built from clean cubes: floating sky islands at dusk
above a sea of soft clouds. One large island on the LEFT third with grass on top, earth and hanging stone below, a few
small trees and one thin waterfall falling into the clouds. Far away two or three tiny islands in the haze. The sun sits
low on the far right behind thin clouds. The sky goes from deep night blue (#0E0F14) at the top through violet (#BF5AF2)
to a warm peach horizon, with a few early stars. The centre and the right two thirds stay calm, dark and empty - a title
will be placed there.
IMPORTANT FOR CROPPING: the image will be cropped to an ultra-wide 5:2 strip. Keep the island, the waterfall and the sun
inside the middle 60 percent of the height; the top 20 percent is only sky, the bottom 20 percent only clouds.
Soft volumetric light, gentle bloom, calm and premium, like a still from an animated film. No text, no letters, no
logos, no watermark, no people, no user interface. Landscape, 3:2, as large as possible.
```

Dateiname: `banner.png`. Titel, Logo und die Zeile darunter setze ich selbst darauf (wie jetzt).

## Prompt 3 – sonstige: die zwei Projekt-Karten

```
Create 2 separate images in the same style, one after another. Make image 1 now; when I write "next", make image 2.

STYLE: a blocky voxel world built from clean cubes, cinematic, soft volumetric light, gentle bloom, deep night blue
shadows, calm and premium. No text, no letters, no logos, no watermark, no people, no user interface. The LEFT half of
each image stays dark and empty (a title will be placed there); the subject sits on the right. Wide format 23:10.

1. "skyattribute" - on the right, a cluster of floating crystal shards in violet (#BF5AF2) and pink, three of them
   drifting toward each other and fusing into one brighter crystal with a soft burst of light. Tiny sparks around them.
2. "aetherion" - on the right, a small floating voxel island shown half in plain flat colours and half in rich, detailed
   textures - ore blocks, a tree, a pond - as if a new look were being painted over it, lit in mint (#63E6E2) and sky
   blue (#64D2FF).
```

Dateinamen: `skyattribute.png`, `aetherion.png`.

---

## Was ich daraus baue

- **Banner** `docs/readme/banner.webp` (1600 × 640): dein Bild, Logo, „SkyBlock, refined.“, die Zeile darunter.
- **Karten** `docs/readme/card-*.webp` (1200 × 750): dein Bild + eine große Glas-Karte von SkyGlass mit echten Zeilen.
- **Knöpfe** `docs/readme/btn-*.svg`: Website, Download, Minecraft 26.2 · Fabric, More by Freelocs.
- **Link-Vorschau** `site/assets/og.png` (für Discord und Co.).

Neu rendern: Befehle stehen oben in `tools/readme/art.html`.
