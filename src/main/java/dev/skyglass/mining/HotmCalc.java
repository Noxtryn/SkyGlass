package dev.skyglass.mining;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.TabInfo;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.util.Rx;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.IntToLongFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The Heart of the Mountain calculator (1.56.3; since 1.56.7 in the tooltips only - no card beside the menu): in the HotM menu every
 * perk's tooltip says what the next 10 levels cost, what is left to its maximum, what it took so far and how many levels your powder
 * buys; the item that shows your powder also says what all the perks you have seen still need to be maxed. The costs are the
 * NotEnoughUpdates-REPO's formulas (MIT, {@code hotm_costs.json}, worked out by {@code tools/neu_hotm.py}).
 * <p>
 * 1.59.36 (asked for: "the same as the Heart of the Mountain"): the Heart of the Forest gets the same lines in Forest and Desert Whispers,
 * the same green level numbers and the same total. Its prices are facts of the game from the wiki's formulas ({@link #FOREST}); where two
 * sources disagree both are kept. A perk's price is used only once it gave exactly the cost the menu itself shows for its next level -
 * otherwise the perk gets no lines (never a wrong number).
 */
public final class HotmCalc {
	private HotmCalc() {
	}

	/** What a Heart of the Forest perk's level {@code n} costs (the step from n - 1 to n). */
	private static IntToLongFunction pow(int add, double exp) {
		return n -> (long) Math.floor(Math.pow(n + add, exp));
	}

	/**
	 * A Heart of the Forest perk: its maximum level, its whispers ("F" Forest, "D" Desert; one letter per level from 2 on where they change)
	 * and the prices it may have - the one that matches the menu's own cost is used.
	 */
	private record Forest(int max, String kinds, IntToLongFunction... prices) {
		char kind(int n) {
			return kinds.length() == 1 ? kinds.charAt(0) : kinds.charAt(Math.min(kinds.length() - 1, Math.max(0, n - 2)));
		}
	}

	/**
	 * The Heart of the Forest's perks with levels (wiki "Heart of the Forest", read 29.11.2026: LevelCost = ⌊(NextLevel + 1)^x⌋ and its
	 * tables). Two prices where the sources differ: Luck of the Forest's formula says 3.07, its table 3.1; Forest Fisher's 3.07 on the wiki,
	 * 3.7 in the NEU-REPO. Center of the Forest's fixed prices are the NEU-REPO's (MIT, see hotm_costs.LICENSE.txt). Keys as {@link #norm}.
	 */
	private static final Map<String, Forest> FOREST = Map.ofEntries(
			Map.entry("sweep", new Forest(50, "F", pow(1, 3))),
			Map.entry("luck of the forest", new Forest(40, "F", pow(1, 3.07), pow(1, 3.1))),
			Map.entry("foraging fortune", new Forest(50, "F", pow(1, 3.05))),
			Map.entry("collector", new Forest(50, "F", pow(1, 2.9))),
			Map.entry("deep waters", new Forest(50, "F", pow(1, 2.9))),
			Map.entry("hunters luck", new Forest(50, "F", pow(1, 3.2))),
			Map.entry("galateas might", new Forest(50, "F", pow(1, 3.2))),
			Map.entry("iron lungs", new Forest(50, "D", pow(1, 2.9))),
			Map.entry("250 gifts", new Forest(40, "D", pow(1, 3.07))),
			Map.entry("daily wishes", new Forest(100, "D", n -> 200 + 18L * n)),
			Map.entry("forest fisher", new Forest(40, "D", pow(1, 3.07), pow(1, 3.7))),
			Map.entry("strength boost", new Forest(50, "D", pow(1, 3.1))),
			Map.entry("starlyn supreme", new Forest(100, "D", pow(1, 2.6))),
			Map.entry("speed boost", new Forest(50, "D", pow(1, 3.1))),
			Map.entry("efficient forager", new Forest(100, "D", pow(1, 2.6))),
			Map.entry("half empty", new Forest(25, "D", pow(1, 4.1))),
			Map.entry("ricochet", new Forest(10, "D", pow(1, 5.5))),
			Map.entry("half full", new Forest(25, "D", pow(1, 4.1))),
			Map.entry("forest speed", new Forest(50, "D", pow(1, 3.4))),
			Map.entry("essence fortune", new Forest(50, "D", pow(1, 3.2))),
			Map.entry("timber", new Forest(10, "D", pow(7, 5))),
			Map.entry("two for one", new Forest(100, "D", pow(1, 2.45))),
			Map.entry("forest strength", new Forest(50, "D", pow(1, 3.4))),
			Map.entry("center of the forest", new Forest(5, "FFDD", n -> n >= 2 && n <= 5 ? new long[] {50_000, 100_000, 200_000, 300_000}[n - 2] : 0)));

