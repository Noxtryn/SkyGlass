# Abgleich je Insel, Grind und Skill (28.11.2026, Stand 1.56.32)

Wunsch des Besitzers (28.11.): erst jede Insel, jeden Grind und jeden Skill mit SkyHanni, Skyblocker, Feesh und SkyOcean abgleichen,
dann Bereich für Bereich und Feature für Feature sauber bauen. Diese Datei ist das Ergebnis und die Bau-Liste. Sie ersetzt für die
Planung `GAP-LIST.md` (bleibt als Nachschlagewerk) und ergänzt `DATA-FEATURES.md`.

**Wie geprüft wurde:** acht Teil-Prüfungen (Mining, Fishing, Farming, Foraging/Hunting, Combat/Slayer, Rift, Events/Hub/Insel,
Allgemein + Skills ohne Insel). Gelesen wurden nur Feature-Listen und Beschreibungen (SkyHanni `docs/FEATURES.md`, Skyblocker `README.md`
und `lang/en_us.json`, SkyOcean und Feesh auf GitHub/Modrinth, Firmament), **kein fremder Code**. Jeder Punkt wurde gegen den heutigen
SkyGlass-Code gegrept. Danach nach den Regeln aus `CLAUDE.md` gefiltert:
- keine Dungeons, kein Kuudra, keine Rancher's Boots;
- keine neuen HUD-Karten und keine Karten neben Menüs;
- keine neuen Moments, keine eigenen Chatzeilen;
- nie Makros, Automatisierung oder fremde Dienste;
- Ironman-tauglich.

**Wellen** (je Bereich):
- **W1 – sofort baubar:** nur vorhandene Daten, bekannte Texte oder Spielfakten. Wird gebaut, ungeprüfte Stellen kommen in `HANDOFF.md`.
- **W2 – braucht einen Dump:** Menü (Strg+Shift+D), Board (`/sg board dump`), Umgebung (`/sg dump nearby`) oder einen Chat-/Partikel-Mitschnitt.
- **W3 – braucht eine MIT-Datei** aus NEU-REPO oder SkyHanni-REPO. Heruntergeladen wird nur mit Ok des Besitzers, Lizenztext liegt daneben.

## 0. Fehler, die der Abgleich gefunden hat (zuerst)

| # | Fehler | Datei | Richtig |
|---|---|---|---|
| F1 | Ironman: Leichen-Wert nutzt Bazaar/BIN | `mining/CorpseProfit.finish` | NPC-Wert auf Ironman |
| F2 | Ironman: Besucher-Kosten nutzen den Bazaar | `garden/Visitors.price` | Bestand statt Coins (siehe Farming W1) |
| F3 | Ironman: Museum-Liste nach BIN, Klick `/ahs`/`/bz` | `data/Museum` | auf Ironman „hast du / craftbar“, kein AH-Klick |
| F4 | Vampire-Slayer: Questkosten sind Motes, nicht Coins | `board/SlayerCalc`, `track/Tracker`, `combat/SlayerHelper` | als Motes zeigen, nicht vom Coin-Profit abziehen |
| F5 | Trophy „FIRST“ hängt an `count` statt an `has` | `fishing/FishingChat` | nur bei wirklich neuer Stufe |
| F6 | Diana: jede Party-Koordinate in 10 min nach dem Graben gilt als INQUISITOR | `events/Diana` (Z. 79–80) | nur mit Inquisitor-Wort in der Zeile |
| F7 | Zealot-Zähler zählt fremde Kills mit | `combat/Alerts.tick` | nur Kills mit eigenem letzten Treffer |
| F8 | Kuudra-Reste: Katalog-Zeile „…Kuudra prestige“, `kuudra`-Warps in `ChatSuggest` | `settings/Catalog`, `chat/ChatSuggest` | entfernen |
| F9 | Wichtige Infos hängen an archivierten Moments: Kill-Zeit seltener SC, Golden/Diamond Goblin, Leichen-Wert, Pristine, Hoppity-Hasen, Slayer SLAIN/FAILED | div. | Goblin = Titel (handeln); Rest als Board-/Kartenzeile |
| F10 | Rift-Ender-Chest könnte die Overworld-Seiten „ec:n“ überschreiben | `storage/StorageOverlay`, `planner/Stock` | im Rift nicht speichern/zählen (Titel per Dump prüfen) |
| F11 | Fishing-Abschnitt fehlt auf Galatea und in den Crystal Hollows | `board/Island.fishing()` | beide Inseln dazu |
| F12 | Sky Mall, HotM-, Forge- und Goblin-Zeilen sind unsichtbar (`boardHotm`, `boardCommissions`, `boardAlerts` standardmäßig aus) | `GlassConfig` | Sky Mall unabhängig; Standards prüfen |

