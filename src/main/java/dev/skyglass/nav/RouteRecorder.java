package dev.skyglass.nav;

import dev.skyglass.ai.RouteText;
import dev.skyglass.ai.RouteText.Point;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.nav.RouteLibrary.Saved;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.phys.Vec3;

/**
 * Records a route while you play it (5.2): a key adds the block you stand on as the next waypoint, another one takes the last one
 * back, and - when the switch is on - every warp adds one by itself: walk or warp your route once and it is in the library.
 * Recording goes into a route of the library - a new one, or the one you are editing ("Record" in the editor) - and is saved with
 * every waypoint, so nothing is lost when the game closes.
 * <p>It only writes down where you were. While it records, the waypoints so far are drawn in the world, numbered, the last one
 * bright. What it says is the short answer to your own key ({@code LuckShow.say}), never a chat line.
 */
public final class RouteRecorder {
	private RouteRecorder() {
	}

	/** A move of this many blocks in one tick is a warp, not a step. */
	static final double WARP = 8;
	private static final int GREEN = 0x6BE68A, GREY = 0x9CA8BC, RED = 0xFF6B5E;

	private static String recording;
	private static Vec3 lastPos;
	private static int settle;
	private static boolean pending;

	public static boolean active() {
		return recording != null && RouteLibrary.lookup(recording) != null;
	}

	/** Whether this route is the one being recorded into. */
	public static boolean into(String id) {
		return recording != null && recording.equals(id) && active();
	}

	// ------------------------------------------------------------------------------------------------ deciding (no game needed)

	/** "Recorded route", "Recorded route 2", ... - the first name no route has yet. */
	static String name(List<String> taken) {
		for (int i = 1; i < 1000; i++) {
			String n = i == 1 ? "Recorded route" : "Recorded route " + i;
			if (!taken.contains(n)) return n;
		}
		return "Recorded route";
	}

	/** Whether a new waypoint belongs at {@code at}: not on the last one again (the same block, or right beside it). */
	static boolean fresh(List<Point> points, int x, int y, int z) {
		if (points.isEmpty()) return true;
		Point last = points.getLast();
		return Math.abs(last.x() - x) > 1 || Math.abs(last.y() - y) > 1 || Math.abs(last.z() - z) > 1;
	}

	static boolean warped(Vec3 before, Vec3 now) {
		return before != null && before.distanceToSqr(now) > WARP * WARP;
	}

	// ------------------------------------------------------------------------------------------------ the keys

	private static void say(String text, int rgb) {
		dev.skyglass.gui.LuckShow.say(text, rgb);
	}

	/** The key "Record a route": starts a new route, or stops the recording. */
	public static void toggle() {
		if (active()) {
			Saved route = RouteLibrary.lookup(recording);
			recording = null;
			say("Recording stopped: " + route.points().size() + " waypoints in \"" + route.name() + "\" - /sg wp", GREY);
			return;
		}
		start(null);
	}

	/** Starts recording into {@code route} (null: a new one on the island you are on). */
	public static void start(Saved route) {
		try {
			if (route == null) {
				List<String> names = RouteLibrary.all().stream().map(Saved::name).toList();
				route = RouteLibrary.marker(name(names), Waypoints.island(), List.of()); // no loop until you say so
			}
			if (RouteLibrary.lookup(route.id()) == null) RouteLibrary.put(route);
			recording = route.id();
			lastPos = null;
			pending = false;
			say("Recording \"" + route.name() + "\" - your key adds a waypoint" + (GlassConfig.get().routeRecordWarps ? ", every warp adds one too" : ""), GREEN);
		} catch (IllegalStateException e) {
			say(e.getMessage(), RED);
		}
	}

	public static void stop() {
		recording = null;
	}

