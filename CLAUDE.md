# SkyGlass – Kontext für Claude Code

Diese Datei liest Claude Code automatisch. Bitte zuerst ganz lesen, danach `docs/HANDOFF.md` (Stand + offene Aufgaben),
`docs/ARCHITECTURE.md` (wie der Code aufgebaut ist) und `docs/WORKFLOW.md` (bauen, testen, ausliefern).

## Was das Projekt ist

**SkyGlass** ist ein Fabric-Client-Mod für **Minecraft 26.2** (Java 25) für **Hypixel SkyBlock**.
Ziel des Besitzers: SkyGlass soll **Skyblocker und SkyHanni (und Feesh, SkyOcean) komplett ersetzen** – alle wichtigen Features
in einem Mod, in einem eigenen, einheitlichen Stil:

- **Glas-Look:** abgerundete, halbtransparente „Glas“-Karten, weiche Schatten, ein Akzent-Farbton, alles im selben Stil
  (HUD, Scoreboard, Tab-Liste, Chat, Menüs, Tooltips, Overlays für Storage/Wardrobe/Equipment).
- **„Glücksgefühle“:** Momente (seltene Drops, neue Rekorde, Level-ups, Pristine, neue Hasen …) bekommen eine kurze, schöne
  Einblendung. **Aber:** der Besitzer reagiert empfindlich auf zu viele Effekte und auf FPS-Verluste. Es gibt deshalb
  `Look > Effects`: Aus / **Minimal (Standard)** / Voll. (Die Start-Config ist die des Besitzers: dort stehen `effects` auf Voll und
  `moments` an – so gewollt, bestätigt mit Phase 4; neue Moments werden trotzdem nicht gebaut.) Minimal = leichte, billige Bewegung (Pop-in, Gleiten, Farbe), keine
  Partikel, Strahlen, Ringe, Glows, Konfetti. Neue Effekte immer so bauen, dass Minimal billig bleibt (`Fx.full()` / `Fx.light()`).
- **Aufräumen statt mehr (Wunsch des Besitzers, 27.11.2026):** nicht denselben Fehler wie Skyblocker/SkyHanni machen - nur
  notwendige Features, keine „1000 HUDs“. **Keine neuen HUD-Karten** und keine Karten neben Menüs; Daten-Features gehören an Ort und
  Stelle: Tooltip-Zeilen, Zahlen auf Slots, vorhandene Board-/Tab-Zeilen (Vorbild: Tuning-Punkte auf dem Board, HotM-Kosten im Tooltip).
  **Moments sind archiviert** (`Notifications > Moments`, aus): keine neuen Moments bauen; nur `LuckShow.alert` (der Spieler muss
  handeln) und `LuckShow.say` (Antwort auf eigene Taste) sind erlaubt. **Keine Dungeon-Features** bis auf Weiteres (Ausnahme, von ihm am 26.12.2026 bestellt: die Bosse von Etage 3 und 5, `dungeon/BossFights`). Erst sortieren und
  prüfen, dann Neues.
  **Keine Karte für HotM / HotF** (erneut 27.11.): Werte auf dem Icon im Menü (freie Tokens als Zahl), Kosten im Tooltip. Alles
  einfacher: Oberfläche Apple-einfach (wenige Elemente, ein Akzent, kurze Wörter), Code sauber (ein Ort je Feature, je ItemStack
  gecacht). Die Liste der Daten-Features: `docs/DATA-FEATURES.md`.
