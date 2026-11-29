# Daten-Features: was SkyHanni und Skyblocker an Ort und Stelle zeigen

Stand 27.11.2026, SkyGlass **1.56.10** (Arbeitsstand). Ersetzt für Daten-Features die zu grobe `docs/GAP-LIST.md`.

**Was hier steht:** nur Infos **in vorhandenen Orten** – Zeilen im Item-Tooltip, Zahlen und Marken auf Slots, Rahmen und Infos in
Menüs, Chatzeilen, Werte auf Board und Tab-Liste. **Keine** neuen HUD-Karten, **keine** Dungeon-Features, keine Makros.

**Quellen** (nur Feature-Namen und -Beschreibungen gelesen, **kein Code** – beide Mods sind LGPL):
SkyHanni `docs/FEATURES.md` (Branch beta, ganz), Skyblocker `lang/en_us.json` (`skyblocker.config.*` mit `@Tooltip`-Texten, Branch
master) und dessen `README.md`. SkyGlass-Stand aus dem Code (`settings/Catalog`, die unten genannten Klassen) und `README.md`.

**Legende**
- **SH** = SkyHanni, **SB** = Skyblocker.
- **SkyGlass:** *vorhanden* / *teilweise* / *fehlt*; Pfade ab `src/main/java/dev/skyglass/`.
- **Datenquelle:** *NBT* = die Daten des Items selbst (`SbKey.data`); *Lore* = Text des Items; *Menü-Lore* = Text eines Menü-Items;
  *API items* = Hypixel `resources/skyblock/items` (lädt `data/Prices` schon); *NEU `x.json`* = NotEnoughUpdates-REPO `constants/x.json`
  (MIT); *SH-REPO `X.json`* = SkyHanni-REPO `constants/X.json` (MIT). Neue Datei = Lizenztext daneben legen (Regel 2).
- **Dump** = braucht einen Menü-Dump vom Besitzer (Strg+Shift+D im offenen Menü → `config/skyglass/dumps`: Titel, Slot, Name, ID,
  Lore). **Board-Dump** = `/sg board dump` (Scoreboard + Tab-Liste). **NBT?** = Schlüsselname ist der bekannte, aber am echten Item
  zu prüfen – der Dump schreibt heute **keine** Item-Daten (siehe „Vor dem Bauen“).
- **Aufwand:** **S** = Stunden bis 1 Tag, **M** = ein paar Tage, **L** = eine Version; „–“ = schon da.
- Beispieltexte in „…“ sind ein **Vorschlag in SkyGlass-Art** (englisch wie die übrige Oberfläche), nicht der Text der anderen Mods.
  Menütitel sind die bekannten englischen Titel; bei *Dump* erst bestätigen.

## Die 25 wertvollsten fehlenden

Reihenfolge: Nutzen pro Aufwand, Ironman zuerst. In Klammern die Zeilen der Tabellen unten.
Schon erledigt im Arbeitsstand 1.56.10: die Tuning-Punkte je Stat als Zahl im Menü „Stats Tuning“ (S7, der Rest steht in Punkt 16).
**Erledigt in 1.56.11** (ohne Dump gebaut, auf Hypixel noch zu prüfen): Punkt 2 (Perk aus = rote Zahl, S6), Punkt 3 (Zahlen-Paket,
S8-S12, S14; Sterne mit eigenem Schalter), Punkt 4 (Accessory-Zeile, T14), Punkt 5 (Craft-Zeile, T13), aus Punkt 9 der Rahmen ums
aktive Pet (M17) und „candy 7/10“ (T18). Der Menü-Dump schreibt jetzt die Item-Daten mit („Dump erweitern“ unten ist erledigt).
**Erledigt in 1.56.13** (ohne Dump, zu prüfen): freie HotM-/HotF-Tokens als Zahl auf dem Baum-Icon (Wunsch des Besitzers, statt
Karte), S25 (Accessory Power je Accessory in der Bag), S21 (SkyBlock-Level im SkyBlock Menu), S26 (Pet-Item-Symbol), T21 für
Enchants (Stufen als Zahlen, Schalter), T41 teilweise (leere Füll-Tooltips weg), B6 für Sky Mall (Board-Zeile).
**Stand 28.11. (1.56.29) und Plan bis 2.0** (`REDESIGN.md` §8): erledigt sind außerdem Punkt 9 (Pets-Menü), 22 (`board/Effects`,
1.56.20: God Potion und Effekte aus dem Tab-Footer) und 23 (`board/DailyBuff`). Der Rest ist so eingeplant:
- **1.58 Scoreboard + Tab:** B7, B8 (Garden-ETA), B10–B12, B14, B15, B17, B18, dazu die Quiver-Farbe.
- **1.60 Menü-Daten:** Punkte 1, 6, 11–16, 19–21.
- **1.61 Item- und Chat-Daten:** Punkte 8, 10 (Rest außerhalb der Enchants), 17 (nur mit MIT-Quelle), 18, 24, 25.
- **Auf Wunsch:** Punkt 7, weil die Essence-Shops dungeon-nah sind.

