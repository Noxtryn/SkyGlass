package dev.skyglass.events;

/** Camera-space projection without a far plane; edge indicators for targets outside the view. Pure math. */
final class DianaEsp {
	private DianaEsp() {}

	record Point(double x, double y, boolean edge, String arrow) {}

	static Point project(double right, double up, double forward, double fov, int w, int h, double marginX) {
		double focal = h / (2.0 * Math.tan(Math.toRadians(fov) / 2));
		double mx = Math.max(1, w / 2.0 - Math.max(8, marginX));
		double my = Math.max(1, h / 2.0 - 14);
		double x = right * focal / Math.max(0.1, forward);
		double y = -up * focal / Math.max(0.1, forward);
		boolean edge = forward <= 0.1 || Math.abs(x) > mx || Math.abs(y) > my;
		if (edge) {
			// Directly behind: use the bottom edge rather than a misleading center label.
			if (Math.abs(x) + Math.abs(y) < 1e-8) y = my;
			double scale = 1 / Math.max(Math.abs(x) / mx, Math.abs(y) / my);
			x *= scale;
			y *= scale;
		}
		String arrow = Math.abs(x / mx) >= Math.abs(y / my) ? (x < 0 ? "←" : "→") : (y < 0 ? "↑" : "↓");
		return new Point(w / 2.0 + x, h / 2.0 + y, edge, arrow);
	}

	/** Find a nearby free label row. If the screen is completely full, retain the original position. */
	static int freeY(int x, int width, int preferred, int height, java.util.List<int[]> used) {
		int base = Math.max(2, Math.min(height - 12, preferred));
		for (int step = 0; step <= height / 14 + 1; step++) {
			for (int sign : new int[] {1, -1}) {
				int y = base + sign * step * 14;
				if (y < 2 || y > height - 12) continue;
				boolean free = true;
				for (int[] r : used) {
					if (x - 2 < r[2] && x + width + 2 > r[0] && y - 2 < r[3] && y + 10 > r[1]) {
						free = false;
						break;
					}
				}
				if (free) return y;
			}
		}
		return base;
	}

}
