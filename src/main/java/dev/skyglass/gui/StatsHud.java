package dev.skyglass.gui;

import dev.skyglass.config.GlassConfig;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.protocol.ping.ServerboundPingRequestPacket;
import net.minecraft.util.Util;

/**
 * FPS | Ping | TPS | CPS in one line at the very top left, FPS pink, ping blue, TPS green, CPS orange: four small instruments ({@link StatsCard}),
 * in Classic a line of text. This class measures.
 * <ul>
 * <li><b>Ping</b> (1.56.11): measured by SkyGlass itself, like the F3 network chart: once a second a ping request goes to the server,
 * which answers at once on its network thread; the round trip is the real ping to the server you are on, average of the last five.
 * The tab list's number (only refreshed every few seconds, and some servers fake it) is only the fallback until the first answer.</li>
 * <li><b>TPS</b> (1.56.11): the server's own value where it gives it - in singleplayer straight from the built-in server, on a server
 * where you are operator from the server's tick-time samples (the ones F3's TPS chart shows; the server sends them only to operators).
 * Elsewhere a server does not tell its TPS, so it is estimated from the world-time packet (once per 20 ticks) and shown with "~".</li>
 * <li><b>CPS</b> (1.56.11): your left clicks in the game (hits and clicks into the air) in the last second.</li>
 * </ul>
 */
public final class StatsHud {
	private StatsHud() {
	}

	private static final int PINK = 0xFF7AD9;
	private static final int BLUE = 0x6CB8FF;
	private static final int GREEN = 0x6CFF8A;
	private static final int ORANGE = 0xFFB454;

	// ------------------------------------------------------------------------------------- tps: estimate ---

	private static final int WINDOW = 6;
	private static final double[] SAMPLES = new double[WINDOW];
	private static int count;
	private static int filled;
	private static long lastPacket;
	private static boolean offThread;

	/** A world-time packet arrived (the mixin calls this when the packet is received). */
	public static void onTimePacket(boolean mainThread) {
		if (!mainThread) offThread = true;
		else if (offThread) return; // the same packet again, handled on the game thread: already counted at arrival
		long now = System.nanoTime();
		if (lastPacket != 0) {
			double ms = (now - lastPacket) / 1_000_000.0;
			if (ms > 20 && ms < 6000) { // longer gaps are loading screens and the like
				double tps = Math.min(20.0, 20_000.0 / ms);
				SAMPLES[count++ % WINDOW] = tps;
				filled = Math.min(WINDOW, filled + 1);
			} else if (ms >= 6000) {
				filled = 0;
				count = 0;
			}
		}
		lastPacket = now;
	}

	public static void reset() {
		filled = 0;
		count = 0;
		lastPacket = 0;
		offThread = false;
		synchronized (TICKS) {
			tickFilled = 0;
			tickCount = 0;
			lastTickSample = 0;
		}
		synchronized (PINGS) {
			pingFilled = 0;
			pingCount = 0;
		}
	}

	/** Estimate from the world-time packets, 0 .. 20, or -1 when there is not enough yet. */
	private static double estimatedTps() {
		if (filled < 2) return -1;
		double s = 0;
		for (int i = 0; i < filled; i++) s += SAMPLES[i];
		return s / filled;
	}

	// ------------------------------------------------------------------------------- tps: from the server ---

	private static final long[] TICKS = new long[20];
	private static int tickCount, tickFilled;
	private static long lastTickSample;

	/**
	 * One tick-time sample from the server (ClientboundDebugSamplePacket, TICK_TIME; network thread). Its first value is the time
	 * from one tick's start to the next one's, waiting included - so 20 of them a second is a server at full speed.
	 */
	public static void onTickSample(long[] sample) {
		if (sample == null || sample.length == 0 || sample[0] <= 0) return;
		synchronized (TICKS) {
			TICKS[tickCount++ % TICKS.length] = sample[0];
			tickFilled = Math.min(TICKS.length, tickFilled + 1);
			lastTickSample = System.currentTimeMillis();
		}
	}

	/** The server's TPS from its own samples, or -1 when none came in the last three seconds (not operator, or not sent). */
	private static double serverTps(Minecraft mc) {
		synchronized (TICKS) {
			if (tickFilled < 3 || System.currentTimeMillis() - lastTickSample > 3000) return -1;
			double s = 0;
			for (int i = 0; i < tickFilled; i++) s += TICKS[i];
			double nanos = s / tickFilled;
			return Math.min(tickRate(mc), 1_000_000_000.0 / nanos);
		}
	}

	/** The TPS the server aims for (20 unless changed with /tick rate). */
	private static double tickRate(Minecraft mc) {
		return mc.level != null ? mc.level.tickRateManager().tickrate() : 20.0;
	}

	/** Whether the TICK_TIME samples should be asked for (ClientDebugSubscriberMixin): on a server, with this bar on. */
	public static boolean wantsTickSamples() {
		Minecraft mc = Minecraft.getInstance();
		return GlassConfig.get().statsHud && !mc.hasSingleplayerServer();
	}

