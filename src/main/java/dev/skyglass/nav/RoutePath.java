package dev.skyglass.nav;

import dev.skyglass.ai.RouteText.Point;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The technical path of a route (docs/ROUTES-DASHBOARD.md, R3): the way to the next waypoint as it really is, not a line through
 * the rock. What kind of way it is, is read from the world:
 * <ul>
 * <li><b>walk</b> - a path on foot was found ({@link Pathfinder}, jumps included): a solid line along it, with arrows that run
 * the way you go;</li>
 * <li><b>warp</b> - the waypoint's block lies open to your eye ({@link Sight}) and walking is no shorter way: a dashed straight
 * line (teleport, fly, or just walk it);</li>
 * <li><b>wall</b> - neither: a dotted line up to the first block in the way, which is framed;</li>
 * <li><b>far</b> - too far to know (the world there may not be loaded): a faint line.</li>
 * </ul>
 * Marks every ten blocks say how far it still is. The waypoint itself is a thin frame with a pillar;
 * of the two after it the first has a faint frame, joined by a dashed line where one is seen from the other (1.1.2027: no rings any more).
 * <p>It only draws. The search runs on the game's own thread a little each tick (the world is read there), is given up after two
 * seconds, and is started again only when you leave the path, the waypoint changes or eight seconds have passed. While you are on the way,
 * the way from this waypoint to the one after it is searched as well, so it is there the moment you reach this one. What is seen is
 * looked up twice a second, not every frame.
 */
final class RoutePath {
	private RoutePath() {
	}

	enum Kind {
		WALK, WARP, WALL, FAR
	}

	private static final double FAR = 96, OFF_PATH = 4.5;

	// the way on foot to the waypoint `walkFor` of `walkRoute` (null: none found)
	private static Pathfinder search;
	private static List<Vec3> walk;
	private static double[] along = new double[0];
	private static Object walkRoute, searchRoute;
	private static int walkFor = -1, searchFor = -1, searchTicks;
	private static long plannedAt;
	private static Vec3 plannedFrom;
	// what the eye sees, looked up every ten ticks
	private static boolean sees, loaded;
	private static BlockPos wall;
	private static final boolean[] aheadSees = new boolean[2];
	private static int sightTick;
	private static Object sightRoute;
	private static int sightFor = -1;

	static void clear() {
		travel.clear();
		search = lead = null;
		leadWalk = null;
		leadRoute = null;
		leadFor = -1;
		walk = null;
		walkRoute = searchRoute = sightRoute = null;
		walkFor = searchFor = sightFor = -1;
		wall = null;
		sees = false;
	}

	// ------------------------------------------------------------------------------------------------ deciding (no game needed)

	/**
	 * The kind of the way to the next waypoint. Walking wins when the block is not seen, or when the way on foot is not much longer
	 * than the straight line; an open block that is a long way round on foot is a warp.
	 */
	static Kind decide(boolean inReach, boolean sees, boolean walkable, double walkLength, double straight) {
		if (!inReach) return Kind.FAR;
		if (walkable && (!sees || walkLength <= straight * 1.6 + 4)) return Kind.WALK;
		return sees ? Kind.WARP : Kind.WALL;
	}

	/** The first cell on the straight line from a to b that is not free, or null (looked at every fifth of a block). */
	static BlockPos firstWall(Sight.Cells cells, Vec3 a, Vec3 b) {
		double dx = b.x - a.x, dy = b.y - a.y, dz = b.z - a.z;
		int steps = (int) Math.ceil(Math.sqrt(dx * dx + dy * dy + dz * dz) / 0.2);
		int lx = Integer.MIN_VALUE, ly = 0, lz = 0, ex = (int) Math.floor(b.x), ey = (int) Math.floor(b.y), ez = (int) Math.floor(b.z);
		for (int i = 1; i < steps; i++) {
			double t = i / (double) steps;
			int x = (int) Math.floor(a.x + dx * t), y = (int) Math.floor(a.y + dy * t), z = (int) Math.floor(a.z + dz * t);
			if (x == lx && y == ly && z == lz) continue;
			lx = x;
			ly = y;
			lz = z;
			if (x == ex && y == ey && z == ez) return null; // the waypoint's own block is no wall
			if (!cells.passable(x, y, z)) return new BlockPos(x, y, z);
		}
		return null;
	}

