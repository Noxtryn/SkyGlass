package dev.skyglass.world;

import java.util.function.BiConsumer;
import java.util.function.Predicate;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * Finds blocks of a kind around a point without looking at every block: a chunk section (16 x 16 x 16) whose palette does not hold the kind
 * at all is skipped whole, which is nearly all of them - tens of thousands of block lookups become a few hundred.
 */
public final class BlockScan {
	private BlockScan() {
	}

	/** Calls {@code out} for each block within {@code r} blocks sideways and {@code down} / {@code up} blocks of {@code c} that is wanted, at most {@code max}. */
	public static void around(ClientLevel level, BlockPos c, int r, int down, int up, Predicate<BlockState> want, BiConsumer<BlockPos, BlockState> out, int max) {
		int found = 0;
		int minX = c.getX() - r, maxX = c.getX() + r, minZ = c.getZ() - r, maxZ = c.getZ() + r, minY = c.getY() - down, maxY = c.getY() + up;
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
			for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
				ChunkAccess ch = level.getChunk(cx, cz, ChunkStatus.FULL, false);
				if (ch == null) continue;
				LevelChunkSection[] secs = ch.getSections();
				for (int si = 0; si < secs.length; si++) {
					int y0 = (level.getMinSectionY() + si) << 4;
					if (y0 + 15 < minY || y0 > maxY) continue;
					LevelChunkSection sec = secs[si];
					if (sec == null || sec.hasOnlyAir() || !sec.maybeHas(want)) continue;
					for (int y = Math.max(0, minY - y0); y <= Math.min(15, maxY - y0); y++) {
						for (int z = Math.max(0, minZ - (cz << 4)); z <= Math.min(15, maxZ - (cz << 4)); z++) {
							for (int x = Math.max(0, minX - (cx << 4)); x <= Math.min(15, maxX - (cx << 4)); x++) {
								BlockState s = sec.getBlockState(x, y, z);
								if (!want.test(s)) continue;
								out.accept(p.set((cx << 4) + x, y0 + y, (cz << 4) + z).immutable(), s);
								if (++found >= max) return;
							}
						}
					}
				}
			}
		}
	}
}
