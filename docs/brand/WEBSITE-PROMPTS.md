# Bilder und Videos für die Webseite – Prompts für ChatGPT

Die Seite (`site/`, online über GitHub Pages) zeigt acht Bilder. Jedes hat einen festen Platz und einen festen Dateinamen in
`site/assets/media/`. Die Prompts sind auf Englisch, weil die Bilder damit besser werden.

## Stand (29.11.2026)

| Datei | Platz auf der Seite | Stand |
|---|---|---|
| `hero.webp` | die große Spielansicht ganz oben, hinter den Glas-Karten | drin |
| `mines.webp` | Inseln: Dwarven Mines | drin |
| `hollows.webp` | Inseln: Crystal Hollows | drin (die zweite Fassung mit den größeren Kristallen) |
| `fishing.webp` | Inseln: Crimson Isle | drin |
| `forest.webp` | Inseln: Galatea | drin |
| `garden.webp` | Inseln: The Garden | drin |
| `desert.webp` | Inseln: Mushroom Desert | drin |
| `glass.webp` | Abschluss „Ready when you are.“ | drin |

Nicht verwendet: die drei fotorealistischen Landschaften (Felsen mit Moos, Schlucht, Bergsee). Sie sind schön, aber kein
Würfel-Stil – neben den anderen Bildern sähen sie wie eine andere Seite aus.

## Die Bilder bewegen sich schon – ohne Video

Jedes Bild ist ein Standbild, das der Code der Seite bewegt (`site/app.js`, Abschnitt `SCENES`): Es gleitet ganz langsam, Laternen
flackern, Kristalle und Erz atmen, Sterne funkeln, Funken steigen über der Lava, Glühwürmchen ziehen durch den Wald, Nebel wandert,
der Wasserfall läuft. Das ist klein (keine Videodatei), läuft endlos ohne Sprung und verformt keine Würfel.

**Weniger Bewegung:** Wer in Windows / macOS / am Handy „Animationen aus“ eingestellt hat, bekommt die ruhige Fassung: nur Lichter
und Sterne, nichts gleitet oder fliegt. Auf dem Bild oben rechts unten steht dann der Knopf **Play motion** – ein Klick schaltet
alles ein, und die Seite merkt es sich. (Auf dem PC des Besitzers sind die Windows-Animationen aus: dort zuerst klicken.)

Ein Bild austauschen: neue Datei mit demselben Namen nach `site/assets/media/`. Sitzen Laternen oder Kristalle im neuen Bild an
anderen Stellen, müssen die Zahlen in `SCENES` mit (jede Zeile dort ist ein Licht mit seiner Stelle in Prozent des Bildes).

## Videos mit ChatGPT (wenn du echte Loops willst)

Scenario hat keine Videos mehr gemacht. Mit ChatGPT geht es so – falls deine ChatGPT-Fassung Videos erzeugen kann (Sora):

1. Das fertige Bild hochladen (`hero.webp`, `mines.webp` …).
2. Den **Loop-Satz** und dahinter den Prompt des Bildes einfügen.
3. 5–6 Sekunden, Querformat 16:10 (oder 16:9, ich schneide zu), ohne Ton.
4. Das Video als `hero.mp4`, `mines.mp4` … nach `brand-incoming/` legen und mir Bescheid sagen. Ich mache es klein (unter 6 MB) und
   baue es ein: Das Video ersetzt dann das Standbild an seinem Platz; die Lichter aus Code fallen für dieses Bild weg.

Kann ChatGPT bei dir keine Videos machen, sagt es das – dann bleibt es bei der Bewegung aus Code. Das ist kein Nachteil.

### Loop-Satz (vor jeden Video-Prompt)

```
Make a 6 second seamless looping video from this image. Keep the image exactly as it is: same composition, same colours,
same blocks. The camera barely moves: a very slow push-in of about 3 percent. All cubes and shapes stay rigid and keep
their form - nothing morphs, nothing appears or disappears. No text, no people, no new objects. Calm, slow, cinematic.
The last frame matches the first frame.
```

### Was sich je Bild bewegt (hinter den Loop-Satz)

| Datei | Prompt |
|---|---|
| `hero.mp4` | `The clouds below drift slowly to the left, the waterfall runs, the stars twinkle faintly, the sun glow breathes very gently.` |
| `mines.mp4` | `Dust floats through the light beams, the lanterns flicker softly, the teal ore veins pulse very faintly.` |
| `hollows.mp4` | `The crystals shimmer and their glow breathes slowly, tiny sparks drift upward, the lava glow far below wavers.` |
| `fishing.mp4` | `The lava surface moves slowly and glows, embers rise and fade, the lantern flickers, the stars twinkle.` |
| `forest.mp4` | `Mist drifts over the water, fireflies wander slowly, the canopy glow breathes, soft ripples on the marsh.` |
| `garden.mp4` | `The windmill turns slowly, the wheat sways gently, the water in the channels glitters, clouds drift.` |
| `desert.mp4` | `Fine sand drifts over the dune tops, the palm leaves move a little, the mushrooms glow and dim slowly.` |

Wenn ein Video „schwimmt“ (Würfel verformen sich): noch einmal erzeugen und `rigid geometry, static scene, only light and
particles move` ergänzen. Lieber wenig Bewegung als ein unruhiges Bild. Am meisten bringt ein Video beim Garden (die Mühle
dreht sich – das kann der Code nicht) und beim Hero.

---

## Neue Standbilder (falls eines ersetzt werden soll)

