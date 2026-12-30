package dev.skyglass.settings;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.config.DashWidget;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Theme;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Symbols;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;

/**
 * The first view of the settings (28.12.2026, asked for: a config gui between an iPhone and a page of Apple's): a large title, the place one is in and the HUD,
 * and under it every category as a tile, by what it is for. Whoever wants puts own widgets on top, made from any settings: "Edit" moves, resizes and removes
 * them and adds new ones. Drawn into {@link SettingsScreen}, which has the rows, the texts and the hits.
 */
final class Dashboard {
	static final int H_EDIT = 50, H_ADD = 51, H_DEL = 52, H_SIZE = 53, H_PEN = 54, H_GRAB = 55, H_PICK = 56, H_READY = 57, H_NAME = 58, H_FILTER = 59, H_COLOR = 60, H_SETSIZE = 61, H_SAVE = 62,
			H_CANCEL = 63, H_CYCLE = 64;
	private static final int GAP = 9, CELL = 84, R = 14, COLS = 4, MOST = 6;
	private static final int[] COLORS = {Ui.BLUE, 0x5AC8FA, 0x2FD6AC, 0x30D158, 0xFFB52E, 0xFF7A45, 0xFF375F, 0xF472B6, 0xA78BFA, 0x8E95A3};
	private static final String[] SIZES = {"Small", "Wide", "Large"};

	private final SettingsScreen s;
	private boolean edit;
	private float scroll, scrollTarget, listScroll, listTarget;

	/** The widget being made or changed, where it stands in the list (-1: a new one), and which field one writes in (1 name, 2 the list's filter). */
	private DashWidget draft;
	private int draftAt = -1, typing;
	private String filter = "";
	private List<Entry> entries = List.of();
	private String entriesFor;

	private DashWidget dragged;
	private double dragDx, dragDy, mouseX, mouseY;

	Dashboard(SettingsScreen s) {
		this.s = s;
	}

	// ------------------------------------------------------------------------------------------------ the widgets

	private static List<DashWidget> first() {
		return new ArrayList<>(List.of(new DashWidget("place", "", 0, 1), new DashWidget("hud", "", 0, 0), new DashWidget("look", "", 0, 0)));
	}

	private static List<DashWidget> start;

	static List<DashWidget> widgets() {
		List<DashWidget> own = GlassConfig.get().dashboard;
		if (own != null) return own;
		return start != null ? start : (start = first());
	}

	/** The player's own list from now on. */
	private static List<DashWidget> mine() {
		GlassConfig c = GlassConfig.get();
		if (c.dashboard == null) {
			c.dashboard = new ArrayList<>();
			for (DashWidget w : widgets()) c.dashboard.add(w.copy());
		}
		Opt.dirty = true;
		return c.dashboard;
	}

	private static Map<String, Opt> ids = Map.of();
	private static Map<Opt, String> names = Map.of();
	private static List<Opt> idsFrom;

	private static void known() {
		if (idsFrom == Catalog.all()) return;
		idsFrom = Catalog.all();
		ids = AiSettings.ids();
		names = new HashMap<>();
		ids.forEach((id, o) -> names.put(o, id));
	}

	/** The settings of an own widget that are there in this edition right now. */
	static List<Opt> settings(DashWidget w) {
		known();
		List<Opt> out = new ArrayList<>();
		if (w.opts != null) for (String id : w.opts) {
			Opt o = ids.get(id);
			if (o != null && !o.locked() && out.size() < MOST) out.add(o);
		}
		return out;
	}

	/** Whether a setting can stand on a widget. */
	static boolean fits(Opt o) {
		return !o.locked() && switch (o.kind) {
			case SWITCH, SEGMENTED, MENU, SLIDER, STEPPER, SWATCHES, LINK, SCREEN -> true;
			default -> false;
		};
	}

	private static int wide(DashWidget w) {
		return w.size == 0 ? 1 : 2;
	}

	private static int high(DashWidget w) {
		return w.size == 2 ? 2 : 1;
	}

	private record Tile(DashWidget w, int x, int y, int width, int height) {
	}

	/** Puts the widgets on their grid, each where it first has room; the last one is how far down it goes. */
	static int[][] place(List<DashWidget> list, int cols) {
		List<boolean[]> taken = new ArrayList<>();
		int[][] at = new int[list.size() + 1][2];
		int rows = 0;
		for (int i = 0; i < list.size(); i++) {
			int cw = Math.min(cols, wide(list.get(i))), ch = high(list.get(i));
			search:
			for (int r = 0;; r++) {
				while (taken.size() < r + ch) taken.add(new boolean[cols]);
				for (int c = 0; c + cw <= cols; c++) {
					boolean free = true;
					for (int a = 0; a < ch; a++) for (int b = 0; b < cw; b++) free &= !taken.get(r + a)[c + b];
					if (!free) continue;
					for (int a = 0; a < ch; a++) for (int b = 0; b < cw; b++) taken.get(r + a)[c + b] = true;
					at[i] = new int[] {c, r};
					rows = Math.max(rows, r + ch);
					break search;
				}
			}
		}
		at[list.size()] = new int[] {0, rows};
		return at;
	}

	// ------------------------------------------------------------------------------------------------ drawing

