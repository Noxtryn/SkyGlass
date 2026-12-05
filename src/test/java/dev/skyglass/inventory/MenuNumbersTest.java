package dev.skyglass.inventory;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.inventory.MenuNumbers.Family;
import dev.skyglass.inventory.MenuNumbers.Label;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Numbers in menus (5.2): every text below is from a menu recorded on the server. */
class MenuNumbersTest {
	private static final List<String> GOBLIN = List.of("Mob Types:  Shielded,  Timid,  Elusive", "", "Does nothing but steal, even from its", "fellow goblins.", "",
			"Kills: 33", "Deaths: 0", "", "Diamond Goblin Bonuses", "+36  Strength", "", "Progress to Tier XIII: 60%", "                          3/5", "",
			"Overall Progress: 66%", "                          33/50", "", "Capped at Tier XV", "", "Tier XIII Rewards", "  +1 SkyBlock XP", "", "Click to view!");
	private static final List<String> BOWMAN = List.of("Kills: 304", "Deaths: 0", "", "Progress to Tier XIII: 2%", "                          4/200", "",
			"Overall Progress: 30.4%", "                          304/1k", "", "Capped at Tier XV");
	private static final List<String> GHOST = List.of("Mob Types:  Arcane,  Subterranean", "", "Kills: 29,516", "Deaths: 44", "", "Ghost Bonuses", "+60  Strength", "",
			"Overall Progress: 100% (MAX!)", "                          25,000/25k", "", "Click to view!");
	private static final List<String> NOT_FOUND = List.of("Kill a mob belonging to this Family to", "unlock it in your Bestiary!", "", "You haven't unlocked this Family yet!");
	private static final List<String> AREA = List.of("View all of the mobs that you've", "found and killed in the Dwarven Mines.", "", "Families Found: 92.9%",
			"                          13/14", "", "Families Completed: 14.3%", "                          2/14", "", "Click to view!");

	@Test void aFamilysTierAndWhatIsLeft() {
		Family f = MenuNumbers.family("Diamond Goblin XII", GOBLIN);
		assertNotNull(f);
		assertEquals(12, f.tier());
		assertFalse(f.maxed());
		assertEquals(2, f.toNext());
		assertEquals("XIII", f.next());
		assertEquals(17, f.toMax());
		assertEquals("XV", f.cap());
		List<String[]> rows = MenuNumbers.kills(f);
		assertEquals(2, rows.size());
		assertArrayEquals(new String[] {"Next tier XIII: ", "2 kills"}, rows.get(0));
		assertArrayEquals(new String[] {"Last tier XV: ", "17 kills"}, rows.get(1));
	}

	@Test void aLimitWrittenShort() {
		Family f = MenuNumbers.family("Glacite Bowman XII", BOWMAN);
		assertEquals(196, f.toNext());
		assertEquals(696, f.toMax(), "304/1k");
		assertEquals("696 kills", MenuNumbers.kills(f).get(1)[1]);
	}

	@Test void aMaxedFamilyIsGreenAndSaysNothingMore() {
		Family f = MenuNumbers.family("Ghost XX", GHOST);
		assertTrue(f.maxed());
		assertEquals(20, f.tier());
		assertTrue(MenuNumbers.kills(f).isEmpty());
		assertEquals(new Label("20", MenuNumbers.GREEN), MenuNumbers.bestiary("Ghost XX", GHOST));
	}

	@Test void theNumbersOfABestiaryMenu() {
		assertEquals(new Label("12", MenuNumbers.GOLD), MenuNumbers.bestiary("Diamond Goblin XII", GOBLIN));
		assertNull(MenuNumbers.bestiary("Powder Ghast", NOT_FOUND), "a family not found yet has no tier");
		assertNull(MenuNumbers.family("Powder Ghast", NOT_FOUND));
		assertEquals(new Label("2", MenuNumbers.GOLD), MenuNumbers.bestiary("Dwarven Mines", AREA), "families completed, not found");
		assertEquals(new Label("0", MenuNumbers.DIM), MenuNumbers.bestiary("Your Island", List.of("Families Found: 0%", "    0/8", "", "Families Completed: 0%", "    0/8")));
		assertEquals(new Label("8", MenuNumbers.GREEN), MenuNumbers.bestiary("Your Island", List.of("Families Completed: 100%", "    8/8")));
		assertEquals(new Label("157", MenuNumbers.GOLD), MenuNumbers.bestiary("Bestiary Milestone CLVII", List.of("Total Tiers Unlocked: 1,574", "", "Progress to Milestone CLVIII: 40%", "    4/10")));
		assertNull(MenuNumbers.bestiary("Search Bestiary", List.of("Click to search!")));
		assertNull(MenuNumbers.bestiary("Go Back", List.of("To Bestiary")));
		// a family below its first tier: a grey 0, and one line (the next tier)
		List<String> fresh = List.of("Kills: 3", "Deaths: 0", "", "Progress to Tier I: 30%", "   3/10", "", "Overall Progress: 0%", "   3/100k", "", "Capped at Tier XX");
		assertEquals(new Label("0", MenuNumbers.DIM), MenuNumbers.bestiary("Lapis Zombie", fresh));
		assertEquals("99,997 kills", MenuNumbers.kills(MenuNumbers.family("Lapis Zombie", fresh)).get(1)[1]);
	}

