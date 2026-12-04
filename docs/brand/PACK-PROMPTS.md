# SkyGlass Pack: die „guten“ Menü-Icons mit ChatGPT

Die Grundtexturen (alle 47 Menü-Knöpfe und die Füllscheibe) sind schon in der Mod – flach, aus Code gezeichnet
(`tools/pack/icons.html`). Hier kommen die **hochwertigen Fassungen** der drei Gruppen, die man am meisten sieht.

## Das Pack-Bild (`pack.png`)

In ChatGPT das `pack.png` aus „SkyGlass Ghost Overlay.zip“ und `docs/brand/logo/skyglass-gem-4k.png` als Vorlagen mit hochladen:

```
Create a square app-style key visual for a Minecraft texture pack called "SkyGlass", in exactly the same art style as the first
reference image (the glass ghost): deep midnight-navy background, one centred subject made of translucent frosted glass, soft inner
light, an iridescent rim that runs from cyan on the left to magenta on the right, a faint thin glass ring behind the subject, fine
silver accents, gentle bloom, very clean, no noise.

The subject: the faceted diamond gem of the second reference image (flat table on top, pointed tip below), rebuilt as thick
luminous glass: facets in ice cyan, azure, soft violet and rose pink, thin bright facet edges, one small four-point sparkle at the
upper right. Around it, small and behind it, three floating rounded glass tiles with simple white symbols (a gavel, a market awning,
a treasure chest), blurred slightly so the gem stays the focus.

No text, no letters, no watermark, no Minecraft, Mojang or Hypixel logos or characters. Perfectly centred with generous margin so
it still reads at 64 x 64 pixels. 1024x1024, PNG.
```

Speichern als `brand-incoming/pack/pack.png`, dann „Bilder sind da“ schreiben.

## So geht's

1. In ChatGPT **als Stilvorlage** eines der Markt-Bilder aus `art/market/` mit hochladen (z. B. `bazaar.png`) – dann passt alles
   zusammen.
2. Prompt einfügen. Ein Bild = ein ganzes Blatt. Gefällt eine Kachel nicht: „redo only the tile in row 2, column 3, keep all others“.
3. Als PNG speichern unter **genau** diesem Namen im Projektordner:
   - `brand-incoming/pack/skyblock-menu.png`
   - `brand-incoming/pack/bags.png`
   - `brand-incoming/pack/market.png`
4. Mir „Bilder sind da“ schreiben. Ich importiere sie (`node tools/pack/import.mjs`), sehe sie mir an und baue sie ein.
   Eine einzelne Kachel kann auch allein nachgeliefert werden: `brand-incoming/pack/pets.png`.

## Regeln für alle Prompts (steht in jedem schon drin)

Keine Minecraft-, Hypixel- oder Mojang-Motive, keine Figuren oder Items aus Spielen, kein Text im Bild. Jede Kachel muss noch bei
16 Pixeln erkennbar sein: **ein** großes, helles Symbol, nichts Kleinteiliges.

## 1 – SkyBlock-Menü (4 × 4) → `skyblock-menu.png`

```
A sprite sheet of 16 app-style icons in a strict 4 by 4 grid, equal square cells, generous gaps, fully transparent background.
Every icon: the same rounded-square tile of thick coloured glass with a soft inner glow and a fine bright rim, seen straight from the
front, with ONE large, simple, white-to-pale symbol in the middle that stays readable at 16 pixels. Consistent lighting from top left,
no text, no letters, no logos, no characters or items from any game.
Row 1: (1) violet tile, a single person silhouette. (2) teal tile, a five-pointed star. (3) amber tile, four rounded squares in a 2x2
block. (4) amber tile, an open book.
Row 2: (5) green tile, two arrows pointing opposite ways. (6) amber tile, a scroll with lines. (7) red tile, a calendar page.
(8) amber tile, a treasure chest.
Row 3: (9) pink tile, a shoulder bag. (10) pink tile, a paw print. (11) amber tile, a 3x3 grid of small squares. (12) violet tile, a
t-shirt.
Row 4: (13) amber tile, a bank building with columns. (14) blue tile, a compass with a needle. (15) amber tile, a cookie with a bite
taken out. (16) violet tile, two person silhouettes.
Square image, 2048x2048.
```

## 2 – Taschen und Sammlungen (3 × 3) → `bags.png`

```
A sprite sheet of 9 app-style icons in a strict 3 by 3 grid, equal square cells, generous gaps, fully transparent background, in
exactly the same glass-tile style as before: rounded-square tile of thick coloured glass, soft inner glow, fine bright rim, ONE large
simple pale symbol, readable at 16 pixels, no text, no logos, nothing from any game.
Row 1: (1) violet tile, a laboratory flask. (2) green tile, a quiver with two arrows. (3) teal tile, a fish.
Row 2: (4) pink tile, a ring with a gem. (5) amber tile, a tied sack. (6) teal tile, a framed landscape picture.
Row 3: (7) red tile, a friendly rounded skull. (8) green tile, two upward chevrons. (9) pink tile, two four-pointed sparkles.
Square image, 2048x2048.
```

## 3 – Markt (3 × 3) → `market.png`

```
A sprite sheet of 9 app-style icons in a strict 3 by 3 grid, equal square cells, generous gaps, fully transparent background, in
exactly the same glass-tile style as before: rounded-square tile of thick coloured glass, soft inner glow, fine bright rim, ONE large
simple pale symbol, readable at 16 pixels, no text, no numbers, no logos, nothing from any game.
Row 1: (1) amber tile, a receipt with lines. (2) amber tile, an auction gavel. (3) amber tile, a coin with an upward arrow.
Row 2: (4) green tile, a large plus sign. (5) teal tile, a list with a magnifying glass. (6) red tile, a coin leaving upward.
Row 3: (7) green tile, a coin arriving downward. (8) green tile, a document with a downward arrow. (9) red tile, a document with an
upward arrow.
Square image, 2048x2048.
```

## Herkunft

Bilder aus ChatGPT sind KI-erzeugt: Das wird auf Modrinth/CurseForge als „AI-generated content“ gekennzeichnet (Phase 15), und
Modrinth erlaubt solche Bilder **nicht** auf der Projektseite. `tools/pack/imported.txt` listet, welche Icons aus ChatGPT kommen.