	/** The field of a widget: glass in its colour, brighter where the light falls; Classic: flat. */
	static void tile(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int rgb, float strong, float hover) {
		if (Theme.classic()) {
			Glass.flat(g, x, y, w, h, Ui.R_GROUP, Glass.lerp(Theme.F_CARD, Theme.F_HOT, hover), 0, 1f);
			return;
		}
		if (strong < 0.3f) Glass.pane(g, x, y, w, h, r, 1f, false); // a breath of colour alone could not be read on
		if (strong < 0.3f) {
			fill(g, x, y, w, h, r, Glass.lighten(rgb, 0.18f), Glass.lerp(0xFF000000 | rgb, 0xFF000000, 0.22f), Math.round(0x34 + 0x9C * strong + 0x12 * hover), Math.round(0x14 + 0x84 * strong + 0x0C * hover));
			return;
		}
		// white words stand on it: a bright colour is taken back until one can read them over snow, too
		boolean light = dev.skyglass.gui.Tone.light();
		float thick = light ? Math.max(strong, 0.92f) : strong;
		int behind = light ? 0xFFF4F6F8 : 0xFF8C8E92, c = rgb;
		for (int i = 0; i < 24 && dev.skyglass.gui.Tone.contrast(Glass.lerp(behind, 0xFF000000 | Glass.lighten(c, 0.06f), thick) & 0xFFFFFF, 0xFFFFFF) < 3.9; i++) c = Glass.lerp(0xFF000000 | c, 0xFF000000, 0.05f) & 0xFFFFFF;
		int c0 = Glass.lighten(c, 0.06f + 0.06f * hover), c1 = Glass.lerp(0xFF000000 | c, 0xFF000000, 0.16f), a0 = Math.round(255 * Math.min(1, thick + 0.08f)), a1 = Math.round(255 * thick);
		Glass.asIs(g, () -> {
			if (hover == 0) Glass.kept(g, new Filled(w, h, r, c0, c1, a0, a1, Glass.hp()), x, y, () -> fill(g, 0, 0, w, h, r, c0, c1, a0, a1));
			else fill(g, x, y, w, h, r, c0, c1, a0, a1);
		});
	}

	private record Filled(float w, float h, float r, int c0, int c1, int a0, int a1, float pixel) {}

	private static void fill(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int c0, int c1, int a0, int a1) {
		Glass.shape(g, x, y, w, h, r, (px, py) -> {
			float t = Math.max(0, Math.min(1, ((px - x) / w + (py - y) / h) / 2));
			return Ui.argb(Math.round(a0 + (a1 - a0) * t), Glass.lerp(0xFF000000 | c0, 0xFF000000 | c1, t) & 0xFFFFFF);
		});
		Glass.stroke(g, x, y, w, h, r, 1f, (px, py) -> Ui.argb(Math.round(0x4A - 0x36 * Math.max(0, Math.min(1, (py - y) / h))), 0xFFFFFF));
	}

	private final List<float[]> icons = new ArrayList<>();

	private void icon(int icon, float x, float y, float size, float alpha) {
		icons.add(new float[] {icon, x, y, size, alpha, 0});
	}

	/** White, on a field in its colour. */
	private void sign(int icon, float x, float y, float size) {
		icons.add(new float[] {icon, x, y, size, 1f, 1});
	}

	private void flush(GuiGraphicsExtractor g) {
		for (float[] i : icons) {
			if (i[5] != 0) App.glyph(g, (int) i[0], i[1], i[2], i[3], Ui.fade(0xFFFEFEFE, i[4]));
			else App.draw(g, (int) i[0], i[1], i[2], i[3], Ui.fade(0xFFFFFFFF, i[4]));
		}
		icons.clear();
		s.texts.flush(g, s.font());
	}

	void draw(GuiGraphicsExtractor g, int mx, int my, int x, int top, int w, int bottom) {
		mouseX = mx;
		mouseY = my;
		if (draft != null) {
			builder(g, mx, my, x, top, w, bottom);
			return;
		}
		int ww = Math.min(w - 24, Math.min(760, Math.max(440, Math.round(w * 0.8f)))), ix = x + (w - ww) / 2, cols = ww >= 400 ? COLS : 2;
		int cell = (ww - (cols - 1) * GAP) / cols;
		scrollTarget = Math.max(0, scrollTarget);
		scroll += (scrollTarget - scroll) * (1f - (float) Math.exp(-s.motion.dt() * 16f));
		List<DashWidget> list = widgets();
		int[][] at = place(list, cols);
		// where the window is higher than the page needs, the page grows: first its widgets and symbols, then the room above it
		isles = apps(true);
		rest = apps(false);
		int rows = at[list.size()][1], lines = lines(isles, ww) + lines(rest, ww), need = 50 + rows * (CELL + GAP) + lines * ICON_H + 2 * 32 + 8, spare = Math.max(0, bottom - top - need), gain = rows * TALLER + lines * ICON_MORE;
		float grown = gain == 0 ? 0 : Math.min(1, spare / (float) gain);
		int cellH = CELL + Math.round(TALLER * grown);
		iconMore = Math.round(ICON_MORE * grown);
		int oy = top - Math.round(scroll) + Math.min(36, Math.max(0, spare - gain) / 3);
		Map<Opt, String> before = s.names;
		s.names = new HashMap<>();
		g.enableScissor(x, top, x + w, bottom);
		int end;
		Tile floating = null;
		lookAt = null;
		Glass.begin();
		try {
			// the greeting, and what one can do with the widgets
			Page here = Front.now();
			s.texts.add("SkyGlass", ix, oy + 13, Ui.LABEL, 2);
			s.texts.add(Texts.fit(s.font(), here.title.equals("SkyGlass") ? "Everything in one place" : "You are here: " + here.title, ww - 230), ix, oy + 32, Ui.LABEL);
			if (oy + 13 >= top) s.round(g, mx, my, ix + ww - 20, oy + 15, Symbols.XMARK, SettingsScreen.H_DONE);
			int bx = button(g, mx, my, ix + ww - 28, oy + 16, edit ? "Done" : "Edit", H_EDIT, edit ? Controls.Style.FILLED : Controls.Style.GRAY, top, bottom) - 7;
			if (edit) button(g, mx, my, bx, oy + 16, "Add widget", H_ADD, Controls.Style.TINTED, top, bottom);
			else {
				int px = s.profile(g, mx, my, bx, oy + 12);
				s.clipHit(px, oy + 12, bx - px, 26, top, bottom, SettingsScreen.H_PROFILES, 0, null);
			}
			int gy = oy + 50;
			List<Tile> tiles = new ArrayList<>();
			for (int i = 0; i < list.size(); i++) {
				DashWidget d = list.get(i);
				int cw = Math.min(cols, wide(d)), tw = cw * cell + (cw - 1) * GAP, th = high(d) * cellH + (high(d) - 1) * GAP;
				float sx = s.motion.spring(List.of(System.identityHashCode(d), "x"), at[i][0] * (cell + GAP)), sy = s.motion.spring(List.of(System.identityHashCode(d), "y"), at[i][1] * (cellH + GAP));
				if (d == dragged) floating = new Tile(d, (int) (mx - dragDx), (int) (my - dragDy), tw, th);
				else tiles.add(new Tile(d, ix + Math.round(sx), gy + Math.round(sy), tw, th));
			}
			for (Tile t : tiles) if (t.y + t.height > top && t.y < bottom) widget(g, mx, my, t, top, bottom, false);
			int left = gy + at[list.size()][1] * (cellH + GAP);
			end = categories(g, mx, my, ix, left + 2, ww, top, bottom) - top + Math.round(scroll);
			if (floating != null) widget(g, mx, my, floating, top, bottom, true);
		} finally {
			Glass.end(g);
			s.names = before;
		}
		flush(g);
		look(g);
		g.disableScissor();
		scrollTarget = Math.min(scrollTarget, Math.max(0, end - (bottom - top) + 8));
	}

