package dev.skyglass.mining;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.nav.Navigator;
import dev.skyglass.planner.Stock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * The way through a Glacite Mineshaft (15.12.2026): from corpse to corpse in the order that is the shortest walk in all, ending at the
 * entrance - and once every corpse you can open is looted, to the entrance itself, unless you carry an Ascension Rope (it brings you out
 * from anywhere). A corpse whose key you do not have is passed over. A corpse seen once is remembered when you walk away from it.
 * <p>
 * Fed by {@link MineshaftEsp} four times a second; part of the soft cheats, and it rests in streamer mode (the line would lead to what you
 * cannot see). It only shows the way. A way you chose yourself stays, and /sg goto stop ends this one for the visit.
 */
final class ShaftGuide {
	private ShaftGuide() {
	}

	/** A corpse: its kind ("UMBER"), where it lies, its colour, and the key it needs (null: none). */
	record Corpse(String kind, Vec3 pos, int rgb, String key) {
	}

	private static final int GREEN = 0x3CFF6B;
	/** Every corpse seen in this visit and not looted yet, by its entity. */
	private static final Map<Integer, Corpse> KNOWN = new LinkedHashMap<>();
	private static Vec3 start, entrance;
	private static boolean active, stopped;
	private static Navigator.Target way;
	/** What the order was worked out for; only another set of corpses or other keys change it, so the way does not flip as you walk. */
	private static int plannedFor;
	private static int next = -1;

	/** You are out of the mineshaft, or the soft cheats are locked. */
	static void off() {
		if (!active) return;
		active = false;
		end();
		KNOWN.clear();
		start = entrance = null;
		stopped = false;
		plannedFor = 0;
		next = -1;
	}

	private static void end() {
		if (way != null && Navigator.target() == way) Navigator.stop();
		way = null;
	}

	static void looted(int id) {
		KNOWN.remove(id);
	}

	/** {@code seen}: the corpses in sight of the last look around that are not looted; {@code door}: the entrance's sign, null when not seen. */
	static void tick(Minecraft mc, Map<Integer, Corpse> seen, Vec3 door) {
		Vec3 me = mc.player.position();
		if (!active) {
			active = true;
			start = me; // you come in at the entrance
		}
		if (door != null) entrance = door;
		// gone although you stand near it, or the tab list says its kind is done: looted
		Set<String> open = ShaftRun.open();
		KNOWN.entrySet().removeIf(e -> !seen.containsKey(e.getKey())
				&& (e.getValue().pos().distanceToSqr(me) < 400 || open != null && !open.contains(e.getValue().kind())));
		KNOWN.putAll(seen);

		GlassConfig cfg = GlassConfig.get();
		Navigator.Target cur = Navigator.target();
		if (way != null && cur != way) { // ended or replaced by you
			if (cur == null) stopped = true;
			way = null;
		}
		if (!cfg.corpsePath || stopped || dev.skyglass.world.Soft.sightOnly()) {
			end();
			return;
		}
		if (cur != null && cur != way && cur != CommissionGuide.mine) return;

		int planFor = 31 * (KNOWN.keySet().hashCode() + 1) + keys();
		if (planFor != plannedFor) {
			plannedFor = planFor;
			next = plan(me);
		}
		Corpse c = KNOWN.get(next);
		if (c != null) {
			lead(CorpseProfit.nice(c.kind()) + " Corpse", c.pos(), c.rgb());
			return;
		}
		// nothing left you can open: out - but only when the tab list says so, there may be corpses you have not come near yet
		if (cfg.shaftExit && open != null && !ShaftRun.hasRope() && open.stream().noneMatch(k -> canOpen(keyOf(k)))) {
			lead("Entrance", entrance != null ? entrance : start, GREEN);
			return;
		}
		end();
	}

	private static void lead(String name, Vec3 to, int rgb) {
		if (way != null && way.name().equals(name) && way.pos().distanceToSqr(to) < 1) return;
		way = new Navigator.Target(name, to, rgb, 2.5, true);
		Navigator.plain(way); // marked already: the corpse by its glow, the entrance by its beam
		Navigator.follow(way);
	}

	private static int keysFor = -1, keys;

	/** Which keys you have, as bits; looked at again only when your counts changed (while you mine they do all the time). */
	private static int keys() {
		int v = Stock.version();
		if (v != keysFor) {
			keysFor = v;
			keys = (canOpen("TUNGSTEN_KEY") ? 1 : 0) | (canOpen("UMBER_KEY") ? 2 : 0) | (canOpen("SKELETON_KEY") ? 4 : 0);
		}
		return keys;
	}

	/** The corpse to go to now, -1 for none. */
	private static int plan(Vec3 me) {
		List<Integer> ids = new ArrayList<>();
		List<Vec3> at = new ArrayList<>();
		for (Map.Entry<Integer, Corpse> e : KNOWN.entrySet()) {
			if (ids.size() == 6 || !canOpen(e.getValue().key())) continue; // never more than four
			ids.add(e.getKey());
			at.add(e.getValue().pos());
		}
		int i = ShaftRun.first(me, at, entrance != null ? entrance : start);
		return i < 0 ? -1 : ids.get(i);
	}

	static String keyOf(String kind) {
		return switch (kind) {
			case "LAPIS" -> null;
			case "TUNGSTEN" -> "TUNGSTEN_KEY";
			case "UMBER" -> "UMBER_KEY";
			default -> "SKELETON_KEY";
		};
	}

	/** No key needed, or you have it - or SkyGlass has not seen your sacks yet and cannot say. */
	private static boolean canOpen(String key) {
		return key == null || Stock.seen(key) > 0 || Stock.inSacks(key) == null;
	}
}
