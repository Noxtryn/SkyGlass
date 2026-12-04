# SkyGlass AI – „Brain“: die beste KI für SkyBlock (Plan, 30.11.2026)

Wunsch des Besitzers (30.11.2026, wörtlich): „Ich möchte dass die ki besser schreibt formativer schreibt und einfach alles über skyblock
weiß und das machen kann ich möchte ein voll geiles System also plane erst richtig groß … gebe ihr alles wissen auch Bingo und Profiles
soll sie einsehen können Tutorial sie soll minin Routen in Code Format schreiben skyforge Auto Planer machen skysttribute nutzen und nach
texturepacks oder Mods suchen alles online und alles für den User“.

Dieser Plan ergänzt `docs/AI-PLAN.md` (AI 1–AI 11). Der Dienst liegt in `../SkyGlass-Cloud` (Worker `skyattribute-cloud`).

## 0. Was die Recherche ergeben hat (30.11.2026, selbst geprüft)

| Thema | Befund |
|---|---|
| Offizielles Wiki | `wiki.hypixel.net` ist seit **Juli 2026 geschlossen** (leitet auf einen Forum-Thread um). Die Community führt es als **hypixelskyblock.minecraft.wiki** weiter (MediaWiki, CC BY-NC-SA 3.0), mit offener Schnittstelle: Suche und Seitentext. |
| Hypixel-Daten ohne Schlüssel | `api.hypixel.net/v2/resources/skyblock/{items,collections,skills,bingo,election}`, dazu `skyblock/bazaar`. Items: 4,8 MB. |
| Spieler-Profile | (seit 4.24 vor jeder Frage gelesen, mit Ausrüstung und Accessories) Nur mit Hypixel-Schlüssel (`/v2/skyblock/profiles`). SkyCrypt blockt automatische Abrufe (403), die Elite-API verlangt für öffentliche Projekte eine Erlaubnis. **Also:** (1) was die Mod im Spiel sieht (Tab-Liste, Scoreboard, Pet, Rüstung), (2) Hypixels API, sobald der Besitzer einen Schlüssel als Geheimnis `HYPIXEL_KEY` setzt. |
| Preise | Coflnet (`sky.coflnet.com/api`): aktueller Preis, niedrigstes BIN, Bazaar; frei mit Namensnennung, 100 Anfragen/Minute. |
| Rezepte | NotEnoughUpdates-REPO (MIT): je Item eine JSON mit Crafting-Rezept oder Forge-Rezept samt Dauer und Voraussetzung. |
| Mods / Texturepacks | Modrinth (`api.modrinth.com/v2/search`), Filter nach Art (mod, resourcepack, shader), Version (26.2) und Lader. |
| Claude | Opus 5.5 denkt immer mit; eigene Werkzeuge und die Websuche laufen in einer Schleife; Denk-Blöcke gehen unverändert zurück. |

## 1. Zielbild

Der Spieler fragt irgendetwas, mit Tippfehlern, deutsch oder englisch. Die KI
1. **versteht** es (Wortliste der Szene, Item-Liste mit Tippfehler-Suche),
2. **schlägt nach**: eigenes Wissen → Werkzeuge (Wiki, Item, Preise, Profil, Bingo, Mods) → Websuche und ganze Seiten,
3. **nutzt die Mods**: SkyForge plant die Forge (Ziele, Material, Zeiten), SkyAttribute die Shards – als Werkzeuge der KI,
4. **antwortet formatiert**: Kurzantwort, Überschriften, Listen, Tabellen, Code-Blöcke; Befehle und Routen als Code,
5. **macht daraus etwas**: Todos (ein Knopf), Forge-Ziele (ein Knopf), Routen als Wegpunkte (ein Knopf), Quellen (ein Klick).

Nie: Makros, Automatisierung, Klicks in Menüs. Die KI schlägt vor, der Spieler bestätigt.

## 2. Bausteine

