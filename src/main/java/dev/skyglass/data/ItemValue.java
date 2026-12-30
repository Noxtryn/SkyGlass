package dev.skyglass.data;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;

/**
 * What an item is roughly worth with everything that was put on it: the plain item (lowest BIN, else Bazaar, else NPC) plus its enchantment
 * books, hot potato and fuming potato books, recombobulator, art of war, etherwarp, drill parts, ability scrolls, wood singularity, mana
 * disintegrators, transmission tuners, book of stats, polarvoid books, farming for dummies, dye and skin. Upgrades are counted at their
 * Bazaar price; enchantments at 85 % of it (they sell worse on an item).
 * <p>
 * Since 25.12.2026 (asked for: "gemstones are not counted") also its gemstones, what unlocking their slots cost, its stars (essence and
 * master stars), the stone of its reforge, Silex, and a stacking enchantment by its book - that is always sold at level I, the higher
 * levels grow on the item. Slots and stars need Hypixel's item list, which loads a moment after you join. Runes are not counted.
 */
public final class ItemValue {
	private ItemValue() {
	}

	public record Part(String name, double coins) {
	}

	public record Result(double total, double base, List<Part> parts) {
	}

	private static double plain(String key) {
		if (key == null) return 0;
		Double bin = Prices.bin(key);
		if (bin != null && bin > 0) return bin;
		double[] bz = Prices.bazaar(key);
		if (bz != null && bz[0] > 0) return bz[0];
		Double npc = Prices.npc(key);
		return npc == null ? 0 : npc;
	}

	/**
	 * What one of this item is worth to the player (1.57.0, the one place for it): lowest BIN, else Bazaar, else NPC - on an Ironman profile
	 * only what the NPC pays. 0 when nothing is known. For corpses, visitors and the museum, which used the markets on Ironman too.
	 */
	public static double unit(String id) {
		return plain(id);
	}

	/** What a list of costs comes to at today's prices (an essence, or items); what has no price counts nothing. */
	private static double cost(List<Prices.Cost> costs) {
		double sum = 0;
		for (Prices.Cost c : costs) sum += plain(c.essence() != null ? "ESSENCE_" + c.essence().toUpperCase(Locale.ROOT) : c.item()) * c.amount();
		return sum;
	}

	private static void add(List<Part> parts, String name, double coins) {
		if (coins > 0) parts.add(new Part(name, coins));
	}

	/** The book of an enchantment at this level. A stacking one has no book above level I: it grows on the item. */
	private static double book(String nbt, int level) {
		String key = "ENCHANTMENT_" + nbt.toUpperCase(Locale.ROOT) + "_";
		double[] bz = Prices.bazaar(key + level);
		if (bz != null && bz[0] > 0) return bz[0];
		Enchants.Ench e = level > 1 ? Enchants.byNbt(nbt) : null;
		if (e == null || e.kind() != Enchants.Kind.STACKING) return 0;
		bz = Prices.bazaar(key + 1);
		return bz == null ? 0 : Math.max(0, bz[0]);
	}

	/** The gemstones in its sockets, and what unlocking those sockets cost. */
	private static void gemstones(String id, CompoundTag t, List<Part> parts) {
		double sum = 0;
		int n = 0;
		for (Gems.Gem g : Gems.in(t)) {
			double p = plain(g.id());
			if (p <= 0) continue;
			sum += p;
			n++;
		}
		add(parts, n == 1 ? "Gemstone" : n + " gemstones", sum);
		List<Prices.GemSlot> slots = Prices.gemSlots(id);
		if (slots == null) return;
		Set<String> open = Gems.open(t);
		Map<String, Integer> index = new HashMap<>();
		double unlock = 0;
		for (Prices.GemSlot s : slots) {
			int k = index.merge(s.type(), 1, Integer::sum) - 1; // AMBER_0, AMBER_1 …: the n-th slot of its kind
			if (!s.free() && open.contains(s.type() + "_" + k)) unlock += s.coins() + cost(s.costs());
		}
		add(parts, "Gemstone slots", unlock);
	}

	private static final String[] MASTER = {"FIRST", "SECOND", "THIRD", "FOURTH", "FIFTH"};

	/** Its stars: the essence (or items) each one cost, and for a dungeon item the master stars above the fifth. */
	private static void stars(String id, CompoundTag t, List<Part> parts) {
		int have = Math.max(t.getIntOr("upgrade_level", 0), t.getIntOr("dungeon_item_level", 0));
		if (have <= 0) return;
		List<List<Prices.Cost>> tiers = Prices.stars(id);
		double sum = 0;
		for (int i = 0; tiers != null && i < Math.min(have, tiers.size()); i++) sum += cost(tiers.get(i));
		boolean dungeon = tiers != null ? tiers.size() == MASTER.length : t.getIntOr("dungeon_item", 0) > 0;
		for (int i = 0; dungeon && i < Math.min(have - MASTER.length, MASTER.length); i++) sum += plain(MASTER[i] + "_MASTER_STAR");
		add(parts, have == 1 ? "1 star" : have + " stars", sum);
	}

