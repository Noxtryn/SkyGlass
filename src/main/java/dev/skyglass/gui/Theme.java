package dev.skyglass.gui;

import dev.skyglass.config.GlassConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The look everything of SkyGlass is drawn in (Look > Theme). The drawing pieces ({@link Glass}, {@link GlassKit}) and every card that
 * works out its own glass ask here for the corner radius, the shadow, the sheen, how dense a surface is and its colour - and the
 * coloured cards (scoreboard, tab list, commissions) and their title pills are drawn here, so a theme can give them a shape of its own:
 * <ul>
 * <li><b>Glassy</b> - frosted, see-through, rounded, soft shadows and a sheen (the SkyGlass look).</li>
 * <li><b>Solid</b> - dark and opaque, rounded, a crisp edge, no sheen; a lighter shadow.</li>
 * <li><b>Classic</b> - Minecraft's own: square corners, the dark tooltip colour and its purple frame, no shadow.</li>
 * <li><b>Minimal</b> - only a light dark wash: small corners, no edges, no shadows, no sheen.</li>
 * <li><b>SkySupra</b> - royal and starry: night-blue surfaces, a gold double frame with diamonds in the corners and a four-pointed star
 * on top, an icy blue gleam; a card's colour is a small gem by its title instead of a tint.</li>
 * <li><b>Bare</b> - no background at all: text with its shadow, a thin line in the card's colour beside it.</li>
 * <li><b>Block</b> - hard rectangles: flat and dark, a thick stripe in the card's colour on the left, like a terminal.</li>
 * </ul>
 * Asked thousands of times a frame, so it only reads one field (and notices a changed setting by its text object). Every ornament is a
 * few rectangles or quads in the same batch as its card.
 */
public enum Theme {
	GLASSY("glassy", "Glassy"), SOLID("solid", "Solid"), CLASSIC("classic", "Classic"), MINIMAL("minimal", "Minimal"), SUPRA("supra", "SkySupra"),
	BARE("bare", "Bare"), BLOCK("block", "Block");

	public final String id;
	public final String label;

	Theme(String id, String label) {
		this.id = id;
		this.label = label;
	}

	// SkySupra's colours: night blue, gold, ice
	public static final int NAVY_TOP = 0x1B2756, NAVY_BOTTOM = 0x090E26, GOLD = 0xE6C66E, GOLD_DARK = 0x8C6B2E, ICE = 0xA9DCFF;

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

	/** The next (or previous) theme, for the settings row. */
	public Theme step(int dir) {
		Theme[] all = values();
		return all[Math.floorMod(ordinal() + dir, all.length)];
	}

	/** A corner radius as this theme rounds: Classic and Block square (Classic with the pixel corner cut off), Minimal half as round. */
	public static int r(int r) {
		return switch (cur()) {
			case CLASSIC -> Math.min(r, 1);
			case BLOCK -> 0;
			case MINIMAL -> r <= 1 ? r : Math.max(1, r / 2);
			default -> r;
		};
	}

	/** How dense the surfaces are (0..1, the "glass density" of the Glassy theme). */
	public static float opacity() {
		float o = GlassConfig.get().glassOpacity;
		return switch (cur()) {
			case SOLID, CLASSIC, BLOCK -> 0.96f;
			case SUPRA -> 0.88f;
			case MINIMAL -> Math.max(0.05f, o * 0.55f);
			case BARE -> 0f;
			default -> o;
		};
	}

	/** The colour of the surfaces: the chosen glass tint, Minecraft's dark tooltip colour for Classic, night blue for SkySupra. */
	public static int tint() {
		return switch (cur()) {
			case CLASSIC -> 0x100010;
			case SUPRA -> 0x111A40;
			case BLOCK -> Glass.lerp(0xFF000000 | GlassConfig.get().tint, 0xFF000000, 0.35f) & 0xFFFFFF;
			default -> GlassConfig.get().tint;
		};
	}

	/** How strong the soft shadows are (0: none, which also saves drawing them). */
	public static float shadow() {
		return switch (cur()) {
			case GLASSY -> 1f;
			case SUPRA -> 0.8f;
			case SOLID -> 0.55f;
			default -> 0f;
		};
	}

	/** Whether surfaces get the frosted sheen and the bright top edge. */
	public static boolean sheen() {
		return cur() == GLASSY;
	}

