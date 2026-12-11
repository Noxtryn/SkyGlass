package dev.skyglass.planner;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * (11.12.2026, Ironman) Collection goals: what the menu of one collection ("Gemstone Collection") says about its tiers is kept - how far
 * the next tier is and what it unlocks - and shown in the tooltip of the item ("Collection: Gemstone XII · 87% · unlocks ...") and of a
 * recipe that a tier not reached yet unlocks ("Recipe: Gemstone III"). Read from the menu as Hypixel writes it (recorded 10.12.2026):
 * a pane per tier named "Gemstone III", lines "Progress: 100%", "4,344,507,337/1k", "Rewards:" and the rewards below it. Kept in
 * config/skyglass/collections.json, so it is known after a restart; open a collection once and it is there.
 */
public final class Collections {
	private Collections() {
	}

	/** The next tier of one collection: its name ("Gemstone XII"), what you have, what it needs, and its rewards. */
	public record Goal(String tier, double have, double need, List<String> rewards, long at) {
	}

	private static final Pattern TITLE = Pattern.compile("^(.+) Collection$");
	private static final Pattern PROGRESS = Pattern.compile("^Progress: ([\\d.]+)%");
	private static final Pattern AMOUNTS = Pattern.compile("^([\\d,.]+[kMB]?)/([\\d,.]+[kMB]?)$");
	private static final Pattern RECIPE = Pattern.compile("^(.+?) Recipes?$");

	private static Map<String, Goal> goals = new HashMap<>(); // item id -> its next tier
	private static Map<String, String> unlocks = new HashMap<>(); // recipe item id -> the tier that unlocks it ("Gemstone III")
	private static Path file;
	private static boolean dirty;
	private static long readAt;

	private record Saved(Map<String, Goal> goals, Map<String, String> unlocks) {
	}

