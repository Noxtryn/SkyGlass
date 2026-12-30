package dev.skyglass.map;

import dev.skyglass.gui.Glass;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.Arrays;
import java.util.function.LongFunction;
import net.minecraft.world.level.ChunkPos;

/**
 * Paints the real blocks as one sees them looking straight down (24.12.2026): a pixel for each block, its colour the mean of its own top
 * ({@link BlockTops}), with the light coming from the north-west, so roofs, trees and cliffs stand out. From the sky the uppermost block is seen; under a
 * roof the world is cut open below it, and only the cave you are in is there. Pure, tested; it keeps its fields.
 */
final class BlockGround {
	/** So far from what is higher its shadow reaches. */
	private static final int SHADOW = 6;
	/** So far one looks out of a cave. */
	private static final int OUT = 16;
	/** Heights of what is no ground: the sky below an island, and what was never seen. */
	private static final int NONE = -9999, UNSEEN = -10000;
	/** Instead of a floor of a column. */
	private static final int ROCK = -1, SKY = -2;

	private MapGround.Piece piece;
	/** The chunks the piece lies on, from (west, north) on, so many beside each other. */
	private BlockTile[] chunks = {};
	private int west, north, across;
	/** The piece with room for the shadows that fall into it: its first block, and how many there are. */
	private int x0, z0, wide, rows;
	private int[] colour = {}, height = {};
	/** In a cave: which floors of a column belong to it, a bit each. */
	private int[] cave = {};

	/** Takes the chunks a piece lies on out of those that were seen; false when some of them are missing. */
	boolean take(LongFunction<BlockTile> seen, MapGround.Piece p) {
		piece = p;
		x0 = p.x() - SHADOW;
		z0 = p.z() - SHADOW;
		wide = p.wide() + SHADOW;
		rows = p.high() + SHADOW;
		west = x0 >> 4;
		north = z0 >> 4;
		across = (x0 + wide - 1 >> 4) - west + 1;
		int down = (z0 + rows - 1 >> 4) - north + 1;
		if (chunks.length < across * down) chunks = new BlockTile[across * down];
		boolean all = true;
		for (int z = 0, i = 0; z < down; z++) for (int x = 0; x < across; x++, i++) if ((chunks[i] = seen.apply(ChunkPos.pack(west + x, north + z))) == null) all = false;
		return all;
	}

	private BlockTile chunk(int x, int z) {
		return chunks[((z >> 4) - north) * across + (x >> 4) - west];
	}

	/** Which of a chunk's columns a block is in. */
	private static int column(int x, int z) {
		return (z & 15) << 4 | x & 15;
	}

	/** Paints what is known of the piece over {@code out} (ARGB, from left to right and top to bottom); the rest stays as it is. */
	void paint(MapGround.Look look, int[] out) {
		int size = wide * rows, rock = look.rock(), sky = look.around(piece.eye());
		if (colour.length < size) {
			colour = new int[size];
			height = new int[size];
		}
		MapGround.Eye eye = piece.eye();
		int cut = eye == null ? 0 : (int) Math.floor(eye.cut()), y = eye == null ? 0 : (int) Math.floor(eye.y());
		boolean own = eye != null && eye.cave() && explore((int) Math.floor(eye.x()) - x0, (int) Math.floor(eye.z()) - z0, y);
		for (int j = 0, i = 0; j < rows; j++) for (int k = 0; k < wide; k++, i++) {
			BlockTile t = chunk(x0 + k, z0 + j);
			if (t == null) {
				height[i] = UNSEEN;
				continue;
			}
			int c = column(x0 + k, z0 + j), f = eye == null ? t.from[c] < t.from[c + 1] ? t.from[c] : SKY : floor(t, c, cut, y, own ? cave[i] : -1);
			if (f < 0) {
				height[i] = f == ROCK ? cut : NONE;
				colour[i] = f == ROCK ? rock : sky;
				continue;
			}
			height[i] = t.y[f];
			colour[i] = 0xFF000000 | t.rgb[f] & 0xFFFFFF;
			if (eye != null && y - t.y[f] > 8) colour[i] = Glass.lerp(colour[i], rock, Math.min(0.62f, (y - t.y[f] - 8) / 60f)); // far below
		}
		for (int j = SHADOW, o = 0; j < rows; j++) for (int k = SHADOW, i = j * wide + k; k < wide; k++, i++, o++) {
			int h = height[i];
			if (h != UNSEEN) out[o] = h == NONE || colour[i] == rock && h == cut ? colour[i] : light(colour[i], shade(i, h));
		}
		Arrays.fill(chunks, null);
	}

