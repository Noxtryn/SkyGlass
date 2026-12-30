package dev.skyglass.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.board.Island;
import dev.skyglass.map.MapData.Mark;
import dev.skyglass.nav.IslandGraph;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** 24.12.2026: what stands on the minimap and which of it has its name - at most four, none over another, whichever way the map lies. */
class MapMarksTest {
	private static final double ROOM = 52;

	/** The letters of a theme: how wide one is, half as high as they are, and how far from its dot an NPC's name is written. */
	private record Letters(double wide, double tall, double off) {
		double width(String s) {
			return s.length() * wide;
		}
	}

	private static final Letters GLASSY = new Letters(3.4, 2.5, 6), CLASSIC = new Letters(5.8, 4, 8);

	/** Where a name's middle is written when the map is turned by {@code a}: an NPC's above or below its dot, always away from you. */
	private static double[] spot(Mark m, Letters l, double x, double z, double scale, double a) {
		double bx = m.x() - x, bz = m.z() - z, at = Math.hypot(bx, bz) * scale, half = l.width(m.name()) / 2, in = at == 0 ? 0 : MapMarks.held(m, at, half, l.tall(), ROOM) / at * scale;
		double px = (bx * Math.cos(a) - bz * Math.sin(a)) * in, py = (bx * Math.sin(a) + bz * Math.cos(a)) * in;
		return new double[] {px, MapMarks.beside((float) px, (float) py, (float) half, (float) l.tall(), m.kind() == MapData.AREA ? 0 : (float) l.off(), py > 0 ? 1 : -1)};
	}

	/** In both themes, on a map that turns and on one with north up. */
	@Test
	void noNameTouchesAnotherWhicheverWayTheMapLies() {
		for (Letters l : List.of(GLASSY, CLASSIC)) for (boolean turns : new boolean[] {true, false}) {
			Random r = new Random(24);
			int most = 0, all = 0, spots = 0;
			for (Island is : MapDataTest.ISLANDS) {
				IslandGraph.Graph g = IslandGraph.paths(is, false);
				MapData d = MapData.of(is, false);
				for (int k = 0; k < 40; k++) {
					int[] n = g.nodes()[r.nextInt(g.nodes().length)];
					double x = n[0] + 0.5, z = n[2] + 0.5;
					for (double span : new double[] {55, 110, 220}) {
						double scale = 110 / span;
						List<Mark> from = span == 220 ? MapMarks.areas(d, x, z, 110) : MapMarks.around(d, x, n[1], z, span / 2.0, true, true).stream().map(MapMarks.Dot::mark).toList();
						List<Mark> names = MapMarks.names(from, List.of(), x, z, scale, ROOM, turns, l.tall(), l.off(), l::width);
						spots++;
						all += names.size();
						most = Math.max(most, names.size());
						assertTrue(names.size() <= MapMarks.NAMES);
						for (double a = 0; a < (turns ? Math.PI * 2 : 0.01); a += 0.05) for (int i = 0; i < names.size(); i++) {
							double[] p = spot(names.get(i), l, x, z, scale, a);
							double half = l.width(names.get(i).name()) / 2;
							assertTrue(half > ROOM - 3 || Math.hypot(Math.abs(p[0]) + half, Math.abs(p[1]) + l.tall()) <= ROOM + 4, is + ": " + names.get(i).name() + " stays inside the rim");
							assertTrue(Math.abs(p[0]) - half >= 5 || Math.abs(p[1]) - l.tall() >= 5, is + ": " + names.get(i).name() + " never lies over you");
							for (int o = 0; o < i; o++) {
								double[] q = spot(names.get(o), l, x, z, scale, a);
								boolean over = Math.abs(p[0] - q[0]) < half + l.width(names.get(o).name()) / 2 && Math.abs(p[1] - q[1]) < 2 * l.tall();
								assertTrue(!over, is + (turns ? " turning" : " north up") + ": " + names.get(i).name() + " over " + names.get(o).name());
							}
						}
					}
				}
			}
			assertTrue(most == MapMarks.NAMES || l == CLASSIC && turns && most == 3, "wide letters on a map that turns need more room: " + most);
			assertTrue(all > spots / 3, "and there are some: " + all + " names in " + spots + " places");
		}
	}

