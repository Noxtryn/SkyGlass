package dev.skyglass.gui;

import dev.skyglass.config.GlassConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The look everything of SkyGlass is drawn in (Appearance > Theme). The drawing pieces ({@link Glass}, {@link GlassKit}) and every card
 * that works out its own glass ask here for the corner radius, the shadow, the sheen, how dense a surface is and its colour - and the
 * coloured cards (scoreboard, tab list, commissions) and their title pills are drawn here, so a theme can give them a shape of its own:
 * <ul>
 * <li><b>Glassy</b> - frosted, see-through, rounded, soft shadows and a sheen (the SkyGlass look).</li>
 * <li><b>SkySupra</b> - royal and starry: night-blue surfaces, a gold double frame with diamonds in the corners and a four-pointed star
 * on top, an icy blue gleam; a card's colour is a small gem by its title instead of a tint.</li>
 * <li><b>Cupertino</b> - calm like a system app in dark mode: neutral dark material, a hairline edge, softer and rounder corners, a
 * wide quiet shadow; a card's colour is only in its title and symbol, never on the whole card.</li>
 * </ul>
 * Asked thousands of times a frame, so it only reads one field (and notices a changed setting by its text object). Every ornament is a
 * few rectangles or quads in the same batch as its card. Themes that are gone (Solid, Classic, Minimal, Bare, Block) load as Glassy.
 */
public enum Theme {
	GLASSY("glassy", "Glassy"), SUPRA("supra", "SkySupra"), CUPERTINO("cupertino", "Cupertino");

	public final String id;
	public final String label;

	Theme(String id, String label) {
		this.id = id;
		this.label = label;
	}

	// SkySupra's colours: night blue, gold, ice
	public static final int NAVY_TOP = 0x1B2756, NAVY_BOTTOM = 0x090E26, GOLD = 0xE6C66E, GOLD_DARK = 0x8C6B2E, ICE = 0xA9DCFF;
	// Cupertino's materials: the dark system background and the raised one above it, and the hairline around them
	public static final int MATERIAL = 0x1C1C1E, MATERIAL_RAISED = 0x2C2C2E, HAIRLINE = 0x24FFFFFF;

	private static Theme cur = GLASSY;
	private static String seen;

	/** The theme in use. */
	public static Theme cur() {
		String id = GlassConfig.get().theme;
		if (id != seen) { // a new setting (the text object changes with it): look it up once
			seen = id;
			cur = byId(id);
		}
		return cur;
	}

	public static Theme byId(String id) {
		for (Theme t : values()) if (t.id.equals(id)) return t;
		return GLASSY;
	}

	/** A corner radius as this theme rounds it: Cupertino a little rounder, the others as asked. */
	public static int r(int r) {
		return cur() == CUPERTINO && r > 2 ? r + 2 : r;
	}

	/** How dense the surfaces are (0..1, the "glass density" of the Glassy theme). */
	public static float opacity() {
		return switch (cur()) {
			case SUPRA -> 0.88f;
			case CUPERTINO -> 0.92f;
			default -> GlassConfig.get().glassOpacity;
		};
	}

	/** The colour of the surfaces: the chosen glass tint, night blue for SkySupra, the dark material for Cupertino. */
	public static int tint() {
		return switch (cur()) {
			case SUPRA -> 0x111A40;
			case CUPERTINO -> MATERIAL;
			default -> GlassConfig.get().tint;
		};
	}

	/** How strong the soft shadows are (0: none, which also saves drawing them). */
	public static float shadow() {
		return switch (cur()) {
			case SUPRA -> 0.8f;
			case CUPERTINO -> 0.7f;
			default -> 1f;
		};
	}

	/** Whether surfaces get the frosted sheen and the bright top edge. */
	public static boolean sheen() {
		return cur() == GLASSY;
	}

	/** Whether this theme draws its own shapes for surfaces and cards (SkySupra, Cupertino). */
	public static boolean shaped() {
		return cur() != GLASSY;
	}

	// ------------------------------------------------------------------------------------------------ shapes --

	/** A small diamond (a square on its point) around (cx, cy). */
	public static void diamond(GuiGraphicsExtractor g, float cx, float cy, float s, int argb) {
		// corners counter-clockwise on screen: the other way round they are not drawn
		Glass.quad(g, cx, cy - s, argb, cx - s, cy, argb, cx, cy + s, argb, cx + s, cy, argb);
	}

