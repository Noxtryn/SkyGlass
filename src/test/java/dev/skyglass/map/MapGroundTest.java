package dev.skyglass.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.board.Island;
import dev.skyglass.map.MapGround.Eye;
import dev.skyglass.map.MapGround.Piece;
import dev.skyglass.nav.IslandGraph;
import java.util.List;
import java.util.Map;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.Test;

/** 24.12.2026: the maps' ground - every block one pixel, from the sky or in the cave you are in, dark where nobody has been, and painted again only when it has to be. */
class MapGroundTest {
	private static final MapGround.Look LOOK = new MapGround.Look(0xFF010203, 0x101820);
	private static final int SKY = LOOK.sky(), ROCK = LOOK.rock();

	/** An island with one way: from (10, 50) to (90, 50), 70 high. */
	private static MapData way() {
		return MapData.of(new IslandGraph.Graph(new int[][] {{10, 70, 50}, {50, 70, 50}, {90, 70, 50}}, new int[][] {{1}, {2}, {}}, List.of(), Map.of()));
	}

	private static int[] paint(Map<Long, BlockTile> seen, Piece p) {
		int[] px = new int[p.wide() * p.high()];
		new MapGround().paint(way(), seen::get, p, LOOK, px);
		return px;
	}

	private static int at(int[] px, Piece p, int x, int z) {
		return px[(z - p.z()) * p.wide() + x - p.x()];
	}

	private static int blue(int c) {
		return c & 255;
	}

	private static int bright(int c) {
		return (c >> 16 & 255) + (c >> 8 & 255) + (c & 255);
	}

	/** What a block looks like in the open, flat all around it. */
	private static int plain(Block b) {
		Map<Long, BlockTile> t = new BlockLand().box(0, 0, 0, 31, 0, 31, b).tiles();
		Piece p = new Piece(4, 4, 20, 20, null);
		return at(paint(t, p), p, 16, 16);
	}

	@Test
	void everyBlockIsOnePixel() {
		// a floor like a chess board out of four kinds of blocks, over eight chunks and into the negative
		Block[] kinds = {Blocks.CONCRETE.white(), Blocks.CONCRETE.red(), Blocks.CONCRETE.lime(), Blocks.CONCRETE.blue()};
		BlockLand l = new BlockLand();
		for (int z = -32; z < 32; z++) for (int x = -32; x < 32; x++) l.put(x, 64, z, kinds[Math.floorMod(x * 7 + z * 3, 4)]);
		Piece p = new Piece(-25, -21, 50, 45, null);
		int[] px = paint(l.tiles(), p), plain = new int[4];
		for (int i = 0; i < 4; i++) plain[i] = plain(kinds[i]);
		for (int z = -20; z < 23; z++) for (int x = -24; x < 24; x++) assertEquals(plain[Math.floorMod(x * 7 + z * 3, 4)], at(px, p, x, z), x + " " + z + ": exactly its colour, nothing of the ones beside it");
	}

	@Test
	void whatIsHigherStandsOut() {
		// a tower on a plain: light on its north-western edges, its shadow to the south-east
		Map<Long, BlockTile> t = new BlockLand().box(0, 60, 0, 63, 60, 63, Blocks.STONE).box(20, 61, 20, 29, 64, 29, Blocks.STONE).tiles();
		Piece p = new Piece(1, 1, 60, 60, null);
		int[] px = paint(t, p);
		int flat = bright(at(px, p, 10, 50));
		assertEquals(flat, bright(at(px, p, 25, 25)), "in its middle it is as flat as the plain");
		assertTrue(bright(at(px, p, 20, 25)) > flat && bright(at(px, p, 25, 20)) > flat, "what faces the light");
		assertTrue(bright(at(px, p, 30, 25)) < flat && bright(at(px, p, 25, 30)) < flat, "what lies behind it");
		assertTrue(bright(at(px, p, 31, 31)) < flat, "and its shadow");
		assertEquals(flat, bright(at(px, p, 40, 40)), "that ends");
	}

	/** Between the islands there is the sky; where nobody has been one sees how the land lies along the ways, and nothing else. */
	@Test
	void whatNobodyHasSeenIsDark() {
		BlockLand l = new BlockLand().box(0, 70, 32, 47, 70, 63, Blocks.CONCRETE.white());
		l.empty(0, 1).empty(1, 1).empty(2, 1);
		Piece p = new Piece(-20, 0, 140, 100, null);
		int[] px = paint(l.tiles(), p);
		assertEquals(plain(Blocks.CONCRETE.white()), at(px, p, 30, 50));
		assertEquals(SKY, at(px, p, 20, 20), "seen, and nothing there");
		int way = at(px, p, 70, 50), beside = at(px, p, 70, 59), far = at(px, p, 70, 80);
		assertTrue(bright(way) > bright(beside) && bright(beside) > bright(far), "the way, what lies beside it, nothing");
		assertEquals(SKY, far);
		assertTrue(bright(way) < 300 && blue(way) > (way >> 16 & 255), "dark, and no colour of a block: " + Integer.toHexString(way));
	}

