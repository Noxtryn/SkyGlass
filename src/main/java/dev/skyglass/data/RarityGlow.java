package dev.skyglass.data;

import dev.skyglass.config.GlassConfig;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;

/** Dropped items and the items in item frames glow in their rarity colour (the outline effect vanilla uses for the glowing status). */
public final class RarityGlow {
	private RarityGlow() {
	}

	/** 0xRRGGBB of the glow of this entity, or -1 when it does not glow. */
	public static int colorOf(Entity e) {
		if (!GlassConfig.get().rarityDropped) return -1;
		if (e instanceof ItemEntity item) return Rarity.colorOf(item.getItem());
		if (e instanceof ItemFrame frame) return Rarity.colorOf(frame.getItem());
		return -1;
	}
}
