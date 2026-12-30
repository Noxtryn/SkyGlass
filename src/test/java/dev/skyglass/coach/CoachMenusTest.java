package dev.skyglass.coach;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** 24.12.2026: the menus only the coach reads. The shape of the lines is the game's, every number is made up. */
class CoachMenusTest {
	@Test
	void theSkyBlockMenu() {
		Map<String, Double> m = CoachMenus.read("skyblock menu", List.of("SkyBlock Leveling", "Your Skills", "Collections"),
				List.of(List.of("Determine how far you've", "progressed!", "", "Your SkyBlock Level: [87]", "", "Progress to Level 88:", "34/100 XP"),
						List.of("View your Skill progression and", "rewards.", "", "21.4 Skill Avg. (non-cosmetic)"),
						List.of("View all of the items.", "", "Collections Unlocked: 62%", "56/91")));
		assertEquals(87.34, m.get("level"), 1e-9);
		assertEquals(21.4, m.get("skillavg"));
		assertEquals(56, m.get("collections"));
	}

	@Test
	void craftedMinions() {
		Map<String, Double> m = CoachMenus.read("(2/3) crafted minions", List.of("Information", "Coal Minion", "Clay Minion"),
				List.of(List.of("Crafted minions: 120/700", "Minion limit: 14/33", "", "Craft 7 more unique minions to unlock", "your 15th slot."),
						List.of("✔ Tier I", "✔ Tier II", "✔ Tier III", "✔ Tier IV", "✔ Tier V", "✔ Tier VI", "✔ Tier VII", "Tier VIII"),
						List.of("✔ Tier I", "Tier II")));
		assertEquals(120, m.get("minions"));
		assertEquals(14, m.get("minionslots"));
		assertEquals(7, m.get("minions.more"));
		assertEquals(3, m.get("minions.pages"));
		assertEquals(6 + 2 + 1, m.get("minions.xp.2"), "six tiers of 1, tier VII is 2, and one of the other");
	}

	@Test
	void aSlayerWithoutALevelLineIsAtZero() {
		Map<String, Double> m = CoachMenus.read("slayer", List.of("☠ Revenant Horror", "☠ Tarantula Broodfather", "Random Slayer Quest"),
				List.of(List.of("Abhorrent Zombie stuck", "", "Zombie Slayer: LVL 5", "", "Click to view boss!"), List.of("Monstrous Spider who poisons", "", "Click to view boss!"),
						List.of("Something else")));
		assertEquals(5, m.get("slayer.zombie"));
		assertEquals(0, m.get("slayer.spider"));
		assertFalse(m.containsKey("slayer.wolf"));
	}

	@Test
	void theBestiary() {
		Map<String, Double> m = CoachMenus.read("bestiary", List.of("Bestiary Milestone XLII", "Hub"),
				List.of(List.of("", "Progress to Milestone XLIII: 70%", "7/10"), List.of("Families Found: 60%", "6/10")));
		assertEquals(42, m.get("bestiary"));
		assertEquals(3, m.get("bestiary.more"));
	}

	@Test
	void aBossYouBeatSaysItsFloorIsOpen() {
		Map<String, Double> m = CoachMenus.read("boss collections", List.of("Bonzo III", "Scarf", "Livid", "Necron"),
				List.of(List.of("Progress to Bonzo IV: 40%", "20/50"), List.of("Progress to Scarf I: 4%", "1/25"), List.of("Progress to Livid I: 0%", "0/50"), List.of("Progress to Necron I: 0%", "0/50")));
		assertEquals(3, m.get("cata.least"), "Scarf was beaten once: Floor 2");
	}

	@Test
	void otherMenusAreLeftAlone() {
		assertTrue(CoachMenus.wanted("skyblock menu"));
		assertTrue(CoachMenus.wanted("(1/3) crafted minions"));
		assertFalse(CoachMenus.wanted("bazaar"));
		assertTrue(CoachMenus.read("bestiary", List.of("Go Back"), List.of(List.of("To SkyBlock Menu"))).isEmpty());
	}
}
