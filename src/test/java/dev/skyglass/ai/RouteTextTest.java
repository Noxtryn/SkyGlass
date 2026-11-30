package dev.skyglass.ai;

import dev.skyglass.board.Island;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** AI 15: the waypoints of a route block - the format route mods share, and plain lines. */
class RouteTextTest {
	@Test
	void coleweightJson() {
		List<RouteText.Point> p = RouteText.parse("""
				[{"x":513,"y":106,"z":524,"r":0,"g":1,"b":0,"options":{"name":"2"}},
				 {"x":500.7,"y":100,"z":-3.2,"r":1,"g":0.5,"b":0,"options":{"name":"1"}},
				 {"x":520,"y":110,"z":530,"options":{"name":3}}]
				""");
		assertEquals(3, p.size());
		assertEquals(new RouteText.Point(500, 100, -4, "1", 0xFF8000), p.get(0), "sorted by number, blocks floored");
		assertEquals(513, p.get(1).x());
		assertEquals(0x00FF00, p.get(1).rgb());
		assertEquals("3", p.get(2).name());
		assertEquals(-1, p.get(2).rgb(), "no colour: the accent");
		assertEquals("3 waypoints", RouteText.count(p));
	}

	@Test
	void namedWaypointsKeepTheirOrder() {
		List<RouteText.Point> p = RouteText.parse("[{\"x\":1,\"y\":70,\"z\":1,\"options\":{\"name\":\"Start\"}},{\"x\":2,\"y\":70,\"z\":2,\"options\":{\"name\":\"1\"}},{\"x\":3,\"y\":70,\"z\":3,\"name\":\"§aEnd\"}]");
		assertEquals(List.of("Start", "1", "End"), p.stream().map(RouteText.Point::name).toList());
		assertEquals(1, RouteText.parse("{\"waypoints\":[{\"x\":1,\"y\":2,\"z\":3}]}").size());
	}

	@Test
	void plainLines() {
		List<RouteText.Point> p = RouteText.parse("513 106 524 Ruby vein\n-20, 70, -3\nx: 12, y: 70, z: -3 - Soul\nnot a waypoint\n");
		assertEquals(3, p.size());
		assertEquals(new RouteText.Point(513, 106, 524, "Ruby vein", -1), p.get(0));
		assertEquals(new RouteText.Point(-20, 70, -3, "", -1), p.get(1));
		assertEquals("Soul", p.get(2).name());
	}

	@Test
	void whatIsNoRoute() {
		assertTrue(RouteText.parse("").isEmpty());
		assertTrue(RouteText.parse(null).isEmpty());
		assertTrue(RouteText.parse("[{\"x\":1,\"y\":2").isEmpty(), "cut off");
		assertTrue(RouteText.parse("[1,2,3]").isEmpty());
		assertTrue(RouteText.parse("[{\"x\":1,\"y\":9999,\"z\":3},{\"x\":\"a\",\"y\":2,\"z\":3},{\"y\":2,\"z\":3}]").isEmpty(), "outside the world, no numbers");
		StringBuilder many = new StringBuilder("[");
		for (int i = 0; i < 700; i++) many.append(i == 0 ? "" : ",").append("{\"x\":").append(i).append(",\"y\":70,\"z\":0}");
		assertEquals(RouteText.MAX_POINTS, RouteText.parse(many + "]").size());
	}

	@Test
	void islands() {
		assertEquals(Island.HOLLOWS, RouteText.island("crystal_hollows"));
		assertEquals(Island.HOLLOWS, RouteText.island("Crystal Hollows"));
		assertEquals(Island.DWARVEN, RouteText.island("island=dwarven_mines"));
		assertEquals(Island.DWARVEN, RouteText.island("glacite_tunnels"));
		assertEquals(Island.HUB, RouteText.island("hub"));
		assertEquals(Island.END, RouteText.island("the_end"));
		assertEquals(Island.END, RouteText.island("end"));
		assertEquals(Island.SPIDER, RouteText.island("spiders_den"));
		assertEquals(Island.RIFT, RouteText.island("rift"));
		assertEquals(Island.PARK, RouteText.island("park"));
		assertEquals(Island.CRIMSON, RouteText.island("crimson_isle"));
		assertNull(RouteText.island(""));
		assertNull(RouteText.island(null));
		assertNull(RouteText.island("somewhere"));
	}
}