1. **Heart of the Forest wie HotM** – jeder Perk-Tooltip: „Next 10 levels: 12,400 Whispers · To max: 86,000 · Spent: 6,300 · Your 9,400 Whispers: +4 levels“. (T11) · M, Dump – **erledigt in 1.59.36** (Wiki-Formeln, je Perk nur mit dem Preis aus dem Menü bestätigt; ohne Dump)
2. **Perk an / aus sichtbar** – HotM und HotF: Stufenzahl gold = aktiv, rot = ausgeschaltet. (S6) · S
3. **Zahlen-Paket aus den Item-Daten** – Trank-Stufe „8“, New-Year-Cake-Jahr „412“, Sterne „7“, Prehistoric Egg „12k“ – in jedem Menü. (S8–S12, S14) · S, kein Dump
4. **Accessory-Zeile im Tooltip** – „Accessory: missing · +12 AP“, „upgrade of your Tier 2 (+3 AP)“, „you own a better one“, „best of its family ✔“ – bei jedem Accessory, überall. (T14) · S
5. **Craft-Zeile für Ironman** – „Craft: 160 Enchanted Diamond (have 212) ✔ · you can make 1“ unter jedem Item mit Rezept, ohne erst R zu drücken. (T13) · S
6. **Bestiary** – Stufe als Zahl auf jeder Familie („12“), Tooltip „Next tier: 1,240 kills · Max: 48,760 kills“, fertige Familien mit Goldrahmen. (T20, S15, M12) · S–M, Dump
7. **Essence-Shop** – Stufe je Upgrade („3/5“), Tooltip „To max: 12,500 Wither Essence (have 8,200)“, bezahlbare grün gerahmt, fertige gedimmt. (T19, S20, M20) · S–M, Dump
8. **Evolving Items** – Bottle of Jyrre, Dark Cacao Truffle, Moby-Duck, Discrite, Training Weights: Stunden als Zahl („212h“), Tooltip „Held 212 h of 300 h · ready in 3d 16h“. (T15, S13) · S
9. **Pets-Menü** – aktives Pet grün gerahmt, Pet-Item als kleines Symbol in der Ecke (XP Share, Tier Boost), Tooltip „Candy used: 7/10“. (M17, S26, T18) · S
10. **Römische Zahlen als Zahlen** – „Sharpness VII“ → „Sharpness 7“, „Mining XL“ → „Mining 40“ in Tooltips und Namen, abschaltbar. (T21) · S
11. **SkyBlock-Guide** – Kategorie-Fortschritt als Zahl („62“), nicht erledigte Aufgaben rot gerahmt (Menüs „SkyBlock Guide“ / „Ways to gain SkyBlock XP“). (S22, M11) · S, Dump
12. **Crop Milestones** – Stufe als Zahl je Crop („28“), Tooltip „Next: 12,400 crops · To max: 3.2M“. (S16, M28) · S, Dump
13. **Garden-Upgrades** – Crop Upgrades, Composter Upgrades, Chips: Stufe als Zahl („7“), Tooltip „Next: 2,400 Wheat + 8 Copper (have 12k / 31)“, bezahlbare gerahmt. (S17, S18, T30, M27) · S, Dump
14. **RNG-Meter-Menü** – gewähltes Item gerahmt, „412,000 XP left ≈ 34 bosses“; rote Marke, wenn nichts gewählt ist. (M13) · S, Dump
15. **Nicht Abgeholtes markieren** – Slayer-Menü: Level-Belohnungen grün gerahmt; „Jacob's Farming Contests“: nicht abgeholte gerahmt, Hintergrund in der Medaillenfarbe. (M14, M15, S34) · S, Dump
16. **Tuning-Rest und Power Stones** – freie Tuning-Punkte „3“ auf dem Tuning-Item, gewählte Vorlage und gewählte Power gerahmt; „Power Stones Guide“: gelernt ✔ / fehlt ✖ auf jedem Stein. (S7, S24, M3, M4, M10) · S, Dump
17. **George-Preis** – Pet-Tooltip „George: 1,250,000 coins“ (NPC-Verkauf, Ironman-tauglich). (T16) · S
18. **Kat-Upgrade** – Pet-Tooltip „Kat → Legendary: 15M coins + 8 Enchanted Gold Block (have 3) · 12 days“. (T17) · S–M
19. **Minion-Menü** – am Hopper „≈ 48k coins per day (NPC) · emptied 2d 4h ago“, am Abholen-Knopf „≈ +12,400 Mining XP“. (M7, T26) · S, Dump
20. **NPC-Shops** – was du dir jetzt leisten kannst, grün gerahmt; Tooltip „Cost 5,000 · you have 12 · a stack: 320,000“. (T32, M19) · S, Dump
21. **Shards** – Stufe als Zahl im „Attribute Menu“ und in der „Hunting Box“ („4“), genug zum Syphon = grüner Rahmen, Tooltip „Level 4/10 · 12 shards to max“. (S23, M8, T25) · S, Dump
22. **Board-Zeile Effekte** – „God Potion 11h 32m“ und „Effects 12“ aus dem Tab-Footer, orange unter 10 Minuten. (B5) · S, Board-Dump
23. **Board-Zeile Sky Mall / Lottery** – der Buff des Tages („Sky Mall: +100 Mining Speed“) im Mining-Block statt der versteckten Chatzeile. (B6) · S
24. **Spieler-Chat aufgeräumt** – „[312] ♲ [MVP+] Name: hi“ → „312 ♲ Name: hi“: Level ohne Klammern in der Level-Farbe, Rang weg. (C5, C7) · S–M
25. **Chat-Kleinkram mit Wert** – „PET DROP! Legendary Scatha“ (Seltenheit dazu), „1.2M coins“ statt „1,234,567 coins“, SkyBlock-XP als kurze Einblendung „+5 SkyBlock XP · Museum“. (C8, C10, C11) · S

## Vor dem Bauen

- **Slot-Zahlen:** `gui/SlotText` kann heute eine goldene Zahl unten rechts und erkennt nur das Skill-, Collection-, HotM-, HotF- und
  (1.56.10) Stats-Tuning-Menü. Für die Liste braucht es: Farbe je Zahl, eine zweite Ecke (oben links für Kürzel und Marken) und eine
  Tabelle „Menütitel → Leser“. Der Cache je ItemStack bleibt (FPS-Regel 3).
- **Rahmen und Marken:** Muster ist `inventory/SlotMarks` (Menü einmal je Screen erkannt, Ergebnis je ItemStack gemerkt).
- **Tooltip-Zeilen:** alle über `data/PriceTooltip.add`; das Loadouts-Menü bleibt unberührt (`PriceTooltip.untouched`). 1.56.10 hat
  die Tooltips auf Wunsch des Besitzers **gekürzt** – also: je Feature **eine** Zeile, eigener Schalter unter *Item Info & Prices*, und
  nur dort, wo sie hingehört (Item-Art oder Menü). Scrollen langer Tooltips mit dem Mausrad fehlt noch (kein SH/SB-Feature).
- **Dump erweitern:** `Dump.current()` um die Item-Daten ergänzen, sonst lassen sich die „NBT?“-Zeilen nicht prüfen.
- **Dumps für die Top 25:** Heart of the Forest (alle Seiten, je Perk zwei Stufen) · Bestiary (Übersicht + eine Insel) · ein
  Essence-Shop · Pets · SkyBlock Guide (+ eine Kategorie) · Crop Milestones · Crop Upgrades · Composter Upgrades · RNG Meter ·
  Slayer-Menü mit offener Level-Belohnung · Jacob's Farming Contests · Stats Tuning · Thaumaturgy · Power Stones Guide · ein Minion mit
  Hopper · ein NPC-Shop · Attribute Menu · Hunting Box · `/sg board dump` mit aktivem God Potion.

## 1. Tooltip-Zeilen

