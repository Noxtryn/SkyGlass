package dev.skyglass.events;

import static dev.skyglass.events.MobWatch.Verdict.ALIVE;
import static dev.skyglass.events.MobWatch.Verdict.DOWN;
import static dev.skyglass.events.MobWatch.Verdict.UNKNOWN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** A marked mob is there, down, or nobody can tell. */
class MobWatchTest {
	@Test
	void aTagThatReadsZeroIsDownAtOnce() {
		MobWatch w = new MobWatch();
		assertEquals(ALIVE, w.look(true, false, true, false, 0));
		assertEquals(DOWN, w.look(true, true, true, false, 100));
	}

	@Test
	void aTagThatWasThereAndIsGoneWhileYouStandThere() {
		MobWatch w = new MobWatch();
		w.look(true, false, true, false, 0);
		assertEquals(UNKNOWN, w.look(false, false, true, false, 100), "it can flicker");
		assertEquals(UNKNOWN, w.look(false, false, true, false, 100 + MobWatch.GONE_MS - 1));
		assertEquals(DOWN, w.look(false, false, true, false, 100 + MobWatch.GONE_MS));
		assertTrue(w.seen());
	}

	@Test
	void nobodyThereWhenYouArrive() {
		MobWatch w = new MobWatch();
		assertEquals(UNKNOWN, w.look(false, false, false, false, 0), "still far away");
		assertEquals(UNKNOWN, w.look(false, false, false, false, 60_000));
		assertEquals(UNKNOWN, w.look(false, false, true, false, 60_100));
		assertEquals(UNKNOWN, w.look(false, false, true, false, 60_100 + MobWatch.GONE_MS), "it may still be loading");
		assertEquals(DOWN, w.look(false, false, true, false, 60_100 + MobWatch.NEVER_MS));
		assertFalse(w.seen());
	}

	@Test
	void walkingAwayStartsTheWaitAgain() {
		MobWatch w = new MobWatch();
		w.look(true, false, true, false, 0);
		w.look(false, false, true, false, 100);
		assertEquals(UNKNOWN, w.look(false, false, false, false, 5000));
		assertEquals(UNKNOWN, w.look(false, false, true, false, 5100));
		assertEquals(ALIVE, w.look(true, false, true, false, 5200), "and it is back");
		assertEquals(UNKNOWN, w.look(false, false, false, false, 6000), "a warp away");
		w.look(false, false, true, false, 9000);
		assertEquals(UNKNOWN, w.look(false, false, true, false, 9000 + MobWatch.GONE_MS), "and back again: its tag may still be loading");
		assertEquals(DOWN, w.look(false, false, true, false, 9000 + MobWatch.NEVER_MS));
		w.reset();
		assertFalse(w.seen());
	}

	/** A Sphinx has no health to read before her riddle is answered: no tag is no death then. */
	@Test
	void aSphinxThatStillAsks() {
		MobWatch w = new MobWatch();
		assertEquals(UNKNOWN, w.look(false, false, true, true, 0));
		assertEquals(UNKNOWN, w.look(false, false, true, true, 30_000));
		assertEquals(ALIVE, w.look(true, false, true, true, 31_000), "answered: the fight begins");
		w.look(false, false, true, true, 40_000);
		assertEquals(DOWN, w.look(false, false, true, true, 40_000 + MobWatch.GONE_MS), "from then on a missing tag counts");
	}
}
