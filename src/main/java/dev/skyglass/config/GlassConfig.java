package dev.skyglass.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.skyglass.SkyGlass;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** User configuration, stored as JSON in {@code config/skyglass/config.json}. */
public final class GlassConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static GlassConfig instance = new GlassConfig();

	/** Armor line of a loadout: names "armor" or "wardrobe" (but not the equipment line) and a number. */
	/** Only titles that really name a backpack - "Forge Process (Slot #1)" and friends also end in "(Slot #n)". */
	private static final String BACKPACK_TITLE = "^(.*Backpack.*?)\\s*\\(Slot #(\\d+)\\)$";
	/** "Ender Chest (1/9)", with or without the marker some accounts get after the name. */
	private static final String ENDER_TITLE = "^Ender Chest[^()]*\\((\\d+)/(\\d+)\\)$";
	private static final String ARMOR_LINE = "(?i)^(?!.*equipment).*?(?:armou?r|wardrobe)\\D*?(\\d+)";

	// ---- features -------------------------------------------------------------------------------------------
	public boolean storageOverlay = true;
	public boolean wardrobeOverlay = true;
	public boolean equipmentOverlay = true;
	public boolean loadoutOverlay = false;
	/** Glass chat: rounded panel, channel tabs (All / Public / Party / Guild) and message animations. */
	public boolean chatOverlay = true;
	/** Chat: slide / fade new messages in. */
	public boolean chatAnimations = true;
	/** Chat: clicking a tab also runs /chat party, /chat guild or /chat all (on Hypixel only). */
	public boolean chatSwitchChannel = true;
	/** The glass panel and the tabs also show while the chat is closed (and the chosen channel filter stays on). */
	public boolean chatHudOverlay = true;
	/** Chat: how far (screen units) the chat sits above its vanilla spot; negative moves it down, e.g. when another mod already lifts it. */
	public int chatLift = 0;

	// ---- scoreboard ---------------------------------------------------------------------------------------
	/** Glass scoreboard instead of the vanilla sidebar. */
	public boolean boardEnabled = true;
	/** 0 right middle, 1 right top, 2 left middle, 3 left top. */
	public int boardAnchor = 0;
	/** Set once the board has been moved to the right middle (the default); older configs are moved one time, after that the choice is theirs. */
	public int boardLayoutRev = 8;
	public float boardScale = 1.0f;
	/** Keep vanilla's sidebar on non-SkyBlock boards. */
	public boolean boardOnlySkyblock = false;
	/** "+250" pops next to numbers that change. */
	public boolean boardGains = true;
	/** Smaller and slimmer: place, wallet and the activity you are in with their main lines, in one column in the middle of the screen. */
	public boolean boardCompact = false;
	/** 0 = full (everything), 1 = balanced (the default: what you are doing plus the useful extras), 2 = compact (the least). */
	public int boardMode = 0;
	public boolean boardLobby = false;
	public boolean boardTimePlace = true;
	public boolean boardCurrencies = true;
	public boolean boardPowder = true;
	public boolean boardSlayer = true;
	/** 0 hidden, 1 mayor and minister, 2 with their perks. */
	public int boardMayor = 1;
	/** Profile, level, bank, pet, cookie and essence from the tab list. */
	public boolean boardTabInfo = false;
	/** Objectives, events and every line the parser does not know. */
	public boolean boardOther = false;
	/** "+12k/h" next to numbers that grow. */
	public boolean boardRates = true;
	/** Session time, coins per hour and counters (commissions, double hooks, pests, bosses...). */
	public boolean boardSession = true;
	/** XP per hour and time to the next level for the skill that is being trained. */
	public boolean boardSkill = false;
	/** A few stat lines that matter where you are (mining speed, farming fortune, sea creature chance...). */
	public boolean boardStatLines = false;
	public boolean boardMining = true;
	public boolean boardHotm = false;
	/** Commissions, forges and the pickaxe ability. */
	public boolean boardCommissions = false;
	/** Mining events, cold / heat, mineshaft, fossil dust. */
	public boolean boardMineExtra = true;
	/** Kills left, time to the boss, bosses until the next slayer level. */
	public boolean boardSlayerMath = true;
	public boolean boardGarden = true;
	public boolean boardForaging = true;
	public boolean boardFishing = true;
	/** The End, Crimson Isle, Spider's Den, Dungeons, Kuudra. */
	public boolean boardCombat = true;
	public boolean boardRift = true;
	/** Island name, players x/y, guests, profile type. */
	public boolean boardIsland = false;
	/** Event lines of the sidebar (votes, dungeon, Kuudra, Dojo, Dark Auction, Jacob, Trapper, winter, carnival, queue, ...). */
	public boolean boardEvents = false;
	/** Maxwell's power and tunings. */
	public boolean boardMaxwell = true;
	public boolean boardQuiver = true;
	public boolean boardParty = true;
	public boolean boardCookie = false;
	/** The "www.hypixel.net" line. */
	public boolean boardFooter = false;

	// ---- mining (Skills > Mining) -----------------------------------------------------------------------------
	/** The commission HUD (glass panel with an icon per commission) wherever the tab list has commissions. */
	public boolean mineCommHud = true;
	/** Icons in front of the commissions. */
	public boolean mineCommIcons = true;
	/** 0 right middle, 1 right top, 2 left middle, 3 left top. */
	public int mineCommAnchor = 2;
	/** 0.7 .. 1.5. */
	public float mineCommScale = 1.0f;
	/** The old "Commissions" card on the scoreboard (off: the HUD does it). */
	public boolean mineCommOnBoard = false;
	/** Pink glow on every mob in a Glacite Mineshaft. */
	public boolean mineEspMobs = true;
	/** Fossils (quartz blocks, stairs, slabs, bricks) in a Glacite Mineshaft, light blue. */
	public boolean mineEspFossils = true;
	/** Frozen corpses by type: Lapis blue, Tungsten grey, Umber orange, Vanguard gold. */
	public boolean mineEspCorpses = true;
	/** The "Entrance" hologram of a Glacite Mineshaft, green. */
	public boolean mineEspEntrance = true;

	// ---- glass look -----------------------------------------------------------------------------------------
	public boolean blur = false;
	/** While the tab list key is held, every other overlay of the mod is hidden. */
	public boolean hudHideOnTab = true;
	/** L over an item locks it: it cannot be thrown away. */
	public boolean itemLock = true;
	/** How long the camera glides after a teleport, in milliseconds. */
	public int tpSmoothMs = 120;
	/** The active pet as a round tile with a level ring, bottom right. */
	public boolean petHud = true;
	/** Pet name → its pet item, as learnt from the Pets menu and the chat. */
	public java.util.Map<String, String> petItems = new java.util.HashMap<>();
	/** After a frozen corpse is looted: its loot value minus the key, in chat. */
	public boolean corpseProfit = true;
	/** Command (without the slash) → key code: pressing the key in the game sends the command at once ("@…" = SkyGlass's own: dashboard, wiki). */
	public java.util.Map<String, Integer> keybinds = new java.util.HashMap<>(java.util.Map.of("loadout", 44, "stats", 82, "eq", 86, "wardrobe", 71, "@wiki", 293,
			"@recipe", 82, "@uses", 85));
	/** Minecraft's own menus in the glass look: buttons, sliders, checkboxes, text fields, tabs, scroll bars, pop-ups. */
	public boolean uiGlass = true;
	/** The backdrop of the menus: the glass tint instead of the dark texture. */
	public boolean uiGlassBackground = true;
	/** Lists (options, worlds, servers, key binds) as a glass card with an accent card for the selected row. */
	public boolean uiGlassLists = true;
	/** Toasts (system messages, advancements, recipes) as glass. */
	public boolean uiGlassToasts = false;
	/** The picture behind the menus outside a world: config/skyglass/background.png / .jpg / .gif, or the built-in night sky with glass diamonds. */
	public boolean uiBackdrop = true;
	/** Rainbow neon lines around the screen, also over your own picture. */
	public boolean uiBackdropFrame = false;
	/** Corner radius of big panels (cards use a bit less). */
	public int cornerRadius = 6;
	/** 0.15 .. 0.95 - how dense the glass tint is. */
	public float glassOpacity = 0.25f;
	/** Panel tint, 0xRRGGBB. */
	public int tint = 0x120C1C;
	/** Accent colour, 0xRRGGBB. */
	public int accent = 0x62C4FF;
	/** Lava with its own wave pictures in the accent colour (takes effect after a restart). */
	public boolean lavaAccent = true;
	/** 1.0 .. 2.5 - how wide cards, slots and panels are drawn (1.0 = square slots, narrow cards). */
	public float widthScale = 1.5f;
	/** 0.6 .. 1.0 - storage cell size relative to vanilla 18px slots. */
	public float itemScale = 0.6f;

	// ---- behaviour ------------------------------------------------------------------------------------------
	public boolean persistCache = true;
	public boolean wardrobeHotkeys = true;
	/** Wardrobe and loadouts show the player wearing the armor instead of four symbols. */
	public boolean playerModels = true;
	/** Loadouts: cards per row (the rows continue downwards). */
	public int loadoutColumns = 6;
	/** Loadouts: rows shown (columns x rows cards at most, 6 x 4 = 24). */
	public int loadoutRows = 4;
	/** Coloured tile behind items by SkyBlock rarity, in every overlay. */
	public boolean rarityBackground = true;
	/** 0.2 .. 1.0 - strength of the rarity tile. */
	public float rarityOpacity = 0.2f;
	/** Also tint COMMON items (white). */
	public boolean rarityShowCommon = true;
	/** The tab list as a framed glass card instead of vanilla's dark strip. */
	public boolean tabGlass = true;
	/** 1.0 .. 1.8 - how much wider than its text the tab list's columns are. */
	public float tabWidth = 1.0f;
	/** 0.5 .. 1.2 - size of the whole tab list (smaller = more of the game stays visible). */
	public float tabScale = 1.0f;
	/** Chat: a line repeated within a minute replaces the old one and gets a counter. */
	public boolean chatCompact = true;
	/** Chat: reward blocks (powder / loot chests, tree gifts, commissions) as one line, the full block on hover. */
	public boolean chatCompactBlocks = true;
	public boolean chatHideLobby = true;
	public boolean chatHideWatchdog = true;
	public boolean chatHideWarping = false;
	public boolean chatHideAbility = true;
	public boolean chatHideCombo = true;
	public boolean chatHideFriendGuild = false;
	public boolean chatHideHeal = true;
	public boolean chatHideAutopet = false;
	public boolean chatHideTeleportPad = true;
	public boolean chatHideDailyBuff = true;
	public boolean chatHideBreaker = true;
	public boolean chatHideAds = false;
	/** Load Bazaar / lowest BIN / NPC prices from the internet (Skyblocker's price service hysky.de, Hypixel API) while on Hypixel. */
	public boolean prices = true;
	public boolean priceNpc = true;
	public boolean priceBazaar = true;
	public boolean priceBin = true;
	/** Average lowest BIN of the last day and the last three days. */
	public boolean priceAvg = false;
	/** Motes sell price, only in the Rift. */
	public boolean priceMotes = true;
	public boolean priceShowId = false;
	/** Museum category (and "donated" once the museum menus were opened) in tooltips. */
	public boolean itemMuseum = false;
	/** The day an item was obtained. */
	public boolean itemObtained = false;
	/** Counter of stacking enchantments (Compact, Expertise, Cultivating, ...) towards their next level. */
	public boolean itemStacking = true;
	/** Enchantments in tooltips coloured by level, SkyHanni style. */
	public boolean enchantColors = true;
	/** Enchantments at their highest level shimmer in rainbow colours (else pink). */
	public boolean enchantChroma = true;
	/** Drop the gray description lines under enchantments listed one per line. */
	public boolean enchantHideDesc = true;
	/** Auction / Bazaar search suggestions and the amount calculator on SkyBlock's sign inputs. */
	public boolean signHelper = true;
	/** The last Auction / Bazaar searches (newest first). */
	public java.util.List<String> searchHistory = new java.util.ArrayList<>();
	/** Museum menus: the not-yet-donated items, cheapest first. */
	public boolean museumHelper = true;
	/** Level numbers on pets, books, minions, skill and collection items. */
	public boolean slotText = true;
	/** The SkyBlock event calendar (in your computer's time) next to the inventory. */
	public boolean eventPanel = true;
	/** Crystal Hollows: the map card (areas, structures, you) and the area walls. */
	public boolean hollowsMap = true;
	public boolean hollowsWalls = false;
	/** Every found Crystal Hollows structure as a coloured box at its real height, through walls. */
	public boolean hollowsStructEsp = true;
	/** Estimated value of an item with its upgrades, in its tooltip. */
	public boolean itemEstValue = true;
	/** The value of a chest's contents at the top of the screen. */
	public boolean chestValue = true;
	/** Metal detector (Mines of Divan): works out where the treasure is from the distances it shows. */
	public boolean metalDetector = true;
	/** Wishing compass: two uses from different spots give the place it points to. */
	public boolean wishingCompass = true;
	/** What just went into / out of your inventory, for a few seconds. */
	public boolean pickupLog = false;
	public boolean pickupLogSacks = true;
	public int pickupLogSeconds = 6;
	/** Session profit card (items gained x price, per hour). */
	public boolean profitTracker = true;
	public int profitItems = 8;
	/** The profit card shows all-time numbers (kept in tracker.json) instead of this session's. */
	public boolean trackerAllTime = false;
	/** The value of what a "[Sacks]" message added, at its end. */
	public boolean sackPrices = true;
	/** The path is the shortest way through open space (for teleporting / flying), not the way on foot; walls still block. */
	public boolean navFly = true;
	/** The path line floats at chest height and a pointer starts in front of your face, so it is in view wherever you look. */
	public boolean navAir = true;
	/** The "Alerts" card on the scoreboard (commission to claim, goblin spawned, ...). */
	public boolean boardAlerts = false;
	/** Big READY / DONE titles (pickaxe ability available, commission complete) and their short chat lines. */
	public boolean miningTitles = true;
	/** Slayer: titles for boss spawn, slain (with the time) and failed. */
	public boolean slayerAlerts = true;
	/** Slayer: your boss glows red, minibosses orange. */
	public boolean slayerGlow = true;
	/** Voidgloom: the beacon in a red box and a title. */
	public boolean slayerBeacon = true;
	/** The vanilla status effect icons at the top right are not drawn. */
	public boolean hideEffects = false;
	/** Fishing: bite title and ping, titles for rare sea creatures. */
	public boolean fishingAlerts = true;
	/** The sea creature card: counts, shares, per hour, double hooks. */
	public boolean fishingTracker = false;
	public boolean fishingTrackerTotal = false;
	public int fishingTrackerRows = 6;
	/** Rare sea creatures near you: their health on the card, and a glow. */
	public boolean fishingNearby = true;
	/** A title when this many sea creatures stand around you, or when they have been there for five minutes. */
	public boolean fishingCapAlert = true;
	public boolean fishingTotem = true;
	public boolean vanquisherAlert = true;
	public boolean abilityCooldowns = true;
	public boolean deployableHud = true;
	public boolean hideDamageSplash = true;
	public boolean serverCloseTitle = true;
	public boolean lastServers = true;
	public boolean kickTimer = true;
	public boolean petLevelTitle = true;
	public boolean experimentSolver = true;
	public boolean farmingHud = true;
	public boolean foragingHud = true;
	public boolean lassoHud = true;
	public boolean huntingEsp = true;
	public boolean trophyShow = true;
	public boolean fishingKillTime = true;
	public boolean fishingLootshareRing = true;
	public boolean fishingTotemRing = true;
	public boolean fishingBiteRing = false;
	public boolean fishingCinematic = true;
	public boolean fishingCompactChat = true;
	public boolean trophyCard = false;
	public boolean fishingBiteSound = true;
	public boolean fishingGoldenTimer = true;
	public boolean fishingHideChum = true;
	public boolean fishingRecap = true;
	public boolean gardenPlotBorders = true;
	public boolean sackValue = true;
	public boolean sackHud = false;
	public boolean sackBazaar = false;
	public int sackRows = 8;
	/** The highest block you can build on a Garden plot; the plot boxes end on top of it. 0: automatic (the plot's ground + 10). */
	public int gardenBuildTop = 0;
	public boolean diana = true;
	public boolean dianaShared = true;
	public boolean crimsonAlerts = true;
	public boolean huntingTrajectory = true;
	/** The Critter Capsule's throw: speed in hundredths of a block per tick, gravity in thousandths (to fit it to the real flight). */
	public int capsuleSpeed = 150;
	public int capsuleGravity = 30;
	/** 1.54.1: how thick the capsule's arc is drawn (screen pixels). */
	public int capsuleLineWidth = 7;
	/** 1.54.2: in the Critter Safari: full beehives, floor drops, bells, campfires (while cold) and the Birdfeeder through walls. */
	public boolean safariMarkers = true;
	/** 1.54.3: how thick the Safari's boxes are drawn (screen pixels). */
	public int espLineWidth = 6;
	/** 1.54.3: a thick box around every critter, besides its glow. */
	public boolean critterBoxes = true;
	/** 1.54.3: while you hold a capsule: where to aim at a critter (it walks on), and its name, rarity and catch chance. */
	public boolean capsuleLead = true;
	/** 1.54.3: the Safari card on the HUD (capsules, time, caught per biome, what the bosses need). */
	public boolean safariHud = true;
	/** 1.54.3: a path to the next critter you have not caught yet (a beehive, a floor drop, the Birdfeeder when nothing else). */
	public boolean safariGuide = true;
	/** 1.54.4: Hypixel's turning / falling log while you break a tree is left out - the log simply breaks. */
	public boolean plainTrees = true;
	/** 1.54.4: everything bright (night, caves): the lightmap as with Night Vision - only on your screen. A key switches it. */
	public boolean fullbright = false;
	/** 1.54.5: the trees being cut around you show their progress through walls (fresh ones green). */
	public boolean foragingTrees = true;
	/** 1.54.5: a mob that fell from a tree ("A … fell from the Tree!") glows purple for a minute. */
	public boolean fallenGlow = true;
	/** 1.54.6: Moonfall / Thunderstorm on the Foraging card and as a title (Moonglade, from UTC time). */
	public boolean weatherTimer = true;
	/** 1.54.6: looted honeyhives count down their hour, through walls ("x,y,z" -> when looted). */
	public boolean hiveTimers = true;
	public java.util.Map<String, Long> honeyhives = new java.util.HashMap<>();
	/** 1.54.6: near a Helix tree, the blocks to cut now (beige first, then red). */
	public boolean helixOrder = true;
	/** 1.54.6: a picked Ruby Veilshroom counts down until it grows back. */
	public boolean veilshroomTimer = true;
	/** 1.54.6: a title when a huntrap is full, and which ones on the Foraging card. */
	public boolean huntrapAlert = true;
	/** 1.54.7: Hypixel's tree gift message as one chat line (hover: the whole message). */
	public boolean compactGift = true;
	/** 1.54.7: a title when the Moonglade / Torrhus beacon has no stacks left. */
	public boolean beaconAlert = true;
	/** 1.55.0: in shops that sell for Bits, Copper, Motes …: coins per unit in tooltips and the best ones beside the menu. */
	public boolean shopValue = true;
	/** 1.55.1: in tooltips, what the next star and all stars still cost, and what salvaging gives (Hypixel's item list). */
	public boolean itemStars = true;
	/** 1.55.1: beside the Hunting Box, what your shards are worth and what the next levels cost. */
	public boolean huntingBox = false;
	/** 1.55.2: protected trees (Tree Protection Order) on Galatea and Torrhus: a label over them, a title when you hit one. */
	public boolean protectedTrees = true;
	/** 1.55.2: beside the Composter, the organic matter and fuel that give the most (per coin, or from your sacks on Ironman). */
	public boolean composterCard = false;
	/** 1.55.3: Ctrl+click a line of the open (glass) chat - the whole message goes to the clipboard, without colours. */
	public boolean chatCopy = true;
	/** 1.55.3: in tooltips, what a locked gemstone slot costs to unlock and what a Kuudra armor piece's next prestige costs. */
	public boolean itemGemSlots = true;
	/** 1.55.5: in the Fossil Excavator, the tile most likely to hide the fossil is marked (you click yourself). */
	public boolean fossilSolver = true;
	/** 1.56.0: ore and gemstone ESP - on or off, which kinds (keys of OreEsp.KINDS) and how far (blocks). */
	public boolean oreEspOn = false;
	public java.util.Set<String> oreEsp = new java.util.HashSet<>(java.util.List.of("titanium"));
	public int oreEspRange = 48;
	/** 1.56.0: the Glacite cold - time until -100 on the board, titles at -50/-75/-90, frost at the screen's edges. */
	public boolean coldMeter = true;
	/** 1.56.0: the break timer under the crosshair - green ("NEXT") once the block is as good as broken (its time minus your ping). */
	public boolean breakTimer = true;
	public int breakTimerLead = 0;
	public boolean breakTimerSound = false;
	/** 1.56.0: over each frozen corpse its kind and the key it needs (and how many you have). */
	public boolean corpseKeys = true;
	/** 1.56.0: a short pop when Titanium turns up right next to you. */
	public boolean titaniumAlert = true;
	/** 1.56.0: Crystal Hollows worms - Scatha farming card and pops; worm membrane fishing count with a title at wormCap. */
	public boolean wormTracker = true;
	public boolean wormFishing = true;
	public int wormCap = 10;
	/** 1.56.0: finished commissions get a green frame in the Commissions menu. */
	public boolean commMenuDone = true;
	/** 1.56.0: the Crystal Nucleus card (crystals placed / found / missing, where, runs) and /sg nucleus. */
	public boolean nucleusHelper = true;
	/** 1.56.0: Fetchur's riddle in plain words, the Puzzler's block boxed, the Deep Caverns' Lift Operator labelled. */
	public boolean fetchurHelper = true;
	public boolean puzzlerSolver = true;
	public boolean deepLift = true;
	/** 1.56.1: Superpairs shows only the remembered cards the RNG meter can give (books, Titanic bottle, upgrades …). */
	public boolean pairsRngOnly = true;
	/** 1.56.3: HotM / HotF calculator - next 10, to max and spent in each perk's tooltip; tokens, powder and totals beside the menu. */
	public boolean hotmCalc = true;
	/** 1.56.5: dungeon solvers - the F7/M7 terminals (what to click framed) and the Three Weirdos (the right chest). */
	public boolean terminalSolver = false;
	public boolean weirdosSolver = false;
	/** 1.56.6: in the Spirit Leap menu each head shows its player's class; dead players darkened. */
	public boolean leapOverlay = false;
	public java.util.List<String> mobEsp = new java.util.ArrayList<>(java.util.List.of("Ghoul|FFFFFF|1", "Littlefoot|000000|1"));
	public boolean foragingTitles = true;
	/** 1.56.7: the tree gift title (your share of the tree) on its own switch, and the size of the tree titles in percent (50-250). */
	public boolean treeGiftTitle = true;
	public int treeTitleSize = 100;
	/** 1.56.7: which mobs of Galatea and Torrhus the hunting ESP shows (mob name -> on); mobs join the list as you meet them. */
	public java.util.Map<String, Boolean> huntMobs = new java.util.TreeMap<>();
	/** A mob met for the first time glows until you decide (off: only the ones switched on in the list). */
	public boolean huntMobsNew = true;
	/**
	 * 1.56.7: the moments (shows of luck: rare drops, level-ups, records, "+1 shard" …) are archived - off for everyone until switched on
	 * again under Notifications. Alerts and the answers to your own keys are not moments.
	 */
	public boolean moments = false;
	/** 1.56.9: while the lasso HUD shows the bar under the crosshair, Hypixel's own tag over the mob is not drawn (it was there twice). */
	public boolean lassoHideTag = true;
	/**
	 * 1.56.8 (asked for: no new HUDs): the cards that came with the data features start off - the Nucleus card, the worm card, the card
	 * of possible fossils and the shop's best offers. What they belong to (labels, alerts, tooltips, the framed tile) works without them.
	 */
	public boolean nucleusCard = false;
	public boolean wormCard = false;
	public boolean fossilCard = false;
	public boolean shopValueCard = false;
	public boolean foragingHideSweepChat = true;
	public boolean foragingHighlight = true;
	public boolean mutePhantoms = true;
	public boolean dungeonSecretEsp = true;
	public boolean dungeonBatEsp = true;
	public boolean dungeonStarredEsp = true;
	public boolean dungeonKeyEsp = true;
	public boolean rewardChestProfit = true;
	public boolean noMenuBlurInGame = true;
	/** Settings changes for configs saved by older versions (see sanitize). */
	public int rev = 8;
	/** Per area page (Mining, Fishing …): which of its features were on when its main switch was turned off, to bring them back. */
	public java.util.Map<String, java.util.List<String>> areaMemory = new java.util.HashMap<>();
	/** The "What do you play?" sheet was shown (0 = not yet: it opens with the settings). */
	public int welcomed = 0;
	/** A one-time hint on the first SkyBlock join that /sg sets SkyGlass up (0 = not shown yet). */
	public int hinted = 0;
	/** 1.52: a pop with the item when an ability cooldown of ten seconds or more has run out. */
	public boolean abilityReady = true;
	/** 1.52: a row of shortcuts above the inventory and SkyBlock's menus (storage, wardrobe, pets ...). */
	public boolean quickNav = true;
	/** 1.52: a title a minute before an event starts (which events: {@link #eventRemind}). */
	public boolean eventReminders = false;
	/** Per event name (see events/SbEvents): remind or not; missing = the event's default. */
	public java.util.Map<String, Boolean> eventRemind = new java.util.HashMap<>();
	/** 1.52: the wiki key over an item opens its page on the official wiki (key "@wiki" in keybinds, F4 unless changed). */
	public boolean wikiLookup = true;
	/** 1.52: R over an item shows its recipe beside the menu, U what it is used in ("@recipe" / "@uses" in keybinds). */
	public boolean recipeView = true;
	/** 1.52, a cleaner screen: no flames in front of you while you burn. */
	public boolean hideFire = true;
	/** 1.52: dying mobs disappear at once (no second lying on their side). */
	public boolean hideDeadMobs = false;
	/** 1.52: no crumbs when blocks break (mining with many players costs fewer frames). */
	public boolean hideBreakParticles = false;
	/** 1.53: Ctrl+F in a menu searches it (the other items dim). */
	public boolean menuSearch = true;
	/** 1.53: the mouse wheel over a menu presses its Next Page / Previous Page. */
	public boolean pageFlip = true;
	/** 1.53: a drill's fuel as a thin bar on its slot. */
	public boolean fuelBar = true;
	/** 1.53: in SkyBlock's anvil, books that combine get a green frame. */
	public boolean anvilHelper = true;
	/** 1.53: beside a minion's menu, its next tier and what it needs. */
	public boolean minionCard = true;
	/** 1.53: a title when a Bazaar order fills or an auction of yours sells. */
	public boolean tradeTitles = true;
	/** 1.53: other players (not NPCs) are not drawn. */
	public boolean hidePlayers = false;
	/** 1.53: experience orbs are not drawn. */
	public boolean hideXpOrbs = false;
	/** 1.53: own short commands, "d" -> "warp dungeon_hub" (see chat/Aliases). */
	public java.util.Map<String, String> aliases = new java.util.HashMap<>();
	/** 1.54: beside the Accessory Bag, its Accessory Power, what is missing, upgrades and recombobulator gains. */
	public boolean accessoryHelper = true;
	/** 1.54: the accessories of each bag page you opened (page -> id -> rarity, "+" when recombobulated) and how many pages it has. */
	public java.util.Map<String, java.util.Map<String, String>> accessoryBag = new java.util.HashMap<>();
	public int accessoryPages = 0;
	/** 1.54: a pet's total XP and how far it is to its last level, in its tooltip. */
	public boolean petXpTooltip = true;
	public boolean commGlaciteTitle = false;
	public boolean skyblockLevelShow = true;
	public boolean petMaxShow = true;
	public boolean pristineCard = true;
	public boolean shardMoments = true;
	public boolean softGlow = false;
	/** How much show SkyGlass puts on: 0 none, 1 minimal (short plain text, no particles), 2 full. */
	public int effects = 1;
	public boolean reforgeHelper = true;
	/** Reforges from a reforge stone (ones the Blacksmith cannot give) are not rolled away by accident. */
	public boolean reforgeProtect = true;
	/** The reforge wanted per kind of item (SWORD/ROD, ARMOR...): the Blacksmith's button stops once the item has it. */
	public java.util.Map<String, String> reforgeTargets = new java.util.LinkedHashMap<>();
	public boolean geyserBox = true;
	public boolean hoppity = true;
	public boolean hoppityCard = true;
	public boolean chocolateHelper = true;
	public boolean chocolateStray = true;
	public boolean riftTimeWarnings = true;
	/** Mobs and blocks glow (outline ESP) up to this many blocks away; farther ones are left out (the outline pass costs per glowing model). */
	public int espRange = 16;
	public boolean geyserHideParticles = true;
	public boolean menuMoments = false;
	public boolean shardCard = false;
	public boolean foragingMoments = true;
	public boolean fishingMoments = true;
	public boolean luckSounds = true;
	public boolean luckDrops = false;
	public boolean damageNumbers = true;
	/** Learnt for the Tab suggestions: your friends, the warps of the Fast Travel menu, the Abiphone contacts. */
	public java.util.Set<String> friends = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
	public java.util.List<String> learntWarps = new java.util.ArrayList<>();
	public java.util.List<String> learntContacts = new java.util.ArrayList<>();
	public boolean damageShort = true;
	public boolean miningFx = true;
	public boolean miningFxSounds = true;
	public boolean miningPristineFx = true;
	public boolean miningLuckFx = true;
	public boolean miningEventBanner = true;
	public boolean miningConfetti = true;
	public boolean miningChestFan = true;
	public boolean miningAbilityRing = true;
	public boolean goblinGlow = true;
	public boolean slayerBossCard = true;
	public boolean slayerTracer = true;
	public boolean slayerSoon = true;
	public boolean slayerHideOthers = true;
	public boolean slayerMechanics = true;
	public boolean slayerBossEsp = true;
	public boolean slayerSessionCard = true;
	/** The best kill time (ms) per boss kind and tier ("REVENANT_4"). */
	public java.util.Map<String, Long> slayerBest = new java.util.HashMap<>();
	/** The slayer level last seen per kind ("Zombie"), to notice a level up. */
	public java.util.Map<String, Integer> slayerLevels = new java.util.HashMap<>();
	public boolean broodmotherAlert = true;
	public boolean cookieReminder = true;
	public boolean fishingTreasureTitles = true;
	public boolean fishingAirAlert = true;
	public boolean fishingHotspots = true;
	public boolean fishingHidePlayersNearBobber = true;
	public int fishingCap = 10;
	/** Other players' fishing hooks are not drawn. */
	public boolean fishingHideHooks = true;
	/** Hypixel's small countdown tag over the bobber is not drawn (the title shows it). */
	public boolean fishingHideTag = true;
	/** Tab suggestions for /warp, /joininstance and other Hypixel commands. */
	public boolean chatSuggest = true;
	/** The three lines of the stash reminder become one. */
	public boolean chatCompactStash = true;
	/** A title for VERY RARE, CRAZY RARE and INSANE drops. */
	public boolean rareDropTitles = true;
	/** The End: zealots glow in a slow rainbow, special ones in gold. */
	public boolean zealotGlow = true;
	/** The End: a gold title when a special zealot spawns. */
	public boolean zealotAlert = true;
	/** The End: the kill count of the Final Destination armour as a card. */
	public boolean endKillsHud = true;
	/** A title in the dragon's colour when a dragon spawns. */
	public boolean dragonAlert = true;
	/** The death sound of endermen is not played. */
	public boolean muteEndermanDeath = true;
	/** Trophy fish titles also for bronze ones. */
	public boolean fishingTrophyBronze = true;
	/** Garden: visitor arrival title and the cost card in a visitor's menu. */
	public boolean visitorHelper = true;
	/** Hide "You have unspent Tokens of the Mountain! Use /hotm to assign them!". */
	public boolean chatHideHotmTokens = true;
	/** Outline the entrance of a Glacite Mineshaft that spawned in the tunnels. */
	public boolean shaftPortal = true;
	/** The commission guide is on (/skyglass comm); kept between starts. */
	public boolean commGuide = true;
	/** The "Today" card: the next three todos of the dashboard (own ones anywhere, the mining ones on the mining islands). */
	public boolean todayHud = true;
	/** Ghost grinding (the Mist): the card with kills and drops per hour, drops that fly into the inventory, ghosts outlined. */
	public boolean ghostCard = true;
	public boolean ghostFly = true;
	public boolean ghostEsp = true;
	/** Light boxes on the next blocks of the followed commission (only ones in sight). */
	public boolean commHighlight = false;
	/** The outline of the commission's blocks takes the colour of the block itself instead of the accent colour. */
	public boolean commGlowBlockColor = true;
	/** Crystal Hollows treasure chests: box, timer and the lock to aim at. */
	public boolean powderChests = true;
	/** Navigation: the path line on the ground, the capsule at the top, pathfinding steps per tick. */
	public boolean navPath = true;
	public boolean navHud = true;
	public int navBudget = 2500;
	/** Coordinates in chat ("x: 12, y: 70, z: -3") get a [Go] button. */
	public boolean chatCoords = true;
	/** Fairy souls: box through walls, and the nearest one as navigation target with /skyglass souls. */
	public boolean fairySouls = true;
	/** Skin texture ids of the fairy soul head (the last part of its texture URL). */
	public java.util.List<String> fairySoulTextures = new java.util.ArrayList<>(java.util.List.of("299ea120bd83d0c81a3c4627f5bce1b12fb03bcb57779c63dcc77e3f4ae8a793"));
	/** Garden: pest boxes, infested plot borders. */
	public boolean gardenPests = true;
	/** Preview of where Aspect of the End / Void / Etherwarp would put you. */
	public boolean tpPreview = false;
	/** The camera glides to where a teleport put you instead of jumping. */
	public boolean tpSmooth = true;
	/** FPS | Ping | TPS in one glass capsule at the top left. */
	public boolean statsHud = true;
	/** Boss bars (SkyBlock's event and objective banners) as glass capsules with a coloured rim. */
	public boolean bossGlass = true;
	public boolean tabFaces = true;
	/** The server's footer text under the tab list ("Ranks, Boosters & more!"). */
	public boolean tabFooter = false;
	/** Ping bars (hidden for entries without a ping, like SkyBlock's widget lines). */
	public boolean tabPing = true;
	/** The player inventory, chests and menus as a rounded glass card with rounded slot tiles. */
	public boolean glassInventory = true;
	/** The hotbar and the off-hand slot as glass. */
	public boolean glassHotbar = true;
	/** Health, mana and experience as glass bars above the hotbar (vanilla's hearts, armour, food and experience bar are hidden). */
	public boolean hudBars = true;
	/** ... only on SkyBlock (elsewhere vanilla's bars stay, so food and armour are not lost). */
	public boolean hudBarsOnlySkyblock = true;
	/** An extra panel with the 27 slots of the main inventory above the status bars. */
	public boolean hudInventory = true;
	/** Hides SkyBlock's own action bar (the numbers are on the bars). */
	public boolean hudHideActionBar = true;
	/** Small defense and vitality bars beside the hotbar. */
	public boolean hudSideBars = true;
	/** The skill XP gain bar above health and mana. */
	public boolean hudSkillBar = true;
	/** The small numbers on the bars. */
	public boolean hudBarText = true;
	/** Item tooltips as glass, with a border in the item's rarity colour. */
	public boolean glassTooltips = true;
	/** The look of everything SkyGlass draws: "glassy" or "supra" (see gui/Theme; removed themes load as glassy). */
	public String theme = "glassy";
	/** The rarity colour as the border of an item's tooltip. */
	public boolean rarityTooltips = true;
	/** Dropped items and items in item frames glow in their rarity colour. */
	public boolean rarityDropped = true;
	/** The same tile behind the items of the vanilla hotbar and the off-hand slot. */
	public boolean rarityHotbar = true;
	/** ... and in every other item grid: the inventory, chests, menus, crafting, anvil, creative, and the item on the cursor. */
	public boolean rarityMenus = true;
	/** Minimum delay between two page-opening commands sent by the overlay. */
	public int commandCooldownMs = 250;
	/** Storage: how many rows of page cards are visible before the grid scrolls. */
	public int storageRows = 4;
	/** Storage: leave out the menu's own button row (close / back / page icons) inside the page cards. */
	public boolean storageHideButtons = true;
	/** Storage: "Farming" and "Hunting" buttons next to Edit that open the toolkit menus. */
	public boolean storageToolkits = true;
	/** Storage: page cards per row (0 = 3). */
	public int storageColumns = 0;
	/** Sets: write the slot number / loadout name in the header of every card. */
	public boolean cardLabels = true;
	/** Sets: 0 = automatic number of columns, otherwise fixed. */
	public int setColumns = 0;

	// ---- screen detection (java regex, matched against the plain container title) ---------------------------
	public String enderChestTitle = ENDER_TITLE;
	public String backpackTitle = BACKPACK_TITLE;
	public String storageTitle = "^Storage$";
	public String wardrobeTitle = "^(?:Wardrobe \\((\\d+)/(\\d+)\\)|\\((\\d+)/(\\d+)\\) Armor Sets)$";
	public String equipmentTitle = "^Your Equipment and Stats$";
	public String equipmentSetsTitle = "^(?:\\((\\d+)/(\\d+)\\) )?Equipment Sets$";
	public String loadoutTitle = "^\\((\\d+)/(\\d+)\\) Loadouts$";
	/** Equipment menu: the slots of necklace, cloak, belt and gloves. */
	public int[] equipmentSlots = {10, 19, 28, 37};
	/**
	 * Loadouts: every line of a loadout's name/lore is tested against these. Group 1 of the first two is the
	 * wardrobe slot / equipment set number the loadout uses; the four extras (Heart of the Mountain, Heart of the
	 * Forest, power stone, tuning) only light up when a line matches.
	 */
	public String loadoutArmorLine = ARMOR_LINE;
	public String loadoutEquipmentLine = "(?i)equipment\\D*(\\d+)";
	public String[] loadoutExtraLines = {"(?i)heart of the mountain|hotm", "(?i)heart of the forest|hotf", "(?i)power stone|accessory power", "(?i)tuning"};

	// ---- favourites -----------------------------------------------------------------------------------------
	public List<String> favoritePages = new ArrayList<>();
	/** Wardrobe / equipment set / loadout favourites by menu ("wardrobe", "eqsets", "loadout"): at most {@link #MAX_FAVORITES}. */
	public java.util.Map<String, List<Integer>> favoriteSets = new java.util.HashMap<>();
	public static final int MAX_FAVORITES = 5;

	/** Where the player put a HUD element in the HUD editor: share of the free space left of / above it (0..1), and its size. */
	public static final class HudPos {
		public float fx;
		public float fy;
		public float scale = 1f;
	}

	/** HUD elements moved in the HUD editor, by id (see HudLayout.ELEMENTS); the others stay at their own spot. */
	public java.util.Map<String, HudPos> hudPos = defaultHudPos();

	/** Where the HUD elements start out (a layout that works on a common screen; the HUD editor moves them). */
	public static java.util.Map<String, HudPos> defaultHudPos() {
		java.util.Map<String, HudPos> m = new java.util.HashMap<>();
		pos(m, "hollows_map", 0.9834123f, 0.006329114f, 1.0f);
		pos(m, "commissions", 0.012772585f, 0.084017195f, 1.05f);
		pos(m, "profit", 0.012121212f, 0.40989944f, 0.9f);
		pos(m, "today", 0.012121212f, 0.62f, 1.0f);
		pos(m, "ghosts", 0.215f, 0.084f, 1.0f);
		pos(m, "end", 0.9830918f, 0.07377049f, 1.0f);
		pos(m, "board", 0.9876847f, 0.5584416f, 1.0f);
		pos(m, "nav", 0.5f, 0.073275864f, 1.0f);
		pos(m, "fishing", 0.25925925f, 0.0891f, 1.0f);
		pos(m, "farming", 0.014634146f, 0.07977737f, 1.0f);
		pos(m, "slayerboss", 0.5f, 0.13267148f, 1.0f);
		pos(m, "bite", 0.5011765f, 0.37857142f, 1.0f);
		pos(m, "lasso", 0.5011905f, 0.29209623f, 1.0f);
		pos(m, "deploy", 0.6712963f, 0.9931507f, 1.0f);
		pos(m, "diana", 0.0121951215f, 0.08285164f, 1.0f);
		pos(m, "foraging", 0.012345679f, 0.07954545f, 1.0f);
		pos(m, "sacks", 0.7419753f, 0.43340164f, 1.0f);
		pos(m, "slayersession", 0.012626262f, 0.084645666f, 1.0f);
		pos(m, "trophies", 0.0055710305f, 0.6352201f, 1.0f);
		pos(m, "shards", 0.008641975f, 0.60119045f, 1.0f);
		pos(m, "hoppity", 0.73292685f, 0.4257028f, 1.0f);
		pos(m, "stats", 0.012903226f, 0.012864494f, 1.0f);
		return m;
	}

	private static void pos(java.util.Map<String, HudPos> m, String id, float fx, float fy, float scale) {
		HudPos p = new HudPos();
		p.fx = fx;
		p.fy = fy;
		p.scale = scale;
		m.put(id, p);
	}

	public static GlassConfig get() {
		return instance;
	}

	public static Path dir() {
		Path p = FabricLoader.getInstance().getConfigDir().resolve("skyglass");
		try {
			Files.createDirectories(p);
		} catch (IOException ignored) {
		}
		return p;
	}

	/**
	 * Sets every feature switch of a config to its start value: on only what SkyBlock players need (settings/Catalog marks them). Set by
	 * SkyGlass before {@link #load} so the config package does not need the settings package.
	 */
	public static java.util.function.Consumer<GlassConfig> essentials = c -> {
	};

	public static void load() {
		Path file = dir().resolve("config.json");
		boolean fresh = true;
		if (Files.exists(file)) {
			try {
				GlassConfig loaded = GSON.fromJson(Files.readString(file), GlassConfig.class);
				if (loaded != null) {
					instance = loaded;
					fresh = false;
				}
			} catch (Exception e) {
				SkyGlass.LOGGER.warn("Could not read config, using defaults", e);
			}
		}
		if (fresh) essentials.accept(instance);
		instance.sanitize();
		save();
	}

	/** Back to the factory look and behaviour; favourites are kept. */
	public static void resetSettings() {
		GlassConfig fresh = new GlassConfig();
		fresh.favoritePages = instance.favoritePages;
		fresh.favoriteSets = instance.favoriteSets;
		essentials.accept(fresh);
		fresh.sanitize();
		instance = fresh;
		save();
	}

	private static Path backupFile() {
		return dir().resolve("config-before-1.48.json");
	}

	private static Boolean backup;

	/** The settings as they were before 1.48 switched every feature but the essential ones off (kept once, never overwritten). */
	public static boolean hasBackup() {
		if (backup == null) backup = Files.exists(backupFile()); // asked every frame by the settings: the disk only once
		return backup;
	}

	/** The settings from before 1.48, or null. */
	public static GlassConfig readBackup() {
		try {
			return GSON.fromJson(Files.readString(backupFile()), GlassConfig.class);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not read the config backup", e);
			return null;
		}
	}

	public static void save() {
		try {
			Files.writeString(dir().resolve("config.json"), GSON.toJson(instance));
		} catch (IOException e) {
			SkyGlass.LOGGER.warn("Could not save config", e);
		}
	}

	private void sanitize() {
		if (rev < 1) { // 1.39: the ring around the crosshair while fishing is gone (asked for)
			fishingBiteRing = false;
			rev = 1;
		}
		if (mobEsp == null) mobEsp = new java.util.ArrayList<>();
		if (rev < 2) { // 1.39: Littlefoot (the yeti of Littlefoot's Den) in black, in the custom mob ESP
			if (mobEsp.stream().noneMatch(e -> e.toLowerCase(java.util.Locale.ROOT).startsWith("littlefoot|"))) mobEsp.add("Littlefoot|000000|1");
			rev = 2;
		}
		if (rev < 3) { // 1.41: far fewer effects (asked for): minimal for everyone; "Full" brings them back
			effects = 1;
			rev = 3;
		}
		if (rev < 4) { // 1.48: everything off but what SkyBlock players need (asked for); the old settings are kept beside it, once
			try {
				if (!hasBackup()) {
					Files.writeString(backupFile(), GSON.toJson(this));
					backup = true;
				}
			} catch (IOException e) {
				SkyGlass.LOGGER.warn("Could not keep the old config", e);
			}
			essentials.accept(this);
			if (areaMemory != null) areaMemory.clear();
			rev = 4;
		}
		if (areaMemory == null) areaMemory = new java.util.HashMap<>();
		if (keybinds == null) keybinds = new java.util.HashMap<>();
		if (rev < 5) { // 1.52: the item keys in menus: wiki F4 (a key the game does not use), recipe R, uses U
			keybinds.putIfAbsent("@wiki", 293);
			keybinds.putIfAbsent("@recipe", 82);
			keybinds.putIfAbsent("@uses", 85);
			rev = 5;
		}
		if (rev < 6) { // 1.54.3: the owner asked for much thicker Safari lines - the capsule arc from 5 to 7 unless it was changed
			if (capsuleLineWidth == 5) capsuleLineWidth = 7;
			rev = 6;
		}
		if (rev < 7) { // 1.56.7 (asked for): the moments are archived, and no dungeon features for now - the three solvers start off
			moments = false;
			terminalSolver = false;
			weirdosSolver = false;
			leapOverlay = false;
			rev = 7;
		}
		if (rev < 8) { // 1.56.8 (asked for: no new HUDs): the two features that are only a card beside a menu start off
			huntingBox = false;
			composterCard = false;
			rev = 8;
		}
		if (eventRemind == null) eventRemind = new java.util.HashMap<>();
		if (aliases == null) aliases = new java.util.HashMap<>();
		if (accessoryBag == null) accessoryBag = new java.util.HashMap<>();
		if (honeyhives == null) honeyhives = new java.util.HashMap<>();
		if (oreEsp == null) oreEsp = new java.util.HashSet<>();
		if (huntMobs == null) huntMobs = new java.util.TreeMap<>();
		huntMobs.values().removeIf(java.util.Objects::isNull);
		breakTimerLead = Math.max(0, Math.min(150, breakTimerLead));
		treeTitleSize = treeTitleSize <= 0 ? 100 : Math.max(50, Math.min(250, treeTitleSize));
		wormCap = wormCap <= 0 ? 10 : Math.max(3, Math.min(60, wormCap));
		oreEspRange = oreEspRange <= 0 ? 48 : Math.max(16, Math.min(96, oreEspRange));
		honeyhives.values().removeIf(java.util.Objects::isNull);
		capsuleLineWidth = capsuleLineWidth <= 0 ? 7 : Math.min(12, capsuleLineWidth);
		espLineWidth = espLineWidth <= 0 ? 6 : Math.min(12, espLineWidth);
		accessoryBag.values().removeIf(java.util.Objects::isNull);
		effects = Math.max(0, Math.min(2, effects));
		espRange = Math.max(16, Math.min(160, espRange));
		if (reforgeTargets == null) reforgeTargets = new java.util.LinkedHashMap<>();
		if (hudPos == null) hudPos = new java.util.HashMap<>();
		if (slayerBest == null) slayerBest = new java.util.HashMap<>();
		if (slayerLevels == null) slayerLevels = new java.util.HashMap<>();
		if (keybinds == null) keybinds = new java.util.HashMap<>();
		if (petItems == null) petItems = new java.util.HashMap<>();
		hudPos.values().removeIf(java.util.Objects::isNull);
		for (HudPos p : hudPos.values()) {
			p.fx = Float.isFinite(p.fx) ? Math.max(0f, Math.min(1f, p.fx)) : 0f;
			p.fy = Float.isFinite(p.fy) ? Math.max(0f, Math.min(1f, p.fy)) : 0f;
			p.scale = Float.isFinite(p.scale) ? Math.max(0.5f, Math.min(2f, p.scale)) : 1f;
		}
		pickupLogSeconds = Math.max(2, Math.min(20, pickupLogSeconds));
		profitItems = Math.max(3, Math.min(15, profitItems));
		cornerRadius = Math.max(2, Math.min(12, cornerRadius));
		theme = dev.skyglass.gui.Theme.byId(theme).id;
		chatLift = Math.max(-120, Math.min(120, chatLift));
		if (boardLayoutRev < 2) boardAnchor = 0;
		if (boardLayoutRev < 3) { // everything on the board, a little larger; older configs are moved once, after that the choice is theirs
			boardCompact = false;
			boardScale = 1.1f;
		}
		if (boardLayoutRev < 4) tabWidth = 1.0f; // the tab list a little narrower
		if (boardLayoutRev < 6) boardCompact = true; // the slim board is the default now (once; after that the choice is theirs)
		if (boardLayoutRev < 7) boardMode = 1; // the balanced board between full and compact is the default now (once)
		boardMode = Math.max(0, Math.min(2, boardMode));
		boardCompact = boardMode == 2;
		if (boardLayoutRev < 8) hollowsWalls = false; // the area walls are off now (once; they can be switched on again)
		boardLayoutRev = 8;
		mineCommAnchor = Math.max(0, Math.min(3, mineCommAnchor));
		mineCommScale = Math.max(0.7f, Math.min(1.5f, mineCommScale));
		boardAnchor = Math.max(0, Math.min(3, boardAnchor));
		boardScale = Math.max(0.8f, Math.min(1.3f, boardScale));
		boardMayor = Math.max(0, Math.min(2, boardMayor));
		glassOpacity = Math.max(0.15f, Math.min(0.95f, glassOpacity));
		itemScale = Math.max(0.6f, Math.min(1.0f, itemScale));
		tabWidth = Math.max(1.0f, Math.min(1.8f, tabWidth));
		tabScale = Math.max(0.5f, Math.min(1.2f, tabScale));
		widthScale = Math.max(1.0f, Math.min(2.5f, widthScale));
		commandCooldownMs = Math.max(250, commandCooldownMs);
		storageRows = Math.max(1, Math.min(6, storageRows));
		loadoutColumns = Math.max(2, Math.min(9, loadoutColumns));
		loadoutRows = Math.max(1, Math.min(8, loadoutRows));
		rarityOpacity = Math.max(0.2f, Math.min(1f, rarityOpacity));
		if (enderChestTitle == null || enderChestTitle.equals("^Ender Chest \\((\\d+)/(\\d+)\\)$")) enderChestTitle = ENDER_TITLE;
		if (backpackTitle == null || backpackTitle.equals("^(.*?)\\s*\\(Slot #(\\d+)\\)$")) backpackTitle = BACKPACK_TITLE; // old default was too loose (matched the Forge menu)
		if (equipmentSlots == null || equipmentSlots.length != 4) equipmentSlots = new int[]{10, 19, 28, 37};
		if (loadoutArmorLine == null || loadoutArmorLine.equals("(?i)armou?r\\D*(\\d+)")) loadoutArmorLine = ARMOR_LINE; // also upgrades the old default
		if (loadoutEquipmentLine == null) loadoutEquipmentLine = "(?i)equipment\\D*(\\d+)";
		if (loadoutExtraLines == null || loadoutExtraLines.length != 4) {
			loadoutExtraLines = new String[]{"(?i)heart of the mountain|hotm", "(?i)heart of the forest|hotf", "(?i)power stone|accessory power", "(?i)tuning"};
		}
		if (favoritePages == null) favoritePages = new ArrayList<>();
		if (favoriteSets == null) favoriteSets = new java.util.HashMap<>();
		favoriteSets.values().removeIf(java.util.Objects::isNull);
		favoritePages = new ArrayList<>(new LinkedHashSet<>(favoritePages));
	}

	public boolean isFavoritePage(String key) {
		return favoritePages.contains(key);
	}

	public void toggleFavoritePage(String key) {
		if (!favoritePages.remove(key)) favoritePages.add(key);
		save();
	}

	public List<Integer> favorites(String menu) {
		return favoriteSets.getOrDefault(menu, List.of());
	}

	/** Toggles a favourite; returns false (and changes nothing) when it would be the sixth one. */
	public boolean toggleFavorite(String menu, int number) {
		List<Integer> list = favoriteSets.computeIfAbsent(menu, k -> new ArrayList<>());
		if (!list.remove((Integer) number)) {
			if (list.size() >= MAX_FAVORITES) return false;
			list.add(number);
		}
		save();
		return true;
	}
}
