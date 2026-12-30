# Minimap pro Insel – Plan (23.12.2026)

Wunsch des Besitzers, wörtlich: „plane wirklich eine Minimap die aber jede Island wie in fps spielen mit npc ores quest und co anzeigt mit
Spieler Punkt und alles“, dazu am 24.12.2026: „ich möchte die map von oben in farben sehen“ und, nachdem er sie gezeichnet gesehen hatte: „Ich will dass die minimal und Karte jeden
Block als 1 Pixel anzeigt Detail genau und nicht verschwommen sondern echt als würde man wirklich von oben direkt runter schauen“. Die HUD-Karte aus 6.2 kommt damit nicht zurück: Sie
war ein Missverständnis; das eigene Bild gehört auf die Karte, die im Hub hängt (`world/HubMap`).

**Stand 24.12.2026: Phasen 1 und 2 sind gebaut, der Boden besteht aus den echten Blöcken** (Paket `map/`, `gui/TurnedPicture`), aber **nur in Test-Bauten**: `gradlew build -Ppreview=map`
schreibt `preview=map` in die Jar (`Preview.MAP`). Ohne diesen Schalter gibt es weder die Seite in den Einstellungen noch Karte, Taste oder `/sg map`; `verifyStore` und `tools/build_all.sh`
lehnen eine Jar mit ihm ab. **Das bleibt so: Hypixel zählt Minimaps zu den nicht erlaubten Dingen (Abschnitt 5).** Die erste Fassung mit gezeichnetem Boden lief am 24.12. in seinem Spiel ohne
Fehler im Log; große Karte und echte Blöcke sind im Spiel noch nicht gesehen. Einschalten: `/sg` → Navigation → Minimap (ab Werk aus); die große Karte öffnet M (einmal vergeben, wenn die
Taste frei war) oder `/sg map`, auch ohne die kleine. Phasen 3 und 4 sind offen.

![Muster: große Karte vom Hub, vier Minimaps](brand/minimap-muster.webp)

Das Muster zeigt den allerersten Entwurf, aus den Wegen gezeichnet; der Boden sieht heute anders aus.

## 1. Die Entscheidung: die echten Blöcke, dazu Zeichen aus Wegdaten

| Weg | Urteil |
|---|---|
| **Blöcke aus der Welt lesen** (seit dem 24.12.2026, sein Wunsch) | Jeder Block ein Pixel, in der Farbe seiner Oberseite, wie man ihn von oben sieht. Liest nur, was der Server ohnehin geschickt hat; schickt nichts, fragt nichts an. Man sieht nur, wo man schon war. Verboten ist es nach Hypixels Liste wie jede Minimap (siehe 5.) |
| Aus den Wegen der Inseln zeichnen | Die erste Fassung. Ruhig und überall sofort da, aber erfunden: Bäume, Häuser und Felder standen nicht dort, wo sie im Spiel stehen. Geblieben ist davon nur der dunkle Umriss des Landes, das man noch nicht gesehen hat |
| Fertige Kartenbilder anderer Mods | Nein: fremde Bilder, Regel „nichts aus Minecraft, anderen Packs oder dem Netz in die Jar“ |

