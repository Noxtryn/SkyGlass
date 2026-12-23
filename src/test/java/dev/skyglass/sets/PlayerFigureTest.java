package dev.skyglass.sets;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** 22.12.2026: the wardrobe's figures stay inside their tiles, whatever shape the tile has. */
class PlayerFigureTest {
	@Test
	void theFigureStaysInsideItsTile() {
		for (int w = 16; w <= 80; w++) for (int h = 40; h <= 200; h++) {
			int s = PlayerFigure.scale(w, h);
			assertTrue(s * 0.9f <= w, w + "x" + h + " too wide: " + s);
			assertTrue(s * PlayerFigure.TALL <= h, w + "x" + h + " too tall: " + s);
		}
		int s = PlayerFigure.scale(39, 99); // the tile of the owner's picture: it was 50
		assertTrue(s >= 36 && s <= 42, "scale " + s);
	}
}
