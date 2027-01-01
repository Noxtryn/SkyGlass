package dev.skyglass.board;

import static dev.skyglass.ui.Signs.*;

import dev.skyglass.ui.Signs;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Which of the HUD's symbols ({@link Signs}) a category and a line of the scoreboard have. */
final class BoardIcons {
	private BoardIcons() {
	}

	/** The symbol of a category by its title. */
	static int ofSection(String title) {
		String s = title.toLowerCase(Locale.ROOT);
		for (Object[] e : SECTIONS) if (s.startsWith((String) e[0])) return (int) e[1];
		return s.endsWith(" xp") ? CHART : INFO;
	}

	private static final Object[][] SECTIONS = {{"island", HOME}, {"alert", BELL}, {"wallet", COIN}, {"perk", BOLT}, {"powder", POWDER}, {"mining", PICKAXE}, {"commission", CHECK}, {"forge", ANVIL},
			{"slayer", SLAYER_QUEST}, {"garden", WHEAT}, {"farming", WHEAT}, {"pests", BUG}, {"foraging", TREE}, {"whispers", WHISPERS}, {"fishing", FISH}, {"combat", SWORD}, {"the end", LOC_END},
			{"spider", SPIDER}, {"crimson", VOLCANO}, {"kuudra", SKULL}, {"dungeon", LOC_DUNGEON}, {"rift", PORTAL}, {"event", CALENDAR}, {"skill", CHART}, {"mayor", MAYOR}, {"session", CLOCK},
			{"objective", PIN}, {"bestiary", PAW}, {"collection", BANK}, {"daily", CHECK}, {"party", PEOPLE}, {"account", PERSON}, {"essence", SPARKLE}, {"stats", CHART},
			// what only the tab list's widgets are called
			{"pickaxe", PICKAXE}, {"crystal", GEM}, {"trophy", TROPHY_FISH}, {"timer", CLOCK}, {"visitor", VISITORS}, {"crop", WHEAT}, {"composter", SPROUT}, {"jacob", JACOB}, {"agatha", AGATHA},
			{"tree", TREE}, {"salt", POTION}, {"trap", LAND_TRAP}, {"reputation", REPUTATION}, {"faction", REPUTATION}, {"dragon", END_DRAGON}, {"shen", PORTAL}, {"starborn", STAR}, {"election", ELECTION}, {"pet", PAW},
			{"cookie", COOKIE}, {"minion", PERSON}, {"fire sale", COIN}};

	private static final Map<String, Integer> KNOWN = new HashMap<>();

	/** The symbol of a line: by what it is ({@code key}), {@link Signs#DOT} for one without its own. */
	static int of(String key) {
		Integer i = KNOWN.get(key);
		if (i == null) {
			if (KNOWN.size() > 600) KNOWN.clear(); // some keys carry the words of the line
			KNOWN.put(key, i = find(key));
		}
		return i;
	}

	private static int find(String key) {
		String k = key.startsWith("last:") ? "stat:" + key.substring(5) : key;
		for (Object[] e : LINES) if (k.equals(e[0]) || ((String) e[0]).endsWith(":") && k.startsWith((String) e[0])) return (int) e[1];
		String low = k.toLowerCase(Locale.ROOT); // lines that Hypixel names itself (events, the composter): by a word in them
		for (Object[] e : WORDS) if (low.contains((String) e[0])) return (int) e[1];
		return DOT;
	}

