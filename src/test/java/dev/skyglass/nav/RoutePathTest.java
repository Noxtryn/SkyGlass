package dev.skyglass.nav;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The technical path: which kind of way it is, where the first wall stands, and spots along a line. */
class RoutePathTest {
	@Test void theKindOfWay() {
		// too far or not loaded: nothing is claimed
		assertEquals(RoutePath.Kind.FAR, RoutePath.decide(false, true, true, 10, 10));
		// a way on foot that is about as long as the straight line: walk it, also when the block is in sight
		assertEquals(RoutePath.Kind.WALK, RoutePath.decide(true, true, true, 22, 15));
		// in sight, but on foot it is a long way round: warp
		assertEquals(RoutePath.Kind.WARP, RoutePath.decide(true, true, true, 70, 15));
		assertEquals(RoutePath.Kind.WARP, RoutePath.decide(true, true, false, 0, 15));
		// not in sight: the way on foot, however long - and a wall when there is none
		assertEquals(RoutePath.Kind.WALK, RoutePath.decide(true, false, true, 70, 15));
		assertEquals(RoutePath.Kind.WALL, RoutePath.decide(true, false, false, 0, 15));
	}

	@Test void theFirstBlockInTheWay() {
		Sight.Cells wallAtFive = (x, y, z) -> x != 5; // a wall across x = 5
		assertEquals(new BlockPos(5, 70, 0), RoutePath.firstWall(wallAtFive, new Vec3(0.5, 70.5, 0.5), new Vec3(9.5, 70.5, 0.5)));
		Sight.Cells open = (x, y, z) -> true;
		assertNull(RoutePath.firstWall(open, new Vec3(0.5, 70.5, 0.5), new Vec3(9.5, 70.5, 0.5)));
		// the waypoint's own block is solid (it is the block you mine or stand on) - that is no wall
		Sight.Cells onlyTheGoal = (x, y, z) -> x != 9;
		assertNull(RoutePath.firstWall(onlyTheGoal, new Vec3(0.5, 70.5, 0.5), new Vec3(9.5, 70.5, 0.5)));
	}

	@Test void spotsAlongALine() {
		List<Vec3> line = List.of(new Vec3(0, 0, 0), new Vec3(10, 0, 0), new Vec3(10, 0, 5));
		double[] along = RoutePath.lengths(line);
		assertEquals(15, along[2]);
		assertEquals(new Vec3(4, 0, 0), RoutePath.at(line, along, 4));
		assertEquals(new Vec3(10, 0, 2), RoutePath.at(line, along, 12));
		assertEquals(new Vec3(10, 0, 5), RoutePath.at(line, along, 99));
		assertEquals(new Vec3(0, 0, 0), RoutePath.at(line, along, -3));
		assertEquals(1, RoutePath.nearest(line, new Vec3(9, 1, 1)));
	}
}
