package dev.skyglass.mmm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.board.Island;
import dev.skyglass.track.ProfitRules;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** 4.17: which drop belongs to which method. */
class GrindTest {
	@Test void countsFromWhereTheSessionBegan() {
		org.junit.jupiter.api.Assertions.assertEquals(3, Grinds.since(10, 7));
		org.junit.jupiter.api.Assertions.assertEquals(2, Grinds.since(2, 7), "a count that started over counts whole");
		org.junit.jupiter.api.Assertions.assertEquals(0, Grinds.since(7, 7));
	}

	@Test void aDropGoesToTheMethodOfItsActivityAndPlace() {
		assertTrue(Grinds.MINING.takes(ProfitRules.Activity.MINING, Island.HOLLOWS));
		assertTrue(Grinds.MINING.takes(ProfitRules.Activity.MINING, Island.DEEP_CAVERNS), "there is no other card for it any more");
		assertFalse(Grinds.MINING.takes(ProfitRules.Activity.FARMING, Island.HOLLOWS));
		assertTrue(Grinds.ZEALOTS.takes(ProfitRules.Activity.COMBAT, Island.END));
		assertFalse(Grinds.ZEALOTS.takes(ProfitRules.Activity.COMBAT, Island.HUB));
		assertFalse(Grinds.ZEALOTS.takes(ProfitRules.Activity.SLAYER, Island.END));
		assertTrue(Grinds.SLAYER.takes(ProfitRules.Activity.SLAYER, Island.END));
		assertTrue(Grinds.FARMING.takes(ProfitRules.Activity.FARMING, Island.GARDEN));
		assertTrue(Grinds.FISHING.takes(ProfitRules.Activity.FISHING, Island.CRIMSON));
		assertFalse(Grinds.FISHING.takes(ProfitRules.Activity.FISHING, Island.CATACOMBS));
	}

	/** 7.12.2026: the tracker's own card is gone - whatever it books has exactly one card, wherever it happens. */
	@Test void everyActivityHasExactlyOneCardEverywhere() {
		for (ProfitRules.Activity a : ProfitRules.Activity.values()) {
			for (Island is : Island.values()) {
				if (is == Island.CATACOMBS || is == Island.KUUDRA) continue;
				for (String id : new String[] {"FINE_JADE_GEM", "ENCHANTED_UMBER"}) assertEquals(1, Grinds.ALL.stream().filter(g -> g.takes(a, is, id)).count(), id + ", " + a + " on " + is);
			}
		}
	}

	@Test void allTimeGoesOnWhereItStood() {
		MoneySession all = MoneySession.allTime("Mining", 0xFF0000);
		assertFalse(all.hasItems());
		all.start(Map.of("JADE", 40L, "GONE", 0L), Map.of("JADE", "Fine Jade"), 5_000_000);
		assertTrue(all.hasItems());
		all.update(3_600_000);
		assertEquals(5_000_000, all.profit(), "without prices only the coins are worth something");
		assertEquals(5_000_000, all.shownValue(), "the number stands there at once, it does not run up from nothing after a restart");
		assertEquals(10e6, all.nextGoal(), "and what was reached before is no goal any more");
		assertEquals(0, all.milestoneAt());
		all.gain("JADE", "Fine Jade", 2);
		all.update(3_600_000);
		assertEquals(1, all.lines().size());
		assertEquals(42, all.lines().get(0).count());
		all.gain("JADE", "Fine Jade", -40); // a craft took them
		all.update(3_600_000);
		assertEquals(2, all.lines().get(0).count());
	}

	@Test void namesThatFitTheCard() {
		assertEquals("Fine Topaz", Grind.shortName("Fine Topaz Gemstone"));
		assertEquals("Glossy Gemstone", Grind.shortName("Glossy Gemstone"), "its own name");
		assertEquals("Umber Key", Grind.shortName("Umber Key"));
		assertEquals("2h 5m", Grind.time(125 * 60_000));
		assertEquals("12m", Grind.time(12 * 60_000 + 59_000));
	}
}