- **Themes (seit 6.12.2026, sein Wunsch: zwei, „sehr professionell, aber in jeder Art unterschiedlich“):** **Glassy** (Standard: Rauchglas wie
  ein Messgerät, eigene Schrift „Russo One“) und **Classic** (HUD schlicht wie SkyHanni/Skyblocker: Spielschrift mit Schatten, ohne
  Hintergrund oder mit flachem – „sieht gut aus“, so lassen; **Fenster flach, matt und modern**, weil ihm die Minecraft-Knöpfe zu alt aussahen,
  6.12.2026: Farben `Theme.F_*`, runde Schalter, einfarbige Symbole `App.glyph`; Hotbar, Truhen, Tooltips bleiben Minecrafts). Umschalter:
  `Appearance > Look`. **HUD-Karten seit 7.12.2026 wie das Scoreboard (sein Wunsch):** `Widget.of(id, Signs.…, Hues.…, Titel, Breite)`, Bereiche mit
  `band(...)`, jede Zeile mit `sign(...)` oder Bild, Geld gold (`MoneyCards`), feste Farbe je Tätigkeit (`ui/Hues`, auch auf dem Scoreboard). 
  **Jede Oberfläche muss in beiden stimmen:** Karten über `ui/Widget`, Fenster auf `Glass.window`, Bedienelemente aus
  `ui/Controls`, Balken über `Glass.meter`/`progressBar`; eigene Farben und Rundungen nur hinter `Theme.classic()` (Fenster) oder
  `Theme.plain()` (Classic-HUD). Ansehen ohne Spiel: `gradlew test --tests "dev.skyglass.look.*"` → `build/look/*.png`. Runde Formen und
  Ränder zeichnet `Glass` als Vektor in echter Bildschirm-Auflösung (`Glass.shape`/`stroke`);
  Fortschritt rot → gelb → grün über `Glass.progressBar`/`Glass.progress`. Dichte/Farbe aus `gui/Theme` (`opacity()`,
  `tint()`) holen, nie direkt `cfg.tint`/`cfg.glassOpacity` – dann greifen alle Themes. Farbige Karten über `Theme.colorCard`,
  Titel-Abzeichen über `Theme.titlePill`.
- **Nur das Nötige an, alles am richtigen Ort (ab 1.48):** Jede Funktion ist im Katalog ein `feature(...)`; `.essential()` nur, wenn
  sie überall gebraucht wird (Standard an), Insel-/Skill-Funktionen `.recommended()` (kommen mit dem Haupt-Schalter der Seite),
  alles andere startet aus. HUD-Karten zeigen sich nur auf ihrer Insel / bei ihrer Tätigkeit.
- **Start-Einstellungen = die des Besitzers (seit 1.59.30, sein Wunsch):** Neue Spieler starten mit
  `assets/skyglass/default-config.json` (aus seiner Config, ohne Spielerdaten); was dort fehlt, setzt der Katalog
  (`essential()`). Keine Startfrage mehr („What do you play?“ und die Ironman-Frage sind weg). Neue Funktion: in der Datei mit dem Wert
  eintragen, den der Besitzer will, sonst gilt der Katalog.
- **Neben anderen Mods (seit 8.12.2026, sein Ja zu dieser einen Startfrage):** Wer SkyHanni, Skyblocker … installiert hat, wird **einmal** gefragt, wer das
  Doppelte zeigt (`settings/OtherMods`). Eine neue Funktion, die eine dieser Mods auch hat, bekommt eine Zeile in `assets/skyglass/data/other_mods.json` –
  die Stellen nur aus ihren Einstellungsdateien und Feature-Listen, nie aus ihrem Code.
- **Zwei Ausgaben, sonst nichts (seit 6.0, 22.12.2026, Wunsch des Besitzers):** `cheat` und `legit`, je Minecraft-Version eine Jar:
  `skyglass-<v>+mc<Version>-cheat.jar` / `-legit.jar`. AutoTools nur in 26.2-cheat, ESP und Automatik nur in cheat, ohne Freischaltung (die 15 Klicks
  sind weg). Auf GitHub beide zur Auswahl, auf Modrinth und CurseForge nur legit und **ohne** das Wort im Namen. Keine `.sha256`-Dateien.
  Alles dazu: `docs/EDITIONS.md`. Bauen: `tools/build_all.sh`. In seine Instanzen kommt cheat.
- **ESP** einzeln schaltbar, Reichweite begrenzt (`espRange`), **Streamer-Modus** (nur in Sicht). Blöcke leuchten als Kontur (`mining/BlockGlow`, Auswahl
  `mining/BlockOutline`), nie als Kasten. Neue ESP-Einstellungen mit `.soft()` markieren, Welt-Zeichnungen in `mixin/LevelRendererMixin` in den ESP-Block,
  Leuchten über `world/Glows`; in legit eigene Klasse mit leerem Gegenstück in `src/legit`, oder die Stelle zwischen `// #full` und `// #end`.
- **Automatik** (handelt, klickt oder schreibt von selbst) gehört nie in legit; neue Fälle in `verifyStore` und `Edition.WITHOUT` eintragen.
  Nie, auch nicht in cheat: Paket-Manipulation, Umgehen von Anti-Cheat.
