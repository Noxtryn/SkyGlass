package dev.skyglass.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ShaftExitTest {
	@Test
	void exitHologram() {
		assertEquals(2, MineshaftEsp.exitRank("Exit the Glacite Mineshaft"));
		assertEquals(2, MineshaftEsp.exitRank("Entrance"));
		assertEquals(1, MineshaftEsp.exitRank("Click to exit!"));
		assertEquals(0, MineshaftEsp.exitRank("Lapis Corpse"));
		assertEquals(0, MineshaftEsp.exitRank(null));
	}
}
