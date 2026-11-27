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

	/** Where the numbers come from, for a small line ("sacks · 12 storage pages · inventory"). */
	public static String sources() {
		refresh();
		return (sacks ? "sacks · " : "no sack read yet · ") + pages + " storage page" + (pages == 1 ? "" : "s") + " · inventory";
	}

	/** Counts again right away (after a goal or the "have" numbers changed, the next look should not wait). */
	public static void invalidate() {
		at = 0;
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
	static String idOfName(String name) {
		String id = ForgeData.idOf(name);
		if (id != null) return id;
		Matcher g = GEM.matcher(name.strip().toLowerCase(Locale.ROOT));
		if (g.matches()) return (g.group(1) + "_" + g.group(2) + "_gem").toUpperCase(Locale.ROOT);
		return Sacks.idFor(name);
	}
}
