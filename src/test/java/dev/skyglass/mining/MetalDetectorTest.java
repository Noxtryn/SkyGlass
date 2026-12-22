package dev.skyglass.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class MetalDetectorTest {
	private static final BlockPos BASE = new BlockPos(530, 107, 530);

	@Test
	void spotsLoaded() {
		assertEquals(39, MetalDetector.SPOTS.size());
	}

	/** Every spot, read from two places as the detector would (rounded to 0.1): the chest itself is what is left. */
	@Test
	void twoReadingsFindEveryChest() {
		Vec3 a = new Vec3(510.3, 70, 515.7), b = new Vec3(545.5, 71, 540.2);
		for (int[] s : MetalDetector.SPOTS) {
			BlockPos chest = MetalDetector.chest(BASE, s);
			double ra = Math.round(MetalDetector.reading(chest, a) * 10) / 10.0, rb = Math.round(MetalDetector.reading(chest, b) * 10) / 10.0;
			Set<BlockPos> first = MetalDetector.fit(BASE, a, ra);
			assertTrue(first.contains(chest));
			Set<BlockPos> left = MetalDetector.narrow(first, MetalDetector.fit(BASE, b, rb));
			assertTrue(left.contains(chest));
			assertEquals(1, left.size(), "spot " + s[0] + ":" + s[1] + ":" + s[2]);
		}
	}

	@Test
	void treasureMovedStartsFresh() {
		Set<BlockPos> before = Set.of(new BlockPos(1, 2, 3));
		Set<BlockPos> now = Set.of(new BlockPos(4, 5, 6));
		assertEquals(now, MetalDetector.narrow(before, now));
		assertEquals(now, MetalDetector.narrow(Set.of(), now));
	}

	@Test
	void chestIsBaseMinusOffset() {
		assertEquals(new BlockPos(537, 69, 532), MetalDetector.chest(BASE, new int[] {-7, 38, -2}));
	}
	/** Several spots left: only one is shown, the one the readings fit best (the bug of 20.12.2026: two to five gold boxes). */
	@Test
	void bestOfSeveralIsTheChest() {
		Vec3 a = new Vec3(510.3, 70, 515.7);
		for (int[] s : MetalDetector.SPOTS) {
			BlockPos chest = MetalDetector.chest(BASE, s);
			double exact = MetalDetector.reading(chest, a);
			Set<BlockPos> left = new java.util.HashSet<>(MetalDetector.fit(BASE, a, Math.round(exact * 10) / 10.0));
			left.add(chest.offset(0, 0, 3)); // a spot that does not fit as well
			List<double[]> readings = List.<double[]>of(new double[] {a.x, a.y, a.z, exact});
			assertEquals(chest, MetalDetector.best(left, readings, null, a));
		}
	}

	@Test
	void tieKeepsTheSpotShownBefore() {
		BlockPos p = new BlockPos(0, 0, 0), q = new BlockPos(10, 0, 0);
		assertEquals(q, MetalDetector.best(Set.of(p, q), List.of(), q, Vec3.ZERO));
		assertEquals(p, MetalDetector.best(Set.of(p, q), List.of(), null, Vec3.ZERO));
	}
}
