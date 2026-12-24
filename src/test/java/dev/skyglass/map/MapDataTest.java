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

/** 24.12.2026: an island as the minimap needs it - its ways as ground, its NPCs, warps and areas. */
class MapDataTest {
	/** Every island that has paths of its own, the Glacite Tunnels at the end. */
	static final List<Island> ISLANDS = List.of(Island.HUB, Island.PARK, Island.GALATEA, Island.TORRHUS, Island.WINTER, Island.RIFT, Island.SAFARI, Island.END, Island.CRIMSON, Island.GOLD_MINE,
			Island.DUNGEON_HUB, Island.BAYOU, Island.LOTUS, Island.DEEP_CAVERNS, Island.DWARVEN, Island.HOLLOWS, Island.FARMING, Island.SPIDER);

	private static MapData map(int[][] nodes, int[][] edges, Object[]... named) {
		return MapData.of(new IslandGraph.Graph(nodes, edges, List.of(named), Map.of()), MapSoil.GRASS, null);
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
		assertNull(MapData.of(Island.PRIVATE, false), "no paths, no map");
		assertNull(MapData.of(Island.GARDEN, false));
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

	/** What the ground is like at the ends of the ways, in their order. */
	private static List<MapSoil> soils(MapData d) {
		List<MapSoil> out = new java.util.ArrayList<>();
		for (byte b : d.soils) out.add(MapSoil.values()[b]);
		return out;
	}

	@Test
	void theGroundIsThatOfTheNearestAreaOnFoot() {
		// 4 lies right beside 0 but one gets there only over 1 2 3; an area without ground of its own is like the island, a small one without any does not count
		int[][] nodes = {{0, 70, 0}, {20, 70, 0}, {20, 70, 20}, {0, 70, 20}, {0, 70, 5}}, edges = {{1}, {2}, {3}, {4}, {}};
		assertEquals(List.of(MapSoil.FOREST, MapSoil.FOREST, MapSoil.FOREST, MapSoil.SNOW, MapSoil.SNOW, MapSoil.SNOW, MapSoil.SNOW, MapSoil.SNOW),
				soils(map(nodes, edges, named(0, "Forest", "area"), named(3, "Mount Jerry", "area"), named(1, "Sewer", "small_area"))));
		assertEquals(List.of(MapSoil.FOREST, MapSoil.FOREST, MapSoil.FOREST, MapSoil.GRASS, MapSoil.GRASS, MapSoil.GRASS, MapSoil.GRASS, MapSoil.GRASS),
				soils(map(nodes, edges, named(0, "Forest", "area"), named(3, "Wizard Tower", "area"))));
		assertEquals(java.util.Collections.nCopies(8, MapSoil.GRASS), soils(map(nodes, edges)), "no areas at all");
	}

	@Test
	void aHouseIsNotTheWholeVillage() {
		// a street of eleven points every four blocks: the bank's name stands on the first one, the village's nowhere near
		int[][] nodes = new int[11][], edges = new int[11][];
		for (int i = 0; i < 11; i++) {
			nodes[i] = new int[] {4 * i, 70, 0};
			edges[i] = i < 10 ? new int[] {i + 1} : new int[0];
		}
		MapData d = map(nodes, edges, named(0, "Bank", "small_area"), named(10, "Village", "area"));
		assertEquals(2, d.houses.length, "0-1 and 1-2: what is farther than ten blocks away is no longer inside");
		assertEquals(0, map(nodes, edges, named(0, "Sewer", "small_area")).houses.length, "no house, no roof");
		MapData hub = MapData.of(Island.HUB, false);
		assertTrue(java.util.Arrays.stream(hub.houses).distinct().count() > 15, "the Hub has many");
	}

	@Test
	void aWarpIsAPlace() {
		assertEquals("Castle", MapData.warp("/warp castle"));
		assertEquals("Hub", MapData.warp("/hub"));
		assertEquals("Park", MapData.warp("/Warp park"));
		assertEquals("Dungeon Hub", MapData.warp("/warp dungeon_hub"));
		assertEquals("Dark Auction", MapData.warp("/warp da"));
	}
}
