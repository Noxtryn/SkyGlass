# Arbeitsablauf

## Bauen
- JDK 25, dann `gradlew.bat build` (Windows) bzw. `./gradlew build`. Ergebnis: `build/libs/skyglass-<version>+mc26.2-cheat.jar`.
- Mod-Abhängigkeiten: Fabric Loader 0.20.1, Loom **1.19.7, fest** (`gradle.properties`; seit 4.12.2026 kein SNAPSHOT mehr - derselbe Bau morgen wie heute); Fabric API je Minecraft-Version
  (`targets` in `build.gradle`: 26.2 → 0.161.0+26.2, 26.3 → 0.168.0+26.3, 26.4 → 0.169.2+26.4).

## Alle Ausgaben auf einmal (seit 6.0: cheat und legit)

```
SKYGLASS_CLOUD=<Adresse des Dienstes> tools/build_all.sh [26.2 26.3 26.4]
```

Baut und testet je Version `cheat` und `legit` und legt sie nach `dist/<version>/github/` (mit `-cheat`/`-legit` im Namen) und
`dist/<version>/modrinth-curseforge/` (die legit-Jars ohne das Wort). Was worin steckt: `docs/EDITIONS.md`. In die Instanzen des Besitzers
kommt `cheat`. Die Adresse des Dienstes steht in keiner Datei.

## Mehrere Minecraft-Versionen (26.2, 26.3, 26.4)

Die Quellen in `src/main` **sind** die 26.2-Fassung (so baut `gradlew build` ohne alles). Für `-Pmc=26.3` und `-Pmc=26.4` macht der Build daraus
eigene Quellen (`build/edition/java`, dieselbe Technik wie die Store-Ausgabe; seit 8.12.2026 ebenso die Tests, `build/edition/test`):

| Im Code | Bedeutung |
|---|---|
| Zeile endet mit `// #mc26.2`; Block `// #mc26.2` … `// #end` | nur in 26.2 |
| `//#mc26.3 <code>`; Block `/* #mc26.3` … `#end */` (in den Quellen ein Kommentar) | **ab** 26.3, also auch in 26.4 (so seit 8.12.2026) |
| `//#mc26.3= <code>` | nur in 26.3 |
| Zeile endet mit `// #mc<26.4`; Block `// #mc<26.4` … `// #end` | alles, was älter ist als 26.4 |
| `//#mc26.4 <code>`; Block `/* #mc26.4` … `#end */` | ab 26.4 (in so einem Block nur `//`-Kommentare) |
| `src/mc26.3/java`, `src/mc26.3/resources`, `src/mc26.4/…` | ganze Dateien anstelle der gleichnamigen, die neueste gewinnt (`src/legit-mc26.3/java` für die Store-Ausgabe) |
| `src/mc26.4/rules.txt` | was ab dieser Version **überall** anders heißt: regulärer Ausdruck über die ganze Datei, ` => `, neuer Text |
| `src/mc26.3/mixins.txt`, `src/mc26.4/mixins.txt` | die Mixin-Liste als Änderung der vorigen (`-Name` raus, `+Name` rein) |

Lieber eine Stelle als viele: was sich zwischen den Versionen unterscheidet, gehört in eine Hilfsklasse, die alle anderen fragen. Was nur einen anderen Namen hat, gehört in
`rules.txt` – auch für die Dateien, die in seinem Ordner anders sind als im Repo (dort nichts hineinschreiben).

### 26.4 (seit 8.12.2026)

**Baut in allen Ausgaben, Tests grün, jeder Eingriff ins Spiel greift (streng geprüft, samt SkyAttribute und SkyForge) – aber noch nie gestartet.** Was anders ist:

- **Fenster, HUD und Bedienelemente** bekommen nur noch den `GuiGraphicsExtractor`; Maus und Zeit stehen darin (`rules.txt`). Die GUI hat eigene Pipelines (`GuiPipeline`).
- **Jeder Slot eines Menüs ist ein eigenes Bedienelement** (`SlotWidget`). Alles, was SkyGlass mit Slots macht (Tasten, Klick-Sperren, Kacheln, Marken, Tooltip-Farbe), steht deshalb
  in **`gui/MenuSlots`**; die Mixins beider Bauweisen führen nur dorthin (`AbstractContainerScreenMixin` in `src/main` bis 26.3, in `src/mc26.4` zusammen mit `SlotWidgetMixin`).
