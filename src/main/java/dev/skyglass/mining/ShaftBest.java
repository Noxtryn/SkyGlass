package dev.skyglass.mining;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.skyglass.SkyGlass;
import dev.skyglass.ai.RouteText.Point;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.nav.RouteLibrary;
import dev.skyglass.nav.RouteLibrary.Saved;
import dev.skyglass.util.Saver;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * A route of your own for every mineshaft, made of your best visit (1.1.2027, asked for): the veins in the order you mined them. It stands in
 * the route library as "Topaz 1 - my best run" and is replaced when you do better; the mineshaft's way uses it when you say so
 * ({@code shaftOwnRoute}). A route you changed or threw away in the library is yours: it is not written over.
 */
public final class ShaftBest {
	private ShaftBest() {
	}

	/** One visit: the blocks you mined, as the first block of each vein and how many it gave. */
	static final class Visit {
		/** A block farther than this from every vein so far begins another one; a vein of fewer blocks was only in the way. */
		static final int APART = 6, VEIN = 4;
		private final List<BlockPos> first = new ArrayList<>();
		private final List<Integer> many = new ArrayList<>();
		int blocks;
		long from, to;

		void mined(BlockPos pos, long now) {
			if (blocks++ == 0) from = now;
			to = now;
			int near = -1;
			double best = APART * APART;
			for (int i = 0; i < first.size(); i++) {
				double d = first.get(i).distSqr(pos);
				if (d <= best) {
					best = d;
					near = i;
				}
			}
			if (near >= 0) many.set(near, many.get(near) + 1);
			else {
				first.add(pos.immutable());
				many.add(1);
			}
		}

		List<BlockPos> veins() {
			List<BlockPos> out = new ArrayList<>();
			for (int i = 0; i < first.size(); i++) if (many.get(i) >= VEIN) out.add(first.get(i));
			return out;
		}

		/** Enough to be a route. */
		boolean whole() {
			return blocks >= 60 && veins().size() >= 6;
		}

		/** Blocks a minute, the search for the next mineshaft in it: a few veins mined fast are not better than a whole mineshaft. */
		double score() {
			return blocks * 60_000.0 / (to - from + SEARCH);
		}
	}

	private static final long SEARCH = 4 * 60_000;

	/** What the route in the library was made of; {@code points}: its waypoints as they were written, to see whether you changed it. */
	record Best(double score, int blocks, int points) {
	}

	private static Visit visit = new Visit();
	private static String layout = "";
	private static Map<String, Best> bests;

	private static Path file() {
		return GlassConfig.dir().resolve("shaft_best.json");
	}

	private static Map<String, Best> bests() {
		if (bests != null) return bests;
		bests = new TreeMap<>();
		if (Files.isRegularFile(file())) try {
			Map<String, Best> read = new Gson().fromJson(Files.readString(file(), StandardCharsets.UTF_8), new TypeToken<Map<String, Best>>() { }.getType());
			if (read != null) read.forEach((k, v) -> {
				if (k != null && v != null) bests.put(k, v);
			});
		} catch (java.io.IOException | RuntimeException e) {
			SkyGlass.LOGGER.warn("SkyGlass: your best mineshaft runs could not be read", e);
		}
		return bests;
	}

	static void entered() {
		visit = new Visit();
		layout = "";
	}

	/** A block of what this mineshaft is mined for broke, and you aimed at it. */
	static void mined(BlockPos pos, long now) {
		String code = ShaftType.current();
		if (code.isEmpty()) return;
		layout = ShaftRoutes.layout(code);
		visit.mined(pos, now);
	}

	static String id(String layout) {
		return "shaft-best-" + layout.toLowerCase(java.util.Locale.ROOT);
	}

	/** Your own route of this mineshaft, empty while there is none. */
	static List<Vec3> route(String layout) {
		Saved s = RouteLibrary.lookup(id(layout));
		return s == null ? List.of() : s.points().stream().map(p -> new Vec3(p.x(), p.y(), p.z())).toList();
	}

	/** Whether a visit takes the place of what is there: {@code there} null for no route, {@code old} null when nobody knows what it was made of. */
	static boolean better(Visit v, Best old, List<Point> there) {
		if (!v.whole()) return false;
		if (there == null) return old == null || v.score() > old.score(); // thrown away: only a better run brings it back
		return old != null && old.points() == there.hashCode() && v.score() > old.score();
	}

	/** You left: the line to show when this was your best run here, else null. */
	static String left() {
		Visit v = visit;
		String l = layout;
		entered();
		if (l.isEmpty()) return null;
		Saved there = RouteLibrary.lookup(id(l));
		if (!better(v, bests().get(l), there == null ? null : there.points())) return null;
		List<Point> points = new ArrayList<>();
		for (BlockPos p : v.veins()) points.add(new Point(p.getX(), p.getY(), p.getZ(), String.valueOf(points.size() + 1), -1));
		String name = ShaftRoutes.name(l);
		int rgb = l.equals("CRYSTAL") ? 0xC56BFF : ShaftType.color(l.substring(0, 4));
		try {
			RouteLibrary.put(new Saved(id(l), name + " - my best run", "Mineshaft", false, 3.5, rgb & 0xFFFFFF, points).withMode("fixed"));
		} catch (IllegalStateException e) {
			SkyGlass.LOGGER.warn("SkyGlass: your best mineshaft run could not be saved", e);
			return null;
		}
		bests().put(l, new Best(v.score(), v.blocks, List.copyOf(points).hashCode()));
		Saver.write(file(), new Gson().toJson(bests()));
		return name + ": your best run is now a route · " + points.size() + " veins";
	}
}
