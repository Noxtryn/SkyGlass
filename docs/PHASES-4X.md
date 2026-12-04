# SkyGlass 4.x → 5.0: Phasen bis zum Ende (Plan, 3.12.2026)

Wunsch des Besitzers (3.12.2026, sinngemäß): AH- und Bazaar-Overlay hochwertiger und im eigenen Stil mit Inventar-Anzeige (ansehen,
was Skyblocker dort bietet); der Crimson-Isle-Reputation-Helper übernimmt die Daten des Spielers von selbst und bildet ein HUD; ein
Texturpaket mit GUI-Items und dem Ghost-Overlay; mehr Money Making Methods mit HUD und Animation; keine Bugs; am Ende eine Version auf
CurseForge und Modrinth **ohne ESP und ohne Auto-Tools**; die täglichen KI-Anfragen nach Rolle (5 bis 50, Friend und Owner
unbegrenzt); die KI viel besser: bedient die Mod, sucht online, denkt und zeigt Denken und Fortschritt, nutzt immer SkyCrypt, versteht
was gemeint ist, sucht Routen, ändert Einstellungen, bedient die Config-Oberfläche; der Sprachassistent meldet, wenn die Anfrage fertig
ist. „Plane wirklich gut, alles nacheinander, Phasen bis zum Ende, alles sauber.“

Grundlage: die Prüfung des ganzen Projekts vom 3.12.2026 (vier Teilprüfungen, Stand 4.9, 81.800 Zeilen). Ihre Funde sind unten in die
Phasen einsortiert; die volle Liste steht in der Sitzung vom 3.12.

## So läuft es

- **Eine Phase = ein Test-Build** mit der nächsten Nummer (4.10, 4.11 …) in beide Instanzen. Danach kurz auf Deutsch: was neu ist, was
  nicht im Spiel getestet ist – und die Frage **„Phase N+1?“**.
- **Kein Release von selbst.** Commit, Tag und Push erst auf sein Wort. **Ein Tag wird nie verschoben** (docs/WORKFLOW.md); vor jedem
  Tag der Build mit `-PnoPrivate`.
- Zu Beginn jeder Phase wird ihr Stand noch einmal im Code geprüft (die andere Sitzung arbeitet weiter) – was schon da ist, fällt raus.
- Jede Phase endet mit: Tests für die reine Logik, `CHANGELOG.md` unter `## Next`, Katalog-Eintrag je Einstellung genau einmal, Wert in
  `default-config.json`, ehrliche Liste „ungetestet auf Hypixel“.
- **Dump** = Menü-, Lore- oder Chat-Texte, deren genaue Form vom echten Server kommen muss (Strg+Shift+D im Menü, `/sg board dump`,
  Screenshot). Ohne Dump wird nicht geraten.

## Was gilt (und was sich am 3.12.2026 geändert hat)

Bleibt: eigener Code unter MIT; **von Skyblocker und SkyHanni wird nur gelesen, was sie bieten** (README, Doku, Optionsnamen), nie ihr
Quellcode; Daten nur aus MIT-Quellen mit Lizenztext; FPS zuerst; nichts Automatisches im Spiel; Ironman-tauglich; keine Dungeons; keine
Chatzeilen von SkyGlass für Infos; die Dienst-Adresse nie in einer Projektdatei; der Besitzer rollt den Dienst selbst aus.

Neu entschieden durch den Wunsch vom 3.12.:
- **HUDs, die er ausdrücklich bestellt, sind erlaubt** (Crimson-Reputation, Money Making). Sie bleiben billig (Karte als `ui/Widget`,
  höchstens ein paar Mal je Sekunde neu gebaut), zeigen sich nur an ihrem Ort und starten, wie er es in `default-config.json` will.
  Für Money Making gilt: **eine** Karte für die laufende Methode, nicht eine je Methode.
- **Modrinth und CurseForge kommen dazu** (bisher: nur GitHub) – mit einer eigenen Ausgabe ohne ESP und ohne Auto-Tools.
- **Die KI darf Einstellungen selbst ändern** (bisher: nur vorschlagen) – sichtbar, mit „Undo“, nie Soft-Cheats.

## Offene Entscheidungen (meine Annahme gilt, bis er etwas anderes sagt)

