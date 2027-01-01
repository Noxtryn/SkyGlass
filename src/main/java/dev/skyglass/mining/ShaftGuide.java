package dev.skyglass.mining;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import dev.skyglass.nav.Navigator;
import dev.skyglass.nav.Route;
import dev.skyglass.nav.RouteLibrary;
import dev.skyglass.planner.Stock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.phys.Vec3;

/**
 * The way through a Glacite Mineshaft (15.12.2026; the whole visit since 1.1.2027, asked for). Three parts, one after the other:
 * <ol>
 * <li><b>Clear</b>: over every corpse you can open and the groups of mobs, in the order that is the shortest walk ({@link ShaftPlan}).
 * Worth its gems: every mob; else only those on the way. A corpse the tab list names but nobody has seen yet is looked for at the places
 * one can lie in this mineshaft ({@link ShaftRoutes}).</li>
 * <li><b>Gems</b>, when it is worth it: the mineshaft's own route from vein to vein, joined at the vein nearest to you and gone round once.
 * At the first vein a title says to use your pickaxe ability.</li>
 * <li><b>Out</b>: to the entrance - after the last part, or at once when the cold reaches -90 (Hypixel's FROSTBITE).</li>
 * </ol>
 * Fed by {@link MineshaftEsp} four times a second; part of the soft cheats, and it rests in streamer mode (the line would lead to what you
 * cannot see). It only shows the way. A way you chose yourself stays, and /sg goto stop ends this one for the visit.
 */
final class ShaftGuide {
	private ShaftGuide() {
	}

	/** A corpse: its kind ("UMBER"), where it lies, its colour, and the key it needs (null: none). */
	record Corpse(String kind, Vec3 pos, int rgb, String key) {
	}

	/** Mobs that stand together: who they are, and where to walk for them. */
	record Group(Set<Integer> ids, Vec3 at) {
	}

	enum Part {
		CLEAR, GEMS, OUT
	}

	/** How long after you came in "nothing is left" can just mean that nothing is there yet. */
	private static final long SETTLE = 6500;
	/** The cold that ends the visit. */
	static final int FROSTBITE = 90;
	private static final int GREEN = 0x3CFF6B;
	/** Every corpse seen in this visit and not looted yet, by its entity. */
	private static final Map<Integer, Corpse> KNOWN = new LinkedHashMap<>();
	/** Every corpse you could open and saw in this visit, looted or not. */
	private static final Set<Integer> OPENABLE = new HashSet<>();
	/** The living mobs as of the last look; those seen once; those that do not count (they came to a place you had cleared, or no way leads there). */
	private static final Map<Integer, Vec3> MOBS = new HashMap<>();
	private static final Set<Integer> MET = new HashSet<>(), IGNORED = new HashSet<>();
	private static final List<Vec3> CLEARED = new ArrayList<>();
	/** The places of this mineshaft where a corpse can lie and you have looked. */
	private static final Set<Vec3> LOOKED = new HashSet<>();
	private static List<Group> groups = List.of();
	private static Vec3 start, entrance;
	private static boolean active, stopped, used;
	private static Part part = Part.CLEAR;
	private static Navigator.Target way;
	/** What the order was worked out for; only other corpses, other keys or new mobs change it, so the way does not flip as you walk. */
	private static int plannedFor;
	private static int next = -1;
	/** The group you are led to (its mobs), null while it is a corpse; how many groups you were led to; since when no way was found. */
	private static Set<Integer> hunted;
	private static int hunts;
	private static long noWaySince, since;
	private static double closest;
	private static RouteLibrary.Saved gems;
	/** Which of its waypoints are empty (ShaftVeins), null while none is passed over; the one looked at next. */
	private static boolean[] empty;
	private static int look;

