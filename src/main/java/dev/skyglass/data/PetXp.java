package dev.skyglass.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Pet XP (1.54): in a pet's tooltip its total XP against what its last level needs (100; 200 for the Golden, Jade and Rose Dragon) -
 * "Pet XP: 12,345,678 / 25,353,230" and "48.7% of Lvl 100 · 13,007,552 to go"; at the last level, the XP past it. The total comes from
 * the pet's own data where it has it, else from its level and the progress line of its lore. (The level on the slot: gui/SlotText.)
 * The levelling table is the NotEnoughUpdates-REPO's (MIT, tools/neu_accessories.py).
 */
public final class PetXp {
	private PetXp() {
	}

	private record Custom(int max, int[] levels, boolean append, Map<String, Integer> offset) {
	}

	/** What a pet's tooltip shows: total XP, what the last level needs, which level that is. */
	record Info(int candy, String held, double total, double max, int maxLevel, boolean exact) {
	}

	private static final Pattern LEVEL = Pattern.compile("\\[Lvl (\\d+)]");
	private static final Pattern PROGRESS = Pattern.compile("^Progress to Level (\\d+): ([\\d.]+)%");
	private static final Pattern NUMBERS = Pattern.compile("([\\d,.]+)([kKmMbB]?)/([\\d,.]+)([kKmMbB]?)\\s*$");
	private static int[] levels;
	private static Map<String, Integer> offsets;
	private static Map<String, Custom> custom;
	private static final Map<ItemStack, Object[]> CACHE = new WeakHashMap<>();
	private static final Object[] NONE = {};