- **Webseite (seit 29.11.2026):** `site/` (reines HTML/CSS/JS, kein Build) geht über `.github/workflows/pages.yml` auf GitHub Pages:
  https://noxtryn.github.io/SkyGlass/ (Groß-/Kleinschreibung zählt). Eine Änderung nur an `site/` ist kein Release der Mod (kein Tag,
  Version bleibt). Seit 4.12.2026 für 5.0 neu gebaut (lokal; geht erst mit dem Release online). Bilder des Besitzers liegen in
  `site/assets/media/`; Prompts und Stand in `docs/brand/WEBSITE-PROMPTS.md`, Eingang `brand-incoming/`. Auf seinem PC sind die
  Windows-Animationen aus: Browser zeigen dort zuerst die ruhige Fassung (Knopf „Play motion“), Details in `docs/HANDOFF.md`.
- **SkyGlass Pack** (seit 22.12.2026 statt Aetherion, sein Wunsch): SkyGlass schaltet nur ein Paket um, das schon in `resourcepacks` liegt (`packs/SkyGlassPack`,
  Name „SkyGlass Pack…“, Paket-ID `skyglass`, braucht Catharsis), und nimmt seine modernen Icons, wenn sie darin sind. **Kein Download, kein Upload:** für keine
  der Quellen (Hypixel+, Toy Car, Skizzex …) ist eine Erlaubnis zum Weitergeben bekannt.
- **Fremdes nur mit Lizenz (22.12.2026, sein Wunsch):** alles Fremde steht in `THIRD-PARTY-NOTICES.md` (liegt auch in der Jar). Keine Bilder aus Minecraft, aus
  anderen Packs oder aus dem Netz in die Jar; eigene zeichnen `tools/art` und `tools/ghost_pack.py`.
- **Client (seit 22.12.2026, sein Wunsch):** eigenes Titel- und Pausenmenü, Dark/Light, SOCKS5-Proxy (nur cheat, nur als Knopf oben mit eigenem Fenster).
  Neue Oberflächen in Dark-Farben schreiben, `gui/Tone` übersetzt sie; Aufbau und Regeln: `docs/CLIENT-PLAN.md`.
- **Alles einstellbar und sortiert** in der Einstellungen-App (`/sg`): jede Einstellung steht genau einmal in
  `settings/Catalog` (Seite, Gruppe, Art des Bedienelements); `settings/SettingsScreen` zeichnet nur. Seit 2.4 sind Seiten zu
  Kategorien zusammengefasst (`settings/App`, `Catalog.home()`), mit eigenen Icons (`tools/icons/apps.html`) in der Seitenleiste;
  **kein Handy-Look** (Wunsch 30.11.: Seitenleiste bleibt, oben ein runder Profil-Kreis mit dem Skin-Kopf und dem aktiven Profil).
  Profile in `config/Profiles` (Spielerdaten bleiben in allen gleich). Plan: `docs/SETTINGS-DASHBOARD.md`.
- **Redesign „Außen einfach, innen viel wert“ (ab 1.47.0):** Plan, Design-System und Phasen bis 2.0 in `docs/REDESIGN.md` –
  vor jeder Arbeit an Oberflächen lesen. Neue Oberflächen nur mit `dev.skyglass.ui` (Farben, Schrift, Symbole, Federn, Bausteine).
- **Ironman-tauglich:** Der Besitzer spielt Ironman – Features dürfen nicht voraussetzen, dass man im Bazaar/AH kauft.

## Wer der Nutzer ist / wie antworten

- Antworten **auf Deutsch, kurz und klar**. Er schreibt locker und mit Tippfehlern – Absicht verstehen, nicht nachfragen,
  wenn es eindeutig ist.
- Er gibt oft mehrere Wünsche auf einmal und schiebt Nachrichten während der Arbeit nach → alles mitnehmen, Reihenfolge beachten
  („dannach“ = erst das aktuelle fertig machen).
- Nach jedem fertigen Schritt: `CHANGELOG.md` schreiben, bauen, installieren, kurz auf Deutsch sagen was neu ist und **ehrlich**, was nicht
  auf Hypixel getestet wurde.
- **Versionen seit 2.0 (29.11.2026, sein Wunsch):** 2.0, 2.1, 2.2 … Die Version in `gradle.properties` bleibt, bis er sagt, dass
  hochgezählt wird. „Hochgehen“ heißt dann: nächste Nummer **und gleich releasen** (Commit, Tag `v2.1`, Push), ohne nochmal zu fragen.
  Dazwischen sammeln sich die Änderungen in `CHANGELOG.md` unter `## Next` (beim Hochgehen wird daraus `## 2.1 - …`; aus diesem
  Abschnitt macht GitHub Actions die Release-Notes). Die `README.md` ist seit 29.11.2026 nur noch die Startseite (Banner, Knöpfe,
  Feature-Karten aus `docs/readme/`, gebaut mit `tools/art/readme.html`) – keine Versionsabschnitte dort.
