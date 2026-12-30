package dev.skyglass.settings;

import java.util.Map;

/**
 * Shorter names on the pages of the settings (28.12.2026, asked for: calmer, easier to read). The full title stays the setting's name - the search, own widgets, the AI and
 * the saved lists go by it - and shows at the foot of the window while the mouse is on the row, where no note says it already.
 */
final class ShortNames {
	private ShortNames() {
	}

	static final Map<String, String> SHORT = Map.ofEntries(
			Map.entry("Wiki page of an item (in menus)", "Item wiki"),
			Map.entry("What an item is used in (in menus)", "Item uses"),
			Map.entry("Tooltips: only the name while held", "Hold for name only"),
			Map.entry("Route: add a waypoint where I stand", "Route: add waypoint here"),
			Map.entry("Route: take back the last waypoint", "Route: undo waypoint"),
			Map.entry("/warp torrhus (after the Safari)", "/warp torrhus after Safari"),
			Map.entry("Your course: start, then finish", "Course start and finish"),
			Map.entry("Glass buttons, sliders, fields, tabs", "Glass controls"),
			Map.entry("No blur behind menus in the game", "Disable menu blur"),
			Map.entry("Soft glow behind cards and items", "Card and item glow"),
			Map.entry("Lava in the accent colour, with waves", "Animated accent lava"),
			Map.entry("Hide overlays while Tab is held", "Hide overlays on Tab"),
			Map.entry("Big show on a SkyBlock level up", "SkyBlock level-up effects"),
			Map.entry("Rare drops fly into your inventory", "Flying rare drops"),
			Map.entry("Bazaar order filled, auction sold", "Bazaar and auction sales"),
			Map.entry("Tab suggestions (/warp, /joininstance …)", "Warp and join suggestions"),
			Map.entry("Long coin numbers short (1.23M)", "Short coin amounts"),
			Map.entry("A warp on cooldown is sent again", "Retry warps on cooldown"),
			Map.entry("\"Unspent Tokens of the Mountain\"", "Unspent Mountain tokens"),
			Map.entry("Sky Mall / Lottery / Beekeeper buffs", "Mining event buffs"),
			Map.entry("Slayer minibosses and kill heal", "Slayer minibosses and healing"),
			Map.entry("Books: short name in the corner", "Short book labels"),
			Map.entry("Ignore clicks on blank menu panes", "Ignore blank menu clicks"),
			Map.entry("No pickaxe ability on your own island", "Disable island pickaxe skill"),
			Map.entry("Garden: a fishing rod breaks no crop", "Rod protects Garden crops"),
			Map.entry("SkyBlock Guide: how far each task is", "SkyBlock Guide progress"),
			Map.entry("Crafting grid framed in Craft Item", "Crafting grid outline"),
			Map.entry("Empty panes do nothing when clicked", "Ignore empty panes"),
			Map.entry("Drill fuel as a bar on the item", "Drill fuel bar"),
			Map.entry("Minion: next tier and what you have", "Minion upgrade progress"),
			Map.entry("Shops: coins per Bit, Copper, Mote …", "Coins per shop currency"),
			Map.entry("Shops: card with the best offers", "Best shop offers"),
			Map.entry("Calendar times in your clock time", "Calendar in local time"),
			Map.entry("Search overlay (AH, Bazaar, Museum)", "AH, Bazaar and Museum search"),
			Map.entry("Hub Selector: players on each hub", "Hub player counts"),
			Map.entry("RNG Meter: your chosen drop framed", "Highlight RNG Meter choice"),
			Map.entry("Power Stones Guide: learned or not", "Learned power stones"),
			Map.entry("New Year Cakes: the years you miss", "Missing cake years"),
			Map.entry("Experiments: a hint without the Guardian pet", "Missing Guardian warning"),
			Map.entry("Reforge list beside the Blacksmith", "Blacksmith reforge list"),
			Map.entry("Protect reforges from reforge stones", "Protect stone reforges"),
			Map.entry("Estimated value: also what it is made of", "Include material value"),
			Map.entry("Stars: next one and all, salvage", "Star and salvage costs"),
			Map.entry("Locked gemstone slots: the cost", "Gem slot unlock costs"),
			Map.entry("Museum: donated (green) or not (red)", "Museum donation status"),
			Map.entry("Personal Compactor / Deletor: what is set in it", "Compactor and Deletor contents"),
			Map.entry("Dyed armour: the colour as a hex code", "Armour dye hex code"),
			Map.entry("Trophy fish: Magmafish from its fillet", "Trophy fish fillet yield"),
			Map.entry("Menu progress and remaining amounts", "Menu progress and amounts"),
			Map.entry("Left Alt: recorded stock and stack space", "Left Alt: stock and space"),
			Map.entry("Left Alt: stack prices and market comparisons", "Left Alt: market prices"),
			Map.entry("Levels as numbers (Sharpness 7)", "Numeric enchant levels"),
			Map.entry("Pets menu: your active pet framed", "Highlight active pet"),
			Map.entry("Remember the chests on your island", "Remember island chests"),
			Map.entry("/bp - and /ec -: the page you had open last", "Last /bp and /ec page"),
			Map.entry("\"Today\" card: the next three todos", "Today: next three tasks"),
			Map.entry("Foraging and combat money cards", "Foraging and combat profit"),
			Map.entry("Crosshair marks a ghost in reach", "Ghost in reach indicator"),
			Map.entry("Outline in the block's own colour", "Match outline to block"),
			Map.entry("DONE title when a commission is complete", "Commission complete title"),
			Map.entry("Finished commissions framed in the menu", "Highlight done commissions"),
			Map.entry("Short title for a Glacite commission", "Glacite task title"),
			Map.entry("A soft tick when it turns green", "Green status sound"),
			Map.entry("Puzzler: the block to mine, boxed", "Puzzler block outline"),
			Map.entry("Powder chests: glow, seconds, lock", "Powder chest hints"),
			Map.entry("How many wait, over the crosshair", "Queue above crosshair"),
			Map.entry("Title at 25 s left, then 30 s quiet", "25-second warning"),
			Map.entry("Metal detector: treasure chest ESP", "Metal detector chest ESP"),
			Map.entry("Best guess while not certain (gold)", "Show likely location in gold"),
			Map.entry("Worm membrane fishing: title at your cap", "Worm cap title"),
			Map.entry("Card: worms, Scathas, next spawn", "Worm and Scatha tracker"),
			Map.entry("Entrance outline in the tunnels", "Tunnel entrance outline"),
			Map.entry("Over each corpse: the key it needs, and yours", "Corpse key requirements"),
			Map.entry("Pristine: sparkles, +gems, combo", "Pristine effects and combo"),
			Map.entry("Pristine combo card next to the hotbar", "Pristine combo at hotbar"),
			Map.entry("Luck shows: Mineshaft, Goblins, stamps", "Mineshaft and event effects"),
			Map.entry("Confetti on a finished commission", "Commission confetti"),
			Map.entry("Boss ESP: box and health through walls", "Boss ESP and health"),
			Map.entry("Voidgloom beacon: box, line and timer", "Voidgloom beacon tracker"),
			Map.entry("Small bosses of an area glow (ESP)", "Area miniboss ESP"),
			Map.entry("Items on the ground: name and worth", "Drop names and values"),
			Map.entry("Quiet boss fight: its sounds off", "Mute boss sounds"),
			Map.entry("No enderman particles in the End", "Hide Enderman particles"),
			Map.entry("Cheap drop lines out of the chat", "Hide cheap drop messages"),
			Map.entry("Hand swings on right-click abilities", "Swing on item ability"),
			Map.entry("Bite alert, timer, rare creatures", "Bite and rare catch alerts"),
			Map.entry("Big entrance for mythic catches", "Mythic catch effects"),
			Map.entry("Good / great / outstanding catches", "Catch quality alerts"),
			Map.entry("Rare catch: tell your party where", "Share rare catch location"),
			Map.entry("Kill alert: cap reached or 5 minutes", "Kill alert at cap or 5 min"),
			Map.entry("Bite and its countdown as a title", "Bite countdown title"),
			Map.entry("Rare creatures nearby: health and glow", "Rare creature health and glow"),
			Map.entry("Title when your bait changes, warning when it runs out", "Bait changes and warnings"),
			Map.entry("Title for a cocooned sea creature", "Cocooned creature title"),
			Map.entry("Lootshare ring around rare creatures", "Rare creature lootshare ring"),
			Map.entry("Totem: title 30 s before it ends", "Totem 30-second warning"),
			Map.entry("Titles: ball caught, all 20 treats, the event ends", "Beach ball event titles"),
			Map.entry("The crop's icon on farming tools", "Crop icons on tools"),
			Map.entry("A fishing rod breaks nothing on the Garden", "Protect crops from rods"),
			Map.entry("Slower mouse with a farming tool", "Lower farming sensitivity"),
			Map.entry("With the farming weight per hour", "Farming weight per hour"),
			Map.entry("Pests and your loadout for them", "Pests and loadout"),
			Map.entry("Infested plots: border and number", "Infested plot outlines"),
			Map.entry("Title before the pest cooldown ends", "Pest cooldown warning"),
			Map.entry("Title when a pest trap is full or without bait", "Pest trap alerts"),
			Map.entry("Title when a plot's spray is over", "Plot spray expiry"),
			Map.entry("Pests by kind on the profit card", "Pest types on profit card"),
			Map.entry("Title when the visitor queue is full", "Visitor queue full title"),
			Map.entry("Anita: medal offers and Fortune upgrades", "Anita offers and upgrades"),
			Map.entry("Card: what to feed it (organic matter, fuel)", "Composter supply card"),
			Map.entry("Title when the composter runs out", "Empty composter title"),
			Map.entry("A visitor's rewards in one line", "Compact visitor rewards"),
			Map.entry("Plain tree breaking: no turning logs", "Disable log rotation"),
			Map.entry("Helix trees: the blocks to cut now", "Helix tree cut markers"),
			Map.entry("A mob that fell from a tree glows", "Highlight fallen tree mobs"),
			Map.entry("Hide the Sweep Details chat lines", "Hide Sweep Details"),
			Map.entry("Contest result in one chat line", "Compact contest results"),
			Map.entry("Moonfall and Thunderstorm times", "Moonfall and storm times"),
			Map.entry("Highlight full honeyhives, lushlilacs, sea lumies, veilshrooms", "Highlight ripe plants"),
			Map.entry("Ruby Veilshroom: when it grows back", "Ruby Veilshroom regrowth"),
			Map.entry("Lasso progress under the crosshair", "Lasso progress indicator"),
			Map.entry("A mob met for the first time glows", "Highlight new mobs"),
			Map.entry("Each shard pops up with its value", "Shard value popups"),
			Map.entry("Critter Capsule flight and target", "Critter Capsule trajectory"),
			Map.entry("Aim point for critters that walk", "Aim at moving critters"),
			Map.entry("Arachne, brood and keepers glow", "Highlight Arachne and brood"),
			Map.entry("Quest and boss success animations", "Quest and boss animations"),
			Map.entry("Pablo's requested flower and nearby boss spawn", "Pablo flower and boss spawn"),
			Map.entry("Geyser square (Steaming-Hot Flounder)", "Flounder geyser marker"),
			Map.entry("Spirit Leap: classes on the heads", "Spirit Leap class labels"),
			Map.entry("Secret ESP: chests, levers, essence, key", "Dungeon secret ESP"),
			Map.entry("Fire Freeze: circle on the floor", "Fire Freeze floor circle"),
			Map.entry("Guardians glow in their own colours", "Guardian colour outlines"),
			Map.entry("Where to push him from (Master Mode)", "Master Mode push position"),
			Map.entry("Reward chest value, cost and profit", "Reward chest profit"),
			Map.entry("Remind me a minute before events", "One-minute event reminder"),
			Map.entry("New Year Cake not picked up yet", "Unclaimed New Year Cake"),
			Map.entry("Dark Auction: item and bid on the board", "Dark Auction item and bid"),
			Map.entry("Title when Split or Steal is ready", "Split or Steal ready title"),
			Map.entry("Item pulses: spade, wands, blades", "Spade, wand and blade pulses"),
			Map.entry("Rare mobs through walls, with a line", "Rare mob ESP and line"),
			Map.entry("Shuriken status above the crosshair", "Shuriken status"),
			Map.entry("What you dig out as one chat line", "Compact dig messages"),
			Map.entry("Diana: warp to the burrow or the shared mob", "Diana: warp to dig or mob"),
			Map.entry("Diana: show warp hint when it saves", "Diana: warp shortcut hint"),
			Map.entry("Diana: tell the party where my rare mob is", "Diana: share rare mob location"),
			Map.entry("Diana: tell the party the rare mob's health", "Diana: share rare mob health"),
			Map.entry("Waypoints for mobs your party shares", "Party mob waypoints"),
			Map.entry("Tell the party my rare mob's health", "Share rare mob health"),
			Map.entry("Party: coordinates without a mob's name", "Share unnamed coordinates"),
			Map.entry("Show: coordinates without a mob's name", "Show unnamed coordinates"),
			Map.entry("Title when the best upgrade can be paid", "Best upgrade ready title"),
			Map.entry("Keys 1 to 7 click the employees", "Employee keys 1–7"),
			Map.entry("Hide horses while holding the Horsezooka", "Hide horses with Horsezooka"),
			Map.entry("Guide progress and claim markers", "Guide progress and claims"),
			Map.entry("Enigma Souls and nearest missing soul", "Nearest missing Enigma Soul"),
			Map.entry("Kloon matching buttons and terminal count", "Kloon button and terminal aid"),
			Map.entry("Nearest unrecorded Kloon terminal", "Nearest new Kloon terminal"),
			Map.entry("Crux and Living Cave nameplates", "Crux and cave nameplates"),
			Map.entry("Agaricus timer after targeting a brown mushroom", "Agaricus mushroom timer"),
			Map.entry("Visible landing surfaces of invisible blocks", "Invisible block landings"),
			Map.entry("Living Metal ore and next nearby spawn", "Living Metal spawns"),
			Map.entry("Timite respawn estimates with Time Gun", "Time Gun respawn times"),
			Map.entry("Blobbercyst and Bacte tentacle nameplates", "Blobbercyst and Bacte labels"),
			Map.entry("Bloodfiend fight and Mania timer", "Bloodfiend and Mania timer"),
			Map.entry("Healing Melon reminder at 40% health", "Healing Melon at 40% HP"),
			Map.entry("Twinclaws, Mania, Stake, Spring and Ichor warnings", "Vampire attack warnings"),
			Map.entry("Killer Spring and Blood Ichor nameplates", "Spring and Ichor labels"),
			Map.entry("Blood Effigies: place and time (ESP)", "Blood Effigy ESP and timers"),
			Map.entry("Path line in the air, from your view", "First-person path line"),
			Map.entry("Shortest way through the air (teleport)", "Shortest teleport route"),
			Map.entry("Automatically skip missed waypoints", "Skip missed waypoints"),
			Map.entry("Show the real way: walk, warp or wall", "Walk and warp route preview"),
			Map.entry("While recording a route: every warp adds a waypoint", "Record warps as waypoints"),
			Map.entry("Kills to the next and the last tier in the tooltip", "Tier kill counts in tooltip"),
			Map.entry("Tell me when an answer is ready", "Answer notification"),
			Map.entry("My role, progress and achievements", "Role and achievements"),
			Map.entry("The looks others gave their names", "Show custom name styles"),
			Map.entry("A line when a SkyGlass user comes online", "SkyGlass login alerts"),
			Map.entry("Show me to other SkyGlass users", "Visible to SkyGlass users"),
			Map.entry("Keep the item list and prices between starts", "Remember items and prices"),
			Map.entry("Search the item in the Bazaar or AH (in menus)", "Search in Bazaar or AH"),
			Map.entry("Missing ingredient from the sacks (in menus)", "Get ingredient from sacks"),
			Map.entry("SkyGlass diamond for the SkyBlock menu", "SkyBlock menu as a diamond"),
			Map.entry("FancyCrosshair's design in third person, too", "FancyCrosshair in third person"),
			Map.entry("Marked players: name coloured in the chat", "Colour marked players"),
			Map.entry("Big show when a pet reaches its top level", "Pet at its top level"),
			Map.entry("Note when you were on a server lately", "Server visited lately"),
			Map.entry("Title when you may rejoin after a kick", "Rejoin after a kick"),
			Map.entry("No Gummy Polar Bear in the Smoldering Tomb", "Gummy Polar Bear missing"),
			Map.entry("Players' lines without brackets and rank", "Hide brackets and ranks"),
			Map.entry("Ironman and Bingo sign beside the level", "Ironman and Bingo signs"),
			Map.entry("Other players' deaths, except near you", "Deaths of others"),
			Map.entry("Essence balances and Community Shop upgrades", "Essence and Community Shop"),
			Map.entry("Long tooltips scroll with the mouse wheel", "Scroll long tooltips"),
			Map.entry("Valuable items: not sold to an NPC by a plain click", "Protect valuable items"),
			Map.entry("Items that ripen: a second right click to use them", "Protect items that ripen"),
			Map.entry("Quick crafting: armour, weapons, accessories need Ctrl + click", "Protect quick crafting"),
			Map.entry("Anvil: books that combine get a frame", "Anvil: matching books"),
			Map.entry("Your XP levels under a cost in levels", "Your XP under level costs"),
			Map.entry("Recipes: R over an item, U for its uses", "Recipes with R and U"),
			Map.entry("Keep copies of market and Crimson menus", "Save menu copies"),
			Map.entry("Chosen power and template, rewards to claim", "Mark chosen and claimable"),
			Map.entry("Superpairs: only the RNG items stay uncovered", "Superpairs: only RNG items"),
			Map.entry("Collection: next tier and what it unlocks", "Next collection tier"),
			Map.entry("Items that grow while held: time held", "Time held on growing items"),
			Map.entry("Goals, records and the running number", "Goals and records"),
			Map.entry("Pickaxe ability: ring at the crosshair", "Pickaxe ability ring"),
			Map.entry("HotM and HotF perk costs in the tooltip", "HotM and HotF perk costs"),
			Map.entry("Fetchur: what he wants, in plain words", "What Fetchur wants"),
			Map.entry("King Talisman: Kings spoken to, the next new one", "King Talisman helper"),
			Map.entry("Line to the chest with the least time", "Line to the next chest"),
			Map.entry("Powder card: powder per hour and chest drops", "Powder card"),
			Map.entry("Crystal Nucleus: where each crystal goes", "Crystal Nucleus labels"),
			Map.entry("Scatha farming: alert when a worm comes", "Worm and Scatha alert"),
			Map.entry("Cold: time left, titles, frost at the edges", "Cold warning"),
			Map.entry("Scoreboard: what this block adds to the pity", "Pity per block"),
			Map.entry("Scoreboard: what leaving pays now", "Mineshaft payout"),
			Map.entry("Deep Caverns: the Lift Operator of your layer", "Way to the Lift Operator"),
			Map.entry("Break timer with ping offset", "Break timer"),
			Map.entry("Boss alert: a big title and three notes", "Boss alert"),
			Map.entry("Titles: boss, slain + time, failed", "Slayer titles"),
			Map.entry("Park: every miniboss until you hit it once", "Park minibosses"),
			Map.entry("Sven: title before the pups come", "Sven: pups warning"),
			Map.entry("BOSS SOON when the quest is 90% full", "Boss soon at 90%"),
			Map.entry("Boss card: health, hits, time left", "Boss card"),
			Map.entry("Goal in the card: recipe steps, big show on the drop", "Goal in the card"),
			Map.entry("RNG Meter: a title when no drop is chosen", "RNG Meter reminder"),
			Map.entry("A title when your orb or lantern runs out", "Orb runs out"),
			Map.entry("After a boss: the key that calls Maddox", "Call Maddox after a boss"),
			Map.entry("Rare creature slain: stamp with the time", "Rare creature slain"),
			Map.entry("Party's rare catches: title and way", "Rare catches of the party"),
			Map.entry("Names and worth over what lies on the ground", "Names over dropped items"),
			Map.entry("Legion / Bobbin' Time: players and bobbers near you", "Legion and Bobbin' Time"),
			Map.entry("Where the beach ball comes down", "Beach ball landing spot"),
			Map.entry("Title before the end of a lane", "End of a lane"),
			Map.entry("Title when to change your loadout", "Change your loadout"),
			Map.entry("Title when pests spawn", "Pests spawned"),
			Map.entry("Configure Plots: plots with pests framed", "Mark plots with pests"),
			Map.entry("How long you would farm what is missing", "Time to farm missing items"),
			Map.entry("Rare reward: gold frame, Refuse locked", "Protect rare offers"),
			Map.entry("Shopping list on the scoreboard", "Visitors' shopping list"),
			Map.entry("Title 5 seconds before a crop milestone", "Crop milestone soon"),
			Map.entry("After Jacob's contest: blocks and BPS, a personal best", "Contest result"),
			Map.entry("Crop Milestones and Crop Upgrades: the tier as a number", "Crop tiers as numbers"),
			Map.entry("Jacob's menu: the next contests in your time", "Contest times"),
			Map.entry("In its menus: organic matter, fuel and upgrades as numbers", "Composter menu numbers"),
			Map.entry("Trees being cut: progress through walls", "Progress of trees"),
			Map.entry("Tree gift title: your share of the tree", "Tree gift title"),
			Map.entry("Tree gift, bonus gifts, Queen Bee moments", "Tree gift lines"),
			Map.entry("Protected trees: label and a title when you hit one", "Protected trees"),
			Map.entry("Honeyhives: an hour after looting", "Honeyhive timers"),
			Map.entry("Hide Hypixel's own lasso bar over the mob", "Hide Hypixel's lasso bar"),
			Map.entry("Empty Huntrap: no click in the toolkit", "Protect empty Huntraps"),
			Map.entry("Hideonleaf / Hideonsun route off / on", "Hideonleaf and Hideonsun route"),
			Map.entry("Attribute Menu: the shards you still need", "Missing shards"),
			Map.entry("Hunting Box: card with what your shards are worth", "Shard value card"),
			Map.entry("Attribute levels and shards on their icons", "Levels on attribute icons"),
			Map.entry("Safari guide: path to the next critter", "Safari guide"),
			Map.entry("Way to your animal and back to Trevor", "Way to animal and Trevor"),
			Map.entry("Her chat lines only near her Sanctuary", "Arachne's lines only near her"),
			Map.entry("When a miniboss is back, on the board", "Miniboss return times"),
			Map.entry("Heavy Pearls: the shortest round and the way out", "Heavy Pearls route"),
			Map.entry("Who he is, before the ceiling shows it", "Find Livid early"),
			Map.entry("HOLD when he changes (Master Mode)", "Hold when he changes"),
			Map.entry("Title when the Enchanted Time Clock is ready", "Enchanted Time Clock ready"),
			Map.entry("Rare mobs: health, loot share ring, titles", "Rare mob helper"),
			Map.entry("Warning when you dig without a Griffin", "No Griffin warning"),
			Map.entry("Join when a leader I asked invites me", "Join parties I asked for"),
			Map.entry("Tell the party when I dig one of them out", "Tell the party my rare mobs"),
			Map.entry("Answer party commands (!burrows, !since ...)", "Answer party commands"),
			Map.entry("Eggs, new rabbits, duplicates, barn full", "Egg and rabbit titles"),
			Map.entry("Helper: upgrades framed, card beside the menu", "Chocolate Factory helper"),
			Map.entry("Stray rabbits framed, with sound and title", "Stray rabbits"),
			Map.entry("Wooden buttons for the Buttons Enigma Soul", "Buttons Enigma Soul"),
			Map.entry("Punchcard: glow players you have not punched", "Punchcard players"),
			Map.entry("Frozen treasures in the Glacial Cave (ESP)", "Frozen treasures"),
			Map.entry("Etherwarp: outline of the block you would land on", "Etherwarp target"),
			Map.entry("My Diana numbers and what I wear on my profile", "Public Diana profile"),
			Map.entry("SkyGlass's title and pause menu", "Title and pause menu"),
			Map.entry("SkyGlass's picture behind the menus", "Picture behind the menus"));

