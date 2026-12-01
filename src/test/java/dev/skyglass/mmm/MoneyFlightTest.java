package dev.skyglass.mmm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;

class MoneyFlightTest {
	@Test void swarmCreditsEachPieceOnlyAtItsArrival() {
		var f = new MoneyFlight(1000, 5, 20);
		assertEquals(0, f.landed(999));
		assertEquals(1, f.landed(1000));
		assertEquals(2, f.landed(1039));
		assertEquals(3, f.landed(1040));
		assertEquals(1080, f.lastLanding());
		assertEquals(5, f.landed(1080));
		assertEquals(5, f.landed(5000));
		assertEquals(1000, f.remaining(1000, 999), 0.001);
		assertEquals(400, f.remaining(1000, 1040), 0.001);
		assertEquals(0, f.remaining(1000, 1080), 0.001);
	}

	@Test void overlappingSwarmAmountsStayIndependent() {
		var a = new MoneyFlight(1000, 5, 20);
		var b = new MoneyFlight(1030, 3, 30);
		assertEquals(1000, a.remaining(1000, 1040) + b.remaining(900, 1040), 0.001);
		assertEquals(300, a.remaining(1000, 1080) + b.remaining(900, 1080), 0.001);
		assertEquals(0, a.remaining(1000, 1090) + b.remaining(900, 1090), 0.001);
	}

	@Test void onePieceAndInvalidTiming() {
		var f = new MoneyFlight(1000, 1, 18);
		assertEquals(1000, f.lastLanding());
		assertEquals(42, f.remaining(42, 999), 0.001);
		assertEquals(0, f.remaining(42, 1000), 0.001);
		assertThrows(IllegalArgumentException.class, () -> new MoneyFlight(0, 0, 18));
		assertThrows(IllegalArgumentException.class, () -> new MoneyFlight(0, 3, 0));
	}
}
