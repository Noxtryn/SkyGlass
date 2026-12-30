package dev.skyglass.settings;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/**
 * An app of the settings' home screen (2.4, docs/SETTINGS-DASHBOARD.md): a name, its icon and the pages it holds - more than one are
 * switched with a segmented control at the top of the app. The Profiles app has no pages: the settings screen draws its own view.
 */
public final class App {
	/** Every symbol (tools/icons/symbols.py): white on nothing, 8 columns; it gets its colour here. */
	private static final dev.skyglass.gui.SheetBatch.Builder SYMBOLS = new dev.skyglass.gui.SheetBatch.Builder(Identifier.fromNamespaceAndPath("skyglass", "textures/gui/symbols.png"));
	private static final int COLS = 8, ROWS = 7;

	// the cells of the sheet, in the order of tools/icons/symbols.py
	static final int GENERAL = 0, LOOK = 1, SCREEN = 2, CHAT = 3, ITEMS = 4, TRAVEL = 5, MONEY = 6, PROFILES = 7, MINING = 8, COMBAT = 9,
			FISHING = 10, FARMING = 11, FORAGING = 12, DESERT = 13, END = 14, DUNGEONS = 15, EVENTS = 16, PACK = 17, ABOUT = 18, EXTRA = 19,
			AI = 20, SKYATTRIBUTE = 21, SKYFORGE = 22, ROLES = 23, CHROMA = 24, BESTIARY = 25;
	public static final int WAYPOINTS = 26, ROUTE = 27;
	static final int VISUALS = 28, CRIMSON = 29;
	static final int NOTIFICATIONS = 30, SPIDER = 31, GIF_HUD = 32;
	/** The markets' symbols and those of Diana's pages begin here. */
	public static final int MARKET = 35, DIANA = 51;
	/** The colour of each symbol where it stands alone. */
	private static final int[] COLORS = {0xAEB6C4, 0x7DA2FF, 0xC48BFF, 0x5FE08A, 0xFFA94D, 0x5DB8FF, 0xFF7DB0, 0x9C98FF, 0x4FE0C4, 0xFF7A6E, 0x5AD8F0, 0xFFD54F, 0x7FDD74, 0xF5BE82, 0xB394FF, 0xC3C8D3,
			0xFFC044, 0x66E3EA, 0xA9BBD6, 0xAEB6C4, 0xB49AFF, 0xC38BFF, 0xFF9D5C, 0xFF8FC8, 0xA99BFF, 0xFF9080, 0x5DB8FF, 0x6FD3FF, 0x8FB2FF, 0xFF7F5C, 0xFF7468, 0xD08BFF, 0xFF8FC4, 0xFF8FC4, 0x5FDCC0,
			0xFFA94D, 0x5AD8F0, 0xFF7A6E, 0x5DB8FF, 0xFF7DB0, 0x7FDD74, 0xFFB45E, 0xAEB6C4, 0xFFC95A, 0x5AD8F0, 0xFF7A6E, 0x7FDD74, 0xC48BFF, 0x5AD8F0, 0xFFB45E, 0xFF7A6E,
			0x75E3C6, 0xCA9EFF, 0xFFDA76, 0x8DCBFF, 0xFF998B};

	public final String title;
	public final int icon;
	/** The app's colour (its icon's): the accent of its header. */
	public final int color;
	public final List<Page> pages;

	App(String title, int icon, int color, List<Page> pages) {
		this.title = title;
		this.icon = icon;
		this.color = color;
		this.pages = List.copyOf(pages);
	}

	/** The Profiles app: its own view, no pages. */
	public boolean profiles() {
		return icon == PROFILES;
	}

	/** An island or skill app whose main switch is off (its icon is pale and says "Off"). */
	public boolean off() {
		if (pages.isEmpty()) return false;
		Opt m = pages.get(0).master();
		return m != null && !m.on();
	}

	/** Whether this app holds the page (or a sub page of it). */
	public boolean holds(Page p) {
		while (p != null && p.parent() != null) p = p.parent();
		return pages.contains(p);
	}

	/** The symbol in a colour of your own, {@code size} GUI pixels square. */
	public static void glyph(GuiGraphicsExtractor g, int icon, float x, float y, float size, int argb) {
		float u = icon % COLS / (float) COLS, v = icon / COLS / (float) ROWS;
		SYMBOLS.clear();
		SYMBOLS.add(x, y, size, size, u, v, u + 1f / COLS, v + 1f / ROWS, argb);
		SYMBOLS.submit(g);
	}

	/** The symbol in its own colour; of {@code argb} only how much of it shows. */
	public static void draw(GuiGraphicsExtractor g, int icon, float x, float y, float size, int argb) {
		glyph(g, icon, x, y, size, argb & 0xFF000000 | COLORS[icon]);
	}

	/** A section of the home screen: a small heading over a row of apps. */
	public record Section(String title, List<App> apps) {
	}
}