| # | Frage | Annahme |
|---|---|---|
| E1 | Kuudra-Reiter im Reputation-Helper (4.5) – Kuudra ist seit 28.11. gestrichen | kommt in Phase 3 raus |
| E2 | Dungeon-ESP und Truhen-Profit stehen in der Start-Config auf an | Start-Config: aus (Phase 4) |
| E3 | Start-Config hat `moments: true` und Effects „Voll“, die Regel sagt archiviert / Minimal | die Start-Config ist seine Config: bleibt, die Regel in CLAUDE.md wird angepasst (Phase 4) |
| E4 | Burrow-Marker sind auch bei gesperrten Soft-Cheats durch Wände sichtbar | gelten als Löser, bleiben; in der Store-Ausgabe nur in Sicht (Phase 15) |
| E5 | Private Auto-Tools sind im öffentlichen Verlauf sichtbar (Commit 6667adb) | Verlauf bleibt; Namen im Code neutral (Phase 1 ✔ Kommentar; Haken und Invoker brauchen eine Änderung in `src/private` – nur mit seinem Ok) |
| E6 | „Unbegrenzt“ für Friend/Owner | unbegrenzt, mit einer unsichtbaren Missbrauchs-Bremse (500 am Tag) |
| E7 | Modrinth verbietet Projekte, die „primarily or entirely“ aus KI-Ausgabe bestehen, und KI-Bilder auf der Projektseite (Regeln vom 13.8.2026, §6) | ehrlich kennzeichnen („Contains AI-generated content“), nur echte Screenshots; eine Ablehnung ist möglich – siehe Phase 15 |

## Die Phasen

