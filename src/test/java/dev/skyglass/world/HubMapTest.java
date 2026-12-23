package dev.skyglass.world;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.world.MapBoards.Board;
import dev.skyglass.world.MapBoards.Frame;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

/** 6.4: your own picture on the map that hangs in the Hub - which frames are one wall, which piece a frame shows, how a picture fits. */
class HubMapTest {
	/** cols x rows frames on a wall that looks to {@code d}; its left lower frame (for who stands before it) at (x, y, z). */
	private static List<Frame> wall(Direction d, int x, int y, int z, int cols, int rows) {
		Direction right = d.getCounterClockWise();
		List<Frame> out = new ArrayList<>();
		for (int c = 0; c < cols; c++) for (int r = 0; r < rows; r++) out.add(new Frame(d, new BlockPos(x + right.getStepX() * c, y + r, z + right.getStepZ() * c)));
		return out;
	}

	@Test
	void framesSideBySideAreOneWallOnEverySide() {
		for (Direction d : new Direction[] {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
			List<Board> b = MapBoards.find(wall(d, -10, 70, 33, 6, 4));
			assertEquals(1, b.size(), d.toString());
			assertEquals(6, b.getFirst().cols());
			assertEquals(4, b.getFirst().rows());
			// the frame at the lower left of who looks at it is the first column and the last row
			assertEquals(0, b.getFirst().col(d, new BlockPos(-10, 70, 33)), d.toString());
			assertEquals(3, b.getFirst().row(new BlockPos(-10, 70, 33)));
			Direction right = d.getCounterClockWise();
			BlockPos topRight = new BlockPos(-10 + right.getStepX() * 5, 73, 33 + right.getStepZ() * 5);
			assertEquals(5, b.getFirst().col(d, topRight));
			assertEquals(0, b.getFirst().row(topRight));
			// one further, one higher, the other side of the wall, one block behind: not on it
			assertEquals(-1, b.getFirst().col(d, topRight.relative(right)));
			assertEquals(-1, b.getFirst().col(d, topRight.above()));
			assertEquals(-1, b.getFirst().col(d.getOpposite(), topRight));
			assertEquals(-1, b.getFirst().col(d, topRight.relative(d)));
		}
	}

	/** Standing south of a wall that looks south, east is at the right. */
	@Test
	void theLeftOfThePictureIsAtTheLeftOfWhoLooks() {
		Board south = MapBoards.find(wall(Direction.SOUTH, 0, 0, 0, 3, 2)).getFirst();
		assertTrue(south.col(Direction.SOUTH, new BlockPos(2, 0, 0)) > south.col(Direction.SOUTH, new BlockPos(0, 0, 0)));
		// before a wall that looks east one looks west: north is at the right
		Board east = MapBoards.find(List.of(new Frame(Direction.EAST, new BlockPos(5, 1, 10)), new Frame(Direction.EAST, new BlockPos(5, 1, 9)))).getFirst();
		assertEquals(0, east.col(Direction.EAST, new BlockPos(5, 1, 10)));
		assertEquals(1, east.col(Direction.EAST, new BlockPos(5, 1, 9)));
	}

	@Test
	void theBiggestWallGetsThePictureAndNoSmallSign() {
		List<Frame> all = new ArrayList<>(wall(Direction.SOUTH, 0, 70, 0, 6, 4));
		all.addAll(wall(Direction.SOUTH, 20, 70, 0, 3, 2)); // on the same wall, but apart
		all.addAll(wall(Direction.NORTH, 0, 70, 40, 2, 1));
		all.add(new Frame(Direction.UP, new BlockPos(3, 60, 3))); // on the floor
		List<Board> found = MapBoards.find(all);
		assertEquals(3, found.size());
		assertEquals(24, MapBoards.pick(found, null).area());
		assertNull(MapBoards.pick(MapBoards.find(wall(Direction.NORTH, 0, 70, 40, 4, 1)), null), "a row of frames is no map");
		assertNull(MapBoards.pick(List.of(), null));
		// the one you chose stays yours, however small
		Board small = MapBoards.find(wall(Direction.NORTH, 0, 70, 40, 2, 1)).getFirst();
		assertEquals(small, MapBoards.pick(found, small));
	}

	@Test
	void aWallSeenInPartsGrowsTogetherAndNeverShrinks() {
		List<Board> known = new ArrayList<>();
		List<Frame> all = wall(Direction.WEST, 0, 70, 0, 8, 5);
		MapBoards.learn(known, MapBoards.find(all.subList(0, 15))); // the left three columns
		assertEquals(3, known.getFirst().cols());
		MapBoards.learn(known, MapBoards.find(all.subList(25, 40))); // the right three
		assertEquals(2, known.size());
		MapBoards.learn(known, MapBoards.find(all)); // and all of it
		assertEquals(1, known.size());
		assertEquals(8, known.getFirst().cols());
		MapBoards.learn(known, MapBoards.find(all.subList(0, 5)));
		assertEquals(8, known.getFirst().cols());
		assertEquals(5, known.getFirst().rows());
	}

	@Test
	void theConfigKeepsAWall() {
		Board b = MapBoards.find(wall(Direction.EAST, -12, 71, -80, 7, 5)).getFirst();
		assertEquals(b, MapBoards.parse(b.key()));
		for (String bad : new String[] {null, "", "east", "up:1:2:3:4:5", "east:1:2:3:0:5", "east:1:2:3:4:x", "east:1:2:3:400:5"}) assertNull(MapBoards.parse(bad), bad);
	}

	@Test
	void theWallYouLookAt() {
		List<Board> known = MapBoards.find(wall(Direction.SOUTH, 0, 70, 0, 6, 4)); // its middle at x 3, y 72
		known.addAll(MapBoards.find(wall(Direction.SOUTH, 0, 70, 20, 6, 4))); // another one 20 blocks nearer to the viewer
		double[] ahead = {0, 0, -1};
		assertEquals(20, MapBoards.at(known, new double[] {3, 72, 30}, ahead, 96).plane());
		assertEquals(0, MapBoards.at(known, new double[] {3, 72, 15}, ahead, 96).plane());
		assertNull(MapBoards.at(known, new double[] {3, 72, 30}, new double[] {0, 0, 1}, 96), "with the back to it");
		assertNull(MapBoards.at(known, new double[] {9, 72, 30}, ahead, 96), "beside it");
		assertNull(MapBoards.at(known, new double[] {3, 72, -5}, new double[] {0, 0, 1}, 96), "from behind the wall");
		assertNull(MapBoards.at(known, new double[] {3, 72, 300}, ahead, 96), "too far");
	}

	@Test
	void fillCutsWholeLeavesRoomAndStretchBends() {
		// a wide picture on a square wall
		assertArrayEquals(new int[] {50, 0, 100, 100, 0, 0, 400, 400}, HubMapArt.fit(200, 100, 400, 400, HubMapArt.FILL));
		assertArrayEquals(new int[] {0, 0, 200, 100, 0, 100, 400, 200}, HubMapArt.fit(200, 100, 400, 400, HubMapArt.WHOLE));
		assertArrayEquals(new int[] {0, 0, 200, 100, 0, 0, 400, 400}, HubMapArt.fit(200, 100, 400, 400, HubMapArt.STRETCH));
		// and a tall one
		assertArrayEquals(new int[] {0, 50, 100, 100, 0, 0, 400, 400}, HubMapArt.fit(100, 200, 400, 400, HubMapArt.FILL));
		assertArrayEquals(new int[] {0, 0, 100, 200, 100, 0, 200, 400}, HubMapArt.fit(100, 200, 400, 400, HubMapArt.WHOLE));
	}

	@Test
	void aPictureIsAsSharpAsItIsAndNoSharper() {
		assertEquals(256, HubMapArt.sharpest(3840, 2160, 6, 4, HubMapArt.FILL));
		assertEquals(128, HubMapArt.sharpest(640, 427, 6, 4, HubMapArt.FILL), "107 pixels for a frame: the next power of two");
		assertEquals(16, HubMapArt.sharpest(32, 32, 6, 4, HubMapArt.FILL));
		assertEquals(128, HubMapArt.sharpest(8000, 6000, 16, 9, HubMapArt.FILL), "2048 pixels at most");
	}

	@Test
	void theSizesHalveAndKeepColoursAndWhatIsSeeThrough() {
		BufferedImage p = new BufferedImage(600, 200, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = p.createGraphics();
		g.setColor(Color.RED);
		g.fillRect(0, 0, 300, 200);
		g.setColor(Color.BLUE);
		g.fillRect(300, 0, 300, 200);
		g.dispose();
		List<BufferedImage> s = HubMapArt.sizes(p, 4, 4, HubMapArt.WHOLE);
		assertEquals(4 * HubMapArt.sharpest(600, 200, 4, 4, HubMapArt.WHOLE), s.getFirst().getWidth());
		assertEquals(64, s.getLast().getWidth());
		for (int i = 0; i < s.size(); i++) {
			BufferedImage b = s.get(i);
			int w = b.getWidth();
			assertEquals(w, b.getHeight());
			if (i > 0) assertEquals(s.get(i - 1).getWidth(), 2 * w);
			assertEquals(0, b.getRGB(w / 2, 1) >>> 24, "above the picture the wall shows");
			assertEquals(0xFFFF0000, b.getRGB(w / 8, w / 2));
			assertEquals(0xFF0000FF, b.getRGB(w - w / 8, w / 2));
		}
	}

	@Test
	void theSizeFollowsTheDistance() {
		assertEquals(0, HubMapArt.size(256, 5, 400), "right before it: the sharpest");
		assertEquals(0, HubMapArt.size(256, 5, 250));
		assertEquals(1, HubMapArt.size(256, 5, 128));
		assertEquals(4, HubMapArt.size(256, 5, 12));
		assertEquals(4, HubMapArt.size(256, 5, 1), "never past the last one");
		assertNotNull(MapBoards.BIGGEST);
	}
}
