package dev.skyglass.look;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.mining.ShaftVisit;
import dev.skyglass.nav.Navigator;
import dev.skyglass.nav.Route;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 1.1.2027: whole visits to a mineshaft, step by step: where the way leads while corpses are opened and mobs die. */
class ShaftVisitTest {
	private static final Vec3 DOOR = new Vec3(-180, 10, -160);
	private final ShaftVisit visit = new ShaftVisit();

	@BeforeAll static void boot() {
		LookTest.boot();
	}

	@BeforeEach void game() throws Exception {
		Easel.of(200, 100); // stands in for the game
	}

	@AfterEach void clean() throws Exception {
		GlassConfig.get().shaftGem = "";
		visit.leave();
		LookTest.back();
	}

	/** Goes where the way leads and does what is there, until it leads to the entrance or the gems. The names of the stops. */
	private List<String> walk() throws Exception {
		List<String> stops = new ArrayList<>();
		for (int i = 0; i < 40; i++) {
			visit.look();
			Navigator.Target to = Navigator.target();
			if (Route.active()) return stops;
			assertNotNull(to, "a way after " + stops);
			if (to.name().equals("Entrance")) return stops;
			stops.add(to.name());
			visit.me = to.pos();
			visit.look();
			visit.finish(to);
		}
		throw new AssertionError("it never ends: " + stops);
	}

	@Test void moneyIsMobsCorpsesGemsAndOutInTheCold() throws Exception {
		visit.enter("ONYX_2", 2, DOOR, "LAPIS");
		visit.corpse(1, "LAPIS", -150, 10, -165);
		visit.corpse(2, "LAPIS", -130, 10, -190);
		for (int i = 0; i < 5; i++) visit.mob(10 + i, -165 + i, 10, -162);
		visit.mob(20, -110, 10, -155); // far from every corpse: it has to die too
		List<String> stops = walk();
		assertEquals(4, stops.size(), stops.toString());
		assertEquals("Mobs 1", stops.getFirst());
		assertEquals(2, stops.stream().filter("Lapis Corpse"::equals).count());
		assertTrue(Route.active(), "the gems start by themselves");
		assertEquals(56, Route.current().points().size());
		var first = Route.current().points().getFirst();
		for (var p : Route.current().points()) assertTrue(visit.far(first) <= visit.far(p) + 1e-9, "it starts at the nearest vein");
		assertNull(Navigator.target());
		visit.cold(89);
		visit.look();
		assertTrue(Route.active());
		visit.cold(90);
		visit.look();
		assertTrue(!Route.active());
		assertEquals("Entrance", Navigator.target().name());
		assertEquals(DOOR, Navigator.target().pos());
	}

	@Test void noMoneyIsCorpsesMobsOnTheWayAndOut() throws Exception {
		visit.enter("RUBY_2", 2, DOOR, "LAPIS");
		visit.corpse(1, "LAPIS", -150, 10, -160);
		visit.mob(10, -165, 10, -162);
		visit.mob(11, -110, 10, -195); // not on the way
		assertEquals(List.of("Mobs 1", "Lapis Corpse"), walk());
		assertTrue(!Route.active());
		assertEquals("Entrance", Navigator.target().name());
	}

	@Test void oneCorpseInAHardMineshaftIsNoMoney() throws Exception {
		visit.enter("JASP_1", 1, DOOR, "LAPIS");
		visit.corpse(1, "LAPIS", -150, 10, -160);
		assertEquals(List.of("Lapis Corpse"), walk());
		assertEquals("Entrance", Navigator.target().name());
	}

	@Test void yourMainGemstoneIsAlwaysMined() throws Exception {
		GlassConfig.get().shaftGem = "TOPA";
		visit.enter("TOPA_1", 1, DOOR, "LAPIS"); // one corpse, no Breaking Power 9: no money
		visit.corpse(1, "LAPIS", -150, 10, -160);
		visit.mob(10, -165, 10, -162);
		visit.mob(11, -110, 10, -195); // far away: it has to die too
		assertEquals(3, walk().size());
		assertTrue(Route.active());
		assertEquals(75, Route.current().points().size());
		visit.cold(90);
		visit.look();
		assertEquals("Entrance", Navigator.target().name());
	}

	@Test void yourMainGemstoneWithoutAnyCorpse() throws Exception {
		GlassConfig.get().shaftGem = "TOPA";
		visit.enter("TOPA_C", 0, DOOR);
		visit.mob(10, -165, 10, -162);
		assertEquals(List.of("Mobs 1"), walk());
		assertTrue(Route.active());
		visit.leave();
		visit.enter("RUBY_1", 0, DOOR); // another gemstone is as before
		walk();
		assertTrue(!Route.active());
	}

	@Test void aCorpseNobodySawIsLookedFor() throws Exception {
		visit.enter("PERI_C", 2, DOOR, "LAPIS");
		visit.look();
		assertEquals("Look for a corpse", Navigator.target().name());
		visit.corpse(1, "LAPIS", -161, 10, -154);
		visit.look();
		assertEquals("Lapis Corpse", Navigator.target().name());
	}

	@Test void mobsThatComeBackDoNotHoldYouUp() throws Exception {
		visit.enter("ONYX_1", 2, DOOR, "LAPIS");
		visit.corpse(1, "LAPIS", -150, 10, -160);
		visit.mob(10, -165, 10, -162);
		walk();
		assertTrue(Route.active());
		visit.mob(77, -164, 10, -162);
		visit.look();
		assertTrue(Route.active());
	}

	@Test void theFrostEndsAnyPart() throws Exception {
		visit.enter("ONYX_1", 2, DOOR, "LAPIS");
		visit.corpse(1, "LAPIS", -150, 10, -160);
		visit.look();
		assertEquals("Lapis Corpse", Navigator.target().name());
		visit.cold(92);
		visit.look();
		assertEquals("Entrance", Navigator.target().name());
	}
}