- **Eigene Bilder** nur über `gui/Pictures` (es gibt kein `DynamicTexture` mehr), **gehaltene Maustasten** über `util/Mouse`.
- **Tippen (schon ab 26.3):** Buchstaben kommen nur an, solange jemand sie anfordert, und das Spiel tut das nur für seine eigenen Textfelder. Für unsere macht es `util/Typing`: jedes
  Fenster von SkyGlass von selbst, ein eigenes Feld **in einem Menü** mit `Typing.field(...)` (`TypingTest` merkt, wenn es fehlt). Vor dem 8.12.2026 fehlte das ganz: In der 26.3-Ausgabe,
  auch in der 5.0 auf CurseForge, nahm vermutlich keines unserer Felder einen Buchstaben an.
- **Item-Texte:** 26.4 bricht sie bei 170 Pixeln um, wenn der Server es nicht verbietet; auf Hypixel bleiben sie, wie sie kommen (`TooltipMixin`).
- **Bild-Filter:** der Shader `core/screenquad` heißt `core/screentriangle`; die Datei `post_effect/visuals.json` liegt deshalb doppelt – Änderungen an den Durchgängen in beiden machen.
- **Die eingebauten Pakete** (`resourcepacks/*/pack.mcmeta`) müssen mit `max_format` die Version einschließen, sonst nimmt das Spiel sie ohne ein Wort aus der Liste.
- **Der Updater** nimmt die Jar der Version, für die er gebaut ist (`edition.properties`), und setzt keine ein, die in diesem Minecraft nicht startet.

**Die nächste Version anschließen** (so ging 26.4):

1. `targets` in `build.gradle`, ebenso in SkyAttribute und SkyForge; die Liste in `tools/build_all.sh` und die Schleifen in `build.yml`.
2. Einmal online: `gradlew gameClassPath -q -PnoPrivate -Pmc=<Version>`.
3. Übersetzen, bis nichts mehr klemmt: gleiche Änderung überall → `rules.txt`, einzelne Stelle → Marker, zu viel anders → eigene Datei.
4. `python -I tools/dev/mixin_check.py --strict <Fabric API> <Version> <Jar>` bis „0 FAILED“. Mit `--export=<Ordner>` liegen die geänderten Klassen des Spiels da: mit `javap` nachsehen,
   ob die Haken dort sitzen, wo sie sollen. **Ein Methodenname ohne Signatur trifft nur die erste gleichnamige Methode** – so lag bis 8.12.2026 Minecrafts graue Tafel unter jeder
   Glaskarte eines Menüs (`GuiGraphicsExtractorMixin`), zu sehen nur ohne Texturpaket.
5. `gradlew test --offline -PnoPrivate -Pmc=<Version>`: `packs/GameResourcesTest` findet fehlende Shader, Modelle und zu alte Paket-Angaben; `look/LookTest` malt alle Fenster und Karten mit
   den Klassen dieser Version (`build/look`) - mit denen der vorigen vergleichen.
6. SkyAttribute und SkyForge bauen (`gradlew build -Pmc=<Version> -PcloudUrl=…`), die Jars nach `libs/nested/mc<Version>/`.
7. Starten kann es nur der Besitzer.

### 26.3 (seit 5.0)

**Stand 4.12.2026: 26.3 baut (GitHub- und Store-Ausgabe, Tests grün); der Besitzer hat es am 4.12. abends gestartet und meldet: alles geht, nichts auffällig.** Was dafür gemacht ist:

