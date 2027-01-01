package dev.skyglass.nav;

import dev.skyglass.ai.RouteText;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.race.Ghost;
import java.util.List;
import java.util.function.IntPredicate;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The route that is followed: where you are in it, and what is drawn of it. How it is followed is decided in {@link RouteBrain}
 * (5.1: the kind of route, which way round, what counts as reached, coming back after a warp); the way to the next waypoint is
 * {@link RoutePath}, the HUD card {@link RouteHud}. While you are on another island the route waits, and its lap clock with it.
 */
public final class Route {
	private Route() {
	}

	private static final double BIND = 120;

	private static List<RouteText.Point> points = List.of();
	private static String[] labels = new String[0];
	private static Island island;
	private static int next;
	private static int last = -1;
	private static RouteLibrary.Saved saved;
	// how it is followed (RouteBrain): the kind of route, the way round, and in a set where you have been
	private static RouteBrain.Order order = RouteBrain.Order.LINE;
	private static int dir = 1, visited;
	private static boolean[] done = new boolean[0];
	/** The two waypoints after the next one (-1: none), for the path's preview. */
	private static int ahead1 = -1, ahead2 = -1;
	private static Vec3 lastPos;
	private static long awayAt;
	// the lap: where and when it began, how many waypoints since, and the times of the last laps
	private static int lapAnchor = -1, sinceLap, laps;
	private static long lapStart, lastLap, bestLap, reachedAt;
	private static final long[] recent = new long[5];

	/** The route that is followed (null: none), and the index of the point it leads to. */
	public static RouteLibrary.Saved current() {
		return saved;
	}

	public static int index() {
		return next;
	}

	public static boolean active() {
		return !points.isEmpty();
	}

	/** Which waypoint of the route you are at, counted the way you go: 1 for the first one. */
	public static int number() {
		if (points.isEmpty()) return 0;
		if (order == RouteBrain.Order.SET) return Math.min(points.size(), visited + 1);
		return dir > 0 ? next + 1 : points.size() - next;
	}

	/** Whether this waypoint lies behind you (a set: you have been there). */
	public static boolean passed(int i) {
		if (order == RouteBrain.Order.SET) return i < done.length && done[i];
		return dir > 0 ? i < next : i > next;
	}

	/** Whether the route has no order (a set of places): no lines between its waypoints. */
	public static boolean anyOrder() {
		return order == RouteBrain.Order.SET;
	}

	/** "Loop", "Line", "Any order" - and "backwards" when you walk it the other way round. */
	public static String kind() {
		return switch (order) {
			case LOOP -> dir > 0 ? "Loop" : "Loop, backwards";
			case LINE -> dir > 0 ? "Line" : "Line, backwards";
			default -> "Any order";
		};
	}

	/** Loads a route and says so (one sentence for the window). {@code hint}: the island it is for, as the answer wrote it, or "". */
	public static String load(List<RouteText.Point> pts, String hint) {
		if (pts == null || pts.isEmpty()) return "That route could not be read.";
		return start(RouteLibrary.create("AI route", hint, pts));
	}