### 2.1 Werkzeuge im Dienst (laufen im Worker, kein Umweg über die Mod)
| Werkzeug | Was es tut | Quelle |
|---|---|---|
| `wiki` | Sucht im Community-Wiki und gibt die beste Seite als Text zurück (oder einen Abschnitt) | hypixelskyblock.minecraft.wiki |
| `item` | Ein Item mit Tippfehler-Suche: Seltenheit, Werte, Voraussetzungen, **Rezept** (Crafting oder Forge mit Dauer), Preis | Hypixel-Itemliste, NEU-REPO, Coflnet |
| `prices` | Preise für bis zu 8 Items (Bazaar kaufen/verkaufen, niedrigstes BIN, NPC) | Coflnet |
| `skyblock_profile` | Profil eines Spielers: Level, Skills, Slayer, Catacombs, HotM, Puder, Sammlungen, Pets, Bank | Hypixel-API mit `HYPIXEL_KEY`; ohne Schlüssel Hinweis auf den Kontext der Mod |
| `bingo` | Die aktuelle Bingo-Karte (und mit Schlüssel der Fortschritt des Spielers) | Hypixel-API |
| `find_mods` | Mods, Texturepacks, Shader für die Spiel-Version | Modrinth |
| `skyglass_help` | Wo eine Einstellung von SkyGlass steht und was sie tut | aus `settings/Catalog.java` erzeugt |
| Websuche, Seiten lesen | wie bisher (bis 10 Suchen, 8 Seiten) | Anthropic |

Immer dabei, ohne Werkzeug: Mayor und Minister von jetzt, die gemeinten Items (Tippfehler-Suche), bei „Bingo“ die Karte.

### 2.2 Werkzeuge in der Mod (die KI ruft sie, die Mod führt sie aus)
| Werkzeug | Was es tut |
|---|---|
| `skyforge` | Ein Satz an SkyForges Regeln: „add Divan's Drill“, „what is missing“, „plan my day“ … Antwort mit Material, Zeiten, nächsten Schritten. Änderungen sind **Vorschläge**: Knopf „Apply in SkyForge“. |
| `skyattribute` | Dasselbe für Shards: Ziel setzen, wo finde ich, Fusion, Plan. |
| `my_items` | Wo der Spieler ein Item hat (Storage-Seite, Sack, Inventar), aus dem, was SkyGlass gesehen hat. |

Ablauf ohne Speichern im Dienst: Der Dienst gibt der Mod die offenen Aufrufe und den **signierten Zwischenstand** zurück (HMAC), die Mod
führt aus und schickt die Ergebnisse mit dem Zwischenstand wieder hin. Höchstens drei solche Runden; eine Frage zählt einmal.

### 2.3 Wissen (im Zwischenspeicher, für jede Frage)
- **Regeln der KI:** verstehen, nachschlagen, nie ablehnen, ehrlich bei Unsicherem, Ironman, keine Makros.
- **SkyBlock-Wissen:** Fortschritt, Skills, Kampf (Slayer, Dungeons), Mining (HotM, Puder, Hollows, Glacite, Forge), Farming/Garden,
  Fishing, Foraging/Hunting/Shards, Rift, Events, Mayors, Bingo – eigene Zusammenfassungen aus langer Web-Recherche
  (`SkyGlass-Cloud/research/*.md` mit Quellen), keine kopierten Texte.
- **Wortliste:** 80+ Abkürzungen der Szene (ah, bz, lbin, mp, cata, hotm, mf …).
- **Die Mods:** was SkyGlass, SkyForge und SkyAttribute können, Befehle, Glassy; Mods und Texturepacks der Szene, Hypixels Regeln dazu.

### 2.4 Schreibweise
- Mit `"fmt":"md"` (neue Mod): Markdown – ein Satz Kurzantwort, `##`-Überschriften, **fett**, Listen, Tabellen für Vergleiche,
  `Code` für Befehle, Code-Blöcke für Routen. Ohne das Feld (SkyGlass 3.0): reiner Text wie bisher, Markdown wird im Dienst entfernt.
- Die Mod zeichnet das: Überschriften in Akzentfarbe, fett/kursiv, Listen mit Einzug, Tabellen mit Spalten, Code-Kästen mit „Copy“.

