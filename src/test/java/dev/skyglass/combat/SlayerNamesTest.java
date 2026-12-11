package dev.skyglass.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * 5.2: only a slayer boss's own name makes a "Spawned by" stack your boss - Diana's mobs (a Harpy) and what you hunt with a Black Hole
 * carry the tag too, and gave a "BOSS" title without a boss.
 */
class SlayerNamesTest {
	private static final List<String> MINIS = List.of("Revenant Sycophant", "Revenant Champion", "Deformed Revenant", "Atoned Champion",
			"Tarantula Vermin", "Tarantula Beast", "Mutant Tarantula", "Pack Enforcer", "Sven Follower", "Sven Alpha", "Voidling Devotee",
			"Voidling Radical", "Voidcrazed Maniac", "Flare Demon", "Kindleheart Demon", "Burningsoul Demon");

	@Test void bosses() {
		assertTrue(SlayerNames.boss("Revenant Horror", MINIS));
		assertTrue(SlayerNames.boss("Atoned Horror", MINIS));
		assertTrue(SlayerNames.boss("Tarantula Broodfather", MINIS));
		assertTrue(SlayerNames.boss("Sven Packmaster", MINIS));
		assertTrue(SlayerNames.boss("Voidgloom Seraph", MINIS));
		assertTrue(SlayerNames.boss("Inferno Demonlord", MINIS));
		assertTrue(SlayerNames.boss("Riftstalker Bloodfiend", MINIS));
	}

	/** 8.12.2026: SkyBlock 0.28 says it differently, and the title did not come. Lines of the owner's logs, the newest first. */
	@Test void minibossLines() {
		assertEquals("Revenant Champion", SlayerNames.miniboss("MINIBOSS! A Revenant Champion spawned!"));
		assertEquals("Deformed Revenant", SlayerNames.miniboss("MINIBOSS! A Deformed Revenant spawned!"));
		assertEquals("Atoned Champion", SlayerNames.miniboss("MINIBOSS! An Atoned Champion spawned!"));
		assertEquals("Voidling Devotee", SlayerNames.miniboss("SLAYER MINIBOSS! The Voidling Devotee spawned!"));
		assertEquals("Sven Follower", SlayerNames.miniboss("SLAYER MINI-BOSS Sven Follower has spawned!"));
		assertNull(SlayerNames.miniboss("SLAYER BOSS! The Revenant Horror IV spawned!"), "the boss itself");
		assertNull(SlayerNames.miniboss("You received kill credit for assisting on a slayer miniboss!"));
		assertNull(SlayerNames.miniboss("Party > Steve: MINIBOSS! A Revenant Champion spawned!"), "somebody's words");
		assertNull(SlayerNames.miniboss(null));
	}

	/** Every slayer's fifth tier where there is one (Sven's came with 0.28). */
	@Test void tierFive() {
		assertEquals(5, dev.skyglass.board.SlayerCalc.tierOf("Sven Packmaster V"));
		assertEquals(1500, dev.skyglass.board.SlayerCalc.Type.SVEN.bossXp(5));
		assertEquals(100_000, dev.skyglass.board.SlayerCalc.Type.SVEN.spawnCost(5));
	}

	@Test void notBosses() {
		assertFalse(SlayerNames.boss("Empyrean Harpy", MINIS), "Diana's mob");
		assertFalse(SlayerNames.boss("Minos Inquisitor", MINIS));
		assertFalse(SlayerNames.boss("Revenant Champion", MINIS), "a miniboss");
		assertFalse(SlayerNames.boss("Voidling Devotee", MINIS));
		assertFalse(SlayerNames.boss("Bladesoul", MINIS), "hunted with a Black Hole");
		assertFalse(SlayerNames.boss("Zombie", MINIS));
		assertFalse(SlayerNames.boss(null, MINIS));
	}
}
