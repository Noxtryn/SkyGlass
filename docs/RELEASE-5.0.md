# SkyGlass 5.0 – Release-Plan

Stand 4.12.2026. Wunsch des Besitzers: **5.0 groß herausbringen** – auf GitHub die volle Ausgabe (mit ESP und Soft-Cheats, gesperrt
wie bisher), auf Modrinth und CurseForge die Store-Ausgabe (ohne Cheats, ohne ESP), dazu eine **komplett bessere Webseite**.
Nichts davon wird ohne sein Wort committet, getaggt oder hochgeladen.

## Die zwei Ausgaben

| | GitHub (voll) | Modrinth / CurseForge (Store) |
|---|---|---|
| Bau | `gradlew build -PnoPrivate` | `gradlew build -Pstore=modrinth` / `=curseforge` (`docs/STORE.md`) |
| Datei | `skyglass-5.0.jar` | `skyglass-soft-5.0-modrinth.jar`, `skyglass-soft-5.0-curseforge.jar` |
| ESP / Soft-Cheats | drin, gesperrt bis zum Entsperren | nicht drin, nichts durch Wände |
| Updater | ja (liest `releases/latest`) | nein, die Plattform aktualisiert |
| Online (Rollen, Chat) | an | erst nach Ja/Nein beim ersten Start |
| Auto-Tools (`src/private`) | nie | nie |

Die Store-Jar hängt **nie** an einem GitHub-Release (der Updater der vollen Ausgabe dürfte sie sonst erwischen).

## Was vor 5.0 fertig sein muss

### A. Testen (er, im Spiel) – der größte offene Posten
Seit 4.10 sind rund 30 Builds ungetestet aufeinander gebaut. Vor einem Release an alle Spieler (der Updater verteilt in Minuten):
1. Checkliste aus `docs/PHASES-4X.md` (Phasen 1–16) einmal durchspielen, Fehler als Screenshot.
2. Besonders: Markt-Overlay kaufen/verkaufen, Diana (Löser, Karte), Kommissionen, Profit-Tracker, Accessory-Panel, Storage/Wardrobe/
   Equipment im neuen Look, KI (Schritte, Profil, Mod bedienen, Stop), Glassy-Meldung.
3. Die **Store-Jar** in einer eigenen Instanz ohne die volle Jar: startet sie, kommt die Frage, ist wirklich nichts durch Wände zu sehen.

### B. Offene Arbeit (ich)
1. ~~**Phase 17 – Doku:** `HANDOFF.md`, `ARCHITECTURE.md` neu; `PRIVACY.md` vollständig; README-Text~~ – erledigt 4.12. Offen: README-Karten
   als Bilder (Märkte, Icons).
2. **Bank-Overlay** (wartet auf die aufgezeichneten Bank-Menüs und darauf, was „Bank Search“ sein soll).
3. **Namen prüfen**, sobald aufgezeichnet: Power-Menü, Collections, Bank-Konten.
4. **Rest von Phase 16**, nur wenn A ohne große Fehler durch ist: Planner- und Sets-Fenster teilen.
5. **Changelog:** `## Next` zu `## 5.0 - …` ordnen (für Spieler, nicht nach Build-Nummern).
6. **Jar kleiner**, wo es leicht geht (aktuell ~13 MB).

### C. Entscheidungen und Zulieferung (er)
| Was | Warum |
|---|---|
| Herkunft der **Ghost-Texturen** | Ohne klaren Nachweis nehme ich das Ghost-Paket aus der Store-Jar (CurseForge: fremde Inhalte brauchen Erlaubnis). |
| **Screenshots aus dem Spiel** (8–10) | Modrinth verbietet KI-Bilder auf der Projektseite; beide Seiten brauchen echte Bilder. Liste unten. |
| **Modrinth vorher fragen** | Regeln §6.2: Projekte, die überwiegend KI-Ausgabe sind, dürfen nicht öffentlich sein. Ehrlich angeben; eine Ablehnung ist wahrscheinlich. |
| Konten bei Modrinth und CurseForge | Hochladen und Projektseite macht er (oder ich mit ihm im Browser). |
| **Hypixel Production Key** | Der Development Key läuft nach Tagen ab; für alle Spieler braucht die KI einen dauerhaften. |
| Kosten der KI | Jeder neue Store-Nutzer kann 5 Fragen am Tag stellen. Tagesgrenze insgesamt festlegen (`CHAT_PER_DAY`). |

