package dev.skyglass.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** 6.12.2026: the Broodmother's stage from the tab list's line, and its colour on the board. */
class BroodmotherTest {
	@Test
	void stages() {
		assertEquals(Broodmother.ALIVE, Broodmother.stage("Alive!"));
		assertEquals(Broodmother.IMMINENT, Broodmother.stage(" Imminent"));
		assertEquals(Broodmother.SLAIN, Broodmother.stage("Slain"));
		assertEquals(Broodmother.WAITING, Broodmother.stage("Soon"));
		assertEquals(Broodmother.WAITING, Broodmother.stage("Dormant"));
		assertEquals(Broodmother.NONE, Broodmother.stage(null));
	}

	@Test
	void colours() {
		assertEquals(0xFF6A5C, Broodmother.color("Alive!"));
		assertEquals(0xFFD76B, Broodmother.color("Imminent"));
		assertEquals(0x8A94A6, Broodmother.color("Slain"));
		assertEquals(0xE4EAF4, Broodmother.color("Awakening"));
	}
}