	@Test
	void nothingFlickersWhileYouWalk() {
		MapData hub = MapData.of(Island.HUB, false);
		List<Mark> had = List.of();
		int changes = 0;
		for (double x = 0; x > -60; x -= 0.5) {
			List<Mark> from = MapMarks.around(hub, x, 70, -60 + x / 3, 60, true, true).stream().map(MapMarks.Dot::mark).toList();
			List<Mark> now = MapMarks.names(from, had, x, -60 + x / 3, 110 / 120.0, ROOM, true, 2.5, 6, GLASSY::width);
			for (Mark m : now) if (!had.contains(m)) changes++;
			had = now;
		}
		assertTrue(changes < 25, changes + " new names over 120 steps");
		// two at nearly the same distance: standing still between them, the one that has its name keeps it
		Mark a = new Mark(MapData.NPC, "Left one", -10, 70, 0), b = new Mark(MapData.NPC, "Right one", 10, 70, 0);
		List<Mark> both = List.of(a, b), first = MapMarks.names(both, List.of(), -0.5, 0, 1, ROOM, true, 2.5, 6, s -> 60);
		assertEquals(List.of(a), first);
		assertEquals(List.of(a), MapMarks.names(both, first, 0.8, 0, 1, ROOM, true, 2.5, 6, s -> 60));
		assertEquals(List.of(b), MapMarks.names(both, first, 4, 0, 1, ROOM, true, 2.5, 6, s -> 60), "until the other is clearly nearer");
	}

	@Test
	void whatIsNotAskedForIsNotThere() {
		MapData hub = MapData.of(Island.HUB, false);
		List<MapMarks.Dot> all = MapMarks.around(hub, -20, 70, -60, 120, true, true), npcs = MapMarks.around(hub, -20, 70, -60, 120, true, false), warps = MapMarks.around(hub, -20, 70, -60, 120, false, true);
		assertTrue(npcs.size() > 20 && !warps.isEmpty());
		assertEquals(all.size(), npcs.size() + warps.size());
		assertTrue(warps.stream().allMatch(o -> o.mark().kind() == MapData.WARP));
		List<Double> far = new ArrayList<>();
		for (MapMarks.Dot o : all) far.add(Math.hypot(o.mark().x() + 20, o.mark().z() + 60));
		assertEquals(far.stream().sorted((a, b) -> Double.compare(b, a)).toList(), far, "the nearest lies on top");
		assertTrue(all.stream().anyMatch(o -> o.near() == 1) && MapMarks.around(hub, -20, 130, -60, 120, true, true).stream().noneMatch(o -> o.near() == 1), "from high up they are pale");
	}

	/** North is up on a map that does not turn; on one that does, what you look at. */
	@Test
	void whatYouLookAtIsUp() {
		// the game: 0 looks south (+z), 90 west (-x), 180 north (-z), -90 east (+x)
		double[][] ahead = {{0, 0, 1}, {90, -1, 0}, {180, 0, -1}, {-90, 1, 0}, {-180, 0, -1}, {450, -1, 0}};
		for (double[] l : ahead) {
			double a = new MiniMap.View(0, 0, 0, (float) l[0], 120, true).turn();
			assertEquals(0, l[1] * Math.cos(a) - l[2] * Math.sin(a), 1e-6, "straight ahead: neither left nor right");
			assertEquals(-1, l[1] * Math.sin(a) + l[2] * Math.cos(a), 1e-6, "but up");
		}
		assertEquals(0, new MiniMap.View(0, 0, 0, 77, 120, false).turn());
	}
}