## 1. Mining (Gold Mine, Deep Caverns, Dwarven Mines, The Mist, Crystal Hollows, Glacite Tunnels, Mineshafts)

**Vorhanden:** Commissions (Karte, Guide nur in den Tunneln, Titel, Menü-Rahmen), HotM (Tooltip-Kosten, Stufe/Tokens auf dem Icon,
Board), Powder (Board /h, Powder-Chests), Ore/Gem-ESP (22 Sorten), Break-Timer, Fetchur/Puzzler, Ghosts (Karte, Looks, Geld, MMM),
Hollows (Karte, Strukturen, Metal Detector, Wishing Compass, Nucleus, Würmer), Kälte, Mineshaft-ESP (Leichen, Schlüssel, Eingang),
Fossil-Solver, Forge-Planer, Lift/Deep-Routen.

- **W1:**
  - Goblin-Titel (Golden/Diamond, handeln).
  - Leichen je Art auf der Profit-Karte (mit F1).
  - Portal-Restzeit am Mineshaft-Umriss („22 s“).
  - Würmer/Scatha-Cooldown als Board-Zeile.
  - „FORGE READY · Mithril Plate“-Titel.
  - Sky Mall unabhängig von `boardHotm`.
  - Leistbare HotM-Perks: Stufenzahl grün.
  - „Aus dem Sack“-Taste über fehlender Zutat (ein `/gfs`).
  - Commission-Weg und Umriss auch in Dwarven Mines und Crystal Hollows.
  - Commission-Mobs leuchten, solange die Commission offen ist.
  - Fossil Muncher (Rätsel → Fossil, Titel + Bestand).
  - Leichen/Excavation/Nucleus-Block in einer Chatzeile mit Wert.
  - Kälte-Schwelle wählbar.
  - Pity-Schätzung „≈ 6 min“.
- **W2:**
  - Precision-Mining-Box (Partikel), Flowstate (Lore/Action Bar).
  - Pickobulus-Vorschau, Pickonimbus-Balken (NBT).
  - Excavator: Powder als Zahl und keine Tooltips.
  - Töne stumm (Sound-IDs).
  - Commission-Fortschritt als Zahl.
- **W3:**
  - Tunnel-Wegnetz (SH-REPO-Graph, falls vorhanden).
  - Routen-Import im Coleweight-Format (eigenes Format, kein Download nötig → W1, aber M).

## 2. Fishing (alle Gewässer, Trophy, Lava, Hollows, Galatea, Events)

**Vorhanden:** Biss mit Hypixels Countdown, Smooth bobber, 89 Fangzeilen, Titel und mythischer Auftritt, Seekreaturen-Karte (aus),
kompakte Fangzeilen, Trophy (Zählung, Titel, Sammlung), Golden Fish, Geysir, Hotspots, fremde Haken/Chum aus, Würmer, Recap, Profit.

- **W1:**
  - F11 und Fishing-Zeilen ohne Karte: „Golden Fish 6:12“, „Totem 2:41“, „Nearby 7/10 · 4:12“, „Jawbus 45 %“, „Last kill 23.4 s“,
    „Worms 7/10“.
  - Fußnote zu den nötigen Hypixel-Einstellungen (Fishing Status Holograms, Sea Creature Chat).
  - Trophy-Duplikate (Bronze/Silber) ausblenden, F5.
  - Bobber-Timer (Sekunden im Wasser/Lava, grün ab 20 s).
  - „Seit der letzten X“ je Kreatur und Drop je Kreatur in der Fang-/Drop-Zeile.
  - Fangbedingung im Hover der Trophy-Zeile (Wiki-Fakten).
  - Fishing Festival (Marina-Perk) als Erinnerung + Board-Zeile.
  - Totem-Titel 30 s vor Ablauf.
  - Spirit Mask wieder bereit.
