# SkyGlass 2 – Redesign „Außen einfach, innen viel wert“

Auftrag des Besitzers (26.11.2026): die ganze Mod von vorne bis hinten überarbeiten, „wie Apple“ – im Design **und** in der
Funktion. Alle Features bleiben. Neues Einstellungs-GUI, neue Widgets, Titel, HUDs, Overlays, Scoreboard, Tab-Liste. Sauber
geplant, sauber geschrieben, schneller und besser als andere Mods, einfach zu benutzen.

Dieses Dokument ist der Plan bis 2.0. Jede Phase ist ein eigenes Release (Version, README, Build, ehrlicher Test-Hinweis).
Neue Arbeit am Redesign hält sich an die Regeln hier; Abweichungen hier eintragen.

> **7.12.2026 - HUD-Karten wie das Scoreboard (Wunsch des Besitzers):** Kopf 18 px in der Farbe der Karte (Verlauf, Linie darunter), große Zahl 2×, Bänder 13 px
> (Balken links, Verlauf, Symbol, Name in Großbuchstaben 0,85×), Zeilen 11 px, mit Bild 13 px, mit Balken 17 px; Symbol-Spalte 11 px, mit Bildern 15 px, alle Namen in einer
> Spalte. Farben: Symbol = Farbe des Werts (ist der fast weiß: die des Bands), Name hellgrau mit 20 % davon, Hinweise `Bands.DIM`. Maße und Regeln stehen in `ui/Bands`,
> gezeichnet wird in `ui/BandFace`. Ältere Maße für Karten in diesem Dokument gelten nicht mehr.

## 1. Leitbild

- **Außen einfach:** Wenige sichtbare Schalter, gute Standardwerte, alles erklärt sich selbst. Haupt-Schalter zuerst; was davon
  abhängt, erscheint erst, wenn der Haupt-Schalter an ist. Seltene Feineinstellungen liegen eine Ebene tiefer („›“).
- **Innen viel wert:** Jede Zahl wird gerechnet, gecacht und schnell gezeichnet. SkyGlass zeigt von selbst, was gerade zählt
  (Kontext statt Konfiguration). Features schlafen außerhalb ihres Kontexts.
- **Ein System:** Ein Design-System (Farben, Schrift, Abstände, Bausteine, Bewegung) für alles. Kein Feature zeichnet eigene
  Farben, Radien oder Schalter.
- **Ruhig:** Inhalt zuerst, Oberfläche tritt zurück. Bewegung kurz und weich (Federn), nie verspielt. Effects-Stufe gilt immer.
- **Ehrlich:** Eigene Symbole und eigener Code – keine Apple-Grafiken, -Schriften oder -Namen in der Mod. „Wie Apple“ heißt:
  Klarheit, Zurückhaltung, Tiefe, Konsistenz.

## 2. Design-System (`dev.skyglass.ui`)

### Raster und Maße (GUI-Pixel)
- Abstände 4 / 8 / 12 / 16 / 24. Zeilenhöhe 22. Radien seit 6.12.2026: Fenster 10, Gruppe 7, Bedienelemente 5 (Classic: Fenster 8, HUD eckig).
- Fenster der Einstellungen: max. 720 × 460, mittig; Seitenleiste 26 % (120–170 px).

### Schrift
Minecraft-Schrift, nur ganzzahlige Skalen (bei GUI-Scale 2 pixelgenau):
- **Large Title** 2× (Seitentitel), **Headline** 1× hell, **Body** 1× weiß, **Secondary** 1× grau (Erklärungen, Werte),
  **Tertiary** 1× dunkelgrau (Platzhalter, Fußnoten). Gruppen-Überschriften in Großbuchstaben, Secondary.
- Hierarchie über Farbe und Größe, nicht über viele Schriftgrößen. Kein 0,7×-Text mehr in neuen Oberflächen.
- Seit 6.12.2026 die glatte Schrift „Russo One“ (SIL OFL 1.1, lag schon in seinem Paket), abschaltbar: in allen Fenstern und auf dem HUD von
  Glassy; das HUD von Classic bleibt bei der Spielschrift, dort nur ganze Bildschirmpixel (`Glass.textScaled`).

### Farben (dunkel)
- Text: Label `#FFFFFF`, Secondary `#9D9DA6`, Tertiary `#64646C`. Trennlinie: Weiß 9 %.
- Flächen: Fenster = Theme-Tönung (dicht), Gruppe = Weiß 7 % darauf, Hover = Weiß 5 %, Auswahl = Akzent.
- Systemfarben für Symbole und Status: Blau `0A84FF`, Grün `30D158`, Orange `FF9F0A`, Rot `FF453A`, Gelb `FFD60A`,
  Pink `FF375F`, Lila `BF5AF2`, Indigo `5E5CE6`, Türkis `40C8E0`, Cyan `64D2FF`, Mint `63E6E2`, Braun `AC8E68`, Grau `8E8E93`.
