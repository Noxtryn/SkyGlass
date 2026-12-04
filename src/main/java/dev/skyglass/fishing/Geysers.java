package dev.skyglass.fishing;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;

/**
 * The geysers of the Blazing Volcano: the Steaming-Hot Flounder bites only while your bobber lies in one. SkyGlass hides the geyser's smoke
 * and marks its spot instead - a flat square on the lava, four by four blocks around the geyser, that turns green while your bobber is in
 * it. Shown while you hold a rod or have it cast, for geysers that smoked in the last half minute.
 */
public final class Geysers {
	private Geysers() {
	}

	private static final int HALF = 2; // the square reaches two blocks to each side of the geyser
	private static final long KEEP = 30_000;
	/** Geysers by their spot: x, surface y, z, when they last smoked. */
	private static final Map<Long, double[]> SEEN = new LinkedHashMap<>();
	private static ClientLevel seenIn;

	/** A geyser's smoke: cloud particles with this spread and speed. */
	private static boolean isGeyserSmoke(ClientboundLevelParticlesPacket p) {
		return dev.skyglass.util.Pk.particle(p).getType() == ParticleTypes.CLOUD && near(dev.skyglass.util.Pk.xDist(p), 0.1f, 0.02f) && near(dev.skyglass.util.Pk.yDist(p), 0.6f, 0.05f) && near(dev.skyglass.util.Pk.zDist(p), 0.1f, 0.02f)
				&& near(dev.skyglass.util.Pk.speed(p), 0.05f, 0.02f);
	}

	private static boolean near(float v, float want, float tol) {
		return Math.abs(v - want) <= tol;
	}

	/** Every particle packet, on the game's thread: true when it is a geyser's smoke that is not to be shown. */
	public static boolean onParticle(ClientboundLevelParticlesPacket p) {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.geyserBox && !cfg.geyserHideParticles) return false;
		if (!isGeyserSmoke(p) || BoardReader.island() != Island.CRIMSON) return false;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return false;
		if (mc.level != seenIn) {
			SEEN.clear();
			seenIn = mc.level;
		}
		long key = (Math.round(dev.skyglass.util.Pk.x(p) * 2) << 32) ^ (Math.round(dev.skyglass.util.Pk.z(p) * 2) & 0xFFFFFFFFL);
		double[] g = SEEN.get(key);
		if (g == null) {
			g = new double[] {dev.skyglass.util.Pk.x(p), surface(mc.level, dev.skyglass.util.Pk.x(p), dev.skyglass.util.Pk.y(p), dev.skyglass.util.Pk.z(p)), dev.skyglass.util.Pk.z(p), 0};
			SEEN.put(key, g);
			if (SEEN.size() > 16) SEEN.remove(SEEN.keySet().iterator().next());
		}
		g[3] = System.currentTimeMillis();
		return cfg.geyserHideParticles;
	}

	/** Where the lava's surface is at the geyser: the highest lava block near the smoke's start, else the volcano's lava level. */
	private static double surface(ClientLevel level, double x, double y, double z) {
		int bx = (int) Math.floor(x), bz = (int) Math.floor(z), by = (int) Math.floor(y);
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		for (int yy = by + 4; yy >= by - 6; yy--) {
			at.set(bx, yy, bz);
			FluidState f = level.getFluidState(at);
			if (f.is(FluidTags.LAVA)) return yy + f.getHeight(level, at);
		}
		return 117.9;
	}

	public static void emit() {
		GlassConfig cfg = GlassConfig.get();
		Minecraft mc = Minecraft.getInstance();
		if (!cfg.geyserBox || SEEN.isEmpty() || mc.player == null || mc.level != seenIn) return;
		FishingHook hook = mc.player.fishing;
		if (hook == null && !(mc.player.getMainHandItem().getItem() instanceof FishingRodItem)) return;
		long now = System.currentTimeMillis();
		for (Iterator<double[]> it = SEEN.values().iterator(); it.hasNext();) {
			double[] g = it.next();
			if (now - g[3] > KEEP) {
				it.remove();
				continue;
			}
			double x = g[0], s = g[1] + 0.02, z = g[2];
			boolean in = hook != null && Math.abs(hook.getX() - x) <= HALF && Math.abs(hook.getZ() - z) <= HALF && Math.abs(hook.getY() - s) < 2.5;
			int c = in ? 0x6BE68A : 0xFFB454;
			Gizmos.cuboid(new AABB(x - HALF, s, z - HALF, x + HALF, s + 0.02, z + HALF), GizmoStyle.strokeAndFill(0xF0000000 | c, 2.5f, (in ? 0x40000000 : 0x26000000) | c));
		}
	}
}
