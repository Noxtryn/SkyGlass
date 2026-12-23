package dev.skyglass.events;

import java.util.Locale;
import java.util.function.Predicate;
import net.minecraft.world.phys.Vec3;

/**
 * Facts for Diana's ritual (3.2): the Sphinx's riddles with their answers (the community wiki's list) and the Hub's warps with where
 * they land (SkyHanni-REPO constants/Warps.json, MIT). The riddle part is pure text logic
 * (tested).
 */
public final class DianaFacts {
	private DianaFacts() {
	}

	/** A part of a riddle (lower case) and its answer. */
	private static final String[][] SPHINX = {
			{"purple dye", "Dark Auction"}, {"floors", "7"}, {"junker joel", "Junk"}, {"maddox", "Zombie"}, {"pests", "Vacuum"},
			{"fishing festival", "Shark"}, {"titanoboa", "Backwater Bayou"}, {"trevor", "Mushroom Desert"}, {"after mythic", "Divine"},
			{"not a pet", "Slime"}, {"not a gemstone", "Prismite"}, {"breaking power", "Ruby"}, {"rod parts", "Roddy"},
			{"gold essence", "Marigold"}, {"chocolate factory", "Hoppity"}};

	/** The answer to the Sphinx's riddle in a chat line, or null when the line is none of her questions. */
	public static String sphinxAnswer(String line) {
		if (line == null || line.length() < 8) return null;
		String l = line.toLowerCase(Locale.ROOT);
		if (l.indexOf('?') < 0 && !l.contains("sphinx")) return null; // a riddle is a question
		for (String[] q : SPHINX) if (l.contains(q[0])) return q[1];
		return null;
	}

	/** Whether one of the Sphinx's three options ("A) Dark Auction") is the right one. */
	public static boolean sphinxRight(String option) {
		if (option == null) return false;
		String o = option.strip();
		for (String[] q : SPHINX) if (q[1].equalsIgnoreCase(o)) return true;
		return false;
	}

	private static final String[] PREFIXES = {"Blessed ", "Stalwart ", "Venerable ", "Exalted ", "Empyrean "};

	/** A mob's name without the prefix its Griffin's rarity gives it ("Exalted Minos Champion" is a Minos Champion). */
	public static String plainMob(String name) {
		for (String p : PREFIXES) if (name.startsWith(p)) return name.substring(p.length());
		return name;
	}

	/**
	 * The big drops: item id, the mob that drops it, the drop's name, its chance in percent with the best Griffin (the wiki's table of
	 * 17.11.2026, before Magic Find).
	 */
	public static final String[][] BIG_DROPS = {
			{DianaRewards.CHIMERA, "Minos Inquisitor", "Chimera", "2.5"}, {"DAEDALUS_STICK", "Minotaur", "Daedalus Stick", "0.4"},
			{"MINOS_RELIC", "Minos Champion", "Minos Relic", "0.15"}, {"SHIMMERING_WOOL", "King Minos", "Shimmering Wool", "0.75"},
			{"CROWN_OF_GREED", "King Minos", "Crown of Greed", "2.5"}, {"MANTI_CORE", "Manticore", "Manti-core", "0.75"},
			{"FATEFUL_STINGER", "Manticore", "Fateful Stinger", "1.5"}, {"BRAIN_FOOD", "Sphinx", "Brain Food", "1"}};

	/** The drops of a mob that are counted since the last one: the big ones, and the Sphinx's Looting VII. */
	static java.util.List<String> dropsOf(String mob) {
		java.util.List<String> out = new java.util.ArrayList<>(2);
		for (String[] d : BIG_DROPS) if (d[1].equals(mob)) out.add(d[0]);
		if ("Sphinx".equals(mob)) out.add(DianaRewards.LOOTING);
		return out;
	}

	/** The mob such a drop comes from, or null for everything else. */
	static String mobOf(String drop) {
		for (String[] d : BIG_DROPS) if (d[0].equals(drop)) return d[1];
		return DianaRewards.LOOTING.equals(drop) ? "Sphinx" : null;
	}

