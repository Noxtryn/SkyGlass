package dev.skyglass.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** 6.12.2026 (docs/PHASES-53.md phase 1): an offer's costs as the owner's recorded shops write them. */
class ShopCostsTest {
	@Test
	void agathasShop() {
		// Agatha's Shop, recorded 6.12.2026: "Costs", one line per cost, then an empty line
		List<ShopCosts.Cost> cs = ShopCosts.costs(List.of("Grants +4  Fig Fortune.", "", "Costs", "Enchanted Fig Log x2", "Agatha's Coupon x5", "", "Click to unlock!"));
		assertEquals(List.of(new ShopCosts.Cost(ShopCosts.Kind.ITEM, "Enchanted Fig Log", 2), new ShopCosts.Cost(ShopCosts.Kind.ITEM, "Agatha's Coupon", 5)), cs);
		assertTrue(ShopCosts.offer(List.of("Click to unlock!"), "Agatha's Shop"));
	}

	@Test
	void coinsBitsAndEssence() {
		assertEquals(List.of(new ShopCosts.Cost(ShopCosts.Kind.COINS, "Coins", 50_000)), ShopCosts.costs(List.of("Cost", "50,000 Coins", "", "Click to trade!")));
		assertEquals(List.of(new ShopCosts.Cost(ShopCosts.Kind.BITS, "Bits", 2_500)), ShopCosts.costs(List.of("Cost", "2,500 Bits")));
		assertEquals(List.of(new ShopCosts.Cost(ShopCosts.Kind.ESSENCE, "Sun Gecko Essence", 50)), ShopCosts.costs(List.of("UNCOMMON ACCESSORY", "", "Cost", "50 Sun Gecko Essence", "", "Click to purchase!")));
		assertEquals(List.of(new ShopCosts.Cost(ShopCosts.Kind.ITEM, "Agatha's Coupon", 40)), ShopCosts.costs(List.of("Cost", "Agatha's Coupon x40", "", "Requires Agatha Level III.")));
	}

	@Test
	void skymartCopper() {
		// SkyMart Farming Essentials, recorded 6.12.2026: copper alone, and an item you trade in plus copper
		assertEquals(List.of(new ShopCosts.Cost(ShopCosts.Kind.COPPER, "Copper", 250)), ShopCosts.costs(List.of("RARE PET ITEM", "", "Cost", "250 Copper", "", "Click to trade!")));
		assertEquals(List.of(new ShopCosts.Cost(ShopCosts.Kind.ITEM, "Copper Ring", 1), new ShopCosts.Cost(ShopCosts.Kind.COPPER, "Copper", 50_000)),
				ShopCosts.costs(List.of("RARE ACCESSORY", "", "Cost", "Copper Ring", "50,000 Copper", "", "Click to trade!")));
		assertTrue(ShopCosts.offer(List.of("Cost", "250 Copper", "", "Click to trade!"), "SkyMart Farming Tools"));
	}

	@Test
	void notAnOffer() {
		assertTrue(ShopCosts.costs(List.of("Grants +10 Sweep.", "", "UNLOCKED")).isEmpty(), "no costs: nothing to frame");
		assertFalse(ShopCosts.offer(List.of("Cost", "25 Mithril Powder", "", "Click to upgrade!"), "Heart of the Mountain"), "a perk that costs powder is no shop offer");
	}
}
