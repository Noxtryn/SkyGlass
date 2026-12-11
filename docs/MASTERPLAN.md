# Masterplan: SkyGlass 2.0 – von A bis Z, Launch in 30 Tagen

Stand 27.11.2026, Zeitplan neu am 28.11. Ziel: **SkyGlass 2.0 am Samstag, 26.12.2026 (Tag 30) auf GitHub.** Design-System,
Umbau-Phasen und der Feature-Plan bis 2.0: `docs/REDESIGN.md` (§8). Bilder mit ChatGPT: `docs/brand/CHATGPT-PROMPTS.md`.

> Keine Rechtsberatung. Sobald Geld fließt (auch Spenden), Abschnitt 5 von einem Steuerberater prüfen lassen.

## 0. Entscheidungen (27.11.2026)

| Frage | Entscheidung |
|---|---|
| Name | **SkyGlass** bleibt – kein Umbenennen; Mod-ID, Paket, Befehle (`/skyglass`, `/sg`) und Config-Ordner bleiben |
| ESP | **bleibt drin.** Es gibt genau **eine** Version, die volle („Cheat-Version“), offen gekennzeichnet. Keine Hypixel-safe-Ausgabe |
| Vertrieb | **nur GitHub** (Repo + Releases). Kein Modrinth, kein CurseForge |
| Minecraft | **nur 26.2** (Fabric). Kein Backport auf 26.1.2 – `fabric.mod.json` verlangt schon `~26.2` |
| Lizenz | MIT, Quellcode offen (bleibt so) |
| Launch | 26.12.2026 (bleibt so) |
| Preise | bleiben bei **hysky.de** (Preis-Dienst von Skyblocker) – keine Umstellung auf die Hypixel-API |
| Rollen | geplant **ohne Bezahlung** wie in Abschnitt 4 (noch unbestätigt; Vorschlag vom 28.11.: erst nach 2.0) |
| Repo | **privat** (`Noxtryn/skyglass`) bis zum Launch, am 26.12. öffentlich |

Damit fallen weg: Umbenennung, Config-Umzug, Editions-Schalter (public/personal), Hypixel-Audit, Modrinth-Seite,
eigener Server für Login/Zahlungen.

## 1. Ziel und Positionierung

- **Versprechen:** „SkyBlock, refined.“ – eine Mod statt fünf (Skyblocker, SkyHanni, Feesh, SkyOcean): ruhig, schnell, schön,
  „außen einfach, innen viel wert“. Kostet keine FPS.
- **Offen statt heimlich:** SkyGlass sagt klar, dass ESP drin ist und gegen die Hypixel-Regeln verstößt. Wer es nutzt,
  entscheidet selbst. Jede ESP lässt sich einzeln abschalten.
- **Zielgruppen:** Grinder (Mining, Fishing, Slayer, Garden), Ironman-Spieler (nichts setzt Bazaar/AH voraus), Spieler, die
  „installieren, läuft“ wollen.
- **Gewinnen über** Design, Ruhe, Leistung, Planer, Glücksmomente und „alles in einem“.
- **Ziele für Tag 30:** Release 2.0.0 auf GitHub; keine bekannten Abstürze; Leistungsbudget eingehalten; 10–20 Tester haben
  die Beta gespielt.

## 2. Marke

- **Name:** SkyGlass. Hinweis überall: „Not affiliated with Mojang, Microsoft or Hypixel.“
- **Bildmarke:** der jetzige Edelstein, weiterentwickelt zu einem facettierten **Glas-Edelstein mit Himmel darin**
  (Himmelblau → Violett → Mint). Pixel-Fassung fürs Spiel (16/20/32 px), glatte Fassung für GitHub und Discord.
- **Farben:** Nacht `#0E0F14`, Glas `#1C1C1F`, Verlauf `#64D2FF → #BF5AF2 → #63E6E2`, Text `#FFFFFF` / `#9D9DA6`.
- **Schrift:** im Spiel die Pixelschrift (REDESIGN.md); auf Bildern eine ruhige Grotesk (z. B. Inter, SIL OFL).
- **Ton:** ruhig, präzise, kurze Sätze; kein Gamer-Geschrei.
- **Slogans:** „SkyBlock, refined.“ · „Simple outside. Rich inside.“
- **GitHub-Auftritt:** Repo-Beschreibung, Topics (`minecraft-mod`, `fabric-mod`, `hypixel-skyblock`, `skyblock`),
  Social-Preview-Bild 1280 × 640, Banner oben im README, echte Screenshots und kurze GIFs.

## 3. Produkt – Feature-Landkarte

