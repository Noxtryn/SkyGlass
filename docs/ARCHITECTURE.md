# Architektur

Einstieg: `dev/skyglass/SkyGlass.java` (`onInitializeClient` ruft die `init()` aller Module auf). Befehle:
`SkyGlassCommands.java` (`/skyglass`, `/sg`). Mixins: `src/main/resources/skyglass.mixins.json`.

## Pakete

| Paket | Inhalt |
|---|---|
| `gui` | Zeichen-Bausteine: `Theme` (**Glassy**, **SkySupra**, **Cupertino** (1.51: dunkles Material, Haarlinie, rundere Ecken, Farbe nur im Titel; `material()`, `MATERIAL`/`MATERIAL_RAISED`/`HAIRLINE`); Radius `r()`, Schatten, Glanz, Dichte `opacity()`, Farbe `tint()` – alle Karten fragen hier, nie direkt `cfg.tint`/`cfg.glassOpacity`; SkySupra und Cupertino haben eigene Formen, `shaped()`: `surface()` (Panels/Panes), `colorCard()` (farbige Karten: Scoreboard, Tab-Spalten, Commissions), `titlePill()` (Titel-Abzeichen), `ornateFrame()`/`diamond()`/`star()` (Goldrahmen, Rauten), `titleColor()`; alte Theme-IDs laden als Glassy), `Glass` (round/outline/shadow/panel/card/pill/button, **Batching** begin/end/rect/grad/quad), `QuadBatch` (viele Rechtecke = ein GUI-Element), `GlassKit` (pane/tile/bar/tooltip, je Theme), `Fx` (Sprites, Effektstufe `level()/full()/light()/none()`), `LuckShow` (alle Glücksmomente: line/flash/pop/stamp/big/drop), `DropFly` (Drop fliegt ins Inventar: Pop in der Mitte, eine Drehung mit „+1 X“, Bogen ins Inventar-Panel/Hotbar; nacheinander, max. 8; Voll: Glow, Funken, Ring), `Titles`, `Sparkles`, `HudBars` (Leisten, Hotbar, Inventar-Panel), `StatsHud`, `SlotText`, `GlassContainers` (Menü-Restyle) |
| `config` | `GlassConfig` (alle Felder, JSON in `config/skyglass/config.json`, Migrationen `rev` in `sanitize()` – `rev` 4 (1.48): Sicherung `config-before-1.48.json`, dann `essentials` (Haken, den `SkyGlass` vor `load()` auf `Catalog::applyEssentials` setzt; auch für frische Configs und `resetSettings()`); `areaMemory` = was je Insel/Skill an war; `welcomed`/`hinted` für „What do you play?“; `resetSettings()` ersetzt die Instanz – immer `GlassConfig.get()` zur Laufzeit fragen) |
| `ui` | **Design-System** (docs/REDESIGN.md): `Ui` (Raster, Radien, Text- und Systemfarben, `accent()`, `hair()` = ein Bildschirmpixel), `Spring` (kritisch gedämpft, zeitbasiert; Effects Aus = sofort), `Motion` (Federn + Hover-Fades je Objekt, ohne Allokation), `Texts` (Text-Warteschlange: Formen im Batch, Text danach; Größen nur 1×/2×; `fit`, `wrap`), `Symbols` (eigene 9×9-Pixel-Glyphen als Läufe, `tile()` = weiß auf farbigem Quadrat), `Controls` (Schalter, Segmente, Slider, Stepper, Pop-up, Farbpunkte, Knöpfe, Suchfeld, Gruppe, Haarlinie), `Hits` (Klickflächen eines Frames), `Widget` (**eine HUD-Karte im Systemlook**: Kopf mit Symbol + Titel in der Kartenfarbe + grauem Zusatz, große Zahl + Einheit + Unterzeile, Zeilen mit Item-Bild/Label/Wert/grauem Extra und dünnem Balken, graue Fußzeilen; `layout(font)` misst einmal, `show()` zeichnet pro Frame ohne Rechnen: Glas+Balken+Symbol als ein Batch, dann Items, dann Text) |
| `settings` | Einstellungen-App: `Opt` (eine Einstellung: Art, Titel, Notiz, Stichwörter, `when` = nur sichtbar wenn …, liest/schreibt `GlassConfig`), `Group`, `Page` (Sidebar-Seite oder Unterseite mit `parent`), `Catalog` (**alle** Einstellungen an einer Stelle, einmal gebaut; `sw` = Option, `feature` = Funktion mit `essential()` (Standard an) / `recommended()` (kommt mit dem Bereich); `area()` gibt Insel-/Skill-Seiten einen Haupt-Schalter (aus = alle Funktionen aus + gemerkt, Seite zeigt nur den Schalter; an = wie vorher bzw. empfohlen); `applyEssentials`, `restoreFeatures`, `ironman()`), `SettingsScreen` (Fenster mit Sidebar (zeigt „Off“ bei ausgeschalteten Bereichen), Suche, großem Titel, Gruppen, Unterseiten, Pop-up-Menü, Bestätigungsdialog, Blatt „What do you play?“ mit Bereichs-Kacheln + Ironman; Layout nur bei Änderung neu, speichert kurz nach einer Änderung) |
| `hud` | `HudLayout` (verschiebbare HUD-Elemente: `begin(g,"id",x,y,w,h)`/`end(g)`, Liste der Elemente), `HudEditorScreen`, `PetHud` |
| `board` | Scoreboard: `BoardReader` (liest Sidebar + Tab, **100 ms Cache**, `island()`), `BoardParser`, `BoardState`, `TabInfo`, `BoardModules` (Module je Insel), `BoardOverlay`, `BoardDemo` (Demo-Szenen zum Testen), `BoardTracker`, `SlayerCalc`, `HotmCalc`, `Island` |
| `chat` | Chat-Pipeline, Kompaktierung, Filter, Tab-Vorschläge (`ChatSuggest`) |
| `combat` | `Alerts` (zentraler Chat-Verteiler `onChat(String)` – neue Chat-Features hier einhängen), `SlayerHelper`, `MobEsp`, `DamageNumbers`, `Cooldowns`, `ServerAlerts`, `EndHud`, `Ghosts` (Ghost-Grinding im Mist: `onChat` gibt `true` für Ghost-Drops zurück → `Alerts` lässt den normalen Rare-Drop-Moment weg; Kills aus der Tab-Bestiary-Zeile, sonst Combat-XP über `onActionBar` aus `BoardTracker`; Karte „ghosts“ einmal pro Sekunde neu gebaut; `emit()` = Geister-Umrisse; Session + gesamt in `config/skyglass/ghosts.json`) |
| `data` | `Prices`, `Icons` (Item-Bilder aus SkyblockRepo-Tabelle), `SbKey` (SkyBlock-ID/Key, **Cache pro Stack**), `ItemUtil` (Lore), `Rarity`, `Sacks`, `PageStore`/`PageData` (Storage-Inhalte gespeichert), `ItemLock`, `Museum`, `PetXp` (Pet-XP im Tooltip, über `PriceTooltip`) |
| `mining` | Commission-HUD/-Guide, `BlockGlow` (Block-Umrisse über Display-Entities), `BlockEsp` (Fossil-Form), Hollows-Karte/-Strukturen/-Solver, `MiningFx` (Pristine-Karte, Momente), `PowderChests`, `MineshaftEsp`, `GemColors` |
| `fishing`, `foraging`, `garden`, `dungeon`, `events`, `nav`, `teleport`, `track`, `storage`, `sets`, `overlay`, `inventory` | Feature-Module wie benannt. `overlay/Overlay` + `OverlayManager` = Vollbild-Ersatz für Menüs (Storage, Wardrobe …). Panels neben Menüs (so groß wie das Menü): `data/SackPanel` (links), `inventory/AccessoryPanel` (links, Daten aus `inventory/Accessories`), `inventory/RecipePanel` (rechts, `RecipePanel.open(screen, id)` für Klicks aus anderen Panels). |
| `planner` | Dashboard (`/sg dashboard`, Taste `@dashboard` in `data/Keybinds`) mit Tabs Forge planner / Ironman / Todos: `ForgeData` (alle ~9.000 Items aus `items.json.gz` = NEU-REPO via `tools/neu_items.py`, ~3.000 Rezepte: Forge / Crafting / NPC-Shop (`seconds` -2), Namen ohne PUA-Symbole, `idOf(name)`, `mining(id)` = alles in Forge-Rezeptbäumen – nutzt der Profit-Tracker), `ForgePlan` (reine Rechnung ohne Spiel-Aufrufe: Baum mit Bestand-Pool, Rohstoffe, Teile, Forge-Zeit, kritischer Pfad, Slot-Simulation, Schritte, Fortschritt; `ofGoals` = mehrere Ziele unter einer virtuellen Wurzel `#GOALS`, teilen sich den Bestand), `Stock` (gesehener Bestand: Sacks + Inventar + Storage-Seiten `ec:`/`bp:`, alle 2 s höchstens), `PlannerStore` (`config/skyglass/planner.json`: Ziele, `extra` = von Hand, Todos, Tag/Commissions, Forge-Slots; `planKey()` = Cache-Schlüssel aus Daten + Bestand), `Ironman` (Forge-Slots aus Tab-Widget „Forges“, Commission-Chat, Pläne gecacht, automatische Todos, HUD-Karte „Today“), `DashboardScreen` (Zeilen-Texte nur bei Änderung neu, dunkle Grundfläche unter dem Glas) |
| `world` | `EspLive` (Mob tot/weg?), `NameCache` (Namen ohne §-Codes, gecacht), `BlockScan` (Blöcke suchen, nur Sektionen mit Treffer) |
| `util` | `Rx` (Regex-Cache `p()`, schnelles `noCodes()`) |
| `mixin` | Hooks: HUD (`HudMixin`), Welt-Zeichnen (`LevelRendererMixin` → `emit()` der Module mit Gizmos), Glow (`MinecraftMixin`, `EntityMixin`), Container (`AbstractContainerScreenMixin`: Klick-Sperren, Seitenkarten, Slot-Overlays), Pakete (`ClientPacketListenerMixin`: Partikel), Blockänderungen (`ClientLevelMixin`) |

