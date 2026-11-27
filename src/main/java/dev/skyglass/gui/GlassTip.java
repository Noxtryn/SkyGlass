package dev.skyglass.gui;

/** Which rarity colour the tooltip that is about to be drawn belongs to (tooltips are drawn deferred, at the end of the frame). */
public final class GlassTip {
	private GlassTip() {
	}

	/** Set by whoever knows the item before it asks for a tooltip; -1 = none. */
	public static int hint = -1;
	/** The colour of the tooltip that was queued last: what the background drawing uses. */
	public static int rgb = -1;
}
