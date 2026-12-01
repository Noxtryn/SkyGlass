# Diana – SBO vollständig ersetzen (Plan, 1.12.2026)

Wunsch des Besitzers: „Plan-Änderung: plane SBO vollständig zu ersetzen, es ist Diana, und ich will, dass du voll auf Diana-Features
gehst.“ Die 20 Phasen aus `docs/PHASES-3X.md` pausieren, bis Diana fertig ist.

**Quellen:** SBO-README und Modrinth-Seite (nur die Feature-Liste; SBO ist Apache-2.0, kein Code gelesen), Community-Wiki
(Mythological Ritual, Mobs, Sphinx), SkyHanni-REPO (MIT: `Warps.json`, `DianaDrops.json`, Chat-Muster). Stand des Events: Rework vom
4.11.2025, zuletzt geändert 17.11.2026 – vier seltene Mobs (Minos Inquisitor, Sphinx, King Minos, Manticore), drei Spaten
(Ancestral 4, Archaic 6, Deific 8 Burrows je Kette, mit Erudite +2).

**Regeln:** nichts Automatisches – keine Party-Befehle auf fremde Nachrichten (`!warp`, `!inq` …), kein Auto-Invite; an die Party geht
nur, was der Spieler mit einem Befehl oder einer Taste auslöst. Keine neue HUD-Karte: die Diana-Karte gibt es schon, sie wird ausgebaut.

## Was SBO kann und wo SkyGlass steht

| Bereich | SBO | SkyGlass |
|---|---|---|
| Tracker | Loot mit Preisen und Profit, Mobs, „since“-Zähler, Magic Find, Spielzeit; Session / Event / Gesamt | **D1 ✔:** Karte mit Profit, Burrows/h, Kette, Mobs, vier seltene Mobs mit „since“, Loot nach Wert, bestes MF; Session + Gesamt. Offen: Event-Stand, vergangene Events (D4) |
| Spaten | Guess aus der Echo-Spur (auch aus der Kurve), Arrow-Guess, Burrows in der Nähe nach Art (Start / Mob / Treasure), Ketten-Übersicht | **D1 ✔ (erste Fassung):** zwei Spuren → Schnittpunkt. Offen: Ortung mit einer Benutzung, Burrow-Partikel, Pfeil nach dem Graben (D2 – braucht Partikel-Aufnahme) |
| Warp | nächster Warp mit Taste, Zusatz-Warps, Mindest-Ersparnis | **D1 ✔:** `/sg diana warp` (nächster Warp, mind. 40 Blöcke gespart). Offen: Warps an-/abwählen, Taste in den Einstellungen (D6) |
| Seltene Mobs | Koordinaten teilen und empfangen, Glow, Lootshare-Anzeige, HP-Warnungen, Kill-Zeit, Cocoon | **D1 ✔:** Titel, `/sg diana share`, geteilte Mobs als Wegpunkt. Offen: Glow, Leben, Lootshare-Reichweite, Kill-Zeit (D3) |
| Sphinx | Löser | **D1 ✔:** Antwort als Titel (15 Fragen) |
| Loot-Meldungen | große Einblendung für Chimera / Stick / Relic, Töne, Party-Meldung | offen (D5) |
| Rechner | Drop-Chancen (`/sbodc`), Spawn-Chancen (`/sbosc`), Diana-Guide (MF- und Tracking-Quellen) | offen (D4) |
| Sonstiges | Achievements, eigene Sounds, Nachrichten ausblenden, Chunk-Cache | offen (D5, D6) |
| **Nie** | Party-Chat-Befehle (`!chim`, `!warp`, `!allinv` …), Auto-Invite / Requeue | Projektregel |

## Phasen

