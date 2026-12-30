# SkyGlass Coach – Plan

Auftrag (24.12.2026): „coach 4. aber richtig gut geplant der coach soll wirklich alles wissen und viele guides kennen neuste meta und ziele einfach gut wie ein dashboard“.

Der Coach ist **ein Fenster** (`/sg coach`, eigene Taste). Keine HUD-Karte, keine Chatzeilen, keine Automatik. Er steckt in beiden Ausgaben (cheat und legit).

## 1. Was man sieht

| Seite | Inhalt |
|---|---|
| **Home** | Links „What now?“: die drei besten nächsten Schritte mit Grund, Dauer und Belohnung, darunter zwei Ziele und „Today“ (Tägliches zum Abhaken). Rechts SkyBlock Level und Spielphase, die 14 Bereiche als Kacheln mit Fortschritt, dann „Soon“ (nächste Events, Bürgermeister). |
| **Goals** | Große Ziele (Hyperion, Divan's Drill, HotM 10, 1.000 AP …). Jedes Ziel zeigt, was erfüllt ist, was fehlt und wie man es bekommt. Angepinnte Ziele ziehen passende Schritte nach vorne. |
| **Gear** | Die Ausrüstungs-Leiter je Bereich, von Anfang bis Ende. Was du besitzt, ist abgehakt; die nächste Stufe ist hervorgehoben. |
| **Guides** | Alle Guides mit Suche. Kurz, in eigenen Worten, mit Tabellen, Prüfdatum und Quellen. |
| **Bereich** | Ein Klick auf eine Kachel: Stand, nächste Schritte, Ausrüstung und Guides nur für diesen Bereich. |
| **Level** | Wo noch SkyBlock-XP liegen: je Quelle „hast du / gibt es“, das Leichteste zuerst. |
| **Steps** | Alle offenen Schritte, nach Dauer sortiert. |
| **Suche** | Einfach lostippen: Ziele, Ausrüstung, Schritte und jede Zeile der Guides. |

Regeln für die Oberfläche: ein Akzent, kurze englische Wörter, höchstens fünf Schritte auf einmal, beide Themes (Glassy, Classic), hell und dunkel, auch bei großer GUI-Skalierung lesbar.

## 2. Woher er weiß, wo du stehst

Er rät nie. Jeder Wert ist entweder bekannt oder **unbekannt**. Bei „unbekannt“ sagt er, welches Menü ihn zeigt („Open Your Skills once“).

| Wert | Quelle |
|---|---|
| Skills | Menü „Your Skills“, Aktionsleiste |
| SkyBlock Level | Tab-Liste „SB Level“, SkyBlock-Menü |
| Slayer | Slayer-Menü, Scoreboard, Chat |
| HotM, HotF, Powder | Baum-Menüs, Tab-Liste |
| Accessory Power | Accessory Bag, Maxwell |
| Minions, Sammlungen, Boss-Sammlungen, Bestiary, Garden, Katakomben | ihre Menüs (neu: `CoachMenus`) |
| Besitz | Sacks, Lager, Inventar, Wardrobe, Pets, Museum (`ItemIndex`) |
| Aufträge heute, Schmiede | Planer |
| alles andere | von Hand: Zahl anklicken und eintippen, Schritt oder Teil abhaken |

Was das Spiel gerade zeigt, geht vor. Eine eingetippte Zahl trägt „(typed)“; leer bestätigt ist sie wieder weg.

Phase B ergänzt den Dienst: Er holt das ganze Profil auf einmal (Katakomben, Garden, Pets, Museum …).

## 3. Wie er entscheidet

`CoachPlan` ist reines Java ohne Minecraft und damit prüfbar.

1. **Schritte aus zwei Quellen.** Von Hand geschriebene Schritte (`steps.json`: Freischaltungen, Aufrüstungen, Quests) und berechnete Schritte (nächstes Skill-Level, nächstes Slayer-Level, HotM, Accessory Power, Minion-Platz). Berechnete Schritte nennen echte Zahlen.
2. **Filter.** Erledigte, versteckte und noch nicht mögliche Schritte fallen weg.
3. **Wertung.** Nutzen mal Spielphase, geteilt durch die Wurzel der Dauer. Dazu Zuschläge: angepinntes Ziel, gewählter Schwerpunkt, laufendes Event oder Bürgermeister, fast geschafft.
4. **Mischung.** Höchstens zwei Schritte je Bereich, damit die Liste abwechslungsreich bleibt.
5. **Begründung.** Jede Karte sagt in einem Satz, warum sie jetzt dran ist.

Gleiche Werte ergeben immer dieselbe Liste. Nichts wird pro Bild gerechnet.

## 4. Wissen

- `assets/skyglass/coach/guides/*.md`: ein Guide je Datei. Kopf mit Titel, Bereich, Phase, Prüfdatum, Spielversion, Quellen; danach Markdown.
- `goals.json`, `steps.json`, `gear.json`, `daily.json`: Ziele, Schritte, Ausrüstung und Tägliches mit SkyBlock-IDs, ein Eintrag je Zeile. Von Hand gepflegt, kein Generator.
- `index.json`: die Reihenfolge der Guides im Fenster.
- Stand 27.12.2026 (SkyBlock 0.28): 62 Guides, 65 Ziele, 94 Schritte, 48 Leitern mit 189 Stufen, 12 tägliche Aufgaben.
- **Eigene Worte.** Aus Guides und Wiki kommen nur Fakten, nie Sätze. Quellen stehen unter jedem Guide.
- **Ironman zuerst.** Jeder Weg geht ohne Auktionshaus und Bazaar.
- **Ehrlich.** Was sich widerspricht oder unsicher ist, wird so benannt.

Tests prüfen (`CoachDataTest`): jeder Verweis geht auf, jede Item-ID gibt es, jede Bedingung ist lesbar, jeder NPC hat einen Ort, jeder Guide hat Datum und Quelle.

### Bedingungen (`Need`)

`skill.mining>=12` · `cata<24` · `item:HYPERION` · `item:ENCHANTED_DIAMOND*24` · `line:PREFIX` (irgendein Item, dessen ID so beginnt) · `pet:BLAZE;LEGENDARY` · `tick:name` (von Hand abgehakt) · `been:dwarven` (schon dort gewesen) · `event:Name` · `mayor:Name`. `a | b` heißt oder, eine JSON-Liste heißt und. Jede Antwort ist ja, nein oder unbekannt.

„Go“ eines Schritts: `npc:Name` und `warp:x` führen hin, `cmd:cf` öffnet ein Menü, `plan:ITEM` öffnet den Planer mit dem Item, `guide:id` den Guide.

## 5. Code

Paket `dev.skyglass.coach`:

| Klasse | Aufgabe |
|---|---|
| `CoachData` | liest die Dateien, einmal beim ersten Öffnen |
| `Need` | eine Bedingung, Antwort ja / nein / unbekannt, dazu wie weit man ist |
| `CoachFacts` | die Werte eines Profils zu einem Zeitpunkt |
| `CoachKeys` | wie jede Zahl heißt und welches Menü sie zeigt |
| `CoachReader` | sammelt die Werte: aus dem, was SkyGlass schon weiß (`board/ProfileNumbers`), und aus `CoachMenus` |
| `CoachMenus` | liest Werte aus Menüs, die sonst niemand liest; nur Text, prüfbar |
| `CoachStore` | `config/skyglass/coach.json`, je Profil: Werte aus Menüs, eingetippte Zahlen, Haken, Ziele, Schwerpunkt |
| `CoachPlan` | Schritte und Wertung |
| `CoachLevel` | wo noch SkyBlock-XP liegen |
| `CoachAreas`, `Area`, `Stage` | die 14 Bereiche mit Fortschritt, die fünf Spielphasen |
| `CoachToday` | die Liste von heute |
| `CoachPages` | was auf einer Seite steht, links und rechts |
| `CoachBlocks` | die Bausteine: Karte, Leiter, Kachel, Zeile, Guide-Text |
| `CoachPen` | womit sie zeichnen und wo man klicken kann |
| `CoachScreen` | Fenster, Rollen, Tasten, Klicks |
| `CoachQuestion` | die Frage für „Ask AI“; der Spieler liest und sendet sie selbst |

## 6. Phasen

- **A (fertig, 24.12.2026):** Fenster mit allen Seiten, Guides, Ziele, Ausrüstung, Wertung, Tests, Bilder. Im Spiel noch nicht gesehen.
- **B:** Die KI kennt SkyBlock 0.28 und die Guides des Coach: fertig, live seit 25.12.2026. Offen (braucht ein Ja für den Dienst): ganzes Profil über den Dienst, mit Eintrag in `PRIVACY.md`.
- **C (nur auf Wunsch):** neue Guides ohne Mod-Update, Verlauf („diese Woche +4 Level“).

## 7. Pflege

Nach jedem großen Patch: Guide öffnen, Fakten prüfen, `checked:` und `game:` im Kopf setzen. Ein Guide, der älter als zwei Monate ist, zeigt das im Fenster an.
