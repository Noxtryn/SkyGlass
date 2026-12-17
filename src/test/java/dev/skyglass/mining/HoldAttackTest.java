package dev.skyglass.mining;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HoldAttackTest {
	private final HoldAttack hold = new HoldAttack();

	@Test void togglesOnlyOnNewPress() {
		assertFalse(hold.update(75, false, true));
		assertTrue(hold.update(75, true, true));
		assertTrue(hold.update(75, true, true));
		assertTrue(hold.update(75, false, true));
		assertFalse(hold.update(75, true, true));
		assertFalse(hold.update(75, true, true));
	}

	@Test void interruptionRequiresFreshPress() {
		hold.update(75, false, true);
		assertTrue(hold.update(75, true, true));
		assertFalse(hold.update(75, true, false));
		assertFalse(hold.update(75, true, true));
		assertFalse(hold.update(75, false, true));
		assertTrue(hold.update(75, true, true));
	}

	@Test void rebindAndClearCancel() {
		assertFalse(hold.update(75, true, true));
		hold.update(75, false, true);
		assertTrue(hold.update(75, true, true));
		assertFalse(hold.update(76, true, true));
		hold.update(76, false, true);
		assertTrue(hold.update(76, true, true));
		assertFalse(hold.update(-1, false, true));
	}
}
