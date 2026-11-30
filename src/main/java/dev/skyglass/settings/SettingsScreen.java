package dev.skyglass.settings;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.config.Profiles;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.gui.Theme;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Hits;
import dev.skyglass.ui.Motion;
import dev.skyglass.ui.Symbols;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * SkyGlass's settings (/sg), 2.4: a dashboard like a phone's home screen (docs/SETTINGS-DASHBOARD.md) - "simple outside, strong inside".
 * <ul>
 * <li><b>Home</b>: the search in the middle of the header (it finds every setting of every app), three widgets (the profile, the look
 * with its accent colours and glass density right there, where you are right now), the apps in three sections and a dock of pinned
 * apps (right-click an app to pin it or take it off).</li>
 * <li><b>An app</b>: its page in the full width - title, groups of rows with switches, segments, sliders, steppers, pop-up menus and
 * colour dots; an app with several pages switches them with a segmented control on top; sub pages one level deeper.</li>
 * <li><b>Profiles</b>: whole sets of settings to switch between (config/Profiles): rename, colour, delete, new ones from templates.</li>
 * </ul>
 * Everything comes from the {@link Catalog}; this class lays it out and draws it with the design system ({@code dev.skyglass.ui}).
 * <p>
 * Keys: a click on the search field (or Ctrl+F) puts you in it; only then typing searches, Ctrl+V pastes, Enter leaves the field, Esc
 * leaves it and clears the search. Outside it: Esc closes a menu, then clears the search, then goes back (sub page, app, home), then
 * closes; up / down change the page of an app; left / right move the slider, stepper or segments under the mouse. Fifteen clicks on
 * the SkyGlass logo within two seconds lock or unlock the soft cheats (2.0).
 */
public final class SettingsScreen extends Screen {
	private static final int H_CLEAR = 3, H_DONE = 4, H_BACK = 5, H_SEARCH = 6, H_ROW = 10, H_SEGMENT = 11, H_MENU = 12, H_SLIDER = 13, H_STEP = 14,
			H_SWATCH = 15, H_KEY = 16, H_MENU_ITEM = 20, H_DISMISS = 21, H_CANCEL = 22, H_CONFIRM = 23, H_NONE = 24, H_APP = 30, H_HOME = 31,
			H_APPTAB = 32, H_ACCENT = 34, H_DENSITY = 35, H_LOGO = 36, H_PROFILE_ROW = 37, H_PROFILE_RENAME = 38, H_PROFILE_DEL = 39,
			H_PROFILE_COLOR = 40, H_TEMPLATE = 41, H_PROFILES = 42;
	private static final Object OPEN = new Object(), PAGE = new Object(), SCROLLBAR = new Object(), VIEW = new Object();
	private static final int HEADER_H = 40, DOCK_H = 54, TILE_W = 76, TILE_H = 72, ICON = 42;

	/** Where to come back to after a screen opened from the settings (keys, shortcuts) closes: its app and page. */
	private static String resumeApp, resumePage;

	private final Screen parent;
	private final Motion motion = new Motion();
	private final Texts texts = new Texts();
	private final Hits hits = new Hits();

	/** The app that is open (null: the home screen) and its page (null in Profiles). */
	private App app;
	private Page page;
	private float pageDir = 1;
	private String query = "";
	private boolean searchFocus;
	private float scroll, scrollTarget, homeScroll, homeScrollTarget;
	private long scrolledAt, savedAt;

	private Opt menuOpt, sheetOpt, listening, dragging, hoverOpt;
	private int menuX, menuY, menuW, menuHover = -1;
	private int dragX, dragW;
	/** Dragging the glass density in the Look widget. */
	private boolean draggingDensity;
	/** The profile whose name is being typed (null: none), and the text so far. */
	private String renaming;
	private String renameText = "";

	/** One group as laid out: positions relative to the top of the scrolling content. */
	private static final class Block {
		String header = "";
		final List<Opt> rows = new ArrayList<>();
		int[] rowY, rowH;
		List<String> footer = List.of();
		int headerY, y, h, footerY;
	}

	private final List<Block> blocks = new ArrayList<>();
	private List<String> blurb = List.of();
	private Page laidPage;
	private String laidQuery = "";
	private int laidW = -1, laidVis, contentH;
	private List<Opt> results = List.of();
	private String resultsFor;
	private String searchLine = "";

	public SettingsScreen(Screen parent) {
		super(Component.literal("SkyGlass Settings"));
		this.parent = parent;
		if (Catalog.stale()) Catalog.rebuild(); // a list grew while playing (the hunting ESP's mobs): the pages are built anew
		if (resumeApp != null) { // back from a screen opened here: the app and page you were on
			app = appNamed(resumeApp);
			page = app == null ? null : findPage(resumePage);
			if (app != null && page == null && !app.pages.isEmpty()) page = app.pages.get(0);
			resumeApp = resumePage = null;
		}
		motion.snap(OPEN, 0f);
	}

	// ================================================================================================ drawing

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		if (GlassConfig.get().blur) g.blurBeforeThisStratum();
		g.fillGradient(0, 0, width, height, 0x5A000000, 0x8A000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		motion.frame();
		hits.clear();
		hoverOpt = null;
		long now = System.currentTimeMillis();
		if (Opt.dirty && now - savedAt > 700) { // a moment after a change, not on every slider step
			GlassConfig.save();
			Opt.dirty = false;
			savedAt = now;
		}
		int ww = Math.min(800, width - 20), wh = Math.min(490, height - 20);
		int wx = (width - ww) / 2, wy = (height - wh) / 2;
		float open = motion.spring(OPEN, 1f);
		float s = 0.965f + 0.035f * open;
		g.pose().pushMatrix();
		g.pose().translate(width / 2f, height / 2f);
		g.pose().scale(s, s);
		g.pose().translate(-width / 2f, -height / 2f);
		window(g, wx, wy, ww, wh);
		if (app == null) home(g, mx, my, wx, wy, ww, wh, now);
		else appView(g, mx, my, wx, wy, ww, wh, now);
		if (menuOpt != null) menu(g, mx, my, wx, wy, ww, wh);
		if (sheetOpt != null) sheet(g, mx, my, wx, wy, ww, wh);
		g.pose().popMatrix();
	}

	/** The window: a dense field in the glass tint, a fine edge, the light on its top edge. */
	private void window(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		int tint = Theme.tint() & 0xFFFFFF;
		int top = Glass.lerp(0xFF000000 | tint, 0xFF26262A, 0.6f), bottom = Glass.lerp(0xFF000000 | tint, 0xFF1A1A1D, 0.6f);
		Glass.begin();
		try {
			Glass.shadow(g, x, y, w, h, Ui.R_WINDOW, 10, 0x90);
			Glass.round(g, x, y, w, h, Ui.R_WINDOW + 4, Ui.fade(top, 0.97f), Ui.fade(bottom, 0.98f));
			// a soft glow of the accent colour behind the top of the window, like the light of a phone's wallpaper
			Glass.round(g, x, y, w, Math.min(h, 120), Ui.R_WINDOW + 4, Ui.argb(0x16, Ui.accent()), Ui.argb(0x00, Ui.accent()));
			Glass.outline(g, x, y, w, h, Ui.R_WINDOW + 4, 0x2EFFFFFF);
			Glass.sheenLine(g, x, y, w, Ui.R_WINDOW + 4, 0x60FFFFFF);
		} finally {
			Glass.end(g);
		}
	}

	// ------------------------------------------------------------------------------------------------ home