	private int button(GuiGraphicsExtractor g, int mx, int my, int right, int y, String label, int kind, Controls.Style style, int top, int bottom) {
		int w = s.font().width(label) + 20, x = right - w;
		if (kind == H_EDIT || kind == H_ADD) Glass.pane(g, x, y, w, 18, 9, 1f, false); // it stands on the world, not on a pane
		Controls.button(g, s.font(), s.texts, x, y, w, 18, label, style, s.motion.fade("dash" + kind, SettingsScreen.inside(mx, my, x, y, w, 18), 10f), 1f);
		s.clipHit(x, y, w, 18, top, bottom, kind, 0, null);
		return x;
	}

	private void widget(GuiGraphicsExtractor g, int mx, int my, Tile t, int top, int bottom, boolean lifted) {
		DashWidget d = t.w;
		int x = t.x, y = t.y, w = t.width, h = t.height;
		boolean over = SettingsScreen.inside(mx, my, x, y, w, h) && my >= top && my < bottom;
		float hv = s.motion.fade(d, over && !edit || lifted, 9f);
		App app = d.kind.equals("app") ? Front.app(d.title) : d.kind.equals("place") ? Front.face() : d.kind.equals("hud") ? Front.app("HUD") : d.kind.equals("look") ? Front.app("Appearance") : null;
		int rgb = (app != null ? app.color : d.color) & 0xFFFFFF;
		if (lifted && !Theme.classic()) Glass.shadow(g, x, y + 4, w, h, R, 14, 110);
		int body = edit ? -1 : top; // while one edits, a widget is only moved: nothing in it answers
		switch (d.kind) {
			case "place" -> {
				tile(g, x, y, w, h, R, rgb, 0.72f, hv);
				if (!edit) s.clipHit(x, y, w, h, top, bottom, SettingsScreen.H_APP, 0, app == Front.NOW ? Front.app("HUD") : app);
				if (!edit) sign(app == Front.NOW ? Front.NOW_ICON : app.icon, x + w - 29, y + 8, 19);
				s.texts.add(Texts.fit(s.font(), app == Front.NOW ? "Always with you" : Front.now().title, w - 46), x + 12, y + 9, 0xFFFEFEFE);
				s.texts.add("Click to switch", x + 12, y + 20, 0xFFFEFEFE);
				pills(g, mx, my, Front.here(), x, y + 33, w, h - 41, rgb, body, bottom);
			}
			case "look" -> {
				if (Theme.classic()) tile(g, x, y, w, h, R, rgb, 0.5f, hv);
				else {
					Glass.shape(g, x, y, w, h, R, (px, py) -> {
						float f = Math.max(0, Math.min(1, ((px - x) / w + (py - y) / h) / 2));
						return Ui.argb(0xD2, (f < 0.5f ? Glass.lerp(0xFF9A58E0, 0xFFD64A93, f * 2) : Glass.lerp(0xFFD64A93, 0xFFD9733F, f * 2 - 1)) & 0xFFFFFF);
					}, 0.5f);
					if (hv > 0.01f) Glass.round(g, x, y, w, h, R, Ui.argb(Math.round(0x1C * hv), 0xFFFFFF));
					Glass.stroke(g, x, y, w, h, R, 1f, (px, py) -> 0x50FFFFFF);
				}
				if (!edit) s.clipHit(x, y, w, h, top, bottom, SettingsScreen.H_APP, 0, app);
				if (!edit) lookAt = new int[] {x, y, w, h};
				s.texts.add("Look", x + 12, y + h - 27, 0xFFFEFEFE);
				s.texts.add(Texts.fit(s.font(), Theme.cur().label + (Theme.classic() ? "" : GlassConfig.get().lightMode ? ", light" : ", dark"), w - 20), x + 12, y + h - 16, 0xFFFEFEFE);
			}
			case "hud" -> {
				picture(g, x, y, w, h, hv);
				if (!edit) s.clipHit(x, y, w, h, top, bottom, SettingsScreen.H_APP, 0, app);
			}
			case "app" -> {
				if (app == null) return;
				tile(g, x, y, w, h, R, rgb, 0, hv);
				if (!edit) s.clipHit(x, y, w, h, top, bottom, SettingsScreen.H_APP, 0, app);
				icon(app.icon, x + 10, y + 10, h > CELL ? 40 : 24, app.off() ? 0.5f : 1f);
				s.texts.add(Texts.fit(s.font(), app.title, w - 20), x + 11, y + h - 28, Ui.LABEL);
				String say = Front.state(app);
				s.texts.add(Texts.fit(s.font(), say.isEmpty() ? "Open" : say, w - 20), x + 11, y + h - 16, Ui.SECONDARY);
			}
			default -> own(g, mx, my, d, x, y, w, h, rgb, hv, body, bottom);
		}
		if (!edit || lifted) return;
		s.clipHit(x, y, w, h, top, bottom, H_GRAB, 0, d);
		if (!Theme.classic()) Glass.stroke(g, x, y, w, h, R, 1f, (px, py) -> 0x70FFFFFF);
		round(g, mx, my, x + w - 21, y + 5, Symbols.XMARK, Ui.RED, H_DEL, d, top, bottom);
		boolean pen = d.kind.equals("own");
		if (pen) round(g, mx, my, x + w - 40, y + 5, Symbols.CHEVRON_RIGHT, Ui.accent(), H_PEN, d, top, bottom);
		String size = SIZES[Math.max(0, Math.min(2, d.size))];
		int sw = s.font().width(size) + 14, sx = x + w - (pen ? 43 : 24) - sw, sy = y + 5;
		Glass.round(g, sx, sy, sw, 16, 8, 0xE0181A20);
		s.texts.add(size, sx + 7, sy + 4, Ui.LABEL);
		s.clipHit(sx, sy, sw, 16, top, bottom, H_SIZE, 0, d);
	}

