package dev.skyglass.inventory;

import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.Prices;
import dev.skyglass.data.Rarity;
import dev.skyglass.data.SbKey;
import dev.skyglass.planner.ForgeData;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Accessory Power (called Magical Power until 2026) for the Accessory Bag (1.54). Every page of the bag you open is remembered; beside the
 * bag {@link AccessoryPanel} shows the total, the accessories you do not have yet (one per family, the most power first), the next tier of
 * the ones you have, and what a Recombobulator would add to each. Only the best accessory of a family counts, the Hegemony Artifact counts
 * twice. Ironman-friendly: nothing is priced or bought - a click shows the recipe with what you have. The table of accessories (rarity,
 * family, tier) is the NotEnoughUpdates-REPO's (MIT, built by tools/neu_accessories.py); Hypixel's item list, when it is loaded, adds new
 * accessories and leaves out removed ones.
 */
public final class Accessories {
	private Accessories() {
	}

	/** One accessory of the table: its rarity without a Recombobulator, its family (the id of its lowest tier), its tier (0 = lowest). */
	record Acc(String id, Rarity rarity, String family, int tier, boolean hidden) {
	}

	/** One accessory in your bag: its rarity now and whether a Recombobulator was used on it. */
	record Owned(String id, Rarity rarity, boolean recomb) {
	}

	/** A line of the panel: the item, a second line, how much Accessory Power it adds, the colour of its name. */
	record Row(String id, String name, String sub, int gain, int rgb) {
	}

	/** What the panel shows. {@code pagesLeft}: bag pages that were not opened yet. */
	record Summary(int total, int owned, int counted, List<Row> missing, List<Row> upgrades, List<Row> recomb, int recombAll, List<Integer> pagesLeft,
			boolean abicase) {
	}

	private static final Pattern TITLE = Pattern.compile("^(?:\\((\\d+)/(\\d+)\\) )?Accessory Bag(?: \\((\\d+)/(\\d+)\\))?$");
	private static final String HEGEMONY = "HEGEMONY_ARTIFACT";

	private static Map<String, Acc> table;
	private static Map<String, List<Acc>> families;
	/** Accessories from Hypixel's item list (id -> rarity), set on the download thread. */
	private static volatile Map<String, String> live = Map.of();
	/** Counts up whenever a bag page changes, so the summary is worked out again. */
	private static int version;
	private static Summary cached;
	private static int cachedVersion = -1;
	private static long pricedAt;
	private static Map<String, String> cachedLive;
	private static Map<String, String> cachedNames;

