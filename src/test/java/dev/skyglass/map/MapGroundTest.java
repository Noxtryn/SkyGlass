package dev.skyglass.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.board.Island;
import dev.skyglass.nav.IslandGraph;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** 24.12.2026: the minimap's ground - an island from above in colours, your floor bright, the others pale, and painted again only when it has to be. */
class MapGroundTest {
	private static final int SKY = 0xFF010203;
	private static final MapGround.Look DRAWN = new MapGround.Look(SKY, 0x000000, false), BLOCKS = new MapGround.Look(SKY, 0x000000, true);

	/** Straight ways from x = 10 to x = 90, a point every ten blocks: {z, the height at one end, at the other}. */
	private static MapData ways(MapSoil ground, MapSoil around, int[]... all) {
		int[][] nodes = new int[9 * all.length][], edges = new int[nodes.length][];
		for (int k = 0; k < all.length; k++) for (int i = 0; i < 9; i++) {
			nodes[9 * k + i] = new int[] {10 + 10 * i, all[k][1] + (all[k][2] - all[k][1]) * i / 8, all[k][0]};
			edges[9 * k + i] = i < 8 ? new int[] {9 * k + i + 1} : new int[0];
		}
		return MapData.of(new IslandGraph.Graph(nodes, edges, List.of(), Map.of()), ground, around);
	}

	private static int[] paint(MapData d, MapGround.Piece p, MapGround.Look look) {
		int[] px = new int[p.size() * p.size()];
		new MapGround().paint(d, p, look, px);
		return px;
	}

	private static int at(int[] px, MapGround.Piece p, double x, double z) {
		int u = (int) Math.floor(p.u(x) * p.size()), v = (int) Math.floor(p.v(z) * p.size());
		return u < 0 || v < 0 || u >= p.size() || v >= p.size() ? 0 : px[v * p.size() + u];
	}

