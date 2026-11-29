package dev.skyglass.board;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the few things the board can only get from menus or chat: Maxwell's power and tuning, the magical power, the quiver.
 * Pure text in, values out (no Minecraft classes); the formats follow what Hypixel writes (colour codes already removed).
 */
public final class MenuData {
	private MenuData() {
	}

	record Item(String name, List<String> lore) {
	}

	record Tuning(String name, String icon, String value) {
	}

	private static final Pattern POWER_CHAT = Pattern.compile("You selected the (.+?)(?: power)? for your Accessory Bag!");
	private static final Pattern POWER_CHAT2 = Pattern.compile("Your selected power was set to (.+?)!");
	private static final Pattern SELECTED_POWER = Pattern.compile("^Selected Power: (.+)$");
	private static final Pattern MP_TOTAL = Pattern.compile("^Total: ([\\d.,]+) Accessory Power");
	private static final Pattern MP_LINE = Pattern.compile("^Accessory Power: ([\\d,]+)");
	private static final Pattern TUNING = Pattern.compile("^\\+([^ ]+)(.) (.+)$");
	private static final Pattern STATS_TUNING = Pattern.compile("^You have: .+ \\+ ([^ ]+) (.)$");
	private static final Pattern STAT_HAS = Pattern.compile("^Stat has: ([\\d,]+) points?");
	private static final Pattern TUNING_POINTS = Pattern.compile("^Tuning Points: ([\\d,]+)");
	private static final Pattern FREE_POINTS = Pattern.compile("^(?:Unassigned Points|Points left): ([\\d,]+)");
	private static final Pattern ACTIVE_ARROW = Pattern.compile("Active Arrow: (.+) \\(([\\d,]+)\\)");
	private static final Pattern ARROW_SELECT = Pattern.compile("You set your selected arrow type to (.+?)!");
	private static final Pattern ARROW_FILL = Pattern.compile("You filled your quiver with ([\\d,]+) extra arrows!");
	private static final Pattern ARROW_JAX = Pattern.compile("Jax forged (.+?) x([\\d,]+)");

	static String powerFromChat(String line) {
		Matcher m = POWER_CHAT.matcher(line);
		if (m.find()) return m.group(1).trim();
		m = POWER_CHAT2.matcher(line);
		return m.find() ? m.group(1).trim() : null;
	}

	/** "Selected Power: Sighted" in the lore of the Accessory Bag item ("Your Bags" menu). */
	static String selectedPower(List<String> lore) {
		for (String l : lore) {
			Matcher m = SELECTED_POWER.matcher(l.trim());
			if (m.find()) return m.group(1).trim();
		}
		return null;
	}

	/** The accessory (magical) power from either "Total: 419 Accessory Power" or "Accessory Power: 419"; -1 when absent. */
	static int magicalPower(List<String> lore) {
		for (String l : lore) {
			Matcher m = MP_TOTAL.matcher(l.trim());
			boolean found = m.find();
			if (!found) {
				m = MP_LINE.matcher(l.trim());
				found = m.find();
			}
			if (found) {
				double v = BoardParser.number(m.group(1));
				if (!Double.isNaN(v)) return (int) v;
			}
		}
		return -1;
	}

	/** The lines after "Your tuning:" as "+34❁ Strength" -> (Strength, ❁, 34). */
	static List<Tuning> tunings(List<String> lore) {
		List<Tuning> out = new ArrayList<>();
		boolean on = false;
		for (String raw : lore) {
			String l = raw.trim();
			if (l.startsWith("Your tuning")) {
				on = true;
				continue;
			}
			if (!on) continue;
			Matcher m = TUNING.matcher(l);
			if (m.matches()) out.add(new Tuning(m.group(3).trim(), m.group(2), m.group(1)));
			else if (l.isEmpty() && !out.isEmpty()) break;
		}
		return out;
	}

	/** One "You have: 1,347 + 6 ✎" line of a Stats Tuning page. */
	static String statsTuningAmount(String line) {
		Matcher m = STATS_TUNING.matcher(line.trim());
		return m.matches() ? m.group(1) : null;
	}

	/** The tuning points in all and the free ones on the Thaumaturgy page's Stats Tuning item (slot 51): {all, free}, -1 where absent. */
	static int[] thaumaturgyPoints(Map<Integer, Item> items) {
		Item tu = items.get(51);
		return tu == null ? new int[] {-1, -1} : tuningPoints(tu.lore());
	}

	/** The Thaumaturgy menu: power = the item that says "Power is selected!", slot 48 the accessory power, slot 51 the tunings. */
	static void thaumaturgy(Map<Integer, Item> items, String[] power, int[] magical, List<Tuning> tuningOut) {
		for (Item it : items.values()) {
			if (!it.lore().isEmpty() && it.lore().get(it.lore().size() - 1).trim().equals("Power is selected!")) power[0] = stripPowerName(it.name());
		}
		Item mp = items.get(48);
		if (mp != null) {
			int v = magicalPower(mp.lore());
			if (v >= 0) magical[0] = v;
		}
		Item tu = items.get(51);
		if (tu != null) {
			List<Tuning> t = tunings(tu.lore());
			if (!t.isEmpty()) {
				tuningOut.clear();
				tuningOut.addAll(t);
			}
		}
	}