	/** A four-pointed star (SkySupra's sparkle): a tall and a wide thin diamond. */
	public static void star(GuiGraphicsExtractor g, float cx, float cy, float s, int argb) {
		float t = Math.max(0.8f, s * 0.28f);
		Glass.quad(g, cx, cy - s, argb, cx - t, cy, argb, cx, cy + s, argb, cx + t, cy, argb);
		Glass.quad(g, cx, cy - t, argb, cx - s * 0.8f, cy, argb, cx, cy + t, argb, cx + s * 0.8f, cy, argb);
	}

	/** SkySupra's ornate frame: a gold edge, a darker gold line inside it, gold diamonds on the corners, a star on top when there is room. */
	public static void ornateFrame(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, float alpha, boolean starOnTop) {
		Glass.begin();
		try {
			int gold = Glass.mulAlpha(Glass.argb(0xE8, GOLD), alpha), dark = Glass.mulAlpha(Glass.argb(0xB0, GOLD_DARK), alpha);
			Glass.outline(g, x, y, w, h, r, gold);
			if (w > 8 && h > 8) Glass.outline(g, x + 2, y + 2, w - 4, h - 4, Math.max(1, r - 2), dark);
			if (w >= 24 && h >= 14) {
				float s = 2.2f;
				diamond(g, x + 1.5f, y + 1.5f, s, gold);
				diamond(g, x + w - 1.5f, y + 1.5f, s, gold);
				diamond(g, x + 1.5f, y + h - 1.5f, s, gold);
				diamond(g, x + w - 1.5f, y + h - 1.5f, s, gold);
			}
			if (starOnTop && w >= 60) {
				int cx = x + w / 2;
				Glass.rect(g, cx - 14, y, cx - 5, y + 1, Glass.mulAlpha(Glass.argb(0x40, NAVY_BOTTOM), alpha)); // a gap in the edge for the star
				Glass.rect(g, cx + 5, y, cx + 14, y + 1, Glass.mulAlpha(Glass.argb(0x40, NAVY_BOTTOM), alpha));
				star(g, cx, y + 0.5f, 4.5f, Glass.mulAlpha(Glass.argb(0xFF, GOLD), alpha));
				diamond(g, cx - 8, y + 0.5f, 1.4f, gold);
				diamond(g, cx + 8, y + 0.5f, 1.4f, gold);
			}
		} finally {
			Glass.end(g);
		}
	}

	/** SkySupra's surface: night blue from top to bottom, an icy gleam along the top. */
	public static void supraBody(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, float alpha) {
		Glass.begin();
		try {
			int a = Math.round(0xEC * alpha);
			Glass.round(g, x, y, w, h, r, Glass.argb(a, NAVY_TOP), Glass.argb(a, NAVY_BOTTOM));
			Glass.round(g, x + 1, y + 1, w - 2, Math.max(3, Math.min(h / 4, 14)), Math.max(1, r - 1), Glass.mulAlpha(Glass.argb(0x2C, ICE), alpha), Glass.mulAlpha(Glass.argb(0x00, ICE), alpha));
		} finally {
			Glass.end(g);
		}
	}

	/**
	 * A neutral surface of a theme with its own shapes (a HUD card, a panel, a capsule): SkySupra night blue with its ornate frame (the
	 * star on top of big ones), Cupertino the dark material with a hairline (a window a step raised).
	 */
	public static void surface(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, float alpha, boolean big) {
		Glass.begin();
		try {
			if (cur() == CUPERTINO) {
				material(g, x, y, w, h, r, alpha, big);
				return;
			}
			Glass.shadow(g, x, y, w, h, r, big ? 5 : 3, Math.round((big ? 50 : 36) * alpha));
			supraBody(g, x, y, w, h, r, alpha);
			ornateFrame(g, x, y, w, h, r, alpha, big);
		} finally {
			Glass.end(g);
		}
	}

	/** Cupertino's material: a wide quiet shadow, the dark fill a shade lighter at the top, a hairline all round. */
	private static void material(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, float alpha, boolean big) {
		Glass.shadow(g, x, y, w, h, r, big ? 8 : 4, Math.round((big ? 70 : 44) * alpha));
		int base = big ? MATERIAL_RAISED : MATERIAL;
		int a = Math.round(0xEE * alpha);
		Glass.round(g, x, y, w, h, r, Glass.argb(a, Glass.lighten(base, 0.03f)), Glass.argb(a, base));
		Glass.outline(g, x, y, w, h, r, Glass.mulAlpha(HAIRLINE, alpha));
	}

