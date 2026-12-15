package dev.skyglass.nav;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** 15.12.2026: the commission guide's ways through the Glacite Tunnels, without a world. */
class TunnelWaysTest {
	private static final Vec3 WARP = new Vec3(0.5, 129, 200.5);

	@Test
	void everyCommissionOreHasAWay() {
		for (String ore : List.of("onyx", "aquamarine", "citrine", "peridot", "umber", "tungsten")) {
			List<int[]> places = IslandGraph.tunnelPoints(ore);
			assertFalse(places.isEmpty(), ore);
			IslandGraph.Ways ways = IslandGraph.tunnelWays(WARP, null);
			for (int[] p : places) {
				Vec3 to = new Vec3(p[0] + 0.5, p[1], p[2] + 0.5);
				List<Vec3> way = ways.to(to, null);
				assertNotNull(way, ore);
				assertEquals(to, way.get(way.size() - 1));
				assertTrue(ways.blocks(to) >= to.distanceTo(WARP) - 1, "no way is shorter than the straight line");
				assertEquals(way.get(0).distanceTo(WARP) + RoutePath.lengths(way)[way.size() - 1], ways.blocks(to), 0.01, "as long as it says");
			}
		}
	}

	@Test
	void aWallIsSeen() {
		// a world of solid rock: the block cannot be seen from the way's end, so it counts as farther
		IslandGraph.Ways open = IslandGraph.tunnelWays(WARP, null), rock = IslandGraph.tunnelWays(WARP, (x, y, z) -> false);
		int[] p = IslandGraph.tunnelPoints("onyx").get(0);
		Vec3 to = new Vec3(p[0] + 0.5, p[1], p[2] + 0.5);
		assertTrue(rock.blocks(to, new BlockPos(p[0], p[1], p[2])) > open.blocks(to) + 10);
	}

	@Test
	void theTrailIsWalkedPointByPoint() {
		// round a corner: 30 blocks out, 4 across, 30 back - the goal is 4 blocks away through the wall
		Vec3 start = new Vec3(0, 0, 0), goal = new Vec3(0, 0, 4);
		Trail t = new Trail(start, List.of(new Vec3(10, 0, 0), new Vec3(20, 0, 0), new Vec3(30, 0, 0), new Vec3(30, 0, 4), new Vec3(20, 0, 4), new Vec3(10, 0, 4), goal));
		t.locate(start);
		int i = t.ahead();
		assertEquals(new Vec3(20, 0, 0), t.point(i), "as far as it is to walk, not the goal behind the wall");
		assertFalse(t.last(i));
		assertEquals(5, t.after(i).size());
		t.locate(new Vec3(5, 0, 0));
		assertEquals(i, t.ahead(), "it stays until you are near it");
		t.locate(new Vec3(14, 0, 0));
		assertTrue(t.ahead() > i);
		for (double x = 14; x <= 30; x++) t.locate(new Vec3(x, 0, 0));
		for (double x = 30; x >= 12; x--) t.locate(new Vec3(x, 0, 4));
		assertTrue(t.last(t.ahead()));
		assertTrue(t.locate(new Vec3(15, 30, 0)) > 10, "off the way");
	}
}
