package dev.skyglass.overlay;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** 4.11: what the market views read from an offer's lore. */
class MarketTextTest {
	@Test
	void readsTheListedPrice() {
		MarketText.Price bin = MarketText.price(List.of("Seller: [MVP+] Someone", "Buy it now: 1,250,000 coins", "", "Ends in: 5h"));
		assertEquals(MarketText.Kind.BIN, bin.kind());
		assertEquals(1_250_000, bin.coins());
		MarketText.Price bid = MarketText.price(List.of("Starting bid: 500 coins", "Bids: 3 bids", "Top bid: 9,000 coins"));
		assertEquals(MarketText.Kind.BID, bid.kind(), "the top bid counts, not where it started");
		assertEquals(9_000, bid.coins());
		MarketText.Price bz = MarketText.price(List.of("Buy price: 3.4 coins", "Sell price: 2.9 coins"));
		assertEquals(MarketText.Kind.BUY, bz.kind());
		assertEquals(3.4, bz.coins(), 1e-9);
	}

	@Test
	void noPriceWhereTheLoreNamesNone() {
		assertNull(MarketText.price(List.of()));
		assertNull(MarketText.price(List.of("Click to view!", "Damage: +120", "Priceless: yes")));
		assertNull(MarketText.price(List.of("Price: 0 coins")));
	}

	@Test
	void comparesWithTheLowestBin() {
		assertEquals(-12, MarketText.deal(880, 1, 1000.0));
		assertEquals(0, MarketText.deal(2000, 2, 1000.0), "a stack is compared per item");
		assertEquals(30, MarketText.deal(1300, 1, 1000.0));
		assertNull(MarketText.deal(1300, 1, null));
		assertNull(MarketText.deal(1300, 1, 0.0));
		assertEquals("12% under lowest BIN", MarketText.dealWords(-12));
		assertEquals("30% over lowest BIN", MarketText.dealWords(30));
		assertEquals("at lowest BIN", MarketText.dealWords(0));
		assertEquals(0x6BE68A, MarketText.dealColor(-12));
		assertEquals(0xFF8A80, MarketText.dealColor(30));
		assertEquals(MarketText.dealColor(null), MarketText.dealColor(3), "a small difference stays quiet");
	}

	@Test
	void readsYourOrders() {
		MarketText.Order buy = MarketText.order("BUY Enchanted Coal", List.of("Worth 12k coins", "", "Order amount: 1,000x", "Filled: 370/1,000 37%", "", "Price per unit: 12.3 coins"));
		assertTrue(buy.buy());
		assertEquals("Enchanted Coal", buy.product());
		assertEquals(37, buy.percent());
		assertEquals(12.3, buy.unit(), 1e-9);
		MarketText.Order sell = MarketText.order("SELL Enchanted Diamond", List.of("Offer amount: 64x", "Filled: 64/64 100%!", "Price per unit: 1,480.5 coins"));
		assertFalse(sell.buy());
		assertEquals(100, sell.percent());
		assertEquals(1480.5, sell.unit(), 1e-9);
		assertEquals(0, MarketText.order("BUY Wheat", List.of("Price per unit: 2 coins")).percent(), "nothing filled yet");
		assertNull(MarketText.order("Enchanted Coal", List.of("Price per unit: 12.3 coins")));
	}

	@Test
	void tellsHowAnOrderStands() {
		MarketText.Order buy = new MarketText.Order(true, "Enchanted Coal", 12.3, 37);
		assertEquals(MarketText.OrderState.OUTBID, MarketText.state(buy, new double[] {14.0, 12.4}), "someone's buy order pays more");
		assertEquals(MarketText.OrderState.OPEN, MarketText.state(buy, new double[] {14.0, 12.3}));
		assertEquals(MarketText.OrderState.OPEN, MarketText.state(buy, null), "without prices nothing is claimed");
		MarketText.Order sell = new MarketText.Order(false, "Enchanted Coal", 14.0, 0);
		assertEquals(MarketText.OrderState.UNDERCUT, MarketText.state(sell, new double[] {13.9, 12.3}));
		assertEquals(MarketText.OrderState.OPEN, MarketText.state(sell, new double[] {14.0, 12.3}));
		assertEquals(MarketText.OrderState.FILLED, MarketText.state(new MarketText.Order(true, "x", 1, 100), new double[] {9, 9}));
	}

	@Test
	void findsTheChosenOneAndYesOrNo() {
		assertTrue(MarketText.selected(List.of("Category", "", "Currently Selected")));
		assertFalse(MarketText.selected(List.of("Click to select!")));
		assertEquals(1, MarketText.answer("Confirm"));
		assertEquals(1, MarketText.answer("Confirm Purchase"));
		assertEquals(-1, MarketText.answer("Cancel"));
		assertEquals(0, MarketText.answer("Confirmation needed?"));
		assertEquals(0, MarketText.answer("Enchanted Coal"));
	}

	@Test
	void colourCodesInTheTextDoNotHideAnything() {
		assertEquals(1_250_000, MarketText.price(List.of("§7Buy it now: §61,250,000 coins")).coins());
		assertEquals(37, MarketText.order("§a§lBUY §fEnchanted Coal", List.of("§7Filled: §a370§7/1,000 §a37%")).percent());
		assertTrue(MarketText.selected(List.of("§aCurrently Selected")));
		assertEquals(1, MarketText.answer("§aConfirm"));
	}

	/** The wording of the owner's own auction menus (4.12.2026). */
	@Test
	void readsTheRealAuctionBrowser() {
		MarketText.Price cake = MarketText.price(List.of("SPECIAL", "-----------------", "Seller: [MVP+] Someone", "Buy it now: 49,676,767,670 coins", "", "Ends in: 40h", "", "Click to inspect!"));
		assertEquals(MarketText.Kind.BIN, cake.kind());
		assertEquals(49_676_767_670d, cake.coins());
		assertTrue(MarketText.selected(List.of("Category", "", "Examples:", "◼ Tools", "", "Currently browsing!")));
		assertFalse(MarketText.selected(List.of("Category", "", "Click to view items!")));
		assertNull(MarketText.price(List.of("The price at which you want to sell", "this item.", "", "Extra fee: +5 coins (1%)")));
		assertTrue(MarketText.creatingAuction("Create BIN Auction"));
	}

	@Test
	void knowsTheMenusWhereYouPutAnItemUp() {
		assertTrue(MarketText.creatingAuction("Create Auction"));
		assertTrue(MarketText.creatingAuction("Create BIN Auction"));
		assertTrue(MarketText.creatingAuction("Auction Creation"));
		assertFalse(MarketText.creatingAuction("Auctions Browser"));
		assertFalse(MarketText.creatingAuction(null));
	}
}
