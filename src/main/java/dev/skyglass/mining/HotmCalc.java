package dev.skyglass.mining;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.TabInfo;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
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
 * NotEnoughUpdates-REPO's formulas (MIT, {@code hotm_costs.json}, worked out by {@code tools/neu_hotm.py}); the Heart of the Forest's are
 * mostly unknown there, so only its two known perks get lines.
 */
public final class HotmCalc {
	private HotmCalc() {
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
	private static boolean lastIsHotm;

	private static void load() {
		if (perks != null) return;
		perks = new HashMap<>();
		try (InputStream in = HotmCalc.class.getResourceAsStream("/assets/skyglass/data/hotm_costs.json")) {
			if (in == null) return;
			JsonObject all = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			for (String tree : new String[] {"hotm", "hotf"}) {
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
				Screen s = Minecraft.getInstance().gui.screen();
				if (!(s instanceof ContainerScreen cs)) return;
				int id = System.identityHashCode(s);
				if (id != lastScreen) { // another menu: is it the Heart of the Mountain (or of the Forest)?
					lastScreen = id;
					lastState = Integer.MIN_VALUE;
					String t = s.getTitle().getString().toLowerCase(Locale.ROOT);
					lastIsHotm = t.contains("heart of the mountain") || t.contains("heart of the forest");
				}
				if (!lastIsHotm) return;
				int st = cs.getMenu().getStateId();
				if (st != lastState) { // the menu changed (a level bought, scrolled): read the tree again
					lastState = st;
					read(cs);
					LINES.clear();
				}
				List<Component> add = LINES.computeIfAbsent(stack, HotmCalc::build);
				if (!add.isEmpty()) lines.addAll(add);
			} catch (RuntimeException ignored) {
				// an odd item never breaks its tooltip
			}
		});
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
		HAVE.clear();
		for (Slot slot : cs.getMenu().slots) {
			if (slot.container == mc.player.getInventory() || !slot.hasItem()) continue;
			ItemStack st = slot.getItem();
			String name = ItemUtil.name(st).replaceAll("§.", "").strip().toLowerCase(Locale.ROOT);
			if (perks.containsKey(name)) LEVELS.put(name, level(st));
			for (String l : ItemUtil.lore(st)) {
				Matcher pm = POWDER.matcher(l.strip());
				if (pm.find()) HAVE.put(code(pm.group(1)), Long.parseLong(pm.group(2).replace(",", "")));
			}
		}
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
		String key = ItemUtil.name(stack).replaceAll("§.", "").strip().toLowerCase(Locale.ROOT);
		Perk p = perks.get(key);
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

	/** On the item whose lore shows your powder: what every perk seen so far still needs to be maxed. */
	private static List<Component> total(ItemStack stack) {
		boolean powderItem = false;
		for (String l : ItemUtil.lore(stack)) {
			if (POWDER.matcher(l.strip()).find()) {
				powderItem = true;
				break;
			}
		}
		if (!powderItem) return List.of();
		Map<Character, Long> left = new LinkedHashMap<>();
		int seen = 0, all = 0;
		for (Map.Entry<String, Perk> e : perks.entrySet()) {
			char first = e.getValue().powder().length > 0 ? e.getValue().powder()[0] : 'M';
			if (first == 'F' || first == 'D') continue; // the Heart of the Forest's two known perks are not a total
			all++;
			Integer lv = LEVELS.get(e.getKey());
			if (lv == null) continue;
			seen++;
			sum(e.getValue(), Math.max(1, lv), e.getValue().max()).forEach((k, v) -> left.merge(k, v, Long::sum));
		}
		if (seen == 0) return List.of();
		List<Component> out = new ArrayList<>();
		out.add(Component.empty());
		out.add(Component.literal("To max " + (seen < all ? "the " + seen + " perks seen: " : "every perk: ")).withStyle(ChatFormatting.GRAY)
				.append(left.isEmpty() ? Component.literal("nothing - all maxed").withStyle(ChatFormatting.GREEN) : amounts(left)));
		if (seen < all) out.add(Component.literal("Scroll the tree once to count all " + all + " perks").withStyle(ChatFormatting.DARK_GRAY));
		return out;
	}
}
