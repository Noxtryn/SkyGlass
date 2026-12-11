package dev.skyglass.track;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.planner.ForgeData;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Which items are profit of which activity (2.2, asked for: "only items that fit the grind, no wrong ones"). No Minecraft in here, so
 * {@code ProfitRulesTest} checks it with real SkyBlock scenarios.
 * <p>
 * An item belongs to a <b>skill family</b> when it is one of that skill's collection items, a known drop of it, or made from one of
 * them: down its recipe (items.json, NEU-REPO) as long as one ingredient makes at least three quarters of it ("Enchanted Diamond Block"
 * &larr; Enchanted Diamond &larr; Diamond, "Perfect Jasper" &larr; Flawless Jasper + a crystal). That rule alone would take in armour,
 * minions and sacks too (Cactus Helmet = five cactus), so a made item only counts as a material when it is traded on the Bazaar.
 * <ul>
 * <li><b>Mining, Farming, Foraging</b>: only items of their own family - a strict list.</li>
 * <li><b>Fishing</b>: what a catch brings (the tracker only asks right after one), but nothing of the mining, farming or foraging family
 * and never bait.</li>
 * <li><b>Combat, Slayer</b>: mob drops are too many to list - everything except the families of the other skills.</li>
 * </ul>
 * Never anything in {@code never} (the menu, coins, potions, travel scrolls, bait, attribute shards - those have their own card).
 */
public final class ProfitRules {
	public enum Activity {
		MINING("Mining"), FARMING("Farming"), FORAGING("Foraging"), FISHING("Fishing"), COMBAT("Combat"), SLAYER("Slayer"),
		/** (2.6) Fighting in the Dwarven Mines and the Glacite Tunnels: the mob commissions (Goblin armour, Glacite Walker drops ...). */
		COMMISSIONS("Commissions");

		public final String label;

		Activity(String label) {
			this.label = label;
		}
	}

	/** The skill families (Slayer counts as Combat). */
	enum Family {
		MINING, FARMING, FORAGING, FISHING, COMBAT
	}

	private final Map<String, Family> roots = new HashMap<>();
	private final Map<Family, Set<String>> drops = new EnumMap<>(Family.class);
	private final Set<String> never = new HashSet<>(), keep = new HashSet<>();
	private final List<String> neverEnds, neverStarts;
	/** Whether an item is traded on the Bazaar (asked with the NEU id and SkyBlock's own, "INK_SACK-3" / "INK_SACK:3"). */
	private final Predicate<String> bazaar;
	private final Map<String, Family> memo = new HashMap<>();
	private static final Family NONE_MARK = null;

