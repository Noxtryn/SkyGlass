package dev.skyglass.mmm;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.board.Island;
import dev.skyglass.track.ProfitRules;
import org.junit.jupiter.api.Test;

/** 4.17: which drop belongs to which method. */
class GrindTest {
	@Test void countsFromWhereTheSessionBegan() {
		org.junit.jupiter.api.Assertions.assertEquals(3, Grinds.since(10, 7));
		org.junit.jupiter.api.Assertions.assertEquals(2, Grinds.since(2, 7), "a count that started over counts whole");
		org.junit.jupiter.api.Assertions.assertEquals(0, Grinds.since(7, 7));
	}

	@Test void aDropGoesToTheMethodOfItsActivityAndPlace() {
		assertTrue(Grinds.MINING.takes(ProfitRules.Activity.MINING, Island.HOLLOWS, "FINE_RUBY_GEM"));
		assertTrue(Grinds.MINING.takes(ProfitRules.Activity.MINING, Island.HOLLOWS, "MITHRIL_ORE"));
		assertFalse(Grinds.MINING.takes(ProfitRules.Activity.MINING, Island.HUB, "FINE_RUBY_GEM"));
		assertTrue(Grinds.ZEALOTS.takes(ProfitRules.Activity.COMBAT, Island.END, "ENDER_PEARL"));
		assertFalse(Grinds.ZEALOTS.takes(ProfitRules.Activity.COMBAT, Island.HUB, "ENDER_PEARL"));
		assertFalse(Grinds.ZEALOTS.takes(ProfitRules.Activity.SLAYER, Island.END, "NULL_SPHERE"));
		assertTrue(Grinds.SLAYER.takes(ProfitRules.Activity.SLAYER, Island.END, "NULL_SPHERE"));
		assertTrue(Grinds.FARMING.takes(ProfitRules.Activity.FARMING, Island.GARDEN, "WHEAT"));
		assertTrue(Grinds.FISHING.takes(ProfitRules.Activity.FISHING, Island.CRIMSON, "MAGMA_FISH"));
		assertFalse(Grinds.FISHING.takes(ProfitRules.Activity.FISHING, Island.CATACOMBS, "MAGMA_FISH"));
	}
}
