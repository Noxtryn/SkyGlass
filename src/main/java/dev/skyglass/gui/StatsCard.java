package dev.skyglass.gui;

import dev.skyglass.ui.Bands;
import dev.skyglass.ui.Dial;
import dev.skyglass.ui.Roll;
import dev.skyglass.ui.Spring;
import dev.skyglass.ui.Ui;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * FPS, ping, TPS and CPS as four small instruments, made like the pet's (27.12.2026): the round tile holds the last seconds as a tiny graph and
 * the ring how good the number is now; on the bar beside it the number itself, and below what one number alone does not tell.
 */
final class StatsCard {
	/** {@code value} with its {@code unit}, {@code note} below; {@code health} 0..1; {@code bad}: turns red when it is low; {@code trouble}: red at once. */
	record Reading(String value, String unit, String note, float health, int rgb, boolean bad, boolean trouble) {
	}

	static final int D = 26, BAR = 19, GAP = 4, PAST = 9;
	private static final int RED = 0xFF5F5F;
	private static final float SMALL = 0.7f;
	/** A new column of the graphs this often. */
	private static final long STEP = 500;

	/** What one instrument remembers from frame to frame. */
	private static final class Part {
		final Roll roll = new Roll();
		final Spring ring = new Spring(0f, 90f, 19f), width = new Spring(-1f), red = new Spring(0f, 60f, 15.5f);
		final float[] past = new float[PAST + 1];
	}

	private record Tile(float cx, float cy, int tint, float pixel) {}
	private record Ring(float cx, float cy, float level, int color, float pixel) {}

	/** Keep the dial face while its position is fixed. The graph and the moving shine still advance every frame. */
	private static void tile(GuiGraphicsExtractor g, float cx, float cy, boolean still) {
		if (still) Glass.kept(g, new Tile(cx, cy, Theme.tint(), Glass.hp()), 0, 0, () -> Dial.tile(g, cx, cy, D / 2f, 3.8f));
		else Dial.tile(g, cx, cy, D / 2f, 3.8f);
	}

	private static void ring(GuiGraphicsExtractor g, float cx, float cy, float level, int c, boolean still) {
		int from = Glass.lerp(0xFF000000 | c, 0xFF000000, 0.35f);
		if (still && !Fx.full()) Glass.kept(g, new Ring(cx, cy, level, c, Glass.hp()), 0, 0,
				() -> Dial.ring(g, cx, cy, D / 2f - 2f, 0.95f, level, from, c, 0f));
		else Dial.ring(g, cx, cy, D / 2f - 2f, 0.95f, level, from, c, 0f);
	}

	private final Part[] parts = {new Part(), new Part(), new Part(), new Part()};
	private long frameAt, stepAt;

	private static int text(Font f, Reading r) {
		return Math.max(f.width(r.value()) + 2 + Math.round(f.width(r.unit()) * SMALL), Math.round(f.width(r.note()) * SMALL));
	}

	/** Takes the numbers of this frame; how wide all of it is now. */
	int update(Font f, Reading[] now, long time) {
		float dt = frameAt == 0 ? 0f : Math.min(0.1f, (time - frameAt) / 1000f);
		frameAt = time;
		boolean step = time - stepAt >= STEP;
		if (step) stepAt = time - stepAt > STEP * 4 ? time : stepAt + STEP;
		float total = -GAP;
		for (int i = 0; i < now.length; i++) {
			Part p = parts[i];
			Reading r = now[i];
			p.roll.set(r.value(), time);
			p.ring.target(r.health());
			p.ring.update(dt);
			p.red.target(r.trouble() ? 1f : r.bad() ? Ui.clamp01((0.4f - r.health()) / 0.25f) : 0f);
			p.red.update(dt);
			int w = D + 3 + text(f, r) + 7;
			if (p.width.value() < 0) p.width.snap(w);
			p.width.target(w);
			p.width.update(dt);
			if (step) System.arraycopy(p.past, 1, p.past, 0, PAST);
			p.past[PAST] = r.health();
			total += p.width.value() + GAP;
		}
		return Math.round(total);
	}

