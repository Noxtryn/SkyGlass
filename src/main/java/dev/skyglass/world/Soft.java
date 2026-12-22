package dev.skyglass.world;

import dev.skyglass.config.GlassConfig;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The soft cheats - ESP: what shows mobs, blocks and drops through walls. The cheat edition has them (since 6.0 without unlocking them
 * first); the legit edition replaces this class with one that always says no (src/legit, docs/EDITIONS.md).
 * <p>
 * <b>Streamer mode:</b> the ESPs become plain highlights - only what you could see anyway. A glow needs a free line of sight, and
 * boxes, lines and texts are no longer drawn over walls.
 * <p>
 * Two places enforce it for every feature at once: the glow (mixin/MinecraftMixin, mixin/EntityMixin) and the per-frame boxes
 * (mixin/LevelRendererMixin with mixin/GizmoInstanceMixin). The settings hide what is marked {@code soft()} in the legit edition.
 */
public final class Soft {
	private Soft() {
	}

	/** Whether this edition has the soft cheats: shown in the settings and working as set. */
	public static boolean on() {
		return true;
	}

	/** Streamer mode: they show only in sight, never through walls. */
	public static boolean sightOnly() {
		return GlassConfig.get().streamerMode;
	}

	/**
	 * Set while the ESP features add this frame's boxes, lines and texts in streamer mode: "always on top" is not taken then
	 * (mixin/GizmoInstanceMixin), so they are hidden by walls like everything else.
	 */
	public static boolean inSightScope;

	// ------------------------------------------------------------------------------------------- line of sight

	/** Per entity: the game tick of the last look, shifted left, and whether it was seen then (the lowest bit). */
	private static final Int2LongOpenHashMap SEEN = new Int2LongOpenHashMap();
	private static final int EVERY_TICKS = 4;

	/**
	 * Whether you have a free line of sight to the entity (for streamer mode): looked at every few ticks per entity, not every frame. An
	 * outlined block ({@link dev.skyglass.mining.BlockGlow}) counts when one of its open sides is in sight.
	 */
	public static boolean sees(Entity e) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return true;
		long tick = mc.level.getGameTime();
		long v = SEEN.getOrDefault(e.getId(), Long.MIN_VALUE);
		if (v != Long.MIN_VALUE && tick - (v >> 1) >= 0 && tick - (v >> 1) < EVERY_TICKS) return (v & 1) != 0;
		boolean seen = look(mc, e);
		if (SEEN.size() > 4096) SEEN.clear(); // ids of long gone entities
		SEEN.put(e.getId(), (tick << 1) | (seen ? 1 : 0));
		return seen;
	}

	private static boolean look(Minecraft mc, Entity e) {
		Vec3 eye = mc.player.getEyePosition();
		BlockPos block = dev.skyglass.mining.BlockGlow.blockOf(e);
		if (block != null) return dev.skyglass.nav.Sight.sees(dev.skyglass.nav.Sight.of(mc.level), eye.x, eye.y, eye.z, block);
		// the middle of the body, or its top: one free line is enough
		Vec3 mid = e.getBoundingBox().getCenter();
		return free(mc, eye, mid) || free(mc, eye, new Vec3(e.getX(), e.getBoundingBox().maxY - 0.05, e.getZ()));
	}

	private static boolean free(Minecraft mc, Vec3 from, Vec3 to) {
		return mc.level.clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player)).getType() == HitResult.Type.MISS;
	}
}
