package dev.skyglass.hud;

import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Letters;
import dev.skyglass.gui.Theme;
import dev.skyglass.ui.Dial;
import dev.skyglass.ui.Lux;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** A local stream intermission. Real elapsed time, independent of world ticks and server changes. */
public final class StreamBreak {
	private StreamBreak() {}

	public static final String KEY = "@streamBreak";
	static final int DURATION = 480_000;
	private static final int W = 360, H = 94, GOLD = 0xFFCA61;
	private static final Timer TIMER = new Timer();

	static final class Timer {
		private long start;
		private boolean active;

		void toggle(long now) {
			active = left(now) == 0;
			start = now;
		}

		int left(long now) {
			if (!active) return 0;
			long elapsed = now - start;
			if (elapsed >= DURATION) active = false;
			return active ? DURATION - (int) Math.max(0, elapsed) : 0;
		}
	}

	public static void toggle() {
		TIMER.toggle(System.nanoTime() / 1_000_000);
	}

	public static void render(GuiGraphicsExtractor g) {
		if (!TIMER.active) return;
		int left = TIMER.left(System.nanoTime() / 1_000_000);
		if (left > 0) draw(g, Minecraft.getInstance().font, left);
	}

	static String clock(int ms) {
		int seconds = (ms + 999) / 1000;
		return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
	}

	static String returnTime(int left) {
		int minutes = (left + 59_999) / 60_000;
		return minutes <= 1 ? "Ich bin gleich wieder da." : "Bin in " + minutes + " Minuten wieder da.";
	}

	private record Face(int body, float pixel, boolean glow) {}

	static void draw(GuiGraphicsExtractor g, Font font, int left) {
		float scale = Math.min(g.guiWidth() * 0.79f / W, g.guiHeight() * 0.30f / H);
		float y = g.guiHeight() * 0.245f - H * scale / 2;
		float t = (DURATION - left) / 1000f;
		boolean motion = !Fx.none();
		int before = Letters.begin();
		boolean hud = Theme.hud;
		Theme.hud = !Theme.classic();
		g.pose().pushMatrix();
		try {
			g.pose().translate((g.guiWidth() - W * scale) / 2, y).scale(scale, scale);
			Face face = new Face(Theme.body(0x211D19), Glass.hp(), motion);
			Glass.begin();
			try {
				Glass.kept(g, face, 0, 0, () -> frame(g, face));
				float pulse = motion ? (float) Math.sin(t * 3.2f) : 0;
				if (motion) Lux.halo(g, 65, 50, 5, 10, 2, 13 + pulse * 3, 0xFF691B, 0.74f + pulse * 0.16f);
				smoke(g, motion ? t : 0);
				Dial.ring(g, 312, 47, 31, 1.25f, left / (float) DURATION, 0xE49D35, 0xFFEDB6, 0);
			} finally {
				Glass.end(g);
			}
			label(g, font, "S K Y G L A S S", 100, 15, 151, 0.94f, 0xFFFFE2A1, false);
			label(g, font, "Raucherpause", 87, 30, 180, 2.45f, 0xFFFFD473, false);
			label(g, font, returnTime(left), 88, 63, 180, 1.28f, 0xFFFFF8E9, false);
			label(g, font, clock(left), 286, 40, 52, 1.8f, 0xFFFFEDBA, true);
		} finally {
			g.pose().popMatrix();
			Theme.hud = hud;
			Letters.end(before);
		}
	}

	private static void label(GuiGraphicsExtractor g, Font font, String text, float x, float y, float room, float size, int color, boolean center) {
		int width = Math.max(1, font.width(text));
		float scale = Math.min(size, room / width);
		x += center ? (room - width * scale) / 2 : 0;
		y += 4 * (size - scale);
		// Keep the shadow on the glyphs themselves, with clear world between them.
		if (!center) {
			float d = size > 2 ? 0.85f : 0.59f;
			for (int i = 0; i < 4; i++) {
				float dx = i == 0 ? -d : i == 1 ? d : 0;
				float dy = i == 2 ? -d : i == 3 ? d : 0;
				Glass.textScaled(g, font, text, x + dx, y + dy + 0.35f, scale, 0xAE291704);
			}
			Glass.textScaled(g, font, text, x, y + d * 2, scale, 0x70251908);
		}
		Glass.textScaled(g, font, text, x, y, scale, color);
	}

	private static void frame(GuiGraphicsExtractor g, Face face) {
		// Only the clock has a glass face.
		if (face.glow) Lux.halo(g, 280, 15, 64, 64, 32, 13, GOLD, 0.48f);
		Dial.disc(g, 312, 47, 32.5f, Glass.argb(176, face.body));
		Lux.spot(g, 280, 15, 64, 64, 32, 298, 20, 51, 47, GOLD, 0.19f);
		for (int x : new int[]{88, 92}) {
			Glass.round(g, x - 1, 15, 4, 9, 2, 0x8028190B);
			Glass.round(g, x, 15, 2, 7, 1, 0xFFFFD889);
		}
		// Paper, cork filter, gold seam and a glowing ember.
		Glass.round(g, 11, 50, 60, 12, 4, 0xB4372415);
		Glass.round(g, 12, 51, 56, 9, 3, 0xFFFFFBEB, 0xFFCEBA9E);
		Glass.round(g, 12, 51, 17, 9, 2, 0xFFFFD575, 0xFFBE6C28);
		for (int i = 0; i < 6; i++) Dial.disc(g, 15 + 2.1f * i, 54 + i % 2 * 3, 0.57f, 0xAB8E4D25);
		Glass.round(g, 30, 51, 2, 9, 0, 0xFFB7883B);
		Glass.round(g, 61, 51, 7, 9, 2, 0xFFAA9687, 0xFF655347);
		Glass.round(g, 65, 51, 4, 9, 2, 0xFFFFEE85, 0xFFFF4E14);
		Glass.line(g, 66, 54, 68, 56, 1, 0xFFFFF3AA);
	}

	/** The phase travels up each wisp. Both start at the ember and fan out as they fade. */
	private static void smoke(GuiGraphicsExtractor g, float time) {
		for (int strand = 0; strand < 2; strand++) {
			float x = 67, y = 50;
			for (int i = 1; i <= 30; i++) {
				float f = i / 30f;
				float wave = (float) Math.sin(f * 9.5f - time * 1.85f + strand * 0.95f);
				float nextX = 67 - f * (17 + 10 * strand) + wave * f * 11;
				float nextY = 50 - f * (46 - strand * 5);
				float fade = (1 - f) * (strand == 0 ? 1f : 0.62f);
				Glass.line(g, x, y, nextX, nextY, 3 + f * 5, Glass.argb(Math.round(31 * fade), 0xFFF0D0));
				Glass.line(g, x, y, nextX, nextY, 1.3f + f, Glass.argb(Math.round(212 * fade), 0xFFF9E5));
				x = nextX;
				y = nextY;
			}
		}
	}
}
