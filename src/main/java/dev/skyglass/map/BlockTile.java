package dev.skyglass.map;

import java.util.Arrays;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;

/**
 * The blocks of one chunk as they are seen from above (24.12.2026): of each of its 256 columns every floor, the uppermost first - how high it lies, how high
 * the roof over it is and what colour it has. So the map can be drawn from the sky as well as inside a cave. It never changes; a chunk that did gets a new one.
 */
final class BlockTile {
	/** The roof of what lies under the open sky. */
	static final short SKY = Short.MAX_VALUE;
	/** Beside a floor's colour: it is no roof for what is below it - the top of a tree, or water. */
	static final int OPEN = 1 << 24;
	/** A lower gap has no floor one could be on. */
	private static final int LOWEST = 2;

	/** Where the floors of a column (x + 16 z) begin; the next one's beginning is its end. */
	final short[] from;
	/** Of each floor: the height of its block, and of the lowest block over it. */
	final short[] y, roof;
	final int[] rgb;

	BlockTile(short[] from, short[] y, short[] roof, int[] rgb) {
		this.from = from;
		this.y = y;
		this.roof = roof;
		this.rgb = rgb;
	}

	boolean same(BlockTile o) {
		return o != null && Arrays.equals(from, o.from) && Arrays.equals(y, o.y) && Arrays.equals(roof, o.roof) && Arrays.equals(rgb, o.rgb);
	}

	/** Only sky, from top to bottom. */
	boolean empty() {
		return y.length == 0;
	}

	/** Reads chunks, one after the other, on one thread. */
	static final class Reader {
		private static final int MOST = 256;

		private final BlockTops tops;
		/** The blocks of a column that are to be seen from the air above them, from above: how high they are and what is over them, the light from them, how much they hide, whether they are leaves or water. */
		private final int[] at = new int[MOST], over = new int[MOST];
		private final float[] r = new float[MOST], g = new float[MOST], b = new float[MOST], cover = new float[MOST];
		private final boolean[] soft = new boolean[MOST];
		private int seen;

		private short[] y = new short[2048], roof = new short[2048];
		private int[] rgb = new int[2048];
		private int n;

		/** The column's tint as last asked for: it is the same all the way down. */
		private BlockTintSource tint;
		private float tintR, tintG, tintB;

		Reader(BlockTops tops) {
			this.tops = tops;
		}

		/** {@code parts}: the chunk from its lowest section up, null where there is only air; {@code low}: the height it begins at; {@code level}: for the biomes' colours. */
		BlockTile read(PalettedContainer<BlockState>[] parts, int low, int cx, int cz, BlockAndTintGetter level) {
			boolean[] solid = new boolean[parts.length];
			int top = -1;
			for (int i = 0; i < parts.length; i++) {
				if (parts[i] != null && !parts[i].maybeHas(s -> !tops.of(s).nothing())) parts[i] = null;
				if (parts[i] == null) continue;
				top = i;
				solid[i] = !parts[i].maybeHas(s -> !tops.of(s).solid());
			}
			short[] from = new short[257];
			n = 0;
			BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
			for (int k = 0; k < 256; k++) {
				from[k] = (short) n;
				seen = 0;
				tint = null;
				int x = k & 15, z = k >> 4, roof = SKY;
				boolean hidden = false;
				for (int i = top; i >= 0; i--) {
					if (parts[i] == null) {
						hidden = false;
						continue;
					}
					if (hidden && solid[i]) { // nothing in it is to be seen
						roof = low + 16 * i;
						continue;
					}
					for (int h = 15; h >= 0; h--) {
						BlockState s = parts[i].get(x, h, z);
						BlockTops.Top t = tops.of(s);
						if (t.nothing()) {
							hidden = false;
							continue;
						}
						int y = low + 16 * i + h;
						if (!hidden && seen < MOST - 1) {
							pos.set(cx * 16 + x, y, cz * 16 + z);
							if (t.water) add(tops.water(), roof, s, pos, level);
							if (t.cover > 0) add(t, roof, s, pos, level);
						}
						hidden = t.solid();
						if (t.cover >= 0.5f && !t.leaves) roof = y; // under a tree one is still outside
					}
				}
				floors();
			}
			from[256] = (short) n;
			return new BlockTile(from, Arrays.copyOf(y, n), Arrays.copyOf(roof, n), Arrays.copyOf(rgb, n));
		}

		private void add(BlockTops.Top t, int roof, BlockState s, BlockPos pos, BlockAndTintGetter level) {
			float tr = 0, tg = 0, tb = 0;
			if (t.tint != null) {
				if (t.tint != tint) {
					int c = t.tint.colorInWorld(s, level, pos);
					tint = t.tint;
					tintR = BlockTops.light(c >> 16);
					tintG = BlockTops.light(c >> 8);
					tintB = BlockTops.light(c);
				}
				tr = t.tr * tintR;
				tg = t.tg * tintG;
				tb = t.tb * tintB;
			}
			float deep = 1;
			if (t.water && t.tint != null && seen > 0 && at[seen - 1] == pos.getY() + 1 && cover[seen - 1] < 0.96f && wet) deep = 0.2f; // under water it only gets darker
			wet = t.water && t.tint != null;
			at[seen] = pos.getY();
			over[seen] = roof;
			r[seen] = (t.r + tr) * deep;
			g[seen] = (t.g + tg) * deep;
			b[seen] = (t.b + tb) * deep;
			cover[seen] = t.cover * deep;
			soft[seen++] = t.leaves || wet;
		}

		/** What was added last is water. */
		private boolean wet;

		/** The floors of a column: what one sees looking down from every gap. */
		private void floors() {
			for (int i = 0; i < seen; i++) {
				if (i == 0 || at[i - 1] - at[i] > LOWEST && over[i] - at[i] > LOWEST) {
					float open = 1, lr = 0, lg = 0, lb = 0;
					int high = Integer.MIN_VALUE;
					boolean free = false;
					for (int k = i; k < seen && open > 0.03f; k++) {
						lr += r[k] * open;
						lg += g[k] * open;
						lb += b[k] * open;
						open *= 1 - cover[k];
						if (high == Integer.MIN_VALUE && open < 0.5f) {
							high = at[k];
							free = soft[k];
						}
					}
					float there = Math.max(1 - open, 0.05f);
					put(high == Integer.MIN_VALUE ? at[i] : high, over[i], BlockTops.rgb(lr / there, lg / there, lb / there) | (free ? OPEN : 0));
				}
			}
		}

		private void put(int high, int over, int colour) {
			if (n == y.length) {
				y = Arrays.copyOf(y, 2 * n);
				roof = Arrays.copyOf(roof, 2 * n);
				rgb = Arrays.copyOf(rgb, 2 * n);
			}
			y[n] = (short) high;
			roof[n] = (short) over;
			rgb[n++] = colour;
		}
	}
}
