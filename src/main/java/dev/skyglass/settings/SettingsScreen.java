package dev.skyglass.settings;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.config.Profiles;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Theme;
import dev.skyglass.hud.HudLayout;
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
 * up / down change the category; left / right move the slider, stepper or segments under the mouse.
 */
public final class SettingsScreen extends Screen {
	static final int H_CLEAR = 3, H_DONE = 4, H_BACK = 5, H_SEARCH = 6, H_ROW = 10, H_SEGMENT = 11, H_MENU = 12, H_SLIDER = 13, H_STEP = 14,
			H_SWATCH = 15, H_KEY = 16, H_MENU_ITEM = 20, H_DISMISS = 21, H_CANCEL = 22, H_CONFIRM = 23, H_NONE = 24, H_APP = 30,
			H_LOGO = 36, H_PROFILE_ROW = 37, H_PROFILE_RENAME = 38, H_PROFILE_DEL = 39, H_PROFILE_COLOR = 40, H_TEMPLATE = 41,
			H_PROFILES = 42, H_PAGE = 44, H_CARD = 48, H_THEME = 49,
			H_DOCK = 70, H_CHIP = 71, H_OPEN = 72, H_UNDO = 73;
	private SettingsHistory gesture;
	private static final Object PAGE = new Object(), SCROLLBAR = new Object();
	private static final int DOCK = 26, COL_GAP = 10, PAGE_W = 760;

	/** The category and page shown last (the settings open there again). */
	private static String rememberedApp, rememberedPage;

	private final Screen parent;
	final Motion motion = new Motion();
	final Texts texts = new Texts();
	final Hits hits = new Hits();

	/** The category that is open (never null) and its page (null in Profiles, Islands and More). */
	private App app;
	/** The first view: widgets and categories. It stands where no category is open. */
	private final Dashboard dash = new Dashboard(this);
	/** The page that was open last (it is still drawn while it shrinks back into the dashboard), and the field it grew out of. */
	private App lastApp;
	private Page lastPage;
	private int[] from;
	private static final Object OPEN = new Object();
	/** The topic one looks at, by page; none: all of them. Kept as long as the game runs. */
	private static final java.util.Map<String, String> CHOSEN = new java.util.HashMap<>();
	/** What the rows of the first level are called there (settings/Front); empty where every row has its own name. */
	java.util.Map<Opt, String> names = java.util.Map.of();
	private Page page;
	private float pageDir = 1;
	private String query = "";
	private boolean searchFocus;
	private float scroll, scrollTarget;
	private long scrolledAt, savedAt;

