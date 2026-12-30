package dev.skyglass.replay;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What a session was like: where you were every second step, what came in and what it was worth. Without Minecraft types, so it can be tested. Kept in
 * memory only; after {@value #MOST} steps (eight hours) every other step goes, so a long day costs no more than a short one.
 */
final class Session {
	static final int STEP = 2000, MOST = 14_400;
	/** A drop worth at least this is told on its own. */
	static final double BIG = 100_000;
	/** Standing about: hardly moved and nothing came in for this long. */
	static final int IDLE = 60_000;
	/** The map counts what came in on fields this wide. */
	static final int CELL = 6;

	record Step(int t, String place, float x, float z) {
	}

	record Drop(int t, String place, float x, float z, String id, String name, long n, double value) {
	}

	record Item(String id, String name, long n, double value) {
	}

	/** The field of a place where the most came in. */
	record Spot(float x, float z, double value) {
	}

	final List<Step> steps = new ArrayList<>();
	final List<Drop> drops = new ArrayList<>();
	private final Map<String, double[]> items = new LinkedHashMap<>(); // id -> {count, value}
	private final Map<String, String> names = new HashMap<>();
	private long began, lastStep;
	private int gap = STEP;
	private String lastId = "";
	private long lastN, lastAt;
	double total;
	/** Goes up with every change: what was worked out of it is worked out anew. */
	int version;

	int time(long now) {
		return began == 0 ? 0 : (int) (now - began);
	}

	int length() {
		return steps.isEmpty() ? 0 : steps.getLast().t();
	}

	void step(long now, String place, double x, double z) {
		if (began == 0) began = now;
		if (lastStep != 0 && now - lastStep < gap) return;
		if (lastStep != 0 && now - lastStep > 30 * 60_000L) clear(now); // a new session after a long break
		lastStep = now;
		steps.add(new Step(time(now), place, (float) x, (float) z));
		if (steps.size() > MOST) {
			List<Step> half = new ArrayList<>(MOST / 2);
			for (int i = 0; i < steps.size(); i += 2) half.add(steps.get(i));
			steps.clear();
			steps.addAll(half);
			gap *= 2;
		}
		version++;
	}

	private void clear(long now) {
		steps.clear();
		drops.clear();
		items.clear();
		names.clear();
		total = 0;
		began = now;
		gap = STEP;
	}

	/** Something came in, or below nothing went into something better. The same drop told by two counters in one moment counts once. */
	void gain(long now, String id, String name, long n, double value) {
		if (n == 0 || steps.isEmpty()) return;
		if (id.equals(lastId) && n == lastN && now - lastAt < 60) return;
		lastId = id;
		lastN = n;
		lastAt = now;
		Step s = steps.getLast();
		double[] it = items.computeIfAbsent(id, k -> new double[2]);
		it[0] = Math.max(0, it[0] + n);
		it[1] = Math.max(0, it[1] + value);
		names.putIfAbsent(id, name);
		total = Math.max(0, total + value);
		Drop last = drops.isEmpty() ? null : drops.getLast();
		if (last != null && last.id().equals(id) && last.t() / 5000 == time(now) / 5000 && last.place().equals(s.place()) && last.value() < BIG && Math.abs(value) < BIG)
			drops.set(drops.size() - 1, new Drop(last.t(), last.place(), last.x(), last.z(), id, name, last.n() + n, last.value() + value)); // a sack that fills: one entry for a few seconds
		else drops.add(new Drop(time(now), s.place(), s.x(), s.z(), id, name, n, value));
		version++;
	}

	// ------------------------------------------------------------------------------------------------ worked out

	/** What came in, in {@code n} equal parts of the time. */
	double[] bars(int n) {
		double[] out = new double[n];
		int len = Math.max(1, length() + 1);
		for (Drop d : drops) out[Math.min(n - 1, (int) ((long) d.t() * n / len))] += d.value();
		for (int i = 0; i < n; i++) out[i] = Math.max(0, out[i]);
		return out;
	}

	/** For every part whether you stood about: true when nothing came in around it and you hardly moved. */
	boolean[] idle(int n) {
		boolean[] out = new boolean[n];
		int len = Math.max(1, length() + 1);
		for (int i = 0; i < n; i++) {
			int mid = (int) ((i + 0.5) * len / n);
			out[i] = still(mid);
		}
		return out;
	}

	private boolean still(int t) {
		int a = t - IDLE / 2, b = t + IDLE / 2;
		if (a < 0 || b > length()) return false;
		for (int i = drop(a); i < drops.size() && drops.get(i).t() <= b; i++) if (drops.get(i).value() > 0) return false;
		int from = index(a), to = index(b);
		Step s = steps.get(from);
		for (int i = from; i <= to; i++) {
			Step o = steps.get(i);
			if (!o.place().equals(s.place()) || Math.hypot(o.x() - s.x(), o.z() - s.z()) > 4) return false;
		}
		return true;
	}

	/** The first drop at or after a time. */
	private int drop(int t) {
		int lo = 0, hi = drops.size();
		while (lo < hi) {
			int m = (lo + hi) >>> 1;
			if (drops.get(m).t() < t) lo = m + 1;
			else hi = m;
		}
		return lo;
	}

	/** The step you were at after {@code t} ms. */
	int index(int t) {
		int lo = 0, hi = steps.size() - 1;
		while (lo < hi) {
			int m = (lo + hi + 1) >>> 1;
			if (steps.get(m).t() <= t) lo = m;
			else hi = m - 1;
		}
		return lo;
	}

	/** What had come in by then. */
	double until(int t) {
		double v = 0;
		for (Drop d : drops) {
			if (d.t() > t) break;
			v = Math.max(0, v + d.value());
		}
		return v;
	}

	/** The fields of a place and what came in on them, the best one first. */
	List<Spot> spots(String place) {
		Map<Long, double[]> cells = new HashMap<>();
		for (Drop d : drops) {
			if (!d.place().equals(place)) continue;
			long cx = Math.floorDiv((int) Math.floor(d.x()), CELL), cz = Math.floorDiv((int) Math.floor(d.z()), CELL);
			cells.computeIfAbsent(cx << 32 ^ cz & 0xFFFFFFFFL, k -> new double[] {cx, cz, 0})[2] += d.value();
		}
		List<Spot> out = new ArrayList<>();
		for (double[] c : cells.values()) if (c[2] > 0) out.add(new Spot((float) (c[0] + 0.5) * CELL, (float) (c[1] + 0.5) * CELL, c[2]));
		out.sort((a, b) -> Double.compare(b.value(), a.value()));
		return out;
	}

	List<Item> best(int most) {
		List<Item> out = new ArrayList<>();
		items.forEach((id, v) -> {
			if (v[0] > 0) out.add(new Item(id, names.get(id), Math.round(v[0]), v[1]));
		});
		out.sort((a, b) -> Double.compare(b.value(), a.value()));
		return out.size() > most ? List.copyOf(out.subList(0, most)) : out;
	}
}
