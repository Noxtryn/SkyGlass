package dev.skyglass.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class MoodTest {
	/** Gemstones are told apart by their colour: light never leans more than a tenth. */
	@Test
	void lightOnlyLeans() {
		for (Island i : Island.values()) for (int s = 0; s <= 16; s += 8) assertTrue((Mood.light(i) >> s & 255) >= 230, i.name());
		var full = Mood.tint(new Vector3f(1, 1, 1), 0xEDF6FF, 1f, new Vector3f());
		assertEquals(0xED / 255f, full.x(), 1e-5);
		assertEquals(1f, full.z(), 1e-5);
		assertEquals(1f, Mood.tint(new Vector3f(1, 1, 1), 0xEDF6FF, 0f, new Vector3f()).x(), 1e-5);
	}

	/** Rock has its own air, the open islands keep the sky's. */
	@Test
	void onlyUnderTheGround() {
		assertTrue(Mood.air(Island.MINESHAFT) >= 0 && Mood.air(Island.CATACOMBS) >= 0);
		for (Island i : new Island[] {Island.HUB, Island.GALATEA, Island.END, Island.CRIMSON, Island.UNKNOWN}) assertEquals(-1, Mood.air(i));
	}

	@Test
	void waterKeepsTheGamesColourWhenOff() {
		var c = GlassConfig.get();
		int was = c.mood;
		try {
			c.mood = 0;
			assertEquals(0x3F76E4, Mood.water(0x3F76E4));
			c.mood = 2;
			assertEquals(Mood.WATER, Mood.water(Mood.WATER));
			int w = Mood.water(0x617B64);
			assertTrue((w & 255) > 180 && (w >> 16 & 255) < 90, Integer.toHexString(w));
		} finally {
			c.mood = was;
		}
	}
}
