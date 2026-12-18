package dev.skyglass.board;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BoardTypographyTest {
	@Test void keepsAmountsAndUnitsWithoutDecorations() {
		assertEquals("SKYBLOCK", BoardTypography.clean("SKYBLOCK ♲"));
		assertEquals("Glacite Tunnels", BoardTypography.clean("⏣ Glacite Tunnels"));
		assertEquals("12:30pm", BoardTypography.clean("12:30pm ☀"));
		assertEquals("Alex", BoardTypography.clean("◆ Alex"));
		assertEquals("≈ 1,750 comm.", BoardTypography.clean("≈ 1,750 comm."));
		assertEquals("HotM VII → VIII", BoardTypography.clean("HotM VII → VIII"));
	}

	@Test void hintMovesBeforeAnyNumberIsShortened() {
		var fit = BoardTypography.fit(145, 55, 80, 52);
		assertTrue(fit.below());
		assertEquals(52, fit.value());
		assertEquals(55, fit.label());
		for (int width = 46; width < 220; width++) {
			for (int label = 0; label < 240; label += 7) {
				var plan = BoardTypography.fit(width, label, 60, 75);
				assertTrue(plan.label() + plan.value() + BoardTypography.GAP <= width);
				if (!plan.below()) assertTrue(plan.label() + plan.value() + 2 * BoardTypography.GAP
						+ Math.ceil(60 * BoardTypography.HINT) <= width);
			}
		}
	}

	@Test void longBoardsKeepCategoriesTogether() {
		assertEquals(130, BoardTypography.balance(new int[]{50, 50, 50, 50}, 180, 2, 5, 20, 5));
		assertEquals(180, BoardTypography.balance(new int[]{50, 50}, 180, 2, 5, 20, 5));
	}
}
