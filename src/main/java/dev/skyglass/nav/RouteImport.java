package dev.skyglass.nav;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.ai.RouteText;
import dev.skyglass.ai.RouteText.Point;
import dev.skyglass.nav.RouteLibrary.Saved;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

public final class RouteImport {
	private static final int LIMIT = 2_000_000;
	/** More than a route you build yourself holds: the long coal routes of the catalog have a thousand. */
	private static final int MOST = 1000;
	private RouteImport() { }

	public static List<Saved> read(String input, String fallbackIsland) {
		if (input == null || input.isBlank() || input.length() > LIMIT) throw invalid();
		String text = input.strip();
		List<Saved> routes = new ArrayList<>();
		try {
			boolean brotli = text.startsWith("<Skytils-Waypoint-Data>(V2):");
			if (brotli || text.startsWith("SKYSOFT:") || text.startsWith("<Skytils-Waypoint-Data>(V1):")) {
				byte[] compressed = decode(text.substring(text.indexOf(':') + 1));
				var raw = new ByteArrayInputStream(compressed);
				try (var stream = brotli ? new org.brotli.dec.BrotliInputStream(raw) : new GZIPInputStream(raw)) {
					byte[] data = stream.readNBytes(LIMIT + 1);
					if (data.length > LIMIT) throw invalid();
					text = new String(data, StandardCharsets.UTF_8);
				}
			} else if (text.matches("[A-Za-z0-9_+/=\\-]{20,}")) {
				byte[] data = decode(text);
				if (data[0] == 1) return soopy(data, fallbackIsland);
				String decoded = new String(data, StandardCharsets.UTF_8);
				if (decoded.startsWith("FIRM_WAYPOINTS/")) text = decoded.substring("FIRM_WAYPOINTS/".length());
			}
			if (text.startsWith("{") || text.startsWith("[")) {
				collect(JsonParser.parseString(text), "", fallbackIsland, routes, 0);
			} else {
				var points = RouteText.parse(text);
				if (!points.isEmpty()) routes.add(RouteLibrary.create("Imported route", fallbackIsland, points));
			}
		} catch (IOException | RuntimeException e) {
			throw invalid();
		}
		if (routes.isEmpty()) throw invalid();
		return List.copyOf(routes);
	}

	private static IllegalArgumentException invalid() {
		return new IllegalArgumentException("Invalid or unsupported route. Paste coordinates or a supported export.");
	}
	private static byte[] decode(String text) {
		return Base64.getDecoder().decode(text.strip().replace('-', '+').replace('_', '/'));
	}

	private static void collect(JsonElement node, String label, String island, List<Saved> routes, int depth) {
		if (depth > 12 || routes.size() >= 128) throw invalid();
		if (node instanceof JsonArray values) {
			if (!values.isEmpty() && values.asList().stream().allMatch(v -> v instanceof JsonObject o && o.has("area") && o.has("blockPos"))) {
				Map<String, JsonArray> byArea = new LinkedHashMap<>();
				for (JsonElement value : values) {
					JsonObject point = value.getAsJsonObject();
					String area = point.get("area").getAsString();
					if (!area.startsWith("island_") || point.has("endPos") && !point.get("endPos").isJsonNull()) throw invalid();
					byArea.computeIfAbsent(area.substring(7), k -> new JsonArray()).add(point);
				}
				for (var group : byArea.entrySet()) add(group.getValue(), "Odin route", group.getKey(), null, routes);
				return;
			}
			add(values, label, island, null, routes);
			if (values.asList().stream().noneMatch(value -> point(value) != null)) {
				for (JsonElement value : values) collect(value, label, island, routes, depth + 1);
			}
			return;
		}
		if (!(node instanceof JsonObject o)) return;
		String name = first(o, label, "label", "name", "title");
		String zone = first(o, island, "island", "zone", "zoneId", "mode", "area");
		Point single = point(o);
		if (single != null) {
			routes.add(RouteLibrary.marker(name.isBlank() ? "Waypoint" : name, zone, List.of(single)));
			return;
		}
		for (String key : List.of("waypoints", "points", "route", "markers", "nodes", "coordinates", "waypointList")) {
			if (o.get(key) instanceof JsonArray values && add(values, name, zone, o, routes)) return;
		}
		if (o.get("payload") instanceof com.google.gson.JsonPrimitive payload && payload.isString()) {
			collect(JsonParser.parseString(payload.getAsString()), name, zone, routes, depth + 1);
			return;
		}
		for (var field : o.entrySet()) {
			String key = field.getKey();
			if (field.getValue().isJsonPrimitive() || field.getValue().isJsonNull()) continue;
			String nestedZone = RouteText.island(key) == null ? zone : key;
			collect(field.getValue(), name.isBlank() ? key : name, nestedZone, routes, depth + 1);
		}
	}

