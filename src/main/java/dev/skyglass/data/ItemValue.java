package dev.skyglass.data;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;

/**
 * What an item is roughly worth with everything that was put on it: the plain item (lowest BIN, else Bazaar, else NPC) plus its enchantment
 * books, hot potato and fuming potato books, recombobulator, art of war, etherwarp, drill parts, ability scrolls, wood singularity, mana
 * disintegrators, transmission tuners, book of stats, polarvoid books, farming for dummies, dye and skin. Upgrades are counted at their
 * Bazaar price; enchantments at 85 % of it (they sell worse on an item). Stars, reforges and gemstones are not counted yet.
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
			for (String n : ench.keySet()) {
				double[] bz = Prices.bazaar("ENCHANTMENT_" + n.toUpperCase(Locale.ROOT) + "_" + ench.getIntOr(n, 0));
				if (bz != null && bz[0] > 0) sum += bz[0] * 0.85;
			}
			if (sum > 0) parts.add(new Part("Enchantments", sum));
		}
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
