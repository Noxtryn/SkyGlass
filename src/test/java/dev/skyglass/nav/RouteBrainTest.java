package dev.skyglass.nav;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.ai.RouteText.Point;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** How a route is followed: its kind, the way round, what counts as reached, coming back, and a shorter order. */
class RouteBrainTest {
	private static final IntPredicate SEEN = i -> true, WALLED = i -> false;

	private static Point p(int x, int z) {
		return new Point(x, 70, z, "", -1);
	}

	/** Ten waypoints in a row along x, ten blocks apart. */
	private static List<Point> row() {
		List<Point> out = new ArrayList<>();
		for (int i = 0; i < 10; i++) out.add(p(i * 10, 0));
		return out;
	}

	private static Vec3 at(int x, int z) {
		return new Vec3(x + 0.5, 70.5, z + 0.5);
	}

	@Test void theKindOfARoute() {
		assertEquals(RouteBrain.Order.LOOP, RouteBrain.order(row(), true, ""));
		assertEquals(RouteBrain.Order.LINE, RouteBrain.order(row(), false, ""));
		// places listed in no walking order (there and back across the map): a set
		List<Point> scattered = List.of(p(0, 0), p(100, 0), p(10, 0), p(90, 0), p(20, 0), p(80, 0));
		assertEquals(RouteBrain.Order.SET, RouteBrain.order(scattered, false, ""));
		// what the route says wins over what is found
		assertEquals(RouteBrain.Order.LINE, RouteBrain.order(scattered, false, "fixed"));
		assertEquals(RouteBrain.Order.SET, RouteBrain.order(row(), false, "any"));
		assertEquals(RouteBrain.Order.SET, RouteBrain.order(row(), true, "any"));
		assertEquals(RouteBrain.Order.LINE, RouteBrain.order(List.of(p(0, 0), p(50, 0), p(10, 0)), false, ""), "three places are too few to tell");
	}

	@Test void youGoOnTheWayYouFace() {
		List<Point> row = row();
		// at waypoint 4 (x = 40): facing +x leads to 5, facing -x leads to 3
		assertEquals(1, RouteBrain.direction(row, 4, false, 40.5, 0.5, 1, 0));
		assertEquals(-1, RouteBrain.direction(row, 4, false, 40.5, 0.5, -1, 0));
		// sideways says nothing: forward
		assertEquals(1, RouteBrain.direction(row, 4, false, 40.5, 0.5, 0, 1));
		// at the ends of a line there is only one way
		assertEquals(1, RouteBrain.direction(row, 0, false, 0.5, 0.5, -1, 0));
		assertEquals(-1, RouteBrain.direction(row, 9, false, 90.5, 0.5, 1, 0));
		// a loop goes on round its ends
		// a loop goes on round its ends: on a square, facing the last corner from the first one leads backwards
		List<Point> square = List.of(p(0, 0), p(10, 0), p(10, 10), p(0, 10));
		assertEquals(1, RouteBrain.direction(square, 0, true, 0.5, 0.5, 1, 0));
		assertEquals(-1, RouteBrain.direction(square, 0, true, 0.5, 0.5, 0, 1));
		assertEquals(4, RouteBrain.after(3, 1, 10, false));
		assertEquals(2, RouteBrain.after(3, -1, 10, false));
		assertEquals(-1, RouteBrain.after(9, 1, 10, false));
		assertEquals(-1, RouteBrain.after(0, -1, 10, false));
		assertEquals(0, RouteBrain.after(9, 1, 10, true));
		assertEquals(9, RouteBrain.after(0, -1, 10, true));
	}

	@Test void reachedForwardBackwardAndNotThroughAWall() {
		List<Point> row = row();
		assertEquals(4, RouteBrain.reached(row, 4, 3, 1, at(40, 1), 3.2, false, false, SEEN));
		assertEquals(-1, RouteBrain.reached(row, 4, 3, 1, at(50, 1), 3.2, false, false, SEEN), "the one after it, without auto-skip");
		assertEquals(5, RouteBrain.reached(row, 4, 3, 1, at(50, 1), 3.2, true, false, SEEN));
		// going the other way the waypoints before it are the ones ahead
		assertEquals(3, RouteBrain.reached(row, 4, 5, -1, at(30, 1), 3.2, true, false, SEEN));
		assertEquals(-1, RouteBrain.reached(row, 4, 5, 1, at(30, 1), 3.2, true, false, SEEN));
		// in reach but behind a wall: not reached - unless you stand right beside it
		assertEquals(-1, RouteBrain.reached(row, 4, 3, 1, at(40, 3), 3.2, false, false, WALLED));
		assertEquals(4, RouteBrain.reached(row, 4, 3, 1, at(40, 1), 3.2, false, false, WALLED));
		// the waypoints behind the last one reached
		assertEquals(3, RouteBrain.reachedBehind(row, 4, 1, at(30, 0), 3.2, false, SEEN));
		assertEquals(-1, RouteBrain.reachedBehind(row, 4, 1, at(50, 0), 3.2, false, SEEN));
		assertEquals(-1, RouteBrain.reachedBehind(row, -1, 1, at(30, 0), 3.2, false, SEEN));
	}

