package dev.skyglass.nav;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.board.Island;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** 15.12.2026: the NPC list from the SkyHanni-REPO's island graphs (MIT). */
class NpcsTest {
	@Test
	void theIslandsHaveTheirNpcs() {
		List<Npcs.Npc> all = Npcs.all();
		assertTrue(all.size() > 500, all.size() + " NPCs");
		Set<Island> islands = new HashSet<>();
		for (Npcs.Npc n : all) islands.add(n.island());
		for (Island is : List.of(Island.HUB, Island.FARMING, Island.PARK, Island.GALATEA, Island.TORRHUS, Island.SPIDER, Island.DEEP_CAVERNS, Island.DWARVEN,
				Island.HOLLOWS, Island.WINTER, Island.RIFT, Island.SAFARI, Island.END, Island.CRIMSON, Island.GOLD_MINE, Island.DUNGEON_HUB, Island.BAYOU, Island.LOTUS)) assertTrue(islands.contains(is), is.display);
	}

	@Test
	void anNpcHasItsPlace() {
		Npcs.Npc n = all("Lonely Philosopher");
		assertEquals(Island.HUB, n.island());
		assertEquals("-250 131 41", n.x() + " " + n.y() + " " + n.z());
	}

	@Test
	void everyIslandButTheSafariHasAWarp() {
		for (Npcs.Npc n : Npcs.all()) if (n.island() != Island.SAFARI) assertNotNull(Npcs.warp(n), n.place());
	}

	private static Npcs.Npc all(String name) {
		return Npcs.all().stream().filter(n -> n.name().equals(name)).findFirst().orElseThrow();
	}
}
