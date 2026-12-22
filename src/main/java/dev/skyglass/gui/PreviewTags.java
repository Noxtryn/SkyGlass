package dev.skyglass.gui;

import net.minecraft.client.renderer.entity.state.EntityRenderState;

/**
 * (22.12.2026) A figure in a menu - the inventory's player, the wardrobe's, the live player card - shows only the figure: no name over
 * the head and no score under it. A mod that shows your own name tag (NoammAddons' "Show Own Nametag") drew "Name / 3556 ❤" right over
 * the inventory's player; in the world that name stays.
 */
public final class PreviewTags {
	private PreviewTags() {
	}

	/** Takes the name and the score under it out of a figure's render state. */
	public static EntityRenderState strip(EntityRenderState state) {
		if (state != null) {
			state.nameTag = null;
			state.scoreText = null;
		}
		return state;
	}
}
