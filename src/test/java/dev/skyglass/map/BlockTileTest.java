package dev.skyglass.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 24.12.2026: a chunk as the maps keep it - of each column what one sees from the sky and in every cave below it. */
class BlockTileTest {
	private static BlockTile tile(BlockLand l) {
		return l.tiles().get(ChunkPos.pack(0, 0));
	}

	/** The floors of a column as "height/roof", the uppermost first. */
	private static String floors(BlockTile t, int x, int z) {
		StringBuilder out = new StringBuilder();
		for (int i = t.from[z << 4 | x]; i < t.from[(z << 4 | x) + 1]; i++) out.append(out.isEmpty() ? "" : " ").append(t.y[i]).append('/').append(t.roof[i] == BlockTile.SKY ? "sky" : t.roof[i]);
		return out.toString();
	}

	static int colour(BlockTile t, int x, int z, int floor) {
		return t.rgb[t.from[z << 4 | x] + floor] & 0xFFFFFF;
	}

	private static int only(Block b) {
		return colour(tile(new BlockLand().put(0, 0, 0, b)), 0, 0, 0);
	}

	@Test
	void everyFloorOfAColumn() {
		BlockTile t = tile(new BlockLand().box(0, 0, 0, 15, 60, 15, Blocks.STONE) // rock
				.box(3, 20, 3, 6, 25, 6, Blocks.AIR) // a cave in it
				.box(3, 40, 3, 4, 40, 4, Blocks.AIR) // a gap nobody fits in
				.box(8, 70, 0, 15, 70, 15, Blocks.OAK_PLANKS)); // and a bridge over it
		assertEquals("60/sky", floors(t, 0, 0));
		assertEquals("60/sky 19/26", floors(t, 4, 4));
		assertEquals("60/sky 19/26", floors(t, 3, 3));
		assertEquals("70/sky 60/70", floors(t, 9, 9));
		assertEquals(only(Blocks.STONE), colour(t, 0, 0, 0));
		assertEquals(only(Blocks.OAK_PLANKS), colour(t, 9, 9, 0));
		assertEquals(only(Blocks.STONE), colour(t, 9, 9, 1), "what one sees below the bridge is the rock");
		assertFalse(t.empty());
		assertTrue(tile(new BlockLand().empty(0, 0)).empty(), "nothing but sky");
	}

	/** Heights below zero, and a roof that ends right where a part of the chunk does. */
	@Test
	void deepDown() {
		BlockTile t = tile(new BlockLand().box(0, -64, 0, 0, 47, 0, Blocks.STONE).box(0, -32, 0, 0, -17, 0, Blocks.AIR).box(0, 0, 0, 0, 15, 0, Blocks.AIR));
		assertEquals("47/sky -1/16 -33/-16", floors(t, 0, 0));
	}

	@Test
	void whatShinesThroughWater() {
		BlockLand l = new BlockLand();
		for (int x = 0; x < 16; x++) l.box(x, 0, 0, x, 20 - Math.min(x, 12), 0, Blocks.SAND).box(x, 21 - Math.min(x, 12), 0, x, 20, 0, Blocks.WATER);
		BlockTile t = tile(l);
		assertEquals("20/sky", floors(t, 0, 0), "the shore");
		int sand = colour(t, 0, 0, 0), shallow = colour(t, 1, 0, 0), deep = colour(t, 12, 0, 0);
		assertEquals(20, t.y[t.from[1]], "one sees the water, not its bottom");
		assertTrue((shallow & 255) > (shallow >> 16 & 255) + 30, "blue: " + Integer.toHexString(shallow));
		assertTrue((shallow >> 8 & 255) > (deep >> 8 & 255), "and darker the deeper it is");
		assertNotEquals(sand, shallow);
		assertNotEquals(0, t.rgb[t.from[1]] & BlockTile.OPEN, "water is no roof");
	}

	@Test
	void underATreeOneIsOutside() {
		BlockTile t = tile(new BlockLand().box(0, 0, 0, 15, 10, 15, Blocks.GRASS_BLOCK).box(4, 15, 4, 8, 17, 8, Blocks.OAK_LEAVES));
		assertEquals("17/sky 10/sky", floors(t, 5, 5), "leaves are no roof");
		assertNotEquals(0, t.rgb[t.from[5 << 4 | 5]] & BlockTile.OPEN);
		assertEquals(0, t.rgb[t.from[0]] & BlockTile.OPEN);
		int leaf = colour(t, 5, 5, 0), grass = colour(t, 0, 0, 0);
		assertTrue((leaf >> 8 & 255) < (grass >> 8 & 255), "a tree is darker than the grass");
	}

	/** A pane of glass, a flower: one sees them, and what is below them. */
	@Test
	void aLittleOfBoth() {
		BlockTile t = tile(new BlockLand().box(0, 0, 0, 15, 0, 15, Blocks.CONCRETE.white()).put(1, 1, 0, Blocks.POPPY).put(2, 1, 0, Blocks.STAINED_GLASS.blue()));
		int white = colour(t, 0, 0, 0), poppy = colour(t, 1, 0, 0), glass = colour(t, 2, 0, 0);
		assertTrue((poppy >> 16 & 255) > (poppy & 255) + 5 && (poppy & 255) > 60, "white with some red: " + Integer.toHexString(poppy));
		assertTrue((glass & 255) > (glass >> 16 & 255) + 30, "white seen through blue: " + Integer.toHexString(glass));
		assertTrue((white & 255) > 200);
	}

	/** The way to the disk and back changes nothing, and what is no map does no harm. */
	@Test
	void itIsTheSameAfterwards(@TempDir Path dir) throws Exception {
		Map<Long, BlockTile> tiles = new HashMap<>(BlockLand.of(dev.skyglass.board.Island.GOLD_MINE));
		tiles.put(ChunkPos.pack(-3, 99), tile(new BlockLand().empty(0, 0)));
		tiles.put(ChunkPos.pack(-4, -99), tile(new BlockLand().box(0, -64, 0, 9, -60, 9, Blocks.STONE).box(3, 300, 0, 9, 319, 9, Blocks.OAK_LEAVES)));
		Path file = dir.resolve("maps").resolve("mine.map");
		assertTrue(BlockFile.load(file).isEmpty(), "there is none yet");
		for (int i = 0; i < 2; i++) {
			BlockFile.save(file, tiles);
			Map<Long, BlockTile> back = BlockFile.load(file);
			assertEquals(tiles.keySet(), back.keySet());
			tiles.forEach((k, t) -> assertTrue(t.same(back.get(k)), ChunkPos.getX(k) + " " + ChunkPos.getZ(k)));
		}
		try (var all = Files.list(file.getParent())) {
			assertEquals(1, all.count(), "nothing half-written is left");
		}
		long size = Files.size(file);
		assertTrue(size < 4000L * tiles.size(), size + " bytes for " + tiles.size() + " chunks");
		byte[] b = Files.readAllBytes(file);
		Files.write(file, java.util.Arrays.copyOf(b, b.length / 2));
		org.junit.jupiter.api.Assertions.assertThrows(java.io.IOException.class, () -> BlockFile.load(file), "half a file");
		Files.writeString(file, "something else");
		org.junit.jupiter.api.Assertions.assertThrows(java.io.IOException.class, () -> BlockFile.load(file));
	}
}