	private Opt menuOpt, sheetOpt, listening, dragging;
	Opt hoverOpt;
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
		int y, h, footerY;
		/** Its column: how far from the left, and how wide. */
		int x, w;
	}

	private final List<Block> blocks = new ArrayList<>();
	private List<String> blurb = List.of();
	/**
	 * 5.2 (asked for: a more beautiful, modern settings app): a page of the sidebar opens with a card - its category's icon, its title
	 * and sentence, and for an island or skill the main switch with how many of its features are on. Sub pages keep the plain title.
	 */
	private boolean hero;
	private int heroH;
	/** Whether the head shows a sample card; without one it is low, the symbol beside the title. */
	private boolean tall;
	private static final int HERO_PAD = 12;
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
		if (app == null) app = Front.NOW;
		page = findPage(rememberedPage);
		if (page == null && !app.pages.isEmpty()) page = app.pages.get(0);
		settle();
	}

	// ================================================================================================ drawing

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		if (Theme.classic()) {
			g.fill(0, 0, width, height, 0x94000000);
			return;
		}
		dev.skyglass.gui.Theme.soften(g);
		Theme.veil(g, 1f);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		motion.frame();
		hits.clear();
		settle();
		hoverOpt = null;
		cutNote = null;
		long now = System.currentTimeMillis();
		if (Opt.dirty && now - savedAt > 700) { // a moment after a change, not on every slider step
			GlassConfig.save();
			Opt.dirty = false;
			savedAt = now;
		}
		texts.clear = !Theme.classic();
		int low = height - DOCK - 14;
		if (finding()) findView(g, mx, my, low, now);
		else body(g, mx, my, 0, 0, width, low, now);
		dock(g, mx, my);
		if (hoverOpt != null && free() && !finding() && app != Front.NOW && hidden(hoverOpt)) { // the whole sentence of the row under the mouse, where its own place is too short for it
			var lines = Texts.wrap(font, hoverOpt.note().isEmpty() ? hoverOpt.title : hoverOpt.note(), width - 40);
			int tw = lines.stream().mapToInt(font::width).max().orElse(0) + 18;
			int th = 8 + lines.size() * 10, tx = (width - tw) / 2, ty = low + 4 - th;
			Glass.begin();
			try {
				Glass.pane(g, tx, ty, tw, th, 9, 1f, true);
			} finally {
				Glass.end(g);
			}
			for (int i = 0; i < lines.size(); i++) texts.add(lines.get(i), tx + 9, ty + 5 + i * 10, Ui.LABEL);
			texts.flush(g, font);
		}
		if (menuOpt != null) menu(g, mx, my, 0, 0, width, height);
		if (sheetOpt != null) sheet(g, mx, my, 0, 0, width, height);
	}

	/** One searches: the field stands over everything, what it found hangs under it. */
	private boolean finding() {
		return searchFocus || !query.isEmpty();
	}

	/** Along the bottom, always there: home, the three pages one needs most, and the search. */
	private void dock(GuiGraphicsExtractor g, int mx, int my) {
		String[] names = {"Home", "HUD", "Look", "Items", "Search"};
		int[] signs = {Front.NOW_ICON, App.SCREEN, App.LOOK, App.ITEMS, App.MARKET + 13};
		App[] to = {Front.NOW, Front.app("HUD"), Front.app("Appearance"), Front.app("Items"), null};
		int undoW = font.width("Undo") + 16;
		boolean undo = SettingsHistory.available();
		int w = 6 + undoW;
		for (String n : names) w += font.width(n) + 34;
		boolean compact = w > width - 8;
		if (compact) w = 6 + undoW + 28 * names.length;
		int x = (width - w) / 2, y = height - DOCK - 7, ix = x + 3, at = finding() ? 4 : java.util.Arrays.asList(to).indexOf(app);
		boolean flat = Theme.classic();
		int[] left = new int[5];
		Glass.begin();
		try {
			if (!flat) Glass.shadow(g, x, y + 3, w, DOCK, DOCK / 2, 10, 70);
			Glass.pane(g, x, y, w, DOCK, DOCK / 2f, 1f, flat);
			for (int i = 0; i < 5; i++) {
				int iw = compact ? 28 : font.width(names[i]) + 34;
				left[i] = ix;
				float on = Math.max(0, Math.min(1, motion.spring(List.of("dock", i), i == at ? 1f : 0f))), hv = motion.fade(List.of("dockhover", i), inside(mx, my, ix, y, iw, DOCK) && free(), 11f);
				if (flat) Glass.flat(g, ix, y + 3, iw, DOCK - 6, 6, Theme.F_HOT, 0, Math.max(on, hv * 0.5f));
				else if (on > 0.01f || hv > 0.01f) Glass.round(g, ix, y + 3, iw, DOCK - 6, (DOCK - 6) / 2, Ui.argb(Math.round(0x40 * on + 0x18 * hv * (1 - on)), 0xFFFFFF));
				if (!compact) texts.add(names[i], ix + 24, y + 9, Ui.LABEL);
				hits.add(ix, y, iw, DOCK, i == 4 ? H_SEARCH : H_DOCK, i, to[i]);
				ix += iw;
			}
			Controls.button(g, font, texts, ix, y + 3, undoW, DOCK - 6, "Undo", Controls.Style.TINTED,
					undo && free() && inside(mx, my, ix, y, undoW, DOCK) ? 1f : 0f, undo ? 1f : 0.55f);
			if (undo) hits.add(ix, y, undoW, DOCK, H_UNDO, 0, null);
		} finally {
			Glass.end(g);
		}
		for (int i = 0; i < 5; i++) App.draw(g, signs[i], left[i] + 8, y + 7, 12, 0xFFFFFFFF);
		texts.flush(g, font);
	}

	/** A round button of glass with a small sign. In a batch. */
	void round(GuiGraphicsExtractor g, int mx, int my, int x, int y, Symbols.Glyph sign, int kind) {
		boolean over = inside(mx, my, x, y, 20, 20) && free();
		Glass.pane(g, x, y, 20, 20, 10, 1f, false);
		float hv = motion.fade("round" + kind, over, 11f);
		if (hv > 0.01f) Glass.round(g, x, y, 20, 20, 10, Ui.argb(Math.round(0x30 * hv), 0xFFFFFF));
		Symbols.draw(g, sign, x + (sign == Symbols.XMARK ? 8 : 7), y + (sign == Symbols.XMARK ? 8 : 7), Ui.LABEL);
		hits.add(x - 2, y - 2, 24, 24, kind, 0, null);
	}

	/** The dashboard, and a page that grows out of the field one pressed and shrinks back into it. */
	private void body(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h, long now) {
		boolean paged = app != Front.NOW;
		float t = Math.max(0, Math.min(1, motion.spring(OPEN, paged ? 1f : 0f)));
		if (paged && t > 0.98f) t = 1;
		if (t < 0.88f) {
			hits.asleep = paged;
			dash.draw(g, paged ? -1 : mx, paged ? -1 : my, x, y, w, y + h);
			hits.asleep = false;
		}
		if (t <= 0.02f || !paged && lastApp == null) return;
		if (paged && t == 1) {
			appView(g, mx, my, x, y, w, h, now);
			return;
		}
		int[] f = from == null ? new int[] {x + w / 4, y + h / 4, w / 2, h / 2} : from;
		float px = f[0] + (x - f[0]) * t, py = f[1] + (y - f[1]) * t, pw = f[2] + (w - f[2]) * t, ph = f[3] + (h - f[3]) * t, k = pw / w;
		App was = app;
		Page wasPage = page;
		java.util.Map<Opt, String> wasNames = names;
		if (!paged) {
			app = lastApp;
			page = lastPage;
		}
		float a = Math.min(1, t * 4) * Math.min(1, (1 - t) / 0.12f); // dense while the first page is behind it, clear glass at the end
		Glass.begin();
		try {
			int c = face().color & 0xFFFFFF, ground = Ui.argb(Math.round(0xFA * a), Glass.lerp(0xFF16181E, 0xFF000000 | c, 0.35f * (1 - t)) & 0xFFFFFF);
			Glass.shape(g, px, py, pw, ph, 12, (qx, qy) -> ground);
		} finally {
			Glass.end(g);
		}
		if (t > 0.25f) {
			hits.asleep = true;
			g.pose().pushMatrix();
			g.pose().translate(px, py);
			g.pose().scale(k, k);
			g.pose().translate(-x, -y);
			g.enableScissor(x, y, x + w, y + Math.min(h, Math.round(ph / k)));
			appView(g, -1, -1, x, y, w, h, now);
			g.disableScissor();
			g.pose().popMatrix();
			hits.asleep = false;
		}
		app = was;
		page = wasPage;
		names = wasNames;
		if (!paged) laidPage = null;
	}

	Dashboard dashboard() {
		return dash;
	}

	/** No menu and no question is open: the rows answer. */
	boolean free() {
		return menuOpt == null && sheetOpt == null;
	}

	net.minecraft.client.gui.Font font() {
		return font;
	}

	/** Opens the page of a setting, with it in view. */
	void toSetting(Opt o) {
		open(Catalog.appOf(o.owner()), o.owner());
		spot = o;
		spotScroll = true;
	}

	/** Now follows you: its page is the place you are in. */
	private void settle() {
		if (app == Front.NOW) page = Front.now();
	}

	/** You and your profile, as a small field that ends at {@code right}; gives back where it begins. */
	int profile(GuiGraphicsExtractor g, int mx, int my, int right, int y) {
		boolean flat = Theme.classic();
		Profiles.Profile prof = Profiles.active();
		int pc = prof == null ? Ui.BLUE : prof.color, av = 18;
		String player = minecraft != null && minecraft.player != null ? minecraft.player.getGameProfile().name() : minecraft != null ? minecraft.getUser().getName() : "You";
		player = Texts.fit(font, player, 90);
		String name = Texts.fit(font, prof == null ? "Main" : prof.name, 90);
		int w = av + 22 + Math.max(font.width(player), font.width(name)), x = right - w, ax = x + 5, ay = y + 4;
		int ring = Ui.argb(0xFF, Glass.lerp(0xFF000000 | pc, 0xFF000000, 0.35f) & 0xFFFFFF);
		float hv = motion.fade("profile", inside(mx, my, x, y, w, 26) && free(), 10f);
		Glass.begin();
		try {
			Glass.pane(g, x, y, w, 26, 13, 1f, false);
			if (hv > 0.01f) Glass.round(g, x, y, w, 26, flat ? 8 : 13, Ui.argb(Math.round(0x20 * hv), 0xFFFFFF));
			Glass.asIs(g, () -> Glass.round(g, ax, ay, av, av, flat ? 5 : av / 2, ring));
		} finally {
			Glass.end(g);
		}
		boolean face = face(g, ax + 3, ay + 3, av - 6);
		if (!flat) {
			Glass.begin();
			try { // the ring covers the face's corners: it looks round; its colour is the profile's
				Glass.ring(g, ax + av / 2f, ay + av / 2f, (av - 6) / 2f, av / 2f + 0.5f, ring);
				Glass.ring(g, ax + av / 2f, ay + av / 2f, av / 2f - 1.5f, av / 2f, Ui.argb(0xFF, Glass.lighten(pc, 0.1f)));
			} finally {
				Glass.end(g);
			}
		}
		if (!face) {
			String initial = player.isEmpty() ? "?" : player.substring(0, 1).toUpperCase(Locale.ROOT);
			texts.add(initial, ax + av / 2 - font.width(initial) / 2, ay + av / 2 - 4, 0xFFFEFEFE);
		}
		texts.add(player, ax + av + 7, y + 4, Ui.LABEL);
		texts.add(name, ax + av + 7, y + 14, Ui.SECONDARY);
		return x;
	}

	/** Your skin's face ({@code size} pixels, the hat layer on it); false when it is not known yet (then your first letter shows). */
	private boolean face(GuiGraphicsExtractor g, int x, int y, int size) {
		if (minecraft == null || minecraft.player == null || minecraft.getConnection() == null) return false;
		net.minecraft.client.multiplayer.PlayerInfo info = minecraft.getConnection().getPlayerInfo(minecraft.player.getUUID());
		if (info == null) return false;
		net.minecraft.client.gui.components.PlayerFaceExtractor.extractRenderState(g, info.getSkin().body().texturePath(), x, y, size, true, false, 0xFFFFFFFF);
		return true;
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
		return Front.app(title);
	}

	// ------------------------------------------------------------------------------------------------ a category

	private void appView(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h, long now) {
		int cw = Math.min(PAGE_W, w - (w >= 560 ? 76 : 24)); // a page stays as wide as one reads well
		x += (w - cw) / 2;
		int top = way(g, mx, my, x, y, cw), bottom = y + h;
		if (app.profiles()) profilesView(g, mx, my, x, top, cw, bottom, now);
		else content(g, mx, my, x, top, cw, bottom, now);
	}

	/** Whether a row does not say all it has to say. */
	private boolean hidden(Opt o) {
		if (names.containsKey(o)) return !names.get(o).equals(o.note().isEmpty() ? o.title : o.note());
		return o.note().isEmpty() ? !ShortNames.of(o).equals(o.title) : cutNote == o;
	}

	/** The row under the mouse whose sentence did not fit (set while it is drawn). */
	private Opt cutNote;

	/** Over a page: the way back, the pages of a category that has several, and the cross that closes. Beside the page where there is room. Gives back where it begins. */
	private int way(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w) {
		boolean beside = x >= 30, several = page != null && page.parent() == null && app.pages.size() > 1, flat = Theme.classic();
		int by = y + 10, bx = beside ? x - 28 : x, cx = beside ? x + w + 8 : x + w - 20;
		Glass.begin();
		try {
			round(g, mx, my, bx, by, Symbols.CHEVRON_LEFT, H_BACK);
			round(g, mx, my, cx, by, Symbols.XMARK, H_DONE);
			if (several) {
				int all = 6;
				for (Page p : app.pages) all += font.width(p.title) + 20;
				int tx = x + (w - all) / 2;
				Glass.pane(g, tx, by - 1, all, 22, 11, 1f, false);
				tx += 3;
				for (int i = 0; i < app.pages.size(); i++) {
					Page p = app.pages.get(i);
					int tw = font.width(p.title) + 20;
					float on = Math.max(0, Math.min(1, motion.spring(List.of(p, "tab"), p == page ? 1f : 0f))), tv = motion.fade(p, inside(mx, my, tx, by, tw, 20), 10f);
					if (flat) Glass.flat(g, tx, by + 2, tw, 16, Ui.R_CONTROL, Theme.F_HOT, 0, Math.max(on, tv * 0.6f));
					else if (on > 0.01f || tv > 0.01f) Glass.round(g, tx, by + 2, tw, 16, 8, Ui.argb(Math.round(0x40 * on + 0x18 * tv * (1 - on)), 0xFFFFFF));
					texts.add(p.title, tx + 10, by + 6, p == page ? Ui.LABEL : Glass.lerp(Ui.SECONDARY, Ui.LABEL, tv));
					hits.add(tx, by, tw, 20, H_PAGE, i, null);
					tx += tw;
				}
			}
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
		return several || !beside ? y + 38 : y + 10;
	}

	/** The page of a category: its title and groups, scrolling. */
	private void content(GuiGraphicsExtractor g, int mx, int my, int x, int top, int w, int bottom, long now) {
		Catalog.searching = false;
		relayout(w, false);
		float pt = motion.spring(PAGE, 1f);
		int slide = Math.round((1f - pt) * 18f * pageDir);
		float pa = 0.15f + 0.85f * pt;
		float max = Math.max(0, contentH - (bottom - top) + 10);
		scrollTarget = Math.max(0, Math.min(max, scrollTarget));
		scroll += (scrollTarget - scroll) * (1f - (float) Math.exp(-motion.dt() * 16f));
		if (Math.abs(scrollTarget - scroll) < 0.3f) scroll = scrollTarget;
		int ix = x + slide;
		int oy = top - Math.round(scroll);
		pictureAt = null;
		g.enableScissor(x - 4, top, x + w + 4, bottom);
		Glass.begin();
		try {
			if (hero) {
				hero(g, mx, my, ix, oy, w, top, bottom, pa);
			} else {
				texts.add(page.title, ix + 2, oy + 4, Ui.fade(Ui.LABEL, pa), 2);
				for (int i = 0; i < blurb.size(); i++) texts.add(blurb.get(i), ix + 2, oy + 24 + i * 10, Ui.fade(Ui.LABEL, pa));
			}
			for (Object[] c : chips) chip(g, mx, my, ix, oy, (String) c[0], (int[]) c[1], top, bottom, pa);
			for (Block b : blocks) block(g, b, mx, my, ix + b.x, oy, b.w, top, bottom, pa, false);
		} finally {
			Glass.end(g);
		}
		if (hero && oy + heroH > top) {
			App.glyph(g, face().icon, ix + 14, tall ? oy + 11 : oy + heroH / 2f - 12, 24, Ui.fade(0xFFFEFEFE, pa));
			if (tall) sample(g, ix, oy, w, pa);
		}
		texts.flush(g, font);
		previewCards(g);
		card(g, mx, my, top, bottom);
		g.disableScissor();
		scrollbar(g, x + w + 1, top, bottom, max, scroll);
	}

	/** What a topic is called on its field: "Crystal Hollows: Nucleus and worms" is "Nucleus and worms" there. */
	private static String chipName(String topic) {
		return topic.isEmpty() ? "All" : topic.substring(topic.indexOf(": ") < 0 ? 0 : topic.indexOf(": ") + 2);
	}

	/** The topics of the page as small fields: the text (none: all), and where it stands. */
	private final List<Object[]> chips = new ArrayList<>();

	private void chip(GuiGraphicsExtractor g, int mx, int my, int ix, int oy, String topic, int[] at, int top, int bottom, float pa) {
		int x = ix + at[0], y = oy + at[1], w = at[2];
		if (y + 18 <= top || y >= bottom) return;
		boolean sel = topic.equals(CHOSEN.getOrDefault(page.title, "")), over = inside(mx, my, x, y, w, 18) && my >= top && my < bottom && free();
		float on = Math.max(0, Math.min(1, motion.spring(List.of(page, "chip", topic), sel ? 1f : 0f))), hv = motion.fade(List.of(page, "chiphover", topic), over, 11f);
		Glass.pane(g, x, y, w, 18, 9, pa, false);
		if (Theme.classic()) Glass.flat(g, x, y, w, 18, 8, Theme.F_CTRL_HOT, 0, Math.max(on, hv * 0.5f) * pa);
		else if (on > 0.01f || hv > 0.01f) Glass.round(g, x, y, w, 18, 9, Ui.fade(Ui.argb(Math.round(0xEA * on + 0x20 * hv * (1 - on)), 0xFEFEFE), pa));
		texts.add(chipName(topic), x + 10, y + 5, Ui.fade(Theme.classic() ? Ui.LABEL : on > 0.5f ? dev.skyglass.gui.Tone.INK : Ui.LABEL, pa));
		clipHit(x, y, w, 18, top, bottom, H_CHIP, 0, topic);
	}

	/** The room for "34 of 41 on" beside the main switch. */
	private static final int HERO_STATE = 78, SAMPLE_W = 150;

	/**
	 * The head of a page: a card in the category's colour, clear enough to see the world in it - its symbol, the title large, its sentence, and on an island or
	 * skill the main switch with how many of its features are on. In the surface batch; symbol and sample come after it.
	 */
	private void hero(GuiGraphicsExtractor g, int mx, int my, int ix, int oy, int iw, int top, int bottom, float pa) {
		if (oy + heroH <= top || oy >= bottom) return;
		Dashboard.tile(g, ix, oy, iw, heroH, 14, face().color & 0xFFFFFF, 0.62f * pa, 0);
		int tx = tall ? ix + 14 : ix + 48, ty = tall ? oy + 41 : oy + 9;
		texts.add(Texts.fit(font, page.title, (iw - 40) / 2), tx, ty, Ui.fade(0xFFFEFEFE, pa), 2);
		for (int i = 0; i < blurb.size(); i++) texts.add(blurb.get(i), tx, ty + 19 + i * 10, Ui.fade(0xFFFEFEFE, pa));
		Opt m = page.master();
		if (m == null) return;
		int on = 0, all = 0;
		for (Opt f : page.features()) {
			if (f.locked()) continue;
			all++;
			if (f.on()) on++;
		}
		int sx = ix + iw - HERO_PAD - Controls.SWITCH_W, sy = oy + 12;
		String state = !m.on() ? "Off" : on == all ? "All on" : on + " on";
		texts.add(state, sx - 7 - font.width(state), sy + 4, Ui.fade(0xE6FEFEFE, pa));
		boolean over = inside(mx, my, sx - 4, sy - 4, Controls.SWITCH_W + 8, Controls.SWITCH_H + 8) && my >= top && my < bottom && free();
		if (over) hoverOpt = m;
		Controls.toggle(g, sx, sy, motion.spring(m, m.on() ? 1f : 0f), pa);
		clipHit(sx - 4, sy - 4, Controls.SWITCH_W + 8, Controls.SWITCH_H + 8, top, bottom, H_ROW, 0, m);
	}

	/** On the head of some pages one of their cards, a little askew: what it is about is seen before it is read. */
	private void sample(GuiGraphicsExtractor g, int ix, int oy, int iw, float pa) {
		dev.skyglass.ui.Widget w = Samples.of(page.title);
		if (w == null || pa < 0.9f) return;
		w.layout(font);
		float k = Math.min(0.82f, (heroH - 14f) / w.height());
		g.pose().pushMatrix();
		g.pose().translate(ix + iw - 84 - SAMPLE_W * k / 2, oy + heroH / 2f);
		g.pose().rotate(0.05f);
		g.pose().scale(k, k);
		Theme.hud = true;
		try {
			w.draw(g, font, -SAMPLE_W / 2, -w.height() / 2);
		} finally {
			Theme.hud = false;
			g.pose().popMatrix();
		}
	}

	/** The category whose icon and colour the page wears: on Now those of the place. */
	private App face() {
		return app == Front.NOW ? Front.face() : app;
	}

	/** The search: a large field in the middle, and under it what it found, one pane per place ("Mining › Commissions"). */
	private void findView(GuiGraphicsExtractor g, int mx, int my, int bottom, long now) {
		int w = Math.min(460, width - 60), x = (width - w) / 2, y = height >= 340 ? 26 : 10, top = y + 34;
		boolean caret = now / 530 % 2 == 0;
		int clear = -1;
		Glass.begin();
		try {
			Glass.pane(g, x, y, w, 26, 13, 1f, false);
			if (Theme.classic()) clear = Controls.search(g, font, texts, x, y, w, 26, query, "Search every setting", searchFocus, caret, 0f);
			else {
				texts.add(query.isEmpty() ? "Search every setting" : Texts.fit(font, query, w - 62), x + 28, y + 9, query.isEmpty() ? Ui.TERTIARY : Ui.LABEL);
				if (searchFocus && caret) {
					int cx = x + 29 + (query.isEmpty() ? -2 : font.width(Texts.fit(font, query, w - 62)));
					Glass.rect(g, cx, y + 7, cx + 1, y + 19, 0xFF000000 | Ui.accent());
				}
				if (!query.isEmpty()) {
					clear = x + w - 21;
					Symbols.draw(g, Symbols.XMARK, clear, y + 11, Ui.LABEL);
				}
			}
		} finally {
			Glass.end(g);
		}
		if (!Theme.classic()) App.glyph(g, App.MARKET + 13, x + 9, y + 7, 12, 0xFFFFFFFF);
		texts.flush(g, font);
		hits.add(x, y, w, 26, H_SEARCH, 0, null);
		if (clear >= 0) hits.add(clear - 5, y, 22, 26, H_CLEAR, 1, null);
		if (query.isEmpty()) return;
		Catalog.searching = true; // a section that is closed still shows what the search found in it
		find();
		relayout(w, true);
		float max = Math.max(0, contentH - (bottom - top) + 10);
		scrollTarget = Math.max(0, Math.min(max, scrollTarget));
		scroll += (scrollTarget - scroll) * (1f - (float) Math.exp(-motion.dt() * 16f));
		int oy = top - Math.round(scroll);
		g.enableScissor(x - 4, top, x + w + 4, bottom);
		Glass.begin();
		try {
			if (results.isEmpty()) empty(g, x, top, w, bottom - top);
			else for (Block b : blocks) block(g, b, mx, my, x + b.x, oy, b.w, top, bottom, 1f, true);
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
		g.disableScissor();
		scrollbar(g, x + w + 1, top, bottom, max, scroll);
	}

	// ------------------------------------------------------------------------------------------------ profiles

	private static final Profiles.Template[] TEMPLATES = Profiles.Template.values();
	private static final String PROFILES = "Each profile is a whole set of settings: what is on, the look, where the cards are, your keys. Switch with one click. "
			+ "Your own data stays the same in all of them - slayer bests, the accessory bag, pets, friends, learned warps.";

	/** A heading of the profiles: in capitals over the glass, as it is written in Classic. */
	private void heading(String s, int ix, int y) {
		texts.add(Theme.classic() ? s : s.toUpperCase(Locale.ROOT), ix + (Theme.classic() ? 2 : 6), y, Theme.classic() ? 0xFFC6CBD4 : Ui.LABEL);
	}

	/** The Profiles app: the list (the active one ticked), its colour, and new profiles from templates. */
	private void profilesView(GuiGraphicsExtractor g, int mx, int my, int x, int top, int w, int bottom, long now) {
		boolean flat = false;
		int pad = w > 560 ? (w - 520) / 2 : 2;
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
			for (int i = 0; i < intro.size(); i++) texts.add(intro.get(i), ix, oy + 24 + i * 10, Ui.LABEL);
			// the list
			heading("Your profiles", ix, oy + listY - 13);
			Glass.pane(g, ix, oy + listY, iw, list.size() * rowH, Ui.R_GROUP, 1f, false);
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
			Glass.pane(g, ix, oy + colorY, iw, Ui.ROW_H, Ui.R_GROUP, 1f, false);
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
			Glass.pane(g, ix, oy + tmplY, iw, TEMPLATES.length * rowH, Ui.R_GROUP, 1f, false);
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
			texts.add("A new profile starts as the template says and is used right away; change it like any other.", ix + 6, oy + tmplY + TEMPLATES.length * rowH + 6, Ui.LABEL);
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
		if (app == null) app = Front.NOW;
		page = app.pages.isEmpty() ? null : app.pages.get(0);
		settle();
		laidPage = null;
		resultsFor = null;
		Opt.dirty = false;
	}

	// ------------------------------------------------------------------------------------------------ rows

	/** One group: a pane of clear glass with its name, the sentence that goes with it, and its rows. */
	private void block(GuiGraphicsExtractor g, Block b, int mx, int my, int ix, int oy, int iw, int top, int bottom, float pa, boolean searching) {
		int gy = oy + b.y;
		if (gy + b.h > top && gy < bottom) {
			Glass.pane(g, ix, gy, iw, b.h, Ui.R_GROUP + 2, pa, false);
			if (!b.header.isEmpty()) texts.add(Texts.fit(font, b.header, iw - 24), ix + 12, gy + 10, Ui.fade(Ui.LABEL, pa));
			for (int i = 0; i < b.rows.size(); i++) {
				int ry = oy + b.rowY[i], rh = b.rowH[i];
				if (ry + rh <= top || ry >= bottom) continue;
				Opt o = b.rows.get(i);
				float a = searching && !o.visible() ? pa * 0.65f : pa; // in the search: a setting whose main switch is off, dimmed
				row(g, o, mx, my, ix, ry, iw, rh, top, bottom, a);
				if (i < b.rows.size() - 1) Controls.separator(g, ix + 12, ix + iw - 12, ry + rh, pa);
			}
		}
		int fx = ix + 12;
		for (int i = 0; i < b.footer.size(); i++) texts.add(b.footer.get(i), fx, oy + b.footerY + i * 10, Ui.fade(Ui.SECONDARY, pa));
	}

	/** One row: title (and its grey note) on the left, its control on the right. */
	void row(GuiGraphicsExtractor g, Opt o, int mx, int my, int x, int y, int w, int h, int top, int bottom, float a) {
		boolean inRow = inside(mx, my, x, y, w, h) && my >= top && my < bottom && menuOpt == null && sheetOpt == null;
		if (inRow) hoverOpt = o;
		if (o == spot) { // the one asked for: lit, fading after two seconds
			long age = System.currentTimeMillis() - spotAt;
			if (age > 3500) spot = null;
			else Glass.round(g, x + 2, y + 2, w - 4, h - 4, Ui.R_HOVER, Ui.fade(Ui.argb(0x60, Ui.accent()), Math.min(1f, (3500 - age) / 1500f) * a));
		}
		int right = x + w - 12;
		boolean stacked = o.kind != Opt.Kind.PREVIEW && h > Ui.ROW_H2;
		int ty = noted(o) ? y + 7 : y + ((stacked ? Ui.ROW_H : h) - 8) / 2;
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
		int titleMax = w - 24 - (stacked ? 0 : controlWidth(o)) - (esp ? badgeW + 5 : 0);
		if (o.kind != Opt.Kind.PREVIEW) {
			String shown = Texts.fit(font, names.getOrDefault(o, ShortNames.of(o)), titleMax);
			texts.add(shown, x + 12, ty, Ui.fade(titleColor, a));
			if (esp) {
				int bx = x + 12 + font.width(shown) + 5;
				Glass.round(g, bx, ty - 2, badgeW, 11, 5, Ui.argb(Math.round(0x4C * a), Ui.ORANGE));
				texts.add("ESP", bx + 4, ty, Ui.fade(dev.skyglass.gui.Tone.light() ? Ui.LABEL : 0xFFFFE0B5, a));
			}
		}
		if (noted(o)) {
			String said = Texts.fit(font, ShortNames.note(o), titleMax);
			if (inRow && !said.equals(o.note())) cutNote = o;
			texts.add(said, x + 12, ty + 11, Ui.fade(Ui.SECONDARY, a));
		}
		if (stacked) {
			y += h - Ui.ROW_H;
			h = Ui.ROW_H;
		}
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
			case PREVIEW -> {
				if (o.title.equals(HUD_PICTURE)) hudPicture(g, mx, my, x, y, w, h, top, bottom, a);
				else themes(g, mx, my, x, y, w, h, top, bottom, a);
			}
			case FOLD -> {
				if (o.on()) Symbols.draw(g, Symbols.CHEVRON_DOWN, right - 5, y + (h - 3) / 2, Ui.fade(Ui.argb(0xFF, Ui.accent()), a));
				else Symbols.draw(g, Symbols.CHEVRON_RIGHT, right - 3, y + (h - 5) / 2, Ui.fade(Ui.TERTIARY, a));
			}
			default -> {
			}
		}
	}

	/** Whether a row has its grey sentence: not on the first level, where the name says enough. */
	private boolean noted(Opt o) {
		return !o.note().isEmpty() && !names.containsKey(o);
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

	private int previewH(Opt o) {
		return o.title.equals(HUD_PICTURE) ? Math.max(130, Math.min(320, height - 130)) : 136;
	}

	static final String HUD_PICTURE = "Your HUD";
	/** The cards of the HUD as they stood when the settings opened. */
	final List<HudPicture.Card> hud = HudPicture.cards();
	/** Where the themes' pictures stand in this frame ({x, y, w, h} each), null when they are not in view. */
	private int[][] previewAt;

	/** The two themes as pictures to pick from: a bit of sky and field, the card on it is a real one ({@link #previewCards}). */
	private void themes(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h, int top, int bottom, float a) {
		int gap = 12, cw = (w - 24 - gap) / 2, ph = h - 32;
		int[][] at = new int[2][];
		for (int i = 0; i < 2; i++) {
			int cx = x + 12 + i * (cw + gap), cy = y + 8;
			boolean sel = Theme.cur().ordinal() == i, over = inside(mx, my, cx, cy, cw, ph + 18) && my >= top && my < bottom && free();
			float hv = motion.fade(List.of("theme", i), over, 10f), r = Theme.classic() ? Ui.R_GROUP : 10, mid = cy + ph * 0.52f;
			int sky = Ui.fade(0xFF6FA6DC, a), low = Ui.fade(0xFFB4D4EC, a), field = Ui.fade(0xFF8A9A3E, a), near = Ui.fade(0xFF55642A, a);
			Glass.shape(g, cx, cy, cw, ph, r, (px, py) -> py < mid ? Glass.lerp(sky, low, (py - cy) / (mid - cy)) : Glass.lerp(field, near, (py - mid) / (cy + ph - mid)), 0.519f, 0.521f);
			int rim = sel ? Ui.argb(Math.round(255 * a), Ui.accent()) : Ui.argb(Math.round((0x30 + 0x60 * hv) * a), 0xFFFFFF);
			Glass.stroke(g, cx - (sel ? 2 : 0), cy - (sel ? 2 : 0), cw + (sel ? 4 : 0), ph + (sel ? 4 : 0), r + (sel ? 2 : 0), sel ? 2f : 1f, (px, py) -> rim);
			String name = Theme.values()[i].label;
			int nx = cx + (cw - font.width(name)) / 2;
			texts.add(name, nx, cy + ph + 8, Ui.fade(sel ? Ui.LABEL : Ui.SECONDARY, a));
			if (sel) Symbols.draw(g, Symbols.CHECK, nx - 12, cy + ph + 9, Ui.argb(Math.round(255 * a), Ui.accent()));
			clipHit(cx, cy, cw, ph + 18, top, bottom, H_THEME, i, null);
			at[i] = new int[] {cx, cy, cw, ph};
		}
		if (a > 0.9f) previewAt = at;
	}

	/** On each theme's picture a real card, drawn in that theme. */
	private void previewCards(GuiGraphicsExtractor g) {
		int[][] at = previewAt;
		previewAt = null;
		if (at == null) return;
		GlassConfig cfg = GlassConfig.get();
		String chosen = cfg.theme;
		Theme.hud = true;
		try {
			int wheat = dev.skyglass.garden.Crop.WHEAT.color();
			for (int i = 0; i < 2; i++) {
				if (at[i][2] < 156) continue;
				cfg.theme = Theme.values()[i].id;
				dev.skyglass.ui.Widget farm = dev.skyglass.ui.Widget.of("preview" + i, Signs.WHEAT, wheat, "Farming", 150).trailing("Wheat").hero("4.96M", "crops/h").heroColor(0xFF000000 | wheat)
						.row("Coins / h", "8.3M", "NPC").sign(Signs.COIN, dev.skyglass.ui.Hues.MONEY).bar(null, "Blocks / s", Ui.FIELD, "19.7", "", 0.92f, 0x6BE68A).sign(Signs.BOLT, 0x6BE68A)
						.row("Yaw / pitch", "-90.0° / 3.0°").sign(Signs.TARGET).layout(font);
				farm.draw(g, font, at[i][0] + (at[i][2] - 150) / 2, at[i][1] + (at[i][3] - farm.height()) / 2);
			}
		} finally {
			cfg.theme = chosen;
			Theme.hud = false;
		}
	}

	/** The card of the HUD one has clicked, and the one that is held: from where, and whether it has moved. */
	private HudPicture.Card picked, held;
	private double heldX, heldY, heldFromX, heldFromY;
	private boolean moved;
	/** Where the picture of the HUD stands in this frame (x, y, w, h), null when it is not in view; and the small pane beside a card. */
	private int[] pictureAt, paneAt;
	private List<Opt> pickedRows = List.of();

	/** Your HUD in small: a card is dragged to its place; a click on it opens what one can change about it ({@link #card}). */
	private void hudPicture(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h, int top, int bottom, float a) {
		int ph = h - 14, pw = Math.min(w - 16, Math.round(ph * (float) width / height));
		ph = Math.min(ph, Math.round(pw * (float) height / width));
		int px = x + (w - pw) / 2, py = y + (h - ph) / 2;
		pictureAt = new int[] {px, py, pw, ph};
		HudPicture.Card hot = held != null ? held : picked;
		boolean here = my >= top && my < bottom && free() && held == null && !(paneAt != null && picked != null && inside(mx, my, paneAt[0], paneAt[1], paneAt[2], paneAt[3]));
		for (HudPicture.Card c : hud) {
			float[] b = HudPicture.at(c, px + 2, py + 2, pw - 4, ph - 4, width, height);
			if (here && inside(mx, my, (int) b[0], (int) b[1], Math.round(b[2]) + 1, Math.round(b[3]) + 1)) hot = c;
			clipHit((int) b[0], (int) b[1], Math.round(b[2]) + 1, Math.round(b[3]) + 1, top, bottom, H_CARD, 0, c);
		}
		HudPicture.draw(g, hud, px, py, pw, ph, Theme.classic() ? Ui.R_GROUP : 12, width, height, hot, a);
		if (hot == null || hot == picked) return;
		float[] b = HudPicture.at(hot, px + 2, py + 2, pw - 4, ph - 4, width, height);
		String name = hot.element().name();
		int tw = font.width(name) + 12, tx = Math.max(px + 3, Math.min(px + pw - tw - 3, Math.round(b[0] + b[2] / 2 - tw / 2f))), ty = b[1] - 17 < py + 2 ? Math.round(b[1] + b[3] + 3) : Math.round(b[1] - 17);
		Glass.pane(g, tx, ty, tw, 14, 7, a, true);
		texts.add(name, tx + 6, ty + 3, Ui.fade(Ui.LABEL, a));
	}

	/** Opens the pane of a card: its switch, what belongs to it, and its size. */
	private void pick(HudPicture.Card c) {
		picked = c;
		List<Opt> rows = new ArrayList<>();
		if (c != null) {
			Opt o = c.opt();
			if (o != null) {
				rows.add(o);
				List<Opt> same = o.group() == null ? List.of() : o.group().opts();
				for (int i = same.indexOf(o) + 1; i > 0 && i < same.size() && rows.size() < 4; i++) {
					Opt n = same.get(i);
					if (n.feature || !Dashboard.fits(n) || n.kind == Opt.Kind.LINK || n.kind == Opt.Kind.SCREEN || n.kind == Opt.Kind.SEGMENTED) break;
					rows.add(n);
				}
			}
			rows.add(Catalog.slider("Size", 0.5, 2, 0.05, cfg -> HudLayout.scale(c.element()), (cfg, v) -> HudLayout.rescale(c.element(), (float) v, width, height), v -> Math.round(v * 100) + "%"));
		}
		pickedRows = rows;
	}

	/** The pane beside the clicked card, over everything else on the page. */
	private void card(GuiGraphicsExtractor g, int mx, int my, int top, int bottom) {
		paneAt = null;
		if (picked == null || pictureAt == null || held != null && moved) return;
		int px = pictureAt[0], py = pictureAt[1], pw = pictureAt[2], ph = pictureAt[3], w = Math.min(236, pw - 8), h = 24 + 4;
		List<Opt> rows = new ArrayList<>();
		for (Opt o : pickedRows) if (o == picked.opt() || o.visible()) rows.add(o);
		h += rows.size() * Ui.ROW_H + (picked.opt() == null ? 0 : Ui.ROW_H);
		float[] b = HudPicture.at(picked, px + 2, py + 2, pw - 4, ph - 4, width, height);
		int x = b[0] + b[2] + 6 + w <= px + pw ? Math.round(b[0] + b[2] + 6) : b[0] - 6 - w >= px ? Math.round(b[0] - 6 - w) : px + (pw - w) / 2;
		int y = Math.max(py + 4, Math.min(py + ph - h - 4, Math.round(b[1])));
		paneAt = new int[] {x, y, w, h};
		java.util.Map<Opt, String> before = names;
		names = new java.util.HashMap<>(before);
		if (picked.opt() != null) names.put(picked.opt(), "Show");
		Glass.begin();
		try {
			if (!Theme.classic()) Glass.shadow(g, x, y + 4, w, h, 12, 14, 110);
			Glass.pane(g, x, y, w, h, 12, 1f, true);
			clipHit(x, y, w, h, top, bottom, H_NONE, 0, null);
			texts.add(Texts.fit(font, picked.element().name(), w - 24), x + 12, y + 9, Ui.LABEL);
			int ry = y + 24;
			for (Opt o : rows) {
				row(g, o, mx, my, x, ry, w, Ui.ROW_H, top, bottom, 1f);
				ry += Ui.ROW_H;
			}
			if (picked.opt() != null) {
				boolean over = inside(mx, my, x, ry, w, Ui.ROW_H);
				texts.add("All its settings", x + 12, ry + 7, over ? Ui.LABEL : Ui.SECONDARY);
				Symbols.draw(g, Symbols.CHEVRON_RIGHT, x + w - 16, ry + 8, Ui.SECONDARY);
				clipHit(x, ry, w, Ui.ROW_H, top, bottom, H_OPEN, 0, picked.opt());
			}
		} finally {
			Glass.end(g);
			names = before;
		}
		texts.flush(g, font);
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
			Glass.window(g, x, y, w, h, 0.93f);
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
			Glass.rect(g, 0, 0, width, height, 0x66000000);
			Glass.window(g, x, y, w, h, 0.93f);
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
		else {
			for (Group gr : page.groups) for (Opt o : gr.opts()) vis = vis * 31 + (o.visible() ? 1 : 0);
			for (Front.Row f : first()) vis = vis * 31 + (Front.shows(f.opt()) ? 1 : 0);
			vis = vis * 31 + CHOSEN.hashCode();
		}
		Page key = searching ? null : page;
		if (iw == laidW && vis == laidVis && key == laidPage && query.equals(laidQuery)) return;
		laidW = iw;
		laidVis = vis;
		laidPage = key;
		laidQuery = query;
		blocks.clear();
		int y;
		names = java.util.Map.of();
		List<Front.Row> front = searching ? List.of() : first();
		if (!front.isEmpty()) {
			names = new java.util.HashMap<>();
			for (Front.Row f : front) names.put(f.opt(), f.name());
		}
		hero = false;
		chips.clear();
		only = searching;
		if (!searching) {
			Opt m = page.master();
			hero = page.parent() == null; // 5.2: a page of the sidebar opens with its card
			if (hero) {
				tall = iw >= 460 && Samples.of(page.title) != null;
				int textW = Math.max(40, tall ? iw - 98 - SAMPLE_W : iw - 170);
				blurb = new ArrayList<>(page.blurb.isEmpty() ? List.of() : Texts.wrap(font, page.blurb, textW));
				String f = m != null && !page.groups.isEmpty() ? page.groups.get(0).footer() : "";
				if (f != null && !f.isEmpty()) blurb.addAll(Texts.wrap(font, f, textW)); // the main switch's sentence
				heroH = (tall ? 66 : 34) + Math.max(1, blurb.size()) * 10;
				y = heroH + 10;
			} else {
				blurb = page.blurb.isEmpty() ? List.of() : Texts.wrap(font, page.blurb, iw);
				y = 26 + blurb.size() * 10 + 8;
			}
			if (spotScroll) CHOSEN.remove(page.title); // the setting asked for must be there
			List<String> topics = new ArrayList<>();
			for (Group gr : page.groups) if (named(gr) && !topics.contains(gr.header())) topics.add(gr.header());
			String chosen = CHOSEN.getOrDefault(page.title, "");
			if (!topics.contains(chosen)) chosen = "";
			if (topics.size() >= 3) {
				topics.add(0, "");
				int cx = 0;
				for (String t : topics) {
					int tw = font.width(chipName(t)) + 20;
					if (cx > 0 && cx + tw > iw) {
						cx = 0;
						y += 22;
					}
					chips.add(new Object[] {t, new int[] {cx, y, tw}});
					cx += tw + 5;
				}
				y += 27;
			} else chosen = "";
			only = !chosen.isEmpty();
			left = rightCol = y;
			for (int gi = 0; gi < page.groups.size(); gi++) {
				Group gr = page.groups.get(gi);
				if (hero && m != null && gi == 0) continue; // the main switch stands in the card
				if (!chosen.isEmpty() && !chosen.equals(gr.header())) continue;
				if (app == Front.NOW) { // its rows belong to other pages: theirs hide them, this one does not
					y = add(iw, y, gr.header(), "", gr.opts().stream().filter(Front::shows).toList(), true);
					continue;
				}
				y = add(iw, y, gr.header(), gr.footer(), gr.opts(), false);
			}
		} else {
			blurb = List.of();
			y = 2;
			left = rightCol = y;
			int i = 0;
			while (i < results.size()) { // one block per place: "Mining › Commissions"
				Opt first = results.get(i);
				List<Opt> same = new ArrayList<>();
				while (i < results.size() && results.get(i).owner() == first.owner() && results.get(i).group() == first.group()) same.add(results.get(i++));
				y = add(iw, y, place(first), "", same, true);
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

	/** On Now: its rows, with their shorter names. */
	private List<Front.Row> first() {
		return app == Front.NOW ? Front.nowRows : List.of();
	}

	/** How far down the two columns are filled. */
	private int left, rightCol;

	/** Whether every row of a group has room in one column: then two groups stand side by side. */
	private boolean narrow(List<Opt> rows, int w) {
		for (Opt o : rows) {
			if (o.kind == Opt.Kind.PREVIEW) return false;
			if (rowWidth(o) > w) return false;
		}
		return true;
	}

	/** Let the controls take their own line before a name or hint would be clipped. */
	private int rowWidth(Opt o) {
		int label = font.width(names.getOrDefault(o, ShortNames.of(o))) + (o.soft ? font.width("ESP") + 13 : 0);
		if (noted(o)) label = Math.max(label, font.width(ShortNames.note(o)));
		return label + 24 + controlWidth(o);
	}

	/** One topic alone, or what a search found: over the whole width. */
	private boolean only;

	private static boolean named(Group g) {
		if (g.header() == null || g.header().isEmpty()) return false;
		for (Opt o : g.opts()) if (o.visible()) return true;
		return false;
	}

	private int add(int iw, int y, String header, String footer, List<Opt> opts, boolean all) {
		List<Opt> shown = new ArrayList<>();
		for (Opt o : opts) if (all || o.visible()) shown.add(o);
		if (shown.isEmpty()) return y;
		Block b = new Block();
		b.header = header == null ? "" : header;
		int col = (iw - COL_GAP) / 2;
		boolean half = !only && iw >= 440 && !(b.header.isEmpty() && shown.size() == 1) && narrow(shown, col), second = half && rightCol < left;
		b.x = second ? col + COL_GAP : 0;
		b.w = half ? col : iw;
		y = second ? rightCol : half ? left : Math.max(left, rightCol);
		b.y = y;
		boolean said = footer != null && !footer.isEmpty(), head = !b.header.isEmpty();
		if (said) b.footer = Texts.wrap(font, footer, b.w - 24);
		if (head) {
			y += 22;
			if (said) {
				b.footerY = y + 1;
				y += b.footer.size() * 10 + 3;
			}
		}
		b.rowY = new int[shown.size()];
		b.rowH = new int[shown.size()];
		for (int i = 0; i < shown.size(); i++) {
			Opt o = shown.get(i);
			b.rows.add(o);
			b.rowY[i] = y;
			b.rowH[i] = o.kind == Opt.Kind.PREVIEW ? previewH(o) : noted(o) ? Ui.ROW_H2 : Ui.ROW_H;
			if (o.kind != Opt.Kind.PREVIEW && rowWidth(o) > b.w) b.rowH[i] += Ui.ROW_H;
			y += b.rowH[i];
		}
		if (said && !head) { // its sentence stands in the pane, too: over the world alone it could not be read
			b.footerY = y;
			y += b.footer.size() * 10 + 4;
		}
		b.h = y - b.y + (head ? 2 : 0);
		y = b.y + b.h;
		blocks.add(b);
		y += 10;
		if (!half || !second) left = y;
		if (!half || second) rightCol = y;
		return Math.max(left, rightCol);
	}

	/** Where a setting lives, for the search ("Mining › Commissions"; the app's name first when it holds several pages). */
	private static String place(Opt o) {
		StringBuilder s = new StringBuilder();
		Page p = o.owner();
		Front.Area area = p == null ? null : Front.areaOf(Catalog.appOf(p));
		if (area != null && !area.title().equals(p.title)) s.append(area.title()).append(" › ");
		if (p != null && p.parent() != null) s.append(p.parent().title).append(" › ");
		if (p != null) s.append(p.title);
		if (o.group() != null && !o.group().header().isEmpty()) s.append(" › ").append(o.group().header());
		return s.toString();
	}

	/** How well a setting answers the search: its name first, then a word in it, then what only its other words say. */
	static int rank(Opt o, String q) {
		return Math.min(rank(o.title.toLowerCase(Locale.ROOT), q), rank(ShortNames.of(o).toLowerCase(Locale.ROOT), q));
	}

	private static int rank(String t, String q) {
		int at = t.indexOf(q);
		return t.equals(q) ? 0 : at == 0 ? 1 : at > 0 && !Character.isLetterOrDigit(t.charAt(at - 1)) ? 2 : at > 0 ? 3 : 4;
	}

	private void find() {
		if (query.equals(resultsFor)) return;
		resultsFor = query;
		String q = query.strip().toLowerCase(Locale.ROOT);
		List<Opt> r = new ArrayList<>();
		if (!q.isEmpty()) for (Opt o : Catalog.all()) if (!o.locked() && o.matches(q)) r.add(o);
		// the place with the best match first; inside a place the order of its page
		java.util.Map<Group, Integer> best = new java.util.IdentityHashMap<>();
		for (Opt o : r) best.merge(o.group(), rank(o, q), Math::min);
		r.sort(java.util.Comparator.comparingInt(o -> best.get(o.group())));
		results = r;
		searchLine = r.size() + (r.size() == 1 ? " result" : " results") + " for “" + query.strip() + "”  ·  Esc leaves the search";
	}

	// ================================================================================================ input

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		if (listening != null && listening.mouseKey()) { // 6.12.2026: a farming key may be a mouse button
			var keyChange = SettingsHistory.begin();
			listening.bindKey(dev.skyglass.util.Mc.MOUSE + dev.skyglass.util.Mc.button(e));
			keyChange.finish();
			listening = null;
			GlassConfig.save();
			return true;
		}
		int i = hits.find(e.x(), e.y());
		searchFocus = false; // a click anywhere else leaves the search field (what it found stays)
		if (picked != null && (paneAt == null || !inside((int) e.x(), (int) e.y(), paneAt[0], paneAt[1], paneAt[2], paneAt[3])) && !(i >= 0 && hits.kind(i) == H_CARD) && free()) pick(null);
		if (i < 0) {
			renaming = null;
			return super.mouseClicked(e, doubleClick);
		}
		int kind = hits.kind(i), idx = hits.index(i);
		Opt o = hits.ref(i) instanceof Opt op ? op : null;
		if (app == Front.NOW && query.isEmpty()) from = new int[] {hits.x(i), hits.y(i), hits.w(i), hits.h(i)}; // a page grows out of what one pressed
		if (kind != H_PROFILE_RENAME && renaming != null) commitRename();
		SettingsHistory change = switch (kind) {
			case H_CARD -> SettingsHistory.hud();
			case H_ROW -> o.kind == Opt.Kind.SWITCH || o.kind == Opt.Kind.BUTTON ? SettingsHistory.begin() : null;
			case H_THEME, H_MENU_ITEM, H_CONFIRM, H_SEGMENT, H_SWATCH, H_SLIDER, H_STEP,
					Dashboard.H_CYCLE, Dashboard.H_SIZE, Dashboard.H_DEL, Dashboard.H_SAVE, Dashboard.H_GRAB -> SettingsHistory.begin();
			default -> null;
		};
		switch (kind) {
			case H_UNDO -> {
				SettingsHistory.undo();
				laidPage = null;
				resultsFor = null;
				click(1f);
			}
			case H_SEARCH -> {
				if (!finding()) scroll = scrollTarget = 0;
				searchFocus = true;
			}
			case H_CLEAR -> {
				query = "";
				searchFocus = idx == 1;
			}
			case H_DONE -> onClose();
			case H_BACK -> back();
			case H_LOGO -> {
				open(appNamed("About"), null);
			}
			case H_PROFILES -> {
				query = "";
				open(appNamed("Profiles"), null);
			}
			case H_APP -> {
				query = "";
				open((App) hits.ref(i), null);
			}
			case H_CARD -> { // held: it moves with the mouse; let go where it was, it opens
				held = (HudPicture.Card) hits.ref(i);
				HudLayout.Box b = HudLayout.shown(held.element(), width, height);
				heldX = b.x();
				heldY = b.y();
				heldFromX = e.x();
				heldFromY = e.y();
				moved = false;
			}
			case H_OPEN -> {
				pick(null);
				toSetting((Opt) hits.ref(i));
				click(1.1f);
			}
			case H_DOCK -> {
				query = "";
				App to = (App) hits.ref(i);
				if (to == app) scrollTarget = 0;
				else open(to, null);
			}
			case H_CHIP -> {
				String t = (String) hits.ref(i);
				if (t.isEmpty()) CHOSEN.remove(page.title);
				else CHOSEN.put(page.title, t);
				scrollTarget = 0;
				click(1.1f);
			}
			case H_THEME -> {
				GlassConfig.get().theme = Theme.values()[idx].id;
				Opt.dirty = true;
				click(1.2f);
			}
			case H_PAGE -> {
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
				if (kind < Dashboard.H_EDIT) return false;
				dash.clicked(kind, idx, hits.ref(i), e.x(), e.y());
				click(1.1f);
			}
		}
		if (change != null) {
			if (kind == H_SLIDER || kind == H_CARD || kind == Dashboard.H_GRAB) gesture = change;
			else change.finish();
		}
		return true;
	}

	private void finishGesture() {
		if (gesture != null) gesture.finish();
		gesture = null;
	}

	/** A click on a whole row: a switch flips, a button runs (or asks first), a link opens its page or screen. */
	private void activate(Opt o) {
		switch (o.kind) {
			case SWITCH -> {
				o.toggle();
				flip(o.on());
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
				} else if (app == Front.NOW) open(Catalog.appOf(o.page()), o.page());
				else go(o.page(), 1);
			}
			case FOLD -> {
				o.run();
				flip(o.on());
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
		if (dash.drag(e.x(), e.y())) return true;
		if (held != null) {
			double ox = e.x() - heldFromX, oy = e.y() - heldFromY;
			if (Math.abs(ox) + Math.abs(oy) > 2) moved = true;
			if (moved && pictureAt != null) {
				HudLayout.Box b = HudLayout.shown(held.element(), width, height);
				float to = (float) (heldX + ox * width / (pictureAt[2] - 4)), down = (float) (heldY + oy * height / (pictureAt[3] - 4));
				HudLayout.moveTo(held.element(), Math.max(0, Math.min(width - b.w(), to)), Math.max(0, Math.min(height - b.h(), down)), width, height);
				Opt.dirty = true;
			}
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
		finishGesture();
		if (dash.release()) return true;
		if (held != null) {
			if (!moved) {
				pick(held == picked ? null : held);
				click(1.1f);
			}
			held = null;
			return true;
		}
		if (dragging != null) {
			dragging = null;
			return true;
		}
		return super.mouseReleased(e);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		if (menuOpt != null || sheetOpt != null) return true;
		if (app == Front.NOW && !finding()) return dash.scrolled(sy);
		scrollTarget -= (float) sy * 34f;
		scrolledAt = System.currentTimeMillis();
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		int k = e.key();
		if (listening != null) {
			var keyChange = SettingsHistory.begin();
			listening.bindKey(k == InputConstants.KEY_ESCAPE ? -1 : dev.skyglass.util.Mc.saved(k));
			keyChange.finish();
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
				if (menuHover >= 0) {
					var change = SettingsHistory.begin();
					menuOpt.pick(menuHover);
					change.finish();
				}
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
		if (dash.typing() && app == Front.NOW) return dash.key(e);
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
			scroll = scrollTarget = 0;
			searchFocus = true;
			return true;
		}
		if (k == InputConstants.KEY_ESCAPE) {
			if (!query.isEmpty()) query = "";
			else if (picked != null) pick(null);
			else if (app != Front.NOW) back();
			else if (!dash.leave()) onClose();
			return true;
		}
		if ((k == InputConstants.KEY_LEFT || k == InputConstants.KEY_RIGHT) && hoverOpt != null) {
			int dir = k == InputConstants.KEY_LEFT ? -1 : 1;
			var change = SettingsHistory.begin();
			switch (hoverOpt.kind) {
				case SLIDER, STEPPER -> hoverOpt.stepBy(dir);
				case SEGMENTED -> hoverOpt.pick(hoverOpt.index() + dir);
				case SWATCHES -> hoverOpt.pick(Math.max(0, hoverOpt.index()) + dir);
				default -> {
				}
			}
			change.finish();
			return true;
		}
		if ((k == InputConstants.KEY_UP || k == InputConstants.KEY_DOWN) && query.isEmpty()) { // the next category of the sidebar
			List<App> list = Front.areaOf(app) == null ? List.of(Front.NOW) : Front.areaOf(app).apps();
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
		if (!searchFocus && app == Front.NOW && dash.typing()) return e.isAllowedChatCharacter() && dash.typed(e.codepointAsString());
		if (!searchFocus) return false;
		if (!e.isAllowedChatCharacter()) return false;
		if (query.length() < 128) {
			query += e.codepointAsString();
			scrollTarget = scroll = 0;
		}
		return true;
	}

	private void commitRename() {
		if (renaming != null && !renameText.isBlank()) Profiles.rename(renaming, renameText);
		renaming = null;
	}

	/** Ctrl+V in the search field: the clipboard's text behind what is there (one line, at most 128 characters in all). */
	private void paste(String clip) {
		if (clip == null || clip.isEmpty()) return;
		StringBuilder b = new StringBuilder(query);
		for (int i = 0; i < clip.length() && b.length() < 128;) {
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
		finishGesture();
		commitRename();
		GlassConfig.save();
		Profiles.saveActive(); // the active profile keeps what was changed
		Opt.dirty = false;
		rememberedApp = rememberedPage = null; // the next time it opens on the dashboard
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
		if (a == Front.NOW && app != Front.NOW) { // it goes back into where it came from
			lastApp = app;
			lastPage = page;
		}
		app = a;
		page = at != null ? at : a.pages.isEmpty() ? null : a.pages.get(0);
		settle();
		pageDir = 1;
		motion.snap(PAGE, 0.4f);
		menuOpt = null;
		listening = null;
		renaming = null;
		scroll = scrollTarget = 0;
		laidPage = null;
		pick(null);
		searchFocus = false;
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

	/** Back: from a sub page to its page, from a page to the dashboard. */
	private void back() {
		if (page != null && page.parent() != null) go(page.parent(), -1);
		else open(Front.NOW, null);
	}

	/** A page by its title in the open app (sub pages included). */
	private Page findPage(String title) {
		if (title == null || app == null) return null;
		Page p = Catalog.page(title);
		return p != null && app.holds(p) ? p : null;
	}

	/** A hit for a part of a row, cut to the visible content. */
	void clipHit(int x, int y, int w, int h, int top, int bottom, int kind, int index, Object ref) {
		int y0 = Math.max(y, top), y1 = Math.min(y + h, bottom);
		if (y1 > y0) hits.add(x, y0, w, y1 - y0, kind, index, ref);
	}

	static boolean inside(int mx, int my, int x, int y, int w, int h) {
		return mx >= x && my >= y && mx < x + w && my < y + h;
	}

	private void flip(boolean on) {
		if (GlassConfig.get().tones) dev.skyglass.sound.Tones.touch(on ? dev.skyglass.sound.Tone.ON : dev.skyglass.sound.Tone.OFF);
		else click(on ? 1.15f : 0.9f);
	}

	private void click(float pitch) {
		if (minecraft != null && minecraft.player != null) dev.skyglass.sound.Tones.play(SoundEvents.UI_BUTTON_CLICK.value(), 0.22f, pitch);
	}
}