	/** How far along each point of a line is from its first one. */
	static double[] lengths(List<Vec3> line) {
		double[] out = new double[line.size()];
		for (int i = 1; i < out.length; i++) out[i] = out[i - 1] + line.get(i).distanceTo(line.get(i - 1));
		return out;
	}

	/** The spot {@code s} blocks along the line (clamped to its ends). */
	static Vec3 at(List<Vec3> line, double[] lengths, double s) {
		if (line.isEmpty()) return Vec3.ZERO;
		if (s <= 0) return line.getFirst();
		for (int i = 1; i < lengths.length; i++) {
			if (s <= lengths[i]) {
				double seg = lengths[i] - lengths[i - 1];
				return seg < 1e-6 ? line.get(i) : line.get(i - 1).lerp(line.get(i), (s - lengths[i - 1]) / seg);
			}
		}
		return line.getLast();
	}

	/** The point of the line closest to {@code me}: its index. */
	static int nearest(List<Vec3> line, Vec3 me) {
		int best = 0;
		double bd = Double.MAX_VALUE;
		for (int i = 0; i < line.size(); i++) {
			double d = line.get(i).distanceToSqr(me);
			if (d < bd) {
				bd = d;
				best = i;
			}
		}
		return best;
	}

	// ------------------------------------------------------------------------------------------------ each tick

	private static Vec3 centre(Point p) {
		return new Vec3(p.x() + 0.5, p.y() + 0.5, p.z() + 0.5);
	}

	private static BlockPos block(Point p) {
		return new BlockPos(p.x(), p.y(), p.z());
	}

	/** Once a tick while a route is followed on its island: looks, and searches a little. */
	static void tick(Minecraft mc, RouteLibrary.Saved route, List<Point> points, int next, int ahead1, int ahead2) {
		ClientLevel level = mc.level;
		if (level == null || mc.player == null || points.isEmpty()) return;
		Point target = points.get(next);
		Vec3 me = mc.player.position();
		double dist = me.distanceTo(centre(target));
		boolean changed = sightRoute != route || sightFor != next;
		if (changed || ++sightTick >= 10) look(mc, level, route, points, next, ahead1, ahead2, dist);
		// 5.5: Etherwarp chains to the waypoint, and what the hotbar can do (see TravelGuide)
		travel.tick(mc, feet(target), route.radius(), dev.skyglass.config.GlassConfig.get().navFly);
		if (!loaded || dist > FAR) { // too far to plan: nothing to search
			search = lead = null;
			if (leadWalk == null) leadFor = -1; // a search that was broken off begins again
			walk = null;
			return;
		}
		if (search != null) {
			if (searchRoute != route || searchFor != next) search = null;
			else {
				step(mc, route, next);
				return;
			}
		}
		if ((walkRoute != route || walkFor != next) && leadRoute == route && leadFor == next && leadWalk != null) { // searched on the way here
			walk = leadWalk;
			along = lengths(walk);
			walkRoute = route;
			walkFor = next;
			walkFly = leadFly;
			plannedAt = 0; // shown at once, and searched again from where you really stand
		}
		long ms = System.currentTimeMillis();
		boolean mine = walkRoute == route && walkFor == next;
		boolean off = mine && walk != null && walk.get(nearest(walk, me)).distanceTo(me) > OFF_PATH;
		// a way that was found is looked for again every eight seconds (the world changes); where none was found (a warp route),
		// only after you moved six blocks or twenty seconds passed - such a search is the long kind
		boolean none = mine && walk == null;
		boolean due = none ? ms - plannedAt > 20_000 || plannedFrom == null || plannedFrom.distanceToSqr(me) > 36 : ms - plannedAt > 8000;
		if (!mine || off || due) {
			plannedAt = ms;
			plannedFrom = me;
			searchRoute = route;
			searchFor = next;
			searchTicks = 0;
			if (!mine) walk = null; // another waypoint: the old path leads somewhere else
			// with Aspect of the End / Void in the hotbar the way through the air, else on foot (jumps included)
			searchFly = dev.skyglass.config.GlassConfig.get().navFly && travel.tools().instant() > 0;
			search = new Pathfinder(level, mc.player.blockPosition(), block(target), Math.max(1.2, route.radius()), searchFly, null, !searchFly);
			step(mc, route, next); // a short way is there in the same tick
		} else if (ahead1 >= 0) lead(level, route, points, next, ahead1);
	}

