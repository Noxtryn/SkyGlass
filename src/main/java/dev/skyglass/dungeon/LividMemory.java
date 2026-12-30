package dev.skyglass.dungeon;

import dev.skyglass.dungeon.LividFight.Trait;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;
import net.minecraft.world.phys.Vec3;

/**
 * What SkyGlass learns about Livid from your own runs (26.12.2026; kept in config/skyglass/livid.json). Nobody has written down where the real one stands first, so
 * four rules are tried at once, and after each run every one of them is measured against the place where he really stood. Only a rule that was right in the last
 * runs is shown. The early call and the word for his changes are watched the same way: what was wrong stays silent until it is right again.
 */
final class LividMemory {
	/** Where he stood first in one run. */
	static final class Place {
		String who;
		double x, y, z;

		Place() {
		}

		Place(Trait who, Vec3 at) {
			this.who = who.name();
			x = round(at.x);
			y = round(at.y);
			z = round(at.z);
		}
	}

	private static final int RUNS = 5, PLACES = 40;
	/** So far off a rule may be, in blocks. */
	static final double NEAR = 2.5;

	List<Boolean> early = new ArrayList<>(), change = new ArrayList<>();
	Map<String, List<Double>> rules = new LinkedHashMap<>();
	List<Place> places = new ArrayList<>();

	/** After it was read: nothing in it may be missing. */
	LividMemory tidy() {
		if (early == null) early = new ArrayList<>();
		if (change == null) change = new ArrayList<>();
		if (rules == null) rules = new LinkedHashMap<>();
		if (places == null) places = new ArrayList<>();
		early.removeIf(b -> b == null);
		change.removeIf(b -> b == null);
		rules.values().removeIf(l -> l == null);
		rules.values().forEach(l -> l.removeIf(d -> d == null));
		places.removeIf(p -> p == null || p.who == null);
		return this;
	}

	/** Whether a call may be shown: it was never wrong lately, or has been right twice since. */
	static boolean trusted(List<Boolean> last) {
		int n = last.size();
		return !last.contains(false) || n >= 2 && last.get(n - 1) && last.get(n - 2);
	}

	static void judge(List<Boolean> list, boolean right) {
		list.add(right);
		while (list.size() > RUNS) list.remove(0);
	}

	/**
	 * Where he could stand first, by each rule that has something to say.
	 *
	 * @param middle where he talked, or null
	 * @param shadows where his eight shadows stood first
	 */
	Map<String, Vec3> guesses(Trait who, Vec3 middle, List<Vec3> shadows) {
		Map<String, Vec3> out = new LinkedHashMap<>();
		put(out, "his", between(places.stream().filter(p -> p.who.equals(who.name())).toList()));
		put(out, "always", between(places));
		put(out, "middle", middle);
		put(out, "gap", gap(shadows));
		return out;
	}

	private static void put(Map<String, Vec3> to, String rule, Vec3 at) {
		if (at != null) to.put(rule, at);
	}

	/** The place to show: of the rules that were right in the last runs (two at least) the closest one; null while none has proved itself. */
	Vec3 trusted(Map<String, Vec3> guesses) {
		Vec3 best = null;
		double least = Double.MAX_VALUE;
		for (Map.Entry<String, Vec3> g : guesses.entrySet()) {
			List<Double> off = rules.get(g.getKey());
			if (off == null || off.size() < 2) continue;
			List<Double> last = off.subList(Math.max(0, off.size() - 3), off.size());
			if (last.stream().anyMatch(d -> d > NEAR)) continue;
			double mean = last.stream().mapToDouble(d -> d).average().orElse(9);
			if (mean >= least) continue;
			least = mean;
			best = g.getValue();
		}
		return best;
	}

	/** He stands there: every rule gets its mark, and the place is remembered. */
	void stood(Map<String, Vec3> guesses, Trait who, Vec3 at) {
		guesses.forEach((rule, g) -> {
			List<Double> l = rules.computeIfAbsent(rule, k -> new ArrayList<>());
			l.add(round(BossFights.flat(g, at)));
			while (l.size() > RUNS) l.remove(0);
		});
		places.add(new Place(who, at));
		while (places.size() > PLACES) places.remove(0);
	}

	/** The middle one of some places, each way on its own; null for none. */
	private static Vec3 between(List<Place> l) {
		return l.isEmpty() ? null : new Vec3(median(l, p -> p.x), median(l, p -> p.y), median(l, p -> p.z));
	}

	private static double median(List<Place> l, ToDoubleFunction<Place> of) {
		double[] v = l.stream().mapToDouble(of).sorted().toArray();
		return v[(v.length - 1) / 2];
	}

	/** His shadows stand in a ring: the free place in it, when one gap is clearly wider than the others. */
	static Vec3 gap(List<Vec3> ring) {
		int n = ring.size();
		if (n < 6) return null;
		double x = 0, y = 0, z = 0;
		for (Vec3 p : ring) {
			x += p.x / n;
			y += p.y / n;
			z += p.z / n;
		}
		double cx = x, cz = z, far = ring.stream().mapToDouble(p -> Math.hypot(p.x - cx, p.z - cz)).average().orElse(0);
		double[] a = ring.stream().mapToDouble(p -> Math.atan2(p.z - cz, p.x - cx)).sorted().toArray();
		double wide = 0, second = 0, at = 0;
		for (int i = 0; i < n; i++) {
			double w = (i + 1 < n ? a[i + 1] : a[0] + Math.PI * 2) - a[i];
			if (w > wide) {
				second = wide;
				wide = w;
				at = a[i] + w / 2;
			} else second = Math.max(second, w);
		}
		return far < 3 || wide < second * 1.5 ? null : new Vec3(cx + Math.cos(at) * far, y, cz + Math.sin(at) * far);
	}

	private static double round(double v) {
		return Math.round(v * 10) / 10.0;
	}
}