- **Nicht von selbst releasen** (seit 27.11.2026, sein Wunsch: „nicht immer releasen, nur wenn ich sage“): kein Commit, kein Tag, kein
  Push, bis er es sagt. Bis dahin nur lokal bauen und in den mods-Ordner installieren; die Änderungen sammeln sich im Arbeitsverzeichnis.
- Er testet auf dem echten Server und meldet Fehler meist mit Screenshot.
- **Kein Minecraft starten** (seit 27.11.2026, sein Wunsch): kein `runClient`, kein Dev-Harness – nur bauen, installieren, pushen
  und ehrlich sagen, dass nichts gestartet wurde. Er testet alles selbst.

## Harte Regeln (nicht verhandelbar)

1. **Eigener Code, MIT-Lizenz.** Nichts aus Skyblocker (LGPL) oder SkyHanni (LGPL) kopieren. Deren Feature-Listen darf man
   lesen („was gibt es“), aber nicht „wie es programmiert ist“. **Keine Mod-Jars dekompilieren.**
   Ausnahme auf Wunsch des Besitzers (1.12.2026, Diana): der Quellcode von **SBO** (SkyblockOverhaul, Apache-2.0) darf gelesen
   werden, um zu verstehen, wie das Spiel sich verhält (Form der Spaten-Spur, Partikel der Burrows). Übernommen werden nur diese
   gemessenen Fakten, mit Dank in `data/diana.NOTICE.txt` – der Code bleibt eigener. Was SBO selbst aus SkyHanni hat (der
   Pfeil-Guess), bleibt tabu.
2. **Daten nur aus MIT-Quellen, Lizenztext mitliefern** (`src/main/resources/assets/skyglass/data/*.LICENSE.txt`):
   SkyHanni-REPO (Regex-/Daten-JSONs, MIT), NotEnoughUpdates-REPO (MIT), SkyblockRepo (MIT). Ausnahme auf Wunsch des Besitzers
   (29.11.2026): `data/rare_catches.json` (welche Seekreaturen beim Fang einen Titel bekommen, in welcher Farbe) aus Feesh
   (Apache-2.0, Lizenztext daneben) – nur Daten, kein Code. Fakten über das Spiel (Texte von
   Chatnachrichten, Zahlen) sind ok.
3. **FPS zuerst.** Keine Arbeit pro Frame, die man cachen kann (Regex vorkompilieren, `Rx.p`, `NameCache`, Caches pro
   ItemStack). GUI: **viele kleine Elemente sind teuer** (Minecraft 26.2 prüft jedes neue GUI-Element gegen alle vorherigen):
   Glas-Formen immer über `Glass`/`GlassKit` zeichnen – die bündeln eine Karte zu **einem** Element (`QuadBatch`). In Schleifen
   (Raster von Slots) erst alle Hintergründe in `Glass.begin()/end(g)`, danach die Items.
4. **Keine Chatzeilen von SkyGlass** für Infos (der Nutzer will das nicht). Stattdessen Titel, kurze Einblendung
   (`LuckShow.flash/line/pop`) oder Karte. Ausnahme: Antworten auf eigene `/skyglass`-Befehle.
5. **ESP verschwindet sofort** mit dem Mob/Block (`world/EspLive.gone`, Block-Änderungen über `ClientLevelMixin`).

## Bauen (Windows, dieser Ordner ist der Workspace)

- JDK **25** nötig (`JAVA_HOME` auf ein JDK 25 setzen). Gradle 9.8.2 kommt über den Wrapper.
- `gradlew.bat build` → `build\libs\skyglass-<version>.jar` (in den `mods`-Ordner kopieren, alte `skyglass*.jar` löschen).
- Dev-Client: `gradlew.bat runClient` (Testwelt, Hypixel-Inhalte über die Demo-Szenen, siehe `docs/WORKFLOW.md`).
- Version: `gradle.properties` → `version=`. `/skyglass` im Spiel zeigt die Version.
- Git: Branch `main`, Commits mit der GitHub-noreply-Adresse (lokal eingestellt). Release = Commit + Tag `vX.Y` pushen →
  GitHub Actions baut, prüft und veröffentlicht (`.github/workflows/build.yml`, `docs/WORKFLOW.md`).
- **Das Repo wird öffentlich:** keine privaten Daten in Dateien (Pfade mit Benutzernamen, E-Mail-Adressen, Schlüssel).

