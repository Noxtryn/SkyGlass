package dev.skyglass.gui;

import dev.skyglass.config.GlassConfig;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

/**
 * Dark and light (22.12.2026, asked for). Everything of SkyGlass is written in the colours of the dark mode; in the light one they are translated on
 * their way to the screen, in one place: shapes as they are handed over ({@link QuadBatch}, {@link SheetBatch}, the game's own fills) and words
 * as they are taken ({@code mixin/GuiTextRenderStateMixin}). So every window has both modes, also those written later.
 * <p>
 * Greys turn round - white words become ink, dark glass becomes milk glass -, colours keep their hue and are only made dark enough to be read
 * where they are words. It holds for SkyGlass's windows and Minecraft's own menus. What lies over the world stays dark, as do the menus with items
 * in them and tooltips: a bright HUD could not be read there, and Hypixel's colours are made for dark ground.
 */
public final class Tone {
	private Tone() {
	}

	/** White and nearly black that stay what they are in both modes: a switch's key, a symbol on a coloured field, the light on glass. */
	public static final int WHITE = 0xFFFEFEFE, INK = 0xFF14161B;
	/** The ground the light mode's words are read on, for their contrast: a little darker than any of its surfaces. */
	private static final int PAPER = 0xE9EDF3;

	private static boolean here;
	private static int paused;

	private static final Int2IntOpenHashMap SHAPES = new Int2IntOpenHashMap(), WORDS = new Int2IntOpenHashMap();
	private static final Map<Style, Style> STYLES = new HashMap<>();
	private static final int MOST = 4096;

	/** Whether the light mode is chosen. */
	public static boolean chosen() {
		return GlassConfig.get().lightMode;
	}

	/** Whether what is drawn right now is drawn in the light mode. */
	public static boolean light() {
		return here && paused == 0 && !Theme.hud;
	}

	/** A screen is drawn from here on (mixin/ScreenMixin), until {@link #end}. */
	public static void begin(Screen s) {
		here = chosen() && takes(s);
		paused = 0;
	}

	public static void end() {
		here = false;
		paused = 0;
	}

	/** Something that keeps its own colours is drawn from here on: an item and its count. */
	public static void pause() {
		paused++;
	}

	public static void resume() {
		if (paused > 0) paused--;
	}

	/** SkyGlass's windows and, where they are glass, Minecraft's own menus and Mod Menu's list; no menus with items, not the chat. */
	static boolean takes(Screen s) {
		if (s == null || s instanceof AbstractContainerScreen<?> || s instanceof ChatScreen) return false;
		String name = s.getClass().getName();
		if (name.startsWith("dev.skyglass.")) return !name.startsWith("dev.skyglass.tools.");
		GlassConfig c = GlassConfig.get();
		return !Theme.classic() && c.uiGlass && c.uiGlassBackground && (name.startsWith("net.minecraft.") || name.startsWith("com.mojang.") || name.startsWith("com.terraformersmc.modmenu."));
	}

	// ------------------------------------------------------------------------------------------------ colours

	/** A shape's colour as it goes to the screen. */
	public static int shape(int argb) {
		int a = argb >>> 24, rgb = argb & 0xFFFFFF;
		if (a == 0 || rgb == 0xFEFEFE || rgb == (INK & 0xFFFFFF)) return argb;
		if (rgb == 0) return Math.round(a * 0.36f) << 24; // a shadow, or something set into the glass: softer on a light ground
		int to = SHAPES.getOrDefault(rgb, -1);
		if (to < 0) {
			to = turn(rgb, false);
			if (SHAPES.size() >= MOST) SHAPES.clear();
			SHAPES.put(rgb, to);
		}
		// a breath of white becomes a breath of ink: less of it shows as much
		if (a < 0xB0 && bright(rgb)) a = Math.round(a * 0.62f);
		return a << 24 | to;
	}

	/** The colour of words and of the small signs beside them. */
	public static int words(int argb) {
		int rgb = argb & 0xFFFFFF;
		if (rgb == 0xFEFEFE || rgb == (INK & 0xFFFFFF)) return argb;
		int to = WORDS.getOrDefault(rgb, -1);
		if (to < 0) {
			to = turn(rgb, true);
			if (WORDS.size() >= MOST) WORDS.clear();
			WORDS.put(rgb, to);
		}
		return argb & 0xFF000000 | to;
	}

	/** Words whose parts have colours of their own. */
	public static FormattedCharSequence words(FormattedCharSequence s) {
		return sink -> s.accept((i, style, cp) -> sink.accept(i, style.getColor() == null && style.getShadowColor() == null ? style : style(style), cp));
	}