	/** How bright it is around a spot (0..255): over some blocks, for a tree may stand there. */
	private static double bright(int[] px, MapGround.Piece p, double x, double z) {
		double sum = 0;
		for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) {
			int c = at(px, p, x + a, z + b);
			sum += 0.3 * (c >> 16 & 255) + 0.59 * (c >> 8 & 255) + 0.11 * (c & 255);
		}
		return sum / 25;
	}

	@Test
	void everyPathPointOfEveryIslandLiesOnGround() {
		MapGround painter = new MapGround();
		for (int k = 0; k <= MapDataTest.ISLANDS.size(); k++) {
			boolean tunnels = k == MapDataTest.ISLANDS.size();
			Island is = tunnels ? Island.DWARVEN : MapDataTest.ISLANDS.get(k);
			IslandGraph.Graph g = IslandGraph.paths(is, tunnels);
			MapData d = MapData.of(is, tunnels);
			int size = (int) Math.ceil(Math.max(d.east - d.west, d.south - d.north)) + 44;
			int[] px = new int[size * size], other = new int[size * size], first = g.nodes()[0];
			MapGround.Piece p = new MapGround.Piece(d.west - 22, d.north - 22, 1, size, first[1]), high = new MapGround.Piece(p.x(), p.z(), 1, size, first[1] + 400);
			painter.paint(d, high, DRAWN, other);
			painter.paint(d, p, DRAWN, px);
			for (int[] n : g.nodes()) {
				assertTrue(painter.way(n[0] + 0.5, n[2] + 0.5) <= MapGround.HALF, is + ": ground one walks on, its own or that of your floor above it");
				assertNotEquals(SKY, at(px, p, n[0] + 0.5, n[2] + 0.5), is + ": points in the sky");
			}
			assertTrue(bright(px, p, first[0] + 0.5, first[2] + 0.5) > 1.3 * bright(other, high, first[0] + 0.5, first[2] + 0.5), is + ": your own floor is bright, from high above everything is pale");
			int sky = 0;
			for (int c : px) if (c == SKY) sky++;
			assertEquals(d.around == null, sky > size * size * 0.05, is + ": the sky, the sea or rock around it");
			if (d.around != null) assertEquals(0, sky, is.toString());
		}
	}

	@Test
	void yourFloorIsBrightAnotherOnePale() {
		MapData d = ways(MapSoil.SAND, null, new int[] {20, 100, 100}, new int[] {70, 60, 60});
		MapGround.Piece up = new MapGround.Piece(0, 0, 2, 200, 100), down = new MapGround.Piece(0, 0, 2, 200, 60);
		int[] above = paint(d, up, DRAWN), below = paint(d, down, DRAWN);
		assertTrue(bright(above, up, 50, 20) > 1.6 * bright(above, up, 50, 70), "up there yours is bright, the one below pale");
		assertTrue(bright(below, down, 50, 70) > 1.6 * bright(below, down, 50, 20), "one floor down it is the other way round");
		assertNotEquals(SKY, at(above, up, 50, 70), "pale, but there");
		assertEquals(SKY, at(above, up, 50, 45), "between them nothing");
	}

	@Test
	void aSlopeLeavesYourFloorSlowly() {
		// up a mountain: 40 blocks higher over 80
		MapData d = ways(MapSoil.SAND, null, new int[] {50, 100, 140});
		MapGround.Piece p = new MapGround.Piece(0, 0, 2, 200, 100);
		int[] px = paint(d, p, DRAWN);
		assertTrue(bright(px, p, 20, 50) > 1.6 * bright(px, p, 80, 50), "five blocks up is your floor, thirty-five are not");
		double before = 999;
		for (int x = 30; x <= 65; x += 5) {
			double now = bright(px, p, x, 50);
			assertTrue(now < before + 6, "it only gets darker: " + x);
			before = now;
		}
		assertEquals(1, MapGround.near(MapGround.FLOOR));
		assertEquals(0, MapGround.near(-MapGround.OTHER));
		assertEquals(0.5f, MapGround.near(18), 0.01f);
	}

	/** Around an island is the sea, the sky or rock; the land goes a little farther than one walks, rock begins right there. */
	@Test
	void whatLiesAroundTheLand() {
		MapGround.Piece p = new MapGround.Piece(0, 0, 4, 400, 70);
		int[] sea = paint(ways(MapSoil.SAND, MapSoil.SEA, new int[] {50, 70, 70}), p, DRAWN), sky = paint(ways(MapSoil.SAND, null, new int[] {50, 70, 70}), p, DRAWN),
				rock = paint(ways(MapSoil.SAND, MapSoil.STONE, new int[] {50, 70, 70}), p, DRAWN);
		for (int x = 20; x <= 80; x += 3) {
			int water = at(sea, p, x, 80), sand = at(sea, p, x, 51);
			assertTrue((water & 255) > (water >> 16 & 255) + 40, "water is blue");
			assertTrue((sand & 255) + 20 < (sand >> 16 & 255), "sand is not");
			assertEquals(SKY, at(sky, p, x, 80));
			assertNotEquals(SKY, at(sky, p, x, 50.5 + MapGround.HALF), "land where one walks");
			assertTrue(bright(rock, p, x, 50.5 + MapGround.HALF + 4) < 0.6 * bright(rock, p, x, 50.5), "rock is dark");
		}
	}

	@Test
	void eachAreaHasItsOwnColour() {
		// a way with ten points: a forest on one side, a desert on the other
		int[][] nodes = new int[10][], edges = new int[10][];
		for (int i = 0; i < 10; i++) {
			nodes[i] = new int[] {10 * i, 70, 0};
			edges[i] = i < 9 ? new int[] {i + 1} : new int[0];
		}
		MapData d = MapData.of(new IslandGraph.Graph(nodes, edges, List.of(new Object[] {0, "Forest", "area", "forest"}, new Object[] {9, "Desert Settlement", "area", "desert settlement"}), Map.of()), MapSoil.GRASS,
				null);
		MapGround.Piece p = new MapGround.Piece(-50, -50, 2, 400, 70);
		int[] px = paint(d, p, DRAWN);
		for (int x = 0; x <= 90; x++) {
			int c = at(px, p, x, 0.5), r = c >> 16 & 255, g = c >> 8 & 255;
			if (x < 35) assertTrue(g > r + 15, "green at " + x);
			if (x > 55) assertTrue(r > g, "sandy at " + x);
		}
	}

	/** A new picture of the same place looks the same: nobody sees that it was painted again. Only near the edge it does not know what stands beyond. */
	@Test
	void theSamePlaceAlwaysLooksTheSame() {
		for (MapGround.Look look : List.of(DRAWN, BLOCKS)) for (Island is : List.of(Island.HUB, Island.CRIMSON, Island.HOLLOWS, Island.FARMING)) {
			MapData d = MapData.of(is, false);
			int[] n = IslandGraph.paths(is, false).nodes()[500];
			double scale = look.blocks() ? 1 : 2;
			MapGround.Piece a = new MapGround.Piece(n[0] - 100, n[2] - 100, scale, 400, n[1]), b = new MapGround.Piece(n[0] - 63, n[2] - 111, scale, 400, n[1]);
			int[] one = paint(d, a, look), two = paint(d, b, look);
			int other = 0, all = 0;
			for (double x = n[0] - 45; x < n[0] + 80; x += 1 / scale) for (double z = n[2] - 80; z < n[2] + 70; z += 1 / scale) {
				all++;
				if (far(at(one, a, x + 0.1, z + 0.1), at(two, b, x + 0.1, z + 0.1)) > 6) other++;
			}
			assertTrue(other < all / 1000, is + ": " + other + " of " + all + " pixels changed");
		}
	}

	private static int far(int a, int b) {
		return Math.max(Math.abs((a >> 16 & 255) - (b >> 16 & 255)), Math.max(Math.abs((a >> 8 & 255) - (b >> 8 & 255)), Math.abs((a & 255) - (b & 255))));
	}

	/** Walking over an island: a new piece only now and then, and what the map shows always lies on it. */
	@Test
	void itIsPaintedAgainOnlyWhenItHasToBe() {
		for (boolean blocks : new boolean[] {false, true}) {
			double span = 120, pixels = 220;
			double x = -300, z = -700, y = 80;
			MapGround.Piece p = MapGround.next(null, x, y, z, span, pixels, blocks);
			assertNotNull(p);
			assertEquals(blocks ? 1 : pixels / span, p.scale(), 0.001, "as sharp as the screen, or a pixel a block");
			int painted = 0, steps = 0;
			for (; z > -1000; z -= 1) {
				steps++;
				MapGround.Piece next = MapGround.next(p, x, y, z, span, pixels, blocks);
				if (next != null) {
					painted++;
					p = next;
				}
				double half = span / p.blocks() / 2;
				assertTrue(p.u(x) >= half && p.u(x) <= 1 - half && p.v(z) >= half && p.v(z) <= 1 - half, "the whole map lies on the picture");
				assertTrue(p.holds(x, z, span));
				if (blocks) assertTrue(p.x() == Math.rint(p.x()) && p.z() == Math.rint(p.z()), "on whole blocks");
			}
			assertTrue(painted >= 3 && painted <= steps / 20, painted + " pictures for " + steps + " blocks");
			assertNull(MapGround.next(p, x, y + 3, z, span, pixels, blocks), "a few steps up change nothing");
			assertNotNull(MapGround.next(p, x, y + 6, z, span, pixels, blocks), "another height does");
			if (!blocks) assertNotNull(MapGround.next(p, x, y, z, 60, pixels, false), "closer: painted anew, not blown up");
		}
	}

	/** After a jump the map reaches beyond the picture for a moment, and there the picture's edge goes on: that is one colour, no streaks. */
	@Test
	void beyondThePictureThereIsNothing() {
		for (Island is : new Island[] {Island.HUB, Island.CRIMSON, Island.GALATEA, Island.DWARVEN}) for (boolean blocks : new boolean[] {false, true}) {
			MapData d = MapData.of(is, false);
			MapGround.Piece p = MapGround.next(null, (d.west + d.east) / 2, 70, (d.north + d.south) / 2, 60, 110, blocks);
			assertTrue(!p.holds(p.x(), p.z(), 60) && !p.holds((d.west + d.east) / 2 + p.blocks() / 2 - 20, (d.north + d.south) / 2, 60), "a jump to its edge");
			int n = p.size();
			int[] out = new int[n * n];
			MapGround.Look look = new MapGround.Look(0x90101820, 0x101820, blocks);
			new MapGround().paint(d, p, look, out);
			int edge = is == Island.HUB ? look.sky() : 0xFF000000 | look.dark();
			for (int i = 0; i < n; i++) for (int k : new int[] {i, n * (n - 1) + i, i * n, i * n + n - 1}) assertEquals(edge, out[k], is + " " + i);
		}
	}

	/** The picture stays small, whatever the screen: a map of 5 cm on a 4K screen still has at most a million pixels. */
	@Test
	void thePictureStaysSmall() {
		for (int pixels : new int[] {60, 110, 220, 330, 440, 880}) for (double span : new double[] {60, 85, 120, 170, 240, 340}) for (boolean blocks : new boolean[] {false, true}) {
			MapGround.Piece p = MapGround.next(null, 0, 70, 0, span, pixels, blocks);
			assertTrue(p.size() >= 320 && p.size() <= 1024, pixels + " / " + span + ": " + p.size());
			assertTrue(p.blocks() >= span, "and still holds what the map shows");
		}
	}
}