## Nächste Aufgaben (Details in docs/HANDOFF.md)

**Seit 3.12.2026 gilt `docs/PHASES-4X.md`** (18 Phasen bis 5.0, Wunsch des Besitzers): eine Phase = ein Test-Build, danach „Phase N+1?“.
Dort stehen auch die Änderungen vom 3.12. an den Regeln oben: HUDs, die er ausdrücklich bestellt (Crimson-Reputation, Money Making),
sind erlaubt; am Ende kommt eine Ausgabe **ohne ESP und ohne Auto-Tools** auf Modrinth und CurseForge dazu; die KI darf Einstellungen
selbst ändern (mit Undo, nie Soft-Cheats). Ein Tag wird nie verschoben; vor jedem Tag `gradlew.bat build -PnoPrivate`.

1. ~~Forge-Planer~~, ~~Ironman-Planer + Todos~~ – fertig in 1.43.0 / 1.44.0 (`planner/`, `/sg dashboard`); ~~Themes mit eigenen
   Formen + Ghost-Grinding~~ – fertig in 1.46.0.
0. **Masterplan** `docs/MASTERPLAN.md` (30-Tage-Plan; **2.0 ist auf Wunsch des Besitzers schon am 29.11.2026 erschienen**, der Plan
   läuft unter 2.x weiter). Entschieden am 27.11.:
   Name bleibt, ESP bleibt, nur GitHub, nur 26.2, Repo privat bis zum Launch. Rollen: ohne Bezahlung geplant, unbestätigt. Bilder kommen über
   `docs/brand/CHATGPT-PROMPTS.md` → `brand-incoming/`.
2. **Redesign** nach `docs/REDESIGN.md` (Reihenfolge seit 27.11. nach Wunsch des Besitzers): 1.47 Einstellungen-App, 1.48
   Aufräumen (Themes, Haupt-Schalter, nur Nötiges an, „What do you play?“), 1.49 einheitliches Karten-Layout (`ui/Widget`), 1.50
   Sacks-Panel (so groß wie das Menü), 1.51 Cupertino-Theme, 1.52 Basis-Features (Rezept-Panel R/U, Schnellleiste, Wiki F4,
   Erinnerungen, sauberer Bildschirm), 1.53 Extras (Item-Liste, Strg+F, Mausrad-Blättern, Fuel, Amboss, Minion-Karte, Handel-
   Titel, Aliase/Tasten), 1.54 Accessory Power (früher Magical Power) neben der Accessory Bag + Pet-XP im Tooltip (NEU-REPO-
   Daten, `tools/neu_accessories.py`), 1.54.1–1.54.3 Critter Safari (ESP ohne HP-Tag, Orte durch Wände, Safari-Karte, Guide,
   Vorhalte-Punkt – **kein Makro**, der Besitzer spielt selbst) – fertig. 1.55 Daten-Features (Shop-Wert, Tuning, Spots, Composter, Gem-Slots, Chatzeile kopieren …); 1.56 Mining II (ESP, Abbau-Timer, Kälte, Scatha, Nucleus) – fertig; Trank-Timer = Board-Zeile `board/Effects` (1.56.20) – fertig.
   **Plan ab 28.11. bis 2.0: `docs/REDESIGN.md` §8** (Regeln für saubere Features in §8.1, Dump-Runde in §8.4): 1.56.30 Prüfen →
   1.57 Insel → 1.58 Scoreboard/Tab → 1.59 Kern → 1.60 Menü-Daten → 1.61 Item-/Chat-Daten → 1.62 Menü-Karten an Ort und Stelle → 2.0.
4. **Regel beim Bauen:** Kein `new ItemStack(...)` in statischen Feldern/Initialisierern – beim Mod-Start sind die Item-Daten noch
   nicht da („Components not bound yet“ = Absturz beim Start). Icons erst beim ersten Zeichnen erzeugen.
   Karten und Knöpfe neben Menüs über `gui/UnderTooltip.register(screen, …)` zeichnen, nicht über `ScreenEvents.afterExtract`
   (das läuft nach dem Tooltip, die Karte läge dann darüber).
3. Garden-ETA ist jetzt eine Board-Zeile in 1.58; Carnival nur, wenn vor dem Freeze (17.12.) Zeit bleibt. **Gestrichen (28.11.2026,
   Besitzer):** Kuudra (kommt nicht) und alles zu Rancher's Boots (benutzt man nicht mehr) – auch nicht als Slot-Zahl oder Preset.