	public ProfitRules(Predicate<String> bazaar) {
		this.bazaar = bazaar;
		List<String> ends = List.of(), starts = List.of();
		try (InputStream in = ProfitRules.class.getResourceAsStream("/assets/skyglass/data/profit_rules.json")) {
			JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("collections").entrySet()) {
				Family f = Family.valueOf(e.getKey());
				for (JsonElement id : e.getValue().getAsJsonArray()) roots.put(id.getAsString(), f);
			}
			for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("drops").entrySet()) {
				Family f = Family.valueOf(e.getKey());
				Set<String> s = new HashSet<>();
				for (JsonElement id : e.getValue().getAsJsonArray()) {
					s.add(id.getAsString());
					roots.putIfAbsent(id.getAsString(), f);
				}
				drops.put(f, s);
			}
			for (JsonElement id : o.getAsJsonArray("never")) never.add(id.getAsString());
			for (JsonElement id : o.getAsJsonArray("keepBait")) keep.add(id.getAsString());
			ends = strings(o.getAsJsonArray("neverEnds"));
			starts = strings(o.getAsJsonArray("neverStarts"));
		} catch (Exception e) {
			// no rules: nothing is profit (better than wrong items)
		}
		neverEnds = ends;
		neverStarts = starts;
	}

	private static List<String> strings(JsonArray a) {
		List<String> out = new java.util.ArrayList<>();
		for (JsonElement e : a) out.add(e.getAsString());
		return out;
	}

	/** SkyBlock's id ("INK_SACK:3") as the item data writes it ("INK_SACK-3"). */
	static String norm(String id) {
		return id == null ? "" : id.replace(':', '-').toUpperCase(Locale.ROOT);
	}

	/** Never profit, whatever you do. */
	boolean never(String id) {
		if (keep.contains(id)) return false;
		if (never.contains(id)) return true;
		for (String e : neverEnds) if (id.endsWith(e)) return true;
		for (String s : neverStarts) if (id.startsWith(s)) return true;
		return false;
	}

	/** The skill family of an item, or null. */
	Family family(String id) {
		Family r = roots.get(id);
		if (r != null) return r;
		if (memo.containsKey(id)) return memo.get(id);
		memo.put(id, NONE_MARK); // a recipe loop ends here
		Family f = null;
		String parent = parent(id);
		if (parent != null) {
			Family pf = family(parent);
			if (pf != null && traded(id)) f = pf; // a made item counts only as a material: armour, minions, sacks are not traded there
		}
		memo.put(id, f);
		return f;
	}

	private boolean traded(String id) {
		return bazaar.test(id) || bazaar.test(id.replace('-', ':'));
	}

	/** The ingredient an item is mostly made of (three quarters at least, four or more of it), or null. */
	private static String parent(String id) {
		ForgeData.Recipe r = ForgeData.recipe(id);
		if (r == null || r.npc()) return null;
		long total = 0, most = 0;
		String best = null;
		for (ForgeData.Ing i : r.inputs()) {
			if (ForgeData.COINS.equals(i.id())) continue;
			total += i.amount();
			if (i.amount() > most) {
				most = i.amount();
				best = i.id();
			}
		}
		return best != null && most >= 4 && most * 4 >= total * 3 ? best : null;
	}

	/** Whether an item is profit of this activity. */
	public boolean fits(Activity a, String rawId) {
		if (a == null || rawId == null || rawId.isEmpty()) return false;
		String id = norm(rawId);
		if (never(id)) return false;
		Family f = family(id);
		return switch (a) {
			case MINING -> f == Family.MINING;
			case FARMING -> f == Family.FARMING;
			case FORAGING -> f == Family.FORAGING;
			case FISHING -> f != Family.MINING && f != Family.FARMING && f != Family.FORAGING;
			case COMBAT, SLAYER, COMMISSIONS -> f == null || f == Family.COMBAT || f == Family.FISHING && combatToo(id);
		};
	}

	/** Fishing materials a mob drops too (Sea creatures are mobs; Ink Sacks from squids). */
	private static boolean combatToo(String id) {
		return id.startsWith("INK_SACK") || id.contains("PRISMARINE") || id.startsWith("ENCHANTED_INK_SACK");
	}

	// ------------------------------------------------------------------------------------------------ crafting --

	/** What crafts took: from the inventory (seen leaving it in the same moment) and from the sacks (still to leave them). Ids normalised. */
	public record Crafts(Map<String, Long> fromInventory, Map<String, Long> fromSacks) {
	}

	/**
	 * The crafts in one look at the inventory ({@code deltas}: normalised id -> how many more or fewer): every item that came in whose
	 * recipe's ingredients went out with it - each ingredient either left the inventory in full for as many as came in, or was not in the
	 * inventory at all (then it came out of the sacks). At least one must have left the inventory, or it was a pickup, not a craft. The
	 * forge takes hours and is never a craft of the moment; a recipe bought from an NPC neither.
	 */
	public static Crafts crafts(Map<String, Long> deltas) {
		Map<String, Long> inv = new HashMap<>(), sacks = new HashMap<>();
		for (Map.Entry<String, Long> d : deltas.entrySet()) {
			long got = d.getValue();
			if (got <= 0) continue;
			ForgeData.Recipe r = ForgeData.recipe(d.getKey());
			if (r == null || r.npc() || r.forge()) continue;
			long times = got / Math.max(1, r.count());
			if (times <= 0) continue;
			boolean all = true, any = false;
			for (ForgeData.Ing i : r.inputs()) {
				if (ForgeData.COINS.equals(i.id())) continue;
				Long out = deltas.get(i.id());
				if (out != null && out <= -i.amount() * times) any = true;
				else if (out != null) all = false;
			}
			if (!any || !all) continue;
			for (ForgeData.Ing i : r.inputs()) {
				if (ForgeData.COINS.equals(i.id())) continue;
				(deltas.containsKey(i.id()) ? inv : sacks).merge(i.id(), i.amount() * times, Long::sum);
			}
		}
		return new Crafts(inv, sacks);
	}

	/**
	 * What of the items in one "[Sacks]" message became others in it: normalised id -> how many. The gemstone sack presses 80 Rough into a
	 * Flawed by itself, a supercraft takes from the sacks and can put back into them. {@code in} and {@code out} are all that came in and went
	 * out (one item can be in both: mined, and pressed). As many as both sides allow; what else went out was taken, used or sold. Only where
	 * many become few: a block taken apart is no press.
	 */
	public static Map<String, Long> pressed(Map<String, Long> in, Map<String, Long> out) {
		Map<String, Long> left = new HashMap<>(out), used = new HashMap<>();
		for (Map.Entry<String, Long> e : in.entrySet()) {
			ForgeData.Recipe r = ForgeData.recipe(e.getKey());
			if (r == null || r.npc() || r.forge()) continue;
			long times = e.getValue() / Math.max(1, r.count()), many = 0;
			for (ForgeData.Ing i : r.inputs()) {
				if (ForgeData.COINS.equals(i.id())) continue;
				many += i.amount();
				times = Math.min(times, left.getOrDefault(i.id(), 0L) / i.amount());
			}
			if (times <= 0 || many < 4L * r.count()) continue;
			for (ForgeData.Ing i : r.inputs()) {
				if (ForgeData.COINS.equals(i.id())) continue;
				left.merge(i.id(), -i.amount() * times, Long::sum);
				used.merge(i.id(), i.amount() * times, Long::sum);
			}
		}
		return used;
	}
}