| # | Feature (was genau, Beispiel) | Wo genau | SH / SB | SkyGlass | Datenquelle | Aufw. |
|---|---|---|---|---|---|---|
| T1 | Preise: „NPC sell: 1,200 (x64: 76.8k)“, „Bazaar: buy … sell …“, „Lowest BIN“, „Avg BIN: … 1d · … 3d“, im Rift „Motes: 1,500“ | jedes SkyBlock-Item | SH+SB | vorhanden `data/PriceTooltip`, `data/Prices` | API items (`npc_sell_price`, Motes), hysky.de / Hypixel-Bazaar | – |
| T2 | „Museum: donated“ (grün) / „Museum: not donated“ (rot) – seit 1.56.10 ohne Kategorie; „Obtained: 14.03.2021“; „ID: HYPERION“ | jedes Item | SB (mit Kategorie) | vorhanden `data/PriceTooltip`, `data/Museum` | API items `museum_data`, NBT `timestamp` | – |
| T3 | Stacking-Enchant: „Compact VII: 123,456 / 150,000 blocks to VIII“ | Items mit Compact, Expertise, Cultivating, Champion … | SH+SB | vorhanden `data/PriceTooltip.stacking` | NBT-Zähler + SH-REPO `Enchants.json` | – |
| T4 | „Next star: 300 Wither Essence“, „To 5 stars: 1,200 …“, „Salvage: …“, „Unlock Amber slot: 50k coins + 1 Flawless Amber (have 3)“, „Prestige to Hot Crimson …“ | Dungeon-/Kuudra-Items, Items mit Gem-Slots | SH (Wert-Schätzung) + SB (Essence-Kosten) | vorhanden `data/PriceTooltip.stars`, `.gemSlots` | API items `upgrade_costs`, `salvages`, `gemstone_slots`, `prestige` | – |
| T5 | „Pet XP: 12,345,678 / 25,353,230“, „48.7% of Lvl 100 · 13,007,552 to go“ | Pets überall | SH | vorhanden `data/PetXp` | NBT `petInfo.exp` + NEU `pets.json` | – |
| T6 | Enchants nach Stufe gefärbt (Max = Regenbogen), Beschreibungen ausgeblendet | Items mit Enchants | SH | vorhanden `data/EnchantColors` | SH-REPO `Enchants.json` | – |
| T7 | Shop-Wert: „≈ 1,234 coins per Bit“ (auch Copper, Motes, North Stars, Pelts, Gems, Essence), „= 0.7 Booster Cookies“ | Shops mit diesen Währungen (Community Shop, SkyMart …) | SH + SB (Bits) | vorhanden `inventory/ShopValue` | Menü-Lore „Cost“, `fame_ranks.json` | – |
| T8 | HotM-Perk: nächste 10 Stufen, bis Max, ausgegeben, „Your 1,234,567 Mithril: +12 levels“ | „Heart of the Mountain“ | SH | vorhanden `mining/HotmCalc` | NEU `hotmlayout.json` → `hotm_costs.json` | – |
| T9 | Ortszeit statt „Starts in: 1d 2h 3m“ | „Calendar and Events“; fehlt in „Jacob's Farming Contests“ / „Your Contests“ | SH (Contest Time) + SB (Date Calculator) | teilweise `events/EventPanel` (nur Kalender) | Lore; Dump (Contest-Menüs) | S |
| T10 | Wert-Schätzung „Est. value: 584M“ in einer Zeile (die 3 größten Teile seit 1.56.10 nur mit Schalter) | jedes Item | SH+SB (SB: Aufschlüsselung als Pop-up auf Taste) | teilweise `data/ItemValue` (Sterne, Reforge-Stein, Gemstones, Shards zählen nicht) | Preise + NBT; Ironman: nachrangig | S–M |
| T11 | HotF-Perk: „Next 10 levels: 12,400 Whispers“, „To max“, „Spent“, „Your 9,400 Whispers: +4 levels“ | „Heart of the Forest“ | SH | vorhanden (1.59.36) `mining/HotmCalc.FOREST` | Wiki-Formeln (Spiel-Fakten), je Perk gegen den Preis in der Perk-Lore geprüft; Center of the Forest aus NEU | – |
| T12 | Shop-Wert für weitere Währungen: „≈ 310 coins per Chocolate“, Medaillen / Jacob's Tickets, Agatha-Coupons, Pests, Fishy Treats, Carnival Tokens | „Chocolate Shop“, Anita, Agatha, Pesthunter, Event-Shops | SH | fehlt (`inventory/ShopValue` kennt sie nicht) | Menü-Lore – Dump je Shop; NEU `carnivalshops.json` | S |
| T13 | Craft-Zeile: „Craft: 160 Enchanted Diamond (have 212) ✔ · you can make 1“ | jedes Item mit Rezept | SB (Kosten in Coins) / SH (craftbar) | teilweise (`inventory/RecipeView` erst nach R) | Rezepte (`planner/ForgeData`, NEU) + `planner/Stock` | S |
| T14 | Accessory-Status: „missing · +12 AP“ / „upgrade of your Tier 2“ / „you own a better one“ / „best of its family ✔“ | Accessories überall | SB | teilweise (`inventory/Accessories` weiß es, zeigt es nur im Panel) | `accessories.tsv` (NEU) + gemerkte Bag-Seiten | S |
| T15 | Evolving Item: „Held 212 h of 300 h · ready in 3d 16h“ | Bottle of Jyrre, Dark Cacao Truffle, Moby-Duck, Discrite, Training Weights | SH+SB | fehlt | NBT? (`bottle_of_jyrre_seconds`, `seconds_held`) | S |
| T16 | „George: 1,250,000 coins“ | Pets überall | SB | fehlt | NEU `george.json` | S |
| T17 | „Kat → Legendary: 15M coins + 8 Enchanted Gold Block (have 3) · 12 days“ | Pets überall, Kats Menü | SB (Kat-Rezepte) | fehlt | NEU-REPO Item-Rezepte Typ `katgrade` (über `tools/neu_items.py`) | S–M |
| T18 | „Candy used: 7/10“ | Pets | SH | fehlt | NBT? `petInfo.candyUsed` | S |
| T19 | Essence-Upgrade: „To max: 12,500 Wither Essence (have 8,200)“ | Essence-Shops (Dungeon Hub, Crimson …) | SH + SB (SB zusätzlich Coin-Wert der Essence – Ironman egal) | fehlt | NEU `essenceshops.json` + Menü-Lore (eigener Stand) – Dump | S–M |
| T20 | Bestiary: „Next tier: 1,240 kills · Max: 48,760 kills“ | „Bestiary“ und Insel-Seiten | SH | fehlt | Menü-Lore + NEU `bestiary.json` – Dump | S–M |
| T21 | Römisch → Zahl: „Sharpness 7“, „Mining 40“ | Tooltips und Item-Namen überall | SH | teilweise (`gui/SlotText` nur als Slot-Zahl) | Lore; je ItemStack gecacht | S |
| T22 | Stat-Zahlen in der Stat-Farbe („+120“ rot bei Strength) | Items mit Stats | SH | fehlt | Lore | S |
| T23 | Sterne kompakt: „Hyperion ✪5“ statt „✪✪✪✪✪“ | Item-Namen | SH | fehlt | Name | S |
| T24 | Motes mit McGrubber-Burgern: „Motes: 1,875 (5 burgers)“ | Items im Rift | SH+SB | teilweise (`data/PriceTooltip` ohne Aufschlag) | Burger-Zahl: Einstellung 0–5 oder McGrubber-Menü – Dump (+5 % je Burger prüfen) | S |
| T25 | Shard: „Level 4/10 · 12 shards to max“, Preis des Shards | „Hunting Box“, „Attribute Menu“ | SH+SB | teilweise `foraging/HuntingBox` (Karte, aus) | NEU `attribute_shards.json` + Menü-Lore – Dump | S |
| T26 | Minion-Lager: „≈ +12,400 Mining XP“ beim Abholen | Minion-Menü, „Collect All“ | SH | fehlt | SH-REPO `MinionXP.json` | S |
| T27 | Trophy Fish: „Fillets: 24 (x12: 288)“ | Trophy Fish im Inventar | SH | fehlt | NEU `trophyfish.json` / SH-REPO `TrophyFish.json` (Fillet-Werte prüfen) | S |
| T28 | Fann: „≈ 12 coins per XP · 320 XP per Bit“ | Fanns Trainings-Menü | SH | fehlt | Menü-Lore – Dump | S |
| T29 | „Your XP: 213 levels“ in Menüs, die XP kosten | „Experimentation Table“, „Anvil“, Hex | SH | fehlt | XP-Stufe des Spielers (Client) | S |
| T30 | Upgrade-Kosten mit Bestand: „Next: 2,400 Wheat + 8 Copper (have 12k / 31)“ | „Composter Upgrades“, „Crop Upgrades“ | SH | fehlt | Menü-Lore – Dump; SH-REPO `Garden.json` | S |
| T31 | Anita „Extra Farming Fortune“: „Tier 12/15 · to max: 1 Gold medal + 120 Jacob's Tickets“ | Anitas Shop | SH | fehlt | SH-REPO `AnitaUpgradeCosts.json` | S |
| T32 | NPC-Shop: „Cost 5,000 · you have 12 · a stack: 320,000“ | alle NPC-Shops | SH | fehlt | Menü-Lore „Cost“ + Purse (Scoreboard) – Dump | S |
| T33 | Besucher: je Item „have 1,240 / 800 ✔“, „5 stacks + 45“, „craftable“, „coins per Copper“, „per Garden XP“ | Besucher-Menü (Titel = Name) | SH+SB | teilweise `garden/Visitors` (Karte, Coins statt Bestand) | Menü-Lore + `planner/Stock` | S |
| T34 | CF-Upgrade: „+12.5 chocolate/s · pays back in 3h 12m“ | „Chocolate Factory“ | SH | teilweise `events/ChocolateFactory` (Karte, bestes gerahmt) | Menü-Lore (Formate bekannt) | S |
| T35 | Booster Cookie: „+6,720 Bits (4,800 × 1.4) · runs until 12.12.“ | Cookie-Tooltip, „Booster Cookie“-Menü | SH | teilweise (`inventory/ShopValue` rechnet Cookies je Shop-Item) | `fame_ranks.json` + Board „Cookie“ | S |
| T36 | Farming-Tool: crop-eigene Fortune „Wheat Fortune: 1,420“, Aufschlüsselung auf Taste; knappe Tool-Beschreibung | Hoes, Äxte, Farming-Rüstung | SH | fehlt | Lore + NBT + Tab-Stats – Dump | M–L |
| T37 | Personal Compactor / Deletor: Inhalt als kleine Reihe im Tooltip, an / aus | Accessory überall | SH+SB | fehlt | NBT? (`personal_compact_N`, `personal_deletor_N`) | S |
| T38 | Backpack-Vorschau beim Hovern (Shift) | „Storage“, Backpack-Items | SB | teilweise (`data/PageStore` kennt die Seiten; `storage/StorageOverlay`) | `data/PageStore` | S |
| T39 | Dojo: „Rank S · 5,400 pts · Black Belt · 600 to next belt“ | „Challenges“ (Crimson Isle) | SH | fehlt | Menü-Lore + SH-REPO `Belts.json` – Dump | S |
| T40 | Truhen-Wert im Rift in Motes | Truhen im Rift | SH | teilweise (`data/ChestValue` zählt Coins) | API items Motes-Preis | S |
| T41 | Tooltips kürzen: nur Name (Focus-Taste); leere Tooltips von Füll-Scheiben weg; keine Tooltips im Fossil Excavator / Harp | alle Menüs | SH+SB | fehlt | – | S |
| T42 | Nische: Dye-Hex in echter Farbe, Exotic-Art unter dem Namen („EXOTIC“, „FAIRY“), Preis je Stonk, Sprayonator „Attracts: Mosquito, Earthworm“ | Dyes, Leder-Rüstung, „Stonks Auction“, Sprayonator | SH / SB | fehlt | NBT? `color`, API items `color`; Menü-Lore | je S |