	private void round(GuiGraphicsExtractor g, int mx, int my, int x, int y, Symbols.Glyph sign, int rgb, int kind, DashWidget d, int top, int bottom) {
		boolean over = SettingsScreen.inside(mx, my, x, y, 16, 16);
		Glass.round(g, x, y, 16, 16, 8, Ui.argb(0xFF, over ? Glass.lighten(rgb, 0.15f) : rgb & 0xFFFFFF));
		Symbols.draw(g, sign, x + (sign == Symbols.XMARK ? 6 : 7), y + 6, 0xFFFFFFFF);
		s.clipHit(x, y, 16, 16, top, bottom, kind, 0, d);
	}

	/** Switches as small fields to press: a dot in the widget's colour says that it is on. */
	private void pills(GuiGraphicsExtractor g, int mx, int my, List<Front.Row> rows, int x, int y, int w, int h, int rgb, int top, int bottom) {
		int n = Math.min(rows.size(), h > 66 ? MOST : h > 34 ? 4 : 2), lines = Math.max(1, (n + 1) / 2), pw = (w - 20 - 6) / 2, ph = Math.min(38, (h - (lines - 1) * 6) / lines);
		for (int i = 0; i < n; i++) pill(g, mx, my, rows.get(i).opt(), rows.get(i).name(), x + 10 + i % 2 * (pw + 6), y + i / 2 * (ph + 6), pw, ph, rgb, top, bottom);
	}

	private void pill(GuiGraphicsExtractor g, int mx, int my, Opt o, String name, int x, int y, int w, int h, int rgb, int top, int bottom) {
		boolean over = top >= 0 && SettingsScreen.inside(mx, my, x, y, w, h) && my >= top && my < bottom && s.free();
		if (over) s.hoverOpt = o;
		float hv = s.motion.fade(List.of(o, "pill"), over, 12f), on = Math.max(0, Math.min(1, s.motion.spring(List.of(o, "on"), o.kind == Opt.Kind.SWITCH && !o.on() ? 0f : 1f)));
		boolean flat = Theme.classic();
		int fill = flat ? Glass.lerp(Theme.F_CTRL, Theme.F_HOT, hv) : Glass.lerp(Ui.argb(Math.round(0x46 + 0x18 * hv), 0x000000), Ui.argb(Math.round(0xDC + 0x20 * hv), 0xFEFEFE), on);
		Glass.round(g, x, y, w, h, flat ? Ui.R_CONTROL : 9, fill);
		dot(g, x + w - 14, y + (h - 6) / 2f, on, flat ? Ui.accent() : Glass.lerp(0xFF000000 | rgb, 0xFF000000, 0.12f) & 0xFFFFFF);
		s.texts.add(Texts.fit(s.font(), name, w - 26), x + 9, y + (h - 8) / 2, flat ? Glass.lerp(0xFFB9C0CC, Ui.LABEL, on) : on > 0.5f ? dev.skyglass.gui.Tone.INK : 0xE8FEFEFE);
		if (top >= 0) s.clipHit(x, y, w, h, top, bottom, o.kind == Opt.Kind.SWITCH || o.kind == Opt.Kind.LINK || o.kind == Opt.Kind.SCREEN ? SettingsScreen.H_ROW : H_CYCLE, 0, o);
	}

	private static void dot(GuiGraphicsExtractor g, float x, float y, float on, int rgb) {
		int full = Ui.argb(Math.round(0xFF * on), rgb), ring = Ui.argb(Math.round(0x70 * (1 - on)), 0xFFFFFF);
		Glass.shape(g, x, y, 6, 6, 3, (px, py) -> full);
		Glass.stroke(g, x, y, 6, 6, 3, 1f, (px, py) -> ring);
	}

