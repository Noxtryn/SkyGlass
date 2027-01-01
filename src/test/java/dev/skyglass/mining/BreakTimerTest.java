package dev.skyglass.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** Tick gliding: when a gemstone turns green. A block that takes the server 400 ms, a round trip of 100: you see it gone after 500. */
class BreakTimerTest {
	private static BreakTimer.Run run(double takes) {
		return new BreakTimer.Run(BlockPos.ZERO, null, "", false, 1000, takes);
	}

	@Test void greenOneRoundTripBeforeItIsGone() {
		var r = run(400);
		assertFalse(r.green(1399.9, 100));
		assertTrue(r.green(1400, 100)); // at once, nothing added
		assertFalse(run(0).green(9999, 100)); // not known: nothing is claimed
	}

	@Test void leftInTimeItStaysGreenLeftTooEarlyItDoesNot() {
		var r = run(400);
		r.left = 1410;
		assertTrue(r.green(1500, 100));
		assertFalse(r.green(1800, 100)); // it did not break after all
		var early = run(400);
		early.left = 1390;
		assertFalse(early.green(1450, 100));
	}

	@Test void theCracksTellAKindThatWasNeverTimed() {
		var r = run(0);
		r.crack(1, 1140, 100); // too early to tell
		assertEquals(0, r.takes);
		r.crack(5, 1300, 100); // half of it after 200 ms on the server
		assertEquals(400, r.takes, 1e-6);
		var known = run(300);
		known.crack(5, 1300, 100);
		assertEquals(300, known.takes, 1e-6); // what was measured is better
	}
}