	public static void init() {
		file = GlassConfig.dir().resolve("collections.json");
		load();
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (mc.gui.screen() instanceof AbstractContainerScreen<?> s && System.currentTimeMillis() - readAt > 1000) {
				readAt = System.currentTimeMillis();
				try {
					read(s);
				} catch (RuntimeException e) {
					dev.skyglass.debug.DebugLog.error("planner.Collections", e);
				}
			}
			if (dirty) save();
		});
	}

	private static void read(AbstractContainerScreen<?> s) {
		Matcher t = TITLE.matcher(s.getTitle().getString().strip());
		if (!t.matches() || t.group(1).endsWith("Collections")) return;
		String name = t.group(1);
		String id = ForgeData.idOf(name);
		if (id == null) id = name.toUpperCase(Locale.ROOT).replace(' ', '_') + "_COLLECTION"; // "Gemstone" -> GEMSTONE_COLLECTION
		List<Slot> slots = s.getMenu().slots;
		int chest = Math.max(0, slots.size() - 36);
		List<Tier> tiers = new ArrayList<>();
		for (int i = 0; i < chest; i++) {
			ItemStack st = slots.get(i).getItem();
			if (st.isEmpty()) continue;
			String n = ItemUtil.name(st).strip();
			if (!n.startsWith(name + " ")) continue;
			Tier tier = tier(n, ItemUtil.lore(st));
			if (tier != null) tiers.add(tier);
		}
		if (tiers.isEmpty()) return;
		Goal next = null;
		Map<String, String> found = new HashMap<>();
		for (Tier tier : tiers) {
			if (tier.progress() >= 100) continue;
			if (next == null) next = new Goal(tier.name(), tier.have(), tier.need(), tier.rewards(), System.currentTimeMillis());
			for (String r : tier.rewards()) {
				Matcher m = RECIPE.matcher(r);
				if (!m.matches()) continue;
				String rid = ForgeData.idOf(m.group(1));
				if (rid != null) found.put(rid, tier.name());
			}
		}
		Goal before = goals.get(id);
		boolean changed = next == null ? goals.remove(id) != null : before == null || !before.tier().equals(next.tier()) || before.have() != next.have();
		if (next != null) goals.put(id, next);
		for (Tier tier : tiers) { // tiers reached: their recipes are open now
			if (tier.progress() < 100) continue;
			for (String r : tier.rewards()) {
				Matcher m = RECIPE.matcher(r);
				String rid = m.matches() ? ForgeData.idOf(m.group(1)) : null;
				if (rid != null && unlocks.remove(rid) != null) changed = true;
			}
		}
		for (Map.Entry<String, String> e : found.entrySet()) if (!e.getValue().equals(unlocks.put(e.getKey(), e.getValue()))) changed = true;
		if (changed) dirty = true;
	}

	/** One tier pane, read from its lines. */
	record Tier(String name, double progress, double have, double need, List<String> rewards) {
	}

	/** "Gemstone III" with "Progress: 100%", "4,344,507,337/1k", "Rewards:" ...; null when the pane says none of this. */
	static Tier tier(String name, List<String> lore) {
		double progress = -1, have = -1, need = -1;
		List<String> rewards = new ArrayList<>();
		boolean inRewards = false;
		String carry = "";
		for (String raw : lore) {
			String l = raw.strip();
			if (inRewards) {
				if (l.isEmpty() || l.startsWith("Click")) {
					inRewards = false;
					continue;
				}
				if (l.startsWith("+") && l.endsWith("XP")) continue; // SkyBlock XP is no reward to plan for
				if (!carry.isEmpty() && l.equals("Recipe")) { // a name broken over two lines ("Flawed Aquamarine Gemstone" / "Recipe")
					rewards.set(rewards.size() - 1, carry + " Recipe");
					continue;
				}
				rewards.add(l);
				carry = l;
				continue;
			}
			Matcher m = PROGRESS.matcher(l);
			if (m.find()) {
				progress = Double.parseDouble(m.group(1));
				continue;
			}
			m = AMOUNTS.matcher(l);
			if (m.matches()) {
				have = number(m.group(1));
				need = number(m.group(2));
				continue;
			}
			if (l.equals("Rewards:")) inRewards = true;
		}
		return progress < 0 ? null : new Tier(name, progress, have, need, rewards);
	}

	/** "4,344,507,337", "1k", "2.5M" as a number (NaN when it is none). */
	static double number(String s) {
		String t = s.replace(",", "");
		double mul = 1;
		char last = t.isEmpty() ? ' ' : t.charAt(t.length() - 1);
		if (last == 'k') mul = 1e3;
		else if (last == 'M') mul = 1e6;
		else if (last == 'B') mul = 1e9;
		if (mul != 1) t = t.substring(0, t.length() - 1);
		try {
			return Double.parseDouble(t) * mul;
		} catch (NumberFormatException e) {
			return Double.NaN;
		}
	}

	/** The tooltip lines for an item: its collection's next tier, and which tier unlocks its recipe. */
	public static void lines(String id, List<Component> out) {
		if (id == null) return;
		Goal g = goals.get(id);
		if (g != null) {
			double frac = g.need() > 0 ? Math.min(1, g.have() / g.need()) : 0;
			var l = Component.literal("Collection: ").withStyle(ChatFormatting.GRAY)
					.append(Component.literal(g.tier()).withStyle(ChatFormatting.YELLOW))
					.append(Component.literal(String.format(Locale.ROOT, "  %s/%s (%d%%)", dev.skyglass.data.Prices.fmt(g.have()), dev.skyglass.data.Prices.fmt(g.need()),
							(int) Math.floor(frac * 100))).withStyle(frac >= 0.9 ? ChatFormatting.GREEN : ChatFormatting.WHITE));
			out.add(l);
			if (!g.rewards().isEmpty()) {
				String first = g.rewards().get(0) + (g.rewards().size() > 1 ? " + " + (g.rewards().size() - 1) + " more" : "");
				out.add(Component.literal("  unlocks " + first).withStyle(ChatFormatting.DARK_GRAY));
			}
		}
		String tier = unlocks.get(id);
		if (tier != null) out.add(Component.literal("Recipe: ").withStyle(ChatFormatting.GRAY).append(Component.literal("locked until " + tier).withStyle(ChatFormatting.RED)));
	}

	/** For SkyGlass AI: every known next tier, one per line. */
	public static String summary() {
		StringBuilder b = new StringBuilder();
		for (Map.Entry<String, Goal> e : goals.entrySet()) {
			Goal g = e.getValue();
			b.append(g.tier()).append(": ").append(dev.skyglass.data.Prices.fmt(g.have())).append('/').append(dev.skyglass.data.Prices.fmt(g.need()));
			if (!g.rewards().isEmpty()) b.append(" (unlocks ").append(String.join(", ", g.rewards())).append(')');
			b.append('\n');
		}
		return b.toString();
	}

	private static void load() {
		if (!Files.exists(file)) return;
		try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			Saved s = new Gson().fromJson(r, new TypeToken<Saved>() { }.getType());
			if (s != null && s.goals() != null) goals = new HashMap<>(s.goals());
			if (s != null && s.unlocks() != null) unlocks = new HashMap<>(s.unlocks());
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not read collections.json: {}", e.toString());
		}
	}

	private static void save() {
		dirty = false;
		try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
			new Gson().toJson(new Saved(goals, unlocks), w);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not save collections.json: {}", e.toString());
		}
	}
}
