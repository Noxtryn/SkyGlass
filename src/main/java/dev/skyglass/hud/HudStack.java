package dev.skyglass.hud;

import dev.skyglass.gui.Fx;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What stands at the top in the middle stands one under the other (27.12.2026, asked for: they lay over each other). Each of them has a place of its own or
 * one the player gave it, and none knows of the others; so where one would cover one that comes before it in the list, it moves down until it does not. The
 * place that is kept stays as it is: once there is room again, it goes back.
 */
final class HudStack {
	private HudStack() {
	}

	/** From the top down. */
	private static final List<String> ORDER = List.of("boss", "slayerboss", "slayerminis", "nav", "shaft_pity", "lasso", "treetitle", "bestiary");
	private static final float GAP = 4;
	/** Not seen for so long: it takes no room any more. */
	private static final long GONE = 250;

	/** Where it stood last (moved down already), how far that was, and when. */
	private static final class Place {
		HudLayout.Box box;
		float down;
		long at;
	}

	private static final Map<String, Place> PLACES = new HashMap<>();

	/** Whether it is one of those, and stands at the top in the middle now. */
	static boolean middle(String id, HudLayout.Box box, float sw) {
		return ORDER.contains(id) && Math.abs(box.x() + box.w() / 2 - sw / 2) < sw * 0.3f;
	}

	/** How far this one moves down now; {@code box}: where it would stand. */
	static float down(String id, HudLayout.Box box, float sw, long now) {
		int rank = ORDER.indexOf(id);
		if (rank < 0) return 0;
		float y = box.y();
		if (Math.abs(box.x() + box.w() / 2 - sw / 2) < sw * 0.3f) {
			boolean moved = true;
			for (int turn = 0; moved && turn < ORDER.size(); turn++) {
				moved = false;
				for (int i = 0; i < rank; i++) {
					Place o = PLACES.get(ORDER.get(i));
					if (o == null || now - o.at > GONE || now < o.at) continue;
					HudLayout.Box b = o.box;
					if (box.x() >= b.x() + b.w() || b.x() >= box.x() + box.w() || y >= b.y() + b.h() + GAP - 0.01f || b.y() >= y + box.h()) continue;
					y = b.y() + b.h() + GAP;
					moved = true;
				}
			}
		}
		float to = y - box.y();
		Place p = PLACES.computeIfAbsent(id, k -> new Place());
		long dt = now - p.at;
		// it glides there; one that just came, or was away, is there at once
		p.down = p.box == null || dt > GONE || dt < 0 || Fx.none() || Math.abs(to - p.down) < 0.5f ? to : p.down + (to - p.down) * (1f - (float) Math.exp(-dt / 55f));
		p.box = new HudLayout.Box(box.x(), box.y() + to, box.w(), box.h()); // what comes under it goes by where it will be
		p.at = now;
		return p.down;
	}

	static float of(String id) {
		Place p = PLACES.get(id);
		return p == null || System.currentTimeMillis() - p.at > GONE ? 0 : p.down;
	}

	static void clear() {
		PLACES.clear();
	}
}
