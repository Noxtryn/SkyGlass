package dev.skyglass.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
}
