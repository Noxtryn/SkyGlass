package dev.skyglass.coach;

import dev.skyglass.board.BoardParser;
import dev.skyglass.inventory.MenuNumbers;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The numbers the coach reads in menus nobody else in SkyGlass reads: the SkyBlock Menu (level, collections, skill average), Crafted Minions
 * (minions, slots and the SkyBlock XP of their tiers), the Slayer menu (a boss you never fought), the Bestiary's milestone and the Boss
 * Collections (which floors you finished). Text in, numbers out - the lines are those the menus showed in recordings; a menu that writes
 * something else gives nothing.
 */
public final class CoachMenus {
	private CoachMenus() {
	}

	private static final Pattern LEVEL = Pattern.compile("^Your SkyBlock Level: \\[(\\d+)]$");
	private static final Pattern NEXT_XP = Pattern.compile("^(\\d+)/100 XP$");
	private static final Pattern FRACTION = Pattern.compile("^([\\d,]+)/([\\d,]+)$");
	private static final Pattern AVERAGE = Pattern.compile("^([\\d.]+) Skill Avg\\.");
	private static final Pattern CRAFTED = Pattern.compile("^Crafted minions: ([\\d,]+)/([\\d,]+)$", Pattern.CASE_INSENSITIVE);
	private static final Pattern LIMIT = Pattern.compile("^Minion limit: (\\d+)/(\\d+)$", Pattern.CASE_INSENSITIVE);
	private static final Pattern MORE = Pattern.compile("^Craft (\\d+) more unique minions? to unlock$", Pattern.CASE_INSENSITIVE);
	private static final Pattern SLAYER = Pattern.compile("^(Zombie|Spider|Wolf|Enderman|Blaze|Vampire) Slayer: LVL (\\d+)$");
	private static final Pattern PAGE = Pattern.compile("^\\((\\d+)/(\\d+)\\) crafted minions$");
	private static final Pattern TIER = Pattern.compile("^(✔ )?.{0,3}Tier ([IVX]+)$");
	private static final Pattern MILESTONE = Pattern.compile("^Bestiary Milestone ([IVXLCDM]+)$");
	/** The SkyBlock XP each unique minion tier gives, tier I first. */
	private static final int[] MINION_XP = {1, 1, 1, 1, 1, 1, 2, 3, 4, 6, 12, 24};
	/** The boss of each floor as the Boss Collections name it, and the Catacombs level its floor asks for. */
	private static final Map<String, Integer> FLOORS = Map.of("Bonzo", 1, "Scarf", 3, "The Professor", 5, "Thorn", 9, "Livid", 14, "Sadan", 19, "Necron", 24);
	/** The bosses of the Slayer menu, by the first word of their name. */
	private static final Map<String, String> BOSSES = Map.of("Revenant", "zombie", "Tarantula", "spider", "Sven", "wolf", "Voidgloom", "enderman",
			"Inferno", "blaze", "Riftstalker", "vampire");

	/** A menu's title without colours, lower case: whether there is something to read in it. */
	public static boolean wanted(String title) {
		return title.equals("skyblock menu") || title.endsWith("crafted minions") || title.equals("slayer") || title.equals("bestiary")
				|| title.equals("boss collections");
	}

	/** What the menu says, by the coach's keys; {@code names} and {@code lore} of the same items, without colours. */
	static Map<String, Double> read(String title, List<String> names, List<List<String>> lore) {
		Map<String, Double> out = new HashMap<>();
		boolean slayer = title.equals("slayer");
		for (int i = 0; i < names.size(); i++) {
			String name = names.get(i).strip();
			List<String> lines = new ArrayList<>();
			for (String l : lore.get(i)) lines.add(l.strip());
			if (slayer) slayer(name, lines, out);
			else if (title.equals("skyblock menu")) menu(name, lines, out);
			else if (title.equals("boss collections")) floor(name, lines, out);
			else if (title.equals("bestiary")) bestiary(name, lines, out);
			else minions(title, name, lines, out);
		}
		return out;
	}

