package dev.skyglass.map;

/** The map's small signs (24.12.2026), painted once: white with a dark rim, so that one picture takes every colour and is seen on every ground. */
final class MapSigns {
	private MapSigns() {
	}

	/** Somebody stands there; a warp brings you there; a smaller place; a waypoint of yours (its tip is the spot); where you are going. */
	static final int DISC = 0, DIAMOND = 1, SQUARE = 2, PIN = 3, GOAL = 4;
	/** Each sign is so many pixels square; they lie side by side. */
	static final int CELL = 32, COUNT = 5;
	/** So far down its cell a pin's tip is (0..1): that is the spot it marks. */
	static final float TIP = 26.5f / CELL;

	/** The sign of a kind of mark. */
	static int of(int kind) {
		return switch (kind) {
			case MapData.WARP -> DIAMOND;
			case MapData.PLACE -> SQUARE;
			case MapData.OWN -> PIN;
			case MapData.GOAL -> GOAL;
			default -> DISC;
		};
	}

	/** All signs, {@code COUNT * CELL} pixels wide (ARGB). */
	static int[] paint() {
		int[] out = new int[COUNT * CELL * CELL];
		for (int y = 0; y < CELL; y++) for (int x = 0; x < COUNT * CELL; x++) {
			float dx = Math.abs(x % CELL + 0.5f - CELL / 2f), y0 = y + 0.5f - CELL / 2f, dy = Math.abs(y0), off = (float) Math.hypot(dx, dy);
			// how far it is to the edge of the white and of the rim around it
			float white, rim;
			switch (x / CELL) {
				case DISC -> rim = (white = 10 - off) + 3.4f;
				case DIAMOND -> rim = (white = (11.4f - dx - dy) * 0.7071f) + 3;
				case SQUARE -> rim = (white = 3 - (float) Math.hypot(Math.max(dx - 5.5f, 0), Math.max(dy - 5.5f, 0)) - Math.min(Math.max(dx - 5.5f, dy - 5.5f), 0)) + 3.4f;
				case PIN -> {
					float r = 8, tip = 15, cy = y0 + 4.5f, sin = r / tip, cos = (float) Math.sqrt(1 - sin * sin); // a round head, and from it two straight lines to the tip
					float at = (float) Math.hypot(dx, cy), out1 = cy * cos > dx * sin ? r - (dx * cos + cy * sin) : r - at;
					rim = out1 + 2.6f;
					white = Math.min(out1, at - 3.1f); // with a hole in the head
				}
				default -> {
					white = Math.max(2.5f - Math.abs(off - 9.6f), 4.2f - off); // a ring and what it is around
					rim = 15.2f - off;
				}
			}
			float in = Math.clamp(white + 0.5f, 0f, 1f), all = Math.clamp(rim + 0.5f, 0f, 1f);
			int l = Math.round(255 * in), a = Math.round(255 * (in + (all - in) * 0.82f));
			out[y * COUNT * CELL + x] = a << 24 | l << 16 | l << 8 | l;
		}
		return out;
	}
}
