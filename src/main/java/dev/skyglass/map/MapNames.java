package dev.skyglass.map;

import dev.skyglass.map.MapData.Mark;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Which names stand on the big map (24.12.2026): as many as there is room for, none over another - the important ones first, and whatever had its name keeps
 * it while one moves the map. Pure, tested.
 */
final class MapNames {
	private MapNames() {
	}

	/** Where a name is written: above its mark, below it, or right on it (an area has no mark). */
	static final int ABOVE = -1, ON = 0, BELOW = 1;
	/** More of them would be a wall of words. */
	private static final int MOST = 90;

	/** How much room a name takes: half its width, half its height, and how far from its mark it is written on a side (upwards that is a negative number). */
	interface Size {
		double half(Mark m);

		double tall(Mark m);

		double off(Mark m, int side);
	}

	/** From how close on the names of a kind are there: so many GUI pixels a block at least. From afar only the large ones: the rest are dots. */
	static double from(int kind) {
		return switch (kind) {
			case MapData.PLACE -> 1.5;
			case MapData.NPC -> 2.1;
			default -> 0;
		};
	}

	/** The order in which they get their names. */
	private static int rank(Mark m, Map<Mark, Integer> had) {
		return 2 * switch (m.kind()) {
			case MapData.GOAL -> 0;
			case MapData.OWN -> 1;
			case MapData.AREA -> 2;
			case MapData.WARP -> 3;
			case MapData.PLACE -> 4;
			default -> 5;
		} + (had.containsKey(m) ? 0 : 1);
	}

	/**
	 * The marks that are named, and on which side of them. {@code had}: those that were until now. {@code w} and {@code h}: how large the window is; what lies
	 * a little beyond its edge counts as well, so nothing changes when it comes in.
	 */
	static Map<Mark, Integer> pick(Collection<Mark> from, Map<Mark, Integer> had, MapView v, double w, double h, Size size) {
		Mark[] by = from.stream().filter(m -> v.per <= 1 / Math.max(1e-6, from(m.kind()))
				&& Math.abs(v.px(m.x())) < w / 2 + 70 && Math.abs(v.py(m.z())) < h / 2 + 20).toArray(Mark[]::new);
		Arrays.sort(by, java.util.Comparator.comparingInt(m -> rank(m, had)));
		Map<Mark, Integer> out = new LinkedHashMap<>();
		double[] box = new double[4 * MOST];
		for (Mark m : by) {
			double x = v.px(m.x()), y = v.py(m.z()), half = size.half(m), tall = size.tall(m);
			int n = 4 * out.size(), side = m.kind() == MapData.AREA ? ON : had.getOrDefault(m, ABOVE);
			for (int go = 0; go < 2; go++, side = -side) {
				double at = y + size.off(m, side);
				boolean free = true;
				for (int i = 0; i < n && free; i += 4) free = Math.abs(x - box[i]) >= half + box[i + 1] + 2.5 || Math.abs(at - box[i + 2]) >= tall + box[i + 3] + 0.5;
				if (free) {
					box[n] = x;
					box[n + 1] = half;
					box[n + 2] = at;
					box[n + 3] = tall;
					out.put(m, side);
					break;
				}
				if (side == ON) break;
			}
			if (out.size() == MOST) break;
		}
		return out;
	}
}
