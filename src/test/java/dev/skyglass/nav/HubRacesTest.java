package dev.skyglass.nav;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** 5.6: Guildford's races in the Dungeon Hub, points from the SkyHanni-REPO (MIT, data/dungeon_hub_races.json). */
class HubRacesTest {
	@Test
	void threeRacesFromOnePlate() {
		List<RaceTracker.Route> r = HubRaces.routes();
		assertEquals(3, r.size());
		double[] start = r.get(0).pts()[0];
		for (RaceTracker.Route x : r) {
			assertTrue(x.pts().length > 40, x.name());
			assertEquals(start[0], x.pts()[0][0]);
			assertEquals(start[2], x.pts()[0][2]);
		}
		assertTrue(r.stream().anyMatch(x -> x.name().equals("Precursor Ruins")));
	}

	@Test
	void theActionBarNamesTheRace() {
		assertEquals("Precursor Ruins", HubRaces.raceIn("§d§lPRECURSOR RUINS RACE §e00:05.443            §b1577/1577✎ Mana"));
		assertEquals("Giant Mushroom", HubRaces.raceIn("GIANT MUSHROOM RACE 01:12.004"));
		assertEquals("Crystal Core", HubRaces.raceIn("§d§lCRYSTAL CORE RACE §e00:00.050"));
		assertEquals(null, HubRaces.raceIn("1577/1577✎ Mana     +12 Combat (3%)"));
	}

	@Test
	void theNamedRaceKeepsOnlyItsWayEvenWhereWaysOverlap() {
		List<RaceTracker.Route> routes = HubRaces.routes();
		RaceTracker t = new RaceTracker(routes);
		int crystal = -1;
		for (int i = 0; i < routes.size(); i++) if (routes.get(i).name().equals("Crystal Core")) crystal = i;
		double[][] p = routes.get(crystal).pts();
		t.update(p[0][0], p[0][1], p[0][2], 0);
		t.only("Crystal Core");
		assertEquals(1, t.live().size(), "on the plate, once the game names it");
		assertEquals(crystal, t.live().get(0)[0]);
		long now = 0;
		for (int k = 1; k < 8; k++) { // the first stretch, shared with Giant Mushroom
			t.update(p[k][0], p[k][1], p[k][2], now += 500);
			t.only("Crystal Core");
		}
		assertEquals(1, t.live().size());
		assertEquals(crystal, t.live().get(0)[0]);
		t.only("Nowhere");
		assertEquals(1, t.live().size(), "an unknown name changes nothing");
	}

	@Test
	void namesReadWell() {
		assertEquals("Giant Mushroom", HubRaces.title("giant_mushroom"));
	}

	@Test
	void theWayYouRunIsKeptTheOthersDrop() {
		List<RaceTracker.Route> routes = HubRaces.routes();
		RaceTracker t = new RaceTracker(routes);
		double[] s = routes.get(0).pts()[0];
		t.update(s[0], s[1], s[2], 0);
		assertEquals(3, t.live().size(), "on the plate every race is armed");
		int pick = 0;
		for (int i = 0; i < routes.size(); i++) if (routes.get(i).name().equals("Precursor Ruins")) pick = i;
		double[][] p = routes.get(pick).pts();
		long now = 0;
		for (int k = 1; k < 10; k++) {
			now += 500;
			t.update(p[k][0], p[k][1], p[k][2], now);
		}
		assertEquals(1, t.live().size(), "the other two went south");
		assertEquals(pick, t.live().get(0)[0]);
		assertEquals(9, t.live().get(0)[1]);
		for (int k = 10; k < p.length; k++) t.update(p[k][0], p[k][1], p[k][2], now += 500);
		assertEquals(0, t.live().size(), "at the finish the way is done");
	}

	@Test
	void leavingTheWayOrWaitingEndsIt() {
		List<RaceTracker.Route> routes = HubRaces.routes();
		RaceTracker t = new RaceTracker(routes);
		double[] s = routes.get(0).pts()[0];
		t.update(s[0], s[1], s[2], 0);
		t.update(s[0] + 100, s[1], s[2], 1000);
		assertEquals(0, t.live().size(), "far off every way");
		t.update(s[0], s[1], s[2], 2000);
		t.update(s[0] + 3, s[1], s[2], 3000); // just off the plate, standing still
		assertEquals(3, t.live().size());
		t.update(s[0] + 3, s[1], s[2], 3000 + RaceTracker.IDLE_MS + 1);
		assertEquals(0, t.live().size(), "no point reached for long");
	}
}
