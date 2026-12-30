package dev.skyglass.ui;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class LiveTest {
	@Test
	void aCardThatIsBuiltAnewGoesOnWhereItWas() {
		Live.clear();
		Live l = Live.of("t");
		assertEquals(0.2f, l.spring("a", 0.2f, 1000).value()); // seen for the first time: it stands
		l.frame(1000);
		Spring s = Live.of("t").spring("a", 0.8f, 1100);
		assertEquals(0.2f, s.value(), 1e-6);
		assertEquals(0.8f, s.target());
		l.frame(1100);
		assertEquals(0.5f, l.spring("a", 0.5f, 5000).value()); // away for a while: no movement
	}

	@Test
	void whatChangesTooFastDoesNotRoll() {
		Roll r = new Roll();
		r.set("1", 0);
		r.set("2", 1000);
		assertTrue(r.rolling(1100) || dev.skyglass.gui.Fx.none());
		r.set("3", 1050);
		assertFalse(r.rolling(1060));
		assertEquals("3", r.text());
	}
}