	private static void menu(String name, List<String> lines, Map<String, Double> out) {
		for (int i = 0; i < lines.size(); i++) {
			String l = lines.get(i);
			Matcher m = LEVEL.matcher(l);
			if (m.matches()) {
				double level = Integer.parseInt(m.group(1));
				for (int k = i + 1; k < lines.size(); k++) {
					Matcher x = NEXT_XP.matcher(lines.get(k));
					if (x.matches()) {
						level += Integer.parseInt(x.group(1)) / 100.0;
						break;
					}
				}
				out.put("level", level);
				return;
			}
			m = AVERAGE.matcher(l);
			if (m.find()) out.put("skillavg", Double.parseDouble(m.group(1)));
			if (l.startsWith("Collections Unlocked:") && i + 1 < lines.size()) {
				m = FRACTION.matcher(lines.get(i + 1));
				if (m.matches()) out.put("collections", whole(m.group(1)));
			}
		}
	}

	/** The head of the menu, and every minion with its tiers ("✔ Tier IV"): the page's SkyBlock XP is kept by its page. */
	private static void minions(String title, String name, List<String> lines, Map<String, Double> out) {
		int xp = 0;
		for (String l : lines) {
			Matcher m = TIER.matcher(l);
			if (m.matches()) {
				int tier = MenuNumbers.roman(m.group(2));
				if (m.group(1) != null && tier >= 1 && tier <= MINION_XP.length) xp += MINION_XP[tier - 1];
				continue;
			}
			m = CRAFTED.matcher(l);
			if (m.matches()) {
				out.put("minions", whole(m.group(1)));
				out.put("minions.all", whole(m.group(2)));
			}
			m = LIMIT.matcher(l);
			if (m.matches()) out.put("minionslots", whole(m.group(1)));
			m = MORE.matcher(l);
			if (m.matches()) out.put("minions.more", whole(m.group(1)));
		}
		Matcher page = PAGE.matcher(title);
		if (!page.matches() || !name.endsWith(" Minion")) return;
		out.merge("minions.xp." + page.group(1), (double) xp, Double::sum);
		out.put("minions.pages", whole(page.group(2)));
	}

	/** "Livid" with "15/50" on the way to its next tier: how often you beat the boss ("floor.livid"), which says its floor was open to you. */
	private static void floor(String name, List<String> lines, Map<String, Double> out) {
		for (Map.Entry<String, Integer> f : FLOORS.entrySet()) {
			if (!name.equals(f.getKey()) && !name.startsWith(f.getKey() + " ")) continue;
			boolean done = name.length() > f.getKey().length(); // "Bonzo I": a tier of its collection is reached
			for (int i = 0; i + 1 < lines.size() && !done; i++) {
				if (!lines.get(i).startsWith("Progress to ")) continue;
				Matcher m = FRACTION.matcher(lines.get(i + 1));
				done = m.matches() && whole(m.group(1)) > 0;
			}
			if (done) out.merge("cata.least", (double) f.getValue(), Math::max);
			return;
		}
	}

	/** A boss with "Zombie Slayer: LVL 6"; one without that line was never beaten: 0. */
	private static void slayer(String name, List<String> lines, Map<String, Double> out) {
		for (String l : lines) {
			Matcher m = SLAYER.matcher(l);
			if (m.matches()) {
				out.put("slayer." + m.group(1).toLowerCase(Locale.ROOT), whole(m.group(2)));
				return;
			}
		}
		if (lines.isEmpty()) return; // not there yet
		int c = name.replaceFirst("^[^A-Za-z]+", "").indexOf(' ');
		String first = c < 0 ? name : name.replaceFirst("^[^A-Za-z]+", "").substring(0, c);
		String key = BOSSES.get(first);
		if (key != null) out.putIfAbsent("slayer." + key, 0.0);
	}

	/** "Bestiary Milestone CXXII" with "Progress to Milestone CXXIII: 40%" over "4/10": yours, and the family tiers missing for the next. */
	private static void bestiary(String name, List<String> lines, Map<String, Double> out) {
		Matcher m = MILESTONE.matcher(name);
		if (!m.matches()) return;
		int n = MenuNumbers.roman(m.group(1));
		if (n <= 0) return;
		out.put("bestiary", (double) n);
		for (int i = 0; i + 1 < lines.size(); i++) {
			if (!lines.get(i).startsWith("Progress to Milestone")) continue;
			Matcher f = FRACTION.matcher(lines.get(i + 1));
			if (f.matches()) out.put("bestiary.more", Math.max(0, whole(f.group(2)) - whole(f.group(1))));
			return;
		}
	}

	private static double whole(String s) {
		return BoardParser.number(s);
	}
}
