package dev.skyglass.pace;

import dev.skyglass.config.GlassConfig;
import java.util.Locale;
import net.minecraft.client.Minecraft;

/**
 * The FPS brake (27.12.2026): when the frames stay under the wanted number, SkyGlass's own effects step back - to Minimal without flowing
 * light, never off (1.1.2027: the moments went with them) - and come back when there is room again. Your settings are not touched: {@link #cap} only lowers what is read from them.
 */
public final class Brake {
	private Brake() {
	}

	/** Under the goal for this long: one step down. */
	static final long DOWN = 2_000_000_000L;
	/** Clearly over the goal for this long: one step up. It doubles whenever that step was wrong, up to {@link #LONGEST}. */
	static final long UP = 10_000_000_000L, LONGEST = 160_000_000_000L;
	/** A step up needs this much more than the goal, and never more frames than {@link #MORE}: with a goal of 120 it asked for 135 and hardly ever got them. */
	private static final double ROOM = 1.15, MORE = 8;
	/** A longer pause between two frames is a menu, a warp or a loading screen, no slow frame. */
	private static final long GAP = 400_000_000L;

	private static int step;
	private static long last, slow, fast, raised, wait = UP;
	private static double mean;
	private static int screen = Integer.MAX_VALUE;
	private static long asked;

	/** Once per frame of the HUD. */
	public static void frame(Minecraft mc) {
		GlassConfig c = GlassConfig.get();
		if (!c.fpsBrake || !mc.isWindowActive()) {
			if (!c.fpsBrake) step = 0;
			rest();
			return;
		}
		long now = System.nanoTime();
		if (now - asked > GAP * 10) {
			asked = now;
			screen = mc.options.enableVsync().get() ? screenRate(mc) : Integer.MAX_VALUE;
		}
		frame(now, goal(c.fpsGoal, Math.min(screen, mc.getFramerateLimitTracker().getFramerateLimit())));
	}

	/** With VSync the game draws no more than this. */
	private static int screenRate(Minecraft mc) {
		var monitor = mc.getWindow().findBestMonitor();
		int rate = monitor == null ? 0 : (int) monitor.currentMode().getRefreshRate();
		return rate > 0 ? rate : 60;
	}

	/** The goal, but never more than the game is allowed to draw (its limit, away from the keyboard, VSync) - or a limit of 60 would keep the brake on for good. */
	static double goal(int wanted, int limit) {
		return Math.min(wanted, limit * 0.8);
	}

	static void frame(long now, double goal) {
		long d = now - last;
		last = now;
		if (d <= 0 || d > GAP) {
			mean = 0;
			slow = fast = 0;
			return;
		}
		mean = mean == 0 ? d : mean + (d - mean) * Math.min(1, d / 2.5e8); // about the last quarter of a second
		double fps = 1e9 / mean;
		slow = fps < goal ? slow + d : 0;
		fast = fps > Math.min(goal * ROOM, goal + MORE) ? fast + d : 0;
		if (slow >= DOWN && step < 1) {
			if (raised != 0 && now - raised < UP) wait = Math.min(LONGEST, wait * 2); // it had just come back: longer until the next try
			raised = 0;
			step++;
			slow = fast = 0;
		} else if (fast >= wait && step > 0) {
			step--;
			raised = now;
			slow = fast = 0;
		} else if (raised != 0 && now - raised > LONGEST) {
			wait = UP;
			raised = 0;
		}
	}

	private static void rest() {
		last = 0;
		mean = 0;
		slow = fast = 0;
	}

	/** 0: everything as set, 1: at most Minimal. */
	public static int step() {
		return step;
	}

	/** The effects that are drawn now, for the level that is set. */
	public static int cap(int effects) {
		return Math.min(effects, 2 - step);
	}

	static String word() {
		GlassConfig c = GlassConfig.get();
		if (!c.fpsBrake) return "FPS brake: off.";
		return String.format(Locale.ROOT, "FPS brake (%d): %s", c.fpsGoal, step == 0 ? "not needed, effects as you set them." : "effects at Minimal for now.");
	}

	static void clear() {
		step = 0;
		wait = UP;
		raised = 0;
		rest();
	}
}
