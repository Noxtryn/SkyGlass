package dev.skyglass.data;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

/**
 * The gemstones in an item, read from its data (25.12.2026). Hypixel keeps them as {@code gems:{COMBAT_0:"FINE",COMBAT_0_gem:"SAPPHIRE",
 * SAPPHIRE_0:"FLAWLESS",unlocked_slots:["SAPPHIRE_0","COMBAT_0"]}}: a slot that takes several kinds names its gemstone in a second entry,
 * and a quality may stand in a compound of its own ({@code {quality:"PERFECT",uuid:...}}).
 */
public final class Gems {
	private Gems() {
	}

	/** Every kind of gemstone there is. */
	private static final Set<String> KINDS = Set.of("RUBY", "AMBER", "TOPAZ", "JADE", "SAPPHIRE", "AMETHYST", "JASPER", "OPAL", "ONYX", "AQUAMARINE", "CITRINE", "PERIDOT");

	/** One gemstone: the slot it sits in ("COMBAT_0"), its kind ("SAPPHIRE") and its quality ("FINE"). */
	public record Gem(String slot, String kind, String quality) {
		/** Its id on the Bazaar: "FINE_SAPPHIRE_GEM". */
		public String id() {
			return quality + "_" + kind + "_GEM";
		}
	}

	/** The gemstones in the item, by the names of their slots; empty when there are none. */
	public static List<Gem> in(CompoundTag data) {
		if (data == null || !data.contains("gems")) return List.of();
		CompoundTag gems = data.getCompoundOrEmpty("gems");
		List<Gem> out = new ArrayList<>();
		for (String slot : gems.keySet()) {
			int cut = slot.lastIndexOf('_');
			if (cut <= 0 || cut == slot.length() - 1 || !slot.chars().skip(cut + 1).allMatch(Character::isDigit)) continue; // unlocked_slots, COMBAT_0_gem
			String quality = gems.getStringOr(slot, "");
			if (quality.isEmpty()) quality = gems.getCompoundOrEmpty(slot).getStringOr("quality", "");
			String kind = gems.getStringOr(slot + "_gem", slot.substring(0, cut));
			if (!quality.isEmpty() && KINDS.contains(kind)) out.add(new Gem(slot, kind, quality));
		}
		out.sort((a, b) -> a.slot().compareTo(b.slot()));
		return out;
	}

	/** The slots that were unlocked on this very item ("SAPPHIRE_0"); one that holds a gemstone counts, whether the item says so or not. */
	public static Set<String> open(CompoundTag data) {
		if (data == null || !data.contains("gems")) return Set.of();
		Set<String> out = new HashSet<>();
		ListTag list = data.getCompoundOrEmpty("gems").getListOrEmpty("unlocked_slots");
		for (int i = 0; i < list.size(); i++) out.add(list.getStringOr(i, ""));
		for (Gem g : in(data)) out.add(g.slot());
		return out;
	}
}
