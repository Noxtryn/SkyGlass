package dev.skyglass.seal;

import net.minecraft.world.phys.Vec3;

/**
 * One flight of a beach ball, from one bounce to the next (27.12.2026): where the server said it was, tick by tick, and what follows from that. Nobody has written
 * down how the ball flies, so nothing is taken for granted: it is a throw that is pulled down and may be slowed, and how strongly is measured in every flight
 * ({@link BallMemory} keeps it for the next one).
 * <p>
 * In each tick {@code v = drag * v - gravity}, sideways {@code v = glide * v}. The place after some ticks is then a straight sum of what is not known - start,
 * speed, gravity - so the best fit through all places seen is solved directly.
 */
final class BallFlight {
	/** When and where the ball comes down to a height, and how far off that may be sideways. */
	record Landing(double tick, Vec3 at, double off) {
	}

	/** So many places in a row are needed before anything is said - or two that are as far apart, once it is known how such a ball is pulled down. */
	static final int ENOUGH = 4;
	/** What the server's rounding does to a place at worst (1/32 of a block, evenly spread). */
	private static final double ROUGH = 0.01;
	private static final int MOST = 240;

	final BallMemory memory;
	private final double[] at = new double[MOST], x = new double[MOST], y = new double[MOST], z = new double[MOST];
	private int n;
	private int start;
	/** The fit: start and speed on each axis, and how strongly it is pulled down. */
	private double x0, vx, y0, vy, z0, vz, pull;
	private double rough = ROUGH;
	private boolean fitted;

	BallFlight(BallMemory memory) {
		this.memory = memory;
	}

	int size() {
		return n;
	}

	boolean known() {
		return fitted;
	}

	void add(int tick, Vec3 p) {
		if (n == 0) start = tick;
		if (n == MOST) return;
		at[n] = tick - start;
		x[n] = p.x;
		y[n] = p.y;
		z[n] = p.z;
		n++;
		fit();
	}

	int lastTick() {
		return start + (int) at[n - 1];
	}

	int firstTick() {
		return start;
	}

	Vec3 last() {
		return new Vec3(x[n - 1], y[n - 1], z[n - 1]);
	}

	Vec3 first() {
		return new Vec3(x[0], y[0], z[0]);
	}

	// ------------------------------------------------------------------------------------------------------- the sums

	/** How far one block per tick has come after {@code k} ticks when each tick leaves {@code d} of it. */
	static double way(double k, double d) {
		return d > 0.9999 ? k : (1 - Math.pow(d, k)) / (1 - d);
	}

	/** How far a pull of one has moved it after {@code k} ticks. */
	static double fall(double k, double d) {
		return d > 0.9999 ? k * (k - 1) / 2 : (k - way(k, d)) / (1 - d);
	}

	private void fit() {
		if (n < 2) return;
		double glide = memory.glide, drag = memory.drag;
		double[] sx = line(x, glide), sz = line(z, glide);
		x0 = sx[0];
		vx = sx[1];
		z0 = sz[0];
		vz = sz[1];
		double[] sy = curve(drag, memory.pull);
		if (sy == null) return;
		y0 = sy[0];
		vy = sy[1];
		pull = sy[2];
		double off = 0;
		for (int i = 0; i < n; i++) {
			double w = way(at[i], glide);
			off += sq(x[i] - x0 - vx * w) + sq(z[i] - z0 - vz * w);
		}
		rough = Math.max(ROUGH, Math.sqrt(off / Math.max(1, 2 * n - 4)));
		fitted = pull > 0 && (n >= ENOUGH || at[n - 1] >= ENOUGH - 1 && memory.pull > 0);
	}

	/** Start and speed of an axis nothing pulls on. */
	private double[] line(double[] v, double d) {
		double w = 0, w2 = 0, s = 0, ws = 0;
		for (int i = 0; i < n; i++) {
			double k = way(at[i], d);
			w += k;
			w2 += k * k;
			s += v[i];
			ws += k * v[i];
		}
		double det = n * w2 - w * w;
		if (det < 1e-9) return new double[] {v[n - 1], 0};
		double speed = (n * ws - w * s) / det;
		return new double[] {(s - speed * w) / n, speed};
	}