| Bereich | Heute (1.47) | Bis 2.0 |
|---|---|---|
| Oberfläche | Design-System, neue Einstellungen | Insel, Widgets, Scoreboard, Tab-Liste, Overlays, Tooltips im Design-System (REDESIGN.md Phasen 2–6) |
| Onboarding | – | Willkommens-Blatt beim ersten Start: Look, Effekte, was spielst du → passende Standards |
| Suche | Einstellungen | Item-Liste und Strg+F gibt es seit 1.53; „Spotlight“ erst nach 2.0 (Plan vom 28.11.) |
| Items und Preise | Preise, Wert, Museum, Rarity, Item-Lock | Preisverlauf |
| Tracker und Planer | Profit, Pickup, Forge-/Ironman-Planer, Todos | Session-Archiv mit Diagrammen |
| Mining | Commissions + Guide, Hollows, Mineshaft, Ghosts | Fossil-Solver, Mineshaft-Pity |
| Fishing, Slayer, Foraging | Dashboards, Mechaniken, Karten | – |
| Farming / Garden | Pests, Visitors, Farming-Karte | Crop-Milestone-ETA, Jacob's Contest |
| Dungeons | Secrets, Keys, Chest-Profit | – (keine Dungeon-Features, Wunsch vom 27.11.) |
| Events | Diana, Hoppity, Chocolate, Crimson, Rift | Carnival, Rift-Enigma-Souls (Kuudra gestrichen 28.11.) |
| ESP | einzeln schaltbar, Reichweite `espRange` | **ESP-Hauptschalter** (alles aus mit einem Klick, z. B. für Videos) |
| Rollen | – | Abzeichen über `roles.json` im Repo (siehe 4), Vorschlag: Januar |

**Die Linie (was nie reinkommt):** Makros, Automatisierung (Auto-Klick, Auto-Laufen, Auto-Fischen), Paket-Manipulation,
Kampf-Cheats, Konto-Zugriffe. ESP, Hervorhebungen und Löser bleiben – das ist der „Soft-Cheat“.

## 4. Rollen

**Warum bezahlte Freischaltungen hier nicht funktionieren:**
1. Der Code ist offen (MIT). Eine Rollen-Prüfung kann jeder mit einer Zeile entfernen – eine Bezahlschranke wäre wertlos.
2. Mojang verbietet, Mods oder Mod-Zugang außerhalb genehmigter Kanäle zu verkaufen.
3. Eine **verkaufte** Cheat-Mod ist die riskanteste Kombination (Spiele-Firmen gehen gegen Cheat-*Verkäufer* vor, nicht gegen
   kostenlose Open-Source-Mods).
4. Geschlossener Code + Login + Cheat = sofort Verdacht auf Token-Stealer.

**Empfehlung: Rollen ohne Bezahlschranke** – je höher die Rolle, desto mehr Vertrauen und früherer Zugang:

| Rolle | Wie | Bringt |
|---|---|---|
| Nutzer | Download | alle Features |
| Supporter | freiwillige Spende | Abzeichen im Spiel, Name in den Credits, Discord-Rolle |
| Tester | vom Besitzer vergeben | Beta-Builds früher (Discord bzw. GitHub-Pre-Release), Tester-Abzeichen |
| Contributor | Code oder Daten beigetragen | Abzeichen, Credits |
| Staff | Besitzer + Helfer | Abzeichen |

**Technik ohne eigenen Server:** `roles.json` im Repo (Minecraft-UUID → Rolle). Die Mod lädt die Datei einmal pro Start über
`raw.githubusercontent.com`, hält sie im Cache und zeigt Abzeichen in Tab-Liste und Nametag (abschaltbar). Kein Login, keine
Tokens, keine Kosten.

**Spenden:** Anbieter (Ko-fi, Patreon, GitHub Sponsors) vorher auf ihre Regeln zu Game-Cheats prüfen; nur Spenden ohne
Gegenleistung außer dem Abzeichen.

## 5. Recht und Regeln

- **Hypixel:** Was nicht ausdrücklich erlaubt ist, gilt als verboten; ESP ist bannbar. → Klare Warnung in README und in jeder
  Release-Beschreibung; jede ESP einzeln abschaltbar; Hauptschalter bis 2.0.
- **GitHub:** Repos werden vor allem nach Urheberrechts-Meldungen (DMCA) entfernt. → Nur eigener Code, keine fremden Assets,
  keine dekompilierten Teile, Daten nur aus MIT-Quellen mit Lizenztext. Lokale Kopie behalten.
- **Mojang:** gratis + nichts verkauft = ok. „Minecraft“ und „Hypixel“ nicht im Namen oder Logo; „SkyBlock“ nur beschreibend.
- **Preisquellen** bleiben, wie sie sind (Entscheidung 27.11.): zuerst hysky.de (Preis-Dienst von Skyblocker), bei einem
  Fehler automatisch Hypixel-API (Bazaar), moulberry.codes (Lowest BIN) und Hypixels Item-Liste (NPC-Preise). Sperrt hysky.de
  SkyGlass einmal, fehlen nur die Durchschnitts-BINs (1 und 3 Tage) und die Motes-Preise – erst dann umstellen.
