# SkyGlass

An all-in-one client mod for **Hypixel SkyBlock** on **Minecraft 26.2** (Fabric): HUD widgets, scoreboard, tab list, chat,
overlays for storage, wardrobe and equipment, item prices, trackers and planners, and helpers for mining, fishing, slayer,
farming and dungeons – in one calm glass design. *Simple outside. Rich inside.*

**Website and download:** https://noxtryn.github.io/SkyGlass/

> [!WARNING]
> SkyGlass contains **ESP**: mobs, blocks and secrets highlighted through walls. Since 2.0 it is locked until you unlock it
> in the settings (see 2.0 below). Hypixel does not allow it, and using it can get your account banned. Use at your own risk.
> Each of these features has its own switch in `/sg`.

## Install

1. Minecraft **26.2** with **Fabric Loader 0.20.1** or newer and **Java 25**.
2. Put **Fabric API** (0.161.0+26.2 or newer) and `skyglass-<version>.jar` from [Releases](../../releases) into your
   `mods` folder. Remove older `skyglass` jars.
3. In game, `/sg` opens the settings; `/skyglass` shows the version.

**Network:** SkyGlass only downloads public game data – item prices (hysky.de, falling back to Hypixel's API and
moulberry.codes), Hypixel's item list and mayor election, enchantment data from SkyHanni-REPO, and head textures from
textures.minecraft.net like the game itself. It sends nothing about you, and there is no login.

**Build from source:** JDK 25, then `./gradlew build` (Windows: `gradlew.bat build`) → `build/libs/skyglass-<version>.jar`.

**Licence:** MIT. Item, chat and game data from NotEnoughUpdates-REPO, SkyHanni-REPO and SkyblockRepo (all MIT; licence texts
in `src/main/resources/assets/skyglass/data`). Not affiliated with Mojang, Microsoft or Hypixel.

The newest changes start at **1.47.0** further down.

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
* **Profit tracker**: a glass card with everything gained this session and its value (Bazaar instant sell, else lowest BIN, else NPC): the
  most valuable items, slayer quest costs taken off, powder chests and their powder, the total, coins per hour and the time (it pauses after
  two minutes without a gain). Shown for three minutes after the last gain and while the inventory is open; `/skyglass profit reset` starts over.
* **[Sacks] messages** get the value of what they added at their end ("[Sacks] +131 items. (Last 5s.) +82k coins"). The items are read from
  the message's hover text.
* Both cards can be moved and resized in the HUD editor. What is still planned from Skyblocker and SkyHanni: `docs/FEATURES-MAP.md`.

## 1.10.0: item value, chest value, scenario trackers, Hollows solvers

* **Estimated value** in tooltips (*Inventory > Item info & prices*): the item with everything on it - enchantment books (at 85 % of their
  Bazaar price), hot potato / fuming books, recombobulator, art of war, etherwarp, drill parts, ability scrolls, wood singularity, tuners,
  dye, skin ... - with the three biggest parts listed. Stars, reforges and gemstones are not counted yet.
* **Chest value**: in chests, backpacks, the ender chest, minions, sacks and loot / reward chests a glass label at the top of the screen
  shows what the contents are worth (your own inventory is not counted).
* **Profit tracker per scenario**: each of these has its own session and card title - **Slayer** (while a quest runs; quest costs taken
  off), **Fishing** (your rod was out in the last two minutes), **Powder mining** (Crystal Hollows, a powder chest in the last five minutes;
  chests and powder listed), **Crystal Hollows**, **Dwarven Mines**, **Glacite Tunnels**, **Mineshaft** (commissions counted), **Garden**
  (pests killed), **Dungeon**, and every other island by its name. `/skyglass profit reset` clears them all.
* **Metal detector solver** (Mines of Divan): stand still at a few spots; from four distances ("TREASURE: 12.3m" in the action bar) the
  treasure's place is worked out, boxed in gold and guided to. It starts over when the treasure is found.
* **Wishing compass solver**: use a compass, then a second one at least eight blocks away - where the two particle trails meet is the
  target; it is marked and guided to.
* **Commission guide**: opening or closing the Commissions menu (Royal Pigeon, King, Emissary) makes the guide read your commissions again
  at once and move on to the new one.

## 1.10.1: path in the air, commission guide stops at the vein

* **Path in the air** (*Tools > Navigation > Path in the air + pointer in view*, on by default): the path line floats at chest height, and
  a bright pointer starts right in front of your face - wherever you look - and runs to the path a few blocks ahead, so the way is always
  in view. While no path is found yet the pointer goes straight to the target.
* **Commission guide**: when you reach the vein the path **goes away**. It comes back when the vein is mined out - no more of the
  commission's material within 20 blocks - and then leads to the next vein or gemstone of the **same commission**; or when you open the
  Commissions menu (Royal Pigeon), which starts it again whether the commission is done or not.

## 1.10.2: READY / DONE titles, instant guide