	/** "1 Sphinx", "12 Sphinxes", "3 Kings". */
	static String many(long n, String mob) {
		String word = n == 1 ? mob : mob.equals("Sphinx") ? "Sphinxes" : mob.equals("King Minos") ? "Kings" : mob + "s";
		return dev.skyglass.util.Num.grouped(n) + " " + word;
	}

	/** The rare mobs' share of all mobs you dig out, in percent, before Tracking (each point of Tracking adds a hundredth of it). */
	public static final String[][] SPAWNS = {{"Minos Inquisitor", "1.3"}, {"Sphinx", "1.3"}, {"King Minos", "0.26"}, {"Manticore", "0.26"}};

	/** A chance in percent with Magic Find: each point of it adds a hundredth of the chance. Never above 100. */
	public static double withMagicFind(double percent, double magicFind) {
		return Math.min(100, percent * (1 + Math.max(0, magicFind) / 100.0));
	}

	/**
	 * /skyglass diana chances: with your Magic Find and Tracking, how often each rare mob comes and how many of its mob a big drop takes
	 * on average. One line each.
	 */
	public static java.util.List<String> chances(double magicFind, double tracking) {
		java.util.List<String> out = new java.util.ArrayList<>();
		out.add("With " + Math.round(magicFind) + " Magic Find and " + Math.round(tracking) + " Tracking (best Griffin; the wiki's numbers of 17.11.2026):");
		for (String[] s : SPAWNS) {
			double c = withMagicFind(Double.parseDouble(s[1]), tracking);
			out.add(s[0] + ": " + String.format(Locale.ROOT, "%.2f", c) + "% of your mobs - one in " + Math.round(100 / c));
		}
		for (String[] d : BIG_DROPS) {
			double c = withMagicFind(Double.parseDouble(d[3]), magicFind);
			out.add(d[2] + ": " + String.format(Locale.ROOT, "%.2f", c) + "% per " + d[1] + " - one in " + Math.round(100 / c));
		}
		return out;
	}

	/** /skyglass diana guide: where Magic Find and Tracking for the ritual come from (the game's numbers after the rework). */
	public static final String[] GUIDE = {
			"Tracking makes the four rare mobs come more often: each point adds 1% to their share.",
			"Tracking: Mayor Diana's perk Huntress' Intuition +10 · Golden Fleece +15 · Brain Food +5 · a Mythic Griffin +1 per burrow in the chain (up to +10).",
			"Magic Find on the ritual's mobs: a Legendary or Mythic Griffin at level 100 +10 (King of Kings) · Four-Eyed Fish +5.",
			"Chain length: Ancestral Spade 4 burrows, Archaic 6, Deific 8 - the Erudite reforge (Daedalus' Notes) adds 2.",
			"Loot share: within 30 blocks when it dies, at least 1% of the damage - then your own Magic Find counts."};

	/** A warp of the Hub and where it lands. */
	public record Warp(String name, String command, double x, double y, double z) {
		double distanceSquared(Vec3 to) {
			return to.distanceToSqr(x, y, z);
		}
	}

	static final Warp[] WARPS = {
			new Warp("Hub", "hub", 0.5, 77, -0.5), new Warp("Castle", "castle", -250, 130, 45),
			new Warp("Crypt", "crypt", -160.5, 62, -106.5), new Warp("Dark Auction", "da", 91.5, 75, 173.5),
			new Warp("Museum", "museum", 29, 72, 1), new Warp("Wizard", "wizard", 44.5, 119, 93.5),
			new Warp("Stonks", "stonks", -36.5, 70, -81.5), new Warp("Taylor", "taylor", 29.5, 73, -41.5)};

	/** The enabled warp whose landing point is closest to the target, or null if every warp is disabled. */
	static Warp nearestWarp(Vec3 to, Predicate<String> allowed) {
		Warp best = null;
		double bestDistance = Double.POSITIVE_INFINITY;
		for (Warp w : WARPS) {
			if (!allowed.test(w.command())) continue;
			double distance = w.distanceSquared(to);
			if (distance < bestDistance) {
				bestDistance = distance;
				best = w;
			}
		}
		return best;
	}
}
