package dev.skyglass.overlay;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Phase 10 (5.2): the lines of the owner's recorded Bazaar product page ("Emerald ➜ Enchanted Emerald") and the helpers' sums. */
class MarketHelpersTest {
	@Test void theBazaarPage() {
		assertEquals(1292.9, MarketHelpers.perUnit(List.of("Enchanted Emerald", "", "Price per unit: 1,292.9 coins", "Stack price: 82,746 coins")), 1e-9);
		assertEquals(1050, MarketHelpers.perUnit(List.of("Inventory: None!", "", "Price per unit: 1,050 coins")), 1e-9);
		assertEquals(1050.0, MarketHelpers.first(List.of("Enchanted Emerald", "", "Top Orders:", "- 1,050.0 coins each | 63,001x in 1 order",
				"- 1,038.0 coins each | 29,363x in 1 order")), 1e-9);
		assertEquals(1292.9, MarketHelpers.first(List.of("Top Offers:", "- 1,292.9 coins each | 777x from 1 offer")), 1e-9);
		assertEquals(-1, MarketHelpers.first(List.of("Click to setup Buy Order!")), 1e-9);
		assertEquals("+23.1%", MarketHelpers.pct(1050, 1292.8));
		assertEquals("-18.8%", MarketHelpers.pct(1292.9, 1050.1));
	}

	@Test void coinsInATrade() {
		assertEquals(1_200_000, MarketHelpers.coins("1.2M coins"), 1e-6);
		assertEquals(250_000, MarketHelpers.coins("250,000 Coins"), 1e-6);
		assertEquals(-1, MarketHelpers.coins("Hyperion"), 1e-9);
	}

	@Test void theUnderbidAndTheSearch() {
		assertEquals(47_999_999, MarketHelpers.underbid(48_000_000, 1));
		assertEquals(1_199, MarketHelpers.underbid(100, 12), "a stack: the lowest BIN of one times the count");
		assertEquals(-1, MarketHelpers.underbid(0, 1));
		assertEquals("bz Enchanted Emerald", MarketHelpers.searchCommand("Enchanted Emerald", true));
		assertEquals("ahs Hyperion", MarketHelpers.searchCommand(" Hyperion ", false));
	}
}
