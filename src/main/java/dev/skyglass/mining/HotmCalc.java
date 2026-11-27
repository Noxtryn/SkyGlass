package dev.skyglass.mining;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.TabInfo;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.Prices;
import dev.skyglass.ui.Symbols;
import dev.skyglass.ui.Widget;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The Heart of the Mountain calculator (1.56.3): in the HotM menu every perk's tooltip says what the next 10 levels cost, what is left to
 * its maximum and what it took so far, and beside the menu a card shows your Tokens of the Mountain, your powder and what all the perks you
 * have seen still need to be maxed. The costs are the NotEnoughUpdates-REPO's formulas (MIT, {@code hotm_costs.json}, worked out by
 * {@code tools/neu_hotm.py}); the Heart of the Forest's are mostly unknown there, so only its two known perks are counted.
 */
public final class HotmCalc {
	private HotmCalc() {
	}

	/** A perk: its maximum level and, for each level from 1 on, what the next one costs and in which powder. */
	record Perk(int max, long[] cost, char[] powder) {
	}

	private static Map<String, Perk> perks;
	private static final Pattern LEVEL = Pattern.compile("^Level (\\d+)(?:/(\\d+))?");
	private static final Pattern TOKENS = Pattern.compile("(?i)tokens? of the (?:mountain|forest):? ?([\\d,]+)");
	private static final Pattern POWDER = Pattern.compile("^(Mithril|Gemstone|Glacite) Powder: ?([\\d,]+)");
	/** The perks' levels as last seen in the menu (the tree is longer than one page: scroll it once to see all). */
	private static final Map<String, Integer> LEVELS = new HashMap<>();
	private static int tokens = -1;
	private static final Map<Character, Long> HAVE = new HashMap<>();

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

	private static boolean hotmMenu(Screen s) {
		if (s == null) return false;
		String t = s.getTitle().getString().toLowerCase(Locale.ROOT);
		return t.contains("heart of the mountain") || t.contains("heart of the forest");
	}

	public static void init() {
		ItemTooltipCallback.EVENT.register((stack, ctx, flag, lines) -> {
			try {
				if (GlassConfig.get().hotmCalc && hotmMenu(Minecraft.getInstance().gui.screen())) tooltip(stack, lines);
			} catch (RuntimeException ignored) {
				// an odd item never breaks its tooltip
			}
		});
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof ContainerScreen cs) || !hotmMenu(screen)) return;
			int[] state = {Integer.MIN_VALUE};
			Widget[] card = {null};
			dev.skyglass.gui.UnderTooltip.register(screen, (s, g, mx, my, pt) -> {
				if (!GlassConfig.get().hotmCalc) return;
				int st = cs.getMenu().getStateId();
				if (st != state[0]) { // read the tree again when the menu changed (a level bought, scrolled)
					state[0] = st;
					read(cs);
					card[0] = card(s.getTitle().getString().toLowerCase(Locale.ROOT).contains("forest"));
					card[0].layout(mc.font);
				}
				int[] box = ((dev.skyglass.gui.GlassContainers.Access) s).skyglass$box();
				int x = box[0] + box[2] + 8;
				if (x + 176 > s.width - 4) x = box[0] - 8 - 176;
				if (x >= 4) card[0].draw(g, mc.font, x, box[1]);
			});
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
		for (Slot slot : cs.getMenu().slots) {
			if (slot.container == mc.player.getInventory() || !slot.hasItem()) continue;
			ItemStack st = slot.getItem();
			String name = ItemUtil.name(st).replaceAll("§.", "").strip();
			if (perks.containsKey(name.toLowerCase(Locale.ROOT))) LEVELS.put(name.toLowerCase(Locale.ROOT), level(st));
			for (String l : ItemUtil.lore(st)) {
				String t = l.strip();
				Matcher tm = TOKENS.matcher(t);
				if (tm.find()) tokens = Integer.parseInt(tm.group(1).replace(",", ""));
				Matcher pm = POWDER.matcher(t);
				if (pm.find()) HAVE.put(pm.group(1).charAt(0) == 'G' && pm.group(1).startsWith("Gl") ? 'C' : pm.group(1).charAt(0), Long.parseLong(pm.group(2).replace(",", "")));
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

	private static void tooltip(ItemStack stack, List<Component> lines) {
		load();
		String key = ItemUtil.name(stack).replaceAll("§.", "").strip().toLowerCase(Locale.ROOT);
		Perk p = perks.get(key);
		if (p == null) return;
		int lv = level(stack);
		lines.add(Component.empty());
		if (lv >= p.max()) {
			lines.add(Component.literal("Maxed - took ").withStyle(ChatFormatting.GRAY).append(amounts(sum(p, 1, p.max()))));
			return;
		}
		int from = Math.max(1, lv);
		if (p.max() - from > 10) lines.add(Component.literal("Next 10 levels: ").withStyle(ChatFormatting.GRAY).append(amounts(sum(p, from, from + 10))));
		lines.add(Component.literal("To max (" + p.max() + "): ").withStyle(ChatFormatting.GRAY).append(amounts(sum(p, from, p.max()))));
		if (lv > 1) lines.add(Component.literal("Spent so far: ").withStyle(ChatFormatting.DARK_GRAY).append(amounts(sum(p, 1, lv))));
		// how far your powder goes
		char kind = p.powder()[from - 1];
		Long have = HAVE.get(kind);
		if (have != null && have > 0) {
			int n = 0;
			long left = have;
			for (int l = from; l < p.max() && p.powder()[l - 1] == kind && left >= p.cost()[l - 1]; l++, n++) left -= p.cost()[l - 1];
			lines.add(Component.literal("Your " + String.format(Locale.ROOT, "%,d", have) + " " + name(kind) + ": ").withStyle(ChatFormatting.GRAY)
					.append(Component.literal(n == 0 ? "not yet enough" : "+" + n + " level" + (n == 1 ? "" : "s")).withStyle(n == 0 ? ChatFormatting.RED : ChatFormatting.GREEN)));
		}
	}

	// ------------------------------------------------------------------------------------------------ the card

	private static Widget card(boolean forest) {
		Widget w = Widget.of("hotmcalc", Symbols.PICKAXE, forest ? 0x6BE68A : 0x55E6FF, forest ? "Heart of the Forest" : "Heart of the Mountain", 176);
		if (tokens >= 0) w.hero(String.valueOf(tokens), tokens == 1 ? "token to spend" : "tokens to spend");
		Map<Character, Long> left = new LinkedHashMap<>();
		int seen = 0, total = 0;
		for (Map.Entry<String, Perk> e : perks.entrySet()) {
			boolean fp = e.getValue().powder().length > 0 && (e.getValue().powder()[0] == 'F' || e.getValue().powder()[0] == 'D');
			if (fp != forest) continue;
			total++;
			Integer lv = LEVELS.get(e.getKey());
			if (lv == null) continue;
			seen++;
			sum(e.getValue(), Math.max(1, lv), e.getValue().max()).forEach((k, v) -> left.merge(k, v, Long::sum));
		}
		w.caption("Powder · still needed to max the perks seen");
		for (char c : forest ? new char[] {'F', 'D'} : new char[] {'M', 'G', 'C'}) {
			Long have = HAVE.get(c);
			Long need = left.get(c);
			if (have == null && need == null) continue;
			w.row(name(c), have == null ? "?" : Prices.fmt(have), need == null ? "" : "need " + Prices.fmt(need));
		}
		w.foot(seen + " of " + total + " perks seen" + (seen < total ? " - scroll the tree once to count all" : ""));
		return w;
	}
}