	// ------------------------------------------------------------------------------------------------ ping ---

	private static final long[] PINGS = new long[5];
	private static int pingCount, pingFilled;
	private static long pingSentAt;

	/** A pong came back (network thread): the round trip of the request it answers. */
	public static void onPong(long sentMillis) {
		long rtt = Util.getMillis() - sentMillis;
		if (rtt < 0 || rtt > 30_000) return;
		synchronized (PINGS) {
			PINGS[pingCount++ % PINGS.length] = rtt;
			pingFilled = Math.min(PINGS.length, pingFilled + 1);
		}
	}

	/** Your ping in ms: the measured one; until the first answer the number from the tab list; -1 when neither is known. */
	private static long ping(Minecraft mc) {
		long ping = measuredPing();
		if (ping >= 0) return ping;
		var conn = mc.getConnection();
		PlayerInfo pi = conn != null ? conn.getPlayerInfo(mc.player.getUUID()) : null;
		return pi == null ? -1 : pi.getLatency();
	}

	/** The same for a timer: 0 when it is not known, and never more than half a second. */
	public static long pingMs(Minecraft mc) {
		return Math.clamp(ping(mc), 0, 500);
	}

	/** The round trip to the server as measured, the middle one of the last five, in ms; -1 before the first answer. Never the tab list's number. */
	public static long roundTrip() {
		synchronized (PINGS) {
			if (pingFilled == 0) return -1;
			long[] a = java.util.Arrays.copyOf(PINGS, pingFilled);
			java.util.Arrays.sort(a);
			return Math.min(1000, a[a.length / 2]);
		}
	}

	private static long measuredPing() {
		synchronized (PINGS) {
			if (pingFilled == 0) return -1;
			long s = 0;
			for (int i = 0; i < pingFilled; i++) s += PINGS[i];
			return Math.round(s / (double) pingFilled);
		}
	}

	/** Once a second a ping request to the server (as the F3 network chart does). Also for a timer that needs your ping while this card is off. */
	public static void measure(Minecraft mc) {
		var conn = mc.getConnection();
		if (conn == null) return;
		long now = Util.getMillis();
		if (now - pingSentAt < 1000) return;
		pingSentAt = now;
		conn.send(new ServerboundPingRequestPacket(now));
	}

	// ------------------------------------------------------------------------------------------------- cps ---

	private static final long[] CLICKS = new long[64];
	private static int clickCount;

	/** A left click in the game (MinecraftMixin on startAttack). */
	public static void onClick() {
		CLICKS[clickCount++ % CLICKS.length] = System.currentTimeMillis();
	}

	private static int cps() {
		long now = System.currentTimeMillis();
		int n = 0;
		for (long t : CLICKS) if (t != 0 && now - t <= 1000) n++;
		return n;
	}

	// ---------------------------------------------------------------------------------------------- draw ---

	/** How good each number is, gliding (Classic colours its numbers by it). */
	private static final float[] SHOWN = {-1, -1, -1, -1};
	private static long lastFrame;
	private static final StatsCard CARD = new StatsCard();

	/** The time of the last frames in ms: the slowest hundredth of them says more about how smooth it runs than the mean. */
	private static final float[] FRAMES = new float[512], SORTED = new float[512];
	private static int frameCount;
	private static long lowAt;
	private static int low = -1, most = 60;

	/** The rate of the slowest hundredth of {@code n} frames; -1 while there are too few. */
	static int low(float[] ms, int n, float[] sorted) {
		if (n < 100) return -1;
		System.arraycopy(ms, 0, sorted, 0, n);
		java.util.Arrays.sort(sorted, 0, n);
		int worst = Math.max(1, n / 100);
		float sum = 0;
		for (int i = n - worst; i < n; i++) sum += sorted[i];
		return Math.round(1000f * worst / sum);
	}

	/** The most frames there can be: your limit, or your screen's rate when there is none. */
	private static int wanted(Minecraft mc) {
		int limit = mc.options.framerateLimit().get();
		int rate = mc.getWindow().getRefreshRate(); // #mc26.2
		//#mc26.3 var mode = mc.getWindow().getActiveVideoMode();
		//#mc26.3 int rate = mode == null ? 0 : Math.round(mode.getRefreshRate());
		int screen = Math.max(60, rate);
		return mc.options.enableVsync().get() || limit >= 260 ? screen : Math.max(30, limit);
	}

	/** How far the last pings are from their mean, in ms: a steady 140 plays better than one that jumps. */
	private static long jitter() {
		synchronized (PINGS) {
			if (pingFilled < 3) return -1;
			long s = 0, far = 0;
			for (int i = 0; i < pingFilled; i++) s += PINGS[i];
			for (int i = 0; i < pingFilled; i++) far = Math.max(far, Math.abs(PINGS[i] - s / pingFilled));
			return far;
		}
	}

	private static int bestCps;
	private static long bestAt;

