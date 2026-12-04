package dev.skyglass.overlay;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Theme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/**
 * The finer glass of the storage, wardrobe and equipment overlays (4.29; 4.33: the player's own glass). The window is the same glass
 * as every card of SkyGlass - the player's tint and density from {@link Theme} - only a little darker and denser, so items read well:
 * black and see-through, never coloured on its own. The one colour is the player's accent (the frame of what is chosen or under the
 * mouse, the search field, the scroll bar). A header with the picture in a glass chip, quiet cards with a light edge on top, slots set
 * into the glass, round buttons. Everything goes through {@link Glass}, so a card is still one element for the game.
 */
public final class OverlayStyle {
	private OverlayStyle() {
	}

	/** Height of the header. */
	public static final int HEAD = 33;

	private static int accent() {
		return GlassConfig.get().accent & 0xFFFFFF;
	}

	/** Behind the window: the world dimmed, black. */
	static void backdrop(GuiGraphicsExtractor g, float fade) {
		g.fillGradient(0, 0, g.guiWidth(), g.guiHeight(), Glass.argb(Math.round(105 * fade), 0x000000), Glass.argb(Math.round(150 * fade), 0x000000));
	}

	/** The window of an overlay: the player's glass, a shade darker and denser. */
	public static void window(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		int r = Math.max(10, GlassConfig.get().cornerRadius + 4);
		int tint = Glass.lerp(0xFF000000 | Theme.tint(), 0xFF000000, 0.55f) & 0xFFFFFF;
		int alpha = Math.round(255 * Math.min(0.94f, Theme.opacity() * 0.75f + 0.25f));
		Glass.begin();
		try {
			Glass.shadow(g, x, y + 3, w, h, r, 10, 0xA0);
			Glass.round(g, x, y, w, h, r, Glass.argb(alpha, Glass.lighten(tint, 0.05f)), Glass.argb(alpha, tint));
			Glass.round(g, x + 1, y + 1, w - 2, Math.min(h - 2, 46), r - 1, 0x16FFFFFF, 0x00FFFFFF); // the frost on top
			Glass.outline(g, x, y, w, h, r, 0x2CFFFFFF);
			Glass.sheenLine(g, x, y, w, r, 0x58FFFFFF);
		} finally {
			Glass.end(g);
		}
	}

	/** The header: the picture in a glass chip, the title, a quiet line under it, a hairline to the content. */
	static void header(GuiGraphicsExtractor g, Font font, int x, int y, int w, ItemStack icon, String title, String sub) {
		if (Fx.light()) Fx.sprite(g, Fx.GLOW, x + 20, y + 17, 46, accent(), 0.12f);
		Glass.begin();
		try {
			Glass.round(g, x + 8, y + 6, 22, 22, 7, 0x26FFFFFF, 0x0CFFFFFF);
			Glass.outline(g, x + 8, y + 6, 22, 22, 7, 0x30FFFFFF);
			float line = Math.max(0.5f, Glass.hp() * 2);
			Glass.shape(g, x + 10, y + HEAD - 2, w - 20, line, 0f, Glass.across(x + 10, x + w - 10, 0x00FFFFFF, 0x34FFFFFF, 0x00FFFFFF), x + w / 2f);
		} finally {
			Glass.end(g);
		}
		if (icon != null && !icon.isEmpty()) g.item(icon, x + 11, y + 9);
		int max = Math.max(40, w - 48);
		g.pose().pushMatrix();
		g.pose().translate(x + 36, y + 7);
		g.pose().scale(1.15f, 1.15f);
		g.text(font, Glass.ellipsize(font, title, Math.round(max / 1.15f)), 0, 0, 0xFFFFFFFF, true);
		g.pose().popMatrix();
		if (sub != null && !sub.isEmpty()) g.text(font, Glass.ellipsize(font, sub, max), x + 36, y + 19, 0xB0C9D3E3, false);
	}