* **Titles** in the accent colour, big in the middle of the screen (*Mining > READY / DONE titles*): **READY** when your pickaxe ability is
  available again, **DONE** when a commission is complete. Their chat messages are replaced by one short line ("◆ Mining Speed Boost
  READY", "◆ Mithril Miner DONE").
* "You have unspent Tokens of the Mountain! Use /hotm to assign them!" is hidden (*Chat > Hide*).
* The commission guide chooses and aims every tick: the pointer and path are there at once after `/skyglass comm`, the Commissions menu or
  a mined-out vein (the ore scan repeats every half second).

## 1.10.3

* **Commission block ESP** is always in your **accent colour**, with a strong fill, and **stays** when you have arrived; the path and its
  label go away as soon as you are within about six blocks of the block it led to.
* **Finished commissions are green** in the Commissions menu (a green tile and border behind the item whose lore says COMPLETED).
* **Titles** are bold: a blue **READY** with a blue shadow, a pink **DONE** with a pink shadow; the short chat lines use the same colours.
* The **Alerts card** is gone from the scoreboard (HUD > *Alerts card* brings it back).

## 1.10.4

* The commission block ESP boxes the **whole vein**: every block of the material that hangs together with the block the path leads to -
  the ones inside and behind too, seen through the others (up to 256 blocks, 14 blocks around).

## 1.11.0

* **One path line**: the path floats at chest height and its start bends out from right in front of your face; the separate white pointer
  is gone. **Shortest way through the air** (*Tools > Navigation*, on by default): the path is the shortest way through open space - also
  where you cannot walk, since you can teleport - but never through walls. It is worked out within the same tick where possible.
* **Vein outline**: the vein is drawn as one shape - an outline around the whole of it and a light tint on its outer faces, no border around
  every block, and no tint on the block you are looking at, so the breaking cracks stay visible. Blocks of the material near you that are
  not part of the vein are shown too, fainter. Mined blocks leave the outline at once.
* The commission guide only looks for blocks that can be mined: in the Glacite Tunnels from z 250 on (not the Dwarven Base Camp at the
  spawn). **In a Glacite Mineshaft it always rests.**
* **Mineshaft entrance** (*Mining > Mineshaft ESP > Entrance outline in the tunnels*): the hitbox to click of a mineshaft that spawned in
  the tunnels is outlined in green through walls, with its distance.
* **Profit tracker**: *Session* or *All time* (Tools > Trackers > *Tracker shows*, `/skyglass profit alltime|session`; all-time numbers are
  kept in `config/skyglass/tracker.json`, `/skyglass profit reset all` clears them). Items that only leave your inventory (dropped, used,
  put away, bait) are no longer counted as a loss; only a real conversion (compactor, crafting) is. "Fishing" needs your bobber to lie in
  water or lava for a few seconds - throwing a rod to click something is not fishing.
* The three-line "You have 156 materials stashed away!" message becomes one line: "◆ Stash: 156 materials [Pick up]" (click = /pickupstash).

## 2.0 - Soft cheats locked, streamer mode, Mod Menu, Aetherion

- **Soft cheats are locked.** ESP - everything that shows mobs, blocks and drops through walls - is off, and its settings are hidden.
  To unlock it: open the settings and click the SkyGlass card (top left) 15 times within two seconds. Everything is back exactly as
  you had set it. The same 15 clicks lock and hide it again. What is not ESP works as always: the navigator's way, waypoints,
  solvers and timers. Trevor's way leads to the animal's area either way - straight to the animal only while unlocked; the Safari
  guide needs it unlocked too.
- **Streamer mode** (Settings > General > Soft cheats, while unlocked): the ESPs become plain highlights. A glow needs a free line of
  sight, and boxes, lines and texts are hidden by walls like everything else in the world.
- **Mod Menu:** SkyGlass has its settings button in Mod Menu's list.
- **Aetherion** (new page): the SkyBlock texture pack by Freelocs. The page says what it needs - the mods Catharsis and Entity
  Texture Features (ETF) - and turns the pack on and off. It is off until you turn it on. The pack is not inside SkyGlass: put
  AETHERION.zip into your resource pack folder.
- **More by Freelocs:** SkyAttribute - shards, attributes and fusions for Hypixel SkyBlock: https://github.com/Noxtryn/SkyAttribute
  (also under About).
- Fixed: Trevor's animal did not glow in 1.59.39 (the way to it worked).
- Versions count 2.0, 2.1, 2.2 ... from here.

## 1.59.39 - Mushroom Desert, your own keys and shortcuts

The first release since 1.56.9: everything from 1.56.10 on is new for you - each version has its section below. From this version on
SkyGlass updates itself (see 1.59.38).

**Mushroom Desert** (new page in the settings, with its own main switch)

- **Glowing mushrooms:** in the Glowing Mushroom Cave the mushrooms that give Glowing Mushrooms - the ones with particles - get an
  outline through walls, red ones red and brown ones tan. Plain mushrooms stay as they are. Picked means gone, in the same frame.
- **Trevor's hunt, the way:** when Trevor says where your animal is ("... near the Oasis."), SkyGlass leads you there along the island's
  paths, from place to place of that area until the animal is seen - then straight to the animal, also while it runs. After the kill
  (or when it got away) the way leads back to Trevor for the next one. `/sg goto stop` ends the guiding for this hunt.
- **Trevor's hunt, the animal:** your animal glows through walls in its rarity's colour (Trackable white, Untrackable green,
  Undetected blue, Endangered purple, Elusive gold). It only shows: nothing walks, aims or hits for you.
- The paths are the SkyHanni-REPO's map of the Farming Islands (MIT, licence beside the data).

**Keys and shortcuts in the app** (Settings > Keys)

- **Your keys:** "Add a key" - type the command, press its key. Each of your keys is a row like SkyGlass's own: click to change it,
  Esc removes it.
- **Shortcuts:** a short word for a long command. Two to start with: `/h` sends `/hub`, `/d` sends `/warp dungeon_hub`. "Add a
  shortcut" makes your own; a click on one changes or removes it. What you type after the short word is kept.
- `/sg bind`, `/sg alias` and `/sg binds` still work.

## 1.59.38 - SkyGlass updates itself

- **Updates by itself:** once a minute SkyGlass asks GitHub for the newest release. A new one is downloaded at once in the background
  and checked (its SHA-256 from the release, and that it really is SkyGlass in that version).
- **Then a title:** "PLEASE RESTART" with "New update: SkyGlass 1.60.0" - right away, and again every 30 minutes until you restart.
- **It goes in on its own:** when you close Minecraft, a small helper waits until the game is gone, moves the old jar out of mods (into
  `config/skyglass/update/old`) and puts the new one in. Never two SkyGlass jars: the new one goes in only once the old one is out. The
  next start is the new version - no download from GitHub by hand. What it did is in `config/skyglass/update/update.log`.
- Switch and state: Settings > About > Updates ("Update by itself"). Nothing about you is sent - only the question for the newest
  release.

## 1.59.37 - The Heart of the Forest on the board

- **HotF tier on the board:** on Galatea and in the Torrhus Canyon the board shows the Heart of the Forest like the mountain's: the
  tier with its bar ("HotF V → VI 42%"), the XP to the next tier and to tier VIII. Open the Heart of the Forest once: its "Tier" items
  say where you are; after that the number grows with the board's own "HOTF:" line. Own switch (Board > Activities > "Heart of the
  Forest"), so it shows even with the foraging part of the board off.
- **Both trees read right:** the tier and XP of a tree are on its "Tier N" items ("Progress: 48.9%", "195,598/400k"). SkyGlass looked
  at the "Heart of the Mountain" item before, which does not say it - so the mountain's board row now fills from the menu too.

## 1.59.36 - Which mineshaft, and the Heart of the Forest's costs

- **Which mineshaft:** right when you enter a Glacite Mineshaft, a title names it in its gem's colour: "JADE 1", "ONYX 2",
  "RUBY CRYSTAL", "VANGUARD", "LITTLEFOOT'S DEN". Under it what is special about it: the biggest veins (variant 2), a Gemstone Crystal
  (the crystal variant), the Vanguard Corpse and a Fairy Soul, Littlefoot. SkyGlass reads the code Hypixel puts on the scoreboard
  (JADE_1, RUBY_C, FAIR_1 ...). Once per mineshaft. Switch: Mining > Glacite Mineshaft > "Title: which mineshaft it is".
- **The Heart of the Forest like the Heart of the Mountain:** every perk's tooltip says what the next 10 levels cost, what is left to
  max, what it took so far and how many levels your Forest or Desert Whispers buy. A perk's level number turns green when your whispers
  pay its next level, and the item that shows your whispers says what all the perks seen still need. The free tokens on the icon were
  there already.
- The forest's prices come from the wiki's formulas. A perk only gets lines once its formula gives exactly the price the menu itself
  shows for the next level - otherwise it gets none, never a wrong number. Where the wiki contradicts itself (Luck of the Forest,
  Forest Fisher), both are tried and the menu decides.

## 1.59.35 - The powder chest round

- **The chests glow:** powder chests in the Crystal Hollows get the game's own outline through walls instead of a box, in the opposite
  of your accent colour (or a colour you pick). The seconds they have left stay over them, and the point where to aim for the lock too.
- **A line, chest after chest:** a line in your accent colour (width 4) runs to the chest with the least time left. When that one is
  open, it goes on to the next. While you stand at the chest or aim at it, the line steps aside so it does not cover the lock.
- **How many wait:** just the number, small over the crosshair, without a background.
- **Title at 25 seconds:** when a chest has 25 seconds left, a title "OPEN CHESTS" with a soft chime. After that, 30 seconds of quiet,
  even if the next chest reaches 25 seconds: that is the time to open them all and start over.
- Only your own new chests count: a chest that stood there before (another player's) is not taken for yours.
- **Powder card:** only what the chests gave. On top, big and pink: gemstone powder per hour (with the total and the time under it).
  Under it the drops, most valuable first, as many lines as the profit tracker shows; the rest as one grey line at the very bottom
  ("+ 4 others" with what they are worth together), however much that is. It shows in the Crystal Hollows while you open chests, where
  your profit tracker is; the profit tracker steps aside meanwhile.
- **One chat line for many chests:** a chest without a real drop (only powder, rough or flawed gemstones, essence) no longer writes a
  new line. It joins the last powder chest line: the amounts add up and "(2x)" at the end counts the chests. A chest with a drop
  gets a line of its own.
- **Every reward in its colour,** in the chat and on the card: gemstone powder pink, gemstones in their gem's colour, Gold Essence
  gold, Diamond Essence diamond blue, goblin eggs in their egg's colour, Sludge Juice green, precursor parts blue and grey letter by
  letter.
- Switches: *Mining › Crystal Hollows*, all on.

## 1.59.34 - Frozen treasures in the Glacial Cave

- **Every frozen treasure outlined (ESP):** in the Glacial Cave on Jerry's Workshop, one to four treasures freeze into the ice every
  ten seconds. SkyGlass outlines each one through the ice and writes its name over it - **gold** for the rare ones (Red Gift, Glacial
  Talisman, Frozen Bait, Glowy Chum Bait, Enchanted Packed Ice, Einary's Red Hoodie), green and white for the gifts, aqua for Glacial
  Fragments, light blue for the rest (Packed Ice, Enchanted Ice, Ice Bait). Break the ice around one to get it.
- Found at the 47 places the treasures freeze into (and any other item in ice), out to the ESP range; the outline goes the moment the
  treasure is taken. Penguins and the NPCs are left alone.
- Switch: *Events › Jerry's Workshop › Frozen treasures in the Glacial Cave (ESP)*, on.

## 1.59.33 - Lootshare for the Yeti

- **A Yeti calls your party in:** a moment after its party line, SkyGlass also sends "Lootshare!" - the word Feesh uses, so Feesh
  rings for it on your party's side.
- **"Lootshare!" from your party:** someone in your party sends it, and SkyGlass shows a green "LOOTSHARE!" title with their name.
- Both come with the two party switches under *Fishing › Alerts*; nothing new to turn on.

## 1.59.32 - Rare catches for your party, with the way there

- **Your rare catch tells your party where:** whenever SkyGlass shows the title of a rare catch (the Yeti on Jerry's island like
  every other one on the list, and the Vanquisher), your party gets one short line with your coordinates:
  `--> A YETI has spawned x: -12, y: 77, z: 104 <--`. It is Feesh's own party line with the coordinates inside, so Feesh shows its
  title for it, and SkyHanni, Skyblocker and SkyGlass's [Go] see the coordinates. A double hook says "Two YETIs".
- **Their rare catch shows for you:** such a line from someone in your party (Feesh's form or SkyHanni's "I caught a Yeti!") gives
  the title in the creature's colour with their name and the distance, and the path leads to them - only when no other path is
  shown and they are less than 400 blocks away.
- Only while you are in a party; SkyGlass learns it from the party's own lines. If it is not known yet, the first line goes out and
  Hypixel's "You are not in a party." is hidden.
- Two switches under *Fishing › Alerts*: *Rare catch: tell your party where* and *Party's rare catches: title and way*.

## 1.59.31 - Rare catch titles like Feesh

- **The same rare catches as Feesh:** the sea creatures that get a title when you catch them are now the 24 of Feesh's rare catch
  alert, each in the colour of its rarity there - mythic pink, legendary gold, rare blue, uncommon green. The Vanquisher keeps its
  own title (spawning nearby, purple).
- **New:** the Bloated Mithril Grubber gets a title (green). The Grim Reaper is pink now (mythic, with the big entrance), Thunder gold
  (legendary).
- The list and the rarities come from Feesh (Apache-2.0, credited next to the data).

## 1.59.30 - Ready to play from the first start

- **New players start with a hand-picked setup:** which features are on and off, where the cards sit and which keys do what come
  from the author's own settings. Nothing of one player is in it (pets, slayer bests, learned mob names, search history).
- **No setup sheet any more:** the first `/sg` opens the settings straight away - no "What do you play?", no Ironman question.
  Islands and skills keep their main switch on their page, and Ironman keeps its switch with the prices.
- **Reset settings** goes back to this setup; your favourites stay.
- The one title on your first SkyBlock join now reads "/sg › settings".

## 1.59.29 - Efficiency V on an axe is maxed

Silex cannot be put on an axe, so Efficiency V is the highest level there. On every axe it now gets the rainbow (or pink) like any
other maxed enchantment, instead of the colour of a level that could still go up. Pickaxes, drills and shovels are as before.

Not tested on Hypixel.

## 1.59.28 - Paths over jumps, Heavy Pearls found, the Hypixel Mod API

- **The path finder can jump.** Where a place is crossed by parkour, a path may now lead from an edge over a gap: up to three blocks
  on the level, two when the far side is one block higher, four when it is lower, straight, diagonal or in between, with free air
  on the way. It also goes up and down ladders and vines. Jumps are used for the Heavy Pearls only; every other guide walks as before.
- **Heavy Pearls, built again** (1.59.27 showed no path at all - it looked for something named "Heavy Pearl", and nothing in there
  is called that):
  - A pile of pearls is found by its slime (the thing you hit) or its "COLLECT!" tag, anywhere in the stomach under the Matriarch.
    Every pile gets a box and its number.
  - The path leads to the next pile, on foot and over jumps. The round goes upwards, because the acid rises: going back down
    counts as a long way.
  - With no pile left, or when the game says "Find a way to reach the top of the stomach!", the path leads to where you stand to
    punch the hanging pigs - that is the way out. `/sg pearl exit` sets another spot, `/sg pearl exit clear` takes the known ones.
  - Where the stomach is and where the pigs hang comes from the SkyHanni-REPO's map of the Crimson Isle (MIT) and the wiki.
- **Hypixel Mod API** (optional, MIT): with the official mod installed, SkyGlass hears from the server itself which island you are
  on - right on arrival, before the tab list is there, and with the "Area" widget switched off. `/sg status` shows what it said.
  SkyGlass runs the same without the mod. The API tells the place, your party, your rank and your ping; nothing of your SkyBlock
  profile (skills, slayers, items) - that still comes from what the game shows.

Not tested on Hypixel.

## 1.59.27 - Heavy Pearls: the shortest round and the way out

Crimson Isle, in the Belly of the Beast (Events > Crimson Isle, on with the page):

- **The path leads to the next Heavy Pearl**, in the order of the shortest round over all pearls and on to the way out. Always on
  foot along the ground - the teleport ways of the navigator are not used here.
- **The rest of the round is drawn too**: thin lines from pearl to pearl and to the way out, each pearl with its number.
- **After three pearls, or when none is left, the path leads out.**
- **The way out is learned** the first time you leave into the Matriarch's Lair. `/sg pearl exit` sets it to where you stand,
  `/sg pearl exit clear` forgets it. Until it is known only the pearls get a path.

It only shows the way. Not tested on Hypixel: what a pearl is in the world (a name tag, an item or an armor stand with "Heavy
Pearl"), the limit of three a day and the place name "Belly of the Beast" are assumptions. If no path shows up in there, run
`/sg dump nearby` inside once.

## 1.59.26 - Drill fuel only once

Hypixel's own "23,424/25k Drill Fuel" in the line above the bars is gone while the fuel card beside the hotbar is on: the fuel stood
there twice. With the side cards switched off (HUD > Cards beside the hotbar) the line shows it as before.

Not tested on Hypixel.

## 1.59.25 - No drill READY, the path goes round the wall

- **The READY title of the drill is gone.** No blue READY when the pickaxe ability is back, no "… ready" pop for a drill, pickaxe or
  gauntlet, no ring around the crosshair. "Mining Speed Boost is now available!" is Hypixel's own chat line again. The DONE title of
  a commission stays, and so does the "ready" pop of other items.
- **The commission guide no longer ends at a wall.** A vein within a few blocks counted as reached even with rock in between, so the
  path to Peridot ended at 115 127 379 instead of going in at 92 122 398. Now the block has to be in sight from where the path ends
  (or under your crosshair), so the search goes on round to the open side. The search may look at twice as many spots for that.
- **Peridot entrance known.** When the search still finds no way to a Peridot vein in the Glacite Tunnels, the path leads through
  the entrance at 92 122 398 first.

Not tested on Hypixel. The sight rule applies to every commission vein (Dwarven Mines and Crystal Hollows too).

## 1.59.24 - New version number

The same mod as 1.57.19, nothing else changed. The number moves up to 1.59.24 and counts on from here.

## 1.57.19 - Status and a dump of your own inventory

- **`/sg status`** answers with what SkyGlass reads right now: Hypixel, the SkyBlock board with island and place, the slayer quest,
  the tab widgets, the loaded prices and their age, the item list, the mayor and the debug recording. When a feature shows nothing,
  look here first: a missing tab widget is the usual reason.
- **Ctrl+Shift+D in your own inventory** writes every item with its lore and data to `config/skyglass/dumps`, as it already did in
  chest menus. Items that have no chest to lie in can now be checked too.

Not tested on Hypixel. `/sg status` does not yet show when each chat pattern matched last.

## 1.57.18 - No slayer card without a quest

- **Fixed: slayer card and board rows stayed forever.** The tab list's Slayer widget ends with the slayer level's XP
  ("101,805/400k"); that line was read as a quest's progress, so a quest was "running" all the time - and a real quest showed the
  level XP instead of its kills. Now only the quest's own line counts ("4/39 Kills", "(0/5k) Combat XP"), the boss must be a real
  boss name, and a widget that names no quest means: there is none.
- The session card goes 15 seconds after the quest ends (was two minutes).
- Not tested in game.

## 1.57.17 - Slayer goals: bosses and cost, for every slayer

- **Bosses to go and quest cost:** under the goal's steps the card works out how many bosses the missing material takes (Wolf
  Tooth, Revenant Flesh, Tarantula Web, Null Sphere, Derelict Ashe), what their quests cost in total, how long that is at your pace
  and how many of the material one boss gives. The drop per boss is your own average once three bosses are slain this session
  (from the "[Sacks]" messages); until then the middle of SkyBlock's range for the tier, marked "~". The Vampire has no table: its
  numbers come only once measured.
- **A goal for every slayer:** Combat & Slayer > Goals has one menu per slayer with everything made of its material (about 25
  items each, minions and sacks left out) and "None". `/sg goal <item>` still works for anything else (a plain drop, too).
- The settings menu fits long lists now (tighter rows, moved to fit the screen).
- Not tested in game. The tier is the one of your running quest; rare drops (RNG) are not part of the boss count.

## 1.57.16 - Slayer card with a goal

- **Slayer card, compact:** the quest bar, then three facts (bosses with the rate, XP and bosses to the next level, RNG meter).
  Average quest, best kill, session XP, drops and spent coins are gone from the card.
- **Goal with its steps (Ironman):** one item per slayer, shown in the card with a bar: what its recipe asks for, then the raw
  materials still missing - each with how many you have (sacks, storage, inventory) and how many it takes; green with a tick when
  enough. Sven starts with the Overflux Power Orb (Golden Tooth, Overflux Capacitor, Enchanted Redstone Block, Mana Flux Power Orb,
  then Wolf Tooth and the rest). `/sg goal <item name>` sets another one for the slayer you are on, `/sg goal off` removes it.
  Recipes are the planner's (NotEnoughUpdates-REPO, MIT). Nothing is ever bought.
- **The big show on the drop:** when a rare piece of your goal drops (the goal itself, or a part it takes one or two of, like the
  Overflux Capacitor), the full show plays - bold, rings, rainbow, sound - also with Moments off; only Effects: Off keeps it away.
- Switch: Combat & Slayer > Slayer > "Goal in the card". Not tested in game; the sack numbers need each sack opened once.

## 1.57.15 - Boss title from the chat line

- **BOSS title:** it now comes from the chat line "SLAYER BOSS! The … spawned!". Before, it waited for "Slay the boss!" on the
  board or the tab list, or for the boss's name tag - a boss that dies within two seconds was over before any of them showed.
- **Mini-boss chat line:** the line reads "SLAYER MINIBOSS! The … spawned!"; the old check looked for another wording and never
  matched. Outside the Park the title now also comes from this line (in the Park the tags already say it).
- Not tested in game. "SLAIN + time" is still a moment and stays hidden while Moments are off.

## 1.57.14 - Slayer everywhere

- **The quest is always known:** where the sidebar does not show the slayer quest (Spirit Cave, Howling Cave with an objective), it is
  read from the tab list's Slayer widget - boss, "12/55 Kills", "Slay the boss!". Without that widget it is counted on from the last
  real number and marked "≈". The board's slayer rows, the boss card, the session card, the titles and the tracker work there now.
- **The slayer cards are on again** (boss card and session card; they were switched off with the other cards in 1.56.8).
  *Combat > Slayer*.

## 1.57.13 - Fixes from the first debug recording

- **Slayer in the Spirit Cave and Howling Cave:** there the sidebar shows the Campfire Trials objective instead of the slayer quest, so
  SkyGlass lost the quest - no boss card, no titles, "SLAIN Other". The quest is kept now until the chat says it ended.
- **Charges:** Hypixel writes used charges as another symbol behind the ready ones. Two ready and three used read as "three ready".
- **Health:** when no fresh line from SkyBlock is there, the bar shows the health on SkyBlock's scale, never Minecraft's small number.

## 1.57.12 - Minibosses in the Park

- **Every miniboss until you hit it once** (the Park: Howling Cave and its other areas): each slayer miniboss near you, whoever spawned
  it, gets a one-second "MINI-BOSS" title and glows through walls. Your first hit plays a bright note and its glow goes; a second hit on
  the same one plays a low note. Only what is around you counts. *Combat > Slayer > Park: every miniboss until you hit it once*.
- **Sven:** a "PUPS SOON" title a little before your Packmaster reaches half health.

## 1.57.11 - Debug recording

- `/sg debug start` records everything a developer needs to find what does not work, `/sg debug stop` ends it and names the file,
  `/sg debug mark <text>` sets a marker ("here it broke"). The file is `config/skyglass/debug/session-<time>.log` on your PC - nothing
  is sent anywhere. It holds chat lines (other players' too), the scoreboard and tab list, opened menus with their items, what is
  around you and which ESP claims it, which SkyGlass features fired and which never did, errors, and FPS.
- Switched off it costs nothing.

## 1.57.10 - The fix round of 1.56.29 taken back

- Asked for by the owner: the big clean-up of 1.56.29 broke things, so its changes are taken back - 516 of its 608 edits; everything
  built before and after it stays. Still the clean-up's version: 18 files it rewrote whole (chest value, Diana, commission guide and
  card, metal detector, mineshaft ESP, shaft portal, visitors, navigator, sea creature card, Hollows map ...) and the places later
  features were built on.
- Back with it: its crash guards around chat handling and its safer config writing are gone again.

## 1.57.9 - Debug page for testers

- **About > Turn everything off:** one button, and every feature and every ESP of SkyGlass is off.
- **About > Debug:** a page for testing and bug reports. One switch per part - the islands and skills (Mining, Combat, Fishing,
  Farming, Foraging, Dungeons, The End, Events) and the general parts (HUD, scoreboard, tab list, chat, items, storage, navigation,
  trackers ...). Off remembers what was on, on brings it back; "Bring everything back" does that for all parts at once.

## 1.57.8 - Farming and Garden

- **Visitor stock:** the "Accept Offer" tooltip shows what you have of every item a visitor asks for - have / need, stacks,
  "craftable" - from sacks, storage and inventory, never the Bazaar. On Ironman it replaces the cost card.
  *Farming > Visitors > Your stock on Accept Offer*.
- **Rare visitor rewards:** an offer with a rare reward gets a gold frame and "Refuse Offer" takes no click; hold Ctrl to refuse anyway.
  *Farming > Visitors*.
- **Pest plot key:** one press sends one `/plottp` to an infested plot. *Farming > Pests > Teleport to an infested plot*.
- **Pests by kind:** the profit card on the Garden lists each pest kind you killed and what its drops were worth. *Farming > Pests*.
- **Coins per hour:** the farming card shows what your crops per hour are worth - at the NPC on Ironman.
- **Mouse lock:** a key keeps the camera still while you farm; it lets go after a minute without farming or when you leave the Garden.
  *Farming > Mouse lock off / on*.
- **Calmer Garden chat:** hide your visitors' talk (Beth, Maeve and Spaceman stay) and the vacuum's "no pests" line. Both start off.
  *Farming > Chat*.

## 1.57.7 - General

- **Update hint:** a newer SkyGlass on GitHub shows under *About > Updates* and as a dot beside About. Nothing is downloaded. Switch:
  *About > Look for a newer version*.
- **Cleaner screen, more frames:** hide far entities (your outlines stay), empty armor stands, pet name tags and lightning; a steady hand
  when your item only updates. All start off. *General > Cleaner screen*.
- **Particles by kind:** explosions, smoke and flames, hits, potion swirls. *General > Cleaner screen > Particles*.
- **Anvil:** with a book in the anvil, matching books are green and the same enchantment at another level is red.
- **Books:** the enchantment's short name in the corner, ultimate ones pink with a star. *Inventory & Items > Menus*.
- **Your XP:** "Your XP: 213 levels" under every cost in levels (anvil, enchanting table, Hex). *Inventory & Items > In every menu*.
- **Item list:** where an item lies (sacks, inventory, each backpack and Ender Chest page), and "Can make" (or Tab) lists only what you
  can craft right now. `/sg items`.
- **Sacks:** the "[Sacks]" line can stay out while the pickup log shows the same items. *Chat > Hidden Messages*.
- **God Potion:** one title when it is about to run out. *Notifications > Reminders*.
- **Players' chat lines:** "312 Steve: hi" instead of "[312] [MVP+] Steve: hi", with the Ironman or Bingo sign from the tab list.
  Starts off. *Chat > Players' lines without brackets and rank*.
- **More hidden messages:** other players' deaths, /show, the welcome line, Fire Sale announcements, empty lines. *Chat > Hidden Messages*.
- **Long tooltips scroll** with the mouse wheel. *Inventory & Items > Menus*.
- **The mouse stays** where it was when one menu closes and the next opens. *Inventory & Items > In every menu*.

## 1.57.4 - The real health on the bar

- The first "current/max" of Hypixel's action bar is always your health - whatever colour it has (orange with absorption) and whatever
  heart a resource pack's font draws. The bar no longer falls back to vanilla's small number.

## 1.57.3 - Cards beside the hotbar, your pack's item icons, foraging

**Beside the hotbar** (*Look > HUD > Cards beside the hotbar*)

- **Right:** three single cards, each movable in the HUD layout - the vitality at the bottom, your weapon's charges above it, the fuel
  of the drill in your hand above that. A card that has nothing to show is gone and the ones above it move down.
  - **Charges** are circles in your accent colour (55 %). A used one turns grey, from the right; they come back from the left.
  - **Drill fuel** is a green bar with a rounded end: 2k of 10k fills a fifth, with "2k/10k" on it.
- **Left:** your arrows while you hold a bow, or your bait while you hold a rod - the item's own icon, its name and how many. The
  defense bar is gone.
- **Health with absorption:** Hypixel writes it in orange then. It is on the health bar again instead of as text above the bars.

**Item icons from your resource pack**

- Every item picture SkyGlass draws (item list, recipes, tracker, cards) takes the model your active resource packs give that item, when
  one of them has it. Packs for the Catharsis mod work as they are, whichever you use; enchanted books too.

**Foraging and hunting**

- **Floor drops on Galatea and in Torrhus Canyon:** a pink box and a beam through walls, found the way the Safari's are
  (*Foraging & Hunting > Hunting > Floor drops through walls*).
- **Short shard lines:** captures, charms and loot shares become "◆ Birries Shard"; the same shard again within a minute counts up in
  one line ("×5"). Hover it for Hypixel's line (*Foraging & Hunting > Shards > Short shard lines in chat*).
- **Contest result in one line:** Agatha's or Miria's bracket, points, personal best and where to claim, as one chat line
  (*Foraging & Hunting > Tree gifts in chat*).
- **Logs per hour:** the Foraging card has a row for the logs you gain, with the total and the rate ("Fig Log 12.4k 3.1k/h").
- **Huntrap misclick guard:** in the Hunting Toolkit a click on an empty Huntrap is not sent and the trap gets a red frame; hold Ctrl to
  click it anyway. It only stops your own click (*Foraging & Hunting > Hunting*).
- **AIR title without a rod:** the "almost out of air" title also comes when you dive without fishing.
- **Quiet phantoms in the Safari:** *Mute the phantoms* now also covers the Critter Safari.

## 1.57.2 - Fishing

- **Fishing rows on the scoreboard:** while you fish, the board's Fishing part shows what SkyGlass reads anyway: "Nearby 7/10 · 4:12",
  rare health ("Lord Jawbus 45%"), "Totem 2:41", "Golden Fish 6:12", "Festival 52:10 · Sharks 14", "Spirit Mask 0:24" and
  "Last kill 23.4 s". Each row only while it has a value, and the part stays while you fight your catches.
  *Fishing > Scoreboard > Rows while you fish*.
- **Hypixel settings:** the Fishing page says which Hypixel settings must stay on: Fishing Status Holograms (bite timer, !!!) and Sea
  Creature Chat (catch lines).
- **Repeat trophies hidden:** Hypixel's "TROPHY FISH!" line for a bronze tier you already have is left out. A new tier, gold and diamond
  always show. *Fishing > Chat and session > Hide repeat trophies* (Off / Bronze / Both).
- **Bobber timer:** the seconds your own bobber has been in water or lava, small beside it. It turns green from 20 s in lava, when the
  Slugfish can bite. *Fishing > Bite > Bobber timer*.
- **Since the last one of each:** a rare catch counts since the last one of the same creature ("★ LORD JAWBUS #4 after 312"). A sea
  creature's rare drop says after how many it came ("Radioactive Vial · after 23 Jawbus"), also under a flying drop.
  *Fishing > Chat and session*.
- **What a trophy fish needs:** hover a trophy line to see its condition, e.g. Slugfish "bobber in lava for 20 s or more".
- **Fishing Festival:** with Marina's perk (mayor or minister) you get a reminder a minute before it starts
  (*Events > Reminders > Which Events*), and a board row with the time left and your sharks while it runs.
- **Totem warning:** a title 30 seconds before the Totem of Corruption runs out, so you can place a new one. *Fishing > Rings*.
- **Spirit Mask:** after it saved you, its cooldown counts down on the board. The time comes from the mask's own lore.

## 1.57.1 - Mining

**Mining**

- **Corpses on the profit card:** in the Glacite Tunnels and mineshafts each kind (Lapis, Tungsten, Umber, Vanguard) gets one row - how
  many, what their keys cost and what their loot was worth (on Ironman at NPC prices). Only the keys come off the total; the loot is in
  the item list already.
- **Loot in one chat line:** a corpse's loot becomes "◆ Umber corpse · 7 items · +412k" (loot minus key, with Corpse profit on), the
  Crystal Nucleus bundle "◆ Nucleus loot · 12 items · +1.2M". Hover shows the whole message.
- **Glacite Tunnels:**
  - The mineshaft portal you found counts its 30 seconds down at its outline ("Mineshaft 14m · 22s", red for the last ten).
  - The cold warning comes where you set it (*Mining > Glacite Tunnels > Warn at*, -50 unless changed) and says to use an Ascension Rope.
  - The board's pity says when it is about full ("1,640/2,000 · ≈ 6 min", from your own pace).
- **Crystal Hollows:** a "Worms" row on the board while you farm Scathas or fish worms ("5 · next in 12s · Scatha 2"), so the worm card can
  stay off.
- **FORGE READY:** a title with the item when a forge slot finishes, on every island (*Mining > More*).
- **HotM:** a perk's level number turns green when your powder pays its next level (red for a disabled perk still wins).
- **Commissions:**
  - The mobs an open commission asks for glow (Goblins, Glacite Walkers, Treasure Hoarders, Automatons …) in the Dwarven Mines and the
    Crystal Hollows.
  - The commission guide works there too: Mithril and Titanium (along the island's paths into the named area first) and the gemstone
    collectors, with the tunnels' rules.
- **From the sacks (Ironman):** pick a key under *Keys* ("Missing ingredient from the sacks"). Over an ingredient in the recipe panel (R) or
  in a recipe menu it sends one `/gfs <item> <missing>`: what one craft needs minus your inventory, at most what your sacks hold.

## 1.57.0 - Fixes from the big comparison

The comparison of every island, grind and skill with the other mods (`docs/AUDIT.md`) found these, all fixed:

- **Ironman:** corpse loot and keys, visitor costs, drop values and the museum list no longer use Bazaar or AH prices, only what the NPC
  pays. On Ironman the museum list shows what you have first (donate it), then the most XP, and a click opens the recipe instead of
  searching the Bazaar or the auction house.
- **Vampire slayer (Rift):** its quests cost Motes, so they are no longer taken off the coin profit, and the board's "Cost" says motes.
- **Trophy fishing:** "FIRST" only shows when the catch made the tier new. A tier known from Odger's menu showed FIRST again.
- **Diana:** bare coordinates from the party are a "Shared spot", not an Inquisitor. Waypoint and title name the mob the line names.
- **Zealots:** your kills come from the tab list's bestiary widget when it shows Zealots, so kills of other players next to you no
  longer count.
- **No Kuudra left:** the prestige line in tooltips and the Kuudra warps in the tab completion are gone.
- **Golden and Diamond Goblins** get a title again (kill it), with the goblin glow's switch. Before, they only came as an archived
  moment.
- **Board:**
  - The fishing lines now also show on Galatea and in the Crystal Hollows.
  - Today's Sky Mall buff shows with the mining lines. It was tied to the HotM lines, which start off.
- **Effects** are also read from the tab list's "Active Effects (36)" widget, where Hypixel puts them. The second column of players no
  longer ends up in that widget.

## 1.56.32 - Vitality on the card, finer charges

- **Vitality** now really lands on the card. Hypixel writes it as "124/124" followed by a mark that SkyGlass took for the
  overflow-mana mark, so it stayed in the line above the bars. Now any red current/max with a mark other than a heart counts as
  vitality.
- **Charges** look finer (asked for):
  - Every pip is a socket sunk into the glass.
  - A charge fills it as a glassy capsule: light on top, its colour below, a soft shine on its upper third.
  - A charge grows out of the middle when it comes back and shrinks away when it is used.
  - *Effects: Full* adds a faint halo round the lit ones; *Off* has no motion.

## 1.56.31 - The whip as a real band, charges and vitality on the right

- **Soul Whip / Flaming Flay** (asked for, after a look at 1.56.28): the beam now replaces the lash's particles one to one.
  - It stays where the particles were and no longer swings round with the camera. Its first piece used to start at your hand and
    follow your view, so turning bent the whole beam.
  - It is a thick band in the world, as wide as the particles' cloud, no longer a thin line of a few pixels. It always faces you, and
    walls hide it as they hid the particles.
  - It grows as the particles come, in their small arc up and down onto the target, smoothed between their points. Each piece fades
    after about a particle's life, so the lash flows out and its tail goes first.
  - *Effects: Minimal* draws the band with a brighter core. *Full* adds a soft glow around it and the sparks off a mob that is hit.
- **Charges and vitality** (asked for): the card now sits **right** of the hotbar, rounded glass in the SkyGlass style.
  - Vitality is at the bottom as a red bar with "124/124" on it.
  - The charges are above it as round pips, lit in the colour Hypixel gives them and empty once used. SkyGlass now reads them as
    Hypixel writes them in the action bar - a row of symbols such as "ⓩⓩⓩⓩⓩ" - so they no longer stay in the line above the bars.
  - More than ten charges become a bar with a number.
  - The card has a new place in the HUD editor ("Charges and vitality"). The defense stays as a slim bar left of the hotbar.

## 1.56.30 - Big catches make an entrance

- **Big entrance for mythic catches** (asked for): Lord Jawbus, Thunder, Ragnarok, Titanoboa, Wiki Tiki, Nessie, Frog Prince, Giant
  Isopod, Plhlegblast and Reindrake no longer come with a plain title. Their name builds up letter by letter, each letter popping in and
  flowing from white into the rarity colour; then a light runs across it once and "RARE CATCH · MYTHIC" ("DOUBLE HOOK" when there are
  two) slides up under it, with a sound. It sits in the upper third, so the crosshair stays free. With *Effects: Full* the edges of the
  screen also beat in the colour and two shock waves run out. It plays although the moments are archived - a fight starts - under its
  own switch: *Fishing > Alerts > Big entrance for mythic catches* (on). With *Effects: Off* it is the plain title.
- Every other rare sea creature (Yeti, Water Hydra, Grim Reaper, Great White Shark ...) keeps its title "NAME · RARE CATCH · LEGENDARY".
- The sea creature cap no longer puts a second big "SEA CREATURE CAP" text on top of the KILL title. With *Effects: Full* the red
  pulse at the edges stays, now drawn as one element instead of about seventy.

## 1.56.29 - The big clean-up

The whole code (about 51,000 lines) was checked area by area and cleaned up. What you notice:

- **Charges and vitality** (asked for): left of the hotbar a glass card - your weapon's charges on top (amber), the vitality below
  (red), each with its value. Charges come from the action bar ("Charges: 3/5", e.g. Felthorn Reaper), else from the held weapon's
  lore; they no longer appear in the line above the bars. Movable in the HUD editor; *Defense, charges and vitality* switches it.
- **Safer:** a chat line from another player (coordinates, "GOOD CATCH", a pasted trophy line) could throw an error inside the chat
  packet - on current Minecraft that disconnects. All chat handling is guarded now, and pasted lines no longer count as your trophies,
  dragons, zealots or golden fish. A config.json that cannot be read is kept as config-broken-<time>.json instead of being replaced by
  the defaults; the config is written in one step. "Reset All Settings" keeps what SkyGlass learned (accessory bag, slayer records,
  friends, warps ...).
- **Memory:** every chest menu ever opened stayed in memory with its items; the previous world stayed referenced after a server switch
  in several places. Fixed.
- **Fixes:**
  - Chat: the ad filter no longer hides NPC dialogue or plain questions.
  - Board: the Forge card no longer disappears when a forge is ready, and rows land in the right card. Profile switches no longer
    count as coins gained. HotM tier 8 needs 557k.
  - Mining: the Emissary path after finished commissions shows again. Metal Detector marks stay in the Mines of Divan. Corpses are not
    "looted" by a click.
  - Navigation: areas.json is really saved. Paths end on an island change and no longer cross fences. `/sg wp del` deletes one waypoint.
  - Items: Ironman uses NPC prices everywhere. Hatcessories count for Accessory Power. A click on the Reforge or Museum card can no
    longer throw the item on your cursor. Museum "donated" works for starred items.
  - Slayer: the boss timer no longer restarts on a missed tag (no false records), and the mechanic titles stop blinking.
  - Overlays: after resizing the window, clicks reach the glass overlay again.
  - Keys: several bindings on one key all work. "Sets per row" works. "Pause between commands" cannot go below 250 ms.
- **No automation:** a click on a set on another page used to send a chain of page clicks and then equip it - now one click is one
  menu click (the first flips and marks the set, the second equips). SkyGlass writes no info chat lines any more (Diana's [Share]
  line is gone; the title says it).
- **Smoother:** many things that were worked out every frame or tick are cached now (tab list, board, tooltips, chest value, slot
  marks, item lock, damage numbers, sea creature card, navigation path), many small GUI elements are drawn as one, and files are no
  longer written while you play.

## 1.56.28 - Rare catch title, whip as a beam

- **Rare sea creature title:** a rare, legendary or mythic sea creature you catch gets its name as a big title over "RARE CATCH ·
  LEGENDARY" ("DOUBLE HOOK · ..." with two) and a sound. It was there before but almost never seen: the titles had one place, and the
  bite countdown, renewed every tick, wiped the catch title out at once. Titles now have two places - what is renewed every tick (the
  countdown, the bite, a boss warning) in the middle, single events in the upper third; a warning in the upper third still goes first.
- Catch lines are matched by their letters and digits only, so a different apostrophe or dash does not stop it (the Puddle Jumper's
  line never matched before).
- **Whip as a beam** (Combat & Slayer > Combat): when you use a Soul Whip or a Flaming Flay, the lash's particles are left out and a
  line in your colour (8 to choose from) takes their place - through exactly the points the particles came at, so it grows as fast and
  as far as they did and is gone when they are. A mob the beam reaches flashes in its colour; with Effects: Full sparks fly off it.
  Minimal: one line and the flash.

## 1.56.27 - The bobber flies again

- Found with the bobber recorder (20 casts on Galatea): right after every cast Hypixel tells the client that your bobber is hooked
  into an entity that was born with it at the same spot - a companion that flies along, not a mob. Minecraft then glues the bobber
  to that companion and stops moving it by itself: it stood still for a few ticks, jumped in three steps to the companion's next
  position, stood still again, and ended where the companion ended - "it stops, throws strangely and hangs in the ground".
- **Smooth bobber** (Fishing > Bite, on): such a companion is not taken as hooked - the bobber flies with Minecraft's own physics and
  Hypixel's positions correct it like any thrown thing. A real mob you hook stays hooked. Only what your client shows changes.
- The recorder (`/skyglass debug hook`) now also writes what the server hooked the bobber into and when SkyGlass left it out.

## 1.56.26 - A recorder for your bobber

- **`/skyglass debug hook`** records your own bobber, cast by cast, into `config/skyglass/hooklog` (the last 20 casts): one line per
  tick with where your client has it, its speed, ground / water / wall, where the server pulls it to and how far apart the two are,
  and how long the tick took (stutters are marked). A summary on top says where your client saw it land and where the server put it.
  It only watches - SkyGlass never moves the bobber. Off after a restart.

## 1.56.25 - The bite timer is Hypixel's

- The big yellow number in the middle of the screen while fishing ("19", "100") came from an old bite title that showed **every**
  number near your bobber - damage tags and other players' timers too. It is gone; the bite title, the bell and the ring now live in
  one place and take only Hypixel's own countdown over your own bobber, which always has one decimal ("1.5"), plus "!!!" on the bite.
- One sound on a bite (the bell), not two.

## 1.56.24 - Fishing cleaned up

- **Your cast is never hidden:** "hide other players' hooks" only hides a hook whose owner is known and is someone else - right after
  a cast your own hook did not know its owner yet and vanished for a moment, so the cast looked strange.
- **Less work while fishing:** the bite ring looks for the tag over your bobber 20 times a second in the client tick instead of every
  frame; the damage-number check near bobbers runs once per tag name instead of every frame; the sea creature helpers (rare creatures,
  totem, cap) share one search of the tags around you instead of three. Next to many players this was the cause of stutter that made
  the bobber look stuck.
- The bite ring keeps to the tag over your own bobber (see 1.56.23) and shows Hypixel's number as it is.

## 1.56.23 - Your own fishing timer, next to other players

- With other players fishing right next to you, the bite ring could read *their* timer: it now takes only a tag that came up after
  your own cast and then keeps to that one tag until it is gone. Other players' bobber timers are kept out of the damage numbers in a
  wider area too.

## 1.56.22 - Fishing timer fixed, ESP glows

- **Fishing:** the timer Hypixel puts over a bobber ("19") was taken for a damage number and drawn big and yellow - over your bobber
  and over everyone else's. A tag right above any fishing hook is never damage now. The bite ring reads only the tag right above
  *your* bobber, shows Hypixel's number as it is, keeps it through a short lag instead of blinking, and no longer counts its own
  seconds.
- **ESP glows:** ghosts, your slayer boss and its minis, pests and Safari critters are outlined with a glow through walls instead of a
  box around their hitbox. Boxes come back with *ESP > Boxes instead of glow*.

## 1.56.21 - Less on items

- The level numbers on items no longer show a Kuudra key's tier or the speed set on Rancher's Boots - SkyGlass leaves Kuudra and
  Rancher's Boots out from now on.

## 1.56.20 - Charges back, potion timer, ghost size

- **Action bar rest:** while the glass bars hide SkyBlock's action bar, everything in it that no bar shows - the charges of a
  Felthorn Reaper or another weapon, an ability's cost, counters - stands as one line in its own colours above the bars (above the
  skill XP bar when that shows). It fades when the server stops sending it. The inventory panel sits a few pixels higher for it.
- **God Potion and effects** on the board (Scoreboard > Cookie buff's group): "God Potion 11h 32m", orange in the last ten minutes,
  or "Effects 12" - read from the tab footer whenever the server sends it, counting down in between.
- **Ghosts:** a size slider (Money Making Methods > Ghosts > Ghost size, 100-160 %, default 115 %); with Effects: Full a ghost
  bursts into a small puff of dust in its look's colour when it dies.

## 1.56.19 - Ghosts as one wide figure

- A ghost with a look is no longer a painted creeper: the creeper stays invisible and its **charge shell** (a little bigger and wider
  than a creeper) is drawn solid and fully lit in the look's colour instead of Hypixel's swirl - one wide figure of one colour.
- **Pink** (default): magenta, **cyan once you have hit it** - you see at once which ghost you are on. Every other look has its own
  "hit" colour too. Drawn 1.15 times as big.

## 1.56.18 - Bigger ghosts without the creeper face

- Ghosts drawn in full (Money Making Methods > Ghosts > Ghosts look like) are **1.3 times the size** of a creeper and no longer carry
  the creeper's face or pattern: one figure of one colour, lighter at the top, with a lighter hem at the legs.
- New look **Pink** (an even magenta) replaces "Creeper" and is the default; Black, Smoke, Aurora, Ember, Gold and Your accent stay.

## 1.56.17 - Gemstones and Ghost Shards on the ghost card

- **Gemstones count:** with the Gemstone Gauntlet ghosts drop gemstones. In the Mist every gemstone that comes in - into the
  inventory or the sacks - is part of the ghost session: one row per kind (Ruby, Jade …) with what all of it is worth and how many
  Fine ones you have, in the gem's colour. Gemstones that your sack compacts (Rough and Flawed out, Fine in) are counted as what
  they became, not twice.
- **Fine gemstones get a show:** a Fine one - dropped, or made by the sack's auto-compacting - turns in the middle of the screen with
  "+1 Fine Ruby", then splinters into small gems of its colour that fly into the money; its row lights up. Rough and Flawed come in
  quietly.
- **Ghost Shards:** a Ghost Shard you get in the Mist (Black Hole, Charm) is on the card too - count, worth, per hour - and flies in
  the same way, in ice blue.

## 1.56.16 - Ghost drops burst into coins

Only for ghosts (*Money Making Methods › Ghosts › Drops burst into coins*, on):

- When a drop has turned in the middle of the screen, it **bursts into coins**: they spray out, hang for a moment and rush into the
  money number on the Ghosts card. Each one lands with a small clink that climbs higher - and the number waits for them and counts
  up as they arrive, with the green "+120k" beside it.
- **The worth decides the shower:** a Volta a handful of coins, a Plasma more, a Sorrow a real shower.
- **Rare ones glow:** a Sorrow, Ghostly Boots or a Bag of Cash also lets a warm gold glow breathe in from the top and bottom edge of
  the screen for a moment.
- Light on the frame rate: with Effects Minimal at most eight coins, with Full up to thirty (most of them sparkles), with Effects Off
  nothing - the number then counts up at once.

## 1.56.15 - Ghosts look like ghosts, and a profit card that feels like money

- **A real ghost:** the looks no longer paint a coloured creeper. A ghost now has a pale, smoky body that is lighter at the top, a
  face with two dark eyes and a round mouth, and legs that fade into dark wisps. *Black* keeps its glowing ice-blue eyes; Smoke,
  Aurora, Ember, Gold and Your accent are lighter, ghostly versions of their colours.
- **The money card** (every money making method gets it; Ghosts is the first): the coins you made as a big number that counts up
  when a drop pays in, the last gain in green beside it, your pace per hour - green near your best hour, gold above it - and a bar
  to the next goal (250k, 500k, 1M, 2.5M … 1B). Reaching a goal lights the card gold with a rising chime; your best session and best
  hour are records (kept in `config/skyglass/mmm.json`) and beating one stands as a gold line on the card for a minute.
- **Ghost rows:** every drop with what it brought in coins and per hour; a row lights up in the drop's colour when one comes in.
  "Since Sorrow" turns gold - "Sorrow is due" - once you are past your usual distance.
- *Money Making Methods › Goals, records and the running number* switches the goals, records and counting off (a plain card).

## 1.56.14 - Ghosts you can see, and Money Making Methods

- **Ghosts in full** (*Money Making Methods › Ghosts › Ghosts look like*): a ghost of the Mist is an invisible creeper - you only see
  its swirl. Now it is drawn whole, not invisible and not see-through, in the look you choose:
  **Creeper** (the plain one), **Black** (black, its face glows ice blue), **Smoke** (blue and pink - the default), **Aurora** (teal
  and violet), **Ember** (dark with fire), **Gold** and **Your accent**. The smoke looks drift over the creeper in two colours with
  light wisps, never the same twice, and every ghost breathes a little at its own pace; the creeper's own pattern and face stay.
  "As Hypixel shows them" switches it off. Cheap: one small texture repainted ten times a second while ghosts are on screen; with
  Effects: Off it stands still. Only in the Mist - every other creeper stays as it is.
- **Line to the nearest ghost** (off): a thin line through walls to the ghost closest to you.
- **Crosshair marks a ghost in reach** (on): four short green strokes around the crosshair while a ghost is under it and close
  enough - a click would hit. You still click.
- **Money Making Methods** - a new page in the settings (`/sg`), with a dollar sign. Every method is one row that opens and closes
  with a click (the chevron points down while it is open). The first one is **Ghosts**: the card, the look, the outline, the line,
  the crosshair mark and the low health warning live there now, no longer on the Mining page. A search still finds them.

## 1.56.13 - Data in place II: tokens on the icon, Accessory Power in the bag, less clutter

Again without a single new card - numbers on the items you already look at.

- **Heart of the Mountain / Forest:** the tokens you have left to spend stand as a purple number on the tree's own icon in its
  menu (grey at 0). No card for it. (Perk costs stay in the perk's tooltip, the level on the perk.)
- **Accessory Bag:** every accessory shows the Accessory Power it counts with - a grey 0 on one that does not count because you own
  a better one of its family.
- **SkyBlock Menu:** your SkyBlock level as a number on the levelling item.
- **Pets menu:** a pet that holds an item shows that item small in its corner (XP Share, Tier Boost …).
- **Sky Mall on the board:** today's buff ("Sky Mall: +100 Mining Speed") as a row under the HotM rows, instead of the chat line
  that is hidden. It stays for one SkyBlock day.
- **Enchantment levels as numbers** (*Item Info & Prices › Enchantments › Levels as numbers*, off): "Sharpness 7" instead of
  "Sharpness VII".
- **No empty tooltips:** a menu's filler panes (no name, no text) no longer show an empty tooltip box.

## 1.56.12 - Settings: the search starts when you click its field

- **No more search by accident:** a key pressed in the settings (`/sg`) no longer starts a search. Click the search field (or press
  Ctrl+F) first: its frame turns to the accent colour, a caret blinks and it says "Type to search" - then you are in it.
- **Copy and paste:** Ctrl+V pastes into the field, Ctrl+C copies its text, Ctrl+X cuts it; Ctrl+Backspace or Delete empties it.
- **Leaving it:** Enter or a click anywhere else leaves the field and keeps what it found; Esc leaves it and clears the search; the
  field's × clears it and keeps you in.

## 1.56.11 - Data in place I: numbers on items, craft and accessory line, active pet

From the list in `docs/DATA-FEATURES.md` - everything that needs no menu dump. No new cards: numbers on slots, one line in a tooltip.

- **More numbers on items** (*Inventory & Items › Level numbers on items*): a potion's level, a New Year Cake's year, a Kuudra key's
  tier (1-5), the speed set on Rancher's Boots and the blocks walked with a Prehistoric Egg ("12k") - read from the item's own data,
  in every menu. *Stars as a number on items* (off) adds an item's stars, master stars in red.
- **Perk switched off:** in the Heart of the Mountain / Forest the level number of a perk whose lore says DISABLED is red.
- **Craft line** (*Item Info & Prices › Craft line*): "Craft: 160 Enchanted Diamond + 32 Stick · can make 2" - what an item is made
  of in one line, green what you have enough of (sacks, storage, inventory), red what is missing. "Forge:" for forge recipes. Not on
  items you carry and not for what an NPC sells; more than four ingredients end in "+ 2 more".
- **Accessory line:** every accessory's tooltip says what it is to your bag - "missing · +12 AP", "upgrade of your Speed Ring · +3
  AP", "you own a better one", "in your bag". Needs the bag's pages opened once (as the Accessory Power panel does).
- **Pets:** the XP line ends with "· candy 7/10" for a pet that was fed Pet Candy (red at 10). In the Pets menu the pet that is out
  has a green frame (*Inventory & Items › Pets menu: your active pet framed*).
- **Menu dump with item data:** Ctrl+Shift+D now also writes each item's own data (the "#" line). The rest of the list - Heart of
  the Forest, Bestiary, essence shops, Garden upgrades, RNG meter … - needs such dumps before it can be built right.

## 1.56.10 - Small wishes: item pictures as Hypixel draws them, flying drops, one card in the Mist, less noise

- **Item pictures:** Hypixel now draws about 1,350 items with models of its own resource pack - every gemstone, Plasma, the Galatea
  and Safari items. SkyGlass showed those as paper, as an old head or not at all; they now get Hypixel's model and look as they do in
  your inventory (while the pack is loaded - without it they keep the look they had). Also: banners, doors, stairs and a few more
  that had no picture, enchanted books, pets and potions in the tracker's saved lines, and Ghostly Boots (looked up under a wrong id).
- **Gemstones from the sack:** their name comes with a glyph of Hypixel's font in front; with it the profit card and the pickup log
  found neither the picture nor the price and showed a broken name. The glyph is dropped; lines saved that way are repaired.
- **Rare drops fly into your inventory** (*Notifications › Rare drops*, on): every "RARE DROP!" - and the rarer kinds, pets, the
  ghosts' drops - pops up as its item, turns once and flies into the inventory with "+1 Foul Flesh" under it (no background; a rarer
  kind says so in a second line). The drop's chat line is left out. Off, or with Effects: Off, the chat line stays.
- **The Mist: one card.** While the Ghosts card shows, the profit card stays away (they lay on top of each other); the Ghosts card
  has a "Profit" line instead - every drop at its price plus the bags' coins, and per hour.
- **Low health in the Mist** (*Mining › The Mist: ghosts*): "LOW HEALTH" with your percentage stands while you are at 15% or less,
  with one ping when it starts. Only in the Mist.
- **Server restart:** Hypixel's own chat lines ("[Important] This server will restart soon", "You have 60 seconds to warp out!") are
  left out while *Title when the server closes* is on; the SERVER CLOSING title also comes from that line at once.
- **Gemstone slots in the tooltip, short:** one short line per locked slot instead of a line across the whole screen - "Jade slot:
  100k + 20 Fine Jade", "Universal slot: 250k + 20 Fine: Jade Amber Topaz Ruby Amethyst". A gemstone you have enough of is green,
  one you still need is red; "Unlock", "coins", "Gemstone" and "(have 12)" are gone.
- **Charges on the item:** an item whose lore says "Charges: 3/5" shows them as a thin cyan bar at the bottom of its slot - in menus
  and in the hotbar, like the drill's fuel bar (which the hotbar has had since 1.53).
- **Etherwarp only:** the box that showed where Instant Transmission would put you is gone. For the Etherwarp the block you look at
  gets an outline - green when you can warp onto it, red when there is no room - without a fill.
- **Moments and drops without a background:** the dark pill behind the small lines, the stamp, the flying drop's "+1 Plasma", "RARE
  CATCH" and the mining loot list is gone; the words stand free with their shadow.
- **Tooltips, shorter:** the Museum line only says whether the item is donated - green "Museum: donated", red "Museum: not donated" -
  without the category. The estimated value is one line ("Est. value: 584M"); the list of what it is made of comes back with
  *Item Info & Prices › Estimated value: also what it is made of*.
- **Stats Tuning:** every stat in the Stats Tuning menu shows the number of points on it, in the corner of its item (like a stack
  size). A stat without points shows none. Part of *Inventory & Items › Level numbers on items*.
- **Booster Cookie:** the title no longer comes. It is off for everyone and no longer one of the essentials (*Notifications ›
  Reminders › Booster Cookie running out* brings it back). It also came by mistake at every travel to some islands, where another line
  stands in that place of the tab list: now only a real cookie line counts ("not active" or a time).

## 1.56.9 - Lasso: the bar only once

- **Lasso:** while SkyGlass shows the lasso bar (and "REEL") under the crosshair, Hypixel's own bar over the mob is no longer drawn -
  it was there twice. Only that one tag is left out, and only while the HUD is really showing it. Switch: *Foraging & Hunting ›
  Hunting › Hide Hypixel's own lasso bar over the mob* (on).

## 1.56.8 - Clean-up II: settings sorted, cards start off, less work per frame

No new features. The settings are sorted, the cards that came with the data features start off, and seven places that did
unnecessary work in every frame are fixed.

- **Settings sorted:**
  - *Mining* goes by place now: Commissions, Commission card, While you mine (break timer, Titanium, HotM costs, the ESP), Dwarven
    Mines, The Mist, Crystal Hollows, Nucleus and worms, Glacite Tunnels, Glacite Mineshaft, Deep Caverns. The ore & gemstone ESP has
    a page of its own one level down (it was five groups on the Mining page).
  - *Foraging & Hunting*: Trees, Tree titles, Tree gifts in chat. The hunting ESP's mob list is a page of its own ("Which mobs glow").
  - *Inventory & Items*: the twelve "Helpers" are three groups - Keys in menus, Abilities, Menus with extras.
- **Cards start off** (and are switched off once for everyone): the Crystal Nucleus card, the worm / Scatha card, the card of possible
  fossils, the shop's "best offers" card, the Hunting Box card and the Composter card. What they belong to works without them: the
  labels in the Nucleus and `/sg nucleus`, the SCATHA alert and the worm cap title, the framed fossil tile, "coins per Bit" in the
  tooltip. Each card has its own switch if you want it back.
- **Less work per frame:** fairy souls (checking "found" built a position per found soul, per soul, per frame), the Commissions menu
  and Loadouts checks (a text compare per slot or tooltip per frame), the Nucleus labels, Fetchur's and the lift's labels, Superpairs
  (a text search per card per frame), the island graph's name lookup, and the ESP shapes (their points are made once, not every frame;
  when a kind is everywhere, the nearest 3,000 blocks are shown).

## 1.56.7 - Clean-up: moments archived, tab list fix, tree title and hunting ESP your way

A clean-up release: no new features, fewer things on screen.

- **Moments are archived** (*Notifications › Moments*, off): the shows of luck - rare drops, catches, shards, tree gifts, level-ups,
  records, the mining effects - no longer show. One switch brings them back; their own switches are hidden while it is off. What stays:
  titles and short lines you have to act on (boss there, Scatha, Titanium, mineshaft portal, cold, caps, Golden Fish, Hoppity egg, barn
  full, sparkling critter), the answers to your own keys ("Copied", "Fullbright on", route on / off), and a plain title for a very rare
  drop or a rare sea creature.
- **Tab list:** the stray extra column on the right is gone. It came from a fake player entry (an NPC or mob with a player's body, like
  "Ent") that the server lists after SkyBlock's own 80 lines.
- **Tree gift title** (*Foraging & Hunting › Trees*): its own element now. A switch for it, a size slider (50-250 %), and its place in
  the HUD editor ("Tree gift title"). The TIMBER title has its own switch. The card's "Trees felled" also counts with the titles off.
- **Hunting ESP: which mobs** (*Foraging & Hunting*): on Galatea and in Torrhus Canyon only the mobs you switch on glow. A mob joins the
  list when you meet it (by the name on its tag, e.g. "Phanpyre"); "All on", "All off", and a switch for what a newly met mob does. The
  Safari still shows every critter.
- **Heart of the Mountain:** the card beside the menu is gone. The numbers are in the tooltips only: each perk's next 10 levels, to max,
  spent and what your powder buys; the item that shows your powder says what all perks seen still need.
- **Dungeons:** the three solvers of 1.56.5 / 1.56.6 start off (and are switched off once for everyone); no further dungeon features
  for now.
- **Settings search:** the search is a page of its own now - a "Search" title, "12 results for …", and an arrow back to the page you
  were on (Esc works as before).

## 1.56.6 - Spirit Leap overlay

- **Spirit Leap** (*Dungeons › Solvers*, on): in the leap menu (Spirit Leap, Infinileap) every player's head shows their class - a band
  in the class colour (Mage aqua, Archer gold, Berserk red, Healer pink, Tank green) and its letter in the corner - and a dead player's
  head is darkened with a red cross. The classes come from the tab list's party lines.

## 1.56.5 - Dungeon solvers I: terminals, Three Weirdos

You click; SkyGlass only marks what is right (*Dungeons › Solvers*, both on).

- **Terminals (Floor 7 / Master Mode 7):** in the terminal's menu, what is still to click is framed green and the rest is dimmed.
  - "Correct all the panes!": every pane that is not green yet.
  - "Click in order!": the next number is bright, the one after it lighter.
  - "What starts with: 'A'?": every item whose name starts with the letter and that you have not clicked yet.
  - "Select all the RED items!": every item of the colour (glass, wool, dye, terracotta, concrete …) not clicked yet.
- **Three Weirdos:** one of the three says one of the six sentences only the one with the reward says. A pop names him, and his chest
  gets a green frame with his name over it.

## 1.56.4 - Base features I: every fairy soul, /gfs completion, locked items stay yours

The first package from the gap list against SkyHanni and Skyblocker (`docs/GAP-LIST.md`).

- **Fairy souls everywhere:** `/sg souls` now knows every fairy soul of the island - 271 on 16 islands from the NotEnoughUpdates-REPO's
  list (MIT, `fairy_souls.json`, licence next to it) - not only the ones loaded around you. It leads to the nearest one you have not
  found, also far away, and the found ones stay grey.
- **/gfs with Tab:** `/gfs` and `/getfromsacks` suggest the items your sacks hold (their SkyBlock ids, the most first), then the usual
  amounts.
- **Locked items stay yours:** a locked item is not sold to an NPC (shops with "Click items in your inventory to sell"), salvaged or put
  into a trade by a click any more - like it is already not dropped or thrown.

## 1.56.3 - Heart of the Mountain calculator

- **HotM calculator** (*Mining › Heart of the Mountain*, on): in the HotM menu every perk's tooltip shows:
  - what the next 10 levels cost;
  - what is left to its maximum;
  - what it took so far;
  - how many levels your powder still buys ("Your 1,234,567 Mithril: +12 levels").
  Core of the Mountain counts each level in its own powder (Mithril, then Gemstone, then Glacite). A maxed perk shows what it took.
- **Card beside the menu:** your Tokens of the Mountain, your Mithril, Gemstone and Glacite powder, and what all the perks you have seen
  still need to be maxed. The tree is longer than one page, so scroll it once to count all 33 perks.
- **Heart of the Forest:** the same, but only for the two perks whose costs are known (Forest Fisher, Center of the Forest).
- The costs are the NotEnoughUpdates-REPO's formulas (MIT, `hotm_costs.json`, worked out by `tools/neu_hotm.py`, licence next to it).
  For example, Mining Speed 1→2 costs 27 Mithril Powder, and up to 50 it costs 1,758,267 in all.

## 1.56.2 - Routes through the mining islands

The walkable paths of the Deep Caverns, the Dwarven Mines and the Crystal Hollows come from the SkyHanni-REPO's island maps (MIT,
`mining_graphs.json.gz`, licence next to it, built by `tools/shrepo_mines.py`): 412 named places and the ways between them.

- **Deep Caverns:** `/sg deep` leads you all the way down to Rhys (the Dwarven Mines quest) along the passages between the layers,
  about 840 blocks from the warp. `/sg area <layer>` goes to one layer ("/sg area slimehill").
- **Every place by name:** `/sg area <name>` now knows the mining islands' places, NPCs and areas without walking there first. For
  example `/sg area puzzler`, `/sg area fetchur`, `/sg area royal mines`, `/sg area emissary`, `/sg area forge`, and in the Crystal
  Hollows `/sg area worm fishing`. The route runs along the paths: the navigator always gets the next point a little ahead, so long and
  winding ways are there at once, even through parts that are not loaded yet. The commission guide finds its areas the same way.
- **Crystal Nucleus:** over the place of each crystal you found but did not place yet, "Place the Jade Crystal here", and once all are
  found, `/sg nucleus` leads to the Nucleus along the paths.

## 1.56.1 - One fossil tile, Superpairs RNG items, plain loadout tooltips

- **Fossil solver:** only the one best tile is framed - one click at a time, no other tiles tinted or numbered.
- **Superpairs** (*Experimentation Table solver*): of the cards you turned, only the ones the RNG meter can give stay uncovered - enchanted
  books, the Titanic Experience Bottle, Experiment the Fish, the Metaphysical Serum, the Guardian pet, the Nadeshiko Dye and the endcap
  upgrades (Golden Bounty, Severed Hand, Vibrant Coral …). A pair of them you already know is framed green. The cards are only ever
  known once turned (the game sends nothing before), so it remembers for you; you still click yourself. Switch: *Superpairs: only the
  RNG items stay uncovered*.
- **Loadouts menu:** tooltips stay exactly as Hypixel writes them - no estimated value, no prices, nothing added or changed by
  SkyGlass.

## 1.56.0 - Mining II: ESP, break timer, cold, corpses, Crystal Hollows helpers

Everything only shows and marks - you mine, walk and click yourself (no macros).

- **Ore & gemstone ESP** (*Mining › Ore & gemstone ESP*, off until you switch it on): the kinds you pick, through walls, each in its
  colour. A vein is one shape with a soft fill and a border only where it turns a corner. Gemstones of the Crystal Hollows (Ruby, Amber,
  Amethyst, Jade, Sapphire, Topaz, Jasper, Opal) and of the Glacite Tunnels (Onyx, Aquamarine, Citrine, Peridot), Umber, Tungsten,
  Mithril, Titanium, and the ores of the Deep Caverns (Gold, Lapis, Redstone, Emerald, Diamond, Obsidian). Each kind only shows on its
  island, and the tunnel gems only past the Base Camp, whose glass is decoration. A mined block leaves at once; new ones join within a
  second or two. The shapes are worked out on a background thread, and the reach is 16-96 blocks (48 by default).
- **Break timer with ping offset** (*Mining › Break timer*, on): a slim glass bar under the crosshair fills while you mine a block. It
  turns green with "NEXT" once the block is as good as broken: its time minus your ping, because the server breaks it that much before
  you see it. The time is measured, not looked up: every kind of block you break is timed, so Mining Speed, its boost and the buffs of
  the day are already in it. Optional extra lead (0-150 ms) and a soft tick. The bar can be moved in the HUD editor.
- **Cold** (*Mining › Glacite Tunnels and Mineshaft*, on): the board's cold row says how long until -100 at the speed it falls right
  now ("-45 · 2:10"). Titles come at -50, -75 and -90, and frost creeps in from the edges of the screen from -40 on (stronger the colder;
  with Effects off only the titles).
- **Frozen corpses:** over each corpse not looted yet, its kind and the key it needs. The key line is green with how many keys you have
  (inventory, sacks, storage) and red when you have none. A Lapis corpse needs no key.
- **Crystal Nucleus** (*Mining › Crystal Hollows*, on): a card with the five crystals - placed, found (go and place it) or missing.
  For a missing one it says where it comes from, how far that structure is once SkyGlass has seen it in this lobby, and what it asks
  for: Sapphire shows how many of Professor Robot's six parts you carry, Amethyst whether you have a Jungle Key. `/sg nucleus` shows the
  way to the next crystal, or to the Nucleus once all are found. Finished runs are counted with their time. Needs the tab list's
  "Crystals" widget.
- **Scatha farming:** when a worm comes ("You hear the sound of something approaching..."), a pop says which one it is (SCATHA big and
  pink, a Stoneworm small - Hypixel renamed the Worm in August 2026). A card counts worms and Scathas of the session, the Worm Membranes
  they give (1 and 4), the time since the last Scatha, a bar until the next spawn can come (30 s), and the Scatha pets that dropped.
- **Worm membrane fishing:** the Flaming, Water and Poisoned Water Worms alive within 30 blocks on the card, with a title when you reach
  your number. The default is 10, your own sea creature cap, so you know when to kill them all at once.
- **Titanium:** a short pop when Titanium turns up right next to you.
- **Fetchur** (*Mining › Dwarven Mines and Deep Caverns*, on): his riddle of the day in plain words as a title ("20 Yellow Stained
  Glass", with how many you have), and over his head while you are near.
- **Puzzler:** his arrows turned into the block to mine (start on the glowstone he stands on, one block per arrow), boxed until he says
  it is solved.
- **Deep Caverns:** the Lift Operator of the layer you are on, labelled through walls with the next layer down; `/sg lift` shows the
  way.
- **Commissions menu:** finished commissions get a green frame - claim them.
- **Heart of the Mountain / Forest:** every perk shows its level as a number on its item.

## 1.55.5 - Fossil Excavator solver

- **Fossil solver** (*Mining › Fossil Excavator*, on): in the Fossil Excavator's 9 x 6 grid, the dirt tile most likely to hide a piece
  of the fossil gets a green frame, and the next best ones a lighter tint with their chance in %. You click yourself, one tile per
  click as always. Beside the menu a card shows the best chance and which fossils are still possible.
- How it works: the six fossils the excavator still gives have fixed shapes (Tusk 8 tiles, Webbed 10, Clubbed 11, Spine 12,
  Footprint 13, Ugly 16; Claw and Helix only come from the Crystal Nucleus since May 2026). They can lie turned anywhere, and the Tusk
  mirrored as well. Every placement that fits what you dug up so far counts. Once a piece is found, "Fossil Excavation Progress: N%"
  tells the fossil's size and so its kind. In a test over all 232 possible placements the solver needed 13.8 clicks on average and 19
  at most (Ugly), so a chisel with 19-20 charges always finds the fossil. If nothing can fit any more, the card says the rest is only
  treasure.
- **Wiki key (F4):** Hypixel closed its official wiki in July 2026; the key now opens the community wiki
  (hypixelskyblock.minecraft.wiki).

## 1.55.4 - Commission guide: stay in the area, then a new one; much faster paths

- **Areas instead of veins:** where the path led you, the guide now lets you mine in peace, however few blocks the vein has left. The
  old "fewer than 10 left - on to the next vein" is gone. Only when fewer than 15 blocks of the material (panes count, and the ones
  inside a vein too) are left within 48 blocks of you, the path leads to a **new area** in the Glacite Tunnels. That is the nearest
  place more than 48 blocks away with at least 15 of them around, never another vein of the same area. The rest of the area stays
  outlined (darker, up to 48 blocks), so you see where to go on. If no other area with the material is loaded, the guide waits and
  looks again as you walk.
- **Faster paths:** the path finder reads each block from the world only once per search; before, it looked up the same blocks many
  times over. A gemstone over your head now counts as reachable (mining reach, 4.5 blocks), so the search no longer runs for seconds
  trying to stand next to it. It also looks at fewer spots (a little greedier), and while no path is shown yet it gets a bit more time
  per tick. When the target only moves a few blocks, the old path stays until the new one is there.

## 1.55.3 - Gemstone slot costs, Kuudra prestige, copy a chat line

- **Locked gemstone slots** (*Item Info & Prices*, on): from Hypixel's own item list, an item's tooltip says what each slot that is
  still locked costs to unlock ("Unlock Amber slot: 50k coins + 1 Flawless Amber Gemstone (have 3)"). The item's own data tells
  which slots are open already, and "have" counts what SkyGlass saw in your sacks, storage and inventory (Ironman-friendly).
- **Kuudra prestige:** a Kuudra armor piece's tooltip says what its next prestige costs ("Prestige to Hot Crimson Chestplate: …").
- **Copy a chat line** (*Chat*, on with the glass chat): Ctrl+click a line of the open chat and its whole message goes to the
  clipboard, without colours. A small "Copied" confirms it.
- **Fix - tooltips on top:** the quick buttons above the inventory and the cards beside menus (shop value, accessories, recipe
  panel, sacks, composter …) were drawn over an item's tooltip. They now sit under it: Minecraft draws the tooltip in a layer of
  its own, and SkyGlass now draws right before that layer instead of after it.

## 1.55.2 - Protected trees, Hideonleaf route, every honeyhive, composter, exact Fame Ranks

The places come from the SkyHanni-REPO's island maps (MIT, `foraging_spots.json`, `fame_ranks.json`, `composter.json`; the licence
ships next to them, `tools/shrepo_spots.py` builds them).

- **Protected trees** (*Foraging › Galatea*, on): the 10 trees of the Tree Protection Order on Galatea and in Torrhus Canyon get a red
  label. Cutting one costs a 1,000-coin fine (coat it with a Pot of Honeycomb instead - a critter comes an hour later). Hit a log next to
  one and a title says so. The hit itself still goes through - nothing is blocked.
- **Hideonleaf / Hideonsun route:** `/sg hideonleaf` (also `/sg hideonsun`, a key under *Keys* or the button under *Foraging ›
  Hunting*) walks you from one hiding spot to the nearest next one - 51 on Galatea, 28 in Torrhus Canyon. A spot you came within 5
  blocks of counts as checked, and the ones still to check show as dots. When all are done, a title tells you and the round starts
  over. The critter itself is shown by the Mob ESP. The route ends when you run it again, stop the path or leave the island.
- **Every honeyhive:** in Torrhus Canyon all 8 hives are known now. The ones you have not looted show a label through walls, and
  `/sg hives` leads you to the nearest you can loot - before, it only knew hives you had looted once.
- **Composter** (*Farming › Composter*, on): beside the Garden's Composter, what to feed it. With market prices it shows the cheapest
  organic matter and fuel per 1,000 (Bazaar instant buy, enchanted forms included). On Ironman it shows what your sacks, storage and
  inventory hold, with how much organic matter and fuel that gives, the most first.
- **Fame Ranks:** the Booster-Cookie line in the Bits shop now knows every Fame Rank, up to Paragon (×2.4). Before, the table stopped
  at Councilor.

## 1.55.1 - Tuning points, star costs, salvage, Hunting Box value, cookies of bits

- **Tuning:** the board's *Tuning* rows now say how many points sit on each stat ("Strength +34 · 34 pts" - from the Stats Tuning
  page when you opened it, else worked out from the bonus), and how many points are still free. The Accessory panel shows the tuning
  points your Accessory Power gives (one per 10 AP) and the AP to the next one. The board says "AP" now (Hypixel renamed Magical Power
  to Accessory Power in July).
- **Stars and salvage** (*Item Info & Prices*, on): from Hypixel's own item list, a dungeon item's tooltip says what the next star costs,
  what all stars still cost ("To 5 stars: 1,200 Wither Essence") and what salvaging it gives.
- **Hunting Box** (*Foraging › Shards*, on): beside it, what your shards on the page are worth at the Bazaar (the most valuable first)
  and how many each needs to level its attribute up, with their cost. On Ironman the counts only.
- **Bits shop:** an item's tooltip also says how many Booster Cookies of bits it costs - a cookie gives 4,800 bits times your Fame Rank's
  multiplier (read from the Community Shop) - even when no price is known.

## 1.55.0 - Shop value: coins per Bit, Copper, Mote; clean enchantment lists

- **Shops** (*Inventory & Items › In every menu*, on): in every menu that sells for Bits, Copper, Motes, North Stars, Pelts, Gems or an
  Essence, an item's tooltip says how many coins one of that currency turns into ("≈ 1,234 coins per Bit") - what the item sells for
  (Bazaar or lowest BIN; on an Ironman profile the NPC price) divided by its cost. Beside the menu a card lists the best ones first.
  Only shown - nothing is bought.
- **Enchantment descriptions** (*Hide enchantment descriptions*): under each enchantment everything up to the next one goes now, whatever
  its colour - "+12 Foraging Fortune.", a stacking enchantment's "1M logs to tier up!", "Woodland mobs by 30%." stayed before. The
  progress SkyGlass adds at the bottom of the tooltip ("Absorb VI: 675,583 / 1,500,000 logs to VII") stays.

## 1.54.7 - Foraging in order: tree gifts in one line, lottery, beacon, ready hives

- **Settings in order:** *Foraging & Hunting* now has its groups *Trees*, *Galatea*, *Hunting*, *Shards* and *Critter Safari* - every
  switch where you look for it.
- **Tree gift in one chat line:** "Tree gift · 33.2% of the Fig Tree · +12 rewards · Bonus: …" instead of Hypixel's block of lines;
  hover it and the whole message shows.
- **Foraging card:** the tree gifts of this session (how many, the rewards, per hour) and the Heart of the Forest's lottery buff of
  the SkyBlock day ("+50 Fig Fortune").
- **Honeyhives:** a title when one you looted is full again, and `/sg hives` shows the way to the nearest ready one.
- **Beacons:** a title when the Moonglade (or Torrhus) beacon has no stacks left - time to tune it again.
- The "wrong order halves the logs" of Helix trees is Hypixel's own rule (the Sweep Details show it as a penalty): SkyGlass only shows
  which blocks come first - nothing is doubled.

## 1.54.6 - Galatea: every critter glows, weather, honeyhives, Helix order, huntraps

All of it only shows - you play.

- **Critter ESP on Galatea and in the Torrhus Canyon:** like in the Safari, every mob that is no player or NPC glows (critters show no
  HP any more, so the ones without a level tag were missed): Hideonleaf / Hideonsun gold, Blue Jays blue, Birries cyan, the phantoms
  from tree gifts purple, bats red, the rest green - or their name tag's colour.
- **Moonfall and Thunderstorm:** Moonglade's weather comes every hour from :35 to :55 UTC (+10 Foraging Fortune), every third one is
  a Thunderstorm (+25 Foraging Fortune, +10% Whispers). The Foraging card says it 15 minutes before and while it lasts, and a title
  comes when it starts.
- **Honeyhives:** a hive you looted shows over it, through walls, how long it still takes (an hour) - green "Honeyhive ready" when it
  is full again (a Queen Bee refills it at once). Remembered between starts; the card counts the ready ones.
- **Helix trees:** cut the beige blocks first (Stripped Birch Wood), then the red ones (Stripped Mangrove Wood) - the wrong order gives
  half the logs. Near a Helix tree the blocks to cut now get a box: green while beige ones are left, then orange.
- **Ruby Veilshroom:** one you picked counts down where it stood until it grows back (about 55 seconds).
- **Huntraps:** a title when one of your traps caught something (the tab list's "Full Traps"); the card lists the full ones.
- **Starlyn contests:** the bracket you reached in Agatha's or Miria's contest as a moment, your points as a pop.
- **Safari:** a caught critter also counts when Hypixel only says "You sent a … Shard to your Hunting Box."
- Each one has a switch under *Foraging*. The times and orders are the wiki's, the game's lines from the SkyHanni-REPO (MIT).

## 1.54.5 - Foraging: trees being cut through walls, fallen mobs glow

- **Trees being cut** (*Foraging*, on): the progress tag of every tree being cut within 96 blocks ("Fig 45%") shows through walls and
  from afar - green while it is fresh (a big share of the tree gift is still there), yellow halfway, orange when it is nearly felled.
  The tree right next to you keeps its own tag.
- **A mob that fell from a tree glows** purple for a minute (or until it is gone) - found by the name in Hypixel's line, so it is the
  right one even when several look like a phantom.
- The highlighted honeyhives, lushlilacs, sea lumies and veilshrooms are looked for twice as far (48 blocks) and drawn as thick as
  the other ESP (*ESP line width*).

## 1.54.4 - Foraging: plain trees, REEL at the top, real mob names, fullbright

- **Plain tree breaking** (*Foraging*, on): Hypixel's animation of a log you break is left out - a log that turns (only its axis
  changes), a turning copy of it near the log you hit, a falling log. The log simply breaks.
- **Lasso:** when it is time to reel in, "REEL" also shows big in a glass capsule at the top of the screen (besides the one under the
  crosshair and the sound).
- **A mob falling from a tree:** the stamp says the mob Hypixel names in its line ("A … fell from the Tree!") instead of always
  "PHANTOM" - several mobs look like a phantom.
- **Fullbright** (*General › See more*, and a key under *Keys*): night, caves and the Safari's dark corners are bright - only on your
  screen, nothing is sent.
- **Wallet on the board:** the dimmed "last seen" values are only kept for the purse and the bits. The currencies of one place or
  activity (Kuudra's tokens, motes, copper, whispers …) only show where the board shows them.

## 1.54.3 - The Safari guide: you play, SkyGlass keeps count and shows the way

- **Safari card** (HUD, movable in the HUD editor): your capsules big, the minutes left (the Safari closes after about an hour),
  how many you caught and how many of the 37 kinds, a bar per biome (Cavern, Forest, Haunted, Icy) - and what the big ones still
  need: Wumpa (the Icy kinds left), Doomspiral (Soothing Incense x/4), Gemzie (gems x/3), Gimmiegold (a Shining Coin into the
  basement water), Scrappy (food x/3), the Birdfeeder (your Yogi Berries, Wriggleworms, Bags of Seeds). A new kind pops up as you
  catch it; at the end a short recap.
- **Safari guide:** the path line to the nearest critter of a kind you do not have yet - in the biome you are in first, so you
  finish an area before the next - then the full beehives (Honeybug), the floor drops (Gemzie, Doomspiral, Gimmiegold) and the
  Birdfeeder when you carry bird food. A key under *Keys* switches it off and on.
- **Aim point:** while you hold a capsule, the critter nearest to where you look gets a dot - aim there and the capsule meets it
  although it walks on; green once the arc hits ("throw!"). Over it its name, rarity, catch chance and the try that catches it for
  sure (Common 100 %, Uncommon 75 % / 2nd try, Rare 50 % / 3rd, Epic 25 % / 5th, Legendary 5 % / 20th).
- **Titles:** a big critter showing up (Macaw, Doomspiral, Wumpa, Gemzie, Gimmiegold), the Wumpa coming (every Icy kind caught),
  10 and 5 minutes left, and "Out of capsules" with your key for `/warp torrhus` (set it under *Keys*).
- **Thicker ESP** (*ESP line width*, 6 by default): every critter gets a thick box besides its glow; beehives, floor drops, bells and
  campfires are drawn thick too. The capsule arc is 7 wide now (if you had left it at 5).
- **Beehives:** only the ones with honey, and one you punched or clicked has no box any more.
- **Floor drops:** the three strings on a head or block are one box now, on the head or block, with a beam to see it from afar;
  strings shown as entities count too.
- Nothing here plays for you: no walking, no aiming, no throwing.

## 1.54.2 - Critter Safari: every place through walls

- **Safari places through walls** (*Foraging › Hunting › Safari places through walls*):
  - **Full beehives** in gold with "Full beehive" - punching or clicking one spawns a Honeybug (3-6 per Safari); the other hives get a
    faint frame.
  - **Floor drops** in pink - the quest items lie on String: the Orange, Purple and Lime Gem for the Gemzie pedestals, Soothing
    Incense for the Doomspiral, Shining Coins.
  - **Bells** in blue - seven are hidden.
  - **Campfires** in orange - only while the board shows Cold (the Icy biome).
  - **The Birdfeeder** - a beam at -1, 90, 44.

  A box goes away the moment its block does (picked up, broken, emptied); names only show within 40 blocks.
- **Critter ESP:** blocks that are entities (a critter posing as a block, like the Duplico) glow gold too.
- **SPARKLING:** a sparkling critter (1 in 4,096) coming into view gets a short moment, catching one the big one - as your Effects
  level allows.
- **`/sg dump nearby`** writes every entity within 24 blocks (kind, name with its colours, equipment, displays, riders) and the rare
  blocks within 12 to `config/skyglass/dumps` - run it next to a Rockmite mound, a breakable wall or a gem pedestal to see what the
  place is built of, so they can get their ESP too.

## 1.54.1 - Critter Safari: an ESP that works again, a clear capsule line

- **Critter ESP works again.** Since July, critters show no HP any more, and SkyGlass found them by the "❤" in their name tag - so
  most of them stopped glowing. Now every mob in the Critter Safari that is not a player, an NPC or an armour stand glows: in the
  colour of its name tag (its rarity) where the tag has one, SPARKLING critters pink, hiding ones (shulkers) gold, birds blue, bats
  red, the rest green - within the ESP range. In the Torrhus Canyon the hunting mobs glow as before.
- **No flickering:** critters are looked for every quarter second, a critter keeps its glow for a second after one look missed it,
  and a short gap in the scoreboard no longer switches everything off.
- **Critter Capsule line** (*Foraging › Hunting*): thicker (*Line width*, 5 by default, 2-12) with a dark rim, cyan so it reads on
  snow and in caves, green when the capsule will hit. It is drawn with this frame's camera, so it no longer lags behind or shakes
  while you turn, and it starts a little in front of you instead of covering the crosshair. A critter at the edge of the arc no
  longer makes the green blink, and for a moving critter the arc checks where it will be when the capsule arrives.

## 1.54.0 - Accessory Power and pet XP

- **Accessory Power beside the Accessory Bag** (Hypixel's new name for Magical Power). Open each page of your bag once - SkyGlass
  remembers them - and a panel as big as the menu stands left of it:
  - your **Accessory Power** big, how many accessories you have and how many do not count (only the best of a family counts, the
    Hegemony Artifact counts twice),
  - **Missing:** every accessory family you have nothing of, the most power first - its first tier, how you get it (crafting table,
    forge, NPC shop) and how far the family goes ("up to +16"),
  - **Upgrades:** the next tier of an accessory you have that adds power ("from Speed Talisman · Crafting table"),
  - **Recomb:** what a Recombobulator would add to each one, and to all of them.

  A row with a "›" has a recipe: a click shows it right of the menu, with how many of each ingredient you have. Pages of the bag you
  have not opened yet are named in orange. Ironman-friendly: nothing is priced or bought.
- **Pet XP in tooltips:** a pet's total XP against what its last level needs (100; 200 for the Golden, Jade and Rose Dragon) -
  "Pet XP: 8,177,730 / 25,353,230" and "32.3% of Lvl 100 · 17,175,500 to go"; at its last level, the XP past it. Also for pets in
  menus that come without their data (from the level and the progress line).
- Both under *Inventory & Items › Accessories and pets*.
- Data: the accessory table (rarity, families, tiers) and the pet levelling are the NotEnoughUpdates-REPO's (MIT, licence included,
  built by `tools/neu_accessories.py`). Hypixel's item list, when SkyGlass loads it for prices, adds newer accessories and leaves out
  removed ones.

## 1.53.0 - every extra: item list, menu search, aliases, minions and more

- **Item list** (`/sg items`, *Inventory & Items › Item List*, or a key under *Keys*): every SkyBlock item (about 9,000), searchable -
  type a few letters, up / down or a click choose one, and its recipe shows on the right with how many you have and what it is used
  in. `/sg items aspect` opens it searching.
- **Search in every menu:** **Ctrl+F** opens a small search field under the menu; items that do not match dim, the ones you look for
  stand out. Esc clears it, a second Esc closes it.
- **Mouse wheel turns pages** in menus with *Next Page* / *Previous Page* (bestiary, collections, auction house …) - one notch, one
  page, never faster than every 0.3 s.
- **Drill fuel** as a thin bar on the item (hotbar and menus), green → yellow → red.
- **Anvil:** in SkyBlock's anvil, enchanted books in your inventory that combine (same enchantment, same level) get a green frame.
- **Minions:** beside a minion's menu, its next tier and what the upgrade needs - with how many you have (green when enough) and
  "You can upgrade it now".
- **Bazaar and auctions:** a short title when a buy order or sell offer fills, or an auction of yours sells.
- **Your own short commands:** `/sg alias d warp dungeon_hub` - then `/d` sends `/warp dungeon_hub` (words after it are kept).
  `/sg alias` lists them, `/sg unalias d` removes one.
- **Your own command keys:** `/sg bind j warp hub` - the J key sends `/warp hub` when no menu is open. `/sg binds` lists every
  command key, `/sg unbind warp hub` removes one.
- **Cleaner screen** (*General*): two more - hide other players (NPCs stay) and hide experience orbs.
- The recipe view beside menus and in the item list is one piece now (`inventory/RecipeView`).

## 1.52.0 - the base features: recipes, shortcuts, reminders, a cleaner screen

Built after a fresh look at the base features players use most in the other SkyBlock mods (their feature lists only; own code):

- **Recipes beside any menu.** Hover an item and press **R**: a panel as big as the menu shows how it is made (forge with its time,
  crafting table, or bought from an NPC), what it needs and **how many of each you already have** (sacks, inventory, storage - green
  when it is enough, and "You can make N now"). **U** shows everything the item is used in. Click an ingredient or a use to go there,
  "‹" goes back, Esc closes the panel (a second Esc the menu). About 3,000 recipes from the NotEnoughUpdates-REPO (MIT).
- **Shortcuts above the inventory.** A small dock over your inventory and SkyBlock's menus: Storage, Wardrobe, Equipment, Pets,
  Skills, Crafting, Calendar, Heart of the Mountain. One click sends the command (with the usual pause between commands); the menu
  that is open is marked. Not over SkyGlass's own overlays.
- **Wiki key.** **F4** over an item opens its page on the official Hypixel SkyBlock wiki - by the item's own name, without reforge
  and stars.
- **Ability ready.** When an ability cooldown of ten seconds or more runs out, the item pops up with "ready" and a soft chime.
- **Event reminders** (Events, comes with the Events switch). A title a minute before an event starts; which events is chosen under
  *Events › Which Events* - Jacob's contest and the Dark Auction start off (they come every hour), the yearly events on.
- **`/sg remind 20m Compost`.** After the time, a title with your words and a chime (90s, 20m, 1h, 1h30m; up to a day).
  `/sg remind` alone lists what is waiting.
- **Cleaner screen** (*General*): hide the fire in front of you (on), hide dying mobs at once, hide block break particles - less to
  draw, more frames.
- *Keys*: the wiki, recipe and uses keys can be changed there (F4, R, U). R in a menu shows a recipe; in the world it still opens
  /stats.

## 1.51.0 - Cupertino, a calm theme like a system app

- **New theme: Cupertino** (*Appearance › Theme*). It looks like a system app in dark mode:
  - neutral dark material with a fine hairline edge and a wide, quiet shadow
  - a little rounder corners
  - colour only in titles and symbols, never on a whole card; the scoreboard modules lose their coloured backgrounds and title pills
  - tooltips plain dark with a hairline in the rarity colour; cards in menus neutral, the chosen one with an accent edge
- It is used everywhere the themes reach: HUD cards, scoreboard, tab list, menus and overlays, the sacks panel, tooltips and the
  settings window. Glassy stays the default; SkySupra stays too.

## 1.50.0 - your sacks at a glance

- **A new sacks panel beside every sack menu**, exactly as big as the menu and level with it:
  - the total value of your sacks big at the top, and how many kinds and items that is
  - **This sack / All**: while one sack is open, the panel shows that sack first; *All* lists everything in every sack
  - a **search field** - click it and type ("diamond", "gem") - the list follows as you type
  - every item in a list you **scroll with the mouse wheel**: its picture, its name, how many you have, what they are worth
  - the price at the top right (*NPC* or *Bazaar*) switches with a click
- While you type in the search, the keys stay in the panel: E or a number key do not close the menu or move an item. Esc or Enter
  leaves the search. Clicks on the panel never reach the menu behind it, so an item on your cursor is not dropped.
- When the window is too narrow for the panel, the small sacks card from before is shown instead.
- The demo menus (`/skyglass demo sack`) have a Mining Sack to try it.

## 1.49.0 - one look for every HUD card

- **Every info card on the HUD now has the same design**, built like a widget: its symbol and name in its colour at the top, the
  number that matters most large underneath, then calm rows - a small item picture, the name, the value on the right and a grey
  extra beside it - thin bars where something fills up, and grey notes at the foot. No more mixed text sizes, shadows and pills.
- In the new look:
  - **Ghosts** (kills per hour big, Sorrow and Plasma, a bar from the last Sorrow towards your usual distance)
  - **Sacks** (total value big)
  - **Profit** (the session's profit big, per hour and time under it)
  - **Today**
  - **The End** (zealots big, a bar towards the 1-in-420 special)
  - **Slayer session** (the quest as a bar)
  - **Farming** (crops per hour big, blocks per second as a bar in green, yellow or red)
  - **Foraging** (the tree as a bar)
  - **Diana** (burrows big), **Shards**, **Hoppity's Hunt**
- The **Commissions** card has the same header now (pickaxe, title in mint, count); the **power orb** is a small capsule like a live
  activity; the **pickup log** uses the system colours.
- Grey notes at the foot of a card break only between their parts, never in the middle of one.
- The **ghost card** leaves a minute after you leave the Mist (it was ten).
- Still in their own look for now: the Crystal Hollows map, the health / mana bars, the boss bars, the slayer boss bar, the sea
  creature dashboard and the trophy collection.

## 1.48.0 - simple from the start: only what you need, where you need it

- **What do you play?** The first time you open `/sg`, a sheet asks which islands and skills you play - Mining, Combat & Slayer,
  Fishing, Farming, Foraging & Hunting, Dungeons, The End, Events - as tiles you tap. Each one you pick turns on what helps there.
  Below them: **Ironman profile** (NPC prices only, no Bazaar or auctions). It comes back any time with *General › What do you play?*
  On your first SkyBlock join, a title reminds you once.
- **Only what you need is on.** Fresh settings - and this update, once - turn on only what SkyBlock players need everywhere: the
  glass look (inventory, tooltips, hotbar, bars, boss bars, scoreboard, tab list, chat with compacting and tab suggestions), item
  lock, prices, rarity backgrounds, level numbers, ability cooldowns, calendar times, the storage / wardrobe / equipment / loadout
  overlays, the search overlay, the museum and reforge helpers in their menus, sack value beside a sack, path line, [Go] waypoints,
  teleport preview, the item pickup log, the server / kick / Booster Cookie titles and the big moments. Everything else starts off.
  What players need was researched from forum threads, guides and the feature pages of the other SkyBlock mods (summary in
  `docs/REDESIGN.md`).
- **Your old settings are safe:** they are kept in `config/skyglass/config-before-1.48.json`, and *General › Bring Back My Old
  Features* turns every feature back to how it was (your look and layout are not touched by any of this).
- **One switch per island or skill.** Mining, Combat & Slayer, Fishing, Farming, Foraging & Hunting, Dungeons, The End and Events
  each have a main switch at the top of their page. Off turns all its features off and hides the rest of the page; on brings them
  back exactly as you left them (the first time: the recommended ones). The sidebar shows *Off* beside every area that is off.
- **Cards only where they belong.** The sack value card shows at home, in the Hub and for two minutes after something went into your
  sacks (and not at all before a sack was read); the Diana card only in the Hub; the Hoppity card only while you find eggs (ten
  minutes after an egg message), not on every island all season; the *Today* card at home, in the Hub and on the mining islands; the
  inventory panel only on SkyBlock. The other cards already showed only in their place.
- **Two themes:** Glassy and SkySupra. Solid, Classic, Minimal, Bare and Block are gone; a config that used one opens in Glassy.
- Moved: *Ability cooldowns on items* and *Calendar times in your clock time* are in *Inventory & Items › Helpers* now, because they
  count everywhere.

## 1.47.0 - the redesign begins: new Settings

SkyGlass is being rebuilt from front to back: **simple on the outside, rich on the inside** - one design system for everything, calm motion, good defaults, every feature kept. The plan up to 2.0 is in `docs/REDESIGN.md`; this is its first step.

- **New Settings** (`/sg`), built like a modern system settings app:
  - A **sidebar** with search at the top, a SkyGlass card (version, about) and the pages under small headings - *General, Appearance, Notifications · Screen: HUD & Widgets, Scoreboard, Tab List, Chat · Items: Inventory & Items, Storage & Sets · Play: Navigation, Trackers & Planner, Keys · Islands & Skills: Mining, Combat & Slayer, Fishing, Farming, Foraging & Hunting, Dungeons, The End, Events · About*. Every page has its own symbol on a coloured tile.
  - Each page opens with a **large title** and one sentence; the settings sit in rounded **groups** with a short explanation under them. When you scroll, the title moves into the bar at the top.
  - **Real controls** instead of - / +: switches, segments for two or three choices (*Effects: Off · Minimal · Full*), pop-up menus with a tick (*Theme*, *Position*), sliders for values (*ESP range*, *Glass density*, *Scale*), steppers for counts, colour dots for the accent and the tint, key fields for the keys.
  - **Simple first:** a main switch comes first, and what belongs to it only shows while it is on (the scoreboard's options appear when the glass scoreboard is on). Long lists moved one level deeper: *Scoreboard › Lines*, *Chat › Hidden Messages*, *Inventory › Item Info & Prices*, *Mining › Effects & Moments*.
  - **Search everything:** just type. Results show where each setting lives ("Mining › Ghosts (the Mist)") and can be changed right there.
  - *Appearance* shows a **live preview** (a HUD card and a scoreboard card in your theme and accent). *Reset All Settings* now asks first.
  - Keys: typing searches, Esc closes a menu / clears the search / goes back / closes, ↑ ↓ change the page, ← → move the slider, stepper or segments under the mouse.
  - Works in every theme (SkySupra gets its gold frame, Block stays square). Smooth spring motion with *Effects: Minimal*; with *Off* everything appears at once.
  - The *HUD Layout* editor is on *HUD & Widgets*, the dashboard on *Trackers & Planner* (and *Mining › Forge Planner*).
- **Faster settings:** the old screen rebuilt all ~300 settings every frame; the new one builds its catalog once and lays a page out only when something changes.

## 1.46.0

- **Three themes with their own shapes** (*Look > Theme*) - not just other corners or another density:
  - **SkySupra** - in the spirit of the SkySupra mod: a deep navy body with an icy gleam, a gold frame with small diamonds in the corners. Scoreboard cards, the commissions card and the tab list columns get a gem in their own colour in the corner and their title in a gold-framed badge; item tooltips a gold frame with a star on top and the rarity as the inner edge.
  - **Bare** - no backgrounds at all: the text with a shadow straight on the game, a thin line in the card's colour on the left, the titles underlined. The information without boxes.
  - **Block** - flat, square, opaque blocks with a thick stripe in the card's colour on the left and the title on a solid tab.
  - HUD cards, scoreboard, tab list, commissions, menus and tooltips follow them like the other themes.
- **Ghost grinding in the Mist** (*Mining > Ghosts (the Mist)*):
  - **Drops fly into your inventory:** a Sorrow, Plasma, Volta or Ghostly Boots pops up in the middle of the screen, turns once around itself while "+1 Sorrow" appears under it, and swings in an arc into the inventory panel (or the hotbar). A Sorrow says after how many kills it came ("after 310 kills - fastest ever!"), the other drops how many an hour you get; a Bag of Cash flies in as "+1,000,000 coins". *Effects: Full* adds a glow, sparkles on the way and a ring where it lands; *Effects: Off* shows nothing. These drops skip the usual rare drop moment, so nothing shows twice.
  - **Ghost card** (in the Mist and for ten minutes after it; movable in the HUD editor): kills, Sorrow, Plasma and the other drops, each with **per hour** (after a minute of grinding; the clock only runs while you kill, two quiet minutes pause it), Bag of Cash with its coins, **kills since the last Sorrow** with your average, the average Magic Find, the best kill combo and your fastest Sorrow.
  - **Ghost outlines:** the invisible ghosts are outlined through walls within the ESP range, only in the Mist, gone at once with the ghost.
  - **Small moments:** every 1,000 kills a short pop; leaving the Mist a short look back at the session (kills, drops, coins).
  - Kills come from the tab list's bestiary line ("Ghost 17: 2,345/3,000"), without that widget from the combat XP in the action bar. Session and all-time numbers are kept in `config/skyglass/ghosts.json`; `/sg ghosts reset` starts a new session (the all-time numbers stay). Chat formats from the SkyHanni-REPO (MIT, licence included).

## 1.45.0

- **Themes** (*Look > Theme*, the first row): everything SkyGlass draws - HUD cards, scoreboard, tab list, chat, inventory, menus, Minecraft's own buttons, toasts, tooltips, the dashboard - follows one theme:
  - **Glassy** - the SkyGlass look: frosted, see-through, rounded, soft shadows and a sheen (default; *Glass density* sets how see-through).
  - **Solid** - dark and opaque, rounded, a crisp edge, no sheen, a lighter shadow.
  - **Classic** - Minecraft's own: square corners, the dark tooltip colour with its purple frame, no shadows.
  - **Minimal** - only a light dark wash: small corners, no edges, no shadows.
  Solid, Classic and Minimal draw no soft shadows and no sheen, so they cost even less than Glassy.
- **Item tooltips in the theme** (*Inventory > Item tooltips in the theme*, on by default): with Glassy a rounded frosted-glass tooltip in your tint - a sheen on top, a soft shadow, the item's rarity as its edge and washed in at the top - dense enough that the lore reads on anything (it was nearly black before). Solid: rounded and opaque; Classic: Minecraft's tooltip with the frame in the rarity colour; Minimal: a dark wash with a thin rarity line. Off: Minecraft's own tooltips.
- **Every item of SkyBlock** in the planner: the item table now holds all 8,999 items of the NotEnoughUpdates-REPO (MIT, licence included) with their names, and 3,038 recipes - 124 forge, 2,496 crafting table and 418 **NPC shop** ones (for what can only be bought: "buy" in the tree, coins and items as its cost). The forge planner (and the Ironman goals) work out any of them: weapons, armor, accessories, pets (named "Ammonite Pet (Legendary)" and so on), minion parts. The list loads its pictures only when a line is shown. `tools/neu_items.py` builds the table from the repository's zip.
- **"Have" counted up:** what you have in compacted form counts for the raw material too - 70 Rough Ruby and 3 Fine Ruby show as **19,270 Rough Ruby**, 128 Enchanted Diamonds in your sacks as 20,480 Diamonds. "Needed" is what it takes with nothing in hand; "missing" what is left.
- **Profit tracker in the mines:** an item counts as a mining gain when it belongs to the forge's recipes down to their raw materials (Divan Fragments, Corleonite, Divan's Alloy, Glacite Jewels, ...), not only when its name sounds like mining.

## 1.44.0

- **Ironman planner and todos on the dashboard** (`/sg dashboard`: tabs *Forge planner*, *Ironman*, *Todos*).
  - **"Have" counts itself now:** the sacks (as read when a sack was opened, kept up to date by the "[Sacks]" messages), your inventory (armor included) and the storage pages SkyGlass has seen (Ender Chest, backpacks) - never the Bazaar. What you type into "have" is now what SkyGlass cannot see (minions, island chests) and comes on top. *Mining > Forge planner > Count what SkyGlass sees* switches the counting off.
  - **Ironman tab:** your goals on the left - the forge planner's goal (*+ Forge planner's goal*, or *+ Ironman goal* in the forge planner) or the whole **maxed mining gear** in one click (Divan's Drill with Amber-Polished Drill Engine, Perfectly-Cut Fuel Tank and Divan's Powder Coating, Gemstone Gauntlet, Divan's armor and pendant, Titanium Relic); right click removes one. *All goals* is one plan in which the goals share what you have (the first one takes first) and your forge slots; a single goal is shown on its own, with its amount. On top: HotM and its progress, the powders, today's commissions and the forge slots (ready / running / free, when the next one is done). Views: *Missing* (every missing material, with how long it takes at your rate once the profit tracker has seen you collect it), *Steps* and *Forge* (every slot with what is in it and the time left).
  - **Forge slots** come from the tab list's *Forges* widget; SkyGlass remembers when each one is done, so "ready to claim" is known on other islands too.
  - **Todos tab:** automatic ones (commissions today x/4, claim from the forge, forge or craft what is ready - free slots counted -, collect the most needed materials) and your own: type and press Enter, *Important* / *Normal* / *Some time*, *Daily* ones untick when the day starts (the hour can be set, as can the commissions a day), click to tick, drag the handle to sort, right click for the importance, ✕ deletes.
  - **"Today" card** on the HUD (on by default; *Tools > Dashboard*, movable in the HUD editor): the next three open todos, important ones first, then what the mining asks for - the mining ones only on the mining islands.
  - The dashboard has a dark base under its glass now: the scoreboard and other HUD cards behind it no longer shine through its text.

## 1.43.1

- **Commission guide: no more flickering at a vein.** Standing at a gemstone vein with a small cluster of the same gemstone closer to you, the guide took that cluster for "your" vein, found it too small and sent you to the big vein you were already standing at - and back, every tick (path, label and the capsule at the top blinking). Now it remembers the vein you arrived at and follows it while you mine it (the inner blocks too); only that vein decides whether it is too small to stay, and a bigger vein that is already within reach counts as arrived, without a path.
- **Glacite commissions:** the guide leads to the next other commission that can be done in the Glacite Tunnels (mineshaft-only ones like Scrap Collector or corpses do not count). The *GLACITE COMMISSION* title (*Mining > Short title for a Glacite commission*) only comes when the Glacite one is the last open commission that can be done in the tunnels.

## 1.43.0

- **Dashboard with the forge planner** (`/sg dashboard`; a key for it under *Tools > Dashboard*; also *Mining > Forge planner*). `/sg` is now the short form of every `/skyglass` command.
  - **Goal:** on the left every item with a forge or crafting recipe of the mining world (the drills and their parts, Divan's Drill, Gemstone Gauntlet, Divan's armor, plates, refined materials, the gemstone tiers ...), with a search (`x655` finds Titanium Drill DR-X655) and the last eight goals on top. Amount with - / + (Shift: 10) or click it and type.
  - **Tree:** the recipe from the goal down to the raw materials; every part with its picture, how many are needed there, forge or craft and how often, the forge time of one run. Click a part to fold it, *Open all* / *Fold all*. **Right click a part to keep it whole** (it then counts as one material and is not broken down, e.g. Enchanted Iron Blocks from your minions); right click again to break it down again. A recipe that leads back to itself is cut off there.
  - **What you have:** click "have" on any line and type the number (`12400`, `12.4k`, `1.5m`; Enter saves, Esc cancels). Finished parts are taken off and not broken down any further (10 Mithril Plates in hand: no Refined Mithril for them); what a craft makes too many of goes to the next part that needs it.
  - **Materials:** every raw material summed up, the most needed first, needed / missing with a bar; below them the parts, to type in the ones you already have. Coins (50M for Divan's Drill) count as a material.
  - **Forge time:** all runs one after the other, the **longest chain** (the least it can take) and **with your slots** (*Slots* beside the amount; *Quick Forge* 0-30 % takes its share off every forge time): every forge run is a job, a part starts when its ingredients are done, a free slot always takes the job with the longest chain still behind it. *Materials* shows how far you are: how much of every raw material is no longer missing, each material counting the same.
  - **Steps:** *Ready now* (the steps whose ingredients are all in "have", and how many runs), *Collect next* (the missing materials the longest forging waits on first) and *Every step*, numbered, from the raw materials up.
  - Kept in `config/skyglass/planner.json`. Recipes from the NotEnoughUpdates-REPO (MIT, licence included). Next on the same dashboard: the Ironman planner (reads sacks, storage and the forge menu by itself - until then "have" is typed in) and the todos.

## 1.42.2

- **New defaults = your settings:** a fresh install (and *Reset all settings*) now starts exactly with the configuration that was sent in; settings you already have are kept as they are.
  - **Off by default now:** loadout overlay; on the scoreboard *Only on SkyBlock*, *Lobby code*, *Island, players, profile*, *Cookie buff*, *Tab list info*, *Skill XP per hour*, *Stat lines*, *Heart of the Mountain*, *Forge, pickaxe ability*, *Event lines*, *Objective and events* and the *Footer line*; background blur, glass toasts, soft glow, moments in menus; average BIN, museum category, obtained date; item pickup log; sea creature card, trophy collection card; sack value always on the HUD; the short Glacite commission title and the commission block outline; shards card; slayer drops as moments; teleport preview.
  - **On by default now:** hide damage numbers; hide other players' bosses; bell sound on a bite; hide other players' chum buckets, hooks and players close to your bobber; a title for bronze trophy fish too; the commission guide (path, outline) with the outline in the block's own colour; ping bars in the tab list.
  - **Values:** scoreboard style Full (was Balanced) at 100 % (was 110 %); tab list 100 % (was 80 %); chat lift 0 (was 14); glass density 25 % (was 55 %), corner radius 6 (was 7), tint #120C1C (was #0C1424); rarity strength 20 % (was 60 %); storage items 60 % (was 80 %) with 4 visible rows (was 2); profit tracker 8 items (was 6); ESP range 16 blocks (was 64); sea creature cap 10 (was 20); teleport glide 120 ms (was 220 ms); pause between commands 250 ms (was 600 ms).
  - **Layout, keys, mob ESP:** the HUD elements start at the spots of the sent configuration; *Reset all* in the HUD editor (and resetting one element) goes back to this layout. Keys: `/loadout` on `,`, `/stats` on `R`, `/eq` on `V`, `/wardrobe` on `G`. Mob ESP starts with Ghoul (white) and Littlefoot (black).
  - Not taken over, because it is personal or learnt in game: pet items, friends, search history, slayer best times and levels, learnt warps and contacts, favourites.

## 1.42.1

- **ESP a bit lighter:** outlines only up to the ESP range (Look > ESP range, 64 blocks by default then, 16 since 1.42.2; 16-160), dropped and framed items only within 24 blocks - every glowing model is drawn once more for its outline, far ones cost frames for little use. The commission guide outlines at most 96 blocks of a vein and 32 others.
- **Damage numbers a bit lighter:** at most the newest 20 at once, a little shorter on screen (0.8 s, crits 1.05 s), from hits within 28 blocks; their text is made once instead of every frame.

## 1.42.0

- **Hoppity's Hunt:** an egg that appears is a short line ("LUNCH EGG"); the eggs card shows the meals of the SkyBlock day - open, found - during the hunt; a new rabbit is a moment in its rarity's colour with what it adds per second, a duplicate a small line with its chocolate, a rabbit crushed because the barn is full a red warning; stray, golden and El Dorado rabbits too.
- **Chocolate Factory:** a stray rabbit in the menu is framed in gold the moment it runs in, with a title and a sound; the employee upgrade that gives the most chocolate per chocolate is framed BEST; beside the menu a card shows chocolate, per second and per hour, the multiplier, the barn (orange when nearly full), the Time Tower (charges, status, next charge) and the best upgrade with what it costs and when you can afford it. Menu side cards (also the reforge helper) are drawn under the tooltip now.
- **Rift:** a title when your time runs low (5 min, 2 min, 1 min, 30 s left - also when you come in with little time); the motes you gather per hour in the Rift part of the scoreboard.
- Formats of the Hoppity and factory lines from the SkyHanni-REPO regexes (MIT). Scoreboard lines are cleaned with precompiled patterns.

## 1.41.2

- **FPS:** the glass cards were the cause. Minecraft checks every new GUI element against all the ones already on screen, and a card was dozens of small elements (rounded corners row by row, shadow, sheen, two outlines) - with the scoreboard cards, the slayer cards, the hotbar and the inventory grid that was a third of the frame. Now a card is one element (its rectangles are only vertices), the hotbar and the inventory grid with all their wells too, a storage page's or the overlay inventory's wells and rarity tiles as well, the pet ring is one shape instead of over a hundred dots, crit damage numbers and the rainbow line are one text each. Measured: the GUI bookkeeping went from 34 % of the render thread to 4 %. Bars that change their length no longer make a new texture every frame.

## 1.41.1

- **Checked against the last 25 requests**, and fixed what was not right yet: the fossil ESP in a Glacite Mineshaft lost a mined block only when its column was searched again - now it goes in the same moment (also for blocks the server changes); the last SkyGlass lines in the chat are gone (trophy fish NEW DISCOVERY and Pablo's flower stay as titles, the server you were on before is a short line on screen, the Booster Cookie warning a title).
- **A little motion back, cheap on FPS:** with Effects: Minimal the luck line pops in and slides into place, the rainbow under a pet's level 100 flows again, short lines float up, menu cards come in one after another and lift under the mouse, an equipped set pops, the pristine card bumps on each proc, damage numbers land with a pop. Particles, light rays, rings, glows and confetti stay with Effects: Full.

## 1.41.0

- **Far fewer effects:** a new switch Look > Effects: Off, Minimal (the default now, also for existing settings) or Full. Minimal shows every luck moment as one plain line (bold title with its picture, a line under it) that fades in and out - no light rays, rings, sparkle rain, tilted cards, confetti, flying pristine icons, powder chest loot fans, glows, pulsing outlines or cards that pop in menus; trophy fish show a line only for gold and diamond, a rare sea creature is a line instead of glowing edges. Full brings all of it back.
- **Reforge helper (Blacksmith):** beside the "Reforge Item" menu a card lists every reforge the item can get, with what each gives at its rarity (SkyBlock's stat colours) and the one it has now. Click one to make it the target for that kind of item: once the item has it, the reforge button stops (a green frame, "Target reached"); Shift-click still rolls. Reforges from reforge stones (Withered, Fabled...) are protected the same way. Rolls are counted with what they cost. Reforge data from the NotEnoughUpdates repository (MIT, licence included).
- **Steaming-Hot Flounder:** the geyser's smoke is hidden; in its place a flat square on the lava (4 x 4 around the geyser) shows where it bites - orange, green while your bobber is in it. Both can be switched off (Fishing > Trophy fish).
- **Smoother:** item ids and slot labels are worked out once per item instead of every frame (fewer FPS drops in big menus); the scoreboard, sacks, profit list and commission tab are read a few times a second instead of every frame; block scans and path searches take less time per tick.

## 1.40.0

- **Settings, new:** a big screen with every tab's picture and how many of its switches are on, each section as a card (chips on top jump to it), switches that slide, a search over all settings (just type), the tabs sorted into General and Skills & islands; every setting is in it now (wardrobe, equipment and loadout overlays, advanced ones).
- **Slayer:** BOSS, SLAIN and MINI-BOSS are short bold lines now (no card); boss ESP: your boss in a box with its health and time through walls, minibosses in orange boxes; the session card and the scoreboard's slayer part are plain - one value per line.
- **Luck effects** are shorter and lighter; the tilted card is kept for lucky finds only.
- **Foraging:** TIMBER and tree gift as short lines, a bonus gift by its chance (pop, card or the big show), a phantom, an enchanted book, a Queen Bee, a contest personal best, finding Hideyho; the foraging card counts trees felled per hour and its tree bar eases and glows. **Shards:** every shard pops up with its picture and value, a new one from fusion gets the big show, boss and floor shards a card, attribute levels and maxed attributes too; a shards card lists what came, per hour and its worth.
- **Fishing:** good, great and outstanding catches with the item and its value, coin catches, frozen treasure, the golden fish and a rare creature slain as short lines (no chat line); the fishing settings are sorted (alerts, bite, trophy fish, sea creatures, rings, hide, chat).
- **Wardrobe, equipment, storage:** a head with picture, title and what is equipped / how many pages; cards come in one after the other, rise and glow under the mouse; the equipped set wears an EQUIPPED pill and breathes; equipping pops with sparkles and a chime, a favourite sparkles; pieces glow in their rarity.

## 1.39.0

- **Slayer:** your boss is found reliably now (Hypixel writes its tags with colour codes - that is why "hide other bosses" and the boss card did nothing). Hiding other players' bosses works with or without a quest of your own. The boss card shows the boss picture, health easing down with a white trail, and chips for what the boss does right now: the Voidgloom's laser and heads, the Demonlord's attunement (it also glows in that colour) and fire pillar, the Bloodfiend's Twinclaws, Mania and steak moment, Tarantula egg sacs, Sven pups, TNT - the urgent ones also as a title. A slayer session card: quest, bosses, per hour, average and best kill time, XP and the way to the next level, RNG meter, drops and the last good one. Moments: BOSS and MINI-BOSS slam in as stamps (with a sound), a kill is a stamp with its time, a new best time and a slayer level up get the big show, drops pop, stamp or get the big show by how rare they are (with picture and value).
- **Icons everywhere:** items show their picture in the profit tracker, the pickup log, the sacks and the pet widget even if you never had them - from Hypixel's item list or the bundled SkyblockRepo table (MIT, licence included); pets by name and rarity. /call knows every Abiphone contact.
- **Luck shows:** a SkyBlock level up (in the colour of its level, a new colour every 40 levels) and a pet reaching level 100 / 200 (its name big and bold in its rarity colour, "is now level 100" as a flowing rainbow) get the big show; the mineshaft portal show is short now.
- **Pristine:** each proc pops up as the icon of its flawed gemstone somewhere between the middle and the edge of the screen and flies into a combo card next to the hotbar (combo, gems by kind, total, value, a bar until the combo breaks).
- **Commissions:** gemstone veins of ten blocks or fewer are skipped - the path leads straight to a bigger one; gemstones are outlined in the colours of your texture pack; blocks that only touch at an edge are one surface with one contour (no flickering dashes); a Glacite commission gets a short title instead of a path.
- **ESP:** glows, boxes and outlines go the moment their mob dies or their block is mined. Littlefoot glows black (custom mob ESP) with a stamp when spotted.
- **Quiet chat:** no more white [SkyGlass] lines (commission guide, compass, corpses) - what matters shows on screen.
- **No blur** behind menus in the game (Esc). Less confetti. No ring around the crosshair while fishing.

## 1.38.0

- **Damage numbers:** SkyGlass's own: Hypixel's damage tags are not drawn, each hit pops out of the mob in the bold font, rises and fades - white (or the element's colour) for a normal hit, a white-gold-red gradient with a glow and two sparks for a crit, bigger with a ring for a million or more; shortened (1.23M) or in full.
- **Sack value:** also in the sacks overview ("Sacks", "Sack of Sacks"), not only in one sack.
- **Tab suggestions:** /warp knows every island (and learns the exact list from the Fast Travel menu), /visit public islands like Portalhub, your friends, the lobby and islands you visited before, /call the Abiphone contacts (learnt from the Abiphone), /f add the players in your lobby that are not your friends yet, /p and /party your friends first and then the lobby; /msg, /trade, /ah and others too. Friends are learnt from the chat.

## 1.37.0

- **Mining effects:** pristine procs burst into sparkles of the gemstone's colour with "+2 Flawed Ruby" floating up, a combo counter and a chime that climbs; a Glacite Mineshaft portal or a Golden / Diamond Goblin brings a show (light rays, the name popping in letter by letter, a rain of sparkles; the portal with turning rings); a Suspicious Scrap, a key saved by Resourceful, a Mayhem buff or a King Talisman slam in as a stamp; mining events (2x Powder, Goblin Raid, ...) slide in as a banner; a finished commission rains confetti; a powder chest throws its loot out as a rising list with icons; a ready pickaxe ability flashes a ring around the crosshair; Golden and Diamond Goblins glow. Each part can be switched off (Mining > Effects), the sounds too.

## 1.36.0

- **Dungeons:** starred mobs glow orange, minibosses (Shadow Assassin, Lost / Frozen Adventurer, Angry Archaeologist, King Midas) purple, the Wither and Blood key get a box and a beam; reward chests (dungeon and Kuudra) show their contents with prices, the cost (coins and key) and the profit, counting up and glowing when it pays.

## 1.35.0

- **Garden:** pests glow red through walls, with a box and a beam over each; every plot is outlined as a box from the bedrock up to the build limit (automatic: the plot's ground + 10, or set by hand) - the plot you stand in as glass walls in the accent colour, infested plots in red.
- **Sack value:** what is in your sacks and what it is worth, on the HUD when *Sack value always on the HUD* is on (off by default since 1.42.2), and left of an open sack: read from every sack you open and kept up to date by the [Sacks] messages; NPC prices by default (Bazaar in the settings), most valuable on top.
- **Profit tracker:** what you wear is never loot, and items with their own id seen in a menu (wardrobe, storage, backpacks) count as yours - wardrobe swaps no longer show up as profit.
- **Commission guide:** Glacite Collector is left out (glacite is everywhere, and outlining it lagged).
- **Pet widget:** reads the tab list itself four times a second (pet, level, progress, and the pet item when the tab list shows it).

## 1.34.0

- **Fishing:** DOUBLE HOOK bursts at the crosshair with two rings; the seconds since the cast under the bite ring; an optional bell on a bite; a catch streak ("×12") in the card, hotter as it grows; health bars for rare creatures; a golden fish timer on the Crimson Isle; hotspots marked with a pink beam and a breathing ring; the screen edges pulse red when the sea creature cap is reached; other players' chum buckets can be hidden; a session recap slides in when you stop fishing.

## 1.33.0

- **Fishing dashboard:** the fishing card redone - tiles for catches, per hour and double hooks (with a ring), the catches per minute of the last twenty minutes as bars, creatures with share bars (the one just caught lights up), since rare, the cap as a bar with its clock, the totem and rare creatures; numbers count up, bars grow, the card breathes on a catch.
- **Bite ring:** a ring around the crosshair while the bobber is out - a spinner while you wait, a yellow arc that closes with Hypixel's countdown, a pulsing golden ring with a shock wave on the bite.
- **Rare catch cinematic:** glowing screen edges in the rarity colour, two shock waves and the name popping in letter by letter over a RARE CATCH pill.
- **Kill time:** "Water Hydra took 3.2s to die." for rare creatures you fought.
- **World rings:** the 30-block lootshare range around rare creatures (green inside, red outside) and the 16-block reach of a Totem of Corruption.
- **Trophy collection:** a card with all trophy fish (Crimson Isle) or trophy frogs, pictures and four tier dots; small while you fish, it opens for a few seconds after a trophy (or while you sneak), and a new tier's dot pops.
- **Compact catch lines:** "◆ Squid ×2  #4  80%", "★ WATER HYDRA  #1  after 7", "♔ FIRST Gusher SILVER  #1  (2 caught)" - the Double Hook line folds in; hover shows Hypixel's line.

## 1.32.0

- **Trophy show:** every trophy fish or frog jumps out of the water, shines and drops into your inventory, bigger by tier: bronze and silver a small one-second hop with a faint glow (silver with a few glints), gold two seconds with a turn and golden glitter, diamond three seconds with a turn, a big halo, a ring and diamond sparkles. NEW DISCOVERY text only for a new tier. Also for trophy frogs.

## 1.31.1

- **Crimson Isle:** the miniboss title only comes when the boss shows up within 48 blocks of you (the announcement goes to the whole island); DOWN only for a boss you were near.

## 1.31.0

- **Diana:** card (burrows and per hour, mobs, Inquisitors, mobs since the last one, coins, feathers), titles for rare mobs with a [Share] button for your party, a waypoint for an Inquisitor your party shares.
- **Crimson Isle:** title when a miniboss is spawning or down; Pablo's flower as a title and a short line.

## 1.30.1

- **Logo:** the final SkyGlass logo everywhere (settings, title screen, HUD editor, mob list, mod icon), with sharp small sizes.

## 1.30.0

- **Metal detector (Mines of Divan):** solved from the 39 known chest spots (SkyHanni repo, MIT): stand still at three to six places, then one column is left (x / z exact, the height within a few blocks) - a tall box with a beam.
- **Logo:** a SkyGlass logo (transparent) in the settings header, on the title screen, in the HUD editor bar, in the mob list and as the mod icon. Replace `assets/skyglass/textures/gui/logo.png` (256×256, transparent) to change it.

## 1.29.0

- **Combat:** custom mob ESP with its own list menu (Settings > Tools > Combat): add any name (or kind like Bat), pick a colour, switch on / off, remove.
- **Hunting:** Torrhus Canyon and Safari mob glow (shulkers gold, parrots blue, bats red, other critters green). While you hold a Critter Capsule its flight is drawn; a mob is outlined only on a sure hit (the arc goes well inside its hitbox where it will be). Speed and gravity of the throw can be fitted in the settings.

## 1.28.1

- **Hunting:** lasso progress (the struck-through bar) big under the crosshair without a background, REEL in yellow with a sound; movable.

## 1.28.0

- **Foraging:** card with the tree you cut (kind, broken %), sweep, tree toughness, logs per hit, sweep penalties with the tip, Forest Whispers per hour; the Sweep Details chat lines are hidden; TIMBER title and your share of a tree; full honeyhives, lushlilac, sea lumies and ruby veilshrooms outlined through walls; phantoms muted.

## 1.27.1

- **Crystal Hollows:** structures in the world are only a small dot with their exact name; their whole area and the guesses are on the map.

## 1.27.0

- **Dungeons:** secret ESP (chests, levers, wither essence, redstone key; opened chests and flipped levers drop out) and bat ESP. The terminal solver is gone.
- **Slayer:** boss card at the top (health bar, Voidgloom hits, time left, fight time), a line to your boss through walls, BOSS SOON at 90 %, other players' bosses can be hidden.
- **Profit tracker:** an item that comes back (vanished for a moment, worn, put away and taken out) is no gain - only what goes above the most you held in the last five minutes counts.
- **Commission guide:** only in the Glacite Tunnels, no path anywhere else.

## 1.26.0

- **Dungeons:** terminal solver for F7 / M7 (Click in order, What starts with, Select all the colour, Correct all the panes, Change all to same colour with the clicks each pane needs).
- **Reminders:** Broodmother has spawned, Booster Cookie running out or not active.

## 1.25.0

- **World:** lava in the accent colour with its own looping wave pictures (Look; the switch needs a restart, a new accent colour is taken over at once).
- **Chat:** lines that carry their colours as § codes in the text (most of Hypixel's) are now read right: stash and bestiary compacting work on them; new filters for healing, autopet, teleport pads, daily buffs, Dungeon Breaker and trade adverts.
- **Profit tracker:** armour you take off or put on, and items with their own id you had before, are no loot.
- **Combat / tools:** ability cooldowns shown on the items, power orb card (kind and time left), damage numbers can be hidden.
- **Servers:** title when the server closes, a note when you are sent to a server you were on lately, a title when you may rejoin after a kick.
- **Fishing:** titles for great / outstanding catches, a charged bottle of thunder, Spirit Mask, Chum Bucket, a hotspot near you or gone, running out of air; players near your bobber can be hidden.
- **Experimentation Table:** Ultrasequencer, Chronomatron and Superpairs solver.
- **Garden:** farming card (blocks per second, crops per hour from the tool counter, counter, yaw / pitch).
- **Pets:** a title when a pet levels up.

## 1.24.0

- **The End:** Ender Nodes mined and per hour on the End card.
- **Crimson Isle:** Vanquisher alert.
- **Fishing:** time left of a Totem of Corruption near you on the fishing card, a title when it runs out.

## 1.23.0

- **Chat:** bestiary blocks become "BESTIARY <mob> <levels>" and "BESTIARY MILESTONE <levels>"; the stash message is one clickable sentence.
- **Pet widget:** the picture comes from the pet beside you, the pet item's picture from Hypixel's item list.
- **Teleport:** the glide is a spring that keeps its speed, so fast clicking and being set back do not jerk.
- **Fishing:** every fishing title comes and goes at once. **Tab list:** a repeated "Players" column is dropped.

## 1.22.0

- **Fishing:** countdown and bite as a big centred title (movable), Hypixel's own tag hidden, golden fish titles, NEW DISCOVERY for a trophy tier you did not have, profit only from what the rod brought.
- **Chat:** multi-line messages are handled line by line.

## 1.21.0

- **Chat:** Tab suggestions for /warp, /joininstance, /viewstash, /chat, /party, /skills and a few more.
- **Fishing:** kill alert when the sea creature cap is reached or they stood for five minutes, the count and clock on the card, other players' hooks can be hidden.
- **Teleport:** the glide is longer, eased at both ends and continuous across chained teleports (Tools > Teleport > Glide length).

## 1.20.0

- **Fishing:** sea creature card (per creature with share, total, per hour, double hooks, since the last rare one; session or all time), rare creatures near you with their health and a glow, titles for very rare and better drops, the bite countdown as a large centred title.

## 1.18.0

- **Pet overlay** (bottom right): round glass tile with the pet, a green ring for the level progress that glides, the pet item as a small picture, and a bar with the name (bold, rarity colour) and the pet item (small, grey, italic). Grows to the left.

## 1.17.0

- **The End:** zealots glow in a slow rainbow (one round in 12 s, all together), a special zealot glows gold and gets a gold title; a card with the exact Final Destination kill count (read every 3 s); summoning eyes per hour in the profit card.
- Dungeon: sidebar lines (time, cleared, team) in the Dungeon card, party list fixed, no profit card.

## 1.16.0

- Profit card: item icons, rarity-coloured names, coloured head and total.
- Fishing: trophy fish titles, the bite countdown under the crosshair.
- Mineshaft: corpse profit line in chat (loot minus key). Less lag in the Glacite Tunnels.

## 1.15.0

- **Item lock:** L over an item locks or unlocks it (small diamond in its corner, lock sound). A locked item can be moved and stored, but not thrown away.
- **Keybinds:** Inventory > Keybinds binds a key each to /loadout, /stats, /eq and /wardrobe.
- **Settings:** every tab unfolds into sub categories in the left column; Slayer and Fishing are tabs of their own.
- Tab held: the other overlays hide. Path: thick rainbow band that walls hide. Mining profit: mining items only.

## 1.14.0

- **Garden visitors:** a title when a visitor arrives; in a visitor's menu a card with the cost of the required items (Bazaar), the copper and the coins per copper (Tools > Slayer and fishing > Garden visitors).

## 1.13.0

- **Slayer:** titles when your boss spawns, when it is slain (with the fight time) and when the quest fails; your boss glows red, minibosses orange (Tools > Slayer and fishing).
- **Fishing:** title and ping when something bites ("!!!" at the bobber), titles for rare sea creatures and the Golden Fish.
- Menu picture: the slower diamond GIF; the neon frame around the screen is off (Look > "Rainbow neon frame around it").

## 1.12.1

- The menu picture that comes with the mod is now the animated diamond GIF (your own `config/skyglass/background.*` still wins).

## 1.12.0

- **Commission blocks: an outline, not a box.** The vein is drawn as one glowing contour around what you see of it (the game's own glow,
  through walls), nothing on the faces: no tint, no wireframe, breaking cracks stay clear. Blocks of the material apart from the vein get
  the same contour, darker. Mining > "Outline in the block's own colour" switches from the accent colour to the block's colour. The path's
  end no longer has a box.
- **Minecraft's own menus in glass.** Every button, slider, checkbox, text field, tab, list (with its selected row), scroll bar, pop-up,
  toast, status-effect tile and the menu background follow the glass look (Look > "Minecraft's own menus", four switches).
- **Menu picture.** Outside a world the panorama is replaced by a night sky with stars, glass diamonds and neon lines that run through the
  rainbow. Your own picture: put `background.png`, `.jpg` or an animated `.gif` into `config/skyglass/`; the neon lines around the screen
  can stay on over it (Look > two switches).

Not checked on Hypixel: all of the above was only looked at in the development client.

## 1.11.1

* A frozen corpse stops glowing the moment you open it (the click on it, or its "CORPSE LOOT" message while you stand at it).

## Navigation

* **Paths** (`/skyglass` > Tools > Navigation): a **smooth curved line** on the ground along a walkable path to the target - the corners of the
  path are pulled tight where you can walk straight, the rest is a centripetal Catmull-Rom spline sampled every quarter block, and from your feet a
  Bezier curve swings into the route (leaving in the direction you are going); brighter pulses flow along it towards the target - a box and a label at the target,
  and a small capsule at the top of the screen with an arrow (relative to where you look), the name and the distance. The path is found on the
  blocks the game has loaded (A*: walk, jump one block up, drop up to four, swim; never into lava or unloaded chunks); when the target is farther
  than what is loaded the line goes as far as it can ("path ahead") and is planned again while you walk. Arriving ends it.
* **Commands**: `/skyglass goto <x> <y> <z>`, `/skyglass goto stop`; waypoints per island: `/skyglass wp add <name>` (where you stand),
  `wp go <name>`, `wp del <name>`, `wp list` - the waypoints of your island show as slim beams with their name.
* **Coordinates in chat** ("x: 12, y: 70, z: -30", as players share them) get a **[Go]** button that starts the navigation there.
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
* **Map** (`/skyglass` > Mining > Crystal Hollows): a glass card at the top left with the four areas (Jungle north-west, Mithril Deposits
  north-east, Goblin Holdout south-west, Precursor Remnants south-east), the Nucleus in the middle, you as an arrow, your waypoints, and every
  found structure as a dot in its own colour with its short name (a tick once its crystal is found or placed - tab list). The rim turns red in
  the Magma Fields (below y 64). Under the map: chests opened and the powder from them.
* **Structures by their blocks** (1.8.4): besides the named structures, everything *built* in the loaded chunks is found at once - planks, wooden stairs / slabs / fences, stone bricks, quartz, bookshelves, sea lanterns, iron bars, smooth and polished building stone (the caves themselves are stone, ores, gemstone glass and plants). Touching 16-block cubes with such blocks form one structure; it gets a box around exactly its blocks in its area's colour, a label "Structure  y from-to  distance" through walls and a dot on the map. Very big ones carry a guess ("Jungle Temple?", "Mines of Divan?", "Lost Precursor City?", "Khazad-dûm?" below y 64); once a named marker is found in it, the name replaces the guess. The Nucleus area is left out (also for the Fairy Grotto's jasper - the Nucleus has jasper of its own).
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

The vanilla sidebar is replaced by glass cards in the same style (and the same accent / tint / corner radius). It reads the
sidebar, the tab list, the action bar and chat, works out which island / activity you are in, and shows what belongs there.
**Since 1.42.2 a few sections are off by default** (lobby code, island line, cookie buff, tab list info, skill XP, stat lines, HotM, forge line, event lines, objective, footer; all can be switched on); each card is a little narrower than before. **Every category is its own rounded card with a border in its own colour** (Island blue, Wallet gold, Perks violet, Mining amber,
Powder pink, Commissions yellow, Forge orange, Slayer red, Garden green, Fishing blue, Dungeon violet, Events orange, Mayor sand,
Session teal, ...) and a small title pill; the top card holds the server name, date and place. **The size never changes**: every card
is the same width and the text is always the same size (one setting, *Board -> Scale*, 80-130 %, default 100 % since 1.42.2); a line that is a bit too long
shrinks to at most 78 % and is only then shortened. The board never grows taller than about 80 % of the screen: the next card starts a second
(third, fourth) column to the left, so nothing is left out when the size is changed. **Tab widgets** that no module knows (Trophy Fish, Bestiary, ... whatever you switched on in `/tab`) are collected in **one "Info" card** with a small heading per widget (at most
14 lines; the player list, commissions, crystals, party, visitors and anything that is already shown by another card are never repeated there). The account lines (profile, level, bank) are part of the Island card, and **Commissions and Crystals are not on the board any more** (the commission HUD below shows the commissions; *Mining > Also on the scoreboard* brings them back).
**Style** (*Board -> Style*: Full / **Balanced** / Compact; Full is the default since 1.42.2, Balanced was before): **Balanced** sits between the two - one card with
server / date / place and the wallet (up to three lines each, empty currencies left out), the one or two cards of what you are doing with up to
six lines, then forge, perks, a running event, mayor and alerts when they are there. **Compact** is the least, modelled on a custom scoreboard - few lines, the good ones.
It is **one column on the right, vertically in the middle**, about a fifth smaller. **One card** holds server / date / place and, under a fine divider,
the wallet (purse, bits, the next currency); then the **one or two cards of what you are doing** (mining, slayer, garden, dungeon, ...) with at most 4 lines each,
and a slim card for a running event (2 lines). Island, perks, account, mayor, session, forge, tab widgets and commissions are left out (the commission HUD shows those);
the footer line is gone too. Older configs are switched to it once.
Every card is its own tinted glass (the dark glass mixed with the card's colour); no two cards on the board share a colour.
Every module only appears when its data is really there. Currencies (purse, bits, ...) that the current board does not show (dungeons,
the Rift) are shown with the last value seen and the note "last seen", so the wallet looks the same everywhere. Research notes: `docs/scoreboard-research.md`.

* **Always**: SkyBlock date and time, zone, lobby code, purse / bits / motes / copper / sowdust / pelts / whispers / ... with a per-hour
  rate behind each ("+120k/h") and the gain pop-ups ("+250"), essence lines, alerts (golden fish, goblins, commissions done, pests).
* **Mining** (Dwarven Mines, Glacite Tunnels, Crystal Hollows, Mineshaft, Gold Mine, Deep Caverns): Mithril / Gemstone / Glacite powder with rates,
  **Heart of the Mountain** (tier, progress bar, XP to the next tier and to tier X, and what that is in commissions), commissions with
  progress, pickaxe ability, forge slots, cold / heat bars, mining event, Mineshaft pity and corpses, mining stats.
* **Slayer maths** (only while a quest runs, also in the Rift): kills left with a time estimate (from your own measured XP per kill),
  boss phase with fight timer, boss XP and spawn cost, level progress, bosses and coins still needed for the next level, session boss rate.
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

## Install

1. Minecraft 26.2 with Fabric Loader 0.20.1+ and Fabric API 0.161.0+26.2, Java 25.
2. Drop `skyglass-1.4.0.jar` into `mods/` and **delete every older `skyglass*.jar` there first** (two copies with the same name or version load unpredictably). `/skyglass` shows `v1.4.0` in its header when the new jar is the one running.
3. `/skyglass` opens the settings (colours, corner radius, glass density, blur, feature toggles, **overlay width**).
   Cards and slots are drawn wide by default (150 %); 100 % gives the narrow, square look. A row of cards is never
   made wider than the screen allows. *Look → Reset all settings* restores the factory look (favourites
   are kept).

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

## Build

```
./gradlew build        # jar in build/libs
./gradlew runClient    # dev client
```

MIT licensed.
