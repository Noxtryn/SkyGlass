package dev.skyglass.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** 1.1.2027: what pays best, from invented rounds worked out by hand. */
class ShaftLogTest {
	private static final long MIN = 60_000;
	private final ShaftLog.Data d = new ShaftLog.Data();

	private void search(int portals, int minutes, double coins) {
		ShaftLog.time(d, "Onyx", minutes * MIN);
		ShaftLog.money(d, "FINE_ONYX_GEM", coins);
		d.search.n += portals;
	}

	@Test void theSearchIsPartOfWhatAVisitCosts() {
		search(4, 40, 20e6); // 30M an hour
		for (int i = 0; i < 3; i++) ShaftLog.visit(d, "ONYX", 0, 5 * MIN, 1e6); // (5M + 1M) in 15 min: 24M an hour
		for (int i = 0; i < 3; i++) ShaftLog.visit(d, "FAIR", 2, 10 * MIN, 9e6); // (5M + 9M) in 20 min: 42M an hour
		List<ShaftLog.Way> w = ShaftLog.ways(d);
		assertEquals(List.of("With corpses", "Gemstones only", "Mineshafts"), w.stream().map(ShaftLog.Way::name).toList());
		assertEquals(42e6, w.get(0).perHour(), 1);
		assertEquals(30e6, w.get(1).perHour(), 1);
		assertEquals(24e6, w.get(2).perHour(), 1);
		assertTrue(ShaftLog.lines(d).get(1).startsWith("Best: With corpses"), ShaftLog.lines(d).toString());
	}

	@Test void tooFewRoundsSayNothing() {
		search(2, 19, 90e6);
		assertEquals(0, ShaftLog.ways(d).size());
		search(0, 1, 0);
		for (int i = 0; i < 5; i++) ShaftLog.visit(d, "RUBY", 1, MIN, 50e6);
		assertEquals(1, ShaftLog.ways(d).size(), "two portals are no average");
		assertEquals(1, ShaftLog.lines(new ShaftLog.Data()).size());
	}

	/** One minute of luck weighs one minute. */
	@Test void moneyAndTimeAreAddedNotTheRates() {
		search(0, 1, 10e6);
		search(0, 59, 20e6);
		assertEquals(30e6, ShaftLog.ways(d).get(0).perHour(), 1);
	}

	@Test void aLateSackBelongsToItsStone() {
		ShaftLog.time(d, "Ruby", 10 * MIN);
		ShaftLog.time(d, "Jade", 10 * MIN);
		ShaftLog.money(d, "ROUGH_RUBY_GEM", 3e6);
		ShaftLog.money(d, "ENCHANTED_UMBER", 1e6);
		ShaftLog.money(d, "ROUGH_RUBY_GEM", -1e6); // went into a craft
		assertEquals(2e6, d.stones.get("Ruby").coins, 1);
		assertEquals(0, d.stones.get("Jade").coins, 1);
		assertEquals(3e6, d.search.coins, 1);
	}

	@Test void theMiddleVisit() {
		assertEquals(0, ShaftLog.median(List.of()));
		assertEquals(3, ShaftLog.median(List.of(90.0, 1.0, 3.0)));
		assertEquals(2, ShaftLog.median(List.of(3.0, 1.0)));
		for (int i = 0; i < 150; i++) ShaftLog.visit(d, "", 0, MIN, i);
		assertEquals(ShaftLog.KEPT, d.visits.size());
		assertEquals(150, d.plain.n);
	}
}
