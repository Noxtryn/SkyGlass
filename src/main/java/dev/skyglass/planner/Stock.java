package dev.skyglass.planner;

import dev.skyglass.data.PageData;
import dev.skyglass.data.PageStore;
import dev.skyglass.data.Sacks;
import dev.skyglass.data.SbKey;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * What SkyGlass can see you have, by SkyBlock id: the sacks (as read when a sack was opened, kept up to date by the "[Sacks]" messages),
 * your inventory (armor included) and the storage pages it has seen (Ender Chest and backpacks). Counted at most every two seconds, only
 * while something asks (the dashboard, the "Today" card); the Bazaar is never involved (Ironman).
 */
public final class Stock {
	private Stock() {
	}

	private static final Pattern GEM = Pattern.compile("^(rough|flawed|fine|flawless|perfect) (\\w+) gemstones?$");
	private static Map<String, Long> seen = Map.of();
	private static long at;
	private static int hash;
	private static int version;
	private static int pages;
	private static boolean sacks;

	/** Everything seen, by id. */
	public static Map<String, Long> seen() {
		refresh();
		return seen;
	}

	public static long seen(String id) {
		Long n = seen().get(id);
		return n == null ? 0 : n;
	}

	/** Goes up whenever the counts change: plans are only worked out again then. */
	public static int version() {
		refresh();
		return version;
	}

	/**
	 * (1.57.1) What your sacks hold of an item as SkyGlass last saw them (a sack opened, kept up to date by the "[Sacks]" messages), or
	 * null when no sack line of it was seen yet. Worked out when asked (a key press), not kept.
	 */
	public static Long inSacks(String id) {
		Long n = null;
		for (Map.Entry<String, Long> e : Sacks.stored().entrySet()) {
			if (!id.equals(idOfName(e.getKey()))) continue;
			n = (n == null ? 0 : n) + Math.max(0, e.getValue() == null ? 0 : e.getValue());
		}
		return n;
	}

