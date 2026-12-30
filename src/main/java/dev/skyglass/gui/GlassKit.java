package dev.skyglass.gui;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.ui.Lux;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The few glass pieces the inventory, the hotbar and the tooltips are built from (all follow the Look settings). */
public final class GlassKit {
	public static final int SHEET_NOTE = 0xFFD5DBE5;
	private GlassKit() {
	}

	/**
	 * A card of the HUD (28.12.2026, asked for: all of the HUD in the style of the settings): the clear glass of {@link Glass#pane} with its white rim, as dense as the
	 * player's glass, and a breath of the light of what it is about.
	 */
	public static void pane(GuiGraphicsExtractor g, int x, int y, int w, int h, int r) {
		pane(g, x, y, w, h, r, 1f);
	}

	public static void pane(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, float fade) {
		pane(g, x, y, w, h, r, fade, -1);
	}

	/** The same in the light of what it is about (25.12.2026, asked for: {@link Lux#air}); {@code rgb} below 0: of the accent. */
	public static void pane(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, float fade, int rgb) {
		int radius = Math.max(0, Math.min(r, Math.min(w, h) / 2));
		if (Theme.classic()) {
			Glass.surface(g, x, y, w, h, radius, fade, 0);
			return;
		}
		Glass.begin();
		try {
			if (w <= 0 || h <= 0 || fade <= 0.002f) return;
			int curve = radius == 0 ? 0 : Math.min(Math.max(11, radius), Math.min(w, h) / 2);
			// A menu veils the whole screen. Keep that veil inside the HUD silhouette during play.
			if (Theme.hud || !Theme.soft()) {
				int top = Glass.mulAlpha(Theme.VEIL_TOP, fade), low = Glass.mulAlpha(Theme.VEIL_LOW, fade);
				Glass.kept(g, fade >= 1 ? new Veil(w, h, curve, Glass.hp()) : null, x, y, () ->
						Glass.shape(g, 0, 0, w, h, curve, (px, py) -> Glass.lerp(top, low, Math.clamp(py / h, 0f, 1f))));
			}
			Glass.pane(g, x, y, w, h, curve, fade, false, GlassConfig.get().blur);
			Lux.air(g, x, y, w, h, curve, rgb < 0 ? GlassConfig.get().accent : rgb, 0.36f, fade);
		} finally {
			Glass.end(g);
		}
	}

	private record Veil(int w, int h, int r, float pixel) {}

	private record Sheet(int w, int h, int r, int a, int top, int low, boolean light, float pixel) {
	}

	/**
	 * The ground of a menu and of the cards beside it (28.12.2026, asked for: all in the style of the settings): the colours and the rim of {@link Glass#pane}, as dense as
	 * the player's glass - the world behind a chest is not softened.
	 */
	public static void sheet(GuiGraphicsExtractor g, int x, int y, int w, int h, int r) {
		int radius = Math.max(0, Math.min(r, Math.min(w, h) / 2));
		if (Theme.classic()) {
			Glass.surface(g, x, y, w, h, radius, 1f, 0);
			return;
		}
		if (w <= 0 || h <= 0) return;
		Glass.begin();
		try {
			body(g, x, y, w, h, radius, 1f);
			Lux.drift(g, x, y, w, h, radius, GlassConfig.get().accent, 0.15f);
		} finally {
			Glass.end(g);
		}
	}

	/** The glass itself, lighter at the top, with its rim; kept as one mesh while it stands still. */
	private static void body(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, float fade) {
		if (w <= 0 || h <= 0 || fade <= 0.002f) return;
		// The world behind a container stays sharp. Keep the low end readable over snow.
		int alpha = Theme.paneAlpha(0xD4) + Math.round(84 * Math.max(0, 0.75f - Theme.opacity()));
		Sheet k = new Sheet(w, h, r, Math.round(alpha * Math.min(1f, fade)), Theme.body(0x3A4350), Theme.body(0x20262F), Tone.light(), Glass.hp());
		Glass.kept(g, fade >= 0.999f ? k : null, x, y, () -> {
			int top = Glass.argb(k.a, k.top), low = Glass.argb(Math.min(255, k.a + Math.round(12 * Math.min(1f, fade))), k.low);
			Glass.shape(g, 0, 0, w, h, r, (px, py) -> Glass.lerp(top, low, Math.max(0, Math.min(1, py / h))));
			Glass.stroke(g, 0, 0, w, h, r, 1f, (px, py) -> Glass.argb(Math.round((0x58 - 0x3C * Math.max(0, Math.min(1, py / h))) * Math.min(1f, fade)), 0xFFFFFF));
		});
	}

	/** A recessed rounded tile (an item slot, the player view): darker than the glass around it, with a faint rim. */
	public static void tile(GuiGraphicsExtractor g, int x, int y, int w, int h, int r) {
		if (Theme.classic() && !Theme.hud) {
			Glass.flat(g, x, y, w, h, r, Theme.F_CARD, 0, 1f);
			return;
		}
		Glass.begin();
		try {
			int tint = Theme.tint();
			Glass.round(g, x, y, w, h, r, Glass.argb(0x66, Glass.lerp(tint, 0x000000, 0.55f)), Glass.argb(0x50, Glass.lerp(tint, 0x000000, 0.35f)));
			Glass.outline(g, x, y, w, h, r, 0x2CFFFFFF);
		} finally {
			Glass.end(g);
		}
	}

