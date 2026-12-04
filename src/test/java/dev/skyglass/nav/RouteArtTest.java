package dev.skyglass.nav;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The banner of a route card: the material in the title, else the island. Titles are the catalog's real ones (2026-12-04). */
class RouteArtTest {
	@Test void theFirstMaterialInTheTitleWins() {
		assertEquals("Ruby", RouteArt.of("Ruby under Amethyst Quadrant", "crystal_hollows").label());
		assertEquals("Gemstones", RouteArt.of("Ch Gemstones in Glacite Tunnels", "dwarven_mines").label());
		assertEquals("Coal", RouteArt.of("some coal route", "crystal_hollows").label());
		assertEquals("Fig", RouteArt.of("Simple Fig Route", "galatea").label());
		assertEquals("Relics", RouteArt.of("Spider's Den Relics", "spiders_den").label());
		assertEquals("Bee Hives", RouteArt.of("All Bee Hives", "torrhus_canyon").label());
		assertEquals("Lapis", RouteArt.of("LAPIS", "dwarven_mines").label());
	}

	@Test void onlyWholeWordsCount() {
		assertEquals("Hub", RouteArt.of("My config spots", "hub").label()); // "config" is no fig route
		assertEquals("Crystal Hollows", RouteArt.of("2k route optimized", "crystal_hollows").label());
		assertEquals("Mineshaft", RouteArt.of("Shaft spawning", "mineshaft_jasper").label());
	}

	@Test void aRouteWithoutMaterialOrIslandStillHasABanner() {
		assertEquals("Route", RouteArt.of("New route", "").label());
		assertEquals("Route", RouteArt.of(null, null).label());
		assertEquals(RouteArt.of("Simple Fig Route", "galatea"), RouteArt.of("Simple Fig Route", "galatea")); // kept, not built twice
	}
}