- **`util/Mc` und `util/Pk`:** die eine Stelle für alles, was sich unterscheidet. Tasten: die Config hält die Nummern von 26.2
  (26.3 hat kein GLFW mehr, A ist 4 statt 65) - `Mc.key`/`Mc.saved`/`Mc.keyDown`/`Mc.keyName`. Maus: `Mc.button(e)` gibt immer
  0 links, 1 rechts, 2 Mitte (26.3: 1, 3, 2) - **nie `e.button()` direkt lesen**. Partikel-Paket: `Pk.x(p)` usw. (in 26.3 ein Record,
  ein Tempo je Achse). Links öffnen, Ziffern-Tasten, Maus freigeben, Interpolations-Ziel.
- **Laden alle Mixins wirklich, auch neben anderen Mods? (seit 8.12.2026):** `python -I tools/dev/mixin_check.py [--strict] [--export=<Ordner>] <mods-Ordner oder Jar> [Version] [weitere Jars]`
  lässt Fabrics Loader die Mods wie bei einem echten Start lesen und jede geänderte Klasse des Spiels laden – Minecraft selbst läuft dabei nicht (kein Fenster, keine Anmeldung). Das Spiel
  kommt aus dem eigenen Build, Prism braucht es nicht; die Fabric API muss bei den Jars sein. Findet Mixins, deren Stelle es nicht mehr gibt, und zwei Mods, die sich beißen; mit `--strict`
  auch die Stellen, die fehlen dürfen (`require = 0`). Vor jedem Hochladen einmal mit der Store-Jar neben SkyHanni und Skyblocker. Nicht auf Ordner mit fremden Clients loslassen: der
  `preLaunch`-Code der Mods läuft. Stand 8.12.: 26.2 neben allen sieben bekannten Mods ohne Fehler, 26.3 und 26.4 mit der Fabric API auch streng ohne Fehler.
- **Mixins:** `python -I tools/dev/mixin_audit.py <26.2-Jar> <26.3-Jar>` vergleicht ohne Spielstart jedes Ziel (Klasse, Methode,
  Deskriptor, Felder, und ob der Code der Zielmethode gleich ist). Ergebnis am 4.12.: 27 unverändert, 9 nur am Anfang/Ende einer
  geänderten Methode, 3 gelesen und in Ordnung, 8 angepasst oder für 26.3 herausgenommen. Das Werkzeug liest die Quellen, wie sie
  stehen (26.2) - bereits angepasste Stellen meldet es weiter.
- **Die Mixin-Liste von 26.3** entsteht aus der von 26.2 plus `src/mc26.3/mixins.txt` (`-Name` raus, `+Name` rein).
- **Bild-Filter in 26.3 (4.12.2026 portiert, vom Besitzer am selben Tag als funktionierend gemeldet):** derselbe `gui/VisualShader`, Haken mit Markern in
  `VisualGameRendererMixin`/`VisualPostPassMixin`. Der Shader liegt für 26.3 **doppelt**: `src/mc26.3/resources/.../post/visuals.fsh`
  (26.3 verlangt `#extension GL_ARB_separate_shader_objects` und `layout(location = 0)` an `in`/`out`) - Änderungen am Shader in
  beiden Dateien machen.
- **Hand in 26.3 (seit 4.12.2026 vollständig):** ruhige Hand in `FirstPersonHandsMixin`; Schwung, Platz und Größe in
  `FirstPersonRendererMixin` (um die Übergabe `ItemStackRenderState.submit` in `submitArmWithItem`). In 26.3 fehlt nichts mehr
  gegenüber 26.2 - außer der privaten Ausgabe (nur 26.2, Wort des Besitzers).
- **SkyAttribute und SkyForge sind seit 4.12. portiert**: in ihren Ordnern `gradlew build -Pmc=26.3`, die Jars nach
  `libs/nested/mc26.3/skyattribute.jar` und `skyforge.jar` (dort uncommittet, nie gestartet). Ohne diese Dateien baut SkyGlass 26.3
  ohne die beiden - mit den 26.2-Jars drin würde Fabric auf 26.3 nicht starten.
