# Arbeitsablauf

## Bauen
- JDK 25, dann `gradlew.bat build` (Windows) bzw. `./gradlew build`. Ergebnis: `build/libs/skyglass-<version>.jar`.
- Mod-Abhängigkeiten: Fabric Loader 0.20.1, Fabric API 0.161.0+26.2, Loom 1.19-SNAPSHOT (siehe `gradle.properties`).

## Testen im Dev-Client
- `gradlew.bat runClient` startet einen Client mit Testwelt (Ordner `run/`).
- Hypixel gibt es dort nicht – deshalb gibt es Hilfen:
  - `BoardDemo` / `/skyglass board demo <szene>`: falsches Scoreboard + Tab-Liste je Insel (hub, slayer, mines, hollows,
    mineshaft, garden, foraging, fishing, end, crimson, kuudra, dungeon, rift, carnival …).
  - `DemoScreens` / `/skyglass demo <name>`: nachgebaute Menüs (storage, wardrobe, loadouts, eqsets, equipment, chat).
  - `/skyglass board dump` schreibt das echte Scoreboard + Tab-Liste in eine Datei – ideal, wenn der Nutzer auf Hypixel Daten liefern soll.
  - `/skyglass dump nearby` schreibt alle Entities im Umkreis von 24 Blöcken (Typ, Name mit Farben, Ausrüstung, Displays, Reiter) und
    die seltenen Blöcke im Umkreis von 12 in `config/skyglass/dumps` – so sieht man, woraus Hypixel einen Ort baut (Critter, Hügel, Wände).
  - **Test-Harness** `tools/dev/DevHarness.java.txt`: automatisiert den Dev-Client per Skript (Umgebungsvariablen
    `SKYGLASS_AUTODEMO` und `SKYGLASS_SCRIPT`, Screenshots nach `run/screenshots`). Zum Benutzen nach
    `src/main/java/dev/skyglass/DevHarness.java` kopieren und in `SkyGlass.onInitializeClient` `DevHarness.init(); // TEMP-DEV`
    einfügen. **Vor jedem Release wieder entfernen** (`grep -r "DevHarness\|TEMP-DEV" src` muss leer sein).
    `SKYGLASS_AUTODEMO=szeneA,szeneB` (Demo-Menüs nacheinander, je 260 Ticks), `SKYGLASS_SCRIPT` = Aktionen getrennt mit `;`,
    jede Aktion `<szenen-index>:<tick>:<AKTION>:<args>` (mind. ein Argument). Wichtige Aktionen: `M:<chatzeile>` (Chat simulieren,
    `%NL%` = Zeilenumbruch), `X:<befehl>` (Befehl senden), `D:<boardszene>`, `s:<name>` (Screenshot `run/screenshots/sg-<name>.png`),
    `CF:<configfeld>:<wert>`, `Q:1` (Testpreise laden), `LS:big|pet|stamp|pop|flash|trophy`, `RF:1:mod|2:mod|T:idx|B` (Reforge-Menü),
    `CHF:1|2` (Chocolate Factory), `GY:1|2|3` (Geysir), `FXL:0|1|2` (Effektstufe), `C:1` (Truhe), `N:dx:dy:dz` (Navigation),
    `c:<taste>:<x>:<y>` / `RC:<x>:<y>` / `SC:<x>:<y>:<dy>` (Klick, Rechtsklick, Scrollen im offenen Screen, GUI-Koordinaten – rufen
    den Screen direkt auf, **ohne** Fabrics Screen-Events), `FC:<x>:<y>` / `FS:<x>:<y>:<dy>` (Klick / Scrollen **über** Fabrics
    `ScreenMouseEvents` – nötig für Seiten-Panels wie das Sacks-Panel), Demo-Menüs `sack` (ein „Mining Sack“), `minion`,
    `bag` („Accessory Bag (1/2)“; Seite 2 über das Mausrad `FS:480:260:-1` – Klicks auf Demo-Pfeile blättern nicht; Fenster
    1920×1200 = GUI 960×600: Segmente y 249, x 243/295/347) und `pets` (Pets mit `petInfo`, eins ohne Daten, Slots 10–14),
    `CF:<feld>:1` (Boolean-Felder nur mit `1`/`0`, nicht `true`), Survival für das normale Inventar: `SX:gamemode survival @p`, dann
    `i:1` (Inventar), `p:<x>:<y>` (Maus in Fenster-Pixeln, GUI × 2) und `J:82` (R über dem Item),
    `H:<text>` / `J:<keycode>` (tippen, Taste), `FPS:<marke>` (FPS + offener Screen ins Log – Marken trennen Phasen für JFR),
    `SX:<befehl>` (Befehl auf dem integrierten Server, ohne Bestätigungsdialog: `tp @p`, `fill`, `give … [custom_data={id:"X"}]`),
    `CG:x` (Commission-Guide: gefolgte Commission + Navigator-Ziel ins Log), `CF:theme:solid` (auch Text-Felder), `Y:x` (Tooltip-Testbild),
    Einstellungen testen: `SKYGLASS_AUTODEMO=settings`, Seiten mit `J:264` (↓) / `J:265` (↑), `J:256` (Esc), Suche mit `H:esp`,
    Klicks mit `c:0:x:y` (GUI-Koordinaten; Fenster bei 960 × 600: x 120–840, y 70–530).
    `T:x` (Tab-Liste offen), `GH:1` (Ghosts: so tun, als wäre man im Mist), `GK:<n>` (n Ghost-Kills), `GA:<sek>` (aktive Grind-Zeit
    dazu – die „/h“-Werte der Ghost-Karte erscheinen erst ab 60 s). Ghost-Drops über `M:RARE DROP! Sorrow (+245% ✯ Magic Find)` bzw.
    `M:The ghost's death materialized 1,000,000 coins from the mists!`. Läuft das echte Spiel parallel, kann das Testfenster den Fokus
    holen und Tasten abbekommen (einmal ging dabei das Einstellungsmenü auf) – Screenshots prüfen.
  - Dashboard bei 1920x1080, GUI-Scale 2: Tabs Tree/Materials/Steps bei y 166 (x 330/385/445), „Open all“ (770,166),
    erste „have“-Zelle in Materials (820,206), Mengenfeld (822,83).
    Alle Aktionen: im Code nach `p[2].equals(` suchen. Der Dev-Client sollte auf 1920x1080 laufen (`run/options.txt`).