	@Test void aFractionAlsoBehindABar() {
		assertArrayEquals(new long[] {3, 5}, MenuNumbers.fraction("                          3/5"));
		assertArrayEquals(new long[] {25000, 25000}, MenuNumbers.fraction("-------------------- 25,000/25k"));
		assertNull(MenuNumbers.fraction("Click to view!"));
		assertNull(MenuNumbers.fraction("Overall Progress: 66%"));
	}

	@Test void romanNumerals() {
		assertEquals(14, MenuNumbers.roman("XIV"));
		assertEquals(157, MenuNumbers.roman("CLVII"));
		assertEquals(40, MenuNumbers.roman("XL"));
		assertEquals(0, MenuNumbers.roman("Mines"));
	}

	@Test void theLevelsOfSkyBlockLeveling() {
		assertEquals(new Label("289", MenuNumbers.GREEN), MenuNumbers.level("Level 289", List.of("Your Level", "", "Reward:", " +5 Health", "", "UNLOCKED", "", "Click to view rewards!")));
		assertEquals(new Label("290", MenuNumbers.GOLD),
				MenuNumbers.level("Level 290", List.of("Next Level", "", "Rewards:", " +1 Strength", "", "Progress to Level Up:", "      68/100 XP", "", "Click to view rewards!")));
		assertEquals(new Label("291", MenuNumbers.DIM), MenuNumbers.level("Level 291", List.of("Reward:", " +5 Health", "", "Click to view rewards!")));
		assertEquals(new Label("300", MenuNumbers.PURPLE), MenuNumbers.level("Level 300", List.of("Next Milestone Level", "", "XP Left to Gain: 1,032 XP (11 Levels)")));
		assertNull(MenuNumbers.level("Leveling Rewards", List.of("Progress to Max: 74.5%")));
		assertNull(MenuNumbers.level("Your SkyBlock Level Ranking", List.of("Your level: 289")));
	}

	@Test void tuningPointsNotSpent() {
		List<String> item = List.of("Optimize your build to your liking by using", "Tuning Points.", "", "Your Tuning Points: 90", "Unassigned Points: 90!!!", "", "Click to view!");
		assertEquals(new Label("90", MenuNumbers.PURPLE), MenuNumbers.unassigned(item));
		assertNull(MenuNumbers.unassigned(List.of("Your Tuning Points: 90", "Unassigned Points: 0")));
		assertNull(MenuNumbers.unassigned(List.of("Your Tuning Points: 90")));
	}

	@Test void aFullItemInASack() {
		assertFalse(MenuNumbers.full(List.of("Mining Sack", "", "Stored: 5,689/20.2k", "", "Click to pickup!")));
		assertTrue(MenuNumbers.full(List.of("Mining Sack", "", "Stored: 20,160/20.2k")), "20,160 is what a 20.2k sack holds");
		assertFalse(MenuNumbers.full(List.of("Stored: 20,149/20.2k")));
		assertTrue(MenuNumbers.full(List.of("Stored: 640/640")));
		assertFalse(MenuNumbers.full(List.of("Stored: 639/640")));
		assertFalse(MenuNumbers.full(List.of("Gemstones", "", " Rough: 48,952 (48,952)", "", "Stored: 180,792/2.6M")));
		assertTrue(MenuNumbers.full(List.of("Stored: 2,592,000/2.6M")));
		assertFalse(MenuNumbers.full(List.of("Stored: 0/20.2k")));
		assertFalse(MenuNumbers.full(List.of("Right-Click for stack!")));
		assertEquals(50, MenuNumbers.slack("20.2k"));
		assertEquals(500, MenuNumbers.slack("25k"));
		assertEquals(50_000, MenuNumbers.slack("2.6M"));
		assertEquals(0, MenuNumbers.slack("640"));
	}
}