	private static Style style(Style s) {
		Style to = STYLES.get(s);
		if (to == null) {
			to = s.getShadowColor() == null ? s : s.withShadowColor(0);
			if (s.getColor() != null) to = to.withColor(words(0xFF000000 | s.getColor().getValue()) & 0xFFFFFF);
			if (STYLES.size() >= 1024) STYLES.clear();
			STYLES.put(s, to);
		}
		return to;
	}

	/** What one reads on a field of the colour {@code rgb}: {@code dark} is what the dark mode has there. */
	public static int on(int rgb, int dark) {
		if (!light()) return dark;
		return contrast(rgb, INK) > contrast(rgb, WHITE) * 1.6 ? INK : WHITE;
	}

	private static boolean bright(int rgb) {
		return (rgb >> 16 & 255) > 200 && (rgb >> 8 & 255) > 200 && (rgb & 255) > 200;
	}

	/** A colour of the dark mode as the light one has it. */
	static int turn(int rgb, boolean words) {
		float r = (rgb >> 16 & 255) / 255f, g = (rgb >> 8 & 255) / 255f, b = (rgb & 255) / 255f;
		float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), c = max - min, l = 0.299f * r + 0.587f * g + 0.114f * b;
		// a grey: from paper to ink, with a trace of the hue it had
		float t = grey(l);
		float gr = t * 0.985f + (1 - t) * 0.075f + (r - l) * 0.35f, gg = t * 0.99f + (1 - t) * 0.09f + (g - l) * 0.35f, gb = t + (1 - t) * 0.125f + (b - l) * 0.35f;
		// a colour: its hue and strength, its lightness turned only where it would drown
		float hl = (max + min) / 2, to = words ? hl : hl <= 0.30f ? 0.95f - 0.4f * hl : hl < 0.42f ? mix(0.83f, 0.42f, (hl - 0.30f) / 0.12f) : hl <= 0.7f ? hl : 0.7f - (hl - 0.7f) * 0.4f;
		float cr = r, cg = g, cb = b;
		if (Math.abs(to - hl) > 0.001f) {
			float s = c / Math.max(0.001f, 1 - Math.abs(2 * hl - 1)), k = Math.min(1f, s) * (1 - Math.abs(2 * to - 1)) / Math.max(0.001f, c);
			cr = to + (r - hl) * k;
			cg = to + (g - hl) * k;
			cb = to + (b - hl) * k;
		}
		float w = smooth((c - 0.12f) / 0.24f);
		int out = pack(mix(gr, cr, w), mix(gg, cg, w), mix(gb, cb, w));
		if (!words) return out;
		double need = l > 0.45f ? 4.6 : 3.1;
		for (int i = 0; i < 40 && contrast(out, PAPER) < need; i++) out = Glass.lerp(0xFF000000 | out, 0xFF000000, 0.05f) & 0xFFFFFF;
		return out;
	}

	/** How light a grey is in the light mode (1 paper, 0 ink): the dark surfaces lie close together at the top, the words far below. */
	private static float grey(float l) {
		if (l < 0.10f) return mix(1f, 0.965f, l / 0.10f);
		if (l < 0.28f) return mix(0.965f, 0.86f, (l - 0.10f) / 0.18f);
		if (l < 0.45f) return mix(0.86f, 0.50f, (l - 0.28f) / 0.17f);
		if (l < 0.75f) return mix(0.50f, 0.20f, (l - 0.45f) / 0.30f);
		return mix(0.20f, 0f, (l - 0.75f) / 0.25f);
	}

	private static float mix(float a, float b, float t) {
		return a + (b - a) * t;
	}

	private static float smooth(float t) {
		t = Math.clamp(t, 0f, 1f);
		return t * t * (3 - 2 * t);
	}

	private static int pack(float r, float g, float b) {
		return Math.round(Math.clamp(r, 0f, 1f) * 255) << 16 | Math.round(Math.clamp(g, 0f, 1f) * 255) << 8 | Math.round(Math.clamp(b, 0f, 1f) * 255);
	}

	/** The contrast of two colours as the web's guideline counts it (1..21). */
	public static double contrast(int a, int b) {
		double x = lum(a), y = lum(b);
		return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
	}

	private static double lum(int rgb) {
		return 0.2126 * lin(rgb >> 16 & 255) + 0.7152 * lin(rgb >> 8 & 255) + 0.0722 * lin(rgb & 255);
	}

	private static double lin(int v) {
		double c = v / 255.0;
		return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
	}
}
