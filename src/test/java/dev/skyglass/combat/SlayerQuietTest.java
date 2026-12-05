package dev.skyglass.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Phase 6 (5.2): what is quiet in which fight, cheap drop lines, the ground item text. */
class SlayerQuietTest {
	@Test void soundsByKindOfFight() {
		assertTrue(SlayerQuiet.muted("INFERNO", "entity.blaze.shoot"));
		assertTrue(SlayerQuiet.muted("INFERNO", "entity.lightning_bolt.thunder"));
		assertTrue(SlayerQuiet.muted("TARANTULA", "entity.bat.ambient"));
		assertTrue(SlayerQuiet.muted("VOID", "entity.enderman.teleport"));
		assertTrue(SlayerQuiet.muted("SVEN", "entity.wolf.growl"));
		assertFalse(SlayerQuiet.muted("SVEN", "entity.blaze.shoot"), "another kind's noise stays");
		assertFalse(SlayerQuiet.muted("VAMPIRE", "entity.zombie.ambient"));
		assertFalse(SlayerQuiet.muted(null, "entity.zombie.ambient"), "no fight: everything stays");
		assertFalse(SlayerQuiet.muted("INFERNO", "entity.player.levelup"));
	}

	@Test void cheapDrops() {
		assertTrue(SlayerQuiet.cheap("RARE", false, 20_000));
		assertFalse(SlayerQuiet.cheap("RARE", false, 250_000));
		assertFalse(SlayerQuiet.cheap("RARE", true, 0), "an Epic item is never cheap");
		assertFalse(SlayerQuiet.cheap("VERY RARE", false, 0));
	}

	@Test void groundItemText() {
		assertEquals("Revenant Flesh x12 · 1,200", GroundItems.text("Revenant Flesh", 12, 1200));
		assertEquals("Foul Flesh", GroundItems.text(" Foul Flesh ", 1, 0));
	}
}