	/** Which floor of a column is seen where the world is cut open; or rock, or only sky. {@code mine}: those that belong to your cave, a bit each. */
	private static int floor(BlockTile t, int c, int cut, int y, int mine) {
		int from = t.from[c], to = t.from[c + 1];
		if (from == to) return SKY;
		for (int i = from; i < to; i++) {
			if (i - from < 32 && (mine >> i - from & 1) == 0) continue;
			if (t.y[i] >= cut || t.roof[i] == BlockTile.SKY && t.y[i] > y + 3) continue; // the ground over your cave is not in it
			return t.roof[i] > y - 2 || y - t.y[i] <= 10 ? i : ROCK; // it reaches up to you, or is not far below
		}
		return ROCK;
	}

	// ------------------------------------------------------------------------------------------------ caves

	/** Finds the cave you are in: from the gap you stand in on to every one beside it that is open to it, and a little way out of it. False when you are in none. */
	private boolean explore(int px, int pz, int y) {
		int size = wide * rows;
		if (cave.length < size) cave = new int[size];
		Arrays.fill(cave, 0, size, 0);
		IntArrayList in = new IntArrayList(4096), out = new IntArrayList(1024); // still to go on from: under a roof, and outside
		for (int d = 0; d < 9 && in.isEmpty(); d++) { // where you are, or, in a door or on an edge, right beside it
			int k = px + (d == 0 ? 0 : (d - 1) % 3 - 1), j = pz + (d == 0 ? 0 : (d - 1) / 3 - 1);
			if (k < 0 || j < 0 || k >= wide || j >= rows) continue;
			BlockTile t = chunk(x0 + k, z0 + j);
			int g = t == null ? -1 : gap(t, column(x0 + k, z0 + j), y);
			if (g < 0 || g > 31) continue;
			cave[j * wide + k] |= 1 << g;
			in.add(j * wide + k);
			in.add(g);
		}
		if (in.isEmpty()) return false;
		for (int step = 0; step <= OUT; step++) {
			IntArrayList from = step == 0 ? in : out, to = step == 0 ? out : new IntArrayList(1024);
			for (int read = 0; read < from.size(); read += 2) {
				int i = from.getInt(read), k = i % wide, j = i / wide;
				BlockTile a = chunk(x0 + k, z0 + j);
				int g = a.from[column(x0 + k, z0 + j)] + from.getInt(read + 1), low = a.y[g], roof = a.roof[g];
				for (int d = 0; d < 4; d++) {
					int nk = k + (d == 0 ? 1 : d == 1 ? -1 : 0), nj = j + (d == 2 ? 1 : d == 3 ? -1 : 0), o = nj * wide + nk;
					if (nk < 0 || nj < 0 || nk >= wide || nj >= rows) continue;
					BlockTile b = chunk(x0 + nk, z0 + nj);
					if (b == null) continue;
					int c = column(x0 + nk, z0 + nj), f = b.from[c], n = Math.min(32, b.from[c + 1] - f);
					for (int h = 0; h < n; h++) {
						if ((cave[o] >> h & 1) != 0 || Math.min(roof, b.roof[f + h]) - Math.max(low, b.y[f + h]) < 3) continue; // two blocks of air lead from one to the other
						boolean sky = b.roof[f + h] == BlockTile.SKY;
						if (step > 0 && !sky) continue; // a house out there
						cave[o] |= 1 << h;
						IntArrayList on = sky ? to : in;
						on.add(o);
						on.add(h);
					}
				}
			}
			out = to;
		}
		return true;
	}