## 2. Zahlen und Marken auf Slots

| # | Feature (was genau, Beispiel) | Wo genau | SH / SB | SkyGlass | Datenquelle | Aufw. |
|---|---|---|---|---|---|---|
| S1 | Pet-Stufe „100“, Buch-Stufe „7“ (ein Enchant), Minion-Stufe „11“ | alle Menüs, auch Auto-Pet-Auswahl | SH+SB | vorhanden `gui/SlotText` | Name „[Lvl N]“, NBT `enchantments`, ID `…_GENERATOR_N` | – |
| S2 | Skill-Stufe „40“, Collection-Stufe „9“ | „Your Skills“, „… Collections“ | SH+SB | vorhanden `gui/SlotText` | Name (römisch) | – |
| S3 | Perk-Stufe „12“ | „Heart of the Mountain“, „Heart of the Forest“ | SH+SB | vorhanden `gui/SlotText.perkLevel` | Lore „Level 12/50“ | – |
| S4 | Fuel-Balken am Drill; Cooldown auf Items; Rarity-Hintergrund; Lock-Raute; Nummern auf den Wardrobe-Sets | Inventar, Hotbar, Menüs | SH+SB | vorhanden `inventory/SlotMarks`, `combat/Cooldowns`, `data/Rarity`, `data/ItemLock`, `sets/SetsOverlay` | Lore „Fuel: 2,946/3,000“ | – |
| S5 | Buch: Kürzel oben links („Sha“), Stern ★ bei Ultimate-Enchant | Enchanted Books überall | SB (Kürzel) / SH (Stern) | fehlt | NBT `enchantments` + `data/Enchants` | S |
| S6 | Perk an / aus: Zahl gold = aktiv, rot = ausgeschaltet | HotM, HotF | SH | fehlt | Perk-Lore (ENABLED / DISABLED; HotF per Dump prüfen) | S |
| S7 | Tuning: Punkte je Stat „34“; freie Punkte „3“ auf dem Tuning-Item | „Stats Tuning“, Thaumaturgy (Slot 51) | SH+SB | teilweise: Punkte je Stat seit 1.56.10 (`gui/SlotText.tuning`, `board/MenuData.tuningPointsOf`); freie Punkte fehlen (Wert: `MenuData.tuningPoints`) | Menü-Lore „Stat has: N points“, „Unassigned Points“ | S |
| S8 | Trank-Stufe „8“ | Tränke überall | SH+SB | fehlt | NBT? `potion_level` | S |
| S9 | New-Year-Cake-Jahr „412“ | Cakes, Cake Bag | SH+SB | fehlt | NBT? `new_years_cake` | S |
| S10 | Sterne als Zahl „7“ (Crimson, Dungeon-Items, Angeln, Umhänge) | Items mit Sternen | SH | fehlt | NBT `upgrade_level` (liest `PriceTooltip.stars` schon) | S |
| S11 | ~~Kuudra-Key-Stufe~~ | – | – | gestrichen 28.11. (kein Kuudra) | – | – |
| S12 | ~~Rancher's-Boots-Speed~~ | – | – | gestrichen 28.11. (benutzt man nicht mehr) | – | – |
| S13 | Evolving Item: Stunden „212h“ | Bottle of Jyrre, Truffle, Moby-Duck, Discrite, Training Weights | SH+SB | fehlt | NBT? wie T15 | S |
| S14 | Prehistoric Egg: Blöcke „12k“ | Prehistoric Egg | SB | fehlt | NBT? `blocks_walked` | S |
| S15 | Bestiary-Stufe je Familie „12“ | „Bestiary“ + Insel-Seiten | SH+SB | fehlt | Name (römisch) – Dump | S |
| S16 | Crop-Milestone-Stufe „28“ | „Crop Milestones“ | SH+SB | fehlt | Name / Lore – Dump | S |
| S17 | Upgrade-Stufe „7“ | „Crop Upgrades“, „Composter Upgrades“, Greenhouse-Upgrades | SH+SB | fehlt | Name / Lore – Dump | S |
| S18 | Chip-Stufe „3“ | Chip-Menü (Garden) | SB | fehlt | Dump | S |
| S19 | Stufe der Account-/Profil-Upgrades „4“ | „Community Shop“ | SB | fehlt | Dump | S |
| S20 | Essence-Shop: Upgrade-Stufe „3“; eigener Stand „8.2k“ auf dem Essence-Item | Essence-Shops, „Your Essence“ | SB | fehlt | Menü-Lore – Dump | S |
| S21 | SkyBlock-Level „312“ auf dem Leveling-Item | „SkyBlock Menu“ | SB | fehlt (Wert steht auf dem Board, `tab:level`) | Tab „SB Level“ / Lore | S |
| S22 | Guide-Fortschritt je Kategorie „62“ (%) | „SkyBlock Guide“ | SB | fehlt | Menü-Lore – Dump | S |
| S23 | Shard-/Attribut-Stufe „4“ | „Attribute Menu“ (`/am`), „Hunting Box“ | SH+SB | fehlt | Name / Lore – Dump | S |
| S24 | Power Stone: gelernt ✔ / fehlt ✖ | „Power Stones Guide“ | SB | fehlt | Menü-Lore – Dump | S |
| S25 | Accessory Power je Accessory „+16“ | „Accessory Bag“ | SH | teilweise (`inventory/AccessoryPanel` zeigt es in der Liste) | Rarity → AP (`inventory/Accessories`) | S |
| S26 | Pet-Item als kleines Symbol (XP Share, Tier Boost) | „Pets“ | SH | fehlt | NBT? `petInfo.heldItem` | S |
| S27 | Vacuum: Pests im Beutel „23“ | Garden-Vacuum | SH | fehlt | Lore – Dump | S |
| S28 | Enchanting-XP als Zahl; XP je Superpairs-Karte in der Ecke | „Experimentation Table“, Superpairs | SH | fehlt (Löser da: `inventory/Experiments`) | Name / Lore der Karte | S |
| S29 | Glacite Powder als Zahl | „Fossil Excavator“ | SH | fehlt | Menü-Lore | S |
| S30 | Sack: Kurzname, Zahl der Pocket Sack-in-a-Sack, Marke „voll“ | „Sack of Sacks“, Sack-Menüs | SH | fehlt (`data/SackPanel` steht daneben) | Lore „Stored: x/y“, NBT? `sack_pss` | S |
| S31 | Echte Pfeilzahl „2,880“ statt 64 | Hotbar-Slot des Köchers | SB | teilweise (Zahl steht auf dem Board, „Quiver“) | `board/BoardTracker` | S |
| S32 | Pickonimbus: Rest-Blöcke als Balken | Pickonimbus 2000 | SB | teilweise (`inventory/SlotMarks.fuel` nur Drill) | NBT? `pickonimbus_durability` | S |
| S33 | Rote Marke: Werkzeug gehört in ein Toolkit | Inventar, Storage | SB | fehlt | Dump (Hunting / Farming Toolkit) | S |
| S34 | Contest-Eintrag in der Medaillenfarbe (Bronze, Silber, Gold …) | „Jacob's Farming Contests“, „Your Contests“ | SB | fehlt | Menü-Lore – Dump | S |
| S35 | Nische: Teleport-Pad-Nummer („Change Destination“), Harp-Tasten als Zahl, Bingo-Ziel-Rang | Private Island, Harp, Bingo | SH | fehlt | Name | je S |

