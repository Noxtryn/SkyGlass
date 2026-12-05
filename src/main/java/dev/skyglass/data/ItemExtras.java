package dev.skyglass.data;

import dev.skyglass.config.GlassConfig;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * More in an item's tooltip (5.2, phase 3 of {@code docs/PHASES-5X.md}), each line read from what the item itself carries:
 * <ul>
 * <li><b>Personal Compactor / Deletor</b> - the items set in it ({@code personal_compact_0}, {@code personal_deletor_0} ... in its data).</li>
 * <li><b>Armour colour</b> - the hex code of a dyed piece, with a square in that colour (Hypixel hides the colour component).</li>
 * <li><b>Items that grow while you hold them</b> (Moby-Duck ...) - how long it was held ({@code seconds_held}) and, where its text names
 * the bonus it has and the one it evolves at, about how long it still takes.</li>
 * <li><b>Trophy fish</b> - how many Magmafish its fillet gives, and what they are worth (the SkyHanni-REPO's table, MIT).</li>
 * <li><b>Focus</b> - while its key is held, a tooltip shows only the item's name.</li>
 * </ul>
 * The readers are plain and know nothing of Minecraft's drawing; {@link PriceTooltip} adds their lines in its cached block.
 */
public final class ItemExtras {
	private ItemExtras() {
	}

	// ------------------------------------------------------------------------------------------------ Compactor / Deletor

	private static final Pattern SET_KEY = Pattern.compile("^personal_(compact|deletor)_(\\d+)$");

	/** The ids set in a Personal Compactor or Deletor, in the order of its slots ({@code personal_deletor_0}, _1 ...); empty for others. */
	public static List<String> setIn(Map<String, String> data) {
		TreeMap<Integer, String> bySlot = new TreeMap<>();
		for (Map.Entry<String, String> e : data.entrySet()) {
			Matcher m = SET_KEY.matcher(e.getKey());
			if (m.find() && e.getValue() != null && !e.getValue().isBlank()) bySlot.put(Integer.parseInt(m.group(2)), e.getValue());
		}
		return new ArrayList<>(bySlot.values());
	}

	/** Names joined into lines of at most {@code width} letters: "Premium Flesh, Gold Ore, ..." over as many lines as it takes. */
	static List<String> wrap(List<String> names, int width) {
		List<String> out = new ArrayList<>();
		StringBuilder line = new StringBuilder();
		for (int i = 0; i < names.size(); i++) {
			String n = names.get(i) + (i < names.size() - 1 ? "," : "");
			if (!line.isEmpty() && line.length() + 1 + n.length() > width) {
				out.add(line.toString());
				line.setLength(0);
			}
			if (!line.isEmpty()) line.append(' ');
			line.append(n);
		}
		if (!line.isEmpty()) out.add(line.toString());
		return out;
	}

	private static void setLines(String id, CompoundTag data, List<Component> out) {
		boolean deletor = id.startsWith("PERSONAL_DELETOR"), compactor = id.startsWith("PERSONAL_COMPACTOR");
		if (!deletor && !compactor) return;
		Map<String, String> strings = new HashMap<>();
		for (String k : data.keySet()) data.getString(k).ifPresent(v -> strings.put(k, v));
		List<String> ids = setIn(strings);
		if (ids.isEmpty()) return;
		List<String> names = new ArrayList<>();
		for (String i : ids) names.add(dev.skyglass.planner.ForgeData.name(i));
		MutableComponent head = Component.literal(deletor ? "Deletes: " : "Compacts: ").withStyle(ChatFormatting.GRAY)
				.append(Component.literal(ids.size() + (ids.size() == 1 ? " item" : " items")).withStyle(ChatFormatting.WHITE));
		// a Deletor says whether it is on ("PERSONAL_DELETOR_ACTIVE": 1)
		if (deletor && data.contains("PERSONAL_DELETOR_ACTIVE")) {
			boolean on = data.getIntOr("PERSONAL_DELETOR_ACTIVE", 0) == 1;
			head.append(Component.literal(on ? "  on" : "  off").withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED));
		}
		out.add(head);
		for (String l : wrap(names, 38)) out.add(Component.literal("  " + l).withStyle(ChatFormatting.DARK_GRAY));
	}

	// ------------------------------------------------------------------------------------------------ armour colour

	/** "#1793C4" for an RGB colour. */
	public static String hex(int rgb) {
		return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
	}

	private static void colourLine(net.minecraft.world.item.ItemStack stack, List<Component> out) {
		net.minecraft.world.item.component.DyedItemColor dyed = stack.get(net.minecraft.core.component.DataComponents.DYED_COLOR);
		if (dyed == null) return;
		int rgb = dyed.rgb() & 0xFFFFFF;
		out.add(Component.literal("Colour: ").withStyle(ChatFormatting.GRAY).append(Component.literal("■ ").withStyle(Style.EMPTY.withColor(rgb)))
				.append(Component.literal(hex(rgb)).withStyle(ChatFormatting.WHITE)));
	}

	// ------------------------------------------------------------------------------------------------ held items

	private static final Pattern NOW = Pattern.compile("Current Bonus: \\+([\\d.]+)"), MAX = Pattern.compile("up to \\+([\\d.]+)");

	/** "10d 4h", "3h 12m", "45m", "under a minute". */
	public static String time(long seconds) {
		long m = seconds / 60, h = m / 60, d = h / 24;
		if (d > 0) return d + "d " + h % 24 + "h";
		if (h > 0) return h + "h " + m % 60 + "m";
		if (m > 0) return m + "m";
		return "under a minute";
	}

	/**
	 * Seconds still to hold an item until it evolves, worked out from the bonus it has after the time it was held (the bonus grows the
	 * same every hour); -1 when the text names no bonus or no top, or it is reached.
	 */
	public static long left(long held, List<String> lore) {
		String text = String.join(" ", lore);
		Matcher n = NOW.matcher(text), x = MAX.matcher(text);
		if (held <= 0 || !n.find() || !x.find()) return -1;
		double now = Double.parseDouble(n.group(1)), top = Double.parseDouble(x.group(1));
		if (now <= 0 || top <= now) return -1;
		return Math.round((top - now) * held / now);
	}

	private static void heldLines(CompoundTag data, List<String> lore, List<Component> out) {
		long held = data.getLongOr("seconds_held", data.getIntOr("seconds_held", -1));
		if (held < 0) return;
		MutableComponent l = Component.literal("Held: ").withStyle(ChatFormatting.GRAY).append(Component.literal(time(held)).withStyle(ChatFormatting.WHITE));
		long left = left(held, lore);
		if (left > 0) l.append(Component.literal("  ·  evolves in about ").withStyle(ChatFormatting.DARK_GRAY)).append(Component.literal(time(left)).withStyle(ChatFormatting.GREEN));
		out.add(l);
	}

	// ------------------------------------------------------------------------------------------------ trophy fish

	/** Magmafish per fillet, by fish ("sulphurskitter") and tier ("gold"). From the SkyHanni-REPO (MIT, {@code trophy_fillets.LICENSE.txt}). */
	private static Map<String, Map<String, Integer>> fillets;

	private static Map<String, Map<String, Integer>> fillets() {
		if (fillets != null) return fillets;
		Map<String, Map<String, Integer>> m = new HashMap<>();
		try (InputStream in = ItemExtras.class.getResourceAsStream("/assets/skyglass/data/trophy_fillets.json")) {
			if (in != null) {
				com.google.gson.JsonObject root = com.google.gson.JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
				for (String fish : root.keySet()) {
					Map<String, Integer> tiers = new HashMap<>();
					com.google.gson.JsonObject t = root.getAsJsonObject(fish);
					for (String tier : t.keySet()) tiers.put(tier, t.get(tier).getAsInt());
					m.put(fish, tiers);
				}
			}
		} catch (Exception e) {
			dev.skyglass.SkyGlass.LOGGER.warn("Could not read the trophy fish fillets: {}", e.toString());
		}
		fillets = m;
		return m;
	}

	/** For tests: the table that ships with the mod. */
	static void load(Map<String, Map<String, Integer>> table) {
		fillets = table;
	}

	/** Magmafish from filleting one trophy fish ("SULPHUR_SKITTER_GOLD" -> 80), or 0 for any other item. */
	public static int fillet(String id) {
		int cut = id.lastIndexOf('_');
		if (cut <= 0) return 0;
		String tier = id.substring(cut + 1).toLowerCase(Locale.ROOT);
		if (!tier.equals("bronze") && !tier.equals("silver") && !tier.equals("gold") && !tier.equals("diamond")) return 0;
		Map<String, Integer> fish = fillets().get(id.substring(0, cut).replace("_", "").toLowerCase(Locale.ROOT));
		return fish == null ? 0 : fish.getOrDefault(tier, 0);
	}

	private static void filletLine(String id, int count, List<Component> out) {
		int each = fillet(id);
		if (each <= 0) return;
		long all = (long) each * count;
		MutableComponent l = Component.literal("Fillet: ").withStyle(ChatFormatting.GRAY)
				.append(Component.literal(String.format(Locale.ROOT, "%,d Magmafish", all)).withStyle(ChatFormatting.WHITE));
		if (GlassConfig.get().prices) { // what they are worth: Bazaar sell where it is used, else what an NPC pays
			double[] b = GlassConfig.get().priceBazaar ? Prices.bazaar("MAGMA_FISH") : null;
			Double price = b != null && b[1] > 0 ? Double.valueOf(b[1]) : Prices.npc("MAGMA_FISH");
			if (price != null && price > 0) l.append(Component.literal("  ·  ").withStyle(ChatFormatting.DARK_GRAY)).append(Component.literal(Prices.fmt(price * all)).withStyle(ChatFormatting.GOLD));
		}
		out.add(l);
	}

	// ------------------------------------------------------------------------------------------------ all lines

	/** The lines this class adds for an item, in the order they show. */
	static void add(net.minecraft.world.item.ItemStack stack, String id, CompoundTag data, List<Component> out) {
		GlassConfig cfg = GlassConfig.get();
		if (cfg.itemCompactor && data != null) setLines(id, data, out);
		if (cfg.itemHex) colourLine(stack, out);
		if (cfg.itemHeld && data != null) heldLines(data, ItemUtil.lore(stack), out);
		if (cfg.itemFillet) filletLine(id, Math.max(1, stack.getCount()), out);
	}

	// ------------------------------------------------------------------------------------------------ focus

	/**
	 * While the focus key is held ("@focus" under Keys - none until you pick one), a tooltip shows only the item's name. Registered
	 * last, so it also takes away what SkyGlass added.
	 */
	public static void initFocus() {
		ItemTooltipCallback.EVENT.register((stack, ctx, flag, lines) -> {
			Integer key = GlassConfig.get().keybinds.get("@focus");
			if (key == null || key < 0 || lines.size() <= 1 || !dev.skyglass.util.Mc.keyDown(key)) return;
			Component name = lines.get(0);
			lines.clear();
			lines.add(name);
		});
	}
}
