package dev.skyglass.nav;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The moving banner: which scene a material gets, and that a card's specks stay where they are from frame to frame. */
class RouteBannerTest {
	@Test void everyMaterialHasItsScene() {
		assertEquals(RouteBanner.Scene.GEM, RouteBanner.scene(RouteArt.of("Ruby under Amethyst Quadrant", "crystal_hollows")));
		assertEquals(RouteBanner.Scene.ORE, RouteBanner.scene(RouteArt.of("some coal route", "crystal_hollows")));
		assertEquals(RouteBanner.Scene.LEAVES, RouteBanner.scene(RouteArt.of("Simple Fig Route", "galatea")));
		assertEquals(RouteBanner.Scene.SNOW, RouteBanner.scene(RouteArt.of("Pickobolous Glacite working", "dwarven_mines")));
		assertEquals(RouteBanner.Scene.EMBERS, RouteBanner.scene(RouteArt.of("Barbarian Daily", "crimson_isle")));
		assertEquals(RouteBanner.Scene.WAVES, RouteBanner.scene(RouteArt.of("New route", "")));
	}

	@Test void aSpecksPlaceIsTheSameEveryFrameAndInsideTheField() {
		for (int seed : new int[] {0, 1, -7, "W5_6GIzPS7jYsb_AAHSckA".hashCode()}) {
			for (int i = 0; i < 14; i++) {
				float a = RouteBanner.rnd(seed, i, 1);
				assertEquals(a, RouteBanner.rnd(seed, i, 1));
				assertTrue(a >= 0f && a < 1f, "0 to 1: " + a);
			}
		}
		assertTrue(RouteBanner.rnd(1, 0, 1) != RouteBanner.rnd(2, 0, 1), "two cards do not look the same");
	}
}
