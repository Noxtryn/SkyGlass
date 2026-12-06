package dev.skyglass.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 6.12.2026 (the owner): the mob ESP's colour is the colour a mob shows most - exactly that colour. */
class MobColorTest {
	private static int[] pixels(Object... countAndColour) {
		List<Integer> out = new ArrayList<>();
		for (int i = 0; i < countAndColour.length; i += 2) {
			int n = (Integer) countAndColour[i], argb = (Integer) countAndColour[i + 1];
			for (int k = 0; k < n; k++) out.add(argb);
		}
		return out.stream().mapToInt(Integer::intValue).toArray();
	}

	@Test
	void theOwnersExample() {
		// 80 % red (two reds), 10 % white, 8 % blue, 2 % grey: red wins - the average of its own pixels, nothing of the others
		int[] px = pixels(40, 0xFFCC2020, 40, 0xFFAA1010, 10, 0xFFF0F0F0, 8, 0xFF2040D0, 2, 0xFF808080);
		assertEquals(0xBB1818, MobColor.dominant(px));
	}

	@Test
	void seeThroughPixelsDoNotCount() {
		int[] px = pixels(900, 0x00FF0000, 30, 0xFF20C040, 10, 0xFFFFFFFF);
		assertEquals(0x20C040, MobColor.dominant(px), "the empty parts of a texture are see-through");
		assertEquals(-1, MobColor.dominant(pixels(5, 0x10FFFFFF)));
	}

	@Test
	void aRedOnBothSidesOfTheLineIsOneRed() {
		// 30 slightly pink-red + 30 slightly orange-red against 45 blue: the two reds sit in neighbouring groups, together they win
		int[] px = pixels(30, 0xFFE0103A, 30, 0xFFE03A10, 45, 0xFF1030E0);
		int c = MobColor.dominant(px);
		assertEquals(true, (c >> 16 & 0xFF) > 0xA0 && (c & 0xFF) < 0x60, String.format("a red, not the blue: %06X", c));
	}

	@Test
	void colourlessGroups() {
		assertEquals(12, MobColor.group(0x101010), "black");
		assertEquals(13, MobColor.group(0x707070), "grey");
		assertEquals(14, MobColor.group(0xF0F0F0), "white");
		assertEquals(0, MobColor.group(0xCC2020), "red");
		assertEquals(8, MobColor.group(0x2040D0), "blue");
	}
}
