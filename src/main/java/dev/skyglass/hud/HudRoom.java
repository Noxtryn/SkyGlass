package dev.skyglass.hud;

import dev.skyglass.gui.Fx;
import dev.skyglass.hud.HudLayout.Box;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The cards at the sides and beside the hotbar make room for each other again (27.12.2026, asked for: they lay over each other). Each keeps the place it has or
 * was given; only where it would cover one that matters more, it stands at the nearest free spot instead, and goes back once there is room. What is shown
 * at the crosshair stays out of it, and {@link HudStack} has the ones at the top in the middle: for the others those are taken ground.
 */
final class HudRoom {
	private HudRoom() {
	}

	/** Who stays and who makes way: each one yields to those before it; the rest come after these, in the order of the HUD editor. */
	private static final List<String> FIRST = List.of("bars", "board", "stats", "vitality", "charges", "fuel", "arrows", "bait", "inventory", "hollows_map", "minimap", "diana-map",
			"pet", "deploy", "live-player", "agentpet", "commissions", "pickup");
	private static final List<String> CROSSHAIR = List.of("bite", "chestcount", "breaktimer", "bosstimer", "ghost", "treetitle", "lasso", "beach");
	private static final int FIXED = 2, TOP = -1, OUT = Integer.MAX_VALUE;
	/** Not seen for so long: it takes no room any more. */
	private static final long GONE = 250;
	/** So much may two touch: a shadow, an edge. */
	private static final float TOUCH = 1;

	/** Where it is going to stand, how far it has moved, and when it was seen. */
	private static final class Place {
		int rank;
		Box box;
		float x, y, toX, toY;
		long at;
	}

	private static final Map<String, Place> PLACES = new HashMap<>();
	private static final Map<String, Integer> RANKS = new HashMap<>();

	private static int rank(String id) {
		return RANKS.computeIfAbsent(id, k -> {
			if (CROSSHAIR.contains(k)) return OUT;
			int i = FIRST.indexOf(k);
			if (i >= 0) return i;
			List<HudLayout.Element> all = HudLayout.ELEMENTS;
			for (int n = 0; n < all.size(); n++) if (all.get(n).id().equals(k)) return FIRST.size() + n;
			return OUT;
		});
	}

	/** One of the top in the middle stands here: the others keep off. */
	static void taken(String id, Box box, long now) {
		Place p = PLACES.computeIfAbsent(id, k -> new Place());
		p.rank = TOP;
		p.box = box;
		p.x = p.y = p.toX = p.toY = 0;
		p.at = now;
	}

	/** How far this one moves now, {x, y}; {@code box}: where it would stand. */
	static float[] move(String id, Box box, float sw, float sh, long now) {
		int rank = rank(id);
		if (rank == OUT) return null;
		Place p = PLACES.computeIfAbsent(id, k -> new Place());
		boolean came = p.box == null || now - p.at > GONE || now < p.at;
		if (came) p.toX = p.toY = 0;
		if (rank <= FIXED || free(box, rank, now)) p.toX = p.toY = 0;
		else search(p, box, rank, sw, sh, now);
		float k = came || Fx.none() ? 1 : 1f - (float) Math.exp(-(now - p.at) / 70f);
		p.x = Math.abs(p.toX - p.x) < 0.4f ? p.toX : p.x + (p.toX - p.x) * k;
		p.y = Math.abs(p.toY - p.y) < 0.4f ? p.toY : p.y + (p.toY - p.y) * k;
		p.rank = rank;
		p.box = new Box(box.x() + p.toX, box.y() + p.toY, box.w(), box.h()); // the others go by where it will be
		p.at = now;
		return p.x == 0 && p.y == 0 ? null : new float[] {p.x, p.y};
	}

	private static boolean counts(Place o, int rank, long now) {
		return o.box != null && o.rank < rank && now - o.at <= GONE && now >= o.at;
	}

	private static boolean covers(Box a, Box b) {
		return a.x() + TOUCH < b.x() + b.w() && b.x() + TOUCH < a.x() + a.w() && a.y() + TOUCH < b.y() + b.h() && b.y() + TOUCH < a.y() + a.h();
	}

	private static boolean free(Box box, int rank, long now) {
		for (Place o : PLACES.values()) if (counts(o, rank, now) && covers(box, o.box)) return false;
		return true;
	}

	/** The nearest free spot: under, over or beside one of the others. Up and down rather than sideways, and rather the way it went before. */
	private static void search(Place p, Box box, int rank, float sw, float sh, long now) {
		float gap = box.h() <= 20 ? 2 : 4, best = Float.MAX_VALUE, bx = 0, by = 0;
		int n = 1;
		float[] xs = new float[PLACES.size() * 2 + 1], ys = new float[xs.length];
		xs[0] = box.x();
		ys[0] = box.y();
		for (Place o : PLACES.values()) {
			if (!counts(o, rank, now)) continue;
			xs[n] = o.box.x() + o.box.w() + gap;
			ys[n++] = o.box.y() + o.box.h() + gap;
			xs[n] = o.box.x() - box.w() - gap;
			ys[n++] = o.box.y() - box.h() - gap;
		}
		Box hotbar = new Box(sw / 2 - 93, sh - 23, 186, 23);
		for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
			float dx = xs[i] - box.x(), dy = ys[j] - box.y(), cost = Math.abs(dy) + 1.6f * Math.abs(dx);
			if (p.toX * dx > 0 || p.toY * dy > 0) cost -= 14;
			if (cost >= best || xs[i] < 1 || ys[j] < 1 || xs[i] + box.w() > sw - 1 || ys[j] + box.h() > sh) continue;
			Box at = new Box(xs[i], ys[j], box.w(), box.h());
			if (covers(at, hotbar) || !free(at, rank, now)) continue;
			best = cost;
			bx = dx;
			by = dy;
		}
		p.toX = bx; // no room anywhere: it stays where it was put
		p.toY = by;
	}

	static float[] of(String id) {
		Place p = PLACES.get(id);
		return p == null || p.rank == TOP || System.currentTimeMillis() - p.at > GONE ? null : new float[] {p.x, p.y};
	}

	static void clear() {
		PLACES.clear();
		RANKS.clear();
	}
}
