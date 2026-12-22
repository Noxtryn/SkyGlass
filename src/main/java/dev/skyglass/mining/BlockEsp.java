package dev.skyglass.mining;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;

import java.util.Arrays;
import java.util.function.Predicate;

/**
 * Block ESP for the fossils of a Glacite Mineshaft: quartz blocks, bricks, slabs and stairs, light blue, through walls. The chunks around
 * the player are searched a few columns per tick (a section is only read when its palette has a quartz block in it). Since 6.0 they glow
 * with one contour like the commission guide's blocks ({@link BlockGlow}) instead of being drawn as boxes.
 */
public final class BlockEsp {
	private BlockEsp() {
	}

	static final int RADIUS = 100;
	private static final int COLUMNS_PER_TICK = 48;
	static final int FILL = 0x7FDBFF; // light blue

	private static final Predicate<BlockState> FOSSIL = s -> s.is(Blocks.QUARTZ_BLOCK) || s.is(Blocks.QUARTZ_BRICKS) || s.is(Blocks.QUARTZ_SLAB) || s.is(Blocks.QUARTZ_STAIRS);

	/** chunk column (x, z packed) -> block positions found in it */
	private static final Long2ObjectOpenHashMap<long[]> COLUMNS = new Long2ObjectOpenHashMap<>();
	/** column -> game tick at which a column that has fossils in it is looked at again (a big quartz section is 4096 blocks to read) */
	private static final it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap NEXT = new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap();
	private static int tickNo;
	private static int cursor;
	private static boolean dirty;
	private static long lastBuild;
	/** The most fossil blocks outlined at a time, and how often the choice is made again while you walk (ticks). */
	private static final int MAX = 400, EVERY = 10;

	static void clear() {
		if (!COLUMNS.isEmpty()) {
			COLUMNS.clear();
			NEXT.clear();
			dirty = false;
		}
		BlockGlow.clear("fossils");
	}

	/**
	 * A block changed on the client (mined, placed, or the server said so): a fossil block that is no longer one leaves the shape at once,
	 * not only when its column is looked at again.
	 */
	public static void changed(BlockPos pos, BlockState now) {
		if (COLUMNS.isEmpty() || FOSSIL.test(now)) return;
		long key = colKey(pos.getX() >> 4, pos.getZ() >> 4);
		long[] arr = COLUMNS.get(key);
		if (arr == null) return;
		long p = pos.asLong();
		int at = -1;
		for (int i = 0; i < arr.length; i++) {
			if (arr[i] == p) {
				at = i;
				break;
			}
		}
		if (at < 0) return;
		long[] less = new long[arr.length - 1];
		System.arraycopy(arr, 0, less, 0, at);
		System.arraycopy(arr, at + 1, less, at, arr.length - at - 1);
		if (less.length == 0) COLUMNS.remove(key);
		else COLUMNS.put(key, less);
		dirty = true; // its own outline is gone with the block (BlockGlow.stale); the ones behind it come with the next tick
	}

	private static long colKey(int cx, int cz) {
		return ((long) cx << 32) | (cz & 0xFFFFFFFFL);
	}

	static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level == null || mc.player == null) return;
		tickNo++;
		int pcx = mc.player.getBlockX() >> 4;
		int pcz = mc.player.getBlockZ() >> 4;
		int r = (RADIUS >> 4) + 1;
		int side = r * 2 + 1;
		int total = side * side;
		int py = mc.player.getBlockY();
		for (int n = 0; n < COLUMNS_PER_TICK; n++) {
			int i = cursor++ % total;
			int cx = pcx - r + i % side;
			int cz = pcz - r + i / side;
			scanColumn(level, cx, cz, py);
		}
		// forget what is out of reach (the player walked away) and what was unloaded
		if (cursor % total == 0) {
			var it = COLUMNS.long2ObjectEntrySet().iterator();
			while (it.hasNext()) {
				long k = it.next().getLongKey();
				int cx = (int) (k >> 32);
				int cz = (int) k;
				if (Math.abs(cx - pcx) > r + 1 || Math.abs(cz - pcz) > r + 1) {
					it.remove();
					NEXT.remove(k);
					dirty = true;
				}
			}
		}
		long now = System.currentTimeMillis();
		if (dirty && now - lastBuild > 150) {
			dirty = false;
			lastBuild = now;
			outline(mc);
		} else if (tickNo % EVERY == 0) outline(mc);
	}

	private static void scanColumn(ClientLevel level, int cx, int cz, int py) {
		long key = colKey(cx, cz);
		if (COLUMNS.containsKey(key) && tickNo < NEXT.get(key)) return;
		net.minecraft.world.level.chunk.ChunkAccess chunk = level.getChunk(cx, cz, ChunkStatus.FULL, false);
		if (chunk == null) {
			if (COLUMNS.remove(key) != null) dirty = true;
			return;
		}
		LevelChunkSection[] sections = chunk.getSections();
		int minSection = level.getMinSectionY();
		LongArrayList found = null;
		for (int si = 0; si < sections.length; si++) {
			LevelChunkSection sec = sections[si];
			if (sec == null || sec.hasOnlyAir() || !sec.maybeHas(FOSSIL)) continue;
			int y0 = (minSection + si) << 4;
			if (y0 + 15 < py - RADIUS || y0 > py + RADIUS) continue;
			for (int y = 0; y < 16; y++) {
				for (int z = 0; z < 16; z++) {
					for (int x = 0; x < 16; x++) {
						if (FOSSIL.test(sec.getBlockState(x, y, z))) {
							if (found == null) found = new LongArrayList();
							found.add(BlockPos.asLong((cx << 4) + x, y0 + y, (cz << 4) + z));
						}
					}
				}
			}
		}
		long[] old = COLUMNS.get(key);
		if (found == null) {
			if (old != null) {
				COLUMNS.remove(key);
				dirty = true;
			}
			return;
		}
		NEXT.put(key, tickNo + 40);
		long[] arr = found.toLongArray();
		if (old == null || !Arrays.equals(old, arr)) {
			COLUMNS.put(key, arr);
			dirty = true;
		}
	}

	private static void outline(Minecraft mc) {
		if (COLUMNS.isEmpty()) {
			BlockGlow.clear("fossils");
			return;
		}
		it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap cells = new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap();
		for (long[] a : COLUMNS.values()) for (long l : a) cells.put(l, FILL);
		int range = Math.min(RADIUS, dev.skyglass.config.GlassConfig.get().espRange);
		BlockGlow.show("fossils", BlockOutline.pick(cells, mc.player.getX(), mc.player.getEyeY(), mc.player.getZ(), range, MAX));
	}
}