- **Der Updater** lädt `skyglass-<v>+mc<Version>-cheat.jar` aus dem Release und prüft sie gegen die Prüfsumme, die GitHub nennt; fehlt die Datei, lädt er nichts.
  `build.yml` baut alle Versionen und hängt jede Jar ans Release (26.2 und 26.3 seit v5.0, 26.4 seit 8.12.2026 eingetragen, noch nie gelaufen). SkyAttribute und SkyForge baut
  es nur für die Versionen, die ihr fest eingetragener Commit kennt. **Vor dem nächsten Release:** die 26.4-Änderungen in beiden Repos committen und pushen und hier die `ref:`-Zeilen
  nachziehen; sonst geht SkyGlass für 26.4 dort ohne die beiden hinaus.
- **`src/private` wird nie gelesen, also nicht angepasst:** seit 6.0 nur noch in 26.2-cheat.
- **Ungeprüft, weil nur im Spiel sichtbar:** ob alle Mixins wirklich greifen, ob Tasten und Maus stimmen, ob Hypixel über 26.3
  dieselben Partikel-Werte schickt (Diana-Löser, Geysire, Powder-Truhen), alles Gezeichnete.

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
- **Test-Bau mit unfertigen Teilen** (seit 24.12.2026): `gradlew build -Ppreview=map` schreibt `preview=map` in `edition.properties` der Jar, `Preview` liest es. Nur für
  seine Instanzen: `verifyStore` lehnt eine legit-Jar damit ab, `tools/build_all.sh` jede. Ein Teil verlässt die Vorschau, indem sein Schalter aus `Preview` verschwindet.
- **Aussehen prüfen, ohne das Spiel zu starten** (seit 6.12.2026): `gradlew.bat test --offline -PnoPrivate --tests "dev.skyglass.look.*"`. Der
  Test führt den echten Zeichencode der HUD-Karten, des Scoreboards, der Balken, der Einstellungen und der übrigen Fenster in beiden Themes
  aus und malt ihn mit Java statt mit der Grafikkarte (`look/Easel`); die Bilder liegen in `build/look/*.png` (1920×1200, GUI-Scale 2).
  Neue Oberfläche: in `look/LookTest` dazunehmen. Nicht zu sehen sind die Welt, 3D-Gegenstände, Unschärfe und alles, was Shader braucht.
  Wege: `look/WalkTest` lässt eine Figur die Wegnetze ablaufen (ohne Wände), auch mit Verlaufen und Warpen.
  Mit `-PlookFont=<ttf> -PlookSize=10` malt er die Spielschrift als Schrift aus einem Resource Pack. Seit 10.12.2026 für jede Version mit deren eigenen Klassen (`-Pmc=26.4`).

## AI Tools (SkyAttribute und SkyForge in der Jar, SkyGlass AI)

Seit 30.11.2026 (Wunsch des Besitzers): **eine Jar für die Spieler.** SkyAttribute und SkyForge bleiben eigene Mods mit eigenem Repo
(`Noxtryn/SkyAttribute`, `Noxtryn/SkyForge`, öffentlich), eigener Oberfläche, eigenen Bildern und eigener Config, stecken aber in der
SkyGlass-Jar (Fabric jar-in-jar, `META-INF/jars/`). Der Dienst dahinter: `Noxtryn/SkyGlass-Cloud` (privat, Ordner `../SkyGlass-Cloud`).

- **GitHub Actions** (`build.yml`) holt beide Repos an einem festen Commit (`ref:` dort), baut sie mit der Cloud-Adresse aus dem
  Geheimnis `CLOUD_URL` und legt sie in die Jar; der Schritt „Check the jar“ bricht ab, wenn eine fehlt. **Neue Version von SkyAttribute
  oder SkyForge:** dort committen und pushen, dann in `build.yml` den `ref:` auf den neuen Commit setzen.
- **Einmal (Besitzer):** das Geheimnis `CLOUD_URL` im Repo SkyGlass anlegen (`gh secret set CLOUD_URL -R Noxtryn/SkyGlass`). Ohne
  geht der Build durch, aber die KI hat keinen Online-Weg (Warnung im Build).
- **Lokal:** die fertigen Jars (mit `-PcloudUrl=…` gebaut) als `libs/nested/skyattribute.jar` und `libs/nested/skyforge.jar` ablegen
  (nicht im Repo), dann `gradlew.bat build -PcloudUrl=<Adresse aus SkyAttributes Jar>`.