- **W2:**
  - Köder-Zeile und Titel bei keinem Köder, Fishing Bag aus.
  - Ruten-Teile als Kürzel auf dem Slot.
  - Odger-Zahlen auf den Slots.
  - Hotspot-Art farbig.
  - Flares in der Power-Orb-Kapsel.
  - Sulphur-Skitter-Box, Thunder Sparks.
  - Reindrake in der Lobby, Sack voll, Bottle-Ladung in %.
- **W3:** Fillets im Tooltip (SH-REPO `TrophyFish.json`).

## 3. Foraging & Hunting (Park, Galatea mit Moonglade/Torrhus, Critter Safari)

**Vorhanden:** Foraging-Karte, Titel, Baum durch Wände, Wetter, Hives, Helix, Schutzbäume, Hideonleaf/sun, Hunting-ESP je Mob, Lasso,
Safari (ESP, Guide, Kapsel-Flug, Vorhalt), Shards (alle Wege), HotF-Stufen/Tokens, Board-Zeilen.

- **W1:**
  - Floor Drops auch in Moonglade/Torrhus (Safari-Erkennung).
  - Hunting-Chatspam kürzen (Capture, Loot Share, doppelte Shards).
  - AIR-Titel auch ohne Angel.
  - Phantome auch im Safari stumm.
  - Logs/h auf der Foraging-Karte.
  - Huntrap-Fehlklick-Schutz.
  - Contest-Ergebnis als eine Chatzeile.
- **W2:**
  - Shard-Paket: Attribut-Stufe als Zahl, Syphon-Rahmen, Tooltip „Level 4/10 · 12 to max“, Aus-Marke (mit W3 `attribute_shards.json`).
  - HotF-Kosten aller Perks (Lore je Stufe).
  - Beacon-Tuner-Löser.
  - Fusion-Anzeige.
  - Safari-ESP-Reste (Rockmite, Duplico, Snoozle, Gemzie).
  - Agatha-/Essence-Shop-Zeilen.
- **W3:**
  - Inselgraphen GALATEA/TORRHUS_CANYON/THE_PARK/SAFARI (Wege für `/sg area`, Hives, Hideouts, Safari).
  - Safari-Orte (`SAFARI.json`: Hideyho, Glocken, Floor Drops).
  - Contest-Stufen (`foraging/StarlynContestRewards.json`).
  - NEU `attribute_shards.json`.

## 4. Farming & Garden (Garden, Barn, Mushroom Desert)

**Vorhanden:** Farming-Karte, Pests (ESP, Plots, Wege), Besucher-Titel und -Karte, Composter-Karte (aus), Board-Zeilen, Jacob-Erinnerung,
Copper-Wert, Profit „Garden“.

- **W1:**
  - Besucher: Bestand am „Accept Offer“ („have 12k ✔“, „5 stacks + 45“, „craftable“) mit F2.
  - Besucher: seltene Belohnung gerahmt und Ablehnen gesperrt (Taste hebt auf).
  - Pest-Plot-Taste (ein `/plottp`).
  - Coins/h auf der Farming-Karte (NPC).
  - Maus-Sperre beim Farmen.
  - Pest-Profit je Art.
  - Garden-Chat aufräumen (Besucher-Gerede, Kontest, Pests).
- **W2:**
  - Handeln-Titel (Spray, Pest-Cooldown, Composter leer, Traps voll).
  - Milestone-ETA „Wheat 28 · 62% · 1h 12m“.
  - Garden-Menüs (Milestones, Upgrades, Chips, Configure Plots) als Zahlen/Rahmen.
  - Jacob-Crops auf dem Board, Kontest-Menü gerahmt.
  - Trevor-Tier durch Wände.