	/** Searches on for a moment: up to two milliseconds a tick, less while the frames are short. */
	private static void step(Minecraft mc, RouteLibrary.Saved route, int next) {
		run(search, mc.getFps() < 90 ? 1_200_000L : 2_000_000L);
		if (search.done || ++searchTicks > 40) found(route, next);
	}

	private static void run(Pathfinder s, long budget) {
		long t0 = System.nanoTime();
		do s.step(300);
		while (!s.done && System.nanoTime() - t0 < budget);
	}

	// the way from this waypoint to the one after it, searched while you are still on the way here
	private static Pathfinder lead;
	private static List<Vec3> leadWalk;
	private static Object leadRoute;
	private static int leadFor = -1, leadTicks;
	private static boolean leadFly;

	private static void lead(ClientLevel level, RouteLibrary.Saved route, List<Point> points, int next, int after) {
		if (leadRoute != route || leadFor != after) {
			leadRoute = route;
			leadFor = after;
			leadWalk = null;
			lead = null;
			leadTicks = 0;
			BlockPos from = block(points.get(next)), to = block(points.get(after));
			if (!level.isLoaded(to) || centre(points.get(next)).distanceTo(centre(points.get(after))) > FAR) return;
			Sight.Cells cells = Sight.of(level);
			if (!cells.passable(from.getX(), from.getY(), from.getZ())) from = from.above(); // a block you stand on
			if (!cells.passable(from.getX(), from.getY(), from.getZ())) return;
			leadFly = dev.skyglass.config.GlassConfig.get().navFly && travel.tools().instant() > 0;
			lead = new Pathfinder(level, from, to, Math.max(1.2, route.radius()), leadFly, null, !leadFly);
		}
		if (lead == null) return;
		run(lead, 600_000L);
		if (!lead.done && ++leadTicks <= 40) return;
		leadWalk = way(lead, leadFly);
		lead = null;
	}

	private static final TravelGuide travel = new TravelGuide();
	private static boolean searchFly, walkFly;

	private static Vec3 feet(Point p) {
		return new Vec3(p.x() + 0.5, p.y(), p.z() + 0.5);
	}

	private static void found(RouteLibrary.Saved route, int next) {
		Pathfinder s = search;
		search = null;
		walkRoute = route;
		walkFor = next;
		walkFly = searchFly;
		walk = way(s, searchFly);
		along = walk == null ? new double[0] : lengths(walk);
	}

	private static List<Vec3> way(Pathfinder s, boolean fly) {
		return s.done && s.reached && s.path.size() > 1 ? (fly ? s.pullFly(s.path) : s.pull(Pathfinder.smooth(s.path))) : null;
	}

	/** What is seen from where you stand: the waypoint's block, the first block in the way, and each of the next two from the one before. */
	private static void look(Minecraft mc, ClientLevel level, RouteLibrary.Saved route, List<Point> points, int next, int ahead1, int ahead2, double dist) {
		sightTick = 0;
		sightRoute = route;
		sightFor = next;
		Point target = points.get(next);
		BlockPos at = block(target);
		loaded = level.isLoaded(at);
		wall = null;
		sees = false;
		aheadSees[0] = aheadSees[1] = false;
		if (!loaded || dist > FAR) return;
		Sight.Cells cells = Sight.of(level);
		Vec3 eye = mc.player.getEyePosition();
		sees = Sight.sees(cells, eye.x, eye.y, eye.z, at);
		if (!sees) wall = firstWall(cells, eye, centre(target));
		int[] chain = {next, ahead1, ahead2};
		for (int k = 0; k < 2; k++) { // standing on one waypoint, is the one after it open to the eye?
			if (chain[k + 1] < 0) break;
			Point from = points.get(chain[k]), to = points.get(chain[k + 1]);
			if (!level.isLoaded(block(to)) || centre(from).distanceTo(centre(to)) > FAR) break;
			aheadSees[k] = Sight.sees(cells, from.x() + 0.5, from.y() + 2.62, from.z() + 0.5, block(to));
		}
	}

