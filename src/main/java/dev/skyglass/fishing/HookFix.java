package dev.skyglass.fishing;

import dev.skyglass.config.GlassConfig;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.projectile.FishingHook;

/**
 * Why the bobber "stopped", flew strangely and hung in the ground (found with the bobber recorder, 1.56.27): right after a cast
 * Hypixel tells the client that the bobber is hooked into an entity that was born together with it at the same spot - a companion that
 * flies along with it, not a mob you caught. Minecraft then glues the bobber to that companion and stops moving it by itself: it
 * stands still until the companion's next position arrives, jumps there in three steps, stands still again - and ends where the
 * companion ends, not where the cast went. Recorded on every cast, with and without other players around.
 * <p>
 * With "Smooth bobber" on, such a companion is not taken as hooked: the bobber flies with Minecraft's own physics and Hypixel's
 * positions correct it as with any thrown thing. A real mob you hook (alive, visible, older than your cast) stays hooked as always.
 * This changes only what your client shows; the server's bobber is the same.
 */
public final class HookFix {
	private HookFix() {
	}

	/** The last companion that was left out (for the bobber recorder): its description, or "". */
	static String lastIgnored = "";

	/** Whether {@code target}, which the server says {@code hook} is hooked into, should be left out (see above). */
	public static boolean ignore(FishingHook hook, Entity target) {
		if (target == null || !GlassConfig.get().fishingSmoothBobber) return false;
		boolean companion = target instanceof ArmorStand || !(target instanceof LivingEntity) || target.isInvisible() || target == hook.getOwner()
				|| target instanceof FishingHook || target.tickCount <= hook.tickCount + 5; // born with the cast, not a mob that was there
		if (companion && hook.getPlayerOwner() == net.minecraft.client.Minecraft.getInstance().player) lastIgnored = describe(target); // for the recorder: yours only
		return companion;
	}

	static String describe(Entity e) {
		String type = String.valueOf(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()));
		String name = e.hasCustomName() ? " \"" + dev.skyglass.world.NameCache.plain(e) + "\"" : "";
		return type + " #" + e.getId() + name + (e.isInvisible() ? " invisible" : "") + " age " + e.tickCount;
	}
}
