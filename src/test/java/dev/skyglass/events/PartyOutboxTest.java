package dev.skyglass.events;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.events.PartyOutbox.Kind;
import org.junit.jupiter.api.Test;

/** The row of lines for the party: one a second, the most urgent first, a refused one again with a tag. */
class PartyOutboxTest {
	private static final int P = PartyTalk.PARTY;

	private static PartyOutbox box() {
		return new PartyOutbox("x"::repeat);
	}

	private static String text(PartyOutbox.Out o) {
		return o == null ? null : o.text();
	}

	@Test
	void theMostUrgentFirstAndOneASecond() {
		PartyOutbox b = box();
		b.offer(Kind.ANSWER, P, "answer", 0);
		b.offer(Kind.HEALTH, P, "health", 0);
		b.offer(Kind.DOWN, P, "down", 0);
		b.offer(Kind.SHARE, P, "share", 0);
		assertEquals("share", text(b.next(0)));
		assertNull(b.next(999));
		assertEquals("down", text(b.next(1000)));
		assertEquals("health", text(b.next(2000)));
		assertEquals("answer", text(b.next(3000)));
		assertNull(b.next(4000));
	}

	@Test
	void whatWaitedTooLongIsOldNews() {
		PartyOutbox b = box();
		b.offer(Kind.SHARE, P, "share", 0);
		assertNull(b.next(PartyOutbox.KEEP_MS + 1));
	}

	@Test
	void theSameLineWaitsOnceAndOnlyTheNewestHealth() {
		PartyOutbox b = box();
		assertTrue(b.offer(Kind.ANSWER, P, "a", 0));
		assertFalse(b.offer(Kind.ANSWER, P, "a", 0));
		assertTrue(b.offer(Kind.ANSWER, PartyTalk.COOP, "a", 0), "another chat");
		b.offer(Kind.HEALTH, P, "50%", 0);
		b.offer(Kind.HEALTH, P, "25%", 100);
		assertEquals("25%", text(b.next(1000)));
		assertEquals("a", text(b.next(2000)));
		assertEquals("a", text(b.next(3000)));
		assertNull(b.next(4000));
	}

	@Test
	void refusedLinesGoAgainWithATag() {
		PartyOutbox b = box();
		b.offer(Kind.SHARE, P, "share", 0);
		assertEquals("share", text(b.next(0)));
		assertTrue(b.justSent(500));
		assertTrue(b.refused(200));
		assertEquals("share ~xxxx", text(b.next(1000)));
		assertTrue(b.refused(1200));
		assertEquals("share ~xxxxxx", text(b.next(2000)));
		assertTrue(b.refused(2200));
		assertEquals("share ~xxxxxxxx", text(b.next(3000)));
		assertFalse(b.refused(3200), "three times is enough");
		assertFalse(box().refused(0), "nothing of ours went out");
	}

	@Test
	void theSameMobAtTheSamePlaceHasItsTagAtOnce() {
		PartyOutbox b = box();
		b.offer(Kind.SHARE, P, "share", 0);
		b.next(0);
		b.offer(Kind.SHARE, P, "share", 5000);
		assertEquals("share ~xxxx", text(b.next(5000)));
	}

	@Test
	void notMoreAnswersThanAnybodyReads() {
		PartyOutbox b = box();
		for (int i = 0; i < 6; i++) assertTrue(b.offer(Kind.ANSWER, P, "a" + i, 0));
		assertFalse(b.offer(Kind.ANSWER, P, "one more", 0));
		assertTrue(b.offer(Kind.SHARE, P, "share", 0), "a mob always");
		b.drop(Kind.ANSWER);
		assertEquals("share", text(b.next(0)));
		assertNull(b.next(1000));
	}
}
