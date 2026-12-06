package dev.skyglass.nav;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.board.Island;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** 6.12.2026: the Spider's Den's relics and paths from the SkyHanni-REPO's island graph (MIT, data/spider_graph.json.gz). */
class RelicsTest {
	@Test
	void allTwentyEightRelicsInTheDen() {
		assertEquals(28, Relics.relics().size());
		for (Vec3 r : Relics.relics()) {
			// the Den lies west and north of the Hub: every relic in its corner of the map
			assertTrue(r.x < -100 && r.x > -400 && r.z < -150 && r.z > -360, r.toString());
		}
	}

	@Test
	void aClickNearARelicFindsIt() {
		Vec3 r = new Vec3(-353.5, 86.5, -214.5); // the REPO's relic at -354:86:-215, the middle of its block
		assertNotNull(Relics.nearest(new Vec3(-352.5, 87.5, -214.5), 3), "the head a block off its place");
		assertNull(Relics.nearest(new Vec3(-343.5, 86.5, -214.5), 3), "ten blocks away is another place");
		assertEquals(r, Relics.nearest(r, 3));
	}

	@Test
	void theDenHasItsPlacesForTheWay() {
		assertNotNull(IslandGraph.find(Island.SPIDER, "Arachne Summon"), "her altar");
		assertNotNull(IslandGraph.find(Island.SPIDER, "Broodmother Spawn"));
		assertTrue(IslandGraph.names(Island.SPIDER).contains("Arachne's Sanctuary"));
		assertEquals(0, IslandGraph.points(Island.DWARVEN, "relic").size(), "relics only in the Den");
	}
}
