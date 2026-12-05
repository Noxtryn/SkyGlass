package dev.skyglass.garden;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Phase 8 (5.2): crops by name and tool, the milestone data (SkyHanni-REPO), the tab list's milestone line, the farm calculator's
 * amounts, the contest's title and a tool's count (lines and data from the owner's cached tools and logs).
 */
class Phase8Test {
	@Test void cropsByNameAndTool() {
		assertEquals(Crop.SUGAR_CANE, Crop.byName("Sugar Cane"));
		assertEquals(Crop.SUGAR_CANE, Crop.byName("sugarcane"));
		assertEquals(Crop.NETHER_WART, Crop.byName("warts"));
		assertEquals(Crop.COCOA_BEANS, Crop.byName("cocoa"));
		assertEquals(Crop.WILD_ROSE, Crop.byName("wild_rose"));
		assertNull(Crop.byName("diamond"));
		assertEquals(Crop.WHEAT, Crop.ofTool("THEORETICAL_HOE_WHEAT_3"));
		assertEquals(Crop.MELON, Crop.ofTool("MELON_DICER_3"));
		assertEquals(Crop.MUSHROOM, Crop.ofTool("FUNGI_CUTTER_3"));
		assertEquals(Crop.SUNFLOWER, Crop.ofTool("THEORETICAL_HOE_SUNFLOWER_3"));
		assertNull(Crop.ofTool("HOE_OF_GREATER_TILLING"));
	}

	@Test void gardenData() {
		long[] wheat = GardenData.milestones(Crop.WHEAT);
		assertEquals(46, wheat.length);
		assertEquals(30, wheat[0]);
		assertEquals(46, GardenData.milestones(Crop.WILD_ROSE).length);
		assertEquals("UNCOMMON", GardenData.rarity("Alchemist"));
		assertEquals("LEGENDARY", GardenData.rarity("Madame Eleanor Q. Goldsworth III"));
		assertEquals(0x55FF55, GardenData.rarityColor("Xalx"));
		assertEquals(-1, GardenData.rarityColor("Nobody Known"));
	}

	@Test void theMilestoneLine() {
		CropMilestones.Progress p = CropMilestones.parse("Wheat 22: 54.3%");
		assertEquals(Crop.WHEAT, p.crop());
		assertEquals(22, p.tier());
		assertEquals(54.3, p.pct(), 1e-9);
		assertEquals(Crop.NETHER_WART, CropMilestones.parse("Nether Wart XII: 3%").crop());
		assertNull(CropMilestones.parse("Farming 42: 12.3%"), "a skill, no crop");
		long[] steps = {30, 50, 80};
		assertEquals(15, CropMilestones.left(steps, 0, 50));
		assertEquals(-1, CropMilestones.left(steps, 3, 0), "at the top");
		assertArrayEquals(new double[] {1, 10}, CropMilestones.after(steps, 0, 50, 20), 1e-9);
		assertArrayEquals(new double[] {3, 100}, CropMilestones.after(steps, 0, 0, 1000), 1e-9);
	}

	@Test void amounts() {
		assertEquals(5000, FarmCalc.amount("5000"));
		assertEquals(5000, FarmCalc.amount("5k"));
		assertEquals(1_500_000, FarmCalc.amount("1.5m"));
		assertEquals(2000, FarmCalc.amount("2,000"));
		assertEquals(-1, FarmCalc.amount("1h"), "a time is no amount");
		assertEquals(-1, FarmCalc.amount("wheat"));
	}

	@Test void theContestTitle() {
		assertEquals("12,345 blocks · 19.6 BPS", JacobContest.text(12_345, 630_000));
		assertEquals("40 blocks", JacobContest.text(40, 0));
	}

	@Test void aToolsCount() {
		assertEquals(3_282_040, FarmingHud.counter(null, List.of("Farming Tool", "Cultivating VIII 3,282,040", "10M crops to tier up!"), null));
		String[] named = {null};
		assertEquals(1234, FarmingHud.counter(null, List.of("Counter: 1,234 Wheat"), named));
		assertEquals("Wheat", named[0]);
		assertEquals(-1, FarmingHud.counter(null, List.of("Cultivating X"), null), "at Cultivating X the number is in the data");
	}
}
