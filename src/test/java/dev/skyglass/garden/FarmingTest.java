package dev.skyglass.garden;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.events.SbTime;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 6.12.2026 (asked for: SkyHanni's farming, with icons of our own): what the cards, titles and keys work out, with the game's recorded texts. */
class FarmingTest {
	/** The list of events names items for its icons: the game's registries first, whichever test runs before this one. */
	@BeforeAll
	static void boot() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
	}

	// ------------------------------------------------------------------------------------------------ crop milestones

	private static final long[] WHEAT = GardenData.milestones(Crop.WHEAT);

	@Test
	void aMilestoneOnTheWay() {
		// the first steps of wheat: 30, 50, 80, 200 ...
		assertEquals(new CropCounts.Stand(0, 0, 30, 46), CropCounts.stand(WHEAT, 0));
		assertEquals(new CropCounts.Stand(1, 0, 50, 46), CropCounts.stand(WHEAT, 30));
		CropCounts.Stand s = CropCounts.stand(WHEAT, 30 + 50 + 20);
		assertEquals(new CropCounts.Stand(2, 20, 80, 46), s);
		assertEquals(25.0, s.pct());
		assertEquals(60, s.left());
		assertEquals("2", s.label());
		assertEquals("3", s.next());
		assertNull(CropCounts.stand(new long[0], 5), "a crop without steps");
	}

	/** Recorded 6.12.2026: "Wheat XLVI", "Total: 289,585,772", "Max tier reached!" - the game counts on, SkyGlass in steps of the last tier. */
	@Test
	void pastTheLastTier() {
		long all = 0;
		for (long l : WHEAT) all += l;
		assertEquals(new CropCounts.Stand(46, 0, 800_000, 46), CropCounts.stand(WHEAT, all));
		CropCounts.Stand s = CropCounts.stand(WHEAT, 289_585_772L);
		assertEquals(46 + (289_585_772L - all) / 800_000, s.tier());
		assertEquals("46 +336", s.label());
		assertTrue(s.over());
		assertEquals(0, GardenHud.toLast(WHEAT, s));
	}

	@Test
	void whatTheMenuSays() {
		List<String> wheat = List.of("Harvest Wheat on your Garden to", "increase your Wheat tier!", "", "Total: 289,585,772", "", "Max tier reached!", "                     270,167,362");
		assertEquals(289_585_772L, CropCounts.menuTotal(wheat));
		assertEquals(Crop.WHEAT, CropCounts.menuCrop("Wheat XLVI"));
		assertEquals(Crop.MELON, CropCounts.menuCrop("Melon Slice XLVI"));
		assertEquals(Crop.COCOA_BEANS, CropCounts.menuCrop("Cocoa Beans XLVI"));
		assertEquals(Crop.WILD_ROSE, CropCounts.menuCrop("Wild Rose XLVI"));
		assertNull(CropCounts.menuCrop("Go Back"));
		assertEquals(-1, CropCounts.menuTotal(List.of("To Garden Milestones")));
	}

	@Test
	void theTabListPutsItRight() {
		long at = CropCounts.total(WHEAT, 22, 54.3);
		CropCounts.Stand s = CropCounts.stand(WHEAT, at);
		assertEquals(22, s.tier());
		assertEquals(54.3, s.pct(), 0.01);
		assertFalse(CropCounts.apart(s, 22, 54.3));
		assertFalse(CropCounts.apart(s, 22, 55.5), "the tab list is a moment behind: no reason to change anything");
		assertTrue(CropCounts.apart(s, 22, 70));
		assertTrue(CropCounts.apart(s, 23, 54.3));
	}

	@Test
	void timesAtYourRate() {
		assertEquals(3_600_000, CropCounts.time(1_000_000, 1_000_000));
		assertEquals(-1, CropCounts.time(10, 0));
		CropCounts.Stand s = CropCounts.stand(WHEAT, 0);
		long all = 0;
		for (long l : WHEAT) all += l;
		assertEquals(all, GardenHud.toLast(WHEAT, s));
	}

	// ------------------------------------------------------------------------------------------------ the tool

	/** The owner's own tools, 6.12.2026. */
	@Test
	void theToolsLevel() {
		ToolLevel melon = ToolLevel.of(List.of("Delicate V", "", "Level 45 -> 46   (2.8M/3.5M)", "                           80.53%", "", "Bountiful Bonus"));
		assertEquals(new ToolLevel(45, false, 80.53, false, 700000), melon);
		assertEquals("45 · 81%", melon.label());
		ToolLevel max = ToolLevel.of(List.of("Level 50 (MAX!)   (39.4k/200k)", "                           19.7%", "", "This item can be reforged!"));
		assertEquals(new ToolLevel(50, true, 19.7, false, 160600), max);
		assertEquals("50 · 20%", max.label());
		ToolLevel full = ToolLevel.of(List.of("Level 43 -> 44   (2.5M/2.5M)", "                           100%", "OVERCLOCK REQUIRED!"));
		assertEquals(new ToolLevel(43, false, 100, true, 0), full);
		assertEquals("Overclock for 44", full.label());
		assertNull(ToolLevel.of(List.of("Farming Fortune: +10", "UNCOMMON FARMING TOOL")));
	}

	@Test
	void fortuneOfTheTabList() {
		assertArrayEquals(new String[] {"1,540", "+327"}, FarmingHud.fortune(Map.of("Farming Fortune", "1,540", "Wheat Fortune", "327"), Crop.WHEAT));
		assertArrayEquals(new String[] {"1,540", "+307"}, FarmingHud.fortune(Map.of("Farming Fortune", "1,540", "Melon Slice Fortune", "307"), Crop.MELON));
		assertArrayEquals(new String[] {"", ""}, FarmingHud.fortune(Map.of(), Crop.WHEAT));
	}

	/** The sheet's first cells are the crops in their order; every other icon has a cell after them. */
	@Test
	void everyCropHasItsIcon() throws Exception {
		assertEquals(FarmIcons.PEST, Crop.values().length, "the pest's icon is the first after the crops");
		assertEquals(FarmIcons.CELLS - 1, FarmIcons.RANKS);
		try (InputStream in = FarmIcons.class.getResourceAsStream("/assets/skyglass/textures/gui/farming.png")) {
			assertNotNull(in);
			java.awt.image.BufferedImage img = javax.imageio.ImageIO.read(in);
			int cell = FarmIcons.CELL;
			assertEquals(FarmIcons.SHEET_W, img.getWidth());
			assertEquals(FarmIcons.SHEET_H, img.getHeight());
			assertTrue(FarmIcons.CELLS <= img.getWidth() / cell * (img.getHeight() / cell));
			for (int c = 0; c < FarmIcons.CELLS; c++) { // the middle of a cell is never empty
				boolean drawn = false;
				for (int y = cell / 4; y < cell * 3 / 4 && !drawn; y += 2)
					for (int x = cell / 4; x < cell * 3 / 4 && !drawn; x += 2) drawn = (img.getRGB(c % FarmIcons.COLS * cell + x, c / FarmIcons.COLS * cell + y) >>> 24) > 200;
				assertTrue(drawn, "cell " + c);
			}
		}
	}

	// ------------------------------------------------------------------------------------------------ the loadout for the pests

	@Test
	void whichLoadoutYouPutOn() {
		assertEquals("Mining", Loadouts.equipped("You equipped Mining!"));
		assertEquals("Ore Mining", Loadouts.equipped("You equipped Ore Mining!"));
		assertNull(Loadouts.equipped("Autopet equipped your [Lvl 100] Scatha! VIEW RULE"));
		assertNull(Loadouts.equipped("You cannot equip this loadout because the HOTM component is on cooldown! (9m 12s)"));
		List<String> known = List.of("Mining", "Foraging", "Fishing");
		assertTrue(Loadouts.loadout("Mining", known));
		assertTrue(Loadouts.loadout("Loadout 7", known), "one without a name");
		assertFalse(Loadouts.loadout("Royal Titanium Cloak", known), "a piece of equipment is no loadout");
		assertTrue(Loadouts.loadout("Farming", List.of()), "the menu was never open: the line is all there is");
	}

	@Test
	void theCooldownOfTheTabList() {
		assertEquals(252, Loadouts.cooldown("4m 12s"));
		assertEquals(45, Loadouts.cooldown("45s"));
		assertEquals(0, Loadouts.cooldown("READY"));
		assertEquals(-1, Loadouts.cooldown("MAX PESTS"));
		assertEquals(-1, Loadouts.cooldown(null));
	}

	@Test
	void whenToChangeTheLoadout() {
		// farming, the cooldown not down to ten seconds yet - then down to it
		assertEquals(Loadouts.NOTHING, Loadouts.due(60, 10, true, -1, "Farm", "Pest", false, false));
		assertEquals(Loadouts.PEST, Loadouts.due(10, 10, true, -1, "Farm", "Pest", false, false));
		assertEquals(Loadouts.PEST, Loadouts.due(0, 10, true, 500_000, "Farm", "Pest", false, false), "the cooldown is over and no pest came: still worth it");
		assertEquals(Loadouts.PEST, Loadouts.due(165, 165, true, -1, "Farm", "Pest", false, false), "as early as you like");
		assertEquals(Loadouts.NOTHING, Loadouts.due(5, 10, true, -1, "Pest", "Pest", false, false), "already worn");
		assertEquals(Loadouts.NOTHING, Loadouts.due(5, 10, false, -1, "Farm", "Pest", false, false), "not farming");
		assertEquals(Loadouts.NOTHING, Loadouts.due(-1, 10, true, -1, "Farm", "Pest", false, false), "MAX PESTS: none will come");
		// the pests are there
		assertEquals(Loadouts.FARM, Loadouts.due(300, 10, true, 2_000, "Pest", "Pest", true, false));
		assertEquals(Loadouts.NOTHING, Loadouts.due(300, 10, true, 2_000, "Farm", "Pest", true, false), "you are back already");
		assertEquals(Loadouts.NOTHING, Loadouts.due(300, 10, true, 120_000, "Pest", "Pest", true, false), "two minutes later nobody needs to hear it");
		// no loadout chosen: the titles say it all the same, the way back only after the way there
		assertEquals(Loadouts.PEST, Loadouts.due(8, 10, true, -1, "", "", false, false));
		assertEquals(Loadouts.FARM, Loadouts.due(300, 10, true, 2_000, "", "", true, false));
		assertEquals(Loadouts.NOTHING, Loadouts.due(300, 10, true, 2_000, "", "", false, false));
		// and a change after the title counts as the pest gear, until the next one
		assertEquals(Loadouts.NOTHING, Loadouts.due(0, 10, true, -1, "Farm", "", true, true), "you changed: nothing more to say");
		assertEquals(Loadouts.FARM, Loadouts.due(300, 10, true, 2_000, "Farm", "", false, true));
		assertEquals(Loadouts.PEST, Loadouts.due(5, 10, true, -1, "Farm", "Pest", true, true), "with a name chosen only that name counts");
	}

	/** Both are set to ten seconds at first and share one place: only the loadout's title comes, it says the cooldown too. */
	@Test
	void theCooldownsTitleLeavesItToTheLoadouts() {
		assertTrue(Loadouts.speaks(Loadouts.PEST, Loadouts.NOTHING, 0, Long.MAX_VALUE), "it comes with the next look");
		assertTrue(Loadouts.speaks(Loadouts.PEST, Loadouts.PEST, 1, 400), "it came a moment ago");
		assertTrue(Loadouts.speaks(Loadouts.PEST, Loadouts.PEST, 1, 14_500), "it comes again in a moment");
		assertFalse(Loadouts.speaks(Loadouts.PEST, Loadouts.PEST, 1, 5_000), "five seconds after it there is room for the other one");
		assertFalse(Loadouts.speaks(Loadouts.PEST, Loadouts.PEST, 3, 40_000), "said three times long before: it does not come again");
		assertFalse(Loadouts.speaks(Loadouts.NOTHING, Loadouts.NOTHING, 0, Long.MAX_VALUE), "not farming, or worn already");
	}

	// ------------------------------------------------------------------------------------------------ Jacob's contests

	/** Recorded 6.12.2026, 16:38: "Upcoming Contests" - the clover (a sign of the game's own font) marks the bonus crop. */
	@Test
	void jacobsSchedule() {
		long now = 1_796_571_516_000L; // 6.12.2026 16:38:36, Summer 2nd
		List<String> lore = List.of("Schedule", "", "Summer 4th", "○ Mushroom", " Carrot", "○ Cactus", "", "Summer 7th", "○ Sugar Cane", " Moonflower", "○ Potato", "",
				"View this info in your full", "SkyBlock calendar!");
		Map<Long, List<Crop>> s = Contests.schedule(lore, now);
		assertEquals(2, s.size());
		long first = Contests.next(now).start();
		assertEquals(List.of(Crop.CARROT, Crop.MUSHROOM, Crop.CACTUS), s.get(first), "the next contest of the calendar is the menu's first one");
		assertEquals(List.of(Crop.MOONFLOWER, Crop.SUGAR_CANE, Crop.POTATO), s.get(first + 3 * SbTime.DAY_MS));
	}

	@Test
	void aCropInALine() {
		assertEquals(Crop.WHEAT, Contests.crop("○ Wheat 1,234 (#12)"));
		assertEquals(Crop.SUGAR_CANE, Contests.crop("○ Sugar Cane"));
		assertNull(Contests.crop("Collected: 43,210"));
	}

	// ------------------------------------------------------------------------------------------------ the end of a lane

	@Test
	void aLanesEndIsLearned() {
		LaneEnd.Lanes l = new LaneEnd.Lanes();
		// the first lane: 60 blocks along x, nothing is known yet
		double x = 0;
		for (; x < 60; x += 0.3) assertEquals(-1, l.step(x, 5, 0.3, 0, true));
		for (int i = 0; i < 6; i++) l.step(x, 5, 0, 0, true); // the wall
		// over to the next lane (three blocks are no lane) and back
		for (double z = 5; z < 8; z += 0.2) l.step(x, z, 0, 0.2, true);
		for (; x > 0; x -= 0.3) l.step(x, 8, -0.3, 0, true);
		for (int i = 0; i < 6; i++) l.step(x, 8, 0, 0, true);
		assertEquals(2, l.ends.size(), "both ends, not the steps between the lanes");
		// the third lane: the end is known from its first block
		double left = l.step(10, 11, 0.3, 0, true);
		assertEquals(50, left, 1.0);
		assertEquals(50 / (0.3 * 20), l.seconds(left), 0.3);
	}

	@Test
	void aLineYouWalkPastWasNoEnd() {
		LaneEnd.Lanes l = new LaneEnd.Lanes();
		double x = 0;
		for (; x < 40; x += 0.3) l.step(x, 5, 0.3, 0, true);
		for (int i = 0; i < 6; i++) l.step(x, 5, 0, 0, true); // stopped for a visitor, not for a wall
		assertEquals(1, l.ends.size());
		for (x = 10; x < 60; x += 0.3) l.step(x, 5, 0.3, 0, true);
		assertEquals(0, l.ends.size(), "walked over: forgotten");
	}

	@Test
	void aHaltIsNoEnd() {
		LaneEnd.Lanes l = new LaneEnd.Lanes();
		double x = 0;
		for (; x < 40; x += 0.3) l.step(x, 5, 0.3, 0, true);
		for (int i = 0; i < 6; i++) l.step(x, 5, 0, 0, true); // the server stumbled
		l.step(x += 0.3, 5, 0.3, 0, true);
		assertEquals(0, l.ends.size(), "on the same way: no end");
		for (; x < 90; x += 0.3) l.step(x, 5, 0.3, 0, true);
		for (int i = 0; i < 6; i++) l.step(x, 5, 0, 0, true); // the wall
		assertEquals(1, l.ends.size());
		// the way back is left for something else (pests): where that run stopped says nothing, and the next one starts anew
		for (; x > 50; x -= 0.3) l.step(x, 8, -0.3, 0, true);
		l.pause();
		l.step(20, 8, -0.3, 0, true);
		for (int i = 0; i < 6; i++) l.step(20, 8, 0, 0, true);
		assertEquals(1, l.ends.size());
	}

	// ------------------------------------------------------------------------------------------------ the cards' places

	/** The owner's screen (1920 x 1080 at GUI scale 2) with his own places of the farming, scoreboard and live player cards, the profit card where it stands by itself. */
	@Test
	void theCardsStandClearOfEachOther() {
		int sw = 960, sh = 540;
		java.util.Map<String, int[]> box = new java.util.LinkedHashMap<>(); // x, y, width, height - as tall as they get
		box.put("farming", new int[] {4, 50, 160, 130});
		box.put("profit", new int[] {6, 227, 184, 240});
		box.put("live player", new int[] {304, 402, 76, 116});
		box.put("scoreboard", new int[] {792, 171, 158, 250});
		int[][] size = {{156, 250}, {156, 150}, {156, 105}, {156, 140}, {156, 120}, {156, 54}};
		String[] ids = {"milestone", "pests", "contest", "weight", "visitors", "composter"};
		for (int i = 0; i < ids.length; i++) {
			int[] p = GardenHud.spot(ids[i], sw, sh);
			box.put(ids[i], new int[] {p[0], p[1], size[i][0], size[i][1]});
		}
		List<String> names = new java.util.ArrayList<>(box.keySet());
		for (int i = 0; i < names.size(); i++)
			for (int k = i + 1; k < names.size(); k++) {
				int[] a = box.get(names.get(i)), b = box.get(names.get(k));
				assertFalse(a[0] < b[0] + b[2] && b[0] < a[0] + a[2] && a[1] < b[1] + b[3] && b[1] < a[1] + a[3], names.get(i) + " and " + names.get(k) + " lie over each other");
			}
		for (String id : ids) { // and on the screen in a small window, too
			int[] p = GardenHud.spot(id, 640, 360);
			assertTrue(p[0] >= 0 && p[0] + 156 <= 640 && p[1] >= 0 && p[1] < 300, id);
		}
	}

	// ------------------------------------------------------------------------------------------------ the keys

	@Test
	void whichKeyDoesWhat() {
		int[] keys = {32, -1, -1, -1, -1, -1, 1003, -1}; // break on the space bar, jump on a side button
		assertEquals(List.of(0), FarmKeys.hit(32, keys));
		assertEquals(List.of(6), FarmKeys.hit(1003, keys));
		assertEquals(List.of(), FarmKeys.hit(65, keys));
		assertEquals(List.of(), FarmKeys.hit(-1, keys), "a key the game does not know is never one of them");
		assertTrue(FarmKeys.any(keys));
		assertFalse(FarmKeys.any(new int[] {-1, -1}));
		assertEquals(8, FarmKeys.NAMES.length);
	}

	// ------------------------------------------------------------------------------------------------ the rest

	@Test
	void whatYouFarmed() {
		Map<String, long[]> days = new TreeMap<>(Map.of("2026-11-01", new long[] {5, 5}, "2026-12-05", new long[] {1000, 60_000}, "2026-12-06", new long[] {2000, 100_000}));
		assertArrayEquals(new long[] {3000, 160_000}, FarmLog.sum(days, "2026-12-01"));
		assertArrayEquals(new long[] {3005, 160_005}, FarmLog.sum(days, ""));
		assertEquals("2,000 blocks in 1m 40s (20.0 a second)", FarmLog.text(2000, 100_000));
		assertEquals("7 blocks", FarmLog.text(7, 0));
	}

	@Test
	void aSprayOnAnyPlot() {
		assertEquals(12 * 60, GardenAlerts.sprayLeft("Compost (12m)"));
		assertEquals(65, GardenAlerts.sprayLeft("Plant Matter (1m 5s)"));
		assertEquals(0, GardenAlerts.sprayLeft("None"));
		assertEquals(-1, GardenAlerts.sprayLeft(null));
		Map<String, Long> kept = new TreeMap<>();
		long now = 1_000_000_000L;
		assertEquals("", GardenAlerts.spraysOver(kept, "Plot - 5", 720, now), "learned: nothing to say");
		assertNull(GardenAlerts.spraysOver(kept, "Plot - 5", 660, now + 70_000), "the tab list counts in minutes");
		assertEquals("", GardenAlerts.spraysOver(kept, "Plot - 9", 1200, now + 80_000));
		assertNull(GardenAlerts.spraysOver(kept, "Plot - 9", 600, now + 700_000));
		assertEquals("Plot - 5", GardenAlerts.spraysOver(kept, "Plot - 9", 560, now + 721_000), "its time ran out while you stood elsewhere");
		assertEquals("", GardenAlerts.spraysOver(kept, "Plot - 9", 0, now + 730_000), "washed off: no title");
		assertTrue(kept.isEmpty());
		kept.put("Plot - 3", now);
		assertEquals("", GardenAlerts.spraysOver(kept, "", -1, now + 3_600_000), "ended long ago, while you were not there");
	}

	/** The SkyHanni-REPO's patterns (MIT): one pest alone, the barn, and what killing pests gives. */
	@Test
	void pestsThatSpawned() {
		assertArrayEquals(new String[] {"1", "5"}, GardenAlerts.spawned("EWW! A \uE07F Pest has appeared in Plot - 5!"));
		assertArrayEquals(new String[] {"1", "The Barn"}, GardenAlerts.spawned("YUCK! A \uE07F Pest has appeared in The Barn!"));
		assertArrayEquals(new String[] {"4", "The Barn"}, GardenAlerts.spawned("GROSS! 4 \uE07F Pests have spawned in The Barn!"));
		assertNull(GardenAlerts.spawned("GROSS! While you were offline, \uE07F Pests spawned in Plots 1, 2 and 3!"), "they came while you were away: no loadout to change");
		assertArrayEquals(new String[] {"+66", "28m 12s"}, GardenAlerts.bonus("+66\uE051 28m 12s"));
		assertArrayEquals(new String[] {"", ""}, GardenAlerts.bonus("INACTIVE"));
		assertNull(GardenAlerts.bonus(null));
	}

	@Test
	void rareCropsAndCropFever() {
		assertEquals("Cropie", FarmLuck.rare("RARE CROP! Cropie (Armor Set Bonus)"));
		assertEquals("Burrowing Spores", FarmLuck.rare("VERY RARE CROP! Burrowing Spores"));
		assertNull(FarmLuck.rare("RARE DROP! Enchanted Book"));
		assertEquals(60, FarmLuck.fever("WOAH! You caught a case of the CROP FEVER for 60 seconds!"));
		assertEquals(0, FarmLuck.fever("GONE! Your CROP FEVER has been cured!"));
		assertEquals(-1, FarmLuck.fever("You caught a cold"));
		Map<String, Integer> counts = new java.util.LinkedHashMap<>(Map.of("Cropie", 12, "Squash", 3));
		assertEquals("Cropie 12 · Squash 3", FarmLuck.text(counts));
	}

	@Test
	void aPersonalBest() {
		String a = JacobContest.best("[NPC] Jacob: You collected 110,000 items! PERSONAL BEST!", "", 110_000);
		assertEquals("110,000 collected", a);
		String b = JacobContest.best("[NPC] Jacob: Your previous Personal Best was 100,000.", a, 110_000);
		assertEquals("110,000 collected  ·  +10.0%", b);
		assertEquals(b + "  ·  +45 Wheat Fortune", JacobContest.best("[NPC] Jacob: Your Personal Bests perk is now granting you +45\uE051 Wheat Fortune!", b, 110_000));
		assertNull(JacobContest.best("[NPC] Jacob: The Farming Contest is over!", "", 0));
	}

	/** A month of the SkyBlock calendar: the contest of a day, its bonus crop first. */
	@Test
	void theCalendarsMonths() {
		assertTrue(GardenMenus.wanted("late spring, year 442"));
		assertFalse(GardenMenus.wanted("calendar and events"));
		assertEquals(List.of(Crop.CARROT, Crop.MUSHROOM, Crop.CACTUS), Contests.day(List.of("12:00am-11:59pm: Jacob's Farming Contest (20m)", "○ Mushroom", "\uE051 Carrot", "○ Cactus", "", "Dark Auction")));
		assertEquals(List.of(), Contests.day(List.of("Dark Auction", "Wheat festival")));
		long at = Contests.start("summer", 4, 442);
		assertEquals("Summer 4th", SbTime.at(at).text());
		assertEquals(442, SbTime.at(at).year());
		assertEquals(-1, Contests.start("march", 4, 442));
	}

	@Test
	void whatAVisitorWants() {
		assertEquals(Crop.NETHER_WART, GardenData.wants("Alchemist"));
		assertEquals(Crop.CARROT, GardenData.wants("Anita"));
		assertNull(GardenData.wants("Andrew"));
		assertTrue(Crop.farmingTool("ADVANCED_GARDENING_HOE"));
		assertTrue(Crop.farmingTool("THEORETICAL_HOE_WHEAT_3"));
		assertFalse(Crop.farmingTool("HYPERION"));
	}

	@Test
	void theComposter() {
		assertArrayEquals(new double[] {8450, 20_000}, GardenHud.fraction("8,450/20,000"));
		assertArrayEquals(new double[] {479.8, 790_000}, GardenHud.fraction("479.8/790k"));
		assertNull(GardenHud.fraction("6m 40s"));
	}

	/** Recorded 6.12.2026: "(1/3) Loadouts" - the worn one ("Mining") has no "Left-click to equip!". */
	@Test
	void theLoadoutsMenu() {
		assertTrue(GardenMenus.wanted("(1/3) loadouts"));
		assertTrue(GardenMenus.wanted("loadouts"));
		assertTrue(GardenMenus.wanted("crop milestones"));
		assertFalse(GardenMenus.wanted("loadout 1"), "a single loadout's own menu");
		dev.skyglass.board.BoardTracker.setMemoryOnly(true);
		String[] names = new String[54];
		List<List<String>> lore = new ArrayList<>(java.util.Collections.nCopies(54, null));
		List<String> parts = List.of("Helmet: Jaded Yog Helmet", "Chestplate: Jaded Yog Chestplate", "Leggings: Jaded Yog Leggings", "Boots: Jaded Yog Boots", "", "Necklace: Royal Titanium Necklace",
				"Cloak: Royal Titanium Cloak", "Belt: Royal Titanium Belt", "");
		List<String> worn = new ArrayList<>(parts), other = new ArrayList<>(parts);
		worn.add("Right-click to edit");
		other.add("Left-click to equip!");
		other.add("Right-click to edit");
		names[10] = "Royal Titanium Necklace"; // what you wear stands beside them: no loadout
		lore.set(10, List.of("Mining Speed: +40 (+10)", "Right-click to equip!"));
		names[14] = "Mining";
		lore.set(14, worn);
		names[15] = "Foraging";
		lore.set(15, other);
		names[16] = "Fishing";
		lore.set(16, other);
		Loadouts.onMenu(1, names, lore);
		assertEquals(List.of("Mining", "Foraging", "Fishing"), Loadouts.names());
		assertEquals("Mining", Loadouts.worn());
		assertArrayEquals(new String[] {"Not set", "Mining", "Foraging", "Fishing", "Farm"}, Loadouts.choices("Farm"));
	}
}
