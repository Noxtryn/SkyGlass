package dev.skyglass.nav;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.board.Island;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class FairySoulsTest {
	/** Each island with souls, its graph (the Dwarven Mines have a second one: the tunnels) and how many souls are on it. */
	private static final Map<String, Island> ISLANDS = Map.ofEntries(Map.entry("Hub", Island.HUB), Map.entry("Spider's Den", Island.SPIDER), Map.entry("Crimson Isle", Island.CRIMSON),
			Map.entry("The End", Island.END), Map.entry("The Park", Island.PARK), Map.entry("Galatea", Island.GALATEA), Map.entry("Farming Islands", Island.FARMING),
			Map.entry("Gold Mine", Island.GOLD_MINE), Map.entry("Deep Caverns", Island.DEEP_CAVERNS), Map.entry("Dwarven Mines", Island.DWARVEN),
			Map.entry("Jerry's Workshop", Island.WINTER), Map.entry("Dungeon Hub", Island.DUNGEON_HUB), Map.entry("Backwater Bayou", Island.BAYOU),
			Map.entry("Lotus Atoll", Island.LOTUS), Map.entry("Torrhus Canyon", Island.TORRHUS), Map.entry("Critter Safari", Island.SAFARI));

	/** The list of 12.12.2026: 81 in the Hub, and the new places in the rebuilt Gold Mine and Deep Caverns. */
	@Test
	void theListIsTheNewOne() {
		assertEquals(81, FairySouls.souls("Hub").size());
		assertEquals(15, FairySouls.souls("Gold Mine").size());
		assertEquals(22, FairySouls.souls("Deep Caverns").size());
		assertEquals(277, ISLANDS.keySet().stream().mapToInt(i -> FairySouls.souls(i).size()).sum());
		// seen live in the Hub, and missing in the list before
		for (BlockPos s : List.of(new BlockPos(54, 86, -136), new BlockPos(89, 91, -4), new BlockPos(185, 62, 149))) assertTrue(FairySouls.souls("Hub").contains(s), s.toString());
		assertTrue(!FairySouls.souls("Hub").contains(new BlockPos(98, 76, -29)), "nothing is there any more");
	}

	/** Every soul has a path point of its own beside it, and a way leads there from anywhere on the island's paths. */
	@Test
	void aWayLeadsToEverySoul() {
		ISLANDS.forEach((name, island) -> {
			IslandGraph.Graph g = IslandGraph.graph(island);
			assertNotNull(g, name);
			Set<Integer> nodes = new HashSet<>();
			int elsewhere = 0;
			IslandGraph.Ways ways = null;
			for (BlockPos s : FairySouls.souls(name)) {
				int n = IslandGraph.soulNode(g, s);
				if (n < 0) {
					elsewhere++;
					continue;
				}
				assertTrue(nodes.add(n), name + ": two souls at one path point " + s);
				Vec3 p = IslandGraph.pos(g, n);
				assertTrue(p.distanceTo(Vec3.atCenterOf(s)) < 10, name + " " + s);
				if (ways == null) ways = IslandGraph.waysFrom(g, p); // from the first soul on
				int[] way = ways.way(n);
				assertTrue(way.length > 0 && way[way.length - 1] == n && ways.blocks(n) < 5000, name + ": no way to " + s);
			}
			assertEquals(name.equals("Dwarven Mines") ? 3 : 0, elsewhere, name + ": souls without a path point"); // those are in the Glacite Tunnels
		});
	}

	/** The one nearest on foot, not as the crow flies; the one you are on the way to stays until another is clearly nearer. */
	@Test
	void theShortestWalk() {
		Map<String, Double> walk = Map.of("behind the wall", 90.0, "down the road", 40.0, "island in the sky", Double.MAX_VALUE);
		List<String> all = List.of("behind the wall", "down the road", "island in the sky");
		assertEquals("down the road", IslandGraph.nearest(all, walk::get, null));
		assertEquals("down the road", IslandGraph.nearest(all, walk::get, "behind the wall"));
		assertEquals("down the road", IslandGraph.nearest(all, walk::get, "island in the sky"), "no way leads to that one");
		Map<String, Double> close = Map.of("a", 100.0, "b", 80.0);
		assertEquals("a", IslandGraph.nearest(List.of("a", "b"), close::get, "a"), "not back and forth");
		assertEquals("b", IslandGraph.nearest(List.of("a", "b"), close::get, null));
		assertNull(IslandGraph.nearest(List.of("island in the sky"), walk::get, null));
	}

	/** The nearest soul of the Hub is another one on foot than as the crow flies, from many places. */
	@Test
	void walkingIsNotFlying() {
		IslandGraph.Graph g = IslandGraph.graph(Island.HUB);
		List<BlockPos> souls = FairySouls.souls("Hub");
		int other = 0;
		for (BlockPos from : souls) {
			Vec3 me = IslandGraph.pos(g, IslandGraph.soulNode(g, from));
			List<BlockPos> rest = souls.stream().filter(s -> !s.equals(from)).toList();
			IslandGraph.Ways ways = IslandGraph.waysFrom(g, me);
			BlockPos walk = IslandGraph.nearest(rest, s -> ways.blocks(IslandGraph.soulNode(g, s)), null);
			BlockPos fly = IslandGraph.nearest(rest, s -> Vec3.atCenterOf(s).distanceTo(me), null);
			if (!walk.equals(fly)) other++;
		}
		assertTrue(other >= 10, other + " of 81");
	}

	/** The box sits where the head is: the souls SkyGlass saw live had it in the block under the listed one. */
	@Test
	void theBoxIsAtTheHead() {
		Vec3 box = FairySouls.place(new BlockPos(54, 86, -136));
		assertEquals(new BlockPos(54, 85, -136), BlockPos.containing(box));
		assertTrue(box.y + 1 > 86, "the head's top is in it");
	}

	@Test
	void foundNearbyWithinTen() {
		List<BlockPos> souls = List.of(new BlockPos(0, 70, 0), new BlockPos(30, 70, 0));
		assertEquals(new BlockPos(0, 70, 0), FairySouls.nearest(souls, new Vec3(4, 70, 3), null));
		assertNull(FairySouls.nearest(souls, new Vec3(15, 70, 0), null));
		assertEquals(new BlockPos(30, 70, 0), FairySouls.nearest(souls, new Vec3(30, 55, 0), new Vec3(30, 65, 0)));
	}

	/** What was found with the list before, or seen live by an older version, one block lower, still counts. */
	@Test
	void oldFoundEntriesStillCount() {
		Set<Long> f = Set.of(new BlockPos(54, 85, -136).asLong());
		assertTrue(FairySouls.isFound(f, new BlockPos(54, 86, -136)));
		assertTrue(!FairySouls.isFound(f, new BlockPos(61, 80, -139)));
	}
}