- **Akzent** = Nutzerfarbe (`cfg.accent`): Schalter an, Auswahl, Slider, Links.
- Themes (seit 6.12.2026, sein Wunsch: zwei, sehr professionell und in jeder Art verschieden): **Glassy** (Standard; Rauchglas wie ein
  Messgerät: Licht von links oben, 1-Pixel-Kanten, weiße Titel über einer Linie, die in eine Skala ausläuft, Balken aus Zellen) und **Classic**
  (HUD schlicht wie SkyHanni/Skyblocker: Spielschrift mit Schatten, „Name: Wert“, Farben statt Formen, ohne Hintergrund oder mit flachem;
  Hotbar, Truhen, Tooltips und Bossleisten bleiben Minecrafts). Die Fenster von Classic waren einen Abend lang dunkle Kästen mit
  Minecraft-Knöpfen; er fand sie „sehr alt“. Seitdem **flach und matt**: jede Fläche eine Stufe heller als die darunter (`Theme.F_FIELD` <
  `F_SIDE` < `F_GROUND` < `F_CARD` < `F_HOT` < `F_CTRL`), Linien 1 Bildschirmpixel, ein weicher Schatten nur unter dem Fenster, Farbe nur als
  Akzent, Schrift ohne Schatten; Einstellungen mit festem Kopf (`SettingsScreen.flatHead`) und einfarbigen Symbolen (`App.glyph`).
  SkySupra und Cupertino sind seit 2.1 raus, Solid, Minimal, Bare, Block seit 1.48.
  Flächen kommen über `Theme`/`Glass`, Bedienelemente über `ui/Controls`: jeder Baustein kann beide, die Maße sind gleich.

### Licht (`ui/Lux`, seit 25.12.2026: Tooltips, Storage, Wardrobe, Equipment, Loadouts; seit 26.12.2026 auf jeder Karte und jedem Fenster)
Sein Wunsch: modern und „euphorisch“ wie die großen Spiele-Seiten im Netz, aber glasig, übersichtlich und einfach. Übernommen ist nur die Bildsprache, nichts
ist kopiert, und Glücksspiel kommt nicht vor. Am 26.12. dazu: „minimaler, aber immer noch behalten, und auf alle HUDs“, als Schalter eine fließende Bewegung.
- **Eine Karte, ein Schein:** `Lux.air` legt ein weiches Licht in die linke obere Ecke und eine Linie von einem Bildschirmpixel an die Kante, in der Farbe der Karte
  (`GlassKit.pane(…, rgb)`, sonst der Akzent). Mehr Scheine, dicke Ränder und Höfe um Schilder und Knöpfe gibt es nicht mehr. Wer eine neue Karte baut, nimmt `GlassKit.pane`.
- **Licht hinter Schrift ist kräftig gefärbt, aber für alle Farben gleich hell** (`Lux.glow`, `Lux.even`): Gold wird sonst zu grauem Staub, Gelb und Grün überstrahlen die
  Schrift. Weiß behält überall mindestens 7 : 1 (`LuxTest#whiteStaysReadableOnIt`).
- **Fließendes Licht** (`Appearance > Look > Flowing light`, `cfg.flowingLight`, Standard **aus**, bei ihm an): `Lux.flow`, drei weiche Farbflecken wandern langsam hinter
  der Schrift. Nur mit `Fx.light()`, nie in Classic. Kosten: 100 bis 270 kleine Vierecke je Karte, 30-mal in der Sekunde neu gerechnet, dazwischen nur gezeigt
  (`Lux.STREAMS`, höchstens 64). Neue Flächen bekommen es über `Lux.air` von selbst; eigene Bewegung daneben bauen wir nicht.
- **Fast schwarzer Grund, und nur was zählt leuchtet:** das Item in seiner Rarity, das getragene Set grün, die offene Seite und Treffer der Suche im Akzent.
  Ein ruhiges Fenster hat genau einen Schein, die Titelecke. Leuchtet alles, leuchtet nichts.
- Jede Farbe läuft in ihre Nachbarin auf dem Farbkreis (`Lux.second`): so sieht sie nach Licht aus statt nach Anstrich.
- Schein und Kanten sind Geometrie im offenen Batch, kein Bild. Darum sind sie auch mit Effects **Minimal** da. Beweglich ist ohne den Schalter nur: Karte unter der
  Maus hebt sich, ein Licht läuft beim Öffnen einmal über den Titel (`Fx.light()` und „Moments in menus“).
- Was sich nicht bewegt, wird mit `Glass.kept` einmal gebaut. Der Schlüssel nennt alles, wovon die Form abhängt, auch `Glass.hp()`.
- **Weniger Teile:** keine Leiste unten, keine Meldungen im Bild, keine Knöpfe für etwas, das Esc, Mausrad oder ein Klick auf die Karte schon tun. Leere Fächer sind ein
  Hauch, nie eine leere Karte mit Rahmen.
