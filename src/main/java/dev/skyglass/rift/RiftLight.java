package dev.skyglass.rift;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.world.Soft;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.Vec3;

/** Screen-independent markers for places that have no renderable block or entity. */
public final class RiftLight {
	private RiftLight() {}
	private static final int SEGMENTS = 20;
	private static final double[] X = new double[SEGMENTS], Z = new double[SEGMENTS];
	static {
		for (int i = 0; i < SEGMENTS; i++) {
			X[i] = Math.cos(2 * Math.PI * i / SEGMENTS);
			Z[i] = Math.sin(2 * Math.PI * i / SEGMENTS);
		}
	}

	static double phase(long millis) { return Math.floorMod(millis, 1600L) / 1600.0; }
	static Vec3 interpolate(Vec3 a, Vec3 b, double t, double lift) {
		return a.lerp(b, t).add(0, 4 * lift * t * (1 - t), 0);
	}

	private static void stroke(Vec3 a, Vec3 b, int color, float width) {
		var line = Gizmos.line(a, b, color, width);
		if (Soft.on() && !Soft.sightOnly()) line.setAlwaysOnTop();
	}

	public static void halo(Vec3 center, double radius, int rgb, boolean focus) {
		var player = Minecraft.getInstance().player;
		if (player == null || player.position().distanceToSqr(center) > 64 * 64) return;
		boolean animate = focus && GlassConfig.get().riftMotion;
		int lead = animate ? (int)(phase(System.currentTimeMillis()) * SEGMENTS) : -1;
		Vec3 a = center.add(radius, 0, 0);
		int stride = focus ? 1 : 2;
		for (int i = stride; i <= SEGMENTS; i += stride) {
			int k = i % SEGMENTS;
			Vec3 b = center.add(radius * X[k], 0, radius * Z[k]);
			int distance = Math.floorMod(lead - k, SEGMENTS);
			boolean bright = animate && distance < 4;
			if (focus) stroke(a, b, 0x48000000 | rgb, bright ? 8f : 5f);
			stroke(a, b, bright ? 0xFFF0FFFF : (focus ? 0xF0000000 : 0xAA000000) | rgb, focus ? 2.4f : 1.6f);
			a = b;
		}
	}

	public static void ribbon(Vec3 a, Vec3 b, int rgb, boolean jump) {
		double lift = jump ? Math.min(1.35, a.distanceTo(b) * .22) : .04;
		double t = GlassConfig.get().riftMotion ? phase(System.currentTimeMillis()) : -1;
		Vec3 last = a;
		for (int i = 1; i <= 12; i++) {
			Vec3 next = interpolate(a, b, i / 12.0, lift);
			stroke(last, next, 0x34000000 | rgb, 5f);
			stroke(last, next, Math.abs(t - i / 12.0) < .085 ? 0xFFF0FFFF : 0xCF000000 | rgb, 1.8f);
			last = next;
		}
	}

	/** Called on the five-tick update only. These are local dust particles, never server packets. */
	static void trail(Vec3 a, Vec3 b, int rgb, boolean jump, long now) {
		Minecraft mc = Minecraft.getInstance();
		if (!GlassConfig.get().riftParticles || !Soft.on() || Soft.sightOnly() || mc.level == null || mc.player == null
				|| mc.player.position().distanceToSqr(a) > 32 * 32) return;
		var dust = new DustParticleOptions(rgb, .7f);
		double lift = jump ? Math.min(1.35, a.distanceTo(b) * .22) : .04;
		for (int i = 0; i < 3; i++) {
			Vec3 p = interpolate(a, b, phase(now - 80L * i), lift);
			mc.level.addParticle(dust, p.x, p.y + .08, p.z, 0, .012, 0);
		}
	}
}
