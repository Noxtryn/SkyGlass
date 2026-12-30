# SkyGlass - the older guide

These sections were written for the first versions (1.4 to 1.9) and describe the overlays, the chat, mining, items, the trackers,
navigation and the HUD editor as they were then. Much has been added and changed since: what is current stands in
[CHANGELOG.md](../CHANGELOG.md), version by version.

## Overlays

SkyGlass replaces the cramped chest menus with compact, rounded, glassy overlays:

| Menu | Overlay |
|---|---|
| Ender Chest / Backpacks / Storage | All pages as big cards, **3 per row** (2 rows visible, scroll for the rest; `storageRows` / `storageColumns` in the config), search, favourites, your inventory exactly in the middle at the bottom |
| Wardrobe | Up to 27 slots at a glance: one row of 9 cards per page, 3 rows. Each card shows **your player wearing the armor** (hover a body part for that piece; can be switched back to four symbols in `/skyglass`) |
| Equipment Sets | Same layout as the wardrobe (necklace, cloak, belt, gloves) |
| Equipment | One card with necklace / cloak / belt / gloves, inventory next to it |
| Chat | Glassy rounded chat panel with the tabs **All / Public / Party / Guild**, animated messages, active also with the chat closed (see below) |
| Loadouts | Compact cards in rows of **6, four rows = 24 slots**: three columns **equipment (4) - armor (the player in it) - HOTM / HOTF / power stone / tuning** |

Wardrobe, Equipment Sets and Loadouts have no captions and no search:

* **Left click** selects (equips) the entry, **right click** sends the right click to the real slot - the server's own
  edit. Entries on pages that are not loaded yet show as dim ghost cards; one click flips to that page and fills them in.
* **Rarity**: every item gets a tile in its SkyBlock rarity colour (read from the rarity line at the end of the lore),
  in the storage, the inventory, the equipment pieces and the loadout symbols; the wardrobe figure shows the four
  piece rarities as a thin bar on its left edge. Common items are tinted too (can be turned off); strength and on/off are in `/skyglass` > Rarity.
  The colours are the standard SkyBlock ones; the overlay draws its own tiles, so other mods' slot backgrounds do not
  show through it. **The same tile is drawn everywhere else too**: behind the items of the hotbar and the off-hand slot, in
  the normal inventory (armour slots included), in every chest, menu, crafting, anvil and creative screen that is not a glass
  overlay, and behind the item on the cursor. `/skyglass` > Rarity has separate switches for "Hotbar and off-hand" and
  "Inventory, menus, cursor". Items without a rarity line in their lore get no tile.
* **Inventory and hotbar**: the player inventory, chests and every SkyBlock menu (they are chests), shulker boxes, hoppers,
  dispensers and the crafting table are drawn as one rounded glass card with a rounded dark tile behind every slot (vanilla's panel
  texture is not drawn at all); the player model sits in its own recessed tile, the labels are light, the hovered slot gets a
  rounded highlight. The hotbar is a glass bar with a tile per slot, a glowing accent ring as selection and a glass card for the
  off-hand slot. Screens that paint extra widgets into their background (furnace, enchanting table, creative tabs, ...) keep their look.
  Switches: `/skyglass` > Inventory and HUD.
* **Status bars and inventory panel** (above the hotbar, three layers): the hotbar at the bottom, the **XP bar** directly above it
  (same width, light green, fills left to right), above that **health** (light red, left half) and **mana** (light blue, right half)
  with a small gap in the middle. They are glass bars whose coloured fill is the real progress; the empty part is the glass
  background. A small dark glass capsule with light-grey text and a rim in the bar's colour sits half over the top edge of each bar (only the current number: XP, mana, HP). Health and
  mana come from the SkyBlock action bar (`1,500/1,500❤`, `120/500✎ Mana`); without that data the bars fall back to vanilla health
  and the XP bar (mana is hidden). The vanilla hearts, armour, food and XP bar are hidden while the bars are on (by default only on
  SkyBlock). **Inventory panel**: a glass panel with the 27 slots of the main inventory (rarity tiles, stack counts), clearly above the
  bars *and above the position of the vanilla action bar*; it hides while an inventory screen is open and the selected item's name pops up above it.
  **Defense** (green, left of the hotbar) and **vitality** (red, right of the hotbar) are small upright glass bars without a number. A **skill XP
  bar** in the mod's own style (name and gain on the left, percentage on the right, in the colour of the skill) sits centred above the health and
  mana bars, narrower than they are, and shows for about five seconds after "+3.5 Mining (37.58%)". The **SkyBlock action bar is removed entirely**
  by default (everything it said is shown by these bars, the board and the skill bar). The action bar is read by words (health / mana / defense /
  vitality), symbols and colours, and by its order as a last resort, so it does not depend on the exact symbols. Switches: `/skyglass` > HUD
  (*Glass health/mana/XP bars*, *Bars only on SkyBlock*, *Numbers on the bars*, *Hide SkyBlock action bar*, *Defense and vitality bars*,
  *Skill XP bar*, *Inventory panel (27 slots)*).
* **Rarity everywhere**: besides the tiles in the hotbar, inventory, menus and on the cursor, **tooltips are dark glass (almost opaque, close to black,
  a thin sheen) with a border in the item's rarity colour**, and **dropped items and items in item frames glow in their rarity colour** (the outline effect of the
  glowing status; it also shows through walls). Each of these has its own switch in `/skyglass` > Rarity.