### 2.5 Routen als Code
- Format wie Coleweight: ```` ```route ```` mit `[{"x":…,"y":…,"z":…,"r":0,"g":1,"b":0,"options":{"name":"1"}}]`; die Mod liest auch
  einfache Zeilen `x y z Name`.
- Knopf „Load route“ unter dem Code-Block: nummerierte Wegpunkte mit Linie zum nächsten, weiter beim Ankommen (`nav/Route`),
  `/sg route stop`. Die KI erfindet keine Koordinaten: nur aus Quellen oder vom Spieler.

### 2.6 Profile und Bingo
- **Sofort:** die Mod schickt, was sie im Spiel sieht – Tab-Liste (Skills, Stats, Profil, Pet, Bank …), Scoreboard (Purse, Bits, Puder,
  Ort, Slayer), Rüstung und Item in der Hand, HotM. Kein Name nötig, nichts von außen.
- **Mit `HYPIXEL_KEY`:** das ganze Profil und der Bingo-Fortschritt aus Hypixels API (Besitzer beantragt den Schlüssel auf
  developer.hypixel.net und setzt ihn als Geheimnis).

## 3. Phasen

| Phase | Inhalt | Stand |
|---|---|---|
| AI 12 | Dienst: Werkzeug-Schleife, Werkzeuge `wiki`, `item`, `prices`, `bingo`, `find_mods`, `skyblock_profile`, `skyglass_help`, `mining_route` | ✔ gebaut, 87 Tests; echte Quellen geprüft (`dev/try-tools.mjs`) |
| AI 13 | Dienst: Wissensbasis (7 Blätter, ~19.500 Token) und Anleitung (`knowledge/`), Markdown nur für neue Mods (`fmt`) | ✔ gebaut |
| AI 14 | SkyGlass: Markdown zeichnen (`ai/Markdown`, `ai/MdLayout`), Code-Blöcke mit „Copy“, Tabellen, Links; Antworten bis 24.000 Zeichen | ✔ gebaut, Tests `MarkdownTest`, `MdLayoutTest` |
| AI 15 | SkyGlass: Routen laden (`ai/RouteText`, `nav/Route`, `/sg route`), Kontext aus Tab-Liste, Scoreboard, Rüstung (`AiCloud.seen`) | ✔ gebaut, Test `RouteTextTest` |
| AI 16 | Werkzeuge in der Mod (`ai/ClientTools`): `skyforge`, `skyattribute`, `my_items` mit signiertem Zwischenstand; Knopf „Apply in …“ mit Undo | ✔ gebaut, Test `ChatToolsTest` |
| AI 17 | SkyForge und SkyAttribute: Brücke „ask“ / „ask-begin“ / „ask-pending“ / „ask-apply“ / „ask-undo“ (`assistant/ToolTalk`); SkyForge gibt den ganzen Plan zurück | ✔ gebaut, Tests `ToolTalkTest` in beiden. Offen: freie Antworten dort bleiben reiner Text (kein Markdown-Zeichnen in den beiden Fenstern) |
| AI 18 | Tests, Datenschutz-Texte, Doku, Test-Build 3.1 | ✔ bis auf: echte Fragen gegen den neuen Dienst (erst nach `npx wrangler deploy` des Besitzers), im Spiel ungetestet |

**Stand 30.11.2026 abends:** alles oben ist gebaut und als Test-Build 3.1 installiert, nichts committet. Der Dienst muss vor dem ersten
Test neu ausgerollt werden (die Mod 3.1 schickt neue Felder; der alte Dienst lehnt sie ab und die Mod sagt dann „The SkyGlass service is
older than this build“). `skyblock_profile` liest Hypixels API erst mit dem Geheimnis `HYPIXEL_KEY` (Antrag bei developer.hypixel.net);
ohne es antwortet die KI aus dem, was die Mod im Spiel sieht.

## 4. Kosten und Grenzen
- Wissensbasis ~15.000 Token im Zwischenspeicher (Lesen 0,20 $ je Million); eine gründliche Frage mit Opus 5.5 etwa 15–60 Cent.
- Schleife: höchstens 8 Aufrufe bei Claude, 180 s; jedes Werkzeug höchstens 8 s und 9.000 Zeichen.
- Der Dienst speichert weiter nichts; der Zwischenstand liegt nur signiert bei der Mod und gilt 10 Minuten.

## 5. Datenschutz (Texte anpassen)
Neu geht mit einer Frage mit (Schalter „Send what SkyGlass knows“): was die Tab-Liste und das Scoreboard zeigen (Skills, Stats, Purse,
Ort, Pet), Rüstung und Item in der Hand. Mit `HYPIXEL_KEY` fragt der Dienst Hypixels API nach dem Profil des Namens. Preise kommen von
Coflnet, Mods von Modrinth, Wiki-Seiten vom Community-Wiki – ohne Daten des Spielers.