	/** The key "Add a waypoint": the block you stand on goes to the route (the first press starts a recording). */
	public static void add() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		if (!active()) start(null);
		if (!active()) return;
		place(mc, true);
	}

	/** The key "Take back the last waypoint". */
	public static void undo() {
		if (!active()) {
			say("No route is being recorded", GREY);
			return;
		}
		Saved route = RouteLibrary.lookup(recording);
		if (route.points().isEmpty()) {
			say("Nothing to take back", GREY);
			return;
		}
		try {
			List<Point> points = new ArrayList<>(route.points());
			points.removeLast();
			RouteLibrary.put(route.withPoints(points));
			say("Waypoint " + (points.size() + 1) + " taken back", GREY);
		} catch (IllegalStateException e) {
			say(e.getMessage(), RED);
		}
	}

	/** The block you stand on (the one under your feet when it is solid, else the one you are in). */
	private static BlockPos standing(Minecraft mc) {
		BlockPos feet = mc.player.blockPosition(), below = feet.below();
		return mc.level != null && !mc.level.getBlockState(below).getCollisionShape(mc.level, below).isEmpty() ? below : feet;
	}

	private static void place(Minecraft mc, boolean byKey) {
		Saved route = RouteLibrary.lookup(recording);
		BlockPos at = standing(mc);
		if (!fresh(route.points(), at.getX(), at.getY(), at.getZ())) {
			if (byKey) say("That is waypoint " + route.points().size() + " already", GREY);
			return;
		}
		if (route.points().size() >= RouteText.MAX_POINTS) {
			say("A route holds up to " + RouteText.MAX_POINTS + " waypoints", RED);
			return;
		}
		try {
			List<Point> points = new ArrayList<>(route.points());
			points.add(new Point(at.getX(), at.getY(), at.getZ(), Integer.toString(points.size() + 1), -1));
			RouteLibrary.put(route.withPoints(points));
			say("Waypoint " + points.size() + (byKey ? " added" : " added (warp)"), GREEN);
		} catch (IllegalStateException e) {
			say(e.getMessage(), RED);
		}
	}

	// ------------------------------------------------------------------------------------------------ each tick, each frame

	/** A warp while recording: once you stand again, where you landed becomes a waypoint. */
	public static void tick(Minecraft mc) {
		if (mc.player == null || !active()) {
			lastPos = null;
			return;
		}
		Vec3 me = mc.player.position();
		if (GlassConfig.get().routeRecordWarps && warped(lastPos, me)) {
			pending = true;
			settle = 0;
		}
		lastPos = me;
		if (!pending) return;
		if (!mc.player.onGround()) { // still flying from the warp
			settle = 0;
			return;
		}
		if (++settle >= 3) {
			pending = false;
			place(mc, false);
		}
	}

	/** While recording: the waypoints so far in the world - the last thirty, joined, the newest bright. */
	public static void emit() {
		if (!active()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		Saved route = RouteLibrary.lookup(recording);
		List<Point> points = route.points();
		int n = points.size(), from = Math.max(0, n - 30);
		Vec3 before = null;
		for (int i = from; i < n; i++) {
			Point p = points.get(i);
			boolean newest = i == n - 1;
			Vec3 top = new Vec3(p.x() + 0.5, p.y() + 1.03, p.z() + 0.5);
			if (top.distanceToSqr(mc.player.position()) > 96 * 96) {
				before = null;
				continue;
			}
			Gizmos.circle(top, newest ? 0.7f : 0.5f, GizmoStyle.stroke((newest ? 0xFF000000 : 0x90000000) | GREEN, newest ? 2.5f : 1.5f)).setAlwaysOnTop();
			Gizmos.billboardText(Integer.toString(i + 1), top.add(0, 0.5, 0), TextGizmo.Style.forColorAndCentered(newest ? 0xFFFFFFFF : 0xB0FFFFFF).withScale(newest ? 0.55f : 0.4f)).setAlwaysOnTop();
			if (before != null) Gizmos.line(before, top, 0x70000000 | GREEN, 1.5f).setAlwaysOnTop();
			before = top;
		}
	}
}
