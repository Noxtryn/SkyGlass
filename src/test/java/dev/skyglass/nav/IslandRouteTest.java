package dev.skyglass.nav;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.ints.IntSets;
import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** 23.12.2026: where a way along an island's paths begins, on a small island: a meadow over a cave, and the way down into it. */
class IslandRouteTest {
	/** 0-1-2 on the meadow (y 70), 3 the hole in the ground, 4-5 in the cave under it (y 60), 5 right below 0; 6 on a roof, joined to 2 by stairs. */
	private static final IslandGraph.Graph ISLE = new IslandGraph.Graph(
			new int[][] {{0, 70, 0}, {10, 70, 0}, {20, 70, 0}, {30, 65, 0}, {20, 60, 0}, {0, 60, 0}, {4, 76, 0}},
			new int[][] {{1}, {0, 2}, {1, 3, 6}, {2, 4}, {3, 5}, {4}, {2}}, List.of(), Map.of());

	/** Ground under the meadow, two blocks thick; everything else is air. */
	private static final Sight.Cells GROUND = (x, y, z) -> y != 69 && y != 68;

	@Test
	void itBeginsWhereYouStandNotInTheCave() {
		Vec3 me = new Vec3(1.5, 63.9, 0.5); // in the cave, four blocks from its path point and six from the meadow's
		IslandGraph.Ways cave = new IslandGraph.Ways(ISLE, me, GROUND, IntSets.EMPTY_SET);
		assertArrayEquals(new int[] {5, 4, 3, 2}, cave.way(2), "round through the hole, not up through the ground");
		Vec3 up = new Vec3(0.5, 70, 0.5);
		assertArrayEquals(new int[] {0}, new IslandGraph.Ways(ISLE, up, GROUND, IntSets.EMPTY_SET).way(0));
		assertTrue(new IslandGraph.Ways(ISLE, up, GROUND, IntSets.EMPTY_SET).blocks(5) > 50, "the point right under your feet is a long walk away");
	}

	@Test
	void aBeginningYouCannotReachIsLeftOut() {
		Vec3 me = new Vec3(2.5, 70, 0.5);
		assertArrayEquals(new int[] {1}, new IslandGraph.Ways(ISLE, me, GROUND, IntSets.EMPTY_SET).way(1), "in sight: straight to it");
		assertArrayEquals(new int[] {0, 1}, new IslandGraph.Ways(ISLE, me, GROUND, IntSet.of(1)).way(1), "there is no way straight to it: over the other one");
		assertArrayEquals(new int[] {1, 0}, new IslandGraph.Ways(ISLE, me, GROUND, IntSet.of(0)).way(0));
	}

	@Test
	void withoutAnythingInSightItIsTheNearest() {
		IslandGraph.Ways w = new IslandGraph.Ways(ISLE, new Vec3(1.5, 63.9, 0.5), (x, y, z) -> false, IntSets.EMPTY_SET);
		assertTrue(w.blind);
		assertEquals(5, w.way(4)[0]);
		assertFalse(new IslandGraph.Ways(ISLE, new Vec3(0.5, 70, 0.5), GROUND, IntSets.EMPTY_SET).blind);
	}

	@Test
	void passedPointsAreBehindYou() {
		List<Vec3> way = List.of(new Vec3(0, 0, 0), new Vec3(8, 0, 0), new Vec3(16, 0, 0), new Vec3(24, 0, 0), new Vec3(32, 0, 0));
		assertEquals(1, IslandGraph.passed(way, new Vec3(1, 0, 0), 0, 3));
		assertEquals(3, IslandGraph.passed(way, new Vec3(17, 0, 0), 0, 3), "two at once, cutting the corner");
		assertEquals(4, IslandGraph.passed(way, new Vec3(32, 0, 0), 3, 4), "the last one stays the goal");
		assertEquals(2, IslandGraph.passed(way, new Vec3(0, 0, 0), 2, 4), "never back");
		assertEquals(0, IslandGraph.passed(way, new Vec3(0, 4, 0), 0, 3), "the point a floor below you is not passed");
	}
}
