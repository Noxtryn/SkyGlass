package dev.skyglass.nav;

import dev.skyglass.pace.Beat;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Guides you to one target at a time: a glass line on the ground along a walkable path (see {@link Pathfinder}), a box and a label at the
 * target, and a small capsule at the top of the screen with an arrow, the name and the distance. The path is planned again when you leave
 * it, when the target moves, and while it only gets close (the target not loaded yet) once you walked on or after a few seconds - less
 * often while it gets no closer. Arriving ends it; so does {@code /skyglass goto stop}, and so does being on another island for five
 * seconds (the target's point belongs to the island it was set on). Waypoints, fairy souls, pests and commission areas all go through here.
 */
public final class Navigator {
	private Navigator() {
	}

	public record Target(String name, Vec3 pos, int color, double reach, boolean keep) {
	}

	private static Target target;
	/** A target that is marked in the world by something else already: it gets the path and the label, but no box. */
	private static Target plain;

	public static void plain(Target t) {
		plain = t;
	}

	/**
	 * A point on the way of a longer route ({@link IslandGraph}) and the route after it: the line goes on along it, the box and the label
	 * stand at its end - that is where you are going -, and the capsule counts the whole way that is left.
	 */
	private static Target via;
	private static List<Vec3> viaRest = List.of();
	private static double viaLength;

	/**
	 * (23.12.2026) The route's own line, from where you are over the point and on: from path point to path point you can always walk. It is
	 * shown until the search has the exact way there, and stays when the search finds none. Empty: only what the search finds.
	 */
	private static List<Vec3> viaOwn = List.of();
	/** The path on screen is {@link #viaOwn}. */
	private static boolean own;

	/** Call it before the point is set as the target; {@code rest}: the points after it, the last one is the goal. */
	public static void via(Target t, List<Vec3> rest) {
		via(t, List.of(), rest);
	}

	/** The same with the route's own line ({@link #viaOwn}). */
	static void via(Target t, List<Vec3> line, List<Vec3> rest) {
		via = t;
		viaOwn = line;
		viaRest = rest;
		viaLength = 0;
		Vec3 a = t.pos();
		for (Vec3 b : rest) {
			viaLength += a.distanceTo(b);
			a = b;
		}
	}

	/** (23.12.2026) A target whose box and label do not stand where the way ends, but beside it: a fairy soul, seen from its path point. */
	private static Target markFor;
	private static Vec3 markAt = Vec3.ZERO;

	static void mark(Target t, Vec3 at) {
		markFor = t;
		markAt = at;
	}

	/**
	 * A target that is a block you have to see (1.59.25, a vein to mine): the path ends where the block lies open, not at the nearest
	 * spot on the wrong side of a wall.
	 */
	private static Target sightFor;
	private static BlockPos sightBlock;

	public static void sight(Target t, BlockPos block) {
		sightFor = t;
		sightBlock = block;
	}

	/** A target that is always walked to (1.59.27): its search keeps to the ground, whatever "teleport ways" is set to. */
	private static Target walkFor;

	public static void walk(Target t) {
		walkFor = t;
	}

	/** A target whose way goes through the air (2.5: the Dwarven Mines' commissions - Aspect of the End, flying): fly mode always. */
	private static Target flyFor;

	public static void fly(Target t) {
		flyFor = t;
	}

	/** A target whose way may lead over jumps (1.59.28, see {@link Pathfinder}): for places you cross by parkour. */
	private static Target jumpFor;

	public static void jumps(Target t) {
		jumpFor = t;
	}

	/**
	 * The last search for this target ended without finding the way (too far, walled in, or not loaded yet). One that began in the air - you
	 * jumped, fell or flew - says nothing: it is made again once you stand.
	 */
	private static Target finishedFor;
	private static boolean finishedOk, inAir;

	public static boolean failed(Target t) {
		return t != null && t == finishedFor && !finishedOk && !inAir;
	}

	private static boolean stands(Minecraft mc) {
		return mc.player.onGround() || mc.player.isInWater() || mc.player.onClimbable();
	}

	private static boolean searchFly;
	private static Pathfinder search;
	/** The route after the point the search is for ({@link #via}), empty when it is for the goal itself. */
	private static List<Vec3> searchRest = List.of();
	private static List<Vec3> path = List.of();
	/** How far along the path each of its points is, and the path at chest height (made when first drawn) - both once per path. */
	private static double[] along = new double[0];
	private static List<Vec3> lifted;
	private static boolean partial;
	/** Nothing is between the end of the path - or you, without one - and the target: only then a straight line is drawn there. */
	private static boolean clear;
	private static long plannedAt, doneAt;
	private static Vec3 plannedTo, plannedFrom;
	/** A path that does not reach: how long until it is planned again (3, 6, 12 s while it gets no closer), and how close it came. */
	private static long backoff = 3000;
	private static double partialDist = Double.MAX_VALUE;
	private static int nearIdx;
	private static boolean nearKnown;
	/** The island the target was set on, and how many ticks you have been elsewhere since. */
	private static Island island = Island.UNKNOWN;
	private static int elsewhere;
	/** How far ahead of you the line is drawn (1.56.29: every point to the end, in every frame - 1,200 lines for 300 blocks). */
	private static final double AHEAD = 96;
	private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

	public static void init() {
		Beat.end("nav.Navigator", Navigator::tick);
		TravelStats.init(); // 5.5: the way planner's times and the warp's eye height, measured
	}

	public static Target target() {
		return target;
	}

	public static void go(Target t) {
		target = t;
		search = null;
		setPath(List.of());
		partial = false;
		Minecraft mc = Minecraft.getInstance();
		clear = !ownLine() && mc.level != null && mc.player != null && open(mc.level, mc.player.getEyePosition(), t.pos());
		plannedTo = null;
		backoff = 3000;
		partialDist = Double.MAX_VALUE;
		island = here();
		elsewhere = 0;
	}

	/** Shows the route's own line, when the target has one; whether it does. */
	private static boolean ownLine() {
		own = target == via && viaOwn.size() > 1;
		if (!own) return false;
		List<Vec3> l = onward(List.of(viaOwn.getFirst().add(0, 0.12, 0)), viaOwn.subList(1, viaOwn.size()));
		setPath(Curve.spline(l));
		partial = false;
		return true;
	}

	/** Whether nothing you would bump into is between a spot and a target (as far as the world is loaded). */
	private static boolean open(ClientLevel level, Vec3 from, Vec3 to) {
		return RoutePath.firstWall(Sight.of(level), from, to.add(0, 0.5, 0)) == null;
	}

	/** A point along the currently calculated path. Avoid drawing a shortcut through a wall. */
	public static Vec3 preview(Target owner, Vec3 me, double blocks) {
		if (owner == null || owner != target || path.size() < 2) return null;
		int start = nearest(me);
		Vec3 a = path.get(start);
		if (me.distanceToSqr(a) > 16) return null;
		for (int i = start + 1; i < path.size(); i++) {
			Vec3 b = path.get(i);
			double length = a.distanceTo(b);
			if (length > 0 && blocks <= length) return a.lerp(b, blocks / length);
			blocks -= length;
			a = b;
		}
		return a;
	}

	public static void stop() {
		target = null;
		search = null;
		setPath(List.of());
		travel.clear();
	}

	/** (24.12.2026, for the maps) Where you are going - the end of a route, not the next point on it -; null when nothing is shown. */
	public static Vec3 goal() {
		return target == null ? null : target == markFor ? markAt : target == via && !viaRest.isEmpty() ? viaRest.getLast() : target.pos();
	}

	/** (24.12.2026, for the maps) The way that is left: a route's points to its end, else the path as far as it is known; empty without one. */
	public static List<Vec3> ahead(Vec3 me) {
		if (target == null) return List.of();
		List<Vec3> route = IslandGraph.ahead();
		return !route.isEmpty() ? route : path.size() < 2 ? List.of() : List.copyOf(path.subList(nearest(me), path.size()));
	}

	/** Etherwarp chains and what the hotbar can do (5.5). */
	private static final TravelGuide travel = new TravelGuide();

	/** Seconds the drawn path still takes from where you are (a path that does not reach: the rest as the crow flies, slowly). */
	private static double pathSeconds(Minecraft mc) {
		if (path.size() < 2) return Double.POSITIVE_INFINITY;
		Vec3 me = mc.player.position();
		double left = along[along.length - 1] - along[Math.min(nearest(me), along.length - 1)];
		if (partial) left += path.get(path.size() - 1).distanceTo(target.pos()) * 1.8;
		double speed = searchFly ? TravelGuide.flySpeed(mc.player, travel.tools()) : TravelGuide.walkSpeed(mc.player);
		return left / speed;
	}

	/**
	 * Moves the target along (a critter that walks on) without throwing the path away: once it has moved a little the path is planned
	 * anew, and the old one stays until the new one is there - nothing blinks. Another target than the current one starts fresh.
	 */
	public static void follow(Target t) {
		if (target == null || !target.name().equals(t.name())) {
			go(t);
			return;
		}
		// 15.12.2026: a search for a spot far from the new one would only hold the new way up (it runs to its end otherwise)
		if (search != null && plannedTo != null && plannedTo.distanceTo(t.pos()) > 8) search = null;
		target = t; // the island stays the one it was set on
	}

	private static Island here() {
		Island i = BoardReader.island();
		return i == null ? Island.UNKNOWN : i;
	}

	/** A new path: how far along it each point is (worked out once here, not in every frame). */
	private static void setPath(List<Vec3> p) {
		double[] a = new double[p.size()];
		for (int i = 1; i < a.length; i++) a[i] = a[i - 1] + p.get(i).distanceTo(p.get(i - 1));
		path = p;
		along = a;
		lifted = null;
		nearIdx = 0;
		nearKnown = false;
	}

	/** The path at chest height (the line in the air), made once per path. */
	private static List<Vec3> lifted() {
		if (lifted == null) {
			List<Vec3> l = new ArrayList<>(path.size());
			for (Vec3 v : path) l.add(v.add(0, 1.0, 0));
			lifted = l;
		}
		return lifted;
	}

	private static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (target == null || level == null || mc.player == null) {
			search = null;
			return;
		}
		// 1.56.29: the target belongs to the island it was set on - five seconds on another one (not a short gap in the board while it
		// changes) end it, so the capsule, the box and the searches do not stay with the old island
		Island now = here();
		if (island == Island.UNKNOWN) island = now; // set before the board was read: the first island known counts
		else if (now != island) {
			if (++elsewhere > 100) {
				stop();
				return;
			}
		} else elsewhere = 0;
		if (search != null && search.level != level) { // a search in the world before: it starts over in this one
			search = null;
			plannedTo = null;
		}
		Vec3 me = mc.player.position();
		// there - for a block to mine only when it is in sight: within reach behind a wall the way round is still looked for
		if (me.distanceTo(target.pos()) <= target.reach() + 0.5
				&& (sightFor != target || Sight.sees(Sight.of(level), mc.player.getX(), mc.player.getEyeY(), mc.player.getZ(), sightBlock))) {
			if (!target.keep()) {
				mc.player.sendOverlayMessage(Component.literal("Arrived: " + target.name()));
				stop();
			}
			return;
		}
		// 5.5: warps with the Etherwarp, planned beside the path (not for ways that must be walked or jumped)
		travel.tick(mc, target.pos(), target.reach(), GlassConfig.get().navFly && walkFor != target && jumpFor != target && sightFor != target);
		if (search != null) {
			// as much as fits into a few milliseconds of this tick: short ways are there at once
			long t0 = System.nanoTime();
			do search.step(Math.max(400, GlassConfig.get().navBudget / 4));
			// no path on screen yet: a little more time per tick for two seconds (the search reads each block only once, so this goes far)
			while (!search.done && System.nanoTime() - t0 < (path.size() < 2 && System.currentTimeMillis() - plannedAt < 2000 ? 4_000_000L : 2_000_000L));
			if (search.done) found();
			return;
		}
		long ms = System.currentTimeMillis();
		if (path.size() < 2 && mc.player.tickCount % 5 == 0) clear = open(level, mc.player.getEyePosition(), target.pos());
		boolean moved = plannedTo == null || plannedTo.distanceTo(target.pos()) > 1.5;
		// off a route's own line the search looks for a way every three seconds, not without a pause; one begun in the air is made again
		boolean off = offPath(me) && (!own || ms - doneAt > 3000) || inAir && stands(mc);
		// a path that does not reach (the target out of reach, or not loaded yet) is planned again once you walked on - ten blocks, or to its
		// end - and else after 3, 6, 12 seconds while it gets no closer (1.56.29: a full search again as soon as the last one ended)
		boolean stale = partial && (ms - doneAt > backoff || plannedFrom != null && (me.distanceToSqr(plannedFrom) > 100 || atEnd(me)));
		if (moved || off || stale || path.isEmpty() && ms - plannedAt > 1500) {
			if (moved) { // another point: how close the last path came says nothing about this one
				backoff = 3000;
				partialDist = Double.MAX_VALUE;
			}
			plannedAt = ms;
			plannedTo = target.pos();
			plannedFrom = me;
			inAir = !stands(mc);
			// through the air when teleport ways are on and you carry Aspect of the End / Void (or the target asks for it); else on foot
			searchFly = (GlassConfig.get().navFly && travel.tools().instant() > 0 || flyFor == target) && walkFor != target;
			searchRest = target == via ? viaRest : List.of();
			search = new Pathfinder(level, mc.player.blockPosition(), BlockPos.containing(target.pos()), Math.max(1.2, target.reach()), searchFly,
					sightFor == target ? sightBlock : null, jumpFor == target);
			if (target == via && !viaOwn.isEmpty()) search.most = 20_000; // the point is close: a longer way round is no better than the route's own line
			// the first stretch of the search right now, not a tick later
			long t0 = System.nanoTime();
			do search.step(400);
			while (!search.done && System.nanoTime() - t0 < 4_000_000L);
			if (search.done) found();
		}
	}

	/** The search is done: its path; for one that does not reach also when to try again (sooner when it came closer than the last). */
	private static void found() {
		Pathfinder s = search;
		search = null;
		finishedFor = target;
		finishedOk = s.reached;
		doneAt = System.currentTimeMillis();
		if (!s.reached && ownLine()) return;
		own = false;
		List<Vec3> way = searchFly ? s.pullFly(s.path) : s.pull(Pathfinder.smooth(s.path));
		setPath(Curve.spline(s.reached ? onward(way, searchRest) : way));
		partial = !s.reached;
		clear = partial && !path.isEmpty() && open(s.level, path.getLast(), target.pos());
		if (!partial) {
			backoff = 3000;
			partialDist = Double.MAX_VALUE;
			return;
		}
		double d = path.isEmpty() ? Double.MAX_VALUE : path.get(path.size() - 1).distanceTo(target.pos());
		backoff = d < partialDist - 1 ? 3000 : Math.min(12_000, backoff * 2);
		partialDist = Math.min(partialDist, d);
	}

	/** A path to a point on the way, and on along the route after it as far as the line is drawn. */
	static List<Vec3> onward(List<Vec3> way, List<Vec3> rest) {
		if (way.isEmpty() || rest.isEmpty()) return way;
		List<Vec3> out = new ArrayList<>(way);
		double left = AHEAD;
		for (Vec3 p : rest) {
			Vec3 before = out.get(out.size() - 1), next = p.add(0, 0.12, 0); // as high over the ground as the path
			out.add(next);
			left -= before.distanceTo(next);
			if (left <= 0) break;
		}
		return out;
	}

	/** You walked to the end of a path that does not reach (planned from farther away): time to look on from there. */
	private static boolean atEnd(Vec3 me) {
		if (path.isEmpty() || plannedFrom == null) return false;
		Vec3 end = path.get(path.size() - 1);
		return me.distanceToSqr(end) < 36 && plannedFrom.distanceToSqr(end) > 64;
	}

	/** More than four blocks from the path - looked at around where you are on it, on plain numbers (1.56.29: all of it, every tick). */
	private static boolean offPath(Vec3 me) {
		int n = path.size();
		if (n < 2) return false;
		int i = nearest(me);
		int from = Math.max(0, i - 40), to = Math.min(n - 1, i + 160);
		for (int k = from; k < to; k++) if (dist2(me, path.get(k), path.get(k + 1)) <= 16) return false;
		return true;
	}

	/** The squared distance from p to the segment a-b. */
	private static double dist2(Vec3 p, Vec3 a, Vec3 b) {
		double abx = b.x - a.x, aby = b.y - a.y, abz = b.z - a.z;
		double len = abx * abx + aby * aby + abz * abz;
		double t = len == 0 ? 0 : Math.max(0, Math.min(1, ((p.x - a.x) * abx + (p.y - a.y) * aby + (p.z - a.z) * abz) / len));
		double dx = a.x + abx * t - p.x, dy = a.y + aby * t - p.y, dz = a.z + abz * t - p.z;
		return dx * dx + dy * dy + dz * dz;
	}

	/** Called once per frame while the gizmos are collected. */
	public static void emit() {
		if (target == null) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		GlassConfig cfg = GlassConfig.get();
		int col = 0xFF000000 | target.color();
		boolean route = target == via && !viaRest.isEmpty(); // a point on the way of a route: the box and the label are where you are going, at its end
		if (cfg.navPath && !route && travel.better(mc.player, pathSeconds(mc))) { // 5.5: the warps are quicker - they are the way shown
			travel.draw(mc, target.pos());
		} else if (cfg.navPath && cfg.navAir && path.size() < 2) { // no path yet (still searching, or not reachable): straight to it, when nothing is in between
			if (clear) {
				float pt0 = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
				Vec3 start = mc.player.getEyePosition(pt0).add(mc.player.getViewVector(pt0).scale(1.6)).add(0, -0.32, 0);
				Gizmos.line(start, target.pos().add(0, 0.5, 0), (0xC8 << 24) | (col & 0xFFFFFF), 6.0f);
			}
		} else if (cfg.navPath && path.size() >= 2) {
			drawCurve(mc);
			if (partial && clear) Gizmos.line(path.get(path.size() - 1), target.pos(), 0x80000000 | (target.color() & 0xFFFFFF), 4f);
		}
		boolean marked = target == markFor;
		Vec3 t = goal();
		if (target != plain) Gizmos.cuboid(new AABB(t.x - 0.5, t.y, t.z - 0.5, t.x + 0.5, t.y + 1, t.z + 0.5), GizmoStyle.strokeAndFill(col, 3.0f, 0x40000000 | (target.color() & 0xFFFFFF))).setAlwaysOnTop();
		double d = mc.player.position().distanceTo(marked && !route ? t : target.pos()) + (route ? viaLength : 0);
		Gizmos.billboardText(target.name() + " (" + Math.round(d) + "m)", t.add(0, 1.6, 0), TextGizmo.Style.forColorAndCentered(col).withScale(0.6f)).setAlwaysOnTop();
	}

	/** The point of the curve closest to you; searched around the last one, so it is cheap and does not jump to a far part of the path. */
	private static int nearest(Vec3 me) {
		int from = Math.max(0, nearIdx - 40), to = Math.min(path.size() - 1, nearIdx + 160);
		if (!nearKnown) { // a new path: all of it once
			from = 0;
			to = path.size() - 1;
			nearKnown = true;
		}
		int best = from;
		double bd = Double.MAX_VALUE;
		for (int i = from; i <= to; i++) {
			double d = path.get(i).distanceToSqr(me);
			if (d < bd) {
				bd = d;
				best = i;
			}
		}
		nearIdx = best;
		return best;
	}

	/**
	 * The route as a smooth curve: from your feet a Bezier swings into the spline a few blocks ahead (leaving in the direction you are
	 * going), then the spline on for {@link #AHEAD} blocks; a few brighter pulses run along it towards the target, so the line visibly flows.
	 */
	private static void drawCurve(Minecraft mc) {
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 me = mc.player.getPosition(pt).add(0, 0.12, 0);
		int i = nearest(me);
		int j = Math.min(path.size() - 1, i + 12); // join the curve three blocks ahead
		Vec3 join = path.get(j);
		Vec3 tangent = path.get(Math.min(path.size() - 1, j + 1)).subtract(path.get(Math.max(0, j - 1)));
		tangent = tangent.lengthSqr() < 1e-6 ? join.subtract(me) : tangent;
		tangent = tangent.normalize();
		boolean air = GlassConfig.get().navAir;
		Vec3 move = mc.player.getDeltaMovement();
		Vec3 dir = new Vec3(move.x, 0, move.z).lengthSqr() > 1e-3 ? new Vec3(move.x, 0, move.z).normalize() : join.subtract(me).normalize();
		List<Vec3> pts, lead;
		if (air) {
			// one line: it starts right in front of your face - wherever you look - and bends into the path, which floats at chest height
			pts = lifted();
			Vec3 look = mc.player.getViewVector(pt);
			Vec3 start = mc.player.getEyePosition(pt).add(look.scale(1.6)).add(0, -0.32, 0);
			Vec3 flat = new Vec3(look.x, 0, look.z);
			Vec3 startDir = flat.lengthSqr() > 1e-4 ? flat.normalize() : dir;
			lead = Curve.leadIn(start, startDir, pts.get(j), tangent);
		} else {
			pts = path;
			lead = Curve.leadIn(me, dir, join, tangent);
		}
		// a thick rainbow band that runs along the path; it is part of the world, so walls hide it (the target's own outline shows through)
		double shift = Band.shift();
		double walked = 0;
		// a route's own line that runs in the cave under you, or behind the wall: it is shown where it runs, without a line from you into the ground
		boolean joined = !own || Math.abs(path.get(i).y - me.y) < 2.5 && path.get(i).distanceToSqr(me) < 36;
		for (int k = 0; joined && k + 1 < lead.size(); k++) {
			Vec3 a = lead.get(k), b = lead.get(k + 1);
			band(a, b, walked, shift);
			walked += a.distanceTo(b);
		}
		// the lead-in ends where the path is joined; from there on the path's own lengths, worked out once
		double base = walked - along[j];
		for (int k = j; k + 1 < pts.size() && along[k] - along[j] < AHEAD; k++) band(pts.get(k), pts.get(k + 1), base + along[k], shift);
	}

	/** One piece of the band, its colour by how far along the way it is. */
	private static void band(Vec3 a, Vec3 b, double walked, double shift) {
		Band.piece(a, b, walked, shift);
	}

	/** An arrow to a place, as seen by someone at {@code me} who looks in the direction {@code yaw}. */
	public static String arrow(Vec3 me, float yaw, Vec3 to) {
		double yawTo = Math.toDegrees(Math.atan2(me.x - to.x, to.z - me.z));
		double rel = ((yawTo - yaw) % 360 + 540) % 360 - 180; // -180..180, 0 = straight ahead
		return ARROWS[(int) Math.floorMod(Math.round(rel / 45.0), 8)];
	}

	/** The capsule at the top: an arrow towards the target (relative to where you look), its name and distance. */
	public static void renderHud(GuiGraphicsExtractor g) {
		GlassConfig cfg = GlassConfig.get();
		Minecraft mc = Minecraft.getInstance();
		if (target == null || !cfg.navHud || mc.player == null) return;
		Font font = mc.font;
		Vec3 me = mc.player.position();
		Vec3 d = target.pos().subtract(me);
		double dist = d.length() + (target == via ? viaLength : 0); // along a route: the whole way that is left, not the next point
		String arrow = arrow(me, mc.player.getYRot(), target.pos());
		String far = dist >= 1000 ? String.format(Locale.ROOT, "%.1fkm", dist / 1000) : Math.round(dist) + "m";
		if (dev.skyglass.combat.SlayerHelper.bossCardShown() && dev.skyglass.combat.SlayerWay.leads()) return; // the boss's own card says how far it is
		String text = target.name() + "  " + far + (partial ? "  (path ahead)" : "");
		int w = font.width(text) + 30;
		int x = (g.guiWidth() - w) / 2;
		int y = dev.skyglass.gui.BossBars.height() + 6;
		dev.skyglass.hud.HudLayout.begin(g, "nav", x, y, w, 16);
		try {
			capsule(g, font, arrow, text, target.color(), x, y, w);
		} finally {
			dev.skyglass.hud.HudLayout.end(g);
		}
	}

	private static void capsule(GuiGraphicsExtractor g, Font font, String arrow, String text, int rgb, int x, int y, int w) {
		Glass.begin();
		try {
			GlassKit.pane(g, x, y, w, 16, 8, 1f, rgb & 0xFFFFFF);
			dev.skyglass.ui.Bands.field(g, x, y, w, 16, 8, rgb, 1f);
		} finally {
			Glass.end(g);
		}
		Glass.text(g, font, arrow, x + 8, y + 4, Glass.argb(0xFF, dev.skyglass.ui.Bands.bandName(rgb)));
		Glass.text(g, font, text, x + 20, y + 4, 0xFFF2F5FA);
	}
}
