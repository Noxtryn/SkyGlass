package dev.skyglass.garden;

import dev.skyglass.planner.ForgeData;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * What a compacted crop is made of (6.12.2026): an Enchanted Bread is 60 Wheat, a Tightly-Tied Hay Bale a great many - worked out from the
 * recipes SkyGlass ships (NEU-REPO, MIT), once per item. For "how long would I farm that" on a visitor's offer.
 */
final class CropForms {
	private CropForms() {
	}

	/** {@code per}: the crops one item takes. */
	record Form(Crop crop, double per) {
	}

	private static final Form NONE = new Form(null, 0);
	private static final Map<String, Form> MEMO = new HashMap<>();

	private static Form base(String id) {
		String n = id.replace('-', ':');
		for (Crop c : Crop.values()) if (c.item().equals(n)) return new Form(c, 1);
		return n.equals("BROWN_MUSHROOM") ? new Form(Crop.MUSHROOM, 1) : null;
	}

	/** The crop an item is made of and how many of it, or null when it is not made of one crop alone. */
	static Form of(String id) {
		if (id == null) return null;
		Form f = derive(id, new HashSet<>(), 0);
		return f == NONE ? null : f;
	}

	private static Form derive(String id, Set<String> busy, int depth) {
		Form known = MEMO.get(id);
		if (known == null) known = base(id);
		if (known != null) {
			MEMO.put(id, known);
			return known;
		}
		if (depth > 6 || !busy.add(id)) return NONE;
		Form out = NONE;
		ForgeData.Recipe r = ForgeData.recipe(id);
		if (r != null && !r.npc() && !r.forge() && r.count() > 0 && !r.inputs().isEmpty()) {
			Crop crop = null;
			double sum = 0;
			for (ForgeData.Ing i : r.inputs()) {
				Form each = ForgeData.COINS.equals(i.id()) ? NONE : derive(i.id(), busy, depth + 1);
				if (each == NONE || crop != null && crop != each.crop()) { // something else in it: not a compacted crop
					crop = null;
					break;
				}
				crop = each.crop();
				sum += each.per() * i.amount();
			}
			if (crop != null) out = new Form(crop, sum / r.count());
		}
		busy.remove(id);
		MEMO.put(id, out);
		return out;
	}

	/** "12m" - how long you would farm {@code count} of an item at the last rate you farmed its crop with; "" when that is not known. */
	static String time(String id, long count) {
		Form f = of(id);
		long rate = f == null ? 0 : CropCounts.rate(f.crop());
		if (rate <= 0 || count <= 0) return "";
		long ms = CropCounts.time(Math.round(count * f.per()), rate);
		return ms < 60_000 ? "1m" : dev.skyglass.board.Rates.duration(ms / 60_000 * 60_000).replace(" 0s", "");
	}
}