- **Das Handbuch der KI** (wo welche Einstellung steht): jeder Testlauf schreibt den ganzen Katalog nach `build/catalog-tree.txt` (`settings/CatalogDumpTest`). Von beiden Ausgaben
  aufheben, dann `node tools/ai/manual.mjs <cheat> <legit>` → `skyglass-Cloud/src/knowledge/manual.js`; dort `npm test`, committen, ausrollen (nur mit seinem Ja). Nach jeder Version,
  die Einstellungen verschiebt. Bäume ohne `src/private` und ohne `-Ppreview` nehmen.

## Release-Checkliste
1. `gradle.properties` Version erhöhen.
2. `CHANGELOG.md`: aus `## Next` wird `## X.Y - Titel` (englisch, was neu ist, was man einstellen kann); darüber ein neues,
   leeres `## Next` erst, wenn es wieder etwas gibt. Die `README.md` ist nur die Startseite (Banner, Karten) und bekommt keine
   Versionsabschnitte; eine neue große Funktion bekommt dort höchstens eine Karte oder eine Zeile unter „Also inside“.
3. `docs/FEATURES-MAP.md` / `docs/ROADMAP.md` aktualisieren, wenn ein Bereich weiter ist.
4. Harness entfernen, `gradlew.bat clean build`, prüfen dass keine `DevHarness`-Klasse im Jar ist.
   **Seit 4.10 vor jedem Tag zusätzlich `gradlew.bat build -PnoPrivate -PcloudUrl=…`:** baut ohne `src/private`, genau wie GitHub.
   Schlägt das fehl, hängt öffentlicher Code an einem privaten Teil – dann nicht taggen (so ist am 3.12.2026 das erste 4.8 auf GitHub
   gescheitert). Lokale Builds des Besitzers (mit `src/private`) nehmen die Dienst-Adresse ohne `-PcloudUrl` aus
   `libs/nested/skyattribute.jar`.
   **Ein Tag wird nie verschoben und ein Release-Jar nie ersetzt** (3.12.2026: v4.8 und v4.9 wurden neu gebaut – wer das erste Jar
   schon hatte, bekommt das zweite nie, weil der Updater nur höhere Nummern lädt). Eine Korrektur ist immer die nächste Nummer.
5. Dem Nutzer kurz auf Deutsch: was neu ist, wo es eingestellt wird, was nur gebaut und nicht gestartet wurde. **Seit 27.11.2026
   keinen Dev-Client mehr starten** (Wunsch des Besitzers, er testet selbst) – der Harness oben ist nur noch Nachschlagewerk.
6. Git: Commit (Nachricht = Version + Kurzfassung), dann `git tag -a vX.Y.Z -m "SkyGlass X.Y.Z"` (annotiert – ein einfacher Tag
   geht mit `--follow-tags` nicht mit) und `git push --follow-tags`. GitHub Actions baut,
   prüft (kein Harness in `src` oder im Jar, Tag = `version=`) und legt das Release an: Notes = Abschnitt der Version aus `CHANGELOG.md`
   mit Warnung davor, sechs Jars (cheat und legit) angehängt. **Vorher** die 26.2-cheat-Jar auf `prebuilt-v<version>` legen (`docs/EDITIONS.md`). Tags mit `-` (z. B. `v2.0.0-rc.1`) werden Pre-Releases.

## README und ihre Bilder
Die `README.md` ist die Startseite auf GitHub (seit 11.12.2026 neu gegliedert): Banner, vier Knöpfe, die Hero-Animation, „Tour“ mit
fünf bewegten Szenen (1920×1080, animiertes WebP), Features als kurze Listen, Install, Fragen, „More by Freelocs“. Versionsabschnitte
stehen in `CHANGELOG.md`, die alte Anleitung in `docs/GUIDE.md`.
- **Bewegte Szenen** (bis 6.0 auch in der README, Webseite live über `site/scenes.js`): echte SkyGlass-Fenster aus dem
  Offline-Maler, über die Insel-Bilder aus `site/assets/media/`. Kein Spiel, kein Videoprogramm – nur Chrome und Node:
  1. Maler zweimal laufen lassen, über Schwarz und über Weiß (`--rerun`, sonst überspringt Gradle die zweite Runde):
     `LOOK_BACKDROP=black LOOK_OUT=<dir>/black gradlew test --tests "dev.skyglass.look.LookTest" --rerun`, dasselbe mit `white`.
  2. `node tools/media/media.mjs cut <dir> hud-glassy storage-glassy …` → `site/assets/scenes/` (Teile + `looks.js`).
  3. `node tools/media/media.mjs record <szene> <ordner>/<szene>.webp --fps 15`; ein Einzelbild zum Ansehen:
     `… still <szene> <sekunden> <out.png>`. Welche Szene welche Bilder zeigt, steht oben in `site/scenes.js` (`SCENES`).