Für Zeichen, Namen und Wege vorhanden sind **19 Inseln** (Hub, Park, Galatea, Torrhus, Jerry's Workshop, Rift, Safari, End, Crimson Isle, Gold Mine, Dungeon Hub, Bayou,
Lotus, Deep Caverns, Dwarven Mines, Crystal Hollows, Farming Islands, Spider's Den, Glacite Tunnels) mit rund 32.000 Wegpunkten, rund 600
NPC-Plätzen, allen Gebietsnamen, den Warps, 277 Fairy Souls und den Erzstellen der Glacite Tunnels. Quelle: SkyHanni-REPO (MIT), gebaut mit
`tools/shrepo_graphs.py`. Private Island, Garden und seit dem 26.12.2026 die Glacite Mineshafts haben keine Wege, aber eine Karte (nur Blöcke; ein Mineshaft ist jedes Mal ein anderer und
wird nicht behalten). Ohne Karte bleiben Dungeons (sein Wort vom 26.12.: „nicht im Dungeon“), Kuudra und die Dark Auction.

## 2. Wie sie aussieht

- **Jeder Block ein Pixel (24.12.2026, sein Wunsch):** Die Farbe ist das Mittel der Oberseite des Blocks, in den Texturen, die gerade geladen sind, Gras und Laub in den Farben ihres Bioms.
  Wasser und Glas lassen durchscheinen, was darunter liegt. Licht kommt von Nordwesten: Kanten sind heller oder dunkler, was höher ist, wirft einen kurzen Schatten – so sieht man Dächer,
  Bäume und Klippen. Vergrößert wird nur mit harten Kanten, nie verschwommen; Zoom „Far“ zeigt bei GUI-Größe 2 genau einen Block je Bildschirmpunkt.
- **Unter einem Dach:** In einer Höhle ist die Welt über deinem Kopf aufgeschnitten und man sieht nur die Höhle, in der man steht (alles, was mit zwei Blöcken Luft mit ihr verbunden ist); der
  Rest ist Fels. Häuser, Brücken und enge Gassen zählen nicht als Höhle: Dort bleibt der Blick von oben. Entschieden wird es an 25 Stellen rund um dich, am echten Hub nachgeprüft.
- **Was man noch nicht gesehen hat,** ist dunkel: Der Umriss des Landes kommt aus den Wegen, damit man weiß, wo es weitergeht. Was man gesehen hat, bleibt auf der Karte und ist beim nächsten
  Besuch wieder da (`config/skyglass/maps/<insel>.map`), außer in den Crystal Hollows, auf Inseln von Spielern und im Garden: die sind jedes Mal anders oder gehören jemandem.
- **Minimap (HUD):** Glassy rund mit dünnem Glasring und „N“ am Rand; Classic eckig, flach, Spielschrift. Du bist der weiße Pfeil in der Mitte mit
  hellem Blickfeld. Sie dreht sich mit dir wie in Shootern; ein Schalter hält Norden oben. Zoom mit zwei Tasten: ein Block ist 1, 2 oder 4 Bildschirmpunkte groß (bei GUI-Größe 2 sind das 220, 110 oder 55 Blöcke).
- **Ruhig:** höchstens vier Namen gleichzeitig, der Rest nur als Punkt. Was am Rand liegt und wichtig ist (Ziel, Quest), klebt als kleiner Pfeil am Ring.
- **Stockwerke:** Was auf deiner Höhe liegt (± 14 Blöcke), ist hell, der Rest blass. So bleiben Dwarven Mines und Crimson Isle lesbar.
- **Große Karte (M oder `/sg map`, Phase 2):** ganze Insel, ziehen, zoomen dorthin, wo die Maus ist. Klick auf etwas = der Weg dorthin startet (`Navigator`, wie `/sg goto`) und
  die Karte geht zu; Rechtsklick auf einen Warp = sein `/warp`-Befehl (ein Klick, ein Befehl). Suche nach NPC, Warp, Ort oder Wegpunkt mit Entfernung, der beste Treffer zuerst; darunter, wie viele
  NPCs auf anderen Inseln so heißen (öffnet deren Liste). Vier Filter mit Anzahl: NPCs, Warps, Orte, Wegpunkte. Der Regler rechts wählt das Stockwerk: ganz oben alle, von oben gesehen; der
  kleine Pfeil ist deine Höhe. Sie beginnt mit allen Stockwerken, in einer Höhle mit deinem. Je näher, desto mehr Namen, keiner über einem anderen. Esc leert erst die Suche, dann schließt es.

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
| **Mobs, Leichen und Ausgang im Glacite Mineshaft** (gebaut 26.12.2026, sein Wunsch) | `MapMobs`: was `MineshaftEsp` als Mob, Leiche oder Ausgang erkennt, gleiche Reichweite; Schalter „Mobs in a mineshaft“ | nur cheat |
| Mobs anderswo, Spieler, Erzblöcke in der Nähe | was das ESP ohnehin zeigt, gleiche Schalter, gleiche Reichweite, **ab Werk aus** | nur cheat |

Die Karte der Crystal Hollows (`mining/HollowsMap`) geht darin auf: eine Karte überall statt zweier Karten nebeneinander.

## 4. Technik (FPS zuerst)

- **Aufnehmen (`BlockWorld`):** Jeder Chunk, den das Spiel bekommt, wird einmal angesehen, und noch einmal, wenn sich ein Block darin ändert (2 s danach, weil es meist mehrere sind). Der Faden des
  Spiels macht davon nur eine Kopie (im Schnitt 3 µs, höchstens 0,5 ms je Tick), alles andere macht der Faden der Karten (`MapPainter`, einer für beide, niedrige Priorität). Ist keine Karte an,
  passiert nach einer Minute nichts mehr.
- **Farben (`BlockTops`):** Beim ersten Mal wird das Modell eines Blocks von oben angesehen, 16 × 16 Felder: was oben liegt zuerst, dann, was durchscheint. Gemittelt wird das Licht, nicht der
  Farbwert, sonst werden gemusterte Blöcke zu dunkel. Mit anderen Paketen wird alles neu angesehen.
- **Ein Chunk (`BlockTile`)** kennt von jeder seiner 256 Säulen alle Böden: Höhe, Dach darüber, Farbe. Daraus lässt sich der Blick von oben malen und der in eine Höhle, ohne die Welt noch einmal zu fragen.
- **Behalten (`BlockFile`):** höchstens alle drei Minuten und beim Verlassen, erst nach 30 s auf der Insel (direkt nach einem Warp steht manchmal noch der alte Name da). Der ganze Hub sind 0,9 MB; schreiben
  0,25 s, lesen 0,06 s, beides nicht im Faden des Spiels. In der Datei stehen nur Höhen und Farben, keine Blöcke: Jede Minecraft-Version kann sie lesen.
- **Malen (`MapGround`, `BlockGround`):** ein Bild, ein Pixel je Block. Für die Minimap das Stück um dich (256 bis 1024 breit), neu nach etwa 20 bis 90 Blöcken Weg, bei einer anderen Höhle, nach einem Sprung und wenn
  etwas Neues gesehen wurde, höchstens viermal je Sekunde. Gemessen auf seinem PC neben dem laufenden Spiel: der ganze Hub (849 × 470) in rund 25 ms. Die große Karte hat **ein** Bild der ganzen Insel, das
  beim Ziehen und Zoomen dasselbe bleibt. Jenseits des Bildes geht sein Rand weiter (`Pictures.held`), nicht das Bild von vorn.
- Pro Bild auf dem Schirm bleibt: ein Stück dieses Bildes, ein Bündel Zeichen (`SheetBatch`), höchstens vier Wörter. Welche Zeichen zu sehen sind, wird viermal je Sekunde bestimmt. Effects Aus/Minimal: keine
  Bewegung außer dem Drehen.
- **Ein Block ist auf der großen Karte immer eine ganze Zahl Bildschirmpunkte** und liegt genau auf ihnen (`MapView.even`), auf der Minimap ebenso, solange Norden oben ist. Dreht sie sich mit, liegen die Blöcke schräg zu den
  Bildschirmpunkten; scharf bleiben sie auch dann.
- Paket `map/`, außer dem Boden: `MapData` (Wege, Gebiete und Zeichen einer Insel), `MapMarks` (was wo steht und welche vier Namen), `MapSigns` (die Punkte), `MiniMap` (HUD-Element). Für beide Karten: `MapHere` (die Insel,
  auf der du bist, deine Wegpunkte, dein Weg), `MapWay` (die Linie), `MapPicture` (ein Bild auf der Grafikkarte), `MapDraw` (Zeichen, Pfeil, Namen). Die große: `MapScreen` (Fenster), `MapView` (Ausschnitt, Zoom), `MapNames`
  (welche Namen Platz haben), `MapSearch`. Einstellungen: eine Seite „Minimap“.
- Tests ohne Spiel: `BlockTopsTest` (die Farben echter Blöcke), `BlockTileTest` (Böden, Dächer, Wasser, Datei), `BlockWorldTest` (das Aufnehmen in einer nachgebauten Welt: was wann angesehen und was behalten wird),
  `MapGroundTest` (ein Block = ein Pixel, Höhlen, Gassen, Licht), jedes Zeichen am richtigen Ort, Bilder in beiden Themes (`look/`). Die Landschaft in den Bildern ist erfunden (`BlockLand`): Eine Aufnahme von Hypixels
  Inseln gehört nicht ins Repo.

## 5. Hypixels Regeln – ehrlich

Die offizielle Seite [Hypixel Allowed Modifications](https://support.hypixel.net/hc/en-us/articles/6472550754962-Hypixel-Allowed-Modifications) (gelesen am 24.12.2026) nennt Minimaps bei den Anzeigen auf dem Schirm
ausdrücklich als **nicht erlaubt**. Sie macht keinen Unterschied zwischen Karten, die gezeichnet sind, und solchen, die die Welt lesen. Was nicht klar erlaubt ist, soll man als verboten ansehen; jede Mod
benutzt man auf eigenes Risiko. Das gilt für jede Minimap, auch für die anderer Mods, die sie trotzdem anbieten.

Daraus folgt:

- Sie erscheint **in keinem Release**, auf keiner Seite, auch nicht in cheat, und steht nicht im `CHANGELOG.md`. Sie bleibt in seinen Test-Bauten; ob er sie dort benutzt, entscheidet er. Ausschalten: `/sg` → Navigation → Minimap.
- Sie zeigt keine Spieler, Mobs nur im Glacite Mineshaft (sein Wunsch vom 26.12.2026), schickt nichts an den Server und fragt ihn nichts. Das ändert nichts an der Regel.
- Die Frage an den Support, die hier stand, hat sich erledigt. Neu fragen lohnt nur, wenn Hypixel die Seite ändert.

## 6. Phasen (jede ein Test-Build)

1. **Boden und Minimap (gebaut, nur Test-Bau):** Pfeil, Drehen, Zoom, NPCs, Warps, Namen, beide Themes.
2. **Große Karte (gebaut, nur Test-Bau):** Suche, Filter, Stockwerke, Klick startet den Weg; dein Weg und deine Wegpunkte auf beiden Karten. Danach, auf seinen Wunsch, der Boden aus den echten Blöcken.
3. **Quests und Erze:** Commissions, Tunnel-Erze, Souls, Relics, Diana, Pests, Races; wichtige Ziele am Ring.
4. **Aufräumen:** Crystal-Hollows-Karte geht darin auf, Garden-Raster, Feinschliff nach seinem Test; dann erst weitere Live-Punkte in cheat, wenn er sie will (die Mobs im Mineshaft sind seit dem 26.12.2026 da).

## 7. Was er entscheidet

- Rund und mitdrehend als Standard (wie im Muster)?
- Live-Punkte in cheat: im Mineshaft ja (26.12.2026). Mobs auf anderen Inseln und Erzblöcke: noch offen.
- Ob er sie trotz der Regel auf Hypixel benutzt. Veröffentlicht wird sie nicht.