	/**
	 * A card in a colour (a scoreboard module, a tab list column, the commissions): Glassy tints the whole card with it; SkySupra keeps
	 * its night blue and gold and shows the colour as a gem in the corner; Cupertino stays neutral (the colour is in the title only).
	 * {@code glassAlpha} is the body's alpha for Glassy (0..255).
	 */
	public static void colorCard(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int rgb, float open, int glassAlpha) {
		Glass.begin();
		try {
			if (cur() == CUPERTINO) {
				material(g, x, y, w, h, r, open, false);
				return;
			}
			if (cur() == SUPRA) {
				Glass.shadow(g, x, y, w, h, r, 3, Math.round(36 * open));
				supraBody(g, x, y, w, h, r, open);
				ornateFrame(g, x, y, w, h, r, open, false);
				diamond(g, x + w - 7.5f, y + 7.5f, 3.2f, Glass.mulAlpha(Glass.argb(0xFF, Glass.lighten(rgb, 0.15f)), open)); // the card's gem
				diamond(g, x + w - 7.5f, y + 6.5f, 1.4f, Glass.mulAlpha(0xA0FFFFFF, open));
				return;
			}
			// Glassy: tinted glass in the colour, its edge in the colour
			Glass.shadow(g, x, y, w, h, r, 3, Math.round(36 * open));
			int top = Glass.lerp(0xFF000000 | tint(), 0xFF000000 | rgb, 0.34f) & 0xFFFFFF;
			int bottom = Glass.lerp(0xFF000000 | tint(), 0xFF000000 | rgb, 0.17f) & 0xFFFFFF;
			Glass.round(g, x, y, w, h, r, Glass.argb(glassAlpha, top), Glass.argb(glassAlpha, bottom));
			Glass.round(g, x + 1, y + 1, w - 2, Math.min(h / 3, 24), Math.max(1, r - 1), Glass.mulAlpha(Glass.argb(0x38, Glass.lighten(rgb, 0.25f)), open), Glass.mulAlpha(Glass.argb(0x06, rgb), open));
			Glass.outline(g, x, y, w, h, r, Glass.mulAlpha(Glass.argb(0xD8, rgb), open));
			Glass.outline(g, x + 1, y + 1, w - 2, h - 2, Math.max(1, r - 1), Glass.mulAlpha(Glass.argb(0x2A, rgb), open));
			if (w > r * 2 + 4) Glass.rect(g, x + r, y + 1, x + w - r, y + 2, Glass.mulAlpha(Glass.argb(0x80, Glass.lighten(rgb, 0.4f)), open));
		} finally {
			Glass.end(g);
		}
	}

	/** The small pill behind a card's title: tinted glass, SkySupra a gold-framed badge with a diamond on each end, Cupertino none. */
	public static void titlePill(GuiGraphicsExtractor g, int x, int y, int w, int h, int rgb, float open) {
		if (cur() == CUPERTINO) return; // the coloured title is enough
		Glass.begin();
		try {
			if (cur() == SUPRA) {
				Glass.round(g, x, y, w, h, 5, Glass.mulAlpha(Glass.argb(0xC0, NAVY_BOTTOM), open), Glass.mulAlpha(Glass.argb(0xC0, NAVY_TOP), open));
				Glass.outline(g, x, y, w, h, 5, Glass.mulAlpha(Glass.argb(0xC8, GOLD), open));
				diamond(g, x, y + h / 2f, 2f, Glass.mulAlpha(Glass.argb(0xFF, GOLD), open));
				diamond(g, x + w, y + h / 2f, 2f, Glass.mulAlpha(Glass.argb(0xFF, GOLD), open));
				return;
			}
			Glass.round(g, x, y, w, h, 5, Glass.mulAlpha(Glass.argb(0x44, rgb), open), Glass.mulAlpha(Glass.argb(0x22, rgb), open));
			Glass.outline(g, x, y, w, h, 5, Glass.mulAlpha(Glass.argb(0x90, rgb), open));
		} finally {
			Glass.end(g);
		}
	}

	/** The colour of a card's title text: SkySupra gold, Cupertino the card's colour as it is, Glassy the card's colour lightened. */
	public static int titleColor(int rgb) {
		return switch (cur()) {
			case SUPRA -> GOLD;
			case CUPERTINO -> Glass.lighten(rgb, 0.15f);
			default -> Glass.lighten(rgb, 0.45f);
		};
	}
}
