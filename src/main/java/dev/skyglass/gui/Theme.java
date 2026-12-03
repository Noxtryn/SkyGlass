package dev.skyglass.gui;

import dev.skyglass.config.GlassConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The look everything of SkyGlass is drawn in. Since 2.1 there is one: <b>Glassy</b> - frosted, see-through, rounded, soft shadows, a
 * sheen and fine edges at the screen's own resolution (SkySupra and Cupertino are gone, asked for; a config that names them loads as
 * Glassy). The drawing pieces ({@link Glass}, {@link GlassKit}) and every card that works out its own glass ask here for the density, the
 * tint and the shadow, and the coloured cards (scoreboard, tab list, commissions) and their title pills are drawn here.
 */
public enum Theme {
	GLASSY("glassy", "Glassy");

	public final String id;
	public final String label;

	Theme(String id, String label) {
		this.id = id;
		this.label = label;
	}

	/** The theme in use (there is one). */
	public static Theme cur() {
		return GLASSY;
	}

	public static Theme byId(String id) {
		return GLASSY;
	}

	/** A corner radius as the theme rounds it. */
	public static int r(int r) {
		return r;
	}

	/** How dense the surfaces are (0..1, the "glass density"). */
	public static float opacity() {
		return GlassConfig.get().glassOpacity;
	}

	/**
	 * (2.3) A surface's alpha as its own formula has it - but never thinner than the density itself, so that 100 % is solid everywhere
	 * (asked for: the glass can be made darker than before).
	 */
	public static float dense(float own) {
		return Math.max(own, opacity());
	}

	/** The colour of the surfaces: the chosen glass tint. */
	private static boolean darkTarget;
	private static float darkFrom;
	private static long darkAt;

	public static int tint() {
		GlassConfig cfg = GlassConfig.get();
		long now = System.nanoTime();
		if (!cfg.visualDarkAnimation || cfg.effects == 0) {
			darkTarget = cfg.visualDarkMode;
			darkFrom = darkTarget ? 1f : 0f;
			darkAt = 0L;
			return darkTarget ? Glass.lerp(cfg.tint, 0x141720, .78f) : cfg.tint;
		}
		if (darkTarget != cfg.visualDarkMode) {
			darkFrom = darkWeight(now);
			darkTarget = cfg.visualDarkMode;
			darkAt = now;
		}
		return Glass.lerp(cfg.tint, 0x141720, .78f * darkWeight(now));
	}

	private static float darkWeight(long now) {
		float target = darkTarget ? 1 : 0;
		if (darkAt == 0L) return target;
		float t = Math.clamp((now - darkAt) / 220_000_000f, 0f, 1f);
		if (t >= 1f) { darkAt = 0L; return target; }
		return darkFrom + (target - darkFrom) * t * t * (3 - 2 * t);
	}

	/** How strong the soft shadows are. */
	public static float shadow() {
		return 1f;
	}

	/** Whether surfaces get the frosted sheen and the bright top edge. */
	public static boolean sheen() {
		return true;
	}

	/** Whether the theme draws its own shapes (none since 2.1). */
	public static boolean shaped() {
		return false;
	}

	// ------------------------------------------------------------------------------------------------ shapes --

	/** A small diamond (a square on its point) around (cx, cy). */
	public static void diamond(GuiGraphicsExtractor g, float cx, float cy, float s, int argb) {
		Glass.quad(g, cx, cy - s, argb, cx - s, cy, argb, cx, cy + s, argb, cx + s, cy, argb);
	}

	/** A four-pointed sparkle: a tall and a wide thin diamond. */
	public static void star(GuiGraphicsExtractor g, float cx, float cy, float s, int argb) {
		float t = Math.max(0.8f, s * 0.28f);
		Glass.quad(g, cx, cy - s, argb, cx - t, cy, argb, cx, cy + s, argb, cx + t, cy, argb);
		Glass.quad(g, cx, cy - t, argb, cx - s * 0.8f, cy, argb, cx, cy + t, argb, cx + s * 0.8f, cy, argb);
	}

	/**
	 * A card in a colour (a scoreboard module, a tab list column, the commissions): tinted glass with a frosted sheen, a fine edge in the
	 * colour, a faint inner rim and the light catching its top edge. {@code glassAlpha} is the body's alpha (0..255).
	 */
	public static void colorCard(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int rgb, float open, int glassAlpha) {
		// 2.3: the website's glass for every card; the colour only as a faint wash at the top and in the title (glassAlpha: the density)
		Glass.begin();
		try {
			Glass.surface(g, x, y, w, h, r, open, 0);
			Glass.round(g, x, y, w, Math.min(h / 2, 22), r, Glass.mulAlpha(Glass.argb(0x22, rgb), open), Glass.mulAlpha(Glass.argb(0x00, rgb), open));
		} finally {
			Glass.end(g);
		}
	}

	/** The small pill behind a card's title: tinted glass with a fine edge. */
	public static void titlePill(GuiGraphicsExtractor g, int x, int y, int w, int h, int rgb, float open) {
		Glass.begin();
		try {
			Glass.round(g, x, y, w, h, h / 2, Glass.mulAlpha(Glass.argb(0x48, rgb), open), Glass.mulAlpha(Glass.argb(0x22, rgb), open));
			Glass.outline(g, x, y, w, h, h / 2, Glass.mulAlpha(Glass.argb(0x90, rgb), open));
		} finally {
			Glass.end(g);
		}
	}

	/** The colour of a card's title text: the card's colour, lightened. */
	public static int titleColor(int rgb) {
		return Glass.lighten(rgb, 0.45f);
	}
}
