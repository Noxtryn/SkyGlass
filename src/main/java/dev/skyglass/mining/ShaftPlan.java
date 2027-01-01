package dev.skyglass.mining;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.ToLongFunction;
import net.minecraft.world.phys.Vec3;

/**
 * What a visit to a Glacite Mineshaft is worth and in which order it is walked (1.1.2027, asked for) - the decisions, without the game:
 * <ul>
 * <li><b>Money</b>: a gem only Breaking Power 9 mines (Aquamarine, Citrine, Jasper, Onyx, Peridot - their crystal mineshafts too) and at
 * least two corpses you can open. Then every mob and corpse, the gems, and out when it gets too cold.</li>
 * <li><b>Grind</b>: the gemstone you chose as your main one, for an Ironman's progress: the same visit, whatever it pays and however many corpses.</li>
 * <li><b>No money</b>: everything else. The corpses, the mobs that are on the way, and out.</li>
 * </ul>
 */
final class ShaftPlan {
	private ShaftPlan() {
	}

	static final int CORPSES = 2;
	private static final Set<String> HARD = Set.of("AQUA", "CITR", "JASP", "ONYX", "PERI");

	/** Whether the gems of this mineshaft ("ONYX_2", "PERI_C") need Breaking Power 9. */
	static boolean hard(String code) {
		return code.length() > 4 && HARD.contains(code.substring(0, 4));
	}

	/** {@code openable}: the corpses you can open. */
	static boolean money(String code, int openable) {
		return hard(code) && openable >= CORPSES;
	}

	/** What to choose a main one from, by its mineshaft's code: the gemstones and the two metals. */
	static final List<String> GEMS = List.of("AMBE", "AMET", "AQUA", "CITR", "JADE", "JASP", "ONYX", "OPAL", "PERI", "RUBY", "SAPP", "TOPA", "TUNG", "UMBE");

	/** Whether this mineshaft ("TOPA_1", "TOPA_C") is one of your main gemstone ("TOPA"; empty: none chosen). */
	static boolean main(String code, String gem) {
		return gem != null && GEMS.contains(gem) && code.length() > 4 && (code.startsWith(gem) || gem.equals("SAPP") && code.startsWith("SAPH"));
	}

	/**
	 * How many corpses you can open: the lines of the tab list's "Frozen Corpses" widget, one per corpse, and how many of a key you have
	 * (by its id, negative: not known yet, then they count). -1 when no line is about a corpse.
	 */
	static int openable(List<String> lines, ToLongFunction<String> keys) {
		Map<String, Integer> closed = new HashMap<>();
		boolean any = false;
		for (String line : lines) {
			String t = line.strip().toUpperCase(Locale.ROOT);
			int colon = t.indexOf(':');
			if (colon <= 0 || !t.contains("LOOTED")) continue;
			any = true;
			if (t.contains("NOT LOOTED")) closed.merge(t.substring(0, colon).strip(), 1, Integer::sum);
		}
		if (!any) return -1;
		int n = 0;
		for (Map.Entry<String, Integer> e : closed.entrySet()) {
			String key = key(e.getKey());
			long have = key == null ? -1 : keys.applyAsLong(key);
			n += have < 0 ? e.getValue() : (int) Math.min(have, e.getValue());
		}
		return n;
	}

	/** The key a corpse of this kind ("UMBER") needs; null for a Lapis corpse. */
	static String key(String kind) {
		return switch (kind) {
			case "LAPIS" -> null;
			case "TUNGSTEN" -> "TUNGSTEN_KEY";
			case "UMBER" -> "UMBER_KEY";
			default -> "SKELETON_KEY";
		};
	}

	/** The line under the mineshaft's name. */
	static String corpses(int openable) {
		return openable < 0 ? "CORPSES NOT IN THE TAB LIST" : openable == 0 ? "NO CORPSE TO OPEN" : openable == 1 ? "1 CORPSE TO OPEN" : openable + " CORPSES TO OPEN";
	}

