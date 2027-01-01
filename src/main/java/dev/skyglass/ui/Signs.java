package dev.skyglass.ui;

import dev.skyglass.gui.SheetBatch;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/**
 * The small white symbols of the scoreboard and the HUD's cards (7.12.2026, asked for: clearer, with more colours and structure): one for every
 * category and every kind of line, painted in the colour of its line. One sheet, drawn by {@code tools/icons/duo.py}.
 */
public final class Signs {
	private Signs() {
	}

	private static final SheetBatch.Builder BATCH = new SheetBatch.Builder(Identifier.fromNamespaceAndPath("skyglass", "textures/gui/signs.png"));
	private static final int COLS = 8, ROWS = 32;

	/** The cells of the sheet, in the order of tools/icons/duo.py. */
	public static final int NONE = -1, COIN = 0, BANK = 1, BITS = 2, GEM = 3, INGOT = 4, SPARKLE = 5, STAR = 6, FLAME = 7, POWDER = 8, UP = 9, PICKAXE = 10, HEART = 11, SNOW = 12,
			BELL = 13, DOOR = 14, SKULL = 15, GEAR = 16, SWORD = 17, CLOCK = 18, CHART = 19, SPROUT = 20, PERSON = 21, BUG = 22, DROP = 23, TROPHY = 24, TREE = 25, FISH = 26, COOKIE = 27,
			ARROW = 28, BOLT = 29, PEOPLE = 30, POTION = 31, CROWN = 32, CHECK = 33, CALENDAR = 34, PORTAL = 35, EYE = 36, SPIDER = 37, VOLCANO = 38, HOME = 39, ANVIL = 40, PIN = 41,
			SUN = 42, MOON = 43, INFO = 44, WHEAT = 45, PAW = 46, SHIELD = 47, DOT = 48, FLAG = 49, GHOST = 50, CHEST = 51, KEY = 52, BAG = 53, HOOK = 54, AXE = 55, TARGET = 56, EGG = 57,
			SHOVEL = 58, SHARD = 59, CHAIN = 60, MEDAL = 61, HOURGLASS = 62, WARP = 63;

