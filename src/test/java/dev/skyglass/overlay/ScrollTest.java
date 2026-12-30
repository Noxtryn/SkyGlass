package dev.skyglass.overlay;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** 26.12.2026: the bar at the right of the storage is there to be used. */
class ScrollTest {
	/** 1000 pixels of cards in a window of 250, the bar at x 400 from y 100 on. */
	private static Scroll scroll() {
		Scroll s = new Scroll();
		frames(s, 1);
		return s;
	}

	private static void frames(Scroll s, int n) {
		for (int i = 0; i < n; i++) {
			s.room(1000, 250, 0.016f);
			s.stand(400, 100, 250);
		}
	}

	@Test
	void theThumbCanBePulled() {
		Scroll s = scroll();
		assertEquals(100, s.thumbY());
		assertEquals(63, s.thumbH(), "a quarter of it is to be seen");
		assertTrue(s.press(401, 120));
		s.pull(120); // held still
		frames(s, 5);
		assertEquals(0, s.at());
		s.pull(120 + (250 - 63) / 2.0);
		frames(s, 30);
		assertEquals(375, s.at(), 1, "half way down");
		s.pull(2000);
		frames(s, 60);
		assertEquals(750, s.at(), "no farther than the end");
		assertEquals(350, s.thumbY() + s.thumbH());
		s.pull(-2000);
		frames(s, 60);
		assertEquals(0, s.at());
		s.release();
		s.pull(300);
		frames(s, 30);
		assertEquals(0, s.at(), "let go");
	}

	@Test
	void aClickBesideTheThumbBringsItThere() {
		Scroll s = scroll();
		assertTrue(s.press(403, 300));
		frames(s, 60);
		assertEquals(300, s.thumbY() + s.thumbH() / 2.0, 1, "its middle is under the mouse");
		s.pull(320);
		frames(s, 60);
		assertEquals(320, s.thumbY() + s.thumbH() / 2.0, 2, "and it stays in the hand");
	}

	@Test
	void itIsEasyToHitButOnlyTheBarCounts() {
		Scroll s = scroll();
		assertTrue(s.press(398, 100) && s.press(413, 353), "a little beside it");
		s.release();
		assertFalse(s.press(396, 200), "a card");
		assertFalse(s.press(415, 200), "beside the window");
		assertFalse(s.press(401, 360), "the inventory");
		assertFalse(s.held());
	}

	@Test
	void theWheelMovesItEverywhere() {
		Scroll s = scroll();
		s.wheel(-2);
		frames(s, 60);
		assertEquals(60, s.at());
		for (int i = 0; i < 8; i++) s.wheel(-0.125); // a wheel that reports a click in eight parts
		frames(s, 60);
		assertEquals(90, s.at());
		s.wheel(-1000);
		frames(s, 60);
		assertEquals(750, s.at());
		s.top();
		frames(s, 90);
		assertEquals(0, s.at());
	}

	@Test
	void whenEverythingFitsThereIsNoBar() {
		Scroll s = scroll();
		assertTrue(s.press(401, 300));
		frames(s, 30);
		s.room(200, 250, 0.016f); // a tab with fewer pages
		s.stand(400, 100, 250);
		assertEquals(0, s.at());
		assertFalse(s.held());
		assertFalse(s.press(401, 200));
		s.wheel(-3);
		s.room(200, 250, 0.016f);
		assertEquals(0, s.at());
	}
}
