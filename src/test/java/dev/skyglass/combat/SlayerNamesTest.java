package dev.skyglass.combat;

import static org.junit.jupiter.api.Assertions.assertFalse;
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
