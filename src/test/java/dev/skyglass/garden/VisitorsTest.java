package dev.skyglass.garden;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Phase 7 (5.2): the queue from the tab list ("Next Visitor: Queue Full!" in the owner's logs) and the shopping list added up. */
class VisitorsTest {
	@Test void theQueue() {
		assertTrue(Visitors.full("Queue Full!"));
		assertFalse(Visitors.full("2m 13s"));
		assertFalse(Visitors.full(null));
	}

	@Test void theShoppingListAddsUp() {
		List<Object[]> jerry = List.of(new Object[] {"Wheat", 2400L}, new Object[] {"Enchanted Hay Bale", 2L});
		List<Object[]> tom = List.<Object[]>of(new Object[] {"Wheat", 600L});
		List<Object[]> all = Visitors.sum(List.of(jerry, tom));
		assertEquals(2, all.size());
		assertArrayEquals(new Object[] {"Wheat", 3000L}, all.get(0));
		assertArrayEquals(new Object[] {"Enchanted Hay Bale", 2L}, all.get(1));
	}
}
