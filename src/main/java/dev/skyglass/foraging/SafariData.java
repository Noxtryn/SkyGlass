package dev.skyglass.foraging;

import dev.skyglass.data.Rarity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What SkyGlass knows of the Critter Safari's 37 critters (from the Hypixel SkyBlock wiki, November 2026 - facts about the game): the
 * biome, the rarity, where you find one or what makes it come, and how likely a capsule catches it (with the try that catches it for sure).
 */
final class SafariData {
	private SafariData() {
	}

	enum Biome {
		CAVERN("Cavern"), FOREST("Forest"), HAUNTED("Haunted"), ICY("Icy");

		final String title;

		Biome(String title) {
			this.title = title;
		}
	}

	record Critter(String name, Biome biome, Rarity rarity, String hint) {
	}

	private static final Rarity C = Rarity.COMMON, U = Rarity.UNCOMMON, R = Rarity.RARE, E = Rarity.EPIC, L = Rarity.LEGENDARY;
	private static final Biome CA = Biome.CAVERN, FO = Biome.FOREST, HA = Biome.HAUNTED, IC = Biome.ICY;

	static final List<Critter> ALL = List.of(
			new Critter("Cavernfish", CA, C, "swims in the cave water"),
			new Critter("Flitter", CA, C, "flies around in the caves"),
			new Critter("Shyworm", CA, C, "tunnels through blocks"),
			new Critter("Driftling", CA, U, "floats with the wind on the surface"),
			new Critter("Chuckwalla", CA, R, "flees into small tunnels"),
			new Critter("Rockmite", CA, R, "break the mounds (1 in 4)"),
			new Critter("Scrappy", CA, R, "feed it 3 Wheat, Fish or Lily Pads"),
			new Critter("Snoozle", CA, R, "run into the breakable cave walls"),
			new Critter("Gemzie", CA, E, "the 3 gems on their pedestals"),
			new Critter("Foxtrot", FO, C, "runs on the forest floor"),
			new Critter("Bluebird", FO, U, "Birdfeeder: Yogi Berry"),
			new Critter("Honeybug", FO, U, "punch a full beehive"),
			new Critter("Treefrog", FO, U, "hops away when you come close"),
			new Critter("Woodchucker", FO, U, "on top of trees, throws wood"),
			new Critter("Fluffling", FO, R, "underground, sleeps upside down"),
			new Critter("Hideonfloor", FO, R, "looks like the floor"),
			new Critter("Parakeet", FO, R, "Birdfeeder: Wriggleworm"),
			new Critter("Macaw", FO, L, "Birdfeeder: Bag of Seeds"),
			new Critter("Areita", HA, U, "in the mansion's attic"),
			new Critter("Bloodbat", HA, U, "sleeps on ceilings"),
			new Critter("Duplico", HA, U, "a block that is out of place"),
			new Critter("Gazer", HA, U, "try to sleep in a bed"),
			new Critter("Litterbug", HA, U, "in the kitchen and the attic"),
			new Critter("Solsnatcher", HA, U, "high up in the sky"),
			new Critter("Gimmiegold", HA, R, "a Shining Coin into the basement water"),
			new Critter("Hideonwall", HA, R, "on walls behind paintings"),
			new Critter("Hideyho", HA, R, "plays hide and seek"),
			new Critter("Doomspiral", HA, L, "4 Soothing Incense in the ritual cave"),
			new Critter("Strongarm", IC, C, "on the hills"),
			new Critter("Tepid", IC, C, "in the icy lakes"),
			new Critter("Polaris", IC, U, "the big cave near the entrance"),
			new Critter("Shuddersquid", IC, U, "the ice pool behind the waterfall"),
			new Critter("Billygoat", IC, R, "on the high mountains"),
			new Critter("Mantis Shrimp", IC, R, "at the bottom of the icy lakes"),
			new Critter("Nozzlenose", IC, R, "deep in the icy lakes"),
			new Critter("Troodon", IC, R, "behind walls an Icebreaker breaks"),
			new Critter("Wumpa", IC, L, "after one of every other Icy critter"));

	private static final Map<String, Critter> BY_NAME = new HashMap<>();
	/** Every name, the longest first, as whole words: "Mantis Shrimp" is found as one. */
	private static final Pattern NAMES;

	static {
		List<String> names = new ArrayList<>();
		for (Critter c : ALL) {
			BY_NAME.put(c.name().toLowerCase(Locale.ROOT), c);
			names.add(Pattern.quote(c.name()));
		}
		names.sort(Comparator.comparingInt(String::length).reversed());
		NAMES = Pattern.compile("\\b(" + String.join("|", names) + ")\\b", Pattern.CASE_INSENSITIVE);
	}

	/** The critter a text names (a name tag, a chat line), or null. */
	static Critter in(String text) {
		if (text == null || text.isEmpty()) return null;
		Matcher m = NAMES.matcher(text);
		return m.find() ? BY_NAME.get(m.group(1).toLowerCase(Locale.ROOT)) : null;
	}

	static Critter byName(String name) {
		return name == null ? null : BY_NAME.get(name.toLowerCase(Locale.ROOT));
	}

	/** How likely a capsule catches a critter of this rarity, in percent (after the July 2026 buff). */
	static int chance(Rarity r) {
		return switch (r) {
			case COMMON -> 100;
			case UNCOMMON -> 75;
			case RARE -> 50;
			case EPIC -> 25;
			default -> 5;
		};
	}

	/** The try that catches it for sure (hard pity). */
	static int pity(Rarity r) {
		return switch (r) {
			case COMMON -> 1;
			case UNCOMMON -> 2;
			case RARE -> 3;
			case EPIC -> 5;
			default -> 20;
		};
	}

	static int count(Biome b) {
		int n = 0;
		for (Critter c : ALL) if (c.biome() == b) n++;
		return n;
	}

	/** "Common", "Legendary". */
	static String word(Rarity r) {
		String n = r.name().toLowerCase(Locale.ROOT).replace('_', ' ');
		return Character.toUpperCase(n.charAt(0)) + n.substring(1);
	}
}
