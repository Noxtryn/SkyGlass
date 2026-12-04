package dev.skyglass.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** 4.10: a download that failed is left alone for longer each time - never again every minute. */
class UpdateRetryTest {
	private static final long MIN = 60_000;

	@Test
	void waitsLongerEachTime() {
		assertEquals(10 * MIN, UpdateCheck.retryAfterMs(1));
		assertEquals(20 * MIN, UpdateCheck.retryAfterMs(2));
		assertEquals(40 * MIN, UpdateCheck.retryAfterMs(3));
		assertEquals(160 * MIN, UpdateCheck.retryAfterMs(5));
	}

	@Test
	void sixHoursAtMostAndNeverLessThanTenMinutes() {
		assertEquals(360 * MIN, UpdateCheck.retryAfterMs(7));
		assertEquals(360 * MIN, UpdateCheck.retryAfterMs(500));
		assertEquals(10 * MIN, UpdateCheck.retryAfterMs(0));
		assertEquals(10 * MIN, UpdateCheck.retryAfterMs(-3));
		for (int n = 1; n < 40; n++) assertTrue(UpdateCheck.retryAfterMs(n + 1) >= UpdateCheck.retryAfterMs(n));
	}

	@Test
	void versionsCompareByNumber() {
		assertTrue(UpdateCheck.compare("4.10", "4.9") > 0, "4.10 is newer than 4.9");
		assertTrue(UpdateCheck.compare("4.9", "4.9") == 0);
		assertTrue(UpdateCheck.compare("5.0", "4.10") > 0);
	}
}
