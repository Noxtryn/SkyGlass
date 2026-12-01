package dev.skyglass.events;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 3.2, Diana: the Sphinx's riddles and which warp saves the way. */
class DianaFactsTest {
	@Test
	void sphinx() {
		assertEquals("Dark Auction", DianaFacts.sphinxAnswer("Where can you get Dark Purple Dye?"));
		assertEquals("7", DianaFacts.sphinxAnswer("How many floors are there in The Catacombs?"));
		assertEquals("Zombie", DianaFacts.sphinxAnswer("[Sphinx] Which is the first type of slayer Maddox offers?"));
		assertEquals("Prismite", DianaFacts.sphinxAnswer("Which of these is NOT a Gemstone?"));
		assertEquals("Slime", DianaFacts.sphinxAnswer("Which of these is NOT a pet?"));
		assertEquals("Hoppity", DianaFacts.sphinxAnswer("Who runs the Chocolate Factory?"));
		assertNull(DianaFacts.sphinxAnswer("I went to the Chocolate Factory today"), "a line without a question is no riddle");
		assertNull(DianaFacts.sphinxAnswer("What is the weather like?"));
		assertNull(DianaFacts.sphinxAnswer(null));
	}

	@Test
	void mobsAndChances() {
		assertEquals("Minos Champion", DianaFacts.plainMob("Exalted Minos Champion"));
		assertEquals("Minos Inquisitor", DianaFacts.plainMob("Minos Inquisitor"));
		assertEquals(5.0, DianaFacts.withMagicFind(2.5, 100), 1e-9);
		assertEquals(2.5, DianaFacts.withMagicFind(2.5, 0), 1e-9);
		assertEquals(100.0, DianaFacts.withMagicFind(60, 500), 1e-9);
		var lines = DianaFacts.chances(100, 25);
		assertEquals(1 + DianaFacts.SPAWNS.length + DianaFacts.BIG_DROPS.length, lines.size());
		assertTrue(lines.get(1).startsWith("Minos Inquisitor: 1.63% of your mobs"), lines.get(1));
		assertTrue(lines.stream().anyMatch(l -> l.startsWith("Chimera: 5.00% per Minos Inquisitor - one in 20")), lines.toString());
	}

	@Test
	void warps() {
		Vec3 castle = new Vec3(-240, 130, 50);
		assertEquals("castle", DianaFacts.nearestWarp(castle, name -> true).command());
		assertEquals("crypt", DianaFacts.nearestWarp(castle, name -> !name.equals("castle")).command());
		assertEquals("da", DianaFacts.nearestWarp(new Vec3(100, 75, 170), name -> true).command());
		assertEquals("wizard", DianaFacts.nearestWarp(new Vec3(45, 120, 94), name -> true).command());
		assertNull(DianaFacts.nearestWarp(castle, name -> false));
	}
}
