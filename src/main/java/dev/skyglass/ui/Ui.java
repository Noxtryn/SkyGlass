package dev.skyglass.ui;

import dev.skyglass.config.GlassConfig;
import net.minecraft.client.Minecraft;

/**
 * The design system's measures and colours (docs/REDESIGN.md, part 2). Everything new is laid out on a 4 pixel grid and takes its
 * colours from here, so all of SkyGlass looks like one thing.
 */
public final class Ui {
	private Ui() {
	}

	// spacing (GUI pixels)
	public static final int S1 = 4, S2 = 8, S3 = 12, S4 = 16, S5 = 24;
	// corner radii (6.12.2026: tighter - an instrument, not a pillow)
	public static final int R_WINDOW = 14, R_GROUP = 10, R_CONTROL = 6, R_HOVER = 7;
	/** A list row; a row with a second line is {@link #ROW_H2}. */
	public static final int ROW_H = 22, ROW_H2 = 32;

	// text
	public static final int LABEL = 0xFFFFFFFF, SECONDARY = 0xFF979DAB, TERTIARY = 0xFF64646C;
	/** Secondary labels drawn directly on a window, outside the Texts queue. */
	public static final int WINDOW_NOTE = 0xFFD5DBE5;
	/** The name in front of a value on a card: quieter than the value (6.12.2026; a list's own names stay white). */
	public static final int FIELD = 0xFFB3BBCA;
	// surfaces on the window
	public static final int SEPARATOR = 0x17FFFFFF, GROUP = 0x12FFFFFF, HOVER = 0x0EFFFFFF, CONTROL = 0x2A8E8E96, CONTROL_HOT = 0x3C8E8E96;

	// system colours (symbols, status)
	public static final int BLUE = 0x0A84FF, GREEN = 0x30D158, ORANGE = 0xFF9F0A, RED = 0xFF453A, YELLOW = 0xFFD60A, PINK = 0xFF375F,
			PURPLE = 0xBF5AF2, INDIGO = 0x5E5CE6, TEAL = 0x40C8E0, CYAN = 0x64D2FF, MINT = 0x63E6E2, BROWN = 0xAC8E68, GRAY = 0x8E8E93;

	/** The user's accent colour (switches that are on, the selection, sliders, links). */
	public static int accent() {
		return GlassConfig.get().accent & 0xFFFFFF;
	}

	/** One physical pixel in GUI pixels: hairlines are exactly one screen pixel thick. */
	public static float hair() {
		double s = Minecraft.getInstance().getWindow().getGuiScale();
		return s <= 0 ? 1f : (float) (1.0 / s);
	}

	public static int argb(int alpha, int rgb) {
		return (Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0xFFFFFF);
	}

	/** The colour with its alpha multiplied by {@code f}. */
	public static int fade(int argb, float f) {
		int a = Math.round((argb >>> 24) * Math.max(0f, Math.min(1f, f)));
		return (a << 24) | (argb & 0xFFFFFF);
	}

	public static float clamp01(float v) {
		return v < 0 ? 0 : v > 1 ? 1 : v;
	}
}
