package dev.skyglass.map;

import dev.skyglass.board.Island;
import dev.skyglass.nav.IslandGraph;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * What the maps know of an island beside its blocks (24.12.2026): its ways as lines, what stands on it and how far it reaches. Made from the paths that come
 * with the mod ({@link IslandGraph}: the SkyHanni-REPO's, MIT). It never changes once it is made, so any thread may read it.
 */
public final class MapData {
	/** An NPC, where a warp brings you, the middle of an area, a smaller place (a shop, a cave), a waypoint of yours, where you are going, and a mob. */
	static final int NPC = 0, WARP = 1, AREA = 2, PLACE = 3, OWN = 4, GOAL = 5, MOB = 6;

	/** Something with a name, a place and a colour. */
	public record Mark(int kind, String name, double x, double y, double z, int rgb) {
		Mark(int kind, String name, double x, double y, double z) {
			this(kind, name, x, y, z, color(kind));
		}
	}

	/** The colour of a kind; a waypoint of yours has its own. */
	static int color(int kind) {
		return switch (kind) {
			case NPC -> 0xFFD257;
			case WARP -> 0x6BB2FF;
			case AREA -> 0xDCE7F7;
			case GOAL -> 0xFF8A3D;
			default -> 0xCBD5E6;
		};
	}

	/** Farther than one walks from one path point to the next: a launch pad's leap, a portal. That is no ground. */
	private static final double LEAP = 40;

	/** The ways: x, y, z of both ends, six numbers each. */
	final float[] ways;
	final List<Mark> marks;
	/** The smaller places, for the big map: too many for the small one. */
	final List<Mark> places;
	/** The blocks it reaches over. */
	final double west, north, east, south, low, high;

	private MapData(IslandGraph.Graph g) {
		List<int[]> all = ways(g.nodes(), g.edges());
		ways = new float[all.size() * 6];
		int k = 0;
		for (int[] way : all) for (int i : way) for (int a = 0; a < 3; a++) ways[k++] = g.nodes()[i][a] + (a == 1 ? 0 : 0.5f);
		marks = marks(g);
		places = places(g, marks);
		double w = Double.MAX_VALUE, n = Double.MAX_VALUE, e = -Double.MAX_VALUE, s = -Double.MAX_VALUE, l = Double.MAX_VALUE, h = -Double.MAX_VALUE;
		for (int i = 0; i < ways.length; i += 3) {
			l = Math.min(l, ways[i + 1]);
			h = Math.max(h, ways[i + 1]);
			w = Math.min(w, ways[i]);
			e = Math.max(e, ways[i]);
			n = Math.min(n, ways[i + 2]);
			s = Math.max(s, ways[i + 2]);
		}
		west = w;
		north = n;
		east = e;
		south = s;
		low = l;
		high = h;
	}

	/** A place nobody has drawn the ways of: so many blocks to all four sides of a spot, from this height to that one. */
	private MapData(double x, double z, int half, double low, double high) {
		ways = new float[0];
		marks = places = List.of();
		west = x - half;
		north = z - half;
		east = x + half;
		south = z + half;
		this.low = low;
		this.high = high;
	}

	/** The map of a Glacite Mineshaft (26.12.2026): each one is another, so all that is known of it is where you came in. */
	static MapData shaft(double x, double y, double z) {
		return new MapData(Math.floor(x), Math.floor(z), 100, Math.floor(y) - 48, Math.floor(y) + 48);
	}

	/** The map of an island ({@code tunnels}: of the Glacite Tunnels under the Dwarven Mines); null where there is none. */
	static MapData of(Island is, boolean tunnels) {
		MapData d = of(IslandGraph.paths(is, tunnels));
		return d != null ? d : is == Island.PRIVATE ? new MapData(0, 0, 120, 50, 170) : is == Island.GARDEN ? new MapData(0, 0, 240, 60, 110) : null;
	}

	static MapData of(IslandGraph.Graph g) {
		return g == null || g.nodes().length == 0 ? null : new MapData(g);
	}

	/** Pairs of path points with ground between them. */
	private static List<int[]> ways(int[][] nodes, int[][] edges) {
		List<int[]> out = new ArrayList<>();
		boolean[] on = new boolean[nodes.length];
		for (int i = 0; i < nodes.length; i++) {
			for (int j : edges[i]) {
				if (j < i && has(edges[j], i)) continue; // most ways are there from both ends: once is enough
				if (leap(nodes[i], nodes[j])) continue;
				out.add(new int[] {i, j});
				on[i] = on[j] = true;
			}
		}
		for (int i = 0; i < nodes.length; i++) if (!on[i]) out.add(new int[] {i, i}); // a point only a leap leads to: ground as well
		return out;
	}

	private static boolean leap(int[] a, int[] b) {
		return Math.hypot(a[0] - b[0], a[2] - b[2]) > LEAP;
	}

	private static boolean has(int[] l, int v) {
		for (int o : l) if (o == v) return true;
		return false;
	}

	private static List<Mark> marks(IslandGraph.Graph g) {
		List<Mark> out = new ArrayList<>();
		Map<String, List<int[]>> areas = new LinkedHashMap<>();
		for (Object[] n : g.named()) {
			int[] p = g.nodes()[(int) n[0]];
			String name = (String) n[1];
			switch ((String) n[2]) {
				case "npc", "mines_emissary" -> {
					Mark m = new Mark(NPC, name, p[0] + 0.5, p[1], p[2] + 0.5);
					if (out.stream().noneMatch(o -> o.kind() == NPC && o.name().equals(name) && Math.hypot(o.x() - m.x(), o.z() - m.z()) < 6)) out.add(m); // the same one twice
				}
				case "warp" -> out.add(new Mark(WARP, warp(name), p[0] + 0.5, p[1], p[2] + 0.5));
				case "area" -> {
					if (!name.equals("Unincorporated")) areas.computeIfAbsent(name, k -> new ArrayList<>()).add(p); // that is what lies between the Hub's areas
				}
				default -> {
				}
			}
		}
		areas.forEach((name, points) -> out.add(middle(AREA, name, points)));
		return List.copyOf(out);
	}

	/** Names the data have in another language, with a slip, or as a joke of their authors. */
	private static final Map<String, String> SAID = Map.of("Hühnerstall", "Chicken Coop", "Totempfahl", "Totem Pole", "Aussichtsplattform", "Lookout", "Experimentatino Table", "Experimentation Table",
			"Green Ritual Thingy", "Green Ritual", "Fishing Outpost CHampters", "Fishing Outpost Champions");

	/** The smaller places, each name once; none where a warp, an area or an NPC of the same name says it already, and none right where a warp brings you. */
	private static List<Mark> places(IslandGraph.Graph g, List<Mark> marks) {
		Map<String, List<int[]>> by = new LinkedHashMap<>();
		Map<String, String> as = new LinkedHashMap<>();
		for (Object[] n : g.named()) {
			boolean small = n[2].equals("small_area");
			if (!small && !n[2].equals("poi")) continue;
			String name = SAID.getOrDefault((String) n[1], (String) n[1]), key = name.toLowerCase(Locale.ROOT);
			if (name.startsWith("/")) continue; // a warp once more
			as.putIfAbsent(key, name);
			by.computeIfAbsent(key, k -> new ArrayList<>()).add(g.nodes()[(int) n[0]]);
		}
		List<Mark> out = new ArrayList<>();
		by.forEach((key, points) -> {
			Mark m = middle(PLACE, as.get(key), points);
			for (Mark o : marks) {
				double off = Math.hypot(o.x() - m.x(), o.z() - m.z());
				if (o.kind() == WARP && off < 5 || o.name().equalsIgnoreCase(m.name()) && (o.kind() == AREA || off < 16)) return;
			}
			out.add(m);
		});
		return List.copyOf(out);
	}

	/** The point of an area nearest to the middle of all its points: a name there always lies on ground. */
	private static Mark middle(int kind, String name, List<int[]> points) {
		double x = 0, y = 0, z = 0;
		for (int[] p : points) {
			x += p[0];
			y += p[1];
			z += p[2];
		}
		int n = points.size();
		int[] best = null;
		double bd = Double.MAX_VALUE;
		for (int[] p : points) {
			double dx = p[0] - x / n, dy = p[1] - y / n, dz = p[2] - z / n, d = dx * dx + dy * dy + dz * dz;
			if (d < bd) {
				bd = d;
				best = p;
			}
		}
		return new Mark(kind, Character.toUpperCase(name.charAt(0)) + name.substring(1), best[0] + 0.5, best[1], best[2] + 0.5); // "lotus Highlands"
	}

	/** "/warp dungeon_hub" as a place: "Dungeon Hub". */
	static String warp(String command) {
		String s = command.toLowerCase(Locale.ROOT).replace("/warp ", "").replace("/", "").replace('_', ' ').strip();
		if (s.equals("da")) return "Dark Auction";
		StringBuilder b = new StringBuilder();
		for (String w : s.split(" ")) {
			if (w.isEmpty()) continue;
			if (!b.isEmpty()) b.append(' ');
			b.append(Character.toUpperCase(w.charAt(0))).append(w, 1, w.length());
		}
		return b.toString();
	}

	/** And back: the command (without its slash) that brings you to a warp of the map. */
	static String command(Mark warp) {
		return "warp " + (warp.name().equals("Dark Auction") ? "da" : warp.name().toLowerCase(Locale.ROOT).replace(' ', '_'));
	}
}
