# Minimap pro Insel – Plan (23.12.2026)

Wunsch des Besitzers, wörtlich: „plane wirklich eine Minimap die aber jede Island wie in fps spielen mit npc ores quest und co anzeigt mit
Spieler Punkt und alles“. Das ist ein **Plan**, gebaut ist noch nichts. Die HUD-Karte aus 6.2 kommt damit nicht zurück: Sie war ein
Missverständnis; das eigene Bild gehört auf die Karte, die im Hub hängt (`world/HubMap`).

![Muster: große Karte vom Hub, vier Minimaps](brand/minimap-muster.webp)

Das Muster ist aus den Daten gezeichnet, die heute schon in der Mod liegen – nicht aus dem Spiel fotografiert.

## 1. Die Entscheidung: eine eigene Karte aus Wegdaten

| Weg | Urteil |
|---|---|
| **Aus den Wegen der Inseln zeichnen** (empfohlen) | Eigener Stil, kein fremdes Bild, nichts Neues in der Jar, auf jeder Insel gleich. Jeder Weg wird als breites Band gezeichnet; zusammen ergeben die Bänder den Boden, auf dem man läuft |
| Fertige Kartenbilder anderer Mods | Nein: fremde Bilder, Regel „nichts aus Minecraft, anderen Packs oder dem Netz in die Jar“ |
| Blöcke live aus der Welt lesen (wie Xaero) | Nein: genau das ist die Art Minimap, die auf Hypixel als verboten gilt (siehe 5.), und es kostet Bilder pro Sekunde |