	/** By key; one that ends with a colon stands for all that begin so. The first that fits counts. */
	private static final Object[][] LINES = {
			{"stat:PURSE", COIN}, {"stat:PIGGY", COIN}, {"stat:BITS", BITS}, {"stat:MOTES", MOTES}, {"stat:COPPER", INGOT}, {"stat:NORTH_STARS", STAR}, {"stat:GEMS", GEM}, {"stat:SOWDUST", POWDER},
			{"stat:PELTS", PAW}, {"stat:WHISPERS", WHISPERS}, {"stat:HOTF", HEART}, {"stat:TOKENS", COIN}, {"stat:HEAT", FLAME}, {"stat:COLD", SNOW}, {"stat:MITHRIL", POWDER}, {"stat:GEMSTONE", POWDER},
			{"stat:GLACITE", POWDER}, {"tab:bank", BANK}, {"soulflow", FLAME}, {"sbxp", UP}, {"bitsleft", BITS}, {"ess:Wither", ESSENCE_WITHER}, {"ess:Undead", ESSENCE_UNDEAD}, {"ess:Dragon", ESSENCE_DRAGON}, {"ess:Spider", ESSENCE_SPIDER}, {"ess:Ice", ESSENCE_ICE}, {"ess:Gold", ESSENCE_GOLD}, {"ess:Diamond", ESSENCE_DIAMOND}, {"ess:Crimson", ESSENCE_CRIMSON}, {"ess:Forest", ESSENCE_FOREST}, {"ess:Fossil", ESSENCE_FOSSIL}, {"ess:Safari", ESSENCE_SAFARI}, {"ess:Sun Gecko", ESSENCE_SUNGECKO}, {"tab:ess:Wither", ESSENCE_WITHER}, {"tab:ess:Undead", ESSENCE_UNDEAD}, {"tab:ess:Dragon", ESSENCE_DRAGON}, {"tab:ess:Spider", ESSENCE_SPIDER}, {"tab:ess:Ice", ESSENCE_ICE}, {"tab:ess:Gold", ESSENCE_GOLD}, {"tab:ess:Diamond", ESSENCE_DIAMOND}, {"tab:ess:Crimson", ESSENCE_CRIMSON}, {"tab:ess:Forest", ESSENCE_FOREST}, {"tab:ess:Fossil", ESSENCE_FOSSIL}, {"tab:ess:Safari", ESSENCE_SAFARI}, {"tab:ess:Sun Gecko", ESSENCE_SUNGECKO},
			{"ess:", SPARKLE}, {"tab:ess:", SPARKLE},
			{"hotm:skymall", STAR}, {"hotm:", HEART}, {"hotf:", HEART}, {"wh:", TREE}, {"pick", PICKAXE}, {"pick:", PICKAXE}, {"forge:", ANVIL}, {"shaft", DOOR}, {"cold", SNOW}, {"heat", FLAME},
			{"worms", BUG}, {"mevent", BELL}, {"pity", DOOR}, {"pityblock", PICKAXE}, {"corpses", SKULL}, {"scrap", GEAR}, {"com:", CHECK},
			{"sl:bar", SLAYER_QUEST}, {"sl:left", SLAYER_QUEST}, {"sl:fight", SLAYER_BOSS}, {"sl:slain", SLAYER_SLAIN}, {"sl:spawn", SLAYER_BOSS}, {"sl:time", CLOCK}, {"sl:kt", CLOCK}, {"sl:avg", CLOCK}, {"sl:lvl", SLAYER_XP},
			{"sl:next", UP}, {"sl:cost", SLAYER_COST}, {"sl:unknown", INFO}, {"sl:", SKULL}, {"slayer:bar", SWORD}, {"slayer:", SKULL},
			{"g:lvl", SPROUT}, {"g:pests", BUG}, {"g:pplots", BUG}, {"g:plast", CLOCK}, {"g:spray", SPRAYONATOR}, {"g:jacob", JACOB}, {"g:next", CLOCK}, {"g:vis", VISITORS}, {"g:v:", VISITORS}, {"g:ms", WHEAT},
			{"trevor", PAW}, {"trevor:", PAW}, {"f:tree", TREE}, {"f:pests", BUG}, {"fi:close", CLOCK}, {"fi:trophy", TROPHY_FISH}, {"fi:", FISH},
			{"e:dragon", END_DRAGON}, {"e:down", END_DRAGON}, {"e:eyes", SUMMONING_EYE}, {"e:prot", END_GOLEM}, {"e:", EYE}, {"sp:", SPIDER}, {"c:volcano", VOLCANO}, {"c:", REPUTATION}, {"k:", SKULL}, {"d:time", DUNGEON_TIME}, {"d:cleared", CHECK}, {"d:score", SCORE}, {"d:puz", PUZZLE}, {"d:rooms", DOOR}, {"d:Secrets", SECRET}, {"d:Secrets Found", SECRET}, {"d:Crypts", CRYPT}, {"d:Deaths", DEATHS}, {"d:Team Deaths", DEATHS},
			{"d:mate:B:", CLASS_BERSERK}, {"d:mate:M:", CLASS_MAGE}, {"d:mate:A:", CLASS_ARCHER}, {"d:mate:H:", CLASS_HEALER}, {"d:mate:T:", CLASS_TANK}, {"d:mate:", PERSON},
			{"r:motes", MOTES}, {"r:balance", MOTES}, {"r:worth", MOTES}, {"r:clock", RIFT_TIME}, {"r:gallery", TIMECHARM}, {"r:souls", ENIGMA}, {"r:puff", MOUNTAINTOP}, {"r:phase", RIFTSTALKER}, {"r:", PORTAL},
			{"sk:eta", CLOCK}, {"sk:", CHART}, {"se:time", CLOCK}, {"se:coins", COIN}, {"se:", CHECK},
			{"clock", CLOCK}, {"isl:name", HOME}, {"isl:players", PEOPLE}, {"isl:guests", PERSON}, {"tab:profile", PERSON}, {"tab:level", UP}, {"tab:pet", PAW}, {"tab:cookie", COOKIE},
			{"effects", POTION}, {"quiver", ARROW}, {"power", BOLT}, {"tune:", CHART}, {"party", PEOPLE}, {"mayor:name", MAYOR}, {"mayor:min", PERSON}, {"ev:rift:time", RIFT_TIME}, {"ev:brood", TARANTULA},
			{"ev:close", BELL}, {"ev:carnival", STAR}, {"ev:medal:", MEDALS}, {"ev:jacob", JACOB}, {"ev:near", PEOPLE}, {"ev:zone", PIN}, {"ev:tab", CALENDAR}, {"obj:", PIN}};
	/** By a word in a key that carries the line's own name. */
	private static final Object[][] WORDS = {{"hoppity", HOPPITY_EGG}, {"spooky", SPOOKY}, {"jerry", JERRY}, {"new year", NEW_YEAR}, {"fiesta", MINING_FIESTA}, {"fishing festival", FISHING_FESTIVAL}, {"zoo", TRAVELING_ZOO}, {"dark auction", DARK_AUCTION}, {"election", ELECTION}, {"organic", SPROUT}, {"fuel", DROP}, {"time", CLOCK}, {"timer", CLOCK}, {"remaining", CLOCK}, {"wind", BOLT}, {"dragon", END_DRAGON}, {"boss", SKULL}, {"damage", SWORD},
			{"kills", SWORD}, {"score", STAR}, {"token", COIN}, {"coins", COIN}, {"reward", TROPHY}, {"player", PEOPLE}, {"beacon", STAR}, {"pest", BUG}, {"event", CALENDAR}, {"wave", SKULL}, {"key", DOOR}};
}