	/** Whether this theme draws its own shapes for surfaces and cards (SkySupra, Bare, Block). */
	public static boolean shaped() {
		Theme t = cur();
		return t == SUPRA || t == BARE || t == BLOCK;
	}

	// ------------------------------------------------------------------------------------------------ shapes --

	/** Minecraft's tooltip frame: one pixel inside the edge, from the top colour to the bottom one (into an open batch, else on its own). */
	public static void frame(GuiGraphicsExtractor g, int x, int y, int w, int h, int top, int bottom) {
		if (w < 4 || h < 4) return;
		Glass.begin();
		try {
			Glass.rect(g, x + 1, y + 1, x + w - 1, y + 2, top);
			Glass.rect(g, x + 1, y + h - 2, x + w - 1, y + h - 1, bottom);
			Glass.grad(g, x + 1, y + 2, x + 2, y + h - 2, top, bottom);
			Glass.grad(g, x + w - 2, y + 2, x + w - 1, y + h - 2, top, bottom);
		} finally {
			Glass.end(g);
		}
	}

	/** Minecraft's purple tooltip frame colours, or a frame in a colour (a rarity): bright at the top, darker below. */
	public static int frameTop(int rgb) {
		return rgb < 0 ? 0x505000FF : Glass.argb(0xC0, rgb);
	}

	public static int frameBottom(int rgb) {
		return rgb < 0 ? 0x5028007F : Glass.argb(0xC0, Glass.lerp(0xFF000000 | rgb, 0xFF000000, 0.45f) & 0xFFFFFF);
	}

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
	 * A neutral surface of a shaped theme (a HUD card, a panel, a capsule): SkySupra night blue with its ornate frame, Bare nothing (or a
	 * faint dark wash where text must stay readable, {@code needsBase}), Block a flat dark rectangle with an accent stripe on the left.
	 */
	public static void surface(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, float alpha, boolean big, boolean needsBase) {
		GlassConfig cfg = GlassConfig.get();
		Glass.begin();
		try {
			switch (cur()) {
				case SUPRA -> {
					Glass.shadow(g, x, y, w, h, r, big ? 5 : 3, Math.round((big ? 50 : 36) * alpha));
					supraBody(g, x, y, w, h, r, alpha);
					ornateFrame(g, x, y, w, h, r, alpha, big);
				}
				case BARE -> {
					if (needsBase) Glass.round(g, x, y, w, h, r, Glass.mulAlpha(Glass.argb(0xB4, Glass.lerp(0xFF000000 | cfg.tint, 0xFF000000, 0.6f) & 0xFFFFFF), alpha));
					Glass.rect(g, x, y + 2, x + 1, y + h - 2, Glass.mulAlpha(Glass.argb(0xA0, cfg.accent), alpha)); // the one line
				}
				default -> { // Block
					Glass.rect(g, x, y, x + w, y + h, Glass.mulAlpha(Glass.argb(0xE6, tint()), alpha));
					Glass.rect(g, x, y, x + 3, y + h, Glass.mulAlpha(Glass.argb(0xFF, cfg.accent), alpha));
					Glass.rect(g, x + 3, y + h - 1, x + w, y + h, Glass.mulAlpha(0x40000000, alpha));
				}
			}
		} finally {
			Glass.end(g);
		}
	}