* **Tab list**: a glass version of the player list, laid out like SkyBlock's own: one framed glass panel with a rounded card per
  column (all the same height, each as wide as its own widest line), the column titles ("Players (23)", "Info", "Upgrades")
  centred with a fine line under them. Every column is its own tinted glass in the colour of its title (players green, info blue,
  stats red, ...; no two columns share a colour). "Key: value" lines (Area, Server, Bank, Strength, ...) put the key on the left and
  the value flush right, so the numbers of a column line up; headings in the middle of a column ("Skills", "Pet") get a fine line
  running on to the card's edge. The server's header text as a glass capsule above (the footer text below, e.g. "Ranks, Boosters & more!", is hidden by default and can be switched on), and a soft fade-in. Lines start flush at the card's
  edge (SkyBlock's leading spaces are dropped); player heads are drawn only in the "Players" list (everywhere else, e.g. on other
  servers, every line gets one); "and 5 other players..." and the empty padding lines get none. Vanilla stops at 80 entries
  (four columns); the glass list shows up to 120 lines. **Players**: no player twice, and only **one column** of them: when there are more than
  fit, the last line of that column says "+ N players" (N = how many are not shown; the server's own "and 5 other players..." is added to it).
  Every widget line is kept (SkyBlock's other columns: info, stats, upgrades, ...). **The real players that SkyBlock sends after its 80 widget lines are not drawn**
  (they are the same people as the "Players" list, so the list used to show everybody twice); the title's number ("Players (23)") decides what "+ N players" says.
  The whole tab list is **100 %** by default (since 1.42.2; it was 80 %) and sits below the boss bars when there are any. `/skyglass` > HUD > Tab list: on/off, **size (50-120 %)**, width (100-180 % of the
  text width, default 100 %), player heads, footer text (off by default), ping bars (on by default since 1.42.2, shown only for entries that have a ping).
* **FPS | Ping | TPS**: at the very top left, **three rounded pills of dark grey glass** (light rim, sheen on top): the label in **white**
  ("PING:"), the number in its colour - FPS **pink**, ping **blue**, TPS **green** - and a thin meter in that colour under it that glides to how
  healthy the number is (more FPS, less ping, more TPS = fuller).
* **Teleport preview and smooth teleport** (`/skyglass` > Tools): while you hold an Aspect of the End / Void (or the Etherwarp Conduit) the spot it would put you on is outlined:
  for Instant Transmission a player-sized box at the last place in front of you with room for feet and head (AOTE 8 blocks, AOTV 12, +1 per Transmission Tuner), for Ether
  Transmission (sneaking, with the Etherwarp Merger) the block you look at, up to 57 blocks (+1 per tuner) - accent colour when there is room on top of it, red when there is not.
  A teleport within a second of using such an item does not snap the camera: it glides there in about 0.14 s (fast at first, then slowing).
  FPS and ping come from the game, **TPS from the spacing of the server's world-time packets** (one per 20 ticks, the same trick SkyHanni uses; "--" until two have arrived).
  Hidden while F3 is open. `/skyglass` > HUD > Top of the screen.
* **Boss bars / event banner**: SkyBlock shows its events and objectives ("PASSIVE EVENT 2X POWDER RUNNING FOR 06:21") as boss bars, and so do the real boss fights.
  They are drawn as glass capsules at the top centre: the text in the server's colours, a slim glass bar below it in the bar's colour (with the notches of segmented bars) and a rim in that colour.
* **Active set**: the card that is currently equipped / selected is green, has a second outline, a check badge in its
  corner and a green bar at the bottom edge.
* **Heart** (top right of every card): red = favourite, grey = not. Up to **5** favourites per menu. As soon as there
  are favourites, the overlay opens showing only them and shrinks around them. The small heart button next to Edit
  switches between "favourites only" and "show all" (needed to pick more favourites). While you pick, the full view
  stays; the favourites view returns the next time the menu is opened.
* **Edit** (bottom) switches to the normal Minecraft/Hypixel menu. A small "Glass" button in the corner brings the
  overlay back. The Equipment menu has the same Edit button.
* Keys **1-9** select slot 1-9 (can be turned off in `/skyglass`).

`/skyglass` has four tabs: **HUD** (every overlay: status bars, inventory panel and hotbar, the whole scoreboard with its sections, FPS | Ping | TPS and boss bars, tab list, chat overlay switches, storage), **Inventory** (glass inventory, tooltips and the rarity settings), **Look** (blur, corner radius, glass density, overlay width, colours, *Reset all settings*) and **Chat** (animations, channel switching, lift); below them, under the label *Skills*, comes **Mining** (commission HUD and Mineshaft ESP). The long tabs have headings and scroll with the mouse wheel. The old Data and Sets tabs are gone (nothing in them needed a setting). The storage overlay has nothing at the top
any more: the search field sits bottom-left, **Edit** (normal menu) next to the menu's own Close / page buttons.
Next to Edit there are **Farming** and **Hunting** buttons that run `/farmingtoolkit` and `/huntingtoolkit` (the toolkit
menus must be unlocked first; the server tells you if not). Switch them off with *Storage → Toolkit buttons*.
Ender Chest / Backpack pages: the top row of the menu holds Hypixel's own buttons (back, close, ...) and is left out of
the page cards (setting "Hide menu button row"); every row below it is storage, the bottom row included.
Loadouts: Hypixel keeps the 12 loadouts of a page in a fixed block (3 columns x 4 rows, slots 14-16, 23-25, 32-34,
41-43; page buttons in 17 and 44). Only that block becomes cards - buttons and info items next to it are ignored -
and empty loadout slots stay as greyed cards. The active loadout is the one that has no "Left-click to equip!" hint.
Entries that were ignored are listed once in the game log.
On a wardrobe, equipment set or loadout card a **left click anywhere selects it and a right click anywhere is the
menu's own edit** (heart excepted for the left click).

Everything keeps working through the real server menu: clicks are sent to the real slots, nothing is faked on the
server.

## Chat

The vanilla chat is replaced by a glass look; hover, click events (links, `/pt` etc.), scrolling and copy keep working
because SkyGlass only decorates how the lines are drawn.

* **Tabs** above the panel: *All* (everything), *Public* (messages from other players), *Party*, *Guild* (guild +
  officer). The tab buttons only exist while the chat is open. The chosen tab stays active when the chat is closed: the
  chat then only shows that channel on a glass panel that fades out with the lines (*Chat -> Overlay when closed*; with
  it off the closed chat has only small glass chips per line). Pick *All* to see everything again.
* The panel hugs the lines that are actually shown (as many as there are, up to the chat height from Minecraft's settings) and
  is as wide as the chat width setting. It is sized from what Minecraft really draws, so it also fits when other mods move the chat, and on the
  closed chat it fades out together with the messages.
* The chat sits at its vanilla spot by default since 1.42.2 (it was 14 units above it). If labels other mods draw just above the input bar collide with it, `Chat lift` in the settings (Chat) moves it up or down (-120 to 120), also when another mod already shifts the chat.
* The scroll bar is a slim glass thumb inside the panel (accent colour; amber while new messages arrived below), not vanilla's bar on the border.
* The **input bar** is exactly as wide as the chat panel, so it follows the chat width from Minecraft's chat settings.
* On Hypixel a click on a tab also runs `/chat all`, `/chat party` or `/chat guild`, so what you type goes to that
  channel; the input bar shows the active channel (switch off in *Chat -> Tabs switch channel*). Elsewhere nothing is
  sent.
* **Animations**: new messages slide in from the left and fade in, older lines glide up, the panel fades in when the
  chat opens, the list cross-fades when you change tab, the tab pill slides to the selected tab
  (*Chat -> Message animations*).
* Party and guild lines get a coloured edge bar; with the chat closed the lines sit on small glass chips.
* **Compacting** (*Chat -> Compacting*): a line that repeats within a minute replaces the old one and gets a counter ("Mining Speed Boost is now
  available! (3)"). **Reward blocks** that SkyBlock frames with separator lines become one line, the full block is the hover text: powder chests
  ("CHEST LOCKPICKED"), structure loot chests ("LOOT CHEST COLLECTED"), Galatea tree gifts (a heading with "TREE GIFT") and commissions
  ("COMMISSION COMPLETE"), e.g. "Powder chest: Yellow Goblin Egg · Gemstone Powder x1,564". Other framed blocks (level ups, ...) stay as they are.
* **Hide** (*Chat -> Hide*, each a switch): lobby join announcements, Watchdog reports, ability cooldown / not enough mana / "There are blocks in
  the way!" (AOTE) / Implosion hits, kill combo lines (on by default); warping lines and friend / guild join-leave lines (off by default).
* Sorting is based on the usual Hypixel formats (`Party >`, `Guild >`, `Officer >`, `[level] [rank] Name:`).
  Private messages, NPC and system lines only show up under *All*. `/skyglass demo chat` fills the chat with sample lines.

## Mining

* **Powder chests** (Crystal Hollows, `/skyglass` > Mining): after "You uncovered a treasure chest!" the chests next to you get a gold box through
  walls with the seconds they have left (they vanish after about a minute). The lock - the little cloud of critical-hit particles on one face - is
  marked with a bright green point a pixel above it, which is where you aim (five times in a row opens the chest). Opened chests and the powder in
  their rewards are counted for the coming profit tracker.

* **Commission HUD** (`/skyglass` > Mining): the commissions of the tab list as their own glass card - neutral **grey** glass with a title pill ("Commissions 1/4"), per commission a
  rounded tile with an icon, the name, the percentage (or a green "DONE") and a slim progress bar that glides. It sits at the top left by default (the HUD layout of 1.42.2; right middle, right top,
  left top are in the settings, as is the scale, 70-150 %). **The icons are vanilla items** (pickaxe for the Mineshaft Explorer, a bone for the Maniac, lapis for a corpse, the gemstone
  colours as stained glass, ...), drawn by the game: MiningQOL's own icons are not used, because that mod is "All Rights Reserved" and its pictures may not be copied.
* **Mineshaft ESP** (only in a Glacite Mineshaft, each part has a switch; everything is drawn through walls, from the interpolated positions of the frame so it glides while you or the mobs move, out to
  **100 blocks in every direction**; every box has a border that is a little darker and stronger than its fill):
  * **Mobs** glow **pink** (the outline effect) and get a pink box. Players without a tab-list entry count as mobs (that is how SkyBlock draws many of them); real players, armor stands and invisible entities do not.
  * **Fossils**: quartz **blocks, bricks, slabs and stairs** (not chiseled / pillar / smooth quartz) as **light blue** blocks. The border is only drawn where a row of blocks
    ends or turns a corner, not between neighbouring blocks, so a long wall reads as one shape. The chunks around you are searched a few columns per tick (a section is only read when its palette has quartz in it).
  * **Frozen corpses** by the helmet on the armor stand: Lapis **blue**, Tungsten **grey**, Umber **orange**, Vanguard **gold**.
  * **Entrance**: the armor stand whose name says "Entrance" gets a **green** box.

## Calendar

In SkyBlock's own **Calendar and Events** menu the times in the item tooltips are **in your computer's own clock**: "Starts in: 1d 2h 3m"
becomes "Starts: Fri 27.11. 06:15", "Ends in: ..." becomes "Ends: ..." (your time zone, your language). Nothing is drawn next to the menu. The
SkyBlock calendar maths (1 SkyBlock day = 20 minutes from 2019-06-11 17:55 UTC) was checked against published calendar times.
`/skyglass` > Tools > Calendar.

## Items, prices and searching

* **Item info in tooltips, like Skyblocker's** (`/skyglass` > Inventory > Item info & prices), below the lore after a blank line: NPC sell
  price, motes price (in the Rift), Bazaar instant buy / sell, lowest BIN, the average lowest BIN of the last day and of the last three days -
  per item and for the whole stack ("x64: 82.4k") - then the museum category ("donated" once you browsed your museum), the day the item was
  obtained, the progress of stacking enchantments ("Compact VII: 123,456 / 150,000 blocks to VIII") and optionally the SkyBlock id. Each line
  has its own switch. Pets are priced at level 1 and level 100 (level 100 / 200 pets at their level), runes, potions and enchanted books under
  their own keys. **The prices come from the same service Skyblocker uses (hysky.de)**: the Bazaar every 2 minutes, lowest BINs every 3, the
  averages every 30 minutes, NPC and motes prices every 6 hours; item names and museum data come from Hypixel's public item list. If hysky.de
  does not answer, the Bazaar falls back to Hypixel's own API and the lowest BINs to moulberry.codes. Everything is loaded **only while you are
  on Hypixel**, the last values are kept in `config/skyglass/prices.json`; switch *Load prices* off and nothing is requested.
* **Enchantment colours, like SkyHanni's** (*Inventory > Enchantments*): enchantments in tooltips are coloured by level - the highest level
  in flowing rainbow colours (or pink), above the "good" level gold, at it blue, below it gray; ultimate enchantments stay pink and bold. Works
  on one-per-line and comma lists and leaves every other line alone. The levels come from SkyHanni's enchantment list (SkyHanni-REPO,
  `constants/Enchants.json`, MIT licence, Copyright (c) 2022 hannibal2), bundled with its licence and refreshed once per start on Hypixel.
  **Hide enchantment descriptions** (on by default): on items that list one enchantment per line, the gray description under each is
  dropped, so the enchantments stand together.
* **Search overlay** for the search signs of the **Auction House, the Bazaar and the Museum** ("Enter query"): the sign is replaced by a glass
  search panel - a field, the number of hits and the matching items with their price. Items are found by their **core letters**: "aote" finds
  Aspect of the End (the first letters of its words), "hype" Hyperion (the start), "shrtbw" Juju / Artisanal Shortbow (the letters in order),
  "end sword" anything with both words; the matched letters are lit up. Arrow keys or the mouse pick one, Enter searches for it (or for exactly
  what you typed), Tab completes, Escape cancels; with nothing typed it lists your last eight searches. The Bazaar shows only Bazaar items, the
  Museum only museum items.
* **Sign calculator**: on amount, price and bid signs "1.5m", "64*32+12" or "2.5k/4" shows the result under the sign, Enter sends the result.
* **Museum helper**: in the Museum menus a glass list shows the museum items you have not donated yet, cheapest first, with their SkyBlock XP;
  a click searches it on the Auction House (Bazaar items on the Bazaar). Which items are donated is learned from the museum menus you browse
  (kept in `config/skyglass/museum.json`), so open your museum pages once. Armor counts as a set.
* **Level numbers on items** (*Inventory > Level numbers on items*): pets show their level, enchanted books their enchantment level, minions their
  tier, and items in the skill and collection menus the level their name gives in roman numerals ("Mining XL" -> 40).

## Trackers (1.9.0)

* **Item pickup log** (`/skyglass` > Tools > Trackers): what just went into or out of your inventory - and your sacks - right of the hotbar,
  each line for a few seconds: "+64 Enchanted Diamond  82k". Changes while a chest menu is open are not counted (moving items is no pickup).
* **Profit cards** (`/skyglass` > Money > Money Making Methods): one card for what you do - mining, farming, fishing, foraging, fighting, slayer,
  Zealots, ghosts, powder chests -, with everything it brought and its value (Bazaar instant sell, else lowest BIN, else NPC): the most valuable
  items, the total, coins per hour, the time (it pauses after two minutes without a gain) and the next goal. Shown for three minutes after the
  last gain; in your inventory it stays, and there the last one shows too. **Shows: Session / All time** - all time is everything you got so far,
  also after a restart. What you sell, use or give away stays counted. `/skyglass profit reset` starts a new session, `/skyglass profit reset all` clears all time, `/skyglass profit alltime` and
  `/skyglass profit session` switch.
* **[Sacks] messages** get the value of what they added at their end ("[Sacks] +131 items. (Last 5s.) +82k coins"). The items are read from
  the message's hover text.
* Both cards can be moved and resized in the HUD editor. What is still planned from Skyblocker and SkyHanni: `docs/FEATURES-MAP.md`.

## Navigation

* **Paths** (`/skyglass` > Tools > Navigation): a **smooth curved line** on the ground along a walkable path to the target - the corners of the
  path are pulled tight where you can walk straight, the rest is a centripetal Catmull-Rom spline sampled every quarter block, and from your feet a
  Bezier curve swings into the route (leaving in the direction you are going); brighter pulses flow along it towards the target - a box and a label at the target,
  and a small capsule at the top of the screen with an arrow (relative to where you look), the name and the distance. The path is found on the
  blocks the game has loaded (A*: walk, jump one block up, drop up to four, swim; never into lava or unloaded chunks); when the target is farther
  than what is loaded the line goes as far as it can ("path ahead") and is planned again while you walk. Arriving ends it.
* **Commands**: `/skyglass goto <x> <y> <z>`, `/skyglass goto <ore or gemstone>` (Glacite Tunnels: `/sg goto jade` leads to the nearest place it
  is mined at, once more to the next one; from elsewhere it offers `/warp base` and starts there by itself; Jasper and Opal have no known place there:
  the mod looks at the loaded blocks and leads to the nearest open vein, or starts as soon as one shows up while you walk - in a mineshaft it does so
  for every gemstone), `/skyglass goto stop`; waypoints
  per island: `/skyglass wp add <name>` (where you stand),
  `wp go <name>`, `wp del <name>`, `wp list` - the waypoints of your island show as slim beams with their name.
* **Coordinates in chat** ("x: 12, y: 70, z: -30", as players share them) get a **[Go]** button that starts the navigation there.
* **Beach balls of the Year of the Seal** (`Fishing > Year of the Seal`): a ring where the ball comes down, one that closes on it with the time left, its way through the
  air, and the same around the crosshair for when you look up. Green: you stand right; red: a wall, a ceiling or an edge. A card with bounces, treats and your best; with a
  ball in your hand it checks the place. How the ball flies is measured in your own games (`config/skyglass/beach.json`). `/sg npc Lukas the Aquarist` leads to the shop.
* **Fairy souls** (`/skyglass souls` switches it on, the second time off again - boxes and path together): the fairy soul heads around you
  are boxed through walls - pink while you have not found them, grey once you have (Hypixel's "You have already found that Fairy Soul!" /
  "You found a Fairy Soul" while you stand at one marks it, kept per island in `config/skyglass/fairysouls.json`) - and the path leads to the
  nearest unfound one and on to the next. With none loaded around you it stays on and picks one up as soon as one comes into view. The heads
  are recognised by their skin texture; the list is `fairySoulTextures` in the config (it starts with the texture of the placeable fairy soul).
* **Garden pests** (`/skyglass` > Farming): the plots the tab list names as infested get a red border and their number; every pest name tag
  ("ൠ") a red box through walls. `/skyglass pests` guides you to the nearest pest, or to the nearest infested plot while none is loaded. The plot
  numbers use an assumed ring layout around the barn that corrects itself from the scoreboard ("Plot - 12") while you walk over the plots.
* **Areas**: the areas of an island (the place on the scoreboard) are learned while you walk through them; `/skyglass area <name>` leads to one.
* **Commission guide** (`/skyglass comm` on / off, or Mining > Commissions): it follows **one** commission and draws the path straight to
  what it needs - the **nearest exposed block** of its ore, metal or gemstone (Mithril, Titanium, Umber, Tungsten, Glacite, every gemstone
  colour, Hard Stone), and the **next block** as soon as you mined it; the nearest of its **mobs** (Goblins, Glacite Walkers, Treasure
  Hoarders, Automatons, Yogs, Thysts, Sludges, Team Treasurite, Boss Corleone, ...), a **treasure chest** ("Chest Looter") or a **frozen
  corpse** ("Corpse Looter"); while nothing of it is in sight, its area. The next few blocks of it get light boxes (only ones you can see).
  The followed commission is marked in the commission HUD. **Which commission:** the one it follows stays until it is done; then it waits a
  moment for the **new commission in the same slot** (Hypixel puts it there when you claim) and takes it - unless that one does not count
  where you are. Commissions that only count elsewhere are **skipped**: "Corpse Looter" (and "Mineshaft Explorer") only inside a Glacite
  Mineshaft, so in the Glacite Tunnels it takes an Umber, Tungsten, Glacite or gemstone commission instead; **where you stand comes first**
  (in the tunnels a tunnel commission before a Dwarven Mines one, in a mineshaft a mineshaft one); Crystal Hollows commissions only in the
  Hollows; event commissions (Raffle, Goblin Raid, 2x Powder) are left to the event. When everything that counts here is done, it leads to an
  Emissary in sight to claim. It only shows the way - it never moves, aims or mines for you. On or off is kept between starts.

## Crystal Hollows

* **Structures** - all of them (the Nucleus is always in the middle and is not marked): Jungle Temple, Mines of Divan, Goblin Queen's Den, Lost Precursor City, Khazad-dûm,
  Fairy Grotto, Dragon's Lair, King Yolkar, Odawa, Xalx, Boss Corleone and the Key Guardian. They are found **by who lives there** - the name
  tags of their NPCs and bosses as soon as the server sends them (Kalhuiki Door Guardian, the Keepers, Goblin Queen, Professor Robot, Bal,
  Golden Dragon, King Yolkar, Odawa, Xalx, Boss Corleone, Key Guardian; their exact position, height included - pets with the same name do not
  count), **by walking in** (the place on the scoreboard; the part you walked through becomes the structure's box), **by its crystal**
  ("CRYSTAL FOUND"), **by coordinates in chat** next to the structure's name, and the Fairy Grotto **by its jasper** (magenta glass), searched
  in every loaded chunk of your view distance - all of them within a few ticks after joining, then again every 10 seconds. Everything the server has sent is scanned at once; what it has not sent yet (chunks and NPCs beyond its view distance) cannot be seen by any client mod and appears as you get closer. **Structure ESP** (Mining > Crystal Hollows): every
  found structure gets a box in its own colour at its real height, a short beam and a label with name, height and distance, seen through
  walls; the label grows with the distance so it stays readable across the Hollows. `/skyglass ch` lists them with height and distance,
  `/skyglass ch <structure>` guides you there. Every lobby starts empty.
* **Map** (`/skyglass` > Mining > Crystal Hollows): the four areas in full colours with their names (Jungle north-west, Mithril Deposits
  north-east, Goblin Holdout south-west, Precursor Remnants south-east), the Nucleus as a disc in the middle, you as an arrow, your waypoints,
  and every found structure as **the ground it covers** in its own colour with its word on it (dark with a tick once its crystal is found or
  placed - tab list). Where all its chunks are loaded that is what is built there, else a square of its usual size. The rim turns red in the
  Magma Fields (below y 64). Under the map: chests opened and the powder from them.
* **Structures by their blocks** (1.8.4): besides the named structures, everything *built* in the loaded chunks is found at once - planks, wooden stairs / slabs / fences, stone bricks, quartz, bookshelves, sea lanterns, iron bars, smooth and polished building stone (the caves themselves are stone, ores, gemstone glass and plants). Touching 16-block cubes with such blocks form one structure; it gets a box around exactly its blocks in its area's colour, a label "Structure  y from-to  distance" through walls. The biggest one of an area is on the map as a guess, see-through ("Temple?", "Divan?", "Queen?", "City?", "Bal?" below y 64); once a named marker is found in it, the name replaces the guess. The Nucleus area is left out (also for the Fairy Grotto's jasper - the Nucleus has jasper of its own).
* **Area walls** (**off by default** since 1.8.4): translucent walls on the borders between the areas (x 512, z 512) and on the Magma Fields' ceiling (y 64), drawn while you
  are within 24 blocks of them.

## HUD editor

`/skyglass hud` (or `/skyglass` > HUD > *Move HUD elements*) shows every HUD element as a frame over the game: scoreboard, commissions,
FPS / Ping / TPS, Crystal Hollows map, navigation, boss bars, health / mana / XP bars and the inventory panel. **Drag one anywhere**; it snaps
to the screen edges, the middle and the edges of the other elements (hold Shift to place it freely). **Scroll** over an element to make it
smaller or larger (50-200 %), **right-click** or R puts it back to its own spot, the arrow keys nudge the selected one (Shift: 10 at a time),
*Reset all* puts everything back. Elements that are not shown right now (no commissions, not in the Hollows, ...) appear as grey stand-ins and
can be placed all the same. A moved element keeps its place on every screen size (it is stored as a share of the free space) and grows away
from the edge it sits at. The positions are in `config/skyglass/config.json` (`hudPos`).

## Scoreboard

The vanilla sidebar is replaced by one glass panel in the same style (and the same accent / tint / corner radius). It reads the
sidebar, the tab list, the action bar and chat, works out which island / activity you are in, and shows what belongs there.
A few sections are off by default (lobby code, island line, cookie buff, tab list info, skill XP, stat lines, HotM, forge line, event lines, objective,
footer; all can be switched on). **Every category opens with a band in its own colour**, with its symbol and name - Wallet gold, Mining cyan, Slayer red,
Garden green, Foraging emerald, Fishing blue, Perks violet, Events pink, Mayor lime, Session indigo, the same on every island. **Every line has a symbol** in
the colour of its value; the purse is the biggest number. The head holds the server's name, below it are the date (with the sun or the moon) and the place.
In the Classic theme it is Minecraft's own sidebar with the same lines, each category under its name in bold.
**The size never changes**: the panel is always equally wide and the text equally big (one setting, *Board -> Scale*, 80-130 %); a line that is a bit too long
shrinks to at most 78 % and is only then shortened. The board never grows taller than about 80 % of the screen: the next category goes on in a second
(third, fourth) column under the same head. **Tab widgets** that no module knows (Trophy Fish, Bestiary, ... whatever you switched on in `/tab`) have a category
of their own (the player list, commissions, crystals, party, visitors and anything that is already shown elsewhere are never repeated). The account lines
(profile, level, bank) are part of the Island category, and **Commissions and Crystals are not on the board** (the commission HUD below shows the commissions;
*Mining > Also on the scoreboard* brings them back).
**Style** (*Board -> Style*: Full / **Balanced** / Compact; Full is the default since 1.42.2, Balanced was before): **Balanced** sits between the two - one card with
server / date / place and the wallet (up to three lines each, empty currencies left out), the one or two cards of what you are doing with up to
six lines, then forge, perks, a running event, mayor and alerts when they are there. **Compact** is the least, modelled on a custom scoreboard - few lines, the good ones.
It is **one column on the right, vertically in the middle**, about a fifth smaller. **One card** holds server / date / place and, under a fine divider,
the wallet (purse, bits, the next currency); then the **one or two cards of what you are doing** (mining, slayer, garden, dungeon, ...) with at most 4 lines each,
and a slim card for a running event (2 lines). Island, perks, account, mayor, session, forge, tab widgets and commissions are left out (the commission HUD shows those);
the footer line is gone too. Older configs are switched to it once.
Every module only appears when its data is really there. Currencies (purse, bits, ...) that the current board does not show (dungeons,
the Rift) are shown with the last value seen and the note "last seen", so the wallet looks the same everywhere. Research notes: `docs/scoreboard-research.md`.

* **Always**: SkyBlock date and time, zone, lobby code, purse / bits / motes / copper / sowdust / pelts / whispers / ... with a per-hour
  rate behind each ("+120k/h") and the gain pop-ups ("+250"), essence lines, alerts (golden fish, goblins, commissions done, pests).
* **Mining** (Dwarven Mines, Glacite Tunnels, Crystal Hollows, Mineshaft, Gold Mine, Deep Caverns): Mithril / Gemstone / Glacite powder with rates,
  **Heart of the Mountain** (tier, progress bar, XP to the next tier and to tier X, and what that is in commissions), commissions with
  progress, pickaxe ability, forge slots, cold / heat bars, mining event, Mineshaft pity and corpses, mining stats.
* **Slayer maths** (only while you do slayer, and only where the quest's mobs live - never in a dungeon, Kuudra or the mines): kills left
  with a time estimate (from your own measured XP per kill), boss phase with fight timer, boss XP and spawn cost, level progress, bosses and
  coins still needed for the next level, session boss rate.
* **Garden**: plot, pests with cooldown and infested plots, spray, visitors, composter, crop milestone, Jacob's contest.
  **Foraging / hunting**: tree progress, beacons, salts, shard traps, contests. **Fishing**: stats, double hooks, trophy fish.
  **End, Crimson Isle, Kuudra, Dungeons, Spider's Den**: dragon HP and damage, protector, volcano, reputation, wave, floor, cleared %, secrets, keys.
  **Rift**: time left, effigies, clue / quest lines, Good to know, Shen.
* **Skill XP per hour and "next level in"** from the action bar of whatever skill you are training; session playtime, coins gained and counters.
* Mayor / minister (public election endpoint, cached) **with a real-time countdown to the next election result**, tab widgets (level, pet, essence),
  objective and unknown lines in the server's colours.
* **The Custom Scoreboard information set** (same facts as SkyHanni's Custom Scoreboard, own glass look): island name, **players x/y**
  (80 on a mega server, 24 otherwise, or the guest limit), guests / visiting, profile with its type (Ironman, Stranded, Bingo), bank,
  **soulflow**, **cookie buff** time, **quiver** (arrow type and amount), **power** with magical power, **tunings**, **party** from the tab list,
  the footer line. Zero-value currencies are hidden. Power, tunings and quiver are read from Maxwell's menu, the "Your Bags" menu, the quiver menu and chat -
  open each once.
* **Event lines**: server closing, mayor votes, dungeon (alive dragons, keys, time, cleared bar, team score), Kuudra (wave, tokens, submerges, shutdown),
  Dojo, Dark Auction (time, current item), Jacob's contest and medals, Trapper (pelts, tracked mob), Agatha's / Miria's contest, Garden clean-up and
  pasting, private island flight time and redstone, New Year / Spooky / anniversary / Traveling Zoo timers, Jerry's Workshop waves, mining events
  (Raffle, Gourmand, Goblin Raid, Better Together, wind compass, ...), End dragon / protector HP, Crimson magma boss with its damage-soaked and
  kill bars, Carnival, Rift mini-games (hot dog contest, Barry protestors, ...), queue lines and the active event from the tab list.

Two numbers the game does not show on the board are kept per profile in `config/skyglass/board-state.json`: the Heart of the Mountain XP
and your total slayer XP. They are read from the HotM menu (open `/hotm` once) and from the slayer chat lines; if that fails, set them by hand:
`/skyglass board hotm <tier> [percent]`, `/skyglass board slayer <zombie|spider|wolf|enderman|blaze|vampire> <xp>`.

Settings: `/skyglass` > **Board** (on/off, position, scale, only on SkyBlock, pop-ups, per-hour rates, lobby code), **Board info**, **Board lines**
(island / players / profile, event lines, power and tuning, quiver, cookie, party, footer), **Board: Mining** and **Board: Play** (every block above can be switched off). Outside SkyBlock the vanilla sidebar stays (unless *Only on SkyBlock* is off).

* `/skyglass board demo hub|slayer|mines|hollows|mineshaft|garden|foraging|fishing|end|crimson|kuudra|dungeon|rift|island|votes|carnival|jacob|auction|winter|magma|dojo|off` shows live sample boards
  (client only, nothing is saved), so you can try every context anywhere. Rates need about 20 seconds of data before they show.
* `/skyglass board reset` resets the session counters and rates.
* `/skyglass board dump` writes the real sidebar lines (odd characters escaped), the tab list with its widgets, the detected island, what the
  tracker knows (HotM, slayer, skill) and what the parser understood to `config/skyglass/dumps/scoreboard-<time>.txt`. The formats are matched
  from how Hypixel writes them; the widget contents of Commissions, Forges, Pickaxe Ability, Visitors and Composter, the HotM menu text and the
  "Next LVL in X XP" slayer line are not verified on the real server. If a line is not recognised that file is what is needed to adjust
  `BoardParser` / `TabInfo` / `BoardModules`.

## Try it without Hypixel

`/skyglass demo storage|wardrobe|eqsets|loadouts|equipment|settings` opens fake menus (client only, nothing is sent
and nothing is saved).

## Loadouts

Hypixel's loadout menu saves armor (a wardrobe slot), equipment (an equipment set), pet, HOTM, HOTF, power stone and
tuning template. A loadout card shows:

* column 1 - the four equipment pieces of the equipment set it uses,
* column 2 - the four armor pieces of the wardrobe slot it uses,
* column 3 - HOTM, HOTF, power stone, tuning (dimmed when the loadout has no such line; the lore line is the tooltip).

The pieces come from the Wardrobe and Equipment Sets pages the mod has seen, so open `/wardrobe` and the equipment
sets once. The wardrobe slot / equipment set number and the four extras are read from the lore lines of the loadout
entry with the regexes `loadoutArmorLine`, `loadoutEquipmentLine` and `loadoutExtraLines` in the config.
Left click selects a loadout, right click opens its editor (like the server menu).

## Adapting to the real menus

Menu titles and slot layouts are matched by regexes in `config/skyglass/config.json`
(`enderChestTitle`, `backpackTitle`, `storageTitle`, `wardrobeTitle`, `equipmentTitle`, `equipmentSetsTitle`,
`loadoutTitle`, `equipmentSlots` ...). If Hypixel changes a title or a layout, or a menu is not recognised:

1. Open the menu and press **Ctrl+Shift+D**. The mod writes the title and every slot (name, lore) to a text file in
   `config/skyglass/dumps/`.
2. Adjust the matching regex / slot list in the config.
3. Menus the mod does not know stay vanilla; menus it only half knows fall back to simple icon cards.

## Mineshaft ESP: glow instead of boxes (1.8.2)

In a Glacite Mineshaft mobs and frozen corpses no longer get a box: they have a **glow outline around their model** - mobs pink, corpses in
their kind's colour (Lapis blue, Tungsten grey, Umber orange, Vanguard gold) - seen through walls. The entrance (a name without a body) is
marked by a slim green beam; fossils keep their block outline.

## Caveats

* The overlays were tested in a real 26.2 client against the demo menus, **not on Hypixel itself**. The default titles
  and slot layouts are based on public descriptions of the menus and may need the adjustments above.
* The bars read health, mana, defense and vitality from the SkyBlock action bar; that format could only be tested with simulated action bars
  (including coloured ones with other symbols), not on Hypixel itself. If a number is wrong, switch *Numbers on the bars* or the bars off in
  `/skyglass`; if you want the original action bar back, switch *Hide SkyBlock action bar* off.
* The **Mineshaft ESP** was tested in the dev client with placed quartz, armor stands wearing helmets with the SkyBlock ids (`LAPIS_ARMOR_HELMET`, `MINERAL_HELMET`, `ARMOR_OF_YOG_HELMET`, `VANGUARD_HELMET`) and a named armor stand,
  not in a real mineshaft. How the real "Entrance" hologram is built (assumed: an armor stand with "Entrance" in its name) and which helmets the corpses really wear are assumptions.
* The **TPS** value only exists on servers that send the world time regularly; it is an estimate from packet spacing (network jitter moves it a little).
* Chat compacting and the powder chest helper use the message texts the SkyBlock wiki documents ("You uncovered a treasure chest!", "CHEST
  LOCKPICKED", "REWARDS"); the tree gift heading is assumed to contain "TREE GIFT". The chest lock is read from critical-hit particles near the
  chest. Tested with simulated messages, particles and chests only.
* Navigation finds paths only on loaded chunks; it does not know Hypixel's island maps, so far targets are approached step by step. The fairy
  soul texture and the Garden plot layout are assumptions (both can be corrected: the texture list in the config, the layout learns itself).
* All code is original. Skyblocker (LGPL-3.0), SkyHanni (MPL-2.0) and SkyHUD (custom licence) were used as references for what the
  features should do (feature lists, data sources, default colours); no code was copied from them. Data used: SkyHanni-REPO's enchantment
  list (MIT, bundled with its licence) and the public price service hysky.de that Skyblocker runs.
* Item info, prices and enchantment colours were tested with SkyBlock-like test items and sample price data in the dev client, not on Hypixel.
  The NBT keys of potions ("potion", "potion_level", "enhanced", ...) are assumptions.
* The Crystal Hollows structures were tested in the dev client with name tags, a mob under a name tag, jasper and chat coordinates - the
  exact name tags of Hypixel's NPCs and bosses (assumed: the name alone for NPCs, "[Lv..] Name ...❤" for bosses) and the "CRYSTAL FOUND"
  message could not be checked on Hypixel. Structures are only found within the server's view / entity distance or where you walk.
* The commission guide was tested with demo commissions and placed blocks (terracotta, red sandstone, packed ice). The ore blocks are the
  wiki's (Mithril: gray / light blue wool, cyan terracotta, prismarine; Titanium: polished diorite; Umber: terracotta, brown terracotta,
  red sandstone; Tungsten: cobblestone, clay; Glacite: packed ice; gemstones: stained glass of their colour). The mob names and the places of
  the slayer commissions are assumptions.
* ESPs through walls (structures, fairy souls, pests, mineshaft) show things the game does not show you; Hypixel may count such features as
  an unfair advantage - use them at your own risk, every one has its own switch.
* The trackers were tested with test items and a simulated "[Sacks]" message (hover lines "  +128 Enchanted Diamond (Mining Sack)"); the real message format is taken from SkyHanni's pattern, not checked on Hypixel. Items you drop or use count as losses.
* 1.10.0: the estimated value and the scenario tracker were tested with test items; the metal detector maths with made-up distances (it found the exact block); the chest value label, the wishing compass (particle type and trail are assumptions) and the Commissions-menu refresh were not run in a real menu.
* 1.11.0: the mineshaft entrance is found by a name tag containing "Mineshaft" - how Hypixel really names and builds it is an assumption, as is the z 250 line for the tunnels (given by a player). The stash line and the all-time tracker were not run in the dev client.
* The HUD editor was tested in the dev client with the demo scoreboard, commissions, map and navigation; the boss bar frame was only tested as
  a stand-in.