	/** One of the player's own: small, it is one big switch; wide and large, its settings with their controls. */
	private void own(GuiGraphicsExtractor g, int mx, int my, DashWidget d, int x, int y, int w, int h, int rgb, float hv, int top, int bottom) {
		List<Opt> opts = settings(d);
		String title = d.title == null || d.title.isBlank() ? opts.isEmpty() ? "New widget" : ShortNames.of(opts.get(0)) : d.title;
		if (d.size == 0) {
			Opt o = opts.isEmpty() ? null : opts.get(0);
			float on = o == null ? 0 : Math.max(0, Math.min(1, s.motion.spring(List.of(d, "on"), o.kind == Opt.Kind.SWITCH && o.on() ? 1f : 0f)));
			tile(g, x, y, w, h, R, rgb, on * 0.7f, hv);
			if (o == null) {
				s.texts.add("Nothing in it", x + 11, y + h - 16, Ui.SECONDARY);
				return;
			}
			if (hv > 0.5f && top >= 0) s.hoverOpt = o;
			dot(g, x + w - 17, y + 12, on, Theme.classic() ? Ui.accent() : 0xFFFFFF);
			List<String> lines = Texts.wrap(s.font(), title, w - 34);
			for (int i = 0; i < Math.min(2, lines.size()); i++) s.texts.add(Texts.fit(s.font(), lines.get(i), w - 34), x + 11, y + 11 + i * 11, Ui.LABEL);
			String v = o.kind == Opt.Kind.SWITCH ? o.on() ? "On" : "Off" : o.valueText();
			s.texts.add(Texts.fit(s.font(), v.isEmpty() ? "Open" : v, w - 20), x + 11, y + h - 16, Glass.lerp(Ui.SECONDARY, 0xFFFFFFFF, on));
			if (top >= 0) s.clipHit(x, y, w, h, top, bottom, o.kind == Opt.Kind.SWITCH || o.kind == Opt.Kind.LINK || o.kind == Opt.Kind.SCREEN ? SettingsScreen.H_ROW : H_CYCLE, 0, o);
			return;
		}
		tile(g, x, y, w, h, R, rgb, 0, hv * 0.4f);
		s.texts.add(Texts.fit(s.font(), title, w - 24), x + 12, y + 10, Theme.classic() ? Ui.LABEL : 0xFF000000 | Glass.lighten(rgb, 0.45f));
		if (top < 0 && draft == null) { // while one edits: what is in it, without its controls
			for (int i = 0; i < Math.min(opts.size(), d.size == 2 ? MOST : 2); i++) s.texts.add(Texts.fit(s.font(), ShortNames.of(opts.get(i)), w - 24), x + 12, y + 31 + i * Ui.ROW_H, Ui.SECONDARY);
			return;
		}
		int n = Math.min(opts.size(), d.size == 2 ? MOST : 2), ry = y + 24;
		for (int i = 0; i < n; i++, ry += Ui.ROW_H) {
			Opt o = opts.get(i);
			s.names.put(o, s.names.getOrDefault(o, ShortNames.of(o)));
			s.row(g, o, mx, my, x, ry, w, Ui.ROW_H, top < 0 ? Integer.MAX_VALUE : top, bottom, 1f);
		}
		if (n == 0) s.texts.add("Edit it to put settings in", x + 12, ry + 6, Ui.SECONDARY);
	}

	/** Your HUD in small. */
	private void picture(GuiGraphicsExtractor g, int x, int y, int w, int h, float hv) {
		boolean flat = Theme.classic();
		int r = flat ? Ui.R_GROUP : R;
		HudPicture.draw(g, s.hud, x, y, w, h, r, s.width, s.height, null, 1f);
		Glass.asIs(g, () -> Glass.shape(g, x, y, w, h, r, (px, py) -> Ui.argb(Math.round(Math.max(0, 0xB0 * (1 - (y + h - py) / Math.min(h, 40f)))), 0x000000), 1 - Math.min(1, 40f / h)));
		if (hv > 0.01f) Glass.shape(g, x, y, w, h, r, (px, py) -> Ui.argb(Math.round(0x18 * hv), 0xFFFFFF));
		if (!flat) Glass.stroke(g, x, y, w, h, r, 1f, (px, py) -> 0x38FFFFFF);
		s.texts.add("HUD", x + 12, y + h - 27, 0xFFFEFEFE);
		s.texts.add(s.hud.size() + (s.hud.size() == 1 ? " card" : " cards"), x + 12, y + h - 16, 0xFFFEFEFE);
	}

	/** Where the look's widget stands in this frame. */
	private int[] lookAt;

	/** The height of a row of symbols, how much taller a widget and such a row get where there is room, and how much of it now. */
	private static final int ICON_H = 47, TALLER = 34, ICON_MORE = 12;
	private int iconMore;

	private static List<App> apps(boolean islands) {
		List<App> out = new ArrayList<>();
		for (Front.Area a : Front.areas()) if (a.apps().get(0) != Front.NOW && a.title().equals("Islands") == islands) out.addAll(a.apps());
		return out;
	}

	private static int across(int w) {
		return Math.max(4, Math.min(8, (w - 8) / 60));
	}

	/** Both fields of symbols, sorted once per frame. */
	private List<App> isles = List.of(), rest = List.of();

	private static int lines(List<App> apps, int w) {
		return (apps.size() + across(w) - 1) / across(w);
	}

