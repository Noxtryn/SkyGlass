package dev.skyglass.gui;

import dev.skyglass.config.GlassConfig;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;

/**
 * FPS | Ping | TPS in one line: a neutral grey glass capsule with a clear rim at the very top left, FPS pink, ping blue, TPS green, the
 * separators grey. TPS is measured like SkyHanni does: the server's world-time packet comes once per 20 ticks, so its spacing is the
 * server's tick speed (a real number only on a server that sends it regularly; "--" until two of them arrived).
 */
public final class StatsHud {
	private StatsHud() {
	}

	private static final int PINK = 0xFF7AD9;
	private static final int BLUE = 0x6CB8FF;
	private static final int GREEN = 0x6CFF8A;

	// ---------------------------------------------------------------------------------------------- tps ---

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
	}

	/** Average of the last few intervals, 0 .. 20, or -1 when there is not enough yet. */
	public static double tps() {
		if (filled < 2) return -1;
		double s = 0;
		for (int i = 0; i < filled; i++) s += SAMPLES[i];
		return s / filled;
	}

	// ---------------------------------------------------------------------------------------------- draw ---

	/** The meters under the numbers glide to their value instead of jumping. */
	private static final float[] SHOWN = {-1, -1, -1};
	private static long lastFrame;

	public static void render(GuiGraphicsExtractor g) {
		GlassConfig cfg = GlassConfig.get();
		Minecraft mc = Minecraft.getInstance();
		if (!cfg.statsHud || mc.player == null || mc.getDebugOverlay().showDebugScreen()) return;
		Font font = mc.font;
		int fps = mc.getFps();
		int ping = -1;
		var conn = mc.getConnection();
		if (conn != null) {
			PlayerInfo pi = conn.getPlayerInfo(mc.player.getUUID());
			if (pi != null) ping = pi.getLatency();
		}
		double tps = tps();
		String[] labels = {"FPS", "PING", "TPS"};
		String[] values = {String.valueOf(fps), ping < 0 ? "--" : ping + "ms", tps < 0 ? "--" : String.format(Locale.ROOT, "%.1f", tps)};
		// how healthy each number is, 0..1 (more FPS, less ping, more TPS = fuller meter)
		float[] health = {Math.min(1f, fps / 120f), ping < 0 ? 0f : 1f - Math.min(1f, ping / 300f), tps < 0 ? 0f : (float) Math.min(1.0, tps / 20.0)};
		int[] colors = {PINK, BLUE, GREEN};

		long now = System.nanoTime();
		float dt = lastFrame == 0 ? 1f : Math.min(0.1f, (now - lastFrame) / 1_000_000_000f);
		lastFrame = now;
		for (int i = 0; i < 3; i++) SHOWN[i] = SHOWN[i] < 0 ? health[i] : SHOWN[i] + (health[i] - SHOWN[i]) * Math.min(1f, dt * 5f);

		// three rounded pills of dark grey glass side by side: the label in white ("PING:"), the number in its colour (FPS pink, ping blue,
		// TPS green), and a thin meter in that colour under it that glides to how healthy the number is
		final int padX = 6;
		final int gap = 3;
		final int h = 17;
		int x = 4;
		int y = 4;
		int r = Math.min(h / 2, Math.max(4, cfg.cornerRadius));
		int a = Math.round(255 * Math.min(0.94f, 0.55f + dev.skyglass.gui.Theme.opacity() * 0.45f));
		int total = -gap;
		for (int i = 0; i < 3; i++) total += padX * 2 + font.width(labels[i] + ":") + 4 + font.width(values[i]) + gap;
		dev.skyglass.hud.HudLayout.begin(g, "stats", x, y, total, h);
		try {
			pills(g, font, labels, values, colors, x, y, h, r, a, padX, gap);
		} finally {
			dev.skyglass.hud.HudLayout.end(g);
		}
	}

	private static void pills(GuiGraphicsExtractor g, Font font, String[] labels, String[] values, int[] colors, int x, int y, int h, int r, int a, int padX, int gap) {
		for (int i = 0; i < 3; i++) {
			String label = labels[i] + ":";
			int lw = font.width(label);
			int vw = font.width(values[i]);
			int w = padX * 2 + lw + 4 + vw;
			int c = colors[i];
			Glass.shadow(g, x, y, w, h, r, 3, 48);
			Glass.round(g, x, y, w, h, r, Glass.argb(a, 0x34373E), Glass.argb(a, 0x15171B));
			g.fillGradient(x + r, y + 1, x + w - r, y + h / 2, 0x2CFFFFFF, 0x04FFFFFF); // sheen
			Glass.outline(g, x, y, w, h, r, 0x8CFFFFFF);
			Glass.outline(g, x + 1, y + 1, w - 2, h - 2, Math.max(1, r - 1), 0x18FFFFFF);
			int ty = y + 3;
			g.text(font, label, x + padX, ty, 0xFFFFFFFF, true);
			g.text(font, values[i], x + padX + lw + 4, ty, Glass.argb(0xFF, Glass.lighten(c, 0.15f)), true);
			int mx = x + padX;
			int mw = w - padX * 2;
			int my = y + h - 4;
			g.fill(mx, my, mx + mw, my + 1, 0x30FFFFFF);
			int fw = Math.round(mw * Math.max(0f, Math.min(1f, SHOWN[i])));
			if (fw > 0) g.fill(mx, my, mx + Math.max(1, fw), my + 1, Glass.argb(0xE0, c));
			x += w + gap;
		}
	}
}