## 3. Menü-Hervorhebungen und Menü-Infos

| # | Feature (was genau, Beispiel) | Wo genau (Menütitel) | SH / SB | SkyGlass | Datenquelle | Aufw. |
|---|---|---|---|---|---|---|
| M1 | Marken: fertige Commission grün; Bücher, die sich verbinden; bestes Fossil-Feld; Experimente; bestes CF-Upgrade + Stray; Strg+F dimmt | „Commissions“, „Anvil“, „Fossil Excavator“, „Experimentation Table“, „Chocolate Factory“, alle | SH+SB | vorhanden `inventory/SlotMarks`, `mining/FossilSolver`, `inventory/Experiments`, `events/ChocolateFactory`, `inventory/MenuSearch` | Menü-Lore | – |
| M2 | Panels neben Menüs: Reforge-Liste, Accessory Power, Sacks, Museum (fehlende), Minion (nächste Stufe), Truhen-Wert, Kuudra-Truhe, Composter, Besucher, Hunting Box, beste Shop-Angebote | je ihr Menü | SH+SB | vorhanden `inventory/ReforgeHelper`, `AccessoryPanel`, `data/SackPanel`, `data/Museum`, `inventory/MinionCard`, `data/ChestValue`, `dungeon/RewardChest`, `garden/ComposterCard`, `garden/Visitors`, `foraging/HuntingBox`, `inventory/ShopValue` | diverse | – |
| M3 | Tuning-Vorlagen: gewählte gerahmt, Stats der Vorlage im Tooltip | „Stats Tuning“ | SH | fehlt | Menü-Lore – Dump | S |
| M4 | Gewählte Power gerahmt, Favoriten (Shift-Klick) mit Stern, Tuning-Stats lesbar | „Accessory Bag Thaumaturgy“ | SH | teilweise (`board/MenuData.thaumaturgy` kennt „Power is selected!“) | Menü-Lore; SH-REPO `MaxwellPowers.json` | S |
| M5 | Warnung, wenn zwei Bücher verschiedener Stufe kombiniert werden | „Anvil“ | SB | teilweise (`SlotMarks.anvil` rahmt gleiche) | NBT `enchantments` | S |
| M6 | Bestes Upgrade gelb, wenn nicht bezahlbar; das nächste bezahlbare grün | „Chocolate Factory“ | SB | teilweise `events/ChocolateFactory` | Menü-Lore „Cost“ | S |
| M7 | Hopper: „≈ 48k coins per day (NPC)“, „emptied 2d 4h ago“ | Minion-Menü | SH | teilweise `inventory/MinionCard` (nur nächste Stufe) | Hopper-Lore (Held Coins) + eigene Zeit – Dump | S |
| M8 | Shards, von denen genug zum Syphon da sind, gerahmt | „Hunting Box“ | SB | teilweise `foraging/HuntingBox` (Karte) | Lore „Syphon N shards to level up!“ | S |
| M9 | Fertige Museum-Kategorien grün | „Museum“ | SH | teilweise `data/Museum` (Liste der fehlenden) | Menü-Lore (Prozent) – Dump | S |
| M10 | Fehlende Power Stones gerahmt | „Power Stones Guide“ | SH+SB | fehlt | Menü-Lore – Dump | S |
| M11 | Nicht erledigte Aufgaben gerahmt | „SkyBlock Guide“, „Ways to gain SkyBlock XP“ + Unterseiten | SH+SB | fehlt | Menü-Lore – Dump | S |
| M12 | Fertige Familien mit Goldrahmen, optional gedimmt | „Bestiary“ | SH | fehlt | Menü-Lore – Dump; NEU `bestiary.json` | S |
| M13 | Gewähltes Item gerahmt, „412,000 XP left ≈ 34 bosses“, rote Marke ohne Auswahl | Slayer-„RNG Meter“ | SH+SB | teilweise (`combat/SlayerHelper` zeigt den Stand auf der Session-Karte) | Menü-Lore – Dump | S |
| M14 | Nicht abgeholte Level-Belohnungen gerahmt | Slayer-Menü (Maddox), Boss-Seiten | SB | fehlt | Menü-Lore – Dump | S |
| M15 | Contests mit nicht abgeholter Belohnung gerahmt | „Jacob's Farming Contests“, „Your Contests“ | SH | fehlt | Menü-Lore – Dump | S |
| M16 | Je Crop: nötige Farming Fortune je Medaille, fehlende FF, Zeit | „Jacob's Farming Contests“ | SH | fehlt | Menü-Lore + eigene Crops/min (`garden/FarmingHud`) – Dump | M |
| M17 | Aktives Pet grün gerahmt | „Pets“ | SH | fehlt | NBT? `petInfo.active` / Lore – Dump | S |
| M18 | „Nicht klickbar“: Items, die hier nichts zu suchen haben, abgedunkelt; passende grün | NPC-Verkauf, Salvage, Trade, Accessory Bag, Sack of Sacks, Potion Bag, Fusion, Equipment, Rift-Transfer | SH | fehlt (Dimmen kann `inventory/MenuSearch`) | SH-REPO `HideNotClickableItems.json` | M |
| M19 | Was du dir jetzt leisten kannst, gerahmt | alle NPC-Shops | SH | fehlt | Menü-Lore „Cost“ + Purse – Dump | S |
| M20 | Bezahlbare Upgrades grün, fertige gedimmt | Essence-Shops, Carnival-Shops | SH | fehlt | NEU `essenceshops.json`, `carnivalshops.json` – Dump | S |
| M21 | Hasen: gefunden / fehlt, Bedingung erfüllt grün / nicht rot, Resident- und Hotspot-Hasen der Insel | „Hoppity's Collection“ | SH | fehlt | Menü-Lore – Dump; NEU `hoppity.json` | S–M |
| M22 | Nicht gekaufte Items gerahmt; „Spent: 1.2B Chocolate“ | „Hoppity“-Shop, „Chocolate Shop“ | SH | fehlt | Menü-Lore – Dump | S |
| M23 | Je Insel „Eggs 12/15“ | „Fast Travel“ | SH | fehlt | SH-REPO `HoppityEggLocations.json` + eigene Zählung | M |
| M24 | Widget an = grün, aus = rot | „Widgets“ (`/tab`) | SH | fehlt | Menü-Lore – Dump | S |
| M25 | Ausgeschaltete Attribute markiert | „Attribute Menu“ | SH | fehlt | Menü-Lore – Dump | S |
| M26 | Plots nach Zustand gefärbt: Pests, Spray, aktueller, gesperrt; Kosten mit Bestand | „Configure Plots“ | SH | fehlt | Menü-Lore + Tab – Dump | S |
| M27 | Bezahlbares Upgrade gerahmt; Organic Matter / Fuel / Compost als Zahlen; Vorschau der neuen Werte | „Composter“, „Composter Upgrades“ | SH | teilweise `garden/ComposterCard` | Menü-Lore – Dump; `composter.json` | S–M |
| M28 | Balken bis Max, Durchschnitts-Milestone | „Crop Milestones“ | SH | fehlt | Menü-Lore + SH-REPO `Garden.json` – Dump | S |
| M29 | Seltene Belohnung markiert + Ablehnen gesperrt (Taste hebt auf); „Craftable!“ | Besucher-Menü | SH+SB | teilweise `garden/Visitors` | Menü-Lore + Rezepte | S–M |
| M30 | Fehlende Items zum Beitragen als Liste, beitragbares gerahmt | „City Project“ | SH | fehlt | Menü-Lore – Dump | S |
| M31 | Liste „jetzt craftbar“ aus Inventar + Sacks | „Craft Item“ | SH | teilweise (`inventory/RecipeView`: „You can make N now“ je Item) | Rezepte + `planner/Stock` | M |
| M32 | Quick Craft: selten gecraftete Items nur mit Strg+Klick | „Craft Item“ (Quick Crafting) | SH | fehlt | SH-REPO `QuickCraftableItems.json` | S |
| M33 | Wert je Rüstungs-Set | „Wardrobe“ | SH | fehlt (`sets/SetsOverlay`) | `data/ItemValue`; Ironman: NPC | S |
| M34 | Summe aller Trophy Fish | „Trophy Fishing“ (Odger) | SH | teilweise (`fishing/Trophies` liest das Menü) | Menü-Lore | S |
| M35 | Lobby-Füllstand farbig („54/80“) | „SkyBlock Hub Selector“ | SH | fehlt | Menü-Lore – Dump | S |
| M36 | Offene Punkte gerahmt | „Rift Guide“ | SH | fehlt | Menü-Lore – Dump; NEU `rift_guide.json` | S |
| M37 | Richtiger Knopf gerahmt, Farbe genannt | Kloon-„Hacking“ (Rift) | SH | fehlt | Menü-Inhalt – Dump | S |
| M38 | Erntereif / Wasser reicht: grün | Greenhouse-Menüs | SH | fehlt | Menü-Lore – Dump | S–M |
| M39 | DNA Analyser: Lösung markiert | Garden, Secret Lab | SH | fehlt | Menü-Inhalt – Dump | M |
| M40 | Beacon-Tuner: nötige Klicks je Regler | „Tune Frequency“ (Moonglade) | SH+SB | fehlt | Menü-Lore („Current color / pitch / speed“) – Dump | M |
| M41 | Fusion: Ergebnis und Bedarf, Wiederholen per Taste | Shard-Fusion-Menü | SH | fehlt | Menü-Lore – Dump | M |
| M42 | Ausrüstung (4 Slots) neben dem Inventar | eigenes Inventar | SB | teilweise (`sets/EquipmentOverlay` nur im Equipment-Menü) | gemerkte Equipment-Seite | S–M |
| M43 | Plot-Raster neben dem Inventar: Pest-Plots markiert, Klick = `/tp` | eigenes Inventar auf dem Garden | SB | teilweise (`/sg pests`, Board „Infested plots“) | Tab-Widget Pests | M |
| M44 | Bestes Angebot im Bits-Shop gerahmt | „Community Shop“ | SB | teilweise (`inventory/ShopValue`: Karte, aus) | wie T7 | S |
| M45 | Teurer Inferno-Fuel: Aufheben / Tauschen gesperrt | Inferno-Minion-Menü | SH | fehlt | SH-REPO `InfernoMinionFuels.json` | S |
| M46 | Knopf „aus dem Sack holen“ (1 Klick = 1 Befehl) | Forge-Rezept, „Fossil Excavator“, Besucher | SH | fehlt | `data/Sacks` | S |
| M47 | Events: Raffle-Aufgaben / -Preise rot / grün; Cake Bag: fehlende Jahre als Liste | „Century Raffle“, „New Year Cake Bag“ | SH+SB | fehlt | Menü-Lore, NBT? wie S9 – Dump | S |
| M48 | Nische: Beacon-Power + aktiver Effekt, Coral-Fish-Liste, Oringo-Pet im Kalender, Supercraft-Mengen, Crops statt Tools im Farming Toolkit | je ihr Menü | SH | fehlt | Menü-Lore | je S |

