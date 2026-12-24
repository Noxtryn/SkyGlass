# Architektur

Stand 4.40 (4.12.2026). Rund 470 Klassen in 33 Paketen unter `src/main/java/dev/skyglass`.

Einstieg: `SkyGlass.java` (`onInitializeClient` ruft die `init()` der Module). Befehle: `SkyGlassCommands.java` (`/skyglass`,
`/sg`). Mixins: `src/main/resources/skyglass.mixins.json`. SkyAttribute und SkyForge stecken als eigene Mods in der Jar
(`Addons.java` verbindet sie; Quellen in den Nachbarordnern `skyattribute-src`, `skyforge-src`).

## Drei Quell-Bäume, zwei Ausgaben

| Baum | Was |
|---|---|
| `src/main` | die ganze Mod |
| `src/legit` | Gegenstücke für die Store-Ausgabe: gleichnamige Dateien ersetzen die aus `main` (leere ESP-Klassen, `Edition`, `StoreWelcome`) |
| `src/private` | nur beim Besitzer, nie im Repo, nie anfassen; `-PnoPrivate` baut ohne |

`gradlew build` = cheat, `-Pedition=legit` = legit (dort fällt alles zwischen `// #full` und `// #end`
weg; `verifyStore` prüft die Jar). `Edition` sagt zur Laufzeit, welche Ausgabe läuft. Details: `docs/EDITIONS.md`.

## Pakete

