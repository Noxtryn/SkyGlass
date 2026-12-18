package dev.skyglass.gui;

import dev.skyglass.config.GlassConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The few glass pieces the inventory, the hotbar and the tooltips are built from (all follow the Look settings). */
public final class GlassKit {
	private GlassKit() {
	}

	/** A rounded frosted-glass card: soft shadow, light-to-tint body, a frosted sheen, a fine accent-tinted edge and the light on its top edge. */
	public static void pane(GuiGraphicsExtractor g, int x, int y, int w, int h, int r) {
		pane(g, x, y, w, h, r, 1f);
	}

	public static void pane(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, float fade) {
		int radius = Math.max(0, Math.min(r, Math.min(w, h) / 2));
		if (Theme.hud && !Theme.classic()) {
			Glass.glass(g, x, y, w, h, radius, fade, 0, Math.max(0.78f, Theme.opacity()),
					Glass.lerp(0xFF142031, 0xFF000000 | Theme.tint(), 0.28f) & 0xFFFFFF, 0x0B101B);
		} else Glass.surface(g, x, y, w, h, radius, fade, 0);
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
	 * A thick bar (health, mana, experience, fuel). Glassy (6.12.2026): a dark slot with the colour in it, a fine mark at every tenth and a
	 * bright line where the colour ends. Classic: the colour on grey in a black frame.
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
			int r = Math.max(2, Math.min(Math.min(h / 2, 4), GlassConfig.get().cornerRadius));
			float hp = Glass.hp();
			Glass.shadow(g, x, y + 1, w, h, r, 3, 50);
			int a = Math.round(255 * Theme.dense(Math.min(0.92f, 0.36f + Theme.opacity() * 0.7f)));
			Glass.round(g, x, y, w, h, r, Glass.argb(a, Glass.lerp(Theme.tint(), 0x000000, 0.45f)), Glass.argb(a, Glass.lerp(Theme.tint(), 0x000000, 0.2f)));
			float ix = x + 1.5f, iy = y + 1.5f, iw = w - 3f, ih = h - 3f, fw = iw * f, ir = Math.min(Math.max(0.5f, r - 1.5f), ih / 2);
			if (fw > 0.4f) {
				int top = Glass.argb(0xFF, Glass.lighten(rgb, 0.26f)), bottom = Glass.argb(0xFF, Glass.lerp(0xFF000000 | rgb, 0xFF000000, 0.16f) & 0xFFFFFF);
				Glass.shape(g, ix, iy, fw, ih, Math.min(ir, fw / 2), (px, py) -> Glass.lerp(top, bottom, (py - iy) / ih));
				if (f < 0.995f && fw > 2) line(g, ix + fw - 2 * hp, iy, 2 * hp, ih, Glass.argb(0xD0, Glass.lighten(rgb, 0.75f)));
			}
			if (w >= 60) for (int i = 1; i < 10; i++) line(g, ix + iw * i / 10f, iy, hp, ih, 0x5A000000);
			int dark = 0x80000000;
			Glass.stroke(g, x - hp, y - hp, w + 2 * hp, h + 2 * hp, r + hp, 1f, (px, py) -> dark);
			Glass.stroke(g, x, y, w, h, r, 1f, (px, py) -> Glass.argb(Math.round(0x58 - 0x30 * (py - y) / h), 0xFFFFFF));
		} finally {
			Glass.end(g);
		}
	}

	private static void line(GuiGraphicsExtractor g, float x, float y, float w, float h, int argb) {
		Glass.quad(g, x, y, argb, x, y + h, argb, x + w, y + h, argb, x + w, y, argb);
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

	/**
	 * An item tooltip: rounded frosted glass in the tint, its border in the item's rarity colour (or a light accent rim without one), a sheen
	 * on top, a soft shadow, and the same adjustable glass density as the rest of the interface.
	 */
	public static void tooltip(GuiGraphicsExtractor g, int x, int y, int w, int h, int rarityRgb) {
		Glass.begin();
		try {
			GlassConfig cfg = GlassConfig.get();
			int rim = rarityRgb >= 0 ? rarityRgb : Glass.lerp(0xFFFFFF, cfg.accent, 0.5f);
			int tint = Theme.tint();
			int r = Math.max(4, Math.min(cfg.cornerRadius, 8));
			float density = Theme.opacity();
			int fillAlpha = Math.round(255 * density);
			Glass.shadow(g, x, y, w, h, r, 6, Math.round(64 * density));
			Glass.round(g, x, y, w, h, r, Glass.argb(fillAlpha, Glass.lerp(Glass.lighten(tint, 0.10f), 0x000000, 0.18f)),
					Glass.argb(fillAlpha, Glass.lerp(tint, 0x000000, 0.42f)));
			Glass.round(g, x, y, w, Math.max(6, Math.min(h * 2 / 5, 22)), r, Glass.mulAlpha(0x26FFFFFF, density), 0x00FFFFFF);
			if (rarityRgb >= 0) Glass.round(g, x, y, w, Math.min(h, 16), r, Glass.argb(Math.round(0x34 * density), rim), Glass.argb(0, rim));
			Glass.outline(g, x, y, w, h, r, Glass.argb(rarityRgb >= 0 ? 0xE6 : 0xA0, rim));
			Glass.outline(g, x + 1, y + 1, w - 2, h - 2, Math.max(1, r - 1), 0x18FFFFFF);
			Glass.sheenLine(g, x, y, w, r, 0x90FFFFFF);
		} finally {
			Glass.end(g);
		}
	}
}
