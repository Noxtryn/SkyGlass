package dev.skyglass.nav;

import dev.skyglass.ai.RouteText;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Tracks the active route on its island and renders navigation hints and progress. */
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

	public static boolean active() {
		return !points.isEmpty();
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
		next = 0;
		last = -1;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && (island == null || island == here())) { // start at the waypoint that is closest, if one is near
			int near = nearest(mc.player.position());
			if (near >= 0 && dist(points.get(near), mc.player.position()) < 60) next = near;
		}
		return "Route loaded: " + RouteText.count(points) + (island != null ? " - it shows in the " + island.display : "") + ". /sg route stop ends it.";
	}

	public static void stop() {
		saved = null;
		points = List.of();
		labels = new String[0];
		island = null;
		next = 0;
	}

	/** Moves on by {@code by} waypoints (negative: back). */
	public static void skip(int by) {
		if (points.isEmpty()) return;
		next = saved.loop() ? Math.floorMod(next + by, points.size()) : Math.clamp(next + by, 0, points.size() - 1);
		last = -1;
	}

	/** Makes this island the route's (when the answer did not say which one it is for). */
	public static void bindHere() {
		Island h = here();
		if (h != null) island = h;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && !points.isEmpty()) next = Math.max(0, nearest(mc.player.position()));
	}

	/** One line for {@code /skyglass route}. */
	public static String status() {
		if (points.isEmpty()) return "No route loaded. Open the waypoint library with /sg wp.";
		RouteText.Point p = points.get(next);
		return "Route: waypoint " + (next + 1) + " of " + points.size() + " at " + p.x() + " " + p.y() + " " + p.z()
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

	public static void tick(Minecraft mc) {
		if (!active() || mc.player == null || island == null || here() != island) return;
		Vec3 me = mc.player.position();
		if (last >= 0 && dist(points.get(last), me) > saved.radius()) last = -1;
		int reached = reached(points, next, last, me, saved.radius(), GlassConfig.get().routeAutoSkip, saved.loop());
		if (reached < 0) return;
		last = reached;
		if (!saved.loop() && reached == points.size() - 1) stop();
		else next = (reached + 1) % points.size();
	}

	static int reached(List<RouteText.Point> points, int next, int last, Vec3 me, double radius, boolean autoSkip, boolean loop) {
		if (next != last && dist(points.get(next), me) <= radius) return next;
		if (!autoSkip) return -1;
		int best = -1;
		double closest = radius;
		for (int step = 1; step <= Math.min(12, points.size() - 1); step++) {
			int index = next + step;
			if (index >= points.size() && !loop) break;
			index %= points.size();
			if (index == last) continue;
			double distance = dist(points.get(index), me);
			if (distance < closest) {
				best = index;
				closest = distance;
			}
		}
		return best;
	}

	public static void renderHud(net.minecraft.client.gui.GuiGraphicsExtractor g) {
		var mc = Minecraft.getInstance();
		if (!active() || !GlassConfig.get().routeHud || mc.player == null || island == null || here() != island) return;
		var p = points.get(next);
		dev.skyglass.ui.Widget.of("route", dev.skyglass.ui.Symbols.ARROW, dev.skyglass.ui.Ui.BLUE, "Waypoints", 145)
				.trailing((next + 1) + "/" + points.size())
				.bar(p.name().isBlank() ? saved.name() : p.name(), Math.round(dist(p, mc.player.position())) + " m", (next + 1f) / points.size())
				.show(g, mc.font, 8, 92);
	}

	private static double dist(RouteText.Point p, Vec3 me) {
		double dx = p.x() + 0.5 - me.x, dy = p.y() + 0.5 - me.y, dz = p.z() + 0.5 - me.z;
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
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

	/** Called every frame with the other world drawings: moves on when you stand at the waypoint, then draws three of them. */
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
			next = near;
		}
		if (now != island) return;
		int n = points.size();
		int accent = saved.color() < 0 ? GlassConfig.get().accent & 0xFFFFFF : saved.color();
		RouteText.Point cur = points.get(next);
		if (n > 1) {
			RouteText.Point prev = points.get(Math.floorMod(next - 1, n)), after = points.get((next + 1) % n);
			if (n > 2 && (saved.loop() || next > 0)) box(prev, colour(prev, accent), 0x50, null);
			if (saved.loop() || next + 1 < n) {
				box(after, colour(after, accent), 0x90, labels[(next + 1) % n]);
				Gizmos.line(centre(cur), centre(after), 0x80000000 | colour(after, accent), 1.5f).setAlwaysOnTop();
			}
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