## 4. Chat

Regel 4 bleibt: SkyGlass schreibt keine eigenen Zeilen. Hier werden vorhandene Zeilen gekürzt, ergänzt oder ausgeblendet; wo SH/SB
eine neue Zeile schreiben, steht „als Einblendung“.

| # | Feature (was genau, Beispiel) | Wo genau | SH / SB | SkyGlass | Datenquelle | Aufw. |
|---|---|---|---|---|---|---|
| C1 | Reward-Blöcke in einer Zeile (Powder, Loot, Tree Gift, Commission, Bestiary), gleiche Zeilen mit Zähler „(3)“, Stash in einer Zeile | Chat | SH | vorhanden `chat/ChatBlocks`, `chat/ChatPipeline` | Chat | – |
| C2 | Ausgeblendet: Lobby-Joins, Watchdog, Warp, Ability / Mana, Combo, Freunde / Gilde, Heal, Autopet, Pads, Sky Mall / Lottery / Beekeeper, Dungeon Breaker, Werbung | Chat | SH+SB | vorhanden `chat/ChatFilter` | Chat | – |
| C3 | „[Sacks] +12 items“ mit Wert; Strg+Klick kopiert; [Go] auf Koordinaten; Kanal-Tabs; Tab-Vorschläge (`/warp`, `/visit`, `/call`, `/p`, `/gfs`) | Chat | SH+SB | vorhanden `track/Tracker`, `chat/GlassChat`, `chat/ChatSuggest` | Chat | – |
| C4 | Kompakte Fang-Zeilen, Tree Gift in einer Zeile, Sweep Details weg, Leichen-Profit | Chat | SH+SB | vorhanden `fishing/FishingChat`, `foraging/Foraging`, `mining/CorpseProfit` | Chat | – |
| C5 | Spieler-Zeilen: Level ohne Klammern „312“, Name in der Level-Farbe, Rang-Präfix weg | All, Party, Guild, privat | SH | fehlt | Chat; Formate: SH-REPO `regexesModern.json` | S–M |
| C6 | Teile der Spieler-Zeile umstellen / ausblenden (Level, Emblem, Gilden-Rang, Insel-Rang, Faction, Guest) | Chat | SH | fehlt | Chat | M |
| C7 | Zeichen am Namen: ♲ Ironman, Ⓑ Bingo, Faction | Chat | SH | fehlt | Tab-Liste (Namen mit Zeichen) | S |
| C8 | Seltenheit im Pet-Drop: „PET DROP! Legendary Scatha“ | Chat | SH | fehlt | Farbe des Namens in der Zeile | S |
| C9 | Name des Enchants in Rare-Drop-Zeilen mit Buch | Chat | SH | fehlt | Chat | S |
| C10 | Coins gekürzt: „1.2M coins“ | Chat | SH | fehlt | Chat | S |
| C11 | SkyBlock-XP-Gewinn „+5 SkyBlock XP · Museum“ – als Einblendung (`LuckShow.line`), nicht als Chatzeile | Action Bar | SH+SB | fehlt | Action Bar | S |
| C12 | Trank-Zeilen kompakt („Speed VIII · 48:00“) | Chat | SH | fehlt | Chat | S |
| C13 | Mehr ausblenden: Tode anderer (außer nahe), `/show`, Implosion, Molten Wave, Spirit Sceptre, Rare-Crop-Zeilen | Chat | SH+SB | fehlt | Chat | S |
| C14 | Hub-Lärm: MVP-Joins, Loot Boxes, Turniere, leere Zeilen, Willkommen, Fire-Sale-Erinnerung, Winter-Geschenke, Reward-Bundle | Chat | SH | teilweise (`chat/ChatFilter`: Lobby-Joins) | Chat; SH-REPO `regexesModern.json` | S |
| C15 | Garden: Besucher-Gerede weg (außer Beth, Maeve, Spaceman), Besucher-Abschluss kompakt, Pest-Spawn kompakt, „no Pests“, Kernels, Jacob-Claim kompakt | Chat | SH | fehlt | Chat | S |
| C16 | Slayer: schlechte Drops weg, RNG-Meter-Zeile weg (wenn ein Item gewählt ist), falscher Dolch, Hellion-Schild, Miniboss-Spawn | Chat | SH+SB | fehlt | Chat | S |
| C17 | Diana: Burrow-Ketten, Federn, Coins, „You dug out …“ weg | Chat | SH | fehlt | Chat | S |
| C18 | Trophy Fish: Zähler „(7.)“ + Summe am Ende, Bronze- / Silber-Duplikate weg, Double Hook in derselben Zeile | Chat | SH | teilweise `fishing/FishingChat` | Chat | S |
| C19 | Foraging / Hunting: Agatha- / Starlyn-Contest kompakt, „unmineable tree“, doppelte Shard-Zeilen, Critter-Capture-Spam | Chat | SH+SB | teilweise `foraging/Foraging` | Chat | S |
| C20 | Chocolate Factory: Upgrade- / Beförderungs-Zeilen weg, Hitman „Claim All“ kompakt | Chat | SH | teilweise `events/Hoppity` | Chat | S |
| C21 | Powder: echte Menge dazu „Gemstone Powder x1,944 (x3,888)“, Aufschlüsselung im Hover | Chat | SH | fehlt | Chat + aktive Multiplikatoren | S–M |
| C22 | Experiment-Belohnungen kompakt; Profit je Excavation in der vorhandenen Zeile | Chat | SH | fehlt | Chat | S |
| C23 | Eigene Regeln: Regex → ausblenden, ersetzen, Titel, Ton | Einstellungen `/sg` | SB | fehlt | – | M |
| C24 | Markierte Spieler im Chat hervorheben; Wörter-Sperrliste graut Zeilen aus | Chat | SH | fehlt | – | S |
| C25 | Tab-Vorschläge: `/show`, `/viewstash`, `/chapters`, RNG Meter, `/pv` | Chat-Eingabe | SH+SB | teilweise `chat/ChatSuggest` | – | S |
| C26 | Nische: Dark-Auction-Gewinnzeile mit Item, „Insel öffnet in …“ bei gesperrter Saison, Contest-Bilanz (Blocks/s, FF-Gewinn) | Chat | SH | fehlt | Chat | je S |

