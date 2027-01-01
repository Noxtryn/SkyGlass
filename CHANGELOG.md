# Changelog

What changed in each version of SkyGlass, newest first. The section of a version is also its release note on GitHub.
**Next** collects what the coming version brings - it is not released yet (there is none while everything is in a version).

## Next

## 6.7 - SkyGlass Pack, gemstone shafting and a clear sky

- **The SkyGlass Pack comes with the mod.** Blocks, items, tools, worn armor, chests, menus, gemstones, ores, sounds and menu icons in one style, every picture and sound made for SkyGlass. It is switched on once at the first start; turn it off under SkyGlass Pack in the settings. Blocks and items come in 16x, 32x, 64x and 128x. Its own options need the mod Catharsis; without Catharsis you get the menu icons. SkyBlock's own items keep their usual look.
- **New icons.** Every icon is redrawn in one calm style, and 185 new ones join them: slayer bosses, essences, stats, places, events, dungeons, the Rift, the hunt and fishing. You see them in SkyBlock's menus, on the scoreboard, on the cards, in tooltips and on the Glass Wheel. The Ghost look is an option of the pack now.
- **Gemstone Shafting.** Gemstones have a money card of their own, apart from the rest of mining. It comes with the first gemstone you break and stays while you take a few ores on the way: only 8 in a row (2 to 20) bring the Mining card back. It has the money, your pace, the mineshafts and corpses of the session, and your lifetime in gemstones with milestones up to 5T. Its colour is the stone you are at, and with Effects on Full a broken gemstone throws a few splinters. Under Money Making Methods > Gemstone Shafting card.
- **Mineshaft search on that card.** Your portal's 30 seconds count down, then the minute the pity stands still. It shows how long a portal takes you on average, how many you missed, which gemstone fills your pity fastest (measured, once you tried two), and what a visit brings after keys.
- **What pays best.** `/sg shafting` compares your own rounds: only gemstones, mineshafts, or mineshafts with their corpses, search time and keys included. It also lists your best stones and mineshaft types per hour. It starts to compare after 20 minutes in the tunnels, 3 portals and 3 visits of a kind; then the card names the best way too.
- **Mining card.** Gemstones are no longer on it, all-time numbers included.
- **Mineshaft title.** As you come in you see three lines at once and nothing else: which mineshaft it is, how many corpses you can open, and MONEY or NO MONEY. MONEY needs two of them and a Breaking Power 9 gemstone.
- **Mineshaft route.** One path leads you through the whole visit. With MONEY it takes you to every mob and corpse, then along a gem route from vein to vein, starting at the one nearest to you. At the first vein a title says USE ABILITY NOW, without a READY before or after it. With NO MONEY you get the corpses and the mobs on the way. At -90 cold, or when nothing is left, it leads to the entrance. Routes for all 17 gemstone mineshafts and the crystal layout come with SkyGlass.
- **Skip empty veins.** The gem route goes past waypoints where nothing is left to mine, and on to the exit when all are empty.
- **Your best run as a route.** SkyGlass notes the order in which you mine the veins of a mineshaft. Your best visit of each kind becomes a route in your library ("Topaz 1 - my best run"). Turn on "Use my best run as the route" and the mineshaft leads you along it. A route you changed yourself is never written over.
- **Main gemstone.** Choose the gemstone or metal you need right now, for example Topaz. Umber and Tungsten need a route of your own in `config/skyglass/shaft_routes.json`. Every mineshaft of it then gets the full route with mobs, corpses and gems, whatever it pays, and the title says GRIND. Find it in the settings under Glacite Tunnels & Mineshafts.
- **Routes window.** The Catalog in `/sg wp` lists every public route SkyGlass can install, sorted into Mineshafts, Mining, Foraging and Islands. Install and start one with a single button. The library uses the same shelves and puts routes for your island first.
- **Waypoints.** No more rings around the waypoints of a route. The way to the one after is searched before you get there, so it shows at once. A waypoint you teleport past within its reach counts, except in the mineshaft visit.
- **Moments stay.** The FPS brake lowers effects to Minimal and no longer switches them off, so moments still show while frames are low. Full effects return sooner. Pristine finds also count when a chat mod stacks the line and adds "(6)".
- **SkyGlass sky.** One clear, light blue day on every island and at every hour, without clouds and stars. The land in the distance melts into it, and it is as bright as at noon. Choose Light, Medium or Deep blue. It replaces a texture pack's sky while it is on and pauses with an Iris shader pack. Under General > Sky, off by default.
- **Light and air of the islands.** Under the ground the far rock melts into a haze of its own: cool blue in the Dwarven Mines, violet in the Crystal Hollows, pale ice in a mineshaft. Light is tinted so slightly that gemstones keep their colours, and water is one clear blue everywhere. Off, Minimal or Full, next to the sky. Off by default.
- **Sounds of the islands.** A quiet loop of wind, cave, ice, leaves, embers, void or water for the island you are on, without music. It fades in and out as you warp, and the game's Ambient slider counts for it. Off, Quiet or Normal, in the Sounds section under General. Off by default.
- **Sky, air and effects at once.** Calm, Normal or Full sets the sky, the air, the island sounds and the effects with one choice.
- **Third person.** With the held item at the edge of the screen your own figure only walks. It no longer swings as well, and holds nothing while a wall pushes the camera right up to you. Switch: Your figure only walks. Looking up, your figure is hidden and comes back once your head no longer covers the view (Hide yourself looking up).
- **Gemstone chain.** A number beside the crosshair counts the gemstones you break in a row. The break sound climbs towards the next mark (10, 25, 50, 100 ...), the mark rings, and an empty vein has its own sound. Effects on Minimal show the number and one ring, Full adds splinters.
- **Tick gliding.** The gemstone you mine turns green itself the moment you can go on to the next one: one round trip before you see it break. The ping is measured now instead of read from the tab list. The bar under the crosshair stays a switch of its own.
- **Gemstone sounds.** Ten ways a gemstone can break: Crystal, Thock, Kick, Glass, Marble, Bubble, Drop, Chime, Ice and Wood. Every mineshaft you enter brings another one (New sound in every mineshaft). Choose yours under Mining > Effects & Moments > How it breaks. Crystal is the new default. Opening a corpse has a sound of its own.
- **Mineshaft summary.** One line as you leave: time, corpses, gem blocks and money.
- **Gemstone marks (cheat edition).** The next gemstone in reach and the best Pickobulus throw in sight are marked. A mineshaft's own gemstone can be outlined through walls; that one starts off.
- **Gemstone mining.** Four short glass breaks share a deep kick. Hear the dry hit and the low, mid and high crystal tones under Mining > Effects & Moments > Hear gemstone sound. Mining shuffles all four without repeating the last sound.

## 6.6 - Glass HUD, Coach and faster stats

- **HUD performance.** The stats gauges and progress bars reuse their shapes while steady. The scoreboard formats gains only when they change.

- **Settings and HUD.** Open `/sg` to see controls for your island, build widgets and drag cards on a preview of your screen. Search accepts old and short names. Undo up to 20 changes, including presets and HUD moves.
- **Glass and readability.** Settings, HUD cards, storage and market menus share tint, density, darker surfaces and optional flowing light. Labels stay readable over snow. The scoreboard starts in Balanced mode, profit cards show the last 30 minutes and dungeon tabs keep the party and stats in separate columns.
- **Storage and trading.** See two loadout pages side by side. Storage and wardrobe reuse item pictures and keep your place while scrolling. Auction House and Bazaar show totals and unit prices even at 480 × 270. Rarity colours now cover pets, shards, attributes and more shops.
- **Coach and planner.** Use `/sg coach` for suggested goals, guides and missing materials. The planner leaves more room for the goal on small screens and shows which menu to open when information is missing.
- **Now playing.** Spotify and other Linux players show the track, artists, time and cover art up to 2048 × 2048. Move the card in the HUD editor even between songs. Use `/sg music play`, `next` or `prev`.
- **Sounds and alerts.** Choose from four sound packs. Preview the bass kick for gemstone breaks under Mining > While you mine. Urgent titles take priority and remain visible when the FPS brake reduces effects. Use `/sg perf` to inspect recent costs.
- **Stream break.** Press `#` on a German keyboard for an eight-minute “Raucherpause” countdown. Press again to end it early. Change the key under Keys > Stream.
- **Shortcuts, photos and runs.** Assign eight actions to the Glass Wheel, take clean screenshots with `/sg photo`, race your best route with `/sg race` and review the current session with `/sg replay`.
- **Year of the Seal.** Follow beach ball landing markers, bounces and rewards. The cheat edition's optional walking assist is off by default and breaks Hypixel's rules.
- **Combat and mining.** Follow a path to your slayer boss, time the Professor fight on Floor 3 and track Livid on Floor 5. Slayer cards stay out of unrelated areas. `/sg goto jasper` looks for nearby veins in the Glacite Tunnels.
- **Items and compatibility.** Tooltips group stats, gemstones and enchantments. Value estimates count unlocked slots and upgrades. Improved third-person crosshairs and held items, smooth teleport movement, shader warps and mouse wheel handling.

## 6.5 - SkyGlass AI says who answers, complete chat tabs

- **SkyGlass AI says who answered:** the line under an answer names the model that wrote it, and so does `Who answers` in the settings of the AI. Which one it is, your
  role decides: an open model at Cloudflare for everybody, Claude for Friends and the author, and for those a reserve while Claude cannot answer. Because
  another company than before may read your question, SkyGlass asks for your permission once more; `PRIVACY.md` says what each of them gets and keeps.
- **Reading aloud goes on:** when the month's natural voice is used up, the voice of your own computer reads the answer.
- **Players' lines with a head in them:** with the mod Chat Heads installed, every line with a player's head went past SkyGlass. Ranks and brackets stayed although
  they are switched off, other players' deaths and ads were shown, your own chat rules missed the line, and a dug out Minos Inquisitor, Minos Champion or
  Stranded Nymph kept Hypixel's text. Such a line is treated like any other now, and the head stays where it was. Long coin numbers behind a head are
  shortened in the right place.
- **Complete tabs in the chat:** Hypixel writes its colours as codes into many lines, guild lines above all, and those were missing in the Guild, Party and
  Co-op tab. The counter for repeated lines counts them as well now, and Ctrl+click copies a line without the codes.
- **Your team's deaths stay:** hiding other players' deaths leaves the lines of a dungeon and of Kuudra alone - there they say who is down, gone or back.
- **Reading further up:** an open chat that is scrolled up stays where it is when a repeated line gets its counter. It used to jump to the newest line.
- **Settings that say what they do:** in the legit edition the note about the minibosses in the Park named a glow through walls that this edition does not have.

## 6.4 - Diana together with SBO, your picture in the Hub, ways you can walk

*On GitHub this version comes right after 6.1: 6.2 and 6.3 were prepared but never published there. The last point says in short what they brought.*

- **Health is back, and everything that reads it:** Hypixel now writes its signs (the heart, mana, defense and many more) as letters of a font of its own.
  SkyGlass still looked for the old ones and found no health any more - not yours in the action bar, not a mob's in its name. It reads the new signs
  now: your bars, in dungeons too, the bars under mobs, Diana's mobs, slayer bosses, sea creatures and pests. If your number is missing anyway, the bar
  shows the share in percent instead of a dash.
- **SBO Party Finder, `/sg party`:** the parties that players of SkyblockOverhaul have listed - Diana, fishing, Kuudra, slayer, safari and more - in one
  window: who leads, how many are in, what they ask for and what of it you have. "Join" asks the leader with the line their SBO understands. When they let it
  invite by itself, it checks you and invites you; otherwise they see your request in the chat and click. You can look and join, not list a party of your own.
  Also under `Events > Diana > Party`, and as a key under `Keys`. In the cheat edition the invite of a leader you asked is accepted for you (switch there).
- **Shared rare mobs, reliably:** the mobs you picked show from party, co-op and public chat, however the place was written - by SkyGlass, by SBO or by hand.
  The marker goes the moment the mob is down: its name tag says so, somebody's mod says so, or whoever dug it out has died. The marker, the title and the
  line in the chat carry the mob's own colour, and SBO players see yours as waypoints of their own.
- **Titles in motion for all four:** Sphinx pink to purple, Inquisitor blue, King Minos orange to gold, Manticore white to black - with a soft glow, on
  `Effects: Minimal` as well, and one more when yours is down, with the time it took and your best.
- **SBO's commands, all of them:** `!profit`, `!burrows`, `!mobs`, `!inq`, `!chim`, `!since`, `!mf` and the rest answer in SBO's words and with SBO's way of
  counting. New are the loot-share ones (`!chimls`, `!lsinq` ...), `!pb` and `!stats`; loot share and kill times count from this version on. One difference:
  what a Crown of Avarice collects is not in SkyGlass's profit.
- **Your own picture on the map in the Hub, `/sg hubmap`:** the big map that hangs in the Hub shows a picture of your own, from a file or a link (PNG or JPG).
  It fills the wall, fits whole or is stretched, and you can choose another wall by looking at it. Only you see it. It takes the place of the small map
  that 6.2 put on the HUD.
- **Fairy souls that exist, ways you can walk:** Hypixel rebuilt the Hub, the Gold Mine and the Deep Caverns; the 277 souls and the paths of all islands are new, so
  none hangs in the air any more. The next soul is the one with the shortest walk, not the one behind the nearest wall. A way along an island's paths, also
  that of `/sg goto`, starts at a spot you can see, tries another one when you cannot get there, and no line goes through the ground. The lift of the
  Deep Caverns is where it stands now.
- **Drops land where they belong:** what you win flies from the roll into the slot it really went to, and neither the inventory nor the hotbar shows it before
  it lands - in the middle of a fight as well.
- **Slayer only while you do slayer:** the cards show right after you took a quest, once three kills for it came in three minutes, while the boss is up and a
  minute after it. A quest that is merely open shows nothing.
- **Trophy fish and the lottery:** a trophy fish counts for the Crimson Isle's fishing quest again, lines of ones you already had can be hidden again, and the Heart of
  the Forest's lottery buff stands on the foraging card.
- **For the author: who really plays.** The list of users opens with the active ones - they came back or played for an hour, and were there in the last two weeks -,
  with Once, Away and All beside it, numbers for today and the week, and a filter by version.
- **From 6.2 and 6.3:** burrow markers no longer vanish until `/sg diana reset`, say how far their chain is and how sure the spot is, and have SkyGlass's own
  particles (`Off / Some / Many`, few on `Effects: Minimal`). Choose which shared mobs you see apart from those you share. A warp is only offered when it brings
  you closer. The chain's length is read from your spade. Feathers, fragments and hilts come with a quiet line, a Mythological Dye with a long reveal of its
  own. Short pulses for teleports (`Navigation > Teleport`) and Diana's items (`Events > Diana > Burrows`). Smaller figures in the wardrobe and on the HUD.

## 6.3 - Diana: teleport and item pulses, lighter on Minimal

- **Burrow particles follow the effects level:** with `Effects: Minimal` only a few burrow particles show (the calm look), while the full amount from
  `Settings > Events > Diana > Burrow particles` is kept for `Effects: Full`. Off stays off, and `Effects: Off` still hides them entirely.
- **A pulse when you teleport:** Aspect of the End / Void and the Etherwarp now leave a short outlined pulse where you vanish and spring in where
  you land, in the void's colour - the same clean outline as the Etherwarp preview. `Effects: Full` shows the full pulse, `Minimal` a single quiet
  flash, `Off` nothing. Toggle: `Navigation > Teleport > Teleport pulse`.
