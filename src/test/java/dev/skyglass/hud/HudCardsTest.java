package dev.skyglass.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** 4.15: a card that fails is skipped, and after the third time left alone. */
class HudCardsTest {
	@Test void aBrokenCardIsLeftAloneAfterThreeTries() {
		AtomicInteger calls = new AtomicInteger();
		var card = new HudCards.Card("test", g -> {
			calls.incrementAndGet();
			throw new IllegalStateException("broken");
		});
		for (int i = 0; i < HudCards.TRIES; i++) assertTrue(card.draw(null));
		assertFalse(card.draw(null), "no further try");
		assertEquals(HudCards.TRIES, calls.get());
	}

	@Test void aWorkingCardKeepsBeingDrawn() {
		AtomicInteger calls = new AtomicInteger();
		var card = new HudCards.Card("test", g -> calls.incrementAndGet());
		for (int i = 0; i < 10; i++) assertFalse(card.draw(null));
		assertEquals(10, calls.get());
	}
}