- **Privates:** Commits laufen über die GitHub-noreply-Adresse (für dieses Repo eingestellt). Vor dem Öffentlich-Schalten
  persönliche Notizen (CLAUDE.md „Wer der Nutzer ist“) in eine lokale, nicht eingecheckte Datei verschieben und alle Dateien
  auf Pfade mit Benutzernamen prüfen.
- **Geld:** Kommen regelmäßig Spenden, Gewerbe/Kleinunternehmerregelung (§ 19 UStG) prüfen lassen.

## 6. Technik

### 6.1 Mod
- Umbau und Features nach `REDESIGN.md` §8 (Plan vom 28.11.): Prüfen, Insel, Scoreboard/Tab, Kern mit Leistungs-Seite, Menü-Daten,
  Item- und Chat-Daten, Menü-Karten an Ort und Stelle.
- Neu bis 2.0: ESP-Hauptschalter, Update-Hinweis (das Onboarding-Blatt „What do you play?“ gibt es seit 1.48; Rollen-Abzeichen
  nach 2.0).
- Im README eine Liste aller Netzwerk-Abrufe (Preise, Item-Liste, Mayor, SkyHanni-Daten, später `roles.json`) – schafft
  Vertrauen. Keine Telemetrie.

### 6.2 GitHub
- Repo `Noxtryn/skyglass`, angelegt am 27.11.2026, **privat bis zum Launch**; Branch `main`.
- **GitHub Actions** (`.github/workflows/build.yml`): bei jedem Push bauen (JDK 25), prüfen, dass kein Test-Harness im Code
  oder Jar ist, Jar als Artefakt ablegen.
- **Release:** Version in `gradle.properties` + README-Abschnitt, Commit, Tag `vX.Y.Z` pushen → Actions baut, nimmt die
  Release-Notes aus dem README-Abschnitt (mit ESP-Warnung davor) und hängt das Jar an. Tags mit `-` (`v2.0.0-rc.1`) werden
  Pre-Releases (Beta für Tester).
- Später: Issue-Vorlagen (Fehler mit Screenshot + Log, Wunsch), optional GitHub Pages als kleine Website.
- Kosten: 0 € (Actions-Minuten reichen auch privat).

### 6.3 Qualität
- Leistungsbudget: alles HUD zusammen < 1 ms pro Frame auf einem Mittelklasse-PC; die Leistungs-Seite misst es.
- Testmatrix je Release: GUI-Scale 2 / 3 / 4 / Auto, alle Themes, Effects Aus / Minimal / Voll, 1080p und 1440p; einmal echt
  auf Hypixel (du).

## 7. Design mit ChatGPT Plus

Ich kann ChatGPT nicht selbst bedienen. Ablauf:
1. Prompts aus `docs/brand/CHATGPT-PROMPTS.md` in ChatGPT Plus einfügen (Logo, Icon, Wortmarke, Banner, Social-Preview,
   UI-Moodboard, Abzeichen, Trailer-Storyboard).
2. Die besten Bilder als PNG in `brand-incoming/` speichern (wird nicht eingecheckt).
3. Ich wähle mit dir aus, mache die Pixel- und Web-Fassungen und baue sie in Mod, README und GitHub-Seite ein.

Echte Spiel-Screenshots kommen aus dem Spiel. Keine fremden Logos in Bildern.

## 8. 30-Tage-Plan

Tag 1 = Freitag 27.11.2026, Launch = Samstag 26.12.2026. **C** = Claude baut, **D** = du.

**Erledigt bis Tag 2 (27.–28.11.):** 1.48 bis 1.56.29 (Aufräumen, Widgets, Sacks-Panel, Cupertino, Basis-Features, Extras,
Accessory Power, Daten-Features I/II, Mining II, Ghosts, Fishing, großes Aufräumen). Das ist weiter als der ursprüngliche Plan.
Neu geplant am 28.11. (Inhalt je Version: `REDESIGN.md` §8). Releases jeweils nur auf Wort des Besitzers.