	private static void add(List<Part> parts, String name, String id, int count) {
		if (count <= 0) return;
		double p = plain(id);
		if (p > 0) parts.add(new Part(count > 1 ? count + "x " + name : name, p * count));
	}

	/** null for items that are not SkyBlock items. */
	public static Result of(ItemStack stack) {
		SbKey key = SbKey.of(stack);
		CompoundTag t = SbKey.data(stack);
		if (key == null || t == null) return null;
		double base = plain(key.auction());
		List<Part> parts = new ArrayList<>();
		if (!key.id().equals("ENCHANTED_BOOK")) {
			CompoundTag ench = t.getCompoundOrEmpty("enchantments");
			double sum = 0;
			for (String n : ench.keySet()) sum += book(n, ench.getIntOr(n, 0)) * 0.85;
			add(parts, "Enchantments", sum);
			// Silex: one level of Efficiency each above V - the Stonk has VI from the start
			add(parts, "Silex", "SIL_EX", Math.min(5, ench.getIntOr("efficiency", 0) - (key.id().equals("STONK_PICKAXE") ? 6 : 5)));
		}
		gemstones(key.id(), t, parts);
		stars(key.id(), t, parts);
		String modifier = t.getStringOr("modifier", ""), stone = ReforgeStones.of(modifier);
		if (stone != null) add(parts, PriceTooltip.title(modifier) + " reforge", stone, 1);
		int hpb = t.getIntOr("hot_potato_count", 0);
		add(parts, "Hot Potato Book", "HOT_POTATO_BOOK", Math.min(10, hpb));
		add(parts, "Fuming Potato Book", "FUMING_POTATO_BOOK", Math.max(0, hpb - 10));
		add(parts, "Recombobulator", "RECOMBOBULATOR_3000", t.getIntOr("rarity_upgrades", 0) > 0 ? 1 : 0);
		add(parts, "Art of War", "THE_ART_OF_WAR", t.getIntOr("art_of_war_count", 0));
		add(parts, "Art of Peace", "THE_ART_OF_PEACE", t.getIntOr("artOfPeaceApplied", 0));
		add(parts, "Wood Singularity", "WOOD_SINGULARITY", t.getIntOr("wood_singularity_count", 0));
		add(parts, "Mana Disintegrator", "MANA_DISINTEGRATOR", t.getIntOr("mana_disintegrator_count", 0));
		add(parts, "Transmission Tuner", "TRANSMISSION_TUNER", t.getIntOr("tuned_transmission", 0));
		add(parts, "Farming for Dummies", "FARMING_FOR_DUMMIES", t.getIntOr("farming_for_dummies_count", 0));
		add(parts, "Polarvoid Book", "POLARVOID_BOOK", t.getIntOr("polarvoid", 0));
		add(parts, "Book of Stats", "BOOK_OF_STATS", t.contains("stats_book") ? 1 : 0);
		add(parts, "Bookworm's Book", "BOOKWORM_BOOK", t.getIntOr("bookworm_books", 0));
		add(parts, "Wet Book", "WET_BOOK", t.getIntOr("wet_book_count", 0));
		add(parts, "Jalapeño Book", "JALAPENO_BOOK", t.getIntOr("jalapeno_count", 0));
		add(parts, "Divan's Powder Coating", "DIVAN_POWDER_COATING", t.getIntOr("divan_powder_coating", 0));
		add(parts, "Pocket Sack-in-a-Sack", "POCKET_SACK_IN_A_SACK", t.getIntOr("sack_pss", 0));
		if (t.getIntOr("ethermerge", 0) > 0) {
			add(parts, "Etherwarp Conduit", "ETHERWARP_CONDUIT", 1);
			add(parts, "Etherwarp Merger", "ETHERWARP_MERGER", 1);
		}
		for (String k : new String[] {"drill_part_engine", "drill_part_fuel_tank", "drill_part_upgrade_module", "power_ability_scroll", "dye_item", "skin"}) {
			String id = t.getStringOr(k, "");
			if (!id.isEmpty()) add(parts, PriceTooltip.title(id), id.toUpperCase(Locale.ROOT), 1);
		}
		ListTag scrolls = t.getListOrEmpty("ability_scroll");
		for (int i = 0; i < scrolls.size(); i++) {
			String id = scrolls.getStringOr(i, "");
			if (!id.isEmpty()) add(parts, PriceTooltip.title(id), id, 1);
		}
		String enrich = t.getStringOr("talisman_enrichment", "");
		if (!enrich.isEmpty()) add(parts, "Enrichment", "TALISMAN_ENRICHMENT_" + enrich.toUpperCase(Locale.ROOT), 1);
		parts.sort((a, b) -> Double.compare(b.coins(), a.coins()));
		double total = base;
		for (Part p : parts) total += p.coins();
		return new Result(total, base, parts);
	}

	/** The value of a whole stack (0 when unknown). */
	public static double stack(ItemStack s) {
		Result r = of(s);
		return r == null ? 0 : r.total() * Math.max(1, s.getCount());
	}
}