	/** You are out of the mineshaft, or the soft cheats are locked. */
	static void off() {
		if (!active) return;
		active = false;
		end();
		if (gems != null && Route.current() == gems) Route.stop();
		KNOWN.clear();
		OPENABLE.clear();
		MOBS.clear();
		MET.clear();
		IGNORED.clear();
		CLEARED.clear();
		LOOKED.clear();
		groups = List.of();
		start = entrance = null;
		stopped = used = false;
		part = Part.CLEAR;
		plannedFor = 0;
		next = -1;
		hunted = null;
		hunts = 0;
		noWaySince = 0;
		gems = null;
		empty = null;
	}

	private static void end() {
		if (way != null && Navigator.target() == way) Navigator.stop();
		way = null;
	}

	static void looted(int id) {
		KNOWN.remove(id);
	}

	/** The groups of mobs still to clear, for their signs in the world. */
	static List<Group> groups() {
		return part == Part.CLEAR ? groups : List.of();
	}

	/**
	 * {@code seen}: the corpses in sight of the last look around that are not looted; {@code mobs}: the living mobs; {@code door}: the
	 * entrance's sign, null when not seen.
	 */
	static void tick(Vec3 me, Map<Integer, Corpse> seen, Map<Integer, Vec3> mobs, Vec3 door) {
		if (!active) {
			active = true;
			start = me; // you come in at the entrance
			since = System.currentTimeMillis();
		}
		if (door != null) entrance = door;
		// gone although you stand near it, or the tab list says its kind is done: looted
		Set<String> open = ShaftRun.open();
		KNOWN.entrySet().removeIf(e -> !seen.containsKey(e.getKey())
				&& (e.getValue().pos().distanceToSqr(me) < 400 || open != null && !open.contains(e.getValue().kind())));
		KNOWN.putAll(seen);
		for (Map.Entry<Integer, Corpse> e : seen.entrySet()) if (canOpen(e.getValue().key())) OPENABLE.add(e.getKey());

		GlassConfig cfg = GlassConfig.get();
		if (cfg.shaftPlan) meet(mobs, me);
		else groups = List.of();
		Navigator.Target cur = Navigator.target();
		if (way != null && cur != way) { // ended or replaced by you
			if (cur == null) stopped = true;
			way = null;
		}
		if (!cfg.corpsePath || stopped || dev.skyglass.world.Soft.sightOnly()) {
			end();
			if (gems != null && Route.current() == gems) Route.stop();
			return;
		}
		if (cur != null && cur != way && cur != CommissionGuide.mine) return;

		if (!cfg.shaftPlan) {
			if (!clear(me, open, false)) return;
			if (cfg.shaftExit && open != null && !ShaftRun.hasRope() && noneLeft(open)) lead("Entrance", door(), GREEN);
			else end();
			return;
		}
		if (ColdMeter.cold() >= FROSTBITE) part = Part.OUT;
		String code = ShaftType.current();
		if (code.isEmpty()) return; // the scoreboard is not there yet
		if (part == Part.OUT && gems == null && ColdMeter.cold() < FROSTBITE && KNOWN.values().stream().anyMatch(c -> canOpen(c.key()))) part = Part.CLEAR; // one turned up late, or you got its key
		if (part == Part.CLEAR) {
			boolean money = money(code);
			if (!clear(me, open, money)) return;
			if (System.currentTimeMillis() - since < SETTLE) { // the world around you is still coming in
				end();
				return;
			}
			if (open != null ? !noneLeft(open) : ShaftType.openable() != 0) {
				Vec3 spot = unseen(code, me);
				if (spot != null) {
					lead("Look for a corpse", spot, 0x9FE7FF);
					return;
				}
				if (open != null && !money) {
					end();
					return; // one is left and nowhere to be seen: no way out is pushed on you
				}
			}
			part = money && !ShaftRoutes.way(code).isEmpty() ? Part.GEMS : Part.OUT;
		}
		if (part == Part.GEMS) {
			gems(code, me);
			if (part == Part.GEMS) return;
		}
		if (gems != null && Route.current() == gems) Route.stop();
		if (cfg.shaftExit) lead("Entrance", door(), GREEN);
		else end();
	}

	private static Vec3 door() {
		return entrance != null ? entrance : start;
	}

	private static boolean noneLeft(Set<String> open) {
		return open.stream().noneMatch(k -> canOpen(ShaftPlan.key(k)));
	}