| Paket | Inhalt |
|---|---|
| `gui` | Zeichnen: `Theme` (**zwei Themes**, `GLASSY` und `CLASSIC`: `classic()`, `hud`, `plain()` = Classic-HUD, `opacity()`, `tint()`, `textShadow()`; Farben des Classic-HUDs `C_*`, der Classic-Fenster `F_*`), `Glass` (Vektor-Formen, Batching `begin/end`; `surface` = jede Karte, `window` = jedes eigene Fenster, `scale` = Titellinie, `meter`/`progressBar` = Balken, `flat`/`flatCard`/`flatSlot` = Classic-Fenster, `line` = glatter Strich), `Letters` (eigene Schrift „Russo One“: alle Fenster, HUD nur in Glassy; `mixin/FontMixin`), `QuadBatch`, `SheetBatch` (viele kleine Bilder eines Bogens als **ein** Element), `GlassKit`, `Fx` (Effektstufe), `LuckShow` (nur noch `alert`/`say` für Neues), `Titles`, `HudBars`, `StatsHud`, `GlassContainers` (die Glaskarte anstelle von Minecrafts Tafel in Menüs und im Inventar), `GlassTip`/`TipScroll`, `UnderTooltip` (Karten neben Menüs, unter dem Tooltip), `SignHelper` (Such-Overlay mit Verlauf je Markt), `MenuBackdrop`, `BossBars`, `MenuSlots` (was mit den Slots jedes Menüs geschieht, für alle Minecraft-Versionen), `Pictures` (eigene Bilder als Texturen) |
| `ui` | Design-System für neue Oberflächen: `Ui` (Raster, Farben, `accent()`, `hair()`), `Spring`/`Motion`, `Texts` (Text-Warteschlange), `Symbols`, `Controls` (Schalter, Segmente, Regler, Knöpfe, `input`, `tab`, `group` – jedes in beiden Themes), `Hits`, `Widget` (**die** HUD-Karte: `layout(font)` misst einmal, `show()` zeichnet); seit 7.12.2026 der Look des Scoreboards für alle Karten: `Widget.of(id, Signs.…, Hues.…, Titel, Breite)` + `band`/`sign`/`share`, gezeichnet von `BandFace`; `Bands` (Kopf, Band, Farbregeln), `Signs` (64 kleine Symbole, `tools/icons/signs.html`), `Hues` (feste Farbe je Tätigkeit, auch fürs Scoreboard) |
| `config` | `GlassConfig` (alle Felder, `config/skyglass/config.json`, Migrationen über `rev` in `sanitize()`; immer `GlassConfig.get()` fragen), `Profiles` (ganze Setups umschalten; Spielerdaten bleiben gleich). Start-Werte: `assets/skyglass/default-config.json` |
| `settings` | Einstellungen-App: `Opt`/`Group`/`Page`, `Catalog` (Einstieg, `home()`, `applyEssentials`) + `CatalogGeneral`/`Screen`/`Items`/`Mining`/`Skills`/`World`/`More` (jede Einstellung genau einmal), `App` (Kategorien), `SettingsScreen` (zeichnet nur), `AiSettings` (was die KI lesen/ändern darf – harte Grenzen), `ShortcutScreen` `OtherMods` + `OtherModsScreen`: was SkyHanni, Skyblocker … auch zeigen – liest deren Einstellungsdateien (`data/other_mods.json` sagt, wo), fragt einmal, merkt sich in `leftToOthers`, was ihnen überlassen ist |
| `hud` | `HudLayout` (verschiebbare Elemente `begin/end`), `HudCards`, `HudEditorScreen`, `PlayerHud`, `PetHud`, `CrownAvariceHud` |
| `board` | Scoreboard und Tab: `BoardReader` (100 ms Cache, `island()`), `BoardParser`, `BoardState`, `TabInfo`, `BoardModules`, `BoardLayout` (die Zeilen), `BoardOverlay` (Kategorien je Stil, Classic), `BoardPanel` (Glassy: nur bei neuen Zeilen gerechnet, sonst nur gezeichnet), `BoardTheme` (feste Farbe je Kategorie), `BoardIcons` (welche Zeile welches Symbol hat), `BoardTracker`; Zeilen-Lieferanten `Effects`, `Mayor`, `SkyCalendar`, `Rates`, `SkillTracker`, `DailyBuff`, `DojoProgress`; `Bestiary*`; `CrimsonReputation(+Screen)`; `ModApi` (Hypixel Mod API: Server, Party) |
| `chat` | `ChatPipeline`, `ChatClassifier`, `ChatFilter`/`ChatRules`, `ChatBlocks` (Kompaktierung), `ChatChannel`, `GlassChat`, `ChatSuggest`, `Aliases` |
| `combat` | `Alerts` (**zentraler Chat-Verteiler** `onChat`), `SlayerHelper`, `SlayerGoal`, `MobEsp`, `DamageNumbers`, `Cooldowns`, `Deployables`, `EndHud`, `Ghost*` (Ghost-Grinding samt eigenem Paket) |
| `data` | `Prices` (hysky.de, Fallbacks), `ItemValue`, `PriceTooltip`, `Icons`, `SbKey` (Cache pro Stack), `ItemUtil`, `Rarity`, `Sacks`/`SackPanel`, `PageStore`/`PageData`, `ItemLock`, `Museum`, `PetXp`, `Enchants`, `Keybinds`, `Download`, `UpdateCheck` (Store: leer) |
| `mining` | Commissions (`CommissionHud`, `Guide`, `Search`, `Pace`, `Mobs`), `HotmCalc`, Hollows (`HollowsMap`, `Structures`, `Solvers`, `MetalDetector`, `NucleusHelper`), Mineshaft (`MineshaftEsp`, `ShaftPortal`, `FossilSolver`, `CorpseProfit`), Powder (`PowderChests`, `Loot`, `Balance`), `BreakTimer`, `ColdMeter`, `OreEsp`/`BlockEsp`/`BlockGlow`, `TunnelOres` (`/sg goto jade`: Weg zum Erz in den Glacite Tunnels), `GemColors` |
| `events` | Diana: `Diana` (Zustand), `DianaSolver`, `SpadeCurve`, `DianaScan`, `DianaCard`, `DianaMobs` (was über einem Mob steht), `MobWatch` (lebt es noch?), `DianaParty` (geteilte Mobs, Wegpunkte, Ansagen; liest mit `PartyTalk`, schreibt über `PartyOutbox`), `SboBridge` (SBOs `!`-Befehle in SBOs Worten), `DianaColors` (die Farben je Mob), `DianaRoll*`, `DianaProfile(+Screen)`, `DianaEsp`; dazu `Hoppity`/`ChocolateFactory`/`EggSpots`, `EventReminders`/`Reminders`, `SbTime`/`SbEvents`, `CrimsonAlerts`, `RiftTime` |
| `fishing`, `foraging`, `garden`, `desert`, `dungeon` | Feature-Module je Tätigkeit (Dungeon: nur Bestand, nichts Neues) |
| `party` | SBOs Party Finder (`/sg party`): `PartyList` (was der Dienst schickt, was einem fehlt; reine Logik), `PartyBoard` (fragt nur, solange das Fenster offen ist; Beitritt = ein Flüstern an den Leader), `PartyScreen` |
| `mmm` | Money Making, seit 7.12.2026 die **einzigen** Profit-Karten (Session oder all time, auch im Inventar): `Method`, `Grind`/`Grinds` (was man gerade grindet, aus dem Profit-Tracker gespeist), `MoneySession`, `MoneyHud`/`MoneyCards`, `MoneyRecords` |
| `track` | `Tracker` (die Buchführung des Profits, all time in tracker.json: Sacks, Drops, Regeln `ProfitRules`), `Moves` (was verkauft ist, bleibt gezählt; was nur zwischen Inventar und Sacks wandert oder gepresst wird, zählt nicht doppelt), `TrackerCard` (Pickup-Log) |
| `nav` | `Navigator`/`Pathfinder` (Weg-Linie), `IslandGraph` (Wegnetze der Inseln; die Glacite Tunnels haben ein eigenes, obwohl sie zu den Dwarven Mines gehören: `inTunnels`; lange Wege als eine Linie über `Navigator.via`; ein Weg beginnt an einem Punkt, den man sieht, `Ways` = alle Weglängen von hier), `Waypoints`, `Route*` (das Dashboard-Fenster `RouteScreen` mit Aktiv/Bibliothek/Katalog/Editor, `RouteArt` für die Banner, Import, Katalog von waypointermod.com; Plan: `docs/ROUTES-DASHBOARD.md`), `FairySouls`, `EnigmaSouls`, `Areas` |
| `map` | Minimap, **nur in Test-Bauten** (`Preview.MAP`, `-Ppreview=map`): `MapData` (Wege, Gebiete, Häuser und Zeichen einer Insel aus `IslandGraph.paths`), `MapSoil` (wie der Boden jedes Gebiets von oben aussieht), `MapGround` (malt daraus ein Bild, in einem eigenen Faden), `MapMarks` (was wo steht, welche vier Namen), `MapSigns`, `MiniMap` (HUD-Element). Liest nichts aus der Welt; Plan und Stand: `docs/MINIMAP-PLAN.md` |
| `overlay`, `storage`, `sets` | Vollbild-Ersatz für Menüs: `Overlay` + `OverlayManager` + `ScreenKind`; `OverlayStyle` (**ein** Look für Storage/Wardrobe/Equipment: Glas des Spielers, dunkler; in Classic flach wie alle Fenster); `StorageOverlay`, `SetsOverlay`, `EquipmentOverlay`; `MarketOverlay` (AH und Bazaar) |
| `inventory` | An-Ort-und-Stelle-Daten: `Accessories`/`AccessoryPanel`, `RecipePanel`/`RecipeView`, `ItemBrowserScreen`, `MenuSearch`, `QuickNav`, `ShopValue`, `SlotMarks`, `MinionCard`, `ReforgeHelper`, `WikiLookup` |
| `planner` | Dashboard (`/sg dashboard`): `ForgeData`, `ForgePlan` (reine Rechnung), `Stock`, `PlannerStore`, `Ironman`, `DashboardScreen` |
| `packs` | `IconPack` (eingebautes Paket „SkyGlass Icons“), `SkinNames` (liest `data/menu_skins.tsv`), `SkinSwap` (tauscht das Modell je ItemStack, nur wenn das Paket gewählt ist), `SkyGlassPack` (Paket aus dem resourcepacks-Ordner, ohne Download) |
| `ai` | SkyGlass AI: `AiCloud` (Dienst, SSE-Stream), `AiLive` (Schritte, Denken, Antwort live), `AiChats`/`ChatStore`, `AiScreen`, `Markdown`/`MdLayout`, `ClientTools`/`AiTools`/`RouteTools`/`ModActions` (Werkzeuge, die der Dienst in der Mod aufruft – Einstellungen/HUD/Weg, jede Änderung mit Undo), `AiNotify`, `AgentPet` (+ `PetVoice`, `PetSpeech`), `AiQuota` |
| `roles` | `RolesCloud` (Anmelden mit dem Chat-Schlüssel, Beat, Roster), `Role`, `NameStyle`/`Badges` (Chroma), `Achievements`, `Irc` (SkyGlass-Chat), `RolesScreen`, `Crowd` (wer nutzt die Mod wirklich: Active, Once, Away; reine Logik) |
| `world` | `Soft` (**die** Sperre für Soft-Cheats + Streamer-Modus), `Glows`, `EspLive` (Mob/Block weg?), `NameCache` (**jedes** Namensschild wird hierüber gelesen, mit Hypixels neuen Zeichen als den alten), `HubMap` (eigenes Bild auf der Karte im Hub: `MapBoards` findet die Wand aus Rahmen, `HubMapArt` das Bild, `HubMapPiece` ein Stück je Rahmen, `HubMapScreen`), `BlockScan`, `Clean`, `LavaTint` |
| `teleport` | `SmoothTeleport`, `TeleportPreview`, `TeleportItems` |
| `debug` | `DebugLog` (`/sg debug`), `MenuSamples` (Besitzer-Builds zeichnen Menüs nach `config/skyglass/menus` auf – daher kommen echte Knopf-Namen), `Status`, `LogTap` |
| `util` | `Rx` (Regex-Cache, `noCodes()`), `Num` (**ein** Zahlenformat), `Saver`, `Mc`/`Pk`/`Mouse` (was je Minecraft-Version anders ist: Tasten, Maus, Links, Partikel), `Typing` (Buchstaben für eigene Textfelder; ein Feld in einem Menü meldet sich dort an), `Glyphs` (Hypixels Zeichen: `old` für Text, der mit ❤ ✎ ❈ verglichen wird, `none` ohne sie), `PictureFile`/`PickFile` (Bild aus Datei oder Adresse, Datei-Dialog) |
| `update` | `Swap` (Jar-Tausch nach dem Beenden) |
| `mixin` | Hooks: `HudMixin`, `LevelRendererMixin` (Welt-Zeichnen, ESP-Block), `AbstractContainerScreenMixin` (nur Haken; was mit den Slots jedes Menüs geschieht – Tasten, Klick-Sperren, Kacheln, Marken, Tooltip – steht in `gui/MenuSlots`, für alle Versionen gleich), `ClientPacketListenerMixin`, `ClientLevelMixin`, `EntityMixin`/`MinecraftMixin` (Glow) u. a. |

