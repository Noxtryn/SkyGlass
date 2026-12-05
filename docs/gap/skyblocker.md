# Gap list: Skyblocker features that SkyGlass does not have (yet)

Date: 5 Dec 2026. Research only - nothing in the project was changed.

**Read on the Skyblocker side (feature names and descriptions only, no code):** `FEATURES.md`, `README.md`, `lang/en_us.json` (all 2,248 lines).
**Read on the SkyGlass side:** the inventory (599 entries), `settings/Catalog*.java` (notes and keywords), and the source by keyword - every
row below was checked with a search in `skyglass-src/src/main/java/dev/skyglass` before it was called missing or partial.

**Left out on purpose (owner's decisions):** Dungeons, Kuudra, Rancher's Boots, anything that plays for the player (auto-reparty, auto-sent
messages on its own), crowd-sourced or web-socket features (shared egg / crystal / secret waypoints), the waypoint and route system
(ordered waypoints, imports, commission waypoints, chat waypoints), debug options, and options that only tune a feature SkyGlass has.

**Columns**
- **SkyGlass:** *missing* or *partial* (with what is already there).
- **Effort:** S = hours to a day, M = a few days, L = a big build.
- **Needs:** what it takes. **NEW HUD CARD** = would need a new card on the HUD or beside a menu - the owner approves those one by one.
  "soft" = draws through walls or marks blocks/mobs, so it belongs behind the soft-cheat lock (`.soft()`).

---

## 1. General / QoL

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Quiver warning | Warns when your arrows run low (around 50, 10, and empty). | partial - the arrow count is read and shown (scoreboard line, side bar), but nothing ever warns | S | chat message text of Hypixel's quiver lines; a title (`LuckShow.alert`), no card |
| Protect valuable consumables | Stops you from drinking or eating an item that is still "growing" (Bottle of Jyrre, Dark Cacao Truffle, Discrite, Moby Duck, Rosewater Flask) before it is done. | missing - Item Lock only stops dropping, NPC sale, salvage and trade | S | item data of those items from the real server (how the age is stored); only blocks a click |
| Hotbar slot lock | One key locks the hotbar slot itself, so whatever lies in it cannot be dropped. | partial - the lock is per item (L over an item), not per slot | S | nothing special |
| Item price lookup key | A key over any item opens the Bazaar or Auction House search for it. | partial - only the Museum list does this on click | S | nothing special (sends `/bz` or `/ahs`); no use on Ironman |
| Official wiki key | A second key opens the item on the official Hypixel wiki; also works on pets, visitors and calendar events. | partial - one key, community wiki only | S | the official wiki's address scheme; names of non-item things from lore |
| Abiphone call prompts | After a Trevor task, a slayer boss (killed or failed) or a finished commission, one click calls Trevor, Maddox or Queen Mismyla. | missing - only `/call` tab suggestions | S | chat message text of those moments; SkyGlass writes no chat lines, so a key or a short title ("press K to call Maddox") |
| Redial on bad signal | When an Abiphone call fails with "bad signal", one click calls again. | missing | S | chat message text |
| Config backups list | Keeps dated copies of the settings and restores one from a list. | partial - profiles, and a single backup from before 1.48 | S | nothing special |
| Command-argument shortcuts | A short word that replaces one word inside a longer command (not the whole command). | partial - whole-command shortcuts and own keys exist | S | nothing special |
| Calculator command | Type a sum after a command and get the result. | partial - the sign calculator exists, no command | S | nothing special (`/sg calc`, an answer to an own command is allowed) |
| Close menus on island change | A menu left open closes by itself when you change island. | missing (not found) | S | nothing special |
| Discord Rich Presence | Shows purse, bits or location and an own text in your Discord status. | missing | M | a Discord IPC library in the jar; local only, off by default |
| Feature tips | Rotating short hints about what the mod can do. | missing | S | would be chat lines in Skyblocker - in SkyGlass rather a "Did you know" row in the settings |

## 2. UI & Visuals

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Mob health bars | Draws a coloured bar under every mob from the health in its name tag; the numbers can be taken out of the name. | missing - only slayer bosses, rare sea creatures and Diana mobs show health | M | name tag formats (already parsed for ESP); per-entity cache for FPS; no card |
| Radial menus | Shows some menus (fast travel, storage, wardrobe, sacks, bank, collections, both toolkits) as a wheel around the mouse instead of a grid. | missing | M-L | menu layouts from the real server; every click stays the real slot's click |
| Equipment in the inventory | The four equipment pieces show beside the armour slots of the normal inventory; a click opens `/equipment` or `/stats`. | partial (unsure) - Equipment overlay and Live player HUD exist; I found no equipment slots in the plain inventory screen | S-M | the equipment SkyGlass already remembers from its overlay |
| Compactor / Deletor preview | Hovering a Personal Compactor or Deletor shows which items are set in it. | missing | S | item data of both from the real server; tooltip picture row |
| Builder's Wand / Ruler preview | Ghost blocks show where the wand or ruler would place blocks. | missing | M | the wand's placing rules (game facts); world drawing |
| Swing on abilities | Your hand swings when you use a right-click ability. | missing | S | nothing special |
| Night vision strength | A slider for how bright Night Vision is. | partial - Fullbright on / off | S | nothing special |
| Smooth teleport for more items | The glide also for Wither Impact (Hyperion and its kin), Sinseeker Scythe and Aspect of the Leech. | partial - Aspect of the End / Void and Etherwarp only | S-M | teleport distances of those abilities (game facts) |
| Jacob's medal backgrounds | In the list of your contests each entry gets its medal's colour behind it. | missing | S | menu / lore text of the contest list |
| Legacy attribute background | Items that still carry old attributes get a red background. | missing | S | item data; niche |
| Transparent skin pixels | Head items keep their transparent pixels, so the "filler" corners of menu heads vanish. | missing | S | nothing special (texture loading) |
| Hide fake players in Social Interactions | Hypixel's NPC "players" are left out of Minecraft's social screen. | missing | S | nothing special; niche |
| Block clicks on filler panes | A click on an empty glass pane of a menu does nothing. | partial - their empty tooltip is hidden and their texture stepped back | S | nothing special |

## 3. Item info & tooltips

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Evolving item progress | Tooltip line (and a small slot number) with how long an evolving item was held and how long it still takes. | missing | S | item data from the real server (Jyrre, Truffle, Discrite, Moby Duck, Training Weights); tooltip line |
| George pet price | What George pays for the pet under the mouse. | missing | S | data file: George's price per pet and rarity (check the NotEnoughUpdates-REPO); tooltip line; good for Ironman |
| Exotic armour line | Says under the name when a dyed armour piece has a colour it cannot normally have, and which kind (crystal, fairy, old fairy, spook, glitched, exotic). | missing | S-M | default colour per item (Hypixel's item list) + the known special colour lists (game facts); tooltip line |
| True hex colour | Shows the hex code of an armour piece's colour. | missing | S | item data; tooltip line |
| Value breakdown window | A key opens a window that lists every part of the estimated value with its share in percent. | partial - the tooltip shows the value and its biggest parts | S-M | nothing special (the estimate exists) |
| Item list: more than items | The item list also knows NPCs, mobs and mayors, and shows Kat upgrades and NPC shop offers as recipes. | partial - items, crafting and forge recipes, "bought from an NPC" | M | NotEnoughUpdates-REPO data (already used) |

## 4. Inventory / Search / Quick nav / Slot numbers

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Customisable quick-nav buttons | Up to 14 buttons around the inventory; each with its own icon, command, the menu it lights up for, and optional double click. | partial - a fixed row of eight shortcuts | M | a settings screen with an item picker (the item list can serve) |
| Slot number: Bestiary | The level of each mob family on its icon in the Bestiary menu. | missing (Bestiary card and level-up title exist) | S | menu / lore text from the real server |
| Slot number: attributes | The level of each attribute on its icon in the Attribute menu. | missing (Hunting Box card exists) | S | menu / lore text |
| Slot number: Essence shop | The level of each essence perk, and how much of each essence you own, on the icons. | missing (coins per essence in the tooltip exists) | S | menu / lore text |
| Slot number: Community Shop | The level of each account / city upgrade on its icon. | missing | S | menu / lore text |
| Slot number: Garden menus | Crop milestone levels, crop and greenhouse upgrade levels, chip levels on their icons. | missing (milestone on the scoreboard exists) | S | menu / lore text of three menus |
| Slot mark: guides | In the Power Stones guide a mark for learned / not learned; in the SkyBlock Guide the progress of each task group. | missing | S | menu / lore text |
| Slot mark: toolkit tools | A small mark on tools that also sit in the Farming or Hunting Toolkit. | missing (only the empty-Huntrap guard) | S | item names in the toolkit menus |
| Bazaar quick amounts | Three buttons with your own amounts on the buy-order amount sign. | missing | S | nothing special; no use on Ironman |
| Bazaar "max" word | Typing "max" in an amount sign fills in the largest amount the menu offers. | missing (the sign calculator exists) | S | menu / lore text ("Buy up to ...") |
| Bazaar order tracker | In an item's order book your own orders are marked; a line says how many you have in how many orders. | partial - your orders show filled / outbid in the market overlay | S | menu / lore text |
| Bazaar reorder helper | Holding Ctrl while cancelling an order copies the unfilled amount. | missing | S | menu / lore text; clipboard |
| Copy underbid price | Opening "Create BIN Auction" copies the lowest BIN minus one coin. | missing | S | nothing special (prices are there) |
| Search overlay filters | In the AH search: only max-level pets, and a star count for dungeon items; also for the Cosmetics Auction House. | partial - suggestions and history | S | menu text of the cosmetics market |
| Experiments: wrong clicks stopped | In the Experimentation Table a click on the wrong slot is not sent. | missing - the right one is only marked | S | nothing special; only stops a click |
| Plain crafting table | The big craft menu looks and works like a small vanilla crafting table. | partial - glass restyle only | M | menu layout; low value |

## 5. Chat

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Chat rules screen | A screen to make and edit rules: name, text or regex, case, partial match, the islands it works on, and as outcome hide / replace / title / action bar / toast with icon / sound. | partial - rules by command only (`/sg rule hide, title, sound, replace`, regex between slashes); no screen, no island limit, no toast or action bar, one sound | M | a settings page (no card) |
| More hidden lines | Hides "rare crop" lines, slayer miniboss spawn lines and the Hellion Shield line. | partial - 19 filters, these three not (the Hellion line gets a title but stays in chat) | S | chat message text |
| Confirmation helper | When chat asks yes / no (Trevor's task, for one), a click anywhere within a minute answers yes. | missing | S | chat message text of the prompts; one click = one command (owner to decide if that is fine) |
| SkyBlock XP notice | Tells you when you gain SkyBlock XP. | missing | S | action bar text; in SkyGlass a gain pop-up on the scoreboard, not a chat line |
| More tab suggestions | Suggestions for `/chapters`, the RNG meter command, and every item name after `/ahs` and `/bz`. | partial - `/warp`, `/call`, `/gfs`, `/viewstash`, `/joininstance`, party and friend commands; `/ahs` and `/bz` only with a few examples | S | item names (already loaded) |

## 6. Mining

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Client-side break animation | The cracks on a block follow your real Mining Speed instead of the server's laggy stages; optional sound when it should break. | partial - break timer under the crosshair with ping offset | M | Mining Speed from the tab list, block strengths (data file) |
| Pickobulus helper | Outlines the blocks Pickobulus would break where you look; a readout with how many blocks, the powder and the pity it would give. | missing - only the READY title | M | the ability's radius (game facts); the readout is a **NEW HUD CARD** (or a line under the crosshair) |
| Unbreakable carpet highlight | Marks the carpets that sit inside ore veins in the Dwarven Mines and cannot be mined. | missing | S | block check in view; soft |
| Pickonimbus blocks left | The Pickonimbus 2000's remaining blocks as a bar on the item. | partial - drill fuel and charges bars | S | item lore / data |
| Fossil Muncher solver | Helps with the Fossil Muncher. | missing | S-M | menu / chat text from the real server (I could not tell from the description what exactly it shows) |
| Corpse sharing | Reads corpse coordinates other players post and marks them; your own find can be told to the party. | partial - corpse ESP, keys, profit; generic [Go] on coordinates | S | chat formats of the shared lines; own share only on a key |
| Corpse loot history | A screen with every corpse you looted and what it gave. | partial - profit per corpse and on the money card | S | nothing special |

## 7. Farming / Garden

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Garden plots map | A small 5 x 5 map of your plots beside the inventory: click a plot to teleport, infested plots are marked, buttons for the desk and the spawn, own icon per plot. | partial - a key to teleport to an infested plot, plot borders, pests on the scoreboard | M | tab list "Pests" widget; a card beside the inventory = **NEW HUD CARD** |
| Visitor shopping list | One list of everything all waiting visitors want, grouped, with amounts to copy and a click that opens the Bazaar for the item. | partial - cost card per visitor, stock tooltip on Accept Offer, rare-reward guard | S-M | a list on screen = **NEW HUD CARD**; on Ironman stock instead of the Bazaar |
| Contest pest highlight | Pests that drop the crop of the running Jacob's contest glow in their own colour. | missing - all pests glow alike | S | pest-to-crop table (game facts), the contest crop from the scoreboard |
| Stereo Harmony helper | Pests that match the vinyl you play glow blue; in the vinyl menu the one that fits the contest crop is marked. | missing | S | menu text of the vinyl menu, tab list |
| Greenhouse layout import | Paste a layout link from SkyMutations or SkyShards and see it as ghost plants in your greenhouse, the mutation slot marked; save links as named presets. | partial - own mutation planner that marks one planned field | M | the link format of those two sites (not server data) |

## 8. Foraging & Hunting / Galatea

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Sweep overlay | Marks the logs your next hit (or thrown axe) will take with it. | missing - sweep and toughness are on the card | M | sweep from the tab list, the tree's toughness; world drawing |
| Beacon tuner solver | In the Moonglade Beacon's "Tune Frequency" menu it shows how often to click each control. | missing - only the "beacon empty" title | S-M | menu / lore text from the real server |
| Forest Temple solver | Shows how many turns each terracotta block needs (right click forward, left click back). | missing | M | block states of the puzzle from the real server (`/sg dump nearby`) |
| Desert Temple solver | Shows the order of the buttons for the first puzzle and the direction every statue must face for the second. | missing | M | block / entity dump of both puzzles |
| Rockmite mound highlight | Marks the mounds in the Safari's cavern biome that hide Rockmites. | missing - the Safari list only says "break the mounds" | S | the mound's block type (dump); soft |
| Syphon-ready shards | In the Hunting Box the shards you own enough of to level their attribute are framed. | partial - the card lists how many each still needs | S | nothing special |
| Hide the freeze overlay | No frost edge on screen in the Safari's icy biome. | missing | S | nothing special |

## 9. Fishing

No gaps found. Everything Skyblocker lists (bite alert and sound, bobber timer with the 20 s colour, hook timer at the crosshair, sea
creature counter with cap and timer alerts, rare creature alerts, hiding other rods) exists in SkyGlass, mostly with more around it.

## 10. Slayer & Combat

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Mute slayer sounds | Switches off the noise of a fight: Blaze (fire, lava, fireballs, lightning), Spider (bats, silverfish, skeletons), Wolf, Enderman. | partial - only the enderman death sound and phantoms | S | sound ids |
| Other players' miniboss alert | A title when someone else's slayer miniboss spawns near you, with its name. | partial - the Park's "tag every miniboss" does it there; elsewhere only your own | S | nothing special (minibosses are already found) |
| Hide Sven pup name tags | The pups' name tags are not drawn. | missing | S | nothing special |
| Unclaimed slayer rewards | In Maddox's menu the level rewards you have not collected are framed. | missing | S | menu / lore text |

Present and not listed: boss and miniboss titles, glow or box, kill time and personal best, bosses until level-up, Voidgloom beacon / Yang
Glyph timer, laser timer, heads, Inferno attunement and pillar countdown, Bloodfiend Twinclaws / Mania / steak.

## 11. Crimson Isle

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Dojo helpers | Live help inside each of the seven tests: Force (bad zombies outlined, a despawn timer), Stamina (the gaps in the walls), Mastery (when to release the bow, a path), Discipline (which zombie fits the sword in hand), Swiftness (the newest wool block), Control (where to aim), Tenacity (each fireball's path and where it lands). | partial - only the Dojo progress screen with your best scores | M-L (seven small pieces) | block / entity dumps from each test on the real server; world drawing, no card |
| Wider fog | The Crimson Isle's close nether fog is pushed back. | missing | S | nothing special |

## 12. The End

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Ender node highlight | Marks ender nodes in the world so you find them. | partial - mined nodes are counted on the card | S-M | how a node shows (particles / block, game facts); soft |
| Endstone Protector stage and place | Shows which stage the golem is at and at which of its six places it will rise, with a marker. | missing - only its health on the scoreboard during the fight | S-M | tab list / scoreboard text for the stage; the six places (game facts); a scoreboard line, no card |

## 13. Rift

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Rift: Mirrorverse helpers | Markers that lead through the Mirrorverse rooms. | missing | M | positions (game facts, measured or from a MIT repo); can sit in the waypoint library |
| Rift: Effigy markers | Shows where the Blood Effigies stand and which are still inactive. | partial - the scoreboard row shows their state | S | six positions (game facts) |
| Rift: healing melon hint | A title in the Bloodfiend fight when your hearts drop under a set number: eat the melon now. | missing - Twinclaws, Mania and steak exist | S | health from the action bar |
| Rift: Blobbercyst glow | The Blobbercysts of the Bacte fight glow. | partial - possible by hand with Custom Mob ESP | S | mob name; soft |
| Rift: McGrubber stacks | The motes price in tooltips counts your McGrubber burgers (found by itself or set by hand). | partial - motes price without the bonus | S | chat message text of the burger / orb lines |
| Rift: health as hearts | In the Rift the health bar counts in hearts or half hearts as the Rift does. | unsure - not found in the bars | S | action bar text in the Rift |

Present: Enigma Souls (`/sg enigma`), Rift time titles, motes price, scoreboard rows.

## 14. Events & notifications

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Own reminder times | Per event several lead times ("5 m and 30 s before") and a choice of sound. | partial - one title a minute before, per event on / off | S | nothing special |
| Upcoming events list | A list of the next events with "starts in / ends in"; a click warps there. | missing - SkyGlass's own event card was taken out in 1.56.29 | S-M | a card beside a menu = **NEW HUD CARD** |
| Carnival: Catch a Fish | The golden fish glow. | missing - Carnival only as scoreboard rows | S | entity name / look (dump); soft |
| Carnival: Zombie Shootout | Lit lamps get an outline and each kind of zombie its own glow colour. | missing | S | block and entity facts (dump); soft |
| Century raffle marks | Raffle tasks and prizes are coloured by done / open and claimed / unclaimed. | missing - scoreboard rows only | S | menu / lore text |
| New Year Cake helper | Once the cake bag was opened, cakes you lack show green and cakes you own red (in the bag and on the Auction House). | missing - the year is drawn on each cake | S | cake bag menu; a small saved list |
| Jerry timer | Tells you when the wait for the next hidden Jerry is over (Jerry as mayor). | missing | S | chat message text; a title |
| Maths teacher (Great Spook) | Shows the answer to the teacher's sum. | missing | S | chat message text; show only - never send the answer by itself |

## 15. Museum

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Museum list: sort and filter | The list of missing items can be sorted by coins per SkyBlock XP or by craft cost, filtered by armour / weapons / rarity, and says what an item is crafted from and what else a donation counts for. | partial - missing items, cheapest first, XP each, click to search | S | nothing special (prices, recipes and XP are there) |

## 16. Profile viewer

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Profile viewer (`/pv name`) | Opens any player's profile: skills, slayers, collections, inventory, ender chest, backpacks, wardrobe, pets, accessory bag, net worth and Magical Power. | missing - only the Diana profile of SkyGlass users | L | another player's profile data: Hypixel's API needs a key or a relay server - against the "no third-party server" rule unless the owner allows one (prices already come from two public services) |

## 17. Customisation (items, armour, names)

All of it is local: only you see it. Kept per item by its SkyBlock uuid.

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Rename items | Give an item your own name, in one colour or a gradient. | missing | S-M | nothing special (a small screen, a saved map) |
| Own armour colour | Pick any colour, or a real SkyBlock dye, for a leather armour piece. | missing | S | list of dye colours (game facts) |
| Animated dyes | An armour colour that fades between two colours with a set time and delay. | missing | M | nothing special |
| Armour trims | Put any trim pattern and material on a piece. | missing | S-M | nothing special |
| Own head texture | Another head texture on a helmet that is a player head. | missing | M | a head picker (the item list has the textures) |
| Model and glint override | Show an item or armour piece with another item's model; force the enchant glint on or off. | missing | M | nothing special |
| Customise screen | One screen for all of the above with your player in the middle, and a small button for it in the inventory. | missing | M | a settings-style screen, no card |

## 18. Bars / HUD

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Speed bar | A bar for your Speed. | missing - health, mana, XP, defense, vitality, skill XP exist | S | Speed from the tab list's stats; a bar in the existing bars, no card |
| Air bar | A bar for your breath under water. | partial - only the "running out of air" alert | S | vanilla air value; a bar, no card |
| Tab widgets on the HUD | Any widget of Hypixel's tab list can be put on the screen as its own box, per island. | partial - tab info goes into scoreboard lines; fixed cards per activity | L | many **NEW HUD CARDS** - against "no 1000 HUDs"; listed for completeness |

## 19. Misc / other islands

| Feature | What it does | SkyGlass | Effort | Needs |
|---|---|---|---|---|
| Treasure Hunter solver (Barn) | Turns the Treasure Hunter's hint into the place to dig. | missing | S | hint-to-place table (game facts), chat message text |
| Hungry Hiker solver (Barn) | Says which item the Hungry Hiker wants from his hint. | missing | S | hint-to-item table (game facts), chat message text |
| Hidden relics (Spider's Den) | Markers for the 28 relics, found ones remembered. | missing | S-M | positions (data file from a MIT repo, or measured); fits the waypoint library like the fairy souls |
| Item list mods | SkyBlock items and recipes inside REI / JEI / EMI. | missing - SkyGlass has its own item list | M | their plugin APIs; low value |

---

## Counts

| Area | Gaps |
|---|---|
| General / QoL | 13 |
| UI & Visuals | 13 |
| Item info & tooltips | 6 |
| Inventory / Search / Quick nav / Slot numbers | 16 |
| Chat | 5 |
| Mining | 7 |
| Farming / Garden | 5 |
| Foraging & Hunting / Galatea | 7 |
| Fishing | 0 |
| Slayer & Combat | 4 |
| Crimson Isle | 2 |
| The End | 2 |
| Rift | 6 |
| Events & notifications | 8 |
| Museum | 1 |
| Profile viewer | 1 |
| Customisation | 7 |
| Bars / HUD | 3 |
| Misc / other islands | 4 |
| **Total** | **110** |

Rows that would need a NEW HUD CARD: Pickobulus readout, Garden plots map, Visitor shopping list, Upcoming events list, Tab widgets on the HUD.

## Most valuable 30

Ranked by what everyday players would miss most when they switch from Skyblocker.

1. **Mob health bars** - seen in every fight on every island; the most visible thing Skyblocker has that SkyGlass lacks.
2. **Quiver warning** - cheap, and an empty quiver ruins a boss; the count is already read.
3. **Garden plots map** - farmers teleport between plots all day; one key for infested plots is not the same.
4. **Customisable quick-nav buttons** - Skyblocker users have their own 14 buttons and will look for them first.
5. **Slot numbers pack** (Bestiary, attributes, Essence shop, Community Shop, Garden menus, guides) - seven small rows, every menu readable at a glance; fits "data in place".
6. **Abiphone call prompts** - slayer grinders call Maddox after every boss, trappers call Trevor after every animal.
7. **Rename items and own armour colour / trims** - the cosmetic feature people show off; purely local.
8. **Chat rules screen** - the rules exist, but by command only; a screen makes them usable for everyone.
9. **Visitor shopping list** - one list for all visitors saves opening each one.
10. **Protect valuable consumables + evolving item progress** - one wrong click on a Jyrre bottle costs weeks.
11. **Mute slayer sounds** - Blaze and Voidgloom fights are loud for hours; a few sound ids.
12. **Speed bar and air bar** - Skyblocker's bar set is complete, SkyGlass's is two short.
13. **Equipment in the inventory** - seen every time the inventory opens.
14. **Bazaar helpers** (quick amounts, "max", reorder, underbid, order tracker) - daily for non-Ironman players; five tiny pieces.
15. **Dojo helpers** - the Dojo is hard without help and part of the Crimson reputation path SkyGlass already plans for.
16. **Hotbar slot lock** - many players lock the slot of their weapon, not the item.
17. **Pickobulus helper** - used on every cooldown while powder or gemstone mining.
18. **Client-side break animation** - makes mining feel right at high ping; goes well with the break timer.
19. **Contest pest highlight and Stereo Harmony helper** - every contest hour.
20. **Ender node highlight and Protector stage** - the two End things players ask a mod for besides zealots.
21. **Sweep overlay** - Galatea foragers see what a hit will take before they swing.
22. **Beacon tuner solver** - the beacon is tuned many times a day; SkyGlass already tells when it is empty.
23. **Forest and Desert Temple solvers** - done once per player, but nobody remembers the answers.
24. **Other players' miniboss alert + unclaimed slayer rewards** - small, and complete the slayer page.
25. **Rift pack** (Effigy markers, healing melon, Mirrorverse) - closes the Rift after the Enigma Souls.
26. **Carnival helpers** - short event, but both games are hard to read without the glow.
27. **New Year Cake helper** - cake collectors need exactly this list.
28. **Radial menus** - a loved look, but a big build for a look.
29. **Museum sort and filter** - "cheapest SkyBlock XP first" is how the museum is filled.
30. **Discord Rich Presence** - asked for by many, needs a library in the jar.

Not in the 30 on purpose: the Profile viewer (very popular, but it needs a relay server or an API key - the owner's call first).

## What I was unsure about

- **Equipment in the inventory** and **Rift health as hearts**: not found by search; they may exist under names I did not try.
- **Fossil Muncher solver**: the language file only names it; what it shows needs a look on the real server.
- **Confirmation helper** ("click anywhere = yes") and **corpse sharing**: one click or one key each, but the owner should say whether they count as "playing for the player". Skyblocker's automatic versions (auto-share corpses, auto-accept reparty, maths answer sent by itself) are left out.
- **Profile viewer**: left in as one row because it is a headline feature; it conflicts with the third-party-server rule.
- **Teleport target box for Instant Transmission**: Skyblocker has it; SkyGlass removed its own in 1.56.10 on the owner's wish, so it is not listed as a gap.
- **Tips, item-list mods, tab widgets on the HUD**: listed for completeness, but they go against SkyGlass's own rules (no chat lines, no "1000 HUDs").
- Hunting critters (Hideonleaf, Coralot, Shellwise, Invisibug, Blue Jay, Hideonsun, Hideonfloor, Duplico, Bloodbat, sparkling ones): Skyblocker has a switch per mob; SkyGlass's "Mob ESP: every critter" with its per-mob list covers them, so none is listed.
