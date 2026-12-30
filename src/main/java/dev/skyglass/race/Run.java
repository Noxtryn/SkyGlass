package dev.skyglass.race;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** One run, ten places a second: when you were where, and which way you looked. Without Minecraft types, so it can be tested. */
final class Run {
	/** Half an hour at ten a second: longer than that is no race. */
	static final int MOST = 18_000;
	private static final int VERSION = 1;
	/** How far off its way you may be and still be measured against it. */
	static final double OFF = 24;

	private int[] t = new int[256];
	private float[] p = new float[1024];
	private int n;

	void add(int ms, double x, double y, double z, float yaw) {
		if (n >= MOST || n > 0 && ms <= t[n - 1]) return;
		if (n == t.length) {
			t = Arrays.copyOf(t, n * 2);
			p = Arrays.copyOf(p, n * 8);
		}
		t[n] = ms;
		p[n * 4] = (float) x;
		p[n * 4 + 1] = (float) y;
		p[n * 4 + 2] = (float) z;
		p[n * 4 + 3] = yaw;
		n++;
	}

	int size() {
		return n;
	}

	/** How long it took. */
	int time() {
		return n == 0 ? 0 : t[n - 1];
	}

	/** Where it was after {@code ms}: x, y, z and the yaw, between two places in proportion. */
	double[] at(double ms) {
		if (n == 0) return null;
		int i = Arrays.binarySearch(t, 0, n, (int) ms);
		if (i < 0) i = -i - 2;
		if (i < 0) i = 0;
		if (i >= n - 1) return new double[] {p[n * 4 - 4], p[n * 4 - 3], p[n * 4 - 2], p[n * 4 - 1]};
		double f = Math.max(0, (ms - t[i]) / (t[i + 1] - t[i]));
		double dx = p[i * 4 + 4] - p[i * 4], dy = p[i * 4 + 5] - p[i * 4 + 1], dz = p[i * 4 + 6] - p[i * 4 + 2];
		if (dx * dx + dy * dy + dz * dz > 64) f = f < 0.5 ? 0 : 1; // a warp: it does not fly there
		float turn = ((p[i * 4 + 7] - p[i * 4 + 3]) % 360 + 540) % 360 - 180;
		return new double[] {p[i * 4] + dx * f, p[i * 4 + 1] + dy * f, p[i * 4 + 2] + dz * f, p[i * 4 + 3] + turn * f};
	}

	/**
	 * When this run came by the place you are at: looked for a little before and a good way after {@code from}, the last answer, so a way that crosses
	 * itself is not mixed up. {@code -1} when you are not on its way.
	 */
	int passed(double x, double y, double z, int from) {
		int a = Arrays.binarySearch(t, 0, n, Math.max(0, from - 2000)), b = Arrays.binarySearch(t, 0, n, from + 12_000);
		if (a < 0) a = -a - 1;
		if (b < 0) b = -b - 1;
		int best = -1;
		double near = OFF * OFF;
		for (int i = a; i < Math.min(n, b); i++) {
			double dx = p[i * 4] - x, dy = p[i * 4 + 1] - y, dz = p[i * 4 + 2] - z, d = dx * dx + dy * dy + dz * dz;
			if (d < near) {
				near = d;
				best = t[i];
			}
		}
		return best;
	}

	void save(Path file) throws IOException {
		Files.createDirectories(file.getParent());
		Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
		try (DataOutputStream o = new DataOutputStream(new GZIPOutputStream(Files.newOutputStream(tmp)))) {
			o.writeInt(VERSION);
			o.writeInt(n);
			for (int i = 0; i < n; i++) {
				o.writeInt(t[i]);
				for (int k = 0; k < 4; k++) o.writeFloat(p[i * 4 + k]);
			}
		}
		Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
	}

	/** {@code null} when there is none or it cannot be read. */
	static Run load(Path file) {
		if (!Files.isRegularFile(file)) return null;
		try (DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(new GZIPInputStream(Files.newInputStream(file))))) {
			int version = in.readInt(), n = in.readInt();
			if (version != VERSION || n < 2 || n > MOST) return null;
			Run r = new Run();
			for (int i = 0; i < n; i++) r.add(in.readInt(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat());
			return r.n < 2 ? null : r;
		} catch (IOException | RuntimeException e) {
			return null;
		}
	}
}
