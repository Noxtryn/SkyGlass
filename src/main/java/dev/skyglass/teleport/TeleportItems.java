package dev.skyglass.teleport;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * Which held items teleport, and how far. Instant Transmission (right click): Aspect of the End 8 blocks, Aspect of the Void 12, each +1 per
 * Transmission Tuner (item data "tuned_transmission", up to 4). Ether Transmission (sneak + right click, needs the Etherwarp Merger
 * applied, item data "ethermerge", or the Etherwarp Conduit itself): the block you look at, 57 blocks away at most (+1 per tuner, 61 with four).
 */
public final class TeleportItems {
	private TeleportItems() {
	}

	public enum Kind { NONE, INSTANT, ETHER }

	/** What the item does for the current sneak state, with its reach in blocks. */
	public record Mode(Kind kind, int range) {
		public static final Mode NONE = new Mode(Kind.NONE, 0);
	}

	private static CompoundTag data(ItemStack s) {
		if (s == null || s.isEmpty()) return null;
		CustomData d = s.get(DataComponents.CUSTOM_DATA);
		return d == null ? null : d.copyTag();
	}

	public static Mode modeOf(ItemStack stack, boolean sneaking) {
		CompoundTag tag = data(stack);
		if (tag == null) return Mode.NONE;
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
			default:
				return Mode.NONE;
		}
	}

	/** Any item that can teleport the player (the smooth camera is only used right after one was used). */
	public static boolean teleports(ItemStack stack) {
		return modeOf(stack, false).kind() != Kind.NONE || modeOf(stack, true).kind() != Kind.NONE;
	}
}