	/** On the look's widget a small card of the HUD, in the theme that is chosen. */
	private void look(GuiGraphicsExtractor g) {
		if (lookAt == null) return;
		dev.skyglass.ui.Widget w = Samples.farming().layout(s.font());
		float k = Math.min((lookAt[2] - 22) / 150f, (lookAt[3] - 40f) / w.height());
		if (k < 0.3f) return;
		g.pose().pushMatrix();
		g.pose().translate(lookAt[0] + 11, lookAt[1] + 8);
		g.pose().scale(k, k);
		Theme.hud = true;
		try {
			w.draw(g, s.font(), 0, 0);
		} finally {
			Theme.hud = false;
			g.pose().popMatrix();
		}
	}

	/** Every category as its symbol with the name under it: first where one plays, then SkyGlass's own. Gives back where it ends. */
	private int categories(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int top, int bottom) {
		y = field(g, mx, my, "Islands", isles, x, y, w, top, bottom);
		int head = y;
		y = field(g, mx, my, "SkyGlass", rest, x, y, w, top, bottom);
		String v = dev.skyglass.SkyGlass.version(); // small, at the edge of the last field
		int vx = x + w - 12 - s.font().width(v);
		s.texts.add(v, vx, head + 8, Ui.SECONDARY);
		s.clipHit(vx - 4, head + 4, s.font().width(v) + 8, 14, top, bottom, SettingsScreen.H_LOGO, 0, null);
		return y;
	}

	private int field(GuiGraphicsExtractor g, int mx, int my, String title, List<App> apps, int x, int y, int w, int top, int bottom) {
		int cols = across(w), cw = (w - 8) / cols, ch = ICON_H + iconMore, lines = (apps.size() + cols - 1) / cols, h = 20 + lines * ch + 3;
		s.texts.add(title, x + 12, y + 8, Ui.SECONDARY);
		if (y + h > top && y < bottom) Glass.pane(g, x, y, w, h, R, 1f, false);
		for (int i = 0; i < apps.size(); i++) {
			App app = apps.get(i);
			int ax = x + 4 + i % cols * cw, ay = y + 19 + i / cols * ch;
			if (ay + ch <= top || ay >= bottom) continue;
			boolean over = !edit && SettingsScreen.inside(mx, my, ax, ay, cw, ch) && my >= top && my < bottom && s.free(), off = app.off();
			float hv = s.motion.fade(app, over, 11f);
			if (hv > 0.01f) Glass.round(g, ax + 2, ay + 1, cw - 4, ch - 2, 9, Ui.argb(Math.round(0x22 * hv), 0xFFFFFF));
			float size = 24 + iconMore / 2 + 2 * hv;
			icon(app.icon, ax + (cw - size) / 2, ay + 5 + iconMore / 6 - hv, size, off ? 0.4f : 1f);
			if (Front.state(app).equals("Update")) Glass.shape(g, ax + cw / 2f + 9, ay + 4, 6, 6, 3, (px, py) -> 0xFFFF5247);
			String name = Texts.fit(s.font(), app.title, cw - 2);
			s.texts.add(name, ax + (cw - s.font().width(name)) / 2, ay + 34 + iconMore * 5 / 6, Ui.fade(Ui.LABEL, off ? 0.6f : 1f));
			s.clipHit(ax, ay, cw, ch, top, bottom, SettingsScreen.H_APP, 0, app);
		}
		return y + h + 9;
	}

	// ------------------------------------------------------------------------------------------------ making one

	/** A line of the list on the right: something ready-made, or a setting. */
	private record Entry(DashWidget ready, Opt opt, String title, String where, int icon) {
	}

	private List<Entry> entries() {
		String key = filter + (draftAt < 0);
		if (key.equals(entriesFor)) return entries;
		entriesFor = key;
		known();
		String q = filter.toLowerCase(Locale.ROOT).trim();
		List<Entry> out = new ArrayList<>();
		if (draftAt < 0) {
			if ("this place where you are".contains(q)) out.add(new Entry(new DashWidget("place", "", 0, 1), null, "Where you are", "Ready-made", Front.NOW_ICON));
			if ("your hud".contains(q)) out.add(new Entry(new DashWidget("hud", "", 0, 0), null, "Your HUD", "Ready-made", App.SCREEN));
			if ("look theme".contains(q)) out.add(new Entry(new DashWidget("look", "", 0, 0), null, "Look", "Ready-made", App.LOOK));
			if (!q.isEmpty()) for (App a : Catalog.apps()) if (!a.profiles() && a.title.toLowerCase(Locale.ROOT).contains(q)) out.add(new Entry(new DashWidget("app", a.title, 0, 0), null, a.title, "Category", a.icon));
		}
		List<Opt> found = new ArrayList<>();
		for (Opt o : Catalog.all()) if (fits(o) && names.containsKey(o) && (q.isEmpty() ? o.feature : o.matches(q))) found.add(o);
		if (!q.isEmpty()) found.sort(java.util.Comparator.comparingInt(o -> SettingsScreen.rank(o, q)));
		for (Opt o : found) out.add(new Entry(null, o, o.title, o.owner().title, -1));
		return entries = out;
	}