Screenshots: HUD in den Mines · Scoreboard und Tab · Einstellungen-App · Storage · Wardrobe · Auktionshaus-Overlay · Bazaar-Overlay ·
SkyBlock-Menü mit den Icons · SkyGlass AI mit Schritten · Diana-Karte. Für GitHub zusätzlich eins mit ESP.

## Webseite – komplett neu (`site/`)

Heute: eine lange Seite auf dem Stand von 4.0. Ziel: wirkt wie die Seite eines großen Produkts, lädt schnell, zeigt die Mod statt sie
zu beschreiben.

1. **Kopf:** Diamant, ein Satz, zwei Knöpfe – „Download (GitHub)“ und „Modrinth / CurseForge“ –, darunter ein echter Screenshot.
2. **„Zwei Ausgaben“:** eine klare Vergleichstabelle (voll / Store), ehrlich zu ESP und zum Risiko auf Hypixel.
3. **Funktionen als Kacheln im Stil der neuen Icons** (dieselben Symbole wie im Spiel): Screen, Märkte, Items, Mining, Diana, Fishing,
   Farming, KI, Icons-Paket. Klick öffnet Bild und drei Sätze.
4. **SkyGlass AI** als eigener Abschnitt: was sie kann, was sie sendet, was sie nie tut.
5. **Neu in 5.0:** die zehn wichtigsten Punkte seit 4.0.
6. **Installieren** in drei Schritten, **FAQ** (Ist das erlaubt? Was ist ESP? Was wird gesendet? Kostet die KI?).
7. Technik bleibt: reines HTML/CSS/JS, kein Build; ruhige Fassung, wenn Animationen aus sind; Link-Vorschau (`og.png`) neu.

**Gebaut am 4.12.2026, lokal** (Stand und Bedienung: `docs/HANDOFF.md`, „Die Webseite“). Sie geht erst am Release-Tag online;
die Rahmen für seine Screenshots bleiben unsichtbar, bis die Dateien da sind.

## Ablauf am Release-Tag (erst auf sein Wort)

1. `gradle.properties` → `version=5.0`; Changelog `## 5.0 - …`.
2. `gradlew build -PnoPrivate` und `gradlew build -Pstore` – beide grün, Jar-Prüfung der Store-Ausgabe grün.
3. Dienst ausgerollt und geprüft (`/v1/health`), Hypixel-Schlüssel gesetzt.
4. Commit, Tag `v5.0`, Push → GitHub Actions baut und veröffentlicht die volle Jar (mit `.sha256` für den Updater).
5. Store-Jar aus dem Actions-Lauf nehmen → Modrinth und CurseForge hochladen (Text aus `docs/STORE.md`, echte Screenshots,
   Kennzeichnung „Contains AI-generated content“).
6. Webseite live (Push von `site/`), Links zu allen drei Orten prüfen.
7. Danach eine Stunde beobachten: Updater-Meldungen, Dienst, erste Fehler.

Ein Tag wird nie verschoben: ein Fehler nach dem Release ist 5.1.

## Reihenfolge, die ich vorschlage

1. Er testet 4.40 (A) – parallel baue ich die **neue Webseite** und Phase 17.
2. Fehler aus dem Test beheben, Bank-Overlay, Namen prüfen.
3. Er liefert Screenshots, Ghost-Herkunft, fragt Modrinth.
4. Letzter Test-Build als „5.0-Kandidat“ in beide Instanzen, einen Tag spielen.
5. Release-Tag wie oben.