	/** Under a roof one sees the cave one is in, up to where it is open - and not the one beside it, nor what lies over it. */
	@Test
	void inACaveOneSeesTheCave() {
		BlockLand l = new BlockLand().box(0, 0, 0, 127, 80, 95, Blocks.STONE).box(0, 81, 0, 127, 81, 95, Blocks.GRASS_BLOCK);
		l.box(20, 40, 20, 60, 47, 60, Blocks.AIR).box(20, 39, 20, 60, 39, 60, Blocks.SAND); // the hall
		l.box(61, 40, 38, 80, 42, 40, Blocks.AIR); // a way out of it
		l.box(81, 36, 30, 100, 44, 50, Blocks.AIR).box(81, 35, 30, 100, 35, 50, Blocks.SNOW_BLOCK); // into another one, four steps down
		l.box(20, 40, 70, 60, 47, 85, Blocks.AIR); // and one nobody can reach
		l.box(20, 20, 20, 60, 25, 60, Blocks.AIR); // one below it
		Map<Long, BlockTile> t = l.tiles();
		Eye eye = BlockGround.eye(t::get, 40.5, 40, 40.5, null);
		assertNotNull(eye, "stone over you, everywhere");
		assertTrue(eye.cave() && eye.cut() == 48, eye.toString());
		Piece p = new Piece(1, 1, 126, 94, eye);
		int[] px = paint(t, p);
		assertEquals(plain(Blocks.SAND), at(px, p, 40, 45), "the floor of the hall, in its own colour");
		assertEquals(ROCK, at(px, p, 10, 45), "rock around it");
		assertNotEquals(ROCK, at(px, p, 70, 39), "the way out");
		assertTrue(bright(at(px, p, 90, 40)) > bright(plain(Blocks.SAND)), "the snow in the other hall");
		assertEquals(ROCK, at(px, p, 40, 78), "no way leads into that one");
		Piece above = new Piece(1, 1, 126, 94, null);
		assertEquals(plain(Blocks.GRASS_BLOCK), at(paint(t, above), above, 40, 45), "and from the sky there is grass");

		Piece height = new Piece(1, 1, 126, 94, new Eye(40));
		px = paint(t, height);
		assertEquals(plain(Blocks.SAND), at(px, height, 40, 45));
		assertNotEquals(ROCK, at(px, height, 40, 78), "cut open at a height one sees every hall there");
		assertEquals(ROCK, at(px, height, 10, 45));
		assertEquals(ROCK, at(paint(t, new Piece(1, 1, 126, 94, new Eye(60))), height, 10, 45));
	}

	/** One stays in the cave or outside while one walks along its mouth, and neither a house nor a bridge nor a tree is a cave. */
	@Test
	void whatIsACave() {
		BlockLand l = new BlockLand().box(0, 60, 0, 127, 69, 95, Blocks.STONE).box(0, 70, 0, 63, 90, 95, Blocks.STONE).box(20, 70, 30, 63, 76, 60, Blocks.AIR); // a cliff with a cave, open to the east
		l.box(90, 75, 10, 97, 75, 17, Blocks.OAK_PLANKS).box(70, 76, 60, 127, 78, 95, Blocks.OAK_LEAVES); // a roof of eight by eight, a wood
		Map<Long, BlockTile> t = l.tiles();
		assertNull(BlockGround.eye(t::get, 94, 70, 14, null), "a small house");
		assertNull(BlockGround.eye(t::get, 100, 70, 80, null), "under trees");
		assertNull(BlockGround.eye(t::get, 100, 70, 40, null), "in the open");
		assertNull(BlockGround.eye(t::get, 40, 91, 40, null), "on the cliff");
		assertNotNull(BlockGround.eye(t::get, 40, 70, 45, null));
		assertNull(BlockGround.eye(k -> null, 40, 70, 45, null), "nothing is known yet");
		int in = 0, out = 0;
		for (double x = 40; x < 90; x += 0.5) if (BlockGround.eye(t::get, x, 70, 45, null) != null) in++;
		Eye was = BlockGround.eye(t::get, 40, 70, 45, null);
		for (double x = 40; x < 90; x += 0.5) if ((was = BlockGround.eye(t::get, x, 70, 45, was)) != null) out++;
		assertTrue(in > 25 && out > in + 6 && out <= 48, "going out one is in it longer than one is not, going in: " + in + " " + out);
	}