	// ------------------------------------------------------------------------------------------------ drawing

	private static float flow() {
		return (System.currentTimeMillis() % 100_000L) / 1000f;
	}

	/** A straight line as dashes that run toward b ({@code dash} long, {@code gap} apart; at most 48 of them). */
	private static void dashed(Vec3 a, Vec3 b, double dash, double gap, int argb, float width, boolean moving) {
		double len = a.distanceTo(b);
		if (len < 0.05) return;
		double period = dash + gap;
		if (len / period > 48) { // a long line: longer dashes, not more of them
			double f = len / period / 48;
			dash *= f;
			gap *= f;
			period = dash + gap;
		}
		Vec3 dir = b.subtract(a).scale(1 / len);
		double start = moving ? (flow() * 2.2) % period - period : 0;
		for (double s = start; s < len; s += period) {
			double from = Math.max(0, s), to = Math.min(len, s + dash);
			if (to - from < 0.02) continue;
			Gizmos.line(a.add(dir.scale(from)), a.add(dir.scale(to)), argb, width).setAlwaysOnTop();
		}
	}

	/** The way to the next waypoint and what comes after it. {@code labels}: the words over the waypoints. */
	static void draw(Minecraft mc, RouteLibrary.Saved route, List<Point> points, String[] labels, int next, int ahead1, int ahead2, int accent) {
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 me = mc.player.getPosition(pt).add(0, 0.15, 0);
		int n = points.size();
		Point target = points.get(next);
		Vec3 goal = centre(target);
		int rgb = target.rgb() >= 0 ? target.rgb() : accent;
		double straight = me.distanceTo(goal);
		boolean mine = walk != null && walkRoute == route && walkFor == next && walk.size() > 1;
		int from = mine ? nearest(walk, me) : 0;
		double walkLeft = mine ? along[along.length - 1] - along[from] + walk.get(from).distanceTo(me) : 0;
		Kind kind = decide(loaded && straight <= FAR, sees, mine, walkLeft, straight);
		if (kind == Kind.WALL && search != null && (walkRoute != route || walkFor != next)) kind = Kind.FAR; // still searching: no wall is claimed yet
		double left = kind == Kind.WALK ? walkLeft : straight;
		// 5.5: the warps, when they are clearly quicker than this way (on foot, through the air, or straight over)
		double speed = walkFly ? TravelGuide.flySpeed(mc.player, travel.tools()) : TravelGuide.walkSpeed(mc.player);
		double seconds = kind == Kind.WALK ? walkLeft / speed : kind == Kind.WARP ? straight / TravelGuide.flySpeed(mc.player, travel.tools()) : Double.POSITIVE_INFINITY;
		boolean warps = travel.better(mc.player, seconds);
		if (warps) travel.draw(mc, feet(target));
		else switch (kind) {
			case WALK -> {
				// the thick rainbow band of /sg comm (asked for, 5.5), with arrows that run along the way, one every four blocks
				double shift = Band.shift();
				double walked = Band.straight(me, walk.get(from), 0, shift);
				Band.line(walk, from, walked, FAR, shift);
				double offset = (flow() * 3.0) % 4.0, total = along[along.length - 1];
				for (double s = along[from] + offset; s < Math.min(total - 0.8, along[from] + 40); s += 4)
					Gizmos.arrow(at(walk, along, s).add(0, 0.25, 0), at(walk, along, s + 0.7).add(0, 0.25, 0), 0xFFFFFFFF, 2f).setAlwaysOnTop();
			}
			case WARP -> Band.straight(me, goal, 0, Band.shift());
			case WALL -> {
				Vec3 stop = wall == null ? goal : Vec3.atCenterOf(wall);
				dashed(me, stop, 0.16, 0.5, 0xC0000000 | rgb, 5f, false);
				if (wall != null) {
					dashed(stop, goal, 0.16, 0.9, 0x60000000 | rgb, 1.5f, false);
					Gizmos.cuboid(new AABB(wall).inflate(0.01), GizmoStyle.strokeAndFill(0xFFFF6B5E, 2f, 0x30FF6B5E)).setAlwaysOnTop();
					if (route.island() != null && RouteArt.digs(route.island()))
						Gizmos.billboardText("dig", Vec3.atCenterOf(wall).add(0, 0.9, 0), TextGizmo.Style.forColorAndCentered(0xFFFF6B5E).withScale(0.4f)).setAlwaysOnTop();
				}
			}
			default -> Gizmos.line(me, goal, 0x90000000 | rgb, 4f).setAlwaysOnTop();
		}
		// how far it still is: a mark every ten blocks, counted from the waypoint (so the marks stand still while you move)
		if (kind != Kind.FAR && !warps) {
			for (int m = 10; m < left - 3 && m <= 50; m += 10) {
				Vec3 spot = kind == Kind.WALK ? at(walk, along, along[along.length - 1] - m) : goal.add(me.subtract(goal).scale(m / straight));
				Gizmos.point(spot, 0xFFFFFFFF, 5f).setAlwaysOnTop();
				Gizmos.billboardText(m + " m", spot.add(0, 0.45, 0), TextGizmo.Style.forColorAndCentered(0xC0FFFFFF).withScale(0.32f)).setAlwaysOnTop();
			}
		}
		// the waypoint: its block framed, a pillar, its words and the distance
		Gizmos.cuboid(new AABB(target.x(), target.y(), target.z(), target.x() + 1, target.y() + 1, target.z() + 1), GizmoStyle.strokeAndFill(0xFF000000 | rgb, 2f, 0x28000000 | rgb)).setAlwaysOnTop();
		Vec3 top = new Vec3(target.x() + 0.5, target.y() + 1.03, target.z() + 0.5);
		Gizmos.line(top, top.add(0, 3.2, 0), 0x90000000 | rgb, 2f).setAlwaysOnTop();
		Gizmos.billboardText(labels[next] + "  ·  " + Math.round(straight) + " m", top.add(0, 0.55, 0), TextGizmo.Style.forColorAndCentered(0xFFFFFFFF).withScale(0.6f)).setAlwaysOnTop();
		// the two after it: a faint frame for the first; a dashed line where one is seen from the one before, a faint one where not
		int[] chain = {next, ahead1, ahead2};
		for (int k = 0; k < 2 && n > 1; k++) {
			if (chain[k + 1] < 0) break;
			int b = chain[k + 1];
			Point pa = points.get(chain[k]), pb = points.get(b);
			int c = pb.rgb() >= 0 ? pb.rgb() : accent, alpha = k == 0 ? 0x90 : 0x55;
			Vec3 ca = centre(pa), cb = centre(pb);
			if (aheadSees[k]) dashed(ca, cb, 0.5, 0.5, alpha << 24 | c, 1.5f, false);
			else Gizmos.line(ca, cb, (alpha / 2) << 24 | c, 1.2f).setAlwaysOnTop();
			if (k == 0) Gizmos.cuboid(new AABB(pb.x(), pb.y(), pb.z(), pb.x() + 1, pb.y() + 1, pb.z() + 1), GizmoStyle.stroke(alpha << 24 | c, 1.5f)).setAlwaysOnTop();
			Gizmos.billboardText(labels[b], cb.add(0, 1.0, 0), TextGizmo.Style.forColorAndCentered(alpha << 24 | 0xFFFFFF).withScale(0.42f)).setAlwaysOnTop();
		}
	}
}