| Tage | C | D |
|---|---|---|
| Sa 28.11.–So 29.11. | 1.56.30 Prüfen: Dumps auswerten, „ungeprüft“ richten | Dump-Runde (`REDESIGN.md` §8.4) |
| Mo 30.11.–Mi 02.12. | 1.57 Insel | testen |
| Do 03.12.–Sa 05.12. | 1.58 Scoreboard + Tab-Liste (mit Garden-ETA) | Board-Dumps, testen |
| So 06.12.–Di 08.12. | 1.59 Kern: Context, Leistungs-Seite, ESP-Hauptschalter, Daten je Profil, Update-Hinweis | Discord aufsetzen, 10–20 Tester einladen |
| Mi 09.12.–Fr 11.12. | 1.60 Menü-Daten | testen |
| Sa 12.12.–Mo 14.12. | 1.61 Item- und Chat-Daten | Clips aufnehmen |
| Di 15.12.–Do 17.12. | 1.62 Menü-Karten an Ort und Stelle; **Feature-Freeze** | Tester-/Supporter-Liste |
| Fr 18.12.–Sa 19.12. | Fehlerrunde | Beta mit Testern |
| So 20.12. | `v2.0.0-rc.1` als Pre-Release | Beta |
| Mo 21.12.–Do 24.12. | README mit Bildern, Netzwerk-Liste, Social-Preview, Topics; Lizenz- und Privat-Prüfung; Fehler | Screenshots, Trailer |
| Fr 25.12. | Launch-Checkliste, Repo fürs Öffentlich-Schalten aufräumen, Ankündigung vorbereiten | Weihnachten, nur Abnahme |
| Sa 26.12. | **Repo öffentlich + Release 2.0.0** | Discord, Clips posten |

**Wenn es eng wird, fällt in dieser Reihenfolge weg:** 1.62 (die Karten bleiben, wie sie sind) → SkyBlock Guide und Power Stones
aus den Menü-Daten → Sortierung der Tab-Liste. Carnival nur, wenn vor dem Freeze Zeit bleibt; Spotlight, Rollen-Abzeichen und
GitHub Pages kommen nach 2.0.

## 9. Launch und Marketing

- **Kanäle:** GitHub (README mit Bildern/GIFs, Releases, Topics), eigener Discord (Download-Link zeigt auf GitHub Releases),
  YouTube Shorts / TikTok mit kurzen Clips (Insel, Widgets, Drop-Flug, ESP).
- **Nicht:** Hypixel-Forum und Hypixel-Discord (Cheats dort zu bewerben ist verboten); r/HypixelSkyblock nur nach Lesen der
  Regeln – im Zweifel nicht.
  *Nachtrag 7.12.2026:* Das galt der Ausgabe mit ESP. Für die Ausgabe ohne ESP ist das Hypixel-Forum offen (SkyBlock > Creative Corner, dort stehen
  auch Modpacks); der Text muss aber selbst geschrieben sein, KI darf dort nur übersetzen. Im Spiel nie werben.
- **Launch-Tag:** Release 2.0.0 mit Changelog, Trailer 45 s, Ankündigung im Discord.
- **Danach:** jede Woche ein Update mit kurzer Changelog-Geschichte; Abstimmungen im Discord; Tester-Programm.
- **Kennzahlen:** Downloads je Release (GitHub zählt sie je Datei), Stars, Discord-Mitglieder, Fehlermeldungen.

## 10. Kosten

0 €. GitHub (Repo, Actions, Releases) ist gratis; optional eine Domain (~15 €/Jahr) und Discord-Bot-Hosting (0–5 €/Monat).

## 11. Risiken

| Risiko | Gegenmaßnahme |
|---|---|
| Nutzer werden auf Hypixel gebannt | klare Warnung, ESP einzeln + Hauptschalter, Reichweite begrenzt, keine Makros/Automatisierung |
| Repo wird gemeldet oder gesperrt | nur eigener Code, keine fremden Assets, Lizenzen mitliefern; lokale Kopie + Git-Verlauf |
| Skyblocker sperrt den Preis-Dienst für SkyGlass | Rückfälle gibt es schon (Bazaar, Lowest BIN, NPC); erst umstellen, wenn es passiert |
| Misstrauen (Angst vor Token-Stealern) | Open Source, Jars baut GitHub Actions nachvollziehbar, kein Login, Netzwerk-Liste im README |
| Private Daten im öffentlichen Repo | noreply-Adresse, Prüfung vor dem Öffentlich-Schalten (Tag 29) |
| 30 Tage sind knapp | Phasen-Releases, Feature-Freeze an Tag 21, Kürzungsliste |
| Alles hängt an einer Person | Doku aktuell halten (HANDOFF, REDESIGN, MASTERPLAN), Git-Verlauf |

## 12. Noch offen

- **Rollen:** geplant ohne Bezahlung (Abschnitt 4), noch nicht bestätigt; Vorschlag: nach 2.0.
- **Plan vom 28.11.:** die drei Fragen in `REDESIGN.md` §8.6 (Menü-Karten, große Titel in der Mitte, was nach 2.0 kommt).

## Quellen (Stand 26.11.2026)

- Minecraft – Commercial Usage Guidelines (Mojang): https://www.minecraft.net/en-us/article/commercial-usage-guidelines-updated
- Hypixel – Allowed Modifications: https://support.hypixel.net/hc/en-us/articles/6472550754962/
