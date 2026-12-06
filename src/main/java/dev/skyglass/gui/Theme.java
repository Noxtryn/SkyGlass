package dev.skyglass.gui;

import dev.skyglass.config.GlassConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The look everything of SkyGlass is drawn in (Settings > Appearance > Theme). Two, as different as can be (6.12.2026, asked for):
 * <ul>
 * <li><b>Glassy</b> - dark smoked glass like an instrument: light falling in from the top left, a fine bright edge with a dark one around
 * it, titles in white over a line that runs out into a scale ({@link Glass#scale}), bars of small cells ({@link Glass#meter}).</li>
 * <li><b>Classic</b> - plain, as the old SkyBlock mods look: the game's own letters with their shadow, colours instead of shapes, square
 * corners, no glass, no shadows, no movement. The HUD has no background (or a flat dark one, {@code classicBox}), and Minecraft's own
 * parts - hotbar, tooltips, buttons, chests - stay Minecraft's.</li>
 * </ul>
 * The drawing pieces ({@link Glass}, {@link GlassKit}, {@code ui/Widget}, {@code ui/Controls}) ask here; whoever draws with them has both
 * themes. SkySupra and Cupertino are gone since 2.1: a config that names them loads as Glassy.
 */
public enum Theme {
	GLASSY("glassy", "Glassy"),
	CLASSIC("classic", "Classic");

	public final String id;
	public final String label;

	Theme(String id, String label) {
		this.id = id;
		this.label = label;
	}

	private static String curId = "";
	private static Theme cur = GLASSY;

	/** The theme in use. */
	public static Theme cur() {
		String id = GlassConfig.get().theme;
		if (id != curId) { // asked many times a frame: worked out when the setting is another string
			curId = id;
			cur = byId(id);
		}
		return cur;
	}

	public static Theme byId(String id) {
		return CLASSIC.id.equals(id) ? CLASSIC : GLASSY;
	}

	/** Whether the plain theme is in use. */
	public static boolean classic() {
		return cur() == CLASSIC;
	}

	/**
	 * Set while SkyGlass draws its HUD over the world (hud/HudCards, the scoreboard, the bars): in Classic its surfaces are left out or flat
	 * then ({@link Glass#surface}) and every text has its shadow (mixin/GuiGraphicsExtractorMixin).
	 */
	public static boolean hud;

	/** A corner radius as the theme rounds it: Classic has square corners. */
	public static int r(int r) {
		return classic() ? 0 : r;
	}

	/** How dense the surfaces are (0..1, the "glass density"). */
	public static float opacity() {
		return classic() ? 0.88f : GlassConfig.get().glassOpacity;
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
		if (classic()) return 0x161616;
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

	/** Whether text needs the game's shadow: in Classic always, in Glassy only on glass one can see through. */
	public static boolean textShadow() {
		return classic() || opacity() < 0.5f;
	}

	/** How strong the soft shadows are. */
	public static float shadow() {
		return classic() ? 0f : 1f;
	}

	/** Whether surfaces get the frosted sheen and the bright top edge. */
	public static boolean sheen() {
		return !classic();
	}

	// Classic's colours: the game's own (its colour codes f, 7, e, 6, a, c), the greys lighter to be read over any world
	public static final int C_LABEL = 0xFFEAEAEA, C_DIM = 0xFFC4C4C4, C_VALUE = 0xFFFFFF55, C_GOLD = 0xFFFFAA00, C_GREEN = 0xFF55FF55, C_RED = 0xFFFF5555, C_BOX = 0x73000000;

	/** A colour as strong as the game's own letters, for a title in Classic: full and bright, its hue kept. */
	public static int vivid(int rgb) {
		float[] hsb = java.awt.Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);
		if (hsb[1] < 0.12f) return 0xFFFFFF;
		return java.awt.Color.HSBtoRGB(hsb[0], Math.max(0.60f, Math.min(0.78f, hsb[1] * 1.25f)), 1f) & 0xFFFFFF;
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
			if (!classic()) Glass.round(g, x, y, w, Math.min(h / 2, 22), r, Glass.mulAlpha(Glass.argb(0x22, rgb), open), Glass.mulAlpha(Glass.argb(0x00, rgb), open));
		} finally {
			Glass.end(g);
		}
	}

	/** The small pill behind a card's title: tinted glass with a fine edge. */
	public static void titlePill(GuiGraphicsExtractor g, int x, int y, int w, int h, int rgb, float open) {
		if (classic()) return; // the title's colour says it
		Glass.begin();
		try {
			Glass.round(g, x, y, w, h, h / 2, Glass.mulAlpha(Glass.argb(0x48, rgb), open), Glass.mulAlpha(Glass.argb(0x22, rgb), open));
			Glass.outline(g, x, y, w, h, h / 2, Glass.mulAlpha(Glass.argb(0x90, rgb), open));
		} finally {
			Glass.end(g);
		}
	}

	/** The colour of a card's title text: the card's colour, lightened (Classic: at its strongest). */
	public static int titleColor(int rgb) {
		return classic() ? vivid(rgb) : Glass.lighten(rgb, 0.45f);
	}
}
