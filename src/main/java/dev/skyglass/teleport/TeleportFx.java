package dev.skyglass.teleport;

import java.util.ArrayList;
import java.util.List;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Fx;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A short pulse when you teleport (Aspect of the End / Void, Etherwarp): where you arrive a thin outlined box springs in and fades, and
 * where you left one opens out and fades, so the jump reads at a glance. It is the same outline the Etherwarp preview draws, so it sits with
 * the rest of the mod rather than on top of it.
 * <p>
 * SkyGlass draws it itself - it is none of the game's particles, so it is there with "Particles: Minimal" and no other mod takes it away.
 * It follows {@code Look > Effects}: the full pulse only with "Full", a single quiet flash with "Minimal", nothing with "Off". Nothing is
 * kept from frame to frame - a pulse is its start time and place alone, so it costs no tick, never leaves one behind, and is as smooth as
 * the frame rate.
 */
public final class TeleportFx {
	private TeleportFx() {
	}

	/** One pulse: its foot point, colour, whether it is where you arrived (springs in) or left (opens out), rich (Full) or a flash, when. */
	private record Pulse(double x, double y, double z, int rgb, boolean arrive, boolean rich, long at) {
	}

	private static final List<Pulse> PULSES = new ArrayList<>(6);
	private static final long LIFE = 460, FLASH = 240; // ms: the full pulse, the Minimal flash

	/** A teleport just happened, from {@code from} to {@code to} (eye points). Called from {@link SmoothTeleport#afterMove()}. */
	public static void warp(Vec3 from, Vec3 to, boolean ether, long now) {
		if (Fx.none() || !GlassConfig.get().tpBurst) return;
		boolean rich = Fx.full();
		int rgb = ether ? 0xB36BFF : 0x9A7BFF; // Etherwarp: void purple; Instant Transmission: a touch bluer
		PULSES.removeIf(p -> now - p.at() > LIFE);
		add(from, rgb, false, rich, now);
		add(to, rgb, true, rich, now);
		if (PULSES.size() > 8) PULSES.subList(0, PULSES.size() - 8).clear();
	}

	private static void add(Vec3 eye, int rgb, boolean arrive, boolean rich, long now) {
		PULSES.add(new Pulse(eye.x, eye.y - 0.9, eye.z, rgb, arrive, rich, now)); // the eye down to the body's middle
	}

	/** Once per frame, while the gizmos are collected ({@code LevelRendererMixin}). */
	public static void emit() {
		if (PULSES.isEmpty()) return;
		long now = System.currentTimeMillis();
		PULSES.removeIf(p -> now - p.at() > (p.rich() ? LIFE : FLASH));
		if (PULSES.isEmpty() || Minecraft.getInstance().level == null) return;
		for (Pulse p : PULSES) draw(p, now);
	}

	private static void draw(Pulse p, long now) {
		double life = p.rich() ? LIFE : FLASH;
		double t = Math.min(1.0, (now - p.at()) / life); // 0 at the start, 1 when it is gone
		double ease = 1 - (1 - t) * (1 - t); // slows towards the end
		// arrival springs in (large -> small), departure opens out (small -> large)
		double h = p.arrive() ? lerp(1.35, 0.42, ease) : lerp(0.42, 1.55, ease);
		int a = (int) Math.round((p.rich() ? 190 : 115) * (1 - t)); // fades out
		if (a <= 4) return;
		int rgb = p.rgb() & 0xFFFFFF;
		box(p, h, 0.9, a << 24 | rgb, p.rich() ? 2.4f : 1.8f);
		if (p.rich()) { // a second, taller and fainter ring for depth
			box(p, h * 0.6, 1.25, (a * 2 / 5) << 24 | rgb, 1.6f);
		}
	}

	private static void box(Pulse p, double half, double halfH, int argb, float width) {
		Gizmos.cuboid(new AABB(p.x() - half, p.y() - halfH, p.z() - half, p.x() + half, p.y() + halfH, p.z() + half),
				GizmoStyle.stroke(argb, width));
	}

	private static double lerp(double a, double b, double t) {
		return a + (b - a) * t;
	}
}
