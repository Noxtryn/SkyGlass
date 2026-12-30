package dev.skyglass.teleport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.teleport.SmoothTeleport.Glide;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The glide after a teleport: it starts where you were, gets there within its length and never swings past it. */
class SmoothTeleportTest {
	/** Twelve blocks ahead and three up, as seen from where you arrive. */
	private static final Vec3 WAY = new Vec3(-9, -3, 7.5);

	private static Glide run(Vec3 way, double seconds, int steps, int ms) {
		Glide g = new Glide(way, Vec3.ZERO);
		for (int i = 0; i < steps; i++) g = SmoothTeleport.glide(g, seconds / steps, ms);
		return g;
	}

	@Test void startsWhereYouWere() {
		assertEquals(0, run(WAY, 1.0e-6, 1, 120).left().distanceTo(WAY), 1.0e-3, "no jump in the first frame");
	}

	@Test void shrinksSteadilyWithoutSwingingPast() {
		Glide g = new Glide(WAY, Vec3.ZERO);
		double before = WAY.length();
		for (int i = 0; i < 200 && g.left() != Vec3.ZERO; i++) {
			g = SmoothTeleport.glide(g, 0.004, 120);
			double left = g.left().length();
			assertTrue(left < before, "step " + i);
			assertTrue(g.left().dot(WAY) >= 0, "past the end at step " + i);
			before = left;
		}
		assertSame(Vec3.ZERO, g.left(), "it ends");
	}

	@Test void thereWithinItsLength() {
		for (int ms : new int[] {80, 120, 300, 500}) {
			assertTrue(run(WAY, ms / 1000.0, 50, ms).left().length() < WAY.length() * 0.03, ms + " ms");
			assertSame(Vec3.ZERO, run(WAY, 3 * ms / 1000.0, 150, ms).left(), ms + " ms, long after");
		}
	}

	/** 30 or 400 pictures a second: the same motion. */
	@Test void sameAtEveryFrameRate() {
		Vec3 slow = run(WAY, 0.06, 2, 120).left(), fast = run(WAY, 0.06, 24, 120).left();
		assertEquals(0, slow.distanceTo(fast), 1.0e-9);
	}

	/** Fast clicking: the next teleport takes the running glide on, with its speed. */
	@Test void chainKeepsItsSpeed() {
		Glide g = run(WAY, 0.03, 8, 120);
		Vec3 far = g.left().add(WAY);
		Glide next = SmoothTeleport.glide(new Glide(far, g.speed()), 1.0e-6, 120);
		assertEquals(0, next.left().distanceTo(far), 1.0e-3);
		assertEquals(0, next.speed().distanceTo(g.speed()), 0.05);
	}

	/** A length out of its range (an old or a hand-made config) is taken as the nearest one that fits. */
	@Test void lengthStaysInRange() {
		assertEquals(run(WAY, 0.05, 5, 80).left(), run(WAY, 0.05, 5, 0).left());
		assertEquals(run(WAY, 0.05, 5, 500).left(), run(WAY, 0.05, 5, 9000).left());
	}
}
