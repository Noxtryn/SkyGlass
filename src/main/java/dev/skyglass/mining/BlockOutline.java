package dev.skyglass.mining;

import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;

/**
 * Which blocks of a block ESP get the glowing contour of {@link BlockGlow} (6.0, asked for: the look of the commission guide's blocks,
 * no boxes). Blocks closed in by others of their colour on all six sides add nothing to a contour and are left out; of the rest the
 * nearest ones, because every block is an entity to draw.
 */
final class BlockOutline {
	private BlockOutline() {
	}

	/** The blocks to outline: {@code cells} (packed position to colour), within {@code range} of (x, y, z), {@code max} at most. */
	static Map<BlockPos, Integer> pick(Long2IntOpenHashMap cells, double x, double y, double z, int range, int max) {
		record Near(long pos, int color, double d) {
		}
		List<Near> open = new ArrayList<>();
		for (Long2IntMap.Entry e : cells.long2IntEntrySet()) {
			long p = e.getLongKey();
			int bx = BlockPos.getX(p), by = BlockPos.getY(p), bz = BlockPos.getZ(p), c = e.getIntValue();
			double dx = bx + 0.5 - x, dy = by + 0.5 - y, dz = bz + 0.5 - z, d = dx * dx + dy * dy + dz * dz;
			if (d > (double) range * range) continue;
			if (same(cells, bx - 1, by, bz, c) && same(cells, bx + 1, by, bz, c) && same(cells, bx, by - 1, bz, c) && same(cells, bx, by + 1, bz, c)
					&& same(cells, bx, by, bz - 1, c) && same(cells, bx, by, bz + 1, c)) continue;
			open.add(new Near(p, c, d));
		}
		if (open.size() > max) open.sort(Comparator.comparingDouble(Near::d));
		Map<BlockPos, Integer> want = new HashMap<>();
		for (int i = 0; i < open.size() && i < max; i++) want.put(BlockPos.of(open.get(i).pos()), open.get(i).color());
		return want;
	}

	private static boolean same(Long2IntOpenHashMap cells, int x, int y, int z, int color) {
		return cells.getOrDefault(BlockPos.asLong(x, y, z), -1) == color;
	}
}
