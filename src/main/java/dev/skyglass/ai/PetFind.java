package dev.skyglass.ai;

import dev.skyglass.data.PageData;
import dev.skyglass.data.PageStore;
import dev.skyglass.data.Sacks;
import dev.skyglass.data.SbKey;
import dev.skyglass.planner.Stock;
import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Where an item lies, for the Agent Pet (AI 10.4, 30.11.2026, the owner: "hey glassy lege mir mein figstone splitter aus der storage ins
 * inventar"). Looks through what SkyGlass already knows - the inventory, the storage pages it has seen (Ender Chest and backpacks) and
 * the sacks - by name, with small typos forgiven ("figstone spliter"). It only finds; the pet then opens that page with the item marked
 * or sends one {@code /gfs}. Moving an item stays the player's click. Worked out when asked, nothing kept.
 */
public final class PetFind {
	private PetFind() {
	}

	/** Where: "inventory", "ec" / "bp" with the page number, or "sacks" (with the SkyBlock id for /gfs). */
	public record Spot(String where, int page, String name, String id, long count) {
	}

	/** The best place for {@code words}; {@code from} = "storage", "sacks" or "" (anywhere; the inventory first, then sacks, then storage). */
	public static Spot find(String words, String from) {
		String q = norm(words);
		if (q.length() < 3) return null;
		Minecraft mc = Minecraft.getInstance();
		Best best = new Best();
		if (from.isEmpty() && mc.player != null) {
			Inventory inv = mc.player.getInventory();
			for (int i = 0; i < inv.getContainerSize(); i++) {
				ItemStack s = inv.getItem(i);
				if (!s.isEmpty()) best.offer(q, s.getHoverName().getString(), "inventory", 0, SbKey.idOf(s), s.getCount(), 3);
			}
		}
		if (!from.equals("storage")) {
			for (Map.Entry<String, Long> e : Sacks.stored().entrySet()) {
				if (e.getValue() == null || e.getValue() <= 0) continue;
				String id = Stock.idOfName(e.getKey());
				if (id != null) best.offer(q, e.getKey(), "sacks", 0, id, e.getValue(), 2);
			}
		}
		if (!from.equals("sacks")) {
			PageStore.get().ensureLoaded();
			for (Map.Entry<String, PageData> e : PageStore.get().all().entrySet()) {
				String k = e.getKey();
				if (!k.startsWith("ec:") && !k.startsWith("bp:")) continue;
				PageData d = e.getValue();
				if (d == null || d.stacks == null) continue;
				int page;
				try {
					page = Integer.parseInt(k.substring(3).trim());
				} catch (NumberFormatException ex) {
					continue;
				}
				for (ItemStack s : d.stacks) {
					if (s != null && !s.isEmpty()) best.offer(q, s.getHoverName().getString(), k.substring(0, 2), page, SbKey.idOf(s), s.getCount(), 1);
				}
			}
		}
		return best.spot;
	}

	private static final class Best {
		Spot spot;
		int score = Integer.MIN_VALUE;

		void offer(String q, String name, String where, int page, String id, long count, int prefer) {
			int m = match(q, norm(name));
			if (m <= 0) return;
			int s = m * 10 + prefer;
			if (s > score) {
				score = s;
				spot = new Spot(where, page, strip(name), id, count);
			}
		}
	}

	/**
	 * How well the player's words fit an item name (both {@link #norm}ed): 0 = not at all, 3 = the same, 2 = every word is in the name
	 * ("splitter" in "heroic figstone splitter"), 1 = close enough with a small typo in a word. Pure (tests).
	 */
	static int match(String q, String name) {
		if (q.isEmpty() || name.isEmpty()) return 0;
		if (name.equals(q)) return 3;
		String[] words = q.split(" ");
		boolean all = true;
		for (String w : words) if (!(" " + name + " ").contains(" " + w)) all = false;
		if (all) return 2;
		String[] parts = name.split(" ");
		for (String w : words) {
			boolean near = false;
			for (String p : parts) {
				if (p.startsWith(w) || w.length() >= 4 && distance(w, p) <= (w.length() >= 8 ? 2 : 1)) {
					near = true;
					break;
				}
			}
			if (!near) return 0;
		}
		return 1;
	}

	/** Lower case, no colour codes, no accents ("ä" → "a"), only letters, digits and single spaces. Pure (tests). */
	static String norm(String s) {
		String t = strip(s).toLowerCase(Locale.ROOT).replace("ß", "ss");
		t = Normalizer.normalize(t, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
		return t.replaceAll("[^a-z0-9]+", " ").strip();
	}

	private static String strip(String s) {
		return s == null ? "" : dev.skyglass.util.Rx.noCodes(s).strip();
	}

	/** Levenshtein distance (short words only). */
	static int distance(String a, String b) {
		if (Math.abs(a.length() - b.length()) > 2) return 99;
		int[] prev = new int[b.length() + 1], cur = new int[b.length() + 1];
		for (int j = 0; j <= b.length(); j++) prev[j] = j;
		for (int i = 1; i <= a.length(); i++) {
			cur[0] = i;
			for (int j = 1; j <= b.length(); j++) {
				int c = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
				cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + c);
			}
			int[] t = prev;
			prev = cur;
			cur = t;
		}
		return prev[b.length()];
	}
}
