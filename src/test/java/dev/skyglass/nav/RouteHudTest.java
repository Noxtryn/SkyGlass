package dev.skyglass.nav;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The route's HUD card: when it is small, when you have left the route, the lap's clock, where the arrow points, and when a lap is done. */
class RouteHudTest {
	@Test void smallOnlyWhileYouKeepReachingWaypointsNearby() {
		assertTrue(RouteHud.inRhythm(12, 4_000));
		assertFalse(RouteHud.inRhythm(60, 4_000), "the next waypoint is far");
		assertFalse(RouteHud.inRhythm(12, 60_000), "nothing reached for a minute");
		assertFalse(RouteHud.off(60, 4_000), "far, but just reached one: still on the route");
		assertTrue(RouteHud.off(60, 60_000));
		assertFalse(RouteHud.off(12, 60_000), "standing next to it is not having left it");
	}

	@Test void theClock() {
		assertEquals("0:00", RouteHud.clock(0));
		assertEquals("1:42", RouteHud.clock(102_900));
		assertEquals("12:05", RouteHud.clock(725_000));
		assertEquals("–", RouteHud.clock(-1));
	}

	@Test void theArrowPointsAtTheWaypoint() {
		// yaw 0 looks south (+z): a waypoint to the south is straight ahead, one to the west (-x) on your right, one to the east on your left
		assertEquals(0f, RouteHud.bearing(0, 10, 0), 0.01f);
		assertEquals(90f, RouteHud.bearing(-10, 0, 0), 0.01f);
		assertEquals(-90f, RouteHud.bearing(10, 0, 0), 0.01f);
		assertEquals(180f, Math.abs(RouteHud.bearing(0, -10, 0)), 0.01f);
		assertEquals(0f, RouteHud.bearing(-10, 0, 90), 0.01f); // turned to the west: it is ahead now
		assertEquals(-10f, RouteHud.bearing(0, 10, 370), 0.01f); // the game's yaw is not kept within one turn
	}

	@Test void aLapEndsWhereItBeganAfterHalfTheRoute() {
		assertTrue(Route.lapDone(3, 3, 20, 20));
		assertTrue(Route.lapDone(3, 3, 12, 20), "waypoints skipped on the way still make a lap");
		assertFalse(Route.lapDone(3, 3, 1, 20), "stepping back onto the same waypoint is no lap");
		assertFalse(Route.lapDone(4, 3, 20, 20));
		assertTrue(Route.lapDone(0, 0, 2, 3), "a route of three points");
	}
}