## Der Dienst (`skyglass-Cloud`, Nachbarordner)

Cloudflare Worker `skyattribute-cloud`. Die Adresse steht in keiner Projektdatei: sie kommt beim Bauen über `-PcloudUrl=…`.
Schlüssel (Claude, Azure, Hypixel) sind nur Worker-Secrets. Wichtige Teile: `src/stream.js` (SSE), Rollen-Kontingente,
`tools/profile.js`/`gear.js`/`nbt.js` (Profil des Spielers vor jeder Frage), Client-Werkzeuge `mod_settings`/`mod_hud`/`mod_route`/
`mod_open`. Tests: `npm test`. `wrangler deploy` nur mit ausdrücklicher Erlaubnis des Besitzers.

## Muster, an die man sich halten sollte

- **Neues Chat-Feature:** `public static void onChat(String t)` (ohne §-Codes, getrimmt, eine Zeile), in `Alerts.onChat` einhängen.
- **Daten-Feature:** an Ort und Stelle – Tooltip-Zeile (`PriceTooltip`), Zahl auf dem Slot (`SlotText`), Board-/Tab-Zeile. Keine neue
  HUD-Karte, außer der Besitzer bestellt sie.
- **HUD-Karte (wenn bestellt):** in `HudMixin` eintragen, Element in `HudLayout`, dann ein `ui/Widget` (höchstens 1–2× pro Sekunde neu
  bauen) – nie eigene Rahmen.