	/**
	 * A card in a colour (a scoreboard module, a tab list column, the commissions): the glassy themes tint the whole card with it; SkySupra
	 * keeps its night blue and gold and shows the colour as a gem in the corner; Bare draws only a line in the colour; Block a flat dark
	 * rectangle with a stripe in the colour. {@code glassAlpha} is the body's alpha for the glassy themes (0..255).
	 */
	public static void colorCard(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int rgb, float open, int glassAlpha) {
		Glass.begin();
		try {
			switch (cur()) {
				case SUPRA -> {
					Glass.shadow(g, x, y, w, h, r, 3, Math.round(36 * open));
					supraBody(g, x, y, w, h, r, open);
					ornateFrame(g, x, y, w, h, r, open, false);
					diamond(g, x + w - 7.5f, y + 7.5f, 3.2f, Glass.mulAlpha(Glass.argb(0xFF, Glass.lighten(rgb, 0.15f)), open)); // the card's gem
					diamond(g, x + w - 7.5f, y + 6.5f, 1.4f, Glass.mulAlpha(0xA0FFFFFF, open));
				}
				case BARE -> Glass.rect(g, x, y + 2, x + 2, y + h - 2, Glass.mulAlpha(Glass.argb(0xD0, rgb), open));
				case BLOCK -> {
					Glass.rect(g, x, y, x + w, y + h, Glass.mulAlpha(Glass.argb(0xE2, Glass.lerp(0xFF000000 | tint(), 0xFF000000 | rgb, 0.10f) & 0xFFFFFF), open));
					Glass.rect(g, x, y, x + 3, y + h, Glass.mulAlpha(Glass.argb(0xFF, rgb), open));
					Glass.rect(g, x + 3, y + h - 1, x + w, y + h, Glass.mulAlpha(0x50000000, open));
				}
				default -> { // the glassy themes: tinted glass in the colour, its edge in the colour
					Glass.shadow(g, x, y, w, h, r, 3, Math.round(36 * open));
					int top = Glass.lerp(0xFF000000 | tint(), 0xFF000000 | rgb, 0.34f) & 0xFFFFFF;
					int bottom = Glass.lerp(0xFF000000 | tint(), 0xFF000000 | rgb, 0.17f) & 0xFFFFFF;
					Glass.round(g, x, y, w, h, r, Glass.argb(glassAlpha, top), Glass.argb(glassAlpha, bottom));
					if (sheen()) Glass.round(g, x + 1, y + 1, w - 2, Math.min(h / 3, 24), Math.max(1, r - 1), Glass.mulAlpha(Glass.argb(0x38, Glass.lighten(rgb, 0.25f)), open), Glass.mulAlpha(Glass.argb(0x06, rgb), open));
					if (cur() == CLASSIC) frame(g, x, y, w, h, frameTop(rgb), frameBottom(rgb));
					else if (cur() != MINIMAL) {
						Glass.outline(g, x, y, w, h, r, Glass.mulAlpha(Glass.argb(0xD8, rgb), open));
						Glass.outline(g, x + 1, y + 1, w - 2, h - 2, Math.max(1, r - 1), Glass.mulAlpha(Glass.argb(0x2A, rgb), open));
					}
					if (sheen() && w > r * 2 + 4) Glass.rect(g, x + r, y + 1, x + w - r, y + 2, Glass.mulAlpha(Glass.argb(0x80, Glass.lighten(rgb, 0.4f)), open));
				}
			}
		} finally {
			Glass.end(g);
		}
	}

	/** The small pill behind a card's title: tinted glass, SkySupra a gold-framed badge with a diamond, Bare an underline, Block a solid tab. */
	public static void titlePill(GuiGraphicsExtractor g, int x, int y, int w, int h, int rgb, float open) {
		Glass.begin();
		try {
			switch (cur()) {
				case SUPRA -> {
					Glass.round(g, x, y, w, h, 5, Glass.mulAlpha(Glass.argb(0xC0, NAVY_BOTTOM), open), Glass.mulAlpha(Glass.argb(0xC0, NAVY_TOP), open));
					Glass.outline(g, x, y, w, h, 5, Glass.mulAlpha(Glass.argb(0xC8, GOLD), open));
					diamond(g, x, y + h / 2f, 2f, Glass.mulAlpha(Glass.argb(0xFF, GOLD), open));
					diamond(g, x + w, y + h / 2f, 2f, Glass.mulAlpha(Glass.argb(0xFF, GOLD), open));
				}
				case BARE -> Glass.rect(g, x + 2, y + h, x + w - 2, y + h + 1, Glass.mulAlpha(Glass.argb(0xC0, rgb), open));
				case BLOCK -> Glass.rect(g, x, y, x + w, y + h, Glass.mulAlpha(Glass.argb(0x70, rgb), open));
				default -> {
					Glass.round(g, x, y, w, h, 5, Glass.mulAlpha(Glass.argb(0x44, rgb), open), Glass.mulAlpha(Glass.argb(0x22, rgb), open));
					Glass.outline(g, x, y, w, h, 5, Glass.mulAlpha(Glass.argb(0x90, rgb), open));
				}
			}
		} finally {
			Glass.end(g);
		}
	}

	/** Whether text on a card needs its shadow to read: with Bare there is nothing behind it. */
	public static boolean textShadow() {
		return cur() == BARE;
	}

	/** The colour of a card's title text: SkySupra gold, everything else the card's colour, lightened. */
	public static int titleColor(int rgb) {
		return cur() == SUPRA ? GOLD : Glass.lighten(rgb, 0.45f);
	}
}