	/** 1.1.2027: the signs of slayers, dungeons, essences, the Rift, events, the hunt, places and stats, in the order of sg_icons3.py (texture workspace). */
	public static final int REVENANT = 64, TARANTULA = 65, SVEN = 66, VOIDGLOOM = 67, INFERNO = 68, RIFTSTALKER = 69, SLAYER_QUEST = 70, SLAYER_BOSS = 71, SLAYER_SLAIN = 72, SLAYER_MINI = 73,
			TIER_1 = 74, TIER_2 = 75, TIER_3 = 76, TIER_4 = 77, TIER_5 = 78, SLAYER_XP = 79, RNG_METER = 80, SLAYER_COST = 81, RARE_DROP = 82, MADDOX = 83, PROFESSOR = 84,
			LIVID = 85, GUARDIAN = 86, MASTER_MODE = 87, CLASS_HEALER = 88, CLASS_MAGE = 89, CLASS_BERSERK = 90, CLASS_ARCHER = 91, CLASS_TANK = 92, SECRET = 93,
			KEY_WITHER = 94, KEY_BLOOD = 95, CRYPT = 96, PUZZLE = 97, TRAP = 98, SCORE = 99, DEATHS = 100, DUNGEON_TIME = 101, FIRE_FREEZE = 102, LEAP = 103,
			BLESSING_POWER = 104, BLESSING_LIFE = 105, BLESSING_WISDOM = 106, BLESSING_STONE = 107, BLESSING_TIME = 108, CHEST_WOOD = 109, CHEST_GOLD = 110,
			CHEST_DIAMOND = 111, CHEST_EMERALD = 112, CHEST_OBSIDIAN = 113, CHEST_BEDROCK = 114, ESSENCE_WITHER = 115, ESSENCE_UNDEAD = 116, ESSENCE_DRAGON = 117,
			ESSENCE_SPIDER = 118, ESSENCE_ICE = 119, ESSENCE_GOLD = 120, ESSENCE_DIAMOND = 121, ESSENCE_CRIMSON = 122, ESSENCE_FOREST = 123, ESSENCE_FOSSIL = 124,
			ESSENCE_SAFARI = 125, ESSENCE_SUNGECKO = 126, MOTES = 127, RIFT_TIME = 128, ENIGMA = 129, TIMECHARM = 130, INFUSION = 131, VAMPIRE = 132, MIRRORVERSE = 133,
			WYLD_WOODS = 134, BLACK_LAGOON = 135, LIVING_CAVE = 136, COLOSSEUM = 137, STILLGORE = 138, MOUNTAINTOP = 139, WEST_VILLAGE = 140, DREADFARM = 141, RIFT_PLAZA = 142,
			DIANA_TRAIL = 143, DIANA_DIG = 144, INQUISITOR = 145, HOPPITY_EGG = 146, HOPPITY_RABBIT = 147, CHOCOLATE = 148, JERRY = 149, SPOOKY = 150, NEW_YEAR = 151,
			TRAVELING_ZOO = 152, MINING_FIESTA = 153, FISHING_FESTIVAL = 154, DARK_AUCTION = 155, JACOB = 156, MAYOR = 157, ELECTION = 158, GALATEA = 159, FIG = 160,
			MANGROVE = 161, TREE_GIFT = 162, WHISPERS = 163, AGATHA = 164, HUNT_SHARD = 165, FUSION = 166, LASSO = 167, HUNT_NET = 168, LAND_TRAP = 169, WATER_TRAP = 170,
			BLACK_HOLE = 171, HUNTING_BOX = 172, FISH_WATER = 173, FISH_LAVA = 174, TROPHY_FISH = 175, SEA_CREATURE = 176, RARE_CATCH = 177, SHARK = 178, BAIT = 179,
			HOTSPOT = 180, SEA_WORM = 181, DOUBLE_HOOK = 182, MAGE_FACTION = 183, BARBARIAN = 184, REPUTATION = 185, CRIMSON_MINI = 186, MAGMA_BOSS = 187, END_CRYSTAL = 188,
			END_DRAGON = 189, END_GOLEM = 190, ZEALOT = 191, SUMMONING_EYE = 192, VISITORS = 193, GREENHOUSE = 194, MUTATION = 195, SPRAYONATOR = 196, PEST_KINDS = 197,
			JACOB_TICKET = 198, MEDALS = 199, BEE = 200, LOC_HUB = 201, LOC_ISLAND = 202, LOC_GARDEN = 203, LOC_GOLD_MINE = 204, LOC_DEEP_CAVERNS = 205, LOC_DWARVEN = 206,
			LOC_HOLLOWS = 207, LOC_GLACITE = 208, LOC_MINESHAFT = 209, LOC_SPIDER = 210, LOC_END = 211, LOC_CRIMSON = 212, LOC_PARK = 213, LOC_GALATEA = 214, LOC_BAYOU = 215,
			LOC_JERRY = 216, LOC_RIFT = 217, LOC_DUNGEON = 218, ST_HEALTH = 219, ST_DEFENSE = 220, ST_MANA = 221, ST_STRENGTH = 222, ST_CRIT_CHANCE = 223, ST_CRIT_DAMAGE = 224,
			ST_FEROCITY = 225, ST_MAGIC_FIND = 226, ST_SPEED = 227, ST_MINING_SPEED = 228, ST_MINING_FORTUNE = 229, ST_PRISTINE = 230, ST_BREAKING_POWER = 231,
			ST_FARMING_FORTUNE = 232, ST_SEA_CREATURE = 233, ST_PET_LUCK = 234, APP_DIANA = 235, APP_RIFT = 236, APP_CRIMSON = 237, APP_EVENTS = 238, APP_AI = 239,
			APP_MINIMAP = 240, APP_GIF = 241, APP_CHROMA = 242, APP_ROLES = 243, APP_WHEEL = 244, APP_DUNGEON = 245, APP_SPIDER = 246, APP_END = 247, APP_BESTIARY = 248;

	public static void begin() {
		BATCH.clear();
	}

	/** One symbol, {@code size} GUI pixels square. All from {@link #begin} to {@link #end} are one element for the game. */
	public static void draw(int sign, float x, float y, float size, int argb) {
		if (sign < 0) return;
		float u = sign % COLS / (float) COLS, v = sign / COLS / (float) ROWS;
		BATCH.add(x, y, size, size, u, v, u + 1f / COLS, v + 1f / ROWS, argb);
	}

	public static void end(GuiGraphicsExtractor g) {
		BATCH.submit(g);
	}
}