- **Karte/Knopf neben einem Menü:** `gui/UnderTooltip.register(screen, …)`; Menüinhalt nur neu lesen, wenn `menu.getStateId()` sich ändert.
- **Menü-Ersatz:** `Overlay` ableiten, Look aus `OverlayStyle`.
- **Welt-Zeichnung:** in `LevelRendererMixin` in den ESP-Block; ESP-Einstellung im Katalog `.soft()`; über `Soft` fragen; in der
  Store-Ausgabe leeres Gegenstück in `src/legit` oder `// #full … // #end`.
- **Einstellung:** Feld in `GlassConfig`, **eine** Zeile im passenden `Catalog*` (`feature` + `.essential()`/`.recommended()`, `sw`,
  `seg`, `menu`, `slider`, `stepper`, `key`, `button`, `link`); `.when(…)` für abhängige Zeilen; `.playersOwn()` für alles, was an
  andere Spieler schreibt (die KI ändert es nie); Start-Wert des Besitzers in `default-config.json`.
- **Neue Oberfläche:** nur Bausteine aus `ui`; Formen über `Glass`/`GlassKit`, Dichte/Farbe aus `Theme` – nie `cfg.tint` direkt. Fenster
  stehen auf `Glass.window`, Auswahl über `Controls.tab`, Eingaben über `Controls.input`: dann hat man **beide Themes**. Eigene Farben und
  Rundungen nur hinter `Theme.classic()`. Nachsehen, ohne das Spiel zu starten: `look/LookTest` (siehe `docs/WORKFLOW.md`).
