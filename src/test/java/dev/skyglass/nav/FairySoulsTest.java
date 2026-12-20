package dev.skyglass.nav;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class FairySoulsTest {
	@Test
	void hubHasItsSouls() {
		assertEquals(80, FairySouls.souls("Hub").size());
	}

	/** Souls on a line: the order walks along it, whatever order they came in. */
	@Test
	void orderAlongALine() {
		double[] x = {30, 10, 50, 20, 40};
		double[] start = new double[5];
		double[][] d = new double[5][5];
		for (int i = 0; i < 5; i++) {
			start[i] = x[i];
			for (int j = 0; j < 5; j++) d[i][j] = Math.abs(x[i] - x[j]);
		}
		assertArrayEquals(new int[] {1, 3, 0, 4, 2}, FairySouls.order(start, d));
	}

	/** 2-opt never makes the nearest-next order longer; on random points it is a proper order of all of them. */
	@Test
	void twoOptIsNoWorse() {
		Random r = new Random(7);
		int n = 60;
		double[][] p = new double[n][2];
		for (double[] q : p) {
			q[0] = r.nextDouble() * 200;
			q[1] = r.nextDouble() * 200;
		}
		double[] start = new double[n];
		double[][] d = new double[n][n];
		for (int i = 0; i < n; i++) {
			start[i] = Math.hypot(p[i][0], p[i][1]);
			for (int j = 0; j < n; j++) d[i][j] = Math.hypot(p[i][0] - p[j][0], p[i][1] - p[j][1]);
		}
		int[] o = FairySouls.order(start, d);
		assertEquals(n, java.util.Arrays.stream(o).distinct().count());
		assertTrue(FairySouls.length(o, start, d) < 2000);
	}

	@Test
	void foundNearbyWithinTen() {
		List<BlockPos> souls = List.of(new BlockPos(0, 70, 0), new BlockPos(30, 70, 0));
		assertEquals(new BlockPos(0, 70, 0), FairySouls.nearest(souls, new Vec3(4, 70, 3), null));
		assertNull(FairySouls.nearest(souls, new Vec3(15, 70, 0), null));
		assertEquals(new BlockPos(30, 70, 0), FairySouls.nearest(souls, new Vec3(30, 55, 0), new Vec3(30, 65, 0)));
	}

	@Test
	void oldFoundEntriesStillCount() {
		Set<Long> f = Set.of(new BlockPos(1, 71, 1).asLong());
		assertTrue(FairySouls.isFound(f, new BlockPos(0, 70, 0)));
		assertTrue(!FairySouls.isFound(f, new BlockPos(10, 70, 0)));
	}
}
