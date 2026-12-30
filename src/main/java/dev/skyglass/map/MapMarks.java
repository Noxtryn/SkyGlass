package dev.skyglass.map;

import dev.skyglass.map.MapData.Mark;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToDoubleFunction;

/** What stands on the map around you, and which of it gets its name (24.12.2026). Pure, tested; asked four times a second, not every frame. */
final class MapMarks {
	private MapMarks() {
	}

	/** More names than that are no help any more. */
	static final int NAMES = 4;

	/** A mark and how much it is on your floor (1: on it, 0: on another one). */
	record Dot(Mark mark, float near) {
	}

	private static double away(Mark m, double x, double z) {
		return Math.hypot(m.x() - x, m.z() - z);
	}

	/** The NPCs and the warps within {@code reach} blocks, the nearest last: it lies on top. */
	static List<Dot> around(MapData d, double x, double y, double z, double reach, boolean npcs, boolean warps) {
		return around(d, List.of(), x, y, z, reach, npcs, warps);
	}

	/** The same with your own waypoints among them. */
	static List<Dot> around(MapData d, List<Mark> own, double x, double y, double z, double reach, boolean npcs, boolean warps) {
		List<Dot> out = new ArrayList<>();
		for (Mark m : d.marks) {
			if (m.kind() == MapData.NPC ? !npcs : m.kind() == MapData.WARP ? !warps : true) continue;
			if (away(m, x, z) <= reach) out.add(new Dot(m, MapGround.near(m.y() - y)));
		}
		for (Mark m : own) if (away(m, x, z) <= reach) out.add(new Dot(m, MapGround.near(m.y() - y)));
		out.sort(Comparator.comparingDouble(o -> o.mark().kind() == MapData.GOAL ? 1 : -away(o.mark(), x, z))); // where you are going lies on top of all
		return out;
	}

	/** The areas whose middle is on the map or just beyond its edge: from afar their names say more than those of the NPCs. */
	static List<Mark> areas(MapData d, double x, double z, double reach) {
		return d.marks.stream().filter(m -> m.kind() == MapData.AREA && away(m, x, z) <= reach * 1.2).toList();
	}

	/**
	 * How far from the map's middle something is named that lies {@code at} away from it. An area is large: its name moves inwards until it fits, by the same
	 * length whichever way the map lies, so names that keep apart do so while it turns. The name of an NPC stays with its dot. {@code half}: half a name's
	 * width, {@code tall}: half its height.
	 */
	static double held(Mark m, double at, double half, double tall, double room) {
		return m.kind() == MapData.AREA ? Math.min(at, Math.max(0, room - Math.hypot(half, tall))) : at;
	}

	/**
	 * How far above or below the map's middle a name is written: {@code off} from its place (an NPC's beside the dot) on the side {@code side} (-1 above, 1
	 * below; between them while it changes over), and always clear of the arrow in the middle. {@code half}: half its width, {@code tall}: half its height.
	 */
	static float beside(float px, float py, float half, float tall, float off, float side) {
		float y = py + side * off, clear = Math.clamp((half + 9 - Math.abs(px)) / 3, 0f, 1f) * (5.5f + tall);
		return Math.abs(y) < clear ? side * clear : y;
	}

	/**
	 * Which of them are named: the nearest ones whose name fits into the map, none so close to another that the two could touch - on a map that turns, however
	 * it turns. One that had its name keeps it until another is clearly nearer, so nothing flickers while you walk. {@code scale}: GUI pixels per block,
	 * {@code width}: how wide a name is, {@code tall}: half as high as one, {@code off}: how far from its dot an NPC's name is written, {@code room}: how far
	 * the map reaches from its middle.
	 */
	static List<Mark> names(List<Mark> from, Collection<Mark> had, double x, double z, double scale, double room, boolean turns, double tall, double off, ToDoubleFunction<String> width) {
		List<Mark> by = new ArrayList<>(from), out = new ArrayList<>();
		by.sort(Comparator.comparingDouble(m -> away(m, x, z) * (had.contains(m) ? 0.7 : 1)));
		double[] px = new double[NAMES], pz = new double[NAMES], wide = new double[NAMES];
		for (Mark m : by) {
			double half = width.applyAsDouble(m.name()) / 2, at = away(m, x, z) * scale, in = at == 0 ? 0 : held(m, at, half, tall, room) / at * scale;
			double mx = (m.x() - x) * in, mz = (m.z() - z) * in;
			boolean area = m.kind() == MapData.AREA;
			if (!area && (turns ? at + Math.hypot(half, off + tall) : Math.hypot(Math.abs(mx) + half, Math.abs(mz) + off + tall)) > room) continue;
			if (!turns) mz = beside((float) mx, (float) mz, (float) half, (float) tall, area ? 0 : (float) off, mz > 0 ? 1 : -1); // there it is written, always
			int n = out.size();
			boolean free = true;
			for (int i = 0; i < n && free; i++) {
				double dx = Math.abs(mx - px[i]), dz = Math.abs(mz - pz[i]), both = half + wide[i] + 3;
				free = turns ? Math.hypot(dx, dz) >= both : dx >= both || dz >= 2 * tall + 1;
			}
			if (!free) continue;
			px[n] = mx;
			pz[n] = mz;
			wide[n] = half;
			out.add(m);
			if (n + 1 == NAMES) break;
		}
		return out;
	}
}
