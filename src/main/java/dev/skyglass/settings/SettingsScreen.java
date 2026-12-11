package dev.skyglass.settings;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.config.Profiles;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Theme;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Hits;
import dev.skyglass.ui.Motion;
import dev.skyglass.ui.Signs;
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
 * SkyGlass's settings (/sg): a window with a sidebar and the chosen category on the right (2.4.1, asked for: not like a phone - the
 * categories stay in the sidebar on the left).
 * <ul>
 * <li><b>Sidebar</b>: on top a round profile picture - your skin's face in the colour of the active profile - with your name and the
 * profile (a click opens the profiles); the search; then the categories (the apps of {@link Catalog#home}: their own icons) under
 * small headings; at the foot SkyGlass and its version (About).</li>
 * <li><b>A category</b>: its page - title, groups of rows with switches, segments, sliders, steppers, pop-up menus and colour dots; a
 * category with several pages switches them with a segmented control on top; sub pages one level deeper.</li>
 * <li><b>Profiles</b>: whole sets of settings to switch between (config/Profiles): rename, colour, delete, new ones from templates.</li>
 * </ul>
 * Everything comes from the {@link Catalog}; this class lays it out and draws it with the design system ({@code dev.skyglass.ui}). In the
 * Classic theme (6.12.2026, asked for: modern) the same window flat and matte: the sidebar a step darker with symbols in one colour, and over the
 * rows a head that stays - the category, its sentence and main switch, its pages as words over a line.
 * <p>
 * Keys: a click on the search field (or Ctrl+F) puts you in it; only then typing searches, Ctrl+V pastes, Enter leaves the field, Esc
 * leaves it and clears the search. Outside it: Esc closes a menu, then clears the search, then goes back from a sub page, then closes;
 * up / down change the category; left / right move the slider, stepper or segments under the mouse. Fifteen clicks on SkyGlass at the
 * foot of the sidebar within two seconds lock or unlock the soft cheats (2.0).
 */
public final class SettingsScreen extends Screen {
	private static final int H_CLEAR = 3, H_DONE = 4, H_BACK = 5, H_SEARCH = 6, H_ROW = 10, H_SEGMENT = 11, H_MENU = 12, H_SLIDER = 13, H_STEP = 14,
			H_SWATCH = 15, H_KEY = 16, H_MENU_ITEM = 20, H_DISMISS = 21, H_CANCEL = 22, H_CONFIRM = 23, H_NONE = 24, H_APP = 30,
			H_APPTAB = 32, H_LOGO = 36, H_PROFILE_ROW = 37, H_PROFILE_RENAME = 38, H_PROFILE_DEL = 39, H_PROFILE_COLOR = 40, H_TEMPLATE = 41,
			H_PROFILES = 42;
	private static final Object OPEN = new Object(), PAGE = new Object(), SCROLLBAR = new Object();
	private static final int HEADER_H = 34, ROW = 20;

	/** The category and page shown last (the settings open there again). */
	private static String rememberedApp, rememberedPage;

	private final Screen parent;
	private final Motion motion = new Motion();
	private final Texts texts = new Texts();
	private final Hits hits = new Hits();

	/** The category that is open (never null) and its page (null in Profiles). */
	private App app;
	private Page page;
	private float pageDir = 1;
	private String query = "";
	private boolean searchFocus;
	private float scroll, scrollTarget, sideScroll, sideScrollTarget;
	private long scrolledAt, savedAt;

	private Opt menuOpt, sheetOpt, listening, dragging, hoverOpt;
	private int menuX, menuY, menuW, menuHover = -1;
	private int dragX, dragW;
	/** The profile whose name is being typed (null: none), and the text so far. */
	private String renaming;
	private String renameText = "";

	/** One group as laid out: positions relative to the top of the scrolling content. */
	private static final class Block {
		String header = "";
		/** The colour of the dot before the heading: the category's. */
		int rgb = Ui.GRAY;
		final List<Opt> rows = new ArrayList<>();
		int[] rowY, rowH;
		List<String> footer = List.of();
		int headerY, y, h, footerY;
	}

	private final List<Block> blocks = new ArrayList<>();
	private List<String> blurb = List.of();
	/**
	 * 5.2 (asked for: a more beautiful, modern settings app): a page of the sidebar opens with a card - its category's icon, its title
	 * and sentence, and for an island or skill the main switch with how many of its features are on. Sub pages keep the plain title.
	 */
	private boolean hero;
	private int heroH, masterFooterY;
	private List<String> masterFooter = List.of();
	private static final int HERO_PAD = 12, HERO_ICON = 32;
	private Page laidPage;
	private String laidQuery = "";
	private int laidW = -1, laidVis, contentH;
	private List<Opt> results = List.of();
	private String resultsFor;
	private String searchLine = "";

	/** The setting the app was opened on (4.25): scrolled to, and lit for a moment. */
	private Opt spot;
	private long spotAt;
	private boolean spotScroll;

	/** The settings app on the page of {@code o}, with that setting in view. */
	static SettingsScreen at(Screen parent, Opt o) {
		SettingsScreen s = new SettingsScreen(parent);
		App a = Catalog.appOf(o.owner());
		if (a != null) {
			s.app = a;
			s.page = o.owner();
			s.spot = o;
			s.spotScroll = true;
		}
		return s;
	}

	/** Opens that page (the pictures of the themes: look/LookTest). */
	void show(Page p) {
		App a = Catalog.appOf(p);
		if (a == null) return;
		app = a;
		page = p;
	}

	public SettingsScreen(Screen parent) {
		super(Component.literal("SkyGlass Settings"));
		this.parent = parent;
		if (Catalog.stale()) Catalog.rebuild(); // a list grew while playing (the hunting ESP's mobs): the pages are built anew
		app = appNamed(rememberedApp);
		if (app == null) app = Catalog.apps().get(0);
		page = findPage(rememberedPage);
		if (page == null && !app.pages.isEmpty()) page = app.pages.get(0);
		motion.snap(OPEN, 0f);
	}

	// ================================================================================================ drawing

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		if (Theme.classic()) {
			g.fill(0, 0, width, height, 0x94000000);
			return;
		}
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
		// 5.2: a little more room - the page cards and the tabs need it
		int ww = Math.min(800, width - 24), wh = Math.min(500, height - 24);
		int wx = (width - ww) / 2, wy = (height - wh) / 2;
		int sw = Math.max(136, Math.min(188, Math.round(ww * 0.25f)));
		float open = motion.spring(OPEN, 1f);
		float s = 0.965f + 0.035f * open;
		g.pose().pushMatrix();
		g.pose().translate(width / 2f, height / 2f);
		g.pose().scale(s, s);
		g.pose().translate(-width / 2f, -height / 2f);
		window(g, wx, wy, ww, wh, sw);
		sidebar(g, mx, my, wx, wy, sw, wh, now);
		appView(g, mx, my, wx + sw + 1, wy, ww - sw - 1, wh, now);
		if (menuOpt != null) menu(g, mx, my, wx, wy, ww, wh);
		if (sheetOpt != null) sheet(g, mx, my, wx, wy, ww, wh);
		g.pose().popMatrix();
	}

	/** The window: dense glass, the sidebar a shade lighter, a fine line between them. Classic: matte, the sidebar a step darker. */
	private void window(GuiGraphicsExtractor g, int x, int y, int w, int h, int sw) {
		Glass.begin();
		try {
			Glass.window(g, x, y, w, h);
			float hh = Ui.hair();
			int line = Theme.classic() ? Theme.F_LINE : 0x1EFFFFFF;
			Glass.quad(g, x + sw, y + 1, line, x + sw, y + h - 1, line, x + sw + hh, y + h - 1, line, x + sw + hh, y + 1, line);
		} finally {
			Glass.end(g);
		}
		g.enableScissor(x, y, x + sw, y + h); // the sidebar's own field, square on the right
		Glass.begin();
		try {
			if (Theme.classic()) Glass.flat(g, x + 0.5f, y + 0.5f, sw + 12, h - 1, 7.5f, Theme.F_SIDE, 0, 1f);
			else Glass.round(g, x + 1, y + 1, sw + Ui.R_WINDOW, h - 2, Ui.R_WINDOW - 1, 0x0BFFFFFF);
		} finally {
			Glass.end(g);
		}
		g.disableScissor();
	}

	// ------------------------------------------------------------------------------------------------ sidebar

	private void sidebar(GuiGraphicsExtractor g, int mx, int my, int x, int y, int sw, int h, long now) {
		int fx = x + 10, fw = sw - 20;
		boolean searching = !query.isEmpty();
		// the profile: your face in a ring of the profile's colour, your name, the profile
		Profiles.Profile prof = Profiles.active();
		int pc = prof == null ? Ui.BLUE : prof.color;
		int py = y + 10, ph = 34, av = 24;
		boolean inProfiles = app.profiles() && !searching;
		float phv = motion.fade("profile", inside(mx, my, fx - 2, py, fw + 4, ph), 10f);
		int ax = fx + 2, ay = py + (ph - av) / 2;
		Glass.begin();
		try {
			if (Theme.classic()) Glass.flat(g, fx - 2, py, fw + 4, ph, 6, Theme.F_HOT, 0, inProfiles ? 1f : phv);
			else if (inProfiles) selected(g, fx - 2, py, fw + 4, ph);
			else {
				// 5.2: the profile is a card of its own, in a breath of the profile's colour
				Glass.round(g, fx - 2, py, fw + 4, ph, Ui.R_HOVER + 2, Ui.argb(0x22, pc), 0x0AFFFFFF);
				Glass.outline(g, fx - 2, py, fw + 4, ph, Ui.R_HOVER + 2, 0x14FFFFFF);
				if (phv > 0.01f) Glass.round(g, fx - 2, py, fw + 4, ph, Ui.R_HOVER + 2, Ui.fade(Ui.HOVER, phv));
			}
			Glass.round(g, ax, ay, av, av, Theme.classic() ? 6 : av / 2, Ui.argb(0xFF, Glass.lerp(0xFF000000 | pc, 0xFF000000, 0.35f) & 0xFFFFFF));
		} finally {
			Glass.end(g);
		}
		boolean face = face(g, ax + 4, ay + 4, av - 8);
		if (!Theme.classic()) { // in Classic the picture stays square
			Glass.begin();
			try {
				// the ring covers the face's corners: it looks round; its colour is the profile's
				Glass.ring(g, ax + av / 2f, ay + av / 2f, (av - 8) / 2f, av / 2f + 0.5f, Ui.argb(0xFF, Glass.lerp(0xFF000000 | pc, 0xFF000000, 0.35f) & 0xFFFFFF));
				Glass.ring(g, ax + av / 2f, ay + av / 2f, av / 2f - 1.6f, av / 2f, Ui.argb(0xFF, Glass.lighten(pc, 0.1f)));
			} finally {
				Glass.end(g);
			}
		}
		String player = minecraft != null && minecraft.player != null ? minecraft.player.getGameProfile().name() : minecraft != null ? minecraft.getUser().getName() : "You";
		if (!face) {
			String initial = player.isEmpty() ? "?" : player.substring(0, 1).toUpperCase(Locale.ROOT);
			texts.add(initial, ax + av / 2 - font.width(initial) / 2, ay + av / 2 - 4, 0xFFFFFFFF);
		}
		texts.add(Texts.fit(font, player, fw - av - 10), ax + av + 7, py + 7, Ui.LABEL);
		String pn = prof == null ? "Main" : prof.name;
		texts.add(Texts.fit(font, pn, fw - av - 10), ax + av + 7, py + 19, Theme.classic() ? Ui.SECONDARY : inProfiles ? 0xE0FFFFFF : 0xFF000000 | Glass.lighten(pc, 0.25f));
		hits.add(fx - 2, py, fw + 4, ph, H_PROFILES, 0, null);

		// the search
		int sy = py + ph + 8, sh = 18;
		int clear;
		Glass.begin();
		try {
			clear = Controls.search(g, font, texts, fx, sy, fw, sh, query, searchFocus ? "Type to search" : "Search", searchFocus, (now / 530) % 2 == 0,
					motion.fade("search", searchFocus || inside(mx, my, fx, sy, fw, sh), 10f));
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
		hits.add(fx, sy, fw, sh, H_SEARCH, 0, null);
		if (clear >= 0) hits.add(clear - 2, sy, 14, sh, H_CLEAR, 1, null);

		// the categories, under their headings
		int top = sy + sh + 6, footH = 26, bottom = y + h - footH - 4;
		float max = Math.max(0, sideHeight() - (bottom - top));
		sideScrollTarget = Math.max(0, Math.min(max, sideScrollTarget));
		sideScroll += (sideScrollTarget - sideScroll) * (1f - (float) Math.exp(-motion.dt() * 16f));
		List<float[]> icons = new ArrayList<>(); // x, y, icon, alpha: drawn after the glass
		g.enableScissor(x, top, x + sw, bottom);
		Glass.begin();
		try {
			int ly = top - Math.round(sideScroll);
			for (App.Section sec : Catalog.home()) {
				ly += 6;
				// 5.2: in capitals and a shade lighter, like the headings of the groups; Classic: quiet, as they are written
				boolean flat = Theme.classic();
				texts.add(Texts.fit(font, flat ? sec.title() : sec.title().toUpperCase(Locale.ROOT), fw - 4), fx + 2, ly, flat ? 0xFF6E7683 : 0xFF7C8494);
				ly += 13;
				for (App a : sec.apps()) {
					if (a.profiles()) continue; // the profiles open from the picture on top
					if (ly + ROW > top && ly < bottom) {
						boolean sel = !searching && a == app;
						boolean hov = inside(mx, my, fx - 2, ly, fw + 4, ROW) && my >= top && my < bottom;
						float hv = motion.fade(a, hov, 10f);
						boolean off = a.off();
						int offW = off ? font.width("Off") + 6 : 0;
						if (flat) { // a matte field under the open one, its symbol in the accent
							Glass.flat(g, fx - 2, ly, fw + 4, ROW, Ui.R_CONTROL, Theme.F_HOT, 0, sel ? 1f : hv * 0.6f);
							icons.add(new float[] {fx + 4, ly + 4, a.icon, off && !sel ? 0.5f : 1f, sel ? 1 : hv * 0.5f});
							texts.add(Texts.fit(font, a.title, fw - 26 - offW), fx + 23, ly + 6, sel ? Ui.LABEL : Ui.fade(Glass.lerp(0xFFA9B1BD, 0xFFE6E9EE, hv), off ? 0.6f : 1f));
						} else {
							if (sel) selected(g, fx - 2, ly, fw + 4, ROW);
							else if (hv > 0.01f) Glass.round(g, fx - 2, ly, fw + 4, ROW, Ui.R_HOVER, Ui.fade(Ui.HOVER, hv));
							icons.add(new float[] {fx + 2, ly + 2, a.icon, off && !sel ? 0.55f : 1f, 0});
							texts.add(Texts.fit(font, a.title, fw - 26 - offW), fx + 22, ly + 6, sel ? Ui.LABEL : 0xFFDDE2EA);
						}
						if (off) texts.add("Off", fx + fw - 2 - font.width("Off"), ly + 6, sel ? 0xC0FFFFFF : Ui.TERTIARY);
						if (a.title.equals("About") && dev.skyglass.data.UpdateCheck.available()) Glass.round(g, fx + fw - 9, ly + 7, 6, 6, 3, 0xFFFF453A);
						hits.add(fx - 2, Math.max(ly, top), fw + 4, Math.min(ly + ROW, bottom) - Math.max(ly, top), H_APP, 0, a);
					}
					ly += ROW + 1;
				}
			}
		} finally {
			Glass.end(g);
		}
		for (float[] ic : icons) {
			if (Theme.classic()) App.glyph(g, (int) ic[2], ic[0], ic[1], 12, Ui.fade(ic[4] >= 1 ? 0xFF000000 | Glass.lighten(Ui.accent(), 0.1f) : Glass.lerp(0xFF8A929F, 0xFFE6E9EE, ic[4] * 2), ic[3]));
			else App.draw(g, (int) ic[2], ic[0], ic[1], 16, Ui.fade(0xFFFFFFFF, ic[3]));
		}
		texts.flush(g, font);
		g.disableScissor();

		// the foot: SkyGlass and its version (fifteen quick clicks lock or unlock the soft cheats)
		int fy = y + h - footH - 2;
		Glass.begin();
		try {
			Controls.separator(g, fx, fx + fw, fy - 2, 1f);
			float hv = motion.fade("logo", inside(mx, my, fx - 2, fy, fw + 4, footH - 2), 10f);
			if (hv > 0.01f) Glass.round(g, fx - 2, fy, fw + 4, footH - 2, Ui.R_HOVER, Ui.fade(Ui.HOVER, hv));
		} finally {
			Glass.end(g);
		}
		texts.add("SkyGlass", fx + 22, fy + 3, Ui.LABEL);
		texts.add("Version " + dev.skyglass.SkyGlass.version(), fx + 22, fy + 13, Ui.SECONDARY);
		texts.flush(g, font);
		dev.skyglass.gui.Logo.draw(g, fx + 1, fy + 3, 16);
		hits.add(fx - 2, fy, fw + 4, footH - 2, H_LOGO, 0, null);
	}

	/** The chosen line of the sidebar: the accent running out to the right, a rail of it on the left. */
	private static void selected(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		int accent = Ui.accent(), rail = Ui.argb(0xFF, accent);
		Glass.shape(g, x, y, w, h, Ui.R_HOVER, (px, py) -> Ui.argb(Math.round(0x58 - 0x48 * (px - x) / w), accent));
		Glass.shape(g, x, y + 4, 1.5f, h - 8, 0.7f, (px, py) -> rail);
	}

	/** Your skin's face ({@code size} pixels, the hat layer on it); false when it is not known yet (then your first letter shows). */
	private boolean face(GuiGraphicsExtractor g, int x, int y, int size) {
		if (minecraft == null || minecraft.player == null || minecraft.getConnection() == null) return false;
		net.minecraft.client.multiplayer.PlayerInfo info = minecraft.getConnection().getPlayerInfo(minecraft.player.getUUID());
		if (info == null) return false;
		net.minecraft.client.gui.components.PlayerFaceExtractor.extractRenderState(g, info.getSkin().body().texturePath(), x, y, size, true, false, 0xFFFFFFFF);
		return true;
	}

	private int sideHeight() {
		int hgt = 0;
		for (App.Section sec : Catalog.home()) {
			hgt += 19;
			for (App a : sec.apps()) if (!a.profiles()) hgt += ROW + 1;
		}
		return hgt + 4;
	}

	private static App appNamed(String title) {
		if (title == null) return null;
		title = switch (title) { // the names the categories had before (the settings open where they were left)
			case "Screen", "HUD & Widgets" -> "HUD";
			case "Travel", "Waypoints" -> "Navigation";
			case "Look", "Visuals" -> "Appearance";
			case "Chroma" -> "Roles";
			default -> title;
		};
		for (App a : Catalog.apps()) if (a.title.equals(title)) return a;
		return null;
	}

	// ------------------------------------------------------------------------------------------------ a category

	private void appView(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h, long now) {
		boolean searching = !query.isEmpty();
		int top = y + HEADER_H, bottom = y + h - 6;
		if (Theme.classic()) {
			top = flatHead(g, mx, my, x, y, w);
			if (searching) results(g, mx, my, x, top, w, bottom, now);
			else if (app.profiles()) profilesView(g, mx, my, x, top, w, bottom, now);
			else content(g, mx, my, x, top, w, bottom, now);
			return;
		}
		if (searching) results(g, mx, my, x, top, w, bottom, now);
		else if (app.profiles()) profilesView(g, mx, my, x, top, w, bottom, now);
		else {
			// a category with several pages: a segmented control on top to switch them
			if (app.pages.size() > 1 && page.parent() == null) {
				String[] items = new String[app.pages.size()];
				for (int i = 0; i < items.length; i++) items[i] = app.pages.get(i).title;
				int sgw = Math.min(w - 40, Controls.segmentedWidth(font, items)), sx = x + (w - sgw) / 2;
				int chosen = app.pages.indexOf(page);
				float seg = (sgw - 4) / (float) items.length;
				int hov = inside(mx, my, sx, top, sgw, Controls.CONTROL_H) ? Math.min(items.length - 1, (int) ((mx - sx - 2) / seg)) : -1;
				Glass.begin();
				try {
					Controls.segmented(g, font, texts, sx, top, sgw, items, motion.spring("apptab", chosen), chosen, hov, 1f);
				} finally {
					Glass.end(g);
				}
				texts.flush(g, font);
				for (int i = 0; i < items.length; i++) hits.add(Math.round(sx + 2 + i * seg), top, Math.round(seg), Controls.CONTROL_H, H_APPTAB, i, null);
				top += Controls.CONTROL_H + 8;
			}
			content(g, mx, my, x, top, w, bottom, now);
		}
		header(g, mx, my, x, y, w, now);
	}

	/**
	 * Classic: the head that stays over the rows - back from a sub page, the category large, the page's sentence, its main switch and how many of
	 * its features are on, the cross that closes; a category's pages as words on the line under it, the open one white over a stroke of the
	 * accent that glides. Gives back where the rows begin.
	 */
	private int flatHead(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w) {
		boolean searching = !query.isEmpty(), sub = !searching && page != null && page.parent() != null;
		int pad = Math.max(14, Math.min(26, Math.round(w * 0.05f))), ix = x + pad, right = x + w - pad, ty = y + 15;
		if (searching) find();
		Opt m = searching || sub || page == null ? null : page.master();
		String title = searching ? "Search" : page == null || sub ? page == null ? app.title : page.title : app.title;
		String say = searching ? searchLine : page == null ? PROFILES : page.blurb;
		int cross = 17, cx = right - cross, cy = y + 12;
		Glass.begin();
		try {
			float hv = motion.fade("done", inside(mx, my, cx - 2, cy - 2, cross + 4, cross + 4), 12f);
			Controls.plate(g, cx, cy, cross, cross, Theme.F_HOT, hv, 1f);
			Symbols.draw(g, Symbols.XMARK, cx + 6, cy + 6, Glass.lerp(Ui.SECONDARY, Ui.LABEL, hv));
			hits.add(cx - 2, cy - 2, cross + 4, cross + 4, H_DONE, 0, null);
			if (sub || searching) { // back: where one came from, over the title
				String back = searching ? app.title : page.parent().title;
				int bw = font.width(back) + 9;
				float bv = motion.fade("back", inside(mx, my, ix - 3, ty - 4, bw + 6, 15), 12f);
				int c = Glass.lerp(Ui.SECONDARY, 0xFF000000 | Glass.lighten(Ui.accent(), 0.2f), bv);
				Symbols.draw(g, Symbols.CHEVRON_LEFT, ix, ty, c);
				texts.add(back, ix + 8, ty, c);
				hits.add(ix - 3, ty - 4, bw + 6, 15, searching ? H_CLEAR : H_BACK, 0, null);
				ty += 15;
			}
			int room = cx - 10 - ix - (m == null ? 0 : Controls.SWITCH_W + HERO_STATE);
			texts.add(Texts.fit(font, title, room / 2), ix, ty, Ui.LABEL, 2);
			ty += 22;
			for (String l : say == null || say.isEmpty() ? List.<String>of() : Texts.wrap(font, say, Math.max(60, right - ix))) {
				texts.add(l, ix, ty, Ui.SECONDARY);
				ty += 10;
			}
			if (m != null) { // on one line with the cross
				int on = 0, all = 0;
				for (Opt f : page.features()) {
					if (f.locked()) continue;
					all++;
					if (f.on()) on++;
				}
				int sx = cx - 12 - Controls.SWITCH_W, sy = cy + 1;
				String state = !m.on() ? "All rest" : on + " of " + all + " on";
				texts.add(state, sx - 8 - font.width(state), sy + 4, m.on() ? Ui.SECONDARY : Ui.TERTIARY);
				boolean over = inside(mx, my, sx - 4, sy - 4, Controls.SWITCH_W + 8, Controls.SWITCH_H + 8) && menuOpt == null && sheetOpt == null;
				if (over) hoverOpt = m;
				Controls.toggle(g, sx, sy, motion.spring(m, m.on() ? 1f : 0f), 1f);
				hits.add(sx - 4, sy - 4, Controls.SWITCH_W + 8, Controls.SWITCH_H + 8, H_ROW, 0, m);
			}
			ty += 8;
			if (!searching && !sub && app.pages.size() > 1) {
				int n = app.pages.size(), chosen = Math.max(0, app.pages.indexOf(page)), px = ix;
				int[] at = new int[n], wide = new int[n];
				for (int i = 0; i < n; i++) {
					String t = app.pages.get(i).title;
					at[i] = px;
					wide[i] = font.width(t);
					boolean over = inside(mx, my, px - 6, ty - 3, wide[i] + 12, 18);
					texts.add(t, px, ty + 1, i == chosen ? Ui.LABEL : Glass.lerp(Ui.SECONDARY, 0xFFDDE1E8, motion.fade(app.pages.get(i), over, 12f)));
					hits.add(px - 6, ty - 3, wide[i] + 12, 18, H_APPTAB, i, null);
					px += wide[i] + 18;
				}
				float s = Math.max(0f, Math.min(n - 1f, motion.spring("apptab", chosen)));
				int lo = (int) s, hi = Math.min(n - 1, lo + 1), accent = Ui.argb(0xFF, Ui.accent());
				float f = s - lo, lx = at[lo] + (at[hi] - at[lo]) * f, lw = wide[lo] + (wide[hi] - wide[lo]) * f;
				Glass.shape(g, lx, ty + 13, lw, 2, 1, (a, b) -> accent);
				ty += 15;
			}
			Controls.separator(g, x + 1, x + w, ty, 1f);
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
		return ty + 1;
	}

	/** The fixed strip on top: back from a sub page (or out of the search), the small title once the large one has scrolled away, Done. */
	private void header(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, long now) {
		boolean searching = !query.isEmpty();
		int pad = Math.max(14, Math.min(26, Math.round(w * 0.05f)));
		int by = y + 10;
		Glass.begin();
		try {
			if (searching || page != null && page.parent() != null) {
				String back = searching ? app.title : page.parent().title;
				int bw = font.width(back) + 14, bx = x + pad - 4;
				float hv = motion.fade("back", inside(mx, my, bx, by - 2, bw + 4, 18), 10f);
				if (hv > 0.01f) Glass.round(g, bx, by - 2, bw + 4, 18, Ui.R_HOVER, Ui.fade(Ui.HOVER, hv));
				Symbols.draw(g, Symbols.CHEVRON_LEFT, bx + 4, by + 2, Ui.argb(0xFF, Ui.accent()));
				texts.add(back, bx + 12, by + 2, 0xFF000000 | Glass.lighten(Ui.accent(), 0.15f));
				hits.add(bx, by - 2, bw + 4, 18, searching ? H_CLEAR : H_BACK, 0, null);
			}
			float st = Ui.clamp01((scroll - 18f) / 14f);
			String small = searching ? "Search" : page != null ? page.title : app.title;
			if (st > 0.02f) texts.add(small, x + (w - font.width(small)) / 2, by + 2, Ui.fade(Ui.LABEL, st));
			String done = "Done";
			int dw = font.width(done) + 20, dx = x + w - pad - dw;
			Controls.button(g, font, texts, dx, by - 2, dw, 17, done, Controls.Style.FILLED, motion.fade("done", inside(mx, my, dx, by - 2, dw, 17), 10f), 1f);
			hits.add(dx, by - 2, dw, 17, H_DONE, 0, null);
			if (st > 0.02f) Controls.separator(g, x, x + w, y + HEADER_H - 1, st);
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
	}

	/** The page of a category: its title and groups, scrolling. */
	private void content(GuiGraphicsExtractor g, int mx, int my, int x, int top, int w, int bottom, long now) {
		int pad = Math.max(14, Math.min(26, Math.round(w * 0.05f)));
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
			if (hero) {
				if (!Theme.classic()) hero(g, mx, my, ix, oy, iw, top, bottom, pa); // Classic has it in the head that stays
				for (int i = 0; i < masterFooter.size(); i++) texts.add(masterFooter.get(i), ix + (Theme.classic() ? 2 : 6), oy + masterFooterY + i * 10, Ui.fade(Ui.SECONDARY, pa));
			} else {
				if (!Theme.classic()) texts.add(page.title, ix, oy + 4, Ui.fade(Ui.LABEL, pa), 2);
				for (int i = 0; i < blurb.size(); i++) texts.add(blurb.get(i), ix, oy + 24 + i * 10, Ui.fade(Ui.SECONDARY, pa));
			}
			for (Block b : blocks) block(g, b, mx, my, ix, oy, iw, top, bottom, pa, false);
		} finally {
			Glass.end(g);
		}
		if (hero && !Theme.classic() && oy + heroH > top) App.draw(g, app.icon, ix + HERO_PAD, oy + (heroH - HERO_ICON) / 2f, HERO_ICON, Ui.fade(0xFFFFFFFF, pa)); // over the card
		texts.flush(g, font);
		previewCards(g);
		g.disableScissor();
		scrollbar(g, x + w - 6, top, bottom, max, scroll);
	}

	/** The room for "34 of 41 on" beside the main switch. */
	private static final int HERO_STATE = 78;

	/**
	 * The head of a page (5.2; 6.12.2026 without its card): the category's icon, the title large and the page's sentence over a line in the
	 * category's colour that runs out into a scale; on an island or skill its main switch on the right and how many of its features are on.
	 * In the surface batch; the icon comes after it. Classic has {@link #flatHead} for it.
	 */
	private void hero(GuiGraphicsExtractor g, int mx, int my, int ix, int oy, int iw, int top, int bottom, float pa) {
		if (oy + heroH <= top || oy >= bottom) return;
		int rgb = app.color & 0xFFFFFF;
		Glass.scale(g, ix, oy + heroH - 3, iw, rgb, pa);
		Opt m = page.master();
		int tx = ix + HERO_PAD + HERO_ICON + 10;
		int textW = iw - (tx - ix) - HERO_PAD - (m != null ? Controls.SWITCH_W + HERO_STATE : 0);
		int textH = 20 + blurb.size() * 10;
		int ty = oy + (heroH - 3 - textH) / 2;
		texts.add(Texts.fit(font, page.title, Math.max(20, textW / 2)), tx, ty, Ui.fade(Ui.LABEL, pa), 2);
		for (int i = 0; i < blurb.size(); i++) texts.add(blurb.get(i), tx, ty + 20 + i * 10, Ui.fade(Ui.SECONDARY, pa));
		if (m != null) {
			int on = 0, all = 0;
			for (Opt f : page.features()) {
				if (f.locked()) continue;
				all++;
				if (f.on()) on++;
			}
			int sx = ix + iw - HERO_PAD - Controls.SWITCH_W, sy = oy + (heroH - 3 - Controls.SWITCH_H) / 2;
			String state = !m.on() ? "all rest" : on + " of " + all + " on";
			texts.add(state, sx - 8 - font.width(state), sy + 4, Ui.fade(m.on() ? 0xFF000000 | Glass.lighten(rgb, 0.45f) : Ui.TERTIARY, pa));
			boolean over = inside(mx, my, sx - 4, sy - 4, Controls.SWITCH_W + 8, Controls.SWITCH_H + 8) && my >= top && my < bottom && menuOpt == null && sheetOpt == null;
			if (over) hoverOpt = m;
			Controls.toggle(g, sx, sy, motion.spring(m, m.on() ? 1f : 0f), pa);
			clipHit(sx - 4, sy - 4, Controls.SWITCH_W + 8, Controls.SWITCH_H + 8, top, bottom, H_ROW, 0, m);
		}
	}

	/** What the search found, in every category: one group per place ("Mining › Commissions"). */
	private void results(GuiGraphicsExtractor g, int mx, int my, int x, int top, int w, int bottom, long now) {
		int pad = Math.max(14, Math.min(26, Math.round(w * 0.05f)));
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
				if (!Theme.classic()) {
					texts.add("Search", ix, oy + 4, Ui.LABEL, 2);
					texts.add(searchLine, ix, oy + 24, Ui.SECONDARY);
				}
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
	private static final String PROFILES = "Each profile is a whole set of settings: what is on, the look, where the cards are, your keys. Switch with one click. "
			+ "Your own data stays the same in all of them - slayer bests, the accessory bag, pets, friends, learned warps.";

	/** A heading of the profiles: in capitals over the glass, as it is written in Classic. */
	private void heading(String s, int ix, int y) {
		texts.add(Theme.classic() ? s : s.toUpperCase(Locale.ROOT), ix + (Theme.classic() ? 2 : 6), y, Theme.classic() ? 0xFFC6CBD4 : Ui.SECONDARY);
	}

	/** The Profiles app: the list (the active one ticked), its colour, and new profiles from templates. */
	private void profilesView(GuiGraphicsExtractor g, int mx, int my, int x, int top, int w, int bottom, long now) {
		boolean flat = Theme.classic(); // title and sentence stand in the head
		int pad = flat ? Math.max(14, Math.min(26, Math.round(w * 0.05f))) : Math.max(18, Math.min(34, Math.round(w * 0.06f)));
		int iw = w - 2 * pad, ix = x + pad;
		List<Profiles.Profile> list = Profiles.list();
		Profiles.Profile act = Profiles.active();
		List<String> intro = flat ? List.of() : Texts.wrap(font, PROFILES, iw);
		int listY = (flat ? 0 : 26 + intro.size() * 10) + 12 + 13;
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
			if (!flat) texts.add("Profiles", ix, oy + 4, Ui.LABEL, 2);
			for (int i = 0; i < intro.size(); i++) texts.add(intro.get(i), ix, oy + 24 + i * 10, Ui.SECONDARY);
			// the list
			heading("Your profiles", ix, oy + listY - 13);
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
					Controls.input(g, ix + 38, ry + 5, fw, 14, true, 0f, 1f);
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
			heading("Colour", ix, oy + colorY - 13);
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
			heading("New profile", ix, oy + tmplY - 13);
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
		if (app == null) app = Catalog.apps().get(0);
		page = app.pages.isEmpty() ? null : app.pages.get(0);
		laidPage = null;
		resultsFor = null;
		Opt.dirty = false;
	}

	// ------------------------------------------------------------------------------------------------ rows

	/** One group: its heading, the rounded field with the rows, the sentence under it. */
	private void block(GuiGraphicsExtractor g, Block b, int mx, int my, int ix, int oy, int iw, int top, int bottom, float pa, boolean searching) {
		if (!b.header.isEmpty()) { // a rail in the category's colour before the heading; Classic: the heading alone
			if (Theme.classic()) texts.add(Texts.fit(font, b.header, iw), ix + 2, oy + b.headerY, Ui.fade(0xFFC6CBD4, pa));
			else {
				int rail = Ui.argb(Math.round(0xFF * pa), b.rgb);
				Glass.shape(g, ix + 1, oy + b.headerY, 1.5f, 8, 0.7f, (px, py) -> rail);
				texts.add(Texts.fit(font, searching ? b.header : b.header.toUpperCase(Locale.ROOT), iw - 12), ix + 8, oy + b.headerY, Ui.fade(0xFFD9DEE8, pa));
			}
		}
		int gy = oy + b.y;
		if (!b.rows.isEmpty() && gy + b.h > top && gy < bottom) {
			Controls.group(g, ix, gy, iw, b.h, pa);
			for (int i = 0; i < b.rows.size(); i++) {
				int ry = oy + b.rowY[i], rh = b.rowH[i];
				if (ry + rh <= top || ry >= bottom) continue;
				Opt o = b.rows.get(i);
				float a = searching && !o.visible() ? pa * 0.45f : pa; // in the search: a setting whose main switch is off, dimmed
				row(g, o, mx, my, ix, ry, iw, rh, top, bottom, a);
				if (i < b.rows.size() - 1) Controls.separator(g, ix + 12, ix + iw - 12, ry + rh, pa);
			}
		}
		for (int i = 0; i < b.footer.size(); i++) texts.add(b.footer.get(i), ix + 6, oy + b.footerY + i * 10, Ui.fade(Ui.SECONDARY, pa));
	}

	/** One row: title (and its grey note) on the left, its control on the right. */
	private void row(GuiGraphicsExtractor g, Opt o, int mx, int my, int x, int y, int w, int h, int top, int bottom, float a) {
		boolean inRow = inside(mx, my, x, y, w, h) && my >= top && my < bottom && menuOpt == null && sheetOpt == null;
		if (inRow) hoverOpt = o;
		if (o == spot) { // the one asked for: lit, fading after two seconds
			long age = System.currentTimeMillis() - spotAt;
			if (age > 3500) spot = null;
			else Glass.round(g, x + 2, y + 2, w - 4, h - 4, Ui.R_HOVER, Ui.fade(Ui.argb(0x60, Ui.accent()), Math.min(1f, (3500 - age) / 1500f) * a));
		}
		int right = x + w - 12;
		int ty = o.note().isEmpty() ? y + (h - 8) / 2 : y + 7;
		boolean clickRow = o.kind == Opt.Kind.SWITCH || o.kind == Opt.Kind.BUTTON || o.kind == Opt.Kind.LINK || o.kind == Opt.Kind.SCREEN || o.kind == Opt.Kind.FOLD;
		if (clickRow) {
			float hv = motion.fade(o, inRow, 12f);
			if (hv > 0.01f) {
				if (Theme.classic()) Glass.flat(g, x + 2, y + 2, w - 4, h - 4, Ui.R_HOVER, Theme.F_HOT, 0, hv * a);
				else Glass.round(g, x + 2, y + 2, w - 4, h - 4, Ui.R_HOVER, Ui.fade(Ui.HOVER, hv * a));
			}
			clipHit(x, y, w, h, top, bottom, H_ROW, 0, o);
		}
		int titleColor = o.kind == Opt.Kind.BUTTON ? 0xFF000000 | (o.destructive() ? Ui.RED : Glass.lighten(Ui.accent(), 0.15f)) : Ui.LABEL;
		boolean esp = o.soft && o.kind != Opt.Kind.PREVIEW; // 5.2: a soft cheat says so with a small orange "ESP" beside its title
		int badgeW = esp ? font.width("ESP") + 8 : 0;
		int titleMax = w - 24 - controlWidth(o) - (esp ? badgeW + 5 : 0);
		if (o.kind != Opt.Kind.PREVIEW) {
			String shown = Texts.fit(font, o.title, titleMax);
			texts.add(shown, x + 12, ty, Ui.fade(titleColor, a));
			if (esp) {
				int bx = x + 12 + font.width(shown) + 5;
				Glass.round(g, bx, ty - 2, badgeW, 11, 5, Ui.argb(Math.round(0x4C * a), Ui.ORANGE));
				texts.add("ESP", bx + 4, ty, Ui.fade(0xFFFFCC8F, a));
			}
		}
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
				String v = wait ? o.mouseKey() ? "Key or mouse button…" : "Press a key…" : o.valueText();
				int kw = Math.max(64, font.width(v) + 18), kx = right - kw;
				Controls.keycap(g, kx, cy, kw, wait, motion.fade(o, inRow, 12f), a);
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

	private static final int PREVIEW_H = 134;
	/** Where the preview stands in this frame ({x, y, w, h}), null when it is not in view. */
	private int[] previewAt;

	/** A bit of sky and field: the cards on it are drawn after the batch ({@link #previewCards}). */
	private void preview(GuiGraphicsExtractor g, int x, int y, int w, int h, float a) {
		int top = y + 6, mid = y + Math.round(h * 0.52f), bottom = y + h - 6, x0 = x + 8, x1 = x + w - 8;
		Glass.grad(g, x0, top, x1, mid, Ui.fade(0xFF6FA6DC, a), Ui.fade(0xFFB4D4EC, a));
		Glass.grad(g, x0, mid, x1, bottom, Ui.fade(0xFF8A9A3E, a), Ui.fade(0xFF55642A, a));
		previewAt = new int[] {x0, top, x1 - x0, bottom - top};
	}

	/** Two real cards and a bit of the scoreboard's look, as they are in the game with the settings on this page. */
	private void previewCards(GuiGraphicsExtractor g) {
		int[] at = previewAt;
		previewAt = null;
		if (at == null) return;
		Theme.hud = true;
		try {
			int wheat = dev.skyglass.garden.Crop.WHEAT.color(), end = dev.skyglass.ui.Hues.END;
			dev.skyglass.ui.Widget farm = dev.skyglass.ui.Widget.of("preview1", Signs.WHEAT, wheat, "Farming", 150).trailing("Wheat").hero("4.96M", "crops/h").heroColor(0xFF000000 | wheat)
					.row("Coins / h", "8.3M", "NPC").sign(Signs.COIN, dev.skyglass.ui.Hues.MONEY).bar(null, "Blocks / s", Ui.FIELD, "19.7", "", 0.92f, 0x6BE68A).sign(Signs.BOLT, 0x6BE68A)
					.row("Yaw / pitch", "-90.0° / 3.0°").sign(Signs.TARGET).layout(font);
			dev.skyglass.ui.Widget slayer = dev.skyglass.ui.Widget.of("preview2", Signs.SKULL, end, "Voidgloom IV", 150).trailing("LVL 8").bar(null, "26 kills left", Ui.LABEL, "~2:22", "", 0.62f, end).sign(Signs.SWORD, end)
					.band(Signs.CHART, "This session", dev.skyglass.ui.Hues.MONEY).row("Bosses", "14", "22/h").sign(Signs.SKULL, end).row("To LVL 9", "1.2M", "800 bosses").sign(Signs.UP, dev.skyglass.ui.Hues.GOOD).layout(font);
			int gap = Math.max(8, (at[2] - 300) / 3);
			farm.draw(g, font, at[0] + gap, at[1] + (at[3] - farm.height()) / 2);
			if (at[2] >= 320) slayer.draw(g, font, at[0] + at[2] - gap - 150, at[1] + (at[3] - slayer.height()) / 2);
		} finally {
			Theme.hud = false;
		}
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
			Glass.window(g, x, y, w, h);
			for (int i = 0; i < items.length; i++) {
				int iy = y + 4 + i * ih;
				boolean hov = inside(mx, my, x + 4, iy, w - 8, ih);
				if (hov) menuHover = i;
				if (i == menuHover) Glass.round(g, x + 4, iy, w - 8, ih, Ui.R_HOVER, Theme.classic() ? Theme.F_CTRL : Ui.argb(0xE0, Ui.accent()));
				if (i == chosen) Symbols.draw(g, Symbols.CHECK, x + 9, iy + (ih - 6) / 2, Theme.classic() ? Ui.argb(0xFF, Ui.accent()) : Ui.LABEL);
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
			Glass.round(g, wx, wy, ww, wh, Ui.R_WINDOW, 0x66000000);
			Glass.window(g, x, y, w, h);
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
		int vis = Theme.classic() ? 2 : 1;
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
		hero = false;
		masterFooter = List.of();
		if (!searching) {
			Opt m = page.master();
			hero = page.parent() == null; // 5.2: a page of the sidebar opens with its card
			if (hero) {
				boolean flat = Theme.classic(); // the head that stays has the title, the sentence and the switch
				int textW = iw - HERO_PAD - (HERO_PAD + HERO_ICON + 10) - (m != null ? Controls.SWITCH_W + HERO_STATE : 0);
				blurb = flat || page.blurb.isEmpty() ? List.of() : Texts.wrap(font, page.blurb, Math.max(40, textW));
				heroH = flat ? 4 : HERO_PAD + 6 + Math.max(HERO_ICON, 20 + blurb.size() * 10);
				y = heroH + (flat ? 8 : 14);
				String f = m != null && !page.groups.isEmpty() ? page.groups.get(0).footer() : "";
				if (f != null && !f.isEmpty()) { // the main switch's sentence under the card
					masterFooter = Texts.wrap(font, f, iw - 12);
					masterFooterY = heroH + 6;
					y = masterFooterY + masterFooter.size() * 10 + 14;
				}
			} else {
				blurb = Theme.classic() || page.blurb.isEmpty() ? List.of() : Texts.wrap(font, page.blurb, iw);
				y = Theme.classic() ? 12 : 26 + blurb.size() * 10 + 10;
			}
			int rgb = app.color & 0xFFFFFF;
			for (int gi = 0; gi < page.groups.size(); gi++) {
				Group gr = page.groups.get(gi);
				if (hero && m != null && gi == 0) continue; // the main switch stands in the card
				y = add(iw, y, gr.header(), gr.footer(), gr.opts(), false, rgb);
			}
		} else {
			blurb = List.of();
			y = Theme.classic() ? 12 : 26 + 10 + 10;
			int i = 0;
			while (i < results.size()) { // one block per place: "Mining › Commissions"
				Opt first = results.get(i);
				List<Opt> same = new ArrayList<>();
				while (i < results.size() && results.get(i).owner() == first.owner() && results.get(i).group() == first.group()) same.add(results.get(i++));
				App where = Catalog.appOf(first.owner());
				y = add(iw, y, place(first), "", same, true, where == null ? Ui.GRAY : where.color & 0xFFFFFF);
			}
		}
		contentH = y;
		if (spotScroll && !searching) {
			spotScroll = false;
			spotAt = System.currentTimeMillis();
			for (Block b : blocks) {
				int i = b.rows.indexOf(spot);
				if (i >= 0) scroll = scrollTarget = Math.max(0, b.rowY[i] - 70);
			}
		}
	}

	private int add(int iw, int y, String header, String footer, List<Opt> opts, boolean all, int rgb) {
		List<Opt> shown = new ArrayList<>();
		for (Opt o : opts) if (all || o.visible()) shown.add(o);
		if (shown.isEmpty()) return y;
		Block b = new Block();
		b.rgb = rgb;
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
			b.rowH[i] = o.kind == Opt.Kind.PREVIEW ? PREVIEW_H : o.note().isEmpty() ? Ui.ROW_H : Ui.ROW_H2;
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
		String section = p == null ? "" : Catalog.sectionOf(p);
		if (!section.isEmpty()) s.append(section).append(" › ");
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
		if (listening != null && listening.mouseKey()) { // 6.12.2026: a farming key may be a mouse button
			listening.bindKey(dev.skyglass.util.Mc.MOUSE + dev.skyglass.util.Mc.button(e));
			listening = null;
			GlassConfig.save();
			return true;
		}
		int i = hits.find(e.x(), e.y());
		searchFocus = false; // a click anywhere else leaves the search field (what it found stays)
		if (i < 0) {
			renaming = null;
			return super.mouseClicked(e, doubleClick);
		}
		int kind = hits.kind(i), idx = hits.index(i);
		Opt o = hits.ref(i) instanceof Opt op ? op : null;
		if (kind != H_PROFILE_RENAME && renaming != null) commitRename();
		switch (kind) {
			case H_SEARCH -> searchFocus = true;
			case H_CLEAR -> {
				query = "";
				searchFocus = idx == 1;
			}
			case H_DONE -> onClose();
			case H_BACK -> back();
			case H_LOGO -> {
				open(appNamed("About"), null);
				tap();
			}
			case H_PROFILES -> {
				query = "";
				open(appNamed("Profiles"), null);
			}
			case H_APP -> {
				query = "";
				open((App) hits.ref(i), null);
			}
			case H_APPTAB -> {
				if (idx >= 0 && idx < app.pages.size()) go(app.pages.get(idx), idx > app.pages.indexOf(page) ? 1 : -1);
				click(1.1f);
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
				menuX = hits.x(i) + hits.w(i) - menuW; // its button ends the row, the list ends with it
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
				remember();
				minecraft.gui.setScreen(o.open(this));
			}
			default -> {
			}
		}
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (dragging != null) {
			dragging.setFrac((float) ((e.x() - dragX) / dragW));
			return true;
		}
		return super.mouseDragged(e, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		if (dragging != null) {
			dragging = null;
			return true;
		}
		return super.mouseReleased(e);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		if (menuOpt != null || sheetOpt != null) return true;
		int ww = Math.min(740, width - 24), wx = (width - ww) / 2;
		int sw = Math.max(128, Math.min(176, Math.round(ww * 0.26f)));
		if (mx < wx + sw) sideScrollTarget -= (float) sy * 30f;
		else {
			scrollTarget -= (float) sy * 34f;
			scrolledAt = System.currentTimeMillis();
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		int k = e.key();
		if (listening != null) {
			listening.bindKey(k == InputConstants.KEY_ESCAPE ? -1 : dev.skyglass.util.Mc.saved(k));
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
		} else if (e.hasControlDown() && k == InputConstants.KEY_F) { // Ctrl+F: into the search field
			searchFocus = true;
			return true;
		}
		if (k == InputConstants.KEY_ESCAPE) {
			if (!query.isEmpty()) query = "";
			else if (page != null && page.parent() != null) back();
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
		if ((k == InputConstants.KEY_UP || k == InputConstants.KEY_DOWN) && query.isEmpty()) { // the next category of the sidebar
			List<App> list = new ArrayList<>();
			for (App a : Catalog.apps()) if (!a.profiles()) list.add(a);
			int at = Math.max(0, list.indexOf(app)), next = Math.max(0, Math.min(list.size() - 1, at + (k == InputConstants.KEY_UP ? -1 : 1)));
			if (next != at) open(list.get(next), null);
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
		remember();
		minecraft.gui.setScreen(parent);
	}

	/** The settings anew on the category and page they are on (1.59.39): after a screen opened from here changed a list of the catalog. */
	public Screen reopened() {
		remember();
		return new SettingsScreen(parent);
	}

	private void remember() {
		rememberedApp = app == null ? null : app.title;
		rememberedPage = page == null ? null : page.title;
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

	/** Back: from a sub page to its page. */
	private void back() {
		if (page != null && page.parent() != null) go(page.parent(), -1);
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
		// #full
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
		page = general == null ? page : general.pages.get(0);
		// #end
	}

	private void click(float pitch) {
		if (minecraft != null && minecraft.player != null) minecraft.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.22f, pitch);
	}
}
