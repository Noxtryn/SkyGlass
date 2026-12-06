package dev.skyglass.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/** 6.12.2026 (docs/PHASES-53.md phase 3): what ran out, from the lines in the owner's game logs. */
class DeployablesTest {
	@Test
	void whatRanOut() {
		assertEquals("Overflux Power Orb", Deployables.gone("Your Overflux Power Orb despawned."));
		assertEquals("Mana Flux Power Orb", Deployables.gone("Your Mana Flux Power Orb despawned."));
		assertEquals("Glacite Lantern", Deployables.gone("Your Glacite Lantern despawned."));
		assertNull(Deployables.gone("Your previous Overflux Power Orb was removed!"), "placing a new one is no running out");
		assertNull(Deployables.gone("Your Kill Combo has expired! You reached a 13 Kill Combo!"));
	}
}
