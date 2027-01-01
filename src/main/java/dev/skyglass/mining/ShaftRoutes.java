package dev.skyglass.mining;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.ai.RouteText.Point;
import dev.skyglass.nav.RouteLibrary.Saved;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.world.phys.Vec3;

/**
 * The gem route of every Glacite Mineshaft that has gems, and the places a corpse can lie in each (1.1.2027, data/shaft_routes.json: from
 * Shaft Helper, MIT, and ShaftUtils' CC0 list). A mineshaft of one code is always built the same, at the same coordinates; all crystal
 * mineshafts share one layout.
 */
public final class ShaftRoutes {
	private ShaftRoutes() {
	}

	/** What a route of this list has as its catalog id, before the code. */
	public static final String SOURCE = "shaft:";
	public static final String AUTHOR = "Shaft Helper";
	private static Map<String, List<Vec3>> routes, corpses;
	private static List<String> builtIn = List.of();

	private static synchronized void load() {
		if (routes != null) return;
		Map<String, List<Vec3>> r = Map.of(), c = Map.of();
		try (var in = ShaftRoutes.class.getResourceAsStream("/assets/skyglass/data/shaft_routes.json")) {
			JsonObject o = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
			r = read(o.getAsJsonObject("routes"));
			c = read(o.getAsJsonObject("corpses"));
		} catch (IOException | RuntimeException e) {
			dev.skyglass.SkyGlass.LOGGER.warn("SkyGlass: the mineshaft routes could not be read", e);
		}
		corpses = c;
		builtIn = List.copyOf(r.keySet());
		routes = r;
	}

	/** Once, as the game starts. */
	static synchronized void readOwn() {
		load();
		routes = own(routes, dev.skyglass.config.GlassConfig.dir().resolve("shaft_routes.json"));
	}

	/** Routes of your own for a mineshaft (config/skyglass/shaft_routes.json, in the form of the built-in file): they stand in for those, or add one where there is none. */
	static Map<String, List<Vec3>> own(Map<String, List<Vec3>> with, java.nio.file.Path file) {
		if (!java.nio.file.Files.isRegularFile(file)) return with;
		try {
			Map<String, List<Vec3>> out = new LinkedHashMap<>(with);
			read(JsonParser.parseString(java.nio.file.Files.readString(file)).getAsJsonObject().getAsJsonObject("routes")).forEach((k, v) -> {
				if (!v.isEmpty() && v.size() <= 600) out.put(k, v);
			});
			return out;
		} catch (IOException | RuntimeException e) {
			dev.skyglass.SkyGlass.LOGGER.warn("SkyGlass: your own mineshaft routes could not be read", e);
			return with;
		}
	}

	private static Map<String, List<Vec3>> read(JsonObject o) {
		Map<String, List<Vec3>> out = new LinkedHashMap<>();
		for (var e : o.entrySet()) {
			List<Vec3> l = new ArrayList<>();
			for (var p : e.getValue().getAsJsonArray()) {
				var a = p.getAsJsonArray();
				l.add(new Vec3(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt()));
			}
			out.put(e.getKey(), List.copyOf(l));
		}
		return out;
	}

	/** The layout of a code of the scoreboard: "ONYX_2" itself, "CRYSTAL" for every "_C". */
	static String layout(String code) {
		if (code.endsWith("_C")) return "CRYSTAL";
		return code.replace("SAPH", "SAPP");
	}

	/** The gem route's blocks, empty where the mineshaft has no gems. */
	static List<Vec3> route(String code) {
		load();
		return routes.getOrDefault(layout(code), List.of());
	}

	/** What a visit follows: the route of your best run when you chose it and have one, else the given one. */
	static List<Vec3> way(String code) {
		List<Vec3> own = dev.skyglass.config.GlassConfig.get().shaftOwnRoute ? ShaftBest.route(layout(code)) : List.of();
		return own.isEmpty() ? route(code) : own;
	}

	/** The places a corpse can lie in this mineshaft. */
	static List<Vec3> corpses(String code) {
		load();
		return corpses.getOrDefault(layout(code), List.of());
	}

	/** Every layout whose route comes with the mod, as the data lists them. */
	public static List<String> layouts() {
		load();
		return builtIn;
	}

	/** "Onyx 2", "Crystal (every gem)". */
	public static String name(String layout) {
		if (layout.equals("CRYSTAL")) return "Crystal (every gem)";
		return ShaftType.name(layout.substring(0, 4)) + " " + layout.charAt(layout.length() - 1);
	}

	public static int points(String layout) {
		return route(layout).size();
	}

	/** The route as the library keeps it: a round through the whole mineshaft, in the order its author walks it. */
	public static Saved saved(String layout) {
		return make(SOURCE + layout.toLowerCase(Locale.ROOT), name(layout) + " mineshaft", layout, route(layout), true);
	}

	/** The same route as the visit follows it: it begins at the vein nearest to you, goes round once and ends before that one. */
	static Saved from(String code, Vec3 me) {
		String layout = layout(code);
		return make(SOURCE + "visit", ShaftType.title(code.substring(0, 4), code.charAt(code.length() - 1)) + (code.startsWith("UMBE") || code.startsWith("TUNG") ? " veins" : " gems"), layout, ShaftPlan.from(way(code), me), false);
	}

	private static Saved make(String id, String name, String layout, List<Vec3> at, boolean loop) {
		List<Point> points = new ArrayList<>(at.size());
		for (int i = 0; i < at.size(); i++) points.add(new Point((int) at.get(i).x, (int) at.get(i).y, (int) at.get(i).z, String.valueOf(i + 1), -1));
		int rgb = layout.equals("CRYSTAL") ? 0xC56BFF : ShaftType.color(layout.substring(0, 4));
		return new Saved(id, name, "Mineshaft", loop, 3.5, rgb & 0xFFFFFF, points).withOrigin(SOURCE + layout, AUTHOR, 1).withMode("fixed");
	}
}
