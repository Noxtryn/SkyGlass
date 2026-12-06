package dev.skyglass.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** 6.12.2026 (asked for: farming weight and leaderboards). The answers are built after Elite's API description (openapi/public-v1.json); no player's data is in here. */
class FarmWeightTest {
	@Test
	void whatACropWeighs() {
		for (Crop c : Crop.values()) assertTrue(FarmWeight.of(c, 1_000_000) > 1, c + " has a number in farming_weight.json");
		assertEquals(10.0, FarmWeight.of(Crop.WHEAT, 1_000_000), 1e-9);
		assertEquals(1.0, FarmWeight.of(Crop.MELON, 488_435.88), 1e-9);
		assertEquals(0, FarmWeight.of(null, 1_000_000));
		double before = FarmWeight.session();
		FarmWeight.add(Crop.WHEAT, 250_000);
		FarmWeight.add(Crop.WHEAT, -5);
		FarmWeight.add(null, 100);
		assertEquals(before + 2.5, FarmWeight.session(), 1e-9);
		assertEquals(250_000, FarmWeight.farmed(Crop.WHEAT));
	}

	@Test
	void elitesNamesForTheCrops() {
		assertEquals("cocoa", EliteRanks.board(Crop.COCOA_BEANS));
		assertEquals("sugarcane", EliteRanks.board(Crop.SUGAR_CANE));
		assertEquals("netherwart", EliteRanks.board(Crop.NETHER_WART));
		assertEquals("wildrose", EliteRanks.board(Crop.WILD_ROSE));
		assertEquals("wheat", EliteRanks.board(Crop.WHEAT));
	}

	private static final String PLACE = """
			{"notice":{"terms":"https://eliteskyblock.com/apiterms"},"rank":1200,"amount":2000.5,"initialAmount":0,"minAmount":500,"upcomingRank":1199,
			"upcomingPlayers":[{"rank":1198,"ign":"Second","amount":2010.0},{"rank":1199,"ign":"First","amount":2003.5},{"rank":1197,"ign":null,"amount":2050}],"disabled":false}""";

	@Test
	void whereYouStandAndWhoIsNext() {
		EliteRanks.Place p = EliteRanks.place(PLACE, 3.0);
		assertEquals(1200, p.rank());
		assertEquals(500, p.minimum());
		assertEquals(3.0, p.had());
		assertEquals(List.of("First", "Second", "?"), p.ahead().stream().map(EliteRanks.Entry::name).toList(), "the nearest first");
		// as Elite has you, then past the first, then past all three it named
		assertEquals("First", EliteRanks.next(p, 2000.5).name());
		assertEquals(1200, EliteRanks.rank(p, 2000.5));
		assertEquals("Second", EliteRanks.next(p, 2004).name());
		assertEquals(1199, EliteRanks.rank(p, 2004));
		assertNull(EliteRanks.next(p, 3000));
		assertEquals(1197, EliteRanks.rank(p, 3000));
	}

	@Test
	void belowTheLeaderboardsLeast() {
		EliteRanks.Place p = EliteRanks.place("{\"rank\":-1,\"amount\":0,\"minAmount\":500}", 0);
		assertTrue(EliteRanks.rank(p, 120) < 1);
		assertTrue(EliteRanks.rank(p, 600) < 1, "Elite has not ranked you yet, and nobody is known ahead");
		assertNull(EliteRanks.next(p, 120));
	}

	@Test
	void theFirstPlaces() {
		List<EliteRanks.Entry> top = EliteRanks.top("{\"id\":\"wheat\",\"offset\":0,\"entries\":[{\"ign\":\"A\",\"amount\":3000000},{\"ign\":\"B\",\"amount\":2000000}]}");
		assertEquals(List.of(new EliteRanks.Entry(1, "A", 3_000_000), new EliteRanks.Entry(2, "B", 2_000_000)), top);
		assertTrue(EliteRanks.top("{\"entries\":null}").isEmpty());
	}

	@Test
	void theTotalOfAProfile() {
		assertEquals(1234.56, EliteRanks.weight("{\"profileId\":\"x\",\"farmingWeight\":{\"totalWeight\":1234.56,\"lastUpdated\":1}}"));
		assertEquals(-1, EliteRanks.weight("{\"profileId\":\"x\"}"));
		assertEquals(-1, EliteRanks.weight("{\"farmingWeight\":null}"));
	}

	/** Elite's terms: a public project asks them first. Whoever changes this has their yes - and reads docs/ELITE.md for what else changes then. */
	@Test
	void thePublicEditionsDoNotAskElite() {
		assertEquals(false, EliteRanks.PERMITTED);
	}
}