	/** Which gap of a column a height is in, from its uppermost on; -1: none, there are blocks. */
	private static int gap(BlockTile t, int c, int y) {
		for (int i = t.from[c]; i < t.from[c + 1]; i++) if (t.y[i] <= y && t.roof[i] > y) return i - t.from[c];
		return -1;
	}

	/**
	 * How the map looks at where you are: null under the open sky - from above -, else into your cave. A house or a bridge over you is not enough: one is in a
	 * cave when there is next to nothing open around one. {@code was}: how it looked until now; at a cave's mouth it does not change to and fro.
	 */
	static MapGround.Eye eye(LongFunction<BlockTile> seen, double x, double y, double z, MapGround.Eye was) {
		int feet = (int) Math.floor(y + 0.01), covered = 0, open = 0;
		boolean roof = false; // over you
		for (int i = 0; i < 25; i++) {
			double a = Math.PI / 4 * i, r = i == 0 ? 0 : 5 + (i - 1) / 8 * 4;
			int over = over(seen, (int) Math.floor(x + r * Math.cos(a)), (int) Math.floor(z + r * Math.sin(a)), feet + 1);
			if (over == BlockTile.SKY) open++;
			else if (over != NONE) covered++;
			if (i == 0) roof = over != NONE && over != BlockTile.SKY;
		}
		if (was == null ? !roof || open > covered / 4 : open > (roof ? 2 * covered : covered - 1)) return null;
		// as high as most of the cave is around you: a gallery further up does not hide what is under it
		int[] roofs = new int[289];
		int n = 0;
		for (int dz = -24; dz <= 24; dz += 3) for (int dx = -24; dx <= 24; dx += 3) {
			int over = over(seen, (int) Math.floor(x) + dx, (int) Math.floor(z) + dz, feet + 1);
			if (over != NONE && over != BlockTile.SKY) roofs[n++] = over;
		}
		Arrays.sort(roofs, 0, n);
		int cut = n == 0 ? feet + 41 : Math.clamp(roofs[n * 65 / 100], feet + 4, feet + 61);
		return new MapGround.Eye(x, y, z, was != null && Math.abs(was.cut() - cut) <= 4 ? was.cut() : cut);
	}

	/** What lies over somebody whose head is at this height: the roof's height, or SKY - NONE where there is rock, or nobody knows. */
	private static int over(LongFunction<BlockTile> seen, int x, int z, int y) {
		BlockTile t = seen.apply(ChunkPos.pack(x >> 4, z >> 4));
		if (t == null) return NONE;
		int c = column(x, z), g = gap(t, c, y);
		return g >= 0 ? t.roof[t.from[c] + g] : t.from[c] == t.from[c + 1] || y < t.y[t.from[c + 1] - 1] ? NONE : BlockTile.SKY;
	}

	// ------------------------------------------------------------------------------------------------ light

	/** How much light falls on a block: what faces the north-west gets more of it, what lies behind something higher less. */
	private float shade(int i, int h) {
		int n = height[i - wide], w = height[i - 1];
		float up = Math.clamp((n == UNSEEN ? 0 : n == NONE ? 2 : h - n) + (w == UNSEEN ? 0 : w == NONE ? 2 : h - w), -4, 4), f = 1 + (up > 0 ? 0.045f : 0.055f) * up, dark = 0;
		for (int s = 1; s <= SHADOW; s++) {
			float over = height[i - s * (wide + 1)] - h - 1.5f * s;
			if (over > 0) dark = Math.max(dark, Math.min(1, (over + 1) / 3) * (1 - (s - 1) / 7f));
		}
		return f * (1 - 0.26f * dark);
	}

	private static int light(int c, float f) {
		int m = Math.round(f * 256);
		return 0xFF000000 | Math.min(255, (c >> 16 & 0xFF) * m >> 8) << 16 | Math.min(255, (c >> 8 & 0xFF) * m >> 8) << 8 | Math.min(255, (c & 0xFF) * m >> 8);
	}
}