- **W3:** Plot-Layout (NEU `garden.json`), Milestone-Tabellen, Anita (`AnitaUpgradeCosts.json`).

## 5. Combat & Slayer (Hub, Spider's Den, Park, End, Crimson Isle ohne Kuudra)

**Vorhanden:** Slayer komplett (Karte, Mathe, Mechaniken je Boss, Bestzeiten), End (Zealots, Specials, Drachen), Crimson (Minibosse,
Vanquisher, Rep), Damage-Zahlen, Mob-ESP, Cooldowns, Power Orbs, Quiver-Zeile, Drops fliegen.

- **W1:**
  - Slayer-Chat aufräumen.
  - DPS und „Zeit bis Kill“ auf der Boss-Karte.
  - RNG-Meter auf Board/Session („62 % · ~34 Bosse“).
  - Orb läuft ab / „Orb setzen“-Titel.
  - Boss-Geräusche stumm.
  - Linien zu Miniboss und Nukekubi-Köpfen, Yang-Glyphe mit Countdown.
  - Unwichtige Mobs und Spawn-Mob-Namen aus, solange der Boss lebt.
  - Broodmother-Countdown.
  - Kill-Zeit/Bestzeit als Board-Zeile (F9).
- **W2:**
  - Quiver-Titel und echte Pfeilzahl auf dem Slot.
  - RNG-Menü und Maddox gerahmt.
  - Richtiger Dolch (Blaze) gerahmt.
  - Endstone-Protector-Ort, Drachen-Gewicht.
  - Faction-Quests-Helfer, Miniboss-Timer/Orte.
  - Arachne-Paket.
  - Flares.
- **W3:** Bestiary (NEU `bestiary.json` + Menü-Dump), Crimson-Reputation (`CrimsonIsleReputation.json`, ohne Kuudra-Teil).

## 6. Events, Hub, Private Island

**Vorhanden:** Diana-Karte und Titel, Hoppity (Titel, Eier-Karte), Chocolate Factory (Stray, bestes Upgrade, Karte neben Menü), Event-Board
und -Erinnerungen, Kalender in Ortszeit, Mayor mit Perks, Museum-Liste, Fairy Souls, Minion-Karte, Insel-Board.

- **W1:**
  - Hopper-Tooltip „≈ 48k coins/day (NPC) · emptied 2d 4h ago“.
  - Minion-Karte an Ort und Stelle (Bedarf am Upgrade-Slot) und craftbare Minions.
  - Museum für Ironman (F3; eigene, noch nicht gespendete Items markiert).
  - Wahl-Zeile „Election: Diana 41 %“.
  - Perk-Erinnerungen (Fishing Festival, Mining Fiesta).
  - Diana I: Warp-Taste, seltene Mobs leuchten, „No Griffin“-Titel, Chat aufräumen, F6.
  - Chocolate Factory im Menü (Rahmen, „pays back in“) und Time-Tower-Titel.
  - NPC-Shops (bezahlbar gerahmt, „Cost · you have · a stack“).
  - Fairy Souls: „alle hier gefunden“ und Board-Zeile.
  - Reindrake-Titel und Warp-Taste.
- **W2:**
  - Diana II (Burrows, Spaten-Spur; Partikel-Mitschnitt).
  - Schoko-Eier durch Wände.
  - „Minion voll“-Marke.
  - Hoppity's Collection.
  - Museum-Kategorien.
  - Carnival-Spiele, Cake Bag, Raffle.
- **W3:** Ei-Orte (`HoppityEggLocations.json`), Minion-XP (`MinionXP.json`), Diana-Drops/Warps, Hub-/Winter-Graphen.

## 7. The Rift

**Vorhanden:** Rift-Zeit-Titel, Motes (Board, /h, Tooltip, Shop-Wert), Rift-Board, Vampire-Slayer (Chips, Titel).