| # | Phase | Inhalt | Braucht | Stand |
|---|---|---|---|---|
| 1 | **Sicher zuerst** | Config: unlesbare Datei wird aufbewahrt, letzte lesbare kommt zurück, Speichern in einem Schritt; Reset behält Spielerdaten · Updater: Pause nach Fehlschlag, alte Jars aufräumen, ein HTTP-Client · Ghost: Paketliste nicht mehr je Item und Frame, Suction nur bei Effects Voll und ohne Puff-Verlust · `-PnoPrivate` · `.gitignore` · Changelog-Reihenfolge · Regel „Tags nie verschieben“ | – | ✔ gebaut 3.12., im Spiel ungetestet |
| 2 | **AH und Bazaar neu** | siehe unten | Dumps der AH/BZ-Menüs | ✔ gebaut 4.12. (Test-Build 4.12), im Spiel ungetestet und **ohne Dumps gebaut**: Preis unter jedem Angebot, Vergleichs-Karte (auch für eigene Items und beim Auktion-Erstellen), Inventar in jedem Markt-Menü, Ja/Nein-Menüs als Dialog, Orders mit filled/outbid/undercut, Ring um die gewählte Kategorie, Zellen gebündelt, Suche übersteht Fenstergröße. Die Lore-Texte („Buy it now:“, „Filled: … 37%“, „Price per unit:“, „Currently Selected“, Namen „BUY …“/„SELL …“, „Confirm“/„Cancel“) sind angenommen – nach seinem Test anpassen. Nicht gebaut: eine eigene Anordnung der Slots (bleibt die des Servers) und die Skyblocker-Liste (Recherche wurde gestoppt) |
| 3 | **Crimson Isle: Reputation von selbst + HUD** | siehe unten | Dump: Tab-Liste und Quest-Board beider Fraktionen | ✔ gebaut 4.12. (Test-Build 4.13), im Spiel ungetestet, **ohne Dumps**: Fraktion aus dem Tab-Widget, Quest-Stand von selbst (Fetch aus Inventar+Sacks, Fishing aus Trophy-Fängen, Miniboss beim Boss-Tod in der Nähe, Rescue-Hinweis), HUD an (rev 18), Kuudra-Reiter raus, Handzähler raus. Nicht gebaut: Dojo-Quest von selbst abhaken, Fishing-Quests mit Seekreaturen zählen, Fenster auf `dev.skyglass.ui` (Phase 16) |
| 4 | **Regeln und Standardwerte** | Startwerte, tote Einstellungen, `!`-Antworten, Loot-Roll, Live-Player, Accessory-Panel auf Ironman, E1–E3 | – | ✔ gebaut 4.12. (Test-Build 4.14), im Spiel ungetestet. Test `SettingsRulesTest`: jeder Schlüssel der Start-Config ist ein Feld, keine Funktion steht doppelt. Nicht gemacht: Start-Config aus seiner heutigen Config neu erzeugt (rev bleibt 13, die Migrationen laufen wie bisher) |
| 5 | **FPS-Runde** | HUD abgesichert, Karten gecacht, Powder, ESP, Regex, Speichern | – | ✔ gebaut 4.12. (Test-Build 4.15), im Spiel ungetestet, nichts gemessen. Offen: Wardrobe-Layout je Frame, Mineshaft-Ständer-Scan, Tracker-Karten-Maps, Markt-/Crimson-Fenster auf ui |
| 6 | **Money Making I: Gerüst** | `mmm/Method`, `MoneyHud` (eine Karte), `MoneyCards` (Geld und Ziel), totes `MoneyCard` raus | – | ✔ gebaut 4.12. (Test-Build 4.16), im Spiel ungetestet. Jede Methode behält ihren Platz im HUD-Editor; der Dianas Geld-Kopf bleibt eigen (Gesamtbetrag über Sitzungen). Phase 7: je neue Methode eine `Method` + Zeile in `MoneyHud` |
| 7 | **Money Making II: neue Methoden** | siehe unten | je Methode ein Dump | ✔ gebaut 4.12. (Test-Build 4.17), im Spiel ungetestet: Zealots, Slayer-Profit, Gemstones, Farming, Fishing (`mmm/Grind`, aus dem Profit-Tracker gespeist), Powder-Truhen in den Rahmen geholt. Nicht gebaut: Special-Zealot-Eye-Zählung eigen, Trophy-Zeile bei Fishing, Crown-Zeile |
| 8 | **Texturpaket I: Technik** | siehe unten | – | ✔ gebaut 4.12. (Test-Build 4.20), im Spiel ungetestet: `packs/SkinSwap` (Modell-Tausch je ItemStack gemerkt, nur Menü-Items ohne SkyBlock-ID), `data/menu_skins.tsv`, Schalter unter Visuals > SkyGlass Pack, Ghost-Overlay als Schalter, Paket-Icon verkleinert. Offen: Paket auf eigenes Release auslagern (braucht sein Ok zum Hochladen), Herkunft der Ghost-Texturen (er muss sie nennen). Menü-Namen aus Spielwissen, gegen `config/skyglass/menus` prüfen |
| 9 | **Texturpaket II: GUI-Items** | siehe unten | Bilder aus ChatGPT (docs/brand/PACK-PROMPTS.md) | Grundtexturen ✔ (47 Icons + Füllscheibe, `tools/pack/`). Offen: ChatGPT-Fassungen einbauen (`tools/pack/import.mjs`), Namen gegen echte Menüs prüfen |
| 10 | **KI-Anfragen nach Rolle** | siehe unten | Dienst ausrollen | ✔ gebaut 4.12. (Test-Build 4.21), Dienst-Tests 109 grün, **Dienst noch nicht ausgerollt** (`npx wrangler deploy` durch ihn). Anmeldung als Kopfzeile: alter Dienst und alte Mod laufen weiter. SkyForge/SkyAttribute melden sich nicht an und zählen als Gäste (5 je Installation). Zahlen ändern ohne neue Mod: `node tools/admin.mjs roles "…"` |
| 11 | **KI I: denkt, sucht, zeigt den Weg** | siehe unten | Dienst ausrollen | ✔ gebaut 4.12. (Test-Build 4.23): Ereignis-Strom im Dienst (`src/stream.js`, 116 Tests), Schritte/Denken/Text live in der Mod (`ai/AiLive`), Stopp-Knopf, Schritte über der Antwort (nur diese Spielsitzung), Refusal-Fallback für den Chat. **Dienst noch nicht ausgerollt**, gegen die echte API ungetestet. Nicht geändert: Rundenzahl und Zeitgrenze |
| 12 | **KI II: kennt den Spieler** | siehe unten | Dienst ausrollen | ✔ gebaut 4.12. (Test-Build 4.24): Profil wird vor jeder Antwort gelesen (Cache 10 min), Rüstung/Ausrüstung/Werkzeuge/Accessories/Museum aus Hypixels API (`tools/nbt.js`, `tools/gear.js`), Hotbar im Kontext, 121 Dienst-Tests. SkyCrypt: seit 21.10.2026 öffentliche API nur mit eigenem Schlüssel und nur mit gecachten Spielern - nicht eingebaut, Antworten verlinken die Seite. Kein Networth-Wert (nur Münzen/Essence). Dienst noch nicht ausgerollt, gegen echte Profile ungetestet |
| 13 | **KI III: bedient die Mod** | siehe unten | Dienst ausrollen | ✔ gebaut 4.12. (Test-Build 4.25): Werkzeuge `mod_settings`, `mod_hud`, `mod_route`, `mod_open` (`ai/ModActions`, `settings/AiSettings`), Grenzen im Code (Soft-Cheats, KI-/Rollen-/Update-/Debug-Seiten, Zeilen an andere, Knöpfe, Tasten, Extra-Teile), Tests gegen den echten Katalog. Abweichung: Fenster öffnen erst per Knopf unter der Antwort. Dienst noch nicht ausgerollt, im Spiel ungetestet |
| 14 | **Glassy meldet sich** | siehe unten | – | ✔ gebaut 4.12. (Test-Build 4.26): `ai/AiNotify` nimmt die Antwort auch bei geschlossenem Fenster an; Schritt-Zeile am Pet, Ton, Hüpfen, erster Satz, Vorlesen mit „Fertig“; Öffnen per kurzem Tipp auf die Sprech-Taste, Klick aufs Pet im offenen Chat oder /sg ai. Ohne Pet: Ton und kurze Einblendung. Im Spiel ungetestet |
| 15 | **Ausgaben: GitHub und Store** | siehe unten | Regeln von CurseForge lesen | ✔ gebaut 4.12. (Test-Build 4.27): `gradlew build -Pstore` (docs/STORE.md), `src/store` + Marken `// #full` statt `src/soft`; reine ESP-Klassen, Glows und Updater sind in der Store-Jar leer, nichts wird je durch Wände gezeichnet, Frage zu Online-Funktionen beim ersten Start, Prüfung der Jar im Build und in GitHub Actions. Offen: echte Screenshots, Einreichung durch ihn; Modrinth wird die Mod nach §6.2 wahrscheinlich nicht annehmen. Nichts im Spiel getestet |
| 16 | **Aufräumen im Code** | große Klassen teilen (`Catalog` je Bereich, `Diana` in Stats/Löser/Marken/Karte, `DashboardScreen`, `SetsOverlay`, `CommissionGuide`, `Tracker`) · doppelte Logik an einen Ort (Zahlenformat, Spalten-Scan, Gem-Farben) · neue Oberflächen auf `dev.skyglass.ui` (Bestiary-Auswahl, Crimson-Screen, Markt-Suche) · fehlende Tests (Chat, Kalender, Parser) | – | ✔ teilweise, 4.12. (Test-Build 4.28): `Catalog` in 8 Dateien (Inhalt nachweislich identisch), `Diana` → `DianaCard`/`DianaSolver`, `CommissionGuide` → `CommissionSearch`, `Tracker` → `TrackerCard`; 17 tote Methoden und tote Felder raus; `util/Num`, Gem-Farben in `GemColors`; Tests für Scoreboard-Parser, Kalender, Chat-Filter. **Offen:** `DashboardScreen`, `SetsOverlay` teilen und Bestiary-Auswahl/Crimson-Screen/Markt-Suche auf `dev.skyglass.ui` (sichtbare Umbauten - erst mit Test im Spiel). Im Spiel ungetestet |
| 17 | **Doku und Außenbild** | `HANDOFF.md` und `ARCHITECTURE.md` neu · `PRIVACY.md` (Mojang-Namenssuche, Wegpunkt-Katalog, Diana-Profile, SkyCrypt/Hypixel-Profil, Rollen-Credits) · README: Karten Diana, Connected, Märkte, Crimson; „all MIT“ richtigstellen · Webseite auf Stand (4.x-Funktionen, Version) · Lizenz/Herkunft für das Paket · Jar kleiner (Paket-Icon 1,8 MB, doppelte Texturen) · Loom auf feste Version | – | ✔ teilweise, 4.12. (keine Jar-Änderung): Webseite für 5.0 neu (lokal, nicht gepusht), `PRIVACY.md` vollständig (Namenssuche, Party-Zeilen, Wegpunkt-Katalog, Wiki-Taste, Preisquellen, Store-Ausgabe), `ARCHITECTURE.md` und `HANDOFF.md` neu (alter Verlauf in `HANDOFF-ARCHIVE.md`), README: Märkte, Icons, Money Making, Crimson, zwei Ausgaben, Lizenz richtiggestellt. **Offen:** README-Karten als Bilder, Herkunft der Ghost-Texturen, Jar kleiner, Loom auf feste Version |
| 18 | **Schlussprüfung und 5.0** | ganzer Scan wie am 3.12. noch einmal · alle „ungetestet“-Listen mit ihm durchgehen · Release 5.0 auf GitHub · Store-Ausgabe auf Modrinth und CurseForge | sein Wort | offen |

