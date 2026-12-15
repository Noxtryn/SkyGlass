package dev.skyglass.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** 15.12.2026: the pickaxe ability's clock, break times per tool and boost, and the Pickobulus measuring. Lines as in the owner's log. */
class AbilityClockTest {
	private static final String USED = "You used your Pickobulus Pickaxe Ability!", READY = "Pickobulus is now available!";

	@Test
	void measuresTheCooldown() {
		AbilityClock c = new AbilityClock();
		assertTrue(c.ready(0));
		c.line(USED, 50_000, 1000);
		assertEquals(0.5f, c.done(26_000), 1e-3, "the tool's text is the start");
		assertFalse(c.ready(26_000));
		c.line(READY, 50_000, 45_000);
		assertEquals(-1f, c.done(45_100));
		c.line(USED, 50_000, 100_000);
		assertEquals(0.5f, c.done(122_000), 1e-3, "44 seconds, as measured");
	}

	@Test
	void aMineshaftMakesItReadyAndTeachesNothing() {
		AbilityClock c = new AbilityClock();
		c.line(USED, 50_000, 1000);
		c.line(READY, 50_000, 45_000);
		c.line(USED, 50_000, 50_000);
		c.line(READY, 50_000, 72_000); // 22 s: came into a mineshaft
		assertTrue(c.ready(72_000));
		c.line(USED, 50_000, 80_000);
		assertEquals(0.5f, c.done(102_000), 1e-3);
	}

	@Test
	void theServersNumberWins() {
		AbilityClock c = new AbilityClock();
		c.line(USED, 0, 1000);
		assertEquals(-1f, c.done(2000), "not known yet");
		c.line("Your Pickaxe ability is on cooldown for 6s.", 0, 39_000);
		assertEquals(38f / 44f, c.done(39_000), 1e-3);
		assertFalse(c.line("Damage Boost is now available!", 0, 40_000), "a sword's");
	}

	@Test
	void theBoostRuns() {
		AbilityClock c = new AbilityClock();
		c.line("You used your Mining Speed Boost Pickaxe Ability!", 120_000, 1000);
		assertTrue(c.boosting(5000));
		c.line("Your Mining Speed Boost has expired!", 0, 21_000);
		assertFalse(c.boosting(21_000));
		c.line("You used your Mining Speed Boost Pickaxe Ability!", 120_000, 200_000);
		assertEquals(0.5f, c.effect(210_000), 1e-3);
		assertEquals(-1f, c.effect(221_000));
	}

	@Test
	void readsTheToolsText() {
		assertEquals(50_000, AbilityClock.inText(List.of("Ability: Pickobulus RIGHT CLICK", "radius.", "Cooldown: 50s")));
		assertEquals(0, AbilityClock.inText(List.of("Breaking Power 9")));
	}

	@Test
	void breakTimesPerToolAndBoost() {
		BreakTimes t = new BreakTimes();
		for (double ms : new double[] {400, 410, 2000, 400, 390}) t.add("onyx", "DRILL", false, ms);
		assertEquals(400, t.of("onyx", "DRILL", false), "one late start does not count");
		assertEquals(0, t.of("onyx", "PICKAXE", false));
		assertEquals(0, t.of("onyx", "DRILL", true));
		t.add("onyx", "DRILL", true, 200);
		t.add("jade", "DRILL", false, 600);
		assertEquals(300, t.of("jade", "DRILL", true), 1e-6, "the boost's share, learned with another block");
	}

	@Test
	void whatAPickobulusDid() {
		assertEquals("≈ Umber 23 · Citrine 9", Pickobulus.label(Map.of("Citrine", 9, "Umber", 23, "Onyx", 1)));
		BlockPos aim = new BlockPos(10, 60, 10);
		assertEquals("said 2, seen 2, x -3..3, y 0..0, z 0..0, farthest 3.0 from the middle",
				Pickobulus.measure(aim, Set.of(aim.offset(-3, 0, 0), aim.offset(3, 0, 0)), 2));
	}
}
