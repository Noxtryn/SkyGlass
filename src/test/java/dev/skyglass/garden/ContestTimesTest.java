package dev.skyglass.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.events.SbTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

/** 6.12.2026 (docs/PHASES-53.md phase 2): Jacob's "Upcoming Contests" dates ("Summer 4th", as recorded) in real time. */
class ContestTimesTest {
	/** Five minutes into Summer 1st of year 11. */
	private static final long NOW = SbTime.EPOCH_MS + 10 * SbTime.YEAR_MS + SbTime.dayOfYear(5, 1) + 5 * 60_000L;

	@Test
	void aDayLaterThisYear() {
		long at = ContestTimes.start("Summer 4th", NOW);
		assertEquals(SbTime.EPOCH_MS + 10 * SbTime.YEAR_MS + SbTime.dayOfYear(5, 4), at);
		assertEquals(55 * 60_000L, at - NOW, "three SkyBlock days are an hour, five minutes of it gone");
		assertTrue(ContestTimes.when(at, NOW, ZoneOffset.UTC).matches(" · \\d{2}:\\d{2} \\(in 55m\\)"), ContestTimes.when(at, NOW, ZoneOffset.UTC));
	}

	@Test
	void aDayThatIsOverComesNextYear() {
		// Early Spring 1st of year 11 is long over on Summer 1st: the next one starts year 12
		assertEquals(SbTime.EPOCH_MS + 11 * SbTime.YEAR_MS, ContestTimes.start("Early Spring 1st", NOW));
	}

	@Test
	void theDayThatRunsIsNow() {
		long at = ContestTimes.start("Summer 1st", NOW);
		assertEquals(NOW - 5 * 60_000L, at, "the contest of today started five minutes ago");
		assertEquals(" · now", ContestTimes.when(at, NOW, ZoneOffset.UTC));
	}

	@Test
	void otherLinesAreNoDays() {
		assertEquals(-1, ContestTimes.start("Carrot", NOW));
		assertEquals(-1, ContestTimes.start("Schedule", NOW));
		assertEquals(-1, ContestTimes.start("Summer 40th", NOW));
		assertTrue(ContestTimes.start("Late Winter 31st", NOW) > NOW);
	}
}
