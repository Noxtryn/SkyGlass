package dev.skyglass.nav;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.mining.TunnelOres;
import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** 7.12.2026: the paths of the Glacite Tunnels and the places of their ores (SkyHanni-REPO, MIT, data/tunnels_graph.json.gz). */
class TunnelGraphTest {
	/** Where /warp base puts you. */
	private static final Vec3 WARP = new Vec3(0.5, 129, 200.5);

	@Test
	void everyOreIsReachedFromTheBaseCamp() {
		for (String ore : TunnelOres.names()) {
			List<IslandGraph.Walk> places = IslandGraph.tunnelWalks(ore.equals("titanium") ? "mithril" : ore, WARP);
			assertTrue(places.size() >= 2, ore);
			double before = 0;
			for (IslandGraph.Walk w : places) {
				assertTrue(w.blocks() >= before && w.blocks() < 600, ore + " " + w);
				assertTrue(w.to().z > 225 && w.to().distanceTo(WARP) > 45, ore + " lies in the tunnels, not in the camp: " + w); // in the west they begin at z 228
				assertTrue(w.blocks() >= w.to().distanceTo(WARP) - 1, "no way is shorter than the straight line: " + w);
				before = w.blocks();
			}
		}
		Map<String, Integer> gems = Map.of("jade", 6, "amber", 6, "topaz", 2, "peridot", 5);
		gems.forEach((gem, n) -> assertEquals(n, IslandGraph.tunnelWalks(gem, WARP).size(), gem));
		assertTrue(IslandGraph.tunnelWalks("opal", WARP).isEmpty());
	}

	@Test
	void theNearestComesFirst() {
		// beside the Jade at -47 124 306
		IslandGraph.Walk w = IslandGraph.tunnelWalks("jade", new Vec3(-45.5, 124, 309.5)).get(0);
		assertEquals(new Vec3(-46.5, 124, 306.5), w.to());
		assertTrue(w.blocks() < 12, w.toString());
	}

	@Test
	void theTunnelsAreNotTheMines() {
		assertTrue(IslandGraph.inTunnels(WARP));
		assertTrue(IslandGraph.inTunnels(new Vec3(92.5, 122, 398.5)), "the Peridot cave");
		assertTrue(IslandGraph.inTunnels(new Vec3(-55.5, 125, 331.5)), "Grandpa Wolf's cave");
		assertFalse(IslandGraph.inTunnels(new Vec3(129.5, 196, 194.5)), "the King");
		assertFalse(IslandGraph.inTunnels(new Vec3(4.5, 111, 182.5)), "the frogs under the village");
		assertFalse(IslandGraph.inTunnels(new Vec3(-48.5, 200, -121.5)), "/warp mines");
	}

	@Test
	void theLineGoesOnAlongTheRoute() {
		List<Vec3> way = List.of(new Vec3(0, 0, 0), new Vec3(10, 0, 0));
		List<Vec3> on = Navigator.onward(way, List.of(new Vec3(20, 0, 0), new Vec3(20, 0, 60), new Vec3(20, 0, 100), new Vec3(20, 0, 300)));
		assertEquals(5, on.size(), "as far as the line is drawn, not the whole route");
		assertEquals(10, on.get(1).x);
		assertEquals(100, on.get(4).z);
		assertSame(way, Navigator.onward(way, List.of()), "the goal itself: nothing after it");
		assertTrue(Navigator.onward(List.of(), on).isEmpty(), "no way to the point yet: no line from nowhere");
	}

	@Test
	void howFarOffAStretchYouAre() {
		Vec3 a = new Vec3(0, 0, 0), b = new Vec3(50, 0, 0);
		assertEquals(3, IslandGraph.off(new Vec3(25, 3, 0), a, b), 1e-9, "half way along a long stretch");
		assertEquals(5, IslandGraph.off(new Vec3(-3, 4, 0), a, b), 1e-9);
		assertEquals(2, IslandGraph.off(new Vec3(0, 0, 2), a, a), 1e-9);
	}
}
