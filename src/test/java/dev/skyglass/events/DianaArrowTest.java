package dev.skyglass.events;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class DianaArrowTest {
	/** The shaft as the game sends it: from one above the burrow's top centre, a tenth of a block per particle, as floats. */
	private static List<double[]> shaft(int fx, int fy, int fz, int tx, int ty, int tz) {
		double ax = fx + 0.5, ay = fy + 2, az = fz + 0.5, bx = tx + 0.5, by = ty + 2, bz = tz + 0.5;
		double len = Math.sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay) + (bz - az) * (bz - az));
		List<double[]> out = new ArrayList<>();
		for (int i = 0; i < 12; i++) {
			double s = i * 0.1 / len;
			out.add(new double[] {(float) (ax + (bx - ax) * s), (float) (ay + (by - ay) * s), (float) (az + (bz - az) * s)});
		}
		return out;
	}

	@Test
	void theBlockIsOnTheListAndMostlyFirst() {
		Random r = new Random(7);
		int listed = 0, first = 0, n = 400;
		for (int i = 0; i < n; i++) {
			int fx = r.nextInt(400) - 250, fz = r.nextInt(400) - 200, fy = 65 + r.nextInt(30);
			int tx, tz;
			do {
				tx = fx + r.nextInt(700) - 350;
				tz = fz + r.nextInt(700) - 350;
			} while (Math.hypot(tx - fx, tz - fz) < 20);
			int ty = fy + r.nextInt(31) - 15;
			double far = Math.hypot(tx - fx, tz - fz);
			List<DianaArrow.Result> res = DianaArrow.solve(shaft(fx, fy, fz, tx, ty, tz), far >= 300 ? 146 : far >= 100 ? 60 : 0, (x, y, z) -> true);
			for (int j = 0; j < res.size(); j++) {
				DianaArrow.Result a = res.get(j);
				if (a.x() == tx && a.y() == ty && a.z() == tz) {
					listed++;
					if (j == 0) first++;
				}
			}
		}
		assertTrue(listed >= n * 0.97, "on the list: " + listed + " of " + n);
		assertTrue(first >= n * 0.6, "first: " + first + " of " + n);
	}

	/** The arrows of the owner's recording (two decimals only, so with a wider angle): each has the burrow dug next on its line. */
	@Test
	void theRecordedArrows() {
		double[][][] arrows = {
				{{-39.5, 84.0, 152.5}, {-40.33, 83.92, 151.78}, {-149, 71, 57}},
				{{-148.5, 73.0, 57.5}, {-148.19, 73.0, 56.45}, {-132, 71, 0}},
				{{-131.5, 73.0, 0.5}, {-132.44, 73.04, 1.06}, {-174, 73, 25}},
		};
		for (double[][] a : arrows) {
			int tx = (int) a[2][0], ty = (int) a[2][1], tz = (int) a[2][2];
			// with two decimals the direction is too coarse to pick the block alone: the real block is the only one that can hold a burrow
			List<DianaArrow.Result> res = DianaArrow.solve(List.of(a[0], a[1]), 0, (x, y, z) -> x == tx && y == ty && z == tz, 0.02);
			assertFalse(res.isEmpty(), "nothing for " + tx + " " + ty + " " + tz);
			assertEquals(tx, res.get(0).x());
			assertEquals(ty, res.get(0).y());
			assertEquals(tz, res.get(0).z());
		}
	}

	@Test
	void onlyAShaftIsAnArrow() {
		List<double[]> s = shaft(-40, 82, 152, -149, 71, 57);
		assertTrue(DianaArrow.shaft(s));
		List<double[]> off = new ArrayList<>(s);
		off.set(0, new double[] {-39.3, 84.0, 152.5}); // does not begin above a block's centre
		assertFalse(DianaArrow.shaft(off));
		List<double[]> bent = new ArrayList<>(s);
		bent.set(8, new double[] {s.get(8)[0] + 0.4, s.get(8)[1], s.get(8)[2]}); // an arrowhead's side, not the line
		assertFalse(DianaArrow.shaft(bent));
		assertFalse(DianaArrow.shaft(s.subList(0, 8)));
	}

	@Test
	void colours() {
		assertEquals(0, DianaArrow.minBlocks(0f, 128f));
		assertEquals(60, DianaArrow.minBlocks(255f, 255f));
		assertEquals(146, DianaArrow.minBlocks(255f, 0f));
	}
}
