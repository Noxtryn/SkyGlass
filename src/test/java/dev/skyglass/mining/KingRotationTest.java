package dev.skyglass.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.events.SbTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/**
 * The King Talisman arithmetic. The order A, B, C ... below is made up for the test (the real one is not recorded yet): what is tested is
 * the counting, not Hypixel's data.
 */
class KingRotationTest {
	private static final List<String> ORDER = List.of("A", "B", "C", "D", "E");

	@Test void aSkyBlockDayIsTwentyMinutesFromTheEpoch() {
		assertEquals(0, KingRotation.day(SbTime.EPOCH_MS));
		assertEquals(0, KingRotation.day(SbTime.EPOCH_MS + SbTime.DAY_MS - 1));
		assertEquals(1, KingRotation.day(SbTime.EPOCH_MS + SbTime.DAY_MS));
		assertEquals(-1, KingRotation.day(SbTime.EPOCH_MS - 1));
		assertEquals(SbTime.EPOCH_MS + 3 * 20 * 60_000L, KingRotation.dayStart(3));
		// 11.12.2026 12:15:00 UTC is a day's start (:15, :35, :55)
		long ms = java.time.Instant.parse("2026-12-11T12:15:00Z").toEpochMilli();
		assertEquals(ms, KingRotation.dayStart(KingRotation.day(ms)));
	}

	@Test void oneKingPerDayInOrderAndRoundAgain() {
		var r = new KingRotation(ORDER, 100);
		assertEquals("A", r.kingOn(100));
		assertEquals("B", r.kingOn(101));
		assertEquals("E", r.kingOn(104));
		assertEquals("A", r.kingOn(105));
		assertEquals("E", r.kingOn(99));
		assertEquals("A", r.kingOn(95));
		assertEquals("C", r.current(KingRotation.dayStart(102) + 5 * 60_000));
	}

	@Test void nextUnspokenSkipsTheOnesYouHadAndCountsInRealTime() {
		var r = new KingRotation(ORDER, 100);
		long now = KingRotation.dayStart(101) + 7 * 60_000 + 30_000; // B's day, 12:30 left
		var n = r.nextUnspoken(now, Set.of("C", "D"));
		assertNotNull(n);
		assertEquals("E", n.king());
		assertEquals(KingRotation.dayStart(104), n.startsAt());
		assertEquals(12 * 60_000 + 30_000 + 2 * 20 * 60_000, n.in(now));
		assertEquals("52m 30s", KingRotation.countdown(n.in(now)));
		// today's King does not count as next, even if not spoken to: the card shows him as "Now"
		assertEquals("C", r.nextUnspoken(now, Set.of()).king());
		// only today's King missing: he comes again after one whole round
		var again = r.nextUnspoken(now, Set.of("A", "C", "D", "E"));
		assertEquals("B", again.king());
		assertEquals(KingRotation.dayStart(106), again.startsAt());
		assertNull(r.nextUnspoken(now, Set.copyOf(ORDER)));
		assertTrue(r.allSpoken(Set.copyOf(ORDER)));
		assertFalse(r.allSpoken(Set.of("A")));
	}

	@Test void countdownText() {
		assertEquals("0s", KingRotation.countdown(0));
		assertEquals("1s", KingRotation.countdown(1)); // rounded up: never "0s" while waiting
		assertEquals("59s", KingRotation.countdown(59_000));
		assertEquals("1m 00s", KingRotation.countdown(60_000));
		assertEquals("20m 00s", KingRotation.countdown(20 * 60_000));
		assertEquals("1h 05m", KingRotation.countdown(65 * 60_000));
	}

	@Test void learnsTheOrderFromOneWholeRoundWithoutGaps() {
		Map<Long, String> seen = new TreeMap<>();
		var truth = new KingRotation(ORDER, 100);
		for (long d = 203; d <= 208; d++) seen.put(d, truth.kingOn(d)); // D E A B C D
		var r = KingRotation.infer(seen);
		assertNotNull(r);
		assertEquals(5, r.order().size());
		for (long d = 0; d < 400; d++) assertEquals(truth.kingOn(d), r.kingOn(d));
	}

	@Test void staysUnknownWithAGapOrTooFewDays() {
		var truth = new KingRotation(ORDER, 100);
		Map<Long, String> seen = new TreeMap<>();
		for (long d = 203; d <= 207; d++) seen.put(d, truth.kingOn(d)); // one round minus the closing day
		assertNull(KingRotation.infer(seen));
		seen.remove(205L);
		seen.put(208L, truth.kingOn(208)); // D seen again, but a day between is missing
		assertNull(KingRotation.infer(seen));
		assertNull(KingRotation.infer(Map.of()));
		assertNull(KingRotation.infer(Map.of(1L, "A")));
	}

	@Test void aContradictionMeansUnknown() {
		var truth = new KingRotation(ORDER, 100);
		Map<Long, String> seen = new TreeMap<>();
		for (long d = 203; d <= 208; d++) seen.put(d, truth.kingOn(d));
		seen.put(150L, "Z"); // an old day that does not fit the round
		assertNull(KingRotation.infer(seen));
		seen.put(150L, truth.kingOn(150)); // fits: fine again
		assertNotNull(KingRotation.infer(seen));
	}
}
