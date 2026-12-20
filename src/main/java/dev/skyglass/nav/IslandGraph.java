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
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * The walkable graphs of the mining islands (1.56.2): the SkyHanni-REPO's island graphs (MIT, {@code mining_graphs.json.gz}) of the
 * Deep Caverns, the Dwarven Mines and the Crystal Hollows - their named places (NPCs, areas, lifts, the crystals' places) and the ways
 * between them. A route runs along the graph: the navigator always gets the next node a little ahead of you and the rest of the route to
 * draw on, so far and winding ways (the passages down through the Deep Caverns) are there at once, loaded or not. Who leaves the route by
 * more than {@link #STRAY} blocks gets a new one from where they are.
 * <p>
 * 1.59.39: the Farming Islands (the Barn and the Mushroom Desert) as well, from the same REPO ({@code farming_graph.json.gz}) - for the
 * way to Trevor's animals ({@link #goPoint}). 7.12.2026: the Glacite Tunnels ({@code tunnels_graph.json.gz}) with the places of their ores
 * and gemstones - for {@code /sg goto jade} (mining/TunnelOres). 15.12.2026: the Hub, The Park, Galatea, Torrhus Canyon, Jerry's Workshop,
 * The Rift, the Critter Safari, The End, the Crimson Isle, the Gold Mine, the Dungeon Hub, the Bayou and the Lotus Atoll ({@code island_graphs.json.gz}) - for the way to every NPC ({@link Npcs}).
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
		if (key != null) {
			if (graphs == null) load();
			return graphs.get(key);
		}
		key = islandKey(is);
		if (key == null) return null;
		if (graphs == null) load();
		if (!islandsRead) { // a file of their own, read the first time one of these islands is asked for
			islandsRead = true;
			read("/assets/skyglass/data/island_graphs.json.gz");
		}
		return graphs.get(key);
	}

	private static boolean islandsRead;

	/** (15.12.2026) The islands of island_graphs.json.gz (tools/shrepo_islands.mjs); one that is not in the file has no graph. */
	private static String islandKey(Island is) {
		return switch (is) {
			case HUB -> "hub";
			case PARK -> "park";
			case GALATEA -> "galatea";
			case TORRHUS -> "torrhus";
			case WINTER -> "winter";
			case RIFT -> "rift";
			case SAFARI -> "safari";
			case END -> "end";
			case CRIMSON -> "crimson";
			case GOLD_MINE -> "gold";
			case DUNGEON_HUB -> "dungeon_hub";
			case BAYOU -> "bayou";
			case LOTUS -> "lotus";
			default -> null;
		};
	}

	/** A named place and where it is. */
	public record Place(String name, Vec3 pos) {
	}

	/** (15.12.2026) The NPCs of an island ({@code tunnels}: of the Glacite Tunnels), in the graph's order; empty without a graph. */
	static List<Place> npcs(Island is, boolean tunnels) {
		Graph g = tunnels ? tunnels() : graph(is);
		if (g == null) return List.of();
		List<Place> out = new ArrayList<>();
		for (Object[] n : g.named()) if (n[2].equals("npc") || n[2].equals("mines_emissary")) out.add(new Place((String) n[1], pos(g, (int) n[0])));
		return out;
	}

	private static void load() {
		graphs = new HashMap<>();
		read("/assets/skyglass/data/mining_graphs.json.gz");
		read("/assets/skyglass/data/farming_graph.json.gz"); // 1.59.39
		read("/assets/skyglass/data/spider_graph.json.gz"); // 6.12.2026: the Spider's Den and its relics
		read("/assets/skyglass/data/tunnels_graph.json.gz"); // 7.12.2026: the Glacite Tunnels, their ores and gemstones
	}

	/** (7.12.2026) The Glacite Tunnels and the Dwarven Base Camp before them: a part of the Dwarven Mines that no path on foot leads to. */
	private static Graph tunnels() {
		if (graphs == null) load();
		return graphs.get("tunnels");
	}

	/** Whether a spot of the Dwarven Mines lies in the Glacite Tunnels or the Base Camp: their paths are nearer to it than the mines' own. */
	public static boolean inTunnels(Vec3 p) {
		Graph t = tunnels(), mines = graph(Island.DWARVEN);
		return t != null && p.z > 180 && (mines == null || pos(t, nearest(t, p)).distanceTo(p) < pos(mines, nearest(mines, p)).distanceTo(p));
	}

	/** The graph of where you are (in the Glacite Tunnels theirs, not the Dwarven Mines'), or null. */
	static Graph here(Minecraft mc) {
		Island is = BoardReader.island();
		return is == Island.DWARVEN && mc.player != null && inTunnels(mc.player.position()) ? tunnels() : graph(is);
	}

	/**
	 * (20.12.2026) How far it is along the graph's paths from node {@code src} to every node (Dijkstra; {@link Double#MAX_VALUE} without a
	 * way) - the fairy soul route weighs its souls by it, as SkyHanni does.
	 */
	static double[] walk(Graph g, int src) {
		int n = g.nodes().length;
		double[] dist = new double[n];
		java.util.Arrays.fill(dist, Double.MAX_VALUE);
		java.util.PriorityQueue<double[]> q = new java.util.PriorityQueue<>((a, b) -> Double.compare(a[0], b[0]));
		dist[src] = 0;
		q.add(new double[] {0, src});
		while (!q.isEmpty()) {
			double[] top = q.poll();
			int u = (int) top[1];
			if (top[0] > dist[u]) continue;
			int[] a = g.nodes()[u];
			for (int v : g.edges()[u]) {
				int[] b = g.nodes()[v];
				double dx = a[0] - b[0], dy = a[1] - b[1], dz = a[2] - b[2], d = dist[u] + Math.sqrt(dx * dx + dy * dy + dz * dz);
				if (d < dist[v]) {
					dist[v] = d;
					q.add(new double[] {d, v});
				}
			}
		}
		return dist;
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
		return names(graph(is));
	}

	/** The places {@link #go} finds from where you are: the island's, in the Glacite Tunnels theirs. */
	public static List<String> namesHere() {
		return names(here(Minecraft.getInstance()));
	}

	private static List<String> names(Graph g) {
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

	static int nearest(Graph g, Vec3 p) {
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

	/** How far every node is along the graph from {@code start} (Dijkstra; {@code to} >= 0: only until that one is known), and by {@code prev} from where. */
	private static double[] walk(Graph g, int start, int to, int[] prev) {
		double[] dist = new double[g.nodes().length];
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
		return dist;
	}

	/** The shortest way along the graph from the node nearest to {@code from} to node {@code to}, or null. */
	private static List<Vec3> path(Graph g, Vec3 from, int to) {
		int start = nearest(g, from);
		if (start < 0) return null;
		int[] prev = new int[g.nodes().length];
		if (walk(g, start, to, prev)[to] == Double.MAX_VALUE) return null;
		List<Vec3> out = new ArrayList<>();
		for (int v = to; v >= 0; v = prev[v]) out.add(0, pos(g, v));
		return out;
	}

	/** A place and how many blocks it is to walk there. */
	public record Walk(Vec3 to, double blocks) {
	}

	/** (7.12.2026) The places of an ore or gemstone in the Glacite Tunnels ("jade", "umber") from a spot in them, the shortest way first. */
	public static List<Walk> tunnelWalks(String ore, Vec3 from) {
		Graph g = tunnels();
		List<int[]> places = g == null ? List.of() : g.points().getOrDefault(ore, List.of());
		if (places.isEmpty()) return List.of();
		int start = nearest(g, from);
		double[] dist = walk(g, start, -1, new int[g.nodes().length]);
		double before = pos(g, start).distanceTo(from);
		List<Walk> out = new ArrayList<>();
		for (int[] p : places) {
			Vec3 to = new Vec3(p[0] + 0.5, p[1], p[2] + 0.5);
			double d = dist[nearest(g, to)];
			if (d < Double.MAX_VALUE) out.add(new Walk(to, before + d));
		}
		out.sort(java.util.Comparator.comparingDouble(Walk::blocks));
		return out;
	}

	// ------------------------------------------------------------------------------------------------ the tunnels' ways (15.12.2026)

	/** The places of an ore or gemstone in the Glacite Tunnels ("onyx", "umber"), {x, y, z} each; empty without any. */
	public static List<int[]> tunnelPoints(String ore) {
		Graph g = tunnels();
		return g == null ? List.of() : g.points().getOrDefault(ore, List.of());
	}

	/** The node nearest to a block of the tunnels: the paths never change, so it is worked out once per block. */
	private static final it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap NODE_OF = new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap();

	/** Every way through the Glacite Tunnels from where you are; null without their paths. {@code cells}: the world, null: without a look at walls. */
	public static Ways tunnelWays(Vec3 me, Sight.Cells cells) {
		Graph g = tunnels();
		return g == null ? null : new Ways(g, me, cells);
	}

	/**
	 * How far it is to walk to a spot, and which way. It begins at the path points you can really see from where you stand (the nearest one
	 * can lie behind a wall, in the next tunnel), and ends at one from which the block can be seen.
	 */
	public static final class Ways {
		private static final double SEEDS = 16, ENDS = 14;
		private final Graph g;
		private final Vec3 me;
		private final Sight.Cells cells;
		private final double[] dist;
		private final int[] prev;

		private Ways(Graph g, Vec3 me, Sight.Cells cells) {
			this.g = g;
			this.me = me;
			this.cells = cells;
			int n = g.nodes().length;
			dist = new double[n];
			prev = new int[n];
			Arrays.fill(dist, Double.MAX_VALUE);
			Arrays.fill(prev, -1);
			PriorityQueue<double[]> queue = new PriorityQueue<>((a, b) -> Double.compare(a[0], b[0]));
			if (cells != null) {
				Vec3 eye = me.add(0, 1.62, 0);
				for (int i = 0; i < n; i++) {
					Vec3 p = pos(g, i);
					double d = p.distanceTo(me);
					if (d > SEEDS || RoutePath.firstWall(cells, eye, p.add(0, 1, 0)) != null) continue;
					dist[i] = d + 2 * Math.max(0, p.y - me.y - 1); // up there is farther than it looks
					queue.add(new double[] {dist[i], i});
				}
			}
			if (queue.isEmpty()) {
				int i = nearest(g, me);
				if (i < 0) return;
				dist[i] = pos(g, i).distanceTo(me);
				queue.add(new double[] {dist[i], i});
			}
			while (!queue.isEmpty()) {
				double[] top = queue.poll();
				int u = (int) top[1];
				if (top[0] > dist[u]) continue;
				int[] a = g.nodes()[u];
				for (int v : g.edges()[u]) {
					int[] b = g.nodes()[v];
					double dx = a[0] - b[0], dy = a[1] - b[1], dz = a[2] - b[2], d = dist[u] + Math.sqrt(dx * dx + dy * dy + dz * dz);
					if (d < dist[v]) {
						dist[v] = d;
						prev[v] = u;
						queue.add(new double[] {d, v});
					}
				}
			}
		}

		/** Roughly how many blocks it is to walk to {@code p} (by the path point nearest to it); {@link Double#MAX_VALUE} without a way. */
		public double blocks(Vec3 p) {
			int i = near(p);
			return i < 0 || dist[i] == Double.MAX_VALUE ? Double.MAX_VALUE : dist[i] + pos(g, i).distanceTo(p);
		}

		/** The same for a block that has to be seen from the way's end; one that cannot be seen from any path point near it counts as farther. */
		public double blocks(Vec3 p, BlockPos see) {
			if (cells == null || see == null) return blocks(p);
			if (open(p, see)) return me.distanceTo(p);
			int i = end(p, see);
			if (i >= 0) return dist[i] + pos(g, i).distanceTo(p);
			double d = blocks(p);
			return d == Double.MAX_VALUE ? d : d + 20;
		}

		/** The points of the way to {@code p}, itself the last; null without a way. */
		public List<Vec3> to(Vec3 p, BlockPos see) {
			if (cells != null && see != null && open(p, see)) return List.of(p);
			int i = cells == null || see == null ? -1 : end(p, see);
			if (i < 0) i = near(p);
			if (i < 0 || dist[i] == Double.MAX_VALUE) return null;
			List<Vec3> out = new ArrayList<>();
			out.add(p);
			for (int v = i; v >= 0; v = prev[v]) out.add(pos(g, v));
			java.util.Collections.reverse(out);
			return out;
		}

		/** Right in front of you: no path needed. */
		private boolean open(Vec3 p, BlockPos see) {
			return me.distanceTo(p) <= 20 && Sight.sees(cells, me.x, me.y + 1.62, me.z, see);
		}

		private int near(Vec3 p) {
			long k = BlockPos.containing(p).asLong();
			int i = NODE_OF.getOrDefault(k, -1);
			if (i >= 0) return i;
			i = nearest(g, p);
			if (NODE_OF.size() > 8192) NODE_OF.clear();
			NODE_OF.put(k, i);
			return i;
		}

		/** The path point the shortest way ends at from which the block can be seen (the eight best are looked at), or -1. */
		private int end(Vec3 p, BlockPos see) {
			List<double[]> l = new ArrayList<>();
			for (int i = 0; i < dist.length; i++) {
				if (dist[i] == Double.MAX_VALUE) continue;
				double d = pos(g, i).distanceTo(p);
				if (d <= ENDS) l.add(new double[] {dist[i] + d, i});
			}
			l.sort((a, b) -> Double.compare(a[0], b[0]));
			for (int k = 0; k < Math.min(8, l.size()); k++) {
				Vec3 q = pos(g, (int) l.get(k)[1]);
				if (Sight.sees(cells, q.x, q.y + 1.62, q.z, see)) return (int) l.get(k)[1];
			}
			return -1;
		}
	}

	// ------------------------------------------------------------------------------------------------ routes

	/** So far from the stretch you should be on (walked another way, fell, teleported on): a new route from there. */
	private static final double STRAY = 20;

	private static List<Vec3> route = List.of();
	private static int at;
	private static String label = "";
	private static int color;
	/** Where the route goes, to plan it again from elsewhere: the graph, its node there, the point beside that (null: none) and how close is there. */
	private static Graph graph;
	private static int goal;
	private static Vec3 end;
	private static double reach;
	/** Where you were when it was planned, and when that was. */
	private static Vec3 from = Vec3.ZERO;
	private static long planned;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(IslandGraph::tick);
	}

	/** Starts a route to a named place of this island; what to say back, or null when the place is not in the graph. */
	public static String go(String name, int rgb) {
		Minecraft mc = Minecraft.getInstance();
		Graph g = here(mc);
		if (g == null || mc.player == null) return null;
		int target = named(g, name);
		if (target < 0) return null;
		String full = (String) g.named().stream().filter(n -> (int) n[0] == target).findFirst().map(n -> n[1]).orElse(name);
		double blocks = start(mc, g, target, null, full, rgb, 3);
		return blocks < 0 ? null : "Showing the way to " + full + " (" + Math.round(blocks) + " blocks along the paths).";
	}

	/**
	 * (1.59.39) Starts a route along this island's paths to a point: to the node nearest to it, then to the point itself. False when the
	 * island has no graph or there is no way; the navigator's target is called {@code name}.
	 */
	public static boolean goPoint(String name, Vec3 target, int rgb) {
		return goPoint(name, target, rgb, 3);
	}

	/** The same, {@code close} blocks from the point being there. */
	public static boolean goPoint(String name, Vec3 target, int rgb, double close) {
		Minecraft mc = Minecraft.getInstance();
		Graph g = here(mc);
		if (g == null || mc.player == null) return false;
		int to = nearest(g, target);
		return to >= 0 && start(mc, g, to, target, name, rgb, close) >= 0;
	}

	/** The route from where you are to node {@code to} (and on to the point beside it); its length in blocks, -1 without a way. */
	private static double start(Minecraft mc, Graph g, int to, Vec3 point, String name, int rgb, double close) {
		Vec3 me = mc.player.position();
		List<Vec3> p = path(g, me, to);
		if (p == null || p.isEmpty()) return -1;
		if (point != null && p.get(p.size() - 1).distanceTo(point) > 1.5) p.add(point);
		route = p;
		at = 0;
		label = name;
		color = rgb;
		graph = g;
		goal = to;
		end = point;
		reach = close;
		from = me;
		planned = System.currentTimeMillis();
		step(mc);
		return length(p);
	}

	private static double length(List<Vec3> p) {
		double d = 0;
		for (int i = 1; i < p.size(); i++) d += p.get(i).distanceTo(p.get(i - 1));
		return d;
	}

	/** The distance from p to the stretch a-b. */
	static double off(Vec3 p, Vec3 a, Vec3 b) {
		Vec3 ab = b.subtract(a);
		double len = ab.lengthSqr(), t = len == 0 ? 0 : Math.max(0, Math.min(1, p.subtract(a).dot(ab) / len));
		return p.distanceTo(a.add(ab.scale(t)));
	}

	/** The navigator gets the node a little ahead - the farthest of the next few that is within reach - and the rest of the route after it. */
	private static void step(Minecraft mc) {
		Vec3 me = mc.player.position();
		while (at < route.size() - 1 && route.get(at).distanceTo(me) < 5) at++;
		int ahead = at;
		for (int j = at + 1; j < Math.min(route.size(), at + 6); j++) if (route.get(j).distanceTo(me) < 18) ahead = j;
		at = ahead;
		boolean last = at >= route.size() - 1;
		Navigator.Target cur = Navigator.target();
		Navigator.Target t = new Navigator.Target(label, route.get(at), color, last ? reach : 2.5, !last);
		if (!last) Navigator.via(t, List.copyOf(route.subList(at + 1, route.size())));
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
		if (System.currentTimeMillis() - planned > 2000 && off(mc.player.position(), at == 0 ? from : route.get(at - 1), route.get(at)) > STRAY) {
			start(mc, graph, goal, end, label, color, reach);
			return;
		}
		step(mc);
	}
}