## 5. Tab- und Scoreboard-Werte

| # | Feature (was genau, Beispiel) | Wo genau | SH / SB | SkyGlass | Datenquelle | Aufw. |
|---|---|---|---|---|---|---|
| B1 | Allgemein: Insel, Spieler, Profil (♲), Bank, Soulflow, Cookie, Quiver, Power + AP, Tuning je Stat „Strength +34 · 34 pts“, „Free points 3“, Party, Mayor + Minister + Perks + Countdown | Board | SH | vorhanden `board/BoardInfo`, `board/Mayor` | Scoreboard, Tab, Menüs, API `election` | – |
| B2 | Je Tätigkeit: HotM, Powder, Forge, Pickaxe, Event, Cold, Mineshaft-Pity, Slayer-Mathe, Garden (Level, Pests, Spray, Jacob, Besucher, Milestone), Fishing, End, Crimson, Rift, Events, Session | Board | SH | vorhanden `board/BoardModules`, `board/BoardEvents` | Scoreboard + Tab-Widgets | – |
| B3 | Gewinne „+250“, Raten je Stunde, SkyBlock-Level, Pet | Board | SH | vorhanden `board/BoardTracker`, `board/BoardLayout` | Scoreboard, Tab | – |
| B4 | Tab-Liste als Glas-Karten, Server-Fußzeile abschaltbar | Tab | SH (Compact Tab List) + SB (Fancy Tab) | vorhanden `gui/GlassTab` | Tab | – |
| B5 | Effekte: „God Potion 11h 32m“, „Effects 12“, orange unter 10 min | Board (Block „Account“) | SH + SB (Effekte aus dem Footer) | vorhanden `board/Effects` (1.56.20; Footer-Text noch per Board-Dump prüfen) | Tab-Footer „Active Effects“ – Board-Dump | – |
| B6 | Buff des Tages: „Sky Mall: +100 Mining Speed“, „Lottery: …“ | Board (Mining- / Foraging-Block) | SH | vorhanden `board/DailyBuff` (1.56.13) | Chat „New buff: …“ | – |
| B7 | Skill: Überlauf-Stufe („Mining 63“) und ETA bis zur nächsten | Board „Next level“ | SH | teilweise (`sk:eta` in `board/BoardModules`) | API `resources/skyblock/skills` / NEU `leveling.json` | S–M |
| B8 | Crop Milestone: „Wheat 28 · 62% · 1h 12m“ | Board (Garden) | SH+SB | teilweise (`g:ms` zeigt die Stufe) | Tab-Widget + SH-REPO `Garden.json` + eigene Rate | S–M |
| B9 | Garden-Level über dem Maximum (Überlauf) | Board (Garden) | SH | teilweise (`g:lvl`) | NEU `garden.json` | S |
| B10 | Pests: Cooldown / Zeit seit dem letzten, Bonus Pest Chance; Composter: Organic Matter, Fuel, Zeit | Board (Garden) | SH | teilweise (`g:pests`, `g:spray`) | Tab-Widgets Pests / Composter – Board-Dump | S |
| B11 | Pest Traps: voll / kein Köder | Board (Garden) | SH | fehlt | Tab-Widget – Board-Dump | S |
| B12 | Bits: „Available 12,400“; Warnung bei 0 | Board „Purse, bits“ | SH | fehlt | Tab / „SkyBlock Menu“ – Dump | S |
| B13 | Datum: Monat in Jahreszeit-Farbe, SkyBlock-Jahr dazu | Board „Time and place“ | SH | teilweise: Datum da (`board/BoardParser`; `board/SkyCalendar` rechnet das Jahr), Farbe / Jahr auf dem Board prüfen | – | S |
| B14 | Spielerliste: Sortierung (SB-Level, Name, Ironman zuerst, Party / Freunde / Gilde zuerst); Rang-Farbe, Emblem, Level ausblenden | Tab | SH (+ SB: alphabetisch) | fehlt | Tab | S–M |
| B15 | Fire-Sale-Werbung im Tab weg | Tab | SH | fehlt | Tab – Board-Dump | S |
| B16 | Event-Werte aus dem Tab als Zeilen (Primal Fear, Carnival, Jerry …) | Board (Events) | SH | teilweise `board/BoardEvents` | Tab – Board-Dump je Event | S |
| B17 | Rift: Zeit in % des Maximums, Motes der Session | Board (Rift) | SH | teilweise (`ev:rift:time`, `r:motes`) | Scoreboard | S |
| B18 | RNG Meter: „Judgement Core 62% · 34 bosses“ | Board (Slayer) | SH | teilweise (Session-Karte in `combat/SlayerHelper`) | Chat „RNG Meter“ + M13 | S |
| B19 | Beliebige Tab-Widgets als Zeilen (Bestiary, Trapper, Stats) | Board „Tab list info“, „Stat lines“ | SH | vorhanden / teilweise (`board/TabInfo`; Auswahl je Widget fehlt) | Tab | S |