	@Test void aSetLeadsToTheNearestPlaceYouHaveNotBeenTo() {
		List<Point> row = row();
		boolean[] done = new boolean[10];
		assertEquals(3, RouteBrain.nearestOpen(row, done, at(31, 0)));
		done[3] = true;
		assertEquals(4, RouteBrain.nearestOpen(row, done, at(36, 0)));
		assertEquals(2, RouteBrain.reachedAny(row, done, at(20, 1), 3.2, SEEN));
		assertEquals(-1, RouteBrain.reachedAny(row, done, at(30, 1), 3.2, SEEN), "been there already");
		// the target does not flip between two places that are about as far
		assertEquals(4, RouteBrain.target(row, done, 4, at(34, 0)));
		assertEquals(2, RouteBrain.target(row, done, 4, at(22, 0)));
		java.util.Arrays.fill(done, true);
		assertEquals(-1, RouteBrain.nearestOpen(row, done, at(0, 0)));
	}

	@Test void warpingPastAWaypointReachesIt() {
		Point p = new Point(10, 70, 0, "", -1);
		Vec3 by = RouteBrain.closest(p, new Vec3(4.5, 70.5, 1.5), new Vec3(16.5, 70.5, 1.5)); // twelve blocks in one tick, one beside it
		assertEquals(1, RouteBrain.dist(p, by), 1e-6);
		assertEquals(4, RouteBrain.dist(p, RouteBrain.closest(p, new Vec3(2.5, 70.5, 0.5), new Vec3(6.5, 70.5, 0.5))), 1e-6); // not there yet
		assertEquals(new Vec3(1, 2, 3), RouteBrain.closest(p, new Vec3(1, 2, 3), new Vec3(1, 2, 3)));
	}

	@Test void comingBack() {
		assertFalse(RouteBrain.jumped(null, at(0, 0)));
		assertFalse(RouteBrain.jumped(at(0, 0), at(5, 0)));
		assertTrue(RouteBrain.jumped(at(0, 0), at(57, 0)));
		List<Point> row = row();
		assertEquals(7, RouteBrain.rejoin(row, 2, at(70, 1)), "moved across the route: go on there");
		assertEquals(2, RouteBrain.rejoin(row, 2, at(24, 0)), "about as near to another one: the one you were heading for stays");
	}

	@Test void aShorterOrderKeepsEveryWaypointAndTheFirstOne() {
		List<Point> zigzag = List.of(p(0, 0), p(100, 0), p(10, 0), p(90, 0), p(20, 0), p(80, 0), p(30, 0), p(70, 0));
		int[] order = RouteBrain.shorter(zigzag, false);
		assertEquals(0, order[0]);
		int[] sorted = order.clone();
		java.util.Arrays.sort(sorted);
		assertArrayEquals(new int[] {0, 1, 2, 3, 4, 5, 6, 7}, sorted);
		double before = RouteBrain.tour(zigzag, new int[] {0, 1, 2, 3, 4, 5, 6, 7}, false), after = RouteBrain.tour(zigzag, order, false);
		assertEquals(100, after, 0.001, "a straight walk along the row");
		assertTrue(after < before / 3);
		// a route that is already in order stays as it is
		assertArrayEquals(new int[] {0, 1, 2, 3, 4, 5, 6, 7, 8, 9}, RouteBrain.shorter(row(), false));
		assertEquals(100, RouteBrain.longestLeg(zigzag.subList(0, 3)), 0.001);
		assertEquals(10, RouteBrain.medianLeg(row()), 0.001);
	}

	@Test void theAverageOfTheLastLaps() {
		assertEquals(0, Route.average(new long[5], 0));
		assertEquals(100, Route.average(new long[] {100, 0, 0, 0, 0}, 1));
		assertEquals(150, Route.average(new long[] {100, 200, 0, 0, 0}, 2));
		assertEquals(300, Route.average(new long[] {600, 200, 300, 400, 0}, 5));
		assertEquals(300, Route.average(new long[] {600, 200, 300, 400, 0}, 12), "more laps than are kept: the last five");
	}

	@Test void emptyWaypointsArePassedOver() {
		boolean[] gone = {false, true, true, false, true};
		assertEquals(3, RouteBrain.after(0, 1, 5, false, gone));
		assertEquals(-1, RouteBrain.after(3, 1, 5, false, gone));
		assertEquals(0, RouteBrain.after(3, 1, 5, true, gone));
		assertEquals(0, RouteBrain.after(3, -1, 5, false, gone));
		assertEquals(1, RouteBrain.after(0, 1, 5, false, null));
		assertEquals(-1, RouteBrain.after(0, 1, 2, true, new boolean[] {true, true}));
	}
}
