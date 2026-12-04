package dev.skyglass.mining;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.Gizmo;
import net.minecraft.gizmos.GizmoPrimitives;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.function.Predicate;

/**
 * Block ESP for the fossils of a Glacite Mineshaft: quartz blocks, bricks, slabs and stairs, light blue, through walls, up to 100 blocks
 * from the player in every direction. The chunks around the player are searched a few columns per tick (a section is only read when its
 * palette has a quartz block in it), the result is turned into faces and edges once per change and drawn with vanilla's gizmos every
 * frame. Blocks that touch are one shape: the border runs only where that shape turns a corner or ends, not between neighbours.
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
	private static volatile Shape shape = Shape.EMPTY;

	/** Faces (4 corners each, 12 floats) and border segments (6 floats each), world coordinates. */
	record Shape(float[] faces, float[] lines, Vec3[] corners, Vec3[] ends) {
		static final Shape EMPTY = new Shape(new float[0], new float[0]);

		/** The points as vectors too, made once with the shape: drawing it every frame allocates nothing (1.56.8). */
		Shape(float[] faces, float[] lines) {
			this(faces, lines, vecs(faces), vecs(lines));
		}

		private static Vec3[] vecs(float[] a) {
			Vec3[] v = new Vec3[a.length / 3];
			for (int i = 0; i < v.length; i++) v[i] = new Vec3(a[i * 3], a[i * 3 + 1], a[i * 3 + 2]);
			return v;
		}
	}

	static void clear() {
		if (!COLUMNS.isEmpty() || shape != Shape.EMPTY) {
			COLUMNS.clear();
			NEXT.clear();
			shape = Shape.EMPTY;
			dirty = false;
		}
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
		shape = build(); // now, not in 150 ms: it is gone with its block
		lastBuild = System.currentTimeMillis();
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
			shape = build();
		}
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

	private static boolean has(LongOpenHashSet cells, int x, int y, int z) {
		return cells.contains(BlockPos.asLong(x, y, z));
	}

	/** Exposed faces and the border segments of the union of all found blocks. */
	private static Shape build() {
		LongOpenHashSet cells = new LongOpenHashSet();
		for (long[] a : COLUMNS.values()) for (long l : a) cells.add(l);
		return shapeOf(cells);
	}

	/** The faces and border segments of a set of blocks (packed positions) - also for the ore ESP (1.56.0); safe on any thread. */
	static Shape shapeOf(LongOpenHashSet cells) {
		if (cells.isEmpty()) return Shape.EMPTY;
		FloatBuf faces = new FloatBuf();
		// unit edges by axis, keyed by their start corner
		LongOpenHashSet[] edges = {new LongOpenHashSet(), new LongOpenHashSet(), new LongOpenHashSet()};
		for (long l : cells) {
			int x = BlockPos.getX(l);
			int y = BlockPos.getY(l);
			int z = BlockPos.getZ(l);
			if (!has(cells, x, y - 1, z)) quad(faces, x, y, z, 0);
			if (!has(cells, x, y + 1, z)) quad(faces, x, y, z, 1);
			if (!has(cells, x, y, z - 1)) quad(faces, x, y, z, 2);
			if (!has(cells, x, y, z + 1)) quad(faces, x, y, z, 3);
			if (!has(cells, x - 1, y, z)) quad(faces, x, y, z, 4);
			if (!has(cells, x + 1, y, z)) quad(faces, x, y, z, 5);
			// the 12 edges of the cell; each is a border only if the four cells around it form a corner
			for (int a = 0; a <= 1; a++) {
				for (int b = 0; b <= 1; b++) {
					consider(cells, edges[0], 0, x, y + a, z + b); // along x
					consider(cells, edges[1], 1, x + a, y, z + b); // along y
					consider(cells, edges[2], 2, x + a, y + b, z); // along z
				}
			}
		}
		FloatBuf lines = new FloatBuf();
		for (int axis = 0; axis < 3; axis++) {
			LongOpenHashSet set = edges[axis];
			for (long k : set) {
				int x = BlockPos.getX(k);
				int y = BlockPos.getY(k);
				int z = BlockPos.getZ(k);
				int px = axis == 0 ? x - 1 : x, py = axis == 1 ? y - 1 : y, pz = axis == 2 ? z - 1 : z;
				if (set.contains(BlockPos.asLong(px, py, pz))) continue; // not the start of a run
				int len = 1;
				while (set.contains(BlockPos.asLong(axis == 0 ? x + len : x, axis == 1 ? y + len : y, axis == 2 ? z + len : z))) len++;
				lines.add(x, y, z);
				lines.add(axis == 0 ? x + len : x, axis == 1 ? y + len : y, axis == 2 ? z + len : z);
			}
		}
		return new Shape(faces.toArray(), lines.toArray());
	}

	/** Adds the unit edge (start corner x, y, z, along {@code axis}) when the four cells around it make a corner (1, 3 or a diagonal pair filled). */
	private static void consider(LongOpenHashSet cells, LongOpenHashSet out, int axis, int x, int y, int z) {
		boolean c00, c01, c10, c11;
		// the four cells around an edge along x are (x, y-1|y, z-1|z); along y: (x-1|x, y, z-1|z); along z: (x-1|x, y-1|y, z)
		switch (axis) {
			case 0 -> {
				c00 = has(cells, x, y - 1, z - 1);
				c01 = has(cells, x, y - 1, z);
				c10 = has(cells, x, y, z - 1);
				c11 = has(cells, x, y, z);
			}
			case 1 -> {
				c00 = has(cells, x - 1, y, z - 1);
				c01 = has(cells, x - 1, y, z);
				c10 = has(cells, x, y, z - 1);
				c11 = has(cells, x, y, z);
			}
			default -> {
				c00 = has(cells, x - 1, y - 1, z);
				c01 = has(cells, x - 1, y, z);
				c10 = has(cells, x, y - 1, z);
				c11 = has(cells, x, y, z);
			}
		}
		int n = (c00 ? 1 : 0) + (c01 ? 1 : 0) + (c10 ? 1 : 0) + (c11 ? 1 : 0);
		boolean corner = n == 1 || n == 3 || (n == 2 && ((c00 && c11) || (c01 && c10)));
		if (corner) out.add(BlockPos.asLong(x, y, z));
	}

	/** One face of the cell (0 down, 1 up, 2 north, 3 south, 4 west, 5 east). */
	private static void quad(FloatBuf f, int x, int y, int z, int dir) {
		int x1 = x + 1, y1 = y + 1, z1 = z + 1;
		switch (dir) {
			case 0 -> f.quad(x, y, z, x1, y, z, x1, y, z1, x, y, z1);
			case 1 -> f.quad(x, y1, z, x, y1, z1, x1, y1, z1, x1, y1, z);
			case 2 -> f.quad(x, y, z, x, y1, z, x1, y1, z, x1, y, z);
			case 3 -> f.quad(x, y, z1, x1, y, z1, x1, y1, z1, x, y1, z1);
			case 4 -> f.quad(x, y, z, x, y, z1, x, y1, z1, x, y1, z);
			default -> f.quad(x1, y, z, x1, y1, z, x1, y1, z1, x1, y, z1);
		}
	}

	/** A growing float array. */
	private static final class FloatBuf {
		float[] a = new float[1024];
		int n;

		void add(float x, float y, float z) {
			if (n + 3 > a.length) a = Arrays.copyOf(a, a.length * 2);
			a[n++] = x;
			a[n++] = y;
			a[n++] = z;
		}

		void quad(float... v) {
			for (int i = 0; i < 12; i += 3) add(v[i], v[i + 1], v[i + 2]);
		}

		float[] toArray() {
			return Arrays.copyOf(a, n);
		}
	}

	/** Adds the shape to this frame's gizmos (through walls); only what is within 100 blocks of the camera in every direction is emitted. */
	static void emit(Vec3 cam, int fill, int stroke, float width) {
		emit(shape, cam, fill, stroke, width, Math.min(RADIUS, dev.skyglass.config.GlassConfig.get().espRange));
	}

	/** Any shape, through walls; only what is within {@code radius} of the camera in every direction. */
	static void emit(Shape s, Vec3 cam, int fill, int stroke, float width, int radius) {
		if (s.faces().length == 0 && s.lines().length == 0) return;
		Gizmos.addGizmo(new ShapeGizmo(s, cam, fill, stroke, width, radius)).setAlwaysOnTop();
	}

	private record ShapeGizmo(Shape s, Vec3 cam, int fill, int stroke, float width, int radius) implements Gizmo {
		@Override
		public void emit(GizmoPrimitives p, float alpha) {
			float[] f = s.faces();
			Vec3[] c = s.corners(), e = s.ends();
			double cx = cam.x, cy = cam.y, cz = cam.z;
			int fc = scaleAlpha(fill, alpha);
			int sc = scaleAlpha(stroke, alpha);
			for (int i = 0; i + 12 <= f.length; i += 12) {
				if (far(f[i], f[i + 1], f[i + 2], cx, cy, cz, radius)) continue;
				int q = i / 3;
				p.addQuad(c[q], c[q + 1], c[q + 2], c[q + 3], fc);
			}
			float[] l = s.lines();
			for (int i = 0; i + 6 <= l.length; i += 6) {
				if (far(l[i], l[i + 1], l[i + 2], cx, cy, cz, radius) && far(l[i + 3], l[i + 4], l[i + 5], cx, cy, cz, radius)) continue;
				p.addLine(e[i / 3], e[i / 3 + 1], sc, width);
			}
		}

		private static boolean far(double x, double y, double z, double cx, double cy, double cz, int r) {
			return Math.abs(x - cx) > r || Math.abs(y - cy) > r || Math.abs(z - cz) > r;
		}

		private static int scaleAlpha(int argb, float a) {
			int al = Math.round(((argb >>> 24) & 255) * a);
			return (al << 24) | (argb & 0xFFFFFF);
		}
	}
}