	private static boolean add(JsonArray data, String name, String island, JsonObject settings, List<Saved> routes) {
		List<Point> points = new ArrayList<>();
		for (JsonElement value : data) {
			Point p = point(value);
			if (p == null) continue;
			if (points.size() >= MOST) throw invalid();
			points.add(p);
		}
		if (points.isEmpty()) return false;
		if (points.stream().allMatch(p -> p.name().matches("\\d{1,8}")) && (settings == null || !settings.has("ordered") && !settings.has("id"))) {
			points.sort(java.util.Comparator.comparingInt(p -> Integer.parseInt(p.name())));
		}
		Saved route = RouteLibrary.create(name.isBlank() ? "Imported route" : name, island, points);
		if (settings != null) {
			double radius = number(settings.get("radius"), 3.2);
			boolean loop = !settings.has("loop") || settings.get("loop").getAsBoolean();
			route = new Saved(route.id(), route.name(), island, loop, radius, color(settings), points);
		}
		routes.add(route);
		return true;
	}

	private static Point point(JsonElement value) {
		JsonObject o = value instanceof JsonObject object ? object : new JsonObject();
		JsonElement pos = o.has("pos") ? o.get("pos") : o.has("position") ? o.get("position") : o.has("blockPos") ? o.get("blockPos") : value;
		double x, y, z;
		if (pos instanceof JsonArray a && a.size() >= 3 && a.size() <= 5) {
			x = number(a.get(0), Double.NaN); y = number(a.get(1), Double.NaN); z = number(a.get(2), Double.NaN);
		} else if (pos instanceof JsonObject p) {
			x = number(p.get("x"), Double.NaN); y = number(p.get("y"), Double.NaN); z = number(p.get("z"), Double.NaN);
		} else return null;
		String name = first(o, "", "name", "label", "text");
		if (o.get("options") instanceof JsonObject opt) name = first(opt, name, "name");
		int color = pos instanceof JsonArray a && a.size() >= 4 ? (int) number(a.get(3), -1) : color(o);
		return point(x, y, z, name, color);
	}

	private static Point point(double x, double y, double z, String name, int color) {
		if (!(Math.abs(x) <= 30_000_000 && y >= -64 && y <= 400 && Math.abs(z) <= 30_000_000)) return null;
		String clean = dev.skyglass.util.Rx.noCodes(name).replaceAll("\\p{Cntrl}", "").strip();
		return new Point((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z),
				clean.substring(0, Math.min(64, clean.length())), color);
	}

	private static double number(JsonElement value, double fallback) {
		try { return value == null ? fallback : value.getAsDouble(); }
		catch (RuntimeException e) { return fallback; }
	}
	private static String first(JsonObject o, String fallback, String... names) {
		for (String k : names) {
			JsonElement v = o.get(k);
			if (v instanceof JsonObject component) v = component.get("text");
			if (v != null && v.isJsonPrimitive() && !v.getAsString().isBlank()) return v.getAsString();
		}
		return fallback;
	}
	private static int color(JsonObject o) {
		var value = o.has("rgb") ? o.get("rgb") : o.get("color");
		if (value != null && value.isJsonPrimitive()) {
			try {
				String s = value.getAsString();
				if (s.startsWith("#")) return Integer.parseUnsignedInt(s.substring(1), 16) & 0xFFFFFF;
				if (s.equals("-1") && (o.has("rgb") || o.has("id") && o.has("radius"))) return -1;
				return (int) Long.parseLong(s) & 0xFFFFFF;
			} catch (NumberFormatException ignored) { }
		}
		if (o.get("colorComponents") instanceof JsonArray a && a.size() >= 3)
			return channel(number(a.get(0), 0)) << 16 | channel(number(a.get(1), 0)) << 8 | channel(number(a.get(2), 0));
		if (o.has("r") && o.has("g") && o.has("b"))
			return channel(number(o.get("r"), 0)) << 16 | channel(number(o.get("g"), 0)) << 8 | channel(number(o.get("b"), 0));
		return -1;
	}
	private static int channel(double c) { return (int) Math.round(Math.clamp(c > 1 ? c / 255 : c, 0, 1) * 255); }

	private static List<Saved> soopy(byte[] bytes, String fallback) throws IOException {
		Map<String, List<Point>> groups = new LinkedHashMap<>();
		try (var in = new DataInputStream(new ByteArrayInputStream(bytes))) {
			in.readUnsignedByte();
			int count = in.readInt();
			if (count < 1 || count > RouteText.MAX_POINTS) throw invalid();
			for (int i = 0; i < count; i++) {
				in.readUTF();
				float x = in.readFloat(), y = in.readFloat(), z = in.readFloat();
				int color = in.readInt() & 0xFFFFFF;
				String island = in.readUTF(), name = in.readUTF();
				Point point = point(x, y, z, name, color);
				if (point != null) groups.computeIfAbsent(island.isBlank() ? fallback : island, ignored -> new ArrayList<>()).add(point);
			}
			if (in.available() != 0 || groups.isEmpty()) throw invalid();
		}
		return groups.entrySet().stream().map(g -> RouteLibrary.create("Soopy route", g.getKey(), g.getValue())).toList();
	}
}
