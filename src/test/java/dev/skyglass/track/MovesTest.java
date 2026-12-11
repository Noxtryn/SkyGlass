package dev.skyglass.track;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.skyglass.track.Moves.Line;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** What you sold stays counted; what the sack pressed or what only moved between the inventory and the sacks does not count twice. */
class MovesTest {
	private static final long T = 1_000_000;
	private final Moves moves = new Moves();
	/** The profit as the tracker books it: never below nothing. */
	private final Map<String, Long> profit = new HashMap<>();

	private static Line l(String id, long n) {
		return new Line(id, id, n);
	}

	private void sacks(long now, Line... lines) {
		for (Line b : moves.sacks(List.of(lines), now)) profit.merge(b.id(), b.delta(), (a, d) -> Math.max(0, a + d));
	}

	/** Something comes into the inventory and fits what is done. */
	private void pickup(String id, long n, long now) {
		long fresh = moves.came(id, n, now);
		if (fresh <= 0) return;
		profit.merge(id, fresh, Long::sum);
		moves.counted(id, fresh, now);
	}

	private long has(String id) {
		return profit.getOrDefault(id, 0L);
	}

	@Test
	void whatIsSoldFromTheSacksStaysCounted() {
		// 7.12.2026, his log: 433 Fine gemstones mined, taken out in the sack's menu and sold - "[Sacks] -433 items. (Last 7s.) -15.7M coins"
		sacks(T, l("FINE_ONYX_GEM", 201), l("FINE_CITRINE_GEM", 126), l("FINE_AQUAMARINE_GEM", 42), l("FINE_PERIDOT_GEM", 64));
		sacks(T + 60_000, l("FINE_ONYX_GEM", -201), l("FINE_CITRINE_GEM", -126), l("FINE_AQUAMARINE_GEM", -42), l("FINE_PERIDOT_GEM", -64));
		assertEquals(Map.of("FINE_ONYX_GEM", 201L, "FINE_CITRINE_GEM", 126L, "FINE_AQUAMARINE_GEM", 42L, "FINE_PERIDOT_GEM", 64L), profit);
		sacks(T + 90_000, l("FINE_ONYX_GEM", 2)); // and what is mined afterwards is added to it
		assertEquals(203, has("FINE_ONYX_GEM"));
	}

	@Test
	void whatTheSackPressesCountsAsWhatItBecame() {
		// "+5,745 items, -5,920 items. (Last 30s.)": 72 x 80 Rough became Flawed, 2 x 80 Flawed became Fine, the other Flawed are Pristine's
		sacks(T, l("ROUGH_ONYX_GEM", 4903), l("FLAWED_ONYX_GEM", 840), l("FINE_ONYX_GEM", 2), l("ROUGH_ONYX_GEM", -5760), l("FLAWED_ONYX_GEM", -160));
		assertEquals(0, has("ROUGH_ONYX_GEM"), "the rest of them was there before");
		assertEquals(680, has("FLAWED_ONYX_GEM"));
		assertEquals(2, has("FINE_ONYX_GEM"));
		sacks(T + 30_000, l("ROUGH_ONYX_GEM", 1000), l("FLAWED_ONYX_GEM", 12), l("ROUGH_ONYX_GEM", -960));
		assertEquals(40, has("ROUGH_ONYX_GEM"));
		assertEquals(692, has("FLAWED_ONYX_GEM"));
	}

	@Test
	void aSaleInTheSameMessageAsThePress() {
		sacks(T, l("FLAWED_ONYX_GEM", 5000), l("FINE_ONYX_GEM", 60));
		sacks(T + 30_000, l("ROUGH_ONYX_GEM", 4960), l("FLAWED_ONYX_GEM", 62), l("ROUGH_ONYX_GEM", -4960), l("FLAWED_ONYX_GEM", -5062), l("FINE_ONYX_GEM", -60));
		assertEquals(0, has("ROUGH_ONYX_GEM"), "pressed");
		assertEquals(5062, has("FLAWED_ONYX_GEM"), "sold");
		assertEquals(60, has("FINE_ONYX_GEM"), "sold");
	}

	@Test
	void whatOnlyComesOutOfTheSacksIsNoGain() {
		sacks(T, l("ENCHANTED_MITHRIL", 500));
		pickup("ENCHANTED_MITHRIL", 64, T + 50_000); // /gfs: it is in the inventory at once, the sacks tell of it a while later
		assertEquals(564, has("ENCHANTED_MITHRIL"));
		sacks(T + 75_000, l("ENCHANTED_MITHRIL", -64));
		assertEquals(500, has("ENCHANTED_MITHRIL"));
		sacks(T + 100_000, l("ENCHANTED_MITHRIL", -64)); // the message was quicker than the look at the inventory
		pickup("ENCHANTED_MITHRIL", 64, T + 100_200);
		assertEquals(500, has("ENCHANTED_MITHRIL"));
		pickup("ENCHANTED_MITHRIL", 3, T + 110_000); // found
		assertEquals(503, has("ENCHANTED_MITHRIL"));
	}

	@Test
	void whatIsPutBackIntoTheSacksIsNoGain() {
		sacks(T, l("ENCHANTED_MITHRIL", 500));
		sacks(T + 10_000, l("ENCHANTED_MITHRIL", -320)); // taken out in the menu
		moves.went("ENCHANTED_MITHRIL", 120, T + 60_000); // the rest put back
		sacks(T + 85_000, l("ENCHANTED_MITHRIL", 130)); // ten more were mined in that time
		assertEquals(510, has("ENCHANTED_MITHRIL"));
		sacks(T + 115_000, l("ENCHANTED_MITHRIL", 20));
		assertEquals(530, has("ENCHANTED_MITHRIL"));
	}

	@Test
	void whatAnInventoryCraftTookFromTheSacksComesOff() {
		sacks(T, l("DIAMOND", 400));
		moves.owed("DIAMOND", 160, T + 5_000);
		sacks(T + 30_000, l("DIAMOND", -300)); // 160 went into the craft, the others were sold
		assertEquals(240, has("DIAMOND"));
	}

	@Test
	void aPressNeedsBothSidesAndMakesFewOutOfMany() {
		assertEquals(Map.of(), ProfitRules.pressed(Map.of(), Map.of("FINE_ONYX_GEM", 433L)));
		assertEquals(Map.of(), ProfitRules.pressed(Map.of("FLAWED_ONYX_GEM", 30L), Map.of("ROUGH_AMBER_GEM", 8000L)), "another gemstone");
		assertEquals(Map.of(), ProfitRules.pressed(Map.of("FLAWED_ONYX_GEM", 30L), Map.of("ROUGH_ONYX_GEM", 79L)));
		assertEquals(Map.of(), ProfitRules.pressed(Map.of("PUMPKIN_SEEDS", 400L), Map.of("PUMPKIN", 100L)), "taken apart");
		assertEquals(Map.of("MITHRIL_ORE", 320L), ProfitRules.pressed(Map.of("ENCHANTED_MITHRIL", 2L), Map.of("MITHRIL_ORE", 350L)));
	}
}