- **A pulse when you use Diana's items:** the spade's dig throws a warm-and-cool ring at your feet, the healing wands (Healing, Restoration,
  Mending) a soft green one that rises, and the Florid Zombie Sword and Daedalus blades a short spark on what you hit. SkyGlass draws them itself,
  so they are there whatever Minecraft's particle setting is; fewer with `Effects: Minimal`, none with `Off`. Toggle: `Events > Diana >
  Burrows > Item pulses`.

## 6.2 - Diana: a hub map, two-way SBO, and a quieter ritual

- **Diana burrows stay put now:** the markers no longer all vanish until `/sg diana reset`. SkyGlass had kept every chain you ever left lying for half an
  hour - eight of those and it hid every start burrow, so the screen went empty. Each chain now knows how far it is: a burrow moves its own chain on, a
  chain nobody continues is forgotten, and a start burrow is no longer hidden, only ordered behind the chains that are going on.
- **A clearer mark on each burrow:** what it is and which burrow of its chain (`Mob 3/8`), how far in metres, how much higher or lower than you (`↑5`), and
  when the spot is only a guess it says so (`Burrow?`) with how many places the arrow leaves open (`1 of 3 spots`).
- **SkyGlass's own burrow particles:** runes drawn into the block, sparks in each kind's shape (blue stars for a start, red crits for a mob, turning gold
  coins for treasure, pink to close), lights running along the block's edge, two strands winding up out of it, and a burst when you dig it out. SkyGlass
  draws them itself, so they show whatever Minecraft's particle setting is and no other mod takes them away. `Settings > Events > Diana > Burrow
  particles: Off / Some / Many` (Many by default); off with `Effects: Off`.
- **A Diana hub map on the HUD:** a small top-down map of the Hub in SkyGlass's own glass style, with every detected burrow as a coloured dot (blue a
  start, red a mob, gold treasure, pink a close; a guess is a hollow ring), you as an arrow, and a shared mob marked too. In the middle, by default,
  SkyGlass's own mark breathes softly. You can put your own picture behind it instead - drop `config/skyglass/dianamap.png` (or `.gif` / `.jpg`), or set
  `dianaMapImage` to a file or a web address; only the picture is fetched, nothing of yours is sent. `Settings > Events > Diana > Hub map on the HUD`.
- **Per-mob Diana titles that come alive:** the name of a rare or chosen mob flows in its own colours - Sphinx pink to purple, blurred and bold; the
  Inquisitor in blues; King Minos orange to gold; the Manticore grey to white to black. With `Effects: Off` they stand still, with Minimal they still
  flow (the blur is full-effects only).
- **Choose what you see apart from what you share:** a new `Settings > Events > Diana > Shown when shared` group picks which mobs (and coordinates) are
  drawn when they are shared, independent of which ones you tell your party about. A shared waypoint now disappears the instant the sharer dies.
- **Talks to SkyblockOverhaul both ways:** SkyGlass answers the SBO commands (`!profit`, `!inq`, `!chim`, `!since`, `!mf`, `!burrows` ...) in SBO's own
  wording and maths, from your numbers, in party and co-op chat, so an SBO user sees exactly the line they expect; SkyGlass shows incoming `[SBO]`
  answers in its own style. Your shared mob waypoints are now read as real waypoints by SBO players. (Loot-share counts, kill-time records and the
  cryptic `!stats` line are left to a real SBO client - SkyGlass does not track them and will not make a number up.)
- **Warp tolerance starts at 0, and never lands you farther:** a warp is only suggested when it actually brings you closer to the burrow, never when it
  would put you farther away than you already are.
- **The spade knows its own chain:** SkyGlass reads the longest burrow chain from the spade in your inventory (Deific 8, +2 with an Erudite soul) and
  shows how many burrows are left in the row.
- **Quieter Diana loot:** Griffin Feathers, Mythos Fragments and Hilts of Revelations now give the most minimal cue - just the words float up, no spinning
  icon. The Mythological Dye no longer rides the loot strip; when you truly win one it gets its own longer pink-to-purple reveal. Every other win flies
  from the strip down into your inventory, and the hotbar and inventory only show it once it lands.
- **Slayer card, stricter:** it shows only while you are really on the quest now - boss up, just slain, or still getting kills - not merely holding a
  quest open.
- **The player figure sits smaller:** the live-player card and the wardrobe figures are a touch smaller, with room around them.
- **Fairy souls head to the nearest:** the guide always leads to the nearest unfound soul from where you stand (with a little steadiness so it does not
  flip-flop), along the island's walkable paths as before.
- **Users list shows the active first:** the owner's user list is ordered by who played most recently and most, so the people who only started once sink
  to the bottom; each row already shows the version and time played.

## 6.1 - A client of its own: title screen, light mode, SkyGlass Pack

*On GitHub this version comes right after 5.8.2. What 6.0 brought, the two editions legit and cheat, is in its section in
[CHANGELOG.md](https://github.com/Noxtryn/SkyGlass/blob/main/CHANGELOG.md). Coming from 5.8.2? Take the `-legit` or the `-cheat` jar for your
Minecraft version and remove the old one.*

**New film and website:** [noxtryn.github.io/SkyGlass](https://noxtryn.github.io/SkyGlass/)

- **A title and a pause menu of SkyGlass's own:** one pane of glass with Play Hypixel, your worlds, the servers, SkyGlass and the options; your name, and
  dark or light at the top. The buttons of other mods stay in it. Off: `Appearance > Menus`.
- **New picture behind the menus:** cut diamonds that turn slowly before a night sky, drawn sharp for every screen instead of a picture file. Your own
  picture (`config/skyglass/background.png`, `.jpg` or `.gif`) is one click away: `Appearance > Menus > Picture`.
- **Light mode:** `Appearance > Theme > Mode`, or the sun at the top of the menus. SkyGlass's windows and the menus become milk glass, in Glassy and in
  Classic. The HUD, chests, the chat and tooltips stay dark.
- **SOCKS5 proxy (cheat edition only):** the Proxy button at the top of the title screen opens a window for your proxies: IP:port, name and password, a
  switch and a test. Joining a server and the server list go through it; sign-in and skins do not. When the proxy fails the connection fails - it never
  goes around it. The password is kept unencrypted in a file of its own. A proxy does not protect from bans.
- **The menus' diamonds are alive:** each turns, sways and catches the light at its own pace, and they follow the mouse a little. With effects off they rest.
- **Pause menu:** Resource Packs and Mods stand where Advancements and Statistics were. Without Mod Menu, Statistics stays.
- **SkyGlass Pack instead of Aetherion:** `More > SkyGlass Pack` switches the pack in your resourcepacks folder on and off, uses its modern menu icons when it has
  them, and tells you when Catharsis is missing. SkyGlass no longer downloads a pack.
- **Wardrobe:** the figures fit into their cards again; the arms no longer cover the frame and the rarity bars.
- **Pictures of our own:** the Ghost area's blocks and the vacuum in your hand are newly drawn. Everything in the jar that comes from others is listed in
  `THIRD-PARTY-NOTICES.md`.
- **No more "Invalid path" in the log:** the licence of the Russo One font is now `russo_one_license.txt`. Minecraft allows no capital letters in
  resource paths and named the old file as an error at every resource reload. The font itself is unchanged.

## 6.0 - Two editions: cheat and legit

- **Two editions, and the file name says which:** `skyglass-6.0+mc26.2-cheat.jar` or `skyglass-6.0+mc26.2-legit.jar`, the same for 26.3 and 26.4. On
  Modrinth and CurseForge there is only the legit one.
- **Legit** draws nothing through walls and does nothing by itself. New in 6.0: it no longer has hold attack, refilling from the sacks, automatic party
  lines and answers (Diana, rare catches) and the second try of a warp on cooldown. Warps, party lines and refills you ask for yourself stay.
- **Cheat** has its ESP at once - the fifteen clicks on SkyGlass are gone. Every feature has its own switch, and streamer mode still keeps them in sight
  only. For 26.2 it also has AutoTools; 26.3 and 26.4 do not. Hypixel does not allow any of this.
- **Block ESP glows:** ores, gemstones, fossils, dungeon chests, levers and skulls, hives, bells and the metal detector's chest are outlined like the commission guide's
  blocks - one glowing contour per vein in its own colour instead of boxes. At most the 400 nearest ore blocks at a time.
- **Updating from 5.8 or older: by hand, once.** The files have new names and the release has no `.sha256` files any more, so an older SkyGlass does not
  find this version by itself. From 6.0 on the cheat edition updates itself again, checked against the SHA-256 GitHub names for each file.

## 5.8.2 - Co-op chat, sign-in and lighter glass

- **Co-op chat:** the glass chat has a Co-op tab; what you type there goes out with `/cc`. When a co-op member writes, a small light blue "New Coop Message" appears above the middle and a chime of its own plays. `Chat > Co-op message: title / sound` (both on by default).
- **Roles sign-in:** you stay signed in. The sign-in is kept for the week it is valid and comes back at the next start, already in the title screen; a failed try is repeated within minutes. Building with a service address that is not one now stops the build.
- **Inventory preview:** your figure has its true size again when a mod shrinks your player (ScaleMe); it no longer sits too low or loses its feet.
- **Less work per frame:** unchanged glass cards are drawn from a small cache, buffers are reused, and what lies outside the screen is skipped. The look is the same.

## 5.8.1 - The Rift and fixes

- **The Rift:** visit tracking, a guide with Enigma Soul search, puzzle helpers, highlights and combat alerts. Rift side quests, a Rift library, Puff and Bacte signals, glow, landing arcs, particle paths, a walking guide and a Bloodfiend phase clock. Three Mirrorverse routes and your own Timecharm gallery.
- **Glass Tab:** suggestions now include SkyHanni and Skyblocker command completions.
- **Mineshafts:** the exit is marked through walls.
- **Fairy souls:** a route in the style of SkyHanni.
- **Craft Item:** the crafting grid has a frame.
- **Enchantments:** stacking enchantments are styled like the normal tiers, with separate progress counters. Chroma names apply when shown and wrapped.
- **Health bar:** the red bar shows your SkyBlock health from the action bar again, not the vanilla hearts. Your maximum health is no longer reset when your level changes.
- **Frozen corpses:** the harp ping of the Organ Donor accessory is muted in the Glacite Mineshaft. `Mining > Mute the corpse ping` (on by default).
- **Diana:** while a spade and a Daedalus Blade or Axe are in your inventory in the Hub, only the Diana profit tracker shows, also during a pause. Combat no longer takes over the card.
- **Inventory preview:** your own name tag and health no longer sit on top of your player model in the inventory.
- **Metal detector:** a rewritten solver that also shows a best guess (gold) while the chest is not yet certain.
- The metal detector is no longer listed among the settings shared with other mods, as it is a soft cheat.

## 5.8 - Scoreboard and HUD refresh

- Full, Balanced and Compact now use aligned values, coloured headings and thin rules in Glassy and Classic. Long notes move below their values.
- HUD cards use neutral backgrounds without coloured title strips. Profit trackers keep item pictures alongside quantities and proceeds.
- Added a movable Mineshaft Pity HUD with progress and estimated time remaining.

## 5.7 - Hold attack

- Mining now has an optional Hold attack key. Press once to hold attack and again to release. Opening a menu, losing focus or changing worlds clears the hold. It never queues clicks.

## 5.6 - The Glacite Tunnels, the mineshafts and the Chocolate Factory

- **NPC list:** `H` (or `/sg npc`) opens a list of more than 500 NPCs on every public island
  with their island and their coordinates in white. Type to search; a click leads you there: on another island first, SkyGlass warps you to the
  island (one click, one `/warp`) and shows the way once you have arrived. `/sg npc <name>` does the same from the chat. The places come from the
  SkyHanni-REPO (MIT). With them the ways of `/sg goto` now follow real paths on all these islands, too.
- **Trophy fish and frogs leap again:** every catch jumps out of the water, shines and drops into your inventory, bigger by tier - now also with
  Effects on Minimal and without Moments. `Crimson Isle > Trophy fish > Trophy show` switches it off; so does Effects Off.
- **Talk to your Agent Pet with `B`:** the voice assistant had no key. Hold `B` and speak (change it under `Keys > Talk to the pet`). Switching
  Voice on gives it the key, unless `B` is already in use. The microphone is on only while you hold it.
- **Commission guide in the Glacite Tunnels - more exact, more real, faster:** it now takes the vein that is the shortest *walk* away, not the
  one nearest through the rock, and leads there along the tunnels' real paths. The line is there at once, also for veins far away: where none
  is loaded yet it leads to the nearest known place of the ore. A vein without a way to it is passed over, and who leaves the way (Etherwarp,
  a fall) gets a new one within half a second. Places from the SkyHanni-REPO (MIT).
- **Commission card - faster and more exact:** it reads the tab list up to ten times a second, learns more exactly what one block is worth,
  does not jump back when the tab list is behind, and shows a commission as done the moment the chat says so.
- **Cold clock by the real rules:** the time until -100 is measured from step to step instead of averaged over half a minute, runs down by the
  second, and knows that a Glacite Mineshaft gets a quarter colder every 150 seconds - so it no longer promises too much time in there.
- **The way to your mineshaft portal:** for the 30 seconds a portal you found is open, the path leads to it; then the commission guide goes on.
  A way you chose yourself stays. `Mining > Glacite Tunnels & Mineshafts > Path to the portal you found`.
- **The way through a mineshaft:** the path leads from corpse to corpse in the order that is the shortest round, passes over those whose key you
  do not have, and after the last one leads to the entrance - unless you carry an Ascension Rope. `Mining > Glacite Tunnels & Mineshafts`
  (a soft cheat, only while those are unlocked).
- **ALL CORPSES LOOTED** as a title, once, with the Glacite Powder that leaving pays. Needs Hypixel's Frozen Corpses widget in the tab list.
- **Your keys as you enter a mineshaft:** under its name stand your Tungsten and Umber Keys (in a Vanguard mineshaft your Skeleton Keys), and
  a word when you carry no Ascension Rope.
- **"Leave now +1,850 Glacite"** on the scoreboard: what leaving the mineshaft pays at this moment, from your scraps, corpses and cold.
- **Your mineshafts on the mining card:** how many this session and how long each took, the last one, scraps and the powder for leaving.
- **Your pickaxe ability at the crosshair:** a thin ring closes while it is on cooldown, and is green while the ability runs. How long yours takes
  is measured, so perks and drill parts are in it; a mineshaft makes it ready at once. `Mining > While you mine`.
- **Pickobulus preview:** while it is ready, a thin box shows the space it would hit and which ores are in it ("≈ Umber 23 · Citrine 9"). Walls
  hide it, and it throws nothing. Its exact shape is still being measured.
- **Break timer:** times are kept per tool and with or without Mining Speed Boost, and one block you started late no longer spoils them.
- **Chocolate Factory in the SkyBlock menu:** a button right above Storage opens it with one click.
- **Chocolate Factory helper:** every upgrade you can pay for is framed green, a star marks the one that pays for itself first (Coach Jackrabbit and
  the Time Tower count, too), and each shows its level. An upgrade's tooltip says what it brings, when it has paid for itself and when you can afford
  it. The card beside the menu now also has the prestige, the Hitman, your rank, caught strays and how soon the factory is full. A nearly full
  barn, a full Time Tower, a full Hitman and unclaimed milestones are framed. Titles say when the Time Tower ends or is full. Hoppity's Collection
  marks the rabbits you lack. Off unless you want them: a title for the next upgrade, and the keys 1 to 7 for the employees.
- **What a block adds to the mineshaft pity:** under the pity on the scoreboard stands "Umber here  +4 · 90 left" for the block in front of you -
  and near the end, how likely its own mineshaft is.
- **Fossil Excavator:** the solver knows your chisel's charges and warns when they cannot be enough; Glacite Powder you dug up shows its amount on the tile.
- **Excavations on the mining card:** digs, fossils, Glacite Powder, Fossil Essence and what it all was worth - and the best finds of corpses and
  excavations.
- **`/sg mineshafts`:** how often each mineshaft came, how long ago, and your corpses by kind, counted from now on.
- **Settings:** everything for the Glacite Tunnels and the mineshafts is now on one page of its own inside Mining.
- **Lighter in the tunnels and mineshafts:** portals and corpses are searched for only as often as needed.
- **Player card:** only your player, standing straight - no name or text above the head, no fire, outline or shadow.
- **Endermite nests in The End** (a soft cheat, only while those are unlocked): End Stone and Obsidian with Ender Node particles get a glow.
- **SkyForge and SkyAttribute have a new dashboard:** all pages as tabs, the next thing to do on top, and a search (`Ctrl+K`) that also finds pages.
- **Tabbing out no longer pauses:** leaving the game window never opens the pause menu any more. Minecraft's "pause on lost focus"
  (F3+P) is kept off by SkyGlass; Escape still opens the menu as before.
- **Arrows count down live:** Hypixel tells the quiver's count only now and then, so the card next to the hotbar lagged behind. Now
  every own shot takes one off at once; Hypixel's next number takes over again. The bait card counts straight from the Bait Sack (a cast
  or a catch does not always use a bait, so nothing is guessed).
- **Your Hypixel API key:** `/sg apikey <key>` (from developer.hypixel.net; `/sg apikey` shows how it goes, `/sg apikey clear` removes it).
  The key stays on your PC in its own file. With it SkyGlass reads your profile every 90 seconds in SkyBlock: what is in all your sacks,
  also the ones you never opened (what the game told in the last five minutes wins - the API is a little behind), and your Heart of the
  Mountain EXP. `/sg status` shows it too.
- **Hypixel Mod API first:** where it is installed, the island the server names now counts before the board and the tab list.
- **Smarter ways to waypoints - with Etherwarp, Aspect of the End and Void:** the way to a waypoint, a route's next point and every
  target of the navigator now fits what you carry in your hotbar. With an Etherwarp item SkyGlass looks for the quickest chain of warps,
  just as the warp works (the first block your look hits, with room on top); when it is clearly quicker than going there, it is shown
  instead: a band to each landing block, the next one framed green with "Etherwarp 1/3". With Aspect of the End / Void the way goes through
  the air, else on foot. The ways are drawn as the thick rainbow band of `/sg comm`.
  What the planner needs is measured while you play, not guessed: how long one Etherwarp takes you, your pace with Instant Transmission,
  your running speed, and from which eye height the warp is aimed (after each warp both heights are tried). Once the warps are shown they
  stay while they are not slower, so the way does not flip back and forth; below 60 FPS the search takes half the time per tick.
- **Guildford's races in the Dungeon Hub:** `Dungeons > Dungeon Hub` (off by default). Stand on the start plate and a line shows the
  next stretch of the way, with a box on the next point. Once the race runs, the action bar names it ("PRECURSOR RUINS RACE"), and only
  that race's way stays - also on the first stretch, which Giant Mushroom and Crystal Core share. Only a display - it moves nothing. Points from the SkyHanni-REPO (MIT), which has them only for the race without items and without the way back.
- **Rare Diana mobs:** the box, name, line and ring around a Minos Inquisitor, Sphinx, Manticore or King Minos now sit on the mob every
  frame instead of following it four times a second.
- **Chicken Race in Jerry's Workshop:** `Events > Jerry's Workshop` (off by default). The way for the Frozen Chicken talisman: a line
  along the next stretch, a box on the next point and above it the stretch you are on ("3 / 12"). Only a display - it moves nothing.
  The points come from a recording of the race, which is still missing: until then nothing is drawn.
- **King Talisman card:** `Mining > Dwarven Mines` (off by default). On the Dwarven Mines a card shows which Kings of the Royal Palace
  you have spoken to (kept per profile), today's King and, once the order is known, when the next King you still need comes. It goes away
  once the talisman is yours. The order is learned from what you see in the palace on whole SkyBlock days; names from SkyblockRepo (MIT).

## 5.5 - Minecraft 26.4, a modern look for the icons and your next goals

*On GitHub this version comes right after 5.3: what 5.4 brought (the HUD in the look of the scoreboard, the Classic windows) is in its section below.*

