package dev.skyglass.nav;

import java.util.List;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.Vec3;

/**
 * The thick rainbow band every way is drawn with (13.12.2026, asked for: the routes' and waypoints' ways like the one of {@code /sg comm}):
 * its colour runs along the way and flows towards the goal. It is part of the world, so walls hide it.
 */
final class Band {
	private Band() {
	}

	static final float WIDTH = 8.0f;

	/** Where the colours stand now (one round in six seconds). */
	static double shift() {
		return (System.currentTimeMillis() % 6000) / 6000.0;
	}

	/** One piece from a to b, its colour by how far along the way it starts ({@code walked} blocks). */
	static void piece(Vec3 a, Vec3 b, double walked, double shift) {
		Gizmos.line(a, b, 0xFF000000 | rgb(walked, shift), WIDTH);
	}

	static int rgb(double walked, double shift) {
		double hue = walked / 24.0 - shift;
		return java.awt.Color.HSBtoRGB((float) (hue - Math.floor(hue)), 0.85f, 1f) & 0xFFFFFF;
	}

	/** A line of points from {@code from} on, at most {@code max} blocks; returns how far it went (for the next piece's colour). */
	static double line(List<Vec3> pts, int from, double walked, double max, double shift) {
		double gone = 0;
		for (int k = Math.max(0, from); k + 1 < pts.size() && gone < max; k++) {
			Vec3 a = pts.get(k), b = pts.get(k + 1);
			piece(a, b, walked + gone, shift);
			gone += a.distanceTo(b);
		}
		return walked + gone;
	}

	/** A straight stretch, cut into pieces of two blocks so its colours run along it. */
	static double straight(Vec3 a, Vec3 b, double walked, double shift) {
		double len = a.distanceTo(b);
		int n = Math.max(1, (int) Math.ceil(len / 2.0));
		Vec3 prev = a;
		for (int i = 1; i <= n; i++) {
			Vec3 next = a.lerp(b, i / (double) n);
			piece(prev, next, walked + len * (i - 1) / n, shift);
			prev = next;
		}
		return walked + len;
	}
}
