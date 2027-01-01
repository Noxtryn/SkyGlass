package dev.skyglass.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** 1.1.2027: which gemstone is marked as the next one (cheat edition only). */
class GemAimTest {
	@Test void theNextOneIsTheSmallestTurnInReach() {
		var eye = new net.minecraft.world.phys.Vec3(0, 0, 0);
		var look = new net.minecraft.world.phys.Vec3(0, 0, 1);
		double ahead = GemAim.cost(eye, look, new net.minecraft.world.phys.Vec3(0.5, 0, 4), 4.5), aside = GemAim.cost(eye, look, new net.minecraft.world.phys.Vec3(2, 0, 1), 4.5);
		assertTrue(ahead >= 0 && ahead < aside);
		assertEquals(-1, GemAim.cost(eye, look, new net.minecraft.world.phys.Vec3(0, 0, 5), 4.5));
	}
}
