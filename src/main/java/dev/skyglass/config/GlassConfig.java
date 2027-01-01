package dev.skyglass.config;
import com.google.gson.InstanceCreator;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import dev.skyglass.Addons;
import dev.skyglass.Edition;
import dev.skyglass.roles.NameStyle;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.stream.Stream;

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
	/** 25.12.2026: the Loadouts menu as it is, with the loadouts of its first two pages beside each other (sets/LoadoutMenu); {@link #loadoutOverlay} (cards) goes first. */
	public boolean loadoutPages = true;
	/** All its pages in place of two. */
	public boolean loadoutAllPages = false;
	/** Glass chat: rounded panel, channel tabs (All / Public / Party / Guild) and message animations. */
	public boolean chatOverlay = true;
	/** Chat: slide / fade new messages in. */
	public boolean chatAnimations = true;
	/** Chat: clicking a tab also runs /chat party, /chat guild or /chat all (on Hypixel only). */
	public boolean chatSwitchChannel = true;
	/** 5.8.2: a co-op member writes: the small title "New Coop Message" / a sound of its own (chat/CoopChat). */
	public boolean coopTitle = true, coopSound = true;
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
	public int boardLayoutRev = 9;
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
	/** 2.6: Forest and Desert Whispers as a section of their own on foraging islands (like powder). */
	public boolean boardWhispers = true;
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
	/** 1.59.36: the Heart of the Forest's tier, bar and XP to the next tier on Galatea (own switch, shows with the foraging part off too). */
	public boolean boardHotf = true;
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
	/** God Potion time / number of effects as a board row (1.56.20). */
	public boolean boardEffects = true;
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
	public boolean blur = true;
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
	/** 26.12.2026 (asked for): the recipe viewer RRV and SkyRecipes in dark rounded glass, if one has them (gui/RecipeGlass). */
	public boolean recipeGlass = true;
	/** The picture behind the menus outside a world: config/skyglass/background.png / .jpg / .gif, or the built-in night sky with glass diamonds. */
	public boolean uiBackdrop = true;
	/** Whether it is your own picture ({@code config/skyglass/background.*}) when there is one; off: SkyGlass's crystals (client/Scenery). */
	public boolean ownBackdrop = false;
	/** SkyGlass's title and pause menu in place of Minecraft's (client/Menus). */
	public boolean ownMenus = true;
	/** Rainbow neon lines around the screen, also over your own picture. */
	public boolean uiBackdropFrame = false;
	/** Corner radius of big panels (cards use a bit less). */
	public int cornerRadius = 6;
	/** 6.12.2026 (asked for): the theme of everything SkyGlass draws - "glassy" or "classic" (gui/Theme) - and whether Classic's HUD has a flat dark background. */
	public String theme = "glassy";
	public boolean classicBox = false;
	/** ... Glassy's own smooth letters (gui/Letters) instead of the game's. */
	public boolean ownLetters = true;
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
	public boolean livePlayerHud = false;
	public boolean livePlayerHudBackground = true;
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

	/**
	 * An Ironman profile ("Ironman: NPC prices only"): no Bazaar and no auction prices, only what the NPCs pay. The one place this is
	 * worked out (1.56.29: it was written out in four places, and the item values and the profit tracker did not follow it at all).
	 */
	public boolean ironman() {
		return !priceBazaar && !priceBin && !priceAvg;
	}
	/** Motes sell price, only in the Rift. */
	public boolean priceMotes = true;
	public boolean priceShowId = false;
	/** Museum category (and "donated" once the museum menus were opened) in tooltips. */
	public boolean itemMuseum = false;
	/** The day an item was obtained. */
	public boolean itemObtained = false;
	/** 5.2 (data/ItemExtras): what a Personal Compactor / Deletor holds, a dyed piece's hex colour, how long an item was held, a trophy fish's fillet. */
	public boolean itemCompactor = true, itemHex = true, itemHeld = true, itemFillet = true;
	/** Counter of stacking enchantments (Compact, Expertise, Cultivating, ...) towards their next level. */
	public boolean itemStacking = true;
	/** Enchantments in tooltips coloured by level, SkyHanni style. */
	public boolean enchantColors = true;
	/** Enchantments at their highest level shimmer in rainbow colours (else pink). */
	public boolean enchantChroma = true;
	/** Drop the gray description lines under enchantments listed one per line. */
	public boolean enchantHideDesc = true;
	/** Enchantment levels as numbers ("Sharpness 7" instead of "Sharpness VII"); needs the colours (1.56.13, starts off). */
	public boolean enchantNumbers = false;
	/** Auction / Bazaar search suggestions and the amount calculator on SkyBlock's sign inputs. */
	public boolean signHelper = true;
	public boolean marketOverlay = true;
	/** In the market menus: your inventory below the market (4.11; its switch in the menu's head sets this). */
	public boolean marketInventory = true;
	/** In the market menus: the price under each offer and the card that compares the offer under the mouse (4.11). */
	public boolean marketPrices = true;
	/** Author's builds only: keep a text copy of the market and Crimson menus in config/skyglass/menus (4.19). */
	public boolean menuSamples = true;
	/** The last Auction / Bazaar searches (newest first). */
	public java.util.List<String> searchHistory = new java.util.ArrayList<>();
	/** 4.39: the last searches of the Auction House and of the Bazaar, each its own (searchHistory stays the Museum's). */
	public java.util.List<String> searchHistoryAh = new java.util.ArrayList<>(), searchHistoryBz = new java.util.ArrayList<>();
	/** 4.39: the search field opens with the search of last time. */
	public boolean searchKeep = false;
	/** Museum menus: the not-yet-donated items, cheapest first. */
	public boolean museumHelper = true;
	/** Level numbers on pets, books, minions, skill and collection items - and potions, cakes (1.56.11). */
	public boolean slotText = true;
	/** An item's stars as a number on it (master stars in red); part of the level numbers (1.56.11, starts off). */
	public boolean slotStars = false;
	/** Tooltip: what an item is made of, in one line, with what you have of it (1.56.11). */
	public boolean itemCraft = true;
	/** (11.12.2026, Ironman) Tooltip: the next tier of the item's collection and what it unlocks; a recipe still locked says by which tier. */
	public boolean itemCollection = true;
	/** (11.12.2026, Ironman) Tooltip under the NPC price: worth more crafted up first ("craft into Enchanted Diamond +25%"). */
	public boolean itemNpcCraft = true;
	/** (11.12.2026, Ironman) Tooltip of a minion: what its next tier costs, with what you have. */
	public boolean itemMinionNext = true;
	/** Pets menu: the pet that is out gets a green frame (1.56.11). */
	public boolean petActiveFrame = true;
	/** The SkyBlock event calendar (in your computer's time) next to the inventory. */
	public boolean eventPanel = true;
	/** Crystal Hollows: the map card (areas, structures, you) and the area walls. */
	public boolean hollowsMap = true;
	public boolean hollowsWalls = false;
	/** Every found Crystal Hollows structure as a coloured box at its real height, through walls. */
	public boolean hollowsStructEsp = true;
	/** Estimated value of an item with its upgrades, in its tooltip. */
	public boolean itemEstValue = true;
	/** 1.56.10: under the estimated value, what it is made of (the biggest upgrades) - off: the value alone. */
	public boolean itemEstParts = false;
	/** 1.56.10: an item's charges ("Charges: 3/5") as a thin cyan bar on it, in menus and the hotbar. */
	public boolean chargeBar = true;
	/** The value of a chest's contents at the top of the screen. */
	public boolean chestValue = true;
	/** Metal detector (Mines of Divan): works out where the treasure is from the distances it shows. */
	public boolean metalDetector = true;
	/** 20.12.2026: the nine slots of Craft Item on a framed plate, the result in the accent colour. */
	public boolean craftGrid = true;
	/** 20.12.2026: around the metal detector - the way to the chest, the titles, the spots still possible, "ALL TOOLS", its beeping muted. */
	public boolean metalDetectorPath = true, metalDetectorTitles = true, metalDetectorPossible = true, metalDetectorAllTools = true, metalDetectorMute = false;
	/** Wishing compass: two uses from different spots give the place it points to. */
	public boolean wishingCompass = true;
	/** What just went into / out of your inventory, for a few seconds. */
	public boolean pickupLog = false;
	public boolean pickupLogSacks = true;
	public int pickupLogSeconds = 6;
	/** The money cards of foraging, of fights that are no slayer and no Zealots, and of the commissions' mobs (until 7.12.2026 the tracker's own card). */
	public boolean profitTracker = true;
	/** How many items a money card lists. */
	public int profitItems = 8;
	/** The money cards show the numbers of all time (kept in tracker.json, ghosts.json, powder.json) instead of this session's. */
	public boolean trackerAllTime = false;
	/** The value of what a "[Sacks]" message added, at its end. */
	public boolean sackPrices = true;
	/** The path is the shortest way through open space (for teleporting / flying), not the way on foot; walls still block. */
	public boolean navFly = true;
	/** The path line floats at chest height and a pointer starts in front of your face, so it is in view wherever you look. */
	public boolean navAir = true;
	/** The "Alerts" card on the scoreboard (commission to claim, goblin spawned, ...). */
	public boolean boardAlerts = false;
	/** The big DONE title (commission complete) and its short chat line. */
	public boolean miningTitles = true;
	/** The big blue READY title when the pickaxe ability is back ("... is now available!"); after 3.0, in place of the general ability pop. */
	public boolean pickaxeReadyTitle = true;
	/** Slayer: titles for boss spawn, slain (with the time) and failed. */
	public boolean slayerAlerts = true;
	/** Your slayer boss is there: a big title with its distance and three notes; off: the short line. And the way on the ground to it. */
	public boolean slayerBossAlert = true, slayerPath = true;
	/** 1.57.12: in the Park every slayer miniboss near you gets a title and glows until you hit it once (combat/MiniTag). */
	public boolean miniTag = true;
	/** 1.57.12: a title shortly before a Sven Packmaster calls its pups (at half health). */
	public boolean svenPups = true;
	/** Slayer: your boss glows red, minibosses orange. */
	public boolean slayerGlow = true;
	/** Voidgloom: the beacon in a red box and a title. */
	public boolean slayerBeacon = true;
	/** The vanilla status effect icons at the top right are not drawn. */
	public boolean hideEffects = false;
	/** Fishing: bite title and ping, titles for rare sea creatures. */
	public boolean fishingAlerts = true;
	/** 8.12.2026: two parts of it that another mod may show instead (settings/OtherMods): the bite and its countdown, the titles of rare creatures. */
	public boolean fishingBiteTitle = true, fishingRareTitles = true;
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
	/** 1.59.32: a rare catch of yours (its title) - one party line with your coordinates, in Feesh's form (fishing/PartyCatch). */
	public boolean partyCatchShare = true;
	/** 1.59.32: a party member's rare catch line - the title with their name, and the path to their coordinates. */
	public boolean partyCatchShow = true;
	/** 1.59.34: frozen treasures in the Glacial Cave (Jerry's Workshop) outlined through the ice, with their name (events/FrozenTreasure). */
	public boolean frozenTreasureEsp = true;
	public boolean abilityCooldowns = true;
	public boolean deployableHud = true;
	public boolean hideDamageSplash = true;
	public boolean serverCloseTitle = true;
	public boolean lastServers = true;
	public boolean kickTimer = true;
	public boolean petLevelTitle = true;
	public boolean experimentSolver = true;
	/** 5.2: in the Ultrasequencer and the Chronomatron the wrong click is not sent (Ctrl + click sends it anyway). */
	public boolean experimentGuard = true;
	/**
	 * 5.2, guards against the wrong click (inventory/ClickGuards): the main switch, then each guard - a valuable item is not sold to an
	 * NPC by a plain click, an item that ripens needs a second right click, no pickaxe ability on your own island, no crop broken
	 * with a fishing rod in the Garden.
	 */
	public boolean clickGuards = true, guardValuable = true, guardRipening = true, guardAbilityAtHome = true, guardRodCrops = true;
	/** 6.12.2026 (docs/PHASES-53.md phase 1): in Craft Item an item seldom quick crafted takes Ctrl + click (SkyHanni-REPO list). */
	public boolean guardQuickCraft = true;
	/** 5.2: the locked hotbar slots, one bit each (Ctrl + L over the slot). */
	public int hotbarLocks;
	public boolean farmingHud = true;
	/** 1.58: a row on the farming card - the coins per hour your crops are worth (on Ironman what the NPC pays). */
	public boolean farmingCoins = true;
	/** 1.58: the profit card on the Garden lists the pests you killed by kind, with what their drops were worth. */
	public boolean pestProfit = true;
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
	public boolean crimsonReputationHud = true;
	public boolean crimsonSuccess = true;
	/** 1.59.27: Heavy Pearls in the Belly of the Beast - the path to every pearl in the shortest order, then to the way out. */
	public boolean heavyPearls = true;
	/** Another way out of the Belly of the Beast {x, y, z}, set with /sg pearl exit. Null: the known spots under the towers of pigs. */
	public int[] pearlExit;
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
	/** 25.12.2026: with ScaleMe and FancyCrosshair the design you drew there also in third person, in the views ScaleMe shows a crosshair in (gui/CrosshairBridge). */
	public boolean crosshairThirdPerson = true;
	/** 5.2: how bright Fullbright makes it, in percent of Night Vision. */
	public int fullbrightStrength = 100;
	/** 5.2 (phase 4): the quiver warning, the swing on abilities, no click on a menu's empty panes, "/bp -" and "/ec -", the clock row. */
	/** 5.2 (phase 5): a health bar under every mob's name; its "100/100❤" can leave the name; how far. */
	public boolean mobHealthBars = true, mobHealthHideNumbers = false;
	public int mobHealthRange = 24;
	/** 5.2 (phase 6): slayer - the Maddox key line, items on the ground, and the quiet ones (off unless chosen). */
	public boolean maddoxPrompt = true, groundItemNames = true, muteSlayerSounds = false, hideEndermanParticles = false, hideCheapDrops = false;
	public boolean quiverWarn = true, abilitySwing = true, fillerNoClick = true, lastPageCommand = true, boardClock = false;
	/** 5.2: the backpack and Ender Chest page you had open last (for "/bp -" and "/ec -"). */
	public int lastBackpack = 0, lastEnderPage = 0;
	/** 2.0: streamer mode - the ESPs show only in sight: a glow needs a free line of sight, boxes and texts are hidden by walls. */
	public boolean streamerMode = false;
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
	/** Foraging W1: floor drops (a shard on the ground) boxed through walls on Galatea and in Torrhus Canyon, found the way the Safari's are. */
	public boolean huntFloorDrops = true;
	/** Foraging W1: capture, charm and loot share lines short, repeats of one shard in one line (hover: Hypixel's line). */
	public boolean huntingCompactChat = true;
	/** Foraging W1: in the Hunting Toolkit a click on a Huntrap whose text says it is empty is not sent (Ctrl clicks it anyway). */
	public boolean huntrapGuard = true;
	/** Foraging W1: the lines of a Starlyn contest's result (Agatha, Miria) as one chat line (hover: all of them). */
	public boolean contestOneLine = true;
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
	/** 5.2 (asked for, 5.12.2026): beside the Attribute Menu, the shards you still need - to the next level and to max, "?" asks SkyAttribute. */
	public boolean shardNeeds = true;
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
	/**
	 * 1.57.1: the cold (20 to 95) at which the title says to use an Ascension Rope; one more comes at -75 when that is colder still.
	 * 50 is where the first title always was, so nothing changes until you pick another.
	 */
	public int coldWarnAt = 50;
	/** 1.56.0: the break timer under the crosshair - green ("NEXT") once the block is as good as broken (its time minus your ping). */
	public boolean breakTimer = true;
	/** 1.1.2027: the gemstone you mine turns green itself the moment you can go on to the next one (tick gliding). */
	public boolean tickGlide = true;
	/** 15.12.2026: the pickaxe ability's cooldown as a ring at the crosshair; the blocks a Pickobulus would hit. */
	public boolean abilityRing = true, pickoPreview = true;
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
	/** 5.0: the Heart of the Mountain / Forest drawn as pipes with a liquid (mining/TreePipes). */
	public boolean treePipes = true;
	/** 5.2: progress menus (Bestiary Milestones, SkyBlock Leveling, skill and collection levels) drawn as a pipe (inventory/ProgressPipes). */
	public boolean progressPipes = true;
	/** 1.56.5: dungeon solvers - the F7/M7 terminals (what to click framed) and the Three Weirdos (the right chest). */
	public boolean terminalSolver = false;
	public boolean weirdosSolver = false;
	/** 5.6: Guildford's races in the Dungeon Hub - the way to the next point (nav/HubRaces). */
	public boolean hubRaces = false;
	/** 11.12.2026: the Chicken Race in Jerry's Workshop (Frozen Chicken talisman) - the way to the next point (nav/ChickenRace). */
	public boolean chickenRace = false;
	/** 1.56.6: in the Spirit Leap menu each head shows its player's class; dead players darkened. */
	public boolean leapOverlay = false;
	/**
	 * 26.12.2026 (asked for): the Professor of Floor 3 (dungeon/Professor) - the countdown to the Fire Freeze cast with its beats and its circle, and how many ms earlier
	 * it calls (below 0: later); the Guardians', the attacks' and the giant's timers; their glow and the TNT's rings (soft cheats).
	 */
	public boolean freezeTimer = true, freezeSound = true, freezeRing = true, professorTimers = true, guardianGlow = true, tntRings = true;
	public int freezeLead = 0;
	/** The same day: Livid of Floor 5 (dungeon/Livid) - who is the real one, a shadow in the way, the spot to push him from, the potions' rings (a soft cheat). */
	public boolean lividTitle = true, lividWrong = true, lividPush = false, potionRings = true;
	/**
	 * Again that day (asked for: what NoammAddons and Odin do not have): who he is before the ceiling shows it, HOLD when he changes, STOP when a shadow is nearly dead -
	 * and the soft cheats of dungeon/LividEsp: where he will stand, shadows that come at you, his skulls, where to aim with a bow.
	 */
	public boolean lividEarly = true, lividHold = true, lividStop = true, lividSpot = true, lividNear = true, lividSkulls = true, lividLead = true;
	/**
	 * 27.12.2026 (asked for): the Year of the Seal (seal/) - where the beach ball comes down, the same around the crosshair, the card with its bounces, the titles; and the
	 * walk to the ball while you hold a key (a soft cheat, only in the cheat edition, off until you switch it on).
	 */
	public boolean sealBall = true, sealGuide = true, sealCard = true, sealTitles = true, sealWalk = false;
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
	/** 11.12.2026 (asked for): the King Talisman card on the Dwarven Mines - Kings spoken to, today's King, the next new one. */
	public boolean kingTalisman = false;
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
	public int rev = 13;
	/** Per area page (Mining, Fishing …): which of its features were on when its main switch was turned off, to bring them back. */
	public java.util.Map<String, java.util.List<String>> areaMemory = new java.util.HashMap<>();
	/** SkyGlass 7: per page the features you had on when you chose a package - "Yours" brings them back (settings/Packs). */
	public java.util.Map<String, java.util.List<String>> packMine = new java.util.HashMap<>();
	/** A one-time title on the first SkyBlock join: /sg opens the settings (0 = not shown yet). */
	public int hinted = 0;
	/** 1.52: a row of shortcuts above the inventory and SkyBlock's menus (storage, wardrobe, pets ...). */
	public boolean quickNav = true;
	/** 1.52: a title a minute before an event starts (which events: {@link #eventRemind}). */
	public boolean eventReminders = false;
	/** 5.2 (phase 16): a second reminder this many minutes before (0: none), a sound with each; Diana: a warning without a Griffin. */
	public int eventLead2 = 0;
	public boolean eventSound = false, dianaGriffinWarn = true;
	/** Per event name (see events/SbEvents): remind or not; missing = the event's default. */
	public java.util.Map<String, Boolean> eventRemind = new java.util.HashMap<>();
	/** 1.52: the wiki key over an item opens its page on the official wiki (key "@wiki" in keybinds, F4 unless changed). */
	public boolean wikiLookup = true;
	/** 1.52: R over an item shows its recipe beside the menu, U what it is used in ("@recipe" / "@uses" in keybinds). */
	public boolean recipeView = true;
	/** 25.12.2026, with Iris: the shader is built for every kind of island while the game loads, so that a warp does not wait for it (world/ShaderWorlds). */
	public boolean shaderWorlds = true;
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
	// ---- General, wave 1 of docs/AUDIT.md part 8 ----
	/** Entities farther away than {@link #farEntityRange} blocks are not drawn (what SkyGlass outlines stays). */
	public boolean hideFarEntities = false;
	public int farEntityRange = 48;
	/** Invisible armor stands without a name tag and without anything on them are not drawn. */
	public boolean hideEmptyStands = false;
	/** The name tags over pets ("[Lv100] Steve's Bee") are not drawn. */
	public boolean hidePetTags = false;
	/** No lightning bolts and no flicker of the sky. */
	public boolean hideLightning = false;
	/** Particles left out by kind (world/Clean). */
	public boolean hideExplosionParticles = false;
	public boolean hideSmokeParticles = false;
	public boolean hideHitParticles = false;
	public boolean hideEffectParticles = false;
	/** The item in your hand does not dip when only its data changes (drill fuel, cooldowns, counters). */
	public boolean steadyHand = false;
	/** 1.1.2027: SkyGlass's own sky, the same clear day everywhere (world/ClearSky), and how deep its blue is (0 light, 1 medium, 2 deep). */
	public boolean clearSky = false;
	public int clearSkyDepth = 1;
	/** world/Mood and sound/Ambience: 0 off, 1 and 2 more of it. */
	public int mood = 0;
	public int ambience = 0;
	public boolean visualShader = false;
	public float visualSaturation = 1.15f;
	public float visualMotionBlur = 0.25f;
	public float visualVibrance = .12f, visualContrast = 1.06f, visualExposure = 0f, visualTemperature = -.08f;
	public float visualBlurRadius = .022f, visualBlurEdge = .8f, visualSharpen = .12f, visualVignette = .10f;
	public int visualBlurQuality = 1;
	/** SkyGlass's windows and the menus light instead of dark (gui/Tone); what lies over the world stays dark. */
	public boolean lightMode = false;
	public boolean visualDarkMode = false;
	public boolean visualDarkAnimation = true;
	/** (25.12.2026, asked for) The glow behind every card, window and tooltip wanders slowly through the glass. Off by default. */
	public boolean flowingLight = false;
	public boolean visualRenderOptimizer = false;
	/** 25.12.2026: the item in your hand in third person, too, where it is in first person (world/ThirdPersonHand). */
	public boolean handThirdPerson = true;
	/** 1.1.2027: with it your own figure does not swing as well - the item at the edge does (world/ThirdPersonHand). */
	public boolean figureOnlyWalks = true;
	/** 1.1.2027: looking up from behind you, your own figure is not drawn - you would see it from below. */
	public boolean figureGoneUp = true;
	public boolean visualHandEnabled = false;
	public float visualHandX = 0f, visualHandY = 0f, visualHandZ = 0f, visualHandScale = 1f, visualHandSwing = 1f;
	/** An enchanted book's short name in the slot's top left corner ("Sha"), ultimate ones with a star. */
	public boolean bookShort = true;
	/** Under a cost in experience levels: how many levels you have. */
	public boolean xpCostLine = true;
	public boolean chatHideSacks = false;
	public boolean chatHideDeaths = false;
	public boolean chatHideShow = false;
	public boolean chatHideWelcome = false;
	public boolean chatHideFireSale = false;
	/** 1.58, Garden: your visitors' "[NPC] Name: ..." lines (not Beth, Maeve, Spaceman). */
	public boolean chatHideVisitorTalk = false;
	/** 1.58, Garden: the vacuum's "There are not any Pests on your Garden right now!" line. */
	public boolean chatHideNoPests = false;
	public boolean chatHideEmpty = false;
	/** A title when your God Potion has {@link #effectAlertMinutes} minutes left. */
	public boolean effectAlert = false;
	public int effectAlertMinutes = 5;
	/** Players' chat lines without the brackets around the level and without the rank. */
	public boolean chatCleanNames = false;
	/** With {@link #chatCleanNames}: the game mode sign from the tab list (Ironman, Bingo) beside the name. */
	public boolean chatModeIcons = true;
	/** The mouse wheel moves a tooltip that is taller than the screen. */
	public boolean tooltipScroll = true;
	/** The mouse stays where it was when a menu closes and the next one opens right after. */
	public boolean keepCursor = true;
	/**
	 * SkyGlass updates itself (1.59.38; until then it only asked once per start): a new release on GitHub is downloaded, a title asks you
	 * to restart every 30 minutes, and it goes in when Minecraft closes (data/UpdateCheck).
	 */
	public boolean updateCheck = true;
	/**
	 * SkyGlass AI (30.11.2026): the player allowed once that questions (with the talk so far, an attached picture and a short context)
	 * go to the SkyGlass service and the AI model that answers. Until then the window asks first.
	 */
	public boolean aiConsent = false;
	/** ... and which permission text that was (AiCloud.CONSENT): a new one, because questions may reach someone new, is asked for once more. */
	public int aiConsentFor = 0;
	/** The Agent Pet bottom right (AI 7): "hey <name> …" in the chat asks it, or opens something from its list. */
	public boolean aiPet = true;
	/** The pet's name (the word after "hey"). */
	public String aiPetName = "Glassy";
	/** The pet's size: 0 small, 1 normal, 2 large. */
	public int aiPetSize = 1;
	/**
	 * AI 10.1: talk to the pet by voice (push to talk, the key "@petTalk"). Off until the player turns it on - that is the consent: only
	 * while the key is held (at most 15 s) the sound goes to the SkyGlass service, which turns it into text and keeps nothing.
	 */
	public boolean aiVoice = false;

	/** 15.12.2026 (asked for): the pet's talk key is B unless one was chosen or B does something else already. */
	public void giveTalkKey() {
		if (keybinds == null) keybinds = new java.util.HashMap<>();
		if (!keybinds.containsValue(66)) keybinds.putIfAbsent(dev.skyglass.ai.PetVoice.KEY, 66);
	}

	/** AI 10.2: the pet reads its answers aloud (its bubble, via the SkyGlass service and a Microsoft Azure voice). */
	public boolean aiSpeak = false;
	/** AI 10.2: how loud the pet reads (0-1), times the game's master volume - its own slider, not "Voice/Speech" (owner, 30.11.2026). */
	public float aiPetVolume = 0.8f;
	/** SkyGlass AI may send the island, Ironman, the game language and what SkyAttribute and SkyForge know (goals, last chat) with each question. */
	public boolean aiContext = true;
	/** 4.25: SkyGlass AI may change settings, move HUD cards and show ways (each with Undo). */
	public boolean aiActions = true;
	/** 4.26: a chime (and the pet's hop) when an answer arrives while the AI window is not showing it. */
	public boolean aiReady = true;
	/** 4.27: the legit edition has asked about the online features. */
	public boolean storeAsked = false;
	/** 8.12.2026 (asked for): the other SkyBlock mods the player was asked about (settings/OtherMods), by id. */
	public java.util.Set<String> otherModsAsked = new java.util.LinkedHashSet<>();
	/** ... and what SkyGlass left to them: the setting -> the ids of the mods that show it, with commas. */
	public java.util.Map<String, String> leftToOthers = new java.util.LinkedHashMap<>();
	/** 1.53: own short commands, "d" -> "warp dungeon_hub" (see chat/Aliases). */
	public java.util.Map<String, String> aliases = new java.util.HashMap<>();
	/** SkyGlass 7: the Glass Wheel, and what stands at each of its eight places clockwise from the top ("" - by itself; see wheel/WheelBook). */
	public boolean glassWheel = true;
	public java.util.List<String> wheel = new java.util.ArrayList<>();
	/** SkyGlass 7: whether your hand and what it holds is in a photo, too. */
	public boolean photoHand = false;
	/** SkyGlass 7: your own best run as a see-through figure on routes, races and courses of your own. */
	public boolean ghostRace = true;
	/** SkyGlass 7: remembers the way and the drops of this session for /sg replay; on this PC, until the game is closed. */
	public boolean replay = true;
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
	/** pace/Brake: effects step back while the frames stay under {@link #fpsGoal}. */
	public boolean fpsBrake = true;
	public int fpsGoal = 60;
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
	/** 15.12.2026: the Chocolate Factory in the SkyBlock menu above Storage; titles for the Time Tower and the next upgrade; 1 to 7 click the employees. */
	public boolean factoryButton = true, chocolateTower = true, chocolateUpgradeTitle = false, chocolateKeys = false;
	public boolean riftHeal = true, riftWorth = false;
	public boolean riftVolt = true, riftSuit = true;
	public boolean riftVisit = true;
	public boolean riftBalance = true;
	public boolean riftGuide = true;
	public boolean riftTransfer = true;
	public boolean riftSoulProgress = true;
	public boolean riftHack = true;
	public boolean riftTerminals = true;
	public boolean riftCatches = true;
	public boolean riftCrux = true;
	public boolean riftShy = true;
	public boolean riftTargets = true;
	public boolean riftCaps = true;
	public boolean riftDance = true;
	public Map<String, Integer> localTimecharms = new HashMap<>();
	public boolean riftInventoryFirst = true;
	public boolean riftRace = true, riftButtons = true, riftKillZone = true, riftHorsezooka = true, riftPunchcard = true;
	public boolean riftStorage = true, riftGrid = true, riftPuff = true, riftPuffGlow = true, riftBactePhase = true;
	public boolean riftFightClock = true;
	public boolean riftMotion = true, riftParticles = true, riftIchorLine = true;
	public int riftPreview = 5;
	public boolean riftRoutes = true, riftGallery = true;
	public boolean riftMirror = true;
	public boolean riftMetal = true;
	public boolean riftTimite = true;
	public boolean riftBacte = true;
	public boolean riftVampire = true;
	public boolean riftBlood = true;
	public boolean riftTimeWarnings = true;
	/** Mobs and blocks glow (outline ESP) up to this many blocks away; farther ones are left out (the outline pass costs per glowing model). */
	public int espRange = 16;
	/** Mobs as boxes (their hitbox) instead of a glowing outline - off: everything glows (1.56.22, asked for). */
	public boolean espBoxes = false;
	public boolean geyserHideParticles = true;
	public boolean menuMoments = false;
	public boolean shardCard = false;
	public boolean foragingMoments = true;
	public boolean fishingMoments = true;
	public boolean luckSounds = true;
	/** SkyGlass 7: SkyGlass's own sounds in the place of the game's (sound/Tones), how loud, and with windows and switches, too. */
	public boolean tones = true, toneTouch = true;
	public boolean gemstoneSound = true;
	public float toneVolume = 0.8f;
	/** Which of the four sets (sound/SoundPack): neon, click, rave, choir. */
	public String soundPack = "neon";
	public boolean luckDrops = false;
	public boolean damageNumbers = true;
	/** Learnt for the Tab suggestions: your friends, the warps of the Fast Travel menu, the Abiphone contacts. */
	public java.util.Set<String> friends = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
	/** Learnt for the Tab suggestions (19.12.2026): your guild, from /g list, /g online and the join and leave lines. */
	public java.util.Set<String> guildMembers = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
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
	public boolean goblinGlow = true;
	public boolean slayerBossCard = true;
	/** 5.2: a bar for each miniboss near you at the top, under the boss card. */
	public boolean slayerMiniBars = true;
	public boolean slayerTracer = true;
	public boolean slayerSoon = true;
	public boolean slayerHideOthers = true;
	public boolean slayerMechanics = true;
	public boolean slayerBossEsp = true;
	public boolean slayerSessionCard = true;
	/** The best kill time (ms) per boss kind and tier ("REVENANT_4"). */
	public java.util.Map<String, Long> slayerBest = new java.util.HashMap<>();
	/** (1.57.16) What you slay for, per boss kind ("SVEN" -> item id; "" = none), and whether the card shows it with its steps. */
	public java.util.Map<String, String> slayerGoals = new java.util.HashMap<>();
	public boolean slayerGoalRows = true;
	/** The slayer level last seen per kind ("Zombie"), to notice a level up. */
	public java.util.Map<String, Integer> slayerLevels = new java.util.HashMap<>();
	public boolean broodmotherAlert = true;
	/**
	 * 6.12.2026 (the owner: "Spider's Den features"): a title when the Broodmother is imminent; Arachne on the board (callings, the seconds
	 * until she comes, the fight's and the kill's time), a title when she comes, her lines out of the chat away from her Sanctuary, and a
	 * glow on her, her brood and her keepers (a soft cheat).
	 */
	public boolean broodmotherImminent = true, arachneTimer = true, arachneTitle = true, arachneChatHide = true, arachneGlow = true;
	/** 6.12.2026: the item list (key "@items", O unless changed) learns the chests on your own island, the Pets menu and the museum. */
	public boolean finderChests = true, finderPets = true, finderMuseum = true;
	public boolean cookieReminder = false;
	public boolean fishingTreasureTitles = true;
	public boolean fishingAirAlert = true;
	public boolean fishingHotspots = true;
	public boolean fishingHidePlayersNearBobber = true;
	public int fishingCap = 10;
	/** Other players' fishing hooks are not drawn. */
	public boolean fishingHideHooks = true;
	/** Hypixel's small countdown tag over the bobber is not drawn (the title shows it). */
	public boolean fishingHideTag = true;
	/** 1.56.27: the bobber keeps flying by itself instead of being glued to the companion entity Hypixel hooks it into (fishing/HookFix). */
	public boolean fishingSmoothBobber = true;
	/*
	 * 1.57.2, fishing without a card: what SkyGlass reads anyway goes where you look. On for configs that existed before (a fresh one gets
	 * them with the Fishing page, like every fishing feature).
	 */
	/** Rows in the board's fishing part: Golden Fish, totem, sea creatures around you with their clock, rare ones' health, last kill, festival, Spirit Mask. */
	public boolean fishingBoardRows = true;
	/** The seconds your own bobber has been in water or lava, small beside it - green from 20 s in lava (Slugfish). */
	public boolean fishingBobberTimer = true;
	/** Hypixel's TROPHY FISH line for a tier you already had is left out: 0 none, 1 bronze, 2 bronze and silver (never a new tier, gold or diamond). */
	public int fishingTrophyHide = 1;
	/** The rare catch line counts since the last one of that creature; a rare drop says after how many of its creature it came. */
	public boolean fishingSinceEach = true;
	/** A title 30 seconds before the Totem of Corruption near you runs out (place a new one). */
	public boolean fishingTotemWarn = true;
	/** 1.56.28: Soul Whip / Flaming Flay - the lash's particles become a beam in {@link #whipColor} (combat/WhipBeam). */
	public boolean whipBeam = true;
	public int whipColor = 0x62E6FF;
	/** A mob the whip's beam reaches flashes in the beam's colour. */
	public boolean whipHitFlash = true;
	/** Tab suggestions for /warp, /joininstance and other Hypixel commands. */
	public boolean chatSuggest = true;
	/** The three lines of the stash reminder become one. */
	public boolean chatCompactStash = true;
	/** A title for VERY RARE, CRAZY RARE and INSANE drops. */
	public boolean rareDropTitles = true;
	/** Rare drops (and the ghosts' drops) fly into the inventory with "+1 Plasma"; their chat line is left out (1.56.10). */
	public boolean dropFly = true;
	/** The End: zealots glow in a slow rainbow, special ones in gold. */
	public boolean zealotGlow = true;
	/** 15.12.2026: the Endermite nests of The End (Ender Nodes) outlined through walls (mining/EnderNodes). */
	public boolean endNestEsp = true;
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
	/** 1.58: the "Accept Offer" tooltip says what you have of every item a visitor asks for (sacks, storage, inventory). */
	public boolean visitorStock = true;
	/** 1.58: a visitor's offer with a rare reward gets a gold frame; its "Refuse Offer" takes no click unless Ctrl is held. */
	public boolean visitorRareGuard = true;
	/** 5.2 (phase 7): a title when the visitor queue fills up; the shopping list on the scoreboard; a visitor's thanks in one chat line. */
	public boolean visitorQueueFull = true, boardVisitorList = true, visitorChatCompact = true;
	/** 5.2 (phase 8): a title five seconds before a crop milestone; after Jacob's contest a title with your blocks and BPS. */
	public boolean milestoneTitle = true, contestSummary = true;
	/** 5.2 (phase 9): titles - pests spawned, the pest cooldown ends (seconds before), a trap full or without bait, the composter runs out. */
	public boolean pestSpawnTitle = true, pestCooldownWarn = true, pestTrapAlerts = true, composterLow = true;
	public int pestCooldownSecs = 10;
	/** 5.2 (phase 9): the mouse slower while you hold a farming tool on the Garden (percent of the normal speed). */
	public boolean farmMouseSlow = false;
	/** 5.2 (phase 10): the trading helpers - lowest BIN - 1, Bazaar purse / order / offer lines, trade values, the search key. Off on Ironman. */
	public boolean tradingHelpers = true;
	/** 6.12.2026 (docs/PHASES-53.md phase 1): NPC shops - a green frame on an offer you can pay for, what you have of each cost. */
	public boolean shopCosts = true;
	/** 6.12.2026 (phase 1): the SkyBlock XP guide and its Tasks pages - percent on each task, a tick when done, open ones framed. */
	public boolean guideMarks = true;
	/** 6.12.2026 (phase 1): /widget - a widget that is on framed green, off red; a dot on the widgets SkyGlass reads. */
	public boolean widgetMenu = true;
	/** 6.12.2026 (phase 1): bits still to farm - board line, a title at 0, "+N Bits available" on a Booster Cookie. */
	public boolean bitsLeft = true;
	/** 6.12.2026 (phase 3): a title when your power orb or lantern runs out. */
	public boolean deployableGone = true;
	/** 6.12.2026 (phase 3): once a session a title when the RNG Meter only stores XP (no drop chosen). */
	public boolean rngNoDrop = true;
	/** 6.12.2026 (phase 2): in the Composter, Organic Matter and Fuel as numbers on their meters (red while it cannot start). */
	public boolean composterNumbers = true;
	/** 6.12.2026 (phase 2): each crop's tier in Crop Milestones and Crop Upgrades; plots with pests framed red in Configure Plots, with their count. */
	public boolean cropTiers = true, plotPests = true;
	/** 6.12.2026 (phase 2): in Jacob's menu, when the next contests start in your own time. */
	public boolean contestTimes = true;
	/** 6.12.2026 (phase 4): Attribute Menu - each level as a number, switched off ones red; Hunting Box - shards you own, ready ones green. */
	public boolean attributeMarks = true;
	/** 6.12.2026 (phase 5): "You claimed the Superpairs rewards!" and the other experiments' claims in one chat line. */
	public boolean chatCompactExperiments = true;
	/** 6.12.2026 (phase 5): your own skill goal on the scoreboard ("Farming 30"; empty: none) - set with /sg goal. */
	public String skillGoal = "";
	/** 6.12.2026 (asked for: SkyHanni's farming with icons of our own): the Garden's cards - crop milestone (with the other crops), pests, contest, visitors, composter. */
	public boolean milestoneHud = true, milestoneOthers = true, pestHud = true, contestHud = true, visitorHud = false, composterHud = false;
	/** ... how many minutes before a contest its card comes. */
	public int contestLead = 10;
	/** ... more lines on the farming card: Farming Fortune, the tool's level, today's blocks; the crop's icon on farming tools. */
	public boolean farmingFortune = true, farmingTool = true, farmingToday = false, farmingRare = false, toolCropIcon = true;
	/**
	 * ... farming weight: per hour on the milestone card (worked out here), the card with your total, rank and who is next (asks
	 * eliteskyblock.com - garden/EliteRanks says where that is allowed), and the ranks among the players of your own mode (Ironman).
	 */
	public boolean weightPerHour = true, weightHud = true, ranksOwnMode = true;
	/** ... a title when a Crop Fever starts; in the chat: Kernel lines and the lines of pests that spawned out of the way. */
	public boolean cropFeverTitle = true, chatHideKernels = false, chatHidePestSpawn = false;
	/** ... your own keys while you hold a farming tool on the Garden (the keys themselves: "@farm.…" in keybinds; without one nothing changes). */
	public boolean farmKeys = true;
	/** ... titles: change the loadout when the pest cooldown is down to so many seconds and back when the pests are there; the two loadouts ("" - not chosen). */
	public boolean loadoutRemind = true;
	public int loadoutSwitchAt = 10;
	public String pestLoadout = "", farmLoadout = "";
	/** ... a title so many seconds before a lane's end, and when the plot's spray is over. */
	public boolean laneEndTitle = true, sprayOverTitle = true;
	public int laneEndSecs = 2;
	/** ... with a fishing rod in hand nothing is broken on the Garden; on a visitor's offer how long you would farm what is missing. */
	public boolean rodGuardGarden = true, visitorFarmTime = true;
	/** 5.2 (phase 11): chat - slayer lines hidden, deaths only near you, short coin numbers; a warp again after its cooldown; SkyBlock XP on the board. */
	/** 5.2 (phase 13): fishing - bait title / warning, cocooned sea creature title, players and bobbers nearby, names over items on the ground. */
	/** 5.2 (phase 15): the Chocolate Factory's upgrade lines out of the chat; a title when Hoppity calls. */
	public boolean chatHideChocolateUpgrades = false, hoppityCallTitle = true;
	public boolean baitWarn = true, cocoonTitle = true, fishingLegionRow = true, groundItemNamesFishing = true;
	public boolean chatHideSlayerSpam = false, chatDeathsNear = false, chatShortCoins = false, warpRetry = true, boardSbXp = true;
	public int farmMouseFactor = 50;
	/** Hide "You have unspent Tokens of the Mountain! Use /hotm to assign them!". */
	public boolean chatHideHotmTokens = true;
	/** Outline the entrance of a Glacite Mineshaft that spawned in the tunnels. */
	public boolean shaftPortal = true;
	/** 15.12.2026: the path leads to the portal you found while it is open. */
	public boolean shaftPath = true;
	/** 1.59.36: a title with the mineshaft's type right when you enter one ("JADE 1", "RUBY CRYSTAL", "VANGUARD"). */
	public boolean shaftTitle = true;
	/** 15.12.2026: under that title your keys for the corpses, and whether you carry an Ascension Rope. */
	public boolean shaftKeysLine = false;
	/** 1.1.2027: the whole visit in one way: corpses and mobs, the gems when the mineshaft is worth it, and out. */
	public boolean shaftPlan = true;
	/** 1.1.2027: its gem route goes past veins with nothing left; and it is the route of your own best run there, once you have one. */
	public boolean shaftSkipEmpty = true, shaftOwnRoute = false;
	/** 1.1.2027: the gemstone you grind right now ("TOPA", "" none): each of its mineshafts is mined, whatever it pays. */
	public String shaftGem = "";
	/** 15.12.2026: the path from corpse to corpse, and after the last one to the entrance. */
	public boolean corpsePath = true, shaftExit = true;
	/** 15.12.2026: a title once every corpse is looted; a scoreboard row with the Glacite Powder for leaving right now. */
	public boolean corpsesDone = true, shaftBonus = true;
	/** 20.12.2026: the corpse ping in a Glacite Mineshaft (the Organ Donor accessory's harp note) is left out. */
	public boolean muteCorpsePing = true;
	/** 15.12.2026: under the mineshaft pity what the block in front of you adds, and how many are left. */
	public boolean pityBlock = true;
	public boolean hideShaftPityHud = false;
	/** 1.59.39, the Mushroom Desert: the glowing mushrooms of the Glowing Mushroom Cave outlined through walls (desert/GlowingMushrooms). */
	public boolean glowingMushrooms = true;
	/** 1.59.39: Trevor's hunt - the way to your animal's area, to the animal and back to Trevor; and the animal's glow (desert/PeltGuide). */
	public boolean peltGuide = true;
	public boolean peltEsp = true;
	/** The commission guide is on (/skyglass comm); kept between starts. */
	public boolean commGuide = true;
	/** The "Today" card: the next three todos of the dashboard (own ones anywhere, the mining ones on the mining islands). */
	public boolean todayHud = true;
	/** Ghost grinding (the Mist): the card with kills and drops per hour, drops that fly into the inventory, ghosts outlined. */
	public boolean ghostCard = true;
	/** Money making cards (4.17), fed by the profit tracker. */
	public boolean zealotMoneyCard = true;
	public boolean slayerMoneyCard = true;
	public boolean gemstoneMoneyCard = true;
	/** Gemstone Shafting (31.12.2026): gemstones on a card of their own; it goes after so many other ores in a row. */
	public boolean gemShaftCard = true;
	public int gemShaftLeave = 8;
	/** Effects on Full: a gemstone you break throws a few splinters of its colour. */
	public boolean gemSparks = true;
	/** 1.1.2027: the chain of gemstones beside the crosshair (mining/GemRush), and what a mineshaft brought as you leave it. */
	public boolean gemChain = true, shaftSummary = true;
	/** Soft cheats (mining/GemAim, OreEsp): the gemstone to break next, the best throw, a mineshaft's own gemstone through walls. */
	public boolean gemNext = true, pickoSpot = true, shaftGemEsp = false;
	/** How a gemstone breaks (sound/Tones, GEM_KEYS), and whether every mineshaft you enter brings another one. */
	public String gemSound = "crystal";
	public boolean gemSoundShafts = true;
	public boolean farmingMoneyCard = true;
	public boolean fishingMoneyCard = true;
	public boolean ghostSuction = true;
	/** SkyBlock's menu buttons drawn as SkyGlass icons (4.20). */
	/** 4.29: SkyGlass's diamond in place of the SkyBlock menu's star, and the market's icons (both over Aetherion too). */
	public boolean skinMenuStar = true, skinMarket = true;
	/** 1.1.2027: the SkyGlass Pack that came with the mod was switched on once (after that the pack list is the player's). */
	public boolean skyGlassPackOffered = false;
	public boolean skinMenuIcons = true;
	/** The filler panes of SkyBlock's menus drawn as a quiet glass (4.20). */
	public boolean skinFiller = true;
	/** In the Mist: a "LOW HEALTH" title while you are at 15% of your health or less (1.56.10). */
	public boolean ghostLowHealth = true;
	public boolean ghostEsp = true;
	/** How ghosts are drawn (combat/GhostLook): 0 = as Hypixel shows them, 1 creeper, 2 black, 3 smoke, 4 aurora, 5 ember, 6 gold, 7 accent. */
	public int ghostLook = 1;
	/** How big a ghost with a look is drawn (1.56.20: a slider, 1.0 - 1.6). */
	public float ghostSize = 1.15f;
	/** A line to the nearest ghost; green strokes at the crosshair while a ghost is in reach (1.56.14). */
	public boolean ghostTracer = false;
	public boolean ghostReach = true;
	/** Money Making Methods: goals, records and the running number on the card (1.56.15). */
	public boolean mmmGoals = true;
	/** Ghosts: a drop bursts into coins that fly into the money number (1.56.16). */
	public boolean ghostCoins = true;
	/** (3.2) Ghost drops in the Mist as one coloured chat line that later drops join. */
	public boolean ghostChat = true;
	/** Light boxes on the next blocks of the followed commission (only ones in sight). */
	public boolean commHighlight = false;
	/** The outline of the commission's blocks takes the colour of the block itself instead of the accent colour. */
	public boolean commGlowBlockColor = true;
	/**
	 * 1.57.1: the mobs an open commission asks for glow (Goblins, Glacite Walkers, Treasure Hoarders, Automatons ...) - in the Dwarven
	 * Mines and the Crystal Hollows, within the ESP range. On for configs that existed before: it comes with the Mining page anyway.
	 */
	public boolean commMobGlow = true;
	/**
	 * 1.57.1: a "FORGE READY" title with the item when a forge slot finishes - on any island, once per slot. On for configs that existed
	 * before (a fresh one gets it with the Mining page, like every mining feature).
	 */
	public boolean forgeReadyTitle = true;
	/** Crystal Hollows treasure chests: they glow (1.59.35, before: a box), the seconds they have left and the lock to aim at. */
	public boolean powderChests = true;
	/** 1.59.35: a line in the accent colour (width 4) to the chest with the least time left, chest after chest. */
	public boolean powderChestLine = true;
	/** 1.59.35: how many chests wait, small over the crosshair. */
	public boolean powderChestCount = true;
	/** 1.59.35: a title with a soft chime when a chest has 25 s left - then 30 s quiet (the round is on). */
	public boolean powderChestAlert = true;
	/** 1.59.35: the powder card - gemstone powder per hour, then what the chests gave, most valuable first. */
	public boolean powderCard = true;
	/** The minimap (24.12.2026): shown at all; what you look at is up (else north); how much of the island it shows (0 close, 1, 2 far); what is on it. */
	public boolean miniMap = false;
	public boolean miniMapTurns = true;
	public int miniMapZoom = 1;
	public boolean miniMapNpcs = true;
	public boolean miniMapWarps = true;
	public boolean miniMapNames = true;
	public boolean miniMapWay = true;
	/** 26.12.2026: the mobs of a Glacite Mineshaft are on the maps, with its corpses and the way out. */
	public boolean miniMapMobs = true;
	/** The big map got its key once (M, when nothing else has it): one that was taken away in the settings stays away. */
	public boolean mapKeyGiven = false;
	/** Navigation: the path line on the ground, the capsule at the top, pathfinding steps per tick. */
	public boolean navPath = true;
	public boolean navHud = true;
	public int navBudget = 2500;
	/** Coordinates in chat ("x: 12, y: 70, z: -3") get a [Go] button. */
	public boolean chatCoords = true;
	/** Fairy souls: box through walls, and the nearest one as navigation target with /skyglass souls. */
	public boolean fairySouls = true;
	/** (3.2) A ring where the Gyrokinetic Wand pulls and where the Fire Veil burns, while the wand is in your hand. */
	public boolean wandRadius = true;
	/** (3.2) Diana: the spade's trail as a line, and the place two lines meet at as the burrow. */
	public boolean dianaGuess = true;
	/** (3.2) Diana: burrows near you, found by their particles and boxed by kind (start, mob, treasure). */
	public boolean dianaBurrows = true;
	/** (3.2) Diana: the four rare mobs near you - box, health, the loot share ring, titles. */
	public boolean dianaMobs = true;
	/** Diana: a small shuriken status above the crosshair. */
	public boolean dianaShurikenHud = true;
	/** (3.2) Diana: what you dig out as one coloured chat line. */
	public boolean dianaChat = true;
	/** (3.2) Diana: the way to the next burrow as a rainbow arc that glides with you (off: a plain gold line). */
	public boolean dianaRainbow = true;
	/** (3.2) Diana: a tone when the spade found a burrow, when a burrow's kind is known, when it waits to be closed. */
	public boolean dianaSounds = true;
	/** Diana's enabled warps and the minimum distance saved to show the warp hint. */
	public boolean dianaWarpHub = true, dianaWarpCastle = true, dianaWarpCrypt = true, dianaWarpDa = true,
			dianaWarpMuseum = true, dianaWarpWizard = true, dianaWarpStonks = true, dianaWarpTaylor = true;
	public int dianaWarpMin = 0; // 6.2 (asked for): 0 = warp whenever it brings you closer, and never land farther than you were
	/** Multi-burrow limits: at most four open chains are recommended and at most five markers are visible. */
	public int dianaMaxChains = 4, dianaMaxShown = 5;
	/** (3.4) Diana: which burrows to go for - 0 all (the nearest), 1 treasure (mob burrows are left lying), 2 mobs (treasure burrows are). */
	public int dianaPrefer = 0;
	/** 6.2 (asked for): Diana's own particles on a marked burrow - 0 off, 1 some, 2 many. There whatever Minecraft's particle setting says; off with Effects: Off. */
	public int dianaParticles = 2;
	/**
	 * (3.4) Diana in a party: the mobs a shared waypoint is made for (and that go out to the party when you dig one), "Coordinates" for a
	 * line without a mob's name; your mob as a party line by itself; "!" commands answered with your numbers.
	 */
	public java.util.Set<String> dianaPartyMobs = new java.util.HashSet<>(java.util.List.of("Minos Inquisitor", "Sphinx", "King Minos", "Manticore", "Coordinates"));
	/** 6.2 (asked for): which shared mobs show a waypoint, apart from which you tell the party about (dianaPartyMobs). */
	public java.util.Set<String> dianaShowMobs = new java.util.HashSet<>(java.util.List.of("Minos Inquisitor", "Sphinx", "King Minos", "Manticore", "Coordinates"));
	public boolean dianaAutoShare = true, dianaPartyCommands = true;
	/** (3.7) Diana: your own rare mob's health goes to the party by itself at half, a quarter and a tenth. */
	public boolean dianaAutoHealth = true;
	/** Relay confirmed shared-mob deaths via party chat, independently of health updates. */
	public boolean dianaSharedDeath = true;
	/**
	 * (3.4) Roles: sign in to the service so other SkyGlass users see your role's diamond (off: nothing is sent, your row is taken
	 * away) - your Diana numbers and what you wear for your profile - show the diamonds - show the looks others gave their names.
	 */
	public boolean rolesOnline = true, rolesProfile = true, roleBadges = true, roleNames = true;
	/** (3.8) The chat between SkyGlass users (/sgc), and a line when one of them comes online. */
	public boolean ircChat = true, ircOnline = true;
	/** (3.4) The one-time note that SkyGlass users see each other was shown. */
	public boolean rolesNoticed = false;
	/** (3.4) Diana: the loot of a rare mob as a three-second roll; its chat line comes when the roll has stopped. */
	public boolean dianaRoll = true;
	/** 6.4 (asked for): SBO's party finder (party/PartyBoard) - the invite of a leader you asked there is taken by itself (not in legit). */
	public boolean partyAccept = true;
	/**
	 * 6.4 (asked for): your own picture on the map that hangs in the Hub (world/HubMap) - whether it shows, the file or web address it came from, how it
	 * fits the board (0 fills it, 1 all of the picture, 2 stretched) and the board you chose yourself (empty: the biggest one, which it remembers).
	 */
	public boolean hubMap = true;
	public String hubMapImage = "", hubMapBoard = "", hubMapFound = "";
	public int hubMapFit;
	public boolean bestiaryHud = false;
	public boolean bestiaryLevelUpTitle = true;
	/** 5.2: in the Bestiary menu, a family's tooltip says how many kills are left to the next tier and to the last one. */
	public boolean bestiaryKills = true;
	/** 5.2: in a sack's menu, an item that is full gets a red frame. */
	public boolean sackFullMark = true;
	public boolean routeHud = true;
	public boolean routeAutoSkip = true;
	/** 5.1: the way to the next waypoint as it really is - walk, warp or wall (nav/RoutePath); off: a straight line. */
	public boolean routePath = true;
	/** 5.2: while a route is recorded (nav/RouteRecorder), every warp adds the spot you land on as a waypoint. */
	public boolean routeRecordWarps = true;
	/** 5.1: the banners of route cards move (nav/RouteBanner); with Effects Minimal only the card under the mouse, with Off none. */
	public boolean routeBanners = true;
	public int bestiaryMode;
	public java.util.Set<String> bestiaryMobs = new java.util.HashSet<>();
	/** (3.2, D6) Diana: the tone of a big drop - 0 level up with a chime, 1 chime, 2 bell, 3 fanfare, 4 none. */
	public int dianaDropSound = 0;
	/** (3.2, soft) Diana: the rare mobs also through walls, with a line. */
	public boolean dianaMobEsp = true;
	/** Skin texture ids of the fairy soul head (the last part of its texture URL). */
	public java.util.List<String> fairySoulTextures = new java.util.ArrayList<>(java.util.List.of("299ea120bd83d0c81a3c4627f5bce1b12fb03bcb57779c63dcc77e3f4ae8a793"));
	/** Garden: the pests through walls (soft); the infested plots' borders with their number. */
	public boolean gardenPests = true, pestPlots = true;
	/** Preview of where Aspect of the End / Void / Etherwarp would put you. */
	public boolean tpPreview = false;
	/** The camera - and in third person your figure - glides to where a teleport put you instead of jumping. */
	public boolean tpSmooth = true;
	/** A short pulse where you leave and arrive when you teleport (Aspect of the End / Void, Etherwarp, Wither Impact). */
	public boolean tpBurst = true;
	/** A small pulse when you use Diana's items: the spade, the healing wands, the Florid Zombie Sword and the Daedalus blades. */
	public boolean itemFx = true;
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
	public boolean crownAvariceHud = true;
	/** (11.12.2026, ordered) The "Now playing" card: Spotify's song (or any player's) from Windows' media controls; /sg music play|next|prev. */
	public boolean nowPlaying = false;
	/** (11.12.2026, ordered) Your Discord status while you play SkyBlock (hud/DiscordStatus): two lines of your choice and the time. */
	public boolean discordStatus = false;
	/** Its lines: 0 island, 1 place, 2 purse, 3 your own text, 4 nothing (DiscordStatus.LINES). */
	public int discordTop = 0, discordBottom = 1;
	/** Your own line (/sg discord text ...) and your own Discord application id (/sg discord app ...; empty: SkyGlass's). */
	public String discordText = "", discordAppId = "";
	/** A "Get SkyGlass" button under the status. */
	public boolean discordButton = true;
	/** Hides SkyBlock's own action bar (the numbers are on the bars). */
	public boolean hudHideActionBar = true;
	/** The small cards beside the hotbar: vitality, charges and drill fuel on the right, arrows or bait on the left (1.57.3). */
	public boolean hudSideBars = true;
	/** The skill XP gain bar above health and mana. */
	public boolean hudSkillBar = true;
	/** The small numbers on the bars. */
	public boolean hudBarText = true;
	/** Item tooltips as glass, with a border in the item's rarity colour. */
	public boolean glassTooltips = true;
	/** The rarity colour as the border of an item's tooltip. */
	public boolean rarityTooltips = true;
	/** 25.12.2026: SkyGlass's own item tooltip - stats, gemstones and enchantments in order; off: Hypixel's lines. */
	public boolean tipCard = true;
	/** In it: what of a stat comes from potato books, the reforge, gemstones and the dungeon. */
	public boolean tipStatParts = true;
	/** Dropped items glow in their rarity colour (10.12.2026: no longer the items in item frames). */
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
	/** The widgets of the settings' dashboard; null: the ones it starts with (settings/Dashboard). */
	public List<DashWidget> dashboard;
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
		pos(m, "powder", 0.012121212f, 0.40989944f, 0.9f); // where the profit card is: it steps aside while the powder card shows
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
			if (read(file)) {
				fresh = false;
				keepGood(file);
			} else {
				// 4.10: an unreadable config is never just written over - it is kept, and the last one that could be read comes back
				keepBroken(file);
				Path good = lastGood();
				if (Files.exists(good) && read(good)) {
					fresh = false;
					SkyGlass.LOGGER.warn("config.json could not be read - went back to {}", good.getFileName());
				}
			}
		}
		if (fresh) instance = startSettings();
		instance.sanitize();
		save();
	}

	/** Reads a config file into {@link #instance}. False when it is not there, empty or not a config. */
	private static boolean read(Path file) {
		try {
			com.google.gson.JsonObject json = GSON.fromJson(Files.readString(file), com.google.gson.JsonObject.class);
			GlassConfig loaded = json == null ? null : GSON.fromJson(json, GlassConfig.class);
			if (loaded == null) return false;
			archiveLegacyNameStyle(json);
			instance = loaded;
			return true;
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not read {}", file.getFileName(), e);
			return false;
		}
	}

	/** The config as it was at the last start that could read it (4.10). */
	private static Path lastGood() {
		return dir().resolve("config.last-good.json");
	}

	private static void keepGood(Path file) {
		try {
			Files.copy(file, lastGood(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			SkyGlass.LOGGER.warn("Could not keep a copy of the config", e);
		}
	}

	/** A config that could not be read stays beside the new one, with the time in its name (at most three of them). */
	private static void keepBroken(Path file) {
		try {
			String stamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
			Files.copy(file, dir().resolve(brokenName(stamp)), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			try (java.util.stream.Stream<Path> s = Files.list(dir())) {
				List<String> all = new ArrayList<>();
				for (Path p : (Iterable<Path>) s::iterator) all.add(p.getFileName().toString());
				for (String old : brokenToDrop(all, 3)) Files.deleteIfExists(dir().resolve(old));
			}
		} catch (IOException e) {
			SkyGlass.LOGGER.warn("Could not keep the unreadable config", e);
		}
	}

	static String brokenName(String stamp) {
		return "config.broken-" + stamp + ".json";
	}

	/** Of the file names in the config folder: the kept unreadable configs beyond the newest {@code keep} (the time in the name sorts them). */
	static List<String> brokenToDrop(List<String> names, int keep) {
		List<String> broken = new ArrayList<>();
		for (String n : names) if (n.startsWith("config.broken-") && n.endsWith(".json")) broken.add(n);
		java.util.Collections.sort(broken);
		return new ArrayList<>(broken.subList(0, Math.max(0, broken.size() - keep)));
	}

	/** The old shared look has no account identity. Keep it available for recovery without picking an owner. */
	private static void archiveLegacyNameStyle(com.google.gson.JsonObject json) {
		if (!json.has("nameStyle") || !json.get("nameStyle").isJsonObject()) return;
		try {
			dev.skyglass.roles.NameStyle legacy = GSON.fromJson(json.get("nameStyle"), dev.skyglass.roles.NameStyle.class);
			if (legacy == null || legacy.cleaned().isDefault()) return;
			Path directory = Files.createDirectories(dir().resolve("chroma"));
			Files.writeString(directory.resolve("legacy-unassigned.json"), GSON.toJson(legacy), java.nio.file.StandardOpenOption.CREATE_NEW);
		} catch (java.nio.file.FileAlreadyExistsException ignored) {
			// A previous start already saved the original shared look.
		} catch (IOException | com.google.gson.JsonParseException e) {
			SkyGlass.LOGGER.warn("Could not archive the shared Chroma style", e);
		}
	}

	/**
	 * Back to the factory look and behaviour. What belongs to the player and not to a setting stays (4.10: all of {@link Profiles#DATA} -
	 * the accessory bag, slayer bests, pet items, learnt names, favourites; before, only the favourites were kept).
	 */
	public static void resetSettings() {
		GlassConfig fresh = fromJson(resetJson(toJson(startSettings()), toJson(instance), Profiles.DATA));
		fresh.sanitize();
		instance = fresh;
		save();
	}

	/**
	 * The start settings with the player's own data put back in. "rev" is not carried over: the start settings are as old as their own
	 * rev says, and {@link #sanitize} has to bring them up to date.
	 */
	static com.google.gson.JsonObject resetJson(com.google.gson.JsonObject start, com.google.gson.JsonObject current, Set<String> data) {
		for (String k : data) if (!k.equals("rev") && current.has(k)) start.add(k, current.get(k));
		return start;
	}

	/**
	 * The settings a new player starts with (1.59.30, asked for): the owner's own choice of what is on and off, where the cards sit and
	 * which keys do what - {@code assets/skyglass/default-config.json}, made from his config without what belongs to one player (pets,
	 * slayer bests, learned names). What a later version adds and the file does not name yet starts as the catalog's essentials say.
	 */
	private static GlassConfig startSettings() {
		GlassConfig base = new GlassConfig();
		essentials.accept(base);
		try (java.io.InputStream in = GlassConfig.class.getResourceAsStream("/assets/skyglass/default-config.json")) {
			if (in == null) return base;
			Gson onto = new GsonBuilder().registerTypeAdapter(GlassConfig.class, (com.google.gson.InstanceCreator<GlassConfig>) t -> base).create();
			GlassConfig start = onto.fromJson(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8), GlassConfig.class);
			if (start == null) return base;
			start.streamerMode = false;
			dev.skyglass.Edition.start(start);
			return start;
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not read the start settings, using the essentials", e);
			return base;
		}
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

	// ------------------------------------------------------------------------------------------------ profiles (2.4)

	/** The config as JSON (config/Profiles keeps one per profile). */
	public static com.google.gson.JsonObject toJson(GlassConfig c) {
		return GSON.toJsonTree(c).getAsJsonObject();
	}

	public static GlassConfig fromJson(com.google.gson.JsonElement e) {
		return GSON.fromJson(e, GlassConfig.class);
	}

	/** Puts a config in place of the running one (a profile was chosen): checked, then saved as config.json. */
	public static void adopt(GlassConfig c) {
		if (c == null) return;
		c.sanitize();
		instance = c;
		save();
	}

	/** The start settings a new player gets, as JSON (a new profile "Start settings"). */
	public static com.google.gson.JsonObject startJson() {
		return toJson(startSettings());
	}

	/** Only what every SkyBlock player needs on, as JSON (a new profile "Minimal"). */
	public static com.google.gson.JsonObject essentialsJson() {
		GlassConfig base = new GlassConfig();
		essentials.accept(base);
		return toJson(base);
	}

	public static void save() {
		Path file = dir().resolve("config.json");
		String json = GSON.toJson(instance);
		// 4.10: written beside the config and then moved over it, so a crash in the middle never leaves half a file
		Path part = dir().resolve("config.json.part");
		boolean written = false;
		try {
			Files.writeString(part, json);
			written = true;
			try {
				Files.move(part, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
			} catch (IOException atomic) { // a file system without it, or the file is held open for a moment
				Files.move(part, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException e) {
			if (written) { // only the move failed (the new text is safe beside it): the old way rather than not at all
				try {
					Files.writeString(file, json);
					Files.deleteIfExists(part);
				} catch (IOException e2) {
					SkyGlass.LOGGER.warn("Could not save config", e2);
				}
			} else SkyGlass.LOGGER.warn("Could not save config - the file of before stays", e); // a full disk must not empty it
		}
		dev.skyglass.Addons.save(); // extra parts keep their own settings (1.59.38)
	}

	private void sanitize() {
		if (bestiaryMobs == null) bestiaryMobs = new java.util.HashSet<>();
		if (otherModsAsked == null) otherModsAsked = new java.util.LinkedHashSet<>();
		if (leftToOthers == null) leftToOthers = new java.util.LinkedHashMap<>();
		leftToOthers.values().removeIf(java.util.Objects::isNull);
		if (bestiaryMode != 1) bestiaryMode = 0;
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
		if (packMine == null) packMine = new java.util.HashMap<>();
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
		if (rev < 9) { // 1.56.10 (asked for): the Booster Cookie title never comes unless switched on again
			cookieReminder = false;
			rev = 9;
		}
		if (keybinds == null) keybinds = new java.util.HashMap<>();
		if (rev < 12) rev = 12; // 11 and 12 were keys of a part that is not in the public SkyGlass (1.59.38)
		if (rev < 13) { // 1.57.14 (asked for): the slayer cards on again - they were switched off with the other cards in 1.56.8
			slayerBossCard = true;
			slayerSessionCard = true;
			rev = 13;
		}
		if (rev < 14) { // 1.59.35: the powder card starts where the profit card is (that one steps aside while the powder card shows)
			HudPos profit = hudPos == null ? null : hudPos.get("profit");
			if (profit != null && !hudPos.containsKey("powder")) {
				HudPos p = new HudPos();
				p.fx = profit.fx;
				p.fy = profit.fy;
				p.scale = profit.scale;
				hudPos.put("powder", p);
			}
			rev = 14;
		}
		if (eventRemind == null) eventRemind = new java.util.HashMap<>();
		if (aliases == null) aliases = new java.util.HashMap<>();
		if (wheel == null) wheel = new java.util.ArrayList<>();
		wheel.replaceAll(s -> s == null ? "" : s);
		if (rev < 15) { // 1.59.39 (asked for): two shortcuts to start with, where those short words are free - Settings > Keys changes them
			aliases.putIfAbsent("h", "hub");
			aliases.putIfAbsent("d", "warp dungeon_hub");
			rev = 15;
		}
		if (rev < 16) { // 3.2 (asked for: "guess warp soll wirklich funktionieren"): the Diana warp had no key - Z, once, unless one was chosen
			keybinds.putIfAbsent("@dianaWarp", 90);
			rev = 16;
		}
		if (dianaPartyMobs == null) dianaPartyMobs = new java.util.HashSet<>(java.util.List.of("Minos Inquisitor", "Sphinx", "King Minos", "Manticore", "Coordinates"));
		if (dianaShowMobs == null) dianaShowMobs = new java.util.HashSet<>(java.util.List.of("Minos Inquisitor", "Sphinx", "King Minos", "Manticore", "Coordinates"));
		if (rev < 17) { // 3.4: telling the party where your rare mob is had no key either - M, once, unless one was chosen
			keybinds.putIfAbsent("@dianaShare", 77);
			rev = 17;
		}
		if (rev < 18) { // 4.13 (asked for): the Crimson Isle reputation helper takes your data by itself and is a card on the island
			crimsonReputationHud = true;
			rev = 18;
		}
		if (rev < 19) { // 6.12.2026 (asked for): the item finder on O, once - unless O does something else already
			if (!keybinds.containsValue(79)) keybinds.putIfAbsent("@finder", 79);
			rev = 19;
		}
		if (rev < 20) { // 6.12.2026 (asked for: "die item list soll ... anzeigen was ich besitze"): the finder is the item list now - one key
			Integer finder = keybinds.remove("@finder");
			if (finder != null && !keybinds.containsKey("@items")) keybinds.put("@items", finder);
			rev = 20;
		}
		if (rev < 21) { // 15.12.2026 (asked for): the NPC list on H, once - unless H does something else already
			if (!keybinds.containsValue(72)) keybinds.putIfAbsent("@npcs", 72);
			rev = 21;
		}
		if (rev < 22) { // 15.12.2026 (asked for): Voice was on but had no key to hold
			if (aiVoice) giveTalkKey();
			rev = 22;
		}
		if (rev < 23) { // 6.2 (asked for: "Meter Toleranz fuer die warps auf 0"): a warp never lands you farther from the burrow than you were
			dianaWarpMin = 0;
			rev = 23;
		}
		if (rev < 25) { // 27.12.2026 (his word): the Core is gone, and its key does again what it did
			keybinds.remove("@core");
			rev = 25;
		}
		if (rev < 26) { // 28.12.2026 (asked for: windows and overlays of real glass): the world behind them is soft
			blur = true;
			rev = 26;
		}
		if (rev < 27) {
			// German # is the physical backslash key. Never replace an existing shortcut.
			if (!keybinds.containsValue(92)) keybinds.putIfAbsent(dev.skyglass.hud.StreamBreak.KEY, 92);
			rev = 27;
		}
		if (dev.skyglass.Preview.MAP && !mapKeyGiven) { // 24.12.2026: only a test build has the map, so this is no step of its own above
			mapKeyGiven = true;
			if (!keybinds.containsValue(77)) keybinds.putIfAbsent(dev.skyglass.map.MapScreen.KEY, 77);
		}
		if (accessoryBag == null) accessoryBag = new java.util.HashMap<>();
		if (honeyhives == null) honeyhives = new java.util.HashMap<>();
		if (oreEsp == null) oreEsp = new java.util.HashSet<>();
		if (huntMobs == null) huntMobs = new java.util.TreeMap<>();
		huntMobs.values().removeIf(java.util.Objects::isNull);
		breakTimerLead = Math.max(0, Math.min(150, breakTimerLead));
		freezeLead = Math.max(-300, Math.min(300, freezeLead));
		treeTitleSize = treeTitleSize <= 0 ? 100 : Math.max(50, Math.min(250, treeTitleSize));
		wormCap = wormCap <= 0 ? 10 : Math.max(3, Math.min(60, wormCap));
		coldWarnAt = coldWarnAt <= 0 ? 50 : Math.max(20, Math.min(95, coldWarnAt)); // 1.57.1
		fishingTrophyHide = Math.max(0, Math.min(2, fishingTrophyHide)); // 1.57.2
		fishingCap = fishingCap <= 0 ? 10 : Math.max(5, Math.min(60, fishingCap)); // the board's "Nearby 7/10" divides by it (1.57.2)
		oreEspRange = oreEspRange <= 0 ? 48 : Math.max(16, Math.min(96, oreEspRange));
		honeyhives.values().removeIf(java.util.Objects::isNull);
		capsuleLineWidth = capsuleLineWidth <= 0 ? 7 : Math.min(12, capsuleLineWidth);
		espLineWidth = espLineWidth <= 0 ? 6 : Math.min(12, espLineWidth);
		accessoryBag.values().removeIf(java.util.Objects::isNull);
		effects = Math.max(0, Math.min(2, effects));
		fpsGoal = Math.max(30, Math.min(144, fpsGoal));
		espRange = Math.max(16, Math.min(160, espRange));
		farEntityRange = farEntityRange <= 0 ? 48 : Math.max(16, Math.min(128, farEntityRange));
		effectAlertMinutes = effectAlertMinutes <= 0 ? 5 : Math.max(1, Math.min(30, effectAlertMinutes));
		if (reforgeTargets == null) reforgeTargets = new java.util.LinkedHashMap<>();
		if (hudPos == null) hudPos = new java.util.HashMap<>();
		if (slayerBest == null) slayerBest = new java.util.HashMap<>();
		if (slayerGoals == null) slayerGoals = new java.util.HashMap<>();
		if (slayerLevels == null) slayerLevels = new java.util.HashMap<>();
		if (keybinds == null) keybinds = new java.util.HashMap<>();
		if (petItems == null) petItems = new java.util.HashMap<>();
		if (readyAgain == null) readyAgain = new HashMap<>();
		readyAgain.values().removeIf(java.util.Objects::isNull);
		if (localTimecharms == null) localTimecharms = new HashMap<>();
		localTimecharms.values().removeIf(java.util.Objects::isNull);
		if (cakeYears == null) cakeYears = new HashMap<>();
		cakeYears.values().removeIf(java.util.Objects::isNull);
		if (cakeClaimed == null) cakeClaimed = new HashMap<>();
		cakeClaimed.values().removeIf(java.util.Objects::isNull);
		if (effectSeconds == null) effectSeconds = new HashMap<>();
		effectSeconds.values().removeIf(java.util.Objects::isNull);
		if (carnivalDay == null) carnivalDay = new HashMap<>();
		carnivalDay.values().removeIf(java.util.Objects::isNull);
		if (markedPlayers == null) markedPlayers = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
		markedPlayers.removeIf(java.util.Objects::isNull);
		hudPos.values().removeIf(java.util.Objects::isNull);
		for (HudPos p : hudPos.values()) {
			p.fx = Float.isFinite(p.fx) ? Math.max(0f, Math.min(1f, p.fx)) : 0f;
			p.fy = Float.isFinite(p.fy) ? Math.max(0f, Math.min(1f, p.fy)) : 0f;
			p.scale = Float.isFinite(p.scale) ? Math.max(0.5f, Math.min(2f, p.scale)) : 1f;
		}
		pickupLogSeconds = Math.max(2, Math.min(20, pickupLogSeconds));
		profitItems = Math.max(3, Math.min(15, profitItems));
		cornerRadius = Math.max(0, Math.min(12, cornerRadius));
		chatLift = Math.max(-120, Math.min(120, chatLift));
		if (boardLayoutRev < 2) boardAnchor = 0;
		if (boardLayoutRev < 3) { // everything on the board, a little larger; older configs are moved once, after that the choice is theirs
			boardCompact = false;
			boardScale = 1.1f;
		}
		if (boardLayoutRev < 4) tabWidth = 1.0f; // the tab list a little narrower
		if (boardLayoutRev < 6) boardCompact = true; // the slim board is the default now (once; after that the choice is theirs)
		if (boardLayoutRev < 7) boardMode = 1; // the balanced board between full and compact is the default now (once)
		if (boardLayoutRev < 9) { // 27.12.2026, asked for: fewer lines on the board and the farming cards (once; every one of them can be switched on again)
			if (boardMode == 0) boardMode = 1;
			farmingToday = farmingRare = false;
		}
		boardMode = Math.max(0, Math.min(2, boardMode));
		boardCompact = boardMode == 2;
		if (boardLayoutRev < 8) hollowsWalls = false; // the area walls are off now (once; they can be switched on again)
		boardLayoutRev = 9;
		mineCommAnchor = Math.max(0, Math.min(3, mineCommAnchor));
		mineCommScale = Math.max(0.7f, Math.min(1.5f, mineCommScale));
		boardAnchor = Math.max(0, Math.min(3, boardAnchor));
		boardScale = Math.max(0.8f, Math.min(1.3f, boardScale));
		boardMayor = Math.max(0, Math.min(2, boardMayor));
		glassOpacity = Math.max(0.15f, Math.min(1f, glassOpacity));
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

	public boolean boardSowdustSession = true;

	public boolean progressDetails = true;

	public boolean stockDetails = true;

	public boolean marketDetails = true;

	public boolean menuProgress = true;

	public int bazaarQuantity1 = 64;

	public int bazaarQuantity2 = 160;

	public int bazaarQuantity3 = 640;

	public boolean guardMenuFillers = true;

	public boolean flowstateBoard = true;

	public boolean precisionSpot = true;

	public boolean thunderSparks = true;

	public boolean jacobMedalTarget = true;

	public boolean anitaHelper = true;

	public boolean noSuffocate = true;

	public boolean contestMarks = true;

	public boolean hubPlayers = true;

	public boolean harpKeys = true;

	public boolean essenceLevels = true;

	public boolean rngMeterMarks = true;

	public boolean powerStoneMarks = true;

	public boolean chosenMarks = true;

	public boolean guardianHint = true;

	public boolean cakeHelper = true;

	public boolean clockReady = true;

	public boolean ubikReady = true;

	public Map<String, Long> readyAgain = new HashMap<>();

	public Map<String, Set<Integer>> cakeYears = new HashMap<>();

	public boolean partyGlow = false;

	public boolean markedGlow = true;

	public boolean markedChat = true;

	public Set<String> markedPlayers = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

	public boolean cakeReminder = true;

	public boolean stonksReminder = true;

	public boolean darkAuctionRow = true;

	public boolean starCultRow = true;

	public Map<String, Integer> cakeClaimed = new HashMap<>();

	public long stonksBid = 0L;

	public long stonksBidAt = 0L;

	public boolean otherEffectAlert = true;

	public boolean gummyAlert = true;

	public long stonksWarnedRound;

	public Map<String, Integer> effectSeconds = new HashMap<>();

	public boolean riftAnimals = true;

	public boolean riftVermin = true;

	public boolean riftEffigies = true;

	public boolean riftBerberis = true;

	public boolean riftOrbs = true;

	public boolean jerryGlow = true;

	public boolean areaBossGlow = true;

	public boolean crimsonRespawn = true;

	public boolean carnivalTickets = true;

	public boolean hungryHiker = true;

	public Map<String, Long> carnivalDay = new HashMap<>();

	public boolean gifHud = true;

	public boolean autoGetFromSack;
}
