package dev.skyglass.api;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Theme;
import dev.skyglass.ui.Ui;

/**
 * SkyGlass's look for the AI tools (SkyAttribute, SkyForge; 30.11.2026): they read it through {@code MethodHandles.publicLookup()} and
 * draw in the same colours, so a change in SkyGlass's settings (accent, tint, density, effects, corners) shows in their windows at
 * once. Public API: keep the signatures; add, never change. Without SkyGlass they use their own defaults.
 */
public final class Look {
	private Look() {
	}

	/** Changes whenever one of the values below changes (the tools rebuild their palette then). */
	public static int version() {
		int h = 17;
		h = 31 * h + accent();
		h = 31 * h + tint();
		h = 31 * h + Float.floatToIntBits(opacity());
		h = 31 * h + fx();
		h = 31 * h + radius();
		return h;
	}

	/** The accent colour, ARGB (opaque). */
	public static int accent() {
		return 0xFF000000 | Ui.accent();
	}

	/** The glass tint, ARGB (opaque; how dense the glass is comes from {@link #opacity()}). */
	public static int tint() {
		return 0xFF000000 | (Theme.tint() & 0xFFFFFF);
	}

	/** How dense the glass is, 0..1. */
	public static float opacity() {
		return Math.max(0f, Math.min(1f, Theme.opacity()));
	}

	/** Effects: 0 off, 1 minimal (the default), 2 full. */
	public static int fx() {
		return Math.max(0, dev.skyglass.pace.Brake.cap(GlassConfig.get().effects));
	}

	/** The corner radius of a window in GUI pixels. */
	public static int radius() {
		return Ui.R_WINDOW;
	}
}