	/**
	 * Start, speed and pull of the height. The pull of the flights before counts as if it had been measured to a few percent: at first it decides, later the
	 * places do. Without one it takes a few places more.
	 *
	 * @return null while that is not possible
	 */
	private double[] curve(double d, double expected) {
		boolean told = expected > 0;
		if (!told && n < 6) return null;
		// y = a + b * way - c * fall, and c close to what is expected
		double weight = told ? sq(ROUGH / (0.06 * expected)) : 0;
		double[][] m = new double[3][4];
		for (int i = 0; i < n; i++) {
			double[] r = {1, way(at[i], d), -fall(at[i], d)};
			for (int p = 0; p < 3; p++) {
				for (int q = 0; q < 3; q++) m[p][q] += r[p] * r[q];
				m[p][3] += r[p] * y[i];
			}
		}
		m[2][2] += weight;
		m[2][3] += weight * expected;
		return solve(m);
	}

	private static double[] solve(double[][] m) {
		for (int c = 0; c < 3; c++) {
			int best = c;
			for (int r = c + 1; r < 3; r++) if (Math.abs(m[r][c]) > Math.abs(m[best][c])) best = r;
			double[] swap = m[c];
			m[c] = m[best];
			m[best] = swap;
			if (Math.abs(m[c][c]) < 1e-9) return null;
			for (int r = 0; r < 3; r++) {
				if (r == c) continue;
				double f = m[r][c] / m[c][c];
				for (int q = c; q < 4; q++) m[r][q] -= f * m[c][q];
			}
		}
		return new double[] {m[0][3] / m[0][0], m[1][3] / m[1][1], m[2][3] / m[2][2]};
	}

	private static double sq(double v) {
		return v * v;
	}

	// ------------------------------------------------------------------------------------------------------- answers

	/** Where it is at a tick (of the whole count, not of this flight). */
	Vec3 where(double tick) {
		double k = tick - start, w = way(k, memory.glide);
		return new Vec3(x0 + vx * w, height(k), z0 + vz * w);
	}

	private double height(double k) {
		return y0 + vy * way(k, memory.drag) - pull * fall(k, memory.drag);
	}

	/** How strongly it is pulled down in this flight. */
	double pull() {
		return pull;
	}

	/** Its speed sideways at a tick. */
	Vec3 side(double tick) {
		double f = Math.pow(memory.glide, tick - start);
		return new Vec3(vx * f, 0, vz * f);
	}

	/** Its speed up or down in the last tick seen. */
	double rise() {
		return n < 2 ? 0 : (y[n - 1] - y[n - 2]) / Math.max(1, at[n - 1] - at[n - 2]);
	}

	/** The highest point it reaches. */
	double top() {
		double best = y[0];
		for (int k = 0; k < 400; k++) {
			double h = height(k);
			if (h < best && k > 0) break;
			best = Math.max(best, h);
		}
		return best;
	}

	/**
	 * The first tick at which it is down at {@code level}, counted from the last place seen.
	 *
	 * @return null when that is not known (too few places, or it never gets there)
	 */
	Landing down(double level) {
		if (!fitted) return null;
		int from = (int) at[n - 1];
		double before = height(from);
		if (before <= level && rise() <= 0) return landing(from);
		for (int k = from + 1; k < from + 400; k++) {
			double h = height(k);
			if (h <= level && h < before) return landing(k);
			before = h;
		}
		return null;
	}

	private Landing landing(int k) {
		double glide = memory.glide, w = way(k, glide), middle = 0, spread = 0;
		for (int i = 0; i < n; i++) middle += way(at[i], glide) / n;
		for (int i = 0; i < n; i++) spread += sq(way(at[i], glide) - middle);
		return new Landing(start + k, where(start + k), rough * Math.sqrt(1.0 / n + sq(w - middle) / Math.max(1e-9, spread)));
	}

	// ------------------------------------------------------------------------------------------------------- learning

	/** How badly the places of this flight fit when the ball is slowed like this, up and down. */
	double misfit(double drag) {
		if (n < 8) return 0;
		double[] s = curve(drag, 0);
		if (s == null) return 0;
		double sum = 0;
		for (int i = 0; i < n; i++) sum += sq(y[i] - s[0] - s[1] * way(at[i], drag) + s[2] * fall(at[i], drag));
		return sum;
	}

	/** The same sideways. */
	double sideMisfit(double glide) {
		if (n < 8) return 0;
		double[] a = line(x, glide), b = line(z, glide);
		double sum = 0;
		for (int i = 0; i < n; i++) {
			double w = way(at[i], glide);
			sum += sq(x[i] - a[0] - a[1] * w) + sq(z[i] - b[0] - b[1] * w);
		}
		return sum;
	}

	/** The pull that fits this flight alone, or 0 while it is too short. */
	double ownPull(double drag) {
		if (n < 8) return 0;
		double[] s = curve(drag, 0);
		return s == null ? 0 : s[2];
	}
}
