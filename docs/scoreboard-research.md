# SkyGlass Scoreboard v2 — Recherche-Notizen

Stand der Quellen: SkyHanni (nur Formate/Fakten gelesen, kein Code kopiert), SkyHanni-Repo-Konstanten, Hypixel-Wiki-Suchtreffer.
Alles hier ist *Planungsgrundlage*; Formate die nicht aus einer Quelle belegt sind, stehen unter "UNSICHER" und werden tolerant geparst.

## 0. Datenquellen im Client (was die Mod überhaupt sehen kann)

| Quelle | Inhalt | Zugriff |
|---|---|---|
| Sidebar (Scoreboard) | Datum/Uhrzeit, Ort (⏣/ф), Purse/Piggy, Bits, Motes, Copper, Sowdust, Gems, North Stars, Pelts, Essence, Powder (᠅), Slayer-Quest, Events, Dungeon/Kuudra/Rift/Garden-Zeilen | `Scoreboard.getDisplayObjective` |
| Tab-Liste (Widgets) | "Header:" + eingerückte Zeilen. ~70 Widgets (Area, Server, Profile, SB Level, Bank, Interest, Pet, Stats, Skills, Powders, Commissions, Forges, Pickaxe Ability, Pests, Visitors, Composter, Crop Milestones, Jacob's Contest, Slayer, Trophy Fish, Frozen Corpses, Pity, Scrap, Salts, Whispers, Event, Election, Fire Sales, Daily Quests, Active Effects, Timers, Bestiary, Essence, Collection …) | `getListedOnlinePlayers` |
| Action Bar | Skill-XP-Gewinn `+12.3 Mining (45.6%)` bzw. `+12 Mining (123/1,000)`; Health/Defense/Mana | Fabric `ClientReceiveMessageEvents.GAME` (overlay=true) |
| Chat | Slayer start/complete/failed/cocoon, Powder-Kisten, Commission-Complete, Mining-Events, Jacob/Pest/Visitor, Dragon, Kuudra DOWN, … | `ClientReceiveMessageEvents.GAME` (overlay=false) |
| Boss-Bar | Mining-Events `EVENT RAFFLE ACTIVE IN <area> for 4:20`, `PASSIVE EVENT 2X POWDER RUNNING FOR 3:10` | optional (Tab-Widget "Event:" deckt das meist ab) |
| Inventar-Menü | HotM-Herz (Tier/XP), Garden-Desk (Level), Skills-Menü — nur wenn der Spieler es öffnet | Screen-Hook, tolerant |
| Eigene Zähler | Gewinn-Deltas, Session-Zeit, XP/h, Powder/h, Kills | Mod-intern |

Wichtig: Es gibt **keine** Hypixel-API im Client. Alles, was nicht auf Sidebar/Tab/Chat/ActionBar/Menü steht, kann nur über Eigenzähler oder manuelle Eingabe kommen.

## 1. Echte Sidebar-Formate (aus SkyHanni ScoreboardPattern, ungefärbte Form)

- Datum: `Early Spring 13th` | Zeit: `8:50am ☀`/`☽` (auch ⚡ ☔ für Gewitter/Regen) | Lobby: `11/15/24 m10DH`
- Ort: `⏣ Village` bzw. `ф Wizard Tower` (Rift)
- `Purse: 1,234` / `Piggy: 1,234`, `Bits: 4,320`, `Motes: 137,242`, `Copper: 3,416`, `Sowdust: 30,210,307` (+ gekürzt `6.5k (+912)`), `Gems: 350`, `North Stars: 1,539`, `Pelts: 160`, `Dragon Essence: 2,442`
- Powder: `᠅ Mithril Powder: 35,448` (Zeichen U+1805, im Test gegen die SkyHanni-Daten bestätigt) | `᠅ Gemstone Powder: …` | `᠅ Glacite Powder: …` (ältere Form: ohne „Powder“: `᠅ Mithril: 35,448`)
- Cold: `Cold: -12❄` | Heat: `Heat: 42♨` oder `IMMUNE`
- Slayer: `Slayer Quest` / `Revenant Horror V` / `(120/500) Combat XP` oder `Kills: …` / `Slay the boss!` / `Boss slain!`
- Mining-Events: `Event: RAFFLE` + `Zone: Goblin Burrows` + `Tickets: 8 (17.4%)` + `Pool: 46`; `Event: MITHRIL GOURMAND` + `Remaining: 80 Tasty Mithril` + `Your Tasty Mithril: 70 (+70)`; `Event: GOBLIN RAID` + `Remaining: 3 goblins` + `Your kills: 85 ☠`; `Nearby Players: 5 MAX` (Better Together); `Wind Compass` (Gone with the Wind); `Event Bonus: +4⸕` (Fortunate Freezing); `Fossil Dust: 3,281 (+1)`
- Mineshaft: `Not started...`
- Garden: `Plot - 3`, `The Garden ⚠ x3` (Pests), `Cleanup: 0.3%`, `Pasting: 41.9%`, `Locked`, `GOLD medals: 111` / `SILVER` / `BRONZE`, `Jacob's Contest` (+ Crop-Zeile `○ Wheat 1,234 (#12)`), Visiting `✌ (9/20)`
- Dungeon: `Cleared: 45% (123)`, `Time Elapsed: 4m 12s`, `Keys: ■ ✓ ■ 2x`, Teamliste `[M] Name 7,361❤`, `Solo`, M7: `Power Dragon 497M`
- Kuudra: `Wave: 2 - 0:09`, `Tokens: 65`, `Submerges In: 01m 00s`, Ort `Kuudra's Hollow (T4)`
- End: `Dragon HP: 2,317,156 ❤`, `Protector HP: …`, `Your Damage: 439,753`
- Crimson/Magma: `Boss: 45%`, `Damage Soaked:`, `Kill the Magmas:` + `▎▎▎` Balken
- Rift: `Rift Dimension`, `Time Left: …`, `Hot Dog Contest` `Eaten: 2/50`, `Hay Eaten: 2,477/3,000`, `Clues: 0/8`, `Protestors handled: 5/7`, `Big damage in: 2m 59s`, `TIME SLICED!`, Blood-Effigy-Herzen `Effigies: ⧯⧯⧯⧯⧯⧯`
- Galatea: `Whispers: 17.5k (+50)`, `HOTF: 28k (+35)`, `Agatha's Contest 5m28s`, `Miria's Contest 0m35s`
- Events (Sidebar): `Traveling Zoo 43:41`, `New Year Event! 17:53`, `Spooky Festival 50:54`, `5th Anniversary 167:59:54`, `Century Raffle`, `Carnival 85:33:57` (+ Tokens/Fruits/Score/Catch Streak/Accuracy/Kills), Winter: `Event Start`, `Next Wave`, `Wave 5`, `Magma Cubes Left`, `Your Total Damage`
- Sonstiges: `Objective` / `Quest …`, `Queued: The Catacombs`, `Auto-closing in:`, `Starting in:`, `Instance Shutdown In:`, Dojo `Challenge/Difficulty/Points/Time`, Vote-Balken, `Flight Duration: 2:09:29`, `Redstone: 4%`, Safari `Captured Mobs: 14`
- Zeilen können „kaputt halb aktualisiert“ sein (z. B. `᠅ Gemstone` ohne Zahl) → müssen verworfen/ignoriert werden.

## 2. Echte Tab-Widget-Köpfe (ungefärbt; Unterzeilen sind eingerückt)

`Players (n)`, `Info`, `Area: X` / `Dungeon: X`, `Server: id`, `Gems: n`, `Fairy Souls: a/b`, `Profile: Name ♲Ⓑ☀`, `SB Level: [123] 45/100`, `Bank: 1.2B / 3M`, `Interest: 3h 20m (…)`, `Soulflow: n`, `Pet:` (+Zeilen), `Pet Training:`, `Kat:`, `Fire Sales: …`, `Election: …`, `Event: …` (+ ` Ends In: 27h` / ` Starts In: 7h`), `Skills: 28.9`, `Stats:`, `Guests (n)`, `Coop …`, `Minions: a/b`, `Island closes in:`, `North Stars: n`, `Collection:`, `Jacob's Contest: 19m left`, `Slayer:`, `Daily Quests:`, `Active Effects: (n)`, `Bestiary:`, `Essence:` (+ ` Gold: 1,234`), `Forges:`, `Timers:`, `Opened Rooms: n` (Dungeon), `Party:`, `Trapper:`, `Commissions:`, `Powders:` (+ ` Mithril: 99,918`, ` Gemstone: 37,670`, ` Glacite: …`), `Crystals:`, `Unclaimed chests: n`, `Thunder|Rain: …`, `Broodmother: …`, `Eyes placed: n`, `Protector: …`, `Dragon: (Type)`, `Volcano: Status`, `Barbarian|Mage Reputation:`, `Faction Quests:`, `Trophy Fish:`, `Good to know:` (Rift), `Shen: (…)`, `Advertisement:` (Rift/Barry), `Composter:`, `Garden Level: n`, `Copper:`, `Sowdust:`, `Pests:`, `Pest Traps: a/b`, `Full Traps: #1, #3`, `No Bait: …`, `Visitors: (n)`, `Crop Milestones:`, `Dungeons:` (Hub), `Puzzles: (n)`, `Frozen Corpses:`, `Scrap: a/b`, `Event Trackers:`, `Agatha's/Miria's Contest:`, `<Typ> Beacon: n Stacks`, `Salts:`, `<Typ> Whispers: n`, `Shard Traps`, `Starborn Temple:`, `Pity:` (Mineshaft: ` Glacite Mineshafts: 123/2,000`), `Pickaxe Ability:`.
Bekannte Unterzeilen-Formate: Stats ` Mining Speed: 1,234` (+ Spezial ` Mining Wisdom: ☯123`), Pests ` Alive: 3`, ` Plots: 3, 5`, ` Cooldown: 4m 12s | READY | MAX PESTS`, ` Spray: …`, ` Bonus Pest Chance: n`, Crop-Milestone ` Wheat 22: 54.3%` | ` Wheat 46: MAX`, Skill ` Mining 54: 12.3%` / ` Farming 60: MAX` / ` X: 123/1,000`, Bestiary ` Ghost 7: 123/450`, Mineshaft-Corpse ` Lapis: LOOTED`, Quests ` ✖ Name x3`/` ✔ Name`, Mining-Event ` Mining Event: Raffle` + ` Ends in: 12m`.
UNSICHER (kein Beleg im Quelltext, wird tolerant generisch geparst): Inhalt von `Commissions:` (vermutlich ` Mithril Miner: 45%` / `DONE`), `Forges:` (vermutlich ` 1) Refined Titanium: 3h 4m` / `EMPTY` / `Ready`), `Pickaxe Ability:` (vermutlich ` Mining Speed Boost: 12s` bzw. `READY`), `Visitors:` (Namenszeilen), `Composter:` (Organic Matter / Fuel / Time Left).

## 3. Chat-/ActionBar-Formate (belegt)

- Slayer: `SLAYER QUEST STARTED!`, `SLAYER QUEST COMPLETE!`, `SLAYER QUEST FAILED!`, `YOU COCOONED YOUR SLAYER BOSS`; Kill-Combo: `+20 Kill Combo +15☯ Combat Wisdom`, `Your Kill Combo has expired! You reached a 3 Kill Combo!`
- Action-Bar-Skill-XP: `+12.3 Mining (45.6%)` | `+12 Mining (123/1,000)`; Tab-Skills: ` Mining 54: 12.3%`
- Mining: `<Commission> Commission Complete! Visit the King to claim your rewards!`, `Your Pickaxe Ability cooldown was reduced…`, `You used your Pickobulus Pickaxe Ability!`, `COMPACT!`, Powder-Kisten `CHEST LOCKPICKED`, Rewards-Block mit `Gemstone Powder x1,234`, Mineshaft `WOW! You found a Glacite Mineshaft portal!`, Fossil `EXCAVATION COMPLETE`, `EXCAVATOR! You found a Suspicious Scrap!`, Golden/Diamond Goblin `has spawned!`, Cold-Reset `The warmth of the campfire reduced your Cold to 0!`, Crystal Nucleus `CRYSTAL FOUND (3/5)`, Mining-Events `<EVENT> STARTED!/ENDED!`
- Foraging: `<Tree> TREE 45%` (Action Bar), `TREE GIFT`, `You helped cut 12% of the Fig Tree`, Starlyn-Contest `You reached the Gold Bracket`
- Fishing: `It's a Double Hook!`, `GOOD CATCH! You caught 1,234 Coins!`, Golden Fish `You spot a Golden Fish surface from beneath the lava!`, Totem `Remaining: 3m 12s` (Hologramm)
- Garden: `Pest has appeared in Plot - 5!`, `PEST! 3 Pests have spawned in Plot - 2!`, `There are not any Pests on your Garden right now!`, Jacob `[NPC] Jacob: You collected 12,345 items! PERSONAL BEST!`, Visitor/Garden-XP `+120 Garden Experience`
- Dragon (End): `The Superior Dragon has spawned!`, `…DRAGON DOWN!`, `You placed a Summoning Eye! (3/8)`
- Dungeon: `The Catacombs (F7)` im Ort, `Master Mode`, `Time Elapsed: 4m 12s`, `KUUDRA DOWN!`

## 4. Konstanten (SkyHanni-Repo, Fakten)

Slayer (Boss-XP pro Tier, = Slayer-XP beim Töten): REV/TARA 5/25/100/500/1500; SVEN/VOID 5/25/100/500; INFERNO 5/25/100/500; VAMPIRE 10/25/60/120/160.
Spawnkosten (Coins) Tier I–V: REV/TARA 2k/7.5k/20k/50k/100k; SVEN/VOID 2k/7.5k/20k/50k; INFERNO 10k/25k/60k/150k; VAMPIRE 2k/4k/5k/7k/10k.
Mobs/Combat-XP je Gebiet liegen in `Slayer.json` (Graveyard Zombie 5, Crypt Ghoul 49, Splitter Spider …), Mini-Bosse (Tier 3+): Sycophant 855, Champion 1342, Deformed 1627, Atoned 1626/1974 …
Combat-Wisdom-Multiplikatoren: Habanero Tactics 2.5 %/Level, Mayor-Perks (Moar Skillz/Work Smarter ×1.5), Aatrox ×1.25.
Garden: Garden-XP-Level [0,70,70,140,240,600,1500,2000,2500,3000,10000×5], Crop-Milestones je Crop (Tabelle), Hoe-XP-Levels, Pest-Raredrops, Jacob-Bests.

## 5. Skill für Skill (was das Board je Skill zeigt, woher die Daten kommen)

| Skill | Wo/Grind | Zeilen (Quelle) | Rechnungen |
|---|---|---|---|
| **Mining** | Gold Mine/Deep Caverns (nur Skill-XP), Dwarven Mines (Commissions, Powder, Forge, Mining-Events, Glacite Tunnels + Cold), Crystal Hollows (Heat, Nucleus, Gemstone-Powder), Mineshaft (Pity/Corpses/Scrap) | Sidebar: ᠅ Powder, Cold, Heat, Event-Block; Tab: `Powders:`, `Commissions:`, `Forges:`, `Pickaxe Ability:`, `Pity:`, `Frozen Corpses:`, `Scrap:`, `Mining Event:`; Stats-Widget (Mining Speed/Fortune, Breaking Power, Pristine, Cold Resistance, Gemstone/Ore/Dwarven Metal Fortune); HotM aus Menü | Powder +/h und Session-Gewinn; HotM: XP bis Tier 10, ≈ Commissions bis nächstes Tier (400 XP/Commission ab HotM 3, Wiki-Stand 0.19.3; erste 4 pro Tag +900); Cold-Balken (0–100); Skill-%/h + Zeit bis Level |
| **Farming** | Garden (Plot, Pests, Visitors, Composter, Jacob's Contest, Milestones, Level), Farming Islands/Barn | Sidebar: `Plot - N`, Pests `x3`, Medals, Copper/Sowdust, Jacob-Contest-Zeilen; Tab: `Pests:` (Alive/Cooldown/Plots), `Spray:`, `Visitors: (n)`, `Composter:`, `Crop Milestones:`, `Garden Level:`, `Jacob's Contest: 19m left`, Stats (Farming Fortune, Bonus Pest Chance, `<Crop> Fortune`) | Contest: gesammelt/h + Platz; Pest-Cooldown; nächster Milestone-% ; Skill-%/h |
| **Foraging** | The Park, Galatea/Moonglade Marsh, Torrhus Canyon | Sidebar: `Whispers`, `HOTF`, Agatha-/Miria-Contest; Tab: `<Typ> Beacon: n Stacks`, `<Typ> Whispers`, `Salts:`, `Shard Traps`, Stats (Foraging Fortune, Sweep, Timber); Actionbar `FIG TREE 45%` | Whispers/h, Baum-Fortschritt-Balken, Skill-%/h |
| **Fishing** | Hub-Wasser, Backwater Bayou, Lotus Atoll, Crimson Isle (Lava), Spider's Den, Park, Jerry's Workshop | Tab: Stats (Fishing Speed, Sea Creature Chance, Treasure/Trophy Chance, Double Hook Chance), `Trophy Fish:`, `Island closes in:` (Jerry), `Event:`; Chat: Double Hook, Golden Fish; Totem-Hologramm | Doppel-Haken-Zähler, Skill-%/h, Golden-Fish-Hinweis |
| **Combat** | Slayer (Hub/Park/Spider/End/Crimson/Rift), End (Drachen, Protector, Eyes), Crimson (Magma-Boss, Reputation, Vanquisher, Volcano), Spider's Den (Broodmother), Kuudra, Dungeons | Sidebar: Slayer-Block, `Dragon HP`, `Your Damage`, `Boss: 45%`, Wave/Tokens; Tab: `Slayer:`, `Bestiary:`, `Broodmother`, `Eyes placed`, `Protector`, `Dragon`, `Volcano`, `<Faction> Reputation:`, `Dungeon Stats` | **Slayer-Rechnung** (siehe unten), Kills/Min, Bosse/h, Coins/Boss, Dragon-Schaden |
| **Enchanting** | Experimentation Table, Bottle XP | nur Skill-XP (Actionbar) | Skill-%/h |
| **Alchemy** | Brewing | nur Skill-XP | Skill-%/h |
| **Carpentry** | Carpentry-Menü | nur Skill-XP | Skill-%/h |
| **Runecrafting** | Runen | nur Skill-XP | Skill-%/h |
| **Social** | Visiting (Sidebar `✌ (9/20)`), Gifts | nur Skill-XP | Skill-%/h |
| **Taming** | Pets | Tab `Pet:` / `Pet Training:`, Skill-XP | Skill-%/h |
| **Hunting** | Galatea/Bayou/Lotus/Torrhus (Shards, Salts, Hunting Box) | Tab `Salts:`, `Shard Traps`, Stats (Hunting Fortune/Wisdom, Tracking), Chat (`caught`, `Hunting Box`) | Skill-%/h, Salt-Zeit |

## 6. Insel für Insel (Kontext-Engine → welche Module)

Insel-Erkennung: Tab `Area: <Name>` bzw. `Dungeon: <Name>` (zuverlässigste Quelle); Fallback: Sidebar-Ort + Titel (`THE RIFT`).
Tag-Gruppen aus SkyHanni: `ADVANCED_MINING` (Dwarven Mines, Mineshaft, Crystal Hollows), `NORMAL_MINING` (Gold Mine, Deep Caverns), `IS_COLD` (Dwarven Mines, Mineshaft, Safari), `FORAGING` (Galatea, Torrhus, Park), `FISHING_HOTSPOT` (Bayou, Lotus, Hub, Park, Crimson, Winter, Spider, Torrhus), `CONTESTS_SHOWN` (Garden, Hub, Farming Islands), `HAS_OWN_PESTS` (Garden, Torrhus).

| Insel (Area) | Module |
|---|---|
| Hub / Village | Währungen, Slayer (Zombie/Spider/Wolf), Fishing, Jacob-Zeit, Event/Mayor, Skill |
| Private Island | Währungen, Minions (`Minions: a/b`), Gäste, Skill |
| Garden | Garden-Modul (Plot/Pests/Visitors/Composter/Jacob/Milestones/Level), Farming-Stats, Skill |
| The Farming Islands (Barn, Mushroom Desert) | Garden-Light (Jacob-Zeit), Slayer (Spider), Skill |
| Gold Mine, Deep Caverns | Mining-Skill-XP, Slayer (Zombie in Graveyard? nein), Fortune-Stats |
| Dwarven Mines (+ Glacite Tunnels, Base Camp, Great Glacite Lake) | Mining-Modul voll (Powder, HotM, Commissions, Forge, Pickaxe, Events, Cold, Pity/Corpses/Scrap in Tunnels) |
| Crystal Hollows | Mining-Modul (Powder, Heat, HotM, Commissions, Forge, Pickaxe, Events, Nucleus-Crystals `Crystals:`) |
| Mineshaft | Mining-Modul + Corpses + Cold + Pity |
| Spider's Den | Slayer (Spider), Broodmother, Fishing (Hotspots), Combat-Stats |
| The End | Slayer (Enderman), Dragon-HP/-Damage, Protector, Eyes placed, Combat-Stats |
| Crimson Isle | Slayer (Blaze), Faction-Reputation, Volcano, Magma-Boss, Kuudra-Quest, Fishing (Lava), Trophy Fish |
| Kuudra's Hollow | Kuudra: Wave, Tokens, Submerges, Tier |
| Dungeon Hub | `Dungeons:`-Fortschritt, Party |
| Catacombs (Dungeon) | Floor, Zeit, Cleared %, Keys, Team + Dungeon Stats |
| Jerry's Workshop | `Island closes in:`, Fishing, Winter-Event-Zeilen |
| The Park | Foraging (Beacon, Tree, Whispers), Slayer (Wolf), Fishing |
| Galatea (Moonglade Marsh) | Foraging voll (Whispers, HOTF, Contests, Beacon), Hunting (Salts, Shard Traps) |
| Torrhus Canyon | Foraging + Hunting + Pests (eigene Pests) |
| Backwater Bayou / Lotus Atoll | Fishing voll (Stats, Trophy Fish, Hotspot), Hunting |
| The Rift | Rift-Modul (Time Left, Motes, Effigies, Quest-Zeilen, Good to know), Vampire-Slayer |
| Dark Auction | Event-Zeilen (`Current Item:`) |
| Critter Safari | Captured Mobs |

## 7. Slayer-Rechnung (nur bei aktiver Quest — Sidebar `Slayer Quest` — und im Rift analog)

Eingabe (Sidebar): Boss+Tier (`Revenant Horror V`), Status `(cur/max) Combat XP` | `Slay the boss!` | `Boss slain!`.
Konstanten: Slayer-XP/Boss (Tier I–V): REV/TARA 5/25/100/500/1500; SVEN/VOID/INFERNO 5/25/100/500; VAMPIRE 10/25/60/120/160. Spawnkosten (Coins) siehe oben. Level-Schwellen (kumulierte Slayer-XP): Zombie 5/15/200/1k/5k/20k/100k/400k/1M; Spider 5/25/200/1k/5k/20k/100k/400k/1M (Wiki-Angaben schwanken: LVL1 5 oder 10); Wolf/Enderman/Blaze 10/30/250/1.5k/5k/20k/100k/400k/1M; Vampire 20/75/240/840/2.4k (LVL 1–5).
Berechnet:
1. **Rest-Combat-XP** = max − cur; **Kills übrig** = ⌈Rest / Ø-XP-pro-Kill⌉, Ø aus den beobachteten Sprüngen der Fortschrittszeile (funktioniert mit jedem Wisdom/Mayor/Pet-Bonus, keine Mob-Tabelle nötig).
2. **Kills/Min** aus Zeitstempeln der Sprünge → **Zeit bis Boss**.
3. **Boss-Phase**: Timer seit `Slay the boss!`, danach `Boss slain!` → Kill-Zeit; Session: Bosse, Ø-Zeit pro Quest (Start→Kill), Bosse/h, Coins pro Boss (Spawnkosten) und Slayer-XP/h.
4. **Level**: Gesamt-XP unbekannt bis Chat-Zeile `… LVL n - Next LVL in X XP!` (UNSICHER, tolerant geparst) oder `/skyglass board slayer <xp>`; danach XP + Boss-XP bei jedem `Boss slain!` → **XP bis nächstes Level**, **Bosse bis nächstes Level** (= ⌈XP / Boss-XP des aktuellen Tiers⌉), **Coins bis Level** (Bosse × Spawnkosten), MAX-Anzeige.
5. Rift (Vampire): gleiche Logik, Name `Riftstalker Bloodfiend`.

## 8. HotM-Rechnung

Kumulierte XP je Tier (Wiki): T1 0, T2 3,000, T3 12,000, T4 37,000, T5 97,000, T6 197,000, T7 347,000, T8 597,000, T9 847,000, T10 1,247,000 (T2/T3/T10 direkt belegt, T4–T9 aus Differenzen).
Quelle für Tier/Fortschritt: HotM-Menü-Item (Lore) — Format UNSICHER → tolerant (`Tier N`, `Progress to Tier N: x%`, `n/m`), plus Handbefehl `/skyglass board hotm <tier> [prozent]`, plus XP-Gewinn aus Commission-Chat (`+n HOTM`), gespeichert pro Profil. Anzeige nur solange Tier < 10 (sonst „MAX“ oder ausgeblendet), mit Balken, XP bis nächstes Tier, XP bis Max, ≈ Commissions bis Max.

## 9. Skill-Tracker (alle Skills)

Aus der Action Bar: `+12.3 Mining (45.6%)` → Skill, Gewinn, Prozent; `+12 Mining (123/1,000)` → absolute XP. Rate = Prozentpunkte/h bzw. XP/h über gleitendes Fenster (Reset bei Level-Up = Prozent fällt). ETA bis Level = (100 − p) / (Prozentpunkte/h). Anzeige nur solange der letzte Gewinn < 60 s her ist (Skill „aktiv“).

## 10. Offene/unsichere Punkte (ehrlich)

- Inhalte der Tab-Widgets Commissions/Forges/Pickaxe Ability/Visitors/Composter: kein Quelltext-Beleg → generische Zeilenlogik, `/skyglass board dump` zeigt die echten Zeilen.
- HotM-Tier/XP und Slayer-Gesamt-XP: nicht automatisch garantiert (siehe oben); Handbefehle als Fallback.
- Alle Tests: Parser mit Test-Zeilen + Dev-Client mit Demo-Daten; nicht auf echtem Hypixel.


## 11. Umsetzung (SkyGlass 1.0.0, Scoreboard v2)

Alles aus 5-9 ist umgesetzt: `Island` (Kontext), `BoardModules` (je Insel/Aktivität Zeilen), `SlayerCalc`, `HotmCalc`, `SkillTracker`, `Rates`, `BoardTracker`
(Zähler, Raten, Speicher je Profil), `BoardHooks` + `HudMixin` (Chat, Action Bar, HotM-Menü), Befehle `/skyglass board hotm|slayer|reset|demo|dump`.
Getestet: 109 reine Rechenprüfungen, echter Dev-Client (Fabric, MC 26.2) mit Live-Demos für alle Kontexte, Befehle, Chat-/Action-Bar-Hooks per `tellraw`/`title actionbar`.
Nicht getestet: echtes Hypixel (siehe Abschnitt 10).


## 12. Custom-Scoreboard-Parität (1:1 die Informationen, eigener Glas-Look)

Auftrag: genau die Infos, die SkyHanni's Custom Scoreboard zeigt, im Glas-Stil. Code ist neu geschrieben (Formate/Regeln sind Fakten, kein kopierter Code).

| Gruppe | Quelle | SkyGlass |
|---|---|---|
| Insel, Spieler x/y | Tab-Widget `Players (n)`, Lobby-Code (`M…` = Mega 80, sonst 24), Gäste-Zeile | `BoardInfo.island` |
| Besucher / Gäste | Sidebar `✌ (n/max)` (max ersetzt 24/80) | `BoardInfo.island` |
| Profil + Typ | Tab `Profile:` mit ♲ (Ironman) ☀ (Stranded) Ⓑ (Bingo) | `BoardInfo.profile` |
| Bank, Soulflow | Tab `Bank:`, Sidebar `Soulflow:` | `BoardInfo.wallet` |
| Bits/Purse/Motes/Copper/Gems/… | Sidebar (0-Werte ausgeblendet außer Purse) | `BoardModules.currencies` |
| Cookie | Sidebar `Cookie Buff` + Zeit, sonst Tab-Widget | `BoardInfo.perks` |
| Quiver | Menü „Quiver“ (`Active Arrow: X (n)`), Chat (Pfeil gewählt/aufgefüllt/Jax) | `MenuData`, `BoardTracker` |
| Power, Tuning | Menü „Accessory Bag Thaumaturgy“ (Slot 48 MP, 51 Tunings), „Your Bags“, Chat | `MenuData`, `BoardHooks` |
| Party | Tab-Widget `Party (n)` | `BoardInfo.perks` |
| Mayor mit Countdown | Wahl-Endpunkt + SkyBlock-Kalender (Epoche 2019-06-11 17:55 UTC, Tag = 20 min, Monat 31 Tage, Jahr 12 Monate, Wechsel Late Spring 27.) | `Mayor`, `SkyCalendar` |
| Footer | letzte Sidebar-Zeile | `BoardInfo.footer` |
| 28 Event-Gruppen | Sidebar-Zeilen je Insel (Votes, Dungeon, Kuudra, Dojo, Dark Auction, Jacob, Trapper, Agatha/Miria, Garden, Flug/Redstone, Neujahr/Spooky/Jubiläum/Zoo, Winter, Mining-Events, End, Magma-Boss, Karneval, Rift, Queue, Tab-Event, Server-closing) | `BoardEvents` |

Ehrlich offen: Format des Party-Widgets, Texte der Maxwell-/Quiver-Menüs und der Zeile `✌ (n/max)` stammen aus SkyHanni-Regex-Fakten, nicht aus eigener Beobachtung
auf Hypixel; die Quiver-Menge wird nicht live beim Schießen heruntergezählt (nur Menü/Chat); „Bits to claim“ und der Jerry-Extra-Mayor sind nicht verfügbar;
die Spooky-Süßigkeiten aus der Tab-Fußzeile werden nicht gelesen. Tests: 150 reine Prüfungen (Kalender, Menü-Parser, Tab-Zähler, Tracker), Dev-Client mit Demo-Boards.
