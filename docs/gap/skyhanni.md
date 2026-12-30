# SkyHanni features that SkyGlass does not have yet

Date: 5 Dec 2026. Source for SkyHanni: only `docs/FEATURES.md` (all 1,993 lines) and nothing from its source code.
Source for SkyGlass: the inventory of 599 settings entries, the `settings/Catalog*.java` files, the class comments, and
2-3 keyword searches in `src/main/java/dev/skyglass` for every row below before it was called missing.

**How to read the tables**

- **SkyGlass** column: *missing* = nothing found; *partial* = something close exists (named in brackets).
- **Effort**: S = hours to a day, M = a few days, L = a big build.
- **Needs**: what the build depends on. **NEW HUD CARD** marks features that only make sense as a new card on the HUD or beside a
  menu - those need the owner's yes one by one. Where a tooltip line, slot number or scoreboard row can do the job, that is named instead.
- "Server text" = the exact chat / menu / tab-list wording must be captured on Hypixel first (menu dump or chat log).
- "No chat line" = SkyHanni does it with a chat message; SkyGlass's rule is no chat lines of its own, so it would be a title, a pop or a key.

**Left out on purpose** (owner's decisions): Dungeons and Kuudra; Rancher's Boots; macros and anything that acts by itself
(auto-join SkyBlock, accept-visitor hotkey, Trevor accept hotkey, Abiphone pick-up hotkey, pest-trap release key); crowd-sourced or
third-party data (Farming Weight and all Elite leaderboards, synced Jacob contests, upcoming mining events, Coflnet search, chat
translator, Discord status, price-website and Sky Mutations links, community todos); waypoint and route features (Odger waypoint,
Deep Caverns parkour, Tunnel Maps, ordered waypoints, crop start location, basket / present / egg waypoints, rescue mission paths,
Tia relay waypoint, area navigation and /shnavigate, quest path helpers, Hideyho and Gunther routes); developer and config tools;
pure colour / position / size options; joke features (crash on death, party mode, user luck, sound responses).

---

## Mining

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Excavation profit | Counts what the Fossil Excavator gives (fossils, dust, Glacite Powder) against the scrap and chisel it cost, per dig and per session. | missing (only the fossil solver) | M | Server text (excavator menu and reward lines); no card needed: a short pop per dig like Corpse profit, rows on the Mining money card |
| Fossil Excavator comfort | Hides item tooltips while solving, shows your Glacite Powder as a number on the slot, offers Suspicious Scrap from the sacks. | missing | S | Menu lore; slot number; a key for the sack fetch (SackFetch exists) |
| Mineshaft: tell the party, count since each type | Sends the shaft type to party chat on entering and keeps a count of shafts since the last one of each type. | partial (title names the type; session counter of shafts) | S | Nothing special; party line must be the player's own switch |
| Mineshaft cave-in timer | Shows the countdown to the cave-in, time spent inside and when the cold will reach 100. | missing (cold time left exists) | S-M | Server text (scoreboard / boss bar of the cave-in); a scoreboard row |
| Precision Mining highlighter | Draws a box on the spot of the block where the Precision Mining particles sit. | missing | S-M | Particle type and offset measured on the server |
| Flowstate helper | Shows the running Flowstate streak, its timer and bonus, and your best streak. | missing | S-M | Enchant level from item data; a scoreboard row or a small element beside the break timer (no card needed) |
| Break ticks for any block | A command or display that says how many ticks a block takes at your Mining Speed. | partial (break timer measures each block kind live) | S | Data file: block strength table (game facts from the wiki) |
| Mining sound mutes | Mutes the High Heat sound in the Magma Fields, treasure chest sounds, the metal detector, and the Organ Donor ping once every corpse is found. | missing | S | Sound ids from the server (4 switches) |
| Real powder gained | Shows the powder a chest really gave after multipliers, next to the base number. | partial (powder card: powder per hour; chest reward in one line) | S | Server text of the chest reward; multiplier sources |
| Don Expresso reminder | Tells you when Don Expresso is full and offers the teleport. | missing | S | Server text (tab list or chat); a title (no chat line) |
| Fallen Star Cult timer | Counts down to the next Cult of the Fallen Star meeting in the Dwarven Mines. | missing | S | Nothing special (SkyBlock calendar maths, SbTime exists); a scoreboard row or an entry in Events reminders |
| Wishing Compass uses left | Shows how many uses the compass has left. | missing (the solver exists) | S | Item data / lore; slot number or tooltip line |
| Crystal Hollows pass helper | When you are refused entry, offers to buy the pass. | missing | S | Server text; a title with a key (no chat line) |
| No pickaxe ability at home | Stops the pickaxe ability click on your private island. | missing | S | Nothing special (a click guard like the Huntrap guard) |
| Area names in the centre | Writes the names of the four zones in the air while you stand in the Crystal Nucleus (same idea for the Safari centre). | partial (Hollows map, border walls) | S | Nothing special (world labels) |

## Garden / Farming

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Shopping list for all visitors | One list of every item all waiting visitors want, with prices and what the sacks hold. | partial (cost card per visitor in its menu; stock on Accept Offer) | M | **NEW HUD CARD** (or rows on the scoreboard's Garden part); visitor menu lore |
| Visitor highlight in the world | Marks visitors whose items you already carry, and new ones you have not looked at; also outside the Garden. | missing | S-M | Visitor data per NPC (learned from the menu); a glow |
| Next visitor timer | Time until the next visitor and a warning when the queue is full (6th visitor). | partial (scoreboard: visitor count and names) | S | Tab widget text "Next Visitor"; a scoreboard row and a title |
| Visitor offer extras | Coins per Garden XP, the visitor's name in its rarity colour, a preview of the crop type over new visitors, time to farm the amount yourself. | partial (coins per copper on the cost card) | S | Tooltip lines; data file: visitor rarities (SkyHanni-REPO, MIT) |
| Visitor Logbook stats | Sums up visited / accepted / refused visitors from the Logbook. | missing | S-M | Logbook menu lore; a line in the menu, no card |
| Compact visitor reward messages | Folds a visitor's reward lines into one. | missing (visitor talk can be hidden) | S | Server text |
| Crop milestones in the menu | Milestone number on each crop, progress to max, the average milestone, and milestones past the cap. | partial (scoreboard bar from the tab widget) | S-M | Data file: milestone thresholds (SkyHanni-REPO Garden data, MIT); slot numbers |
| Best crop list | Ranks all crops by time to their next milestone (best for Garden level or SkyBlock XP). | missing | M | **NEW HUD CARD**; milestone data; your per-crop speed |
| Milestone ETA and warning | Time to the next milestone at your pace, and a title 5 seconds before it (to swap pets). | partial (farming card: crops per hour; scoreboard: milestone %) | S | Milestone data; a scoreboard row |
| Garden level progress | Progress to the next Garden level, including the hidden overflow levels after 15. | partial (scoreboard: Garden level) | S | Data file: Garden XP table |
| Farming time calculators | "How long for N of this crop" and "how many in this time", from your speed. | missing | S | A /sg command (answers to own commands are allowed) |
| Dicer drop counter | Counts the RNG drops of Melon Dicer and Pumpkin Dicer. | missing | S | Server text; rows on the Farming money card |
| Farming armour drop counter | Counts Cropie, Squash and Fermento drops. | missing | S | Server text; rows on the Farming money card |
| Contest summary | After a Jacob contest: blocks per second and total blocks broken. | missing | S | Nothing special; a short pop |
| Jacob menu helpers | Marks contests with unclaimed rewards, shows contest times in your clock time, the Farming Fortune needed per medal and the time needed per crop. | missing (calendar times are converted, Jacob's menu is not) | S-M | Jacob menu lore; data: medal brackets |
| Personal best and claim extras | Says how much Farming Fortune a new personal best added; folds many reward claims into one line; guards claiming without Zorro's Cape. | missing | S | Server text |
| Wrong Fungi Cutter mode | Warns when the cutter is set to the other mushroom. | missing | S | Server text / item lore |
| Anita shop helper | Which medal items pay off, and the tier and cost to max of the extra Farming Fortune upgrade. | partial (shop value covers Bits, Copper, Motes, Pelts ...; medals are not in it) | S-M | Shop lore; tooltip lines |
| Composter upgrades | Price of each upgrade, upgrade level as a number, the affordable ones marked, a preview of how stats change. | partial (feed card; scoreboard rows) | S-M | Composter menu lore; tooltip lines and slot numbers |
| Composter numbers and low alert | Organic matter, fuel and ready compost as numbers in the menu; a title when matter or fuel runs low; profit per compost. | partial (feed card; scoreboard rows) | S | Tab widget; a title |
| Farming Fortune breakdown | A screen that splits your Farming Fortune by source (armour, equipment, pet, reforges, per crop), and crop-specific fortune in tool tooltips. | partial (scoreboard: Farming Fortune stat) | L | Data: fortune sources per item; a settings-style screen, tooltip lines |
| Plot menu helpers | Plot prices in coins, and plots coloured by state (pests, sprayed, current, locked). | missing | S-M | Configure Plots menu lore |
| Spray timer and expiry | Active spray and time left for the plot you stand on; a notice when a spray ends anywhere. | partial (scoreboard: Spray row) | S | Server text; a title |
| Sprayonator pest hint | On changing the spray material, says which pests it attracts. | missing | S | Data: material to pest table (game facts) |
| Pest spawn alerts | Title when a pest spawns, time since the last spawn, a warning shortly before the cooldown ends, choice of spawn sound. | partial (scoreboard: pests alive and cooldown; pest ESP) | S | Server text |
| Pest locator from the vacuum | Works out where the next pest is from the vacuum's particle trail, anywhere on the Garden. | partial (pest ESP in range, infested plots, teleport key) | M | Particle trail measured on the server |
| Pest small things | Pests in the bag as a number on the vacuum, a title when the tracker finds none, vacuum mute, Pesthunter shop value. | partial ("No pests" chat line can be hidden) | S | Item lore; sound id; shop lore |
| Pest Traps | Trap state from the tab list and warnings when a trap is full or out of bait. | missing | S | Tab widget text; a title |
| Stereo Harmony / Atmospheric Filter | Shows the vinyl's boosted crop and pest, and the filter's active buff. | missing | S | Tab / item text; scoreboard rows |
| Bonus sources | Shows the Mantid reforge's pest-kill bonus and tracks Crop Fever. | missing | S | Server text (not seen yet) |
| Lower mouse sensitivity | Lowers sensitivity while farming (key or tool in hand); option for the Squeaky Mousemat with its best angles. | partial (mouse lock key) | S-M | Nothing special; mousemat angles are a data table |
| Lane end warning | Tells you shortly before the end of a farm lane. | missing | M | Lane detection from your own movement on the plot |
| Keys while holding a farming tool | Remaps chosen keys only while a farming tool is in hand. | missing (own keys and aliases exist, not per held item) | S-M | Borderline: one key press stays one key press, but check with the owner |
| Greenhouse status | Growth cycle display, and harvest-ready and watered states marked. | partial (mutation planner) | M | Greenhouse menu / world text |
| Garden solvers | DNA Analyser solver and Phantomleaf hiding-spot highlight. | missing | M | Each needs observation on the server; unknown layout |
| Hoe level | Shows the hoe's level and progress; mutes its level-up sound. | missing | S | Item data; sound id |
| Crop break history | Crops broken and blocks per second per session / day / week, and Garden uptime of past days. | partial (farming card: blocks per second, crops per hour) | M | A saved log; a /sg command or dashboard page instead of a card |
| Small Garden guards and filters | No crop breaking with a fishing rod in hand; hide the Kernel purse messages; block talking to visitors (dedication cycling). | missing | S | Server text; click guards |
| Harvest Feast crops | Shows which crops are in season and for how long. | missing | S | Server text (tab or menu); a scoreboard row |
| Carrolyn helper | Says which items Carrolyn still wants for the permanent buffs. | missing | S | Data: her four items; NPC chat text |
| Trevor: cooldown and stats | Time until Trevor gives the next quest; quests done, animals by rarity, pelts per hour. | partial (guide, animal ESP, sidebar trapper lines) | S-M | Server text; rows on an existing card, or scoreboard rows |
| Theodolite radius | Shows the range Talbot's Theodolite reports as a ring. | missing | S | Server text of the theodolite |

## Fishing

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Fillet value on trophy fish | Tooltip line with how many Magmafish fillets a trophy fish gives and what they are worth. | missing | S | Data file: fillet values per fish and tier (SkyHanni-REPO, MIT); tooltip line |
| Trophy total in Odger's menu | Shows the total number of trophy fish caught inside Odger's menu. | missing (trophy card and chat counts exist) | S | Menu lore |
| Thunder Sparks | Highlights the sparks left after a Thunder dies. | missing | S | Entity look of a spark (seen on the server) |
| Names over fished items | Shows the name of an item that was fished up and lies on the ground. | missing | S | Nothing special |
| Bait warnings | Title when you fish without bait or when the bait type changes. | partial (bait card beside the hotbar) | S | Nothing special (the bait slot is already read) |
| Golden Fish extras | Reminder to cast in time so the fish does not leave, and how weak it is as a tag. | partial (golden fish timer) | S | Server text |
| Lava looks like water | Draws lava with the water texture for lava fishing. | missing (lava tint in the accent colour exists) | S-M | A render hook; no data |
| Hotspot Radar solver | Works out where the hotspot is from the radar's particles and draws a line to it. | partial (title for a hotspot near you / gone) | M | Particle path measured on the server (own measurement) |
| Wormhole locator | Finds the wormhole position by itself. | missing | M | Unknown mechanics; observe on the server first |
| Cocooned sea creature | Title and party line when your sea creature gets cocooned. | partial (slayer boss cocoon title) | S | Server text |
| Legion / Bobbin' Time count | Shows how many players or bobbers near you count for the two enchantments. | missing | S | Nothing special; a row in the Fishing part of the scoreboard |
| Banshee mute | Mutes the Banshee's scream. | missing | S | Sound id |
| Chicken Head timer | Cooldown of the Chicken Head egg. | missing | S | Server text |

## Combat & Slayer

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Boss health for non-slayer bosses | Big health display for dragons, Arachne, Magma Boss, area minibosses, Broodmother and pests. | partial (slayer boss card; rare sea creatures and Diana mobs with health) | M | Mob name tags; reuse the boss card (no new card) |
| Damage per second | Shows your damage over the last seconds on the boss display. | missing | S-M | Health change of the boss; a row on the boss card |
| Area bosses and respawn timers | Highlights area minibosses and counts down to their respawn (also Crimson minibosses, Arachne). | partial (Custom Mob ESP by name; Crimson spawn title; Broodmother alert) | M | Respawn times (game facts); server text of spawn / death lines |
| Arachne helpers | Boss and Keeper highlight, spawn countdown, kill time, hide the minis' name tags, hide Arachne chat outside the Sanctuary. | missing (Custom Mob ESP can glow them) | M | Server text |
| Line to the miniboss | A line from the crosshair to a slayer miniboss. | partial (miniboss glow and title; line only to the boss) | S | Nothing special |
| Hide quest mob names | Hides name tags of the plain mobs you grind for the quest (not damaged or special ones). | missing | S | Nothing special |
| Blaze slayer: dagger helper | Keeps the dagger state on screen and marks which dagger to use; removes "wrong dagger" chat lines; warns at the fire pit phase; hides fireballs and particles near the boss. | partial (attunement chip, boss glows in that colour, fire pillar chip) | S-M | Server text; a row on the boss card |
| Wrong slayer warning | Warns when you kill mobs that do not count for the active quest, or have no quest running. | missing | S-M | Nothing special (quest type is known) |
| Dropped items with price | Name and price over items lying on the ground in slayer areas. | partial (floor drops through walls in hunting areas) | S-M | Nothing special |
| Poor drop filter | Hides the low-value slayer drop lines. | missing | S | Server text |
| RNG Meter progress | Bosses left until the chosen RNG Meter item, a warning when no item is chosen, the selected item marked in the menu. | partial (stored RNG XP on the session card) | S-M | RNG Meter menu lore; a row on the session card |
| Flares | Time left, range ring and despawn warning for SOS / Alert / Warning Flares, with the mana regen bonus. | partial (power orb card; no flares) | S-M | Flare entity look; extend the existing orb card |
| Deployable reminder | Reminds you to place the power orb (slayer), umbrella (trophy fishing) or lantern (mineshaft). | missing | S | Nothing special |
| Fade other mobs | Makes unrelated mobs half transparent while a quest or boss fight runs. | missing ("Hide other players' bosses" exists) | M | Entity render alpha |
| Tarantula tier 5 invincible | Marks the boss while its hatchlings make it immune. | partial (egg sac chip) | S | Server observation |
| Cocoon timer | Countdown and mob name over a cocooned boss. | partial (COCOONED title) | S | Cocoon duration (game fact) |
| No Gummy warning | Warns when you slay without the Re-Heated Gummy Polar Bear effect. | missing | S | Effect list (tab footer) |
| Maddox menu guard | Stops starting a slayer that cannot spawn on the island you are on. | missing | S | Menu lore; a click guard |
| Kills left per mob | Lists the quest mobs by name with how many of each you still need. | partial (kills left and ETA on scoreboard and session card) | S | Data: XP per mob (game facts) |
| Enderman particle hider | Hides particles around Enderman bosses and plain Endermen. | missing (general particle hiding exists) | S | Nothing special |
| Broken Wither Impact warning | Warns when the Hyperion ability stops giving combat XP. | missing | S | Server observation; niche |
| Non-god potion effects | Lists active single effects with time left and warns before one runs out. | partial (scoreboard: "Effects 12", God Potion timer and reminder) | M | Effects menu lore / tab footer; scoreboard rows |
| Armour stack counter | Shows the stacks of Crimson / Terror style armour. | missing | S | Action bar text; a number beside the bars |
| Summons | Names of dropped souls, your summons marked, their name tags hidden, their health listed. | missing | M | Server text; the health list would be a **NEW HUD CARD** (or scoreboard rows) |
| Ability extras | Wand of Strength buff time, Tactical Insertion cooldown, Fire Freeze timers on mobs, hide Lesser Orb of Healing. | missing (generic ability cooldowns on items exist) | S-M | Server text per item |
| Special mob highlights | Runic and corrupted mobs, Voidling Extremist, Millenia-Aged Blaze, Corleone. | partial (Custom Mob ESP by name) | S | Name-tag markers (runic / corrupted) |
| Marked players | Mark players by name: they glow in the world, their names stand out in chat, and you get a note when one joins or leaves your lobby. | missing (Custom Mob ESP skips real players) | M | Nothing special |
| Party member outline | Outlines your party members in the world. | missing | S | Party list (already read for the scoreboard) |
| Hide armour | Hides armour or just helmets of other players or yourself. | missing | S-M | A render hook |
| Carry tracker | Counts slayer bosses you carry for a customer and the coins they paid. | missing | M | Trade text; a /sg command; niche |

## Foraging & Hunting / Galatea

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Moonglade Beacon solver | Shows what to set in the beacon tuning game and tells you when the beacon is ready again. | partial (title when the beacon runs out of stacks) | M | Beacon menu layout from the server |
| Dark Monoliths | Highlights the monolith block, titles when one appears and counts the drops. | missing | S-M | Server text; block look |
| Shard fusion helper | Shows fusion recipes and what a fusion will give in the fusion machine. | missing (shard card, Hunting Box value) | M | Data file: fusion recipes (NEU / SkyHanni-REPO, MIT) |
| Attribute menu helpers | Disabled attributes marked, shard tier as a number, cheapest SkyBlock XP per shard. | partial (Hunting Box card: value and next level) | S-M | Attribute menu lore; slot numbers and tooltip lines |
| Invisibug highlight | Marks Invisibugs, which are invisible until found. | partial (critter ESP for visible critters) | S-M | How an Invisibug shows itself (particles), seen on the server |
| Agatha coupon value | Coins per Agatha Coupon in her shop. | partial (shop value for other currencies) | S | Shop lore |
| Hide Critter Capsules | Hides capsules in flight or on the ground in the Safari. | missing | S | Nothing special |
| Foraging sound mutes | Mutes the last tree-break sound and the Fusion Machine. | partial (phantoms can be muted) | S | Sound ids |
| Frog Mask region | Shows the Park region the Frog Mask buffs now and warns when you cut in another one. | missing | S | Server text / rotation rule |

## Inventory & Items

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Items you should not click | Greys out items that do not belong in the open menu (NPC sell, trade, bags, salvage, Rift transfer ...) and can block the click. | missing (Item lock stops dropping only) | M | Rules per menu: which items are allowed (partly SkyHanni-REPO data, MIT) |
| More numbers on slots | Master skull tier, bestiary level, accessory power per accessory, sacks' short names, Pocket Sack-in-a-Sack count, hours on a Dark Cacao Truffle, teleport pad numbers, enchanting XP in experiments. | partial (pets, books, minions, potions, cakes, stars, skills, collections, perks, tuning) | S each | Item data / lore |
| Thaumaturgy and tuning extras | Stat totals in the Thaumaturgy menu, the chosen tuning template marked with its stats. | partial (tuning points on slots and on the scoreboard) | S | Menu lore |
| Power Stone Guide | Missing power stones marked with their total price; favourite stones marked in Thaumaturgy. | missing | S | Menu lore |
| SkyBlock Level Guide | Marks tasks and categories you have not finished. | missing | S-M | Guide menu lore |
| Bestiary menu helper | In the Bestiary menu: kills to the next and to the last level, maxed families marked. | partial (Bestiary HUD from the tab widget, level-up title) | M | Bestiary menu lore; slot numbers and tooltip lines |
| Wardrobe set value | Price of each armour set in the wardrobe. | missing | S | Nothing special (prices and estimated value exist); a line on the set card |
| Quick craft guard | Rarely crafted items (armour, weapons) need Ctrl+click in Quick Craft. | missing | S | A rule or list of safe items |
| Clicks become shift-clicks | In the equipment and brewing menus a plain click moves the item at once. | missing | S | Borderline: changes the kind of click; ask the owner |
| Harp helpers | Number keys for the harp buttons, numbers on the buttons, no tooltips, quick restart. | missing | S-M | Harp menu layout; keys are borderline (one key = one click) |
| Focus mode | A key that reduces tooltips to the item name. | missing | S | Nothing special |
| Coloured stat numbers | Stat values in tooltips in each stat's colour. | missing | S | Nothing special |
| Evolving item time | Time held or left on Bottle of Jyrre, Dark Cacao Truffle and the like, in the tooltip; timer for the Jyrre boost. | missing | S | Item data |
| Trade value | Total value of both sides in a player trade. | missing (chest value label exists for chests) | S-M | Trade menu layout |
| Fann cost | Coins per XP and XP per Bit in Fann's pet training menu. | missing | S | Menu lore; tooltip line |
| Taming helper | Which pets are cheapest to raise for the next Taming level. | missing | M | Pet XP table (already there) and prices; a list in the Pets menu, no card |
| Coral fish helper | Shows which fish the coral NPC still needs, cheapest first. | missing | S | Menu lore |
| Essence and Carnival shop helper | What is left to max the upgrades and what it costs in total. | partial (coins per Essence in shops) | M | Data file: essence shop costs (NEU-REPO, MIT) |
| NPC shop helper | Marks what you can afford now, shows how many you own and the cost of the full stack. | partial (coins per currency in shops) | S-M | Shop lore |
| New Year Cake tracker | Lists the cake years you miss and marks them in the Auction House. | partial (cake year on the slot) | M | Storage scan (exists); a list in the cake bag menu rather than a card |
| Reopen the last storage page | "/bp -" and "/ec -" open the page you had open last. | missing | S | Nothing special |
| Enchanted Clock reminders | Reminds you when a clock boost can be used again. | missing | S | Clock menu lore |
| Experiment stats | In Superpairs: XP on each pair, found and missing pairs counted; a warning at the click limit. | partial (solver for all three games, RNG items stay open) | S | Menu lore |
| Experiment extras | Dry streak since the last ULTRA-RARE book, profit in coins and XP, a title for an ULTRA-RARE book, a warning without a Guardian pet, rewards in one chat line. | missing | S-M | Server text; streak and profit as lines in the menu, no card |
| Personal Compactor / Deletor view | Shows what is set inside the accessory and whether it is on. | missing | S-M | Item data |
| What can I craft | In the crafting menu, a list of items your inventory (and sacks) can make right now. | partial (craft line in tooltips, recipe panel, Item List) | M | A card beside the menu = **NEW HUD CARD** kind of approval; recipes exist |
| Supercraft helpers | Quantity presets in the supercraft menu; a guard when buying the item is cheaper than crafting it; a key to pull what is missing from the sacks. | partial (sack key for one craft) | M | Menu layout; Bazaar prices |
| Fill inventory from a sack | A key over a sack item pulls as much as your inventory holds. | partial (sack key takes what one craft needs) | S | Nothing special |
| Do-not-sell items | A command marks an item so it cannot be clicked in the Auction House, NPC shops or trades. | partial (Item lock: cannot be dropped) | S | Extend Item lock |
| Inferno fuel guard | Stops picking up an Inferno Minion or its fuel while expensive fuel burns. | missing | S | Minion menu lore |
| Minion extras | Time since the hopper was emptied, hopper coins per day, a marker on the minion opened last, name with tier over it, skill XP you get from the storage. | partial (next-tier card with your stock; chest value) | S-M | Minion menu lore; lines in the menu |
| Minion upgrade from sacks | A button in the minion menu that fetches the upgrade items from the sacks. | partial (minion card shows what is missing) | S | A key over the card row (SackFetch exists) |
| Sack menu: full items | Marks items that are full in a sack. | missing | S | Sack menu lore |
| Museum category marks | Completed museum categories in green. | partial (missing-items list, donated line in tooltips) | S | Menu lore |
| /tab settings marks | Enabled widgets green, disabled red in the tab settings menu. | missing | S | Menu lore |
| Hub selector fullness | Colours each lobby by how full it is. | missing | S | Menu lore |
| City Project helper | Missing items for a contribution, the part you can give marked, a daily reminder. | missing | M | Menu lore |
| Cookie and Bits | Bits you would gain on buying a cookie, and a warning when no Bits are left to earn. | partial (cookie running out reminder; Bits on the scoreboard) | S | Menu lore; sidebar |
| Account upgrade reminder | Tells you when a Community Shop upgrade has finished. | missing | S | Menu lore (end time) |
| Brewing stand view | Shows what is brewing and for how long. | missing | S-M | Brewing menu layout |
| Beacon power | Time the island beacon still has power, and its active effect marked. | missing | S | Beacon menu lore |
| Teleport pad names | Shorter labels over teleport pads on the private island. | missing ("Teleport pads" chat lines can be hidden) | S | Nothing special |
| Dye colour preview | Shows a dye's hex code as the real colour in the tooltip. | missing | S | Nothing special |
| Gift labels | Shows only "click to open" over gifts, without the from / to names. | missing | S | Nothing special |
| Old collections clean-up | Hides former co-op members in collection tooltips. | missing | S | Menu lore; niche |

## Bazaar / AH

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Own auctions marked | Your sold auctions green, expired ones red. | partial (Bazaar orders show filled / outbid / undercut; not confirmed for own auctions) | S | "Manage Auctions" menu lore |
| Outbid warning | Title when someone outbids you on an auction. | missing (titles for filled order / sold auction exist) | S | Server text |
| Copy underbid price | A key copies the lowest BIN minus one coin to the clipboard when you create a BIN. | missing | S | Nothing special |
| Max items with your purse | In a Bazaar buy menu: how many you can afford. | missing | S | Tooltip line |
| Best way to sell | Difference between instant sell and a sell offer for the item in front of you. | partial (hover card compares listed price with BIN, Bazaar, NPC) | S | Tooltip line |
| Cancelled order to clipboard | When you cancel a buy order, the missing amount goes to the clipboard. | missing | S | Server text |
| Bazaar daily limit | Tracks how much of the daily coin limit you have used. | missing | S | Server text; a tooltip line in the Bazaar |
| Craft cost shopping list | In a recipe view, the materials as a Bazaar shopping list with costs. | partial (recipe panel shows ingredients and what you have) | S-M | Rows in the recipe panel |
| Hide order owner / partners | Removes the "By:" line and the list of players who filled your orders. | missing | S | Tooltip filter |
| Stonks Auction | Price per Stonk at the minimum bid, round countdown with your bid state, one-minute warning. | missing | S-M | Menu lore and server text |
| Dark Auction bid line | Adds the item's name to the "you won the bid" line. | missing | S | Server text |

## Chat

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Player line editor | Choose order and visibility of every part of a player's line (level, emblem, rank, guild rank, faction, mode) and use the level colour for the name. | partial (brackets and rank removed; Ironman / Bingo signs) | M | Line formats of all channels |
| Crimson faction sign | Mage / Barbarian sign beside names. | partial (Ironman, Bingo, Stranded signs) | S | Tab list symbol |
| Word list that dims lines | All-chat lines with words from your list turn grey. | partial (own chat rules hide or replace; trade adverts hidden) | S | Add a "dim" action to chat rules |
| Chat peek | Hold a key to see the full chat without opening it. | missing | S | Nothing special |
| Potion messages in short | Folds the potion effect lines into one. | missing | S | Server text |
| Nearby deaths only | Hides other players' deaths except those close to you. | partial (all other deaths hidden) | S | Nothing special |
| Sack lines without the pickup log | Hides "[Sacks]" lines on their own switch. | partial (hidden only while the pickup log runs) | S | Nothing special |
| Tab list advert hider | Removes the fire sale advert from the tab list. | partial (fire sale chat lines hidden) | S | Tab list text |
| SkyBlock XP gain shown | Makes the SkyBlock XP gain from the action bar visible longer. | missing | S | No chat line: a pop or the scoreboard's gain pop-ups |
| Pet drop rarity | Adds the rarity to pet drop messages. | missing | S | Server text |
| Hub spam filters | Hides other players' loot boxes, tournament adverts and gift lines in the lobby. | partial (lobby joins, Watchdog) | S | Server text |
| More SkyBlock filters | Powder mining lines, winter gift lines, reward bundle reminders, repeated shard lines, "cannot mine this tree". | partial (reward blocks and shard lines are folded, not hidden) | S | Server text |
| Short coin amounts | Long coin numbers in chat become 1.2M. | missing | S | Nothing special |
| Chat calculator | A command that works out a sum. | partial (calculator in market sign prompts) | S | A /sg command |
| Party shortcuts | /pt, /pw, /pk, /pp as short party commands; kick with a reason; accept the last invite without a name; hand the lead back. | partial (own aliases can be made by hand; Tab suggestions) | S | Built-in aliases |
| Party chat commands | Party members type !warp, !pt, !allinv, !ping or !tps and your client answers or acts; an ignore list. | partial (Diana party commands answer with numbers) | S-M | Borderline: !warp and !pt make the client act for someone else; ask the owner |
| Command guard | Holds /warp, /is, /hub until the transfer cooldown is over, so the command is not lost. | missing | S | Server text |
| Text replacement | Replace any text on screen with your own. | partial (chat rules replace text in chat only) | M | A hook in all text drawing; FPS risk |

## Events (Diana, Hoppity, Jerry, Spooky ...)

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Diana: Griffin pet warning | Warns when you hold the spade without a Griffin pet out. | missing | S | Pet from the tab widget (PetHud reads it) |
| Diana: despawn timer | Time until a dug-out Inquisitor disappears. | missing | S | Despawn time (game fact) |
| Hoppity: collection menu | Marks rabbits by how they are obtained, shows requirements met or not, found and missing ones, residents and hotspot rabbits of your island, and sums up the collection. | missing | M | Collection menu lore; data: rabbit sources (SkyHanni-REPO, MIT) |
| Hoppity: egg places you still need | Marks places where you already found an egg and lists the unique places still missing per island. | partial (all egg places shown; a visited one dims until the next egg) | M | A saved list per island; egg data exists |
| Hoppity: event summary | Eggs, rabbits by rarity, duplicates and chocolate of the running event, with past events. | partial (eggs card of the day) | M | Rows on the eggs card or a /sg command (no new card) |
| Hoppity: pet and shop reminders | Warns when you use the Egglocator without a mythic Rabbit pet; reminds you of the Hoppity shop each year and marks what you have not bought. | missing | S | Shop lore; pet widget |
| Hoppity: call warning | Title when Hoppity calls with a rabbit to sell. | missing | S | Server text |
| Hoppity: egg guards | Keeps a meal egg with Rabbit the Fish open, keeps the factory open while strays are active, mutes the rolling sound. | missing | S | Menu lore; sound id |
| Chocolate Factory: Time Tower alerts | Tells you when a charge is ready, when charges are full and before the tower ends. | partial (Time Tower row on the card) | S | A title |
| Chocolate Factory: upgrade info | Extra numbers in upgrade tooltips (when it pays back), chocolate until the next prestige, a hint when an upgrade is affordable, barn almost full. | partial (best upgrade framed; barn and crushed-rabbit warning) | S | Tooltip lines |
| Chocolate Shop value | Coins per chocolate in the shop, and the total spent. | missing (shop value has no chocolate) | S | Shop lore; extend ShopValue |
| Chocolate Factory: trackers | Stray rabbits caught, Hitman slots and their cooldowns, leaderboard position change. | partial (strays and Hitman eggs are counted as pops) | S-M | Server text; rows on the factory card |
| Chocolate Factory: guards | Blocks opening the factory without the mythic rabbit pet, an active cookie or the Hot Chocolate Mixin. | missing | S | Click guards |
| Chocolate Factory: chat and tooltip | Hides upgrade and promotion lines; moves the tooltip off the menu. | missing | S | Server text |
| Carnival | Ticket claim reminder, goals display, Zombie Shootout hit boxes and lamp timer, and a solver for the fruit digging game. | missing (carnival sidebar lines on the scoreboard) | M-L | Server text; the dig solver needs the game's rules; goals as scoreboard rows |
| Great Spook | Primal Fear data on screen, a sound when the next fear can spawn, answers for the maths and speaking fears (shown, not sent), trick-or-treat chest alert. | partial (spooky sidebar lines; event reminder) | S-M | Server text |
| Jerry event | Highlights Jerries in a Jerrypocalypse and draws a line to your own. | missing | S | Nothing special |
| Winter gifts | Marks players you have not gifted yet, counts unique players gifted, tracks what your gifts gave. | missing | M | Server text; a counter on the scoreboard |
| Frozen Treasure tracker | Counts what the treasures gave and ice per hour; hides their chat lines. | partial (treasure ESP) | S-M | Server text; rows on the profit card |
| Winter island extras | Offers the warp when a Reindrake spawns; says when Jerry's Workshop opens if you try to enter out of season. | partial (island closing time on the scoreboard; party share for rare catches) | S | Server text |
| Mayor overlay | Mayor, minister and election candidates with perks, also outside SkyBlock. | partial (scoreboard: mayor with perks and minister) | S-M | Election data is already fetched; candidates as rows in the calendar menu |
| Calendar extras | Shows which legendary pet Oringo will sell at the next Traveling Zoo; coloured month names. | missing | S | Data: Oringo rotation (game fact) |
| Year-of events | Shiny Orb lines and tracker with a Pig pet warning; Beach Ball flight line and counter with Fishy Treat shop value; Witch stew helper. | Beach Ball done (27.12.2026, `seal/`), the others missing | S-M each | Server text; only while that mayor year runs |
| Anniversary / Century cake | Daily task marks, team finder for cake slices, invitation highlight, ticket timer, cake soul alert and offline cake counter. | missing | S-M | Server text; rare event, low value |

## Bingo

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Bingo card on screen | Your goals as a list while you play, with picks to pin, hints for hidden goals and the time until the next hint. | missing (Bingo sign in chat and on the scoreboard only) | L | **NEW HUD CARD**; card menu lore; data file: goal hints (SkyHanni-REPO, MIT) |
| Bingo card menu extras | Goal rank as a number on the slot, "found by" info, community goal change since the last look. | missing | S | Menu lore |
| Short Bingo chat | Skill level-ups, collection steps and new areas in one line each. | partial (reward blocks in one line in general) | S | Server text |
| Minion craft helper | Shows how many more items you need to craft the next minion tiers from what you carry. | partial (next-tier card inside a minion's menu) | M | **NEW HUD CARD** (or lines in the crafting menu); recipes exist |

## Crimson Isle

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Ashfang fight | Ability-block cooldown, time until the underlings are pulled back, Gravity Orb and Blazing Soul markers, blazes in their colours, particles and splashes hidden. | missing | M | Observation on the server (entities, timings) |
| Quest items from the sacks | For fetch quests, Sirih and Pablo: one key gets the needed item from the sacks. | partial (Reputation Helper says what you need; Pablo's flower as a title) | S | A key (SackFetch exists); no chat line |
| Miniboss respawn timers | Countdown until each Crimson miniboss is back. | partial (title when one spawns near you) | S-M | Respawn times (game facts); rows on the Reputation HUD |
| Sulphur box | Boxes the nearest sulphur block for the Skitter. | missing | S | Nothing special (block scan) |
| Exes, Wais, Zees hit boxes | Shows the hit boxes of the three. | missing | S | Nothing special |
| Avorius helper | Helps with the Avorius NPC task. | missing | S-M | Unclear from the list what it shows; check on the server |

## The End

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Dragon / Protector weight | Your loot weight during a dragon or Protector fight. | missing (sidebar dragon lines on the scoreboard) | M | Weight formula (wiki facts); a scoreboard row |
| Dragon profit | Loot of each dragon against the eyes you placed. | missing | M | Server text; rows on the profit card |
| Draconic Altar tracker | What sacrifices gave and what they cost. | missing | S-M | Server text; rows on the profit card |
| Ender Node tracker | Items and profit from Ender Nodes and Endermen. | partial (nodes counted on The End card) | S | Server text |
| Zealot variants | Zealots holding chests and Bruisers in their own colour. | partial (rainbow zealots, special zealot title) | S | Held item check |

## Rift

All rows in this section are **Rift**.

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Rift timer details | Time left with max time, percentage and each gain or loss. | partial (low-time titles; Rift Time stat on the scoreboard) | S | Action bar text; scoreboard row |
| Rift Guide marks | Marks open tasks in the Rift Guide. | missing | S | Menu lore |
| Shy warning | Title when a Shy is about to steal time. | missing | S | Server observation |
| Larva and Odonata highlight | Marks larvas and Odonatas while you hold the hook or the bottle. | missing | S | Entity look |
| Agaricus Cap countdown | Time until a brown cap turns red and can be broken. | missing | S | Growth time (game fact) |
| Volt warning | Title and area while a Volt charges lightning; Volt colour by mood. | missing | S-M | Server observation |
| Kloon hacking solver | Marks the right button and tells the colour to pick in the hacking menu. | missing | S-M | Menu layout |
| Crux Talisman progress | Shows the talisman's bonuses and progress. | missing | S | Item lore; tooltip line |
| Mirrorverse solvers | Invisible laser-parkour blocks, dance room steps ahead of time, upside-down parkour and lava maze path, crafting room hologram. | missing | L | Fixed layouts measured on the server (four separate rooms) |
| Living Metal | Suit progress and a marker moving from the metal to its next block. | missing | S-M | Server observation |
| Defense blocks | Lines from defense blocks to their mob, particles hidden. | missing | S | Server observation |
| Flying mote orbs | Highlights orbs in the air and hides their particles. | partial (motes counted per hour) | S | Entity look |
| Motes extras | Motes price with the burger bonus, motes value of an open chest. | partial (motes price in tooltips) | S | Burger stacks from the tab list |
| Blood Effigies | Where the broken ones are and when they come back. | partial (effigy sidebar line on the scoreboard) | S-M | Positions (game facts); respawn text |
| Wilted Berberis helper | Shows which berberis to break next; mutes its sound when not farming. | missing | S-M | Particle observation |
| Horsezooka hider | Hides horses while you hold the Horsezooka. | missing | S | Nothing special |
| Vermin | Highlights vermin in the West Village and counts what you vacuumed. | missing | S | Entity look |
| Punchcard | Marks players you have not punched yet. | missing | S-M | Server text |
| Splatter hearts | Highlights the hearts in the splatter fight. | missing | S | Entity look |
| Bacte fight | Phase display, tentacles with hit counts, Blobbercyst highlight, a warning outside the arena. | missing | M | Server observation |
| Snake highlighter | Marks the Living Cave snakes by state and shows whether to hit head or tail. | missing | M | Block-change observation |
| Sun Gecko helper | Health, combo, combo timeout and modifiers of the Sun Gecko fight. | missing | S-M | Server text; reuse the boss card |
| Timite | Countdown until Timite changes or expires; tracker for ores, time and profit. | missing | S-M | Timings (game facts); rows on the profit card |
| Ubik's Cube | Reminder and timer for the next cube use. | missing | S | Server text |
| Vampire slayer extras | Killer Spring and Blood Ichor highlighted with a line; co-op members' bosses marked. | partial (Twinclaws, Mania and steak chips on the boss card) | S | Entity look |
| Enigma soul extras | A helper for the Buttons soul (unpressed buttons marked). | partial (/sg enigma for the souls) | S | Button positions |

## GUI / HUD

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Custom text on the HUD | A free text element with colours and line breaks. | missing | S | **NEW HUD CARD** |
| Real-world clock | Your computer's time on screen. | missing (not confirmed: the scoreboard shows SkyBlock time) | S | A scoreboard line, no card |
| Skill progress extras | Custom level goals, overflow levels past the cap, all skills at once. | partial (skill XP bar; XP per hour and time to the next level) | M | Data: XP tables past the cap; all-skills view would be a **NEW HUD CARD** |
| SkyBlock XP on the XP bar | Uses the XP bar for SkyBlock level progress. | missing | S | SkyBlock XP from the tab widget |
| Tab list player sorting | Sort players by level, name, friends / party / guild; hide parts of each entry. | partial (glass tab list with heads and ping) | M | Friend and party lists (already learned from chat) |
| Roman numerals everywhere | Roman numbers become digits in all text, not only enchantments. | partial (enchantment levels as numbers) | S-M | A text hook; FPS check |
| Glowing dropped items | Gives a glow to dropped items Hypixel does not glow. | partial (rarity tint on dropped items) | S | Nothing special |
| Player trails | A line behind you and behind arrows in flight. | missing | S | Cosmetic; low value |
| Time in Limbo | Shows how long you sit in Limbo and since when you were kicked. | partial (title when you may rejoin after a kick) | S | Nothing special |

## Stats / Profile

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Playtime details | Adds Limbo time to /playtimedetailed and lets you copy the breakdown. | missing (session playtime on the scoreboard) | S | Menu lore; low value |
| Muted narrator warning | Warns when Minecraft's narrator is on but muted, which costs frames. | missing | S | Nothing special |

---

## Most valuable 30

Ranked by how much an everyday player would miss it. Features that need a new HUD card are marked.

1. **Items you should not click** - protects against selling or salvaging the wrong item; used in every shop and trade.
2. **Visitor shopping list** (new HUD card or scoreboard rows) - Garden players use it every visit cycle.
3. **Next visitor timer and full-queue warning** - small, daily, and the tab list already has the data.
4. **Crop milestones in the menu and milestone ETA** - the core progress number of the Garden.
5. **Pest spawn alerts** - a pest that goes unseen costs crops; only a title is needed.
6. **Jacob menu helpers** - unclaimed rewards and the fortune needed per medal are asked for constantly.
7. **Non-god potion effects with expiry warning** - everyone runs effects; today only the count is shown.
8. **RNG Meter progress** - every slayer grinder wants "bosses until the drop".
9. **Wrong slayer warning** - saves whole wasted grinds.
10. **Blaze slayer dagger helper** - the hardest slayer mechanic, half is already there.
11. **Boss health for non-slayer bosses** - dragons, Arachne and minibosses with the existing boss card.
12. **Flares in the orb card** - flares replaced orbs for many players.
13. **Bestiary menu helper** - kills to the next level right in the menu.
14. **More numbers on slots** - cheap, fits the "in place" rule, many small wins.
15. **Outbid warning and own auctions marked** - anyone who uses the Auction House.
16. **Copy underbid price and max items with purse** - two tiny tools traders use all day.
17. **Hoppity collection menu and missing egg places** - Hoppity's Hunt is played by almost everyone in spring.
18. **Chocolate Factory Time Tower alerts and upgrade info** - daily factory check, mostly titles and tooltip lines.
19. **Excavation profit** - the only Glacite activity without numbers in SkyGlass.
20. **Fillet value on trophy fish** - a single tooltip line every trophy fisher wants.
21. **Bait warnings** - fishing an hour without bait is a classic mistake.
22. **Griffin pet warning** - one title, saves a ruined Diana session.
23. **Experiment extras** - dry streak and ULTRA-RARE title for the daily experiments.
24. **Marked players** - friends and carriers found at a glance.
25. **Party shortcuts** - /pw, /pt, /pk are muscle memory from other mods.
26. **Composter upgrades and low alert** - an empty composter is lost money.
27. **Farming Fortune breakdown** - big, but the main planning tool for farmers.
28. **Moonglade Beacon solver** - a daily Galatea task.
29. **Dragon weight and dragon profit** - the reason people fight dragons.
30. **Bingo card on screen** (new HUD card) - essential, but only for Bingo players, one week a month.

## Not sure about

- **Own auctions marked / undercut BINs**: SkyGlass has order states "filled / outbid / undercut" in the market overlay; I could confirm them for Bazaar orders, not for your own auctions.
- **Real-world clock** and **paste into signs**: no clear hit in the source; they may exist inside the glass sign and scoreboard code.
- **Optimal speed for the tool in hand** was left out because SkyHanni ties it to Rancher's Boots; the warning itself could work without them.
- **Keys and click changes** (harp keys, shift-click in equipment, keys per farming tool, fusion keys, party !warp): each is one press for one action, but they sit close to "plays for the player" - marked as borderline, not decided.
- **Hotspot Radar solver, pest locator, wormhole locator** produce a point to walk to; I kept them as solvers, not as waypoint features.
- **Mirrorverse parkour paths** (Rift) show a way through a room; kept as solvers, but they could count as route features.
- **Avorius helper, Charmed visitor display, Crop Fever, Mantid bonus, Don Expresso, "Transparent Minecraft Farming"**: the list gives only a name; what they show must be looked up in the game.
- **Fixes for Hypixel bugs** (ghost entities, middle click, double click with daggers and rods, Diana spade music, particle colours) were not listed: whether they are needed on 26.2 / 26.3 cannot be told from a feature list.
- Several SkyHanni entries are for one-time events (2023 Halloween and winter, Easter 2024) and were skipped.