**Nachprüfung der Phasen 2–7 (4.12., Test-Build 4.18):** Markt-Preise für Pets/Bücher/Runen/Tränke unter ihren Preisschlüsseln, Dialog-Höhe, Such-Tasten nach Fensteränderung, Crimson-HUD zeigt die eigene Fraktion, Erz-Umrisse einmal je Tick, Geld-Karten sagen alles, was die ersetzten Karten sagten (Gemstones wurde zur Mining-Karte), Slayer-Kosten nur der eigenen Sitzung. Nichts davon im Spiel getestet.

**Gegen echte Daten geprüft (4.12., Test-Build 4.19):** sein gespeichertes Town Board vom 3.12. zeigte über zwei Zeilen umbrochene Quest-Texte (Fetch erkannte das Item nicht) – behoben, als Test hinterlegt. Farbcodes in Zeilen werden entfernt. AH-/Bazaar-Menütexte gibt es noch nirgends: sein Build legt sie jetzt selbst in `config/skyglass/menus` ab (`debug/MenuSamples`) – **beim nächsten Mal zuerst diesen Ordner in beiden Instanzen lesen** und Phase 2/3 daran fertig machen.

**Wunsch 4.12.:** jede Phase in Ruhe, sauber, gegen echte Daten; lieber eine Phase pro Runde gründlich.

