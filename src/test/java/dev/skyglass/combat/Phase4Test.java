package dev.skyglass.combat;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Phase 4 (5.2): the quiver warning and the swing on abilities. */
class Phase4Test {
	@Test void theQuiverItem() {
		assertArrayEquals(new Object[] {"Flint Arrow", 2304}, QuiverWarn.read(List.of("Active Arrow: Flint Arrow (2,304)", "", "Click to open!")));
		assertNull(QuiverWarn.read(List.of("Active Bait: Fish Bait (12)")), "bait is no arrow");
		assertNull(QuiverWarn.read(List.of("Click to open!")));
	}

	@Test void aWarningOnlyWhenAStepIsPassed() {
		assertEquals(50, QuiverWarn.crossed(51, 49));
		assertEquals(50, QuiverWarn.crossed(50, 49));
		assertEquals(-1, QuiverWarn.crossed(49, 48), "already below 50");
		assertEquals(10, QuiverWarn.crossed(12, 9));
		assertEquals(10, QuiverWarn.crossed(60, 5), "the lower step wins when both are passed at once");
		assertEquals(0, QuiverWarn.crossed(3, 0));
		assertEquals(0, QuiverWarn.crossed(200, 0));
		assertEquals(-1, QuiverWarn.crossed(0, 0));
		assertEquals(-1, QuiverWarn.crossed(40, 300), "filled up");
		assertEquals(-1, QuiverWarn.crossed(-1, 5), "first seen: nothing said");
		assertEquals("Quiver empty", QuiverWarn.text(0, 0));
		assertEquals("9 arrows left", QuiverWarn.text(10, 9));
		assertEquals("1 arrow left", QuiverWarn.text(10, 1));
	}

	@Test void rightClickAbilities() {
		assertTrue(AbilitySwing.ability(List.of("Breaking Power 8", "", "Ability: Mining Speed Boost RIGHT CLICK", "Grants +250% Mining Speed for")));
		assertTrue(AbilitySwing.ability(List.of("Ability: Raise Souls RIGHT CLICK")));
		assertFalse(AbilitySwing.ability(List.of("Ability: Soul Cry LEFT CLICK")));
		assertFalse(AbilitySwing.ability(List.of("Right-click to consume!")));
	}
}
