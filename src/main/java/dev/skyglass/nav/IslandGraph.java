package dev.skyglass.nav;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.zip.GZIPInputStream;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * The walkable graphs of the mining islands (1.56.2): the SkyHanni-REPO's island graphs (MIT, {@code mining_graphs.json.gz}) of the
 * Deep Caverns, the Dwarven Mines and the Crystal Hollows - their named places (NPCs, areas, lifts, the crystals' places) and the ways
 * between them. A route runs along the graph: the navigator always gets the next node a little ahead of you, so far and winding ways
 * (the passages down through the Deep Caverns) are there at once, loaded or not.
 * <p>
 * 1.59.39: the Farming Islands (the Barn and the Mushroom Desert) as well, from the same REPO ({@code farming_graph.json.gz}) - for the
 * way to Trevor's animals ({@link #goPoint}).
 */
public final class IslandGraph {
	private IslandGraph() {
	}

	/**
	 * Nodes {x, y, z}, each node's neighbours, the named nodes {index, name, tag, name in lower case}, and points of a kind that are no
	 * place to name (the Spider's Den's relics).
	 */
	record Graph(int[][] nodes, int[][] edges, List<Object[]> named, Map<String, List<int[]>> points) {
	}

	private static Map<String, Graph> graphs;

	private static Graph graph(Island is) {
		String key = is == Island.DEEP_CAVERNS ? "deep" : is == Island.DWARVEN ? "dwarven" : is == Island.HOLLOWS ? "hollows" : is == Island.FARMING ? "farming"
				: is == Island.SPIDER ? "spider" : null;
		if (key == null) return null;
		if (graphs == null) load();
		return graphs.get(key);
	}

	private static void load() {
		graphs = new HashMap<>();
		read("/assets/skyglass/data/mining_graphs.json.gz");
		read("/assets/skyglass/data/farming_graph.json.gz"); // 1.59.39
		read("/assets/skyglass/data/spider_graph.json.gz"); // 6.12.2026: the Spider's Den and its relics
	}

	/** (6.12.2026) The points of a kind on this island ("relic" in the Spider's Den), {x, y, z} each; empty without them. */
	public static List<int[]> points(Island is, String kind) {
		Graph g = graph(is);
		return g == null ? List.of() : g.points().getOrDefault(kind, List.of());
	}

	private static void read(String file) {
		try (InputStream raw = IslandGraph.class.getResourceAsStream(file)) {
			if (raw == null) return;
			JsonObject all = JsonParser.parseReader(new InputStreamReader(new GZIPInputStream(raw), StandardCharsets.UTF_8)).getAsJsonObject();
			for (Map.Entry<String, JsonElement> e : all.entrySet()) {
				JsonObject g = e.getValue().getAsJsonObject();
				JsonArray ns = g.getAsJsonArray("nodes"), es = g.getAsJsonArray("edges");
				int[][] nodes = new int[ns.size()][], edges = new int[es.size()][];
				for (int i = 0; i < nodes.length; i++) {
					JsonArray a = ns.get(i).getAsJsonArray();
					nodes[i] = new int[] {a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt()};
				}
				for (int i = 0; i < edges.length; i++) {
					JsonArray a = es.get(i).getAsJsonArray();
					edges[i] = new int[a.size()];
					for (int j = 0; j < a.size(); j++) edges[i][j] = a.get(j).getAsInt();
				}
				List<Object[]> named = new ArrayList<>();
				for (JsonElement n : g.getAsJsonArray("named")) {
					JsonArray a = n.getAsJsonArray();
					named.add(new Object[] {a.get(0).getAsInt(), a.get(1).getAsString(), a.get(2).getAsString(), a.get(1).getAsString().toLowerCase(Locale.ROOT)});
				}
				Map<String, List<int[]>> points = new HashMap<>();
				if (g.has("points")) {
					for (Map.Entry<String, JsonElement> p : g.getAsJsonObject("points").entrySet()) {
						List<int[]> l = new ArrayList<>();
						for (JsonElement q : p.getValue().getAsJsonArray()) {
							JsonArray a = q.getAsJsonArray();
							l.add(new int[] {a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt()});
						}
						points.put(p.getKey(), List.copyOf(l));
					}
				}
				graphs.put(e.getKey(), new Graph(nodes, edges, named, points));
			}
		} catch (Exception ex) {
			SkyGlass.LOGGER.warn("The island graphs in {} could not be read: {}", file, ex.toString());
		}
	}

	private static Vec3 pos(Graph g, int i) {
		return new Vec3(g.nodes()[i][0] + 0.5, g.nodes()[i][1], g.nodes()[i][2] + 0.5);
	}

	/** The named node that fits a name best (the same name, then one starting with it, then one containing it), or -1. */
	private static int named(Graph g, String name) {
		String low = name.toLowerCase(Locale.ROOT).strip();
		int best = -1, rank = 9;
		for (Object[] n : g.named()) {
			String s = (String) n[3]; // the name in lower case (made once when the graph was read)
			int r = s.equals(low) ? 0 : s.startsWith(low) ? 1 : s.contains(low) ? 2 : 9;
			if (r < rank) {
				rank = r;
				best = (int) n[0];
			}
		}
		return best;
	}

	/** The names of this island's places, each once, in the graph's order; empty without a graph. */
	public static List<String> names(Island is) {
		Graph g = graph(is);
		if (g == null) return List.of();
		java.util.Set<String> out = new java.util.LinkedHashSet<>();
		for (Object[] n : g.named()) out.add((String) n[1]);
		return List.copyOf(out);
	}

	/** Where a named place of the island is, or null. */
	public static Vec3 find(Island is, String name) {
		Graph g = graph(is);
		if (g == null) return null;
		int i = named(g, name);
		return i < 0 ? null : pos(g, i);
	}

	/**
	 * (1.57.1) Every node of the island's graph named exactly {@code name} - an area has many ("Lava Springs" 4, "Rampart's Quarry" 45) -
	 * as {x, y, z}; empty when there is none. The commission guide works out from them where an area's blocks are.
	 */
	public static List<int[]> all(Island is, String name) {
		Graph g = graph(is);
		if (g == null) return List.of();
		String low = name.toLowerCase(Locale.ROOT).strip();
		List<int[]> out = new ArrayList<>();
		for (Object[] n : g.named()) if (((String) n[3]).equals(low)) out.add(g.nodes()[(int) n[0]]);
		return out;
	}

	/**
	 * (2.5) Every node of the island's graph that is the place of an area or a small area, as {name, {x, y, z}} - the commission guide
	 * works out from all of them together which area a block belongs to (the nearest one wins: no area reaches into the next).
	 */
	public static List<Object[]> areaNodes(Island is) {
		Graph g = graph(is);
		if (g == null) return List.of();
		List<Object[]> out = new ArrayList<>();
		for (Object[] n : g.named()) {
			String tag = (String) n[2];
			if (tag.equals("area") || tag.equals("small_area")) out.add(new Object[] {n[1], g.nodes()[(int) n[0]]});
		}
		return out;
	}

	private static int nearest(Graph g, Vec3 p) {
		int best = -1;
		double bd = Double.MAX_VALUE;
		for (int i = 0; i < g.nodes().length; i++) {
			int[] n = g.nodes()[i];
			double dx = n[0] + 0.5 - p.x, dy = n[1] - p.y, dz = n[2] + 0.5 - p.z, d = dx * dx + dy * dy * 2 + dz * dz;
			if (d < bd) {
				bd = d;
				best = i;
			}
		}
		return best;
	}

	/** The shortest way along the graph from the node nearest to {@code from} to node {@code to} (Dijkstra), or null. */
	private static List<Vec3> path(Graph g, Vec3 from, int to) {
		int start = nearest(g, from);
		if (start < 0) return null;
		double[] dist = new double[g.nodes().length];
		int[] prev = new int[dist.length];
		Arrays.fill(dist, Double.MAX_VALUE);
		Arrays.fill(prev, -1);
		dist[start] = 0;
		PriorityQueue<double[]> open = new PriorityQueue<>((a, b) -> Double.compare(a[0], b[0]));
		open.add(new double[] {0, start});
		while (!open.isEmpty()) {
			double[] top = open.poll();
			int u = (int) top[1];
			if (top[0] > dist[u]) continue;
			if (u == to) break;
			for (int v : g.edges()[u]) {
				int[] a = g.nodes()[u], b = g.nodes()[v];
				double w = Math.sqrt(Math.pow(a[0] - b[0], 2) + Math.pow(a[1] - b[1], 2) + Math.pow(a[2] - b[2], 2));
				if (dist[u] + w < dist[v]) {
					dist[v] = dist[u] + w;
					prev[v] = u;
					open.add(new double[] {dist[v], v});
				}
			}
		}
		if (dist[to] == Double.MAX_VALUE) return null;
		List<Vec3> out = new ArrayList<>();
		for (int v = to; v >= 0; v = prev[v]) out.add(0, pos(g, v));
		return out;
	}

	// ------------------------------------------------------------------------------------------------ routes

	private static List<Vec3> route = List.of();
	private static int at;
	private static String label = "";
	private static int color;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(IslandGraph::tick);
	}

	/** Starts a route to a named place of this island; what to say back, or null when the place is not in the graph. */
	public static String go(String name, int rgb) {
		Minecraft mc = Minecraft.getInstance();
		Island is = BoardReader.island();
		Graph g = graph(is);
		if (g == null || mc.player == null) return null;
		int target = named(g, name);
		if (target < 0) return null;
		List<Vec3> p = path(g, mc.player.position(), target);
		if (p == null || p.isEmpty()) return null;
		String full = (String) g.named().stream().filter(n -> (int) n[0] == target).findFirst().map(n -> n[1]).orElse(name);
		route = p;
		at = 0;
		label = full;
		color = rgb;
		step(mc);
		return "Showing the way to " + full + " (" + Math.round(length(p)) + " blocks along the paths).";
	}

	/**
	 * (1.59.39) Starts a route along this island's paths to a point: to the node nearest to it, then to the point itself. False when the
	 * island has no graph or there is no way; the navigator's target is called {@code name}.
	 */
	public static boolean goPoint(String name, Vec3 target, int rgb) {
		Minecraft mc = Minecraft.getInstance();
		Graph g = graph(BoardReader.island());
		if (g == null || mc.player == null) return false;
		int to = nearest(g, target);
		if (to < 0) return false;
		List<Vec3> p = path(g, mc.player.position(), to);
		if (p == null || p.isEmpty()) return false;
		if (p.get(p.size() - 1).distanceTo(target) > 1.5) p.add(target);
		route = p;
		at = 0;
		label = name;
		color = rgb;
		step(mc);
		return true;
	}

	private static double length(List<Vec3> p) {
		double d = 0;
		for (int i = 1; i < p.size(); i++) d += p.get(i).distanceTo(p.get(i - 1));
		return d;
	}

	/** The navigator gets the node a little ahead: the farthest of the next few that is within reach. */
	private static void step(Minecraft mc) {
		Vec3 me = mc.player.position();
		while (at < route.size() - 1 && route.get(at).distanceTo(me) < 5) at++;
		int ahead = at;
		for (int j = at + 1; j < Math.min(route.size(), at + 6); j++) if (route.get(j).distanceTo(me) < 18) ahead = j;
		at = ahead;
		boolean last = at >= route.size() - 1;
		Navigator.Target cur = Navigator.target();
		Navigator.Target t = new Navigator.Target(label, route.get(at), color, last ? 3 : 2.5, !last);
		if (cur != null && cur.name().equals(label)) Navigator.follow(t);
		else Navigator.go(t);
		if (last) route = List.of();
	}

	private static int ticks;

	private static void tick(Minecraft mc) {
		if (route.isEmpty() || mc.player == null || ++ticks % 5 != 0) return;
		Navigator.Target cur = Navigator.target();
		if (cur == null || !cur.name().equals(label)) { // stopped, or another way was asked for
			route = List.of();
			return;
		}
		step(mc);
	}
}
