package dev.skyglass.chat;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The Tab suggestion list and the command usage lines of the chat, drawn like the glass chat itself (19.12.2026, asked for: "pass die
 * command suggestion an unseren chat stil an"): a dark glass panel with the accent edge, the selected row as an accent pill with a
 * small bar in front, the part you typed lit in the accent colour, and a slim scroll bar instead of Minecraft's dotted lines. Only on the
 * chat screen and only while the glass chat is on; everywhere else (command blocks, classic chat) Minecraft draws its own.
 */
public final class SuggestStyle {
	private SuggestStyle() {
	}

	/** Set by the mixin for each frame of a CommandSuggestions: true while it belongs to the chat screen and the glass chat is on. */
	public static boolean on;

	private static Object lastList;
	private static long openAt;
	/** What the selected row's pill currently is (eased toward the selected row). */
	private static float pillY = -1;
	private static String typed = "";

	public static final int ROW = 12;
	private static final int PAD = 3;

	/**
	 * Moves the list (its rectangle, so clicks and the mouse follow) to the chat's margins (19.12.2026, asked for: the same distance from
	 * the corner): its glass starts where the chat's glass starts, or further right under the word it completes, and ends as far above the
	 * input bar as the chat's glass does.
	 */
	public static void place(net.minecraft.client.renderer.Rect2i rect) {
		int[] at = GlassChat.aboveBar();
		if (at == null) return;
		rect.setX(Math.max(rect.getX(), at[0] + PAD));
		rect.setY(at[1] - PAD - rect.getHeight());
	}

	/** How far the usage lines move so that their glass keeps the chat's margins: {dx, dy}. */
	public static int[] usageShift(int x0, int y1) {
		int[] at = GlassChat.aboveBar();
		if (at == null) return new int[] {0, 0};
		return new int[] {Math.max(0, at[0] + 2 - x0), at[1] - 1 - y1};
	}

	/** The panel of the suggestion list; called before Minecraft draws the list (its fills are dropped, its text restyled). */
	public static void list(GuiGraphicsExtractor g, Object list, int x, int y, int w, int h, int offset, int current, int total, int visible, String typedNow) {
		if (list != lastList) {
			lastList = list;
			openAt = System.currentTimeMillis();
			pillY = -1;
		}
		typed = typedNow == null ? "" : typedNow.toLowerCase(Locale.ROOT);
		float open = fade();
		int accent = GlassConfig.get().accent;
		// the panel is back (19.12.2026: without it the chat behind shone through the rows): a dark ground first, so that the rows read over
		// the chat's text, then the glass with the accent edge
		int pw = w + PAD * 2 + (total > visible ? 4 : 0), ph = h + PAD * 2;
		Glass.round(g, x - PAD, y - PAD, pw, ph, 5, Glass.mulAlpha(0xD0101419, open));
		Glass.surface(g, x - PAD, y - PAD, pw, ph, 5, open, Glass.argb(0x90, accent));
		int row = current - offset;
		if (row >= 0 && row < visible) {
			float target = y + row * ROW;
			pillY = pillY < 0 ? target : pillY + (target - pillY) * 0.45f;
			int py = Math.round(pillY);
			Glass.round(g, x - 1, py, w + 2, ROW, 3, Glass.mulAlpha(Glass.argb(0x58, accent), open), Glass.mulAlpha(Glass.argb(0x30, accent), open));
			Glass.round(g, x - 1, py + 2, 2, ROW - 4, 1, Glass.mulAlpha(Glass.argb(0xFF, accent), open));
		}
		if (total > visible) {
			int tx = x + w + PAD;
			Glass.round(g, tx, y, 2, h, 1, Glass.mulAlpha(0x40FFFFFF, open));
			int th = Math.max(6, h * visible / total);
			int ty = y + (h - th) * offset / Math.max(1, total - visible);
			Glass.round(g, tx, ty, 2, th, 1, Glass.mulAlpha(Glass.argb(0xE0, accent), open));
		}
	}

	/** One row's text: Minecraft's yellow (-256) marks the selected row. The typed part is lit in the accent colour. */
	public static void row(GuiGraphicsExtractor g, Font font, String text, int x, int y, int vanillaColor) {
		float open = fade();
		boolean selected = vanillaColor == -256;
		int accent = 0xFF000000 | Glass.lighten(GlassConfig.get().accent, 0.25f);
		int base = Glass.mulAlpha(selected ? 0xFFFFFFFF : 0xFFC9D4E4, open);
		int at = typed.isEmpty() ? -1 : text.toLowerCase(Locale.ROOT).indexOf(typed);
		x += 3; // room for the selection bar
		if (at < 0) {
			Glass.text(g, font, text, x, y, base);
			return;
		}
		String a = text.substring(0, at), b = text.substring(at, at + typed.length()), c = text.substring(at + typed.length());
		Glass.text(g, font, a, x, y, base);
		x += font.width(a);
		Glass.text(g, font, b, x, y, Glass.mulAlpha(accent, open));
		x += font.width(b);
		Glass.text(g, font, c, x, y, base);
	}

	/** The usage lines ("/warp <destination>") as one glass panel; Minecraft's line fills are dropped. */
	public static void usage(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
		Glass.round(g, x0 - 2, y0 - 1, x1 - x0 + 4, y1 - y0 + 2, 5, 0xD0101419);
		Glass.surface(g, x0 - 2, y0 - 1, x1 - x0 + 4, y1 - y0 + 2, 5, 1f, Glass.argb(0x70, GlassConfig.get().accent));
	}

	private static float fade() {
		return dev.skyglass.gui.Anim.easeOut((System.currentTimeMillis() - openAt) / 160f);
	}
}
