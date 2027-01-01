# Plan: SkyGlass für Augen und Ohren (01.01.2027)

Ziel: Himmel, Licht, Welt, Items und Klang wirken wie aus einer Hand. Nichts davon ist gebaut, solange hier nicht „fertig“ steht.

## Der Stil, für alles gleich

- Große ruhige Flächen, 3 bis 5 Töne je Material, Licht von oben links, eine saubere Kontur, höchstens ein Glanz.
- Dunkles, leicht bläuliches Grundgefühl. Kräftige Farbe nur dort, wo etwas wichtig ist.
- Klang: kurz, klar, wenig Bass, alles in C-Moll wie die vorhandenen SkyGlass-Klänge.
- Alles hat Aus / Minimal / Voll. Kein neues HUD, keine Karten.

## Was es schon gibt

- Himmel: fünf fremde Himmel zur Auswahl, kein eigener. Kein Unterschied zwischen den Inseln.
- Licht: ein Farbfilter für alles (`visuals.fsh`), von Hand einzustellen.
- Welt: eigene saubere Texturen für Gemstones, Erze, Glacite, graues Gestein, Grubenholz, dunklen Schnee und Stein. Der Rest stammt aus der gewählten Grundlage.
- Items: fast alle SkyBlock-Items haben eine Textur, viele davon mit Rauschen und ausgefransten Kanten.
- Klang: vier Klangpakete der Mod, zehn Gemstone-Klänge, zwölf Gruppen im Pack. Keine Umgebungsklänge der Inseln.

## Phasen

### 1. Himmel (Mod)
Eigener Himmel, von der Mod gezeichnet, ohne fremde Bilder: Verlauf für Tag, Abend und Nacht, klare Sterne, eigener Mond und eigene Sonne, weiche Wolken, in der Nacht ein ruhiges Polarlicht.
Jede Insel bekommt ihre Stimmung, mit weichem Übergang beim Warpen:

| Insel | Himmel |
|---|---|
| Hub | klarer Tag, violette Nacht |
| Garden, Farming | warmer Morgen |
| Park, Galatea | grünes Licht, Dunst, Glühpunkte |
| Spider's Den | trüb, rötlicher Mond |
| The End | tiefes Violett, Sternennebel |
| Crimson Isle | Glut am Horizont |
| Jerry's Workshop | kaltes Blau, Polarlicht |
| Rift | fremde Farben, zwei Monde |

Fertig, wenn: vier Entwürfe gezeigt, einer gewählt, jede Insel eingestellt, Himmel des Packs ruht automatisch.

### 2. Licht und Luft (Mod)
Nebelfarbe und Farbstimmung je Insel, auch unter Tage (Dwarven Mines, Hollows, Mineshaft, Dungeon), wo man keinen Himmel sieht. Dazu Regen, Schnee und Wasserfarbe im selben Stil. Die Farbe der Gemstones bleibt gut unterscheidbar.

### 3. Welt (Pack)
Neue Grundlage „SkyGlass“ für Blöcke, eigenständig gezeichnet, Insel für Insel: Mines und Mineshaft fertig machen, Hub, Galatea und Park, Garden, Hollows, Crimson Isle, End und Spider's Den, Dungeons. Toy Car und die anderen bleiben wählbar.

### 4. Items (Pack)
Wie das Silk-Edge Sword: gleiche Form, sauber neu. Reihenfolge: Schwerter (129 Texturen im Ordner), Bögen und Zauberstäbe, Werkzeuge, Rüstung, Angeln, Accessoires, Pet-Items und der Rest. Jede Gruppe erst als Übersichtsbild, dann ins Pack.

### 5. Klang (Mod und Pack)
Leise Umgebung je Insel (Wind, Höhle, Wald, Glut), ohne Melodie in Dauerschleife. Saubere Klänge für Treffer, Fähigkeiten, Warp, Menüs, Angeln, Dungeon und seltene Drops. Jede Gruppe einzeln schaltbar, Hörprobe vor dem Einbau.