	/** Between high walls one is outside; a hole in a cave's roof does not change where one is. */
	@Test
	void aStreetIsNoCave() {
		BlockLand l = new BlockLand().box(0, 60, 0, 95, 69, 95, Blocks.STONE);
		for (int row = 0; row < 6; row++) l.box(0, 70, row * 16, 95, 77, row * 16 + 11, Blocks.OAK_PLANKS).box(1, 70, row * 16 + 1, 94, 76, row * 16 + 10, Blocks.AIR); // long houses, streets of four blocks between them
		Map<Long, BlockTile> t = l.tiles();
		for (double z = 12.2; z < 16; z += 0.4) assertNull(BlockGround.eye(t::get, 48, 70, 32 + z, null), "in the street, z " + z);
		BlockLand cave = new BlockLand().box(0, 0, 0, 95, 80, 95, Blocks.STONE).box(20, 30, 20, 75, 40, 75, Blocks.AIR).box(44, 41, 44, 51, 80, 51, Blocks.AIR);
		Map<Long, BlockTile> c = cave.tiles();
		Eye was = null;
		for (double x = 25; x < 70; x += 0.5) {
			was = BlockGround.eye(c::get, x, 30, 48, was);
			assertNotNull(was, "x " + x);
			assertEquals(41, was.cut(), "x " + x);
		}
		// a room under a meadow, no larger than a house
		BlockLand room = new BlockLand().box(0, 0, 0, 63, 40, 63, Blocks.DIRT).box(30, 20, 30, 34, 23, 34, Blocks.AIR);
		assertNotNull(BlockGround.eye(room.tiles()::get, 32, 20, 32, null), "nothing is open around it");
	}

	/** Shorter or taller parts of a cave do not make the picture jump. */
	@Test
	void theCutStaysWhileItCan() {
		BlockLand l = new BlockLand().box(0, 0, 0, 127, 80, 47, Blocks.STONE);
		for (int x = 5; x < 120; x++) l.box(x, 20, 10, x, 27 + x / 12 % 3, 35, Blocks.AIR);
		Map<Long, BlockTile> t = l.tiles();
		Eye eye = null;
		int changes = 0;
		for (double x = 10; x < 115; x += 0.5) {
			Eye next = BlockGround.eye(t::get, x, 20, 22, eye);
			assertNotNull(next, "x " + x);
			assertTrue(next.cut() >= 28 && next.cut() <= 31, "as high as the cave: " + next);
			if (eye != null && eye.cut() != next.cut()) changes++;
			eye = next;
		}
		assertEquals(0, changes);
	}

	private static int far(int a, int b) {
		return Math.max(Math.abs((a >> 16 & 255) - (b >> 16 & 255)), Math.max(Math.abs((a >> 8 & 255) - (b >> 8 & 255)), Math.abs((a & 255) - (b & 255))));
	}

	/** Another piece of the same place shows the same: nobody sees that it was painted again. */
	@Test
	void theSamePlaceAlwaysLooksTheSame() {
		MapData d = MapData.of(Island.HUB, false);
		Map<Long, BlockTile> t = BlockLand.of(Island.HUB);
		Piece a = new Piece(-120, -160, 256, 256, null), b = new Piece(-83, -171, 300, 200, null);
		int[] one = new int[256 * 256], two = new int[300 * 200];
		MapGround painter = new MapGround();
		painter.paint(d, t::get, a, LOOK, one);
		painter.paint(d, t::get, b, LOOK, two);
		int other = 0;
		for (int z = -159; z < 28; z++) for (int x = -82; x < 135; x++) if (far(at(one, a, x, z), at(two, b, x, z)) > 0) other++;
		assertEquals(0, other);
		int land = 0;
		for (int c : one) if (c != SKY) land++;
		assertTrue(land > 30_000, "and there is something on it: " + land);
	}

	/** After a jump the map reaches beyond the picture for a moment, and there the picture's edge goes on: that is one colour, no streaks. */
	@Test
	void beyondThePictureThereIsNothing() {
		MapData d = MapData.of(Island.HUB, false);
		Map<Long, BlockTile> t = BlockLand.of(Island.HUB);
		for (Eye eye : new Eye[] {null, new Eye(70), new Eye(0, 70, 0, 80)}) {
			Piece p = new Piece(-100, -140, 180, 120, eye);
			int[] out = new int[180 * 120];
			new MapGround().paint(d, t::get, p, LOOK, out);
			int edge = eye != null && eye.cave() ? ROCK : SKY;
			for (int x = 0; x < 180; x++) assertTrue(out[x] == edge && out[119 * 180 + x] == edge, "x " + x);
			for (int z = 0; z < 120; z++) assertTrue(out[z * 180] == edge && out[z * 180 + 179] == edge, "z " + z);
		}
	}