- **W1:**
  - F4.
  - McGrubber im Motes-Preis (Einstellung 0–5 bzw. Chatzeile).
  - Killer Spring / Blood Ichor (Box, Linie, Sekunden).
  - Twinclaws/Mania mit Zeit.
  - „HEAL“-Titel bei wenig Herzen.
  - Motes im Truhen-Wert und auf der Profit-Karte.
  - Eigene Bereichsseite „The Rift“.
- **W2:**
  - Zeitquelle und Leisten im Rift (F10 mit).
  - Rift Guide gerahmt + Wiki-Taste.
  - Larven/Odonata/Motes-Orbs ESP.
  - Ubik-Timer.
  - Kloon-Hacking.
- **W3:**
  - Enigma Souls (`EnigmaSouls.json`).
  - Effigies (`RiftEffigies.json`).
  - Mirrorverse-Wege (`RiftLavaMazeParkour.json`, `RiftUpsideDownParkour.json`).
  - Berberis-Orte, Holzknöpfe.

## 8. Allgemein und Skills ohne Insel (Enchanting, Alchemy, Taming, Carpentry, SB-Level)

**Vorhanden:** Preise, Wert, Museum, Slot-Zahlen, Menü-Werkzeuge (Strg+F, R/U, Item-Liste, Wiki), Storage/Sets, Accessory Power, Sacks,
Item-Lock, Glas-Chat, Board, Tab, Leisten, Navigation, Tasten, FPS-Schalter, Titel, Planer, Experiment-Löser, Pet-XP.

- **W1:**
  - Update-Hinweis (About + Punkt; wirkt ab dem öffentlichen Repo).
  - FPS: ferne Entities, leere Rüstungsständer, Pet-Namensschilder, Partikel je Art, Blitze, Hand-Wackeln bei Item-Updates.
  - Amboss II (Passendes grün, ungleiche Stufen rot), Buch-Kürzel und Ultimate-Stern.
  - „Your XP: 213 levels“ in Amboss/Enchant/Hex.
  - Item-Liste: „wo liegt es“ und „jetzt craftbar“.
  - Sacks II („[Sacks]“-Zeile aus, solange das Pickup-Log läuft).
  - Effekt-Ablauf-Titel.
  - Spieler-Chat aufräumen (Level ohne Klammern, Rang weg, ♲/Ⓑ).
  - Mehr Chat-Filter.
  - Tooltips scrollen.
  - Mausposition beim Menüwechsel behalten.
- **W2:**
  - Evolving Items, Personal Compactor (NBT).
  - Power Stones, Thaumaturgy.
  - SkyBlock Guide.
  - Sack-Slots.
  - Community Shop.
- **W3:** George-Preis (NEU `george.json`), Kat-Upgrade (NEU-Rezepte `katgrade`, eventuell schon im Zip), „Nicht klickbar“
  (`HideNotClickableItems.json`), Quick-Craft-Schutz.

## Bau-Reihenfolge

1. **Paket 0** (F1–F12).
2. **W1 in der Reihenfolge, in der der Besitzer spielt:** Mining → Fishing → Foraging/Hunting → Allgemein → Farming → Combat →
   Events/Hub/Insel → Rift. Jeder Bereich ist eine Version (README, Build, Installation, ehrliche Liste).
3. **W2** nach einer Dump-Runde (Liste je Bereich oben, Ablauf in `REDESIGN.md` §8.4).
4. **W3** nach dem Ok für die Downloads (eine Liste, alle MIT, Lizenztext daneben).

## Bewusst nicht (Kurzfassung)

Fremde Dienste (Mining-Events, Websocket-Wegpunkte, elitebot, Übersetzer, Profile Viewer), Teilen in Party/All-Chat, Party-Befehle auf
fremde Nachrichten, Auto-Warp/-Fischen/-Safari/-Reel/-Parkour, Klick-Remaps, mehrere Aktionen auf einer Taste, eigene Tracker-Karten
(Feesh-Insel-Tracker, SH-Displays) → ihre Daten kommen auf Board, Profit-Karte oder in vorhandene Zeilen, neue Moments, alles nur für
Bazaar/AH, Dungeon/Kuudra/Rancher's.