### 6. Kleinteile (Pack und Mod)
Partikel, Pfeile, Truhen, Portale, Verzauberungsglanz, Treffer- und Fähigkeiteneffekte, Gegner, Menühintergründe.

### 7. Zusammenspiel
Drei fertige Zusammenstellungen: Ruhig, Normal, Voll. Messung von FPS, Ladezeit und Grafikspeicher, dann Feinschliff nach seinem Spieltest.

## Feste Grenzen

- FPS zuerst: Jede Phase wird mit und ohne gemessen. Kostet etwas spürbar FPS, wird es einfacher gemacht oder ist auf Minimal aus.
- Texturblätter bleiben bei 8192, kein Sprung auf 16384.
- Gemstones und die Risse beim Abbauen bleiben, wie sie sind.
- Eigenes (Himmel, Klänge, neue Grundlage) enthält nichts Fremdes und darf später veröffentlicht werden. Bearbeitete Fremdtexturen bleiben privat.
- Läuft ein Iris-Shader, macht die Mod ihren Himmel und ihre Farben aus.

## Offen

- Geprüft (01.01.2027): `SkyRenderer` zeichnet in 26.2, 26.3 und 26.4 in einem eigenen Schritt. 26.2 hat einzelne Methoden, ab 26.3 eine gemeinsame `render`. Der Weg ist also da, gebaut ist er noch nicht.
- Entwürfe: `tools/dev/sky_drafts.py` (A Glas, B Weich, C Aurora, D Kosmos). Sein Wunsch (01.01.2027): statt A bis D eine Mischung aus hellem Tagesblau und tiefem, kaltem Blau, **ohne Wolken und ohne Sterne**. Dafür E Hell, F Mitte, G Tief (`sky_drafts.py <bild> 560 ice`), die Stufe steht aus.
- **Entschieden (01.01.2027): „alles gleich bitte in tag immer tag".** Ein Himmel für alle Inseln, immer Tag. Die Tabelle mit eigenen Stimmungen je Insel gilt damit nicht mehr. Gebaut: `world/ClearSky`, Shader `core/clear_sky`, Schalter „SkyGlass sky" (Vorgabe aus) und „Blue of the sky" (Light, Medium, Deep = E, F, G).
- Ob Skyboxify neben dem eigenen Himmel bleiben kann oder für ihn pausieren muss.

## Stand (01.01.2027, abends): alle Phasen umgesetzt, im Spiel noch nicht gesehen

- **2 Licht und Luft:** `world/Mood` (Nebel unter Tage, Lichtton höchstens ein Zehntel, Wasser ein klares Blau über `BiomeMixin`), Schalter „Light and air of the islands“ Off/Minimal/Full, Vorgabe aus.
- **3 Welt:** 231 Blöcke, aus nichts gezeichnet (`SkyGlass-Textures/source/look_blocks.py`), eigener Schalter „SkyGlass-Welt“ im Pack. Liegt über dem Base-Pack, unter Dark Snow, Dark Stone und allen Mining-Schichten. Bewegte Texturen und Blöcke der Mining-Schichten bleiben.
- **4 Items:** `look_items.py` mit `calm_items.py`, automatisch gezeichnet, nicht einzeln von Hand. Gemstones, Mining-Werkzeuge, Drills und Silk-Edge Sword bleiben.
- **5 Klang:** `sound/Ambience`, sieben Schleifen aus `tools/dev/ambience.py`, Schalter „Sounds of the islands“ Off/Quiet/Normal. Treffer, Warp, Menüs, Angeln, Dungeon und Drops deckt das Pack schon mit zwölf schaltbaren Gruppen ab; daran wurde nichts geändert.
- **6 Kleinteile:** `look_small.py`, Schalter „SkyGlass-Partikel“: Partikel, Regen, Schnee, Portal, Verzauberungsglanz. Pfeile, Truhen und Gegner sind nicht neu.
- **7 Zusammenspiel:** „Sky, air and effects at once“ mit Calm, Normal, Full. FPS, Ladezeit und Grafikspeicher sind noch nicht im Spiel gemessen.
