package dev.skyglass.board;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class ShaftPityHudTest {
	@Test void progress() {
		var v = ShaftPityHud.describe(new double[]{1640, 2000}, 3600);
		assertEquals("82%", v.percent());
		assertEquals("360 left", v.remaining());
		assertEquals("≈ 6 min", v.eta());
		assertEquals("", ShaftPityHud.describe(new double[]{0, 2000}, Double.NaN).eta());
		assertEquals("Pity full", ShaftPityHud.describe(new double[]{2000, 2000}, 100).remaining());
		assertEquals("—", ShaftPityHud.describe(null, 0).percent());
	}
}
