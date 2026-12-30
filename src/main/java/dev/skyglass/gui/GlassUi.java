package dev.skyglass.gui;

import dev.skyglass.config.GlassConfig;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/**
 * Minecraft's own menus in the glass look: every button, slider, checkbox, text field, tab, list, scroll bar, menu background, pop-up
 * and toast. Vanilla draws all of them from a handful of textures; those draws are caught in one place (see the graphics mixin) and
 * answered with rounded glass instead, so every screen that uses the standard widgets - the game's and other mods' - follows along
 * without being touched. Texts, icons and behaviour stay vanilla's. In Classic Minecraft's menus stay as they are; only where one of SkyGlass's own
 * windows uses the standard widgets they are flat like the rest of it (6.12.2026).
 */
public final class GlassUi {
	private GlassUi() {
	}

	public static boolean on() {
		if (GlassContainers.skipBlits) return false;
		return Theme.classic() ? Letters.window() : GlassConfig.get().uiGlass;
	}

	// ------------------------------------------------------------------------------------------- sprites --

	/** A GUI sprite is about to be drawn: draws its glass counterpart and returns true, or returns false to let vanilla draw. */
	public static boolean sprite(GuiGraphicsExtractor g, Identifier id, int x, int y, int w, int h, int color) {
		if (w <= 0 || h <= 0) return false;
		if (!"minecraft".equals(id.getNamespace())) return RecipeGlass.sprite(g, id, x, y, w, h, color); // 26.12.2026: RRV and SkyRecipes
		if (RecipeGlass.here() && RecipeGlass.game(g, id.getPath(), x, y, w, h)) return true;
		if (!on()) return false;
		GlassConfig cfg = GlassConfig.get();
		float a = (color >>> 24) / 255f;
		switch (id.getPath()) {
			case "widget/button", "widget/realms_button" -> button(g, x, y, w, h, false, true, a, -1); // the second: from 26.4 on
			case "widget/button_highlighted", "widget/realms_button_highlighted" -> button(g, x, y, w, h, true, true, a, -1);
			case "widget/button_disabled", "widget/realms_button_disabled" -> button(g, x, y, w, h, false, false, a, -1);
			case "dialog/warning_button" -> button(g, x, y, w, h, false, true, a, 0xFFB454);
			case "dialog/warning_button_highlighted" -> button(g, x, y, w, h, true, true, a, 0xFFB454);
			case "dialog/warning_button_disabled" -> button(g, x, y, w, h, false, false, a, 0xFFB454);
			case "widget/slider" -> sliderTrack(g, x, y, w, h, false, a);
			case "widget/slider_highlighted" -> sliderTrack(g, x, y, w, h, true, a);
			case "widget/slider_handle" -> sliderHandle(g, x, y, w, h, false, a);
			case "widget/slider_handle_highlighted" -> sliderHandle(g, x, y, w, h, true, a);
			case "widget/checkbox" -> checkbox(g, x, y, w, h, false, false, a);
			case "widget/checkbox_highlighted" -> checkbox(g, x, y, w, h, false, true, a);
			case "widget/checkbox_selected" -> checkbox(g, x, y, w, h, true, false, a);
			case "widget/checkbox_selected_highlighted" -> checkbox(g, x, y, w, h, true, true, a);
			case "widget/text_field" -> field(g, x, y, w, h, false, a);
			case "widget/text_field_highlighted" -> field(g, x, y, w, h, true, a);
			case "widget/tab" -> tab(g, x, y, w, h, false, false, a);
			case "widget/tab_highlighted" -> tab(g, x, y, w, h, false, true, a);
			case "widget/tab_selected" -> tab(g, x, y, w, h, true, false, a);
			case "widget/tab_selected_highlighted" -> tab(g, x, y, w, h, true, true, a);
			case "widget/scroller_background" -> Glass.round(g, x + 1, y, Math.max(2, w - 2), h, 2, mul(0x30000000, a));
			case "widget/scroller" -> scroller(g, x, y, w, h, a);
			case "widget/locked_button" -> lock(g, x, y, w, h, true, false, true, a);
			case "widget/locked_button_highlighted" -> lock(g, x, y, w, h, true, true, true, a);
			case "widget/locked_button_disabled" -> lock(g, x, y, w, h, true, false, false, a);
			case "widget/unlocked_button" -> lock(g, x, y, w, h, false, false, true, a);
			case "widget/unlocked_button_highlighted" -> lock(g, x, y, w, h, false, true, true, a);
			case "widget/unlocked_button_disabled" -> lock(g, x, y, w, h, false, false, false, a);
			case "widget/cross_button" -> cross(g, x, y, w, h, false, a);
			case "widget/cross_button_highlighted" -> cross(g, x, y, w, h, true, a);
			case "popup/background", "social_interactions/background" -> GlassKit.pane(g, x, y, w, h, cfg.cornerRadius + 2);
			case "hud/effect_background", "container/inventory/effect_background" -> effect(g, x, y, w, h, false, a);
			case "hud/effect_background_ambient", "container/inventory/effect_background_ambient" -> effect(g, x, y, w, h, true, a);
			case "toast/advancement", "toast/system", "toast/now_playing" -> {
				if (!cfg.uiGlassToasts) return false;
				toast(g, x, y, w, h, false);
			}
			case "toast/recipe", "toast/tutorial" -> {
				if (!cfg.uiGlassToasts) return false;
				toast(g, x, y, w, h, true);
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	// ------------------------------------------------------------------------------------------ textures --

	/** A plain texture is about to be drawn: the menu backgrounds and the lines of the menus get their glass counterpart. */
	public static boolean texture(GuiGraphicsExtractor g, Identifier id, int x, int y, int w, int h, int color) {
		if (w <= 0 || h <= 0 || !"minecraft".equals(id.getNamespace())) return false;
		String p = id.getPath();
		if (!p.startsWith("textures/gui/") || p.indexOf('/', 13) >= 0 || !on()) return false; // only the few files right in textures/gui
		GlassConfig cfg = GlassConfig.get();
		float a = (color >>> 24) / 255f;
		switch (p) {
			case "textures/gui/menu_background.png" -> {
				if (!cfg.uiGlassBackground) return false;
				backdrop(g, x, y, w, h, 1f, a);
			}
			case "textures/gui/inworld_menu_background.png" -> {
				if (!cfg.uiGlassBackground) return false;
				backdrop(g, x, y, w, h, 0.8f, a);
			}
			case "textures/gui/menu_list_background.png", "textures/gui/inworld_menu_list_background.png" -> {
				// lists are drawn as a card by their own hook; whatever else uses the texture gets a plain darker pane
				int dark = Glass.lerp(dev.skyglass.gui.Theme.tint(), 0x000000, 0.5f);
				g.fill(x, y, x + w, y + h, mul(Glass.argb(0x55, dark), a));
			}
			case "textures/gui/header_separator.png", "textures/gui/footer_separator.png", "textures/gui/inworld_header_separator.png",
					"textures/gui/inworld_footer_separator.png" -> {
				int in = Math.min(16, w / 8);
				g.fill(x + in, y + h / 2, x + w - in, y + h / 2 + 1, mul(0x24FFFFFF, a));
			}
			case "textures/gui/tab_header_background.png" -> {
				int dark = Glass.lerp(dev.skyglass.gui.Theme.tint(), 0x000000, 0.35f);
				g.fillGradient(x, y, x + w, y + h, mul(Glass.argb(0x70, dark), a), mul(Glass.argb(0x30, dark), a));
				g.fill(x, y + h - 1, x + w, y + h, mul(0x20FFFFFF, a));
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	/** The backdrop of a whole menu: the tint of the glass over the blurred world or panorama, a little denser towards the bottom. */
	private static void backdrop(GuiGraphicsExtractor g, int x, int y, int w, int h, float strength, float a) {
		if (Theme.classic()) {
			g.fill(x, y, x + w, y + h, mul(0x94000000, a));
			return;
		}
		if (Tone.light()) { // ink is read on it: hardly anything of the world or the picture may come through
			g.fillGradient(x, y, x + w, y + h, mul(0xDC10131A, a), mul(0xEA181C24, a));
			return;
		}
		float o = dev.skyglass.gui.Theme.opacity();
		int top = Glass.argb(Math.round(255 * (0.26f + 0.34f * o) * strength * a), Glass.lighten(dev.skyglass.gui.Theme.tint(), 0.07f));
		int bot = Glass.argb(Math.round(255 * (0.40f + 0.40f * o) * strength * a), dev.skyglass.gui.Theme.tint());
		g.fillGradient(x, y, x + w, y + h, top, bot);
	}

	// ------------------------------------------------------------------------------------------- widgets --

	private static int radius(int h) {
		return Math.max(3, Math.min(h / 2, GlassConfig.get().cornerRadius - 1));
	}

	private static int mul(int color, float a) {
		return a >= 0.999f ? color : Glass.mulAlpha(color, a);
	}

	/**
	 * A button: a glass body in the tint, a sheen over the upper half, a light rim. Hovered (or focused) it takes some of the accent
	 * colour, the rim turns accent and a soft ring appears around it. Disabled it is flat and faint.
	 */
	public static void button(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean hot, boolean active, float alpha, int rimRgb) {
		GlassConfig c = GlassConfig.get();
		float hv = hover(x, y, w, h, hot && active);
		if (Theme.classic()) {
			dev.skyglass.ui.Controls.plate(g, x, y, w, h, rimRgb >= 0 ? Glass.argb(0x40, rimRgb) : Theme.F_CTRL, hv, active ? alpha : alpha * 0.5f);
			return;
		}
		int r = radius(h);
		int accent = rimRgb >= 0 ? rimRgb : c.accent;
		float dens = dev.skyglass.gui.Theme.dense(Math.min(0.92f, 0.30f + dev.skyglass.gui.Theme.opacity() * 0.62f));
		if (!active) dens *= 0.5f;
		int a = Math.round(255 * dens * alpha);
		int top = Glass.argb(a, Glass.lerp(Glass.lighten(dev.skyglass.gui.Theme.tint(), 0.22f), accent, 0.20f * hv));
		int bot = Glass.argb(a, Glass.lerp(Glass.lighten(dev.skyglass.gui.Theme.tint(), 0.07f), accent, 0.12f * hv));
		if (active && alpha > 0.6f && w * h < 30_000) Glass.shadow(g, x, y, w, h, r, 2, 26);
		Glass.round(g, x, y, w, h, r, top, bot);
		if (active) {
			Glass.round(g, x + 1, y + 1, w - 2, Math.max(3, h / 2 - 1), Math.max(1, r - 1), mul(Glass.lerp(0x24FFFFFF, 0x3AFFFFFF, hv), alpha), mul(0x05FFFFFF, alpha));
		}
		int rim = active ? Glass.lerp(0x4CFFFFFF, Glass.argb(0xF0, Glass.lighten(accent, 0.25f)), hv) : 0x22FFFFFF;
		Glass.outline(g, x, y, w, h, r, mul(rim, alpha));
		if (active && w > r * 2 + 6) g.fill(x + r, y + 1, x + w - r, y + 2, mul(Glass.lerp(0x2EFFFFFF, 0x5CFFFFFF, hv), alpha));
		if (hv > 0.03f) Glass.outline(g, x - 1, y - 1, w + 2, h + 2, r + 1, Glass.argb(Math.round(0x58 * hv * alpha), accent));
	}

	// the slider's track is drawn first, its handle right after: the handle fills the track up to itself
	private static int trackX, trackY, trackW, trackH;

	private static void sliderTrack(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean hot, float alpha) {
		GlassConfig c = GlassConfig.get();
		float hv = hover(x, y, w, h, hot);
		int r = radius(h);
		int a = Math.round(255 * dev.skyglass.gui.Theme.dense(Math.min(0.92f, 0.34f + dev.skyglass.gui.Theme.opacity() * 0.6f)) * alpha);
		Glass.round(g, x, y, w, h, r, Glass.argb(a, Glass.lerp(dev.skyglass.gui.Theme.tint(), 0x000000, 0.45f)), Glass.argb(a, Glass.lerp(dev.skyglass.gui.Theme.tint(), 0x000000, 0.2f)));
		Glass.outline(g, x, y, w, h, r, mul(Glass.lerp(0x38FFFFFF, Glass.argb(0xD0, c.accent), hv), alpha));
		trackX = x;
		trackY = y;
		trackW = w;
		trackH = h;
	}

	private static void sliderHandle(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean hot, float alpha) {
		GlassConfig c = GlassConfig.get();
		if (y == trackY && h == trackH && x >= trackX && x + w <= trackX + trackW + 1) {
			int fw = x + w / 2 - trackX - 1;
			int r = radius(trackH);
			if (fw > 3) {
				Glass.round(g, trackX + 1, trackY + 1, fw, trackH - 2, Math.max(1, Math.min(r - 1, fw / 2)), mul(Glass.argb(0x8C, Glass.lighten(c.accent, 0.1f)), alpha),
						mul(Glass.argb(0x50, c.accent), alpha));
			}
		}
		// the knob is a solid piece in the accent colour: the label runs over it in white and has to stay readable
		float hv = hover(x, y, w, h, hot);
		int hy = y + 2, hh = h - 4, r = Math.max(2, Math.min(w / 2, hh / 2));
		Glass.shadow(g, x, hy, w, hh, r, 2, 40);
		int body = Glass.lerp(Glass.lerp(c.accent, 0x000000, 0.30f), Glass.lerp(c.accent, 0x000000, 0.12f), hv);
		Glass.round(g, x, hy, w, hh, r, mul(Glass.argb(0xFF, Glass.lighten(body, 0.12f)), alpha), mul(Glass.argb(0xFF, body), alpha));
		Glass.outline(g, x, hy, w, hh, r, mul(Glass.argb(0xF0, Glass.lighten(c.accent, 0.35f + 0.3f * hv)), alpha));
	}

	private static void checkbox(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean checked, boolean hot, float alpha) {
		GlassConfig c = GlassConfig.get();
		float hv = hover(x, y, w, h, hot);
		int r = Math.max(2, Math.min(5, Math.min(w, h) / 3));
		if (Theme.classic()) {
			Glass.flat(g, x, y, w, h, r, checked ? Glass.argb(0xFF, c.accent) : Theme.F_FIELD, checked ? 0 : Glass.lerp(Theme.F_LINE, 0xFF5A616D, hv), alpha);
			if (checked) tick(g, x, y, w, h, mul(Tone.on(c.accent & 0xFFFFFF, Theme.ink(c.accent & 0xFFFFFF)), alpha));
			return;
		}
		if (checked) {
			Glass.round(g, x, y, w, h, r, mul(Glass.argb(0xE6, Glass.lighten(c.accent, 0.18f)), alpha), mul(Glass.argb(0xE6, Glass.lerp(c.accent, 0x000000, 0.12f)), alpha));
			Glass.round(g, x + 1, y + 1, w - 2, Math.max(2, h / 2 - 1), Math.max(1, r - 1), mul(0x40FFFFFF, alpha), mul(0x08FFFFFF, alpha));
			Glass.outline(g, x, y, w, h, r, mul(Glass.argb(0xF0, Glass.lighten(c.accent, 0.45f)), alpha));
			tick(g, x, y, w, h, mul(0xFF0B1420, alpha));
		} else {
			int a = Math.round(255 * dev.skyglass.gui.Theme.dense(Math.min(0.92f, 0.34f + dev.skyglass.gui.Theme.opacity() * 0.6f)) * alpha);
			Glass.round(g, x, y, w, h, r, Glass.argb(a, Glass.lerp(dev.skyglass.gui.Theme.tint(), 0x000000, 0.45f)), Glass.argb(a, Glass.lerp(dev.skyglass.gui.Theme.tint(), 0x000000, 0.2f)));
			Glass.outline(g, x, y, w, h, r, mul(Glass.lerp(0x48FFFFFF, Glass.argb(0xE0, c.accent), hv), alpha));
		}
		if (hv > 0.03f) Glass.outline(g, x - 1, y - 1, w + 2, h + 2, r + 1, Glass.argb(Math.round(0x50 * hv * alpha), c.accent));
	}

	/** A check mark, two pixels thick, sized to the box. */
	private static void tick(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
		float s = Math.min(w, h) / 17f;
		int ox = x + Math.round((w - 9 * s) / 2f), oy = y + Math.round((h - 7 * s) / 2f);
		int n = Math.max(3, Math.round(3 * s)), m = Math.max(6, Math.round(6 * s));
		int th = Math.max(2, Math.round(2 * s));
		for (int i = 0; i < n; i++) g.fill(ox + i, oy + m - n + i - 1, ox + i + 1, oy + m - n + i - 1 + th, color); // the short stroke, going down
		for (int i = 0; i < m; i++) g.fill(ox + n - 1 + i, oy + m - 2 - i, ox + n + i, oy + m - 2 - i + th, color); // the long stroke, going up
	}

	private static void field(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean focused, float alpha) {
		field(g, x, y, w, h, focused, alpha, -1);
	}

	/** The same with an edge in a colour of its own ({@code rimRgb} below 0: the usual one). */
	static void field(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean focused, float alpha, int rimRgb) {
		GlassConfig c = GlassConfig.get();
		float hv = hover(x, y, w, h, focused);
		if (Theme.classic()) {
			dev.skyglass.ui.Controls.input(g, x, y, w, h, focused, hv, alpha);
			return;
		}
		int r = Math.max(3, Math.min(h / 2, c.cornerRadius - 2));
		int a = Math.round(255 * dev.skyglass.gui.Theme.dense(Math.min(0.94f, 0.42f + dev.skyglass.gui.Theme.opacity() * 0.55f)) * alpha);
		Glass.round(g, x, y, w, h, r, Glass.argb(a, Glass.lerp(dev.skyglass.gui.Theme.tint(), 0x000000, 0.55f)), Glass.argb(a, Glass.lerp(dev.skyglass.gui.Theme.tint(), 0x000000, 0.3f)));
		Glass.outline(g, x, y, w, h, r, mul(rimRgb >= 0 ? Glass.argb(0xE6, rimRgb) : Glass.lerp(0x40FFFFFF, Glass.argb(0xF0, Glass.lighten(c.accent, 0.15f)), hv), alpha));
		if (hv > 0.03f) Glass.outline(g, x - 1, y - 1, w + 2, h + 2, r + 1, Glass.argb(Math.round(0x50 * hv * alpha), c.accent));
	}

	private static void tab(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean selected, boolean hot, float alpha) {
		GlassConfig c = GlassConfig.get();
		float hv = hover(x, y, w, h, hot);
		int px = x + 2, py = y + 3, pw = w - 4, ph = h - 5;
		if (pw < 6 || ph < 6) return;
		if (Theme.classic()) {
			dev.skyglass.ui.Controls.tab(g, px, py, pw, ph, selected, hv, c.accent & 0xFFFFFF);
			return;
		}
		int r = Math.max(3, Math.min(ph / 2, c.cornerRadius - 1));
		if (selected) {
			Glass.round(g, px, py, pw, ph, r, mul(Glass.argb(0x78, Glass.lighten(c.accent, 0.1f)), alpha), mul(Glass.argb(0x40, c.accent), alpha));
			Glass.round(g, px + 1, py + 1, pw - 2, Math.max(3, ph / 2 - 1), Math.max(1, r - 1), mul(0x2CFFFFFF, alpha), mul(0x05FFFFFF, alpha));
			Glass.outline(g, px, py, pw, ph, r, mul(Glass.argb(0xE6, Glass.lighten(c.accent, 0.25f)), alpha));
		} else {
			Glass.round(g, px, py, pw, ph, r, mul(Glass.lerp(0x16FFFFFF, 0x34FFFFFF, hv), alpha), mul(Glass.lerp(0x08FFFFFF, 0x1AFFFFFF, hv), alpha));
			Glass.outline(g, px, py, pw, ph, r, mul(Glass.lerp(0x2AFFFFFF, Glass.argb(0xB0, c.accent), hv), alpha));
		}
	}

	private static void scroller(GuiGraphicsExtractor g, int x, int y, int w, int h, float alpha) {
		GlassConfig c = GlassConfig.get();
		int sx = x + 1, sw = Math.max(2, w - 2);
		int r = Math.max(1, Math.min(sw / 2, h / 2));
		if (Theme.classic()) {
			Glass.round(g, sx, y, sw, h, r, mul(0xFF5A616D, alpha));
			return;
		}
		Glass.round(g, sx, y, sw, h, r, mul(Glass.argb(0xE0, Glass.lighten(c.accent, 0.55f)), alpha), mul(Glass.argb(0xB0, Glass.lighten(c.accent, 0.2f)), alpha));
	}

	/** The padlock button (difficulty lock): a glass button with a small drawn lock, its shackle open or closed. */
	private static void lock(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean locked, boolean hot, boolean active, float alpha) {
		button(g, x, y, w, h, hot, active, alpha, -1);
		int col = mul(active ? 0xFFF2F6FF : 0xFF8C96A8, alpha);
		int cx = x + w / 2, by = y + h / 2 - 1;
		Glass.round(g, cx - 4, by, 8, 6, 1, col); // the body
		int sx = locked ? cx - 3 : cx - 1; // the shackle: over the body, or swung to the side
		g.fill(sx, by - 4, sx + 1, by, col);
		g.fill(sx + 5, by - 4, sx + 6, locked ? by : by - 2, col);
		g.fill(sx + 1, by - 5, sx + 5, by - 4, col);
		g.fill(cx - 1, by + 2, cx + 1, by + 4, mul(0xFF0B1420, alpha)); // the key hole
	}

	private static void cross(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean hot, float alpha) {
		button(g, x, y, w, h, hot, true, alpha, 0xFF6B6B);
		int col = mul(0xFFF2F6FF, alpha);
		int n = Math.max(4, Math.min(w, h) - 8);
		int ox = x + (w - n) / 2, oy = y + (h - n) / 2;
		for (int i = 0; i < n; i++) {
			g.fill(ox + i, oy + i, ox + i + 1, oy + i + 1, col);
			g.fill(ox + n - 1 - i, oy + i, ox + n - i, oy + i + 1, col);
		}
	}

	/** The tile behind a status effect (on the HUD and beside the inventory); effects from a beacon get an accent rim. */
	private static void effect(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean ambient, float alpha) {
		GlassConfig c = GlassConfig.get();
		int r = Math.max(3, Math.min(6, Math.min(w, h) / 3));
		int a = Math.round(255 * dev.skyglass.gui.Theme.dense(Math.min(0.92f, 0.30f + dev.skyglass.gui.Theme.opacity() * 0.62f)) * alpha);
		Glass.round(g, x, y, w, h, r, Glass.argb(a, Glass.lighten(dev.skyglass.gui.Theme.tint(), 0.16f)), Glass.argb(a, dev.skyglass.gui.Theme.tint()));
		Glass.round(g, x + 1, y + 1, w - 2, Math.max(3, h * 2 / 5), Math.max(1, r - 1), mul(0x26FFFFFF, alpha), mul(0x04FFFFFF, alpha));
		Glass.outline(g, x, y, w, h, r, mul(ambient ? Glass.argb(0xD0, Glass.lighten(c.accent, 0.2f)) : 0x50FFFFFF, alpha));
	}

	/** A toast: dense glass (it lies over the game and has to stay readable); the two kinds vanilla writes on in dark ink are light. */
	private static void toast(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean light) {
		GlassConfig c = GlassConfig.get();
		int r = Math.max(4, Math.min(c.cornerRadius, 8));
		Glass.shadow(g, x, y, w, h, r, 3, 46);
		if (light) {
			Glass.round(g, x, y, w, h, r, 0xF0F4F7FC, 0xE8DDE5F1);
			Glass.outline(g, x, y, w, h, r, Glass.argb(0xE0, Glass.lerp(0xFFFFFF, c.accent, 0.5f)));
		} else {
			int a = Math.round(255 * dev.skyglass.gui.Theme.dense(Math.min(0.96f, 0.62f + dev.skyglass.gui.Theme.opacity() * 0.4f)));
			Glass.round(g, x, y, w, h, r, Glass.argb(a, Glass.lighten(dev.skyglass.gui.Theme.tint(), 0.14f)), Glass.argb(a, dev.skyglass.gui.Theme.tint()));
			Glass.round(g, x + 1, y + 1, w - 2, Math.max(4, h * 2 / 5), Math.max(1, r - 1), 0x26FFFFFF, 0x04FFFFFF);
			Glass.outline(g, x, y, w, h, r, Glass.argb(0xC0, Glass.lerp(0xFFFFFF, c.accent, 0.5f)));
			if (w > r * 2 + 4) g.fill(x + r, y + 1, x + w - r, y + 2, 0x50FFFFFF);
		}
	}

	// --------------------------------------------------------------------------------------------- lists --

	/** The body of a list: a recessed glass card around its rows (and its scroll bar), not a band across the whole screen. */
	public static void listBody(GuiGraphicsExtractor g, int x, int y, int w, int h, int rowLeft, int rowRight, int barX) {
		GlassConfig c = GlassConfig.get();
		int left = Math.max(x + 2, Math.min(rowLeft - 12, x + w / 2 - 60));
		int right = Math.min(x + w - 2, Math.max(Math.max(rowRight, barX + 6) + 10, x + w / 2 + 60));
		if (right - left < 24 || h < 12) return;
		int r = Math.max(3, Math.min(c.cornerRadius, h / 2));
		int a = Math.round(255 * dev.skyglass.gui.Theme.dense(Math.min(0.9f, 0.20f + dev.skyglass.gui.Theme.opacity() * 0.5f)));
		int dark = Glass.lerp(dev.skyglass.gui.Theme.tint(), 0x000000, 0.5f);
		Glass.round(g, left, y, right - left, h, r, Glass.argb(a, dark), Glass.argb(Math.round(a * 0.8f), Glass.lerp(dev.skyglass.gui.Theme.tint(), 0x000000, 0.3f)));
	}

	/** The selected row of a list: an accent card instead of the black box with a white frame. */
	public static void selection(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean focused) {
		GlassConfig c = GlassConfig.get();
		int r = Math.max(3, Math.min(c.cornerRadius - 1, h / 2));
		Glass.round(g, x, y, w, h, r, Glass.argb(focused ? 0x50 : 0x38, c.accent), Glass.argb(focused ? 0x2C : 0x1C, c.accent));
		Glass.outline(g, x, y, w, h, r, Glass.argb(focused ? 0xF0 : 0xA0, Glass.lighten(c.accent, 0.2f)));
	}

	// --------------------------------------------------------------------------------------------- hover --

	private static final class Ease {
		float v;
		long seen;
	}

	private static final Long2ObjectOpenHashMap<Ease> EASE = new Long2ObjectOpenHashMap<>();

	/**
	 * Vanilla only says "hovered or not". To let the highlight fade in and out, the last state is remembered per place on screen: a widget
	 * that was drawn there a moment ago moves on from where it was, anything else starts at its target.
	 */
	private static float hover(int x, int y, int w, int h, boolean on) {
		long key = ((long) (x & 0xFFFF) << 48) | ((long) (y & 0xFFFF) << 32) | ((long) (w & 0xFFFF) << 16) | (h & 0xFFFF);
		long now = System.nanoTime();
		Ease e = EASE.get(key);
		float target = on ? 1f : 0f;
		if (e == null) {
			if (EASE.size() > 600) EASE.clear();
			e = new Ease();
			e.v = target;
			EASE.put(key, e);
		} else {
			float dt = (now - e.seen) / 1_000_000_000f;
			if (dt > 0.3f) e.v = target; // not drawn for a while: another widget, or the same one after scrolling
			else e.v += (target - e.v) * Math.min(1f, dt * 14f);
		}
		e.seen = now;
		return e.v;
	}
}