### Phase 2 – AH und Bazaar neu

Stand 4.8/4.9: `overlay/MarketOverlay` (194 Zeilen) malt die Menüs neu, `gui/SignHelper` ist die Suche. Aus der Prüfung: 54 Zellen ohne
Bündelung, Regex je Frame, alte `Glass.button`, feste Farben, die Suche stirbt vermutlich beim Ändern der Fenstergröße.

1. **Ansehen, was Skyblocker bietet** – nur README, Doku-Seite, Changelog und die Optionsnamen (`en_us.json`), kein Quellcode.
   Liste nach `docs/DATA-FEATURES.md`, dann entscheiden, was davon zu SkyGlass passt.
2. **Ein Markt-Fenster im Glas-Stil** (`overlay/market/`, über `Glass`/`GlassKit`, Farben aus `Theme`): links die Kategorien, in der
   Mitte die Angebote als große Zellen mit Preis darunter, rechts das gewählte Item (Preis gegen niedrigstes BIN / Bazaar / NPC, auf
   Ironman nur NPC und Rezept), oben Suche, Sortierung, Filter. Klicks gehen wie bisher an den echten Slot – nichts wird von selbst
   geklickt.
3. **Inventar-Anzeige:** das eigene Inventar als Glas-Raster unter dem Markt, mit Wert je Stapel; beim Verkaufen (Auktion erstellen,
   Sell Offer, Instant Sell) wählt man dort.
4. **Alle Markt-Menüs, nicht nur die Liste:** Angebot ansehen, Kauf bestätigen, eigene Auktionen und Gebote, Auktion erstellen
   (Preis-Vorschlag, Dauer), Bazaar-Produkt (Kauf-/Verkaufsorder, Menge), Orders verwalten (gefüllt / überboten markiert).
5. **Suche:** Vorschläge aus der Itemliste mit Tippfehler-Suche, Verlauf, je Markt getrennt, übersteht Fenstergröße und GUI-Scale.
6. **Sauber:** Zellen in einem `Glass.begin()/end()`, Texte je Menü-Stand (`stateId`) einmal gebaut, Tests für Titel-Erkennung und
   Slot-Zuordnung. Die Store-Ausgabe bekommt es unverändert (kein Cheat).

Braucht Dumps: AH-Hauptmenü, Browser, ein BIN und eine Auktion, „Confirm Purchase“, „Manage Auctions“, „Create Auction“, Bazaar-
Kategorie, Produktseite, Order anlegen, „Manage Orders“.

### Phase 3 – Crimson Isle: Reputation von selbst + HUD

Stand 4.5/4.6: `board/CrimsonReputation` (+Screen, 715 Zeilen), liest Quest-Poster, Rest wird im Fenster abgehakt; HUD aus.

1. **Daten von selbst:** Fraktion und Reputation aus der Tab-Liste, Rang daraus berechnet; die Quests des Tages aus dem Quest-Board
   (einmal öffnen genügt) und ihr Stand aus dem Chat („Quest complete“, Abgabe); Fetch-Items aus Inventar und Sacks
   (`planner/Stock`); Miniboss-Kills und Dojo-Bestwerte aus Chat und Menü. Nichts mehr von Hand – das Fenster zeigt nur noch.