## Muster, an die man sich halten sollte

- **Neues Chat-Feature:** `public static void onChat(String t)` (t = ohne §-Codes, getrimmt, eine Zeile) und in
  `Alerts.onChat` aufrufen. Formate am besten aus SkyHanni-REPO `regexesModern.json` nachschlagen (MIT).
- **Neue HUD-Karte:** `render(GuiGraphicsExtractor g)` in `HudMixin` (Methode `skyglass$board`) eintragen, Element in
  `HudLayout` registrieren, dann ein `ui/Widget` bauen (höchstens 1–2× pro Sekunde, `layout(font)`) und `show(g, font, x, y)` – nie eigene
  Rahmen, Pillen oder Schatten-Text. Nur Karten mit Live-Bewegung (Boss-Leiste, Karte) zeichnen selbst.
- **Neue Seitenkarte neben einem Menü:** Screen in `ScreenEvents.AFTER_INIT` erkennen (Titel), Zeichnen über eine
  `panel(...)`-Methode, die in `AbstractContainerScreenMixin.skyglass$tipStart` aufgerufen wird. Menüinhalt nur neu lesen, wenn
  sich `menu.getStateId()` ändert.
- **Welt-Zeichnungen (Boxen, Linien):** `emit()` in `LevelRendererMixin` eintragen, `Gizmos.cuboid/line/...`. Vor dem Zeichnen
  prüfen, ob Mob/Block noch existiert.
