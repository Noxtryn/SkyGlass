package dev.skyglass.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.board.Island;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A route as text (AI 15, 30.11.2026, the owner: "mining Routen in Code Format"): the waypoints of a {@code ```route} block in an
 * answer of SkyGlass AI. Read are the format the route mods share (Coleweight: a JSON list of
 * {@code {"x":513,"y":106,"z":524,"r":0,"g":1,"b":0,"options":{"name":"1"}}}) and plain lines "x y z name". Numbered waypoints are put
 * in their order. Only reads - {@code nav.Route} shows them. No Minecraft, tested.
 */
public final class RouteText {
	private RouteText() {
	}

	public static final int MAX_POINTS = 600;

	/** A waypoint: the block, its name ("" without one) and its colour (0xRRGGBB, -1 = the accent). */
	public record Point(int x, int y, int z, String name, int rgb) {
	}

	private static final Pattern LINE = Pattern.compile("^\\s*(?:x\\s*[:=]\\s*)?(-?\\d{1,7})(?:\\.\\d+)?[,;\\s]+(?:y\\s*[:=]\\s*)?(-?\\d{1,3})(?:\\.\\d+)?[,;\\s]+(?:z\\s*[:=]\\s*)?(-?\\d{1,7})(?:\\.\\d+)?\\s*[,;:-]?\\s*(.*)$",
			Pattern.CASE_INSENSITIVE);

	/** The waypoints in {@code text}, in the order to walk them; empty when it is no route. */
	public static List<Point> parse(String text) {
		if (text == null || text.isBlank()) return List.of();
		String t = text.strip();
		List<Point> out = new ArrayList<>();
		if (t.startsWith("[") || t.startsWith("{")) {
			try {
				JsonElement root = JsonParser.parseString(t);
				JsonArray arr = root.isJsonArray() ? root.getAsJsonArray() : null;
				if (arr == null && root.isJsonObject()) // {"waypoints":[…]} or {"route":[…]}
					for (String k : new String[]{"waypoints", "route", "points"}) if (root.getAsJsonObject().get(k) instanceof JsonArray a) arr = a;
				if (arr != null) for (JsonElement e : arr) {
					if (out.size() >= MAX_POINTS) break;
					if (!(e instanceof JsonObject o)) continue;
					Double x = num(o, "x"), y = num(o, "y"), z = num(o, "z");
					if (x == null || y == null || z == null) continue;
					Point p = point(x, y, z, name(o), colour(o));
					if (p != null) out.add(p);
				}
			} catch (RuntimeException e) {
				return List.of(); // cut off or not JSON at all
			}
		} else {
			for (String line : t.split("\n")) {
				if (out.size() >= MAX_POINTS) break;
				Matcher m = LINE.matcher(line);
				if (!m.matches()) continue;
				Point p = point(Double.parseDouble(m.group(1)), Double.parseDouble(m.group(2)), Double.parseDouble(m.group(3)), clean(m.group(4)), -1);
				if (p != null) out.add(p);
			}
		}
		return inOrder(out);
	}

	/** Numbered waypoints ("1", "2", … in any order in the file) sorted by their number; anything else as written. */
	static List<Point> inOrder(List<Point> in) {
		if (in.size() < 2) return List.copyOf(in);
		for (Point p : in) if (!p.name().matches("\\d{1,4}")) return List.copyOf(in);
		List<Point> sorted = new ArrayList<>(in);
		sorted.sort(Comparator.comparingInt(p -> Integer.parseInt(p.name())));
		return List.copyOf(sorted);
	}

	private static Point point(double x, double y, double z, String name, int rgb) {
		if (Math.abs(x) > 30_000_000 || Math.abs(z) > 30_000_000 || y < -64 || y > 400) return null;
		return new Point((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z), name, rgb);
	}

	private static Double num(JsonObject o, String k) {
		try {
			JsonElement e = o.get(k);
			return e != null && e.isJsonPrimitive() ? e.getAsDouble() : null;
		} catch (RuntimeException ex) {
			return null;
		}
	}

	private static String name(JsonObject o) {
		JsonElement n = o.get("options") instanceof JsonObject opt ? opt.get("name") : null;
		if (n == null) n = o.get("name");
		return n != null && n.isJsonPrimitive() ? clean(n.getAsString()) : "";
	}

	/** r, g, b from 0 to 1 (Coleweight) as 0xRRGGBB, or -1. */
	private static int colour(JsonObject o) {
		Double r = num(o, "r"), g = num(o, "g"), b = num(o, "b");
		if (r == null || g == null || b == null) return -1;
		return channel(r) << 16 | channel(g) << 8 | channel(b);
	}

	private static int channel(double v) {
		double c = v > 1 ? v / 255.0 : v; // some files write 0-255
		return (int) Math.round(Math.max(0, Math.min(1, c)) * 255);
	}

	/** A name without colour codes and control signs, at most 24 letters. */
	private static String clean(String s) {
		if (s == null) return "";
		String c = s.replaceAll("[§&][0-9a-fk-or]", "").replaceAll("\\p{Cntrl}", " ").strip();
		return c.length() > 24 ? c.substring(0, 24) : c;
	}

	/**
	 * The island a route is for, from the word after "route" in the code block ("crystal_hollows", "Dwarven Mines", "hub"); null when
	 * there is none or it is not known.
	 */
	public static Island island(String hint) {
		String h = norm(hint);
		if (h.isEmpty()) return null;
		if (h.contains("glacite") || h.contains("dwarven")) return Island.DWARVEN;
		if (h.contains("hollows")) return Island.HOLLOWS;
		if (h.startsWith("mineshaft")) return Island.MINESHAFT; // the Waypointer catalog: mineshaft_jasper, mineshaft_topaz_1 ...
		if (h.equals("thefarmingisles") || h.equals("farmingisles")) return Island.FARMING;
		Island shortId = switch (h) {
			case "dynamic" -> Island.PRIVATE;
			case "farming1" -> Island.FARMING;
			case "combat1" -> Island.SPIDER;
			case "combat2" -> Island.CRIMSON;
			case "combat3" -> Island.END;
			case "mining1" -> Island.GOLD_MINE;
			case "mining2" -> Island.DEEP_CAVERNS;
			case "mining3" -> Island.DWARVEN;
			case "foraging1" -> Island.PARK;
			case "foraging2" -> Island.GALATEA;
			case "foraging3" -> Island.TORRHUS;
			case "jerry", "winterisland" -> Island.WINTER;
			default -> null;
		};
		if (shortId != null) return shortId;
		for (Island i : Island.values()) {
			if (i == Island.UNKNOWN) continue;
			String d = norm(i.display), n = norm(i.name());
			if (h.equals(d) || h.equals(n) || h.equals("the" + n) || d.equals("the" + h)) return i;
		}
		return null;
	}

	private static String norm(String s) {
		return s == null ? "" : s.toLowerCase(Locale.ROOT).replaceAll("island\\s*=", "").replaceAll("[^a-z0-9]", "");
	}

	/** "37 waypoints" for the head of the code block. */
	public static String count(List<Point> points) {
		return points.size() + (points.size() == 1 ? " waypoint" : " waypoints");
	}
}