	private static synchronized void load() {
		if (levels != null) return;
		int[] lv = new int[0];
		Map<String, Integer> off = new HashMap<>();
		Map<String, Custom> cu = new HashMap<>();
		try (InputStream raw = PetXp.class.getResourceAsStream("/assets/skyglass/data/pet_levels.json")) {
			if (raw != null) {
				JsonObject root = JsonParser.parseReader(new InputStreamReader(raw, StandardCharsets.UTF_8)).getAsJsonObject();
				lv = ints(root.getAsJsonArray("levels"));
				for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("offset").entrySet()) off.put(e.getKey(), e.getValue().getAsInt());
				for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("custom").entrySet()) {
					JsonObject o = e.getValue().getAsJsonObject();
					Map<String, Integer> co = new HashMap<>();
					if (o.has("offset")) for (Map.Entry<String, JsonElement> x : o.getAsJsonObject("offset").entrySet()) co.put(x.getKey(), x.getValue().getAsInt());
					cu.put(e.getKey(), new Custom(o.has("max") ? o.get("max").getAsInt() : 100, o.has("levels") ? ints(o.getAsJsonArray("levels")) : null,
							o.has("append") && o.get("append").getAsBoolean(), co));
				}
			}
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Pet levels could not be read: {}", e.toString());
		}
		offsets = off;
		custom = cu;
		levels = lv;
	}

	private static int[] ints(JsonArray a) {
		int[] out = new int[a.size()];
		for (int i = 0; i < out.length; i++) out[i] = a.get(i).getAsInt();
		return out;
	}

	/** The XP each step needs, from level 1 on, for this pet and rarity; and its last level. */
	private static int[] steps(String type, String rarity) {
		load();
		Custom c = type == null ? null : custom.get(type);
		Integer o = c != null && c.offset().containsKey(rarity) ? c.offset().get(rarity) : offsets.get(rarity);
		int start = o == null ? 0 : o;
		int max = c == null ? 100 : c.max();
		int[] base = c != null && c.levels() != null && !c.append() ? c.levels() : levels;
		int[] extra = c != null && c.levels() != null && c.append() ? c.levels() : new int[0];
		int[] out = new int[Math.max(0, max - 1)];
		for (int i = 0; i < out.length; i++) {
			int k = start + i;
			out[i] = k < base.length ? base[k] : k - base.length < extra.length ? extra[k - base.length] : 0;
		}
		return out;
	}

	/** XP from level 1 to {@code level}. */
	private static double toLevel(int[] steps, int level) {
		double sum = 0;
		for (int i = 0; i < Math.min(level - 1, steps.length); i++) sum += steps[i];
		return sum;
	}

	private static int levelOf(int[] steps, double xp) {
		int lvl = 1;
		double sum = 0;
		for (int s : steps) {
			if (sum + s > xp) break;
			sum += s;
			lvl++;
		}
		return lvl;
	}

	/** A pet's XP, or null when the stack is no pet. Worked out once per stack. */
	static Info info(ItemStack stack) {
		Object[] c = CACHE.get(stack);
		if (c == null) {
			Info i = null;
			try {
				i = read(stack);
			} catch (RuntimeException dbgEx) {
				dev.skyglass.debug.DebugLog.error("data.PetXp:124", dbgEx);
				// an odd pet text: no line
			}
			c = i == null ? NONE : new Object[] {i};
			CACHE.put(stack, c);
		}
		return c.length == 0 ? null : (Info) c[0];
	}

	/** The id of the item a pet holds ("PET_ITEM_TIER_BOOST"), from the pet's own data - or null. Worked out once per stack. */
	public static String heldItem(ItemStack stack) {
		Info i = info(stack);
		return i == null ? null : i.held();
	}

	private static Info read(ItemStack stack) {
		Matcher lm = LEVEL.matcher(stack.getHoverName().getString());
		if (!lm.find()) return null;
		int level = Integer.parseInt(lm.group(1));
		Rarity shown = Rarity.of(stack);
		String type = null, tier = shown == null ? null : shown.name(), dataTier = null;
		double exp = -1;
		int candy = 0;
		String held = null;
		CompoundTag data = SbKey.data(stack);
		String petInfo = data == null ? "" : data.getStringOr("petInfo", "");
		if (!petInfo.isEmpty()) {
			JsonObject o = JsonParser.parseString(petInfo).getAsJsonObject();
			if (o.has("candyUsed") && o.get("candyUsed").isJsonPrimitive()) candy = o.get("candyUsed").getAsInt();
			if (o.has("heldItem") && o.get("heldItem").isJsonPrimitive()) held = o.get("heldItem").getAsString();
			if (o.has("type")) type = o.get("type").getAsString();
			if (o.has("exp")) exp = o.get("exp").getAsDouble();
			if (o.has("tier")) dataTier = o.get("tier").getAsString();
		}
		if (tier == null) tier = dataTier;
		if (tier == null) return null;
		if (type == null) type = typeOf(stack.getHoverName().getString());
		int[] steps = steps(type, tier);
		if (steps.length == 0) return null;
		if (exp >= 0) {
			// the data's rarity can differ from what the pet shows (Tier Boost): take the one that gives the level it shows
			if (levelOf(steps, exp) != Math.min(level, steps.length + 1) && dataTier != null && !dataTier.equals(tier)) {
				int[] other = steps(type, dataTier);
				if (other.length > 0 && levelOf(other, exp) == Math.min(level, other.length + 1)) steps = other;
			}
			return new Info(candy, held, exp, toLevel(steps, steps.length + 1), steps.length + 1, true);
		}
		int maxLevel = steps.length + 1;
		double max = toLevel(steps, maxLevel);
		// no data: the level and the progress line ("Progress to Level 86: 24.6%", then "851,234/3.4M")
		double total = toLevel(steps, level);
		if (level >= maxLevel) return new Info(candy, held, total, max, maxLevel, true);
		List<String> lore = ItemUtil.lore(stack);
		for (int i = 0; i < lore.size(); i++) {
			Matcher p = PROGRESS.matcher(lore.get(i).strip());
			if (!p.find()) continue;
			if (i + 1 < lore.size()) {
				Matcher n = NUMBERS.matcher(lore.get(i + 1).strip());
				if (n.find()) return new Info(candy, held, total + num(n.group(1), n.group(2)), max, maxLevel, n.group(2).isEmpty());
			}
			double step = level - 1 < steps.length ? steps[level - 1] : 0;
			return new Info(candy, held, total + step * Double.parseDouble(p.group(2)) / 100.0, max, maxLevel, false);
		}
		return new Info(candy, held, total, max, maxLevel, false);
	}

	/** "[Lvl 85] Golden Dragon ✦" -> GOLDEN_DRAGON (only needed for the pets with their own levelling; "Golden Dragon Egg" too). */
	private static String typeOf(String name) {
		load();
		String n = name.replaceAll("\\[[^]]*]", "").replace("✦", "").strip().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_").replaceAll("^_+|_+$", "");
		for (String k : custom.keySet()) if (n.startsWith(k)) return k;
		return n;
	}

	private static double num(String digits, String unit) {
		double v = Double.parseDouble(digits.replace(",", ""));
		return switch (unit.toLowerCase(Locale.ROOT)) {
			case "k" -> v * 1e3;
			case "m" -> v * 1e6;
			case "b" -> v * 1e9;
			default -> v;
		};
	}

	// ------------------------------------------------------------------------------------------------ tooltip

	/** The XP lines for a pet's tooltip (nothing for other items). */
	static void lines(ItemStack stack, List<Component> out) {
		if (!GlassConfig.get().petXpTooltip) return;
		Info i = info(stack);
		if (i == null || i.max() <= 0) return;
		String approx = i.exact() ? "" : "~";
		if (i.total() >= i.max()) {
			var l = Component.literal("Pet XP: ").withStyle(ChatFormatting.GRAY).append(Component.literal(approx + dev.skyglass.util.Num.grouped(i.total())).withStyle(ChatFormatting.GOLD))
					.append(Component.literal("  max level").withStyle(ChatFormatting.DARK_GRAY));
			if (i.total() - i.max() >= 1) l.append(Component.literal("  +" + dev.skyglass.util.Num.grouped(i.total() - i.max()) + " extra").withStyle(ChatFormatting.DARK_GRAY));
			candy(i, l);
			out.add(l);
			return;
		}
		var first = Component.literal("Pet XP: ").withStyle(ChatFormatting.GRAY).append(Component.literal(approx + dev.skyglass.util.Num.grouped(i.total())).withStyle(ChatFormatting.YELLOW))
				.append(Component.literal(" / ").withStyle(ChatFormatting.DARK_GRAY)).append(Component.literal(dev.skyglass.util.Num.grouped(i.max())).withStyle(ChatFormatting.GOLD));
		candy(i, first);
		out.add(first);
		out.add(Component.literal(String.format(Locale.ROOT, "  %.1f%% of Lvl %d · %s to go", i.total() / i.max() * 100, i.maxLevel(), dev.skyglass.util.Num.grouped(i.max() - i.total())))
				.withStyle(ChatFormatting.DARK_GRAY));
	}

	/** "· candy 7/10" behind the XP line of a pet that was fed Pet Candy (1.56.11; from the pet's own data) - no line of its own. */
	private static void candy(Info i, net.minecraft.network.chat.MutableComponent line) {
		if (i.candy() > 0) line.append(Component.literal("  ·  candy " + i.candy() + "/10").withStyle(i.candy() >= 10 ? ChatFormatting.RED : ChatFormatting.LIGHT_PURPLE));
	}
}