	/** (1.57.1) How many of an item are in your inventory right now (the 36 slots; what you wear does not count). */
	public static long inInventory(String id) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return 0;
		long n = 0;
		for (int i = 0; i < 36; i++) {
			ItemStack s = mc.player.getInventory().getItem(i);
			if (!s.isEmpty() && id.equals(SbKey.idOf(s))) n += s.getCount();
		}
		return n;
	}

	/**
	 * (1.58) Where an item lies, in one line: "sacks 1,240 · inventory 5 · backpack 3: 64 · ender chest 2: 12" - "" when SkyGlass sees
	 * none of it. Worked out when asked (an item is shown in the recipe view), not kept.
	 */
	public static String where(String id) {
		if (id == null || id.isEmpty()) return "";
		StringBuilder b = new StringBuilder();
		Long sack = inSacks(id);
		if (sack != null && sack > 0) part(b, "sacks", sack);
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			Inventory inv = mc.player.getInventory();
			long n = 0;
			for (int i = 0; i < inv.getContainerSize(); i++) {
				ItemStack s = inv.getItem(i);
				if (!s.isEmpty() && id.equals(SbKey.idOf(s))) n += s.getCount();
			}
			if (n > 0) part(b, "inventory", n);
		}
		PageStore.get().ensureLoaded();
		java.util.TreeMap<String, Long> pagesWith = new java.util.TreeMap<>(java.util.Comparator.comparing((String k) -> k.substring(0, 3)).thenComparingInt(k -> number(k)));
		for (Map.Entry<String, PageData> e : PageStore.get().all().entrySet()) {
			String k = e.getKey();
			if (!k.startsWith("ec:") && !k.startsWith("bp:")) continue;
			PageData d = e.getValue();
			if (d == null || d.stacks == null) continue;
			long n = 0;
			for (ItemStack s : d.stacks) if (s != null && !s.isEmpty() && id.equals(SbKey.idOf(s))) n += s.getCount();
			if (n > 0) pagesWith.put(k, n);
		}
		for (Map.Entry<String, Long> e : pagesWith.entrySet()) part(b, (e.getKey().startsWith("ec:") ? "ender chest " : "backpack ") + e.getKey().substring(3) + ":", e.getValue());
		return b.toString();
	}

	private static int number(String key) {
		try {
			return Integer.parseInt(key.substring(3).trim());
		} catch (NumberFormatException e) {
			return Integer.MAX_VALUE;
		}
	}

	private static void part(StringBuilder b, String label, long n) {
		if (!b.isEmpty()) b.append(" · ");
		b.append(label).append(' ').append(String.format(Locale.ROOT, "%,d", n));
	}

	private static java.util.Set<String> makeable = java.util.Set.of();
	private static int makeableFor = -1;

	/**
	 * (1.58) Every item you can make right now from what SkyGlass sees (sacks, storage pages, inventory): forge and crafting recipes whose
	 * ingredients are all there; coins are not counted, what an NPC sells is not "made". Worked out again only when the counts change.
	 */
	public static java.util.Set<String> makeable() {
		int v = version();
		if (v == makeableFor) return makeable;
		makeableFor = v;
		Map<String, Long> have = seen;
		java.util.Set<String> out = new java.util.HashSet<>();
		for (String t : ForgeData.targets()) {
			ForgeData.Recipe r = ForgeData.recipe(t);
			if (r == null || r.npc()) continue;
			boolean ok = true, any = false;
			for (ForgeData.Ing i : r.inputs()) {
				if (ForgeData.COINS.equals(i.id())) continue;
				any = true;
				long need = 0; // an ingredient in several places of the recipe counts with their sum
				for (ForgeData.Ing x : r.inputs()) if (x.id().equals(i.id())) need += x.amount();
				Long n = have.get(i.id());
				if (n == null || n < need) {
					ok = false;
					break;
				}
			}
			if (ok && any) out.add(t);
		}
		makeable = out;
		return out;
	}

	/** Where the numbers come from, for a small line ("sacks · 12 storage pages · inventory"). */
	public static String sources() {
		refresh();
		return (sacks ? "sacks · " : "no sack read yet · ") + pages + " storage page" + (pages == 1 ? "" : "s") + " · inventory";
	}

	private static void refresh() {
		long now = System.currentTimeMillis();
		if (now - at < 2000) return;
		at = now;
		Map<String, Long> m = new HashMap<>();
		Map<String, Long> stored = Sacks.stored();
		sacks = !stored.isEmpty();
		for (Map.Entry<String, Long> e : stored.entrySet()) {
			if (e.getValue() == null || e.getValue() <= 0) continue;
			String id = idOfName(e.getKey());
			if (id != null) m.merge(id, e.getValue(), Long::sum);
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			Inventory inv = mc.player.getInventory();
			for (int i = 0; i < inv.getContainerSize(); i++) add(m, inv.getItem(i));
		}
		int n = 0;
		PageStore.get().ensureLoaded(); // the saved pages of this account (once per login)
		for (Map.Entry<String, PageData> e : PageStore.get().all().entrySet()) {
			String k = e.getKey();
			if (!k.startsWith("ec:") && !k.startsWith("bp:")) continue; // Ender Chest pages and backpacks; not the wardrobe or sets
			PageData d = e.getValue();
			if (d == null || d.stacks == null) continue;
			n++;
			for (ItemStack s : d.stacks) add(m, s);
		}
		pages = n;
		int h = m.hashCode();
		if (h != hash || seen.size() != m.size()) {
			hash = h;
			seen = Map.copyOf(m);
			version++;
		}
	}

	private static void add(Map<String, Long> m, ItemStack s) {
		if (s == null || s.isEmpty()) return;
		String id = SbKey.idOf(s);
		if (id.isEmpty()) return;
		m.merge(id, (long) s.getCount(), Long::sum);
	}

	/** The id of what a sack line names: the planner's own items first, gemstones by their rule, else the sack's own lookup. */
	public static String idOfName(String name) {
		String id = ForgeData.idOf(name);
		if (id != null) return id;
		Matcher g = GEM.matcher(name.strip().toLowerCase(Locale.ROOT));
		if (g.matches()) return (g.group(1) + "_" + g.group(2) + "_gem").toUpperCase(Locale.ROOT);
		return Sacks.idFor(name);
	}
}