2. **Das HUD** (seine Bestellung): Fraktion · Reputation · nächster Rang mit Balken · heute x/5 Quests · die offenen Quests mit Ziel
   und „hast du / fehlt“. Nur auf der Crimson Isle, als `ui/Widget`, neu gebaut bei Änderung (nicht je Frame).
3. Kuudra-Reiter raus (E1). Rescue-Wegpunkte und der Knopf „fehlende Items aus dem Sack“ bleiben.
4. Fenster auf `dev.skyglass.ui` (keine Vanilla-Knöpfe), Texte je Sekunde statt je Frame.

### Phase 7 – Money Making II: neue Methoden

Jede Methode sitzt hinter `mmm/Method` und zeigt sich auf der einen Karte, nur an ihrem Ort. Vorschlag (Ironman: Wert = NPC, sonst
Bazaar/BIN wie eingestellt) – er wählt, was gebaut wird:

| Methode | Zählt | Quelle |
|---|---|---|
| Zealots (End) | Summoning Eyes, Zealots seit dem letzten Eye, Special Zealot als Titel | Chat, Kill-Zähler |
| Slayer-Profit | Coins und Drops je Stunde und je Boss, Kosten abgezogen | `combat/SlayerHelper` + `track/Tracker` |
| Gemstones (Hollows, Glacite) | Gems nach Stufe, Pristine-Procs, Coins/h | Sack-Zeilen im Chat |
| Powder-Truhen | Puder und Gems je Stunde | `mining/PowderLoot` (4.5) |
| Farming (Garden) | Ernte/h, Coins/h NPC, Pest-Drops | Sack-Zeilen, Tab |
| Fishing | Seekreaturen-Drops, Trophy Fish, Coins/h je Ort | `fishing/SeaCreatures` |
| Crown of Avarice | schon da (4.7) – zieht als Zeile auf die Karte um | `hud/CrownAvariceHud` |

### Phasen 8 und 9 – das Texturpaket

Stand: `resourcepacks/ghost_area` (2,6 MB, 187 Dateien) liegt als eingebautes Paket in der Jar; der Vacuum-Gauntlet wird über
`GhostVacuumItemModelMixin` je Item getauscht. Aetherion (sein großes Paket) wird von einem eigenen Release geladen (`packs/Aetherion`).

- **Phase 8 – Technik:** ein Paket **„SkyGlass Pack“** mit Modulen (GUI-Items, Ghost-Overlay), jedes mit einem Schalter unter
  Settings › Personal. Eine Stelle `packs/SkinSwap`: tauscht das Modell eines Items nach SkyBlock-ID oder (für Menü-Items) nach Menü +
  Name – Ergebnis je ItemStack gemerkt, null Arbeit je Frame für alles andere. Das Ghost-Overlay zieht dorthin um; die toten Schalter
  `ghostAreaPack` / `ghostVacuumGauntlet` werden echte Modul-Schalter. Das Paket kommt **aus der Jar heraus** und wird wie Aetherion
  geladen (eigenes Release `skyglasspack-<version>`, nie „latest“, mit SHA-256) – die Jar wird wieder kleiner. Dazu `NOTICE` mit
  Herkunft jeder Textur.
- **Phase 9 – GUI-Items:** die Dinge, die in jedem Menü stehen, im Glas-Stil: Füll-Scheiben, „Close“, „Go Back“, Pfeile, Sortieren,
  Suchen, die Icons des SkyBlock-Menüs (Skills, Collections, Recipe Book, Storage, Wardrobe, Bank …) – rund 40 Stück, 64×64. Ich
  zeichne sie als Vektor im Stil der App-Icons (`tools/icons/`), oder er liefert Bilder über `brand-incoming/`. Braucht Dumps der
  Menüs für die genauen Namen.

### Phase 10 – KI-Anfragen nach Rolle

Stand: der Dienst zählt je Installation (`chatPerInstall`, Standard 20) und kennt die Rolle bei einer Frage nicht.

| Rolle | Anfragen am Tag |
|---|---|
| ohne Anmeldung / New | 5 |
| Member | 10 |
| Regular | 15 |
| Veteran | 20 |
| Elite | 30 |
| Legend | 40 |
| Mythic | 50 |
| Friend, Owner | unbegrenzt (E6) |

- Dienst: `/v1/chat` nimmt das Rollen-Token der Mod, liest die Rolle aus `Users` und zählt je Konto statt je Installation; ohne Token
  gilt 5. Die Stufen stehen in der Dienst-Config (änderbar ohne neue Mod). `/v1/status` gibt „x von y heute“ und die nächste Stufe.
