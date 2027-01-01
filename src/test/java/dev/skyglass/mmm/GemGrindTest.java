package dev.skyglass.mmm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.board.Island;
import dev.skyglass.data.Prices;
import dev.skyglass.track.ProfitRules.Activity;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** 31.12.2026: gemstones on a card of their own. */
class GemGrindTest {
	private static final String[] GEMS = {"RUBY", "AMBER", "SAPPHIRE", "JADE", "AMETHYST", "TOPAZ", "JASPER", "OPAL", "AQUAMARINE", "CITRINE", "ONYX", "PERIDOT"};

	@Test void everyGemstoneIsOnTheOneCardAndNothingElse() {
		for (String q : new String[] {"ROUGH", "FLAWED", "FINE", "FLAWLESS", "PERFECT"}) for (String g : GEMS) {
			String id = q + "_" + g + "_GEM";
			assertTrue(Grinds.GEMS.takes(Activity.MINING, Island.MINESHAFT, id), id);
			assertFalse(Grinds.MINING.takes(Activity.MINING, Island.MINESHAFT, id), id);
		}
		for (String id : new String[] {"GEMSTONE_MIXTURE", "UMBER_KEY", "ENCHANTED_UMBER", "MITHRIL_ORE", "GLACITE", "JADE_CRYSTAL", "GEMSTONE_GAUNTLET", "SKYBLOCK_GEM"}) {
			assertFalse(Grinds.GEMS.takes(Activity.MINING, Island.DWARVEN, id), id);
			assertTrue(Grinds.MINING.takes(Activity.MINING, Island.DWARVEN, id), id);
		}
	}

	@Test void theSacksOtherNameIsTheSameStone() {
		assertEquals("ROUGH_JADE_GEM", Grind.gem("ROUGH_JADE_GEMSTONE", null));
		assertEquals("FINE_ONYX_GEM", Grind.gem("?", "Fine Onyx Gemstone"));
		assertTrue(Grinds.GEMS.fits("ROUGH_JADE_GEMSTONE"));
		assertFalse(Grinds.MINING.fits("ROUGH_JADE_GEMSTONE"));
	}

	@Test void aMilestoneIsCelebratedOnce() {
		var d = new GemLedger.Data();
		assertEquals(0, GemLedger.reach(d, 0, false, true), "no prices yet");
		assertEquals(0, GemLedger.reach(d, 812e6, true, true), "what was there before is no event");
		assertEquals(0, GemLedger.reach(d, 999e6, true, true));
		assertEquals(0, GemLedger.reach(d, 1.01e9, true, false), "a price rose while you stood still");
		assertEquals(1e9, GemLedger.reach(d, 1.02e9, true, true));
		assertEquals(0, GemLedger.reach(d, 0.98e9, true, true));
		assertEquals(0, GemLedger.reach(d, 1.03e9, true, true), "the price fell and rose again");
		assertEquals(5e9, GemLedger.reach(d, 6e9, true, true), "two at once: the higher one");
	}

	@Test void theWayGoesToFiveTrillion() {
		assertEquals(1e6, GemLedger.next(0));
		assertEquals(5e12, GemLedger.next(3e12));
		assertEquals(5e12, GemLedger.next(9e12));
		assertEquals("2.5T", Prices.fmt(2.5e12));
		assertEquals("999B", Prices.fmt(999e9));
		for (int i = 1; i < GemLedger.MILESTONES.length; i++) assertTrue(GemLedger.MILESTONES[i] > GemLedger.MILESTONES[i - 1]);
	}

	@Test void whatNobodyTimedIsInNoRate() {
		MoneySession all = MoneySession.allTime("Gem test", 0);
		all.start(Map.of(), Map.of(), 10_000_000);
		all.unmeasured(8_000_000);
		all.update(3_600_000);
		assertEquals(10_000_000, all.profit());
		assertEquals(2_000_000, all.perHour(), 1);
	}

	@Test void itStandsBeforeTheMiningCard() {
		assertNotNull(Grinds.GEMS);
		assertTrue(Grinds.ALL.indexOf(Grinds.GEMS) < Grinds.ALL.indexOf(Grinds.MINING));
		assertTrue(Grinds.GEMS.dominant(0));
		assertFalse(Grinds.GEMS.active(System.currentTimeMillis()), "nothing mined");
	}
}