| Phase | Inhalt | Braucht | Stand |
|---|---|---|---|
| **D1 – Tracker, Sphinx, Warp, erste Ortung** | neue Karte (Profit zählt hoch, Burrows/h, Kette, Mobs, seltene Mobs mit „since“, Loot, bestes MF), Gesamtzahlen in `diana.json` · Sphinx-Antwort als Titel · `/sg diana share`, `/sg diana warp`, `/sg diana reset` · Spaten: zwei Spuren, ein Ort | – | ✔ gebaut 1.12., im Spiel ungetestet |
| **D2a – Burrows in der Nähe, Rekorder** | Burrows an ihren Partikeln, je Art gefärbt (Start grün, Mob rot, Treasure gold), bis sie gegraben sind · `/sg diana record`: 5 Minuten Partikel, Töne, Spaten-Benutzungen in `config/skyglass/debug/diana-<Zeit>.log` | – | ✔ gebaut 1.12. (erste Fassung, Partikel-Arten wie vor dem Rework angenommen), im Spiel ungetestet |
| **D2b – Ortung wie SBO** | Burrow mit **einer** Spaten-Benutzung: die Spur ist eine Bézier-Kurve, ab zwei Partikeln steht der Block (`events/SpadeCurve`, eigener Löser, 75 Testfälle) · Burrow-Partikel in ihrer genauen Form, gegrabene Burrow am Rauch erkannt · Sphinx: richtige Antwort an „A) / B) / C)“ erkannt | Form der Kurve und Partikel aus SBOs Quellcode (Apache-2.0, auf Wunsch des Besitzers gelesen, Dank in `data/diana.NOTICE.txt`) | ✔ gebaut 1.12., im Spiel ungetestet. **Nicht übernommen:** Pfeil nach dem Graben (SBO nennt dafür SkyHanni als Quelle – LGPL, Projektregel), mehrere Ketten gleichzeitig, Spaten-Optimierer |
| **D2c – Mehrere Ketten** | jede Spaten-Benutzung merkt ihre Burrow (bis 12), alle bleiben markiert, bis sie gegraben sind · Linie und Warp gehen zum nächsten Ziel (Spaten-Ziel oder an Partikeln erkannte Burrow) | – | ✔ gebaut 1.12., im Spiel ungetestet |
| **D3 – Seltene Mobs** | Kasten, Name und Leben an den vier seltenen Mobs · Lootshare-Ring 30 Blöcke (grün, wenn du drin stehst) · Titel „fast tot“ und „down“ · durch Wände mit Linie nur mit freigeschalteten Soft-Cheats | – | ✔ gebaut 1.12. (Namensschild-Form angenommen: Name + „Leben/Max❤“), im Spiel ungetestet |
| **D4 – Zahlen** | Stand je Event neben Session und Gesamt, vergangene Events (`/sg diana stats`, `/sg diana events`) · „seit“-Zähler je großem Drop (Inquisitoren seit Chimera, Minotaurs seit Stick …) · `/sg diana chances <MF> <Tracking>` · `/sg diana guide` | – | ✔ gebaut 1.12., im Spiel ungetestet |
| **D5 – Glücksmomente** | großer Drop fliegt ins Inventar mit „nach N Mobs“ und MF, Kartenrand leuchtet, Ton · eine Chatzeile für alles Ausgegrabene (`◆ Diana …`), seltener Mob eigene Zeile · `/sg diana party` (Stats an die Party, nur auf Befehl) | – | ✔ gebaut 1.12., im Spiel ungetestet. Offen: eigene Töne je Drop wählbar (D6) |
| **D6 – Feinschliff** | Warps an-/abwählbar, Mindest-Ersparnis · Tasten für Warp und Teilen (Settings > Keys) · Säule und Linie für geteilte Mobs · Ton des großen Drops wählbar | – | ✔ gebaut 1.12., im Spiel ungetestet. Nicht gebaut: Erfolge, Crown-of-Avarice-Zähler, Farben je Burrow-Art wählbar |

## Ehrlich: was in D1 geraten ist

- **Die Spur des Spatens** wird als „Dripping Lava“-Partikel gelesen (SBOs Hinweis „best with Dripping Lava Particles“). Ob das
  2026 noch stimmt, zeigt erst das Spiel. Stimmt es nicht, erscheinen keine Linien – dann reicht die Aufnahme für D2.
- **Die Sphinx-Fragen** sind nur in Kurzform bekannt; erkannt wird an Stichwörtern („Purple Dye“, „Maddox“ …) in den zwei Minuten
  nach dem Ausgraben. Wie die Frage im Chat genau aussieht, ist nicht belegt.
- **Loot** wird über die Items gezählt, die im Inventar oder in den Sacks ankommen (Liste aus dem SkyHanni-REPO), nicht über die
  Chatzeile – deshalb unabhängig vom Wortlaut. Eine Chimera zählt, wenn ihr Item „Chimera“ in der ID trägt.