- **Classic** bekommt davon nichts: flach, matt, Farbe nur als Akzent.
- **Fenster anderer Mods** (RRV, SkyRecipes; `gui/RecipeGlass`, seit 26.12.2026, sein Wunsch: „dark glassy rounded“): dieselbe Karte, aber mindestens 80 % dicht, weil dort lange Texte
  stehen; Fächer rund und dunkel mit feiner Kante, Pfeile und Zeichen hell, das gewählte Fach im Akzent. Nichts rückt, kein Knopf ändert, was er tut. Farben ihrer Schrift
  behalten den Ton und werden nur so hell, dass man sie auf dunklem Glas liest (`RecipeGlass.words`).

### Materialien
- Menüs: Theme-Fläche (bei Glassy dicht und weich), optional Unschärfe dahinter (`cfg.blur`).
- HUD: nie Unschärfe (FPS) – nur Tönung.

### Bewegung
- `ui/Spring`: kritisch gedämpfte Feder, zeitbasiert (gleich bei 30 und 240 FPS). Schalter-Knopf, Segment-Auswahl,
  Seitenwechsel (16 px Gleiten + Einblenden), Unterseiten schieben von rechts, Menüs klappen auf.
- **Hereinkommen (27.12.2026):** `ui/Flow` ist die eine Bewegung für Fenster (`ScreenMixin`), Overlays (`Overlay.beginFrame/endFrame`) und HUD-Karten (`HudLayout.begin`, ab 40 Pixel Höhe). Kein Fenster baut eine eigene.
- Effects **Aus**: alles springt sofort. **Minimal**: Federn. **Voll**: dazu Glanz/Partikel, wo es passt.

### Symbole (`ui/Symbols`)
- Eigene 9 × 9-Pixel-Glyphen (einfarbig): in den Einstellungen weiß auf einem farbigen, abgerundeten Quadrat; in Widgets und
  der Insel einfarbig in der Farbe des Widgets. Gezeichnet als Rechtecke im selben Batch wie die Flächen (kein Extra-Element).

### Bausteine (`ui/Controls`, `ui/Surface`)
Schalter · Segmente (2–3 kurze Optionen) · Auswahl-Menü (viele Optionen, Häkchen) · Slider (stufenlose Werte, mit Pfeiltasten) ·
Stepper (kleine Zähler) · Farbfelder (Akzent, Tönung) · Taste („Drücke eine Taste“) · Knopf (gefüllt / getönt / schlicht / rot) ·
Suchfeld (Lupe, Platzhalter, ✕) · Gruppe mit Kopf und Fußnote · Zeile mit Symbol, Titel, Wert, „›“ · Bestätigungs-Dialog.

## 3. Architektur (Ziel)

| Paket | Aufgabe |
|---|---|
| `ui` | Design-System: `Ui` (Maße, Farben), `Type`, `Symbols`, `Spring`, `Controls`, `Surface`, `Hits` |
| `settings` | `Opt` (eine Einstellung: Art, Titel, Zugriff auf `GlassConfig`), `Page`, `Group`, `Catalog` (der ganze Baum an **einer** Stelle), `SettingsScreen` |
| `island` (Phase 2) | Die Insel oben: Benachrichtigungen + Live-Aktivitäten. `Titles`/`LuckShow` behalten ihre API und zeichnen darüber |
| `widgets` (Phase 3) | `Widget` (Daten), `WidgetModel` (einmal pro Sekunde gebaut), eine Ansicht für alle, Smart Stack, Bearbeiten-Modus |
| `core` (Phase 6) | `Events` (Chat, Action-Bar, Tick, Insel-, Gebiets-, Screen-Wechsel), `Context` (Insel, Gebiet, Tätigkeit), `Module` |
| Feature-Pakete | bleiben; holen Daten, zeichnen nur noch über `ui`/`widgets`/`island` |

Regeln für neuen Code:
1. Zugriff auf Einstellungen immer über `GlassConfig.get()` zur Laufzeit (nie eine alte Instanz merken – „Zurücksetzen“ ersetzt sie).
2. Pro Karte/Fenster-Ebene **ein** Flächen-Batch (`Glass.begin/end`), Text danach. In Menüs keine Allokation pro Frame für
   Dinge, die sich nicht ändern (Katalog, Layout nur bei Änderung).
3. Jede Einstellung steht genau einmal im Katalog: Titel, optional Erklärung (Fußnote der Gruppe), „erweitert“, „hängt ab von“.
4. Texte der Oberfläche auf Englisch (wie Hypixel), kurz, ohne Fachjargon; Doku/Planung auf Deutsch.

## 4. Einstellungen – neue Ordnung

Seitenleiste (Suche oben, darunter Gruppen):

| Gruppe | Seiten |
|---|---|
| – | General · Appearance · Notifications |
| Screen | HUD & Widgets · Scoreboard (› Lines) · Tab List · Chat (› Hidden Messages) |
| Items | Inventory & Items (› Item Info & Prices) · Storage & Sets |
| Play | Navigation · Trackers & Planner · Keys |
| Islands & Skills | Mining (› Effects & Moments) · Combat & Slayer · Fishing · Farming · Foraging & Hunting · Dungeons · The End · Events |
| – | About |