- Mod: die Zahl im KI-Fenster („12 of 30 today · Legend: 40“), auf der Rollen-Seite eine Zeile „AI questions a day“.
- Tests im Dienst (jede Rolle, Tageswechsel, Rückgabe bei Fehler). Datenschutz-Text: die Frage ist jetzt mit dem Konto verbunden.

### Phase 11 – KI I: denkt, sucht, zeigt den Weg

Stand: eine Frage = ein POST, die Mod wartet bis zu 190 s auf die ganze Antwort (Sonnet 5.5, bis 8 Runden, Websuche und Seiten lesen
sind da).

- **Antwort als Strom:** der Dienst reicht Claudes Stream als Ereignisse durch; die Mod zeigt, was gerade geschieht – „Thinking …“
  mit der **Zusammenfassung des Denkens** (aufklappbar), „Searching: …“, „Reading hypixelskyblock.minecraft.wiki“, „Looking at your
  profile“, „Asking SkyForge“ – und schreibt den Text mit, während er entsteht.
- **Schritte bleiben stehen:** über der Antwort eine kleine Liste der Schritte mit Dauer; Quellen wie bisher.
- **Gründlicher:** Mühe und Modell in der Dienst-Config; mehr Runden für schwere Fragen, Abbruch-Knopf in der Mod.
- Vor dem Bau: aktuelle API-Doku lesen (Streaming, Denk-Zusammenfassung, Werkzeuge im Stream). Alte Mods bekommen weiter die Antwort
  am Stück.

### Phase 12 – KI II: kennt den Spieler

- **Profil immer zuerst:** bei jeder Frage, die den Spieler betrifft, liest der Dienst sein Profil, bevor er antwortet.
  **Zu SkyCrypt ehrlich:** am 30.11.2026 hat SkyCrypt automatische Abrufe mit 403 abgelehnt. Phase 12 beginnt damit, das noch einmal
  zu prüfen und nach einer erlaubten Schnittstelle zu fragen. Geht es, wird SkyCrypt die erste Quelle; geht es nicht, liefert Hypixels
  eigene API (Schlüssel als Geheimnis, schon gebaut) dieselben Daten, und die Antwort verlinkt die SkyCrypt-Seite des Spielers.
  **Geprüft 4.12.2026:** `robots.txt` verbietet Programmen `/api/`, die Regel-Seiten lehnen automatische Abrufe mit 403 ab. SkyCrypt
  hat seit 21.10.2026 öffentliche API-Schlüssel (Header `x-api-key`; ohne besonderes Recht nur gecachte Spieler, sonst 404). Beantragen
  kann ihn nur der Besitzer. Hypixel bleibt die erste Quelle (frischer); SkyCrypt käme höchstens als Zusatz (Networth) dazu.
- **Mehr aus dem Profil:** Networth-Teile, Ausrüstung, Pets, Accessories mit Accessory Power, Sammlungen, Museum – als kompakte
  Zusammenfassung im Zwischenspeicher je Spieler (10 Minuten).
- **Versteht, was gemeint ist:** die letzten Fragen und der Ort im Spiel gehen mit; „das“, „dort“, „mein Drill“ werden aus Kontext und
  Profil aufgelöst; bei echter Mehrdeutigkeit fragt sie einmal kurz nach statt zu raten.

### Phase 13 – KI III: bedient die Mod

Neue Werkzeuge in der Mod (`ai/ClientTools`), die KI ruft sie, die Mod führt sie aus und zeigt jede Handlung als Zeile mit **Undo**:

| Werkzeug | Was es tut |
|---|---|
| `settings_find` | sucht Einstellungen im Katalog (Titel, Schlagworte) und gibt Seite, Wert und Art zurück |
| `settings_set` | setzt einen Schalter, eine Auswahl, einen Regler – sofort, mit „Undo“; mehrere auf einmal als ein Schritt |
| `settings_open` | öffnet die Einstellungen-App auf einer Seite und hebt die Zeile hervor |
| `hud_layout` | Karte an/aus, Größe, Ecke (über `hud/HudLayout`) |
| `routes_find` / `route_start` | sucht im Wegpunkt-Katalog und in den Insel-Graphen, startet die Route oder den Weg (`nav/Navigator`) |
| `open` | öffnet ein Fenster von SkyGlass (Planner, Sets, Diana-Profil, AI Tools) |