### New look and new extras

- **Classic scoreboard, redone:** in the Classic look the scoreboard is now one rounded, see-through field with a fine edge in your accent
  colour - the title in the middle, plain lines such as "Purse: 59,439,100" in the game's colours, the groups set apart by an empty line.
- **Menu icons in two styles:** `Visuals > SkyGlass Pack > Icon style` - *Classic* (the coloured tiles) or the new *Modern*: every icon drawn anew,
  only the symbol without a tile (Combat is a sword, Mining a pickaxe), in two tones of its colour with a fine dark edge, so it reads on light
  chests and dark glass alike. The Modern pictures are 512 x 512 in the pack (drawn at 2048).
- **Now playing:** a card with the song Spotify plays (or any player Windows knows) - cover, title, artist and a time line - without logging in.
  `/sg music play`, `next`, `prev`. Windows only; off until you turn it on (`HUD & Widgets > Equipment > Now playing`).
- **Discord status:** shows in Discord what you do in SkyBlock - two lines you choose (island, place, purse, your own text), the time since
  you joined and a "Get SkyGlass" button. `/sg discord text ...` sets your own line, `/sg discord app <id>` your own Discord application.
  Off by default; needs the Discord app on the same computer (Windows).

### Ironman

- **Collection goals:** open a collection's menu once and the item's tooltip says its next tier, how far it is (`Gemstone XII 4.3B/5B (86%)`)
  and what that tier unlocks; a recipe that a tier you have not reached yet unlocks says "locked until Gemstone III".
- **NPC money:** on Ironman, under the NPC price - "craft into Enchanted Diamond +25%" when an item is worth more crafted up first.
- **Minion tiers:** a minion's tooltip says what its next tier costs, with what you have of it.
- **Craft line:** an ingredient you have too few of shows how many you have.
- **SkyGlass AI knows your progress:** asked what to do next, what you can craft or about collections and minions, it reads your next
  collection tiers, everything you can craft or forge right now and which minions you can make - and combines it with SkyForge and SkyAttribute.

### Minecraft 26.4

- **SkyGlass for Minecraft 26.4:** a jar of its own (`skyglass-<version>+mc26.4.jar`) beside the ones for 26.2 and 26.3, with everything they have, SkyAttribute
  and SkyForge included. Your settings are the same in all three.
- **Item texts keep their lines:** Minecraft 26.4 wraps long lines in tooltips, which would tear SkyBlock's item descriptions apart. On Hypixel they stay as they
  are sent.
- **Typing in 26.3 and 26.4:** there Minecraft only passes on the letters you type when a window asks for them. SkyGlass's own text fields do now - the search of the
  settings, the AI chat, the item finder, the planner, the routes, the searches in storage, sacks and menus.

### Beside SkyHanni, Skyblocker and the others

- **SkyGlass asks once who shows what.** With another SkyBlock mod installed, dozens of things were on the screen twice - beside SkyHanni as it starts,
  more than forty. At the first start SkyGlass now says how many, and you choose: **only what you are missing** (nothing twice, SkyGlass shows the
  rest), **everything from SkyGlass**, or a list with one switch for each. Without another SkyBlock mod, or when nothing is there twice, it does not ask.
- **It looks at what is really on over there,** not only at which mod is installed: the settings files of SkyHanni, Skyblocker, SkyOcean, Custom
  Scoreboard, Feesh, SBO and Skysoft are read, never changed, and nothing of them leaves your computer. So SkyGlass keeps its scoreboard beside
  SkyHanni - unless you switched SkyHanni's own on.
- **When the other mod is gone, SkyGlass takes over:** what was left to it comes back by itself at the next start.
- Later in `/sg` under General, "Shown by two mods": the same window with everything the other mods show right now.
- **One possible clash less:** the colour of a menu's title can be changed by SkyGlass and by another mod at the same time (before, the second one to try
  would have stopped the game).

### Items

- **No more glow on item frames:** the rarity glow (unlocked soft cheats only) is for dropped items now; the items in frames on the walls do not light up any more.

### Slayer (SkyBlock 0.28)

- **The miniboss title is back:** Hypixel says "MINIBOSS! A ... spawned!" since 0.28; the title and the chat filter know the new line.
- **The session card shows beside the profit card:** before, it stepped back as long as the Slayer profit card was up - so the whole time you were slaying. With both on,
  the quest, the bosses and the level are on the session card, the drops and the costs on the profit card.
- **Sven Packmaster V** counts with its XP and its cost.

### Fishing

- **The bait beside the hotbar counts all of it:** since the Bait Sack took the Fishing Bag's place, the last hotbar slot shows one stack - 64. The card adds what your
  Bait Sack holds (as SkyGlass last saw it: open the sack once, the "[Sacks]" lines keep it current) and the loose bait in your inventory.
- **Two switches more:** the bite with its countdown and the titles for rare creatures can be switched off one by one (before only together with
  everything else that fishing announces).

### Health bars over mobs

- **Under the name, not on it:** the bar sat in the middle of the mob's name and covered it. It is under the name now, so Hypixel's "100/100❤" stays
  readable next to it.
- **A clear switch:** "Health numbers out of the name" is now "Hide Hypixel's health numbers" - off, the name keeps its numbers over the bar.

### Diana

- **Burrows in the new part of the Hub:** Hypixel's Hub update moved the Hub's east side (the colosseum is gone, a fairy forest reaches to x 203).
  SkyGlass still knew the old Hub: a burrow out there was not boxed, and the guess of the spade or the arrow went to a wrong block, without
  Mob or Treasure. The Hub's outline is the new one now (measured by SBO), and a burrow whose own particles come is shown wherever it is.
- **A wrong guess goes at once:** when the burrow itself shows up - a block or two off the spade's guess, or further along the arrow's line -
  its own box with its kind takes the guess's place, and the way leads there.

### Windows

- **Real glass in menus and the inventory:** without a texture pack Minecraft's light grey panel still lay under the glass card and shone through, with light titles
  on it that were hard to read. It is gone now: chests, SkyBlock's menus and your inventory look like the rest of SkyGlass.
- **The store edition's first question** (the online features) has the look of the other windows and the menu's picture behind it instead of black.

### Updates

- **Only a jar that starts:** the updater takes the file for your Minecraft version and looks into it before it goes in. A download that was still waiting when you
  moved to a newer Minecraft is not installed any more.

## 5.4 - The HUD in the look of the scoreboard

### The Classic theme's windows, modern

- **The settings in Classic are new:** flat and matte instead of Minecraft's grey buttons and black frames. The sidebar a step darker, its
  symbols in one colour; over the rows a head that stays, with the category large, its sentence, its main switch and the pages as words over
  a line; round switches, thin sliders, quiet fields, and only your accent has a colour. The text over the world - the HUD - stays as it was.
- **Every other window of SkyGlass in Classic the same way:** the planner, routes, items, recipes, leaderboards, roles, the AI chat, storage, wardrobe,
  equipment, the Auction House and the Bazaar, the chat rules and the mob list.
- **Smooth letters in Classic's windows too** ("SkyGlass's own letters"; the HUD keeps the game's), and the accent colour can be chosen there.
- **Smoother signs in both themes:** cross, tick, plus, arrows and the magnifier are drawn as lines, not as pixels.

### Mining

- **The Crystal Hollows map, new:** every place is the ground it covers and no longer a dot - Divan, City, Bal, Temple, Queen, Grotto, King,
  Corleone, Odawa, Dragon, each in its colour with its name on it. The four areas are in full colours with their names, the Nucleus is a disc in
  the middle, you are a clear arrow. Where a structure's blocks are loaded the map shows exactly what is built there, else its usual size; a
  big one nobody named yet is see-through with a question mark ("Queen?"); once its crystal is found it goes dark and gets a tick.
- **Structures from the chat:** "city 655 120 710" is enough now (before only "x: ... y: ... z: ..."), and the names players use count (city,
  bal, divan, temple). What you saw yourself is not moved by a chat line any more. `/sg ch city` shows the way.
- **`/sg goto jade`:** the way to an ore or gemstone of the Glacite Tunnels, along the tunnels to the nearest place it is mined at. The same
  once more leads to the next place; one you were at counts again after three minutes, when its gemstones are back. From anywhere else it
  offers the warp to the Base Camp and starts by itself once you are there. It knows every gemstone of the tunnels, Umber, Tungsten, Mithril
  and Titanium, with Tab for the names, and small slips are fine ("topas"). The AI can show these ways too.
- **All gemstones of the Glacite Tunnels in the ore & gemstone ESP:** Ruby, Amber, Amethyst, Jade, Sapphire and Topaz can be chosen there and
  for the mineshafts too, each with a switch of its own; the Crystal Hollows keep theirs.

### Money

- **One profit card, also in the inventory:** with the inventory open another, older card of the same thing came up - that one is gone. The card
  of what you are doing stays where it is, with the same numbers. Foraging, fighting and the mobs of the mines' commissions have theirs too
  now, and every card is there on every island.
- **This session or all time** (Money > Money Making Methods > Shows): with all time the card has everything that was ever counted for it, at once
  after a restart too, with the hours it took ("all time · 4h 44m"). What was counted before this version is in it. Ghosts and powder chests keep
  theirs as well. `/sg profit alltime` and `/sg profit session` switch.
- **What you sold stays counted:** items that left the sacks came off the card - a sale made the profit smaller. Now only what became something
  else does: the 80 Rough gemstones a sack presses into a Flawed one, or a craft's materials. What you take out of the sacks or put back into them
  is no gain either.

### The HUD in the look of the scoreboard

Every card of the HUD has what the scoreboard has now (Glassy): a head in its colour, a band over each part with its symbol and name, and every line
with its own symbol or picture, all names in one column. An activity has the same colour everywhere - mining cyan, fishing blue, slayer red. Classic keeps its
plain lines, with the parts a little apart and item names in their rarity's colour.

- **The profit cards** (mining, farming, fishing, foraging, combat, slayer, Zealots, ghosts, powder chests, Diana): the money big and gold with what it
  makes an hour under it, then the items - each in the colour of its rarity or gemstone, and tinted as far as it is of the whole profit, so one
  sees at once what brings the money -, then what belongs to the grind, then the way to the next goal.
- **The mining cards:** each commission is a band in the colour of what it asks for - Mithril green, Titanium silver, a gemstone its own -, green once it
  is done, in your accent colour with a target while the guide leads there. The Crystal Nucleus (the crystals, then what to do next), Scatha and
  worm farming and the fossil solver have the same build.
- **The farming cards:** the head, the big number and the bar in the colour of the crop you farm - wheat gold, cactus green, melon red -, the other crops in
  theirs. Pests, Jacob's contest, farming weight, visitors (who is there, then what they want), the composter and its menu, and Hoppity's Hunt.
- **The combat cards:** a slayer's boss has its head in its colour, its health across the whole card and below it what it does right now; the quest, your goal with its
  steps and the last drop each under a band. The End, the Crimson Isle's faction with today's quests, the Crown of Avarice. In the bestiary the line itself
  is the bar, gold when the next level is close - the card is shorter for it.
- **Fishing, foraging and hunting:** the fishing card (each creature in its colour, tinted as far as it is of all catches; what is around you under its own band), the
  trophy collection, foraging (the tree, your axe, what is going on around you), the Critter Safari with its four areas in four colours, the shards and the
  Hunting Box.
- **And everything else:** today's todos, what your sacks are worth, the panels beside the sacks and the accessory bag, a minion's next tier and the shops' values
  (beside a menu also in Classic, flat). FPS, ping, TPS and CPS, the way to somewhere, the waypoints, a power orb, the pet and the item pickup log each have
  a field in their colour.
- **The minibosses stand under the slayer's boss card,** also when you moved that one.

### Scoreboard

- **Clearer, with more colours (Glassy):** each category opens with a band in its own colour across the whole board, with its symbol and name -
  the wallet is gold, mining cyan, slayer red, the mayor lime, on every island the same. Every line has a symbol in the colour of its value, the
  purse is the biggest number, the date has the sun or the moon and the place a pin.
- **Two columns under one head:** a board too tall for one column goes on beside it, and the server's name stands over both.
- **In Classic** each category has its name over it, bold and in its colour; hints are grey.
- **Less work for the game:** the board is worked out a few times a second and only drawn in between.

### Ways

- **A long way along an island's paths is one line now:** to the goal and not only to the next corner, with the box and the name at the goal
  and the whole distance at the top. Who leaves it - another tunnel, a fall, a teleport - gets a new one from there. That is also the way to
  Trevor's animals, to the Spider's Den relics, to the Crystal Nucleus and of `/sg area`.

### Switches that did nothing

Some features hung on the lock of the soft cheats although they are none. They work without it now, in the store edition too:

- **The Garden's plot borders**, and the infested plots with their border and number - those have a switch of their own (Farming > Pests).
- **The fishing rings:** how far a rare creature's loot share reaches, and your Totem of Corruption.
- **"Titanium next to you"** in the store edition.
- **The store edition starts with the ghosts as Hypixel shows them;** a look can be chosen as before.

## 5.3 - Two themes, the Garden, and everything you own

### Two themes: Glassy and Classic

One switch (Appearance > Look > Theme) changes everything SkyGlass draws: the HUD cards, the scoreboard, the bars, the titles, the chat, the
settings and every other window. It takes effect at once, in both directions.

- **Glassy, made new:** dark smoked glass like an instrument. The light falls in from the top left, the edges are one screen pixel fine
  with a dark line around them, the corners are tighter. Titles are white over a line in the card's colour that runs out into a fine scale.
  Progress is a row of small cells - the last one glows -, health, mana and experience have marks at every tenth. Names are quieter than
  their values. Switches, sliders, fields and buttons of the settings are made the same way.
- **Classic, new:** plain, as the SkyBlock mods have looked for years. The game's own letters with their shadow, "name: value" in the game's
  colours, the items of the game as icons, no cards behind the HUD - or a flat dark one ("Dark background behind the HUD"). The
  settings and all windows are dark boxes with Minecraft's grey buttons. Nothing moves or glows, and Minecraft's own hotbar, chests,
  tooltips, buttons and boss bars stay Minecraft's.
- **Letters of its own** (Glassy; "SkyGlass's own letters"): the HUD and SkyGlass's windows are written in smooth letters instead of
  pixels, whatever resource pack you use - Russo One by Jovanny Lemonad (SIL Open Font License 1.1, licence beside it). Minecraft's other
  texts stay as they are. Off: the game's font, or your resource pack's.
