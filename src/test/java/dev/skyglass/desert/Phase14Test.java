package dev.skyglass.desert;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Phase 14 (5.2): Trevor's hunts of a session as scoreboard rows. */
class Phase14Test {
	@Test void huntsAndPelts() {
		PeltGuide.count(1, 4); // a Trackable animal, 4 pelts
		PeltGuide.count(4, 9); // an Elusive one
		assertEquals("2 hunts · 13 pelts", PeltGuide.sessionRow(), "no rate in the first five minutes");
		assertEquals("Trackable 1 · Elusive 1", PeltGuide.raritiesRow());
	}
}
