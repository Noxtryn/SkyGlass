package dev.skyglass.world;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * Highlights go the moment their thing goes. A mob's glow, box or beam ends when it dies - not after its death animation, and not at the
 * next look around a moment later; a block's outline or box ends the moment it is mined. Every ESP asks here, every frame.
 */
public final class EspLive {
	private EspLive() {
	}

	/** Whether an entity's highlight must go now: it is removed, or dying. */
	public static boolean gone(Entity e) {
		if (e == null || e.isRemoved()) return true;
		return e instanceof LivingEntity le && (le.isDeadOrDying() || le.getHealth() <= 0f);
	}
}