Vorhanden sind **19 Karten** (Hub, Park, Galatea, Torrhus, Jerry's Workshop, Rift, Safari, End, Crimson Isle, Gold Mine, Dungeon Hub, Bayou,
Lotus, Deep Caverns, Dwarven Mines, Crystal Hollows, Farming Islands, Spider's Den, Glacite Tunnels) mit rund 32.000 Wegpunkten, rund 600
NPC-Plätzen, allen Gebietsnamen, den Warps, 277 Fairy Souls und den Erzstellen der Glacite Tunnels. Quelle: SkyHanni-REPO (MIT), gebaut mit
`tools/shrepo_graphs.py`. Ohne Wege und darum ohne Karte: Mineshafts, Kuudra, Dungeons (dort gilt sowieso „keine Dungeon-Features“), Private
Island. Der Garden bekommt sein Raster aus 5 × 5 Plots.

## 2. Wie sie aussieht

- **Minimap (HUD):** Glassy rund mit dünnem Glasring und „N“ am Rand; Classic eckig, flach, Spielschrift. Du bist der weiße Pfeil in der Mitte mit
  hellem Blickfeld. Sie dreht sich mit dir wie in Shootern; ein Schalter hält Norden oben. Zoom mit zwei Tasten (60 / 120 / 240 Blöcke).
- **Ruhig:** höchstens vier Namen gleichzeitig, der Rest nur als Punkt. Was am Rand liegt und wichtig ist (Ziel, Quest), klebt als kleiner Pfeil am Ring.
- **Stockwerke:** Was auf deiner Höhe liegt (± 14 Blöcke), ist hell, der Rest blass. So bleiben Dwarven Mines und Crimson Isle lesbar.
- **Große Karte (Taste):** ganze Insel, ziehen und zoomen, Suche nach NPC oder Ort, Filter je Art, Stockwerk-Regler. Klick auf einen Punkt = der
  Weg dorthin startet (`Navigator`, wie `/sg goto`).

## 3. Was darauf steht

| Zeichen | Woher | Ausgabe |
|---|---|---|
| Du, dein Weg, deine Wegpunkte | `Navigator`, `Waypoints` | beide |
| NPCs, Warps, Gebietsnamen | Wegdaten, `nav/Npcs` | beide |
| Fairy Souls, Enigma Souls, Relics (nur fehlende) | `FairySouls`, `EnigmaSouls`, `Relics` | beide |
| Erze: Glacite Tunnels genau, sonst das Gebiet der Sorte | `TunnelOres`, Wegdaten | beide |
| Quests: Gebiet deiner Commission, Jacob, Pest-Plots, Races | `CommissionGuide`, `garden/`, `HubRaces` | beide |
| Crystal Hollows: gefundene Bauwerke, Nucleus | `HollowsStructures` | beide |
| Diana: Burrows und geteilte Mobs in ihren Farben | `Diana`, `DianaParty`, `DianaColors` | beide |
| Mobs, Spieler, Erzblöcke in der Nähe | was das ESP ohnehin zeigt, gleiche Schalter, gleiche Reichweite, **ab Werk aus** | nur cheat |

Die Karte der Crystal Hollows (`mining/HollowsMap`) geht darin auf: eine Karte überall statt zweier Karten nebeneinander.

## 4. Technik (FPS zuerst)

- Der Boden einer Insel wird **einmal** gezeichnet, in einem Hintergrund-Faden, als ein Bild (höchstens 1024 × 1024), und beim Inselwechsel wieder
  freigegeben (`Pictures.smooth`). Pro Bild auf dem Schirm bleibt: ein rundes Stück dieses Bildes, ein Bündel Zeichen (`SheetBatch`), höchstens vier Wörter.
- Welche Zeichen zu sehen sind, wird viermal je Sekunde bestimmt, nicht in jedem Bild. Effects Aus/Minimal: keine Bewegung außer dem Drehen.
- Neues Paket `map/`: `MapGround` (Wege → Bild, reine Logik), `MapMarks` (was wo steht, reine Logik), `MiniMap` (HUD-Element), `MapScreen` (große
  Karte). Einstellungen: eine Seite „Map“ mit an/aus, Größe, Drehen, Namen, Filter; Startwert an, sobald er sie im Spiel gesehen und für gut befunden hat.
- Tests ohne Spiel: jeder Wegpunkt liegt auf gezeichnetem Boden (alle 19 Karten), jedes Zeichen am richtigen Ort, Bilder in beiden Themes
  (`look/`), Zeit für das Zeichnen einer Insel, Speicher. Im Spiel misst `/sg debug` die Bildzeiten mit und ohne Karte.

## 5. Hypixels Regeln – ehrlich

Die offizielle Seite „Allowed Modifications“ ließ sich nicht automatisch lesen; den Wortlaut zu Minimaps kenne ich also **nicht**. Gefunden (23.12.2026):

- Der Autor von SkyGuide schreibt, verboten seien Minimaps, die ihre Daten live aus der Welt lesen; seine nutzt fertige Bilder. Das ist seine Auslegung.
- SkyCubed (Fabric, 26.x) zeigt eine Karte mit NPCs als Minimap oder Vollbild und wird gepflegt.
- Im Forum sagen Nutzer „alle Minimaps sind verboten“; eine Antwort vom Team stand nicht dabei. Nach einem Suchauszug hat das Team früher einmal
  einfache Karten der Oberfläche erlaubt, ein Ratgeber von 2026 zählt Minimaps dagegen zu den nicht erlaubten Dingen. Beide Seiten ließen sich nicht
  öffnen, also nur ein Hinweis, kein Beleg.

Darum liest unsere Karte nichts aus der Welt und zeigt in legit außer dir keine Spieler und keine Mobs. Eine Zusage ist das nicht. **Vor dem
Veröffentlichen beim Support nachfragen**, Text zum Kopieren:

> Hi! I am working on a client mod for SkyBlock. Is a map of the island allowed if it is drawn only from data that is shipped with the mod (walkable
> paths, NPC positions, area names), reads nothing from the world, and shows no players or mobs - only my own position, my own waypoints and my own route?

## 6. Phasen (jede ein Test-Build)

1. **Boden und Minimap:** alle 19 Karten, Pfeil, Drehen, Zoom, Stockwerke, NPCs, Warps, Namen, beide Themes.
2. **Große Karte:** Suche, Filter, Klick startet den Weg, deine Wegpunkte.
3. **Quests und Erze:** Commissions, Tunnel-Erze, Souls, Relics, Diana, Pests, Races; wichtige Ziele am Ring.
4. **Aufräumen:** Crystal-Hollows-Karte geht darin auf, Garden-Raster, Feinschliff nach seinem Test; dann erst die Live-Punkte in cheat, wenn er sie will.

## 7. Was er entscheidet

- Rund und mitdrehend als Standard (wie im Muster)?
- Live-Punkte (Mobs, Erzblöcke) in cheat: ja oder gar nicht?
- Erst den Support fragen, dann bauen – oder Phase 1 schon für ihn lokal bauen und nur mit der Antwort veröffentlichen? Empfohlen: das Zweite.