	public static void init() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof ContainerScreen cs)) return;
			Matcher m = TITLE.matcher(dev.skyglass.util.Rx.noCodes(screen.getTitle().getString()).strip());
			if (!m.matches()) return;
			String pageText = m.group(1) != null ? m.group(1) : m.group(3);
			String pagesText = m.group(2) != null ? m.group(2) : m.group(4);
			int page = pageText == null ? 1 : Integer.parseInt(pageText);
			int pages = pagesText == null ? 1 : Integer.parseInt(pagesText);
			AccessoryPanel panel = new AccessoryPanel();
			int[] state = {Integer.MIN_VALUE};
			long[] readAt = {0};
			dev.skyglass.gui.UnderTooltip.register(screen, (s, g, mx, my, pt) -> {
				if (!GlassConfig.get().accessoryHelper || mc.player == null) return;
				long now = System.currentTimeMillis();
				int st = cs.getMenu().getStateId();
				if (st != state[0] || now - readAt[0] > 1000) { // the page, again when it changed (and once a second)
					state[0] = st;
					readAt[0] = now;
					read(mc, cs, page, pages);
				}
				panel.draw(g, mc.font, s, mx, my);
			});
			ScreenMouseEvents.allowMouseClick(screen).register((s, e) -> !GlassConfig.get().accessoryHelper || !panel.clicked(s, e.x(), e.y()));
			ScreenMouseEvents.allowMouseScroll(screen).register((s, mx, my, sx, sy) -> !GlassConfig.get().accessoryHelper || !panel.scrolled(mx, my, sy));
		});
	}

	// ------------------------------------------------------------------------------------------------ the table

	private static synchronized void load() {
		if (table != null) return;
		Map<String, Acc> t = new HashMap<>();
		try (InputStream raw = Accessories.class.getResourceAsStream("/assets/skyglass/data/accessories.tsv")) {
			if (raw != null) {
				BufferedReader r = new BufferedReader(new InputStreamReader(raw, StandardCharsets.UTF_8));
				String line;
				while ((line = r.readLine()) != null) {
					String[] p = line.split("\t", -1);
					if (p.length < 5) continue;
					Rarity rar = rarity(p[1]);
					if (rar == null) continue;
					t.put(p[0], new Acc(p[0], rar, p[2], Integer.parseInt(p[3]), p[4].equals("x")));
				}
			}
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Accessories could not be read: {}", e.toString());
		}
		Map<String, List<Acc>> f = new HashMap<>();
		for (Acc a : t.values()) f.computeIfAbsent(a.family(), k -> new ArrayList<>()).add(a);
		for (List<Acc> l : f.values()) l.sort(Comparator.comparingInt(Acc::tier));
		families = f;
		table = t;
	}

	private static Rarity rarity(String s) {
		try {
			return Rarity.valueOf(s.strip().toUpperCase(Locale.ROOT).replace(' ', '_'));
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	/** Hypixel's item list was loaded: its accessories (id -> rarity, e.g. "LEGENDARY"). Called on the download thread. */
	public static void learn(Map<String, String> accessories) {
		if (accessories != null && !accessories.isEmpty()) live = Map.copyOf(accessories);
	}

	public static boolean isAccessoryId(String id) {
		load();
		return live.containsKey(id) || table.containsKey(id);
	}

	/** Accessory Power for a rarity (the wiki's table: Common 3 ... Mythic 22, Divine 28); the Hegemony Artifact counts twice. */
	static int power(Rarity r, String id) {
		int p = switch (r) {
			case COMMON, SPECIAL -> 3;
			case UNCOMMON, VERY_SPECIAL -> 5;
			case RARE -> 8;
			case EPIC -> 12;
			case LEGENDARY -> 16;
			case MYTHIC, ADMIN -> 22;
			case DIVINE, SUPREME -> 28;
			case ULTIMATE -> 1;
		};
		return HEGEMONY.equals(id) ? p * 2 : p;
	}

	private static int power(Owned o) {
		return power(o.rarity(), o.id());
	}

	/** The rarity a Recombobulator makes of this one, or null. */
	static Rarity up(Rarity r) {
		return switch (r) {
			case COMMON -> Rarity.UNCOMMON;
			case UNCOMMON -> Rarity.RARE;
			case RARE -> Rarity.EPIC;
			case EPIC -> Rarity.LEGENDARY;
			case LEGENDARY -> Rarity.MYTHIC;
			case MYTHIC -> Rarity.DIVINE;
			case SPECIAL -> Rarity.VERY_SPECIAL;
			default -> null;
		};
	}

	// ------------------------------------------------------------------------------------------------ reading the bag

	/** The accessories on this page of the bag, kept by page; pages beyond the last one are dropped (the bag got smaller). */
	private static void read(Minecraft mc, ContainerScreen cs, int page, int pages) {
		Map<String, String> found = new LinkedHashMap<>();
		boolean any = false;
		for (Slot sl : cs.getMenu().slots) {
			if (sl.container == mc.player.getInventory() || !sl.hasItem()) continue;
			any = true;
			ItemStack st = sl.getItem();
			String id = SbKey.idOf(st);
			if (id.isEmpty() || !accessory(st)) continue;
			Rarity r = Rarity.of(st);
			if (r == null) continue;
			CompoundTag data = SbKey.data(st);
			boolean recomb = data != null && data.getIntOr("rarity_upgrades", 0) > 0;
			found.put(id, r.name() + (recomb ? "+" : ""));
		}
		if (!any) return; // the menu's items have not arrived yet
		GlassConfig c = GlassConfig.get();
		String key = Integer.toString(page);
		boolean changed = !found.equals(c.accessoryBag.get(key)) || c.accessoryPages != pages;
		if (c.accessoryBag.keySet().removeIf(k -> {
			try {
				return Integer.parseInt(k) > pages;
			} catch (NumberFormatException e) {
				return true;
			}
		})) changed = true;
		if (!changed) return;
		c.accessoryBag.put(key, found);
		c.accessoryPages = pages;
		version++;
		GlassConfig.save();
	}

	/**
	 * An item whose rarity line says ACCESSORY (or HATCESSORY). 4.39: in the bag Hypixel writes "Left-click to remove!" under it, so the
	 * rarity line is one of the last few, not the very last (every accessory counted as missing and the power as 0).
	 */
	private static boolean accessory(ItemStack st) {
		return accessory(ItemUtil.lore(st));
	}

	static boolean accessory(List<String> lore) {
		int looked = 0;
		for (int i = lore.size() - 1; i >= 0 && looked < 4; i--) {
			String l = lore.get(i).strip();
			if (l.isEmpty()) continue;
			if (l.contains("ACCESSORY")) return true;
			looked++;
		}
		return false;
	}

	// ------------------------------------------------------------------------------------------------ the summary

	/** Everything the panel shows; worked out again only when the bag, Hypixel's item list or its names changed. */
	static Summary summary() {
		Map<String, String> lv = live, names = Prices.names();
		if (cached != null && cachedVersion == version && cachedLive == lv && cachedNames == names && System.currentTimeMillis() - pricedAt < 30_000) return cached;
		pricedAt = System.currentTimeMillis();
		load();
		GlassConfig c = GlassConfig.get();
		// every family: the table's, and accessories that only Hypixel's list knows (new ones) on their own
		Map<String, List<Acc>> fams = new HashMap<>(families);
		Map<String, Acc> all = new HashMap<>(table);
		for (Map.Entry<String, String> e : lv.entrySet()) {
			if (all.containsKey(e.getKey())) continue;
			Rarity r = rarity(e.getValue());
			if (r == null) continue;
			Acc a = new Acc(e.getKey(), r, e.getKey(), 0, false);
			all.put(a.id(), a);
			fams.put(a.id(), List.of(a));
		}
		// what you have: every page's accessories, the best of each family
		Map<String, Owned> owned = new HashMap<>();
		for (Map<String, String> p : c.accessoryBag.values()) {
			for (Map.Entry<String, String> e : p.entrySet()) {
				String v = e.getValue();
				boolean recomb = v.endsWith("+");
				Rarity r = rarity(recomb ? v.substring(0, v.length() - 1) : v);
				if (r != null) owned.put(e.getKey(), new Owned(e.getKey(), r, recomb));
			}
		}
		Map<String, Owned> best = new HashMap<>();
		for (Owned o : owned.values()) {
			Acc a = all.get(o.id());
			String fam = a == null ? o.id() : a.family();
			Owned b = best.get(fam);
			if (b == null || power(o) > power(b) || (power(o) == power(b) && tier(all, o.id()) > tier(all, b.id()))) best.put(fam, o);
		}
		int total = 0;
		for (Owned b : best.values()) total += power(b);
		// missing: one row per family you have nothing of - its first tier you can get, and how far the family goes
		List<Row> missing = new ArrayList<>();
		for (Map.Entry<String, List<Acc>> f : fams.entrySet()) {
			if (best.containsKey(f.getKey())) continue;
			Acc first = null;
			int top = 0;
			for (Acc a : f.getValue()) {
				if (a.hidden() || (!names.isEmpty() && !names.containsKey(a.id()))) continue; // never suggested, or no longer in the game
				if (first == null || value(a.id(), power(a.rarity(), a.id())) < value(first.id(), power(first.rarity(), first.id()))) first = a;
				top = Math.max(top, power(a.rarity(), a.id()));
			}
			if (first == null) continue;
			int gain = power(first.rarity(), first.id());
			String how = how(first.id());
			missing.add(new Row(first.id(), name(first.id()), join(economy(first.id(), gain), how.isEmpty() ? "Obtain method unavailable" : how), gain, first.rarity().rgb));
		}
		// upgrades: the next tier of a family you have that adds something
		List<Row> upgrades = new ArrayList<>();
		for (Owned b : best.values()) {
			Acc a = all.get(b.id());
			if (a == null) continue;
			for (Acc n : fams.getOrDefault(a.family(), List.of())) {
				if (n.tier() <= a.tier() || n.hidden()) continue;
				int gain = power(n.rarity(), n.id()) - power(b);
				if (gain <= 0) continue;
				upgrades.add(new Row(n.id(), name(n.id()), join("from " + name(b.id()), how(n.id())), gain, n.rarity().rgb));
				break;
			}
		}
		// a Recombobulator on each that has none
		List<Row> recomb = new ArrayList<>();
		int recombAll = 0;
		for (Owned b : best.values()) {
			Rarity to = b.recomb() ? null : up(b.rarity());
			if (to == null) continue;
			int gain = power(to, b.id()) - power(b);
			if (gain <= 0) continue;
			recomb.add(new Row(b.id(), name(b.id()), word(b.rarity()) + " → " + word(to), gain, b.rarity().rgb));
			recombAll += gain;
		}
		Comparator<Row> order = Comparator.comparingDouble((Row r) -> value(r.id(), r.gain())).thenComparing(Comparator.comparingInt(Row::gain).reversed()).thenComparing(Row::name, String.CASE_INSENSITIVE_ORDER);
		missing.sort(order);
		upgrades.sort(order);
		recomb.sort(order);
		List<Integer> left = new ArrayList<>();
		TreeSet<String> seen = new TreeSet<>(c.accessoryBag.keySet());
		for (int p = 1; p <= c.accessoryPages; p++) if (!seen.contains(Integer.toString(p))) left.add(p);
		cachedBest = best;
		cachedAll = all;
		boolean abicase = owned.keySet().stream().anyMatch(id -> id.startsWith("ABICASE"));
		cached = new Summary(total, owned.size(), best.size(), List.copyOf(missing), List.copyOf(upgrades), List.copyOf(recomb), recombAll, List.copyOf(left), abicase);
		cachedVersion = version;
		cachedLive = lv;
		cachedNames = names;
		return cached;
	}

	/** The best accessory you own of each family and every accessory known, as the last summary found them (for {@link #status}). */
	private static Map<String, Owned> cachedBest = Map.of();
	private static Map<String, Acc> cachedAll = Map.of();

	/** What an accessory is to your bag: {@code kind} 0 = you have it, 1 = it would add Accessory Power, 2 = you own a better one. */
	public record Status(String text, int kind) {
	}

	/**
	 * For an accessory's tooltip, wherever you see it (1.56.11): "missing · +12 AP", "upgrade of your Speed Ring · +3 AP", "you own a
	 * better one", "in your bag". Null for other items, before a page of the bag was read, and for your best one inside the bag itself.
	 */
	public static Status status(String id, boolean inBag) {
		if (id == null || GlassConfig.get().accessoryBag.isEmpty()) return null;
		summary(); // worked out again only when the bag or the item list changed
		Acc a = cachedAll.get(id);
		if (a == null) return null;
		Owned b = cachedBest.get(a.family());
		if (b == null) return new Status("missing · +" + power(a.rarity(), id) + " AP", 1);
		if (b.id().equals(id)) return inBag ? null : new Status("in your bag", 0);
		if (a.tier() > tier(cachedAll, b.id())) {
			int gain = power(a.rarity(), id) - power(b);
			return new Status("upgrade of your " + name(b.id()) + (gain > 0 ? " · +" + gain + " AP" : ""), 1);
		}
		return new Status("you own a better one", 2);
	}

	/** The ids of everything in your Accessory Bag, as its pages showed it last; empty before the bag was opened (24.12.2026, the coach). */
	public static java.util.Set<String> bagIds() {
		java.util.Set<String> out = new java.util.HashSet<>();
		for (Map<String, String> page : GlassConfig.get().accessoryBag.values()) out.addAll(page.keySet());
		return out;
	}

	/** The next accessories worth getting, the best first (24.12.2026, the coach): {id, name, how, Accessory Power it adds}. Empty before the bag was opened. */
	public static List<Object[]> next(int max) {
		if (GlassConfig.get().accessoryBag.isEmpty()) return List.of();
		Summary s = summary();
		List<Object[]> out = new ArrayList<>();
		for (List<Row> rows : List.of(s.upgrades(), s.missing())) {
			int n = 0;
			for (Row r : rows) {
				if (n++ >= max) break;
				out.add(new Object[] {r.id(), r.name(), r.sub(), r.gain()});
			}
		}
		return out;
	}

	/** Counts up whenever a page of the bag was read anew (what an accessory counts with may have changed). */
	public static int version() {
		return version;
	}

	/**
	 * The Accessory Power this accessory counts with (by the rarity it shows): 0 when you own a better one of its family, -1 when the
	 * item is no accessory. For the number on its slot in the bag (1.56.13).
	 */
	public static int powerOf(ItemStack st) {
		if (st.isEmpty() || !accessory(st)) return -1;
		Rarity r = Rarity.of(st);
		String id = dev.skyglass.data.SbKey.idOf(st);
		if (r == null || id.isEmpty()) return -1;
		summary();
		Acc a = cachedAll.get(id);
		Owned b = a == null ? null : cachedBest.get(a.family());
		return b != null && !b.id().equals(id) ? 0 : power(r, id);
	}

	/** Coins per point of Accessory Power. Without BIN prices (Ironman) all count the same, so the list goes by the power it adds. */
	private static double value(String id, int gain) {
		if (!dev.skyglass.config.GlassConfig.get().priceBin) return Double.POSITIVE_INFINITY;
		Double price = Prices.bin(id);
		return price != null && price > 0 && gain > 0 ? price / gain : Double.POSITIVE_INFINITY;
	}

	private static String economy(String id, int gain) {
		if (!dev.skyglass.config.GlassConfig.get().priceBin) return "up to +" + gain + " power";
		Double price = Prices.bin(id);
		return price == null || price <= 0 ? "No BIN listing" : String.format(Locale.ROOT, "BIN %,.0f  -  %,.0f coins/AP", price, price / gain);
	}

	private static int tier(Map<String, Acc> all, String id) {
		Acc a = all.get(id);
		return a == null ? 0 : a.tier();
	}

	/** How you get it, in two words: "Forge · 2h", "Crafting table", "NPC shop" - or nothing when the data has no recipe. */
	private static String how(String id) {
		ForgeData.Recipe r = ForgeData.recipe(id);
		if (r == null) return "";
		return r.forge() ? "Forge · " + RecipeView.time(r.seconds()) : r.npc() ? "NPC shop" : "Crafting table";
	}

	static String name(String id) {
		String n = ForgeData.name(id);
		if (n != null && !n.isBlank() && !n.equals(id)) return n;
		String p = Prices.names().get(id);
		return p != null ? p : n;
	}

	private static String join(String a, String b) {
		return a.isEmpty() ? b : b.isEmpty() ? a : a + " · " + b;
	}

	/** "VERY_SPECIAL" -> "Very Special". */
	static String word(Rarity r) {
		StringBuilder b = new StringBuilder();
		for (String w : r.name().toLowerCase(Locale.ROOT).split("_")) {
			if (!b.isEmpty()) b.append(' ');
			b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
		}
		return b.toString();
	}
}
