package dev.skyglass.sets;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

	/** 26.12.2026: Minecraft's own box in the inventory is 49 by 70 with 30 pixels per block; our figures in the cards follow the same measure. */
	@Test
	void theInventoryHasTheSameMeasureAsTheCards() {
		assertEquals(30, PlayerFigure.scale(49, 70));
	}

	/** The inventory's figure goes the same way as the ones in the cards, with the game's own call only as the way back. */
	@Test
	void theInventoryDrawsItsFigureLikeTheCards() throws Exception {
		try (var in = PlayerFigure.class.getResourceAsStream("/dev/skyglass/mixin/InventoryScreenMixin.class")) {
			String code = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.ISO_8859_1);
			assertTrue(code.contains("dev/skyglass/sets/PlayerFigure") && code.contains("inventory"), "the inventory's figure goes through the game's own call again");
		}
	}

	/** 25.12.2026: ScaleMe 4 shrinks every figure that goes through the inventory's own method to "Your Size" (0.44); in a card the card says how big it is. */
	@Test
	void noOtherModDecidesHowBigItIs() throws Exception {
		try (var in = PlayerFigure.class.getResourceAsStream("PlayerFigure.class")) {
			String code = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.ISO_8859_1);
			assertFalse(code.contains("extractEntityInInventory"), "the figure goes through the inventory's own method again");
			assertTrue(code.contains("trueScale"), "a scale that a mod wrote into the state still counts");
		}
	}
}