## Nur Bazaar / Auction House (Ironman: egal)

Bazaar: Order-Status-Symbole, Order-Tracker im Tooltip, Reorder-Menge kopieren, „max“ / Schnellmengen, beste Verkaufsart, Materialien
fürs Craften einkaufen, Tageslimit, Max-Items mit Purse, „By:“-Zeile und Handelspartner ausblenden, Preis-Webseite · AH: eigene
Auktionen färben, Outbid-Warnung, Underbid-Preis kopieren, Preisvergleich / BIN unter Schnitt, Coflnet-Suche, Fancy AH, fehlende Cakes
im AH · dazu Besucher- / Minion- / Power-Stone-Einkauf im Bazaar, Supercraft-Überzahl-Schutz, Trade-Wert.

## Bewusst nicht in den Tabellen

- **Dungeons** (Wunsch des Besitzers): Item-Qualität / Floor-Tier im Tooltip und als Zahl, Kopf-Floor, Master-Skull- / -Star-Stufe,
  Catacombs-Klassenstufe, Party-Finder-Zahlen und -Farben, Croesus-Markierungen und -Profit, leere Bonzo-Maske, Salvage- / Verkaufs-Marken.
- **HUD-Karten und Welt-Overlays:** alle Tracker, Displays, Wegpunkte, Highlights in der Welt (stehen in `docs/GAP-LIST.md`).
- **Nie:** Shift-Klick-Umdeutung (Equipment, Brewing), Party-Befehle auf fremde Nachrichten, mehrere Befehle auf eine Taste.
  **Neue Chatzeilen** (Regel 4): „Click to call Maddox / Trevor / Mismyla“, `/gfs`-Zeile nach Supercraft – höchstens als Knopf im Menü.
- **Fremder Dienst:** Chat-Übersetzer, Farming-Leaderboards (elitebot), Ei- / Kristall-Wegpunkte per Websocket.
