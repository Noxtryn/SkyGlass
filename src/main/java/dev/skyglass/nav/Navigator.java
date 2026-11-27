package dev.skyglass.nav;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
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
 * it, when the target moves and every few seconds while it only gets close (the target not loaded yet). Arriving ends it; so does
 * {@code /skyglass goto stop}. Waypoints, fairy souls, pests and commission areas all go through here.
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
	private static boolean searchFly;
	private static Pathfinder search;
	private static List<Vec3> path = List.of();
	private static boolean partial;
	private static long plannedAt;
	private static Vec3 plannedTo;
	private static long arrivedAt;
	private static int nearIdx;
	private static String arrivedName;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(Navigator::tick);
	}

	public static Target target() {
		return target;
	}

	public static void go(Target t) {
		target = t;
		search = null;
		path = List.of();
		plannedTo = null;
	}

	public static void stop() {
		target = null;
		search = null;
		path = List.of();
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
		target = t;
	}

	private static BlockPos feet(Minecraft mc) {
		BlockPos p = mc.player.blockPosition();
		return mc.player.onGround() || mc.player.isInWater() ? p : p;
	}

	private static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (target == null || level == null || mc.player == null) {
			search = null;
			return;
		}
		Vec3 me = mc.player.position();
		if (me.distanceTo(target.pos()) <= target.reach() + 0.5) {
			arrivedAt = System.currentTimeMillis();
			arrivedName = target.name();
			if (!target.keep()) {
				mc.player.sendOverlayMessage(Component.literal("Arrived: " + target.name()));
				stop();
			}
			return;
		}
		if (search != null) {
			// as much as fits into a few milliseconds of this tick: short ways are there at once
			long t0 = System.nanoTime();
			do search.step(Math.max(400, GlassConfig.get().navBudget / 4));
			// no path on screen yet: a little more time per tick for two seconds (the search reads each block only once, so this goes far)
			while (!search.done && System.nanoTime() - t0 < (path.size() < 2 && System.currentTimeMillis() - plannedAt < 2000 ? 4_000_000L : 2_000_000L));
			if (search.done) {
				path = Curve.spline(searchFly ? search.pullFly(search.path) : search.pull(Pathfinder.smooth(search.path)));
				nearIdx = 0;
				partial = !search.reached;
				search = null;
			}
			return;
		}
		long now = System.currentTimeMillis();
		boolean moved = plannedTo == null || plannedTo.distanceTo(target.pos()) > 1.5;
		boolean off = offPath(me);
		boolean stale = partial && now - plannedAt > 3000;
		if (moved || off || stale || path.isEmpty() && now - plannedAt > 1500) {
			plannedAt = now;
			plannedTo = target.pos();
			searchFly = GlassConfig.get().navFly;
			search = new Pathfinder(level, feet(mc), BlockPos.containing(target.pos()), Math.max(1.2, target.reach()), searchFly);
			// the first stretch of the search right now, not a tick later
			long t0 = System.nanoTime();
			do search.step(400);
			while (!search.done && System.nanoTime() - t0 < 4_000_000L);
			if (search.done) {
				path = Curve.spline(searchFly ? search.pullFly(search.path) : search.pull(Pathfinder.smooth(search.path)));
				nearIdx = 0;
				partial = !search.reached;
				search = null;
			}
		}
	}

	private static boolean offPath(Vec3 me) {
		if (path.size() < 2) return false;
		double best = Double.MAX_VALUE;
		for (int i = 0; i + 1 < path.size(); i++) best = Math.min(best, distToSegment(me, path.get(i), path.get(i + 1)));
		return best > 4.0;
	}

	private static double distToSegment(Vec3 p, Vec3 a, Vec3 b) {
		Vec3 ab = b.subtract(a);
		double len = ab.lengthSqr();
		double t = len == 0 ? 0 : Math.max(0, Math.min(1, p.subtract(a).dot(ab) / len));
		return p.distanceTo(a.add(ab.scale(t)));
	}

	/** Called once per frame while the gizmos are collected. */
	public static void emit() {
		if (target == null) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		GlassConfig cfg = GlassConfig.get();
		int col = 0xFF000000 | target.color();
		if (cfg.navPath && cfg.navAir && path.size() < 2) { // no path yet (still searching, or not reachable): the line goes straight to it
			float pt0 = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
			Vec3 start = mc.player.getEyePosition(pt0).add(mc.player.getViewVector(pt0).scale(1.6)).add(0, -0.32, 0);
			Gizmos.line(start, target.pos().add(0, 0.5, 0), (0xC8 << 24) | (col & 0xFFFFFF), 6.0f);
		}
		if (cfg.navPath && path.size() >= 2) {
			drawCurve(mc, col);
			if (partial) Gizmos.line(path.get(path.size() - 1), target.pos(), 0x80000000 | (target.color() & 0xFFFFFF), 4f);
		}
		Vec3 t = target.pos();
		if (target != plain) Gizmos.cuboid(new AABB(t.x - 0.5, t.y, t.z - 0.5, t.x + 0.5, t.y + 1, t.z + 0.5), GizmoStyle.strokeAndFill(col, 3.0f, 0x40000000 | (target.color() & 0xFFFFFF))).setAlwaysOnTop();
		double d = mc.player.position().distanceTo(t);
		Gizmos.billboardText(target.name() + " (" + Math.round(d) + "m)", t.add(0, 1.6, 0), TextGizmo.Style.forColorAndCentered(col).withScale(0.6f)).setAlwaysOnTop();
	}

	/** The point of the curve closest to you; searched around the last one, so it is cheap and does not jump to a far part of the path. */
	private static int nearest(Vec3 me) {
		int from = Math.max(0, nearIdx - 40), to = Math.min(path.size() - 1, nearIdx + 160);
		if (nearIdx == 0) to = path.size() - 1;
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
	 * going), then the spline to the end; a few brighter pulses run along it towards the target, so the line visibly flows.
	 */
	private static void drawCurve(Minecraft mc, int col) {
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
		java.util.List<Vec3> all;
		if (air) {
			// one line: it starts right in front of your face - wherever you look - and bends into the path, which floats at chest height
			Vec3 lift = new Vec3(0, 1.0, 0);
			Vec3 look = mc.player.getViewVector(pt);
			Vec3 start = mc.player.getEyePosition(pt).add(look.scale(1.6)).add(0, -0.32, 0);
			Vec3 flat = new Vec3(look.x, 0, look.z);
			Vec3 startDir = flat.lengthSqr() > 1e-4 ? flat.normalize() : dir;
			all = new java.util.ArrayList<>(Curve.leadIn(start, startDir, join.add(lift), tangent));
			for (int k = j + 1; k < path.size(); k++) all.add(path.get(k).add(lift));
		} else {
			all = new java.util.ArrayList<>(Curve.leadIn(me, dir, join, tangent));
			for (int k = j + 1; k < path.size(); k++) all.add(path.get(k));
		}
		// a thick rainbow band that runs along the path; it is part of the world, so walls hide it (the target's own outline shows through)
		double shift = (System.currentTimeMillis() % 6000) / 6000.0;
		double walked = 0;
		for (int k = 0; k + 1 < all.size(); k++) {
			Vec3 a = all.get(k), b = all.get(k + 1);
			double hue = walked / 24.0 - shift;
			int rgb = java.awt.Color.HSBtoRGB((float) (hue - Math.floor(hue)), 0.85f, 1f) & 0xFFFFFF;
			Gizmos.line(a, b, 0xFF000000 | rgb, 8.0f);
			walked += a.distanceTo(b);
		}
	}

	/** The capsule at the top: an arrow towards the target (relative to where you look), its name and distance. */
	public static void renderHud(GuiGraphicsExtractor g) {
		GlassConfig cfg = GlassConfig.get();
		Minecraft mc = Minecraft.getInstance();
		if (target == null || !cfg.navHud || mc.player == null) return;
		Font font = mc.font;
		Vec3 me = mc.player.position();
		Vec3 d = target.pos().subtract(me);
		double dist = d.length();
		double yawTo = Math.toDegrees(Math.atan2(-d.x, d.z));
		double rel = ((yawTo - mc.player.getYRot()) % 360 + 540) % 360 - 180; // -180..180, 0 = straight ahead
		String[] arrows = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
		String arrow = arrows[(int) Math.floorMod(Math.round(rel / 45.0), 8)];
		String text = target.name() + "  " + (dist >= 1000 ? String.format(Locale.ROOT, "%.1fkm", dist / 1000) : Math.round(dist) + "m") + (partial ? "  (path ahead)" : "");
		int w = font.width(text) + 30;
		int x = (g.guiWidth() - w) / 2;
		int y = dev.skyglass.gui.BossBars.height() + 6;
		dev.skyglass.hud.HudLayout.begin(g, "nav", x, y, w, 16);
		try {
			GlassKit.pane(g, x, y, w, 16, 8);
			Glass.text(g, font, arrow, x + 8, y + 4, Glass.argb(0xFF, target.color()));
			Glass.text(g, font, text, x + 20, y + 4, 0xFFE4EAF4);
		} finally {
			dev.skyglass.hud.HudLayout.end(g);
		}
	}
}
