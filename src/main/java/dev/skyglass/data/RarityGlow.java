package dev.skyglass.data;

import dev.skyglass.config.GlassConfig;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;

/**
 * Dropped items glow in their rarity colour (the outline effect vanilla uses for the glowing status). Items in item frames no longer do (10.12.2026, asked for:
 * the frames on the walls lit up everywhere).
 */
public final class RarityGlow {
	private RarityGlow() {
	}

	/** 0xRRGGBB of the glow of this entity, or -1 when it does not glow. */
	public static int colorOf(Entity e) {
		if (!GlassConfig.get().rarityDropped) return -1;
		if (e instanceof ItemEntity item) return Rarity.colorOf(item.getItem());
		return -1;
	}
}
