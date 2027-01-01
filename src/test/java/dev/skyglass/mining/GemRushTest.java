package dev.skyglass.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** 1.1.2027: the chain of gemstones, its marks and what a visit says as you leave. */
class GemRushTest {
	@Test void marksComeOnceEachAndInOrder() {
		int last = 0;
		for (int n = 1; n <= 400; n++) {
			int m = GemRush.mark(n);
			if (m == 0) continue;
			assertEquals(last + 1, m, "at " + n);
			last = m;
		}
		assertEquals(10, last); // 10 25 50 100 150 ... 400
	}

	@Test void theClimbStartsAgainAfterEachMark() {
		for (int n : new int[] {10, 25, 50, 100, 150}) {
			assertEquals(0f, GemRush.toNext(n), 1e-6);
			assertTrue(GemRush.toNext(n - 1) > 0.85f, "" + n);
		}
		assertEquals(1f, GemRush.pitch(0), 1e-6);
		assertEquals(2f, GemRush.pitch(40), 1e-6); // never above an octave
	}

	@Test void aPauseEndsItAndAFarVeinStartsNew() {
		var c = new GemRush.Chain();
		for (int i = 0; i < 6; i++) c.mined(new BlockPos(i % 3, 0, 0), 1000 + i * 400);
		assertTrue(c.emptied());
		assertFalse(c.emptied(), "one vein, one word");
		c.mined(new BlockPos(40, 0, 0), 9000); // the walk was short enough
		assertEquals(7, c.n);
		assertEquals(1, c.vein);
		assertFalse(c.emptied());
		c.mined(new BlockPos(40, 1, 0), 9000 + GemRush.Chain.KEEP);
		assertEquals(1, c.n);
		assertEquals(7, c.best);
	}

	@Test void theSummaryLeavesOutWhatWasNot() {
		assertEquals("Jasper 2:41", ShaftRun.summary("Jasper", 161_000, 0, 0, 0, false));
		String s = ShaftRun.summary("Ruby", 60_000, 1, 214, 4_200_000, true);
		assertTrue(s.startsWith("Ruby 1:00 · 1 corpse · 214 gem blocks · +4.2M"), s);
		assertTrue(s.endsWith("best yet"), s);
	}
}
