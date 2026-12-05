package dev.skyglass.inventory;

import dev.skyglass.board.BoardParser;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * What a menu's items say in their text, as numbers "in place" (5.2, phase 2 of {@code docs/PHASES-5X.md}):
 * <ul>
 * <li><b>Bestiary</b> - a family's tier on its icon (green when it is maxed, grey 0 before the first tier), the families you have
 * completed on an area's icon, the milestone on its icon; and in a family's tooltip how many kills are left to the next tier and to
 * the last one.</li>
 * <li><b>SkyBlock Leveling</b> - the level on each level's pane (green: reached, gold: the next one, purple: the next milestone).</li>
 * <li><b>Stats Tuning</b> - the points you have not spent, on the Stats Tuning item (in the Thaumaturgy menu too).</li>
 * <li><b>Sacks</b> - whether an item is full ({@link #full}; the frame is drawn by {@link SlotMarks}).</li>
 * </ul>
 * The readers take plain text and know nothing of Minecraft; the numbers are drawn by {@code gui/SlotText}, which keeps them per
 * item. Every wording is from a menu recorded on the server.
 */
public final class MenuNumbers {
	private MenuNumbers() {
	}

	public static final int GOLD = 0xFFFFD76B, GREEN = 0xFF6BE68A, DIM = 0xFF8E96A6, PURPLE = 0xFFB48EFF;

	/** A number for a slot, and its colour. */
	public record Label(String text, int color) {
	}

	// ------------------------------------------------------------------------------------------------ numbers

	private static final Pattern ROMAN_END = Pattern.compile(" ([IVXLC]+)$");
	/** "3/5", "304/1k", "25,000/25k" - what you have and what it takes, on a line of its own under a "Progress" line. */
	private static final Pattern FRACTION = Pattern.compile("(?:^|\\s)(\\d[\\d,.]*[kKmMbB]?)\\s*/\\s*(\\d[\\d,.]*[kKmMbB]?)$");

	/** "XIV" -> 14; 0 for anything that is no roman numeral up to C. */
	public static int roman(String s) {
		int total = 0;
		int prev = 0;
		for (int i = s.length() - 1; i >= 0; i--) {
			int v = switch (s.charAt(i)) {
				case 'I' -> 1;
				case 'V' -> 5;
				case 'X' -> 10;
				case 'L' -> 50;
				case 'C' -> 100;
				default -> 0;
			};
			if (v == 0) return 0;
			total += v < prev ? -v : v;
			prev = Math.max(prev, v);
		}
		return total;
	}

	/** {have, needed} of a "3/5" line, or null. */
	static long[] fraction(String line) {
		Matcher m = FRACTION.matcher(line.strip());
		if (!m.find()) return null;
		double have = BoardParser.number(m.group(1)), all = BoardParser.number(m.group(2));
		return Double.isNaN(have) || Double.isNaN(all) ? null : new long[] {Math.round(have), Math.round(all)};
	}

	/** The fraction on the first line with text after line {@code i} (Hypixel puts it under the line that names it). */
	private static long[] fractionAfter(List<String> lore, int i) {
		for (int k = i + 1; k < lore.size() && k <= i + 2; k++) {
			if (lore.get(k).isBlank()) continue;
			return fraction(lore.get(k));
		}
		return null;
	}

	// ------------------------------------------------------------------------------------------------ Bestiary

	private static final Pattern NEXT_TIER = Pattern.compile("^Progress to Tier ([IVXLC]+):");
	private static final Pattern CAP = Pattern.compile("^Capped at Tier ([IVXLC]+)");

	/**
	 * One mob family as the Bestiary shows it. {@code toNext} / {@code toMax}: kills left to the next tier and to the last one (-1:
	 * the menu does not say); {@code next} / {@code cap}: those tiers as the menu writes them ("XIII"), or "".
	 */
	public record Family(int tier, boolean maxed, long toNext, String next, long toMax, String cap) {
	}

	/** The family an item of a Bestiary menu stands for, or null when it is none (an area, a button, a family not found yet). */
	public static Family family(String name, List<String> lore) {
		boolean family = false, maxed = false;
		long toNext = -1, toMax = -1;
		String next = "", cap = "";
		for (int i = 0; i < lore.size(); i++) {
			String l = lore.get(i).strip();
			if (l.startsWith("Kills:")) family = true;
			Matcher m = NEXT_TIER.matcher(l);
			if (m.find()) {
				next = m.group(1);
				long[] f = fractionAfter(lore, i);
				if (f != null) toNext = Math.max(0, f[1] - f[0]);
			} else if (l.startsWith("Overall Progress:")) {
				maxed = l.contains("MAX");
				long[] f = fractionAfter(lore, i);
				if (f != null) toMax = Math.max(0, f[1] - f[0]);
			} else if ((m = CAP.matcher(l)).find()) cap = m.group(1);
		}
		if (!family) return null;
		Matcher r = ROMAN_END.matcher(name.strip());
		return new Family(r.find() ? roman(r.group(1)) : 0, maxed, maxed ? 0 : toNext, next, maxed ? 0 : toMax, cap);
	}

	/** {completed, all} families of an area ("Families Completed: 14.3%" over "2/14"), or null. */
	static long[] completed(List<String> lore) {
		for (int i = 0; i < lore.size(); i++) if (lore.get(i).strip().startsWith("Families Completed:")) return fractionAfter(lore, i);
		return null;
	}

	/** In a Bestiary menu: the number on an item. */
	public static Label bestiary(String name, List<String> lore) {
		Family f = family(name, lore);
		if (f != null) return new Label(String.valueOf(f.tier()), f.maxed() ? GREEN : f.tier() == 0 ? DIM : GOLD);
		long[] done = completed(lore);
		if (done != null) return new Label(String.valueOf(done[0]), done[1] > 0 && done[0] >= done[1] ? GREEN : done[0] == 0 ? DIM : GOLD);
		Matcher r = ROMAN_END.matcher(name.strip()); // "Bestiary Milestone CLVII"
		if (r.find()) {
			int v = roman(r.group(1));
			if (v > 0) return new Label(String.valueOf(v), GOLD);
		}
		return null;
	}

	/** The two lines a family's tooltip gets: {label, number} each; none for a maxed family or one the menu says nothing about. */
	public static List<String[]> kills(Family f) {
		List<String[]> out = new ArrayList<>();
		if (f == null || f.maxed()) return out;
		if (f.toNext() >= 0) out.add(new String[] {"Next tier" + (f.next().isEmpty() ? "" : " " + f.next()) + ": ", count(f.toNext())});
		// the same number twice says nothing new (the next tier is the last one)
		if (f.toMax() >= 0 && f.toMax() != f.toNext()) out.add(new String[] {"Last tier" + (f.cap().isEmpty() ? "" : " " + f.cap()) + ": ", count(f.toMax())});
		return out;
	}

	private static String count(long kills) {
		return String.format(Locale.ROOT, "%,d", kills) + (kills == 1 ? " kill" : " kills");
	}

	// ------------------------------------------------------------------------------------------------ SkyBlock Leveling

	private static final Pattern LEVEL = Pattern.compile("^Level (\\d{1,3})$");

	/** In the SkyBlock Leveling menu: the level on a level's item. */
	public static Label level(String name, List<String> lore) {
		Matcher m = LEVEL.matcher(name.strip());
		if (!m.find()) return null;
		int color = DIM;
		for (String raw : lore) {
			String l = raw.strip();
			if (l.equals("UNLOCKED")) color = GREEN;
			else if (l.startsWith("Progress to Level Up")) color = GOLD;
			else if (l.equals("Next Milestone Level")) color = PURPLE;
		}
		return new Label(m.group(1), color);
	}

	// ------------------------------------------------------------------------------------------------ Stats Tuning

	private static final Pattern UNASSIGNED = Pattern.compile("^Unassigned Points: ([\\d,]+)");

	/** On the Stats Tuning item: the tuning points you have not spent (none at 0). */
	public static Label unassigned(List<String> lore) {
		for (String raw : lore) {
			Matcher m = UNASSIGNED.matcher(raw.strip());
			if (!m.find()) continue;
			String n = m.group(1).replace(",", "");
			return n.equals("0") ? null : new Label(n, PURPLE);
		}
		return null;
	}

	// ------------------------------------------------------------------------------------------------ sacks

	private static final Pattern STORED = Pattern.compile("^Stored: ([\\d,.]+[kKmMbB]?)\\s*/\\s*([\\d,.]+[kKmMbB]?)");

	/**
	 * Whether a sack's item is full ("Stored: 20,160/20.2k"). Hypixel rounds the limit - "20.2k" is anything from 20,150 - so an item
	 * counts as full from the lowest number the limit can stand for: never a full item without its mark.
	 */
	public static boolean full(List<String> lore) {
		for (String raw : lore) {
			Matcher m = STORED.matcher(raw.strip());
			if (!m.find()) continue;
			double have = BoardParser.number(m.group(1)), limit = BoardParser.number(m.group(2));
			if (Double.isNaN(have) || Double.isNaN(limit) || limit <= 0) return false;
			return have >= limit - slack(m.group(2));
		}
		return false;
	}

	/** Half of the last digit a rounded number shows: 50 for "20.2k", 50,000 for "2.6M", 0 for "640". */
	static double slack(String shown) {
		String s = shown.replace(",", "");
		if (s.isEmpty()) return 0;
		double unit = switch (Character.toLowerCase(s.charAt(s.length() - 1))) {
			case 'k' -> 1_000;
			case 'm' -> 1_000_000;
			case 'b' -> 1_000_000_000;
			default -> 0;
		};
		if (unit == 0) return 0;
		int dot = s.indexOf('.');
		int decimals = dot < 0 ? 0 : s.length() - 2 - dot;
		return unit / Math.pow(10, decimals) / 2;
	}

	// ------------------------------------------------------------------------------------------------ the Bestiary tooltip

	private static final Map<ItemStack, List<Component>> LINES = new WeakHashMap<>();
	private static int lastScreen;
	private static boolean inBestiary;

	/** Asked once per screen: is this a Bestiary menu ("Bestiary", "Bestiary ➜ Dwarven Mines")? */
	private static boolean bestiaryMenu(Screen s) {
		if (s == null) return false;
		int id = System.identityHashCode(s);
		if (id != lastScreen) {
			lastScreen = id;
			inBestiary = s.getTitle().getString().strip().startsWith("Bestiary");
			LINES.clear();
		}
		return inBestiary;
	}

	private static List<Component> build(ItemStack stack) {
		List<String[]> rows = kills(family(dev.skyglass.util.Rx.noCodes(ItemUtil.name(stack)), ItemUtil.lore(stack)));
		if (rows.isEmpty()) return List.of();
		List<Component> out = new ArrayList<>();
		out.add(Component.empty());
		for (String[] r : rows) out.add(Component.literal(r[0]).withStyle(ChatFormatting.GRAY).append(Component.literal(r[1]).withStyle(ChatFormatting.WHITE)));
		return out;
	}

	public static void init() {
		ItemTooltipCallback.EVENT.register((stack, ctx, flag, lines) -> {
			try {
				if (!GlassConfig.get().bestiaryKills || !bestiaryMenu(Minecraft.getInstance().gui.screen())) return;
				List<Component> add = LINES.computeIfAbsent(stack, MenuNumbers::build);
				if (add.isEmpty()) return;
				lines.addAll(add);
				if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit("tip.inventory.MenuNumbers");
			} catch (RuntimeException e) {
				dev.skyglass.debug.DebugLog.error("inventory.MenuNumbers:tooltip", e);
				// an odd item never breaks its tooltip
			}
		});
	}
}