- **Every card of the HUD in both:** also the ones that were drawn their own way. Fishing is one of the common cards now - your catches big, how many
  an hour, and the last twenty minutes as a small chart; the pet has its way to the next level as a ring of cells (in Classic: its head, "Lvl 87
  45.2%" and the item it holds); trophies, the Crystal Hollows map, a slayer's boss and the minibosses, the break timer, the AI pet's bubble.
- **One kind of window:** the settings, the planner, routes, items, leaderboards, roles, the AI chat, storage, wardrobe and equipment now
  stand on the same ground, with the same tabs, fields and buttons, in both themes.

### Item list - what you own

- **The item list shows what you own** (O, `/sg items [words]`, or Items > Storage & Sets): an item search dashboard - your backpacks
  and Ender Chest, inventory, wardrobe, Pets menu, sacks, the chests on your own island and your museum. The places on the left, the
  search (name, lore and SkyBlock id), the skill (Combat, Mining, Farming ...) and the sort (amount, value, rarity, name, up or down)
  at the top, a grid of your items with their amounts. Alike items (materials) stand once with their total. The layout and the
  behaviour follow StorageLens's item search, drawn in SkyGlass's glass; the code is SkyGlass's own.
- **Where it lies:** the tooltip lists the places ("Backpack 5, slot 3", "Wardrobe #7 — Boots", "Island double chest at ...", "Museum
  Combat"). A click opens the place; with more than one, a choice of the places first - each with its amount and when it was seen -
  and "Show all" lights every chest that holds it.
- **It takes you there:** a backpack or Ender Chest page, the wardrobe, the Pets menu, the sacks, the museum (`/warp museum`) or your
  inventory opens; for chests on your island a walkable way in the navigator's rainbow leads to the nearest, and each chest glows in
  the rainbow, filled, until you open it. Wherever the item shows, its slot wears the rainbow until it is in your inventory ("Got it").
  `/sg find stop` ends it.
- **What it learns by itself:** each chest you open on your own island, each page of the Pets menu and each museum section you open -
  kept per profile like the backpacks; a chest that is gone is forgotten. Every SkyBlock item with its recipe is now `/sg recipes`.

### Farming

What farmers know from SkyHanni, in SkyGlass's own code and with its own icons. The game's words are from recorded menus, logs and the
SkyHanni-REPO (MIT).

- **Farming icons of our own:** every crop, pests, visitors, contests, sprays ... drawn for SkyGlass - on the cards, and small on your
  farming tools (the crop each one is for), in the hotbar and in menus.
- **Keys while you farm** (Farming > Keys while you farm): with a farming tool in your hand on the Garden, keys of your choice - mouse
  buttons too - break, use, walk, jump and sneak instead of your usual ones. One press stays one press; your Minecraft key settings are
  not touched.
- **When to change your loadout:** a title when the pest cooldown is down to the seconds you choose ("SWITCH", to Pest), and one when the
  pests are there ("SWITCH", back to Farming). Pick your two loadouts from your own list (open the Loadouts menu once); which one you wear
  is read from the game. You change it yourself. Titles of the Garden no longer wipe each other out: this one waits until you have read
  where the pests came, and the one for the cooldown keeps quiet when both would come at once.
- **Cards for the Garden**, each with its own switch and place - what a card shows leaves the scoreboard:
  - **Crop milestone:** the crop in your hand - its tier, how far to the next one, the crops and the time left at your rate, crops per
    minute, the time to the last tier, your Farming Fortune with the crop's own, the tool's level (and when it needs an Overclock), the
    blocks you broke today, and your other crops by the time to their next tier. Past tier 46 it goes on ("46 +12").
  - **Pests:** alive and where, the cooldown as a bar, your loadout, the fortune for killed pests, the last ones, spray, vinyl, traps.
  - **Jacob's contest:** ten minutes before and while one runs - its time, its crops (the bonus crop green) and how fast you farm them. The
    crops come from Jacob's menu or the SkyBlock calendar's months, opened once.
  - **Visitors** and **Composter** (off at first): the next visitor, who waits and which crop they want, what they ask for against what
    you have; organic matter, fuel and the time left.
- **Farming card:** the seconds of a Crop Fever (a title when it starts); without the milestone card also fortune, tool level and today's
  blocks. `/sg farm today`, `week`, `month` and `all` say how much you broke and how long.
- **The farming card showed a wrong number from a million crops an hour on:** 1,240,800 read "1,240,8", its last digits cut off. It says
  1.24M now, and on no card a big number loses digits any more.
- **Farming weight per hour** on the milestone card: what you farm in the number farmers compare, by Elite's own formula
  (farming-weight, MIT) - worked out on your computer, nobody is asked. Your total, your rank and Elite's leaderboards need their site and
  their permission for a public mod; until they have given it, no public edition asks them.
- **Rare crops** of the session (Cropie, Squash, Fermento, Dung ...) under the milestone card.
- **Title before the end of a lane:** learned from your own walking, from the second lane on. A halt on the way is no end.
- **A spray is over** - a title, for every plot you stood on. **A personal best in a contest** - what you collected, how much more than
  before, the fortune it gives.
- **Visitors:** on Accept Offer also how long you would farm what is missing, at your own rate.
- **Guards and chat:** with a fishing rod in your hand nothing is broken on the Garden; the lines of pests that spawned and of Kernels
  can be hidden.
- **One pest alone counts now:** "A Pest has appeared in Plot - 5!" was not recognised (no title, no time), and neither were pests in the
  barn.

### Spider's Den

- **Spider's Den - a page of its own** (Islands & Skills, with its own icon): Arachne, the Broodmother and the hidden relics in one
  place; the Broodmother titles moved there from Notifications.
- **Arachne on the scoreboard:** the callings on her altar ("Callings 3/4"), the seconds until she comes after the fourth calling or a
  crystal (following her own lines, so a late line moves the count), the fight's time, and for a minute how long the kill took. A title
  when she comes. Read from her chat lines as the game sends them.
- **Arachne's lines out of the chat** while you are elsewhere in the Den (more than 60 blocks from her altar, not in her Sanctuary).
- **Glow on Arachne** (red), her brood (orange) and her keepers (violet) - a soft cheat, like every glow.
- **Broodmother:** a title when the tab list says she is imminent (time to go up), besides the one when she spawned; her line on the
  scoreboard in the stage's colour (alive red, imminent yellow, slain grey).
- **Relic guide** (`/sg relics`, or the button on the page): a box over every one of the 28 hidden relics you have not found and the way
  along the Den's paths to the nearest; the scoreboard counts what is left. A relic counts as found when you click its head (one found
  before is marked when you click it once more); `/sg relics reset` for another profile. The relics' places and the Den's paths are the
  SkyHanni-REPO's island graph (MIT, licence beside it).
- The Spider's Den's places (Arachne's Sanctuary, her altar, the Broodmother's spawn, the warps, the NPCs) can be navigated to along
  its paths, like the mining islands' places.

### AI service

- **One number a day for all three AIs:** SkyGlass AI, SkyAttribute and SkyForge share one count of questions per account and day -
  SkyAttribute's and SkyForge's plan questions count with the chat. By role: 2 for new players (and without signing in), 5 for Members,
  then 7, 9, 11, 13 and 15 for the best role (Mythic); Friend and Owner without a limit.

### Faster

- Rings on the HUD (the bite ring, the trophies' dots) are drawn as one piece instead of up to ninety.

### Galatea

- **Mob ESP in each mob's own colour:** on Galatea every mob glows in the colour it shows most - its texture's pixels sorted into
  colour groups, the biggest wins, exactly its colour (a mob 80 % red glows in that red, not green). Read from the resource packs in
  use, once per texture.

### Combat

- **Your orb ran out:** when your power orb or lantern despawns ("Your Overflux Power Orb despawned."), a title says so - place the
  next one (Combat, with the power orb card).
- **RNG Meter - no drop chosen:** when a slayer quest ends and the RNG Meter only stores your XP ("RNG Meter - 1,234 Stored XP"), a
  title once a session: no drop is chosen.
- **Endstone Protector:** a title when the ground begins to shake - it rises about 20 seconds later - or, if you came later, when it
  has risen (with the dragon titles, The End).

### Removed

- **Fishing session recap:** the card that slid in after fishing (catches, per hour, best streak ...) is gone, with its setting.

### Fixed

- **Lasso - REEL hardly ever showed:** the bar under the crosshair was there, the big REEL and its sound mostly not. Hypixel's REEL tag
  stands over the same mob as the bar, and the lasso HUD took the nearer of the two tags - mostly the bar. REEL now always wins over your
  mob's bar (also with marks around it, "REEL!").

### Menus

- **Shops - what you can pay for:** in an NPC shop (and the Bits and essence shops) an offer you can pay for right now gets a green
  frame, and its tooltip says what you have of each cost - items from your inventory and sacks, coins from your purse, bits, and the
  essence the shop itself names. For Ironman, where everything comes from your own stock.
- **Wardrobe - what a set is worth:** a set card's tooltip adds the value of the whole set.
- **SkyBlock Guide - how far each task is** (`/skyblockxp`, and the Tasks pages behind "Ways to Level Up"): every task and category
  shows its percent on its icon (grey at 0, gold on the way), a green tick when it is done, and an open task that says nothing about
  how far you are (a pet milestone, say) gets a gold frame. The stages at the top of a guide page show theirs too.
- **Tab widgets** (`/widget`): a widget that is on gets a green frame, one that is off a red one. A small dot in the accent colour marks
  the widgets SkyGlass reads (powder, forges, pickaxe ability ...), and their tooltip says so - "switch it on" when one is off. What
  SkyGlass reads is what its features asked the tab list for in this session.
- **Quick crafting:** in Craft Item an item that is seldom quick crafted - armour, weapons, accessories - gets an amber frame in its
  quick crafting slot and is not crafted by a plain click; Ctrl + click crafts it. The items that are often quick crafted (enchanted
  materials, planks ...) stay free - the SkyHanni-REPO's list (MIT, licence beside it).
- **Composter - its numbers:** in Composter Upgrades each upgrade's level, and in the Composter the Organic Matter and the Fuel stand on their meters ("480", "137k") - red while
  there is less than the composter needs to start (3,000 and 1,500, as its own text says) - and Collect Compost shows the compost you
  can take.
- **Crop Milestones and Crop Upgrades - the tier as a number:** each crop shows its tier on its icon ("46", "9") - green at the last
  tier, gold on the way.
- **Configure Plots - plots with pests:** a plot with pests gets a red frame and their count on its icon; right-click it to go there.
- **SkyMart - copper counts:** the shops' green frame and "You have" now know copper (from the Garden's scoreboard) - before, a copper
  cost stood in the tooltip like an unknown item.
- **Jacob - the next contests in your time:** in Jacob's Farming Contests each upcoming contest ("Summer 4th") gets the real time it
  starts and how long until then ("17:35 (in 25m)"), or "now" while it runs.
- **Attribute Menu - levels on the icons:** each attribute shows its level (green at 10); one you switched off gets a red frame.
- **Hunting Box - your shards on their icons:** how many of each shard you own (grey when its attribute is maxed or it cannot be
  syphoned); a shard you own enough of for its attribute's next level gets a green frame.

### Scoreboard

- **Your own skill goal:** `/sg goal farming 30` puts it on the scoreboard - "Farming 30 · 1.2M XP" still to go and, while you train
  that skill, the time it takes at your rate; green once it is reached; `/sg goal farming off` clears it (a slayer's goal is set with the
  same command: `/sg goal <item>`). What you have comes from Your Skills
  (open `/skills` once) and from the skill line in the action bar, kept per profile. The XP each level needs is the NEU-REPO's
  (`constants/leveling.json`, MIT, licence beside it).

### Chat

- **Experiment rewards in one line:** "You claimed the Chronomatron rewards!" and the other claims become one line that grows while you
  claim - "Experiment rewards claimed: Chronomatron · Ultrasequencer · Superpairs" (Chat > Compacting).
- **Bits available:** open the Booster Cookie menu once and the scoreboard shows the bits you can still farm, counted down with every
  bit you gain; a title when none are left, and a Booster Cookie's tooltip says how many bits it adds ("+9,120 Bits available").
- **Skills at level 0:** a skill you have not started yet (Alchemy, say) wears its SkyGlass icon and a 0 in the Your Skills menu like
  every other skill - its button has no level in its name, so the lore ("Progress to Level I") says it is one.

## 5.2 - New settings and the shards you need

The settings are sorted anew: seven sections, tabs for the big categories and a card for every page. Beside the Attribute Menu a
list of the shards you still need asks SkyAttribute how to get each one. And much more for the Garden, slayers, Diana, mining, fishing,
menus and storage.

### Settings

- **Settings - sorted anew and a new look:** seven clear sections (SkyGlass · Items & Money · Islands & Skills · Tools · AI · You · More). Big categories show their pages as tabs: Appearance (Look · Visuals · Performance), HUD (HUD & Widgets · Scoreboard · Tab List), Items (Menus · Tooltips · Items · Storage & Sets), Navigation (with Waypoints), Roles (with Chroma). Notifications is a category of its own with its own icon, Events sits with the islands, and Diana has a page of its own in Events (burrows, rare mobs, chat and sound, warps, party). No page is longer than 60 rows any more. Every page opens with a card in its category's colour - icon, title, what it is for, and on islands and skills the main switch with how many features are on; group headings have a dot in that colour, soft cheats a small orange "ESP", and links to sub pages say how many of their features are on. The window is a little larger.

### Shards and SkyAttribute

- **Attribute Menu - the shards you still need:** beside the Attribute Menu, a list as big as the menu. "Level up": every shard you have that is not maxed, with "+4" for what its next level still needs (green "Syphon" when you have enough) and how many it takes to level 10; "Missing": the shards you never had, with where to get them. The numbers come from SkyAttribute (inside SkyGlass: it remembers each profile's shards - the counts from the Hunting Box, the levels from the Attribute Menu); without it, the levels of the pages you open. A click on a line (its "?") opens SkyAttribute on that shard and asks its AI "Wie bekomme ich diesen Shard: …?". The Hunting Box stays clear: its old value card only shows while this list is off (and it reads the game's "Syphon 1 more to level up!" now).
- **SkyAttribute 1.0.0-rc.15 (inside SkyGlass) - a smarter answer to "how do I get this shard":** first where you stand (how many you have, the level, what the next level and level 10 still need - or that you can syphon now), then what your stock already fuses into it, where to catch it, the fusions that make it (yours first, then the cheapest) and the cheapest way to the next level. Never Bazaar, Auction House or trading - it all works on Ironman; the online chat is told so too.

### Garden

- **Garden pests, traps, composter:** a title when pests spawn ("3 in plot 1") and the scoreboard says how long ago; a title a few seconds before the pest cooldown ends (10 s, adjustable); a title when a pest trap is full or has no bait; a title when the composter has under five minutes left. The pest ESP shows the pest your vacuum's vinyl calls in purple and the pests of the running contest's crop in gold. The vacuum shows the pests in its bag as a number on its slot. New switch, off unless chosen: a slower mouse while you hold a farming tool on the Garden (Farming > Mouse speed).
- **Garden milestones and Jacob:** while you farm, the scoreboard's crop milestone bar says how long the next tier takes at your rate, and a title comes five seconds before it. After Jacob's contest one title says how many blocks you broke in it and your blocks per second. Visitors' names stand in their rarity's colour (scoreboard, arrival title). **/sg farm 5000 wheat** answers what that is worth, how long it takes at your rate and where it takes your milestone; **/sg farm 1h wheat** what an hour brings. The milestone tiers and the visitors' rarities are the SkyHanni-REPO's (MIT).
- **Garden visitors:** the scoreboard shows when the next visitor comes ("Queue full" in yellow when no more fit), and a title says when the queue fills up while you are there. A **shopping list** under your visitors on the scoreboard adds up what they ask for - read when you open a visitor's menu - with what you have (green when it is there); a visitor that is done or gone leaves it. In a visitor's menu the offer card also says the **coins per Garden XP**, and the sack key ("Missing ingredient from the sacks") over "Accept Offer" fetches the first item your inventory lacks. A visitor's thanks - OFFER ACCEPTED and the reward lines - is **one line** in the chat; hovering it shows the whole block.

### Slayer and combat

- **Slayer - miniboss bars:** every miniboss near you gets a bar at the top, under the boss card: its name, its health and a bar (green, yellow below half, red below a quarter); the three nearest at most.
- **Slayer - a quest you leave alone goes away:** five minutes without a kill, the boss or a new quest, the quest leaves the scoreboard and the session card goes; the next kill brings both back.
- **Slayer:** while a quest runs, items on the ground show their name and worth over them (only in sight). After a boss (slain or failed) a short line names the key that calls Maddox - pick it under Keys ("Call Maddox"; it sends /call maddox). New switches, off unless chosen: the sounds of your boss fight off (Blaze, Spider, Wolf, Enderman, Zombie), no enderman particles in the End, cheap drop lines (a plain RARE DROP under 100k) out of the chat while a quest runs.
- **Health bars over mobs:** every mob whose name shows its health ("100/100❤") gets a thin bar under its name - green, yellow below half, red below a quarter. Only mobs in sight (walls hide the bar like the name), up to 24 blocks (adjustable), at most the 40 nearest. On its own switch the "100/100❤" leaves the name.
- **Quiver warning:** a short bold line when your arrows go below 50, below 10 and when the quiver is empty (read from the quiver item in the last hotbar slot).
- **Hand swings on right-click abilities** (Hyperion, Pickonimbus ...) - only the picture on your screen, nothing more is sent.

### Mining, fishing and events

- **Mining:** in a new Glacite Mineshaft the scoreboard counts down until its entrance caves in (62 seconds after you are sent - measured in 116 shafts). A Fossil Excavator dig is one chat line: its rewards, what they are worth minus the Suspicious Scrap, and the digs of this game with their net (with "Reward blocks in one line").
- **Fishing:** a title when you fish with another bait, a warning when your bait runs out (read from the last hotbar slot while you hold a rod). The Golden Fish row says how often it escaped weakened. A title when you cocoon a sea creature. A scoreboard row with the other players and bobbers within 30 blocks (Legion, Bobbin' Time). While you fish, what lies on the ground shows its name and worth (only in sight).
- **Trevor:** on the Farming Islands the scoreboard counts Trevor's hunts of this session - hunts, pelts and pelts an hour, and the animals by rarity. A key of yours calls Trevor (Keys: "Call Trevor").
- **Calendar and Diana:** the event reminders can also come some minutes earlier (Events > Reminders: "And this many minutes before") and with a short sound. Using the spade with another pet than a Griffin gives one warning (the pet from the tab list).
- **Hoppity:** a title when Hoppity calls you; on its own switch the Chocolate Factory's upgrade lines leave the chat (rabbits promoted, chocolate per click, barn capacity).
- **The End:** a Zealot Bruiser glows in a colour of its own (orange-red), apart from the rainbow Zealots and the gold special one.

### Items, menus and storage

- **Storage overlay - one cache per profile:** every SkyBlock profile keeps its own backpacks, Ender Chest pages, wardrobe and loadouts, shown as they were when you closed them or last saw them on that profile. Switching profiles - also in the same game - shows the other profile's pages at once. (The old cache of a whole account mixed the profiles and is no longer read: each profile fills as you open its pages.)
- **Trading helpers (one switch, off on Ironman):** in Create BIN Auction the item's lowest BIN minus one coin is copied when you put it in - paste it into the price. On a Bazaar product "Buy Instantly" says how many your purse buys and what a buy order would cost instead, "Sell Instantly" what a sell offer would bring instead. In a trade each side's worth stands beside its name. A key of yours (Keys: "Search the item in the Bazaar or AH") over an item looks it up with /bz, or /ahs when the Bazaar does not sell it.
- **Guards against the wrong click:** an item worth far more on the market than the shop pays is no longer sold to an NPC by a plain click - it gets an amber frame, and Ctrl + click sells it anyway. Items that do not belong in a menu are dimmed (an accessory bag takes accessories only; an auction no soulbound item). Bottle of Jyrre, Dark Cacao Truffle, Discrite, Moby Duck and a filled Rosewater Flask need a second right click before they are used. A right click with a pickaxe on your own island fires no ability, and a fishing rod breaks no crop in the Garden. Each guard has its switch under Inventory & Items; a guard only ever holds a click back.
- **Lock a hotbar slot:** Ctrl + L over a hotbar slot locks the slot itself - whatever lies in it cannot be thrown away or sold. The item lock now also holds in "Create Auction".
- **Progress menus as a pipe:** Bestiary Milestones, SkyBlock Leveling and the levels of a skill or a collection are drawn like the Heart of the Mountain - one pipe from step to step, green liquid where you are, red where you are not yet; the number stays on top. Their panes no longer wear SkyGlass icons, only the main buttons do (Inventory & Items > In every menu).
- **Numbers in more menus** (with "Level numbers on items"): in the **Bestiary** every family shows its tier on its icon - green when it is maxed, a grey 0 before the first tier - an area shows how many of its families you have completed, and the milestone stands on its icon. In **SkyBlock Leveling** every level's pane shows its level (green: reached, gold: the next one, purple: the next milestone). The **Stats Tuning** item shows the tuning points you have not spent yet, in the Thaumaturgy menu too.
- **Bestiary menu - kills in the tooltip:** a family's tooltip says how many kills are left to the next tier and to the last one.
- **More in tooltips** (Items > Tooltips > Details, each on its own switch): a **Personal Compactor / Deletor** lists the items set in it (a Deletor also says whether it is on); a **dyed armour piece** shows its colour as a hex code with a square in that colour; an item that **grows while you hold it** (Moby-Duck) says how long you have held it and about how long until it evolves; a **trophy fish** says how many Magmafish its fillet gives and what they are worth (the fillet table is the SkyHanni-REPO's, MIT).
- **Focus key:** while it is held, a tooltip shows only the item's name. No key until you pick one under Keys ("Tooltips: only the name while held").
- **Enchantment colours:** the highest level shimmers (or is pink), every lower level is gold, ultimate enchantments are pink and bold.
- **Sacks - full items:** in a sack's menu an item that is full gets a red frame. Hypixel rounds the limit ("20.2k"), so the frame comes at the lowest number that limit can stand for.
- **Empty panes do nothing when clicked:** a click on a menu's nameless glass pane is not sent.
- **"/bp -" and "/ec -"** open the backpack or Ender Chest page you had open last.
- **Experiments:** in the Ultrasequencer and the Chronomatron the wrong click is not sent (Ctrl + click sends it anyway).

### Chat

- **Chat rules:** your chat rules as a window (Chat > Your chat rules): a text or /regex/, and what happens - hide, **gray**, title, **action bar**, sound or replace - everywhere or only on the island you are on (also /sg rule gray | actionbar ...). New switches: slayer minibosses and kill heal out of the chat, other players' deaths only when near you, the [Sacks] lines on their own switch, long coin numbers short (1,234,567 coins - 1.23M coins). A key to peek at the chat while held. /pt, /pw, /pk, /pp for the party; /sg calc 1.2m*3; /bz and /ahs suggest every item of their market. A warp of yours that the server refuses for its cooldown is sent again once the wait is over. A SkyBlock XP gain stands a few seconds on the scoreboard.

### Routes

- **Record a route while you play it:** a key adds the block you stand on as the next waypoint, another one takes the last one back, and every warp adds one by itself (switch under Waypoints). Recording goes into a new route of your library, or into the one you are editing ("Record" in the editor); the waypoints so far show in the world, numbered. Keys under Keys: record on / off, add, take back.
- **Route keys:** next waypoint, previous waypoint and stop, without opening the window.

### Screen

- **Real time on the scoreboard** (Lines > Top > Real time).
- **Fullbright strength:** a slider from 10 to 100 %.

### AI service

- **AI service - protected against draining:** the service behind SkyGlass AI, SkyAttribute and SkyForge now keeps daily budgets in dollars (everyone, players who are not signed in, one internet address) and brakes floods; your SkyGlass sign-in now also goes along with the pet's voice and reading aloud and with SkyAttribute's and SkyForge's questions, so they count as yours and never as a guest's. When a budget is spent, SkyGlass AI says which one ("The AI's budget for today is used up", "...for players who are not signed in", "...your connection") instead of a general limit.

### Fixed

- **Fixed - gray enchantments:** on an account whose Enchanting level is too low for some enchantments, Hypixel writes those gray - and one of them at the start of a line left the whole line without SkyGlass's colours, so the list looked gray. Every enchantment has its colour again, also the ones that do not work for you yet.
- **Fixed - slayer "BOSS" without a boss:** the "Spawned by: you" tag is not only over your slayer boss - Diana's mythological mobs (a Harpy) and what you hunt with a Black Hole carry it too, and were taken for your boss: a "BOSS" title without one, a red glow on them, and the real boss's title was then held back for a while. Now only a stack whose own name is a slayer boss counts, the title comes once from the game's "SLAYER BOSS!" line (or the board), and in a crowd the boss card stays on the boss instead of jumping to a mob beside it.
- **Fixed - crops per hour on the farming card:** Hypixel's tools no longer write "Counter:" - the count is now read from the tool itself, so crops per hour and coins per hour work again with every farming tool (also Sunflower and Wild Rose).
- **Fixed - Efficiency twice:** on tools the game wrote Efficiency once more above the item's own enchantments (Hypixel gives tools a real one and does not hide it). That line is gone.
- **Fixed - trading:** a trade with a player holds nothing back any more - a Co-op Soulbound item can go to your co-op again, and locked items and the items in a locked hotbar slot can be traded. Only an item bound to you alone ("Soulbound") is dimmed there; the game refuses it anyway.
- **Fixed - boss alerts without a boss:** where the scoreboard hides the quest, SkyGlass counts it on from your combat XP - which Wisdom makes larger, so the count reached the end too early and called "BOSS" with no boss there. Now only the game's own "Slay the boss!" does that, and "boss soon" never comes from the count. A miniboss tag near you no longer calls "MINI-BOSS" (it was as often another player's); your own come from the chat line as before.

## 5.1 - The routes dashboard

Waypoints and routes are one window now, with cards that move, the real way drawn in the world and a HUD card that thinks along.
Minecraft 26.3 is level with 26.2, and the jar is a megabyte smaller.

### Routes

- **Routes dashboard:** `/sg wp` is one window now, with a sidebar - Active, Library, Catalog, Editor. Routes are cards: a banner in the colour of the route's material with the game's own block for it, then title, author, points and the length of the way. "Active" shows the route you follow large, with its points from above and where you are. The editor is part of the window: a route's settings and its points side by side, changed in place. Everything the old window did is still there (start, stop, skip, paste, copy, mark a spot, reorder, sort).
- **Moving banners:** the banner of a route card is a small live scene for its material - facets and glints for gemstones, glittering specks for ores, falling leaves for wood, snow for ice, embers for the Crimson Isle - with a band of light that crosses now and then, and the item floats. With Effects on Minimal only the card under the mouse moves, with Full all of them, with Off none; "Motion" in the window switches it.
- **The technical path:** a route no longer draws a line through the rock. To the next waypoint it shows the way as it is: a solid line with running arrows where you can walk it, a dashed straight line where the block lies open to your eye (warp or fly), and a dotted line up to the first block in the way where neither works - that block is framed. Marks every ten blocks say how far it still is; the waypoint is a thin frame, a ring as wide as the route's reach, and a pillar. Only a drawing: SkyGlass does not walk, aim or click. Switch under Waypoints.
- **A route card that thinks along:** the route's HUD card is a small pill while you are in rhythm - a ring that fills with the route, an arrow in it that points at the next waypoint, the distance and the lap's time. When the next waypoint is far or you reached none for a while it grows: the waypoint's name, the distance large, and "Back to the route" once you have left it. It lights up for a moment when you reach a waypoint, and steps aside while a menu is open. Laps are timed from the waypoint you began at.
- **Routes are followed the way you walk them:** you join at the waypoint next to you and go on the way you face - walk a loop the other way and it turns round, also later (two waypoints behind you in a row). A route whose places have no order (relics, bee hives) leads you to the nearest one you have not been to; this is found out by itself, and the editor's "Order" says it for a route. A waypoint behind a wall no longer counts as reached. After a warp or a death you go on where you are, and while you are on another island the route and its lap wait. The window shows the lap's time, the last, the best and the average lap, and about how long this one still takes.
- **A shorter order:** "Shorter order" in the editor saves a copy of a route with the same waypoints and less way between them, and says how much - the route itself stays as it is.
- **Route catalog:** "Island" keeps the list to the island you are on. A click on a row tells you what is in the route before you install it - how many routes and points, the length of the way, and what its author wrote. Installed routes show who made them. Routes you installed that are newer in the catalog stand on top as "Update"; installing one replaces your old copy. SkyGlass AI can start a saved route and install one and start it in one go.
- **Catalog:** the chosen route also says how far its waypoints lie apart ("made for a teleport item" or "walkable") and whether it is for the island you are on. SkyGlass AI can describe a route and compare two.

### Everything else

- **Minecraft 26.3:** the hand's place and size (General > Visuals > Hand) work there too now - 26.3 is level with 26.2.
- **HotM and HotF pipes:** a pipe that goes on above or below the window ends open at the edge, once you have scrolled past that tier.
- **SkyGlass Icons:** four more buttons have their icon - "Pickup All" in the sacks, "Filter" in the gemstones sack, "Calendar", and the Accessory Bag shortcut in Thaumaturgy. The bank's first menu is checked against the game.
- **Smaller and steadier:** the jar is about a megabyte smaller - its pictures are packed tighter without a pixel changed, and one texture that was in it twice is in it once. A route's way on foot is no longer searched again every five seconds where there is none (warp routes).
- **Fixed:** catalog routes for a mineshaft or for several islands could not be started ("Unknown island").


## 5.0 - Markets, SkyGlass Icons, an AI that works the mod

The biggest SkyGlass so far - and the first one that also comes to Modrinth and CurseForge (as the store edition, without ESP).

**The short version**

- **Markets rebuilt:** the Auction House and the Bazaar as glass windows, with the price under every offer and a search that remembers.
- **SkyGlass Icons:** more than 120 menu icons as their own resource pack, and the diamond in your hotbar.
- **SkyGlass AI** shows every step, reads your profile and works the mod for you - each change with Undo.
- **Money making:** one card for what you grind right now, with coins per hour and your own goal.
- **Crimson Isle:** reputation and daily quests, tracked by themselves.
- **Storage, wardrobe and equipment** redrawn in finer glass; HUD cards stay exactly where you put them.
- **Minecraft 26.3** is supported beside 26.2 (new, and not played much yet).

### Markets

- **Search overlay:** empty, it lists your last 8 searches of that market exactly as you sent them (also a word like "divan", before only whole item names) - the Auction House and the Bazaar each have their own list; a right click or Del removes one. New: "Keep the previous search".
- **The market windows wear the new icons too:** the Auction House and Bazaar overlays (title, categories, search, orders, sell) no longer show the older glass icons. Bank accounts, bank upgrades and the stat pages of Stats & Equipment have icons.
- **Markets, checked against real menus:** the open category in the Auctions Browser carries its ring ("Currently browsing!"), "Manage Bids" has its icon, and "Create BIN Auction" keeps its own red or green button so you see whether it is ready.
- **Auction House and Bazaar:** under every offer stands the price it is listed at - green when it lies clearly under the lowest BIN, red when clearly over. A card beside the market compares the offer under your mouse with lowest BIN, the Bazaar and the NPC (it follows your price settings, so on Ironman it shows the NPC only). Your inventory now sits below the market in every market menu; the "Inventory" button in the head switches it and is remembered. Two new switches under Items: "Markets: prices on the offers" and "Markets: your inventory below".
- **Markets, yes or no:** a menu that only asks you to confirm (a purchase, a bid, an order) is now a dialog: what it is about, what the server says, and two large buttons - red on the left, green on the right. Each is the real slot's click.
- **Markets, your orders:** in "Manage Orders" every order says how it stands - "filled", "outbid" (someone's buy order pays more), "undercut" (someone sells for less), or how many percent are filled.
- **Markets, more:** the chosen category and sort order carry a ring in your accent colour. An item of your own under the mouse shows what it and its stack are worth. While you put an item up for auction, its lowest BIN stays in view beside the menu.
- **Markets, frames:** all cells of a market go to the game as one element, and what a slot shows is worked out once per stack instead of every frame.
- **Search overlay:** it no longer goes dead when the window is resized while it is open; what you typed stays.

### SkyGlass Icons

- **Icons:** the power stone icons (the accessory bag's powers and the loadouts' Power Stone) are gone; those items look as Hypixel sends them.
- **Booster Cookie:** the cookie itself wears the SkyGlass cookie icon, in menus, the inventory and the markets.
- **Icons:** the rest of the Booster Cookie menu, the Bazaar's View Graphs, Instasell Ignore and Advanced Mode, "Need more room?", and "Need more room?".
- **More icons:** The Hex (Apply Modifiers, Enchant Item, Experience Bottles), the Bestiary's milestone and its display switch, and the Booster Cookie menu (Fame Rank, Community Shop, Bits, Anvil).
- **More icons from your real menus:** Time Pocket, every entry of Settings, the recipe book's categories, Quests & Chapters, Stats & Equipment, the Advent Calendar and the SkyBlock Leveling menu.
- **SkyGlass Icons is its own resource pack:** the menu icons come as the pack "SkyGlass Icons" in the game's pack list (on from the start). Put it above Aetherion; taking it out switches the icons off.
- **SkyGlass icons over Aetherion:** every menu icon and the quiet filler panes now show while Aetherion is on (each has its switch under Visuals > SkyGlass Pack).
- **Icons in the sub windows too:** every skill (in Your Skills and Collections), Loadouts, Equipment, the Heart of the Mountain and of the Forest, stats, tuning and the bank's buttons wear SkyGlass icons.
- **New pack picture:** the SkyGlass pack in the resource pack list shows the glass diamond.
- **New icons, new market icons, your diamond:** all menu icons are redrawn in the look of the settings' app icons (a coloured squircle with a white symbol). The Auction House and the Bazaar get their own icons (categories, orders, bids, sorting, price, duration ...), and the SkyBlock menu's nether star is SkyGlass's diamond. The diamond and the market icons show over Aetherion too (switches under Visuals > SkyGlass Pack).
- **SkyGlass Pack, menu icons:** 47 buttons of SkyBlock's menus have SkyGlass icons of their own - Close, Go Back, the arrows, Search and Sort, the entries of the SkyBlock menu, the bags, and the Auction House and Bazaar buttons - and the empty filler panes are drawn as a quiet glass. Only the picture changes; your own items are never touched. Switches under Visuals > SkyGlass Pack, off by itself while Aetherion is on.

### SkyGlass AI

- **Glassy tells you:** close the AI window while a question runs - the pet shows the current step and the seconds. When the answer is ready: a soft chime, the pet hops and shows the first sentence (with "Read answers aloud" it says "Done" and reads it). A short tap on the talk key, a click on the pet while the chat is open, or /sg ai opens the answer. No titles, no chat lines. Switch: Settings > SkyGlass AI > "Tell me when an answer is ready"; the volume is the pet's.
- **SkyGlass AI works the mod:** ask it to change something and it does it - switches, choices and sliders, HUD cards (move, size), a way to a place or a saved route. Every change shows under the answer with **Undo**. Windows (a setting highlighted in the settings, planner, HUD editor, waypoints, Diana profile, SkyAttribute, SkyForge) open with one click. It never touches soft cheats, privacy, accounts, updates, Debug, or anything that writes to other players. Switch it off in Settings > SkyGlass AI. (Needs the updated SkyGlass service.)
- **SkyGlass AI knows you:** with "Send what SkyGlass knows" on, your profile is read before every answer - skills, slayers, Heart of the Mountain, money, pets, armour, equipment, your tools and weapons, your accessory bag. It can open everything in full (all tools with enchants and the wardrobe, every accessory, all pets and collections, the museum). It works out what you mean with "that", "there" or "my drill" from the talk, your place, your hotbar and your profile, and asks once only when it really cannot tell. Answers about your profile link your SkyCrypt page. (Needs the updated SkyGlass service with its Hypixel key.)
- **SkyGlass AI shows its way:** while it works you see each step with its time - thinking, searching the web or the wiki, reading a page, looking at your profile, asking SkyForge - and a short summary of its thinking you can open. The answer appears while it is written. The Ask button turns into Stop. Above a finished answer a line opens the steps it took. (Needs the updated SkyGlass service; with the old one the answer comes at once, as before.)
- **AI questions by role:** a day's questions to SkyGlass AI now go with your SkyGlass role - 5 without signing in and as New, 10 as Member, 15 as Regular, 20 as Veteran, 30 as Elite, 40 as Legend, 50 as Mythic; Friend and Owner are unlimited. Under the question field stands what is left and what your next role has, and the Roles window says it too. Signed in, the count belongs to your account, on every computer. (Needs the updated SkyGlass service.)

### Money making

- **Ghost overlay:** a switch in the same place puts the overlay pack on or off, without the resource pack screen. Its pack icon is much smaller, which takes about 1.7 MB off the download.
- **Money cards say as much as the cards they replace:** the gemstone card is now a Mining card with every mining drop, commissions, corpses and powder chests; Farming shows pests; Zealots show armour kills, Ender Nodes and Summoning Eyes; the Slayer card shows the quest bar and the bosses to your next level, and takes off only the quest costs of its own session.
- **New money making cards:** Zealots (drops, Zealots since the last special), Slayer profit (drops, bosses, quest costs, what is left), Gemstones, Farming and Fishing. Each counts the same drops as the profit tracker, with the number that counts up, coins that fly in for drops from 100k, goals and your records. A session ends half an hour after the last drop. Each has its switch under Money Making Methods; the powder chests card belongs to the same frame - one money card at a time.
- **Money making:** Ghosts and Diana now stand behind one common frame - only the card of the method you are doing is shown, and the profit tracker card steps back while it is up. Positions you set in the HUD editor stay.
- **Ghosts:** "Vacuum kill suction" - a dying ghost streams into the Gemstone Gauntlet in your hand (with Effects on Full; without the gauntlet the ghost keeps its puff). Mithril Powder that ghosts leave is counted on the Ghost card.

### Crimson Isle

- **Crimson quests, checked against a real town board:** objectives that run over two lines are read in one piece, so Fetch quests know their item again ("Bring 5x Gazing Pearl to the Town / Board."); Dojo quests name their test. Colour codes written into chat lines no longer hide a trophy catch, and market texts are read the same way.
- **Crimson Isle reputation by itself:** your faction is found from the tab list. Open the Town Board once and today's quests are followed on their own: a Fetch quest counts what you hold in inventory and sacks, a Fishing quest counts your trophy catches, a Miniboss quest is done when its boss goes down near you, a Rescue quest says whether to go to the recruiter or the agent. Nothing is ticked by hand any more.
- **Crimson Reputation HUD:** on the Crimson Isle a card shows your rank, the bar to the next one, today's quests with where each stands, and a boss close by. It is on now (Settings > Crimson Isle switches it) and can be moved in the HUD editor.
- **Reputation Helper window:** the Kuudra tab is gone.

### HUD, menus and items

- **HotM and HotF as pipes:** the perks of both trees are joined glass pipes now. Not unlocked: grey and empty. Unlocked: a moving liquid, pink in the mountain and orange in the forest. Maxed: blue in the mountain, green in the forest. Level numbers and tooltips stay. Switch under Mining.
- **Route catalog:** `/sg wp` > Catalog lists one route per material (ruby, jade, coal, fig …) and searches every public route of waypointermod.com; Install puts the chosen one into your library. SkyGlass AI can search the catalog too and offers the route with an Apply button. Routes stay their authors' - they are downloaded when you ask, not shipped with the mod.
- **HUD:** cards no longer hang under one another or move when a card above grows - every card stays exactly where you put it.
- **Accessory panel fixed:** it counted every accessory as missing and showed 0 Accessory Power - Hypixel now writes "Left-click to remove!" under the rarity line, and the panel only looked at the last line. Open each page of the bag once again.
- **Storage, wardrobe and equipment look finer:** your own glass (tint and density of your look), a little darker and black instead of coloured, with your accent; a new header, cards with a light edge, slots set into the glass, round buttons, a new search field and scroll bar.
- **A broken HUD card** no longer takes the whole screen with it: it is skipped, and after three failures stays off until the next start.
- **Diana party commands:** `!` questions are answered only in the Hub while you dig, and each player at most every ten seconds - nobody can make you spam the party.
- **Loot roll:** while you are being hit, your hotbar shows what is really there.
- **Live player HUD:** only on SkyBlock, at the top left by default (the bottom left is the chat), and off for anyone who never chose it. If it ever fails to draw, only that card goes off.
- **Accessory panel on Ironman:** with BIN prices off, missing accessories and upgrades are listed by the power they add, without auction prices.

### Minecraft 26.3 and editions

- **Minecraft 26.3:** SkyGlass now also runs on 26.3, the visual filters included. Not in 26.3 for now: the hand's place and size (the steady hand and the swing are there). SkyAttribute and SkyForge are inside. Saved keys work in both versions.
- **Editions:** every build now makes the owner's jar and, for 26.2 and 26.3 each, GitHub, Modrinth and CurseForge - the store jars are called `skyglass-soft`.
- **Website:** rebuilt for 5.0 - the mod's cards over the game, features with the in-game icons, SkyGlass Icons, the AI, both editions side by side, what is new, and a new link preview.
- **A store edition** (for Modrinth and CurseForge, built from the same code): without the soft cheats and ESP, nothing is ever drawn through walls, no updater of its own, and the online features ask at the first start. The GitHub edition is as it was.

### Safer and faster

- **Roles with No Chat Reports:** when another mod switches the chat key off, SkyGlass asks Mojang for the key itself and signs in with it. The key is kept in memory only and signs nothing but the sign-in - no chat.
- **Checked every phase again:** sack drops reach the money cards also with the profit tracker off; a money card steps aside when you clearly do something else; the slayer card counts the first boss and its cost; a full disk can no longer empty the settings file; reopening a chat while its answer is on the way keeps the answer; the AI cannot touch the settings of SkyAttribute and SkyForge or the shared-death party line; an old pet bubble no longer comes back in the chat; the AI service lets a continued question run only once.
- **Tidied inside:** the settings catalog, Diana, the commission guide and the profit tracker are split into smaller files (the settings are exactly as before), unused code is gone, numbers and gemstone colours are formatted in one place each, and there are new tests for the scoreboard reader, the SkyBlock calendar and the chat filter. Nothing should look or behave differently.
- **Menu copies (author builds only):** the market and Crimson menus are kept as text in config/skyglass/menus the first time you open them, so what SkyGlass reads there can be checked against the real thing. Switch under Items; the public SkyGlass never writes them.
- **Checked again:** pets, enchanted books, runes and potions are compared in the markets under their own price keys (a pet below level 100 shows both BIN prices and no colour verdict); the yes-or-no dialog no longer covers its last line; the search overlay cannot take a key twice after a resize; the Crimson HUD always shows your own faction; mined ore is taken out of the outline once per tick instead of once per block.
- **Frames:** the pickup log, the accessory panel, Diana's burrow labels and the loot roll's inventory view are no longer rebuilt every frame; wardrobe figures no longer copy their pieces every frame; the powder balance is read four times a second instead of twenty; colour codes are removed without compiling a pattern each time (45 places); Diana and ghost numbers are written to disk away from the game's thread.
- **ESP:** a mined ore leaves its outline at once; the mineshaft outlines follow your ESP range; while the soft cheats are locked the dungeon and foraging outlines do no work.
- **New players:** dungeon ESP and the reward chest card start off.
- **Tidied:** settings that did nothing are gone ("Sets per row" among them), and "The looks others gave their names" stands in one place (Roles).
- **Your settings are safer:** a config that cannot be read is no longer written over. It is kept beside the new one, and the last one that could be read comes back by itself. The file is now saved in one step, so a crash in the middle never leaves half of it. "Reset All Settings" keeps what belongs to you: accessory bag, slayer bests, pet items, learnt names, favourites.
- **Profiles:** favourite pages, reforge targets and the pet's name are the same in every profile.
- **Updater:** a download that did not check out is tried again after ten minutes and then less and less often - before, every minute. Of the replaced jars only the last one is kept.
- **Frames:** the Vacuum skin no longer looks through the pack list for every item drawn.

## 4.9 - Accessory Value

- Auction creation opens the inventory selector by default.
- Missing accessories rank by lowest BIN coins per additional Accessory Power, with recipe access and a scrolling glass panel.
- Recomb suggestions show application cost per additional AP. Recombobulated listing prices are not available in the current price feed.
- Live player HUD with moving and scaling model, current equipment and compact Vacuum held-item model.
- Complete optional SkyGlass Ghost Overlay with highest selected-pack priority, custom pack icon and manual activation. Ghost themes remain available.
- Accessory Bag page-title detection and Ghost tracker refresh fixes.

## 4.8 - Diana, Markets and Ghosts

- **Diana drops:** mob-specific loot pools and roll timings, with empty slots. Chat and the inventory HUD reveal the actual drop together. Pet-item pickups use a quiet animation.
- **Auction House and Bazaar:** custom SkyGlass market views and a scoped search overlay. Suggestions stay within the current market, and only a clicked suggestion replaces the typed search.
- **Ghost area:** the bundled Vacuum Gemstone Gauntlet skin and Ghost-area resource pack switch on in the Mist and off elsewhere. Sorrow uses the same compact drop animation as Plasma and Volta; Ghostly Boots keep the larger animation.

## 4.7 - Crown of Avarice

- **Crown of Avarice:** an equipment HUD shows the worn crown's exact consumed coins, progress to the next milestone and coins per hour, with a gold count-up when the crown gains coins.

## 4.6 - Crimson Isle and Visuals

- **Crimson Isle:** a dedicated page under Islands & Skills with a new volcano icon. The Reputation Helper reads faction quest posters, shows rank progress and gives Rescue waypoints. Recognized Fetch quests show inventory counts and a button to withdraw missing supplies. The Dojo page shows known personal bests and belt thresholds.
- **Bosses and NPC quests:** five boss waypoints, fight tips, nearby boss health when available, NPC reward guidance, and compact animations for confirmed quest completions and nearby boss defeats.
- **Visuals:** configurable saturation, vibrance, contrast, exposure, temperature, vignette and sharpening, with depth-aware camera blur. The shader pauses during world loading. Visuals also includes animated dark mode, render culling and first-person item layout.
- **Diana loot:** Griffin Feathers use a quiet pickup line. Hilt of Revelations has no loot animation. Both appear immediately in the inventory HUD and hotbar.
- **Powder balance:** compare chest chat credits with exact changes in the Hypixel tab list or scoreboard and display unexplained differences separately.
- **Item tooltips:** backgrounds follow the Glass density setting.
- **Settings:** Player holds Roles and Chroma above Tools. Bestiary moves to Tools and HUD & Widgets moves to SkyGlass. The Maxwell Simulator has been removed.

## 4.5 - Maxwell, Crimson Reputation and Mining

- **Powder chests:** glow and tracer share a 60-second colour gradient, with yellow starting below 25 seconds. The countdown is bold and neutral for readability.
- **Powder tracker:** read rewards from server chat even when the compact chest messages are off. Account for 2x Powder and apply the Heart of the Mountain buff only to explicit base amounts.
- **Goblin titles:** only Diamond Goblin spawns show a title.
- **Bestiary:** show mob levels in the HUD and announce level-ups.
- **Diana:** improve shared party markers and mob detection.

- **Crimson Isle Reputation:** see Mage and Barbarian reputation from the tab list, track the next rank, and check off daily Town Board quests, bosses and Kuudra tiers. Open it with `/sg reputation`.

- **Maxwell Simulator:** compare Accessory Powers and preview Tuning Points at any Accessory Power. Open it under Tools or with `/sg maxwell`.

- **Settings navigation:** Roles and Chroma are under Tools, Money and Events are under SkyGlass, and Aetherion is under More.

## 4.4 - Settings Navigation

- **HUDs & Overlays:** Bestiary has its own entry beside HUD & Widgets. The HUD editor, route progress, navigation target, scoreboard, tab list and notifications are grouped here.
- **Tools:** Waypoints, Navigation and Money have direct entries. Aetherion sits beside Look, and Personal holds Profiles, Roles and Chroma.
- **Settings search:** results show their section and page. Existing settings and saved routes carry over.

## 4.3 - Waypoints, Bestiary and Greenhouse

- **Waypoint library:** edit and save waypoints and routes, follow the active route in the HUD, and skip missed stops automatically. Paste route data or a Waypointer catalog link into `/sg wp`.
- **AI routes:** save routes directly from chat to the waypoint library.
- **Bestiary HUD:** the automatic mode has eight slots and switches between the island, Diana and active Slayer quests. A searchable list lets you choose mobs manually. Enable full Bestiary details in Hypixel's `/widget` for live kill counts.
- **Greenhouse Planner:** capture your 10 × 10 bed in the Garden, select a mutation and mark planting steps in the world with `/sg greenhouse`.

## 4.2 - Diana Profile Viewer and Loot Reveal

- **Diana dashboard:** `/sg diana profile <name>` opens five categories with charts, a SkyBlock profile switcher and new 1024 × 1024 icons in the Settings style.
- **Player lookup:** the viewer loads the searched account's data by Minecraft UUID. Public Hypixel statistics and gear are available for players without SkyGlass when the API provides them. Loot, profit and active Diana time come from the searched player's shared SkyGlass tracker.
- **Loot roll:** the new drop appears in the inventory HUD and hotbar when the roll finishes, alongside its chat line. Existing stacks show their previous count until the reveal.

## 4.1 - Diana Shuriken HUD and per-account Chroma

- **Diana Shuriken HUD:** a small blue pill above the crosshair shows pale red “No shuriken” or mint green “Shuriken on mob”
  for the closest visible Minos Inquisitor, Sphinx, King Minos or Manticore nearby. It disappears when the mob dies. Toggle it
  under Settings > Events > Diana.

- **Chroma per Minecraft account:** your name text, colours, effects and symbols are saved by account UUID. Switching Minecraft
  accounts in one instance or switching SkyGlass settings profiles keeps each account's own look. A previously synced look is
  restored from the account's record when needed.

## 4.0 - Diana and SkyGlass Connected

- **Diana and Connected on the website:** explore Diana's burrows, tracker and loot roll, then see how roles, Chroma, the
  SkyGlass chat and Diana profiles work. The illustrations support the site's motion toggle and reduced-motion setting.

- **A shared mob's waypoint goes when the mob is down** (reported): the one whose mob it is tells the party "Sphinx down" by itself
  (with "Tell the party my rare mob's health"), and the waypoint goes with that line. It also goes when you get your loot share,
  when it was at a tenth and nothing was heard of it for twenty seconds, and when you stand at it for four seconds and the mob is
  not there. Otherwise after five minutes, as before. A new mob of the same player takes the place of their old waypoint, and
  `/sg diana clear` removes every shared mob's waypoint at once.

- **Chroma: a real text field for the name** (asked for): a caret you move with the arrows, Home and End or set with a click;
  Backspace and Delete; **Ctrl+V pastes** (signs and symbols too), Ctrl+C copies, Ctrl+X cuts, Ctrl+A selects all. While the field
  has the keys, a click on a sign in the row above puts it into the text.

## 3.9 - Party lines with short channel names, the diamond above heads

- **Party lines are read with Hypixel's short channel names too** (reported: no title when someone else dug out a mob): with
  "P >" in place of "Party >" SkyGlass read no party line at all - no waypoint and title for a shared mob, no answer to `!playtime`,
  and no title for a party member's rare catch while fishing. Now both forms are read.

- **The diamond above heads survives other name mods** (reported with a screenshot): a mod that puts its own name tag in place of
  the game's (the Chroma mod does, for your own name) took the diamond with it. SkyGlass now puts it in once more right before the
  tag is drawn - between the level and whatever stands for the name. The name's look is then the other mod's.

## 3.8 - SkyGlass chat, and the diamond before the name

- **SkyGlass chat** (asked for: an IRC): `/sgc <text>` says something to everyone who uses SkyGlass, on any server - in the chat,
  with the diamond of the role and the name in its look. And a line tells when a SkyGlass user comes online, with their role.
  Settings > Roles > "SkyGlass chat" (both can be switched off). It needs roles to be on; the service keeps the lines for a day.
- **The diamond stands before the name, and the name has its colours** (reported): Hypixel writes old colour codes right in front
  of a name, and SkyGlass took the code's letter for part of a word - so the diamond went to the front of the line and the name
  kept its old colour. Fixed for the chat, the tab list and the name above heads.

## 3.7 - Diana in a party, by itself

- **Diana in a party, by itself** (asked for): where your mob is now always goes to the party the moment you dig it out - also when
  SkyGlass has not seen a party line yet (3.4 waited for one, so you had to press the key). Without a party Hypixel's "You are not
  in a party" is left out once and nothing more is sent until a party shows itself.
- **Your rare mob's health goes out too:** at half, a quarter and a tenth, one party line each ("Minos Inquisitor 25% - 2.1M
  left" with where it is). Switch: Events > Diana > "Tell the party my rare mob's health". It works without "Rare mobs: health,
  loot share ring, titles" being on.
- **Health lines of the party** update the mob's waypoint (its place and "12%" in its label) - without a title for every line.

## 3.6 - Roles and Chroma with their own icons

- **Roles and Chroma have their own icons** (asked for) - a diamond over two rank chevrons, and a name plate with a run of colours
  (own drawings, masters in 1024 x 1024 under `docs/brand/app-icons/`). In the settings they stand in a section of their own,
  **Personal**, together with Aetherion.

## 3.5 - Roles: signing in works

- **Roles: signing in works** (reported: "Signing in" forever). 3.4 had the service ask Mojang the way a server does - but Mojang
  does not answer the service's host at all, so nobody was ever signed in. Now SkyGlass proves the account with its own chat key:
  Mojang signed that key for the account, SkyGlass signs a line with it, the service checks both signatures (PRIVACY.md). When a
  sign-in does not work, `/sg roles` says why and has a "Try again" button.

## 3.4 - Diana in a party, the loot roll, roles and Chroma

- **Roles** (asked for): everyone who uses SkyGlass has a role - New, Member, Regular, Veteran, Elite, Legend, Mythic - that grows
  with the days since you joined **and** the hours you play; Friend is given by the author. Each role has its colour (a gradient from
  Legend on; Friend and Owner are bold), and a diamond ◆ in that colour stands before the name of every SkyGlass user: in the tab
  list, above heads, in the chat and in the party list of the scoreboard. `/sg roles`: your role, how far the next one is, your
  achievements (each is one more day and two more hours). Settings > Roles. It needs the SkyGlass service: SkyGlass signs in with
  your Minecraft account the way joining a server does (your session never goes to the service) - what is kept: PRIVACY.md. One
  switch turns it off and deletes your entry.
- **Chroma** (asked for; own code, after the author's Chroma mod): the look of your name for you and everyone with SkyGlass - up to
  four colours as a gradient, still or moving (flow, pulse, rainbow), a sign before and after it, bold and italic, a text of your
  own. More opens with your role: a colour from Member, a second from Regular, gradients from Veteran, motion from Elite, signs
  from Legend, text and bold from Mythic; Friend and Owner have everything. `/sg chroma` or Settings > Chroma.
- **Diana profile** (asked for): `/sg diana profile <name>` shows a SkyGlass user's Diana card in a window - profit and per hour,
  burrows and mobs per hour, play time, each rare mob, every big drop with how many came from how many of its mob and the chance
  that makes, the loot, the bestiary's Diana creatures and what they wear.
- **Loot roll** (asked for): what a mob left you runs through a row of items for three seconds and stops on your real loot in the
  marked slot; then it flies into your inventory, the great drops get a title, and the drop's chat line - held back until then -
  appears. It shows the loot the server has already decided, nothing else. Settings > Events > Diana > "Loot roll".
- **Who dug what:** `/sg diana who` lists what each party member told of this session and the loot shares you got from them.
- **The rare mob's health to the party:** `/sg diana hp` or its key (Settings > Events > Diana) sends one party line - "Minos
  Inquisitor 12% - 1.2M left" with where it is. Only when you say so; needs "Rare mobs: health, loot share ring, titles".
- **Your numbers beside theirs:** a Diana profile of someone else also shows your own card's numbers to compare.
- **Crown of Avarice:** with the crown on your head the Diana card has a line with the coins it has collected (as its lore says).

- **Diana in a party** (asked for):
  - **Shared mobs:** a mob a party member tells of becomes a waypoint with the mob's and the player's name - a box, a line straight
    up (hidden within five blocks, like a burrow's) and how far it is; several at once, five minutes each. Which mobs: Settings >
    Events > Diana > "Party mob: ..." (Inquisitor, Sphinx, King Minos and Manticore to begin with).
  - **Your mob goes out by itself:** when you dig out one of the chosen mobs in a party, one party line tells where
    ("x: , y: , z: | mob", the form every Diana mod reads). Switch: "Tell the party when I dig one of them out". The key for it
    by hand is M to begin with.
  - **Party commands:** `!playtime`, `!burrows`, `!mobs`, `!since`, `!chim`, `!stick`, `!relic`, `!feathers`, `!profit`, `!stats`
    in the party chat are answered with one party line from your own numbers (`!sg` lists them). Switch: "Answer party commands".
    Only commands that tell - none that does something.

- **Diana: more at once** (asked for): up to ten places to dig are kept and marked ("burrows marked at once", 1-10), and up to eight
  chains may be open before the way closes them first ("chains open at once", 1-8). The values you had stay.
- **Diana: go for treasure, or for mobs** (asked for): Settings > Events > Diana > "go for" - All burrows, Treasure or Mobs. With
  Treasure, a burrow that shows itself as a mob burrow is not marked and the way never leads to it; its chain does not count as
  open, so a new start burrow takes its place (Mobs: the other way round). A burrow you opened already stays until it is closed.
  A burrow's kind is only known once its own particles reach you. Not known: how long Hypixel lets a burrow lie.

## 3.3 - Diana rebuilt: the next burrow without the spade, several chains, a tracker that pauses

- **Efficiency V on a shovel is maxed** (asked for): on shovels - Diana's spades too - Efficiency stops at V, so it now shows in the
  rainbow of a maxed enchantment, like on axes.
- **Diana, rebuilt** (asked for: "voll auf Diana" - first step of docs/DIANA-PLAN.md):
  - **The card** in the look of the powder card: what the session made - the coins you dug out plus every drop at its price - big,
    counting up, with coins per hour; burrows and burrows per hour; where you are in the chain; mobs; each of the four rare ones
    (Minos Inquisitor, Sphinx, King Minos, Manticore) with how many you dug out and how many mobs since the last; the loot, most
    valuable first, each bold in its colour; the best Magic Find a big drop came with. A line glows when it just got more. The
    all-time numbers are kept.
  - **The Sphinx's answer** shows as a title when she asks her riddle.
  - **Rare mobs:** the title says after how many mobs it came; `/sg diana share` tells your party where it is (one line, only when you
    say so). A mob your party shares is a waypoint, and the title names the warp that gets you there.
  - **The spade:** one use is enough. Its trail of particles is a curve that ends on the burrow; from the first two or three
    particles SkyGlass starts working out where it ends. It marks the block with its distance once the trail fits and the terrain
    checks pass. Settings: Events > Diana > "Burrow from the spade's trail". The curve's shape and numbers were
    measured by the makers of SBO (Apache-2.0) - thank you; the solver is SkyGlass's own.
  - `/sg diana reset` starts a new session.
  - **Several chains at once** (asked for): start a few burrows and every use of the spade adds the burrow it points at - all of them
    stay marked until they are dug. The line from your feet always leads to the **nearest** place to dig ("Next"), whether the spade
    found it or its own particles did, and `/sg diana warp` goes for that one.
  - **A curved way in the burrow's colour** (asked for): the way to the next place to dig is no straight line but an arc from your
    feet up and over to the burrow, as thick as the commission path and always in the colour of the burrow it leads to - a start
    blue, a mob red, a treasure gold, and one to close pink. A soft light runs along it, and it
    glides with you every frame instead of jumping with the game's ticks. Settings: Events > Diana > "Curved way to the next
    burrow" (off: a straight line in the same colour).
  - **The way is always on your screen** (asked for): it starts a little ahead of you, just under the crosshair, wherever you look -
    not at your feet, where it was out of sight as soon as you looked up. And there is no BURROW title any more when the spade found
    its burrow: the tone, the box and the way say it.
  - **Sounds everywhere in Diana** (asked for): a burrow you close has its own sound; a mob coming out always rings the bell; a rare
    mob gets a deep bell with a rising tone; a rare mob going down, a spot your party shared, reaching the place to dig, the warp and
    the party line each have a tone, and a key that can do nothing answers low. All with "Burrow tones" (the rare mob always).
  - **The next burrow without the spade** (asked for): when you close a burrow of a chain, SkyGlass reads the arrow the game draws
    above it and marks the burrow it points at right away - box, distance and the way. Worked out from the owner's own recording
    (five arrows, each pointing exactly at the burrow dug next). Only the first burrow of a chain still needs the spade - the game
    draws no arrow for it, and SkyGlass never clicks for you.
  - **No more burrows that are none:** a block the spade points at is only shown once four particles fit it (the first ones pointed
    anywhere, and a spade used while flying left a wrong box for minutes); a marked place you stand on for three seconds without a
    burrow there disappears. A burrow shows what its particles say now - a treasure burrow you emptied no longer says "Treasure" -
    and stays as **Close** after a treasure too, until you clicked it again.
  - **Burrow colours and beams:** plain burrows are blue, treasures gold, mobs fox red, and Close markers pink. A marker's vertical
    beam disappears within five blocks and reappears when you move away. Close markers always show without a beam. Burrow guesses
    are checked against the terrain so buried or blocked spots do not get marked.
  - **Several chains at once** (asked for): at most five places are marked at once. With four chains open, the way leads to their
    burrows first and start burrows wait until a chain is closed. Arrows of several chains are read side by side.
    Settings: Events > Diana > "chains open at once", "burrows marked at once".
  - **The warp is shown and has a key** (asked for): the key or command selects the enabled warp with the closest landing point to
    the target. The minimum savings setting controls the on-screen hint. The default key is Z (Settings > Events > Diana).
  - **The play clock pauses** (asked for): it runs from one burrow you clicked (or one use of the spade) to the next and stands still
    15 seconds after the last - burrows per hour are per hour of digging. `/sg diana reset card` sets the tracker and the play time
    to zero (the numbers before are kept in diana-before-reset.json).
  - **Fast clicks keep the burrow visible:** SkyGlass associates the spade trail with its click and uses the clicked block to keep the
    Close marker when the server confirms a mob or treasure.
  - **Griffin Feathers, rare drops, and coins:** items use the Ghost grinding drop animation with their confirmed quantity. Coins
    you dig out fly from the centre of the screen into the Diana tracker and play a cash sound as they land.
  - **Burrows that are gone go at once:** with the spade in your hand next to a marked place that sends no particles for 2.5 seconds,
    the mark disappears (a guess from an arrow moves on to the next block on its line).
  - **Burrows near you, by kind:** a burrow whose particles reach you is boxed through walls - a start green, a mob red, a treasure
    gold - until it is dug. Settings: Events > Diana > "Burrows near you, by kind".
  - **Rare mobs near you** (Minos Inquisitor, Sphinx, King Minos, Manticore - yours or anyone's): a box around the mob with its name and
    health, a ring of 30 blocks around it - where a kill still gives you loot share, green while you stand inside -, a title when it is
    almost dead and when it is down. With the soft cheats unlocked also through walls, with a line to it.
  - **Numbers:** `/sg diana stats` - the session, this event and all time, and how long you have waited for each big drop
    ("23 Minos Inquisitor since Chimera"); the card shows "Inquisitors since Chimera" too. `/sg diana events` lists the events before
    this one. `/sg diana chances <magic find> <tracking>` - how often each rare mob comes and how many of its mob a Chimera, Stick,
    Relic, Wool, Core, Stinger or Brain Food takes on average. `/sg diana guide` - where Magic Find and Tracking come from.
  - **A big drop is a moment:** a Chimera, Daedalus Stick, Minos Relic, Shimmering Wool, Crown of Greed, Manti-core, Fateful Stinger or
    Brain Food flies into your inventory with its name, after how many of its mob it came and the Magic Find; the card's edge lights
    up gold and a rising tone plays.
  - **Separate chat confirmations:** every opened burrow shows its chain progress. Griffin Feathers, coins, and rare loot get their
    own confirmation when received. The tracker counts quantities from chat, inventory, and sacks and reconciles overlapping reports.
  - `/sg diana party` tells your party this session's numbers (one line, only when you say so).
  - **Warps your way:** choose which warps may be suggested (Castle, Crypt, Dark Auction, Museum, Wizard, Stonks, Taylor) and how many
    blocks one has to save (Events > Diana). Two keys under Settings > Keys: "Diana: warp to the burrow or the shared mob" and
    "Diana: tell the party where my rare mob is" - one key, one command.
  - **A shared mob is a pillar:** a gold pillar through walls where your party's rare mob is, with a line from your feet, for five
    minutes or until you are there.
  - **The tone of a big drop** is yours to choose: level up, chime, bell, fanfare or none.
  - `/sg diana record` writes five minutes of what the ritual sends (particles, sounds, spade uses) into a file on your computer
    (config/skyglass/debug) - what the exact burrow finder will be built from.
- **Enigma Souls in the Rift** (new, first step of closing the gaps to SkyHanni and Skyblocker - docs/PHASES-3X.md): `/sg enigma` in the
  Rift shows all 52 souls you have not found - a purple box with the soul's name - and guides you to the nearest one; a soul counts as
  found when Hypixel says so while you stand at it. `/sg enigma` again hides them, `/sg enigma reset` starts over. The places are from
  the SkyHanni-REPO's list (MIT).
- **Where Hoppity's eggs can lie** (new): `/sg eggs` shows the fifteen places an egg may appear at on the island you are on (the Hub
  seventeen) as pink boxes and leads you to the nearest one you have not been to; a place you checked goes dim until the next egg
  appears. It shows where to look - not at which place the egg is. The places are from the SkyHanni-REPO's list (MIT).
- **Your own chat rules** (new): `/sg rule hide <text>` leaves every line with that text out of the chat, `/sg rule title <text>` shows
  such a line as a title, `/sg rule sound <text>` plays a tone, `/sg rule replace <text> => <new text>` changes the text. The text is
  found in any case; between slashes it is a regular expression (`/sg rule hide /^\[NPC\] .* Bal/`). `/sg rule list`, `/sg rule del 2`.
- **Wand reach as a ring** (new): with a Gyrokinetic Wand in your hand a ring of 10 blocks shows around the block you look at - what
  Gravity Storm will pull in; with a Fire Veil Wand a ring of 5 blocks around you. Settings: Combat > "Wand reach as a ring" (on).
- **Ghost grinding: Plasma flies in too.** A Plasma drop now flies into your inventory like a Sorrow or Ghostly Boots, a little smaller
  (Effects Minimal and Full; switch: Drop animation).
- **Ghost grinding: a new card, in the look of the powder card** (asked for). The money of the session big and ice blue, counting up
  as a drop pays in (gold for a moment on a goal, a breath of green on a gain) with your coins per hour under it; then every drop on a
  line of its own - its picture, its name **bold in its own colour**, what they brought and how many. A line glows when it just got
  more; a Sorrow or Ghostly Boots lights the card's edge.
- **Ghost grinding: Flawed and Fine gemstones show now.** A gemstone a ghost drops is told in the chat with a sign of Hypixel's font
  in front of its name ("RARE DROP! ☘ Fine Jade Gemstone") - with it the drop found no row and was counted nowhere. Now every kind
  from Flawed up has its own line (Flawed Jade, Fine Jade ...) in the gem's colour, the Rough ones stand together on one grey line,
  and the item arriving in your sack a moment later is not counted twice. The Personal Compactor's work is still counted in.
- **Ghost grinding: the grind on the card.** "Pace" - your kills of the last minute against your best minute, gold and "On fire" while
  you are at your best; the way to the next goal; the way to the next Sorrow (gold when it is due); every 100 kills the kills line
  lights up; and a gold line for a minute when a Sorrow came lucky ("Lucky! Sorrow after only 87 kills"), fastest ever, or a dry streak
  ended.
- **Ghost grinding: more to feel a drop.** Every drop lets its own colour breathe in from the top and bottom edge of the screen - softly
  for a Volta, stronger for a Sorrow; with Effects: Full a Sorrow or Ghostly Boots also sends two rings out when it bursts into coins.
  (Effects Minimal: only the two soft edges. Switch: Drops burst into coins.)
- **Ghost grinding: drops as one chat line.** In the Mist a drop is no longer "RARE DROP! Volta (+114 Magic Find)" over and over but
  **◆ Ghosts  Volta x3 • Plasma • Fine Jade • 1,000,000 coins · MF 114** - bold, each in its colour, and the same drop counts up
  while the line is in the chat (two minutes). A Sorrow or Ghostly Boots gets its own line with after how many kills it came.
  Settings: Money Making Methods > Ghosts > "Drops as one chat line" (on).
- **Ghost grinding: the Mist reaches further.** Hypixel's "The Mist" ends before the ghosts do: the tracker, the ghost outlines and the
  low-health warning now keep going up to 24 blocks past where the board last said "The Mist", and anywhere in the Dwarven Mines with
  a ghost within 24 blocks.

## 3.1 - SkyGlass AI the SkyBlock expert, a pet that listens and talks, READY for the pickaxe

- **SkyGlass AI: the SkyBlock expert** (asked for: "die beste KI für SkyBlock"). Much more behind one question:
  - **It looks things up itself** instead of guessing: the community SkyBlock wiki (the official one closed in July 2026), every
    item with its recipe and price (also misspelled), Coflnet prices, the current Bingo card, mods, texture packs and shaders for your
    Minecraft version on Modrinth, SkyGlass's own settings - and the web for the rest. A big SkyBlock knowledge base (progression,
    mining, combat, farming, fishing, foraging, events, Bingo, the mods around SkyBlock) is built in.
  - **It uses SkyForge and SkyAttribute for you:** "plane mir einen Divan's Drill" - SkyForge works out the whole tree (every raw
    material with what you have, every step, the time with your slots) and Claude tells it; "wo finde ich Glacite Walker", "ich will
    5 Lizard King" - SkyAttribute answers with places and the fusion path. A goal is only **proposed**: under the answer is a button
    "Apply in SkyForge" / "Apply in SkyAttribute" (with Undo). It can also ask how many of an item you have and where.
  - **It sees your profile as the game shows it:** your scoreboard, your own tab-list widgets (skills, stats, pet, collection,
    commissions ...), your armour and the item in your hand go along with the question. Switch on more widgets with `/widgets` and it
    knows more. (All of it off: Settings > AI Tools > "Send what SkyGlass knows".)
  - **Answers are formatted:** headings, lists, numbered steps, **bold**, tables, commands in code style, clickable links - drawn in
    the glass look, not as raw signs. A bigger window, long answers open at their beginning, a scroll bar, Page Up / Down, "Copy"
    under every answer, and a line that says what was looked up ("Looked up: Wiki · Prices · SkyForge · 4 web searches").
  - **Routes you can load:** ask for a gemstone route in the Crystal Hollows ("gib mir eine Ruby-Route") and the answer carries the
    route as a code block (real coordinates from an open route collection, MIT). **Load route** puts it into the world: the next
    waypoint as a box with its number and a line from your feet, the one after it dimmer; standing on one moves on, after the last
    comes the first. `/sg route` says where you are, `/sg route next` / `back` / `stop`. It only shows the way - you walk it.
  - What goes out is listed in PRIVACY.md and in the question the window asks once.
- **A smarter AI, no daily limit** (asked for): free questions are now answered by **Claude Opus 5.5**, Anthropic's strongest model,
  which thinks every question through, searches up to 10 times and reads up to 8 whole pages; it also knows who is mayor and minister
  right now (from Hypixel's own data). The limit of 20 questions a day is gone - ask as much as you like. A thorough answer can take
  up to about three minutes.
- **The AI knows much more** (asked for) - in SkyGlass AI, Glassy, SkyAttribute and SkyForge: it searches the web more thoroughly
  (up to 8 searches and 6 whole pages per question), knows every SkyBlock item from Hypixel's own list - also when you misspell it
  ("terminatr", "hyperon", "divans drill") - and never answers "I cannot help": it looks it up and gives a concrete answer.
  SkyAttribute and SkyForge now answer every SkyBlock question too, not only shards and the forge.
- **Pickaxe ability: READY is back.** When your pickaxe ability is ready again ("Mining Speed Boost is now available!"), a big blue
  **READY** shows - same style, size and time as the pink DONE of a commission, no extra chat line. Settings: Mining > Commissions >
  "Pickaxe ability READY title" (on).
- The general "ready" pop for every other ability is gone, so nothing comes twice.
- **Talk to your Agent Pet** (push to talk, new): hold a key and speak - "open storage 2", "how do I get a Luminous Fever?". The
  microphone is on **only while you hold the key** (at most 15 seconds), and a red **REC** dot with the seconds sits above the pet the
  whole time. What you said goes the same way as "hey <name> …": a command from the pet's list, or a question to SkyGlass AI with the
  answer in the pet's bubble (never a chat line). Off until you switch it on: Settings > SkyGlass AI > Agent Pet > "Voice (push to
  talk)", key under Settings > Keys > "Talk to the pet (hold)". The sound goes to the SkyGlass service, is turned into text there
  (Whisper on Cloudflare) and is not stored; 40 recordings a day, an answer counts as one of the 20 questions.
- **The Agent Pet reads its answers aloud** (new): what is in its bubble, in a natural German (or English) voice, at the game's
  own **Voice volume** (Settings > SkyGlass AI > Agent Pet, 80 % to start, times the master volume - the game's Voice/Speech slider
  is often at 0). Its mouth moves while it talks (Effects Full) and the bubble stays until it is done; the talk key stops it.
  Settings > SkyGlass AI > Agent Pet > "Read answers aloud" (off by default). The bubble's text goes to the SkyGlass service and a
  Microsoft Azure voice, nothing is stored; 40 a day.
- **Follow-up questions:** ask the pet again within 2 minutes of its answer - by voice or "hey <name> …" - and it goes on in the same
  chat, so it knows what you were talking about ("and where do I get that?"). After 2 minutes a new chat starts.
- **The pet finds your items:** "hey Glassy, get my Figstone Splitter from the storage" (or "wo ist mein …", "hol mir 32 … aus den
  Sacks"). It looks through your inventory, the storage pages SkyGlass has seen and your sacks - small typos are fine - then opens the
  right Ender Chest page or backpack with the item **marked** (everything else dimmed); from the sacks it sends one `/gfs`. Moving it
  into your inventory is your click - the pet never clicks in menus (Hypixel's rules). A storage page it has never seen: open it once.

## 3.0 - SkyGlass AI, Glassy, and SkyAttribute and SkyForge inside

One jar, three tools: **SkyAttribute** (shards) and **SkyForge** (the forge planner) now come inside SkyGlass, each with its own
window and assistant, in SkyGlass's look and with their settings in SkyGlass. Like SkyGlass itself, they update on their own from now on.
If you still have their own jars in your `mods` folder, you can remove them.

- **SkyGlass AI** (new, `/sg ai` or Settings > AI Tools): ask anything about SkyBlock - "how do I get a Luminous Fever?", "what is
  the fastest way through this Bingo?". Claude (Sonnet 5.5) answers through the SkyGlass service, searches the web (mostly the
  Hypixel wiki) and lists its sources under the answer - a click opens them. Knows your island and whether you play Ironman (can be
  switched off). 20 questions a day; the first time it asks whether questions may go out.
- **SkyGlass AI looks things up instead of saying it cannot** (asked for after the first test): it searches more, reads whole pages
  (the wiki, your public **SkyCrypt** profile - your Minecraft name and profile go with a question for that), gets the **current Bingo
  card** straight from Hypixel and plans the route through it. Answers may take up to about a minute when it reads a lot.
- **Chats and projects:** every chat is saved; a sidebar with search, new chat, rename, delete, and projects - folders that can hold
  chats of SkyGlass, SkyAttribute and SkyForge. Your SkyAttribute and SkyForge chats show up there too (read only).
- **Screenshots:** the + next to the question attaches your newest screenshot (F2); Claude reads what is on it (a menu, a tooltip).
- **AI Tools:** a new section in the settings with SkyGlass AI, **SkyAttribute** and **SkyForge** - both now come inside SkyGlass
  (no extra download) and open from there. One jar, three tools: if you still have their own jars in `mods`, you can remove them.
- **SkyAttribute and SkyForge follow SkyGlass:** their windows take SkyGlass's accent, glass tint, density and effects the moment
  you change them, and their settings are now in SkyGlass too (Settings > AI Tools > SkyAttribute / SkyForge > Settings).
- **Agent Pet** (new): a little glass spirit sits bottom right and breathes quietly (it blinks and sways a little with Effects Full,
  stands still with Effects off). Write **"hey Glassy …"** in the chat - the line is not sent to the server:
  - "hey Glassy öffne storage page 2", "open backpack 3", "zeig mir meine pets", "bring mich zum hub": it opens it (a fixed list of
    storage pages, backpacks, menus, warps and SkyGlass's own windows; one command, only on your word, never a click in a menu);
  - anything else is a question for SkyGlass AI: it thinks, then says the start of the answer in a small bubble - all of it is in `/sg ai`;
  - "hey Glassy" alone opens SkyGlass AI.
  Name, size and on/off: Settings > AI Tools > SkyGlass AI > Agent Pet.
- **The pet card moved** (to make room bottom right): it now sits right above the scoreboard.
- **Todos with SkyGlass AI:** ask it to plan ("plan my week for the Bingo", "what should I do today?") and the answer ends with a
  short list - one button puts it into your SkyGlass todos (planner and Today card), Undo takes it out again. Your open todos go with
  each question, so you can talk about them, sort them or split them.
- **SkyGlass AI knows your plans:** your SkyAttribute and SkyForge goals, SkyForge's next steps and your last chat with each go with a
  question, so you can ask "what should I do today?" across all three (Settings > AI Tools > "Send what SkyGlass knows").

- **Commission guide: one line straight to the area** (asked for). No more steps along the island's paths (a box at every corner):
  the line starts in front of you, bends with where you look and leads straight to the area, ending at its box.
- **Goblin Slayer and Glacite Walker Slayer:** after the first kill the path goes away - you are at the mobs. It comes back once you open
  the Commissions menu again (Royal Pigeon) or the next commission is followed.
- **Commission card much faster** (asked for): the tab list moves a commission only every few seconds, so the card counts on its own
  in between - each block of the commission's material you break and each counted mob that dies next to you moves the bar at once, by
  what one was worth the last time (learned per commission). The next tab list sets it right. The first steps of a new commission
  still wait for the tab list.
- **No Emissary waypoint** any more when all commissions are done (asked for).
- **Lava Springs:** the commission path into the Lava Springs always leads to 68 208 -27 (asked for).
- **Every kind of Goblin** (asked for): Goblins, Weaklings, Knifethrowers, Fireslingers, Murderlovers and Pitfighters (Golden and Diamond
  Goblins too) glow for Goblin Slayer and the commission path leads to the nearest of them. Goblin Slayer in the Crystal Hollows gets the
  path too, into the Goblin Holdout.
- **Widgets stack** (asked for): cards that sit under each other move along on their own - when the one above grows, the one under it
  is pushed down; when it shrinks, pulled up; always the same small gap (4). When the one above is hidden, the one under it moves up
  under the next one, else back to its own spot. A card hangs under another once that one grows into it, or when you drop it right under
  it in the HUD editor (within 10 of its foot); dragged away it is free again. "Reset all" frees every card.
- **Whispers on the scoreboard** (asked for): Forest and Desert Whispers get a section of their own on the foraging islands, like
  powder in the mines - live from the tab list or the board, else what the Heart of the Forest menu showed last (dimmed, "last seen";
  open it once). Switch: Scoreboard > Whispers.
- **Profit tracker: Slayer only while you slay** (asked for). An open slayer quest alone no longer makes everything "Slayer" (foraging
  on Galatea with a quest open was counted as Slayer). It counts as Slayer only while the quest's bar moved in the last minute, its boss
  is up, or it was slain in the last minute; else what you really do (Foraging, Mining ...).
- **Profit tracker in the Dwarven Mines:** fighting there counts as **Commissions**, not as Slayer or Combat - Goblin armour, Glacite
  Walker drops and the rest of the mob commissions' loot land in their own "Commissions" tracker (asked for).
- **New commission icons** (asked for): all 39 drawn anew in the style of the settings' app icons - one bold, simple shape per
  commission in a colour gradient, details in white, no background (also no tile behind them in the commissions card). Masters in
  1024 x 1024 in `docs/brand/commission-icons/`.
- **New logo** (asked for): the gem drawn anew as a vector, sharp at any size - on the website, in the link preview and in the
  README's banner. Masters in 4096 x 4096 in `docs/brand/logo/`, source `tools/brand/logo.html`.

## 2.5 - Settings with the sidebar, real paths in the Dwarven Mines, mob commissions

- **Goblin Slayer and Glacite Walker Slayer get a path too** (asked for): to the nearest Goblin (also Knifethrowers, Fireslingers,
  Weaklings) or Glacite / Ice Walker, following it as it walks; after each kill straight on to the next one. With none around, the
  path leads into its area (Goblin Burrows, Great Ice Wall). To a mob directly only while the soft cheats are unlocked - locked, into
  the area. Golden Goblin Slayer and Goblin Raid get no path.
- **Dwarven Mines commissions stay in their area** (asked for). Which area a block is in is worked out anew: every block belongs to the
  nearest place of an area on the island's map (all of them, also the Dwarven Village, the Great Ice Wall, the Far Reserve and the Goblin
  Burrows - no area reaches into the next any more; before, everything within 24 blocks of an area's places counted, and areas overlapped).
  On top of that SkyGlass learns where you walk which area the scoreboard names there - that wins over the map. Upper Mines and
  Rampart's Quarry lie in and over each other, so there the learned data matters most: walk through them once.
- **Dwarven Mines commissions: a real path again** (asked for). No more straight line: the path to the best vein is found like in the
  Glacite Tunnels, around walls, and planned anew as you move. It goes through the air, so Aspect of the End and flying count. The
  choice of the vein stays: the most fast blocks (grey wool) for Mithril, Titanium where there is some. While no block of the area is
  loaded, the path leads into the area along the island's paths.
- **Settings: the sidebar is back** (asked for - no phone look). The categories are in the sidebar on the left again, each with its new
  icon, under the headings SkyGlass, Islands & Skills and More; several pages of a category switch with the control on top.
- **Profile picture:** on top of the sidebar a round picture with your skin's face, your name and the active profile (in its colour).
  A click opens the profiles.
- The home screen, its widgets and the dock are gone. The soft cheats' lock: 15 quick clicks on SkyGlass at the foot of the sidebar.

## 2.4 - Settings as a dashboard, with profiles

- **The settings are a dashboard now** (/sg), like a phone's home screen: simple outside, everything inside.
  - **Apps instead of 28 pages:** General, Look, Screen, Chat, Items, Travel, Money, Profiles - then Mining, Combat, Fishing, Farming,
    Foraging, Desert, The End, Dungeons, Events - and Aetherion and About. Related pages are one app now (Screen = HUD, Scoreboard and
    Tab List); inside an app a segmented control switches its pages. Every setting is still there, and the search finds all of them.
  - **New icons:** an own Apple-style icon for every app (drawn sharp, the masters in 1024 x 1024). A switched-off island is pale and
    says "Off"; About gets a red badge when an update is ready.
  - **Widgets on the home screen:** your profile; the look (pick the accent colour and drag the glass density right there); where you
    are right now, with one click into its app.
  - **Dock:** five pinned apps at the bottom. Right-click an app to pin it or take it off.
  - **Search** sits in the middle of the header and finds every setting of every app.
- **Profiles:** whole sets of settings - for example "Main", "Streaming", "Ironman" - switched with one click (Profiles app, or the
  profile chip in the header). New ones from a template (a copy, the start settings, minimal, streaming, Ironman), rename, colour,
  delete. Your own data stays the same in every profile: slayer bests and levels, accessory bag, pets, friends, learned warps.
- The soft cheats' lock: 15 clicks within two seconds on the SkyGlass logo at the top left of the home screen (was: the SkyGlass card).

## 2.3 - Polish: the website's glass everywhere, one scoreboard, a new chat

- **The glass of the website, in the game.** Every HUD card, the scoreboard, the tab list, the chat, menus and panels now use exactly the
  glass the website's preview shows: your tint at your density, a light frost that fades from the top, a fine white edge, the light on
  the top edge and a soft shadow. Accent, glass density and corners work like the controls on the website.
- **Darker glass:** glass density now goes up to 100 % (solid), and there is a new black tint. Corners can go down to 0 (square).
- **All HUD cards:** item pictures are as tall as the text (12 px, sharp), the cards are calmer and easier to read.
- **Scoreboard as one HUD:** no more separate cards with gaps. One glass panel, each category with a dot in its colour and its title,
  a fine line between them. A tall board continues in a second column of the same panel.
- **Chat, new:** the panel and the input bar in the website's glass (the input bar's edge in your accent colour while you type), the tabs
  as one segmented control with a pill that glides to the chosen tab, smooth scrolling, new messages slide in more gently, and the line
  under the mouse is softly highlighted. Party and guild lines keep their colour bar.

## 2.2 - Profit tracker per island and activity

- **Profit tracker, rebuilt.** It now tracks per island, and on each island per activity - Mining, Farming, Foraging, Fishing,
  Combat, Slayer. What you are doing comes from the skill XP in the action bar (plus a running slayer quest, your fishing rod, and
  farming on the Garden). With nothing going on, nothing counts.
- **Only what fits counts.** Mining counts Mithril, Titanium, gemstones, Glacite, Umber, Tungsten, their enchanted and refined forms and
  the real mining drops (Treasurite, Goblin Eggs, Robotron parts, fossils, keys …). Farming counts crops, pest drops and Cropie/Squash/
  Fermento. Foraging counts logs, saplings and apples. Fishing counts what a catch brought, never bait. Combat and slayer count mob drops,
  but never other skills' materials. Gear, minions, sacks, potions, travel scrolls and bait never count. This is checked by automatic
  tests with real grinds (Dwarven Mines, Crystal Hollows, Glacite Tunnels, Garden with pests, Park/Galatea, fishing, End and the slayers).
- **Crafting is counted right.** A craft or compactor is recognised by its recipe: the materials that went in come off and what came out
  counts, including materials taken from your sacks. An item with no market price is worth what its recipe is made of. On an Ironman
  profile it is the NPC price.
- **New card:** the island's total with coins per hour, a pill for each activity on the island (the current one in your accent colour),
  then the items, each with its picture and a clear white name, the count and the value.

## 2.1 - Sharp glass, a new commissions card, a straight line to the best vein

- **Sharp glass everywhere.** Every card, menu, button, switch and tooltip of SkyGlass is drawn at your screen's own resolution now:
  round corners are really round (no more steps at GUI scale 3 or 4), edges are soft and one screen pixel fine, outlines are thin lines,
  shadows fade out smoothly and the light on the top edge of the glass is a fine line. Switches and sliders glide without jumping.
- **One theme: Glassy.** SkySupra and Cupertino are gone; if you used one of them you get Glassy.
- **Commissions card, new:** a calm glass card with SkyGlass's own icons for every commission of the Dwarven Mines, the Crystal Hollows
  and the Glacite Tunnels (events too) - Mithril as Mithril ore, a Golden Goblin as a golden goblin, each gemstone in its colour. The
  bars run from red over yellow to green, the percentage takes the same colour, a done one turns green with a tick.
- **Dwarven Mines commissions: one straight line.** No more path with stops: a line on the ground leads straight to the best vein of the
  commission's area. Mithril: the vein with the most blocks that break fast (grey wool). Titanium: where Titanium is - when none is
  loaded, the best fast Mithril. It never leads out of the area; at the vein the line goes away until the vein is mined out.
- **Voidgloom beacon:** a line from you to the beacon and its seconds over it (and in the middle of the screen) until it goes off.
- **Slayer card only during a quest:** it is gone when no quest runs - also right after a failed or cancelled one.
- **Rare drops: only the rare ones.** The drop that flies into your inventory (and its show) comes only for VERY RARE and rarer drops,
  pet drops, Epic and better items or drops worth a million. Enchanted Ender Pearls, Enchanted Ice and the like stay a normal chat line.
  Ghost grinding: only Sorrow, Ghostly Boots and the Bag of Cash fly in.
- **HUD editor: only what is on screen.** It lists the cards you saw in the game just before - no more grey stand-ins everywhere.
  "Show all" brings the others back to place them.
- **Aetherion comes by itself:** turn on "Use Aetherion" (Settings > Aetherion) and SkyGlass downloads the pack from GitHub - 36 MB,
  once - checks it and turns it on. No file to move. A pack you put into the resource pack folder yourself is used as it is.
  When Catharsis or Entity Texture Features is missing, the page has a button that opens that mod's page on Modrinth.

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

## 1.10.4

* The commission block ESP boxes the **whole vein**: every block of the material that hangs together with the block the path leads to -
  the ones inside and behind too, seen through the others (up to 256 blocks, 14 blocks around).

## 1.10.3

* **Commission block ESP** is always in your **accent colour**, with a strong fill, and **stays** when you have arrived; the path and its
  label go away as soon as you are within about six blocks of the block it led to.
* **Finished commissions are green** in the Commissions menu (a green tile and border behind the item whose lore says COMPLETED).
* **Titles** are bold: a blue **READY** with a blue shadow, a pink **DONE** with a pink shadow; the short chat lines use the same colours.
* The **Alerts card** is gone from the scoreboard (HUD > *Alerts card* brings it back).

## 1.10.2: READY / DONE titles, instant guide

* **Titles** in the accent colour, big in the middle of the screen (*Mining > READY / DONE titles*): **READY** when your pickaxe ability is
  available again, **DONE** when a commission is complete. Their chat messages are replaced by one short line ("◆ Mining Speed Boost
  READY", "◆ Mithril Miner DONE").
* "You have unspent Tokens of the Mountain! Use /hotm to assign them!" is hidden (*Chat > Hide*).
* The commission guide chooses and aims every tick: the pointer and path are there at once after `/skyglass comm`, the Commissions menu or
  a mined-out vein (the ore scan repeats every half second).

## 1.10.1: path in the air, commission guide stops at the vein

* **Path in the air** (*Tools > Navigation > Path in the air + pointer in view*, on by default): the path line floats at chest height, and
  a bright pointer starts right in front of your face - wherever you look - and runs to the path a few blocks ahead, so the way is always
  in view. While no path is found yet the pointer goes straight to the target.
* **Commission guide**: when you reach the vein the path **goes away**. It comes back when the vein is mined out - no more of the
  commission's material within 20 blocks - and then leads to the next vein or gemstone of the **same commission**; or when you open the
  Commissions menu (Royal Pigeon), which starts it again whether the commission is done or not.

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
