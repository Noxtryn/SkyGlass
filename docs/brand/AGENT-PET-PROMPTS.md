# ChatGPT-Prompts für das Agent Pet (SkyGlass AI)

Für ChatGPT Plus (mit Bilderzeugung). Prompts auf Englisch. Das Pet ist eine **eigene Figur** (kein bekanntes Wesen aus Spielen, Filmen
oder Minecraft), passend zum Glas-Stil von SkyGlass. Es sitzt klein unten rechts im Bild und bewegt sich nur leise: SkyGlass lässt es
im Code atmen (Bauch hebt sich leicht), blinzeln und minimal schwanken – darum brauche ich **dieselbe Figur in denselben Maßen** in
einigen Zuständen, nicht viele Animationsbilder.

## So geht's

1. Zuerst Prompt **01** (die Figur). „Make 3 more variations“ nachschieben, die schönste wählen.
2. Mit der gewählten Figur im selben Chat **02–06** nacheinander („same character …“), damit Größe, Pose und Lage gleich bleiben.
3. Alle Bilder als PNG mit durchsichtigem Hintergrund unter `brand-incoming/pet/` speichern: `01-pet.png`, `02-pet-eyes-closed.png`,
   `03-pet-talk.png`, `04-pet-listen.png`, `05-pet-think.png`, `06-pet-happy.png`.
4. Mir Bescheid sagen. Ich schneide sie gleich zu, lege Augen und Mund als eigene Ebenen an und baue Atmen und Blinzeln im Code.

**Regeln:** keine fremden Figuren oder Logos, kein Text im Bild, durchsichtiger Hintergrund, Figur mittig mit Rand.
Farben von SkyGlass: Nacht `#0E0F14` · Glas `#1C1C1F` · Himmelblau `#64D2FF` · Violett `#BF5AF2` · Mint `#63E6E2` · Weiß `#FFFFFF`.

---

## 01 – Die Figur

```
Design an original small companion creature for a game helper app called "SkyGlass". It is a friendly little glass spirit: a soft,
rounded body like a smooth pebble made of frosted glass, with a gentle inner glow shifting from sky blue (#64D2FF) to violet
(#BF5AF2) and a hint of mint (#63E6E2) at the edges, two large calm eyes, a tiny mouth, two small stubby arms resting on its belly,
and one small four-pointed sparkle floating just above its head like a thought. Calm, kind, a little sleepy, never scary.
Front view, sitting, centred, full body visible with generous empty space around it. Clean vector-like illustration with soft
shading and crisp edges, readable at 64 px and beautiful at 1024 px. Transparent background. No text, no letters, no existing
characters, no game logos. Square 1:1, 1024x1024.
```

## 02 – Augen zu (zum Blinzeln)

```
Same character, exactly the same pose, size, position, lighting and framing as the previous image. Only change: the eyes are
gently closed (soft curved lines), as in a calm blink. Everything else pixel-identical. Transparent background, 1024x1024.
```

## 03 – Sprechen

```
Same character, exactly the same pose, size, position and framing. Only change: the mouth is slightly open in a small friendly
"o" as if speaking softly, eyes open. Everything else identical. Transparent background, 1024x1024.
```

## 04 – Zuhören (aktiv nach „Hey <Name>“)

```
Same character, exactly the same size, position and framing. It is now attentive and listening: eyes a little wider and bright,
head tilted very slightly to one side, the sparkle above its head glows brighter, the inner glow a bit stronger. Calm, not
excited. Transparent background, 1024x1024.
```

## 05 – Nachdenken (während die KI antwortet)

```
Same character, exactly the same size, position and framing. It is thinking: eyes looking slightly up to the side, one little arm
raised to its chin, the sparkle above its head turns slowly into three tiny dots. Transparent background, 1024x1024.
```

## 06 – Freude (eine Aufgabe ist erledigt)

```
Same character, exactly the same size, position and framing. It is quietly happy: eyes closed in a smile (upward curves), a small
smile, both little arms raised just a bit, two or three tiny sparkles around it. Joyful but gentle, not wild. Transparent
background, 1024x1024.
```

## 07 – Pixel-Fassung für ganz klein (optional)

```
Pixel-art version of the same friendly glass spirit character, front view, sitting, on a 32x32 pixel grid. Crisp square pixels,
no anti-aliasing, at most 12 colours: sky blue #64D2FF, violet #BF5AF2, mint #63E6E2, white highlights and two darker shades.
One-pixel dark outline for contrast on any background. Transparent background, shown large (each pixel visible), 1024x1024.
```
