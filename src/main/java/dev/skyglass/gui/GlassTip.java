package dev.skyglass.gui;

import net.minecraft.world.item.ItemStack;

/** Which rarity colour and which item the tooltip that is about to be drawn belongs to (tooltips are drawn deferred, at the end of the frame). */
public final class GlassTip {
	private GlassTip() {
	}

	/** Set by whoever knows the item before it asks for a tooltip; -1 = none. */
	public static int hint = -1;
	/** The item it tells of, announced the same way; null = none. */
	public static ItemStack stack;
	/** The colour of the tooltip that was queued last: what the background drawing uses. */
	public static int rgb = -1;
}
