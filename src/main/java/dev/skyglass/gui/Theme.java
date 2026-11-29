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

	/** The colour of the surfaces: the chosen glass tint. */
	public static int tint() {
		return GlassConfig.get().tint;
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
		Glass.begin();
		try {
			Glass.shadow(g, x, y, w, h, r, 4, Math.round(42 * open));
			int top = Glass.lerp(0xFF000000 | tint(), 0xFF000000 | rgb, 0.30f) & 0xFFFFFF;
			int bottom = Glass.lerp(0xFF000000 | tint(), 0xFF000000 | rgb, 0.12f) & 0xFFFFFF;
			Glass.round(g, x, y, w, h, r, Glass.argb(glassAlpha, Glass.lighten(top, 0.06f)), Glass.argb(glassAlpha, bottom));
			Glass.round(g, x, y, w, Math.min(h / 2, 26), r, Glass.mulAlpha(Glass.argb(0x30, Glass.lighten(rgb, 0.35f)), open), Glass.mulAlpha(Glass.argb(0x00, rgb), open));
			Glass.outline(g, x, y, w, h, r, Glass.mulAlpha(Glass.argb(0xC8, Glass.lighten(rgb, 0.15f)), open));
			Glass.outline(g, x + 1, y + 1, w - 2, h - 2, Math.max(1, r - 1), Glass.mulAlpha(0x14FFFFFF, open));
			Glass.sheenLine(g, x, y, w, r, Glass.mulAlpha(Glass.argb(0xB0, Glass.lighten(rgb, 0.6f)), open));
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
