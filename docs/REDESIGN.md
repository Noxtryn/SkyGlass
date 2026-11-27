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
- Themes bleiben (Glassy, Solid, Classic, Minimal, SkySupra, Bare, Block): Flächen kommen über `Theme`/`Glass`, die Bausteine
  darüber sind in allen Themes gleich.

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

| Phase | Version | Inhalt | Fertig, wenn |
|---|---|---|---|
| 1 | 1.47.0 | Design-System `ui` + Katalog + neue Einstellungen-App (ersetzt `GlassSettingsScreen`) | alle bisherigen Einstellungen erreichbar, Suche, Unterseiten, Federn, Effects Aus = keine Bewegung |
| 2 | 1.48.0 | **Insel**: eine Pille oben in der Mitte für Titel, Momente, Drops (kompakt ↔ groß), Warteschlange mit Priorität; Live-Aktivitäten (Forge fertig in …, Boss-Leben, Commission-Fortschritt, Timer) | alle `Titles`/`LuckShow`-Aufrufe laufen über die Insel, Einstellungen „Notifications“ steuern sie |
| 3 | 1.49.0 | **Widgets**: eine Vorlage für alle 27 HUD-Karten (Kopf mit Symbol, große Zahl, Zeilen, Fortschritt), Größen S/M/L, Smart Stack (zeigt das passende Widget zur Tätigkeit), Bearbeiten-Modus mit Raster und Galerie | jede Karte ist ein Widget, ein Batch je Widget, Daten max. 1×/s |
| 4 | 1.50.0 | **Scoreboard + Tab-Liste** im neuen Stil (Ort groß oben, Abschnitte mit Symbolen, Haarlinien; Tab: Spalten mit Köpfen, Rang-Pillen, Ping) | alle Board-Module + Tab-Widgets neu gezeichnet |
| 5 | 1.51.0 | **Menüs & Overlays** (Storage, Wardrobe, Equipment, Loadout, Tooltips) als ruhige Blätter mit Raster; **Suche überall** (eine Taste: Einstellungen, Items, Warps, Befehle) | Overlays nutzen nur `ui` |
| 6 | 1.52.0 | **Kern**: `Events`/`Context`/`Module`, Features schlafen außerhalb ihres Kontexts; Seite „Performance“ (Kosten pro Feature in ms/Frame) | jedes Modul angemeldet, Messung sichtbar |
| 7 | 2.0.0 | **Lücken schließen** (siehe `FEATURES-MAP.md`): Garden (Milestone-ETA, Speed-Presets), Carnival, Kuudra, Dungeon-Karte, Rift-Enigma-Souls, Hoppity-Ei-Ortung … + Feinschliff | Feature-Map ohne „next“ |

## 6. Was gleich bleibt

- Alle Features und ihre Logik (Parser, Rechner, ESP, Planer). Bestehende Configs werden übernommen (gleiche Felder in
  `GlassConfig`); neue Felder nur über `rev`-Migration.
- Die harten Regeln aus `CLAUDE.md` (eigener Code, MIT-Daten, FPS zuerst, keine Chatzeilen, ESP verschwindet sofort).
