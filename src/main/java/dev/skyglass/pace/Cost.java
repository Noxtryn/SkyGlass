package dev.skyglass.pace;

import dev.skyglass.debug.DebugLog;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.LongSupplier;

/**
 * What each part of SkyGlass costs (27.12.2026): the ticks of {@link Beat}, the cards of {@code hud/HudCards} and what is drawn in the world.
 * It always runs, so the answer is there after a stutter, not only when somebody looked for it: two clock reads per part and tick, and in the
 * frames only every {@value #EVERY}th one is measured. {@code /sg perf} reads it. Game thread only.
 */
public final class Cost {
	private Cost() {
	}

	public enum Kind {
		TICK, HUD, WORLD
	}

	/** Every how many frames one is measured. */
	static final int EVERY = 8;
	/** How long one measured piece lasts; the answer is made of the last full one and the running one. */
	static final long PIECE = 20_000_000_000L;

	static LongSupplier clock = System::nanoTime;

	/** One part: what it took in this piece and in the one before. */
	public static final class Part {
		final Kind kind;
		final String name;
		private long sum, worst, sumBefore, worstBefore;

		Part(Kind kind, String name) {
			this.kind = kind;
			this.name = name;
		}

		public void add(long ns) {
			sum += ns;
			if (ns > worst) worst = ns;
		}
	}

	/** @param share the part of all time in percent; @param worst its longest single run in milliseconds */
	public record Line(Kind kind, String name, double share, double worst) {
	}

	private static final List<Part> ALL = new ArrayList<>();
	private static long from = clock.getAsLong(), before;
	private static int frame;
	private static boolean measured;

	public static Part part(Kind kind, String name) {
		for (Part p : ALL) if (p.kind == kind && p.name.equals(name)) return p;
		Part p = new Part(kind, name);
		ALL.add(p);
		return p;
	}

	/** Once per frame, before anything of SkyGlass is drawn in it. */
	public static void frame() {
		measured = ++frame % EVERY == 0;
	}

	/** Whether this frame is one of the measured ones. */
	public static boolean measured() {
		return measured;
	}

	/** Once per tick: starts a new piece when this one is long enough. */
	static void turn() {
		long now = clock.getAsLong();
		if (now - from < PIECE) return;
		before = now - from;
		from = now;
		for (Part p : ALL) {
			p.sumBefore = p.sum;
			p.worstBefore = p.worst;
			p.sum = p.worst = 0;
		}
	}

	/** All parts that did anything, the dearest first. */
	public static List<Line> lines() {
		double time = Math.max(1, clock.getAsLong() - from + before);
		List<Line> out = new ArrayList<>();
		for (Part p : ALL) {
			long ns = (p.sum + p.sumBefore) * (p.kind == Kind.TICK ? 1 : EVERY);
			if (ns > 0) out.add(new Line(p.kind, p.name, ns * 100 / time, Math.max(p.worst, p.worstBefore) / 1e6));
		}
		out.sort(Comparator.comparingDouble(Line::share).reversed());
		return out;
	}

	/** The answer to {@code /sg perf}. */
	public static List<String> report(int fps) {
		List<Line> lines = lines();
		double tick = 0, hud = 0, world = 0;
		for (Line l : lines) {
			switch (l.kind) {
				case TICK -> tick += l.share;
				case HUD -> hud += l.share;
				case WORLD -> world += l.share;
			}
		}
		List<String> out = new ArrayList<>();
		out.add(String.format(Locale.ROOT, "%d fps. SkyGlass takes %.1f%% of the time: logic %.1f, cards %.1f, world %.1f.", fps, tick + hud + world, tick, hud, world));
		for (Line l : lines.subList(0, Math.min(8, lines.size())))
			out.add(String.format(Locale.ROOT, "%.2f%%  %s (%s), longest %.1f ms", l.share, l.name, l.kind == Kind.TICK ? "logic" : l.kind == Kind.HUD ? "card" : "world", l.worst));
		out.add(Brake.word());
		return out;
	}

	// ------------------------------------------------------------------------------------------------ the world

	private static Part drawing;
	private static long since;

	/** What is drawn in the world from here on belongs to {@code name}; null: the drawing is over. Also tells the debug recording. */
	public static void world(String name) {
		if (DebugLog.on) DebugLog.scope(name == null ? null : "esp." + name);
		if (!measured && drawing == null) return;
		long now = clock.getAsLong();
		if (drawing != null) drawing.add(now - since);
		drawing = name == null || !measured ? null : part(Kind.WORLD, name);
		since = now;
	}

	static void clear() {
		ALL.clear();
		drawing = null;
		measured = false;
		frame = 0;
		before = 0;
		from = clock.getAsLong();
	}
}
