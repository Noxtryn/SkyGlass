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
 * FPS | Ping | TPS | CPS in one line at the very top left: grey glass pills, FPS pink, ping blue, TPS green, CPS orange.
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

	private static long measuredPing() {
		synchronized (PINGS) {
			if (pingFilled == 0) return -1;
			long s = 0;
			for (int i = 0; i < pingFilled; i++) s += PINGS[i];
			return Math.round(s / (double) pingFilled);
		}
	}

	/** Once a second a ping request to the server (as the F3 network chart does). */
	private static void sendPing(Minecraft mc) {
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

	/** The meters under the numbers glide to their value instead of jumping. */
	private static final float[] SHOWN = {-1, -1, -1, -1};
	private static long lastFrame;

	public static void render(GuiGraphicsExtractor g) {
		GlassConfig cfg = GlassConfig.get();
		Minecraft mc = Minecraft.getInstance();
		if (!cfg.statsHud || mc.player == null) return;
		sendPing(mc); // keeps measuring while F3 is open too
		if (mc.getDebugOverlay().showDebugScreen()) return;
		Font font = mc.font;
		int fps = mc.getFps();

		long ping = measuredPing();
		if (ping < 0) { // until the first answer: the number from the tab list
			var conn = mc.getConnection();
			PlayerInfo pi = conn != null ? conn.getPlayerInfo(mc.player.getUUID()) : null;
			if (pi != null) ping = pi.getLatency();
		}

		double tps;
		boolean exact = true;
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
			}
		}
		int cps = cps();

		String[] labels = {"FPS", "PING", "TPS", "CPS"};
		String tpsText = tps < 0 ? "--" : (exact ? "" : "~") + String.format(Locale.ROOT, "%.1f", tps);
		String[] values = {String.valueOf(fps), ping < 0 ? "--" : ping + "ms", tpsText, String.valueOf(cps)};
		// how healthy / full each number is, 0..1 (more FPS, less ping, more TPS, more CPS = fuller meter)
		float[] health = {Math.min(1f, fps / 120f), ping < 0 ? 0f : 1f - Math.min(1f, ping / 300f), tps < 0 ? 0f : (float) Math.min(1.0, tps / 20.0),
				Math.min(1f, cps / 12f)};
		int[] colors = {PINK, BLUE, GREEN, ORANGE};

		long now = System.nanoTime();
		float dt = lastFrame == 0 ? 1f : Math.min(0.1f, (now - lastFrame) / 1_000_000_000f);
		lastFrame = now;
		for (int i = 0; i < SHOWN.length; i++) SHOWN[i] = SHOWN[i] < 0 ? health[i] : SHOWN[i] + (health[i] - SHOWN[i]) * Math.min(1f, dt * 5f);

		// rounded pills of dark grey glass side by side: the label in white ("PING:"), the number in its colour, and a thin meter in that
		// colour under it that glides to how healthy the number is
		final int padX = 6;
		final int gap = 3;
		final int h = 17;
		int x = 4;
		int y = 4;
		int r = Math.min(h / 2, Math.max(4, cfg.cornerRadius));
		int a = Math.round(255 * dev.skyglass.gui.Theme.dense(Math.min(0.94f, 0.55f + dev.skyglass.gui.Theme.opacity() * 0.45f)));
		int total = -gap;
		for (int i = 0; i < labels.length; i++) total += padX * 2 + font.width(labels[i] + ":") + 4 + font.width(values[i]) + gap;
		dev.skyglass.hud.HudLayout.begin(g, "stats", x, y, total, h);
		try {
			pills(g, font, labels, values, colors, x, y, h, r, a, padX, gap);
		} finally {
			dev.skyglass.hud.HudLayout.end(g);
		}
	}

	private static void pills(GuiGraphicsExtractor g, Font font, String[] labels, String[] values, int[] colors, int x, int y, int h, int r, int a, int padX, int gap) {
		if (Theme.classic()) { // "FPS: 153  Ping: 41ms": the number green, yellow or red
			for (int i = 0; i < labels.length; i++) {
				String label = (i == 1 ? "Ping" : labels[i]) + ": ";
				int c = i == 3 ? Theme.C_VALUE : SHOWN[i] >= 0.66f ? Theme.C_GREEN : SHOWN[i] >= 0.33f ? Theme.C_VALUE : Theme.C_RED;
				g.text(font, label, x, y + 3, Theme.C_LABEL, true);
				g.text(font, values[i], x + font.width(label), y + 3, c, true);
				x += font.width(label) + font.width(values[i]) + 8;
			}
			return;
		}
		for (int i = 0; i < labels.length; i++) {
			String label = labels[i] + ":";
			int lw = font.width(label);
			int vw = font.width(values[i]);
			int w = padX * 2 + lw + 4 + vw;
			int c = colors[i];
			Glass.begin();
			try {
				Glass.surface(g, x, y, w, h, Math.min(r, 6), 1f, 0); // 6.12.2026: the same glass as every card, the meter as cells
				dev.skyglass.ui.Bands.field(g, x, y, w, h, Math.min(r, 6), c, 1f); // 7.12.2026: in the number's colour
			} finally {
				Glass.end(g);
			}
			int ty = y + 3;
			g.text(font, label, x + padX, ty, 0xFFD3DAE6, false);
			g.text(font, values[i], x + padX + lw + 4, ty, 0xFFFFFFFF, false);
			Glass.meter(g, x + padX, y + h - 4, w - padX * 2, 1.5f, SHOWN[i], c, 1f);
			x += w + gap;
		}
	}
}
