package dev.skyglass.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.nav.Navigator;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** 24.12.2026: the alert when your slayer boss is there, and when the way to it shows. */
class SlayerWayTest {
	/** Before you were at the boss: the way shows from five blocks on. */
	@Test void toTheBoss() {
		assertTrue(SlayerWay.show(false, false, 30));
		assertTrue(SlayerWay.show(false, false, 5.5));
		assertTrue(SlayerWay.show(true, false, 5.5));
		assertFalse(SlayerWay.show(true, false, 5), "you are there");
		assertFalse(SlayerWay.show(false, false, 2));
	}

	/** In the fight it stays away - also when the boss jumps about - and comes back only when it is far from you. */
	@Test void inTheFight() {
		for (double d : new double[] {1, 6, 12, 19.9}) assertFalse(SlayerWay.show(false, true, d), d + " blocks");
		assertTrue(SlayerWay.show(false, true, 21));
		assertTrue(SlayerWay.show(true, true, 15), "on the way back it stays until you are near");
		assertFalse(SlayerWay.show(true, true, 9));
	}

	@Test void line() {
		assertEquals("Voidgloom Seraph IV  12m ↗", SlayerWay.line("Voidgloom Seraph IV", 12.4, "↗"));
		assertEquals("Voidgloom Seraph IV  4m ↑", SlayerWay.line("Voidgloom Seraph IV", 4, "↑"));
		assertEquals("Voidgloom Seraph IV", SlayerWay.line("Voidgloom Seraph IV", 3.4, "↑"), "next to you: only its name");
	}

	/** The arrow of the title and of the capsule at the top: seen from where you look. Yaw 0 looks south (+z), 90 west (-x). */
	@Test void arrow() {
		Vec3 me = new Vec3(10, 70, 10), south = new Vec3(10, 70, 30), west = new Vec3(-10, 70, 10), east = new Vec3(30, 70, 10);
		assertEquals("↑", Navigator.arrow(me, 0, south));
		assertEquals("→", Navigator.arrow(me, 0, west));
		assertEquals("←", Navigator.arrow(me, 0, east));
		assertEquals("↓", Navigator.arrow(me, 180, south));
		assertEquals("↑", Navigator.arrow(me, 90, west));
		assertEquals("↑", Navigator.arrow(me, 90 + 720, west), "however often you turned around");
		assertEquals("↗", Navigator.arrow(me, 0, new Vec3(-10, 90, 30)));
	}
}
