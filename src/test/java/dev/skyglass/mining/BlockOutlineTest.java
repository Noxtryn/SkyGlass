package dev.skyglass.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** 6.0: which blocks of a block ESP get the glowing contour. */
class BlockOutlineTest {
	private static Long2IntOpenHashMap cube(int x0, int size, int color) {
		Long2IntOpenHashMap m = new Long2IntOpenHashMap();
		for (int x = 0; x < size; x++) for (int y = 0; y < size; y++) for (int z = 0; z < size; z++) m.put(BlockPos.asLong(x0 + x, y, z), color);
		return m;
	}

	@Test
	void theInsideOfAVeinIsLeftOut() {
		Map<BlockPos, Integer> got = BlockOutline.pick(cube(-1, 3, 0xFF0000), 0, 0, 0, 50, 400);
		assertEquals(26, got.size());
		assertFalse(got.containsKey(new BlockPos(0, 1, 1)), "closed in on all six sides");
	}

	@Test
	void anotherKindNextToItDoesNotCloseItIn() {
		Long2IntOpenHashMap m = cube(-1, 3, 0xFF0000);
		m.put(BlockPos.asLong(1, 1, 1), 0x00FF00);
		Map<BlockPos, Integer> got = BlockOutline.pick(m, 0, 0, 0, 50, 400);
		assertTrue(got.containsKey(new BlockPos(0, 1, 1)));
		assertEquals(0x00FF00, got.get(new BlockPos(1, 1, 1)));
	}

	@Test
	void theNearestCountAndNothingBeyondTheRange() {
		Long2IntOpenHashMap m = new Long2IntOpenHashMap();
		for (int i = 0; i < 100; i++) m.put(BlockPos.asLong(i * 2, 0, 0), 1);
		Map<BlockPos, Integer> got = BlockOutline.pick(m, 0, 0, 0, 1000, 5);
		assertEquals(5, got.size());
		for (int i = 0; i < 5; i++) assertTrue(got.containsKey(new BlockPos(i * 2, 0, 0)));
		assertEquals(5, BlockOutline.pick(m, 0, 0, 0, 10, 400).size(), "0 to 8: the next one's middle is 10.5 blocks away");
	}
}
