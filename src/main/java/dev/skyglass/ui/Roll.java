package dev.skyglass.ui;

import dev.skyglass.gui.Fx;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * A number that rolls: only the digits that changed move, up when it grew and down when it fell, like a counter. The others stand still and are
 * drawn as one text. With Effects off it simply changes.
 */
public final class Roll {
	static final long MS = 240, BUSY = 300;
	private static final float WAY = 4.5f;
	private String now = "", was = "";
	private boolean up;
	private long at, set;

	public void set(String s, long time) {
		if (s.equals(now)) return;
		up = number(s) >= number(now);
		was = now;
		now = s;
		boolean busy = time - set < BUSY; // it runs too fast to be read digit by digit: no rolling
		set = time;
		at = was.isEmpty() || busy ? 0 : time;
	}

	/** Whether some of it moves just now. */
	boolean rolling(long time) {
		return at != 0 && time - at < MS && time >= at && !Fx.none();
	}

	public String text() {
		return now;
	}

	/** Shows it at once, without a movement. */
	public void snap(String s) {
		was = now = s;
		at = 0;
	}

	static double number(String s) {
		double v = 0, unit = 0;
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if (c >= '0' && c <= '9') {
				if (unit == 0) v = v * 10 + c - '0';
				else {
					v += (c - '0') * unit;
					unit /= 10;
				}
			} else if (c == '.' && unit == 0) unit = 0.1;
		}
		return v;
	}

	/** Whether the character at {@code i} of the new text moves: counted from the end, so 99 and 100 meet at their last digits. */
	static boolean moves(String now, String was, int i) {
		int j = was.length() - (now.length() - i);
		return j < 0 || was.charAt(j) != now.charAt(i);
	}

	public void draw(GuiGraphicsExtractor g, Font font, float x, float y, int argb, boolean shadow, long time) {
		long age = time - at;
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		try {
			if (!rolling(time)) {
				g.text(font, now, 0, 0, argb, shadow);
				return;
			}
			float p = 1f - (float) Math.pow(1f - age / (float) MS, 3);
			for (int i = 0; i < now.length(); ) {
				int from = i;
				boolean moving = moves(now, was, i);
				do i++; while (!moving && i < now.length() && !moves(now, was, i));
				int cx = font.width(now.substring(0, from));
				if (!moving) {
					g.text(font, now.substring(from, i), cx, 0, argb, shadow);
					continue;
				}
				int j = was.length() - (now.length() - from);
				glyph(g, font, now.substring(from, i), cx, (up ? WAY : -WAY) * (1 - p), argb, p, shadow);
				if (j >= 0) glyph(g, font, was.substring(j, j + 1), cx, (up ? -WAY : WAY) * p, argb, (1 - p) * (1 - p), shadow);
			}
		} finally {
			g.pose().popMatrix();
		}
	}

	private static void glyph(GuiGraphicsExtractor g, Font font, String s, float x, float y, int argb, float alpha, boolean shadow) {
		int a = Math.round((argb >>> 24) * alpha);
		if (a < 10) return;
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.text(font, s, 0, 0, a << 24 | argb & 0xFFFFFF, shadow);
		g.pose().popMatrix();
	}
}
