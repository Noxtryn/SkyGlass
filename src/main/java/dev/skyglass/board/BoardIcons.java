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
			{"slayer", SKULL}, {"garden", WHEAT}, {"farming", WHEAT}, {"pests", BUG}, {"foraging", TREE}, {"whispers", TREE}, {"fishing", FISH}, {"combat", SWORD}, {"the end", EYE},
			{"spider", SPIDER}, {"crimson", VOLCANO}, {"kuudra", SKULL}, {"dungeon", SHIELD}, {"rift", PORTAL}, {"event", CALENDAR}, {"skill", CHART}, {"mayor", CROWN}, {"session", CLOCK},
			{"objective", PIN}, {"bestiary", PAW}, {"collection", BANK}, {"daily", CHECK}, {"party", PEOPLE}, {"account", PERSON}, {"essence", SPARKLE}, {"stats", CHART},
			// what only the tab list's widgets are called
			{"pickaxe", PICKAXE}, {"crystal", GEM}, {"trophy", FISH}, {"timer", CLOCK}, {"visitor", PERSON}, {"crop", WHEAT}, {"composter", SPROUT}, {"jacob", TROPHY}, {"agatha", TROPHY},
			{"tree", TREE}, {"salt", POTION}, {"trap", PAW}, {"reputation", SHIELD}, {"faction", SHIELD}, {"dragon", EYE}, {"shen", PORTAL}, {"starborn", STAR}, {"election", CROWN}, {"pet", PAW},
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
			{"stat:PURSE", COIN}, {"stat:PIGGY", COIN}, {"stat:BITS", BITS}, {"stat:MOTES", SPARKLE}, {"stat:COPPER", INGOT}, {"stat:NORTH_STARS", STAR}, {"stat:GEMS", GEM}, {"stat:SOWDUST", POWDER},
			{"stat:PELTS", PAW}, {"stat:WHISPERS", TREE}, {"stat:HOTF", HEART}, {"stat:TOKENS", COIN}, {"stat:HEAT", FLAME}, {"stat:COLD", SNOW}, {"stat:MITHRIL", POWDER}, {"stat:GEMSTONE", POWDER},
			{"stat:GLACITE", POWDER}, {"tab:bank", BANK}, {"soulflow", FLAME}, {"sbxp", UP}, {"bitsleft", BITS}, {"ess:", SPARKLE}, {"tab:ess:", SPARKLE},
			{"hotm:skymall", STAR}, {"hotm:", HEART}, {"hotf:", HEART}, {"wh:", TREE}, {"pick", PICKAXE}, {"pick:", PICKAXE}, {"forge:", ANVIL}, {"shaft", DOOR}, {"cold", SNOW}, {"heat", FLAME},
			{"worms", BUG}, {"mevent", BELL}, {"pity", DOOR}, {"pityblock", PICKAXE}, {"corpses", SKULL}, {"scrap", GEAR}, {"com:", CHECK},
			{"sl:bar", SWORD}, {"sl:left", SWORD}, {"sl:fight", SWORD}, {"sl:slain", CHECK}, {"sl:spawn", BELL}, {"sl:time", CLOCK}, {"sl:kt", CLOCK}, {"sl:avg", CLOCK}, {"sl:lvl", CHART},
			{"sl:next", UP}, {"sl:cost", COIN}, {"sl:unknown", INFO}, {"sl:", SKULL}, {"slayer:bar", SWORD}, {"slayer:", SKULL},
			{"g:lvl", SPROUT}, {"g:pests", BUG}, {"g:pplots", BUG}, {"g:plast", CLOCK}, {"g:spray", DROP}, {"g:jacob", TROPHY}, {"g:next", CLOCK}, {"g:vis", PERSON}, {"g:v:", PERSON}, {"g:ms", WHEAT},
			{"trevor", PAW}, {"trevor:", PAW}, {"f:tree", TREE}, {"f:pests", BUG}, {"fi:close", CLOCK}, {"fi:trophy", TROPHY}, {"fi:", FISH},
			{"e:", EYE}, {"sp:", SPIDER}, {"c:volcano", VOLCANO}, {"c:", SHIELD}, {"k:", SKULL}, {"d:time", CLOCK}, {"d:cleared", CHECK}, {"d:score", STAR}, {"d:mate:", PERSON}, {"r:motes", SPARKLE}, {"r:", PORTAL},
			{"sk:eta", CLOCK}, {"sk:", CHART}, {"se:time", CLOCK}, {"se:coins", COIN}, {"se:", CHECK},
			{"clock", CLOCK}, {"isl:name", HOME}, {"isl:players", PEOPLE}, {"isl:guests", PERSON}, {"tab:profile", PERSON}, {"tab:level", UP}, {"tab:pet", PAW}, {"tab:cookie", COOKIE},
			{"effects", POTION}, {"quiver", ARROW}, {"power", BOLT}, {"tune:", CHART}, {"party", PEOPLE}, {"mayor:name", CROWN}, {"mayor:min", PERSON}, {"ev:rift:time", CLOCK}, {"ev:brood", SPIDER},
			{"ev:close", BELL}, {"ev:carnival", STAR}, {"ev:medal:", TROPHY}, {"ev:jacob", WHEAT}, {"ev:near", PEOPLE}, {"ev:zone", PIN}, {"ev:tab", CALENDAR}, {"obj:", PIN}};
	/** By a word in a key that carries the line's own name. */
	private static final Object[][] WORDS = {{"organic", SPROUT}, {"fuel", DROP}, {"time", CLOCK}, {"timer", CLOCK}, {"remaining", CLOCK}, {"wind", BOLT}, {"dragon", EYE}, {"boss", SKULL}, {"damage", SWORD},
			{"kills", SWORD}, {"score", STAR}, {"token", COIN}, {"coins", COIN}, {"reward", TROPHY}, {"player", PEOPLE}, {"beacon", STAR}, {"pest", BUG}, {"event", CALENDAR}, {"wave", SKULL}, {"key", DOOR}};
}
