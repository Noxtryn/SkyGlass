package dev.skyglass.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.board.Island;
import dev.skyglass.nav.IslandGraph;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** 24.12.2026: what the maps know of an island beside its blocks - its ways, its NPCs, warps, areas and places. */
class MapDataTest {
	/** Every island that has paths of its own, the Glacite Tunnels at the end. */
	static final List<Island> ISLANDS = List.of(Island.HUB, Island.PARK, Island.GALATEA, Island.TORRHUS, Island.WINTER, Island.RIFT, Island.SAFARI, Island.END, Island.CRIMSON, Island.GOLD_MINE,
			Island.DUNGEON_HUB, Island.BAYOU, Island.LOTUS, Island.DEEP_CAVERNS, Island.DWARVEN, Island.HOLLOWS, Island.FARMING, Island.SPIDER);

	private static MapData map(int[][] nodes, int[][] edges, Object[]... named) {
		return MapData.of(new IslandGraph.Graph(nodes, edges, List.of(named), Map.of()));
	}

	private static Object[] named(int node, String name, String tag) {
		return new Object[] {node, name, tag, name.toLowerCase()};
	}

	@Test
	void everyIslandWithPathsHasAMap() {
		for (Island is : ISLANDS) {
			MapData d = MapData.of(is, false);
			assertTrue(d != null && d.ways.length > 100, is + " has ground");
			assertTrue(d.east - d.west > 20 && d.south - d.north > 20 && d.east - d.west < 1100 && d.south - d.north < 1100, is + " is as large as an island");
			for (MapData.Mark m : d.marks) {
				assertFalse(m.name().isBlank() || m.name().contains("_") || m.kind() == MapData.WARP && m.name().contains("/"), is + ": " + m);
				assertTrue(m.x() >= d.west && m.x() <= d.east && m.z() >= d.north && m.z() <= d.south, is + ": " + m + " is on it");
			}
		}
		assertTrue(MapData.of(Island.DWARVEN, true).marks.size() > 5, "the Glacite Tunnels, a part of the Dwarven Mines");
		for (Island is : new Island[] {Island.UNKNOWN, Island.CATACOMBS, Island.MINESHAFT, Island.KUUDRA}) assertNull(MapData.of(is, false), is + ": no map");
		for (Island is : new Island[] {Island.PRIVATE, Island.GARDEN}) {
			MapData d = MapData.of(is, false);
			assertTrue(d.marks.isEmpty() && d.places.isEmpty() && d.ways.length == 0, "only its blocks: nobody else knows what stands there");
			assertTrue(d.east - d.west >= 240 && d.south - d.north >= 240 && d.high > d.low + 40);
		}
	}

	@Test
	void aWayIsThereOnceAndALeapIsNoGround() {
		// 0 - 1 from both ends, 1 -> 2 only one way, 0 -> 3 over a hundred blocks: a launch pad
		MapData d = map(new int[][] {{0, 70, 0}, {10, 70, 0}, {20, 72, 0}, {100, 90, 0}}, new int[][] {{1, 3}, {0, 2}, {}, {}});
		assertEquals(3 * 6, d.ways.length, "0-1, 1-2, and where the leap ends a point");
		assertEquals(0.5, d.west);
		assertEquals(100.5, d.east);
	}

	@Test
	void theSameNpcTwiceIsOne() {
		int[][] nodes = {{0, 70, 0}, {3, 70, 0}, {60, 70, 0}, {61, 70, 4}}, edges = {{1}, {2}, {}, {}};
		MapData d = map(nodes, edges, named(0, "Banker", "npc"), named(1, "Banker", "npc"), named(2, "Banker", "npc"), named(3, "Liz", "npc"), named(3, "Something", "poi"));
		assertEquals(List.of("Banker", "Banker", "Liz"), d.marks.stream().map(MapData.Mark::name).toList(), "two of them stand together, the third far off");
	}

	@Test
	void anAreasNameLiesOnItsGround() {
		int[][] nodes = {{0, 70, 0}, {10, 70, 0}, {22, 70, 0}, {30, 70, 0}}, edges = {{1}, {2}, {3}, {}};
		MapData d = map(nodes, edges, named(0, "Farm", "area"), named(1, "Farm", "area"), named(2, "Farm", "area"), named(3, "Unincorporated", "area"));
		assertEquals(List.of(new MapData.Mark(MapData.AREA, "Farm", 10.5, 70, 0.5)), d.marks, "at the point nearest to the middle, and what lies between the areas has no name");
	}

	@Test
	void aWarpIsAPlace() {
		assertEquals("Castle", MapData.warp("/warp castle"));
		assertEquals("Hub", MapData.warp("/hub"));
		assertEquals("Park", MapData.warp("/Warp park"));
		assertEquals("Dungeon Hub", MapData.warp("/warp dungeon_hub"));
		assertEquals("Dark Auction", MapData.warp("/warp da"));
	}

	/** A right-click on a warp of the big map sends its command: for every one of them the one the paths name it by. */
	@Test
	void andBackToItsCommand() {
		int warps = 0;
		for (Island is : ISLANDS) for (Object[] o : IslandGraph.paths(is, false).named()) {
			if (!o[2].equals("warp")) continue;
			String said = ((String) o[1]).toLowerCase(java.util.Locale.ROOT).substring(1);
			warps++;
			assertEquals(said.startsWith("warp ") ? said : "warp " + said, MapData.command(new MapData.Mark(MapData.WARP, MapData.warp((String) o[1]), 0, 0, 0)), is.toString());
		}
		assertTrue(warps > 20, warps + " warps");
	}

	/** The smaller places: each name once, clean, and none that a warp, an area or an NPC says already. */
	@Test
	void everyPlaceIsThereOnce() {
		int all = 0;
		for (Island is : ISLANDS) {
			MapData d = MapData.of(is, false);
			all += d.places.size();
			java.util.Set<String> names = new java.util.HashSet<>();
			for (MapData.Mark m : d.places) {
				assertEquals(MapData.PLACE, m.kind());
				assertTrue(names.add(m.name().toLowerCase(java.util.Locale.ROOT)), is + ": twice " + m.name());
				assertFalse(m.name().isBlank() || m.name().contains("_") || m.name().startsWith("/") || Character.isLowerCase(m.name().charAt(0)), is + ": " + m.name());
				assertTrue(d.marks.stream().noneMatch(o -> o.kind() == MapData.AREA && o.name().equalsIgnoreCase(m.name())), is + ": an area as well: " + m.name());
			}
		}
		assertTrue(all > 200, all + " places");
		MapData d = map(new int[][] {{0, 70, 0}, {30, 70, 0}, {60, 70, 0}, {90, 70, 0}}, new int[][] {{1}, {2}, {3}, {}}, named(0, "/warp castle", "warp"), named(0, "Castle Warp", "poi"),
				named(1, "bank", "small_area"), named(2, "Bank", "small_area"), named(2, "Liz", "npc"), named(3, "Farm", "area"), named(3, "farm", "poi"), named(3, "Hühnerstall", "poi"));
		assertEquals(List.of("Bank", "Chicken Coop"), d.places.stream().map(MapData.Mark::name).toList());
	}
}
