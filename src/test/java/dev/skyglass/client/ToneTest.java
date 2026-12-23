package dev.skyglass.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.gui.Tone;
import org.junit.jupiter.api.Test;

/** The light mode's words can be read: whatever colour they have in the dark mode. */
class ToneTest {
	@Test
	void wordsCanBeReadOnMilkGlass() {
		for (int r = 0; r < 256; r += 15) for (int g = 0; g < 256; g += 15) for (int b = 0; b < 256; b += 15) {
			int dark = r << 16 | g << 8 | b;
			double l = (0.299 * r + 0.587 * g + 0.114 * b) / 255;
			double c = Tone.contrast(Tone.words(0xFF000000 | dark) & 0xFFFFFF, 0xE9EDF3);
			if (l > 0.5) assertTrue(c >= 4.5, Integer.toHexString(dark) + " has " + c);
			else if (l > 0.35) assertTrue(c >= 3, Integer.toHexString(dark) + " has " + c);
		}
	}

	@Test
	void whatIsMarkedStays() {
		assertEquals(Tone.WHITE, Tone.words(Tone.WHITE));
		assertEquals(Tone.WHITE, Tone.shape(Tone.WHITE));
		assertEquals(Tone.INK, Tone.words(Tone.INK));
		assertEquals(Tone.INK, Tone.shape(Tone.INK));
	}
}