	/** "Tuning Points: 14" and "Unassigned Points: 3" / "Points left: 3" in a lore: {all, free}, -1 where absent. */
	static int[] tuningPoints(List<String> lore) {
		int[] out = {-1, -1};
		for (String raw : lore) {
			String l = raw.trim();
			Matcher t = TUNING_POINTS.matcher(l);
			if (t.find()) out[0] = (int) BoardParser.number(t.group(1));
			Matcher f = FREE_POINTS.matcher(l);
			if (f.find()) out[1] = (int) BoardParser.number(f.group(1));
		}
		return out;
	}

	/**
	 * A Stats Tuning page: for each stat (its item's name without the icon: "❁ Strength" -> Strength) the points on it ("Stat has: 34
	 * points"); {@code totals} gets the points in all and the free ones where an item says them.
	 */
	static void statsTuning(Map<Integer, Item> items, Map<String, Integer> pointsOut, int[] totals) {
		for (Item it : items.values()) {
			String name = it.name().replaceAll("^[^A-Za-z]+", "").trim();
			Integer has = null;
			for (String raw : it.lore()) {
				Matcher m = STAT_HAS.matcher(raw.trim());
				if (m.find()) has = (int) BoardParser.number(m.group(1));
			}
			int[] tp = tuningPoints(it.lore());
			if (tp[0] >= 0) totals[0] = tp[0];
			if (tp[1] >= 0) totals[1] = tp[1];
			if (has != null && !name.isEmpty()) pointsOut.put(name, has);
		}
	}

	/**
	 * The tuning points on one stat of the Stats Tuning page, from its item (1.56.10: the number on the slot): "Stat has: 34 points" when
	 * the lore says so, else worked out from "You have: 1,347 + 34 ❁" (the bonus divided by what one point gives). -1 when it is no stat.
	 */
	public static int tuningPointsOf(String itemName, List<String> lore) {
		String stat = itemName.replaceAll("^[^A-Za-z]+", "").trim();
		double bonus = Double.NaN;
		for (String raw : lore) {
			String l = raw.trim();
			Matcher m = STAT_HAS.matcher(l);
			if (m.find()) return (int) BoardParser.number(m.group(1));
			String amount = statsTuningAmount(l);
			if (amount != null) bonus = BoardParser.number(amount);
		}
		double per = perPoint(stat);
		return Double.isNaN(bonus) || per <= 0 ? -1 : (int) Math.round(bonus / per);
	}

	/** What one tuning point gives a stat (Hypixel's Stats Tuning page), 0 when unknown - for points from "+34❁ Strength". */
	static double perPoint(String stat) {
		return switch (lower(stat)) {
			case "health" -> 5;
			case "defense", "strength", "crit damage" -> 1;
			case "speed", "walk speed" -> 1.5;
			case "crit chance" -> 0.2;
			case "attack speed", "bonus attack speed" -> 0.3;
			case "intelligence" -> 2;
			default -> 0;
		};
	}

	private static String stripPowerName(String n) {
		return n.replaceAll("\\s*Power$", "").trim();
	}

	record Arrow(String type, int amount) {
	}

	/** "Active Arrow: Flint Arrow (2880)" in the lore of the Quiver menu; null when not there. */
	static Arrow quiver(List<String> lore) {
		for (String l : lore) {
			Matcher m = ACTIVE_ARROW.matcher(l.trim());
			if (m.find()) return new Arrow(m.group(1).trim(), (int) BoardParser.number(m.group(2)));
		}
		return null;
	}

	static String arrowSelected(String line) {
		Matcher m = ARROW_SELECT.matcher(line);
		return m.find() ? m.group(1).trim() : null;
	}

	/** Arrows added by a chat line (filled up, Jax); 0 when the line is not one of those. */
	static int arrowsAdded(String line) {
		Matcher m = ARROW_FILL.matcher(line);
		if (m.find()) return (int) BoardParser.number(m.group(1));
		m = ARROW_JAX.matcher(line);
		return m.find() ? (int) BoardParser.number(m.group(2)) : 0;
	}

	static String tuningColorKey(String icon) {
		return switch (icon) {
			case "❁", "❤" -> "red";
			case "❈" -> "green";
			case "☠", "☣" -> "blue";
			case "⚔" -> "yellow";
			case "✎" -> "aqua";
			default -> "white";
		};
	}

	static String lower(String s) {
		return s == null ? "" : s.toLowerCase(Locale.ROOT);
	}
}
