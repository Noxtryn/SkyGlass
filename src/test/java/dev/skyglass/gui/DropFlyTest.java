package dev.skyglass.gui;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import dev.skyglass.hud.HudLayout;
import org.junit.jupiter.api.Test;

/** 23.12.2026: a won item flies into the very slot it lies in. */
class DropFlyTest {
	private static final HudLayout.Box PANEL = new HudLayout.Box(389, 416, 182, 62);

	@Test
	void theMiddleOfEachSlot() {
		// the game draws a hotbar item at width / 2 - 88 + 20 per slot, 19 above the lower edge, 16 pixels wide
		assertArrayEquals(new float[] {400, 529}, DropFly.slotAt(0, 960, 540, null));
		assertArrayEquals(new float[] {560, 529}, DropFly.slotAt(8, 960, 540, PANEL));
		assertArrayEquals(new float[] {400, 427}, DropFly.slotAt(9, 960, 540, PANEL));
		assertArrayEquals(new float[] {560, 467}, DropFly.slotAt(35, 960, 540, PANEL));
		// the panel moved and made bigger
		assertArrayEquals(new float[] {22, 22}, DropFly.slotAt(9, 960, 540, new HudLayout.Box(0, 0, 364, 124)));
	}

	@Test
	void unknownIsTheMiddle() {
		assertNull(DropFly.slotAt(-1, 960, 540, PANEL));
		assertNull(DropFly.slotAt(12, 960, 540, null), "the panel is not shown");
		assertNull(DropFly.slotAt(40, 960, 540, PANEL));
	}
}
