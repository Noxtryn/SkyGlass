package dev.skyglass.board;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** 4.28: the SkyBlock calendar and the time to the next mayor. */
class SkyCalendarTest {
	@Test void daysMonthsAndYears() {
		assertEquals("Early Spring 1st", SkyCalendar.at(SkyCalendar.EPOCH_MS).text());
		assertEquals("Early Spring 2nd", SkyCalendar.at(SkyCalendar.EPOCH_MS + SkyCalendar.DAY_MS).text());
		assertEquals("Early Spring 11th", SkyCalendar.at(SkyCalendar.EPOCH_MS + 10 * SkyCalendar.DAY_MS).text());
		assertEquals("Late Spring 23rd", SkyCalendar.at(SkyCalendar.EPOCH_MS + 2 * SkyCalendar.MONTH_MS + 22 * SkyCalendar.DAY_MS).text());
		SkyCalendar.Date d = SkyCalendar.at(SkyCalendar.EPOCH_MS + SkyCalendar.YEAR_MS + SkyCalendar.MONTH_MS);
		assertEquals(2, d.year());
		assertEquals(2, d.month());
		assertEquals(1, d.day());
		assertEquals("Early Spring 1st", SkyCalendar.at(0).text(), "before the start counts as the start");
	}

	@Test void theMayorChangesAtLateSpring27th() {
		long change = SkyCalendar.EPOCH_MS + 2 * SkyCalendar.MONTH_MS + 26 * SkyCalendar.DAY_MS;
		assertEquals(60_000, SkyCalendar.msUntilMayorChange(change - 60_000));
		assertEquals(SkyCalendar.YEAR_MS, SkyCalendar.msUntilMayorChange(change), "at the moment itself: the next one");
		assertEquals("Late Spring 27th", SkyCalendar.at(change).text());
	}
}