	private void builder(GuiGraphicsExtractor g, int mx, int my, int x, int top, int w, int bottom) {
		int pad = Math.max(12, Math.min(24, Math.round(w * 0.025f))), ix = x + pad, iw = Math.min(w - 2 * pad, 780);
		ix += (w - 2 * pad - iw) / 2;
		int lw = Math.min(290, (iw - 18) / 2), rx = ix + lw + 18, rw = iw - lw - 18, y = top + 10;
		long now = System.currentTimeMillis();
		boolean caret = now / 530 % 2 == 0, roomy = bottom - top > 300;
		Map<Opt, String> before = s.names;
		s.names = new HashMap<>();
		Glass.begin();
		try {
			Glass.pane(g, ix - 12, top + 2, lw + 22, bottom - top - 4, R, 1f, false);
			s.texts.add(draftAt < 0 ? "New widget" : "Edit widget", ix, y, Ui.LABEL, 2);
			y += 28;
			// its name
			Controls.input(g, ix, y, lw, 20, typing == 1, s.motion.fade("dashname", SettingsScreen.inside(mx, my, ix, y, lw, 20), 10f), 1f);
			String name = draft.title.isEmpty() ? typing == 1 ? "" : "Name" : draft.title;
			s.texts.add(name + (typing == 1 && caret ? "_" : ""), ix + 9, y + 6, draft.title.isEmpty() && typing != 1 ? Ui.TERTIARY : Ui.LABEL);
			s.hits.add(ix, y, lw, 20, H_NAME, 0, null);
			y += 28;
			int step = Math.min(24, (lw - 8) / COLORS.length);
			for (int i = 0; i < COLORS.length; i++) {
				int cx = ix + 9 + i * step;
				Controls.swatch(g, cx, y + 8, COLORS[i], (draft.color & 0xFFFFFF) == (COLORS[i] & 0xFFFFFF) ? 1f : 0f, SettingsScreen.inside(mx, my, cx - 9, y, 18, 17) ? 1f : 0f, 1f);
				s.hits.add(cx - 9, y, 18, 17, H_COLOR, i, null);
			}
			y += 26;
			int sw = Controls.segmentedWidth(s.font(), SIZES);
			Controls.segmented(g, s.font(), s.texts, ix, y, sw, SIZES, s.motion.spring("dashsize", draft.size), draft.size, -1, 1f);
			for (int i = 0; i < 3; i++) s.hits.add(ix + 2 + i * (sw - 4) / 3, y, (sw - 4) / 3, Controls.CONTROL_H, H_SETSIZE, i, null);
			y += 28;
			if (roomy) { // the way it will look
				int cell = (lw - GAP) / 2, tw = draft.size == 0 ? cell : lw, th = draft.size == 2 ? 2 * CELL + GAP : CELL;
				own(g, -1, -1, draft, ix, y, tw, th, draft.color & 0xFFFFFF, 0, -1, bottom);
			}
			int by = bottom - 28;
			boolean ready = !settings(draft).isEmpty();
			Controls.button(g, s.font(), s.texts, ix, by, 84, 20, "Cancel", Controls.Style.GRAY, s.motion.fade("dashcancel", SettingsScreen.inside(mx, my, ix, by, 84, 20), 10f), 1f);
			s.hits.add(ix, by, 84, 20, H_CANCEL, 0, null);
			Controls.button(g, s.font(), s.texts, ix + 92, by, lw - 92, 20, draftAt < 0 ? "Add to dashboard" : "Save", Controls.Style.FILLED, s.motion.fade("dashsave", ready && SettingsScreen.inside(mx, my, ix + 92, by, lw - 92, 20), 10f), ready ? 1f : 0.4f);
			if (ready) s.hits.add(ix + 92, by, lw - 92, 20, H_SAVE, 0, null);

			// what goes in
			y = top + 12;
			Controls.search(g, s.font(), s.texts, rx, y, rw, 20, filter, "Find a setting", typing == 2, caret, s.motion.fade("dashfind", SettingsScreen.inside(mx, my, rx, y, rw, 20), 10f));
			s.hits.add(rx, y, rw, 20, H_FILTER, 0, null);
			s.texts.add(draft.opts.size() + " of " + (draft.size == 0 ? 1 : draft.size == 1 ? 2 : MOST), rx + 4, y + 27, Ui.SECONDARY);
		} finally {
			Glass.end(g);
		}
		flush(g);
		int lt = top + 52, lb = bottom - 8, rh = 24;
		List<Entry> list = entries();
		listTarget = Math.max(0, Math.min(listTarget, Math.max(0, list.size() * rh - (lb - lt))));
		listScroll += (listTarget - listScroll) * (1f - (float) Math.exp(-s.motion.dt() * 16f));
		Glass.begin();
		try {
			Glass.pane(g, rx, lt, rw, lb - lt, Ui.R_GROUP, 1f, false);
		} finally {
			Glass.end(g);
		}
		g.enableScissor(rx, lt + 1, rx + rw, lb - 1);
		Glass.begin();
		try {
			for (int i = Math.max(0, (int) (listScroll / rh)); i < list.size(); i++) {
				int ry = lt - Math.round(listScroll) + i * rh;
				if (ry >= lb) break;
				Entry e = list.get(i);
				boolean over = SettingsScreen.inside(mx, my, rx, Math.max(ry, lt), rw, rh) && my < lb;
				boolean in = e.opt != null && draft.opts.contains(names.get(e.opt));
				if (over) Glass.round(g, rx + 2, ry + 1, rw - 4, rh - 2, Ui.R_HOVER, Theme.classic() ? Theme.F_HOT : Ui.HOVER);
				int tx = rx + 12;
				if (e.icon >= 0) {
					icon(e.icon, rx + 9, ry + 4, 16, 1f);
					tx += 20;
				}
				String where = Texts.fit(s.font(), e.where, rw / 3);
				int wx = rx + rw - 30 - s.font().width(where);
				s.texts.add(Texts.fit(s.font(), e.title, wx - tx - 8), tx, ry + 8, in ? 0xFF000000 | Glass.lighten(Ui.accent(), 0.3f) : Ui.LABEL);
				s.texts.add(where, wx, ry + 8, Ui.TERTIARY);
				if (in) Symbols.draw(g, Symbols.CHECK, rx + rw - 19, ry + 9, Ui.argb(0xFF, Ui.accent()));
				else {
					int c = over ? 0xFFFFFFFF : Ui.SECONDARY;
					Glass.rect(g, rx + rw - 19, ry + 11, rx + rw - 12, ry + 12, c);
					Glass.rect(g, rx + rw - 16, ry + 8, rx + rw - 15, ry + 15, c);
				}
				s.clipHit(rx, ry, rw, rh, lt, lb, e.opt == null ? H_READY : H_PICK, i, e.opt == null ? e.ready : e.opt);
			}
			if (list.isEmpty()) s.texts.add("Nothing found", rx + 12, lt + 10, Ui.SECONDARY);
		} finally {
			Glass.end(g);
			s.names = before;
		}
		flush(g);
		g.disableScissor();
	}

