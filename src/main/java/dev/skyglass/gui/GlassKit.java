package dev.skyglass.gui;

import dev.skyglass.config.GlassConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The few glass pieces the inventory, the hotbar and the tooltips are built from (all follow the Look settings). */
public final class GlassKit {
	private GlassKit() {
	}

	/** A rounded frosted-glass card: soft shadow, light-to-tint body, sheen on top, an accent-tinted rim and a bright top edge (in the theme's look). */
	public static void pane(GuiGraphicsExtractor g, int x, int y, int w, int h, int r) {
		if (Theme.shaped()) { // SkySupra and Cupertino: their own shapes
			Theme.surface(g, x, y, w, h, Math.max(2, Math.min(r, Math.min(w, h) / 2)), 1f, false);
			return;
		}
		Glass.begin();
		try {
			GlassConfig cfg = GlassConfig.get();
			r = Math.max(2, Math.min(r, Math.min(w, h) / 2));
			int a = Math.round(255 * Math.min(0.92f, 0.22f + cfg.glassOpacity * 0.75f));
			Glass.shadow(g, x, y, w, h, r, 4, 40);
			Glass.round(g, x, y, w, h, r, Glass.argb(a, Glass.lighten(cfg.tint, 0.16f)), Glass.argb(a, cfg.tint));
			Glass.round(g, x + 1, y + 1, w - 2, Math.max(4, Math.min(h * 2 / 5, 30)), Math.max(1, r - 1), 0x30FFFFFF, 0x04FFFFFF);
			Glass.outline(g, x, y, w, h, r, Glass.argb(0xB0, Glass.lerp(0xFFFFFF, cfg.accent, 0.45f)));
			Glass.outline(g, x + 1, y + 1, w - 2, h - 2, Math.max(1, r - 1), 0x1CFFFFFF);
			if (w > r * 2 + 4) Glass.rect(g, x + r, y + 1, x + w - r, y + 2, 0x70FFFFFF);
		} finally {
			Glass.end(g);
		}
	}

	/** A recessed rounded tile (an item slot, the player view): darker than the glass around it, with a faint rim. */
	public static void tile(GuiGraphicsExtractor g, int x, int y, int w, int h, int r) {
		Glass.begin();
		try {
			int tint = Theme.tint();
			Glass.round(g, x, y, w, h, r, Glass.argb(0x66, Glass.lerp(tint, 0x000000, 0.55f)), Glass.argb(0x50, Glass.lerp(tint, 0x000000, 0.35f)));
			Glass.outline(g, x, y, w, h, r, 0x2CFFFFFF);
		} finally {
			Glass.end(g);
		}
	}

	/** A status bar: a glass track (the empty part) with a light, glossy fill that covers {@code frac} of it. */
	/** An upright glass bar that fills from the bottom (the small defense / vitality bars beside the hotbar). */
	public static void vbar(GuiGraphicsExtractor g, int x, int y, int w, int h, float frac, int rgb) {
		Glass.begin();
		try {
			GlassConfig cfg = GlassConfig.get();
			int r = Math.max(2, Math.min(w / 2 + 1, cfg.cornerRadius));
			Glass.shadow(g, x, y, w, h, r, 2, 34);
			int a = Math.round(255 * Math.min(0.92f, 0.30f + Theme.opacity() * 0.8f));
			Glass.round(g, x, y, w, h, r, Glass.argb(a, Glass.lerp(Theme.tint(), 0x000000, 0.25f)), Glass.argb(a, Glass.lerp(Theme.tint(), 0x000000, 0.45f)));
			int iw = w - 2;
			int ih = h - 2;
			int fh = Math.round(ih * Math.max(0f, Math.min(1f, frac)));
			if (fh > 0) {
				fh = Math.max(fh, Math.min(ih, 3));
				Glass.round(g, x + 1, y + 1 + ih - fh, iw, fh, Math.max(1, Math.min(r - 1, Math.min(iw / 2, fh / 2))), Glass.argb(0xF0, Glass.lighten(rgb, 0.3f)), Glass.argb(0xF0, rgb));
			}
			Glass.outline(g, x, y, w, h, r, Glass.argb(0xA0, Glass.lerp(0xFFFFFF, rgb, 0.4f)));
		} finally {
			Glass.end(g);
		}
	}

