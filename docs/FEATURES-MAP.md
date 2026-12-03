# Feature map: Skyblocker + SkyHanni -> SkyGlass

One list for both mods, so a feature that both have is built once. Areas are the mods' own (Skyblocker's `skyblock/*` packages, SkyHanni's
`config/features/*`). State: **done**, **part** (basics there), **next**, **later**.

| Area | Skyblocker | SkyHanni | SkyGlass | State |
|---|---|---|---|---|
| Scoreboard / tab list / bars | tabhud, fancybars, StatusBarTracker | gui (custom scoreboard), skillprogress | glass board (3 styles), tab list, bars, FPS/Ping/TPS, boss bars | done |
| HUD positions | widget editor | GUI editor | HUD editor (drag, size, snap) | done |
| Themes / look | themes (some screens) | GUI colour settings | one theme for everything: Glassy, SkySupra with its own shapes (navy, gold frame, gems) and Cupertino (calm dark material, colour only in titles) - incl. item tooltips | done |
| Chat | chat filters | chat (compacting, filters) | compacting, reward blocks, filters, channels | part |
| Tooltips / item info | item (price, museum, obtained, motes) | inventory (enchant parsing, est. value) | glass tooltips, prices, avg BIN, museum, obtained, stacking, enchant colours, hide descriptions | part (estimated item value: next) |
| Search / signs | searchoverlay, calculators | - | search overlay (AH/BZ/Museum), sign calculator | done |
| Museum | museum | - | missing-items helper | done |
| Storage / wardrobe | storageoverlay, WardrobeKeybinds | inventory | storage + sets overlays | done |
| Item pickup | ItemPickupWidget | ItemPickupLog | pickup log (inventory + sacks) | done |
| Profit trackers | dwarven/profittrackers, ChestValue | slayer / pest / powder / fishing / diana trackers | one session profit card (items, slayer costs, powder chests), sack values | part (per-activity sessions, chest value: next) |
| Teleport | teleport (overlay, smooth AOTE) | itemability | preview + smooth teleport | done |
| Waypoints / navigation | waypoint | island graphs, pathfinding | pathfinder, waypoints, chat [Go], areas | done |
| Fairy souls | (waypoint) | misc | boxes + guide | done |
| Mining: commissions | dwarven (CommissionLabels, Highlight) | mining (commission blocks / mobs) | commission HUD + guide | done |
| Mining: Crystal Hollows | CrystalsLocationsManager, chest highlighter, metal detector, compass solver | crystalhollows (walls, names, nucleus tracker) | map, structures (NPC + block scan), powder chests | part (metal detector, wishing compass, nucleus loot: next) |
| Mining: forge / planning | (none known) | (none known) | dashboard: forge planner (tree, materials, forge time with slots, steps), Ironman planner (goals, stock from sacks / storage / inventory, forge slots, HotM, commissions of the day), todos + "Today" card | done |
| Mining: Glacite | CorpseFinder, cold overlay, fossil solver | glacitemineshaft, fossil excavator, tunnel maps | mineshaft ESP (glow), fossil excavator solver (1.55.5) | part (pity: later) |
| Mining: ghosts (the Mist) | (none known) | combat (ghost tracker) | drops fly into the inventory, ghost card (kills, drops per hour, since Sorrow + average, bag of cash, MF, combo, fastest Sorrow), ghost outlines, 1,000-kill moments, recap | done |
| Garden | garden (visitors, farming HUD) | garden (very large) | pests ESP, plot boxes, farming card, visitors, board widgets | part (crop milestone ETA, speed presets: next, 1.47) |
| Slayer | slayers (boss highlight, timers) | slayer (profit, minibosses, warnings) | boss card, line to the boss, glow, BOSS SOON, hide others' bosses, costs in profit | done |
| Fishing | fishing (timer, alerts) | fishing (trackers, sea creature alerts, trophy) | dashboard, bite ring, rare catch cinematic, trophy show + collection, lootshare / totem rings, kill time, compact chat, recap | done |
| Rift | rift | rift | board lines, motes price, time-left titles, motes per hour | part (enigma souls, Vampire helpers: later) |
| Dungeons | dungeon (map, secrets, solvers, score) | dungeon | secret / bat / starred / key ESP, reward chest profit, board | part (map: later; solvers left out on purpose) |
| Events (Diana, Hoppity, Jerry, Carnival) | events, chocolatefactory, carnival | event | Diana tracker, burrow chains, loot roll, profile dashboard with public Hypixel lookup and shared tracking, shared mob waypoints with automatic cleanup, calendar times, Hoppity's Hunt (egg / rabbit moments, eggs card), Chocolate Factory (stray rabbits, best upgrade, stats card) | part (Carnival: next; egg locator: later) |
| Crimson Isle | crimson | crimsonisle | faction planner, quest posters, Fetch supplies, Rescue and boss waypoints, NPC tasks, Dojo scores and belt goals, Heavy Pearls, Vanquisher, trophy fishing | part |
| Kuudra | kuudra | combat / chest helpers | daily reputation checklist, scoreboard lines, kill counter and reward chest value | part |
| End | end (zealot counter, dragon) | combat/end | zealot glow + counters, special zealot, dragon titles, Ender Nodes, Final Destination card | done |
| Hunting / Galatea / foraging | hunting, foraging | hunting, foraging | foraging card, TIMBER, highlighters, lasso, Torrhus / Critter Safari ESP (every critter, rarity colour, no HP tag needed since 1.54.1), Safari places through walls (full beehives, floor drops, bells, campfires, Birdfeeder), SPARKLING moments, capsule flight (thick line, sure-hit target, aim point for walking critters), Safari card (capsules, time, kinds per biome, boss needs) and guide (path to the next missing critter) | part (Rockmite mounds, Snoozle walls, gem pedestals: block types unknown - `/sg dump nearby`) |
| Crown of Avarice | equipment | coin counter | equipped crown HUD: exact counter, animated gains, milestones and coins per hour | done |
| Pets | PetCache | pets | active pet card, pet XP in tooltips (total, to the last level, past it), level on the item | done |
| Misc QoL | quicknav, shortcuts, radial menu, speed presets, reforge helper | misc, commands, ReforgeHelper | quick-nav dock above inventories, wiki key (F4), ability-ready pop, event reminders, /sg remind, cleaner screen (fire, dying mobs, break particles), reforge helper, effects level | part (chat copy line, potion timers: next) |
| Recipes / item list | recipe book (REI/EMI) | (crafting helpers) | item list with search (/sg items), R over an item: recipe beside the menu with have/need and "you can make N"; U: used in; drill down and back (NEU-REPO data) | done |
| Menus | search, page scrolling | (inventory helpers) | Ctrl+F search in every menu, mouse wheel turns pages, anvil book pairs, drill fuel bar | done |
| Minions / accessories / pets | (accessory helper) | minion helper, MP, pet XP | minion card (next tier: needs with have/need), Accessory Power panel beside the bag (missing families, upgrades, recombobulator, recipes; NEU-REPO table) | done |
| Commands | shortcuts | aliases | /sg alias, /sg bind, /sg binds | done |
| Bazaar / auction | order tracker | bazaar + AH helpers | titles when orders fill or auctions sell | part |
