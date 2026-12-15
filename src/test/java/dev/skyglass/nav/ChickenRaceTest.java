package dev.skyglass.nav;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 11.12.2026: the Chicken Race in Jerry's Workshop - the same tracker as Guildford's races, one route, the stretch you are on. */
class ChickenRaceTest {
	/** Made-up points for the logic only; the real ones come from the owner's recording. */
	private static List<RaceTracker.Route> route() {
		return ChickenRace.parse(new StringReader("{\"points\":[\"0:100:0\",\"0:101:5\",\"3:102:9\",\"6:104:12\",\"10:105:12\",\"14:107:12\"]}"));
	}

	@Test
	void shippedFileReads() {
		List<RaceTracker.Route> r = ChickenRace.routes(); // empty until the recording is in, never a crash
		assertTrue(r.isEmpty() || r.getFirst().pts().length > 1);
	}

	@Test
	void pointsAreBlockMiddles() {
		List<RaceTracker.Route> r = route();
		assertEquals(1, r.size());
		assertEquals(6, r.getFirst().pts().length);
		assertEquals(0.5, r.getFirst().pts()[0][0]);
		assertEquals(100.0, r.getFirst().pts()[0][1]);
	}

	@Test
	void tooFewPointsIsNoRace() {
		assertTrue(ChickenRace.parse(new StringReader("{\"points\":[\"0:100:0\"]}")).isEmpty());
		assertTrue(ChickenRace.parse(new StringReader("{\"points\":[]}")).isEmpty());
		assertTrue(ChickenRace.parse(new StringReader("{}")).isEmpty());
	}

	@Test
	void sectionCountsTheStretches() {
		RaceTracker.Route r = route().getFirst();
		assertEquals("1 / 5", ChickenRace.section(r, 0));
		assertEquals("3 / 5", ChickenRace.section(r, 2));
		assertEquals("5 / 5", ChickenRace.section(r, 4));
		assertEquals("5 / 5", ChickenRace.section(r, 5), "never past the last stretch");
	}

	@Test
	void runningTheWayMovesTheSection() {
		List<RaceTracker.Route> routes = route();
		RaceTracker t = new RaceTracker(routes);
		double[][] p = routes.getFirst().pts();
		t.update(p[0][0], p[0][1], p[0][2], 0);
		assertEquals(0, t.live().getFirst()[1], "armed on the start");
		t.update(p[1][0], p[1][1], p[1][2], 500);
		t.update(p[2][0], p[2][1], p[2][2], 1000);
		assertEquals(2, t.live().getFirst()[1]);
		assertEquals("3 / 5", ChickenRace.section(routes.getFirst(), t.live().getFirst()[1]));
		t.update(p[5][0], p[5][1], p[5][2], 1500);
		assertTrue(t.live().isEmpty(), "at the finish the way is done");
	}

	@Test
	void fallingOffEndsIt() {
		List<RaceTracker.Route> routes = route();
		RaceTracker t = new RaceTracker(routes);
		double[] s = routes.getFirst().pts()[0];
		t.update(s[0], s[1], s[2], 0);
		t.update(s[0] + 40, s[1] - 30, s[2], 500);
		assertTrue(t.live().isEmpty());
	}
}
