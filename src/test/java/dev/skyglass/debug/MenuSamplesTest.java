package dev.skyglass.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** 4.19: which menus are kept, and under which name. */
class MenuSamplesTest {
	@Test void keepsTheMarketsAndTheCrimsonBoards() {
		for (String t : new String[] {"Auctions Browser", "Co-op Auction House", "Create BIN Auction", "Confirm Purchase", "Manage Orders",
				"Bazaar ➜ Enchanted Coal", "How many do you want?", "Mage Town Board", "Town Board", "Fishing", "Wanted", "Master Tao's Challenges", "SkyBlock Menu", "Your Skills"}) {
			assertTrue(MenuSamples.wanted(t), t);
		}
		for (String t : new String[] {"Large Chest", "Ender Chest (2/9)", null}) {
			assertFalse(MenuSamples.wanted(t), String.valueOf(t));
		}
	}

	@Test void oneFilePerKindOfMenu() {
		assertEquals("auctions-browser.txt", MenuSamples.fileName("Auctions Browser"));
		assertEquals("bazaar-farming.txt", MenuSamples.fileName("Bazaar ➜ Farming"));
		assertEquals(MenuSamples.fileName("Your Bids (1/2)"), MenuSamples.fileName("Your Bids (2/2)"));
		assertEquals("menu.txt", MenuSamples.fileName("12,500"));
	}
}
