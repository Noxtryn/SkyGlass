package dev.skyglass.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class ShaftPlanTest {
	@Test void onlyBreakingPowerNineWithTwoCorpsesIsMoney() {
		for (String c : List.of("AQUA_1", "AQUA_2", "CITR_1", "CITR_2", "JASP_1", "ONYX_1", "ONYX_2", "PERI_1", "PERI_2", "PERI_C", "JASP_C")) {
			assertTrue(ShaftPlan.money(c, 2), c);
			assertTrue(ShaftPlan.money(c, 4), c);
			assertFalse(ShaftPlan.money(c, 1), c);
			assertFalse(ShaftPlan.money(c, -1), c);
			assertFalse(ShaftRoutes.route(c).isEmpty(), c + " needs a route");
		}
		for (String c : List.of("RUBY_2", "RUBY_C", "JADE_1", "AMBE_1", "AMET_C", "TOPA_1", "SAPP_1", "OPAL_1", "TITA_1", "TUNG_1", "UMBE_1", "FAIR_1", "LITT_L", ""))
			assertFalse(ShaftPlan.money(c, 4), c);
	}

	@Test void corpsesYouCanOpen() {
		List<String> tab = List.of(" Lapis: NOT LOOTED", " Lapis: NOT LOOTED", " Umber: NOT LOOTED", " Umber: NOT LOOTED", " Tungsten: LOOTED");
		assertEquals(2, ShaftPlan.openable(tab, k -> 0));
		assertEquals(3, ShaftPlan.openable(tab, k -> k.equals("UMBER_KEY") ? 1 : 0));
		assertEquals(4, ShaftPlan.openable(tab, k -> 9));
		assertEquals(4, ShaftPlan.openable(tab, k -> -1)); // the sacks were not seen yet: they count
		assertEquals(0, ShaftPlan.openable(List.of("Lapis: LOOTED"), k -> 9));
		assertEquals(-1, ShaftPlan.openable(List.of("Frozen Corpses:"), k -> 9));
		assertEquals("2 CORPSES TO OPEN", ShaftPlan.corpses(2));
		assertEquals("1 CORPSE TO OPEN", ShaftPlan.corpses(1));
	}

	@Test void theRouteIsOnlyTurned() {
		for (String layout : ShaftRoutes.layouts()) {
			List<Vec3> route = ShaftRoutes.route(layout);
			assertTrue(route.size() >= 30, layout);
			Vec3 me = route.get(route.size() / 3).add(0.4, 1, 0.4);
			List<Vec3> mine = ShaftPlan.from(route, me);
			assertEquals(route.size(), mine.size());
			assertEquals(new HashSet<>(route), new HashSet<>(mine));
			int at = route.indexOf(mine.getFirst());
			for (Vec3 v : route) assertTrue(mine.getFirst().distanceTo(me) <= v.distanceTo(me) + 1e-9);
			for (int i = 0; i < mine.size(); i++) assertEquals(route.get((at + i) % route.size()), mine.get(i));
		}
	}

	@Test void everyMineshaftHasItsPlaces() {
		for (String c : List.of("AMBE_1", "AMET_1", "AQUA_1", "AQUA_2", "CITR_1", "CITR_2", "JADE_1", "JASP_1", "ONYX_1", "ONYX_2", "OPAL_1", "PERI_1", "PERI_2", "RUBY_1", "RUBY_2",
				"SAPP_1", "TOPA_1", "ONYX_C", "RUBY_C", "TITA_1", "TUNG_1", "UMBE_1", "FAIR_1", "LITT_L")) {
			assertFalse(ShaftRoutes.corpses(c).isEmpty(), c);
			for (Vec3 v : ShaftRoutes.corpses(c)) assertTrue(v.x <= -95 && v.x >= -205 && v.z <= -145 && v.z >= -205, c + " " + v);
		}
		assertEquals(18, ShaftRoutes.layouts().size());
		assertEquals(ShaftRoutes.route("ONYX_C"), ShaftRoutes.route("RUBY_C"));
		assertEquals("Onyx 2 mineshaft", ShaftRoutes.saved("ONYX_2").name());
	}

	@Test void mobsThatStandTogetherAreOneStop() {
		List<Vec3> mobs = List.of(v(0, 0), v(5, 0), v(10, 0), v(40, 0), v(42, 3), new Vec3(5, 20, 0));
		List<List<Integer>> g = ShaftPlan.groups(mobs);
		assertEquals(List.of(3, 2, 1), g.stream().map(List::size).toList());
		assertEquals(v(5, 0), ShaftPlan.middle(List.of(v(0, 0), v(5, 0), v(10, 0))));
	}

	@Test void mobsLieOnTheWayOrAreLeftOut() {
		List<Vec3> corpses = List.of(v(60, 0), v(20, 0)), mobs = List.of(v(40, 3), v(30, 50));
		assertEquals(List.of(1, 2, 0), ShaftPlan.order(v(0, 0), corpses, mobs, v(80, 0), false).stream().filter(i -> i != 3).toList());
		assertFalse(ShaftPlan.order(v(0, 0), corpses, mobs, v(80, 0), false).contains(3));
		assertEquals(4, ShaftPlan.order(v(0, 0), corpses, mobs, v(80, 0), true).size());
		assertEquals(List.of(), new ArrayList<>(ShaftPlan.order(v(0, 0), List.of(), List.of(), null, true)));
	}

	private static Vec3 v(double x, double z) {
		return new Vec3(x, 0, z);
	}

	@Test void yourMainGemstone() {
		for (String c : new String[] {"TOPA_1", "TOPA_2", "TOPA_C"}) assertTrue(ShaftPlan.main(c, "TOPA"), c);
		assertTrue(ShaftPlan.main("SAPH_1", "SAPP"));
		assertFalse(ShaftPlan.main("RUBY_1", "TOPA"));
		assertFalse(ShaftPlan.main("TOPA_1", ""));
		assertFalse(ShaftPlan.main("TOPA_1", null));
		assertFalse(ShaftPlan.main("", "TOPA"));
		for (String g : ShaftPlan.GEMS) if (!g.equals("UMBE") && !g.equals("TUNG")) for (String v : new String[] {"_1", "_C"}) assertTrue(!ShaftRoutes.route(g + v).isEmpty(), g + v); // each has gems to lead to
	}

	@Test void yourOwnRoutes(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) throws Exception {
		var file = dir.resolve("shaft_routes.json");
		var built = java.util.Map.of("TOPA_1", java.util.List.of(new net.minecraft.world.phys.Vec3(1, 2, 3)));
		assertTrue(ShaftRoutes.own(built, file) == built);
		java.nio.file.Files.writeString(file, "{\"routes\":{\"UMBE_1\":[[-185,12,-186],[-192,9,-172]],\"TUNG_1\":[]}}");
		var all = ShaftRoutes.own(built, file);
		assertTrue(all.get("UMBE_1").size() == 2 && all.containsKey("TOPA_1") && !all.containsKey("TUNG_1"));
		java.nio.file.Files.writeString(file, "not json");
		assertTrue(ShaftRoutes.own(built, file) == built);
	}
}
