package dev.skyglass.gui;

import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/**
 * (22.12.2026) A figure in a menu - the inventory's player, the wardrobe's, the live player card - shows only the figure: no name over
 * the head and no score under it. A mod that shows your own name tag (NoammAddons' "Show Own Nametag") drew "Name / 3556 ❤" right over
 * the inventory's player; in the world that name stays.
 * <p>
 * Also the figure's true size: Minecraft fits it into its box by its hitbox divided by its render scale. A mod that only shrinks the
 * render scale of your own player (ScaleMe, "ownerScale" 0.44) makes that hitbox look more than twice as tall, so the figure sat too low,
 * too big and was cut off at the feet. In a menu the figure keeps the entity's own scale; in the world the mod's stays.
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

	/** Gives a figure in a menu the scale of the entity itself back, the one its hitbox is measured with. */
	public static LivingEntityRenderState trueScale(LivingEntityRenderState state, float entityScale) {
		if (state != null && entityScale > 0f && Float.isFinite(entityScale)) state.scale = entityScale;
		return state;
	}
}