	private void home(GuiGraphicsExtractor g, int mx, int my, int wx, int wy, int ww, int wh, long now) {
		boolean searching = !query.isEmpty();
		homeHeader(g, mx, my, wx, wy, ww, now);
		int top = wy + HEADER_H, dockY = wy + wh - DOCK_H - 10, bottom = searching ? wy + wh - 6 : dockY - 4;
		if (searching) {
			results(g, mx, my, wx, top, ww, bottom, now);
			return;
		}
		int pad = 22, iw = ww - 2 * pad;
		int cols = Math.max(4, (iw + 4) / TILE_W);
		int gridW = cols * TILE_W - 4, gx = wx + (ww - gridW) / 2;
		// what the home screen holds, from its top
		int widgetsH = 82;
		int h = 8 + widgetsH + 14;
		for (App.Section sec : Catalog.home()) h += 16 + ((sec.apps().size() + cols - 1) / cols) * TILE_H + 8;
		float max = Math.max(0, h - (bottom - top));
		homeScrollTarget = Math.max(0, Math.min(max, homeScrollTarget));
		homeScroll += (homeScrollTarget - homeScroll) * (1f - (float) Math.exp(-motion.dt() * 16f));
		float va = motion.spring(VIEW, 1f);
		int oy = top - Math.round(homeScroll) + Math.round((1f - va) * 10f);
		g.enableScissor(wx, top, wx + ww, bottom);
		widgets(g, mx, my, gx, oy + 8, gridW, widgetsH, top, bottom, now, va);
		int y = oy + 8 + widgetsH + 14;
		List<int[]> tiles = new ArrayList<>(); // x, y: the icons go after the glass
		List<App> tileApps = new ArrayList<>();
		List<Float> tileHover = new ArrayList<>();
		Glass.begin();
		try {
			for (App.Section sec : Catalog.home()) {
				texts.add(sec.title().toUpperCase(Locale.ROOT), gx + 6, y, Ui.fade(Ui.SECONDARY, va));
				y += 16;
				for (int i = 0; i < sec.apps().size(); i++) {
					App a = sec.apps().get(i);
					int tx = gx + (i % cols) * TILE_W, ty = y + (i / cols) * TILE_H;
					if (ty + TILE_H > top && ty < bottom) {
						boolean hov = inside(mx, my, tx, ty, TILE_W - 4, TILE_H - 4) && my >= top && my < bottom && menuOpt == null && sheetOpt == null;
						float hv = motion.fade(a, hov, 12f);
						if (hv > 0.01f) Glass.round(g, tx + 2, ty, TILE_W - 8, TILE_H - 6, 12, Ui.fade(0x12FFFFFF, hv * va));
						tiles.add(new int[] {tx, ty});
						tileApps.add(a);
						tileHover.add(hv);
						int y0 = Math.max(ty, top), y1 = Math.min(ty + TILE_H - 4, bottom);
						if (y1 > y0) hits.add(tx, y0, TILE_W - 4, y1 - y0, H_APP, 0, a);
					}
				}
				y += ((sec.apps().size() + cols - 1) / cols) * TILE_H + 8;
			}
		} finally {
			Glass.end(g);
		}
		for (int i = 0; i < tiles.size(); i++) tile(g, tileApps.get(i), tiles.get(i)[0], tiles.get(i)[1], tileHover.get(i), va);
		texts.flush(g, font);
		g.disableScissor();
		dock(g, mx, my, wx, dockY, ww, va);
		if (max > 0) scrollbar(g, wx + ww - 6, top, bottom, max, homeScroll);
	}

	/** The header of the home screen: the logo, the search in the middle, the profile and Done on the right. */
	private void homeHeader(GuiGraphicsExtractor g, int mx, int my, int wx, int wy, int ww, long now) {
		int by = wy + 11;
		int sw = Math.max(150, Math.min(280, Math.round(ww * 0.36f))), sx = wx + (ww - sw) / 2;
		String done = "Done";
		int dw = font.width(done) + 20, dx = wx + ww - 16 - dw;
		Profiles.Profile prof = Profiles.active();
		String pn = prof == null ? "Main" : prof.name;
		int pw = 16 + 6 + Math.min(80, font.width(pn)) + 10, px = dx - 8 - pw;
		int clear;
		Glass.begin();
		try {
			clear = Controls.search(g, font, texts, sx, by - 1, sw, 18, query, searchFocus ? "Type to search" : "Search every setting", searchFocus, (now / 530) % 2 == 0,
					motion.fade("search", searchFocus || inside(mx, my, sx, by - 1, sw, 18), 10f));
			// the profile chip: its colour, its first letter, its name
			float hv = motion.fade("chip", inside(mx, my, px, by - 1, pw, 18), 10f);
			Glass.round(g, px, by - 1, pw, 18, 9, Glass.lerp(0x18FFFFFF, 0x2CFFFFFF, hv));
			int pc = prof == null ? Ui.BLUE : prof.color;
			Glass.round(g, px + 2, by + 1, 14, 14, 7, Ui.argb(0xFF, Glass.lighten(pc, 0.1f)), Ui.argb(0xFF, pc));
			Controls.button(g, font, texts, dx, by - 1, dw, 18, done, Controls.Style.FILLED, motion.fade("done", inside(mx, my, dx, by - 1, dw, 18), 10f), 1f);
		} finally {
			Glass.end(g);
		}
		String initial = pn.isEmpty() ? "?" : pn.substring(0, 1).toUpperCase(Locale.ROOT);
		texts.add(initial, px + 9 - font.width(initial) / 2, by + 4, 0xFFFFFFFF);
		texts.add(Texts.fit(font, pn, 80), px + 22, by + 4, Ui.LABEL);
		texts.add("SkyGlass", wx + 40, by + 4, Ui.LABEL);
		texts.add("Settings", wx + 40 + font.width("SkyGlass") + 5, by + 4, Ui.SECONDARY);
		texts.flush(g, font);
		dev.skyglass.gui.Logo.draw(g, wx + 16, by - 1, 20);
		hits.add(wx + 12, by - 3, 28 + font.width("SkyGlass"), 22, H_LOGO, 0, null);
		hits.add(sx, by - 1, sw, 18, H_SEARCH, 0, null);
		if (clear >= 0) hits.add(clear - 2, by - 1, 14, 18, H_CLEAR, 1, null);
		hits.add(px, by - 1, pw, 18, H_PROFILES, 0, null);
		hits.add(dx, by - 1, dw, 18, H_DONE, 0, null);
	}

	/** The three widgets: the profile, the look, where you are right now. */
	private void widgets(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h, int top, int bottom, long now, float va) {
		int gap = 10, cw = (w - 2 * gap) / 3;
		int x1 = x, x2 = x + cw + gap, x3 = x + 2 * (cw + gap);
		GlassConfig cfg = GlassConfig.get();
		Profiles.Profile prof = Profiles.active();
		App here = hereApp();
		int[] acc = Catalog.accents();
		float dens = cfg.glassOpacity;
		int sx = x2 + 12, sw = cw - 24 - 34, sy = y + h - 22;
		Glass.begin();
		try {
			for (int i = 0; i < 3; i++) {
				int cx = x + i * (cw + gap);
				float hv = motion.fade("w" + i, i != 1 && inside(mx, my, cx, y, cw, h) && my >= top && my < bottom, 10f);
				GlassKit.pane(g, cx, y, cw, h, 14);
				if (hv > 0.01f) Glass.round(g, cx, y, cw, h, 14, Ui.fade(0x0EFFFFFF, hv));
			}
			// profile: a big avatar in its colour
			int pc = prof == null ? Ui.BLUE : prof.color;
			Glass.round(g, x1 + 12, y + 12, 30, 30, 15, Ui.argb(0xFF, Glass.lighten(pc, 0.15f)), Ui.argb(0xFF, pc));
			// look: the accent colours, the glass density
			int n = acc.length, step = Math.min(18, (cw - 24) / n);
			for (int i = 0; i < n; i++) {
				int cx = x2 + 12 + 7 + i * step, cy = y + 34;
				boolean hov = inside(mx, my, cx - 7, cy - 7, 14, 14);
				Controls.swatch(g, cx, cy, acc[i], (cfg.accent & 0xFFFFFF) == acc[i] ? 1f : 0f, hov ? 1f : 0f, va);
				hits.add(cx - 7, cy - 7, Math.max(10, step), 14, H_ACCENT, i, null);
			}
			Controls.slider(g, sx, sy, sw, (dens - 0.15f) / 0.85f, motion.fade("dens", draggingDensity || inside(mx, my, sx - 6, sy, sw + 12, 16), 12f), va);
			hits.add(sx - 6, sy, sw + 12, 16, H_DENSITY, sx, null);
		} finally {
			Glass.end(g);
		}
		// profile
		String pn = prof == null ? "Main" : prof.name;
		String initial = pn.isEmpty() ? "?" : pn.substring(0, 1).toUpperCase(Locale.ROOT);
		texts.add(initial, x1 + 27 - font.width(initial), y + 19, 0xFFFFFFFF, 2);
		texts.add(Texts.fit(font, pn, cw - 64), x1 + 50, y + 15, Ui.LABEL);
		texts.add("Profile", x1 + 50, y + 27, Ui.SECONDARY);
		if (System.currentTimeMillis() - countedAt > 500) { // twice a second is plenty
			countedAt = System.currentTimeMillis();
			featuresOn = featuresAll = 0;
			for (Opt o : Catalog.all()) if (o.feature && !o.locked()) {
				featuresAll++;
				if (o.on()) featuresOn++;
			}
		}
		texts.add(featuresOn + " of " + featuresAll + " features on", x1 + 12, y + h - 30, Ui.SECONDARY);
		texts.add(Profiles.list().size() > 1 ? Profiles.list().size() + " profiles · switch" : "Add a profile", x1 + 12, y + h - 18, 0xFF000000 | Glass.lighten(Ui.accent(), 0.2f));
		hits.add(x1, y, cw, h, H_PROFILES, 0, null);
		// look
		texts.add("Look", x2 + 12, y + 10, Ui.LABEL);
		texts.add("Accent", x2 + cw - 12 - font.width("Accent"), y + 10, Ui.SECONDARY);
		String pct = Math.round(dens * 100) + "%";
		texts.add("Glass", x2 + 12, sy - 11, Ui.SECONDARY);
		texts.add(pct, x2 + cw - 12 - font.width(pct), sy + 4, Ui.LABEL);
		// right now
		texts.add("Right now", x3 + 12, y + 10, Ui.SECONDARY);
		String where = dev.skyglass.board.BoardReader.island().display;
		if (where.isEmpty()) where = "Not on SkyBlock";
		texts.add(Texts.fit(font, where, cw - 58), x3 + 50, y + 28, Ui.LABEL);
		texts.add(here == null ? "Nothing to set here" : "Open " + here.title, x3 + 50, y + 40, 0xFF000000 | Glass.lighten(Ui.accent(), 0.2f));
		String upd = dev.skyglass.data.UpdateCheck.available() ? "An update is ready" : "SkyGlass " + dev.skyglass.SkyGlass.version();
		texts.add(Texts.fit(font, upd, cw - 24), x3 + 12, y + h - 18, dev.skyglass.data.UpdateCheck.available() ? 0xFFFF9F0A : Ui.SECONDARY);
		if (here != null) hits.add(x3, y, cw, h, H_APP, 0, here);
		texts.flush(g, font);
		App.draw(g, here == null ? App.GENERAL : here.icon, x3 + 12, y + 24, 30, Ui.fade(0xFFFFFFFF, va));
	}

