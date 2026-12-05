package dev.skyglass.nav;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.ai.RouteText.Point;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Recording a route: its name, when a spot is a new waypoint, and what counts as a warp. */
class RouteRecorderTest {
	@Test void theFirstNameNoRouteHas() {
		assertEquals("Recorded route", RouteRecorder.name(List.of()));
		assertEquals("Recorded route 2", RouteRecorder.name(List.of("Recorded route", "Fig")));
		assertEquals("Recorded route 3", RouteRecorder.name(List.of("Recorded route", "Recorded route 2")));
		assertEquals("Recorded route", RouteRecorder.name(List.of("Recorded route 2")));
	}

	@Test void notTheSameSpotTwice() {
		List<Point> one = List.of(new Point(10, 70, 10, "1", -1));
		assertTrue(RouteRecorder.fresh(List.of(), 10, 70, 10));
		assertFalse(RouteRecorder.fresh(one, 10, 70, 10), "the same block");
		assertFalse(RouteRecorder.fresh(one, 11, 71, 9), "right beside it");
		assertTrue(RouteRecorder.fresh(one, 12, 70, 10));
		assertTrue(RouteRecorder.fresh(one, 10, 73, 10), "the block above the next one up");
	}

	@Test void aWarpIsNotAStep() {
		assertFalse(RouteRecorder.warped(null, new Vec3(0, 70, 0)));
		assertFalse(RouteRecorder.warped(new Vec3(0, 70, 0), new Vec3(0.3, 70, 0.3)));
		assertFalse(RouteRecorder.warped(new Vec3(0, 70, 0), new Vec3(4, 70, 0)), "a dash or a fall");
		assertTrue(RouteRecorder.warped(new Vec3(0, 70, 0), new Vec3(12, 71, 3)));
	}
}
