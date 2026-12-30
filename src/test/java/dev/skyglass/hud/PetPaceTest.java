package dev.skyglass.hud;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PetPaceTest {
	@Test
	void theTimeToTheNextLevel() {
		PetPace p = new PetPace();
		for (int i = 0; i <= 10; i++) p.add("Griffin87", 0.40f + i * 0.01f, i * 30_000L);
		assertEquals(1500_000, p.left(300_000), 5000); // 10 % in five minutes, half is missing
		assertEquals("~25m", PetPace.words(p.left(300_000)));
		assertEquals(-1, p.left(300_000 + PetPace.PAUSE + 1)); // you stopped
		p.add("Griffin88", 0.01f, 310_000);
		assertEquals(-1, p.left(310_000));
	}

	@Test
	void nothingIsSaidTooEarly() {
		PetPace p = new PetPace();
		p.add("a", 0.1f, 0);
		p.add("a", 0.2f, 20_000);
		assertEquals(-1, p.left(20_000));
		assertEquals("", PetPace.words(-1));
		assertEquals("~3h", PetPace.words(3 * 3_600_000L));
	}
}
