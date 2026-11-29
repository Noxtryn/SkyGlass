package dev.skyglass.events;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.nav.Navigator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Heavy Pearls in the Belly of the Beast (Crimson Isle; 1.59.27, rebuilt in 1.59.28 on what is known of the place, asked for): the
 * quickest climb over every pearl and then to the way out. The navigator's path leads to the next pearl - on foot and over jumps,
 * never by the teleport ways - and thin lines join the pearls after it, each boxed and numbered.
 * <p>
 * What the place is (facts about the game: the Hypixel SkyBlock wiki, and the places of the Crimson Isle in the SkyHanni-REPO's island
 * graph, MIT): the stomach is a hollow under the Matriarch. Up to three piles of pearls stand in it at different heights; a pile is a
 * slime (that is what you hit) under armor stands with the pearl's head, some with a "COLLECT!" tag. Acid rises from the floor, so
 * the round goes upwards: going back down counts as a long way. You get out by punching the towers of pigs that hang from the top -
 * the path ends where you stand to reach one.
 * <p>
 * {@code /sg pearl exit} sets another way out (where you stand), {@code /sg pearl exit clear} takes the known ones again. It only
 * shows the way: it never moves, aims or hits for you.
 */
public final class HeavyPearls {
	private HeavyPearls() {
	}

	private static final int PEARL = 0xC77DFF, EXIT = 0x6BE68A;
	/** The stomach, with a margin: the Matriarch's Lair above it starts at y 38. */
	private static final int X0 = -562, X1 = -524, Y0 = 8, Y1 = 36, Z0 = -909, Z1 = -869;
	/** Where you stand to punch a tower of pigs, and the top of the stomach (for the order of the round). */
	private static final int[][] PUNCH = {{-541, 27, -886}, {-540, 28, -893}, {-544, 28, -891}};
	private static final Vec3 TOP = new Vec3(-540.5, 28, -888.5);