	/** The route turned so that it begins at the point nearest to you: the same points in the same order, once round. */
	static List<Vec3> from(List<Vec3> route, Vec3 me) {
		int near = 0;
		for (int i = 1; i < route.size(); i++) if (route.get(i).distanceToSqr(me) < route.get(near).distanceToSqr(me)) near = i;
		List<Vec3> out = new ArrayList<>(route.subList(near, route.size()));
		out.addAll(route.subList(0, near));
		return out;
	}

	// ------------------------------------------------------------------------------------------------ mobs

	/** Mobs that stand together belong to one stop: each at most this far from the next one. */
	private static final double TOGETHER = 7, LEVEL = 4;

	/** The mobs as groups (the indices of each), the largest first. */
	static List<List<Integer>> groups(List<Vec3> mobs) {
		List<List<Integer>> out = new ArrayList<>();
		boolean[] taken = new boolean[mobs.size()];
		for (int i = 0; i < taken.length; i++) {
			if (taken[i]) continue;
			taken[i] = true;
			List<Integer> group = new ArrayList<>(List.of(i));
			for (int k = 0; k < group.size(); k++) {
				Vec3 a = mobs.get(group.get(k));
				for (int j = 0; j < taken.length; j++) {
					Vec3 b = mobs.get(j);
					if (taken[j] || Math.abs(a.y - b.y) > LEVEL || a.distanceToSqr(b) > TOGETHER * TOGETHER) continue;
					taken[j] = true;
					group.add(j);
				}
			}
			out.add(group);
		}
		out.sort((a, b) -> b.size() - a.size());
		return out;
	}

	/** Where to walk for a group: to the one of them that stands closest to their middle - a place one can stand on. */
	static Vec3 middle(List<Vec3> group) {
		Vec3 sum = Vec3.ZERO;
		for (Vec3 v : group) sum = sum.add(v);
		Vec3 mid = sum.scale(1.0 / group.size()), best = group.getFirst();
		for (Vec3 v : group) if (v.distanceToSqr(mid) < best.distanceToSqr(mid)) best = v;
		return best;
	}

	// ------------------------------------------------------------------------------------------------ the order

	/** A detour for mobs that still counts as on the way, in blocks, when they need not all die. */
	static final double ON_THE_WAY = 16;

	/**
	 * The order of a visit: the shortest walk over all corpses that ends at {@code end}, and every group of mobs where it costs the least
	 * detour. Indices: the corpses from 0, the groups after them. {@code all}: every group; else only those on the way.
	 */
	static List<Integer> order(Vec3 me, List<Vec3> corpses, List<Vec3> mobs, Vec3 end, boolean all) {
		List<Integer> out = new ArrayList<>();
		List<Integer> left = new ArrayList<>();
		for (int i = 0; i < corpses.size(); i++) left.add(i);
		Vec3 at = me;
		while (!left.isEmpty()) {
			List<Vec3> open = new ArrayList<>();
			for (int i : left) open.add(corpses.get(i));
			int next = left.remove(ShaftRun.first(at, open, end));
			out.add(next);
			at = corpses.get(next);
		}
		int n = corpses.size();
		for (int g = 0; g < mobs.size(); g++) {
			Vec3 m = mobs.get(g);
			int best = 0;
			double least = Double.MAX_VALUE;
			for (int i = 0; i <= out.size(); i++) {
				Vec3 a = i == 0 ? me : place(out.get(i - 1), corpses, mobs), b = i < out.size() ? place(out.get(i), corpses, mobs) : end;
				double more = b == null ? a.distanceTo(m) : a.distanceTo(m) + m.distanceTo(b) - a.distanceTo(b);
				if (more < least) {
					least = more;
					best = i;
				}
			}
			if (all || least <= ON_THE_WAY) out.add(best, n + g);
		}
		return out;
	}

	private static Vec3 place(int i, List<Vec3> corpses, List<Vec3> mobs) {
		return i < corpses.size() ? corpses.get(i) : mobs.get(i - corpses.size());
	}
}