- **Einstellungen:** Feld in `GlassConfig`, dann **eine** Zeile in `settings/Catalog` auf der passenden Seite/Gruppe:
  `feature(...)` ob etwas läuft (dazu `.essential()` wenn überall nötig, `.recommended()` auf Insel-/Skill-Seiten, sonst startet
  es aus), `sw(...)` Schalter für eine Option, `seg(...)` 2–3 kurze Optionen, `menu(...)` mehr Optionen, `slider(...)` stufenlos, `stepper(...)` kleine
  Zähler, `swatches(...)` Farben, `key(...)` Taste, `button/danger(...)` Aktion, `link(...)` Unterseite, `screen(...)` anderer
  Screen. Abhängige Zeilen mit `.when(c -> c.hauptSchalter)`, Erklärungen als Fußnote der Gruppe, kurze Zusätze mit `.note(...)`.
- **Neue Oberfläche:** nur Bausteine aus `ui` (Farben `Ui`, `Controls`, `Symbols`, Text über `Texts`, Bewegung über `Motion`).
- **Momente:** `LuckShow.line/flash/pop/big/stamp` – die respektieren die Effects-Stufe selbst.
- **Item-Bilder:** `Icons.of(id)`, `Icons.byName(name)`.

## Daten in `src/main/resources/assets/skyglass/data/`

`sbrepo_items.tsv.gz`, `sbrepo_pets.tsv`, `sbrepo_contacts.txt` (SkyblockRepo, MIT), `enchants.json`, `metal_detector.json`,
`sea_creatures.json`, `slayer.json` (SkyHanni-REPO, MIT), `reforges.json`, `items.json.gz` (NEU, MIT; `tools/neu_items.py`),
`accessories.tsv` (Seltenheit, Familie, Stufe je Accessoire) und `pet_levels.json` (NEU, MIT; `tools/neu_accessories.py`, gelesen von
`inventory/Accessories` und `data/PetXp`), `foraging_spots.json`, `fame_ranks.json`, `composter.json` (SkyHanni-REPO, MIT;
`tools/shrepo_spots.py`, gelesen von `foraging/ForagingSpots`, `inventory/ShopValue`, `garden/ComposterCard`), `mining_graphs.json.gz`
(SkyHanni-REPO, MIT; `tools/shrepo_mines.py`, gelesen von `nav/IslandGraph`), `hotm_costs.json` (NEU, MIT; `tools/neu_hotm.py`,
gelesen von `mining/HotmCalc`) – jeweils mit `*.LICENSE.txt`.
