package dev.skyglass.board;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** 6.12.2026 (docs/PHASES-53.md phase 5): the skill goal - the NEU-REPO's XP per level against Your Skills as recorded. */
class SkillGoalTest {
	@Test
	void theTables() {
		assertEquals(60, SkillGoal.table("Farming").length);
		assertEquals(25, SkillGoal.table("Runecrafting").length);
		assertEquals(25, SkillGoal.table("Social").length);
		assertEquals(0, SkillGoal.total(SkillGoal.table("Farming"), 0));
		assertEquals(50, SkillGoal.total(SkillGoal.table("Farming"), 1));
	}

	/** Every "need" of the recorded Your Skills belongs to the level the item names. */
	@Test
	void theLevelFromWhatItNeeds() {
		long[] t = SkillGoal.table("Combat");
		assertEquals(20, SkillGoal.levelOf(t, 300_000), "Combat XX: 250,540/300k");
		assertEquals(22, SkillGoal.levelOf(t, 500_000), "Mining XXII: 447,735.2/500k");
		assertEquals(28, SkillGoal.levelOf(t, 1_100_000), "Foraging XXVIII: 986,805/1.1M");
		assertEquals(27, SkillGoal.levelOf(t, 1_000_000), "Taming XXVII: 184,797.9/1M");
		assertEquals(15, SkillGoal.levelOf(t, 30_000), "Carpentry XV: 25,569.3/30k");
		assertEquals(18, SkillGoal.levelOf(t, 100_000), "Hunting XVIII: 71,818.7/100k");
		assertEquals(0, SkillGoal.levelOf(t, 50), "Alchemy: 0/50");
		assertEquals(10, SkillGoal.levelOf(SkillGoal.table("Runecrafting"), 785), "Runecrafting X: 134.3/785");
		assertEquals(20, SkillGoal.levelOf(SkillGoal.table("Social"), 25_000), "Social XX: 9,256.8/25k");
		assertEquals(-1, SkillGoal.levelOf(t, 2_600), "no level needs that");
	}

	@Test
	void yourSkillsAsRecorded() {
		List<String> farming = List.of("Harvest crops and shear sheep to", "earn Farming EXP!", "", "Progress to Level XXI: 53%",
				"                          158,985.7/300k", "", "Level XXI Rewards:", "  Farmhand XXI", "", "Click to view!");
		assertArrayEquals(new Object[] {"Farming", 20, 158_985.7}, SkillGoal.fromMenu("Farming XX", farming));
		List<String> alchemy = List.of("Brew potions to earn Alchemy EXP!", "", "Progress to Level I: 0%", "                          0/50");
		assertArrayEquals(new Object[] {"Alchemy", 0, 0.0}, SkillGoal.fromMenu("Alchemy", alchemy));
		assertNull(SkillGoal.fromMenu("Dungeoneering", List.of("Complete Dungeons to level up your", "Click to view!")));
		assertNull(SkillGoal.fromMenu("Your Skills", List.of("19.2 Skill Avg. (non-cosmetic)")));
	}

	@Test
	void whatIsLeft() {
		long[] t = SkillGoal.table("Farming");
		assertEquals(300_000 - 158_985.7, SkillGoal.left(t, 20, 158_985.7, 21), 0.001);
		assertEquals(300_000 + 400_000 - 158_985.7, SkillGoal.left(t, 20, 158_985.7, 22), 0.001);
		assertEquals(0, SkillGoal.left(t, 20, 158_985.7, 20), "reached");
		assertEquals("Farming", SkillGoal.skillNamed("farming"));
		assertNull(SkillGoal.skillNamed("cooking"));
	}

	/** "/sg goal" is also the slayer card's goal: only words that begin with a skill are a skill goal. */
	@Test
	void oneCommandForBothGoals() {
		assertTrue(SkillGoal.skillArg("farming 30"));
		assertTrue(SkillGoal.skillArg(" Farming off"));
		assertFalse(SkillGoal.skillArg("overflux capacitor"));
		assertFalse(SkillGoal.skillArg("off"));
		assertFalse(SkillGoal.skillArg(""));
	}
}
