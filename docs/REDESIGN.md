# SkyGlass 2 – Redesign „Außen einfach, innen viel wert“

Auftrag des Besitzers (26.11.2026): die ganze Mod von vorne bis hinten überarbeiten, „wie Apple“ – im Design **und** in der
Funktion. Alle Features bleiben. Neues Einstellungs-GUI, neue Widgets, Titel, HUDs, Overlays, Scoreboard, Tab-Liste. Sauber
geplant, sauber geschrieben, schneller und besser als andere Mods, einfach zu benutzen.

Dieses Dokument ist der Plan bis 2.0. Jede Phase ist ein eigenes Release (Version, README, Build, ehrlicher Test-Hinweis).
Neue Arbeit am Redesign hält sich an die Regeln hier; Abweichungen hier eintragen.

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
- Abstände 4 / 8 / 12 / 16 / 24. Zeilenhöhe 22, Gruppen-Radius 10, Fenster-Radius 12, Bedienelemente 7, Schalter = Pille.
- Fenster der Einstellungen: max. 720 × 460, mittig; Seitenleiste 26 % (120–170 px).

### Schrift
Minecraft-Schrift, nur ganzzahlige Skalen (bei GUI-Scale 2 pixelgenau):
- **Large Title** 2× (Seitentitel), **Headline** 1× hell, **Body** 1× weiß, **Secondary** 1× grau (Erklärungen, Werte),
  **Tertiary** 1× dunkelgrau (Platzhalter, Fußnoten). Gruppen-Überschriften in Großbuchstaben, Secondary.
- Hierarchie über Farbe und Größe, nicht über viele Schriftgrößen. Kein 0,7×-Text mehr in neuen Oberflächen.
- (Später, optional, mit Rückfrage wegen Download: glatte Schrift „Inter“ (SIL OFL) als Option.)

### Farben (dunkel)
- Text: Label `#FFFFFF`, Secondary `#9D9DA6`, Tertiary `#64646C`. Trennlinie: Weiß 9 %.
- Flächen: Fenster = Theme-Tönung (dicht), Gruppe = Weiß 7 % darauf, Hover = Weiß 5 %, Auswahl = Akzent.
- Systemfarben für Symbole und Status: Blau `0A84FF`, Grün `30D158`, Orange `FF9F0A`, Rot `FF453A`, Gelb `FFD60A`,
  Pink `FF375F`, Lila `BF5AF2`, Indigo `5E5CE6`, Türkis `40C8E0`, Cyan `64D2FF`, Mint `63E6E2`, Braun `AC8E68`, Grau `8E8E93`.
- **Akzent** = Nutzerfarbe (`cfg.accent`): Schalter an, Auswahl, Slider, Links.
- Themes: **Glassy** (Standard), **SkySupra** (eigene Formen) und **Cupertino** (1.51, das „Apple-Theme“: dunkles Material,
  Haarlinie, rundere Ecken, Farbe nur im Titel). Solid, Classic, Minimal, Bare, Block sind seit 1.48 raus (Wunsch des Besitzers).
  Flächen kommen über `Theme`/`Glass`, die Bausteine darüber sind in allen Themes gleich.

### Materialien
- Menüs: Theme-Fläche (bei Glassy dicht und weich), optional Unschärfe dahinter (`cfg.blur`).
- HUD: nie Unschärfe (FPS) – nur Tönung.

### Bewegung
- `ui/Spring`: kritisch gedämpfte Feder, zeitbasiert (gleich bei 30 und 240 FPS). Schalter-Knopf, Segment-Auswahl,
  Seitenwechsel (16 px Gleiten + Einblenden), Unterseiten schieben von rechts, Menüs klappen auf.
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
| 5f | 1.56.0 | **Mining II** (Wunsch des Besitzers vom 27.11., vor der Insel): ESP, Abbau-Timer, Kälte, Leichen, Scatha, Nucleus | `mining/*` |
| 6 | 1.57.0 | **Insel**: Pille oben für Titel, Momente, Drops; Live-Aktivitäten; Erinnerungen (Kontest, Kompost, Minion voll) als kurze Hinweise | alle `Titles`/`LuckShow`-Aufrufe laufen über die Insel |
| 7 | 1.58.0 | **Scoreboard + Tab-Liste** im neuen Stil; **Kern** (`Context`, Features schlafen außerhalb), Seite „Performance“; ESP-Hauptschalter | alle Board-Module neu gezeichnet, Messung sichtbar |
| 8 | 2.0.0 | **Lücken schließen** (siehe `FEATURES-MAP.md`): Garden (Milestone-ETA, Speed-Presets), Carnival, Kuudra, Dungeon-Karte, Item-Liste/Rezepte, Schild-Mathe … + Feinschliff | Feature-Map ohne „next“ |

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
  Rückblick, Rancher's-Boots-Presets, Kapsel-Flugbahn, Enigma Souls.
- **Ironman:** NPC-Preise statt Bazaar/AH, Profit/Sacks in NPC-Werten, „was fehlt mir zum Craften“, Suche über Sacks/Storage/Forge.
- **Kleine, beliebte Extras (später):** Fähigkeit-bereit-Titel + Ton, scrollbare lange Tooltips, Chat-Suche mit Zeitstempel,
  Schild-Mathe („64x8“), kurze Erinnerungen (Minion voll, Kompost leer, Kontest bald), Item-Liste/Rezepte (Lücke!).

Umsetzung 1.48: E = `essential()`, C = `recommended()` auf der Insel-/Skill-Seite (kommt mit deren Haupt-Schalter bzw. „What do you
play?“), N = `feature(...)` ohne Markierung (aus).
