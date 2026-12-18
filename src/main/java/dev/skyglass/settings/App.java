package dev.skyglass.settings;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * An app of the settings' home screen (2.4, docs/SETTINGS-DASHBOARD.md): a name, its icon and the pages it holds - more than one are
 * switched with a segmented control at the top of the app. The Profiles app has no pages: the settings screen draws its own view.
 */
public final class App {
	/** The icon sheet (tools/icons/apps.html): 8 columns of 192 pixels, drawn smooth. */
	private static final Identifier SHEET = Identifier.fromNamespaceAndPath("skyglass", "textures/gui/apps.png");
	private static final Identifier BESTIARY_ICON = Identifier.fromNamespaceAndPath("skyglass", "textures/gui/bestiary.png");
	private static final Identifier WAYPOINT_ICON = Identifier.fromNamespaceAndPath("skyglass", "textures/gui/waypoints.png");
	private static final Identifier ROUTE_ICON = Identifier.fromNamespaceAndPath("skyglass", "textures/gui/route.png");
	private static final Identifier VISUALS_ICON = Identifier.fromNamespaceAndPath("skyglass", "textures/gui/visuals.png");
	private static final Identifier CRIMSON_ICON = Identifier.fromNamespaceAndPath("skyglass", "textures/gui/crimson-isle.png");
	private static final Identifier SPIDER_ICON = Identifier.fromNamespaceAndPath("skyglass", "textures/gui/spiders-den.png");
	private static final int CELL = 192, COLS = 8, SHEET_W = 1536, SHEET_H = 768;
	/** 6.12.2026: the same symbols in one colour, for Classic's sidebar (set=line): 8 columns of 48 pixels. */
	private static final Identifier LINES = Identifier.fromNamespaceAndPath("skyglass", "textures/gui/apps-line.png");

	// the cells of the sheet, in the order of tools/icons/apps.html
	static final int GENERAL = 0, LOOK = 1, SCREEN = 2, CHAT = 3, ITEMS = 4, TRAVEL = 5, MONEY = 6, PROFILES = 7, MINING = 8, COMBAT = 9,
			FISHING = 10, FARMING = 11, FORAGING = 12, DESERT = 13, END = 14, DUNGEONS = 15, EVENTS = 16, AETHERION = 17, ABOUT = 18, EXTRA = 19,
			AI = 20, SKYATTRIBUTE = 21, SKYFORGE = 22, ROLES = 23, CHROMA = 24, BESTIARY = 25;
	public static final int WAYPOINTS = 26, ROUTE = 27;
	static final int VISUALS = 28, CRIMSON = 29;
	/** 5.2: Notifications (a bell) - cell 25 of the sheet, the one after Chroma (25-29 above are textures of their own). */
	static final int NOTIFICATIONS = 30;
	private static final int NOTIFICATIONS_CELL = 25;
	/** 6.12.2026: the Spider's Den - a 1024 x 1024 texture of its own (tools/icons/apps.html, set=spider). */
	static final int SPIDER = 31;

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

	/** The app's symbol alone, in one colour, {@code size} GUI pixels square. */
	public static void glyph(GuiGraphicsExtractor g, int icon, float x, float y, float size, int argb) {
		int cell = icon == 30 ? 25 : (icon >= 25 && icon <= 29 ? icon + 1 : icon);
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(size / 48.0F, size / 48.0F);
		if (icon == 32) {
			g.blit(RenderPipelines.GUI_TEXTURED, GIF_LINE, 0, 0, 0.0F, 0.0F, 48, 48, 48, 48, 48, 48, argb);
		} else {
			g.blit(RenderPipelines.GUI_TEXTURED, LINES, 0, 0, cell % 8 * 48, cell / 8 * 48, 48, 48, 48, 48, 384, 192, argb);
		}

		g.pose().popMatrix();
	}

	/** Draws the icon, {@code size} GUI pixels square. */
	public static void draw(GuiGraphicsExtractor g, int icon, float x, float y, float size, int argb) {
		int cell = icon == 30 ? 25 : icon;
		int u = cell % 8 * 192;
		int v = cell / 8 * 192;
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(size / 64.0F, size / 64.0F);

		Identifier custom = switch (icon) {
			case 25 -> BESTIARY_ICON;
			case 26 -> WAYPOINT_ICON;
			case 27 -> ROUTE_ICON;
			case 28 -> VISUALS_ICON;
			case 29 -> CRIMSON_ICON;
			default -> null;
			case 31 -> SPIDER_ICON;
			case 32 -> GIF_ICON;
		};
		if (custom != null) {
			g.blit(RenderPipelines.GUI_TEXTURED, custom, 0, 0, 0.0F, 0.0F, 64, 64, 1024, 1024, 1024, 1024, argb);
		} else {
			g.blit(RenderPipelines.GUI_TEXTURED, SHEET, 0, 0, u, v, 64, 64, 192, 192, 1536, 768, argb);
		}

		g.pose().popMatrix();
	}

	/** A section of the home screen: a small heading over a row of apps. */
	public record Section(String title, List<App> apps) {
	}

	static final int GIF_HUD = 32;

	private static final Identifier GIF_ICON = Identifier.fromNamespaceAndPath("skyglass", "textures/gui/gif-hud.png");

	private static final Identifier GIF_LINE = Identifier.fromNamespaceAndPath("skyglass", "textures/gui/gif-line.png");
}
