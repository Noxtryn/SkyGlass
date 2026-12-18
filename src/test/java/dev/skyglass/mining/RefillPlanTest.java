package dev.skyglass.mining;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class RefillPlanTest {
	private final RefillPlan plan = new RefillPlan();

	@Test void requiresUseAndDecrease() {
		plan.observe(100, 8);
		assertEquals(0, plan.request(3000, 8, 100L));
		plan.watch(3000, 8);
		plan.observe(3100, 8);
		assertEquals(0, plan.request(5000, 8, 100L));
		plan.observe(6000, 7);
		assertEquals(0, plan.request(8000, 7, 100L));
	}

	@Test void lastRopeAndUnknownStock() {
		plan.watch(100, 1);
		plan.observe(200, 0);
		assertEquals(0, plan.request(949, 0, null));
		assertEquals(64, plan.request(1700, 0, null));
		assertEquals(0, plan.request(30000, 0, null));
	}

	@Test void partialSackThenRestock() {
		plan.watch(100, 60);
		plan.observe(200, 59);
		assertEquals(0, plan.request(1700, 59, 0L));
		assertEquals(3, plan.request(1900, 59, 3L));
		plan.observe(2000, 62);
		assertEquals(0, plan.request(6000, 62, 3L));
		assertEquals(0, plan.request(6200, 62, 0L));
		assertEquals(2, plan.request(6400, 62, 11L));
	}

	@Test void manualFillCancels() {
		plan.watch(100, 64);
		plan.observe(200, 63);
		plan.observe(300, 64);
		assertEquals(0, plan.request(2000, 64, 10L));
	}
}