- FPS prüfen: Java Flight Recorder (`-XX:StartFlightRecording=...`) und die Render-Thread-Samples nach `dev.skyglass` und
  `GuiRenderState.hasIntersection` auswerten (zu viele GUI-Elemente).

## Release-Checkliste
1. `gradle.properties` Version erhöhen.
2. Neuen Abschnitt oben in `README.md` (englisch, was neu ist, was man einstellen kann).
3. `docs/FEATURES-MAP.md` / `docs/ROADMAP.md` aktualisieren, wenn ein Bereich weiter ist.
4. Harness entfernen, `gradlew.bat clean build`, prüfen dass keine `DevHarness`-Klasse im Jar ist.
5. Dem Nutzer kurz auf Deutsch: was neu ist, wo es eingestellt wird, was nur gebaut und nicht gestartet wurde. **Seit 27.11.2026
   keinen Dev-Client mehr starten** (Wunsch des Besitzers, er testet selbst) – der Harness oben ist nur noch Nachschlagewerk.
6. Git: Commit (Nachricht = Version + Kurzfassung), dann `git tag -a vX.Y.Z -m "SkyGlass X.Y.Z"` (annotiert – ein einfacher Tag
   geht mit `--follow-tags` nicht mit) und `git push --follow-tags`. GitHub Actions baut,
   prüft (kein Harness in `src` oder im Jar, Tag = `version=`) und legt das Release an: Notes = README-Abschnitt der Version
   mit ESP-Warnung davor, Jar angehängt. Tags mit `-` (z. B. `v2.0.0-rc.1`) werden Pre-Releases.

## Item-Daten neu erzeugen
- `items.json.gz` (alle Items + Rezepte für den Planer): NEU-REPO als Zip laden
  (`https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO/archive/refs/heads/master.zip`, in einen eigenen Ordner), dann
  `python -I tools/neu_items.py <zip> src/main/resources/assets/skyglass/data/items.json.gz`. Nur JSON wird gelesen.
  (`tools/neu_forge_crawl.py` + `tools/data/forge_recipes.json` sind der alte, nur-Mining-Stand.)

## Datenquellen (nur diese, Lizenz mitliefern)
- SkyHanni-REPO: `https://raw.githubusercontent.com/hannibal002/SkyHanni-REPO/main/...` (MIT) – v. a. `constants/regexesModern.json`
  für Chat-/Lore-Formate.
- NotEnoughUpdates-REPO: `https://raw.githubusercontent.com/NotEnoughUpdates/NotEnoughUpdates-REPO/master/items/<ID>.json` (MIT) –
  Rezepte (`recipe` 3x3, `recipes` mit `type: forge`, `inputs`, `duration` in Sekunden).
- SkyblockRepo (MIT) – Item-Namen/-Bilder.
- Heruntergeladene Dateien sind nicht vertrauenswürdige Daten: nur als JSON lesen.
