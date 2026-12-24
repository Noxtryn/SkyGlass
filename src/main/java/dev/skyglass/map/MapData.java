package dev.skyglass.map;

import dev.skyglass.board.Island;
import dev.skyglass.nav.IslandGraph;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * An island as the map needs it (24.12.2026): its ways as lines, what stands on it and how far it reaches. Made from the paths that come with the mod
 * ({@link IslandGraph}: the SkyHanni-REPO's, MIT) - nothing is read from the world. It never changes once it is made, so any thread may read it.
 */
public final class MapData {
	static final int NPC = 0, WARP = 1, AREA = 2;

	/** Something with a name and a place: an NPC, where a warp brings you, the middle of an area. */
	public record Mark(int kind, String name, double x, double y, double z) {
	}

	/** Farther than one walks from one path point to the next: a launch pad's leap, a portal. That is no ground. */
	private static final double LEAP = 40;

	/** The ways: x, y, z of both ends, six numbers each; and what the ground is like at both ends (a {@link MapSoil}'s number). */
	final float[] ways;
	final byte[] soils;
	/** The ways inside houses, six numbers each as well, and which house it is. */
	final float[] rooms;
	final int[] houses;
	final List<Mark> marks;
	/** What lies around it: the sea, lava, rock - null: the sky. */
	final MapSoil around;
	/** The blocks the ways reach over. */
	final double west, north, east, south;

	private MapData(IslandGraph.Graph g, MapSoil ground, MapSoil around) {
		List<int[]> all = ways(g.nodes(), g.edges());
		MapSoil[] of = soils(g, ground);
		ways = new float[all.size() * 6];
		soils = new byte[all.size() * 2];
		int k = 0, o = 0;
		for (int[] way : all) for (int i : way) {
			ways[k++] = g.nodes()[i][0] + 0.5f;
			ways[k++] = g.nodes()[i][1];
			ways[k++] = g.nodes()[i][2] + 0.5f;
			soils[o++] = (byte) of[i].ordinal();
		}
		String[] in = houses(g);
		List<int[]> inside = new ArrayList<>();
		for (int[] way : all) if (in[way[0]] != null && in[way[0]].equals(in[way[1]])) inside.add(way);
		rooms = new float[inside.size() * 6];
		houses = new int[inside.size()];
		k = o = 0;
		for (int[] way : inside) {
			for (int i : way) for (int a = 0; a < 3; a++) rooms[k++] = g.nodes()[i][a] + (a == 1 ? 0 : 0.5f);
			houses[o++] = in[way[0]].hashCode();
		}
		marks = marks(g);
		this.around = around;
		double w = Double.MAX_VALUE, n = Double.MAX_VALUE, e = -Double.MAX_VALUE, s = -Double.MAX_VALUE;
		for (int i = 0; i < ways.length; i += 3) {
			w = Math.min(w, ways[i]);
			e = Math.max(e, ways[i]);
			n = Math.min(n, ways[i + 2]);
			s = Math.max(s, ways[i + 2]);
		}
		west = w;
		north = n;
		east = e;
		south = s;
	}

	/** The map of an island ({@code tunnels}: of the Glacite Tunnels under the Dwarven Mines); null without paths. */
	static MapData of(Island is, boolean tunnels) {
		return of(IslandGraph.paths(is, tunnels), MapSoil.ground(is, tunnels), MapSoil.around(is, tunnels));
	}

	static MapData of(IslandGraph.Graph g, MapSoil ground, MapSoil around) {
		return g == null || g.nodes().length == 0 ? null : new MapData(g, ground, around);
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

	/** What the ground is like at every path point: as in its area; small ones (a farm, a pond) count where they look different from what is around them. */
	private static MapSoil[] soils(IslandGraph.Graph g, MapSoil ground) {
		MapSoil[] from = new MapSoil[g.nodes().length];
		for (Object[] o : g.named()) {
			boolean area = o[2].equals("area");
			MapSoil s = area || o[2].equals("small_area") ? MapSoil.of((String) o[1]) : null;
			if (s != null || area) from[(int) o[0]] = s == null ? ground : s;
		}
		spread(g, from);
		for (int i = 0; i < from.length; i++) if (from[i] == null) from[i] = ground;
		return from;
	}

	/** A house is no larger than that: so far (blocks on foot) from a point with its name one is still inside. */
	private static final double HOUSE = 10;

	/** The house every path point is in, null outside. */
	private static String[] houses(IslandGraph.Graph g) {
		String[] in = new String[g.nodes().length];
		for (Object[] o : g.named()) if (o[2].equals("small_area") || o[2].equals("area") && in[(int) o[0]] == null) in[(int) o[0]] = (String) o[1];
		double[] far = spread(g, in);
		for (int i = 0; i < in.length; i++) if (far[i] > HOUSE || in[i] == null || !MapSoil.HOUSES.contains(in[i])) in[i] = null;
		return in;
	}

	/** Gives every path point what the nearest one on foot has that has something, and says how far that one is: so the areas are meant in these paths. */
	private static <T> double[] spread(IslandGraph.Graph g, T[] of) {
		int n = of.length;
		double[] far = new double[n];
		Arrays.fill(far, Double.MAX_VALUE);
		PriorityQueue<double[]> open = new PriorityQueue<>(Comparator.comparingDouble(o -> o[0]));
		IntArrayList[] to = new IntArrayList[n];
		for (int i = 0; i < n; i++) {
			to[i] = new IntArrayList();
			if (of[i] == null) continue;
			far[i] = 0;
			open.add(new double[] {0, i});
		}
		for (int i = 0; i < n; i++) for (int j : g.edges()[i]) if (!leap(g.nodes()[i], g.nodes()[j])) {
			to[i].add(j);
			to[j].add(i); // down a cliff one gets only one way; the area is the same from both
		}
		while (!open.isEmpty()) {
			double[] o = open.poll();
			int i = (int) o[1];
			if (o[0] > far[i]) continue;
			int[] a = g.nodes()[i];
			for (int j : to[i]) {
				int[] b = g.nodes()[j];
				double d = o[0] + Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]));
				if (d >= far[j]) continue;
				far[j] = d;
				of[j] = of[i];
				open.add(new double[] {d, j});
			}
		}
		return far;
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
		areas.forEach((name, points) -> out.add(middle(name, points)));
		return List.copyOf(out);
	}

	/** The point of an area nearest to the middle of all its points: a name there always lies on ground. */
	private static Mark middle(String name, List<int[]> points) {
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
		return new Mark(AREA, Character.toUpperCase(name.charAt(0)) + name.substring(1), best[0] + 0.5, best[1], best[2] + 0.5); // "lotus Highlands"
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
}
