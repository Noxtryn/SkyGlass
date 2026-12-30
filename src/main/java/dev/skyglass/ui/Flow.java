package dev.skyglass.ui;

import dev.skyglass.gui.Fx;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

/**
 * How things come in (SkyGlass 7, phase 3): one movement for all of them, the one a {@link Spring} makes. A window grows the last bit into
 * its place, a card of the HUD slides in from the edge it stands at. Every window and every card has it from one place each (mixin/ScreenMixin,
 * overlay/Overlay, hud/HudLayout), so nothing builds its own. With Effects off, in Classic and while the frames are short it is simply there.
 */
public final class Flow {
	private Flow() {
	}

	/** After this it stands still. */
	public static final long MS = 320;
	private static final float WINDOW = 0.965f, CARD = 0.95f, WAY = 10f;

	/** How far it has come, 0..1, {@code age} milliseconds after it began: quick at first, soft at the end, never past its place. */
	public static float in(long age) {
		if (age >= MS || age < 0) return 1f;
		float t = age * 0.022f;
		return 1f - (1f + t) * (float) Math.exp(-t);
	}

	private static java.lang.ref.WeakReference<Screen> screen = new java.lang.ref.WeakReference<>(null);
	private static long screenAt;

	/** A window of SkyGlass itself: not a menu of the game, and not the editors, where things must stand where they are. */
	public static boolean own(Screen s) {
		return s != null && s.getClass().getSuperclass() == Screen.class && s.getClass().getName().startsWith("dev.skyglass.")
				&& !(s instanceof dev.skyglass.hud.HudEditorScreen) && !(s instanceof dev.skyglass.hud.GifEditor);
	}

	/** Before a screen draws itself: true when it was scaled and {@link #end} has to follow. */
	public static boolean begin(GuiGraphicsExtractor g, Screen s) {
		if (screen.get() != s) {
			screen = new java.lang.ref.WeakReference<>(s);
			screenAt = own(s) ? System.currentTimeMillis() : 0;
		}
		return begin(g, System.currentTimeMillis() - screenAt);
	}

	/** The same for what is no screen of its own and opened {@code age} milliseconds ago. */
	public static boolean begin(GuiGraphicsExtractor g, long age) {
		if (age >= MS || !Fx.light()) return false;
		float s = WINDOW + (1f - WINDOW) * in(age), x = g.guiWidth() / 2f, y = g.guiHeight() / 2f;
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(s, s);
		g.pose().translate(-x, -y);
		return true;
	}

	public static void end(GuiGraphicsExtractor g, boolean begun) {
		if (begun) g.pose().popMatrix();
	}

	/** Moves a card that came {@code age} milliseconds ago ({@code x, y, w, h}: where it stands on a screen {@code sw} wide): in from the nearer side, or from above. */
	public static void card(GuiGraphicsExtractor g, long age, float x, float y, float w, float h, float sw) {
		if (age >= MS || !Fx.light()) return;
		float p = in(age), left = (1f - p) * WAY, s = CARD + (1f - CARD) * p, cx = x + w / 2, cy = y + h / 2;
		boolean middle = Math.abs(cx - sw / 2) < sw / 8;
		g.pose().translate(cx + (middle ? 0 : cx < sw / 2 ? -left : left), cy - (middle ? left : 0));
		g.pose().scale(s, s);
		g.pose().translate(-cx, -cy);
	}
}