	/** As the title said it; without the tab list's corpses what you saw yourself decides. */
	private static boolean money(String code) {
		return ShaftType.decided() || ShaftType.grind() ? ShaftType.money() : ShaftPlan.money(code, OPENABLE.size());
	}

	// ------------------------------------------------------------------------------------------------ corpses and mobs

	/** Leads over the corpses and mobs; true when none is left. */
	private static boolean clear(Vec3 me, Set<String> open, boolean all) {
		if (hunted != null) { // the group you are on your way to stays yours until none of it lives
			hunted.retainAll(MOBS.keySet());
			hunted.removeAll(IGNORED);
			if (hunted.isEmpty()) {
				hunted = null;
				plannedFor = 0;
			}
		}
		int planFor = 31 * (31 * (KNOWN.keySet().hashCode() + 1) + keys()) + MET.size() * 2 + (all ? 1 : 0) + 7;
		if (planFor != plannedFor) {
			plannedFor = planFor;
			plan(me, all);
		}
		if (hunted != null) {
			List<Vec3> at = new ArrayList<>();
			for (int id : hunted) at.add(MOBS.get(id));
			lead("Mobs " + hunts, ShaftPlan.middle(at), MineshaftEsp.MOB);
			unreachable(me);
			return false;
		}
		Corpse c = KNOWN.get(next);
		if (c == null) return true;
		lead(CorpseProfit.nice(c.kind()) + " Corpse", c.pos(), c.rgb());
		return false;
	}

	/** For eight seconds no way leads to this group and you get no closer to it: it is left out. */
	private static void unreachable(Vec3 me) {
		if (way == null) return;
		long now = System.currentTimeMillis();
		double d = way.pos().distanceTo(me);
		if (noWaySince == 0 || d < closest - 1 || !Navigator.failed(way)) {
			noWaySince = now;
			closest = d;
		} else if (now - noWaySince > 8000) {
			IGNORED.addAll(hunted);
			noWaySince = 0;
		}
	}

	/** Notes who is there and who died, and who stands together. */
	private static void meet(Map<Integer, Vec3> now, Vec3 me) {
		for (Map.Entry<Integer, Vec3> e : MOBS.entrySet()) { // gone while you stood near: that place is cleared
			if (!now.containsKey(e.getKey()) && e.getValue().distanceToSqr(me) < 24 * 24 && !IGNORED.contains(e.getKey())) CLEARED.add(e.getValue());
		}
		if (CLEARED.size() > 200) CLEARED.subList(0, 100).clear();
		for (Map.Entry<Integer, Vec3> e : now.entrySet()) {
			if (!MET.add(e.getKey())) continue;
			for (Vec3 v : CLEARED) if (v.distanceToSqr(e.getValue()) < 12 * 12) { // it came after the others were dead
				IGNORED.add(e.getKey());
				break;
			}
		}
		// one you walked away from is remembered where it stood, until you are there again
		MOBS.entrySet().removeIf(e -> !now.containsKey(e.getKey()) && e.getValue().distanceToSqr(me) < 32 * 32);
		MOBS.putAll(now);
		List<Integer> ids = new ArrayList<>();
		List<Vec3> at = new ArrayList<>();
		for (Map.Entry<Integer, Vec3> e : MOBS.entrySet()) {
			if (IGNORED.contains(e.getKey()) || ids.size() == 96) continue;
			ids.add(e.getKey());
			at.add(e.getValue());
		}
		List<Group> out = new ArrayList<>();
		for (List<Integer> g : ShaftPlan.groups(at)) {
			Set<Integer> who = new HashSet<>();
			List<Vec3> where = new ArrayList<>();
			for (int i : g) {
				who.add(ids.get(i));
				where.add(at.get(i));
			}
			out.add(new Group(who, ShaftPlan.middle(where)));
		}
		groups = out;
	}

