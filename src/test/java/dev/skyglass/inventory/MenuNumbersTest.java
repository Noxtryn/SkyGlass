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

	/** 6.12.2026: the SkyBlock XP guide and a Tasks page, as recorded ("(1/3) Guide ➜ Intermediate", "Tasks ➜ Miscellaneous"). */
	@Test
	void guideTasks() {
		MenuNumbers.Task skills = MenuNumbers.task("✖ Skills", List.of(" ✖ Farming Skill XXIV", " ✔ Foraging Skill XXIV", "", "Total Worth: +1,200 XP", "",
				"Total Progress: 20%", "                          2/10", "", "Click to view more!"), false);
		assertEquals(new MenuNumbers.Label("20%", MenuNumbers.GOLD), MenuNumbers.taskLabel(skills));
		MenuNumbers.Task catacombs = MenuNumbers.task("✖ Catacombs Level XII", List.of("Reach Catacombs Level XII by", "", "Total Worth: +240 XP", "",
				"Progress to Level XII: 0%", "                          0/12"), false);
		assertEquals(new MenuNumbers.Label("0%", MenuNumbers.DIM), MenuNumbers.taskLabel(catacombs));
		assertFalse(catacombs.open(), "it shows how far: its percent, no frame");
		MenuNumbers.Task rock = MenuNumbers.task("✖ Rock Pet Milestone", List.of("Upgrade a Rock Pet to Rare.", "", "Total Worth: +40 XP"), false);
		assertTrue(rock.open(), "open and nothing says how far: framed");
		assertEquals(null, MenuNumbers.taskLabel(rock));
		MenuNumbers.Task pet = MenuNumbers.task("✔ Bat Pet", List.of("", "Total Worth: +3 XP"), false);
		assertEquals(new MenuNumbers.Label("✔", MenuNumbers.GREEN), MenuNumbers.taskLabel(pet));
		MenuNumbers.Task family = MenuNumbers.task("Fish Family", List.of("XP Task", "Gain +3 XP each time you show Coral", "Total Progress: 100%",
				"                          45/45 XP"), false);
		assertTrue(family.done(), "100%: done");
		MenuNumbers.Task category = MenuNumbers.task("Miscellaneous Tasks", List.of("A random assortment of XP tasks", "Progress to Complete Category: 9.4%",
				"                          591/6,306 XP"), false);
		assertEquals(new MenuNumbers.Label("9%", MenuNumbers.GOLD), MenuNumbers.taskLabel(category));
		MenuNumbers.Task powers = MenuNumbers.task("Unlocking Powers", List.of("XP Task", "Gain +15 XP per power unlocked", "XP Gained from Task: 60 XP"), false);
		assertFalse(powers.open(), "a task without an end is never framed");
		assertEquals(null, MenuNumbers.taskLabel(powers));
		List<String> starter = List.of("New Player", "", "Total Progress: 42.3%", "                          55/130", "", "Click to select!");
		assertEquals(null, MenuNumbers.task("Starter", starter, false), "a stage counts only on a guide page");
		assertEquals(new MenuNumbers.Label("42%", MenuNumbers.GOLD), MenuNumbers.taskLabel(MenuNumbers.task("Starter", starter, true)));
		assertEquals(null, MenuNumbers.task("Skilled", List.of("Mid Game", "", "Reach 50% completion of Intermediate", "to unlock this stage!", "", "LOCKED"), true));
		assertEquals(null, MenuNumbers.task("✖ Accessory Bag Widget", List.of("Currently: DISABLED"), false), "a widget is no task");
		assertEquals(new MenuNumbers.Label("1%", MenuNumbers.GOLD), MenuNumbers.taskLabel(new MenuNumbers.Task(false, false, 0.4)));
		// "Miscellaneous ➜ Community Shop": a task page whose tasks only say what they are worth of your SkyBlock XP
		MenuNumbers.Task minions = MenuNumbers.task("Minion Slots", List.of("5 Tasks", "", " ✔ Minion Slots I", "", "Total Progress: 100%",
				"                          50/50 XP", "", "This task is worth 0.3% of your Total", "SkyBlock XP!", "", "Click to view tasks!"), false);
		assertEquals(new MenuNumbers.Label("✔", MenuNumbers.GREEN), MenuNumbers.taskLabel(minions));
	}

	/** 6.12.2026: the Composter as recorded - the meters, what it needs to start, the compost to collect. */
	@Test
	void composter() {
		List<String> crop = List.of("                     479.8/790k", "", "Fill your composter with crops, like", "Wheat or Enchanted Potato, to turn",
				"them into Organic Matter. Organic", "Matter is used to make Compost.", "", "The composter must have 3,000", "organic matter stored to start",
				"making compost.");
		assertEquals(new Label("480", MenuNumbers.RED), MenuNumbers.composter("Crop Meter", crop), "under 3,000: it cannot start");
		List<String> fuel = List.of("                     137,350/850k", "", "Fill your composter with machine fuel,", "like Biofuel to power the composter",
				"to turn Organic Matter into Compost.", "", "The composter must have 1,500", "Fuel stored to start making compost.");
		assertEquals(new Label("137k", MenuNumbers.GOLD), MenuNumbers.composter("Fuel Meter", fuel));
		assertEquals(new Label("0", MenuNumbers.DIM), MenuNumbers.composter("Collect Compost", List.of("Compost Available: 0")));
		assertEquals(new Label("12", MenuNumbers.GREEN), MenuNumbers.composter("Collect Compost", List.of("Compost Available: 12")));
		assertNull(MenuNumbers.composter("Organic Matter", List.of("                     479.8/790k")), "the bar's panes stay plain");
		assertEquals(new Label("12", MenuNumbers.GOLD), MenuNumbers.composterUpgrade("Composter Speed XII"));
		assertEquals(new Label("0", MenuNumbers.DIM), MenuNumbers.composterUpgrade("Multi Drop"));
		assertNull(MenuNumbers.composterUpgrade("Go Back"));
	}

	/** 6.12.2026 (phase 2): Crop Milestones and Crop Upgrades as recorded. */
	@Test
	void cropTiers() {
		List<String> wheat = List.of("Harvest Wheat on your Garden to", "increase your Wheat tier!", "", "Total: 289,585,772", "",
				"Max tier reached!", "                     270,167,362", "", "You have reached the maximum tier", "for this item!");
		assertEquals(new Label("46", MenuNumbers.GREEN), MenuNumbers.cropMilestone("Wheat XLVI", wheat));
		List<String> cane = List.of("Harvest Sugar Cane on your Garden", "to increase your Sugar Cane tier!", "", "Total: 985,742,450");
		assertEquals(new Label("30", MenuNumbers.GOLD), MenuNumbers.cropMilestone("Sugar Cane XXX", cane), "not maxed: gold");
		assertNull(MenuNumbers.cropMilestone("Go Back", List.of("To Garden Milestones")));
		assertNull(MenuNumbers.cropMilestone("Garden Level XV", List.of("Rewards:", "  +3 Visitors")), "no crop");

		assertEquals(new Label("9", MenuNumbers.GREEN), MenuNumbers.cropUpgrade(List.of("Upgrade your Wheat tier to increase", "your  Wheat Fortune.", "",
				"Current Tier: 9/9", "Wheat Fortune: +45", "", "Click to view!")));
		assertEquals(new Label("3", MenuNumbers.GOLD), MenuNumbers.cropUpgrade(List.of("Current Tier: 3/9")));
		assertEquals(new Label("0", MenuNumbers.DIM), MenuNumbers.cropUpgrade(List.of("Current Tier: 0/9")));
		assertNull(MenuNumbers.cropUpgrade(List.of("To Garden Upgrades")));
	}

	/** 6.12.2026 (phase 2): Configure Plots as recorded - the pest's sign (U+E07F) stands before "This" and before "Pests". */
	@Test
	void plotPests() {
		List<String> infested = List.of("Preset: Emty", " This plot has 4  Pests!", "", "Left-click to modify!", "Right-click to teleport to this plot!");
		assertEquals(4, MenuNumbers.plotPests(infested));
		assertEquals(new Label("4", MenuNumbers.RED), MenuNumbers.plot(infested));
		List<String> clean = List.of("Preset: melonpum", "", "Left-click to modify!", "Right-click to teleport to this plot!");
		assertEquals(0, MenuNumbers.plotPests(clean));
		assertNull(MenuNumbers.plot(clean), "a plot without pests stays plain");
	}

	/** 6.12.2026 (phase 4): the Attribute Menu as recorded. */
	@Test
	void attributes() {
		List<String> nocturnal = List.of("Foraging", "", "Grants 9→+10  Sweep during the", "night.", "", "Source: Phanpyre Shard (C4)", "Rarity: COMMON",
				"Enabled: Yes", "", "Attribute Level: 9", "Syphon 23 shards to level up!", "Syphon 23 shards to max!", "", "Left-Click to open!", "Right-Click to toggle!");
		assertEquals(new Label("9", MenuNumbers.GOLD), MenuNumbers.attribute(nocturnal));
		assertFalse(MenuNumbers.attributeOff(nocturnal));
		List<String> maxed = List.of("Combat", "", "Source: Chill Shard (C12)", "Rarity: COMMON", "Enabled: Yes", "", "Attribute Level: 10 (MAX!)", "", "Left-Click to open!");
		assertEquals(new Label("10", MenuNumbers.GREEN), MenuNumbers.attribute(maxed));
		List<String> locked = List.of("Global", "", "Grants 0→+2  Health.", "", "Source: Grove Shard (C1)", "Rarity: COMMON", "", "Syphon 1 shard to unlock!",
				"Syphon 96 more to max!", "", "Left-Click to open!");
		assertNull(MenuNumbers.attribute(locked), "not unlocked yet: no number");
		assertFalse(MenuNumbers.attributeOff(locked), "no Enabled line: nothing to say");
		assertTrue(MenuNumbers.attributeOff(List.of("Enabled: No", "", "Attribute Level: 4")), "anything but Yes is off");
		assertNull(MenuNumbers.attribute(List.of("Attributes Found: 160/324", "Total XP: 422/3240")), "the menu's head item");
	}

	/** 6.12.2026 (phase 4): the Hunting Box - maxed and unsyphonable shards as recorded, one still to level as the box writes it. */
	@Test
	void huntingBoxShards() {
		List<String> maxed = List.of("Cave Dweller Family", "", "Animal Resistance X (Combat)", "", "Owned: 32 Shards", "Attribute Maxed!", "",
				"Right-click to convert to an item!", "", "COMMON COMBAT SHARD (ID C6)");
		assertEquals(new Label("32", MenuNumbers.DIM), MenuNumbers.shardOwned(maxed), "nothing to syphon it into: grey");
		assertFalse(MenuNumbers.syphonReady(maxed));
		List<String> chameleon = List.of("Reptile Family", "", "Owned: 2 Shards", "This Shard cannot be Syphoned!");
		assertEquals(new Label("2", MenuNumbers.DIM), MenuNumbers.shardOwned(chameleon));
		assertFalse(MenuNumbers.syphonReady(chameleon));
		List<String> ready = List.of("Owned: 12 Shards", "Syphon 4 shards to level up!");
		assertEquals(new Label("12", MenuNumbers.GOLD), MenuNumbers.shardOwned(ready));
		assertTrue(MenuNumbers.syphonReady(ready), "12 owned, 4 needed");
		assertFalse(MenuNumbers.syphonReady(List.of("Owned: 2 Shards", "Syphon 4 shards to level up!")), "not enough yet");
		assertTrue(MenuNumbers.syphonReady(List.of("Owned: 1 Shard", "Syphon 1 shard to unlock!")), "unlocks it");
		assertNull(MenuNumbers.shardOwned(List.of("Search for specific shards in your")), "no shard");
	}
}