- Jede Seite: großer Titel, ein Satz darunter, Gruppen mit Fußnoten. Haupt-Schalter zuerst, abhängige Zeilen erscheinen erst,
  wenn er an ist. Lange, gleichartige Listen (Scoreboard-Zeilen, versteckte Chat-Nachrichten, Item-Infos, Mining-Effekte) sind
  Unterseiten.
- Suche: über alles (Titel, Gruppe, Seite, Stichwörter), Ergebnisse mit Pfad („Mining › Commissions“), direkt bedienbar.
- „Reset all settings“ fragt nach. Appearance zeigt eine Live-Vorschau.
- Tastatur: Tippen sucht, Esc schließt Menü → leert Suche → zurück → schließt; Pfeile hoch/runter wechseln die Seite.

## 5. Phasen

Reihenfolge seit dem 27.11.2026 nach dem Wunsch des Besitzers („Stil, Struktur, Einfachheit wie Apple; nur benötigte Features an;
HUDs nur auf ihrer Insel; Sacks größer mit Scrollen; danach ein Apple-Theme“):

| Phase | Version | Inhalt | Fertig, wenn |
|---|---|---|---|
| 1 | 1.47.0 | Design-System `ui` + Katalog + neue Einstellungen-App (ersetzt `GlassSettingsScreen`) | ✓ |
| 2 | 1.48.0 | **Aufräumen**: Themes nur Glassy + SkySupra; Funktionen = `feature(...)` mit `essential()`/`recommended()`; Haupt-Schalter je Insel/Skill; frische Einstellungen nur mit dem Nötigen (Migration `rev` 4 mit Sicherung + „Bring Back My Old Features“); „What do you play?“; Karten nur an ihrem Ort | ✓ |
| 3 | 1.49.0 | **Widgets**: eine Vorlage (`ui/Widget`) für die Info-Karten (Kopf mit Symbol, große Zahl, Zeilen, Balken, Fuß) – Ghosts, Sacks, Profit, Today, End, Slayer-Session, Farming, Foraging, Diana, Shards, Hoppity; Commissions-Kopf, Power-Orb-Kapsel, Pickup-Log angeglichen | ✓ (offen: Hollows-Karte, Leisten, Boss-Leisten, Fishing-Dashboard, Trophy-Raster; Bearbeiten-Modus mit Ein/Aus + Größen → 1.53) |
| 4 | 1.50.0 | **Sacks**: Panel neben jedem Sack-Menü (`data/SackPanel`), so groß wie das Menü und bündig (Wunsch des Besitzers): Gesamtwert, „This sack / All“, Suche, Liste mit Mausrad | ✓ (Storage/Wardrobe/Equipment/Loadout als ruhige Blätter → später) |
| 5 | 1.51.0 | **Apple-Theme „Cupertino“** (Name ohne „Apple“, siehe Leitbild): dunkles Material, Haarlinien, rundere Ecken, Farbe nur im Titel | ✓ |
| 5b | 1.52.0 | **Basis-Features** (Recherche „was haben Skyblocker/SkyHanni, was fehlt“): Rezept-Panel R/U mit Bestand, Schnellleiste über dem Inventar, Wiki-Taste F4, „Fähigkeit bereit“, Event-Erinnerungen, `/sg remind`, sauberer Bildschirm (Feuer, sterbende Mobs, Bruch-Partikel) | ✓ (nächste Kandidaten: Minion-Helfer, Accessoires/MP, eigene Befehls-Tasten + Aliase, Trank-Timer, Pet-XP) |
| 5c | 1.53.0 | **Alle Extras** (Wunsch des Besitzers): Item-Liste mit Suche (`ItemBrowserScreen` + `RecipeView`), Menü-Suche Strg+F, Mausrad blättert Seiten, Fuel-Leiste, Amboss-Paare, Minion-Karte, Bazaar/AH-Titel, `/sg alias` + `/sg bind`, andere Spieler / XP-Kugeln ausblenden | ✓ |
| 5d | 1.54.0 | **Accessory Power + Pets**: Panel neben der Accessory Bag (`inventory/Accessories` + `AccessoryPanel`, so groß wie das Menü, links): Gesamtwert, Missing / Upgrades / Recomb, Klick zeigt das Rezept rechts; Pet-XP im Tooltip (`data/PetXp`). Daten: NEU-REPO (`tools/neu_accessories.py`) | ✓ (offen: Trank-Timer, Chatzeile kopieren) |
| 5f | 1.56.0 | **Mining II** (Wunsch des Besitzers vom 27.11., vor der Insel): ESP, Abbau-Timer, Kälte, Leichen, Scatha, Nucleus | ✓ (bis 1.56.29 dazu Ghosts, Fishing, Whip-Strahl, großes Aufräumen) |
| 5g | 1.56.30 | **Prüfen** („erst sortieren und prüfen, dann Neues“): Dump-Runde des Besitzers auswerten, alle „ungeprüft“-Stellen richten, Dump im Inventar, `/sg status` (§8.3) | jede „ungeprüft“-Zeile in `HANDOFF.md` bestätigt oder gerichtet |
| 6 | 1.57.0 | **Insel**: eine Pille oben für alle Titel und Erinnerungen, Warteschlange mit Vorrang; keine neuen Infos (§8.3) | alle `Titles`/`LuckShow`-Aufrufe laufen über die Insel |
| 7 | 1.58.0 | **Scoreboard + Tab-Liste** im neuen Stil, dazu die fehlenden Zeilen (Garden-Milestone-ETA, Pests, Bits, Quiver …) | alle Board-Module neu gezeichnet |
| 7b | 1.59.0 | **Kern**: `Context` (Features schlafen außerhalb), Seite „Performance“, ESP-Hauptschalter, Daten je Profil, Update-Hinweis | Messung sichtbar, ESP mit einem Klick aus |
| 7c | 1.60.0 | **Menü-Daten**: Zahlen, Rahmen, eine Tooltip-Zeile je Menü (Bestiary, Garden, RNG Meter, Minion, NPC-Shops …) | Paket A in §8.3 fertig |
| 7d | 1.61.0 | **Item- und Chat-Daten**: Evolving Items, Kat, Compactor, Backpack-Vorschau; Spieler-Zeilen, Pet-Drops, Coins kurz | Paket B in §8.3 fertig |
| 7e | 1.62.0 | **Karten neben Menüs an Ort und Stelle** (nur nach Entscheidung, §8.6) – **Feature-Freeze 17.12.** | nur noch die gewollten Panels |
| 8 | 2.0.0 | Fehlerrunden, `v2.0.0-rc.1` am 20.12., README mit Bildern, Launch am 26.12. (`MASTERPLAN.md` §8) | keine bekannten Abstürze |

