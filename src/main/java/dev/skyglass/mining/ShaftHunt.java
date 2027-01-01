package dev.skyglass.mining;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardTracker;
import dev.skyglass.board.Island;
import dev.skyglass.pace.Beat;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;

/**
 * The way from one Glacite Mineshaft to the next (31.12.2026, phase 4 of Gemstone Shafting): your portal and its seconds, how long the search
 * for one takes, which gemstone fills the pity fastest for you, and what a visit brought. Of this session; the gemstone card shows it
 * ({@link dev.skyglass.mmm.Grinds}). It only looks: it goes nowhere and clicks nothing.
 * <p>
 * Facts of the wiki: a portal stays 30 seconds and is only yours, and after one the pity stands still for a minute while you stay in that lobby.
 */
public final class ShaftHunt {
	private ShaftHunt() {
	}

	/** The numbers alone, without the game (ShaftHuntTest). */
	static final class State {
		static final long OPEN = 30_000, PAUSE = 60_000;
		/** Loading the mineshaft takes a moment; the click may have come in the last second. */
		private static final long LOADING = 8_000;
		/** From here on a stone's pace says something. */
		static final long ENOUGH_MS = 120_000;

		long foundAt, pausedUntil;
		private boolean open;
		private long leftWorldAt;
		int found, missed;
		private long searchMs, allSearchMs;

		boolean in;
		private double value;
		private long since;
		int visits;
		double last, all, best;

		private static final class Stone {
			long ms;
			double points;
		}

		private final Map<String, Stone> stones = new HashMap<>();
		private double pity = Double.NaN;

		void found(long now) {
			if (foundAt != 0 && now - foundAt < 5_000) return; // the same line twice
			if (open) missed++;
			foundAt = now;
			pausedUntil = now + PAUSE;
			open = true;
			leftWorldAt = 0;
			found++;
			allSearchMs += searchMs;
			searchMs = 0;
		}

		void newWorld(long now) {
			pausedUntil = 0;
			pity = Double.NaN;
			if (open && leftWorldAt == 0) leftWorldAt = now;
		}

		/** A look at the open portal: it closed, or you went elsewhere. */
		void look(long now) {
			if (!open || in) return;
			if (now - foundAt > OPEN + LOADING || leftWorldAt != 0 && now - leftWorldAt > LOADING) {
				open = false;
				missed++;
			}
		}

		/** Seconds your portal has left; 0 when there is none to go to. */
		int left(long now) {
			return !open || in || leftWorldAt != 0 || now - foundAt >= OPEN ? 0 : (int) ((OPEN - (now - foundAt) + 999) / 1000);
		}

		void began(long now) {
			open = false;
			in = true;
			value = 0;
			since = now;
		}

		void gain(double coins) {
			if (in) value += coins;
		}

		void ended(boolean counts) {
			if (!in) return;
			in = false;
			if (!counts) return;
			visits++;
			last = value;
			all += value;
			best = Math.max(best, value);
		}

		/** Time at a gemstone in the tunnels, and what the pity says now (NaN: the tab list does not tell). */
		void search(String gem, long ms, boolean atWork, double now) {
			Stone s = gem.isEmpty() ? null : stones.computeIfAbsent(gem, k -> new Stone());
			if (atWork) {
				searchMs += ms;
				if (s != null && !Double.isNaN(now)) s.ms += ms;
			}
			// the tab list tells a few seconds late: a rise right after the last block is still that stone's
			if (s != null && now > pity) s.points += now - pity;
			pity = now;
		}

		/** Pity a minute at this stone; 0 while it is not known well enough. */
		double perMinute(String gem, long from) {
			Stone s = stones.get(gem);
			return s == null || s.ms < from ? 0 : s.points * 60_000 / s.ms;
		}

		/** The stone that fills it fastest, once two were tried for long enough; else null. */
		String fastest() {
			String out = null;
			double most = 0;
			int known = 0;
			for (String g : stones.keySet()) {
				double p = perMinute(g, ENOUGH_MS);
				if (p <= 0) continue;
				known++;
				if (p > most) {
					most = p;
					out = g;
				}
			}
			return known < 2 ? null : out;
		}

		/** Minutes at work until the pity is full at this stone; -1 when nobody can say. */
		int minutes(String gem, double have, double full) {
			double p = perMinute(gem, 30_000);
			return p <= 0 || have >= full ? -1 : (int) Math.ceil((full - have) / p);
		}

