package dev.skyglass.map;

/** The map's small signs (24.12.2026), painted once: white with a dark rim, so that one picture takes every colour and is seen on every ground. */
final class MapSigns {
	private MapSigns() {
	}

	/** Somebody stands there; a warp brings you there. */
	static final int DISC = 0, DIAMOND = 1;
	/** Each sign is so many pixels square; they lie side by side. */
	static final int CELL = 32, COUNT = 2;

	/** All signs, {@code COUNT * CELL} pixels wide (ARGB). */
	static int[] paint() {
		int[] out = new int[COUNT * CELL * CELL];
		for (int y = 0; y < CELL; y++) for (int x = 0; x < COUNT * CELL; x++) {
			float dx = Math.abs(x % CELL + 0.5f - CELL / 2f), dy = Math.abs(y + 0.5f - CELL / 2f);
			// how far it is to the edge of the white and of the rim around it
			float white = x / CELL == DISC ? 10 - (float) Math.hypot(dx, dy) : (13.2f - dx - dy) * 0.7071f, rim = white + 3.4f;
			float in = Math.clamp(white + 0.5f, 0f, 1f), all = Math.clamp(rim + 0.5f, 0f, 1f);
			int l = Math.round(255 * in), a = Math.round(255 * (in + (all - in) * 0.82f));
			out[y * COUNT * CELL + x] = a << 24 | l << 16 | l << 8 | l;
		}
		return out;
	}
}