## 6. Was gleich bleibt

- Alle Features und ihre Logik (Parser, Rechner, ESP, Planer). Bestehende Configs werden übernommen (gleiche Felder in
  `GlassConfig`); neue Felder nur über `rev`-Migration.
- Die harten Regeln aus `CLAUDE.md` (eigener Code, MIT-Daten, FPS zuerst, keine Chatzeilen, ESP verschwindet sofort).

## 7. Was Spieler brauchen (Recherche 27.11.2026)

Quellen: Hypixel-Forum (2024–2026), aktuelle Guides und Modpacks, die Feature-Seiten von SkyHanni, Skyblocker, NEU, Odin, SkyOcean,
Feesh (nur Listen, kein Code). Reddit war nicht erreichbar. Kern-Aussagen:
- **Aus als Standard + eine Frage beim ersten Start** ist üblich (SkyHanni fragt: alles an / alles aus / je Kategorie); Spieler
  wollen „wenig an, dazunehmen, was fehlt“; zu viele Features kosten FPS (häufige Kritik an SkyHanni).
- **Überall nötig (E):** Glas-Board, Tab-Liste, Leisten, Tooltips mit Rarity, HUD-Editor, Preise im Tooltip (nicht Ironman),
  Item-Lock, Fähigkeits-Cooldowns, Such-Overlay, Storage/Sets, Chat-Kompaktierung + Spamfilter, Teleport-Vorschau, [Go]-Wegpunkte,
  Pickup-Log.
- **Nur im Kontext (C):** Commissions/Hollows-Karte/Mineshaft-ESP in den Minen, Geister im Mist, Slayer-Karten während der Quest,
  Zealots/Drache im End, Fischen mit Rute (Biss, seltene Kreaturen, fremde Haken ausblenden, Lootshare), Trophy auf Crimson,
  Garden (Besucher, Pests, Farming-Karte), Galatea/Park, Dungeon-Secrets/Keys/Truhen-Profit, Diana nur im Hub (und wenn Diana
  Mayor ist), Hoppity während der Jagd, Rift/Crimson/Kuudra nur dort.
- **Nische (N, aus):** FPS/Ping, Verzauberungsfarben, Kanäle, sanfte Teleport-Kamera, Pity, Linie zum Boss, Fischerei-Tracker und
  Rückblick, Kapsel-Flugbahn, Enigma Souls.
- **Ironman:** NPC-Preise statt Bazaar/AH, Profit/Sacks in NPC-Werten, „was fehlt mir zum Craften“, Suche über Sacks/Storage/Forge.
- **Kleine, beliebte Extras (später):** Fähigkeit-bereit-Titel + Ton, scrollbare lange Tooltips, Chat-Suche mit Zeitstempel,
  Schild-Mathe („64x8“), kurze Erinnerungen (Minion voll, Kompost leer, Kontest bald), Item-Liste/Rezepte (Lücke!).

Umsetzung 1.48: E = `essential()`, C = `recommended()` auf der Insel-/Skill-Seite (kommt mit deren Haupt-Schalter bzw. „What do you
play?“), N = `feature(...)` ohne Markierung (aus).

## 8. Plan ab 1.56.29: saubere Features bis 2.0 (Stand 28.11.2026)

