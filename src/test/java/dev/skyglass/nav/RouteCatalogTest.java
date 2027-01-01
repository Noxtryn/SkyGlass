package dev.skyglass.nav;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.google.gson.Gson;
import dev.skyglass.ai.RouteText;
import dev.skyglass.ai.RouteText.Point;
import dev.skyglass.board.Island;
import java.util.List;
import org.junit.jupiter.api.Test;

class RouteCatalogTest {
	/** The zone ids of waypointermod.com (its "Zone" list, read 2026-12-04) - "multiple" is not an island. */
	private static final String[] ZONES = {"dungeon", "hub", "private_island", "dungeon_hub", "the_park", "the_farming_isles", "spiders_den", "the_end",
			"crimson_isle", "kuudra", "gold_mine", "deep_caverns", "dwarven_mines", "crystal_hollows", "backwater_bayou", "lotus_atoll", "garden", "rift",
			"winter", "dark_auction", "galatea", "torrhus_canyon", "safari", "mineshaft_unknown", "mineshaft_crystal", "mineshaft_topaz_1",
			"mineshaft_jasper", "mineshaft_littlefoots_den"};

	@Test void everyZoneOfTheCatalogIsAnIslandARouteCanStartOn() {
		for (String zone : ZONES) assertNotNull(RouteText.island(zone), zone);
		assertEquals(Island.MINESHAFT, RouteText.island("mineshaft_jasper"));
		assertEquals(Island.FARMING, RouteText.island("the_farming_isles"));
		assertNull(RouteText.island("multiple"));
	}

	@Test void anIslandsZoneIdLeadsBackToThatIsland() {
		for (Island island : Island.values()) {
			String zone = RouteCatalog.zone(island);
			if (!zone.isEmpty()) assertEquals(island, RouteText.island(zone), zone);
		}
		assertEquals("", RouteCatalog.zone(Island.MINESHAFT)); // many zones on the site: no single filter
		assertEquals("", RouteCatalog.zone(Island.UNKNOWN));
		assertEquals("", RouteCatalog.zone(null));
	}

	@Test void aRouteSavedBeforeOriginsExistedIsYourOwn() {
		var old = new Gson().fromJson("{\"id\":\"a\",\"name\":\"Old\",\"island\":\"Hub\",\"loop\":true,\"radius\":3.2,\"color\":-1,"
				+ "\"points\":[{\"x\":1,\"y\":70,\"z\":2,\"name\":\"1\",\"rgb\":-1}]}", RouteLibrary.Saved.class);
		assertEquals("", old.source());
		assertEquals("", old.author());
		assertEquals(0, old.version());
		assertFalse(RouteCatalog.outdated(old));
	}

	@Test void lengthAndSummaryOfACatalogRoute() {
		var points = List.of(new Point(0, 70, 0, "1", -1), new Point(30, 70, 0, "2", -1), new Point(30, 70, 40, "3", -1));
		var open = new RouteLibrary.Saved("a", "Fig", "galatea", false, 3.2, -1, points).withOrigin("abc", "M2AT", 2);
		var loop = new RouteLibrary.Saved("b", "Fig", "galatea", true, 3.2, -1, points);
		assertEquals(70, open.length());
		assertEquals(120, loop.length()); // back to the first point: 50 more
		assertEquals("abc", open.withPoints(points.subList(0, 2)).source());
		assertEquals("3 points  ·  70 blocks  ·  by M2AT, version 2", RouteCatalog.summary(List.of(open)));
		assertEquals("2 routes  ·  6 points  ·  190 blocks  ·  loops  ·  by M2AT, version 2", RouteCatalog.summary(List.of(open, loop)));
	}

	@Test void everyRouteHasItsShelf() {
		assertEquals(RouteCatalog.Shelf.SHAFTS, RouteCatalog.shelf("Jasper route", "mineshaft_jasper"));
		assertEquals(RouteCatalog.Shelf.SHAFTS, RouteCatalog.shelf("Routes for every Mineshaft", "multiple"));
		assertEquals(RouteCatalog.Shelf.MINING, RouteCatalog.shelf("Picko Mineshaft Spawning", "dwarven_mines"));
		assertEquals(RouteCatalog.Shelf.MINING, RouteCatalog.shelf("Automaton Spawns", "crystal_hollows_structure_lost_precursor_city"));
		assertEquals(RouteCatalog.Shelf.FORAGING, RouteCatalog.shelf("Helix", "torrhus_canyon"));
		assertEquals(RouteCatalog.Shelf.ISLANDS, RouteCatalog.shelf("Relics", "spiders_den"));
		assertEquals(RouteCatalog.Shelf.SHAFTS, RouteCatalog.shelf("Onyx 2 mineshaft", "Mineshaft"));
	}

	@Test void theMineshaftsComeWithTheMod() {
		var all = RouteCatalog.mineshafts();
		assertEquals(18, all.size());
		for (var l : all) {
			var routes = RouteCatalog.readOnce(l.id()).join();
			assertEquals(l.points(), routes.getFirst().points().size());
			assertEquals(l.id(), routes.getFirst().source()); // so the card says "Installed"
			assertEquals(Island.MINESHAFT, RouteText.island(routes.getFirst().island()));
			assertEquals(RouteBrain.Order.LOOP, RouteBrain.order(routes.getFirst().points(), routes.getFirst().loop(), routes.getFirst().mode()));
		}
	}

	@Test void whatCannotBeInstalledIsNotOffered() {
		assertFalse(RouteCatalog.fits(com.google.gson.JsonParser.parseString("{\"zoneId\":\"dungeon\",\"waypointCount\":50,\"groupCount\":2}").getAsJsonObject()));
		assertFalse(RouteCatalog.fits(com.google.gson.JsonParser.parseString("{\"zoneId\":\"hub\",\"waypointCount\":2067,\"groupCount\":1}").getAsJsonObject()));
		org.junit.jupiter.api.Assertions.assertTrue(RouteCatalog.fits(com.google.gson.JsonParser.parseString("{\"zoneId\":\"multiple\",\"waypointCount\":1338,\"groupCount\":18}").getAsJsonObject()));
	}
}
