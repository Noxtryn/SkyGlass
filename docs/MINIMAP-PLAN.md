# Minimap pro Insel – Plan (23.12.2026)

Wunsch des Besitzers, wörtlich: „plane wirklich eine Minimap die aber jede Island wie in fps spielen mit npc ores quest und co anzeigt mit
Spieler Punkt und alles“, dazu am 24.12.2026: „ich möchte die map von oben in farben sehen“. Die HUD-Karte aus 6.2 kommt damit nicht zurück: Sie
war ein Missverständnis; das eigene Bild gehört auf die Karte, die im Hub hängt (`world/HubMap`).

**Stand 24.12.2026: Phase 1 ist gebaut** (Paket `map/`, `gui/TurnedPicture`), aber **nur in Test-Bauten**: `gradlew build -Ppreview=map` schreibt `preview=map` in die
Jar (`Preview.MAP`). Ohne diesen Schalter gibt es weder die Seite in den Einstellungen noch die Karte, `verifyStore` und `tools/build_all.sh` lehnen eine Jar mit ihm
ab. So kann nichts davon versehentlich erscheinen, bevor Hypixels Support geantwortet hat (Abschnitt 5); der Code selbst liegt seit 6.5 abgeschaltet im Repo. **Im Spiel ist sie noch nicht gesehen.** Einschalten: `/sg` →
Navigation → Minimap (ab Werk aus). Phasen 2 bis 4 sind offen.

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

- **Von oben in Farben (24.12.2026, sein Wunsch):** Jedes Gebiet hat seinen Boden (`map/MapSoil`, rund 70 Sorten): Wald grün mit Baumkronen, Wüste sandig, Crimson
  Isle rot zwischen Lava, Galatea im Meer, Minen im Fels. Häuser bekommen ein Dach (die Wege im Haus sind bekannt, der Grundriss ist nur ungefähr), Hänge Licht und
  Schatten. In Classic ist es ein Pixel je Block wie auf Minecrafts eigenen Karten. Das ist gezeichnet, **nicht aus der Welt gelesen**: Einzelne Bäume, Felder und Erzpunkte sind
  Schmuck, keine Orte; ein Gebiet mit falscher Farbe ist eine Zeile in `MapSoil`.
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

- Der Boden wird in einem Hintergrund-Faden als ein Bild gemalt (höchstens 1024 × 1024): das Stück um dich, neu erst nach etwa 20 bis 90 Blöcken Weg (je nach Zoom), auf einem
  anderen Stockwerk (höchstens zweimal je Sekunde) oder sofort nach einem Sprung. Jenseits des Bildes geht sein Rand weiter (`Pictures.held`), nicht das Bild von vorn.
  Gemessen auf seinem PC (24.12.2026, ohne Spiel): 60 bis 100 ms je Bild, auf 4K rund das Dreifache – alles nicht im Faden des Spiels. Pro Bild auf dem Schirm bleibt: ein rundes Stück dieses Bildes, ein Bündel Zeichen (`SheetBatch`), höchstens vier Wörter.
- Welche Zeichen zu sehen sind, wird viermal je Sekunde bestimmt, nicht in jedem Bild. Effects Aus/Minimal: keine Bewegung außer dem Drehen.
- Paket `map/`: `MapData` (Wege, Gebiete, Häuser, Zeichen einer Insel), `MapSoil` (die Farben), `MapGround` (daraus das Bild), `MapMarks` (was wo steht und welche vier
  Namen), `MapSigns` (die Punkte), `MiniMap` (HUD-Element); in Phase 2 dazu `MapScreen` (große Karte). Einstellungen: eine Seite „Minimap“; Startwert an, sobald er sie im
  Spiel gesehen und für gut befunden hat.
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

1. **Boden und Minimap (gebaut, nur Test-Bau):** alle 19 Karten in Farben, Pfeil, Drehen, Zoom, Stockwerke, NPCs, Warps, Namen, beide Themes.
2. **Große Karte:** Suche, Filter, Klick startet den Weg, deine Wegpunkte.
3. **Quests und Erze:** Commissions, Tunnel-Erze, Souls, Relics, Diana, Pests, Races; wichtige Ziele am Ring.
4. **Aufräumen:** Crystal-Hollows-Karte geht darin auf, Garden-Raster, Feinschliff nach seinem Test; dann erst die Live-Punkte in cheat, wenn er sie will.

## 7. Was er entscheidet

- Rund und mitdrehend als Standard (wie im Muster)?
- Live-Punkte (Mobs, Erzblöcke) in cheat: ja oder gar nicht?
- Veröffentlichen erst mit der Antwort des Supports; bis dahin bleibt sie in seinen Test-Bauten (so begonnen am 24.12.2026, sein Wort „mach einfach wie du denkst“).