	/** Where to go now: a corpse ({@link #next}) or a group of mobs ({@link #hunted}). */
	private static void plan(Vec3 me, boolean all) {
		List<Integer> ids = new ArrayList<>();
		List<Vec3> at = new ArrayList<>();
		for (Map.Entry<Integer, Corpse> e : KNOWN.entrySet()) {
			if (ids.size() == 6 || !canOpen(e.getValue().key())) continue; // never more than four
			ids.add(e.getKey());
			at.add(e.getValue().pos());
		}
		List<Group> mobs = groups.subList(0, Math.min(16, groups.size()));
		List<Integer> order = ShaftPlan.order(me, at, mobs.stream().map(Group::at).toList(), door(), all);
		next = -1;
		Set<Integer> was = hunted;
		hunted = null;
		if (order.isEmpty()) return;
		int first = order.getFirst();
		if (first < ids.size()) {
			next = ids.get(first);
			return;
		}
		hunted = new HashSet<>(mobs.get(first - ids.size()).ids());
		if (was == null || java.util.Collections.disjoint(was, hunted)) {
			hunts++;
			noWaySince = 0;
		}
	}

	/** The nearest place where a corpse can lie and you have not looked yet; null when there is none. */
	private static Vec3 unseen(String code, Vec3 me) {
		Vec3 best = null;
		for (Vec3 v : ShaftRoutes.corpses(code)) {
			if (v.distanceToSqr(me) < 12 * 12) LOOKED.add(v);
			if (!LOOKED.contains(v) && (best == null || v.distanceToSqr(me) < best.distanceToSqr(me))) best = v;
		}
		return best == null ? null : best.add(0.5, 0, 0.5);
	}

	// ------------------------------------------------------------------------------------------------ gems

	private static void gems(String code, Vec3 me) {
		if (gems == null) {
			end();
			if (Route.active()) { // one of your own runs: it stays
				part = Part.OUT;
				return;
			}
			gems = ShaftRoutes.from(code, me);
			Route.start(gems);
			empty = GlassConfig.get().shaftSkipEmpty ? ShaftVeins.look(net.minecraft.client.Minecraft.getInstance().level, ShaftVeins.wanted(ShaftRoutes.layout(code)), gems.points()) : null;
			look = 0;
			Route.gone(empty);
			return;
		}
		if (Route.current() != gems) { // once round, or ended by you
			part = Part.OUT;
			return;
		}
		if (empty != null) {
			var level = net.minecraft.client.Minecraft.getInstance().level;
			var wanted = ShaftVeins.wanted(ShaftRoutes.layout(code));
			boolean news = false;
			int n = empty.length;
			for (int i = 0; i < 9; i++) { // the next ones at once, the others in turn
				int at = i < 4 ? (Route.index() + i) % n : look++ % n;
				if (!empty[at] && ShaftVeins.empty(level, wanted, gems.points().get(at))) news = empty[at] = true;
			}
			if (news) Route.gone(empty);
			if (Route.current() != gems) { // nothing is left anywhere
				part = Part.OUT;
				return;
			}
		}
		if (used) return;
		var p = gems.points().get(Route.index());
		boolean there = Route.index() > 0 || me.distanceToSqr(p.x() + 0.5, p.y() + 0.5, p.z() + 0.5) < 5 * 5;
		if (!there || !PickaxeAbility.CLOCK.ready(System.currentTimeMillis())) return;
		used = true;
		Titles.useAbility(PickaxeAbility.CLOCK.name());
	}

	// ------------------------------------------------------------------------------------------------ the way

	private static void lead(String name, Vec3 to, int rgb) {
		if (way != null && way.name().equals(name) && way.pos().distanceToSqr(to) < (rgb == MineshaftEsp.MOB ? 9 : 1)) return; // mobs walk about: a few steps are no new way
		way = new Navigator.Target(name, to, rgb, 2.5, true);
		Navigator.plain(way); // marked already: the corpse and the mobs by their glow, the entrance by its beam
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

	/** No key needed, or you have it - or SkyGlass has not seen your sacks yet and cannot say. */
	private static boolean canOpen(String key) {
		return key == null || Stock.seen(key) > 0 || Stock.inSacks(key) == null;
	}
}