	/** Walking over an island: a new piece only now and then, and what the map shows always lies on it. */
	@Test
	void itIsPaintedAgainOnlyWhenItHasToBe() {
		for (double span : new double[] {27.5, 55, 110, 220, 330}) {
			double x = -300, z = -700;
			Piece p = MapGround.next(null, x, z, span, null);
			int painted = 0, steps = 0;
			for (; z > -1200; z -= 1) {
				steps++;
				Piece next = MapGround.next(p, x, z, span, null);
				if (next != null) {
					painted++;
					p = next;
				}
				double half = span / p.wide() / 2;
				assertTrue(p.u(x) >= half && p.u(x) <= 1 - half && p.v(z) >= half && p.v(z) <= 1 - half, "the whole map lies on the picture");
				assertTrue(p.holds(x, z, span));
			}
			assertTrue(painted >= 3 && painted <= steps / 20, span + ": " + painted + " pictures for " + steps + " blocks");
			Eye cave = new Eye(x, 70, z, 80);
			Piece in = MapGround.next(p, x, z, span, cave);
			assertNotNull(in, "into a cave");
			assertNull(MapGround.next(in, x + 3, z, span, new Eye(x + 3, 72, z, 80)), "a few steps in it change nothing");
			assertNotNull(MapGround.next(in, x, z, span, new Eye(x, 76, z, 80)), "a floor further up does");
			assertNotNull(MapGround.next(in, x, z, span, new Eye(x, 70, z, 90)), "and so does a higher cut");
			assertNotNull(MapGround.next(in, x, z, span, null), "and the open sky");
		}
		assertNotNull(MapGround.next(MapGround.next(null, 0, 0, 110, null), 0, 0, 330, null), "farther: a larger piece");
		assertNull(MapGround.next(MapGround.next(null, 0, 0, 330, null), 0, 0, 55, null), "closer: the one that is there will do");
	}

	/** The picture stays small, whatever the screen, and holds what the map shows. */
	@Test
	void thePictureStaysSmall() {
		for (int pixels : new int[] {60, 110, 220, 330, 440, 880}) for (int zoom = 0; zoom < 3; zoom++) for (double corner : new double[] {1, Math.sqrt(2)}) {
			double span = MiniMap.across(pixels, zoom) * corner;
			Piece p = MapGround.next(null, 0, 0, span, null);
			assertTrue(p.wide() == p.high() && p.wide() >= 256 && p.wide() <= 1024 && p.wide() >= span, pixels + " / " + zoom + ": " + p.wide() + " for " + span);
		}
	}

	/** On the small map a block is a whole number of the screen's pixels: one from afar, two, four - on a very fine screen twice as many. */
	@Test
	void aBlockIsAWholeNumberOfPixels() {
		for (int pixels : new int[] {60, 110, 220, 330}) for (int zoom = 0; zoom < 3; zoom++) assertEquals(4 >> zoom, pixels / MiniMap.across(pixels, zoom), 1e-9, pixels + " " + zoom);
		for (int zoom = 0; zoom < 3; zoom++) assertEquals(8 >> zoom, 440 / MiniMap.across(440, zoom), 1e-9);
		for (double hud : new double[] {0.7, 1.13, 1.5, 2.2}) for (int zoom = 0; zoom < 3; zoom++) {
			double block = 220 * hud / MiniMap.across(220 * hud, zoom);
			assertEquals(Math.rint(block), block, 1e-9);
		}
	}

	@Test
	void whoseFloorIsYours() {
		assertEquals(1, MapGround.near(MapGround.FLOOR));
		assertEquals(0, MapGround.near(-MapGround.OTHER));
		assertEquals(0.5f, MapGround.near(18), 0.01f);
	}

	/** Chunks that come one after the other: what is known is there, the rest is dark, and nothing goes wrong at any of the edges. */
	@Test
	void everyPieceOfEveryIsland() {
		MapGround painter = new MapGround();
		for (Island is : MapDataTest.ISLANDS) {
			MapData d = MapData.of(is, false);
			MapView v = new MapView(d, 0, 0);
			v.room(884, 468, 2);
			Piece p = v.ground(null);
			int[] out = new int[p.wide() * p.high()];
			painter.paint(d, k -> null, p, LOOK, out);
			for (int[] n : IslandGraph.paths(is, false).nodes()) assertNotEquals(SKY, at(out, p, n[0], n[2]), is + ": its ways are to be seen before anybody was there");
		}
		Map<Long, BlockTile> all = BlockLand.of(Island.HUB);
		MapData d = MapData.of(Island.HUB, false);
		for (int part = 1; part < 6; part++) {
			int of = part;
			Piece p = new Piece(-137 + part, -91 - part, 111, 97, part % 2 == 0 ? new Eye(-80, 72, -40, 90) : null);
			painter.paint(d, k -> Math.floorMod(ChunkPos.getX(k) * 3 + ChunkPos.getZ(k), 6) < of ? all.get(k) : null, p, LOOK, new int[111 * 97]);
		}
	}
}
