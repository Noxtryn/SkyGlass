package dev.skyglass.teleport;

import java.util.IdentityHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * Which held items teleport, and how far. Instant Transmission (right click): Aspect of the End 8 blocks, Aspect of the Void 12, each +1 per
 * Transmission Tuner (item data "tuned_transmission", up to 4). Ether Transmission (sneak + right click, needs the Etherwarp Merger
 * applied, item data "ethermerge", or the Etherwarp Conduit itself): the block you look at, 57 blocks away at most (+1 per tuner, 61 with four).
 * Wither Impact (right click with a Hyperion, Astraea, Scylla, Valkyrie or Necron's Blade that has all three wither scrolls): 10 blocks. In
 * the Rift the Aspect of the Leech: 3 to 5.
 */
public final class TeleportItems {
	private TeleportItems() {
	}

	/** {@code SHORT} teleports as well, but is no way to travel: Wither Impact and the Rift's Weird Transmission. The path finder leaves it alone. */
	public enum Kind { NONE, INSTANT, ETHER, SHORT }

	/** What the item does for the current sneak state, with its reach in blocks. */
	public record Mode(Kind kind, int range) {
		public static final Mode NONE = new Mode(Kind.NONE, 0);
	}

	/**
	 * An item's two modes (standing, sneaking) by the item data they were read from: the data of a stack does not change, so it is read (and
	 * copied) once, not in every frame for the held item (1.56.29).
	 */
	private static final IdentityHashMap<CustomData, Mode[]> MODES = new IdentityHashMap<>();

	public static Mode modeOf(ItemStack stack, boolean sneaking) {
		if (stack == null || stack.isEmpty()) return Mode.NONE;
		CustomData d = stack.get(DataComponents.CUSTOM_DATA);
		if (d == null) return Mode.NONE;
		Mode[] m;
		synchronized (MODES) {
			m = MODES.get(d);
		}
		if (m == null) {
			CompoundTag tag = d.copyTag();
			m = new Mode[] {read(tag, false), read(tag, true)};
			synchronized (MODES) {
				if (MODES.size() > 64) MODES.clear(); // only the items in your hands are asked for: a few are enough
				MODES.put(d, m);
			}
		}
		return m[sneaking ? 1 : 0];
	}

	static Mode read(CompoundTag tag, boolean sneaking) {
		String id = tag.getStringOr("id", "");
		int tuned = Math.max(0, Math.min(4, tag.getIntOr("tuned_transmission", 0)));
		boolean ethermerge = tag.getIntOr("ethermerge", 0) > 0;
		switch (id) {
			case "ASPECT_OF_THE_END":
				if (sneaking && ethermerge) return new Mode(Kind.ETHER, 57 + tuned);
				return sneaking ? Mode.NONE : new Mode(Kind.INSTANT, 8 + tuned);
			case "ASPECT_OF_THE_VOID":
				if (sneaking && ethermerge) return new Mode(Kind.ETHER, 57 + tuned);
				return sneaking ? Mode.NONE : new Mode(Kind.INSTANT, 12 + tuned);
			case "ETHERWARP_CONDUIT":
				return new Mode(Kind.ETHER, 57 + tuned);
			case "HYPERION", "ASTRAEA", "SCYLLA", "VALKYRIE", "NECRON_BLADE":
				return witherImpact(tag) ? new Mode(Kind.SHORT, 10) : Mode.NONE; // sneaking or not
			case "ASPECT_OF_THE_LEECH_1":
				return new Mode(Kind.SHORT, 3);
			case "ASPECT_OF_THE_LEECH_2":
				return new Mode(Kind.SHORT, 4);
			case "ASPECT_OF_THE_LEECH_3":
				return new Mode(Kind.SHORT, 5);
			default:
				return Mode.NONE;
		}
	}

	/** All three wither scrolls on the blade make its ability Wither Impact; a single one does not move you. */
	private static boolean witherImpact(CompoundTag tag) {
		String on = tag.getListOrEmpty("ability_scroll").toString();
		return on.contains("IMPLOSION_SCROLL") && on.contains("SHADOW_WARP_SCROLL") && on.contains("WITHER_SHIELD_SCROLL");
	}

	/** Any item that can teleport the player (the smooth camera is only used right after one was used). */
	public static boolean teleports(ItemStack stack) {
		return modeOf(stack, false).kind() != Kind.NONE || modeOf(stack, true).kind() != Kind.NONE;
	}
}