	/** A card inside the window; {@code selected}: framed in {@code color} (0: the accent). */
	public static void card(GuiGraphicsExtractor g, int x, int y, int w, int h, float hover, boolean selected, int color) {
		int r = Math.max(7, GlassConfig.get().cornerRadius);
		int mark = (color != 0 ? color : GlassConfig.get().accent) & 0xFFFFFF;
		Glass.begin();
		try {
			Glass.round(g, x, y, w, h, r, Glass.lerp(0x1CFFFFFF, 0x2CFFFFFF, hover), Glass.lerp(0x0AFFFFFF, 0x16FFFFFF, hover));
			if (selected) {
				Glass.round(g, x + 1, y + 1, w - 2, Math.min(h - 2, 15), r - 1, Glass.argb(0x38, mark), Glass.argb(0, mark));
				Glass.outline(g, x, y, w, h, r, Glass.argb(0xE8, mark));
			} else Glass.outline(g, x, y, w, h, r, Glass.lerp(0x24FFFFFF, Glass.argb(0xC0, accent()), hover));
			Glass.sheenLine(g, x, y, w, r, Glass.argb(Math.round(0x38 + 0x30 * hover), 0xFFFFFF));
		} finally {
			Glass.end(g);
		}
	}

	/** A slot set into the glass: black and see-through, a fine edge, lit while the mouse is on it. */
	public static void slot(GuiGraphicsExtractor g, int x, int y, int w, int h, float hover) {
		int r = Math.max(3, Math.min(6, Math.min(w, h) / 4));
		Glass.begin();
		try {
			Glass.round(g, x, y, w, h, r, Glass.lerp(0x58000000, 0x40FFFFFF, hover * 0.6f), Glass.lerp(0x34000000, 0x2CFFFFFF, hover * 0.6f));
			Glass.outline(g, x, y, w, h, r, Glass.lerp(0x14FFFFFF, Glass.argb(0xD0, accent()), hover));
		} finally {
			Glass.end(g);
		}
	}

	/** A round button; {@code active}: filled with the accent. */
	public static void button(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, String label, boolean active, float hover) {
		int accent = accent();
		int r = h / 2;
		Glass.begin();
		try {
			if (active) Glass.round(g, x, y, w, h, r, Glass.argb(0xD0, Glass.lighten(accent, 0.12f)), Glass.argb(0xA8, accent));
			else Glass.round(g, x, y, w, h, r, Glass.lerp(0x2CFFFFFF, 0x48FFFFFF, hover), Glass.lerp(0x10FFFFFF, 0x22FFFFFF, hover));
			Glass.outline(g, x, y, w, h, r, active ? Glass.argb(0xE0, Glass.lighten(accent, 0.3f)) : Glass.lerp(0x34FFFFFF, Glass.argb(0xB0, accent), hover));
			Glass.sheenLine(g, x, y, w, r, 0x34FFFFFF);
		} finally {
			Glass.end(g);
		}
		if (label != null && !label.isEmpty()) g.text(font, label, x + (w - font.width(label)) / 2, y + (h - 8) / 2, 0xFFFFFFFF, true);
	}

	/** The search field with its magnifier; text and cursor are the caller's, from {@code x + 17}. */
	public static void field(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean focused, float hover) {
		int r = h / 2;
		Glass.begin();
		try {
			Glass.round(g, x, y, w, h, r, Glass.lerp(0x60000000, 0x30FFFFFF, hover * 0.4f), Glass.lerp(0x40000000, 0x1CFFFFFF, hover * 0.4f));
			Glass.outline(g, x, y, w, h, r, focused ? Glass.argb(0xE8, accent()) : Glass.lerp(0x30FFFFFF, Glass.argb(0x90, accent()), hover));
			float cx = x + 8.5f, cy = y + h / 2f - 0.8f;
			int ink = focused ? 0xF0FFFFFF : 0xB0C9D3E3;
			Glass.ring(g, cx, cy, 2.1f, 3.1f, ink);
			Glass.quad(g, cx + 1.5f, cy + 2.4f, ink, cx + 2.4f, cy + 1.5f, ink, cx + 5f, cy + 4.1f, ink, cx + 4.1f, cy + 5f, ink);
		} finally {
			Glass.end(g);
		}
	}

	/** The scroll bar: a faint track and the thumb in the accent. */
	public static void scrollbar(GuiGraphicsExtractor g, int x, int y, int h, int thumbY, int thumbH) {
		Glass.begin();
		try {
			Glass.round(g, x, y, 3, h, 1, 0x14FFFFFF);
			Glass.round(g, x, thumbY, 3, thumbH, 1, Glass.argb(0xC0, accent()));
		} finally {
			Glass.end(g);
		}
	}
}