	public static void bar(GuiGraphicsExtractor g, int x, int y, int w, int h, float frac, int rgb) {
		Glass.begin();
		try {
			GlassConfig cfg = GlassConfig.get();
			int r = Math.max(2, Math.min(h / 2, cfg.cornerRadius));
			Glass.shadow(g, x, y, w, h, r, 2, 34);
			int a = Math.round(255 * Math.min(0.92f, 0.30f + Theme.opacity() * 0.8f));
			Glass.round(g, x, y, w, h, r, Glass.argb(a, Glass.lerp(Theme.tint(), 0x000000, 0.25f)), Glass.argb(a, Glass.lerp(Theme.tint(), 0x000000, 0.45f)));
			int iw = w - 2;
			int ih = h - 2;
			int fw = Math.round(iw * Math.max(0f, Math.min(1f, frac)));
			if (fw > 0) {
				fw = Math.max(fw, Math.min(iw, 3));
				int fr = Math.max(1, Math.min(r - 1, Math.min(ih / 2, fw / 2)));
				Glass.round(g, x + 1, y + 1, fw, ih, fr, Glass.argb(0xF0, Glass.lighten(rgb, 0.3f)), Glass.argb(0xF0, rgb));
				if (Theme.sheen() && fw > 4 && ih > 4) Glass.round(g, x + 2, y + 2, fw - 2, Math.max(2, ih / 2 - 1), Math.max(1, fr - 1), 0x66FFFFFF, 0x0CFFFFFF);
			}
			Glass.outline(g, x, y, w, h, r, Glass.argb(0xA0, Glass.lerp(0xFFFFFF, rgb, 0.4f)));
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

	/**
	 * An item tooltip in the theme's look, its border in the item's rarity colour (or a light accent rim without one):
	 * <ul>
	 * <li>Glassy - rounded frosted glass in the tint: see-through at the edges of what lies behind, a sheen on top, a soft shadow, the
	 * rarity washed in at the top - dense enough that the lore reads on any background.</li>
	 * <li>SkySupra - night blue, the gold frame with its star, the rarity as a line inside the frame.</li>
	 * </ul>
	 */
	public static void tooltip(GuiGraphicsExtractor g, int x, int y, int w, int h, int rarityRgb) {
		Glass.begin();
		try {
			GlassConfig cfg = GlassConfig.get();
			int rim = rarityRgb >= 0 ? rarityRgb : Glass.lerp(0xFFFFFF, cfg.accent, 0.5f);
			int tint = Theme.tint();
			int r = Math.max(4, Math.min(cfg.cornerRadius, 8));
			switch (Theme.cur()) {
				case SUPRA -> { // night blue, the gold frame with its star, the rarity as a line inside the frame
					Glass.shadow(g, x, y, w, h, r, 4, 56);
					Theme.supraBody(g, x, y, w, h, r, 1f);
					Theme.ornateFrame(g, x, y, w, h, r, 1f, true);
					if (rarityRgb >= 0) Glass.outline(g, x + 3, y + 3, w - 6, h - 6, Math.max(1, r - 3), Glass.argb(0x90, rarityRgb));
				}
				case CUPERTINO -> { // a plain dark tooltip; its hairline takes the rarity colour
					Glass.shadow(g, x, y, w, h, r, 4, 60);
					Glass.round(g, x, y, w, h, r, Glass.argb(0xF4, Glass.lighten(Theme.MATERIAL, 0.04f)), Glass.argb(0xF6, Theme.MATERIAL));
					Glass.outline(g, x, y, w, h, r, rarityRgb >= 0 ? Glass.argb(0xA0, rarityRgb) : Theme.HAIRLINE);
				}
				default -> { // Glassy: frosted glass in the tint, the lore still reads on anything
					Glass.shadow(g, x, y, w, h, r, 4, 56);
					Glass.round(g, x, y, w, h, r, Glass.argb(0xD2, Glass.lerp(Glass.lighten(tint, 0.10f), 0x000000, 0.18f)), Glass.argb(0xE4, Glass.lerp(tint, 0x000000, 0.42f)));
					Glass.round(g, x + 1, y + 1, w - 2, Math.max(6, Math.min(h * 2 / 5, 22)), Math.max(1, r - 1), 0x2AFFFFFF, 0x02FFFFFF); // the frosted sheen
					if (rarityRgb >= 0) Glass.round(g, x + 1, y + 1, w - 2, 14, Math.max(1, r - 1), Glass.argb(0x38, rim), Glass.argb(0x00, rim)); // the rarity washed in at the top
					Glass.outline(g, x, y, w, h, r, Glass.argb(rarityRgb >= 0 ? 0xE6 : 0xA0, rim));
					Glass.outline(g, x + 1, y + 1, w - 2, h - 2, Math.max(1, r - 1), 0x22FFFFFF);
					if (w > r * 2 + 4) Glass.rect(g, x + r, y + 1, x + w - r, y + 2, 0x60FFFFFF); // the bright top edge of the glass
				}
			}
		} finally {
			Glass.end(g);
		}
	}
}