	/** Heart of the Forest perks whose price matched the menu (built as a {@link Perk} then), and their levels as last seen. */
	private static final Map<String, Perk> FOREST_SEEN = new HashMap<>();
	private static final Map<String, Integer> FOREST_LEVELS = new HashMap<>();
	private static final Pattern WHISPERS = Pattern.compile("^(Forest|Desert) Whispers: ?([\\d,]+)");
	/** A perk's own price in the menu: "Cost: 1,234 Forest Whispers", or "Cost" with the amount on the line under it. */
	private static final Pattern COST_HERE = Pattern.compile("^Cost:? ?([\\d,]+) (Forest|Desert) Whispers");
	private static final Pattern COST_NEXT = Pattern.compile("^([\\d,]+) (Forest|Desert) Whispers$");

	/** "Hunter's Luck" → "hunters luck", "Two-for-one" → "two for one": the names as the menu and the sources write them. */
	static String norm(String name) {
		StringBuilder b = new StringBuilder(name.length());
		boolean space = false;
		for (char c : name.toLowerCase(Locale.ROOT).toCharArray()) {
			if (c == '-' || c == ' ') space = b.length() > 0;
			else if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) {
				if (space) b.append(' ');
				space = false;
				b.append(c);
			}
		}
		return b.toString();
	}

	/** A perk: its maximum level and, for each level from 1 on, what the next one costs and in which powder. */
	record Perk(int max, long[] cost, char[] powder) {
	}

	private static Map<String, Perk> perks;
	private static final Pattern LEVEL = Pattern.compile("^Level (\\d+)(?:/(\\d+))?");
	private static final Pattern POWDER = Pattern.compile("^(Mithril|Gemstone|Glacite) Powder: ?([\\d,]+)");
	/** The perks' levels as last seen in the menu (the tree is longer than one page: scroll it once to see all). */
	private static final Map<String, Integer> LEVELS = new HashMap<>();
	private static final Map<Character, Long> HAVE = new HashMap<>();
	/** The lines for each item of the open menu, worked out once per menu state (a tooltip is asked for every frame). */
	private static final Map<ItemStack, List<Component>> LINES = new WeakHashMap<>();
	private static int lastScreen, lastState = Integer.MIN_VALUE;
	private static boolean lastIsHotm, lastIsForest;

	/** The perk of this item in the open tree (the Heart of the Forest's only once its price matched the menu), or null. */
	private static Perk perkOf(ItemStack stack) {
		String name = Rx.noCodes(ItemUtil.name(stack)).strip();
		return lastIsForest ? FOREST_SEEN.get(norm(name)) : perks.get(name.toLowerCase(Locale.ROOT));
	}

	private static void load() {
		if (perks != null) return;
		perks = new HashMap<>();
		try (InputStream in = HotmCalc.class.getResourceAsStream("/assets/skyglass/data/hotm_costs.json")) {
			if (in == null) return;
			JsonObject all = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			// the Heart of the Forest's prices are FOREST (1.59.36) - the file's two "hotf" perks are in there too
			for (String tree : new String[] {"hotm"}) {
				for (Map.Entry<String, JsonElement> e : all.getAsJsonObject(tree).entrySet()) {
					JsonObject p = e.getValue().getAsJsonObject();
					var steps = p.getAsJsonArray("steps");
					long[] cost = new long[steps.size()];
					char[] powder = new char[steps.size()];
					for (int i = 0; i < cost.length; i++) {
						cost[i] = steps.get(i).getAsJsonArray().get(0).getAsLong();
						powder[i] = steps.get(i).getAsJsonArray().get(1).getAsString().charAt(0);
					}
					perks.put(e.getKey().toLowerCase(Locale.ROOT), new Perk(p.get("max").getAsInt(), cost, powder));
				}
			}
		} catch (Exception ex) {
			SkyGlass.LOGGER.warn("HotM costs could not be read: {}", ex.toString());
		}
	}

	public static void init() {
		ItemTooltipCallback.EVENT.register((stack, ctx, flag, lines) -> {
			try {
				if (!GlassConfig.get().hotmCalc) return;
				if (!sync(Minecraft.getInstance().gui.screen())) return;
				List<Component> add = LINES.computeIfAbsent(stack, HotmCalc::build);
				if (!add.isEmpty()) lines.addAll(add);
				if (!add.isEmpty() && dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit("tip.mining.HotmCalc");
			} catch (RuntimeException dbgEx) {
				dev.skyglass.debug.DebugLog.error("mining.HotmCalc:91", dbgEx);
				// an odd item never breaks its tooltip
			}
		});
	}

	/**
	 * Whether {@code s} is the Heart of the Mountain (or of the Forest) - the tree read again whenever the menu changed (a level bought,
	 * scrolled). One place for the tooltips and, since 1.57.1, the level numbers on the perks ({@link #affordable}).
	 */
	private static boolean sync(Screen s) {
		if (!(s instanceof ContainerScreen cs)) return false;
		int id = System.identityHashCode(s);
		if (id != lastScreen) { // another menu: is it the Heart of the Mountain (or of the Forest)?
			lastScreen = id;
			lastState = Integer.MIN_VALUE;
			String t = s.getTitle().getString().toLowerCase(Locale.ROOT);
			lastIsForest = t.contains("heart of the forest");
			lastIsHotm = t.contains("heart of the mountain") || lastIsForest;
		}
		if (!lastIsHotm) return false;
		int st = cs.getMenu().getStateId();
		if (st != lastState) { // the menu changed: read the tree again
			lastState = st;
			read(cs);
			LINES.clear();
		}
		return true;
	}

	/** (1.57.1) Goes up whenever the powder read from the menu or the tab list changes: the perks' level numbers are coloured again. */
	private static int powderVersion;

	public static int powderVersion() {
		return powderVersion;
	}

	/**
	 * (1.57.1) Whether the powder you have pays for this perk's next level - its level number in the menu turns green then. False for a
	 * perk SkyGlass has no costs of, a maxed one, one not unlocked yet (that takes a token) and while the powder is not known (the
	 * menu's powder item or the tab list's Powders widget). Only with the calculator on.
	 */
	public static boolean affordable(Screen screen, ItemStack stack, int level) {
		try {
			if (!GlassConfig.get().hotmCalc || level < 1 || !sync(screen)) return false;
			load();
			Perk p = perkOf(stack);
			if (p == null || level >= p.max() || level > p.cost().length) return false;
			Long have = HAVE.get(p.powder()[level - 1]);
			return have != null && have >= p.cost()[level - 1];
		} catch (RuntimeException e) {
			dev.skyglass.debug.DebugLog.error("mining.HotmCalc:140", e);
			return false; // asked while a slot is drawn: an odd menu never breaks the frame
		}
	}

	// ------------------------------------------------------------------------------------------------ reading the tree

	private static int level(ItemStack st) {
		for (String l : ItemUtil.lore(st)) {
			Matcher m = LEVEL.matcher(l.strip());
			if (m.find()) return Integer.parseInt(m.group(1));
		}
		return 0; // not unlocked yet
	}

	private static void read(ContainerScreen cs) {
		load();
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		Map<Character, Long> before = new HashMap<>(HAVE);
		try {
			readTree(cs, mc);
		} finally {
			if (!HAVE.equals(before)) powderVersion++; // the level numbers that say "your powder pays the next one" are coloured again
		}
	}

	private static void readTree(ContainerScreen cs, Minecraft mc) {
		HAVE.clear();
		for (Slot slot : cs.getMenu().slots) {
			if (slot.container == mc.player.getInventory() || !slot.hasItem()) continue;
			ItemStack st = slot.getItem();
			String name = dev.skyglass.util.Rx.noCodes(ItemUtil.name(st)).strip();
			if (lastIsForest) readForest(norm(name), st);
			else if (perks.containsKey(name.toLowerCase(Locale.ROOT))) LEVELS.put(name.toLowerCase(Locale.ROOT), level(st));
			for (String l : ItemUtil.lore(st)) {
				String t = l.strip();
				Matcher pm = POWDER.matcher(t);
				if (pm.find()) HAVE.put(code(pm.group(1)), Long.parseLong(pm.group(2).replace(",", "")));
				Matcher wm = WHISPERS.matcher(t);
				if (wm.find()) {
					long v = Long.parseLong(wm.group(2).replace(",", ""));
					HAVE.put(wm.group(1).charAt(0), v);
					dev.skyglass.board.BoardTracker.setWhispers(wm.group(1).charAt(0), v); // 2.6: for the board's Whispers rows
				}
			}
		}
		if (lastIsForest) return; // the Powders widget is the mountain's
		// the tab list's Powders widget, when the menu does not say
		TabInfo tab = BoardReader.tab();
		if (tab != null) {
			for (Map.Entry<String, String> e : tab.pairs("powders").entrySet()) {
				String k = e.getKey().toLowerCase(Locale.ROOT);
				char c = k.contains("mithril") ? 'M' : k.contains("gemstone") ? 'G' : k.contains("glacite") ? 'C' : 0;
				if (c == 0 || HAVE.containsKey(c)) continue;
				try {
					HAVE.put(c, Long.parseLong(e.getValue().replaceAll("[^\\d]", "")));
				} catch (NumberFormatException ignored) {
					// not a number
				}
			}
		}
	}

	private static char code(String powder) {
		return powder.startsWith("Gl") ? 'C' : powder.charAt(0); // Mithril, Gemstone, glaCite
	}

	/** A Heart of the Forest perk in the menu: its level, and its price checked against what the menu asks for its next level. */
	private static void readForest(String key, ItemStack st) {
		Forest f = FOREST.get(key);
		if (f == null) return;
		int lv = level(st);
		FOREST_LEVELS.put(key, lv);
		if (lv < 1 || lv >= f.max()) return; // locked (a token unlocks it) or maxed: no price to check
		long[] shown = shownCost(st);
		if (shown == null) return;
		for (IntToLongFunction price : f.prices()) {
			if (price.applyAsLong(lv + 1) == shown[0] && f.kind(lv + 1) == (char) shown[1]) {
				FOREST_SEEN.put(key, perk(f, price));
				return;
			}
		}
		FOREST_SEEN.remove(key); // the menu says otherwise: no lines for it rather than wrong ones
	}

	/** The levels' prices of a Heart of the Forest perk in the form the sums use (index = level - 1: the step to the next level). */
	private static Perk perk(Forest f, IntToLongFunction price) {
		long[] cost = new long[f.max() - 1];
		char[] kind = new char[f.max() - 1];
		for (int i = 0; i < cost.length; i++) {
			cost[i] = price.applyAsLong(i + 2);
			kind[i] = f.kind(i + 2);
		}
		return new Perk(f.max(), cost, kind);
	}

	/** The price the menu shows for a perk's next level: {amount, 'F' or 'D'}, or null when it shows none in whispers. */
	private static long[] shownCost(ItemStack st) {
		List<String> lore = ItemUtil.lore(st);
		for (int i = 0; i < lore.size(); i++) {
			String t = lore.get(i).strip();
			Matcher m = COST_HERE.matcher(t);
			if (!m.find()) {
				if (!t.equals("Cost") || i + 1 >= lore.size()) continue;
				m = COST_NEXT.matcher(lore.get(i + 1).strip());
				if (!m.find()) continue;
			}
			return new long[] {Long.parseLong(m.group(1).replace(",", "")), m.group(2).charAt(0)};
		}
		return null;
	}

	// ------------------------------------------------------------------------------------------------ sums

	/** Powder of each kind for the levels from {@code from} (a level you have) up to {@code to} (exclusive steps). */
	private static Map<Character, Long> sum(Perk p, int from, int to) {
		Map<Character, Long> out = new LinkedHashMap<>();
		for (int l = Math.max(1, from); l < Math.min(to, p.max()); l++) out.merge(p.powder()[l - 1], p.cost()[l - 1], Long::sum);
		return out;
	}

	private static String name(char c) {
		return switch (c) {
			case 'M' -> "Mithril";
			case 'G' -> "Gemstone";
			case 'C' -> "Glacite";
			case 'F' -> "Forest Whispers";
			case 'D' -> "Desert Whispers";
			default -> "Powder";
		};
	}

	private static ChatFormatting color(char c) {
		return switch (c) {
			case 'M' -> ChatFormatting.DARK_GREEN;
			case 'G' -> ChatFormatting.LIGHT_PURPLE;
			case 'C' -> ChatFormatting.AQUA;
			case 'F' -> ChatFormatting.DARK_GREEN;
			default -> ChatFormatting.GOLD;
		};
	}

	private static MutableComponent amounts(Map<Character, Long> m) {
		MutableComponent out = Component.empty();
		boolean first = true;
		for (Map.Entry<Character, Long> e : m.entrySet()) {
			if (!first) out.append(Component.literal(" + ").withStyle(ChatFormatting.DARK_GRAY));
			first = false;
			out.append(Component.literal(String.format(Locale.ROOT, "%,d ", e.getValue()) + name(e.getKey())).withStyle(color(e.getKey())));
		}
		return out;
	}

	// ------------------------------------------------------------------------------------------------ the tooltip lines

	/** The lines SkyGlass adds to an item of the menu: a perk's costs, or - on the item that shows your powder - what is left in all. */
	private static List<Component> build(ItemStack stack) {
		load();
		Perk p = perkOf(stack);
		if (p == null) return total(stack);
		List<Component> out = new ArrayList<>();
		int lv = level(stack);
		out.add(Component.empty());
		if (lv >= p.max()) {
			out.add(Component.literal("Maxed - took ").withStyle(ChatFormatting.GRAY).append(amounts(sum(p, 1, p.max()))));
			return out;
		}
		int from = Math.max(1, lv);
		if (p.max() - from > 10) out.add(Component.literal("Next 10 levels: ").withStyle(ChatFormatting.GRAY).append(amounts(sum(p, from, from + 10))));
		out.add(Component.literal("To max (" + p.max() + "): ").withStyle(ChatFormatting.GRAY).append(amounts(sum(p, from, p.max()))));
		if (lv > 1) out.add(Component.literal("Spent so far: ").withStyle(ChatFormatting.DARK_GRAY).append(amounts(sum(p, 1, lv))));
		// how far your powder goes
		char kind = p.powder()[from - 1];
		Long have = HAVE.get(kind);
		if (have != null && have > 0) {
			int n = 0;
			long left = have;
			for (int l = from; l < p.max() && p.powder()[l - 1] == kind && left >= p.cost()[l - 1]; l++, n++) left -= p.cost()[l - 1];
			out.add(Component.literal("Your " + String.format(Locale.ROOT, "%,d", have) + " " + name(kind) + ": ").withStyle(ChatFormatting.GRAY)
					.append(Component.literal(n == 0 ? "not yet enough" : "+" + n + " level" + (n == 1 ? "" : "s")).withStyle(n == 0 ? ChatFormatting.RED : ChatFormatting.GREEN)));
		}
		return out;
	}

	/** On the item whose lore shows your powder (or whispers): what every perk seen so far still needs to be maxed. */
	private static List<Component> total(ItemStack stack) {
		boolean powderItem = false;
		for (String l : ItemUtil.lore(stack)) {
			String t = l.strip();
			if (lastIsForest ? WHISPERS.matcher(t).find() : POWDER.matcher(t).find()) {
				powderItem = true;
				break;
			}
		}
		if (!powderItem) return List.of();
		Map<Character, Long> left = new LinkedHashMap<>();
		int seen = 0, all = 0;
		if (lastIsForest) {
			for (Map.Entry<String, Forest> e : FOREST.entrySet()) {
				all++;
				Integer lv = FOREST_LEVELS.get(e.getKey());
				if (lv == null) continue;
				if (lv >= e.getValue().max()) { // maxed: nothing left, whatever its price was
					seen++;
					continue;
				}
				Perk p = FOREST_SEEN.get(e.getKey());
				if (p == null) continue; // locked, or its price not confirmed by the menu
				seen++;
				sum(p, Math.max(1, lv), p.max()).forEach((k, v) -> left.merge(k, v, Long::sum));
			}
		} else {
			for (Map.Entry<String, Perk> e : perks.entrySet()) {
				all++;
				Integer lv = LEVELS.get(e.getKey());
				if (lv == null) continue;
				seen++;
				sum(e.getValue(), Math.max(1, lv), e.getValue().max()).forEach((k, v) -> left.merge(k, v, Long::sum));
			}
		}
		if (seen == 0) return List.of();
		List<Component> out = new ArrayList<>();
		out.add(Component.empty());
		out.add(Component.literal("To max " + (seen < all ? "the " + seen + " perks seen: " : "every perk: ")).withStyle(ChatFormatting.GRAY)
				.append(left.isEmpty() ? Component.literal("nothing - all maxed").withStyle(ChatFormatting.GREEN) : amounts(left)));
		if (seen < all) out.add(Component.literal(lastIsForest ? "Not counted: " + (all - seen) + " perks (locked or not seen yet)"
				: "Scroll the tree once to count all " + all + " perks").withStyle(ChatFormatting.DARK_GRAY));
		return out;
	}
}