	public static void render(GuiGraphicsExtractor g) {
		GlassConfig cfg = GlassConfig.get();
		Minecraft mc = Minecraft.getInstance();
		if (!cfg.statsHud || mc.player == null) return;
		measure(mc); // keeps measuring while F3 is open too
		long nano = System.nanoTime(), time = System.currentTimeMillis();
		float dt = lastFrame == 0 ? 1f : (nano - lastFrame) / 1_000_000_000f;
		lastFrame = nano;
		if (dt > 0 && dt < 0.5f) FRAMES[frameCount++ % FRAMES.length] = dt * 1000f; // longer ones are loading, not lag
		if (mc.getDebugOverlay().showDebugScreen()) return;
		if (time - lowAt > 500) {
			lowAt = time;
			most = wanted(mc);
			low = low(FRAMES, Math.min(frameCount, FRAMES.length), SORTED);
		}
		int fps = mc.getFps();
		long ping = ping(mc);

		double tps;
		boolean exact = true;
		long stuck = 0; // how long the server has not moved on
		IntegratedServer sp = mc.getSingleplayerServer();
		if (sp != null) {
			float mspt = sp.getCurrentSmoothedTickTime();
			double rate = sp.tickRateManager().tickrate();
			tps = mspt <= 0 ? rate : Math.min(rate, 1000.0 / mspt);
		} else {
			tps = serverTps(mc);
			if (tps < 0) {
				tps = estimatedTps();
				exact = false;
				if (filled >= 2) stuck = (nano - lastPacket) / 1_000_000;
			}
		}
		int cps = cps();
		if (cps >= bestCps || time - bestAt > 10_000) {
			bestCps = cps;
			bestAt = time;
		}

		String tpsText = tps < 0 ? "--" : (exact ? "" : "~") + String.format(Locale.ROOT, "%.1f", tps);
		float[] health = {Math.min(1f, fps / (float) most), ping < 0 ? 0f : 1f - Math.min(1f, ping / 300f), tps < 0 ? 0f : (float) Math.min(1.0, tps / 20.0),
				Math.min(1f, cps / 12f)};
		if (Theme.classic()) {
			for (int i = 0; i < SHOWN.length; i++) SHOWN[i] = SHOWN[i] < 0 ? health[i] : SHOWN[i] + (health[i] - SHOWN[i]) * Math.min(1f, Math.min(0.1f, dt) * 5f);
			String[] values = {String.valueOf(fps), ping < 0 ? "--" : ping + "ms", tpsText, String.valueOf(cps)};
			int total = -8;
			for (int i = 0; i < NAMES.length; i++) total += mc.font.width(NAMES[i] + ": ") + mc.font.width(values[i]) + 8;
			dev.skyglass.hud.HudLayout.begin(g, "stats", 4, 4, total, 14);
			try {
				plain(g, mc.font, values, 4, 4);
			} finally {
				dev.skyglass.hud.HudLayout.end(g);
			}
			return;
		}
		long jitter = jitter();
		boolean lag = stuck > 2500;
		StatsCard.Reading[] now = {
				new StatsCard.Reading(String.valueOf(fps), "FPS", low < 0 ? "" : "low " + low, health[0], PINK, true, false),
				new StatsCard.Reading(ping < 0 ? "--" : String.valueOf(ping), "ms", jitter < 0 ? "ping" : "ping \u00b1" + jitter, health[1], BLUE, ping >= 0, false),
				new StatsCard.Reading(tpsText, "TPS", lag ? "lag " + stuck / 1000 + "s" : tps < 0 ? "" : tps >= 19 ? "smooth" : tps >= 15 ? "slow" : "very slow", lag ? 0f : health[2], GREEN, tps >= 0, lag),
				new StatsCard.Reading(String.valueOf(cps), "CPS", "best " + bestCps, health[3], ORANGE, false, false)};
		int w = CARD.update(mc.font, now, time);
		dev.skyglass.hud.HudLayout.begin(g, "stats", 4, 4, w, StatsCard.D);
		try {
			CARD.draw(g, mc.font, now, 4, 4, time);
		} finally {
			dev.skyglass.hud.HudLayout.end(g);
		}
	}

	private static final String[] NAMES = {"FPS", "Ping", "TPS", "CPS"};

	/** Classic, "FPS: 153  Ping: 41ms": the number green, yellow or red. */
	private static void plain(GuiGraphicsExtractor g, Font font, String[] values, int x, int y) {
		for (int i = 0; i < NAMES.length; i++) {
			String label = NAMES[i] + ": ";
			int c = i == 3 ? Theme.C_VALUE : SHOWN[i] >= 0.66f ? Theme.C_GREEN : SHOWN[i] >= 0.33f ? Theme.C_VALUE : Theme.C_RED;
			g.text(font, label, x, y + 3, Theme.C_LABEL, true);
			g.text(font, values[i], x + font.width(label), y + 3, c, true);
			x += font.width(label) + font.width(values[i]) + 8;
		}
	}
}
