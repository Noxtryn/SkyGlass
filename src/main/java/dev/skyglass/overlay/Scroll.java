package dev.skyglass.overlay;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Where the list of an overlay stands, and the bar at its right (26.12.2026: until then the bar was only painted). The wheel moves the list, and so does the
 * bar: its thumb can be pulled, and a click beside the thumb brings it there. It glides to where it is sent, under the hand it follows at once.
 */
public final class Scroll {
	/** How far one notch of the wheel goes. */
	private static final float NOTCH = 30f;
	/** The shortest thumb one can still take hold of. */
	private static final int THUMB = 16;
	/** The bar is three pixels wide; the mouse finds it from a little farther away, at its right more than at the side of the cards. */
	private static final int LEFT = 3, RIGHT = 14, OVER = 4;

	private float target, view, max;
	private int x, y, h, thumb;
	private boolean shown;
	/** Where on the thumb the mouse holds it, from its top; NaN: nobody does. */
	private double grip = Double.NaN;

	/** What there is to scroll in this frame: all of the content, and how much of it one sees. */
	public void room(int content, int seen, float dt) {
		max = Math.max(0, content - seen);
		if (max == 0) release();
		target = clamp(target);
		view += (target - view) * Math.min(1f, dt * (held() ? 40f : 16f));
		if (Math.abs(target - view) < 0.2f) view = target;
		view = clamp(view);
	}

	/** How far the content is pushed up. */
	public int at() {
		return Math.round(view);
	}

	public void wheel(double notches) {
		target = clamp(target - (float) notches * NOTCH);
	}

	/** Back to the beginning. */
	public void top() {
		target = 0;
	}

	private float clamp(float to) {
		return Math.max(0, Math.min(max, to));
	}

	// ------------------------------------------------------------------------------------------------ the bar

	/** The bar in this frame, beside a list {@code h} high; nothing when everything can be seen. */
	public void draw(GuiGraphicsExtractor g, int x, int y, int h, double mx, double my) {
		stand(x, y, h);
		if (shown) OverlayStyle.scrollbar(g, x, y, h, thumbY(), thumb, held() || over(mx, my));
	}

	/** Where the bar stands. */
	void stand(int x, int y, int h) {
		this.x = x;
		this.y = y;
		this.h = h;
		shown = max > 0 && h > THUMB;
		thumb = Math.max(THUMB, Math.round(h * h / (h + max)));
	}

	int thumbY() {
		return y + Math.round((h - thumb) * (max <= 0 ? 0 : view / max));
	}

	int thumbH() {
		return thumb;
	}

	private boolean over(double mx, double my) {
		return shown && mx >= x - LEFT && mx < x + RIGHT && my >= y - OVER && my < y + h + OVER;
	}

	boolean held() {
		return !Double.isNaN(grip);
	}

	/** A click: takes hold of the thumb, or brings it to the mouse first; false when it was not meant for the bar. */
	boolean press(double mx, double my) {
		if (!over(mx, my)) return false;
		int top = thumbY();
		if (my >= top && my < top + thumb) grip = my - top;
		else {
			grip = thumb / 2.0;
			pull(my);
		}
		return true;
	}

	/** The mouse moves with the button down. */
	void pull(double my) {
		if (!held() || h <= thumb) return;
		target = clamp((float) ((my - grip - y) / (h - thumb) * max));
	}

	void release() {
		grip = Double.NaN;
	}
}