**Regeln:** keine fremden Logos (Minecraft, Hypixel, Mojang, Apple), keine echten Personen, keine bekannten Spielfiguren, **kein
Text im Bild** (Schrift setzt die Seite selbst), kein Wasserzeichen. Format 16:10, mindestens 1920×1200 (Hero 2560×1600).
Bild nach `brand-incoming/` legen, mit dem Namen aus der Tabelle oben.

### Stil-Block (vor jeden Bild-Prompt setzen)

```
STYLE FOR THE WHOLE SERIES: a blocky voxel world built from clean cubes, seen as a cinematic wide shot. Soft volumetric
light, gentle bloom, a little atmospheric haze, shallow depth far away. Colour grade: deep night blue (#0E0F14) in the
shadows, sky blue (#64D2FF), violet (#BF5AF2) and mint (#63E6E2) as lights, one warm accent from the sun or a lantern.
Calm and premium, like a still from an animated film. Crisp cube edges, no noise, no clutter.
STRICT RULES: no text, no letters, no numbers, no user interface, no logos, no watermark, no characters, no people, no
creatures in the foreground. Nothing important near the edges. Aspect ratio 16:10.
```

### hero – Himmelsinseln in der Dämmerung

```
[STYLE BLOCK]
Floating voxel sky islands at dusk above a sea of soft clouds. One large island on the left third with grass on top, earth
and hanging stone below, a few small trees and one thin waterfall falling into the clouds. Two or three smaller islands far
away in the haze. The sun sits low on the right behind thin clouds; the sky goes from deep night blue at the top through
violet to a warm peach horizon. A few early stars. Keep the centre and the right third of the picture calm and dark enough
for a translucent interface to sit on top. Very wide, peaceful, slightly from below. 2560x1600.
```

### mines – Dwarven Mines

```
[STYLE BLOCK]
A vast underground voxel mine hall. Dark stone walls with veins of a pale teal metal ore that glows softly, wooden walkways
and rails crossing a deep chasm, small warm lanterns along the paths, a frozen blue glow from an icy tunnel far in the
back. Fine dust in the light beams. The lower left is the darkest, calm area. 1920x1200.
```

### hollows – Crystal Hollows

```
[STYLE BLOCK]
A huge voxel cavern full of giant gemstone crystals growing from floor and ceiling: jade green, amethyst violet, ruby red,
amber and sapphire blue, each glowing from inside and colouring the stone around it. A narrow natural stone bridge in the
middle distance, a faint glow of lava deep below on one side. Darkness between the crystals, strong colour contrast, calm
composition with one clear path for the eye. 1920x1200.
```

### fishing – Crimson Isle

```
[STYLE BLOCK]
A quiet voxel fishing spot at night on the edge of a volcanic island: a small wooden pier reaches out over a lake of
softly glowing lava, dark basalt cliffs behind it, embers drifting up, a cool violet night sky above with a few stars. One
small lantern at the end of the pier. The glow of the lava is the warm accent, everything else stays cool and dark.
1920x1200.
```

### forest – Galatea

```
[STYLE BLOCK]
A voxel forest of enormous ancient trees at blue hour. Thick trunks made of cubes rise out of a shallow, misty marsh; their
canopies are high above and glow faintly mint and violet. Fireflies as tiny lights, soft reflections on the water, one
shaft of moonlight between two trunks. Wide and deep, the viewer stands small at the edge of the water. 1920x1200.
```

### garden – The Garden

```
[STYLE BLOCK]
A tidy voxel farm on a floating island at golden hour: terraced fields with rows of wheat, pumpkins and sugar cane, narrow
water channels between them, a small wooden barn and a windmill in the back, long soft shadows. Warm light from the low sun
against a cool blue-violet sky. Orderly, calm, generous sky in the upper half. 1920x1200.
```

### desert – Mushroom Desert

```
[STYLE BLOCK]
A voxel desert at dusk with an oasis: pale sand dunes made of cubes, a small pond with reeds and palm trees, and giant red
and brown mushrooms standing among the dunes, some of them glowing softly from below. A dark cave mouth in a sandstone
cliff with a faint green-white glow inside. Cool violet sky, warm last light on the dune tops. 1920x1200.
```

### glass – abstraktes Glas (Abschluss)

```
Abstract still life for a premium software brand: several floating panes of frosted glass with softly rounded corners,
overlapping at different depths, lit from behind by sky blue (#64D2FF), violet (#BF5AF2) and mint (#63E6E2) light on a
pure black background. Subtle reflections and soft shadows between the panes, one small brilliant-cut glass gem resting on
the nearest pane. Minimal, calm, lots of empty space on the left. No text, no logos, no user interface. 16:9, 1920x1080.
```

---

## Echte Aufnahmen aus dem Spiel (das Beste für die Seite)

Am meisten überzeugt das echte SkyGlass. Kurze Clips, 6–8 Sekunden, 1920×1080, 60 FPS (OBS), ohne Chat mit Namen anderer:

1. Einstellungen öffnen (`/sg`), durch zwei Seiten gehen, einen Schalter umlegen.
2. Scoreboard und Tab-Liste in den Dwarven Mines, dann Warp in den Garden: die Zeilen wechseln.
3. Storage-Overlay öffnen, über Items fahren (Preis im Tooltip).
4. Heart of the Mountain: Tooltip eines Perks mit den Kosten.
5. Ein Commission-Abschluss mit dem Titel „DONE“.
6. Appearance: Theme von Glassy auf SkySupra auf Cupertino.

Als `clip-settings.mp4`, `clip-scoreboard.mp4` … nach `brand-incoming/`. Ich schneide sie zu, mache sie klein und baue sie als
eigene Reihe „In the game“ ein. Soft-Cheats dabei gesperrt lassen.