	/** For a picture: everything stands where it belongs. */
	void settle(float[][] past) {
		for (int i = 0; i < parts.length; i++) {
			parts[i].ring.snap(parts[i].ring.target());
			parts[i].red.snap(parts[i].red.target());
			parts[i].width.snap(parts[i].width.target());
			System.arraycopy(past[i], 0, parts[i].past, 0, PAST + 1);
		}
	}

	void draw(GuiGraphicsExtractor g, Font f, Reading[] now, int x, int y, long time) {
		int n = now.length;
		float[] at = new float[n];
		int[] rgb = new int[n];
		float run = x, by = y + (D - BAR) / 2f, slide = Fx.none() ? 1f : Ui.clamp01((time - stepAt) / (float) STEP);
		boolean still = true;
		Glass.begin(); // all four as one element
		try {
			for (int i = 0; i < n; i++) {
				Part p = parts[i];
				float w = p.width.value(), cx = run + D / 2f, cy = y + D / 2f;
				int c = rgb[i] = Glass.lerp(0xFF000000 | now[i].rgb(), 0xFF000000 | RED, p.red.value()) & 0xFFFFFF;
				at[i] = run;
				int bx = Math.round(cx), bw = Math.round(run + w) - bx;
				GlassKit.pane(g, bx, Math.round(by), bw, BAR, 7, 1f, c);
				Bands.field(g, bx, Math.round(by), bw, BAR, 7, c, 1f);
				tile(g, cx, cy, still);
				graph(g, p.past, cx, cy, c, slide);
				ring(g, cx, cy, p.ring.value(), c, still && p.ring.settled() && p.red.settled());
				still &= p.width.settled();
				run += w + GAP;
			}
		} finally {
			Glass.end(g);
		}
		boolean shadow = Theme.textShadow();
		int ty = Math.round(by) + 2;
		for (int i = 0; i < n; i++) {
			Reading r = now[i];
			float tx = at[i] + D + 3;
			parts[i].roll.draw(g, f, tx, ty, 0xFF000000 | Bands.bandName(rgb[i]), shadow, time);
			small(g, f, r.unit(), tx + f.width(r.value()) + 2, ty + 2.2f, 0xFFD3DAE6, shadow);
			small(g, f, r.note(), tx, ty + 9.6f, r.trouble() ? 0xFFFF9A9A : 0xFF9AA4B5, shadow);
		}
	}

	private static void small(GuiGraphicsExtractor g, Font f, String s, float x, float y, int argb, boolean shadow) {
		if (s.isEmpty()) return;
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(SMALL, SMALL);
		g.text(f, s, 0, 0, argb, shadow);
		g.pose().popMatrix();
	}

	/** The last seconds inside the tile: a line with light under it that glides to the left, faded at its old end. */
	private static void graph(GuiGraphicsExtractor g, float[] past, float cx, float cy, int c, float slide) {
		float w = 13f, h = 8f, x0 = cx - w / 2, y1 = cy + h / 2, each = w / (PAST - 1);
		for (int i = 0; i < PAST; i++) {
			float ax = x0 + (i - slide) * each, bx = ax + each, a = past[i], b = past[i + 1];
			if (ax < x0) {
				a += (b - a) * (x0 - ax) / each;
				ax = x0;
			}
			if (bx > x0 + w) {
				b = a + (b - a) * (x0 + w - ax) / Math.max(0.01f, bx - ax);
				bx = x0 + w;
			}
			if (bx <= ax) continue;
			float ay = y1 - h * a, bey = y1 - h * b, fa = (ax - x0) / w, fb = (bx - x0) / w;
			int la = Glass.argb(Math.round(230 * fa), c), lb = Glass.argb(Math.round(230 * fb), c);
			Glass.quad(g, ax, ay, Glass.argb(Math.round(90 * fa), c), ax, y1 + 0.6f, Glass.argb(0, c), bx, y1 + 0.6f, Glass.argb(0, c), bx, bey, Glass.argb(Math.round(90 * fb), c));
			Glass.quad(g, ax, ay - 0.55f, la, ax, ay + 0.55f, la, bx, bey + 0.55f, lb, bx, bey - 0.55f, lb);
		}
	}
}