	private long countedAt;
	private int featuresOn, featuresAll;

	/** One app on the home screen: its icon (lifting a little under the mouse), its name, "Off" for a switched-off island. */
	private void tile(GuiGraphicsExtractor g, App a, int x, int y, float hv, float va) {
		boolean off = a.off();
		float s = ICON * (1f + 0.07f * hv);
		float ix = x + (TILE_W - 4) / 2f - s / 2f, iy = y + 4 - 2f * hv;
		App.draw(g, a.icon, ix, iy, s, Ui.fade(off ? 0x88FFFFFF : 0xFFFFFFFF, va));
		if (a.title.equals("About") && dev.skyglass.data.UpdateCheck.available()) { // a red badge: an update is ready
			Glass.round(g, Math.round(ix + s - 9), Math.round(iy - 2), 11, 11, 5, 0xFFFF3B30);
		}
		String label = Texts.fit(font, a.title, TILE_W - 6);
		texts.add(label, x + (TILE_W - 4 - font.width(label)) / 2, y + ICON + 10, Ui.fade(off ? Ui.TERTIARY : Ui.LABEL, va));
		if (off) texts.add("Off", x + (TILE_W - 4 - font.width("Off")) / 2, y + ICON + 20, Ui.fade(Ui.TERTIARY, va));
	}

	/** The dock: the pinned apps in a glass bar at the bottom. */
	private void dock(GuiGraphicsExtractor g, int mx, int my, int wx, int y, int ww, float va) {
		List<App> pinned = new ArrayList<>();
		for (String n : GlassConfig.get().dockApps) {
			App a = appNamed(n);
			if (a != null && pinned.size() < 5) pinned.add(a);
		}
		if (pinned.isEmpty()) return;
		int slot = 50, w = pinned.size() * slot + 16, x = wx + (ww - w) / 2;
		Glass.begin();
		try {
			Glass.surface(g, x, y, w, DOCK_H, 18, va, 0);
		} finally {
			Glass.end(g);
		}
		for (int i = 0; i < pinned.size(); i++) {
			App a = pinned.get(i);
			int sx = x + 8 + i * slot;
			boolean hov = inside(mx, my, sx, y + 4, slot, DOCK_H - 8) && menuOpt == null && sheetOpt == null;
			float hv = motion.fade("dock" + a.title, hov, 12f);
			float s = 38 * (1f + 0.1f * hv);
			App.draw(g, a.icon, sx + slot / 2f - s / 2f, y + (DOCK_H - 38) / 2f - 4 * hv, s, Ui.fade(a.off() ? 0x88FFFFFF : 0xFFFFFFFF, va));
			hits.add(sx, y + 4, slot, DOCK_H - 8, H_APP, 1, a);
		}
	}

	/** The app of the island you are on (Mining in the mines, Farming on the Garden ...), or null. */
	private static App hereApp() {
		String name = switch (dev.skyglass.board.BoardReader.island()) {
			case DWARVEN, HOLLOWS, MINESHAFT -> "Mining";
			case GARDEN -> "Farming";
			case FARMING -> "Desert";
			case PARK, GALATEA, TORRHUS, SAFARI -> "Foraging";
			case SPIDER, CRIMSON, KUUDRA -> "Combat";
			case BAYOU, LOTUS -> "Fishing";
			case END -> "The End";
			case CATACOMBS, DUNGEON_HUB -> "Dungeons";
			case HUB, WINTER -> "Events";
			default -> null;
		};
		return name == null ? null : appNamed(name);
	}

	private static App appNamed(String title) {
		if (title == null) return null;
		for (App a : Catalog.apps()) if (a.title.equals(title)) return a;
		return null;
	}

	// ------------------------------------------------------------------------------------------------ an app

	private void appView(GuiGraphicsExtractor g, int mx, int my, int wx, int wy, int ww, int wh, long now) {
		boolean searching = !query.isEmpty();
		int top = wy + HEADER_H;
		appHeader(g, mx, my, wx, wy, ww, now);
		if (searching) {
			results(g, mx, my, wx, top, ww, wy + wh - 6, now);
			return;
		}
		if (app.profiles()) {
			profilesView(g, mx, my, wx, top, ww, wy + wh - 6, now);
			return;
		}
		// an app with several pages: a segmented control on top to switch them
		if (app.pages.size() > 1 && page.parent() == null) {
			String[] items = new String[app.pages.size()];
			for (int i = 0; i < items.length; i++) items[i] = app.pages.get(i).title;
			int sw = Math.min(ww - 40, Controls.segmentedWidth(font, items)), sx = wx + (ww - sw) / 2;
			int chosen = app.pages.indexOf(page);
			float seg = (sw - 4) / (float) items.length;
			int hov = inside(mx, my, sx, top + 2, sw, Controls.CONTROL_H) ? Math.min(items.length - 1, (int) ((mx - sx - 2) / seg)) : -1;
			Glass.begin();
			try {
				Controls.segmented(g, font, texts, sx, top + 2, sw, items, motion.spring("apptab", chosen), chosen, hov, 1f);
			} finally {
				Glass.end(g);
			}
			texts.flush(g, font);
			for (int i = 0; i < items.length; i++) hits.add(Math.round(sx + 2 + i * seg), top + 2, Math.round(seg), Controls.CONTROL_H, H_APPTAB, i, null);
			top += Controls.CONTROL_H + 8;
		}
		content(g, mx, my, wx, top, ww, wy + wh - 6, now);
	}

	/** The fixed strip on top of an app: back (home, or the page a sub page belongs to), the app's icon and name, Done. */
	private void appHeader(GuiGraphicsExtractor g, int mx, int my, int wx, int wy, int ww, long now) {
		boolean searching = !query.isEmpty();
		int by = wy + 11;
		String back = searching ? app.title : page != null && page.parent() != null ? page.parent().title : "Home";
		int bw = font.width(back) + 14, bx = wx + 12;
		String done = "Done";
		int dw = font.width(done) + 20, dx = wx + ww - 16 - dw;
		Glass.begin();
		try {
			float hv = motion.fade("back", inside(mx, my, bx, by - 3, bw + 4, 20), 10f);
			if (hv > 0.01f) Glass.round(g, bx, by - 3, bw + 4, 20, Ui.R_HOVER, Ui.fade(Ui.HOVER, hv));
			Symbols.draw(g, Symbols.CHEVRON_LEFT, bx + 4, by + 2, Ui.argb(0xFF, Ui.accent()));
			Controls.button(g, font, texts, dx, by - 1, dw, 18, done, Controls.Style.FILLED, motion.fade("done", inside(mx, my, dx, by - 1, dw, 18), 10f), 1f);
			Controls.separator(g, wx, wx + ww, wy + HEADER_H - 2, 0.6f);
		} finally {
			Glass.end(g);
		}
		texts.add(back, bx + 12, by + 3, 0xFF000000 | Glass.lighten(Ui.accent(), 0.15f));
		String title = page != null && page.parent() != null ? page.title : app.title;
		int tw = font.width(title) + 22;
		texts.add(title, wx + (ww - tw) / 2 + 22, by + 3, Ui.LABEL);
		texts.flush(g, font);
		App.draw(g, app.icon, wx + (ww - tw) / 2f, by - 2, 17, 0xFFFFFFFF);
		hits.add(bx, by - 3, bw + 4, 20, searching ? H_CLEAR : H_BACK, 0, null);
		hits.add(dx, by - 1, dw, 18, H_DONE, 0, null);
	}