- **Menü-Icon:** Symbol in `tools/pack/icons.html`, `node tools/pack/build.mjs <name>`, Zeile in `data/menu_skins.tsv` (Namen mit `|`,
  `*` = Präfix, ` #` = mit Stufe, dritte Spalte `market`). Namen nur aus aufgezeichneten Menüs nehmen.
- **Kein `new ItemStack(...)` in statischen Feldern** (Absturz beim Start) – Icons erst beim ersten Zeichnen.
- **FPS:** nichts pro Frame rechnen, was man cachen kann; Raster erst alle Hintergründe im Batch, dann die Items.

## Daten in `src/main/resources/assets/skyglass/data/`

Nur MIT-Quellen (Ausnahmen mit eigener Lizenzdatei), jeweils mit `*.LICENSE.txt` oder `*.NOTICE.txt` daneben:
SkyblockRepo (`sbrepo_*`), SkyHanni-REPO (`enchants.json`, `sea_creatures.json`, `slayer.json`, `foraging_spots.json`,
`mining_graphs.json.gz`, …; `tools/shrepo_*.py`), NotEnoughUpdates-REPO (`items.json.gz`, `accessories.tsv`, `pet_levels.json`,
`hotm_costs.json`; `tools/neu_*.py`), Feesh (`rare_catches.json`, Apache-2.0, nur Daten), SBO (nur gemessene Fakten zu Diana,
`diana.NOTICE.txt`), Elite (`farming_weight.json`, MIT). Eigene: `menu_skins.tsv`. Schrift: `assets/skyglass/font` (Russo One, SIL OFL 1.1).

## Werkzeuge (`tools/`)

`pack/` (Icons bauen), `site/render.mjs` (Seite → Bild mit dem installierten Chrome; `og.html`),
`icons/` (App-Icons der Einstellungen), `*.py` (Daten aus den REPOs holen), `art/` (README, Film, Paket-Icon), `ghost_pack.py`.
