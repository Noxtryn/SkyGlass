package dev.skyglass.overlay;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Theme;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Ui;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/**
 * The finer glass of the storage, wardrobe and equipment overlays (4.29; 4.33: the player's own glass). The window is the same glass
 * as every card of SkyGlass - the player's tint and density from {@link Theme} - only a little darker and denser, so items read well:
 * black and see-through, never coloured on its own. The one colour is the player's accent (the frame of what is chosen or under the
 * mouse, the search field, the scroll bar). A header with the picture in a glass chip over the cards' own scale line, quiet cards with a
 * light edge, slots set into the glass. In Classic (6.12.2026) the same places as the game's own menus have them: grey boxes, slots with
 * their shadow, grey buttons. Everything goes through {@link Glass}, so a card is still one element for the game.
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
		if (Theme.classic()) {
			Glass.window(g, x, y, w, h);
			return;
		}
		int tint = Glass.lerp(0xFF000000 | Theme.tint(), 0xFF000000, 0.5f) & 0xFFFFFF;
		Glass.glass(g, x, y, w, h, Ui.R_WINDOW, 1f, 0, Math.min(0.94f, Theme.opacity() * 0.75f + 0.25f), Glass.lighten(tint, 0.06f), tint);
	}

	/** The header: the picture in a glass chip, the title, a quiet line under it, the scale to the content (Classic: a grey line). */
	static void header(GuiGraphicsExtractor g, Font font, int x, int y, int w, ItemStack icon, String title, String sub) {
		boolean classic = Theme.classic();
		Glass.begin();
		try {
			if (classic) Glass.rect(g, x + 8, y + HEAD - 2, x + w - 8, y + HEAD - 1, 0xFF4E4E4E);
			else {
				Glass.round(g, x + 8, y + 5, 22, 22, Ui.R_CONTROL, 0x20FFFFFF, 0x0AFFFFFF);
				Glass.stroke(g, x + 8, y + 5, 22, 22, Ui.R_CONTROL, 1f, (px, py) -> 0x34FFFFFF);
				Glass.scale(g, x + 10, y + HEAD - 3, w - 20, accent(), 1f);
			}
		} finally {
			Glass.end(g);
		}
		if (icon != null && !icon.isEmpty()) g.item(icon, x + 11, y + 8);
		int max = Math.max(40, w - 48);
		float big = classic ? 1f : 1.15f; // the game's letters only at whole sizes
		g.pose().pushMatrix();
		g.pose().translate(x + 36, y + 7);
		g.pose().scale(big, big);
		g.text(font, Glass.ellipsize(font, title, Math.round(max / big)), 0, 0, 0xFFFFFFFF, true);
		g.pose().popMatrix();
		if (sub != null && !sub.isEmpty()) g.text(font, Glass.ellipsize(font, sub, max), x + 36, y + 19, classic ? Theme.C_DIM : 0xB0C9D3E3, classic);
	}

	/** A card inside the window; {@code selected}: framed in {@code color} (0: the accent). */
	public static void card(GuiGraphicsExtractor g, int x, int y, int w, int h, float hover, boolean selected, int color) {
		int r = Ui.R_GROUP;
		int mark = (color != 0 ? color : GlassConfig.get().accent) & 0xFFFFFF;
		if (Theme.classic()) {
			Glass.plainCard(g, x, y, w, h, hover, selected, mark);
			return;
		}
		Glass.begin();
		try {
			Glass.round(g, x, y, w, h, r, Glass.lerp(0x16FFFFFF, 0x26FFFFFF, hover), Glass.lerp(0x08FFFFFF, 0x12FFFFFF, hover));
			if (selected) {
				Glass.round(g, x + 1, y + 1, w - 2, Math.min(h - 2, 15), r - 1, Glass.argb(0x38, mark), Glass.argb(0, mark));
				Glass.outline(g, x, y, w, h, r, Glass.argb(0xE8, mark));
			} else {
				int edge = Glass.lerp(0x30FFFFFF, Glass.argb(0xD0, accent()), hover);
				Glass.stroke(g, x, y, w, h, r, 1f, (px, py) -> edge);
			}
			Glass.sheenLine(g, x, y, w, r, Glass.argb(Math.round(0x28 + 0x30 * hover), 0xFFFFFF));
		} finally {
			Glass.end(g);
		}
	}

	/** A slot set into the glass: black and see-through, a fine edge, lit while the mouse is on it. */
	public static void slot(GuiGraphicsExtractor g, int x, int y, int w, int h, float hover) {
		if (Theme.classic()) {
			Glass.plainSlot(g, x, y, w, h, hover);
			return;
		}
		int r = Math.max(2, Math.min(4, Math.min(w, h) / 4));
		Glass.begin();
		try {
			Glass.round(g, x, y, w, h, r, Glass.lerp(0x60000000, 0x40FFFFFF, hover * 0.6f), Glass.lerp(0x3A000000, 0x2CFFFFFF, hover * 0.6f));
			int edge = Glass.lerp(0x20FFFFFF, Glass.argb(0xE0, accent()), hover);
			Glass.stroke(g, x, y, w, h, r, 1f, (px, py) -> edge);
		} finally {
			Glass.end(g);
		}
	}

	/** A button; {@code active}: filled with the accent (Classic: pressed in, its words yellow). */
	public static void button(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, String label, boolean active, float hover) {
		boolean classic = Theme.classic();
		Glass.begin();
		try {
			if (classic) Controls.key(g, x, y, w, h, hover, active, 1f);
			else if (active) {
				int accent = accent(), edge = Glass.argb(0xE0, Glass.lighten(accent, 0.4f));
				Glass.round(g, x, y, w, h, Ui.R_CONTROL, Glass.argb(0xD8, Glass.lighten(accent, 0.06f)), Glass.argb(0xC0, accent));
				Glass.stroke(g, x, y, w, h, Ui.R_CONTROL, 1f, (px, py) -> edge);
			} else {
				int edge = Glass.lerp(0x2CFFFFFF, Glass.argb(0xC0, accent()), hover);
				Glass.round(g, x, y, w, h, Ui.R_CONTROL, Glass.lerp(0x16FFFFFF, 0x28FFFFFF, hover));
				Glass.stroke(g, x, y, w, h, Ui.R_CONTROL, 1f, (px, py) -> edge);
			}
		} finally {
			Glass.end(g);
		}
		int color = classic ? active ? Theme.C_VALUE : hover > 0.5f ? 0xFFFFFFA0 : 0xFFFFFFFF : 0xFFFFFFFF;
		if (label != null && !label.isEmpty()) g.text(font, label, x + (w - font.width(label)) / 2, y + (h - 8) / 2, color, true);
	}

	/** The search field with its magnifier; text and cursor are the caller's, from {@code x + 17}. */
	public static void field(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean focused, float hover) {
		Glass.begin();
		try {
			Controls.input(g, x, y, w, h, focused, hover, 1f);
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
			Glass.round(g, x, y, 3, h, 1, Theme.classic() ? 0xFF000000 : 0x14FFFFFF);
			Glass.round(g, x, thumbY, 3, thumbH, 1, Theme.classic() ? 0xFF9A9A9A : Glass.argb(0xC0, accent()));
		} finally {
			Glass.end(g);
		}
	}
}