	/**
	 * A thick bar (health, mana, experience, fuel). Glassy: a dark slot with a liquid in it (27.12.2026: no marks, no dark lines; {@link dev.skyglass.ui.Liquid}).
	 * Classic: the colour on grey in a black frame.
	 */
	public static void bar(GuiGraphicsExtractor g, int x, int y, int w, int h, float frac, int rgb) {
		float f = Math.max(0f, Math.min(1f, frac));
		Glass.begin();
		try {
			if (Theme.classic()) {
				Glass.rect(g, x, y, x + w, y + h, 0xFF000000);
				Glass.rect(g, x + 1, y + 1, x + w - 1, y + h - 1, 0xFF3A3A3A);
				int fw = Math.round((w - 2) * f);
				if (fw > 0) Glass.rect(g, x + 1, y + 1, x + 1 + fw, y + h - 1, 0xFF000000 | Theme.vivid(rgb));
				return;
			}
			float r = GlassConfig.get().cornerRadius <= 0 ? 0 : h / 2f, in = h >= 6 ? 1 : 0.5f;
			int a = Math.round(255 * Theme.dense(Math.min(0.86f, 0.3f + Theme.opacity() * 0.66f)));
			int top = Glass.argb(a, Glass.lerp(Theme.tint(), 0x000000, 0.4f)), bottom = Glass.argb(a, Glass.lerp(Theme.tint(), 0x000000, 0.12f));
			Glass.shape(g, x, y, w, h, r, (px, py) -> Glass.lerp(top, bottom, Math.max(0, Math.min(1, (py - y) / h))));
			dev.skyglass.ui.Liquid.fill(g, x + in, y + in, w - 2 * in, h - 2 * in, Math.max(0, r - in), f, rgb & 0xFFFFFF, 1f);
			Glass.stroke(g, x, y, w, h, r, 1f, (px, py) -> Glass.argb(Math.round(0x4C - 0x28 * (py - y) / h), 0xFFFFFF));
		} finally {
			Glass.end(g);
		}
	}

	/** The selection mark of the hotbar: a soft accent fill with a bright accent rim. */
	public static void ring(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int rgb) {
		Glass.begin();
		try {
			Glass.shadow(g, x, y, w, h, r, 3, 60);
			Glass.round(g, x, y, w, h, r, Glass.argb(0x55, rgb), Glass.argb(0x22, rgb));
			Glass.outline(g, x, y, w, h, r, Glass.argb(0xE6, Glass.lighten(rgb, 0.2f)));
			Glass.outline(g, x + 1, y + 1, w - 2, h - 2, Math.max(1, r - 1), Glass.argb(0x55, rgb));
		} finally {
			Glass.end(g);
		}
	}

	private record Box(int w, int h, int r, int rgb, int tint, float density, int accent, boolean flows, float pixel) {
	}

	/**
	 * An item tooltip (25.12.2026, asked for: modern, a joy to look at, then calmer and closer to Minecraft's own; docs/REDESIGN.md, "Licht"): nearly black
	 * glass with an edge in the item's rarity, and one breath of light in that colour where the item lies. Without a rarity the same, quieter and in the
	 * accent. It follows the mouse, so it is built once and only moved; with "Flowing light" the light wanders through it.
	 */
	public static void tooltip(GuiGraphicsExtractor g, int x, int y, int w, int h, int rarityRgb) {
		GlassConfig cfg = GlassConfig.get();
		Box k = new Box(w, h, Math.max(5, Math.min(cfg.cornerRadius + 1, 9)), rarityRgb, Theme.tint(), Theme.opacity(), cfg.accent & 0xFFFFFF, Lux.flows(), Glass.hp());
		Glass.begin();
		try {
			Glass.kept(g, k, x, y, () -> box(g, k));
			if (k.flows) Lux.flow(g, x, y, w, h, k.r, rarityRgb >= 0 ? rarityRgb : k.accent, rarityRgb >= 0 ? 0.24f : 0.15f);
		} finally {
			Glass.end(g);
		}
	}

	private static void box(GuiGraphicsExtractor g, Box k) {
		boolean item = k.rgb >= 0;
		int rgb = item ? k.rgb : k.accent, w = k.w, h = k.h, r = k.r;
		int dense = Math.round(255 * (0.66f + 0.34f * k.density)); // denser than a window: what lies under it must not mix with its words
		Glass.shadow(g, 0, 1, w, h, r, item ? 8 : 5, Math.round((item ? 110 : 76) * k.density));
		Lux.halo(g, 0, 0, w, h, r, item ? 7 : 5, rgb, item ? 0.12f : 0.05f);
		Glass.round(g, 0, 0, w, h, r, Glass.argb(dense, Glass.lerp(0xFF000000 | k.tint, 0xFF07080D, 0.52f)), Glass.argb(dense, Glass.lerp(0xFF000000 | k.tint, 0xFF050609, 0.74f)));
		float strong = (item ? 1 : 0.55f) * (k.flows ? 0.5f : 1); // the rest of it wanders
		Lux.spot(g, 0, 0, w, h, r, Math.min(21, w * 0.3f), Math.min(12, h * 0.2f), Math.max(36, Math.min(w * 0.8f, 150)), Math.max(18, Math.min(h * 1.3f, 56)), Lux.first(rgb), 0.20f * strong);
		int dark = 0x90000000;
		float hp = k.pixel;
		Glass.stroke(g, -hp, -hp, w + 2 * hp, h + 2 * hp, r + hp, 1f, (px, py) -> dark);
		Lux.rim(g, 0, 0, w, h, r, item ? 2f : 1f, rgb, item ? 0.86f : 0.6f, item ? 0.34f : 0.2f);
		Glass.stroke(g, 2 * hp, 2 * hp, w - 4 * hp, h - 4 * hp, r - 2 * hp, 1f, (px, py) -> Glass.argb(Math.round(0x46 * Math.max(0, 1 - py / 26f)), 0xFFFFFF)); // light on its upper edge
	}
}