	// ------------------------------------------------------------------------------------------------ input

	private void make(DashWidget from, int at) {
		draft = from == null ? new DashWidget("own", "", COLORS[0], 1) : from.copy();
		draftAt = at;
		filter = "";
		entriesFor = null;
		listScroll = listTarget = 0;
		typing = 0;
	}

	void clicked(int kind, int index, Object ref, double ex, double ey) {
		typing = 0;
		DashWidget d = ref instanceof DashWidget w ? w : null;
		int at = d == null ? -1 : widgets().indexOf(d);
		switch (kind) {
			case H_EDIT -> edit = !edit;
			case H_ADD -> make(null, -1);
			case H_PEN -> make(d, at);
			case H_DEL -> {
				if (at >= 0) mine().remove(at);
			}
			case H_SIZE -> {
				if (at < 0) return;
				DashWidget m = mine().get(at);
				m.size = (m.size + 1) % 3;
				if (m.size == 0 && m.kind.equals("place")) m.size = 1; // a place needs room for its switches
			}
			case H_GRAB -> {
				if (at < 0) return;
				dragged = mine().get(at);
				int hit = s.hits.find(ex, ey);
				dragDx = ex - s.hits.x(hit);
				dragDy = ey - s.hits.y(hit);
			}
			case H_CYCLE -> {
				Opt o = (Opt) ref;
				if (o.kind == Opt.Kind.SLIDER || o.kind == Opt.Kind.STEPPER) s.toSetting(o);
				else o.pick((Math.max(0, o.index()) + 1) % (o.kind == Opt.Kind.SWATCHES ? o.colors().length : o.options().length));
			}
			case H_NAME -> typing = 1;
			case H_FILTER -> typing = 2;
			case H_COLOR -> draft.color = COLORS[index] & 0xFFFFFF;
			case H_SETSIZE -> draft.size = index;
			case H_PICK -> pick((Opt) ref);
			case H_READY -> {
				mine().add(d.copy());
				draft = null;
			}
			case H_SAVE -> save();
			case H_CANCEL -> draft = null;
			default -> {
			}
		}
	}

	/** Puts a setting on the widget or takes it off; a widget that is full grows, up to six. */
	private void pick(Opt o) {
		String id = names.get(o);
		if (draft.opts.remove(id)) return;
		if (draft.opts.size() >= MOST) return;
		draft.opts.add(id);
		if (draft.opts.size() > 2) draft.size = 2;
		else if (draft.opts.size() > 1 && draft.size == 0) draft.size = 1;
	}

	private void save() {
		List<DashWidget> list = mine();
		draft.title = draft.title.strip();
		if (draftAt >= 0 && draftAt < list.size()) list.set(draftAt, draft);
		else list.add(draft);
		draft = null;
	}

	/** While a widget is held: it goes where the mouse is over another one. */
	boolean drag(double x, double y) {
		if (dragged == null) return false;
		int hit = s.hits.find(x, y);
		if (hit >= 0 && s.hits.kind(hit) >= H_DEL && s.hits.kind(hit) <= H_GRAB && s.hits.ref(hit) instanceof DashWidget over && over != dragged) {
			List<DashWidget> list = mine();
			int to = list.indexOf(over);
			if (to >= 0 && list.remove(dragged)) list.add(Math.min(to, list.size()), dragged);
		}
		return true;
	}

	boolean release() {
		boolean was = dragged != null;
		dragged = null;
		return was;
	}

	boolean scrolled(double sy) {
		if (draft != null) listTarget -= (float) sy * 40f;
		else scrollTarget -= (float) sy * 34f;
		return true;
	}

	/** Escape leaves what is being made, then the editing; true when there was something to leave. */
	boolean leave() {
		if (draft != null) draft = null;
		else if (edit) edit = false;
		else return false;
		return true;
	}

	boolean key(KeyEvent e) {
		if (typing == 0) return false;
		int k = e.key();
		if (k == InputConstants.KEY_ESCAPE || k == InputConstants.KEY_RETURN || k == InputConstants.KEY_NUMPADENTER) typing = 0;
		else if (k == InputConstants.KEY_BACKSPACE) {
			String t = typing == 1 ? draft.title : filter;
			if (!t.isEmpty()) t = t.substring(0, t.offsetByCodePoints(t.length(), -1));
			if (typing == 1) draft.title = t;
			else filter = t;
			listTarget = 0;
		}
		return true;
	}

	boolean typed(String c) {
		if (typing == 0 || draft == null) return false;
		if (typing == 1 && draft.title.length() < 24) draft.title += c;
		else if (typing == 2 && filter.length() < 32) {
			filter += c;
			listTarget = 0;
		}
		return true;
	}

	boolean typing() {
		return draft != null && typing != 0;
	}

	/** For the pictures of the themes (look/LookTest). */
	void show(String what) {
		if (what.equals("edit")) edit = true;
		else make(new DashWidget("own", "My mining", 0x2FD6AC, 2, "Mining / Commission HUD", "Mining / Break timer with ping offset", "Look / Effects"), -1);
	}
}