	/** The page of an app: its title and groups, scrolling. */
	private void content(GuiGraphicsExtractor g, int mx, int my, int x, int top, int w, int bottom, long now) {
		int pad = Math.max(18, Math.min(34, Math.round(w * 0.06f)));
		int iw = w - 2 * pad;
		Catalog.searching = false;
		relayout(iw, false);
		float pt = motion.spring(PAGE, 1f);
		int slide = Math.round((1f - pt) * 18f * pageDir);
		float pa = 0.15f + 0.85f * pt;
		float max = Math.max(0, contentH - (bottom - top) + 10);
		scrollTarget = Math.max(0, Math.min(max, scrollTarget));
		scroll += (scrollTarget - scroll) * (1f - (float) Math.exp(-motion.dt() * 16f));
		if (Math.abs(scrollTarget - scroll) < 0.3f) scroll = scrollTarget;
		int ix = x + pad + slide;
		int oy = top - Math.round(scroll);
		g.enableScissor(x, top, x + w, bottom);
		Glass.begin();
		try {
			texts.add(page.title, ix, oy + 4, Ui.fade(Ui.LABEL, pa), 2);
			for (int i = 0; i < blurb.size(); i++) texts.add(blurb.get(i), ix, oy + 24 + i * 10, Ui.fade(Ui.SECONDARY, pa));
			for (Block b : blocks) block(g, b, mx, my, ix, oy, iw, top, bottom, pa, false);
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
		g.disableScissor();
		scrollbar(g, x + w - 6, top, bottom, max, scroll);
	}

	/** What the search found, in every app: one group per place ("Mining › Commissions"). */
	private void results(GuiGraphicsExtractor g, int mx, int my, int x, int top, int w, int bottom, long now) {
		int pad = Math.max(18, Math.min(34, Math.round(w * 0.06f)));
		int iw = w - 2 * pad;
		Catalog.searching = true; // a section that is closed still shows what the search found in it
		find();
		relayout(iw, true);
		float max = Math.max(0, contentH - (bottom - top) + 10);
		scrollTarget = Math.max(0, Math.min(max, scrollTarget));
		scroll += (scrollTarget - scroll) * (1f - (float) Math.exp(-motion.dt() * 16f));
		int ix = x + pad, oy = top - Math.round(scroll);
		g.enableScissor(x, top, x + w, bottom);
		Glass.begin();
		try {
			if (results.isEmpty()) empty(g, x, top, w, bottom - top);
			else {
				texts.add("Search", ix, oy + 4, Ui.LABEL, 2);
				texts.add(searchLine, ix, oy + 24, Ui.SECONDARY);
				for (Block b : blocks) block(g, b, mx, my, ix, oy, iw, top, bottom, 1f, true);
			}
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
		g.disableScissor();
		scrollbar(g, x + w - 6, top, bottom, max, scroll);
	}

	// ------------------------------------------------------------------------------------------------ profiles

	private static final Profiles.Template[] TEMPLATES = Profiles.Template.values();

	/** The Profiles app: the list (the active one ticked), its colour, and new profiles from templates. */
	private void profilesView(GuiGraphicsExtractor g, int mx, int my, int x, int top, int w, int bottom, long now) {
		int pad = Math.max(18, Math.min(34, Math.round(w * 0.06f)));
		int iw = w - 2 * pad, ix = x + pad;
		List<Profiles.Profile> list = Profiles.list();
		Profiles.Profile act = Profiles.active();
		List<String> intro = Texts.wrap(font, "Each profile is a whole set of settings: what is on, the look, where the cards are, your keys. Switch with one click. "
				+ "Your own data stays the same in all of them - slayer bests, the accessory bag, pets, friends, learned warps.", iw);
		int listY = 26 + intro.size() * 10 + 12 + 13;
		int rowH = Ui.ROW_H2;
		int colorY = listY + list.size() * rowH + 18 + 13;
		int tmplY = colorY + Ui.ROW_H + 18 + 13;
		int h = tmplY + TEMPLATES.length * rowH + 20;
		float max = Math.max(0, h - (bottom - top) + 10);
		scrollTarget = Math.max(0, Math.min(max, scrollTarget));
		scroll += (scrollTarget - scroll) * (1f - (float) Math.exp(-motion.dt() * 16f));
		int oy = top - Math.round(scroll);
		g.enableScissor(x, top, x + w, bottom);
		Glass.begin();
		try {
			texts.add("Profiles", ix, oy + 4, Ui.LABEL, 2);
			for (int i = 0; i < intro.size(); i++) texts.add(intro.get(i), ix, oy + 24 + i * 10, Ui.SECONDARY);
			// the list
			texts.add("YOUR PROFILES", ix + 6, oy + listY - 13, Ui.SECONDARY);
			Controls.group(g, ix, oy + listY, iw, list.size() * rowH, 1f);
			for (int i = 0; i < list.size(); i++) {
				Profiles.Profile p = list.get(i);
				int ry = oy + listY + i * rowH;
				boolean active = act != null && act.id.equals(p.id);
				boolean hov = inside(mx, my, ix, ry, iw, rowH) && my >= top && my < bottom && sheetOpt == null;
				float hv = motion.fade("prof" + p.id, hov && !active, 12f);
				if (hv > 0.01f) Glass.round(g, ix + 2, ry + 2, iw - 4, rowH - 4, Ui.R_HOVER, Ui.fade(Ui.HOVER, hv));
				Glass.round(g, ix + 10, ry + 6, 20, 20, 10, Ui.argb(0xFF, Glass.lighten(p.color, 0.15f)), Ui.argb(0xFF, p.color));
				String initial = p.name.isEmpty() ? "?" : p.name.substring(0, 1).toUpperCase(Locale.ROOT);
				texts.add(initial, ix + 20 - font.width(initial) / 2, ry + 12, 0xFFFFFFFF);
				boolean editing = p.id.equals(renaming);
				if (editing) { // typing its new name: a field with a caret
					int fw = Math.min(200, iw - 150);
					Glass.round(g, ix + 38, ry + 5, fw, 14, 4, 0x30FFFFFF);
					Glass.outline(g, ix + 38, ry + 5, fw, 14, 4, Ui.argb(0xD0, Ui.accent()));
					String t = renameText + ((now / 530) % 2 == 0 ? "_" : "");
					texts.add(t, ix + 42, ry + 8, Ui.LABEL);
					texts.add("Enter saves · Esc cancels", ix + 38, ry + 21, Ui.SECONDARY);
				} else {
					texts.add(Texts.fit(font, p.name, iw - 190), ix + 38, ry + 7, Ui.LABEL);
					texts.add(active ? "Active" : "Click to use", ix + 38, ry + 18, active ? 0xFF000000 | Ui.GREEN : Ui.SECONDARY);
				}
				int right = ix + iw - 12;
				if (active) {
					Symbols.draw(g, Symbols.CHECK, right - 8, ry + rowH / 2 - 3, Ui.argb(0xFF, Ui.GREEN));
					String rn = editing ? "" : "Rename";
					if (!rn.isEmpty()) {
						int rw = font.width(rn);
						texts.add(rn, right - 22 - rw, ry + 12, 0xFF000000 | Glass.lighten(Ui.accent(), 0.15f));
						clipHit(right - 26 - rw, ry + 4, rw + 8, rowH - 8, top, bottom, H_PROFILE_RENAME, 0, p.id);
					}
				} else {
					String del = "Delete";
					int dw = font.width(del);
					texts.add(del, right - dw, ry + 12, 0xFF000000 | Ui.RED);
					clipHit(right - dw - 4, ry + 4, dw + 8, rowH - 8, top, bottom, H_PROFILE_DEL, 0, p.id);
					clipHit(ix, ry, iw - dw - 20, rowH, top, bottom, H_PROFILE_ROW, 0, p.id);
				}
				if (i < list.size() - 1) Controls.separator(g, ix + 38, ix + iw, ry + rowH, 1f);
			}
			// the colour of the active one
			texts.add("COLOUR", ix + 6, oy + colorY - 13, Ui.SECONDARY);
			Controls.group(g, ix, oy + colorY, iw, Ui.ROW_H, 1f);
			texts.add(act == null ? "" : act.name, ix + 12, oy + colorY + 7, Ui.LABEL);
			int[] cols = Profiles.COLORS;
			for (int i = 0; i < cols.length; i++) {
				int cx = ix + iw - 19 - (cols.length - 1 - i) * 19, cy = oy + colorY + Ui.ROW_H / 2;
				boolean hov = inside(mx, my, cx - 8, cy - 8, 16, 16);
				Controls.swatch(g, cx, cy, cols[i], act != null && act.color == cols[i] ? 1f : 0f, hov ? 1f : 0f, 1f);
				clipHit(cx - 8, cy - 8, 17, 16, top, bottom, H_PROFILE_COLOR, i, null);
			}
			// new ones
			texts.add("NEW PROFILE", ix + 6, oy + tmplY - 13, Ui.SECONDARY);
			Controls.group(g, ix, oy + tmplY, iw, TEMPLATES.length * rowH, 1f);
			for (int i = 0; i < TEMPLATES.length; i++) {
				int ry = oy + tmplY + i * rowH;
				boolean hov = inside(mx, my, ix, ry, iw, rowH) && my >= top && my < bottom && sheetOpt == null;
				float hv = motion.fade(TEMPLATES[i], hov, 12f);
				if (hv > 0.01f) Glass.round(g, ix + 2, ry + 2, iw - 4, rowH - 4, Ui.R_HOVER, Ui.fade(Ui.HOVER, hv));
				Symbols.draw(g, Symbols.PLUS, ix + 14, ry + rowH / 2 - 3, Ui.argb(0xFF, Ui.accent()));
				texts.add(TEMPLATES[i].label, ix + 30, ry + 7, 0xFF000000 | Glass.lighten(Ui.accent(), 0.15f));
				texts.add(TEMPLATES[i].note, ix + 30, ry + 18, Ui.SECONDARY);
				clipHit(ix, ry, iw, rowH, top, bottom, H_TEMPLATE, i, null);
				if (i < TEMPLATES.length - 1) Controls.separator(g, ix + 30, ix + iw, ry + rowH, 1f);
			}
			texts.add("A new profile starts as the template says and is used right away; change it like any other.", ix + 6, oy + tmplY + TEMPLATES.length * rowH + 6, Ui.SECONDARY);
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
		g.disableScissor();
		scrollbar(g, x + w - 6, top, bottom, max, scroll);
	}

	/** Something changed every setting at once (another profile): the pages are built anew from the new settings. */
	private void settingsReplaced() {
		String a = app == null ? null : app.title;
		Catalog.rebuild();
		app = appNamed(a);
		page = null;
		laidPage = null;
		resultsFor = null;
		Opt.dirty = false;
	}

	// ------------------------------------------------------------------------------------------------ rows

	/** One group: its heading, the rounded field with the rows, the sentence under it. */
	private void block(GuiGraphicsExtractor g, Block b, int mx, int my, int ix, int oy, int iw, int top, int bottom, float pa, boolean searching) {
		if (!b.header.isEmpty()) texts.add(searching ? b.header : b.header.toUpperCase(Locale.ROOT), ix + 6, oy + b.headerY, Ui.fade(Ui.SECONDARY, pa));
		int gy = oy + b.y;
		if (!b.rows.isEmpty() && gy + b.h > top && gy < bottom) {
			Controls.group(g, ix, gy, iw, b.h, pa);
			for (int i = 0; i < b.rows.size(); i++) {
				int ry = oy + b.rowY[i], rh = b.rowH[i];
				if (ry + rh <= top || ry >= bottom) continue;
				Opt o = b.rows.get(i);
				float a = searching && !o.visible() ? pa * 0.45f : pa; // in the search: a setting whose main switch is off, dimmed
				row(g, o, mx, my, ix, ry, iw, rh, top, bottom, a);
				if (i < b.rows.size() - 1) Controls.separator(g, ix + 12, ix + iw, ry + rh, pa);
			}
		}
		for (int i = 0; i < b.footer.size(); i++) texts.add(b.footer.get(i), ix + 6, oy + b.footerY + i * 10, Ui.fade(Ui.SECONDARY, pa));
	}

	/** One row: title (and its grey note) on the left, its control on the right. */
	private void row(GuiGraphicsExtractor g, Opt o, int mx, int my, int x, int y, int w, int h, int top, int bottom, float a) {
		boolean inRow = inside(mx, my, x, y, w, h) && my >= top && my < bottom && menuOpt == null && sheetOpt == null;
		if (inRow) hoverOpt = o;
		int right = x + w - 12;
		int ty = o.note().isEmpty() ? y + (h - 8) / 2 : y + 7;
		boolean clickRow = o.kind == Opt.Kind.SWITCH || o.kind == Opt.Kind.BUTTON || o.kind == Opt.Kind.LINK || o.kind == Opt.Kind.SCREEN || o.kind == Opt.Kind.FOLD;
		if (clickRow) {
			float hv = motion.fade(o, inRow, 12f);
			if (hv > 0.01f) Glass.round(g, x + 2, y + 2, w - 4, h - 4, Ui.R_HOVER, Ui.fade(Ui.HOVER, hv * a));
			clipHit(x, y, w, h, top, bottom, H_ROW, 0, o);
		}
		int titleColor = o.kind == Opt.Kind.BUTTON ? 0xFF000000 | (o.destructive() ? Ui.RED : Glass.lighten(Ui.accent(), 0.15f)) : Ui.LABEL;
		int titleMax = w - 24 - controlWidth(o);
		if (o.kind != Opt.Kind.PREVIEW) texts.add(Texts.fit(font, o.title, titleMax), x + 12, ty, Ui.fade(titleColor, a));
		if (!o.note().isEmpty()) texts.add(Texts.fit(font, o.note(), titleMax), x + 12, ty + 11, Ui.fade(Ui.SECONDARY, a));
		int cy = y + (h - Controls.CONTROL_H) / 2;
		switch (o.kind) {
			case SWITCH -> Controls.toggle(g, right - Controls.SWITCH_W, y + (h - Controls.SWITCH_H) / 2, motion.spring(o, o.on() ? 1f : 0f), a);
			case SEGMENTED -> {
				String[] items = o.options();
				int sw = Controls.segmentedWidth(font, items), sx = right - sw;
				int chosen = o.index();
				int hov = -1;
				float seg = (sw - 4) / (float) items.length;
				if (inside(mx, my, sx, cy, sw, Controls.CONTROL_H) && inRow) hov = Math.min(items.length - 1, (int) ((mx - sx - 2) / seg));
				Controls.segmented(g, font, texts, sx, cy, sw, items, motion.spring(o, chosen), chosen, hov, a);
				for (int i = 0; i < items.length; i++) clipHit(Math.round(sx + 2 + i * seg), cy, Math.round(seg), Controls.CONTROL_H, top, bottom, H_SEGMENT, i, o);
			}
			case MENU -> {
				int pw = popupWidth(o), px = right - pw;
				Controls.popup(g, font, texts, px, cy, pw, o.valueText(), motion.fade(o, inRow, 12f), a);
				clipHit(px, cy, pw, Controls.CONTROL_H, top, bottom, H_MENU, 0, o);
			}
			case SLIDER -> {
				int sx = right - Controls.SLIDER_W - 6;
				boolean hot = dragging == o || inside(mx, my, sx - 6, y, Controls.SLIDER_W + 12, h) && inRow;
				Controls.slider(g, sx, cy, Controls.SLIDER_W, o.frac(), motion.fade(o, hot, 12f), a);
				String v = o.valueText();
				texts.add(v, sx - 10 - font.width(v), y + (h - 8) / 2, Ui.fade(Ui.SECONDARY, a));
				clipHit(sx - 6, y, Controls.SLIDER_W + 12, h, top, bottom, H_SLIDER, sx, o);
			}
			case STEPPER -> {
				int sx = right - Controls.STEPPER_W;
				int hot = -1;
				if (inside(mx, my, sx, cy, Controls.STEPPER_W, Controls.CONTROL_H) && inRow) hot = mx < sx + Controls.STEPPER_W / 2 ? 0 : 1;
				Controls.stepper(g, sx, cy, hot, a);
				String v = o.valueText();
				texts.add(v, sx - 10 - font.width(v), y + (h - 8) / 2, Ui.fade(Ui.SECONDARY, a));
				clipHit(sx, cy, Controls.STEPPER_W / 2, Controls.CONTROL_H, top, bottom, H_STEP, -1, o);
				clipHit(sx + Controls.STEPPER_W / 2, cy, Controls.STEPPER_W - Controls.STEPPER_W / 2, Controls.CONTROL_H, top, bottom, H_STEP, 1, o);
			}
			case SWATCHES -> {
				int[] cols = o.colors();
				int chosen = o.index();
				for (int i = 0; i < cols.length; i++) {
					int cx = right - 7 - (cols.length - 1 - i) * 19, ccy = y + h / 2;
					boolean hov = inside(mx, my, cx - 8, ccy - 8, 16, 16) && inRow;
					Controls.swatch(g, cx, ccy, cols[i], i == chosen ? 1f : 0f, hov ? 1f : 0f, a);
					clipHit(cx - 8, ccy - 8, 17, 16, top, bottom, H_SWATCH, i, o);
				}
			}
			case KEY -> {
				boolean wait = listening == o;
				String v = wait ? "Press a key…" : o.valueText();
				int kw = Math.max(64, font.width(v) + 18), kx = right - kw;
				Glass.round(g, kx, cy, kw, Controls.CONTROL_H, Ui.R_CONTROL, wait ? Ui.argb(Math.round(0x40 * a), Ui.accent()) : Glass.lerp(Ui.fade(Ui.CONTROL, a), Ui.fade(Ui.CONTROL_HOT, a), motion.fade(o, inRow, 12f)));
				if (wait) Glass.outline(g, kx, cy, kw, Controls.CONTROL_H, Ui.R_CONTROL, Ui.argb(Math.round(0xC0 * a), Ui.accent()));
				texts.add(v, kx + (kw - font.width(v)) / 2, cy + 4, Ui.fade(wait ? 0xFF000000 | Glass.lighten(Ui.accent(), 0.3f) : Ui.LABEL, a));
				clipHit(kx, cy, kw, Controls.CONTROL_H, top, bottom, H_KEY, 0, o);
			}
			case LINK, SCREEN, INFO -> {
				String v = o.valueText();
				int vx = right - (o.kind == Opt.Kind.INFO ? 0 : 9) - font.width(v);
				texts.add(v, vx, y + (h - 8) / 2, Ui.fade(Ui.SECONDARY, a));
				if (o.kind != Opt.Kind.INFO) Symbols.draw(g, Symbols.CHEVRON_RIGHT, right - 3, y + (h - 5) / 2, Ui.fade(Ui.TERTIARY, a));
			}
			case PREVIEW -> preview(g, x, y, w, h, a);
			case FOLD -> {
				if (o.on()) Symbols.draw(g, Symbols.CHEVRON_DOWN, right - 5, y + (h - 3) / 2, Ui.fade(Ui.argb(0xFF, Ui.accent()), a));
				else Symbols.draw(g, Symbols.CHEVRON_RIGHT, right - 3, y + (h - 5) / 2, Ui.fade(Ui.TERTIARY, a));
			}
			default -> {
			}
		}
	}

	/** How much room the control of a row takes (so a long title is cut before it). */
	private int controlWidth(Opt o) {
		return switch (o.kind) {
			case SWITCH -> Controls.SWITCH_W + 8;
			case SEGMENTED -> Controls.segmentedWidth(font, o.options()) + 8;
			case MENU -> popupWidth(o) + 8;
			case SLIDER -> Controls.SLIDER_W + 60;
			case STEPPER -> Controls.STEPPER_W + 56;
			case SWATCHES -> o.colors().length * 19 + 8;
			case KEY -> 90;
			case LINK, SCREEN, INFO -> font.width(o.valueText()) + 20;
			default -> 0;
		};
	}

	private int popupWidth(Opt o) {
		return Math.min(150, Controls.popupWidth(font, o.options()));
	}

	/** Appearance: two small cards in the current look - a HUD card and a card of the scoreboard. */
	private void preview(GuiGraphicsExtractor g, int x, int y, int w, int h, float a) {
		int cw = Math.min(160, (w - 36) / 2), ch = 58;
		int x1 = x + (w - 2 * cw - 12) / 2, x2 = x1 + cw + 12, py = y + (h - ch) / 2;
		GlassKit.pane(g, x1, py, cw, ch, 10);
		texts.add("Commissions", x1 + 8, py + 7, Ui.fade(0xFF000000 | Glass.lighten(Ui.accent(), 0.3f), a));
		texts.add("Mithril Miner", x1 + 8, py + 21, Ui.fade(Ui.LABEL, a));
		texts.add("45%", x1 + cw - 8 - font.width("45%"), py + 21, Ui.fade(0xFF000000 | Glass.lighten(Glass.progress(0.45f), 0.25f), a));
		Glass.progressBar(g, x1 + 8, py + 31, cw - 16, 3, 0.45f, a);
		texts.add("Umber Collector", x1 + 8, py + 38, Ui.fade(Ui.LABEL, a));
		texts.add("DONE", x1 + cw - 8 - font.width("DONE"), py + 38, Ui.fade(0xFF000000 | Ui.GREEN, a));
		Glass.progressBar(g, x1 + 8, py + 48, cw - 16, 3, 1f, a);
		int rgb = 0xFFB454;
		Theme.colorCard(g, x2, py, cw, ch, 10, rgb, 1f, Math.round(0xC0 * a));
		Glass.round(g, x2 + 8, py + 9, 5, 5, 2, Ui.argb(0xFF, rgb));
		texts.add("WALLET", x2 + 17, py + 8, Ui.fade(0xFF000000 | Theme.titleColor(rgb), a));
		texts.add("Purse", x2 + 8, py + 23, Ui.fade(Ui.SECONDARY, a));
		texts.add("3,402,520", x2 + cw - 8 - font.width("3,402,520"), py + 23, Ui.fade(0xFFFFD27A, a));
		texts.add("Bits", x2 + 8, py + 34, Ui.fade(Ui.SECONDARY, a));
		texts.add("5,000", x2 + cw - 8 - font.width("5,000"), py + 34, Ui.fade(0xFF8FD8FF, a));
		texts.add("Gems", x2 + 8, py + 45, Ui.fade(Ui.SECONDARY, a));
		texts.add("1,200", x2 + cw - 8 - font.width("1,200"), py + 45, Ui.fade(0xFF7BE3A3, a));
	}

	/** The search found nothing. */
	private void empty(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		int cy = y + h / 2 - 30;
		Symbols.draw(g, Symbols.SEARCH, x + w / 2 - 13, cy, Ui.TERTIARY, 3);
		String t = "No Results for “" + query + "”";
		texts.add(Texts.fit(font, t, w - 40), x + (w - Math.min(w - 40, font.width(t))) / 2, cy + 34, Ui.LABEL);
		String s = "Check the spelling or try a new search.";
		texts.add(s, x + (w - font.width(s)) / 2, cy + 46, Ui.SECONDARY);
	}

	/** A thin bar on the right while you scroll (it fades a moment after). */
	private void scrollbar(GuiGraphicsExtractor g, int x, int top, int bottom, float max, float at) {
		if (max <= 0) return;
		boolean recent = System.currentTimeMillis() - scrolledAt < 900 || dragging != null;
		float a = motion.fade(SCROLLBAR, recent, 6f);
		if (a < 0.02f) return;
		int track = bottom - top - 8;
		int thumb = Math.max(20, Math.round(track * track / (float) (track + max)));
		int ty = top + 4 + Math.round((track - thumb) * (at / max));
		Glass.begin();
		try {
			Glass.round(g, x, ty, 3, thumb, 1, Ui.fade(0x66FFFFFF, a));
		} finally {
			Glass.end(g);
		}
	}

	// ------------------------------------------------------------------------------------------------ menu and dialog

	private void menu(GuiGraphicsExtractor g, int mx, int my, int wx, int wy, int ww, int wh) {
		String[] items = menuOpt.options();
		int ih = items.length * 16 + 8 > height - 12 ? Math.max(10, (height - 20) / items.length) : 16; // a long list (slayer goals): tighter rows
		int h = items.length * ih + 8, w = menuW;
		int x = Math.min(menuX, wx + ww - w - 6), y = menuY;
		if (y + h > wy + wh - 6) y = Math.max(wy + 6, menuY - h - 22); // no room below: above the button
		if (y + h > height - 6) y = Math.max(6, height - 6 - h); // still too long: wherever it fits the screen
		hits.add(0, 0, width, height, H_DISMISS, 0, null);
		int chosen = menuOpt.index();
		Glass.begin();
		try {
			Glass.shadow(g, x, y, w, h, 8, 6, 0x70);
			Glass.round(g, x, y, w, h, 8, 0xF4303034, 0xF62A2A2E);
			Glass.outline(g, x, y, w, h, 8, 0x26FFFFFF);
			for (int i = 0; i < items.length; i++) {
				int iy = y + 4 + i * ih;
				boolean hov = inside(mx, my, x + 4, iy, w - 8, ih);
				if (hov) menuHover = i;
				if (i == menuHover) Glass.round(g, x + 4, iy, w - 8, ih, 5, Ui.argb(0xE0, Ui.accent()));
				if (i == chosen) Symbols.draw(g, Symbols.CHECK, x + 9, iy + (ih - 6) / 2, Ui.LABEL);
				texts.add(items[i], x + 20, iy + (ih - 8) / 2, Ui.LABEL);
				hits.add(x + 4, iy, w - 8, ih, H_MENU_ITEM, i, menuOpt);
			}
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
	}

	private void sheet(GuiGraphicsExtractor g, int mx, int my, int wx, int wy, int ww, int wh) {
		int w = 250;
		List<String> lines = Texts.wrap(font, sheetOpt.confirmText(), w - 32);
		int h = 46 + lines.size() * 10 + 30;
		int x = wx + (ww - w) / 2, y = wy + (wh - h) / 2 - 10;
		hits.add(wx, wy, ww, wh, H_NONE, 0, null);
		int bw = (w - 30) / 2, by = y + h - 28;
		Glass.begin();
		try {
			Glass.round(g, wx, wy, ww, wh, Ui.R_WINDOW + 4, 0x66000000);
			Glass.shadow(g, x, y, w, h, 12, 8, 0x90);
			Glass.round(g, x, y, w, h, 12, 0xFA2C2C30, 0xFC242428);
			Glass.outline(g, x, y, w, h, 12, 0x26FFFFFF);
			String t = sheetOpt.confirm();
			texts.add(t, x + (w - font.width(t)) / 2, y + 16, Ui.LABEL);
			for (int i = 0; i < lines.size(); i++) texts.add(lines.get(i), x + (w - font.width(lines.get(i))) / 2, y + 32 + i * 10, Ui.SECONDARY);
			Controls.button(g, font, texts, x + 12, by, bw, 18, "Cancel", Controls.Style.GRAY, motion.fade("cancel", inside(mx, my, x + 12, by, bw, 18), 10f), 1f);
			Controls.button(g, font, texts, x + w - 12 - bw, by, bw, 18, sheetOpt.confirmButton(), Controls.Style.DESTRUCTIVE, motion.fade("confirm", inside(mx, my, x + w - 12 - bw, by, bw, 18), 10f), 1f);
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
		hits.add(x + 12, by, bw, 18, H_CANCEL, 0, null);
		hits.add(x + w - 12 - bw, by, bw, 18, H_CONFIRM, 0, null);
	}

	// ================================================================================================ layout

	/** Lays the page (or the search results) out again when it, the width or what is visible has changed. */
	private void relayout(int iw, boolean searching) {
		int vis = 1;
		if (searching) for (Opt o : results) vis = vis * 31 + o.kind.ordinal();
		else for (Group gr : page.groups) for (Opt o : gr.opts()) vis = vis * 31 + (o.visible() ? 1 : 0);
		Page key = searching ? null : page;
		if (iw == laidW && vis == laidVis && key == laidPage && query.equals(laidQuery)) return;
		laidW = iw;
		laidVis = vis;
		laidPage = key;
		laidQuery = query;
		blocks.clear();
		int y;
		if (!searching) {
			blurb = page.blurb.isEmpty() ? List.of() : Texts.wrap(font, page.blurb, iw);
			y = 26 + blurb.size() * 10 + 10;
			for (Group gr : page.groups) y = add(iw, y, gr.header(), gr.footer(), gr.opts(), false);
		} else {
			blurb = List.of();
			y = 26 + 10 + 10;
			int i = 0;
			while (i < results.size()) { // one block per place: "Mining › Commissions"
				Opt first = results.get(i);
				List<Opt> same = new ArrayList<>();
				while (i < results.size() && results.get(i).owner() == first.owner() && results.get(i).group() == first.group()) same.add(results.get(i++));
				y = add(iw, y, place(first), "", same, true);
			}
		}
		contentH = y;
	}

	private int add(int iw, int y, String header, String footer, List<Opt> opts, boolean all) {
		List<Opt> shown = new ArrayList<>();
		for (Opt o : opts) if (all || o.visible()) shown.add(o);
		if (shown.isEmpty()) return y;
		Block b = new Block();
		b.header = header == null ? "" : header;
		if (!b.header.isEmpty()) {
			b.headerY = y;
			y += 13;
		}
		b.y = y;
		b.rowY = new int[shown.size()];
		b.rowH = new int[shown.size()];
		for (int i = 0; i < shown.size(); i++) {
			Opt o = shown.get(i);
			b.rows.add(o);
			b.rowY[i] = y;
			b.rowH[i] = o.kind == Opt.Kind.PREVIEW ? 76 : o.note().isEmpty() ? Ui.ROW_H : Ui.ROW_H2;
			y += b.rowH[i];
		}
		b.h = y - b.y;
		if (footer != null && !footer.isEmpty()) {
			b.footer = Texts.wrap(font, footer, iw - 12);
			b.footerY = y + 6;
			y += 6 + b.footer.size() * 10;
		}
		blocks.add(b);
		return y + 16;
	}

	/** Where a setting lives, for the search ("Mining › Commissions"; the app's name first when it holds several pages). */
	private static String place(Opt o) {
		StringBuilder s = new StringBuilder();
		Page p = o.owner();
		App a = p == null ? null : Catalog.appOf(p);
		if (a != null && a.pages.size() > 1) s.append(a.title).append(" › ");
		if (p != null && p.parent() != null) s.append(p.parent().title).append(" › ");
		if (p != null) s.append(p.title);
		if (o.group() != null && !o.group().header().isEmpty()) s.append(" › ").append(o.group().header());
		return s.toString();
	}

	private void find() {
		if (query.equals(resultsFor)) return;
		resultsFor = query;
		String q = query.strip().toLowerCase(Locale.ROOT);
		List<Opt> r = new ArrayList<>();
		if (!q.isEmpty()) for (Opt o : Catalog.all()) if (!o.locked() && o.matches(q)) r.add(o);
		results = r;
		searchLine = r.size() + (r.size() == 1 ? " result" : " results") + " for “" + query.strip() + "”  ·  Esc leaves the search";
	}

	// ================================================================================================ input

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		int i = hits.find(e.x(), e.y());
		searchFocus = false; // a click anywhere else leaves the search field (what it found stays)
		if (i < 0) {
			renaming = null;
			return super.mouseClicked(e, doubleClick);
		}
		int kind = hits.kind(i), idx = hits.index(i);
		Opt o = hits.ref(i) instanceof Opt op ? op : null;
		if (kind != H_PROFILE_RENAME && renaming != null) commitRename();
		boolean right = e.button() == 1;
		switch (kind) {
			case H_SEARCH -> {
				if (app != null) home(); // the search lives on the home screen
				searchFocus = true;
			}
			case H_CLEAR -> {
				query = "";
				searchFocus = idx == 1;
			}
			case H_DONE -> onClose();
			case H_BACK -> back();
			case H_HOME -> home();
			case H_LOGO -> tap();
			case H_PROFILES -> open(appNamed("Profiles"), null);
			case H_APP -> {
				App a = (App) hits.ref(i);
				if (right) pin(a);
				else open(a, null);
			}
			case H_APPTAB -> {
				if (idx >= 0 && idx < app.pages.size()) go(app.pages.get(idx), idx > app.pages.indexOf(page) ? 1 : -1);
				click(1.1f);
			}
			case H_ACCENT -> {
				GlassConfig.get().accent = Catalog.accents()[idx];
				Opt.dirty = true;
				click(1.1f);
			}
			case H_DENSITY -> {
				draggingDensity = true;
				dragX = idx;
				dragW = hits.w(i) - 12;
				setDensity(e.x());
			}
			case H_PROFILE_ROW -> {
				GlassConfig.save();
				Profiles.switchTo((String) hits.ref(i));
				settingsReplaced();
				click(1.2f);
			}
			case H_PROFILE_RENAME -> {
				String id = (String) hits.ref(i);
				Profiles.Profile p = Profiles.active();
				renaming = id;
				renameText = p != null && p.id.equals(id) ? p.name : "";
			}
			case H_PROFILE_DEL -> {
				String id = (String) hits.ref(i);
				String name = "";
				for (Profiles.Profile p : Profiles.list()) if (p.id.equals(id)) name = p.name;
				sheetOpt = Catalog.danger("Delete", () -> Profiles.delete(id)).confirm("Delete “" + name + "”?",
						"This profile and its settings are deleted. Your own data stays. This cannot be undone.", "Delete");
			}
			case H_PROFILE_COLOR -> {
				Profiles.Profile p = Profiles.active();
				if (p != null) Profiles.recolor(p.id, Profiles.COLORS[idx]);
				click(1.1f);
			}
			case H_TEMPLATE -> {
				GlassConfig.save();
				Profiles.create(TEMPLATES[idx]);
				settingsReplaced();
				click(1.25f);
			}
			case H_DISMISS -> menuOpt = null;
			case H_MENU_ITEM -> {
				menuOpt.pick(idx);
				menuOpt = null;
				click(1.1f);
			}
			case H_CANCEL -> sheetOpt = null;
			case H_CONFIRM -> {
				Opt s = sheetOpt;
				sheetOpt = null;
				s.run();
				GlassConfig.save();
				click(0.8f);
			}
			case H_NONE -> {
			}
			case H_ROW -> activate(o);
			case H_SEGMENT, H_SWATCH -> {
				o.pick(idx);
				click(1.1f);
			}
			case H_MENU -> {
				menuOpt = o;
				menuW = Math.max(hits.w(i), Controls.popupWidth(font, o.options()) + 12);
				menuX = hits.x(i);
				menuY = hits.y(i) + hits.h(i) + 3;
				menuHover = o.index();
			}
			case H_SLIDER -> {
				dragging = o;
				dragX = idx;
				dragW = Controls.SLIDER_W;
				o.setFrac((float) ((e.x() - dragX) / dragW));
			}
			case H_STEP -> {
				o.stepBy(idx);
				click(idx < 0 ? 0.9f : 1.15f);
			}
			case H_KEY -> listening = listening == o ? null : o;
			default -> {
				return false;
			}
		}
		return true;
	}

	/** The glass density from the Look widget's slider (15 % to 100 %, in steps of 5). */
	private void setDensity(double mouseX) {
		float f = Ui.clamp01((float) ((mouseX - dragX) / Math.max(1, dragW)));
		GlassConfig.get().glassOpacity = Math.round((0.15f + 0.85f * f) * 20f) / 20f;
		Opt.dirty = true;
	}

	/** Pins an app to the dock, or takes it off (right-click); the dock holds five. */
	private void pin(App a) {
		List<String> dock = GlassConfig.get().dockApps;
		if (dock.remove(a.title)) click(0.85f);
		else if (dock.size() < 5) {
			dock.add(a.title);
			click(1.2f);
		} else {
			dev.skyglass.gui.LuckShow.say("The dock holds five", 0xFF9F0A);
			return;
		}
		Opt.dirty = true;
	}

	/** A click on a whole row: a switch flips, a button runs (or asks first), a link opens its page or screen. */
	private void activate(Opt o) {
		switch (o.kind) {
			case SWITCH -> {
				o.toggle();
				click(o.on() ? 1.15f : 0.9f);
			}
			case BUTTON -> {
				if (o.confirm() != null) sheetOpt = o;
				else {
					o.run();
					click(1f);
				}
			}
			case LINK -> {
				if (!query.isEmpty()) { // from the search into the page: open its app on it
					query = "";
					open(Catalog.appOf(o.page()), o.page());
				} else go(o.page(), 1);
			}
			case FOLD -> {
				o.run();
				click(o.on() ? 1.15f : 0.9f);
			}
			case SCREEN -> {
				GlassConfig.save();
				resumeApp = app == null ? null : app.title;
				resumePage = page == null ? null : page.title;
				minecraft.gui.setScreen(o.open(this));
			}
			default -> {
			}
		}
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (draggingDensity) {
			setDensity(e.x());
			return true;
		}
		if (dragging != null) {
			dragging.setFrac((float) ((e.x() - dragX) / dragW));
			return true;
		}
		return super.mouseDragged(e, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		if (draggingDensity || dragging != null) {
			draggingDensity = false;
			dragging = null;
			return true;
		}
		return super.mouseReleased(e);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		if (menuOpt != null || sheetOpt != null) return true;
		if (app == null && query.isEmpty()) homeScrollTarget -= (float) sy * 34f;
		else scrollTarget -= (float) sy * 34f;
		scrolledAt = System.currentTimeMillis();
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		int k = e.key();
		if (listening != null) {
			listening.bindKey(k == InputConstants.KEY_ESCAPE ? -1 : k);
			listening = null;
			GlassConfig.save();
			return true;
		}
		if (sheetOpt != null) {
			if (k == InputConstants.KEY_ESCAPE) sheetOpt = null;
			return true;
		}
		if (menuOpt != null) {
			int n = menuOpt.options().length;
			if (k == InputConstants.KEY_ESCAPE) menuOpt = null;
			else if (k == InputConstants.KEY_DOWN) menuHover = (menuHover + 1) % n;
			else if (k == InputConstants.KEY_UP) menuHover = (menuHover - 1 + n) % n;
			else if (k == InputConstants.KEY_RETURN || k == InputConstants.KEY_SPACE) {
				if (menuHover >= 0) menuOpt.pick(menuHover);
				menuOpt = null;
			}
			return true;
		}
		if (renaming != null) { // typing a profile's name
			if (k == InputConstants.KEY_ESCAPE) renaming = null;
			else if (k == InputConstants.KEY_RETURN || k == InputConstants.KEY_NUMPADENTER) commitRename();
			else if (k == InputConstants.KEY_BACKSPACE && !renameText.isEmpty()) renameText = renameText.substring(0, renameText.offsetByCodePoints(renameText.length(), -1));
			return true;
		}
		if (searchFocus) { // in the search field: these keys belong to it
			if (k == InputConstants.KEY_ESCAPE) {
				query = "";
				searchFocus = false;
				return true;
			}
			if (k == InputConstants.KEY_RETURN || k == InputConstants.KEY_NUMPADENTER) {
				searchFocus = false;
				return true;
			}
			if (e.isPaste()) {
				paste(minecraft.keyboardHandler.getClipboard());
				return true;
			}
			if (e.isCopy() || e.isCut()) {
				if (!query.isEmpty()) minecraft.keyboardHandler.setClipboard(query);
				if (e.isCut()) query = "";
				return true;
			}
			if (e.isSelectAll()) return true;
			if (k == InputConstants.KEY_BACKSPACE || k == InputConstants.KEY_DELETE) {
				if (!query.isEmpty()) {
					query = e.hasControlDown() || k == InputConstants.KEY_DELETE ? "" : query.substring(0, query.offsetByCodePoints(query.length(), -1));
					scrollTarget = scroll = 0;
				}
				return true;
			}
		} else if (e.hasControlDown() && k == InputConstants.KEY_F) { // Ctrl+F: into the search field (on the home screen)
			if (app != null) home();
			searchFocus = true;
			return true;
		}
		if (k == InputConstants.KEY_ESCAPE) {
			if (!query.isEmpty()) query = "";
			else if (app != null) back();
			else onClose();
			return true;
		}
		if ((k == InputConstants.KEY_LEFT || k == InputConstants.KEY_RIGHT) && hoverOpt != null) {
			int dir = k == InputConstants.KEY_LEFT ? -1 : 1;
			switch (hoverOpt.kind) {
				case SLIDER, STEPPER -> hoverOpt.stepBy(dir);
				case SEGMENTED -> hoverOpt.pick(hoverOpt.index() + dir);
				case SWATCHES -> hoverOpt.pick(Math.max(0, hoverOpt.index()) + dir);
				default -> {
				}
			}
			return true;
		}
		if ((k == InputConstants.KEY_UP || k == InputConstants.KEY_DOWN) && query.isEmpty() && app != null && page != null && page.parent() == null && app.pages.size() > 1) {
			int at = app.pages.indexOf(page), next = Math.max(0, Math.min(app.pages.size() - 1, at + (k == InputConstants.KEY_UP ? -1 : 1)));
			if (next != at) go(app.pages.get(next), next > at ? 1 : -1);
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public boolean charTyped(CharacterEvent e) {
		if (listening != null || sheetOpt != null || menuOpt != null) return true;
		if (renaming != null) {
			if (e.isAllowedChatCharacter() && renameText.length() < 20) renameText += e.codepointAsString();
			return true;
		}
		if (!searchFocus) return false;
		if (!e.isAllowedChatCharacter()) return false;
		if (query.length() < 32) {
			query += e.codepointAsString();
			scrollTarget = scroll = 0;
		}
		return true;
	}

	private void commitRename() {
		if (renaming != null && !renameText.isBlank()) Profiles.rename(renaming, renameText);
		renaming = null;
	}

	/** Ctrl+V in the search field: the clipboard's text behind what is there (one line, at most 32 characters in all). */
	private void paste(String clip) {
		if (clip == null || clip.isEmpty()) return;
		StringBuilder b = new StringBuilder(query);
		for (int i = 0; i < clip.length() && b.length() < 32;) {
			int cp = clip.codePointAt(i);
			i += Character.charCount(cp);
			if (cp == '\n' || cp == '\r' || cp == '\t') cp = ' ';
			if (net.minecraft.util.StringUtil.isAllowedChatCharacter(cp)) b.appendCodePoint(cp);
		}
		query = b.toString().stripLeading();
		scrollTarget = scroll = 0;
	}

	@Override
	public void onClose() {
		commitRename();
		GlassConfig.save();
		Profiles.saveActive(); // the active profile keeps what was changed
		Opt.dirty = false;
		minecraft.gui.setScreen(parent);
	}

	/** The settings anew on the app and page they are on (1.59.39): after a screen opened from here changed a list of the catalog. */
	Screen reopened() {
		resumeApp = app == null ? null : app.title;
		resumePage = page == null ? null : page.title;
		return new SettingsScreen(parent);
	}

	// ================================================================================================ helpers

	/** Opens an app (on {@code at}, or its first page); null: nothing. */
	private void open(App a, Page at) {
		if (a == null) return;
		app = a;
		page = at != null ? at : a.pages.isEmpty() ? null : a.pages.get(0);
		pageDir = 1;
		motion.snap(PAGE, 0.4f);
		menuOpt = null;
		listening = null;
		renaming = null;
		scroll = scrollTarget = 0;
		laidPage = null;
		click(1.05f);
	}

	private void home() {
		app = null;
		page = null;
		menuOpt = null;
		listening = null;
		renaming = null;
		motion.snap(VIEW, 0.5f);
	}

	private void go(Page p, int dir) {
		if (p == null) return;
		if (p != page) {
			pageDir = dir == 0 ? 1 : dir;
			motion.snap(PAGE, dir == 0 ? 0.55f : 0f);
		}
		page = p;
		menuOpt = null;
		listening = null;
		scroll = scrollTarget = 0;
	}

	/** Back: from a sub page to its page, from an app to the home screen. */
	private void back() {
		if (page != null && page.parent() != null) go(page.parent(), -1);
		else home();
	}

	/** A page by its title in the open app (sub pages included). */
	private Page findPage(String title) {
		if (title == null || app == null) return null;
		Page p = Catalog.page(title);
		return p != null && app.holds(p) ? p : null;
	}

	/** A hit for a part of a row, cut to the visible content. */
	private void clipHit(int x, int y, int w, int h, int top, int bottom, int kind, int index, Object ref) {
		int y0 = Math.max(y, top), y1 = Math.min(y + h, bottom);
		if (y1 > y0) hits.add(x, y0, w, y1 - y0, kind, index, ref);
	}

	private static boolean inside(int mx, int my, int x, int y, int w, int h) {
		return mx >= x && my >= y && mx < x + w && my < y + h;
	}

	/** The clicks on the SkyGlass logo, for the soft cheats' lock: when each of the last fifteen came. */
	private final long[] taps = new long[15];
	private int tapCount;

	/**
	 * A click on the SkyGlass logo (2.0, since 2.4 on the home screen's header): fifteen within two seconds unlock the soft cheats - their
	 * settings appear and they work as set - and fifteen more lock them again (world/Soft). A rising tone says unlocked, a falling one locked.
	 */
	private void tap() {
		long now = System.currentTimeMillis();
		taps[tapCount % taps.length] = now;
		tapCount++;
		if (tapCount < taps.length || now - taps[tapCount % taps.length] > 2000) return; // the oldest of the last fifteen is too long ago
		tapCount = 0;
		boolean on = dev.skyglass.world.Soft.toggle();
		resultsFor = null; // what the search may find has changed
		laidPage = null;
		menuOpt = null;
		listening = null;
		if (minecraft != null && minecraft.player != null) {
			minecraft.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.5f, on ? 1.4f : 0.7f);
		}
		App general = appNamed("General");
		if (general != null) open(general, null); // where the soft cheats' own group is (and is gone again when locked)
	}

	private void click(float pitch) {
		if (minecraft != null && minecraft.player != null) minecraft.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.22f, pitch);
	}
}
