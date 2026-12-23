package dev.skyglass.events;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** SkyGlass's own burrow particles (23.12.2026): pure math, no game needed - worked out from the time and the place alone. */
class BurrowSparksTest {
	private static final Vec3 FORWARD = new Vec3(0, 0, 1), RIGHT = new Vec3(1, 0, 0);

	@Test void aNearBurrowMakesShapesAndNeverTooMany() {
		BurrowSparks s = new BurrowSparks();
		var sources = List.of(new BurrowSparks.Source(0, 70, 0, 0x55AAFF, 1, true));
		boolean any = s.update(sources, new Vec3(0, 70, -5), FORWARD, RIGHT, 1_000, 2);
		assertTrue(any, "a near, sure burrow has particles");
		assertTrue(s.size() > 0);
		assertTrue(s.size() <= BurrowSparks.MOST);
	}

	@Test void everyKindDrawsSomething() {
		for (int kind = 1; kind <= 4; kind++) {
			BurrowSparks s = new BurrowSparks();
			var sources = List.of(new BurrowSparks.Source(0, 70, 0, 0xFFAA00, kind, true));
			assertTrue(s.update(sources, new Vec3(0, 70, -4), FORWARD, RIGHT, 500, 2), "kind " + kind);
		}
	}

	@Test void nothingIsDrawnWithoutASource() {
		BurrowSparks s = new BurrowSparks();
		assertFalse(s.update(List.of(), new Vec3(0, 70, -5), FORWARD, RIGHT, 1_000, 2));
		assertTrue(s.size() == 0);
	}

	@Test void aBurrowBehindYouOrTooFarIsSkipped() {
		BurrowSparks s = new BurrowSparks();
		var behind = List.of(new BurrowSparks.Source(0, 70, -50, 0x55AAFF, 1, true));
		assertFalse(s.update(behind, new Vec3(0, 70, 0), FORWARD, RIGHT, 1_000, 2));
		BurrowSparks t = new BurrowSparks();
		var farAway = List.of(new BurrowSparks.Source(0, 70, 500, 0x55AAFF, 1, true));
		assertFalse(t.update(farAway, new Vec3(0, 70, 0), FORWARD, RIGHT, 1_000, 2));
	}

	@Test void aBurstFliesApartThenClears() {
		BurrowSparks s = new BurrowSparks();
		s.burst(new Vec3(0, 70, 0), 0xFFAA00, 1_000);
		assertTrue(s.update(List.of(), new Vec3(0, 70, -5), FORWARD, RIGHT, 1_000, 2), "a dig flings its light apart");
		assertTrue(s.size() > 0);
		s.clear();
		assertTrue(s.size() == 0);
	}
}