Grundlage: der Kurs des Besitzers vom 27./28.11. (Aufräumen statt mehr, Daten an Ort und Stelle, keine neuen HUD-Karten, Moments
archiviert, keine Dungeons, kein Kuudra, keine Rancher's Boots), die Lücken aus `DATA-FEATURES.md` und `GAP-LIST.md` und der Code-Stand
1.56.29. Es fehlen dort noch: Insel, Kern (`Context`), Performance-Seite, ESP-Hauptschalter, Update-Hinweis, Daten je Profil und die
meisten Menü-Daten.

### 8.1 Was „sauber“ heißt (gilt für jedes neue Feature)

1. **Ort:** dort, wo man ohnehin hinschaut: Zahl oder Rahmen auf dem Slot, **eine** Tooltip-Zeile, eine Board-/Tab-Zeile. Ein Titel
   nur, wenn der Spieler handeln muss (`LuckShow.alert`, `Titles.hold`). Keine neue HUD-Karte, keine Karte neben dem Menü, keine Chatzeile.
2. **Ein Ort im Code:** eine Klasse (oder ein Eintrag in einer Tabelle) je Feature. Gelesen wird über die vorhandenen Quellen
   (`board/MenuData`, `BoardReader`, `TabInfo`, `data/SbKey`, `Prices`, `planner/Stock`), nichts wird doppelt geparst.
3. **Gecacht:** Menü einmal je Screen erkannt, Ergebnis je ItemStack gemerkt, Board/Tab nur bei Änderung. Nichts pro Frame, was sich
   merken lässt.
4. **Eine Zeile im Katalog:** Seite und Gruppe, Standard nach E/C/N (§7), eine kurze Fußnote.
5. **Belegt:** Menütitel, Lore-Texte und NBT-Schlüssel stammen aus einem Dump des Besitzers (§8.4). Ohne Dump steht das Feature unter
   „ungeprüft“ in `HANDOFF.md`.
6. **Ironman:** nie Bazaar/AH voraussetzen (NPC-Wert, Bestand aus Sacks/Storage/Inventar).
7. **Fertig:** Version, README-Abschnitt, Build, Installation, ehrliche Liste „nicht auf Hypixel getestet“. Release nur auf Zuruf.

### 8.2 Reihenfolge und Termine

Feature-Freeze Do 17.12., `v2.0.0-rc.1` So 20.12., Launch Sa 26.12. (`MASTERPLAN.md` §8). Releases jeweils nur auf Wort des Besitzers.

| Version | Wann | Inhalt | Vom Besitzer |
|---|---|---|---|
| 1.56.30 Prüfen | Sa 28.11.–So 29.11. | Dumps auswerten, „ungeprüft“ richten, Dump im Inventar, `/sg status` | Dump-Runde (§8.4) |
| 1.57 Insel | Mo 30.11.–Mi 02.12. | eine Pille für alle Titel | testen |
| 1.58 Scoreboard + Tab | Do 03.12.–Sa 05.12. | neuer Stil + fehlende Zeilen | Board-Dumps (§8.4) |
| 1.59 Kern | So 06.12.–Di 08.12. | `Context`, Performance, ESP-Hauptschalter, Profile, Update-Hinweis | testen |
| 1.60 Menü-Daten | Mi 09.12.–Fr 11.12. | Paket A | – (Dumps aus §8.4) |
| 1.61 Item- und Chat-Daten | Sa 12.12.–Mo 14.12. | Paket B | testen |
| 1.62 Menü-Karten | Di 15.12.–Do 17.12. | Karten an Ort und Stelle, danach Freeze | Entscheidung (§8.6) |
| 2.0.0 | Fr 18.12.–Sa 26.12. | Fehler, rc.1, README mit Bildern, Netzwerk-Liste, Launch | Beta-Tester, Bilder |

Wird es eng, fällt in dieser Reihenfolge weg: 1.62 (die Karten bleiben, wie sie sind) → SkyBlock Guide und Power Stones aus Paket A →
Sortierung der Tab-Liste. Carnival kommt nur dazu, wenn vor dem Freeze Zeit bleibt.

### 8.3 Inhalt je Version

**1.56.30 Prüfen**
- Dumps auswerten und jede „ungeprüft“-Stelle aus `HANDOFF.md` bestätigen oder richten. Vor allem die NBT-Schlüssel
  (`potion_level`, `new_years_cake`, `blocks_walked`, `petInfo.candyUsed`, `petInfo.heldItem`), die Texte („DISABLED“, „Click to
  despawn!“, „Token of the Mountain/Forest“, „SkyBlock Level“), die Menütitel (Accessory Bag, Stats Tuning, HotM/HotF) und den
  Effekt-Teil des Tab-Footers (`board/Effects` liest ihn bisher nachsichtig).
- Strg+Shift+D auch im eigenen Inventar (heute nur in Truhen-Menüs, `overlay/OverlayManager`).
- `/sg status`: welche Quellen SkyGlass gerade liest (Board, Tab-Widgets, Footer, Action Bar, Preise mit Alter, Item-Liste, Mayor)
  und wann jedes Chat-/Action-Bar-Muster zuletzt passte. Das ist eine Antwort auf den eigenen Befehl und damit erlaubt.

**1.57 Insel** (Paket `island`)
- Eine Pille oben in der Mitte, kurz (Symbol und ein Wort oder eine Zahl) oder groß (Titel und Untertitel, 2,5 s). Warteschlange mit
  Vorrang: *handeln* (`alert`) vor *gehalten* (Countdown, jeden Tick erneuert) vor *Ereignis*.
- `Titles`, `LuckShow.alert/say`, `EventReminders` und `Reminders` zeichnen dort. Die alten Titel-Positionen werden ein HUD-Element
  „island“, die API bleibt gleich.
- Biss „!!!“ und seltene Seekreatur bleiben groß in der Mitte (Schalter „Big alerts in the middle“, an).
- Keine neuen Infos, keine Live-Karten. Effects Aus = springt, Minimal = Feder in der Breite und Einblenden, Voll = dazu ein weicher
  Rand (keine Partikel).

**1.58 Scoreboard + Tab-Liste**
- Neu gezeichnet über `ui` (Schrift, Farben, ein Batch je Karte), standardmäßig weniger Zeilen. „Lines“ bleibt die Unterseite.
- Fehlende Werte als Zeilen (`DATA-FEATURES.md` §5):
  - Garden: Milestone-ETA „Wheat 28 · 62% · 1h 12m“ (B8, das „Garden-ETA“ der alten Phase 8), Pest-Cooldown und Composter-Zeit (B10),
    Pest Traps voll (B11).
  - Bits verfügbar (B12), Skill-ETA mit Überlauf (B7), RNG Meter „62% · 34 bosses“ (B18), Rift-Zeit in % (B17).
  - Quiver gelb unter 256 und rot unter 64 Pfeilen (GAP 5, die Zahl liest `BoardTracker` schon).
- Tab-Liste: Fire-Sale-Werbung weg (B15), Party und Freunde zuerst (B14).

**1.59 Kern**
- `core/Context` (Insel, Gebiet, Tätigkeit: Rute oder Bohrer in der Hand, Slayer-Quest, im Mist …) wird einmal pro Tick gebildet.
  Features fragen nur noch dort nach und schlafen außerhalb (Tick und Zeichnen kehren sofort zurück).
- Seite „Performance“ unter About: Kosten je Feature (µs pro Frame/Tick, die teuersten zuerst) und der Status aus `/sg status`.
- **ESP-Hauptschalter** auf der Seite General, mit Taste: alles ESP mit einem Klick aus, z. B. für Videos (`MASTERPLAN.md`).
- **Daten je SkyBlock-Profil:** Storage-Seiten, Sacks, Museum und Accessory Bag nach Profil getrennt (Profil aus der Tab-Liste). Beim
  ersten Start gehören die alten Daten dem ersten gesehenen Profil, vorher wird gesichert.
- Update-Hinweis in About („2.0.1 is available“ und ein Punkt in der Seitenleiste, ein Abruf pro Start, steht in der Netzwerk-Liste).
  Er wirkt erst, wenn das Repo öffentlich ist.

**1.60 Menü-Daten (Paket A)**: je Menü Zahl auf dem Slot, Rahmen und eine Tooltip-Zeile. Dafür gibt es eine Tabelle „Menütitel →
Leser“ (`inventory/MenuReaders`), die `gui/SlotText` und `inventory/SlotMarks` nutzen, je ItemStack gecacht.

| Menü | Was | `DATA-FEATURES.md` |
|---|---|---|
| Heart of the Forest | Kosten wie bei HotM für alle Perks („Next 10 levels“, „To max“, „+4 levels“) | T11 |
| Bestiary | Stufe je Familie, „Next tier: 1,240 kills · Max: 48,760“, fertige Familien gold | S15, T20, M12 |
| Crop Milestones | Stufe, „Next: 12,400 · To max: 3.2M“ | S16, M28 |
| Crop / Composter Upgrades | Stufe, „Next: 2,400 Wheat + 8 Copper (have 12k / 31)“, bezahlbare gerahmt | S17, T30, M27 |
| RNG Meter | gewähltes Item gerahmt, „412,000 XP left ≈ 34 bosses“, rote Marke ohne Auswahl | M13 |
| Slayer, Jacob's Contests | nicht Abgeholtes gerahmt, Contest in der Medaillenfarbe | M14, M15, S34 |
| Stats Tuning, Thaumaturgy | freie Punkte auf dem Tuning-Item, gewählte Vorlage und Power gerahmt | S7, M3, M4 |
| Power Stones Guide | gelernt ✔ / fehlt ✖ | S24, M10 |
| Minion | Hopper „≈ 48k coins per day (NPC) · emptied 2d 4h ago“ | M7 |
| NPC-Shops | bezahlbar gerahmt, „Cost 5,000 · you have 12 · a stack: 320,000“ | M19, T32 |
| Attribute Menu, Hunting Box | Stufe als Zahl, genug zum Syphon gerahmt | S23, T25, M8 |
| SkyBlock Guide | Fortschritt „62“, offene Aufgaben gerahmt | S22, M11 |

**1.61 Item- und Chat-Daten (Paket B)**
- Tooltip, je eine Zeile mit eigenem Schalter unter *Item Info & Prices*:
  - Evolving Items „Held 212 h of 300 h · ready in 3d 16h“, dazu die Stunden als Slot-Zahl (T15, S13).
  - Kat-Upgrade „Kat → Legendary: 15M + 8 Enchanted Gold Block (have 3) · 12 days“ (T17, NEU-Rezepte `katgrade`).
  - George-Preis (T16), nur mit MIT-Quelle.
  - Personal Compactor/Deletor als kleine Reihe (T37), Backpack-Inhalt bei Shift aus `PageStore` (T38).
  - Sterne kompakt „✪5“ (T23), Trophy-Fillets (T27), römische Zahlen auch außerhalb der Enchants („Mining 40“, T21).
- Chat, nur vorhandene Zeilen, keine neuen:
  - Spieler-Zeilen aufgeräumt „312 ♲ Name: hi“ (C5, C7).
  - Pet-Drop mit Seltenheit (C8), Coins gekürzt (C10), Trank-Zeilen kompakt (C12).
  - Mehr Lärm weg (C13–C17), je eine Gruppe in „Hidden Messages“.

**1.62 Menü-Karten an Ort und Stelle**, nur nach Entscheidung (§8.6):
- **Bleiben**, weil der Besitzer sie gewollt hat oder weil sie Werkzeuge sind: Sacks-Panel, Accessory Power, Rezept R/U,
  Storage/Wardrobe/Equipment, Reforge-Helper, Strg+F, Schnellleiste.
- **Wandern an Ort und Stelle:**
  - Minion-Karte → Zeilen am Upgrade- und Hopper-Slot.
  - Composter-Karte → Zahlen und Tooltip.
  - Besucher-Karte → „have 1,240 / 800 ✔“ an jedem verlangten Item.
  - Hunting Box → Zahlen (Paket A).
  - Shop-Wert-Karte → nur die Tooltip-Zeile und ein Rahmen ums beste Angebot.
  - Truhen-Wert → im Menütitel („Large Chest · 1.2M“).
  - Chocolate Factory → Rahmen und „pays back in 3h“.
  - Fossil-Karte → nur die Markierung.
  - Trophy-Karte → Zahlen auf den Slots.
  - Museum → Zahl der fehlenden Items auf jeder Kategorie.

### 8.4 Dump-Runde (einmal, etwa 15 Minuten)

Im offenen Menü **Strg+Shift+D** drücken (schreibt nach `config/skyglass/dumps`), das Board mit `/sg board dump`. Danach reicht
„fertig“, die Dateien liest Claude selbst.

- **Überall:** SkyBlock Menu · Pets (mit aktivem Pet und Pet-Item) · Accessory Bag (Seite 1) · Accessory Bag Thaumaturgy · Stats Tuning
  · Power Stones Guide · Bestiary (Übersicht und eine Insel) · SkyBlock Guide (und eine Kategorie) · Heart of the Mountain · Heart of the
  Forest (je mit einem ausgeschalteten Perk) · Slayer-Menü · RNG Meter · Attribute Menu · Hunting Box · Quiver
- **Garden:** Crop Milestones · Crop Upgrades · Composter · Composter Upgrades · Jacob's Farming Contests · `/sg board dump`
- **Privatinsel:** ein Minion mit Hopper
- **Hub:** ein NPC-Shop
- **Items:** einen Trank, einen New Year Cake, ein Evolving Item, ein Pet mit Candy und einen Personal Compactor in eine Truhe oder
  Storage-Seite legen und dort dumpen (ab 1.56.30 geht es auch im Inventar)
- **Board:** `/sg board dump` mit aktivem God Potion, einmal während einer Slayer-Quest, einmal im Rift (wenn du dort bist)

### 8.5 Bewusst nicht

- Dungeon-Features, auch die Essence-Shops (sie sind dungeon-nah).
- Kuudra, Rancher's Boots.
- Neue Moments, neue HUD-Karten, Chatzeilen von SkyGlass.
- Alles, was nur mit Bazaar/AH Sinn hat.
- Makros und Automatisierung (die Linie aus `MASTERPLAN.md` §3). Der Release-Stand wird vor dem 26.12. darauf geprüft.

**Nach 2.0 oder auf Wunsch:** Spotlight-Suche, Rollen-Abzeichen (Januar), Diana-Burrows, Hoppity-Ei-Ortung, Rift-Enigma-Souls,
Fishing-Reste (Thunder Sparks, Köder), Crimson-Dailies, Party-Helfer, eigene Chat-Regeln, Chat-Suche mit Zeitstempel, Carnival.

### 8.6 Entscheidungen des Besitzers

1. Menü-Karten (1.62): die Liste „bleiben / wandern“ so übernehmen?
2. Insel: Biss und seltene Fänge groß in der Mitte lassen (Vorschlag: ja)?
3. Spotlight, Rollen und Carnival nach 2.0 (Vorschlag: ja, Aufräumen statt mehr)?