Grenzen, fest im Code: nie Soft-Cheats entsperren oder ESP schalten, nie den Streamer-Modus, nie Profile löschen, nie die eigene
Einwilligung oder die Rollen-Anmeldung ändern, nie Spielbefehle (das bleibt Glassys feste Liste auf eigenes Wort), nichts im Spiel
klicken. Test: jedes Werkzeug gegen den echten Katalog.

### Phase 14 – Glassy meldet sich

- Läuft eine Frage länger, darf man das Fenster schließen: Glassy zeigt dabei den laufenden Schritt als kleine Zeile.
- **Fertig:** ein Ton, Glassy hüpft, die Blase zeigt den ersten Satz; die Sprech-Taste oder ein Klick öffnet die ganze Antwort. Mit
  „Read answers aloud“ sagt Glassy zuerst „Done“ und liest dann vor. Kein Titel in der Bildmitte, keine Chatzeile.
- Schalter „Tell me when an answer is ready“ (an), Lautstärke über den vorhandenen Regler.

### Phase 15 – Ausgaben: GitHub und Store

Modrinths Regeln (gelesen 3.12.2026, Stand 13.8.2026): keine Cheats – ausdrücklich „X-ray or the ability to see through opaque
blocks“ ohne Zustimmung des Servers, und ein Projekt darf so etwas weder **enthalten** noch nachladen; Daten an fremde Server nur mit
klarer Offenlegung; KI-Inhalte müssen gekennzeichnet sein (E7). CurseForges Regeln werden zu Beginn der Phase gelesen.

- **Drei Ausgaben aus einem Code:** `store` (Modrinth, CurseForge), `full` (GitHub, wie heute), dazu sein eigener Build mit
  `src/private`. ESP zieht in einen eigenen Quell-Ordner `src/soft` um (Erz-, Mob-, Block-, Dungeon-, Hunting-, Ghost-ESP, Glows
  durch Wände, der Entsperr-Klick, die Katalog-Seiten mit `.soft()`); der gemeinsame Code spricht sie nur über `world/Soft` an. Die
  Store-Ausgabe wird ohne `src/soft` gebaut – die Klassen sind nicht in der Jar, gesperrt-und-versteckt genügt nicht.
- **In der Store-Ausgabe außerdem:** kein Selbst-Updater (das machen die Plattformen), Rollen/Chat/KI erst nach einer klaren Frage
  beim ersten Start, Burrow- und Wegpunkt-Marken nur in Sicht (E4), keine Verweise auf ESP in Texten.
- **Prüfung im Build:** ein Schritt, der die Store-Jar nach ESP-Klassen und nach `src/private` durchsucht und sonst abbricht.
- **Projektseiten:** Beschreibung auf Englisch, was die Mod sendet (KI, Rollen, Updater), nur echte Screenshots aus dem Spiel
  (die macht er), Lizenz MIT, Quellcode-Link, Kennzeichnung „Contains AI-generated content“.
- **Ehrlich zu E7:** der Code dieser Mod ist zum großen Teil mit KI geschrieben. Modrinth kann sie deshalb ablehnen. Das wird nicht
  verschwiegen und nicht umgangen; lehnt Modrinth ab, bleibt CurseForge (dessen Regeln dann geprüft sind) und GitHub.

## Was aus der Prüfung vom 3.12. wo liegt

| Fund | Phase |
|---|---|
| Config kann verloren gehen, Reset löscht Spielerdaten, Updater-Schleife, alte Jars | 1 ✔ |
| Paketliste je Item und Frame; Suction-Fehler; Changelog; `.gitignore`; Build ohne private Teile | 1 ✔ |
| v4.8/v4.9 neu getaggt – wer das erste 4.9 hat, behält es | löst sich mit dem nächsten Release (4.10 > 4.9) |
| Markt: keine Bündelung, Regex je Frame, Suche bei Fenstergröße | 2 |
| Crimson: Kuudra-Reiter, Karte je Frame gebaut, Vanilla-Knöpfe | 3 |
| Standardwerte aus drei Quellen, tote/doppelte Einstellungen, `!`-Antworten überall | 4 |
| Per-Frame-Arbeit, `HudMixin` ohne Schutz, ESP-Reste, Regex je Aufruf | 5 |
| Accessory-Panel nur nach BIN (Ironman fehlt) | 4 |
| Große Klassen, doppelte Logik, toter Code, fehlende Tests | 6, 16 |
| Jar 13 MB, Paket ohne Herkunftsnachweis | 8, 17 |
| Doku, README, Webseite, Privacy veraltet | 17 |