- Bilder liegen in `docs/readme/` (`hud/`, `view/`, `icon/`, `btn/`, `mod/`) und kommen alle aus `tools/art/readme.html` (siehe „Bilder, README und Film“).
- Prompts für neue Hintergründe (ChatGPT): `docs/brand/README-PROMPTS.md`.
- Vorschau wie auf GitHub: `gh api -X POST markdown -F text=@README.md -f mode=markdown` gibt das HTML.

## SkyGlass Pack
Seit 6.7 zwei Fassungen: das **öffentliche** Paket `pack/SkyGlass Pack.zip` (nur eigene Bilder und Töne, gebaut von `sg_public.py` im Textur-Ordner des Besitzers) steckt in jeder Jar; `build.gradle` lässt nur Schichten von seiner Liste zu. Das **volle** Paket baut auf fremden Paketen auf, liegt nur beim Besitzer, kommt nur mit `-Ppack=<Ordner> -Ppreview=…` in seine eigenen Jars und wird nie hochgeladen. Bis 6.0 lud SkyGlass „Aetherion“ von einem
GitHub-Release; das ist weg. Icon des Pakets (sein Wunsch, 22.12.2026): das Logo `docs/brand/logo/skyglass-logo-4k.png`, auf 1024 px verkleinert als `pack.png`.

## Bilder, README und Film (`tools/art`, seit 22.12.2026)
Braucht nur Python, Firefox und ffmpeg. `ART_FILES=<Ordner mit sg-*.png>` sind Screenshots aus der Testwelt (mit dem Harness aus `tools/dev`).
- `render.py readme.html <Ordner>` zeichnet Banner, HUD-Bilder, Ansichten, Icons, Knöpfe und Mod-Kacheln (`?only=banner,hud`); danach als WebP nach `docs/readme/`.
- Film (seit 23.12.2026, 87 s, sein Wunsch: echte SkyBlock-Orte statt Testwelt): `ART_FILES=<Ordner mit sb/ und cut/> render.py "film.html?from=0&to=5202" <Ordner>`, dann
  `TRACK=<Track.mp3> film.sh <Ordner> <film.mp4>`. `sb/` = Bilder aus dem Hypixel SkyBlock Wiki (Liste und Urheber in `THIRD-PARTY-NOTICES.md`; **CC BY-NC-SA 3.0**: nennen, nicht verkaufen,
  der Film steht unter derselben Lizenz), `cut/` = Karten mit echter Durchsichtigkeit (`cut.py`: jede Karte einmal auf Schwarz, einmal auf Weiß aufgenommen). Probebilder:
  `film.html?list=1000,2000&sub=2`. Musik: sein Wunsch ist ein fertiger Remix aus dem Netz, nichts Selbstgemachtes. „Mozart - Lacrimosa (Hardstyle Remix)“ von
  Rave & Gains (SoundCloud, CC BY-NC-SA 3.0, liegt nicht im Repo), geschnitten von `music.py`, 155 BPM. Die Schnitte liegen auf den Takten (240/155 s).
  Der Film liegt in `site/assets/media/film.mp4`, die Vorschau in `docs/readme/film.webp`. Der Link in der README geht erst, wenn die Webseite veröffentlicht ist.
- `render.py vacuum.html <Ordner>` und `python3 tools/ghost_pack.py`: die Bilder des Ghost-Pakets.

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