	/** The piles still standing, in the order of the round. */
	private static List<Vec3> route = List.of();
	private static Navigator.Target mine;
	private static boolean active;
	/** The game said "find a way to the top": no pearl is left for you, whatever still stands there. */
	private static boolean escape;
	private static int ticks;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(HeavyPearls::tick);
	}

	private static boolean inBox(double x, double y, double z) {
		return x >= X0 && x <= X1 && y >= Y0 && y <= Y1 && z >= Z0 && z <= Z1;
	}

	/** In the stomach: the board says so, or you are on the Crimson Isle inside the hollow. */
	private static boolean inside(Minecraft mc) {
		BoardState st = BoardReader.state();
		if (st != null && st.location != null && st.location.toLowerCase(Locale.ROOT).contains("belly of the beast")) return true;
		return BoardReader.island() == Island.CRIMSON && inBox(mc.player.getX(), mc.player.getY(), mc.player.getZ());
	}

	private static void tick(Minecraft mc) {
		GlassConfig cfg = GlassConfig.get();
		if (mc.player == null || mc.level == null || !cfg.heavyPearls || !inside(mc)) {
			if (active) leave();
			return;
		}
		active = true;
		Vec3 me = mc.player.position();
		if (ticks++ % 5 == 0) route = escape ? List.of() : plan(me, scan(mc)); // four times a second: the place is small
		aim(me, cfg);
	}

	private static void leave() {
		active = false;
		escape = false;
		route = List.of();
		if (mine != null && Navigator.target() == mine) Navigator.stop();
		mine = null;
	}

	/** A chat line: a pearl taken (look again at once), or the game sending you to the top. */
	public static void onChat(String t) {
		if (!active) return;
		if (t.contains("You collected a Heavy Pearl")) ticks = 0;
		else if (t.contains("Find a way to reach the top of the stomach")) {
			escape = true;
			ticks = 0;
		}
	}

	// ------------------------------------------------------------------------------------------------- pearls --

	/** Every pile in the stomach: its slime, or - should the slime not be there for you - the "COLLECT!" tag over it. */
	private static List<Vec3> scan(Minecraft mc) {
		List<Vec3> out = new ArrayList<>();
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!e.isAlive()) continue;
			boolean pile = e.getType() == EntityTypes.SLIME
					|| e instanceof ArmorStand && e.hasCustomName() && dev.skyglass.world.NameCache.plain(e).toUpperCase(Locale.ROOT).contains("COLLECT");
			if (!pile) continue;
			Vec3 p = e.position();
			if (!inBox(p.x, p.y, p.z)) continue;
			int same = -1;
			for (int i = 0; i < out.size() && same < 0; i++) {
				if (Math.hypot(out.get(i).x - p.x, out.get(i).z - p.z) < 1.5 && Math.abs(out.get(i).y - p.y) < 5) same = i;
			}
			if (same < 0) out.add(p);
			else if (p.y < out.get(same).y) out.set(same, p); // the slime stands lowest: that is where you hit
		}
		return out;
	}

	// ------------------------------------------------------------------------------------------------- order --

	/** What a stretch costs: the way along the ground, climbing one and a half times, going back down five times (the acid rises). */
	private static double walk(Vec3 a, Vec3 b) {
		double dy = b.y - a.y;
		return Math.hypot(a.x - b.x, a.z - b.z) + (dy > 0 ? 1.5 * dy : -5 * dy);
	}

	/**
	 * The round over the piles found. The pile you are on your way to stays the next one while it stands - two rounds of nearly the
	 * same length would else take turns as you move, and the path with them - and the rest is ordered from there.
	 */
	private static List<Vec3> plan(Vec3 me, List<Vec3> piles) {
		Vec3 next = null;
		if (!route.isEmpty()) {
			Vec3 old = route.get(0);
			for (Vec3 p : piles) {
				if (Math.hypot(p.x - old.x, p.z - old.z) < 1.5 && Math.abs(p.y - old.y) < 5) {
					next = p;
					break;
				}
			}
		}
		if (next == null) return order(me, piles);
		List<Vec3> rest = new ArrayList<>(piles);
		rest.remove(next);
		List<Vec3> out = new ArrayList<>(piles.size());
		out.add(next);
		out.addAll(order(next, rest));
		return out;
	}

	/** The piles in the order of the quickest round: from you over all of them to the top (every order is tried - there are three). */
	private static List<Vec3> order(Vec3 me, List<Vec3> piles) {
		if (piles.size() < 2) return piles;
		List<Vec3> ps = new ArrayList<>(piles);
		if (ps.size() > 6) { // far more than the game puts there: the six nearest are plenty to choose from
			ps.sort((a, b) -> Double.compare(walk(me, a), walk(me, b)));
			ps = new ArrayList<>(ps.subList(0, 6));
		}
		int n = ps.size();
		int[] best = new int[n], cur = new int[n];
		double[] bestLen = {Double.MAX_VALUE};
		permute(ps, me, 0, 0, cur, new boolean[n], best, bestLen);
		List<Vec3> out = new ArrayList<>(n);
		for (int i : best) out.add(ps.get(i));
		return out;
	}

	private static void permute(List<Vec3> ps, Vec3 from, int depth, double len, int[] cur, boolean[] used, int[] best, double[] bestLen) {
		if (len >= bestLen[0]) return;
		int n = ps.size();
		if (depth == n) {
			double total = len + walk(from, TOP);
			if (total < bestLen[0]) {
				bestLen[0] = total;
				System.arraycopy(cur, 0, best, 0, n);
			}
			return;
		}
		for (int i = 0; i < n; i++) {
			if (used[i]) continue;
			used[i] = true;
			cur[depth] = i;
			permute(ps, ps.get(i), depth + 1, len + walk(from, ps.get(i)), cur, used, best, bestLen);
			used[i] = false;
		}
	}

	// ------------------------------------------------------------------------------------------------- path --

	/** The way out: the one set by hand, else the nearest spot under a tower of pigs. */
	private static Vec3 wayOut(GlassConfig cfg, Vec3 me) {
		int[] e = cfg.pearlExit;
		if (e != null && e.length == 3) return new Vec3(e[0] + 0.5, e[1], e[2] + 0.5);
		Vec3 best = null;
		double bd = Double.MAX_VALUE;
		for (int[] p : PUNCH) {
			Vec3 v = new Vec3(p[0] + 0.5, p[1], p[2] + 0.5);
			double d = walk(me, v);
			if (d < bd) {
				bd = d;
				best = v;
			}
		}
		return best;
	}

	/** The path to the next pile - or, with none left, to the way out. */
	private static void aim(Vec3 me, GlassConfig cfg) {
		Navigator.Target cur = Navigator.target();
		if (cur != null && cur != mine) return; // another guide (a waypoint, ...) is running: it is not taken over
		if (!route.isEmpty()) {
			go("Heavy Pearl" + (route.size() > 1 ? " (" + route.size() + " to go)" : ""), route.get(0), PEARL, 2.5);
			return;
		}
		// the same spot while you walk to it: the nearest one is chosen once, when the last pile is gone
		if (mine != null && Navigator.target() == mine && mine.name().startsWith("Way out")) return;
		go("Way out: punch the pigs above", wayOut(cfg, me), EXIT, 1.5);
	}

	private static void go(String label, Vec3 pos, int color, double reach) {
		if (mine != null && Navigator.target() == mine && mine.name().equals(label) && mine.pos().distanceTo(pos) < 0.3) return;
		boolean same = mine != null && Navigator.target() == mine && mine.name().equals(label) && mine.pos().distanceTo(pos) < 6;
		mine = new Navigator.Target(label, pos, color, reach, true);
		if (same) Navigator.follow(mine);
		else Navigator.go(mine);
		Navigator.walk(mine); // on the ground, asked for: never the teleport ways
		Navigator.jumps(mine); // gaps you can jump count as steps here
	}

	/** Called once per frame while the gizmos are collected: every pile boxed and numbered, the round after the next one as thin lines. */
	public static void emit() {
		if (!active || route.isEmpty()) return;
		int line = 0x90000000 | PEARL, edge = 0xFF000000 | PEARL;
		TextGizmo.Style num = TextGizmo.Style.forColorAndCentered(edge).withScale(0.7f);
		Vec3 prev = null;
		for (int i = 0; i < route.size(); i++) {
			Vec3 p = route.get(i).add(0, 1.2, 0); // the pearl hangs a good block over its slime
			Gizmos.cuboid(new AABB(p.x - 0.45, p.y - 0.45, p.z - 0.45, p.x + 0.45, p.y + 0.45, p.z + 0.45), GizmoStyle.strokeAndFill(edge, 2.5f, 0x30000000 | PEARL)).setAlwaysOnTop();
			if (route.size() > 1) Gizmos.billboardText(String.valueOf(i + 1), p.add(0, 0.9, 0), num).setAlwaysOnTop();
			if (prev != null) Gizmos.line(prev, p, line, 2.5f).setAlwaysOnTop();
			prev = p;
		}
	}

	/** {@code /sg pearl exit [clear]}: the way out is where you stand, or the known spots again. */
	public static String setExit(boolean clear) {
		GlassConfig cfg = GlassConfig.get();
		Minecraft mc = Minecraft.getInstance();
		if (clear) {
			cfg.pearlExit = null;
			GlassConfig.save();
			return "Heavy Pearls: back to the known way out (under the towers of pigs).";
		}
		if (mc.player == null) return "Not in a world.";
		cfg.pearlExit = new int[] {mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ()};
		GlassConfig.save();
		return "Heavy Pearls: way out set to " + cfg.pearlExit[0] + " " + cfg.pearlExit[1] + " " + cfg.pearlExit[2] + ".";
	}
}