		/** How long the search for a portal took on average, in ms at work. */
		long each() {
			return found == 0 ? 0 : allSearchMs / found;
		}

		double average() {
			return visits == 0 ? 0 : all / visits;
		}
	}

	private static State state = new State();
	private static final int EVERY = 10;
	private static final long AT_WORK = 5_000, LATE = 8_000, WAY = 60_000;
	/** The type of the mineshaft you are in: its own reader forgets it as you leave. */
	private static String type = "";
	private static int ticks = Beat.phase();
	private static Object world;
	private static long looked;

	public static void init() {
		Beat.end("mining.ShaftHunt", ShaftHunt::tick);
	}

	private static void tick(Minecraft mc) {
		if (++ticks % EVERY != 0) return;
		long now = System.currentTimeMillis(), ms = Math.min(1_000, now - looked);
		looked = now;
		if (mc.level != world) {
			world = mc.level;
			state.newWorld(now);
		}
		if (mc.player == null || mc.level == null) return;
		state.look(now);
		if (state.in && !ShaftType.current().isEmpty()) type = ShaftType.current().substring(0, 4);
		if (!tunnels(mc) || now - GemFocus.gemAt() > WAY) return;
		ShaftLog.searched(GemFocus.gem(), ms); // the way to the next vein is part of it, a break is not
		if (now - GemFocus.gemAt() > LATE) return;
		double[] p = BoardTracker.pity(BoardReader.tab(), false);
		state.search(GemFocus.gem(), ms, now - GemFocus.gemAt() < AT_WORK, p == null ? Double.NaN : p[0]);
	}

	private static boolean tunnels(Minecraft mc) {
		return !state.in && mc.player != null && GemFocus.on() && BoardReader.island() == Island.DWARVEN && OreEsp.inTunnelMiningArea(Island.DWARVEN, mc.player.blockPosition().getZ());
	}

	/** "WOW! You found a Glacite Mineshaft portal!" */
	static void found() {
		int before = state.found;
		state.found(System.currentTimeMillis());
		if (state.found > before) ShaftLog.portal();
	}

	static void began() {
		type = "";
		state.began(System.currentTimeMillis());
	}

	static void ended(boolean counts, int corpses, long ms) {
		if (counts && state.in) ShaftLog.visited(type, corpses, ms, state.value);
		state.ended(counts);
	}

	/** Something mined or looted was booked ({@code coins} below nothing: it went into a craft, or a key was used up). */
	public static void gain(String id, double coins) {
		state.gain(coins);
		if (coins != 0 && tunnels(Minecraft.getInstance())) ShaftLog.earned(id, coins);
	}

	public static void reset() {
		boolean in = state.in;
		state = new State();
		if (in) state.began(System.currentTimeMillis());
	}

	// ------------------------------------------------------------------------------------------------ for the card --

	public static long foundAt() {
		return state.foundAt;
	}

	public static int left() {
		return state.left(System.currentTimeMillis());
	}

	/** Seconds the pity still stands still. */
	public static int paused() {
		return (int) Math.max(0, (state.pausedUntil - System.currentTimeMillis() + 999) / 1000);
	}

	public static int portals() {
		return state.found;
	}

	public static int missed() {
		return state.missed;
	}

	public static long each() {
		return state.each();
	}

	public static int minutes(double have, double full) {
		return state.minutes(GemFocus.gem(), have, full);
	}

	public static String fastest() {
		return state.fastest();
	}

	public static int perMinute(String gem) {
		return (int) Math.round(state.perMinute(gem, State.ENOUGH_MS));
	}

	public static boolean in() {
		return state.in;
	}

	/** What this visit brought so far, less the keys. */
	public static double now() {
		return state.value;
	}

	public static String time() {
		return ShaftRun.time(System.currentTimeMillis() - state.since);
	}

	/** The mineshaft you are in ("Onyx"), else "This mineshaft". */
	public static String name() {
		String c = ShaftType.current();
		return c.isEmpty() ? "This mineshaft" : ShaftType.name(c.substring(0, 4)) + (c.endsWith("C") ? " Crystal" : "");
	}

	/** The mineshaft of the last visit ("Jasper"). */
	static String visited() {
		return type.isEmpty() ? "Mineshaft" : ShaftType.name(type);
	}

	public static int visits() {
		return state.visits;
	}

	public static double last() {
		return state.last;
	}

	public static double average() {
		return state.average();
	}

	/** The last one was the best of several. */
	public static boolean lastWasBest() {
		return state.visits > 1 && state.last > 0 && state.last >= state.best;
	}
}