	/** Keep the full explanation for hover, search and the AI. */
	static String note(Opt o) {
		return switch (o.title) {
			case "Route: record on / off" -> "Saves a new route and shows its waypoints";
			case "Mode" -> "HUD, chat and tooltips stay dark";
			case "SkyGlass's own letters" -> "Off uses the game font";
			case "Flowing light" -> "Light moves across all glass surfaces";
			case "RRV and SkyRecipes in glass" -> "Requires a supported recipe mod";
			case "SkyGlass Icons pack" -> "Reloads resources when switched";
			case "Menu buttons in SkyGlass style" -> "Includes back, close and navigation buttons";
			case "Ghost overlay pack" -> "Reloads resources when switched";
			case "FPS brake" -> "Reduces effects at low FPS. See /sg perf";
			case "Render optimizer" -> "Limits distant entities and explosions";
			case "Fast warps with shaders" -> "Iris prepares island shaders at startup";
			case "Crown of Avarice HUD" -> "Tracks coins spent and milestones";
			case "Now playing (Spotify)" -> "Windows and Linux. Try /sg music next";
			case "Discord status" -> "Custom text with /sg discord text";
			case "Bits available" -> "Open the Booster Cookie menu once";
			case "Skill goal" -> "Try /sg goal farming 30";
			case "Other effects running out" -> "One-minute expiry warning";
			case "Your chat rules" -> "Hide, recolour or replace messages";
			case "Level numbers on items" -> "Pets, books, minions, potions and more";
			case "Item lock" -> "L locks an item. Ctrl + L locks a hotbar slot";
			case "Shops: what you can pay for" -> "Green marks affordable offers";
			case "Guards against the wrong click" -> "Dims invalid items and blocks mistakes";
			case "Valuable items: not sold to an NPC by a plain click" -> "Ctrl + click overrides the sale guard";
			case "Items that ripen: a second right click to use them" -> "Includes Jyrre bottles and truffles";
			case "Quick crafting: armour, weapons, accessories need Ctrl + click" -> "Amber marks protected crafts";
			case "SkyBlock Guide: how far each task is" -> "Green means done. Gold marks open tasks";
			case "Crafting grid framed in Craft Item" -> "Separates the nine slots from the result";
			case "Search overlay (AH, Bazaar, Museum)" -> "Shows suggestions and eight recent searches";
			case "Keep the previous search" -> "Typing replaces the previous query";
			case "Auction House & Bazaar menus" -> "One click per server action";
			case "Markets: prices on the offers" -> "Hover to compare offers";
			case "Keep copies of market and Crimson menus" -> "Saved locally in config/skyglass/menus";
			case "Trading helpers" -> "BIN, order and trade tools. Off on Ironman";
			case "New Year Cakes: the years you miss" -> "Marks missing years in the Auction House";
			case "The wrong click is not sent" -> "Ctrl + click overrides the guard";
			case "Superpairs: only the RNG items stay uncovered" -> "Includes books and Titanic bottles";
			case "SkyGlass tooltips" -> "Groups stats, gems, enchants and abilities";
			case "Stats: where they come from" -> "Separates upgrades, reforges and gems";
			case "Craft line: what it is made of" -> "Green means owned. Red means missing";
			case "Wand reach as a ring" -> "Shows the target area for your wand";
			case "Accessory Power beside the bag" -> "Missing accessories and upgrade costs";
			case "Loadouts menu" -> "Click once to turn the page, again to equip";
			case "Zealot money card" -> "Tracks drops since the last special Zealot";
			case "Slayer profit card" -> "Subtracts quest costs from drops";
			case "Mining money card" -> "Includes gems and commissions";
			case "Vacuum kill suction" -> "Ghosts flow into your held gauntlet";
			case "Ghosts look like" -> "Makes invisible ghosts visible";
			case "Drops burst into coins" -> "Uses the drop colour for the glow";
			case "Commission mobs glow" -> "Highlights targets for active commissions";
			case "Break timer with ping offset" -> "Green NEXT marks a nearly broken block";
			case "HotM and HotF perk costs in the tooltip" -> "Shows ten levels, max cost and spending";
			case "HotM and HotF tree as pipes" -> "Grey marks locked perks";
			case "Map" -> "Shows the area each location covers";
			case "Metal detector: treasure chest ESP" -> "Marks the estimated chest in Mines of Divan";
			case "Title: ALL TOOLS" -> "Sword, both hammers and diamond axe";
			case "Crystal Nucleus: where each crystal goes" -> "Use /sg nucleus for the next crystal";
			case "Scoreboard: what this block adds to the pity" -> "Requires the Pity widget in Tab";
			case "Exit hologram (green)" -> "Adds a green backdrop to the exit";
			case "Park: every miniboss until you hit it once" -> "Highlights through walls with sound cues";
			case "Miniboss bars at the top" -> "Shows nearby names and health";
			case "Small bosses of an area glow (ESP)" -> "Includes Golden Ghouls and Old Wolves";
			case "Quiet boss fight: its sounds off" -> "Only during your Slayer boss fight";
			case "Rare catch: tell your party where" -> "Sends your coordinates to party chat";
			case "Party's rare catches: title and way" -> "Shows the player and route to their catch";
			case "Bobber timer" -> "Shows seconds in water or lava";
			case "Rows while you fish" -> "Includes nearby mobs, timers and events";
			case "Where the beach ball comes down" -> "Marks the predicted landing spot";
			case "Bounces and treats" -> "Shows progress towards the next treat";
			case "Walk to the beach ball" -> "Hold WASD. Against Hypixel’s rules";
			case "Mouse lock off / on" -> "Releases after one minute of inactivity";
			case "Your stock on Accept Offer" -> "Shows owned, needed and craftable amounts";
			case "Shopping list on the scoreboard" -> "Compares requests with your stock";
			case "Foraging card" -> "Tracks logs, whispers, gifts and toughness";
			case "Honeyhives: an hour after looting" -> "Alerts when a hive is ready";
			case "Protected trees: label and a title when you hit one" -> "Protect with honeycomb to avoid a 1k fee";
			case "Mob ESP: every critter" -> "Uses each mob’s main colour";
			case "Hideonleaf / Hideonsun route off / on" -> "Guides you to the nearest remaining spot";
			case "Short shard lines in chat" -> "Groups repeats. Hover for details";
			case "Hunting Box: card with what your shards are worth" -> "Includes the next level cost";
			case "Attribute levels and shards on their icons" -> "Red marks disabled attributes";
			case "Arachne on the board" -> "Tracks callings and spawn time";
			case "Her chat lines only near her Sanctuary" -> "Hides boss chat elsewhere";
			case "Highlight Endermite nests" -> "Marks End Stone and Obsidian nodes";
			case "Crimson Reputation HUD" -> "Shows rank and progress to the next rank";
			case "Heavy Pearls: the shortest round and the way out" -> "Includes jumps inside the Beast";
			case "Trophy show" -> "Larger effects for rarer catches";
			case "Terminals (Floor 7 / M7)" -> "Highlights the next correct pane";
			case "Fire Freeze timer" -> "Includes ping. Keep the staff in your hotbar";
			case "Guardians, attacks and giant" -> "Tracks respawns and defeated Guardians";
			case "Who he is, before the ceiling shows it" -> "An estimate until the ceiling confirms it";
			case "Where he will appear" -> "Learns from your previous runs";
			case "HOLD when he changes (Master Mode)" -> "Wait for the new ceiling colour";
			case "WRONG: a shadow in the way" -> "Includes hidden shadows and bow hits";
			case "Shadows that come at you" -> "Shows direction and ground markers";
			case "Where to push him from (Master Mode)" -> "Marks where to stand for the portal hit";
			case "The real Livid as a title" -> "Yields to NoammAddons and Odin";
			case "Guildford's races: the way" -> "Stand on the start plate for directions";
			case "Diana card and rare mob titles" -> "Tracks profit, burrows and rare drops";
			case "Burrow from the spade's trail" -> "Checks spade clues against Hub terrain";
			case "Detected burrows, by kind" -> "Colours indicate the burrow type";
			case "Curved way to the next burrow" -> "Uses the burrow colour";
			case "Diana: go for" -> "Skips burrows outside your target";
			case "Diana: chains open at once" -> "Waits before starting another chain";
			case "Burrow particles" -> "Independent of game particle settings";
			case "Item pulses: spade, wands, blades" -> "Shows active item abilities";
			case "Rare mobs: health, loot share ring, titles" -> "Includes Inquisitor, Sphinx and Minos";
			case "Loot roll" -> "Plays for three seconds";
			case "What you dig out as one chat line" -> "Combines mobs, feathers and coins";
			case "Burrow tones" -> "Different tones by burrow type";
			case "SBO Party Finder" -> "Browse listed Diana and fishing parties";
			case "Join when a leader I asked invites me" -> "Only requested leaders for two minutes";
			case "Waypoints for mobs your party shares" -> "Includes party, co-op and public chat";
			case "Tell the party when I dig one of them out" -> "Sends the location of selected mobs";
			case "Sync shared mob deaths" -> "Reports unannounced kills to party chat";
			case "Answer party commands (!burrows, !since ...)" -> "Replies in party chat using your stats";
			case "Helper: upgrades framed, card beside the menu" -> "Green means affordable. Star marks value";
			case "Keys 1 to 7 click the employees" -> "One click per keypress inside the factory";
			case "Rift Helper" -> "Tracks Rift time, Motes and objectives";
			case "Rift Weight" -> "Fetch online or import local JSON";
			case "Gunther's race route" -> "Marks landings and shows race time";
			case "Wooden buttons for the Buttons Enigma Soul" -> "Marks untouched Dreadfarm buttons";
			case "Timecharms secured" -> "Uses your existing profile data";
			case "Mirrorverse routes" -> "Follow the mint path through puzzles";
			case "Frozen treasures in the Glacial Cave (ESP)" -> "Gold marks rare finds through ice";
			case "Chicken Race: the way" -> "Shows the next point for the talisman";
			case "Smooth teleport camera" -> "Smooth third-person movement";
			case "Teleport pulse" -> "Brief glow at both ends";
			case "Minimap" -> "Unexplored areas stay dark";
			case "Mobs in a mineshaft" -> "Includes corpses and the exit";
			case "Tell me when an answer is ready" -> "Chime and first sentence preview";
			case "Voice (push to talk)" -> "Hold the talk key for up to 15 seconds";
			case "Read answers aloud" -> "Talk key stops speech";
			case "SkyGlass AI may work the mod" -> "Allows changes with Undo, excluding privacy";
			case "Send what SkyGlass knows" -> "Shares profile, gear and more per AI request";
			case "SkyGlass role styling" -> "Applies role colours in Tab and chat";
			default -> o.note();
		};
	}

	static String of(Opt o) {
		if (o.kind == Opt.Kind.INFO && o.title.equals("quick-pack (reads large packs faster)")) return "quick-pack loading";
		return SHORT.getOrDefault(o.title, o.title);
	}
}
