package dev.skyglass.gui;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class StatsLowTest {
	@Test
	void theSlowestHundredth() {
		float[] ms = new float[200], room = new float[200];
		java.util.Arrays.fill(ms, 8f);
		assertEquals(125, StatsHud.low(ms, 200, room));
		ms[3] = ms[90] = 40f; // two hitches
		assertEquals(25, StatsHud.low(ms, 200, room));
		assertEquals(-1, StatsHud.low(ms, 50, room));
	}
}
