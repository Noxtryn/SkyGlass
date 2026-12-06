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
 * <li><b>Composter</b> (6.12.2026, phase 2) - Organic Matter and Fuel on their meters, red while the composter cannot start.</li>
 * <li><b>Garden</b> (6.12.2026, docs/PHASES-53.md phase 2) - a crop's tier in Crop Milestones and Crop Upgrades, the pests on a plot in
 * Configure Plots (the plot's red frame is drawn by {@link SlotMarks}).</li>
 * <li><b>Attributes</b> (6.12.2026, phase 4) - an attribute's level in the Attribute Menu, the shards you own in the Hunting Box (the
 * frames - off red, ready to syphon green - are drawn by {@link SlotMarks}).</li>
 * <li><b>SkyBlock XP guide and Tasks</b> (6.12.2026, docs/PHASES-53.md phase 1) - a task's percent on its icon, a green tick when it
 * is done ({@link #task}; an open task without a percent is framed by {@link SlotMarks}).</li>
 * </ul>
 * The readers take plain text and know nothing of Minecraft; the numbers are drawn by {@code gui/SlotText}, which keeps them per
 * item. Every wording is from a menu recorded on the server.
 */
public final class MenuNumbers {
	private MenuNumbers() {
	}

	public static final int GOLD = 0xFFFFD76B, GREEN = 0xFF6BE68A, DIM = 0xFF8E96A6, PURPLE = 0xFFB48EFF, RED = 0xFFFF5A4E;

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

	// ------------------------------------------------------------------------------------------------ the SkyBlock XP guide and its tasks

	/** "Total Worth: +1,200 XP" - only the tasks of the SkyBlock XP guide say it. */
	private static final Pattern WORTH = Pattern.compile("^Total Worth: \\+[\\d,]+ XP$");
	/** "Total Progress: 42.3%", "Progress to Level XII: 0%", "Progress to Complete Category: 9.4%", "Progress: 0%". */
	private static final Pattern PERCENT = Pattern.compile("^(?:Total )?Progress(?: to [^:]{1,40})?: (\\d{1,3}(?:\\.\\d+)?)%$");

	/**
	 * A task as its item shows it: {@code done} (a tick in its name, or 100%), {@code open} (a cross in its name and no percent: not
	 * done, and nothing says how far) and its {@code percent} (-1: the item shows none).
	 */
	public record Task(boolean done, boolean open, double percent) {
	}

	/**
	 * What an item of the SkyBlock XP guide or of a Tasks page is (recorded 6.12.2026: "(1/3) Guide ➜ Intermediate", "Intermediate ➜
	 * Dungeon Classes", "Tasks ➜ Miscellaneous", "Miscellaneous ➜ Community Shop"), or null for any other item. A task says what it is
	 * worth ("Total Worth: +240 XP", "This task is worth 0.8% of your Total") or that it is an "XP Task"; a category of tasks its
	 * "Progress to Complete Category". {@code stages}: a guide page, whose top row
	 * names the stages ("Starter" ... with their "Total Progress" and nothing else of a task).
	 */
	public static Task task(String name, List<String> lore, boolean stages) {
		boolean marked = false;
		double pct = -1;
		for (String raw : lore) {
			String l = raw.strip();
			if (!marked && (l.equals("XP Task") || l.startsWith("This task is worth ") || l.startsWith("Progress to Complete Category:")
					|| WORTH.matcher(l).matches())) marked = true;
			if (pct < 0) {
				Matcher m = PERCENT.matcher(l);
				if (m.matches()) pct = Double.parseDouble(m.group(1));
			}
		}
		if (!marked && !(stages && pct >= 0)) return null;
		String n = name.strip();
		boolean done = n.startsWith("✔") || pct >= 100;
		return new Task(done, !done && n.startsWith("✖") && pct < 0, pct);
	}

	/** A task's number: a green tick when it is done, else its percent - grey at 0, gold on the way; none without a percent. */
	public static Label taskLabel(Task t) {
		if (t == null) return null;
		if (t.done()) return new Label("✔", GREEN);
		if (t.percent() < 0) return null;
		int p = (int) Math.floor(t.percent());
		if (p == 0 && t.percent() > 0) p = 1; // 0.4% is on the way: gold, not grey
		return new Label(p + "%", p == 0 ? DIM : GOLD);
	}

	// ------------------------------------------------------------------------------------------------ the Composter

	/** "The composter must have 3,000 organic matter stored to start making compost." (over three lines; Fuel alike) */
	private static final Pattern STARTS = Pattern.compile("must have ([\\d,]+) (?:organic matter|fuel) stored", Pattern.CASE_INSENSITIVE);
	private static final Pattern COMPOST = Pattern.compile("^Compost Available: ([\\d,]+)$");

	/**
	 * In the Composter menu (recorded 6.12.2026, docs/PHASES-53.md phase 2): the Organic Matter on the Crop Meter and the Fuel on the
	 * Fuel Meter ("479.8/790k" -> 480) - red while it is less than the composter needs to start (its own text says how much: 3,000
	 * and 1,500) - and on Collect Compost the compost you can take (green from 1).
	 */
	public static Label composter(String name, List<String> lore) {
		String n = name.strip();
		if (n.equals("Collect Compost")) {
			for (String raw : lore) {
				Matcher m = COMPOST.matcher(raw.strip());
				if (!m.matches()) continue;
				long c = Long.parseLong(m.group(1).replace(",", ""));
				return new Label(dev.skyglass.board.Rates.compact(c), c > 0 ? GREEN : DIM);
			}
			return null;
		}
		if (!n.equals("Crop Meter") && !n.equals("Fuel Meter")) return null;
		long[] f = null;
		for (String raw : lore) {
			if (raw.isBlank()) continue;
			f = fraction(raw);
			break;
		}
		if (f == null) return null;
		Matcher m = STARTS.matcher(String.join(" ", lore).replaceAll("\\s+", " "));
		long starts = m.find() ? Long.parseLong(m.group(1).replace(",", "")) : 0;
		return new Label(dev.skyglass.board.Rates.compact(f[0]), f[0] < starts ? RED : GOLD);
	}

	/** The five upgrades of Composter Upgrades, with their level in Roman numerals (the SkyHanni-REPO's "composter.upgrade.name", MIT). */
	private static final Pattern UPGRADE = Pattern.compile("^(?:Composter Speed|Multi Drop|Fuel Cap|Organic Matter Cap|Cost Reduction)(?: ([IVXLC]+))?$");

	/** In Composter Upgrades: an upgrade's level - grey 0 before the first; null for any other item. */
	public static Label composterUpgrade(String name) {
		Matcher m = UPGRADE.matcher(name.strip());
		if (!m.matches()) return null;
		int level = m.group(1) == null ? 0 : roman(m.group(1));
		return new Label(String.valueOf(level), level == 0 ? DIM : GOLD);
	}

	// ------------------------------------------------------------------------------------------------ the Garden: crops and plots

	/** "Current Tier: 9/9" - a crop's tier in Crop Upgrades. */
	private static final Pattern CURRENT_TIER = Pattern.compile("^Current Tier: (\\d{1,3})/(\\d{1,3})$");
	/** "This plot has 4 Pests!" - Hypixel puts the pest's sign (a letter of its own font) before "This" and before "Pests". */
	private static final Pattern PLOT_PESTS = Pattern.compile("This plot has (\\d{1,3})\\D{0,4}Pests?!");

	/**
	 * In Crop Milestones (recorded 6.12.2026, docs/PHASES-53.md phase 2): a crop's tier from its name ("Wheat XLVI" -> 46) - green
	 * when its text says "Max tier reached!", else gold. Only for a crop ("Harvest Wheat on your Garden to ..."); null for anything else.
	 */
	public static Label cropMilestone(String name, List<String> lore) {
		Matcher r = ROMAN_END.matcher(name.strip());
		if (!r.find()) return null;
		int tier = roman(r.group(1));
		if (tier <= 0) return null;
		boolean crop = false, max = false;
		for (String raw : lore) {
			String l = raw.strip();
			if (l.startsWith("Harvest ")) crop = true;
			else if (l.equals("Max tier reached!")) max = true;
		}
		return crop ? new Label(String.valueOf(tier), max ? GREEN : GOLD) : null;
	}

	/** In Crop Upgrades (recorded 6.12.2026): a crop's tier ("Current Tier: 9/9") - green at the last, grey at 0, else gold. */
	public static Label cropUpgrade(List<String> lore) {
		for (String raw : lore) {
			Matcher m = CURRENT_TIER.matcher(raw.strip());
			if (!m.matches()) continue;
			int tier = Integer.parseInt(m.group(1)), last = Integer.parseInt(m.group(2));
			return new Label(m.group(1), tier >= last ? GREEN : tier == 0 ? DIM : GOLD);
		}
		return null;
	}

	/** In Configure Plots (recorded 6.12.2026): the pests on a plot ("This plot has 4 Pests!"), 0 when its text names none. */
	public static int plotPests(List<String> lore) {
		for (String raw : lore) {
			Matcher m = PLOT_PESTS.matcher(raw);
			if (m.find()) return Integer.parseInt(m.group(1));
		}
		return 0;
	}

	/** A plot's number in Configure Plots: its pests in red; none on a plot without pests. */
	public static Label plot(List<String> lore) {
		int n = plotPests(lore);
		return n > 0 ? new Label(String.valueOf(n), RED) : null;
	}

	// ------------------------------------------------------------------------------------------------ attributes and shards

	/** "Attribute Level: 9", "Attribute Level: 10 (MAX!)" - an attribute in the Attribute Menu (recorded 6.12.2026). */
	private static final Pattern ATTRIBUTE_LEVEL = Pattern.compile("^Attribute Level: (\\d{1,2})( \\(MAX!\\))?");
	/** "Enabled: Yes" - an attribute you can switch off. Only "Yes" was recorded: any other word counts as off. */
	private static final Pattern ENABLED = Pattern.compile("^Enabled: (\\S+)");
	/** In the Hunting Box: "Owned: 32 Shards"; "Syphon 4 shards to level up!" / "Syphon 1 more to level up!" / "... to unlock!". */
	private static final Pattern OWNED = Pattern.compile("^Owned: ([\\d,]+) Shards?");
	private static final Pattern SYPHON = Pattern.compile("^Syphon (\\d+) (?:more|shards?) to (?:level up|unlock)!");

	/**
	 * In the Attribute Menu (docs/PHASES-53.md phase 4): an attribute's level from "Attribute Level: 9" - green at 10 ("(MAX!)"), else
	 * gold; null for one not unlocked yet ("Syphon 1 shard to unlock!") and for anything else.
	 */
	public static Label attribute(List<String> lore) {
		for (String raw : lore) {
			Matcher m = ATTRIBUTE_LEVEL.matcher(raw.strip());
			if (!m.find()) continue;
			int level = Integer.parseInt(m.group(1));
			return new Label(String.valueOf(level), m.group(2) != null || level >= 10 ? GREEN : GOLD);
		}
		return null;
	}

	/** Whether an attribute is switched off: its "Enabled:" line says anything but "Yes"; false without such a line. */
	public static boolean attributeOff(List<String> lore) {
		for (String raw : lore) {
			Matcher m = ENABLED.matcher(raw.strip());
			if (m.find()) return !m.group(1).equalsIgnoreCase("Yes");
		}
		return false;
	}

	/** A shard of the Hunting Box: {owned, shards to the next level (or to unlock)}; owned -1 for no shard, the second -1 when not named. */
	static int[] shard(List<String> lore) {
		int owned = -1, next = -1;
		for (String raw : lore) {
			String l = raw.strip();
			Matcher m;
			if ((m = OWNED.matcher(l)).find()) owned = Integer.parseInt(m.group(1).replace(",", ""));
			else if ((m = SYPHON.matcher(l)).find()) next = Integer.parseInt(m.group(1));
		}
		return new int[] {owned, next};
	}

	/** A shard you own enough of to give its attribute the next level (or to unlock it) right now. */
	public static boolean syphonReady(List<String> lore) {
		int[] s = shard(lore);
		return s[0] > 0 && s[1] > 0 && s[0] >= s[1];
	}

	/**
	 * In the Hunting Box: how many of a shard you own - grey when there is nothing to syphon it into ("Attribute Maxed!", "This Shard
	 * cannot be Syphoned!", both recorded 6.12.2026), else gold; null for anything that is no shard.
	 */
	public static Label shardOwned(List<String> lore) {
		int[] s = shard(lore);
		if (s[0] < 0) return null;
		boolean done = false;
		for (String raw : lore) {
			String l = raw.strip();
			if (l.equals("Attribute Maxed!") || l.startsWith("This Shard cannot be Syphoned")) done = true;
		}
		return new Label(dev.skyglass.board.Rates.compact(s[0]), done ? DIM : GOLD);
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