	public static String start(RouteLibrary.Saved route) {
		if (route.points().isEmpty()) return "Add waypoints before starting this route.";
		Island zone = RouteText.island(route.island());
		if (zone == null && !route.island().isBlank()) return "Unknown island. Edit the route island before starting.";
		RoutePath.clear();
		gone = null;
		saved = route;
		points = route.points();
		labels = new String[points.size()];
		boolean numbered = true;
		for (RouteText.Point p : points) numbered &= p.name().matches("\\d{1,4}");
		for (int i = 0; i < labels.length; i++) {
			String n = points.get(i).name();
			labels[i] = numbered || n.isEmpty() ? (i + 1) + "/" + labels.length : (i + 1) + "  " + n;
		}
		island = zone;
		order = RouteBrain.order(points, route.loop(), route.mode());
		done = new boolean[points.size()];
		visited = 0;
		next = 0;
		last = lastReached = -1;
		backSteps = 0;
		dir = 1;
		lastPos = null;
		awayAt = 0;
		lapAnchor = -1;
		sinceLap = laps = 0;
		lapStart = System.currentTimeMillis();
		lastLap = bestLap = reachedAt = 0;
		java.util.Arrays.fill(recent, 0);
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && (island == null || island == here())) join(mc, 60);
		ahead();
		return "Route loaded: " + RouteText.count(points) + (island != null ? " - it shows in the " + island.display : "") + ". /sg route stop ends it.";
	}

	/**
	 * Joins the route where you stand: at the waypoint next to you (when one is within {@code within} blocks), going the way you
	 * face - or, in a set, simply at the nearest place you have not been to.
	 */
	private static void join(Minecraft mc, double within) {
		Vec3 me = mc.player.position();
		if (order == RouteBrain.Order.SET) {
			next = Math.max(0, RouteBrain.nearestOpen(points, done, me));
			return;
		}
		int near = nearest(me);
		if (near < 0 || dist(points.get(near), me) >= within) return;
		next = near;
		last = -1;
		Vec3 look = mc.player.getLookAngle(), move = mc.player.getDeltaMovement();
		boolean moving = move.x * move.x + move.z * move.z > 0.01; // walking: the way you go; standing: the way you look
		dir = RouteBrain.direction(points, near, saved.loop(), me.x, me.z, moving ? move.x : look.x, moving ? move.z : look.z);
	}

	public static void stop() {
		if (!points.isEmpty()) Ghost.drop(ghost());
		RoutePath.clear();
		gone = null;
		saved = null;
		points = List.of();
		labels = new String[0];
		island = null;
		next = 0;
		ahead1 = ahead2 = -1;
	}

	/** Waypoints with nothing left to mine (mining/ShaftVeins): passed over. Null: none are. */
	private static boolean[] gone;

	/** Says which waypoints are empty; the way goes on to the next one that is not, and ends when there is none. */
	public static void gone(boolean[] empty) {
		if (points.isEmpty() || empty != null && empty.length != points.size()) return;
		gone = empty;
		if (empty == null) return;
		if (empty[next]) {
			int to = after(next, dir, points.size(), saved.loop());
			if (to < 0) {
				stop();
				return;
			}
			next = to;
			last = -1;
		}
		ahead();
	}

	private static int after(int index, int dir, int size, boolean loop) {
		return RouteBrain.after(index, dir, size, loop, gone);
	}

	/** Moves on by {@code by} waypoints the way you go (negative: back). In a set: forward ticks the waypoint off. */
	public static void skip(int by) {
		if (points.isEmpty()) return;
		if (order == RouteBrain.Order.SET) {
			Minecraft mc = Minecraft.getInstance();
			if (by > 0 && mc.player != null) tick(next, mc.player.position());
			return;
		}
		for (int i = 0; i < Math.abs(by); i++) {
			int to = after(next, by > 0 ? dir : -dir, points.size(), saved.loop());
			if (to < 0) break;
			next = to;
		}
		last = -1;
		ahead();
	}

	/** Makes this island the route's (when the answer did not say which one it is for). */
	public static void bindHere() {
		Island h = here();
		if (h != null) island = h;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && !points.isEmpty()) join(mc, Double.MAX_VALUE);
		ahead();
	}

	/** One line for {@code /skyglass route}. */
	public static String status() {
		if (points.isEmpty()) return "No route loaded. Open the waypoint library with /sg wp.";
		RouteText.Point p = points.get(next);
		return "Route: waypoint " + number() + " of " + points.size() + " at " + p.x() + " " + p.y() + " " + p.z()
				+ (island != null ? " (" + island.display + ")" : " (shows once you are near it - or /sg route here)") + ".";
	}

	private static Island here() {
		try {
			Island i = BoardReader.island();
			return i == null || i == Island.UNKNOWN ? null : i;
		} catch (RuntimeException e) {
			return null;
		}
	}

	/** The two waypoints after the next one, the way you go (a set: the nearest open ones, each from the one before). */
	private static void ahead() {
		ahead1 = ahead2 = -1;
		int n = points.size();
		if (n < 2 || saved == null) return;
		if (order == RouteBrain.Order.SET) {
			boolean[] taken = done.clone();
			taken[next] = true;
			ahead1 = RouteBrain.nearestOpen(points, taken, centre(points.get(next)));
			if (ahead1 >= 0) {
				taken[ahead1] = true;
				ahead2 = RouteBrain.nearestOpen(points, taken, centre(points.get(ahead1)));
			}
			return;
		}
		ahead1 = after(next, dir, n, saved.loop());
		if (ahead1 == next) ahead1 = -1;
		if (ahead1 >= 0) ahead2 = after(ahead1, dir, n, saved.loop());
		if (ahead2 == next || ahead2 == ahead1) ahead2 = -1;
	}

	public static void tick(Minecraft mc) {
		// first what is reached, then the way: the way to the next waypoint starts in the tick you reach this one
		if (follow(mc) && active() && GlassConfig.get().routePath) RoutePath.tick(mc, saved, points, next, ahead1, ahead2);
	}

	/** Where you are in the route now; false while it waits. */
	private static boolean follow(Minecraft mc) {
		if (!active() || mc.player == null || island == null) return false;
		long now = System.currentTimeMillis();
		if (here() != island) { // on another island: the route waits, and so does its lap
			if (awayAt == 0) awayAt = now;
			Ghost.drop(ghost());
			lastPos = null;
			return false;
		}
		Vec3 me = mc.player.position(), before = lastPos;
		boolean back = awayAt != 0;
		if (back) {
			lapStart += now - awayAt;
			awayAt = 0;
		}
		if (back || RouteBrain.jumped(lastPos, me)) { // you were moved (a warp, a death, back from another island): go on where you are
			int was = next;
			if (order == RouteBrain.Order.SET) next = Math.max(0, RouteBrain.nearestOpen(points, done, me));
			else next = RouteBrain.rejoin(points, next, me);
			if (next != was) {
				last = -1;
				ahead();
			}
		}
		lastPos = me;
		double radius = saved.radius();
		// a waypoint that is not right beside you counts only when it lies open to your eye - not through a wall
		Sight.Cells cells = Sight.of(mc.level);
		Vec3 eye = mc.player.getEyePosition();
		IntPredicate seen = i -> {
			RouteText.Point p = points.get(i);
			return Sight.sees(cells, eye.x, eye.y, eye.z, new BlockPos(p.x(), p.y(), p.z()));
		};
		if (order == RouteBrain.Order.SET) {
			int reached = RouteBrain.reachedAny(points, done, me, radius, seen);
			if (reached >= 0) tick(reached, me);
			else {
				int to = RouteBrain.target(points, done, next, me);
				if (to >= 0 && to != next) {
					next = to;
					ahead();
				}
			}
			return true;
		}
		if (last >= 0 && dist(points.get(last), me) > radius) last = -1;
		boolean skip = GlassConfig.get().routeAutoSkip;
		int reached = RouteBrain.reached(points, next, last, dir, me, radius, skip, saved.loop(), seen);
		boolean visit = saved.id().equals(dev.skyglass.mining.ShaftRoutes.SOURCE + "visit"); // mobs and corpses: there you have to stop
		if (reached < 0 && !visit && !back && next != last && before != null && !RouteBrain.jumped(before, me)) { // flown or warped past it between two ticks
			Vec3 by = RouteBrain.closest(points.get(next), before, me);
			RouteText.Point p = points.get(next);
			if (dist(p, by) <= radius && Sight.sees(cells, by.x, by.y + mc.player.getEyeHeight(), by.z, new BlockPos(p.x(), p.y(), p.z()))) reached = next;
		}
		if (reached < 0 && skip && lastReached >= 0 && !visit) { // a mineshaft's gems keep the order of their route
			// nothing ahead - but a waypoint behind you: one step back is just a step back (a block you missed); a second one
			// behind that, and you walk the route the other way round
			int behind = RouteBrain.reachedBehind(points, lastReached, dir, me, radius, saved.loop(), seen);
			if (behind >= 0) {
				lastReached = behind;
				if (++backSteps >= 2) {
					Ghost.drop(ghost());
					dir = -dir;
					reached = behind;
					lapAnchor = -1; // laps are counted anew, the other way round
				}
			}
		}
		if (reached < 0) return true;
		backSteps = 0;
		last = lastReached = reached;
		lap(reached, points.size(), now);
		int to = after(reached, dir, points.size(), saved.loop());
		if (to < 0) stop();
		else {
			next = to;
			ahead();
		}
		return true;
	}

	/** The waypoint reached last, kept after you walked away from it, and how many waypoints behind it you reached since. */
	private static int lastReached = -1, backSteps;

	/** In a set: this waypoint is done. The lap ends when all are; a loop then begins again, anything else is over. */
	private static void tick(int index, Vec3 me) {
		if (index < 0 || index >= done.length || done[index]) return;
		long now = System.currentTimeMillis();
		done[index] = true;
		visited++;
		reachedAt = now;
		if (visited >= done.length) {
			lapTimed(now);
			if (!saved.loop()) {
				stop();
				return;
			}
			java.util.Arrays.fill(done, false);
			done[index] = true; // you stand on it: the new round starts with the others
			visited = 1;
		}
		next = Math.max(0, RouteBrain.nearestOpen(points, done, me));
		ahead();
	}

	/** A waypoint was reached: the lap ends when it is the one the lap began at, and at least half of the route lies in between. */
	private static void lap(int reached, int size, long now) {
		reachedAt = now;
		if (lapAnchor < 0) { // the first waypoint of this run: laps are counted from here
			lapAnchor = reached;
			lapStart = now;
			if (saved.loop()) Ghost.begin(ghost(), saved.name(), now);
			sinceLap = 0;
			return;
		}
		sinceLap++;
		if (saved.loop() && lapDone(reached, lapAnchor, sinceLap, size)) {
			lapTimed(now);
			sinceLap = 0;
			Ghost.end(ghost(), now);
			Ghost.begin(ghost(), saved.name(), now);
		}
	}

	private static void lapTimed(long now) {
		lastLap = now - lapStart;
		lapStart = now;
		bestLap = bestLap == 0 ? lastLap : Math.min(bestLap, lastLap);
		recent[laps++ % recent.length] = lastLap;
	}

	/** What a lap of this route is known by in the ghost race: its waypoints, the way round and where the laps begin. */
	private static String ghost() {
		return "route:" + points.hashCode() + ':' + points.size() + ':' + dir + ':' + lapAnchor;
	}

	static boolean lapDone(int reached, int anchor, int sinceLap, int size) {
		return reached == anchor && sinceLap >= Math.max(2, size / 2);
	}

	/** The average of the last laps (up to five), or 0 before one was timed. */
	static long average(long[] times, int laps) {
		int n = Math.min(laps, times.length);
		if (n <= 0) return 0;
		long sum = 0;
		for (int i = 0; i < n; i++) sum += times[i];
		return sum / n;
	}

	/** The running lap's time (it waits while you are on another island). */
	public static long lapMs() {
		return (awayAt != 0 ? awayAt : System.currentTimeMillis()) - lapStart;
	}

	/** "Lap 1:42  ·  last 3:05  ·  best 2:58  ·  average 3:02  ·  about 1:20 left" - what is known of it. */
	public static String tempo() {
		if (points.isEmpty()) return "";
		long running = lapMs(), avg = average(recent, laps);
		StringBuilder b = new StringBuilder(saved.loop() ? "Lap " : "Time ").append(RouteHud.clock(running));
		if (lastLap > 0) b.append("  ·  last ").append(RouteHud.clock(lastLap)).append("  ·  best ").append(RouteHud.clock(bestLap));
		if (laps > 1) b.append("  ·  average ").append(RouteHud.clock(avg));
		if (avg > running) b.append("  ·  about ").append(RouteHud.clock(avg - running)).append(" left");
		return b.toString();
	}

	/** The route's HUD card ({@link RouteHud}): small while you are in rhythm, larger when you are away from the route. */
	public static void renderHud(net.minecraft.client.gui.GuiGraphicsExtractor g) {
		var mc = Minecraft.getInstance();
		if (!active() || !GlassConfig.get().routeHud || mc.player == null || island == null || here() != island) return;
		RouteHud.render(g, saved, points, next, number(), reachedAt, lapMs(), lastLap);
	}

	private static double dist(RouteText.Point p, Vec3 me) {
		return RouteBrain.dist(p, me);
	}

	private static int nearest(Vec3 me) {
		int best = -1;
		double bd = Double.MAX_VALUE;
		for (int i = 0; i < points.size(); i++) {
			double d = dist(points.get(i), me);
			if (d < bd) {
				bd = d;
				best = i;
			}
		}
		return best;
	}

	/** Called every frame with the other world drawings: the way to the next waypoint and what comes after it. */
	public static void emit() {
		if (points.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		Island now = here();
		if (now == null) return;
		Vec3 me = mc.player.position();
		if (island == null) { // no island named: it becomes the one where you first stand near a waypoint (never your own island)
			if (now == Island.PRIVATE || now == Island.GARDEN) return;
			int near = nearest(me);
			if (near < 0 || dist(points.get(near), me) > BIND) return;
			island = now;
			join(mc, Double.MAX_VALUE);
			ahead();
		}
		if (now != island) return;
		int accent = saved.color() < 0 ? GlassConfig.get().accent & 0xFFFFFF : saved.color();
		if (GlassConfig.get().routePath) { // 5.1: the way as it really is (walk, warp, wall), see RoutePath
			RoutePath.draw(mc, saved, points, labels, next, ahead1, ahead2, accent);
			return;
		}
		RouteText.Point cur = points.get(next);
		if (ahead1 >= 0) {
			RouteText.Point after = points.get(ahead1);
			box(after, colour(after, accent), 0x90, labels[ahead1]);
			if (order != RouteBrain.Order.SET) Gizmos.line(centre(cur), centre(after), 0x80000000 | colour(after, accent), 1.5f).setAlwaysOnTop();
		}
		box(cur, colour(cur, accent), 0xFF, labels[next]);
		Gizmos.line(me.add(0, 0.15, 0), centre(cur), 0xE0000000 | colour(cur, accent), 2.5f).setAlwaysOnTop();
	}

	private static int colour(RouteText.Point p, int accent) {
		return p.rgb() >= 0 ? p.rgb() : accent;
	}

	private static Vec3 centre(RouteText.Point p) {
		return new Vec3(p.x() + 0.5, p.y() + 0.5, p.z() + 0.5);
	}

	private static void box(RouteText.Point p, int rgb, int alpha, String label) {
		Gizmos.cuboid(new AABB(p.x(), p.y(), p.z(), p.x() + 1, p.y() + 1, p.z() + 1), GizmoStyle.strokeAndFill(alpha << 24 | rgb, alpha == 0xFF ? 2.2f : 1.4f, (alpha / 5) << 24 | rgb))
				.setAlwaysOnTop();
		if (label != null)
			Gizmos.billboardText(label, new Vec3(p.x() + 0.5, p.y() + 1.45, p.z() + 0.5), TextGizmo.Style.forColorAndCentered(alpha << 24 | 0xFFFFFF).withScale(alpha == 0xFF ? 0.6f : 0.42f))
					.setAlwaysOnTop();
	}
}
